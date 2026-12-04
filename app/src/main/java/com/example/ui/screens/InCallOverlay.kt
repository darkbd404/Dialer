package com.example.ui.screens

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.CallScreenMode
import com.example.DialerUiState
import com.example.IPDialContactReader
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
    onToggleRecording: () -> Unit,
    onToggleBluetooth: () -> Unit = {}
) {
    val bgBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF131314), Color(0xFF192233), Color(0xFF131314))
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Clean Pixel Top Chip (NO recording banner/disclosure shown)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF282A2C)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = GoogleBlueBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.callScreenMode == CallScreenMode.INCOMING_SIP)
                                "Incoming SIP Call"
                            else
                                "SIP HD Voice",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFFE3E3E3)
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

                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0842A0)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 40.sp),
                        color = GoogleBlueContainerLight
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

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
                    Text(
                        text = "Balance: ${state.balanceText} ${state.balanceCurrency}".trim(),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = Color(0xFF9AA0A6)
                    )
                }
            }

            // Bottom Pixel Call Controls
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
                                .size(74.dp)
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
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Decline", color = Color(0xFFE3E3E3), style = MaterialTheme.typography.labelLarge)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            modifier = Modifier
                                .size(74.dp)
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
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Answer", color = Color(0xFFE3E3E3), style = MaterialTheme.typography.labelLarge)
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
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(28.dp),
                            color = Color(0xFF1E1F20).copy(alpha = 0.9f)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 18.dp, horizontal = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    PixelCallToolButton(
                                        label = "Mute",
                                        icon = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                        active = state.isMuted,
                                        onClick = onToggleMute
                                    )
                                    PixelCallToolButton(
                                        label = "Keypad",
                                        icon = Icons.Rounded.Dialpad,
                                        active = state.showInCallKeypad,
                                        onClick = onToggleKeypad
                                    )
                                    PixelCallToolButton(
                                        label = "Speaker",
                                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                        active = state.isSpeaker,
                                        onClick = onToggleSpeaker
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    PixelCallToolButton(
                                        label = "Hold",
                                        icon = Icons.Rounded.Pause,
                                        active = state.isOnHold,
                                        onClick = onToggleHold
                                    )
                                    PixelCallToolButton(
                                        label = "Record",
                                        icon = Icons.Rounded.FiberManualRecord,
                                        active = state.isRecordingActive,
                                        onClick = onToggleRecording
                                    )
                                    val btLabel = when {
                                        state.isBluetoothAvailable && state.bluetoothDeviceName.isNotBlank() ->
                                            state.bluetoothDeviceName.take(10)
                                        state.isBluetoothAvailable -> "BT Audio"
                                        else -> "Bluetooth"
                                    }
                                    PixelCallToolButton(
                                        label = btLabel,
                                        icon = if (state.isBluetoothActive) Icons.Rounded.BluetoothAudio else Icons.Rounded.Bluetooth,
                                        active = state.isBluetoothActive,
                                        modifier = Modifier.testTag("bluetooth_audio_button"),
                                        onClick = onToggleBluetooth
                                    )
                                }
                            }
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
    }
}

@Composable
private fun PixelCallToolButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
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
            color = if (active) Color(0xFFE3E3E3) else Color(0xFF282A2C)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) Color(0xFF1F1F1F) else Color(0xFFE3E3E3),
                    modifier = Modifier.size(25.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) Color.White else Color(0xFFC4C7C5)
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
