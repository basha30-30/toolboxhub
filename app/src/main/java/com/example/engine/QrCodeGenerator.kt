package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class WifiEncryption(val label: String, val qrToken: String) {
    WPA("WPA / WPA2 / WPA3", "WPA"),
    WEP("WEP", "WEP"),
    NONE("Open (No Password)", "nopass"),
}

enum class QrResolutionPreset(val label: String, val sizePx: Int) {
    STANDARD("Standard (512 px)", 512),
    HD("HD (1024 px)", 1024),
    HIGH_RES("High-Res (2048 px)", 2048),
}

object QrCodeGenerator {
    const val MIN_RESOLUTION_PX = 256
    const val MAX_RESOLUTION_PX = 2048

    fun buildUrlPayload(url: String): String = url.trim()

    fun buildTextPayload(text: String): String = text.trim()

    fun buildWifiPayload(
        ssid: String,
        password: String,
        encryption: WifiEncryption,
        hidden: Boolean,
    ): String {
        val escSsid = escapeWifiField(ssid.trim())
        val escPass = if (encryption == WifiEncryption.NONE) "" else escapeWifiField(password)
        val hiddenFlag = if (hidden) "true" else "false"
        return "WIFI:T:${encryption.qrToken};S:$escSsid;P:$escPass;H:$hiddenFlag;;"
    }

    fun buildWhatsAppPayload(countryCode: String, phone: String, message: String): String {
        val digits = (countryCode + phone).filter { it.isDigit() }
        val base = "https://wa.me/$digits"
        val cleanMsg = message.trim()
        return if (cleanMsg.isEmpty()) {
            base
        } else {
            val encoded = URLEncoder.encode(cleanMsg, "UTF-8").replace("+", "%20")
            "$base?text=$encoded"
        }
    }

    fun buildEmailPayload(recipient: String, subject: String, body: String): String {
        val cleanTo = recipient.trim()
        if (cleanTo.isEmpty()) return ""
        val params = mutableListOf<String>()
        val cleanSubject = subject.trim()
        val cleanBody = body.trim()
        if (cleanSubject.isNotEmpty()) {
            params.add("subject=${URLEncoder.encode(cleanSubject, "UTF-8").replace("+", "%20")}")
        }
        if (cleanBody.isNotEmpty()) {
            params.add("body=${URLEncoder.encode(cleanBody, "UTF-8").replace("+", "%20")}")
        }
        return if (params.isEmpty()) {
            "mailto:$cleanTo"
        } else {
            "mailto:$cleanTo?${params.joinToString("&")}"
        }
    }

    /**
     * Parses a 6-digit hex color string such as "#1D4ED8" or "1d4ed8" into an opaque ARGB Int.
     * Pure Kotlin so it runs identically on Android and JVM unit tests.
     */
    fun parseHexColorOrNull(raw: String): Int? {
        val clean = raw.trim().removePrefix("#")
        if (clean.length != 6) return null
        val rgb = clean.toIntOrNull(16) ?: return null
        return (0xFF shl 24) or rgb
    }

    fun formatHexColor(argb: Int): String {
        val rgb = argb and 0x00FFFFFF
        return String.format("#%06X", rgb)
    }

    /**
     * Computes WCAG 2.1 contrast ratio between two ARGB colors (1.0 to 21.0).
     * QR scanners work reliably when contrast ratio >= 3.0.
     */
    fun contrastRatio(fgArgb: Int, bgArgb: Int): Double {
        val l1 = relativeLuminance(fgArgb)
        val l2 = relativeLuminance(bgArgb)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(argb: Int): Double {
        val r = linearizeChannel(((argb shr 16) and 0xFF) / 255.0)
        val g = linearizeChannel(((argb shr 8) and 0xFF) / 255.0)
        val b = linearizeChannel((argb and 0xFF) / 255.0)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linearizeChannel(c: Double): Double =
        if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

    fun encodeMatrix(
        content: String,
        sizePx: Int = 768,
        errorCorrection: ErrorCorrectionLevel = ErrorCorrectionLevel.M,
    ): BitMatrix {
        require(content.isNotBlank()) { "Enter content to generate a QR code." }
        val clampedSize = sizePx.coerceIn(MIN_RESOLUTION_PX, MAX_RESOLUTION_PX)
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to errorCorrection,
            EncodeHintType.MARGIN to 2,
        )
        return QRCodeWriter().encode(
            content,
            BarcodeFormat.QR_CODE,
            clampedSize,
            clampedSize,
            hints,
        )
    }

    suspend fun generateBitmap(
        content: String,
        sizePx: Int = 768,
        foregroundColor: Int = Color.BLACK,
        backgroundColor: Int = Color.WHITE,
        errorCorrection: ErrorCorrectionLevel = ErrorCorrectionLevel.M,
    ): Result<Bitmap> = withContext(Dispatchers.Default) {
        runCatching {
            val matrix = encodeMatrix(content, sizePx, errorCorrection)
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (matrix.get(x, y)) foregroundColor else backgroundColor
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        }
    }

    fun bitmapToPngBytes(bitmap: Bitmap): ByteArray = ByteArrayOutputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        out.toByteArray()
    }

    suspend fun bitmapToPngBytesAsync(bitmap: Bitmap): ByteArray = withContext(Dispatchers.Default) {
        bitmapToPngBytes(bitmap)
    }

    private fun escapeWifiField(value: String): String =
        value.replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace(":", "\\:")
            .replace("\"", "\\\"")
}
