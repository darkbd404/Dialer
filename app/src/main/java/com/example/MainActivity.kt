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
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.BlockingMaintenanceScreen
import com.example.ui.components.ChannelPickerSheet
import com.example.ui.components.NotificationCenterSheet
import com.example.ui.components.TabMaintenancePlaceholder
import com.example.ui.components.TopAppNotificationHeader
import com.example.ui.screens.CallTariffSheet
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.DialPadScreen
import com.example.ui.screens.InCallOverlay
import com.example.ui.screens.IncomingMediaInviteBanner
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.RecentsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SoundSettingsSheet
import com.example.ui.screens.StandaloneAppMediaOverlay
import com.example.ui.screens.TransferRechargeHistorySheet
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
            action?.invoke()
        } else {
            viewModel.showStatusMessage("Camera permission is required for SIP video calls")
        }
    }

    private fun runWithCameraPermission(action: () -> Unit) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            action()
        } else {
            pendingCameraAction = action
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private val screenCaptureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        viewModel.onScreenCapturePermissionResult(res.resultCode, res.data)
    }

    private fun launchScreenShare(target: String, displayName: String = "") {
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (mpm == null) {
            viewModel.showStatusMessage("Screen sharing is unavailable on this device")
            return
        }
        viewModel.prepareScreenShareTarget(target, displayName)
        try {
            screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
        } catch (e: Exception) {
            viewModel.showStatusMessage("Unable to request screen share permission: ${e.message}")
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
                    onRunWithCameraPermission = { action ->
                        runWithCameraPermission(action)
                    },
                    onRequestScreenShare = { target, displayName ->
                        launchScreenShare(target, displayName)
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
        }
        val callerExtra = intent.getStringExtra("caller") ?: intent.getStringExtra("number")
        val actionExtra = intent.getStringExtra("incoming_action")
        if ("ANSWER" == actionExtra) {
            viewModel.answerIncomingSipCall()
        } else if ("REJECT" == actionExtra) {
            viewModel.rejectIncomingSipCall()
        } else if (!callerExtra.isNullOrBlank() && !"OPEN".equals(actionExtra, ignoreCase = true)) {
            viewModel.updateDialedNumber(callerExtra)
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
    onRunWithCameraPermission: (() -> Unit) -> Unit,
    onRequestScreenShare: (String, String) -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val mediaState by viewModel.appMediaState.collectAsStateWithLifecycle()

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

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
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
                        NavigationBarItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(tab.index) },
                            modifier = Modifier.testTag(tab.testTag),
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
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
                    state = state,
                    currentTabTitle = activeTabTitle,
                    onOpenInbox = viewModel::openNotificationInbox,
                    onRefreshStatus = { viewModel.checkRemoteStatus(silent = false) },
                    onOpenUpdate = viewModel::openExplicitUpdateDialog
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
                                    state = state,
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
                                    state = state,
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
                                    state = state,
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
                                    onShowStatusMessage = { msg -> viewModel.showStatusMessage(msg) }
                                )
                                3 -> MessagesScreen(
                                    state = state,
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
                                    }
                                )
                                else -> SettingsScreen(
                            state = state,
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
                            onSelectVoiceQualityMode = viewModel::setVoiceQualityMode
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
            InCallOverlay(
                state = state,
                onAnswer = viewModel::answerIncomingSipCall,
                onReject = viewModel::rejectIncomingSipCall,
                onHangup = viewModel::hangupSipCall,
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
                }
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
    }
}
