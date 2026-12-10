package com.example;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.audiofx.AutomaticGainControl;
import android.media.audiofx.NoiseSuppressor;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.PowerManager;
import android.util.Log;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketException;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SipEngine {

    public interface SipListener {
        void onState(String value);
        void onRegistration(int code, String message);
        void onCallState(String state);
        void onIncomingCall(String number);
        void onBalance(String value);
        default void onBalanceWithCurrency(String balance, String currency) {
            onBalance(balance);
        }
        default void onIncomingMessage(String sender, String body) {}
        default void onAudioQuality(SipHdAudioEngine.QualitySnapshot snapshot) {}
    }

    public interface MessageCallback {
        void onResult(boolean success, String statusMessage);
    }

    public interface Listener {
        void onStatus(String status);
    }

    private static final String TAG = "SALAM_SIP";
    private static SipEngine instance;

    private final Context context;
    private final Random random = new Random();

    private DatagramSocket sipSocket;
    private Thread sipThread;
    private final Object socketLock = new Object();
    private volatile boolean running;
    private volatile boolean autoReconnectEnabled;

    private volatile String username;
    private volatile String password;
    private volatile String server;
    private volatile int serverPort = 5060;
    private volatile String outboundProxy = "";
    private volatile String regularProxy = "";
    private volatile boolean useIpv6Sdp = false;
    private volatile String localIp = "0.0.0.0";
    private volatile int localSipPort;
    private volatile InetAddress cachedServerAddress;
    private volatile String cachedServerHost;
    private volatile boolean noiseCancellationEnabled = true;

    public void setProxyConfig(String outboundProxyRaw, String regularProxyRaw, boolean ipv6InSdp) {
        this.outboundProxy = sanitizeProxySpec(outboundProxyRaw);
        this.regularProxy = sanitizeProxySpec(regularProxyRaw);
        this.useIpv6Sdp = ipv6InSdp;
        this.cachedServerAddress = null;
        this.cachedServerHost = null;
    }

    public void setNoiseCancellationEnabled(boolean enabled) {
        this.noiseCancellationEnabled = enabled;
        SipHdAudioEngine.setGlobalNoiseCancellationEnabled(enabled);
        try {
            if (noiseSuppressor != null) noiseSuppressor.setEnabled(enabled);
        } catch (Exception ignored) {}
    }

    private static String sanitizeProxySpec(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.toLowerCase(Locale.US).startsWith("sip:")) s = s.substring(4);
        else if (s.toLowerCase(Locale.US).startsWith("sips:")) s = s.substring(5);
        int semi = s.indexOf(';');
        if (semi >= 0) s = s.substring(0, semi);
        int slash = s.indexOf('/');
        if (slash >= 0) s = s.substring(0, slash);
        return s.trim();
    }

    private String resolveFirstHopHost() {
        String spec = !outboundProxy.isEmpty() ? outboundProxy : (!regularProxy.isEmpty() ? regularProxy : "");
        if (spec.isEmpty()) return server;
        if (spec.startsWith("[")) {
            int rb = spec.indexOf(']');
            return rb > 1 ? spec.substring(1, rb).trim() : server;
        }
        int colon = spec.lastIndexOf(':');
        if (colon > 0 && spec.indexOf(':') == colon) {
            return spec.substring(0, colon).trim();
        }
        return spec;
    }

    private int resolveFirstHopPort() {
        String spec = !outboundProxy.isEmpty() ? outboundProxy : (!regularProxy.isEmpty() ? regularProxy : "");
        if (spec.isEmpty()) return serverPort;
        if (spec.startsWith("[")) {
            int rb = spec.indexOf(']');
            if (rb > 0 && rb + 2 <= spec.length() && spec.charAt(rb + 1) == ':') {
                try {
                    int p = Integer.parseInt(spec.substring(rb + 2).trim());
                    if (p > 0 && p <= 65535) return p;
                } catch (Exception ignored) {}
            }
            return 5060;
        }
        int colon = spec.lastIndexOf(':');
        if (colon > 0 && spec.indexOf(':') == colon) {
            try {
                int p = Integer.parseInt(spec.substring(colon + 1).trim());
                if (p > 0 && p <= 65535) return p;
            } catch (Exception ignored) {}
        }
        return 5060;
    }

    /**
     * When BOTH Outbound Proxy and Regular Proxy are set, RFC 3261 loose-routing sends the UDP packet
     * to the Outbound Proxy on the first hop with a Route header directing the second hop to the Regular Proxy.
     */
    private String buildSecondHopRouteHeader() {
        if (!outboundProxy.isEmpty() && !regularProxy.isEmpty()
                && !outboundProxy.equalsIgnoreCase(regularProxy)) {
            return "Route: <sip:" + regularProxy + ";lr>\r\n";
        }
        return "";
    }

    private String getSdpAddressFamily() {
        if (useIpv6Sdp) {
            String v6 = discoverLocalIpv6();
            if (!v6.isEmpty()) return "IP6";
        }
        return "IP4";
    }

    private String getSdpAddressValue() {
        if (useIpv6Sdp) {
            String v6 = discoverLocalIpv6();
            if (!v6.isEmpty()) return v6;
        }
        return localIp;
    }

    private String realm;
    private String nonce;
    private String opaque;
    private String qop;
    private String cnonce;
    private int nonceCount = 0;

    private String fromTag;
    private String callId;
    private int cseq = 1;

    private volatile boolean registered;
    private volatile boolean inCall;
    private volatile boolean outgoingDialing;
    private volatile boolean dialCancelled;
    private volatile boolean incomingDialogActive;
    private volatile boolean muted;
    private volatile boolean speaker;
    private volatile long lastRegisterSentAtMs = 0L;
    private volatile long lastRegisterAckAtMs = 0L;
    private volatile long lastNatKeepAliveAtMs = 0L;
    private volatile long outgoingDialStartedAtMs = 0L;
    private volatile int missedKeepAliveCount = 0;

    private String currentTarget;
    private String remoteContactUri;
    private String dialogTo;
    private String inviteBranch;
    private int inviteCseq = 1;
    private String inviteAuthHeaderName;
    private String inviteAuthValue;
    private final java.util.List<String> routeSet = new java.util.concurrent.CopyOnWriteArrayList<>();

    private String byePendingUri;
    private String byePendingFrom;
    private String byePendingTo;
    private String byePendingCallId;
    private int byePendingCseq;

    private String remoteRtpIp;
    private int remoteRtpPort = -1;
    private int localRtpPort = -1;
    private volatile int remoteTelephoneEventPt = 101;
    private volatile boolean remoteHasTelephoneEvent = false;
    private final java.util.concurrent.ConcurrentLinkedQueue<Integer> dtmfQueue =
            new java.util.concurrent.ConcurrentLinkedQueue<>();

    private volatile int negotiatedPayloadType = SipHdAudioEngine.PT_PCMU;
    private volatile int activeRxPayloadType = SipHdAudioEngine.PT_PCMU;
    private volatile InetAddress latchedRemoteRtpAddr;
    private volatile int latchedRemoteRtpPort = -1;
    private volatile SipHdAudioEngine.AdaptiveJitterBuffer activeJitterBuffer;
    private volatile String activeCodecLabel = "HD PCMU";

    private AudioRecord recorder;
    private AudioTrack player;
    private AcousticEchoCanceler echoCanceler;
    private NoiseSuppressor noiseSuppressor;
    private AutomaticGainControl autoGainControl;
    private AudioFocusRequest audioFocusRequest;
    private DatagramSocket rtpSocket;
    private Thread rtpSendThread;
    private Thread rtpReceiveThread;
    private Thread rtpPlayThread;
    private Thread keepAliveThread;
    private Thread ringbackThread;
    private Thread earlyMediaThread;
    private volatile boolean ringbackRunning;
    private volatile boolean earlyMediaReceiving;
    private DatagramSocket earlyMediaSocket;
    private PowerManager.WakeLock cpuWakeLock;
    private PowerManager.WakeLock proximityWakeLock;
    private WifiManager.WifiLock wifiLock;

    private String incomingCallMsg;
    private String incomingCallId;
    private String incomingFromTag;
    private String incomingToTag;
    private String incomingVia;
    private String incomingFrom;
    private String incomingTo;
    private String incomingCSeq;
    private String incomingCallerNumber = "";
    private String incomingCallerDisplayName = "";
    private volatile boolean isIncomingCallRing = false;
    private volatile String lastSipBalance = "";
    private volatile String lastSipBalanceCurrency = "";
    private volatile String subscribeAuthCallId = "";

    public String getIncomingCallerDisplayName() {
        return incomingCallerDisplayName == null ? "" : incomingCallerDisplayName;
    }

    public String getLastSipBalance() {
        return lastSipBalance == null ? "" : lastSipBalance;
    }

    public String getLastSipBalanceCurrency() {
        return lastSipBalanceCurrency == null ? "" : lastSipBalanceCurrency;
    }

    public String getActiveCallPeerNumber() {
        if (currentTarget != null && !currentTarget.trim().isEmpty()) {
            return currentTarget.trim();
        }
        return incomingCallerNumber == null ? "" : incomingCallerNumber.trim();
    }

    public boolean isOutgoingDialing() {
        return outgoingDialing;
    }

    public boolean isIncomingRinging() {
        return isIncomingCallRing;
    }

    /**
     * Called when real-time internet verification detects actual loss of internet / 0 MB
     * so UI immediately reflects Offline instead of showing stale green SIP Online.
     */
    public void markNetworkOffline() {
        if (registered) {
            registered = false;
            status("Offline • No Internet");
        }
    }

    private final java.util.Map<String, PendingSipMessage> pendingMessages =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static class PendingSipMessage {
        final String targetUri;
        final String body;
        final MessageCallback callback;
        PendingSipMessage(String targetUri, String body, MessageCallback callback) {
            this.targetUri = targetUri;
            this.body = body;
            this.callback = callback;
        }
    }

    private volatile Listener listener;
    private volatile SipListener sipListener;

    private SipEngine(Context c) {
        context = c.getApplicationContext();
    }

    public static SipEngine get(Context c) {
        if (instance == null) {
            synchronized (SipEngine.class) {
                if (instance == null) instance = new SipEngine(c);
            }
        }
        return instance;
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public void setListener(SipListener l) {
        sipListener = l;
    }

    private void status(final String s) {
        Log.d(TAG, s);
        final Listener l = listener;
        final SipListener sl = sipListener;

        try {
            new android.os.Handler(android.os.Looper.getMainLooper()).post(
                new Runnable() {
                    @Override public void run() {
                        if (l != null) {
                            try { l.onStatus(s); } catch (Exception ignored) {}
                        }
                        if (sl != null) {
                            try { sl.onState(s); } catch (Exception ignored) {}

                            String v = s == null ? "" : s.toLowerCase(Locale.US);
                            try {
                                if (v.contains("registered")) {
                                    sl.onRegistration(200, "Registered");
                                } else if (v.contains("registration failed")) {
                                    sl.onRegistration(-1, s);
                                } else if (v.startsWith("calling")) {
                                    sl.onCallState("Calling");
                                } else if (v.contains("ringing")) {
                                    sl.onCallState("Ringing");
                                } else if (v.contains("call connected")) {
                                    sl.onCallState("Connected");
                                } else if (v.contains("call failed")) {
                                    sl.onCallState("Error");
                                } else if (v.contains("call ended")) {
                                    sl.onCallState("Call ended");
                                }
                            } catch (Exception ignored) {}
                        }
                    }
                }
            );
        } catch (Exception ignored) {}
    }

    public void start() throws Exception {
        synchronized (socketLock) {
            if (running && sipSocket != null && !sipSocket.isClosed()) return;

            try {
                if (sipSocket != null) {
                    try { sipSocket.close(); } catch (Exception ignored) {}
                }

                sipSocket = new DatagramSocket(0);
                try { sipSocket.setTrafficClass(0xB8); } catch (Exception ignored) {} // DSCP EF QoS for SIP signaling
                localSipPort = sipSocket.getLocalPort();
                localIp = discoverLocalIp();

                running = true;
                sipThread = new Thread(new Runnable() {
                    @Override public void run() { sipLoop(); }
                }, "SIP-UDP");
                sipThread.start();

                startKeepAliveTimer();
                status("SIP engine started: " + localIp + ":" + localSipPort);
            } catch (Exception e) {
                running = false;
                if (sipSocket != null) {
                    try { sipSocket.close(); } catch (Exception ignored) {}
                }
                sipSocket = null;
                throw new Exception("UDP start failed: " + safeMessage(e), e);
            }
        }
    }

    private void startKeepAliveTimer() {
        if (keepAliveThread != null && keepAliveThread.isAlive()) return;
        keepAliveThread = new Thread(new Runnable() {
            @Override public void run() {
                while (running) {
                    try {
                        Thread.sleep(5000L);
                        if (!running) break;

                        long now = System.currentTimeMillis();

                        // Guard outgoing dialing so a lost INVITE never stays frozen indefinitely
                        if (outgoingDialing && !inCall && !dialCancelled
                                && outgoingDialStartedAtMs > 0L
                                && (now - outgoingDialStartedAtMs) > 38000L) {
                            outgoingDialStartedAtMs = 0L;
                            status("Call failed: Request Timeout");
                            hangup();
                            continue;
                        }

                        if (!autoReconnectEnabled || username == null || password == null || server == null) {
                            continue;
                        }

                        // Detect stalled REGISTER refresh (e.g., silent carrier NAT drop on ICC / BD VoIP)
                        if (lastRegisterSentAtMs > 0L
                                && lastRegisterSentAtMs > lastRegisterAckAtMs
                                && (now - lastRegisterSentAtMs) > 10000L) {
                            missedKeepAliveCount++;
                            if (missedKeepAliveCount >= 2) {
                                missedKeepAliveCount = 0;
                                registered = false;
                                cachedServerAddress = null;
                                localIp = discoverLocalIp();
                                status("SIP connection lost, reconnecting...");
                                try {
                                    sendAuthenticatedOrFreshRegister();
                                } catch (Exception ignored) {}
                                continue;
                            }
                        }

                        // Send lightweight NAT keepalive every 10s on BD/cellular CGNAT (15s on WiFi)
                        boolean aggressiveKeepAlive = SipHdAudioEngine.isCellularActive(context)
                                || SipHdAudioEngine.MODE_BD_CARRIER.equals(IPDialToolsStore.getVoiceQualityMode(context));
                        long keepAliveIntervalMs = aggressiveKeepAlive ? 10000L : 15000L;
                        if (registered && (now - lastNatKeepAliveAtMs) >= keepAliveIntervalMs) {
                            sendNatKeepAlive();
                        }

                        // Periodic authenticated re-REGISTER every 45s (or retry if dropped)
                        if ((registered && (now - lastRegisterSentAtMs) >= 45000L)
                                || (!registered && !outgoingDialing && !inCall
                                    && (now - lastRegisterSentAtMs) >= 12000L)) {
                            localIp = discoverLocalIp();
                            sendAuthenticatedOrFreshRegister();
                        }
                    } catch (InterruptedException ie) {
                        if (!running) break;
                    } catch (Exception e) {
                        Log.w(TAG, "Keepalive error: " + safeMessage(e));
                    }
                }
            }
        }, "SIP-KEEPALIVE");
        keepAliveThread.start();
    }

    private void sendNatKeepAlive() {
        try {
            DatagramSocket sock = sipSocket;
            if (!running || sock == null || sock.isClosed() || server == null || server.isEmpty()) return;
            InetAddress addr = resolveServerAddress();
            int dstPort = resolveFirstHopPort();
            byte[] crlf = new byte[]{'\r', '\n', '\r', '\n'};
            sock.send(new DatagramPacket(crlf, crlf.length, addr, dstPort));
            lastNatKeepAliveAtMs = System.currentTimeMillis();
        } catch (Exception ignored) {}
    }

    private void sendAuthenticatedOrFreshRegister() throws Exception {
        if (realm != null && nonce != null && !realm.isEmpty() && !nonce.isEmpty()) {
            try {
                nonceCount = Math.max(1, nonceCount + 1);
                cnonce = token(16);
                String auth = buildDigest("REGISTER", "sip:" + server);
                String hdr = "Authorization";
                sendRegister(hdr, auth, 180);
                return;
            } catch (Exception ignored) {}
        }
        sendRegister(null, null, 180);
    }

    public boolean isRegistered() {
        return registered;
    }

    public boolean isInCall() {
        return inCall;
    }

    public void reconnect() {
        if (!autoReconnectEnabled || username == null || password == null || server == null) return;
        final long now = System.currentTimeMillis();
        if ((now - lastRegisterSentAtMs) < 3500L) return;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    cachedServerAddress = null;
                    localIp = discoverLocalIp();
                    if (!running || sipSocket == null || sipSocket.isClosed()) {
                        start();
                    }
                    sendAuthenticatedOrFreshRegister();
                } catch (Exception e) {
                    status("Reconnect failed: " + safeMessage(e));
                }
            }
        }, "SIP-RECONNECT").start();
    }

    public void sendDtmf(final char digit) {
        if (!inCall && !outgoingDialing) return;
        final int code = mapDtmfCode(digit);
        if (code < 0) return;

        // 1) Enqueue RFC 2833 / 4733 RTP telephone-event on active media stream (standard for IVR call centers)
        if (rtpSocket != null && !rtpSocket.isClosed()) {
            dtmfQueue.offer(code);
        }

        // 2) Send SIP INFO fallback only when remote SDP did not advertise telephone-event PT
        //    (avoids duplicate digits on Asterisk/FreeSWITCH dtmfmode=auto)
        if (remoteHasTelephoneEvent && rtpSocket != null && !rtpSocket.isClosed()) {
            Log.d(TAG, "Queued RFC2833 DTMF " + digit + " (code=" + code + ", pt=" + remoteTelephoneEventPt + ")");
            return;
        }

        final String targetUri = resolveActiveDialogTarget();
        if (targetUri == null || targetUri.isEmpty()) return;

        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String fromHdr;
                    String toHdr;
                    String dlgCallId;
                    if (incomingDialogActive && incomingCallId != null) {
                        fromHdr = incomingTo != null
                                ? (incomingTo + (incomingTo.contains("tag=") ? "" : ";tag=" + incomingToTag))
                                : ("<sip:" + username + "@" + server + ">;tag=" + incomingToTag);
                        toHdr = incomingFrom != null ? incomingFrom : ("<" + targetUri + ">");
                        dlgCallId = incomingCallId;
                    } else {
                        fromHdr = "<sip:" + username + "@" + server + ">;tag=" + fromTag;
                        toHdr = (dialogTo != null && !dialogTo.isEmpty()) ? dialogTo : ("<" + targetUri + ">");
                        dlgCallId = callId;
                    }

                    String body = "Signal=" + digit + "\r\nDuration=160\r\n";
                    StringBuilder b = new StringBuilder();
                    b.append("INFO ").append(targetUri).append(" SIP/2.0\r\n");
                    b.append("Via: SIP/2.0/UDP ").append(localIp).append(":").append(localSipPort)
                            .append(";branch=z9hG4bK").append(token(10)).append(";rport\r\n");
                    b.append("Max-Forwards: 70\r\n");
                    for (String route : routeSet) {
                        b.append("Route: ").append(route).append("\r\n");
                    }
                    b.append("From: ").append(fromHdr).append("\r\n");
                    b.append("To: ").append(toHdr).append("\r\n");
                    b.append("Call-ID: ").append(dlgCallId).append("\r\n");
                    b.append("CSeq: ").append(++cseq).append(" INFO\r\n");
                    b.append("Content-Type: application/dtmf-relay\r\n");
                    b.append("User-Agent: Salam-SIP/Pro\r\n");
                    b.append("Content-Length: ").append(body.getBytes("UTF-8").length).append("\r\n\r\n");
                    b.append(body);
                    sendSip(b.toString());
                } catch (Exception ignored) {}
            }
        }, "SIP-DTMF-INFO").start();
    }

    private int mapDtmfCode(char digit) {
        if (digit >= '0' && digit <= '9') return digit - '0';
        if (digit == '*') return 10;
        if (digit == '#') return 11;
        char up = Character.toUpperCase(digit);
        if (up >= 'A' && up <= 'D') return 12 + (up - 'A');
        return -1;
    }

    private String resolveActiveDialogTarget() {
        if (remoteContactUri != null && !remoteContactUri.isEmpty()) return remoteContactUri;
        if (incomingDialogActive && incomingFrom != null) {
            String u = extractSipUri(incomingFrom);
            if (u != null && !u.isEmpty()) return u;
        }
        if (currentTarget != null && !currentTarget.isEmpty()) return currentTarget;
        return server != null ? ("sip:" + server) : "";
    }

    public void login(String user, String pass, String host, int port) throws Exception {
        if (user == null || user.trim().length() == 0)
            throw new Exception("Username is empty");
        if (pass == null || pass.length() == 0)
            throw new Exception("Password is empty");
        if (host == null || host.trim().length() == 0)
            throw new Exception("SIP server is empty");

        username = user.trim();
        password = pass;
        server = host.trim();

        if (server.toLowerCase(Locale.US).startsWith("sip:"))
            server = server.substring(4);
        if (server.toLowerCase(Locale.US).startsWith("sips:"))
            server = server.substring(5);

        int colon = server.lastIndexOf(':');
        if (colon > 0 && server.indexOf(']') < colon) {
            if (port <= 0) {
                try { port = Integer.parseInt(server.substring(colon + 1)); }
                catch (Exception ignored) {}
            }
            server = server.substring(0, colon);
        }

        serverPort = port > 0 ? port : 5060;
        // Load active proxy, IPv6 SDP, and noise cancellation settings automatically
        try {
            this.outboundProxy = sanitizeProxySpec(IPDialFeatureStore.getSipOutboundProxy(context));
            this.regularProxy = sanitizeProxySpec(IPDialFeatureStore.getSipRegularProxy(context));
            this.useIpv6Sdp = IPDialFeatureStore.isSipUseIpv6Sdp(context);
            boolean nc = IPDialToolsStore.isNoiseCancellationEnabled(context);
            this.noiseCancellationEnabled = nc;
            SipHdAudioEngine.setGlobalNoiseCancellationEnabled(nc);
        } catch (Exception ignored) {}
        cachedServerAddress = null;
        cachedServerHost = null;
        autoReconnectEnabled = true;
        registered = false;
        inCall = false;
        outgoingDialing = false;
        dialCancelled = false;
        isIncomingCallRing = false;
        lastSipBalance = "";
        lastSipBalanceCurrency = "";
        subscribeAuthCallId = "";
        lastRegisterSentAtMs = 0L;
        lastRegisterAckAtMs = 0L;
        missedKeepAliveCount = 0;
        realm = null;
        nonce = null;
        opaque = null;
        qop = null;
        cnonce = null;
        nonceCount = 0;

        start();

        fromTag = token(12);
        callId = token(20) + "@" + localIp;
        cseq = 1;

        status("Registering " + username + "@" + server + ":" + serverPort);

        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    sendRegister(null, null, 180);
                } catch (Exception e) {
                    status("REGISTER failed: " + safeMessage(e));
                    Log.e(TAG, "REGISTER send failed", e);
                }
            }
        }, "SIP-REGISTER").start();
    }

    private void sendRegister(String authHeaderName, String authValue) throws Exception {
        sendRegister(authHeaderName, authValue, 180);
    }

    private void sendRegister(String authHeaderName, String authValue, int expiresSec) throws Exception {
        String uri = "sip:" + server;
        String branch = "z9hG4bK" + token(12);

        StringBuilder b = new StringBuilder();
        b.append("REGISTER ").append(uri).append(" SIP/2.0\r\n");
        b.append("Via: SIP/2.0/UDP ").append(localIp).append(":")
                .append(localSipPort).append(";branch=").append(branch).append(";rport\r\n");
        String secondHopRoute = buildSecondHopRouteHeader();
        if (!secondHopRoute.isEmpty()) b.append(secondHopRoute);
        b.append("Max-Forwards: 70\r\n");
        b.append("From: <sip:").append(username).append("@").append(server)
                .append(">;tag=").append(fromTag).append("\r\n");
        b.append("To: <sip:").append(username).append("@").append(server).append(">\r\n");
        b.append("Call-ID: ").append(callId).append("\r\n");
        b.append("CSeq: ").append(cseq++).append(" REGISTER\r\n");
        b.append("Contact: <sip:").append(username).append("@").append(localIp)
                .append(":").append(localSipPort).append(";transport=udp>\r\n");
        b.append("User-Agent: Salam-SIP/Pro\r\n");
        b.append("Expires: ").append(expiresSec).append("\r\n");

        if (authHeaderName != null && authValue != null) {
            b.append(authHeaderName).append(": ").append(authValue).append("\r\n");
        }

        b.append("Content-Length: 0\r\n\r\n");
        if (expiresSec > 0) {
            lastRegisterSentAtMs = System.currentTimeMillis();
        }
        sendSip(b.toString());
    }

    public void call(String peer) throws Exception {
        if (!registered) throw new Exception("Account is not registered");
        if (peer == null || peer.trim().length() == 0)
            throw new Exception("Enter destination number");

        stopRingback();
        currentTarget = normalizeUri(peer);
        remoteContactUri = null;
        dialogTo = null;
        routeSet.clear();
        dtmfQueue.clear();
        remoteHasTelephoneEvent = false;
        remoteTelephoneEventPt = 101;
        fromTag = token(12);
        callId = token(20) + "@" + localIp;
        cseq = 1;
        inviteCseq = cseq;
        inviteBranch = "z9hG4bK" + token(12);
        inCall = false;
        dialCancelled = false;
        outgoingDialing = true;
        outgoingDialStartedAtMs = System.currentTimeMillis();
        incomingDialogActive = false;
        isIncomingCallRing = false;
        inviteAuthHeaderName = null;
        inviteAuthValue = null;
        byePendingUri = null;
        remoteRtpIp = null;
        remoteRtpPort = -1;

        status("Calling " + currentTarget);
        acquireCallWakeLocks();
        startRingback(false);

        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    sendInvite(null, null);
                } catch (Exception e) {
                    outgoingDialing = false;
                    status("INVITE failed: " + safeMessage(e));
                    Log.e(TAG, "INVITE send failed", e);
                }
            }
        }, "SIP-INVITE").start();
    }

    public void sendSipMessage(final String peer, final String body, final MessageCallback callback) {
        if (!registered) {
            if (callback != null) callback.onResult(false, "SIP account is offline");
            return;
        }
        if (peer == null || peer.trim().isEmpty() || body == null || body.trim().isEmpty()) {
            if (callback != null) callback.onResult(false, "Recipient or message is empty");
            return;
        }

        final String targetUri = normalizeUri(peer);
        final String msgCallId = token(20) + "@" + localIp;
        pendingMessages.put(msgCallId, new PendingSipMessage(targetUri, body, callback));

        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    sendSipMessagePacket(targetUri, body, msgCallId, null, null);
                } catch (Exception e) {
                    pendingMessages.remove(msgCallId);
                    if (callback != null) callback.onResult(false, "SIP send failed: " + safeMessage(e));
                }
            }
        }, "SIP-MESSAGE").start();
    }

    private void sendSipMessagePacket(
            String targetUri,
            String body,
            String msgCallId,
            String authHeaderName,
            String authValue
    ) throws Exception {
        String branch = "z9hG4bK" + token(12);
        byte[] bodyBytes = body.getBytes("UTF-8");

        StringBuilder b = new StringBuilder();
        b.append("MESSAGE ").append(targetUri).append(" SIP/2.0\r\n");
        b.append("Via: SIP/2.0/UDP ").append(localIp).append(":")
                .append(localSipPort).append(";branch=").append(branch).append(";rport\r\n");
        b.append("Max-Forwards: 70\r\n");
        b.append("From: <sip:").append(username).append("@").append(server)
                .append(">;tag=").append(token(10)).append("\r\n");
        b.append("To: <").append(targetUri).append(">\r\n");
        b.append("Call-ID: ").append(msgCallId).append("\r\n");
        b.append("CSeq: ").append(++cseq).append(" MESSAGE\r\n");
        b.append("Content-Type: text/plain; charset=UTF-8\r\n");
        b.append("User-Agent: Salam-SIP/Pro\r\n");

        if (authHeaderName != null && authValue != null) {
            b.append(authHeaderName).append(": ").append(authValue).append("\r\n");
        }

        b.append("Content-Length: ").append(bodyBytes.length).append("\r\n\r\n");
        b.append(body);

        sendSip(b.toString());
    }

    public void requestSipBalanceProbe() {
        if (!registered || username == null || server == null || !running || sipSocket == null) return;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String subCallId = token(20) + "@" + localIp;
                    sendBalanceSubscribePacket(subCallId, null, null);
                } catch (Exception ignored) {}
            }
        }, "SIP-BAL-PROBE").start();
    }

    private void sendBalanceSubscribePacket(String subCallId, String authHeaderName, String authValue) throws Exception {
        if (username == null || server == null) return;
        String targetUri = "sip:" + username + "@" + server;
        String branch = "z9hG4bK" + token(12);
        StringBuilder b = new StringBuilder();
        b.append("SUBSCRIBE ").append(targetUri).append(" SIP/2.0\r\n");
        b.append("Via: SIP/2.0/UDP ").append(localIp).append(":")
                .append(localSipPort).append(";branch=").append(branch).append(";rport\r\n");
        b.append("Max-Forwards: 70\r\n");
        b.append("From: <sip:").append(username).append("@").append(server)
                .append(">;tag=").append(fromTag != null ? fromTag : token(10)).append("\r\n");
        b.append("To: <").append(targetUri).append(">\r\n");
        b.append("Call-ID: ").append(subCallId).append("\r\n");
        b.append("CSeq: ").append(++cseq).append(" SUBSCRIBE\r\n");
        b.append("Contact: <sip:").append(username).append("@").append(localIp)
                .append(":").append(localSipPort).append(";transport=udp>\r\n");
        b.append("Event: balance\r\n");
        b.append("Expires: 0\r\n");
        b.append("Accept: application/json, text/plain, application/xml\r\n");
        b.append("User-Agent: Salam-SIP/Pro\r\n");
        if (authHeaderName != null && authValue != null) {
            b.append(authHeaderName).append(": ").append(authValue).append("\r\n");
        }
        b.append("Content-Length: 0\r\n\r\n");
        sendSip(b.toString());
    }

    private void sendInvite(String authHeaderName, String authValue) throws Exception {
        localRtpPort = chooseRtpPort();
        if (authHeaderName != null && authValue != null) {
            cseq++;
            inviteAuthHeaderName = authHeaderName;
            inviteAuthValue = authValue;
        } else {
            inviteAuthHeaderName = null;
            inviteAuthValue = null;
        }
        inviteCseq = cseq;
        inviteBranch = "z9hG4bK" + token(12);

        boolean preferPcma = shouldPreferPcmaForBd();
        String offerCodecs = preferPcma ? "8 0 101" : "0 8 101";
        String sdpAf = getSdpAddressFamily();
        String sdpIp = getSdpAddressValue();
        String sdp =
            "v=0\r\n" +
            "o=SalamSIP 0 0 IN " + sdpAf + " " + sdpIp + "\r\n" +
            "s=Salam SIP HD Voice\r\n" +
            "c=IN " + sdpAf + " " + sdpIp + "\r\n" +
            "t=0 0\r\n" +
            "m=audio " + localRtpPort + " RTP/AVP " + offerCodecs + "\r\n" +
            (preferPcma
                ? "a=rtpmap:8 PCMA/8000\r\na=rtpmap:0 PCMU/8000\r\n"
                : "a=rtpmap:0 PCMU/8000\r\na=rtpmap:8 PCMA/8000\r\n") +
            "a=rtpmap:101 telephone-event/8000\r\n" +
            "a=fmtp:101 0-16\r\n" +
            "a=ptime:20\r\n" +
            "a=maxptime:40\r\n" +
            "a=sendrecv\r\n";

        StringBuilder b = new StringBuilder();
        b.append("INVITE ").append(currentTarget).append(" SIP/2.0\r\n");
        b.append("Via: SIP/2.0/UDP ").append(localIp).append(":")
                .append(localSipPort).append(";branch=").append(inviteBranch).append(";rport\r\n");
        String secondHopRoute = buildSecondHopRouteHeader();
        if (!secondHopRoute.isEmpty()) b.append(secondHopRoute);
        b.append("Max-Forwards: 70\r\n");
        b.append("From: <sip:").append(username).append("@").append(server)
                .append(">;tag=").append(fromTag).append("\r\n");
        b.append("To: <").append(currentTarget).append(">\r\n");
        b.append("Call-ID: ").append(callId).append("\r\n");
        b.append("CSeq: ").append(inviteCseq).append(" INVITE\r\n");
        b.append("Contact: <sip:").append(username).append("@").append(localIp)
                .append(":").append(localSipPort).append(";transport=udp>\r\n");
        b.append("Content-Type: application/sdp\r\n");
        b.append("User-Agent: Salam-SIP/Pro\r\n");

        if (authHeaderName != null && authValue != null) {
            b.append(authHeaderName).append(": ").append(authValue).append("\r\n");
        }

        b.append("Content-Length: ").append(sdp.getBytes("UTF-8").length).append("\r\n\r\n");
        b.append(sdp);

        if (dialCancelled || !outgoingDialing) {
            return;
        }
        sendSip(b.toString());
    }

    public void answer() {
        if (!isIncomingCallRing || incomingCallMsg == null) {
            status("No incoming call to answer");
            return;
        }

        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    localRtpPort = chooseRtpPort();
                    parseRemoteSdp(incomingCallMsg);

                    boolean usePcmaFirst = (negotiatedPayloadType == SipHdAudioEngine.PT_PCMA);
                    String codecOrder = usePcmaFirst ? "8 0 101" : "0 8 101";
                    String ansAf = getSdpAddressFamily();
                    String ansIp = getSdpAddressValue();
                    String sdp =
                        "v=0\r\n" +
                        "o=SalamSIP 0 0 IN " + ansAf + " " + ansIp + "\r\n" +
                        "s=Salam SIP HD Voice\r\n" +
                        "c=IN " + ansAf + " " + ansIp + "\r\n" +
                        "t=0 0\r\n" +
                        "m=audio " + localRtpPort + " RTP/AVP " + codecOrder + "\r\n" +
                        (usePcmaFirst
                            ? "a=rtpmap:8 PCMA/8000\r\na=rtpmap:0 PCMU/8000\r\n"
                            : "a=rtpmap:0 PCMU/8000\r\na=rtpmap:8 PCMA/8000\r\n") +
                        "a=rtpmap:101 telephone-event/8000\r\n" +
                        "a=fmtp:101 0-16\r\n" +
                        "a=ptime:20\r\n" +
                        "a=maxptime:40\r\n" +
                        "a=sendrecv\r\n";

                    StringBuilder b = new StringBuilder();
                    b.append("SIP/2.0 200 OK\r\n");
                    b.append("Via: ").append(incomingVia).append("\r\n");
                    b.append("From: ").append(incomingFrom).append("\r\n");
                    b.append("To: ").append(incomingTo).append(incomingTo.contains("tag=") ? "" : ";tag=" + incomingToTag).append("\r\n");
                    b.append("Call-ID: ").append(incomingCallId).append("\r\n");
                    b.append("CSeq: ").append(incomingCSeq).append("\r\n");
                    b.append("Contact: <sip:").append(username).append("@").append(localIp).append(":").append(localSipPort).append(";transport=udp>\r\n");
                    b.append("Content-Type: application/sdp\r\n");
                    b.append("User-Agent: Salam-SIP/Pro\r\n");
                    b.append("Content-Length: ").append(sdp.getBytes("UTF-8").length).append("\r\n\r\n");
                    b.append(sdp);

                    sendSip(b.toString());

                    IPDialCallNotificationManager.cancelIncomingCallNotification(context);
                    remoteContactUri = extractSipUri(header(incomingCallMsg, "Contact"));
                    isIncomingCallRing = false;
                    outgoingDialing = false;
                    incomingDialogActive = true;
                    inCall = true;
                    status("CALL CONNECTED");
                    startAudio();
                } catch (Exception e) {
                    status("Answer failed: " + safeMessage(e));
                }
            }
        }, "SIP-ANSWER").start();
    }

    public void reject() {
        IPDialCallNotificationManager.cancelIncomingCallNotification(context);
        if (isIncomingCallRing && incomingCallMsg != null) {
            new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        StringBuilder b = new StringBuilder();
                        b.append("SIP/2.0 486 Busy Here\r\n");
                        b.append("Via: ").append(incomingVia).append("\r\n");
                        b.append("From: ").append(incomingFrom).append("\r\n");
                        b.append("To: ").append(incomingTo).append(incomingTo.contains("tag=") ? "" : ";tag=" + incomingToTag).append("\r\n");
                        b.append("Call-ID: ").append(incomingCallId).append("\r\n");
                        b.append("CSeq: ").append(incomingCSeq).append("\r\n");
                        b.append("User-Agent: Salam-SIP/Pro\r\n");
                        b.append("Content-Length: 0\r\n\r\n");
                        sendSip(b.toString());
                    } catch (Exception ignored) {}
                }
            }).start();
            isIncomingCallRing = false;
        }
        outgoingDialing = false;
        incomingDialogActive = false;
        inCall = false;
        stopAudio();
        IPDialBackgroundService.stopCallForeground(context);
    }

    public void hangup() {
        if (!inCall && !isIncomingCallRing && !outgoingDialing) return;

        if (isIncomingCallRing) {
            reject();
            return;
        }

        try {
            if (!inCall && outgoingDialing && currentTarget != null) {
                // Outgoing call is still dialing/ringing — must send CANCEL matching INVITE branch & CSeq
                dialCancelled = true;
                String branch = inviteBranch != null ? inviteBranch : ("z9hG4bK" + token(10));
                StringBuilder c = new StringBuilder();
                c.append("CANCEL ").append(currentTarget).append(" SIP/2.0\r\n");
                c.append("Via: SIP/2.0/UDP ").append(localIp).append(":").append(localSipPort)
                        .append(";branch=").append(branch).append(";rport\r\n");
                c.append("Max-Forwards: 70\r\n");
                c.append("From: <sip:").append(username).append("@").append(server)
                        .append(">;tag=").append(fromTag).append("\r\n");
                c.append("To: <").append(currentTarget).append(">\r\n");
                c.append("Call-ID: ").append(callId).append("\r\n");
                c.append("CSeq: ").append(inviteCseq).append(" CANCEL\r\n");
                if (inviteAuthHeaderName != null && inviteAuthValue != null) {
                    c.append(inviteAuthHeaderName).append(": ").append(inviteAuthValue).append("\r\n");
                }
                c.append("User-Agent: Salam-SIP/Pro\r\n");
                c.append("Content-Length: 0\r\n\r\n");
                final String cancelMsg = c.toString();
                sendSip(cancelMsg);
                new Thread(new Runnable() {
                    @Override public void run() {
                        try {
                            Thread.sleep(100L);
                            if (running && sipSocket != null && !sipSocket.isClosed()) sendSip(cancelMsg);
                            Thread.sleep(200L);
                            if (running && sipSocket != null && !sipSocket.isClosed()) sendSip(cancelMsg);
                        } catch (Exception ignored) {}
                    }
                }, "SIP-CANCEL-BURST").start();
            } else if (inCall) {
                String uri;
                String fromHeader;
                String toHeader;
                String dlgCallId;

                if (incomingDialogActive && incomingCallId != null) {
                    uri = (remoteContactUri != null && !remoteContactUri.isEmpty())
                            ? remoteContactUri
                            : (extractSipUri(incomingFrom) != null ? extractSipUri(incomingFrom) : ("sip:" + server));
                    fromHeader = incomingTo != null
                            ? (incomingTo + (incomingTo.contains("tag=") ? "" : ";tag=" + incomingToTag))
                            : ("<sip:" + username + "@" + server + ">;tag=" + incomingToTag);
                    toHeader = incomingFrom != null ? incomingFrom : ("<" + uri + ">");
                    dlgCallId = incomingCallId;
                } else {
                    uri = (remoteContactUri != null && !remoteContactUri.isEmpty())
                            ? remoteContactUri
                            : (currentTarget != null ? currentTarget : ("sip:" + server));
                    fromHeader = "<sip:" + username + "@" + server + ">;tag=" + fromTag;
                    toHeader = (dialogTo != null && dialogTo.length() > 0)
                            ? dialogTo
                            : ("<" + uri + ">");
                    dlgCallId = callId;
                }

                final int byeSeq = ++cseq;
                byePendingUri = uri;
                byePendingFrom = fromHeader;
                byePendingTo = toHeader;
                byePendingCallId = dlgCallId;
                byePendingCseq = byeSeq;

                final String byePacket = buildByePacket(uri, fromHeader, toHeader, dlgCallId, byeSeq, null, null);
                sendSip(byePacket);
                new Thread(new Runnable() {
                    @Override public void run() {
                        try {
                            Thread.sleep(120L);
                            if (running && sipSocket != null && !sipSocket.isClosed()) sendSip(byePacket);
                            Thread.sleep(220L);
                            if (running && sipSocket != null && !sipSocket.isClosed()) sendSip(byePacket);
                        } catch (Exception ignored) {}
                    }
                }, "SIP-BYE-BURST").start();
            }
        } catch (Exception e) {
            Log.e(TAG, "hangup SIP", e);
        }

        stopAudio();
        inCall = false;
        outgoingDialing = false;
        incomingDialogActive = false;
        isIncomingCallRing = false;
        IPDialBackgroundService.stopCallForeground(context);
        status("Call ended");
        if (sipListener != null) {
            try { sipListener.onCallState("Call ended"); } catch (Exception ignored) {}
        }
    }

    private String buildByePacket(
            String uri,
            String fromHeader,
            String toHeader,
            String dlgCallId,
            int byeSeq,
            String authHeaderName,
            String authValue
    ) {
        StringBuilder b = new StringBuilder();
        b.append("BYE ").append(uri).append(" SIP/2.0\r\n");
        b.append("Via: SIP/2.0/UDP ").append(localIp).append(":").append(localSipPort)
                .append(";branch=z9hG4bK").append(token(10)).append(";rport\r\n");
        b.append("Max-Forwards: 70\r\n");
        for (String route : routeSet) {
            b.append("Route: ").append(route).append("\r\n");
        }
        b.append("From: ").append(fromHeader).append("\r\n");
        b.append("To: ").append(toHeader).append("\r\n");
        b.append("Call-ID: ").append(dlgCallId).append("\r\n");
        b.append("CSeq: ").append(byeSeq).append(" BYE\r\n");
        if (authHeaderName != null && authValue != null) {
            b.append(authHeaderName).append(": ").append(authValue).append("\r\n");
        }
        b.append("User-Agent: Salam-SIP/Pro\r\n");
        b.append("Content-Length: 0\r\n\r\n");
        return b.toString();
    }

    private void sendByePacket(
            String uri,
            String fromHeader,
            String toHeader,
            String dlgCallId,
            int byeSeq,
            String authHeaderName,
            String authValue
    ) throws Exception {
        sendSip(buildByePacket(uri, fromHeader, toHeader, dlgCallId, byeSeq, authHeaderName, authValue));
    }

    public void notifyBalance(String value) {
        notifyBalance(value, "");
    }

    public void notifyBalance(final String value, final String currency) {
        final String cleanVal = value == null ? "" : value.trim();
        final String cleanCur = currency == null ? "" : currency.trim();
        if (!cleanVal.isEmpty() && !"Active".equalsIgnoreCase(cleanVal)) {
            lastSipBalance = cleanVal;
            lastSipBalanceCurrency = cleanCur;
            try {
                IPDialFeatureStore.setBalance(context, cleanVal, cleanCur);
            } catch (Exception ignored) {}
        }
        final SipListener sl = sipListener;
        if (sl != null) {
            try { sl.onBalanceWithCurrency(cleanVal, cleanCur); } catch (Exception ignored) {}
        }
    }

    public void setMute(boolean value) {
        muted = value;
        status(value ? "Mute ON" : "Mute OFF");
    }

    public void setSpeaker(boolean value) {
        speaker = value;
        IPDialCore.setSpeakerAudioEnabled(context, value);
        status(value ? "Speaker ON" : "Speaker OFF");
    }

    public void logout() {
        final boolean wasRegistered = registered;
        autoReconnectEnabled = false;
        registered = false;
        lastSipBalance = "";
        lastSipBalanceCurrency = "";
        subscribeAuthCallId = "";
        lastRegisterSentAtMs = 0L;
        lastRegisterAckAtMs = 0L;
        missedKeepAliveCount = 0;
        hangup();

        final DatagramSocket oldSock = sipSocket;
        running = false;
        sipSocket = null;
        if (keepAliveThread != null) {
            try { keepAliveThread.interrupt(); } catch (Exception ignored) {}
        }

        // Send best-effort Expires: 0 unregister asynchronously so UI/Main thread never stalls
        if (wasRegistered && oldSock != null && !oldSock.isClosed() && username != null && server != null) {
            final String u = username;
            final String s = server;
            final int p = serverPort;
            final String lIp = localIp;
            final int lPort = localSipPort;
            final String fTag = fromTag != null ? fromTag : token(10);
            final String cId = callId != null ? callId : (token(16) + "@" + lIp);
            final int unregSeq = ++cseq;
            new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        InetAddress addr = cachedServerAddress != null ? cachedServerAddress : InetAddress.getByName(s);
                        StringBuilder b = new StringBuilder();
                        b.append("REGISTER sip:").append(s).append(" SIP/2.0\r\n");
                        b.append("Via: SIP/2.0/UDP ").append(lIp).append(":").append(lPort)
                                .append(";branch=z9hG4bK").append(token(12)).append(";rport\r\n");
                        b.append("Max-Forwards: 70\r\n");
                        b.append("From: <sip:").append(u).append("@").append(s).append(">;tag=").append(fTag).append("\r\n");
                        b.append("To: <sip:").append(u).append("@").append(s).append(">\r\n");
                        b.append("Call-ID: ").append(cId).append("\r\n");
                        b.append("CSeq: ").append(unregSeq).append(" REGISTER\r\n");
                        b.append("Contact: *\r\n");
                        b.append("Expires: 0\r\n");
                        b.append("User-Agent: Salam-SIP/Pro\r\n");
                        b.append("Content-Length: 0\r\n\r\n");
                        byte[] data = b.toString().getBytes("UTF-8");
                        oldSock.send(new DatagramPacket(data, data.length, addr, p));
                    } catch (Exception ignored) {
                    } finally {
                        try { oldSock.close(); } catch (Exception ignored2) {}
                    }
                }
            }, "SIP-UNREGISTER").start();
        } else if (oldSock != null) {
            try { oldSock.close(); } catch (Exception ignored) {}
        }

        status("Logged out");
    }

    public void handleIncoming(android.content.Intent intent) {
        // Compatibility handler
    }

    private void sipLoop() {
        byte[] buf = new byte[16384];
        int errorStreak = 0;

        while (running) {
            DatagramSocket sock = sipSocket;
            if (sock == null || sock.isClosed()) {
                if (!running) break;
                try { Thread.sleep(200L); } catch (InterruptedException ie) { break; }
                continue;
            }
            try {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                sock.receive(p);
                errorStreak = 0;
                if (p.getLength() <= 4) continue; // ignore CRLF NAT keepalive pongs
                String msg = new String(
                    p.getData(), p.getOffset(), p.getLength(), "UTF-8"
                );
                if (msg.trim().isEmpty()) continue;
                handleSip(msg);
            } catch (SocketException e) {
                if (!running) break;
                errorStreak++;
                Log.w(TAG, "SIP socket exception (" + errorStreak + "): " + safeMessage(e));
                // Backoff prevents 100% CPU freeze if Android OS revokes socket in background
                try {
                    Thread.sleep(Math.min(2000L, 200L * errorStreak));
                } catch (InterruptedException ie) {
                    break;
                }
            } catch (Exception e) {
                if (!running) break;
                errorStreak++;
                Log.w(TAG, "SIP receive error: " + safeMessage(e));
                try {
                    Thread.sleep(Math.min(1500L, 150L * errorStreak));
                } catch (InterruptedException ie) {
                    break;
                }
            }
        }
    }

    private void handleSip(String msg) {
        Log.d(TAG, "SIP RX:\n" + msg);

        if (msg.startsWith("INVITE ") || msg.startsWith("OPTIONS ") ||
            msg.startsWith("CANCEL ") || msg.startsWith("BYE ") ||
            msg.startsWith("ACK ") || msg.startsWith("MESSAGE ") ||
            msg.startsWith("NOTIFY ")) {
            handleIncomingRequest(msg);
            return;
        }

        // Check every SIP response for provider-embedded balance headers/body (X-Balance, X-Credit, etc.)
        extractAndEmitSipBalance(msg, false);

        int code = responseCode(msg);
        String cseqHeader = header(msg, "CSeq");
        String method = cseqHeader == null ? "" : cseqHeader.toUpperCase(Locale.US);
        String msgCallId = header(msg, "Call-ID");

        if (code == 401 || code == 407) {
            String challenge = header(msg, code == 407 ? "Proxy-Authenticate" : "WWW-Authenticate");
            if (challenge == null) {
                status("SIP " + code + ": authentication challenge missing");
                if (method.contains("MESSAGE") && msgCallId != null) {
                    PendingSipMessage pm = pendingMessages.remove(msgCallId);
                    if (pm != null && pm.callback != null) {
                        pm.callback.onResult(false, "SIP " + code + " auth missing");
                    }
                }
                return;
            }

            parseChallenge(challenge);

            try {
                if (method.contains("MESSAGE") && msgCallId != null) {
                    PendingSipMessage pm = pendingMessages.get(msgCallId);
                    if (pm != null) {
                        String auth = buildDigest("MESSAGE", pm.targetUri);
                        sendSipMessagePacket(
                                pm.targetUri,
                                pm.body,
                                msgCallId,
                                code == 407 ? "Proxy-Authorization" : "Authorization",
                                auth
                        );
                    }
                    return;
                }

                if (method.contains("BYE") && byePendingUri != null) {
                    String auth = buildDigest("BYE", byePendingUri);
                    sendByePacket(
                            byePendingUri,
                            byePendingFrom,
                            byePendingTo,
                            byePendingCallId,
                            byePendingCseq + 1,
                            code == 407 ? "Proxy-Authorization" : "Authorization",
                            auth
                    );
                    byePendingUri = null;
                    return;
                }

                if (method.contains("SUBSCRIBE")) {
                    if (msgCallId != null && !msgCallId.equals(subscribeAuthCallId) && username != null && server != null) {
                        subscribeAuthCallId = msgCallId;
                        String targetUri = "sip:" + username + "@" + server;
                        String auth = buildDigest("SUBSCRIBE", targetUri);
                        sendBalanceSubscribePacket(
                                msgCallId,
                                code == 407 ? "Proxy-Authorization" : "Authorization",
                                auth
                        );
                    }
                    return;
                }

                String auth = buildDigest(
                    method.indexOf("REGISTER") >= 0 ? "REGISTER" : "INVITE",
                    method.indexOf("REGISTER") >= 0 ? "sip:" + server : currentTarget
                );

                if (method.indexOf("REGISTER") >= 0) {
                    status("SIP " + code + ": sending authenticated REGISTER");
                    sendRegister(code == 407 ? "Proxy-Authorization" : "Authorization", auth);
                } else if (method.indexOf("INVITE") >= 0) {
                    if (outgoingDialing) {
                        sendAck(msg, false);
                        status("SIP " + code + ": sending authenticated INVITE");
                        sendInvite(code == 407 ? "Proxy-Authorization" : "Authorization", auth);
                    }
                }
            } catch (Exception e) {
                status("Authentication error: " + safeMessage(e));
            }
            return;
        }

        if (method.contains("SUBSCRIBE") || method.contains("OPTIONS")) {
            if (code >= 200 && code < 300) {
                extractAndEmitSipBalance(msg, true);
            }
            return;
        }

        if (method.contains("BYE") && code >= 200 && code < 300) {
            byePendingUri = null;
            return;
        }

        if (method.contains("MESSAGE") && msgCallId != null) {
            PendingSipMessage pm = pendingMessages.remove(msgCallId);
            if (pm != null && pm.callback != null) {
                if (code >= 200 && code < 300) {
                    pm.callback.onResult(true, "Sent via SIP");
                } else if (code >= 300) {
                    pm.callback.onResult(false, "SIP " + code + " " + reasonPhrase(code));
                }
            }
            return;
        }

        if (code == 100 || code == 180 || code == 183) {
            if (method.indexOf("REGISTER") >= 0) {
                status("Registration in progress (" + code + ")");
            } else if ((code == 180 || code == 183) && outgoingDialing) {
                String respTo = header(msg, "To");
                if (respTo != null && !respTo.isEmpty()) {
                    dialogTo = respTo;
                }
                String cUri = extractSipUri(header(msg, "Contact"));
                if (cUri != null) {
                    remoteContactUri = cUri;
                }
                if (code == 183) {
                    parseRemoteSdp(msg);
                }
                startRingback(code == 183);
                status("Ringing...");
                if (sipListener != null) {
                    try { sipListener.onCallState("Ringing"); } catch (Exception ignored) {}
                }
            }
            return;
        }

        if (code >= 300 && method.indexOf("REGISTER") >= 0) {
            registered = false;
            lastRegisterAckAtMs = System.currentTimeMillis();
            missedKeepAliveCount = 0;
            String regMsg = "Registration failed: SIP " + code + " " + reasonPhrase(code);
            status(regMsg);
            final SipListener sl = sipListener;
            if (sl != null) {
                try { sl.onRegistration(code, reasonPhrase(code)); } catch (Exception ignored) {}
            }
            return;
        }

        if (code >= 300 && method.indexOf("INVITE") >= 0) {
            sendAck(msg, false);
            boolean wasDialing = outgoingDialing;
            outgoingDialing = false;
            outgoingDialStartedAtMs = 0L;
            inCall = false;
            stopAudio();
            IPDialBackgroundService.stopCallForeground(context);
            if (wasDialing) {
                status("Call failed: SIP " + code + " " + reasonPhrase(code));
                if (sipListener != null) {
                    try { sipListener.onCallState("Call failed: " + reasonPhrase(code)); } catch (Exception ignored) {}
                }
            }
            return;
        }

        if (code >= 200 && code < 300 && method.indexOf("REGISTER") >= 0) {
            registered = true;
            lastRegisterAckAtMs = System.currentTimeMillis();
            lastNatKeepAliveAtMs = lastRegisterAckAtMs;
            missedKeepAliveCount = 0;
            status("REGISTERED");
            if (lastSipBalance.isEmpty()) {
                requestSipBalanceProbe();
            }
            final SipListener sl = sipListener;
            if (sl != null) {
                try { sl.onRegistration(code, "Registered"); } catch (Exception ignored) {}
            }
            return;
        }

        if (code >= 200 && code < 300 && method.indexOf("INVITE") >= 0) {
            extractRecordRoutes(msg, true);
            if (!outgoingDialing && !inCall) {
                // Already cancelled before 200 OK arrived — immediately ACK + BYE to terminate cleanly
                sendAck(msg);
                String ackTarget = extractSipUri(header(msg, "Contact"));
                if (ackTarget == null) ackTarget = currentTarget != null ? currentTarget : ("sip:" + server);
                String fromHdr = "<sip:" + username + "@" + server + ">;tag=" + fromTag;
                String toHdr = header(msg, "To");
                if (toHdr == null) toHdr = "<" + ackTarget + ">";
                int byeSeq = ++cseq;
                byePendingUri = ackTarget;
                byePendingFrom = fromHdr;
                byePendingTo = toHdr;
                byePendingCallId = callId;
                byePendingCseq = byeSeq;
                try {
                    sendByePacket(ackTarget, fromHdr, toHdr, callId, byeSeq, null, null);
                } catch (Exception ignored) {}
                return;
            }
            outgoingDialing = false;
            dialCancelled = false;
            incomingDialogActive = false;
            String responseTo = header(msg, "To");
            if (responseTo != null && responseTo.length() > 0) {
                dialogTo = responseTo;
            }
            String contactUri = extractSipUri(header(msg, "Contact"));
            if (contactUri != null) {
                remoteContactUri = contactUri;
            }
            parseRemoteSdp(msg);
            sendAck(msg);
            inCall = true;
            status("CALL CONNECTED");
            if (sipListener != null) {
                try { sipListener.onCallState("Connected"); } catch (Exception ignored) {}
            }
            startAudio();
        }
    }

    private void handleIncomingRequest(String msg) {
        try {
            if (msg.startsWith("OPTIONS ")) {
                String via = viaHeadersBlock(msg);
                String from = header(msg, "From");
                String to = header(msg, "To");
                String callIdHeader = header(msg, "Call-ID");
                String cseqHeader = header(msg, "CSeq");

                StringBuilder b = new StringBuilder();
                b.append("SIP/2.0 200 OK\r\n");
                b.append("Via: ").append(via).append("\r\n");
                b.append("From: ").append(from).append("\r\n");
                b.append("To: ").append(to).append(";tag=").append(token(10)).append("\r\n");
                b.append("Call-ID: ").append(callIdHeader).append("\r\n");
                b.append("CSeq: ").append(cseqHeader).append("\r\n");
                b.append("User-Agent: Salam-SIP/Pro\r\n");
                b.append("Content-Length: 0\r\n\r\n");
                sendSip(b.toString());
                return;
            }

            if (msg.startsWith("INVITE ")) {
                incomingCallMsg = msg;
                incomingVia = viaHeadersBlock(msg);
                incomingFrom = header(msg, "From");
                incomingTo = header(msg, "To");
                incomingCallId = header(msg, "Call-ID");
                incomingCSeq = header(msg, "CSeq");
                incomingToTag = token(10);
                callId = incomingCallId;
                extractRecordRoutes(msg, false);

                incomingCallerNumber = extractIncomingCallerNumber(msg);

                StringBuilder b = new StringBuilder();
                b.append("SIP/2.0 180 Ringing\r\n");
                b.append("Via: ").append(incomingVia).append("\r\n");
                b.append("From: ").append(incomingFrom).append("\r\n");
                b.append("To: ").append(incomingTo).append(";tag=").append(incomingToTag).append("\r\n");
                b.append("Call-ID: ").append(incomingCallId).append("\r\n");
                b.append("CSeq: ").append(incomingCSeq).append("\r\n");
                b.append("User-Agent: Salam-SIP/Pro\r\n");
                b.append("Content-Length: 0\r\n\r\n");
                sendSip(b.toString());

                isIncomingCallRing = true;
                String callerName = IPDialContactReader.lookupContactName(context, incomingCallerNumber);
                if (callerName.isEmpty()) {
                    callerName = extractIncomingDisplayName(msg, incomingCallerNumber);
                }
                incomingCallerDisplayName = callerName;
                IPDialCallNotificationManager.showIncomingCallNotification(context, incomingCallerNumber, callerName);
                status("Incoming call from: " + (!callerName.isEmpty() ? callerName : incomingCallerNumber));

                if (sipListener != null) {
                    try {
                        sipListener.onIncomingCall(incomingCallerNumber);
                    } catch (Exception ignored) {}
                }
                return;
            }

            if (msg.startsWith("CANCEL ")) {
                String via = viaHeadersBlock(msg);
                String from = header(msg, "From");
                String to = header(msg, "To");
                String callIdHeader = header(msg, "Call-ID");
                String cseqHeader = header(msg, "CSeq");

                StringBuilder b = new StringBuilder();
                b.append("SIP/2.0 200 OK\r\n");
                b.append("Via: ").append(via).append("\r\n");
                b.append("From: ").append(from).append("\r\n");
                b.append("To: ").append(to).append("\r\n");
                b.append("Call-ID: ").append(callIdHeader).append("\r\n");
                b.append("CSeq: ").append(cseqHeader).append("\r\n");
                b.append("Content-Length: 0\r\n\r\n");
                sendSip(b.toString());

                if (incomingVia != null) {
                    StringBuilder b2 = new StringBuilder();
                    b2.append("SIP/2.0 487 Request Terminated\r\n");
                    b2.append("Via: ").append(incomingVia).append("\r\n");
                    b2.append("From: ").append(incomingFrom).append("\r\n");
                    b2.append("To: ").append(incomingTo).append(";tag=").append(incomingToTag).append("\r\n");
                    b2.append("Call-ID: ").append(incomingCallId).append("\r\n");
                    b2.append("CSeq: ").append(incomingCSeq).append("\r\n");
                    b2.append("Content-Length: 0\r\n\r\n");
                    sendSip(b2.toString());
                }

                IPDialCallNotificationManager.cancelIncomingCallNotification(context);
                if (isIncomingCallRing && !IPDialContactReader.isPlaceholderUnknown(incomingCallerNumber)) {
                    String missedName = IPDialContactReader.lookupContactName(context, incomingCallerNumber);
                    if (missedName.isEmpty()) {
                        missedName = IPDialContactReader.sanitizeName(incomingCallerDisplayName);
                    }
                    IPDialCallNotificationManager.showMissedCallNotification(context, missedName, incomingCallerNumber, "SIP");
                    if (sipListener == null) {
                        IPDialFeatureStore.addCallHistory(context, "SIP", "Missed", incomingCallerNumber, missedName, 0L, false);
                        IPDialTelegramReporter.reportCall(context, missedName, incomingCallerNumber, "SIP", "Missed", 0L, true);
                    }
                }
                isIncomingCallRing = false;
                inCall = false;
                stopAudio();
                IPDialBackgroundService.stopCallForeground(context);
                status("Call ended");
                if (sipListener != null) {
                    try { sipListener.onCallState("Call ended"); } catch (Exception ignored) {}
                }
                return;
            }

            if (msg.startsWith("BYE ")) {
                String via = viaHeadersBlock(msg);
                String from = header(msg, "From");
                String to = header(msg, "To");
                String callIdHeader = header(msg, "Call-ID");
                String cseqHeader = header(msg, "CSeq");

                StringBuilder b = new StringBuilder();
                b.append("SIP/2.0 200 OK\r\n");
                b.append("Via: ").append(via).append("\r\n");
                b.append("From: ").append(from).append("\r\n");
                b.append("To: ").append(to).append("\r\n");
                b.append("Call-ID: ").append(callIdHeader).append("\r\n");
                b.append("CSeq: ").append(cseqHeader).append("\r\n");
                b.append("Content-Length: 0\r\n\r\n");
                sendSip(b.toString());

                IPDialCallNotificationManager.cancelIncomingCallNotification(context);
                isIncomingCallRing = false;
                inCall = false;
                stopAudio();
                IPDialBackgroundService.stopCallForeground(context);
                status("Call ended");
                if (sipListener != null) {
                    try { sipListener.onCallState("Call ended"); } catch (Exception ignored) {}
                }
                return;
            }

            if (msg.startsWith("NOTIFY ")) {
                String via = viaHeadersBlock(msg);
                String from = header(msg, "From");
                String to = header(msg, "To");
                String callIdHeader = header(msg, "Call-ID");
                String cseqHeader = header(msg, "CSeq");

                StringBuilder b = new StringBuilder();
                b.append("SIP/2.0 200 OK\r\n");
                b.append("Via: ").append(via).append("\r\n");
                b.append("From: ").append(from).append("\r\n");
                b.append("To: ").append(to).append(to != null && to.contains("tag=") ? "" : ";tag=" + token(10)).append("\r\n");
                b.append("Call-ID: ").append(callIdHeader).append("\r\n");
                b.append("CSeq: ").append(cseqHeader).append("\r\n");
                b.append("User-Agent: Salam-SIP/Pro\r\n");
                b.append("Content-Length: 0\r\n\r\n");
                sendSip(b.toString());

                extractAndEmitSipBalance(msg, true);
                return;
            }

            if (msg.startsWith("MESSAGE ")) {
                String via = viaHeadersBlock(msg);
                String from = header(msg, "From");
                String to = header(msg, "To");
                String callIdHeader = header(msg, "Call-ID");
                String cseqHeader = header(msg, "CSeq");

                StringBuilder b = new StringBuilder();
                b.append("SIP/2.0 200 OK\r\n");
                b.append("Via: ").append(via).append("\r\n");
                b.append("From: ").append(from).append("\r\n");
                b.append("To: ").append(to).append(to != null && to.contains("tag=") ? "" : ";tag=" + token(10)).append("\r\n");
                b.append("Call-ID: ").append(callIdHeader).append("\r\n");
                b.append("CSeq: ").append(cseqHeader).append("\r\n");
                b.append("User-Agent: Salam-SIP/Pro\r\n");
                b.append("Content-Length: 0\r\n\r\n");
                sendSip(b.toString());

                extractAndEmitSipBalance(msg, true);

                String sender = extractCallerNumber(from);
                int bodyIdx = msg.indexOf("\r\n\r\n");
                String body = bodyIdx >= 0 ? msg.substring(bodyIdx + 4).trim() : "";
                if (!body.isEmpty()) {
                    String senderName = IPDialContactReader.lookupContactName(context, sender);
                    IPDialFeatureStore.addChatMessage(
                            context,
                            "in_" + System.currentTimeMillis(),
                            sender,
                            senderName,
                            IPDialFeatureStore.CHANNEL_SIP,
                            "SIP",
                            "Incoming",
                            body,
                            "Received"
                    );
                    IPDialCallNotificationManager.showIncomingMessageNotification(context, senderName, sender, body);
                    if (sipListener != null) {
                        try { sipListener.onIncomingMessage(sender, body); } catch (Exception ignored) {}
                    }
                }
                return;
            }

            if (msg.startsWith("ACK ")) {
                if (isIncomingCallRing) {
                    isIncomingCallRing = false;
                    inCall = true;
                    startAudio();
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "handleIncomingRequest error", e);
        }
    }

    private void extractAndEmitSipBalance(String msg, boolean checkBody) {
        if (msg == null || msg.isEmpty()) return;
        try {
            String cur = "";
            String[] curHeaders = new String[]{
                    "X-Balance-Currency", "X-Currency", "Currency", "X-Unit", "X-Account-Currency"
            };
            for (String ch : curHeaders) {
                String v = header(msg, ch);
                if (v != null && !v.trim().isEmpty()) {
                    cur = v.trim();
                    break;
                }
            }

            String[] balHeaders = new String[]{
                    "X-Balance", "X-User-Balance", "X-Account-Balance", "X-Remaining-Balance",
                    "X-Available-Balance", "X-Call-Balance", "X-Credit", "P-Balance",
                    "Balance", "User-Balance", "Account-Balance", "Credit"
            };
            for (String bh : balHeaders) {
                String raw = header(msg, bh);
                if (raw != null && !raw.trim().isEmpty()) {
                    String[] pair = splitNumericAndCurrency(raw, cur);
                    if (pair != null && !pair[0].isEmpty()) {
                        notifyBalance(pair[0], pair[1]);
                        return;
                    }
                }
            }

            // Check Contact / Call-Info / P-Charge-Info params e.g. balance=125.50
            String[] paramHdrs = new String[]{header(msg, "Contact"), header(msg, "Call-Info"), header(msg, "P-Charge-Info")};
            for (String ph : paramHdrs) {
                if (ph == null || ph.isEmpty()) continue;
                Matcher pm = Pattern.compile("(?i)\\b(?:balance|credit|bal|amount)\\s*[=:]\\s*\"?(-?\\d+(?:\\.\\d+)?(?:\\s*[A-Za-z$৳€£₹]{1,5})?)\"?").matcher(ph);
                if (pm.find()) {
                    String[] pair = splitNumericAndCurrency(pm.group(1), cur);
                    if (pair != null && !pair[0].isEmpty()) {
                        notifyBalance(pair[0], pair[1]);
                        return;
                    }
                }
            }

            if (checkBody) {
                int bodyIdx = msg.indexOf("\r\n\r\n");
                String body = bodyIdx >= 0 ? msg.substring(bodyIdx + 4).trim() : "";
                if (!body.isEmpty() && body.length() < 800) {
                    String[] bodyPair = parseBodyForSipBalance(body, cur);
                    if (bodyPair != null && !bodyPair[0].isEmpty()) {
                        notifyBalance(bodyPair[0], bodyPair[1]);
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private String[] parseBodyForSipBalance(String body, String fallbackCurrency) {
        if (body == null || body.trim().isEmpty()) return null;
        String trimmed = body.trim();
        // JSON format
        if (trimmed.startsWith("{")) {
            try {
                org.json.JSONObject jo = new org.json.JSONObject(trimmed);
                String[] keys = new String[]{"balance", "credit", "amount", "user_balance", "account_balance", "remaining_credit", "bal"};
                String cur = fallbackCurrency;
                for (String ck : new String[]{"currency", "unit", "currency_code", "symbol"}) {
                    String cv = jo.optString(ck, "").trim();
                    if (!cv.isEmpty()) { cur = cv; break; }
                }
                for (String k : keys) {
                    if (jo.has(k) && !jo.isNull(k)) {
                        String v = jo.optString(k, "").trim();
                        String[] pair = splitNumericAndCurrency(v, cur);
                        if (pair != null) return pair;
                    }
                }
            } catch (Exception ignored) {}
        }
        // XML tag <balance>12.50</balance>
        Matcher xmlM = Pattern.compile("(?is)<(?:balance|credit|amount|user_balance|account_balance|bal)[^>]*>\\s*([^<]{1,40})\\s*</").matcher(trimmed);
        if (xmlM.find()) {
            String[] pair = splitNumericAndCurrency(xmlM.group(1), fallbackCurrency);
            if (pair != null) return pair;
        }
        // Text phrases: "Your balance is 125.50 BDT", "Balance: $5.00", "Credit=45.0"
        Matcher txtM = Pattern.compile("(?i)(?:current\\s+balance|account\\s+balance|your\\s+balance(?:\\s+is)?|remaining\\s+balance|balance|credit|talktime|bal)\\s*(?:is|[:=\\-])\\s*([$৳€£₹]?\\s*-?\\d+(?:,\\d{3})*(?:\\.\\d+)?\\s*(?:BDT|TK|TAKA|USD|EUR|GBP|INR|AED|SAR|QAR|OMR|MYR|SGD|AUD|CAD|PKR|NPR|\\$|৳)?)").matcher(trimmed);
        if (txtM.find()) {
            return splitNumericAndCurrency(txtM.group(1), fallbackCurrency);
        }
        return null;
    }

    private String[] splitNumericAndCurrency(String raw, String fallbackCurrency) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.isEmpty()) return null;
        Matcher numM = Pattern.compile("(-?\\d+(?:,\\d{3})*(?:\\.\\d+)?)").matcher(s);
        if (!numM.find()) return null;
        String num = numM.group(1).replace(",", "");
        String cur = fallbackCurrency == null ? "" : fallbackCurrency.trim();
        String rem = (s.substring(0, numM.start()) + " " + s.substring(numM.end())).trim();
        Matcher curM = Pattern.compile("(BDT|TK|TAKA|USD|EUR|GBP|INR|AED|SAR|QAR|OMR|MYR|SGD|AUD|CAD|PKR|NPR|\\$|৳|€|£|₹)", Pattern.CASE_INSENSITIVE).matcher(rem);
        if (curM.find()) {
            cur = curM.group(1).toUpperCase(Locale.US);
        }
        return new String[]{num, cur};
    }

    private String extractIncomingCallerNumber(String msg) {
        String[] headers = new String[]{
                header(msg, "P-Asserted-Identity"),
                header(msg, "Remote-Party-ID"),
                header(msg, "From"),
                header(msg, "Contact")
        };
        for (String hdr : headers) {
            String candidate = extractCallerNumber(hdr);
            if (!IPDialContactReader.isPlaceholderUnknown(candidate)) {
                return candidate;
            }
        }
        return "Unknown";
    }

    private String extractIncomingDisplayName(String msg, String resolvedNumber) {
        String[] headers = new String[]{
                header(msg, "From"),
                header(msg, "P-Asserted-Identity"),
                header(msg, "Remote-Party-ID")
        };
        for (String hdr : headers) {
            if (hdr == null) continue;
            int lt = hdr.indexOf('<');
            if (lt > 0) {
                String raw = hdr.substring(0, lt).trim();
                if (raw.startsWith("\"") && raw.endsWith("\"") && raw.length() >= 2) {
                    raw = raw.substring(1, raw.length() - 1).trim();
                }
                String clean = IPDialContactReader.sanitizeName(raw);
                if (!clean.isEmpty() && !clean.equalsIgnoreCase(resolvedNumber)) {
                    return clean;
                }
            }
        }
        return "";
    }

    private String extractCallerNumber(String fromHeader) {
        if (fromHeader == null) return "";
        try {
            Matcher m = Pattern.compile("(?i)sips?:([^@>;\\s]+)").matcher(fromHeader);
            if (m.find()) {
                String user = m.group(1) == null ? "" : m.group(1).trim();
                int semi = user.indexOf(';');
                if (semi > 0) user = user.substring(0, semi).trim();
                if (!IPDialContactReader.isPlaceholderUnknown(user)) return user;
            }
            Matcher tm = Pattern.compile("(?i)tel:([^>;\\s]+)").matcher(fromHeader);
            if (tm.find()) {
                String tel = tm.group(1) == null ? "" : tm.group(1).trim();
                int semi = tel.indexOf(';');
                if (semi > 0) tel = tel.substring(0, semi).trim();
                if (!IPDialContactReader.isPlaceholderUnknown(tel)) return tel;
            }
        } catch (Exception ignored) {}
        return "";
    }

    private void parseChallenge(String challenge) {
        String prevNonce = nonce;
        realm = param(challenge, "realm");
        nonce = param(challenge, "nonce");
        opaque = param(challenge, "opaque");
        String requestedQop = param(challenge, "qop");
        qop = requestedQop;

        if (qop != null && qop.indexOf(",") >= 0) {
            if (qop.toLowerCase(Locale.US).indexOf("auth") >= 0) qop = "auth";
            else qop = qop.split(",")[0].trim();
        }

        cnonce = token(16);
        if (nonce == null || !nonce.equals(prevNonce)) {
            nonceCount = 1;
        } else {
            nonceCount++;
        }
    }

    private String buildDigest(String method, String uri) throws Exception {
        if (realm == null || nonce == null) throw new Exception("Incomplete SIP digest challenge");

        String ha1 = md5(username + ":" + realm + ":" + password);
        String ha2 = md5(method + ":" + uri);

        String response;
        StringBuilder a = new StringBuilder();

        a.append("Digest username=\"").append(username).append("\"");
        a.append(", realm=\"").append(realm).append("\"");
        a.append(", nonce=\"").append(nonce).append("\"");
        a.append(", uri=\"").append(uri).append("\"");

        if (qop != null && qop.trim().length() > 0) {
            String nc = String.format(Locale.US, "%08x", nonceCount);
            response = md5(ha1 + ":" + nonce + ":" + nc + ":" + cnonce + ":" + qop + ":" + ha2);
            a.append(", qop=").append(qop);
            a.append(", nc=").append(nc);
            a.append(", cnonce=\"").append(cnonce).append("\"");
        } else {
            response = md5(ha1 + ":" + nonce + ":" + ha2);
        }

        a.append(", response=\"").append(response).append("\"");
        if (opaque != null) a.append(", opaque=\"").append(opaque).append("\"");

        return a.toString();
    }

    private String extractSipUri(String headerVal) {
        if (headerVal == null) return null;
        try {
            Matcher m = Pattern.compile("<(sips?:[^>]+)>", Pattern.CASE_INSENSITIVE).matcher(headerVal);
            if (m.find()) return m.group(1).trim();
            Matcher m2 = Pattern.compile("(sips?:[^\\s;>]+)", Pattern.CASE_INSENSITIVE).matcher(headerVal);
            if (m2.find()) return m2.group(1).trim();
        } catch (Exception ignored) {}
        return null;
    }

    private void extractRecordRoutes(String msg, boolean reverse) {
        routeSet.clear();
        if (msg == null) return;
        try {
            java.util.List<String> parsed = new java.util.ArrayList<>();
            Matcher lineM = Pattern.compile("(?im)^Record-Route\\s*:\\s*(.+)$").matcher(msg);
            while (lineM.find()) {
                String lineVal = lineM.group(1);
                if (lineVal == null) continue;
                Matcher entryM = Pattern.compile("<[^>]+>").matcher(lineVal);
                boolean matchedBracket = false;
                while (entryM.find()) {
                    matchedBracket = true;
                    parsed.add(entryM.group(0).trim());
                }
                if (!matchedBracket) {
                    for (String part : lineVal.split(",")) {
                        String trimmed = part.trim();
                        if (!trimmed.isEmpty()) parsed.add("<" + trimmed + ">");
                    }
                }
            }
            if (reverse) {
                java.util.Collections.reverse(parsed);
            }
            routeSet.addAll(parsed);
        } catch (Exception ignored) {}
    }

    private void sendAck(String response) {
        sendAck(response, true);
    }

    private void sendAck(String response, boolean is2xx) {
        try {
            String uri;
            String branch;
            if (is2xx) {
                uri = extractSipUri(header(response, "Contact"));
                if (uri == null) uri = currentTarget != null ? currentTarget : ("sip:" + server);
                branch = "z9hG4bK" + token(10);
            } else {
                uri = currentTarget != null ? currentTarget : ("sip:" + server);
                branch = inviteBranch != null ? inviteBranch : ("z9hG4bK" + token(10));
            }

            String to = header(response, "To");
            if (to == null) to = "<" + uri + ">";

            StringBuilder b = new StringBuilder();
            b.append("ACK ").append(uri).append(" SIP/2.0\r\n");
            b.append("Via: SIP/2.0/UDP ").append(localIp).append(":").append(localSipPort)
                    .append(";branch=").append(branch).append(";rport\r\n");
            b.append("Max-Forwards: 70\r\n");
            if (is2xx) {
                for (String route : routeSet) {
                    b.append("Route: ").append(route).append("\r\n");
                }
            }
            b.append("From: <sip:").append(username).append("@").append(server).append(">;tag=").append(fromTag).append("\r\n");
            b.append("To: ").append(to).append("\r\n");
            b.append("Call-ID: ").append(callId).append("\r\n");
            b.append("CSeq: ").append(inviteCseq).append(" ACK\r\n");
            b.append("Content-Length: 0\r\n\r\n");

            sendSip(b.toString());
        } catch (Exception e) {
            Log.e(TAG, "ACK", e);
        }
    }

    private void parseRemoteSdp(String msg) {
        remoteHasTelephoneEvent = false;
        remoteTelephoneEventPt = 101;
        negotiatedPayloadType = SipHdAudioEngine.PT_PCMU;
        try {
            int idx = msg.indexOf("\r\n\r\n");
            if (idx < 0) return;

            String sdp = msg.substring(idx + 4);

            Matcher c = Pattern.compile("(?m)^c=IN IP[46] ([^\\r\\n]+)").matcher(sdp);
            if (c.find()) {
                String rawIp = c.group(1).trim();
                int slash = rawIp.indexOf('/');
                remoteRtpIp = slash > 0 ? rawIp.substring(0, slash).trim() : rawIp;
            }

            Matcher m = Pattern.compile("(?m)^m=audio (\\d+)\\s+\\S+\\s+([^\\r\\n]+)").matcher(sdp);
            if (m.find()) {
                remoteRtpPort = Integer.parseInt(m.group(1));
                String[] pts = m.group(2).trim().split("\\s+");
                boolean preferPcma = shouldPreferPcmaForBd();
                boolean hasPcma = false;
                boolean hasPcmu = false;
                int firstSupported = -1;
                for (String ptStr : pts) {
                    try {
                        int pt = Integer.parseInt(ptStr.trim());
                        if (pt == SipHdAudioEngine.PT_PCMA) {
                            hasPcma = true;
                            if (firstSupported < 0) firstSupported = pt;
                        } else if (pt == SipHdAudioEngine.PT_PCMU) {
                            hasPcmu = true;
                            if (firstSupported < 0) firstSupported = pt;
                        }
                    } catch (NumberFormatException ignored) {}
                }
                if (preferPcma && hasPcma) {
                    negotiatedPayloadType = SipHdAudioEngine.PT_PCMA;
                } else if (firstSupported >= 0) {
                    negotiatedPayloadType = firstSupported;
                } else if (hasPcmu) {
                    negotiatedPayloadType = SipHdAudioEngine.PT_PCMU;
                }
            } else {
                Matcher mPort = Pattern.compile("(?m)^m=audio (\\d+)").matcher(sdp);
                if (mPort.find()) remoteRtpPort = Integer.parseInt(mPort.group(1));
            }

            activeRxPayloadType = negotiatedPayloadType;
            activeCodecLabel = (negotiatedPayloadType == SipHdAudioEngine.PT_PCMA) ? "HD PCMA" : "HD PCMU";

            Matcher dt = Pattern.compile("(?im)^a=rtpmap:(\\d+)\\s+telephone-event").matcher(sdp);
            if (dt.find()) {
                remoteTelephoneEventPt = Integer.parseInt(dt.group(1));
                remoteHasTelephoneEvent = true;
            }

            Log.d(TAG, "Remote RTP: " + remoteRtpIp + ":" + remoteRtpPort
                    + " codecPT=" + negotiatedPayloadType + " (" + activeCodecLabel + ")"
                    + " telephone-event=" + remoteHasTelephoneEvent + "(" + remoteTelephoneEventPt + ")");
        } catch (Exception e) {
            Log.e(TAG, "SDP parse", e);
        }
    }

    private boolean shouldPreferPcmaForBd() {
        try {
            String mode = IPDialToolsStore.getVoiceQualityMode(context);
            if (SipHdAudioEngine.MODE_BD_CARRIER.equals(mode)) return true;
            return SipHdAudioEngine.isBangladeshiSimActive(context);
        } catch (Exception ignored) {
            return false;
        }
    }

    /**
     * Called when Android switches between WiFi and Mobile Data mid-call.
     * Adapts jitter buffer target immediately and sends NAT hole-punch packets without dropping voice.
     */
    public void onNetworkChangedDuringCall() {
        try {
            localIp = discoverLocalIp();
            boolean cellular = SipHdAudioEngine.isCellularActive(context);
            boolean bdCarrier = SipHdAudioEngine.isBangladeshiSimActive(context);
            String mode = IPDialToolsStore.getVoiceQualityMode(context);
            SipHdAudioEngine.AdaptiveJitterBuffer jb = activeJitterBuffer;
            if (jb != null) {
                jb.updateNetworkHint(mode, cellular, bdCarrier);
            }
            DatagramSocket sock = rtpSocket;
            InetAddress targetAddr = latchedRemoteRtpAddr;
            int targetPort = latchedRemoteRtpPort;
            if (targetAddr == null && remoteRtpIp != null && remoteRtpPort > 0) {
                targetAddr = InetAddress.getByName(remoteRtpIp);
                targetPort = remoteRtpPort;
            }
            if (inCall && sock != null && !sock.isClosed() && targetAddr != null && targetPort > 0) {
                byte sil = SipHdAudioEngine.silenceByteForPt(negotiatedPayloadType);
                byte[] punch = new byte[172];
                punch[0] = (byte) 0x80;
                punch[1] = (byte) (negotiatedPayloadType & 0x7F);
                java.util.Arrays.fill(punch, 12, punch.length, sil);
                for (int i = 0; i < 3; i++) {
                    try {
                        sock.send(new DatagramPacket(punch, punch.length, targetAddr, targetPort));
                    } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}
    }

    public void refreshVoiceQualityMode() {
        SipHdAudioEngine.AdaptiveJitterBuffer jb = activeJitterBuffer;
        if (jb != null) {
            jb.updateNetworkHint(
                    IPDialToolsStore.getVoiceQualityMode(context),
                    SipHdAudioEngine.isCellularActive(context),
                    SipHdAudioEngine.isBangladeshiSimActive(context)
            );
        }
    }

    private void attachHardwareVoiceEffects(int audioSessionId) {
        releaseHardwareVoiceEffects();
        if (audioSessionId <= 0) return;
        try {
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(audioSessionId);
                if (echoCanceler != null) echoCanceler.setEnabled(true);
            }
        } catch (Exception ignored) {}
        try {
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(audioSessionId);
                if (noiseSuppressor != null) noiseSuppressor.setEnabled(noiseCancellationEnabled);
            }
        } catch (Exception ignored) {}
        try {
            if (AutomaticGainControl.isAvailable()) {
                autoGainControl = AutomaticGainControl.create(audioSessionId);
                if (autoGainControl != null) autoGainControl.setEnabled(true);
            }
        } catch (Exception ignored) {}
    }

    private void releaseHardwareVoiceEffects() {
        try {
            if (echoCanceler != null) { echoCanceler.release(); echoCanceler = null; }
        } catch (Exception ignored) {}
        try {
            if (noiseSuppressor != null) { noiseSuppressor.release(); noiseSuppressor = null; }
        } catch (Exception ignored) {}
        try {
            if (autoGainControl != null) { autoGainControl.release(); autoGainControl = null; }
        } catch (Exception ignored) {}
    }

    private void requestCallAudioFocus() {
        try {
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                AudioAttributes attrs = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build();
                audioFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                        .setAudioAttributes(attrs)
                        .setAcceptsDelayedFocusGain(false)
                        .setWillPauseWhenDucked(false)
                        .build();
                am.requestAudioFocus(audioFocusRequest);
            } else {
                @SuppressWarnings("deprecation")
                int ignored = am.requestAudioFocus(null, AudioManager.STREAM_VOICE_CALL,
                        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE);
            }
        } catch (Exception ignored) {}
    }

    private void abandonCallAudioFocus() {
        try {
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
                am.abandonAudioFocusRequest(audioFocusRequest);
                audioFocusRequest = null;
            } else {
                @SuppressWarnings("deprecation")
                int ignored = am.abandonAudioFocus(null);
            }
        } catch (Exception ignored) {}
    }

    private void startAudio() {
        if (remoteRtpIp == null || remoteRtpPort <= 0) {
            status("Call connected, but remote RTP address was not provided");
            return;
        }

        stopAudio();
        acquireCallWakeLocks();
        requestCallAudioFocus();
        IPDialBackgroundService.startCallForeground(context);

        try {
            rtpSocket = new DatagramSocket(null);
            rtpSocket.setReuseAddress(true);
            rtpSocket.bind(new java.net.InetSocketAddress(localRtpPort));
            rtpSocket.setSoTimeout(250);
            try { rtpSocket.setTrafficClass(0xB8); } catch (Exception ignored) {} // DSCP EF (Expedited Forwarding VoIP)
            try { rtpSocket.setReceiveBufferSize(65536); } catch (Exception ignored) {}
            try { rtpSocket.setSendBufferSize(65536); } catch (Exception ignored) {}

            // Keep capture at 16 kHz (or 8 kHz fallback) for universal hardware AEC/NS/AGC DSP,
            // while preferring 48 kHz / 32 kHz / 16 kHz output playback for ultra-crisp HD harmonic clarity.
            int hwRate = 16000;
            int minRec = AudioRecord.getMinBufferSize(
                    hwRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            if (minRec <= 0) {
                hwRate = 8000;
                minRec = AudioRecord.getMinBufferSize(
                        hwRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            }

            int playRateCandidate = 8000;
            int minPlay = 0;
            int[] preferredPlayRates = new int[]{48000, 32000, 16000, 8000};
            for (int r : preferredPlayRates) {
                int sz = AudioTrack.getMinBufferSize(
                        r, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
                if (sz > 0) {
                    playRateCandidate = r;
                    minPlay = sz;
                    break;
                }
            }

            if (minRec <= 0 || minPlay <= 0) {
                status("Audio device initialization failed");
                return;
            }

            final int sampleRateHw = hwRate;
            final boolean is16kHw = (sampleRateHw == 16000);
            final int playSampleRate = playRateCandidate;
            final int playUpsampleRatio = Math.max(1, playSampleRate / 8000);
            final int recBufBytes = Math.max(minRec * 3, is16kHw ? 6400 : 3200);
            final int playBufBytes = Math.max(minPlay * 3, 640 * playUpsampleRatio);

            recorder = new AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRateHw,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                recBufBytes
            );
            if (recorder.getState() != AudioRecord.STATE_INITIALIZED) {
                try { recorder.release(); } catch (Exception ignored) {}
                recorder = new AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        sampleRateHw,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        recBufBytes
                );
            }
            attachHardwareVoiceEffects(recorder.getAudioSessionId());

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                player = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build())
                    .setAudioFormat(new AudioFormat.Builder()
                        .setSampleRate(playSampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build())
                    .setBufferSizeInBytes(playBufBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                    .build();
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                player = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build())
                    .setAudioFormat(new AudioFormat.Builder()
                        .setSampleRate(playSampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build())
                    .setBufferSizeInBytes(playBufBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            } else {
                @SuppressWarnings("deprecation")
                AudioTrack legacyTrack = new AudioTrack(
                    AudioManager.STREAM_VOICE_CALL,
                    playSampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    playBufBytes,
                    AudioTrack.MODE_STREAM
                );
                player = legacyTrack;
            }

            try {
                AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
                if (am != null) {
                    am.setMode(AudioManager.MODE_IN_COMMUNICATION);
                    am.setMicrophoneMute(false);
                }
            } catch (Exception ignored) {}

            IPDialCore.applyCallAudioRoute(context,
                    speaker ? IPDialCore.AUDIO_ROUTE_SPEAKER
                            : (IPDialCore.isBluetoothHeadsetConnected(context)
                                ? IPDialCore.AUDIO_ROUTE_BLUETOOTH
                                : IPDialCore.AUDIO_ROUTE_EARPIECE));

            recorder.startRecording();
            player.play();

            final InetAddress initialRemote = InetAddress.getByName(remoteRtpIp);
            final int initialRport = remoteRtpPort;
            latchedRemoteRtpAddr = initialRemote;
            latchedRemoteRtpPort = initialRport;

            final int txSsrc = 0x10000000 | random.nextInt(0x6FFFFFFF);
            final boolean startCellular = SipHdAudioEngine.isCellularActive(context);
            final boolean startBdCarrier = SipHdAudioEngine.isBangladeshiSimActive(context);
            final String qMode = IPDialToolsStore.getVoiceQualityMode(context);
            final SipHdAudioEngine.AdaptiveJitterBuffer jitterBuffer =
                    new SipHdAudioEngine.AdaptiveJitterBuffer(160, 8000, qMode, startCellular, startBdCarrier);
            activeJitterBuffer = jitterBuffer;

            // Immediate 2-packet NAT hole punch so carrier symmetric RTP returns audio right away
            try {
                byte sil = SipHdAudioEngine.silenceByteForPt(negotiatedPayloadType);
                byte[] natPunch = new byte[172];
                natPunch[0] = (byte) 0x80;
                natPunch[1] = (byte) ((negotiatedPayloadType & 0x7F) | 0x80);
                natPunch[8] = (byte) ((txSsrc >> 24) & 0xFF);
                natPunch[9] = (byte) ((txSsrc >> 16) & 0xFF);
                natPunch[10] = (byte) ((txSsrc >> 8) & 0xFF);
                natPunch[11] = (byte) (txSsrc & 0xFF);
                java.util.Arrays.fill(natPunch, 12, natPunch.length, sil);
                rtpSocket.send(new DatagramPacket(natPunch, natPunch.length, initialRemote, initialRport));
                rtpSocket.send(new DatagramPacket(natPunch, natPunch.length, initialRemote, initialRport));
            } catch (Exception ignored) {}

            rtpSendThread = new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO);
                    } catch (Exception ignored) {}

                    SipHdAudioEngine.VoiceTxProcessor txDsp = new SipHdAudioEngine.VoiceTxProcessor(is16kHw);
                    int seq = random.nextInt(0x7FFF);
                    long timestamp = random.nextInt(0xFFFFFF);
                    boolean firstPacket = true;

                    final int hwFrameSamples = is16kHw ? 320 : 160; // 20 ms
                    short[] hwShorts = new short[hwFrameSamples];
                    short[] net8kShorts = new short[160];
                    byte[] rec8kBytes = new byte[320];
                    byte[] silent8kBytes = new byte[320];
                    byte[] packet = new byte[172];
                    byte[] dtmfPkt = new byte[16];
                    int consecutiveErrors = 0;

                    while (inCall && rtpSocket != null && !rtpSocket.isClosed()) {
                        try {
                            AudioRecord rec = recorder;
                            if (rec == null) break;
                            int samplesRead = rec.read(hwShorts, 0, hwShorts.length);
                            if (samplesRead <= 0) {
                                consecutiveErrors++;
                                if (consecutiveErrors >= 20 && inCall) {
                                    try {
                                        if (rec.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) {
                                            rec.stop();
                                        }
                                        rec.startRecording();
                                    } catch (Exception ignored) {}
                                    consecutiveErrors = 0;
                                }
                                Thread.sleep(20L);
                                continue;
                            }
                            consecutiveErrors = 0;

                            InetAddress destAddr = latchedRemoteRtpAddr != null ? latchedRemoteRtpAddr : initialRemote;
                            int destPort = latchedRemoteRtpPort > 0 ? latchedRemoteRtpPort : initialRport;

                            Integer pendingDtmf = dtmfQueue.poll();
                            if (pendingDtmf != null) {
                                int dtmfPt = remoteTelephoneEventPt & 0x7f;
                                long evTs = timestamp;
                                // RFC 2833 / 4733: 5 duration frames (100ms) + 3 End packets (E=1)
                                for (int step = 1; step <= 8 && inCall && rtpSocket != null && !rtpSocket.isClosed(); step++) {
                                    boolean isFirst = (step == 1);
                                    boolean isEnd = (step >= 6);
                                    int dur = Math.min(step, 5) * 160;
                                    dtmfPkt[0] = (byte) 0x80;
                                    dtmfPkt[1] = (byte) (dtmfPt | (isFirst ? 0x80 : 0));
                                    dtmfPkt[2] = (byte) ((seq >> 8) & 0xff);
                                    dtmfPkt[3] = (byte) (seq & 0xff);
                                    dtmfPkt[4] = (byte) ((evTs >> 24) & 0xff);
                                    dtmfPkt[5] = (byte) ((evTs >> 16) & 0xff);
                                    dtmfPkt[6] = (byte) ((evTs >> 8) & 0xff);
                                    dtmfPkt[7] = (byte) (evTs & 0xff);
                                    dtmfPkt[8] = (byte) ((txSsrc >> 24) & 0xff);
                                    dtmfPkt[9] = (byte) ((txSsrc >> 16) & 0xff);
                                    dtmfPkt[10] = (byte) ((txSsrc >> 8) & 0xff);
                                    dtmfPkt[11] = (byte) (txSsrc & 0xff);
                                    dtmfPkt[12] = (byte) (pendingDtmf & 0xff);
                                    dtmfPkt[13] = (byte) ((isEnd ? 0x80 : 0x00) | 10);
                                    dtmfPkt[14] = (byte) ((dur >> 8) & 0xff);
                                    dtmfPkt[15] = (byte) (dur & 0xff);
                                    try {
                                        rtpSocket.send(new DatagramPacket(dtmfPkt, dtmfPkt.length, destAddr, destPort));
                                    } catch (java.io.IOException ignored) {}
                                    seq = (seq + 1) & 0xffff;
                                    if (!isEnd) Thread.sleep(15L);
                                }
                                timestamp = (timestamp + 800L) & 0xFFFFFFFFL;
                                continue;
                            }

                            int txPt = negotiatedPayloadType;
                            if (muted) {
                                byte sil = SipHdAudioEngine.silenceByteForPt(txPt);
                                java.util.Arrays.fill(packet, 12, 172, sil);
                                IPDialCallRecorder.feedSipTxPcm(silent8kBytes, silent8kBytes.length);
                            } else {
                                txDsp.process(hwShorts, samplesRead);
                                if (is16kHw) {
                                    txDsp.downsample16kTo8k(hwShorts, samplesRead, net8kShorts);
                                } else {
                                    int copy = Math.min(samplesRead, 160);
                                    System.arraycopy(hwShorts, 0, net8kShorts, 0, copy);
                                    if (copy < 160) java.util.Arrays.fill(net8kShorts, copy, 160, (short) 0);
                                }
                                SipHdAudioEngine.encodeFrame(txPt, net8kShorts, 160, packet, 12);
                                SipHdAudioEngine.shortsToLittleEndianBytes(net8kShorts, 160, rec8kBytes);
                                IPDialCallRecorder.feedSipTxPcm(rec8kBytes, rec8kBytes.length);
                            }

                            packet[0] = (byte) 0x80;
                            packet[1] = (byte) ((txPt & 0x7F) | (firstPacket ? 0x80 : 0));
                            firstPacket = false;
                            packet[2] = (byte) ((seq >> 8) & 0xff);
                            packet[3] = (byte) (seq & 0xff);
                            packet[4] = (byte) ((timestamp >> 24) & 0xff);
                            packet[5] = (byte) ((timestamp >> 16) & 0xff);
                            packet[6] = (byte) ((timestamp >> 8) & 0xff);
                            packet[7] = (byte) (timestamp & 0xff);
                            packet[8] = (byte) ((txSsrc >> 24) & 0xff);
                            packet[9] = (byte) ((txSsrc >> 16) & 0xff);
                            packet[10] = (byte) ((txSsrc >> 8) & 0xff);
                            packet[11] = (byte) (txSsrc & 0xff);

                            try {
                                DatagramSocket sock = rtpSocket;
                                if (sock != null && !sock.isClosed()) {
                                    sock.send(new DatagramPacket(packet, packet.length, destAddr, destPort));
                                }
                            } catch (java.net.SocketException se) {
                                if (!inCall || rtpSocket == null || rtpSocket.isClosed()) break;
                                Thread.sleep(30L);
                            } catch (java.io.IOException ioe) {
                                // Transient mobile data / WiFi drop: keep loop alive instead of killing call audio!
                                Thread.sleep(30L);
                            }

                            seq = (seq + 1) & 0xffff;
                            timestamp = (timestamp + 160L) & 0xFFFFFFFFL;
                        } catch (InterruptedException ie) {
                            break;
                        } catch (Exception e) {
                            if (!inCall || rtpSocket == null || rtpSocket.isClosed()) break;
                            try { Thread.sleep(25L); } catch (InterruptedException ignored) { break; }
                        }
                    }
                }
            }, "RTP-TX");

            rtpReceiveThread = new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO);
                    } catch (Exception ignored) {}
                    byte[] packet = new byte[2048];
                    SipHdAudioEngine.RtpPacketView view = new SipHdAudioEngine.RtpPacketView();
                    int latchedCount = 0;
                    int rxTimeoutStreak = 0;

                    while (inCall && rtpSocket != null && !rtpSocket.isClosed()) {
                        try {
                            DatagramPacket p = new DatagramPacket(packet, packet.length);
                            rtpSocket.receive(p);
                            rxTimeoutStreak = 0;

                            if (!SipHdAudioEngine.parseRtpPacket(packet, p.getLength(), view)) {
                                continue;
                            }
                            int pt = view.payloadType;
                            // Skip Comfort Noise (13) and RFC 2833 DTMF events so they never click/pop as noise
                            if (pt == SipHdAudioEngine.PT_CN || pt == remoteTelephoneEventPt) {
                                continue;
                            }
                            if (pt != SipHdAudioEngine.PT_PCMU && pt != SipHdAudioEngine.PT_PCMA
                                    && pt != SipHdAudioEngine.PT_L16_16K) {
                                continue;
                            }

                            // Symmetric RTP latching: if peer NAT maps return traffic to a different port on same call, latch once stable
                            InetAddress srcAddr = p.getAddress();
                            int srcPort = p.getPort();
                            if (srcAddr != null && srcPort > 0
                                    && (srcPort != latchedRemoteRtpPort || !srcAddr.equals(latchedRemoteRtpAddr))) {
                                latchedCount++;
                                if (latchedCount >= 2) {
                                    latchedRemoteRtpAddr = srcAddr;
                                    latchedRemoteRtpPort = srcPort;
                                    latchedCount = 0;
                                }
                            } else {
                                latchedCount = 0;
                            }

                            if (pt != activeRxPayloadType && (pt == SipHdAudioEngine.PT_PCMU || pt == SipHdAudioEngine.PT_PCMA)) {
                                activeRxPayloadType = pt;
                                negotiatedPayloadType = pt;
                                activeCodecLabel = (pt == SipHdAudioEngine.PT_PCMA) ? "HD PCMA" : "HD PCMU";
                            }

                            short[] decoded = SipHdAudioEngine.decodePayload(pt, packet, view.payloadOffset, view.payloadLength);
                            if (decoded == null || decoded.length == 0) continue;

                            if (pt == SipHdAudioEngine.PT_L16_16K && decoded.length >= 2) {
                                // Downmix 16k -> 8k for unified jitter ring if ever received
                                short[] down = new short[decoded.length / 2];
                                for (int i = 0; i < down.length; i++) {
                                    down[i] = (short) ((decoded[i * 2] + decoded[i * 2 + 1]) >> 1);
                                }
                                activeCodecLabel = "HD 16kHz";
                                decoded = down;
                            }

                            jitterBuffer.offer(view.seq, view.timestamp, view.ssrc, view.marker, decoded);
                        } catch (java.net.SocketTimeoutException e) {
                            // Expected during quiet gaps / brief network hiccups — RTP-PLAY handles PLC smoothly.
                            // After ~2.5s without RX packets (e.g., BD 3G/4G tower handover CGNAT reset), re-punch NAT pinhole.
                            rxTimeoutStreak++;
                            if (rxTimeoutStreak >= 10 && inCall && rtpSocket != null && !rtpSocket.isClosed()) {
                                rxTimeoutStreak = 0;
                                try {
                                    InetAddress destAddr = latchedRemoteRtpAddr != null ? latchedRemoteRtpAddr : initialRemote;
                                    int destPort = latchedRemoteRtpPort > 0 ? latchedRemoteRtpPort : initialRport;
                                    if (destAddr != null && destPort > 0) {
                                        byte sil = SipHdAudioEngine.silenceByteForPt(negotiatedPayloadType);
                                        byte[] repunch = new byte[172];
                                        repunch[0] = (byte) 0x80;
                                        repunch[1] = (byte) (negotiatedPayloadType & 0x7F);
                                        repunch[8] = (byte) ((txSsrc >> 24) & 0xFF);
                                        repunch[9] = (byte) ((txSsrc >> 16) & 0xFF);
                                        repunch[10] = (byte) ((txSsrc >> 8) & 0xFF);
                                        repunch[11] = (byte) (txSsrc & 0xFF);
                                        java.util.Arrays.fill(repunch, 12, repunch.length, sil);
                                        rtpSocket.send(new DatagramPacket(repunch, repunch.length, destAddr, destPort));
                                        rtpSocket.send(new DatagramPacket(repunch, repunch.length, destAddr, destPort));
                                    }
                                } catch (Exception ignored) {}
                            }
                        } catch (java.net.SocketException se) {
                            if (!inCall || rtpSocket == null || rtpSocket.isClosed()) break;
                            try { Thread.sleep(20L); } catch (InterruptedException ignored) { break; }
                        } catch (Exception e) {
                            if (!inCall || rtpSocket == null || rtpSocket.isClosed()) break;
                        }
                    }
                }
            }, "RTP-RX");

            rtpPlayThread = new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO);
                    } catch (Exception ignored) {}

                    SipHdAudioEngine.VoiceRxUpsampler upsampler = new SipHdAudioEngine.VoiceRxUpsampler();
                    short[] upPcm = new short[160 * playUpsampleRatio];
                    byte[] rec8kBytes = new byte[320];
                    long nextTickNs = System.nanoTime();
                    long lastStatsNs = nextTickNs;
                    final long framePeriodNs = 20_000_000L; // 20 ms monotonic playout

                    while (inCall && player != null) {
                        try {
                            short[] frame8k = jitterBuffer.pollFrame();
                            int count8k = frame8k.length;

                            // Feed 8 kHz PCM to WAV call recorder so playback speed is always exact 1x
                            int recBytesLen = count8k * 2;
                            byte[] recBuf = (recBytesLen == rec8kBytes.length) ? rec8kBytes : new byte[recBytesLen];
                            SipHdAudioEngine.shortsToLittleEndianBytes(frame8k, count8k, recBuf);
                            IPDialCallRecorder.feedSipRxPcm(recBuf, recBytesLen);

                            AudioTrack trk = player;
                            if (trk == null) break;
                            if (playUpsampleRatio > 1) {
                                int outLen = count8k * playUpsampleRatio;
                                short[] outBuf = (outLen == upPcm.length) ? upPcm : new short[outLen];
                                upsampler.upsample8kToHighFreq(frame8k, count8k, outBuf, playUpsampleRatio);
                                trk.write(outBuf, 0, outLen);
                            } else {
                                trk.write(frame8k, 0, count8k);
                            }

                            long framesAdvanced = Math.max(1L, Math.round(count8k / 160.0));
                            nextTickNs += (framesAdvanced * framePeriodNs);
                            long nowNs = System.nanoTime();

                            if (nowNs - lastStatsNs >= 1_200_000_000L) {
                                lastStatsNs = nowNs;
                                boolean cell = SipHdAudioEngine.isCellularActive(context);
                                boolean bd = SipHdAudioEngine.isBangladeshiSimActive(context);
                                jitterBuffer.updateNetworkHint(IPDialToolsStore.getVoiceQualityMode(context), cell, bd);
                                SipListener sl = sipListener;
                                if (sl != null) {
                                    String netLabel = SipHdAudioEngine.getActiveNetworkLabel(context);
                                    try {
                                        sl.onAudioQuality(jitterBuffer.snapshot(activeCodecLabel, netLabel));
                                    } catch (Exception ignored) {}
                                }
                            }

                            long sleepNs = nextTickNs - nowNs;
                            if (sleepNs > 1_000_000L && sleepNs < 80_000_000L) {
                                Thread.sleep(sleepNs / 1_000_000L, (int) (sleepNs % 1_000_000L));
                            } else if (sleepNs < -120_000_000L) {
                                // Resync clock if OS paused thread
                                nextTickNs = nowNs;
                            }
                        } catch (InterruptedException ie) {
                            break;
                        } catch (Exception e) {
                            if (!inCall || player == null) break;
                        }
                    }
                }
            }, "RTP-PLAY");

            rtpSendThread.start();
            rtpReceiveThread.start();
            rtpPlayThread.start();
        } catch (Exception e) {
            status("Audio start failed: " + safeMessage(e));
            stopAudio();
        }
    }

    private void acquireCallWakeLocks() {
        try {
            PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                if (cpuWakeLock == null) {
                    cpuWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SalamCaller:SipVoiceCpu");
                    cpuWakeLock.setReferenceCounted(false);
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    if (proximityWakeLock == null && pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
                        proximityWakeLock = pm.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "SalamCaller:SipProximity");
                        proximityWakeLock.setReferenceCounted(false);
                    }
                }
            }
            if (cpuWakeLock != null && !cpuWakeLock.isHeld()) {
                cpuWakeLock.acquire(4L * 60L * 60L * 1000L);
            }
            if (proximityWakeLock != null && !proximityWakeLock.isHeld()) {
                proximityWakeLock.acquire();
            }
        } catch (Exception ignored) {}

        try {
            if (wifiLock == null) {
                WifiManager wm = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                if (wm != null) {
                    int mode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                            ? WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                            : WifiManager.WIFI_MODE_FULL_HIGH_PERF;
                    wifiLock = wm.createWifiLock(mode, "SalamCaller:SipVoiceWifi");
                    wifiLock.setReferenceCounted(false);
                }
            }
            if (wifiLock != null && !wifiLock.isHeld()) {
                wifiLock.acquire();
            }
        } catch (Exception ignored) {}
    }

    private void releaseCallWakeLocks() {
        try {
            if (proximityWakeLock != null && proximityWakeLock.isHeld()) {
                proximityWakeLock.release();
            }
        } catch (Exception ignored) {}
        try {
            if (cpuWakeLock != null && cpuWakeLock.isHeld()) {
                cpuWakeLock.release();
            }
        } catch (Exception ignored) {}
        try {
            if (wifiLock != null && wifiLock.isHeld()) {
                wifiLock.release();
            }
        } catch (Exception ignored) {}
    }

    private synchronized void startRingback(boolean allowEarlyMedia) {
        if (!outgoingDialing || inCall || dialCancelled) return;
        if (!ringbackRunning) {
            ringbackRunning = true;
            earlyMediaReceiving = false;
            IPDialCore.setSpeakerAudioEnabled(context, speaker);

            ringbackThread = new Thread(new Runnable() {
                @Override public void run() {
                    AudioTrack toneTrack = null;
                    try {
                        int sampleRate = 8000;
                        int minBuf = AudioTrack.getMinBufferSize(
                                sampleRate,
                                AudioFormat.CHANNEL_OUT_MONO,
                                AudioFormat.ENCODING_PCM_16BIT
                        );
                        if (minBuf <= 0) minBuf = 1024;
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            toneTrack = new AudioTrack.Builder()
                                    .setAudioAttributes(new AudioAttributes.Builder()
                                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                            .build())
                                    .setAudioFormat(new AudioFormat.Builder()
                                            .setSampleRate(sampleRate)
                                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                            .build())
                                    .setBufferSizeInBytes(Math.max(minBuf, 1600))
                                    .setTransferMode(AudioTrack.MODE_STREAM)
                                    .build();
                        } else {
                            toneTrack = new AudioTrack(
                                    AudioManager.STREAM_VOICE_CALL,
                                    sampleRate,
                                    AudioFormat.CHANNEL_OUT_MONO,
                                    AudioFormat.ENCODING_PCM_16BIT,
                                    Math.max(minBuf, 1600),
                                    AudioTrack.MODE_STREAM
                            );
                        }
                        toneTrack.play();

                        // 20 ms chunks (160 samples): 1.0s tone (50 chunks) + 2.0s silence (100 chunks)
                        byte[] toneChunk = new byte[320];
                        byte[] silenceChunk = new byte[320];
                        int totalToneSamples = sampleRate; // 1.0s
                        int fadeSamples = 120; // 15ms smooth fade-in / fade-out
                        int cycleChunk = 0;

                        while (ringbackRunning && outgoingDialing && !inCall && !dialCancelled) {
                            if (earlyMediaReceiving) {
                                Thread.sleep(40L);
                                continue;
                            }
                            if (cycleChunk < 50) {
                                int baseSample = cycleChunk * 160;
                                for (int i = 0; i < 160; i++) {
                                    int sIdx = baseSample + i;
                                    double env = 1.0;
                                    if (sIdx < fadeSamples) {
                                        env = 0.5 * (1.0 - Math.cos(Math.PI * sIdx / fadeSamples));
                                    } else if (sIdx > totalToneSamples - fadeSamples) {
                                        int rem = Math.max(0, totalToneSamples - sIdx);
                                        env = 0.5 * (1.0 - Math.cos(Math.PI * rem / fadeSamples));
                                    }
                                    double t = sIdx / (double) sampleRate;
                                    double wave = 0.5 * (Math.sin(2.0 * Math.PI * 440.0 * t)
                                            + Math.sin(2.0 * Math.PI * 480.0 * t));
                                    short pcm = (short) (wave * env * 9000.0);
                                    toneChunk[i * 2] = (byte) (pcm & 0xff);
                                    toneChunk[i * 2 + 1] = (byte) ((pcm >> 8) & 0xff);
                                }
                                toneTrack.write(toneChunk, 0, toneChunk.length);
                            } else {
                                toneTrack.write(silenceChunk, 0, silenceChunk.length);
                            }
                            cycleChunk = (cycleChunk + 1) % 150;
                        }
                    } catch (Exception ignored) {
                    } finally {
                        if (toneTrack != null) {
                            try { toneTrack.stop(); } catch (Exception ignored) {}
                            try { toneTrack.release(); } catch (Exception ignored) {}
                        }
                    }
                }
            }, "SIP-RINGBACK");
            ringbackThread.start();
        }

        if (allowEarlyMedia && earlyMediaThread == null
                && remoteRtpIp != null && remoteRtpPort > 0 && localRtpPort > 0) {
            final String rIp = remoteRtpIp;
            final int rPort = remoteRtpPort;
            final int lPort = localRtpPort;
            earlyMediaThread = new Thread(new Runnable() {
                @Override public void run() {
                    AudioTrack earlyTrack = null;
                    try {
                        earlyMediaSocket = new DatagramSocket(lPort);
                        earlyMediaSocket.setSoTimeout(400);

                        // Send tiny silence RTP packet so NAT opens for carrier early media
                        try {
                            byte[] natPkt = new byte[172];
                            natPkt[0] = (byte) 0x80;
                            for (int i = 12; i < natPkt.length; i++) natPkt[i] = (byte) 0xFF;
                            earlyMediaSocket.send(new DatagramPacket(
                                    natPkt, natPkt.length, InetAddress.getByName(rIp), rPort));
                        } catch (Exception ignored) {}

                        int minPlay = AudioTrack.getMinBufferSize(
                                8000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
                        if (minPlay <= 0) minPlay = 1024;
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            earlyTrack = new AudioTrack.Builder()
                                    .setAudioAttributes(new AudioAttributes.Builder()
                                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                            .build())
                                    .setAudioFormat(new AudioFormat.Builder()
                                            .setSampleRate(8000)
                                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                            .build())
                                    .setBufferSizeInBytes(Math.max(minPlay * 2, 2048))
                                    .setTransferMode(AudioTrack.MODE_STREAM)
                                    .build();
                        } else {
                            earlyTrack = new AudioTrack(
                                    AudioManager.STREAM_VOICE_CALL,
                                    8000,
                                    AudioFormat.CHANNEL_OUT_MONO,
                                    AudioFormat.ENCODING_PCM_16BIT,
                                    Math.max(minPlay * 2, 2048),
                                    AudioTrack.MODE_STREAM
                            );
                        }
                        earlyTrack.play();

                        byte[] packet = new byte[2048];
                        SipHdAudioEngine.RtpPacketView earlyView = new SipHdAudioEngine.RtpPacketView();
                        while (ringbackRunning && outgoingDialing && !inCall && !dialCancelled
                                && earlyMediaSocket != null && !earlyMediaSocket.isClosed()) {
                            try {
                                DatagramPacket p = new DatagramPacket(packet, packet.length);
                                earlyMediaSocket.receive(p);
                                if (!SipHdAudioEngine.parseRtpPacket(packet, p.getLength(), earlyView)) continue;
                                int ept = earlyView.payloadType;
                                if (ept != SipHdAudioEngine.PT_PCMU && ept != SipHdAudioEngine.PT_PCMA) continue;

                                byte silByte = SipHdAudioEngine.silenceByteForPt(ept);
                                boolean hasSignal = false;
                                int endIdx = earlyView.payloadOffset + earlyView.payloadLength;
                                for (int i = earlyView.payloadOffset; i < endIdx; i++) {
                                    byte b = packet[i];
                                    if (b != silByte && b != (byte) 0xFF && b != (byte) 0x7F && b != 0x00) {
                                        hasSignal = true;
                                        break;
                                    }
                                }
                                if (hasSignal) {
                                    earlyMediaReceiving = true;
                                }
                                short[] decoded = SipHdAudioEngine.decodePayload(ept, packet, earlyView.payloadOffset, earlyView.payloadLength);
                                if (decoded != null && decoded.length > 0) {
                                    earlyTrack.write(decoded, 0, decoded.length);
                                }
                            } catch (java.net.SocketTimeoutException ignored) {
                            } catch (Exception e) {
                                break;
                            }
                        }
                    } catch (Exception ignored) {
                    } finally {
                        if (earlyTrack != null) {
                            try { earlyTrack.stop(); } catch (Exception ignored) {}
                            try { earlyTrack.release(); } catch (Exception ignored) {}
                        }
                        if (earlyMediaSocket != null) {
                            try { earlyMediaSocket.close(); } catch (Exception ignored) {}
                            earlyMediaSocket = null;
                        }
                    }
                }
            }, "SIP-EARLY-MEDIA");
            earlyMediaThread.start();
        }
    }

    private synchronized void stopRingback() {
        ringbackRunning = false;
        earlyMediaReceiving = false;
        if (earlyMediaSocket != null) {
            try { earlyMediaSocket.close(); } catch (Exception ignored) {}
            earlyMediaSocket = null;
        }
        if (earlyMediaThread != null) {
            try { earlyMediaThread.join(180L); } catch (Exception ignored) {}
            earlyMediaThread = null;
        }
        if (ringbackThread != null) {
            try { ringbackThread.join(120L); } catch (Exception ignored) {}
            ringbackThread = null;
        }
    }

    private void stopAudio() {
        stopRingback();
        activeJitterBuffer = null;
        latchedRemoteRtpAddr = null;
        latchedRemoteRtpPort = -1;
        releaseHardwareVoiceEffects();
        if (rtpPlayThread != null) {
            try { rtpPlayThread.interrupt(); } catch (Exception ignored) {}
            rtpPlayThread = null;
        }
        if (rtpSendThread != null) {
            try { rtpSendThread.interrupt(); } catch (Exception ignored) {}
            rtpSendThread = null;
        }
        if (rtpReceiveThread != null) {
            try { rtpReceiveThread.interrupt(); } catch (Exception ignored) {}
            rtpReceiveThread = null;
        }
        IPDialCore.clearCallAudioRoute(context);
        if (recorder != null) {
            try { recorder.stop(); } catch (Exception ignored) {}
            try { recorder.release(); } catch (Exception ignored) {}
            recorder = null;
        }

        if (player != null) {
            try { player.stop(); } catch (Exception ignored) {}
            try { player.release(); } catch (Exception ignored) {}
            player = null;
        }

        if (rtpSocket != null) {
            try { rtpSocket.close(); } catch (Exception ignored) {}
            rtpSocket = null;
        }
        abandonCallAudioFocus();
        releaseCallWakeLocks();
    }

    private InetAddress resolveServerAddress() throws Exception {
        String s = resolveFirstHopHost();
        if (s == null || s.isEmpty()) throw new Exception("SIP server is empty");
        InetAddress cached = cachedServerAddress;
        if (cached != null && s.equals(cachedServerHost)) {
            return cached;
        }
        InetAddress resolved = InetAddress.getByName(s);
        cachedServerAddress = resolved;
        cachedServerHost = s;
        return resolved;
    }

    private void sendSip(String msg) throws Exception {
        if (server == null || server.length() == 0)
            throw new Exception("SIP server is empty");

        if (!running || sipSocket == null || sipSocket.isClosed())
            start();

        InetAddress address = resolveServerAddress();
        int dstPort = resolveFirstHopPort();
        byte[] data = msg.getBytes("UTF-8");
        DatagramPacket p = new DatagramPacket(
            data, data.length, address, dstPort
        );
        sipSocket.send(p);
        Log.d(TAG, "SIP TX to " + address.getHostAddress() + ":" + dstPort + "\n" + msg);
    }

    private int chooseRtpPort() throws Exception {
        DatagramSocket s = new DatagramSocket(0);
        int p = s.getLocalPort();
        s.close();

        if ((p & 1) != 0) p++;
        return p;
    }

    private String normalizeUri(String peer) {
        String x = peer.trim();

        if (x.toLowerCase(Locale.US).startsWith("sip:"))
            return x;

        if (x.indexOf("@") >= 0)
            return "sip:" + x;

        return "sip:" + x + "@" + server;
    }

    private int responseCode(String msg) {
        try {
            Matcher m = Pattern.compile("^SIP/2\\.0\\s+(\\d{3})", Pattern.CASE_INSENSITIVE).matcher(msg);
            if (m.find()) return Integer.parseInt(m.group(1));
        } catch (Exception ignored) {}
        return 0;
    }

    private String reasonPhrase(int code) {
        switch (code) {
            case 400: return "Bad Request";
            case 401: return "Unauthorized";
            case 403: return "Forbidden";
            case 404: return "Not Found";
            case 407: return "Proxy Authentication Required";
            case 408: return "Request Timeout";
            case 480: return "Temporarily Unavailable";
            case 486: return "Busy Here";
            case 487: return "Request Terminated";
            case 500: return "Server Internal Error";
            case 503: return "Service Unavailable";
            default: return "";
        }
    }

    private String header(String msg, String name) {
        Pattern p = Pattern.compile(
            "(?im)^" + Pattern.quote(name) + "\\s*:\\s*(.+)$"
        );
        Matcher m = p.matcher(msg);
        return m.find() ? m.group(1).trim() : null;
    }

    private String viaHeadersBlock(String msg) {
        Pattern p = Pattern.compile("(?im)^Via\\s*:\\s*(.+)$");
        Matcher m = p.matcher(msg);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            if (out.length() > 0) out.append("\r\nVia: ");
            out.append(m.group(1).trim());
        }
        return out.length() > 0 ? out.toString() : "";
    }

    private String param(String text, String name) {
        Pattern p = Pattern.compile(
            "(?:^|[,;\\s])" + Pattern.quote(name) +
            "\\s*=\\s*(?:\"([^\"]+)\"|([^,;\\s]+))",
            Pattern.CASE_INSENSITIVE
        );
        Matcher m = p.matcher(text);
        if (!m.find()) return null;
        return m.group(1) != null ? m.group(1) : m.group(2);
    }

    private String md5(String s) throws Exception {
        MessageDigest md = MessageDigest.getInstance("MD5");
        byte[] d = md.digest(s.getBytes("UTF-8"));

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < d.length; i++)
            out.append(String.format(Locale.US, "%02x", d[i] & 0xff));

        return out.toString();
    }

    private String token(int length) {
        String chars = "abcdefghijklmnopqrstuvwxyz0123456789";
        StringBuilder s = new StringBuilder(length);

        for (int i = 0; i < length; i++)
            s.append(chars.charAt(random.nextInt(chars.length())));

        return s.toString();
    }

    private String safeMessage(Throwable e) {
        if (e == null) return "Unknown error";
        String m = e.getMessage();
        return (m == null || m.trim().length() == 0)
            ? e.getClass().getSimpleName()
            : m;
    }

    private String discoverLocalIp() {
        try {
            java.util.Enumeration<java.net.NetworkInterface> e =
                java.net.NetworkInterface.getNetworkInterfaces();

            while (e.hasMoreElements()) {
                java.net.NetworkInterface ni = e.nextElement();

                java.util.Enumeration<java.net.InetAddress> a =
                    ni.getInetAddresses();

                while (a.hasMoreElements()) {
                    InetAddress ip = a.nextElement();

                    if (!ip.isLoopbackAddress() &&
                        ip.getHostAddress().indexOf(':') < 0) {
                        return ip.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {}

        return "0.0.0.0";
    }

    private String discoverLocalIpv6() {
        try {
            java.util.Enumeration<java.net.NetworkInterface> e =
                java.net.NetworkInterface.getNetworkInterfaces();
            while (e.hasMoreElements()) {
                java.net.NetworkInterface ni = e.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                java.util.Enumeration<java.net.InetAddress> a = ni.getInetAddresses();
                while (a.hasMoreElements()) {
                    InetAddress ip = a.nextElement();
                    if (ip instanceof java.net.Inet6Address
                            && !ip.isLoopbackAddress()
                            && !ip.isLinkLocalAddress()
                            && !ip.isSiteLocalAddress()
                            && !ip.isMulticastAddress()) {
                        String host = ip.getHostAddress();
                        if (host != null) {
                            int pct = host.indexOf('%');
                            if (pct > 0) host = host.substring(0, pct);
                            if (!host.toLowerCase(Locale.US).startsWith("fe80")) {
                                return host;
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    private void pcm16ToPcmu(byte[] pcm, int n, byte[] out) {
        int samples = Math.min(n / 2, out.length);

        for (int i = 0; i < samples; i++) {
            int lo = pcm[i * 2] & 0xff;
            int hi = pcm[i * 2 + 1];
            short s = (short) ((hi << 8) | lo);
            out[i] = linearToUlaw(s);
        }

        for (int i = samples; i < out.length; i++)
            out[i] = (byte) 0xFF;
    }

    private void pcMuToPcm16(byte[] packet, int off, byte[] out) {
        int samples = Math.min(out.length / 2, packet.length - off);

        for (int i = 0; i < samples; i++) {
            short s = ulawToLinear(packet[off + i]);

            out[i * 2] = (byte) (s & 0xff);
            out[i * 2 + 1] = (byte) ((s >> 8) & 0xff);
        }
    }

    private byte linearToUlaw(short pcmVal) {
        int sign = pcmVal < 0 ? 0x80 : 0;
        int v = pcmVal < 0 ? -pcmVal : pcmVal;

        if (v > 32635) v = 32635;

        v += 132;

        int exp = 7;
        for (int mask = 0x4000;
             (v & mask) == 0 && exp > 0;
             mask >>= 1) {
            exp--;
        }

        int mant = (v >> (exp + 3)) & 0x0f;

        return (byte) ~(sign | (exp << 4) | mant);
    }

    private short ulawToLinear(byte u) {
        int x = (~u) & 0xff;
        int sign = x & 0x80;
        int exp = (x >> 4) & 7;
        int mant = x & 15;

        int v = ((mant << 3) + 132) << exp;
        v -= 132;

        return (short) (sign != 0 ? -v : v);
    }
}
