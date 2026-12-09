package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * Production ISO/IEC 18004 QR Code encoder, PNG share exporter, live CameraX YUV frame decoder,
 * gallery Bitmap decoder, and Chatmi invite-link/code parser.
 */
object QrCodeHelper {

    private val CHATMI_URL_REGEX = Regex(
        pattern = """(?:https?://)?(?:www\.)?chatmi\.(?:in|app)/join/([A-Za-z0-9]{4,32})""",
        option = RegexOption.IGNORE_CASE
    )
    private val CHATMI_SCHEME_REGEX = Regex(
        pattern = """chatmi://join/([A-Za-z0-9]{4,32})""",
        option = RegexOption.IGNORE_CASE
    )
    private val INVITE_LABEL_REGEX = Regex(
        pattern = """invite\s*code\s*[:=\-]\s*([A-Za-z0-9]{4,32})""",
        option = RegexOption.IGNORE_CASE
    )

    fun buildInviteUrl(inviteCode: String): String {
        val clean = inviteCode.trim().uppercase().filter { it.isLetterOrDigit() }
        return "https://chatmi.in/join/$clean"
    }

    /**
     * Extracts a clean alphanumeric uppercase invite code from:
     * - Raw code: "AB12CD34" or "ab12-cd34"
     * - HTTPS invite link: "https://chatmi.in/join/AB12CD34", "https://chatmi.app/join/AB12CD34?ref=qr"
     * - Custom deep link: "chatmi://join/AB12CD34"
     * - Multi-line shared invite messages containing the link or "Invite Code: AB12CD34"
     */
    fun extractInviteCode(rawInput: String?): String {
        val trimmed = rawInput?.trim().orEmpty()
        if (trimmed.isBlank()) return ""

        CHATMI_URL_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { match ->
            return match.uppercase().filter { it.isLetterOrDigit() }
        }
        CHATMI_SCHEME_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { match ->
            return match.uppercase().filter { it.isLetterOrDigit() }
        }
        INVITE_LABEL_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { match ->
            return match.uppercase().filter { it.isLetterOrDigit() }
        }

        // Strip query params, fragments, and trailing slashes from generic URLs
        val withoutQuery = trimmed
            .substringBefore("?")
            .substringBefore("#")
            .trimEnd('/')
        val segment = if (withoutQuery.contains("/")) {
            withoutQuery.substringAfterLast("/")
        } else {
            withoutQuery
        }
        return segment.uppercase().filter { it.isLetterOrDigit() }
    }

    /**
     * Generates a true 1:1 module-resolution ISO/IEC 18004 QR Code BitMatrix with quiet zone.
     * Ideal for crisp vector Canvas rendering without any scaling blur.
     */
    fun generateQrBitMatrix(content: String, quietZoneModules: Int = 2): BitMatrix? {
        if (content.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to quietZoneModules
            )
            QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
        }.getOrNull()
    }

    /**
     * Generates a pixel-crisp pure black-on-white QR code Bitmap of the requested size.
     */
    fun generateQrBitmap(content: String, sizePx: Int = 512, quietZoneModules: Int = 2): Bitmap? {
        if (content.isBlank() || sizePx <= 0) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to quietZoneModules
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        }.getOrNull()
    }

    /**
     * Creates a clean shareable PNG card containing the group name, scannable QR code,
     * invite code, and join link.
     */
    fun createShareableQrCardBitmap(groupName: String, inviteCode: String): Bitmap? {
        val url = buildInviteUrl(inviteCode)
        val qrBitmap = generateQrBitmap(url, sizePx = 560, quietZoneModules = 3) ?: return null
        val cardWidth = 760
        val cardHeight = 960
        val card = Bitmap.createBitmap(cardWidth, cardHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(card)
        canvas.drawColor(Color.WHITE)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E3A8A")
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val groupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E3A8A")
            textSize = 44f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val linkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }

        val cx = cardWidth / 2f
        canvas.drawText("Chatmi Group Invite", cx, 78f, brandPaint)
        canvas.drawText(groupName.take(28), cx, 134f, groupPaint)

        val qrLeft = (cardWidth - qrBitmap.width) / 2
        val qrTop = 172
        canvas.drawRect(
            (qrLeft - 14).toFloat(),
            (qrTop - 14).toFloat(),
            (qrLeft + qrBitmap.width + 14).toFloat(),
            (qrTop + qrBitmap.height + 14).toFloat(),
            borderPaint
        )
        val qrPaint = Paint().apply { isFilterBitmap = false }
        canvas.drawBitmap(qrBitmap, null, Rect(qrLeft, qrTop, qrLeft + qrBitmap.width, qrTop + qrBitmap.height), qrPaint)

        val cleanCode = inviteCode.trim().uppercase()
        canvas.drawText("Code: $cleanCode", cx, 815f, codePaint)
        canvas.drawText(url, cx, 868f, linkPaint)
        canvas.drawText("Scan this QR code in Chatmi to join", cx, 916f, linkPaint)

        qrBitmap.recycle()
        return card
    }

    /**
     * Exports the scannable QR card as PNG via FileProvider and opens the Android share chooser.
     */
    fun shareQrCodeImage(context: Context, groupName: String, inviteCode: String): Boolean {
        val card = createShareableQrCardBitmap(groupName, inviteCode) ?: return false
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeCode = inviteCode.trim().uppercase().filter { it.isLetterOrDigit() }.ifBlank { "group" }
            val outFile = File(exportDir, "chatmi_qr_$safeCode.png")
            FileOutputStream(outFile).use { fos ->
                card.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val shareText = "Scan this QR code or use Invite Code $safeCode to join \"$groupName\" on Chatmi:\n${buildInviteUrl(safeCode)}"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Chatmi QR Invite - $groupName")
                putExtra(Intent.EXTRA_TEXT, shareText)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Group QR Code"))
            true
        } catch (_: Exception) {
            false
        } finally {
            card.recycle()
        }
    }

    private fun buildReader(): MultiFormatReader {
        return MultiFormatReader().apply {
            setHints(
                mapOf(
                    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                    DecodeHintType.TRY_HARDER to true,
                    DecodeHintType.CHARACTER_SET to "UTF-8"
                )
            )
        }
    }

    /**
     * Decodes a QR code directly from a CameraX Y-plane grayscale buffer.
     * Compacts stride padding if rowStride > width so ZXing reads pixels accurately on all devices.
     */
    fun decodeQrFromYuvPlane(
        yBytes: ByteArray,
        width: Int,
        height: Int,
        rowStride: Int
    ): String? {
        if (width <= 0 || height <= 0 || yBytes.isEmpty()) return null
        val tightData = if (rowStride == width) {
            yBytes
        } else {
            val compacted = ByteArray(width * height)
            for (row in 0 until height) {
                val srcOffset = row * rowStride
                val dstOffset = row * width
                if (srcOffset + width <= yBytes.size) {
                    System.arraycopy(yBytes, srcOffset, compacted, dstOffset, width)
                }
            }
            compacted
        }

        val reader = buildReader()
        val source = PlanarYUVLuminanceSource(
            tightData,
            width,
            height,
            0,
            0,
            width,
            height,
            false
        )
        return tryDecodeLuminanceSource(reader, source)
    }

    /**
     * Decodes a QR code from any Android Bitmap (gallery photo, screenshot, or generated bitmap).
     */
    fun decodeQrFromBitmap(bitmap: Bitmap): String? {
        val scaled = downscaleIfNeeded(bitmap, maxDim = 1200)
        return try {
            val width = scaled.width
            val height = scaled.height
            val pixels = IntArray(width * height)
            scaled.getPixels(pixels, 0, width, 0, 0, width, height)
            val source = RGBLuminanceSource(width, height, pixels)
            tryDecodeLuminanceSource(buildReader(), source)
        } catch (_: Exception) {
            null
        } finally {
            if (scaled !== bitmap) {
                scaled.recycle()
            }
        }
    }

    /**
     * Loads an image from a ContentResolver URI (e.g. Photo Picker) and decodes any QR code inside it.
     */
    fun decodeQrFromUri(context: Context, uri: Uri): String? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val maxSide = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxSide / sampleSize > 1600) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bmp = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            } ?: return@runCatching null
            try {
                decodeQrFromBitmap(bmp)
            } finally {
                bmp.recycle()
            }
        }.getOrNull()
    }

    private fun tryDecodeLuminanceSource(
        reader: MultiFormatReader,
        source: com.google.zxing.LuminanceSource
    ): String? {
        // Attempt 1: HybridBinarizer (best for uneven lighting / photos)
        runCatching {
            return reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
        }
        reader.reset()
        // Attempt 2: GlobalHistogramBinarizer (great for clean high-contrast screenshots)
        runCatching {
            return reader.decodeWithState(BinaryBitmap(GlobalHistogramBinarizer(source))).text
        }
        reader.reset()
        // Attempt 3: Inverted colors (white QR on dark background)
        runCatching {
            return reader.decodeWithState(BinaryBitmap(HybridBinarizer(source.invert()))).text
        }
        reader.reset()
        return null
    }

    private fun downscaleIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
