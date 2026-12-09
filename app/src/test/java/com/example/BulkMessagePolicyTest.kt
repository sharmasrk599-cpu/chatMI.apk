package com.example

import com.example.data.BulkDeliveryStatus
import com.example.data.BulkMessageCampaignState
import com.example.data.BulkMessagePolicy
import com.example.data.BulkRecipientDelivery
import com.example.data.PublicProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BulkMessagePolicyTest {

    private fun makeUsers(count: Int): List<PublicProfile> =
        (1..count).map { idx ->
            PublicProfile(
                id = "user_$idx",
                userId = "user_$idx",
                displayName = "Contact $idx",
                accountStatus = "ACTIVE"
            )
        }

    @Test
    fun selectUpToLimit_enforces200MaxCapAndExcludesSelfAndBlocked() {
        val users = makeUsers(260)
        val blocked = setOf("user_2", "user_5", "user_10")
        val selected = BulkMessagePolicy.selectUpToLimit(
            currentSelection = emptySet(),
            candidates = users,
            blockedUserIds = blocked,
            currentUserId = "user_1"
        )
        assertEquals(200, selected.size)
        assertFalse("user_1" in selected)
        assertFalse("user_2" in selected)
        assertFalse("user_5" in selected)
        assertFalse("user_10" in selected)
    }

    @Test
    fun filterEligibleRecipients_excludesInactiveBlockedAndSelf() {
        val users = listOf(
            PublicProfile(userId = "me", displayName = "Me", accountStatus = "ACTIVE"),
            PublicProfile(userId = "blocked_u", displayName = "Blocked", accountStatus = "ACTIVE"),
            PublicProfile(userId = "suspended_u", displayName = "Suspended", accountStatus = "SUSPENDED"),
            PublicProfile(userId = "ok_1", displayName = "Friend 1", accountStatus = "ACTIVE"),
            PublicProfile(userId = "ok_2", displayName = "Friend 2", accountStatus = "ACTIVE")
        )
        val eligible = BulkMessagePolicy.filterEligibleRecipients(
            directory = users,
            currentUserId = "me",
            blockedUserIds = setOf("blocked_u")
        )
        assertEquals(listOf("ok_1", "ok_2"), eligible.map { it.userId })
    }

    @Test
    fun validateMessage_checksEmptyAndMaxLength() {
        assertNotNull(BulkMessagePolicy.validateMessage("   "))
        assertNotNull(BulkMessagePolicy.validateMessage("a".repeat(BulkMessagePolicy.MAX_MESSAGE_LENGTH + 1)))
        assertNull(BulkMessagePolicy.validateMessage("Namaste! Important update for everyone."))
    }

    @Test
    fun evaluateRateLimit_enforcesCooldownAndHourlyQuota() {
        val now = 10_000_000L

        // Within 30s cooldown -> blocked
        val cooldownResult = BulkMessagePolicy.evaluateRateLimit(
            recentSendTimestampsMs = listOf(now - 5_000L),
            lastCampaignAtMs = now - 5_000L,
            requestedRecipientsCount = 5,
            nowMs = now
        )
        assertFalse(cooldownResult.allowed)
        assertTrue(cooldownResult.cooldownRemainingSec > 0L)

        // Past cooldown and under hourly quota -> allowed
        val allowedResult = BulkMessagePolicy.evaluateRateLimit(
            recentSendTimestampsMs = List(100) { now - 60_000L },
            lastCampaignAtMs = now - 60_000L,
            requestedRecipientsCount = 200,
            nowMs = now
        )
        assertTrue(allowedResult.allowed)
        assertEquals(300, allowedResult.remainingInWindow)

        // Request exceeds remaining hourly quota -> blocked
        val overQuota = BulkMessagePolicy.evaluateRateLimit(
            recentSendTimestampsMs = List(350) { now - 120_000L },
            lastCampaignAtMs = now - 120_000L,
            requestedRecipientsCount = 60,
            nowMs = now
        )
        assertFalse(overQuota.allowed)
        assertEquals(50, overQuota.remainingInWindow)

        // Old timestamps (>1 hour ago) expire automatically
        val expired = BulkMessagePolicy.evaluateRateLimit(
            recentSendTimestampsMs = List(400) { now - BulkMessagePolicy.WINDOW_DURATION_MS - 10_000L },
            lastCampaignAtMs = now - BulkMessagePolicy.WINDOW_DURATION_MS - 10_000L,
            requestedRecipientsCount = 200,
            nowMs = now
        )
        assertTrue(expired.allowed)
        assertEquals(BulkMessagePolicy.MAX_MESSAGES_PER_HOUR, expired.remainingInWindow)
    }

    @Test
    fun campaignState_computesCountsAndProgress() {
        val users = makeUsers(4)
        val state = BulkMessageCampaignState(
            isSending = false,
            messageText = "Hello",
            items = listOf(
                BulkRecipientDelivery(users[0], BulkDeliveryStatus.DELIVERED),
                BulkRecipientDelivery(users[1], BulkDeliveryStatus.SENT),
                BulkRecipientDelivery(users[2], BulkDeliveryStatus.FAILED, errorReason = "Blocked"),
                BulkRecipientDelivery(users[3], BulkDeliveryStatus.QUEUED)
            )
        )
        assertEquals(4, state.totalCount)
        assertEquals(1, state.deliveredCount)
        assertEquals(1, state.sentCount)
        assertEquals(1, state.failedCount)
        assertEquals(3, state.completedCount)
        assertEquals(0.75f, state.progressFraction, 0.001f)
    }
}
