package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.GroupInvitation
import com.example.data.PublicProfile
import com.example.data.UiState
import com.example.data.UserMembership
import com.example.data.UserNotification
import com.example.i18n.ChatmiStrings
import com.example.ui.components.ContactNumberActionButtons
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatTimestampFull

@Composable
fun NotificationsScreen(
    notificationsState: UiState<List<UserNotification>>,
    strings: ChatmiStrings,
    onBack: (() -> Unit)? = null,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: (List<UserNotification>) -> Unit,
    onOpenGroup: (String) -> Unit,
    onOpenAppUpdate: () -> Unit
) {
    var filter by remember { mutableStateOf("ALL") }
    val allList = (notificationsState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(allList, filter) {
        when (filter) {
            "UNREAD" -> allList.filter { !it.read }
            "URGENT" -> allList.filter { it.urgent || it.type in listOf("ANNOUNCEMENT", "ADMIN_WARNING", "REMINDER", "APP_UPDATE") }
            else -> allList
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("notifications_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
                Text(
                    text = strings.navNotifications,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            if (allList.any { !it.read }) {
                TextButton(
                    onClick = { onMarkAllRead(allList) },
                    modifier = Modifier.testTag("mark_all_notifications_read")
                ) {
                    Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Mark All Read")
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = filter == "ALL", onClick = { filter = "ALL" }, label = { Text("All") })
            FilterChip(selected = filter == "UNREAD", onClick = { filter = "UNREAD" }, label = { Text("Unread") })
            FilterChip(selected = filter == "URGENT", onClick = { filter = "URGENT" }, label = { Text("Urgent") })
        }
        Spacer(modifier = Modifier.height(10.dp))

        when (notificationsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                EmptyStateCard(
                    icon = Icons.Default.Notifications,
                    title = "Failed to load notifications",
                    subtitle = notificationsState.message
                )
            }
            is UiState.Success -> {
                if (filtered.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.Notifications,
                        title = "No notifications",
                        subtitle = strings.emptyNotificationsHint
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filtered, key = { it.id }) { notif ->
                            val bg = if (!notif.read) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (!notif.read) onMarkRead(notif.id)
                                        if (notif.type == "APP_UPDATE") {
                                            onOpenAppUpdate()
                                        } else if (notif.groupId.isNotBlank()) {
                                            onOpenGroup(notif.groupId)
                                        }
                                    }
                                    .testTag("notification_item_${notif.id}"),
                                colors = CardDefaults.cardColors(containerColor = bg)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = when (notif.type) {
                                            "APP_UPDATE" -> Icons.Default.SystemUpdate
                                            "ADMIN_WARNING" -> Icons.Default.Warning
                                            "ANNOUNCEMENT", "REMINDER" -> Icons.Default.Campaign
                                            else -> Icons.Default.Notifications
                                        },
                                        contentDescription = notif.type,
                                        tint = if (notif.urgent) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(notif.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            if (notif.urgent) {
                                                StatusPill(
                                                    text = "Urgent",
                                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(notif.body, style = MaterialTheme.typography.bodySmall)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "${notif.groupName.ifBlank { "Chatmi" }} • ${formatTimestampFull(notif.createdAt)}",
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
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchScreen(
    memberships: List<UserMembership>,
    invitations: List<GroupInvitation>,
    directoryUsers: List<PublicProfile>,
    strings: ChatmiStrings,
    onBack: () -> Unit,
    onOpenGroup: (String) -> Unit,
    onAcceptInvitation: (GroupInvitation) -> Unit = {},
    onShowFeedback: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var scopeFilter by remember { mutableStateOf("ALL") }

    val matchedInvitations = remember(query, invitations) {
        invitations.filter {
            query.isNotBlank() && (
                it.groupName.contains(query, ignoreCase = true) ||
                    it.groupDescription.contains(query, ignoreCase = true) ||
                    it.invitedByName.contains(query, ignoreCase = true)
                )
        }
    }
    val matchedMyGroups = remember(query, memberships) {
        memberships.filter {
            query.isNotBlank() && (
                it.groupName.contains(query, ignoreCase = true) ||
                    it.lastMessagePreview.contains(query, ignoreCase = true)
                )
        }
    }
    val matchedUsers = remember(query, scopeFilter, directoryUsers) {
        directoryUsers.filter {
            (query.isBlank() && scopeFilter == "MEMBERS") ||
                (query.isNotBlank() && (
                    it.displayName.contains(query, ignoreCase = true) ||
                        it.about.contains(query, ignoreCase = true) ||
                        it.phoneMasked.contains(query, ignoreCase = true)
                    ))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search Chatmi") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("global_search_back")) {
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
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(strings.searchPlaceholder) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("global_search_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = scopeFilter == "ALL", onClick = { scopeFilter = "ALL" }, label = { Text("All") })
                FilterChip(selected = scopeFilter == "GROUPS", onClick = { scopeFilter = "GROUPS" }, label = { Text("Groups") })
                FilterChip(selected = scopeFilter == "MEMBERS", onClick = { scopeFilter = "MEMBERS" }, label = { Text("Members") })
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (query.isBlank() && scopeFilter != "MEMBERS") {
                EmptyStateCard(
                    icon = Icons.Default.Search,
                    title = "Search your groups & member contacts",
                    subtitle = "Search by group name, member name, or mobile number. Tap 'Members' above to browse all member contact numbers."
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (scopeFilter != "MEMBERS" && matchedMyGroups.isNotEmpty()) {
                        item { Text("My Groups", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                        items(matchedMyGroups, key = { "my_${it.groupId}" }) { m ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { onOpenGroup(m.groupId) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    InitialsAvatar(name = m.groupName, size = 40.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(m.groupName, style = MaterialTheme.typography.titleSmall)
                                        Text(m.lastMessagePreview.ifBlank { "${formatCompactCount(m.memberCount)} members" }, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                    if (scopeFilter != "MEMBERS" && matchedInvitations.isNotEmpty()) {
                        item { Text("Invited Groups", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                        items(matchedInvitations, key = { "inv_${it.groupId}" }) { inv ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onAcceptInvitation(inv) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(inv.groupName, style = MaterialTheme.typography.titleSmall)
                                        Text("Invited by ${inv.invitedByName}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    FilledTonalButton(
                                        onClick = { onAcceptInvitation(inv) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("search_accept_invite_${inv.groupId}")
                                    ) {
                                        Text("Accept")
                                    }
                                }
                            }
                        }
                    }
                    if (scopeFilter != "GROUPS" && matchedUsers.isNotEmpty()) {
                        item { Text("Members Directory (${matchedUsers.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                        items(matchedUsers, key = { "usr_${it.userId}" }) { u ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    InitialsAvatar(name = u.displayName, photoUrl = u.photoUrl, size = 44.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(u.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            RoleBadge(role = u.role)
                                        }
                                        if (u.phoneMasked.isNotBlank()) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Icon(
                                                    imageVector = Icons.Default.Phone,
                                                    contentDescription = "Contact number",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = u.phoneMasked,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = u.about.ifBlank { "Mobile number not added" },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (u.phoneMasked.isNotBlank()) {
                                        ContactNumberActionButtons(
                                            memberName = u.displayName,
                                            phoneNumber = u.phoneMasked,
                                            onFeedback = onShowFeedback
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
