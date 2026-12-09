package com.example.data

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.R
import com.example.auth.PendingSignUpHolder
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ChatmiRepository(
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

    suspend fun ensureUserBootstrap(firebaseUser: FirebaseUser): Result<Unit> {
        val uid = firebaseUser.uid
        val path = "users/$uid"
        return try {
            val userDocRef = db.collection("users").document(uid)
            val existingUser = userDocRef.get().await()
            val pendingSignUp = PendingSignUpHolder.consume()
            val email = firebaseUser.email.orEmpty()
            val isBootstrapAdmin = email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
            val initialRole = if (isBootstrapAdmin) "SUPER_ADMIN" else "MEMBER"
            val preferredName = pendingSignUp?.displayName?.trim()?.takeIf { it.isNotBlank() }
            val displayName = (preferredName
                ?: firebaseUser.displayName?.takeIf { it.isNotBlank() }
                ?: email.substringBefore("@").ifBlank { "Chatmi Member" }).take(80)
            val countryCode = pendingSignUp?.countryCode?.trim()?.takeIf { it.isNotBlank() }?.take(8) ?: "+91"
            val phoneNumber = pendingSignUp?.phoneNumber?.filter { it.isDigit() }?.take(15).orEmpty()
            val aboutText = pendingSignUp?.about?.trim()?.takeIf { it.isNotBlank() }?.take(300)
                ?: "Hey there! I am using Chatmi."
            val initialLanguage = if (pendingSignUp?.language == "hi") "hi" else "en"
            val maskedPhone = if (phoneNumber.length >= 4) "$countryCode $phoneNumber".take(32) else ""
            val photoUrl = firebaseUser.photoUrl?.toString().orEmpty().take(900)

            val batch = db.batch()
            if (!existingUser.exists()) {
                val userPayload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "countryCode" to countryCode,
                    "phoneNumber" to phoneNumber,
                    "about" to aboutText,
                    "photoUrl" to photoUrl,
                    "role" to initialRole,
                    "accountStatus" to "ACTIVE",
                    "language" to initialLanguage,
                    "themeMode" to "SYSTEM",
                    "readReceiptsEnabled" to true,
                    "showPhoneToMembers" to true,
                    "blockedUserIds" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(userDocRef, userPayload)
            } else if (pendingSignUp != null) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to displayName,
                    "countryCode" to countryCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (phoneNumber.isNotEmpty()) {
                    updates["phoneNumber"] = phoneNumber
                }
                if (pendingSignUp.about.isNotBlank()) {
                    updates["about"] = aboutText
                }
                batch.update(userDocRef, updates)
            }

            val publicDocRef = db.collection("public_profiles").document(uid)
            val existingPublic = publicDocRef.get().await()
            if (!existingPublic.exists()) {
                val publicPayload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "about" to aboutText,
                    "photoUrl" to photoUrl,
                    "phoneMasked" to maskedPhone,
                    "role" to initialRole,
                    "accountStatus" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(publicDocRef, publicPayload)
            } else if (pendingSignUp != null) {
                val pubUpdates = mutableMapOf<String, Any>(
                    "displayName" to displayName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (maskedPhone.isNotEmpty()) {
                    pubUpdates["phoneMasked"] = maskedPhone
                }
                if (pendingSignUp.about.isNotBlank()) {
                    pubUpdates["about"] = aboutText
                }
                batch.update(publicDocRef, pubUpdates)
            }

            val settingsDocRef = db.collection("users").document(uid)
                .collection("settings").document("preferences")
            if (!settingsDocRef.get().await().exists()) {
                val settingsPayload = mapOf(
                    "userId" to uid,
                    "notificationsEnabled" to true,
                    "quietHoursEnabled" to false,
                    "quietStartHour" to 22L,
                    "quietEndHour" to 7L,
                    "importantAnnouncementsOnly" to false,
                    "readReceiptsEnabled" to true,
                    "autoDownloadMedia" to false,
                    "compressMediaOnUpload" to true,
                    "language" to initialLanguage,
                    "themeMode" to "SYSTEM",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(settingsDocRef, settingsPayload)
            }

            if (isBootstrapAdmin) {
                val configRef = db.collection("platform_config").document("settings")
                if (!configRef.get().await().exists()) {
                    batch.set(
                        configRef,
                        mapOf(
                            "maxFileSizeMb" to 50L,
                            "maxGroupMembers" to 20000L,
                            "notificationBatchWindowSec" to 30L,
                            "allowPublicGroupCreation" to true,
                            "updatedBy" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            val installDocRef = db.collection("app_installs").document(uid)
            val existingInstall = installDocRef.get().await()
            val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(90)
            val currentVerCode = BuildConfig.VERSION_CODE.toLong().coerceAtLeast(1L)
            val currentVerName = BuildConfig.VERSION_NAME.ifBlank { "1.0" }.take(32)
            if (!existingInstall.exists()) {
                batch.set(
                    installDocRef,
                    mapOf(
                        "userId" to uid,
                        "displayName" to displayName,
                        "appVersionCode" to currentVerCode,
                        "appVersionName" to currentVerName,
                        "deviceModel" to deviceLabel,
                        "downloadCount" to 1L,
                        "installedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val recordedVer = existingInstall.getLong("appVersionCode") ?: 0L
                val existingCount = (existingInstall.getLong("downloadCount") ?: 1L).coerceAtLeast(1L)
                if (recordedVer != currentVerCode) {
                    batch.update(
                        installDocRef,
                        mapOf(
                            "displayName" to displayName,
                            "appVersionCode" to currentVerCode,
                            "appVersionName" to currentVerName,
                            "deviceModel" to deviceLabel,
                            "downloadCount" to (existingCount + 1L).coerceAtMost(10000L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val root = extractFirestoreRootError(error) ?: throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(root, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserSettings(userId: String): Flow<UserSettings> = flow {
        val path = "users/$userId/settings/preferences"
        emitAll(
            db.collection("users").document(userId)
                .collection("settings").document("preferences")
                .snapshots()
                .map {
                    it.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: UserSettings(userId = userId)
                }
                .catch { error ->
                    val root = extractFirestoreRootError(error) ?: throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(root, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMemberships(userId: String): Flow<List<UserMembership>> = flow {
        val path = "users/$userId/memberships"
        emitAll(
            db.collection("users").document(userId)
                .collection("memberships")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserMembership::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.joinedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val root = extractFirestoreRootError(error) ?: throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeNotifications(userId: String): Flow<List<UserNotification>> = flow {
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId)
                .collection("notifications")
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val root = extractFirestoreRootError(error) ?: throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeInvitations(userId: String): Flow<List<GroupInvitation>> = flow {
        val path = "users/$userId/invitations"
        emitAll(
            db.collection("users").document(userId)
                .collection("invitations")
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GroupInvitation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "PENDING" }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val root = extractFirestoreRootError(error) ?: throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePlatformConfig(): Flow<PlatformConfig> = flow {
        val uid = requireUserId()
        val path = "platform_config/settings"
        emitAll(
            db.collection("platform_config").document("settings")
                .snapshots()
                .map { snap ->
                    snap.toObject(PlatformConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: PlatformConfig()
                }
                .catch { error ->
                    val root = extractFirestoreRootError(error) ?: throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePublicDirectory(): Flow<List<PublicProfile>> = flow {
        val uid = requireUserId()
        val path = "public_profiles"
        emitAll(
            db.collection("public_profiles")
                .whereEqualTo("accountStatus", "ACTIVE")
                .limit(500)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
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

    fun observeMyReports(userId: String): Flow<List<ContentReport>> = flow {
        val path = "reports"
        emitAll(
            db.collection("reports")
                .whereEqualTo("reporterId", userId)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ContentReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val root = extractFirestoreRootError(error) ?: throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllReportsAdmin(): Flow<List<ContentReport>> = flow {
        val uid = requireUserId()
        val path = "reports"
        emitAll(
            db.collection("reports")
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ContentReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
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

    fun observeAllUsersAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .limit(200)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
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

    fun observeAllAppInstallsAdmin(): Flow<List<AppInstallRecord>> = flow {
        val uid = requireUserId()
        val path = "app_installs"
        emitAll(
            db.collection("app_installs")
                .limit(500)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppInstallRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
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

    suspend fun recordUpdateDownload(displayName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "app_installs/$uid"
        return try {
            val ref = db.collection("app_installs").document(uid)
            val snap = ref.get().await()
            val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(90)
            val currentVerCode = BuildConfig.VERSION_CODE.toLong().coerceAtLeast(1L)
            val currentVerName = BuildConfig.VERSION_NAME.ifBlank { "1.0" }.take(32)
            val safeName = displayName.trim().ifBlank { "Chatmi Member" }.take(80)
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "appVersionCode" to currentVerCode,
                        "appVersionName" to currentVerName,
                        "deviceModel" to deviceLabel,
                        "downloadCount" to 1L,
                        "installedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val existingCount = (snap.getLong("downloadCount") ?: 1L).coerceAtLeast(1L)
                ref.update(
                    mapOf(
                        "displayName" to safeName,
                        "deviceModel" to deviceLabel,
                        "downloadCount" to (existingCount + 1L).coerceAtMost(10000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeAllGroupsAdmin(): Flow<List<SocialGroup>> = flow {
        val uid = requireUserId()
        val path = "groups"
        emitAll(
            db.collection("groups")
                .limit(200)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SocialGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.memberCount }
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

    suspend fun updateProfile(
        displayName: String,
        countryCode: String,
        phoneNumber: String,
        about: String,
        photoUrl: String,
        showPhoneToMembers: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanName = displayName.trim().take(80)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Name cannot be empty"))
        val cleanCode = countryCode.trim().ifBlank { "+91" }.take(8)
        val cleanPhone = phoneNumber.filter { it.isDigit() }.take(15)
        val cleanAbout = about.trim().take(300)
        val cleanPhoto = photoUrl.trim().take(115000)
        val publicContact = if (showPhoneToMembers && cleanPhone.length >= 4) {
            "$cleanCode $cleanPhone"
        } else ""

        return try {
            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "displayName" to cleanName,
                    "countryCode" to cleanCode,
                    "phoneNumber" to cleanPhone,
                    "about" to cleanAbout,
                    "photoUrl" to cleanPhoto,
                    "showPhoneToMembers" to showPhoneToMembers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("public_profiles").document(uid),
                mapOf(
                    "displayName" to cleanName,
                    "about" to cleanAbout,
                    "photoUrl" to cleanPhoto,
                    "phoneMasked" to publicContact,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            // Best-effort sync of displayName & contact number to the user's joined group member records
            runCatching {
                val memberships = db.collection("users").document(uid)
                    .collection("memberships").limit(50).get().await()
                memberships.documents.forEach { doc ->
                    val groupId = doc.getString("groupId") ?: doc.id
                    if (groupId.isNotBlank()) {
                        runCatching {
                            db.collection("groups").document(groupId)
                                .collection("members").document(uid)
                                .update(
                                    mapOf(
                                        "displayName" to cleanName,
                                        "phoneMasked" to publicContact,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                        }
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateProfilePhoto(photoUrl: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanPhoto = photoUrl.trim().take(115000)
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "photoUrl" to cleanPhoto,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("public_profiles").document(uid),
                mapOf(
                    "photoUrl" to cleanPhoto,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateSettings(settings: UserSettings): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/settings/preferences"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "notificationsEnabled" to settings.notificationsEnabled,
                "quietHoursEnabled" to settings.quietHoursEnabled,
                "quietStartHour" to settings.quietStartHour.coerceIn(0L, 23L),
                "quietEndHour" to settings.quietEndHour.coerceIn(0L, 23L),
                "importantAnnouncementsOnly" to settings.importantAnnouncementsOnly,
                "readReceiptsEnabled" to settings.readReceiptsEnabled,
                "autoDownloadMedia" to settings.autoDownloadMedia,
                "compressMediaOnUpload" to settings.compressMediaOnUpload,
                "language" to if (settings.language == "hi") "hi" else "en",
                "themeMode" to if (settings.themeMode in listOf("SYSTEM", "LIGHT", "DARK")) settings.themeMode else "SYSTEM",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.set(db.collection("users").document(uid).collection("settings").document("preferences"), payload)
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "language" to payload["language"]!!,
                    "themeMode" to payload["themeMode"]!!,
                    "readReceiptsEnabled" to settings.readReceiptsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBlockUser(targetUserId: String, currentBlocked: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (targetUserId.isBlank() || targetUserId == uid) return Result.success(Unit)
        val updated = if (targetUserId in currentBlocked) {
            currentBlocked - targetUserId
        } else {
            (currentBlocked + targetUserId).distinct().take(100)
        }
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "blockedUserIds" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/notifications/$notificationId"
        return try {
            db.collection("users").document(uid)
                .collection("notifications").document(notificationId)
                .update(
                    mapOf(
                        "read" to true,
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

    suspend fun markAllNotificationsRead(notifications: List<UserNotification>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val unread = notifications.filter { !it.read && it.id.isNotBlank() }.take(50)
        if (unread.isEmpty()) return Result.success(Unit)
        return try {
            val batch = db.batch()
            unread.forEach { n ->
                batch.update(
                    db.collection("users").document(uid).collection("notifications").document(n.id),
                    mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/notifications")
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        reporterName: String,
        groupId: String,
        groupName: String,
        messageId: String?,
        reportedUserId: String?,
        reportedUserName: String?,
        reason: String,
        details: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("reports").document()
        return try {
            val validReason = if (reason in listOf("SPAM", "HARASSMENT", "MISINFORMATION", "INAPPROPRIATE_CONTENT", "OTHER")) {
                reason
            } else "OTHER"
            val payload = mapOf(
                "reporterId" to uid,
                "reporterName" to reporterName.ifBlank { "Member" }.take(80),
                "groupId" to groupId,
                "groupName" to groupName.ifBlank { "Group" }.take(100),
                "messageId" to messageId?.takeIf { it.isNotBlank() }?.take(128),
                "reportedUserId" to reportedUserId?.takeIf { it.isNotBlank() }?.take(128),
                "reportedUserName" to reportedUserName?.takeIf { it.isNotBlank() }?.take(80),
                "reason" to validReason,
                "details" to details.trim().take(900),
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun resolveReport(reportId: String, status: String, resolutionNote: String): Result<Unit> {
        requireUserId()
        val path = "reports/$reportId"
        return try {
            db.collection("reports").document(reportId).update(
                mapOf(
                    "status" to status,
                    "resolutionNote" to resolutionNote.trim().take(480),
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

    suspend fun adminUpdateUserStatusAndRole(
        targetUserId: String,
        newRole: String,
        newStatus: String
    ): Result<Unit> {
        val currentUid = requireUserId()
        return try {
            val batch = db.batch()
            val updateMap = mapOf(
                "role" to newRole,
                "accountStatus" to newStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.update(db.collection("users").document(targetUserId), updateMap)
            batch.update(db.collection("public_profiles").document(targetUserId), updateMap)
            val adminRef = db.collection("admins").document(targetUserId)
            if (newRole == "ADMIN" || newRole == "SUPER_ADMIN") {
                batch.set(
                    adminRef,
                    mapOf(
                        "userId" to targetUserId,
                        "role" to newRole,
                        "grantedBy" to currentUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else if (targetUserId != currentUid) {
                batch.delete(adminRef)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUserId")
            Result.failure(e)
        }
    }

    suspend fun adminSendWarningNotification(targetUserId: String, title: String, body: String): Result<Unit> {
        requireUserId()
        val docRef = db.collection("users").document(targetUserId).collection("notifications").document()
        return try {
            docRef.set(
                mapOf(
                    "userId" to targetUserId,
                    "type" to "ADMIN_WARNING",
                    "title" to title.trim().take(110),
                    "body" to body.trim().take(550),
                    "read" to false,
                    "urgent" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdatePlatformConfig(
        maxFileSizeMb: Long,
        maxGroupMembers: Long,
        batchWindowSec: Long,
        allowPublicGroupCreation: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "platform_config/settings"
        return try {
            val existing = db.collection("platform_config").document("settings").get().await()
                .toObject(PlatformConfig::class.java) ?: PlatformConfig()
            val payload = mutableMapOf<String, Any>(
                "maxFileSizeMb" to maxFileSizeMb.coerceIn(1L, 2048L),
                "maxGroupMembers" to maxGroupMembers.coerceIn(10L, 50000L),
                "notificationBatchWindowSec" to batchWindowSec.coerceIn(1L, 3600L),
                "allowPublicGroupCreation" to allowPublicGroupCreation,
                "latestVersionCode" to existing.latestVersionCode.coerceAtLeast(1L),
                "latestVersionName" to existing.latestVersionName.ifBlank { "1.0" }.take(32),
                "updateTitle" to existing.updateTitle.take(120),
                "updateNotes" to existing.updateNotes.take(1000),
                "updateUrl" to existing.updateUrl.take(1000),
                "forceUpdate" to existing.forceUpdate,
                "autoUpdateEnabled" to existing.autoUpdateEnabled,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.updatePublishedAt != null) {
                payload["updatePublishedAt"] = existing.updatePublishedAt
            }
            db.collection("platform_config").document("settings").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminPublishAppUpdate(
        latestVersionCode: Long,
        latestVersionName: String,
        updateTitle: String,
        updateNotes: String,
        updateUrl: String,
        forceUpdate: Boolean,
        autoUpdateEnabled: Boolean,
        notifyAllUsers: Boolean,
        targetGroups: List<SocialGroup>,
        senderProfile: UserProfile
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanVersionCode = latestVersionCode.coerceIn(1L, 999999L)
        val cleanVersionName = latestVersionName.trim().ifBlank { "$cleanVersionCode.0" }.take(32)
        val cleanTitle = updateTitle.trim().ifBlank { "Chatmi v$cleanVersionName Update Available" }.take(115)
        val cleanNotes = updateNotes.trim().ifBlank { "Bug fixes and improvements are ready. Please update your app." }.take(950)
        val cleanUrl = updateUrl.trim().take(1000)

        if (cleanUrl.isNotBlank() && !cleanUrl.startsWith("https://", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Update download link must start with https://"))
        }

        val path = "platform_config/settings"
        return try {
            val existing = db.collection("platform_config").document("settings").get().await()
                .toObject(PlatformConfig::class.java) ?: PlatformConfig()

            // 1. Publish release metadata to platform_config/settings (detected live by all installed phones)
            val configPayload = mapOf(
                "maxFileSizeMb" to existing.maxFileSizeMb.coerceIn(1L, 2048L),
                "maxGroupMembers" to existing.maxGroupMembers.coerceIn(10L, 50000L),
                "notificationBatchWindowSec" to existing.notificationBatchWindowSec.coerceIn(1L, 3600L),
                "allowPublicGroupCreation" to existing.allowPublicGroupCreation,
                "latestVersionCode" to cleanVersionCode,
                "latestVersionName" to cleanVersionName,
                "updateTitle" to cleanTitle,
                "updateNotes" to cleanNotes,
                "updateUrl" to cleanUrl,
                "forceUpdate" to forceUpdate,
                "autoUpdateEnabled" to autoUpdateEnabled,
                "updatePublishedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("platform_config").document("settings").set(configPayload).await()

            // 2. Broadcast APP_UPDATE notification to all registered users' inbox
            var notifiedUsersCount = 0
            if (notifyAllUsers) {
                val usersSnap = db.collection("users").limit(500).get().await()
                val userIds = usersSnap.documents.map { it.id }.distinct()
                val notifBody = buildString {
                    append("Version $cleanVersionName (Build $cleanVersionCode): $cleanNotes")
                    if (cleanUrl.isNotBlank()) {
                        append("\nTap to open update link.")
                    }
                }.take(580)

                userIds.chunked(350).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { targetUid ->
                        val notifRef = db.collection("users").document(targetUid)
                            .collection("notifications").document()
                        batch.set(
                            notifRef,
                            mapOf(
                                "userId" to targetUid,
                                "groupId" to "",
                                "groupName" to "Chatmi App Update",
                                "type" to "APP_UPDATE",
                                "title" to cleanTitle,
                                "body" to notifBody,
                                "read" to false,
                                "urgent" to true,
                                "referenceId" to "v$cleanVersionCode",
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    batch.commit().await()
                    notifiedUsersCount += chunk.size
                }
            }

            // 3. Optionally post an official pinned update announcement inside selected group(s)
            var postedGroupsCount = 0
            val announcementText = buildString {
                append("📲 $cleanTitle (v$cleanVersionName)\n\n")
                append(cleanNotes)
                if (cleanUrl.isNotBlank()) {
                    append("\n\nUpdate Link: $cleanUrl")
                }
            }.take(4000)

            targetGroups.take(25).forEach { grp ->
                runCatching {
                    val msgRef = db.collection("groups").document(grp.id)
                        .collection("messages").document()
                    val previewText = "Update v$cleanVersionName: $cleanTitle".take(200)
                    val batch = db.batch()
                    batch.set(
                        msgRef,
                        mapOf(
                            "groupId" to grp.id,
                            "senderId" to uid,
                            "senderName" to senderProfile.displayName.ifBlank { "Chatmi Admin" }.take(80),
                            "senderRole" to "ADMIN",
                            "contentType" to "ANNOUNCEMENT",
                            "text" to announcementText,
                            "formattedStyle" to "URGENT",
                            "pinned" to true,
                            "urgent" to true,
                            "deliveredCount" to 1L,
                            "readCount" to 1L,
                            "downloadCount" to 0L,
                            "watchedCount" to 0L,
                            "completedWatchCount" to 0L,
                            "listenedCount" to 0L,
                            "completedListenCount" to 0L,
                            "totalMembersSnapshot" to grp.memberCount.coerceAtLeast(1L),
                            "deleted" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.update(
                        db.collection("groups").document(grp.id),
                        mapOf(
                            "messageCount" to FieldValue.increment(1L),
                            "announcementCount" to FieldValue.increment(1L),
                            "pinnedMessageId" to msgRef.id,
                            "pinnedMessageText" to previewText,
                            "lastMessageText" to previewText,
                            "lastMessageSender" to senderProfile.displayName.ifBlank { "Chatmi Admin" }.take(80),
                            "lastMessageType" to "ANNOUNCEMENT",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.commit().await()
                    postedGroupsCount++
                }
            }

            val summary = buildString {
                append("Published v$cleanVersionName!")
                if (notifiedUsersCount > 0) append(" Sent alerts to $notifiedUsersCount user(s)")
                if (postedGroupsCount > 0) append(" & posted in $postedGroupsCount group(s)")
            }
            Result.success(summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountData(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val batch = db.batch()
            val memberships = db.collection("users").document(uid).collection("memberships").get().await()
            memberships.documents.forEach { doc -> batch.delete(doc.reference) }
            val notifications = db.collection("users").document(uid).collection("notifications").limit(100).get().await()
            notifications.documents.forEach { doc -> batch.delete(doc.reference) }
            batch.delete(db.collection("users").document(uid).collection("settings").document("preferences"))
            batch.delete(db.collection("app_installs").document(uid))
            batch.delete(db.collection("public_profiles").document(uid))
            batch.delete(db.collection("users").document(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }
}
