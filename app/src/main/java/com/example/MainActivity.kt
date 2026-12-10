package com.example

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.media.RingtoneManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.BlockingMaintenanceScreen
import com.example.ui.components.ChannelPickerSheet
import com.example.ui.components.FeatureIconMapper
import com.example.ui.components.NotificationCenterSheet
import com.example.ui.components.TabMaintenancePlaceholder
import com.example.ui.components.TopAppNotificationHeader
import com.example.ui.screens.ActiveTagCallOverlay
import com.example.ui.screens.ActiveVoiceRoomOverlay
import com.example.ui.screens.CallTariffSheet
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.DialPadScreen
import com.example.ui.screens.InCallOverlay
import com.example.ui.screens.IncomingMediaInviteBanner
import com.example.ui.screens.IncomingTagCallOverlay
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.PrivacyLockOverlay
import com.example.ui.screens.PrivacySecuritySheet
import com.example.ui.screens.QrScannerOverlay
import com.example.ui.screens.RecentsScreen
import com.example.ui.screens.ReportTagUserDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SoundSettingsSheet
import com.example.ui.screens.StandaloneAppMediaOverlay
import com.example.ui.screens.TagHubSheet
import com.example.ui.screens.TransferRechargeHistorySheet
import com.example.ui.screens.VoiceNoteRecorderDialog
import com.example.ui.theme.SalamCallerTheme

class MainActivity : ComponentActivity() {

    private val viewModel: DialerViewModel by viewModels()

    private val apkInstallStatusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            val status = intent.getStringExtra("status").orEmpty()
            val message = intent.getStringExtra("message").orEmpty()
            val confirmIntent: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(IPDialUpdateInstallReceiver.EXTRA_CONFIRM_INTENT, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(IPDialUpdateInstallReceiver.EXTRA_CONFIRM_INTENT)
            }
            if (confirmIntent != null) {
                try {
                    startActivity(confirmIntent)
                } catch (e: Exception) {
                    val pending = IPDialAppUpdater.getPendingInstallApk(this@MainActivity)
                    if (pending != null) {
                        IPDialAppUpdater.launchFileProviderInstall(this@MainActivity, pending)
                    } else {
                        viewModel.onApkInstallBroadcast("error", "Unable to open installer prompt: ${e.message}")
                        return
                    }
                }
            }
            viewModel.onApkInstallBroadcast(status, message)
        }
    }

    private var apkReceiverRegistered = false

    private val permissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionsAndSim()
        viewModel.refreshContacts()
        viewModel.refreshHistory()
    }

    private val systemRoleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshPermissionsAndSim()
    }

    private var pendingSaveRecordingEntry: RecordingEntry? = null

    private val driveAuthLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        viewModel.onGoogleDriveAuthResolution(res.data, this)
    }

    private val driveSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        viewModel.onGoogleSignInIntentResult(res.data, this)
    }

    private val driveAccountChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        viewModel.onSystemGoogleAccountPicked(res.data)
    }

    private val driveFolderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                contentResolver.takePersistableUriPermission(treeUri, flags)
            } catch (_: Exception) {}
        }
        viewModel.onDriveFolderPicked(treeUri)
    }

    private var pendingSystemSoundKind: String = "ringtone"

    private val ringtonePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val kind = pendingSystemSoundKind
        if (res.resultCode != Activity.RESULT_OK) return@registerForActivityResult
        val data = res.data
        val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        }
        if (pickedUri == null) {
            viewModel.selectSilentSound(kind)
        } else {
            val title = try {
                RingtoneManager.getRingtone(this, pickedUri)?.getTitle(this)?.takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                null
            } ?: "Phone Sound"
            viewModel.selectSystemSound(kind, pickedUri, title)
        }
    }

    private val audioDocumentPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val kind = pendingSystemSoundKind
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            val title = try {
                RingtoneManager.getRingtone(this, uri)?.getTitle(this)?.takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                null
            } ?: (uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')?.ifBlank { null } ?: "Custom Audio")
            viewModel.selectSystemSound(kind, uri, title)
        }
    }

    private fun launchSystemSoundPicker(kind: String) {
        pendingSystemSoundKind = kind
        val isNotif = kind.equals("notification", ignoreCase = true)
        val currentSel = if (isNotif) viewModel.uiState.value.selectedNotification else viewModel.uiState.value.selectedRingtone
        val existingUri = currentSel.systemUri.takeIf { it.isNotBlank() }?.let {
            try { Uri.parse(it) } catch (_: Exception) { null }
        } ?: RingtoneManager.getDefaultUri(
            if (isNotif) RingtoneManager.TYPE_NOTIFICATION else RingtoneManager.TYPE_RINGTONE
        )
        val pickerIntent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(
                RingtoneManager.EXTRA_RINGTONE_TYPE,
                if (isNotif) RingtoneManager.TYPE_NOTIFICATION else RingtoneManager.TYPE_RINGTONE
            )
            putExtra(
                RingtoneManager.EXTRA_RINGTONE_TITLE,
                if (isNotif) "Choose Notification Tone" else "Choose Call Ringtone"
            )
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existingUri)
        }
        try {
            ringtonePickerLauncher.launch(pickerIntent)
        } catch (_: Exception) {
            try {
                audioDocumentPickerLauncher.launch(arrayOf("audio/*"))
            } catch (e: Exception) {
                viewModel.showStatusMessage("Sound picker unavailable on this device")
            }
        }
    }

    private val saveToDrivePickerLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { destUri ->
        val entry = pendingSaveRecordingEntry
        pendingSaveRecordingEntry = null
        if (destUri != null && entry != null) {
            viewModel.saveRecordingToUri(entry, destUri)
        }
    }

    private var pendingCameraAction: (() -> Unit)? = null

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingCameraAction
        pendingCameraAction = null
        if (granted) {
            try {
                action?.invoke()
            } catch (t: Throwable) {
                viewModel.showStatusMessage("Unable to start video camera: ${t.message ?: "error"}")
            }
        } else {
            viewModel.showStatusMessage("Camera permission is required for SIP video calls")
        }
    }

    private fun runWithCameraPermission(action: () -> Unit) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            try {
                action()
            } catch (t: Throwable) {
                viewModel.showStatusMessage("Unable to start video camera: ${t.message ?: "error"}")
            }
        } else {
            pendingCameraAction = action
            try {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            } catch (t: Throwable) {
                pendingCameraAction = null
                viewModel.showStatusMessage("Unable to request camera permission: ${t.message ?: "error"}")
            }
        }
    }

    private val screenCaptureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        try {
            viewModel.onScreenCapturePermissionResult(res.resultCode, res.data)
        } catch (t: Throwable) {
            viewModel.showStatusMessage("Screen share failed to start: ${t.message ?: "error"}")
        }
    }

    // Zero-permission Android Photo Picker for importing QR code images
    private val qrGalleryPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.decodeQrFromGalleryUri(uri)
        }
    }

    private fun launchScreenShare(target: String, displayName: String = "") {
        if (!viewModel.canStartScreenShare(target)) return
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (mpm == null) {
            viewModel.showStatusMessage("Screen sharing is unavailable on this device")
            return
        }
        viewModel.prepareScreenShareTarget(target, displayName)
        try {
            screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
        } catch (t: Throwable) {
            viewModel.showStatusMessage("Unable to request screen share permission: ${t.message ?: "error"}")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        try {
            ContextCompat.registerReceiver(
                this,
                apkInstallStatusReceiver,
                IntentFilter(IPDialUpdateInstallReceiver.ACTION_APK_INSTALL_STATUS),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            apkReceiverRegistered = true
        } catch (_: Exception) {}

        permissionsLauncher.launch(IPDialPermissions.requiredPermissions())
        handleLaunchIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDark = when {
                state.themePreference.equals("Dark", ignoreCase = true) -> true
                state.themePreference.equals("Light", ignoreCase = true) -> false
                else -> systemDark
            }

            val incomingTag by viewModel.incomingTagCall.collectAsStateWithLifecycle()
            val activeTag by viewModel.activeTagCall.collectAsStateWithLifecycle()
            val incomingLan by viewModel.incomingLanCall.collectAsStateWithLifecycle()
            val activeLan by viewModel.activeLanCall.collectAsStateWithLifecycle()
            val activeRoom by viewModel.activeVoiceRoom.collectAsStateWithLifecycle()
            val shouldWakeLockScreen = state.callScreenMode == CallScreenMode.INCOMING_SIP ||
                state.callScreenMode == CallScreenMode.INCOMING_SIM ||
                incomingTag != null ||
                incomingLan != null
            val shouldKeepScreenOn = state.callScreenMode != CallScreenMode.NONE ||
                incomingTag != null ||
                incomingLan != null ||
                activeTag.active ||
                activeLan.active ||
                activeRoom.active

            LaunchedEffect(shouldWakeLockScreen, shouldKeepScreenOn) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        setShowWhenLocked(shouldWakeLockScreen)
                        setTurnScreenOn(shouldWakeLockScreen)
                    } else {
                        @Suppress("DEPRECATION")
                        val flags = WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                        if (shouldWakeLockScreen) window.addFlags(flags) else window.clearFlags(flags)
                    }
                    if (shouldKeepScreenOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                } catch (_: Throwable) {}
            }

            LaunchedEffect(useDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (useDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
            }

            LaunchedEffect(state.pendingDriveAuthIntent) {
                val pending = state.pendingDriveAuthIntent
                if (pending != null) {
                    viewModel.consumePendingDriveIntent()
                    try {
                        driveAuthLauncher.launch(IntentSenderRequest.Builder(pending).build())
                    } catch (e: Exception) {
                        viewModel.showStatusMessage("Unable to open Google sign-in: ${e.message}")
                    }
                }
            }

            LaunchedEffect(state.pendingDriveSignInIntent) {
                val signInIntent = state.pendingDriveSignInIntent
                if (signInIntent != null) {
                    viewModel.consumePendingDriveSignInIntent()
                    try {
                        driveSignInLauncher.launch(signInIntent)
                    } catch (e: Exception) {
                        viewModel.showStatusMessage("Unable to open Google sign-in: ${e.message}")
                    }
                }
            }

            LaunchedEffect(state.pendingDriveAccountChooserIntent) {
                val chooserIntent = state.pendingDriveAccountChooserIntent
                if (chooserIntent != null) {
                    viewModel.consumePendingDriveAccountChooserIntent()
                    try {
                        driveAccountChooserLauncher.launch(chooserIntent)
                    } catch (_: Exception) {
                        viewModel.onSystemGoogleAccountPicked(null)
                    }
                }
            }

            LaunchedEffect(state.pendingDriveFolderPickerRequest) {
                if (state.pendingDriveFolderPickerRequest) {
                    viewModel.consumePendingDriveFolderPickerRequest()
                    try {
                        driveFolderPickerLauncher.launch(null)
                    } catch (e: Exception) {
                        viewModel.showStatusMessage("Unable to open folder picker: ${e.message}")
                    }
                }
            }

            SalamCallerTheme(themePreference = state.themePreference) {
                SalamCallerApp(
                    state = state,
                    viewModel = viewModel,
                    onRequestAllPermissions = {
                        permissionsLauncher.launch(IPDialPermissions.requiredPermissions())
                    },
                    onRequestDefaultDialer = {
                        try {
                            systemRoleLauncher.launch(IPDialPermissions.createDefaultDialerIntent(this))
                        } catch (e: Exception) {
                            viewModel.showStatusMessage("Default dialer prompt unavailable on this device")
                        }
                    },
                    onRequestBatteryOptimization = {
                        try {
                            systemRoleLauncher.launch(IPDialPermissions.createBatteryOptimizationIntent(this))
                        } catch (e: Exception) {
                            viewModel.showStatusMessage("Battery settings unavailable")
                        }
                    },
                    onConnectGoogleDrive = {
                        viewModel.connectGoogleDrive(this)
                    },
                    onBackupRecordingToDrive = { entry ->
                        viewModel.backupRecordingToDrive(entry, this)
                    },
                    onBackupAllRecordingsToDrive = {
                        viewModel.backupAllRecordingsToDrive(this)
                    },
                    onSaveRecordingViaDrivePicker = { entry ->
                        try {
                            pendingSaveRecordingEntry = entry
                            saveToDrivePickerLauncher.launch(entry.file.name)
                        } catch (e: Exception) {
                            pendingSaveRecordingEntry = null
                            viewModel.showStatusMessage("Unable to open Save picker: ${e.message}")
                        }
                    },
                    onExportRecording = { entry ->
                        try {
                            startActivity(viewModel.createExportIntent(entry))
                        } catch (e: Exception) {
                            viewModel.showStatusMessage("Unable to share recording: ${e.message}")
                        }
                    },
                    onPickSystemSound = { kind ->
                        launchSystemSoundPicker(kind)
                    },
                    onStartInAppUpdate = {
                        viewModel.openUpdateDownloadUrl(this)
                    },
                    onInstallPendingApk = {
                        viewModel.resumePendingApkInstallIfAllowed(this, userTriggered = true)
                    },
                    onSystemInstallApk = {
                        viewModel.installPendingApkWithSystemInstaller(this)
                    },
                    onUninstallAndInstallApk = {
                        viewModel.uninstallCurrentAppForUpdate(this)
                    },
                    onRunWithCameraPermission = { action ->
                        runWithCameraPermission(action)
                    },
                    onRequestScreenShare = { target, displayName ->
                        launchScreenShare(target, displayName)
                    },
                    onPickQrFromGallery = {
                        try {
                            qrGalleryPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        } catch (t: Throwable) {
                            viewModel.showStatusMessage("Photo picker unavailable on this device")
                        }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        IPDialUpdateInstallReceiver.isForegroundActivityActive = true
        viewModel.refreshPermissionsAndSim()
        viewModel.onAppForeground()
        viewModel.resumePendingApkInstallIfAllowed(this, userTriggered = false)
    }

    override fun onPause() {
        super.onPause()
        IPDialUpdateInstallReceiver.isForegroundActivityActive = false
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppBackground()
    }

    override fun onDestroy() {
        if (apkReceiverRegistered) {
            try { unregisterReceiver(apkInstallStatusReceiver) } catch (_: Exception) {}
            apkReceiverRegistered = false
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        val openTab = intent.getIntExtra("open_tab", -1)
        if (openTab in 0..4) {
            viewModel.selectTab(openTab)
        }
        val peerExtra = intent.getStringExtra("peer_number")?.trim()
        if (!peerExtra.isNullOrEmpty()) {
            viewModel.openConversationWith(peerExtra, IPDialFeatureStore.CHANNEL_SIP_P2P)
        }
        if (intent.getBooleanExtra("open_update_dialog", false)) {
            viewModel.openExplicitUpdateDialog()
        }
        if (intent.getBooleanExtra("open_live_chat", false)) {
            viewModel.requestOpenLiveChat()
        }
        val data: Uri? = intent.data
        if (data != null && "tel".equals(data.scheme, ignoreCase = true)) {
            val telNumber = data.schemeSpecificPart?.trim()
            if (!telNumber.isNullOrEmpty()) {
                viewModel.selectTab(2)
                viewModel.updateDialedNumber(telNumber)
            }
        } else if (data != null && "salamcaller".equals(data.scheme, ignoreCase = true)) {
            viewModel.handleSalamQrOrLink(data.toString())
        } else if (data != null &&
            ("https".equals(data.scheme, ignoreCase = true) || "http".equals(data.scheme, ignoreCase = true)) &&
            QrCodeHelper.TAG_DOMAIN.equals(data.host, ignoreCase = true)
        ) {
            viewModel.handleSalamQrOrLink(data.toString())
        }
        val tagCallAction = intent.getStringExtra("tag_call_action")
        if (!tagCallAction.isNullOrBlank()) {
            viewModel.handleIncomingTagCallFromIntent(
                action = tagCallAction,
                callId = intent.getStringExtra("tag_call_id").orEmpty(),
                callerTag = intent.getStringExtra("tag_caller_handle").orEmpty(),
                callerDisplay = intent.getStringExtra("tag_caller_display").orEmpty(),
                lowData = intent.getBooleanExtra("tag_call_low_data", false)
            )
        }
        val mediaAction = intent.getStringExtra("media_action")
        if ("STOP_SCREEN_SHARE".equals(mediaAction, ignoreCase = true)) {
            viewModel.stopScreenShare()
        }
        val callerExtra = intent.getStringExtra("caller") ?: intent.getStringExtra("number")
        val actionExtra = intent.getStringExtra("incoming_action")
        when {
            "ANSWER".equals(actionExtra, ignoreCase = true) -> {
                viewModel.answerIncomingSipCall()
            }
            "REJECT".equals(actionExtra, ignoreCase = true) -> {
                viewModel.rejectIncomingSipCall()
            }
            "ANSWER_SIM".equals(actionExtra, ignoreCase = true) -> {
                viewModel.answerIncomingSimCall()
            }
            "REJECT_SIM".equals(actionExtra, ignoreCase = true) -> {
                viewModel.rejectIncomingSimCall()
            }
            "OPEN_SIM_CALL".equals(actionExtra, ignoreCase = true) -> {
                viewModel.syncActiveCallScreenIfRunning()
            }
            "RETURN_TO_CALL".equals(actionExtra, ignoreCase = true) -> {
                viewModel.syncActiveCallScreenIfRunning()
            }
            "HANGUP".equals(actionExtra, ignoreCase = true) -> {
                when {
                    viewModel.activeLanCall.value.active || viewModel.activeTagCall.value.active -> viewModel.endActiveTagCall()
                    viewModel.activeVoiceRoom.value.active -> viewModel.leaveOrBurnVoiceRoom(burn = false)
                    viewModel.uiState.value.callScreenMode == CallScreenMode.INCOMING_SIM ||
                        viewModel.uiState.value.callScreenMode == CallScreenMode.ACTIVE_SIM -> viewModel.hangupSimCall()
                    else -> viewModel.hangupSipCall()
                }
            }
            "TOGGLE_MUTE".equals(actionExtra, ignoreCase = true) -> {
                when {
                    viewModel.activeLanCall.value.active || viewModel.activeTagCall.value.active -> viewModel.toggleTagCallMute()
                    viewModel.activeVoiceRoom.value.active -> viewModel.toggleRoomMute()
                    else -> {
                        viewModel.toggleMute()
                        viewModel.syncActiveCallScreenIfRunning()
                    }
                }
            }
            !callerExtra.isNullOrBlank() && !"OPEN".equals(actionExtra, ignoreCase = true) -> {
                viewModel.updateDialedNumber(callerExtra)
            }
        }
    }
}

private data class NavTabItem(
    val index: Int,
    val featureKey: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
private fun SalamCallerApp(
    state: DialerUiState,
    viewModel: DialerViewModel,
    onRequestAllPermissions: () -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    onConnectGoogleDrive: () -> Unit,
    onBackupRecordingToDrive: (RecordingEntry) -> Unit,
    onBackupAllRecordingsToDrive: () -> Unit,
    onSaveRecordingViaDrivePicker: (RecordingEntry) -> Unit,
    onExportRecording: (RecordingEntry) -> Unit,
    onPickSystemSound: (String) -> Unit,
    onStartInAppUpdate: () -> Unit,
    onInstallPendingApk: () -> Unit,
    onSystemInstallApk: () -> Unit,
    onUninstallAndInstallApk: () -> Unit,
    onRunWithCameraPermission: (() -> Unit) -> Unit,
    onRequestScreenShare: (String, String) -> Unit,
    onPickQrFromGallery: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val mediaState by viewModel.appMediaState.collectAsStateWithLifecycle()
    val tagHubState by viewModel.tagHubState.collectAsStateWithLifecycle()
    val incomingTagCall by viewModel.incomingTagCall.collectAsStateWithLifecycle()
    val activeTagCall by viewModel.activeTagCall.collectAsStateWithLifecycle()
    val activeVoiceRoom by viewModel.activeVoiceRoom.collectAsStateWithLifecycle()
    val inCallChatMessages by viewModel.inCallChatMessages.collectAsStateWithLifecycle()
    val inCallChatUnread by viewModel.inCallChatUnread.collectAsStateWithLifecycle()
    val lanLocalIp by viewModel.lanLocalIp.collectAsStateWithLifecycle()
    val nearbyLanPeers by viewModel.nearbyLanPeers.collectAsStateWithLifecycle()
    val incomingLanCall by viewModel.incomingLanCall.collectAsStateWithLifecycle()
    val activeLanCall by viewModel.activeLanCall.collectAsStateWithLifecycle()
    val lanChatMessages by viewModel.lanChatMessages.collectAsStateWithLifecycle()
    val lanChatUnread by viewModel.lanChatUnread.collectAsStateWithLifecycle()
    val voiceNotePlayback by viewModel.voiceNotePlaybackState.collectAsStateWithLifecycle()

    // In Decoy Mode present a clean, believable empty session with no giveaway banner
    val displayState = remember(state) {
        if (state.isDecoyMode) {
            state.copy(
                history = emptyList(),
                messages = emptyList(),
                activeMessagePeer = null,
                recordings = emptyList(),
                accountStatement = emptyList(),
                balanceHistory = emptyList(),
                balanceHistoryTotalRecharged = 0.0,
                balanceHistoryTotalTransferred = 0.0,
                chatMessages = emptyList(),
                chatUnreadCount = 0,
                myTagHandle = "",
                balanceText = "0.00",
                sipUsername = "",
                sipAccounts = emptyList(),
                sipRegistered = false,
                sipStatusText = "Offline"
            )
        } else {
            state
        }
    }

    LaunchedEffect(state.statusBannerMessage) {
        val msg = state.statusBannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.showStatusMessage(null)
        }
    }

    BackHandler(enabled = state.showChannelPicker) {
        viewModel.dismissChannelPicker()
    }

    BackHandler(enabled = !state.showChannelPicker && state.callScreenMode == CallScreenMode.NONE && state.selectedTab != 2) {
        viewModel.selectTab(2)
    }

    val allTabs = remember {
        listOf(
            NavTabItem(0, "tab_recents", "Recents", Icons.Rounded.History, Icons.Outlined.History, "nav_recents"),
            NavTabItem(1, "tab_contacts", "Contacts", Icons.Rounded.Contacts, Icons.Outlined.Contacts, "nav_contacts"),
            NavTabItem(2, "tab_dialpad", "Keypad", Icons.Rounded.Dialpad, Icons.Outlined.Dialpad, "nav_dialpad"),
            NavTabItem(3, "tab_messages", "Messages", Icons.Rounded.Sms, Icons.Outlined.Sms, "nav_messages"),
            NavTabItem(4, "tab_settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
        )
    }

    val visibleTabs = remember(state.featureControls) {
        allTabs.filter { state.isFeatureEnabled(it.featureKey) }.ifEmpty { listOf(allTabs.last()) }
    }

    LaunchedEffect(visibleTabs, state.selectedTab) {
        if (visibleTabs.none { it.index == state.selectedTab }) {
            viewModel.selectTab(visibleTabs.first().index)
        }
    }

    val isCallOrMediaOverlayActive = state.callScreenMode != CallScreenMode.NONE ||
        mediaState.active ||
        activeTagCall.active ||
        activeLanCall.active ||
        activeVoiceRoom.active ||
        ((incomingTagCall != null || incomingLanCall != null) && !state.isDecoyMode) ||
        state.isAppLocked ||
        state.showTagHubSheet ||
        state.showPrivacySheet ||
        state.showQrScanner

    BackHandler(enabled = state.callScreenMode != CallScreenMode.NONE) {
        when {
            state.showAddParticipantDialog -> viewModel.dismissAddParticipantDialog()
            state.showInCallKeypad -> viewModel.toggleInCallKeypad()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isCallOrMediaOverlayActive) {
                    if (isCallOrMediaOverlayActive) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                },
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    visibleTabs.forEach { tab ->
                        val selected = state.selectedTab == tab.index
                        val tabTitle = state.featureTitle(tab.featureKey, tab.label)
                        val tabIcon = FeatureIconMapper.resolve(
                            state.featureIcon(tab.featureKey),
                            if (selected) tab.selectedIcon else tab.unselectedIcon
                        )
                        NavigationBarItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(tab.index) },
                            modifier = Modifier.testTag(tab.testTag),
                            icon = {
                                Icon(
                                    imageVector = tabIcon,
                                    contentDescription = tabTitle
                                )
                            },
                            label = {
                                Text(
                                    text = tabTitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val activeTabItem = visibleTabs.firstOrNull { it.index == state.selectedTab }
                val activeTabTitle = activeTabItem?.let { state.featureTitle(it.featureKey, it.label) } ?: "Salam Caller"

                TopAppNotificationHeader(
                    state = displayState,
                    currentTabTitle = activeTabTitle,
                    onOpenInbox = viewModel::openNotificationInbox,
                    onRefreshStatus = {
                        viewModel.triggerImmediateNetworkProbe(force = true)
                        viewModel.checkRemoteStatus(silent = false)
                    },
                    onOpenUpdate = viewModel::openExplicitUpdateDialog,
                    onLockApp = if (state.privacyLockEnabled) viewModel::lockAppNow else null
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Crossfade(targetState = state.selectedTab, label = "tab_crossfade") { tabIndex ->
                        val tabKey = when (tabIndex) {
                            0 -> "tab_recents"
                            1 -> "tab_contacts"
                            2 -> "tab_dialpad"
                            3 -> "tab_messages"
                            else -> "tab_settings"
                        }
                        val defaultTabLabel = allTabs.firstOrNull { it.index == tabIndex }?.label ?: "Section"
                        val customTabTitle = state.featureTitle(tabKey, defaultTabLabel)

                        if (state.isFeatureMaint(tabKey)) {
                            TabMaintenancePlaceholder(
                                title = "$customTabTitle Under Maintenance",
                                message = state.featureMaintenanceMessage(tabKey, customTabTitle),
                                isRefreshing = state.isCheckingRemoteStatus,
                                onRetry = { viewModel.checkRemoteStatus(silent = false) }
                            )
                        } else {
                            when (tabIndex) {
                                0 -> RecentsScreen(
                                    state = displayState,
                                    onSelectFilter = viewModel::setHistoryFilter,
                                    onCallNumber = { num ->
                                        viewModel.updateDialedNumber(num)
                                        viewModel.initiateCall(num, forceShowPicker = true)
                                    },
                                    onEditNumber = viewModel::editNumberInDialpad,
                                    onSaveContact = viewModel::addNewContact,
                                    onClearHistory = viewModel::clearHistory,
                                    onRequestPermissions = onRequestAllPermissions,
                                    onShowStatusMessage = { msg -> viewModel.showStatusMessage(msg) }
                                )
                                1 -> ContactsScreen(
                                    state = displayState,
                                    onQueryChange = viewModel::updateContactsQuery,
                                    onRequestContactsPermission = onRequestAllPermissions,
                                    onCallContact = { num ->
                                        viewModel.updateDialedNumber(num)
                                        viewModel.initiateCall(num, forceShowPicker = true)
                                    },
                                    onCallContactWithChannel = { num, channel ->
                                        viewModel.updateDialedNumber(num)
                                        viewModel.placeCallOnChannel(num, channel)
                                    },
                                    onMessageContact = viewModel::openConversationWith,
                                    onEditContact = viewModel::updateContact,
                                    onShowStatusMessage = { msg -> viewModel.showStatusMessage(msg) }
                                )
                                2 -> DialPadScreen(
                                    state = displayState,
                                    onDigitPress = viewModel::appendDigit,
                                    onBackspace = viewModel::backspaceDigit,
                                    onClearNumber = viewModel::clearDialedNumber,
                                    onPasteNumber = viewModel::updateDialedNumber,
                                    onNumberCursorChange = viewModel::updateDialedNumber,
                                    onCallClick = { viewModel.initiateCall() },
                                    onForceChannelPicker = {
                                        if (state.dialedNumber.isNotBlank()) {
                                            viewModel.initiateCall(forceShowPicker = true)
                                        } else {
                                            viewModel.selectTab(4)
                                        }
                                    },
                                    onSelectSuggestion = { num ->
                                        viewModel.updateDialedNumber(num)
                                        viewModel.initiateCall(num, forceShowPicker = true)
                                    },
                                    onRefreshBalance = viewModel::refreshBalance,
                                    onOpenSipSettings = { viewModel.selectTab(4) },
                                    onOpenCallTariffs = { q -> viewModel.openCallTariffSheet(q) },
                                    onStartVideoCall = { num ->
                                        val clean = num.trim()
                                        if (clean.isNotEmpty()) {
                                            onRunWithCameraPermission {
                                                viewModel.startSipVideoCall(clean, alsoStartVoice = true)
                                            }
                                        }
                                    },
                                    onStartScreenShare = { num ->
                                        val clean = num.trim()
                                        if (clean.isNotEmpty()) {
                                            onRequestScreenShare(clean, "")
                                        }
                                    },
                                    onOpenTagHub = { tab -> viewModel.openTagHub(initialTab = tab) },
                                    onOpenQrScanner = {
                                        onRunWithCameraPermission { viewModel.openQrScanner() }
                                    },
                                    onPasteSalamLink = viewModel::handleSalamQrOrLink,
                                    onShowStatusMessage = { msg -> viewModel.showStatusMessage(msg) }
                                )
                                3 -> MessagesScreen(
                                    state = displayState,
                                    onOpenConversation = { peer -> viewModel.openConversationWith(peer) },
                                    onCloseConversation = viewModel::closeConversation,
                                    onSelectMessageChannel = viewModel::setMessageChannel,
                                    onSendMessage = viewModel::sendMessage,
                                    onDeleteConversation = viewModel::deleteConversation,
                                    onCallNumber = { num ->
                                        viewModel.updateDialedNumber(num)
                                        viewModel.initiateCall(num, forceShowPicker = true)
                                    },
                                    onRefreshBalance = viewModel::refreshBalance,
                                    onOpenSipSettings = { viewModel.selectTab(4) },
                                    onRequestSmsPermission = onRequestAllPermissions,
                                    onShowStatusMessage = { msg -> viewModel.showStatusMessage(msg) },
                                    onStartP2pChat = {
                                        viewModel.openConversationWith("", IPDialFeatureStore.CHANNEL_SIP_P2P)
                                    },
                                    onRefreshP2pMessages = { viewModel.refreshSipP2pMessages(silent = false) },
                                    onStartP2pPolling = viewModel::startSipP2pPolling,
                                    onStopP2pPolling = viewModel::stopSipP2pPolling,
                                    onStartVideoCall = { peer ->
                                        val clean = peer.trim()
                                        if (clean.isNotEmpty()) {
                                            onRunWithCameraPermission {
                                                viewModel.startSipVideoCall(clean, alsoStartVoice = false)
                                            }
                                        }
                                    },
                                    onStartScreenShare = { peer ->
                                        val clean = peer.trim()
                                        if (clean.isNotEmpty()) {
                                            onRequestScreenShare(clean, "")
                                        }
                                    },
                                    onRecordVoiceNote = { peer ->
                                        viewModel.openVoiceNoteRecorder(peer, contextNote = "Sent from P2P chat")
                                    },
                                    onSetMessageFilter = viewModel::setMessageFilter,
                                    onRefreshMessages = viewModel::refreshMessages
                                )
                                else -> SettingsScreen(
                            state = displayState,
                            onRequestDefaultDialer = onRequestDefaultDialer,
                            onRequestBatteryOptimization = onRequestBatteryOptimization,
                            onRequestAllPermissions = onRequestAllPermissions,
                            onSelectDefaultChannel = viewModel::setDefaultChannel,
                            onSaveCustomSimNames = viewModel::saveCustomSimNames,
                            onToggleAutoRecord = viewModel::setAutoRecord,
                            onToggleDialpadTones = viewModel::setDialpadTones,
                            onToggleBackgroundService = viewModel::setBackgroundService,
                            onSelectTheme = viewModel::setThemePreference,
                            onSaveSipAccount = viewModel::saveAndRegisterSip,
                            onSwitchSipAccount = viewModel::switchSipAccount,
                            onToggleSipAccountActive = viewModel::setSipAccountActive,
                            onDeleteSipAccount = viewModel::deleteSipAccount,
                            onLogoutSip = viewModel::logoutSip,
                            onRefreshBalance = viewModel::refreshBalance,
                            onConnectGoogleDrive = onConnectGoogleDrive,
                            onPickDriveFolder = { viewModel.requestDriveBackupFolderPicker() },
                            onSignOutGoogleDrive = viewModel::signOutGoogleDrive,
                            onBackupRecordingToDrive = onBackupRecordingToDrive,
                            onBackupAllRecordingsToDrive = onBackupAllRecordingsToDrive,
                            onSaveRecordingViaDrivePicker = onSaveRecordingViaDrivePicker,
                            onPlayRecording = viewModel::togglePlayRecording,
                            onExportRecording = onExportRecording,
                            onDeleteRecording = viewModel::deleteRecording,
                            onCallDeveloperNumber = { num, label ->
                                viewModel.initiateCall(num, forceShowPicker = true, displayLabel = label)
                            },
                            onCheckForUpdates = { viewModel.checkRemoteStatus(silent = false) },
                            onUpdateNow = viewModel::openExplicitUpdateDialog,
                            onTransferSipBalance = viewModel::transferSipBalance,
                            onSubmitSipVoucher = viewModel::submitSipVoucherRecharge,
                            onClearSipRechargeResult = viewModel::clearSipRechargeResult,
                            onSendLiveChat = viewModel::sendLiveChatMessage,
                            onClearLiveChatError = viewModel::clearChatError,
                            onRefreshLiveChat = { viewModel.refreshLiveChat(true) },
                            onStartChatPolling = viewModel::startChatPolling,
                            onStopChatPolling = viewModel::stopChatPolling,
                            onAddBlacklist = viewModel::addBlacklistNumber,
                            onToggleBlacklist = viewModel::toggleBlacklistNumber,
                            onRemoveBlacklist = viewModel::removeBlacklistNumber,
                            onSaveCallForwarding = viewModel::saveCallForwarding,
                            onClearStatement = viewModel::clearAccountStatement,
                            onTestBalanceApi = viewModel::testBalanceApiEndpoint,
                            onSaveBalanceApi = viewModel::saveBalanceApiConfig,
                            onSavePersonalApiKey = viewModel::savePersonalApiKey,
                            onOpenTxHistory = viewModel::openTxHistorySheet,
                            onOpenCallTariffs = { viewModel.openCallTariffSheet("") },
                            onCallNumber = { num ->
                                viewModel.initiateCall(num, forceShowPicker = true)
                            },
                            onOpenDynamicUrl = viewModel::openDynamicUrl,
                            onShowStatusMessage = viewModel::showStatusMessage,
                            onOpenSoundSettings = viewModel::openSoundSettings,
                            onConsumeOpenLiveChat = viewModel::consumeOpenLiveChatRequest,
                            onSelectVoiceQualityMode = viewModel::setVoiceQualityMode,
                            onToggleNoiseCancellation = viewModel::setNoiseCancellationEnabled,
                            onSaveSipProxySettings = viewModel::saveSipProxySettings,
                            onOpenTagHub = { tab -> viewModel.openTagHub(initialTab = tab) },
                            onOpenPrivacyLock = viewModel::openPrivacySheet
                        )
                            }
                        }
                    }
                }
            }
        }

        if (state.showChannelPicker && state.pendingDialTarget != null) {
            ChannelPickerSheet(
                targetNumber = state.pendingDialLabel ?: state.pendingDialTarget,
                simSlots = state.simSlots,
                rememberedChannel = state.rememberedChannelForInput,
                sipRegistered = state.sipRegistered,
                sipServer = state.sipServer,
                balanceText = state.balanceText,
                balanceCurrency = state.balanceCurrency,
                onSelectChannel = { channel ->
                    viewModel.placeCallOnChannel(state.pendingDialTarget, channel)
                },
                onDismiss = viewModel::dismissChannelPicker
            )
        }

        if (state.showSoundSettingsSheet) {
            BackHandler { viewModel.closeSoundSettings() }
            SoundSettingsSheet(
                presets = state.soundPresets,
                controls = state.ringtoneControls,
                selectedRingtone = state.selectedRingtone,
                selectedNotification = state.selectedNotification,
                previewingKey = state.soundPreviewKey,
                onSelectPreset = viewModel::selectSoundPreset,
                onSelectSilent = viewModel::selectSilentSound,
                onPickSystemSound = onPickSystemSound,
                onPreviewPreset = viewModel::previewSoundPreset,
                onPreviewSelected = viewModel::previewSelectedSound,
                onStopPreview = viewModel::stopSoundPreview,
                onDismiss = viewModel::closeSoundSettings
            )
        }

        if (state.callScreenMode != CallScreenMode.NONE) {
            val isSimCall = state.callScreenMode == CallScreenMode.INCOMING_SIM || state.callScreenMode == CallScreenMode.ACTIVE_SIM
            InCallOverlay(
                state = state,
                onAnswer = if (isSimCall) viewModel::answerIncomingSimCall else viewModel::answerIncomingSipCall,
                onReject = if (isSimCall) viewModel::rejectIncomingSimCall else viewModel::rejectIncomingSipCall,
                onHangup = if (isSimCall) viewModel::hangupSimCall else viewModel::hangupSipCall,
                onToggleMute = viewModel::toggleMute,
                onToggleSpeaker = viewModel::toggleSpeaker,
                onToggleHold = viewModel::toggleHold,
                onToggleKeypad = viewModel::toggleInCallKeypad,
                onSendDtmf = viewModel::sendInCallDtmf,
                onToggleRecording = viewModel::toggleRecordingInCall,
                onToggleBluetooth = viewModel::toggleBluetoothAudio,
                onOpenAddParticipant = viewModel::openAddParticipantDialog,
                onDismissAddParticipant = viewModel::dismissAddParticipantDialog,
                onAddParticipant = viewModel::initiateGroupConferenceCall,
                onRemoveParticipant = viewModel::removeGroupParticipant,
                mediaState = mediaState,
                onToggleVideoCall = {
                    if (mediaState.active) {
                        if (mediaState.localMode == "video") {
                            viewModel.toggleMediaCamera()
                        } else {
                            onRunWithCameraPermission { viewModel.toggleMediaCamera() }
                        }
                    } else {
                        val target = state.activeCallNumber.trim()
                        if (target.isNotEmpty()) {
                            onRunWithCameraPermission {
                                viewModel.startSipVideoCall(
                                    targetRaw = target,
                                    displayName = state.activeCallName,
                                    alsoStartVoice = false
                                )
                            }
                        } else {
                            viewModel.showStatusMessage("No active call peer for video")
                        }
                    }
                },
                onSwitchCamera = viewModel::switchMediaCamera,
                onToggleScreenShare = {
                    if (mediaState.active && mediaState.localMode == "screen") {
                        viewModel.stopScreenShare()
                    } else {
                        val target = state.activeCallNumber.trim()
                        if (target.isNotEmpty() || mediaState.active) {
                            onRequestScreenShare(target, state.activeCallName)
                        } else {
                            viewModel.showStatusMessage("No active call peer for screen sharing")
                        }
                    }
                },
                inCallChatMessages = inCallChatMessages,
                inCallChatUnread = inCallChatUnread,
                onSendInCallChat = viewModel::sendInCallChat,
                onInCallChatVisibilityChanged = viewModel::setInCallChatVisible,
                onToggleLowDataMode = viewModel::toggleLowDataMode,
                onToggleNoiseCancellation = { viewModel.setNoiseCancellationEnabled(!state.noiseCancellationEnabled) },
                onShowStatusMessage = viewModel::showStatusMessage
            )
        } else if (mediaState.active) {
            BackHandler { viewModel.stopMediaSession() }
            StandaloneAppMediaOverlay(
                media = mediaState,
                onToggleCamera = {
                    if (mediaState.localMode == "video") {
                        viewModel.toggleMediaCamera()
                    } else {
                        onRunWithCameraPermission { viewModel.toggleMediaCamera() }
                    }
                },
                onSwitchCamera = viewModel::switchMediaCamera,
                onToggleScreenShare = {
                    if (mediaState.localMode == "screen") {
                        viewModel.stopScreenShare()
                    } else {
                        onRequestScreenShare(mediaState.peerSip, mediaState.peerDisplay)
                    }
                },
                onStartVoiceCall = {
                    val peer = mediaState.peerSip.trim()
                    if (peer.isNotEmpty()) {
                        viewModel.placeCallOnChannel(peer, IPDialFeatureStore.CHANNEL_SIP)
                    }
                },
                onEndSession = viewModel::stopMediaSession
            )
        }

        if (state.showCallTariffSheet) {
            BackHandler { viewModel.closeCallTariffSheet() }
            CallTariffSheet(
                tariffs = state.callTariffs,
                activeSipServer = state.sipServer,
                currentBalance = state.balanceText,
                balanceCurrency = state.balanceCurrency,
                initialQuery = state.tariffSheetInitialQuery,
                onRefresh = viewModel::refreshCallTariffs,
                onDismiss = viewModel::closeCallTariffSheet
            )
        }

        if (state.showTxHistorySheet) {
            BackHandler { viewModel.closeTxHistorySheet() }
            TransferRechargeHistorySheet(
                items = state.balanceHistory,
                totalRecharged = state.balanceHistoryTotalRecharged,
                totalTransferred = state.balanceHistoryTotalTransferred,
                currency = state.balanceCurrency,
                isLoading = state.isLoadingBalanceHistory,
                onRefresh = { filter -> viewModel.refreshBalanceHistory(filter) },
                onDismiss = viewModel::closeTxHistorySheet
            )
        }

        if (state.showNotificationInboxSheet) {
            NotificationCenterSheet(
                state = state,
                onDismiss = viewModel::closeNotificationInbox,
                onRefresh = { viewModel.checkRemoteStatus(silent = false) },
                onUpdateNow = {
                    viewModel.closeNotificationInbox()
                    viewModel.openExplicitUpdateDialog()
                    onStartInAppUpdate()
                },
                onOpenUrl = viewModel::openDynamicUrl
            )
        }

        if (state.maintenanceActive && state.maintenanceBlocking && state.callScreenMode == CallScreenMode.NONE) {
            BlockingMaintenanceScreen(
                state = state,
                onRetry = { viewModel.checkRemoteStatus(silent = false) }
            )
        } else if (state.showExplicitUpdateDialog && state.updateAvailable && state.callScreenMode == CallScreenMode.NONE) {
            AppUpdateDialog(
                state = state,
                onUpdateNow = onStartInAppUpdate,
                onInstallPendingApk = onInstallPendingApk,
                onSystemInstall = onSystemInstallApk,
                onUninstallAndInstall = onUninstallAndInstallApk,
                onDismiss = {
                    viewModel.dismissExplicitUpdateDialog()
                    viewModel.dismissUpdateDialog()
                }
            )
        }

        if (state.showDriveManualLinkDialog) {
            var manualEmail by remember(state.googleEmail) { mutableStateOf(state.googleEmail) }
            AlertDialog(
                onDismissRequest = viewModel::dismissDriveManualLinkDialog,
                title = { Text("Link Gmail & Drive Folder") },
                text = {
                    Column {
                        Text(
                            text = "Enter your Gmail address to link your backup profile, or pick a Google Drive / device backup folder directly.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = manualEmail,
                            onValueChange = { manualEmail = it },
                            label = { Text("Gmail Address") },
                            placeholder = { Text("yourname@gmail.com") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                viewModel.dismissDriveManualLinkDialog()
                                viewModel.requestDriveBackupFolderPicker()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Choose Google Drive Folder Instead")
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { viewModel.saveManualGoogleEmail(manualEmail) }) {
                        Text("Save Gmail")
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissDriveManualLinkDialog) {
                        Text("Cancel")
                    }
                }
            )
        }
        Box(modifier = Modifier.align(Alignment.TopCenter)) {
            IncomingMediaInviteBanner(
                invite = mediaState.incomingInvite,
                onAcceptVideo = { invite ->
                    onRunWithCameraPermission {
                        viewModel.acceptIncomingMediaInvite(invite, withCamera = true)
                    }
                },
                onAcceptViewOnly = { invite ->
                    viewModel.acceptIncomingMediaInvite(invite, withCamera = false)
                },
                onDecline = { invite ->
                    viewModel.rejectIncomingMediaInvite(invite)
                }
            )
        }

        if (state.showTagHubSheet) {
            BackHandler { viewModel.closeTagHub() }
            TagHubSheet(
                initialTab = state.tagHubInitialTab,
                prefillRoomCode = state.tagHubPrefillRoomCode,
                hubState = if (state.isDecoyMode) TagHubState() else tagHubState,
                lowDataMode = state.lowDataMode,
                voiceNotePlayback = voiceNotePlayback,
                onRefreshAll = viewModel::refreshTagHubAll,
                onSaveProfile = viewModel::saveTagProfile,
                onToggleLowData = viewModel::setLowDataMode,
                onSearchDirectory = viewModel::searchTagDirectory,
                onCallTag = { tag, display -> viewModel.startTagCall(tag, display) },
                onOpenQrScanner = {
                    onRunWithCameraPermission { viewModel.openQrScanner() }
                },
                onOpenVoiceNoteRecorder = viewModel::openVoiceNoteRecorder,
                onPlayVoiceNote = viewModel::playOrStopVoiceNote,
                onDeleteVoiceNote = viewModel::deleteVoiceNote,
                onCreateRoom = viewModel::createVoiceRoom,
                onJoinRoom = viewModel::joinVoiceRoom,
                onBlockTag = viewModel::blockTagUser,
                onReportTag = viewModel::openReportTagDialog,
                onOpenPrivacyLock = viewModel::openPrivacySheet,
                onShowMessage = { msg -> viewModel.showStatusMessage(msg) },
                onDismiss = viewModel::closeTagHub,
                localLanIp = if (state.isDecoyMode) "" else lanLocalIp,
                nearbyPeers = if (state.isDecoyMode) emptyList() else nearbyLanPeers,
                onRefreshNearby = viewModel::refreshNearbyLanPeers,
                onCallOfflineLan = viewModel::startOfflineLanCall,
                onSyncTagNow = viewModel::syncTagProfileNow
            )
        }

        if (state.showPrivacySheet) {
            BackHandler { viewModel.closePrivacySheet() }
            PrivacySecuritySheet(
                config = state.privacyConfig,
                isDecoySession = state.isDecoyMode,
                blockedTags = if (state.isDecoyMode) emptyList() else tagHubState.blockedTags,
                onSaveRealPin = viewModel::saveRealPin,
                onToggleLockEnabled = viewModel::toggleLockEnabled,
                onDisableAndClearLock = viewModel::disableAndClearLock,
                onSaveDecoyPin = viewModel::saveDecoyPin,
                onClearDecoyPin = viewModel::clearDecoyPin,
                onToggleCalculatorDisguise = viewModel::toggleCalculatorDisguise,
                onSelectAutoLockDelay = viewModel::setAutoLockDelay,
                onToggleHideDirectory = viewModel::toggleHideFromDirectory,
                onToggleLowDataMode = viewModel::setLowDataMode,
                onUnblockTag = viewModel::unblockTagUser,
                onLockNow = viewModel::lockAppNow,
                onDismiss = viewModel::closePrivacySheet
            )
        }

        if (state.showQrScanner) {
            BackHandler { viewModel.closeQrScanner() }
            QrScannerOverlay(
                onPayloadDetected = viewModel::handleSalamQrOrLink,
                onPickFromGallery = onPickQrFromGallery,
                onRequestCameraPermission = {
                    onRunWithCameraPermission { viewModel.openQrScanner() }
                },
                onDismiss = viewModel::closeQrScanner
            )
        }

        if (activeVoiceRoom.active) {
            BackHandler {
                if (activeVoiceRoom.chatOpen) {
                    viewModel.setRoomChatOpen(false)
                }
            }
            ActiveVoiceRoomOverlay(
                room = activeVoiceRoom,
                onToggleMute = viewModel::toggleRoomMute,
                onToggleSpeaker = viewModel::toggleRoomSpeaker,
                onToggleLowData = viewModel::toggleRoomLowData,
                onToggleChat = viewModel::setRoomChatOpen,
                onSendChat = viewModel::sendRoomChat,
                onLeave = { viewModel.leaveOrBurnVoiceRoom(burn = false) },
                onBurnNow = { viewModel.leaveOrBurnVoiceRoom(burn = true) },
                onCopyMessage = { msg -> viewModel.showStatusMessage(msg) }
            )
        }

        val displayedActiveCall = if (activeLanCall.active) activeLanCall else activeTagCall
        val displayedChatMessages = if (activeLanCall.active) lanChatMessages else inCallChatMessages
        val displayedChatUnread = if (activeLanCall.active) lanChatUnread else inCallChatUnread
        if (displayedActiveCall.active) {
            BackHandler { /* block accidental back exit during active call */ }
            ActiveTagCallOverlay(
                call = displayedActiveCall,
                chatMessages = displayedChatMessages,
                unreadChatCount = displayedChatUnread,
                onToggleMute = viewModel::toggleTagCallMute,
                onToggleSpeaker = viewModel::toggleTagCallSpeaker,
                onToggleLowData = viewModel::toggleTagCallLowData,
                onSendChat = viewModel::sendInCallChat,
                onChatVisibilityChanged = viewModel::setInCallChatVisible,
                onOpenVoiceNote = {
                    if (activeLanCall.active) {
                        viewModel.showStatusMessage("Voice notes require online connection; use live in-call chat offline")
                    } else {
                        viewModel.openVoiceNoteRecorder(displayedActiveCall.peerTag, contextNote = "Sent during @tag call")
                    }
                },
                onBlockPeer = {
                    val peer = displayedActiveCall.peerTag
                    viewModel.endActiveTagCall()
                    if (peer.isNotBlank() && !QrCodeHelper.isPrivateLanIpv4(peer)) {
                        viewModel.blockTagUser(peer)
                    }
                },
                onReportPeer = {
                    if (activeLanCall.active) {
                        viewModel.showStatusMessage("Reporting requires online connection")
                    } else {
                        viewModel.openReportTagDialog(displayedActiveCall.peerTag)
                    }
                },
                onEndCall = viewModel::endActiveTagCall
            )
        }

        val ringingTag = incomingLanCall ?: incomingTagCall
        if (ringingTag != null && !state.isDecoyMode) {
            BackHandler { /* require Answer or Decline on ringing call */ }
            IncomingTagCallOverlay(
                invite = ringingTag,
                onAnswer = { viewModel.acceptIncomingTagCall(ringingTag) },
                onDecline = { viewModel.rejectIncomingTagCall(ringingTag) },
                onDeclineWithVoiceNote = {
                    viewModel.rejectIncomingTagCall(ringingTag)
                    if (!ringingTag.callId.startsWith("lan_")) {
                        viewModel.openVoiceNoteRecorder(ringingTag.callerTag, contextNote = "Reply to missed call")
                    }
                },
                onBlockCaller = {
                    viewModel.rejectIncomingTagCall(ringingTag)
                    if (ringingTag.callerTag.isNotBlank() && !QrCodeHelper.isPrivateLanIpv4(ringingTag.callerTag)) {
                        viewModel.blockTagUser(ringingTag.callerTag)
                    }
                }
            )
        }

        val vnTarget = state.voiceNoteTargetTag
        if (vnTarget != null) {
            VoiceNoteRecorderDialog(
                targetTag = vnTarget,
                contextNote = state.voiceNoteContextNote,
                lowDataMode = state.lowDataMode,
                playbackState = voiceNotePlayback,
                onStartRecord = viewModel::startVoiceNoteRecording,
                onStopAndSend = viewModel::stopAndSendVoiceNote,
                onCancel = viewModel::closeVoiceNoteRecorder
            )
        }

        val repTarget = state.reportTargetTag
        if (repTarget != null) {
            ReportTagUserDialog(
                targetTag = repTarget,
                onSubmit = viewModel::submitTagReport,
                onDismiss = viewModel::closeReportTagDialog
            )
        }

        val missedPeer = state.missedTagCallPromptPeer
        if (missedPeer != null && !state.isDecoyMode) {
            AlertDialog(
                onDismissRequest = viewModel::dismissMissedTagCallPrompt,
                title = { Text("No answer from ${missedPeer.second}") },
                text = {
                    Text("Would you like to leave a quick voice note for @${missedPeer.first}?")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.openVoiceNoteRecorder(
                                missedPeer.first,
                                contextNote = "Missed call voice note"
                            )
                        },
                        modifier = Modifier.testTag("missed_call_leave_voice_note_button")
                    ) {
                        Text("Record Voice Note")
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissMissedTagCallPrompt) {
                        Text("Not Now")
                    }
                }
            )
        }

        if (state.isAppLocked &&
            ringingTag == null &&
            state.callScreenMode != CallScreenMode.INCOMING_SIP &&
            state.callScreenMode != CallScreenMode.INCOMING_SIM
        ) {
            BackHandler { /* keep lock screen active */ }
            PrivacyLockOverlay(
                calculatorDisguise = state.calculatorDisguiseEnabled,
                onVerifyPin = viewModel::verifyAppPin,
                onUnlockedReal = viewModel::onUnlockedReal,
                onUnlockedDecoy = viewModel::onUnlockedDecoy
            )
        }

        AnimatedVisibility(
            visible = isCallOrMediaOverlayActive && !state.statusBannerMessage.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 62.dp, start = 20.dp, end = 20.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 6.dp,
                modifier = Modifier.testTag("overlay_status_toast")
            ) {
                Text(
                    text = state.statusBannerMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}
