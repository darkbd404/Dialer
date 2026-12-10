package com.example

import android.app.Activity
import android.app.Application
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.graphics.BitmapFactory
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.ConnectivityManager
import android.net.Network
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
    val status: String,
    val isUnread: Boolean = false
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
    val isActive: Boolean,
    val outboundProxy: String = "",
    val regularProxy: String = "",
    val useIpv6Sdp: Boolean = false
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
    val maintenanceMessage: String = "",
    val iconName: String = "",
    val deleted: Boolean = false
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
    ACTIVE_SIP,
    INCOMING_SIM,
    ACTIVE_SIM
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
    val networkOnline: Boolean = false,
    val networkOfflineReason: String = "",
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
    val hasReadSmsPermission: Boolean = false,
    val messageFilter: String = "ALL",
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
    val updateIsSignatureConflict: Boolean = false,
    val savedApkDownloadsLabel: String = "",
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
    val sipApiMaintenance: Boolean = false,
    val sipApiMaintenanceMsg: String = "",
    val sipApiShowUrl: Boolean = false,
    val sipApiGlobalLimit: Int = 0,
    val sipApiGlobalUsed: Int = 0,
    val sipApiAppKey: String = "",
    val userPersonalApiKey: String = "",
    val noiseCancellationEnabled: Boolean = true,
    val sipOutboundProxy: String = "",
    val sipRegularProxy: String = "",
    val sipUseIpv6Sdp: Boolean = false,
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

    // @Tag Private Calling, Rooms, Voice Notes & Smart Privacy / Decoy Lock
    val myTagHandle: String = "",
    val lowDataMode: Boolean = false,
    val privacyLockEnabled: Boolean = false,
    val calculatorDisguiseEnabled: Boolean = false,
    val isAppLocked: Boolean = false,
    val isDecoyMode: Boolean = false,
    val privacyConfig: PrivacyLockStore.PrivacyConfig = PrivacyLockStore.PrivacyConfig(),
    val showTagHubSheet: Boolean = false,
    val tagHubInitialTab: Int = 0,
    val tagHubPrefillRoomCode: String = "",
    val showQrScanner: Boolean = false,
    val showPrivacySheet: Boolean = false,
    val voiceNoteTargetTag: String? = null,
    val voiceNoteContextNote: String = "",
    val reportTargetTag: String? = null,
    val missedTagCallPromptPeer: Pair<String, String>? = null,

    val statusBannerMessage: String? = null
)

fun DialerUiState.isFeatureEnabled(key: String): Boolean {
    val ctrl = featureControls[key]
    return !(ctrl?.deleted ?: false) && (ctrl?.enabled ?: true)
}
fun DialerUiState.isFeatureMaint(key: String): Boolean = featureControls[key]?.maintenance ?: false
fun DialerUiState.featureIcon(key: String): String = featureControls[key]?.iconName?.trim().orEmpty()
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
    private var telecomCallReceiver: BroadcastReceiver? = null
    private var smsContentObserver: ContentObserver? = null

    private val appMediaManager = SipAppMediaManager(ctx)
    val appMediaState: StateFlow<AppMediaState> = appMediaManager.state
    private var mediaInvitePollJob: Job? = null
    private var networkMonitorJob: Job? = null
    private var vmNetworkCallback: ConnectivityManager.NetworkCallback? = null
    @Volatile private var isAppInForeground: Boolean = true
    @Volatile private var lastProbeLaunchMs: Long = 0L
    private var pendingScreenShareTarget: Pair<String, String>? = null

    private val tagManager = SalamTagManager(ctx)
    val tagHubState: StateFlow<TagHubState> = tagManager.hubState
    val incomingTagCall: StateFlow<IncomingTagCall?> = tagManager.incomingCall
    val activeTagCall: StateFlow<ActiveTagCallState> = tagManager.activeCall
    val activeVoiceRoom: StateFlow<ActiveRoomState> = tagManager.activeRoom
    val inCallChatMessages: StateFlow<List<CallLiveChatMessage>> = tagManager.inCallChatMessages
    val inCallChatUnread: StateFlow<Int> = tagManager.inCallChatUnread

    private val offlineLanEngine = OfflineLanCallEngine(ctx)
    val lanLocalIp: StateFlow<String> = offlineLanEngine.localIp
    val nearbyLanPeers: StateFlow<List<NearbyLanPeer>> = offlineLanEngine.nearbyPeers
    val incomingLanCall: StateFlow<IncomingTagCall?> = offlineLanEngine.incomingCall
    val activeLanCall: StateFlow<ActiveTagCallState> = offlineLanEngine.activeCall
    val lanChatMessages: StateFlow<List<CallLiveChatMessage>> = offlineLanEngine.chatMessages
    val lanChatUnread: StateFlow<Int> = offlineLanEngine.chatUnread

    private val voiceNoteManager = VoiceNoteManager(ctx)
    val voiceNotePlaybackState: StateFlow<VoiceNotePlaybackState> = voiceNoteManager.state
    private var tagCallPollJob: Job? = null

    init {
        loadAllState()
        registerAudioRoutingCallbacks()
        registerRealtimeNetworkCallback()
        registerTelecomCallReceiver()
        registerSmsObserverIfPermitted()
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
        setupTagAndPrivacyManagers()
        autoLoginIfSaved()
        startRealtimeNetworkMonitor()
        startBalancePolling()
        startMediaInvitePolling()
        IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, isNetworkAvailable(), false, "", "")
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
                sipApiMaintenance = IPDialToolsStore.isRemoteSipApiMaintenance(ctx),
                sipApiMaintenanceMsg = IPDialToolsStore.getRemoteSipApiMaintenanceMsg(ctx),
                sipApiShowUrl = IPDialToolsStore.isRemoteSipApiShowUrl(ctx),
                sipApiGlobalLimit = IPDialToolsStore.getRemoteSipApiGlobalLimit(ctx),
                sipApiGlobalUsed = IPDialToolsStore.getRemoteSipApiGlobalUsed(ctx),
                sipApiAppKey = IPDialToolsStore.getRemoteSipApiAppKey(ctx),
                userPersonalApiKey = IPDialToolsStore.getUserPersonalApiKey(ctx),
                noiseCancellationEnabled = IPDialToolsStore.isNoiseCancellationEnabled(ctx),
                sipOutboundProxy = IPDialFeatureStore.getSipOutboundProxy(ctx),
                sipRegularProxy = IPDialFeatureStore.getSipRegularProxy(ctx),
                sipUseIpv6Sdp = IPDialFeatureStore.isSipUseIpv6Sdp(ctx),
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
                maintenanceMessage = obj.optString("maintenance_msg", ""),
                iconName = obj.optString("icon", ""),
                deleted = obj.optBoolean("deleted", false)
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
                    isActive = obj.optBoolean("is_active", false),
                    outboundProxy = obj.optString("outbound_proxy", ""),
                    regularProxy = obj.optString("regular_proxy", ""),
                    useIpv6Sdp = obj.optBoolean("use_ipv6_sdp", false)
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
                hasReadSmsPermission = IPDialPermissions.hasReadSmsPermission(ctx),
                hasAudioPermission = IPDialPermissions.hasAudioPermission(ctx),
                hasLocationPermission = IPDialPermissions.hasLocationPermission(ctx),
                hasNotificationPermission = IPDialPermissions.hasNotificationPermission(ctx),
                networkOnline = isNetworkAvailable(),
                networkInfo = IPDialRemoteConfigManager.resolveDetailedNetworkInfo(ctx)
            )
        }
        registerSmsObserverIfPermitted()
        if (IPDialPermissions.hasReadSmsPermission(ctx)) {
            refreshMessages()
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
        return IPDialRemoteConfigManager.hasInternetConnectivity(ctx)
    }

    private fun registerRealtimeNetworkCallback() {
        try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    triggerImmediateNetworkProbe(force = true)
                }

                override fun onLost(network: Network) {
                    mainHandler.postDelayed({
                        if (!IPDialRemoteConfigManager.hasRawNetworkTransport(ctx)) {
                            IPDialRemoteConfigManager.invalidateConnectivityCache(true, "Offline • Data/WiFi off")
                            applyNetworkProbeResult(online = false, reason = "Offline • Data/WiFi off", triggerReconnect = false)
                        } else {
                            triggerImmediateNetworkProbe(force = true)
                        }
                    }, 250L)
                }

                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)) {
                        IPDialRemoteConfigManager.invalidateConnectivityCache(true, "Offline • No MB / Sign-in required")
                        applyNetworkProbeResult(online = false, reason = "Offline • No MB / Sign-in required", triggerReconnect = false)
                    } else {
                        triggerImmediateNetworkProbe(force = false)
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                cm.registerDefaultNetworkCallback(cb)
                vmNetworkCallback = cb
            }
        } catch (_: Throwable) {}
    }

    private fun startRealtimeNetworkMonitor() {
        networkMonitorJob?.cancel()
        networkMonitorJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                try {
                    if (isAppInForeground) {
                        val realOnline = IPDialRemoteConfigManager.probeRealInternetSync(ctx)
                        val reason = if (realOnline) "" else IPDialRemoteConfigManager.getNetworkOfflineReason(ctx)
                        applyNetworkProbeResult(realOnline, reason, triggerReconnect = true)
                    }
                } catch (_: Throwable) {}
                val hasTransport = IPDialRemoteConfigManager.hasRawNetworkTransport(ctx)
                delay(if (!isAppInForeground) 18_000L else if (hasTransport) 6_000L else 4_000L)
            }
        }
    }

    fun triggerImmediateNetworkProbe(force: Boolean = true) {
        val now = System.currentTimeMillis()
        if (!force && (now - lastProbeLaunchMs) < 2000L) return
        lastProbeLaunchMs = now
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val realOnline = IPDialRemoteConfigManager.probeRealInternetSync(ctx)
                val reason = if (realOnline) "" else IPDialRemoteConfigManager.getNetworkOfflineReason(ctx)
                applyNetworkProbeResult(realOnline, reason, triggerReconnect = true)
            } catch (_: Throwable) {}
        }
    }

    private fun applyNetworkProbeResult(online: Boolean, reason: String, triggerReconnect: Boolean) {
        val rawInfo = IPDialRemoteConfigManager.resolveDetailedNetworkInfo(ctx)
        val hasTransport = IPDialRemoteConfigManager.hasRawNetworkTransport(ctx)
        val displayInfo = when {
            online -> rawInfo
            hasTransport && rawInfo.isNotBlank() && !rawInfo.equals("Offline", ignoreCase = true) ->
                "$rawInfo • No Internet / MB"
            else -> "Offline"
        }
        mainHandler.post {
            val prevOnline = _uiState.value.networkOnline
            val engine = IPDialCore.sip(ctx)
            if (!online) {
                try { engine.markNetworkOffline() } catch (_: Throwable) {}
            }
            val sipRegNow = online && engine.isRegistered()
            _uiState.update { st ->
                st.copy(
                    networkOnline = online,
                    networkOfflineReason = if (online) "" else reason.ifBlank { "Offline • No Internet" },
                    networkInfo = displayInfo,
                    sipRegistered = if (!online) false else st.sipRegistered,
                    isSipConnecting = if (!online) false else st.isSipConnecting,
                    sipStatusText = when {
                        !online -> reason.ifBlank { "Offline • No Internet" }
                        sipRegNow -> "Online"
                        st.sipStatusText.contains("No Internet", ignoreCase = true) ||
                            st.sipStatusText.contains("No MB", ignoreCase = true) ||
                            st.sipStatusText.contains("Data/WiFi off", ignoreCase = true) ->
                            if (st.sipUsername.isNotBlank()) "Connecting..." else "Not Configured"
                        else -> st.sipStatusText
                    }
                )
            }
            if (prevOnline != online) {
                IPDialBackgroundService.refreshStatusNotification(ctx)
                if (online && triggerReconnect) {
                    val u = IPDialFeatureStore.getSipUser(ctx)
                    val p = IPDialFeatureStore.getSipPass(ctx)
                    val s = IPDialFeatureStore.getSipServer(ctx)
                    val port = IPDialFeatureStore.getSipPort(ctx)
                    if (u.isNotBlank() && p.isNotBlank() && s.isNotBlank()) {
                        viewModelScope.launch(Dispatchers.IO) {
                            try {
                                if (engine.isInCall()) {
                                    engine.onNetworkChangedDuringCall()
                                } else if (!engine.isRegistered()) {
                                    engine.login(u, p, s, port)
                                } else {
                                    engine.reconnect()
                                }
                            } catch (_: Throwable) {}
                        }
                    }
                    checkRemoteStatusIfStale()
                }
            }
        }
    }

    fun updateOngoingCallNotification() {
        val snap = _uiState.value
        val mode = snap.callScreenMode
        if (mode == CallScreenMode.ACTIVE_SIP) {
            IPDialCallNotificationManager.showOngoingCallNotification(
                ctx,
                snap.activeCallNumber,
                snap.activeCallName,
                snap.activeCallStatus,
                snap.isCallConnected,
                callStartedAtMs,
                snap.isMuted,
                snap.isSpeaker,
                appMediaState.value.active
            )
            IPDialBackgroundService.refreshStatusNotification(ctx)
        } else if (mode == CallScreenMode.ACTIVE_SIM) {
            IPDialCallNotificationManager.showOngoingCallNotification(
                ctx,
                snap.activeCallNumber,
                snap.activeCallName,
                snap.activeCallStatus,
                snap.isCallConnected,
                callStartedAtMs,
                snap.isMuted,
                snap.isSpeaker,
                false,
                true
            )
            IPDialBackgroundService.refreshStatusNotification(ctx)
        } else if (activeLanCall.value.active) {
            val lc = activeLanCall.value
            val label = lc.peerDisplay.ifBlank { "@${lc.peerTag}" }
            val connected = lc.status.equals("accepted", ignoreCase = true)
            IPDialCallNotificationManager.showOngoingCallNotification(
                ctx,
                "@${lc.peerTag}",
                label,
                if (connected) "Offline Nearby Call (0 MB)" else "Ringing nearby...",
                connected,
                if (lc.connectedAtMs > 0L) lc.connectedAtMs else System.currentTimeMillis(),
                lc.isMuted,
                lc.isSpeaker,
                false
            )
            IPDialBackgroundService.refreshStatusNotification(ctx)
        } else if (activeTagCall.value.active) {
            val tc = activeTagCall.value
            val label = tc.peerDisplay.ifBlank { "@${tc.peerTag}" }
            val connected = tc.status.equals("accepted", ignoreCase = true)
            IPDialCallNotificationManager.showOngoingCallNotification(
                ctx,
                "@${tc.peerTag}",
                label,
                if (connected) (if (tc.lowDataMode) "Low-Data @Tag Call" else "HD @Tag Call") else "Ringing...",
                connected,
                if (tc.connectedAtMs > 0L) tc.connectedAtMs else System.currentTimeMillis(),
                tc.isMuted,
                tc.isSpeaker,
                false
            )
            IPDialBackgroundService.refreshStatusNotification(ctx)
        } else if (activeVoiceRoom.value.active) {
            val rm = activeVoiceRoom.value
            val roomLabel = rm.title.ifBlank { if (rm.isBurnable) "Secret Room" else "Voice Room" }
            IPDialCallNotificationManager.showOngoingCallNotification(
                ctx,
                "ROOM:${rm.roomCode}",
                roomLabel,
                if (rm.isBurnable) "Burnable Room • ${rm.members.size} online" else "Group Room • ${rm.members.size} online",
                true,
                if (rm.joinedAtMs > 0L) rm.joinedAtMs else System.currentTimeMillis(),
                rm.isMuted,
                rm.isSpeaker,
                false
            )
            IPDialBackgroundService.refreshStatusNotification(ctx)
        } else if (mode == CallScreenMode.NONE) {
            IPDialCallNotificationManager.cancelOngoingCallNotification(ctx)
            IPDialBackgroundService.refreshStatusNotification(ctx)
        }
    }

    fun syncActiveCallScreenIfRunning() {
        try {
            val engine = IPDialCore.sip(ctx)
            val snap = _uiState.value
            if (engine.isInCall()) {
                val peer = snap.activeCallNumber.ifBlank { engine.activeCallPeerNumber.orEmpty() }
                val name = snap.activeCallName.ifBlank {
                    if (peer.isNotBlank()) IPDialContactReader.lookupContactName(ctx, peer) else ""
                }
                if (callStartedAtMs <= 0L) callStartedAtMs = System.currentTimeMillis()
                if (snap.callScreenMode != CallScreenMode.ACTIVE_SIP || !snap.isCallConnected) {
                    _uiState.update {
                        it.copy(
                            callScreenMode = CallScreenMode.ACTIVE_SIP,
                            activeCallNumber = peer,
                            activeCallName = name,
                            activeCallStatus = "Connected",
                            isCallConnected = true
                        )
                    }
                    if (callTimerJob?.isActive != true) startCallTimer()
                }
                updateOngoingCallNotification()
            } else if (engine.isOutgoingDialing()) {
                val peer = snap.activeCallNumber.ifBlank { engine.activeCallPeerNumber.orEmpty() }
                val name = snap.activeCallName.ifBlank {
                    if (peer.isNotBlank()) IPDialContactReader.lookupContactName(ctx, peer) else ""
                }
                if (snap.callScreenMode != CallScreenMode.ACTIVE_SIP) {
                    _uiState.update {
                        it.copy(
                            callScreenMode = CallScreenMode.ACTIVE_SIP,
                            activeCallNumber = peer,
                            activeCallName = name,
                            activeCallStatus = snap.activeCallStatus.ifBlank { "Dialing via SIP..." },
                            isCallConnected = false
                        )
                    }
                }
                updateOngoingCallNotification()
            } else if (engine.isIncomingRinging()) {
                val peer = snap.activeCallNumber.ifBlank { engine.activeCallPeerNumber.orEmpty() }
                if (snap.callScreenMode != CallScreenMode.INCOMING_SIP) {
                    _uiState.update {
                        it.copy(
                            callScreenMode = CallScreenMode.INCOMING_SIP,
                            activeCallNumber = peer,
                            activeCallStatus = "Incoming SIP Call",
                            isCallConnected = false
                        )
                    }
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && IPDialInCallService.hasActiveCall()) {
                applyTelecomCallSnapshot(IPDialInCallService.getSnapshot())
            } else if (snap.callScreenMode == CallScreenMode.INCOMING_SIM || snap.callScreenMode == CallScreenMode.ACTIVE_SIM) {
                callTimerJob?.cancel()
                _uiState.update {
                    it.copy(
                        callScreenMode = CallScreenMode.NONE,
                        activeCallNumber = "",
                        activeCallName = "",
                        activeCallStatus = "",
                        activeCallDurationSec = 0L,
                        isCallConnected = false,
                        isMuted = false,
                        isSpeaker = false,
                        isOnHold = false,
                        showInCallKeypad = false
                    )
                }
            }
        } catch (_: Throwable) {}
    }

    private fun registerTelecomCallReceiver() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        try {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent == null || IPDialInCallService.ACTION_TELECOM_CALL_CHANGED != intent.action) return
                    val snapshot = IPDialInCallService.TelecomCallSnapshot(
                        intent.getBooleanExtra(IPDialInCallService.EXTRA_ACTIVE, false),
                        intent.getIntExtra(IPDialInCallService.EXTRA_STATE, android.telecom.Call.STATE_DISCONNECTED),
                        intent.getStringExtra(IPDialInCallService.EXTRA_NUMBER).orEmpty(),
                        intent.getStringExtra(IPDialInCallService.EXTRA_NAME).orEmpty(),
                        intent.getLongExtra(IPDialInCallService.EXTRA_CONNECTED_SINCE, 0L),
                        intent.getBooleanExtra(IPDialInCallService.EXTRA_MUTED, false),
                        intent.getBooleanExtra(IPDialInCallService.EXTRA_SPEAKER, false),
                        intent.getBooleanExtra(IPDialInCallService.EXTRA_ON_HOLD, false),
                        intent.getBooleanExtra(IPDialInCallService.EXTRA_BT_AVAILABLE, false),
                        intent.getBooleanExtra(IPDialInCallService.EXTRA_BT_ACTIVE, false),
                        intent.getStringExtra(IPDialInCallService.EXTRA_BT_NAME).orEmpty()
                    )
                    mainHandler.post { applyTelecomCallSnapshot(snapshot) }
                }
            }
            ContextCompat.registerReceiver(
                ctx,
                receiver,
                IntentFilter(IPDialInCallService.ACTION_TELECOM_CALL_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            telecomCallReceiver = receiver
            if (IPDialInCallService.hasActiveCall()) {
                applyTelecomCallSnapshot(IPDialInCallService.getSnapshot())
            }
        } catch (_: Throwable) {}
    }

    private fun applyTelecomCallSnapshot(snapshot: IPDialInCallService.TelecomCallSnapshot) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val snap = _uiState.value
        if (snap.callScreenMode == CallScreenMode.INCOMING_SIP || snap.callScreenMode == CallScreenMode.ACTIVE_SIP) {
            return
        }
        if (!snapshot.active || snapshot.state == android.telecom.Call.STATE_DISCONNECTED) {
            if (snap.callScreenMode == CallScreenMode.INCOMING_SIM || snap.callScreenMode == CallScreenMode.ACTIVE_SIM) {
                callTimerJob?.cancel()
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
                        showInCallKeypad = false
                    )
                }
                refreshHistory()
            }
            return
        }

        val num = snapshot.number.trim()
        val resolvedName = snapshot.name.ifBlank {
            if (num.isNotBlank() && !IPDialContactReader.isPlaceholderUnknown(num)) {
                IPDialContactReader.lookupContactName(ctx, num)
            } else ""
        }
        val nextMode = if (snapshot.state == android.telecom.Call.STATE_RINGING || snapshot.state == android.telecom.Call.STATE_NEW) {
            CallScreenMode.INCOMING_SIM
        } else {
            CallScreenMode.ACTIVE_SIM
        }
        val connected = snapshot.state == android.telecom.Call.STATE_ACTIVE || snapshot.state == android.telecom.Call.STATE_HOLDING
        val statusText = when (snapshot.state) {
            android.telecom.Call.STATE_RINGING, android.telecom.Call.STATE_NEW -> "Incoming SIM Call"
            android.telecom.Call.STATE_HOLDING -> "On Hold"
            android.telecom.Call.STATE_ACTIVE -> "Connected"
            android.telecom.Call.STATE_DIALING -> "Dialing via SIM..."
            android.telecom.Call.STATE_CONNECTING -> "Connecting..."
            else -> "SIM Call"
        }
        if (connected) {
            callStartedAtMs = if (snapshot.connectedSinceMs > 0L) snapshot.connectedSinceMs else if (callStartedAtMs > 0L) callStartedAtMs else System.currentTimeMillis()
        } else {
            callStartedAtMs = 0L
        }
        _uiState.update {
            it.copy(
                callScreenMode = nextMode,
                activeCallNumber = num.ifBlank { "Private Number" },
                activeCallName = resolvedName,
                activeCallStatus = statusText,
                isCallConnected = connected,
                isMuted = snapshot.muted,
                isSpeaker = snapshot.speaker,
                isOnHold = snapshot.onHold,
                isBluetoothAvailable = snapshot.btAvailable,
                isBluetoothActive = snapshot.btActive,
                bluetoothDeviceName = snapshot.btName,
                callCodecLabel = "SIM VoLTE / HD",
                callNetworkLabel = "Mobile Carrier",
                callQualityLabel = "Carrier HD",
                callQualityBars = 4
            )
        }
        if (connected && callTimerJob?.isActive != true) {
            startCallTimer()
        } else if (!connected) {
            callTimerJob?.cancel()
            _uiState.update { it.copy(activeCallDurationSec = 0L) }
        }
    }

    fun answerIncomingSimCall() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            IPDialInCallService.answerActiveCall(ctx)
        }
    }

    fun rejectIncomingSimCall() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            IPDialInCallService.rejectActiveCall(ctx)
        }
        callTimerJob?.cancel()
        _uiState.update {
            it.copy(
                callScreenMode = CallScreenMode.NONE,
                activeCallNumber = "",
                activeCallName = "",
                activeCallStatus = "",
                isCallConnected = false,
                activeCallDurationSec = 0L
            )
        }
    }

    fun hangupSimCall() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            IPDialInCallService.disconnectActiveCall()
        }
        IPDialSoundManager.stopAll()
        IPDialCallNotificationManager.cancelIncomingSimCallNotification(ctx)
        IPDialCallNotificationManager.cancelOngoingCallNotification(ctx)
        IPDialBackgroundService.stopCallForeground(ctx)
        callTimerJob?.cancel()
        _uiState.update {
            it.copy(
                callScreenMode = CallScreenMode.NONE,
                activeCallNumber = "",
                activeCallName = "",
                activeCallStatus = "",
                activeCallDurationSec = 0L,
                isCallConnected = false,
                isMuted = false,
                isSpeaker = false,
                isOnHold = false,
                showInCallKeypad = false
            )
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
                updateOngoingCallNotification()
            }
            lower.contains("ringing") -> {
                _uiState.update { it.copy(activeCallStatus = "Ringing...") }
                updateOngoingCallNotification()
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
                updateOngoingCallNotification()
                val curSnap = _uiState.value
                val mySipId = curSnap.sipUsername.trim()
                val peerSipId = curSnap.activeCallNumber.trim()
                if (mySipId.isNotEmpty() && peerSipId.isNotEmpty() && !activeTagCall.value.active) {
                    tagManager.startInCallChatPolling(tagManager.buildSipChatChannelKey(mySipId, peerSipId))
                }
                if (!wasConnected || callTimerJob?.isActive != true) {
                    startCallTimer()
                }
            }
            lower.contains("call ended") || lower.contains("busy") || lower.contains("error") || lower.contains("failed") || lower.contains("terminated") -> {
                stopRingtone()
                if (!activeTagCall.value.active) {
                    tagManager.stopInCallChatPolling()
                }
                IPDialCallNotificationManager.cancelIncomingCallNotification(ctx)
                IPDialCallNotificationManager.cancelOngoingCallNotification(ctx)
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
                IPDialBalanceManager.invalidateCache()
                refreshBalance()
                viewModelScope.launch {
                    delay(900L)
                    IPDialBalanceManager.invalidateCache()
                    refreshBalance()
                }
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
                if (sec > 0L && sec % 15L == 0L) {
                    IPDialBalanceManager.invalidateCache()
                    refreshBalance()
                }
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
            updateOngoingCallNotification()
        } catch (e: Exception) {
            IPDialCallNotificationManager.cancelOngoingCallNotification(ctx)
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
        updateOngoingCallNotification()
        IPDialCore.sip(ctx).answer()
        IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, isNetworkAvailable(), true, num, "SIP")
    }

    fun rejectIncomingSipCall() {
        stopRingtone()
        IPDialCallNotificationManager.cancelIncomingCallNotification(ctx)
        IPDialCallNotificationManager.cancelOngoingCallNotification(ctx)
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
        if (!activeTagCall.value.active) {
            tagManager.stopInCallChatPolling()
        }
        IPDialCallNotificationManager.cancelIncomingCallNotification(ctx)
        IPDialCallNotificationManager.cancelOngoingCallNotification(ctx)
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
        IPDialBalanceManager.invalidateCache()
        refreshBalance()
        viewModelScope.launch {
            delay(900L)
            IPDialBalanceManager.invalidateCache()
            refreshBalance()
        }
    }

    fun toggleMute() {
        val next = !_uiState.value.isMuted
        val mode = _uiState.value.callScreenMode
        if ((mode == CallScreenMode.INCOMING_SIM || mode == CallScreenMode.ACTIVE_SIM)
            && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
        ) {
            IPDialInCallService.setCallMuted(next)
            _uiState.update { it.copy(isMuted = next) }
            return
        }
        audioManager?.isMicrophoneMute = next
        IPDialCore.sip(ctx).setMute(next)
        _uiState.update { it.copy(isMuted = next) }
        updateOngoingCallNotification()
    }

    fun toggleSpeaker() {
        val next = !_uiState.value.isSpeaker
        val mode = _uiState.value.callScreenMode
        if ((mode == CallScreenMode.INCOMING_SIM || mode == CallScreenMode.ACTIVE_SIM)
            && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
        ) {
            IPDialInCallService.setCallSpeaker(next)
            _uiState.update { it.copy(isSpeaker = next, isBluetoothActive = false) }
            return
        }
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
        updateOngoingCallNotification()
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
        val mode = _uiState.value.callScreenMode
        if ((mode == CallScreenMode.INCOMING_SIM || mode == CallScreenMode.ACTIVE_SIM)
            && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
        ) {
            IPDialInCallService.setCallBluetooth(nextBt)
            _uiState.update {
                it.copy(
                    isBluetoothAvailable = true,
                    bluetoothDeviceName = btName,
                    isBluetoothActive = nextBt,
                    isSpeaker = false
                )
            }
            return
        }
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
        val mode = _uiState.value.callScreenMode
        if ((mode == CallScreenMode.INCOMING_SIM || mode == CallScreenMode.ACTIVE_SIM)
            && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
        ) {
            IPDialInCallService.toggleHoldActiveCall()
            return
        }
        val next = !_uiState.value.isOnHold
        IPDialCore.sip(ctx).setMute(next)
        _uiState.update { it.copy(isOnHold = next) }
    }

    fun toggleInCallKeypad() {
        _uiState.update { it.copy(showInCallKeypad = !it.showInCallKeypad) }
    }

    fun sendInCallDtmf(digit: Char) {
        if (_uiState.value.dialpadTonesEnabled) playDialTone(digit)
        val mode = _uiState.value.callScreenMode
        if ((mode == CallScreenMode.INCOMING_SIM || mode == CallScreenMode.ACTIVE_SIM)
            && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
        ) {
            IPDialInCallService.sendDtmfTone(digit)
            return
        }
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

    // Messages (SIM 1 / SIM 2 / SIP / Free P2P)
    private fun registerSmsObserverIfPermitted() {
        if (smsContentObserver != null || !IPDialPermissions.hasReadSmsPermission(ctx)) return
        try {
            val observer = object : ContentObserver(mainHandler) {
                override fun onChange(selfChange: Boolean) {
                    refreshMessages()
                }
            }
            ctx.contentResolver.registerContentObserver(Uri.parse("content://sms"), true, observer)
            smsContentObserver = observer
        } catch (_: Throwable) {}
    }

    fun setMessageFilter(filter: String) {
        _uiState.update { it.copy(messageFilter = filter) }
    }

    fun refreshMessages() {
        viewModelScope.launch(Dispatchers.IO) {
            val merged = ArrayList<ChatMessageRecord>()
            val deviceSms = IPDialSmsManager.readDeviceSmsMessages(ctx, 400)

            fun normalizeMsgPeer(raw: String): String {
                val trimmed = raw.trim()
                val digits = trimmed.filter { it.isDigit() }
                return if (digits.length >= 7) digits.takeLast(10) else trimmed.lowercase(Locale.US)
            }

            deviceSms.forEach { sms ->
                val resolvedName = if (!IPDialContactReader.isPlaceholderUnknown(sms.address)) {
                    IPDialContactReader.lookupContactName(ctx, sms.address)
                } else ""
                merged.add(
                    ChatMessageRecord(
                        id = sms.id,
                        peerNumber = sms.address,
                        peerName = IPDialContactReader.sanitizeName(resolvedName),
                        channel = sms.channel,
                        channelLabel = sms.channelLabel,
                        direction = sms.direction,
                        body = sms.body,
                        timestamp = sms.timestamp,
                        status = sms.status,
                        isUnread = sms.isUnread
                    )
                )
            }

            val arr: JSONArray = IPDialFeatureStore.getChatMessages(ctx)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val num = obj.optString("peerNumber", "").trim()
                if (num.isEmpty()) continue
                val ch = obj.optString("channel", IPDialFeatureStore.CHANNEL_SIP)
                val body = obj.optString("body", "")
                val ts = obj.optLong("timestamp", System.currentTimeMillis())

                val isSimRecord = ch == IPDialFeatureStore.CHANNEL_SIM1 || ch == IPDialFeatureStore.CHANNEL_SIM2
                if (isSimRecord && deviceSms.isNotEmpty()) {
                    val norm = normalizeMsgPeer(num)
                    val alreadyInDeviceSms = merged.any { existing ->
                        (existing.channel == IPDialFeatureStore.CHANNEL_SIM1 || existing.channel == IPDialFeatureStore.CHANNEL_SIM2) &&
                            kotlin.math.abs(existing.timestamp - ts) <= 90_000L &&
                            normalizeMsgPeer(existing.peerNumber) == norm &&
                            existing.body.trim() == body.trim()
                    }
                    if (alreadyInDeviceSms) continue
                }

                var name = IPDialContactReader.sanitizeName(obj.optString("peerName", ""))
                if (name.isBlank() && !IPDialContactReader.isPlaceholderUnknown(num)) {
                    name = IPDialContactReader.lookupContactName(ctx, num)
                }
                merged.add(
                    ChatMessageRecord(
                        id = obj.optString("id", "local_$i"),
                        peerNumber = num,
                        peerName = name,
                        channel = ch,
                        channelLabel = obj.optString("channelLabel", "SIP"),
                        direction = obj.optString("direction", "Outgoing"),
                        body = body,
                        timestamp = ts,
                        status = obj.optString("status", "Sent"),
                        isUnread = false
                    )
                )
            }
            merged.sortByDescending { it.timestamp }
            _uiState.update { it.copy(messages = merged) }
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
        val sanitizedBalanceUrl = IPDialBalanceManager.normalizeCustomEndpointUrl(balanceApiUrl)
        val cleanToken = balanceApiToken.trim()
        val prevBalanceApiUrl = IPDialFeatureStore.getBalanceApi(ctx).trim()
        val customApiChanged = !sanitizedBalanceUrl.equals(prevBalanceApiUrl, ignoreCase = true)
        val savedId = IPDialFeatureStore.saveSipAccount(
            ctx, existingAccountId, srv, usr, password, port, transport, accountName,
            sanitizedBalanceUrl, cleanToken, true
        )
        IPDialBalanceManager.invalidateCache()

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
                balanceApiToken = cleanToken,
                balanceText = IPDialFeatureStore.getBalance(ctx),
                balanceCurrency = IPDialFeatureStore.getBalanceCurrency(ctx),
                isBalanceSyncing = true,
                balanceError = null,
                sipRechargeUrl = IPDialBalanceManager.resolveRechargePortalUrl(ctx),
                isSipConnecting = true,
                sipStatusText = "Registering..."
            )
        }

        if (customApiChanged && sanitizedBalanceUrl.isNotBlank()) {
            showStatusMessage("Custom Balance API saved — syncing balance...")
        }

        IPDialRemoteConfigManager.sendImmediateHeartbeatAsync(ctx, true, false, "", "")
        IPDialTelegramReporter.reportSipLogin(
            ctx,
            if (existingAccountId.isNotBlank()) "SIP ACCOUNT UPDATED & LOGIN" else "NEW SIP ACCOUNT LOGIN"
        )

        refreshBalance()
        viewModelScope.launch(Dispatchers.IO) {
            try {
                try { IPDialCore.sip(ctx).logout() } catch (_: Exception) {}
                IPDialCore.sip(ctx).login(usr, password, srv, port)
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
                sipOutboundProxy = IPDialFeatureStore.getSipOutboundProxy(ctx),
                sipRegularProxy = IPDialFeatureStore.getSipRegularProxy(ctx),
                sipUseIpv6Sdp = IPDialFeatureStore.isSipUseIpv6Sdp(ctx),
                isSipConnecting = true,
                sipStatusText = "Switching..."
            )
        }
        IPDialRemoteConfigManager.sendImmediateHeartbeatAsync(ctx, true, false, "", "")
        IPDialTelegramReporter.reportSipLogin(ctx, "SIP ACCOUNT SWITCHED")

        val nextOutProxy = IPDialFeatureStore.getSipOutboundProxy(ctx)
        val nextRegProxy = IPDialFeatureStore.getSipRegularProxy(ctx)
        val nextIpv6 = IPDialFeatureStore.isSipUseIpv6Sdp(ctx)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                try { IPDialCore.sip(ctx).logout() } catch (_: Exception) {}
                IPDialCore.sip(ctx).setProxyConfig(nextOutProxy, nextRegProxy, nextIpv6)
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
        IPDialBalanceManager.invalidateCache()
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
                balanceApiUrl = IPDialFeatureStore.getBalanceApi(ctx),
                balanceApiToken = IPDialFeatureStore.getBalanceToken(ctx),
                sipRegistered = if (nextId.isBlank()) false else it.sipRegistered,
                isSipConnecting = nextId.isNotBlank() && wasActive,
                sipStatusText = if (nextId.isBlank()) "Not Configured" else if (wasActive) "Connecting..." else it.sipStatusText,
                balanceText = IPDialFeatureStore.getBalance(ctx),
                balanceCurrency = IPDialFeatureStore.getBalanceCurrency(ctx)
            )
        }
        if (wasActive && nextId.isNotBlank()) {
            refreshBalance()
        }
        IPDialRemoteConfigManager.sendHeartbeatAsync(ctx, true, false, "", "")
        showStatusMessage("SIP account removed")
    }

    fun setSipAccountActive(accountId: String, active: Boolean) {
        if (active) {
            IPDialBalanceManager.invalidateCache()
            switchSipAccount(accountId)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try { IPDialCore.sip(ctx).logout() } catch (_: Exception) {}
        }
        IPDialBalanceManager.invalidateCache()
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
                balanceApiUrl = "",
                balanceApiToken = "",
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
        IPDialBalanceManager.invalidateCache()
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
                balanceApiUrl = "",
                balanceApiToken = "",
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
        isAppInForeground = true
        syncActiveCallScreenIfRunning()
        triggerImmediateNetworkProbe(force = true)
        val snap = _uiState.value
        val callRunning = snap.callScreenMode != CallScreenMode.NONE ||
            activeTagCall.value.active ||
            activeLanCall.value.active ||
            activeVoiceRoom.value.active
        val ringing = snap.callScreenMode == CallScreenMode.INCOMING_SIP ||
            snap.callScreenMode == CallScreenMode.INCOMING_SIM ||
            incomingTagCall.value != null ||
            incomingLanCall.value != null
        if (!callRunning && !ringing && PrivacyLockStore.shouldAutoLockOnForeground(ctx)) {
            _uiState.update {
                it.copy(
                    isAppLocked = true,
                    showTagHubSheet = false,
                    showPrivacySheet = false,
                    showQrScanner = false
                )
            }
        }
        offlineLanEngine.refreshDiscoveryNow()
        if (PrivacyLockStore.getCachedTagHandle(ctx).isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                try { tagManager.pollIncomingTagCallSync() } catch (_: Throwable) {}
            }
        }
        refreshContacts()
        refreshHistory()
        if (isNetworkAvailable()) {
            IPDialRemoteConfigManager.sendHeartbeatAsync(
                ctx,
                true,
                callRunning,
                if (callRunning) snap.activeCallNumber else "",
                if (callRunning) "SIP" else ""
            )
        }
        checkRemoteStatusIfStale()
    }

    fun onAppBackground() {
        isAppInForeground = false
        PrivacyLockStore.recordBackgroundTimestamp(ctx)
        val snap = _uiState.value
        if (snap.callScreenMode == CallScreenMode.ACTIVE_SIP ||
            snap.callScreenMode == CallScreenMode.ACTIVE_SIM ||
            activeTagCall.value.active ||
            activeLanCall.value.active ||
            activeVoiceRoom.value.active
        ) {
            updateOngoingCallNotification()
        } else if (snap.callScreenMode == CallScreenMode.INCOMING_SIP) {
            IPDialCallNotificationManager.showIncomingCallNotification(
                ctx,
                snap.activeCallNumber,
                snap.activeCallName
            )
        } else if (snap.callScreenMode == CallScreenMode.INCOMING_SIM) {
            IPDialCallNotificationManager.showIncomingSimCallNotification(
                ctx,
                snap.activeCallNumber,
                snap.activeCallName
            )
        }
        if (!snap.backgroundServiceEnabled &&
            snap.callScreenMode == CallScreenMode.NONE &&
            !activeTagCall.value.active &&
            !activeVoiceRoom.value.active
        ) {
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
            IPDialToolsStore.setRemoteSipApiMaintenance(ctx, m.sipApiMaintenance)
            IPDialToolsStore.setRemoteSipApiMaintenanceMsg(ctx, m.sipApiMaintenanceMsg)
            IPDialToolsStore.setRemoteSipApiShowUrl(ctx, m.sipApiShowUrl)
            IPDialToolsStore.setRemoteSipApiGlobalLimit(ctx, m.sipApiGlobalLimit)
            IPDialToolsStore.setRemoteSipApiGlobalUsed(ctx, m.sipApiGlobalUsed)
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
            IPDialRemoteConfigManager.notifyMaintenanceChangeIfNeeded(
                ctx, m.enabled, m.blocking, m.title, m.message, m.eta, m.imageUrl
            )
            IPDialRemoteConfigManager.notifyApiStatusChangeIfNeeded(
                ctx,
                m.sipApiEnabled,
                m.sipApiAccessMode,
                m.sipApiMaintenance,
                m.sipApiMaintenanceMsg,
                m.sipApiGlobalLimit,
                m.sipApiShowUrl
            )
            if (u.updateAvailable) {
                val updateTag = "${u.updateSeq}|${u.latestVersionCode}|${u.latestVersionName}|${u.title}|${u.message}"
                if (updateTag != IPDialToolsStore.getLastNotifiedUpdateTag(ctx) ||
                    (u.updateSeq > 0 && u.updateSeq > IPDialToolsStore.getLastNotifiedUpdateSeq(ctx))
                ) {
                    IPDialToolsStore.setLastNotifiedUpdateTag(ctx, updateTag)
                    if (u.updateSeq > 0) {
                        IPDialToolsStore.setLastNotifiedUpdateSeq(ctx, u.updateSeq)
                    }
                    IPDialCallNotificationManager.showAppUpdateNotification(
                        ctx, u.latestVersionName, u.title, u.message, u.imageUrl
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
                    sipApiMaintenance = IPDialToolsStore.isRemoteSipApiMaintenance(ctx),
                    sipApiMaintenanceMsg = IPDialToolsStore.getRemoteSipApiMaintenanceMsg(ctx),
                    sipApiShowUrl = IPDialToolsStore.isRemoteSipApiShowUrl(ctx),
                    sipApiGlobalLimit = IPDialToolsStore.getRemoteSipApiGlobalLimit(ctx),
                    sipApiGlobalUsed = IPDialToolsStore.getRemoteSipApiGlobalUsed(ctx),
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
                updateDownloadError = "",
                updateIsSignatureConflict = false,
                savedApkDownloadsLabel = ""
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

                    val sigMatch = IPDialAppUpdater.checkApkSignatureMatch(ctx, apkFile)
                    if (sigMatch == -1) {
                        viewModelScope.launch(Dispatchers.IO) {
                            val savedLabel = IPDialAppUpdater.exportApkToDownloads(
                                ctx,
                                apkFile,
                                _uiState.value.updateVersionName
                            )
                            mainHandler.post {
                                _uiState.update {
                                    it.copy(
                                        isDownloadingUpdate = false,
                                        updateDownloadProgress = 1f,
                                        updateDownloadStatus = "",
                                        updateDownloadError = "This update APK uses a different signing key (e.g. Release vs Debug build). A copy was saved to ${savedLabel.ifBlank { "Downloads" }}. Tap 'Uninstall & Install' or 'System Installer' below.",
                                        updateIsSignatureConflict = true,
                                        savedApkDownloadsLabel = savedLabel,
                                        hasPendingUpdateApk = true
                                    )
                                }
                            }
                        }
                        return@post
                    }

                    _uiState.update {
                        it.copy(
                            isDownloadingUpdate = false,
                            updateDownloadProgress = 1f,
                            updateDownloadStatus = "APK verified. Opening in-place installer (SIP accounts stay logged in)...",
                            updateDownloadError = "",
                            updateIsSignatureConflict = false,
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

    fun installPendingApkWithSystemInstaller(activity: Activity) {
        val pendingApk = IPDialAppUpdater.getPendingInstallApk(activity)
        if (pendingApk == null) {
            openUpdateDownloadUrl(activity)
            return
        }
        val canInstall = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            activity.packageManager.canRequestPackageInstalls()
        if (!canInstall) {
            IPDialAppUpdater.installApkInApp(activity, pendingApk)
            return
        }
        val ok = IPDialAppUpdater.launchFileProviderInstall(activity, pendingApk)
        if (!ok) {
            showStatusMessage("Could not open Android system installer")
        }
    }

    fun uninstallCurrentAppForUpdate(activity: Activity) {
        val pendingApk = IPDialAppUpdater.getPendingInstallApk(activity)
        viewModelScope.launch(Dispatchers.IO) {
            val savedLabel = if (pendingApk != null && _uiState.value.savedApkDownloadsLabel.isBlank()) {
                IPDialAppUpdater.exportApkToDownloads(activity, pendingApk, _uiState.value.updateVersionName)
            } else {
                _uiState.value.savedApkDownloadsLabel
            }
            mainHandler.post {
                if (savedLabel.isNotBlank()) {
                    _uiState.update { it.copy(savedApkDownloadsLabel = savedLabel) }
                    showStatusMessage("APK saved to $savedLabel. Uninstall old app, then tap the APK in Downloads.")
                }
                IPDialAppUpdater.launchUninstallCurrentApp(activity)
            }
        }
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
        if (IPDialAppUpdater.checkApkSignatureMatch(activity, pendingApk) == -1) {
            viewModelScope.launch(Dispatchers.IO) {
                val saved = _uiState.value.savedApkDownloadsLabel.ifBlank {
                    IPDialAppUpdater.exportApkToDownloads(activity, pendingApk, _uiState.value.updateVersionName)
                }
                mainHandler.post {
                    _uiState.update {
                        it.copy(
                            showExplicitUpdateDialog = true,
                            isDownloadingUpdate = false,
                            updateIsSignatureConflict = true,
                            savedApkDownloadsLabel = saved,
                            updateDownloadStatus = "",
                            updateDownloadError = "Different signing key detected. Saved copy to ${saved.ifBlank { "Downloads" }}. Tap 'Uninstall & Install' or 'System Installer'."
                        )
                    }
                }
            }
            return
        }
        _uiState.update {
            it.copy(
                showExplicitUpdateDialog = true,
                isDownloadingUpdate = false,
                updateDownloadError = "",
                updateIsSignatureConflict = false,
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
                        updateIsSignatureConflict = false,
                        savedApkDownloadsLabel = "",
                        updateDownloadStatus = cleanMsg,
                        updateDownloadError = ""
                    )
                }
                if (cleanMsg.isNotBlank()) showStatusMessage(cleanMsg)
            }
            "conflict" -> {
                val pendingApk = IPDialAppUpdater.getPendingInstallApk(ctx)
                if (pendingApk != null) {
                    viewModelScope.launch(Dispatchers.IO) {
                        val saved = IPDialAppUpdater.exportApkToDownloads(
                            ctx, pendingApk, _uiState.value.updateVersionName
                        )
                        mainHandler.post {
                            _uiState.update {
                                it.copy(
                                    isDownloadingUpdate = false,
                                    updateDownloadStatus = "",
                                    updateDownloadError = cleanMsg + if (saved.isNotBlank()) " A copy was saved to $saved." else "",
                                    updateIsSignatureConflict = true,
                                    savedApkDownloadsLabel = saved,
                                    hasPendingUpdateApk = true
                                )
                            }
                        }
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isDownloadingUpdate = false,
                            updateDownloadStatus = "",
                            updateDownloadError = cleanMsg,
                            updateIsSignatureConflict = true,
                            hasPendingUpdateApk = false
                        )
                    }
                }
                if (cleanMsg.isNotBlank()) showStatusMessage("Signature mismatch — saved APK to Downloads")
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
            val trimmedPreview = preview.trim()
            val msg = when {
                trimmedPreview.startsWith("{") || trimmedPreview.startsWith("[") -> trimmedPreview
                ok && trimmedPreview.isNotEmpty() -> trimmedPreview
                ok -> "Success • Live Balance: ${"$balance $currency".trim()}"
                else -> trimmedPreview.ifBlank { "Authorities Unavailable" }
            }
            _uiState.update {
                it.copy(
                    isTestingBalanceApi = false,
                    balanceApiTestResult = msg,
                    balanceText = if (ok && balance.isNotBlank()) balance else it.balanceText,
                    balanceCurrency = if (ok && currency.isNotBlank()) currency else it.balanceCurrency,
                    balanceApiTemplate = IPDialToolsStore.getRemoteBalanceApiTemplate(ctx),
                    sipApiEnabled = IPDialToolsStore.isRemoteSipApiEnabled(ctx),
                    sipApiAccessMode = IPDialToolsStore.getRemoteSipApiAccessMode(ctx),
                    sipApiMaintenance = IPDialToolsStore.isRemoteSipApiMaintenance(ctx),
                    sipApiMaintenanceMsg = IPDialToolsStore.getRemoteSipApiMaintenanceMsg(ctx),
                    sipApiShowUrl = IPDialToolsStore.isRemoteSipApiShowUrl(ctx),
                    sipApiAppKey = IPDialToolsStore.getRemoteSipApiAppKey(ctx),
                    sipApiGlobalLimit = IPDialToolsStore.getRemoteSipApiGlobalLimit(ctx),
                    sipApiGlobalUsed = IPDialToolsStore.getRemoteSipApiGlobalUsed(ctx)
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
        val sanitizedUrl = IPDialBalanceManager.normalizeCustomEndpointUrl(customUrl)
        IPDialFeatureStore.setBalanceApi(ctx, sanitizedUrl, token)
        IPDialBalanceManager.invalidateCache()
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
        val isLow = saved == SipHdAudioEngine.MODE_LOW_DATA
        PrivacyLockStore.setLowDataMode(ctx, isLow)
        val updatedCfg = PrivacyLockStore.getConfig(ctx)
        _uiState.update {
            it.copy(
                voiceQualityMode = saved,
                lowDataMode = isLow,
                privacyConfig = updatedCfg
            )
        }
        try { IPDialCore.sip(ctx).refreshVoiceQualityMode() } catch (_: Exception) {}
        val label = when (saved) {
            SipHdAudioEngine.MODE_BD_CARRIER -> "BD SIM Clear Voice (GP/Robi/Airtel/BL/Teletalk)"
            SipHdAudioEngine.MODE_LOW_DATA -> "Low-Data Saver (~65% less data)"
            SipHdAudioEngine.MODE_MOBILE_STABLE -> "Ultra-Stable Mobile Data"
            SipHdAudioEngine.MODE_WIFI_LOW_LATENCY -> "Low-Latency WiFi"
            else -> "Auto HD Adaptive"
        }
        showStatusMessage("Voice mode: $label")
    }

    private fun checkAdminFeatureGate(key: String, fallbackName: String): Boolean {
        val st = _uiState.value
        val ctrl = st.featureControls[key] ?: return true
        val label = ctrl.customTitle.takeIf { it.isNotBlank() } ?: fallbackName
        if (!ctrl.enabled) {
            showStatusMessage("$label is disabled by Administrator.")
            return false
        }
        if (ctrl.maintenance) {
            val msg = ctrl.maintenanceMessage.takeIf { it.isNotBlank() }
                ?: "$label is temporarily under maintenance. Please try again shortly."
            showStatusMessage(msg)
            return false
        }
        return true
    }

    fun setNoiseCancellationEnabled(enabled: Boolean) {
        if (!checkAdminFeatureGate("hd_voice_settings", "HD Voice & Noise Cancellation")) return
        IPDialToolsStore.setNoiseCancellationEnabled(ctx, enabled)
        _uiState.update { it.copy(noiseCancellationEnabled = enabled) }
        try {
            IPDialCore.sip(ctx).setNoiseCancellationEnabled(enabled)
        } catch (_: Exception) {}
        showStatusMessage(
            if (enabled) "Smart Noise Cancellation ON (HD Clear Voice)"
            else "Smart Noise Cancellation OFF"
        )
    }

    fun saveSipProxySettings(outboundProxy: String, regularProxy: String, useIpv6Sdp: Boolean) {
        if (!checkAdminFeatureGate("outbound_proxy", "Outbound Proxy & IPv6")) return
        val cleanOutbound = outboundProxy.trim()
        val cleanRegular = regularProxy.trim()
        IPDialFeatureStore.setSipProxySettings(ctx, cleanOutbound, cleanRegular, useIpv6Sdp)
        val savedOutbound = IPDialFeatureStore.getSipOutboundProxy(ctx)
        val savedRegular = IPDialFeatureStore.getSipRegularProxy(ctx)
        val savedIpv6 = IPDialFeatureStore.isSipUseIpv6Sdp(ctx)
        _uiState.update {
            it.copy(
                sipOutboundProxy = savedOutbound,
                sipRegularProxy = savedRegular,
                sipUseIpv6Sdp = savedIpv6,
                sipAccounts = readSipAccountsList()
            )
        }
        try {
            IPDialCore.sip(ctx).setProxyConfig(savedOutbound, savedRegular, savedIpv6)
        } catch (_: Exception) {}

        val usr = IPDialFeatureStore.getSipUser(ctx)
        val pw = IPDialFeatureStore.getSipPass(ctx)
        val srv = IPDialFeatureStore.getSipServer(ctx)
        val port = IPDialFeatureStore.getSipPort(ctx)
        if (usr.isNotBlank() && pw.isNotBlank() && srv.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    IPDialCore.sip(ctx).login(usr, pw, srv, port)
                } catch (_: Exception) {}
            }
        }
        val summary = buildString {
            append(if (savedOutbound.isNotBlank()) "Proxy: $savedOutbound" else "Direct SIP (no proxy)")
            if (savedRegular.isNotBlank()) append(" → $savedRegular")
            if (savedIpv6) append(" • IPv6 SDP ON")
        }
        showStatusMessage("Saved • $summary")
    }

    fun startSipVideoCall(targetRaw: String, displayName: String = "", alsoStartVoice: Boolean = false) {
        if (!checkAdminFeatureGate("sip_video_call", "SIP Video Call")) return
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

    fun canStartScreenShare(targetRaw: String): Boolean {
        if (!checkAdminFeatureGate("screen_share", "Screen Share")) return false
        val st = _uiState.value
        if (st.sipUsername.trim().isEmpty()) {
            showStatusMessage("Log in to your SIP account first")
            return false
        }
        val target = targetRaw.trim()
            .ifBlank { appMediaState.value.peerSip.trim() }
            .ifBlank { st.activeCallNumber.trim() }
        if (target.isEmpty()) {
            showStatusMessage("Enter a SIP ID to share your screen with")
            return false
        }
        return true
    }

    fun prepareScreenShareTarget(targetRaw: String, displayName: String = "") {
        val target = targetRaw.trim()
            .ifBlank { appMediaState.value.peerSip.trim() }
            .ifBlank { _uiState.value.activeCallNumber.trim() }
        val label = displayName.ifBlank {
            if (target.isNotBlank()) IPDialContactReader.lookupContactName(ctx, target).ifBlank { target } else ""
        }
        pendingScreenShareTarget = if (target.isNotBlank()) target to label else null
    }

    fun onScreenCapturePermissionResult(resultCode: Int, data: Intent?) {
        if (resultCode != Activity.RESULT_OK || data == null) {
            pendingScreenShareTarget = null
            showStatusMessage("Screen share permission cancelled")
            return
        }
        val grantCopy = try { Intent(data) } catch (_: Throwable) { data }
        val cur = appMediaState.value
        if (cur.active) {
            val peerLabel = cur.peerDisplay.ifBlank { cur.peerSip }
            IPDialMediaProjectionService.startForProjection(ctx, peerLabel) { startedFgs ->
                if (!startedFgs) {
                    IPDialMediaProjectionService.stopProjection(ctx)
                    showStatusMessage("Screen share service permission denied by Android")
                    return@startForProjection
                }
                val started = appMediaManager.startScreenShareWithGrant(resultCode, grantCopy)
                if (!started) {
                    IPDialMediaProjectionService.stopProjection(ctx)
                    showStatusMessage("Unable to start screen sharing on this device")
                } else {
                    updateOngoingCallNotification()
                }
            }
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
        val mySipFull = if (st.sipServer.isNotBlank() && !mySip.contains("@")) "$mySip@${st.sipServer}" else mySip

        // Start dedicated MediaProjection FGS FIRST and wait for confirmed startForeground() callback
        // before calling getMediaProjection() (strictly required on Android 14/15/16).
        IPDialMediaProjectionService.startForProjection(ctx, label) { startedFgs ->
            if (!startedFgs) {
                IPDialMediaProjectionService.stopProjection(ctx)
                showStatusMessage("Could not start screen sharing service on this device")
                return@startForProjection
            }
            appMediaManager.startOutgoingScreenShareSession(
                targetSip = target,
                targetDisplay = label,
                mySipUser = mySipFull,
                myDisplay = mySip,
                resultCode = resultCode,
                grantData = grantCopy
            ) { ok, err ->
                mainHandler.post {
                    updateOngoingCallNotification()
                    if (!ok && err.isNotBlank()) showStatusMessage(err)
                }
            }
        }
    }

    fun acceptIncomingMediaInvite(invite: IncomingMediaInvite, withCamera: Boolean) {
        appMediaManager.acceptIncomingInvite(invite, startMyCamera = withCamera) { ok, err ->
            mainHandler.post {
                updateOngoingCallNotification()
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
        updateOngoingCallNotification()
    }

    fun stopMediaSession() {
        appMediaManager.stopAll(notifyRemote = true)
        updateOngoingCallNotification()
    }

    // =========================================================================
    // @Tag Private Calling, QR Codes, Rooms, Voice Notes & Smart Privacy Lock
    // =========================================================================

    private fun setupTagAndPrivacyManagers() {
        val cfg = PrivacyLockStore.getConfig(ctx)
        val cachedTag = PrivacyLockStore.getCachedTagHandle(ctx)
        val savedVoiceMode = IPDialToolsStore.getVoiceQualityMode(ctx)
        val lowData = cfg.lowDataMode || savedVoiceMode == SipHdAudioEngine.MODE_LOW_DATA
        if (lowData != cfg.lowDataMode) {
            PrivacyLockStore.setLowDataMode(ctx, lowData)
        }
        val finalCfg = PrivacyLockStore.getConfig(ctx)
        _uiState.update {
            it.copy(
                myTagHandle = cachedTag,
                lowDataMode = lowData,
                privacyLockEnabled = finalCfg.lockEnabled,
                calculatorDisguiseEnabled = finalCfg.calculatorDisguise,
                isAppLocked = finalCfg.lockEnabled,
                privacyConfig = finalCfg
            )
        }

        tagManager.onStatusMessage = { msg ->
            mainHandler.post {
                if (msg.isNotBlank()) showStatusMessage(msg)
            }
        }
        tagManager.onIncomingTagCallAlert = { invite ->
            mainHandler.post {
                if (_uiState.value.isDecoyMode) return@post
                try {
                    IPDialCallNotificationManager.showIncomingTagCallNotification(
                        ctx,
                        invite.callId,
                        invite.callerTag,
                        invite.callerDisplay.ifBlank { "@${invite.callerTag}" },
                        invite.lowData
                    )
                } catch (_: Throwable) {}
                try {
                    IPDialSoundManager.startIncomingRingtone(ctx)
                } catch (_: Throwable) {}
            }
        }
        tagManager.onCallEndedUnanswered = { peerTag, peerDisplay, _ ->
            mainHandler.post {
                val clean = QrCodeHelper.normalizeTag(peerTag)
                if (clean.isNotEmpty() && !_uiState.value.isDecoyMode) {
                    _uiState.update {
                        it.copy(missedTagCallPromptPeer = clean to peerDisplay.ifBlank { "@$clean" })
                    }
                }
            }
        }
        tagManager.onCallStateChanged = {
            mainHandler.post {
                val tc = activeTagCall.value
                val rm = activeVoiceRoom.value
                if (tc.active || rm.active) {
                    IPDialCallNotificationManager.cancelIncomingTagCallNotification(ctx)
                    updateOngoingCallNotification()
                } else {
                    if (incomingTagCall.value == null) {
                        IPDialCallNotificationManager.cancelIncomingTagCallNotification(ctx)
                    }
                    updateOngoingCallNotification()
                }
                val liveTag = tagHubState.value.profile.tagHandle.ifBlank {
                    PrivacyLockStore.getCachedTagHandle(ctx)
                }
                if (liveTag != _uiState.value.myTagHandle) {
                    _uiState.update { it.copy(myTagHandle = liveTag) }
                }
                val burned = rm.burnedNotice
                if (!burned.isNullOrBlank()) {
                    showStatusMessage(burned)
                    tagManager.clearBurnedNotice()
                }
            }
        }

        offlineLanEngine.onStatusMessage = { msg ->
            mainHandler.post {
                if (msg.isNotBlank()) showStatusMessage(msg)
            }
        }
        offlineLanEngine.onIncomingCallAlert = { invite ->
            mainHandler.post {
                if (_uiState.value.isDecoyMode) return@post
                try {
                    IPDialCallNotificationManager.showIncomingTagCallNotification(
                        ctx,
                        invite.callId,
                        invite.callerTag,
                        invite.callerDisplay.ifBlank { "@${invite.callerTag} (Offline 0 MB)" },
                        invite.lowData
                    )
                } catch (_: Throwable) {}
                try {
                    IPDialSoundManager.startIncomingRingtone(ctx)
                } catch (_: Throwable) {}
            }
        }
        offlineLanEngine.onCallStateChanged = {
            mainHandler.post {
                val lc = activeLanCall.value
                if (lc.active) {
                    IPDialCallNotificationManager.cancelIncomingTagCallNotification(ctx)
                } else if (incomingLanCall.value == null && incomingTagCall.value == null) {
                    try { IPDialSoundManager.stopAll() } catch (_: Throwable) {}
                    IPDialCallNotificationManager.cancelIncomingTagCallNotification(ctx)
                }
                updateOngoingCallNotification()
            }
        }
        try { offlineLanEngine.start() } catch (_: Throwable) {}

        voiceNoteManager.onAutoCapReached = {
            mainHandler.post {
                showStatusMessage("Voice note reached 60s limit — sending...")
                stopAndSendVoiceNote()
            }
        }

        viewModelScope.launch {
            tagHubState.collect { hub ->
                val handle = hub.profile.tagHandle.trim()
                if (handle.isNotEmpty() && handle != _uiState.value.myTagHandle) {
                    _uiState.update { it.copy(myTagHandle = handle) }
                }
            }
        }

        tagCallPollJob?.cancel()
        tagCallPollJob = viewModelScope.launch(Dispatchers.IO) {
            delay(1800L)
            if (IPDialRemoteConfigManager.hasRawNetworkTransport(ctx)) {
                try { tagManager.refreshProfileAsync() } catch (_: Throwable) {}
                try { tagManager.refreshBlockedTagsAsync() } catch (_: Throwable) {}
                if (PrivacyLockStore.getCachedTagHandle(ctx).isNotEmpty()) {
                    try { tagManager.refreshVoiceNotesAsync() } catch (_: Throwable) {}
                }
            }
            while (isActive) {
                try {
                    if (isAppInForeground &&
                        !_uiState.value.isDecoyMode &&
                        PrivacyLockStore.getCachedTagHandle(ctx).isNotEmpty() &&
                        !activeTagCall.value.active &&
                        IPDialRemoteConfigManager.hasRawNetworkTransport(ctx)
                    ) {
                        tagManager.pollIncomingTagCallSync()
                    }
                } catch (_: Throwable) {}
                delay(3500L)
            }
        }
    }

    private fun refreshPrivacyUiState() {
        val cfg = PrivacyLockStore.getConfig(ctx)
        _uiState.update {
            it.copy(
                privacyConfig = cfg,
                privacyLockEnabled = cfg.lockEnabled,
                calculatorDisguiseEnabled = cfg.calculatorDisguise,
                lowDataMode = cfg.lowDataMode
            )
        }
    }

    fun openTagHub(initialTab: Int = 0, prefillRoomCode: String = "") {
        if (!checkAdminFeatureGate("tag_calling", "@Tag Private Calling")) return
        _uiState.update {
            it.copy(
                showTagHubSheet = true,
                tagHubInitialTab = initialTab.coerceIn(0, 3),
                tagHubPrefillRoomCode = prefillRoomCode.trim().uppercase()
            )
        }
        if (!_uiState.value.isDecoyMode) {
            offlineLanEngine.refreshDiscoveryNow()
            refreshTagHubAll()
        }
    }

    fun closeTagHub() {
        voiceNoteManager.stopPlayback()
        _uiState.update { it.copy(showTagHubSheet = false, tagHubPrefillRoomCode = "") }
    }

    fun openQrScanner() {
        if (!checkAdminFeatureGate("tag_calling", "@Tag QR Calling")) return
        _uiState.update { it.copy(showQrScanner = true) }
    }

    fun closeQrScanner() {
        _uiState.update { it.copy(showQrScanner = false) }
    }

    fun openPrivacySheet() {
        if (!checkAdminFeatureGate("privacy_decoy_lock", "Privacy & Decoy Lock")) return
        refreshPrivacyUiState()
        if (!_uiState.value.isDecoyMode) {
            tagManager.refreshBlockedTagsAsync()
        }
        _uiState.update { it.copy(showPrivacySheet = true) }
    }

    fun closePrivacySheet() {
        _uiState.update { it.copy(showPrivacySheet = false) }
    }

    fun verifyAppPin(pin: String): PrivacyLockStore.PinCheckResult =
        PrivacyLockStore.verifyPin(ctx, pin)

    fun onUnlockedReal() {
        _uiState.update { it.copy(isAppLocked = false, isDecoyMode = false) }
        refreshPrivacyUiState()
        if (PrivacyLockStore.getCachedTagHandle(ctx).isNotEmpty()) {
            tagManager.refreshVoiceNotesAsync()
        }
    }

    fun onUnlockedDecoy() {
        voiceNoteManager.stopPlayback()
        _uiState.update {
            it.copy(
                isAppLocked = false,
                isDecoyMode = true,
                showTagHubSheet = false,
                showPrivacySheet = false,
                showQrScanner = false,
                missedTagCallPromptPeer = null,
                voiceNoteTargetTag = null,
                reportTargetTag = null
            )
        }
    }

    fun lockAppNow() {
        if (!PrivacyLockStore.getConfig(ctx).lockEnabled) {
            showStatusMessage("Set a PIN first in Privacy & Decoy Lock")
            return
        }
        voiceNoteManager.stopPlayback()
        _uiState.update {
            it.copy(
                isAppLocked = true,
                showTagHubSheet = false,
                showPrivacySheet = false,
                showQrScanner = false
            )
        }
    }

    fun saveRealPin(pin: String) {
        if (_uiState.value.isDecoyMode) {
            showStatusMessage("Unlock with your main PIN to change lock settings")
            return
        }
        if (PrivacyLockStore.setRealPin(ctx, pin, enableLock = true)) {
            refreshPrivacyUiState()
            showStatusMessage("App Lock PIN saved securely")
        } else {
            showStatusMessage("PIN must be 4 to 8 digits")
        }
    }

    fun toggleLockEnabled(enabled: Boolean) {
        if (_uiState.value.isDecoyMode) return
        val cfg = PrivacyLockStore.getConfig(ctx)
        if (enabled && !cfg.hasRealPin) {
            showStatusMessage("Create a 4–8 digit PIN first")
            return
        }
        PrivacyLockStore.setLockEnabled(ctx, enabled)
        refreshPrivacyUiState()
        showStatusMessage(if (enabled) "App Lock enabled" else "App Lock paused")
    }

    fun disableAndClearLock() {
        if (_uiState.value.isDecoyMode) return
        PrivacyLockStore.disableAndClearLock(ctx)
        refreshPrivacyUiState()
        _uiState.update { it.copy(isAppLocked = false, isDecoyMode = false) }
        showStatusMessage("App Lock and Decoy PIN cleared")
    }

    fun saveDecoyPin(pin: String) {
        if (_uiState.value.isDecoyMode) return
        if (!PrivacyLockStore.getConfig(ctx).hasRealPin) {
            showStatusMessage("Set your Real App PIN first")
            return
        }
        if (PrivacyLockStore.setDecoyPin(ctx, pin)) {
            refreshPrivacyUiState()
            showStatusMessage("Decoy PIN saved — entering it opens an empty private view")
        } else {
            showStatusMessage("Decoy PIN must be 4–8 digits and different from your Real PIN")
        }
    }

    fun clearDecoyPin() {
        if (_uiState.value.isDecoyMode) return
        PrivacyLockStore.clearDecoyPin(ctx)
        refreshPrivacyUiState()
        showStatusMessage("Decoy PIN removed")
    }

    fun toggleCalculatorDisguise(enabled: Boolean) {
        if (_uiState.value.isDecoyMode) return
        PrivacyLockStore.setCalculatorDisguise(ctx, enabled)
        refreshPrivacyUiState()
        showStatusMessage(
            if (enabled) "Calculator Disguise enabled (type PIN then = to unlock)"
            else "Standard PIN keypad selected"
        )
    }

    fun setAutoLockDelay(delayMs: Long) {
        if (_uiState.value.isDecoyMode) return
        PrivacyLockStore.setAutoLockDelayMs(ctx, delayMs)
        refreshPrivacyUiState()
    }

    fun toggleHideFromDirectory(hide: Boolean) {
        if (_uiState.value.isDecoyMode) return
        PrivacyLockStore.setHideFromDirectory(ctx, hide)
        refreshPrivacyUiState()
        if (PrivacyLockStore.getCachedTagHandle(ctx).isNotEmpty()) {
            tagManager.updateHideFromDirectoryAsync(hide) { ok, msg ->
                mainHandler.post {
                    if (msg.isNotBlank()) showStatusMessage(msg)
                    else if (ok) showStatusMessage(if (hide) "Hidden from public directory" else "Visible in @tag directory")
                }
            }
        } else {
            showStatusMessage(if (hide) "Directory hide saved for when you claim a @tag" else "Visible in directory when claimed")
        }
    }

    fun setLowDataMode(enabled: Boolean) {
        val targetMode = if (enabled) SipHdAudioEngine.MODE_LOW_DATA else SipHdAudioEngine.MODE_AUTO
        setVoiceQualityMode(targetMode)
    }

    fun toggleLowDataMode() {
        setLowDataMode(!_uiState.value.lowDataMode)
    }

    fun refreshTagHubAll() {
        if (_uiState.value.isDecoyMode) return
        offlineLanEngine.refreshDiscoveryNow()
        tagManager.refreshProfileAsync()
        tagManager.searchDirectoryAsync(tagHubState.value.directoryQuery)
        tagManager.refreshVoiceNotesAsync()
        tagManager.refreshBlockedTagsAsync()
    }

    fun refreshNearbyLanPeers() {
        offlineLanEngine.refreshDiscoveryNow()
        val ip = offlineLanEngine.localIp.value
        if (ip.isBlank()) {
            showStatusMessage("Connect to Wi-Fi or turn on Mobile Hotspot for 0 MB nearby calling")
        } else {
            showStatusMessage("Scanning nearby Wi-Fi/Hotspot ($ip)...")
        }
    }

    fun syncTagProfileNow() {
        if (_uiState.value.isDecoyMode) return
        val prof = tagHubState.value.profile
        val handle = prof.tagHandle.ifBlank { PrivacyLockStore.getCachedTagHandle(ctx) }
        if (handle.isBlank()) {
            showStatusMessage("Claim a @tag first")
            return
        }
        saveTagProfile(
            handle = handle,
            displayName = prof.displayName.ifBlank { PrivacyLockStore.getCachedDisplayName(ctx) },
            bio = prof.bio.ifBlank { PrivacyLockStore.getCachedBio(ctx) },
            hideFromDirectory = prof.hideFromDirectory,
            lowDataPref = prof.lowDataPref
        )
    }

    fun saveTagProfile(
        handle: String,
        displayName: String,
        bio: String,
        hideFromDirectory: Boolean,
        lowDataPref: Boolean
    ) {
        if (_uiState.value.isDecoyMode) {
            showStatusMessage("Unavailable right now")
            return
        }
        PrivacyLockStore.setHideFromDirectory(ctx, hideFromDirectory)
        PrivacyLockStore.setLowDataMode(ctx, lowDataPref)
        if (lowDataPref) {
            IPDialToolsStore.setVoiceQualityMode(ctx, SipHdAudioEngine.MODE_LOW_DATA)
        } else if (IPDialToolsStore.getVoiceQualityMode(ctx) == SipHdAudioEngine.MODE_LOW_DATA) {
            IPDialToolsStore.setVoiceQualityMode(ctx, SipHdAudioEngine.MODE_AUTO)
        }
        refreshPrivacyUiState()
        tagManager.saveProfileAsync(
            rawHandle = handle,
            displayName = displayName,
            bio = bio,
            hideFromDirectory = hideFromDirectory,
            lowDataPref = lowDataPref
        ) { ok, msg ->
            mainHandler.post {
                if (ok) {
                    val saved = PrivacyLockStore.getCachedTagHandle(ctx)
                    _uiState.update { it.copy(myTagHandle = saved, voiceQualityMode = IPDialToolsStore.getVoiceQualityMode(ctx)) }
                }
                if (msg.isNotBlank()) showStatusMessage(msg)
            }
        }
    }

    fun searchTagDirectory(query: String) {
        if (_uiState.value.isDecoyMode) return
        tagManager.searchDirectoryAsync(query)
    }

    fun startTagCall(targetTag: String, displayName: String = "", lanIpHint: String = "") {
        if (_uiState.value.isDecoyMode) {
            showStatusMessage("Claim a @tag first to place a call")
            return
        }
        val cleanIpHint = lanIpHint.trim()
        if (QrCodeHelper.isPrivateLanIpv4(targetTag.trim())) {
            startOfflineLanCall(targetTag.trim(), "", displayName.ifBlank { "Nearby ${targetTag.trim()}" })
            return
        }
        val clean = QrCodeHelper.normalizeTag(targetTag)
        if (!QrCodeHelper.isValidTag(clean)) {
            showStatusMessage("Enter a valid @tag handle (3–24 letters, numbers, _)")
            return
        }
        val nearbyPeer = offlineLanEngine.findPeerByTag(clean)
        val offlineNow = !_uiState.value.networkOnline ||
            !IPDialRemoteConfigManager.hasRawNetworkTransport(ctx) ||
            tagHubState.value.serverNeedsUpdate
        if (offlineNow) {
            val targetIp = when {
                QrCodeHelper.isPrivateLanIpv4(cleanIpHint) -> cleanIpHint
                nearbyPeer != null -> nearbyPeer.ipAddress
                else -> ""
            }
            if (targetIp.isNotEmpty()) {
                startOfflineLanCall(
                    ipAddress = targetIp,
                    peerTag = clean,
                    displayName = displayName.ifBlank { nearbyPeer?.label ?: "@$clean" }
                )
                return
            }
        }
        if (PrivacyLockStore.getCachedTagHandle(ctx).isEmpty()) {
            showStatusMessage("Claim your @tag first to call @$clean")
            openTagHub(initialTab = 0)
            return
        }
        _uiState.update { it.copy(showQrScanner = false, showTagHubSheet = false) }
        tagManager.startOutgoingTagCall(clean, displayName)
    }

    fun startOfflineLanCall(ipAddress: String, peerTag: String = "", displayName: String = "") {
        if (!checkAdminFeatureGate("offline_lan_call", "Offline LAN Calling")) return
        if (_uiState.value.isDecoyMode) {
            showStatusMessage("Unavailable right now")
            return
        }
        val cleanIp = ipAddress.trim()
        if (!QrCodeHelper.isPrivateLanIpv4(cleanIp)) {
            showStatusMessage("Enter a valid local Wi-Fi or Hotspot IP (e.g. 192.168.x.x)")
            return
        }
        _uiState.update { it.copy(showQrScanner = false, showTagHubSheet = false) }
        offlineLanEngine.callPeer(cleanIp, peerTag, displayName)
    }

    fun acceptIncomingTagCall(call: IncomingTagCall? = incomingLanCall.value ?: incomingTagCall.value) {
        try { IPDialSoundManager.stopAll() } catch (_: Throwable) {}
        IPDialCallNotificationManager.cancelIncomingTagCallNotification(ctx)
        val lanInv = incomingLanCall.value
        if (lanInv != null && (call == null || call.callId == lanInv.callId || call.callId.startsWith("lan_"))) {
            offlineLanEngine.acceptIncoming()
            return
        }
        if (call != null) {
            tagManager.acceptIncomingTagCall(call)
        }
    }

    fun rejectIncomingTagCall(call: IncomingTagCall? = incomingLanCall.value ?: incomingTagCall.value) {
        try { IPDialSoundManager.stopAll() } catch (_: Throwable) {}
        IPDialCallNotificationManager.cancelIncomingTagCallNotification(ctx)
        val lanInv = incomingLanCall.value
        if (lanInv != null && (call == null || call.callId == lanInv.callId || call.callId.startsWith("lan_"))) {
            offlineLanEngine.rejectIncoming()
            return
        }
        if (call != null) {
            tagManager.rejectIncomingTagCall(call)
        }
    }

    fun handleIncomingTagCallFromIntent(
        action: String,
        callId: String,
        callerTag: String,
        callerDisplay: String,
        lowData: Boolean
    ) {
        val cleanId = callId.trim()
        val cleanTag = QrCodeHelper.normalizeTag(callerTag)
        if (cleanId.isEmpty() || cleanTag.isEmpty()) return
        val lanInv = incomingLanCall.value?.takeIf { it.callId == cleanId }
        if (lanInv != null || cleanId.startsWith("lan_")) {
            when (action.uppercase(Locale.US)) {
                "ANSWER" -> acceptIncomingTagCall(lanInv)
                "REJECT" -> rejectIncomingTagCall(lanInv)
            }
            return
        }
        val invite = incomingTagCall.value?.takeIf { it.callId == cleanId } ?: IncomingTagCall(
            callId = cleanId,
            callerTag = cleanTag,
            callerDisplay = callerDisplay.ifBlank { "@$cleanTag" },
            lowData = lowData,
            createdAt = System.currentTimeMillis() / 1000L
        )
        when (action.uppercase(Locale.US)) {
            "ANSWER" -> acceptIncomingTagCall(invite)
            "REJECT" -> rejectIncomingTagCall(invite)
            else -> {
                viewModelScope.launch(Dispatchers.IO) {
                    try { tagManager.pollIncomingTagCallSync() } catch (_: Throwable) {}
                }
            }
        }
    }

    fun endActiveTagCall() {
        if (activeLanCall.value.active) {
            offlineLanEngine.endCall(notifyPeer = true)
        } else {
            tagManager.endActiveTagCall()
        }
        IPDialCallNotificationManager.cancelIncomingTagCallNotification(ctx)
        updateOngoingCallNotification()
    }

    fun toggleTagCallMute() {
        if (activeLanCall.value.active) {
            offlineLanEngine.toggleMute()
        } else {
            tagManager.toggleTagCallMute()
        }
        updateOngoingCallNotification()
    }

    fun toggleTagCallSpeaker() {
        if (activeLanCall.value.active) {
            offlineLanEngine.toggleSpeaker()
        } else {
            tagManager.toggleTagCallSpeaker()
        }
        updateOngoingCallNotification()
    }

    fun toggleTagCallLowData() {
        if (activeLanCall.value.active) {
            offlineLanEngine.toggleLowData()
        } else {
            tagManager.toggleTagCallLowData()
        }
        updateOngoingCallNotification()
    }

    fun createVoiceRoom(title: String, isBurnable: Boolean, pin: String) {
        if (!checkAdminFeatureGate("voice_rooms", "Voice & Secret Rooms")) return
        if (_uiState.value.isDecoyMode) {
            showStatusMessage("Claim a @tag first to host a room")
            return
        }
        if (PrivacyLockStore.getCachedTagHandle(ctx).isEmpty()) {
            showStatusMessage("Claim your @tag first to create a voice room")
            openTagHub(initialTab = 0)
            return
        }
        tagManager.createRoomAsync(title, isBurnable, pin) { ok, msg ->
            mainHandler.post {
                if (ok) {
                    _uiState.update { it.copy(showTagHubSheet = false, showQrScanner = false) }
                    updateOngoingCallNotification()
                }
                if (msg.isNotBlank()) showStatusMessage(msg)
            }
        }
    }

    fun joinVoiceRoom(code: String, pin: String) {
        if (!checkAdminFeatureGate("voice_rooms", "Voice & Secret Rooms")) return
        if (_uiState.value.isDecoyMode) {
            showStatusMessage("Unable to join room right now")
            return
        }
        if (PrivacyLockStore.getCachedTagHandle(ctx).isEmpty()) {
            showStatusMessage("Claim your @tag first to join a room")
            openTagHub(initialTab = 0)
            return
        }
        tagManager.joinRoomAsync(code.trim().uppercase(), pin.trim()) { ok, _, msg ->
            mainHandler.post {
                if (ok) {
                    _uiState.update { it.copy(showTagHubSheet = false, showQrScanner = false, tagHubPrefillRoomCode = "") }
                    updateOngoingCallNotification()
                }
                if (msg.isNotBlank()) showStatusMessage(msg)
            }
        }
    }

    fun leaveOrBurnVoiceRoom(burn: Boolean) {
        tagManager.leaveOrBurnRoom(burn)
        updateOngoingCallNotification()
    }

    fun toggleRoomMute() {
        tagManager.toggleRoomMute()
        updateOngoingCallNotification()
    }

    fun toggleRoomSpeaker() {
        tagManager.toggleRoomSpeaker()
        updateOngoingCallNotification()
    }

    fun toggleRoomLowData() {
        tagManager.toggleRoomLowData()
        updateOngoingCallNotification()
    }

    fun setRoomChatOpen(open: Boolean) {
        tagManager.setRoomChatOpen(open)
    }

    fun sendRoomChat(body: String) {
        tagManager.sendRoomChatMessage(body)
    }

    fun sendInCallChat(body: String) {
        if (activeLanCall.value.active) {
            offlineLanEngine.sendChat(body)
            return
        }
        val snap = _uiState.value
        val label = snap.myTagHandle.takeIf { it.isNotBlank() }?.let { "@$it" }
            ?: snap.sipUsername.takeIf { it.isNotBlank() }
            ?: "You"
        tagManager.sendInCallChatMessage(body, label)
    }

    fun setInCallChatVisible(visible: Boolean) {
        if (activeLanCall.value.active) {
            offlineLanEngine.setChatVisible(visible)
        } else {
            tagManager.setInCallChatVisible(visible)
        }
    }

    fun openVoiceNoteRecorder(targetTag: String, contextNote: String = "") {
        val clean = QrCodeHelper.normalizeTag(targetTag)
        if (clean.isEmpty()) {
            showStatusMessage("Select a valid @tag recipient first")
            return
        }
        if (PrivacyLockStore.getCachedTagHandle(ctx).isEmpty()) {
            showStatusMessage("Claim your @tag first to send voice notes")
            openTagHub(initialTab = 0)
            return
        }
        voiceNoteManager.cancelRecording()
        _uiState.update {
            it.copy(
                voiceNoteTargetTag = clean,
                voiceNoteContextNote = contextNote,
                missedTagCallPromptPeer = null
            )
        }
    }

    fun closeVoiceNoteRecorder() {
        voiceNoteManager.cancelRecording()
        voiceNoteManager.setSending(false)
        _uiState.update { it.copy(voiceNoteTargetTag = null, voiceNoteContextNote = "") }
    }

    fun startVoiceNoteRecording() {
        val target = _uiState.value.voiceNoteTargetTag ?: return
        val err = voiceNoteManager.startRecording(
            targetTag = target,
            contextNote = _uiState.value.voiceNoteContextNote,
            lowDataMode = _uiState.value.lowDataMode
        )
        if (!err.isNullOrBlank()) {
            showStatusMessage(err)
        }
    }

    fun stopAndSendVoiceNote() {
        val target = _uiState.value.voiceNoteTargetTag ?: return
        val contextNote = _uiState.value.voiceNoteContextNote
        val clip = voiceNoteManager.stopAndFinalizeRecording()
        if (clip == null) {
            showStatusMessage("Recording too short — please speak at least 1 second")
            return
        }
        voiceNoteManager.setSending(true)
        tagManager.sendVoiceNoteAsync(target, clip, contextNote) { ok, msg ->
            mainHandler.post {
                voiceNoteManager.setSending(false)
                try { clip.file.delete() } catch (_: Throwable) {}
                if (ok) {
                    _uiState.update { it.copy(voiceNoteTargetTag = null, voiceNoteContextNote = "") }
                    showStatusMessage("Voice note sent to @$target (${clip.durationSec}s)")
                    tagManager.refreshVoiceNotesAsync()
                } else {
                    showStatusMessage(msg.ifBlank { "Failed to send voice note" })
                }
            }
        }
    }

    fun playOrStopVoiceNote(item: TagVoiceNoteItem) {
        if (voiceNotePlaybackState.value.playingNoteId == item.noteId) {
            voiceNoteManager.stopPlayback()
            return
        }
        val cached = voiceNoteManager.getCachedNoteFile(item.noteId, item.codec)
        if (cached.exists() && cached.length() > 128L) {
            voiceNoteManager.playFile(item.noteId, cached) { err ->
                mainHandler.post { showStatusMessage(err) }
            }
            return
        }
        voiceNoteManager.setLoadingNote(item.noteId)
        tagManager.fetchVoiceNoteAudioAsync(item.noteId) { ok, b64, codec, err ->
            mainHandler.post {
                if (ok && !b64.isNullOrBlank()) {
                    voiceNoteManager.playBase64Note(item.noteId, b64, codec.ifBlank { item.codec }) { playErr ->
                        mainHandler.post { showStatusMessage(playErr) }
                    }
                    tagManager.refreshVoiceNotesAsync()
                } else {
                    voiceNoteManager.setLoadingNote(null)
                    showStatusMessage(err.ifBlank { "Could not load voice note" })
                }
            }
        }
    }

    fun deleteVoiceNote(noteId: String) {
        if (voiceNotePlaybackState.value.playingNoteId == noteId) {
            voiceNoteManager.stopPlayback()
        }
        tagManager.deleteVoiceNoteAsync(noteId)
        showStatusMessage("Voice note deleted")
    }

    fun blockTagUser(targetTag: String) {
        val clean = QrCodeHelper.normalizeTag(targetTag)
        if (clean.isEmpty()) return
        tagManager.setTagBlockedAsync(clean, blocked = true) { ok, msg ->
            mainHandler.post {
                showStatusMessage(msg.ifBlank { if (ok) "Blocked @$clean" else "Could not block @$clean" })
            }
        }
    }

    fun unblockTagUser(targetTag: String) {
        val clean = QrCodeHelper.normalizeTag(targetTag)
        if (clean.isEmpty()) return
        tagManager.setTagBlockedAsync(clean, blocked = false) { ok, msg ->
            mainHandler.post {
                showStatusMessage(msg.ifBlank { if (ok) "Unblocked @$clean" else "Could not unblock @$clean" })
            }
        }
    }

    fun openReportTagDialog(targetTag: String) {
        val clean = QrCodeHelper.normalizeTag(targetTag)
        if (clean.isEmpty()) return
        _uiState.update { it.copy(reportTargetTag = clean) }
    }

    fun closeReportTagDialog() {
        _uiState.update { it.copy(reportTargetTag = null) }
    }

    fun submitTagReport(reason: String, details: String, alsoBlock: Boolean) {
        val target = _uiState.value.reportTargetTag ?: return
        _uiState.update { it.copy(reportTargetTag = null) }
        tagManager.reportTagUserAsync(target, reason, details, alsoBlock) { ok, msg ->
            mainHandler.post {
                showStatusMessage(
                    msg.ifBlank {
                        if (ok) "Report submitted for @$target" else "Could not submit report"
                    }
                )
            }
        }
    }

    fun dismissMissedTagCallPrompt() {
        _uiState.update { it.copy(missedTagCallPromptPeer = null) }
    }

    fun handleSalamQrOrLink(rawText: String) {
        val parsed = QrCodeHelper.parseSalamPayload(rawText)
        if (parsed == null) {
            showStatusMessage("Not a valid Salam Caller @tag or Room QR/link")
            return
        }
        _uiState.update { it.copy(showQrScanner = false) }
        when (parsed) {
            is QrCodeHelper.ParsedSalamLink.Tag -> {
                val hasLan = QrCodeHelper.isPrivateLanIpv4(parsed.lanIp)
                val offlineNow = !_uiState.value.networkOnline ||
                    !IPDialRemoteConfigManager.hasRawNetworkTransport(ctx) ||
                    tagHubState.value.serverNeedsUpdate
                if (offlineNow && hasLan) {
                    startOfflineLanCall(parsed.lanIp, parsed.handle, "@${parsed.handle}")
                } else if (PrivacyLockStore.getCachedTagHandle(ctx).isEmpty() && !hasLan) {
                    showStatusMessage("Detected @${parsed.handle} — claim your @tag first to call")
                    openTagHub(initialTab = 0)
                } else {
                    startTagCall(parsed.handle, "@${parsed.handle}", parsed.lanIp)
                }
            }
            is QrCodeHelper.ParsedSalamLink.Room -> {
                showStatusMessage("Room ${parsed.code} detected — enter PIN if required")
                openTagHub(initialTab = 2, prefillRoomCode = parsed.code)
            }
            is QrCodeHelper.ParsedSalamLink.DirectLanIp -> {
                startOfflineLanCall(parsed.ip, "", parsed.label.ifBlank { "Nearby ${parsed.ip}" })
            }
        }
    }

    fun decodeQrFromGalleryUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                ctx.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    mainHandler.post { showStatusMessage("Could not read selected image") }
                    return@launch
                }
                var sample = 1
                val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
                while (maxSide / sample > 1400) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = ctx.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
                if (bmp == null) {
                    mainHandler.post { showStatusMessage("Could not decode selected image") }
                    return@launch
                }
                val text = try {
                    QrCodeHelper.decodeFromBitmap(bmp)
                } finally {
                    if (!bmp.isRecycled) bmp.recycle()
                }
                mainHandler.post {
                    if (text.isNullOrBlank()) {
                        showStatusMessage("No QR code found in selected image")
                    } else {
                        handleSalamQrOrLink(text)
                    }
                }
            } catch (t: Throwable) {
                mainHandler.post {
                    showStatusMessage("Failed to scan image: ${t.message ?: "error"}")
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        tagCallPollJob?.cancel()
        offlineLanEngine.release()
        tagManager.release()
        voiceNoteManager.release()
        IPDialCallNotificationManager.cancelIncomingTagCallNotification(ctx)
        networkMonitorJob?.cancel()
        try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            vmNetworkCallback?.let { cm?.unregisterNetworkCallback(it) }
            vmNetworkCallback = null
        } catch (_: Throwable) {}
        mediaInvitePollJob?.cancel()
        appMediaManager.stopAll(notifyRemote = true)
        IPDialCallNotificationManager.cancelOngoingCallNotification(ctx)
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
        try {
            telecomCallReceiver?.let { ctx.unregisterReceiver(it) }
        } catch (_: Exception) {}
        try {
            smsContentObserver?.let { ctx.contentResolver.unregisterContentObserver(it) }
            smsContentObserver = null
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
