package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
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

data class SpeedDialSlot(
    val slot: Int,
    val name: String,
    val number: String,
    val preferredChannel: String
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
    val carrier: String,
    val hasHandle: Boolean
)

enum class CallScreenMode {
    NONE,
    INCOMING_SIP,
    ACTIVE_SIP
}

data class DialerUiState(
    val selectedTab: Int = 2, // 0: Recents, 1: Contacts, 2: Dial Pad, 3: Favorites, 4: Settings
    val dialedNumber: String = "",
    val contactSuggestions: List<IPDialContactReader.ContactItem> = emptyList(),
    val contacts: List<IPDialContactReader.ContactItem> = emptyList(),
    val contactsQuery: String = "",
    val history: List<CallHistoryRecord> = emptyList(),
    val historyFilter: String = "ALL",
    val speedDials: List<SpeedDialSlot> = emptyList(),
    val recordings: List<RecordingEntry> = emptyList(),
    val playingRecordingPath: String? = null,

    // SIM & Routing
    val simSlots: List<SimDisplayInfo> = listOf(
        SimDisplayInfo(0, "SIM 1", "Ready", false),
        SimDisplayInfo(1, "SIM 2", "Ready", false)
    ),
    val defaultChannel: String = IPDialFeatureStore.CHANNEL_ASK,
    val rememberedChannelForInput: String = "",
    val pendingDialTarget: String? = null,
    val showChannelPicker: Boolean = false,

    // SIP Account & Balance
    val sipUsername: String = "",
    val sipPassword: String = "",
    val sipServer: String = "",
    val sipPort: String = "5060",
    val sipTransport: String = "UDP",
    val sipAccountName: String = "",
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

    // Active Call & Recording Disclosure
    val callScreenMode: CallScreenMode = CallScreenMode.NONE,
    val activeCallNumber: String = "",
    val activeCallStatus: String = "",
    val activeCallDurationSec: Long = 0L,
    val isCallConnected: Boolean = false,
    val isMuted: Boolean = false,
    val isSpeaker: Boolean = false,
    val isOnHold: Boolean = false,
    val isRecordingActive: Boolean = false,
    val showInCallKeypad: Boolean = false,

    // Settings & Permissions
    val autoRecordEnabled: Boolean = false,
    val recordingToneEnabled: Boolean = true,
    val backgroundServiceEnabled: Boolean = true,
    val themePreference: String = "System",
    val isDefaultDialer: Boolean = false,
    val isIgnoringBatteryOpt: Boolean = false,
    val hasPhonePermission: Boolean = false,
    val hasContactsPermission: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val hasNotificationPermission: Boolean = false,

    val statusBannerMessage: String? = null
)

class DialerViewModel(application: Application) : AndroidViewModel(application) {

    private val ctx: Context get() = getApplication<Application>().applicationContext
    private val _uiState = MutableStateFlow(DialerUiState())
    val uiState: StateFlow<DialerUiState> = _uiState.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var callTimerJob: Job? = null
    private var balancePollJob: Job? = null
    private var callStartedAtMs: Long = 0L
    private var activeCallDirection: String = "Outgoing"
    private var activeCallLogged: Boolean = false

    private var ringtone: Ringtone? = null
    private var mediaPlayer: MediaPlayer? = null
    private val audioManager: AudioManager? =
        ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    init {
        loadAllState()
        attachSipListener()
        IPDialCore.start(ctx)
        autoLoginIfSaved()
        startBalancePolling()
    }

    fun loadAllState() {
        val u = IPDialFeatureStore.getSipUser(ctx)
        val pw = IPDialFeatureStore.getSipPass(ctx)
        val srv = IPDialFeatureStore.getSipServer(ctx)
        val port = IPDialFeatureStore.getSipPort(ctx)
        val tr = IPDialFeatureStore.getSipTransport(ctx)
        val name = IPDialFeatureStore.getAccountName(ctx)
        val engine = IPDialCore.sip(ctx)

        _uiState.update { state ->
            state.copy(
                sipUsername = u,
                sipPassword = pw,
                sipServer = srv,
                sipPort = port.toString(),
                sipTransport = tr,
                sipAccountName = name,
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
                backgroundServiceEnabled = IPDialFeatureStore.isBackgroundEnabled(ctx),
                themePreference = IPDialFeatureStore.getTheme(ctx),
                networkOnline = isNetworkAvailable()
            )
        }
        refreshPermissionsAndSim()
        refreshContacts()
        refreshHistory()
        refreshSpeedDials()
        refreshRecordings()
    }

    fun refreshPermissionsAndSim() {
        val slots = IPDialCore.getSimSlots(ctx).map {
            SimDisplayInfo(it.slotIndex, it.label, it.carrier, it.handle != null)
        }
        _uiState.update {
            it.copy(
                simSlots = slots,
                isDefaultDialer = IPDialPermissions.isDefaultDialer(ctx),
                isIgnoringBatteryOpt = IPDialPermissions.isIgnoringBatteryOptimizations(ctx),
                hasPhonePermission = IPDialPermissions.hasPhonePermissions(ctx),
                hasContactsPermission = IPDialPermissions.hasContactsPermission(ctx),
                hasAudioPermission = IPDialPermissions.hasAudioPermission(ctx),
                hasNotificationPermission = IPDialPermissions.hasNotificationPermission(ctx),
                networkOnline = isNetworkAvailable()
            )
        }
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
                            sipStatusText = if (reg) "Registered" else value,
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

            override fun onIncomingCall(number: String) {
                mainHandler.post {
                    val caller = number.ifBlank { "Unknown" }
                    activeCallDirection = "Incoming"
                    activeCallLogged = false
                    callStartedAtMs = 0L
                    playRingtone()
                    _uiState.update {
                        it.copy(
                            callScreenMode = CallScreenMode.INCOMING_SIP,
                            activeCallNumber = caller,
                            activeCallStatus = "Incoming SIP Call",
                            activeCallDurationSec = 0L,
                            isCallConnected = false,
                            isMuted = false,
                            isSpeaker = false,
                            isOnHold = false,
                            showInCallKeypad = false
                        )
                    }
                }
            }

            override fun onBalance(value: String) {
                if (value.isNotBlank()) {
                    mainHandler.post {
                        _uiState.update { it.copy(balanceText = value) }
                    }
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
                prepareVoiceAudio()
                if (!_uiState.value.isCallConnected) {
                    callStartedAtMs = System.currentTimeMillis()
                    startCallTimer()
                }
                _uiState.update {
                    it.copy(
                        callScreenMode = CallScreenMode.ACTIVE_SIP,
                        activeCallStatus = "Connected",
                        isCallConnected = true
                    )
                }
            }
            lower.contains("call ended") || lower.contains("busy") || lower.contains("error") || lower.contains("failed") || lower.contains("terminated") -> {
                stopRingtone()
                resetVoiceAudio()
                callTimerJob?.cancel()
                val num = _uiState.value.activeCallNumber
                if (!activeCallLogged && num.isNotBlank()) {
                    val dur = if (_uiState.value.isCallConnected && callStartedAtMs > 0L) {
                        (System.currentTimeMillis() - callStartedAtMs) / 1000L
                    } else 0L
                    val dir = if (_uiState.value.isCallConnected) activeCallDirection
                    else if (activeCallDirection == "Incoming") "Missed" else "Outgoing"
                    IPDialFeatureStore.addCallHistory(ctx, "SIP", dir, num, "", dur, _uiState.value.isCallConnected)
                    activeCallLogged = true
                    refreshHistory()
                }
                if (IPDialCallRecorder.isRecordingActive()) {
                    IPDialCallRecorder.stop(ctx)
                    refreshRecordings()
                }
                _uiState.update {
                    it.copy(
                        callScreenMode = CallScreenMode.NONE,
                        activeCallNumber = "",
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
                refreshBalance()
            }
        }
    }

    private fun startCallTimer() {
        callTimerJob?.cancel()
        callTimerJob = viewModelScope.launch {
            while (_uiState.value.isCallConnected) {
                val sec = (System.currentTimeMillis() - callStartedAtMs) / 1000L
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
            3 -> refreshSpeedDials()
            4 -> {
                refreshPermissionsAndSim()
                refreshRecordings()
            }
        }
    }

    fun updateDialedNumber(value: String) {
        val remembered = IPDialFeatureStore.getLastChannelForNumber(ctx, value)
        val suggestions = if (value.length >= 2) {
            _uiState.value.contacts.filter {
                it.name.contains(value, ignoreCase = true) ||
                    it.number.replace(" ", "").contains(value.replace(" ", ""), ignoreCase = true)
            }.take(4)
        } else emptyList()

        _uiState.update {
            it.copy(
                dialedNumber = value,
                rememberedChannelForInput = remembered,
                contactSuggestions = suggestions
            )
        }
    }

    fun appendDigit(digit: String) {
        updateDialedNumber(_uiState.value.dialedNumber + digit)
    }

    fun backspaceDigit() {
        val current = _uiState.value.dialedNumber
        if (current.isNotEmpty()) {
            updateDialedNumber(current.dropLast(1))
        }
    }

    fun clearDialedNumber() {
        updateDialedNumber("")
    }

    fun initiateCall(numberInput: String? = null, forceShowPicker: Boolean = false) {
        val target = (numberInput ?: _uiState.value.dialedNumber).trim()
        if (target.isEmpty()) {
            showStatusMessage("Enter a phone or SIP number first")
            return
        }

        val defaultCh = _uiState.value.defaultChannel
        if (forceShowPicker || defaultCh == IPDialFeatureStore.CHANNEL_ASK) {
            refreshPermissionsAndSim()
            _uiState.update {
                it.copy(
                    pendingDialTarget = target,
                    rememberedChannelForInput = IPDialFeatureStore.getLastChannelForNumber(ctx, target),
                    showChannelPicker = true
                )
            }
        } else {
            placeCallOnChannel(target, defaultCh)
        }
    }

    fun dismissChannelPicker() {
        _uiState.update { it.copy(showChannelPicker = false, pendingDialTarget = null) }
    }

    fun placeCallOnChannel(number: String, channel: String) {
        _uiState.update { it.copy(showChannelPicker = false, pendingDialTarget = null) }
        val clean = number.trim()
        if (clean.isEmpty()) return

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
        try {
            if (_uiState.value.autoRecordEnabled && IPDialPermissions.hasAudioPermission(ctx)) {
                try {
                    IPDialCallRecorder.startRecording(ctx, number)
                    _uiState.update { it.copy(isRecordingActive = true) }
                } catch (_: Exception) {}
            }
            IPDialCore.placeSimCall(ctx, number, slotIndex)
            refreshHistory()
            refreshContacts()
            showStatusMessage("Calling $number via SIM ${slotIndex + 1}")
        } catch (e: Exception) {
            showStatusMessage(e.message ?: "SIM call failed")
        }
    }

    private fun launchSipCall(number: String) {
        if (!IPDialCore.sip(ctx).isRegistered()) {
            showStatusMessage("SIP account is offline. Configure SIP in Settings.")
            _uiState.update { it.copy(selectedTab = 4) }
            return
        }
        try {
            activeCallDirection = "Outgoing"
            activeCallLogged = false
            callStartedAtMs = 0L
            prepareVoiceAudio()

            var recActive = false
            if (_uiState.value.autoRecordEnabled && IPDialPermissions.hasAudioPermission(ctx)) {
                try {
                    IPDialCallRecorder.startRecording(ctx, number)
                    recActive = true
                } catch (_: Exception) {}
            }

            IPDialCore.placeSipCall(ctx, number)
            refreshContacts()

            _uiState.update {
                it.copy(
                    callScreenMode = CallScreenMode.ACTIVE_SIP,
                    activeCallNumber = number,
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
            resetVoiceAudio()
            showStatusMessage("SIP call failed: ${e.message}")
        }
    }

    fun answerIncomingSipCall() {
        stopRingtone()
        prepareVoiceAudio()
        var recActive = false
        val num = _uiState.value.activeCallNumber
        if (_uiState.value.autoRecordEnabled && IPDialPermissions.hasAudioPermission(ctx)) {
            try {
                IPDialCallRecorder.startRecording(ctx, num)
                recActive = true
            } catch (_: Exception) {}
        }
        IPDialCore.sip(ctx).answer()
        _uiState.update {
            it.copy(
                callScreenMode = CallScreenMode.ACTIVE_SIP,
                activeCallStatus = "Connecting...",
                isRecordingActive = recActive
            )
        }
    }

    fun rejectIncomingSipCall() {
        stopRingtone()
        IPDialCore.sip(ctx).reject()
        resetVoiceAudio()
        _uiState.update {
            it.copy(
                callScreenMode = CallScreenMode.NONE,
                activeCallNumber = "",
                activeCallStatus = ""
            )
        }
    }

    fun hangupSipCall() {
        stopRingtone()
        resetVoiceAudio()
        callTimerJob?.cancel()
        val state = _uiState.value
        if (!activeCallLogged && state.activeCallNumber.isNotBlank()) {
            val dur = if (state.isCallConnected && callStartedAtMs > 0L) {
                (System.currentTimeMillis() - callStartedAtMs) / 1000L
            } else 0L
            IPDialFeatureStore.addCallHistory(
                ctx, "SIP", activeCallDirection, state.activeCallNumber, "", dur, state.isCallConnected
            )
            activeCallLogged = true
        }
        if (IPDialCallRecorder.isRecordingActive()) {
            IPDialCallRecorder.stop(ctx)
            refreshRecordings()
        }
        viewModelScope.launch(Dispatchers.IO) {
            try { IPDialCore.sip(ctx).hangup() } catch (_: Exception) {}
        }
        _uiState.update {
            it.copy(
                callScreenMode = CallScreenMode.NONE,
                activeCallNumber = "",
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

    fun toggleMute() {
        val next = !_uiState.value.isMuted
        audioManager?.isMicrophoneMute = next
        IPDialCore.sip(ctx).setMute(next)
        _uiState.update { it.copy(isMuted = next) }
    }

    fun toggleSpeaker() {
        val next = !_uiState.value.isSpeaker
        audioManager?.isSpeakerphoneOn = next
        IPDialCore.sip(ctx).setSpeaker(next)
        _uiState.update { it.copy(isSpeaker = next) }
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
            showStatusMessage("Call recording saved")
        } else {
            try {
                IPDialCallRecorder.startRecording(ctx, _uiState.value.activeCallNumber)
                _uiState.update { it.copy(isRecordingActive = true) }
                showStatusMessage("Recording started — notification visible")
            } catch (e: Exception) {
                showStatusMessage("Unable to start recording: ${e.message}")
            }
        }
    }

    // Contacts
    fun refreshContacts() {
        viewModelScope.launch(Dispatchers.IO) {
            val items = IPDialContactReader.read(ctx)
            _uiState.update { it.copy(contacts = items) }
        }
    }

    fun updateContactsQuery(q: String) {
        _uiState.update { it.copy(contactsQuery = q) }
    }

    // History
    fun refreshHistory() {
        val arr: JSONArray = IPDialFeatureStore.getCallHistory(ctx)
        val list = ArrayList<CallHistoryRecord>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            list.add(
                CallHistoryRecord(
                    channel = obj.optString("channel", "SIP"),
                    direction = obj.optString("direction", "Outgoing"),
                    number = obj.optString("number", ""),
                    contactName = obj.optString("name", ""),
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                    durationSec = obj.optLong("duration", 0L),
                    connected = obj.optBoolean("connected", false)
                )
            )
        }
        _uiState.update { it.copy(history = list) }
    }

    fun setHistoryFilter(filter: String) {
        _uiState.update { it.copy(historyFilter = filter) }
    }

    fun clearHistory() {
        IPDialFeatureStore.clearCallHistory(ctx)
        refreshHistory()
        showStatusMessage("Call history cleared")
    }

    // Favorites / Speed Dial
    fun refreshSpeedDials() {
        val slots = (1..9).map { slot ->
            SpeedDialSlot(
                slot = slot,
                name = IPDialFeatureStore.getSpeedDialName(ctx, slot),
                number = IPDialFeatureStore.getSpeedDialNumber(ctx, slot),
                preferredChannel = IPDialFeatureStore.getSpeedDialChannel(ctx, slot)
            )
        }
        _uiState.update { it.copy(speedDials = slots) }
    }

    fun saveSpeedDial(slot: Int, name: String, number: String, channel: String) {
        IPDialFeatureStore.setSpeedDial(ctx, slot, name, number, channel)
        refreshSpeedDials()
    }

    // SIP Account & Balance
    fun saveAndRegisterSip(
        server: String,
        username: String,
        password: String,
        portText: String,
        transport: String,
        accountName: String,
        balanceApiUrl: String,
        balanceApiToken: String
    ) {
        val srv = server.trim()
        val usr = username.trim()
        if (srv.isEmpty() || usr.isEmpty() || password.isEmpty()) {
            showStatusMessage("Server, username, and password are required")
            return
        }
        val port = portText.trim().toIntOrNull()?.takeIf { it in 1..65535 } ?: 5060
        IPDialFeatureStore.setSipProfile(ctx, usr, password, srv, port, transport, accountName)
        IPDialFeatureStore.setBalanceApi(ctx, balanceApiUrl, balanceApiToken)

        _uiState.update {
            it.copy(
                sipServer = srv,
                sipUsername = usr,
                sipPassword = password,
                sipPort = port.toString(),
                sipTransport = transport,
                sipAccountName = accountName,
                balanceApiUrl = balanceApiUrl.trim(),
                balanceApiToken = balanceApiToken.trim(),
                isSipConnecting = true,
                sipStatusText = "Registering..."
            )
        }

        viewModelScope.launch(Dispatchers.IO) {
            try {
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

    fun logoutSip() {
        viewModelScope.launch(Dispatchers.IO) {
            try { IPDialCore.sip(ctx).logout() } catch (_: Exception) {}
        }
        IPDialFeatureStore.clearSipProfile(ctx)
        _uiState.update {
            it.copy(
                sipUsername = "",
                sipPassword = "",
                sipServer = "",
                sipPort = "5060",
                sipAccountName = "",
                sipRegistered = false,
                isSipConnecting = false,
                sipStatusText = "Not Configured",
                balanceText = "",
                balanceCurrency = "",
                balanceLastSyncTime = 0L,
                balanceError = null
            )
        }
        showStatusMessage("SIP account logged out")
    }

    private fun autoLoginIfSaved() {
        val u = IPDialFeatureStore.getSipUser(ctx)
        val p = IPDialFeatureStore.getSipPass(ctx)
        val s = IPDialFeatureStore.getSipServer(ctx)
        val port = IPDialFeatureStore.getSipPort(ctx)
        if (u.isNotEmpty() && p.isNotEmpty() && s.isNotEmpty()) {
            _uiState.update { it.copy(isSipConnecting = true, sipStatusText = "Connecting...") }
            viewModelScope.launch(Dispatchers.IO) {
                try { IPDialCore.sip(ctx).login(u, p, s, port) } catch (_: Exception) {}
            }
            if (IPDialFeatureStore.isBackgroundEnabled(ctx)) {
                IPDialBackgroundService.start(ctx)
            }
        }
    }

    fun refreshBalance() {
        val state = _uiState.value
        if (state.balanceApiUrl.isBlank() && state.sipUsername.isBlank()) {
            _uiState.update { it.copy(balanceError = "No SIP account or Balance API configured") }
            return
        }
        _uiState.update { it.copy(isBalanceSyncing = true, balanceError = null) }
        IPDialBalanceManager.refresh(ctx, object : IPDialBalanceManager.Listener {
            override fun onBalance(balance: String, currency: String) {
                _uiState.update {
                    it.copy(
                        balanceText = balance,
                        balanceCurrency = currency,
                        balanceLastSyncTime = System.currentTimeMillis(),
                        isBalanceSyncing = false,
                        balanceError = null
                    )
                }
            }

            override fun onError(message: String) {
                _uiState.update {
                    it.copy(isBalanceSyncing = false, balanceError = message)
                }
            }
        })
    }

    private fun startBalancePolling() {
        balancePollJob?.cancel()
        balancePollJob = viewModelScope.launch {
            while (true) {
                delay(30_000L)
                if (_uiState.value.sipRegistered || _uiState.value.balanceApiUrl.isNotBlank()) {
                    refreshBalance()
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

    fun setRecordingTone(enabled: Boolean) {
        IPDialFeatureStore.setRecordingToneEnabled(ctx, enabled)
        _uiState.update { it.copy(recordingToneEnabled = enabled) }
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

    fun showStatusMessage(msg: String?) {
        _uiState.update { it.copy(statusBannerMessage = msg) }
    }

    private fun prepareVoiceAudio() {
        try {
            audioManager?.let {
                it.mode = AudioManager.MODE_IN_COMMUNICATION
                it.isMicrophoneMute = false
                it.isSpeakerphoneOn = false
            }
        } catch (_: Exception) {}
    }

    private fun resetVoiceAudio() {
        try {
            audioManager?.let {
                it.mode = AudioManager.MODE_NORMAL
                it.isMicrophoneMute = false
                it.isSpeakerphoneOn = false
            }
        } catch (_: Exception) {}
    }

    private fun playRingtone() {
        try {
            if (ringtone == null) {
                ringtone = RingtoneManager.getRingtone(
                    ctx, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                )
            }
            ringtone?.play()
        } catch (_: Exception) {}
    }

    private fun stopRingtone() {
        try {
            if (ringtone?.isPlaying == true) ringtone?.stop()
        } catch (_: Exception) {}
    }

    override fun onCleared() {
        super.onCleared()
        stopPlayback()
        stopRingtone()
    }
}

fun formatDurationTimer(seconds: Long): String {
    val m = seconds / 60L
    val s = seconds % 60L
    return String.format(Locale.US, "%02d:%02d", m, s)
}

fun formatTimestampShort(ms: Long): String {
    if (ms <= 0L) return "Never"
    return SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(ms))
}
