package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.SocialMediaTermsCatalog
import com.example.data.TermsClause

@Composable
fun SocialMediaTermsClausesList(
    isHindi: Boolean,
    onFeedback: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showHindi by remember(isHindi) { mutableStateOf(isHindi) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header + Language Switch + Copy/Share
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            )
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Gavel,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = if (showHindi) "सोशल मीडिया नियम एवं शर्तें" else "Social Media Terms & Conditions",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (showHindi) {
                                    "वर्ज़न ${SocialMediaTermsCatalog.CURRENT_VERSION} • प्रभावी: ${SocialMediaTermsCatalog.EFFECTIVE_DATE_HI}"
                                } else {
                                    "Version ${SocialMediaTermsCatalog.CURRENT_VERSION} • Effective: ${SocialMediaTermsCatalog.EFFECTIVE_DATE_EN}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !showHindi,
                            onClick = { showHindi = false },
                            label = { Text("English") },
                            modifier = Modifier.testTag("terms_lang_en")
                        )
                        FilterChip(
                            selected = showHindi,
                            onClick = { showHindi = true },
                            label = { Text("हिंदी") },
                            modifier = Modifier.testTag("terms_lang_hi")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                val text = SocialMediaTermsCatalog.buildPlainTextSummary(showHindi)
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Chatmi Terms & Conditions", text))
                                onFeedback(if (showHindi) "नियम एवं शर्तें कॉपी हो गईं" else "Terms & Conditions copied")
                            },
                            modifier = Modifier.testTag("copy_terms_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy Terms", modifier = Modifier.size(16.dp))
                        }
                        OutlinedButton(
                            onClick = {
                                val text = SocialMediaTermsCatalog.buildPlainTextSummary(showHindi)
                                runCatching {
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Chatmi Terms & Conditions (v${SocialMediaTermsCatalog.CURRENT_VERSION})")
                                        putExtra(Intent.EXTRA_TEXT, text)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(intent, "Share Terms & Conditions").apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.testTag("share_terms_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share Terms", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        SocialMediaTermsCatalog.clauses.forEach { clause ->
            TermsClauseCard(clause = clause, isHindi = showHindi)
        }
    }
}

@Composable
private fun TermsClauseCard(
    clause: TermsClause,
    isHindi: Boolean
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().testTag("terms_clause_${clause.number}")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${clause.number}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = if (isHindi) clause.titleHi else clause.titleEn,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = if (isHindi) clause.bodyHi else clause.bodyEn,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun TermsAndConditionsDialog(
    isHindi: Boolean,
    requireAcceptance: Boolean,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit = {},
    primaryAcceptAction: Boolean = false
) {
    var checked by remember { mutableStateOf(!requireAcceptance) }

    AlertDialog(
        onDismissRequest = { if (!requireAcceptance) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !requireAcceptance,
            dismissOnClickOutside = !requireAcceptance
        ),
        icon = {
            Icon(
                imageVector = Icons.Default.Gavel,
                contentDescription = "Terms & Conditions",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = if (isHindi) "Chatmi नियम एवं शर्तें" else "Chatmi Terms & Conditions",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SocialMediaTermsClausesList(
                        isHindi = isHindi,
                        onFeedback = onFeedback
                    )
                }
                if (requireAcceptance) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { checked = !checked }
                            .padding(vertical = 4.dp)
                            .testTag("terms_dialog_accept_checkbox_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { checked = it },
                            modifier = Modifier.testTag("terms_dialog_accept_checkbox")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isHindi) {
                                "मैंने Chatmi सोशल मीडिया नियम एवं शर्तें और ज़ीरो-टॉलरेंस कम्युनिटी नीति पढ़ ली है और मैं इससे सहमत हूँ।"
                            } else {
                                "I have read and agree to the Chatmi Social Media Terms & Conditions and Zero-Tolerance Community Guidelines."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        },
        confirmButton = {
            when {
                requireAcceptance -> {
                    Button(
                        onClick = onAccept,
                        enabled = checked,
                        modifier = Modifier.testTag("terms_dialog_accept_button")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isHindi) "स्वीकार करें और आगे बढ़ें" else "Accept & Continue")
                    }
                }
                primaryAcceptAction -> {
                    Button(
                        onClick = onAccept,
                        modifier = Modifier.testTag("terms_dialog_accept_button")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isHindi) "स्वीकार करें और आगे बढ़ें" else "Accept & Continue")
                    }
                }
                else -> {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("terms_dialog_close_button")
                    ) {
                        Text(if (isHindi) "बंद करें" else "Close")
                    }
                }
            }
        },
        dismissButton = {
            when {
                requireAcceptance -> Unit
                primaryAcceptAction -> {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("terms_dialog_cancel_button")
                    ) {
                        Text(if (isHindi) "रद्द करें" else "Cancel")
                    }
                }
                else -> {
                    TextButton(onClick = onAccept) {
                        Text(if (isHindi) "मैं सहमत हूँ" else "I Agree")
                    }
                }
            }
        }
    )
}
