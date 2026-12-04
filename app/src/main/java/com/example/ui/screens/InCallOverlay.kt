package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
    onToggleBluetooth: () -> Unit = {},
    onOpenAddParticipant: () -> Unit = {},
    onDismissAddParticipant: () -> Unit = {},
    onAddParticipant: (String) -> Unit = {},
    onRemoveParticipant: (String) -> Unit = {}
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
                                    PixelCallToolButton(
                                        label = if (state.isGroupCallActive) "Group (${state.groupCallParticipants.size + 1})" else "Group Call",
                                        icon = Icons.Rounded.GroupAdd,
                                        active = state.isGroupCallActive,
                                        modifier = Modifier.testTag("group_call_button"),
                                        onClick = onOpenAddParticipant
                                    )
                                    val btLabel = when {
                                        state.isBluetoothAvailable && state.bluetoothDeviceName.isNotBlank() ->
                                            state.bluetoothDeviceName.take(8)
                                        state.isBluetoothAvailable -> "BT"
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

        if (state.showAddParticipantDialog) {
            AddParticipantToCallDialog(
                contacts = state.contacts,
                onDismiss = onDismissAddParticipant,
                onAddParticipant = onAddParticipant
            )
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
