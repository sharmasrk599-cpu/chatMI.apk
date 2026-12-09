package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.example.data.DeviceContact
import com.example.data.DeviceContactsHelper
import com.example.data.PublicProfile
import com.example.data.SocialGroup
import com.example.data.UserMembership
import com.example.data.UserProfile
import com.example.ui.components.ContactNumberActionButtons
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GroupInviteCodeLinkCard
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatusPill
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberContactsScreen(
    currentProfile: UserProfile,
    directoryUsers: List<PublicProfile>,
    memberships: List<UserMembership>,
    targetGroup: SocialGroup? = null,
    initialTab: Int = 0,
    isBusy: Boolean = false,
    onBack: () -> Unit,
    onEditMyProfile: () -> Unit,
    onStartDirectChat: (PublicProfile) -> Unit,
    onStartHdVideoCall: (PublicProfile) -> Unit = {},
    onAddOrInviteToGroup: (groupId: String, target: PublicProfile, directAdd: Boolean) -> Unit,
    onLoadGroupForInvite: (groupId: String, onLoaded: (SocialGroup?) -> Unit) -> Unit,
    onOpenBulkMessage: () -> Unit = {},
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var query by remember { mutableStateOf("") }
    var memberFilterMode by remember { mutableStateOf("ALL") }

    var hasContactsPermission by remember { mutableStateOf(DeviceContactsHelper.hasContactsPermission(context)) }
    var showContactsDisclosure by remember { mutableStateOf(false) }
    var phoneContacts by remember { mutableStateOf<List<DeviceContact>>(emptyList()) }
    var loadingPhoneContacts by remember { mutableStateOf(false) }

    // Dialog states for picking a group to add a Chatmi user OR invite an external phone number
    var addToGroupTarget by remember { mutableStateOf<PublicProfile?>(null) }
    var externalInviteTarget by remember { mutableStateOf<Pair<DeviceContact, Boolean>?>(null) } // Pair(contact, isSms)

    val adminGroups = remember(memberships) {
        memberships.filter {
            !it.groupId.startsWith("dm_") && it.role in listOf("OWNER", "ADMIN")
        }
    }

    fun reloadPhoneContacts() {
        if (!DeviceContactsHelper.hasContactsPermission(context)) return
        scope.launch {
            loadingPhoneContacts = true
            phoneContacts = DeviceContactsHelper.loadPhoneContacts(context)
            loadingPhoneContacts = false
        }
    }

    LaunchedEffect(hasContactsPermission) {
        if (hasContactsPermission) {
            reloadPhoneContacts()
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasContactsPermission = granted
        if (granted) {
            reloadPhoneContacts()
            onShowFeedback("Phone contacts loaded")
        } else {
            onShowFeedback("Permission not granted — you can still pick any contact using 'Pick a Contact'")
        }
    }

    val singleContactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        scope.launch {
            val picked = DeviceContactsHelper.resolvePickedPhoneContact(context, uri)
            if (picked != null) {
                if (phoneContacts.none { it.normalizedTail10 == picked.normalizedTail10 && picked.normalizedTail10.isNotBlank() }) {
                    phoneContacts = listOf(picked) + phoneContacts
                }
                onShowFeedback("Loaded contact: ${picked.name}")
            } else {
                onShowFeedback("Selected contact has no phone number")
            }
        }
    }

    // Build merged Chatmi member list + lookup by last 10 phone digits
    val mergedDirectory = remember(directoryUsers, currentProfile) {
        val byId = directoryUsers.associateBy { it.userId }.toMutableMap()
        if (currentProfile.userId.isNotBlank()) {
            val ownContact = currentProfile.publicContactNumber().ifBlank { currentProfile.formattedContactNumber() }
            byId[currentProfile.userId] = PublicProfile(
                id = currentProfile.userId,
                userId = currentProfile.userId,
                displayName = currentProfile.displayName.ifBlank { "Me" },
                about = currentProfile.about,
                photoUrl = currentProfile.photoUrl,
                phoneMasked = ownContact,
                role = currentProfile.role,
                accountStatus = currentProfile.accountStatus
            )
        }
        byId.values.sortedWith(
            compareByDescending<PublicProfile> { it.hasContactNumber() }
                .thenBy { it.displayName.lowercase() }
        )
    }

    val chatmiByPhoneTail = remember(mergedDirectory) {
        buildMap<String, PublicProfile> {
            mergedDirectory.forEach { profile ->
                val tail = DeviceContactsHelper.normalizePhoneTail10(profile.phoneMasked)
                if (tail.isNotBlank() && !containsKey(tail)) {
                    put(tail, profile)
                }
            }
        }
    }

    val withPhoneCount = remember(mergedDirectory) { mergedDirectory.count { it.hasContactNumber() } }

    val filteredMembers = remember(mergedDirectory, query, memberFilterMode) {
        mergedDirectory.filter { member ->
            val matchesFilter = when (memberFilterMode) {
                "WITH_PHONE" -> member.hasContactNumber()
                "ADMINS" -> member.role in listOf("SUPER_ADMIN", "ADMIN", "MODERATOR")
                else -> true
            }
            val q = query.trim()
            val qDigits = q.filter { it.isDigit() }
            val matchesQuery = q.isBlank() ||
                member.displayName.contains(q, ignoreCase = true) ||
                member.phoneMasked.contains(q, ignoreCase = true) ||
                (qDigits.isNotBlank() && member.phoneMasked.filter { it.isDigit() }.contains(qDigits)) ||
                member.about.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val filteredPhoneContacts = remember(phoneContacts, chatmiByPhoneTail, query) {
        val q = query.trim()
        val qDigits = q.filter { it.isDigit() }
        phoneContacts
            .filter { c ->
                q.isBlank() ||
                    c.name.contains(q, ignoreCase = true) ||
                    c.phoneNumber.contains(q, ignoreCase = true) ||
                    (qDigits.isNotBlank() && c.normalizedTail10.contains(qDigits))
            }
            .sortedWith(
                compareByDescending<DeviceContact> { chatmiByPhoneTail.containsKey(it.normalizedTail10) }
                    .thenBy { it.name.lowercase() }
            )
    }

    fun triggerExternalInvite(contact: DeviceContact, viaSms: Boolean) {
        if (targetGroup != null) {
            val msg = DeviceContactsHelper.buildInviteMessage(
                inviterName = currentProfile.displayName,
                groupName = targetGroup.name,
                inviteCode = if (targetGroup.inviteEnabled) targetGroup.inviteCode else null
            )
            if (viaSms) {
                DeviceContactsHelper.sendSmsInvite(context, contact.phoneNumber, msg, onShowFeedback)
            } else {
                DeviceContactsHelper.shareInviteText(context, "Invite ${contact.name} to ${targetGroup.name}", msg, onShowFeedback)
            }
        } else if (adminGroups.isNotEmpty()) {
            externalInviteTarget = contact to viaSms
        } else {
            val msg = DeviceContactsHelper.buildInviteMessage(inviterName = currentProfile.displayName)
            if (viaSms) {
                DeviceContactsHelper.sendSmsInvite(context, contact.phoneNumber, msg, onShowFeedback)
            } else {
                DeviceContactsHelper.shareInviteText(context, "Invite ${contact.name} to Chatmi", msg, onShowFeedback)
            }
        }
    }

    fun triggerAddOrInviteChatmiUser(member: PublicProfile) {
        if (targetGroup != null) {
            onAddOrInviteToGroup(targetGroup.id, member, true)
        } else if (adminGroups.isEmpty()) {
            onShowFeedback("Create a group first to add members.")
        } else {
            addToGroupTarget = member
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (targetGroup != null) "Add to ${targetGroup.name}" else "Contact List",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Add to group, invite saved numbers & start chat",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("member_contacts_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (targetGroup == null) {
                        FilledTonalButton(
                            onClick = onOpenBulkMessage,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .testTag("contacts_bulk_message_button")
                        ) {
                            Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Bulk (200)", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (selectedTab == 0 && hasContactsPermission) {
                        IconButton(
                            onClick = { reloadPhoneContacts() },
                            modifier = Modifier.testTag("refresh_phone_contacts_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh phone contacts")
                        }
                    }
                }
            )
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Phone Contacts (${phoneContacts.size})") },
                    modifier = Modifier.testTag("tab_phone_contacts")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Chatmi Members (${mergedDirectory.size})") },
                    modifier = Modifier.testTag("tab_chatmi_members")
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (targetGroup != null && targetGroup.inviteEnabled && targetGroup.inviteCode.isNotBlank()) {
                    item {
                        GroupInviteCodeLinkCard(
                            groupName = targetGroup.name,
                            inviteCode = targetGroup.inviteCode,
                            inviterName = currentProfile.displayName,
                            compact = true,
                            collapsible = false,
                            onFeedback = onShowFeedback
                        )
                    }
                }

                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search contact name or mobile number...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth().testTag("member_contacts_search_input")
                    )
                }

                if (selectedTab == 0) {
                    // Phone Contacts Tab
                    if (!hasContactsPermission) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(Icons.Default.Contacts, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Text(
                                            text = "Show Your Saved Phone Contacts",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "Allow Contacts access to view all saved numbers from your phonebook so you can add friends to groups, send SMS/WhatsApp invites, or start chatting.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        Button(
                                            onClick = { showContactsDisclosure = true },
                                            modifier = Modifier.weight(1f).testTag("allow_phone_contacts_button")
                                        ) {
                                            Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Allow Contacts")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                                                runCatching {
                                                    singleContactPickerLauncher.launch(intent)
                                                }.onFailure {
                                                    onShowFeedback("No contacts app available on this device.")
                                                }
                                            },
                                            modifier = Modifier.weight(1f).testTag("pick_single_contact_button")
                                        ) {
                                            Text("Pick One")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (loadingPhoneContacts) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    } else if (filteredPhoneContacts.isEmpty() && hasContactsPermission) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Contacts,
                                title = "No phone contacts found",
                                subtitle = "No saved phone numbers matched your search. You can also tap 'Chatmi Members' to see registered members."
                            )
                        }
                    } else {
                        items(filteredPhoneContacts, key = { "phone_${it.id}" }) { contact ->
                            val matchedMember = chatmiByPhoneTail[contact.normalizedTail10]
                            val isMe = matchedMember?.userId == currentProfile.userId
                            PhoneContactCard(
                                contact = contact,
                                matchedMember = matchedMember,
                                isMe = isMe,
                                isBusy = isBusy,
                                targetGroup = targetGroup,
                                onChat = { if (matchedMember != null) onStartDirectChat(matchedMember) },
                                onHdVideoCall = { if (matchedMember != null) onStartHdVideoCall(matchedMember) },
                                onAddToGroup = { if (matchedMember != null) triggerAddOrInviteChatmiUser(matchedMember) },
                                onSmsInvite = { triggerExternalInvite(contact, viaSms = true) },
                                onShareInvite = { triggerExternalInvite(contact, viaSms = false) },
                                onFeedback = onShowFeedback
                            )
                        }
                    }
                } else {
                    // Chatmi Registered Members Tab
                    if (currentProfile.formattedContactNumber().isBlank()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(Icons.Default.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Add Your Contact Number", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "Save your mobile number in Profile so phonebook contacts can find and chat with you.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    FilledTonalButton(onClick = onEditMyProfile, modifier = Modifier.testTag("contacts_add_my_number_button")) {
                                        Text("Add")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = memberFilterMode == "ALL",
                                onClick = { memberFilterMode = "ALL" },
                                label = { Text("All (${mergedDirectory.size})") }
                            )
                            FilterChip(
                                selected = memberFilterMode == "WITH_PHONE",
                                onClick = { memberFilterMode = "WITH_PHONE" },
                                label = { Text("With Number ($withPhoneCount)") }
                            )
                            FilterChip(
                                selected = memberFilterMode == "ADMINS",
                                onClick = { memberFilterMode = "ADMINS" },
                                label = { Text("Admins") }
                            )
                        }
                    }

                    if (filteredMembers.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Contacts,
                                title = "No matching members",
                                subtitle = "Try another name or number, or switch to Phone Contacts to invite saved numbers."
                            )
                        }
                    } else {
                        items(filteredMembers, key = { "member_${it.userId}" }) { member ->
                            val isMe = member.userId == currentProfile.userId
                            ChatmiMemberContactCard(
                                member = member,
                                isMe = isMe,
                                isBusy = isBusy,
                                targetGroup = targetGroup,
                                onEditMe = onEditMyProfile,
                                onChat = { onStartDirectChat(member) },
                                onHdVideoCall = { onStartHdVideoCall(member) },
                                onAddToGroup = { triggerAddOrInviteChatmiUser(member) },
                                onInviteToTargetGroup = {
                                    if (targetGroup != null) {
                                        onAddOrInviteToGroup(targetGroup.id, member, false)
                                    }
                                },
                                onFeedback = onShowFeedback
                            )
                        }
                    }
                }
            }
        }
    }

    // Dialog 1: Pick a group to add/invite a Chatmi member into
    val memberForGroup = addToGroupTarget
    if (memberForGroup != null) {
        AlertDialog(
            onDismissRequest = { addToGroupTarget = null },
            title = { Text("Add ${memberForGroup.displayName} to Group") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Choose a group where you are Admin/Owner:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    adminGroups.take(10).forEach { grp ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(grp.groupName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${grp.memberCount} members", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            FilledTonalButton(
                                onClick = {
                                    addToGroupTarget = null
                                    onAddOrInviteToGroup(grp.groupId, memberForGroup, true)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text("Add") }
                            Spacer(modifier = Modifier.width(6.dp))
                            TextButton(
                                onClick = {
                                    addToGroupTarget = null
                                    onAddOrInviteToGroup(grp.groupId, memberForGroup, false)
                                }
                            ) { Text("Invite") }
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { addToGroupTarget = null }) { Text("Close") }
            }
        )
    }

    // Dialog 2: Pick which group invite link to send via SMS / Share to an unregistered phone contact
    val externalPair = externalInviteTarget
    if (externalPair != null) {
        val (contact, viaSms) = externalPair
        AlertDialog(
            onDismissRequest = { externalInviteTarget = null },
            title = { Text("Invite ${contact.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Send an invite link for one of your groups or invite them to Chatmi:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    adminGroups.take(8).forEach { grp ->
                        OutlinedButton(
                            onClick = {
                                externalInviteTarget = null
                                onLoadGroupForInvite(grp.groupId) { loaded ->
                                    val msg = DeviceContactsHelper.buildInviteMessage(
                                        inviterName = currentProfile.displayName,
                                        groupName = loaded?.name ?: grp.groupName,
                                        inviteCode = loaded?.inviteCode?.takeIf { loaded.inviteEnabled }
                                    )
                                    if (viaSms) {
                                        DeviceContactsHelper.sendSmsInvite(context, contact.phoneNumber, msg, onShowFeedback)
                                    } else {
                                        DeviceContactsHelper.shareInviteText(context, "Invite to ${grp.groupName}", msg, onShowFeedback)
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Invite to ${grp.groupName}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    FilledTonalButton(
                        onClick = {
                            externalInviteTarget = null
                            val msg = DeviceContactsHelper.buildInviteMessage(inviterName = currentProfile.displayName)
                            if (viaSms) {
                                DeviceContactsHelper.sendSmsInvite(context, contact.phoneNumber, msg, onShowFeedback)
                            } else {
                                DeviceContactsHelper.shareInviteText(context, "Invite to Chatmi", msg, onShowFeedback)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Send General Chatmi App Invite")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { externalInviteTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Dialog 3: Google Play Prominent Disclosure before requesting READ_CONTACTS permission
    if (showContactsDisclosure) {
        AlertDialog(
            onDismissRequest = { showContactsDisclosure = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Contacts,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "Contacts Permission Disclosure",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Chatmi accesses your saved contact names and phone numbers ONLY on your device so you can find friends already on Chatmi and send SMS or group invitations.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Chatmi आपके फोन कॉन्टैक्ट्स (नाम और नंबर) का उपयोग केवल आपके डिवाइस पर दोस्तों को खोजने और ग्रुप इनवाइट भेजने के लिए करता है। आपके कॉन्टैक्ट्स कभी भी किसी सर्वर पर अपलोड या किसी तीसरे पक्ष के साथ साझा नहीं किए जाते।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Privacy guarantee: Your phonebook is never uploaded, stored on servers, or shared with third parties. You can also choose 'Not Now' and use 'Pick One' without granting full Contacts permission.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showContactsDisclosure = false
                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                    },
                    modifier = Modifier.testTag("contacts_disclosure_agree_button")
                ) {
                    Text("Agree & Continue")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showContactsDisclosure = false },
                    modifier = Modifier.testTag("contacts_disclosure_decline_button")
                ) {
                    Text("Not Now")
                }
            },
            modifier = Modifier.testTag("contacts_prominent_disclosure_dialog")
        )
    }
}

@Composable
private fun PhoneContactCard(
    contact: DeviceContact,
    matchedMember: PublicProfile?,
    isMe: Boolean,
    isBusy: Boolean,
    targetGroup: SocialGroup?,
    onChat: () -> Unit,
    onHdVideoCall: () -> Unit,
    onAddToGroup: () -> Unit,
    onSmsInvite: () -> Unit,
    onShareInvite: () -> Unit,
    onFeedback: (String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().testTag("phone_contact_card_${contact.normalizedTail10}")
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InitialsAvatar(
                    name = matchedMember?.displayName?.ifBlank { contact.name } ?: contact.name,
                    photoUrl = matchedMember?.photoUrl.orEmpty(),
                    size = 46.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = contact.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (matchedMember != null) {
                            StatusPill(text = if (isMe) "You" else "On Chatmi")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                        Text(
                            text = contact.phoneNumber,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                ContactNumberActionButtons(
                    memberName = contact.name,
                    phoneNumber = contact.phoneNumber,
                    onFeedback = onFeedback
                )
            }

            if (!isMe) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (matchedMember != null) {
                        Button(
                            onClick = onChat,
                            enabled = !isBusy,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ChatBubble, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Chat", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = onHdVideoCall,
                            enabled = !isBusy,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).testTag("phone_contact_hd_video_${contact.normalizedTail10}")
                        ) {
                            Icon(Icons.Default.VideoCall, contentDescription = "HD Video Call", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("HD Call", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onAddToGroup,
                            enabled = !isBusy,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.GroupAdd, contentDescription = "Add to Group", modifier = Modifier.size(16.dp))
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onSmsInvite,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Invite (SMS)")
                        }
                        OutlinedButton(
                            onClick = onShareInvite,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share Invite")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatmiMemberContactCard(
    member: PublicProfile,
    isMe: Boolean,
    isBusy: Boolean,
    targetGroup: SocialGroup?,
    onEditMe: () -> Unit,
    onChat: () -> Unit,
    onHdVideoCall: () -> Unit,
    onAddToGroup: () -> Unit,
    onInviteToTargetGroup: () -> Unit,
    onFeedback: (String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().testTag("contact_card_${member.userId}")
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InitialsAvatar(
                    name = member.displayName,
                    photoUrl = member.photoUrl,
                    size = 48.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = member.displayName.ifBlank { "Chatmi Member" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isMe) {
                            StatusPill(text = "You")
                        }
                        RoleBadge(role = member.role)
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    if (member.hasContactNumber()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Phone,
                                contentDescription = "Phone number",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = member.phoneMasked,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Text(
                            text = "Mobile number not added yet",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (member.hasContactNumber()) {
                    ContactNumberActionButtons(
                        memberName = member.displayName,
                        phoneNumber = member.phoneMasked,
                        onFeedback = onFeedback
                    )
                } else if (isMe) {
                    TextButton(onClick = onEditMe) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }

            if (!isMe) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onChat,
                        enabled = !isBusy,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f).testTag("contact_chat_${member.userId}")
                    ) {
                        Icon(Icons.Default.ChatBubble, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Chat", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = onHdVideoCall,
                        enabled = !isBusy,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f).testTag("contact_hd_video_${member.userId}")
                    ) {
                        Icon(Icons.Default.VideoCall, contentDescription = "HD Video Call", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("HD Call", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onAddToGroup,
                        enabled = !isBusy,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("contact_add_group_${member.userId}")
                    ) {
                        Icon(Icons.Default.GroupAdd, contentDescription = "Add to Group", modifier = Modifier.size(16.dp))
                    }
                    if (targetGroup != null) {
                        OutlinedButton(
                            onClick = onInviteToTargetGroup,
                            enabled = !isBusy,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = "Invite to group", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
