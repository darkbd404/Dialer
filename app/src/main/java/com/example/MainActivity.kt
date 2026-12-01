package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.ChannelPickerSheet
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.DialPadScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.InCallOverlay
import com.example.ui.screens.RecentsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.SalamCallerTheme

class MainActivity : ComponentActivity() {

    private val viewModel: DialerViewModel by viewModels()

    private val permissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionsAndSim()
        viewModel.refreshContacts()
    }

    private val systemRoleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshPermissionsAndSim()
    }

    private val driveAuthLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        viewModel.onGoogleDriveAuthResolution(res.data)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        permissionsLauncher.launch(IPDialPermissions.requiredPermissions())
        handleLaunchIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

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
                    onExportRecording = { entry ->
                        try {
                            startActivity(viewModel.createExportIntent(entry))
                        } catch (e: Exception) {
                            viewModel.showStatusMessage("Unable to share recording: ${e.message}")
                        }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissionsAndSim()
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
    onExportRecording: (RecordingEntry) -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }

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

    val navTabs = remember {
        listOf(
            NavTabItem(0, "Recents", Icons.Rounded.History, Icons.Outlined.History, "nav_recents"),
            NavTabItem(1, "Contacts", Icons.Rounded.Contacts, Icons.Outlined.Contacts, "nav_contacts"),
            NavTabItem(2, "Keypad", Icons.Rounded.Dialpad, Icons.Outlined.Dialpad, "nav_dialpad"),
            NavTabItem(3, "Favorites", Icons.Rounded.Star, Icons.Outlined.StarOutline, "nav_favorites"),
            NavTabItem(4, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
        )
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
                    navTabs.forEach { tab ->
                        val selected = state.selectedTab == tab.index
                        NavigationBarItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(tab.index) },
                            modifier = Modifier.testTag(tab.testTag),
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Crossfade(targetState = state.selectedTab, label = "tab_crossfade") { tabIndex ->
                    when (tabIndex) {
                        0 -> RecentsScreen(
                            state = state,
                            onSelectFilter = viewModel::setHistoryFilter,
                            onCallNumber = { num ->
                                viewModel.updateDialedNumber(num)
                                viewModel.initiateCall(num, forceShowPicker = true)
                            },
                            onClearHistory = viewModel::clearHistory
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
                            }
                        )
                        2 -> DialPadScreen(
                            state = state,
                            onDigitPress = viewModel::appendDigit,
                            onBackspace = viewModel::backspaceDigit,
                            onClearNumber = viewModel::clearDialedNumber,
                            onPasteNumber = viewModel::updateDialedNumber,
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
                            onOpenSipSettings = { viewModel.selectTab(4) }
                        )
                        3 -> FavoritesScreen(
                            state = state,
                            onDialSpeedSlot = { slot ->
                                if (slot.preferredChannel == IPDialFeatureStore.CHANNEL_ASK) {
                                    viewModel.initiateCall(slot.number, forceShowPicker = true)
                                } else {
                                    viewModel.placeCallOnChannel(slot.number, slot.preferredChannel)
                                }
                            },
                            onSaveSpeedSlot = viewModel::saveSpeedDial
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
                            onLogoutSip = viewModel::logoutSip,
                            onRefreshBalance = viewModel::refreshBalance,
                            onConnectGoogleDrive = { viewModel.connectGoogleDrive() },
                            onSignOutGoogleDrive = viewModel::signOutGoogleDrive,
                            onBackupRecordingToDrive = viewModel::backupRecordingToDrive,
                            onBackupAllRecordingsToDrive = viewModel::backupAllRecordingsToDrive,
                            onPlayRecording = viewModel::togglePlayRecording,
                            onExportRecording = onExportRecording,
                            onDeleteRecording = viewModel::deleteRecording,
                            onCallDeveloperNumber = { num, label ->
                                viewModel.initiateCall(num, forceShowPicker = true, displayLabel = label)
                            }
                        )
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
                onToggleRecording = viewModel::toggleRecordingInCall
            )
        }
    }
}
