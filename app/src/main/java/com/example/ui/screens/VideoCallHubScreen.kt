package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PublicProfile
import com.example.data.UiState
import com.example.data.UserMembership
import com.example.data.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.formatCompactCount

@Composable
fun VideoCallHubScreen(
    currentProfile: UserProfile,
    membershipsState: UiState<List<UserMembership>>,
    directoryUsers: List<PublicProfile>,
    isHindi: Boolean,
    onStartGroupVideoCall: (groupId: String, groupName: String) -> Unit,
    onStartDirectVideoCall: (PublicProfile) -> Unit,
    onStartInstantRoom: (roomId: String, roomTitle: String) -> Unit,
    onOpenContacts: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedSection by remember { mutableIntStateOf(0) } // 0 = All, 1 = Groups, 2 = Contacts
    var showJoinRoomDialog by remember { mutableStateOf(false) }
    var joinRoomInput by remember { mutableStateOf("") }

    val memberships = (membershipsState as? UiState.Success)?.data.orEmpty()
    val contacts = remember(directoryUsers, currentProfile.userId) {
        directoryUsers.filter {
            val uid = it.userId.ifBlank { it.id }
            uid.isNotBlank() && uid != currentProfile.userId && it.accountStatus != "SUSPENDED"
        }
    }

    val filteredGroups = remember(memberships, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) memberships
        else memberships.filter {
            it.groupName.lowercase().contains(q) || it.groupDescription.lowercase().contains(q)
        }
    }
    val filteredContacts = remember(contacts, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) contacts
        else contacts.filter {
            it.displayName.lowercase().contains(q) ||
                it.about.lowercase().contains(q) ||
                it.phoneMasked.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("video_call_hub_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Clean Top Header Bar
        item(key = "video_call_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = if (isHindi) "वीडियो कॉल" else "Video Call",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = if (isHindi) "HD वीडियो कॉलिंग" else "HD Video Calling",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isHindi) "1080p ग्रुप और प्राइवेट वीडियो कॉल" else "1080p Group & Direct Video Calls",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = {
                            showSearch = !showSearch
                            if (!showSearch) searchQuery = ""
                        },
                        modifier = Modifier.testTag("video_call_search_toggle")
                    ) {
                        Icon(
                            imageVector = if (showSearch) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = if (isHindi) "खोजें" else "Search"
                        )
                    }
                    IconButton(
                        onClick = onOpenContacts,
                        modifier = Modifier.testTag("video_call_contacts_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Contacts,
                            contentDescription = if (isHindi) "कॉन्टैक्ट लिस्ट" else "Contacts"
                        )
                    }
                }
            }
        }

        // Expandable Search Input
        item(key = "video_call_search_box") {
            AnimatedVisibility(visible = showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            if (isHindi) "ग्रुप या कॉन्टैक्ट खोजें..." else "Search group or contact to call..."
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_call_search_input")
                )
            }
        }

        // 2. Hero Instant HD Call Banner Card
        item(key = "video_call_hero_card") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF0F2942),
                                    Color(0xFF0D4F6C),
                                    Color(0xFF0E7490)
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = Color(0xFF10B981),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Hd,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "1080p FULL HD",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                            Text(
                                text = if (isHindi) "तुरंत कॉल रूम बनाएँ" else "Instant Encrypted Room",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }

                        Text(
                            text = if (isHindi) {
                                "एक टैप में नया HD वीडियो कॉल शुरू करें या लिंक से जुड़ें"
                            } else {
                                "Start a new HD Video Call in one tap or join with a link"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val cleanUid = currentProfile.userId.take(12).ifBlank { "Member" }
                                    val stamp = (System.currentTimeMillis() / 1000L).toString().takeLast(6)
                                    val roomId = "Instant_${cleanUid}_$stamp"
                                    val title = if (isHindi) {
                                        "${currentProfile.displayName.ifBlank { "मेरा" }} का वीडियो रूम"
                                    } else {
                                        "${currentProfile.displayName.ifBlank { "My" }}'s HD Call"
                                    }
                                    onStartInstantRoom(roomId, title)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF10B981),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("video_call_start_instant_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VideoCall,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isHindi) "नई कॉल शुरू करें" else "New Video Call",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = { showJoinRoomDialog = true },
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("video_call_join_link_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Link,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isHindi) "जुड़ें" else "Join",
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Filter Chips (All / Groups / Contacts)
        item(key = "video_call_filter_chips") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedSection == 0,
                    onClick = { selectedSection = 0 },
                    label = { Text(if (isHindi) "सभी" else "All") },
                    modifier = Modifier.testTag("video_call_filter_all")
                )
                FilterChip(
                    selected = selectedSection == 1,
                    onClick = { selectedSection = 1 },
                    label = { Text(if (isHindi) "ग्रुप (${filteredGroups.size})" else "Groups (${filteredGroups.size})") },
                    leadingIcon = {
                        Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("video_call_filter_groups")
                )
                FilterChip(
                    selected = selectedSection == 2,
                    onClick = { selectedSection = 2 },
                    label = { Text(if (isHindi) "सदस्य (${filteredContacts.size})" else "Contacts (${filteredContacts.size})") },
                    leadingIcon = {
                        Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("video_call_filter_contacts")
                )
            }
        }

        // 4. Group Video Call Section
        if (selectedSection == 0 || selectedSection == 1) {
            item(key = "video_call_groups_section_title") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isHindi) "ग्रुप वीडियो कॉल" else "Group Video Calls",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${filteredGroups.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            when (membershipsState) {
                is UiState.Loading -> {
                    item(key = "video_call_groups_loading") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "video_call_groups_error") {
                        EmptyStateCard(
                            icon = Icons.Default.Groups,
                            title = if (isHindi) "ग्रुप लोड नहीं हो सके" else "Unable to load groups",
                            subtitle = membershipsState.message
                        )
                    }
                }
                is UiState.Success -> {
                    if (filteredGroups.isEmpty()) {
                        item(key = "video_call_groups_empty") {
                            EmptyStateCard(
                                icon = Icons.Default.Videocam,
                                title = if (isHindi) "कोई ग्रुप नहीं मिला" else "No groups found",
                                subtitle = if (isHindi) {
                                    "किसी ग्रुप से जुड़ें या ऊपर 'नई कॉल शुरू करें' पर टैप करें।"
                                } else {
                                    "Join a group or tap 'New Video Call' above to start an instant HD call."
                                }
                            )
                        }
                    } else {
                        items(filteredGroups, key = { "vc_group_${it.groupId}" }) { group ->
                            Surface(
                                onClick = { onStartGroupVideoCall(group.groupId, group.groupName) },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                shadowElevation = 1.dp,
                                border = BorderStroke(
                                    0.5.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("video_call_group_row_${group.groupId}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    InitialsAvatar(name = group.groupName, size = 46.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = group.groupName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isHindi) {
                                                "${formatCompactCount(group.memberCount)} सदस्य • ग्रुप HD कॉल"
                                            } else {
                                                "${formatCompactCount(group.memberCount)} members • Group HD Room"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        onClick = { onStartGroupVideoCall(group.groupId, group.groupName) },
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("video_call_group_btn_${group.groupId}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Videocam,
                                                contentDescription = "Start group video call with ${group.groupName}",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(22.dp)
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

        // 5. Direct 1-to-1 Contacts Video Call Section
        if (selectedSection == 0 || selectedSection == 2) {
            item(key = "video_call_contacts_section_title") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isHindi) "सदस्यों को वीडियो कॉल करें" else "Direct Video Calls",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = onOpenContacts,
                        modifier = Modifier.testTag("video_call_see_all_contacts")
                    ) {
                        Text(if (isHindi) "सभी कॉन्टैक्ट" else "All Contacts")
                    }
                }
            }

            if (filteredContacts.isEmpty()) {
                item(key = "video_call_contacts_empty") {
                    EmptyStateCard(
                        icon = Icons.Default.Contacts,
                        title = if (isHindi) "कोई सदस्य नहीं मिला" else "No members available yet",
                        subtitle = if (isHindi) {
                            "सदस्यों को खोजने या इनवाइट करने के लिए कॉन्टैक्ट लिस्ट खोलें।"
                        } else {
                            "Open your Contact List to invite or video call Chatmi members."
                        }
                    )
                }
            } else {
                val visibleContacts = if (selectedSection == 0) filteredContacts.take(12) else filteredContacts
                items(visibleContacts, key = { "vc_contact_${it.userId.ifBlank { it.id }}" }) { member ->
                    val uid = member.userId.ifBlank { member.id }
                    val name = member.displayName.ifBlank { "Chatmi Member" }
                    Surface(
                        onClick = { onStartDirectVideoCall(member) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        shadowElevation = 1.dp,
                        border = BorderStroke(
                            0.5.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("video_call_contact_row_$uid")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            InitialsAvatar(name = name, photoUrl = member.photoUrl, size = 44.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = member.about.ifBlank {
                                        member.phoneMasked.ifBlank {
                                            if (isHindi) "1-to-1 HD वीडियो कॉल" else "1-to-1 HD Video Call"
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = { onStartDirectVideoCall(member) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("video_call_contact_btn_$uid")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Videocam,
                                    contentDescription = "Video call $name",
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "video_call_bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showJoinRoomDialog) {
        AlertDialog(
            onDismissRequest = { showJoinRoomDialog = false },
            title = {
                Text(if (isHindi) "वीडियो कॉल रूम में जुड़ें" else "Join HD Video Call")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isHindi) {
                            "चैटमी वीडियो कॉल लिंक या रूम कोड पेस्ट करें:"
                        } else {
                            "Paste a Chatmi HD call link or enter a room code:"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = joinRoomInput,
                        onValueChange = { joinRoomInput = it },
                        label = { Text(if (isHindi) "लिंक या रूम कोड" else "Call Link or Room Code") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("video_call_join_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val raw = joinRoomInput.trim()
                        joinRoomInput = ""
                        showJoinRoomDialog = false
                        if (raw.startsWith("https://", ignoreCase = true)) {
                            HdVideoCallHelper.openLiveHdRoom(context, raw)
                                .onFailure { err ->
                                    onShowFeedback(err.localizedMessage ?: "Unable to open video call link")
                                }
                        } else if (raw.isNotBlank()) {
                            onStartInstantRoom(raw, "Room $raw")
                        }
                    },
                    enabled = joinRoomInput.trim().length >= 3,
                    modifier = Modifier.testTag("video_call_confirm_join_button")
                ) {
                    Text(if (isHindi) "जुड़ें" else "Join")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJoinRoomDialog = false }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel")
                }
            }
        )
    }
}
