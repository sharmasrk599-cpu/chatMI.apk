package com.example.data

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

data class PreparedAttachment(
    val contentType: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val localPath: String,
    val previewBase64: String,
    val durationSec: Long
)

object MediaStorageHelper {
    private const val TAG = "MediaStorageHelper"
    private const val MEDIA_DIR = "chatmi_media"
    private const val EXPORTS_DIR = "exports"

    // 450 KB raw per chunk -> ~600 KB Base64 string (safely under Firestore 1 MiB document limit)
    const val CHUNK_RAW_BYTES = 450 * 1024
    // Up to 15 MB cloud chunk sync through Firestore (35 chunks max)
    const val MAX_CLOUD_SYNC_BYTES = 15L * 1024L * 1024L

    val ALLOWED_DOCUMENT_MIMES = arrayOf(
        "application/pdf",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.ms-excel",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "text/plain",
        "text/csv"
    )

    val ALLOWED_AUDIO_MIMES = arrayOf(
        "audio/mpeg",
        "audio/wav",
        "audio/x-wav",
        "audio/aac",
        "audio/mp4",
        "audio/*"
    )

    suspend fun preparePickedFile(
        context: Context,
        uri: Uri,
        forcedType: String,
        maxSizeMb: Long,
        compressImages: Boolean
    ): Result<PreparedAttachment> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val rawMime = resolver.getType(uri).orEmpty()
            var displayName = "attachment_${System.currentTimeMillis()}"
            var reportedSize = 0L

            resolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst()) {
                    if (nameIndex >= 0) {
                        displayName = cursor.getString(nameIndex) ?: displayName
                    }
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                        reportedSize = cursor.getLong(sizeIndex)
                    }
                }
            }

            val mimeType = rawMime.ifBlank { guessMimeFromNameOrType(displayName, forcedType) }
            val normalizedName = ensureFileExtension(displayName, mimeType, forcedType)

            val maxBytes = maxSizeMb.coerceAtLeast(1L) * 1024L * 1024L
            if (reportedSize > maxBytes) {
                return@withContext Result.failure(
                    IllegalArgumentException("File exceeds maximum allowed limit of $maxSizeMb MB.")
                )
            }

            val mediaDir = File(context.filesDir, MEDIA_DIR).apply { mkdirs() }
            val safeFileName = "${UUID.randomUUID().toString().take(8)}_${sanitizeFileName(normalizedName)}"
            val outFile = File(mediaDir, safeFileName)

            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > maxBytes) {
                            output.close()
                            outFile.delete()
                            return@withContext Result.failure(
                                IllegalArgumentException("File exceeds maximum allowed limit of $maxSizeMb MB.")
                            )
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected file."))

            val actualSize = outFile.length()
            if (actualSize <= 0L) {
                outFile.delete()
                return@withContext Result.failure(IllegalStateException("Selected file is empty."))
            }

            var previewBase64 = ""
            var durationSec = 0L

            when (forcedType) {
                "IMAGE" -> {
                    previewBase64 = createCompressedThumbnailBase64(outFile, if (compressImages) 72 else 82)
                }
                "VIDEO" -> {
                    val retriever = MediaMetadataRetriever()
                    try {
                        FileInputStream(outFile).use { fis ->
                            retriever.setDataSource(fis.fd)
                        }
                        val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                        durationSec = (durMs / 1000L).coerceAtLeast(1L)
                        val frame = retriever.getFrameAtTime(0) ?: retriever.getFrameAtTime(1_000_000L)
                        if (frame != null) {
                            previewBase64 = encodeBitmapThumbnail(frame, 64)
                            frame.recycle()
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Video metadata extraction failed: ${e.message}")
                    } finally {
                        try {
                            retriever.release()
                        } catch (_: Exception) {
                        }
                    }
                }
                "AUDIO" -> {
                    val retriever = MediaMetadataRetriever()
                    try {
                        FileInputStream(outFile).use { fis ->
                            retriever.setDataSource(fis.fd)
                        }
                        val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                        durationSec = (durMs / 1000L).coerceAtLeast(1L)
                    } catch (e: Exception) {
                        Log.w(TAG, "Audio metadata extraction failed: ${e.message}")
                    } finally {
                        try {
                            retriever.release()
                        } catch (_: Exception) {
                        }
                    }
                }
            }

            Result.success(
                PreparedAttachment(
                    contentType = forcedType,
                    fileName = normalizedName.take(240),
                    mimeType = mimeType.take(110),
                    sizeBytes = actualSize,
                    localPath = outFile.absolutePath,
                    previewBase64 = previewBase64,
                    durationSec = durationSec
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to prepare picked file", e)
            Result.failure(e)
        }
    }

    private fun sanitizeFileName(name: String): String {
        return name.replace(Regex("[^a-zA-Z0-9._-]"), "_").takeLast(120)
    }

    private fun ensureFileExtension(displayName: String, mimeType: String, forcedType: String): String {
        val trimmed = displayName.trim().ifBlank { "file_${System.currentTimeMillis()}" }
        val existingExt = trimmed.substringAfterLast('.', "")
        if (existingExt.isNotBlank() && existingExt.length in 2..5 && trimmed.contains('.')) {
            return trimmed
        }
        val mappedExt = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)?.lowercase()
        val ext = when {
            !mappedExt.isNullOrBlank() -> mappedExt
            mimeType.contains("pdf", true) -> "pdf"
            mimeType.contains("wordprocessingml", true) -> "docx"
            mimeType.contains("msword", true) -> "doc"
            mimeType.contains("spreadsheetml", true) -> "xlsx"
            mimeType.contains("ms-excel", true) -> "xls"
            mimeType.contains("presentationml", true) -> "pptx"
            mimeType.contains("ms-powerpoint", true) -> "ppt"
            mimeType.startsWith("text/", true) -> "txt"
            forcedType == "VIDEO" -> "mp4"
            forcedType == "AUDIO" -> "mp3"
            forcedType == "IMAGE" -> "jpg"
            else -> "pdf"
        }
        return "$trimmed.$ext"
    }

    private fun guessMimeFromNameOrType(name: String, type: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        val fromExt = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        if (!fromExt.isNullOrBlank()) return fromExt
        return when (type) {
            "IMAGE" -> "image/jpeg"
            "VIDEO" -> "video/mp4"
            "AUDIO" -> "audio/mpeg"
            else -> "application/pdf"
        }
    }

    suspend fun readFileChunksBase64(file: File): List<String> = withContext(Dispatchers.IO) {
        if (!file.exists() || file.length() <= 0L || file.length() > MAX_CLOUD_SYNC_BYTES) {
            return@withContext emptyList()
        }
        val chunks = mutableListOf<String>()
        FileInputStream(file).use { input ->
            val buffer = ByteArray(CHUNK_RAW_BYTES)
            while (true) {
                var offset = 0
                while (offset < buffer.size) {
                    val read = input.read(buffer, offset, buffer.size - offset)
                    if (read <= 0) break
                    offset += read
                }
                if (offset <= 0) break
                val encoded = Base64.encodeToString(buffer, 0, offset, Base64.NO_WRAP)
                chunks.add(encoded)
                if (offset < buffer.size) break
            }
        }
        chunks
    }

    fun getDeterministicCacheFile(
        context: Context,
        messageId: String,
        fileName: String,
        mimeType: String,
        contentType: String
    ): File {
        val mediaDir = File(context.filesDir, MEDIA_DIR).apply { mkdirs() }
        val normalized = ensureFileExtension(
            fileName.ifBlank { "attachment_$messageId" },
            mimeType.ifBlank { guessMimeFromNameOrType(fileName, contentType) },
            contentType
        )
        return File(mediaDir, "msg_${messageId}_${sanitizeFileName(normalized)}")
    }

    fun getCachedAttachmentFile(
        context: Context,
        messageId: String,
        fileName: String,
        localPath: String,
        mimeType: String,
        contentType: String
    ): File? {
        if (localPath.isNotBlank()) {
            val direct = File(localPath)
            if (direct.exists() && direct.length() > 0L) return direct
        }
        val deterministic = getDeterministicCacheFile(context, messageId, fileName, mimeType, contentType)
        if (deterministic.exists() && deterministic.length() > 0L) return deterministic
        return null
    }

    suspend fun writeChunksToCacheFile(
        context: Context,
        messageId: String,
        fileName: String,
        mimeType: String,
        contentType: String,
        base64Chunks: List<String>
    ): File = withContext(Dispatchers.IO) {
        val outFile = getDeterministicCacheFile(context, messageId, fileName, mimeType, contentType)
        val tempFile = File(outFile.parentFile, "${outFile.name}.tmp")
        FileOutputStream(tempFile).use { output ->
            base64Chunks.forEach { b64 ->
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                output.write(bytes)
            }
            output.flush()
        }
        if (outFile.exists()) outFile.delete()
        if (!tempFile.renameTo(outFile)) {
            tempFile.copyTo(outFile, overwrite = true)
            tempFile.delete()
        }
        outFile
    }

    private fun createCompressedThumbnailBase64(file: File, quality: Int): String {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > 640 || bounds.outHeight / sampleSize > 640) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return ""
            val encoded = encodeBitmapThumbnail(bitmap, quality)
            bitmap.recycle()
            encoded
        } catch (e: Exception) {
            Log.w(TAG, "Image thumbnail creation failed: ${e.message}")
            ""
        }
    }

    private fun encodeBitmapThumbnail(bitmap: Bitmap, initialQuality: Int): String {
        val maxSide = 480f
        val scale = minOf(1f, maxSide / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1))
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        var q = initialQuality
        var result = ""
        while (q >= 30) {
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, q, baos)
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            if (b64.length <= 240_000) {
                result = b64
                break
            }
            q -= 15
        }
        if (scaled != bitmap) scaled.recycle()
        return result
    }

    fun decodeBase64Bitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val payload = if (base64.startsWith("data:", ignoreCase = true)) {
                base64.substringAfter("base64,", "")
            } else {
                base64
            }
            if (payload.isBlank()) return null
            val bytes = Base64.decode(payload, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun encodeProfilePhotoToDataUri(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val decoded: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = android.graphics.ImageDecoder.createSource(resolver, uri)
                android.graphics.ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                    val maxSide = maxOf(info.size.width, info.size.height).coerceAtLeast(1)
                    if (maxSide > 512) {
                        val scale = 512f / maxSide.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * scale).toInt().coerceAtLeast(1),
                            (info.size.height * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                    ?: return@withContext Result.failure(IllegalStateException("Unable to decode selected photo."))
            }

            // Center-crop to square and scale to 256x256 for crisp, compact avatars
            val side = minOf(decoded.width, decoded.height).coerceAtLeast(1)
            val startX = ((decoded.width - side) / 2).coerceAtLeast(0)
            val startY = ((decoded.height - side) / 2).coerceAtLeast(0)
            val cropped = Bitmap.createBitmap(decoded, startX, startY, side, side)
            if (cropped != decoded) decoded.recycle()

            val targetSize = 256
            val scaled = if (cropped.width != targetSize || cropped.height != targetSize) {
                Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
            } else {
                cropped
            }
            if (scaled != cropped) cropped.recycle()

            var quality = 80
            var dataUri = ""
            while (quality >= 35) {
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                val candidate = "data:image/jpeg;base64,$b64"
                if (candidate.length <= 105_000) {
                    dataUri = candidate
                    break
                }
                quality -= 12
            }
            scaled.recycle()

            if (dataUri.isBlank()) {
                Result.failure(IllegalStateException("Selected photo could not be compressed."))
            } else {
                Result.success(dataUri)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Profile photo encoding failed", e)
            Result.failure(e)
        }
    }

    fun openFileExternally(context: Context, file: File, mimeType: String): Result<Unit> {
        return try {
            if (!file.exists() || file.length() <= 0L) {
                return Result.failure(IllegalStateException("File unavailable on device."))
            }
            val resolvedMime = mimeType.ifBlank { guessMimeFromNameOrType(file.name, "DOCUMENT") }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, resolvedMime)
                clipData = ClipData.newRawUri(file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Open with").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openLocalDocument(context: Context, localPath: String, mimeType: String): Result<Unit> {
        val file = File(localPath)
        return openFileExternally(context, file, mimeType)
    }

    suspend fun saveFileToDownloads(
        context: Context,
        sourceFile: File,
        fileName: String,
        mimeType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (!sourceFile.exists() || sourceFile.length() <= 0L) {
                return@withContext Result.failure(IllegalStateException("File unavailable for download."))
            }
            val cleanName = fileName.ifBlank { sourceFile.name }
            val resolvedMime = mimeType.ifBlank { guessMimeFromNameOrType(cleanName, "DOCUMENT") }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, cleanName)
                    put(MediaStore.Downloads.MIME_TYPE, resolvedMime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Chatmi")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Could not create download entry."))
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out)
                    }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success("Saved to Downloads/Chatmi/$cleanName")
            } else {
                Result.failure(IllegalStateException("Use share sheet on Android 9 and below."))
            }
        } catch (e: Exception) {
            Log.w(TAG, "MediaStore download save failed: ${e.message}")
            Result.failure(e)
        }
    }

    fun shareLocalFile(context: Context, file: File, mimeType: String, title: String): Result<Unit> {
        return try {
            if (!file.exists()) {
                return Result.failure(IllegalStateException("Local file unavailable for export."))
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                clipData = ClipData.newRawUri(title, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareLocalFile(context: Context, localPath: String, mimeType: String, title: String): Result<Unit> {
        return shareLocalFile(context, File(localPath), mimeType, title)
    }

    fun exportCsvReport(context: Context, fileName: String, csvContent: String): Result<String> {
        return try {
            val dir = File(context.cacheDir, EXPORTS_DIR).apply { mkdirs() }
            val outFile = File(dir, fileName)
            outFile.writeText(csvContent)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Chatmi Admin Report - $fileName")
                clipData = ClipData.newRawUri(fileName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Export CSV Report").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(outFile.name)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getMediaStorageUsageBytes(context: Context): Long {
        val dir = File(context.filesDir, MEDIA_DIR)
        if (!dir.exists()) return 0L
        return dir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    fun clearCachedMedia(context: Context): Long {
        val dir = File(context.filesDir, MEDIA_DIR)
        if (!dir.exists()) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { file ->
            val len = file.length()
            if (file.delete()) freed += len
        }
        return freed
    }

    fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format("%.1f KB", bytes / 1024.0)
            else -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }

    fun formatDuration(seconds: Long): String {
        val mins = seconds / 60L
        val secs = seconds % 60L
        return String.format("%d:%02d", mins, secs)
    }
}
