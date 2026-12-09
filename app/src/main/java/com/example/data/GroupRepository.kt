package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import java.util.UUID

class GroupRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val raw = UUID.randomUUID().toString().replace("-", "")
        return (0 until 8).map { i ->
            val idx = raw[i].code % chars.length
            chars[idx]
        }.joinToString("")
    }

    suspend fun createGroup(
        name: String,
        description: String,
        rulesText: String,
        category: String,
        postingMode: String,
        approvalRequired: Boolean,
        allowReplies: Boolean,
        allowDownloads: Boolean,
        discoverable: Boolean,
        maxMembers: Long,
        ownerProfile: UserProfile
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanName = name.trim().take(100)
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Group name must be at least 2 characters."))
        }
        val groupRef = db.collection("groups").document()
        val groupId = groupRef.id
        val inviteCode = generateInviteCode()
        val ownerName = ownerProfile.displayName.ifBlank { "Group Owner" }.take(80)
        val validPostingMode = if (postingMode in listOf("ALL_MEMBERS", "MODERATORS_AND_ADMINS", "ADMINS_ONLY")) {
            postingMode
        } else "ALL_MEMBERS"

        return try {
            val batch = db.batch()
            val groupPayload = mapOf(
                "name" to cleanName,
                "description" to description.trim().take(1000),
                "rulesText" to rulesText.trim().take(2000),
                "category" to category.trim().ifBlank { "Community" }.take(60),
                "ownerId" to uid,
                "ownerName" to ownerName,
                "inviteCode" to inviteCode,
                "inviteEnabled" to true,
                "approvalRequired" to approvalRequired,
                "postingMode" to validPostingMode,
                "allowReplies" to allowReplies,
                "allowDownloads" to allowDownloads,
                "memberCount" to 1L,
                "maxMembers" to maxMembers.coerceIn(10L, 50000L),
                "messageCount" to 0L,
                "announcementCount" to 0L,
                "documentCount" to 0L,
                "mediaCount" to 0L,
                "discoverable" to false,
                "status" to "ACTIVE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(groupRef, groupPayload)

            batch.set(
                groupRef.collection("members").document(uid),
                mapOf(
                    "groupId" to groupId,
                    "userId" to uid,
                    "displayName" to ownerName,
                    "phoneMasked" to ownerProfile.publicContactNumber(),
                    "role" to "OWNER",
                    "status" to "ACTIVE",
                    "muted" to false,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.set(
                db.collection("users").document(uid).collection("memberships").document(groupId),
                mapOf(
                    "groupId" to groupId,
                    "userId" to uid,
                    "groupName" to cleanName,
                    "groupDescription" to description.trim().take(480),
                    "role" to "OWNER",
                    "muted" to false,
                    "urgentOnly" to false,
                    "memberCount" to 1L,
                    "lastMessagePreview" to "Group created",
                    "unreadCount" to 0L,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Exact-ID invite code lookup (never listable; only holders of the invite code/link can resolve it)
            batch.set(
                db.collection("invite_codes").document(inviteCode),
                mapOf(
                    "code" to inviteCode,
                    "groupId" to groupId,
                    "groupName" to cleanName,
                    "groupDescription" to description.trim().take(480),
                    "ownerId" to uid,
                    "enabled" to true,
                    "approvalRequired" to approvalRequired,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(groupId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, groupRef.path)
            Result.failure(e)
        }
    }

    suspend fun ensureInviteCodeSynced(group: SocialGroup): Result<Unit> {
        requireUserId()
        if (group.id.isBlank() || group.inviteCode.isBlank()) return Result.success(Unit)
        val codeRef = db.collection("invite_codes").document(group.inviteCode)
        return try {
            val snap = codeRef.get().await()
            if (!snap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "code" to group.inviteCode,
                    "groupId" to group.id,
                    "groupName" to group.name.ifBlank { "Private Group" }.take(100),
                    "groupDescription" to group.description.take(480),
                    "ownerId" to group.ownerId,
                    "enabled" to group.inviteEnabled,
                    "approvalRequired" to group.approvalRequired,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                group.inviteExpiresAt?.let { payload["expiresAt"] = it }
                codeRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, codeRef.path)
            Result.failure(e)
        }
    }

    suspend fun inviteUserToGroup(
        group: SocialGroup,
        targetProfile: PublicProfile,
        inviterProfile: UserProfile
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (targetProfile.userId.isBlank() || targetProfile.userId == uid) {
            return Result.failure(IllegalArgumentException("Select another user to invite."))
        }
        val memberRef = db.collection("groups").document(group.id).collection("members").document(targetProfile.userId)
        val inviteRef = db.collection("users").document(targetProfile.userId).collection("invitations").document(group.id)
        return try {
            val existingMember = memberRef.get().await()
            if (existingMember.exists() && existingMember.getString("status") == "ACTIVE") {
                return Result.failure(IllegalStateException("${targetProfile.displayName} is already a member."))
            }
            val inviterName = inviterProfile.displayName.ifBlank { "Group Admin" }.take(80)
            val batch = db.batch()
            batch.set(
                inviteRef,
                mapOf(
                    "groupId" to group.id,
                    "userId" to targetProfile.userId,
                    "groupName" to group.name.ifBlank { "Private Group" }.take(100),
                    "groupDescription" to group.description.take(480),
                    "category" to group.category.ifBlank { "Community" }.take(60),
                    "invitedByUserId" to uid,
                    "invitedByName" to inviterName,
                    "memberCount" to group.memberCount.coerceAtLeast(1L),
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val notifRef = db.collection("users").document(targetProfile.userId).collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "userId" to targetProfile.userId,
                    "groupId" to group.id,
                    "groupName" to group.name.take(100),
                    "type" to "INVITATION",
                    "title" to "Group Invitation",
                    "body" to "$inviterName invited you to join ${group.name}. Open Home to accept.",
                    "read" to false,
                    "urgent" to true,
                    "referenceId" to group.id,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, inviteRef.path)
            Result.failure(e)
        }
    }

    suspend fun acceptInvitation(invitation: GroupInvitation, profile: UserProfile): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val groupId = invitation.groupId
        if (groupId.isBlank()) return Result.failure(IllegalArgumentException("Invalid invitation"))
        val memberRef = db.collection("groups").document(groupId).collection("members").document(uid)
        val inviteRef = db.collection("users").document(uid).collection("invitations").document(groupId)
        return try {
            val existing = memberRef.get().await()
            if (existing.exists() && existing.getString("status") == "BLOCKED") {
                return Result.failure(IllegalStateException("You are blocked from joining this group."))
            }
            val batch = db.batch()
            if (!existing.exists() || existing.getString("status") != "ACTIVE") {
                batch.set(
                    memberRef,
                    mapOf(
                        "groupId" to groupId,
                        "userId" to uid,
                        "displayName" to profile.displayName.ifBlank { "Member" }.take(80),
                        "phoneMasked" to profile.publicContactNumber(),
                        "role" to "MEMBER",
                        "status" to "ACTIVE",
                        "muted" to false,
                        "joinedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("groups").document(groupId),
                    mapOf(
                        "memberCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                db.collection("users").document(uid).collection("memberships").document(groupId),
                mapOf(
                    "groupId" to groupId,
                    "userId" to uid,
                    "groupName" to invitation.groupName.ifBlank { "Group" }.take(100),
                    "groupDescription" to invitation.groupDescription.take(480),
                    "role" to "MEMBER",
                    "muted" to false,
                    "urgentOnly" to false,
                    "memberCount" to (invitation.memberCount + 1L),
                    "lastMessagePreview" to "Joined via invitation",
                    "unreadCount" to 0L,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.delete(inviteRef)
            batch.commit().await()
            Result.success(groupId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, memberRef.path)
            Result.failure(e)
        }
    }

    suspend fun declineInvitation(invitation: GroupInvitation): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val inviteRef = db.collection("users").document(uid).collection("invitations").document(invitation.groupId)
        return try {
            inviteRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, inviteRef.path)
            Result.failure(e)
        }
    }

    suspend fun joinGroupByInviteCode(codeInput: String, profile: UserProfile): Result<Pair<String, String>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanCode = QrCodeHelper.extractInviteCode(codeInput)
        if (cleanCode.length < 4) {
            return Result.failure(IllegalArgumentException("Enter a valid invite code, link, or QR code."))
        }
        return try {
            // Exact-ID get on /invite_codes/{code} — private groups are NEVER publicly listed!
            val codeSnap = db.collection("invite_codes").document(cleanCode).get().await()
            val record = codeSnap.toObject(InviteCodeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalArgumentException("No active private group found for invite code $cleanCode."))
            if (!record.enabled) {
                return Result.failure(IllegalStateException("Invite link is currently disabled by group admins."))
            }
            val exp = record.expiresAt
            if (exp != null && exp.toDate().time < System.currentTimeMillis()) {
                return Result.failure(IllegalStateException("This invite link has expired."))
            }

            val groupId = record.groupId
            val memberRef = db.collection("groups").document(groupId).collection("members").document(uid)
            val existing = memberRef.get().await()
            if (existing.exists()) {
                val status = existing.getString("status") ?: "ACTIVE"
                if (status == "BLOCKED") {
                    return Result.failure(IllegalStateException("You are blocked from joining this group."))
                }
                if (status == "ACTIVE") {
                    return Result.success(groupId to "ACTIVE")
                }
                if (status == "PENDING") {
                    return Result.success(groupId to "PENDING")
                }
            }

            val joinStatus = if (record.approvalRequired) "PENDING" else "ACTIVE"
            val batch = db.batch()
            batch.set(
                memberRef,
                mapOf(
                    "groupId" to groupId,
                    "userId" to uid,
                    "displayName" to profile.displayName.ifBlank { "Member" }.take(80),
                    "phoneMasked" to profile.publicContactNumber(),
                    "inviteCodeUsed" to cleanCode,
                    "role" to "MEMBER",
                    "status" to joinStatus,
                    "muted" to false,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (joinStatus == "ACTIVE") {
                batch.set(
                    db.collection("users").document(uid).collection("memberships").document(groupId),
                    mapOf(
                        "groupId" to groupId,
                        "userId" to uid,
                        "groupName" to record.groupName.ifBlank { "Group" }.take(100),
                        "groupDescription" to record.groupDescription.take(480),
                        "role" to "MEMBER",
                        "muted" to false,
                        "urgentOnly" to false,
                        "memberCount" to 1L,
                        "lastMessagePreview" to "Joined via invite code",
                        "unreadCount" to 0L,
                        "joinedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("groups").document(groupId),
                    mapOf(
                        "memberCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val notifRef = db.collection("users").document(record.ownerId).collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "userId" to record.ownerId,
                        "groupId" to groupId,
                        "groupName" to record.groupName.take(100),
                        "type" to "JOIN_REQUEST",
                        "title" to "New Join Request",
                        "body" to "${profile.displayName.ifBlank { "A user" }} requested to join ${record.groupName}.",
                        "read" to false,
                        "urgent" to false,
                        "referenceId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(groupId to joinStatus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "invite_codes/$cleanCode")
            Result.failure(e)
        }
    }

    fun observeGroup(groupId: String): Flow<SocialGroup?> = flow {
        val uid = requireUserId()
        val path = "groups/$groupId"
        emitAll(
            db.collection("groups").document(groupId)
                .snapshots()
                .map { it.toObject(SocialGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val root = extractFirestoreRootError(error) ?: throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyMemberRecord(groupId: String, userId: String): Flow<GroupMember?> = flow {
        val path = "groups/$groupId/members/$userId"
        emitAll(
            db.collection("groups").document(groupId)
                .collection("members").document(userId)
                .snapshots()
                .map { it.toObject(GroupMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val root = extractFirestoreRootError(error) ?: throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(root, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMembersByStatus(groupId: String, status: String, limitCount: Long = 50L): Flow<List<GroupMember>> = flow {
        val uid = requireUserId()
        val path = "groups/$groupId/members"
        emitAll(
            db.collection("groups").document(groupId)
                .collection("members")
                .whereEqualTo("groupId", groupId)
                .whereEqualTo("status", status)
                .limit(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GroupMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<GroupMember> { roleRank(it.role) }.thenBy { it.displayName.lowercase() })
                }
                .catch { error ->
                    val root = extractFirestoreRootError(error) ?: throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    private fun roleRank(role: String): Int = when (role) {
        "OWNER" -> 0
        "ADMIN" -> 1
        "MODERATOR" -> 2
        else -> 3
    }

    fun observeMessages(groupId: String, limitCount: Long = 80L): Flow<List<GroupMessage>> = flow {
        val uid = requireUserId()
        val path = "groups/$groupId/messages"
        emitAll(
            db.collection("groups").document(groupId)
                .collection("messages")
                .whereEqualTo("groupId", groupId)
                .limit(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GroupMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val root = extractFirestoreRootError(error) ?: throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendMessage(
        group: SocialGroup,
        senderProfile: UserProfile,
        senderRole: String,
        contentType: String,
        text: String,
        formattedStyle: String = "NORMAL",
        replyTo: GroupMessage? = null,
        forwardedFromGroup: String? = null,
        attachment: PreparedAttachment? = null,
        attachmentUrl: String? = null,
        pinned: Boolean = false,
        urgent: Boolean = false,
        scheduledFor: Timestamp? = null,
        onUploadProgress: (Float) -> Unit = {}
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanText = text.trim().take(7800)
        if (cleanText.isEmpty() && attachment == null && attachmentUrl.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Message cannot be empty."))
        }

        val groupRef = db.collection("groups").document(group.id)
        val msgRef = groupRef.collection("messages").document()
        val msgId = msgRef.id
        val senderName = senderProfile.displayName.ifBlank { "Member" }.take(80)
        val totalSnap = group.memberCount.coerceAtLeast(1L)

        return try {
            // Upload file chunks to Firestore BEFORE committing the message doc so receivers can open PDFs/Videos/Audio immediately
            var uploadedChunkCount = 0L
            if (attachment != null && attachment.localPath.isNotBlank()) {
                val localFile = File(attachment.localPath)
                if (localFile.exists() && localFile.length() in 1L..MediaStorageHelper.MAX_CLOUD_SYNC_BYTES) {
                    val chunks = MediaStorageHelper.readFileChunksBase64(localFile)
                    if (chunks.isNotEmpty()) {
                        val totalChunks = chunks.size
                        var uploaded = 0
                        // Commit in batches of 4 chunks so each batch stays comfortably below Firestore write size limits
                        chunks.chunked(4).forEachIndexed { batchIdx, chunkSlice ->
                            val chunkBatch = db.batch()
                            chunkSlice.forEachIndexed { offset, b64 ->
                                val chunkIndex = batchIdx * 4 + offset
                                val chunkDocRef = msgRef.collection("chunks").document(chunkIndex.toString())
                                chunkBatch.set(
                                    chunkDocRef,
                                    mapOf(
                                        "groupId" to group.id,
                                        "messageId" to msgId,
                                        "senderId" to uid,
                                        "chunkIndex" to chunkIndex.toLong(),
                                        "dataBase64" to b64,
                                        "createdAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                            chunkBatch.commit().await()
                            uploaded += chunkSlice.size
                            onUploadProgress(uploaded.toFloat() / totalChunks.toFloat())
                        }
                        uploadedChunkCount = totalChunks.toLong()
                    }
                }
            }

            val payload = mutableMapOf<String, Any?>(
                "groupId" to group.id,
                "senderId" to uid,
                "senderName" to senderName,
                "senderRole" to senderRole,
                "contentType" to contentType,
                "text" to cleanText,
                "formattedStyle" to formattedStyle,
                "replyToMessageId" to replyTo?.id?.takeIf { it.isNotBlank() },
                "replyToSenderName" to replyTo?.senderName?.takeIf { it.isNotBlank() }?.take(80),
                "replyToSnippet" to replyTo?.text?.takeIf { it.isNotBlank() }?.take(200),
                "forwardedFromGroup" to forwardedFromGroup?.takeIf { it.isNotBlank() }?.take(100),
                "attachmentName" to attachment?.fileName?.takeIf { it.isNotBlank() }?.take(250),
                "attachmentMimeType" to attachment?.mimeType?.takeIf { it.isNotBlank() }?.take(115),
                "attachmentSizeBytes" to attachment?.sizeBytes,
                "attachmentUrl" to attachmentUrl?.takeIf { it.isNotBlank() }?.take(1400),
                "attachmentLocalPath" to attachment?.localPath?.takeIf { it.isNotBlank() }?.take(480),
                "previewBase64" to attachment?.previewBase64?.takeIf { it.isNotBlank() }?.take(275000),
                "chunkCount" to uploadedChunkCount,
                "mediaDurationSec" to attachment?.durationSec,
                "pinned" to pinned,
                "urgent" to urgent,
                "scheduledFor" to scheduledFor,
                "deliveredCount" to 1L,
                "readCount" to 1L,
                "downloadCount" to 0L,
                "watchedCount" to 0L,
                "completedWatchCount" to 0L,
                "listenedCount" to 0L,
                "completedListenCount" to 0L,
                "totalMembersSnapshot" to totalSnap,
                "deleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val previewText = when {
                cleanText.isNotBlank() -> cleanText.take(240)
                attachment != null -> "[${contentType}] ${attachment.fileName}".take(240)
                else -> "[$contentType]"
            }

            val groupUpdates = mutableMapOf<String, Any>(
                "messageCount" to FieldValue.increment(1L),
                "lastMessageText" to previewText,
                "lastMessageSender" to senderName,
                "lastMessageType" to contentType,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (contentType == "ANNOUNCEMENT") {
                groupUpdates["announcementCount"] = FieldValue.increment(1L)
            }
            if (contentType == "DOCUMENT") {
                groupUpdates["documentCount"] = FieldValue.increment(1L)
            }
            if (contentType in listOf("IMAGE", "VIDEO", "AUDIO")) {
                groupUpdates["mediaCount"] = FieldValue.increment(1L)
            }
            if (pinned) {
                groupUpdates["pinnedMessageId"] = msgId
                groupUpdates["pinnedMessageText"] = previewText
            }

            val batch = db.batch()
            batch.set(msgRef, payload)
            batch.set(
                msgRef.collection("receipts").document(uid),
                mapOf(
                    "groupId" to group.id,
                    "messageId" to msgId,
                    "userId" to uid,
                    "userName" to senderName,
                    "status" to "READ",
                    "deliveredAt" to FieldValue.serverTimestamp(),
                    "readAt" to FieldValue.serverTimestamp(),
                    "downloaded" to false,
                    "progressPercent" to 100L,
                    "completed" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(groupRef, groupUpdates)
            batch.update(
                db.collection("users").document(uid).collection("memberships").document(group.id),
                mapOf(
                    "lastMessagePreview" to previewText.take(220),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(msgId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    /**
     * Resolves an attachment to a readable local File.
     * Checks local cache first; if not present on this device, downloads cloud chunks from Firestore
     * (or HTTP URL) and writes the reconstructed file into local cache.
     */
    suspend fun ensureAttachmentCached(
        context: Context,
        groupId: String,
        message: GroupMessage,
        onProgress: (Float) -> Unit = {}
    ): Result<File> {
        requireUserId()
        MediaStorageHelper.getCachedAttachmentFile(
            context = context,
            messageId = message.id,
            fileName = message.attachmentName,
            localPath = message.attachmentLocalPath,
            mimeType = message.attachmentMimeType,
            contentType = message.contentType
        )?.let { cached ->
            onProgress(1f)
            return Result.success(cached)
        }

        if (message.chunkCount > 0L) {
            return try {
                val total = message.chunkCount.toInt()
                val chunksRef = db.collection("groups").document(groupId)
                    .collection("messages").document(message.id)
                    .collection("chunks")
                val base64List = ArrayList<String>(total)
                for (i in 0 until total) {
                    val snap = chunksRef.document(i.toString()).get().await()
                    val data = snap.getString("dataBase64")
                        ?: return Result.failure(IllegalStateException("Missing cloud file chunk $i."))
                    base64List.add(data)
                    onProgress((i + 1).toFloat() / total.toFloat())
                }
                val file = MediaStorageHelper.writeChunksToCacheFile(
                    context = context,
                    messageId = message.id,
                    fileName = message.attachmentName,
                    mimeType = message.attachmentMimeType,
                    contentType = message.contentType,
                    base64Chunks = base64List
                )
                Result.success(file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, "groups/$groupId/messages/${message.id}/chunks")
                Result.failure(e)
            }
        }

        if (message.attachmentUrl.startsWith("http")) {
            return withContext(Dispatchers.IO) {
                try {
                    val outFile = MediaStorageHelper.getDeterministicCacheFile(
                        context = context,
                        messageId = message.id,
                        fileName = message.attachmentName,
                        mimeType = message.attachmentMimeType,
                        contentType = message.contentType
                    )
                    URL(message.attachmentUrl).openStream().use { input ->
                        outFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    onProgress(1f)
                    Result.success(outFile)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }

        return Result.failure(
            IllegalStateException("This file is only available on the sender's device or exceeded the 15 MB cloud sync limit. Please re-send it (up to 15 MB) for all members to open.")
        )
    }

    /**
     * Records a genuine read/view/download/watch/listen receipt without double-counting.
     * Respects user privacy settings (readReceiptsEnabled) for standard text reads.
     */
    suspend fun recordReceiptInteraction(
        groupId: String,
        messageId: String,
        userName: String,
        interaction: String, // DELIVERED, READ, VIEWED, DOWNLOADED, WATCHING, COMPLETED_WATCH, LISTENING, COMPLETED_LISTEN
        progressPercent: Int = 100,
        readReceiptsEnabled: Boolean = true
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!readReceiptsEnabled && interaction == "READ") {
            return Result.success(Unit)
        }
        val msgRef = db.collection("groups").document(groupId).collection("messages").document(messageId)
        val receiptRef = msgRef.collection("receipts").document(uid)

        return try {
            val existingSnap = receiptRef.get().await()
            val existing = existingSnap.toObject(MessageReceipt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            val counterIncrements = mutableMapOf<String, Any>()
            val receiptMap = mutableMapOf<String, Any>(
                "groupId" to groupId,
                "messageId" to messageId,
                "userId" to uid,
                "userName" to userName.ifBlank { "Member" }.take(80),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (existing == null) {
                receiptMap["deliveredAt"] = FieldValue.serverTimestamp()
                counterIncrements["deliveredCount"] = FieldValue.increment(1L)
                receiptMap["downloaded"] = false
                receiptMap["progressPercent"] = progressPercent.coerceIn(0, 100).toLong()
                receiptMap["completed"] = false
                receiptMap["status"] = "DELIVERED"
            }

            when (interaction) {
                "DELIVERED" -> {
                    if (existing != null) return Result.success(Unit)
                }
                "READ" -> {
                    val alreadyRead = existing?.readAt != null || existing?.status in listOf("READ", "VIEWED", "COMPLETED_WATCH", "COMPLETED_LISTEN")
                    if (alreadyRead) return Result.success(Unit)
                    receiptMap["status"] = "READ"
                    receiptMap["readAt"] = FieldValue.serverTimestamp()
                    receiptMap["progressPercent"] = 100L
                    receiptMap["completed"] = true
                    counterIncrements["readCount"] = FieldValue.increment(1L)
                }
                "VIEWED" -> {
                    val alreadyViewed = existing?.openedAt != null
                    if (alreadyViewed) return Result.success(Unit)
                    receiptMap["status"] = "VIEWED"
                    receiptMap["openedAt"] = FieldValue.serverTimestamp()
                    if (existing?.readAt == null) {
                        receiptMap["readAt"] = FieldValue.serverTimestamp()
                        counterIncrements["readCount"] = FieldValue.increment(1L)
                    }
                    receiptMap["progressPercent"] = 100L
                    receiptMap["completed"] = true
                }
                "DOWNLOADED" -> {
                    if (existing?.downloaded == true) return Result.success(Unit)
                    receiptMap["downloaded"] = true
                    receiptMap["downloadedAt"] = FieldValue.serverTimestamp()
                    if (existing == null) {
                        receiptMap["status"] = "DELIVERED"
                    }
                    counterIncrements["downloadCount"] = FieldValue.increment(1L)
                }
                "WATCHING" -> {
                    val alreadyWatching = existing?.status in listOf("WATCHING", "COMPLETED_WATCH")
                    if (!alreadyWatching) {
                        receiptMap["status"] = "WATCHING"
                        receiptMap["openedAt"] = FieldValue.serverTimestamp()
                        counterIncrements["watchedCount"] = FieldValue.increment(1L)
                    }
                    if (existing?.readAt == null) {
                        receiptMap["readAt"] = FieldValue.serverTimestamp()
                        counterIncrements["readCount"] = FieldValue.increment(1L)
                    }
                    receiptMap["progressPercent"] = maxOf(existing?.progressPercent ?: 0L, progressPercent.toLong()).coerceIn(0L, 100L)
                }
                "COMPLETED_WATCH" -> {
                    if (existing?.status == "COMPLETED_WATCH") return Result.success(Unit)
                    receiptMap["status"] = "COMPLETED_WATCH"
                    receiptMap["progressPercent"] = 100L
                    receiptMap["completed"] = true
                    if (existing?.status != "WATCHING") {
                        counterIncrements["watchedCount"] = FieldValue.increment(1L)
                    }
                    if (existing?.readAt == null) {
                        receiptMap["readAt"] = FieldValue.serverTimestamp()
                        counterIncrements["readCount"] = FieldValue.increment(1L)
                    }
                    counterIncrements["completedWatchCount"] = FieldValue.increment(1L)
                }
                "LISTENING" -> {
                    val alreadyListening = existing?.status in listOf("LISTENING", "COMPLETED_LISTEN")
                    if (!alreadyListening) {
                        receiptMap["status"] = "LISTENING"
                        receiptMap["openedAt"] = FieldValue.serverTimestamp()
                        counterIncrements["listenedCount"] = FieldValue.increment(1L)
                    }
                    if (existing?.readAt == null) {
                        receiptMap["readAt"] = FieldValue.serverTimestamp()
                        counterIncrements["readCount"] = FieldValue.increment(1L)
                    }
                    receiptMap["progressPercent"] = maxOf(existing?.progressPercent ?: 0L, progressPercent.toLong()).coerceIn(0L, 100L)
                }
                "COMPLETED_LISTEN" -> {
                    if (existing?.status == "COMPLETED_LISTEN") return Result.success(Unit)
                    receiptMap["status"] = "COMPLETED_LISTEN"
                    receiptMap["progressPercent"] = 100L
                    receiptMap["completed"] = true
                    if (existing?.status != "LISTENING") {
                        counterIncrements["listenedCount"] = FieldValue.increment(1L)
                    }
                    if (existing?.readAt == null) {
                        receiptMap["readAt"] = FieldValue.serverTimestamp()
                        counterIncrements["readCount"] = FieldValue.increment(1L)
                    }
                    counterIncrements["completedListenCount"] = FieldValue.increment(1L)
                }
            }

            val batch = db.batch()
            if (existing == null) {
                batch.set(receiptRef, receiptMap)
            } else {
                val updateOnly = receiptMap.filterKeys { it !in setOf("groupId", "messageId", "userId") }
                batch.update(receiptRef, updateOnly)
            }
            if (counterIncrements.isNotEmpty()) {
                counterIncrements["updatedAt"] = FieldValue.serverTimestamp()
                batch.update(msgRef, counterIncrements)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, receiptRef.path)
            Result.failure(e)
        }
    }

    /**
     * Fetches which of the given group message IDs the specified user has already read,
     * by checking the per-user receipt document at groups/{groupId}/messages/{messageId}/receipts/{userId}.
     * Maintains strictly separate read/unread status per user without requiring collectionGroup indexes.
     */
    suspend fun fetchUserReadMessageIds(
        groupId: String,
        messageIds: List<String>,
        userId: String
    ): Set<String> {
        val activeUid = auth.currentUser?.uid ?: return emptySet()
        if (userId.isBlank() || activeUid != userId || messageIds.isEmpty()) return emptySet()
        val messagesCol = db.collection("groups").document(groupId).collection("messages")
        val readIds = mutableSetOf<String>()

        // Process in bounded parallel batches for fast UI hydration without saturating connections
        for (chunk in messageIds.distinct().chunked(15)) {
            val chunkResults = coroutineScope {
                chunk.map { msgId ->
                    async {
                        try {
                            val snap = messagesCol.document(msgId)
                                .collection("receipts")
                                .document(userId)
                                .get()
                                .await()
                            val receipt = snap.toObject(
                                MessageReceipt::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                            if (GroupMessageCategoryHelper.isReceiptConsideredRead(receipt)) msgId else null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }
                    }
                }.awaitAll().filterNotNull()
            }
            readIds.addAll(chunkResults)
        }
        return readIds
    }

    fun observeMessageReceipts(groupId: String, messageId: String, limitCount: Long = 50L): Flow<List<MessageReceipt>> = flow {
        val uid = requireUserId()
        val path = "groups/$groupId/messages/$messageId/receipts"
        emitAll(
            db.collection("groups").document(groupId)
                .collection("messages").document(messageId)
                .collection("receipts")
                .whereEqualTo("groupId", groupId)
                .whereEqualTo("messageId", messageId)
                .limit(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MessageReceipt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.readAt?.seconds ?: it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val root = extractFirestoreRootError(error) ?: throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendUnreadAnnouncementReminders(
        groupId: String,
        groupName: String,
        message: GroupMessage,
        unreadMembers: List<GroupMember>
    ): Result<Int> {
        requireUserId()
        // Batch cap per client action to prevent synchronous flood on 20k-member groups
        val batchTargets = unreadMembers.take(50)
        if (batchTargets.isEmpty()) return Result.success(0)
        return try {
            val batch = db.batch()
            batchTargets.forEach { member ->
                val notifRef = db.collection("users").document(member.userId)
                    .collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "userId" to member.userId,
                        "groupId" to groupId,
                        "groupName" to groupName.take(100),
                        "type" to "REMINDER",
                        "title" to "Reminder: Unread Announcement",
                        "body" to "${message.senderName}: ${message.text.take(200)}",
                        "read" to false,
                        "urgent" to true,
                        "referenceId" to message.id,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(batchTargets.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/*/notifications")
            Result.failure(e)
        }
    }

    suspend fun approveMemberRequest(group: SocialGroup, member: GroupMember): Result<Unit> {
        requireUserId()
        val memberRef = db.collection("groups").document(group.id).collection("members").document(member.userId)
        return try {
            val batch = db.batch()
            batch.update(
                memberRef,
                mapOf("status" to "ACTIVE", "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                db.collection("groups").document(group.id),
                mapOf(
                    "memberCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("users").document(member.userId).collection("memberships").document(group.id),
                mapOf(
                    "groupId" to group.id,
                    "userId" to member.userId,
                    "groupName" to group.name.take(100),
                    "groupDescription" to group.description.take(480),
                    "role" to "MEMBER",
                    "muted" to false,
                    "urgentOnly" to false,
                    "memberCount" to (group.memberCount + 1L),
                    "lastMessagePreview" to "Your join request was approved!",
                    "unreadCount" to 0L,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, memberRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateMemberRoleOrStatus(
        groupId: String,
        targetUserId: String,
        newRole: String,
        newStatus: String
    ): Result<Unit> {
        requireUserId()
        val memberRef = db.collection("groups").document(groupId).collection("members").document(targetUserId)
        return try {
            val batch = db.batch()
            batch.update(
                memberRef,
                mapOf(
                    "role" to newRole,
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (newStatus in listOf("REMOVED", "BLOCKED")) {
                batch.update(
                    db.collection("groups").document(groupId),
                    mapOf(
                        "memberCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.delete(
                    db.collection("users").document(targetUserId).collection("memberships").document(groupId)
                )
            } else {
                batch.update(
                    db.collection("users").document(targetUserId).collection("memberships").document(groupId),
                    mapOf(
                        "role" to newRole,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, memberRef.path)
            Result.failure(e)
        }
    }

    suspend fun addMemberFromDirectory(group: SocialGroup, profile: PublicProfile): Result<Unit> {
        requireUserId()
        val memberRef = db.collection("groups").document(group.id).collection("members").document(profile.userId)
        return try {
            val existing = memberRef.get().await()
            if (existing.exists() && existing.getString("status") == "ACTIVE") {
                return Result.failure(IllegalStateException("${profile.displayName} is already in this group."))
            }
            val batch = db.batch()
            batch.set(
                memberRef,
                mapOf(
                    "groupId" to group.id,
                    "userId" to profile.userId,
                    "displayName" to profile.displayName.take(80),
                    "phoneMasked" to profile.phoneMasked,
                    "role" to "MEMBER",
                    "status" to "ACTIVE",
                    "muted" to false,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("users").document(profile.userId).collection("memberships").document(group.id),
                mapOf(
                    "groupId" to group.id,
                    "userId" to profile.userId,
                    "groupName" to group.name.take(100),
                    "groupDescription" to group.description.take(480),
                    "role" to "MEMBER",
                    "muted" to false,
                    "urgentOnly" to false,
                    "memberCount" to (group.memberCount + 1L),
                    "lastMessagePreview" to "Added to ${group.name}",
                    "unreadCount" to 0L,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("groups").document(group.id),
                mapOf(
                    "memberCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, memberRef.path)
            Result.failure(e)
        }
    }

    suspend fun getGroupById(groupId: String): Result<SocialGroup?> {
        requireUserId()
        val path = "groups/$groupId"
        return try {
            val snap = db.collection("groups").document(groupId).get().await()
            Result.success(snap.toObject(SocialGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    /**
     * Opens an existing 1-on-1 private chat between the current user and a Chatmi contact,
     * or creates a deterministic private 2-member chat thread compliant with zero-trust rules.
     */
    suspend fun startOrOpenDirectChat(
        target: PublicProfile,
        currentUser: UserProfile
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (target.userId.isBlank() || target.userId == uid) {
            return Result.failure(IllegalArgumentException("Select another member to start a chat."))
        }
        val sorted = listOf(uid, target.userId).sorted()
        val chatId = "dm_${sorted[0]}_${sorted[1]}"
        val myMembershipRef = db.collection("users").document(uid).collection("memberships").document(chatId)
        val groupRef = db.collection("groups").document(chatId)

        return try {
            // 1. If membership already exists, jump straight into the existing chat!
            val existingMembership = myMembershipRef.get().await()
            if (existingMembership.exists()) {
                return Result.success(chatId)
            }

            val myName = currentUser.displayName.trim().ifBlank { "Member" }.take(80)
            val peerName = target.displayName.trim().ifBlank { "Member" }.take(80)
            val chatTitle = "$myName & $peerName".take(100).let { if (it.length < 2) "Direct Chat" else it }

            // 2. Batch 1: Create private 1-on-1 chat group + self as OWNER (establishes isGroupAdmin)
            val batch1 = db.batch()
            batch1.set(
                groupRef,
                mapOf(
                    "name" to chatTitle,
                    "description" to "Private 1-on-1 chat",
                    "rulesText" to "Private direct conversation.",
                    "category" to "Direct Chat",
                    "iconUrl" to "",
                    "ownerId" to uid,
                    "ownerName" to myName,
                    "inviteCode" to generateInviteCode(),
                    "inviteEnabled" to false,
                    "approvalRequired" to true,
                    "postingMode" to "ALL_MEMBERS",
                    "allowReplies" to true,
                    "allowDownloads" to true,
                    "memberCount" to 1L,
                    "maxMembers" to 2L,
                    "messageCount" to 0L,
                    "announcementCount" to 0L,
                    "documentCount" to 0L,
                    "mediaCount" to 0L,
                    "discoverable" to false,
                    "status" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch1.set(
                groupRef.collection("members").document(uid),
                mapOf(
                    "groupId" to chatId,
                    "userId" to uid,
                    "displayName" to myName,
                    "phoneMasked" to currentUser.publicContactNumber(),
                    "role" to "OWNER",
                    "status" to "ACTIVE",
                    "muted" to false,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch1.set(
                myMembershipRef,
                mapOf(
                    "groupId" to chatId,
                    "userId" to uid,
                    "groupName" to peerName.take(100),
                    "groupDescription" to target.phoneMasked.ifBlank { "Direct Chat" }.take(480),
                    "role" to "OWNER",
                    "muted" to false,
                    "urgentOnly" to false,
                    "memberCount" to 2L,
                    "lastMessagePreview" to "Tap to start chatting",
                    "unreadCount" to 0L,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch1.commit().await()

            // 3. Batch 2: Add peer as ACTIVE member + create peer membership + notify peer
            val batch2 = db.batch()
            batch2.set(
                groupRef.collection("members").document(target.userId),
                mapOf(
                    "groupId" to chatId,
                    "userId" to target.userId,
                    "displayName" to peerName,
                    "phoneMasked" to target.phoneMasked,
                    "role" to "MEMBER",
                    "status" to "ACTIVE",
                    "muted" to false,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch2.set(
                db.collection("users").document(target.userId).collection("memberships").document(chatId),
                mapOf(
                    "groupId" to chatId,
                    "userId" to target.userId,
                    "groupName" to myName.take(100),
                    "groupDescription" to currentUser.publicContactNumber().ifBlank { "Direct Chat" }.take(480),
                    "role" to "MEMBER",
                    "muted" to false,
                    "urgentOnly" to false,
                    "memberCount" to 2L,
                    "lastMessagePreview" to "$myName started a chat",
                    "unreadCount" to 1L,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch2.update(
                groupRef,
                mapOf(
                    "memberCount" to 2L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val notifRef = db.collection("users").document(target.userId)
                .collection("notifications").document()
            batch2.set(
                notifRef,
                mapOf(
                    "userId" to target.userId,
                    "groupId" to chatId,
                    "groupName" to myName.take(100),
                    "type" to "MESSAGE",
                    "title" to "New chat from $myName".take(120),
                    "body" to "$myName started a direct chat with you on Chatmi.".take(580),
                    "read" to false,
                    "urgent" to false,
                    "referenceId" to chatId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch2.commit().await()
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, groupRef.path)
            Result.failure(e)
        }
    }

    data class BulkSingleSendOutcome(
        val status: BulkDeliveryStatus,
        val chatId: String? = null,
        val messageId: String? = null,
        val errorReason: String? = null
    )

    /**
     * Sends a single private 1-on-1 message to one recipient as part of a Bulk Message campaign.
     * Enforces authentication, active account status, two-way block checks, and existing Firestore rules.
     */
    suspend fun sendDirectBulkMessageToRecipient(
        target: PublicProfile,
        currentUser: UserProfile,
        rawText: String
    ): BulkSingleSendOutcome {
        val uid = auth.currentUser?.uid
            ?: return BulkSingleSendOutcome(BulkDeliveryStatus.FAILED, errorReason = "Sign in required")
        if (!currentUser.accountStatus.equals("ACTIVE", ignoreCase = true)) {
            return BulkSingleSendOutcome(BulkDeliveryStatus.FAILED, errorReason = "Account is not active")
        }
        if (target.userId.isBlank() || target.userId == uid) {
            return BulkSingleSendOutcome(BulkDeliveryStatus.FAILED, errorReason = "Invalid recipient")
        }
        if (target.userId in currentUser.blockedUserIds) {
            return BulkSingleSendOutcome(BulkDeliveryStatus.FAILED, errorReason = "User is blocked")
        }
        if (!target.accountStatus.equals("ACTIVE", ignoreCase = true)) {
            return BulkSingleSendOutcome(BulkDeliveryStatus.FAILED, errorReason = "Recipient account inactive")
        }
        val cleanText = rawText.trim().take(BulkMessagePolicy.MAX_MESSAGE_LENGTH)
        if (cleanText.isEmpty()) {
            return BulkSingleSendOutcome(BulkDeliveryStatus.FAILED, errorReason = "Message cannot be empty")
        }

        // 1. Open or create deterministic private 1-on-1 chat (dm_<uidA>_<uidB>)
        val chatIdRes = startOrOpenDirectChat(target, currentUser)
        val chatId = chatIdRes.getOrElse { err ->
            return BulkSingleSendOutcome(
                status = BulkDeliveryStatus.FAILED,
                errorReason = err.localizedMessage ?: "Unable to open private chat"
            )
        }

        return try {
            val groupRef = db.collection("groups").document(chatId)
            val groupSnap = groupRef.get().await()
            val dmGroup = groupSnap.toObject(SocialGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: SocialGroup(
                    id = chatId,
                    name = target.displayName.ifBlank { "Direct Chat" }.take(100),
                    memberCount = 2L,
                    postingMode = "ALL_MEMBERS",
                    status = "ACTIVE"
                )
            if (!dmGroup.status.equals("ACTIVE", ignoreCase = true)) {
                return BulkSingleSendOutcome(
                    status = BulkDeliveryStatus.FAILED,
                    chatId = chatId,
                    errorReason = "Private chat is archived or inactive"
                )
            }

            // 2. Verify sender & recipient membership status (respects chat-level blocking)
            val myMemberSnap = groupRef.collection("members").document(uid).get().await()
            val myStatus = myMemberSnap.getString("status") ?: "ACTIVE"
            if (myStatus.equals("BLOCKED", ignoreCase = true)) {
                return BulkSingleSendOutcome(
                    status = BulkDeliveryStatus.FAILED,
                    chatId = chatId,
                    errorReason = "Blocked by recipient"
                )
            }
            val senderRole = myMemberSnap.getString("role")
                ?.takeIf { it in listOf("OWNER", "ADMIN", "MODERATOR", "MEMBER") }
                ?: if (dmGroup.ownerId == uid) "OWNER" else "MEMBER"

            val peerMemberSnap = groupRef.collection("members").document(target.userId).get().await()
            val peerStatus = peerMemberSnap.getString("status")
            if (peerStatus != null && peerStatus.equals("BLOCKED", ignoreCase = true)) {
                return BulkSingleSendOutcome(
                    status = BulkDeliveryStatus.FAILED,
                    chatId = chatId,
                    errorReason = "Recipient is blocked in this chat"
                )
            }

            // 3. Send message into the recipient's private 1-on-1 chat using the existing sendMessage pipeline
            val sendRes = sendMessage(
                group = dmGroup,
                senderProfile = currentUser,
                senderRole = senderRole,
                contentType = "TEXT",
                text = cleanText
            )
            val msgId = sendRes.getOrElse { err ->
                return BulkSingleSendOutcome(
                    status = BulkDeliveryStatus.FAILED,
                    chatId = chatId,
                    errorReason = err.localizedMessage ?: "Failed to send message"
                )
            }

            // 4. Deliver real-time notification (and peer preview if owner) to confirm recipient delivery
            var deliveredConfirmed = false
            try {
                val senderName = currentUser.displayName.trim().ifBlank { "Member" }.take(80)
                val notifBatch = db.batch()
                val notifRef = db.collection("users").document(target.userId)
                    .collection("notifications").document()
                notifBatch.set(
                    notifRef,
                    mapOf(
                        "userId" to target.userId,
                        "groupId" to chatId,
                        "groupName" to senderName.take(100),
                        "type" to "MESSAGE",
                        "title" to "Message from $senderName".take(120),
                        "body" to cleanText.take(580),
                        "read" to false,
                        "urgent" to false,
                        "referenceId" to msgId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (senderRole == "OWNER" || senderRole == "ADMIN") {
                    notifBatch.update(
                        db.collection("users").document(target.userId)
                            .collection("memberships").document(chatId),
                        mapOf(
                            "lastMessagePreview" to cleanText.take(220),
                            "unreadCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                notifBatch.commit().await()
                deliveredConfirmed = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Message is already committed in the recipient's private chat; keep status as SENT
                deliveredConfirmed = false
            }

            BulkSingleSendOutcome(
                status = if (deliveredConfirmed) BulkDeliveryStatus.DELIVERED else BulkDeliveryStatus.SENT,
                chatId = chatId,
                messageId = msgId
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "groups/$chatId/messages")
            BulkSingleSendOutcome(
                status = BulkDeliveryStatus.FAILED,
                chatId = chatId,
                errorReason = e.localizedMessage ?: "Delivery failed"
            )
        }
    }

    suspend fun updateGroupSettings(
        group: SocialGroup,
        name: String,
        description: String,
        rulesText: String,
        postingMode: String,
        approvalRequired: Boolean,
        allowReplies: Boolean,
        allowDownloads: Boolean,
        inviteEnabled: Boolean,
        regenerateInviteCode: Boolean = false
    ): Result<Unit> {
        requireUserId()
        val groupId = group.id
        val path = "groups/$groupId"
        return try {
            val cleanName = name.trim().take(100)
            val cleanDesc = description.trim().take(1000)
            val newCode = if (regenerateInviteCode) generateInviteCode() else group.inviteCode
            val updates = mutableMapOf<String, Any>(
                "name" to cleanName,
                "description" to cleanDesc,
                "rulesText" to rulesText.trim().take(2000),
                "postingMode" to postingMode,
                "approvalRequired" to approvalRequired,
                "allowReplies" to allowReplies,
                "allowDownloads" to allowDownloads,
                "inviteEnabled" to inviteEnabled,
                "discoverable" to false,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (regenerateInviteCode) {
                updates["inviteCode"] = newCode
            }
            val batch = db.batch()
            batch.update(db.collection("groups").document(groupId), updates)
            if (regenerateInviteCode && group.inviteCode.isNotBlank() && group.inviteCode != newCode) {
                batch.delete(db.collection("invite_codes").document(group.inviteCode))
            }
            if (newCode.isNotBlank()) {
                val codePayload = mutableMapOf<String, Any>(
                    "code" to newCode,
                    "groupId" to groupId,
                    "groupName" to cleanName.ifBlank { group.name }.take(100),
                    "groupDescription" to cleanDesc.take(480),
                    "ownerId" to group.ownerId,
                    "enabled" to inviteEnabled,
                    "approvalRequired" to approvalRequired,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                group.inviteExpiresAt?.let { codePayload["expiresAt"] = it }
                batch.set(db.collection("invite_codes").document(newCode), codePayload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setGroupChatOpen(groupId: String, isOpen: Boolean): Result<Unit> {
        requireUserId()
        val path = "groups/$groupId"
        val targetMode = if (isOpen) "ALL_MEMBERS" else "ADMINS_ONLY"
        return try {
            db.collection("groups").document(groupId).update(
                mapOf(
                    "postingMode" to targetMode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleGroupMute(groupId: String, muted: Boolean, urgentOnly: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid).collection("memberships").document(groupId),
                mapOf(
                    "muted" to muted,
                    "urgentOnly" to urgentOnly,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("groups").document(groupId).collection("members").document(uid),
                mapOf(
                    "muted" to muted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/memberships/$groupId")
            Result.failure(e)
        }
    }

    suspend fun pinMessage(groupId: String, message: GroupMessage, pin: Boolean): Result<Unit> {
        requireUserId()
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("groups").document(groupId).collection("messages").document(message.id),
                mapOf("pinned" to pin, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                db.collection("groups").document(groupId),
                mapOf(
                    "pinnedMessageId" to if (pin) message.id else "",
                    "pinnedMessageText" to if (pin) message.text.take(260) else "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun softDeleteMessage(groupId: String, messageId: String): Result<Unit> {
        requireUserId()
        val path = "groups/$groupId/messages/$messageId"
        return try {
            db.collection("groups").document(groupId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "deleted" to true,
                        "text" to "This message was removed.",
                        "pinned" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveGroup(groupId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val batch = db.batch()
            batch.delete(db.collection("groups").document(groupId).collection("members").document(uid))
            batch.delete(db.collection("users").document(uid).collection("memberships").document(groupId))
            batch.update(
                db.collection("groups").document(groupId),
                mapOf("memberCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "groups/$groupId/members/$uid")
            Result.failure(e)
        }
    }

    suspend fun deleteGroup(groupId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val batch = db.batch()
            batch.delete(db.collection("groups").document(groupId))
            batch.delete(db.collection("users").document(uid).collection("memberships").document(groupId))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "groups/$groupId")
            Result.failure(e)
        }
    }
}
