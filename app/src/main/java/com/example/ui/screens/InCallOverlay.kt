package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppMediaState
import com.example.CallScreenMode
import com.example.DialerUiState
import com.example.IPDialContactReader
import com.example.featureIcon
import com.example.featureMaintenanceMessage
import com.example.featureTitle
import com.example.formatDurationTimer
import com.example.isFeatureEnabled
import com.example.isFeatureMaint
import com.example.ui.components.FeatureIconMapper
import com.example.ui.theme.*

private data class CallActionSpec(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val active: Boolean,
    val maint: Boolean,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun InCallOverlay(
    state: DialerUiState,
    onAnswer: () -> Unit,
    onReject: () -> Unit,
    onHangup: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleHold: () -> Unit,
    onToggleKeypad: () -> Unit,
    onSendDtmf: (Char) -> Unit,
    onToggleRecording: () -> Unit,
    onToggleBluetooth: () -> Unit = {},
    onOpenAddParticipant: () -> Unit = {},
    onDismissAddParticipant: () -> Unit = {},
    onAddParticipant: (String) -> Unit = {},
    onRemoveParticipant: (String) -> Unit = {},
    mediaState: AppMediaState = AppMediaState(),
    onToggleVideoCall: () -> Unit = {},
    onSwitchCamera: () -> Unit = {},
    onToggleScreenShare: () -> Unit = {},
    inCallChatMessages: List<com.example.CallLiveChatMessage> = emptyList(),
    inCallChatUnread: Int = 0,
    onSendInCallChat: (String) -> Unit = {},
    onInCallChatVisibilityChanged: (Boolean) -> Unit = {},
    onToggleLowDataMode: () -> Unit = {},
    onToggleNoiseCancellation: () -> Unit = {},
    onShowStatusMessage: (String) -> Unit = {}
) {
    var showLiveChat by remember { mutableStateOf(false) }
    var maintDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    val isSimCall = state.callScreenMode == CallScreenMode.INCOMING_SIM || state.callScreenMode == CallScreenMode.ACTIVE_SIM
    val isIncoming = state.callScreenMode == CallScreenMode.INCOMING_SIP || state.callScreenMode == CallScreenMode.INCOMING_SIM
    LaunchedEffect(showLiveChat) { onInCallChatVisibilityChanged(showLiveChat) }
    val bgBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF0A111D), Color(0xFF15253F), Color(0xFF0A111D))
    )
    val remoteBmp = mediaState.remoteBitmap
    val hasRemoteMedia = mediaState.active && remoteBmp != null && !remoteBmp.isRecycled && remoteBmp.width > 0 && remoteBmp.height > 0

    val pulseTransition = rememberInfiniteTransition(label = "incoming_sonar")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_scale"
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_alpha"
    )

    fun triggerCallFeature(key: String, fallbackTitle: String, action: () -> Unit) {
        if (state.isFeatureMaint(key)) {
            val title = state.featureTitle(key, fallbackTitle)
            val msg = state.featureMaintenanceMessage(key, title)
            maintDialog = title to msg
            onShowStatusMessage(msg)
        } else {
            action()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        event.changes.forEach { it.consume() }
                    }
                }
            }
    ) {
        // Full-bleed live Remote Video / Shared Screen when active during call
        if (hasRemoteMedia && remoteBmp != null) {
            val img = remember(remoteBmp) { remoteBmp.asImageBitmap() }
            Image(
                bitmap = img,
                contentDescription = if (mediaState.remoteKind == "screen") "Shared screen" else "Remote video",
                contentScale = if (mediaState.remoteKind == "screen") ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            )
            // Subtle top & bottom readability scrims
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top HD Voice & Live Network Quality HUD (Admin Controlled)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF1E2738).copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val hudIcon = FeatureIconMapper.resolve(
                            state.featureIcon("call_quality_hud"),
                            when {
                                mediaState.active && mediaState.remoteKind == "screen" && mediaState.peerMode == "screen" -> Icons.Rounded.ScreenShare
                                mediaState.active -> Icons.Rounded.Videocam
                                else -> Icons.Rounded.GraphicEq
                            }
                        )
                        Icon(
                            imageVector = hudIcon,
                            contentDescription = null,
                            tint = if (mediaState.active) EmeraldCallBright else GoogleBlueBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                state.callScreenMode == CallScreenMode.INCOMING_SIM -> "Incoming SIM Call"
                                state.callScreenMode == CallScreenMode.INCOMING_SIP -> "Incoming SIP Call"
                                isSimCall -> "SIM Carrier Voice"
                                mediaState.active && mediaState.localMode == "screen" -> "HD Voice • Sharing Screen"
                                mediaState.active && mediaState.peerMode == "screen" -> "HD Voice • Viewing Screen"
                                mediaState.active -> "SIP HD Video Call"
                                else -> state.featureTitle("call_quality_hud", "SIP HD Clear Voice")
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFFE3E3E3)
                        )
                    }
                }

                if (state.isCallConnected && state.isFeatureEnabled("call_quality_hud")) {
                    if (state.isFeatureMaint("call_quality_hud")) {
                        Surface(
                            shape = CircleShape,
                            color = AmberSim2.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = "Quality HUD Under Maintenance",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberSim2Bright,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    } else {
                        CallAudioQualityPill(
                            codecLabel = state.callCodecLabel,
                            networkLabel = state.callNetworkLabel,
                            jitterMs = state.callJitterMs,
                            lossPercent = state.callLossPercent,
                            qualityLabel = state.callQualityLabel,
                            bars = state.callQualityBars
                        )
                    }
                }
            }

            // Caller Identity & Timer
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 12.dp)
            ) {
                val cleanName = IPDialContactReader.sanitizeName(state.activeCallName)
                val rawNum = state.activeCallNumber.trim()
                val hasValidNum = !IPDialContactReader.isPlaceholderUnknown(rawNum)
                val showSubNumber = cleanName.isNotBlank() && hasValidNum && !cleanName.equals(rawNum, ignoreCase = true)
                val displayName = when {
                    cleanName.isNotBlank() -> cleanName
                    hasValidNum -> rawNum
                    else -> "Private Number"
                }
                val initial = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "S"

                if (!hasRemoteMedia) {
                    Box(
                        modifier = Modifier.size(128.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isIncoming) {
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .scale(pulseScale)
                                    .alpha(pulseAlpha)
                                    .border(2.dp, EmeraldCallBright, CircleShape)
                            )
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .scale(1f + (pulseScale - 1f) * 0.55f)
                                    .alpha(pulseAlpha * 0.8f)
                                    .background(EmeraldCall.copy(alpha = 0.28f), CircleShape)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF0A4DA2), Color(0xFF10B981).copy(alpha = 0.72f))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.displaySmall.copy(fontSize = 38.sp),
                                color = Color.White
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                Text(
                    text = displayName,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (showSubNumber) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = rawNum,
                        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = Color(0xFFC4C7C5)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = if (state.isCallConnected)
                        formatDurationTimer(state.activeCallDurationSec)
                    else
                        state.activeCallStatus.ifBlank { "Connecting..." },
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = if (state.isCallConnected) JetBrainsMonoFontFamily else PlusJakartaFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (state.isCallConnected) EmeraldCallBright else Color(0xFFA8C7FA)
                )

                if (state.balanceText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.08f)
                    ) {
                        Text(
                            text = "Balance: ${state.balanceText} ${state.balanceCurrency}".trim(),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = Color(0xFFD2E3FC),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                if (state.isGroupCallActive) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1E8E3E).copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, Color(0xFF1E8E3E).copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = EmeraldCallBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "3-Way Group Call (${state.groupCallParticipants.size + 1} parties)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldCallBright
                            )
                        }
                    }
                    if (state.groupCallParticipants.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            state.groupCallParticipants.forEach { p ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.14f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(p, style = MaterialTheme.typography.bodySmall, color = Color.White)
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove participant",
                                            tint = Color.White.copy(alpha = 0.8f),
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable { onRemoveParticipant(p) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Pixel Call Controls
            if (isIncoming) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            modifier = Modifier
                                .size(74.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onReject)
                                .testTag("reject_call_button"),
                            shape = CircleShape,
                            color = CrimsonAlert,
                            shadowElevation = 8.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.CallEnd,
                                    contentDescription = "Decline",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Decline", color = Color(0xFFE3E3E3), style = MaterialTheme.typography.labelLarge)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(74.dp)
                                    .scale(1f + (pulseScale - 1f) * 0.55f)
                                    .alpha(pulseAlpha)
                                    .background(EmeraldCall.copy(alpha = 0.35f), CircleShape)
                            )
                            Surface(
                                modifier = Modifier
                                    .size(74.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onAnswer)
                                    .testTag("answer_call_button"),
                                shape = CircleShape,
                                color = EmeraldCall,
                                shadowElevation = 10.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Call,
                                        contentDescription = "Answer",
                                        tint = Color.White,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Answer", color = Color(0xFFE3E3E3), style = MaterialTheme.typography.labelLarge)
                    }
                }
            } else {
                // Admin-controlled call grid actions
                val callActions: List<CallActionSpec> = remember(
                    state.featureControls,
                    state.isMuted,
                    state.isSpeaker,
                    state.showInCallKeypad,
                    state.isOnHold,
                    state.isRecordingActive,
                    state.isBluetoothAvailable,
                    state.isBluetoothActive,
                    state.bluetoothDeviceName,
                    state.isGroupCallActive,
                    state.groupCallParticipants.size,
                    mediaState.active,
                    mediaState.localMode
                ) {
                    buildList {
                        if (state.isFeatureEnabled("call_mute")) {
                            add(
                                CallActionSpec(
                                    key = "call_mute",
                                    label = state.featureTitle("call_mute", "Mute"),
                                    icon = FeatureIconMapper.resolve(
                                        state.featureIcon("call_mute"),
                                        if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic
                                    ),
                                    active = state.isMuted,
                                    maint = state.isFeatureMaint("call_mute"),
                                    testTag = "incall_mute_button",
                                    onClick = { triggerCallFeature("call_mute", "Mute Mic", onToggleMute) }
                                )
                            )
                        }
                        if (state.isFeatureEnabled("call_speaker")) {
                            add(
                                CallActionSpec(
                                    key = "call_speaker",
                                    label = state.featureTitle("call_speaker", "Speaker"),
                                    icon = FeatureIconMapper.resolve(
                                        state.featureIcon("call_speaker"),
                                        Icons.AutoMirrored.Rounded.VolumeUp
                                    ),
                                    active = state.isSpeaker,
                                    maint = state.isFeatureMaint("call_speaker"),
                                    testTag = "incall_speaker_button",
                                    onClick = { triggerCallFeature("call_speaker", "Speakerphone", onToggleSpeaker) }
                                )
                            )
                        }
                        if (!isSimCall && state.isFeatureEnabled("call_video") && state.isFeatureEnabled("sip_video_call")) {
                            val isVideoOn = mediaState.active && mediaState.localMode == "video"
                            val vidMaint = state.isFeatureMaint("call_video") || state.isFeatureMaint("sip_video_call")
                            add(
                                CallActionSpec(
                                    key = "call_video",
                                    label = if (isVideoOn) "Cam On" else state.featureTitle("call_video", "Video"),
                                    icon = FeatureIconMapper.resolve(
                                        state.featureIcon("call_video"),
                                        if (isVideoOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff
                                    ),
                                    active = isVideoOn,
                                    maint = vidMaint,
                                    testTag = "incall_video_button",
                                    onClick = {
                                        val mKey = if (state.isFeatureMaint("sip_video_call")) "sip_video_call" else "call_video"
                                        triggerCallFeature(mKey, "Video Call", onToggleVideoCall)
                                    }
                                )
                            )
                        }
                        if (!isSimCall && state.isFeatureEnabled("call_screen_share") && state.isFeatureEnabled("screen_share")) {
                            val isScreenOn = mediaState.active && mediaState.localMode == "screen"
                            val scrMaint = state.isFeatureMaint("call_screen_share") || state.isFeatureMaint("screen_share")
                            add(
                                CallActionSpec(
                                    key = "call_screen_share",
                                    label = if (isScreenOn) "Stop Share" else state.featureTitle("call_screen_share", "Share"),
                                    icon = FeatureIconMapper.resolve(
                                        state.featureIcon("call_screen_share"),
                                        if (isScreenOn) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare
                                    ),
                                    active = isScreenOn,
                                    maint = scrMaint,
                                    testTag = "incall_screen_share_button",
                                    onClick = {
                                        val mKey = if (state.isFeatureMaint("screen_share")) "screen_share" else "call_screen_share"
                                        triggerCallFeature(mKey, "Screen Share", onToggleScreenShare)
                                    }
                                )
                            )
                        }
                        if (state.isFeatureEnabled("call_keypad")) {
                            add(
                                CallActionSpec(
                                    key = "call_keypad",
                                    label = state.featureTitle("call_keypad", "Keypad"),
                                    icon = FeatureIconMapper.resolve(state.featureIcon("call_keypad"), Icons.Rounded.Dialpad),
                                    active = state.showInCallKeypad,
                                    maint = state.isFeatureMaint("call_keypad"),
                                    testTag = "incall_keypad_button",
                                    onClick = { triggerCallFeature("call_keypad", "DTMF Keypad", onToggleKeypad) }
                                )
                            )
                        }
                        if (state.isFeatureEnabled("call_hold")) {
                            add(
                                CallActionSpec(
                                    key = "call_hold",
                                    label = state.featureTitle("call_hold", "Hold"),
                                    icon = FeatureIconMapper.resolve(state.featureIcon("call_hold"), Icons.Rounded.Pause),
                                    active = state.isOnHold,
                                    maint = state.isFeatureMaint("call_hold"),
                                    testTag = "incall_hold_button",
                                    onClick = { triggerCallFeature("call_hold", "Hold Call", onToggleHold) }
                                )
                            )
                        }
                        if (state.isFeatureEnabled("call_record")) {
                            val isVideo = mediaState.active && mediaState.localMode == "video"
                            add(
                                CallActionSpec(
                                    key = "call_record",
                                    label = if (isVideo) "Flip Cam" else state.featureTitle("call_record", "Record"),
                                    icon = if (isVideo) Icons.Rounded.Cameraswitch else FeatureIconMapper.resolve(
                                        state.featureIcon("call_record"),
                                        Icons.Rounded.FiberManualRecord
                                    ),
                                    active = if (isVideo) false else state.isRecordingActive,
                                    maint = !isVideo && state.isFeatureMaint("call_record"),
                                    testTag = "incall_record_button",
                                    onClick = if (isVideo) onSwitchCamera else {
                                        { triggerCallFeature("call_record", "Record Call", onToggleRecording) }
                                    }
                                )
                            )
                        }
                        if (state.isBluetoothAvailable && state.isFeatureEnabled("call_bluetooth")) {
                            val btLabel = state.bluetoothDeviceName.takeIf { it.isNotBlank() }?.take(7)
                                ?: state.featureTitle("call_bluetooth", "BT")
                            add(
                                CallActionSpec(
                                    key = "call_bluetooth",
                                    label = btLabel,
                                    icon = FeatureIconMapper.resolve(
                                        state.featureIcon("call_bluetooth"),
                                        if (state.isBluetoothActive) Icons.Rounded.BluetoothAudio else Icons.Rounded.Bluetooth
                                    ),
                                    active = state.isBluetoothActive,
                                    maint = state.isFeatureMaint("call_bluetooth"),
                                    testTag = "bluetooth_audio_button",
                                    onClick = { triggerCallFeature("call_bluetooth", "Bluetooth Audio", onToggleBluetooth) }
                                )
                            )
                        } else if (!isSimCall && state.isFeatureEnabled("call_group")) {
                            val grpTitle = state.featureTitle("call_group", "Group")
                            add(
                                CallActionSpec(
                                    key = "call_group",
                                    label = if (state.isGroupCallActive) "$grpTitle (${state.groupCallParticipants.size + 1})" else grpTitle,
                                    icon = FeatureIconMapper.resolve(state.featureIcon("call_group"), Icons.Rounded.GroupAdd),
                                    active = state.isGroupCallActive,
                                    maint = state.isFeatureMaint("call_group"),
                                    testTag = "group_call_button",
                                    onClick = { triggerCallFeature("call_group", "Group Call", onOpenAddParticipant) }
                                )
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (state.showInCallKeypad) {
                        InCallDtmfGrid(onSendDtmf = onSendDtmf)
                        Spacer(modifier = Modifier.height(16.dp))
                    } else if (callActions.isNotEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(28.dp),
                            color = Color(0xFF181C24).copy(alpha = if (hasRemoteMedia) 0.80f else 0.92f)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                callActions.chunked(4).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        rowItems.forEach { item ->
                                            PixelCallToolButton(
                                                label = if (item.maint) "Maint" else item.label,
                                                icon = if (item.maint) Icons.Rounded.Engineering else item.icon,
                                                active = item.active && !item.maint,
                                                isMaintenance = item.maint,
                                                modifier = Modifier.testTag(item.testTag),
                                                onClick = item.onClick
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (!state.showInCallKeypad && !isSimCall) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.isFeatureEnabled("call_live_chat")) {
                                val chatMaint = state.isFeatureMaint("call_live_chat")
                                val chatTitle = state.featureTitle("call_live_chat", "Live Chat")
                                Surface(
                                    shape = CircleShape,
                                    color = when {
                                        chatMaint -> AmberSim2.copy(alpha = 0.25f)
                                        showLiveChat -> CyanSip
                                        else -> Color.White.copy(alpha = 0.14f)
                                    },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            triggerCallFeature("call_live_chat", "In-Call Chat") {
                                                showLiveChat = !showLiveChat
                                            }
                                        }
                                        .testTag("incall_live_chat_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            FeatureIconMapper.resolve(state.featureIcon("call_live_chat"), Icons.Rounded.ChatBubbleOutline),
                                            contentDescription = chatTitle,
                                            tint = if (chatMaint) AmberSim2Bright else Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = when {
                                                chatMaint -> "$chatTitle (Maint)"
                                                inCallChatUnread > 0 -> "$chatTitle ($inCallChatUnread)"
                                                else -> chatTitle
                                            },
                                            color = if (chatMaint) AmberSim2Bright else Color.White,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    }
                                }
                            }

                            if (state.isFeatureEnabled("call_low_data")) {
                                val lowMaint = state.isFeatureMaint("call_low_data")
                                val lowTitle = state.featureTitle("call_low_data", "Low-Data")
                                Surface(
                                    shape = CircleShape,
                                    color = if (lowMaint || state.lowDataMode) AmberSim2.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.14f),
                                    border = if (state.lowDataMode && !lowMaint) BorderStroke(1.dp, AmberSim2Bright.copy(alpha = 0.7f)) else null,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            triggerCallFeature("call_low_data", "Low-Data Mode", onToggleLowDataMode)
                                        }
                                        .testTag("incall_low_data_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = FeatureIconMapper.resolve(state.featureIcon("call_low_data"), Icons.Rounded.DataSaverOn),
                                            contentDescription = lowTitle,
                                            tint = if (lowMaint || state.lowDataMode) AmberSim2Bright else Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = when {
                                                lowMaint -> "Maint"
                                                state.lowDataMode -> "$lowTitle ON"
                                                else -> lowTitle
                                            },
                                            color = if (lowMaint || state.lowDataMode) AmberSim2Bright else Color.White,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    }
                                }
                            }

                            if (state.isFeatureEnabled("call_noise_cancel")) {
                                val ncMaint = state.isFeatureMaint("call_noise_cancel")
                                val ncTitle = state.featureTitle("call_noise_cancel", "NC")
                                Surface(
                                    shape = CircleShape,
                                    color = when {
                                        ncMaint -> AmberSim2.copy(alpha = 0.26f)
                                        state.noiseCancellationEnabled -> EmeraldCall.copy(alpha = 0.28f)
                                        else -> Color.White.copy(alpha = 0.14f)
                                    },
                                    border = if (state.noiseCancellationEnabled && !ncMaint) BorderStroke(1.dp, EmeraldCallBright.copy(alpha = 0.65f)) else null,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            triggerCallFeature("call_noise_cancel", "Noise Cancellation", onToggleNoiseCancellation)
                                        }
                                        .testTag("incall_noise_cancel_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = FeatureIconMapper.resolve(state.featureIcon("call_noise_cancel"), Icons.Rounded.NoiseControlOff),
                                            contentDescription = ncTitle,
                                            tint = when {
                                                ncMaint -> AmberSim2Bright
                                                state.noiseCancellationEnabled -> EmeraldCallBright
                                                else -> Color.White
                                            },
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = when {
                                                ncMaint -> "Maint"
                                                state.noiseCancellationEnabled -> "$ncTitle ON"
                                                else -> ncTitle
                                            },
                                            color = when {
                                                ncMaint -> AmberSim2Bright
                                                state.noiseCancellationEnabled -> EmeraldCallBright
                                                else -> Color.White
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        if (state.showInCallKeypad) {
                            OutlinedButton(
                                onClick = onToggleKeypad,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                                shape = CircleShape
                            ) {
                                Text("Hide Keypad", color = Color.White)
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .size(width = 88.dp, height = 68.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onHangup)
                                .testTag("end_call_button"),
                            shape = CircleShape,
                            color = CrimsonAlert,
                            shadowElevation = 6.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.CallEnd,
                                    contentDescription = "End Call",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }

        // Corner Local Camera / Screen Share PiP preview during active call
        val localBmp = mediaState.localPreviewBitmap
        if (mediaState.active && mediaState.localMode != "off" && localBmp != null && !localBmp.isRecycled && localBmp.width > 0 && localBmp.height > 0) {
            val lImg = remember(localBmp) { localBmp.asImageBitmap() }
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 82.dp, end = 14.dp)
                    .width(92.dp)
                    .height(128.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { if (mediaState.localMode == "video") onSwitchCamera() },
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, if (mediaState.localMode == "screen") CyanSip else Color.White.copy(alpha = 0.6f)),
                shadowElevation = 8.dp,
                color = Color.Black
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        bitmap = lImg,
                        contentDescription = "Local camera preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 4.dp),
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = if (mediaState.localMode == "screen") "SCREEN" else "YOU",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (mediaState.localMode == "screen") CyanSip else Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }

        if (state.showAddParticipantDialog) {
            AddParticipantToCallDialog(
                contacts = state.contacts,
                onDismiss = onDismissAddParticipant,
                onAddParticipant = onAddParticipant
            )
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = showLiveChat,
            enter = androidx.compose.animation.slideInVertically { it },
            exit = androidx.compose.animation.slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            InCallLiveChatDrawer(
                title = "Live In-Call Chat • ${state.activeCallName.ifBlank { state.activeCallNumber }}",
                subtitle = "App-to-app text chat during call",
                messages = inCallChatMessages,
                onSend = onSendInCallChat,
                onClose = { showLiveChat = false }
            )
        }

        maintDialog?.let { (mTitle, mMsg) ->
            AlertDialog(
                onDismissRequest = { maintDialog = null },
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Engineering,
                        contentDescription = null,
                        tint = AmberSim2
                    )
                },
                title = { Text(mTitle) },
                text = { Text(mMsg) },
                confirmButton = {
                    Button(onClick = { maintDialog = null }) {
                        Text("OK")
                    }
                }
            )
        }
    }
}

@Composable
private fun PixelCallToolButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    isMaintenance: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            modifier = modifier
                .size(62.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick),
            shape = CircleShape,
            color = when {
                isMaintenance -> AmberSim2.copy(alpha = 0.25f)
                active -> Color(0xFFE3E3E3)
                else -> Color(0xFF282A2C)
            }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = when {
                        isMaintenance -> AmberSim2Bright
                        active -> Color(0xFF1F1F1F)
                        else -> Color(0xFFE3E3E3)
                    },
                    modifier = Modifier.size(25.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = when {
                isMaintenance -> AmberSim2Bright
                active -> Color.White
                else -> Color(0xFFC4C7C5)
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun InCallDtmfGrid(onSendDtmf: (Char) -> Unit) {
    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
        listOf('*', '0', '#')
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                row.forEach { d ->
                    Surface(
                        modifier = Modifier
                            .size(width = 80.dp, height = 50.dp)
                            .clip(CircleShape)
                            .clickable { onSendDtmf(d) },
                        shape = CircleShape,
                        color = Color(0xFF282A2C)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = d.toString(),
                                color = Color.White,
                                fontSize = 21.sp,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddParticipantToCallDialog(
    contacts: List<IPDialContactReader.ContactItem>,
    onDismiss: () -> Unit,
    onAddParticipant: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var manualInput by remember { mutableStateOf("") }

    val filteredContacts = remember(contacts, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) contacts.take(20)
        else contacts.filter {
            it.name.lowercase().contains(q) || it.number.contains(q)
        }.take(20)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Add 3-Way Group Call Participant",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = manualInput,
                    onValueChange = { manualInput = it },
                    placeholder = { Text("Enter number or SIP ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (manualInput.isNotBlank()) {
                            onAddParticipant(manualInput.trim())
                            manualInput = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    enabled = manualInput.isNotBlank()
                ) {
                    Text("Call & Add to Conference")
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search phone contacts...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filteredContacts, key = { it.number + "_" + it.contactId }) { contact ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onAddParticipant(contact.number) },
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = contact.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = contact.number,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.PersonAdd,
                                    contentDescription = "Add",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
