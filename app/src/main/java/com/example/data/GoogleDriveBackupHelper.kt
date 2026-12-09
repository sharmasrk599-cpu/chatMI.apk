package com.example.data

import android.accounts.Account
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.core.content.FileProvider
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

private val Context.driveBackupDataStore: DataStore<Preferences> by preferencesDataStore(name = "chatmi_drive_backup")

data class DriveBackupConfig(
    val autoSaveAllPosts: Boolean = true,
    val driveConnected: Boolean = false,
    val connectedEmail: String = "",
    val lastBackupSummary: String = "",
    val lastBackupTimestampMs: Long = 0L,
    val totalBackedUpPosts: Long = 0L
)

class DriveBackupPreferencesStore(private val appContext: Context) {
    private object Keys {
        val AUTO_SAVE_ALL_POSTS = booleanPreferencesKey("auto_save_all_posts")
        val DRIVE_CONNECTED = booleanPreferencesKey("drive_connected")
        val CONNECTED_EMAIL = stringPreferencesKey("connected_email")
        val LAST_BACKUP_SUMMARY = stringPreferencesKey("last_backup_summary")
        val LAST_BACKUP_TS = longPreferencesKey("last_backup_ts")
        val TOTAL_BACKED_UP_POSTS = longPreferencesKey("total_backed_up_posts")
    }

    val configFlow: Flow<DriveBackupConfig> = appContext.driveBackupDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            DriveBackupConfig(
                autoSaveAllPosts = prefs[Keys.AUTO_SAVE_ALL_POSTS] ?: true,
                driveConnected = prefs[Keys.DRIVE_CONNECTED] ?: false,
                connectedEmail = prefs[Keys.CONNECTED_EMAIL] ?: "",
                lastBackupSummary = prefs[Keys.LAST_BACKUP_SUMMARY] ?: "",
                lastBackupTimestampMs = prefs[Keys.LAST_BACKUP_TS] ?: 0L,
                totalBackedUpPosts = prefs[Keys.TOTAL_BACKED_UP_POSTS] ?: 0L
            )
        }

    suspend fun setAutoSaveAllPosts(enabled: Boolean) {
        appContext.driveBackupDataStore.edit { prefs ->
            prefs[Keys.AUTO_SAVE_ALL_POSTS] = enabled
        }
    }

    suspend fun markDriveConnected(email: String) {
        appContext.driveBackupDataStore.edit { prefs ->
            prefs[Keys.DRIVE_CONNECTED] = true
            if (email.isNotBlank()) {
                prefs[Keys.CONNECTED_EMAIL] = email
            }
        }
    }

    suspend fun recordBackupSuccess(email: String, postCount: Int, summary: String) {
        appContext.driveBackupDataStore.edit { prefs ->
            prefs[Keys.DRIVE_CONNECTED] = true
            if (email.isNotBlank()) {
                prefs[Keys.CONNECTED_EMAIL] = email
            }
            prefs[Keys.LAST_BACKUP_SUMMARY] = summary
            prefs[Keys.LAST_BACKUP_TS] = System.currentTimeMillis()
            val prev = prefs[Keys.TOTAL_BACKED_UP_POSTS] ?: 0L
            prefs[Keys.TOTAL_BACKED_UP_POSTS] = prev + postCount.coerceAtLeast(1)
        }
    }
}

sealed interface DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome
    data class NeedsConsent(val intentSender: IntentSender) : DriveAuthOutcome
    data class Failed(val message: String) : DriveAuthOutcome
}

data class DriveUploadResult(
    val fileId: String,
    val fileName: String,
    val postCount: Int,
    val uploadedAttachmentsCount: Int = 0
)

object GoogleDriveBackupHelper {
    private const val TAG = "ChatmiDriveBackup"
    const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
    private const val BACKUP_FOLDER_NAME = "Chatmi Posts Backup"
    private const val DRIVE_FILES_API = "https://www.googleapis.com/drive/v3/files"
    private const val DRIVE_UPLOAD_API = "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name"

    /**
     * Requests a real Google Drive OAuth2 access token (`drive.file` scope) for the user's Gmail account
     * via Google Play Services Identity AuthorizationClient.
     */
    suspend fun requestDriveAuthorization(
        context: Context,
        emailHint: String
    ): DriveAuthOutcome = suspendCancellableCoroutine { cont ->
        try {
            val builder = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
            if (emailHint.isNotBlank() && emailHint.contains("@")) {
                builder.setAccount(Account(emailHint.trim(), "com.google"))
            }
            Identity.getAuthorizationClient(context)
                .authorize(builder.build())
                .addOnSuccessListener { result ->
                    if (!cont.isActive) return@addOnSuccessListener
                    val pendingIntent = result.pendingIntent
                    val accessToken = result.accessToken
                    when {
                        result.hasResolution() && pendingIntent != null -> {
                            cont.resume(DriveAuthOutcome.NeedsConsent(pendingIntent.intentSender))
                        }
                        !accessToken.isNullOrBlank() -> {
                            cont.resume(DriveAuthOutcome.Authorized(accessToken))
                        }
                        else -> {
                            cont.resume(DriveAuthOutcome.Failed("Google Drive token unavailable on this device. Use 'Save to Drive / Files' below."))
                        }
                    }
                }
                .addOnFailureListener { err ->
                    if (!cont.isActive) return@addOnFailureListener
                    Log.w(TAG, "Drive authorization failed: ${err.localizedMessage}")
                    cont.resume(
                        DriveAuthOutcome.Failed(
                            err.localizedMessage ?: "Google Drive authorization unavailable. Use 'Save to Drive / Files' or 'Email Backup'."
                        )
                    )
                }
        } catch (t: Throwable) {
            if (cont.isActive) {
                cont.resume(
                    DriveAuthOutcome.Failed(
                        t.localizedMessage ?: "Google Drive service unavailable on this device."
                    )
                )
            }
        }
    }

    /**
     * Extracts the granted Google Drive OAuth2 access token after the user completes the Google consent sheet.
     */
    fun extractAccessTokenFromIntent(context: Context, data: Intent?): Result<String> = runCatching {
        val result = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)
        val token = result.accessToken
        require(!token.isNullOrBlank()) { "Google Drive authorization was not completed." }
        token
    }

    /**
     * Uploads one or more group posts directly into the user's Google Drive ("Chatmi Posts Backup" folder)
     * using the Google Drive REST API v3.
     */
    suspend fun uploadPostsToGoogleDrive(
        accessToken: String,
        groupName: String,
        userEmail: String,
        posts: List<GroupMessage>,
        singlePost: Boolean = false
    ): Result<DriveUploadResult> = withContext(Dispatchers.IO) {
        runCatching {
            val activePosts = posts.filter { !it.deleted }
            require(activePosts.isNotEmpty()) { "No posts available to save to Google Drive." }

            val folderId = findOrCreateBackupFolder(accessToken).getOrThrow()
            val safeGroup = groupName.replace(Regex("[^A-Za-z0-9_\\- ]"), "").trim()
                .ifBlank { "ChatmiGroup" }
                .replace(" ", "_")
                .take(36)
            val tsLabel = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = if (singlePost) {
                "Chatmi_Post_${safeGroup}_$tsLabel.txt"
            } else {
                "Chatmi_AllPosts_${safeGroup}_$tsLabel.txt"
            }

            val documentText = buildPostsBackupDocument(
                groupName = groupName,
                userEmail = userEmail,
                posts = activePosts
            )

            val boundary = "chatmi_drive_boundary_${System.currentTimeMillis()}"
            val metadataJson = JSONObject().apply {
                put("name", fileName)
                put("mimeType", "text/plain")
                put("parents", JSONArray().put(folderId))
                put("description", "Chatmi posts backup for $groupName ($userEmail)")
            }.toString()

            val bodyBuilder = StringBuilder().apply {
                append("--").append(boundary).append("\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(metadataJson).append("\r\n")
                append("--").append(boundary).append("\r\n")
                append("Content-Type: text/plain; charset=UTF-8\r\n\r\n")
                append(documentText).append("\r\n")
                append("--").append(boundary).append("--")
            }

            val conn = (URL(DRIVE_UPLOAD_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(bodyBuilder.toString())
                writer.flush()
            }

            val code = conn.responseCode
            val responseText = readStream(if (code in 200..299) conn.inputStream else conn.errorStream)
            conn.disconnect()

            if (code !in 200..299) {
                error("Google Drive upload error ($code): ${responseText.take(180)}")
            }

            val respJson = JSONObject(responseText)
            var uploadedMediaCount = 0
            // Also back up local attachment files or inline image previews (up to 10 per batch) into the same Google Drive folder
            activePosts.filter { it.attachmentLocalPath.isNotBlank() || it.previewBase64.isNotBlank() }
                .take(10)
                .forEachIndexed { idx, post ->
                    runCatching {
                        val localFile = post.attachmentLocalPath.takeIf { it.isNotBlank() }?.let { File(it) }
                        val rawBytes: ByteArray? = when {
                            localFile != null && localFile.exists() && localFile.length() in 1L..(5L * 1024L * 1024L) ->
                                localFile.readBytes()
                            post.previewBase64.isNotBlank() ->
                                Base64.decode(post.previewBase64, Base64.DEFAULT)
                            else -> null
                        }
                        if (rawBytes != null && rawBytes.isNotEmpty()) {
                            val attName = post.attachmentName.ifBlank { "Chatmi_Media_${tsLabel}_${idx + 1}.jpg" }
                            val attMime = post.attachmentMimeType.ifBlank { "image/jpeg" }
                            if (uploadBinaryFileToDriveFolder(accessToken, folderId, attName, attMime, rawBytes)) {
                                uploadedMediaCount++
                            }
                        }
                    }
                }

            DriveUploadResult(
                fileId = respJson.optString("id"),
                fileName = respJson.optString("name", fileName),
                postCount = activePosts.size,
                uploadedAttachmentsCount = uploadedMediaCount
            )
        }
    }

    private fun uploadBinaryFileToDriveFolder(
        accessToken: String,
        folderId: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Boolean {
        val boundary = "chatmi_bin_${System.currentTimeMillis()}"
        val metadataJson = JSONObject().apply {
            put("name", fileName)
            put("mimeType", mimeType)
            put("parents", JSONArray().put(folderId))
        }.toString()

        val conn = (URL(DRIVE_UPLOAD_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
        }
        conn.outputStream.use { out ->
            val header = "--$boundary\r\n" +
                "Content-Type: application/json; charset=UTF-8\r\n\r\n" +
                "$metadataJson\r\n" +
                "--$boundary\r\n" +
                "Content-Type: $mimeType\r\n\r\n"
            out.write(header.toByteArray(Charsets.UTF_8))
            out.write(bytes)
            out.write("\r\n--$boundary--".toByteArray(Charsets.UTF_8))
            out.flush()
        }
        val code = conn.responseCode
        conn.disconnect()
        return code in 200..299
    }

    /**
     * Strictly filters selected post IDs to ensure ONLY explicitly selected, non-deleted,
     * and authorized posts can ever be deleted.
     */
    fun filterDeletableSelectedIds(
        messages: List<GroupMessage>,
        selectedIds: Set<String>,
        currentUserId: String,
        canModerate: Boolean
    ): List<String> {
        if (selectedIds.isEmpty()) return emptyList()
        return messages
            .filter { msg ->
                msg.id in selectedIds &&
                    !msg.deleted &&
                    (msg.senderId == currentUserId || canModerate)
            }
            .map { it.id }
            .distinct()
    }

    /**
     * Silently backs up a newly sent post to Google Drive if the user has auto-save enabled
     * and has already granted Drive permission (never interrupts typing with a popup).
     */
    suspend fun silentAutoSavePostIfAuthorized(
        context: Context,
        groupName: String,
        userEmail: String,
        postText: String,
        senderName: String,
        contentType: String,
        attachmentName: String = "",
        store: DriveBackupPreferencesStore
    ): Boolean {
        val cfg = store.configFlow.first()
        if (!cfg.autoSaveAllPosts) return false

        val auth = requestDriveAuthorization(context, userEmail)
        if (auth !is DriveAuthOutcome.Authorized) return false

        val syntheticPost = GroupMessage(
            id = "auto_${System.currentTimeMillis()}",
            senderName = senderName,
            contentType = contentType,
            text = postText,
            attachmentName = attachmentName,
            createdAt = com.google.firebase.Timestamp.now()
        )
        val uploaded = uploadPostsToGoogleDrive(
            accessToken = auth.accessToken,
            groupName = groupName,
            userEmail = userEmail,
            posts = listOf(syntheticPost),
            singlePost = true
        )
        return uploaded.onSuccess { res ->
            store.recordBackupSuccess(
                email = userEmail,
                postCount = 1,
                summary = "Auto-saved ${res.fileName}"
            )
        }.isSuccess
    }

    private fun findOrCreateBackupFolder(accessToken: String): Result<String> =
        findOrCreateNamedFolder(accessToken, BACKUP_FOLDER_NAME)

    private fun findOrCreateNamedFolder(accessToken: String, folderName: String): Result<String> = runCatching {
        val escapedName = folderName.replace("'", "\\'")
        val query = "mimeType='application/vnd.google-apps.folder' and name='$escapedName' and trashed=false"
        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        val searchUrl = "$DRIVE_FILES_API?q=$encodedQuery&fields=files(id,name)&spaces=drive"

        val searchConn = (URL(searchUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Authorization", "Bearer $accessToken")
        }
        val searchCode = searchConn.responseCode
        val searchBody = readStream(if (searchCode in 200..299) searchConn.inputStream else searchConn.errorStream)
        searchConn.disconnect()

        if (searchCode in 200..299) {
            val files = JSONObject(searchBody).optJSONArray("files")
            if (files != null && files.length() > 0) {
                val existingId = files.getJSONObject(0).optString("id")
                if (existingId.isNotBlank()) return@runCatching existingId
            }
        } else {
            error("Google Drive folder lookup failed ($searchCode)")
        }

        val createConn = (URL("$DRIVE_FILES_API?fields=id").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        val folderMeta = JSONObject().apply {
            put("name", folderName)
            put("mimeType", "application/vnd.google-apps.folder")
        }.toString()
        OutputStreamWriter(createConn.outputStream, Charsets.UTF_8).use { writer ->
            writer.write(folderMeta)
            writer.flush()
        }
        val createCode = createConn.responseCode
        val createBody = readStream(if (createCode in 200..299) createConn.inputStream else createConn.errorStream)
        createConn.disconnect()

        if (createCode !in 200..299) {
            error("Unable to create Google Drive folder ($createCode)")
        }
        val createdId = JSONObject(createBody).optString("id")
        require(createdId.isNotBlank()) { "Google Drive folder ID missing" }
        createdId
    }

    /**
     * Streams a new signed Android APK from Admin's device into "Chatmi APK Releases" on Google Drive
     * using Drive Resumable Upload API, sets read-only link sharing on that APK file, and returns
     * the direct HTTPS download URL ready for the auto-update system.
     */
    suspend fun uploadApkReleaseToGoogleDrive(
        context: Context,
        accessToken: String,
        apkUri: Uri,
        fileName: String,
        onProgress: (Int) -> Unit = {}
    ): Result<DriveUploadResult> = withContext(Dispatchers.IO) {
        runCatching {
            val folderId = findOrCreateNamedFolder(accessToken, "Chatmi APK Releases").getOrThrow()
            val cleanName = fileName.trim().ifBlank { "Chatmi_Release_${System.currentTimeMillis()}.apk" }
                .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }

            val totalBytes = context.contentResolver.openAssetFileDescriptor(apkUri, "r")?.use { it.length } ?: -1L

            // 1. Initiate resumable upload session
            val initUrl = "https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable&fields=id,name"
            val initConn = (URL(initUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("X-Upload-Content-Type", "application/vnd.android.package-archive")
                if (totalBytes > 0L) {
                    setRequestProperty("X-Upload-Content-Length", totalBytes.toString())
                }
            }
            val metaJson = JSONObject().apply {
                put("name", cleanName)
                put("mimeType", "application/vnd.android.package-archive")
                put("parents", JSONArray().put(folderId))
            }.toString()
            OutputStreamWriter(initConn.outputStream, Charsets.UTF_8).use { it.write(metaJson) }
            val initCode = initConn.responseCode
            val uploadLocation = initConn.getHeaderField("Location")
            val initErr = if (initCode !in 200..299) readStream(initConn.errorStream) else ""
            initConn.disconnect()

            if (initCode !in 200..299 || uploadLocation.isNullOrBlank()) {
                error("Google Drive upload session failed ($initCode): $initErr")
            }

            // 2. Stream APK binary bytes to the resumable session URL
            val putConn = (URL(uploadLocation).openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                connectTimeout = 30_000
                readTimeout = 120_000
                doOutput = true
                setRequestProperty("Content-Type", "application/vnd.android.package-archive")
                if (totalBytes > 0L) {
                    setFixedLengthStreamingMode(totalBytes)
                } else {
                    setChunkedStreamingMode(64 * 1024)
                }
            }
            val inputStream = context.contentResolver.openInputStream(apkUri)
                ?: error("Unable to open selected APK file for upload.")
            var uploadedBytes = 0L
            var lastPct = -1
            inputStream.use { src ->
                putConn.outputStream.use { dst ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val read = src.read(buf)
                        if (read == -1) break
                        dst.write(buf, 0, read)
                        uploadedBytes += read
                        if (totalBytes > 0L) {
                            val pct = ((uploadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 99)
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct)
                            }
                        }
                    }
                    dst.flush()
                }
            }
            val putCode = putConn.responseCode
            val putBody = readStream(if (putCode in 200..299) putConn.inputStream else putConn.errorStream)
            putConn.disconnect()

            if (putCode !in 200..299) {
                error("APK upload to Google Drive failed ($putCode): $putBody")
            }

            val json = JSONObject(putBody)
            val fileId = json.optString("id")
            require(fileId.isNotBlank()) { "Uploaded APK file ID missing from Google Drive response." }

            // 3. Grant public read-only link permission so installed apps can download the APK over HTTPS
            val permConn = (URL("$DRIVE_FILES_API/$fileId/permissions").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            val permBody = JSONObject().apply {
                put("role", "reader")
                put("type", "anyone")
            }.toString()
            OutputStreamWriter(permConn.outputStream, Charsets.UTF_8).use { it.write(permBody) }
            val permCode = permConn.responseCode
            permConn.disconnect()
            if (permCode !in 200..299) {
                Log.w(TAG, "Drive public permission returned $permCode; admin may need to enable link sharing.")
            }

            onProgress(100)
            DriveUploadResult(
                fileId = fileId,
                fileName = json.optString("name", cleanName),
                postCount = 1,
                uploadedAttachmentsCount = 1
            )
        }
    }

    fun buildDirectApkDriveUrl(fileId: String): String {
        return "https://drive.usercontent.google.com/download?id=${fileId.trim()}&export=download&confirm=t"
    }

    private fun readStream(stream: java.io.InputStream?): String {
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
    }

    fun buildSuggestedBackupFileName(groupName: String): String {
        val safeGroup = groupName.replace(Regex("[^A-Za-z0-9_\\- ]"), "").trim()
            .ifBlank { "ChatmiGroup" }
            .replace(" ", "_")
            .take(36)
        val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return "Chatmi_Posts_${safeGroup}_$ts.txt"
    }

    fun buildPostsBackupDocument(
        groupName: String,
        userEmail: String,
        posts: List<GroupMessage>
    ): String {
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        val activePosts = posts.filter { !it.deleted }
        return buildString {
            appendLine("==================================================")
            appendLine("CHATMI - GOOGLE DRIVE POSTS BACKUP")
            appendLine("==================================================")
            appendLine("Group       : $groupName")
            appendLine("Gmail Account: ${userEmail.ifBlank { "Signed-in User" }}")
            appendLine("Backed Up At: ${fmt.format(Date())}")
            appendLine("Total Posts : ${activePosts.size}")
            appendLine("==================================================")
            appendLine()
            activePosts.forEachIndexed { index, msg ->
                val dateStr = msg.createdAt?.toDate()?.let { fmt.format(it) } ?: "Just now"
                appendLine("[#${index + 1}] $dateStr | ${msg.senderName} (${msg.senderRole}) | Type: ${msg.contentType}")
                if (msg.urgent) appendLine("  [URGENT ANNOUNCEMENT]")
                if (msg.pinned) appendLine("  [PINNED POST]")
                if (msg.text.isNotBlank()) {
                    appendLine("  Post: ${msg.text}")
                }
                if (msg.attachmentName.isNotBlank()) {
                    appendLine("  Attachment: ${msg.attachmentName} (${MediaStorageHelper.formatFileSize(msg.attachmentSizeBytes)})")
                }
                appendLine("  Read Stats: ${msg.readCount}/${msg.totalMembersSnapshot} (${msg.readPercentage()}%)")
                appendLine("--------------------------------------------------")
            }
        }
    }

    suspend fun writeBackupToUri(
        context: Context,
        uri: Uri,
        documentText: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(documentText.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Unable to open destination file")
        }
    }

    fun shareBackupViaEmailOrDrive(
        context: Context,
        recipientEmail: String,
        groupName: String,
        posts: List<GroupMessage>
    ): Result<Unit> = runCatching {
        val activePosts = posts.filter { !it.deleted }
        require(activePosts.isNotEmpty()) { "No posts available to share." }

        val dir = File(context.cacheDir, "drive_backups").apply { mkdirs() }
        val file = File(dir, buildSuggestedBackupFileName(groupName))
        val doc = buildPostsBackupDocument(groupName, recipientEmail, activePosts)
        file.writeText(doc, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            if (recipientEmail.isNotBlank() && recipientEmail.contains("@")) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(recipientEmail.trim()))
            }
            putExtra(Intent.EXTRA_SUBJECT, "Chatmi Posts Backup - $groupName (${activePosts.size} posts)")
            putExtra(Intent.EXTRA_TEXT, "Attached is your Chatmi posts backup (${activePosts.size} posts) from $groupName.")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Save or Send Posts Backup (Google Drive / Gmail)").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun formatBackupTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return "Never"
        return SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(timestampMs))
    }
}
