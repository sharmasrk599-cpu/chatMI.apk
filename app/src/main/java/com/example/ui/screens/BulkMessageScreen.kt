package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BulkMessageCampaignState
import com.example.data.BulkMessagePolicy
import com.example.data.PublicProfile
import com.example.data.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.RoleBadge

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BulkMessageScreen(
    currentProfile: UserProfile,
    directoryUsers: List<PublicProfile>,
    campaignState: BulkMessageCampaignState,
    quotaRemaining: Int,
    isHindi: Boolean,
    onBack: () -> Unit,
    onRefreshQuota: () -> Unit,
    onSendToAll: (recipients: List<PublicProfile>, message: String, onStarted: () -> Unit) -> Unit,
    onRetryFailed: () -> Unit,
    onStopSending: () -> Unit,
    onResetCampaign: () -> Unit,
    onOpenPrivateChat: (String) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    LaunchedEffect(Unit) {
        onRefreshQuota()
    }

    // Tabs: 0 = Select Contacts (up to 200), 1 = Write & Preview, 2 = Delivery Status
    var activeTab by remember {
        mutableIntStateOf(if (campaignState.isSending || campaignState.items.isNotEmpty()) 2 else 0)
    }
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, WITH_PHONE, SELECTED
    var selectedUserIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var messageText by remember { mutableStateOf("") }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var showAllPreviewRecipients by remember { mutableStateOf(false) }

    val blockedSet = remember(currentProfile.blockedUserIds) { currentProfile.blockedUserIds.toSet() }

    // All active directory users excluding current user (keep blocked visible with Disabled/Blocked badge for clarity)
    val allOtherMembers = remember(directoryUsers, currentProfile.userId) {
        directoryUsers
            .asSequence()
            .filter { it.userId.isNotBlank() && it.userId != currentProfile.userId }
            .filter { it.accountStatus.equals("ACTIVE", ignoreCase = true) }
            .distinctBy { it.userId }
            .sortedWith(
                compareBy<PublicProfile> { it.userId in blockedSet }
                    .thenByDescending { it.hasContactNumber() }
                    .thenBy { it.displayName.lowercase() }
            )
            .toList()
    }

    // Auto-prune if any selected user gets blocked
    LaunchedEffect(blockedSet) {
        val pruned = selectedUserIds.filterNot { it in blockedSet }.toSet()
        if (pruned.size != selectedUserIds.size) {
            selectedUserIds = pruned
        }
    }

    val filteredMembers = remember(allOtherMembers, searchQuery, filterMode, selectedUserIds) {
        val q = searchQuery.trim()
        val qDigits = q.filter { it.isDigit() }
        allOtherMembers.filter { member ->
            val matchesFilter = when (filterMode) {
                "WITH_PHONE" -> member.hasContactNumber()
                "SELECTED" -> member.userId in selectedUserIds
                else -> true
            }
            val matchesQuery = q.isBlank() ||
                member.displayName.contains(q, ignoreCase = true) ||
                member.phoneMasked.contains(q, ignoreCase = true) ||
                (qDigits.isNotBlank() && member.phoneMasked.filter { it.isDigit() }.contains(qDigits)) ||
                member.about.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val selectedProfiles = remember(allOtherMembers, selectedUserIds) {
        allOtherMembers.filter { it.userId in selectedUserIds }
    }

    val eligibleFilteredCount = remember(filteredMembers, blockedSet) {
        filteredMembers.count { it.userId !in blockedSet }
    }

    fun toggleRecipient(member: PublicProfile) {
        if (member.userId in blockedSet) {
            onShowFeedback(
                if (isHindi) "यह यूजर ब्लॉक है — अनब्लॉक करने के बाद ही मैसेज भेजा जा सकता है।"
                else "This user is blocked. Unblock them in Settings to message them."
            )
            return
        }
        val uid = member.userId
        if (uid in selectedUserIds) {
            selectedUserIds = selectedUserIds - uid
        } else {
            if (selectedUserIds.size >= BulkMessagePolicy.MAX_RECIPIENTS) {
                onShowFeedback(
                    if (isHindi) "अधिकतम ${BulkMessagePolicy.MAX_RECIPIENTS} लोगों को ही एक बार में चुना जा सकता है।"
                    else "Maximum ${BulkMessagePolicy.MAX_RECIPIENTS} contacts can be selected at once."
                )
                return
            }
            selectedUserIds = selectedUserIds + uid
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isHindi) "ग्रुप / बल्क मैसेज" else "Group / Bulk Message",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isHindi) "अलग-अलग प्राइवेट चैट में एक मैसेज" else "Send 1 message to separate private chats",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("bulk_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Surface(
                        color = if (selectedUserIds.size >= BulkMessagePolicy.MAX_RECIPIENTS) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("bulk_selected_counter_pill")
                    ) {
                        Text(
                            text = "${selectedUserIds.size}/${BulkMessagePolicy.MAX_RECIPIENTS}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selectedUserIds.size >= BulkMessagePolicy.MAX_RECIPIENTS) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            )
        },
        bottomBar = {
            if (activeTab == 0) {
                Surface(
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                    modifier = Modifier.navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedUserIds.size}/${BulkMessagePolicy.MAX_RECIPIENTS} ${if (isHindi) "चुने गए" else "Selected"}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isHindi) "सीमा: $quotaRemaining/${BulkMessagePolicy.MAX_MESSAGES_PER_HOUR} प्रति घंटा" else "Quota: $quotaRemaining/${BulkMessagePolicy.MAX_MESSAGES_PER_HOUR} this hour",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = { activeTab = 1 },
                            enabled = selectedUserIds.isNotEmpty(),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("bulk_next_to_compose_button")
                        ) {
                            Text(if (isHindi) "मैसेज लिखें" else "Write Message")
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            } else if (activeTab == 1) {
                Surface(
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                    modifier = Modifier.navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { activeTab = 0 },
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("bulk_edit_contacts_button")
                        ) {
                            Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("${selectedUserIds.size}/${BulkMessagePolicy.MAX_RECIPIENTS}")
                        }
                        Button(
                            onClick = {
                                val err = BulkMessagePolicy.validateMessage(messageText)
                                if (err != null) {
                                    onShowFeedback(err)
                                    return@Button
                                }
                                if (selectedProfiles.isEmpty()) {
                                    onShowFeedback(if (isHindi) "कम से कम 1 कॉन्टैक्ट चुनें" else "Select at least 1 contact")
                                    return@Button
                                }
                                showConfirmDialog = true
                            },
                            enabled = selectedProfiles.isNotEmpty() && messageText.trim().isNotEmpty() && !campaignState.isSending,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("bulk_send_to_all_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isHindi) "सभी को भेजें (${selectedProfiles.size})" else "Send to All (${selectedProfiles.size})",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = activeTab) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = {
                        Text(
                            text = if (isHindi) "1. चुनें (${selectedUserIds.size})" else "1. Select (${selectedUserIds.size})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    icon = { Icon(Icons.Default.CheckBox, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("bulk_tab_select")
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = {
                        Text(
                            text = if (isHindi) "2. मैसेज व प्रीव्यू" else "2. Preview",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    icon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("bulk_tab_compose")
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    text = {
                        val badge = if (campaignState.totalCount > 0) " (${campaignState.completedCount}/${campaignState.totalCount})" else ""
                        Text(
                            text = (if (isHindi) "3. स्टेटस" else "3. Status") + badge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    icon = { Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("bulk_tab_status")
                )
            }

            when (activeTab) {
                0 -> {
                    // STEP 1: Select up to 200 Users
                    Column(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = {
                                    Text(if (isHindi) "नाम या मोबाइल नंबर से खोजें..." else "Search friends by name or number...")
                                },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                trailingIcon = if (searchQuery.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                                        }
                                    }
                                } else null,
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bulk_search_contacts_input")
                            )

                            // Filter Chips
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = filterMode == "ALL",
                                    onClick = { filterMode = "ALL" },
                                    label = { Text(if (isHindi) "सभी (${allOtherMembers.size})" else "All (${allOtherMembers.size})") }
                                )
                                FilterChip(
                                    selected = filterMode == "WITH_PHONE",
                                    onClick = { filterMode = "WITH_PHONE" },
                                    label = { Text(if (isHindi) "नंबर सहित" else "With Number") }
                                )
                                FilterChip(
                                    selected = filterMode == "SELECTED",
                                    onClick = { filterMode = "SELECTED" },
                                    label = { Text(if (isHindi) "चुने (${selectedUserIds.size})" else "Selected (${selectedUserIds.size})") }
                                )
                            }

                            // Select All (up to 200) & Deselect All Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        val updated = BulkMessagePolicy.selectUpToLimit(
                                            currentSelection = selectedUserIds,
                                            candidates = filteredMembers,
                                            blockedUserIds = blockedSet,
                                            currentUserId = currentProfile.userId,
                                            maxLimit = BulkMessagePolicy.MAX_RECIPIENTS
                                        )
                                        selectedUserIds = updated
                                        onShowFeedback(
                                            if (isHindi) "${updated.size}/${BulkMessagePolicy.MAX_RECIPIENTS} कॉन्टैक्ट चुने गए"
                                            else "Selected ${updated.size}/${BulkMessagePolicy.MAX_RECIPIENTS} contacts"
                                        )
                                    },
                                    enabled = eligibleFilteredCount > 0 && selectedUserIds.size < BulkMessagePolicy.MAX_RECIPIENTS,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("bulk_select_all_button")
                                ) {
                                    Icon(Icons.Default.SelectAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isHindi) "सभी चुनें (Max 200)" else "Select All (Max 200)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        selectedUserIds = emptySet()
                                        onShowFeedback(if (isHindi) "सभी चयन हटाए गए" else "All contacts deselected")
                                    },
                                    enabled = selectedUserIds.isNotEmpty(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("bulk_deselect_all_button")
                                ) {
                                    Icon(Icons.Default.Deselect, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isHindi) "सभी हटाएँ" else "Deselect All",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (filteredMembers.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                EmptyStateCard(
                                    icon = Icons.Default.Groups,
                                    title = if (isHindi) "कोई कॉन्टैक्ट नहीं मिला" else "No Contacts Found",
                                    subtitle = if (isHindi) {
                                        "खोज बदलें या नए दोस्तों को ChatMI से जुड़ने के लिए आमंत्रित करें।"
                                    } else {
                                        "Try a different search filter or invite friends to join ChatMI."
                                    }
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("bulk_contacts_list"),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(filteredMembers, key = { "bulk_member_${it.userId}" }) { member ->
                                    val isBlocked = member.userId in blockedSet
                                    val isSelected = member.userId in selectedUserIds
                                    BulkSelectableContactRow(
                                        member = member,
                                        isSelected = isSelected,
                                        isBlocked = isBlocked,
                                        isHindi = isHindi,
                                        onToggle = { toggleRecipient(member) }
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // STEP 2: Write One Message + Live Message & Recipient Preview
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Privacy & Anti-Spam Notice
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (isHindi) {
                                        "प्रत्येक चुने गए व्यक्ति को अलग प्राइवेट चैट में मैसेज मिलेगा। ब्लॉक किए गए यूजर सुरक्षित रूप से बाहर रखे जाते हैं। (शेष सीमा: $quotaRemaining/${BulkMessagePolicy.MAX_MESSAGES_PER_HOUR}/घंटा)"
                                    } else {
                                        "Each recipient receives this message in their own separate Private Chat. Blocked users are automatically excluded. (Hourly quota left: $quotaRemaining/${BulkMessagePolicy.MAX_MESSAGES_PER_HOUR})"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }

                        // Write One Message Box
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isHindi) "अपना मैसेज लिखें" else "Write Your Message",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${messageText.length}/${BulkMessagePolicy.MAX_MESSAGE_LENGTH}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedTextField(
                                    value = messageText,
                                    onValueChange = { messageText = it.take(BulkMessagePolicy.MAX_MESSAGE_LENGTH) },
                                    placeholder = {
                                        Text(
                                            if (isHindi) "यहाँ अपना मैसेज लिखें — यही मैसेज सभी चुने हुए लोगों को अलग-अलग प्राइवेट चैट में जाएगा..."
                                            else "Type your message once — it will be delivered separately to every selected person's private chat..."
                                        )
                                    },
                                    minLines = 4,
                                    maxLines = 8,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bulk_message_input")
                                )
                            }
                        }

                        // Live Message Preview Card
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bulk_message_preview_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Campaign,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = if (isHindi) "मैसेज प्रीव्यू" else "Message Preview",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = currentProfile.displayName.ifBlank { "You" },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = messageText.trim().ifBlank {
                                                if (isHindi) "(आपका मैसेज यहाँ प्रीव्यू में दिखेगा)" else "(Your message preview will appear here)"
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }

                                HorizontalDivider()

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isHindi) {
                                            "चुने गए प्राप्तकर्ता (${selectedProfiles.size}/${BulkMessagePolicy.MAX_RECIPIENTS})"
                                        } else {
                                            "Selected Recipients (${selectedProfiles.size}/${BulkMessagePolicy.MAX_RECIPIENTS})"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    TextButton(onClick = { activeTab = 0 }) {
                                        Text(if (isHindi) "बदलें" else "Edit List")
                                    }
                                }

                                if (selectedProfiles.isEmpty()) {
                                    Text(
                                        text = if (isHindi) "कोई कॉन्टैक्ट नहीं चुना गया है।" else "No contacts selected yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                } else {
                                    val visibleLimit = if (showAllPreviewRecipients) selectedProfiles.size else 18
                                    val displayed = selectedProfiles.take(visibleLimit)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        displayed.forEach { person ->
                                            InputChip(
                                                selected = true,
                                                onClick = { selectedUserIds = selectedUserIds - person.userId },
                                                label = {
                                                    Text(
                                                        text = person.displayName.ifBlank { "Member" },
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                trailingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Remove ${person.displayName}",
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            )
                                        }
                                    }
                                    if (selectedProfiles.size > 18) {
                                        TextButton(
                                            onClick = { showAllPreviewRecipients = !showAllPreviewRecipients }
                                        ) {
                                            Text(
                                                text = if (showAllPreviewRecipients) {
                                                    if (isHindi) "कम दिखाएँ" else "Show Less"
                                                } else {
                                                    if (isHindi) "+${selectedProfiles.size - 18} और लोग दिखाएँ" else "Show +${selectedProfiles.size - 18} more recipients"
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // STEP 3: Real-time Per-Recipient Delivery Status
                    BulkDeliveryStatusPanel(
                        campaign = campaignState,
                        isHindi = isHindi,
                        onOpenPrivateChat = onOpenPrivateChat,
                        onRetryFailed = onRetryFailed,
                        onStopSending = onStopSending,
                        onStartNew = {
                            onResetCampaign()
                            selectedUserIds = emptySet()
                            messageText = ""
                            activeTab = 0
                        }
                    )
                }
            }
        }
    }

    // Confirmation Popup before sending to all selected contacts
    if (showConfirmDialog) {
        val cleanPreview = messageText.trim()
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = {
                Text(
                    text = if (isHindi) "मैसेज भेजने की पुष्टि करें" else "Confirm Send to All",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isHindi) {
                            "क्या आप वाकई यह मैसेज ${selectedProfiles.size} चुने गए लोगों को अलग-अलग प्राइवेट चैट में भेजना चाहते हैं?"
                        } else {
                            "Are you sure you want to send this message separately to ${selectedProfiles.size} selected contacts in their Private Chats?"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isHindi) "मैसेज प्रीव्यू:" else "Message Preview:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = cleanPreview,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    val namesSnippet = selectedProfiles.take(5).joinToString(", ") { it.displayName.ifBlank { "Member" } } +
                        if (selectedProfiles.size > 5) " +${selectedProfiles.size - 5} more" else ""
                    Text(
                        text = (if (isHindi) "प्राप्तकर्ता: " else "Recipients: ") + namesSnippet,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onSendToAll(selectedProfiles, cleanPreview) {
                            activeTab = 2
                        }
                    },
                    modifier = Modifier.testTag("bulk_confirm_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isHindi) "हाँ, सभी को भेजें" else "Confirm & Send")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmDialog = false },
                    modifier = Modifier.testTag("bulk_cancel_confirm_button")
                ) {
                    Text(if (isHindi) "रद्द करें" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun BulkSelectableContactRow(
    member: PublicProfile,
    isSelected: Boolean,
    isBlocked: Boolean,
    isHindi: Boolean,
    onToggle: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isBlocked -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.surface
            }
        ),
        border = if (isSelected) BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 2.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .testTag("bulk_contact_row_${member.userId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Checkbox(
                checked = isSelected,
                enabled = !isBlocked,
                onCheckedChange = { onToggle() },
                modifier = Modifier.testTag("bulk_contact_checkbox_${member.userId}")
            )
            InitialsAvatar(
                name = member.displayName,
                photoUrl = member.photoUrl,
                size = 42.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = member.displayName.ifBlank { "ChatMI Member" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isBlocked) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Block,
                                    contentDescription = "Blocked",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = if (isHindi) "ब्लॉक" else "Blocked",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else if (member.role != "MEMBER") {
                        RoleBadge(role = member.role)
                    }
                }
                val subtext = member.phoneMasked.ifBlank {
                    member.about.ifBlank { if (isHindi) "ChatMI सदस्य" else "ChatMI Member" }
                }
                Text(
                    text = subtext,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
