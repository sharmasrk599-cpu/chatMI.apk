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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.GroupMember
import com.example.data.GroupMessage
import com.example.data.MessageReceipt
import com.example.data.UiState
import com.example.i18n.ChatmiStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.ReadReceiptTicks
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatTimestampFull

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadReceiptsScreen(
    message: GroupMessage,
    receiptsState: UiState<List<MessageReceipt>>,
    activeMembers: List<GroupMember>,
    canSendReminders: Boolean,
    strings: ChatmiStrings,
    onBack: () -> Unit,
    onLoadMoreReceipts: () -> Unit,
    onSendUnreadReminder: (List<MessageReceipt>) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    val receipts = (receiptsState as? UiState.Success)?.data.orEmpty()
    val readUserIds = remember(receipts) {
        receipts.filter { it.readAt != null || it.status != "DELIVERED" }.map { it.userId }.toSet()
    }
    val unreadSample = remember(activeMembers, readUserIds) {
        activeMembers.filter { it.userId !in readUserIds }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.readInfo) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("read_receipts_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { inner ->
        Column(modifier = Modifier.fillMaxSize().padding(inner)) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReadReceiptTicks(tickState = message.tickState())
                        Text(
                            text = "${strings.readByLabel} ${formatCompactCount(message.readCount)} / ${formatCompactCount(message.totalMembersSnapshot)} members (${message.readPercentage()}%)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (message.readPercentage() / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Delivered: ${formatCompactCount(message.deliveredCount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${strings.unreadMembers}: ${formatCompactCount(message.unreadCount())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    when (message.contentType) {
                        "DOCUMENT" -> {
                            Text(
                                text = "Document Opens: ${message.readCount} • Separate Downloads: ${message.downloadCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        "VIDEO" -> {
                            Text(
                                text = "Started Watching: ${message.watchedCount} • Completed Watching (80%+): ${message.completedWatchCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        "AUDIO" -> {
                            Text(
                                text = "Started Listening: ${message.listenedCount} • Completed Listening (80%+): ${message.completedListenCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    if (canSendReminders && message.unreadCount() > 0L) {
                        Button(
                            onClick = { onSendUnreadReminder(receipts) },
                            modifier = Modifier.fillMaxWidth().testTag("send_unread_reminder_button")
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.sendUnreadReminder)
                        }
                    }
                }
            }

            TabRow(selectedTabIndex = tabIndex) {
                Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Read / Viewed (${receipts.size})") })
                Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Unread (${unreadSample.size})") })
            }

            if (tabIndex == 0) {
                when (receiptsState) {
                    is UiState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> {
                        EmptyStateCard(
                            icon = Icons.Default.DoneAll,
                            title = "Could not load receipts",
                            subtitle = receiptsState.message,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                    is UiState.Success -> {
                        if (receipts.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Default.DoneAll,
                                title = "No receipts recorded yet",
                                subtitle = "Receipts appear accurately only after members open or view this item.",
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(receipts, key = { it.userId }) { rec ->
                                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            InitialsAvatar(name = rec.userName, size = 40.dp)
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(rec.userName, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    text = when {
                                                        rec.openedAt != null -> "Opened: ${formatTimestampFull(rec.openedAt)}"
                                                        rec.readAt != null -> "Read: ${formatTimestampFull(rec.readAt)}"
                                                        else -> "Delivered: ${formatTimestampFull(rec.deliveredAt ?: rec.updatedAt)}"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (rec.downloaded) {
                                                    Text(
                                                        text = "Downloaded: ${formatTimestampFull(rec.downloadedAt)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.secondary
                                                    )
                                                }
                                            }
                                            StatusPill(text = rec.status.replace("_", " "))
                                        }
                                    }
                                }
                                if (receipts.size >= 40) {
                                    item {
                                        OutlinedButton(onClick = onLoadMoreReceipts, modifier = Modifier.fillMaxWidth()) {
                                            Text("Load Next Page")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (unreadSample.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.DoneAll,
                        title = "All loaded members have read this",
                        subtitle = "No unread members found in the current member page.",
                        modifier = Modifier.padding(16.dp)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(unreadSample, key = { it.userId }) { m ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    InitialsAvatar(name = m.displayName, size = 38.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(m.displayName, style = MaterialTheme.typography.titleSmall)
                                        Text("Not yet opened", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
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
