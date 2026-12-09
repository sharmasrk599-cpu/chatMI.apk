package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppInstallRecord
import com.example.data.BulkDeliveryStatus
import com.example.data.BulkMessageCampaignState
import com.example.data.BulkMessagePolicy
import com.example.data.BulkMessageRateLimitStore
import com.example.data.BulkRecipientDelivery
import com.example.data.ChatmiRepository
import com.example.data.ContentReport
import com.example.data.GroupInvitation
import com.example.data.GroupMessage
import com.example.data.GroupRepository
import com.example.data.HomeUnreadDashboardHelper
import com.example.data.HomeUnreadDashboardState
import com.example.data.MediaStorageHelper
import com.example.data.PlatformConfig
import com.example.data.PublicProfile
import com.example.data.SocialGroup
import com.example.data.UiState
import com.example.data.UserMembership
import com.example.data.UserNotification
import com.example.data.UserProfile
import com.example.data.UserReadStatusCache
import com.example.data.UserSettings
import com.example.data.WallpaperConfig
import com.example.data.WallpaperPreferencesStore
import com.example.data.WallpaperPreset
import com.example.data.WallpaperTarget
import com.example.data.extractFirestoreRootError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ChatmiViewModel(
    val chatmiRepo: ChatmiRepository,
    val groupRepo: GroupRepository,
    val wallpaperStore: WallpaperPreferencesStore,
    val bulkRateLimitStore: BulkMessageRateLimitStore,
    val currentUserId: String
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _bulkMessageState = MutableStateFlow(BulkMessageCampaignState())
    val bulkMessageState: StateFlow<BulkMessageCampaignState> = _bulkMessageState.asStateFlow()

    private val _bulkQuotaRemaining = MutableStateFlow(BulkMessagePolicy.MAX_MESSAGES_PER_HOUR)
    val bulkQuotaRemaining: StateFlow<Int> = _bulkQuotaRemaining.asStateFlow()

    private var bulkSendJob: Job? = null

    // Live per-group unread tracker for Home Page UNREAD GROUP MESSAGES Dashboard
    private val groupMessageListenerJobs = mutableMapOf<String, Job>()
    private val checkedReceiptIdsByGroup = mutableMapOf<String, MutableSet<String>>()
    private val _groupMessagesByGroup = MutableStateFlow<Map<String, List<GroupMessage>>>(emptyMap())
    private val _firestoreReadIdsByGroup = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    private val _hydratingUnreadGroups = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            val fbUser = Firebase.auth.currentUser
            if (fbUser != null && fbUser.uid == currentUserId) {
                chatmiRepo.ensureUserBootstrap(fbUser)
            }
        }
    }

    val userProfileState: StateFlow<UiState<UserProfile>> = chatmiRepo.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile>> { profile ->
            if (profile != null) UiState.Success(profile) else UiState.Loading
        }
        .catch { error ->
            val root = extractFirestoreRootError(error) ?: throw error
            Log.w(TAG, "Profile stream error", root)
            emit(UiState.Error(root.message ?: "Unable to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val settingsState: StateFlow<UserSettings> = chatmiRepo.observeUserSettings(currentUserId)
        .catch { error ->
            val root = extractFirestoreRootError(error) ?: throw error
            Log.w(TAG, "Settings stream error", root)
            emit(UserSettings(userId = currentUserId))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UserSettings(userId = currentUserId))

    val wallpaperConfigState: StateFlow<WallpaperConfig> = wallpaperStore.wallpaperConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), WallpaperConfig())

    val membershipsState: StateFlow<UiState<List<UserMembership>>> = chatmiRepo.observeMemberships(currentUserId)
        .map<List<UserMembership>, UiState<List<UserMembership>>> { UiState.Success(it) }
        .catch { error ->
            val root = extractFirestoreRootError(error) ?: throw error
            Log.w(TAG, "Memberships stream error", root)
            emit(UiState.Error(root.message ?: "Unable to load your groups"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    /**
     * Live Home Page Unread Group Messages state.
     * Combines real-time group message streams, Firestore per-user read receipts,
     * and live per-user local read cache so unread counts refresh automatically without manual reload.
     */
    val unreadGroupDashboardState: StateFlow<HomeUnreadDashboardState> = combine(
        membershipsState,
        _groupMessagesByGroup,
        _firestoreReadIdsByGroup,
        UserReadStatusCache.liveReadIds,
        userProfileState
    ) { memState, messagesMap, firestoreReadMap, localReadMap, profileState ->
        val memberships = (memState as? UiState.Success)?.data.orEmpty()
        val blockedIds = (profileState as? UiState.Success)?.data?.blockedUserIds?.toSet().orEmpty()
        val mergedReadByGroup = mutableMapOf<String, Set<String>>()
        for (m in memberships) {
            val gId = m.groupId
            if (gId.isBlank() || gId.startsWith("dm_")) continue
            val cloudSet = firestoreReadMap[gId].orEmpty()
            val localSet = localReadMap[UserReadStatusCache.compositeKey(currentUserId, gId)].orEmpty()
            if (cloudSet.isNotEmpty() || localSet.isNotEmpty()) {
                mergedReadByGroup[gId] = cloudSet + localSet
            }
        }
        HomeUnreadDashboardHelper.buildDashboardState(
            memberships = memberships,
            messagesByGroup = messagesMap,
            readIdsByGroup = mergedReadByGroup,
            currentUserId = currentUserId,
            blockedUserIds = blockedIds,
            isLoading = memState is UiState.Loading || _hydratingUnreadGroups.value
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        HomeUnreadDashboardState(isLoading = true)
    )

    init {
        viewModelScope.launch {
            membershipsState.collect { memState ->
                val activeGroups = (memState as? UiState.Success)?.data.orEmpty()
                    .filter { it.groupId.isNotBlank() && !it.groupId.startsWith("dm_") }
                    .sortedByDescending { (it.updatedAt ?: it.joinedAt)?.seconds ?: 0L }
                    .take(25)
                val activeGroupIds = activeGroups.map { it.groupId }.toSet()

                // Cancel listeners for groups the user is no longer in
                val staleIds = groupMessageListenerJobs.keys.filter { it !in activeGroupIds }
                staleIds.forEach { staleId ->
                    groupMessageListenerJobs.remove(staleId)?.cancel()
                    checkedReceiptIdsByGroup.remove(staleId)
                    _groupMessagesByGroup.update { it - staleId }
                    _firestoreReadIdsByGroup.update { it - staleId }
                }

                // Attach real-time Firestore message snapshot listeners for each joined group
                activeGroupIds.forEach { gId ->
                    if (gId !in groupMessageListenerJobs) {
                        groupMessageListenerJobs[gId] = viewModelScope.launch {
                            groupRepo.observeMessages(gId, limitCount = 40L)
                                .catch { err ->
                                    Log.w(TAG, "Unread tracker stream error for $gId", err)
                                }
                                .collect { msgs ->
                                    _groupMessagesByGroup.update { it + (gId to msgs) }
                                    val checkedSet = checkedReceiptIdsByGroup.getOrPut(gId) { mutableSetOf() }
                                    val uncheckedIds = msgs
                                        .filter { it.id.isNotBlank() && it.senderId != currentUserId && !it.deleted }
                                        .map { it.id }
                                        .filter { checkedSet.add(it) }
                                    if (uncheckedIds.isNotEmpty()) {
                                        viewModelScope.launch {
                                            _hydratingUnreadGroups.value = true
                                            try {
                                                val readIds = groupRepo.fetchUserReadMessageIds(
                                                    groupId = gId,
                                                    messageIds = uncheckedIds,
                                                    userId = currentUserId
                                                )
                                                if (readIds.isNotEmpty()) {
                                                    _firestoreReadIdsByGroup.update { map ->
                                                        map + (gId to (map[gId].orEmpty() + readIds))
                                                    }
                                                }
                                            } finally {
                                                _hydratingUnreadGroups.value = false
                                            }
                                        }
                                    }
                                }
                        }
                    }
                }
            }
        }
    }

    fun hydrateLocalReadCacheForGroups(context: Context, memberships: List<UserMembership>) {
        val groupIds = memberships.map { it.groupId }.filter { it.isNotBlank() && !it.startsWith("dm_") }
        if (groupIds.isNotEmpty()) {
            UserReadStatusCache.hydrateGroupsIntoMemory(context, currentUserId, groupIds)
        }
    }

    val invitationsState: StateFlow<UiState<List<GroupInvitation>>> = chatmiRepo.observeInvitations(currentUserId)
        .map<List<GroupInvitation>, UiState<List<GroupInvitation>>> { UiState.Success(it) }
        .catch { error ->
            val root = extractFirestoreRootError(error) ?: throw error
            Log.w(TAG, "Invitations stream error", root)
            emit(UiState.Error(root.message ?: "Unable to load invitations"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<UserNotification>>> = chatmiRepo.observeNotifications(currentUserId)
        .map<List<UserNotification>, UiState<List<UserNotification>>> { UiState.Success(it) }
        .catch { error ->
            val root = extractFirestoreRootError(error) ?: throw error
            Log.w(TAG, "Notifications stream error", root)
            emit(UiState.Error(root.message ?: "Unable to load notifications"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val platformConfigState: StateFlow<PlatformConfig> = chatmiRepo.observePlatformConfig()
        .catch { error ->
            val root = extractFirestoreRootError(error) ?: throw error
            Log.w(TAG, "Config stream error", root)
            emit(PlatformConfig())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PlatformConfig())

    val publicDirectoryState: StateFlow<List<PublicProfile>> = chatmiRepo.observePublicDirectory()
        .catch { error ->
            val root = extractFirestoreRootError(error) ?: throw error
            Log.w(TAG, "Directory stream error", root)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val myReportsState: StateFlow<List<ContentReport>> = chatmiRepo.observeMyReports(currentUserId)
        .catch { error ->
            val root = extractFirestoreRootError(error) ?: throw error
            Log.w(TAG, "My reports stream error", root)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // Admin streams (collected only when Admin Dashboard is opened by an authorized admin)
    val adminUsersState: StateFlow<UiState<List<UserProfile>>> = chatmiRepo.observeAllUsersAdmin()
        .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
        .catch { error ->
            val root = extractFirestoreRootError(error) ?: throw error
            emit(UiState.Error(root.message ?: "Admin user read requires verified admin access"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val adminGroupsState: StateFlow<UiState<List<SocialGroup>>> = chatmiRepo.observeAllGroupsAdmin()
        .map<List<SocialGroup>, UiState<List<SocialGroup>>> { UiState.Success(it) }
        .catch { error ->
            val root = extractFirestoreRootError(error) ?: throw error
            emit(UiState.Error(root.message ?: "Admin group read requires verified admin access"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val adminReportsState: StateFlow<UiState<List<ContentReport>>> = chatmiRepo.observeAllReportsAdmin()
        .map<List<ContentReport>, UiState<List<ContentReport>>> { UiState.Success(it) }
        .catch { error ->
            val root = extractFirestoreRootError(error) ?: throw error
            emit(UiState.Error(root.message ?: "Admin report read requires verified admin access"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val adminAppInstallsState: StateFlow<UiState<List<AppInstallRecord>>> = chatmiRepo.observeAllAppInstallsAdmin()
        .map<List<AppInstallRecord>, UiState<List<AppInstallRecord>>> { UiState.Success(it) }
        .catch { error ->
            val root = extractFirestoreRootError(error) ?: throw error
            emit(UiState.Error(root.message ?: "Admin software download read requires verified admin access"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun recordUpdateDownload() {
        viewModelScope.launch {
            chatmiRepo.recordUpdateDownload(currentProfileOrDefault().displayName)
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun currentProfileOrDefault(): UserProfile {
        return (userProfileState.value as? UiState.Success)?.data
            ?: UserProfile(
                id = currentUserId,
                userId = currentUserId,
                displayName = Firebase.auth.currentUser?.displayName ?: "Member",
                email = Firebase.auth.currentUser?.email.orEmpty()
            )
    }

    fun createGroup(
        name: String,
        description: String,
        rulesText: String,
        category: String,
        postingMode: String,
        approvalRequired: Boolean,
        allowReplies: Boolean,
        allowDownloads: Boolean,
        discoverable: Boolean,
        maxMembers: Long,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = groupRepo.createGroup(
                name = name,
                description = description,
                rulesText = rulesText,
                category = category,
                postingMode = postingMode,
                approvalRequired = approvalRequired,
                allowReplies = allowReplies,
                allowDownloads = allowDownloads,
                discoverable = discoverable,
                maxMembers = maxMembers,
                ownerProfile = currentProfileOrDefault()
            )
            _busy.value = false
            res.onSuccess { groupId ->
                _toastMessage.value = "Group \"$name\" created!"
                onCreated(groupId)
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to create group"
            }
        }
    }

    fun acceptInvitation(invitation: GroupInvitation, onAccepted: (String) -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            val res = groupRepo.acceptInvitation(invitation, currentProfileOrDefault())
            _busy.value = false
            res.onSuccess { groupId ->
                _toastMessage.value = "Joined ${invitation.groupName}!"
                onAccepted(groupId)
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Unable to accept invitation"
            }
        }
    }

    fun declineInvitation(invitation: GroupInvitation) {
        viewModelScope.launch {
            _busy.value = true
            val res = groupRepo.declineInvitation(invitation)
            _busy.value = false
            res.onSuccess {
                _toastMessage.value = "Declined invitation to ${invitation.groupName}"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Unable to decline invitation"
            }
        }
    }

    fun joinByInviteCode(code: String, onJoinedActive: (String) -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            val res = groupRepo.joinGroupByInviteCode(code, currentProfileOrDefault())
            _busy.value = false
            res.onSuccess { (groupId, status) ->
                if (status == "PENDING") {
                    _toastMessage.value = "Join request sent to group admins for approval."
                } else {
                    _toastMessage.value = "Joined private group!"
                    onJoinedActive(groupId)
                }
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Invalid or expired invite code"
            }
        }
    }

    fun startDirectChat(target: PublicProfile, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            val res = groupRepo.startOrOpenDirectChat(target, currentProfileOrDefault())
            _busy.value = false
            res.onSuccess { chatId ->
                onOpened(chatId)
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Unable to start chat"
            }
        }
    }

    fun refreshBulkQuota() {
        viewModelScope.launch {
            val check = bulkRateLimitStore.checkQuota(currentUserId, 1)
            _bulkQuotaRemaining.value = check.remainingInWindow
        }
    }

    fun startBulkPrivateMessage(
        recipients: List<PublicProfile>,
        messageText: String,
        isHindi: Boolean,
        onStarted: () -> Unit = {}
    ) {
        if (_bulkMessageState.value.isSending) {
            _toastMessage.value = if (isHindi) "बल्क मैसेज अभी भेजा जा रहा है..." else "Bulk message is already sending..."
            return
        }
        val fbUser = Firebase.auth.currentUser
        if (fbUser == null || fbUser.uid != currentUserId) {
            _toastMessage.value = if (isHindi) "केवल लॉग-इन यूजर ही मैसेज भेज सकते हैं।" else "Only signed-in authorized users can send bulk messages."
            return
        }
        val senderProfile = currentProfileOrDefault()
        if (!senderProfile.accountStatus.equals("ACTIVE", ignoreCase = true)) {
            _toastMessage.value = if (isHindi) "आपका खाता सक्रिय नहीं है।" else "Your account is not authorized to send messages."
            return
        }
        val msgValidationError = BulkMessagePolicy.validateMessage(messageText)
        if (msgValidationError != null) {
            _toastMessage.value = msgValidationError
            return
        }

        val blockedSet = senderProfile.blockedUserIds.toSet()
        val sanitizedRecipients = recipients
            .distinctBy { it.userId }
            .filter { it.userId.isNotBlank() && it.userId != currentUserId && it.userId !in blockedSet }
            .take(BulkMessagePolicy.MAX_RECIPIENTS)

        if (sanitizedRecipients.isEmpty()) {
            _toastMessage.value = if (isHindi) "कृपया कम से कम 1 वैध (अनब्लॉक) कॉन्टैक्ट चुनें।" else "Please select at least 1 valid, non-blocked contact."
            return
        }

        val cleanText = messageText.trim().take(BulkMessagePolicy.MAX_MESSAGE_LENGTH)

        bulkSendJob = viewModelScope.launch {
            val quotaCheck = bulkRateLimitStore.checkQuota(currentUserId, sanitizedRecipients.size)
            _bulkQuotaRemaining.value = quotaCheck.remainingInWindow
            if (!quotaCheck.allowed) {
                val reason = if (isHindi) quotaCheck.reasonHi ?: quotaCheck.reasonEn else quotaCheck.reasonEn
                _toastMessage.value = reason ?: "Rate limit reached"
                return@launch
            }

            val startMs = System.currentTimeMillis()
            val initialItems = sanitizedRecipients.map { recipient ->
                BulkRecipientDelivery(
                    recipient = recipient,
                    status = BulkDeliveryStatus.QUEUED,
                    updatedAtMs = startMs
                )
            }
            _bulkMessageState.value = BulkMessageCampaignState(
                isSending = true,
                messageText = cleanText,
                startedAtMs = startMs,
                completedAtMs = 0L,
                items = initialItems,
                statusBanner = if (isHindi) {
                    "${initialItems.size} लोगों को अलग-अलग प्राइवेट चैट में मैसेज भेजा जा रहा है..."
                } else {
                    "Sending private message separately to ${initialItems.size} contacts..."
                }
            )
            onStarted()

            var succeededCount = 0
            try {
                for (index in initialItems.indices) {
                    val target = initialItems[index].recipient
                    updateBulkRecipientItem(index) {
                        it.copy(status = BulkDeliveryStatus.SENDING, updatedAtMs = System.currentTimeMillis())
                    }

                    val outcome = groupRepo.sendDirectBulkMessageToRecipient(
                        target = target,
                        currentUser = senderProfile,
                        rawText = cleanText
                    )
                    if (outcome.status == BulkDeliveryStatus.SENT || outcome.status == BulkDeliveryStatus.DELIVERED) {
                        succeededCount++
                    }
                    updateBulkRecipientItem(index) {
                        it.copy(
                            status = outcome.status,
                            chatId = outcome.chatId,
                            messageId = outcome.messageId,
                            errorReason = outcome.errorReason,
                            updatedAtMs = System.currentTimeMillis()
                        )
                    }

                    if (index < initialItems.lastIndex) {
                        delay(BulkMessagePolicy.PER_RECIPIENT_DELAY_MS)
                    }
                }
            } catch (e: CancellationException) {
                val current = _bulkMessageState.value
                val cancelledItems = current.items.map { item ->
                    if (item.status == BulkDeliveryStatus.QUEUED || item.status == BulkDeliveryStatus.SENDING) {
                        item.copy(
                            status = BulkDeliveryStatus.FAILED,
                            errorReason = if (isHindi) "यूजर द्वारा रोका गया" else "Stopped by user",
                            updatedAtMs = System.currentTimeMillis()
                        )
                    } else item
                }
                _bulkMessageState.value = current.copy(
                    isSending = false,
                    completedAtMs = System.currentTimeMillis(),
                    items = cancelledItems,
                    statusBanner = if (isHindi) "भेजना रोक दिया गया।" else "Bulk send stopped."
                )
                if (succeededCount > 0) {
                    bulkRateLimitStore.recordSentMessages(currentUserId, succeededCount)
                    refreshBulkQuota()
                }
                throw e
            }

            if (succeededCount > 0) {
                bulkRateLimitStore.recordSentMessages(currentUserId, succeededCount)
            }
            val updatedQuota = bulkRateLimitStore.checkQuota(currentUserId, 1)
            _bulkQuotaRemaining.value = updatedQuota.remainingInWindow

            val finalState = _bulkMessageState.value
            val summaryBanner = if (isHindi) {
                "पूर्ण: ${finalState.deliveredCount} डिलीवर, ${finalState.sentCount} भेजे गए, ${finalState.failedCount} विफल।"
            } else {
                "Completed: ${finalState.deliveredCount} delivered, ${finalState.sentCount} sent, ${finalState.failedCount} failed."
            }
            _bulkMessageState.value = finalState.copy(
                isSending = false,
                completedAtMs = System.currentTimeMillis(),
                statusBanner = summaryBanner
            )
            _toastMessage.value = summaryBanner
        }
    }

    fun retryFailedBulkMessages(isHindi: Boolean) {
        val current = _bulkMessageState.value
        if (current.isSending) return
        val failedIndices = current.items.mapIndexedNotNull { idx, item ->
            if (item.status == BulkDeliveryStatus.FAILED) idx else null
        }
        if (failedIndices.isEmpty()) return

        val senderProfile = currentProfileOrDefault()
        val cleanText = current.messageText
        bulkSendJob = viewModelScope.launch {
            val quotaCheck = bulkRateLimitStore.checkQuota(currentUserId, failedIndices.size)
            _bulkQuotaRemaining.value = quotaCheck.remainingInWindow
            if (!quotaCheck.allowed && quotaCheck.cooldownRemainingSec == 0L) {
                val reason = if (isHindi) quotaCheck.reasonHi ?: quotaCheck.reasonEn else quotaCheck.reasonEn
                _toastMessage.value = reason ?: "Rate limit reached"
                return@launch
            }

            _bulkMessageState.value = _bulkMessageState.value.copy(
                isSending = true,
                statusBanner = if (isHindi) "${failedIndices.size} विफल मैसेज पुनः भेजे जा रहे हैं..." else "Retrying ${failedIndices.size} failed deliveries..."
            )
            var retriedSuccess = 0
            for ((step, idx) in failedIndices.withIndex()) {
                val target = _bulkMessageState.value.items.getOrNull(idx)?.recipient ?: continue
                updateBulkRecipientItem(idx) {
                    it.copy(status = BulkDeliveryStatus.SENDING, errorReason = null, updatedAtMs = System.currentTimeMillis())
                }
                val outcome = groupRepo.sendDirectBulkMessageToRecipient(
                    target = target,
                    currentUser = senderProfile,
                    rawText = cleanText
                )
                if (outcome.status == BulkDeliveryStatus.SENT || outcome.status == BulkDeliveryStatus.DELIVERED) {
                    retriedSuccess++
                }
                updateBulkRecipientItem(idx) {
                    it.copy(
                        status = outcome.status,
                        chatId = outcome.chatId,
                        messageId = outcome.messageId,
                        errorReason = outcome.errorReason,
                        updatedAtMs = System.currentTimeMillis()
                    )
                }
                if (step < failedIndices.lastIndex) {
                    delay(BulkMessagePolicy.PER_RECIPIENT_DELAY_MS)
                }
            }
            if (retriedSuccess > 0) {
                bulkRateLimitStore.recordSentMessages(currentUserId, retriedSuccess)
            }
            refreshBulkQuota()
            val finalState = _bulkMessageState.value
            val banner = if (isHindi) {
                "पुनः प्रयास पूर्ण: ${finalState.deliveredCount} डिलीवर, ${finalState.sentCount} भेजे गए, ${finalState.failedCount} विफल।"
            } else {
                "Retry finished: ${finalState.deliveredCount} delivered, ${finalState.sentCount} sent, ${finalState.failedCount} failed."
            }
            _bulkMessageState.value = finalState.copy(
                isSending = false,
                completedAtMs = System.currentTimeMillis(),
                statusBanner = banner
            )
            _toastMessage.value = banner
        }
    }

    fun cancelBulkMessageSending() {
        bulkSendJob?.cancel()
        bulkSendJob = null
    }

    fun resetBulkMessageCampaign() {
        if (_bulkMessageState.value.isSending) return
        _bulkMessageState.value = BulkMessageCampaignState()
    }

    private fun updateBulkRecipientItem(
        index: Int,
        transform: (BulkRecipientDelivery) -> BulkRecipientDelivery
    ) {
        val current = _bulkMessageState.value
        if (index !in current.items.indices) return
        val mutable = current.items.toMutableList()
        mutable[index] = transform(mutable[index])
        _bulkMessageState.value = current.copy(items = mutable)
    }

    fun addOrInviteContactToGroup(
        groupId: String,
        target: PublicProfile,
        directAdd: Boolean
    ) {
        viewModelScope.launch {
            _busy.value = true
            val groupRes = groupRepo.getGroupById(groupId)
            val group = groupRes.getOrNull()
            if (group == null) {
                _busy.value = false
                _toastMessage.value = "Could not load selected group"
                return@launch
            }
            val opRes = if (directAdd) {
                groupRepo.addMemberFromDirectory(group, target)
            } else {
                groupRepo.inviteUserToGroup(group, target, currentProfileOrDefault())
            }
            _busy.value = false
            opRes.onSuccess {
                _toastMessage.value = if (directAdd) {
                    "Added ${target.displayName} to ${group.name}"
                } else {
                    "Sent group invite to ${target.displayName} for ${group.name}"
                }
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Action failed"
            }
        }
    }

    fun loadGroupForInvite(groupId: String, onLoaded: (SocialGroup?) -> Unit) {
        viewModelScope.launch {
            val group = groupRepo.getGroupById(groupId).getOrNull()
            onLoaded(group)
        }
    }

    fun updateProfile(
        displayName: String,
        countryCode: String,
        phoneNumber: String,
        about: String,
        photoUrl: String,
        showPhoneToMembers: Boolean
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = chatmiRepo.updateProfile(displayName, countryCode, phoneNumber, about, photoUrl, showPhoneToMembers)
            _busy.value = false
            res.onSuccess { _toastMessage.value = "Profile & contact number updated" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun uploadProfilePhoto(context: Context, uri: Uri) {
        viewModelScope.launch {
            _busy.value = true
            val encoded = MediaStorageHelper.encodeProfilePhotoToDataUri(context, uri)
            encoded.onSuccess { dataUri ->
                val saveRes = chatmiRepo.updateProfilePhoto(dataUri)
                _busy.value = false
                saveRes.onSuccess {
                    _toastMessage.value = "Profile photo updated!"
                }.onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Could not save profile photo"
                }
            }.onFailure { err ->
                _busy.value = false
                _toastMessage.value = err.localizedMessage ?: "Could not process selected photo"
            }
        }
    }

    fun removeProfilePhoto() {
        viewModelScope.launch {
            _busy.value = true
            val res = chatmiRepo.updateProfilePhoto("")
            _busy.value = false
            res.onSuccess { _toastMessage.value = "Profile photo removed" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Could not remove profile photo" }
        }
    }

    fun updateSettings(newSettings: UserSettings) {
        viewModelScope.launch {
            val res = chatmiRepo.updateSettings(newSettings)
            res.onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to save settings" }
        }
    }

    fun selectWallpaperPreset(target: WallpaperTarget, preset: WallpaperPreset) {
        viewModelScope.launch {
            wallpaperStore.selectPreset(target, preset)
        }
    }

    fun updateWallpaperDim(target: WallpaperTarget, opacity: Float) {
        viewModelScope.launch {
            wallpaperStore.updateDimOpacity(target, opacity)
        }
    }

    fun saveCustomWallpaperPhoto(target: WallpaperTarget, uri: Uri) {
        viewModelScope.launch {
            val res = wallpaperStore.saveCustomPhoto(target, uri)
            res.onSuccess {
                _toastMessage.value = if (target == WallpaperTarget.HOME) {
                    "Home wallpaper updated from Gallery"
                } else {
                    "Chat wallpaper updated from Gallery"
                }
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Could not load selected photo"
            }
        }
    }

    fun applyWallpaperToBoth(wallpaperId: String, customPhotoPath: String, dimOpacity: Float) {
        viewModelScope.launch {
            wallpaperStore.applyToBoth(wallpaperId, customPhotoPath, dimOpacity)
            _toastMessage.value = "Applied wallpaper to Home & Chat!"
        }
    }

    fun resetWallpapers() {
        viewModelScope.launch {
            wallpaperStore.resetDefaults()
            _toastMessage.value = "Wallpapers reset to defaults"
        }
    }

    fun toggleBlockUser(targetUserId: String) {
        viewModelScope.launch {
            val current = currentProfileOrDefault().blockedUserIds
            val res = chatmiRepo.toggleBlockUser(targetUserId, current)
            res.onSuccess {
                _toastMessage.value = if (targetUserId in current) "User unblocked" else "User blocked"
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Unable to update block list"
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            chatmiRepo.markNotificationRead(notificationId)
        }
    }

    fun markAllNotificationsRead(list: List<UserNotification>) {
        viewModelScope.launch {
            chatmiRepo.markAllNotificationsRead(list)
                .onSuccess { _toastMessage.value = "All notifications marked read" }
        }
    }

    fun submitReport(
        groupId: String,
        groupName: String,
        messageId: String?,
        reportedUserId: String?,
        reportedUserName: String?,
        reason: String,
        details: String
    ) {
        viewModelScope.launch {
            val profile = currentProfileOrDefault()
            val res = chatmiRepo.submitReport(
                reporterName = profile.displayName,
                groupId = groupId,
                groupName = groupName,
                messageId = messageId,
                reportedUserId = reportedUserId,
                reportedUserName = reportedUserName,
                reason = reason,
                details = details
            )
            res.onSuccess { _toastMessage.value = "Report submitted for admin review." }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Unable to submit report" }
        }
    }

    fun adminResolveReport(reportId: String, status: String, note: String) {
        viewModelScope.launch {
            chatmiRepo.resolveReport(reportId, status, note)
                .onSuccess { _toastMessage.value = "Report marked $status" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update report" }
        }
    }

    fun adminUpdateUser(userId: String, role: String, status: String) {
        viewModelScope.launch {
            chatmiRepo.adminUpdateUserStatusAndRole(userId, role, status)
                .onSuccess { _toastMessage.value = "User updated ($role / $status)" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update user" }
        }
    }

    fun adminWarnUser(userId: String, title: String, message: String) {
        viewModelScope.launch {
            chatmiRepo.adminSendWarningNotification(userId, title, message)
                .onSuccess { _toastMessage.value = "Admin warning sent" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to send warning" }
        }
    }

    fun adminDeleteGroup(groupId: String) {
        viewModelScope.launch {
            groupRepo.deleteGroup(groupId)
                .onSuccess { _toastMessage.value = "Group deleted" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to delete group" }
        }
    }

    fun adminSaveConfig(maxFileMb: Long, maxMembers: Long, batchWindowSec: Long, allowPublic: Boolean) {
        viewModelScope.launch {
            chatmiRepo.adminUpdatePlatformConfig(maxFileMb, maxMembers, batchWindowSec, allowPublic)
                .onSuccess { _toastMessage.value = "Platform settings saved" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to save config" }
        }
    }

    fun adminPublishAppUpdate(
        latestVersionCode: Long,
        latestVersionName: String,
        updateTitle: String,
        updateNotes: String,
        updateUrl: String,
        forceUpdate: Boolean,
        autoUpdateEnabled: Boolean,
        notifyAllUsers: Boolean,
        targetGroups: List<SocialGroup>
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = chatmiRepo.adminPublishAppUpdate(
                latestVersionCode = latestVersionCode,
                latestVersionName = latestVersionName,
                updateTitle = updateTitle,
                updateNotes = updateNotes,
                updateUrl = updateUrl,
                forceUpdate = forceUpdate,
                autoUpdateEnabled = autoUpdateEnabled,
                notifyAllUsers = notifyAllUsers,
                targetGroups = targetGroups,
                senderProfile = currentProfileOrDefault()
            )
            _busy.value = false
            res.onSuccess { summary ->
                _toastMessage.value = summary
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to publish app update"
            }
        }
    }

    fun deleteAccount(onComplete: () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            val res = chatmiRepo.deleteAccountData()
            _busy.value = false
            res.onSuccess { onComplete() }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Unable to delete account data" }
        }
    }

    fun buildAdminCsvReport(
        users: List<UserProfile>,
        groups: List<SocialGroup>,
        reports: List<ContentReport>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Section,ID,Name,Role/Category,Status,Members,Messages,Announcements,Documents,Media")
        groups.forEach { g ->
            val safeName = g.name.replace(",", " ")
            sb.appendLine("GROUP,${g.id},$safeName,${g.category},${g.status},${g.memberCount},${g.messageCount},${g.announcementCount},${g.documentCount},${g.mediaCount}")
        }
        users.forEach { u ->
            val safeName = u.displayName.replace(",", " ")
            sb.appendLine("USER,${u.userId},$safeName,${u.role},${u.accountStatus},0,0,0,0,0")
        }
        reports.forEach { r ->
            val safeGroup = r.groupName.replace(",", " ")
            sb.appendLine("REPORT,${r.id},$safeGroup,${r.reason},${r.status},0,0,0,0,0")
        }
        return sb.toString()
    }

    private companion object {
        const val TAG = "ChatmiVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
