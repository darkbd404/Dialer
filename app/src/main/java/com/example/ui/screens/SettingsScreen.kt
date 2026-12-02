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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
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

    val sim1 = state.simSlots.getOrNull(0) ?: SimDisplayInfo(0, "SIM 1", "", "Ready", "", false)
    val sim2 = state.simSlots.getOrNull(1) ?: SimDisplayInfo(1, "SIM 2", "", "Ready", "", false)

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
            text = "Manage SIM slots, SIP account, Google Drive backup & developer info",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        // SIP Profile & Balance Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .clickable { showSipAccountSheet = true }
                .testTag("open_sip_account_sheet"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (state.sipRegistered) EmeraldCall.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = if (state.sipRegistered) EmeraldCall else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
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
                    Spacer(modifier = Modifier.height(2.dp))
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

                if (state.sipUsername.isNotBlank()) {
                    IconButton(onClick = onRefreshBalance) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Sync Balance",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Edit SIP",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Optional Google Account & Drive Backup Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SquircleBadge(Icons.Rounded.CloudUpload, GoogleBlue)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.googleSignedIn) (state.googleName.ifBlank { "Google Drive Connected" })
                            else "Google Drive Backup (Optional)",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (state.googleSignedIn) state.googleEmail
                            else "Sign in optionally to back up call recordings to Drive",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.googleSignedIn) {
                        Button(
                            onClick = onBackupAllRecordingsToDrive,
                            enabled = !state.isBackingUpToDrive && state.recordings.isNotEmpty(),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (state.isBackingUpToDrive) "Backing up..." else "Backup All (${state.recordings.size})")
                        }
                        OutlinedButton(
                            onClick = onSignOutGoogleDrive,
                            shape = CircleShape
                        ) {
                            Text("Sign Out")
                        }
                    } else {
                        Button(
                            onClick = onConnectGoogleDrive,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("google_drive_signin_button")
                        ) {
                            Icon(Icons.Rounded.CloudQueue, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign in with Google for Drive Backup")
                        }
                    }
                }
                if (state.recordings.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onSaveRecordingViaDrivePicker(state.recordings.first()) },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_via_drive_picker_button")
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Latest to Google Drive (Picker)")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // SIM Slots & Custom Names
        SettingsGroupTitle("SIM Slots & Routing")
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column {
                SettingsRowItem(
                    icon = Icons.Rounded.SimCard,
                    badgeColor = CobaltPrimary,
                    title = "SIM Slot Names & Numbers",
                    subtitle = "${sim1.displayTitle} (${sim1.displaySubtitle}) • ${sim2.displayTitle} (${sim2.displaySubtitle})",
                    pillText = "Edit",
                    pillColor = MaterialTheme.colorScheme.primary,
                    onClick = { showSimNamesDialog = true }
                )

                SettingsHairline()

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
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            IPDialFeatureStore.CHANNEL_ASK to "Ask",
                            IPDialFeatureStore.CHANNEL_SIM1 to sim1.displayTitle,
                            IPDialFeatureStore.CHANNEL_SIM2 to sim2.displayTitle,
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
                                else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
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

                SettingsHairline()

                SettingsRowItem(
                    icon = Icons.Rounded.PhoneAndroid,
                    badgeColor = IndigoAccent,
                    title = "Default Phone App",
                    subtitle = if (state.isDefaultDialer) "Active default dialer" else "Tap to set as default dialer",
                    pillText = if (state.isDefaultDialer) "Active" else "Set",
                    pillColor = if (state.isDefaultDialer) EmeraldCall else MaterialTheme.colorScheme.primary,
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
                    subtitle = "Keeps incoming SIP call alerts & reconnect active",
                    checked = state.backgroundServiceEnabled,
                    onCheckedChange = onToggleBackgroundService
                )

                SettingsHairline()

                SettingsSwitchItem(
                    icon = Icons.Rounded.Dialpad,
                    badgeColor = IndigoAccent,
                    title = "Dialpad Touch Tones",
                    subtitle = "Play DTMF keypad tone when dialing",
                    checked = state.dialpadTonesEnabled,
                    onCheckedChange = onToggleDialpadTones
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Call Recording
        SettingsGroupTitle("Call Recording")
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column {
                SettingsSwitchItem(
                    icon = Icons.Rounded.FiberManualRecord,
                    badgeColor = CrimsonAlert,
                    title = "Auto Call Recording",
                    subtitle = "Record calls silently in local storage",
                    checked = state.autoRecordEnabled,
                    onCheckedChange = onToggleAutoRecord
                )

                SettingsHairline()

                SettingsRowItem(
                    icon = Icons.Rounded.GraphicEq,
                    badgeColor = EmeraldCall,
                    title = "Call Recordings Vault",
                    subtitle = "Listen, upload to Google Drive, export, or delete",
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
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PermissionPillCard("Phone & SIM", state.hasPhonePermission, onRequestAllPermissions, Modifier.weight(1f))
                    PermissionPillCard("Contacts", state.hasContactsPermission && state.hasWriteContactsPermission, onRequestAllPermissions, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PermissionPillCard("SIM SMS", state.hasSmsPermission, onRequestAllPermissions, Modifier.weight(1f))
                    PermissionPillCard("Microphone", state.hasAudioPermission, onRequestAllPermissions, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PermissionPillCard("Notifications", state.hasNotificationPermission, onRequestAllPermissions, Modifier.weight(1f))
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Appearance
        SettingsGroupTitle("Appearance")
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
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
                        else MaterialTheme.colorScheme.surfaceVariant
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

        Spacer(modifier = Modifier.height(20.dp))

        // App Version & Remote Update Check
        SettingsGroupTitle("App Updates")
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column {
                SettingsRowItem(
                    icon = Icons.Rounded.SystemUpdate,
                    badgeColor = if (state.updateAvailable) EmeraldCall else GoogleBlue,
                    title = if (state.updateAvailable) {
                        "Update Available (${if (state.updateVersionName.isNotBlank()) "v${state.updateVersionName}" else "New"})"
                    } else {
                        "Salam Caller v${com.example.BuildConfig.VERSION_NAME}"
                    },
                    subtitle = when {
                        state.isCheckingRemoteStatus -> "Checking for maintenance & updates..."
                        state.updateAvailable -> state.updateMessage.ifBlank { "Tap Update Now to download the latest version" }
                        state.maintenanceActive -> state.maintenanceTitle.ifBlank { "Maintenance notice active" }
                        else -> "Tap to check for new versions"
                    },
                    pillText = when {
                        state.isCheckingRemoteStatus -> "Checking"
                        state.updateAvailable -> "Update Now"
                        else -> "Check"
                    },
                    pillColor = if (state.updateAvailable) EmeraldCall else MaterialTheme.colorScheme.primary,
                    onClick = {
                        if (state.updateAvailable) onUpdateNow() else onCheckForUpdates()
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Developer & About Section
        SettingsGroupTitle("Developer & About")
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("developer_about_card"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Developer Header with Photo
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
                            onClick = {
                                openMailTo(context, "ict.division@salam.whf.bz")
                            }
                        )
                        DeveloperActionTile(
                            icon = Icons.Rounded.MarkEmailRead,
                            badgeColor = Color(0xFFEA4335),
                            label = "Gmail",
                            testTag = "dev_mail_gmail",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                openMailTo(context, "salam230864@gmail.com")
                            }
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
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f)),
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
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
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
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !granted, onClick = onGrant),
        shape = RoundedCornerShape(16.dp),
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
