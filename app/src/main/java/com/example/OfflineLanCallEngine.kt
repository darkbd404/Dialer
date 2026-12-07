package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class NearbyLanPeer(
    val deviceId: String,
    val tagHandle: String,
    val displayName: String,
    val ipAddress: String,
    val lastSeenMs: Long
) {
    val label: String
        get() = displayName.ifBlank {
            if (tagHandle.isNotBlank()) "@$tagHandle" else ipAddress
        }
}

/**
 * Zero-internet peer-to-peer Wi-Fi / Mobile Hotspot HD Voice Calling & Live Chat Engine.
 *
 * Works completely OFFLINE (0 MB mobile data, no server required) whenever two Android
 * devices are on the same local Wi-Fi router OR connected via one device's Mobile Hotspot.
 *
 * - UDP Port 45678: Lightweight peer discovery (subnet broadcast + 239.255.77.88 multicast)
 * - UDP Port 45679: Direct call signaling (INVITE/RINGING/ACCEPT/REJECT/BYE/CHAT) + 20ms G.711 μ-law audio
 */
class OfflineLanCallEngine(context: Context) {

    companion object {
        const val DISCOVERY_PORT = 45678
        const val CALL_PORT = 45679
        private const val MULTICAST_GROUP = "239.255.77.88"
        private const val MAGIC = "SLM1"
        private const val TYPE_CTRL: Byte = 1
        private const val TYPE_AUDIO: Byte = 2
        private const val PEER_TTL_MS = 14_000L
    }

    private val appContext = context.applicationContext
    private val myDeviceId: String
        get() = IPDialFeatureStore.getDeviceId(appContext).trim().ifEmpty { "android_local" }

    private val _localIp = MutableStateFlow("")
    val localIp: StateFlow<String> = _localIp.asStateFlow()

    private val _nearbyPeers = MutableStateFlow<List<NearbyLanPeer>>(emptyList())
    val nearbyPeers: StateFlow<List<NearbyLanPeer>> = _nearbyPeers.asStateFlow()

    private val _incomingCall = MutableStateFlow<IncomingTagCall?>(null)
    val incomingCall: StateFlow<IncomingTagCall?> = _incomingCall.asStateFlow()

    private val _activeCall = MutableStateFlow(ActiveTagCallState())
    val activeCall: StateFlow<ActiveTagCallState> = _activeCall.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<CallLiveChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<CallLiveChatMessage>> = _chatMessages.asStateFlow()

    private val _chatUnread = MutableStateFlow(0)
    val chatUnread: StateFlow<Int> = _chatUnread.asStateFlow()

    var onStatusMessage: ((String) -> Unit)? = null
    var onIncomingCallAlert: ((IncomingTagCall) -> Unit)? = null
    var onCallStateChanged: (() -> Unit)? = null

    private val peersMap = ConcurrentHashMap<String, NearbyLanPeer>()
    private val running = AtomicBoolean(false)
    private val audioRunning = AtomicBoolean(false)
    private val chatIdGen = AtomicLong(1L)

    @Volatile private var callSocket: DatagramSocket? = null
    @Volatile private var discSocket: MulticastSocket? = null
    @Volatile private var multicastLock: WifiManager.MulticastLock? = null
    @Volatile private var pendingIncomingIp: String = ""
    @Volatile private var activePeerIp: String = ""
    @Volatile private var activeCallId: String = ""
    @Volatile private var chatVisible: Boolean = false
    @Volatile private var lastRemoteAudioMs: Long = 0L

    private var audioTrack: AudioTrack? = null
    private var audioRecord: AudioRecord? = null
    private var aec: AcousticEchoCanceler? = null
    private var ns: NoiseSuppressor? = null
    private var agc: AutomaticGainControl? = null

    fun start() {
        if (!running.compareAndSet(false, true)) {
            refreshLocalIp()
            return
        }
        refreshLocalIp()
        acquireMulticastLock()
        startCallListenerThread()
        startDiscoveryListenerThread()
        startDiscoveryBeaconThread()
    }

    fun stop() {
        if (!running.compareAndSet(true, false)) return
        endCall(notifyPeer = false)
        try { discSocket?.close() } catch (_: Throwable) {}
        discSocket = null
        try { callSocket?.close() } catch (_: Throwable) {}
        callSocket = null
        releaseMulticastLock()
    }

    fun release() {
        stop()
    }

    fun refreshLocalIp(): String {
        val ip = detectLocalLanIpv4()
        _localIp.value = ip
        return ip
    }

    fun refreshDiscoveryNow() {
        refreshLocalIp()
        if (!running.get()) {
            start()
            return
        }
        Thread({ sendDiscoveryBeaconOnce() }, "LAN-BEACON-NOW").start()
    }

    fun findPeerByTag(rawTag: String): NearbyLanPeer? {
        val clean = QrCodeHelper.normalizeTag(rawTag)
        if (clean.isEmpty()) return null
        val now = System.currentTimeMillis()
        return peersMap.values.firstOrNull {
            it.tagHandle.equals(clean, ignoreCase = true) && (now - it.lastSeenMs) <= PEER_TTL_MS * 2
        }
    }

    fun callPeer(targetIpRaw: String, peerTagRaw: String = "", peerDisplayRaw: String = "") {
        val targetIp = targetIpRaw.trim()
        if (!QrCodeHelper.isPrivateLanIpv4(targetIp)) {
            onStatusMessage?.invoke("Enter a valid local Wi-Fi/Hotspot IP (e.g. 192.168.43.1)")
            return
        }
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            onStatusMessage?.invoke("Microphone permission is required for Offline voice calls")
            return
        }
        val myIp = refreshLocalIp()
        if (myIp.isEmpty()) {
            onStatusMessage?.invoke("Connect both phones to the same Wi-Fi or Mobile Hotspot (no internet needed)")
            return
        }
        if (targetIp == myIp) {
            onStatusMessage?.invoke("That is your own device's local IP address")
            return
        }
        if (!running.get()) start()
        ensureCallSocket()

        val cid = "lan_" + UUID.randomUUID().toString().replace("-", "").take(12)
        val cleanPeerTag = QrCodeHelper.normalizeTag(peerTagRaw).ifEmpty { targetIp }
        val peerDisp = peerDisplayRaw.trim().ifEmpty {
            if (QrCodeHelper.isValidTag(cleanPeerTag)) "@$cleanPeerTag" else "Nearby ($targetIp)"
        }
        val myTag = PrivacyLockStore.getCachedTagHandle(appContext).ifEmpty { "guest_${myDeviceId.takeLast(4)}" }
        val myDisp = PrivacyLockStore.getCachedDisplayName(appContext).ifEmpty { "@$myTag" }
        val lowData = PrivacyLockStore.isLowDataMode(appContext)

        activeCallId = cid
        activePeerIp = targetIp
        _chatMessages.value = emptyList()
        _chatUnread.value = 0
        _activeCall.value = ActiveTagCallState(
            active = true,
            callId = cid,
            peerTag = cleanPeerTag,
            peerDisplay = peerDisp,
            isOutgoing = true,
            status = "ringing",
            statusDetail = "Offline Wi-Fi • Ringing $targetIp...",
            isMuted = false,
            isSpeaker = false,
            lowDataMode = lowData,
            connectedAtMs = 0L
        )
        onCallStateChanged?.invoke()

        // Retry INVITE a few times over UDP in case a packet drops on Wi-Fi
        Thread({
            val ctrl = JSONObject().apply {
                put("cmd", "INVITE")
                put("call_id", cid)
                put("device_id", myDeviceId)
                put("tag", myTag)
                put("display", myDisp)
                put("low_data", lowData)
            }
            val started = System.currentTimeMillis()
            var attempts = 0
            while (activeCallId == cid &&
                _activeCall.value.active &&
                _activeCall.value.status == "ringing" &&
                attempts < 18
            ) {
                sendControl(targetIp, ctrl)
                attempts++
                try { Thread.sleep(1500L) } catch (_: InterruptedException) { break }
                if (System.currentTimeMillis() - started > 30_000L) break
            }
            if (activeCallId == cid && _activeCall.value.active && _activeCall.value.status == "ringing") {
                sendControl(targetIp, JSONObject().apply {
                    put("cmd", "BYE")
                    put("call_id", cid)
                })
                clearCallState("No answer on local Wi-Fi ($targetIp)")
            }
        }, "LAN-INVITE").start()
    }

    fun acceptIncoming() {
        val inc = _incomingCall.value ?: return
        val ip = pendingIncomingIp
        if (ip.isEmpty()) {
            _incomingCall.value = null
            return
        }
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            onStatusMessage?.invoke("Microphone permission required to answer")
            return
        }
        try { IPDialSoundManager.stopAll() } catch (_: Throwable) {}
        _incomingCall.value = null
        activeCallId = inc.callId
        activePeerIp = ip
        _chatMessages.value = emptyList()
        _chatUnread.value = 0

        val now = System.currentTimeMillis()
        _activeCall.value = ActiveTagCallState(
            active = true,
            callId = inc.callId,
            peerTag = inc.callerTag,
            peerDisplay = inc.callerDisplay,
            isOutgoing = false,
            status = "accepted",
            statusDetail = "Offline Wi-Fi • 0 MB • $ip",
            isMuted = false,
            isSpeaker = false,
            lowDataMode = inc.lowData || PrivacyLockStore.isLowDataMode(appContext),
            connectedAtMs = now
        )
        onCallStateChanged?.invoke()

        Thread({
            val myTag = PrivacyLockStore.getCachedTagHandle(appContext)
            val myDisp = PrivacyLockStore.getCachedDisplayName(appContext)
            val acc = JSONObject().apply {
                put("cmd", "ACCEPT")
                put("call_id", inc.callId)
                put("tag", myTag)
                put("display", myDisp)
            }
            repeat(3) {
                sendControl(ip, acc)
                try { Thread.sleep(80L) } catch (_: Throwable) {}
            }
        }, "LAN-ACC").start()

        startVoiceAudioLoop(ip, inc.callId)
    }

    fun rejectIncoming() {
        val inc = _incomingCall.value ?: return
        val ip = pendingIncomingIp
        try { IPDialSoundManager.stopAll() } catch (_: Throwable) {}
        _incomingCall.value = null
        pendingIncomingIp = ""
        if (ip.isNotEmpty()) {
            Thread({
                sendControl(ip, JSONObject().apply {
                    put("cmd", "REJECT")
                    put("call_id", inc.callId)
                })
            }, "LAN-REJ").start()
        }
        onCallStateChanged?.invoke()
    }

    fun endCall(notifyPeer: Boolean = true) {
        val cid = activeCallId
        val ip = activePeerIp
        if (notifyPeer && cid.isNotEmpty() && ip.isNotEmpty()) {
            Thread({
                repeat(2) {
                    sendControl(ip, JSONObject().apply {
                        put("cmd", "BYE")
                        put("call_id", cid)
                    })
                }
            }, "LAN-BYE").start()
        }
        clearCallState("")
    }

    fun toggleMute() {
        _activeCall.update { it.copy(isMuted = !it.isMuted) }
        onCallStateChanged?.invoke()
    }

    fun toggleSpeaker() {
        val next = !_activeCall.value.isSpeaker
        _activeCall.update { it.copy(isSpeaker = next) }
        applyAudioMode(next)
        onCallStateChanged?.invoke()
    }

    fun toggleLowData() {
        val next = !_activeCall.value.lowDataMode
        _activeCall.update {
            it.copy(
                lowDataMode = next,
                statusDetail = if (next) "Offline Wi-Fi • Eco • $activePeerIp" else "Offline Wi-Fi • 0 MB • $activePeerIp"
            )
        }
        onCallStateChanged?.invoke()
    }

    fun setChatVisible(visible: Boolean) {
        chatVisible = visible
        if (visible) _chatUnread.value = 0
    }

    fun sendChat(bodyRaw: String) {
        val body = bodyRaw.trim().take(500)
        val ip = activePeerIp
        val cid = activeCallId
        if (body.isEmpty() || ip.isEmpty() || cid.isEmpty()) return
        val myTag = PrivacyLockStore.getCachedTagHandle(appContext)
        val label = if (myTag.isNotEmpty()) "@$myTag" else "You"
        val msg = CallLiveChatMessage(
            id = chatIdGen.getAndIncrement(),
            senderLabel = label,
            isMe = true,
            body = body,
            createdAt = System.currentTimeMillis() / 1000L
        )
        _chatMessages.update { (it + msg).takeLast(120) }
        Thread({
            sendControl(ip, JSONObject().apply {
                put("cmd", "CHAT")
                put("call_id", cid)
                put("sender", label)
                put("body", body)
            })
        }, "LAN-CHAT").start()
    }

    // -------------------- Internals --------------------

    private fun clearCallState(notice: String) {
        audioRunning.set(false)
        activeCallId = ""
        activePeerIp = ""
        stopVoiceAudioHardware()
        val wasActive = _activeCall.value.active
        _activeCall.value = ActiveTagCallState()
        _chatMessages.value = emptyList()
        _chatUnread.value = 0
        if (wasActive || notice.isNotEmpty()) {
            onCallStateChanged?.invoke()
        }
        if (notice.isNotEmpty()) {
            onStatusMessage?.invoke(notice)
        }
    }

    private fun ensureCallSocket(): DatagramSocket? {
        val cur = callSocket
        if (cur != null && !cur.isClosed) return cur
        return try {
            val s = DatagramSocket(null).apply {
                reuseAddress = true
                bind(InetSocketAddress(CALL_PORT))
                soTimeout = 500
                try { trafficClass = 0xB8 } catch (_: Throwable) {}
                try { receiveBufferSize = 65536 } catch (_: Throwable) {}
                try { sendBufferSize = 65536 } catch (_: Throwable) {}
            }
            callSocket = s
            s
        } catch (_: Throwable) {
            null
        }
    }

    private fun sendControl(ip: String, json: JSONObject) {
        val sock = ensureCallSocket() ?: return
        try {
            val body = json.toString().toByteArray(Charsets.UTF_8)
            val pkt = ByteArray(5 + body.size)
            MAGIC.toByteArray(Charsets.US_ASCII).copyInto(pkt, 0)
            pkt[4] = TYPE_CTRL
            body.copyInto(pkt, 5)
            val addr = InetAddress.getByName(ip)
            sock.send(DatagramPacket(pkt, pkt.size, addr, CALL_PORT))
        } catch (_: Throwable) {}
    }

    private fun startCallListenerThread() {
        Thread({
            val buf = ByteArray(2048)
            while (running.get()) {
                val sock = ensureCallSocket()
                if (sock == null) {
                    try { Thread.sleep(1500L) } catch (_: InterruptedException) { break }
                    continue
                }
                try {
                    val dp = DatagramPacket(buf, buf.size)
                    sock.receive(dp)
                    val len = dp.length
                    if (len < 6) continue
                    if (buf[0] != 'S'.code.toByte() || buf[1] != 'L'.code.toByte() ||
                        buf[2] != 'M'.code.toByte() || buf[3] != '1'.code.toByte()
                    ) continue
                    val senderIp = dp.address?.hostAddress.orEmpty()
                    if (!QrCodeHelper.isPrivateLanIpv4(senderIp)) continue
                    val type = buf[4]
                    if (type == TYPE_CTRL) {
                        val txt = String(buf, 5, len - 5, Charsets.UTF_8)
                        val obj = JSONObject(txt)
                        handleControlPacket(senderIp, obj)
                    } else if (type == TYPE_AUDIO && audioRunning.get() && senderIp == activePeerIp) {
                        handleAudioPacket(buf, 5, len - 5)
                    }
                } catch (_: java.net.SocketTimeoutException) {
                    val remoteQuiet = System.currentTimeMillis() - lastRemoteAudioMs > 450L
                    if (_activeCall.value.speakingRemote && remoteQuiet) {
                        _activeCall.update { it.copy(speakingRemote = false) }
                    }
                } catch (_: Throwable) {
                    if (!running.get()) break
                    try { Thread.sleep(200L) } catch (_: InterruptedException) { break }
                }
            }
        }, "LAN-CALL-RX").start()
    }

    private fun handleControlPacket(senderIp: String, obj: JSONObject) {
        val cmd = obj.optString("cmd", "").uppercase()
        val cid = obj.optString("call_id", "")
        when (cmd) {
            "INVITE" -> {
                if (cid.isEmpty()) return
                val callerTag = QrCodeHelper.normalizeTag(obj.optString("tag", "")).ifEmpty { senderIp }
                if (PrivacyLockStore.getLocalBlockedTags(appContext).contains(callerTag.lowercase())) {
                    sendControl(senderIp, JSONObject().apply { put("cmd", "REJECT"); put("call_id", cid) })
                    return
                }
                if (_activeCall.value.active && activeCallId != cid) {
                    sendControl(senderIp, JSONObject().apply { put("cmd", "REJECT"); put("call_id", cid) })
                    return
                }
                if (_incomingCall.value?.callId == cid) {
                    sendControl(senderIp, JSONObject().apply { put("cmd", "RINGING"); put("call_id", cid) })
                    return
                }
                val disp = obj.optString("display", "").trim().ifEmpty {
                    if (QrCodeHelper.isValidTag(callerTag)) "@$callerTag" else "Nearby ($senderIp)"
                }
                val inv = IncomingTagCall(
                    callId = cid,
                    callerTag = callerTag,
                    callerDisplay = "$disp (Offline Wi-Fi)",
                    lowData = obj.optBoolean("low_data", false),
                    createdAt = System.currentTimeMillis() / 1000L
                )
                pendingIncomingIp = senderIp
                _incomingCall.value = inv
                sendControl(senderIp, JSONObject().apply { put("cmd", "RINGING"); put("call_id", cid) })
                onIncomingCallAlert?.invoke(inv)
                onCallStateChanged?.invoke()
            }
            "RINGING" -> {
                if (cid == activeCallId && _activeCall.value.status == "ringing") {
                    _activeCall.update { it.copy(statusDetail = "Offline Wi-Fi • Ringing peer...") }
                }
            }
            "ACCEPT" -> {
                if (cid == activeCallId && _activeCall.value.active && _activeCall.value.status != "accepted") {
                    val pTag = QrCodeHelper.normalizeTag(obj.optString("tag", ""))
                        .ifEmpty { _activeCall.value.peerTag }
                    val pDisp = obj.optString("display", "").trim()
                        .ifEmpty { _activeCall.value.peerDisplay }
                    _activeCall.update {
                        it.copy(
                            peerTag = pTag,
                            peerDisplay = pDisp,
                            status = "accepted",
                            statusDetail = "Offline Wi-Fi • 0 MB • $senderIp",
                            connectedAtMs = System.currentTimeMillis()
                        )
                    }
                    activePeerIp = senderIp
                    startVoiceAudioLoop(senderIp, cid)
                    onCallStateChanged?.invoke()
                }
            }
            "REJECT" -> {
                if (cid == activeCallId) {
                    clearCallState("Offline call declined")
                }
            }
            "BYE" -> {
                if (_incomingCall.value?.callId == cid) {
                    try { IPDialSoundManager.stopAll() } catch (_: Throwable) {}
                    _incomingCall.value = null
                    pendingIncomingIp = ""
                    onCallStateChanged?.invoke()
                } else if (cid == activeCallId) {
                    clearCallState("Offline call ended")
                }
            }
            "CHAT" -> {
                if (cid != activeCallId) return
                val body = obj.optString("body", "").trim().take(500)
                if (body.isEmpty()) return
                val sender = obj.optString("sender", "").trim().ifEmpty { "@${_activeCall.value.peerTag}" }
                val msg = CallLiveChatMessage(
                    id = chatIdGen.getAndIncrement(),
                    senderLabel = sender,
                    isMe = false,
                    body = body,
                    createdAt = System.currentTimeMillis() / 1000L
                )
                _chatMessages.update { (it + msg).takeLast(120) }
                if (!chatVisible) {
                    _chatUnread.update { it + 1 }
                }
            }
        }
    }

    private fun handleAudioPacket(buf: ByteArray, offset: Int, len: Int) {
        if (len < 4) return
        val trk = audioTrack ?: return
        val codec = buf[offset + 2].toInt() and 0xFF
        val payloadLen = len - 3
        if (payloadLen <= 0) return
        val samples8k = if (codec == 1) {
            // Low-data 4 kHz μ-law -> linear interpolated 8 kHz
            val out = ShortArray(payloadLen * 2)
            var prev = 0
            for (i in 0 until payloadLen) {
                val u = SipHdAudioEngine.decodePayload(SipHdAudioEngine.PT_PCMU, buf, offset + 3 + i, 1)?.get(0)?.toInt() ?: 0
                out[i * 2] = ((prev + u) shr 1).toShort()
                out[i * 2 + 1] = u.toShort()
                prev = u
            }
            out
        } else {
            SipHdAudioEngine.decodePayload(SipHdAudioEngine.PT_PCMU, buf, offset + 3, payloadLen) ?: return
        }
        try {
            trk.write(samples8k, 0, samples8k.size)
        } catch (_: Throwable) {}
        var peak = 0
        for (i in samples8k.indices step 8) {
            val a = kotlin.math.abs(samples8k[i].toInt())
            if (a > peak) peak = a
        }
        if (peak > 900) {
            lastRemoteAudioMs = System.currentTimeMillis()
            if (!_activeCall.value.speakingRemote) {
                _activeCall.update { it.copy(speakingRemote = true) }
            }
        }
    }

    private fun startVoiceAudioLoop(peerIp: String, callId: String) {
        if (!audioRunning.compareAndSet(false, true)) return
        applyAudioMode(_activeCall.value.isSpeaker)

        Thread({
            try {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO)
            } catch (_: Throwable) {}
            try {
                val rate = 8000
                val minRec = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                    .coerceAtLeast(1280)
                val minPlay = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                    .coerceAtLeast(1280)

                val rec = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    rate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minRec * 2
                )
                if (rec.state != AudioRecord.STATE_INITIALIZED) {
                    rec.release()
                    clearCallState("Unable to initialize microphone for offline call")
                    return@Thread
                }
                audioRecord = rec
                val sid = rec.audioSessionId
                try { if (AcousticEchoCanceler.isAvailable()) aec = AcousticEchoCanceler.create(sid)?.apply { enabled = true } } catch (_: Throwable) {}
                try { if (NoiseSuppressor.isAvailable()) ns = NoiseSuppressor.create(sid)?.apply { enabled = true } } catch (_: Throwable) {}
                try { if (AutomaticGainControl.isAvailable()) agc = AutomaticGainControl.create(sid)?.apply { enabled = true } } catch (_: Throwable) {}

                val trk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setSampleRate(rate)
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(minPlay * 2)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()
                } else {
                    @Suppress("DEPRECATION")
                    AudioTrack(
                        AudioManager.STREAM_VOICE_CALL,
                        rate,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minPlay * 2,
                        AudioTrack.MODE_STREAM
                    )
                }
                audioTrack = trk
                trk.play()
                rec.startRecording()

                val txDsp = SipHdAudioEngine.VoiceTxProcessor(false)
                val pcm = ShortArray(160) // 20 ms at 8 kHz
                val destAddr = InetAddress.getByName(peerIp)
                val magicBytes = MAGIC.toByteArray(Charsets.US_ASCII)
                var seq = 0
                val pktFull = ByteArray(8 + 160)
                val pktEco = ByteArray(8 + 80)

                while (audioRunning.get() && activeCallId == callId) {
                    val read = rec.read(pcm, 0, pcm.size)
                    if (read <= 0) {
                        Thread.sleep(10L)
                        continue
                    }
                    val cur = _activeCall.value
                    if (cur.isMuted) {
                        if (cur.speakingLocal) _activeCall.update { it.copy(speakingLocal = false) }
                        continue
                    }
                    txDsp.process(pcm, read)
                    var peak = 0
                    for (i in 0 until read step 8) {
                        val a = kotlin.math.abs(pcm[i].toInt())
                        if (a > peak) peak = a
                    }
                    val speaking = peak > 850
                    if (speaking != cur.speakingLocal) {
                        _activeCall.update { it.copy(speakingLocal = speaking) }
                    }
                    val sock = callSocket ?: break
                    if (cur.lowDataMode && read >= 160) {
                        magicBytes.copyInto(pktEco, 0)
                        pktEco[4] = TYPE_AUDIO
                        pktEco[5] = ((seq shr 8) and 0xFF).toByte()
                        pktEco[6] = (seq and 0xFF).toByte()
                        pktEco[7] = 1 // 4 kHz eco
                        for (i in 0 until 80) {
                            val avg = ((pcm[i * 2].toInt() + pcm[i * 2 + 1].toInt()) shr 1).toShort()
                            pktEco[8 + i] = SipHdAudioEngine.linearToUlaw(avg)
                        }
                        try { sock.send(DatagramPacket(pktEco, pktEco.size, destAddr, CALL_PORT)) } catch (_: Throwable) {}
                    } else {
                        magicBytes.copyInto(pktFull, 0)
                        pktFull[4] = TYPE_AUDIO
                        pktFull[5] = ((seq shr 8) and 0xFF).toByte()
                        pktFull[6] = (seq and 0xFF).toByte()
                        pktFull[7] = 0 // 8 kHz HD PCMU
                        val encLen = SipHdAudioEngine.encodeFrame(SipHdAudioEngine.PT_PCMU, pcm, read, pktFull, 8)
                        try { sock.send(DatagramPacket(pktFull, 8 + encLen, destAddr, CALL_PORT)) } catch (_: Throwable) {}
                    }
                    seq = (seq + 1) and 0xFFFF
                }
            } catch (_: Throwable) {
            } finally {
                stopVoiceAudioHardware()
            }
        }, "LAN-AUDIO-TX").start()
    }

    private fun stopVoiceAudioHardware() {
        try { aec?.release() } catch (_: Throwable) {}
        aec = null
        try { ns?.release() } catch (_: Throwable) {}
        ns = null
        try { agc?.release() } catch (_: Throwable) {}
        agc = null
        try {
            audioRecord?.let { r ->
                if (r.recordingState == AudioRecord.RECORDSTATE_RECORDING) r.stop()
                r.release()
            }
        } catch (_: Throwable) {}
        audioRecord = null
        try {
            audioTrack?.let { t ->
                t.stop()
                t.release()
            }
        } catch (_: Throwable) {}
        audioTrack = null
        try {
            val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = false
            }
            am.mode = AudioManager.MODE_NORMAL
        } catch (_: Throwable) {}
    }

    private fun applyAudioMode(speaker: Boolean) {
        try {
            val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val targetType = if (speaker) android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                else android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                val dev = am.availableCommunicationDevices.firstOrNull { it.type == targetType }
                if (dev != null) am.setCommunicationDevice(dev)
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = speaker
            }
        } catch (_: Throwable) {}
    }

    // -------------------- UDP Multicast + Broadcast Discovery --------------------

    private fun acquireMulticastLock() {
        try {
            val wm = appContext.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
            if (multicastLock == null) {
                multicastLock = wm.createMulticastLock("salam_offline_lan_lock").apply {
                    setReferenceCounted(false)
                }
            }
            multicastLock?.acquire()
        } catch (_: Throwable) {}
    }

    private fun releaseMulticastLock() {
        try {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        } catch (_: Throwable) {}
        multicastLock = null
    }

    private fun startDiscoveryListenerThread() {
        Thread({
            val buf = ByteArray(1024)
            while (running.get()) {
                try {
                    val ms = MulticastSocket(null).apply {
                        reuseAddress = true
                        bind(InetSocketAddress(DISCOVERY_PORT))
                        broadcast = true
                        soTimeout = 2000
                        try {
                            joinGroup(InetAddress.getByName(MULTICAST_GROUP))
                        } catch (_: Throwable) {}
                    }
                    discSocket = ms
                    while (running.get() && !ms.isClosed) {
                        try {
                            val dp = DatagramPacket(buf, buf.size)
                            ms.receive(dp)
                            val txt = String(buf, 0, dp.length, Charsets.UTF_8).trim()
                            if (!txt.startsWith("{")) continue
                            val obj = JSONObject(txt)
                            if (obj.optString("app") != "salam_caller_lan") continue
                            val devId = obj.optString("device_id", "").trim()
                            if (devId.isEmpty() || devId == myDeviceId) continue
                            val ip = dp.address?.hostAddress.orEmpty()
                            if (!QrCodeHelper.isPrivateLanIpv4(ip)) continue
                            val tag = QrCodeHelper.normalizeTag(obj.optString("tag", ""))
                            val disp = obj.optString("display", "").trim().take(50)
                            peersMap[devId] = NearbyLanPeer(
                                deviceId = devId,
                                tagHandle = tag,
                                displayName = disp,
                                ipAddress = ip,
                                lastSeenMs = System.currentTimeMillis()
                            )
                            publishLivePeers()
                        } catch (_: java.net.SocketTimeoutException) {
                            publishLivePeers()
                        }
                    }
                } catch (_: Throwable) {
                    if (!running.get()) break
                    try { Thread.sleep(2500L) } catch (_: InterruptedException) { break }
                }
            }
        }, "LAN-DISC-RX").start()
    }

    private fun startDiscoveryBeaconThread() {
        Thread({
            while (running.get()) {
                refreshLocalIp()
                sendDiscoveryBeaconOnce()
                publishLivePeers()
                try { Thread.sleep(3800L) } catch (_: InterruptedException) { break }
            }
        }, "LAN-DISC-TX").start()
    }

    private fun sendDiscoveryBeaconOnce() {
        val myIp = _localIp.value
        if (myIp.isEmpty()) return
        try {
            val tag = PrivacyLockStore.getCachedTagHandle(appContext)
            val disp = PrivacyLockStore.getCachedDisplayName(appContext)
                .ifEmpty { if (tag.isNotEmpty()) "@$tag" else Build.MODEL.orEmpty().ifEmpty { "Salam User" } }
            val payload = JSONObject().apply {
                put("app", "salam_caller_lan")
                put("device_id", myDeviceId)
                put("tag", tag)
                put("display", disp)
                put("domain", QrCodeHelper.TAG_DOMAIN)
            }.toString().toByteArray(Charsets.UTF_8)

            DatagramSocket().use { s ->
                s.broadcast = true
                // 1) Multicast group (works across many routers)
                try {
                    s.send(DatagramPacket(payload, payload.size, InetAddress.getByName(MULTICAST_GROUP), DISCOVERY_PORT))
                } catch (_: Throwable) {}
                // 2) Directed subnet broadcast for each active private Wi-Fi/Hotspot interface
                val ifaces = NetworkInterface.getNetworkInterfaces()
                while (ifaces != null && ifaces.hasMoreElements()) {
                    val nif = ifaces.nextElement()
                    if (!nif.isUp || nif.isLoopback) continue
                    for (ia in nif.interfaceAddresses) {
                        val bcast = ia.broadcast
                        if (bcast is Inet4Address && QrCodeHelper.isPrivateLanIpv4(ia.address?.hostAddress)) {
                            try {
                                s.send(DatagramPacket(payload, payload.size, bcast, DISCOVERY_PORT))
                            } catch (_: Throwable) {}
                        }
                    }
                }
                // 3) Limited broadcast fallback (helpful on Android personal hotspots)
                try {
                    s.send(DatagramPacket(payload, payload.size, InetAddress.getByName("255.255.255.255"), DISCOVERY_PORT))
                } catch (_: Throwable) {}
            }
        } catch (_: Throwable) {}
    }

    private fun publishLivePeers() {
        val now = System.currentTimeMillis()
        val myIp = _localIp.value
        peersMap.entries.removeIf { (_, p) ->
            (now - p.lastSeenMs) > PEER_TTL_MS || (myIp.isNotEmpty() && p.ipAddress == myIp)
        }
        val list = peersMap.values.sortedBy { it.label.lowercase() }
        if (list != _nearbyPeers.value) {
            _nearbyPeers.value = list
        }
    }

    private fun detectLocalLanIpv4(): String {
        return try {
            var fallback = ""
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return ""
            while (ifaces.hasMoreElements()) {
                val nif = ifaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val name = nif.name.orEmpty().lowercase()
                val isWifiOrAp = name.startsWith("wlan") ||
                    name.startsWith("ap") ||
                    name.startsWith("swlan") ||
                    name.startsWith("softap") ||
                    name.startsWith("p2p") ||
                    name.startsWith("eth")
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val a = addrs.nextElement()
                    if (a is Inet4Address && !a.isLoopbackAddress) {
                        val ip = a.hostAddress.orEmpty()
                        if (QrCodeHelper.isPrivateLanIpv4(ip)) {
                            if (isWifiOrAp) return ip
                            if (fallback.isEmpty() && !name.startsWith("rmnet") && !name.startsWith("ccmni")) {
                                fallback = ip
                            }
                        }
                    }
                }
            }
            fallback
        } catch (_: Throwable) {
            ""
        }
    }
}
