package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.BuildConfig
import com.example.auth.performSignOut
import com.example.data.GroupMessage
import com.example.data.LocalNotificationHelper
import com.example.data.TermsAcceptanceState
import com.example.data.TermsAndConditionsStore
import com.example.data.UiState
import com.example.data.WallpaperTarget
import com.example.i18n.stringsFor
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.TermsAndConditionsDialog
import com.example.ui.viewmodel.ChatmiViewModel
import com.example.ui.viewmodel.GroupChatViewModel
import kotlinx.coroutines.launch

sealed interface AppSubScreen {
    data object CreateGroup : AppSubScreen
    data class GroupChat(val groupId: String, val showInviteOnOpen: Boolean = false) : AppSubScreen
    data class GroupDetails(val groupId: String) : AppSubScreen
    data class ReadReceipts(val groupId: String, val message: GroupMessage) : AppSubScreen
    data object GlobalSearch : AppSubScreen
    data class MemberContacts(val targetGroup: com.example.data.SocialGroup? = null, val initialTab: Int = 0) : AppSubScreen
    data object BulkMessage : AppSubScreen
    data object AdminDashboard : AppSubScreen
    data object Settings : AppSubScreen
    data object PrivacyPolicy : AppSubScreen
    data object LegalHelp : AppSubScreen
    data class WallpaperStudio(val initialTarget: WallpaperTarget = WallpaperTarget.HOME) : AppSubScreen
    data object QrScanner : AppSubScreen
    data object Notifications : AppSubScreen
    data class HdVideoCall(
        val groupId: String,
        val roomTitle: String,
        val isDirectCall: Boolean = false
    ) : AppSubScreen
}

private data class NavDestination(
    val index: Int,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

@Composable
fun MainShellScreen(
    chatmiVm: ChatmiViewModel,
    pendingInviteCode: String? = null,
    onConsumeInviteCode: () -> Unit = {},
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val termsStore = remember(context) { TermsAndConditionsStore(context.applicationContext) }
    val termsState by termsStore.acceptanceFlow.collectAsStateWithLifecycle(initialValue = null)
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by chatmiVm.userProfileState.collectAsStateWithLifecycle()
    val settings by chatmiVm.settingsState.collectAsStateWithLifecycle()
    val wallpaperConfig by chatmiVm.wallpaperConfigState.collectAsStateWithLifecycle()
    val membershipsState by chatmiVm.membershipsState.collectAsStateWithLifecycle()
    val unreadGroupDashboard by chatmiVm.unreadGroupDashboardState.collectAsStateWithLifecycle()
    val invitationsState by chatmiVm.invitationsState.collectAsStateWithLifecycle()
    val notificationsState by chatmiVm.notificationsState.collectAsStateWithLifecycle()
    val platformConfig by chatmiVm.platformConfigState.collectAsStateWithLifecycle()
    val publicDirectory by chatmiVm.publicDirectoryState.collectAsStateWithLifecycle()
    val myReports by chatmiVm.myReportsState.collectAsStateWithLifecycle()
    val bulkCampaignState by chatmiVm.bulkMessageState.collectAsStateWithLifecycle()
    val bulkQuotaRemaining by chatmiVm.bulkQuotaRemaining.collectAsStateWithLifecycle()
    val toastMessage by chatmiVm.toastMessage.collectAsStateWithLifecycle()
    val isBusy by chatmiVm.busy.collectAsStateWithLifecycle()

    val strings = stringsFor(settings.language)
    val currentProfile = (profileState as? UiState.Success)?.data ?: chatmiVm.currentProfileOrDefault()
    val memberships = (membershipsState as? UiState.Success)?.data.orEmpty()
    val invitations = (invitationsState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val unreadNotificationsCount = notifications.count { !it.read }

    LaunchedEffect(memberships) {
        if (memberships.isNotEmpty()) {
            chatmiVm.hydrateLocalReadCacheForGroups(context, memberships)
        }
    }

    // Open Messages tab (index 2) by default right after Sign In instead of Home
    var selectedTab by remember { mutableIntStateOf(2) }
    val backStack = remember { mutableStateListOf<AppSubScreen>() }
    val seenNotifIds = remember { mutableSetOf<String>() }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var autoStartUpdateDialog by remember { mutableStateOf(false) }
    var lastNotifiedUpdateCode by remember { mutableIntStateOf(BuildConfig.VERSION_CODE) }

    // Surface Snackbars cleanly
    LaunchedEffect(toastMessage) {
        if (!toastMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(toastMessage!!)
            chatmiVm.clearToast()
        }
    }

    // Automatically process incoming deep link invite codes (from scanning QR codes with phone camera)
    LaunchedEffect(pendingInviteCode) {
        val code = pendingInviteCode
        if (!code.isNullOrBlank()) {
            onConsumeInviteCode()
            chatmiVm.joinByInviteCode(code) { activeId ->
                backStack.clear()
                backStack.add(AppSubScreen.GroupChat(activeId))
            }
        }
    }

    val mandatoryUpdateRequired = platformConfig.forceUpdate &&
        platformConfig.hasNewerUpdate(BuildConfig.VERSION_CODE)

    // Automatically check & prompt on app startup and whenever Admin publishes a newer cloud release
    LaunchedEffect(platformConfig.latestVersionCode, platformConfig.updatePublishedAt, platformConfig.forceUpdate) {
        val cloudCode = platformConfig.latestVersionCode.toInt()
        if (platformConfig.hasNewerUpdate(BuildConfig.VERSION_CODE) &&
            (cloudCode > lastNotifiedUpdateCode || platformConfig.forceUpdate)
        ) {
            lastNotifiedUpdateCode = cloudCode
            autoStartUpdateDialog = platformConfig.autoUpdateEnabled
            showUpdateDialog = true
            LocalNotificationHelper.notifyIfPermitted(
                context = context,
                settings = settings,
                notificationId = 90000 + cloudCode,
                title = platformConfig.updateTitle.ifBlank { "Chatmi v${platformConfig.latestVersionName} Update Available" },
                body = platformConfig.updateNotes.ifBlank { "Tap to install the latest Chatmi update." },
                urgent = true,
                isAdminAlert = true
            )
        }
    }

    // Deliver local Android notifications for newly arrived unread alerts respecting quiet hours
    LaunchedEffect(notifications) {
        notifications.filter { !it.read && it.id.isNotBlank() }.forEach { notif ->
            if (seenNotifIds.add(notif.id)) {
                LocalNotificationHelper.notifyIfPermitted(
                    context = context,
                    settings = settings,
                    notificationId = notif.id.hashCode(),
                    title = notif.title,
                    body = notif.body,
                    urgent = notif.urgent,
                    isAdminAlert = notif.type in listOf("ADMIN_WARNING", "JOIN_REQUEST", "APP_UPDATE")
                )
            }
        }
    }

    val currentSubScreen = backStack.lastOrNull()
    if (currentSubScreen != null) {
        BackHandler {
            if (backStack.isNotEmpty()) {
                backStack.removeAt(backStack.lastIndex)
            }
        }
    }

    fun pushScreen(screen: AppSubScreen) {
        backStack.add(screen)
    }

    fun popScreen() {
        if (backStack.isNotEmpty()) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    // Sub-screen rendering (Create Group, Chat, Details, Read Receipts, Search, Admin, Settings, Legal)
    if (currentSubScreen != null) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { outerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(outerPadding)) {
                when (currentSubScreen) {
                    is AppSubScreen.CreateGroup -> {
                        CreateGroupScreen(
                            maxAllowedMembers = platformConfig.maxGroupMembers,
                            isBusy = isBusy,
                            strings = strings,
                            onBack = { popScreen() },
                            onCreate = { name, desc, rules, cat, pm, ap, ar, ad, disc, maxM ->
                                chatmiVm.createGroup(
                                    name, desc, rules, cat, pm, ap, ar, ad, disc, maxM
                                ) { newGroupId ->
                                    popScreen()
                                    pushScreen(AppSubScreen.GroupChat(newGroupId, showInviteOnOpen = true))
                                }
                            }
                        )
                    }
                    is AppSubScreen.GroupChat -> {
                        key(currentSubScreen.groupId) {
                            val groupVm: GroupChatViewModel = viewModel(
                                key = "group_${chatmiVm.currentUserId}_${currentSubScreen.groupId}",
                                factory = viewModelFactory {
                                    initializer {
                                        GroupChatViewModel(
                                            groupRepo = chatmiVm.groupRepo,
                                            groupId = currentSubScreen.groupId,
                                            currentUserId = chatmiVm.currentUserId
                                        )
                                    }
                                }
                            )
                            val gState by groupVm.groupState.collectAsStateWithLifecycle()
                            val myMem by groupVm.myMemberState.collectAsStateWithLifecycle()
                            val msgState by groupVm.messagesState.collectAsStateWithLifecycle()
                            val sending by groupVm.isSending.collectAsStateWithLifecycle()
                            val uploadStatus by groupVm.uploadStatus.collectAsStateWithLifecycle()
                            val actionMsg by groupVm.actionMessage.collectAsStateWithLifecycle()

                            LaunchedEffect(actionMsg) {
                                if (!actionMsg.isNullOrBlank()) {
                                    chatmiVm.showToast(actionMsg!!)
                                    groupVm.clearActionMessage()
                                }
                            }

                            GroupChatScreen(
                                groupVm = groupVm,
                                groupState = gState,
                                myMember = myMem,
                                messagesState = msgState,
                                userProfile = currentProfile,
                                userSettings = settings,
                                wallpaperConfig = wallpaperConfig,
                                platformConfig = platformConfig,
                                joinedGroups = memberships,
                                isSending = sending,
                                uploadStatus = uploadStatus,
                                showInvitePopupOnOpen = currentSubScreen.showInviteOnOpen,
                                strings = strings,
                                onBack = { popScreen() },
                                onOpenGroupDetails = { pushScreen(AppSubScreen.GroupDetails(currentSubScreen.groupId)) },
                                onOpenAddFromContacts = {
                                    val grp = (gState as? UiState.Success)?.data
                                    pushScreen(AppSubScreen.MemberContacts(targetGroup = grp, initialTab = 0))
                                },
                                onStartHdVideoCall = { gId, title, isDirect ->
                                    pushScreen(AppSubScreen.HdVideoCall(gId, title, isDirect))
                                },
                                onOpenWallpaperStudio = { pushScreen(AppSubScreen.WallpaperStudio(WallpaperTarget.CHAT)) },
                                onOpenReadReceipts = { msg ->
                                    groupVm.selectMessageForReceipts(msg.id)
                                    pushScreen(AppSubScreen.ReadReceipts(currentSubScreen.groupId, msg))
                                },
                                onForwardToGroup = { targetGroupId, msg ->
                                    val targetMembership = memberships.find { it.groupId == targetGroupId }
                                    val srcGroupName = (gState as? UiState.Success)?.data?.name ?: "Group"
                                    scope.launch {
                                        val targetGroup = com.example.data.SocialGroup(
                                            id = targetGroupId,
                                            name = targetMembership?.groupName ?: "Group",
                                            memberCount = targetMembership?.memberCount ?: 1L
                                        )
                                        chatmiVm.groupRepo.sendMessage(
                                            group = targetGroup,
                                            senderProfile = currentProfile,
                                            senderRole = targetMembership?.role ?: "MEMBER",
                                            contentType = "TEXT",
                                            text = msg.text.ifBlank { msg.attachmentName },
                                            forwardedFromGroup = srcGroupName
                                        ).onSuccess {
                                            chatmiVm.showToast("Forwarded to ${targetGroup.name}")
                                        }.onFailure {
                                            chatmiVm.showToast(it.localizedMessage ?: "Forward failed")
                                        }
                                    }
                                },
                                onReportMessage = { gId, gName, msg, reason, details ->
                                    chatmiVm.submitReport(gId, gName, msg.id, msg.senderId, msg.senderName, reason, details)
                                },
                                onShowFeedback = { chatmiVm.showToast(it) }
                            )
                        }
                    }
                    is AppSubScreen.GroupDetails -> {
                        key(currentSubScreen.groupId) {
                            val groupVm: GroupChatViewModel = viewModel(
                                key = "group_${chatmiVm.currentUserId}_${currentSubScreen.groupId}",
                                factory = viewModelFactory {
                                    initializer {
                                        GroupChatViewModel(
                                            groupRepo = chatmiVm.groupRepo,
                                            groupId = currentSubScreen.groupId,
                                            currentUserId = chatmiVm.currentUserId
                                        )
                                    }
                                }
                            )
                            val gState by groupVm.groupState.collectAsStateWithLifecycle()
                            val myMem by groupVm.myMemberState.collectAsStateWithLifecycle()
                            val activeMems by groupVm.activeMembersState.collectAsStateWithLifecycle()
                            val pendingMems by groupVm.pendingMembersState.collectAsStateWithLifecycle()
                            val msgState by groupVm.messagesState.collectAsStateWithLifecycle()
                            val actionMsg by groupVm.actionMessage.collectAsStateWithLifecycle()

                            LaunchedEffect(actionMsg) {
                                if (!actionMsg.isNullOrBlank()) {
                                    chatmiVm.showToast(actionMsg!!)
                                    groupVm.clearActionMessage()
                                }
                            }

                            val currentMembership = memberships.find { it.groupId == currentSubScreen.groupId }
                            GroupDetailsScreen(
                                groupVm = groupVm,
                                groupState = gState,
                                myMember = myMem,
                                initialUrgentOnly = currentMembership?.urgentOnly ?: false,
                                activeMembers = activeMems,
                                pendingMembers = pendingMems,
                                messagesState = msgState,
                                publicDirectory = publicDirectory,
                                userProfile = currentProfile,
                                strings = strings,
                                onBack = { popScreen() },
                                onLeftGroup = {
                                    backStack.clear()
                                    selectedTab = 1
                                },
                                onOpenGroupContactPicker = { grp ->
                                    pushScreen(AppSubScreen.MemberContacts(targetGroup = grp, initialTab = 0))
                                },
                                onStartDirectChat = { targetProfile ->
                                    chatmiVm.startDirectChat(targetProfile) { chatId ->
                                        pushScreen(AppSubScreen.GroupChat(chatId))
                                    }
                                },
                                onShowFeedback = { chatmiVm.showToast(it) }
                            )
                        }
                    }
                    is AppSubScreen.ReadReceipts -> {
                        key("${currentSubScreen.groupId}_${currentSubScreen.message.id}") {
                            val groupVm: GroupChatViewModel = viewModel(
                                key = "group_${chatmiVm.currentUserId}_${currentSubScreen.groupId}",
                                factory = viewModelFactory {
                                    initializer {
                                        GroupChatViewModel(
                                            groupRepo = chatmiVm.groupRepo,
                                            groupId = currentSubScreen.groupId,
                                            currentUserId = chatmiVm.currentUserId
                                        )
                                    }
                                }
                            )
                            LaunchedEffect(currentSubScreen.message.id) {
                                groupVm.selectMessageForReceipts(currentSubScreen.message.id)
                            }
                            val receiptsState by groupVm.selectedReceiptsState.collectAsStateWithLifecycle()
                            val activeMems by groupVm.activeMembersState.collectAsStateWithLifecycle()
                            val myMem by groupVm.myMemberState.collectAsStateWithLifecycle()
                            val msgList by groupVm.messagesState.collectAsStateWithLifecycle()
                            val latestMessage = (msgList as? UiState.Success)?.data
                                ?.find { it.id == currentSubScreen.message.id } ?: currentSubScreen.message
                            val actionMsg by groupVm.actionMessage.collectAsStateWithLifecycle()

                            LaunchedEffect(actionMsg) {
                                if (!actionMsg.isNullOrBlank()) {
                                    chatmiVm.showToast(actionMsg!!)
                                    groupVm.clearActionMessage()
                                }
                            }

                            ReadReceiptsScreen(
                                message = latestMessage,
                                receiptsState = receiptsState,
                                activeMembers = activeMems,
                                canSendReminders = myMem?.canManageGroup() == true || currentProfile.hasAdminAccess(),
                                strings = strings,
                                onBack = { popScreen() },
                                onLoadMoreReceipts = { groupVm.loadMoreReceipts() },
                                onSendUnreadReminder = { readers ->
                                    groupVm.sendUnreadReminders(latestMessage, readers)
                                }
                            )
                        }
                    }
                    is AppSubScreen.GlobalSearch -> {
                        GlobalSearchScreen(
                            memberships = memberships,
                            invitations = invitations,
                            directoryUsers = publicDirectory,
                            strings = strings,
                            onBack = { popScreen() },
                            onOpenGroup = { gId -> pushScreen(AppSubScreen.GroupChat(gId)) },
                            onAcceptInvitation = { invite ->
                                chatmiVm.acceptInvitation(invite) { activeId ->
                                    pushScreen(AppSubScreen.GroupChat(activeId))
                                }
                            },
                            onShowFeedback = { chatmiVm.showToast(it) }
                        )
                    }
                    is AppSubScreen.MemberContacts -> {
                        MemberContactsScreen(
                            currentProfile = currentProfile,
                            directoryUsers = publicDirectory,
                            memberships = memberships,
                            targetGroup = currentSubScreen.targetGroup,
                            initialTab = currentSubScreen.initialTab,
                            isBusy = isBusy,
                            onBack = { popScreen() },
                            onEditMyProfile = {
                                backStack.clear()
                                selectedTab = 4
                            },
                            onStartDirectChat = { targetProfile ->
                                chatmiVm.startDirectChat(targetProfile) { chatId ->
                                    pushScreen(AppSubScreen.GroupChat(chatId))
                                }
                            },
                            onStartHdVideoCall = { targetProfile ->
                                chatmiVm.startDirectChat(targetProfile) { chatId ->
                                    pushScreen(
                                        AppSubScreen.HdVideoCall(
                                            groupId = chatId,
                                            roomTitle = targetProfile.displayName.ifBlank { "Chatmi Member" },
                                            isDirectCall = true
                                        )
                                    )
                                }
                            },
                            onAddOrInviteToGroup = { groupId, targetProfile, directAdd ->
                                chatmiVm.addOrInviteContactToGroup(groupId, targetProfile, directAdd)
                            },
                            onLoadGroupForInvite = { groupId, onLoaded ->
                                chatmiVm.loadGroupForInvite(groupId, onLoaded)
                            },
                            onOpenBulkMessage = { pushScreen(AppSubScreen.BulkMessage) },
                            onShowFeedback = { chatmiVm.showToast(it) }
                        )
                    }
                    is AppSubScreen.BulkMessage -> {
                        BulkMessageScreen(
                            currentProfile = currentProfile,
                            directoryUsers = publicDirectory,
                            campaignState = bulkCampaignState,
                            quotaRemaining = bulkQuotaRemaining,
                            isHindi = settings.language == "hi",
                            onBack = { popScreen() },
                            onRefreshQuota = { chatmiVm.refreshBulkQuota() },
                            onSendToAll = { recipients, msg, onStarted ->
                                chatmiVm.startBulkPrivateMessage(
                                    recipients = recipients,
                                    messageText = msg,
                                    isHindi = settings.language == "hi",
                                    onStarted = onStarted
                                )
                            },
                            onRetryFailed = {
                                chatmiVm.retryFailedBulkMessages(isHindi = settings.language == "hi")
                            },
                            onStopSending = { chatmiVm.cancelBulkMessageSending() },
                            onResetCampaign = { chatmiVm.resetBulkMessageCampaign() },
                            onOpenPrivateChat = { chatId -> pushScreen(AppSubScreen.GroupChat(chatId)) },
                            onShowFeedback = { chatmiVm.showToast(it) }
                        )
                    }
                    is AppSubScreen.AdminDashboard -> {
                        val adminUsers by chatmiVm.adminUsersState.collectAsStateWithLifecycle()
                        val adminGroups by chatmiVm.adminGroupsState.collectAsStateWithLifecycle()
                        val adminReports by chatmiVm.adminReportsState.collectAsStateWithLifecycle()
                        val adminAppInstalls by chatmiVm.adminAppInstallsState.collectAsStateWithLifecycle()
                        AdminDashboardScreen(
                            currentUserId = currentProfile.userId,
                            usersState = adminUsers,
                            groupsState = adminGroups,
                            reportsState = adminReports,
                            appInstallsState = adminAppInstalls,
                            platformConfig = platformConfig,
                            isBusy = isBusy,
                            strings = strings,
                            buildCsvReport = chatmiVm::buildAdminCsvReport,
                            onBack = { popScreen() },
                            onOpenGroup = { gId -> pushScreen(AppSubScreen.GroupChat(gId)) },
                            onUpdateUser = { uId, role, status -> chatmiVm.adminUpdateUser(uId, role, status) },
                            onWarnUser = { uId, title, body -> chatmiVm.adminWarnUser(uId, title, body) },
                            onDeleteGroup = { gId -> chatmiVm.adminDeleteGroup(gId) },
                            onResolveReport = { rId, st, note -> chatmiVm.adminResolveReport(rId, st, note) },
                            onSavePlatformConfig = { mf, mm, bw, ap -> chatmiVm.adminSaveConfig(mf, mm, bw, ap) },
                            onPublishAppUpdate = { code, name, title, notes, url, force, autoUpd, notifyUsers, targetGroups ->
                                chatmiVm.adminPublishAppUpdate(code, name, title, notes, url, force, autoUpd, notifyUsers, targetGroups)
                            },
                            onShowFeedback = { chatmiVm.showToast(it) }
                        )
                    }
                    is AppSubScreen.Settings -> {
                        SettingsScreen(
                            settings = settings,
                            userEmail = currentProfile.email,
                            wallpaperConfig = wallpaperConfig,
                            platformConfig = platformConfig,
                            blockedUserIds = currentProfile.blockedUserIds,
                            strings = strings,
                            onBack = { popScreen() },
                            onUpdateSettings = { chatmiVm.updateSettings(it) },
                            onOpenWallpaperStudio = { target -> pushScreen(AppSubScreen.WallpaperStudio(target)) },
                            onOpenPrivacyPolicy = { pushScreen(AppSubScreen.PrivacyPolicy) },
                            onOpenLegalHelp = { pushScreen(AppSubScreen.LegalHelp) },
                            onCheckForUpdates = { showUpdateDialog = true },
                            onUnblockUser = { chatmiVm.toggleBlockUser(it) },
                            onShowFeedback = { chatmiVm.showToast(it) }
                        )
                    }
                    is AppSubScreen.PrivacyPolicy -> {
                        PrivacyPolicyScreen(
                            initialHindi = settings.language == "hi",
                            onBack = { popScreen() },
                            onShowFeedback = { chatmiVm.showToast(it) }
                        )
                    }
                    is AppSubScreen.LegalHelp -> {
                        LegalAndHelpScreen(
                            myReports = myReports,
                            isHindi = settings.language == "hi",
                            strings = strings,
                            onBack = { popScreen() },
                            onOpenPrivacyPolicy = { pushScreen(AppSubScreen.PrivacyPolicy) },
                            onShowFeedback = { chatmiVm.showToast(it) }
                        )
                    }
                    is AppSubScreen.WallpaperStudio -> {
                        WallpaperStudioScreen(
                            initialTarget = currentSubScreen.initialTarget,
                            config = wallpaperConfig,
                            isHindi = settings.language == "hi",
                            onBack = { popScreen() },
                            onSelectPreset = { target, preset ->
                                chatmiVm.selectWallpaperPreset(target, preset)
                            },
                            onUpdateDimOpacity = { target, opacity ->
                                chatmiVm.updateWallpaperDim(target, opacity)
                            },
                            onPickCustomPhoto = { target, uri ->
                                chatmiVm.saveCustomWallpaperPhoto(target, uri)
                            },
                            onApplyToBoth = { id, path, dim ->
                                chatmiVm.applyWallpaperToBoth(id, path, dim)
                            },
                            onResetDefaults = {
                                chatmiVm.resetWallpapers()
                            }
                        )
                    }
                    is AppSubScreen.QrScanner -> {
                        QrScannerScreen(
                            onBack = { popScreen() },
                            onCodeScanned = { code ->
                                popScreen()
                                chatmiVm.joinByInviteCode(code) { activeId ->
                                    pushScreen(AppSubScreen.GroupChat(activeId))
                                }
                            },
                            onShowFeedback = { chatmiVm.showToast(it) }
                        )
                    }
                    is AppSubScreen.Notifications -> {
                        NotificationsScreen(
                            notificationsState = notificationsState,
                            strings = strings,
                            onBack = { popScreen() },
                            onMarkRead = { chatmiVm.markNotificationRead(it) },
                            onMarkAllRead = { chatmiVm.markAllNotificationsRead(it) },
                            onOpenGroup = { gId -> pushScreen(AppSubScreen.GroupChat(gId)) },
                            onOpenAppUpdate = { showUpdateDialog = true }
                        )
                    }
                    is AppSubScreen.HdVideoCall -> {
                        HdVideoCallScreen(
                            groupId = currentSubScreen.groupId,
                            roomTitle = currentSubScreen.roomTitle,
                            callerName = currentProfile.displayName.ifBlank { "Member" },
                            callerPhotoUrl = currentProfile.photoUrl,
                            isDirectCall = currentSubScreen.isDirectCall,
                            onEndCall = { popScreen() },
                            onShowFeedback = { chatmiVm.showToast(it) }
                        )
                    }
                }
            }
        }
        if (showUpdateDialog || mandatoryUpdateRequired) {
            AppUpdateDialog(
                config = platformConfig,
                isHindi = settings.language == "hi",
                autoStartUpdate = autoStartUpdateDialog,
                onDownloadTriggered = { chatmiVm.recordUpdateDownload() },
                onDismiss = {
                    if (!mandatoryUpdateRequired) {
                        showUpdateDialog = false
                        autoStartUpdateDialog = false
                    }
                },
                onFeedback = { chatmiVm.showToast(it) }
            )
        }
        return
    }

    // 5 Primary Tabs: Home, My Groups, Messages, Video Call, Profile
    val destinations = listOf(
        NavDestination(0, strings.navHome, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
        NavDestination(1, strings.navGroups, Icons.Filled.Groups, Icons.Outlined.Groups, "nav_groups"),
        NavDestination(2, strings.navMessages, Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_messages"),
        NavDestination(3, strings.navVideoCall, Icons.Filled.Videocam, Icons.Outlined.Videocam, "nav_video_call"),
        NavDestination(4, strings.navProfile, Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        destinations.forEach { dest ->
                            val selected = selectedTab == dest.index
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = dest.index },
                                alwaysShowLabel = true,
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                icon = {
                                    if (dest.index == 0 && unreadGroupDashboard.totalUnreadMessages > 0) {
                                        BadgedBox(badge = {
                                            Badge {
                                                Text(
                                                    text = if (unreadGroupDashboard.totalUnreadMessages > 99) "99+"
                                                    else "${unreadGroupDashboard.totalUnreadMessages}",
                                                    maxLines = 1
                                                )
                                            }
                                        }) {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        destinations.forEach { dest ->
                            val selected = selectedTab == dest.index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = dest.index },
                                icon = {
                                    if (dest.index == 0 && unreadGroupDashboard.totalUnreadMessages > 0) {
                                        BadgedBox(badge = {
                                            Badge {
                                                Text(
                                                    text = if (unreadGroupDashboard.totalUnreadMessages > 99) "99+"
                                                    else "${unreadGroupDashboard.totalUnreadMessages}",
                                                    maxLines = 1
                                                )
                                            }
                                        }) {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        0 -> HomeDashboardScreen(
                            profile = currentProfile,
                            membershipsState = membershipsState,
                            invitationsState = invitationsState,
                            unreadDashboard = unreadGroupDashboard,
                            wallpaperConfig = wallpaperConfig,
                            platformConfig = platformConfig,
                            isHindi = settings.language == "hi",
                            strings = strings,
                            onOpenGroup = { gId -> pushScreen(AppSubScreen.GroupChat(gId)) },
                            onCreateGroupClick = { pushScreen(AppSubScreen.CreateGroup) },
                            onAcceptInvitation = { invite ->
                                chatmiVm.acceptInvitation(invite) { activeId ->
                                    pushScreen(AppSubScreen.GroupChat(activeId))
                                }
                            },
                            onDeclineInvitation = { invite ->
                                chatmiVm.declineInvitation(invite)
                            },
                            onJoinByCode = { code ->
                                chatmiVm.joinByInviteCode(code) { activeId ->
                                    pushScreen(AppSubScreen.GroupChat(activeId))
                                }
                            },
                            onOpenQrScanner = { pushScreen(AppSubScreen.QrScanner) },
                            onOpenContacts = { pushScreen(AppSubScreen.MemberContacts(targetGroup = null, initialTab = 0)) },
                            onOpenBulkMessage = { pushScreen(AppSubScreen.BulkMessage) },
                            onOpenProfile = { selectedTab = 4 },
                            onOpenSearch = { pushScreen(AppSubScreen.GlobalSearch) },
                            onOpenWallpaperStudio = { pushScreen(AppSubScreen.WallpaperStudio(WallpaperTarget.HOME)) },
                            onOpenUpdateDialog = { showUpdateDialog = true },
                            onOpenAdminDashboard = { pushScreen(AppSubScreen.AdminDashboard) },
                            unreadAlertsCount = unreadNotificationsCount,
                            onOpenNotifications = { pushScreen(AppSubScreen.Notifications) }
                        )
                        1 -> MyGroupsScreen(
                            membershipsState = membershipsState,
                            strings = strings,
                            showOnlyActiveChats = false,
                            unreadDashboard = unreadGroupDashboard,
                            isHindi = settings.language == "hi",
                            onOpenGroup = { gId -> pushScreen(AppSubScreen.GroupChat(gId)) },
                            onCreateGroupClick = { pushScreen(AppSubScreen.CreateGroup) },
                            onJoinByCode = { code ->
                                chatmiVm.joinByInviteCode(code) { activeId ->
                                    pushScreen(AppSubScreen.GroupChat(activeId))
                                }
                            },
                            onOpenContacts = { pushScreen(AppSubScreen.MemberContacts(targetGroup = null, initialTab = 0)) },
                            onOpenBulkMessage = { pushScreen(AppSubScreen.BulkMessage) },
                            onOpenQrScanner = { pushScreen(AppSubScreen.QrScanner) }
                        )
                        2 -> MyGroupsScreen(
                            membershipsState = membershipsState,
                            strings = strings,
                            showOnlyActiveChats = true,
                            unreadDashboard = unreadGroupDashboard,
                            isHindi = settings.language == "hi",
                            onOpenGroup = { gId -> pushScreen(AppSubScreen.GroupChat(gId)) },
                            onCreateGroupClick = { pushScreen(AppSubScreen.CreateGroup) },
                            onOpenContacts = { pushScreen(AppSubScreen.MemberContacts(targetGroup = null, initialTab = 0)) },
                            onOpenBulkMessage = { pushScreen(AppSubScreen.BulkMessage) },
                            onOpenQrScanner = { pushScreen(AppSubScreen.QrScanner) }
                        )
                        3 -> VideoCallHubScreen(
                            currentProfile = currentProfile,
                            membershipsState = membershipsState,
                            directoryUsers = publicDirectory,
                            isHindi = settings.language == "hi",
                            onStartGroupVideoCall = { gId, gName ->
                                pushScreen(
                                    AppSubScreen.HdVideoCall(
                                        groupId = gId,
                                        roomTitle = gName,
                                        isDirectCall = false
                                    )
                                )
                            },
                            onStartDirectVideoCall = { targetProfile ->
                                chatmiVm.startDirectChat(targetProfile) { chatId ->
                                    pushScreen(
                                        AppSubScreen.HdVideoCall(
                                            groupId = chatId,
                                            roomTitle = targetProfile.displayName.ifBlank { "Chatmi Member" },
                                            isDirectCall = true
                                        )
                                    )
                                }
                            },
                            onStartInstantRoom = { roomId, roomTitle ->
                                pushScreen(
                                    AppSubScreen.HdVideoCall(
                                        groupId = roomId,
                                        roomTitle = roomTitle,
                                        isDirectCall = false
                                    )
                                )
                            },
                            onOpenContacts = { pushScreen(AppSubScreen.MemberContacts(targetGroup = null, initialTab = 0)) },
                            onShowFeedback = { chatmiVm.showToast(it) }
                        )
                        4 -> ProfileScreen(
                            profile = currentProfile,
                            isBusy = isBusy,
                            strings = strings,
                            onSaveProfile = { name, code, phone, about, photo, showPhone ->
                                chatmiVm.updateProfile(name, code, phone, about, photo, showPhone)
                            },
                            onUploadProfilePhoto = { uri ->
                                chatmiVm.uploadProfilePhoto(context, uri)
                            },
                            onRemoveProfilePhoto = {
                                chatmiVm.removeProfilePhoto()
                            },
                            onOpenWallpaperStudio = { pushScreen(AppSubScreen.WallpaperStudio(WallpaperTarget.HOME)) },
                            onOpenSettings = { pushScreen(AppSubScreen.Settings) },
                            onOpenAdminDashboard = { pushScreen(AppSubScreen.AdminDashboard) },
                            onOpenLegalHelp = { pushScreen(AppSubScreen.LegalHelp) },
                            onSignOut = {
                                performSignOut(credentialManager, scope, onSignedOut)
                            },
                            onDeleteAccount = {
                                chatmiVm.deleteAccount {
                                    performSignOut(credentialManager, scope, onSignedOut)
                                }
                            },
                            onShowFeedback = { chatmiVm.showToast(it) }
                        )
                    }
                }
            }
        }
    }

    if (showUpdateDialog || mandatoryUpdateRequired) {
        AppUpdateDialog(
            config = platformConfig,
            isHindi = settings.language == "hi",
            autoStartUpdate = autoStartUpdateDialog,
            onDownloadTriggered = { chatmiVm.recordUpdateDownload() },
            onDismiss = {
                if (!mandatoryUpdateRequired) {
                    showUpdateDialog = false
                    autoStartUpdateDialog = false
                }
            },
            onFeedback = { chatmiVm.showToast(it) }
        )
    }

    // One-time Terms & Conditions v2.0 review & acceptance prompt for signed-in users
    val loadedTerms = termsState
    if (loadedTerms != null && !loadedTerms.isCurrentVersionAccepted) {
        TermsAndConditionsDialog(
            isHindi = settings.language == "hi",
            requireAcceptance = true,
            onAccept = {
                scope.launch {
                    termsStore.recordAcceptance()
                    chatmiVm.showToast(
                        if (settings.language == "hi") "Chatmi नियम एवं शर्तें स्वीकार की गईं"
                        else "Chatmi Terms & Conditions accepted"
                    )
                }
            },
            onDismiss = {},
            onFeedback = { chatmiVm.showToast(it) }
        )
    }
}
