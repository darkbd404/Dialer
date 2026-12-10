package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Resolves remote icon slugs configured in the Salam Caller Admin Control Panel
 * into crisp Material 3 vector icons with instant fallback to defaults.
 */
object FeatureIconMapper {

    fun resolve(iconSlug: String?, fallback: ImageVector): ImageVector {
        val slug = iconSlug?.trim()?.lowercase().orEmpty()
        if (slug.isEmpty()) return fallback
        return when (slug) {
            "phone" -> Icons.Rounded.Call
            "wallet" -> Icons.Rounded.AccountBalanceWallet
            "globe" -> Icons.Rounded.Public
            "sliders" -> Icons.Rounded.Tune
            "bell" -> Icons.Rounded.NotificationsActive
            "lock" -> Icons.Rounded.Lock
            "shield" -> Icons.Rounded.Shield
            "wifi" -> Icons.Rounded.Wifi
            "video" -> Icons.Rounded.Videocam
            "screen" -> Icons.Rounded.ScreenShare
            "mic" -> Icons.Rounded.Mic
            "speaker" -> Icons.AutoMirrored.Rounded.VolumeUp
            "dialpad" -> Icons.Rounded.Dialpad
            "pause" -> Icons.Rounded.Pause
            "activity" -> Icons.Rounded.GraphicEq
            "contacts" -> Icons.Rounded.Contacts
            "message" -> Icons.Rounded.Sms
            "clock" -> Icons.Rounded.History
            "card" -> Icons.Rounded.AddCard
            "list" -> Icons.Rounded.ReceiptLong
            "forward" -> Icons.Rounded.PhoneForwarded
            "power" -> Icons.Rounded.PowerSettingsNew
            "download" -> Icons.Rounded.SystemUpdate
            "wrench" -> Icons.Rounded.Build
            "grid" -> Icons.Rounded.GridView
            "user" -> Icons.Rounded.Badge
            "qr" -> Icons.Rounded.QrCodeScanner
            "sparkles" -> Icons.Rounded.AutoAwesome
            "send" -> Icons.AutoMirrored.Rounded.Send
            "refresh" -> Icons.Rounded.Refresh
            "trash" -> Icons.Rounded.Block
            "music" -> Icons.Rounded.MusicNote
            else -> fallback
        }
    }
}
