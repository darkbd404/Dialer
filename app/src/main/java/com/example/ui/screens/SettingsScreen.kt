package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.DialerUiState
import com.example.DynamicAppItem
import com.example.IPDialBalanceManager
import com.example.IPDialFeatureStore
import com.example.R
import com.example.RecordingEntry
import com.example.RemoteFeatureControl
import com.example.SimDisplayInfo
import com.example.SipAccountEntry
import com.example.formatTimestampShort
import com.example.ui.components.FeatureIconMapper
import com.example.ui.theme.*

private data class ToolTileSpec(
    val key: String,
    val icon: ImageVector,
    val badgeColor: Color,
    val defaultTitle: String,
    val defaultSubtitle: String,
    val pillText: String,
    val pillColor: Color,
    val testTag: String,
    val onOpen: () -> Unit
)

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
        balanceApiToken: String,
        existingAccountId: String
    ) -> Unit,
    onSwitchSipAccount: (String) -> Unit,
    onToggleSipAccountActive: (String, Boolean) -> Unit,
    onDeleteSipAccount: (String) -> Unit,
    onLogoutSip: () -> Unit,
    onRefreshBalance: () -> Unit,
    onConnectGoogleDrive: () -> Unit,
    onPickDriveFolder: () -> Unit,
    onSignOutGoogleDrive: () -> Unit,
    onBackupRecordingToDrive: (RecordingEntry) -> Unit,
    onBackupAllRecordingsToDrive: () -> Unit,
    onSaveRecordingViaDrivePicker: (RecordingEntry) -> Unit,
    onPlayRecording: (RecordingEntry) -> Unit,
    onExportRecording: (RecordingEntry) -> Unit,
    onDeleteRecording: (RecordingEntry) -> Unit,
    onCallDeveloperNumber: (String, String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onUpdateNow: () -> Unit,
    onTransferSipBalance: (String, String, String) -> Unit,
    onSubmitSipVoucher: (String) -> Unit,
    onClearSipRechargeResult: () -> Unit,
    onSendLiveChat: (String, Uri?, (Boolean) -> Unit) -> Unit,
    onClearLiveChatError: () -> Unit,
    onRefreshLiveChat: () -> Unit,
    onStartChatPolling: () -> Unit,
    onStopChatPolling: () -> Unit,
    onAddBlacklist: (String, String) -> Unit,
    onToggleBlacklist: (String, Boolean) -> Unit,
    onRemoveBlacklist: (String) -> Unit,
    onSaveCallForwarding: (Boolean, String, String, String) -> Unit,
    onClearStatement: () -> Unit,
    onTestBalanceApi: (String, String) -> Unit,
    onSaveBalanceApi: (String, String) -> Unit,
    onSavePersonalApiKey: (String) -> Unit = {},
    onOpenTxHistory: () -> Unit = {},
    onOpenCallTariffs: () -> Unit = {},
    onCallNumber: (String) -> Unit,
    onOpenDynamicUrl: (String) -> Unit,
    onShowStatusMessage: (String) -> Unit,
    onOpenSoundSettings: () -> Unit = {},
    onConsumeOpenLiveChat: () -> Unit = {},
    onSelectVoiceQualityMode: (String) -> Unit = {},
    onToggleNoiseCancellation: (Boolean) -> Unit = {},
    onSaveSipProxySettings: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onOpenTagHub: (Int) -> Unit = {},
    onOpenPrivacyLock: () -> Unit = {}
) {
    val context = LocalContext.current
    var showSipAccountSheet by remember { mutableStateOf(false) }
    var showRecordingsSheet by remember { mutableStateOf(false) }
    var showSimNamesDialog by remember { mutableStateOf(false) }
    var showDefaultChannelDialog by remember { mutableStateOf(false) }
    var showVoiceQualityDialog by remember { mutableStateOf(false) }
    var showOutboundProxyDialog by remember { mutableStateOf(false) }
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var showInstallGuideDialog by remember { mutableStateOf(false) }
    var showBalanceTransferDialog by remember { mutableStateOf(false) }
    var showSipProfileSheet by remember { mutableStateOf(false) }
    var showBalanceRechargeDialog by remember { mutableStateOf(false) }
    var showBalanceApiDialog by remember { mutableStateOf(false) }
    var showBlacklistSheet by remember { mutableStateOf(false) }
    var showCallForwardingDialog by remember { mutableStateOf(false) }
    var showStatementSheet by remember { mutableStateOf(false) }
    var showLiveChatSheet by remember { mutableStateOf(false) }
    var noticeDialogData by remember { mutableStateOf<Triple<String, String, Boolean>?>(null) }

    androidx.compose.runtime.LaunchedEffect(state.openLiveChatRequested) {
        if (state.openLiveChatRequested) {
            showLiveChatSheet = true
            onConsumeOpenLiveChat()
        }
    }

    fun featureCtrl(key: String): RemoteFeatureControl? = state.featureControls[key]
    fun isFeatureEnabled(key: String): Boolean {
        val c = featureCtrl(key)
        return !(c?.deleted ?: false) && (c?.enabled ?: true)
    }
    fun isFeatureMaint(key: String): Boolean = featureCtrl(key)?.maintenance ?: false
    fun resolveIcon(key: String, fallback: ImageVector): ImageVector =
        FeatureIconMapper.resolve(featureCtrl(key)?.iconName, fallback)
    fun resolveTitle(key: String, fallback: String): String =
        featureCtrl(key)?.customTitle?.ifBlank { fallback } ?: fallback
    fun resolveSubtitle(key: String, fallback: String): String =
        featureCtrl(key)?.customSubtitle?.ifBlank { fallback } ?: fallback
    fun launchFeature(key: String, fallbackTitle: String, action: () -> Unit) {
        val ctrl = featureCtrl(key)
        if (ctrl?.maintenance == true) {
            noticeDialogData = Triple(
                resolveTitle(key, fallbackTitle),
                ctrl.maintenanceMessage.ifBlank { "This feature is temporarily under maintenance. Please check back soon." },
                true
            )
        } else {
            action()
        }
    }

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
            text = resolveTitle("tab_settings", "Settings"),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = resolveSubtitle(
                "tab_settings",
                "Manage SIP, SIM routing, Google Drive backup, permissions & developer info"
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Account & Cloud Backup Grid (2 Columns - Admin Controlled)
        val sipEnabled = isFeatureEnabled("sip_accounts")
        val driveEnabled = isFeatureEnabled("google_drive")
        if (sipEnabled || driveEnabled) {
            SettingsGroupTitle("Accounts & Cloud Backup")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (sipEnabled) {
                    val sipMaint = isFeatureMaint("sip_accounts")
                    val sipDefaultTitle = if (state.sipUsername.isNotBlank()) state.sipUsername else "SIP Accounts"
                    val sipDefaultSub = when {
                        state.sipAccounts.size > 1 -> "${state.sipAccounts.size} accounts • ${state.sipServer.ifBlank { "Inactive" }}"
                        state.sipServer.isNotBlank() -> state.sipServer
                        state.sipAccounts.isNotEmpty() -> "${state.sipAccounts.size} saved • Inactive"
                        else -> "Tap to add / switch VoIP"
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 166.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable {
                                launchFeature("sip_accounts", "SIP Accounts") {
                                    showSipAccountSheet = true
                                }
                            }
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
                                    icon = resolveIcon("sip_accounts", Icons.Rounded.Public),
                                    color = when {
                                        sipMaint -> AmberSim2
                                        !state.networkOnline -> CrimsonAlert
                                        state.sipRegistered -> EmeraldCall
                                        else -> GoogleBlue
                                    }
                                )
                                if (!sipMaint && state.sipUsername.isNotBlank()) {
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
                                text = resolveTitle("sip_accounts", sipDefaultTitle),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = resolveSubtitle("sip_accounts", sipDefaultSub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val balChip = when {
                                sipMaint -> "Maint"
                                !state.networkOnline -> state.networkOfflineReason.ifBlank { "Offline" }
                                state.balanceText.isNotBlank() -> "Bal: ${state.balanceText} ${state.balanceCurrency}".trim()
                                state.sipRegistered -> "Online (${state.sipTransport})"
                                else -> state.sipStatusText
                            }
                            StatusPill(
                                text = balChip,
                                color = when {
                                    sipMaint -> AmberSim2
                                    !state.networkOnline -> CrimsonAlert
                                    state.sipRegistered -> EmeraldCall
                                    else -> AmberSim2
                                }
                            )
                        }
                    }
                }

                if (driveEnabled) {
                    val driveMaint = isFeatureMaint("google_drive")
                    val driveReady = state.googleSignedIn || state.driveBackupFolderLinked
                    val driveDefaultTitle = when {
                        state.driveBackupFolderLinked && state.googleSignedIn -> "Drive Synced"
                        state.googleSignedIn -> "Gmail Linked"
                        state.driveBackupFolderLinked -> "Folder Ready"
                        else -> "Google Drive"
                    }
                    val driveDefaultSub = when {
                        state.googleEmail.isNotBlank() -> state.googleEmail
                        state.driveBackupFolderLinked -> "Drive backup folder set"
                        else -> "Link Gmail or Drive folder"
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 166.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable {
                                launchFeature("google_drive", "Cloud Drive Sync") {
                                    if (driveReady) onBackupAllRecordingsToDrive()
                                    else onConnectGoogleDrive()
                                }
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
                                SquircleBadge(
                                    resolveIcon("google_drive", Icons.Rounded.CloudUpload),
                                    if (driveMaint) AmberSim2 else GoogleBlue
                                )
                                if (!driveMaint && driveReady) {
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
                                text = resolveTitle("google_drive", driveDefaultTitle),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = resolveSubtitle("google_drive", driveDefaultSub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            StatusPill(
                                text = when {
                                    driveMaint -> "Maint"
                                    state.isBackingUpToDrive -> "Backing up..."
                                    driveReady -> "Backup (${state.recordings.size})"
                                    else -> "Tap to Link"
                                },
                                color = if (driveMaint) AmberSim2 else if (driveReady) EmeraldCall else GoogleBlue
                            )
                        }
                    }
                }
            }

            if (driveEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            launchFeature("google_drive", "Cloud Drive Sync") {
                                onPickDriveFolder()
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pick_drive_folder_button")
                    ) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.driveBackupFolderLinked) "Change Drive Folder" else "Link Drive Folder",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (state.recordings.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                launchFeature("google_drive", "Cloud Drive Sync") {
                                    onSaveRecordingViaDrivePicker(state.recordings.first())
                                }
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_via_drive_picker_button")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Latest", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        if (isFeatureEnabled("balance_transfer")) {
            val transferMaint = isFeatureMaint("balance_transfer")
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable {
                        launchFeature("balance_transfer", "SIP Balance Transfer") {
                            showBalanceTransferDialog = true
                        }
                    }
                    .testTag("open_balance_transfer_button"),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SquircleBadge(
                        icon = resolveIcon("balance_transfer", Icons.Rounded.CurrencyExchange),
                        color = if (transferMaint) AmberSim2 else EmeraldCall
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = resolveTitle("balance_transfer", "SIP Balance Transfer"),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val defaultTransferSub = if (state.balanceText.isNotBlank()) {
                            "Available: ${state.balanceText} ${state.balanceCurrency}".trim()
                        } else {
                            "Send SIP credit to another user account"
                        }
                        Text(
                            text = resolveSubtitle("balance_transfer", defaultTransferSub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StatusPill(
                        text = if (transferMaint) "Maint" else "Transfer",
                        color = if (transferMaint) AmberSim2 else EmeraldCall
                    )
                }
            }
        }

        if (isFeatureEnabled("live_chat_admin")) {
            val chatMaint = isFeatureMaint("live_chat_admin")
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable {
                        launchFeature("live_chat_admin", "Live Chat Admin") {
                            showLiveChatSheet = true
                        }
                    }
                    .testTag("open_live_chat_admin_button"),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SquircleBadge(
                        icon = resolveIcon("live_chat_admin", Icons.Rounded.SupportAgent),
                        color = if (chatMaint) AmberSim2 else GoogleBlue
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = resolveTitle("live_chat_admin", "Live Chat Admin"),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val defaultChatSub = "Private 1-on-1 messaging, files & documents"
                        Text(
                            text = resolveSubtitle("live_chat_admin", defaultChatSub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StatusPill(
                        text = when {
                            chatMaint -> "Maint"
                            state.chatUnreadCount > 0 -> "${state.chatUnreadCount} New"
                            else -> "Chat"
                        },
                        color = when {
                            chatMaint -> AmberSim2
                            state.chatUnreadCount > 0 -> CrimsonAlert
                            else -> GoogleBlue
                        }
                    )
                }
            }
        }

        // SIP Tools & Services Grid (2 Columns - All Admin Controlled)
        val sipTools = remember(
            state.featureControls,
            state.sipUsername,
            state.sipRegistered,
            state.balanceText,
            state.balanceCurrency,
            state.blacklist.size,
            state.callForwardingEnabled,
            state.callForwardingTarget,
            state.accountStatement.size,
            state.balanceHistory.size,
            state.callTariffs.size,
            state.sipApiAccessMode,
            state.sipApiEnabled
        ) {
            listOf(
                ToolTileSpec(
                    key = "sip_profile",
                    icon = Icons.Rounded.Badge,
                    badgeColor = GoogleBlue,
                    defaultTitle = "SIP Profile",
                    defaultSubtitle = if (state.sipUsername.isNotBlank()) "${state.sipUsername}@${state.sipServer}" else "View VoIP account details",
                    pillText = if (state.sipRegistered) "Online" else "Inspect",
                    pillColor = if (state.sipRegistered) EmeraldCall else GoogleBlue,
                    testTag = "open_sip_profile_tile",
                    onOpen = { showSipProfileSheet = true }
                ),
                ToolTileSpec(
                    key = "balance_show",
                    icon = Icons.Rounded.Api,
                    badgeColor = CyanSip,
                    defaultTitle = "API to Balance Show",
                    defaultSubtitle = if (state.balanceText.isNotBlank()) "Live: ${state.balanceText} ${state.balanceCurrency}".trim() else "Check live SIP balance API",
                    pillText = if (state.isTestingBalanceApi) "Testing" else "Check",
                    pillColor = CyanSip,
                    testTag = "open_balance_api_tile",
                    onOpen = { showBalanceApiDialog = true }
                ),
                ToolTileSpec(
                    key = "balance_recharge",
                    icon = Icons.Rounded.AddCard,
                    badgeColor = EmeraldCall,
                    defaultTitle = "Balance Recharge",
                    defaultSubtitle = "SIP server portal & voucher PIN",
                    pillText = "Top-Up",
                    pillColor = EmeraldCall,
                    testTag = "open_balance_recharge_tile",
                    onOpen = { showBalanceRechargeDialog = true }
                ),
                ToolTileSpec(
                    key = "tx_history",
                    icon = Icons.Rounded.History,
                    badgeColor = EmeraldCall,
                    defaultTitle = "Transfer & Recharge",
                    defaultSubtitle = "All transfers & past recharges",
                    pillText = if (state.balanceHistory.isNotEmpty()) "${state.balanceHistory.size} rows" else "History",
                    pillColor = EmeraldCall,
                    testTag = "open_tx_history_tile",
                    onOpen = onOpenTxHistory
                ),
                ToolTileSpec(
                    key = "call_tariffs",
                    icon = Icons.Rounded.PriceChange,
                    badgeColor = GoogleBlue,
                    defaultTitle = "Call Tariff / Rates",
                    defaultSubtitle = "Per-min rates by SIP provider",
                    pillText = if (state.callTariffs.isNotEmpty()) "${state.callTariffs.size} rates" else "Rates",
                    pillColor = GoogleBlue,
                    testTag = "open_call_tariff_tile",
                    onOpen = onOpenCallTariffs
                ),
                ToolTileSpec(
                    key = "account_statement",
                    icon = Icons.Rounded.ReceiptLong,
                    badgeColor = IndigoAccent,
                    defaultTitle = "Account Statement",
                    defaultSubtitle = "Calls, recharges & transfers",
                    pillText = "${state.accountStatement.size} logs",
                    pillColor = IndigoAccent,
                    testTag = "open_account_statement_tile",
                    onOpen = { showStatementSheet = true }
                ),
                ToolTileSpec(
                    key = "blacklist",
                    icon = Icons.Rounded.Block,
                    badgeColor = CrimsonAlert,
                    defaultTitle = "Blacklist",
                    defaultSubtitle = "Block spam or unwanted numbers",
                    pillText = "${state.blacklist.count { it.enabled }} blocked",
                    pillColor = if (state.blacklist.any { it.enabled }) CrimsonAlert else CobaltPrimary,
                    testTag = "open_blacklist_tile",
                    onOpen = { showBlacklistSheet = true }
                ),
                ToolTileSpec(
                    key = "call_forwarding",
                    icon = Icons.Rounded.PhoneForwarded,
                    badgeColor = AmberSim2,
                    defaultTitle = "Call Forwarding",
                    defaultSubtitle = if (state.callForwardingEnabled && state.callForwardingTarget.isNotBlank()) {
                        "-> ${state.callForwardingTarget}"
                    } else {
                        "Redirect calls automatically"
                    },
                    pillText = if (state.callForwardingEnabled) "Active" else "Off",
                    pillColor = if (state.callForwardingEnabled) EmeraldCall else AmberSim2,
                    testTag = "open_call_forwarding_tile",
                    onOpen = { showCallForwardingDialog = true }
                )
            ).filter { isFeatureEnabled(it.key) }
        }

        if (sipTools.isNotEmpty()) {
            Spacer(modifier = Modifier.height(20.dp))
            SettingsGroupTitle("SIP Tools & Account Services")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                sipTools.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { spec ->
                            val maint = isFeatureMaint(spec.key)
                            val title = resolveTitle(spec.key, spec.defaultTitle)
                            SettingsGridTile(
                                icon = resolveIcon(spec.key, spec.icon),
                                badgeColor = if (maint) AmberSim2 else spec.badgeColor,
                                title = title,
                                subtitle = resolveSubtitle(spec.key, spec.defaultSubtitle),
                                pillText = if (maint) "Maint" else spec.pillText,
                                pillColor = if (maint) AmberSim2 else spec.pillColor,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(spec.testTag),
                                onClick = { launchFeature(spec.key, spec.defaultTitle, spec.onOpen) }
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Dynamic Admin-Added Tools / System Items Grid (OTA editable/deletable without app reinstall)
        val enabledDynamic = remember(state.dynamicItems) {
            state.dynamicItems.filter { it.enabled }
        }
        if (enabledDynamic.isNotEmpty()) {
            Spacer(modifier = Modifier.height(20.dp))
            SettingsGroupTitle("Services & Custom Tools")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                enabledDynamic.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { item ->
                            val tint = if (item.inMaintenance) AmberSim2
                            else parseDynamicColorHex(item.colorHex, GoogleBlue)
                            SettingsGridTile(
                                icon = resolveDynamicIcon(item.iconName),
                                badgeColor = tint,
                                title = item.title,
                                subtitle = item.subtitle.ifBlank { item.actionType.replace('_', ' ') },
                                pillText = if (item.inMaintenance) "Maint" else "Open",
                                pillColor = tint,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dynamic_item_${item.id}"),
                                onClick = {
                                    if (item.inMaintenance) {
                                        noticeDialogData = Triple(
                                            item.title,
                                            item.maintenanceMessage.ifBlank { "This tool is temporarily under maintenance." },
                                            true
                                        )
                                    } else {
                                        when (item.actionType.lowercase()) {
                                            "open_url" -> onOpenDynamicUrl(item.actionValue)
                                            "dial" -> {
                                                if (item.actionValue.isNotBlank()) onCallNumber(item.actionValue)
                                            }
                                            "balance_api" -> showBalanceApiDialog = true
                                            "sip_profile" -> showSipProfileSheet = true
                                            "balance_recharge" -> showBalanceRechargeDialog = true
                                            "blacklist" -> showBlacklistSheet = true
                                            "call_forwarding" -> showCallForwardingDialog = true
                                            "statement" -> showStatementSheet = true
                                            "live_chat", "live_chat_admin" -> showLiveChatSheet = true
                                            else -> {
                                                noticeDialogData = Triple(
                                                    item.title,
                                                    item.actionValue.ifBlank { item.subtitle.ifBlank { "Active service" } },
                                                    false
                                                )
                                            }
                                        }
                                    }
                                }
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // SIM, Routing & System Grid (2 Columns - All Admin Controlled)
        val simRoutingRenderers: List<@Composable (Modifier) -> Unit> = buildList {
            if (isFeatureEnabled("sim_slot_names")) {
                add { mod ->
                    val maint = isFeatureMaint("sim_slot_names")
                    SettingsGridTile(
                        icon = resolveIcon("sim_slot_names", Icons.Rounded.SimCard),
                        badgeColor = if (maint) AmberSim2 else CobaltPrimary,
                        title = resolveTitle("sim_slot_names", "SIM Slot Names"),
                        subtitle = resolveSubtitle("sim_slot_names", "${sim1.displayTitle} • ${sim2.displayTitle}"),
                        pillText = if (maint) "Maint" else "Edit",
                        pillColor = if (maint) AmberSim2 else CobaltPrimary,
                        modifier = mod.testTag("tile_sim_slot_names"),
                        onClick = { launchFeature("sim_slot_names", "SIM Slot Names") { showSimNamesDialog = true } }
                    )
                }
            }
            if (isFeatureEnabled("default_channel")) {
                add { mod ->
                    val maint = isFeatureMaint("default_channel")
                    SettingsGridTile(
                        icon = resolveIcon("default_channel", Icons.Rounded.SwapCalls),
                        badgeColor = if (maint) AmberSim2 else CyanSip,
                        title = resolveTitle("default_channel", "Default Channel"),
                        subtitle = resolveSubtitle("default_channel", defaultChannelLabel),
                        pillText = if (maint) "Maint" else "Change",
                        pillColor = if (maint) AmberSim2 else CyanSip,
                        modifier = mod.testTag("tile_default_channel"),
                        onClick = { launchFeature("default_channel", "Default Calling Channel") { showDefaultChannelDialog = true } }
                    )
                }
            }
            if (isFeatureEnabled("default_dialer")) {
                add { mod ->
                    val maint = isFeatureMaint("default_dialer")
                    SettingsGridTile(
                        icon = resolveIcon("default_dialer", Icons.Rounded.PhoneAndroid),
                        badgeColor = if (maint) AmberSim2 else IndigoAccent,
                        title = resolveTitle("default_dialer", "Default Dialer"),
                        subtitle = resolveSubtitle("default_dialer", if (state.isDefaultDialer) "Active Phone App" else "Set as default dialer"),
                        pillText = if (maint) "Maint" else if (state.isDefaultDialer) "Active" else "Set Now",
                        pillColor = if (maint) AmberSim2 else if (state.isDefaultDialer) EmeraldCall else IndigoAccent,
                        modifier = mod.testTag("tile_default_dialer"),
                        onClick = { launchFeature("default_dialer", "Default Phone App") { onRequestDefaultDialer() } }
                    )
                }
            }
            if (isFeatureEnabled("battery_saver")) {
                add { mod ->
                    val maint = isFeatureMaint("battery_saver")
                    SettingsGridTile(
                        icon = resolveIcon("battery_saver", Icons.Rounded.BatteryChargingFull),
                        badgeColor = AmberSim2,
                        title = resolveTitle("battery_saver", "Battery Saver"),
                        subtitle = resolveSubtitle("battery_saver", if (state.isIgnoringBatteryOpt) "Unrestricted SIP" else "Allow background run"),
                        pillText = if (maint) "Maint" else if (state.isIgnoringBatteryOpt) "Allowed" else "Fix",
                        pillColor = if (maint) AmberSim2 else if (state.isIgnoringBatteryOpt) EmeraldCall else AmberSim2,
                        modifier = mod.testTag("tile_battery_saver"),
                        onClick = { launchFeature("battery_saver", "Battery Saver") { onRequestBatteryOptimization() } }
                    )
                }
            }
            if (isFeatureEnabled("background_sip")) {
                add { mod ->
                    val maint = isFeatureMaint("background_sip")
                    SettingsSwitchGridTile(
                        icon = resolveIcon("background_sip", Icons.Rounded.Sync),
                        badgeColor = if (maint) AmberSim2 else CyanSip,
                        title = resolveTitle("background_sip", "Background SIP"),
                        subtitle = resolveSubtitle("background_sip", "Incoming SIP alerts"),
                        checked = state.backgroundServiceEnabled,
                        isMaintenance = maint,
                        onCheckedChange = { enabled ->
                            launchFeature("background_sip", "Run SIP in Background") {
                                onToggleBackgroundService(enabled)
                            }
                        },
                        modifier = mod.testTag("tile_background_sip")
                    )
                }
            }
            if (isFeatureEnabled("dialpad_tones")) {
                add { mod ->
                    val maint = isFeatureMaint("dialpad_tones")
                    SettingsSwitchGridTile(
                        icon = resolveIcon("dialpad_tones", Icons.Rounded.Dialpad),
                        badgeColor = if (maint) AmberSim2 else IndigoAccent,
                        title = resolveTitle("dialpad_tones", "Dialpad Tones"),
                        subtitle = resolveSubtitle("dialpad_tones", "Keypad DTMF sound"),
                        checked = state.dialpadTonesEnabled,
                        isMaintenance = maint,
                        onCheckedChange = { enabled ->
                            launchFeature("dialpad_tones", "Dialpad Tones") {
                                onToggleDialpadTones(enabled)
                            }
                        },
                        modifier = mod.testTag("tile_dialpad_tones")
                    )
                }
            }
            if (isFeatureEnabled("sound_settings")) {
                add { mod ->
                    val featMaint = isFeatureMaint("sound_settings")
                    val ctrl = state.ringtoneControls
                    val isMaint = featMaint || ctrl.maintenanceMode
                    val isLocked = ctrl.adminLocked
                    val activeRing = state.selectedRingtone.title.ifBlank { "Default" }
                    val activeNotif = state.selectedNotification.title.ifBlank { "Default" }
                    SettingsGridTile(
                        icon = resolveIcon("sound_settings", Icons.Rounded.NotificationsActive),
                        badgeColor = if (isMaint) AmberSim2 else if (isLocked) CobaltPrimary else EmeraldCall,
                        title = resolveTitle("sound_settings", "Ringtones & Sounds"),
                        subtitle = resolveSubtitle("sound_settings", "$activeRing • $activeNotif"),
                        pillText = when {
                            isMaint -> "Maint"
                            isLocked -> "Admin Set"
                            else -> "Customize"
                        },
                        pillColor = when {
                            isMaint -> AmberSim2
                            isLocked -> CobaltPrimary
                            else -> EmeraldCall
                        },
                        modifier = mod.testTag("tile_sound_settings"),
                        onClick = {
                            launchFeature("sound_settings", "Ringtones & Sounds") {
                                onOpenSoundSettings()
                            }
                        }
                    )
                }
            }
        }

        if (simRoutingRenderers.isNotEmpty()) {
            Spacer(modifier = Modifier.height(20.dp))
            SettingsGroupTitle("SIM Routing & Calling Grid")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                simRoutingRenderers.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { renderer -> renderer(Modifier.weight(1f)) }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Call Recording, Diagnostics & Updates Grid (2 Columns - All Admin Controlled)
        val systemToolRenderers: List<@Composable (Modifier) -> Unit> = buildList {
            if (isFeatureEnabled("auto_recording")) {
                add { mod ->
                    val maint = isFeatureMaint("auto_recording")
                    SettingsSwitchGridTile(
                        icon = resolveIcon("auto_recording", Icons.Rounded.FiberManualRecord),
                        badgeColor = if (maint) AmberSim2 else CrimsonAlert,
                        title = resolveTitle("auto_recording", "Auto Recording"),
                        subtitle = resolveSubtitle("auto_recording", "Save call voice"),
                        checked = state.autoRecordEnabled,
                        isMaintenance = maint,
                        onCheckedChange = { enabled ->
                            launchFeature("auto_recording", "Auto-Record All Calls") {
                                onToggleAutoRecord(enabled)
                            }
                        },
                        modifier = mod.testTag("tile_auto_recording")
                    )
                }
            }
            if (isFeatureEnabled("recordings_vault")) {
                add { mod ->
                    val maint = isFeatureMaint("recordings_vault")
                    SettingsGridTile(
                        icon = resolveIcon("recordings_vault", Icons.Rounded.GraphicEq),
                        badgeColor = if (maint) AmberSim2 else EmeraldCall,
                        title = resolveTitle("recordings_vault", "Recordings Vault"),
                        subtitle = resolveSubtitle("recordings_vault", "Play, Share & Drive"),
                        pillText = if (maint) "Maint" else "${state.recordings.size} files",
                        pillColor = if (maint) AmberSim2 else EmeraldCall,
                        modifier = mod.testTag("tile_recordings_vault"),
                        onClick = { launchFeature("recordings_vault", "Recordings Vault") { showRecordingsSheet = true } }
                    )
                }
            }
            if (isFeatureEnabled("tag_calling")) {
                add { mod ->
                    val maint = isFeatureMaint("tag_calling")
                    SettingsGridTile(
                        icon = resolveIcon("tag_calling", Icons.Rounded.AlternateEmail),
                        badgeColor = if (maint) AmberSim2 else CyanSip,
                        title = resolveTitle("tag_calling", "@Tag & Secret Rooms"),
                        subtitle = resolveSubtitle("tag_calling", "No-number QR call & rooms"),
                        pillText = when {
                            maint -> "Maint"
                            state.myTagHandle.isNotBlank() -> "@${state.myTagHandle}"
                            else -> "Claim @tag"
                        },
                        pillColor = if (maint) AmberSim2 else CyanSip,
                        modifier = mod.testTag("tile_tag_hub"),
                        onClick = { launchFeature("tag_calling", "@Tag & Secret Rooms") { onOpenTagHub(0) } }
                    )
                }
            }
            if (isFeatureEnabled("privacy_decoy_lock")) {
                add { mod ->
                    val maint = isFeatureMaint("privacy_decoy_lock")
                    val lockPill = when {
                        maint -> "Maint"
                        state.privacyLockEnabled && state.calculatorDisguiseEnabled -> "Calc PIN"
                        state.privacyLockEnabled -> "PIN On"
                        else -> "Off"
                    }
                    SettingsGridTile(
                        icon = resolveIcon("privacy_decoy_lock", Icons.Rounded.Shield),
                        badgeColor = if (maint) AmberSim2 else if (state.privacyLockEnabled) EmeraldCall else IndigoAccent,
                        title = resolveTitle("privacy_decoy_lock", "Privacy & Decoy Lock"),
                        subtitle = resolveSubtitle("privacy_decoy_lock", "App lock, calculator & block"),
                        pillText = lockPill,
                        pillColor = if (maint) AmberSim2 else if (state.privacyLockEnabled) EmeraldCall else IndigoAccent,
                        modifier = mod.testTag("tile_privacy_lock"),
                        onClick = { launchFeature("privacy_decoy_lock", "Privacy & Decoy Lock", onOpenPrivacyLock) }
                    )
                }
            }
            if (isFeatureEnabled("hd_voice_settings")) {
                add { mod ->
                    val maint = isFeatureMaint("hd_voice_settings")
                    val modePill = when {
                        maint -> "Maint"
                        state.voiceQualityMode == com.example.SipHdAudioEngine.MODE_BD_CARRIER -> "BD SIM HD"
                        state.voiceQualityMode == com.example.SipHdAudioEngine.MODE_LOW_DATA -> "Low-Data"
                        state.voiceQualityMode == com.example.SipHdAudioEngine.MODE_MOBILE_STABLE -> "Mobile HD"
                        state.voiceQualityMode == com.example.SipHdAudioEngine.MODE_WIFI_LOW_LATENCY -> "WiFi Fast"
                        else -> "Auto HD"
                    }
                    val ncLabel = if (state.noiseCancellationEnabled) "NC ON • Anti-jitter & PLC" else "NC OFF • Anti-jitter & PLC"
                    SettingsGridTile(
                        icon = resolveIcon("hd_voice_settings", Icons.Rounded.SurroundSound),
                        badgeColor = if (maint || state.voiceQualityMode == com.example.SipHdAudioEngine.MODE_LOW_DATA) AmberSim2 else EmeraldCall,
                        title = resolveTitle("hd_voice_settings", "HD Voice & Noise Cancel"),
                        subtitle = resolveSubtitle("hd_voice_settings", ncLabel),
                        pillText = modePill,
                        pillColor = if (maint || state.voiceQualityMode == com.example.SipHdAudioEngine.MODE_LOW_DATA) AmberSim2 else EmeraldCall,
                        modifier = mod.testTag("tile_hd_voice_mode"),
                        onClick = { launchFeature("hd_voice_settings", "HD Voice & Noise Cancellation") { showVoiceQualityDialog = true } }
                    )
                }
            }
            if (isFeatureEnabled("outbound_proxy")) {
                add { mod ->
                    val maint = isFeatureMaint("outbound_proxy")
                    val hasProxy = state.sipOutboundProxy.isNotBlank() || state.sipRegularProxy.isNotBlank()
                    val proxyPill = when {
                        maint -> "Maint"
                        hasProxy && state.sipUseIpv6Sdp -> "Proxy + IPv6"
                        hasProxy -> "Proxy ON"
                        state.sipUseIpv6Sdp -> "IPv6 SDP"
                        else -> "Direct"
                    }
                    val proxySub = when {
                        state.sipOutboundProxy.isNotBlank() -> state.sipOutboundProxy
                        state.sipRegularProxy.isNotBlank() -> "2nd hop: ${state.sipRegularProxy}"
                        else -> "SIP routing & IPv6 SDP"
                    }
                    SettingsGridTile(
                        icon = resolveIcon("outbound_proxy", Icons.Rounded.AltRoute),
                        badgeColor = if (maint) AmberSim2 else if (hasProxy || state.sipUseIpv6Sdp) GoogleBlue else CyanSip,
                        title = resolveTitle("outbound_proxy", "Outbound Proxy & IPv6"),
                        subtitle = resolveSubtitle("outbound_proxy", proxySub),
                        pillText = proxyPill,
                        pillColor = if (maint) AmberSim2 else if (hasProxy || state.sipUseIpv6Sdp) GoogleBlue else CyanSip,
                        modifier = mod.testTag("tile_outbound_proxy"),
                        onClick = { launchFeature("outbound_proxy", "Outbound Proxy & IPv6") { showOutboundProxyDialog = true } }
                    )
                }
            }
            if (isFeatureEnabled("app_version")) {
                add { mod ->
                    val maint = isFeatureMaint("app_version")
                    val defaultTitle = if (state.updateAvailable) "Update Ready" else "App Version"
                    val defaultSub = if (state.updateAvailable && state.updateVersionName.isNotBlank()) {
                        "v${com.example.BuildConfig.VERSION_NAME} → v${state.updateVersionName}"
                    } else {
                        "Version ${com.example.BuildConfig.VERSION_NAME} (Build ${com.example.BuildConfig.VERSION_CODE})"
                    }
                    SettingsGridTile(
                        icon = resolveIcon("app_version", Icons.Rounded.SystemUpdate),
                        badgeColor = if (maint) AmberSim2 else if (state.updateAvailable) EmeraldCall else GoogleBlue,
                        title = resolveTitle("app_version", defaultTitle),
                        subtitle = resolveSubtitle("app_version", defaultSub),
                        pillText = when {
                            maint -> "Maint"
                            state.isCheckingRemoteStatus -> "Checking"
                            state.updateAvailable -> "Update Now"
                            else -> "v${com.example.BuildConfig.VERSION_NAME}"
                        },
                        pillColor = if (maint) AmberSim2 else if (state.updateAvailable) EmeraldCall else GoogleBlue,
                        modifier = mod.testTag("tile_app_version"),
                        onClick = {
                            launchFeature("app_version", "App Version & Updates") {
                                if (state.updateAvailable) onUpdateNow() else onCheckForUpdates()
                            }
                        }
                    )
                }
            }
            if (isFeatureEnabled("call_summary")) {
                add { mod ->
                    val maint = isFeatureMaint("call_summary")
                    SettingsGridTile(
                        icon = resolveIcon("call_summary", Icons.Rounded.Analytics),
                        badgeColor = if (maint) AmberSim2 else CobaltPrimary,
                        title = resolveTitle("call_summary", "Call Summary"),
                        subtitle = resolveSubtitle(
                            "call_summary",
                            "Connected: ${state.totalConnectedCalls} • Failed: ${state.totalFailedCalls}"
                        ),
                        pillText = if (maint) "Maint" else if (state.networkOnline) "Online" else "Offline",
                        pillColor = if (maint) AmberSim2 else if (state.networkOnline) EmeraldCall else CrimsonAlert,
                        modifier = mod.testTag("tile_call_summary"),
                        onClick = { launchFeature("call_summary", "Call Summary Reports") { onCheckForUpdates() } }
                    )
                }
            }
            if (isFeatureEnabled("voip_diagnostics")) {
                add { mod ->
                    val maint = isFeatureMaint("voip_diagnostics")
                    SettingsGridTile(
                        icon = resolveIcon("voip_diagnostics", Icons.Rounded.NetworkCheck),
                        badgeColor = if (maint) AmberSim2 else CyanSip,
                        title = resolveTitle("voip_diagnostics", "VoIP Diagnostics"),
                        subtitle = resolveSubtitle("voip_diagnostics", "Test SIP connection & ping"),
                        pillText = if (maint) "Maint" else "Run Test",
                        pillColor = if (maint) AmberSim2 else CyanSip,
                        modifier = mod.testTag("tile_voip_diagnostics"),
                        onClick = {
                            launchFeature("voip_diagnostics", "VoIP Diagnostics") {
                                showDiagnosticsDialog = true
                            }
                        }
                    )
                }
            }
            if (isFeatureEnabled("install_guide")) {
                add { mod ->
                    val maint = isFeatureMaint("install_guide")
                    SettingsGridTile(
                        icon = resolveIcon("install_guide", Icons.Rounded.Security),
                        badgeColor = if (maint) AmberSim2 else EmeraldCall,
                        title = resolveTitle("install_guide", "Safe Install Guide"),
                        subtitle = resolveSubtitle("install_guide", "Bypass Play Protect warning"),
                        pillText = if (maint) "Maint" else "Guide",
                        pillColor = if (maint) AmberSim2 else EmeraldCall,
                        modifier = mod.testTag("tile_install_guide"),
                        onClick = {
                            launchFeature("install_guide", "Safe Install Guide") {
                                showInstallGuideDialog = true
                            }
                        }
                    )
                }
            }
        }

        if (systemToolRenderers.isNotEmpty()) {
            Spacer(modifier = Modifier.height(20.dp))
            SettingsGroupTitle("Recording, Diagnostics & Updates")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                systemToolRenderers.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { renderer -> renderer(Modifier.weight(1f)) }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Appearance Theme Grid (3 Columns - Admin Controlled)
        if (isFeatureEnabled("theme_appearance")) {
            val themeMaint = isFeatureMaint("theme_appearance")
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsGroupTitle(resolveTitle("theme_appearance", "Theme Appearance"))
                if (themeMaint) {
                    StatusPill(text = "Maint", color = AmberSim2)
                }
            }
            val themeSub = resolveSubtitle("theme_appearance", "")
            if (themeSub.isNotBlank()) {
                Text(
                    text = themeSub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
                )
            }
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
                    val tileAccent = if (themeMaint) AmberSim2 else accent
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 92.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .then(
                                if (selected && !themeMaint) Modifier.border(2.dp, tileAccent, RoundedCornerShape(18.dp))
                                else Modifier
                            )
                            .clickable {
                                launchFeature("theme_appearance", "Theme & Appearance") {
                                    onSelectTheme(mode)
                                }
                            },
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected && !themeMaint) tileAccent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            SquircleBadge(icon = icon, color = tileAccent)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = mode,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (selected && !themeMaint) tileAccent else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Permissions Grid (3 Columns - Admin Controlled)
        if (isFeatureEnabled("app_permissions")) {
            val permMaint = isFeatureMaint("app_permissions")
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsGroupTitle(resolveTitle("app_permissions", "App Permissions Grid"))
                if (permMaint) {
                    StatusPill(text = "Maint", color = AmberSim2)
                }
            }
            val permSub = resolveSubtitle("app_permissions", "")
            if (permSub.isNotBlank()) {
                Text(
                    text = permSub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
                )
            }
            val onPermClick: () -> Unit = {
                launchFeature("app_permissions", "App Permissions") {
                    onRequestAllPermissions()
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PermissionGridTile(Icons.Rounded.Phone, "Phone & Log", state.hasPhonePermission && state.hasCallLogPermission, onPermClick, Modifier.weight(1f), permMaint)
                    PermissionGridTile(Icons.Rounded.Contacts, "Contacts", state.hasContactsPermission && state.hasWriteContactsPermission, onPermClick, Modifier.weight(1f), permMaint)
                    PermissionGridTile(Icons.Rounded.Sms, "SIM SMS", state.hasSmsPermission, onPermClick, Modifier.weight(1f), permMaint)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PermissionGridTile(Icons.Rounded.Mic, "Microphone", state.hasAudioPermission, onPermClick, Modifier.weight(1f), permMaint)
                    PermissionGridTile(Icons.Rounded.Notifications, "Alerts", state.hasNotificationPermission, onPermClick, Modifier.weight(1f), permMaint)
                    PermissionGridTile(Icons.Rounded.LocationOn, "Location", state.hasLocationPermission, onPermClick, Modifier.weight(1f), permMaint)
                }
            }
        }

        // Developer & About Section (Controlled dynamically by Admin Panel)
        val devCtrl = state.devAboutControls
        val enabledDevTiles = remember(devCtrl) {
            buildList {
                if (devCtrl.mobileCall) add(Triple("Mobile Call", Pair(Icons.Rounded.Call, EmeraldCall), Pair("dev_call_mobile") { onCallDeveloperNumber("01620230864", "Abdus Salam • Mobile Call") }))
                if (devCtrl.ipCall1) add(Triple("IP Call 1", Pair(Icons.Rounded.Call, EmeraldCall), Pair("dev_call_ip_1") { onCallDeveloperNumber("09696590864", "Abdus Salam • IP Call 1") }))
                if (devCtrl.ipCall2) add(Triple("IP Call 2", Pair(Icons.Rounded.Call, EmeraldCall), Pair("dev_call_ip_2") { onCallDeveloperNumber("09649230864", "Abdus Salam • IP Call 2") }))
                if (devCtrl.mail) add(Triple("Mail", Pair(Icons.Rounded.Email, GoogleBlue), Pair("dev_mail_official") { openMailTo(context, "info@salam864.shop") }))
                if (devCtrl.gmail) add(Triple("Gmail", Pair(Icons.Rounded.MarkEmailRead, Color(0xFFEA4335)), Pair("dev_mail_gmail") { openMailTo(context, "salam230864@gmail.com") }))
                if (devCtrl.facebook) add(Triple("Facebook", Pair(Icons.Rounded.Facebook, Color(0xFF1877F2)), Pair("dev_social_facebook") { openExternalUrl(context, "https://www.facebook.com/Salam.864") }))
                if (devCtrl.messenger) add(Triple("Messenger", Pair(Icons.Rounded.Forum, Color(0xFF0084FF)), Pair("dev_social_messenger") { openExternalUrl(context, "https://m.me/Salam.864") }))
                if (devCtrl.tgChannel) add(Triple("Telegram Channel", Pair(Icons.Rounded.Campaign, Color(0xFF26A5E4)), Pair("dev_telegram_channel") { openExternalUrl(context, "https://t.me/Darkbd4004") }))
                if (devCtrl.tgId) add(Triple("Telegram ID", Pair(Icons.AutoMirrored.Rounded.Send, Color(0xFF26A5E4)), Pair("dev_telegram_id") { openExternalUrl(context, "https://t.me/Salam230864") }))
            }
        }

        if (devCtrl.aboutEnabled && enabledDevTiles.isNotEmpty()) {
            Spacer(modifier = Modifier.height(20.dp))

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
                        enabledDevTiles.chunked(3).forEach { rowTiles ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowTiles.forEach { (label, iconPair, actionPair) ->
                                    DeveloperActionTile(
                                        icon = iconPair.first,
                                        badgeColor = iconPair.second,
                                        label = label,
                                        testTag = actionPair.first,
                                        modifier = Modifier.weight(1f),
                                        onClick = actionPair.second
                                    )
                                }
                                repeat(3 - rowTiles.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp, bottom = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        if (state.updateAvailable) onUpdateNow() else onCheckForUpdates()
                    }
                    .testTag("settings_version_footer_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (state.updateAvailable) AmberSim2 else EmeraldCall)
                    )
                    Text(
                        text = if (state.updateAvailable && state.updateVersionName.isNotBlank()) {
                            "Salam Caller • Version ${com.example.BuildConfig.VERSION_NAME} (Update v${state.updateVersionName})"
                        } else {
                            "Salam Caller • Version ${com.example.BuildConfig.VERSION_NAME} (Build ${com.example.BuildConfig.VERSION_CODE})"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showVoiceQualityDialog) {
        val detectedBdSim = remember(showVoiceQualityDialog) {
            com.example.SipHdAudioEngine.detectBdCarrierDisplayName(context)
        }
        val detectedNet = remember(showVoiceQualityDialog) {
            com.example.SipHdAudioEngine.getActiveNetworkLabel(context)
        }
        val options = listOf(
            Triple(
                com.example.SipHdAudioEngine.MODE_AUTO,
                "Auto HD Adaptive (Recommended)",
                "Automatically adjusts jitter buffer, echo/noise cancellation & packet-loss concealment for Mobile Data and WiFi."
            ),
            Triple(
                com.example.SipHdAudioEngine.MODE_BD_CARRIER,
                "BD SIM Clear Voice (GP/Robi/Airtel/BL/Teletalk)",
                "PCMA E1 trunk priority, 10s CGNAT keep-alive, tower handover RTP recovery & deep burst smoothing for all Bangladesh SIMs."
            ),
            Triple(
                com.example.SipHdAudioEngine.MODE_MOBILE_STABLE,
                "Ultra-Stable Mobile Data",
                "Extra anti-jitter smoothing for weak 3G/4G/5G signals so voice stays smooth without chopping or cutting out."
            ),
            Triple(
                com.example.SipHdAudioEngine.MODE_WIFI_LOW_LATENCY,
                "Low-Latency WiFi HD",
                "Tightest response delay for fast, stable broadband WiFi networks with full 16 kHz wideband voice DSP."
            ),
            Triple(
                com.example.SipHdAudioEngine.MODE_LOW_DATA,
                "Low-Data Saver Mode (~65% less data)",
                "Clear voice on slow 2G/3G/weak mobile networks using silence suppression (DTX), extra buffer resilience & compact AMR voice notes."
            )
        )
        AlertDialog(
            onDismissRequest = { showVoiceQualityDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.SurroundSound,
                    contentDescription = null,
                    tint = EmeraldCall
                )
            },
            title = { Text("HD Voice & Network Stability") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (detectedBdSim.isNotBlank()) {
                            "Detected SIM: $detectedBdSim • Network: $detectedNet. Changes apply immediately, even mid-call."
                        } else {
                            "Active network: $detectedNet. Changes apply immediately — even during an active SIP call."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (state.noiseCancellationEnabled) {
                            EmeraldCall.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onToggleNoiseCancellation(!state.noiseCancellationEnabled) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NoiseControlOff,
                                contentDescription = null,
                                tint = if (state.noiseCancellationEnabled) EmeraldCall else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Smart Noise Cancellation (HD Clear Voice)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Adaptive fan, traffic & SIM/Wi-Fi line static removal with vocal clarity boost. Works live mid-call.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.noiseCancellationEnabled,
                                onCheckedChange = onToggleNoiseCancellation,
                                modifier = Modifier.testTag("noise_cancellation_switch")
                            )
                        }
                    }
                    options.forEach { (key, title, desc) ->
                        val selected = state.voiceQualityMode == key
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) {
                                EmeraldCall.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    onSelectVoiceQualityMode(key)
                                    showVoiceQualityDialog = false
                                }
                                .testTag("voice_mode_option_$key")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = {
                                        onSelectVoiceQualityMode(key)
                                        showVoiceQualityDialog = false
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVoiceQualityDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showOutboundProxyDialog) {
        var outboundInput by remember(showOutboundProxyDialog, state.sipOutboundProxy) {
            mutableStateOf(state.sipOutboundProxy)
        }
        var regularInput by remember(showOutboundProxyDialog, state.sipRegularProxy) {
            mutableStateOf(state.sipRegularProxy)
        }
        var ipv6SdpEnabled by remember(showOutboundProxyDialog, state.sipUseIpv6Sdp) {
            mutableStateOf(state.sipUseIpv6Sdp)
        }
        AlertDialog(
            onDismissRequest = { showOutboundProxyDialog = false },
            modifier = Modifier.testTag("outbound_proxy_dialog"),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.AltRoute,
                    contentDescription = null,
                    tint = GoogleBlue
                )
            },
            title = { Text("Outbound Proxy") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Optionally set to a proxy that performs some traffic manipulation e.g. TLS to UDP translation. This proxy is usually not related to the SIP provider. If regular proxy is specified as well, the SIP traffic will be routed to the proxy on the second hop",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = outboundInput,
                        onValueChange = { outboundInput = it },
                        label = { Text("Outbound Proxy (host:port)") },
                        placeholder = { Text("e.g. proxy.salam864.shop:5060") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("outbound_proxy_input")
                    )
                    OutlinedTextField(
                        value = regularInput,
                        onValueChange = { regularInput = it },
                        label = { Text("Regular Proxy — 2nd hop (optional)") },
                        placeholder = { Text("e.g. hop2.provider.net:5060") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("regular_proxy_input")
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { ipv6SdpEnabled = !ipv6SdpEnabled }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Use IPv6 address in SDP when available",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp)
                            )
                            Switch(
                                checked = ipv6SdpEnabled,
                                onCheckedChange = { ipv6SdpEnabled = it },
                                modifier = Modifier.testTag("use_ipv6_sdp_switch")
                            )
                        }
                    }
                    if (outboundInput.isNotBlank() || regularInput.isNotBlank() || ipv6SdpEnabled) {
                        TextButton(
                            onClick = {
                                outboundInput = ""
                                regularInput = ""
                                ipv6SdpEnabled = false
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("clear_outbound_proxy_button")
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear & Reset to Direct")
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showOutboundProxyDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveSipProxySettings(outboundInput.trim(), regularInput.trim(), ipv6SdpEnabled)
                        showOutboundProxyDialog = false
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("save_outbound_proxy_button")
                ) {
                    Text("Save & Apply")
                }
            }
        )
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

    if (showDiagnosticsDialog) {
        AlertDialog(
            onDismissRequest = { showDiagnosticsDialog = false },
            title = { Text("VoIP & Network Diagnostics") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• SIP Account: ${state.sipUsername.ifBlank { "Not Registered" }}")
                    Text("• Server Status: ${if (state.networkOnline) "Online & Reachable" else "Offline / Checking"}")
                    Text("• Network: ${state.networkInfo.ifBlank { "Checking network..." }}")
                    Text("• Active SIP Calls: ${state.activeCallNumber.ifBlank { "None active" }}")
                    Text("• Total Connected Calls: ${state.totalConnectedCalls}")
                    Text("• Total Failed Calls: ${state.totalFailedCalls}")
                }
            },
            confirmButton = {
                TextButton(onClick = { showDiagnosticsDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showBalanceTransferDialog) {
        var recipientInput by remember { mutableStateOf("") }
        var amountInput by remember { mutableStateOf("") }
        var noteInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBalanceTransferDialog = false },
            title = { Text("SIP Balance Transfer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (state.balanceText.isNotBlank()) {
                        Text(
                            text = "Available Balance: ${state.balanceText} ${state.balanceCurrency}".trim(),
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldCall
                        )
                    }
                    OutlinedTextField(
                        value = recipientInput,
                        onValueChange = { recipientInput = it },
                        label = { Text("Recipient SIP Username / ID") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transfer_recipient_input")
                    )
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("Transfer Amount (${state.balanceCurrency.ifBlank { "Credit" }})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transfer_amount_input")
                    )
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("Reference / Note (Optional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transfer_note_input")
                    )
                    OutlinedButton(
                        onClick = {
                            showBalanceTransferDialog = false
                            onOpenTxHistory()
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("transfer_view_history_button")
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("View Transfer History")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onTransferSipBalance(recipientInput, amountInput, noteInput)
                        showBalanceTransferDialog = false
                    },
                    modifier = Modifier.testTag("confirm_balance_transfer_button")
                ) {
                    Text("Transfer Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBalanceTransferDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showInstallGuideDialog) {
        AlertDialog(
            onDismissRequest = { showInstallGuideDialog = false },
            title = { Text("Safe APK Installation Guide") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("If Android or Play Protect shows a \"Harmful app / Unknown source\" warning when opening the downloaded Salam Caller APK:")
                    Text("1. Tap 'More details' or 'Install anyway' on the warning popup.")
                    Text("2. Select 'Install anyway' to proceed.")
                    Text("This warning appears for all apps downloaded outside the Google Play Store and is 100% safe.")
                }
            },
            confirmButton = {
                TextButton(onClick = { showInstallGuideDialog = false }) {
                    Text("Got It")
                }
            }
        )
    }

    if (showSipAccountSheet) {
        SipConfigBottomSheet(
            state = state,
            onDismiss = { showSipAccountSheet = false },
            onSave = { srv, usr, pw, port, tr, name, balUrl, balToken, acctId ->
                onSaveSipAccount(srv, usr, pw, port, tr, name, balUrl, balToken, acctId)
                showSipAccountSheet = false
            },
            onSwitch = { acctId ->
                onSwitchSipAccount(acctId)
                showSipAccountSheet = false
            },
            onToggleActive = onToggleSipAccountActive,
            onDelete = onDeleteSipAccount,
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
            driveFolderLinked = state.driveBackupFolderLinked,
            onPlay = onPlayRecording,
            onUploadDrive = onBackupRecordingToDrive,
            onSaveViaPicker = onSaveRecordingViaDrivePicker,
            onBackupAllDrive = onBackupAllRecordingsToDrive,
            onPickDriveFolder = onPickDriveFolder,
            onExport = onExportRecording,
            onDelete = onDeleteRecording,
            onDismiss = { showRecordingsSheet = false }
        )
    }

    if (showSipProfileSheet) {
        SipProfileSheet(
            state = state,
            onCopyUri = { uri ->
                try {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("SIP URI", uri))
                    onShowStatusMessage("Copied SIP URI to clipboard")
                } catch (_: Exception) {}
            },
            onRefreshBalance = onRefreshBalance,
            onOpenSipEditor = {
                showSipProfileSheet = false
                showSipAccountSheet = true
            },
            onSwitchAccount = { acctId ->
                onSwitchSipAccount(acctId)
            },
            onDismiss = { showSipProfileSheet = false }
        )
    }

    if (showBalanceRechargeDialog) {
        SipRechargeSheet(
            state = state,
            onRefreshBalance = onRefreshBalance,
            onOpenExternalPortal = onOpenDynamicUrl,
            onSubmitVoucherPin = onSubmitSipVoucher,
            onClearResult = onClearSipRechargeResult,
            onOpenHistory = {
                showBalanceRechargeDialog = false
                onOpenTxHistory()
            },
            onDismiss = { showBalanceRechargeDialog = false }
        )
    }

    if (showLiveChatSheet) {
        LiveChatAdminSheet(
            state = state,
            onStartPolling = onStartChatPolling,
            onStopPolling = onStopChatPolling,
            onRefreshChat = onRefreshLiveChat,
            onClearChatError = onClearLiveChatError,
            onSendMessage = onSendLiveChat,
            onOpenAttachment = onOpenDynamicUrl,
            onDismiss = { showLiveChatSheet = false }
        )
    }

    if (showBalanceApiDialog) {
        BalanceApiTesterDialog(
            state = state,
            onTestApi = onTestBalanceApi,
            onSaveApi = onSaveBalanceApi,
            onSavePersonalKey = onSavePersonalApiKey,
            onDismiss = { showBalanceApiDialog = false }
        )
    }

    if (showBlacklistSheet) {
        BlacklistSheet(
            blacklist = state.blacklist,
            onAdd = onAddBlacklist,
            onToggle = onToggleBlacklist,
            onRemove = onRemoveBlacklist,
            onDismiss = { showBlacklistSheet = false }
        )
    }

    if (showCallForwardingDialog) {
        CallForwardingDialog(
            enabled = state.callForwardingEnabled,
            mode = state.callForwardingMode,
            target = state.callForwardingTarget,
            channel = state.callForwardingChannel,
            sim1Title = sim1.displayTitle,
            sim2Title = sim2.displayTitle,
            onSave = onSaveCallForwarding,
            onDismiss = { showCallForwardingDialog = false }
        )
    }

    if (showStatementSheet) {
        AccountStatementSheet(
            entries = state.accountStatement,
            onClear = onClearStatement,
            onDismiss = { showStatementSheet = false }
        )
    }

    noticeDialogData?.let { (title, body, isMaint) ->
        DynamicToolNoticeDialog(
            title = title,
            body = body,
            isMaintenance = isMaint,
            onDismiss = { noticeDialogData = null }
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
    isMaintenance: Boolean = false,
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
                if (isMaintenance) {
                    StatusPill(text = "Maint", color = AmberSim2)
                } else {
                    Switch(checked = checked, onCheckedChange = onCheckedChange)
                }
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
    modifier: Modifier = Modifier,
    isMaintenance: Boolean = false
) {
    val accent = when {
        isMaintenance -> AmberSim2
        granted -> EmeraldCall
        else -> AmberSim2
    }
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 98.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = isMaintenance || !granted, onClick = onGrant),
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
                text = when {
                    isMaintenance -> "Maint"
                    granted -> "Allowed"
                    else -> "Allow"
                },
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
    onSave: (String, String, String, String, String, String, String, String, String) -> Unit,
    onSwitch: (String) -> Unit,
    onToggleActive: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onLogout: () -> Unit
) {
    var editingAccountId by remember(state.activeSipAccountId) { mutableStateOf(state.activeSipAccountId) }
    var server by remember(state.sipServer) { mutableStateOf(state.sipServer) }
    var username by remember(state.sipUsername) { mutableStateOf(state.sipUsername) }
    var password by remember(state.sipPassword) { mutableStateOf(state.sipPassword) }
    var port by remember(state.sipPort) { mutableStateOf(state.sipPort.ifBlank { "5060" }) }
    var transport by remember(state.sipTransport) { mutableStateOf(state.sipTransport.ifBlank { "UDP" }) }
    var accountName by remember(state.sipAccountName) { mutableStateOf(state.sipAccountName) }
    var balanceUrl by remember(state.balanceApiUrl, state.activeSipAccountId) {
        mutableStateOf(state.balanceApiUrl)
    }
    var balanceToken by remember(state.balanceApiToken, state.activeSipAccountId) {
        mutableStateOf(state.balanceApiToken)
    }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("SIP Accounts & Balance API", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Add multiple SIP accounts, switch quickly, or edit saved accounts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = {
                        editingAccountId = ""
                        server = ""
                        username = ""
                        password = ""
                        port = "5060"
                        transport = "UDP"
                        accountName = ""
                        balanceUrl = ""
                        balanceToken = ""
                    },
                    shape = CircleShape,
                    modifier = Modifier.testTag("add_new_sip_account_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add New")
                }
            }

            if (state.sipAccounts.isNotEmpty()) {
                Text(
                    text = "SAVED SIP ACCOUNTS (${state.sipAccounts.size})",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.sipAccounts.forEach { entry ->
                        val isEditing = editingAccountId == entry.id
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (entry.isActive || isEditing) {
                                        Modifier.border(
                                            1.5.dp,
                                            if (entry.isActive) EmeraldCall else MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(16.dp)
                                        )
                                    } else Modifier
                                )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = entry.displayName.ifBlank { entry.username },
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            StatusPill(
                                                text = if (entry.isActive) "Active" else "Inactive",
                                                color = if (entry.isActive) EmeraldCall else AmberSim2
                                            )
                                        }
                                        Text(
                                            text = "${entry.username}@${entry.domain}:${entry.port} (${entry.transport})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (entry.balance.isNotBlank()) {
                                            Text(
                                                text = "Balance: ${entry.balance} ${entry.currency}".trim(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldCall
                                            )
                                        }
                                        if (entry.balanceApiUrl.isNotBlank()) {
                                            Text(
                                                text = "Custom Balance API linked",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = entry.isActive,
                                        onCheckedChange = { checked -> onToggleActive(entry.id, checked) },
                                        modifier = Modifier.testTag("sip_account_switch_${entry.id}")
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = {
                                            editingAccountId = entry.id
                                            server = entry.domain
                                            username = entry.username
                                            password = entry.password
                                            port = entry.port.toString()
                                            transport = entry.transport.ifBlank { "UDP" }
                                            accountName = entry.displayName
                                            balanceUrl = entry.balanceApiUrl
                                            balanceToken = entry.balanceApiToken
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "Edit SIP account",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Edit", style = MaterialTheme.typography.labelMedium)
                                    }
                                    TextButton(
                                        onClick = { onDelete(entry.id) },
                                        colors = ButtonDefaults.textButtonColors(contentColor = CrimsonAlert),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete SIP account",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Delete", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                )
            }

            Text(
                text = if (editingAccountId.isNotBlank()) "Edit Selected SIP Account" else "Add New SIP Account",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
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
                label = { Text("Custom Balance API (Optional)") },
                placeholder = { Text("https://example.com/api/balance?user={user}&pass={pass}") },
                supportingText = {
                    Text("Optional: Leave blank for auto balance. If your account doesn't show balance, paste its API URL here and tap Save.")
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                trailingIcon = {
                    if (balanceUrl.isNotEmpty()) {
                        IconButton(onClick = { balanceUrl = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear custom balance API URL")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_balance_api_input")
            )
            OutlinedTextField(
                value = balanceToken,
                onValueChange = { balanceToken = it },
                label = { Text("Custom Bearer Token (Optional)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                trailingIcon = {
                    if (balanceToken.isNotEmpty()) {
                        IconButton(onClick = { balanceToken = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear custom bearer token")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_balance_token_input")
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        onSave(
                            server, username, password, port, transport,
                            accountName, balanceUrl, balanceToken, editingAccountId
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_sip_button"),
                    shape = CircleShape
                ) {
                    Text(if (editingAccountId.isNotBlank()) "Save & Activate" else "Add & Register")
                }
                if (state.sipUsername.isNotBlank()) {
                    OutlinedButton(
                        onClick = onLogout,
                        modifier = Modifier.height(50.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert)
                    ) {
                        Text("Pause SIP")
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
    driveFolderLinked: Boolean,
    onPlay: (RecordingEntry) -> Unit,
    onUploadDrive: (RecordingEntry) -> Unit,
    onSaveViaPicker: (RecordingEntry) -> Unit,
    onBackupAllDrive: () -> Unit,
    onPickDriveFolder: () -> Unit,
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = onPickDriveFolder) {
                        Icon(
                            Icons.Rounded.CreateNewFolder,
                            contentDescription = "Choose Google Drive folder",
                            tint = if (driveFolderLinked) EmeraldCall else GoogleBlue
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
                            Text(
                                if (isBackingUpAll) "Syncing..."
                                else if (googleSignedIn || driveFolderLinked) "Drive Sync"
                                else "Connect Drive"
                            )
                        }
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
