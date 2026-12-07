package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Base64
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

data class VoiceNotePlaybackState(
    val isRecording: Boolean = false,
    val recordTargetTag: String = "",
    val recordContextNote: String = "",
    val recordDurationSec: Int = 0,
    val recordAmplitude: Float = 0f,
    val isSending: Boolean = false,
    val playingNoteId: String? = null,
    val loadingNoteId: String? = null,
    val playbackProgress: Float = 0f,
    val playbackPositionSec: Int = 0,
    val playbackDurationSec: Int = 0
)

data class RecordedVoiceClip(
    val file: File,
    val durationSec: Int,
    val mimeType: String,
    val codec: String,
    val base64: String,
    val sizeBytes: Int
)

/**
 * Hardware-backed Voice Note recorder (AAC/M4A standard, AMR-NB in Low-Data mode)
 * and inline MediaPlayer with live waveform amplitude & progress state.
 */
class VoiceNoteManager(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()

    private val _state = MutableStateFlow(VoiceNotePlaybackState())
    val state: StateFlow<VoiceNotePlaybackState> = _state.asStateFlow()

    private var recorder: MediaRecorder? = null
    private var activeRecordFile: File? = null
    private var activeRecordMime: String = "audio/mp4"
    private var activeRecordCodec: String = "aac"
    private var recordStartMs: Long = 0L

    private var player: MediaPlayer? = null
    private var currentPlayingId: String? = null

    private val cacheDir: File by lazy {
        File(appContext.cacheDir, "voice_notes").apply { if (!exists()) mkdirs() }
    }

    private val meterRunnable = object : Runnable {
        override fun run() {
            val rec = synchronized(lock) { recorder } ?: return
            val elapsedSec = ((System.currentTimeMillis() - recordStartMs) / 1000L).toInt().coerceAtLeast(0)
            val amp = try {
                (rec.maxAmplitude / 26000f).coerceIn(0f, 1f)
            } catch (_: Throwable) {
                0f
            }
            _state.update {
                it.copy(
                    isRecording = true,
                    recordDurationSec = elapsedSec,
                    recordAmplitude = amp
                )
            }
            if (elapsedSec >= 60) {
                // Auto-cap at 60s to keep payload compact & fast on slow mobile networks
                onAutoCapReached?.invoke()
                return
            }
            mainHandler.postDelayed(this, 120L)
        }
    }

    var onAutoCapReached: (() -> Unit)? = null

    private val progressRunnable = object : Runnable {
        override fun run() {
            val mp = synchronized(lock) { player } ?: return
            val playing = try { mp.isPlaying } catch (_: Throwable) { false }
            if (!playing) return
            val pos = try { mp.currentPosition } catch (_: Throwable) { 0 }
            val dur = try { mp.duration.coerceAtLeast(1) } catch (_: Throwable) { 1 }
            _state.update {
                it.copy(
                    playbackProgress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                    playbackPositionSec = pos / 1000,
                    playbackDurationSec = (dur / 1000).coerceAtLeast(1)
                )
            }
            mainHandler.postDelayed(this, 160L)
        }
    }

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun startRecording(targetTag: String, contextNote: String = "", lowDataMode: Boolean = false): String? {
        if (!hasMicPermission()) {
            return "Microphone permission is required to record a voice note."
        }
        stopPlayback()
        cancelRecording()

        val ext = if (lowDataMode) "3gp" else "m4a"
        val outFile = File(cacheDir, "rec_${System.currentTimeMillis()}.$ext")
        val mr = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
        } catch (t: Throwable) {
            return "Unable to initialize recorder: ${t.message ?: "error"}"
        }

        return try {
            mr.setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
            if (lowDataMode) {
                // Ultra-lightweight AMR-NB (~12.2 kbps -> ~90 KB per minute!)
                mr.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
                mr.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
                mr.setAudioSamplingRate(8000)
                mr.setAudioEncodingBitRate(12200)
                activeRecordMime = "audio/3gpp"
                activeRecordCodec = "amr_nb"
            } else {
                // Clear wideband AAC (~24 kbps -> ~180 KB per minute!)
                mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                mr.setAudioSamplingRate(16000)
                mr.setAudioEncodingBitRate(24000)
                activeRecordMime = "audio/mp4"
                activeRecordCodec = "aac"
            }
            mr.setAudioChannels(1)
            mr.setMaxDuration(61_000)
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()

            synchronized(lock) {
                recorder = mr
                activeRecordFile = outFile
            }
            recordStartMs = System.currentTimeMillis()
            _state.update {
                it.copy(
                    isRecording = true,
                    recordTargetTag = targetTag,
                    recordContextNote = contextNote,
                    recordDurationSec = 0,
                    recordAmplitude = 0f
                )
            }
            mainHandler.removeCallbacks(meterRunnable)
            mainHandler.postDelayed(meterRunnable, 120L)
            null
        } catch (t: Throwable) {
            try { mr.release() } catch (_: Throwable) {}
            try { outFile.delete() } catch (_: Throwable) {}
            "Could not start recording: ${t.message ?: "mic busy"}"
        }
    }

    fun stopAndFinalizeRecording(): RecordedVoiceClip? {
        mainHandler.removeCallbacks(meterRunnable)
        val mr: MediaRecorder?
        val file: File?
        val mime: String
        val codec: String
        synchronized(lock) {
            mr = recorder
            file = activeRecordFile
            mime = activeRecordMime
            codec = activeRecordCodec
            recorder = null
            activeRecordFile = null
        }
        val elapsedSec = ((System.currentTimeMillis() - recordStartMs) / 1000L).toInt().coerceAtLeast(1)
        _state.update { it.copy(isRecording = false, recordAmplitude = 0f) }

        if (mr != null) {
            try { mr.stop() } catch (_: Throwable) {}
            try { mr.reset() } catch (_: Throwable) {}
            try { mr.release() } catch (_: Throwable) {}
        }
        if (file == null || !file.exists() || file.length() < 256L) {
            try { file?.delete() } catch (_: Throwable) {}
            return null
        }
        return try {
            val bytes = file.readBytes()
            if (bytes.size > 610_000) {
                file.delete()
                return null
            }
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            RecordedVoiceClip(
                file = file,
                durationSec = elapsedSec,
                mimeType = mime,
                codec = codec,
                base64 = b64,
                sizeBytes = bytes.size
            )
        } catch (_: Throwable) {
            try { file.delete() } catch (_: Throwable) {}
            null
        }
    }

    fun cancelRecording() {
        mainHandler.removeCallbacks(meterRunnable)
        val mr: MediaRecorder?
        val file: File?
        synchronized(lock) {
            mr = recorder
            file = activeRecordFile
            recorder = null
            activeRecordFile = null
        }
        if (mr != null) {
            try { mr.stop() } catch (_: Throwable) {}
            try { mr.reset() } catch (_: Throwable) {}
            try { mr.release() } catch (_: Throwable) {}
        }
        try { file?.delete() } catch (_: Throwable) {}
        _state.update {
            it.copy(
                isRecording = false,
                recordDurationSec = 0,
                recordAmplitude = 0f
            )
        }
    }

    fun setSending(sending: Boolean) {
        _state.update { it.copy(isSending = sending) }
    }

    fun setLoadingNote(noteId: String?) {
        _state.update { it.copy(loadingNoteId = noteId) }
    }

    fun getCachedNoteFile(noteId: String, codec: String): File {
        val safeId = noteId.replace(Regex("[^a-fA-F0-9]"), "").take(40)
        val ext = if (codec == "amr_nb") "3gp" else "m4a"
        return File(cacheDir, "vn_${safeId}.$ext")
    }

    fun playBase64Note(noteId: String, audioB64: String, codec: String, onError: (String) -> Unit = {}) {
        try {
            val bytes = Base64.decode(audioB64, Base64.DEFAULT)
            val file = getCachedNoteFile(noteId, codec)
            file.writeBytes(bytes)
            playFile(noteId, file, onError)
        } catch (t: Throwable) {
            setLoadingNote(null)
            onError("Unable to decode voice note: ${t.message ?: "error"}")
        }
    }

    fun playFile(noteId: String, file: File, onError: (String) -> Unit = {}) {
        if (currentPlayingId == noteId) {
            stopPlayback()
            return
        }
        stopPlayback()
        if (!file.exists() || file.length() <= 0L) {
            setLoadingNote(null)
            onError("Voice note file is empty or missing.")
            return
        }
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopPlayback()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    onError("Failed to play voice note.")
                    true
                }
                prepare()
                start()
            }
            synchronized(lock) {
                player = mp
                currentPlayingId = noteId
            }
            val durSec = (mp.duration / 1000).coerceAtLeast(1)
            _state.update {
                it.copy(
                    loadingNoteId = null,
                    playingNoteId = noteId,
                    playbackProgress = 0f,
                    playbackPositionSec = 0,
                    playbackDurationSec = durSec
                )
            }
            mainHandler.removeCallbacks(progressRunnable)
            mainHandler.postDelayed(progressRunnable, 120L)
        } catch (t: Throwable) {
            stopPlayback()
            onError("Playback error: ${t.message ?: "unsupported audio"}")
        }
    }

    fun stopPlayback() {
        mainHandler.removeCallbacks(progressRunnable)
        val mp = synchronized(lock) {
            val old = player
            player = null
            currentPlayingId = null
            old
        }
        if (mp != null) {
            try { if (mp.isPlaying) mp.stop() } catch (_: Throwable) {}
            try { mp.release() } catch (_: Throwable) {}
        }
        _state.update {
            it.copy(
                playingNoteId = null,
                loadingNoteId = null,
                playbackProgress = 0f,
                playbackPositionSec = 0,
                playbackDurationSec = 0
            )
        }
    }

    fun release() {
        cancelRecording()
        stopPlayback()
    }
}
