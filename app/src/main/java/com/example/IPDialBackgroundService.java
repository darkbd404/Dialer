package com.example;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

public class IPDialBackgroundService extends Service {

    public static final String ACTION_START = "com.example.BG_START";
    public static final String ACTION_STOP = "com.example.BG_STOP";
    private static final String CHANNEL = "sip_background";
    private static final int NOTIFICATION_ID = 4101;
    private Handler handler;
    private Runnable balanceTask;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;

    @Override public void onCreate() {
        super.onCreate();
        handler = new Handler(Looper.getMainLooper());
        createChannel();
        tryStartForeground();
        registerNetworkCallback();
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
                    // Network transition (e.g. Wi-Fi <-> Cellular)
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
                    .setSmallIcon(android.R.drawable.sym_action_call)
                    .setContentTitle("Salam Caller • SIP Active")
                    .setContentText(text)
                    .setContentIntent(pi)
                    .setOngoing(true)
                    .setCategory(Notification.CATEGORY_SERVICE)
                    .build();
        } else {
            return new Notification.Builder(this)
                    .setSmallIcon(android.R.drawable.sym_action_call)
                    .setContentTitle("Salam Caller • SIP Active")
                    .setContentText(text)
                    .setContentIntent(pi)
                    .setOngoing(true)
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
