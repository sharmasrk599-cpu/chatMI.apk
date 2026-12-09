package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GroupMember
import com.example.data.GroupMessage
import com.example.data.GroupRepository
import com.example.data.MessageReceipt
import com.example.data.PreparedAttachment
import com.example.data.PublicProfile
import com.example.data.SocialGroup
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.extractFirestoreRootError
import com.google.firebase.Timestamp
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class GroupChatViewModel(
    private val groupRepo: GroupRepository,
    val groupId: String,
    val currentUserId: String
) : ViewModel() {

    private val _memberLimit = MutableStateFlow(40L)
    private val _messageLimit = MutableStateFlow(60L)
    private val _selectedReceiptMessageId = MutableStateFlow<String?>(null)
    private val _receiptLimit = MutableStateFlow(40L)

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _uploadStatus = MutableStateFlow<String?>(null)
    val uploadStatus: StateFlow<String?> = _uploadStatus.asStateFlow()

    private val _isUpdatingChatLock = MutableStateFlow(false)
    val isUpdatingChatLock: StateFlow<Boolean> = _isUpdatingChatLock.asStateFlow()

    // Track already-marked delivered/read message IDs in-session to avoid redundant Firestore reads/writes
    private val markedDeliveredIds = mutableSetOf<String>()
    private val checkedReceiptIds = mutableSetOf<String>()

    private val _myReadMessageIds = MutableStateFlow<Set<String>>(emptySet())
    val myReadMessageIds: StateFlow<Set<String>> = _myReadMessageIds.asStateFlow()

    private val _isSyncingReadStatus = MutableStateFlow(false)
    val isSyncingReadStatus: StateFlow<Boolean> = _isSyncingReadStatus.asStateFlow()

    val groupState: StateFlow<UiState<SocialGroup>> = groupRepo.observeGroup(groupId)
        .map<SocialGroup?, UiState<SocialGroup>> { g ->
            if (g != null) UiState.Success(g) else UiState.Error("Group not found")
        }
        .catch { error ->
            val root = extractFirestoreRootError(error) ?: throw error
            Log.w(TAG, "Group stream error", root)
            emit(UiState.Error(root.message ?: "Unable to load group"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val myMemberState: StateFlow<GroupMember?> = groupRepo.observeMyMemberRecord(groupId, currentUserId)
        .catch { error ->
            val root = extractFirestoreRootError(error) ?: throw error
            Log.w(TAG, "Member record error", root)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val activeMembersState: StateFlow<List<GroupMember>> = _memberLimit
        .flatMapLatest { limit -> groupRepo.observeMembersByStatus(groupId, "ACTIVE", limit) }
        .catch { error ->
            val root = extractFirestoreRootError(error) ?: throw error
            Log.w(TAG, "Active members error", root)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val pendingMembersState: StateFlow<List<GroupMember>> = groupRepo.observeMembersByStatus(groupId, "PENDING", 50L)
        .catch { error ->
            val root = extractFirestoreRootError(error) ?: throw error
            Log.w(TAG, "Pending members error", root)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val messagesState: StateFlow<UiState<List<GroupMessage>>> = _messageLimit
        .flatMapLatest { limit -> groupRepo.observeMessages(groupId, limit) }
        .map<List<GroupMessage>, UiState<List<GroupMessage>>> { UiState.Success(it) }
        .catch { error ->
            val root = extractFirestoreRootError(error) ?: throw error
            Log.w(TAG, "Messages stream error", root)
            emit(UiState.Error(root.message ?: "Unable to load messages"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val selectedReceiptsState: StateFlow<UiState<List<MessageReceipt>>> = _selectedReceiptMessageId
        .flatMapLatest { msgId ->
            if (msgId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                _receiptLimit.flatMapLatest { limit ->
                    groupRepo.observeMessageReceipts(groupId, msgId, limit)
                        .map<List<MessageReceipt>, UiState<List<MessageReceipt>>> { UiState.Success(it) }
                        .catch { error ->
                            val root = extractFirestoreRootError(error) ?: throw error
                            emit(UiState.Error(root.message ?: "Unable to load read receipts"))
                        }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    init {
        viewModelScope.launch {
            messagesState.collect { state ->
                val loadedMessages = (state as? UiState.Success)?.data ?: return@collect
                val uncheckedIds = loadedMessages
                    .filter { it.id.isNotBlank() && it.senderId != currentUserId && !it.deleted }
                    .map { it.id }
                    .filter { checkedReceiptIds.add(it) }
                if (uncheckedIds.isNotEmpty()) {
                    _isSyncingReadStatus.value = true
                    try {
                        val fetchedReadIds = groupRepo.fetchUserReadMessageIds(
                            groupId = groupId,
                            messageIds = uncheckedIds,
                            userId = currentUserId
                        )
                        if (fetchedReadIds.isNotEmpty()) {
                            _myReadMessageIds.value = _myReadMessageIds.value + fetchedReadIds
                        }
                    } finally {
                        _isSyncingReadStatus.value = false
                    }
                }
            }
        }
    }

    fun mergeLocalCachedReadIds(cachedIds: Set<String>) {
        if (cachedIds.isNotEmpty()) {
            _myReadMessageIds.value = _myReadMessageIds.value + cachedIds
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun loadMoreMessages() {
        _messageLimit.value += 50L
    }

    fun loadMoreMembers() {
        _memberLimit.value += 40L
    }

    fun selectMessageForReceipts(messageId: String) {
        _receiptLimit.value = 40L
        _selectedReceiptMessageId.value = messageId
    }

    fun loadMoreReceipts() {
        _receiptLimit.value += 40L
    }

    fun sendMessage(
        senderProfile: UserProfile,
        contentType: String,
        text: String,
        formattedStyle: String = "NORMAL",
        replyTo: GroupMessage? = null,
        forwardedFromGroup: String? = null,
        attachment: PreparedAttachment? = null,
        attachmentUrl: String? = null,
        pinned: Boolean = false,
        urgent: Boolean = false,
        scheduledFor: Timestamp? = null,
        onSent: () -> Unit = {}
    ) {
        val group = (groupState.value as? UiState.Success)?.data ?: return
        val role = myMemberState.value?.role ?: "MEMBER"
        viewModelScope.launch {
            _isSending.value = true
            if (attachment != null) {
                _uploadStatus.value = "Uploading ${attachment.fileName}..."
            }
            val res = groupRepo.sendMessage(
                group = group,
                senderProfile = senderProfile,
                senderRole = role,
                contentType = contentType,
                text = text,
                formattedStyle = formattedStyle,
                replyTo = replyTo,
                forwardedFromGroup = forwardedFromGroup,
                attachment = attachment,
                attachmentUrl = attachmentUrl,
                pinned = pinned,
                urgent = urgent,
                scheduledFor = scheduledFor,
                onUploadProgress = { frac ->
                    val pct = (frac * 100f).toInt().coerceIn(1, 100)
                    _uploadStatus.value = "Uploading ${attachment?.fileName ?: "file"} ($pct%)..."
                }
            )
            _uploadStatus.value = null
            _isSending.value = false
            res.onSuccess { onSent() }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to send message" }
        }
    }

    suspend fun ensureAttachmentFile(
        context: Context,
        message: GroupMessage,
        onProgress: (Float) -> Unit = {}
    ): Result<File> {
        return groupRepo.ensureAttachmentCached(context, groupId, message, onProgress)
    }

    fun ensureInviteCodeSynced(group: SocialGroup) {
        viewModelScope.launch {
            groupRepo.ensureInviteCodeSynced(group)
        }
    }

    /**
     * Records DELIVERED when a message appears in the viewport.
     * Unopened messages intentionally remain UNREAD until the user explicitly opens them.
     */
    fun markMessageDisplayedAsRead(
        message: GroupMessage,
        userName: String,
        readReceiptsEnabled: Boolean
    ) {
        if (message.id.isBlank() || message.senderId == currentUserId || message.deleted) return
        if (message.id in _myReadMessageIds.value) return
        if (!markedDeliveredIds.add(message.id)) return
        viewModelScope.launch {
            groupRepo.recordReceiptInteraction(
                groupId = groupId,
                messageId = message.id,
                userName = userName,
                interaction = "DELIVERED",
                progressPercent = 0,
                readReceiptsEnabled = readReceiptsEnabled
            )
        }
    }

    /**
     * Marks a message as READ when the user explicitly opens it.
     * Updates per-user read state immediately and persists to Firestore receipts.
     */
    fun markMessageOpenedAsRead(
        message: GroupMessage,
        userName: String,
        readReceiptsEnabled: Boolean
    ) {
        if (message.id.isBlank() || message.senderId == currentUserId) return
        val wasAlreadyRead = message.id in _myReadMessageIds.value
        _myReadMessageIds.value = _myReadMessageIds.value + message.id
        if (wasAlreadyRead) return
        viewModelScope.launch {
            groupRepo.recordReceiptInteraction(
                groupId = groupId,
                messageId = message.id,
                userName = userName,
                interaction = "READ",
                progressPercent = 100,
                readReceiptsEnabled = readReceiptsEnabled
            )
        }
    }

    fun markAllUnreadAsRead(
        unreadMessages: List<GroupMessage>,
        userName: String,
        readReceiptsEnabled: Boolean
    ) {
        val targets = unreadMessages.filter {
            it.id.isNotBlank() && it.senderId != currentUserId && !it.deleted && it.id !in _myReadMessageIds.value
        }
        if (targets.isEmpty()) return
        _myReadMessageIds.value = _myReadMessageIds.value + targets.map { it.id }
        viewModelScope.launch {
            targets.forEach { msg ->
                groupRepo.recordReceiptInteraction(
                    groupId = groupId,
                    messageId = msg.id,
                    userName = userName,
                    interaction = "READ",
                    progressPercent = 100,
                    readReceiptsEnabled = readReceiptsEnabled
                )
            }
        }
    }

    fun recordMediaOrDocInteraction(
        messageId: String,
        userName: String,
        interaction: String,
        progressPercent: Int = 100
    ) {
        if (interaction in com.example.data.GroupMessageCategoryHelper.READ_RECEIPT_STATUSES && messageId.isNotBlank()) {
            _myReadMessageIds.value = _myReadMessageIds.value + messageId
        }
        viewModelScope.launch {
            groupRepo.recordReceiptInteraction(
                groupId = groupId,
                messageId = messageId,
                userName = userName,
                interaction = interaction,
                progressPercent = progressPercent,
                readReceiptsEnabled = true
            )
        }
    }

    fun sendUnreadReminders(message: GroupMessage, readers: List<MessageReceipt>) {
        val group = (groupState.value as? UiState.Success)?.data ?: return
        val readerIds = readers.filter { it.readAt != null || it.status != "DELIVERED" }.map { it.userId }.toSet()
        val unreadMembers = activeMembersState.value.filter { it.userId !in readerIds && it.userId != currentUserId }
        if (unreadMembers.isEmpty()) {
            _actionMessage.value = "All loaded members have already read this announcement."
            return
        }
        viewModelScope.launch {
            groupRepo.sendUnreadAnnouncementReminders(groupId, group.name, message, unreadMembers)
                .onSuccess { count -> _actionMessage.value = "Sent reminder to $count unread member(s)." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to send reminders" }
        }
    }

    fun approveRequest(member: GroupMember) {
        val group = (groupState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            groupRepo.approveMemberRequest(group, member)
                .onSuccess { _actionMessage.value = "${member.displayName} approved" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Approval failed" }
        }
    }

    fun rejectRequest(member: GroupMember) {
        viewModelScope.launch {
            groupRepo.updateMemberRoleOrStatus(groupId, member.userId, "MEMBER", "REMOVED")
                .onSuccess { _actionMessage.value = "Request rejected" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Rejection failed" }
        }
    }

    fun changeMemberRole(member: GroupMember, newRole: String) {
        viewModelScope.launch {
            groupRepo.updateMemberRoleOrStatus(groupId, member.userId, newRole, member.status)
                .onSuccess { _actionMessage.value = "${member.displayName} is now $newRole" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Role update failed" }
        }
    }

    fun updateMultipleGroupAdmins(
        roleUpdates: Map<GroupMember, String>,
        onDone: () -> Unit = {}
    ) {
        if (roleUpdates.isEmpty()) {
            onDone()
            return
        }
        viewModelScope.launch {
            var updatedCount = 0
            var failedCount = 0
            roleUpdates.forEach { (member, targetRole) ->
                if (member.role != "OWNER" && member.role != targetRole) {
                    val res = groupRepo.updateMemberRoleOrStatus(
                        groupId = groupId,
                        targetUserId = member.userId,
                        newRole = targetRole,
                        newStatus = member.status
                    )
                    if (res.isSuccess) updatedCount++ else failedCount++
                }
            }
            _actionMessage.value = when {
                updatedCount > 0 && failedCount == 0 ->
                    "Updated $updatedCount Group Admin ${if (updatedCount == 1) "setting" else "settings"}"
                updatedCount > 0 && failedCount > 0 ->
                    "Updated $updatedCount member(s); $failedCount could not be updated"
                failedCount > 0 ->
                    "Unable to update group admin roles"
                else -> "No admin changes needed"
            }
            onDone()
        }
    }

    fun removeOrBlockMember(member: GroupMember, block: Boolean) {
        viewModelScope.launch {
            val status = if (block) "BLOCKED" else "REMOVED"
            groupRepo.updateMemberRoleOrStatus(groupId, member.userId, "MEMBER", status)
                .onSuccess { _actionMessage.value = if (block) "${member.displayName} blocked" else "${member.displayName} removed" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Action failed" }
        }
    }

    fun inviteMemberFromDirectory(profile: PublicProfile, inviterProfile: UserProfile) {
        val group = (groupState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            groupRepo.inviteUserToGroup(group, profile, inviterProfile)
                .onSuccess { _actionMessage.value = "Invitation sent to ${profile.displayName}" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Unable to invite user" }
        }
    }

    fun addMemberFromDirectory(profile: PublicProfile) {
        val group = (groupState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            groupRepo.addMemberFromDirectory(group, profile)
                .onSuccess { _actionMessage.value = "Added ${profile.displayName} to group" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Unable to add member" }
        }
    }

    fun updateGroupSettings(
        name: String,
        description: String,
        rulesText: String,
        postingMode: String,
        approvalRequired: Boolean,
        allowReplies: Boolean,
        allowDownloads: Boolean,
        inviteEnabled: Boolean,
        regenerateCode: Boolean = false
    ) {
        val group = (groupState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            groupRepo.updateGroupSettings(
                group, name, description, rulesText, postingMode,
                approvalRequired, allowReplies, allowDownloads, inviteEnabled, regenerateCode
            ).onSuccess {
                _actionMessage.value = if (regenerateCode) "New invite code generated" else "Group settings updated"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to update settings"
            }
        }
    }

    fun toggleGroupChatBoxOpen(openForAllMembers: Boolean, isHindi: Boolean = false) {
        if (_isUpdatingChatLock.value) return
        viewModelScope.launch {
            _isUpdatingChatLock.value = true
            groupRepo.setGroupChatOpen(groupId, openForAllMembers)
                .onSuccess {
                    _actionMessage.value = if (openForAllMembers) {
                        if (isHindi) {
                            "चैट बॉक्स खोल दिया गया — अब सभी मेंबर्स मैसेज भेज सकते हैं।"
                        } else {
                            "Chat box OPENED — all group members can send messages."
                        }
                    } else {
                        if (isHindi) {
                            "चैट बॉक्स बंद कर दिया गया — अब केवल ग्रुप एडमिन मैसेज भेज सकते हैं।"
                        } else {
                            "Chat box CLOSED — only Group Admins can send messages."
                        }
                    }
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Unable to update chat box status"
                }
            _isUpdatingChatLock.value = false
        }
    }

    fun toggleMute(muted: Boolean, urgentOnly: Boolean) {
        viewModelScope.launch {
            groupRepo.toggleGroupMute(groupId, muted, urgentOnly)
                .onSuccess { _actionMessage.value = if (muted) "Group muted" else "Notifications unmuted" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update mute" }
        }
    }

    fun pinMessage(message: GroupMessage, pin: Boolean) {
        viewModelScope.launch {
            groupRepo.pinMessage(groupId, message, pin)
                .onSuccess { _actionMessage.value = if (pin) "Message pinned" else "Message unpinned" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update pin" }
        }
    }

    fun deleteSelectedMessages(messageIds: List<String>, onDone: (Int) -> Unit = {}) {
        val uniqueIds = messageIds.distinct().filter { it.isNotBlank() }
        if (uniqueIds.isEmpty()) {
            _actionMessage.value = "Please select at least one post to delete"
            return
        }
        viewModelScope.launch {
            var deletedCount = 0
            var failedCount = 0
            uniqueIds.forEach { msgId ->
                val res = groupRepo.softDeleteMessage(groupId, msgId)
                if (res.isSuccess) deletedCount++ else failedCount++
            }
            _actionMessage.value = when {
                deletedCount > 0 && failedCount == 0 ->
                    "Deleted $deletedCount selected ${if (deletedCount == 1) "post" else "posts"}"
                deletedCount > 0 && failedCount > 0 ->
                    "Deleted $deletedCount selected post(s); $failedCount could not be deleted"
                else -> "Only your own posts (or moderator posts) can be deleted"
            }
            onDone(deletedCount)
        }
    }

    fun leaveGroup(onLeft: () -> Unit) {
        viewModelScope.launch {
            groupRepo.leaveGroup(groupId)
                .onSuccess {
                    _actionMessage.value = "Left group"
                    onLeft()
                }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to leave group" }
        }
    }

    private companion object {
        const val TAG = "GroupChatVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
