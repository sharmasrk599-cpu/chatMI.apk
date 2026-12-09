package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.bulkRateLimitDataStore by preferencesDataStore(name = "chatmi_bulk_rate_limit")

enum class BulkDeliveryStatus {
    QUEUED,
    SENDING,
    SENT,
    DELIVERED,
    FAILED
}

data class BulkRecipientDelivery(
    val recipient: PublicProfile,
    val status: BulkDeliveryStatus = BulkDeliveryStatus.QUEUED,
    val chatId: String? = null,
    val messageId: String? = null,
    val errorReason: String? = null,
    val updatedAtMs: Long = 0L
)

data class BulkMessageCampaignState(
    val isSending: Boolean = false,
    val messageText: String = "",
    val startedAtMs: Long = 0L,
    val completedAtMs: Long = 0L,
    val items: List<BulkRecipientDelivery> = emptyList(),
    val statusBanner: String? = null
) {
    val totalCount: Int get() = items.size
    val sentCount: Int get() = items.count { it.status == BulkDeliveryStatus.SENT }
    val deliveredCount: Int get() = items.count { it.status == BulkDeliveryStatus.DELIVERED }
    val failedCount: Int get() = items.count { it.status == BulkDeliveryStatus.FAILED }
    val completedCount: Int
        get() = items.count {
            it.status == BulkDeliveryStatus.SENT ||
                it.status == BulkDeliveryStatus.DELIVERED ||
                it.status == BulkDeliveryStatus.FAILED
        }
    val progressFraction: Float
        get() = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount.toFloat()
}

data class BulkRateLimitCheckResult(
    val allowed: Boolean,
    val remainingInWindow: Int,
    val cooldownRemainingSec: Long = 0L,
    val reasonEn: String? = null,
    val reasonHi: String? = null
)

/**
 * Pure domain rules for Bulk Message / Group Message:
 * - Hard cap of 200 selected recipients per message
 * - Message length & content validation
 * - Anti-spam rolling 60-minute quota + campaign cooldown
 * - Strict exclusion of self and blocked users
 */
object BulkMessagePolicy {
    const val MAX_RECIPIENTS: Int = 200
    const val MAX_MESSAGE_LENGTH: Int = 4000
    const val MAX_MESSAGES_PER_HOUR: Int = 400
    const val WINDOW_DURATION_MS: Long = 60L * 60L * 1000L // 1 hour
    const val CAMPAIGN_COOLDOWN_MS: Long = 30L * 1000L // 30 seconds between campaigns
    const val PER_RECIPIENT_DELAY_MS: Long = 120L

    fun filterEligibleRecipients(
        directory: List<PublicProfile>,
        currentUserId: String,
        blockedUserIds: Set<String>
    ): List<PublicProfile> {
        return directory
            .asSequence()
            .filter { it.userId.isNotBlank() && it.userId != currentUserId }
            .filter { it.accountStatus.equals("ACTIVE", ignoreCase = true) }
            .filter { it.userId !in blockedUserIds }
            .distinctBy { it.userId }
            .toList()
    }

    fun selectUpToLimit(
        currentSelection: Set<String>,
        candidates: List<PublicProfile>,
        blockedUserIds: Set<String>,
        currentUserId: String,
        maxLimit: Int = MAX_RECIPIENTS
    ): Set<String> {
        val result = currentSelection
            .filter { it.isNotBlank() && it != currentUserId && it !in blockedUserIds }
            .take(maxLimit)
            .toMutableSet()
        for (candidate in candidates) {
            if (result.size >= maxLimit) break
            if (candidate.userId.isNotBlank() &&
                candidate.userId != currentUserId &&
                candidate.userId !in blockedUserIds &&
                candidate.accountStatus.equals("ACTIVE", ignoreCase = true)
            ) {
                result.add(candidate.userId)
            }
        }
        return result
    }

    fun validateMessage(rawText: String): String? {
        val clean = rawText.trim()
        return when {
            clean.isEmpty() -> "Please write a message before sending."
            clean.length > MAX_MESSAGE_LENGTH -> "Message cannot exceed $MAX_MESSAGE_LENGTH characters."
            else -> null
        }
    }

    fun evaluateRateLimit(
        recentSendTimestampsMs: List<Long>,
        lastCampaignAtMs: Long,
        requestedRecipientsCount: Int,
        nowMs: Long = System.currentTimeMillis()
    ): BulkRateLimitCheckResult {
        val activeEvents = recentSendTimestampsMs.filter { nowMs - it < WINDOW_DURATION_MS }
        val remaining = (MAX_MESSAGES_PER_HOUR - activeEvents.size).coerceAtLeast(0)

        if (requestedRecipientsCount <= 0) {
            return BulkRateLimitCheckResult(
                allowed = false,
                remainingInWindow = remaining,
                reasonEn = "Select at least 1 contact to send a message.",
                reasonHi = "मैसेज भेजने के लिए कम से कम 1 कॉन्टैक्ट चुनें।"
            )
        }
        if (requestedRecipientsCount > MAX_RECIPIENTS) {
            return BulkRateLimitCheckResult(
                allowed = false,
                remainingInWindow = remaining,
                reasonEn = "You can select a maximum of $MAX_RECIPIENTS contacts at once.",
                reasonHi = "आप एक बार में अधिकतम $MAX_RECIPIENTS लोगों को ही चुन सकते हैं।"
            )
        }

        if (lastCampaignAtMs > 0L) {
            val elapsed = nowMs - lastCampaignAtMs
            if (elapsed in 0 until CAMPAIGN_COOLDOWN_MS) {
                val waitSec = ((CAMPAIGN_COOLDOWN_MS - elapsed) + 999L) / 1000L
                return BulkRateLimitCheckResult(
                    allowed = false,
                    remainingInWindow = remaining,
                    cooldownRemainingSec = waitSec,
                    reasonEn = "Anti-spam cooldown active. Please wait ${waitSec}s before sending another bulk message.",
                    reasonHi = "स्पैम सुरक्षा सक्रिय है। अगला बल्क मैसेज भेजने से पहले कृपया ${waitSec} सेकंड प्रतीक्षा करें।"
                )
            }
        }

        if (requestedRecipientsCount > remaining) {
            return BulkRateLimitCheckResult(
                allowed = false,
                remainingInWindow = remaining,
                reasonEn = "Hourly anti-spam limit reached ($remaining/$MAX_MESSAGES_PER_HOUR messages remaining this hour). Reduce selection or try again later.",
                reasonHi = "प्रति घंटा स्पैम सीमा पूरी हो गई है (इस घंटे में $remaining/$MAX_MESSAGES_PER_HOUR शेष)। कृपया कम लोग चुनें या थोड़ी देर बाद प्रयास करें।"
            )
        }

        return BulkRateLimitCheckResult(
            allowed = true,
            remainingInWindow = remaining
        )
    }
}

/**
 * Persists per-user bulk send timestamps in DataStore so anti-spam rate limits hold across restarts.
 */
class BulkMessageRateLimitStore(private val context: Context) {

    private fun timestampsKey(userId: String) = stringPreferencesKey("bulk_ts_$userId")
    private fun lastCampaignKey(userId: String) = longPreferencesKey("bulk_last_campaign_$userId")

    suspend fun getRecentTimestamps(userId: String, nowMs: Long = System.currentTimeMillis()): List<Long> {
        val raw = context.bulkRateLimitDataStore.data.map { prefs ->
            prefs[timestampsKey(userId)].orEmpty()
        }.first()
        if (raw.isBlank()) return emptyList()
        return raw.split(",")
            .mapNotNull { it.toLongOrNull() }
            .filter { nowMs - it < BulkMessagePolicy.WINDOW_DURATION_MS }
    }

    suspend fun getLastCampaignTimestamp(userId: String): Long {
        return context.bulkRateLimitDataStore.data.map { prefs ->
            prefs[lastCampaignKey(userId)] ?: 0L
        }.first()
    }

    suspend fun checkQuota(userId: String, requestedCount: Int, nowMs: Long = System.currentTimeMillis()): BulkRateLimitCheckResult {
        val recent = getRecentTimestamps(userId, nowMs)
        val lastCampaign = getLastCampaignTimestamp(userId)
        return BulkMessagePolicy.evaluateRateLimit(
            recentSendTimestampsMs = recent,
            lastCampaignAtMs = lastCampaign,
            requestedRecipientsCount = requestedCount,
            nowMs = nowMs
        )
    }

    suspend fun recordSentMessages(userId: String, sentCount: Int, nowMs: Long = System.currentTimeMillis()) {
        if (sentCount <= 0) return
        context.bulkRateLimitDataStore.edit { prefs ->
            val existing = prefs[timestampsKey(userId)].orEmpty()
                .split(",")
                .mapNotNull { it.toLongOrNull() }
                .filter { nowMs - it < BulkMessagePolicy.WINDOW_DURATION_MS }
            val appended = existing + List(sentCount) { nowMs }
            prefs[timestampsKey(userId)] = appended.takeLast(BulkMessagePolicy.MAX_MESSAGES_PER_HOUR + 50).joinToString(",")
            prefs[lastCampaignKey(userId)] = nowMs
        }
    }
}
