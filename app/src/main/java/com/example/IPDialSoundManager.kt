package com.example

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

data class SoundPresetItem(
    val id: Int,
    val title: String,
    val soundType: String,   // "ringtone" | "notification" | "both"
    val sourceType: String,  // "synth" | "url"
    val presetCode: String,
    val soundUrl: String,
    val isEnabled: Boolean,
    val isDefault: Boolean
)

data class RingtoneControlState(
    val adminLocked: Boolean = false,
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val defaultRingtoneCode: String = "synth_classic",
    val defaultNotifCode: String = "synth_chime"
)

data class SelectedSoundConfig(
    val mode: String = "preset", // "preset" | "system" | "silent"
    val code: String = "synth_classic",
    val title: String = "Classic Ring",
    val url: String = "",
    val systemUri: String = ""
)

object IPDialSoundManager {

    val defaultBuiltInPresets: List<SoundPresetItem> = listOf(
        SoundPresetItem(1, "Classic Ring", "ringtone", "synth", "synth_classic", "", true, true),
        SoundPresetItem(2, "Crystal Chime", "notification", "synth", "synth_chime", "", true, true),
        SoundPresetItem(3, "Warm Bell", "ringtone", "synth", "synth_bell", "", true, false),
        SoundPresetItem(4, "Modern Pulse", "ringtone", "synth", "synth_pulse", "", true, false),
        SoundPresetItem(5, "Quick Ping", "notification", "synth", "synth_ping", "", true, false)
    )

    @Volatile
    private var synthRunning = false
    private var synthThread: Thread? = null
    private var activeTrack: AudioTrack? = null
    private var mediaPlayer: MediaPlayer? = null
    private var activeRingtone: Ringtone? = null
    private var activePreviewKey: String = ""

    @JvmStatic
    fun parseSoundPresets(arr: JSONArray?): List<SoundPresetItem> {
        if (arr == null || arr.length() == 0) return defaultBuiltInPresets
        val list = ArrayList<SoundPresetItem>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val title = obj.optString("title", "").trim()
            if (title.isEmpty()) continue
            val enabled = obj.optBoolean("is_enabled", true)
            if (!enabled) continue
            list.add(
                SoundPresetItem(
                    id = obj.optInt("id", i + 1),
                    title = title,
                    soundType = obj.optString("sound_type", "both").ifBlank { "both" },
                    sourceType = obj.optString("source_type", "synth").ifBlank { "synth" },
                    presetCode = obj.optString("preset_code", "synth_classic").ifBlank { "synth_classic" },
                    soundUrl = obj.optString("sound_url", "").trim(),
                    isEnabled = enabled,
                    isDefault = obj.optBoolean("is_default", false)
                )
            )
        }
        return if (list.isEmpty()) defaultBuiltInPresets else list
    }

    @JvmStatic
    fun parseRingtoneControls(obj: JSONObject?): RingtoneControlState {
        if (obj == null || obj.length() == 0) return RingtoneControlState()
        return RingtoneControlState(
            adminLocked = obj.optBoolean("admin_locked", false),
            maintenanceMode = obj.optBoolean("maintenance_mode", false),
            maintenanceMessage = obj.optString(
                "maintenance_message",
                "Notification & Ringtone customization is temporarily under admin maintenance."
            ).trim(),
            defaultRingtoneCode = obj.optString("default_ringtone_code", "synth_classic").ifBlank { "synth_classic" },
            defaultNotifCode = obj.optString("default_notif_code", "synth_chime").ifBlank { "synth_chime" }
        )
    }

    @JvmStatic
    fun saveSelectedSound(
        context: Context,
        kind: String,
        code: String,
        title: String,
        mode: String,
        url: String,
        systemUri: String
    ) {
        IPDialToolsStore.setSelectedSound(context, kind, mode, code, title, url, systemUri)
    }

    @JvmStatic
    fun resolveEffectiveSound(context: Context, kind: String): SelectedSoundConfig {
        val isNotif = kind.equals("notification", ignoreCase = true)
        val presets = parseSoundPresets(IPDialToolsStore.getSoundPresetsJson(context))
        val controls = parseRingtoneControls(IPDialToolsStore.getRingtoneControlsJson(context))
        val fallbackCode = if (isNotif) controls.defaultNotifCode else controls.defaultRingtoneCode

        fun fromPresetCode(targetCode: String): SelectedSoundConfig {
            val matched = presets.firstOrNull { it.presetCode.equals(targetCode, ignoreCase = true) }
                ?: presets.firstOrNull {
                    it.soundType.equals(kind, ignoreCase = true) || it.soundType.equals("both", ignoreCase = true)
                }
                ?: presets.first()
            return SelectedSoundConfig(
                mode = "preset",
                code = matched.presetCode,
                title = matched.title,
                url = matched.soundUrl,
                systemUri = ""
            )
        }

        if (controls.adminLocked || controls.maintenanceMode) {
            return fromPresetCode(fallbackCode)
        }

        val saved = IPDialToolsStore.getSelectedSoundJson(context, kind)
        if (saved.length() == 0) {
            return fromPresetCode(fallbackCode)
        }
        val mode = saved.optString("mode", "preset").ifBlank { "preset" }
        val code = saved.optString("code", fallbackCode)
        val title = saved.optString("title", "")
        val url = saved.optString("url", "")
        val sysUri = saved.optString("system_uri", "")

        return when (mode) {
            "silent" -> SelectedSoundConfig(mode = "silent", code = "silent", title = "Silent", url = "", systemUri = "")
            "system" -> {
                if (sysUri.isNotBlank()) {
                    SelectedSoundConfig(
                        mode = "system",
                        code = "system",
                        title = title.ifBlank { "Device Sound" },
                        url = "",
                        systemUri = sysUri
                    )
                } else {
                    fromPresetCode(fallbackCode)
                }
            }
            else -> {
                val matched = presets.firstOrNull { it.presetCode.equals(code, ignoreCase = true) }
                if (matched != null) {
                    SelectedSoundConfig(
                        mode = "preset",
                        code = matched.presetCode,
                        title = matched.title,
                        url = matched.soundUrl.ifBlank { url },
                        systemUri = ""
                    )
                } else if (url.isNotBlank()) {
                    SelectedSoundConfig(mode = "preset", code = code, title = title.ifBlank { "Custom Audio" }, url = url)
                } else {
                    fromPresetCode(fallbackCode)
                }
            }
        }
    }

    @JvmStatic
    fun getNotificationSoundChannelKey(context: Context): String {
        val cfg = resolveEffectiveSound(context, "notification")
        return when (cfg.mode) {
            "silent" -> "silent"
            "system" -> "sys_" + (cfg.systemUri.hashCode().toString())
            else -> {
                val raw = cfg.code + "|" + cfg.url
                "pre_" + raw.hashCode().toString()
            }
        }
    }

    @JvmStatic
    fun getNotificationChannelSoundUri(context: Context): Uri? {
        val cfg = resolveEffectiveSound(context, "notification")
        return when (cfg.mode) {
            "silent" -> null
            "system" -> if (cfg.systemUri.isNotBlank()) Uri.parse(cfg.systemUri) else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            else -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }
    }

    @JvmStatic
    fun startIncomingRingtone(context: Context) {
        val cfg = resolveEffectiveSound(context, "ringtone")
        if (cfg.mode == "silent") return
        playSoundConfig(context, cfg, loop = true, previewKey = "incoming_ring")
    }

    @JvmStatic
    fun previewPreset(context: Context, item: SoundPresetItem, onStopped: (() -> Unit)? = null) {
        val cfg = SelectedSoundConfig(
            mode = "preset",
            code = item.presetCode,
            title = item.title,
            url = item.soundUrl,
            systemUri = ""
        )
        playSoundConfig(context, cfg, loop = false, previewKey = "preset_${item.id}_${item.presetCode}", onStopped = onStopped)
    }

    @JvmStatic
    fun previewCurrentSelection(context: Context, kind: String, onStopped: (() -> Unit)? = null) {
        val cfg = resolveEffectiveSound(context, kind)
        if (cfg.mode == "silent") {
            stopAll()
            onStopped?.invoke()
            return
        }
        playSoundConfig(context, cfg, loop = false, previewKey = "selected_$kind", onStopped = onStopped)
    }

    @JvmStatic
    fun getActivePreviewKey(): String = activePreviewKey

    @JvmStatic
    fun stopAll() {
        synthRunning = false
        activePreviewKey = ""
        try {
            synthThread?.interrupt()
        } catch (_: Exception) {}
        synthThread = null
        try {
            activeTrack?.stop()
        } catch (_: Exception) {}
        try {
            activeTrack?.release()
        } catch (_: Exception) {}
        activeTrack = null
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {}
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null
        try {
            activeRingtone?.stop()
        } catch (_: Exception) {}
        activeRingtone = null
    }

    private fun playSoundConfig(
        context: Context,
        cfg: SelectedSoundConfig,
        loop: Boolean,
        previewKey: String,
        onStopped: (() -> Unit)? = null
    ) {
        stopAll()
        activePreviewKey = previewKey
        val appCtx = context.applicationContext

        if (cfg.mode == "system" && cfg.systemUri.isNotBlank()) {
            try {
                val r = RingtoneManager.getRingtone(appCtx, Uri.parse(cfg.systemUri))
                if (r != null) {
                    activeRingtone = r
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        r.isLooping = loop
                    }
                    r.play()
                    if (!loop) {
                        Thread {
                            try { Thread.sleep(2400L) } catch (_: InterruptedException) {}
                            if (activeRingtone === r) {
                                try { r.stop() } catch (_: Exception) {}
                                activePreviewKey = ""
                                onStopped?.invoke()
                            }
                        }.start()
                    }
                    return
                }
            } catch (_: Exception) {}
        }

        if (cfg.url.isNotBlank()) {
            try {
                val mp = MediaPlayer()
                mediaPlayer = mp
                val streamType = if (loop) AudioManager.STREAM_RING else AudioManager.STREAM_MUSIC
                @Suppress("DEPRECATION")
                mp.setAudioStreamType(streamType)
                mp.setDataSource(appCtx, Uri.parse(cfg.url))
                mp.isLooping = loop
                mp.setOnPreparedListener { player ->
                    try { player.start() } catch (_: Exception) {}
                }
                mp.setOnCompletionListener {
                    if (!loop) {
                        stopAll()
                        onStopped?.invoke()
                    }
                }
                mp.setOnErrorListener { _, _, _ ->
                    playSynthAsync(cfg.code, loop, onStopped)
                    true
                }
                mp.prepareAsync()
                return
            } catch (_: Exception) {
                mediaPlayer = null
            }
        }

        playSynthAsync(cfg.code, loop, onStopped)
    }

    private fun playSynthAsync(presetCode: String, loop: Boolean, onStopped: (() -> Unit)? = null) {
        synthRunning = true
        val t = Thread({
            val sampleRate = 22050
            val pcm = buildSynthSamples(presetCode, sampleRate)
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val bufBytes = maxOf(minBuf, pcm.size * 2)
            var track: AudioTrack? = null
            try {
                track = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(if (loop) AudioAttributes.USAGE_NOTIFICATION_RINGTONE else AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(bufBytes)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()
                } else {
                    @Suppress("DEPRECATION")
                    AudioTrack(
                        if (loop) AudioManager.STREAM_RING else AudioManager.STREAM_MUSIC,
                        sampleRate,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufBytes,
                        AudioTrack.MODE_STREAM
                    )
                }
                activeTrack = track
                track.play()
                do {
                    var offset = 0
                    while (synthRunning && offset < pcm.size) {
                        val chunk = minOf(1024, pcm.size - offset)
                        val written = track.write(pcm, offset, chunk)
                        if (written <= 0) break
                        offset += written
                    }
                    if (loop && synthRunning) {
                        Thread.sleep(750L)
                    }
                } while (loop && synthRunning)
            } catch (_: Exception) {
            } finally {
                if (activePreviewKey.isNotEmpty() && !loop) {
                    activePreviewKey = ""
                }
                try { track?.stop() } catch (_: Exception) {}
                try { track?.release() } catch (_: Exception) {}
                if (activeTrack === track) activeTrack = null
                onStopped?.invoke()
            }
        }, "SC-SYNTH-AUDIO")
        synthThread = t
        t.start()
    }

    private fun buildSynthSamples(code: String, sr: Int): ShortArray {
        val normalized = code.lowercase()
        val notes: List<Triple<Double, Double, Int>> = when {
            normalized.contains("chime") -> listOf(
                Triple(523.25, 659.25, 160),
                Triple(659.25, 783.99, 160),
                Triple(783.99, 1046.50, 260)
            )
            normalized.contains("bell") -> listOf(
                Triple(880.0, 1320.0, 220),
                Triple(0.0, 0.0, 90),
                Triple(880.0, 1320.0, 320)
            )
            normalized.contains("pulse") -> listOf(
                Triple(587.33, 587.33, 120),
                Triple(0.0, 0.0, 50),
                Triple(783.99, 783.99, 120),
                Triple(0.0, 0.0, 50),
                Triple(987.77, 987.77, 210)
            )
            normalized.contains("ping") -> listOf(
                Triple(1046.50, 1567.98, 130),
                Triple(1318.51, 1975.53, 190)
            )
            else -> listOf(
                Triple(440.0, 480.0, 320),
                Triple(0.0, 0.0, 120),
                Triple(523.25, 659.25, 340)
            )
        }

        val totalSamples = notes.sumOf { (it.third * sr) / 1000 }
        val out = ShortArray(totalSamples)
        var cursor = 0
        for ((f1, f2, durMs) in notes) {
            val count = (durMs * sr) / 1000
            for (i in 0 until count) {
                if (cursor >= totalSamples) break
                val s = if (f1 <= 0.0) {
                    0
                } else {
                    val t = i.toDouble() / sr
                    val attack = minOf(1.0, i.toDouble() / (sr * 0.015))
                    val decay = exp(-2.8 * (i.toDouble() / count))
                    val wave = 0.55 * sin(2.0 * PI * f1 * t) + 0.35 * sin(2.0 * PI * f2 * t)
                    (wave * attack * decay * 22000.0).toInt().coerceIn(-32767, 32767)
                }
                out[cursor++] = s.toShort()
            }
        }
        return out
    }
}
