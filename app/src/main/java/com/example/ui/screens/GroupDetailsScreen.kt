package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GroupMember
import com.example.data.GroupMessage
import com.example.data.MediaStorageHelper
import com.example.data.PublicProfile
import com.example.data.SocialGroup
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.i18n.ChatmiStrings
import com.example.ui.components.ContactNumberActionButtons
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GroupInviteCodeLinkCard
import com.example.ui.components.InAppDocumentViewerDialog
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.InviteQrCodeCard
import com.example.ui.components.RoleBadge
import com.example.ui.components.VideoPlayerDialog
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatTimestampFull
import com.example.ui.viewmodel.GroupChatViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupDetailsScreen(
    groupVm: GroupChatViewModel,
    groupState: UiState<SocialGroup>,
    myMember: GroupMember?,
    initialUrgentOnly: Boolean = false,
    activeMembers: List<GroupMember>,
    pendingMembers: List<GroupMember>,
    messagesState: UiState<List<GroupMessage>>,
    publicDirectory: List<PublicProfile>,
    userProfile: UserProfile,
    strings: ChatmiStrings,
    onBack: () -> Unit,
    onLeftGroup: () -> Unit,
    onOpenGroupContactPicker: (SocialGroup) -> Unit,
    onStartDirectChat: (PublicProfile) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val group = (groupState as? UiState.Success)?.data
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val isGroupAdmin = group != null && !group.id.startsWith("dm_") && (
        (myMember?.status == "ACTIVE" && myMember.canManageGroup()) ||
            group.ownerId == userProfile.userId
        )
    val canManage = myMember?.canManageGroup() == true || userProfile.hasAdminAccess()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var showManageAdminsDialog by remember { mutableStateOf(false) }
    var viewingDocMessage by remember { mutableStateOf<GroupMessage?>(null) }
    var playingVideoMessage by remember { mutableStateOf<GroupMessage?>(null) }

    // Ensure invite code lookup doc exists even for groups created before the invite_codes index was added
    LaunchedEffect(group?.id, group?.inviteCode, canManage) {
        if (group != null && canManage && group.inviteCode.isNotBlank()) {
            groupVm.ensureInviteCodeSynced(group)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(group?.name ?: "Group Details", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("group_details_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { inner ->
        if (group == null) {
            Box(modifier = Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                Text("Group details unavailable")
            }
            return@Scaffold
        }

        Column(modifier = Modifier.fillMaxSize().padding(inner)) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Info") })
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("${strings.members} (${formatCompactCount(group.memberCount)})") }
                )
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Media & Docs") })
            }

            when (selectedTab) {
                0 -> GroupInfoTab(
                    group = group,
                    myMember = myMember,
                    initialUrgentOnly = initialUrgentOnly,
                    activeMembers = activeMembers,
                    inviterName = userProfile.displayName,
                    canManage = canManage,
                    isGroupAdmin = isGroupAdmin,
                    onShowFeedback = onShowFeedback,
                    onToggleChatBoxOpen = { open -> groupVm.toggleGroupChatBoxOpen(open) },
                    onOpenManageAdmins = { showManageAdminsDialog = true },
                    onRemoveGroupAdmin = { member -> groupVm.changeMemberRole(member, "MEMBER") },
                    onToggleMute = { muted, urgentOnly -> groupVm.toggleMute(muted, urgentOnly) },
                    onSaveSettings = { n, d, r, pm, ap, ar, ad, ie, regen ->
                        groupVm.updateGroupSettings(n, d, r, pm, ap, ar, ad, ie, regen)
                    },
                    onLeave = { groupVm.leaveGroup(onLeftGroup) }
                )
                1 -> GroupMembersTab(
                    group = group,
                    activeMembers = activeMembers,
                    pendingMembers = pendingMembers,
                    publicDirectory = publicDirectory,
                    canManage = canManage,
                    isGroupAdmin = isGroupAdmin,
                    currentUserId = userProfile.userId,
                    onLoadMore = { groupVm.loadMoreMembers() },
                    onOpenAddMember = { showAddMemberDialog = true },
                    onOpenManageAdmins = { showManageAdminsDialog = true },
                    onOpenPhoneContacts = { onOpenGroupContactPicker(group) },
                    onStartDirectChat = onStartDirectChat,
                    onApprove = { groupVm.approveRequest(it) },
                    onReject = { groupVm.rejectRequest(it) },
                    onChangeRole = { member, role -> groupVm.changeMemberRole(member, role) },
                    onRemoveOrBlock = { member, block -> groupVm.removeOrBlockMember(member, block) },
                    onShowFeedback = onShowFeedback
                )
                2 -> GroupSharedMediaTab(
                    messages = messages,
                    allowDownloads = group.allowDownloads,
                    strings = strings,
                    onOpenItem = { msg ->
                        when (msg.contentType) {
                            "VIDEO" -> playingVideoMessage = msg
                            else -> {
                                groupVm.recordMediaOrDocInteraction(msg.id, userProfile.displayName, "VIEWED", 100)
                                viewingDocMessage = msg
                            }
                        }
                    },
                    onDownload = { msg ->
                        groupVm.recordMediaOrDocInteraction(msg.id, userProfile.displayName, "DOWNLOADED", 100)
                        scope.launch {
                            onShowFeedback("Downloading ${msg.attachmentName.ifBlank { "file" }}...")
                            groupVm.ensureAttachmentFile(context, msg).onSuccess { file ->
                                MediaStorageHelper.saveFileToDownloads(
                                    context,
                                    file,
                                    msg.attachmentName.ifBlank { file.name },
                                    msg.attachmentMimeType
                                ).onSuccess { saved ->
                                    onShowFeedback(saved)
                                }.onFailure {
                                    MediaStorageHelper.shareLocalFile(context, file, msg.attachmentMimeType, msg.attachmentName)
                                }
                            }.onFailure { err ->
                                onShowFeedback(err.localizedMessage ?: "File unavailable.")
                            }
                        }
                    }
                )
            }
        }
    }

    if (showAddMemberDialog && group != null) {
        var dirQuery by remember { mutableStateOf("") }
        val existingIds = activeMembers.map { it.userId }.toSet()
        val candidates = publicDirectory.filter { p ->
            p.userId !in existingIds &&
                (dirQuery.isBlank() ||
                    p.displayName.contains(dirQuery, ignoreCase = true) ||
                    p.phoneMasked.contains(dirQuery, ignoreCase = true) ||
                    p.userId.contains(dirQuery, ignoreCase = true))
        }
        AlertDialog(
            onDismissRequest = { showAddMemberDialog = false },
            title = { Text("Invite Member to Private Group") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Only invited users can see this group. Send an invite or add directly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = dirQuery,
                        onValueChange = { dirQuery = it },
                        label = { Text("Search by name, mobile, or User ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (candidates.isEmpty()) {
                        Text(
                            text = "No matching users found. Share the Invite Link or QR Code instead!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        candidates.take(8).forEach { candidate ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                InitialsAvatar(
                                    name = candidate.displayName,
                                    photoUrl = candidate.photoUrl,
                                    size = 36.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(candidate.displayName, style = MaterialTheme.typography.titleSmall)
                                    if (candidate.phoneMasked.isNotBlank()) {
                                        Text(
                                            text = candidate.phoneMasked,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                FilledTonalButton(
                                    onClick = {
                                        groupVm.inviteMemberFromDirectory(candidate, userProfile)
                                        showAddMemberDialog = false
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text("Invite")
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                TextButton(onClick = {
                                    groupVm.addMemberFromDirectory(candidate)
                                    showAddMemberDialog = false
                                }) {
                                    Text("Add")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddMemberDialog = false }) { Text("Close") }
            }
        )
    }

    if (viewingDocMessage != null && group != null) {
        val docMsg = viewingDocMessage!!
        InAppDocumentViewerDialog(
            message = docMsg,
            allowDownloads = group.allowDownloads,
            onEnsureFile = { m, cb -> groupVm.ensureAttachmentFile(context, m, cb) },
            onDownloadFile = { file ->
                groupVm.recordMediaOrDocInteraction(docMsg.id, userProfile.displayName, "DOWNLOADED", 100)
                scope.launch {
                    MediaStorageHelper.saveFileToDownloads(
                        context,
                        file,
                        docMsg.attachmentName.ifBlank { file.name },
                        docMsg.attachmentMimeType
                    ).onSuccess { saved ->
                        onShowFeedback(saved)
                    }.onFailure {
                        MediaStorageHelper.shareLocalFile(context, file, docMsg.attachmentMimeType, docMsg.attachmentName)
                    }
                }
            },
            onDismiss = { viewingDocMessage = null }
        )
    }

    if (showManageAdminsDialog && group != null && isGroupAdmin) {
        ManageGroupAdminsDialog(
            groupName = group.name,
            activeMembers = activeMembers,
            currentUserId = userProfile.userId,
            onDismiss = { showManageAdminsDialog = false },
            onSaveAdmins = { roleUpdates ->
                groupVm.updateMultipleGroupAdmins(roleUpdates) {
                    showManageAdminsDialog = false
                }
            }
        )
    }

    if (playingVideoMessage != null) {
        val vidMsg = playingVideoMessage!!
        VideoPlayerDialog(
            message = vidMsg,
            onEnsureFile = { m, cb -> groupVm.ensureAttachmentFile(context, m, cb) },
            onDismiss = { playingVideoMessage = null },
            onWatchStarted = { pct ->
                groupVm.recordMediaOrDocInteraction(vidMsg.id, userProfile.displayName, "WATCHING", pct)
            },
            onCompletedWatching = {
                groupVm.recordMediaOrDocInteraction(vidMsg.id, userProfile.displayName, "COMPLETED_WATCH", 100)
            }
        )
    }
}

@Composable
private fun GroupInfoTab(
    group: SocialGroup,
    myMember: GroupMember?,
    initialUrgentOnly: Boolean,
    activeMembers: List<GroupMember>,
    inviterName: String,
    canManage: Boolean,
    isGroupAdmin: Boolean,
    onShowFeedback: (String) -> Unit,
    onToggleChatBoxOpen: (Boolean) -> Unit,
    onOpenManageAdmins: () -> Unit,
    onRemoveGroupAdmin: (GroupMember) -> Unit,
    onToggleMute: (Boolean, Boolean) -> Unit,
    onSaveSettings: (String, String, String, String, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit,
    onLeave: () -> Unit
) {
    var name by remember(group.name) { mutableStateOf(group.name) }
    var desc by remember(group.description) { mutableStateOf(group.description) }
    var rules by remember(group.rulesText) { mutableStateOf(group.rulesText) }
    var postingMode by remember(group.postingMode) { mutableStateOf(group.postingMode) }
    var approvalRequired by remember(group.approvalRequired) { mutableStateOf(group.approvalRequired) }
    var allowReplies by remember(group.allowReplies) { mutableStateOf(group.allowReplies) }
    var allowDownloads by remember(group.allowDownloads) { mutableStateOf(group.allowDownloads) }
    var inviteEnabled by remember(group.inviteEnabled) { mutableStateOf(group.inviteEnabled) }
    var muted by remember(myMember?.muted) { mutableStateOf(myMember?.muted ?: false) }
    var urgentOnly by remember(initialUrgentOnly) { mutableStateOf(initialUrgentOnly) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                InitialsAvatar(name = group.name, size = 64.dp)
                Spacer(modifier = Modifier.height(10.dp))
                Text(group.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "${group.category} • ${formatCompactCount(group.memberCount)} / ${formatCompactCount(group.maxMembers)} members",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (group.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(group.description, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // Automatic Invite Code, Invite Link & QR Code (shown prominently right below header)
        if (!group.id.startsWith("dm_")) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Invite Code, Link & QR Code", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (group.inviteEnabled && group.inviteCode.isNotBlank()) {
                        GroupInviteCodeLinkCard(
                            groupName = group.name,
                            inviteCode = group.inviteCode,
                            inviterName = inviterName,
                            compact = false,
                            collapsible = false,
                            onFeedback = onShowFeedback
                        )
                        InviteQrCodeCard(
                            inviteCode = group.inviteCode,
                            groupName = group.name,
                            onFeedback = onShowFeedback
                        )
                        if (canManage) {
                            OutlinedButton(
                                onClick = {
                                    onSaveSettings(name, desc, rules, postingMode, approvalRequired, allowReplies, allowDownloads, inviteEnabled, true)
                                }
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Generate New Invite Code")
                            }
                        }
                    } else {
                        Text("Invite link is currently disabled by admins.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Group Rules
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Community Rules", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = group.rulesText.ifBlank { "Respect all members and avoid spam." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Member Notification Controls
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text("My Group Notifications", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                ToggleRow("Mute This Group", muted) {
                    muted = it
                    onToggleMute(muted, urgentOnly)
                }
                ToggleRow("Urgent Announcements Only", urgentOnly) {
                    urgentOnly = it
                    onToggleMute(muted, urgentOnly)
                }
            }
        }

        // Admin Settings Editor
        if (canManage) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Admin Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (isGroupAdmin) {
                        val chatOpenNow = group.postingMode == "ALL_MEMBERS"
                        val currentAdmins = activeMembers.filter { it.canManageGroup() }
                        FilledTonalButton(
                            onClick = { onToggleChatBoxOpen(!chatOpenNow) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("group_details_chat_box_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (chatOpenNow) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (chatOpenNow) {
                                    "Close Chat Box (Admin Only)"
                                } else {
                                    "Open Chat Box (All Members)"
                                }
                            )
                        }

                        // Dedicated Multiple Group Admins Setting Card
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("group_multiple_admins_card")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AdminPanelSettings,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "Group Admins (${currentAdmins.size.coerceAtLeast(1)})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "Multi-Admin",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "Appoint more than one member as Group Admin so multiple admins can manage chat & members.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                currentAdmins.take(6).forEach { adminMember ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = adminMember.displayName,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            RoleBadge(role = adminMember.role)
                                        }
                                        if (adminMember.role != "OWNER" && adminMember.userId != myMember?.userId) {
                                            TextButton(
                                                onClick = { onRemoveGroupAdmin(adminMember) },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                            ) {
                                                Text("Remove", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                                Button(
                                    onClick = onOpenManageAdmins,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("manage_group_admins_button")
                                ) {
                                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Add / Manage Multiple Admins")
                                }
                            }
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it.take(100) }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it.take(1000) }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = rules, onValueChange = { rules = it.take(2000) }, label = { Text("Rules") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = postingMode == "ALL_MEMBERS", onClick = { postingMode = "ALL_MEMBERS" }, label = { Text("All") })
                        FilterChip(selected = postingMode == "MODERATORS_AND_ADMINS", onClick = { postingMode = "MODERATORS_AND_ADMINS" }, label = { Text("Mods+") })
                        FilterChip(selected = postingMode == "ADMINS_ONLY", onClick = { postingMode = "ADMINS_ONLY" }, label = { Text("Admins Only") })
                    }
                    ToggleRow("Require Approval to Join", approvalRequired) { approvalRequired = it }
                    ToggleRow("Allow Member Replies", allowReplies) { allowReplies = it }
                    ToggleRow("Allow File Downloads", allowDownloads) { allowDownloads = it }
                    ToggleRow("Enable Invite Link", inviteEnabled) { inviteEnabled = it }
                    Button(
                        onClick = {
                            if (name.trim().isEmpty()) {
                                onShowFeedback("Group name cannot be empty.")
                            } else {
                                onSaveSettings(name.trim(), desc, rules, postingMode, approvalRequired, allowReplies, allowDownloads, inviteEnabled, false)
                            }
                        },
                        enabled = name.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().testTag("save_group_settings_button")
                    ) {
                        Text("Save Group Settings")
                    }
                }
            }
        }

        if (myMember != null && myMember.role != "OWNER") {
            OutlinedButton(
                onClick = onLeave,
                modifier = Modifier.fillMaxWidth().testTag("leave_group_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Leave Group")
            }
        }
    }
}

@Composable
private fun GroupMembersTab(
    group: SocialGroup,
    activeMembers: List<GroupMember>,
    pendingMembers: List<GroupMember>,
    publicDirectory: List<PublicProfile>,
    canManage: Boolean,
    isGroupAdmin: Boolean,
    currentUserId: String,
    onLoadMore: () -> Unit,
    onOpenAddMember: () -> Unit,
    onOpenManageAdmins: () -> Unit,
    onOpenPhoneContacts: () -> Unit,
    onStartDirectChat: (PublicProfile) -> Unit,
    onApprove: (GroupMember) -> Unit,
    onReject: (GroupMember) -> Unit,
    onChangeRole: (GroupMember, String) -> Unit,
    onRemoveOrBlock: (GroupMember, Boolean) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val directoryById = remember(publicDirectory) {
        publicDirectory.associateBy { it.userId }
    }
    val filtered = remember(activeMembers, directoryById, query) {
        activeMembers.filter { member ->
            val livePhone = directoryById[member.userId]?.phoneMasked?.takeIf { it.isNotBlank() } ?: member.phoneMasked
            query.isBlank() ||
                member.displayName.contains(query, ignoreCase = true) ||
                livePhone.contains(query, ignoreCase = true) ||
                member.role.contains(query, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search name or phone...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("member_search_input")
                )
                if (canManage) {
                    FilledTonalButton(onClick = onOpenAddMember, modifier = Modifier.testTag("add_member_button")) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "Add member")
                    }
                }
            }
        }

        if (isGroupAdmin && !group.id.startsWith("dm_")) {
            item {
                val adminCount = activeMembers.count { it.canManageGroup() }.coerceAtLeast(1)
                FilledTonalButton(
                    onClick = onOpenManageAdmins,
                    modifier = Modifier.fillMaxWidth().testTag("members_tab_manage_admins_button")
                ) {
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Manage Multiple Group Admins ($adminCount)")
                }
            }
        }

        if (canManage && !group.id.startsWith("dm_")) {
            item {
                Button(
                    onClick = onOpenPhoneContacts,
                    modifier = Modifier.fillMaxWidth().testTag("group_phone_contacts_button")
                ) {
                    Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add & Invite from Phone Contacts")
                }
            }
        }

        if (group.inviteEnabled && group.inviteCode.isNotBlank() && !group.id.startsWith("dm_")) {
            item {
                GroupInviteCodeLinkCard(
                    groupName = group.name,
                    inviteCode = group.inviteCode,
                    inviterName = group.ownerName,
                    compact = true,
                    collapsible = false,
                    onFeedback = onShowFeedback
                )
            }
        }

        if (canManage && pendingMembers.isNotEmpty()) {
            item {
                Text(
                    text = "Pending Join Requests (${pendingMembers.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Bold
                )
            }
            items(pendingMembers, key = { "pending_${it.userId}" }) { p ->
                val pDir = directoryById[p.userId]
                val pPhone = pDir?.phoneMasked?.takeIf { it.isNotBlank() } ?: p.phoneMasked
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f))) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InitialsAvatar(name = p.displayName, photoUrl = pDir?.photoUrl.orEmpty(), size = 40.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.displayName, style = MaterialTheme.typography.titleSmall)
                            if (pPhone.isNotBlank()) {
                                Text(pPhone, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Text("Requested ${formatTimestampFull(p.joinedAt)}", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { onApprove(p) }, modifier = Modifier.testTag("approve_${p.userId}")) {
                            Icon(Icons.Default.Check, contentDescription = "Approve", tint = MaterialTheme.colorScheme.secondary)
                        }
                        IconButton(onClick = { onReject(p) }, modifier = Modifier.testTag("reject_${p.userId}")) {
                            Icon(Icons.Default.Close, contentDescription = "Reject", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Showing ${filtered.size} of ${formatCompactCount(group.memberCount)} active members (paginated)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(filtered, key = { it.userId }) { member ->
            var menuOpen by remember { mutableStateOf(false) }
            val dirProfile = directoryById[member.userId]
            val livePhotoUrl = dirProfile?.photoUrl.orEmpty()
            val livePhone = dirProfile?.phoneMasked?.takeIf { it.isNotBlank() } ?: member.phoneMasked
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InitialsAvatar(name = member.displayName, photoUrl = livePhotoUrl, size = 44.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(member.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            RoleBadge(role = member.role)
                        }
                        if (livePhone.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Phone,
                                    contentDescription = "Contact number",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = livePhone,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else {
                            Text(
                                text = "Contact number not added",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (member.userId != currentUserId) {
                        IconButton(
                            onClick = {
                                val targetProfile = dirProfile ?: PublicProfile(
                                    id = member.userId,
                                    userId = member.userId,
                                    displayName = member.displayName,
                                    phoneMasked = livePhone,
                                    role = member.role
                                )
                                onStartDirectChat(targetProfile)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChatBubble,
                                contentDescription = "Chat with ${member.displayName}",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    if (livePhone.isNotBlank()) {
                        ContactNumberActionButtons(
                            memberName = member.displayName,
                            phoneNumber = livePhone,
                            onFeedback = onShowFeedback
                        )
                    }
                    if (canManage && member.userId != currentUserId && member.role != "OWNER") {
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Member actions")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Promote to Admin") },
                                    onClick = { menuOpen = false; onChangeRole(member, "ADMIN") }
                                )
                                DropdownMenuItem(
                                    text = { Text("Assign Moderator") },
                                    onClick = { menuOpen = false; onChangeRole(member, "MODERATOR") }
                                )
                                DropdownMenuItem(
                                    text = { Text("Set as Member") },
                                    onClick = { menuOpen = false; onChangeRole(member, "MEMBER") }
                                )
                                DropdownMenuItem(
                                    text = { Text("Remove from Group") },
                                    onClick = { menuOpen = false; onRemoveOrBlock(member, false) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Block Member") },
                                    onClick = { menuOpen = false; onRemoveOrBlock(member, true) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeMembers.size < group.memberCount) {
            item {
                OutlinedButton(onClick = onLoadMore, modifier = Modifier.fillMaxWidth()) {
                    Text("Load More Members")
                }
            }
        }
    }
}

@Composable
private fun GroupSharedMediaTab(
    messages: List<GroupMessage>,
    allowDownloads: Boolean,
    strings: ChatmiStrings,
    onOpenItem: (GroupMessage) -> Unit,
    onDownload: (GroupMessage) -> Unit
) {
    var mediaTab by remember { mutableStateOf("DOCUMENT") }
    val filtered = remember(messages, mediaTab) {
        messages.filter { !it.deleted && it.contentType == mediaTab }.reversed()
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mediaTab == "DOCUMENT",
                onClick = { mediaTab = "DOCUMENT" },
                label = { Text(strings.sharedDocs) }
            )
            FilterChip(
                selected = mediaTab == "VIDEO",
                onClick = { mediaTab = "VIDEO" },
                label = { Text(strings.sharedVideos) }
            )
            FilterChip(
                selected = mediaTab == "AUDIO",
                onClick = { mediaTab = "AUDIO" },
                label = { Text(strings.sharedAudio) }
            )
            FilterChip(
                selected = mediaTab == "IMAGE",
                onClick = { mediaTab = "IMAGE" },
                label = { Text("Images") }
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        if (filtered.isEmpty()) {
            EmptyStateCard(
                icon = when (mediaTab) {
                    "VIDEO" -> Icons.Default.VideoFile
                    "AUDIO" -> Icons.Default.AudioFile
                    else -> Icons.Default.Description
                },
                title = "No shared items yet",
                subtitle = "Shared files of this type will appear here with upload date, sender, and read stats."
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { msg ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when (msg.contentType) {
                                    "VIDEO" -> Icons.Default.VideoFile
                                    "AUDIO" -> Icons.Default.AudioFile
                                    else -> Icons.Default.Description
                                },
                                contentDescription = msg.contentType,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = msg.attachmentName.ifBlank { msg.text.take(40) },
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "By ${msg.senderName} • ${MediaStorageHelper.formatFileSize(msg.attachmentSizeBytes)} • ${formatTimestampFull(msg.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Read/Viewed: ${msg.readCount} • Downloads: ${msg.downloadCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            TextButton(onClick = { onOpenItem(msg) }) {
                                Text(if (msg.contentType == "VIDEO") "Play" else strings.openFile)
                            }
                            if (allowDownloads) {
                                TextButton(onClick = { onDownload(msg) }) { Text("Save") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManageGroupAdminsDialog(
    groupName: String,
    activeMembers: List<GroupMember>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onSaveAdmins: (Map<GroupMember, String>) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedAdminIds by remember(activeMembers) {
        mutableStateOf(activeMembers.filter { it.canManageGroup() }.map { it.userId }.toSet())
    }

    val filteredMembers = remember(activeMembers, searchQuery) {
        activeMembers
            .sortedWith(compareByDescending<GroupMember> { it.role == "OWNER" }
                .thenByDescending { it.role == "ADMIN" }
                .thenBy { it.displayName.lowercase() })
            .filter { m ->
                searchQuery.isBlank() ||
                    m.displayName.contains(searchQuery, ignoreCase = true) ||
                    m.phoneMasked.contains(searchQuery, ignoreCase = true)
            }
    }

    val pendingChanges = remember(activeMembers, selectedAdminIds) {
        buildMap<GroupMember, String> {
            activeMembers.forEach { member ->
                if (member.role != "OWNER" && member.userId != currentUserId) {
                    val shouldBeAdmin = member.userId in selectedAdminIds
                    val isCurrentlyAdmin = member.role == "ADMIN"
                    if (shouldBeAdmin && !isCurrentlyAdmin) {
                        put(member, "ADMIN")
                    } else if (!shouldBeAdmin && isCurrentlyAdmin) {
                        put(member, "MEMBER")
                    }
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Manage Group Admins") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Select one or more members in \"$groupName\" to make them Group Admins. (${selectedAdminIds.size} selected)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search members...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("manage_admins_search_input")
                )
                if (filteredMembers.isEmpty()) {
                    Text(
                        text = "No matching active members found. Add members to the group first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        filteredMembers.forEach { member ->
                            val isOwner = member.role == "OWNER"
                            val isSelf = member.userId == currentUserId
                            val isLocked = isOwner || isSelf
                            val isChecked = isOwner || member.userId in selectedAdminIds
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (isChecked) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isLocked) {
                                        selectedAdminIds = if (isChecked) {
                                            selectedAdminIds - member.userId
                                        } else {
                                            selectedAdminIds + member.userId
                                        }
                                    }
                                    .testTag("manage_admin_row_${member.userId}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        enabled = !isLocked,
                                        onCheckedChange = { checked ->
                                            if (!isLocked) {
                                                selectedAdminIds = if (checked) {
                                                    selectedAdminIds + member.userId
                                                } else {
                                                    selectedAdminIds - member.userId
                                                }
                                            }
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = member.displayName + if (isSelf) " (You)" else "",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            RoleBadge(role = if (isOwner) "OWNER" else if (isChecked) "ADMIN" else member.role)
                                        }
                                        if (member.phoneMasked.isNotBlank()) {
                                            Text(
                                                text = member.phoneMasked,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveAdmins(pendingChanges) },
                enabled = pendingChanges.isNotEmpty(),
                modifier = Modifier.testTag("save_group_admins_button")
            ) {
                Text(
                    if (pendingChanges.isEmpty()) "No Changes" else "Save (${pendingChanges.size})"
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
