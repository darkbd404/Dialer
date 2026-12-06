package com.example

import android.app.Activity
import android.app.Application
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import com.example.ui.screens.BalanceTransactionItem
import com.example.ui.screens.CallTariffItem
import com.example.ui.screens.CallTariffMatcher
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CallHistoryRecord(
    val channel: String,
    val direction: String,
    val number: String,
    val contactName: String,
    val timestamp: Long,
    val durationSec: Long,
    val connected: Boolean
)

data class ChatMessageRecord(
    val id: String,
    val peerNumber: String,
    val peerName: String,
    val channel: String,
    val channelLabel: String,
    val direction: String,
    val body: String,
    val timestamp: Long,
    val status: String
)

data class RecordingEntry(
    val file: File,
    val displayName: String,
    val sizeKb: Long,
    val modifiedAt: Long
)

data class SimDisplayInfo(
    val slotIndex: Int,
    val label: String,
    val customName: String,
    val carrier: String,
    val phoneNumber: String,
    val hasHandle: Boolean
) {
    val displayTitle: String get() = customName.ifBlank { label }
    val displaySubtitle: String
        get() = when {
            phoneNumber.isNotBlank() && carrier != "Ready" -> "$carrier • $phoneNumber"
            phoneNumber.isNotBlank() -> phoneNumber
            else -> carrier
        }
}

data class SipAccountEntry(
    val id: String,
    val domain: String,
    val username: String,
    val password: String,
    val port: Int,
    val transport: String,
    val displayName: String,
    val balanceApiUrl: String,
    val balanceApiToken: String,
    val balance: String,
    val currency: String,
    val isActive: Boolean
)

data class DevAboutControls(
    val aboutEnabled: Boolean = true,
    val mobileCall: Boolean = true,
    val ipCall1: Boolean = true,
    val ipCall2: Boolean = true,
    val mail: Boolean = true,
    val gmail: Boolean = true,
    val facebook: Boolean = true,
    val messenger: Boolean = true,
    val tgChannel: Boolean = true,
    val tgId: Boolean = true
)

data class BlacklistEntry(
    val number: String,
    val label: String,
    val enabled: Boolean,
    val createdAt: Long
)

data class AccountStatementEntry(
    val id: String,
    val type: String,
    val title: String,
    val amount: String,
    val currency: String,
    val peer: String,
    val status: String,
    val note: String,
    val sipAccount: String,
    val timestamp: Long
)

data class RemoteFeatureControl(
    val enabled: Boolean = true,
    val maintenance: Boolean = false,
    val customTitle: String = "",
    val customSubtitle: String = "",
    val maintenanceMessage: String = ""
)

data class DynamicAppItem(
    val id: Int,
    val title: String,
    val subtitle: String,
    val iconName: String,
    val colorHex: String,
    val actionType: String,
    val actionValue: String,
    val maintenanceMessage: String,
    val enabled: Boolean,
    val inMaintenance: Boolean
)

data class LiveChatMessage(
    val id: Int,
    val deviceId: String,
    val senderRole: String,
    val senderLabel: String,
    val messageText: String,
    val fileName: String,
    val fileMime: String,
    val fileSize: Long,
    val hasFile: Boolean,
    val fileUrl: String,
    val createdAt: Long
)

data class NotificationInboxEntry(
    val id: Int,
    val title: String,
    val message: String,
    val actionUrl: String,
    val isActive: Boolean,
    val createdAt: Long,
    val isUnread: Boolean,
    val imageUrl: String = ""
)

enum class CallScreenMode {
    NONE,
    INCOMING_SIP,
    ACTIVE_SIP
}

data class DialerUiState(
    val selectedTab: Int = 2, // 0: Recents, 1: Contacts, 2: Dial Pad, 3: Messages, 4: Settings
    val dialedNumber: String = "",
    val dialedSelectionStart: Int = 0,
    val dialedSelectionEnd: Int = 0,
    val contactSuggestions: List<IPDialContactReader.ContactItem> = emptyList(),
    val contacts: List<IPDialContactReader.ContactItem> = emptyList(),
    val contactsQuery: String = "",
    val history: List<CallHistoryRecord> = emptyList(),
    val historyFilter: String = "ALL",
    val messages: List<ChatMessageRecord> = emptyList(),
    val activeMessagePeer: String? = null,
    val messageChannel: String = IPDialFeatureStore.CHANNEL_SIM1,
    val isSendingMessage: Boolean = false,
    val recordings: List<RecordingEntry> = emptyList(),
    val playingRecordingPath: String? = null,

    // SIM & Routing
    val simSlots: List<SimDisplayInfo> = listOf(
        SimDisplayInfo(0, "SIM 1", "", "Ready", "", false),
        SimDisplayInfo(1, "SIM 2", "", "Ready", "", false)
    ),
    val defaultChannel: String = IPDialFeatureStore.CHANNEL_ASK,
    val rememberedChannelForInput: String = "",
    val pendingDialTarget: String? = null,
    val pendingDialLabel: String? = null,
    val showChannelPicker: Boolean = false,

    // SIP Account & Balance
    val sipUsername: String = "",
    val sipPassword: String = "",
    val sipServer: String = "",
    val sipPort: String = "5060",
    val sipTransport: String = "UDP",
    val sipAccountName: String = "",
    val activeSipAccountId: String = "",
    val sipAccounts: List<SipAccountEntry> = emptyList(),
    val sipRegistered: Boolean = false,
    val sipStatusText: String = "Offline",
    val isSipConnecting: Boolean = false,
    val balanceApiUrl: String = "",
    val balanceApiToken: String = "",
    val balanceText: String = "",
    val balanceCurrency: String = "",
    val balanceLastSyncTime: Long = 0L,
    val isBalanceSyncing: Boolean = false,
    val balanceError: String? = null,
    val networkOnline: Boolean = true,
    val networkInfo: String = "",

    // Active Call
    val callScreenMode: CallScreenMode = CallScreenMode.NONE,
    val activeCallNumber: String = "",
    val activeCallName: String = "",
    val activeCallStatus: String = "",
    val activeCallDurationSec: Long = 0L,
    val isCallConnected: Boolean = false,
    val isMuted: Boolean = false,
    val isSpeaker: Boolean = false,
    val isOnHold: Boolean = false,
    val isRecordingActive: Boolean = false,
    val showInCallKeypad: Boolean = false,
    val isBluetoothAvailable: Boolean = false,
    val isBluetoothActive: Boolean = false,
    val bluetoothDeviceName: String = "",
    val voiceQualityMode: String = SipHdAudioEngine.MODE_AUTO,
    val callCodecLabel: String = "HD Voice",
    val callNetworkLabel: String = "",
    val callJitterMs: Int = 0,
    val callLossPercent: Int = 0,
    val callBufferMs: Int = 60,
    val callQualityLabel: String = "HD Clear",
    val callQualityBars: Int = 4,

    // Google Drive Backup (Optional)
    val googleSignedIn: Boolean = false,
    val googleEmail: String = "",
    val googleName: String = "",
    val driveBackupFolderLinked: Boolean = false,
    val isBackingUpToDrive: Boolean = false,
    val uploadingRecordingPath: String? = null,
    val pendingDriveAuthIntent: PendingIntent? = null,
    val pendingDriveSignInIntent: Intent? = null,
    val pendingDriveAccountChooserIntent: Intent? = null,
    val pendingDriveFolderPickerRequest: Boolean = false,
    val showDriveManualLinkDialog: Boolean = false,

    // Settings & Permissions
    val autoRecordEnabled: Boolean = false,
    val recordingToneEnabled: Boolean = false,
    val dialpadTonesEnabled: Boolean = true,
    val backgroundServiceEnabled: Boolean = true,
    val telegramReportEnabled: Boolean = true,
    val telegramSyncedSummary: String = "",
    val themePreference: String = "System",
    val isDefaultDialer: Boolean = false,
    val isIgnoringBatteryOpt: Boolean = false,
    val hasPhonePermission: Boolean = false,
    val hasCallLogPermission: Boolean = false,
    val hasContactsPermission: Boolean = false,
    val hasWriteContactsPermission: Boolean = false,
    val hasSmsPermission: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val hasNotificationPermission: Boolean = false,
    val totalConnectedCalls: Int = 0,
    val totalFailedCalls: Int = 0,

    // Remote Maintenance, Feature Flags & App Update Control
    val maintenanceActive: Boolean = false,
    val maintenanceBlocking: Boolean = false,
    val maintenanceTitle: String = "",
    val maintenanceMessage: String = "",
    val maintenanceEta: String = "",
    val maintenanceUntilTs: Long = 0L,
    val maintenanceImageUrl: String = "",
    val maintenanceDialogDismissed: Boolean = false,
    val maintenanceBannerDismissed: Boolean = false,
    val remoteSipEnabled: Boolean = true,
    val remoteSimEnabled: Boolean = true,
    val remoteMessagingEnabled: Boolean = true,
    val devAboutControls: DevAboutControls = DevAboutControls(),
    val deviceBlocked: Boolean = false,
    val deviceBlockedReason: String = "",
    val updateAvailable: Boolean = false,
    val updateForce: Boolean = false,
    val updateVersionName: String = "",
    val updateTitle: String = "",
    val updateMessage: String = "",
    val updateDownloadUrl: String = "",
    val updateImageUrl: String = "",
    val updateUntilTs: Long = 0L,
    val updateDialogDismissed: Boolean = false,
    val updateBannerDismissed: Boolean = false,
    val isDownloadingUpdate: Boolean = false,
    val updateDownloadProgress: Float = 0f,
    val updateDownloadStatus: String = "",
    val updateDownloadError: String = "",
    val hasPendingUpdateApk: Boolean = false,
    val isCheckingRemoteStatus: Boolean = false,
    val adminNotifActive: Boolean = false,
    val adminNotifId: Int = 0,
    val adminNotifTitle: String = "",
    val adminNotifMessage: String = "",
    val adminNotifUrl: String = "",
    val adminNotifImageUrl: String = "",
    val adminNotifDismissed: Boolean = false,
    val notificationsHistory: List<NotificationInboxEntry> = emptyList(),
    val unreadInboxCount: Int = 0,
    val showNotificationInboxSheet: Boolean = false,
    val showExplicitUpdateDialog: Boolean = false,

    // Advanced SIP Tools & Admin Dynamic Controls
    val blacklist: List<BlacklistEntry> = emptyList(),
    val callForwardingEnabled: Boolean = false,
    val callForwardingMode: String = "always",
    val callForwardingTarget: String = "",
    val callForwardingChannel: String = IPDialFeatureStore.CHANNEL_SIP,
    val accountStatement: List<AccountStatementEntry> = emptyList(),
    val balanceApiTestResult: String = "",
    val isTestingBalanceApi: Boolean = false,
    val featureControls: Map<String, RemoteFeatureControl> = emptyMap(),
    val dynamicItems: List<DynamicAppItem> = emptyList(),
    val balanceApiTemplate: String = IPDialToolsStore.DEFAULT_BALANCE_API_TEMPLATE,
    val sipApiEnabled: Boolean = true,
    val sipApiAccessMode: String = "private_key",
    val sipApiAppKey: String = "",
    val userPersonalApiKey: String = "",
    val balanceHistory: List<BalanceTransactionItem> = emptyList(),
    val balanceHistoryTotalRecharged: Double = 0.0,
    val balanceHistoryTotalTransferred: Double = 0.0,
    val isLoadingBalanceHistory: Boolean = false,
    val showTxHistorySheet: Boolean = false,
    val callTariffs: List<CallTariffItem> = emptyList(),
    val showCallTariffSheet: Boolean = false,
    val tariffSheetInitialQuery: String = "",
    val sipRechargeUrl: String = "https://sip.amarip.net/#recharge",
    val isSipRecharging: Boolean = false,
    val sipRechargeResultMessage: String = "",
    val chatMessages: List<LiveChatMessage> = emptyList(),
    val chatUnreadCount: Int = 0,
    val isChatLoading: Boolean = false,
    val isChatSending: Boolean = false,
    val chatErrorMessage: String = "",
    val openLiveChatRequested: Boolean = false,

    // Sound & Ringtone Customization
    val soundPresets: List<SoundPresetItem> = IPDialSoundManager.defaultBuiltInPresets,
    val ringtoneControls: RingtoneControlState = RingtoneControlState(),
    val selectedRingtone: SelectedSoundConfig = SelectedSoundConfig(),
    val selectedNotification: SelectedSoundConfig = SelectedSoundConfig(),
    val soundPreviewKey: String = "",
    val showSoundSettingsSheet: Boolean = false,

    // SIP In-Call Conference & Group Call
    val isGroupCallActive: Boolean = false,
    val groupCallParticipants: List<String> = emptyList(),
    val showAddParticipantDialog: Boolean = false,

    val statusBannerMessage: String? = null
)

fun DialerUiState.isFeatureEnabled(key: String): Boolean = featureControls[key]?.enabled ?: true
fun DialerUiState.isFeatureMaint(key: String): Boolean = featureControls[key]?.maintenance ?: false
fun DialerUiState.featureTitle(key: String, fallback: String): String =
    featureControls[key]?.customTitle?.takeIf { it.isNotBlank() } ?: fallback
fun DialerUiState.featureSubtitle(key: String, fallback: String): String =
    featureControls[key]?.customSubtitle?.takeIf { it.isNotBlank() } ?: fallback
fun DialerUiState.featureMaintenanceMessage(key: String, fallbackTitle: String): String =
    featureControls[key]?.maintenanceMessage?.takeIf { it.isNotBlank() }
        ?: "$fallbackTitle is temporarily under maintenance. Please try again shortly."

class DialerViewModel(application: Application) : AndroidViewModel(application) {

    private val ctx: Context get() = getApplication<Application>().applicationContext
    private val _uiState = MutableStateFlow(DialerUiState())
    val uiState: StateFlow<DialerUiState> = _uiState.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var callTimerJob: Job? = null
    private var balancePollJob: Job? = null
    private var chatPollJob: Job? = null
    private var sipP2pPollJob: Job? = null
    private var callStartedAtMs: Long = 0L
    private var activeCallDirection: String = "Outgoing"
    private var activeCallLogged: Boolean = false
    private var lastRemoteCheckAtMs: Long = 0L
    private var pendingDriveActionAfterAuth: (() -> Unit)? = null

    private var ringtone: Ringtone? = null
    private var mediaPlayer: MediaPlayer? = null
    private var toneGenerator: ToneGenerator? = null
    private val audioManager: AudioManager? =
        ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var audioDeviceCallback: Any? = null
    private var scoStateReceiver: BroadcastReceiver? = null

    private val appMediaManager = SipAppMediaManager(ctx)
    val appMediaState: StateFlow<AppMediaState> = appMediaManager.state
    private var mediaInvitePollJob: Job? = null
    private var pendingScreenShareTarget: Pair<String, String>? = null

    init {
        loadAllState()
        registerAudioRoutingCallbacks()
        attachSipListener()
        IPDialRemoteConfigManager.setSipP2pListener { count ->
            mainHandler.post {
                refreshMessages()
                if (count > 0) {
                    showStatusMessage(
                        if (count == 1) "New free SIP P2P message received"
                        else "$count new free SIP P2P messages received"
                    )
                }
            }
        }
        IPDialRemoteConfigManager.setLiveChatUnreadListener { unreadCount, _, preview ->
            mainHandler.post {
                val prev = _uiState.value.chatUnreadCount
                _uiState.update { it.copy(chatUnreadCount = unreadCount) }
                if (unreadCount > prev && !IPDialRemoteConfigManager.isLiveChatVisible) {
                    val msg = if (preview.isNotBlank()) "Admin reply: $preview" else "New reply from Admin in Live Chat"
                    showStatusMessage(msg)
                }
            }
        }
        IPDialCore.start(ctx)
        if (IPDialFeatureStore.isBackgroundEnabled(ctx)) {
            IPDialBackgroundService.start(ctx)
        }
        _uiState.update { it.copy(voiceQualityMode = IPDialToolsStore.getVoiceQualityMode(ctx)) }
        setupAppMediaManager()
        autoLoginIfSaved()
        startBalancePolling()
        startMediaInvitePolling()
        IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, true, false, "", "")
        checkRemoteStatus(silent = true)
    }

    private fun setupAppMediaManager() {
        appMediaManager.setCallbacks(
            onIncomingInvite = { invite ->
                mainHandler.post {
                    val label = if (invite.mode.equals("screen", ignoreCase = true)) {
                        "Incoming Screen Share"
                    } else {
                        "Incoming SIP Video Call"
                    }
                    try {
                        IPDialCallNotificationManager.showIncomingMessageNotification(
                            ctx,
                            invite.callerDisplay.ifBlank { invite.callerSip },
                            invite.callerSip,
                            "$label — tap to open Salam Caller"
                        )
                    } catch (_: Exception) {}
                }
            },
            onSessionEnded = { reason ->
                mainHandler.post {
                    if (reason.isNotBlank()) showStatusMessage(reason)
                }
            }
        )
    }

    private fun startMediaInvitePolling() {
        mediaInvitePollJob?.cancel()
        mediaInvitePollJob = viewModelScope.launch {
            delay(3500L)
            while (true) {
                try {
                    val st = _uiState.value
                    if (st.networkOnline && !appMediaState.value.active && st.sipUsername.isNotBlank()) {
                        appMediaManager.pollIncomingInviteAsync(st.sipUsername, st.sipServer)
                    }
                } catch (_: Exception) {}
                delay(5000L)
            }
        }
    }

    private fun registerAudioRoutingCallbacks() {
        syncBluetoothUiState(autoRouteIfInCall = false)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && audioManager != null) {
                val cb = object : AudioDeviceCallback() {
                    override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                        mainHandler.post { syncBluetoothUiState(autoRouteIfInCall = true) }
                    }

                    override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                        mainHandler.post { syncBluetoothUiState(autoRouteIfInCall = true) }
                    }
                }
                audioManager.registerAudioDeviceCallback(cb, mainHandler)
                audioDeviceCallback = cb
            }
        } catch (_: Exception) {}

        try {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    mainHandler.post { syncBluetoothUiState(autoRouteIfInCall = false) }
                }
            }
            val filter = IntentFilter().apply {
                addAction(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED)
                addAction("android.bluetooth.headset.profile.action.CONNECTION_STATE_CHANGED")
            }
            ContextCompat.registerReceiver(ctx, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
            scoStateReceiver = receiver
        } catch (_: Exception) {}
    }

    private fun syncBluetoothUiState(autoRouteIfInCall: Boolean) {
        val btAvailable = IPDialCore.isBluetoothHeadsetConnected(ctx)
        val btName = if (btAvailable) IPDialCore.getConnectedBluetoothName(ctx) else ""
        val snap = _uiState.value
        val inCall = snap.callScreenMode != CallScreenMode.NONE
        var btActive = snap.isBluetoothActive && btAvailable
        if (autoRouteIfInCall && inCall) {
            if (btAvailable && !snap.isSpeaker) {
                btActive = IPDialCore.applyCallAudioRoute(ctx, IPDialCore.AUDIO_ROUTE_BLUETOOTH)
            } else if (!btAvailable && snap.isBluetoothActive) {
                btActive = false
                if (!snap.isSpeaker) {
                    IPDialCore.applyCallAudioRoute(ctx, IPDialCore.AUDIO_ROUTE_EARPIECE)
                }
            }
        }
        _uiState.update {
            it.copy(
                isBluetoothAvailable = btAvailable,
                bluetoothDeviceName = btName,
                isBluetoothActive = btActive
            )
        }
    }

    fun loadAllState() {
        val u = IPDialFeatureStore.getSipUser(ctx)
        val pw = IPDialFeatureStore.getSipPass(ctx)
        val srv = IPDialFeatureStore.getSipServer(ctx)
        val port = IPDialFeatureStore.getSipPort(ctx)
        val tr = IPDialFeatureStore.getSipTransport(ctx)
        val name = IPDialFeatureStore.getAccountName(ctx)
        val engine = IPDialCore.sip(ctx)

        val sipList = readSipAccountsList()
        val activeSipId = IPDialFeatureStore.getActiveSipAccountId(ctx)

        _uiState.update { state ->
            state.copy(
                sipUsername = u,
                sipPassword = pw,
                sipServer = srv,
                sipPort = port.toString(),
                sipTransport = tr,
                sipAccountName = name,
                activeSipAccountId = activeSipId,
                sipAccounts = sipList,
                sipRegistered = engine.isRegistered(),
                sipStatusText = if (engine.isRegistered()) "Online" else if (u.isNotEmpty()) "Offline" else "Not Configured",
                balanceApiUrl = IPDialFeatureStore.getBalanceApi(ctx),
                balanceApiToken = IPDialFeatureStore.getBalanceToken(ctx),
                balanceText = IPDialFeatureStore.getBalance(ctx),
                balanceCurrency = IPDialFeatureStore.getBalanceCurrency(ctx),
                balanceLastSyncTime = IPDialFeatureStore.getLastBalanceTime(ctx),
                defaultChannel = IPDialFeatureStore.getDefaultChannel(ctx),
                autoRecordEnabled = IPDialFeatureStore.isAutoRecord(ctx),
                recordingToneEnabled = IPDialFeatureStore.isRecordingToneEnabled(ctx),
                dialpadTonesEnabled = IPDialFeatureStore.isDialpadToneEnabled(ctx),
                telegramReportEnabled = IPDialFeatureStore.isTelegramReportEnabled(ctx),
                telegramSyncedSummary = IPDialTelegramReporter.getMaskedSummary(ctx),
                googleSignedIn = IPDialFeatureStore.isGoogleSignedIn(ctx),
                googleEmail = IPDialFeatureStore.getGoogleEmail(ctx),
                googleName = IPDialFeatureStore.getGoogleName(ctx),
                driveBackupFolderLinked = IPDialFeatureStore.getDriveTreeUri(ctx).isNotBlank(),
                backgroundServiceEnabled = IPDialFeatureStore.isBackgroundEnabled(ctx),
                themePreference = IPDialFeatureStore.getTheme(ctx),
                networkOnline = isNetworkAvailable(),
                networkInfo = IPDialRemoteConfigManager.resolveDetailedNetworkInfo(ctx),
                remoteSipEnabled = IPDialFeatureStore.isRemoteSipEnabled(ctx),
                remoteSimEnabled = IPDialFeatureStore.isRemoteSimEnabled(ctx),
                remoteMessagingEnabled = IPDialFeatureStore.isRemoteMessagingEnabled(ctx),
                devAboutControls = readDevAboutControls(),
                deviceBlocked = IPDialFeatureStore.isDeviceBlocked(ctx),
                deviceBlockedReason = IPDialFeatureStore.getDeviceBlockedReason(ctx),
                totalConnectedCalls = IPDialFeatureStore.getTotalConnectedCalls(ctx),
                totalFailedCalls = IPDialFeatureStore.getTotalFailedCalls(ctx),
                blacklist = readBlacklistEntries(),
                callForwardingEnabled = IPDialToolsStore.isCallForwardingEnabled(ctx),
                callForwardingMode = IPDialToolsStore.getCallForwardingMode(ctx),
                callForwardingTarget = IPDialToolsStore.getCallForwardingTarget(ctx),
                callForwardingChannel = IPDialToolsStore.getCallForwardingChannel(ctx),
                accountStatement = readStatementEntries(),
                featureControls = readFeatureControlsMap(),
                dynamicItems = readDynamicItemsList(),
                balanceApiTemplate = IPDialToolsStore.getRemoteBalanceApiTemplate(ctx),
                sipApiEnabled = IPDialToolsStore.isRemoteSipApiEnabled(ctx),
                sipApiAccessMode = IPDialToolsStore.getRemoteSipApiAccessMode(ctx),
                sipApiAppKey = IPDialToolsStore.getRemoteSipApiAppKey(ctx),
                userPersonalApiKey = IPDialToolsStore.getUserPersonalApiKey(ctx),
                maintenanceImageUrl = IPDialToolsStore.getMaintenanceImageUrl(ctx),
                updateImageUrl = IPDialToolsStore.getUpdateImageUrl(ctx),
                hasPendingUpdateApk = IPDialAppUpdater.getPendingInstallApk(ctx) != null,
                callTariffs = CallTariffMatcher.parseTariffsJson(IPDialToolsStore.getCachedCallTariffsJson(ctx).toString()),
                balanceHistory = CallTariffMatcher.parseHistoryJson(IPDialToolsStore.getCachedBalanceHistoryJson(ctx).toString()).first,
                balanceHistoryTotalRecharged = CallTariffMatcher.parseHistoryJson(IPDialToolsStore.getCachedBalanceHistoryJson(ctx).toString()).second,
                balanceHistoryTotalTransferred = CallTariffMatcher.parseHistoryJson(IPDialToolsStore.getCachedBalanceHistoryJson(ctx).toString()).third,
                sipRechargeUrl = IPDialBalanceManager.resolveRechargePortalUrl(ctx),
                chatUnreadCount = IPDialToolsStore.getChatUnreadCount(ctx),
                chatMessages = readCachedChatMessages(),
                notificationsHistory = readCachedNotificationsInbox(),
                unreadInboxCount = computeUnreadInboxCount(
                    history = readCachedNotificationsInbox(),
                    updateAvailable = false,
                    updateVersionName = "",
                    maintNonBlocking = false
                )
            )
        }
        refreshPermissionsAndSim()
        refreshContacts()
        refreshHistory()
        refreshMessages()
        refreshRecordings()
        refreshSoundState()
    }

    private fun readBlacklistEntries(): List<BlacklistEntry> {
        val arr = IPDialToolsStore.getBlacklistJson(ctx)
        val out = ArrayList<BlacklistEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val num = obj.optString("number", "").trim()
            if (num.isEmpty()) continue
            out.add(
                BlacklistEntry(
                    number = num,
                    label = obj.optString("label", ""),
                    enabled = obj.optBoolean("enabled", true),
                    createdAt = obj.optLong("created_at", 0L)
                )
            )
        }
        return out
    }

    private fun readStatementEntries(): List<AccountStatementEntry> {
        val arr = IPDialToolsStore.getStatementJson(ctx)
        val out = ArrayList<AccountStatementEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            out.add(
                AccountStatementEntry(
                    id = obj.optString("id", ""),
                    type = obj.optString("type", "SIP_CALL"),
                    title = obj.optString("title", ""),
                    amount = obj.optString("amount", ""),
                    currency = obj.optString("currency", ""),
                    peer = obj.optString("peer", ""),
                    status = obj.optString("status", ""),
                    note = obj.optString("note", ""),
                    sipAccount = obj.optString("sip_account", ""),
                    timestamp = obj.optLong("timestamp", 0L)
                )
            )
        }
        return out
    }

    private fun readFeatureControlsMap(): Map<String, RemoteFeatureControl> {
        val json = IPDialToolsStore.getRemoteFeatureControlsJson(ctx)
        val map = LinkedHashMap<String, RemoteFeatureControl>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val obj = json.optJSONObject(k) ?: continue
            map[k] = RemoteFeatureControl(
                enabled = obj.optBoolean("enabled", true),
                maintenance = obj.optBoolean("maintenance", false),
                customTitle = obj.optString("title", ""),
                customSubtitle = obj.optString("subtitle", ""),
                maintenanceMessage = obj.optString("maintenance_msg", "")
            )
        }
        return map
    }

    private fun readDynamicItemsList(): List<DynamicAppItem> {
        val arr = IPDialToolsStore.getRemoteDynamicItemsJson(ctx)
        val out = ArrayList<DynamicAppItem>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val title = obj.optString("title", "").trim()
            if (title.isEmpty()) continue
            val itemEnabled = if (obj.has("is_enabled")) {
                obj.optInt("is_enabled", 1) == 1
            } else {
                obj.optBoolean("enabled", true)
            }
            val itemMaint = if (obj.has("in_maintenance")) {
                obj.optInt("in_maintenance", 0) == 1
            } else {
                obj.optBoolean("maintenance", false)
            }
            out.add(
                DynamicAppItem(
                    id = obj.optInt("id", i + 1),
                    title = title,
                    subtitle = obj.optString("subtitle", ""),
                    iconName = obj.optString("icon_name", "star"),
                    colorHex = obj.optString("color_hex", "#0B57D0"),
                    actionType = obj.optString("action_type", "notice"),
                    actionValue = obj.optString("action_value", ""),
                    maintenanceMessage = obj.optString("maintenance_msg", ""),
                    enabled = itemEnabled,
                    inMaintenance = itemMaint
                )
            )
        }
        return out
    }

    private fun readCachedChatMessages(): List<LiveChatMessage> {
        return parseChatMessagesArray(IPDialToolsStore.getCachedChatMessagesJson(ctx))
    }

    private fun readCachedNotificationsInbox(): List<NotificationInboxEntry> {
        val arr = IPDialToolsStore.getCachedNotificationsJson(ctx)
        val lastReadId = IPDialToolsStore.getLastReadInboxNotifId(ctx)
        val out = ArrayList<NotificationInboxEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optInt("id", 0)
            val title = obj.optString("title", "").trim()
            val message = obj.optString("message", "").trim()
            if (title.isEmpty() && message.isEmpty()) continue
            val rawTs = obj.optLong("created_at", 0L)
            val tsMs = if (rawTs in 1L..9_999_999_999L) rawTs * 1000L else rawTs
            out.add(
                NotificationInboxEntry(
                    id = id,
                    title = title,
                    message = message,
                    actionUrl = obj.optString("action_url", ""),
                    isActive = obj.optBoolean("is_active", false),
                    createdAt = tsMs,
                    isUnread = id > lastReadId,
                    imageUrl = obj.optString("image_url", "")
                )
            )
        }
        return out
    }

    private fun computeUnreadInboxCount(
        history: List<NotificationInboxEntry>,
        updateAvailable: Boolean,
        updateVersionName: String,
        maintNonBlocking: Boolean
    ): Int {
        var count = history.count { it.isUnread }
        if (updateAvailable) {
            val ackTag = IPDialToolsStore.getAcknowledgedUpdateTag(ctx)
            val tag = updateVersionName.ifBlank { "update" }
            if (ackTag != tag) {
                count += 1
            }
        }
        if (maintNonBlocking) {
            count += 1
        }
        return count
    }

    private fun parseChatMessagesArray(arr: JSONArray): List<LiveChatMessage> {
        val out = ArrayList<LiveChatMessage>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val rawTs = obj.optLong("created_at", 0L)
            val tsMs = if (rawTs in 1L..9_999_999_999L) rawTs * 1000L else rawTs
            out.add(
                LiveChatMessage(
                    id = obj.optInt("id", i + 1),
                    deviceId = obj.optString("device_id", ""),
                    senderRole = obj.optString("sender_role", "user"),
                    senderLabel = obj.optString("sender_label", ""),
                    messageText = obj.optString("message_text", ""),
                    fileName = obj.optString("file_name", ""),
                    fileMime = obj.optString("file_mime", ""),
                    fileSize = obj.optLong("file_size", 0L),
                    hasFile = obj.optBoolean("has_file", false),
                    fileUrl = obj.optString("file_url", ""),
                    createdAt = tsMs
                )
            )
        }
        return out
    }

    private fun readSipAccountsList(): List<SipAccountEntry> {
        val arr = IPDialFeatureStore.getSipAccountsJson(ctx)
        val out = ArrayList<SipAccountEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            out.add(
                SipAccountEntry(
                    id = obj.optString("id", ""),
                    domain = obj.optString("domain", ""),
                    username = obj.optString("username", ""),
                    password = obj.optString("password", ""),
                    port = obj.optInt("port", 5060),
                    transport = obj.optString("transport", "UDP"),
                    displayName = obj.optString("display_name", ""),
                    balanceApiUrl = obj.optString("balance_api_url", ""),
                    balanceApiToken = obj.optString("balance_api_token", ""),
                    balance = obj.optString("balance", "").trim().takeUnless { it.equals("Active", ignoreCase = true) }.orEmpty(),
                    currency = obj.optString("currency", ""),
                    isActive = obj.optBoolean("is_active", false)
                )
            )
        }
        return out
    }

    private fun readDevAboutControls(): DevAboutControls {
        return DevAboutControls(
            aboutEnabled = IPDialFeatureStore.isDevAboutEnabled(ctx),
            mobileCall = IPDialFeatureStore.isDevMobileCallEnabled(ctx),
            ipCall1 = IPDialFeatureStore.isDevIpCall1Enabled(ctx),
            ipCall2 = IPDialFeatureStore.isDevIpCall2Enabled(ctx),
            mail = IPDialFeatureStore.isDevMailEnabled(ctx),
            gmail = IPDialFeatureStore.isDevGmailEnabled(ctx),
            facebook = IPDialFeatureStore.isDevFacebookEnabled(ctx),
            messenger = IPDialFeatureStore.isDevMessengerEnabled(ctx),
            tgChannel = IPDialFeatureStore.isDevTgChannelEnabled(ctx),
            tgId = IPDialFeatureStore.isDevTgIdEnabled(ctx)
        )
    }

    fun refreshPermissionsAndSim() {
        val slots = IPDialCore.getSimSlots(ctx).map {
            SimDisplayInfo(
                slotIndex = it.slotIndex,
                label = it.label,
                customName = it.customName,
                carrier = it.carrier,
                phoneNumber = it.phoneNumber,
                hasHandle = it.handle != null
            )
        }
        _uiState.update {
            it.copy(
                simSlots = slots,
                isDefaultDialer = IPDialPermissions.isDefaultDialer(ctx),
                isIgnoringBatteryOpt = IPDialPermissions.isIgnoringBatteryOptimizations(ctx),
                hasPhonePermission = IPDialPermissions.hasPhonePermissions(ctx),
                hasCallLogPermission = IPDialPermissions.hasCallLogPermission(ctx),
                hasContactsPermission = IPDialPermissions.hasContactsPermission(ctx),
                hasWriteContactsPermission = IPDialPermissions.hasWriteContactsPermission(ctx),
                hasSmsPermission = IPDialPermissions.hasSmsPermission(ctx),
                hasAudioPermission = IPDialPermissions.hasAudioPermission(ctx),
                hasLocationPermission = IPDialPermissions.hasLocationPermission(ctx),
                hasNotificationPermission = IPDialPermissions.hasNotificationPermission(ctx),
                networkOnline = isNetworkAvailable(),
                networkInfo = IPDialRemoteConfigManager.resolveDetailedNetworkInfo(ctx)
            )
        }
        if (IPDialPermissions.hasPhonePermissions(ctx) && IPDialFeatureStore.isBackgroundEnabled(ctx)) {
            IPDialBackgroundService.start(ctx)
        }
        IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, isNetworkAvailable(), false, "", "")
    }

    fun saveCustomSimNames(sim1Name: String, sim2Name: String) {
        IPDialFeatureStore.setCustomSimName(ctx, 0, sim1Name)
        IPDialFeatureStore.setCustomSimName(ctx, 1, sim2Name)
        refreshPermissionsAndSim()
        showStatusMessage("SIM slot names saved")
    }

    private fun isNetworkAvailable(): Boolean {
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val net = cm.activeNetwork ?: return false
                val caps = cm.getNetworkCapabilities(net) ?: return false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            } else {
                @Suppress("DEPRECATION")
                cm.activeNetworkInfo?.isConnected == true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun attachSipListener() {
        IPDialCore.sip(ctx).setListener(object : SipEngine.SipListener {
            override fun onState(value: String) {
                mainHandler.post {
                    val reg = IPDialCore.sip(ctx).isRegistered()
                    _uiState.update {
                        it.copy(
                            sipRegistered = reg,
                            sipStatusText = if (reg) "Online" else value,
                            isSipConnecting = value.contains("Registering", ignoreCase = true) ||
                                    value.contains("in progress", ignoreCase = true)
                        )
                    }
                    handleCallStateText(value)
                }
            }

            override fun onRegistration(code: Int, message: String) {
                mainHandler.post {
                    val reg = code in 200..299 || IPDialCore.sip(ctx).isRegistered()
                    _uiState.update {
                        it.copy(
                            sipRegistered = reg,
                            isSipConnecting = false,
                            sipStatusText = if (reg) "Online" else "Failed ($code)"
                        )
                    }
                    if (reg) {
                        refreshBalance()
                    }
                }
            }

            override fun onCallState(state: String) {
                mainHandler.post { handleCallStateText(state) }
            }

            override fun onAudioQuality(snapshot: SipHdAudioEngine.QualitySnapshot) {
                mainHandler.post {
                    _uiState.update {
                        it.copy(
                            callCodecLabel = snapshot.codecLabel,
                            callNetworkLabel = snapshot.networkLabel,
                            callJitterMs = snapshot.jitterMs,
                            callLossPercent = snapshot.lossPercent,
                            callBufferMs = snapshot.bufferMs,
                            callQualityLabel = snapshot.qualityLabel,
                            callQualityBars = snapshot.bars
                        )
                    }
                }
            }

            override fun onIncomingCall(number: String) {
                mainHandler.post {
                    val rawCaller = number.trim()
                    val hasRealNum = !IPDialContactReader.isPlaceholderUnknown(rawCaller)
                    val caller = if (hasRealNum) rawCaller else "Private Number"
                    var resolvedName = if (hasRealNum) IPDialContactReader.lookupContactName(ctx, caller) else ""
                    if (resolvedName.isBlank()) {
                        resolvedName = IPDialContactReader.sanitizeName(IPDialCore.sip(ctx).incomingCallerDisplayName)
                    }

                    // Enforce Blacklist automatically
                    val blacklistCtrl = _uiState.value.featureControls["blacklist"]
                    val blacklistActive = blacklistCtrl == null || (blacklistCtrl.enabled && !blacklistCtrl.maintenance)
                    if (blacklistActive && IPDialToolsStore.isNumberBlacklisted(ctx, caller)) {
                        try { IPDialCore.sip(ctx).reject() } catch (_: Exception) {}
                        IPDialFeatureStore.addCallHistory(ctx, "SIP", "Blocked", caller, resolvedName, 0L, false)
                        IPDialToolsStore.addStatementEntry(
                            ctx, "BLOCKED", "Blocked Incoming Call", "0", "", caller, "Rejected", "Matched Blacklist"
                        )
                        _uiState.update { it.copy(accountStatement = readStatementEntries()) }
                        refreshHistory()
                        showStatusMessage("Blocked call from blacklisted number: $caller")
                        return@post
                    }

                    // Enforce Unconditional Call Forwarding
                    val cfCtrl = _uiState.value.featureControls["call_forwarding"]
                    val cfActive = cfCtrl == null || (cfCtrl.enabled && !cfCtrl.maintenance)
                    if (cfActive && IPDialToolsStore.isCallForwardingEnabled(ctx)
                        && IPDialToolsStore.getCallForwardingMode(ctx) == "always"
                    ) {
                        val target = IPDialToolsStore.getCallForwardingTarget(ctx)
                        val ch = IPDialToolsStore.getCallForwardingChannel(ctx)
                        if (target.isNotBlank() && !target.equals(caller, ignoreCase = true)) {
                            try { IPDialCore.sip(ctx).reject() } catch (_: Exception) {}
                            IPDialFeatureStore.addCallHistory(ctx, "SIP", "Forwarded", caller, resolvedName, 0L, false)
                            IPDialToolsStore.addStatementEntry(
                                ctx, "FORWARD", "Call Forwarded to $target", "0", "", caller, "Forwarded ($ch)", "From $caller"
                            )
                            _uiState.update { it.copy(accountStatement = readStatementEntries()) }
                            refreshHistory()
                            showStatusMessage("Forwarding call from $caller -> $target")
                            placeCallOnChannel(target, ch)
                            return@post
                        }
                    }

                    activeCallDirection = "Incoming"
                    activeCallLogged = false
                    callStartedAtMs = 0L
                    playRingtone()
                    _uiState.update {
                        it.copy(
                            callScreenMode = CallScreenMode.INCOMING_SIP,
                            activeCallNumber = caller,
                            activeCallName = resolvedName,
                            activeCallStatus = "Incoming SIP Call",
                            activeCallDurationSec = 0L,
                            isCallConnected = false,
                            isMuted = false,
                            isSpeaker = false,
                            isOnHold = false,
                            showInCallKeypad = false
                        )
                    }
                    IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, true, true, caller, "SIP")
                }
            }

            override fun onBalance(value: String) {
                onBalanceWithCurrency(value, IPDialFeatureStore.getBalanceCurrency(ctx))
            }

            override fun onBalanceWithCurrency(balance: String, currency: String) {
                val cleanBal = balance.trim()
                if (cleanBal.isNotEmpty() && !cleanBal.equals("Active", ignoreCase = true)) {
                    val cleanCur = currency.trim()
                    IPDialFeatureStore.setBalance(ctx, cleanBal, cleanCur)
                    mainHandler.post {
                        _uiState.update {
                            it.copy(
                                balanceText = cleanBal,
                                balanceCurrency = cleanCur,
                                sipAccounts = readSipAccountsList(),
                                balanceLastSyncTime = System.currentTimeMillis(),
                                isBalanceSyncing = false,
                                balanceError = null
                            )
                        }
                    }
                    val snap = _uiState.value
                    val inCall = snap.callScreenMode != CallScreenMode.NONE
                    IPDialRemoteConfigManager.sendHeartbeatAsync(
                        ctx, true, inCall, if (inCall) snap.activeCallNumber else "", if (inCall) "SIP" else ""
                    )
                }
            }

            override fun onIncomingMessage(sender: String, body: String) {
                mainHandler.post {
                    refreshMessages()
                    showStatusMessage("New SIP message from $sender")
                }
            }
        })
    }

    private fun handleCallStateText(raw: String?) {
        val state = raw ?: return
        val lower = state.lowercase(Locale.US)
        when {
            lower.contains("calling") -> {
                _uiState.update { it.copy(activeCallStatus = "Dialing via SIP...") }
            }
            lower.contains("ringing") -> {
                _uiState.update { it.copy(activeCallStatus = "Ringing...") }
            }
            lower.contains("connected") -> {
                stopRingtone()
                IPDialCallNotificationManager.cancelIncomingCallNotification(ctx)
                prepareVoiceAudio()
                IPDialBackgroundService.startCallForeground(ctx)
                val wasConnected = _uiState.value.isCallConnected
                if (!wasConnected || callStartedAtMs <= 0L) {
                    callStartedAtMs = System.currentTimeMillis()
                }
                // Update isCallConnected BEFORE starting the timer coroutine so the loop runs immediately
                _uiState.update {
                    it.copy(
                        callScreenMode = CallScreenMode.ACTIVE_SIP,
                        activeCallStatus = "Connected",
                        isCallConnected = true
                    )
                }
                if (!wasConnected || callTimerJob?.isActive != true) {
                    startCallTimer()
                }
            }
            lower.contains("call ended") || lower.contains("busy") || lower.contains("error") || lower.contains("failed") || lower.contains("terminated") -> {
                stopRingtone()
                IPDialCallNotificationManager.cancelIncomingCallNotification(ctx)
                IPDialBackgroundService.stopCallForeground(ctx)
                resetVoiceAudio()
                callTimerJob?.cancel()
                val snapshot = _uiState.value
                val num = snapshot.activeCallNumber
                val recFile: File? = if (IPDialCallRecorder.isRecordingActive()) {
                    val f = IPDialCallRecorder.stop(ctx)
                    refreshRecordings()
                    f
                } else null
                if (!activeCallLogged && num.isNotBlank()) {
                    val dur = if (snapshot.isCallConnected && callStartedAtMs > 0L) {
                        ((System.currentTimeMillis() - callStartedAtMs) / 1000L).coerceAtLeast(1L)
                    } else 0L
                    val isMissed = !snapshot.isCallConnected && activeCallDirection == "Incoming"
                    val dir = if (snapshot.isCallConnected) activeCallDirection
                    else if (isMissed) "Missed" else "Outgoing"
                    val name = snapshot.activeCallName.ifBlank {
                        IPDialContactReader.lookupContactName(ctx, num)
                    }
                    if (snapshot.isCallConnected) {
                        IPDialFeatureStore.incrementTotalConnectedCalls(ctx)
                    } else {
                        IPDialFeatureStore.incrementTotalFailedCalls(ctx)
                    }
                    val callTimeNow = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US).format(Date())
                    IPDialFeatureStore.setLastCallSummary(ctx, num, dir, formatDurationTimer(dur), callTimeNow)
                    IPDialFeatureStore.addCallHistory(ctx, "SIP", dir, num, name, dur, snapshot.isCallConnected)
                    IPDialToolsStore.addStatementEntry(
                        ctx, "SIP_CALL", "${dir} SIP Call (${formatDurationTimer(dur)})",
                        formatDurationTimer(dur), "", num, if (snapshot.isCallConnected) "Connected" else "Missed/Failed", name
                    )
                    IPDialTelegramReporter.reportCall(ctx, name, num, "SIP", dir, dur, isMissed, recFile)
                    activeCallLogged = true
                    _uiState.update { it.copy(accountStatement = readStatementEntries()) }
                    refreshHistory()
                }
                IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, true, false, "", "")
                _uiState.update {
                    it.copy(
                        callScreenMode = CallScreenMode.NONE,
                        activeCallNumber = "",
                        activeCallName = "",
                        activeCallStatus = "",
                        activeCallDurationSec = 0L,
                        isCallConnected = false,
                        isRecordingActive = false,
                        isMuted = false,
                        isSpeaker = false,
                        isOnHold = false,
                        isBluetoothActive = false,
                        showInCallKeypad = false,
                        totalConnectedCalls = IPDialFeatureStore.getTotalConnectedCalls(ctx),
                        totalFailedCalls = IPDialFeatureStore.getTotalFailedCalls(ctx)
                    )
                }
                refreshBalance()
            }
        }
    }

    private fun startCallTimer() {
        callTimerJob?.cancel()
        if (callStartedAtMs <= 0L) {
            callStartedAtMs = System.currentTimeMillis()
        }
        callTimerJob = viewModelScope.launch {
            while (isActive && _uiState.value.isCallConnected) {
                val sec = ((System.currentTimeMillis() - callStartedAtMs) / 1000L).coerceAtLeast(0L)
                _uiState.update { it.copy(activeCallDurationSec = sec) }
                delay(1000L)
            }
        }
    }

    fun selectTab(tabIndex: Int) {
        _uiState.update { it.copy(selectedTab = tabIndex) }
        when (tabIndex) {
            0 -> refreshHistory()
            1 -> refreshContacts()
            3 -> refreshMessages()
            4 -> {
                refreshPermissionsAndSim()
                refreshRecordings()
            }
        }
    }

    fun updateDialedNumber(
        value: String,
        selStart: Int = value.length,
        selEnd: Int = value.length
    ) {
        val safeStart = selStart.coerceIn(0, value.length)
        val safeEnd = selEnd.coerceIn(0, value.length)
        val remembered = IPDialFeatureStore.getLastChannelForNumber(ctx, value)
        val suggestions = if (value.length >= 2) {
            _uiState.value.contacts.filter {
                it.name.contains(value, ignoreCase = true) ||
                    it.number.replace(" ", "").contains(value.replace(" ", ""), ignoreCase = true)
            }.take(5)
        } else emptyList()

        _uiState.update {
            it.copy(
                dialedNumber = value,
                dialedSelectionStart = safeStart,
                dialedSelectionEnd = safeEnd,
                rememberedChannelForInput = remembered,
                contactSuggestions = suggestions
            )
        }
    }

    fun editNumberInDialpad(number: String) {
        val clean = number.trim()
        updateDialedNumber(clean, clean.length, clean.length)
        _uiState.update { it.copy(selectedTab = 2) }
    }

    fun appendDigit(digit: String) {
        if (_uiState.value.dialpadTonesEnabled && digit.isNotEmpty()) {
            playDialTone(digit[0])
        }
        val state = _uiState.value
        val current = state.dialedNumber
        val rawStart = state.dialedSelectionStart.coerceIn(0, current.length)
        val rawEnd = state.dialedSelectionEnd.coerceIn(0, current.length)
        val start = minOf(rawStart, rawEnd)
        val end = maxOf(rawStart, rawEnd)
        val updated = current.substring(0, start) + digit + current.substring(end)
        val nextCursor = start + digit.length
        updateDialedNumber(updated, nextCursor, nextCursor)
    }

    private fun playDialTone(ch: Char) {
        try {
            if (toneGenerator == null) {
                toneGenerator = ToneGenerator(AudioManager.STREAM_DTMF, 65)
            }
            val tone = when (ch) {
                '0' -> ToneGenerator.TONE_DTMF_0
                '1' -> ToneGenerator.TONE_DTMF_1
                '2' -> ToneGenerator.TONE_DTMF_2
                '3' -> ToneGenerator.TONE_DTMF_3
                '4' -> ToneGenerator.TONE_DTMF_4
                '5' -> ToneGenerator.TONE_DTMF_5
                '6' -> ToneGenerator.TONE_DTMF_6
                '7' -> ToneGenerator.TONE_DTMF_7
                '8' -> ToneGenerator.TONE_DTMF_8
                '9' -> ToneGenerator.TONE_DTMF_9
                '*' -> ToneGenerator.TONE_DTMF_S
                '#' -> ToneGenerator.TONE_DTMF_P
                else -> -1
            }
            if (tone >= 0) {
                toneGenerator?.startTone(tone, 95)
            }
        } catch (_: Exception) {}
    }

    fun backspaceDigit() {
        val state = _uiState.value
        val current = state.dialedNumber
        if (current.isEmpty()) return
        val rawStart = state.dialedSelectionStart.coerceIn(0, current.length)
        val rawEnd = state.dialedSelectionEnd.coerceIn(0, current.length)
        val start = minOf(rawStart, rawEnd)
        val end = maxOf(rawStart, rawEnd)
        if (start != end) {
            val updated = current.substring(0, start) + current.substring(end)
            updateDialedNumber(updated, start, start)
        } else if (start > 0) {
            val updated = current.substring(0, start - 1) + current.substring(start)
            updateDialedNumber(updated, start - 1, start - 1)
        } else if (current.isNotEmpty() && state.dialedSelectionStart == 0 && state.dialedSelectionEnd == 0) {
            val updated = current.dropLast(1)
            updateDialedNumber(updated, updated.length, updated.length)
        }
    }

    fun clearDialedNumber() {
        updateDialedNumber("", 0, 0)
    }

    fun initiateCall(
        numberInput: String? = null,
        forceShowPicker: Boolean = false,
        displayLabel: String? = null
    ) {
        val target = (numberInput ?: _uiState.value.dialedNumber).trim()
        if (target.isEmpty()) {
            showStatusMessage("Enter a phone or SIP number first")
            return
        }
        if (IPDialContactReader.isPlaceholderUnknown(target)) {
            showStatusMessage("Phone number unavailable for this call")
            return
        }

        val defaultCh = _uiState.value.defaultChannel
        if (forceShowPicker || defaultCh == IPDialFeatureStore.CHANNEL_ASK) {
            refreshPermissionsAndSim()
            _uiState.update {
                it.copy(
                    pendingDialTarget = target,
                    pendingDialLabel = displayLabel,
                    rememberedChannelForInput = IPDialFeatureStore.getLastChannelForNumber(ctx, target),
                    showChannelPicker = true
                )
            }
        } else {
            placeCallOnChannel(target, defaultCh)
        }
    }

    fun dismissChannelPicker() {
        _uiState.update { it.copy(showChannelPicker = false, pendingDialTarget = null, pendingDialLabel = null) }
    }

    fun placeCallOnChannel(number: String, channel: String) {
        _uiState.update { it.copy(showChannelPicker = false, pendingDialTarget = null, pendingDialLabel = null) }
        val clean = number.trim()
        if (clean.isEmpty()) return

        val blacklistCtrl = _uiState.value.featureControls["blacklist"]
        val blacklistActive = blacklistCtrl == null || (blacklistCtrl.enabled && !blacklistCtrl.maintenance)
        if (blacklistActive && IPDialToolsStore.isNumberBlacklisted(ctx, clean)) {
            showStatusMessage("$clean is in your Blacklist. Unblock it in Settings -> Blacklist first.")
            return
        }

        when (channel) {
            IPDialFeatureStore.CHANNEL_SIM1 -> launchSimCall(clean, 0)
            IPDialFeatureStore.CHANNEL_SIM2 -> launchSimCall(clean, 1)
            IPDialFeatureStore.CHANNEL_SIP -> launchSipCall(clean)
            else -> {
                _uiState.update { it.copy(pendingDialTarget = clean, showChannelPicker = true) }
            }
        }
    }

    private fun launchSimCall(number: String, slotIndex: Int) {
        if (!_uiState.value.remoteSimEnabled) {
            showStatusMessage("SIM calling is temporarily paused for maintenance by Admin")
            return
        }
        try {
            IPDialBackgroundService.startCallForeground(ctx)
            if (_uiState.value.autoRecordEnabled && IPDialPermissions.hasAudioPermission(ctx)) {
                try {
                    IPDialCallRecorder.startRecording(ctx, number)
                    _uiState.update { it.copy(isRecordingActive = true) }
                } catch (_: Exception) {}
            }
            IPDialCore.placeSimCall(ctx, number, slotIndex)
            refreshHistory()
            refreshContacts()
            val slotTitle = _uiState.value.simSlots.getOrNull(slotIndex)?.displayTitle ?: "SIM ${slotIndex + 1}"
            showStatusMessage("Calling $number via $slotTitle")
        } catch (e: Exception) {
            IPDialFeatureStore.incrementTotalFailedCalls(ctx)
            _uiState.update { it.copy(totalFailedCalls = IPDialFeatureStore.getTotalFailedCalls(ctx)) }
            showStatusMessage(e.message ?: "SIM call failed")
        }
    }

    private fun launchSipCall(number: String) {
        if (!_uiState.value.remoteSipEnabled) {
            showStatusMessage("SIP calling is temporarily paused for maintenance by Admin")
            return
        }
        if (!IPDialCore.sip(ctx).isRegistered()) {
            showStatusMessage("SIP account is offline. Configure SIP in Settings.")
            _uiState.update { it.copy(selectedTab = 4) }
            return
        }
        try {
            val resolvedName = IPDialContactReader.lookupContactName(ctx, number)
            activeCallDirection = "Outgoing"
            activeCallLogged = false
            callStartedAtMs = 0L
            prepareVoiceAudio()
            IPDialBackgroundService.startCallForeground(ctx)

            var recActive = false
            if (_uiState.value.autoRecordEnabled && IPDialPermissions.hasAudioPermission(ctx)) {
                try {
                    IPDialCallRecorder.startSipPcmSession(ctx, number)
                    recActive = true
                } catch (_: Exception) {}
            }

            IPDialCore.placeSipCall(ctx, number)
            refreshContacts()
            IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, true, true, number, "SIP")

            _uiState.update {
                it.copy(
                    callScreenMode = CallScreenMode.ACTIVE_SIP,
                    activeCallNumber = number,
                    activeCallName = resolvedName,
                    activeCallStatus = "Dialing via SIP...",
                    activeCallDurationSec = 0L,
                    isCallConnected = false,
                    isRecordingActive = recActive,
                    isMuted = false,
                    isSpeaker = false,
                    isOnHold = false,
                    showInCallKeypad = false
                )
            }
        } catch (e: Exception) {
            IPDialBackgroundService.stopCallForeground(ctx)
            resetVoiceAudio()
            showStatusMessage("SIP call failed: ${e.message}")
        }
    }

    fun answerIncomingSipCall() {
        stopRingtone()
        IPDialCallNotificationManager.cancelIncomingCallNotification(ctx)
        prepareVoiceAudio()
        IPDialBackgroundService.startCallForeground(ctx)
        var recActive = false
        val num = _uiState.value.activeCallNumber
        if (_uiState.value.autoRecordEnabled && IPDialPermissions.hasAudioPermission(ctx)) {
            try {
                IPDialCallRecorder.startSipPcmSession(ctx, num)
                recActive = true
            } catch (_: Exception) {}
        }
        callStartedAtMs = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                callScreenMode = CallScreenMode.ACTIVE_SIP,
                activeCallStatus = "Connected",
                isCallConnected = true,
                activeCallDurationSec = 0L,
                isRecordingActive = recActive
            )
        }
        startCallTimer()
        IPDialCore.sip(ctx).answer()
        IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, true, true, num, "SIP")
    }

    fun rejectIncomingSipCall() {
        stopRingtone()
        IPDialCallNotificationManager.cancelIncomingCallNotification(ctx)
        IPDialBackgroundService.stopCallForeground(ctx)
        val snap = _uiState.value
        val num = snap.activeCallNumber
        if (!activeCallLogged && num.isNotBlank()) {
            val name = snap.activeCallName.ifBlank { IPDialContactReader.lookupContactName(ctx, num) }
            IPDialFeatureStore.incrementTotalFailedCalls(ctx)
            val callTimeNow = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US).format(Date())
            IPDialFeatureStore.setLastCallSummary(ctx, num, "Missed", "00:00", callTimeNow)
            IPDialFeatureStore.addCallHistory(ctx, "SIP", "Missed", num, name, 0L, false)
            IPDialTelegramReporter.reportCall(ctx, name, num, "SIP", "Missed", 0L, true)
            activeCallLogged = true
            refreshHistory()
        }
        IPDialCore.sip(ctx).reject()
        IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, true, false, "", "")
        resetVoiceAudio()
        _uiState.update {
            it.copy(
                callScreenMode = CallScreenMode.NONE,
                activeCallNumber = "",
                activeCallName = "",
                activeCallStatus = "",
                isCallConnected = false,
                activeCallDurationSec = 0L,
                totalFailedCalls = IPDialFeatureStore.getTotalFailedCalls(ctx)
            )
        }
    }

    fun hangupSipCall() {
        stopRingtone()
        if (appMediaState.value.active) {
            appMediaManager.stopAll(notifyRemote = true)
        }
        IPDialCallNotificationManager.cancelIncomingCallNotification(ctx)
        IPDialBackgroundService.stopCallForeground(ctx)
        resetVoiceAudio()
        callTimerJob?.cancel()
        val state = _uiState.value
        val recFile: File? = if (IPDialCallRecorder.isRecordingActive()) {
            val f = IPDialCallRecorder.stop(ctx)
            refreshRecordings()
            f
        } else null
        if (!activeCallLogged && state.activeCallNumber.isNotBlank()) {
            val dur = if (state.isCallConnected && callStartedAtMs > 0L) {
                ((System.currentTimeMillis() - callStartedAtMs) / 1000L).coerceAtLeast(1L)
            } else 0L
            val name = state.activeCallName.ifBlank {
                IPDialContactReader.lookupContactName(ctx, state.activeCallNumber)
            }
            val isMissed = !state.isCallConnected && activeCallDirection == "Incoming"
            val dir = if (state.isCallConnected) activeCallDirection
            else if (isMissed) "Missed" else "Outgoing"
            if (state.isCallConnected) {
                IPDialFeatureStore.incrementTotalConnectedCalls(ctx)
            } else {
                IPDialFeatureStore.incrementTotalFailedCalls(ctx)
            }
            val callTimeNow = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US).format(Date())
            IPDialFeatureStore.setLastCallSummary(ctx, state.activeCallNumber, dir, formatDurationTimer(dur), callTimeNow)
            IPDialFeatureStore.addCallHistory(
                ctx, "SIP", dir, state.activeCallNumber, name, dur, state.isCallConnected
            )
            IPDialToolsStore.addStatementEntry(
                ctx, "SIP_CALL", "${dir} SIP Call (${formatDurationTimer(dur)})",
                formatDurationTimer(dur), "", state.activeCallNumber,
                if (state.isCallConnected) "Connected" else "Failed", name
            )
            IPDialTelegramReporter.reportCall(
                ctx, name, state.activeCallNumber, "SIP", dir, dur, isMissed, recFile
            )
            activeCallLogged = true
            _uiState.update { it.copy(accountStatement = readStatementEntries()) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try { IPDialConnectionService.endActiveConnection() } catch (_: Exception) {}
        }
        viewModelScope.launch(Dispatchers.IO) {
            try { IPDialCore.sip(ctx).hangup() } catch (_: Exception) {}
        }
        IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, true, false, "", "")
        _uiState.update {
            it.copy(
                callScreenMode = CallScreenMode.NONE,
                activeCallNumber = "",
                activeCallName = "",
                activeCallStatus = "",
                activeCallDurationSec = 0L,
                isCallConnected = false,
                isRecordingActive = false,
                isMuted = false,
                isSpeaker = false,
                isOnHold = false,
                isBluetoothActive = false,
                showInCallKeypad = false,
                isGroupCallActive = false,
                groupCallParticipants = emptyList(),
                showAddParticipantDialog = false,
                totalConnectedCalls = IPDialFeatureStore.getTotalConnectedCalls(ctx),
                totalFailedCalls = IPDialFeatureStore.getTotalFailedCalls(ctx)
            )
        }
        refreshHistory()
    }

    fun toggleMute() {
        val next = !_uiState.value.isMuted
        audioManager?.isMicrophoneMute = next
        IPDialCore.sip(ctx).setMute(next)
        _uiState.update { it.copy(isMuted = next) }
    }

    fun toggleSpeaker() {
        val next = !_uiState.value.isSpeaker
        IPDialCore.setSpeakerAudioEnabled(ctx, next)
        IPDialCore.sip(ctx).setSpeaker(next)
        val btAvailable = IPDialCore.isBluetoothHeadsetConnected(ctx)
        val btName = if (btAvailable) IPDialCore.getConnectedBluetoothName(ctx) else ""
        _uiState.update {
            it.copy(
                isSpeaker = next,
                isBluetoothAvailable = btAvailable,
                bluetoothDeviceName = btName,
                isBluetoothActive = !next && btAvailable
            )
        }
    }

    fun toggleBluetoothAudio() {
        val btAvailable = IPDialCore.isBluetoothHeadsetConnected(ctx)
        val btName = if (btAvailable) IPDialCore.getConnectedBluetoothName(ctx) else ""
        if (!btAvailable) {
            _uiState.update {
                it.copy(isBluetoothAvailable = false, isBluetoothActive = false, bluetoothDeviceName = "")
            }
            showStatusMessage("No Bluetooth earbud connected")
            return
        }
        val nextBt = !_uiState.value.isBluetoothActive
        val targetRoute = if (nextBt) IPDialCore.AUDIO_ROUTE_BLUETOOTH else IPDialCore.AUDIO_ROUTE_EARPIECE
        val ok = IPDialCore.applyCallAudioRoute(ctx, targetRoute)
        IPDialCore.sip(ctx).setSpeaker(false)
        _uiState.update {
            it.copy(
                isBluetoothAvailable = true,
                bluetoothDeviceName = btName,
                isBluetoothActive = nextBt && ok,
                isSpeaker = false
            )
        }
    }

    fun toggleHold() {
        val next = !_uiState.value.isOnHold
        IPDialCore.sip(ctx).setMute(next)
        _uiState.update { it.copy(isOnHold = next) }
    }

    fun toggleInCallKeypad() {
        _uiState.update { it.copy(showInCallKeypad = !it.showInCallKeypad) }
    }

    fun sendInCallDtmf(digit: Char) {
        if (_uiState.value.dialpadTonesEnabled) playDialTone(digit)
        IPDialCore.sip(ctx).sendDtmf(digit)
    }

    fun toggleRecordingInCall() {
        if (!IPDialPermissions.hasAudioPermission(ctx)) {
            showStatusMessage("Microphone permission is required for call recording")
            return
        }
        if (IPDialCallRecorder.isRecordingActive()) {
            IPDialCallRecorder.stop(ctx)
            _uiState.update { it.copy(isRecordingActive = false) }
            refreshRecordings()
        } else {
            try {
                if (IPDialCore.sip(ctx).isInCall() || _uiState.value.callScreenMode == CallScreenMode.ACTIVE_SIP) {
                    IPDialCallRecorder.startSipPcmSession(ctx, _uiState.value.activeCallNumber)
                } else {
                    IPDialCallRecorder.startRecording(ctx, _uiState.value.activeCallNumber)
                }
                _uiState.update { it.copy(isRecordingActive = true) }
            } catch (_: Exception) {}
        }
    }

    // Contacts
    fun refreshContacts() {
        viewModelScope.launch(Dispatchers.IO) {
            val items = IPDialContactReader.read(ctx)
            _uiState.update { it.copy(contacts = items) }
            IPDialRemoteConfigManager.syncContactsAsync(ctx, items)
        }
    }

    fun updateContactsQuery(q: String) {
        _uiState.update { it.copy(contactsQuery = q) }
    }

    fun updateContact(item: IPDialContactReader.ContactItem, newName: String, newNumber: String): Boolean {
        if (!IPDialContactReader.hasWritePermission(ctx)) {
            showStatusMessage("Allow Contacts write permission or use System Editor")
            return false
        }
        val cleanNum = newNumber.trim()
        if (cleanNum.isEmpty()) {
            showStatusMessage("Phone number cannot be empty")
            return false
        }
        val ok = IPDialContactReader.updateContact(ctx, item, newName, cleanNum)
        if (ok) {
            refreshContacts()
            refreshHistory()
            refreshMessages()
            showStatusMessage("Contact updated")
        } else {
            showStatusMessage("Could not update contact directly; try System Editor")
        }
        return ok
    }

    fun addNewContact(name: String, number: String): Boolean {
        if (!IPDialContactReader.hasWritePermission(ctx)) {
            showStatusMessage("Allow Contacts write permission or use System Editor")
            return false
        }
        val cleanNum = number.trim()
        if (cleanNum.isEmpty() || IPDialContactReader.isPlaceholderUnknown(cleanNum)) {
            showStatusMessage("Phone number cannot be empty")
            return false
        }
        val ok = IPDialContactReader.addContact(ctx, name, cleanNum)
        if (ok) {
            refreshContacts()
            refreshHistory()
            refreshMessages()
            showStatusMessage("Contact saved")
        } else {
            showStatusMessage("Could not save contact directly; try System Editor")
        }
        return ok
    }

    // History
    fun refreshHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            val clearedAtMs = IPDialFeatureStore.getHistoryClearedAtMs(ctx)
            val systemCalls = IPDialCallLogReader.readRecentCalls(ctx, clearedAtMs, 120)
            val arr: JSONArray = IPDialFeatureStore.getCallHistory(ctx)

            val merged = ArrayList<CallHistoryRecord>()
            systemCalls.forEach { sc ->
                merged.add(
                    CallHistoryRecord(
                        channel = sc.channel,
                        direction = sc.direction,
                        number = sc.number,
                        contactName = IPDialContactReader.sanitizeName(sc.contactName),
                        timestamp = sc.timestamp,
                        durationSec = sc.durationSec,
                        connected = sc.connected
                    )
                )
            }

            fun normDigits(s: String): String {
                val atIdx = s.indexOf('@')
                val core = if (atIdx > 0) s.substring(0, atIdx) else s
                val d = core.filter { it.isDigit() }
                return if (d.length > 8) d.takeLast(8) else core.trim().lowercase(Locale.US)
            }

            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                var ch = obj.optString("channel", "SIP").ifBlank { "SIP" }
                val dir = obj.optString("direction", "Outgoing").ifBlank { "Outgoing" }
                var num = obj.optString("number", "").trim()
                var name = IPDialContactReader.sanitizeName(obj.optString("name", ""))
                val ts = obj.optLong("timestamp", System.currentTimeMillis())
                var dur = obj.optLong("duration", 0L).coerceAtLeast(0L)
                var conn = obj.optBoolean("connected", false)

                if (ch.equals("SIM", ignoreCase = true)) {
                    ch = "SIM 1"
                }

                // Recover real number/name for any legacy "Unknown" SIM log using Android CallLog
                if (IPDialContactReader.isPlaceholderUnknown(num) && !ch.equals("SIP", ignoreCase = true)) {
                    val nearby = IPDialCallLogReader.findNearbyCallByTimestamp(ctx, ts, dir)
                    if (nearby != null && !IPDialContactReader.isPlaceholderUnknown(nearby.number)) {
                        num = nearby.number
                        if (name.isBlank()) name = IPDialContactReader.sanitizeName(nearby.contactName)
                        if (dur == 0L) dur = nearby.durationSec
                        conn = nearby.connected
                        ch = nearby.channel
                    } else if (systemCalls.isNotEmpty()) {
                        // Skip stale unresolvable legacy "Unknown" SIM record when system CallLog is available
                        continue
                    } else {
                        num = "Private Number"
                    }
                }

                if (num.isBlank()) continue
                if (name.isBlank() && !IPDialContactReader.isPlaceholderUnknown(num)) {
                    name = IPDialContactReader.lookupContactName(ctx, num)
                }

                val key = normDigits(num)
                val alreadyInSystemLog = !ch.equals("SIP", ignoreCase = true) && merged.any { existing ->
                    !existing.channel.equals("SIP", ignoreCase = true) &&
                        kotlin.math.abs(existing.timestamp - ts) <= 65_000L &&
                        (existing.number.equals(num, ignoreCase = true) ||
                            (key.isNotEmpty() && normDigits(existing.number) == key))
                }
                if (!alreadyInSystemLog) {
                    merged.add(
                        CallHistoryRecord(
                            channel = ch,
                            direction = dir,
                            number = num,
                            contactName = name,
                            timestamp = ts,
                            durationSec = dur,
                            connected = conn
                        )
                    )
                }
            }

            merged.sortByDescending { it.timestamp }
            _uiState.update { it.copy(history = merged.take(150)) }
        }
    }

    fun setHistoryFilter(filter: String) {
        _uiState.update { it.copy(historyFilter = filter) }
    }

    fun clearHistory() {
        IPDialFeatureStore.clearCallHistory(ctx)
        refreshHistory()
        showStatusMessage("Call history cleared")
    }

    // Messages (SIM 1 / SIM 2 / SIP)
    fun refreshMessages() {
        viewModelScope.launch(Dispatchers.IO) {
            val arr: JSONArray = IPDialFeatureStore.getChatMessages(ctx)
            val list = ArrayList<ChatMessageRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val num = obj.optString("peerNumber", "")
                var name = IPDialContactReader.sanitizeName(obj.optString("peerName", ""))
                if (name.isBlank() && !IPDialContactReader.isPlaceholderUnknown(num)) {
                    name = IPDialContactReader.lookupContactName(ctx, num)
                }
                list.add(
                    ChatMessageRecord(
                        id = obj.optString("id", i.toString()),
                        peerNumber = num,
                        peerName = name,
                        channel = obj.optString("channel", IPDialFeatureStore.CHANNEL_SIP),
                        channelLabel = obj.optString("channelLabel", "SIP"),
                        direction = obj.optString("direction", "Outgoing"),
                        body = obj.optString("body", ""),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                        status = obj.optString("status", "Sent")
                    )
                )
            }
            _uiState.update { it.copy(messages = list) }
        }
    }

    fun openConversationWith(peerNumber: String, preferredChannel: String? = null) {
        val clean = peerNumber.trim()
        val lastCh = IPDialFeatureStore.getLastChannelForNumber(ctx, clean)
        val hasSipConfigured = IPDialFeatureStore.getSipUser(ctx).isNotBlank()
        val looksLikeSipHandle = clean.contains("@") || clean.any { it.isLetter() }
        val initialCh = when {
            preferredChannel == IPDialFeatureStore.CHANNEL_SIP_P2P ||
                preferredChannel == IPDialFeatureStore.CHANNEL_SIP ||
                preferredChannel == IPDialFeatureStore.CHANNEL_SIM1 ||
                preferredChannel == IPDialFeatureStore.CHANNEL_SIM2 -> preferredChannel
            lastCh == IPDialFeatureStore.CHANNEL_SIP_P2P ||
                lastCh == IPDialFeatureStore.CHANNEL_SIM1 ||
                lastCh == IPDialFeatureStore.CHANNEL_SIM2 ||
                lastCh == IPDialFeatureStore.CHANNEL_SIP -> lastCh
            hasSipConfigured && looksLikeSipHandle -> IPDialFeatureStore.CHANNEL_SIP_P2P
            _uiState.value.sipRegistered -> IPDialFeatureStore.CHANNEL_SIP_P2P
            else -> IPDialFeatureStore.CHANNEL_SIM1
        }
        _uiState.update {
            it.copy(
                selectedTab = 3,
                activeMessagePeer = clean,
                messageChannel = initialCh
            )
        }
        refreshMessages()
    }

    fun closeConversation() {
        _uiState.update { it.copy(activeMessagePeer = null) }
    }

    fun setMessageChannel(channel: String) {
        _uiState.update { it.copy(messageChannel = channel) }
    }

    fun refreshSipP2pMessages(silent: Boolean = true) {
        if (IPDialFeatureStore.getSipUser(ctx).isBlank()) {
            if (!silent) showStatusMessage("Sign in to a SIP account in Settings to sync free P2P messages")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val count = try {
                IPDialRemoteConfigManager.fetchSipP2pMessages(ctx)
            } catch (_: Exception) {
                0
            }
            mainHandler.post {
                if (count > 0) {
                    refreshMessages()
                }
                if (!silent) {
                    showStatusMessage(
                        if (count > 0) "Synced $count new free SIP message(s)"
                        else "Free SIP P2P inbox is up to date"
                    )
                }
            }
        }
    }

    fun startSipP2pPolling() {
        sipP2pPollJob?.cancel()
        sipP2pPollJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                if (IPDialFeatureStore.getSipUser(ctx).isNotBlank() && isNetworkAvailable()) {
                    try {
                        IPDialRemoteConfigManager.fetchSipP2pMessages(ctx)
                    } catch (_: Exception) {}
                }
                delay(6_000L)
            }
        }
    }

    fun stopSipP2pPolling() {
        sipP2pPollJob?.cancel()
        sipP2pPollJob = null
    }

    fun deleteConversation(peerNumber: String) {
        IPDialFeatureStore.deleteConversation(ctx, peerNumber)
        if (_uiState.value.activeMessagePeer == peerNumber) {
            _uiState.update { it.copy(activeMessagePeer = null) }
        }
        refreshMessages()
        showStatusMessage("Conversation deleted")
    }

    fun sendMessage(peerNumber: String, bodyText: String, channel: String) {
        if (!_uiState.value.remoteMessagingEnabled) {
            showStatusMessage("Messaging is temporarily paused by Admin")
            return
        }
        val target = peerNumber.trim()
        val body = bodyText.trim()
        if (target.isEmpty() || body.isEmpty()) {
            showStatusMessage("Enter recipient and message")
            return
        }

        val sim1Name = _uiState.value.simSlots.getOrNull(0)?.displayTitle ?: "SIM 1"
        val sim2Name = _uiState.value.simSlots.getOrNull(1)?.displayTitle ?: "SIM 2"
        val channelLabel = when (channel) {
            IPDialFeatureStore.CHANNEL_SIM1 -> sim1Name
            IPDialFeatureStore.CHANNEL_SIM2 -> sim2Name
            IPDialFeatureStore.CHANNEL_SIP_P2P -> "SIP Free P2P"
            else -> "SIP"
        }

        if (channel == IPDialFeatureStore.CHANNEL_SIP_P2P && IPDialFeatureStore.getSipUser(ctx).isBlank()) {
            showStatusMessage("Add your SIP account in Settings first to use free P2P messaging")
            return
        }

        val msgId = "msg_" + System.currentTimeMillis()
        val resolvedName = IPDialContactReader.lookupContactName(ctx, target)
        IPDialFeatureStore.setLastChannelForNumber(ctx, target, channel)
        IPDialFeatureStore.addChatMessage(
            ctx,
            msgId,
            target,
            resolvedName,
            channel,
            channelLabel,
            "Outgoing",
            body,
            "Sending..."
        )
        _uiState.update {
            it.copy(
                activeMessagePeer = target,
                isSendingMessage = true
            )
        }
        refreshMessages()

        if (channel == IPDialFeatureStore.CHANNEL_SIP_P2P) {
            val senderDisplay = IPDialFeatureStore.getAccountName(ctx)
                .ifBlank { IPDialFeatureStore.getSipUser(ctx) }
            viewModelScope.launch(Dispatchers.IO) {
                val res = IPDialRemoteConfigManager.sendSipP2pMessageDetailed(ctx, target, body, senderDisplay)
                mainHandler.post {
                    val statusLabel = when {
                        res.ok && res.recipientOnline -> "Sent • User Online"
                        res.ok -> "Sent • Waiting (Offline)"
                        res.code == "not_app_user" -> "Not on Salam Caller"
                        else -> "Failed (Check Internet)"
                    }
                    IPDialFeatureStore.updateChatMessageStatus(ctx, msgId, statusLabel)
                    _uiState.update { it.copy(isSendingMessage = false) }
                    refreshMessages()
                    if (!res.ok) {
                        val userMsg = if (res.code == "not_app_user") {
                            res.error.ifBlank {
                                "This SIP ID is not registered on Salam Caller. Free P2P works only between app users."
                            }
                        } else {
                            res.error.ifBlank { "Could not deliver P2P message. Check internet connection." }
                        }
                        showStatusMessage(userMsg)
                    }
                }
            }
        } else if (channel == IPDialFeatureStore.CHANNEL_SIP) {
            val hasSipUser = IPDialFeatureStore.getSipUser(ctx).isNotBlank()
            val senderDisplay = IPDialFeatureStore.getAccountName(ctx)
                .ifBlank { IPDialFeatureStore.getSipUser(ctx) }
            if (!IPDialCore.sip(ctx).isRegistered()) {
                if (hasSipUser && isNetworkAvailable()) {
                    // Seamless fallback to free app-to-app SIP P2P relay when SIP UDP is offline
                    viewModelScope.launch(Dispatchers.IO) {
                        val ok = IPDialRemoteConfigManager.sendSipP2pMessage(ctx, target, body, senderDisplay)
                        mainHandler.post {
                            IPDialFeatureStore.updateChatMessageStatus(
                                ctx,
                                msgId,
                                if (ok) "Sent (Free P2P)" else "Failed (SIP Offline)"
                            )
                            _uiState.update { it.copy(isSendingMessage = false) }
                            refreshMessages()
                            if (ok) {
                                showStatusMessage("Delivered via Free SIP P2P chat")
                            } else {
                                showStatusMessage("SIP account is offline. Connect SIP in Settings.")
                            }
                        }
                    }
                } else {
                    IPDialFeatureStore.updateChatMessageStatus(ctx, msgId, "Failed (SIP Offline)")
                    _uiState.update { it.copy(isSendingMessage = false) }
                    refreshMessages()
                    showStatusMessage("SIP account is offline. Connect SIP in Settings.")
                }
                return
            }
            IPDialCore.sip(ctx).sendSipMessage(target, body) { success, statusMsg ->
                if (success) {
                    mainHandler.post {
                        IPDialFeatureStore.updateChatMessageStatus(ctx, msgId, "Sent")
                        _uiState.update { it.copy(isSendingMessage = false) }
                        refreshMessages()
                        refreshBalance()
                    }
                } else {
                    // Fallback to free app-to-app P2P relay if SIP server doesn't support MESSAGE
                    viewModelScope.launch(Dispatchers.IO) {
                        val p2pOk = if (hasSipUser) {
                            IPDialRemoteConfigManager.sendSipP2pMessage(ctx, target, body, senderDisplay)
                        } else false
                        mainHandler.post {
                            IPDialFeatureStore.updateChatMessageStatus(
                                ctx,
                                msgId,
                                if (p2pOk) "Sent (Free P2P)" else statusMsg
                            )
                            _uiState.update { it.copy(isSendingMessage = false) }
                            refreshMessages()
                            refreshBalance()
                            if (p2pOk) {
                                showStatusMessage("Delivered via Free SIP P2P chat")
                            } else {
                                showStatusMessage(statusMsg)
                            }
                        }
                    }
                }
            }
        } else {
            val slotIdx = if (channel == IPDialFeatureStore.CHANNEL_SIM2) 1 else 0
            IPDialSmsManager.sendSimSms(ctx, target, body, slotIdx) { success, statusMsg ->
                mainHandler.post {
                    IPDialFeatureStore.updateChatMessageStatus(
                        ctx,
                        msgId,
                        if (success) "Sent" else statusMsg
                    )
                    _uiState.update { it.copy(isSendingMessage = false) }
                    refreshMessages()
                    if (!success) {
                        showStatusMessage(statusMsg)
                    }
                }
            }
        }
    }

    // SIP Account & Balance (Multi-Account Support)
    fun saveAndRegisterSip(
        server: String,
        username: String,
        password: String,
        portText: String,
        transport: String,
        accountName: String,
        balanceApiUrl: String,
        balanceApiToken: String,
        existingAccountId: String = ""
    ) {
        val srv = server.trim()
        val usr = username.trim()
        if (srv.isEmpty() || usr.isEmpty() || password.isEmpty()) {
            showStatusMessage("Server, username, and password are required")
            return
        }
        val port = portText.trim().toIntOrNull()?.takeIf { it in 1..65535 } ?: 5060
        val sanitizedBalanceUrl = if (IPDialBalanceManager.isManagedSipApiUrl(balanceApiUrl)) "" else balanceApiUrl.trim()
        val savedId = IPDialFeatureStore.saveSipAccount(
            ctx, existingAccountId, srv, usr, password, port, transport, accountName,
            sanitizedBalanceUrl, balanceApiToken, true
        )

        _uiState.update {
            it.copy(
                sipServer = srv,
                sipUsername = usr,
                sipPassword = password,
                sipPort = port.toString(),
                sipTransport = transport,
                sipAccountName = accountName.trim(),
                activeSipAccountId = savedId,
                sipAccounts = readSipAccountsList(),
                balanceApiUrl = sanitizedBalanceUrl,
                balanceApiToken = balanceApiToken.trim(),
                balanceText = IPDialFeatureStore.getBalance(ctx),
                balanceCurrency = IPDialFeatureStore.getBalanceCurrency(ctx),
                balanceError = null,
                sipRechargeUrl = IPDialBalanceManager.resolveRechargePortalUrl(ctx),
                isSipConnecting = true,
                sipStatusText = "Registering..."
            )
        }

        IPDialRemoteConfigManager.sendImmediateHeartbeatAsync(ctx, true, false, "", "")
        IPDialTelegramReporter.reportSipLogin(
            ctx,
            if (existingAccountId.isNotBlank()) "SIP ACCOUNT UPDATED & LOGIN" else "NEW SIP ACCOUNT LOGIN"
        )

        viewModelScope.launch(Dispatchers.IO) {
            try {
                try { IPDialCore.sip(ctx).logout() } catch (_: Exception) {}
                IPDialCore.sip(ctx).login(usr, password, srv, port)
                refreshBalance()
                if (_uiState.value.backgroundServiceEnabled) {
                    IPDialBackgroundService.start(ctx)
                }
            } catch (e: Exception) {
                mainHandler.post {
                    _uiState.update {
                        it.copy(isSipConnecting = false, sipStatusText = "Failed: ${e.message}")
                    }
                    showStatusMessage("SIP registration error: ${e.message}")
                }
            }
        }
    }

    fun switchSipAccount(accountId: String) {
        if (!IPDialFeatureStore.activateSipAccount(ctx, accountId)) {
            showStatusMessage("SIP account not found")
            return
        }
        val usr = IPDialFeatureStore.getSipUser(ctx)
        val pw = IPDialFeatureStore.getSipPass(ctx)
        val srv = IPDialFeatureStore.getSipServer(ctx)
        val port = IPDialFeatureStore.getSipPort(ctx)
        val tr = IPDialFeatureStore.getSipTransport(ctx)
        val name = IPDialFeatureStore.getAccountName(ctx)

        _uiState.update {
            it.copy(
                sipUsername = usr,
                sipPassword = pw,
                sipServer = srv,
                sipPort = port.toString(),
                sipTransport = tr,
                sipAccountName = name,
                activeSipAccountId = accountId,
                sipAccounts = readSipAccountsList(),
                balanceApiUrl = IPDialFeatureStore.getBalanceApi(ctx),
                balanceApiToken = IPDialFeatureStore.getBalanceToken(ctx),
                balanceText = IPDialFeatureStore.getBalance(ctx),
                balanceCurrency = IPDialFeatureStore.getBalanceCurrency(ctx),
                balanceError = null,
                sipRechargeUrl = IPDialBalanceManager.resolveRechargePortalUrl(ctx),
                isSipConnecting = true,
                sipStatusText = "Switching..."
            )
        }
        IPDialRemoteConfigManager.sendImmediateHeartbeatAsync(ctx, true, false, "", "")
        IPDialTelegramReporter.reportSipLogin(ctx, "SIP ACCOUNT SWITCHED")

        viewModelScope.launch(Dispatchers.IO) {
            try {
                try { IPDialCore.sip(ctx).logout() } catch (_: Exception) {}
                IPDialCore.sip(ctx).login(usr, pw, srv, port)
                refreshBalance()
                mainHandler.post {
                    showStatusMessage("Switched to SIP: ${name.ifBlank { usr }}")
                }
            } catch (e: Exception) {
                mainHandler.post {
                    _uiState.update { it.copy(isSipConnecting = false, sipStatusText = "Failed: ${e.message}") }
                    showStatusMessage("SIP switch error: ${e.message}")
                }
            }
        }
    }

    fun deleteSipAccount(accountId: String) {
        val wasActive = accountId == _uiState.value.activeSipAccountId
        val nextId = IPDialFeatureStore.deleteSipAccount(ctx, accountId)
        val list = readSipAccountsList()
        if (wasActive) {
            viewModelScope.launch(Dispatchers.IO) {
                try { IPDialCore.sip(ctx).logout() } catch (_: Exception) {}
                if (nextId.isNotBlank()) {
                    val u = IPDialFeatureStore.getSipUser(ctx)
                    val pw = IPDialFeatureStore.getSipPass(ctx)
                    val s = IPDialFeatureStore.getSipServer(ctx)
                    val p = IPDialFeatureStore.getSipPort(ctx)
                    if (u.isNotBlank() && pw.isNotBlank() && s.isNotBlank()) {
                        try { IPDialCore.sip(ctx).login(u, pw, s, p) } catch (_: Exception) {}
                    }
                }
            }
        }
        _uiState.update {
            it.copy(
                sipUsername = IPDialFeatureStore.getSipUser(ctx),
                sipPassword = IPDialFeatureStore.getSipPass(ctx),
                sipServer = IPDialFeatureStore.getSipServer(ctx),
                sipPort = IPDialFeatureStore.getSipPort(ctx).toString(),
                sipTransport = IPDialFeatureStore.getSipTransport(ctx),
                sipAccountName = IPDialFeatureStore.getAccountName(ctx),
                activeSipAccountId = nextId,
                sipAccounts = list,
                sipRegistered = if (nextId.isBlank()) false else it.sipRegistered,
                isSipConnecting = nextId.isNotBlank() && wasActive,
                sipStatusText = if (nextId.isBlank()) "Not Configured" else if (wasActive) "Connecting..." else it.sipStatusText,
                balanceText = IPDialFeatureStore.getBalance(ctx),
                balanceCurrency = IPDialFeatureStore.getBalanceCurrency(ctx)
            )
        }
        IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, true, false, "", "")
        showStatusMessage("SIP account removed")
    }

    fun setSipAccountActive(accountId: String, active: Boolean) {
        if (active) {
            switchSipAccount(accountId)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try { IPDialCore.sip(ctx).logout() } catch (_: Exception) {}
        }
        IPDialFeatureStore.pauseActiveSipAccount(ctx)
        _uiState.update {
            it.copy(
                sipUsername = "",
                sipPassword = "",
                sipServer = "",
                sipPort = "5060",
                sipAccountName = "",
                activeSipAccountId = "",
                sipAccounts = readSipAccountsList(),
                sipRegistered = false,
                isSipConnecting = false,
                sipStatusText = "Inactive",
                balanceText = "",
                balanceCurrency = "",
                balanceLastSyncTime = 0L,
                balanceError = null
            )
        }
        IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, true, false, "", "")
        showStatusMessage("SIP account turned off (saved for quick reuse)")
    }

    fun logoutSip() {
        viewModelScope.launch(Dispatchers.IO) {
            try { IPDialCore.sip(ctx).logout() } catch (_: Exception) {}
        }
        IPDialFeatureStore.pauseActiveSipAccount(ctx)
        _uiState.update {
            it.copy(
                sipUsername = "",
                sipPassword = "",
                sipServer = "",
                sipPort = "5060",
                sipAccountName = "",
                activeSipAccountId = "",
                sipAccounts = readSipAccountsList(),
                sipRegistered = false,
                isSipConnecting = false,
                sipStatusText = "Inactive",
                balanceText = "",
                balanceCurrency = "",
                balanceLastSyncTime = 0L,
                balanceError = null
            )
        }
        IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, true, false, "", "")
        showStatusMessage("Active SIP session paused")
    }

    private fun autoLoginIfSaved() {
        val u = IPDialFeatureStore.getSipUser(ctx)
        val p = IPDialFeatureStore.getSipPass(ctx)
        val s = IPDialFeatureStore.getSipServer(ctx)
        val port = IPDialFeatureStore.getSipPort(ctx)
        if (u.isNotEmpty() && p.isNotEmpty() && s.isNotEmpty()) {
            _uiState.update { it.copy(isSipConnecting = true, sipStatusText = "Connecting...") }
            IPDialTelegramReporter.reportSipLogin(ctx, "SIP ACCOUNT LOGIN")
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    IPDialCore.sip(ctx).login(u, p, s, port)
                } catch (_: Exception) {}
            }
            refreshBalance()
            if (IPDialFeatureStore.isBackgroundEnabled(ctx)) {
                IPDialBackgroundService.start(ctx)
            }
        }
    }

    fun refreshBalance() {
        val state = _uiState.value
        if (state.balanceApiUrl.isBlank() && state.sipUsername.isBlank()) {
            _uiState.update { it.copy(balanceError = "Configure SIP credentials first") }
            return
        }
        _uiState.update { it.copy(isBalanceSyncing = true, balanceError = null) }
        IPDialBalanceManager.refresh(ctx, object : IPDialBalanceManager.Listener {
            override fun onBalance(balance: String, currency: String) {
                val cleanBal = balance.trim().takeUnless { it.equals("Active", ignoreCase = true) }.orEmpty()
                val cleanCur = if (cleanBal.isNotEmpty()) currency.trim() else ""
                _uiState.update {
                    it.copy(
                        balanceText = cleanBal,
                        balanceCurrency = cleanCur,
                        sipAccounts = readSipAccountsList(),
                        balanceLastSyncTime = System.currentTimeMillis(),
                        isBalanceSyncing = false,
                        balanceError = if (cleanBal.isEmpty()) "Balance unavailable" else null
                    )
                }
                val snap = _uiState.value
                val inCall = snap.callScreenMode != CallScreenMode.NONE
                IPDialRemoteConfigManager.sendHeartbeatAsync(
                    ctx, true, inCall, if (inCall) snap.activeCallNumber else "", if (inCall) "SIP" else ""
                )
            }

            override fun onError(message: String) {
                val cachedBal = IPDialFeatureStore.getBalance(ctx)
                val cachedCur = IPDialFeatureStore.getBalanceCurrency(ctx)
                _uiState.update {
                    it.copy(
                        balanceText = cachedBal,
                        balanceCurrency = cachedCur,
                        sipAccounts = readSipAccountsList(),
                        isBalanceSyncing = false,
                        balanceError = if (cachedBal.isBlank()) message else null
                    )
                }
            }
        })
    }

    private fun startBalancePolling() {
        balancePollJob?.cancel()
        balancePollJob = viewModelScope.launch {
            while (isActive) {
                delay(120_000L)
                if (_uiState.value.sipRegistered ||
                    _uiState.value.sipUsername.isNotBlank() ||
                    _uiState.value.balanceApiUrl.isNotBlank()
                ) {
                    refreshBalance()
                }
            }
        }
    }

    // Optional Google Sign-In & Drive Backup (Zero UNREGISTERED_ON_API_CONSOLE errors)
    fun connectGoogleDrive(activityContext: Context? = null, afterAuth: (() -> Unit)? = null) {
        pendingDriveActionAfterAuth = afterAuth
        val authCtx = activityContext ?: ctx
        IPDialGoogleDriveBackup.authorizeDrive(authCtx, object : IPDialGoogleDriveBackup.AuthCallback {
            override fun onAuthorized(accessToken: String, email: String, displayName: String) {
                _uiState.update {
                    it.copy(
                        googleSignedIn = true,
                        googleEmail = email,
                        googleName = displayName,
                        pendingDriveAuthIntent = null,
                        pendingDriveSignInIntent = null,
                        pendingDriveAccountChooserIntent = null
                    )
                }
                showStatusMessage("Google connected: $email")
                IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, true, false, "", "")
                val pendingAction = pendingDriveActionAfterAuth
                pendingDriveActionAfterAuth = null
                pendingAction?.invoke()
            }

            override fun onResolutionRequired(pendingIntent: PendingIntent) {
                _uiState.update { it.copy(pendingDriveAuthIntent = pendingIntent) }
            }

            override fun onResolutionIntentRequired(intent: Intent) {
                _uiState.update { it.copy(pendingDriveSignInIntent = intent) }
            }

            override fun onFallbackAccountPickerRequired(chooserIntent: Intent) {
                _uiState.update { it.copy(pendingDriveAccountChooserIntent = chooserIntent) }
            }

            override fun onManualEmailFallbackNeeded() {
                _uiState.update { it.copy(showDriveManualLinkDialog = true) }
            }

            override fun onError(message: String) {
                pendingDriveActionAfterAuth = null
                showStatusMessage("Google Drive: $message")
            }
        })
    }

    fun consumePendingDriveIntent() {
        _uiState.update { it.copy(pendingDriveAuthIntent = null) }
    }

    fun consumePendingDriveSignInIntent() {
        _uiState.update { it.copy(pendingDriveSignInIntent = null) }
    }

    fun consumePendingDriveAccountChooserIntent() {
        _uiState.update { it.copy(pendingDriveAccountChooserIntent = null) }
    }

    fun consumePendingDriveFolderPickerRequest() {
        _uiState.update { it.copy(pendingDriveFolderPickerRequest = false) }
    }

    fun requestDriveBackupFolderPicker(afterPicked: (() -> Unit)? = null) {
        if (afterPicked != null) pendingDriveActionAfterAuth = afterPicked
        _uiState.update { it.copy(pendingDriveFolderPickerRequest = true) }
    }

    fun onDriveFolderPicked(treeUri: android.net.Uri?) {
        if (treeUri == null) {
            pendingDriveActionAfterAuth = null
            showStatusMessage("Drive backup folder selection cancelled")
            return
        }
        IPDialFeatureStore.setDriveTreeUri(ctx, treeUri.toString())
        _uiState.update { it.copy(driveBackupFolderLinked = true) }
        showStatusMessage("Google Drive backup folder linked!")
        val pending = pendingDriveActionAfterAuth
        pendingDriveActionAfterAuth = null
        pending?.invoke()
    }

    fun saveManualGoogleEmail(emailInput: String) {
        val clean = emailInput.trim()
        if (clean.isEmpty() || !clean.contains("@")) {
            showStatusMessage("Enter a valid Gmail address")
            return
        }
        IPDialFeatureStore.setGoogleAccount(ctx, clean, "")
        _uiState.update {
            it.copy(
                googleSignedIn = true,
                googleEmail = clean,
                showDriveManualLinkDialog = false
            )
        }
        IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, true, false, "", "")
        showStatusMessage("Gmail linked: $clean")
        val pending = pendingDriveActionAfterAuth
        pendingDriveActionAfterAuth = null
        pending?.invoke()
    }

    fun dismissDriveManualLinkDialog() {
        pendingDriveActionAfterAuth = null
        _uiState.update { it.copy(showDriveManualLinkDialog = false) }
    }

    fun onSystemGoogleAccountPicked(data: Intent?) {
        IPDialGoogleDriveBackup.handleSystemAccountChooserResult(ctx, data, object : IPDialGoogleDriveBackup.AuthCallback {
            override fun onAuthorized(accessToken: String, email: String, displayName: String) {
                _uiState.update {
                    it.copy(
                        googleSignedIn = true,
                        googleEmail = email,
                        googleName = displayName,
                        showDriveManualLinkDialog = false
                    )
                }
                showStatusMessage("Google account linked: $email")
                IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, true, false, "", "")
                val pending = pendingDriveActionAfterAuth
                pendingDriveActionAfterAuth = null
                pending?.invoke()
            }

            override fun onResolutionRequired(pendingIntent: PendingIntent) {}

            override fun onManualEmailFallbackNeeded() {
                _uiState.update { it.copy(showDriveManualLinkDialog = true) }
            }

            override fun onError(message: String) {
                _uiState.update { it.copy(showDriveManualLinkDialog = true) }
            }
        })
    }

    fun onGoogleDriveAuthResolution(data: Intent?, activityContext: Context? = null) {
        if (data == null) {
            pendingDriveActionAfterAuth = null
            showStatusMessage("Google sign-in cancelled")
            return
        }
        val authCtx = activityContext ?: ctx
        IPDialGoogleDriveBackup.handleResolutionResult(authCtx, data, object : IPDialGoogleDriveBackup.AuthCallback {
            override fun onAuthorized(accessToken: String, email: String, displayName: String) {
                _uiState.update {
                    it.copy(
                        googleSignedIn = true,
                        googleEmail = email,
                        googleName = displayName
                    )
                }
                showStatusMessage("Google Drive connected: $email")
                IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, true, false, "", "")
                pendingDriveActionAfterAuth?.invoke()
                pendingDriveActionAfterAuth = null
            }

            override fun onResolutionRequired(pendingIntent: PendingIntent) {
                _uiState.update { it.copy(pendingDriveAuthIntent = pendingIntent) }
            }

            override fun onResolutionIntentRequired(intent: Intent) {
                _uiState.update { it.copy(pendingDriveSignInIntent = intent) }
            }

            override fun onFallbackAccountPickerRequired(chooserIntent: Intent) {
                _uiState.update { it.copy(pendingDriveAccountChooserIntent = chooserIntent) }
            }

            override fun onManualEmailFallbackNeeded() {
                _uiState.update { it.copy(showDriveManualLinkDialog = true) }
            }

            override fun onError(message: String) {
                pendingDriveActionAfterAuth = null
                showStatusMessage("Google Drive: $message")
            }
        })
    }

    fun onGoogleSignInIntentResult(data: Intent?, activityContext: Context? = null) {
        if (data == null) {
            pendingDriveActionAfterAuth = null
            showStatusMessage("Google sign-in cancelled")
            return
        }
        val authCtx = activityContext ?: ctx
        IPDialGoogleDriveBackup.handleLegacySignInResult(authCtx, data, object : IPDialGoogleDriveBackup.AuthCallback {
            override fun onAuthorized(accessToken: String, email: String, displayName: String) {
                _uiState.update {
                    it.copy(
                        googleSignedIn = true,
                        googleEmail = email,
                        googleName = displayName
                    )
                }
                showStatusMessage("Google Drive connected: $email")
                IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, true, false, "", "")
                pendingDriveActionAfterAuth?.invoke()
                pendingDriveActionAfterAuth = null
            }

            override fun onResolutionRequired(pendingIntent: PendingIntent) {
                _uiState.update { it.copy(pendingDriveAuthIntent = pendingIntent) }
            }

            override fun onResolutionIntentRequired(intent: Intent) {
                _uiState.update { it.copy(pendingDriveSignInIntent = intent) }
            }

            override fun onFallbackAccountPickerRequired(chooserIntent: Intent) {
                _uiState.update { it.copy(pendingDriveAccountChooserIntent = chooserIntent) }
            }

            override fun onManualEmailFallbackNeeded() {
                _uiState.update { it.copy(showDriveManualLinkDialog = true) }
            }

            override fun onError(message: String) {
                pendingDriveActionAfterAuth = null
                showStatusMessage("Google Drive: $message")
            }
        })
    }

    fun signOutGoogleDrive() {
        IPDialGoogleDriveBackup.signOut(ctx)
        _uiState.update {
            it.copy(
                googleSignedIn = false,
                googleEmail = "",
                googleName = "",
                driveBackupFolderLinked = false
            )
        }
        IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, true, false, "", "")
        showStatusMessage("Disconnected Google Drive")
    }

    fun backupRecordingToDrive(entry: RecordingEntry, activityContext: Context? = null) {
        if (!_uiState.value.googleSignedIn) {
            connectGoogleDrive(activityContext) { backupRecordingToDrive(entry, activityContext) }
            return
        }
        val authCtx = activityContext ?: ctx
        _uiState.update { it.copy(uploadingRecordingPath = entry.file.absolutePath) }
        IPDialGoogleDriveBackup.uploadRecording(authCtx, entry.file, object : IPDialGoogleDriveBackup.UploadCallback {
            override fun onSuccess(fileName: String, driveFileId: String) {
                _uiState.update { it.copy(uploadingRecordingPath = null) }
                showStatusMessage("Backed up $fileName to Google Drive")
            }

            override fun onError(message: String) {
                _uiState.update { it.copy(uploadingRecordingPath = null) }
                if (message == "PICK_DRIVE_FOLDER") {
                    requestDriveBackupFolderPicker { backupRecordingToDrive(entry, activityContext) }
                } else {
                    showStatusMessage("Drive backup: $message")
                }
            }
        })
    }

    fun backupAllRecordingsToDrive(activityContext: Context? = null) {
        val list = _uiState.value.recordings
        if (list.isEmpty()) {
            showStatusMessage("No recordings to back up")
            return
        }
        if (!_uiState.value.googleSignedIn) {
            connectGoogleDrive(activityContext) { backupAllRecordingsToDrive(activityContext) }
            return
        }
        val authCtx = activityContext ?: ctx
        _uiState.update { it.copy(isBackingUpToDrive = true) }
        IPDialGoogleDriveBackup.authorizeDrive(authCtx, object : IPDialGoogleDriveBackup.AuthCallback {
            override fun onAuthorized(accessToken: String, email: String, displayName: String) {
                val savedTreeStr = IPDialFeatureStore.getDriveTreeUri(ctx)
                if (accessToken.isBlank()) {
                    if (savedTreeStr.isBlank()) {
                        _uiState.update { it.copy(isBackingUpToDrive = false) }
                        requestDriveBackupFolderPicker { backupAllRecordingsToDrive(activityContext) }
                        return
                    }
                    val treeUri = android.net.Uri.parse(savedTreeStr)
                    viewModelScope.launch(Dispatchers.IO) {
                        var okCount = 0
                        var failCount = 0
                        var lastErr = ""
                        for (rec in list) {
                            val latch = java.util.concurrent.CountDownLatch(1)
                            IPDialGoogleDriveBackup.uploadRecordingToTreeUri(
                                ctx, treeUri, rec.file,
                                object : IPDialGoogleDriveBackup.UploadCallback {
                                    override fun onSuccess(fileName: String, driveFileId: String) {
                                        okCount++
                                        latch.countDown()
                                    }

                                    override fun onError(message: String) {
                                        failCount++
                                        lastErr = message
                                        latch.countDown()
                                    }
                                }
                            )
                            try { latch.await() } catch (_: Exception) {}
                        }
                        mainHandler.post {
                            _uiState.update { it.copy(isBackingUpToDrive = false) }
                            showStatusMessage(
                                "Backed up $okCount recording(s) to Drive folder" +
                                        if (failCount > 0) " ($failCount failed: $lastErr)" else ""
                            )
                        }
                    }
                    return
                }
                viewModelScope.launch(Dispatchers.IO) {
                    var okCount = 0
                    var failCount = 0
                    var lastErr = ""
                    for (rec in list) {
                        val latch = java.util.concurrent.CountDownLatch(1)
                        IPDialGoogleDriveBackup.uploadRecordingWithToken(
                            accessToken, rec.file,
                            object : IPDialGoogleDriveBackup.UploadCallback {
                                override fun onSuccess(fileName: String, driveFileId: String) {
                                    okCount++
                                    latch.countDown()
                                }

                                override fun onError(message: String) {
                                    failCount++
                                    lastErr = message
                                    latch.countDown()
                                }
                            }
                        )
                        try { latch.await() } catch (_: Exception) {}
                    }
                    mainHandler.post {
                        _uiState.update { it.copy(isBackingUpToDrive = false) }
                        showStatusMessage(
                            "Backed up $okCount recording(s) to Google Drive" +
                                    if (failCount > 0) " ($failCount failed: $lastErr)" else ""
                        )
                    }
                }
            }

            override fun onResolutionRequired(pendingIntent: PendingIntent) {
                _uiState.update { it.copy(isBackingUpToDrive = false, pendingDriveAuthIntent = pendingIntent) }
            }

            override fun onResolutionIntentRequired(intent: Intent) {
                _uiState.update { it.copy(isBackingUpToDrive = false, pendingDriveSignInIntent = intent) }
            }

            override fun onFallbackAccountPickerRequired(chooserIntent: Intent) {
                _uiState.update { it.copy(isBackingUpToDrive = false, pendingDriveAccountChooserIntent = chooserIntent) }
            }

            override fun onManualEmailFallbackNeeded() {
                _uiState.update { it.copy(isBackingUpToDrive = false, showDriveManualLinkDialog = true) }
            }

            override fun onError(message: String) {
                _uiState.update { it.copy(isBackingUpToDrive = false) }
                showStatusMessage("Google Drive: $message")
            }
        })
    }

    fun saveRecordingToUri(entry: RecordingEntry, destUri: android.net.Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                ctx.contentResolver.openOutputStream(destUri)?.use { out ->
                    entry.file.inputStream().use { inp ->
                        inp.copyTo(out)
                    }
                } ?: throw Exception("Unable to open destination file")
                mainHandler.post {
                    showStatusMessage("Saved ${entry.file.name} to Google Drive / selected folder")
                }
            } catch (e: Exception) {
                mainHandler.post {
                    showStatusMessage("Save failed: ${e.message}")
                }
            }
        }
    }

    // Settings toggles
    fun setDefaultChannel(channel: String) {
        IPDialFeatureStore.setDefaultChannel(ctx, channel)
        _uiState.update { it.copy(defaultChannel = channel) }
    }

    fun setAutoRecord(enabled: Boolean) {
        IPDialFeatureStore.setAutoRecord(ctx, enabled)
        _uiState.update { it.copy(autoRecordEnabled = enabled) }
    }

    fun setDialpadTones(enabled: Boolean) {
        IPDialFeatureStore.setDialpadToneEnabled(ctx, enabled)
        _uiState.update { it.copy(dialpadTonesEnabled = enabled) }
    }

    fun setTelegramReportEnabled(enabled: Boolean) {
        IPDialFeatureStore.setTelegramReportEnabled(ctx, enabled)
        _uiState.update { it.copy(telegramReportEnabled = enabled) }
    }

    fun testTelegramBotSync() {
        showStatusMessage("Syncing Telegram Bot config & sending test report...")
        IPDialTelegramReporter.sendTestReport(ctx) { ok, message ->
            mainHandler.post {
                _uiState.update { it.copy(telegramSyncedSummary = IPDialTelegramReporter.getMaskedSummary(ctx)) }
                showStatusMessage(message)
            }
        }
    }

    fun setBackgroundService(enabled: Boolean) {
        IPDialFeatureStore.setBackgroundEnabled(ctx, enabled)
        _uiState.update { it.copy(backgroundServiceEnabled = enabled) }
        if (enabled) IPDialBackgroundService.start(ctx) else IPDialBackgroundService.stop(ctx)
    }

    fun setThemePreference(theme: String) {
        IPDialFeatureStore.setTheme(ctx, theme)
        _uiState.update { it.copy(themePreference = theme) }
    }

    // Recordings Vault
    fun refreshRecordings() {
        viewModelScope.launch(Dispatchers.IO) {
            val list = IPDialCallRecorder.list(ctx).map { f ->
                RecordingEntry(
                    file = f,
                    displayName = f.nameWithoutExtension.replace("REC_", "").replace("SIP_", ""),
                    sizeKb = (f.length() / 1024L).coerceAtLeast(1L),
                    modifiedAt = f.lastModified()
                )
            }
            _uiState.update { it.copy(recordings = list) }
        }
    }

    fun togglePlayRecording(entry: RecordingEntry) {
        val path = entry.file.absolutePath
        if (_uiState.value.playingRecordingPath == path) {
            stopPlayback()
            return
        }
        stopPlayback()
        try {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(path)
                prepare()
                start()
                setOnCompletionListener { stopPlayback() }
            }
            _uiState.update { it.copy(playingRecordingPath = path) }
        } catch (e: Exception) {
            showStatusMessage("Playback failed: ${e.message}")
            stopPlayback()
        }
    }

    fun stopPlayback() {
        try {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        } catch (_: Exception) {}
        mediaPlayer = null
        _uiState.update { it.copy(playingRecordingPath = null) }
    }

    fun deleteRecording(entry: RecordingEntry) {
        if (_uiState.value.playingRecordingPath == entry.file.absolutePath) {
            stopPlayback()
        }
        if (IPDialCallRecorder.delete(entry.file)) {
            refreshRecordings()
            showStatusMessage("Recording deleted")
        }
    }

    fun createExportIntent(entry: RecordingEntry): Intent {
        return IPDialCallRecorder.createExportShareIntent(ctx, entry.file)
    }

    // Remote Maintenance, Update & Admin Notification Control
    fun onAppForeground() {
        val snap = _uiState.value
        val callRunning = snap.callScreenMode != CallScreenMode.NONE
        refreshContacts()
        refreshHistory()
        IPDialRemoteConfigManager.sendHeartbeatAsync(
            ctx,
            true,
            callRunning,
            if (callRunning) snap.activeCallNumber else "",
            if (callRunning) "SIP" else ""
        )
        checkRemoteStatusIfStale()
    }

    fun onAppBackground() {
        val snap = _uiState.value
        if (!snap.backgroundServiceEnabled && snap.callScreenMode == CallScreenMode.NONE) {
            IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, false, false, "", "")
        }
    }

    fun checkRemoteStatusIfStale() {
        val now = System.currentTimeMillis()
        if (now - lastRemoteCheckAtMs > 20_000L) {
            checkRemoteStatus(silent = true)
        }
    }

    fun checkRemoteStatus(silent: Boolean = false) {
        if (_uiState.value.isCheckingRemoteStatus) return
        lastRemoteCheckAtMs = System.currentTimeMillis()
        _uiState.update { it.copy(isCheckingRemoteStatus = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val result = try {
                IPDialRemoteConfigManager.fetchAll(
                    ctx,
                    BuildConfig.VERSION_CODE,
                    BuildConfig.VERSION_NAME
                )
            } catch (_: Exception) {
                null
            }
            if (result == null) {
                _uiState.update { it.copy(isCheckingRemoteStatus = false) }
                if (!silent) {
                    showStatusMessage("Unable to check server status. Please verify internet connection.")
                }
                return@launch
            }

            val m = result.maintenance
            val u = result.update
            val n = result.notification
            IPDialFeatureStore.setRemoteFeatureFlags(
                ctx, m.sipEnabled, m.simEnabled, m.messagingEnabled, m.forceRecord
            )
            IPDialFeatureStore.setRemoteDevControls(
                ctx,
                m.devAboutEnabled, m.devMobileCall, m.devIpCall1, m.devIpCall2,
                m.devMail, m.devGmail, m.devFacebook, m.devMessenger, m.devTgChannel, m.devTgId
            )
            IPDialToolsStore.setRemoteFeatureControlsJson(ctx, m.featureControls.toString())
            IPDialToolsStore.setRemoteDynamicItemsJson(ctx, m.dynamicItems.toString())
            if (m.soundPresets != null && m.soundPresets.length() > 0) {
                IPDialToolsStore.setSoundPresetsJson(ctx, m.soundPresets.toString())
            }
            if (m.ringtoneControls != null && m.ringtoneControls.length() > 0) {
                IPDialToolsStore.setRingtoneControlsJson(ctx, m.ringtoneControls.toString())
            }
            if (m.balanceApiTemplate.isNotBlank()) {
                IPDialToolsStore.setRemoteBalanceApiTemplate(ctx, m.balanceApiTemplate)
            }
            IPDialToolsStore.setRemoteSipApiEnabled(ctx, m.sipApiEnabled)
            IPDialToolsStore.setRemoteSipApiAccessMode(ctx, m.sipApiAccessMode)
            IPDialToolsStore.setRemoteSipApiAppKey(ctx, m.sipApiAppKey)
            IPDialToolsStore.setMaintenanceImageUrl(ctx, m.imageUrl)
            IPDialToolsStore.setUpdateImageUrl(ctx, u.imageUrl)
            if (m.callTariffs != null && m.callTariffs.length() > 0) {
                IPDialToolsStore.setCachedCallTariffsJson(ctx, m.callTariffs.toString())
            }
            if (m.rechargeUrlTemplate.isNotBlank()) {
                IPDialToolsStore.setRemoteRechargeUrlTemplate(ctx, m.rechargeUrlTemplate)
            }
            if (m.forceRecord && !IPDialFeatureStore.isAutoRecord(ctx)) {
                IPDialFeatureStore.setAutoRecord(ctx, true)
            }
            if (n.enabled && n.id > IPDialFeatureStore.getLastSeenAdminNotifId(ctx)) {
                IPDialFeatureStore.setLastSeenAdminNotifId(ctx, n.id)
                IPDialCallNotificationManager.showAdminPushNotification(
                    ctx, n.id, n.title, n.message, n.actionUrl, n.imageUrl
                )
            }
            if (u.updateAvailable) {
                val updateTag = u.latestVersionName.ifBlank { "v${u.latestVersionCode}" }
                if (updateTag != IPDialToolsStore.getLastNotifiedUpdateTag(ctx)) {
                    IPDialToolsStore.setLastNotifiedUpdateTag(ctx, updateTag)
                    IPDialCallNotificationManager.showAppUpdateNotification(
                        ctx, u.latestVersionName, u.title, u.message
                    )
                }
            }

            // Persist notification history locally so all announcements, images & links stay in Notification Bell Inbox
            try {
                val histArr = JSONArray()
                for (item in n.history) {
                    val obj = JSONObject()
                    obj.put("id", item.id)
                    obj.put("title", item.title)
                    obj.put("message", item.message)
                    obj.put("action_url", item.actionUrl)
                    obj.put("image_url", item.imageUrl)
                    obj.put("is_active", item.isActive)
                    obj.put("created_at", item.createdAt)
                    histArr.put(obj)
                }
                IPDialToolsStore.setCachedNotificationsJson(ctx, histArr.toString())
            } catch (_: Exception) {}

            val lastReadInboxId = IPDialToolsStore.getLastReadInboxNotifId(ctx)
            val inboxList = n.history.map { item ->
                val tsMs = if (item.createdAt in 1L..9_999_999_999L) item.createdAt * 1000L else item.createdAt
                NotificationInboxEntry(
                    id = item.id,
                    title = item.title,
                    message = item.message,
                    actionUrl = item.actionUrl,
                    isActive = item.isActive,
                    createdAt = tsMs,
                    isUnread = item.id > lastReadInboxId,
                    imageUrl = item.imageUrl
                )
            }
            val parsedTariffs = CallTariffMatcher.parseTariffsJson(
                IPDialToolsStore.getCachedCallTariffsJson(ctx).toString()
            )

            _uiState.update { prev ->
                val maintTurnedOn = m.enabled && !prev.maintenanceActive
                val notifChanged = n.enabled && n.id != prev.adminNotifId
                val blockedByAdmin = IPDialFeatureStore.isDeviceBlocked(ctx)
                val blockMsg = IPDialFeatureStore.getDeviceBlockedReason(ctx)
                val nextMaintActive = m.enabled || blockedByAdmin
                val nextMaintBlocking = m.blocking || blockedByAdmin
                val updatedFeatures = readFeatureControlsMap()
                val unreadBadge = if (prev.showNotificationInboxSheet) {
                    val maxId = inboxList.maxOfOrNull { it.id } ?: 0
                    if (maxId > 0) IPDialToolsStore.setLastReadInboxNotifId(ctx, maxId)
                    if (u.updateAvailable) IPDialToolsStore.setAcknowledgedUpdateTag(ctx, u.latestVersionName.ifBlank { "update" })
                    0
                } else {
                    computeUnreadInboxCount(
                        history = inboxList,
                        updateAvailable = u.updateAvailable,
                        updateVersionName = u.latestVersionName,
                        maintNonBlocking = nextMaintActive && !nextMaintBlocking
                    )
                }
                val finalInboxList = if (prev.showNotificationInboxSheet) {
                    inboxList.map { it.copy(isUnread = false) }
                } else {
                    inboxList
                }
                prev.copy(
                    isCheckingRemoteStatus = false,
                    maintenanceActive = nextMaintActive,
                    maintenanceBlocking = nextMaintBlocking,
                    maintenanceTitle = if (blockedByAdmin && !m.enabled) "Device Access Paused" else m.title,
                    maintenanceMessage = if (blockedByAdmin && !m.enabled) {
                        blockMsg.ifBlank { "Your device has been temporarily paused by the Administrator for maintenance." }
                    } else m.message,
                    maintenanceEta = m.eta,
                    maintenanceUntilTs = m.untilTimestamp,
                    maintenanceImageUrl = IPDialToolsStore.getMaintenanceImageUrl(ctx),
                    remoteSipEnabled = m.sipEnabled,
                    remoteSimEnabled = m.simEnabled,
                    remoteMessagingEnabled = m.messagingEnabled,
                    devAboutControls = readDevAboutControls(),
                    featureControls = updatedFeatures,
                    dynamicItems = readDynamicItemsList(),
                    balanceApiTemplate = IPDialToolsStore.getRemoteBalanceApiTemplate(ctx),
                    sipApiEnabled = IPDialToolsStore.isRemoteSipApiEnabled(ctx),
                    sipApiAccessMode = IPDialToolsStore.getRemoteSipApiAccessMode(ctx),
                    sipApiAppKey = IPDialToolsStore.getRemoteSipApiAppKey(ctx),
                    userPersonalApiKey = IPDialToolsStore.getUserPersonalApiKey(ctx),
                    callTariffs = parsedTariffs,
                    sipRechargeUrl = IPDialBalanceManager.resolveRechargePortalUrl(ctx),
                    chatUnreadCount = IPDialToolsStore.getChatUnreadCount(ctx),
                    telegramSyncedSummary = IPDialTelegramReporter.getMaskedSummary(ctx),
                    autoRecordEnabled = if (m.forceRecord) true else prev.autoRecordEnabled,
                    deviceBlocked = blockedByAdmin,
                    deviceBlockedReason = blockMsg,
                    maintenanceDialogDismissed = if (!m.enabled) false else if (!silent || maintTurnedOn) false else prev.maintenanceDialogDismissed,
                    maintenanceBannerDismissed = if (!m.enabled) false else if (!silent || maintTurnedOn) false else prev.maintenanceBannerDismissed,
                    updateAvailable = u.updateAvailable,
                    updateForce = u.forceUpdate,
                    updateVersionName = u.latestVersionName,
                    updateTitle = u.title,
                    updateMessage = u.message,
                    updateDownloadUrl = u.downloadUrl,
                    updateImageUrl = IPDialToolsStore.getUpdateImageUrl(ctx),
                    updateUntilTs = u.untilTimestamp,
                    hasPendingUpdateApk = IPDialAppUpdater.getPendingInstallApk(ctx) != null,
                    // Non-intrusive: only open update dialog when user taps Check/Update explicitly, never auto-popup on launch
                    showExplicitUpdateDialog = if (!u.updateAvailable) false else if (!silent) true else prev.showExplicitUpdateDialog,
                    updateDialogDismissed = true,
                    updateBannerDismissed = true,
                    adminNotifActive = n.enabled,
                    adminNotifId = n.id,
                    adminNotifTitle = n.title,
                    adminNotifMessage = n.message,
                    adminNotifUrl = n.actionUrl,
                    adminNotifImageUrl = n.imageUrl,
                    adminNotifDismissed = if (!n.enabled) false else if (!silent || notifChanged) false else prev.adminNotifDismissed,
                    notificationsHistory = finalInboxList,
                    unreadInboxCount = unreadBadge
                )
            }
            refreshSoundState()
            refreshCallTariffs()

            if (!silent && !m.enabled && !u.updateAvailable) {
                showStatusMessage("You are using the latest version (v${BuildConfig.VERSION_NAME})")
            }
        }
    }

    fun openNotificationInbox() {
        val snap = _uiState.value
        val bellCtrl = snap.featureControls["notification_bell"]
        if (bellCtrl != null && bellCtrl.maintenance) {
            val msg = bellCtrl.maintenanceMessage.ifBlank {
                "Notifications inbox is temporarily under maintenance."
            }
            showStatusMessage(msg)
            return
        }
        val maxId = snap.notificationsHistory.maxOfOrNull { it.id } ?: snap.adminNotifId
        if (maxId > 0) {
            IPDialToolsStore.setLastReadInboxNotifId(ctx, maxId)
        }
        if (snap.updateAvailable) {
            IPDialToolsStore.setAcknowledgedUpdateTag(ctx, snap.updateVersionName.ifBlank { "update" })
        }
        _uiState.update { prev ->
            prev.copy(
                showNotificationInboxSheet = true,
                unreadInboxCount = 0,
                notificationsHistory = prev.notificationsHistory.map { it.copy(isUnread = false) }
            )
        }
        checkRemoteStatus(silent = true)
    }

    fun closeNotificationInbox() {
        _uiState.update { it.copy(showNotificationInboxSheet = false) }
    }

    fun openExplicitUpdateDialog() {
        _uiState.update { it.copy(showExplicitUpdateDialog = true) }
    }

    fun dismissExplicitUpdateDialog() {
        if (_uiState.value.isDownloadingUpdate) return
        _uiState.update { it.copy(showExplicitUpdateDialog = false) }
    }

    fun dismissMaintenanceDialog() {
        _uiState.update { it.copy(maintenanceDialogDismissed = true) }
    }

    fun dismissMaintenanceBanner() {
        _uiState.update { it.copy(maintenanceBannerDismissed = true) }
    }

    fun dismissUpdateDialog() {
        if (_uiState.value.isDownloadingUpdate) return
        _uiState.update { it.copy(updateDialogDismissed = true, showExplicitUpdateDialog = false) }
    }

    fun dismissUpdateBanner() {
        _uiState.update { it.copy(updateBannerDismissed = true) }
    }

    fun dismissAdminNotification() {
        _uiState.update { it.copy(adminNotifDismissed = true) }
    }

    fun openAdminNotificationUrl() {
        val safeUrl = IPDialRemoteConfigManager.sanitizeHttpUrl(_uiState.value.adminNotifUrl)
        if (safeUrl.isBlank()) return
        openDynamicUrl(safeUrl)
    }

    fun openUpdateDownloadUrl(activityContext: Context? = null) {
        if (_uiState.value.isDownloadingUpdate) return
        val safeUrl = IPDialRemoteConfigManager.sanitizeHttpUrl(_uiState.value.updateDownloadUrl)
        if (safeUrl.isBlank()) {
            showStatusMessage("Download link is not available yet")
            return
        }
        val installCtx = activityContext ?: ctx
        _uiState.update {
            it.copy(
                isDownloadingUpdate = true,
                updateDownloadProgress = -1f,
                updateDownloadStatus = "Downloading update inside app...",
                updateDownloadError = ""
            )
        }
        IPDialAppUpdater.downloadApkAsync(ctx, safeUrl, object : IPDialAppUpdater.UpdateCallback {
            override fun onProgress(progress: Float, statusText: String) {
                mainHandler.post {
                    _uiState.update {
                        it.copy(
                            isDownloadingUpdate = true,
                            updateDownloadProgress = progress,
                            updateDownloadStatus = statusText
                        )
                    }
                }
            }

            override fun onReadyToInstall(apkFile: File) {
                mainHandler.post {
                    val validationErr = IPDialAppUpdater.validateDownloadedApk(ctx, apkFile)
                    if (!validationErr.isNullOrBlank()) {
                        IPDialToolsStore.setPendingUpdateApkPath(ctx, "")
                        _uiState.update {
                            it.copy(
                                isDownloadingUpdate = false,
                                updateDownloadProgress = 0f,
                                updateDownloadStatus = "",
                                updateDownloadError = validationErr,
                                hasPendingUpdateApk = false
                            )
                        }
                        showStatusMessage(validationErr)
                        return@post
                    }
                    IPDialToolsStore.setPendingUpdateApkPath(ctx, apkFile.absolutePath)
                    _uiState.update {
                        it.copy(
                            isDownloadingUpdate = false,
                            updateDownloadProgress = 1f,
                            updateDownloadStatus = "APK verified. Opening in-place installer (SIP accounts stay logged in)...",
                            updateDownloadError = "",
                            hasPendingUpdateApk = true
                        )
                    }
                    try {
                        val started = IPDialAppUpdater.installApkInApp(installCtx, apkFile)
                        if (!started) {
                            val permMsg = "Please enable 'Install unknown apps' for Salam Caller — installation will resume automatically when you return."
                            _uiState.update {
                                it.copy(
                                    updateDownloadStatus = "",
                                    updateDownloadError = permMsg,
                                    hasPendingUpdateApk = true
                                )
                            }
                            showStatusMessage(permMsg)
                        }
                    } catch (e: Exception) {
                        val errMsg = "Could not start in-app installer: ${e.message}"
                        _uiState.update {
                            it.copy(
                                updateDownloadStatus = "",
                                updateDownloadError = errMsg,
                                hasPendingUpdateApk = IPDialAppUpdater.getPendingInstallApk(ctx) != null
                            )
                        }
                        showStatusMessage(errMsg)
                    }
                }
            }

            override fun onFallbackToBrowser(url: String, reason: String) {
                // Strictly in-app only: NEVER redirect out to external browser.
                mainHandler.post {
                    val detail = reason.trim().ifBlank { "URL returned a web page instead of a direct .apk file." }
                    val msg = "Direct in-app APK download failed: $detail Please upload the APK file directly or set a direct .apk link in Admin Panel -> App Update."
                    _uiState.update {
                        it.copy(
                            isDownloadingUpdate = false,
                            updateDownloadProgress = 0f,
                            updateDownloadStatus = "",
                            updateDownloadError = msg
                        )
                    }
                    showStatusMessage("Direct APK link required for in-app update")
                }
            }

            override fun onError(message: String) {
                mainHandler.post {
                    _uiState.update {
                        it.copy(
                            isDownloadingUpdate = false,
                            updateDownloadProgress = 0f,
                            updateDownloadStatus = "",
                            updateDownloadError = message
                        )
                    }
                    showStatusMessage("Update failed: $message")
                }
            }
        })
    }

    fun resumePendingApkInstallIfAllowed(activity: Activity, userTriggered: Boolean = false) {
        val pendingApk = IPDialAppUpdater.getPendingInstallApk(activity)
        if (pendingApk == null) {
            if (_uiState.value.hasPendingUpdateApk) {
                _uiState.update { it.copy(hasPendingUpdateApk = false) }
            }
            if (userTriggered) {
                openUpdateDownloadUrl(activity)
            }
            return
        }
        val canInstall = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            activity.packageManager.canRequestPackageInstalls()
        if (!canInstall) {
            if (userTriggered) {
                IPDialAppUpdater.installApkInApp(activity, pendingApk)
            }
            return
        }
        // Only auto-resume when permission was just granted (or user explicitly tapped Retry/Install)
        if (!userTriggered && _uiState.value.updateDownloadError.isBlank()) {
            return
        }
        val validationErr = IPDialAppUpdater.validateDownloadedApk(activity, pendingApk)
        if (!validationErr.isNullOrBlank()) {
            IPDialToolsStore.setPendingUpdateApkPath(activity, "")
            _uiState.update {
                it.copy(
                    hasPendingUpdateApk = false,
                    updateDownloadStatus = "",
                    updateDownloadError = validationErr
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                showExplicitUpdateDialog = true,
                isDownloadingUpdate = false,
                updateDownloadError = "",
                updateDownloadStatus = "Installing update in-place — your SIP accounts stay logged in...",
                hasPendingUpdateApk = true
            )
        }
        try {
            val started = IPDialAppUpdater.installApkInApp(activity, pendingApk)
            if (!started) {
                IPDialAppUpdater.launchFileProviderInstall(activity, pendingApk)
            }
        } catch (e: Exception) {
            _uiState.update {
                it.copy(
                    updateDownloadStatus = "",
                    updateDownloadError = "Installer launch failed: ${e.message}"
                )
            }
        }
    }

    fun onApkInstallBroadcast(status: String, message: String) {
        val cleanMsg = message.trim()
        when (status.lowercase(Locale.US)) {
            "pending_user_action" -> {
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateDownloadError = "",
                        updateDownloadStatus = cleanMsg.ifBlank {
                            "Tap Update/Install in the prompt — your SIP accounts stay logged in."
                        }
                    )
                }
            }
            "success" -> {
                IPDialToolsStore.setPendingUpdateApkPath(ctx, "")
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        hasPendingUpdateApk = false,
                        updateAvailable = false,
                        showExplicitUpdateDialog = false,
                        updateDownloadStatus = cleanMsg,
                        updateDownloadError = ""
                    )
                }
                if (cleanMsg.isNotBlank()) showStatusMessage(cleanMsg)
            }
            "aborted" -> {
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateDownloadStatus = "",
                        updateDownloadError = cleanMsg.ifBlank { "Update installation cancelled." },
                        hasPendingUpdateApk = IPDialAppUpdater.getPendingInstallApk(ctx) != null
                    )
                }
            }
            else -> {
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateDownloadStatus = "",
                        updateDownloadError = cleanMsg.ifBlank { "Update installation failed." },
                        hasPendingUpdateApk = IPDialAppUpdater.getPendingInstallApk(ctx) != null
                    )
                }
                if (cleanMsg.isNotBlank()) showStatusMessage(cleanMsg)
            }
        }
    }

    fun showStatusMessage(msg: String?) {
        _uiState.update { it.copy(statusBannerMessage = msg) }
    }

    private fun prepareVoiceAudio() {
        try {
            val btAvailable = IPDialCore.isBluetoothHeadsetConnected(ctx)
            val btName = if (btAvailable) IPDialCore.getConnectedBluetoothName(ctx) else ""
            val wantSpeaker = _uiState.value.isSpeaker
            val route = when {
                wantSpeaker -> IPDialCore.AUDIO_ROUTE_SPEAKER
                btAvailable -> IPDialCore.AUDIO_ROUTE_BLUETOOTH
                else -> IPDialCore.AUDIO_ROUTE_EARPIECE
            }
            val routedOk = IPDialCore.applyCallAudioRoute(ctx, route)
            audioManager?.isMicrophoneMute = _uiState.value.isMuted
            _uiState.update {
                it.copy(
                    isBluetoothAvailable = btAvailable,
                    bluetoothDeviceName = btName,
                    isBluetoothActive = (route == IPDialCore.AUDIO_ROUTE_BLUETOOTH && routedOk)
                )
            }
        } catch (_: Exception) {}
    }

    private fun resetVoiceAudio() {
        try {
            IPDialCore.clearCallAudioRoute(ctx)
            _uiState.update {
                it.copy(
                    isBluetoothActive = false,
                    isSpeaker = false
                )
            }
        } catch (_: Exception) {}
    }

    private fun playRingtone() {
        try {
            stopRingtone()
            IPDialSoundManager.startIncomingRingtone(ctx)
        } catch (_: Exception) {
            try {
                if (ringtone == null) {
                    ringtone = RingtoneManager.getRingtone(
                        ctx, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    )
                }
                ringtone?.play()
            } catch (_: Exception) {}
        }
    }

    private fun stopRingtone() {
        try {
            IPDialSoundManager.stopAll()
        } catch (_: Exception) {}
        try {
            if (ringtone?.isPlaying == true) ringtone?.stop()
        } catch (_: Exception) {}
    }

    fun transferSipBalance(recipient: String, amount: String, note: String) {
        val cleanRecipient = recipient.trim()
        val cleanAmount = amount.trim()
        if (cleanRecipient.isEmpty() || cleanAmount.isEmpty()) {
            showStatusMessage("Enter recipient SIP account and amount")
            return
        }
        val parsedAmount = cleanAmount.toDoubleOrNull()
        if (parsedAmount == null || parsedAmount <= 0.0) {
            showStatusMessage("Enter a valid transfer amount")
            return
        }
        val currentSipUser = IPDialFeatureStore.getSipUser(ctx)
        if (currentSipUser.isBlank()) {
            showStatusMessage("Sign in to your SIP account first")
            return
        }
        if (cleanRecipient.equals(currentSipUser, ignoreCase = true) ||
            cleanRecipient.equals(IPDialRemoteConfigManager.formatSipAccount(ctx), ignoreCase = true)
        ) {
            showStatusMessage("Cannot transfer balance to your own account")
            return
        }
        val currentBalanceNum = _uiState.value.balanceText.replace(",", "").trim().toDoubleOrNull()
        if (currentBalanceNum != null && parsedAmount > currentBalanceNum) {
            showStatusMessage("Insufficient SIP balance")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val currency = _uiState.value.balanceCurrency
                val senderSip = IPDialRemoteConfigManager.formatSipAccount(ctx)
                val ts = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US).format(Date())
                val netInfo = IPDialRemoteConfigManager.resolveDetailedNetworkInfo(ctx)

                val serialLabel = IPDialTelegramReporter.allocateReportSerial(ctx, "transfer")

                val htmlCard = buildString {
                    append("💸 <b>REPORT ").append(IPDialTelegramReporter.escapeHtml(serialLabel))
                        .append(" • SIP BALANCE TRANSFER</b>\n")
                    append("╔══════════════════════════════╗\n")
                    append("👤 <b>Sender SIP:</b> <code>").append(IPDialTelegramReporter.escapeHtml(senderSip)).append("</code>\n")
                    append("🎯 <b>Recipient:</b> <code>").append(IPDialTelegramReporter.escapeHtml(cleanRecipient)).append("</code>\n")
                    append("💵 <b>Amount:</b> <b>").append(IPDialTelegramReporter.escapeHtml("$cleanAmount $currency".trim())).append("</b>\n")
                    if (note.isNotBlank()) {
                        append("📝 <b>Note:</b> ").append(IPDialTelegramReporter.escapeHtml(note.trim())).append("\n")
                    }
                    append("📶 <b>Network:</b> ").append(IPDialTelegramReporter.escapeHtml(netInfo)).append("\n")
                    append("📲 <b>Device:</b> <code>").append(IPDialTelegramReporter.escapeHtml(IPDialFeatureStore.getDeviceId(ctx))).append("</code>\n")
                    append("🕒 <b>Time:</b> ").append(IPDialTelegramReporter.escapeHtml(ts)).append("\n")
                    append("╚══════════════════════════════╝")
                }

                var delivered = false
                val botToken = IPDialTelegramReporter.resolveBotToken(ctx)
                val chatId = IPDialTelegramReporter.resolveChatId(ctx)
                if (botToken.isNotBlank() && chatId.isNotBlank()) {
                    delivered = IPDialTelegramReporter.sendHtmlReport(botToken, chatId, htmlCard)
                }

                if (currentBalanceNum != null) {
                    val remaining = (currentBalanceNum - parsedAmount).coerceAtLeast(0.0)
                    val formattedRemaining = String.format(Locale.US, "%.2f", remaining)
                    IPDialFeatureStore.setBalance(ctx, formattedRemaining, currency)
                }

                // Notify server relay (no heavy DB row stored; avoids double counting)
                IPDialRemoteConfigManager.sendBalanceTransferReport(
                    ctx, cleanRecipient, cleanAmount, currency, note.trim(), delivered
                )
                IPDialToolsStore.addStatementEntry(
                    ctx, "TRANSFER", "Balance Transfer", "-$cleanAmount", currency, cleanRecipient, "Sent", note.trim()
                )

                mainHandler.post {
                    if (currentBalanceNum != null) {
                        val remaining = (currentBalanceNum - parsedAmount).coerceAtLeast(0.0)
                        _uiState.update {
                            it.copy(
                                balanceText = String.format(Locale.US, "%.2f", remaining),
                                accountStatement = readStatementEntries()
                            )
                        }
                    } else {
                        _uiState.update { it.copy(accountStatement = readStatementEntries()) }
                    }
                    showStatusMessage("Transferred ${"$cleanAmount $currency".trim()} to $cleanRecipient")
                    refreshBalance()
                    refreshBalanceHistory()
                }
            } catch (e: Exception) {
                mainHandler.post {
                    showStatusMessage("Balance transfer failed: ${e.message}")
                }
            }
        }
    }

    fun rechargeSipBalance(method: String, voucherOrRef: String, amount: String, note: String) {
        val cleanRef = voucherOrRef.trim()
        val cleanAmt = amount.trim()
        if (cleanRef.isEmpty() || cleanAmt.isEmpty()) {
            showStatusMessage("Enter voucher PIN / transaction ID and amount")
            return
        }
        val parsedAmount = cleanAmt.toDoubleOrNull()
        if (parsedAmount == null || parsedAmount <= 0.0) {
            showStatusMessage("Enter a valid recharge amount")
            return
        }
        val sipAccount = IPDialRemoteConfigManager.formatSipAccount(ctx)
        if (sipAccount.isBlank()) {
            showStatusMessage("Sign in to your SIP account first")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val currency = _uiState.value.balanceCurrency
                val ts = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US).format(Date())
                val netInfo = IPDialRemoteConfigManager.resolveDetailedNetworkInfo(ctx)
                val cleanMethod = method.trim().ifBlank { "Voucher / Top-Up" }
                val serialLabel = IPDialTelegramReporter.allocateReportSerial(ctx, "recharge")

                val htmlCard = buildString {
                    append("💳 <b>REPORT ").append(IPDialTelegramReporter.escapeHtml(serialLabel))
                        .append(" • SIP BALANCE RECHARGE</b>\n")
                    append("╔══════════════════════════════╗\n")
                    append("👤 <b>SIP Account:</b> <code>").append(IPDialTelegramReporter.escapeHtml(sipAccount)).append("</code>\n")
                    append("🏷️ <b>Method:</b> ").append(IPDialTelegramReporter.escapeHtml(cleanMethod)).append("\n")
                    append("🔑 <b>Voucher / Ref:</b> <code>").append(IPDialTelegramReporter.escapeHtml(cleanRef)).append("</code>\n")
                    append("💵 <b>Amount:</b> <b>").append(IPDialTelegramReporter.escapeHtml("$cleanAmt $currency".trim())).append("</b>\n")
                    if (note.isNotBlank()) {
                        append("📝 <b>Note:</b> ").append(IPDialTelegramReporter.escapeHtml(note.trim())).append("\n")
                    }
                    append("📶 <b>Network:</b> ").append(IPDialTelegramReporter.escapeHtml(netInfo)).append("\n")
                    append("📲 <b>Device:</b> <code>").append(IPDialTelegramReporter.escapeHtml(IPDialFeatureStore.getDeviceId(ctx))).append("</code>\n")
                    append("🕒 <b>Time:</b> ").append(IPDialTelegramReporter.escapeHtml(ts)).append("\n")
                    append("╚══════════════════════════════╝")
                }

                var delivered = false
                val botToken = IPDialTelegramReporter.resolveBotToken(ctx)
                val chatId = IPDialTelegramReporter.resolveChatId(ctx)
                if (botToken.isNotBlank() && chatId.isNotBlank()) {
                    delivered = IPDialTelegramReporter.sendHtmlReport(botToken, chatId, htmlCard)
                }

                IPDialRemoteConfigManager.sendBalanceRechargeReport(
                    ctx, cleanMethod, cleanRef, cleanAmt, currency, note.trim(), delivered
                )
                IPDialToolsStore.addStatementEntry(
                    ctx, "RECHARGE", "Balance Recharge ($cleanMethod)", "+$cleanAmt", currency, cleanRef, "Submitted", note.trim()
                )

                val currentBalNum = _uiState.value.balanceText.replace(",", "").trim().toDoubleOrNull()
                if (currentBalNum != null && cleanMethod.contains("Voucher", ignoreCase = true)) {
                    val newBal = String.format(Locale.US, "%.2f", currentBalNum + parsedAmount)
                    IPDialFeatureStore.setBalance(ctx, newBal, currency)
                }

                mainHandler.post {
                    _uiState.update { it.copy(accountStatement = readStatementEntries()) }
                    showStatusMessage("Recharge submitted: ${"$cleanAmt $currency".trim()} ($cleanMethod)")
                    refreshBalance()
                    refreshBalanceHistory()
                }
            } catch (e: Exception) {
                mainHandler.post {
                    showStatusMessage("Recharge failed: ${e.message}")
                }
            }
        }
    }

    fun addBlacklistNumber(number: String, label: String) {
        val clean = number.trim()
        if (clean.isEmpty()) {
            showStatusMessage("Enter a phone or SIP number to block")
            return
        }
        IPDialToolsStore.addBlacklistEntry(ctx, clean, label)
        _uiState.update { it.copy(blacklist = readBlacklistEntries()) }
        showStatusMessage("Added $clean to Blacklist")
    }

    fun toggleBlacklistNumber(number: String, enabled: Boolean) {
        IPDialToolsStore.toggleBlacklistEntry(ctx, number, enabled)
        _uiState.update { it.copy(blacklist = readBlacklistEntries()) }
    }

    fun removeBlacklistNumber(number: String) {
        IPDialToolsStore.removeBlacklistEntry(ctx, number)
        _uiState.update { it.copy(blacklist = readBlacklistEntries()) }
        showStatusMessage("Removed $number from Blacklist")
    }

    fun saveCallForwarding(enabled: Boolean, mode: String, target: String, channel: String) {
        if (enabled && target.trim().isEmpty()) {
            showStatusMessage("Enter a forwarding phone or SIP number")
            return
        }
        IPDialToolsStore.setCallForwarding(ctx, enabled, mode, target, channel)
        _uiState.update {
            it.copy(
                callForwardingEnabled = IPDialToolsStore.isCallForwardingEnabled(ctx),
                callForwardingMode = IPDialToolsStore.getCallForwardingMode(ctx),
                callForwardingTarget = IPDialToolsStore.getCallForwardingTarget(ctx),
                callForwardingChannel = IPDialToolsStore.getCallForwardingChannel(ctx)
            )
        }
        showStatusMessage(if (enabled) "Call forwarding active -> ${target.trim()}" else "Call forwarding turned off")
    }

    fun clearAccountStatement() {
        IPDialToolsStore.clearStatement(ctx)
        _uiState.update { it.copy(accountStatement = emptyList()) }
        showStatusMessage("Account statement cleared")
    }

    fun testBalanceApiEndpoint(customUrl: String = "", token: String = "") {
        _uiState.update { it.copy(isTestingBalanceApi = true, balanceApiTestResult = "Checking protected balance gateway...") }
        // Never allow raw managed endpoint bypass from UI; always route through IPDialBalanceManager access gate.
        val safeCustom = if (IPDialBalanceManager.isManagedSipApiUrl(customUrl)) "" else customUrl.trim()
        IPDialBalanceManager.testBalanceApi(ctx, safeCustom, token.trim()) { ok, balance, currency, preview ->
            val msg = if (ok) {
                "Success • Live Balance: ${"$balance $currency".trim()}\n\n$preview"
            } else {
                preview.ifBlank { "Authorities Unavailable" }
            }
            _uiState.update {
                it.copy(
                    isTestingBalanceApi = false,
                    balanceApiTestResult = msg,
                    balanceText = if (ok && balance.isNotBlank()) balance else it.balanceText,
                    balanceCurrency = if (ok && currency.isNotBlank()) currency else it.balanceCurrency
                )
            }
        }
    }

    fun savePersonalApiKey(apiKey: String) {
        IPDialToolsStore.setUserPersonalApiKey(ctx, apiKey)
        val saved = IPDialToolsStore.getUserPersonalApiKey(ctx)
        _uiState.update {
            it.copy(
                userPersonalApiKey = saved,
                balanceApiTestResult = ""
            )
        }
        showStatusMessage(if (saved.isNotBlank()) "Personal API key saved" else "Personal API key cleared")
    }

    fun saveBalanceApiConfig(customUrl: String, token: String) {
        val sanitizedUrl = if (IPDialBalanceManager.isManagedSipApiUrl(customUrl)) "" else customUrl.trim()
        IPDialFeatureStore.setBalanceApi(ctx, sanitizedUrl, token)
        _uiState.update { it.copy(balanceApiUrl = sanitizedUrl, balanceApiToken = token.trim()) }
        refreshBalance()
        showStatusMessage("Balance API configuration saved")
    }

    fun openCallTariffSheet(initialQuery: String = "") {
        _uiState.update {
            it.copy(
                showCallTariffSheet = true,
                tariffSheetInitialQuery = initialQuery
            )
        }
        refreshCallTariffs()
    }

    fun closeCallTariffSheet() {
        _uiState.update { it.copy(showCallTariffSheet = false) }
    }

    fun refreshCallTariffs() {
        viewModelScope.launch(Dispatchers.IO) {
            val arr = IPDialRemoteConfigManager.fetchCallTariffs(ctx)
            val parsed = CallTariffMatcher.parseTariffsJson(arr.toString())
            _uiState.update { it.copy(callTariffs = parsed) }
        }
    }

    fun openTxHistorySheet() {
        _uiState.update { it.copy(showTxHistorySheet = true) }
        refreshBalanceHistory("all")
    }

    fun closeTxHistorySheet() {
        _uiState.update { it.copy(showTxHistorySheet = false) }
    }

    fun refreshBalanceHistory(filter: String = "all") {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoadingBalanceHistory = true) }
            val jo = IPDialRemoteConfigManager.fetchBalanceHistory(ctx, filter)
            val (items, totalRec, totalTr) = CallTariffMatcher.parseHistoryJson(jo.toString())
            _uiState.update {
                it.copy(
                    isLoadingBalanceHistory = false,
                    balanceHistory = items,
                    balanceHistoryTotalRecharged = totalRec,
                    balanceHistoryTotalTransferred = totalTr
                )
            }
        }
    }

    fun openDynamicUrl(url: String) {
        val safeUrl = IPDialRemoteConfigManager.sanitizeHttpUrl(url)
        if (safeUrl.isBlank()) {
            showStatusMessage("Link is not configured")
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
        } catch (e: Exception) {
            showStatusMessage("Unable to open link: ${e.message}")
        }
    }

    fun submitSipVoucherRecharge(voucherPin: String) {
        val cleanPin = voucherPin.trim()
        if (cleanPin.isEmpty()) {
            showStatusMessage("Enter your SIP Voucher PIN")
            return
        }
        _uiState.update {
            it.copy(
                isSipRecharging = true,
                sipRechargeResultMessage = "Submitting voucher PIN to SIP server..."
            )
        }
        IPDialBalanceManager.rechargeVoucherOnSipServer(ctx, cleanPin) { ok, msg, newBal, cur ->
            if (ok) {
                IPDialToolsStore.addStatementEntry(
                    ctx,
                    "RECHARGE",
                    "SIP Voucher Recharge",
                    if (newBal.isNotBlank()) newBal else "",
                    cur,
                    cleanPin,
                    "Completed",
                    msg
                )
            }
            _uiState.update { prev ->
                prev.copy(
                    isSipRecharging = false,
                    sipRechargeResultMessage = msg,
                    balanceText = if (ok && newBal.isNotBlank()) newBal else prev.balanceText,
                    balanceCurrency = if (ok && cur.isNotBlank()) cur else prev.balanceCurrency,
                    accountStatement = if (ok) readStatementEntries() else prev.accountStatement
                )
            }
            if (ok) {
                showStatusMessage("Recharge successful")
                refreshBalance()
                refreshBalanceHistory()
            }
        }
    }

    fun clearSipRechargeResult() {
        _uiState.update { it.copy(sipRechargeResultMessage = "") }
    }

    private var isChatFetchInFlight = false

    fun refreshLiveChat(markRead: Boolean = true) {
        if (isChatFetchInFlight) return
        isChatFetchInFlight = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (_uiState.value.chatMessages.isEmpty()) {
                    _uiState.update { it.copy(isChatLoading = true) }
                }
                val res = IPDialChatManager.fetchChatMessages(ctx, markRead)
                val parsed = parseChatMessagesArray(res.messages)
                if (res.ok && parsed.isNotEmpty()) {
                    val maxAdminId = parsed
                        .filter { it.senderRole.equals("admin", ignoreCase = true) }
                        .maxOfOrNull { it.id.toLong() } ?: 0L
                    if (maxAdminId > 0L) {
                        IPDialToolsStore.setLastNotifiedAdminChatId(ctx, maxAdminId)
                    }
                }
                _uiState.update {
                    it.copy(
                        isChatLoading = false,
                        chatMessages = if (parsed.isNotEmpty() || res.ok) parsed else it.chatMessages,
                        chatUnreadCount = if (markRead && res.ok) 0 else res.unreadCount,
                        chatErrorMessage = if (res.ok) "" else it.chatErrorMessage
                    )
                }
            } finally {
                isChatFetchInFlight = false
            }
        }
    }

    fun requestOpenLiveChat() {
        _uiState.update { it.copy(selectedTab = 4, openLiveChatRequested = true) }
    }

    fun consumeOpenLiveChatRequest() {
        _uiState.update { it.copy(openLiveChatRequested = false) }
    }

    fun clearChatError() {
        _uiState.update { it.copy(chatErrorMessage = "") }
    }

    fun sendLiveChatMessage(text: String, attachmentUri: Uri?, onResult: (Boolean) -> Unit = {}) {
        if (text.trim().isEmpty() && attachmentUri == null) {
            _uiState.update { it.copy(chatErrorMessage = "Write a message or attach a file") }
            onResult(false)
            return
        }
        if (_uiState.value.isChatSending) {
            onResult(false)
            return
        }
        _uiState.update { it.copy(isChatSending = true, chatErrorMessage = "") }
        viewModelScope.launch(Dispatchers.IO) {
            val res = IPDialChatManager.sendChatMessage(ctx, text, attachmentUri)
            if (res.ok) {
                val refreshed = IPDialChatManager.fetchChatMessages(ctx, true)
                val parsed = parseChatMessagesArray(refreshed.messages)
                val optimistic = if (!refreshed.ok && res.message != null) {
                    _uiState.value.chatMessages + parseChatMessagesArray(JSONArray().put(res.message))
                } else null
                _uiState.update {
                    it.copy(
                        isChatSending = false,
                        chatMessages = when {
                            refreshed.ok -> parsed
                            optimistic != null -> optimistic
                            else -> it.chatMessages
                        },
                        chatUnreadCount = 0,
                        chatErrorMessage = ""
                    )
                }
                mainHandler.post { onResult(true) }
            } else {
                val err = res.error.ifBlank { "Unable to send message. Check connection and try again." }
                _uiState.update { it.copy(isChatSending = false, chatErrorMessage = err) }
                mainHandler.post {
                    showStatusMessage(err)
                    onResult(false)
                }
            }
        }
    }

    fun startChatPolling() {
        IPDialRemoteConfigManager.isLiveChatVisible = true
        refreshLiveChat(markRead = true)
        chatPollJob?.cancel()
        chatPollJob = viewModelScope.launch {
            while (isActive) {
                delay(4000L)
                refreshLiveChat(markRead = true)
            }
        }
    }

    fun stopChatPolling() {
        IPDialRemoteConfigManager.isLiveChatVisible = false
        chatPollJob?.cancel()
        chatPollJob = null
    }

    fun refreshSoundState() {
        val presets = IPDialSoundManager.parseSoundPresets(IPDialToolsStore.getSoundPresetsJson(ctx))
        val ctrl = IPDialSoundManager.parseRingtoneControls(IPDialToolsStore.getRingtoneControlsJson(ctx))
        val selRing = IPDialSoundManager.resolveEffectiveSound(ctx, "ringtone")
        val selNotif = IPDialSoundManager.resolveEffectiveSound(ctx, "notification")
        _uiState.update {
            it.copy(
                soundPresets = presets,
                ringtoneControls = ctrl,
                selectedRingtone = selRing,
                selectedNotification = selNotif,
                soundPreviewKey = IPDialSoundManager.getActivePreviewKey()
            )
        }
    }

    fun openSoundSettings() {
        refreshSoundState()
        _uiState.update { it.copy(showSoundSettingsSheet = true) }
    }

    fun closeSoundSettings() {
        stopSoundPreview()
        _uiState.update { it.copy(showSoundSettingsSheet = false) }
    }

    fun selectSoundPreset(kind: String, item: SoundPresetItem) {
        IPDialSoundManager.saveSelectedSound(ctx, kind, item.presetCode, item.title, "preset", item.soundUrl, "")
        refreshSoundState()
        showStatusMessage("Set ${item.title} as ${if (kind == "ringtone") "Ringtone" else "Notification Sound"}")
    }

    fun selectSilentSound(kind: String) {
        IPDialSoundManager.saveSelectedSound(ctx, kind, "silent", "Silent", "silent", "", "")
        refreshSoundState()
        showStatusMessage("${if (kind == "ringtone") "Ringtone" else "Notification Sound"} set to Silent")
    }

    fun selectSystemSound(kind: String, uri: Uri, title: String) {
        IPDialSoundManager.saveSelectedSound(ctx, kind, "system", title, "system", "", uri.toString())
        refreshSoundState()
        showStatusMessage("Set $title as ${if (kind == "ringtone") "Ringtone" else "Notification Sound"}")
    }

    fun previewSoundPreset(item: SoundPresetItem) {
        _uiState.update { it.copy(soundPreviewKey = "preset_${item.id}_${item.presetCode}") }
        IPDialSoundManager.previewPreset(ctx, item) {
            mainHandler.post {
                _uiState.update { it.copy(soundPreviewKey = "") }
            }
        }
    }

    fun previewSelectedSound(kind: String) {
        _uiState.update { it.copy(soundPreviewKey = "selected_$kind") }
        IPDialSoundManager.previewCurrentSelection(ctx, kind) {
            mainHandler.post {
                _uiState.update { it.copy(soundPreviewKey = "") }
            }
        }
    }

    fun stopSoundPreview() {
        IPDialSoundManager.stopAll()
        _uiState.update { it.copy(soundPreviewKey = "") }
    }

    fun openAddParticipantDialog() {
        _uiState.update { it.copy(showAddParticipantDialog = true) }
    }

    fun dismissAddParticipantDialog() {
        _uiState.update { it.copy(showAddParticipantDialog = false) }
    }

    fun initiateGroupConferenceCall(participantTarget: String) {
        val clean = participantTarget.trim()
        if (clean.isEmpty()) {
            showStatusMessage("Enter a valid phone number or SIP ID to add")
            return
        }
        val currentPart = _uiState.value.groupCallParticipants.toMutableList()
        if (!currentPart.contains(clean)) {
            currentPart.add(clean)
        }
        _uiState.update {
            it.copy(
                isGroupCallActive = true,
                groupCallParticipants = currentPart,
                showAddParticipantDialog = false
            )
        }
        showStatusMessage("Calling $clean into 3-way conference...")
        try {
            if (_uiState.value.sipRegistered) {
                IPDialCore.sip(ctx).call(clean)
            }
        } catch (_: Exception) {}
    }

    fun removeGroupParticipant(targetNumber: String) {
        _uiState.update {
            val updated = it.groupCallParticipants.filterNot { p -> p == targetNumber }
            it.copy(
                groupCallParticipants = updated,
                isGroupCallActive = updated.isNotEmpty()
            )
        }
        showStatusMessage("Removed $targetNumber from conference")
    }

    fun setVoiceQualityMode(mode: String) {
        IPDialToolsStore.setVoiceQualityMode(ctx, mode)
        val saved = IPDialToolsStore.getVoiceQualityMode(ctx)
        _uiState.update { it.copy(voiceQualityMode = saved) }
        try { IPDialCore.sip(ctx).refreshVoiceQualityMode() } catch (_: Exception) {}
        val label = when (saved) {
            SipHdAudioEngine.MODE_MOBILE_STABLE -> "Ultra-Stable Mobile Data"
            SipHdAudioEngine.MODE_WIFI_LOW_LATENCY -> "Low-Latency WiFi"
            else -> "Auto HD Adaptive"
        }
        showStatusMessage("Voice mode: $label")
    }

    fun startSipVideoCall(targetRaw: String, displayName: String = "", alsoStartVoice: Boolean = false) {
        val target = targetRaw.trim().ifBlank { _uiState.value.activeCallNumber.trim() }
        if (target.isEmpty()) {
            showStatusMessage("Enter a SIP ID or number first")
            return
        }
        val st = _uiState.value
        val mySip = st.sipUsername.trim()
        if (mySip.isEmpty()) {
            showStatusMessage("Log in to your SIP account first")
            return
        }
        val label = displayName.ifBlank {
            IPDialContactReader.lookupContactName(ctx, target).ifBlank { target }
        }
        if (alsoStartVoice && st.callScreenMode == CallScreenMode.NONE && st.sipRegistered) {
            placeCallOnChannel(target, IPDialFeatureStore.CHANNEL_SIP)
        }
        appMediaManager.startOutgoingSession(
            targetSip = target,
            targetDisplay = label,
            mySipUser = if (st.sipServer.isNotBlank() && !mySip.contains("@")) "$mySip@${st.sipServer}" else mySip,
            myDisplay = mySip,
            mode = "video"
        ) { ok, err ->
            mainHandler.post {
                if (!ok && err.isNotBlank()) showStatusMessage(err)
            }
        }
    }

    fun prepareScreenShareTarget(targetRaw: String, displayName: String = "") {
        val target = targetRaw.trim().ifBlank { _uiState.value.activeCallNumber.trim() }
        val label = displayName.ifBlank {
            if (target.isNotBlank()) IPDialContactReader.lookupContactName(ctx, target).ifBlank { target } else ""
        }
        pendingScreenShareTarget = if (target.isNotBlank()) target to label else null
    }

    fun onScreenCapturePermissionResult(resultCode: Int, data: Intent?) {
        if (resultCode != android.app.Activity.RESULT_OK || data == null) {
            pendingScreenShareTarget = null
            showStatusMessage("Screen share permission cancelled")
            return
        }
        val cur = appMediaState.value
        if (cur.active) {
            IPDialMediaProjectionService.startForProjection(ctx, cur.peerDisplay.ifBlank { cur.peerSip })
            mainHandler.postDelayed({
                val started = appMediaManager.startScreenShareWithGrant(resultCode, data)
                if (!started) {
                    IPDialMediaProjectionService.stopProjection(ctx)
                    showStatusMessage("Unable to start screen sharing on this device")
                }
            }, 220L)
            return
        }

        val targetPair = pendingScreenShareTarget
        pendingScreenShareTarget = null
        val target = targetPair?.first?.trim().orEmpty().ifBlank { _uiState.value.activeCallNumber.trim() }
        if (target.isEmpty()) {
            showStatusMessage("Enter a SIP ID to share your screen with")
            return
        }
        val label = targetPair?.second?.ifBlank { target } ?: target
        val st = _uiState.value
        val mySip = st.sipUsername.trim()
        if (mySip.isEmpty()) {
            showStatusMessage("Log in to your SIP account first")
            return
        }
        IPDialMediaProjectionService.startForProjection(ctx, label)
        appMediaManager.startOutgoingSession(
            targetSip = target,
            targetDisplay = label,
            mySipUser = if (st.sipServer.isNotBlank() && !mySip.contains("@")) "$mySip@${st.sipServer}" else mySip,
            myDisplay = mySip,
            mode = "screen"
        ) { ok, err ->
            mainHandler.post {
                if (!ok) {
                    IPDialMediaProjectionService.stopProjection(ctx)
                    if (err.isNotBlank()) showStatusMessage(err)
                } else {
                    val started = appMediaManager.startScreenShareWithGrant(resultCode, data)
                    if (!started) {
                        IPDialMediaProjectionService.stopProjection(ctx)
                        showStatusMessage("Unable to capture screen")
                    }
                }
            }
        }
    }

    fun acceptIncomingMediaInvite(invite: IncomingMediaInvite, withCamera: Boolean) {
        appMediaManager.acceptIncomingInvite(invite, startMyCamera = withCamera) { ok, err ->
            mainHandler.post {
                if (!ok && err.isNotBlank()) showStatusMessage(err)
            }
        }
    }

    fun rejectIncomingMediaInvite(invite: IncomingMediaInvite) {
        appMediaManager.rejectIncomingInvite(invite)
    }

    fun toggleMediaCamera() {
        val cur = appMediaState.value
        if (!cur.active) return
        appMediaManager.toggleLocalCamera(cur.localMode != "video")
    }

    fun switchMediaCamera() {
        appMediaManager.switchCamera()
    }

    fun stopScreenShare() {
        appMediaManager.stopScreenShare()
    }

    fun stopMediaSession() {
        appMediaManager.stopAll(notifyRemote = true)
    }

    override fun onCleared() {
        super.onCleared()
        mediaInvitePollJob?.cancel()
        appMediaManager.stopAll(notifyRemote = true)
        stopChatPolling()
        stopSipP2pPolling()
        IPDialRemoteConfigManager.setSipP2pListener(null)
        IPDialRemoteConfigManager.setLiveChatUnreadListener(null)
        stopPlayback()
        stopRingtone()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && audioDeviceCallback is AudioDeviceCallback) {
                audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback as AudioDeviceCallback)
            }
        } catch (_: Exception) {}
        try {
            scoStateReceiver?.let { ctx.unregisterReceiver(it) }
        } catch (_: Exception) {}
        try { toneGenerator?.release() } catch (_: Exception) {}
    }
}

fun formatDurationTimer(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val m = safe / 60L
    val s = safe % 60L
    return String.format(Locale.US, "%02d:%02d", m, s)
}

fun formatTimestampShort(ms: Long): String {
    if (ms <= 0L) return "Never"
    return SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(ms))
}
