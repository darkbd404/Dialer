package com.example

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * Generates crisp ISO QR codes for @tag profiles and Secret Rooms,
 * and decodes QR codes from live Camera2 YUV frames or Gallery bitmaps.
 */
object QrCodeHelper {

    sealed class ParsedSalamLink {
        data class Tag(val handle: String) : ParsedSalamLink()
        data class Room(val code: String) : ParsedSalamLink()
    }

    private val TAG_REGEX = Regex("^[a-z][a-z0-9_]{2,23}$")
    private val ROOM_REGEX = Regex("^[A-Z0-9]{5,12}$")

    fun normalizeTag(raw: String): String =
        raw.trim().lowercase().removePrefix("@").replace(Regex("[^a-z0-9_]"), "").take(24)

    fun isValidTag(raw: String): Boolean = TAG_REGEX.matches(normalizeTag(raw))

    fun tagInviteUri(handle: String): String = "salamcaller://tag/${normalizeTag(handle)}"

    fun roomInviteUri(code: String): String =
        "salamcaller://room/${code.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")}"

    fun parseSalamPayload(raw: String?): ParsedSalamLink? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty() || text.length > 300) return null

        // salamcaller://tag/<handle> or https://salam864.shop/tag/<handle>
        val tagUriMatch = Regex("(?i)(?:salamcaller://tag/|https?://[^/]+/tag/)@?([a-z][a-z0-9_]{2,23})/?(?:\\?.*)?$")
            .find(text)
        if (tagUriMatch != null) {
            return ParsedSalamLink.Tag(tagUriMatch.groupValues[1].lowercase())
        }

        // salamcaller://room/<code> or https://salam864.shop/room/<code>
        val roomUriMatch = Regex("(?i)(?:salamcaller://room/|https?://[^/]+/room/)([a-z0-9]{5,12})/?(?:\\?.*)?$")
            .find(text)
        if (roomUriMatch != null) {
            return ParsedSalamLink.Room(roomUriMatch.groupValues[1].uppercase())
        }

        // Direct @tag handle
        if (text.startsWith("@")) {
            val clean = normalizeTag(text)
            if (TAG_REGEX.matches(clean)) return ParsedSalamLink.Tag(clean)
        }

        // Direct "ROOM:ABC123"
        if (text.startsWith("ROOM:", ignoreCase = true)) {
            val code = text.substringAfter(':').trim().uppercase()
            if (ROOM_REGEX.matches(code)) return ParsedSalamLink.Room(code)
        }

        return null
    }

    fun generateQrBitmap(
        payload: String,
        sizePx: Int = 512,
        foregroundColor: Int = Color.parseColor("#0D1B2A"),
        backgroundColor: Int = Color.WHITE
    ): Bitmap? {
        if (payload.isBlank() || sizePx <= 0) return null
        return try {
            val hints = mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to 2,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) foregroundColor else backgroundColor
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun decodeFromYuv(lumaBytes: ByteArray, width: Int, height: Int): String? {
        if (width <= 0 || height <= 0 || lumaBytes.size < width * height) return null
        return try {
            val reader = MultiFormatReader().apply {
                setHints(
                    mapOf(
                        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                        DecodeHintType.TRY_HARDER to true
                    )
                )
            }
            val src = PlanarYUVLuminanceSource(
                lumaBytes, width, height, 0, 0, width, height, false
            )
            val result = reader.decodeWithState(BinaryBitmap(HybridBinarizer(src)))
            result?.text?.trim()?.takeIf { it.isNotEmpty() }
        } catch (_: Throwable) {
            null
        }
    }

    fun decodeFromBitmap(bitmap: Bitmap): String? {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return null
        return try {
            val maxDim = 900
            val scaled = if (bitmap.width > maxDim || bitmap.height > maxDim) {
                val ratio = maxDim.toFloat() / maxOf(bitmap.width, bitmap.height).toFloat()
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }
            val w = scaled.width
            val h = scaled.height
            val pixels = IntArray(w * h)
            scaled.getPixels(pixels, 0, w, 0, 0, w, h)
            if (scaled !== bitmap) scaled.recycle()

            val reader = MultiFormatReader().apply {
                setHints(
                    mapOf(
                        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                        DecodeHintType.TRY_HARDER to true
                    )
                )
            }
            val result = reader.decodeWithState(
                BinaryBitmap(HybridBinarizer(RGBLuminanceSource(w, h, pixels)))
            )
            result?.text?.trim()?.takeIf { it.isNotEmpty() }
        } catch (_: Throwable) {
            null
        }
    }
}
