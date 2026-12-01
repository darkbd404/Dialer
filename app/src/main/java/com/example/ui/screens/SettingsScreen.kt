package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.DialerUiState
import com.example.IPDialFeatureStore
import com.example.RecordingEntry
import com.example.formatTimestampShort
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: DialerUiState,
    onRequestDefaultDialer: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    onRequestAllPermissions: () -> Unit,
    onSelectDefaultChannel: (String) -> Unit,
    onToggleAutoRecord: (Boolean) -> Unit,
    onToggleRecordingTone: (Boolean) -> Unit,
    onToggleBackgroundService: (Boolean) -> Unit,
    onSelectTheme: (String) -> Unit,
    onSaveSipAccount: (
        server: String,
        username: String,
        password: String,
        port: String,
        transport: String,
        accountName: String,
        balanceApiUrl: String,
        balanceApiToken: String
    ) -> Unit,
    onLogoutSip: () -> Unit,
    onPlayRecording: (RecordingEntry) -> Unit,
    onExportRecording: (RecordingEntry) -> Unit,
    onDeleteRecording: (RecordingEntry) -> Unit
) {
    var showSipAccountSheet by remember { mutableStateOf(false) }
    var showRecordingsSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Manage SIM routing, SIP account, recording & permissions",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Clean SIP Profile Card (opens clean modal sheet instead of cluttering page!)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .clickable { showSipAccountSheet = true }
                .testTag("open_sip_account_sheet"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (state.sipRegistered) EmeraldCall.copy(alpha = 0.16f)
                            else CobaltPrimary.copy(alpha = 0.16f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = if (state.sipRegistered) EmeraldCall else CobaltPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    val accountLabel = if (state.sipUsername.isNotBlank() && state.sipServer.isNotBlank())
                        "${state.sipUsername}@${state.sipServer}"
                    else
                        "Configure SIP / VoIP Account"
                    Text(
                        text = accountLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    val bal = if (state.balanceText.isNotBlank())
                        " • Bal: ${state.balanceText} ${state.balanceCurrency}".trim()
                    else ""
                    Text(
                        text = "${if (state.sipRegistered) "Online" else state.sipStatusText} (${state.sipTransport})$bal",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state.sipRegistered) EmeraldCall else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Edit SIP",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Calling & System Reliability
        SettingsGroupTitle("Calling & Reliability")
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp
        ) {
            Column {
                // Default Channel Segmented Control
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SquircleBadge(Icons.Rounded.SwapCalls, CobaltPrimary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Default Call Channel", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Channel used when tapping Call",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            IPDialFeatureStore.CHANNEL_ASK to "Ask",
                            IPDialFeatureStore.CHANNEL_SIM1 to "SIM 1",
                            IPDialFeatureStore.CHANNEL_SIM2 to "SIM 2",
                            IPDialFeatureStore.CHANNEL_SIP to "SIP"
                        ).forEach { (code, label) ->
                            val selected = state.defaultChannel == code
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(CircleShape)
                                    .clickable { onSelectDefaultChannel(code) },
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsHairline()

                SettingsRowItem(
                    icon = Icons.Rounded.PhoneAndroid,
                    badgeColor = IndigoAccent,
                    title = "Default Phone App",
                    subtitle = if (state.isDefaultDialer) "Active default dialer" else "Tap to set as default dialer",
                    pillText = if (state.isDefaultDialer) "Active" else "Set",
                    pillColor = if (state.isDefaultDialer) EmeraldCall else CobaltPrimary,
                    onClick = onRequestDefaultDialer
                )

                SettingsHairline()

                SettingsRowItem(
                    icon = Icons.Rounded.BatteryChargingFull,
                    badgeColor = AmberSim2,
                    title = "Battery Optimization",
                    subtitle = if (state.isIgnoringBatteryOpt) "Unrestricted background SIP" else "Exempt app to keep SIP alive",
                    pillText = if (state.isIgnoringBatteryOpt) "Allowed" else "Fix",
                    pillColor = if (state.isIgnoringBatteryOpt) EmeraldCall else AmberSim2,
                    onClick = onRequestBatteryOptimization
                )

                SettingsHairline()

                SettingsSwitchItem(
                    icon = Icons.Rounded.Sync,
                    badgeColor = CyanSip,
                    title = "Background SIP Service",
                    subtitle = "Auto-reconnect on Wi-Fi / mobile switch",
                    checked = state.backgroundServiceEnabled,
                    onCheckedChange = onToggleBackgroundService
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Call Recording & Legal Disclosure
        SettingsGroupTitle("Call Recording & Disclosure")
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp
        ) {
            Column {
                SettingsSwitchItem(
                    icon = Icons.Rounded.FiberManualRecord,
                    badgeColor = CrimsonAlert,
                    title = "Auto-Record Calls",
                    subtitle = "Shows status-bar notification & in-call banner",
                    checked = state.autoRecordEnabled,
                    onCheckedChange = onToggleAutoRecord
                )

                SettingsHairline()

                SettingsSwitchItem(
                    icon = Icons.Rounded.NotificationsActive,
                    badgeColor = AmberSim2,
                    title = "Audible Start Tone",
                    subtitle = "Play brief disclosure beep when recording starts",
                    checked = state.recordingToneEnabled,
                    onCheckedChange = onToggleRecordingTone
                )

                SettingsHairline()

                SettingsRowItem(
                    icon = Icons.Rounded.GraphicEq,
                    badgeColor = EmeraldCall,
                    title = "Call Recordings Vault",
                    subtitle = "Play, export, or delete saved recordings",
                    pillText = "${state.recordings.size} files",
                    pillColor = MaterialTheme.colorScheme.primary,
                    onClick = { showRecordingsSheet = true }
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Permissions Compact Grid
        SettingsGroupTitle("Permissions")
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PermissionPillCard("Phone & SIM", state.hasPhonePermission, onRequestAllPermissions, Modifier.weight(1f))
                    PermissionPillCard("Contacts", state.hasContactsPermission, onRequestAllPermissions, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PermissionPillCard("Microphone", state.hasAudioPermission, onRequestAllPermissions, Modifier.weight(1f))
                    PermissionPillCard("Notifications", state.hasNotificationPermission, onRequestAllPermissions, Modifier.weight(1f))
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Appearance
        SettingsGroupTitle("Appearance")
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("System", "Dark", "Light").forEach { mode ->
                    val selected = state.themePreference.equals(mode, ignoreCase = true)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .clickable { onSelectTheme(mode) },
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = mode,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }

    if (showSipAccountSheet) {
        SipConfigBottomSheet(
            state = state,
            onDismiss = { showSipAccountSheet = false },
            onSave = { srv, usr, pw, port, tr, name, balUrl, balToken ->
                onSaveSipAccount(srv, usr, pw, port, tr, name, balUrl, balToken)
                showSipAccountSheet = false
            },
            onLogout = {
                onLogoutSip()
                showSipAccountSheet = false
            }
        )
    }

    if (showRecordingsSheet) {
        RecordingsVaultSheet(
            recordings = state.recordings,
            playingPath = state.playingRecordingPath,
            onPlay = onPlayRecording,
            onExport = onExportRecording,
            onDelete = onDeleteRecording,
            onDismiss = { showRecordingsSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SipConfigBottomSheet(
    state: DialerUiState,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String) -> Unit,
    onLogout: () -> Unit
) {
    var server by remember(state.sipServer) { mutableStateOf(state.sipServer) }
    var username by remember(state.sipUsername) { mutableStateOf(state.sipUsername) }
    var password by remember(state.sipPassword) { mutableStateOf(state.sipPassword) }
    var port by remember(state.sipPort) { mutableStateOf(state.sipPort.ifBlank { "5060" }) }
    var transport by remember(state.sipTransport) { mutableStateOf(state.sipTransport.ifBlank { "UDP" }) }
    var accountName by remember(state.sipAccountName) { mutableStateOf(state.sipAccountName) }
    var balanceUrl by remember(state.balanceApiUrl) { mutableStateOf(state.balanceApiUrl) }
    var balanceToken by remember(state.balanceApiToken) { mutableStateOf(state.balanceApiToken) }
    var showPassword by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("SIP Account & Balance API", style = MaterialTheme.typography.titleLarge)
            Text(
                "Enter your SIP provider credentials and optional billing endpoint.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = server,
                onValueChange = { server = it },
                label = { Text("SIP Domain / Server") },
                placeholder = { Text("sip.example.com") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("Username / Extension") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle password"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = port,
                    onValueChange = { port = it },
                    label = { Text("Port") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = accountName,
                    onValueChange = { accountName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.5f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("UDP", "TCP", "TLS").forEach { tr ->
                    FilterChip(
                        selected = transport.equals(tr, ignoreCase = true),
                        onClick = { transport = tr },
                        label = { Text(tr) },
                        shape = CircleShape
                    )
                }
            }

            OutlinedTextField(
                value = balanceUrl,
                onValueChange = { balanceUrl = it },
                label = { Text("Balance API Endpoint (Optional)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = balanceToken,
                onValueChange = { balanceToken = it },
                label = { Text("Bearer Token (Optional)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        onSave(server, username, password, port, transport, accountName, balanceUrl, balanceToken)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_sip_button"),
                    shape = CircleShape
                ) {
                    Text("Save & Register")
                }
                if (state.sipUsername.isNotBlank()) {
                    OutlinedButton(
                        onClick = onLogout,
                        modifier = Modifier.height(50.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert)
                    ) {
                        Text("Logout")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordingsVaultSheet(
    recordings: List<RecordingEntry>,
    playingPath: String?,
    onPlay: (RecordingEntry) -> Unit,
    onExport: (RecordingEntry) -> Unit,
    onDelete: (RecordingEntry) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text("Saved Call Recordings", style = MaterialTheme.typography.titleLarge)
            Text(
                "Stored privately in app storage • Play, export, or delete",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (recordings.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No call recordings yet.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(recordings) { entry ->
                        val isPlaying = playingPath == entry.file.absolutePath
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { onPlay(entry) },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        tint = Color.White
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${formatTimestampShort(entry.modifiedAt)} • ${entry.sizeKb} KB",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onExport(entry) }) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Export", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onDelete(entry) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = CrimsonAlert)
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
private fun SettingsGroupTitle(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
    )
}

@Composable
private fun SettingsHairline() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 60.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    )
}

@Composable
private fun SquircleBadge(icon: ImageVector, color: Color) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SettingsRowItem(
    icon: ImageVector,
    badgeColor: Color,
    title: String,
    subtitle: String,
    pillText: String,
    pillColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SquircleBadge(icon, badgeColor)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            shape = CircleShape,
            color = pillColor.copy(alpha = 0.14f)
        ) {
            Text(
                text = pillText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = pillColor,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
private fun SettingsSwitchItem(
    icon: ImageVector,
    badgeColor: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SquircleBadge(icon, badgeColor)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionPillCard(
    title: String,
    granted: Boolean,
    onGrant: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = !granted, onClick = onGrant),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = if (granted) "Granted" else "Missing",
                tint = if (granted) EmeraldCall else AmberSim2,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
