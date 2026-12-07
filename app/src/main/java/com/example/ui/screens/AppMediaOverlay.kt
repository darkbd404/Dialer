package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppMediaState
import com.example.IncomingMediaInvite
import com.example.ui.theme.*

/**
 * Floating incoming SIP Video Call / Screen Share invitation banner
 * shown at top of screen when another Salam Caller user sends an app-to-app invite.
 */
@Composable
fun IncomingMediaInviteBanner(
    invite: IncomingMediaInvite?,
    onAcceptVideo: (IncomingMediaInvite) -> Unit,
    onAcceptViewOnly: (IncomingMediaInvite) -> Unit,
    onDecline: (IncomingMediaInvite) -> Unit
) {
    AnimatedVisibility(
        visible = invite != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut()
    ) {
        if (invite != null) {
            val isScreen = invite.mode.equals("screen", ignoreCase = true)
            val accent = if (isScreen) CyanSip else EmeraldCall
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("incoming_media_invite_banner"),
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF131B2E),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                    shadowElevation = 12.dp
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isScreen) Icons.Rounded.ScreenShare else Icons.Rounded.Videocam,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isScreen) "Incoming Screen Share" else "Incoming SIP Video Call",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = accent
                                )
                                Text(
                                    text = invite.callerDisplay.ifBlank { invite.callerSip },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (invite.callerSip.isNotBlank() && !invite.callerSip.equals(invite.callerDisplay, true)) {
                                    Text(
                                        text = invite.callerSip,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = Color(0xFFA8B3C7),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onDecline(invite) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("decline_media_invite_btn"),
                                shape = CircleShape,
                                border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Decline")
                            }
                            if (!isScreen) {
                                OutlinedButton(
                                    onClick = { onAcceptViewOnly(invite) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("accept_media_view_only_btn"),
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                ) {
                                    Icon(Icons.Rounded.Visibility, contentDescription = "View only", modifier = Modifier.size(18.dp))
                                }
                            }
                            Button(
                                onClick = { if (isScreen) onAcceptViewOnly(invite) else onAcceptVideo(invite) },
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(48.dp)
                                    .testTag("accept_media_invite_btn"),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White)
                            ) {
                                Icon(
                                    if (isScreen) Icons.Rounded.CastConnected else Icons.Rounded.Videocam,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isScreen) "View Screen" else "Accept")
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen App-to-App SIP Video Call & Screen Share overlay (used both standalone
 * and when viewing live media without an active carrier voice screen).
 */
@Composable
fun StandaloneAppMediaOverlay(
    media: AppMediaState,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleScreenShare: () -> Unit,
    onStartVoiceCall: () -> Unit,
    onEndSession: () -> Unit
) {
    var fitScreen by remember(media.remoteKind) { mutableStateOf(media.remoteKind == "screen") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF070C17), Color(0xFF0E1B30), Color(0xFF070C17))
                )
            )
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        event.changes.forEach { it.consume() }
                    }
                }
            }
            .testTag("standalone_media_overlay")
    ) {
        // Remote Live Frame Canvas
        val remoteBmp = media.remoteBitmap
        if (remoteBmp != null && !remoteBmp.isRecycled && remoteBmp.width > 0 && remoteBmp.height > 0) {
            val imgBitmap = remember(remoteBmp) { remoteBmp.asImageBitmap() }
            Image(
                bitmap = imgBitmap,
                contentDescription = if (media.remoteKind == "screen") "Shared remote screen" else "Remote video feed",
                contentScale = if (fitScreen || media.remoteKind == "screen") ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(CircleShape)
                        .background(
                            if (media.localMode == "screen") CyanSip.copy(alpha = 0.22f)
                            else GoogleBlue.copy(alpha = 0.28f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (media.localMode == "screen") Icons.Rounded.ScreenShare else Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(46.dp)
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = media.peerDisplay.ifBlank { media.peerSip },
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = media.statusNote.ifBlank { "Connecting app-to-app stream..." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFA8C7FA)
                )
                if (media.status == "ringing") {
                    Spacer(modifier = Modifier.height(14.dp))
                    CircularProgressIndicator(
                        modifier = Modifier.size(26.dp),
                        strokeWidth = 2.5.dp,
                        color = EmeraldCallBright
                    )
                }
            }
        }

        // Top Translucent HUD
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF0A0F1A).copy(alpha = 0.78f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (media.status == "accepted") EmeraldCallBright else AmberSim2
                            )
                    )
                    Text(
                        text = buildString {
                            append(if (media.remoteKind == "screen" && media.peerMode == "screen") "SCREEN" else "SIP VIDEO")
                            if (media.status == "accepted") {
                                if (media.remoteFps > 0.2f) {
                                    append(" • ")
                                    append(String.format("%.1f fps", media.remoteFps))
                                }
                                if (media.rttMs > 0) {
                                    append(" • ${media.rttMs}ms")
                                }
                            }
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = Color.White
                    )
                }
            }

            if (remoteBmp != null) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF0A0F1A).copy(alpha = 0.78f),
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { fitScreen = !fitScreen }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (fitScreen) Icons.Rounded.Fullscreen else Icons.Rounded.FitScreen,
                            contentDescription = "Toggle Fit/Fill",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Local PiP Preview (bottom-right above controls)
        val localBmp = media.localPreviewBitmap
        if (media.localMode != "off" && localBmp != null && !localBmp.isRecycled && localBmp.width > 0 && localBmp.height > 0) {
            val localImg = remember(localBmp) { localBmp.asImageBitmap() }
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 124.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .width(104.dp)
                    .height(146.dp)
                    .clip(RoundedCornerShape(18.dp)),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.5.dp,
                    if (media.localMode == "screen") CyanSip else Color.White.copy(alpha = 0.5f)
                ),
                shadowElevation = 8.dp,
                color = Color.Black
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        bitmap = localImg,
                        contentDescription = "Local preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 6.dp),
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = if (media.localMode == "screen") "SHARING" else "YOU",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (media.localMode == "screen") CyanSip else Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // Bottom Floating Control Dock
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 18.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            color = Color(0xFF111622).copy(alpha = 0.9f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MediaDockButton(
                    icon = if (media.localMode == "video") Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                    label = "Camera",
                    active = media.localMode == "video",
                    onClick = onToggleCamera,
                    tag = "media_toggle_camera_btn"
                )
                if (media.localMode == "video") {
                    MediaDockButton(
                        icon = Icons.Rounded.Cameraswitch,
                        label = "Flip",
                        active = false,
                        onClick = onSwitchCamera,
                        tag = "media_flip_camera_btn"
                    )
                }
                MediaDockButton(
                    icon = if (media.localMode == "screen") Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare,
                    label = if (media.localMode == "screen") "Stop" else "Screen",
                    active = media.localMode == "screen",
                    activeColor = CyanSip,
                    onClick = onToggleScreenShare,
                    tag = "media_toggle_screen_btn"
                )
                MediaDockButton(
                    icon = Icons.Rounded.Call,
                    label = "Voice",
                    active = false,
                    onClick = onStartVoiceCall,
                    tag = "media_add_voice_btn"
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onEndSession)
                            .testTag("media_end_session_btn"),
                        shape = CircleShape,
                        color = CrimsonAlert
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CallEnd,
                                contentDescription = "End session",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("End", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFB4AB))
                }
            }
        }
    }
}

@Composable
private fun MediaDockButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color = Color.White,
    tag: String,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .testTag(tag),
            shape = CircleShape,
            color = if (active) activeColor else Color.White.copy(alpha = 0.14f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) Color(0xFF0E1320) else Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFDCE2F0))
    }
}

/**
 * Reusable live HD voice quality & signal bars pill for InCallOverlay.
 */
@Composable
fun CallAudioQualityPill(
    codecLabel: String,
    networkLabel: String,
    jitterMs: Int,
    lossPercent: Int,
    qualityLabel: String,
    bars: Int
) {
    val barColor = when {
        bars >= 4 -> EmeraldCallBright
        bars == 3 -> Color(0xFF6DD58C)
        bars == 2 -> AmberSim2
        else -> CrimsonAlert
    }
    Surface(
        shape = CircleShape,
        color = Color(0xFF131926).copy(alpha = 0.84f),
        border = BorderStroke(1.dp, barColor.copy(alpha = 0.35f)),
        modifier = Modifier.testTag("call_audio_quality_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Crisp 4-bar signal meter
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.height(12.dp)
            ) {
                val heights = listOf(4.dp, 6.dp, 9.dp, 12.dp)
                heights.forEachIndexed { idx, h ->
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height(h)
                            .clip(RoundedCornerShape(1.dp))
                            .background(
                                if (idx < bars) barColor else Color.White.copy(alpha = 0.22f)
                            )
                    )
                }
            }
            Text(
                text = buildString {
                    append(codecLabel.ifBlank { "HD Voice" })
                    if (networkLabel.isNotBlank()) append(" • $networkLabel")
                    append(" • ")
                    append(qualityLabel.ifBlank { "HD Clear" })
                    if (jitterMs > 0) append(" (${jitterMs}ms")
                    if (jitterMs > 0 && lossPercent > 0) append(", ${lossPercent}% loss)")
                    else if (jitterMs > 0) append(")")
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp
                ),
                color = Color(0xFFE6ECF7),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
