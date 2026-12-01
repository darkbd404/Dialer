package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.CallScreenMode
import com.example.DialerUiState
import com.example.formatDurationTimer
import com.example.ui.theme.*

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
    onToggleRecording: () -> Unit
) {
    val bgBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF070B14), Color(0xFF0F1B33), Color(0xFF090E1A))
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Status + Mandatory Recording Disclosure Banner
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = CobaltPrimary.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, CobaltBright.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = if (state.callScreenMode == CallScreenMode.INCOMING_SIP)
                            "INCOMING SIP CALL"
                        else
                            "SIP HD VOICE",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = CobaltBright,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                AnimatedVisibility(visible = state.isRecordingActive) {
                    val pulse = rememberInfiniteTransition(label = "rec_pulse")
                    val alpha by pulse.animateFloat(
                        initialValue = 1f,
                        targetValue = 0.35f,
                        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
                        label = "rec_alpha"
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .testTag("recording_disclosure_banner"),
                        shape = RoundedCornerShape(14.dp),
                        color = CrimsonAlert.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .alpha(alpha)
                                    .clip(CircleShape)
                                    .background(CrimsonAlert)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "CALL RECORDING ACTIVE • Saved locally",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFFECACA)
                            )
                        }
                    }
                }
            }

            // Caller Identity & Timer
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(CobaltPrimary, CyanSip))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val initial = state.activeCallNumber.firstOrNull()?.uppercaseChar()?.toString() ?: "S"
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = state.activeCallNumber.ifBlank { "Unknown" },
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (state.isCallConnected)
                        formatDurationTimer(state.activeCallDurationSec)
                    else
                        state.activeCallStatus.ifBlank { "Connecting..." },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = if (state.isCallConnected) JetBrainsMonoFontFamily else PlusJakartaFontFamily
                    ),
                    color = if (state.isCallConnected) EmeraldCall else Color(0xFF94A3B8)
                )

                if (state.balanceText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Balance: ${state.balanceText} ${state.balanceCurrency}".trim(),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = Color(0xFF94A3B8)
                    )
                }
            }

            // Bottom Controls
            if (state.callScreenMode == CallScreenMode.INCOMING_SIP) {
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
                                .size(72.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onReject)
                                .testTag("reject_call_button"),
                            shape = CircleShape,
                            color = CrimsonAlert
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
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Decline", color = Color(0xFFCBD5E1), style = MaterialTheme.typography.labelMedium)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onAnswer)
                                .testTag("answer_call_button"),
                            shape = CircleShape,
                            color = EmeraldCall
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
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Answer", color = Color(0xFFCBD5E1), style = MaterialTheme.typography.labelMedium)
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (state.showInCallKeypad) {
                        InCallDtmfGrid(onSendDtmf = onSendDtmf)
                        Spacer(modifier = Modifier.height(16.dp))
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            InCallToolButton(
                                label = "Mute",
                                icon = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                active = state.isMuted,
                                activeColor = CrimsonAlert,
                                onClick = onToggleMute
                            )
                            InCallToolButton(
                                label = "Speaker",
                                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                active = state.isSpeaker,
                                activeColor = EmeraldCall,
                                onClick = onToggleSpeaker
                            )
                            InCallToolButton(
                                label = "Hold",
                                icon = Icons.Rounded.Pause,
                                active = state.isOnHold,
                                activeColor = AmberSim2,
                                onClick = onToggleHold
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            InCallToolButton(
                                label = "Keypad",
                                icon = Icons.Rounded.Dialpad,
                                active = state.showInCallKeypad,
                                activeColor = CobaltBright,
                                onClick = onToggleKeypad
                            )
                            InCallToolButton(
                                label = if (state.isRecordingActive) "Stop Rec" else "Record",
                                icon = Icons.Rounded.FiberManualRecord,
                                active = state.isRecordingActive,
                                activeColor = CrimsonAlert,
                                onClick = onToggleRecording
                            )
                            InCallToolButton(
                                label = "HD Audio",
                                icon = Icons.Rounded.GraphicEq,
                                active = state.isCallConnected,
                                activeColor = CyanSip,
                                onClick = {}
                            )
                        }
                        Spacer(modifier = Modifier.height(22.dp))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        if (state.showInCallKeypad) {
                            OutlinedButton(
                                onClick = onToggleKeypad,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
                            ) {
                                Text("Hide Keypad", color = Color.White)
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onHangup)
                                .testTag("end_call_button"),
                            shape = CircleShape,
                            color = CrimsonAlert,
                            shadowElevation = 8.dp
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
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun InCallToolButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            modifier = Modifier
                .size(60.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick),
            shape = CircleShape,
            color = if (active) activeColor else Color(0xFF1A253D)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) activeColor else Color(0xFF94A3B8)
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
                            .size(width = 76.dp, height = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSendDtmf(d) },
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1A253D)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = d.toString(),
                                color = Color.White,
                                fontSize = 20.sp,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
