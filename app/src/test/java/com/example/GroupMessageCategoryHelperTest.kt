package com.example

import com.example.data.GroupMessage
import com.example.data.GroupMessageCategoryHelper
import com.example.data.MessageDateFilter
import com.example.data.MessageReceipt
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

class GroupMessageCategoryHelperTest {

    private val utcZone: TimeZone = TimeZone.getTimeZone("UTC")

    private fun utcMs(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int = 0): Long {
        val cal = Calendar.getInstance(utcZone).apply {
            clear()
            set(year, monthZeroBased, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun msg(
        id: String,
        senderId: String,
        senderName: String = "Member",
        text: String = "Hello $id",
        timeMs: Long,
        contentType: String = "TEXT",
        deleted: Boolean = false
    ): GroupMessage {
        return GroupMessage(
            id = id,
            groupId = "g1",
            senderId = senderId,
            senderName = senderName,
            contentType = contentType,
            text = text,
            deleted = deleted,
            createdAt = Timestamp(Date(timeMs))
        )
    }

    @Test
    fun unopenedOtherMessagesStayUnreadAndSortedNewestFirst() {
        val nowMs = utcMs(2026, Calendar.DECEMBER, 4, 15, 0)
        val m1 = msg("m1", "u2", text = "Older unread", timeMs = utcMs(2026, Calendar.DECEMBER, 4, 9, 0))
        val m2 = msg("m2", "u3", text = "Newest unread", timeMs = utcMs(2026, Calendar.DECEMBER, 4, 14, 30))
        val m3 = msg("m3", "u1", text = "My sent message", timeMs = utcMs(2026, Calendar.DECEMBER, 4, 10, 0))

        val result = GroupMessageCategoryHelper.partitionAndSortMessages(
            messages = listOf(m1, m2, m3),
            currentUserId = "u1",
            readMessageIds = emptySet(),
            nowMs = nowMs,
            timeZone = utcZone
        )

        assertEquals(2, result.totalUnreadCount)
        assertEquals(1, result.totalReadCount)
        assertEquals(listOf("m2", "m1"), result.unreadMessages.map { it.id })
        assertEquals(listOf("m3"), result.readMessages.map { it.id })
    }

    @Test
    fun openingMessageMovesItFromUnreadToReadPerUserSeparately() {
        val nowMs = utcMs(2026, Calendar.DECEMBER, 4, 15, 0)
        val m1 = msg("m1", "u3", timeMs = utcMs(2026, Calendar.DECEMBER, 4, 11, 0))
        val m2 = msg("m2", "u3", timeMs = utcMs(2026, Calendar.DECEMBER, 4, 12, 0))

        // User A opens m1
        val userAResult = GroupMessageCategoryHelper.partitionAndSortMessages(
            messages = listOf(m1, m2),
            currentUserId = "userA",
            readMessageIds = setOf("m1"),
            nowMs = nowMs,
            timeZone = utcZone
        )
        // User B has not opened anything
        val userBResult = GroupMessageCategoryHelper.partitionAndSortMessages(
            messages = listOf(m1, m2),
            currentUserId = "userB",
            readMessageIds = emptySet(),
            nowMs = nowMs,
            timeZone = utcZone
        )

        assertEquals(listOf("m2"), userAResult.unreadMessages.map { it.id })
        assertEquals(listOf("m1"), userAResult.readMessages.map { it.id })
        assertEquals(listOf("m2", "m1"), userBResult.unreadMessages.map { it.id })
        assertTrue(userBResult.readMessages.isEmpty())
    }

    @Test
    fun readMessagesGroupedByDateAndSupportDateAndSearchFilters() {
        val nowMs = utcMs(2026, Calendar.DECEMBER, 4, 18, 0)
        val todayMsg = msg("today1", "u2", senderName = "Aarav", text = "Project update", timeMs = utcMs(2026, Calendar.DECEMBER, 4, 14, 0))
        val yesterdayMsg = msg("yest1", "u2", senderName = "Meera", text = "Meeting notes", timeMs = utcMs(2026, Calendar.DECEMBER, 3, 16, 0))
        val olderMsg = msg("old1", "u2", senderName = "Rohan", text = "Project archive", timeMs = utcMs(2026, Calendar.NOVEMBER, 20, 10, 0))
        val allReadIds = setOf("today1", "yest1", "old1")

        // All dates grouped into 3 date sections
        val allGrouped = GroupMessageCategoryHelper.partitionAndSortMessages(
            messages = listOf(olderMsg, todayMsg, yesterdayMsg),
            currentUserId = "u1",
            readMessageIds = allReadIds,
            nowMs = nowMs,
            timeZone = utcZone
        )
        assertEquals(3, allGrouped.readDateSections.size)
        assertEquals("Today", allGrouped.readDateSections[0].label)
        assertEquals("Yesterday", allGrouped.readDateSections[1].label)
        assertEquals("20 Nov 2026", allGrouped.readDateSections[2].label)

        // Filter by YESTERDAY
        val yesterdayOnly = GroupMessageCategoryHelper.partitionAndSortMessages(
            messages = listOf(olderMsg, todayMsg, yesterdayMsg),
            currentUserId = "u1",
            readMessageIds = allReadIds,
            dateFilter = MessageDateFilter.YESTERDAY,
            nowMs = nowMs,
            timeZone = utcZone
        )
        assertEquals(listOf("yest1"), yesterdayOnly.readMessages.map { it.id })

        // Filter by CUSTOM_DATE + search query
        val customDateStart = GroupMessageCategoryHelper.utcDatePickerMillisToLocalDayStart(
            utcMs(2026, Calendar.NOVEMBER, 20, 0, 0),
            utcZone
        )
        val customAndSearch = GroupMessageCategoryHelper.partitionAndSortMessages(
            messages = listOf(olderMsg, todayMsg, yesterdayMsg),
            currentUserId = "u1",
            readMessageIds = allReadIds,
            searchQuery = "project",
            dateFilter = MessageDateFilter.CUSTOM_DATE,
            customDateStartMs = customDateStart,
            nowMs = nowMs,
            timeZone = utcZone
        )
        assertEquals(listOf("old1"), customAndSearch.readMessages.map { it.id })
        // Total counts remain accurate even while filtered
        assertEquals(3, customAndSearch.totalReadCount)
    }

    @Test
    fun receiptReadStatusDistinguishesDeliveredFromRead() {
        val deliveredOnly = MessageReceipt(userId = "u1", status = "DELIVERED", readAt = null)
        val readReceipt = MessageReceipt(userId = "u1", status = "READ", readAt = Timestamp.now())
        val viewedReceipt = MessageReceipt(userId = "u1", status = "VIEWED", readAt = null)

        assertFalse(GroupMessageCategoryHelper.isReceiptConsideredRead(deliveredOnly))
        assertTrue(GroupMessageCategoryHelper.isReceiptConsideredRead(readReceipt))
        assertTrue(GroupMessageCategoryHelper.isReceiptConsideredRead(viewedReceipt))
    }
}
