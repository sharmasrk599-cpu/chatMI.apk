package com.example.data

import com.google.firebase.Timestamp

enum class HomeGroupsTab {
    UNREAD_GROUPS,
    ALL_GROUPS
}

data class UnreadGroupSummary(
    val groupId: String,
    val groupName: String,
    val unreadCount: Int,
    val latestUnreadMessageId: String,
    val latestSenderName: String,
    val latestMessagePreview: String,
    val latestTimestamp: Timestamp?,
    val latestTimestampMs: Long
)

data class HomeUnreadDashboardState(
    val unreadGroups: List<UnreadGroupSummary> = emptyList(),
    val unreadByGroupId: Map<String, UnreadGroupSummary> = emptyMap(),
    val totalUnreadMessages: Int = 0,
    val totalUnreadGroups: Int = 0,
    val isLoading: Boolean = false
)

object HomeUnreadDashboardHelper {

    /**
     * Normalizes a message into a guaranteed single-line preview string (no line breaks).
     */
    fun buildSingleLinePreview(message: GroupMessage): String {
        val normalizedText = message.text
            .replace("\r\n", " ")
            .replace('\n', ' ')
            .replace('\r', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
        if (normalizedText.isNotEmpty()) return normalizedText

        val fileLabel = message.attachmentName.trim()
        return when (message.contentType) {
            "IMAGE" -> if (fileLabel.isNotEmpty()) "Photo: $fileLabel" else "Photo"
            "VIDEO" -> if (fileLabel.isNotEmpty()) "Video: $fileLabel" else "Video"
            "AUDIO" -> if (fileLabel.isNotEmpty()) "Audio: $fileLabel" else "Voice / Audio"
            "DOCUMENT" -> if (fileLabel.isNotEmpty()) "Document: $fileLabel" else "Document"
            "ANNOUNCEMENT" -> "Announcement"
            else -> "New message"
        }
    }

    fun computeGroupUnreadSummary(
        membership: UserMembership,
        messages: List<GroupMessage>,
        currentUserId: String,
        readMessageIds: Set<String>,
        blockedUserIds: Set<String> = emptySet(),
        nowMs: Long = System.currentTimeMillis()
    ): UnreadGroupSummary? {
        if (membership.groupId.isBlank() || messages.isEmpty()) return null
        val canManage = membership.role in setOf("OWNER", "ADMIN")

        val unreadMessages = messages.filter { msg ->
            if (msg.id.isBlank() || msg.deleted) return@filter false
            if (msg.senderId in blockedUserIds) return@filter false
            val sched = msg.scheduledFor
            if (sched != null && sched.toDate().time > nowMs && !canManage && msg.senderId != currentUserId) {
                return@filter false
            }
            !GroupMessageCategoryHelper.isMessageReadByUser(
                message = msg,
                currentUserId = currentUserId,
                readMessageIds = readMessageIds
            )
        }

        if (unreadMessages.isEmpty()) return null

        val latestUnread = unreadMessages.maxByOrNull { GroupMessageCategoryHelper.effectiveTimestampMs(it) }
            ?: return null

        val latestTsMs = GroupMessageCategoryHelper.effectiveTimestampMs(latestUnread)
        return UnreadGroupSummary(
            groupId = membership.groupId,
            groupName = membership.groupName.ifBlank { "Group" },
            unreadCount = unreadMessages.size,
            latestUnreadMessageId = latestUnread.id,
            latestSenderName = latestUnread.senderName.ifBlank { "Member" },
            latestMessagePreview = buildSingleLinePreview(latestUnread),
            latestTimestamp = latestUnread.createdAt,
            latestTimestampMs = latestTsMs
        )
    }

    /**
     * Builds the Home Page Unread Group Messages Dashboard state across all joined groups:
     * - Includes only groups that have unread messages for [currentUserId]
     * - Sorts groups by latest unread message timestamp descending (newest first)
     * - Computes total unread message count across all unread groups
     */
    fun buildDashboardState(
        memberships: List<UserMembership>,
        messagesByGroup: Map<String, List<GroupMessage>>,
        readIdsByGroup: Map<String, Set<String>>,
        currentUserId: String,
        blockedUserIds: Set<String> = emptySet(),
        isLoading: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): HomeUnreadDashboardState {
        val groupMemberships = memberships.filter { it.groupId.isNotBlank() && !it.groupId.startsWith("dm_") }
        val summaries = groupMemberships.mapNotNull { membership ->
            val groupMsgs = messagesByGroup[membership.groupId].orEmpty()
            val readIds = readIdsByGroup[membership.groupId].orEmpty()
            computeGroupUnreadSummary(
                membership = membership,
                messages = groupMsgs,
                currentUserId = currentUserId,
                readMessageIds = readIds,
                blockedUserIds = blockedUserIds,
                nowMs = nowMs
            )
        }.sortedWith(
            compareByDescending<UnreadGroupSummary> { it.latestTimestampMs }
                .thenByDescending { it.unreadCount }
                .thenBy { it.groupName.lowercase() }
        )

        val totalUnreadMsgs = summaries.sumOf { it.unreadCount }
        return HomeUnreadDashboardState(
            unreadGroups = summaries,
            unreadByGroupId = summaries.associateBy { it.groupId },
            totalUnreadMessages = totalUnreadMsgs,
            totalUnreadGroups = summaries.size,
            isLoading = isLoading
        )
    }
}
