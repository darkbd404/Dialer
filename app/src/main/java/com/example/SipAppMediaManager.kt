package com.example

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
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
import android.util.DisplayMetrics
import android.view.WindowManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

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

    private var cameraThread: HandlerThread? = null
    private var cameraHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var cameraSession: CameraCaptureSession? = null
    private var cameraImageReader: ImageReader? = null
    private var sensorOrientation = 270

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var screenImageReader: ImageReader? = null
    private var screenThread: HandlerThread? = null
    private var screenHandler: Handler? = null

    private val running = AtomicBoolean(false)
    private val pushThreadRunning = AtomicBoolean(false)
    private val pullThreadRunning = AtomicBoolean(false)
    private val txSeq = AtomicInteger(0)
    private val lastRxSeq = AtomicInteger(0)
    private val latestPendingPush = AtomicReference<PendingFrame?>(null)
    private var lastCapturedFrameMs = 0L
    private var lastNotifiedInviteId = ""
    @Volatile private var currentRttMs = 120

    private data class PendingFrame(
        val kind: String,
        val width: Int,
        val height: Int,
        val jpegBytes: ByteArray
    )

    private fun deviceId(): String = IPDialFeatureStore.getDeviceId(appContext).trim()

    private fun postApi(payload: JSONObject): JSONObject? {
        return try {
            payload.put("device_id", deviceId())
            val req = Request.Builder()
                .url(IPDialRemoteConfigManager.API_URL)
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            val t0 = System.nanoTime()
            client.newCall(req).execute().use { resp ->
                val dt = ((System.nanoTime() - t0) / 1_000_000L).toInt().coerceAtLeast(1)
                currentRttMs = (currentRttMs * 3 + dt) / 4
                val body = resp.body?.string().orEmpty()
                if (body.startsWith("{")) JSONObject(body) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Poll server for incoming SIP Video Call / Screen Share invites from other Salam Caller users.
     */
    fun pollIncomingInviteAsync(mySipUser: String, mySipServer: String) {
        if (deviceId().isBlank()) return
        Thread({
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
                    _state.value = _state.value.copy(incomingInvite = invite)
                    if (sid != lastNotifiedInviteId) {
                        lastNotifiedInviteId = sid
                        onIncomingInviteCallback?.invoke(invite)
                    }
                }
            } else if (incObj == null && _state.value.incomingInvite != null) {
                _state.value = _state.value.copy(incomingInvite = null)
            }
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
        stopAll(notifyRemote = true)

        _state.value = AppMediaState(
            active = true,
            sessionId = "",
            peerSip = cleanTarget,
            peerDisplay = targetDisplay.ifBlank { cleanTarget },
            status = "ringing",
            isCaller = true,
            localMode = if (cleanMode == "video") "video" else "off",
            frontCamera = true,
            statusNote = if (cleanMode == "screen") "Inviting to Screen Share..." else "Calling SIP Video..."
        )

        Thread({
            val res = postApi(JSONObject().apply {
                put("action", "media_session_invite")
                put("sender_sip", mySipUser)
                put("sender_display", myDisplay.ifBlank { mySipUser })
                put("recipient_sip", cleanTarget)
                put("mode", cleanMode)
            })
            if (res == null || !res.optBoolean("ok", false)) {
                val err = res?.optString("error", "")?.ifBlank { null }
                    ?: "Could not start app-to-app session. Check internet connection."
                stopAll(notifyRemote = false)
                onResult(false, err)
                return@Thread
            }
            val sid = res.optString("session_id", "")
            val online = res.optBoolean("callee_online", false)
            txSeq.set(0)
            lastRxSeq.set(0)
            running.set(true)

            _state.value = _state.value.copy(
                active = true,
                sessionId = sid,
                status = "ringing",
                statusNote = if (online) "Ringing peer..." else "Sent invite (waiting for peer)..."
            )
            startTransportLoops(sid)
            if (cleanMode == "video") {
                startCameraCapture(front = true)
            }
            onResult(true, "")
        }, "SC-MEDIA-INVITE").start()
    }

    fun acceptIncomingInvite(
        invite: IncomingMediaInvite,
        startMyCamera: Boolean,
        onResult: (ok: Boolean, err: String) -> Unit
    ) {
        stopAll(notifyRemote = false)
        val initialMyMode = if (startMyCamera && invite.mode == "video") "video" else "off"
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

        Thread({
            val res = postApi(JSONObject().apply {
                put("action", "media_session_respond")
                put("session_id", invite.sessionId)
                put("decision", "accept")
                put("mode", initialMyMode)
                put("sip_username", IPDialFeatureStore.getSipUser(appContext))
                put("sip_server", IPDialFeatureStore.getSipServer(appContext))
            })
            if (res == null || !res.optBoolean("ok", false)) {
                stopAll(notifyRemote = false)
                onResult(false, "Session already ended")
                return@Thread
            }
            txSeq.set(0)
            lastRxSeq.set(0)
            running.set(true)
            startTransportLoops(invite.sessionId)
            if (initialMyMode == "video") {
                startCameraCapture(front = true)
            }
            onResult(true, "")
        }, "SC-MEDIA-ACCEPT").start()
    }

    fun rejectIncomingInvite(invite: IncomingMediaInvite) {
        _state.value = _state.value.copy(incomingInvite = null)
        Thread({
            postApi(JSONObject().apply {
                put("action", "media_session_respond")
                put("session_id", invite.sessionId)
                put("decision", "reject")
                put("sip_username", IPDialFeatureStore.getSipUser(appContext))
                put("sip_server", IPDialFeatureStore.getSipServer(appContext))
            })
        }, "SC-MEDIA-REJECT").start()
    }

    fun toggleLocalCamera(enable: Boolean) {
        val cur = _state.value
        if (!cur.active) return
        if (enable) {
            stopScreenShareInternal()
            _state.value = cur.copy(localMode = "video")
            startCameraCapture(front = cur.frontCamera)
            sendModeUpdate(cur.sessionId, "video")
        } else {
            stopCameraInternal()
            _state.value = cur.copy(localMode = "off", localPreviewBitmap = null)
            sendModeUpdate(cur.sessionId, "off")
        }
    }

    fun switchCamera() {
        val cur = _state.value
        if (!cur.active || cur.localMode != "video") return
        val nextFront = !cur.frontCamera
        _state.value = cur.copy(frontCamera = nextFront)
        stopCameraInternal()
        startCameraCapture(front = nextFront)
    }

    fun startScreenShareWithGrant(resultCode: Int, data: Intent): Boolean {
        val cur = _state.value
        if (!cur.active) return false
        return try {
            stopCameraInternal()
            stopScreenShareInternal()

            val mpm = appContext.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
                ?: return false
            val projection = mpm.getMediaProjection(resultCode, data) ?: return false
            mediaProjection = projection

            val st = HandlerThread("SC-SCREEN-CAP").apply { start() }
            val sh = Handler(st.looper)
            screenThread = st
            screenHandler = sh

            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    stopScreenShareInternal()
                    val s = _state.value
                    if (s.active && s.localMode == "screen") {
                        _state.value = s.copy(localMode = "off", localPreviewBitmap = null)
                        sendModeUpdate(s.sessionId, "off")
                    }
                }
            }, sh)

            val dm = DisplayMetrics()
            val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            @Suppress("DEPRECATION")
            wm?.defaultDisplay?.getRealMetrics(dm)
            val rawW = if (dm.widthPixels > 0) dm.widthPixels else 720
            val rawH = if (dm.heightPixels > 0) dm.heightPixels else 1280
            val density = if (dm.densityDpi > 0) dm.densityDpi else 320

            // Scale cleanly to readable bandwidth-friendly resolution (~540px short edge)
            val cellular = SipHdAudioEngine.isCellularActive(appContext)
            val maxDim = if (cellular) 760f else 960f
            val scale = (maxDim / maxOf(rawW, rawH).toFloat()).coerceAtMost(1f)
            val capW = ((rawW * scale).toInt() and 0xFFFE).coerceAtLeast(240)
            val capH = ((rawH * scale).toInt() and 0xFFFE).coerceAtLeast(240)

            val reader = ImageReader.newInstance(capW, capH, PixelFormat.RGBA_8888, 2)
            screenImageReader = reader
            reader.setOnImageAvailableListener({ ir ->
                var img: Image? = null
                try {
                    img = ir.acquireLatestImage() ?: return@setOnImageAvailableListener
                    val now = System.currentTimeMillis()
                    val minInterval = if (SipHdAudioEngine.isCellularActive(appContext)) 360L else 240L
                    if (now - lastCapturedFrameMs < minInterval) return@setOnImageAvailableListener
                    lastCapturedFrameMs = now

                    val plane = img.planes[0]
                    val buf = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * capW
                    val paddedW = capW + rowPadding / pixelStride

                    val rawBmp = Bitmap.createBitmap(paddedW, capH, Bitmap.Config.ARGB_8888)
                    rawBmp.copyPixelsFromBuffer(buf)
                    val cropped = if (paddedW != capW) {
                        Bitmap.createBitmap(rawBmp, 0, 0, capW, capH).also { rawBmp.recycle() }
                    } else {
                        rawBmp
                    }

                    val quality = adaptiveJpegQuality(isScreen = true)
                    val baos = ByteArrayOutputStream()
                    cropped.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    val bytes = baos.toByteArray()
                    if (bytes.size <= 155_000) {
                        latestPendingPush.set(PendingFrame("screen", capW, capH, bytes))
                    }
                    // Tiny thumbnail for local PiP indicator
                    val thumb = Bitmap.createScaledBitmap(cropped, (capW / 3).coerceAtLeast(90), (capH / 3).coerceAtLeast(120), false)
                    cropped.recycle()
                    _state.value = _state.value.copy(localPreviewBitmap = thumb)
                } catch (_: Throwable) {
                } finally {
                    try { img?.close() } catch (_: Exception) {}
                }
            }, sh)

            virtualDisplay = projection.createVirtualDisplay(
                "SalamCallerScreenShare",
                capW,
                capH,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                sh
            )

            _state.value = _state.value.copy(
                localMode = "screen",
                statusNote = "Sharing screen live"
            )
            sendModeUpdate(cur.sessionId, "screen")
            true
        } catch (_: Exception) {
            stopScreenShareInternal()
            false
        }
    }

    fun stopScreenShare() {
        val cur = _state.value
        stopScreenShareInternal()
        if (cur.active) {
            _state.value = cur.copy(localMode = "off", localPreviewBitmap = null)
            sendModeUpdate(cur.sessionId, "off")
        }
    }

    private fun sendModeUpdate(sessionId: String, mode: String) {
        if (sessionId.isBlank()) return
        Thread({
            postApi(JSONObject().apply {
                put("action", "media_session_respond")
                put("session_id", sessionId)
                put("decision", "set_mode")
                put("mode", mode)
            })
        }, "SC-MEDIA-MODE").start()
    }

    fun stopAll(notifyRemote: Boolean = true, reason: String = "") {
        val sid = _state.value.sessionId
        val wasActive = _state.value.active
        running.set(false)
        latestPendingPush.set(null)
        stopCameraInternal()
        stopScreenShareInternal()
        IPDialMediaProjectionService.stopProjection(appContext)
        _state.value = AppMediaState(incomingInvite = if (wasActive) null else _state.value.incomingInvite)

        if (notifyRemote && sid.isNotBlank()) {
            Thread({
                postApi(JSONObject().apply {
                    put("action", "media_session_respond")
                    put("session_id", sid)
                    put("decision", "end")
                })
            }, "SC-MEDIA-END").start()
        }
        if (wasActive && reason.isNotBlank()) {
            onSessionEndedCallback?.invoke(reason)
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

    @SuppressLint("MissingPermission")
    private fun startCameraCapture(front: Boolean) {
        try {
            val cm = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
            val targetFacing = if (front) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
            var chosenId: String? = null
            for (id in cm.cameraIdList) {
                val chars = cm.getCameraCharacteristics(id)
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                if (facing == targetFacing) {
                    chosenId = id
                    sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: (if (front) 270 else 90)
                    break
                }
            }
            if (chosenId == null && cm.cameraIdList.isNotEmpty()) {
                chosenId = cm.cameraIdList[0]
                sensorOrientation = cm.getCameraCharacteristics(chosenId)
                    .get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
            }
            val camId = chosenId ?: return

            val ht = HandlerThread("SC-CAM-CAP").apply { start() }
            val hh = Handler(ht.looper)
            cameraThread = ht
            cameraHandler = hh

            val capW = if (SipHdAudioEngine.isCellularActive(appContext)) 320 else 480
            val capH = if (SipHdAudioEngine.isCellularActive(appContext)) 240 else 360
            val reader = ImageReader.newInstance(capW, capH, ImageFormat.YUV_420_888, 2)
            cameraImageReader = reader

            reader.setOnImageAvailableListener({ ir ->
                var img: Image? = null
                try {
                    img = ir.acquireLatestImage() ?: return@setOnImageAvailableListener
                    val now = System.currentTimeMillis()
                    val minGap = if (SipHdAudioEngine.isCellularActive(appContext)) 220L else 140L
                    if (now - lastCapturedFrameMs < minGap) return@setOnImageAvailableListener
                    lastCapturedFrameMs = now

                    val nv21 = yuv420ToNv21(img)
                    val yuv = YuvImage(nv21, ImageFormat.NV21, img.width, img.height, null)
                    val rawOut = ByteArrayOutputStream()
                    yuv.compressToJpeg(Rect(0, 0, img.width, img.height), 72, rawOut)
                    val rawBytes = rawOut.toByteArray()
                    val rawBmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return@setOnImageAvailableListener

                    val matrix = Matrix().apply {
                        postRotate(sensorOrientation.toFloat())
                        if (front) postScale(-1f, 1f)
                    }
                    val rotated = Bitmap.createBitmap(rawBmp, 0, 0, rawBmp.width, rawBmp.height, matrix, false)
                    rawBmp.recycle()

                    val q = adaptiveJpegQuality(isScreen = false)
                    val jpgOut = ByteArrayOutputStream()
                    rotated.compress(Bitmap.CompressFormat.JPEG, q, jpgOut)
                    val finalBytes = jpgOut.toByteArray()
                    if (finalBytes.size <= 140_000) {
                        latestPendingPush.set(PendingFrame("video", rotated.width, rotated.height, finalBytes))
                    }
                    _state.value = _state.value.copy(localPreviewBitmap = rotated)
                } catch (_: Throwable) {
                } finally {
                    try { img?.close() } catch (_: Exception) {}
                }
            }, hh)

            cm.openCamera(camId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    if (!running.get() || _state.value.localMode != "video") {
                        try { camera.close() } catch (_: Exception) {}
                        return
                    }
                    cameraDevice = camera
                    try {
                        val reqBuilder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                            addTarget(reader.surface)
                            set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
                        }
                        @Suppress("DEPRECATION")
                        camera.createCaptureSession(
                            listOf(reader.surface),
                            object : CameraCaptureSession.StateCallback() {
                                override fun onConfigured(session: CameraCaptureSession) {
                                    if (!running.get()) {
                                        try { session.close() } catch (_: Exception) {}
                                        return
                                    }
                                    cameraSession = session
                                    try {
                                        session.setRepeatingRequest(reqBuilder.build(), null, hh)
                                    } catch (_: Exception) {}
                                }
                                override fun onConfigureFailed(session: CameraCaptureSession) {}
                            },
                            hh
                        )
                    } catch (_: Exception) {}
                }

                override fun onDisconnected(camera: CameraDevice) {
                    try { camera.close() } catch (_: Exception) {}
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    try { camera.close() } catch (_: Exception) {}
                }
            }, hh)
        } catch (_: Exception) {}
    }

    private fun stopCameraInternal() {
        try { cameraSession?.close() } catch (_: Exception) {}
        cameraSession = null
        try { cameraDevice?.close() } catch (_: Exception) {}
        cameraDevice = null
        try { cameraImageReader?.close() } catch (_: Exception) {}
        cameraImageReader = null
        try { cameraThread?.quitSafely() } catch (_: Exception) {}
        cameraThread = null
        cameraHandler = null
    }

    private fun stopScreenShareInternal() {
        try { virtualDisplay?.release() } catch (_: Exception) {}
        virtualDisplay = null
        try { screenImageReader?.close() } catch (_: Exception) {}
        screenImageReader = null
        try { mediaProjection?.stop() } catch (_: Exception) {}
        mediaProjection = null
        try { screenThread?.quitSafely() } catch (_: Exception) {}
        screenThread = null
        screenHandler = null
        IPDialMediaProjectionService.stopProjection(appContext)
    }

    private fun startTransportLoops(sessionId: String) {
        if (pushThreadRunning.compareAndSet(false, true)) {
            Thread({
                try {
                    while (running.get() && _state.value.sessionId == sessionId) {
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
                                stopAll(notifyRemote = false, reason = if (st == "rejected") "Peer declined invite" else "Session ended")
                                break
                            }
                        } else {
                            Thread.sleep(90L)
                        }
                    }
                } catch (_: InterruptedException) {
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
                    while (running.get() && _state.value.sessionId == sessionId) {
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
                            var decodedBmp = cur.remoteBitmap
                            var remoteKind = cur.remoteKind
                            if (peerMode == "off") {
                                decodedBmp = null
                            } else if (res.optBoolean("has_frame", false)) {
                                val seq = res.optInt("seq", 0)
                                val b64 = res.optString("frame_b64", "")
                                if (seq > lastRxSeq.get() && b64.isNotBlank()) {
                                    lastRxSeq.set(seq)
                                    val raw = try { Base64.decode(b64, Base64.DEFAULT) } catch (_: Exception) { null }
                                    if (raw != null) {
                                        val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size)
                                        if (bmp != null) {
                                            decodedBmp = bmp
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
                            val note = when {
                                st == "ringing" -> "Ringing ${cur.peerDisplay}..."
                                peerMode == "screen" -> "Viewing peer's screen"
                                peerMode == "video" -> "Live SIP Video"
                                cur.localMode == "screen" -> "Sharing your screen"
                                cur.localMode == "video" -> "Connected • Peer camera off"
                                else -> "Connected"
                            }
                            _state.value = _state.value.copy(
                                status = st,
                                peerMode = peerMode,
                                remoteBitmap = decodedBmp,
                                remoteKind = remoteKind,
                                remoteFps = fps,
                                rttMs = currentRttMs,
                                statusNote = note
                            )
                        }
                        val sleepMs = if (_state.value.status == "ringing") 900L else 120L
                        Thread.sleep(sleepMs)
                    }
                } catch (_: InterruptedException) {
                } finally {
                    pullThreadRunning.set(false)
                }
            }, "SC-MEDIA-RX").start()
        }
    }

    private fun yuv420ToNv21(image: Image): ByteArray {
        val width = image.width
        val height = image.height
        val ySize = width * height
        val uvSize = width * height / 4
        val nv21 = ByteArray(ySize + uvSize * 2)

        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer

        val yRowStride = yPlane.rowStride
        var pos = 0
        if (yRowStride == width) {
            yBuf.get(nv21, 0, ySize)
            pos = ySize
        } else {
            val row = ByteArray(yRowStride)
            for (r in 0 until height) {
                yBuf.position(r * yRowStride)
                yBuf.get(row, 0, width)
                System.arraycopy(row, 0, nv21, pos, width)
                pos += width
            }
        }

        val chromaH = height / 2
        val chromaW = width / 2
        val vRowStride = vPlane.rowStride
        val uRowStride = uPlane.rowStride
        val vPixelStride = vPlane.pixelStride
        val uPixelStride = uPlane.pixelStride

        for (r in 0 until chromaH) {
            for (c in 0 until chromaW) {
                val vIdx = r * vRowStride + c * vPixelStride
                val uIdx = r * uRowStride + c * uPixelStride
                nv21[pos++] = vBuf.get(vIdx)
                nv21[pos++] = uBuf.get(uIdx)
            }
        }
        return nv21
    }
}
