package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Wallpaper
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.ContentReport
import com.example.data.DriveAuthOutcome
import com.example.data.DriveBackupConfig
import com.example.data.DriveBackupPreferencesStore
import com.example.data.GoogleDriveBackupHelper
import com.example.data.MediaStorageHelper
import com.example.data.PlatformConfig
import com.example.data.SUPPORTED_COUNTRY_CODES
import com.example.data.SocialMediaTermsCatalog
import com.example.data.TermsAcceptanceState
import com.example.data.TermsAndConditionsStore
import com.example.data.UserProfile
import com.example.data.UserSettings
import com.example.data.WallpaperCatalog
import com.example.data.WallpaperConfig
import com.example.data.WallpaperTarget
import com.example.i18n.ChatmiStrings
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.RoleBadge
import com.example.ui.components.SocialMediaTermsClausesList
import com.example.ui.components.StatusPill
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    profile: UserProfile,
    isBusy: Boolean,
    strings: ChatmiStrings,
    onSaveProfile: (name: String, countryCode: String, phone: String, about: String, photoUrl: String, showPhone: Boolean) -> Unit,
    onUploadProfilePhoto: (Uri) -> Unit,
    onRemoveProfilePhoto: () -> Unit,
    onOpenWallpaperStudio: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onOpenLegalHelp: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var countryCode by remember(profile.countryCode) { mutableStateOf(profile.countryCode.ifBlank { "+91" }) }
    var phoneNumber by remember(profile.phoneNumber) { mutableStateOf(profile.phoneNumber) }
    var about by remember(profile.about) { mutableStateOf(profile.about) }
    var showPhoneToMembers by remember(profile.showPhoneToMembers) { mutableStateOf(profile.showPhoneToMembers) }
    var countryMenuExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            onUploadProfilePhoto(uri)
        }
    }

    val openPhotoPicker: () -> Unit = {
        runCatching {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = strings.navProfile,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clickable(enabled = !isBusy, onClick = openPhotoPicker)
                        .testTag("profile_avatar_clickable"),
                    contentAlignment = Alignment.Center
                ) {
                    InitialsAvatar(name = profile.displayName, photoUrl = profile.photoUrl, size = 88.dp)
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(30.dp)
                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.PhotoCamera,
                                    contentDescription = "Change profile photo",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = openPhotoPicker,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("upload_profile_photo_button")
                    ) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Upload Profile Photo")
                    }
                    if (profile.photoUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = onRemoveProfilePhoto,
                            enabled = !isBusy,
                            modifier = Modifier.testTag("remove_profile_photo_button")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove photo", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(profile.displayName.ifBlank { "Chatmi User" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(profile.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val formattedPhone = profile.formattedContactNumber()
                if (formattedPhone.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = "Contact Number",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = formattedPhone,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    RoleBadge(role = profile.role)
                    StatusPill(text = profile.accountStatus)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("User ID", profile.userId))
                        onShowFeedback("User ID copied")
                    }
                ) {
                    Text(
                        text = "ID: ${profile.userId.take(14)}...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy User ID", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        if (profile.hasAdminAccess()) {
            Button(
                onClick = onOpenAdminDashboard,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("profile_admin_dashboard_button")
            ) {
                Icon(
                    imageVector = Icons.Default.AdminPanelSettings,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = strings.adminDashboard,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Personal Details & Mobile Number", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(80) },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        OutlinedButton(
                            onClick = { countryMenuExpanded = true },
                            modifier = Modifier.height(56.dp).testTag("country_code_selector")
                        ) {
                            Text(countryCode)
                        }
                        DropdownMenu(expanded = countryMenuExpanded, onDismissRequest = { countryMenuExpanded = false }) {
                            SUPPORTED_COUNTRY_CODES.forEach { cc ->
                                DropdownMenuItem(
                                    text = { Text("${cc.name} (${cc.code})") },
                                    onClick = {
                                        countryCode = cc.code
                                        countryMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it.filter { c -> c.isDigit() }.take(15) },
                        label = { Text("Mobile Number") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("profile_phone_input")
                    )
                }
                OutlinedTextField(
                    value = about,
                    onValueChange = { about = it.take(300) },
                    label = { Text("About") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("profile_about_input")
                )
                ToggleRow(
                    label = "Show Contact Number in Member Directory & Groups",
                    checked = showPhoneToMembers,
                    subtitle = "Displays your contact number to fellow Chatmi members for quick calling."
                ) { showPhoneToMembers = it }

                Button(
                    onClick = {
                        onSaveProfile(displayName, countryCode, phoneNumber, about, profile.photoUrl, showPhoneToMembers)
                    },
                    enabled = displayName.isNotBlank() && !isBusy,
                    modifier = Modifier.fillMaxWidth().testTag("save_profile_button")
                ) {
                    Text("Save Profile")
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ProfileActionRow(
                    icon = Icons.Default.Wallpaper,
                    title = "${strings.themeLabel} & Wallpaper",
                    subtitle = "Light / Dark Theme, Home & Chat Wallpapers",
                    tag = "open_theme_profile_row",
                    onClick = onOpenWallpaperStudio
                )
                HorizontalDivider()
                ProfileActionRow(Icons.Default.Settings, strings.settings, "Language, Quiet Hours, Google Drive Backup, Storage", "open_settings_row", onOpenSettings)
                HorizontalDivider()
                ProfileActionRow(Icons.Default.Gavel, "${strings.legalCompliance} & ${strings.helpSupport}", "Terms, Privacy Policy, Indian Compliance, FAQ", "open_legal_row", onOpenLegalHelp)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.weight(1f).testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.signOut)
            }
            OutlinedButton(
                onClick = { showDeleteConfirm = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.weight(1f).testTag("delete_account_button")
            ) {
                Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.deleteAccount)
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account & Personal Data?") },
            text = {
                Text("This permanently deletes your Chatmi profile, group membership index, notifications, and preferences in accordance with our Data Retention Policy, and signs you out.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) { Text("Delete Permanently") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ProfileActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    userEmail: String = "",
    wallpaperConfig: WallpaperConfig,
    platformConfig: PlatformConfig,
    blockedUserIds: List<String>,
    strings: ChatmiStrings,
    onBack: () -> Unit,
    onUpdateSettings: (UserSettings) -> Unit,
    onOpenWallpaperStudio: (WallpaperTarget) -> Unit,
    onOpenPrivacyPolicy: () -> Unit = {},
    onOpenLegalHelp: () -> Unit = {},
    onCheckForUpdates: () -> Unit,
    onUnblockUser: (String) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val driveStore = remember(context) { DriveBackupPreferencesStore(context.applicationContext) }
    val driveConfig by driveStore.configFlow.collectAsStateWithLifecycle(initialValue = DriveBackupConfig())
    val termsStore = remember(context) { TermsAndConditionsStore(context.applicationContext) }
    val termsState by termsStore.acceptanceFlow.collectAsStateWithLifecycle(initialValue = TermsAcceptanceState())
    var connectingDrive by remember { mutableStateOf(false) }
    var cacheBytes by remember { mutableLongStateOf(MediaStorageHelper.getMediaStorageUsageBytes(context)) }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        connectingDrive = false
        if (result.resultCode == Activity.RESULT_OK) {
            GoogleDriveBackupHelper.extractAccessTokenFromIntent(context, result.data)
                .onSuccess {
                    scope.launch { driveStore.markDriveConnected(userEmail) }
                    onShowFeedback("Google Drive connected for ${userEmail.ifBlank { "your account" }}!")
                }
                .onFailure { err ->
                    onShowFeedback(err.localizedMessage ?: "Google Drive permission not completed")
                }
        } else {
            onShowFeedback("Google Drive authorization cancelled")
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onShowFeedback(if (granted) "Push notifications enabled on this device" else "Notification permission denied")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.settings) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back")) {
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
            // Language & Theme
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.language == "en",
                            onClick = { onUpdateSettings(settings.copy(language = "en")) },
                            label = { Text("English") },
                            modifier = Modifier.testTag("settings_lang_en")
                        )
                        FilterChip(
                            selected = settings.language == "hi",
                            onClick = { onUpdateSettings(settings.copy(language = "hi")) },
                            label = { Text("हिन्दी (Hindi)") },
                            modifier = Modifier.testTag("settings_lang_hi")
                        )
                    }
                    HorizontalDivider()
                    Text(strings.themeLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SYSTEM" to "System", "LIGHT" to "Light", "DARK" to "Dark").forEach { (mode, label) ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateSettings(settings.copy(themeMode = mode)) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("settings_theme_$mode")
                            )
                        }
                    }
                }
            }

            // Wallpapers & Backgrounds Customization Card
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                val isHi = settings.language == "hi"
                val homeName = WallpaperCatalog.findById(wallpaperConfig.homeWallpaperId)?.let {
                    if (isHi) it.nameHi else it.nameEn
                } ?: if (wallpaperConfig.homeWallpaperId == WallpaperCatalog.CUSTOM_PHOTO_ID) {
                    if (isHi) "गैलरी फ़ोटो" else "Custom Photo"
                } else "Default"
                val chatName = WallpaperCatalog.findById(wallpaperConfig.chatWallpaperId)?.let {
                    if (isHi) it.nameHi else it.nameEn
                } ?: if (wallpaperConfig.chatWallpaperId == WallpaperCatalog.CUSTOM_PHOTO_ID) {
                    if (isHi) "गैलरी फ़ोटो" else "Custom Photo"
                } else "Default"

                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Wallpaper, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (isHi) "वॉलपेपर और बैकग्राउंड" else "Wallpapers & Backgrounds",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isHi) "होम पेज और चैट के लिए रंग, पैटर्न या फ़ोटो चुनें" else "Customize Home & Chat with scenic photos, gradients, patterns, or colors",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = { onOpenWallpaperStudio(WallpaperTarget.HOME) },
                            modifier = Modifier.weight(1f).testTag("settings_home_wallpaper_button")
                        ) {
                            Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(if (isHi) "होम पेज" else "Home", style = MaterialTheme.typography.labelLarge)
                                Text(homeName, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                        FilledTonalButton(
                            onClick = { onOpenWallpaperStudio(WallpaperTarget.CHAT) },
                            modifier = Modifier.weight(1f).testTag("settings_chat_wallpaper_button")
                        ) {
                            Icon(Icons.Default.ChatBubble, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(if (isHi) "चैट" else "Chat", style = MaterialTheme.typography.labelLarge)
                                Text(chatName, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Google Drive Email Backup for All Posts
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                val isHi = settings.language == "hi"
                val displayEmail = userEmail.ifBlank { driveConfig.connectedEmail.ifBlank { "Signed-in Gmail" } }
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (driveConfig.driveConnected) Icons.Default.CloudDone else Icons.Default.CloudUpload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (isHi) "गूगल ड्राइव पोस्ट बैकअप" else "Google Drive Posts Backup",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = displayEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        StatusPill(
                            text = if (driveConfig.driveConnected) {
                                if (isHi) "कनेक्टेड" else "CONNECTED"
                            } else {
                                if (isHi) "सेटअप करें" else "CONNECT"
                            },
                            containerColor = if (driveConfig.driveConnected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            contentColor = if (driveConfig.driveConnected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            }
                        )
                    }

                    ToggleRow(
                        label = if (isHi) "सभी पोस्ट Google Drive में ऑटो-सेव करें" else "Auto-Save All Posts to Google Drive",
                        checked = driveConfig.autoSaveAllPosts,
                        subtitle = if (isHi) {
                            "आपके Gmail ($displayEmail) के Google Drive में सभी पोस्ट सेव रहेंगी; केवल चुनी हुई पोस्ट ही डिलीट होंगी"
                        } else {
                            "Automatically backs up your posts into 'Chatmi Posts Backup' on your Gmail Drive. Only explicitly selected posts can be deleted."
                        }
                    ) { enabled ->
                        scope.launch {
                            driveStore.setAutoSaveAllPosts(enabled)
                            onShowFeedback(
                                if (enabled) "Google Drive auto-save enabled" else "Google Drive auto-save paused"
                            )
                        }
                    }

                    if (driveConfig.totalBackedUpPosts > 0 || driveConfig.lastBackupTimestampMs > 0L) {
                        Text(
                            text = "Backed up posts: ${driveConfig.totalBackedUpPosts} • Last backup: ${GoogleDriveBackupHelper.formatBackupTime(driveConfig.lastBackupTimestampMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            scope.launch {
                                connectingDrive = true
                                when (val auth = GoogleDriveBackupHelper.requestDriveAuthorization(context, userEmail)) {
                                    is DriveAuthOutcome.Authorized -> {
                                        connectingDrive = false
                                        driveStore.markDriveConnected(userEmail)
                                        onShowFeedback("Google Drive connected for $displayEmail!")
                                    }
                                    is DriveAuthOutcome.NeedsConsent -> {
                                        runCatching {
                                            driveConsentLauncher.launch(
                                                IntentSenderRequest.Builder(auth.intentSender).build()
                                            )
                                        }.onFailure { err ->
                                            connectingDrive = false
                                            onShowFeedback(err.localizedMessage ?: "Unable to open Google Drive consent screen.")
                                        }
                                    }
                                    is DriveAuthOutcome.Failed -> {
                                        connectingDrive = false
                                        onShowFeedback(auth.message)
                                    }
                                }
                            }
                        },
                        enabled = !connectingDrive,
                        modifier = Modifier.fillMaxWidth().testTag("settings_connect_google_drive_button")
                    ) {
                        if (connectingDrive) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            if (driveConfig.driveConnected) {
                                if (isHi) "Google Drive कनेक्शन जांचें" else "Verify Google Drive Connection"
                            } else {
                                if (isHi) "ईमेल से Google Drive कनेक्ट करें" else "Connect Google Drive ($displayEmail)"
                            }
                        )
                    }
                }
            }

            // Notifications & Quiet Hours
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Notifications & Quiet Hours", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        FilledTonalButton(
                            onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.fillMaxWidth().testTag("grant_notif_permission_button")
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Enable Android System Notification Permission")
                        }
                    }
                    ToggleRow("Enable Notifications", settings.notificationsEnabled) {
                        onUpdateSettings(settings.copy(notificationsEnabled = it))
                    }
                    ToggleRow("Important Announcements Only", settings.importantAnnouncementsOnly, "Reduce noise in 20,000-member groups") {
                        onUpdateSettings(settings.copy(importantAnnouncementsOnly = it))
                    }
                    ToggleRow(strings.quietHours, settings.quietHoursEnabled, "Silence non-urgent alerts between ${settings.quietStartHour}:00 and ${settings.quietEndHour}:00") {
                        onUpdateSettings(settings.copy(quietHoursEnabled = it))
                    }
                }
            }

            // Privacy & Media Storage
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Privacy & Bandwidth Optimization", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    ToggleRow(strings.readReceiptsToggle, settings.readReceiptsEnabled, "Allow group read receipts when you view text messages") {
                        onUpdateSettings(settings.copy(readReceiptsEnabled = it))
                    }
                    ToggleRow("Compress Images on Upload", settings.compressMediaOnUpload, "Optimized for low-end devices & slow internet") {
                        onUpdateSettings(settings.copy(compressMediaOnUpload = it))
                    }
                    ToggleRow("Auto-Download Media", settings.autoDownloadMedia) {
                        onUpdateSettings(settings.copy(autoDownloadMedia = it))
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Local Media Cache", style = MaterialTheme.typography.titleSmall)
                                Text(MediaStorageHelper.formatFileSize(cacheBytes), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val freed = MediaStorageHelper.clearCachedMedia(context)
                                cacheBytes = MediaStorageHelper.getMediaStorageUsageBytes(context)
                                onShowFeedback("Cleared ${MediaStorageHelper.formatFileSize(freed)} cached media")
                            },
                            modifier = Modifier.testTag("clear_storage_button")
                        ) { Text("Clear") }
                    }
                }
            }

            // Blocked Users
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Blocked Users (${blockedUserIds.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    if (blockedUserIds.isEmpty()) {
                        Text("No blocked users.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        blockedUserIds.forEach { uid ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(uid, style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { onUnblockUser(uid) }) { Text("Unblock") }
                            }
                        }
                    }
                }
            }

            // App Version & Software Updates
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                val hasUpdate = platformConfig.hasNewerUpdate(BuildConfig.VERSION_CODE)
                val isHi = settings.language == "hi"
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (isHi) "ऐप वर्ज़न और अपडेट" else "App Version & Updates",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • Latest: v${platformConfig.latestVersionName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (hasUpdate) {
                            StatusPill(
                                text = "New",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = onCheckForUpdates,
                        modifier = Modifier.fillMaxWidth().testTag("settings_check_updates_button")
                    ) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (hasUpdate) {
                                if (isHi) "नया अपडेट देखें (v${platformConfig.latestVersionName})"
                                else "View Available Update (v${platformConfig.latestVersionName})"
                            } else {
                                if (isHi) "अपडेट चेक करें" else "Check for Updates"
                            }
                        )
                    }
                }
            }

            // Privacy Policy & Terms Card in Settings
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                val isHi = settings.language == "hi"
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.PrivacyTip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (isHi) "गोपनीयता नीति और नियम एवं शर्तें" else "Privacy Policy & Legal",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isHi) {
                                        "ChatMI Privacy Policy v${ChatmiPrivacyPolicyCatalog.POLICY_VERSION} • डेटा सुरक्षा और अधिकार"
                                    } else {
                                        "ChatMI Privacy Policy v${ChatmiPrivacyPolicyCatalog.POLICY_VERSION} • Data protection & your rights"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (termsState.isCurrentVersionAccepted) {
                            StatusPill(text = if (isHi) "सत्यापित" else "Accepted")
                        }
                    }
                    FilledTonalButton(
                        onClick = onOpenPrivacyPolicy,
                        modifier = Modifier.fillMaxWidth().testTag("settings_open_privacy_policy_button")
                    ) {
                        Icon(Icons.Default.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isHi) "ChatMI गोपनीयता नीति पढ़ें" else "Read ChatMI Privacy Policy")
                    }
                    OutlinedButton(
                        onClick = onOpenLegalHelp,
                        modifier = Modifier.fillMaxWidth().testTag("settings_open_terms_button")
                    ) {
                        Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isHi) "पूर्ण नियम एवं शर्तें पढ़ें" else "Read Full Terms & Conditions")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalAndHelpScreen(
    myReports: List<ContentReport>,
    isHindi: Boolean = false,
    strings: ChatmiStrings,
    onBack: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit = {},
    onShowFeedback: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val termsStore = remember(context) { TermsAndConditionsStore(context.applicationContext) }
    val termsState by termsStore.acceptanceFlow.collectAsStateWithLifecycle(initialValue = TermsAcceptanceState())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isHindi) "नियम एवं शर्तें व सहायता" else "Terms & Conditions & Legal") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("legal_back")) {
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
            // Acceptance Status Banner
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (termsState.isCurrentVersionAccepted) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                    }
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (termsState.isCurrentVersionAccepted) {
                                if (isHindi) "नियम एवं शर्तें स्वीकृत (v${SocialMediaTermsCatalog.CURRENT_VERSION})"
                                else "Terms & Conditions Accepted (v${SocialMediaTermsCatalog.CURRENT_VERSION})"
                            } else {
                                if (isHindi) "नियम एवं शर्तें स्वीकार करना आवश्यक"
                                else "Please Review & Accept Terms (v${SocialMediaTermsCatalog.CURRENT_VERSION})"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (termsState.acceptedAtMs > 0L) {
                            Text(
                                text = "Accepted on ${termsStore.formatAcceptedDate(termsState.acceptedAtMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!termsState.isCurrentVersionAccepted) {
                        Button(
                            onClick = {
                                scope.launch {
                                    termsStore.recordAcceptance()
                                    onShowFeedback("Terms & Conditions accepted")
                                }
                            },
                            modifier = Modifier.testTag("legal_accept_terms_button")
                        ) {
                            Text(if (isHindi) "स्वीकार करें" else "Accept")
                        }
                    } else {
                        StatusPill(text = if (isHindi) "सत्यापित" else "Agreed")
                    }
                }
            }

            // Comprehensive 12-Section Social Media Terms & Conditions
            SocialMediaTermsClausesList(
                isHindi = isHindi,
                onFeedback = onShowFeedback
            )

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PrivacyTip, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isHindi) "ChatMI गोपनीयता नीति और भारतीय DPDP / IT Act अनुपालन" else "ChatMI Privacy Policy & Indian DPDP / IT Act Compliance",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "ChatMI collects only the minimum profile details you provide (Google account identifier, display name, optional mobile number, and group activity). Personal phone numbers and emails are isolated in owner-only Cloud Firestore documents protected by zero-trust security rules and HTTPS/TLS encryption in transit. You can delete your account and associated personal data anytime from Profile > Delete Account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = onOpenPrivacyPolicy,
                        modifier = Modifier.fillMaxWidth().testTag("legal_open_privacy_policy_button")
                    ) {
                        Icon(Icons.Default.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isHindi) "पूर्ण गोपनीयता नीति खोलें" else "Open Full Privacy Policy")
                    }
                }
            }
            LegalCard(
                title = "Help & Grievance Support",
                body = "• Joining a Group: Ask an admin for the 8-character Invite Code or scan their QR code.\n• Large Groups (up to 20,000 members): Member lists and read receipts load in paginated pages for smooth performance on all Android devices.\n• Privacy & Grievance Support: ${ChatmiPrivacyPolicyCatalog.CONTACT_EMAIL}"
            )
            if (myReports.isNotEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("My Submitted Reports (${myReports.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        myReports.forEach { r ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${r.groupName} (${r.reason})", style = MaterialTheme.typography.bodySmall)
                                StatusPill(text = r.status)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalCard(title: String, body: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.Help, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
