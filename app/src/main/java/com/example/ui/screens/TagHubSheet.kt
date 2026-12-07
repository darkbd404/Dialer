package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.NearbyLanPeer
import com.example.QrCodeHelper
import com.example.TagDirectoryUser
import com.example.TagHubState
import com.example.TagVoiceNoteItem
import com.example.VoiceNotePlaybackState
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full-screen @Tag Private Calling Hub:
 * 1) @Tag & QR (claim handle without phone number/SIM, scannable QR card, 1-tap direct @tag call)
 * 2) Directory (discover public online @tag users, 1-tap Call / Voice Note / Block / Report)
 * 3) Rooms (Group Voice Call rooms & PIN-locked Burnable Secret Rooms with auto-wipe)
 * 4) Voice Notes (inbox for missed/unanswered call notes & direct audio notes with inline playback)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagHubSheet(
    initialTab: Int = 0,
    prefillRoomCode: String = "",
    hubState: TagHubState,
    lowDataMode: Boolean,
    voiceNotePlayback: VoiceNotePlaybackState,
    onRefreshAll: () -> Unit,
    onSaveProfile: (handle: String, displayName: String, bio: String, hideDir: Boolean, lowData: Boolean) -> Unit,
    onToggleLowData: (Boolean) -> Unit,
    onSearchDirectory: (String) -> Unit,
    onCallTag: (tagHandle: String, displayName: String) -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenVoiceNoteRecorder: (targetTag: String, contextNote: String) -> Unit,
    onPlayVoiceNote: (TagVoiceNoteItem) -> Unit,
    onDeleteVoiceNote: (String) -> Unit,
    onCreateRoom: (title: String, isBurnable: Boolean, pin: String) -> Unit,
    onJoinRoom: (code: String, pin: String) -> Unit,
    onBlockTag: (String) -> Unit,
    onReportTag: (String) -> Unit,
    onOpenPrivacyLock: () -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
    localLanIp: String = "",
    nearbyPeers: List<NearbyLanPeer> = emptyList(),
    onRefreshNearby: () -> Unit = {},
    onCallOfflineLan: (ip: String, tag: String, display: String) -> Unit = { _, _, _ -> },
    onSyncTagNow: () -> Unit = {}
) {
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab.coerceIn(0, 3)) }

    LaunchedEffect(Unit) {
        onRefreshAll()
    }

    LaunchedEffect(prefillRoomCode) {
        if (prefillRoomCode.isNotBlank()) selectedTab = 2
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Main)
                        ev.changes.forEach { it.consume() }
                    }
                }
            },
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "@Tag Private Calling",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = if (hubState.profile.isClaimed) {
                                "${QrCodeHelper.fullDomainTag(hubState.profile.tagHandle)}"
                            } else {
                                "Claim @username@${QrCodeHelper.TAG_DOMAIN} • No SIM needed"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanSip,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("tag_hub_close")) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Close")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenQrScanner, modifier = Modifier.testTag("tag_hub_scan_qr")) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan QR")
                    }
                    IconButton(onClick = onOpenPrivacyLock, modifier = Modifier.testTag("tag_hub_privacy_btn")) {
                        Icon(Icons.Rounded.Shield, contentDescription = "Privacy & Decoy Lock")
                    }
                }
            )

            // 4-tab switcher
            val tabItems = listOf(
                Triple(0, "@Tag & QR", Icons.Rounded.QrCode2),
                Triple(1, "Directory", Icons.Rounded.Explore),
                Triple(2, "Rooms", Icons.Rounded.LocalFireDepartment),
                Triple(3, if (hubState.unreadVoiceNotesCount > 0) "Voice (${hubState.unreadVoiceNotesCount})" else "Voice", Icons.Rounded.GraphicEq)
            )
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 12.dp,
                containerColor = MaterialTheme.colorScheme.surface,
                divider = { HorizontalDivider() }
            ) {
                tabItems.forEach { (idx, label, icon) ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = {
                            selectedTab = idx
                            if (idx == 1) onSearchDirectory(hubState.directoryQuery)
                        },
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                        },
                        modifier = Modifier.testTag("tag_hub_tab_$idx")
                    )
                }
            }

            if (hubState.serverNeedsUpdate) {
                Surface(
                    color = AmberSim2.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = AmberSim2, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Upload updated admin-panel/api.php to cPanel to activate live @Tag calling, Secret Rooms & Voice Notes.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                when (selectedTab) {
                    0 -> TagProfileAndQrTab(
                        hubState = hubState,
                        lowDataMode = lowDataMode,
                        localLanIp = localLanIp,
                        nearbyPeers = nearbyPeers,
                        onRefreshNearby = onRefreshNearby,
                        onCallOfflineLan = onCallOfflineLan,
                        onSyncTagNow = onSyncTagNow,
                        onSaveProfile = onSaveProfile,
                        onToggleLowData = onToggleLowData,
                        onCallTag = onCallTag,
                        onOpenQrScanner = onOpenQrScanner,
                        onOpenVoiceNoteRecorder = onOpenVoiceNoteRecorder,
                        onOpenPrivacyLock = onOpenPrivacyLock,
                        onShowMessage = onShowMessage
                    )
                    1 -> TagDirectoryTab(
                        hubState = hubState,
                        onSearch = onSearchDirectory,
                        onCallTag = onCallTag,
                        onVoiceNote = { u -> onOpenVoiceNoteRecorder(u.tagHandle, "Voice message to @${u.tagHandle}") },
                        onBlock = onBlockTag,
                        onReport = onReportTag
                    )
                    2 -> RoomsAndSecretTab(
                        prefillRoomCode = prefillRoomCode,
                        onCreateRoom = onCreateRoom,
                        onJoinRoom = onJoinRoom,
                        onOpenQrScanner = onOpenQrScanner
                    )
                    else -> VoiceNotesInboxTab(
                        hubState = hubState,
                        playback = voiceNotePlayback,
                        onRefresh = onRefreshAll,
                        onPlay = onPlayVoiceNote,
                        onDelete = onDeleteVoiceNote,
                        onCallBack = { tag -> onCallTag(tag, "@$tag") },
                        onReplyNote = { tag -> onOpenVoiceNoteRecorder(tag, "Reply voice note to @$tag") }
                    )
                }
            }
        }
    }
}

@Composable
private fun TagProfileAndQrTab(
    hubState: TagHubState,
    lowDataMode: Boolean,
    localLanIp: String,
    nearbyPeers: List<NearbyLanPeer>,
    onRefreshNearby: () -> Unit,
    onCallOfflineLan: (ip: String, tag: String, display: String) -> Unit,
    onSyncTagNow: () -> Unit,
    onSaveProfile: (String, String, String, Boolean, Boolean) -> Unit,
    onToggleLowData: (Boolean) -> Unit,
    onCallTag: (String, String) -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenVoiceNoteRecorder: (String, String) -> Unit,
    onOpenPrivacyLock: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val prof = hubState.profile
    var editHandle by remember(prof.tagHandle) { mutableStateOf(prof.tagHandle) }
    var editDisplay by remember(prof.displayName) { mutableStateOf(prof.displayName) }
    var editBio by remember(prof.bio) { mutableStateOf(prof.bio) }
    var hideDir by remember(prof.hideFromDirectory) { mutableStateOf(prof.hideFromDirectory) }
    var directTarget by remember { mutableStateOf("") }
    var manualLanIp by remember { mutableStateOf("") }
    var editingProfile by remember(prof.isClaimed) { mutableStateOf(!prof.isClaimed) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Direct @Tag Call Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Call by @Tag (No Number)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Surface(
                            shape = CircleShape,
                            color = (if (lowDataMode) AmberSim2 else EmeraldCall).copy(alpha = 0.14f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onToggleLowData(!lowDataMode) }
                                .testTag("tag_low_data_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (lowDataMode) Icons.Rounded.DataSaverOn else Icons.Rounded.Hd,
                                    contentDescription = null,
                                    tint = if (lowDataMode) AmberSim2 else EmeraldCall,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (lowDataMode) "Low-Data ON" else "HD Audio",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (lowDataMode) AmberSim2 else EmeraldCall
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = directTarget,
                        onValueChange = { directTarget = it },
                        placeholder = { Text("@user or @user@${QrCodeHelper.TAG_DOMAIN}") },
                        leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = onOpenQrScanner) {
                                Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan QR")
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("direct_tag_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onCallTag(directTarget, "") },
                            enabled = directTarget.trim().length >= 3,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldCall),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("direct_tag_call_btn")
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("HD Voice Call")
                        }
                        FilledTonalButton(
                            onClick = { onOpenVoiceNoteRecorder(directTarget, "Direct voice note") },
                            enabled = directTarget.trim().length >= 3,
                            shape = CircleShape,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Mic, contentDescription = "Voice Note", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Offline Nearby Wi-Fi / Hotspot Call Card (0 MB Internet Required)
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, CyanSip.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = CyanSip.copy(alpha = 0.14f),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.WifiTethering,
                                        contentDescription = null,
                                        tint = CyanSip,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Offline Nearby Call (0 MB)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = if (localLanIp.isNotBlank()) {
                                        "Your Local IP: $localLanIp • Same Wi-Fi / Hotspot"
                                    } else {
                                        "Join same Wi-Fi or open Phone Hotspot"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (localLanIp.isNotBlank()) EmeraldCall else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = onRefreshNearby,
                            modifier = Modifier.size(40.dp).testTag("offline_nearby_refresh_btn")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Scan nearby phones", tint = CyanSip)
                        }
                    }

                    if (nearbyPeers.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Scanning same Wi-Fi / Hotspot for nearby Salam Caller phones... Or scan their QR / dial their Local IP below.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            nearbyPeers.forEach { peer ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = EmeraldCall.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, EmeraldCall.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(EmeraldCall)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = peer.label,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    if (peer.tagHandle.isNotBlank()) append("@${peer.tagHandle} • ")
                                                    append(peer.ipAddress)
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Button(
                                            onClick = { onCallOfflineLan(peer.ipAddress, peer.tagHandle, peer.label) },
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldCall),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .height(38.dp)
                                                .testTag("offline_peer_call_${peer.ipAddress}")
                                        ) {
                                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("0 MB", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = manualLanIp,
                            onValueChange = { raw ->
                                manualLanIp = raw.filter { ch -> ch in '0'..'9' || ch == '.' }.take(15)
                            },
                            placeholder = { Text("Direct IP (e.g. 192.168.43.1)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("offline_manual_ip_input")
                        )
                        FilledTonalButton(
                            onClick = {
                                val cleanIp = manualLanIp.trim()
                                if (QrCodeHelper.isPrivateLanIpv4(cleanIp)) {
                                    onCallOfflineLan(cleanIp, "", "Nearby $cleanIp")
                                } else {
                                    onShowMessage("Enter a valid local Wi-Fi/Hotspot IP (e.g. 192.168.x.x)")
                                }
                            },
                            enabled = QrCodeHelper.isPrivateLanIpv4(manualLanIp.trim()),
                            shape = CircleShape,
                            modifier = Modifier.height(50.dp).testTag("offline_manual_ip_call_btn")
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = "Call local IP", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Call")
                        }
                    }
                    Text(
                        text = "0 MB internet needed on the same Wi-Fi router or Mobile Hotspot (even with mobile data OFF). Long-distance calls use 4G/5G/Wi-Fi.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // My QR Card (when claimed)
        if (prof.isClaimed && !editingProfile) {
            item {
                val fullDomainHandle = QrCodeHelper.fullDomainTag(prof.tagHandle)
                val qrInviteUri = QrCodeHelper.tagInviteUri(prof.tagHandle, localLanIp)
                val shareWebUrl = QrCodeHelper.tagShareWebLink(prof.tagHandle)
                val qrBmp = remember(qrInviteUri) { QrCodeHelper.generateQrBitmap(qrInviteUri, 520) }
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                    shadowElevation = 4.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF0A3240), Color(0xFF0B57D0))
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.16f)) {
                                    Text(
                                        text = if (prof.hideFromDirectory) "Hidden • QR/Tag Only" else "Public • ${QrCodeHelper.TAG_DOMAIN}",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                TextButton(onClick = { editingProfile = true }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Edit @Tag", color = Color.White)
                                }
                            }

                            if (hubState.pendingSync) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = AmberSim2.copy(alpha = 0.24f),
                                    border = BorderStroke(1.dp, AmberSim2.copy(alpha = 0.65f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Saved Locally • Offline Ready",
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                            )
                                            if (hubState.lastSyncError.isNotBlank()) {
                                                Text(
                                                    text = hubState.lastSyncError,
                                                    color = Color.White.copy(alpha = 0.85f),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        TextButton(
                                            onClick = onSyncTagNow,
                                            enabled = !hubState.isSavingProfile,
                                            modifier = Modifier.testTag("tag_sync_now_btn")
                                        ) {
                                            Text(
                                                text = if (hubState.isSavingProfile) "Syncing..." else "Sync",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            if (qrBmp != null) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = Color.White,
                                    shadowElevation = 6.dp
                                ) {
                                    Image(
                                        bitmap = qrBmp.asImageBitmap(),
                                        contentDescription = "My @tag QR code",
                                        modifier = Modifier.size(200.dp).padding(12.dp)
                                    )
                                }
                            }

                            if (localLanIp.isNotBlank()) {
                                Surface(shape = CircleShape, color = EmeraldCall.copy(alpha = 0.26f)) {
                                    Text(
                                        text = "Works Online + Offline Wi-Fi QR ($localLanIp)",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Text(
                                text = prof.displayName.ifBlank { "@${prof.tagHandle}" },
                                color = Color.White,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = fullDomainHandle,
                                color = CyanSipBright,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                textAlign = TextAlign.Center
                            )
                            if (prof.bio.isNotBlank()) {
                                Text(
                                    text = prof.bio,
                                    color = Color.White.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("Salam Caller @Tag", "$fullDomainHandle ($shareWebUrl)"))
                                        onShowMessage("Copied $fullDomainHandle invite link")
                                    },
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy", color = Color.White)
                                }
                                Button(
                                    onClick = {
                                        val text = "Call me on Salam Caller without sharing phone numbers!\nMy @Tag: $fullDomainHandle\nDirect Link: $shareWebUrl"
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, text)
                                        }
                                        try { context.startActivity(Intent.createChooser(share, "Share @Tag")) } catch (_: Throwable) {}
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0A3240)),
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share Link")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Claim / Edit @Tag Profile Form
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (prof.isClaimed) "Edit Your @Tag Profile" else "Claim Your Unique @Tag",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "No phone number or SIM needed. Creates @username@${QrCodeHelper.TAG_DOMAIN} — saves instantly even offline and auto-syncs online.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (hubState.lastSyncError.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AmberSim2.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = hubState.lastSyncError,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                        OutlinedTextField(
                            value = editHandle,
                            onValueChange = { editHandle = it.lowercase().filter { ch -> ch in 'a'..'z' || ch in '0'..'9' || ch == '_' }.take(24) },
                            label = { Text("Unique @username") },
                            prefix = { Text("@") },
                            suffix = {
                                Text(
                                    text = "@${QrCodeHelper.TAG_DOMAIN}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanSip
                                )
                            },
                            placeholder = { Text("salam_caller") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("claim_tag_handle_input")
                        )
                        OutlinedTextField(
                            value = editDisplay,
                            onValueChange = { editDisplay = it.take(50) },
                            label = { Text("Display Name") },
                            placeholder = { Text("Your name or alias") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = editBio,
                            onValueChange = { editBio = it.take(120) },
                            label = { Text("Short status / bio (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Hide from public directory", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                                Text("Reachable only via QR code or exact @tag", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = hideDir, onCheckedChange = { hideDir = it })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (prof.isClaimed) {
                                OutlinedButton(onClick = { editingProfile = false }, modifier = Modifier.weight(1f)) {
                                    Text("Cancel")
                                }
                            }
                            Button(
                                onClick = {
                                    onSaveProfile(editHandle, editDisplay, editBio, hideDir, lowDataMode)
                                    editingProfile = false
                                },
                                enabled = !hubState.isSavingProfile && QrCodeHelper.isValidTag(editHandle),
                                shape = CircleShape,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("claim_tag_save_btn")
                            ) {
                                if (hubState.isSavingProfile) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                } else {
                                    Text(if (prof.isClaimed) "Save Changes" else "Claim @Tag & Create QR")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Privacy & Decoy Lock Shortcut Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = onOpenPrivacyLock)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Calculate, contentDescription = null, tint = CyanSip, modifier = Modifier.size(26.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Smart Privacy, Calculator & Decoy Lock", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Text("App lock PIN, working calculator disguise, directory hide & blocked @tags (${hubState.blockedTags.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                }
            }
        }

        // Compliance / Software Info Note
        item {
            Text(
                text = "Online @Tag calling uses ${QrCodeHelper.TAG_DOMAIN} (4G/5G/Wi-Fi). Offline Nearby calls work with 0 MB internet on the same Wi-Fi or Mobile Hotspot.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun TagDirectoryTab(
    hubState: TagHubState,
    onSearch: (String) -> Unit,
    onCallTag: (String, String) -> Unit,
    onVoiceNote: (TagDirectoryUser) -> Unit,
    onBlock: (String) -> Unit,
    onReport: (String) -> Unit
) {
    var query by remember { mutableStateOf(hubState.directoryQuery) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search @tag or display name...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier.weight(1f)
            )
            FilledTonalIconButton(onClick = { onSearch(query) }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Search")
            }
        }

        if (hubState.isLoadingDirectory) {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (hubState.directoryUsers.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.PersonSearch, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("No public @tags found", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Users who hide from the directory can still be reached by exact @tag or QR code scan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(hubState.directoryUsers, key = { it.tagHandle }) { user ->
                    var menuOpen by remember { mutableStateOf(false) }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                Surface(shape = CircleShape, color = CyanSip.copy(alpha = 0.16f), modifier = Modifier.size(46.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = user.tagHandle.firstOrNull()?.uppercase() ?: "@",
                                            color = CyanSip,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 19.sp
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(if (user.online) EmeraldCallBright else MaterialTheme.colorScheme.outline)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.displayName.ifBlank { "@${user.tagHandle}" }, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("@${user.tagHandle} • ${if (user.online) "Online" else "Away"}", style = MaterialTheme.typography.labelSmall, color = if (user.online) EmeraldCall else MaterialTheme.colorScheme.onSurfaceVariant)
                                if (user.bio.isNotBlank()) {
                                    Text(user.bio, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            FilledIconButton(
                                onClick = { onCallTag(user.tagHandle, user.displayName) },
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = EmeraldCall),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Rounded.Call, contentDescription = "Call @${user.tagHandle}", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onVoiceNote(user) }) {
                                Icon(Icons.Rounded.Mic, contentDescription = "Send voice note", tint = MaterialTheme.colorScheme.primary)
                            }
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Block @${user.tagHandle}") },
                                        leadingIcon = { Icon(Icons.Rounded.Block, contentDescription = null, tint = CrimsonAlert) },
                                        onClick = { menuOpen = false; onBlock(user.tagHandle) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Report user") },
                                        leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null, tint = AmberSim2) },
                                        onClick = { menuOpen = false; onReport(user.tagHandle) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomsAndSecretTab(
    prefillRoomCode: String,
    onCreateRoom: (title: String, isBurnable: Boolean, pin: String) -> Unit,
    onJoinRoom: (code: String, pin: String) -> Unit,
    onOpenQrScanner: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var isBurnable by remember { mutableStateOf(true) }
    var createPin by remember { mutableStateOf("") }
    var joinCode by remember(prefillRoomCode) { mutableStateOf(prefillRoomCode) }
    var joinPin by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Create Room Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (isBurnable) 1.5.dp else 1.dp,
                    color = if (isBurnable) Color(0xFFFF7043).copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = if (isBurnable) Icons.Rounded.LocalFireDepartment else Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = if (isBurnable) Color(0xFFD84315) else MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (isBurnable) "Create Burnable Secret Room" else "Create Group Voice Room",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    Text(
                        text = if (isBurnable) {
                            "PIN-locked ephemeral voice & live chat room. Room, audio & every message are permanently deleted the moment the call ends or is empty."
                        } else {
                            "Multi-friend internet HD group voice room with built-in live text chat and QR invite."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isBurnable,
                            onClick = { isBurnable = true },
                            leadingIcon = { Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Burnable Secret") },
                            modifier = Modifier.testTag("room_mode_burnable")
                        )
                        FilterChip(
                            selected = !isBurnable,
                            onClick = { isBurnable = false },
                            leadingIcon = { Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Group Voice") },
                            modifier = Modifier.testTag("room_mode_group")
                        )
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(48) },
                        label = { Text("Room Name") },
                        placeholder = { Text(if (isBurnable) "Private Team Sync" else "Friends Hangout") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("room_title_input")
                    )

                    OutlinedTextField(
                        value = createPin,
                        onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) createPin = it },
                        label = { Text(if (isBurnable) "Secret PIN (Required, 4–8 digits)" else "Room PIN (Optional)") },
                        leadingIcon = { Icon(Icons.Rounded.Pin, contentDescription = null) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("room_create_pin_input")
                    )

                    Button(
                        onClick = { onCreateRoom(title, isBurnable, createPin) },
                        enabled = !isBurnable || createPin.length in 4..8,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isBurnable) Color(0xFFD84315) else MaterialTheme.colorScheme.primary
                        ),
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("room_create_btn")
                    ) {
                        Icon(
                            imageVector = if (isBurnable) Icons.Rounded.Whatshot else Icons.Rounded.Groups,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isBurnable) "Start Burnable Secret Room" else "Start Group Voice Room")
                    }
                }
            }
        }

        // Join Room Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Join Existing Room", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        TextButton(onClick = onOpenQrScanner) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Scan QR")
                        }
                    }

                    OutlinedTextField(
                        value = joinCode,
                        onValueChange = { joinCode = it.uppercase().filter(Char::isLetterOrDigit).take(12) },
                        label = { Text("Room Code (e.g. X7K9M2)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("room_join_code_input")
                    )

                    OutlinedTextField(
                        value = joinPin,
                        onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) joinPin = it },
                        label = { Text("Room PIN (if PIN-locked)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("room_join_pin_input")
                    )

                    FilledTonalButton(
                        onClick = { onJoinRoom(joinCode, joinPin) },
                        enabled = joinCode.length >= 5,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("room_join_btn")
                    ) {
                        Icon(Icons.Rounded.MeetingRoom, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Join Voice Room")
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceNotesInboxTab(
    hubState: TagHubState,
    playback: VoiceNotePlaybackState,
    onRefresh: () -> Unit,
    onPlay: (TagVoiceNoteItem) -> Unit,
    onDelete: (String) -> Unit,
    onCallBack: (String) -> Unit,
    onReplyNote: (String) -> Unit
) {
    val df = remember { SimpleDateFormat("MMM d, hh:mm a", Locale.getDefault()) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Voice Messages (${hubState.voiceNotes.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            TextButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Refresh")
            }
        }

        if (hubState.isLoadingNotes) {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (hubState.voiceNotes.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("No voice notes yet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "When a call isn't answered or someone drops you an audio note, it appears right here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(hubState.voiceNotes, key = { it.noteId }) { item ->
                    val isPlaying = playback.playingNoteId == item.noteId
                    val isLoading = playback.loadingNoteId == item.noteId
                    val peerTag = if (item.isOutgoing) item.recipientTag else item.senderTag
                    val kb = (item.sizeBytes / 1024).coerceAtLeast(1)

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (!item.isOutgoing && !item.isRead) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FilledIconButton(
                                    onClick = { onPlay(item) },
                                    modifier = Modifier.size(44.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = if (isPlaying) CrimsonAlert else MaterialTheme.colorScheme.primary
                                    )
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                    } else {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                            contentDescription = if (isPlaying) "Stop" else "Play",
                                            tint = Color.White
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (item.isOutgoing) "Sent to @$peerTag" else "${item.senderDisplay} (@${item.senderTag})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${item.durationSec}s • ${kb} KB • ${if (item.codec == "amr_nb") "Low-Data" else "AAC"} • ${if (item.createdAt > 0L) df.format(Date(item.createdAt * 1000L)) else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (item.contextNote.isNotBlank()) {
                                        Text(item.contextNote, style = MaterialTheme.typography.labelSmall, color = CyanSip, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                IconButton(onClick = { onDelete(item.noteId) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            if (isPlaying) {
                                LinearProgressIndicator(
                                    progress = { playback.playbackProgress },
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { onCallBack(peerTag) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Call @$peerTag", style = MaterialTheme.typography.labelSmall)
                                }
                                TextButton(onClick = { onReplyNote(peerTag) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                                    Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reply Note", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
