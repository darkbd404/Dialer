package com.example;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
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

    // Track SIM call lifecycle for Telegram reporting & missed call notifications
    private static int lastPhoneState = TelephonyManager.CALL_STATE_IDLE;
    private static long simOffhookAtMs = 0L;
    private static boolean simWasRinging = false;
    private static String pendingSimNumber = "";
    private static String pendingSimName = "";
    private static String pendingSimChannel = "SIM";
    private static String pendingSimDirection = "Outgoing";

    public static synchronized void markOutgoingSimCall(String number, String name, String channelDisplay) {
        pendingSimNumber = number == null ? "" : number.trim();
        pendingSimName = name == null ? "" : name.trim();
        pendingSimChannel = channelDisplay == null ? "SIM" : channelDisplay;
        pendingSimDirection = "Outgoing";
        simWasRinging = false;
        simOffhookAtMs = 0L;
    }

    public static synchronized void onPhoneStateBroadcast(Context context, String stateStr, String phoneNumber) {
        if (phoneNumber != null && !phoneNumber.trim().isEmpty()) {
            pendingSimNumber = phoneNumber.trim();
            pendingSimName = IPDialContactReader.lookupContactName(context, pendingSimNumber);
        }
        if (TelephonyManager.EXTRA_STATE_RINGING.equals(stateStr)) {
            simWasRinging = true;
            pendingSimDirection = "Incoming";
            if (pendingSimChannel == null || pendingSimChannel.isEmpty()) pendingSimChannel = "SIM";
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
        if (!telephonyRegistered) {
            registerTelephonyMonitor();
        }
        reconnectSipIfConfigured();
        scheduleBalanceRefresh();
        return START_STICKY;
    }

    private boolean hasAudioPermission() {
        return Build.VERSION.SDK_INT < 23 ||
                checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    private void tryStartForeground(boolean includeMic) {
        String label = includeMic ? "Call active • Audio kept alive" : "SIP VoIP Service is active";
        Notification n = notification(label);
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
                    handler.postDelayed(new Runnable() {
                        @Override public void run() {
                            reconnectSipIfConfigured();
                        }
                    }, 1200L);
                }

                @Override
                public void onCapabilitiesChanged(Network network, NetworkCapabilities networkCapabilities) {
                    if (networkCapabilities != null &&
                            networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                        reconnectSipIfConfigured();
                    }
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
        String incomingNum = phoneNumber == null ? "" : phoneNumber.trim();
        if (state == TelephonyManager.CALL_STATE_RINGING) {
            simWasRinging = true;
            pendingSimDirection = "Incoming";
            if (!incomingNum.isEmpty()) {
                pendingSimNumber = incomingNum;
                pendingSimName = IPDialContactReader.lookupContactName(this, incomingNum);
            }
            if (pendingSimChannel == null || pendingSimChannel.isEmpty()) {
                pendingSimChannel = "SIM";
            }
            IPDialRemoteConfigManager.sendHeartbeatAsync(this, true, true, pendingSimNumber, pendingSimChannel);
        } else if (state == TelephonyManager.CALL_STATE_OFFHOOK) {
            simOffhookAtMs = System.currentTimeMillis();
            if (lastPhoneState != TelephonyManager.CALL_STATE_RINGING && pendingSimNumber.isEmpty()) {
                pendingSimDirection = "Outgoing";
                pendingSimChannel = "SIM";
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
            if (lastPhoneState == TelephonyManager.CALL_STATE_RINGING && simWasRinging) {
                String num = pendingSimNumber.isEmpty() ? "Unknown" : pendingSimNumber;
                String name = pendingSimName.isEmpty()
                        ? IPDialContactReader.lookupContactName(this, num)
                        : pendingSimName;
                IPDialFeatureStore.incrementTotalFailedCalls(this);
                IPDialFeatureStore.setLastCallSummary(
                        this,
                        num,
                        "Missed",
                        "00:00",
                        new java.text.SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", java.util.Locale.US).format(new java.util.Date())
                );
                IPDialFeatureStore.addCallHistory(this, "SIM 1", "Missed", num, name, 0L, false);
                IPDialCallNotificationManager.showMissedCallNotification(this, name, num, pendingSimChannel);
                IPDialTelegramReporter.reportCall(this, name, num, pendingSimChannel, "Missed", 0L, true);
            } else if (lastPhoneState == TelephonyManager.CALL_STATE_OFFHOOK) {
                long dur = simOffhookAtMs > 0L ? Math.max(1L, (System.currentTimeMillis() - simOffhookAtMs) / 1000L) : 0L;
                String num = pendingSimNumber.isEmpty() ? "Unknown" : pendingSimNumber;
                String name = pendingSimName.isEmpty()
                        ? IPDialContactReader.lookupContactName(this, num)
                        : pendingSimName;
                if (dur > 0L) {
                    IPDialFeatureStore.incrementTotalConnectedCalls(this);
                } else {
                    IPDialFeatureStore.incrementTotalFailedCalls(this);
                }
                IPDialFeatureStore.setLastCallSummary(
                        this,
                        num,
                        pendingSimDirection,
                        String.format(java.util.Locale.US, "%02d:%02d", dur / 60L, dur % 60L),
                        new java.text.SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", java.util.Locale.US).format(new java.util.Date())
                );
                if ("Incoming".equals(pendingSimDirection) && !pendingSimNumber.isEmpty()) {
                    IPDialFeatureStore.addCallHistory(this, "SIM 1", "Incoming", pendingSimNumber, name, dur, true);
                }
                java.io.File recFile = (!IPDialCore.sip(this).isInCall() && IPDialCallRecorder.isRecordingActive())
                        ? IPDialCallRecorder.stop(this)
                        : null;
                IPDialTelegramReporter.reportCall(
                        this, name, num, pendingSimChannel, pendingSimDirection, dur, false, recFile
                );
            }
            if (!IPDialCore.sip(this).isInCall() && IPDialCallRecorder.isRecordingActive()) {
                IPDialCallRecorder.stop(this);
            }
            callForegroundActive = IPDialCore.sip(this).isInCall();
            tryStartForeground(callForegroundActive);
            simWasRinging = false;
            simOffhookAtMs = 0L;
            pendingSimNumber = "";
            pendingSimName = "";
            IPDialRemoteConfigManager.sendHeartbeatAsync(this, true, false, "", "");
        }
        lastPhoneState = state;
    }

    private void reconnectSipIfConfigured() {
        final String u = IPDialFeatureStore.getSipUser(this);
        final String p = IPDialFeatureStore.getSipPass(this);
        final String s = IPDialFeatureStore.getSipServer(this);
        final int port = IPDialFeatureStore.getSipPort(this);
        if (!u.isEmpty() && !p.isEmpty() && !s.isEmpty()) {
            new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        SipEngine engine = IPDialCore.sip(IPDialBackgroundService.this);
                        if (!engine.isRegistered()) {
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
                if (!IPDialFeatureStore.getBalanceApi(IPDialBackgroundService.this).isEmpty() ||
                    !IPDialFeatureStore.getSipUser(IPDialBackgroundService.this).isEmpty()) {
                    IPDialBalanceManager.refresh(IPDialBackgroundService.this, null);
                }
                final boolean simBusy = lastPhoneState == TelephonyManager.CALL_STATE_OFFHOOK
                        || lastPhoneState == TelephonyManager.CALL_STATE_RINGING;
                new Thread(new Runnable() {
                    @Override public void run() {
                        IPDialRemoteConfigManager.sendHeartbeat(
                                IPDialBackgroundService.this,
                                true,
                                simBusy,
                                simBusy ? pendingSimNumber : "",
                                simBusy ? pendingSimChannel : ""
                        );
                        IPDialRemoteConfigManager.checkAndShowAdminNotification(IPDialBackgroundService.this);
                    }
                }, "SC-BG-SYNC").start();
                handler.postDelayed(this, 30000L);
            }
        };
        handler.post(balanceTask);
    }

    private Notification notification(String text) {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(
                this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT |
                (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return new Notification.Builder(this, CHANNEL)
                    .setSmallIcon(R.drawable.ic_stat_call)
                    .setColor(0xFF0B57D0)
                    .setContentTitle("Salam Caller • SIP Active")
                    .setContentText(text)
                    .setContentIntent(pi)
                    .setOngoing(true)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setCategory(Notification.CATEGORY_SERVICE)
                    .build();
        } else {
            return new Notification.Builder(this)
                    .setSmallIcon(R.drawable.ic_stat_call)
                    .setColor(0xFF0B57D0)
                    .setContentTitle("Salam Caller • SIP Active")
                    .setContentText(text)
                    .setContentIntent(pi)
                    .setOngoing(true)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .build();
        }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL, "SIP Background Service",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Keeps SIP registration active and auto-reconnects on network change.");
            ch.setShowBadge(false);
            NotificationManager nm =
                    (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.createNotificationChannel(ch);
            }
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
