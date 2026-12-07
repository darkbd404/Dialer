package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ActiveRoomState
import com.example.ActiveTagCallState
import com.example.IncomingTagCall
import com.example.CallLiveChatMessage
import com.example.QrCodeHelper
import com.example.RoomMemberInfo
import com.example.VoiceNotePlaybackState
import com.example.formatDurationTimer
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun IncomingTagCallOverlay(
    invite: IncomingTagCall,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onDeclineWithVoiceNote: () -> Unit,
    onBlockCaller: () -> Unit
) {
    val pulse = rememberInfiniteTransition(label = "tag_ring")
    val ringScale by pulse.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "ring_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF07161B), Color(0xFF0E2F3A), Color(0xFF07161B))
                )
            )
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Main)
                        ev.changes.forEach { it.consume() }
                    }
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = CircleShape,
                    color = CyanSipBright.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, CyanSipBright.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = CyanSipBright, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (invite.lowData) "Private @Tag Call • Low-Data" else "Private @Tag HD Voice Call",
                            color = CyanSipBright,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Phone number hidden • Internet encrypted relay",
                    color = Color.White.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.labelSmall
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(152.dp)
                            .scale(ringScale)
                            .clip(CircleShape)
                            .background(CyanSipBright.copy(alpha = 0.18f))
                    )
                    Surface(
                        shape = CircleShape,
                        color = CyanSip,
                        modifier = Modifier.size(112.dp),
                        shadowElevation = 10.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = invite.callerTag.firstOrNull()?.uppercase() ?: "@",
                                fontSize = 44.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = invite.callerDisplay,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "@${invite.callerTag}",
                    style = MaterialTheme.typography.titleMedium,
                    color = CyanSipBright
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Incoming ring...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = onDeclineWithVoiceNote,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        shape = CircleShape,
                        modifier = Modifier.testTag("incoming_tag_voice_note_btn")
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reply Voice Note", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onBlockCaller,
                        border = BorderStroke(1.dp, CrimsonBright.copy(alpha = 0.5f)),
                        shape = CircleShape
                    ) {
                        Icon(Icons.Rounded.Block, contentDescription = null, tint = CrimsonBright, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Block", color = CrimsonBright, style = MaterialTheme.typography.labelMedium)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            shape = CircleShape,
                            color = CrimsonAlert,
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .size(74.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onDecline)
                                .testTag("incoming_tag_decline_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.CallEnd, contentDescription = "Decline", tint = Color.White, modifier = Modifier.size(32.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Decline", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            shape = CircleShape,
                            color = EmeraldCallBright,
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .size(74.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onAnswer)
                                .testTag("incoming_tag_answer_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Call, contentDescription = "Answer", tint = Color.White, modifier = Modifier.size(32.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Answer", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
fun ActiveTagCallOverlay(
    call: ActiveTagCallState,
    chatMessages: List<CallLiveChatMessage>,
    unreadChatCount: Int,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleLowData: () -> Unit,
    onSendChat: (String) -> Unit,
    onChatVisibilityChanged: (Boolean) -> Unit,
    onOpenVoiceNote: () -> Unit,
    onBlockPeer: () -> Unit,
    onReportPeer: () -> Unit,
    onEndCall: () -> Unit
) {
    var elapsedSec by remember(call.connectedAtMs, call.status) { mutableStateOf(0L) }
    var chatOpen by remember { mutableStateOf(false) }

    LaunchedEffect(chatOpen) {
        onChatVisibilityChanged(chatOpen)
    }

    LaunchedEffect(call.status, call.connectedAtMs) {
        if (call.status == "accepted" && call.connectedAtMs > 0L) {
            while (true) {
                elapsedSec = ((System.currentTimeMillis() - call.connectedAtMs) / 1000L).coerceAtLeast(0L)
                delay(500L)
            }
        } else {
            elapsedSec = 0L
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A141D), Color(0xFF102A3A), Color(0xFF0A141D))
                )
            )
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Main)
                        ev.changes.forEach { it.consume() }
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top badges
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = (if (call.lowDataMode) AmberSim2Bright else EmeraldCallBright).copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (call.lowDataMode) Icons.Rounded.DataSaverOn else Icons.Rounded.Hd,
                                contentDescription = null,
                                tint = if (call.lowDataMode) AmberSim2Bright else EmeraldCallBright,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (call.lowDataMode) "LOW-DATA${if (call.bytesSavedKb > 0) " • -${call.bytesSavedKb} KB" else ""}" else "HD @TAG VOICE",
                                color = if (call.lowDataMode) AmberSim2Bright else EmeraldCallBright,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = onReportPeer) {
                            Icon(Icons.Rounded.Flag, contentDescription = "Report user", tint = AmberSim2Bright, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onBlockPeer) {
                            Icon(Icons.Rounded.Block, contentDescription = "Block user", tint = CrimsonBright, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                Text(
                    text = "Numberless Private Call • SIM Not Used",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.6f)
                )
            }

            // Center Peer Avatar & Status
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    if (call.speakingRemote || call.status == "ringing") {
                        Box(
                            modifier = Modifier
                                .size(144.dp)
                                .clip(CircleShape)
                                .background(CyanSipBright.copy(alpha = if (call.speakingRemote) 0.28f else 0.14f))
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = CyanSip,
                        border = BorderStroke(
                            width = if (call.speakingRemote) 3.dp else 1.5.dp,
                            color = if (call.speakingRemote) EmeraldCallBright else CyanSipBright.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.size(108.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = call.peerTag.firstOrNull()?.uppercase() ?: "@",
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = call.peerDisplay,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "@${call.peerTag}",
                    style = MaterialTheme.typography.titleSmall,
                    color = CyanSipBright
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (call.status == "accepted") formatDurationTimer(elapsedSec) else call.statusDetail,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (call.status == "accepted") EmeraldCallBright else Color.White.copy(alpha = 0.8f)
                )
                if (call.status == "accepted") {
                    Text(
                        text = when {
                            call.speakingRemote -> "@${call.peerTag} is speaking..."
                            call.speakingLocal && !call.isMuted -> "You are speaking..."
                            call.isMuted -> "Microphone muted"
                            else -> call.statusDetail
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            // Bottom Controls
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TagCallCircleBtn(
                        label = if (call.isMuted) "Unmute" else "Mute",
                        icon = if (call.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        active = call.isMuted,
                        onClick = onToggleMute
                    )
                    TagCallCircleBtn(
                        label = "Speaker",
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        active = call.isSpeaker,
                        onClick = onToggleSpeaker
                    )
                    TagCallCircleBtn(
                        label = "Low Data",
                        icon = Icons.Rounded.DataSaverOn,
                        active = call.lowDataMode,
                        onClick = onToggleLowData
                    )
                    TagCallCircleBtn(
                        label = "Chat",
                        icon = Icons.Rounded.ChatBubbleOutline,
                        active = chatOpen,
                        badge = unreadChatCount,
                        onClick = { chatOpen = !chatOpen }
                    )
                }

                if (call.status == "ringing") {
                    TextButton(onClick = onOpenVoiceNote) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = CyanSipBright, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Leave Voice Note Instead", color = CyanSipBright)
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = CrimsonAlert,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .size(width = 88.dp, height = 66.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onEndCall)
                        .testTag("tag_call_end_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.CallEnd, contentDescription = "End Call", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }

        AnimatedVisibility(
            visible = chatOpen,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            InCallLiveChatDrawer(
                title = "Live In-Call Chat • @${call.peerTag}",
                subtitle = "Messages clear automatically when call ends",
                messages = chatMessages,
                onSend = onSendChat,
                onClose = { chatOpen = false }
            )
        }
    }
}

@Composable
fun ActiveVoiceRoomOverlay(
    room: ActiveRoomState,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleLowData: () -> Unit,
    onToggleChat: (Boolean) -> Unit,
    onSendChat: (String) -> Unit,
    onLeave: () -> Unit,
    onBurnNow: () -> Unit,
    onCopyMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var showQrDialog by remember { mutableStateOf(false) }
    var showBurnConfirm by remember { mutableStateOf(false) }
    var elapsedSec by remember(room.joinedAtMs) { mutableStateOf(0L) }

    LaunchedEffect(room.joinedAtMs) {
        if (room.joinedAtMs > 0L) {
            while (true) {
                elapsedSec = ((System.currentTimeMillis() - room.joinedAtMs) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        }
    }

    val topGrad = if (room.isBurnable) {
        listOf(Color(0xFF1F0C0E), Color(0xFF331419), Color(0xFF120B0E))
    } else {
        listOf(Color(0xFF0C1222), Color(0xFF182644), Color(0xFF0B101C))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(topGrad))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Main)
                        ev.changes.forEach { it.consume() }
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (room.isBurnable) Icons.Rounded.LocalFireDepartment else Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = if (room.isBurnable) Color(0xFFFF7043) else CyanSipBright,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = room.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Code: ${room.roomCode} • ${formatDurationTimer(elapsedSec)} • ${room.members.size} online",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalIconButton(onClick = { showQrDialog = true }) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = "Room QR")
                        }
                        FilledTonalIconButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Room Code", room.roomCode))
                            onCopyMessage("Room code ${room.roomCode} copied")
                        }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy room code")
                        }
                    }
                }

                if (room.isBurnable) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFF5722).copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, Color(0xFFFF7043).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Whatshot, contentDescription = null, tint = Color(0xFFFF8A65), modifier = Modifier.size(16.dp))
                            Text(
                                text = "BURNABLE SECRET ROOM • PIN LOCKED — Room & all chat auto-delete when ended or empty.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFFCCBC)
                            )
                        }
                    }
                }
            }

            // Participant Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(room.members, key = { it.tagHandle + it.isMe }) { member ->
                    RoomMemberCard(member = member, isBurnable = room.isBurnable)
                }
            }

            // Bottom Action Bar
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TagCallCircleBtn(
                        label = if (room.isMuted) "Unmute" else "Mute",
                        icon = if (room.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        active = room.isMuted,
                        onClick = onToggleMute
                    )
                    TagCallCircleBtn(
                        label = "Speaker",
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        active = room.isSpeaker,
                        onClick = onToggleSpeaker
                    )
                    TagCallCircleBtn(
                        label = "Low Data",
                        icon = Icons.Rounded.DataSaverOn,
                        active = room.lowDataMode,
                        onClick = onToggleLowData
                    )
                    TagCallCircleBtn(
                        label = "Chat",
                        icon = Icons.Rounded.Chat,
                        active = room.chatOpen,
                        badge = room.unreadChatCount,
                        onClick = { onToggleChat(!room.chatOpen) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onLeave,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("room_leave_btn")
                    ) {
                        Icon(Icons.Rounded.ExitToApp, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Leave", color = Color.White)
                    }
                    if (room.isBurnable || room.isHost) {
                        Button(
                            onClick = { showBurnConfirm = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (room.isBurnable) Color(0xFFD84315) else CrimsonAlert
                            ),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("room_burn_btn")
                        ) {
                            Icon(
                                imageVector = if (room.isBurnable) Icons.Rounded.LocalFireDepartment else Icons.Rounded.DeleteForever,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (room.isBurnable) "Burn & Wipe" else "End Room", color = Color.White)
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = room.chatOpen,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            InCallLiveChatDrawer(
                title = if (room.isBurnable) "Ephemeral Secret Chat" else "Group Live Chat",
                subtitle = if (room.isBurnable) "Burns forever when room ends" else "Room ${room.roomCode}",
                messages = room.messages,
                onSend = onSendChat,
                onClose = { onToggleChat(false) }
            )
        }
    }

    if (showQrDialog) {
        val qrBmp = remember(room.inviteUri) { QrCodeHelper.generateQrBitmap(room.inviteUri, 480) }
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            title = { Text("Invite to ${room.title}", fontWeight = FontWeight.Bold) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (qrBmp != null) {
                        Surface(shape = RoundedCornerShape(16.dp), color = Color.White, shadowElevation = 2.dp) {
                            Image(
                                bitmap = qrBmp.asImageBitmap(),
                                contentDescription = "Room QR code",
                                modifier = Modifier.size(210.dp).padding(12.dp)
                            )
                        }
                    }
                    Text("Room Code: ${room.roomCode}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    if (room.hasPin) {
                        Text(
                            text = "Share the room PIN separately for privacy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val shareText = "Join my Salam Caller ${if (room.isBurnable) "Secret " else ""}Voice Room!\nCode: ${room.roomCode}\nLink: ${room.inviteUri}"
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    try { context.startActivity(Intent.createChooser(sendIntent, "Share Room")) } catch (_: Throwable) {}
                }) { Text("Share") }
            },
            dismissButton = {
                TextButton(onClick = { showQrDialog = false }) { Text("Close") }
            }
        )
    }

    if (showBurnConfirm) {
        AlertDialog(
            onDismissRequest = { showBurnConfirm = false },
            icon = { Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = Color(0xFFD84315)) },
            title = { Text(if (room.isBurnable) "Burn & Destroy Secret Room?" else "Close Group Room?") },
            text = {
                Text("All participants will be disconnected immediately and every chat message and audio chunk will be permanently deleted from the server.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBurnConfirm = false
                        onBurnNow()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                ) { Text(if (room.isBurnable) "Burn Now" else "End Room") }
            },
            dismissButton = {
                TextButton(onClick = { showBurnConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun RoomMemberCard(member: RoomMemberInfo, isBurnable: Boolean) {
    val accent = if (isBurnable) Color(0xFFFF7043) else CyanSipBright
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(
            width = if (member.isSpeaking && !member.isMuted) 2.dp else 1.dp,
            color = if (member.isSpeaking && !member.isMuted) EmeraldCallBright else Color.White.copy(alpha = 0.14f)
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.25f),
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = member.tagHandle.firstOrNull()?.uppercase() ?: "@",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = if (member.isMuted) CrimsonAlert else EmeraldCallBright,
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (member.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
            Text(
                text = if (member.isMe) "${member.displayName} (You)" else member.displayName,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "@${member.tagHandle}${if (member.isHost) " • Host" else ""}",
                color = accent,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TagCallCircleBtn(
    label: String,
    icon: ImageVector,
    active: Boolean,
    badge: Int = 0,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Surface(
                shape = CircleShape,
                color = if (active) Color(0xFFE3E3E3) else Color.White.copy(alpha = 0.14f),
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClick)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (active) Color(0xFF131314) else Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            if (badge > 0) {
                Surface(
                    shape = CircleShape,
                    color = CrimsonAlert,
                    modifier = Modifier.align(Alignment.TopEnd).size(20.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (badge > 9) "9+" else badge.toString(),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) Color.White else Color.White.copy(alpha = 0.78f)
        )
    }
}

/**
 * Reusable live text chat drawer overlaid during active SIP calls, @Tag calls,
 * Group Voice Rooms, and Burnable Secret Rooms.
 */
@Composable
fun InCallLiveChatDrawer(
    title: String,
    subtitle: String,
    messages: List<CallLiveChatMessage>,
    onSend: (String) -> Unit,
    onClose: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            try { listState.animateScrollToItem(messages.lastIndex) } catch (_: Throwable) {}
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.56f)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        color = Color(0xFF141923),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 14.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                    Text(subtitle, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("incall_chat_close_btn")) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close chat", tint = Color.White)
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No messages yet. Send a live note during the call!",
                        color = Color.White.copy(alpha = 0.55f),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (msg.isMe) Alignment.End else Alignment.Start
                        ) {
                            Text(
                                text = if (msg.isMe) "You" else msg.senderLabel,
                                color = if (msg.isMe) CyanSipBright else Color.White.copy(alpha = 0.65f),
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 16.dp,
                                    topEnd = 16.dp,
                                    bottomStart = if (msg.isMe) 16.dp else 4.dp,
                                    bottomEnd = if (msg.isMe) 4.dp else 16.dp
                                ),
                                color = if (msg.isMe) GoogleBlue else Color.White.copy(alpha = 0.12f),
                                modifier = Modifier.widthIn(max = 280.dp)
                            ) {
                                Text(
                                    text = msg.body,
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(500) },
                    placeholder = { Text("Type a live message...", color = Color.White.copy(alpha = 0.45f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = CyanSipBright,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                    ),
                    shape = CircleShape,
                    modifier = Modifier.weight(1f).testTag("incall_chat_input")
                )
                FilledIconButton(
                    onClick = {
                        val t = draft.trim()
                        if (t.isNotEmpty()) {
                            draft = ""
                            onSend(t)
                        }
                    },
                    enabled = draft.isNotBlank(),
                    modifier = Modifier.size(48.dp).testTag("incall_chat_send_btn")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                }
            }
        }
    }
}

@Composable
fun VoiceNoteRecorderDialog(
    targetTag: String,
    contextNote: String,
    lowDataMode: Boolean,
    playbackState: VoiceNotePlaybackState,
    onStartRecord: () -> Unit,
    onStopAndSend: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = null,
                tint = if (playbackState.isRecording) CrimsonAlert else MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Voice Note to @${targetTag.removePrefix("@")}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (contextNote.isNotBlank()) {
                    Text(
                        text = contextNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = (if (lowDataMode) AmberSim2 else EmeraldCall).copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (lowDataMode) "Low-Data AMR-NB (~1.5 KB/s)" else "Clear AAC Voice (~3 KB/s)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (lowDataMode) AmberSim2 else EmeraldCall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                // Live Equalizer Bars
                Row(
                    modifier = Modifier.height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val factors = listOf(0.45f, 0.75f, 1.0f, 0.65f, 0.9f, 0.55f, 0.85f, 0.5f, 0.7f)
                    factors.forEachIndexed { idx, f ->
                        val h = if (playbackState.isRecording) {
                            (10f + 34f * (playbackState.recordAmplitude * f + ((idx % 3) * 0.08f)).coerceIn(0.05f, 1f)).dp
                        } else {
                            8.dp
                        }
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .height(h)
                                .clip(CircleShape)
                                .background(
                                    if (playbackState.isRecording) CrimsonAlert
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                )
                        )
                    }
                }

                val mm = playbackState.recordDurationSec / 60
                val ss = playbackState.recordDurationSec % 60
                Text(
                    text = String.format("%d:%02d / 1:00", mm, ss),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (playbackState.isRecording) CrimsonAlert else MaterialTheme.colorScheme.onSurface
                )

                if (playbackState.isSending) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Sending voice note...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            if (playbackState.isRecording) {
                Button(
                    onClick = onStopAndSend,
                    enabled = !playbackState.isSending && playbackState.recordDurationSec >= 1,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldCall),
                    modifier = Modifier.testTag("voice_note_send_btn")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Stop & Send")
                }
            } else {
                Button(
                    onClick = onStartRecord,
                    enabled = !playbackState.isSending,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                    modifier = Modifier.testTag("voice_note_record_btn")
                ) {
                    Icon(Icons.Rounded.FiberManualRecord, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Start Recording")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, enabled = !playbackState.isSending) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ReportTagUserDialog(
    targetTag: String,
    onSubmit: (reason: String, details: String, alsoBlock: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val reasons = listOf("Spam / Unwanted calls", "Harassment / Abuse", "Scam / Fraud", "Impersonation", "Inappropriate content", "Other")
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var details by remember { mutableStateOf("") }
    var alsoBlock by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Flag, contentDescription = null, tint = AmberSim2) },
        title = { Text("Report @${targetTag.removePrefix("@")}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Select a reason so Salam Caller Admin can review this account:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                reasons.forEach { r ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedReason = r }
                            .padding(vertical = 3.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedReason == r, onClick = { selectedReason = r })
                        Text(r, style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(400) },
                    label = { Text("Additional details (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Also block this @tag immediately", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium))
                    Switch(checked = alsoBlock, onCheckedChange = { alsoBlock = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedReason, details, alsoBlock) },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                modifier = Modifier.testTag("report_submit_btn")
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
