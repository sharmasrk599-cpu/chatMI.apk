package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DriveAuthOutcome
import com.example.data.DriveBackupConfig
import com.example.data.DriveBackupPreferencesStore
import com.example.data.GoogleDriveBackupHelper
import com.example.data.GroupMember
import com.example.data.GroupMessage
import com.example.data.GroupMessageCategoryHelper
import com.example.data.MediaStorageHelper
import com.example.data.MessageDateFilter
import com.example.data.MessageReadTab
import com.example.data.PlatformConfig
import com.example.data.SocialGroup
import com.example.data.UiState
import com.example.data.UserMembership
import androidx.compose.ui.graphics.luminance
import com.example.data.UserProfile
import com.example.data.UserReadStatusCache
import com.example.data.UserSettings
import com.example.data.WallpaperConfig
import com.example.ui.theme.HeroInkBlack
import com.example.ui.theme.HeroInkCharcoal
import com.example.ui.theme.ReceiptReadBlue
import com.example.ui.theme.SurfaceLight
import com.example.i18n.ChatmiStrings
import com.example.ui.components.AnnouncementBannerChip
import com.example.ui.components.AudioAttachmentCard
import com.example.ui.components.DocumentAttachmentCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GroupInviteCodeLinkCard
import com.example.ui.components.ImageAttachmentCard
import com.example.ui.components.InAppDocumentViewerDialog
import com.example.ui.components.InviteQrCodeCard
import com.example.ui.components.ReadReceiptTicks
import com.example.ui.components.RoleBadge
import com.example.ui.components.VideoAttachmentCard
import com.example.ui.components.VoiceTypingActiveBanner
import com.example.ui.components.VoiceTypingChipButton
import com.example.ui.components.WallpaperBackdrop
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatTimestampFull
import com.example.ui.components.formatTimestampShort
import com.example.ui.components.rememberVoiceTypingController
import com.example.ui.viewmodel.GroupChatViewModel
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.io.File
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupChatScreen(
    groupVm: GroupChatViewModel,
    groupState: UiState<SocialGroup>,
    myMember: GroupMember?,
    messagesState: UiState<List<GroupMessage>>,
    userProfile: UserProfile,
    userSettings: UserSettings,
    wallpaperConfig: WallpaperConfig,
    platformConfig: PlatformConfig,
    joinedGroups: List<UserMembership>,
    isSending: Boolean,
    uploadStatus: String? = null,
    showInvitePopupOnOpen: Boolean = false,
    strings: ChatmiStrings,
    onBack: () -> Unit,
    onOpenGroupDetails: () -> Unit,
    onOpenAddFromContacts: () -> Unit,
    onStartHdVideoCall: (groupId: String, roomTitle: String, isDirectCall: Boolean) -> Unit = { _, _, _ -> },
    onOpenWallpaperStudio: () -> Unit,
    onOpenReadReceipts: (GroupMessage) -> Unit,
    onForwardToGroup: (targetGroupId: String, message: GroupMessage) -> Unit,
    onReportMessage: (groupId: String, groupName: String, message: GroupMessage, reason: String, details: String) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val group = (groupState as? UiState.Success)?.data
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val blockedIds = userProfile.blockedUserIds.toSet()

    var inputText by remember { mutableStateOf("") }
    var boldFormatting by remember { mutableStateOf(false) }
    val voiceController = rememberVoiceTypingController(
        defaultHindi = userSettings.language == "hi",
        onTextUpdated = { inputText = it },
        onFeedback = onShowFeedback
    )
    var replyTarget by remember { mutableStateOf<GroupMessage?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf("ALL") }
    var activeReadTab by remember(groupVm.groupId) { mutableStateOf(MessageReadTab.UNREAD) }
    var userSwitchedTabManually by remember(groupVm.groupId) { mutableStateOf(false) }
    var dateFilter by remember(groupVm.groupId) { mutableStateOf(MessageDateFilter.ALL) }
    var customDateStartMs by remember(groupVm.groupId) { mutableStateOf<Long?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var readSortOldestFirst by remember(groupVm.groupId) { mutableStateOf(false) }
    var openedMessageForReader by remember { mutableStateOf<GroupMessage?>(null) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showAnnouncementDialog by remember { mutableStateOf(false) }
    var showCreatedInviteDialog by remember(showInvitePopupOnOpen) { mutableStateOf(showInvitePopupOnOpen) }
    var forwardTargetMessage by remember { mutableStateOf<GroupMessage?>(null) }
    var reportTargetMessage by remember { mutableStateOf<GroupMessage?>(null) }
    var viewingDocumentMessage by remember { mutableStateOf<GroupMessage?>(null) }
    var preparingAttachment by remember { mutableStateOf(false) }

    val myReadMessageIds by groupVm.myReadMessageIds.collectAsStateWithLifecycle()
    val isSyncingReadStatus by groupVm.isSyncingReadStatus.collectAsStateWithLifecycle()

    LaunchedEffect(groupVm.groupId, userProfile.userId) {
        val cached = UserReadStatusCache.loadReadMessageIds(context, userProfile.userId, groupVm.groupId)
        if (cached.isNotEmpty()) {
            groupVm.mergeLocalCachedReadIds(cached)
        }
    }

    LaunchedEffect(myReadMessageIds, groupVm.groupId, userProfile.userId) {
        if (myReadMessageIds.isNotEmpty()) {
            UserReadStatusCache.saveReadMessageIds(context, userProfile.userId, groupVm.groupId, myReadMessageIds)
        }
    }

    val driveStore = remember(context) { DriveBackupPreferencesStore(context.applicationContext) }
    val driveConfig by driveStore.configFlow.collectAsStateWithLifecycle(initialValue = DriveBackupConfig())
    var selectionMode by remember { mutableStateOf(false) }
    var selectedMessageIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showDeleteSelectedConfirm by remember { mutableStateOf(false) }
    var showDriveBackupDialog by remember { mutableStateOf(false) }
    var isBackingUpToDrive by remember { mutableStateOf(false) }
    var pendingDrivePosts by remember { mutableStateOf<List<GroupMessage>>(emptyList()) }
    var pendingSafExportText by remember { mutableStateOf("") }

    BackHandler(enabled = selectionMode) {
        selectionMode = false
        selectedMessageIds = emptySet()
    }

    val isHindi = userSettings.language == "hi"
    val isUpdatingChatLock by groupVm.isUpdatingChatLock.collectAsStateWithLifecycle()
    val isGroupAdmin = group != null && !group.id.startsWith("dm_") && (
        (myMember?.status == "ACTIVE" && myMember.canManageGroup()) ||
            group.ownerId == userProfile.userId
        )
    val isChatBoxOpen = group?.postingMode == "ALL_MEMBERS"
    val canManage = myMember?.canManageGroup() == true || userProfile.hasAdminAccess()
    val canModerate = myMember?.canModerate() == true || userProfile.hasAdminAccess()
    val canViewMemberReadStatus = (myMember?.status == "ACTIVE") || userProfile.hasAdminAccess()
    val canPost = group != null && myMember?.status == "ACTIVE" && (
        isGroupAdmin ||
            canManage ||
            group.postingMode == "ALL_MEMBERS" ||
            (group.postingMode == "MODERATORS_AND_ADMINS" && canModerate)
        )

    fun openMessageAndMarkRead(msg: GroupMessage) {
        openedMessageForReader = msg
        val wasUnread = !GroupMessageCategoryHelper.isMessageReadByUser(
            message = msg,
            currentUserId = userProfile.userId,
            readMessageIds = myReadMessageIds
        )
        if (wasUnread) {
            groupVm.markMessageOpenedAsRead(
                message = msg,
                userName = userProfile.displayName,
                readReceiptsEnabled = userSettings.readReceiptsEnabled
            )
            UserReadStatusCache.addReadMessageIds(
                context = context,
                userId = userProfile.userId,
                groupId = groupVm.groupId,
                newIds = listOf(msg.id)
            )
        }
    }

    fun isPostDeletable(msg: GroupMessage): Boolean =
        !msg.deleted && (msg.senderId == userProfile.userId || canModerate)

    val selectedDeletableIds = remember(selectedMessageIds, messages, userProfile.userId, canModerate) {
        GoogleDriveBackupHelper.filterDeletableSelectedIds(
            messages = messages,
            selectedIds = selectedMessageIds,
            currentUserId = userProfile.userId,
            canModerate = canModerate
        )
    }

    fun executeDriveUploadWithToken(accessToken: String, postsToSave: List<GroupMessage>) {
        val groupTitle = group?.name ?: "Chatmi Group"
        scope.launch {
            isBackingUpToDrive = true
            GoogleDriveBackupHelper.uploadPostsToGoogleDrive(
                accessToken = accessToken,
                groupName = groupTitle,
                userEmail = userProfile.email,
                posts = postsToSave,
                singlePost = postsToSave.size == 1
            ).onSuccess { res ->
                val mediaNote = if (res.uploadedAttachmentsCount > 0) {
                    " + ${res.uploadedAttachmentsCount} media file(s)"
                } else ""
                driveStore.recordBackupSuccess(
                    email = userProfile.email,
                    postCount = res.postCount,
                    summary = "Saved ${res.postCount} post(s)$mediaNote to ${res.fileName}"
                )
                onShowFeedback("Saved ${res.postCount} post(s)$mediaNote to Google Drive (${userProfile.email.ifBlank { "your Gmail" }})!")
                showDriveBackupDialog = false
                if (selectionMode) {
                    selectionMode = false
                    selectedMessageIds = emptySet()
                }
            }.onFailure { err ->
                onShowFeedback(err.localizedMessage ?: "Google Drive upload failed")
            }
            isBackingUpToDrive = false
        }
    }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            GoogleDriveBackupHelper.extractAccessTokenFromIntent(context, result.data)
                .onSuccess { token ->
                    val targetPosts = pendingDrivePosts.ifEmpty { messages.filter { !it.deleted } }
                    pendingDrivePosts = emptyList()
                    executeDriveUploadWithToken(token, targetPosts)
                }
                .onFailure { err ->
                    isBackingUpToDrive = false
                    onShowFeedback(err.localizedMessage ?: "Google Drive authorization incomplete")
                }
        } else {
            isBackingUpToDrive = false
            onShowFeedback("Google Drive authorization cancelled")
        }
    }

    val safBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null && pendingSafExportText.isNotBlank()) {
            val docText = pendingSafExportText
            pendingSafExportText = ""
            scope.launch {
                GoogleDriveBackupHelper.writeBackupToUri(context, uri, docText)
                    .onSuccess {
                        driveStore.recordBackupSuccess(
                            email = userProfile.email,
                            postCount = messages.count { !it.deleted },
                            summary = "Exported backup file"
                        )
                        onShowFeedback("Posts backup saved to Drive / Files!")
                        showDriveBackupDialog = false
                    }
                    .onFailure { err ->
                        onShowFeedback(err.localizedMessage ?: "Unable to save backup file")
                    }
            }
        }
    }

    fun startGoogleDriveBackup(postsToSave: List<GroupMessage>) {
        val activePosts = postsToSave.filter { !it.deleted }
        if (activePosts.isEmpty()) {
            onShowFeedback("No posts available to save to Google Drive.")
            return
        }
        scope.launch {
            isBackingUpToDrive = true
            when (val auth = GoogleDriveBackupHelper.requestDriveAuthorization(context, userProfile.email)) {
                is DriveAuthOutcome.Authorized -> {
                    executeDriveUploadWithToken(auth.accessToken, activePosts)
                }
                is DriveAuthOutcome.NeedsConsent -> {
                    pendingDrivePosts = activePosts
                    driveConsentLauncher.launch(
                        IntentSenderRequest.Builder(auth.intentSender).build()
                    )
                }
                is DriveAuthOutcome.Failed -> {
                    isBackingUpToDrive = false
                    onShowFeedback(auth.message)
                }
            }
        }
    }

    fun triggerSilentAutoSaveToDrive(text: String, contentType: String, attachmentName: String = "") {
        val groupTitle = group?.name ?: "Chatmi Group"
        if (!driveConfig.autoSaveAllPosts) return
        scope.launch {
            GoogleDriveBackupHelper.silentAutoSavePostIfAuthorized(
                context = context,
                groupName = groupTitle,
                userEmail = userProfile.email,
                postText = text,
                senderName = userProfile.displayName,
                contentType = contentType,
                attachmentName = attachmentName,
                store = driveStore
            )
        }
    }

    fun handlePickedUri(uri: Uri, type: String) {
        scope.launch {
            preparingAttachment = true
            val res = MediaStorageHelper.preparePickedFile(
                context = context,
                uri = uri,
                forcedType = type,
                maxSizeMb = platformConfig.maxFileSizeMb,
                compressImages = userSettings.compressMediaOnUpload
            )
            preparingAttachment = false
            res.onSuccess { prepared ->
                val caption = inputText.trim()
                groupVm.sendMessage(
                    senderProfile = userProfile,
                    contentType = type,
                    text = caption,
                    formattedStyle = if (boldFormatting) "BOLD" else "NORMAL",
                    replyTo = replyTarget,
                    attachment = prepared,
                    onSent = {
                        inputText = ""
                        replyTarget = null
                        onShowFeedback("Shared ${prepared.fileName}")
                        triggerSilentAutoSaveToDrive(caption, type, prepared.fileName)
                    }
                )
            }.onFailure { err ->
                onShowFeedback(err.localizedMessage ?: "Failed to attach file")
            }
        }
    }

    // Zero-permission Photo Picker for multiple images (Play Policy compliant)
    val multiImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        uris.forEach { uri -> handlePickedUri(uri, "IMAGE") }
    }

    // Zero-permission Photo Picker for videos (Play Policy compliant)
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) handlePickedUri(uri, "VIDEO")
    }

    // Zero-permission SAF OpenDocument for PDF, Word, Excel, PowerPoint, TXT
    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) handlePickedUri(uri, "DOCUMENT")
    }

    // Zero-permission SAF OpenDocument for MP3, WAV, AAC audio
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) handlePickedUri(uri, "AUDIO")
    }

    val categorizedMessages = remember(
        messages,
        userProfile.userId,
        myReadMessageIds,
        blockedIds,
        canManage,
        searchQuery,
        filterType,
        dateFilter,
        customDateStartMs,
        readSortOldestFirst,
        isHindi
    ) {
        GroupMessageCategoryHelper.partitionAndSortMessages(
            messages = messages,
            currentUserId = userProfile.userId,
            readMessageIds = myReadMessageIds,
            blockedUserIds = blockedIds,
            canManageScheduled = canManage,
            searchQuery = searchQuery,
            contentTypeFilter = filterType,
            dateFilter = dateFilter,
            customDateStartMs = customDateStartMs,
            readSortOldestFirst = readSortOldestFirst,
            isHindi = isHindi
        )
    }

    LaunchedEffect(
        messagesState,
        isSyncingReadStatus,
        categorizedMessages.totalUnreadCount,
        categorizedMessages.totalReadCount
    ) {
        if (!userSwitchedTabManually && messagesState is UiState.Success && !isSyncingReadStatus) {
            activeReadTab = if (categorizedMessages.totalUnreadCount > 0) {
                MessageReadTab.UNREAD
            } else {
                MessageReadTab.READ
            }
        }
    }

    val hasActiveSearchOrFilter = searchQuery.isNotBlank() ||
        filterType != "ALL" ||
        dateFilter != MessageDateFilter.ALL

    Scaffold(
        topBar = {
            if (selectionMode) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    title = {
                        Column {
                            Text(
                                text = "${selectedMessageIds.size} Selected",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Only selected posts can be deleted",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                selectionMode = false
                                selectedMessageIds = emptySet()
                            },
                            modifier = Modifier.testTag("selection_mode_close_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel selection")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                val chosenPosts = messages.filter { it.id in selectedMessageIds && !it.deleted }
                                startGoogleDriveBackup(chosenPosts)
                            },
                            enabled = selectedMessageIds.isNotEmpty() && !isBackingUpToDrive,
                            modifier = Modifier.testTag("selection_save_drive_button")
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = "Save selected posts to Google Drive")
                        }
                        IconButton(
                            onClick = {
                                if (selectedDeletableIds.isEmpty()) {
                                    onShowFeedback("Select your own post(s) to delete.")
                                } else {
                                    showDeleteSelectedConfirm = true
                                }
                            },
                            enabled = selectedMessageIds.isNotEmpty(),
                            modifier = Modifier.testTag("selection_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete selected posts",
                                tint = if (selectedDeletableIds.isNotEmpty()) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                )
            } else {
                TopAppBar(
                    title = {
                        Column(
                            modifier = Modifier
                                .clickable(onClick = onOpenGroupDetails)
                                .testTag("chat_header_group_details")
                        ) {
                            Text(
                                text = group?.name ?: "Group Chat",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (group != null) {
                                Text(
                                    text = "${formatCompactCount(group.memberCount)} members • Tap for info",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        var topMenuExpanded by remember { mutableStateOf(false) }
                        IconButton(
                            onClick = {
                                val currentGroup = group
                                if (currentGroup != null) {
                                    if (canPost) {
                                        val inviteMsg = HdVideoCallHelper.buildCallInviteMessage(
                                            callerName = userProfile.displayName.ifBlank { "Member" },
                                            roomTitle = currentGroup.name,
                                            groupId = currentGroup.id
                                        )
                                        groupVm.sendMessage(
                                            senderProfile = userProfile,
                                            contentType = "TEXT",
                                            text = inviteMsg,
                                            formattedStyle = "BOLD"
                                        )
                                    }
                                    onStartHdVideoCall(
                                        currentGroup.id,
                                        currentGroup.name,
                                        currentGroup.id.startsWith("dm_")
                                    )
                                } else {
                                    onShowFeedback("Group is still loading...")
                                }
                            },
                            modifier = Modifier.testTag("chat_hd_video_call_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.VideoCall,
                                    contentDescription = "Start HD Video Call",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Text(
                                        text = "HD",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 3.dp)
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = { searchOpen = !searchOpen },
                            modifier = Modifier.testTag("chat_topbar_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = if (isHindi) "मैसेज खोजें" else "Search messages",
                                tint = if (searchOpen || searchQuery.isNotBlank()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        IconButton(
                            onClick = { showDriveBackupDialog = true },
                            modifier = Modifier.testTag("chat_drive_backup_button")
                        ) {
                            Icon(
                                imageVector = if (driveConfig.driveConnected) Icons.Default.CloudDone else Icons.Default.CloudUpload,
                                contentDescription = "Save all posts to Google Drive",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { topMenuExpanded = true },
                                modifier = Modifier.testTag("chat_more_options_button")
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More group options")
                            }
                            DropdownMenu(
                                expanded = topMenuExpanded,
                                onDismissRequest = { topMenuExpanded = false }
                            ) {
                                if (isGroupAdmin) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (isChatBoxOpen) {
                                                    if (isHindi) "चैट बॉक्स बंद करें" else "Close Chat Box (Admin Only)"
                                                } else {
                                                    if (isHindi) "चैट बॉक्स खोलें" else "Open Chat Box (All Members)"
                                                }
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isChatBoxOpen) Icons.Default.Lock else Icons.Default.LockOpen,
                                                contentDescription = null,
                                                tint = if (isChatBoxOpen) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        onClick = {
                                            topMenuExpanded = false
                                            groupVm.toggleGroupChatBoxOpen(!isChatBoxOpen, isHindi)
                                        },
                                        modifier = Modifier.testTag("chat_menu_toggle_chat_box")
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (isHindi) "ग्रुप एडमिन मैनेज करें (Multiple)" else "Manage Group Admins"
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.AdminPanelSettings,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        onClick = {
                                            topMenuExpanded = false
                                            onOpenGroupDetails()
                                        },
                                        modifier = Modifier.testTag("chat_menu_manage_group_admins")
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Select Posts to Delete / Save") },
                                    leadingIcon = { Icon(Icons.Default.CheckBox, contentDescription = null) },
                                    onClick = {
                                        topMenuExpanded = false
                                        selectionMode = true
                                        selectedMessageIds = emptySet()
                                    },
                                    modifier = Modifier.testTag("chat_select_posts_button")
                                )
                                if (canManage && group != null && !group.id.startsWith("dm_")) {
                                    DropdownMenuItem(
                                        text = { Text("Add / Invite Contacts") },
                                        leadingIcon = { Icon(Icons.Default.PersonAdd, contentDescription = null) },
                                        onClick = { topMenuExpanded = false; onOpenAddFromContacts() },
                                        modifier = Modifier.testTag("chat_add_contacts_button")
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(if (searchOpen) "Hide Search" else "Search Messages") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    onClick = { topMenuExpanded = false; searchOpen = !searchOpen },
                                    modifier = Modifier.testTag("chat_search_toggle")
                                )
                                DropdownMenuItem(
                                    text = { Text("Chat Wallpaper") },
                                    leadingIcon = { Icon(Icons.Default.Wallpaper, contentDescription = null) },
                                    onClick = { topMenuExpanded = false; onOpenWallpaperStudio() },
                                    modifier = Modifier.testTag("chat_wallpaper_button")
                                )
                                if (canManage) {
                                    DropdownMenuItem(
                                        text = { Text(strings.postAnnouncement) },
                                        leadingIcon = { Icon(Icons.Default.Campaign, contentDescription = null) },
                                        onClick = { topMenuExpanded = false; showAnnouncementDialog = true },
                                        modifier = Modifier.testTag("chat_post_announcement_button")
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Group Details & Invite Code") },
                                    leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                    onClick = { topMenuExpanded = false; onOpenGroupDetails() },
                                    modifier = Modifier.testTag("chat_info_button")
                                )
                            }
                        }
                    }
                )
            }
        }
    ) { inner ->
        WallpaperBackdrop(
            wallpaperId = wallpaperConfig.chatWallpaperId,
            customPhotoPath = wallpaperConfig.chatCustomPhotoPath,
            dimOpacity = wallpaperConfig.chatDimOpacity,
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding()
        ) {
            // Separate Unread & Read Messages Tabs
            GroupReadUnreadTabBar(
                selectedTab = activeReadTab,
                unreadCount = categorizedMessages.totalUnreadCount,
                readCount = categorizedMessages.totalReadCount,
                isHindi = isHindi,
                onSelectTab = { chosen ->
                    userSwitchedTabManually = true
                    activeReadTab = chosen
                }
            )

            if (searchOpen) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            if (isHindi) {
                                "Read और Unread मैसेज, नाम या फाइल खोजें..."
                            } else {
                                "Search in Unread & Read messages, sender, file..."
                            }
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { searchQuery = ""; searchOpen = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Close search")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("chat_search_input")
                )
            }

            // Pinned Message Banner
            if (group != null && group.pinnedMessageText.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.94f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .clip(MaterialTheme.shapes.small)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "Pinned",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = group.pinnedMessageText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Messages list
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (messagesState) {
                    is UiState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> {
                        EmptyStateCard(
                            icon = Icons.Default.Campaign,
                            title = "Unable to load messages",
                            subtitle = messagesState.message,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                    is UiState.Success -> {
                        @Composable
                        fun RenderMessageCard(msg: GroupMessage, isUnreadItem: Boolean) {
                            // Scrolling/displaying only records DELIVERED; unopened messages remain UNREAD until opened!
                            LaunchedEffect(msg.id) {
                                groupVm.markMessageDisplayedAsRead(
                                    message = msg,
                                    userName = userProfile.displayName,
                                    readReceiptsEnabled = userSettings.readReceiptsEnabled
                                )
                            }

                            val postDeletable = isPostDeletable(msg)
                            val isPostSelected = msg.id in selectedMessageIds

                            MessageBubbleCard(
                                message = msg,
                                isMine = msg.senderId == userProfile.userId,
                                isUnread = isUnreadItem,
                                isHindi = isHindi,
                                canViewMemberReadStatus = canViewMemberReadStatus,
                                canModerate = canModerate,
                                canDelete = postDeletable,
                                selectionMode = selectionMode,
                                isSelected = isPostSelected,
                                allowReplies = group?.allowReplies == true,
                                allowDownloads = group?.allowDownloads == true,
                                strings = strings,
                                onOpenMessage = { openMessageAndMarkRead(msg) },
                                onToggleSelect = {
                                    if (!msg.deleted) {
                                        selectedMessageIds = if (isPostSelected) {
                                            selectedMessageIds - msg.id
                                        } else {
                                            selectedMessageIds + msg.id
                                        }
                                    }
                                },
                                onStartSelectToDelete = {
                                    if (postDeletable) {
                                        selectionMode = true
                                        selectedMessageIds = setOf(msg.id)
                                    }
                                },
                                onSavePostToDrive = {
                                    startGoogleDriveBackup(listOf(msg))
                                },
                                onJoinHdCall = {
                                    if (group != null) {
                                        onStartHdVideoCall(
                                            group.id,
                                            group.name,
                                            group.id.startsWith("dm_")
                                        )
                                    }
                                },
                                onEnsureFile = { targetMsg, progressCb ->
                                    groupVm.ensureAttachmentFile(context, targetMsg, progressCb)
                                },
                                onReply = { replyTarget = msg },
                                onCopy = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Chatmi Message", msg.text))
                                    onShowFeedback("Copied to clipboard")
                                },
                                onForward = { forwardTargetMessage = msg },
                                onReadInfo = {
                                    if (canViewMemberReadStatus) {
                                        onOpenReadReceipts(msg)
                                    } else {
                                        onShowFeedback(
                                            if (isHindi) "केवल अधिकृत ग्रुप सदस्य Read Status देख सकते हैं।"
                                            else "Only authorized active group members can view read status."
                                        )
                                    }
                                },
                                onPinToggle = { groupVm.pinMessage(msg, !msg.pinned) },
                                onReport = { reportTargetMessage = msg },
                                onOpenDocument = {
                                    groupVm.recordMediaOrDocInteraction(msg.id, userProfile.displayName, "VIEWED", 100)
                                    UserReadStatusCache.addReadMessageIds(context, userProfile.userId, groupVm.groupId, listOf(msg.id))
                                    viewingDocumentMessage = msg
                                },
                                onDownloadAttachment = {
                                    groupVm.recordMediaOrDocInteraction(msg.id, userProfile.displayName, "DOWNLOADED", 100)
                                    scope.launch {
                                        onShowFeedback("Preparing ${msg.attachmentName.ifBlank { "file" }}...")
                                        groupVm.ensureAttachmentFile(context, msg).onSuccess { file ->
                                            MediaStorageHelper.saveFileToDownloads(
                                                context,
                                                file,
                                                msg.attachmentName.ifBlank { file.name },
                                                msg.attachmentMimeType
                                            ).onSuccess { savedMsg ->
                                                onShowFeedback(savedMsg)
                                            }.onFailure {
                                                MediaStorageHelper.shareLocalFile(
                                                    context,
                                                    file,
                                                    msg.attachmentMimeType,
                                                    msg.attachmentName.ifBlank { "Chatmi Attachment" }
                                                ).onFailure { err ->
                                                    onShowFeedback(err.localizedMessage ?: "Download failed")
                                                }
                                            }
                                        }.onFailure { err ->
                                            onShowFeedback(err.localizedMessage ?: "File unavailable for download.")
                                        }
                                    }
                                },
                                onImageViewed = {
                                    groupVm.recordMediaOrDocInteraction(msg.id, userProfile.displayName, "VIEWED", 100)
                                    UserReadStatusCache.addReadMessageIds(context, userProfile.userId, groupVm.groupId, listOf(msg.id))
                                },
                                onVideoStarted = { pct ->
                                    groupVm.recordMediaOrDocInteraction(msg.id, userProfile.displayName, "WATCHING", pct)
                                    UserReadStatusCache.addReadMessageIds(context, userProfile.userId, groupVm.groupId, listOf(msg.id))
                                },
                                onVideoCompleted = {
                                    groupVm.recordMediaOrDocInteraction(msg.id, userProfile.displayName, "COMPLETED_WATCH", 100)
                                    UserReadStatusCache.addReadMessageIds(context, userProfile.userId, groupVm.groupId, listOf(msg.id))
                                },
                                onAudioStarted = { pct ->
                                    groupVm.recordMediaOrDocInteraction(msg.id, userProfile.displayName, "LISTENING", pct)
                                    UserReadStatusCache.addReadMessageIds(context, userProfile.userId, groupVm.groupId, listOf(msg.id))
                                },
                                onAudioCompleted = {
                                    groupVm.recordMediaOrDocInteraction(msg.id, userProfile.displayName, "COMPLETED_LISTEN", 100)
                                    UserReadStatusCache.addReadMessageIds(context, userProfile.userId, groupVm.groupId, listOf(msg.id))
                                }
                            )
                        }

                        if (activeReadTab == MessageReadTab.UNREAD) {
                            if (categorizedMessages.unreadMessages.isEmpty()) {
                                EmptyStateCard(
                                    icon = Icons.Default.DoneAll,
                                    title = if (hasActiveSearchOrFilter) {
                                        if (isHindi) "कोई मिलता-जुलता अपठित मैसेज नहीं" else "No matching unread messages"
                                    } else {
                                        if (isHindi) "सभी मैसेज पढ़े जा चुके हैं!" else "All caught up! No unread messages"
                                    },
                                    subtitle = if (hasActiveSearchOrFilter) {
                                        if (isHindi) "खोज या तारीख फ़िल्टर बदलें, या Read Messages टैब देखें।"
                                        else "Try clearing your search/date filter or switch to the Read Messages tab."
                                    } else {
                                        if (isHindi) "पुराने पढ़े गए मैसेज देखने के लिए 🟢 Read Messages टैब पर जाएँ।"
                                        else "Switch to the Read Messages tab to browse previously read messages by date and time."
                                    },
                                    modifier = Modifier.padding(16.dp)
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("unread_messages_list"),
                                    contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 72.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(categorizedMessages.unreadMessages, key = { "unread_${it.id}" }) { msg ->
                                        RenderMessageCard(msg = msg, isUnreadItem = true)
                                    }
                                    if (messages.size >= 60) {
                                        item(key = "unread_load_more") {
                                            TextButton(
                                                onClick = { groupVm.loadMoreMessages() },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("load_earlier_unread_button")
                                            ) {
                                                Text(if (isHindi) "पुराने मैसेज लोड करें" else "Load Older Messages")
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            if (categorizedMessages.readDateSections.isEmpty()) {
                                EmptyStateCard(
                                    icon = Icons.Default.Campaign,
                                    title = if (hasActiveSearchOrFilter) {
                                        if (isHindi) "कोई मिलता-जुलता पढ़ा गया मैसेज नहीं" else "No matching read messages"
                                    } else {
                                        if (isHindi) "अभी कोई पढ़ा गया मैसेज नहीं" else "No read messages yet"
                                    },
                                    subtitle = if (hasActiveSearchOrFilter) {
                                        if (isHindi) "तारीख या खोज फ़िल्टर हटाकर फिर से देखें।"
                                        else "Try adjusting your search query or date filter."
                                    } else {
                                        if (isHindi) "जब आप कोई मैसेज खोलेंगे या भेजेंगे, वह तारीख व समय अनुसार यहाँ दिखेगा।"
                                        else "Messages you open or send will appear here organized by date and time."
                                    },
                                    modifier = Modifier.padding(16.dp)
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("read_messages_list"),
                                    contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 72.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (readSortOldestFirst && messages.size >= 60) {
                                        item(key = "read_load_older_top") {
                                            TextButton(
                                                onClick = { groupVm.loadMoreMessages() },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("load_earlier_read_top_button")
                                            ) {
                                                Text(if (isHindi) "पुराने मैसेज लोड करें" else "Load Older Messages")
                                            }
                                        }
                                    }
                                    categorizedMessages.readDateSections.forEach { section ->
                                        item(key = "date_section_${section.dateKey}") {
                                            DateSectionHeaderPill(label = section.label)
                                        }
                                        items(section.messages, key = { "read_${it.id}" }) { msg ->
                                            RenderMessageCard(msg = msg, isUnreadItem = false)
                                        }
                                    }
                                    if (!readSortOldestFirst && messages.size >= 60) {
                                        item(key = "read_load_older_bottom") {
                                            TextButton(
                                                onClick = { groupVm.loadMoreMessages() },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("load_earlier_read_bottom_button")
                                            ) {
                                                Text(if (isHindi) "पुराने मैसेज लोड करें" else "Load Older Messages")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Round floating Invite Link button (doesn't occupy message list top space)
                if (group != null && group.inviteEnabled && group.inviteCode.isNotBlank() && !group.id.startsWith("dm_") && !selectionMode) {
                    FloatingActionButton(
                        onClick = { showCreatedInviteDialog = true },
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 12.dp)
                            .size(48.dp)
                            .testTag("chat_floating_invite_link_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Link,
                            contentDescription = "Group Invite Link & QR Code",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Reply preview bar
            if (replyTarget != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = MaterialTheme.shapes.small
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Replying to ${replyTarget!!.senderName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = replyTarget!!.text.ifBlank { replyTarget!!.attachmentName },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { replyTarget = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel reply")
                        }
                    }
                }
            }

            // Upload status indicator when syncing PDF/Video/Audio chunks
            if (!uploadStatus.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            text = uploadStatus,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // Selection Mode Bottom Action Bar OR Message Composer
            if (selectionMode) {
                Surface(
                    tonalElevation = 6.dp,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth().testTag("selection_bottom_action_bar")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (selectedMessageIds.isEmpty()) {
                                "Tap checkboxes on posts to select them. Only selected posts can be deleted."
                            } else {
                                "${selectedMessageIds.size} post(s) selected • ${selectedDeletableIds.size} deletable"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    val chosenPosts = messages.filter { it.id in selectedMessageIds && !it.deleted }
                                    startGoogleDriveBackup(chosenPosts)
                                },
                                enabled = selectedMessageIds.isNotEmpty() && !isBackingUpToDrive,
                                modifier = Modifier.weight(1f).testTag("selection_bottom_save_drive_button")
                            ) {
                                Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save (${selectedMessageIds.size})", maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    if (selectedDeletableIds.isEmpty()) {
                                        onShowFeedback("Only your own posts (or moderator posts) can be deleted.")
                                    } else {
                                        showDeleteSelectedConfirm = true
                                    }
                                },
                                enabled = selectedDeletableIds.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                modifier = Modifier.weight(1f).testTag("selection_bottom_delete_button")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Delete (${selectedDeletableIds.size})", maxLines = 1)
                            }
                        }
                    }
                }
            } else if (canPost) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    VoiceTypingActiveBanner(
                        controller = voiceController,
                        currentText = inputText
                    )
                    // Single unified bottom chat box (crisp light surface with opposite high-contrast dark text)
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        tonalElevation = 4.dp,
                        shadowElevation = 2.dp,
                        color = SurfaceLight,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isGroupAdmin && !isChatBoxOpen) {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                            } else {
                                HeroInkCharcoal.copy(alpha = 0.25f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("single_bottom_chat_box")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { showAttachSheet = true },
                                enabled = !preparingAttachment && !isSending,
                                modifier = Modifier.testTag("chat_attach_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AttachFile,
                                    contentDescription = "Attach file",
                                    tint = HeroInkCharcoal
                                )
                            }

                            // STRICTLY GROUP ADMIN ONLY: inline Open/Close Chat Box toggle button inside the single box
                            if (isGroupAdmin) {
                                IconButton(
                                    onClick = { groupVm.toggleGroupChatBoxOpen(!isChatBoxOpen, isHindi) },
                                    enabled = !isUpdatingChatLock,
                                    modifier = Modifier.testTag("group_admin_chat_box_toggle_button")
                                ) {
                                    if (isUpdatingChatLock) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isChatBoxOpen) {
                                                        MaterialTheme.colorScheme.primaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.errorContainer
                                                    }
                                                )
                                        ) {
                                            Icon(
                                                imageVector = if (isChatBoxOpen) Icons.Default.LockOpen else Icons.Default.Lock,
                                                contentDescription = if (isChatBoxOpen) {
                                                    "Close chat box for members"
                                                } else {
                                                    "Open chat box for members"
                                                },
                                                tint = if (isChatBoxOpen) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.error
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            TextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = HeroInkBlack),
                                placeholder = {
                                    Text(
                                        text = when {
                                            voiceController.isListening -> voiceController.language.promptText
                                            isGroupAdmin && !isChatBoxOpen ->
                                                if (isHindi) "चैट बंद है (केवल एडमिन)..." else "Chat closed (Admin only)..."
                                            else -> strings.typeMessage
                                        },
                                        color = HeroInkCharcoal.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                maxLines = 4,
                                colors = TextFieldDefaults.colors(
                                    focusedTextColor = HeroInkBlack,
                                    unfocusedTextColor = HeroInkBlack,
                                    disabledTextColor = HeroInkCharcoal,
                                    cursorColor = HeroInkBlack,
                                    focusedPlaceholderColor = HeroInkCharcoal.copy(alpha = 0.72f),
                                    unfocusedPlaceholderColor = HeroInkCharcoal.copy(alpha = 0.72f),
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    disabledContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    disabledIndicatorColor = Color.Transparent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_message_input")
                            )

                            IconButton(
                                onClick = { voiceController.startOrToggle(inputText) },
                                enabled = !isSending && !preparingAttachment,
                                modifier = Modifier.testTag("chat_voice_typing_button")
                            ) {
                                Icon(
                                    imageVector = if (voiceController.isListening) {
                                        Icons.Default.StopCircle
                                    } else {
                                        Icons.Default.Mic
                                    },
                                    contentDescription = if (voiceController.isListening) {
                                        "Stop voice typing"
                                    } else {
                                        "Speak to type message"
                                    },
                                    tint = if (voiceController.isListening) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            }

                            FilledIconButton(
                                onClick = {
                                    voiceController.stop()
                                    val textToSend = inputText.trim()
                                    if (textToSend.isNotEmpty()) {
                                        groupVm.sendMessage(
                                            senderProfile = userProfile,
                                            contentType = "TEXT",
                                            text = textToSend,
                                            formattedStyle = if (boldFormatting) "BOLD" else "NORMAL",
                                            replyTo = replyTarget,
                                            onSent = {
                                                inputText = ""
                                                replyTarget = null
                                                boldFormatting = false
                                                userSwitchedTabManually = true
                                                activeReadTab = MessageReadTab.READ
                                                triggerSilentAutoSaveToDrive(textToSend, "TEXT")
                                            }
                                        )
                                    }
                                },
                                enabled = inputText.isNotBlank() && !isSending && !preparingAttachment,
                                shape = CircleShape,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier
                                    .padding(end = 2.dp)
                                    .testTag("chat_send_button")
                            ) {
                                if (isSending || preparingAttachment) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Send",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_box_closed_member_notice")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Chat closed",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (myMember?.status == "PENDING") {
                                if (isHindi) {
                                    "आपका जॉइन रिक्वेस्ट ग्रुप एडमिन के अप्रूवल के लिए पेंडिंग है।"
                                } else {
                                    "Your join request is pending admin approval."
                                }
                            } else {
                                if (isHindi) {
                                    "ग्रुप एडमिन द्वारा चैट बॉक्स बंद किया गया है। केवल ग्रुप एडमिन मैसेज भेज सकते हैं।"
                                } else {
                                    "Chat box is closed by Group Admin. Only Group Admins can send messages."
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        }
    }

    // Invite Code, Link & QR Code Dialog (opened from round floating button or right after creating a group)
    if (showCreatedInviteDialog && group != null && group.inviteEnabled && group.inviteCode.isNotBlank() && !group.id.startsWith("dm_")) {
        AlertDialog(
            onDismissRequest = { showCreatedInviteDialog = false },
            title = { Text(if (isHindi) "ग्रुप इनवाइट लिंक और QR कोड" else "Group Invite Link & QR Code") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    InviteQrCodeCard(
                        inviteCode = group.inviteCode,
                        groupName = group.name,
                        onFeedback = onShowFeedback
                    )
                    GroupInviteCodeLinkCard(
                        groupName = group.name,
                        inviteCode = group.inviteCode,
                        inviterName = userProfile.displayName,
                        compact = false,
                        collapsible = false,
                        onFeedback = onShowFeedback
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCreatedInviteDialog = false
                        onOpenAddFromContacts()
                    },
                    modifier = Modifier.testTag("created_group_invite_contacts_button")
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Invite Contacts")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCreatedInviteDialog = false },
                    modifier = Modifier.testTag("created_group_invite_done_button")
                ) {
                    Text("Done")
                }
            }
        )
    }

    if (showAttachSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Share Content (Limit ${platformConfig.maxFileSizeMb} MB)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AttachOptionCard(
                        icon = Icons.Default.Description,
                        label = "Document\nPDF/DOC/XLS",
                        modifier = Modifier.weight(1f).testTag("attach_document_option")
                    ) {
                        showAttachSheet = false
                        runCatching {
                            docPicker.launch(MediaStorageHelper.ALLOWED_DOCUMENT_MIMES)
                        }.onFailure {
                            onShowFeedback("Unable to open document picker on this device.")
                        }
                    }
                    AttachOptionCard(
                        icon = Icons.Default.Image,
                        label = "Images\nJPG/PNG/WebP",
                        modifier = Modifier.weight(1f).testTag("attach_image_option")
                    ) {
                        showAttachSheet = false
                        runCatching {
                            multiImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }.onFailure {
                            onShowFeedback("Unable to open photo picker on this device.")
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AttachOptionCard(
                        icon = Icons.Default.VideoLibrary,
                        label = "Video\nMP4 / Clips",
                        modifier = Modifier.weight(1f).testTag("attach_video_option")
                    ) {
                        showAttachSheet = false
                        runCatching {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        }.onFailure {
                            onShowFeedback("Unable to open video picker on this device.")
                        }
                    }
                    AttachOptionCard(
                        icon = Icons.Default.AudioFile,
                        label = "Audio\nMP3/WAV/AAC",
                        modifier = Modifier.weight(1f).testTag("attach_audio_option")
                    ) {
                        showAttachSheet = false
                        runCatching {
                            audioPicker.launch(MediaStorageHelper.ALLOWED_AUDIO_MIMES)
                        }.onFailure {
                            onShowFeedback("Unable to open audio picker on this device.")
                        }
                    }
                }
                ToggleRow(
                    label = if (isHindi) "मैसेज बोल्ड (Bold) लिखें" else "Bold Message Text",
                    checked = boldFormatting
                ) { boldFormatting = it }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showAnnouncementDialog) {
        var announcementText by remember { mutableStateOf("") }
        var urgent by remember { mutableStateOf(true) }
        var pinAnnouncement by remember { mutableStateOf(true) }
        var scheduleMinutesAhead by remember { mutableIntStateOf(0) }
        val announcementVoiceController = rememberVoiceTypingController(
            defaultHindi = userSettings.language == "hi",
            onTextUpdated = { announcementText = it.take(4000) },
            onFeedback = onShowFeedback
        )

        AlertDialog(
            onDismissRequest = {
                announcementVoiceController.stop()
                showAnnouncementDialog = false
            },
            title = { Text("Publish Group Announcement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = announcementText,
                        onValueChange = { announcementText = it.take(4000) },
                        label = { Text("Announcement Message *") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth().testTag("announcement_text_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VoiceTypingChipButton(
                            isListening = announcementVoiceController.isListening,
                            languageLabel = announcementVoiceController.language.shortLabel,
                            onClick = { announcementVoiceController.startOrToggle(announcementText) },
                            modifier = Modifier.testTag("announcement_voice_typing_button")
                        )
                        TextButton(
                            onClick = { announcementVoiceController.toggleLanguage(announcementText) },
                            modifier = Modifier.testTag("announcement_voice_lang_toggle")
                        ) {
                            Text("Switch ${announcementVoiceController.language.toggle().shortLabel}")
                        }
                    }
                    ToggleRow("Send Urgent Alert", urgent) { urgent = it }
                    ToggleRow("Pin to Top of Group", pinAnnouncement) { pinAnnouncement = it }
                    Text("Schedule delivery", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Now", 15 to "+15m", 60 to "+1h", 1440 to "+24h").forEach { (mins, lbl) ->
                            FilterChip(
                                selected = scheduleMinutesAhead == mins,
                                onClick = { scheduleMinutesAhead = mins },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        announcementVoiceController.stop()
                        val schedTs = if (scheduleMinutesAhead > 0) {
                            Timestamp(Date(System.currentTimeMillis() + scheduleMinutesAhead * 60_000L))
                        } else null
                        groupVm.sendMessage(
                            senderProfile = userProfile,
                            contentType = "ANNOUNCEMENT",
                            text = announcementText,
                            formattedStyle = if (urgent) "URGENT" else "PINNED",
                            pinned = pinAnnouncement,
                            urgent = urgent,
                            scheduledFor = schedTs,
                            onSent = {
                                showAnnouncementDialog = false
                                onShowFeedback(
                                    if (schedTs != null) "Announcement scheduled!" else "Announcement published!"
                                )
                                triggerSilentAutoSaveToDrive(announcementText, "ANNOUNCEMENT")
                            }
                        )
                    },
                    enabled = announcementText.isNotBlank() && !isSending,
                    modifier = Modifier.testTag("publish_announcement_button")
                ) {
                    Text("Publish")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    announcementVoiceController.stop()
                    showAnnouncementDialog = false
                }) { Text("Cancel") }
            }
        )
    }

    if (forwardTargetMessage != null) {
        val otherGroups = joinedGroups.filter { it.groupId != group?.id }
        AlertDialog(
            onDismissRequest = { forwardTargetMessage = null },
            title = { Text("Forward Message") },
            text = {
                if (otherGroups.isEmpty()) {
                    Text("Join or create another group to forward messages.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        otherGroups.take(10).forEach { target ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val msg = forwardTargetMessage!!
                                        forwardTargetMessage = null
                                        onForwardToGroup(target.groupId, msg)
                                    }
                            ) {
                                Text(
                                    text = target.groupName,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { forwardTargetMessage = null }) { Text("Close") }
            }
        )
    }

    if (reportTargetMessage != null && group != null) {
        var selectedReason by remember { mutableStateOf("SPAM") }
        var details by remember { mutableStateOf("") }
        val reasons = listOf("SPAM", "HARASSMENT", "MISINFORMATION", "INAPPROPRIATE_CONTENT", "OTHER")
        AlertDialog(
            onDismissRequest = { reportTargetMessage = null },
            title = { Text("Report Content") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(reasons) { r ->
                            FilterChip(
                                selected = selectedReason == r,
                                onClick = { selectedReason = r },
                                label = { Text(r.replace("_", " ")) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it.take(500) },
                        label = { Text("Additional details (optional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val msg = reportTargetMessage!!
                        reportTargetMessage = null
                        onReportMessage(group.id, group.name, msg, selectedReason, details)
                    },
                    modifier = Modifier.testTag("confirm_report_button")
                ) {
                    Text("Submit Report")
                }
            },
            dismissButton = {
                TextButton(onClick = { reportTargetMessage = null }) { Text("Cancel") }
            }
        )
    }

    if (viewingDocumentMessage != null) {
        val docMsg = viewingDocumentMessage!!
        InAppDocumentViewerDialog(
            message = docMsg,
            allowDownloads = group?.allowDownloads == true,
            onEnsureFile = { m, cb -> groupVm.ensureAttachmentFile(context, m, cb) },
            onDownloadFile = { file ->
                groupVm.recordMediaOrDocInteraction(docMsg.id, userProfile.displayName, "DOWNLOADED", 100)
                scope.launch {
                    MediaStorageHelper.saveFileToDownloads(
                        context,
                        file,
                        docMsg.attachmentName.ifBlank { file.name },
                        docMsg.attachmentMimeType
                    ).onSuccess { msg ->
                        onShowFeedback(msg)
                    }.onFailure {
                        MediaStorageHelper.shareLocalFile(context, file, docMsg.attachmentMimeType, docMsg.attachmentName)
                            .onFailure { err ->
                                onShowFeedback(err.localizedMessage ?: "Download failed")
                            }
                    }
                }
            },
            onDismiss = { viewingDocumentMessage = null }
        )
    }

    if (showDatePicker) {
        GroupDateFilterPickerDialog(
            initialLocalDayStartMs = customDateStartMs,
            isHindi = isHindi,
            onDismiss = { showDatePicker = false },
            onDateSelected = { localStartMs ->
                customDateStartMs = localStartMs
                dateFilter = MessageDateFilter.CUSTOM_DATE
                showDatePicker = false
            }
        )
    }

    if (openedMessageForReader != null) {
        val openedMsg = openedMessageForReader!!
        MessageReaderDetailDialog(
            message = openedMsg,
            canViewMemberReadStatus = canViewMemberReadStatus,
            allowReplies = group?.allowReplies == true,
            allowDownloads = group?.allowDownloads == true,
            isHindi = isHindi,
            strings = strings,
            onDismiss = { openedMessageForReader = null },
            onOpenReadReceipts = {
                if (canViewMemberReadStatus) {
                    onOpenReadReceipts(openedMsg)
                }
            },
            onReply = { replyTarget = openedMsg },
            onCopy = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Chatmi Message", openedMsg.text))
                onShowFeedback("Copied to clipboard")
            },
            onForward = { forwardTargetMessage = openedMsg },
            onOpenDocument = {
                groupVm.recordMediaOrDocInteraction(openedMsg.id, userProfile.displayName, "VIEWED", 100)
                UserReadStatusCache.addReadMessageIds(context, userProfile.userId, groupVm.groupId, listOf(openedMsg.id))
                viewingDocumentMessage = openedMsg
            },
            onDownloadAttachment = {
                groupVm.recordMediaOrDocInteraction(openedMsg.id, userProfile.displayName, "DOWNLOADED", 100)
                scope.launch {
                    onShowFeedback("Preparing ${openedMsg.attachmentName.ifBlank { "file" }}...")
                    groupVm.ensureAttachmentFile(context, openedMsg).onSuccess { file ->
                        MediaStorageHelper.saveFileToDownloads(
                            context,
                            file,
                            openedMsg.attachmentName.ifBlank { file.name },
                            openedMsg.attachmentMimeType
                        ).onSuccess { savedMsg ->
                            onShowFeedback(savedMsg)
                        }.onFailure {
                            MediaStorageHelper.shareLocalFile(
                                context,
                                file,
                                openedMsg.attachmentMimeType,
                                openedMsg.attachmentName.ifBlank { "Chatmi Attachment" }
                            ).onFailure { err ->
                                onShowFeedback(err.localizedMessage ?: "Download failed")
                            }
                        }
                    }.onFailure { err ->
                        onShowFeedback(err.localizedMessage ?: "File unavailable for download.")
                    }
                }
            }
        )
    }

    // Strict Selected-Only Post Deletion Confirmation Dialog
    if (showDeleteSelectedConfirm) {
        val count = selectedDeletableIds.size
        AlertDialog(
            onDismissRequest = { showDeleteSelectedConfirm = false },
            title = { Text("Delete $count Selected ${if (count == 1) "Post" else "Posts"}?") },
            text = {
                Text(
                    "Only the $count post(s) you explicitly selected will be deleted from this group. " +
                        "All unselected posts remain untouched, and any posts backed up to your Google Drive remain safely saved."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toDelete = selectedDeletableIds.toList()
                        showDeleteSelectedConfirm = false
                        groupVm.deleteSelectedMessages(toDelete) {
                            selectionMode = false
                            selectedMessageIds = emptySet()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_selected_posts_button")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete Selected ($count)")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteSelectedConfirm = false }) { Text("Cancel") }
            }
        )
    }

    // Google Drive Email Backup Dialog for All Posts
    if (showDriveBackupDialog) {
        val activePosts = messages.filter { !it.deleted }
        val groupTitle = group?.name ?: "Chatmi Group"
        val userEmailDisplay = userProfile.email.ifBlank { "Your Gmail Account" }

        AlertDialog(
            onDismissRequest = { if (!isBackingUpToDrive) showDriveBackupDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Google Drive Posts Backup")
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Email Drive Account",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = userEmailDisplay,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Folder: Chatmi Posts Backup • ${activePosts.size} active post(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    ToggleRow(
                        label = "Auto-Save All New Posts to Drive",
                        checked = driveConfig.autoSaveAllPosts,
                        subtitle = "Automatically saves every new post to your Gmail Google Drive once connected"
                    ) { enabled ->
                        scope.launch {
                            driveStore.setAutoSaveAllPosts(enabled)
                            onShowFeedback(if (enabled) "Google Drive auto-save enabled" else "Google Drive auto-save paused")
                        }
                    }

                    if (driveConfig.lastBackupTimestampMs > 0L) {
                        Text(
                            text = "Last backup: ${GoogleDriveBackupHelper.formatBackupTime(driveConfig.lastBackupTimestampMs)} (${driveConfig.totalBackedUpPosts} posts saved)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider()

                    Button(
                        onClick = { startGoogleDriveBackup(activePosts) },
                        enabled = activePosts.isNotEmpty() && !isBackingUpToDrive,
                        modifier = Modifier.fillMaxWidth().testTag("drive_save_all_posts_button")
                    ) {
                        if (isBackingUpToDrive) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Saving to Google Drive...")
                        } else {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save All ${activePosts.size} Posts to Google Drive")
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            if (activePosts.isEmpty()) {
                                onShowFeedback("No posts available to save.")
                            } else {
                                pendingSafExportText = GoogleDriveBackupHelper.buildPostsBackupDocument(
                                    groupName = groupTitle,
                                    userEmail = userProfile.email,
                                    posts = activePosts
                                )
                                runCatching {
                                    safBackupLauncher.launch(
                                        GoogleDriveBackupHelper.buildSuggestedBackupFileName(groupTitle)
                                    )
                                }.onFailure {
                                    pendingSafExportText = ""
                                    onShowFeedback("Unable to open file save dialog on this device.")
                                }
                            }
                        },
                        enabled = activePosts.isNotEmpty() && !isBackingUpToDrive,
                        modifier = Modifier.fillMaxWidth().testTag("drive_saf_export_button")
                    ) {
                        Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Backup File to Drive / Device")
                    }

                    OutlinedButton(
                        onClick = {
                            GoogleDriveBackupHelper.shareBackupViaEmailOrDrive(
                                context = context,
                                recipientEmail = userProfile.email,
                                groupName = groupTitle,
                                posts = activePosts
                            ).onFailure { err ->
                                onShowFeedback(err.localizedMessage ?: "Unable to open email backup")
                            }
                        },
                        enabled = activePosts.isNotEmpty() && !isBackingUpToDrive,
                        modifier = Modifier.fillMaxWidth().testTag("drive_email_backup_button")
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Send Posts Backup to Email")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showDriveBackupDialog = false },
                    enabled = !isBackingUpToDrive
                ) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun AttachOptionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
private fun MessageBubbleCard(
    message: GroupMessage,
    isMine: Boolean,
    isUnread: Boolean,
    isHindi: Boolean,
    canViewMemberReadStatus: Boolean,
    canModerate: Boolean,
    canDelete: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    allowReplies: Boolean,
    allowDownloads: Boolean,
    strings: ChatmiStrings,
    onOpenMessage: () -> Unit,
    onToggleSelect: () -> Unit,
    onStartSelectToDelete: () -> Unit,
    onSavePostToDrive: () -> Unit,
    onJoinHdCall: () -> Unit = {},
    onEnsureFile: suspend (GroupMessage, (Float) -> Unit) -> Result<File>,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onForward: () -> Unit,
    onReadInfo: () -> Unit,
    onPinToggle: () -> Unit,
    onReport: () -> Unit,
    onOpenDocument: () -> Unit,
    onDownloadAttachment: () -> Unit,
    onImageViewed: () -> Unit,
    onVideoStarted: (Int) -> Unit,
    onVideoCompleted: () -> Unit,
    onAudioStarted: (Int) -> Unit,
    onAudioCompleted: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val cardBg = when {
        isSelected -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.96f)
        message.contentType == "ANNOUNCEMENT" -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.94f)
        isMine -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.95f)
        isUnread -> MaterialTheme.colorScheme.surface.copy(alpha = 0.98f)
        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
    }
    val isLightBubbleBg = cardBg.luminance() > 0.45f
    val bubblePrimaryTextColor = if (isLightBubbleBg) HeroInkBlack else MaterialTheme.colorScheme.onSurface
    val bubbleSecondaryTextColor = if (isLightBubbleBg) HeroInkCharcoal else MaterialTheme.colorScheme.onSurfaceVariant

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                when {
                    selectionMode && !message.deleted -> Modifier.clickable(onClick = onToggleSelect)
                    !message.deleted -> Modifier.clickable(onClick = onOpenMessage)
                    else -> Modifier
                }
            )
            .testTag("message_card_${message.id}"),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = when {
            isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            isUnread -> BorderStroke(1.5.dp, ReceiptReadBlue.copy(alpha = 0.7f))
            else -> null
        },
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected || isUnread) 4.dp else 2.dp),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (selectionMode && !message.deleted) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { onToggleSelect() },
                            modifier = Modifier
                                .size(24.dp)
                                .testTag("msg_select_checkbox_${message.id}")
                        )
                    }
                    if (isUnread) {
                        Surface(
                            color = ReceiptReadBlue,
                            shape = CircleShape,
                            modifier = Modifier.size(9.dp)
                        ) {}
                    }
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (message.senderRole != "MEMBER") {
                        RoleBadge(role = message.senderRole)
                    }
                    if (isUnread) {
                        Surface(
                            color = ReceiptReadBlue.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = if (isHindi) "अपठित • खोलें" else "UNREAD • Open",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ReceiptReadBlue,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (message.pinned) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "Pinned",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                if (!selectionMode) {
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(32.dp).testTag("msg_menu_${message.id}")
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Message options", modifier = Modifier.size(18.dp))
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            if (canViewMemberReadStatus) {
                                DropdownMenuItem(
                                    text = { Text(strings.readInfo) },
                                    leadingIcon = { Icon(Icons.Default.DoneAll, contentDescription = null) },
                                    onClick = { menuExpanded = false; onReadInfo() }
                                )
                            }
                            if (!message.deleted) {
                                DropdownMenuItem(
                                    text = { Text("Save Post to Google Drive") },
                                    leadingIcon = { Icon(Icons.Default.CloudUpload, contentDescription = null) },
                                    onClick = { menuExpanded = false; onSavePostToDrive() }
                                )
                            }
                            if (allowReplies && !message.deleted) {
                                DropdownMenuItem(
                                    text = { Text(strings.reply) },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null) },
                                    onClick = { menuExpanded = false; onReply() }
                                )
                            }
                            if (message.text.isNotBlank() && !message.deleted) {
                                DropdownMenuItem(
                                    text = { Text(strings.copyText) },
                                    leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                    onClick = { menuExpanded = false; onCopy() }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.forwardMessage) },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Forward, contentDescription = null) },
                                    onClick = { menuExpanded = false; onForward() }
                                )
                            }
                            if (canModerate && !message.deleted) {
                                DropdownMenuItem(
                                    text = { Text(if (message.pinned) "Unpin" else strings.pinMessage) },
                                    leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) },
                                    onClick = { menuExpanded = false; onPinToggle() }
                                )
                            }
                            if (canDelete) {
                                DropdownMenuItem(
                                    text = { Text("Select to Delete") },
                                    leadingIcon = { Icon(Icons.Default.CheckBox, contentDescription = null) },
                                    onClick = { menuExpanded = false; onStartSelectToDelete() }
                                )
                            }
                            if (!isMine && !message.deleted) {
                                DropdownMenuItem(
                                    text = { Text(strings.reportMessage) },
                                    leadingIcon = { Icon(Icons.Default.Flag, contentDescription = null) },
                                    onClick = { menuExpanded = false; onReport() }
                                )
                            }
                        }
                    }
                }
            }

            if (message.contentType == "ANNOUNCEMENT") {
                Spacer(modifier = Modifier.height(6.dp))
                AnnouncementBannerChip(urgent = message.urgent)
            }

            if (message.forwardedFromGroup.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Forwarded from ${message.forwardedFromGroup}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (message.replyToSnippet.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                            text = message.replyToSenderName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = message.replyToSnippet,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (!message.deleted) {
                when (message.contentType) {
                    "DOCUMENT" -> {
                        Spacer(modifier = Modifier.height(8.dp))
                        DocumentAttachmentCard(
                            message = message,
                            allowDownloads = allowDownloads,
                            onOpenDocument = onOpenDocument,
                            onDownloadDocument = onDownloadAttachment
                        )
                    }
                    "IMAGE" -> {
                        Spacer(modifier = Modifier.height(8.dp))
                        ImageAttachmentCard(message = message, onViewed = onImageViewed)
                    }
                    "VIDEO" -> {
                        Spacer(modifier = Modifier.height(8.dp))
                        VideoAttachmentCard(
                            message = message,
                            allowDownloads = allowDownloads,
                            onEnsureFile = onEnsureFile,
                            onWatchStarted = onVideoStarted,
                            onCompletedWatching = onVideoCompleted,
                            onDownloadVideo = onDownloadAttachment
                        )
                    }
                    "AUDIO" -> {
                        Spacer(modifier = Modifier.height(8.dp))
                        AudioAttachmentCard(
                            message = message,
                            allowDownloads = allowDownloads,
                            onEnsureFile = onEnsureFile,
                            onPlayStarted = onAudioStarted,
                            onCompletedListening = onAudioCompleted,
                            onDownloadAudio = onDownloadAttachment
                        )
                    }
                }
            }

            val hdCallUrl = if (!message.deleted) HdVideoCallHelper.extractCallRoomUrl(message.text) else null
            if (hdCallUrl != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.VideoCall,
                                    contentDescription = "HD Video Call",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.Hd,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "HD Video Call Live",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "${message.senderName} started a 1080p HD Video Call",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        Button(
                            onClick = onJoinHdCall,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("join_hd_call_card_${message.id}")
                        ) {
                            Text("Join HD")
                        }
                    }
                }
            } else if (message.text.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (message.formattedStyle == "BOLD" || message.formattedStyle == "URGENT") {
                        FontWeight.SemiBold
                    } else {
                        FontWeight.Normal
                    },
                    color = if (message.deleted) bubbleSecondaryTextColor else bubblePrimaryTextColor
                )
            }

            if (message.scheduledFor != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Scheduled: ${formatTimestampFull(message.scheduledFor)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Clickable Read Receipt Summary Pill (strictly restricted to authorized active group members)
                if (canViewMemberReadStatus) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onReadInfo)
                            .testTag("read_info_pill_${message.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ReadReceiptTicks(tickState = message.tickState())
                            Text(
                                text = "${strings.readByLabel} ${formatCompactCount(message.readCount)} / ${formatCompactCount(message.totalMembersSnapshot)} (${message.readPercentage()}%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = bubbleSecondaryTextColor
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                Text(
                    text = formatTimestampShort(message.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = bubbleSecondaryTextColor
                )
            }
        }
    }
}
