package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.compose.runtime.LaunchedEffect
import com.example.data.GroupInvitation
import com.example.data.HomeUnreadDashboardState
import com.example.data.PlatformConfig
import com.example.data.UiState
import com.example.data.UserMembership
import com.example.data.UserProfile
import com.example.data.WallpaperConfig
import com.example.i18n.ChatmiStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HomeAppUpdateBanner
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.WallpaperBackdrop
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatTimestampShort
import com.example.ui.components.hasRichPhotoOrPatternWallpaper
import com.example.ui.theme.HeroAccentCrimson
import com.example.ui.theme.HeroInkBlack
import com.example.ui.theme.HeroInkCharcoal
import com.example.ui.theme.ReceiptReadBlue
import com.example.ui.theme.VerifiedEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeDashboardScreen(
    profile: UserProfile?,
    membershipsState: UiState<List<UserMembership>>,
    invitationsState: UiState<List<GroupInvitation>>,
    unreadDashboard: HomeUnreadDashboardState = HomeUnreadDashboardState(),
    wallpaperConfig: WallpaperConfig,
    platformConfig: PlatformConfig,
    isHindi: Boolean,
    strings: ChatmiStrings,
    onOpenGroup: (String) -> Unit,
    onCreateGroupClick: () -> Unit,
    onAcceptInvitation: (GroupInvitation) -> Unit,
    onDeclineInvitation: (GroupInvitation) -> Unit,
    onJoinByCode: (String) -> Unit,
    onOpenQrScanner: () -> Unit = {},
    onOpenContacts: () -> Unit,
    onOpenBulkMessage: () -> Unit = {},
    onOpenProfile: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenWallpaperStudio: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onOpenAdminDashboard: () -> Unit,
    unreadAlertsCount: Int = 0,
    onOpenNotifications: () -> Unit = {}
) {
    var showInviteDialog by remember { mutableStateOf(false) }
    var showToolsFolderSheet by remember { mutableStateOf(false) }
    var inviteCodeInput by remember { mutableStateOf("") }

    val memberships = (membershipsState as? UiState.Success)?.data.orEmpty()
    val invitations = (invitationsState as? UiState.Success)?.data.orEmpty()
    val richHomeBackdrop = hasRichPhotoOrPatternWallpaper(wallpaperConfig.homeWallpaperId)

    WallpaperBackdrop(
        wallpaperId = wallpaperConfig.homeWallpaperId,
        customPhotoPath = wallpaperConfig.homeCustomPhotoPath,
        dimOpacity = wallpaperConfig.homeDimOpacity,
        modifier = Modifier.fillMaxSize()
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Ultra-Slim Brand Header Bar — keeps UNREAD GROUP MESSAGES immediately at the top!
        //    All secondary tools (Scan QR, Contacts, Theme, Create Group, Invite Code, Bulk, Admin)
        //    live cleanly inside the Quick Tools Folder button on the right & their respective tabs.
        item(key = "home_compact_header_bar") {
            val headerBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
            val isLightHeader = headerBg.luminance() > 0.45f
            val brandTitleColor = if (isLightHeader) HeroInkBlack else MaterialTheme.colorScheme.onSurface

            Surface(
                color = headerBg,
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_chatmi_cm_logo),
                            contentDescription = stringResource(R.string.cd_app_logo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = 0.75.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .testTag("home_chatmi_cm_logo")
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = strings.appName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = brandTitleColor,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("home_made_in_india_label")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(Color(0xFFFF9933)))
                                        Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(Color(0xFF138808)))
                                        Text(
                                            text = "India",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                            val memberName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
                            Text(
                                text = if (isHindi) "नमस्ते, $memberName" else "Namaste, $memberName",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = onOpenSearch,
                            modifier = Modifier.testTag("home_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = if (isHindi) "खोजें" else "Search",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        FilledTonalButton(
                            onClick = { showToolsFolderSheet = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("home_tools_folder_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Apps,
                                contentDescription = if (isHindi) "मेनू फ़ोल्डर" else "Tools Menu",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isHindi) "मेनू" else "Tools",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // 2. Live unread group message rows directly at the top when any unread messages exist
        if (unreadDashboard.unreadGroups.isNotEmpty()) {
            item(key = "home_all_tab_unread_quick_rows") {
                UnreadGroupMessagesCardList(
                    dashboard = unreadDashboard,
                    isHindi = isHindi,
                    onOpenGroup = onOpenGroup
                )
            }
        }

            item {
                HomeSectionHeader(
                    title = strings.myGroups,
                    badgeText = "${memberships.size} Joined",
                    richBackdrop = richHomeBackdrop
                )
            }

            when (membershipsState) {
                is UiState.Loading -> {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Groups,
                            title = "Unable to load your groups",
                            subtitle = membershipsState.message
                        )
                    }
                }
                is UiState.Success -> {
                    if (memberships.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Lock,
                                title = "Private Invite-Only Groups",
                                subtitle = strings.emptyGroupsHint
                            )
                        }
                    } else {
                        items(memberships, key = { "home_my_${it.groupId}" }) { item ->
                            val liveUnread = unreadDashboard.unreadByGroupId[item.groupId]
                            Surface(
                                onClick = { onOpenGroup(item.groupId) },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                tonalElevation = 1.dp,
                                shadowElevation = 1.dp,
                                border = if (liveUnread != null) {
                                    BorderStroke(1.dp, ReceiptReadBlue.copy(alpha = 0.40f))
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_group_card_${item.groupId}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    InitialsAvatar(name = item.groupName, size = 46.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = item.groupName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = formatTimestampShort(liveUnread?.latestTimestamp ?: item.updatedAt ?: item.joinedAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (liveUnread != null) ReceiptReadBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            val previewLine = if (liveUnread != null) {
                                                "${liveUnread.latestSenderName}: ${liveUnread.latestMessagePreview}"
                                            } else {
                                                item.lastMessagePreview.ifBlank { item.groupDescription.ifBlank { "Tap to open chat" } }
                                            }
                                            Text(
                                                text = previewLine,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (liveUnread != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = if (liveUnread != null) FontWeight.Medium else FontWeight.Normal,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (liveUnread != null) {
                                                Surface(
                                                    color = ReceiptReadBlue,
                                                    shape = RoundedCornerShape(999.dp)
                                                ) {
                                                    Text(
                                                        text = if (liveUnread.unreadCount > 99) "99+" else liveUnread.unreadCount.toString(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            RoleBadge(role = item.role)
                                            Text(
                                                text = "${formatCompactCount(item.memberCount)} ${strings.members}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

        // Gentle prompt if user hasn't added their contact number or profile photo yet
        if (profile != null && profile.formattedContactNumber().isBlank()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Complete Your Member Card",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Add your mobile number & profile photo so members can reach you.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenProfile,
                            modifier = Modifier.testTag("home_complete_profile_button")
                        ) {
                            Text("Profile")
                        }
                    }
                }
            }
        }

        // Real-time App Update Banner (automatically shown whenever Admin publishes a newer version)
        if (platformConfig.hasNewerUpdate(com.example.BuildConfig.VERSION_CODE)) {
            item {
                HomeAppUpdateBanner(
                    config = platformConfig,
                    isHindi = isHindi,
                    onOpenUpdateDialog = onOpenUpdateDialog
                )
            }
        }

        // Pending Private Group Invitations (Visible ONLY to users explicitly invited!)
        if (invitations.isNotEmpty()) {
            item {
                HomeSectionHeader(
                    title = strings.discoverGroups,
                    badgeText = "${invitations.size} Pending",
                    richBackdrop = richHomeBackdrop,
                    badgeContainer = MaterialTheme.colorScheme.tertiaryContainer,
                    badgeContent = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
            items(invitations, key = { "inv_${it.groupId}" }) { invite ->
                GroupInvitationCard(
                    invitation = invite,
                    onAccept = { onAcceptInvitation(invite) },
                    onDecline = { onDeclineInvitation(invite) }
                )
            }
        }
    }
    }

    if (showToolsFolderSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showToolsFolderSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isHindi) "चैटमी टूल्स और शॉर्टकट" else "Chatmi Tools & Shortcuts",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                // Folder 1: Group Actions (Create Group, Invite Code, Scan QR)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HomeCleanListActionRow(
                            icon = Icons.Default.Add,
                            title = strings.createGroup,
                            onClick = {
                                showToolsFolderSheet = false
                                onCreateGroupClick()
                            },
                            modifier = Modifier.testTag("home_create_group_button")
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        HomeCleanListActionRow(
                            icon = Icons.Default.Link,
                            title = if (isHindi) "इनवाइट कोड से ग्रुप जुड़ें" else "Join via Invite Code",
                            onClick = {
                                showToolsFolderSheet = false
                                showInviteDialog = true
                            },
                            modifier = Modifier.testTag("home_join_code_button")
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        HomeCleanListActionRow(
                            icon = Icons.Default.QrCodeScanner,
                            title = if (isHindi) "QR कोड स्कैन करें" else "Scan Group QR Code",
                            onClick = {
                                showToolsFolderSheet = false
                                onOpenQrScanner()
                            },
                            modifier = Modifier.testTag("home_scan_qr_icon_button")
                        )
                    }
                }

                // Folder 2: Contacts & Messaging
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HomeCleanListActionRow(
                            icon = Icons.Default.Contacts,
                            title = if (isHindi) "कॉन्टैक्ट लिस्ट • चैट और इनवाइट" else "Contact List • Chat & Invite",
                            onClick = {
                                showToolsFolderSheet = false
                                onOpenContacts()
                            },
                            modifier = Modifier.testTag("home_member_contacts_button")
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        HomeCleanListActionRow(
                            icon = Icons.Default.Campaign,
                            title = if (isHindi) "ग्रुप / बल्क मैसेज (200 कॉन्टैक्ट तक)" else "Group / Bulk Message (Up to 200)",
                            onClick = {
                                showToolsFolderSheet = false
                                onOpenBulkMessage()
                            },
                            modifier = Modifier.testTag("home_bulk_message_button")
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        HomeCleanListActionRow(
                            icon = Icons.Default.Notifications,
                            title = if (unreadAlertsCount > 0) {
                                if (isHindi) "सूचनाएँ और अलर्ट ($unreadAlertsCount नए)" else "Alerts & Notifications ($unreadAlertsCount new)"
                            } else {
                                if (isHindi) "सूचनाएँ और अलर्ट" else "Alerts & Notifications"
                            },
                            onClick = {
                                showToolsFolderSheet = false
                                onOpenNotifications()
                            },
                            modifier = Modifier.testTag("home_notifications_button")
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        HomeCleanListActionRow(
                            icon = Icons.Default.Wallpaper,
                            title = if (isHindi) "वॉलपेपर और थीम स्टूडियो" else "Wallpaper & Theme Studio",
                            onClick = {
                                showToolsFolderSheet = false
                                onOpenWallpaperStudio()
                            },
                            modifier = Modifier.testTag("home_wallpaper_studio_button")
                        )
                        if (profile?.hasAdminAccess() == true) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            HomeCleanListActionRow(
                                icon = Icons.Default.AdminPanelSettings,
                                title = if (isHindi) "एडमिन डैशबोर्ड" else "Admin Dashboard",
                                onClick = {
                                    showToolsFolderSheet = false
                                    onOpenAdminDashboard()
                                },
                                modifier = Modifier.testTag("home_admin_dashboard_button")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showInviteDialog) {
        AlertDialog(
            onDismissRequest = { showInviteDialog = false },
            title = { Text(strings.joinByCode) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter an 8-character invite code, paste a Chatmi invite link, or scan a group QR code.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = inviteCodeInput,
                        onValueChange = { inviteCodeInput = it },
                        label = { Text("Invite Code / Link") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("invite_code_input")
                    )
                    FilledTonalButton(
                        onClick = {
                            showInviteDialog = false
                            onOpenQrScanner()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("dialog_scan_qr_button")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Scan QR Code (Camera / Gallery)")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val code = inviteCodeInput
                        inviteCodeInput = ""
                        showInviteDialog = false
                        onJoinByCode(code)
                    },
                    enabled = inviteCodeInput.trim().length >= 4,
                    modifier = Modifier.testTag("confirm_join_code_button")
                ) {
                    Text("Join")
                }
            },
            dismissButton = {
                TextButton(onClick = { showInviteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun HomeQuickActionTile(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = modifier.height(74.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                shape = CircleShape,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeCleanListActionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.70f),
                shape = CircleShape,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun HomeSectionHeader(
    title: String,
    badgeText: String,
    richBackdrop: Boolean,
    badgeContainer: Color = MaterialTheme.colorScheme.primaryContainer,
    badgeContent: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = if (richBackdrop) 0.90f else 0.95f),
            shape = RoundedCornerShape(999.dp),
            tonalElevation = if (richBackdrop) 1.dp else 0.dp
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = if (richBackdrop) 12.dp else 4.dp, vertical = 4.dp)
            )
        }
        StatusPill(
            text = badgeText,
            containerColor = badgeContainer,
            contentColor = badgeContent
        )
    }
}

@Composable
private fun GroupInvitationCard(
    invitation: GroupInvitation,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("invitation_card_${invitation.groupId}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InitialsAvatar(name = invitation.groupName, size = 44.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = Icons.Default.Mail,
                            contentDescription = "Group Invitation",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = invitation.groupName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Invited by ${invitation.invitedByName} • ${formatCompactCount(invitation.memberCount)} members",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (invitation.groupDescription.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = invitation.groupDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onAccept,
                    modifier = Modifier.weight(1f).testTag("accept_invite_${invitation.groupId}")
                ) {
                    Text("Accept & Join")
                }
                OutlinedButton(
                    onClick = onDecline,
                    modifier = Modifier.weight(1f).testTag("decline_invite_${invitation.groupId}")
                ) {
                    Text("Decline")
                }
            }
        }
    }
}

@Composable
fun MyGroupsScreen(
    membershipsState: UiState<List<UserMembership>>,
    strings: ChatmiStrings,
    showOnlyActiveChats: Boolean = false,
    unreadDashboard: HomeUnreadDashboardState = HomeUnreadDashboardState(),
    isHindi: Boolean = false,
    onOpenGroup: (String) -> Unit,
    onCreateGroupClick: () -> Unit,
    onJoinByCode: (String) -> Unit = {},
    onOpenContacts: () -> Unit,
    onOpenBulkMessage: () -> Unit = {},
    onOpenQrScanner: () -> Unit = {}
) {
    var query by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(false) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var inviteCodeInput by remember { mutableStateOf("") }
    // For Messages screen: top Unread / Read filter tabs (0 = Unread, 1 = Read)
    var selectedMessageTab by remember { mutableStateOf(0) }
    var userSwitchedMessageTab by remember { mutableStateOf(false) }

    LaunchedEffect(showOnlyActiveChats, unreadDashboard.isLoading, unreadDashboard.totalUnreadGroups) {
        if (showOnlyActiveChats && !userSwitchedMessageTab && !unreadDashboard.isLoading) {
            selectedMessageTab = if (unreadDashboard.totalUnreadGroups > 0) 0 else 1
        }
    }

    Scaffold(
        floatingActionButton = {
            if (!showOnlyActiveChats) {
                FloatingActionButton(
                    onClick = onCreateGroupClick,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("fab_create_group")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = strings.createGroup
                    )
                }
            }
        }
    ) { inner ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (showOnlyActiveChats) strings.navMessages else strings.myGroups,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showOnlyActiveChats) {
                            // Icon-only top bar (no text labels): Search -> QR Scan -> Contacts -> Bulk
                            IconButton(
                                onClick = {
                                    showSearchBar = !showSearchBar
                                    if (!showSearchBar) query = ""
                                },
                                modifier = Modifier.testTag("messages_search_icon_button")
                            ) {
                                Icon(
                                    imageVector = if (showSearchBar) Icons.Default.Close else Icons.Default.Search,
                                    contentDescription = if (isHindi) "खोजें" else "Search",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = onOpenQrScanner,
                                modifier = Modifier.testTag("messages_scan_qr_icon_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.QrCodeScanner,
                                    contentDescription = if (isHindi) "QR स्कैन" else "Scan QR Code",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = onOpenContacts,
                                modifier = Modifier.testTag("messages_contacts_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Contacts,
                                    contentDescription = if (isHindi) "कॉन्टैक्ट" else "Contacts",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = onOpenBulkMessage,
                                modifier = Modifier.testTag("messages_bulk_message_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Campaign,
                                    contentDescription = if (isHindi) "बल्क मैसेज" else "Bulk Message",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    showSearchBar = !showSearchBar
                                    if (!showSearchBar) query = ""
                                },
                                modifier = Modifier.testTag("groups_search_icon_button")
                            ) {
                                Icon(
                                    imageVector = if (showSearchBar) Icons.Default.Close else Icons.Default.Search,
                                    contentDescription = if (isHindi) "खोजें" else "Search",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = { showInviteDialog = true },
                                modifier = Modifier.testTag("groups_join_code_button")
                            ) {
                                Icon(Icons.Default.Link, contentDescription = strings.joinByCode)
                            }
                            IconButton(
                                onClick = onOpenQrScanner,
                                modifier = Modifier.testTag("groups_scan_qr_button")
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Group QR Code")
                            }
                            IconButton(
                                onClick = onOpenContacts,
                                modifier = Modifier.testTag("groups_contacts_button")
                            ) {
                                Icon(Icons.Default.Contacts, contentDescription = "Contacts")
                            }
                        }
                    }
                }

                // Compact Search icon expands full Search box only when tapped (both Messages & My Groups)
                if (showSearchBar) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(strings.searchPlaceholder) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { query = ""; showSearchBar = false }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = if (isHindi) "खोज बंद करें" else "Close Search"
                                )
                            }
                        },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth().testTag("groups_search_input")
                    )
                }

                // Top Unread & Read selector tabs on Messages screen
                if (showOnlyActiveChats) {
                    val allMemberships = (membershipsState as? UiState.Success)?.data.orEmpty()
                    val unreadCount = unreadDashboard.unreadGroups.size
                    val readCount = allMemberships.count { !unreadDashboard.unreadByGroupId.containsKey(it.groupId) }

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = 1.dp,
                        shadowElevation = 1.dp,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MessagesReadUnreadTab(
                                label = if (isHindi) "अपठित (Unread)" else "Unread",
                                count = unreadCount,
                                dotColor = ReceiptReadBlue,
                                selected = selectedMessageTab == 0,
                                onClick = {
                                    userSwitchedMessageTab = true
                                    selectedMessageTab = 0
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("messages_tab_unread")
                            )
                            MessagesReadUnreadTab(
                                label = if (isHindi) "पढ़े हुए (Read)" else "Read",
                                count = readCount,
                                dotColor = VerifiedEmerald,
                                selected = selectedMessageTab == 1,
                                onClick = {
                                    userSwitchedMessageTab = true
                                    selectedMessageTab = 1
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("messages_tab_read")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (membershipsState) {
                    is UiState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> {
                        EmptyStateCard(
                            icon = Icons.Default.Groups,
                            title = "Error loading groups",
                            subtitle = membershipsState.message
                        )
                    }
                    is UiState.Success -> {
                        val baseList = membershipsState.data.filter {
                            query.isBlank() ||
                                it.groupName.contains(query, ignoreCase = true) ||
                                it.lastMessagePreview.contains(query, ignoreCase = true)
                        }
                        val displayedList = if (showOnlyActiveChats) {
                            if (selectedMessageTab == 0) {
                                // Unread tab: show chats with unread messages sorted by latest unread first
                                val unreadOrder = unreadDashboard.unreadGroups.mapIndexed { idx, s -> s.groupId to idx }.toMap()
                                baseList
                                    .filter { unreadDashboard.unreadByGroupId.containsKey(it.groupId) }
                                    .sortedBy { unreadOrder[it.groupId] ?: Int.MAX_VALUE }
                            } else {
                                // Read tab: show read chats (0 unread messages)
                                baseList.filter { !unreadDashboard.unreadByGroupId.containsKey(it.groupId) }
                            }
                        } else {
                            baseList
                        }

                        if (displayedList.isEmpty()) {
                            EmptyStateCard(
                                icon = if (showOnlyActiveChats) Icons.Default.ChatBubble else Icons.Default.Groups,
                                title = when {
                                    !showOnlyActiveChats -> "No groups joined yet"
                                    selectedMessageTab == 0 -> if (isHindi) "कोई अपठित मैसेज नहीं" else "No unread messages"
                                    else -> if (isHindi) "कोई पढ़े हुए मैसेज नहीं" else "No read conversations yet"
                                },
                                subtitle = when {
                                    !showOnlyActiveChats -> strings.emptyGroupsHint
                                    selectedMessageTab == 0 -> if (isHindi) "नए ग्रुप मैसेज आते ही यहाँ दिखेंगे।" else "New unread group messages will appear here live."
                                    else -> if (isHindi) "पढ़े जा चुके ग्रुप और चैट यहाँ दिखाई देंगे।" else "Conversations you have read will appear here."
                                }
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 84.dp)
                            ) {
                                items(displayedList, key = { it.groupId }) { m ->
                                    val liveUnread = unreadDashboard.unreadByGroupId[m.groupId]
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenGroup(m.groupId) }
                                            .testTag("my_group_row_${m.groupId}"),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                        border = if (liveUnread != null) {
                                            BorderStroke(1.dp, ReceiptReadBlue.copy(alpha = 0.40f))
                                        } else {
                                            null
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            InitialsAvatar(name = m.groupName, size = 48.dp)
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = m.groupName,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = if (liveUnread != null) FontWeight.Bold else FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = formatTimestampShort(liveUnread?.latestTimestamp ?: m.updatedAt ?: m.joinedAt),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (liveUnread != null) ReceiptReadBlue else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    val previewText = if (liveUnread != null) {
                                                        "${liveUnread.latestSenderName}: ${liveUnread.latestMessagePreview}"
                                                    } else {
                                                        m.lastMessagePreview.ifBlank { m.groupDescription.ifBlank { "Tap to open group" } }
                                                    }
                                                    Text(
                                                        text = previewText,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (liveUnread != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        fontWeight = if (liveUnread != null) FontWeight.Medium else FontWeight.Normal,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (liveUnread != null) {
                                                        Surface(
                                                            color = ReceiptReadBlue,
                                                            shape = RoundedCornerShape(999.dp)
                                                        ) {
                                                            Text(
                                                                text = if (liveUnread.unreadCount > 99) "99+" else liveUnread.unreadCount.toString(),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color.White,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    RoleBadge(role = m.role)
                                                    Text(
                                                        text = "${formatCompactCount(m.memberCount)} members",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    if (m.muted) {
                                                        Icon(
                                                            imageVector = Icons.Default.NotificationsOff,
                                                            contentDescription = "Muted",
                                                            modifier = Modifier.size(14.dp),
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    if (m.urgentOnly) {
                                                        Icon(
                                                            imageVector = Icons.Default.Campaign,
                                                            contentDescription = "Urgent announcements only",
                                                            modifier = Modifier.size(14.dp),
                                                            tint = MaterialTheme.colorScheme.tertiary
                                                        )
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
            }

            // Square Create Group Button with Group + Plus icon on the right-middle of Messages screen
            if (showOnlyActiveChats) {
                Surface(
                    onClick = onCreateGroupClick,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 14.dp)
                        .size(54.dp)
                        .testTag("messages_create_group_square_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.GroupAdd,
                            contentDescription = strings.createGroup,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }

    if (showInviteDialog) {
        AlertDialog(
            onDismissRequest = { showInviteDialog = false },
            title = { Text(strings.joinByCode) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = inviteCodeInput,
                        onValueChange = { inviteCodeInput = it },
                        label = { Text("Invite Code / Link") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("groups_invite_code_input")
                    )
                    FilledTonalButton(
                        onClick = {
                            showInviteDialog = false
                            onOpenQrScanner()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("groups_dialog_scan_qr_button")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Scan Group QR Code")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val code = inviteCodeInput
                        inviteCodeInput = ""
                        showInviteDialog = false
                        onJoinByCode(code)
                    },
                    enabled = inviteCodeInput.trim().length >= 4,
                    modifier = Modifier.testTag("groups_confirm_join_code_button")
                ) {
                    Text("Join")
                }
            },
            dismissButton = {
                TextButton(onClick = { showInviteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun MessagesReadUnreadTab(
    label: String,
    count: Int,
    dotColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        Color.Transparent
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                color = if (count > 0) dotColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = if (count > 99) "99+" else count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGroupScreen(
    maxAllowedMembers: Long,
    isBusy: Boolean,
    strings: ChatmiStrings,
    onBack: () -> Unit,
    onCreate: (
        name: String,
        description: String,
        rules: String,
        category: String,
        postingMode: String,
        approvalRequired: Boolean,
        allowReplies: Boolean,
        allowDownloads: Boolean,
        discoverable: Boolean,
        maxMembers: Long
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var rules by remember { mutableStateOf("1. Be respectful to all members.\n2. No spam or unverified links.\n3. Follow admin announcements.") }
    var category by remember { mutableStateOf("Community") }
    var postingMode by remember { mutableStateOf("ALL_MEMBERS") }
    var approvalRequired by remember { mutableStateOf(false) }
    var allowReplies by remember { mutableStateOf(true) }
    var allowDownloads by remember { mutableStateOf(true) }
    var capacitySlider by remember { mutableFloatStateOf(minOf(20000f, maxAllowedMembers.toFloat())) }

    val categories = listOf("Community", "Education", "Business", "Neighborhood", "News & Alerts", "Tech")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.createGroup) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("create_group_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(100) },
                label = { Text("Group Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("group_name_input")
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(1000) },
                label = { Text("Group Description") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("group_desc_input")
            )
            OutlinedTextField(
                value = rules,
                onValueChange = { rules = it.take(2000) },
                label = { Text("Group Rules") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth().testTag("group_rules_input")
            )

            Text("Category", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { c ->
                    FilterChip(
                        selected = category == c,
                        onClick = { category = c },
                        label = { Text(c) }
                    )
                }
            }

            Text("Who can post messages?", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = postingMode == "ALL_MEMBERS",
                    onClick = { postingMode = "ALL_MEMBERS" },
                    label = { Text("All Members") }
                )
                FilterChip(
                    selected = postingMode == "MODERATORS_AND_ADMINS",
                    onClick = { postingMode = "MODERATORS_AND_ADMINS" },
                    label = { Text("Mods & Admins") }
                )
                FilterChip(
                    selected = postingMode == "ADMINS_ONLY",
                    onClick = { postingMode = "ADMINS_ONLY" },
                    label = { Text("Admins Only") }
                )
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Maximum Group Capacity: ${formatCompactCount(capacitySlider.toLong())} members",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Slider(
                        value = capacitySlider,
                        onValueChange = { capacitySlider = it },
                        valueRange = 100f..maxAllowedMembers.coerceAtLeast(1000L).toFloat()
                    )
                }
            }

            ToggleRow("Require Admin Approval to Join", approvalRequired) { approvalRequired = it }
            ToggleRow("Allow Member Replies", allowReplies) { allowReplies = it }
            ToggleRow("Allow Document / Media Downloads", allowDownloads) { allowDownloads = it }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Private group",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "Private Invite-Only Group: Only people you directly invite or share the Invite Code/Link with can see and join this group.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    onCreate(
                        name, description, rules, category, postingMode,
                        approvalRequired, allowReplies, allowDownloads, false,
                        capacitySlider.toLong()
                    )
                },
                enabled = name.trim().length >= 2 && !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_create_group_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(strings.createGroup)
                }
            }
        }
    }
}

@Composable
fun ToggleRow(
    label: String,
    checked: Boolean,
    subtitle: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
