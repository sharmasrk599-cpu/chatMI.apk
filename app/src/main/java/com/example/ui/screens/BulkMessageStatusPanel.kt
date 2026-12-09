package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BulkDeliveryStatus
import com.example.data.BulkMessageCampaignState
import com.example.data.BulkRecipientDelivery
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InitialsAvatar
import com.example.ui.theme.ReceiptReadBlue
import com.example.ui.theme.VerifiedEmerald

@Composable
internal fun BulkDeliveryStatusPanel(
    campaign: BulkMessageCampaignState,
    isHindi: Boolean,
    onOpenPrivateChat: (String) -> Unit,
    onRetryFailed: () -> Unit,
    onStopSending: () -> Unit,
    onStartNew: () -> Unit
) {
    var statusFilter by remember { mutableStateOf("ALL") }

    val filteredItems = remember(campaign.items, statusFilter) {
        when (statusFilter) {
            "DELIVERED" -> campaign.items.filter { it.status == BulkDeliveryStatus.DELIVERED }
            "SENT" -> campaign.items.filter { it.status == BulkDeliveryStatus.SENT }
            "FAILED" -> campaign.items.filter { it.status == BulkDeliveryStatus.FAILED }
            else -> campaign.items
        }
    }

    if (campaign.items.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            EmptyStateCard(
                icon = Icons.Default.DoneAll,
                title = if (isHindi) "अभी कोई डिलीवरी रिपोर्ट नहीं है" else "No Delivery Report Yet",
                subtitle = if (isHindi) {
                    "कॉन्टैक्ट चुनें और मैसेज भेजें — यहाँ प्रत्येक व्यक्ति का Sent, Delivered और Failed स्टेटस दिखेगा।"
                } else {
                    "Select contacts and send a message — live Sent, Delivered, and Failed statuses for each recipient will appear here."
                }
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("bulk_delivery_status_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Progress & Metrics Summary Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (campaign.isSending) {
                                if (isHindi) "मैसेज भेजा जा रहा है..." else "Sending Private Messages..."
                            } else {
                                if (isHindi) "डिलीवरी रिपोर्ट" else "Delivery Summary"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${campaign.completedCount} / ${campaign.totalCount}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    LinearProgressIndicator(
                        progress = { campaign.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .testTag("bulk_delivery_progress")
                    )

                    if (!campaign.statusBanner.isNullOrBlank()) {
                        Text(
                            text = campaign.statusBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DeliveryStatPill(
                            label = if (isHindi) "डिलीवर" else "Delivered",
                            count = campaign.deliveredCount,
                            accent = VerifiedEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        DeliveryStatPill(
                            label = if (isHindi) "भेजे गए" else "Sent",
                            count = campaign.sentCount,
                            accent = ReceiptReadBlue,
                            modifier = Modifier.weight(1f)
                        )
                        DeliveryStatPill(
                            label = if (isHindi) "विफल" else "Failed",
                            count = campaign.failedCount,
                            accent = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Action Buttons (Stop while sending, or Retry Failed + New Message when complete)
                    if (campaign.isSending) {
                        OutlinedButton(
                            onClick = onStopSending,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("bulk_stop_sending_button")
                        ) {
                            Icon(Icons.Default.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isHindi) "भेजना रोकें" else "Stop Sending")
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (campaign.failedCount > 0) {
                                Button(
                                    onClick = onRetryFailed,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("bulk_retry_failed_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isHindi) "विफल पुनः भेजें (${campaign.failedCount})" else "Retry Failed (${campaign.failedCount})",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = onStartNew,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("bulk_new_campaign_button")
                            ) {
                                Text(
                                    text = if (isHindi) "नया बल्क मैसेज" else "New Bulk Message",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sent Message Preview Snapshot
        if (campaign.messageText.isNotBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isHindi) "भेजा गया मैसेज" else "Sent Message",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = campaign.messageText,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Filter Chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == "ALL",
                    onClick = { statusFilter = "ALL" },
                    label = { Text(if (isHindi) "सभी (${campaign.totalCount})" else "All (${campaign.totalCount})") }
                )
                FilterChip(
                    selected = statusFilter == "DELIVERED",
                    onClick = { statusFilter = "DELIVERED" },
                    label = { Text(if (isHindi) "डिलीवर (${campaign.deliveredCount})" else "Delivered (${campaign.deliveredCount})") }
                )
                FilterChip(
                    selected = statusFilter == "SENT",
                    onClick = { statusFilter = "SENT" },
                    label = { Text(if (isHindi) "भेजे (${campaign.sentCount})" else "Sent (${campaign.sentCount})") }
                )
                FilterChip(
                    selected = statusFilter == "FAILED",
                    onClick = { statusFilter = "FAILED" },
                    label = { Text(if (isHindi) "विफल (${campaign.failedCount})" else "Failed (${campaign.failedCount})") }
                )
            }
        }

        // Individual Recipient Delivery Rows
        items(filteredItems, key = { "status_${it.recipient.userId}" }) { item ->
            RecipientDeliveryRowCard(
                item = item,
                isHindi = isHindi,
                onOpenChat = { chatId -> onOpenPrivateChat(chatId) }
            )
        }
    }
}

@Composable
private fun DeliveryStatPill(
    label: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecipientDeliveryRowCard(
    item: BulkRecipientDelivery,
    isHindi: Boolean,
    onOpenChat: (String) -> Unit
) {
    val (badgeLabel, badgeColor, badgeIcon) = when (item.status) {
        BulkDeliveryStatus.QUEUED -> Triple(
            if (isHindi) "कतार में" else "Queued",
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Default.HourglassTop
        )
        BulkDeliveryStatus.SENDING -> Triple(
            if (isHindi) "भेजा जा रहा..." else "Sending...",
            MaterialTheme.colorScheme.primary,
            Icons.Default.HourglassTop
        )
        BulkDeliveryStatus.SENT -> Triple(
            if (isHindi) "भेजा गया" else "Sent",
            ReceiptReadBlue,
            Icons.Default.Check
        )
        BulkDeliveryStatus.DELIVERED -> Triple(
            if (isHindi) "डिलीवर" else "Delivered",
            VerifiedEmerald,
            Icons.Default.DoneAll
        )
        BulkDeliveryStatus.FAILED -> Triple(
            if (isHindi) "विफल" else "Failed",
            MaterialTheme.colorScheme.error,
            Icons.Default.ErrorOutline
        )
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bulk_status_card_${item.recipient.userId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            InitialsAvatar(
                name = item.recipient.displayName,
                photoUrl = item.recipient.photoUrl,
                size = 42.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.recipient.displayName.ifBlank { "ChatMI Member" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.recipient.hasContactNumber()) {
                    Text(
                        text = item.recipient.phoneMasked,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                if (!item.errorReason.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cancel,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = item.errorReason,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (item.status == BulkDeliveryStatus.SENDING) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 2.dp,
                                color = badgeColor
                            )
                        } else {
                            Icon(
                                imageVector = badgeIcon,
                                contentDescription = badgeLabel,
                                tint = badgeColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor
                        )
                    }
                }

                val chatId = item.chatId
                if (!chatId.isNullOrBlank() &&
                    (item.status == BulkDeliveryStatus.SENT || item.status == BulkDeliveryStatus.DELIVERED)
                ) {
                    FilledTonalButton(
                        onClick = { onOpenChat(chatId) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("bulk_open_chat_${item.recipient.userId}")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isHindi) "चैट खोलें" else "Chat",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}
