package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.HomeGroupsTab
import com.example.data.HomeUnreadDashboardState
import com.example.data.UnreadGroupSummary
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.HeroInkBlack
import com.example.ui.theme.HeroInkCharcoal
import com.example.ui.theme.ReceiptReadBlue
import com.example.ui.theme.VerifiedEmerald

@Composable
fun HomeUnreadGroupMessagesHeader(
    totalUnreadMessages: Int,
    totalUnreadGroups: Int,
    isHindi: Boolean,
    richBackdrop: Boolean,
    modifier: Modifier = Modifier
) {
    val containerColor = if (richBackdrop) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val isLightContainer = containerColor.luminance() > 0.45f
    val titleColor = if (isLightContainer) HeroInkBlack else MaterialTheme.colorScheme.onSurface

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_unread_group_messages_header")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    color = ReceiptReadBlue.copy(alpha = 0.12f),
                    shape = CircleShape,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Unread Group Messages",
                            tint = ReceiptReadBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "UNREAD GROUP MESSAGES",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = titleColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (totalUnreadGroups > 0) {
                            if (isHindi) "$totalUnreadGroups ग्रुप में नए अपठित मैसेज • लाइव"
                            else "$totalUnreadGroups group(s) with new messages • Live"
                        } else {
                            if (isHindi) "सभी ग्रुप मैसेज पढ़े जा चुके हैं"
                            else "All group messages caught up"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isLightContainer) HeroInkCharcoal else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = if (totalUnreadMessages > 0) ReceiptReadBlue else VerifiedEmerald,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("home_total_unread_badge")
            ) {
                Text(
                    text = if (totalUnreadMessages > 999) {
                        "999+"
                    } else if (isHindi) {
                        "$totalUnreadMessages अपठित"
                    } else {
                        "$totalUnreadMessages Unread"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun HomeGroupsTabBar(
    selectedTab: HomeGroupsTab,
    unreadGroupsCount: Int,
    allGroupsCount: Int,
    isHindi: Boolean,
    onSelectTab: (HomeGroupsTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HomeGroupTabButton(
                title = if (isHindi) "अपठित ग्रुप" else "Unread Groups",
                count = unreadGroupsCount,
                dotColor = ReceiptReadBlue,
                selected = selectedTab == HomeGroupsTab.UNREAD_GROUPS,
                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                badgeColor = if (unreadGroupsCount > 0) ReceiptReadBlue else MaterialTheme.colorScheme.outline,
                onClick = { onSelectTab(HomeGroupsTab.UNREAD_GROUPS) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("home_tab_unread_groups")
            )
            HomeGroupTabButton(
                title = if (isHindi) "सभी ग्रुप" else "All Groups",
                count = allGroupsCount,
                dotColor = VerifiedEmerald,
                selected = selectedTab == HomeGroupsTab.ALL_GROUPS,
                activeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                activeContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                badgeColor = VerifiedEmerald,
                onClick = { onSelectTab(HomeGroupsTab.ALL_GROUPS) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("home_tab_all_groups")
            )
        }
    }
}

@Composable
private fun HomeGroupTabButton(
    title: String,
    count: Int,
    dotColor: Color,
    selected: Boolean,
    activeContainerColor: Color,
    activeContentColor: Color,
    badgeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (selected) activeContainerColor else Color.Transparent
    val contentColor = if (selected) activeContentColor else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                color = badgeColor,
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = if (count > 99) "99+" else count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

/**
 * Compact single-line unread group message row:
 * Strictly displays Group Name, Sender Name, Latest Unread Message Preview (with ... truncation),
 * Time, and Unread Count Notification Badge on ONE single horizontal line without wrapping.
 */
@Composable
fun UnreadGroupSingleLineRow(
    summary: UnreadGroupSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val surfaceColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    val isLightSurface = surfaceColor.luminance() > 0.45f
    val groupNameColor = if (isLightSurface) HeroInkBlack else MaterialTheme.colorScheme.onSurface
    val senderColor = MaterialTheme.colorScheme.primary
    val previewColor = if (isLightSurface) HeroInkCharcoal else MaterialTheme.colorScheme.onSurfaceVariant
    val timeText = formatTimestampShort(summary.latestTimestamp)

    val oneLineAnnotated = buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = groupNameColor)) {
            append(summary.groupName)
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = previewColor)) {
            append(" • ")
        }
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = senderColor)) {
            append(summary.latestSenderName)
            append(": ")
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = previewColor)) {
            append(summary.latestMessagePreview)
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("home_unread_group_row_${summary.groupId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Blue unread indicator dot
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(ReceiptReadBlue)
        )

        // Single-line truncated Group Name • Sender: Message Preview
        Text(
            text = oneLineAnnotated,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        // Compact time label
        if (timeText.isNotBlank()) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelSmall,
                color = previewColor,
                maxLines = 1,
                softWrap = false
            )
        }

        // Vibrant unread notification badge
        Surface(
            color = ReceiptReadBlue,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.testTag("home_unread_badge_${summary.groupId}")
        ) {
            Text(
                text = if (summary.unreadCount > 99) "99+" else summary.unreadCount.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
fun UnreadGroupMessagesCardList(
    dashboard: HomeUnreadDashboardState,
    isHindi: Boolean,
    onOpenGroup: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (dashboard.unreadGroups.isEmpty()) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
            ),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            shape = RoundedCornerShape(16.dp),
            modifier = modifier
                .fillMaxWidth()
                .testTag("home_unread_empty_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = VerifiedEmerald.copy(alpha = 0.12f),
                    shape = CircleShape,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = null,
                            tint = VerifiedEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHindi) "कोई अपठित ग्रुप मैसेज नहीं" else "No unread group messages",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isHindi) "नया मैसेज आते ही यहाँ अपने आप लाइव दिखेगा।"
                        else "New group messages will appear here live automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    } else {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f)
            ),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            shape = RoundedCornerShape(16.dp),
            modifier = modifier
                .fillMaxWidth()
                .testTag("home_unread_group_list_card")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                dashboard.unreadGroups.forEachIndexed { index, summary ->
                    UnreadGroupSingleLineRow(
                        summary = summary,
                        onClick = { onOpenGroup(summary.groupId) }
                    )
                    if (index < dashboard.unreadGroups.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
            }
        }
    }
}
