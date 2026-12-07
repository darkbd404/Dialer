package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.YuvImage
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Base64
import android.util.Log
import android.util.Size
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

/**
 * Real Android Camera2 live video & MediaProjection screen-sharing engine
 * for Salam Caller app-to-app SIP Video Calls and Screen Sharing.
 *
 * Uses adaptive JPEG scaling + persistent HTTP/2 OkHttp relay so streams work
 * seamlessly across both WiFi and Mobile Data (CGNAT) without extra TURN servers.
 */
data class IncomingMediaInvite(
    val sessionId: String,
    val callerSip: String,
    val callerDisplay: String,
    val mode: String, // "video" | "screen"
    val createdAtSec: Long
)

data class AppMediaState(
    val active: Boolean = false,
    val sessionId: String = "",
    val peerSip: String = "",
    val peerDisplay: String = "",
    val status: String = "idle", // idle | ringing | accepted | rejected | ended
    val isCaller: Boolean = false,
    val localMode: String = "off", // off | video | screen
    val peerMode: String = "off",  // off | video | screen
    val frontCamera: Boolean = true,
    val localPreviewBitmap: Bitmap? = null,
    val remoteBitmap: Bitmap? = null,
    val remoteKind: String = "video",
    val remoteFps: Float = 0f,
    val rttMs: Int = 0,
    val statusNote: String = "",
    val incomingInvite: IncomingMediaInvite? = null
)

class SipAppMediaManager(private val appContext: Context) {

    companion object {
        private const val TAG = "SALAM_MEDIA"
    }

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val _state = MutableStateFlow(AppMediaState())
    val state: StateFlow<AppMediaState> = _state.asStateFlow()

    private var onSessionEndedCallback: ((String) -> Unit)? = null
    private var onIncomingInviteCallback: ((IncomingMediaInvite) -> Unit)? = null

    fun setCallbacks(
        onIncomingInvite: (IncomingMediaInvite) -> Unit,
        onSessionEnded: (String) -> Unit
    ) {
        this.onIncomingInviteCallback = onIncomingInvite
        this.onSessionEndedCallback = onSessionEnded
    }

    private val cameraLock = Any()
    private var cameraThread: HandlerThread? = null
    private var cameraHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var cameraSession: CameraCaptureSession? = null
    private var cameraImageReader: ImageReader? = null
    private var sensorOrientation = 270
    private val cameraGen = AtomicInteger(0)

    private val screenLock = Any()
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var screenImageReader: ImageReader? = null
    private var screenThread: HandlerThread? = null
    private var screenHandler: Handler? = null
    private val screenGen = AtomicInteger(0)

    private val sessionGen = AtomicInteger(0)
    private val running = AtomicBoolean(false)
    private val pushThreadRunning = AtomicBoolean(false)
    private val pullThreadRunning = AtomicBoolean(false)
    private val txSeq = AtomicInteger(0)
    private val lastRxSeq = AtomicInteger(0)
    private val latestPendingPush = AtomicReference<PendingFrame?>(null)
    @Volatile private var lastCapturedFrameMs = 0L
    @Volatile private var lastNotifiedInviteId = ""
    @Volatile private var currentRttMs = 120

    private data class PendingFrame(
        val kind: String,
        val width: Int,
        val height: Int,
        val jpegBytes: ByteArray
    )

    private fun deviceId(): String = try {
        IPDialFeatureStore.getDeviceId(appContext).trim()
    } catch (_: Throwable) {
        ""
    }

    private fun hasCameraPermission(): Boolean {
        return try {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    private fun postApi(payload: JSONObject): JSONObject? {
        return try {
            val devId = deviceId()
            if (devId.isEmpty()) return null
            payload.put("device_id", devId)
            val req = Request.Builder()
                .url(IPDialRemoteConfigManager.API_URL)
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            val t0 = System.nanoTime()
            client.newCall(req).execute().use { resp ->
                val dt = ((System.nanoTime() - t0) / 1_000_000L).toInt().coerceAtLeast(1)
                currentRttMs = (currentRttMs * 3 + dt) / 4
                val body = resp.body?.string()?.trim().orEmpty()
                if (body.startsWith("{")) JSONObject(body) else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun formatServerError(res: JSONObject?): String {
        val raw = res?.optString("error", "")?.trim().orEmpty()
        return when {
            raw.equals("Unknown action", ignoreCase = true) ->
                "Server-e updated admin-panel API file upload kora hoyni. cPanel-e api.php upload korun."
            raw.isNotEmpty() -> raw
            !IPDialRemoteConfigManager.hasRawNetworkTransport(appContext) ->
                "No network connection. Turn on Mobile Data or WiFi."
            else ->
                "Could not connect to server. Check MB / internet connection."
        }
    }

    /**
     * Poll server for incoming SIP Video Call / Screen Share invites from other Salam Caller users.
     */
    fun pollIncomingInviteAsync(mySipUser: String, mySipServer: String) {
        if (deviceId().isBlank()) return
        Thread({
            try {
                val cur = _state.value
                val p = JSONObject().apply {
                    put("action", "media_session_poll")
                    put("sip_username", mySipUser)
                    put("sip_server", mySipServer)
                    if (cur.active && cur.sessionId.isNotBlank()) {
                        put("session_id", cur.sessionId)
                    }
                }
                val res = postApi(p) ?: return@Thread
                if (!res.optBoolean("ok", false)) return@Thread

                val incObj = res.optJSONObject("incoming")
                if (incObj != null && !_state.value.active) {
                    val sid = incObj.optString("session_id", "").trim()
                    if (sid.isNotBlank()) {
                        val invite = IncomingMediaInvite(
                            sessionId = sid,
                            callerSip = incObj.optString("caller_sip", "SIP User"),
                            callerDisplay = incObj.optString("caller_display", incObj.optString("caller_sip", "SIP User")),
                            mode = incObj.optString("mode", "video"),
                            createdAtSec = incObj.optLong("created_at", System.currentTimeMillis() / 1000L)
                        )
                        _state.update { it.copy(incomingInvite = invite) }
                        if (sid != lastNotifiedInviteId) {
                            lastNotifiedInviteId = sid
                            try { onIncomingInviteCallback?.invoke(invite) } catch (_: Throwable) {}
                        }
                    }
                } else if (incObj == null && _state.value.incomingInvite != null) {
                    _state.update { it.copy(incomingInvite = null) }
                }
            } catch (_: Throwable) {}
        }, "SC-MEDIA-POLL").start()
    }

    fun startOutgoingSession(
        targetSip: String,
        targetDisplay: String,
        mySipUser: String,
        myDisplay: String,
        mode: String, // "video" | "screen"
        onResult: (ok: Boolean, errorMsg: String) -> Unit
    ) {
        val cleanTarget = targetSip.trim()
        if (cleanTarget.isEmpty()) {
            onResult(false, "Enter a SIP ID first")
            return
        }
        val cleanMode = if (mode == "screen") "screen" else "video"
        val myGen = sessionGen.incrementAndGet()
        stopAll(notifyRemote = true, stopProjectionService = (cleanMode != "screen"))
        running.set(true)

        val wantCamera = cleanMode == "video" && hasCameraPermission()
        _state.value = AppMediaState(
            active = true,
            sessionId = "",
            peerSip = cleanTarget,
            peerDisplay = targetDisplay.ifBlank { cleanTarget },
            status = "ringing",
            isCaller = true,
            localMode = if (wantCamera) "video" else "off",
            frontCamera = true,
            statusNote = if (cleanMode == "screen") "Starting Screen Share..." else "Calling SIP Video..."
        )

        if (wantCamera) {
            startCameraCapture(front = true)
        }

        Thread({
            try {
                val res = postApi(JSONObject().apply {
                    put("action", "media_session_invite")
                    put("sender_sip", mySipUser)
                    put("sender_display", myDisplay.ifBlank { mySipUser })
                    put("recipient_sip", cleanTarget)
                    put("mode", cleanMode)
                })
                if (sessionGen.get() != myGen || !running.get()) {
                    return@Thread
                }
                if (res == null || !res.optBoolean("ok", false)) {
                    val err = formatServerError(res)
                    stopAll(notifyRemote = false)
                    onResult(false, err)
                    return@Thread
                }
                val sid = res.optString("session_id", "").trim()
                if (sid.isEmpty()) {
                    stopAll(notifyRemote = false)
                    onResult(false, "Invalid session response from server")
                    return@Thread
                }
                val online = res.optBoolean("callee_online", false)
                txSeq.set(0)
                lastRxSeq.set(0)

                _state.update {
                    it.copy(
                        active = true,
                        sessionId = sid,
                        status = "ringing",
                        statusNote = if (online) "Ringing ${it.peerDisplay}..." else "Invite sent (waiting for peer)..."
                    )
                }
                startTransportLoops(sid, myGen)
                onResult(true, "")
            } catch (t: Throwable) {
                Log.e(TAG, "startOutgoingSession failed", t)
                if (sessionGen.get() == myGen) {
                    stopAll(notifyRemote = false)
                }
                onResult(false, "Could not start video session: ${t.message ?: "unexpected error"}")
            }
        }, "SC-MEDIA-INVITE").start()
    }

    /**
     * Starts an outgoing screen-share session AFTER IPDialMediaProjectionService has confirmed
     * foreground start. Immediately binds the single-use MediaProjection grant token so Android 14-16
     * never invalidates or throws SecurityException while waiting on HTTP signaling.
     */
    fun startOutgoingScreenShareSession(
        targetSip: String,
        targetDisplay: String,
        mySipUser: String,
        myDisplay: String,
        resultCode: Int,
        grantData: Intent,
        onResult: (ok: Boolean, errorMsg: String) -> Unit
    ) {
        val cleanTarget = targetSip.trim()
        if (cleanTarget.isEmpty()) {
            IPDialMediaProjectionService.stopProjection(appContext)
            onResult(false, "Enter a SIP ID first")
            return
        }

        val myGen = sessionGen.incrementAndGet()
        // IMPORTANT: keep the already-started MediaProjection foreground service alive!
        stopAll(notifyRemote = true, stopProjectionService = false)
        running.set(true)

        _state.value = AppMediaState(
            active = true,
            sessionId = "",
            peerSip = cleanTarget,
            peerDisplay = targetDisplay.ifBlank { cleanTarget },
            status = "ringing",
            isCaller = true,
            localMode = "screen",
            frontCamera = true,
            statusNote = "Preparing live screen share..."
        )

        val captureOk = startScreenShareWithGrant(resultCode, grantData)
        if (!captureOk) {
            stopAll(notifyRemote = false, stopProjectionService = true)
            onResult(false, "Unable to start screen capture on this device")
            return
        }

        _state.update { it.copy(statusNote = "Inviting ${it.peerDisplay} to view screen...") }

        Thread({
            try {
                val res = postApi(JSONObject().apply {
                    put("action", "media_session_invite")
                    put("sender_sip", mySipUser)
                    put("sender_display", myDisplay.ifBlank { mySipUser })
                    put("recipient_sip", cleanTarget)
                    put("mode", "screen")
                })
                if (sessionGen.get() != myGen || !running.get()) {
                    return@Thread
                }
                if (res == null || !res.optBoolean("ok", false)) {
                    val err = formatServerError(res)
                    stopAll(notifyRemote = false, stopProjectionService = true)
                    onResult(false, err)
                    return@Thread
                }
                val sid = res.optString("session_id", "").trim()
                if (sid.isEmpty()) {
                    stopAll(notifyRemote = false, stopProjectionService = true)
                    onResult(false, "Invalid session response from server")
                    return@Thread
                }
                val online = res.optBoolean("callee_online", false)
                txSeq.set(0)
                lastRxSeq.set(0)

                _state.update {
                    it.copy(
                        active = true,
                        sessionId = sid,
                        status = "ringing",
                        localMode = "screen",
                        statusNote = if (online) "Ringing ${it.peerDisplay} • Screen ready" else "Invite sent • Waiting for peer..."
                    )
                }
                startTransportLoops(sid, myGen)
                onResult(true, "")
            } catch (t: Throwable) {
                Log.e(TAG, "startOutgoingScreenShareSession failed", t)
                if (sessionGen.get() == myGen) {
                    stopAll(notifyRemote = false, stopProjectionService = true)
                }
                onResult(false, "Could not start screen share: ${t.message ?: "unexpected error"}")
            }
        }, "SC-MEDIA-SCREEN-INVITE").start()
    }

    fun acceptIncomingInvite(
        invite: IncomingMediaInvite,
        startMyCamera: Boolean,
        onResult: (ok: Boolean, err: String) -> Unit
    ) {
        val myGen = sessionGen.incrementAndGet()
        stopAll(notifyRemote = false)
        running.set(true)
        val initialMyMode = if (startMyCamera && invite.mode == "video" && hasCameraPermission()) "video" else "off"
        _state.value = AppMediaState(
            active = true,
            sessionId = invite.sessionId,
            peerSip = invite.callerSip,
            peerDisplay = invite.callerDisplay.ifBlank { invite.callerSip },
            status = "accepted",
            isCaller = false,
            localMode = initialMyMode,
            peerMode = invite.mode,
            frontCamera = true,
            statusNote = "Connected • Live",
            incomingInvite = null
        )

        if (initialMyMode == "video") {
            startCameraCapture(front = true)
        }

        Thread({
            try {
                val res = postApi(JSONObject().apply {
                    put("action", "media_session_respond")
                    put("session_id", invite.sessionId)
                    put("decision", "accept")
                    put("mode", initialMyMode)
                    put("sip_username", IPDialFeatureStore.getSipUser(appContext))
                    put("sip_server", IPDialFeatureStore.getSipServer(appContext))
                })
                if (sessionGen.get() != myGen || !running.get()) {
                    return@Thread
                }
                if (res == null || !res.optBoolean("ok", false)) {
                    stopAll(notifyRemote = false)
                    onResult(false, "Session already ended")
                    return@Thread
                }
                txSeq.set(0)
                lastRxSeq.set(0)
                startTransportLoops(invite.sessionId, myGen)
                onResult(true, "")
            } catch (t: Throwable) {
                Log.e(TAG, "acceptIncomingInvite failed", t)
                if (sessionGen.get() == myGen) {
                    stopAll(notifyRemote = false)
                }
                onResult(false, "Unable to accept invite")
            }
        }, "SC-MEDIA-ACCEPT").start()
    }

    fun rejectIncomingInvite(invite: IncomingMediaInvite) {
        _state.update { it.copy(incomingInvite = null) }
        Thread({
            try {
                postApi(JSONObject().apply {
                    put("action", "media_session_respond")
                    put("session_id", invite.sessionId)
                    put("decision", "reject")
                    put("sip_username", IPDialFeatureStore.getSipUser(appContext))
                    put("sip_server", IPDialFeatureStore.getSipServer(appContext))
                })
            } catch (_: Throwable) {}
        }, "SC-MEDIA-REJECT").start()
    }

    fun toggleLocalCamera(enable: Boolean) {
        val cur = _state.value
        if (!cur.active) return
        if (enable) {
            if (!hasCameraPermission()) return
            stopScreenShareInternal(stopService = true)
            _state.update { it.copy(localMode = "video") }
            startCameraCapture(front = cur.frontCamera)
            sendModeUpdate(cur.sessionId, "video")
        } else {
            stopCameraInternal()
            _state.update { it.copy(localMode = "off", localPreviewBitmap = null) }
            sendModeUpdate(cur.sessionId, "off")
        }
    }

    fun switchCamera() {
        val cur = _state.value
        if (!cur.active || cur.localMode != "video") return
        val nextFront = !cur.frontCamera
        _state.update { it.copy(frontCamera = nextFront) }
        stopCameraInternal()
        startCameraCapture(front = nextFront)
    }

    fun startScreenShareWithGrant(resultCode: Int, data: Intent): Boolean {
        val cur = _state.value
        if (!cur.active) return false
        return try {
            stopCameraInternal()
            // Keep foreground service running while replacing any previous projection
            stopScreenShareInternal(stopService = false)

            val mpm = appContext.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
                ?: return false
            val projection = try {
                mpm.getMediaProjection(resultCode, data)
            } catch (t: Throwable) {
                Log.e(TAG, "getMediaProjection failed", t)
                null
            } ?: return false

            val myScreenGen = screenGen.incrementAndGet()
            val st = HandlerThread("SC-SCREEN-CAP").apply { start() }
            val sh = Handler(st.looper)

            synchronized(screenLock) {
                mediaProjection = projection
                screenThread = st
                screenHandler = sh
            }

            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    if (screenGen.get() != myScreenGen) return
                    stopScreenShareInternal(stopService = true)
                    val s = _state.value
                    if (s.active && s.localMode == "screen") {
                        _state.update { it.copy(localMode = "off", localPreviewBitmap = null, statusNote = "Screen sharing stopped") }
                        sendModeUpdate(s.sessionId, "off")
                    }
                }
            }, sh)

            // Safe on Android 7–16 with ApplicationContext (never calls deprecated WindowManager.defaultDisplay)
            val dm = appContext.resources.displayMetrics
            val rawW = if (dm.widthPixels > 0) dm.widthPixels else 720
            val rawH = if (dm.heightPixels > 0) dm.heightPixels else 1280
            val density = if (dm.densityDpi > 0) dm.densityDpi else 320

            val cellular = SipHdAudioEngine.isCellularActive(appContext)
            val maxDim = if (cellular) 720f else 900f
            val scale = (maxDim / maxOf(rawW, rawH).toFloat()).coerceAtMost(1f)
            val capW = ((rawW * scale).toInt() and 0xFFFE).coerceAtLeast(240)
            val capH = ((rawH * scale).toInt() and 0xFFFE).coerceAtLeast(240)

            val reader = ImageReader.newInstance(capW, capH, PixelFormat.RGBA_8888, 2)
            synchronized(screenLock) {
                screenImageReader = reader
            }

            reader.setOnImageAvailableListener({ ir ->
                var img: Image? = null
                try {
                    if (screenGen.get() != myScreenGen || !running.get()) return@setOnImageAvailableListener
                    img = ir.acquireLatestImage() ?: return@setOnImageAvailableListener
                    val now = System.currentTimeMillis()
                    val minInterval = if (SipHdAudioEngine.isCellularActive(appContext)) 360L else 240L
                    if (now - lastCapturedFrameMs < minInterval) return@setOnImageAvailableListener
                    lastCapturedFrameMs = now

                    val planes = img.planes
                    if (planes.isEmpty()) return@setOnImageAvailableListener
                    val plane = planes[0]
                    val buf = plane.buffer ?: return@setOnImageAvailableListener
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    if (pixelStride <= 0 || rowStride <= 0) return@setOnImageAvailableListener

                    val imgW = img.width.coerceAtMost(capW)
                    val imgH = img.height.coerceAtMost(capH)
                    if (imgW <= 0 || imgH <= 0) return@setOnImageAvailableListener

                    val cropped = rgbaPlaneToBitmapSafe(buf, imgW, imgH, pixelStride, rowStride)
                        ?: return@setOnImageAvailableListener

                    val quality = adaptiveJpegQuality(isScreen = true)
                    val baos = ByteArrayOutputStream()
                    cropped.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    val bytes = baos.toByteArray()
                    if (bytes.size in 128..155_000) {
                        latestPendingPush.set(PendingFrame("screen", imgW, imgH, bytes))
                    }

                    val thumbW = (imgW / 3).coerceAtLeast(90)
                    val thumbH = (imgH / 3).coerceAtLeast(120)
                    val thumb = Bitmap.createScaledBitmap(cropped, thumbW, thumbH, false)
                    if (thumb !== cropped) {
                        cropped.recycle()
                    }
                    if (screenGen.get() == myScreenGen && running.get()) {
                        _state.update { it.copy(localPreviewBitmap = thumb) }
                    }
                } catch (_: Throwable) {
                } finally {
                    try { img?.close() } catch (_: Throwable) {}
                }
            }, sh)

            val vd = projection.createVirtualDisplay(
                "SalamCallerScreenShare",
                capW,
                capH,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                sh
            )
            synchronized(screenLock) {
                virtualDisplay = vd
            }

            _state.update {
                it.copy(
                    localMode = "screen",
                    statusNote = if (it.status == "accepted") "Sharing screen live" else it.statusNote
                )
            }
            if (cur.sessionId.isNotBlank()) {
                sendModeUpdate(cur.sessionId, "screen")
            }
            true
        } catch (t: Throwable) {
            Log.e(TAG, "startScreenShareWithGrant failed", t)
            stopScreenShareInternal(stopService = true)
            false
        }
    }

    /**
     * Copies an RGBA_8888 ImageReader plane safely even on GPUs whose final row omits
     * trailing rowStride padding (preventing "Buffer not large enough for pixels").
     */
    private fun rgbaPlaneToBitmapSafe(
        buf: ByteBuffer,
        width: Int,
        height: Int,
        pixelStride: Int,
        rowStride: Int
    ): Bitmap? {
        buf.rewind()
        val rowBytes = width * pixelStride
        val rowPadding = (rowStride - rowBytes).coerceAtLeast(0)
        if (pixelStride == 4 && rowPadding == 0 && buf.remaining() >= width * height * 4) {
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bmp.copyPixelsFromBuffer(buf)
            return bmp
        }
        val paddedW = width + rowPadding / pixelStride
        if (pixelStride == 4 && buf.remaining() >= paddedW * height * 4) {
            val rawBmp = Bitmap.createBitmap(paddedW, height, Bitmap.Config.ARGB_8888)
            rawBmp.copyPixelsFromBuffer(buf)
            return if (paddedW != width) {
                val cropped = Bitmap.createBitmap(rawBmp, 0, 0, width, height)
                if (cropped !== rawBmp) rawBmp.recycle()
                cropped
            } else {
                rawBmp
            }
        }
        // Row-by-row copy fallback (guaranteed safe regardless of trailing padding)
        val packed = ByteArray(width * height * 4)
        val rowScratch = ByteArray(rowBytes)
        val limit = buf.limit()
        var dstOff = 0
        for (r in 0 until height) {
            val srcOff = r * rowStride
            if (srcOff + rowBytes > limit) break
            buf.position(srcOff)
            buf.get(rowScratch, 0, rowBytes)
            if (pixelStride == 4) {
                System.arraycopy(rowScratch, 0, packed, dstOff, width * 4)
                dstOff += width * 4
            } else {
                var s = 0
                for (c in 0 until width) {
                    packed[dstOff++] = rowScratch[s]
                    packed[dstOff++] = rowScratch[s + 1]
                    packed[dstOff++] = rowScratch[s + 2]
                    packed[dstOff++] = if (pixelStride >= 4) rowScratch[s + 3] else 0xFF.toByte()
                    s += pixelStride
                }
            }
        }
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bmp.copyPixelsFromBuffer(ByteBuffer.wrap(packed))
        return bmp
    }

    fun stopScreenShare() {
        val cur = _state.value
        stopScreenShareInternal(stopService = true)
        if (cur.active) {
            _state.update { it.copy(localMode = "off", localPreviewBitmap = null) }
            sendModeUpdate(cur.sessionId, "off")
        }
    }

    private fun sendModeUpdate(sessionId: String, mode: String) {
        if (sessionId.isBlank()) return
        Thread({
            try {
                postApi(JSONObject().apply {
                    put("action", "media_session_respond")
                    put("session_id", sessionId)
                    put("decision", "set_mode")
                    put("mode", mode)
                })
            } catch (_: Throwable) {}
        }, "SC-MEDIA-MODE").start()
    }

    fun stopAll(notifyRemote: Boolean = true, reason: String = "", stopProjectionService: Boolean = true) {
        val snap = _state.value
        val sid = snap.sessionId
        val wasActive = snap.active
        running.set(false)
        latestPendingPush.set(null)
        stopCameraInternal()
        stopScreenShareInternal(stopService = stopProjectionService)
        _state.value = AppMediaState(incomingInvite = if (wasActive) null else snap.incomingInvite)

        if (notifyRemote && sid.isNotBlank()) {
            Thread({
                try {
                    postApi(JSONObject().apply {
                        put("action", "media_session_respond")
                        put("session_id", sid)
                        put("decision", "end")
                    })
                } catch (_: Throwable) {}
            }, "SC-MEDIA-END").start()
        }
        if (wasActive && reason.isNotBlank()) {
            try { onSessionEndedCallback?.invoke(reason) } catch (_: Throwable) {}
        }
    }

    private fun adaptiveJpegQuality(isScreen: Boolean): Int {
        val cell = SipHdAudioEngine.isCellularActive(appContext)
        val rtt = currentRttMs
        return when {
            isScreen && rtt < 180 && !cell -> 62
            isScreen && rtt < 350 -> 50
            isScreen -> 38
            rtt < 160 && !cell -> 56
            rtt < 320 -> 46
            else -> 34
        }
    }

    private fun pickBestYuvSize(chars: CameraCharacteristics, cellular: Boolean): Size {
        val targetW = if (cellular) 320 else 480
        val targetH = if (cellular) 240 else 360
        return try {
            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val sizes = map?.getOutputSizes(ImageFormat.YUV_420_888)
            if (sizes.isNullOrEmpty()) return Size(640, 480)
            // Prefer low/medium resolution sizes <= 640x480 for fast smooth mobile video
            val candidates = sizes.filter { it.width in 160..720 && it.height in 120..720 }
            val pool = if (candidates.isNotEmpty()) candidates else sizes.toList()
            pool.minByOrNull { abs(it.width - targetW) + abs(it.height - targetH) } ?: Size(640, 480)
        } catch (_: Throwable) {
            Size(640, 480)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startCameraCapture(front: Boolean) {
        if (!hasCameraPermission()) {
            _state.update { it.copy(localMode = "off") }
            return
        }
        try {
            val cm = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
            val ids = try { cm.cameraIdList } catch (_: Throwable) { emptyArray() }
            if (ids.isEmpty()) return

            val targetFacing = if (front) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
            var chosenId: String? = null
            var chosenChars: CameraCharacteristics? = null
            var isActuallyFront = front
            for (id in ids) {
                val chars = try { cm.getCameraCharacteristics(id) } catch (_: Throwable) { continue }
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                if (facing == targetFacing) {
                    chosenId = id
                    chosenChars = chars
                    sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: (if (front) 270 else 90)
                    isActuallyFront = (facing == CameraCharacteristics.LENS_FACING_FRONT)
                    break
                }
            }
            if (chosenId == null) {
                chosenId = ids[0]
                chosenChars = cm.getCameraCharacteristics(chosenId)
                val facing = chosenChars.get(CameraCharacteristics.LENS_FACING)
                isActuallyFront = (facing == CameraCharacteristics.LENS_FACING_FRONT)
                sensorOrientation = chosenChars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
            }
            val camId = chosenId
            val chars = chosenChars ?: return
            val mirrorFront = isActuallyFront
            val afModes = chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: IntArray(0)
            val supportsContinuousVideoAf = afModes.contains(CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)

            val myCamGen = cameraGen.incrementAndGet()
            val ht = HandlerThread("SC-CAM-CAP").apply { start() }
            val hh = Handler(ht.looper)

            val bestSize = pickBestYuvSize(chars, SipHdAudioEngine.isCellularActive(appContext))
            val reader = ImageReader.newInstance(bestSize.width, bestSize.height, ImageFormat.YUV_420_888, 2)

            synchronized(cameraLock) {
                cameraThread = ht
                cameraHandler = hh
                cameraImageReader = reader
            }

            reader.setOnImageAvailableListener({ ir ->
                var img: Image? = null
                try {
                    if (cameraGen.get() != myCamGen || !running.get()) return@setOnImageAvailableListener
                    img = ir.acquireLatestImage() ?: return@setOnImageAvailableListener
                    val now = System.currentTimeMillis()
                    val minGap = if (SipHdAudioEngine.isCellularActive(appContext)) 220L else 140L
                    if (now - lastCapturedFrameMs < minGap) return@setOnImageAvailableListener
                    lastCapturedFrameMs = now

                    val nv21 = yuv420ToNv21Safe(img) ?: return@setOnImageAvailableListener
                    val yuv = YuvImage(nv21, ImageFormat.NV21, img.width, img.height, null)
                    val rawOut = ByteArrayOutputStream()
                    yuv.compressToJpeg(Rect(0, 0, img.width, img.height), 72, rawOut)
                    val rawBytes = rawOut.toByteArray()
                    val rawBmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                        ?: return@setOnImageAvailableListener

                    val matrix = Matrix().apply {
                        if (sensorOrientation != 0) postRotate(sensorOrientation.toFloat())
                        if (mirrorFront) postScale(-1f, 1f)
                    }
                    val rotated = Bitmap.createBitmap(rawBmp, 0, 0, rawBmp.width, rawBmp.height, matrix, false)
                    if (rotated !== rawBmp) {
                        rawBmp.recycle()
                    }

                    // Keep outbound frame compact (max 420px long edge) for crisp smooth Mobile Data video
                    val maxEdge = if (SipHdAudioEngine.isCellularActive(appContext)) 320f else 440f
                    val longest = maxOf(rotated.width, rotated.height).toFloat()
                    val outBmp = if (longest > maxEdge) {
                        val sc = maxEdge / longest
                        val sw = (rotated.width * sc).toInt().coerceAtLeast(120)
                        val sh = (rotated.height * sc).toInt().coerceAtLeast(120)
                        val scaled = Bitmap.createScaledBitmap(rotated, sw, sh, true)
                        if (scaled !== rotated) rotated.recycle()
                        scaled
                    } else {
                        rotated
                    }

                    val q = adaptiveJpegQuality(isScreen = false)
                    val jpgOut = ByteArrayOutputStream()
                    outBmp.compress(Bitmap.CompressFormat.JPEG, q, jpgOut)
                    val finalBytes = jpgOut.toByteArray()
                    if (finalBytes.size in 128..140_000) {
                        latestPendingPush.set(PendingFrame("video", outBmp.width, outBmp.height, finalBytes))
                    }
                    if (cameraGen.get() == myCamGen && running.get()) {
                        _state.update { it.copy(localPreviewBitmap = outBmp) }
                    }
                } catch (_: Throwable) {
                } finally {
                    try { img?.close() } catch (_: Throwable) {}
                }
            }, hh)

            cm.openCamera(camId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    try {
                        val surface = synchronized(cameraLock) {
                            if (cameraGen.get() != myCamGen || !running.get() || _state.value.localMode != "video") {
                                try { camera.close() } catch (_: Throwable) {}
                                return
                            }
                            cameraDevice = camera
                            cameraImageReader?.surface
                        } ?: run {
                            try { camera.close() } catch (_: Throwable) {}
                            return
                        }
                        if (!surface.isValid) {
                            try { camera.close() } catch (_: Throwable) {}
                            return
                        }
                        val reqBuilder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                            addTarget(surface)
                            if (supportsContinuousVideoAf) {
                                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
                            }
                        }
                        @Suppress("DEPRECATION")
                        camera.createCaptureSession(
                            listOf(surface),
                            object : CameraCaptureSession.StateCallback() {
                                override fun onConfigured(session: CameraCaptureSession) {
                                    try {
                                        synchronized(cameraLock) {
                                            if (cameraGen.get() != myCamGen || !running.get()) {
                                                try { session.close() } catch (_: Throwable) {}
                                                return
                                            }
                                            cameraSession = session
                                        }
                                        session.setRepeatingRequest(reqBuilder.build(), null, hh)
                                    } catch (_: Throwable) {}
                                }

                                override fun onConfigureFailed(session: CameraCaptureSession) {
                                    try { session.close() } catch (_: Throwable) {}
                                }
                            },
                            hh
                        )
                    } catch (t: Throwable) {
                        Log.e(TAG, "Camera onOpened setup failed", t)
                        try { camera.close() } catch (_: Throwable) {}
                    }
                }

                override fun onDisconnected(camera: CameraDevice) {
                    try { camera.close() } catch (_: Throwable) {}
                    synchronized(cameraLock) {
                        if (cameraDevice === camera) cameraDevice = null
                    }
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    Log.e(TAG, "Camera onError code=$error")
                    try { camera.close() } catch (_: Throwable) {}
                    synchronized(cameraLock) {
                        if (cameraDevice === camera) cameraDevice = null
                    }
                }
            }, hh)
        } catch (t: Throwable) {
            Log.e(TAG, "startCameraCapture failed", t)
            stopCameraInternal()
        }
    }

    private fun stopCameraInternal() {
        cameraGen.incrementAndGet()
        synchronized(cameraLock) {
            try { cameraSession?.close() } catch (_: Throwable) {}
            cameraSession = null
            try { cameraDevice?.close() } catch (_: Throwable) {}
            cameraDevice = null
            try { cameraImageReader?.close() } catch (_: Throwable) {}
            cameraImageReader = null
            try { cameraThread?.quitSafely() } catch (_: Throwable) {}
            cameraThread = null
            cameraHandler = null
        }
    }

    private fun stopScreenShareInternal(stopService: Boolean = true) {
        screenGen.incrementAndGet()
        synchronized(screenLock) {
            try { virtualDisplay?.release() } catch (_: Throwable) {}
            virtualDisplay = null
            try { screenImageReader?.close() } catch (_: Throwable) {}
            screenImageReader = null
            try { mediaProjection?.stop() } catch (_: Throwable) {}
            mediaProjection = null
            try { screenThread?.quitSafely() } catch (_: Throwable) {}
            screenThread = null
            screenHandler = null
        }
        if (stopService) {
            IPDialMediaProjectionService.stopProjection(appContext)
        }
    }

    private fun startTransportLoops(sessionId: String, myGen: Int) {
        if (pushThreadRunning.compareAndSet(false, true)) {
            Thread({
                try {
                    while (running.get() && sessionGen.get() == myGen && _state.value.sessionId == sessionId) {
                        val pending = latestPendingPush.getAndSet(null)
                        if (pending != null && _state.value.status == "accepted") {
                            val b64 = Base64.encodeToString(pending.jpegBytes, Base64.NO_WRAP)
                            val seq = txSeq.incrementAndGet()
                            val res = postApi(JSONObject().apply {
                                put("action", "media_frame_push")
                                put("session_id", sessionId)
                                put("kind", pending.kind)
                                put("seq", seq)
                                put("width", pending.width)
                                put("height", pending.height)
                                put("frame_b64", b64)
                            })
                            val st = res?.optString("status", "")
                            if (st == "ended" || st == "rejected") {
                                stopAll(
                                    notifyRemote = false,
                                    reason = if (st == "rejected") "Peer declined invite" else "Session ended"
                                )
                                break
                            }
                        } else {
                            Thread.sleep(90L)
                        }
                    }
                } catch (_: Throwable) {
                } finally {
                    pushThreadRunning.set(false)
                }
            }, "SC-MEDIA-TX").start()
        }

        if (pullThreadRunning.compareAndSet(false, true)) {
            Thread({
                var fpsFrames = 0
                var fpsWindowStart = System.currentTimeMillis()
                try {
                    while (running.get() && sessionGen.get() == myGen && _state.value.sessionId == sessionId) {
                        val cur = _state.value
                        val res = postApi(JSONObject().apply {
                            put("action", "media_frame_pull")
                            put("session_id", sessionId)
                            put("since_seq", lastRxSeq.get())
                        })
                        if (res != null && res.optBoolean("ok", false)) {
                            val st = res.optString("status", cur.status)
                            val peerMode = res.optString("peer_mode", cur.peerMode)
                            if (st == "rejected") {
                                stopAll(notifyRemote = false, reason = "Video/Screen invite declined")
                                break
                            }
                            if (st == "ended") {
                                stopAll(notifyRemote = false, reason = "Peer ended video/screen share")
                                break
                            }
                            var newBmp: Bitmap? = null
                            var clearRemote = false
                            var remoteKind = cur.remoteKind
                            if (peerMode == "off") {
                                clearRemote = true
                            } else if (res.optBoolean("has_frame", false)) {
                                val seq = res.optInt("seq", 0)
                                val b64 = res.optString("frame_b64", "")
                                if (seq > lastRxSeq.get() && b64.isNotBlank() && b64.length <= 240_000) {
                                    lastRxSeq.set(seq)
                                    val raw = try { Base64.decode(b64, Base64.DEFAULT) } catch (_: Throwable) { null }
                                    if (raw != null && raw.isNotEmpty()) {
                                        val bmp = try {
                                            BitmapFactory.decodeByteArray(raw, 0, raw.size)
                                        } catch (_: Throwable) {
                                            null
                                        }
                                        if (bmp != null && !bmp.isRecycled && bmp.width > 0 && bmp.height > 0) {
                                            newBmp = bmp
                                            remoteKind = res.optString("kind", peerMode)
                                            fpsFrames++
                                        }
                                    }
                                }
                            }
                            val now = System.currentTimeMillis()
                            var fps = cur.remoteFps
                            if (now - fpsWindowStart >= 2000L) {
                                fps = (fpsFrames * 1000f) / (now - fpsWindowStart).coerceAtLeast(1L)
                                fpsFrames = 0
                                fpsWindowStart = now
                            }
                            _state.update { latest ->
                                val note = when {
                                    st == "ringing" -> "Ringing ${latest.peerDisplay}..."
                                    peerMode == "screen" -> "Viewing peer's screen"
                                    peerMode == "video" -> "Live SIP Video"
                                    latest.localMode == "screen" -> "Sharing your screen live"
                                    latest.localMode == "video" -> "Connected • Peer camera off"
                                    else -> "Connected"
                                }
                                latest.copy(
                                    status = st,
                                    peerMode = peerMode,
                                    remoteBitmap = when {
                                        clearRemote -> null
                                        newBmp != null -> newBmp
                                        else -> latest.remoteBitmap
                                    },
                                    remoteKind = remoteKind,
                                    remoteFps = fps,
                                    rttMs = currentRttMs,
                                    statusNote = note
                                )
                            }
                        }
                        val sleepMs = if (_state.value.status == "ringing") 900L else 120L
                        Thread.sleep(sleepMs)
                    }
                } catch (_: Throwable) {
                } finally {
                    pullThreadRunning.set(false)
                }
            }, "SC-MEDIA-RX").start()
        }
    }

    private fun yuv420ToNv21Safe(image: Image): ByteArray? {
        val planes = image.planes
        if (planes.size < 3) return null
        val width = image.width
        val height = image.height
        if (width <= 0 || height <= 0 || (width and 1) != 0 || (height and 1) != 0) return null
        val ySize = width * height
        val uvSize = ySize / 4
        val nv21 = ByteArray(ySize + uvSize * 2)

        val yPlane = planes[0]
        val uPlane = planes[1]
        val vPlane = planes[2]

        val yBuf = yPlane.buffer ?: return null
        val uBuf = uPlane.buffer ?: return null
        val vBuf = vPlane.buffer ?: return null
        yBuf.rewind()
        uBuf.rewind()
        vBuf.rewind()

        val yRowStride = yPlane.rowStride
        val yPixelStride = yPlane.pixelStride
        val yLimit = yBuf.limit()
        var pos = 0
        if (yRowStride == width && yPixelStride == 1 && yLimit >= ySize) {
            yBuf.get(nv21, 0, ySize)
            pos = ySize
        } else {
            val row = ByteArray(yRowStride.coerceAtLeast(width))
            for (r in 0 until height) {
                val off = r * yRowStride
                val readLen = minOf(width * yPixelStride, yLimit - off).coerceAtLeast(0)
                if (readLen <= 0) break
                yBuf.position(off)
                if (yPixelStride == 1) {
                    val copyLen = minOf(width, readLen)
                    yBuf.get(nv21, pos, copyLen)
                    pos += width
                } else {
                    yBuf.get(row, 0, minOf(row.size, readLen))
                    for (c in 0 until width) {
                        val idx = c * yPixelStride
                        nv21[pos++] = if (idx < readLen) row[idx] else 0
                    }
                }
            }
            pos = ySize
        }

        val chromaH = height / 2
        val chromaW = width / 2
        val vRowStride = vPlane.rowStride
        val uRowStride = uPlane.rowStride
        val vPixelStride = vPlane.pixelStride
        val uPixelStride = uPlane.pixelStride
        val vLimit = vBuf.limit()
        val uLimit = uBuf.limit()

        for (r in 0 until chromaH) {
            val vRowBase = r * vRowStride
            val uRowBase = r * uRowStride
            for (c in 0 until chromaW) {
                val vIdx = vRowBase + c * vPixelStride
                val uIdx = uRowBase + c * uPixelStride
                nv21[pos++] = if (vIdx in 0 until vLimit) vBuf.get(vIdx) else 128.toByte()
                nv21[pos++] = if (uIdx in 0 until uLimit) uBuf.get(uIdx) else 128.toByte()
            }
        }
        return nv21
    }
}
