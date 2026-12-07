package com.example;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Dedicated foreground service with foregroundServiceType="mediaProjection"
 * required by Android 14/15/16 strictly while active app-to-app screen sharing runs.
 *
 * Strictly fulfills the Android 12+ startForegroundService() contract so
 * ForegroundServiceDidNotStartInTimeException can never occur.
 */
public final class IPDialMediaProjectionService extends Service {

    public interface ReadyCallback {
        void onReady(boolean started);
    }

    private static final String TAG = "SALAM_SCREEN_FGS";
    private static final String CHANNEL_ID = "salam_screen_share_v2";
    private static final int NOTIFICATION_ID = 4208;
    public static final String ACTION_START = "com.example.MEDIA_PROJ_START";
    public static final String ACTION_STOP = "com.example.MEDIA_PROJ_STOP";
    public static final String EXTRA_PEER = "peer";

    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final AtomicBoolean startRequested = new AtomicBoolean(false);
    private static final AtomicBoolean foregroundStarted = new AtomicBoolean(false);
    private static final AtomicBoolean stopPending = new AtomicBoolean(false);
    private static final AtomicReference<ReadyCallback> pendingCallback = new AtomicReference<>(null);
    private static volatile Runnable pendingTimeoutTask = null;

    public static boolean isRunning() {
        return foregroundStarted.get();
    }

    public static void startForProjection(Context context, String peerLabel) {
        startForProjection(context, peerLabel, null);
    }

    public static void startForProjection(Context context, String peerLabel, final ReadyCallback callback) {
        if (context == null) {
            if (callback != null) MAIN_HANDLER.post(() -> callback.onReady(false));
            return;
        }
        final Context appCtx = context.getApplicationContext();
        stopPending.set(false);

        if (foregroundStarted.get()) {
            // Already running in foreground with mediaProjection type — refresh notification and fire callback.
            try {
                NotificationManager nm = (NotificationManager) appCtx.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) {
                    ensureChannel(nm);
                    nm.notify(NOTIFICATION_ID, buildNotificationStatic(appCtx, peerLabel));
                }
            } catch (Throwable ignored) {}
            if (callback != null) {
                MAIN_HANDLER.post(() -> callback.onReady(true));
            }
            return;
        }

        cancelPendingTimeout();
        pendingCallback.set(callback);
        startRequested.set(true);

        if (callback != null) {
            Runnable timeout = () -> {
                ReadyCallback cb = pendingCallback.getAndSet(null);
                if (cb != null) {
                    cb.onReady(foregroundStarted.get());
                }
            };
            pendingTimeoutTask = timeout;
            MAIN_HANDLER.postDelayed(timeout, 3500L);
        }

        Intent i = new Intent(appCtx, IPDialMediaProjectionService.class);
        i.setAction(ACTION_START);
        i.putExtra(EXTRA_PEER, peerLabel == null ? "" : peerLabel);
        try {
            ContextCompat.startForegroundService(appCtx, i);
        } catch (Throwable t) {
            Log.e(TAG, "startForegroundService failed", t);
            startRequested.set(false);
            foregroundStarted.set(false);
            stopPending.set(false);
            cancelPendingTimeout();
            ReadyCallback cb = pendingCallback.getAndSet(null);
            if (cb != null) {
                MAIN_HANDLER.post(() -> cb.onReady(false));
            }
        }
    }

    public static void stopProjection(Context context) {
        if (context == null) return;
        cancelPendingTimeout();
        ReadyCallback cb = pendingCallback.getAndSet(null);
        if (cb != null) {
            MAIN_HANDLER.post(() -> cb.onReady(false));
        }
        final Context appCtx = context.getApplicationContext();
        if (foregroundStarted.get()) {
            stopPending.set(false);
            try {
                appCtx.stopService(new Intent(appCtx, IPDialMediaProjectionService.class));
            } catch (Throwable ignored) {}
        } else if (startRequested.get()) {
            // Defer actual stop until onStartCommand completes startForeground() to avoid
            // ForegroundServiceDidNotStartInTimeException on Android 12–16.
            stopPending.set(true);
        }
    }

    private static void cancelPendingTimeout() {
        Runnable r = pendingTimeoutTask;
        pendingTimeoutTask = null;
        if (r != null) {
            MAIN_HANDLER.removeCallbacks(r);
        }
    }

    private static void dispatchReady(final boolean ok) {
        cancelPendingTimeout();
        final ReadyCallback cb = pendingCallback.getAndSet(null);
        if (cb != null) {
            MAIN_HANDLER.post(() -> {
                try {
                    cb.onReady(ok);
                } catch (Throwable ignored) {}
            });
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) ensureChannel(nm);
        } catch (Throwable ignored) {}
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_START;
        String peer = intent != null ? intent.getStringExtra(EXTRA_PEER) : "";

        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) {
            try { ensureChannel(nm); } catch (Throwable ignored) {}
        }
        Notification n = buildNotificationStatic(this, peer);

        boolean started = false;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            } else {
                startForeground(NOTIFICATION_ID, n);
            }
            started = true;
        } catch (Throwable t) {
            Log.e(TAG, "startForeground(MEDIA_PROJECTION) failed", t);
            // Last-resort fallback: call untyped startForeground on older Android so OS doesn't crash process
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                try {
                    startForeground(NOTIFICATION_ID, n);
                    started = true;
                } catch (Throwable ignored) {}
            }
        }

        if (!started) {
            foregroundStarted.set(false);
            startRequested.set(false);
            stopPending.set(false);
            dispatchReady(false);
            try { stopSelf(); } catch (Throwable ignored) {}
            return START_NOT_STICKY;
        }

        foregroundStarted.set(true);

        if (ACTION_STOP.equals(action) || stopPending.getAndSet(false)) {
            dispatchReady(false);
            stopForegroundCompat();
            foregroundStarted.set(false);
            startRequested.set(false);
            try { stopSelf(); } catch (Throwable ignored) {}
            return START_NOT_STICKY;
        }

        dispatchReady(true);
        return START_NOT_STICKY;
    }

    private void stopForegroundCompat() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE);
            } else {
                @SuppressWarnings("deprecation")
                boolean remove = true;
                stopForeground(remove);
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public void onDestroy() {
        stopForegroundCompat();
        foregroundStarted.set(false);
        startRequested.set(false);
        stopPending.set(false);
        dispatchReady(false);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private static void ensureChannel(NotificationManager nm) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID,
                        "Screen Sharing",
                        NotificationManager.IMPORTANCE_DEFAULT
                );
                ch.setDescription("Shown while sharing your screen in a Salam Caller session");
                ch.setSound(null, null);
                ch.enableVibration(false);
                ch.setShowBadge(false);
                ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
                nm.createNotificationChannel(ch);
            }
        }
    }

    private static Notification buildNotificationStatic(Context c, String peer) {
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            piFlags |= PendingIntent.FLAG_IMMUTABLE;
        }

        Intent openIntent = new Intent(c, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        openIntent.putExtra("incoming_action", "RETURN_TO_CALL");
        PendingIntent openPi = PendingIntent.getActivity(c, 4208, openIntent, piFlags);

        Intent stopIntent = new Intent(c, MainActivity.class);
        stopIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        stopIntent.putExtra("media_action", "STOP_SCREEN_SHARE");
        PendingIntent stopPi = PendingIntent.getActivity(c, 4209, stopIntent, piFlags);

        String subtitle = (peer != null && !peer.trim().isEmpty())
                ? "Sharing screen with " + peer.trim() + " • Tap to return"
                : "Live screen sharing active • Tap to return";

        return new NotificationCompat.Builder(c, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_call)
                .setColor(0xFF00ACC1)
                .setContentTitle("Salam Caller • Screen Share Live")
                .setContentText(subtitle)
                .setOngoing(true)
                .setAutoCancel(false)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(openPi)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop Share", stopPi)
                .build();
    }
}
