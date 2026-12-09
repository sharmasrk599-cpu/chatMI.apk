package com.example

import com.example.data.QrCodeHelper
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeHelperTest {

    @Test
    fun generatedQrMatrix_isGenuineScannableIsoQrCode() {
        val code = "TEST8899"
        val url = QrCodeHelper.buildInviteUrl(code)
        val matrix = QrCodeHelper.generateQrBitMatrix(url, quietZoneModules = 2)
        assertNotNull("QR BitMatrix should be generated", matrix)
        matrix!!

        // Standard QR codes are at least 21x21 modules plus quiet zone
        assertTrue("QR width should be >= 25 modules", matrix.width >= 25)
        assertEquals("QR matrix should be square", matrix.width, matrix.height)

        // Render matrix scaled 8x into ARGB pixels and decode with real ZXing reader
        val scale = 8
        val w = matrix.width * scale
        val h = matrix.height * scale
        val pixels = IntArray(w * h) { idx ->
            val x = (idx % w) / scale
            val y = (idx / w) / scale
            if (matrix.get(x, y)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }

        val reader = MultiFormatReader().apply {
            setHints(
                mapOf(
                    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                    DecodeHintType.TRY_HARDER to true
                )
            )
        }
        val decoded = reader.decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(w, h, pixels)))).text
        assertEquals("https://chatmi.in/join/TEST8899", decoded)
        assertEquals(code, QrCodeHelper.extractInviteCode(decoded))
    }

    @Test
    fun decodeQrFromYuvPlane_handlesRowStridePadding() {
        val code = "CHAT9922"
        val url = QrCodeHelper.buildInviteUrl(code)
        val matrix = QrCodeHelper.generateQrBitMatrix(url, quietZoneModules = 3)!!
        val scale = 8
        val w = matrix.width * scale
        val h = matrix.height * scale
        val stride = w + 16
        val yBytes = ByteArray(stride * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val isDark = matrix.get(x / scale, y / scale)
                yBytes[y * stride + x] = if (isDark) 0x10.toByte() else 0xF0.toByte()
            }
        }

        val decoded = QrCodeHelper.decodeQrFromYuvPlane(yBytes, w, h, stride)
        assertEquals(url, decoded)
        assertEquals(code, QrCodeHelper.extractInviteCode(decoded))
    }

    @Test
    fun extractInviteCode_parsesUrlsDeepLinksAndSharedText() {
        assertEquals("ABCD1234", QrCodeHelper.extractInviteCode("abcd1234"))
        assertEquals("ABCD1234", QrCodeHelper.extractInviteCode("https://chatmi.in/join/ABCD1234"))
        assertEquals("ABCD1234", QrCodeHelper.extractInviteCode("https://www.chatmi.in/join/ABCD1234/"))
        assertEquals("ABCD1234", QrCodeHelper.extractInviteCode("https://chatmi.app/join/ABCD1234"))
        assertEquals("ABCD1234", QrCodeHelper.extractInviteCode("https://chatmi.app/join/ABCD1234/"))
        assertEquals("ABCD1234", QrCodeHelper.extractInviteCode("https://chatmi.app/join/ABCD1234?ref=qr&src=share"))
        assertEquals("ABCD1234", QrCodeHelper.extractInviteCode("chatmi://join/abcd1234"))
        assertEquals(
            "XY78PQ99",
            QrCodeHelper.extractInviteCode(
                "Join my group on Chatmi!\nInvite Code: XY78PQ99\nJoin Link: https://chatmi.in/join/XY78PQ99"
            )
        )
    }
}
