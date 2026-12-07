package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.QrCodeHelper
import com.example.ui.theme.CyanSipBright
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Full-screen live Camera2 + ZXing QR Scanner for @tag handles and Secret Rooms.
 * Includes a zero-permission Gallery Photo Picker import button and manual link/tag entry.
 */
@Composable
fun QrScannerOverlay(
    onPayloadDetected: (String) -> Unit,
    onPickFromGallery: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val hasCam = remember(context) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }
    var manualText by remember { mutableStateOf("") }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val detectedOnce = remember { AtomicBoolean(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0F18))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Main)
                        ev.changes.forEach { it.consume() }
                    }
                }
            }
    ) {
        if (hasCam && cameraError == null) {
            Camera2QrPreview(
                onError = { cameraError = it },
                onQrText = { text ->
                    if (detectedOnce.compareAndSet(false, true)) {
                        onPayloadDetected(text)
                    }
                }
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCodeScanner,
                    contentDescription = null,
                    tint = CyanSipBright,
                    modifier = Modifier.size(64.dp)
                )
                Text(
                    text = cameraError ?: "Camera permission needed to scan QR codes",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center
                )
                if (!hasCam) {
                    Button(onClick = onRequestCameraPermission, shape = CircleShape) {
                        Text("Allow Camera")
                    }
                }
            }
        }

        // Viewfinder corner reticle
        if (hasCam && cameraError == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(240.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val corner = 38.dp.toPx()
                    val stroke = 4.5.dp.toPx()
                    val c = CyanSipBright
                    // Top-left
                    drawLine(c, Offset(0f, 0f), Offset(corner, 0f), stroke, StrokeCap.Round)
                    drawLine(c, Offset(0f, 0f), Offset(0f, corner), stroke, StrokeCap.Round)
                    // Top-right
                    drawLine(c, Offset(size.width, 0f), Offset(size.width - corner, 0f), stroke, StrokeCap.Round)
                    drawLine(c, Offset(size.width, 0f), Offset(size.width, corner), stroke, StrokeCap.Round)
                    // Bottom-left
                    drawLine(c, Offset(0f, size.height), Offset(corner, size.height), stroke, StrokeCap.Round)
                    drawLine(c, Offset(0f, size.height), Offset(0f, size.height - corner), stroke, StrokeCap.Round)
                    // Bottom-right
                    drawLine(c, Offset(size.width, size.height), Offset(size.width - corner, size.height), stroke, StrokeCap.Round)
                    drawLine(c, Offset(size.width, size.height), Offset(size.width, size.height - corner), stroke, StrokeCap.Round)
                }
            }
        }

        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f)
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("qr_scanner_close")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close scanner", tint = Color.White)
                }
            }
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f)
            ) {
                Text(
                    text = "Scan @Tag or Room QR",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f)
            ) {
                IconButton(onClick = onPickFromGallery, modifier = Modifier.testTag("qr_pick_gallery")) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Import QR from gallery", tint = Color.White)
                }
            }
        }

        // Bottom manual paste / gallery card
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(16.dp),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF141B26).copy(alpha = 0.92f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Point at a Salam Caller QR code, import from gallery, or paste a @tag / room code:",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = manualText,
                        onValueChange = { manualText = it },
                        placeholder = { Text("@username or ROOM:ABC123", color = Color.White.copy(alpha = 0.45f)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = CyanSipBright,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    FilledIconButton(
                        onClick = {
                            val t = manualText.trim()
                            if (t.isNotEmpty()) {
                                val normalized = if (!t.contains("://") && !t.startsWith("@") && !t.startsWith("ROOM:", true)) {
                                    if (t.length == 6 && t.all { it.isLetterOrDigit() } && t.any { it.isDigit() }) "ROOM:$t" else "@$t"
                                } else t
                                onPayloadDetected(normalized)
                            }
                        },
                        enabled = manualText.isNotBlank(),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.ArrowForward, contentDescription = "Open")
                    }
                }
                OutlinedButton(
                    onClick = onPickFromGallery,
                    border = BorderStroke(1.dp, CyanSipBright.copy(alpha = 0.6f)),
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, tint = CyanSipBright, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Import QR Image from Gallery", color = Color.White)
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun Camera2QrPreview(
    onError: (String) -> Unit,
    onQrText: (String) -> Unit
) {
    val context = LocalContext.current
    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    var holderRef by remember { mutableStateOf<QrCameraController?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            holderRef?.close()
            holderRef = null
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                        holderRef?.close()
                        val ctrl = QrCameraController(
                            context = ctx.applicationContext,
                            onError = { msg -> mainHandler.post { onError(msg) } },
                            onQrText = { txt -> mainHandler.post { onQrText(txt) } }
                        )
                        holderRef = ctrl
                        ctrl.start(st)
                    }
                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        holderRef?.close()
                        holderRef = null
                        return true
                    }
                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                }
            }
        }
    )
}

private class QrCameraController(
    private val context: Context,
    private val onError: (String) -> Unit,
    private val onQrText: (String) -> Unit
) {
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var reader: ImageReader? = null
    private var previewSurface: Surface? = null
    private val closed = AtomicBoolean(false)
    private val lastDecodeMs = AtomicLong(0L)

    @SuppressLint("MissingPermission")
    fun start(surfaceTexture: SurfaceTexture) {
        try {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                onError("Camera permission not granted")
                return
            }
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            if (cm == null) {
                onError("Camera service unavailable")
                return
            }
            val camId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull()
            if (camId == null) {
                onError("No camera found on this device")
                return
            }

            val chars = cm.getCameraCharacteristics(camId)
            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val yuvSizes = map?.getOutputSizes(ImageFormat.YUV_420_888)
            val chosen = yuvSizes?.minByOrNull { s ->
                kotlin.math.abs(s.width * s.height - 640 * 480)
            } ?: android.util.Size(640, 480)

            surfaceTexture.setDefaultBufferSize(chosen.width, chosen.height)
            previewSurface = Surface(surfaceTexture)

            thread = HandlerThread("SC-QR-CAM").apply { start() }
            handler = Handler(thread!!.looper)

            reader = ImageReader.newInstance(chosen.width, chosen.height, ImageFormat.YUV_420_888, 2).apply {
                setOnImageAvailableListener({ ir ->
                    val img = try { ir.acquireLatestImage() } catch (_: Throwable) { null } ?: return@setOnImageAvailableListener
                    try {
                        val now = System.currentTimeMillis()
                        if (!closed.get() && now - lastDecodeMs.get() >= 260L) {
                            lastDecodeMs.set(now)
                            val plane = img.planes[0]
                            val buf = plane.buffer
                            buf.rewind()
                            val w = img.width
                            val h = img.height
                            val rowStride = plane.rowStride
                            val luma = ByteArray(w * h)
                            if (rowStride == w && buf.remaining() >= w * h) {
                                buf.get(luma, 0, w * h)
                            } else {
                                val row = ByteArray(rowStride)
                                for (r in 0 until h) {
                                    val toRead = minOf(rowStride, buf.remaining())
                                    if (toRead <= 0) break
                                    buf.get(row, 0, toRead)
                                    System.arraycopy(row, 0, luma, r * w, minOf(w, toRead))
                                }
                            }
                            val decoded = QrCodeHelper.decodeFromYuv(luma, w, h)
                            if (decoded != null) {
                                onQrText(decoded)
                            }
                        }
                    } catch (_: Throwable) {
                    } finally {
                        try { img.close() } catch (_: Throwable) {}
                    }
                }, handler)
            }

            cm.openCamera(camId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    if (closed.get()) {
                        try { camera.close() } catch (_: Throwable) {}
                        return
                    }
                    cameraDevice = camera
                    try {
                        val pSurf = previewSurface ?: return
                        val rSurf = reader?.surface ?: return
                        val reqBuilder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                            addTarget(pSurf)
                            addTarget(rSurf)
                            val afModes = chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)
                            if (afModes != null && afModes.contains(CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)) {
                                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                            }
                        }
                        @Suppress("DEPRECATION")
                        camera.createCaptureSession(
                            listOf(pSurf, rSurf),
                            object : CameraCaptureSession.StateCallback() {
                                override fun onConfigured(s: CameraCaptureSession) {
                                    if (closed.get()) return
                                    session = s
                                    try { s.setRepeatingRequest(reqBuilder.build(), null, handler) } catch (_: Throwable) {}
                                }
                                override fun onConfigureFailed(s: CameraCaptureSession) {
                                    onError("Could not configure QR camera preview")
                                }
                            },
                            handler
                        )
                    } catch (t: Throwable) {
                        onError("Camera error: ${t.message ?: "failed"}")
                    }
                }
                override fun onDisconnected(camera: CameraDevice) { close() }
                override fun onError(camera: CameraDevice, error: Int) {
                    onError("Camera unavailable (code $error). You can import a QR image from Gallery.")
                    close()
                }
            }, handler)
        } catch (t: Throwable) {
            onError("Camera error: ${t.message ?: "unavailable"}")
        }
    }

    fun close() {
        if (!closed.compareAndSet(false, true)) return
        try { session?.close() } catch (_: Throwable) {}
        try { cameraDevice?.close() } catch (_: Throwable) {}
        try { reader?.close() } catch (_: Throwable) {}
        try { previewSurface?.release() } catch (_: Throwable) {}
        try { thread?.quitSafely() } catch (_: Throwable) {}
        session = null
        cameraDevice = null
        reader = null
        previewSurface = null
        thread = null
        handler = null
    }
}
