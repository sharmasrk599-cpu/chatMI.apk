package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val BOOTSTRAPPED_ADMIN_EMAIL = "bijnor10@gmail.com"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val countryCode: String = "+91",
    val phoneNumber: String = "",
    val about: String = "",
    val photoUrl: String = "",
    val role: String = "MEMBER",
    val accountStatus: String = "ACTIVE",
    val language: String = "en",
    val themeMode: String = "SYSTEM",
    val readReceiptsEnabled: Boolean = true,
    val showPhoneToMembers: Boolean = true,
    val blockedUserIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasAdminAccess(): Boolean {
        return role == "ADMIN" || role == "SUPER_ADMIN" ||
            email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    }

    fun formattedContactNumber(): String {
        val clean = phoneNumber.filter { it.isDigit() }
        if (clean.length < 4) return ""
        val code = countryCode.trim().ifBlank { "+91" }
        return "$code $clean"
    }

    fun publicContactNumber(): String {
        return if (showPhoneToMembers) formattedContactNumber() else ""
    }

    fun maskedPhone(): String {
        val clean = phoneNumber.filter { it.isDigit() }
        if (clean.length < 4) return ""
        return "$countryCode ••••••${clean.takeLast(4)}"
    }
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val about: String = "",
    val photoUrl: String = "",
    val phoneMasked: String = "",
    val role: String = "MEMBER",
    val accountStatus: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasContactNumber(): Boolean = phoneMasked.any { it.isDigit() }
}

@Keep
@IgnoreExtraProperties
data class UserMembership(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val userId: String = "",
    val groupName: String = "",
    val groupDescription: String = "",
    val role: String = "MEMBER",
    val muted: Boolean = false,
    val urgentOnly: Boolean = false,
    val memberCount: Long = 1L,
    val lastMessagePreview: String = "",
    val unreadCount: Long = 0L,
    @ServerTimestamp val joinedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupInvitation(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val userId: String = "",
    val groupName: String = "",
    val groupDescription: String = "",
    val category: String = "Community",
    val invitedByUserId: String = "",
    val invitedByName: String = "",
    val memberCount: Long = 1L,
    val status: String = "PENDING", // PENDING, ACCEPTED, DECLINED
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InviteCodeRecord(
    @DocumentId val id: String = "",
    val code: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val groupDescription: String = "",
    val ownerId: String = "",
    val enabled: Boolean = true,
    val approvalRequired: Boolean = false,
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val type: String = "MESSAGE",
    val title: String = "",
    val body: String = "",
    val read: Boolean = false,
    val urgent: Boolean = false,
    val referenceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val notificationsEnabled: Boolean = true,
    val quietHoursEnabled: Boolean = false,
    val quietStartHour: Long = 22L,
    val quietEndHour: Long = 7L,
    val importantAnnouncementsOnly: Boolean = false,
    val readReceiptsEnabled: Boolean = true,
    val autoDownloadMedia: Boolean = false,
    val compressMediaOnUpload: Boolean = true,
    val language: String = "en",
    val themeMode: String = "SYSTEM",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialGroup(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val rulesText: String = "",
    val category: String = "Community",
    val iconUrl: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val inviteCode: String = "",
    val inviteEnabled: Boolean = true,
    val inviteExpiresAt: Timestamp? = null,
    val approvalRequired: Boolean = false,
    val postingMode: String = "ALL_MEMBERS", // ALL_MEMBERS, MODERATORS_AND_ADMINS, ADMINS_ONLY
    val allowReplies: Boolean = true,
    val allowDownloads: Boolean = true,
    val memberCount: Long = 1L,
    val maxMembers: Long = 20000L,
    val messageCount: Long = 0L,
    val announcementCount: Long = 0L,
    val documentCount: Long = 0L,
    val mediaCount: Long = 0L,
    val pinnedMessageId: String = "",
    val pinnedMessageText: String = "",
    val lastMessageText: String = "",
    val lastMessageSender: String = "",
    val lastMessageType: String = "",
    val discoverable: Boolean = false,
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupMember(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val userId: String = "",
    val displayName: String = "",
    val phoneMasked: String = "",
    val role: String = "MEMBER", // OWNER, ADMIN, MODERATOR, MEMBER
    val status: String = "ACTIVE", // ACTIVE, PENDING, BLOCKED, REMOVED
    val muted: Boolean = false,
    @ServerTimestamp val joinedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun canManageGroup(): Boolean = role == "OWNER" || role == "ADMIN"
    fun canModerate(): Boolean = role == "OWNER" || role == "ADMIN" || role == "MODERATOR"
}

@Keep
@IgnoreExtraProperties
data class GroupMessage(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "MEMBER",
    val contentType: String = "TEXT", // TEXT, ANNOUNCEMENT, DOCUMENT, IMAGE, VIDEO, AUDIO
    val text: String = "",
    val formattedStyle: String = "NORMAL", // NORMAL, BOLD, URGENT, PINNED
    val replyToMessageId: String = "",
    val replyToSenderName: String = "",
    val replyToSnippet: String = "",
    val forwardedFromGroup: String = "",
    val attachmentName: String = "",
    val attachmentMimeType: String = "",
    val attachmentSizeBytes: Long = 0L,
    val attachmentUrl: String = "",
    val attachmentLocalPath: String = "",
    val previewBase64: String = "",
    val chunkCount: Long = 0L,
    val mediaDurationSec: Long = 0L,
    val pinned: Boolean = false,
    val urgent: Boolean = false,
    val scheduledFor: Timestamp? = null,
    val deliveredCount: Long = 1L,
    val readCount: Long = 1L,
    val downloadCount: Long = 0L,
    val watchedCount: Long = 0L,
    val completedWatchCount: Long = 0L,
    val listenedCount: Long = 0L,
    val completedListenCount: Long = 0L,
    val totalMembersSnapshot: Long = 1L,
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun readPercentage(): Int {
        val denom = totalMembersSnapshot.coerceAtLeast(1L)
        return ((readCount.coerceAtMost(denom) * 100L) / denom).toInt()
    }

    fun unreadCount(): Long {
        return (totalMembersSnapshot - readCount).coerceAtLeast(0L)
    }

    fun tickState(): ReadTickState {
        return when {
            readCount > 1L || (totalMembersSnapshot <= 1L && readCount >= 1L) -> ReadTickState.READ_BLUE
            deliveredCount > 1L -> ReadTickState.DELIVERED_GREY
            else -> ReadTickState.SENT_GREY
        }
    }
}

enum class ReadTickState {
    SENT_GREY,
    DELIVERED_GREY,
    READ_BLUE
}

@Keep
@IgnoreExtraProperties
data class MessageReceipt(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val messageId: String = "",
    val userId: String = "",
    val userName: String = "",
    val status: String = "READ", // DELIVERED, READ, VIEWED, WATCHING, COMPLETED_WATCH, LISTENING, COMPLETED_LISTEN
    val deliveredAt: Timestamp? = null,
    val readAt: Timestamp? = null,
    val openedAt: Timestamp? = null,
    val downloaded: Boolean = false,
    val downloadedAt: Timestamp? = null,
    val progressPercent: Long = 100L,
    val completed: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContentReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reporterName: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val messageId: String = "",
    val reportedUserId: String = "",
    val reportedUserName: String = "",
    val reason: String = "SPAM", // SPAM, HARASSMENT, MISINFORMATION, INAPPROPRIATE_CONTENT, OTHER
    val details: String = "",
    val status: String = "OPEN", // OPEN, REVIEWED, RESOLVED, DISMISSED
    val resolutionNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformConfig(
    @DocumentId val id: String = "settings",
    val maxFileSizeMb: Long = 50L,
    val maxGroupMembers: Long = 20000L,
    val notificationBatchWindowSec: Long = 30L,
    val allowPublicGroupCreation: Boolean = true,
    val latestVersionCode: Long = 1L,
    val latestVersionName: String = "1.0",
    val updateTitle: String = "",
    val updateNotes: String = "",
    val updateUrl: String = "",
    val forceUpdate: Boolean = false,
    val autoUpdateEnabled: Boolean = true,
    @ServerTimestamp val updatePublishedAt: Timestamp? = null,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasNewerUpdate(installedVersionCode: Int): Boolean {
        return latestVersionCode > installedVersionCode.toLong()
    }
}

@Keep
@IgnoreExtraProperties
data class AppInstallRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val appVersionCode: Long = 1L,
    val appVersionName: String = "1.0",
    val deviceModel: String = "",
    val downloadCount: Long = 1L,
    @ServerTimestamp val installedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CountryDialCode(
    val name: String,
    val code: String,
    val flag: String
)

val SUPPORTED_COUNTRY_CODES = listOf(
    CountryDialCode("India", "+91", "IN"),
    CountryDialCode("United States", "+1", "US"),
    CountryDialCode("United Kingdom", "+44", "GB"),
    CountryDialCode("UAE", "+971", "AE"),
    CountryDialCode("Singapore", "+65", "SG"),
    CountryDialCode("Australia", "+61", "AU"),
    CountryDialCode("Canada", "+1", "CA"),
    CountryDialCode("Nepal", "+977", "NP")
)
