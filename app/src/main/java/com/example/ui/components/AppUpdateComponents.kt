package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.data.PlatformConfig
import com.example.update.AppUpdateManager
import com.example.update.UpdateErrorType
import com.example.update.UpdateLaunchError
import kotlinx.coroutines.delay

fun openSafeUpdateUrl(context: Context, url: String): Result<Unit> {
    return AppUpdateManager.launchPlayStoreOrHttpsUpdate(context, url)
}

@Composable
fun HomeAppUpdateBanner(
    config: PlatformConfig,
    isHindi: Boolean,
    onOpenUpdateDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!config.hasNewerUpdate(BuildConfig.VERSION_CODE)) return

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_app_update_banner"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.96f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.tertiary,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.size(44.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = "App Update",
                        tint = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = config.updateTitle.ifBlank {
                        if (isHindi) "नया ऐप अपडेट उपलब्ध (v${config.latestVersionName})"
                        else "New Update Available (v${config.latestVersionName})"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = config.updateNotes.ifBlank {
                        if (isHindi) "नए सुधार और फ़ीचर्स के लिए ऐप अपडेट करें।"
                        else "Tap to update Chatmi safely from Google Play."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onOpenUpdateDialog,
                modifier = Modifier.testTag("home_update_now_button")
            ) {
                Text(if (isHindi) "अपडेट" else "Update")
            }
        }
    }
}

@Composable
fun AppUpdateDialog(
    config: PlatformConfig,
    isHindi: Boolean,
    autoStartUpdate: Boolean = false,
    onDownloadTriggered: () -> Unit = {},
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val hasNewer = config.hasNewerUpdate(BuildConfig.VERSION_CODE)
    val isMandatory = config.forceUpdate && hasNewer
    val canDismiss = !isMandatory

    val effectiveUpdateUrl = AppUpdateManager.resolveEffectiveUpdateUrl(
        configuredUrl = config.updateUrl,
        packageName = context.packageName
    )
    val hasValidHttpsUrl = AppUpdateManager.isValidHttpsUpdateUrl(effectiveUpdateUrl)

    var launchError by remember(config.latestVersionCode, config.updateUrl) {
        mutableStateOf<UpdateLaunchError?>(null)
    }
    var autoCountdownSec by remember(config.latestVersionCode, autoStartUpdate) {
        mutableIntStateOf(
            if (hasNewer && autoStartUpdate && config.autoUpdateEnabled && hasValidHttpsUrl) 5 else -1
        )
    }
    var autoUpdateLaunched by remember(config.latestVersionCode, autoStartUpdate) { mutableStateOf(false) }

    fun launchStoreUpdate() {
        autoCountdownSec = -1
        autoUpdateLaunched = true
        launchError = null
        onDownloadTriggered()

        AppUpdateManager.launchPlayStoreOrHttpsUpdate(context, effectiveUpdateUrl)
            .onSuccess {
                onFeedback(
                    if (isHindi) "अपडेट पेज खुल गया! कृपया Update पर टैप करें।"
                    else "Opened update page! Tap Update to finish."
                )
            }
            .onFailure { err ->
                launchError = when {
                    err.message == "NO_INTERNET" -> UpdateLaunchError(
                        errorType = UpdateErrorType.NO_INTERNET,
                        messageEn = "No internet connection. Please check Wi-Fi or mobile data and retry.",
                        messageHi = "इंटरनेट कनेक्शन नहीं है। कृपया Wi-Fi या मोबाइल डेटा जांचें और फिर कोशिश करें।"
                    )
                    err is IllegalArgumentException -> UpdateLaunchError(
                        errorType = UpdateErrorType.INVALID_URL,
                        messageEn = "Invalid update link configured. Only secure HTTPS links are allowed.",
                        messageHi = "अपडेट लिंक अमान्य है। केवल सुरक्षित HTTPS लिंक की अनुमति है।"
                    )
                    else -> UpdateLaunchError(
                        errorType = UpdateErrorType.LAUNCH_FAILED,
                        messageEn = err.localizedMessage ?: "Unable to open Google Play or update link.",
                        messageHi = "Google Play या अपडेट लिंक खुल नहीं सका। कृपया दोबारा प्रयास करें।"
                    )
                }
            }
    }

    LaunchedEffect(autoCountdownSec, autoUpdateLaunched) {
        if (autoCountdownSec > 0 && !autoUpdateLaunched) {
            delay(1000L)
            autoCountdownSec -= 1
        } else if (autoCountdownSec == 0 && !autoUpdateLaunched) {
            launchStoreUpdate()
        }
    }

    AlertDialog(
        onDismissRequest = { if (canDismiss) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = canDismiss,
            dismissOnClickOutside = canDismiss
        ),
        icon = {
            Icon(
                imageVector = if (isMandatory) Icons.Default.Lock else Icons.Default.SystemUpdate,
                contentDescription = "App Update",
                tint = if (isMandatory) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (hasNewer) {
                        config.updateTitle.ifBlank {
                            if (isHindi) "नया Chatmi अपडेट उपलब्ध है" else "New Chatmi Update Available"
                        }
                    } else {
                        if (isHindi) "ऐप अप-टू-डेट है" else "You're Up to Date"
                    },
                    fontWeight = FontWeight.Bold
                )
                if (isMandatory) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("mandatory_update_badge")
                    ) {
                        Text(
                            text = if (isHindi) "अनिवार्य अपडेट • आगे बढ़ने के लिए अपडेट ज़रूरी है"
                            else "Mandatory Update Required",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = if (isHindi) "वर्तमान वर्ज़न" else "Current Version",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (isHindi) "नया वर्ज़न" else "New Version",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "v${config.latestVersionName.ifBlank { "1.0" }} (Build ${config.latestVersionCode})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("update_new_version_text")
                            )
                        }
                    }
                }

                if (config.updateNotes.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isHindi) "इस अपडेट में क्या नया है:" else "What's new in this update:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = config.updateNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("update_whats_new_text")
                        )
                    }
                }

                if (hasNewer && autoCountdownSec > 0 && !autoUpdateLaunched) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auto_update_countdown_box")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isHindi) {
                                    "अपडेट पेज $autoCountdownSec सेकंड में खुल रहा है..."
                                } else {
                                    "Opening update page in ${autoCountdownSec}s..."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            LinearProgressIndicator(
                                progress = { (5 - autoCountdownSec) / 5f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                launchError?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_error_box")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (isHindi) err.messageHi else err.messageEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                if (hasNewer) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isHindi) {
                                "सुरक्षित Google Play अपडेट — आपका लॉगिन, चैट और डेटा पूरी तरह सुरक्षित रहेगा।"
                            } else {
                                "Official Google Play update — your login, settings, chats, and data stay intact."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (effectiveUpdateUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Chatmi Update Link", effectiveUpdateUrl))
                            onFeedback(if (isHindi) "अपडेट लिंक कॉपी हो गया" else "Update link copied")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("copy_update_link_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isHindi) "अपडेट लिंक कॉपी करें" else "Copy Update Link")
                    }
                }
            }
        },
        confirmButton = {
            if (hasNewer && hasValidHttpsUrl) {
                Button(
                    onClick = { launchStoreUpdate() },
                    modifier = Modifier.testTag("confirm_open_update_url")
                ) {
                    Icon(
                        imageVector = if (launchError != null) Icons.Default.Refresh else Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        when {
                            launchError != null && isHindi -> "पुनः प्रयास करें"
                            launchError != null -> "Retry"
                            isHindi -> "अभी अपडेट करें"
                            else -> "Update Now"
                        }
                    )
                }
            } else {
                Button(onClick = onDismiss) {
                    Text("OK")
                }
            }
        },
        dismissButton = {
            if (canDismiss && hasNewer) {
                TextButton(
                    onClick = {
                        autoCountdownSec = -1
                        onDismiss()
                    },
                    modifier = Modifier.testTag("dismiss_update_later_button")
                ) {
                    Text(if (isHindi) "बाद में" else "Later")
                }
            }
        }
    )
}
