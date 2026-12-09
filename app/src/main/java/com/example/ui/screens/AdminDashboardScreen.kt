package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shop
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.AppInstallRecord
import com.example.data.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.ContentReport
import com.example.data.MediaStorageHelper
import com.example.data.PlatformConfig
import com.example.data.SocialGroup
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.i18n.ChatmiStrings
import com.example.ui.components.ContactNumberActionButtons
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatTimestampFull
import com.example.update.AppUpdateManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    currentUserId: String,
    usersState: UiState<List<UserProfile>>,
    groupsState: UiState<List<SocialGroup>>,
    reportsState: UiState<List<ContentReport>>,
    appInstallsState: UiState<List<AppInstallRecord>>,
    platformConfig: PlatformConfig,
    isBusy: Boolean,
    strings: ChatmiStrings,
    buildCsvReport: (List<UserProfile>, List<SocialGroup>, List<ContentReport>) -> String,
    onBack: () -> Unit,
    onOpenGroup: (String) -> Unit,
    onUpdateUser: (userId: String, role: String, status: String) -> Unit,
    onWarnUser: (userId: String, title: String, body: String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onResolveReport: (reportId: String, status: String, note: String) -> Unit,
    onSavePlatformConfig: (maxFileMb: Long, maxMembers: Long, batchSec: Long, allowPublic: Boolean) -> Unit,
    onPublishAppUpdate: (
        latestVersionCode: Long,
        latestVersionName: String,
        updateTitle: String,
        updateNotes: String,
        updateUrl: String,
        forceUpdate: Boolean,
        autoUpdateEnabled: Boolean,
        notifyAllUsers: Boolean,
        targetGroups: List<SocialGroup>
    ) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }

    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val groups = (groupsState as? UiState.Success)?.data.orEmpty()
    val reports = (reportsState as? UiState.Success)?.data.orEmpty()
    val appInstalls = (appInstallsState as? UiState.Success)?.data.orEmpty()

    val totalSoftwareDownloads = maxOf(appInstalls.sumOf { it.downloadCount }, users.size.toLong())
    val uniqueInstalledDevices = maxOf(appInstalls.size.toLong(), users.size.toLong())
    val updatedDevicesCount = appInstalls.count { it.appVersionCode >= platformConfig.latestVersionCode }.toLong()
    val totalMemberships = groups.sumOf { it.memberCount }
    val totalMessages = groups.sumOf { it.messageCount }
    val totalAnnouncements = groups.sumOf { it.announcementCount }
    val totalDocs = groups.sumOf { it.documentCount }
    val totalMedia = groups.sumOf { it.mediaCount }
    val openReports = reports.count { it.status == "OPEN" }
    val totalAdmins = users.count { it.hasAdminAccess() }
    var usersRoleFilter by remember { mutableStateOf("ALL") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.adminDashboard) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val csv = buildCsvReport(users, groups, reports)
                            val fileName = "chatmi_report_${System.currentTimeMillis()}.csv"
                            MediaStorageHelper.exportCsvReport(context, fileName, csv)
                                .onSuccess { onShowFeedback("Exported $it") }
                                .onFailure { onShowFeedback(it.localizedMessage ?: "Export failed") }
                        },
                        modifier = Modifier.testTag("admin_export_csv_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = strings.exportCsv)
                    }
                }
            )
        }
    ) { inner ->
        Column(modifier = Modifier.fillMaxSize().padding(inner)) {
            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 8.dp) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Overview") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("App Updates") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Users (${users.size})") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Groups (${groups.size})") })
                Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text("Reports ($openReports)") })
            }

            when (selectedTab) {
                0 -> AdminOverviewTab(
                    totalSoftwareDownloads = totalSoftwareDownloads,
                    uniqueInstalledDevices = uniqueInstalledDevices,
                    updatedDevicesCount = updatedDevicesCount,
                    totalUsers = users.size.toLong(),
                    totalAdmins = totalAdmins,
                    totalGroups = groups.size.toLong(),
                    totalMemberships = totalMemberships,
                    totalMessages = totalMessages,
                    totalAnnouncements = totalAnnouncements,
                    totalDocs = totalDocs,
                    totalMedia = totalMedia,
                    openReports = openReports.toLong(),
                    platformConfig = platformConfig,
                    onOpenAppUpdates = { selectedTab = 1 },
                    onOpenManageAdmins = {
                        usersRoleFilter = "ALL"
                        selectedTab = 2
                    },
                    onSaveConfig = onSavePlatformConfig,
                    onExportCsv = {
                        val csv = buildCsvReport(users, groups, reports)
                        MediaStorageHelper.exportCsvReport(context, "chatmi_admin_report.csv", csv)
                            .onSuccess { onShowFeedback("CSV ready to share: $it") }
                            .onFailure { onShowFeedback(it.localizedMessage ?: "CSV export failed") }
                    }
                )
                1 -> AdminAppUpdatesTab(
                    platformConfig = platformConfig,
                    groups = groups,
                    totalSoftwareDownloads = totalSoftwareDownloads,
                    uniqueInstalledDevices = uniqueInstalledDevices,
                    updatedDevicesCount = updatedDevicesCount,
                    isBusy = isBusy,
                    onPublishAppUpdate = onPublishAppUpdate,
                    onShowFeedback = onShowFeedback
                )
                2 -> AdminUsersTab(
                    currentUserId = currentUserId,
                    usersState = usersState,
                    roleFilter = usersRoleFilter,
                    onRoleFilterChange = { usersRoleFilter = it },
                    onUpdateUser = onUpdateUser,
                    onWarnUser = onWarnUser,
                    onShowFeedback = onShowFeedback
                )
                3 -> AdminGroupsTab(
                    groupsState = groupsState,
                    onOpenGroup = onOpenGroup,
                    onDeleteGroup = onDeleteGroup
                )
                4 -> AdminReportsTab(
                    reportsState = reportsState,
                    onResolveReport = onResolveReport
                )
            }
        }
    }
}

@Composable
private fun AdminOverviewTab(
    totalSoftwareDownloads: Long,
    uniqueInstalledDevices: Long,
    updatedDevicesCount: Long,
    totalUsers: Long,
    totalAdmins: Int,
    totalGroups: Long,
    totalMemberships: Long,
    totalMessages: Long,
    totalAnnouncements: Long,
    totalDocs: Long,
    totalMedia: Long,
    openReports: Long,
    platformConfig: PlatformConfig,
    onOpenAppUpdates: () -> Unit,
    onOpenManageAdmins: () -> Unit,
    onSaveConfig: (Long, Long, Long, Boolean) -> Unit,
    onExportCsv: () -> Unit
) {
    var maxFileText by remember(platformConfig.maxFileSizeMb) { mutableStateOf(platformConfig.maxFileSizeMb.toString()) }
    var maxMembersText by remember(platformConfig.maxGroupMembers) { mutableStateOf(platformConfig.maxGroupMembers.toString()) }
    var batchWindowText by remember(platformConfig.notificationBatchWindowSec) { mutableStateOf(platformConfig.notificationBatchWindowSec.toString()) }
    var allowPublic by remember(platformConfig.allowPublicGroupCreation) { mutableStateOf(platformConfig.allowPublicGroupCreation) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Prominent Total Software Downloads Card
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth().testTag("admin_total_software_downloads_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Total Software Downloads",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = formatCompactCount(totalSoftwareDownloads),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Installed Devices: ${formatCompactCount(uniqueInstalledDevices)}  •  On Latest v${platformConfig.latestVersionName}: ${formatCompactCount(updatedDevicesCount)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Total Software Downloads",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            MetricTile("Registered Users", formatCompactCount(totalUsers), Modifier.weight(1f))
            MetricTile("Total Groups", formatCompactCount(totalGroups), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            MetricTile("Active Members", formatCompactCount(totalMemberships), Modifier.weight(1f))
            MetricTile("Total Messages", formatCompactCount(totalMessages), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            MetricTile("Documents", formatCompactCount(totalDocs), Modifier.weight(1f))
            MetricTile("Videos & Audio", formatCompactCount(totalMedia), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            MetricTile("Announcements", formatCompactCount(totalAnnouncements), Modifier.weight(1f))
            MetricTile("Open Reports", formatCompactCount(openReports), Modifier.weight(1f))
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth().testTag("overview_multiple_admins_card")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Multiple App Admins ($totalAdmins Active)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Appoint more than one user as Admin to share full Admin Panel control.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = onOpenManageAdmins,
                    modifier = Modifier.fillMaxWidth().testTag("overview_manage_admins_button")
                ) {
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Manage Multiple Admins")
                }
            }
        }

        Button(
            onClick = onOpenAppUpdates,
            modifier = Modifier.fillMaxWidth().testTag("overview_open_app_updates_button")
        ) {
            Icon(Icons.Default.SystemUpdate, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Send App Update Notification (v${platformConfig.latestVersionName})")
        }

        FilledTonalButton(
            onClick = onExportCsv,
            modifier = Modifier.fillMaxWidth().testTag("overview_export_csv_button")
        ) {
            Icon(Icons.Default.Download, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Export Full Activity Report (CSV)")
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Platform Limits & Notification Throttling", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = maxFileText,
                    onValueChange = { maxFileText = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Max File Upload Size (MB)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = maxMembersText,
                    onValueChange = { maxMembersText = it.filter { c -> c.isDigit() }.take(5) },
                    label = { Text("Max Members Per Group (up to 50,000)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = batchWindowText,
                    onValueChange = { batchWindowText = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Notification Batch Window (Seconds)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ToggleRow("Allow Public Group Creation", allowPublic) { allowPublic = it }
                Button(
                    onClick = {
                        onSaveConfig(
                            maxFileText.toLongOrNull() ?: 50L,
                            maxMembersText.toLongOrNull() ?: 20000L,
                            batchWindowText.toLongOrNull() ?: 30L,
                            allowPublic
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("save_platform_config_button")
                ) {
                    Text("Save Platform Configuration")
                }
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdminUsersTab(
    currentUserId: String,
    usersState: UiState<List<UserProfile>>,
    roleFilter: String,
    onRoleFilterChange: (String) -> Unit,
    onUpdateUser: (String, String, String) -> Unit,
    onWarnUser: (String, String, String) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    var warnTarget by remember { mutableStateOf<UserProfile?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    when (usersState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> EmptyStateCard(Icons.Default.Person, "Access Notice", usersState.message, Modifier.padding(16.dp))
        is UiState.Success -> {
            val allUsers = usersState.data
            val adminsCount = allUsers.count { it.hasAdminAccess() }
            val membersCount = allUsers.size - adminsCount
            val filteredUsers = remember(allUsers, roleFilter, searchQuery) {
                allUsers
                    .filter { u ->
                        val roleMatch = when (roleFilter) {
                            "ADMINS" -> u.hasAdminAccess()
                            "MEMBERS" -> !u.hasAdminAccess()
                            else -> true
                        }
                        val queryMatch = searchQuery.isBlank() ||
                            u.displayName.contains(searchQuery, ignoreCase = true) ||
                            u.email.contains(searchQuery, ignoreCase = true) ||
                            u.phoneNumber.contains(searchQuery, ignoreCase = true)
                        roleMatch && queryMatch
                    }
                    .sortedWith(compareByDescending<UserProfile> { it.hasAdminAccess() }.thenBy { it.displayName.lowercase() })
            }

            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth().testTag("admin_users_multi_admin_banner")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "Multi-Admin Access ($adminsCount Admins)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "Tap 'Make Admin' on any user below to appoint multiple App Admins, or tap 'Remove Admin' to revoke access.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search user by name, email, or phone...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("admin_user_search_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = roleFilter == "ALL",
                                    onClick = { onRoleFilterChange("ALL") },
                                    label = { Text("All (${allUsers.size})") }
                                )
                                FilterChip(
                                    selected = roleFilter == "ADMINS",
                                    onClick = { onRoleFilterChange("ADMINS") },
                                    label = { Text("Admins ($adminsCount)") }
                                )
                                FilterChip(
                                    selected = roleFilter == "MEMBERS",
                                    onClick = { onRoleFilterChange("MEMBERS") },
                                    label = { Text("Members ($membersCount)") }
                                )
                            }
                        }
                    }
                }

                items(filteredUsers, key = { it.userId }) { user ->
                    var menuOpen by remember { mutableStateOf(false) }
                    val formattedPhone = user.formattedContactNumber()
                    val isPrimaryOwner = user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
                    val isSelf = user.userId == currentUserId
                    val isUserAdmin = user.hasAdminAccess()

                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                InitialsAvatar(name = user.displayName, photoUrl = user.photoUrl, size = 44.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = user.displayName + if (isSelf) " (You)" else "",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        RoleBadge(role = if (isPrimaryOwner) "SUPER_ADMIN" else user.role)
                                    }
                                    Text(
                                        text = user.email.ifBlank { user.userId },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (formattedPhone.isNotBlank()) {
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
                                                text = formattedPhone,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    StatusPill(
                                        text = user.accountStatus,
                                        containerColor = if (user.accountStatus == "ACTIVE") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                                        contentColor = if (user.accountStatus == "ACTIVE") MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                if (formattedPhone.isNotBlank()) {
                                    ContactNumberActionButtons(
                                        memberName = user.displayName,
                                        phoneNumber = formattedPhone,
                                        onFeedback = onShowFeedback
                                    )
                                }
                                Box {
                                    IconButton(onClick = { menuOpen = true }) {
                                        Icon(Icons.Default.MoreVert, contentDescription = "Manage user")
                                    }
                                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                        if (!isPrimaryOwner && !isSelf) {
                                            DropdownMenuItem(
                                                text = { Text(if (user.accountStatus == "ACTIVE") "Suspend Account" else "Reactivate Account") },
                                                onClick = {
                                                    menuOpen = false
                                                    val next = if (user.accountStatus == "ACTIVE") "SUSPENDED" else "ACTIVE"
                                                    onUpdateUser(user.userId, user.role, next)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Assign Admin Role") },
                                                onClick = { menuOpen = false; onUpdateUser(user.userId, "ADMIN", user.accountStatus) }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Assign Moderator Role") },
                                                onClick = { menuOpen = false; onUpdateUser(user.userId, "MODERATOR", user.accountStatus) }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Set Standard Member") },
                                                onClick = { menuOpen = false; onUpdateUser(user.userId, "MEMBER", user.accountStatus) }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Send Admin Warning") },
                                            leadingIcon = { Icon(Icons.Default.Warning, contentDescription = null) },
                                            onClick = { menuOpen = false; warnTarget = user }
                                        )
                                    }
                                }
                            }
                            if (!isPrimaryOwner && !isSelf) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    if (isUserAdmin) {
                                        OutlinedButton(
                                            onClick = { onUpdateUser(user.userId, "MEMBER", user.accountStatus) },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("toggle_app_admin_${user.userId}")
                                        ) {
                                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Remove Admin", style = MaterialTheme.typography.labelMedium)
                                        }
                                    } else {
                                        FilledTonalButton(
                                            onClick = { onUpdateUser(user.userId, "ADMIN", user.accountStatus) },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("toggle_app_admin_${user.userId}")
                                        ) {
                                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Make Admin", style = MaterialTheme.typography.labelMedium)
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

    if (warnTarget != null) {
        var warnText by remember { mutableStateOf("Please follow Chatmi Community Guidelines to avoid account suspension.") }
        AlertDialog(
            onDismissRequest = { warnTarget = null },
            title = { Text("Warn ${warnTarget!!.displayName}") },
            text = {
                OutlinedTextField(
                    value = warnText,
                    onValueChange = { warnText = it.take(400) },
                    label = { Text("Warning Message") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val u = warnTarget!!
                    warnTarget = null
                    onWarnUser(u.userId, "Official Admin Warning", warnText)
                }) { Text("Send Warning") }
            },
            dismissButton = { TextButton(onClick = { warnTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AdminGroupsTab(
    groupsState: UiState<List<SocialGroup>>,
    onOpenGroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit
) {
    var pendingDeleteGroup by remember { mutableStateOf<SocialGroup?>(null) }

    when (groupsState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> EmptyStateCard(Icons.Default.Groups, "Access Notice", groupsState.message, Modifier.padding(16.dp))
        is UiState.Success -> {
            if (groupsState.data.isEmpty()) {
                EmptyStateCard(Icons.Default.Groups, "No groups yet", "Created groups will appear here.", Modifier.padding(16.dp))
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(groupsState.data, key = { it.id }) { g ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(g.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "Owner: ${g.ownerName} • ${formatCompactCount(g.memberCount)} / ${formatCompactCount(g.maxMembers)} members",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteGroup = g },
                                        modifier = Modifier.testTag("admin_delete_group_${g.id}")
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete group", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                                Text(
                                    text = "Msgs: ${g.messageCount} • Announcements: ${g.announcementCount} • Docs: ${g.documentCount} • Media: ${g.mediaCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                OutlinedButton(onClick = { onOpenGroup(g.id) }) { Text("Inspect Group") }
                            }
                        }
                    }
                }
            }
        }
    }

    val groupToDelete = pendingDeleteGroup
    if (groupToDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteGroup = null },
            title = { Text("Delete Group?") },
            text = {
                Text("Permanently remove \"${groupToDelete.name}\" (${formatCompactCount(groupToDelete.memberCount)} members)? This action cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteGroup = null
                        onDeleteGroup(groupToDelete.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("admin_confirm_delete_group_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteGroup = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminReportsTab(
    reportsState: UiState<List<ContentReport>>,
    onResolveReport: (String, String, String) -> Unit
) {
    when (reportsState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> EmptyStateCard(Icons.Default.Flag, "Access Notice", reportsState.message, Modifier.padding(16.dp))
        is UiState.Success -> {
            if (reportsState.data.isEmpty()) {
                EmptyStateCard(Icons.Default.Flag, "Clean moderation queue", "No reported messages or abuse tickets.", Modifier.padding(16.dp))
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(reportsState.data, key = { it.id }) { report ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${report.reason} • ${report.groupName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    StatusPill(text = report.status)
                                }
                                Text(
                                    text = "Reported by ${report.reporterName} on ${formatTimestampFull(report.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (report.details.isNotBlank()) {
                                    Text(report.details, style = MaterialTheme.typography.bodySmall)
                                }
                                if (report.status == "OPEN") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onResolveReport(report.id, "RESOLVED", "Reviewed and action taken by admin.") },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Resolve") }
                                        OutlinedButton(
                                            onClick = { onResolveReport(report.id, "DISMISSED", "No policy violation found.") },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Dismiss") }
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

@Composable
private fun AdminAppUpdatesTab(
    platformConfig: PlatformConfig,
    groups: List<SocialGroup>,
    totalSoftwareDownloads: Long,
    uniqueInstalledDevices: Long,
    updatedDevicesCount: Long,
    isBusy: Boolean,
    onPublishAppUpdate: (
        latestVersionCode: Long,
        latestVersionName: String,
        updateTitle: String,
        updateNotes: String,
        updateUrl: String,
        forceUpdate: Boolean,
        autoUpdateEnabled: Boolean,
        notifyAllUsers: Boolean,
        targetGroups: List<SocialGroup>
    ) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val officialPlayStoreUrl = remember(context.packageName) {
        AppUpdateManager.buildPlayStoreWebUrl(context.packageName)
    }

    val suggestedCode = maxOf(BuildConfig.VERSION_CODE.toLong(), platformConfig.latestVersionCode) + 1L
    var versionCodeText by remember(platformConfig.latestVersionCode) { mutableStateOf(suggestedCode.toString()) }
    var versionName by remember(platformConfig.latestVersionName) {
        mutableStateOf(
            if (platformConfig.latestVersionName == "1.0") "1.1" else "${platformConfig.latestVersionName}.1"
        )
    }
    var updateTitle by remember { mutableStateOf("New Chatmi Update Available") }
    var updateNotes by remember(platformConfig.updateNotes) {
        mutableStateOf(
            platformConfig.updateNotes.ifBlank {
                "Important bug fixes, faster performance, and new improvements are ready. Please update your app on Google Play."
            }
        )
    }
    var updateUrl by remember(platformConfig.updateUrl) {
        mutableStateOf(platformConfig.updateUrl.ifBlank { officialPlayStoreUrl })
    }
    var forceUpdate by remember(platformConfig.forceUpdate) { mutableStateOf(platformConfig.forceUpdate) }
    var autoUpdateEnabled by remember(platformConfig.autoUpdateEnabled) { mutableStateOf(platformConfig.autoUpdateEnabled) }
    var notifyAllUsers by remember { mutableStateOf(true) }
    var groupBroadcastMode by remember { mutableStateOf("SELECTED") } // NONE, ALL, SELECTED
    var selectedGroupIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val urlValid = updateUrl.trim().isEmpty() || AppUpdateManager.isValidHttpsUpdateUrl(updateUrl)
    val parsedCode = versionCodeText.toLongOrNull() ?: 0L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Current status card
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Google Play Store Update Control", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "Total Software Downloads: ${formatCompactCount(totalSoftwareDownloads)}  •  Devices: ${formatCompactCount(uniqueInstalledDevices)}  •  On Latest: ${formatCompactCount(updatedDevicesCount)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})  •  Server: v${platformConfig.latestVersionName} (Build ${platformConfig.latestVersionCode})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Play Store Ready • Package: ${BuildConfig.APPLICATION_ID}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Release Details Form
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Play Store Release Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = versionCodeText,
                        onValueChange = { versionCodeText = it.filter { c -> c.isDigit() }.take(6) },
                        label = { Text("Version Code *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("update_version_code_input")
                    )
                    OutlinedTextField(
                        value = versionName,
                        onValueChange = { versionName = it.take(32) },
                        label = { Text("Version Name *") },
                        placeholder = { Text("e.g. 1.1") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("update_version_name_input")
                    )
                }
                OutlinedTextField(
                    value = updateTitle,
                    onValueChange = { updateTitle = it.take(115) },
                    label = { Text("Update Popup Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("update_title_input")
                )
                OutlinedTextField(
                    value = updateNotes,
                    onValueChange = { updateNotes = it.take(950) },
                    label = { Text("What's New / Update Description") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("update_notes_input")
                )
                OutlinedTextField(
                    value = updateUrl,
                    onValueChange = { updateUrl = it.take(1000) },
                    label = { Text("Google Play Store / Official HTTPS Link") },
                    placeholder = { Text(officialPlayStoreUrl) },
                    isError = !urlValid,
                    supportingText = {
                        if (!urlValid) {
                            Text("Must be a valid secure HTTPS URL (https://...)")
                        } else {
                            Text("Defaults to your official Google Play Store listing for 1-tap Play Store updates")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("update_url_input")
                )
                OutlinedButton(
                    onClick = {
                        updateUrl = officialPlayStoreUrl
                        onShowFeedback("Official Google Play Store link applied")
                    },
                    modifier = Modifier.fillMaxWidth().testTag("use_play_store_link_button")
                ) {
                    Icon(Icons.Default.Shop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Use Official Google Play Store Link")
                }
                OutlinedButton(
                    onClick = {
                        updateUrl = "https://github.com/sharmasrk599-cpu/chatmi.apk/releases/latest/download/ChatMI.apk"
                        onShowFeedback("GitHub ChatMI.apk download link applied")
                    },
                    modifier = Modifier.fillMaxWidth().testTag("use_github_apk_link_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Use GitHub APK Link (sharmasrk599-cpu/chatmi.apk)")
                }
                ToggleRow(
                    label = "Auto-Open Update Page on Active Devices",
                    checked = autoUpdateEnabled,
                    subtitle = "Automatically counts down 5 seconds and opens Google Play Store for users on older versions"
                ) { autoUpdateEnabled = it }
                ToggleRow(
                    label = "Mandatory Update (Block Older Versions)",
                    checked = forceUpdate,
                    subtitle = "Hides 'Later' button and requires users to update via Google Play before continuing"
                ) { forceUpdate = it }
            }
        }

        // Delivery Channels: All Installed Users + Notification Groups
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Notification & Group Broadcast", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                ToggleRow(
                    label = "Send Alert to All Installed Users",
                    checked = notifyAllUsers,
                    subtitle = "Delivers an APP_UPDATE notification to every user's Alerts inbox & phone notification tray"
                ) { notifyAllUsers = it }

                Text("Also post pinned update announcement in Groups:", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = groupBroadcastMode == "NONE",
                        onClick = { groupBroadcastMode = "NONE" },
                        label = { Text("No Groups") }
                    )
                    FilterChip(
                        selected = groupBroadcastMode == "ALL",
                        onClick = { groupBroadcastMode = "ALL" },
                        label = { Text("All Groups (${groups.size})") }
                    )
                    FilterChip(
                        selected = groupBroadcastMode == "SELECTED",
                        onClick = { groupBroadcastMode = "SELECTED" },
                        label = { Text("Select Groups") }
                    )
                }

                if (groupBroadcastMode == "SELECTED") {
                    if (groups.isEmpty()) {
                        Text(
                            text = "No groups created yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(groups, key = { it.id }) { grp ->
                                val isSelected = grp.id in selectedGroupIds
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedGroupIds = if (isSelected) {
                                            selectedGroupIds - grp.id
                                        } else {
                                            selectedGroupIds + grp.id
                                        }
                                    },
                                    label = { Text(grp.name) }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        val targetGroups = when (groupBroadcastMode) {
                            "ALL" -> groups
                            "SELECTED" -> groups.filter { it.id in selectedGroupIds }
                            else -> emptyList()
                        }
                        onPublishAppUpdate(
                            parsedCode,
                            versionName,
                            updateTitle,
                            updateNotes,
                            updateUrl,
                            forceUpdate,
                            autoUpdateEnabled,
                            notifyAllUsers,
                            targetGroups
                        )
                    },
                    enabled = parsedCode >= 1L && versionName.isNotBlank() && urlValid && !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("publish_app_update_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Publish Update & Send Notifications")
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
