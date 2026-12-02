package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.DialerUiState
import com.example.IPDialFeatureStore
import com.example.R
import com.example.RecordingEntry
import com.example.SimDisplayInfo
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
    onSaveCustomSimNames: (String, String) -> Unit,
    onToggleAutoRecord: (Boolean) -> Unit,
    onToggleDialpadTones: (Boolean) -> Unit,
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
    onRefreshBalance: () -> Unit,
    onConnectGoogleDrive: () -> Unit,
    onSignOutGoogleDrive: () -> Unit,
    onBackupRecordingToDrive: (RecordingEntry) -> Unit,
    onBackupAllRecordingsToDrive: () -> Unit,
    onSaveRecordingViaDrivePicker: (RecordingEntry) -> Unit,
    onPlayRecording: (RecordingEntry) -> Unit,
    onExportRecording: (RecordingEntry) -> Unit,
    onDeleteRecording: (RecordingEntry) -> Unit,
    onCallDeveloperNumber: (String, String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onUpdateNow: () -> Unit
) {
    val context = LocalContext.current
    var showSipAccountSheet by remember { mutableStateOf(false) }
    var showRecordingsSheet by remember { mutableStateOf(false) }
    var showSimNamesDialog by remember { mutableStateOf(false) }
    var showDefaultChannelDialog by remember { mutableStateOf(false) }

    val sim1 = state.simSlots.getOrNull(0) ?: SimDisplayInfo(0, "SIM 1", "", "Ready", "", false)
    val sim2 = state.simSlots.getOrNull(1) ?: SimDisplayInfo(1, "SIM 2", "", "Ready", "", false)
    val defaultChannelLabel = when (state.defaultChannel) {
        IPDialFeatureStore.CHANNEL_SIM1 -> sim1.displayTitle
        IPDialFeatureStore.CHANNEL_SIM2 -> sim2.displayTitle
        IPDialFeatureStore.CHANNEL_SIP -> "SIP"
        else -> "Ask Every Call"
    }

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
            text = "Manage SIP, SIM routing, Google Drive backup, permissions & developer info",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Account & Cloud Backup Grid (2 Columns)
        SettingsGroupTitle("Accounts & Cloud Backup")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // SIP Account Tile
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 166.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { showSipAccountSheet = true }
                    .testTag("open_sip_account_sheet"),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SquircleBadge(
                            icon = Icons.Rounded.Public,
                            color = if (state.sipRegistered) EmeraldCall else GoogleBlue
                        )
                        if (state.sipUsername.isNotBlank()) {
                            IconButton(
                                onClick = onRefreshBalance,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Sync Balance",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = if (state.sipUsername.isNotBlank()) state.sipUsername else "SIP Account",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.sipServer.isNotBlank()) state.sipServer else "Tap to setup VoIP",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val balChip = if (state.balanceText.isNotBlank()) {
                        "Bal: ${state.balanceText} ${state.balanceCurrency}".trim()
                    } else if (state.sipRegistered) "Online (${state.sipTransport})" else state.sipStatusText
                    StatusPill(
                        text = balChip,
                        color = if (state.sipRegistered) EmeraldCall else AmberSim2
                    )
                }
            }

            // Google Drive Backup Tile
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 166.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable {
                        if (state.googleSignedIn) onBackupAllRecordingsToDrive()
                        else onConnectGoogleDrive()
                    }
                    .testTag("google_drive_signin_button"),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SquircleBadge(Icons.Rounded.CloudUpload, GoogleBlue)
                        if (state.googleSignedIn) {
                            IconButton(
                                onClick = onSignOutGoogleDrive,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Logout,
                                    contentDescription = "Sign out Google Drive",
                                    tint = CrimsonAlert,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = if (state.googleSignedIn) "Drive Linked" else "Google Drive",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.googleSignedIn) state.googleEmail else "Sign in for cloud backup",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    StatusPill(
                        text = when {
                            state.isBackingUpToDrive -> "Backing up..."
                            state.googleSignedIn -> "Backup (${state.recordings.size})"
                            else -> "Tap to Link"
                        },
                        color = if (state.googleSignedIn) EmeraldCall else GoogleBlue
                    )
                }
            }
        }

        if (state.recordings.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = { onSaveRecordingViaDrivePicker(state.recordings.first()) },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_via_drive_picker_button")
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Latest Recording to Google Drive (Picker)")
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // SIM, Routing & System Grid (2 Columns)
        SettingsGroupTitle("SIM Routing & Calling Grid")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGridTile(
                    icon = Icons.Rounded.SimCard,
                    badgeColor = CobaltPrimary,
                    title = "SIM Slot Names",
                    subtitle = "${sim1.displayTitle} • ${sim2.displayTitle}",
                    pillText = "Edit",
                    pillColor = CobaltPrimary,
                    modifier = Modifier.weight(1f),
                    onClick = { showSimNamesDialog = true }
                )
                SettingsGridTile(
                    icon = Icons.Rounded.SwapCalls,
                    badgeColor = CyanSip,
                    title = "Default Channel",
                    subtitle = defaultChannelLabel,
                    pillText = "Change",
                    pillColor = CyanSip,
                    modifier = Modifier.weight(1f),
                    onClick = { showDefaultChannelDialog = true }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGridTile(
                    icon = Icons.Rounded.PhoneAndroid,
                    badgeColor = IndigoAccent,
                    title = "Default Dialer",
                    subtitle = if (state.isDefaultDialer) "Active Phone App" else "Set as default dialer",
                    pillText = if (state.isDefaultDialer) "Active" else "Set Now",
                    pillColor = if (state.isDefaultDialer) EmeraldCall else IndigoAccent,
                    modifier = Modifier.weight(1f),
                    onClick = onRequestDefaultDialer
                )
                SettingsGridTile(
                    icon = Icons.Rounded.BatteryChargingFull,
                    badgeColor = AmberSim2,
                    title = "Battery Saver",
                    subtitle = if (state.isIgnoringBatteryOpt) "Unrestricted SIP" else "Allow background run",
                    pillText = if (state.isIgnoringBatteryOpt) "Allowed" else "Fix",
                    pillColor = if (state.isIgnoringBatteryOpt) EmeraldCall else AmberSim2,
                    modifier = Modifier.weight(1f),
                    onClick = onRequestBatteryOptimization
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsSwitchGridTile(
                    icon = Icons.Rounded.Sync,
                    badgeColor = CyanSip,
                    title = "Background SIP",
                    subtitle = "Incoming SIP alerts",
                    checked = state.backgroundServiceEnabled,
                    onCheckedChange = onToggleBackgroundService,
                    modifier = Modifier.weight(1f)
                )
                SettingsSwitchGridTile(
                    icon = Icons.Rounded.Dialpad,
                    badgeColor = IndigoAccent,
                    title = "Dialpad Tones",
                    subtitle = "Keypad DTMF sound",
                    checked = state.dialpadTonesEnabled,
                    onCheckedChange = onToggleDialpadTones,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Call Recording & Updates Grid (2 Columns)
        SettingsGroupTitle("Recording, Diagnostics & Updates")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsSwitchGridTile(
                    icon = Icons.Rounded.FiberManualRecord,
                    badgeColor = CrimsonAlert,
                    title = "Auto Recording",
                    subtitle = "Save call voice",
                    checked = state.autoRecordEnabled,
                    onCheckedChange = onToggleAutoRecord,
                    modifier = Modifier.weight(1f)
                )
                SettingsGridTile(
                    icon = Icons.Rounded.GraphicEq,
                    badgeColor = EmeraldCall,
                    title = "Recordings Vault",
                    subtitle = "Play, Share & Drive",
                    pillText = "${state.recordings.size} files",
                    pillColor = EmeraldCall,
                    modifier = Modifier.weight(1f),
                    onClick = { showRecordingsSheet = true }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGridTile(
                    icon = Icons.Rounded.SystemUpdate,
                    badgeColor = if (state.updateAvailable) EmeraldCall else GoogleBlue,
                    title = if (state.updateAvailable) "Update Ready" else "App Version",
                    subtitle = if (state.updateAvailable && state.updateVersionName.isNotBlank()) {
                        "v${state.updateVersionName} available"
                    } else {
                        "v${com.example.BuildConfig.VERSION_NAME}"
                    },
                    pillText = when {
                        state.isCheckingRemoteStatus -> "Checking"
                        state.updateAvailable -> "Update Now"
                        else -> "Check"
                    },
                    pillColor = if (state.updateAvailable) EmeraldCall else GoogleBlue,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (state.updateAvailable) onUpdateNow() else onCheckForUpdates()
                    }
                )
                SettingsGridTile(
                    icon = Icons.Rounded.Analytics,
                    badgeColor = CobaltPrimary,
                    title = "Call Summary",
                    subtitle = "Connected: ${state.totalConnectedCalls} • Failed: ${state.totalFailedCalls}",
                    pillText = if (state.networkOnline) "Online" else "Offline",
                    pillColor = if (state.networkOnline) EmeraldCall else CrimsonAlert,
                    modifier = Modifier.weight(1f),
                    onClick = onCheckForUpdates
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Appearance Theme Grid (3 Columns)
        SettingsGroupTitle("Theme Appearance")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(
                Triple("System", Icons.Rounded.BrightnessAuto, IndigoAccent),
                Triple("Dark", Icons.Rounded.DarkMode, CobaltPrimary),
                Triple("Light", Icons.Rounded.LightMode, AmberSim2)
            ).forEach { (mode, icon, accent) ->
                val selected = state.themePreference.equals(mode, ignoreCase = true)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 92.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .then(
                            if (selected) Modifier.border(2.dp, accent, RoundedCornerShape(18.dp))
                            else Modifier
                        )
                        .clickable { onSelectTheme(mode) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        SquircleBadge(icon = icon, color = accent)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = mode,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Permissions Grid (3 Columns)
        SettingsGroupTitle("App Permissions Grid")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PermissionGridTile(Icons.Rounded.Phone, "Phone & SIM", state.hasPhonePermission, onRequestAllPermissions, Modifier.weight(1f))
                PermissionGridTile(Icons.Rounded.Contacts, "Contacts", state.hasContactsPermission && state.hasWriteContactsPermission, onRequestAllPermissions, Modifier.weight(1f))
                PermissionGridTile(Icons.Rounded.Sms, "SIM SMS", state.hasSmsPermission, onRequestAllPermissions, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PermissionGridTile(Icons.Rounded.Mic, "Microphone", state.hasAudioPermission, onRequestAllPermissions, Modifier.weight(1f))
                PermissionGridTile(Icons.Rounded.Notifications, "Alerts", state.hasNotificationPermission, onRequestAllPermissions, Modifier.weight(1f))
                PermissionGridTile(Icons.Rounded.LocationOn, "Location", state.hasLocationPermission, onRequestAllPermissions, Modifier.weight(1f))
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Developer & About Section (3x3 Icon Grid)
        SettingsGroupTitle("Developer & About")
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("developer_about_card"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.developer_abdus_salam),
                        contentDescription = "Abdus Salam",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Abdus Salam",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "App Developer • Salam Caller",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DeveloperActionTile(
                            icon = Icons.Rounded.Call,
                            badgeColor = EmeraldCall,
                            label = "Mobile Call",
                            testTag = "dev_call_mobile",
                            modifier = Modifier.weight(1f),
                            onClick = { onCallDeveloperNumber("01620230864", "Abdus Salam • Mobile Call") }
                        )
                        DeveloperActionTile(
                            icon = Icons.Rounded.Call,
                            badgeColor = EmeraldCall,
                            label = "IP Call 1",
                            testTag = "dev_call_ip_1",
                            modifier = Modifier.weight(1f),
                            onClick = { onCallDeveloperNumber("09696590864", "Abdus Salam • IP Call 1") }
                        )
                        DeveloperActionTile(
                            icon = Icons.Rounded.Call,
                            badgeColor = EmeraldCall,
                            label = "IP Call 2",
                            testTag = "dev_call_ip_2",
                            modifier = Modifier.weight(1f),
                            onClick = { onCallDeveloperNumber("09649230864", "Abdus Salam • IP Call 2") }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DeveloperActionTile(
                            icon = Icons.Rounded.Email,
                            badgeColor = GoogleBlue,
                            label = "Mail",
                            testTag = "dev_mail_official",
                            modifier = Modifier.weight(1f),
                            onClick = { openMailTo(context, "ict.division@salam.whf.bz") }
                        )
                        DeveloperActionTile(
                            icon = Icons.Rounded.MarkEmailRead,
                            badgeColor = Color(0xFFEA4335),
                            label = "Gmail",
                            testTag = "dev_mail_gmail",
                            modifier = Modifier.weight(1f),
                            onClick = { openMailTo(context, "salam230864@gmail.com") }
                        )
                        DeveloperActionTile(
                            icon = Icons.Rounded.Facebook,
                            badgeColor = Color(0xFF1877F2),
                            label = "Facebook",
                            testTag = "dev_social_facebook",
                            modifier = Modifier.weight(1f),
                            onClick = { openExternalUrl(context, "https://www.facebook.com/Salam.864") }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DeveloperActionTile(
                            icon = Icons.Rounded.Forum,
                            badgeColor = Color(0xFF0084FF),
                            label = "Messenger",
                            testTag = "dev_social_messenger",
                            modifier = Modifier.weight(1f),
                            onClick = { openExternalUrl(context, "https://m.me/Salam.864") }
                        )
                        DeveloperActionTile(
                            icon = Icons.Rounded.Campaign,
                            badgeColor = Color(0xFF26A5E4),
                            label = "Telegram Channel",
                            testTag = "dev_telegram_channel",
                            modifier = Modifier.weight(1f),
                            onClick = { openExternalUrl(context, "https://t.me/Darkbd4004") }
                        )
                        DeveloperActionTile(
                            icon = Icons.AutoMirrored.Rounded.Send,
                            badgeColor = Color(0xFF26A5E4),
                            label = "Telegram ID",
                            testTag = "dev_telegram_id",
                            modifier = Modifier.weight(1f),
                            onClick = { openExternalUrl(context, "https://t.me/Salam230864") }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }

    if (showDefaultChannelDialog) {
        DefaultChannelGridDialog(
            current = state.defaultChannel,
            sim1Title = sim1.displayTitle,
            sim2Title = sim2.displayTitle,
            onSelect = {
                onSelectDefaultChannel(it)
                showDefaultChannelDialog = false
            },
            onDismiss = { showDefaultChannelDialog = false }
        )
    }

    if (showSimNamesDialog) {
        EditSimNamesDialog(
            sim1 = sim1,
            sim2 = sim2,
            onDismiss = { showSimNamesDialog = false },
            onSave = { s1, s2 ->
                onSaveCustomSimNames(s1, s2)
                showSimNamesDialog = false
            }
        )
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
            uploadingPath = state.uploadingRecordingPath,
            isBackingUpAll = state.isBackingUpToDrive,
            googleSignedIn = state.googleSignedIn,
            onPlay = onPlayRecording,
            onUploadDrive = onBackupRecordingToDrive,
            onSaveViaPicker = onSaveRecordingViaDrivePicker,
            onBackupAllDrive = onBackupAllRecordingsToDrive,
            onExport = onExportRecording,
            onDelete = onDeleteRecording,
            onDismiss = { showRecordingsSheet = false }
        )
    }
}

private fun openExternalUrl(context: android.content.Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    } catch (_: Exception) {}
}

private fun openMailTo(context: android.content.Context, email: String) {
    try {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email"))
        context.startActivity(intent)
    } catch (_: Exception) {}
}

@Composable
private fun SettingsGridTile(
    icon: ImageVector,
    badgeColor: Color,
    title: String,
    subtitle: String,
    pillText: String,
    pillColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 132.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SquircleBadge(icon, badgeColor)
                StatusPill(text = pillText, color = pillColor)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsSwitchGridTile(
    icon: ImageVector,
    badgeColor: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 132.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable { onCheckedChange(!checked) },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SquircleBadge(icon, badgeColor)
                Switch(checked = checked, onCheckedChange = onCheckedChange)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PermissionGridTile(
    icon: ImageVector,
    title: String,
    granted: Boolean,
    onGrant: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (granted) EmeraldCall else AmberSim2
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 98.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = !granted, onClick = onGrant),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            SquircleBadge(icon = icon, color = accent)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            StatusPill(
                text = if (granted) "Allowed" else "Allow",
                color = accent
            )
        }
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun DefaultChannelGridDialog(
    current: String,
    sim1Title: String,
    sim2Title: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        Triple(IPDialFeatureStore.CHANNEL_ASK, "Ask Always", Icons.Rounded.HelpOutline),
        Triple(IPDialFeatureStore.CHANNEL_SIM1, sim1Title, Icons.Rounded.SimCard),
        Triple(IPDialFeatureStore.CHANNEL_SIM2, sim2Title, Icons.Rounded.SimCard),
        Triple(IPDialFeatureStore.CHANNEL_SIP, "SIP / VoIP", Icons.Rounded.Public)
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Default Call Channel") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                options.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { (code, label, icon) ->
                            val selected = current == code
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelect(code) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun DeveloperActionTile(
    icon: ImageVector,
    badgeColor: Color,
    label: String,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 92.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = badgeColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EditSimNamesDialog(
    sim1: SimDisplayInfo,
    sim2: SimDisplayInfo,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name1 by remember { mutableStateOf(sim1.customName) }
    var name2 by remember { mutableStateOf(sim2.customName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customize SIM Slot Names") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Detected: SIM 1 (${sim1.displaySubtitle}) • SIM 2 (${sim2.displaySubtitle})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name1,
                    onValueChange = { name1 = it },
                    label = { Text("SIM 1 Custom Name / Number") },
                    placeholder = { Text("e.g. Personal 017...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name2,
                    onValueChange = { name2 = it },
                    label = { Text("SIM 2 Custom Name / Number") },
                    placeholder = { Text("e.g. Work 018...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name1, name2) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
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
        containerColor = MaterialTheme.colorScheme.background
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
    uploadingPath: String?,
    isBackingUpAll: Boolean,
    googleSignedIn: Boolean,
    onPlay: (RecordingEntry) -> Unit,
    onUploadDrive: (RecordingEntry) -> Unit,
    onSaveViaPicker: (RecordingEntry) -> Unit,
    onBackupAllDrive: () -> Unit,
    onExport: (RecordingEntry) -> Unit,
    onDelete: (RecordingEntry) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Call Recordings", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Play, share, or back up to Google Drive",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (recordings.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = onBackupAllDrive,
                        enabled = !isBackingUpAll,
                        shape = CircleShape
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isBackingUpAll) "Syncing..." else if (googleSignedIn) "Drive Sync" else "Connect Drive")
                    }
                }
            }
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
                        val isUploading = uploadingPath == entry.file.absolutePath
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface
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
                                        tint = MaterialTheme.colorScheme.onPrimary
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
                                if (isUploading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .padding(4.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    IconButton(onClick = { onUploadDrive(entry) }) {
                                        Icon(
                                            Icons.Rounded.CloudUpload,
                                            contentDescription = "Backup to Google Drive",
                                            tint = GoogleBlue
                                        )
                                    }
                                }
                                IconButton(onClick = { onSaveViaPicker(entry) }) {
                                    Icon(Icons.Rounded.SaveAlt, contentDescription = "Save to Drive / Files", tint = EmeraldCall)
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
        modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
    )
}

@Composable
private fun SquircleBadge(icon: ImageVector, color: Color) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
    }
}
