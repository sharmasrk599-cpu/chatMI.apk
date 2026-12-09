package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class MessageReadTab {
    UNREAD,
    READ
}

enum class MessageDateFilter {
    ALL,
    TODAY,
    YESTERDAY,
    LAST_7_DAYS,
    LAST_30_DAYS,
    CUSTOM_DATE
}

data class ReadDateSection(
    val dateKey: String,
    val label: String,
    val messages: List<GroupMessage>
)

data class CategorizedGroupMessages(
    val unreadMessages: List<GroupMessage>,
    val readMessages: List<GroupMessage>,
    val readDateSections: List<ReadDateSection>,
    val totalUnreadCount: Int,
    val totalReadCount: Int
)

object GroupMessageCategoryHelper {

    val READ_RECEIPT_STATUSES: Set<String> = setOf(
        "READ",
        "VIEWED",
        "WATCHING",
        "COMPLETED_WATCH",
        "LISTENING",
        "COMPLETED_LISTEN"
    )

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun isReceiptConsideredRead(receipt: MessageReceipt?): Boolean {
        if (receipt == null) return false
        return receipt.readAt != null || receipt.status in READ_RECEIPT_STATUSES
    }

    /**
     * Determines whether a group message is in the current user's Read category.
     * - Sender's own messages are always considered Read for the sender.
     * - Deleted messages do not accumulate phantom unread badges.
     * - Messages from other members stay Unread until explicitly opened by this user.
     */
    fun isMessageReadByUser(
        message: GroupMessage,
        currentUserId: String,
        readMessageIds: Set<String>
    ): Boolean {
        if (message.senderId == currentUserId) return true
        if (message.deleted) return true
        return message.id in readMessageIds
    }

    fun effectiveTimestampMs(message: GroupMessage): Long {
        return message.createdAt?.toDate()?.time ?: 0L
    }

    /**
     * Converts a UTC midnight timestamp returned by Material 3 DatePickerState into
     * local midnight start-of-day milliseconds for the same calendar year/month/day.
     */
    fun utcDatePickerMillisToLocalDayStart(
        utcDateMillis: Long,
        localTimeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcDateMillis
        }
        val localCal = Calendar.getInstance(localTimeZone).apply {
            clear()
            set(
                utcCal.get(Calendar.YEAR),
                utcCal.get(Calendar.MONTH),
                utcCal.get(Calendar.DAY_OF_MONTH),
                0,
                0,
                0
            )
            set(Calendar.MILLISECOND, 0)
        }
        return localCal.timeInMillis
    }

    fun startOfDayMs(
        timestampMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = timestampMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun matchesDateFilter(
        timestampMs: Long,
        filter: MessageDateFilter,
        customDateStartMs: Long? = null,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        if (filter == MessageDateFilter.ALL) return true
        if (timestampMs <= 0L) return false

        val todayStart = startOfDayMs(nowMs, timeZone)
        val tomorrowStart = todayStart + DAY_MS
        val yesterdayStart = todayStart - DAY_MS

        return when (filter) {
            MessageDateFilter.ALL -> true
            MessageDateFilter.TODAY -> timestampMs in todayStart until tomorrowStart
            MessageDateFilter.YESTERDAY -> timestampMs in yesterdayStart until todayStart
            MessageDateFilter.LAST_7_DAYS -> timestampMs >= (todayStart - 6L * DAY_MS)
            MessageDateFilter.LAST_30_DAYS -> timestampMs >= (todayStart - 29L * DAY_MS)
            MessageDateFilter.CUSTOM_DATE -> {
                val targetStart = customDateStartMs?.let { startOfDayMs(it, timeZone) } ?: return true
                timestampMs in targetStart until (targetStart + DAY_MS)
            }
        }
    }

    fun formatDateSectionLabel(
        timestampMs: Long,
        isHindi: Boolean,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        if (timestampMs <= 0L) return if (isHindi) "हालिया" else "Recent"
        val msgDayStart = startOfDayMs(timestampMs, timeZone)
        val todayStart = startOfDayMs(nowMs, timeZone)
        val yesterdayStart = todayStart - DAY_MS

        return when (msgDayStart) {
            todayStart -> if (isHindi) "आज (Today)" else "Today"
            yesterdayStart -> if (isHindi) "कल (Yesterday)" else "Yesterday"
            else -> {
                val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).apply {
                    this.timeZone = timeZone
                }
                sdf.format(Date(timestampMs))
            }
        }
    }

    fun formatSelectedDateShort(
        localDayStartMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).apply {
            this.timeZone = timeZone
        }
        return sdf.format(Date(localDayStartMs))
    }

    /**
     * Partitions group messages into Unread (newest first) and Read (organized by date & time),
     * applying visibility, search query, content type filter, and date filter to both categories
     * while preserving true overall Unread/Read badge counts.
     */
    fun partitionAndSortMessages(
        messages: List<GroupMessage>,
        currentUserId: String,
        readMessageIds: Set<String>,
        blockedUserIds: Set<String> = emptySet(),
        canManageScheduled: Boolean = false,
        searchQuery: String = "",
        contentTypeFilter: String = "ALL",
        dateFilter: MessageDateFilter = MessageDateFilter.ALL,
        customDateStartMs: Long? = null,
        readSortOldestFirst: Boolean = false,
        isHindi: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): CategorizedGroupMessages {
        val baseVisible = messages.filter { msg ->
            if (msg.senderId in blockedUserIds) return@filter false
            val sched = msg.scheduledFor
            if (sched != null && sched.toDate().time > nowMs && !canManageScheduled && msg.senderId != currentUserId) {
                return@filter false
            }
            true
        }

        val allUnread = mutableListOf<GroupMessage>()
        val allRead = mutableListOf<GroupMessage>()

        for (msg in baseVisible) {
            if (isMessageReadByUser(msg, currentUserId, readMessageIds)) {
                allRead.add(msg)
            } else {
                allUnread.add(msg)
            }
        }

        val trimmedQuery = searchQuery.trim()
        fun matchesActiveFilters(msg: GroupMessage): Boolean {
            val typeMatch = contentTypeFilter == "ALL" || msg.contentType == contentTypeFilter
            val queryMatch = trimmedQuery.isBlank() ||
                msg.text.contains(trimmedQuery, ignoreCase = true) ||
                msg.senderName.contains(trimmedQuery, ignoreCase = true) ||
                msg.attachmentName.contains(trimmedQuery, ignoreCase = true)
            val dateMatch = matchesDateFilter(
                timestampMs = effectiveTimestampMs(msg),
                filter = dateFilter,
                customDateStartMs = customDateStartMs,
                nowMs = nowMs,
                timeZone = timeZone
            )
            return typeMatch && queryMatch && dateMatch
        }

        // Unread category: newest messages ALWAYS appear at the top
        val filteredUnread = allUnread
            .filter(::matchesActiveFilters)
            .sortedByDescending { effectiveTimestampMs(it) }

        // Read category: organized cleanly by date & time
        val filteredRead = allRead
            .filter(::matchesActiveFilters)
            .let { list ->
                if (readSortOldestFirst) {
                    list.sortedBy { effectiveTimestampMs(it) }
                } else {
                    list.sortedByDescending { effectiveTimestampMs(it) }
                }
            }

        val dayKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            this.timeZone = timeZone
        }
        val groupedByDay = LinkedHashMap<String, MutableList<GroupMessage>>()
        val labelByDay = HashMap<String, String>()

        for (msg in filteredRead) {
            val ts = effectiveTimestampMs(msg)
            val key = if (ts > 0L) dayKeyFormat.format(Date(ts)) else "recent"
            groupedByDay.getOrPut(key) { mutableListOf() }.add(msg)
            if (key !in labelByDay) {
                labelByDay[key] = formatDateSectionLabel(ts, isHindi, nowMs, timeZone)
            }
        }

        val readSections = groupedByDay.map { (dayKey, dayMessages) ->
            ReadDateSection(
                dateKey = dayKey,
                label = labelByDay[dayKey].orEmpty(),
                messages = dayMessages
            )
        }

        return CategorizedGroupMessages(
            unreadMessages = filteredUnread,
            readMessages = filteredRead,
            readDateSections = readSections,
            totalUnreadCount = allUnread.size,
            totalReadCount = allRead.size
        )
    }
}
