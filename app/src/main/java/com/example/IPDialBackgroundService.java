package com.example;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import androidx.core.app.NotificationCompat;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.telephony.PhoneStateListener;
import android.telephony.TelephonyCallback;
import android.telephony.TelephonyManager;

public class IPDialBackgroundService extends Service {

    public static final String ACTION_START = "com.example.BG_START";
    public static final String ACTION_STOP = "com.example.BG_STOP";
    public static final String ACTION_CALL_ACTIVE = "com.example.BG_CALL_ACTIVE";
    public static final String ACTION_CALL_ENDED = "com.example.BG_CALL_ENDED";
    public static final String ACTION_REFRESH_STATUS = "com.example.BG_REFRESH_STATUS";
    private static final String CHANNEL = "sip_background";
    private static final int NOTIFICATION_ID = 4101;
    private Handler handler;
    private Runnable balanceTask;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;

    private TelephonyManager telephonyManager;
    private TelephonyCallback telephonyCallback;
    @SuppressWarnings("deprecation")
    private PhoneStateListener phoneStateListener;
    private boolean telephonyRegistered = false;
    private volatile boolean callForegroundActive = false;
    private volatile long lastReconnectTriggerMs = 0L;
    private volatile long lastBgBalanceRefreshMs = 0L;
    private Runnable tagCallTask;

    // Track SIM call lifecycle for Telegram reporting & missed call notifications
    private static int lastPhoneState = TelephonyManager.CALL_STATE_IDLE;
    private static long simOffhookAtMs = 0L;
    private static long simEventStartedAtMs = 0L;
    private static boolean simWasRinging = false;
    private static String pendingSimNumber = "";
    private static String pendingSimName = "";
    private static String pendingSimChannel = "SIM 1";
    private static String pendingSimDirection = "Outgoing";

    public static synchronized void markOutgoingSimCall(String number, String name, String channelDisplay) {
        String cleanNum = IPDialContactReader.isPlaceholderUnknown(number) ? "" : number.trim();
        pendingSimNumber = cleanNum;
        pendingSimName = IPDialContactReader.sanitizeName(name);
        pendingSimChannel = (channelDisplay == null || channelDisplay.trim().isEmpty()) ? "SIM 1" : channelDisplay.trim();
        pendingSimDirection = "Outgoing";
        simWasRinging = false;
        simOffhookAtMs = 0L;
        simEventStartedAtMs = System.currentTimeMillis();
    }

    public static synchronized void onPhoneStateBroadcast(Context context, String stateStr, String phoneNumber) {
        if (!IPDialContactReader.isPlaceholderUnknown(phoneNumber)) {
            pendingSimNumber = phoneNumber.trim();
            pendingSimName = IPDialContactReader.lookupContactName(context, pendingSimNumber);
        }
        if (TelephonyManager.EXTRA_STATE_RINGING.equals(stateStr)) {
            simWasRinging = true;
            pendingSimDirection = "Incoming";
            if (simEventStartedAtMs <= 0L) {
                simEventStartedAtMs = System.currentTimeMillis();
            }
            if (pendingSimChannel == null || pendingSimChannel.isEmpty()) pendingSimChannel = "SIM 1";
        } else if (TelephonyManager.EXTRA_STATE_OFFHOOK.equals(stateStr)) {
            if (simEventStartedAtMs <= 0L) {
                simEventStartedAtMs = System.currentTimeMillis();
            }
        }
    }

    @Override public void onCreate() {
        super.onCreate();
        handler = new Handler(Looper.getMainLooper());
        createChannel();
        tryStartForeground(false);
        registerNetworkCallback();
        registerTelephonyMonitor();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_STOP.equals(action)) {
            callForegroundActive = false;
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_CALL_ACTIVE.equals(action)) {
            callForegroundActive = true;
        } else if (ACTION_CALL_ENDED.equals(action)) {
            callForegroundActive = false;
        }

        tryStartForeground(callForegroundActive);
        if (ACTION_REFRESH_STATUS.equals(action)) {
            return START_STICKY;
        }
        if (!telephonyRegistered) {
            registerTelephonyMonitor();
        }
        reconnectSipIfConfigured();
        scheduleBalanceRefresh();
        scheduleTagCallPoll();
        return START_STICKY;
    }

    private boolean hasAudioPermission() {
        return Build.VERSION.SDK_INT < 23 ||
                checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    private void tryStartForeground(boolean includeMic) {
        Notification n = buildCurrentNotification(this);
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                int type = android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL;
                if (Build.VERSION.SDK_INT >= 34) {
                    type |= android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC;
                }
                if (Build.VERSION.SDK_INT >= 30 && includeMic && hasAudioPermission()) {
                    type |= android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
                }
                startForeground(NOTIFICATION_ID, n, type);
            } else {
                startForeground(NOTIFICATION_ID, n);
            }
        } catch (Exception e) {
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    int fallbackType = android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL;
                    if (Build.VERSION.SDK_INT >= 34) {
                        fallbackType |= android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC;
                    }
                    startForeground(NOTIFICATION_ID, n, fallbackType);
                } else {
                    startForeground(NOTIFICATION_ID, n);
                }
            } catch (Exception ignored) {
                try {
                    startForeground(NOTIFICATION_ID, n);
                } catch (Exception ignored2) {}
            }
        }
    }

    private void registerNetworkCallback() {
        try {
            connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (connectivityManager == null) return;

            networkCallback = new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(Network network) {
                    new Thread(new Runnable() {
                        @Override public void run() {
                            boolean realOnline = IPDialRemoteConfigManager.probeRealInternetSync(IPDialBackgroundService.this);
                            handler.post(new Runnable() {
                                @Override public void run() {
                                    refreshStatusNotification(IPDialBackgroundService.this);
                                }
                            });
                            if (realOnline) {
                                handler.removeCallbacks(networkReconnectRunnable);
                                handler.postDelayed(networkReconnectRunnable, 900L);
                            }
                        }
                    }, "SC-BG-NET-PROBE").start();
                }

                @Override
                public void onLost(Network network) {
                    IPDialRemoteConfigManager.invalidateConnectivityCache(true, "Offline • Data/WiFi off");
                    try {
                        SipEngine eng = IPDialCore.sip(IPDialBackgroundService.this);
                        if (!IPDialRemoteConfigManager.hasRawNetworkTransport(IPDialBackgroundService.this)) {
                            eng.markNetworkOffline();
                        }
                    } catch (Throwable ignored) {}
                    handler.post(new Runnable() {
                        @Override public void run() {
                            refreshStatusNotification(IPDialBackgroundService.this);
                        }
                    });
                }

                @Override
                public void onCapabilitiesChanged(Network network, NetworkCapabilities networkCapabilities) {
                    final boolean validated = networkCapabilities != null &&
                            networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
                    final boolean captive = networkCapabilities != null &&
                            networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL);
                    if (captive) {
                        IPDialRemoteConfigManager.invalidateConnectivityCache(true, "Offline • No MB / Sign-in required");
                        handler.post(new Runnable() {
                            @Override public void run() {
                                refreshStatusNotification(IPDialBackgroundService.this);
                            }
                        });
                        return;
                    }
                    new Thread(new Runnable() {
                        @Override public void run() {
                            boolean realOnline = IPDialRemoteConfigManager.probeRealInternetSync(IPDialBackgroundService.this);
                            handler.post(new Runnable() {
                                @Override public void run() {
                                    refreshStatusNotification(IPDialBackgroundService.this);
                                }
                            });
                            if (realOnline || validated) {
                                long now = System.currentTimeMillis();
                                if ((now - lastReconnectTriggerMs) >= 15000L) {
                                    handler.removeCallbacks(networkReconnectRunnable);
                                    handler.postDelayed(networkReconnectRunnable, 1200L);
                                }
                            }
                        }
                    }, "SC-BG-CAP-PROBE").start();
                }
            };

            NetworkRequest req = new NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build();
            connectivityManager.registerNetworkCallback(req, networkCallback);
        } catch (Exception ignored) {}
    }

    private void registerTelephonyMonitor() {
        if (telephonyRegistered) return;
        try {
            if (Build.VERSION.SDK_INT >= 23 &&
                    checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
                return;
            }
            telephonyManager = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
            if (telephonyManager == null) return;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                telephonyCallback = new CallStateTrackerCallback();
                telephonyManager.registerTelephonyCallback(getMainExecutor(), telephonyCallback);
            } else {
                registerLegacyPhoneListener();
            }
            telephonyRegistered = true;
        } catch (Exception ignored) {}
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.S)
    private class CallStateTrackerCallback extends TelephonyCallback implements TelephonyCallback.CallStateListener {
        @Override
        public void onCallStateChanged(int state) {
            handleNativeCallState(state, "");
        }
    }

    @SuppressWarnings("deprecation")
    private void registerLegacyPhoneListener() {
        phoneStateListener = new PhoneStateListener() {
            @Override
            public void onCallStateChanged(int state, String phoneNumber) {
                handleNativeCallState(state, phoneNumber);
            }
        };
        telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_CALL_STATE);
    }

    private synchronized void handleNativeCallState(int state, String phoneNumber) {
        String incomingNum = IPDialContactReader.isPlaceholderUnknown(phoneNumber) ? "" : phoneNumber.trim();
        if (state == TelephonyManager.CALL_STATE_RINGING) {
            simWasRinging = true;
            pendingSimDirection = "Incoming";
            if (simEventStartedAtMs <= 0L) {
                simEventStartedAtMs = System.currentTimeMillis();
            }
            if (!incomingNum.isEmpty()) {
                pendingSimNumber = incomingNum;
                pendingSimName = IPDialContactReader.lookupContactName(this, incomingNum);
            }
            if (pendingSimChannel == null || pendingSimChannel.isEmpty()) {
                pendingSimChannel = "SIM 1";
            }
            IPDialRemoteConfigManager.sendHeartbeatAsync(this, true, true, pendingSimNumber, pendingSimChannel);
        } else if (state == TelephonyManager.CALL_STATE_OFFHOOK) {
            simOffhookAtMs = System.currentTimeMillis();
            if (simEventStartedAtMs <= 0L) {
                simEventStartedAtMs = simOffhookAtMs;
            }
            if (lastPhoneState != TelephonyManager.CALL_STATE_RINGING && pendingSimNumber.isEmpty()) {
                pendingSimDirection = "Outgoing";
                if (pendingSimChannel == null || pendingSimChannel.isEmpty()) {
                    pendingSimChannel = "SIM 1";
                }
            }
            callForegroundActive = true;
            tryStartForeground(true);
            if (IPDialFeatureStore.isAutoRecord(this)
                    && hasAudioPermission()
                    && !IPDialCore.sip(this).isInCall()
                    && !IPDialCallRecorder.isRecordingActive()) {
                try {
                    IPDialCallRecorder.startRecording(this, pendingSimNumber);
                } catch (Exception ignored) {}
            }
            IPDialRemoteConfigManager.sendHeartbeatAsync(this, true, true, pendingSimNumber, pendingSimChannel);
        } else if (state == TelephonyManager.CALL_STATE_IDLE) {
            final boolean wasMissed = (lastPhoneState == TelephonyManager.CALL_STATE_RINGING && simWasRinging)
                    && !IPDialInCallService.wasRecentlyRejectedByUser();
            final boolean wasOffhook = (lastPhoneState == TelephonyManager.CALL_STATE_OFFHOOK);
            final long dur = simOffhookAtMs > 0L
                    ? Math.max(1L, (System.currentTimeMillis() - simOffhookAtMs) / 1000L)
                    : 0L;
            final String snapNum = IPDialContactReader.isPlaceholderUnknown(pendingSimNumber) ? "" : pendingSimNumber;
            final String snapName = IPDialContactReader.sanitizeName(pendingSimName);
            final String snapChannel = (pendingSimChannel == null || pendingSimChannel.isEmpty()) ? "SIM 1" : pendingSimChannel;
            final String snapDir = (pendingSimDirection == null || pendingSimDirection.isEmpty())
                    ? (wasMissed ? "Missed" : "Outgoing")
                    : pendingSimDirection;
            final long sinceMs = simEventStartedAtMs > 0L ? simEventStartedAtMs : System.currentTimeMillis();
            final java.io.File recFile = (!IPDialCore.sip(this).isInCall() && IPDialCallRecorder.isRecordingActive())
                    ? IPDialCallRecorder.stop(this)
                    : null;

            callForegroundActive = IPDialCore.sip(this).isInCall();
            tryStartForeground(callForegroundActive);
            simWasRinging = false;
            simOffhookAtMs = 0L;
            simEventStartedAtMs = 0L;
            pendingSimNumber = "";
            pendingSimName = "";
            IPDialRemoteConfigManager.sendHeartbeatAsync(this, true, false, "", "");

            if (wasMissed || wasOffhook) {
                final Context appCtx = getApplicationContext();
                new Thread(new Runnable() {
                    @Override public void run() {
                        finalizeSimCall(appCtx, wasMissed, dur, snapNum, snapName, snapChannel, snapDir, sinceMs, recFile);
                    }
                }, "SC-SIM-CALL-LOG").start();
            }
        }
        lastPhoneState = state;
    }

    private static void finalizeSimCall(
            Context appCtx,
            boolean wasMissed,
            long dur,
            String snapNum,
            String snapName,
            String snapChannel,
            String snapDir,
            long sinceMs,
            java.io.File recFile
    ) {
        String resolvedNum = snapNum;
        String resolvedName = snapName;
        String resolvedChannel = snapChannel;
        long resolvedDur = dur;
        boolean expectIncoming = wasMissed || "Incoming".equalsIgnoreCase(snapDir);

        if ((resolvedNum.isEmpty() || resolvedName.isEmpty()) && IPDialPermissions.hasCallLogPermission(appCtx)) {
            IPDialCallLogReader.SystemCallInfo logInfo = null;
            for (int attempt = 0; attempt < 2; attempt++) {
                try {
                    Thread.sleep(attempt == 0 ? 850L : 950L);
                } catch (InterruptedException ignored) {}
                logInfo = IPDialCallLogReader.findLatestMatchingCall(appCtx, expectIncoming, sinceMs);
                if (logInfo != null && !IPDialContactReader.isPlaceholderUnknown(logInfo.number)) {
                    break;
                }
            }
            if (logInfo != null) {
                if (resolvedNum.isEmpty() && !IPDialContactReader.isPlaceholderUnknown(logInfo.number)) {
                    resolvedNum = logInfo.number;
                }
                if (resolvedName.isEmpty()) {
                    resolvedName = IPDialContactReader.sanitizeName(logInfo.contactName);
                }
                if ("SIM".equalsIgnoreCase(resolvedChannel) || resolvedChannel.isEmpty()) {
                    resolvedChannel = logInfo.channel;
                }
                if (logInfo.durationSec > 0L && resolvedDur == 0L) {
                    resolvedDur = logInfo.durationSec;
                }
            }
        }

        if (!resolvedNum.isEmpty() && resolvedName.isEmpty()) {
            resolvedName = IPDialContactReader.lookupContactName(appCtx, resolvedNum);
        }

        String storeChannel = resolvedChannel.contains("2") ? "SIM 2" : "SIM 1";
        String historyNum = resolvedNum.isEmpty() ? "Private Number" : resolvedNum;
        String nowLabel = new java.text.SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", java.util.Locale.US).format(new java.util.Date());

        if (wasMissed) {
            IPDialFeatureStore.incrementTotalFailedCalls(appCtx);
            IPDialFeatureStore.setLastCallSummary(appCtx, historyNum, "Missed", "00:00", nowLabel);
            IPDialFeatureStore.addCallHistory(appCtx, storeChannel, "Missed", historyNum, resolvedName, 0L, false);
            IPDialCallNotificationManager.showMissedCallNotification(appCtx, resolvedName, historyNum, resolvedChannel);
            IPDialTelegramReporter.reportCall(appCtx, resolvedName, historyNum, resolvedChannel, "Missed", 0L, true);
        } else {
            if (resolvedDur > 0L) {
                IPDialFeatureStore.incrementTotalConnectedCalls(appCtx);
            } else {
                IPDialFeatureStore.incrementTotalFailedCalls(appCtx);
            }
            IPDialFeatureStore.setLastCallSummary(
                    appCtx,
                    historyNum,
                    snapDir,
                    String.format(java.util.Locale.US, "%02d:%02d", resolvedDur / 60L, resolvedDur % 60L),
                    nowLabel
            );
            if ("Incoming".equalsIgnoreCase(snapDir)) {
                IPDialFeatureStore.addCallHistory(appCtx, storeChannel, "Incoming", historyNum, resolvedName, resolvedDur, true);
            } else {
                IPDialFeatureStore.updateLatestOutgoingCall(appCtx, storeChannel, historyNum, resolvedName, resolvedDur, resolvedDur > 0L);
            }
            IPDialTelegramReporter.reportCall(
                    appCtx, resolvedName, historyNum, resolvedChannel, snapDir, resolvedDur, false, recFile
            );
        }
    }

    private final Runnable networkReconnectRunnable = new Runnable() {
        @Override public void run() {
            reconnectSipIfConfigured();
        }
    };

    private void reconnectSipIfConfigured() {
        final long now = System.currentTimeMillis();
        if ((now - lastReconnectTriggerMs) < 4000L) return;
        final String u = IPDialFeatureStore.getSipUser(this);
        final String p = IPDialFeatureStore.getSipPass(this);
        final String s = IPDialFeatureStore.getSipServer(this);
        final int port = IPDialFeatureStore.getSipPort(this);
        if (!u.isEmpty() && !p.isEmpty() && !s.isEmpty()) {
            lastReconnectTriggerMs = now;
            new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        SipEngine engine = IPDialCore.sip(IPDialBackgroundService.this);
                        if (engine.isInCall()) {
                            engine.onNetworkChangedDuringCall();
                        } else if (!engine.isRegistered()) {
                            engine.login(u, p, s, port);
                        } else {
                            engine.reconnect();
                        }
                    } catch (Exception ignored) {}
                }
            }, "SIP-NET-RECONNECT").start();
        }
    }

    private void scheduleBalanceRefresh() {
        if (balanceTask != null) handler.removeCallbacks(balanceTask);
        balanceTask = new Runnable() {
            @Override public void run() {
                long nowMs = System.currentTimeMillis();
                // Refresh balance in background at most once every 3 minutes so API quota is never wasted
                if ((nowMs - lastBgBalanceRefreshMs) >= 180000L &&
                        (!IPDialFeatureStore.getBalanceApi(IPDialBackgroundService.this).isEmpty() ||
                         !IPDialFeatureStore.getSipUser(IPDialBackgroundService.this).isEmpty())) {
                    lastBgBalanceRefreshMs = nowMs;
                    IPDialBalanceManager.refresh(IPDialBackgroundService.this, null);
                }
                final boolean simBusy = lastPhoneState == TelephonyManager.CALL_STATE_OFFHOOK
                        || lastPhoneState == TelephonyManager.CALL_STATE_RINGING;
                new Thread(new Runnable() {
                    @Override public void run() {
                        boolean netOnline = IPDialRemoteConfigManager.probeRealInternetSync(IPDialBackgroundService.this);
                        if (!netOnline) {
                            try { IPDialCore.sip(IPDialBackgroundService.this).markNetworkOffline(); } catch (Throwable ignored) {}
                        }
                        handler.post(new Runnable() {
                            @Override public void run() {
                                refreshStatusNotification(IPDialBackgroundService.this);
                            }
                        });
                        if (netOnline) {
                            // Fast 15s heartbeat delivers incoming P2P messages & Admin Live Chat replies promptly
                            IPDialRemoteConfigManager.sendHeartbeat(
                                    IPDialBackgroundService.this,
                                    true,
                                    simBusy,
                                    simBusy ? pendingSimNumber : "",
                                    simBusy ? pendingSimChannel : ""
                            );
                            IPDialRemoteConfigManager.checkAndShowAdminNotification(IPDialBackgroundService.this);
                        }
                    }
                }, "SC-BG-SYNC").start();
                handler.postDelayed(this, 15000L);
            }
        };
        handler.post(balanceTask);
    }

    private void scheduleTagCallPoll() {
        if (tagCallTask != null) handler.removeCallbacks(tagCallTask);
        tagCallTask = new Runnable() {
            @Override public void run() {
                if (!IPDialUpdateInstallReceiver.isForegroundActivityActive
                        && !PrivacyLockStore.INSTANCE.getCachedTagHandle(IPDialBackgroundService.this).isEmpty()) {
                    new Thread(new Runnable() {
                        @Override public void run() {
                            SalamTagManager.pollIncomingTagCallInBackground(IPDialBackgroundService.this);
                        }
                    }, "SC-BG-TAG-POLL").start();
                }
                handler.postDelayed(this, 5000L);
            }
        };
        handler.postDelayed(tagCallTask, 4000L);
    }

    public static String formatServiceNotificationTitle(int versionCode) {
        return "Salam Caller (" + versionCode + ")";
    }

    public static String formatServiceNotificationText(String displayName, String username, boolean isOnline) {
        String d = displayName == null ? "" : displayName.trim();
        String u = username == null ? "" : username.trim();
        String status = isOnline ? "(🟢 Online)" : "(🔴 Offline)";
        if (!d.isEmpty() && !u.isEmpty()) {
            if (d.equalsIgnoreCase(u)) {
                return u + " " + status;
            }
            return d + " • " + u + " " + status;
        } else if (!u.isEmpty()) {
            return u + " " + status;
        } else if (!d.isEmpty()) {
            return d + " " + status;
        } else {
            return "No SIP Account " + status;
        }
    }

    public static void refreshStatusNotification(Context c) {
        if (c == null) return;
        try {
            if (!IPDialFeatureStore.isBackgroundEnabled(c)) return;
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            ensureChannelStatic(c, nm);
            nm.notify(NOTIFICATION_ID, buildCurrentNotification(c));
        } catch (Exception ignored) {}
    }

    private static Notification buildCurrentNotification(Context c) {
        String displayName = IPDialFeatureStore.getAccountName(c);
        String username = IPDialFeatureStore.getSipUser(c);
        boolean netOnline = IPDialRemoteConfigManager.hasInternetConnectivity(c);
        boolean sipInCall = false;
        String callPeer = "";
        try {
            SipEngine eng = IPDialCore.sip(c);
            sipInCall = eng != null && (eng.isInCall() || eng.isOutgoingDialing());
            if (sipInCall) {
                callPeer = eng.getActiveCallPeerNumber();
            }
        } catch (Throwable ignored) {}

        String title;
        String body;
        if (sipInCall) {
            String resolved = callPeer.isEmpty() ? "SIP Call" : IPDialContactReader.lookupContactName(c, callPeer);
            String label = (resolved != null && !resolved.trim().isEmpty()) ? resolved.trim() : (callPeer.isEmpty() ? "SIP Call" : callPeer);
            title = "Ongoing SIP Call • " + label;
            body = "Tap to return to your active call screen";
        } else {
            title = "Salam Caller v" + BuildConfig.VERSION_NAME;
            if (!netOnline && IPDialRemoteConfigManager.hasRawNetworkTransport(c)) {
                String base = username != null && !username.trim().isEmpty() ? username.trim() : "SIP";
                body = base + " (🔴 Offline • No Internet/MB)";
            } else {
                body = formatServiceNotificationText(displayName, username, netOnline);
            }
        }

        Intent open = new Intent(c, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        if (sipInCall) {
            open.putExtra("incoming_action", "RETURN_TO_CALL");
        }
        PendingIntent pi = PendingIntent.getActivity(
                c, sipInCall ? 4102 : 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT |
                (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));

        return new NotificationCompat.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_call)
                .setColor(sipInCall ? 0xFF0F9D58 : 0xFF0B57D0)
                .setColorized(false)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(pi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setCategory(sipInCall ? NotificationCompat.CATEGORY_CALL : NotificationCompat.CATEGORY_SERVICE)
                .build();
    }

    private void createChannel() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            ensureChannelStatic(this, nm);
        }
    }

    private static void ensureChannelStatic(Context c, NotificationManager nm) {
        if (Build.VERSION.SDK_INT >= 26 && nm != null) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL, "SIP Background Service",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Keeps SIP registration active and auto-reconnects on network change.");
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
    }

    @Override public void onDestroy() {
        if (handler != null && balanceTask != null) handler.removeCallbacks(balanceTask);
        try {
            if (connectivityManager != null && networkCallback != null) {
                connectivityManager.unregisterNetworkCallback(networkCallback);
            }
        } catch (Exception ignored) {}
        try {
            if (telephonyManager != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && telephonyCallback != null) {
                    telephonyManager.unregisterTelephonyCallback(telephonyCallback);
                } else if (phoneStateListener != null) {
                    @SuppressWarnings("deprecation")
                    int none = PhoneStateListener.LISTEN_NONE;
                    telephonyManager.listen(phoneStateListener, none);
                }
            }
        } catch (Exception ignored) {}
        if (handler != null && tagCallTask != null) {
            handler.removeCallbacks(tagCallTask);
        }
        IPDialRemoteConfigManager.sendHeartbeatAsync(this, false, false, "", "");
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    public static void start(Context c) {
        if (!IPDialFeatureStore.isBackgroundEnabled(c)) return;
        Intent i = new Intent(c, IPDialBackgroundService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Exception ignored) {}
    }

    public static void startCallForeground(Context c) {
        if (c == null) return;
        Intent i = new Intent(c, IPDialBackgroundService.class);
        i.setAction(ACTION_CALL_ACTIVE);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Exception ignored) {}
    }

    public static void stopCallForeground(Context c) {
        if (c == null) return;
        if (!IPDialFeatureStore.isBackgroundEnabled(c)) {
            stop(c);
            return;
        }
        Intent i = new Intent(c, IPDialBackgroundService.class);
        i.setAction(ACTION_CALL_ENDED);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Exception ignored) {}
    }

    public static void stop(Context c) {
        try { c.stopService(new Intent(c, IPDialBackgroundService.class)); }
        catch (Exception ignored) {}
    }
}
