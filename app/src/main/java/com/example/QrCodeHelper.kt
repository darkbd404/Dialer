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

    const val TAG_DOMAIN = "salam864.shop"

    sealed class ParsedSalamLink {
        data class Tag(val handle: String, val lanIp: String = "") : ParsedSalamLink()
        data class Room(val code: String) : ParsedSalamLink()
        data class DirectLanIp(val ip: String, val label: String = "") : ParsedSalamLink()
    }

    private val TAG_REGEX = Regex("^[a-z][a-z0-9_]{2,23}$")
    private val ROOM_REGEX = Regex("^[A-Z0-9]{5,12}$")
    private val IPV4_REGEX = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")

    fun isPrivateLanIpv4(raw: String?): Boolean {
        val s = raw?.trim().orEmpty()
        val m = IPV4_REGEX.matchEntire(s) ?: return false
        val o1 = m.groupValues[1].toIntOrNull() ?: return false
        val o2 = m.groupValues[2].toIntOrNull() ?: return false
        val o3 = m.groupValues[3].toIntOrNull() ?: return false
        val o4 = m.groupValues[4].toIntOrNull() ?: return false
        if (o1 !in 0..255 || o2 !in 0..255 || o3 !in 0..255 || o4 !in 1..254) return false
        return o1 == 10 ||
            (o1 == 192 && o2 == 168) ||
            (o1 == 172 && o2 in 16..31) ||
            (o1 == 169 && o2 == 254)
    }

    fun normalizeTag(raw: String): String {
        val trimmed = raw.trim().lowercase().removePrefix("@")
        val localPart = if (trimmed.contains("@")) trimmed.substringBefore("@") else trimmed
        return localPart.replace(Regex("[^a-z0-9_]"), "").take(24)
    }

    fun isValidTag(raw: String): Boolean = TAG_REGEX.matches(normalizeTag(raw))

    fun fullDomainTag(handle: String): String {
        val clean = normalizeTag(handle)
        return if (clean.isEmpty()) "" else "@$clean@$TAG_DOMAIN"
    }

    fun tagInviteUri(handle: String, lanIp: String = ""): String {
        val clean = normalizeTag(handle)
        val base = "https://$TAG_DOMAIN/tag/$clean"
        return if (isPrivateLanIpv4(lanIp)) "$base?lan=${lanIp.trim()}" else base
    }

    fun tagShareWebLink(handle: String): String {
        val clean = normalizeTag(handle)
        return "https://$TAG_DOMAIN/Salam_Caller/api.php?tag=$clean"
    }

    fun roomInviteUri(code: String): String =
        "https://$TAG_DOMAIN/room/${code.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")}"

    private fun extractLanQueryParam(text: String): String {
        val m = Regex("(?i)[?&]lan=([0-9.]{7,15})").find(text) ?: return ""
        val ip = m.groupValues[1].trim()
        return if (isPrivateLanIpv4(ip)) ip else ""
    }

    fun parseSalamPayload(raw: String?): ParsedSalamLink? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty() || text.length > 350) return null

        val lanHint = extractLanQueryParam(text)

        // https://salam864.shop/Salam_Caller/api.php?tag=<handle>(&lan=...)
        val apiTagMatch = Regex("(?i)https?://[^/]+/[^?]*[?&]tag=@?([a-z][a-z0-9_]{2,23})(?:@salam864\\.shop)?(?:&.*)?$")
            .find(text)
        if (apiTagMatch != null) {
            return ParsedSalamLink.Tag(apiTagMatch.groupValues[1].lowercase(), lanHint)
        }

        // https://salam864.shop/Salam_Caller/api.php?room=<code>
        val apiRoomMatch = Regex("(?i)https?://[^/]+/[^?]*[?&]room=([a-z0-9]{5,12})(?:&.*)?$")
            .find(text)
        if (apiRoomMatch != null) {
            return ParsedSalamLink.Room(apiRoomMatch.groupValues[1].uppercase())
        }

        // salamcaller://tag/<handle> or https://salam864.shop/tag/<handle>
        val tagUriMatch = Regex("(?i)(?:salamcaller://tag/|https?://[^/]+/tag/)@?([a-z][a-z0-9_]{2,23})(?:@salam864\\.shop)?/?(?:\\?.*)?$")
            .find(text)
        if (tagUriMatch != null) {
            return ParsedSalamLink.Tag(tagUriMatch.groupValues[1].lowercase(), lanHint)
        }

        // salamcaller://room/<code> or https://salam864.shop/room/<code>
        val roomUriMatch = Regex("(?i)(?:salamcaller://room/|https?://[^/]+/room/)([a-z0-9]{5,12})/?(?:\\?.*)?$")
            .find(text)
        if (roomUriMatch != null) {
            return ParsedSalamLink.Room(roomUriMatch.groupValues[1].uppercase())
        }

        // Direct private LAN IP for offline Wi-Fi / Hotspot calling
        if (isPrivateLanIpv4(text)) {
            return ParsedSalamLink.DirectLanIp(text)
        }

        // Direct @tag or @tag@salam864.shop or tag@salam864.shop
        if (text.startsWith("@") || text.endsWith("@$TAG_DOMAIN", ignoreCase = true)) {
            val clean = normalizeTag(text)
            if (TAG_REGEX.matches(clean)) return ParsedSalamLink.Tag(clean, lanHint)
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
