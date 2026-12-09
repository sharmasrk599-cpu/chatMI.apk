package com.example

import com.example.data.GroupMessage
import com.example.data.HomeUnreadDashboardHelper
import com.example.data.UserMembership
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class HomeUnreadDashboardHelperTest {

    private fun membership(groupId: String, name: String): UserMembership {
        return UserMembership(
            id = groupId,
            groupId = groupId,
            userId = "u1",
            groupName = name
        )
    }

    private fun message(
        id: String,
        groupId: String,
        senderId: String,
        senderName: String,
        text: String,
        timeMs: Long,
        contentType: String = "TEXT"
    ): GroupMessage {
        return GroupMessage(
            id = id,
            groupId = groupId,
            senderId = senderId,
            senderName = senderName,
            contentType = contentType,
            text = text,
            createdAt = Timestamp(Date(timeMs))
        )
    }

    @Test
    fun buildsSingleLinePreviewWithoutNewlines() {
        val multiline = message(
            id = "m1",
            groupId = "g1",
            senderId = "u2",
            senderName = "Riya",
            text = "Line one\nLine two\r\n   Line   three",
            timeMs = 1_000_000L
        )
        val preview = HomeUnreadDashboardHelper.buildSingleLinePreview(multiline)
        assertFalse(preview.contains('\n'))
        assertFalse(preview.contains('\r'))
        assertEquals("Line one Line two Line three", preview)
    }

    @Test
    fun sortsUnreadGroupsByLatestUnreadFirstAndSumsTotalUnread() {
        val g1 = membership("g1", "Bijnor Team")
        val g2 = membership("g2", "Family Group")
        val g3 = membership("g3", "All Read Group")
        val dm = membership("dm_u1_u2", "Direct Chat")

        val messagesByGroup = mapOf(
            "g1" to listOf(
                message("m1", "g1", "u2", "Amit", "Earlier msg", 1_000L),
                message("m2", "g1", "u3", "Neha", "Second msg", 2_000L)
            ),
            "g2" to listOf(
                message("m3", "g2", "u4", "Raj", "Brand new update!", 5_000L),
                message("m4", "g2", "u1", "Me", "My own sent msg", 6_000L)
            ),
            "g3" to listOf(
                message("m5", "g3", "u2", "Amit", "Already read", 4_000L)
            ),
            "dm_u1_u2" to listOf(
                message("m6", "dm_u1_u2", "u2", "Amit", "Private DM", 9_000L)
            )
        )

        val readIdsByGroup = mapOf(
            "g3" to setOf("m5")
        )

        val dashboard = HomeUnreadDashboardHelper.buildDashboardState(
            memberships = listOf(g1, g2, g3, dm),
            messagesByGroup = messagesByGroup,
            readIdsByGroup = readIdsByGroup,
            currentUserId = "u1"
        )

        // Only g2 and g1 have unread group messages; g2 is newer (5000 > 2000) so g2 comes FIRST
        assertEquals(2, dashboard.totalUnreadGroups)
        assertEquals(3, dashboard.totalUnreadMessages)
        assertEquals(listOf("g2", "g1"), dashboard.unreadGroups.map { it.groupId })
        assertEquals("Raj", dashboard.unreadGroups[0].latestSenderName)
        assertEquals(1, dashboard.unreadGroups[0].unreadCount)
        assertEquals("Neha", dashboard.unreadGroups[1].latestSenderName)
        assertEquals(2, dashboard.unreadGroups[1].unreadCount)
    }

    @Test
    fun readingMessagesImmediatelyReducesAndClearsGroupUnreadCountPerUser() {
        val g1 = membership("g1", "Office")
        val msgs = mapOf(
            "g1" to listOf(
                message("m1", "g1", "u2", "Priya", "First", 1_000L),
                message("m2", "g1", "u2", "Priya", "Second", 2_000L)
            )
        )

        // User A reads m2 -> 1 unread remains (m1)
        val afterOneRead = HomeUnreadDashboardHelper.buildDashboardState(
            memberships = listOf(g1),
            messagesByGroup = msgs,
            readIdsByGroup = mapOf("g1" to setOf("m2")),
            currentUserId = "userA"
        )
        assertEquals(1, afterOneRead.totalUnreadMessages)
        assertEquals("m1", afterOneRead.unreadGroups.first().latestUnreadMessageId)

        // User A reads both -> 0 unread, group removed from unread list
        val afterAllRead = HomeUnreadDashboardHelper.buildDashboardState(
            memberships = listOf(g1),
            messagesByGroup = msgs,
            readIdsByGroup = mapOf("g1" to setOf("m1", "m2")),
            currentUserId = "userA"
        )
        assertEquals(0, afterAllRead.totalUnreadMessages)
        assertTrue(afterAllRead.unreadGroups.isEmpty())

        // User B has not read anything -> still sees 2 unread
        val userBDashboard = HomeUnreadDashboardHelper.buildDashboardState(
            memberships = listOf(g1),
            messagesByGroup = msgs,
            readIdsByGroup = emptyMap(),
            currentUserId = "userB"
        )
        assertEquals(2, userBDashboard.totalUnreadMessages)
    }
}
