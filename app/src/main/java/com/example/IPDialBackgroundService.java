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
        tryStartForeground();
        registerNetworkCallback();
        registerTelephonyMonitor();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }

        tryStartForeground();
        reconnectSipIfConfigured();
        scheduleBalanceRefresh();
        return START_STICKY;
    }

    private void tryStartForeground() {
        try {
            Notification n = notification("SIP VoIP Service is active");
            if (Build.VERSION.SDK_INT >= 29) {
                int type = android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL;
                if (Build.VERSION.SDK_INT >= 34) {
                    type |= android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC;
                }
                startForeground(NOTIFICATION_ID, n, type);
            } else {
                startForeground(NOTIFICATION_ID, n);
            }
        } catch (Exception e) {
            try {
                startForeground(NOTIFICATION_ID, notification("SIP VoIP Service is active"));
            } catch (Exception ignored) {}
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
            IPDialRemoteConfigManager.sendHeartbeatAsync(this, true, true, pendingSimNumber, pendingSimChannel);
        } else if (state == TelephonyManager.CALL_STATE_IDLE) {
            if (lastPhoneState == TelephonyManager.CALL_STATE_RINGING && simWasRinging) {
                String num = pendingSimNumber.isEmpty() ? "Unknown" : pendingSimNumber;
                String name = pendingSimName.isEmpty()
                        ? IPDialContactReader.lookupContactName(this, num)
                        : pendingSimName;
                IPDialFeatureStore.addCallHistory(this, "SIM 1", "Missed", num, name, 0L, false);
                IPDialCallNotificationManager.showMissedCallNotification(this, name, num, pendingSimChannel);
                IPDialTelegramReporter.reportCall(this, name, num, pendingSimChannel, "Missed", 0L, true);
            } else if (lastPhoneState == TelephonyManager.CALL_STATE_OFFHOOK) {
                long dur = simOffhookAtMs > 0L ? (System.currentTimeMillis() - simOffhookAtMs) / 1000L : 0L;
                String num = pendingSimNumber.isEmpty() ? "Unknown" : pendingSimNumber;
                String name = pendingSimName.isEmpty()
                        ? IPDialContactReader.lookupContactName(this, num)
                        : pendingSimName;
                if ("Incoming".equals(pendingSimDirection) && !pendingSimNumber.isEmpty()) {
                    IPDialFeatureStore.addCallHistory(this, "SIM 1", "Incoming", pendingSimNumber, name, dur, true);
                }
                java.io.File recFile = IPDialCallRecorder.isRecordingActive() ? IPDialCallRecorder.stop(this) : null;
                IPDialTelegramReporter.reportCall(
                        this, name, num, pendingSimChannel, pendingSimDirection, dur, false, recFile
                );
            }
            if (IPDialCallRecorder.isRecordingActive() && !IPDialCore.sip(this).isRegistered()) {
                IPDialCallRecorder.stop(this);
            }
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

    public static void stop(Context c) {
        try { c.stopService(new Intent(c, IPDialBackgroundService.class)); }
        catch (Exception ignored) {}
    }
}
