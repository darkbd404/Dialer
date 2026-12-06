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
import android.os.IBinder;

import androidx.core.app.NotificationCompat;

/**
 * Dedicated foreground service with foregroundServiceType="mediaProjection"
 * required by Android 14/15/16 strictly while active app-to-app screen sharing runs.
 */
public final class IPDialMediaProjectionService extends Service {

    private static final String CHANNEL_ID = "salam_screen_share";
    private static final int NOTIFICATION_ID = 4208;
    public static final String ACTION_START = "com.example.MEDIA_PROJ_START";
    public static final String ACTION_STOP = "com.example.MEDIA_PROJ_STOP";
    public static final String EXTRA_PEER = "peer";

    private static volatile boolean running = false;

    public static boolean isRunning() {
        return running;
    }

    public static void startForProjection(Context context, String peerLabel) {
        if (context == null) return;
        Intent i = new Intent(context, IPDialMediaProjectionService.class);
        i.setAction(ACTION_START);
        i.putExtra(EXTRA_PEER, peerLabel == null ? "" : peerLabel);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(i);
            } else {
                context.startService(i);
            }
        } catch (Exception ignored) {}
    }

    public static void stopProjection(Context context) {
        if (context == null) return;
        running = false;
        try {
            context.stopService(new Intent(context, IPDialMediaProjectionService.class));
        } catch (Exception ignored) {}
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            running = false;
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        String peer = intent != null ? intent.getStringExtra(EXTRA_PEER) : "";
        createChannel();
        Notification n = buildNotification(peer);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            } else {
                startForeground(NOTIFICATION_ID, n);
            }
            running = true;
        } catch (Exception ignored) {
            running = false;
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID,
                        "Screen Sharing",
                        NotificationManager.IMPORTANCE_LOW
                );
                ch.setDescription("Shown while sharing your screen in a Salam Caller session");
                ch.setSound(null, null);
                nm.createNotificationChannel(ch);
            }
        }
    }

    private Notification buildNotification(String peer) {
        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            piFlags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getActivity(this, 4208, openIntent, piFlags);

        String subtitle = (peer != null && !peer.trim().isEmpty())
                ? "Sharing screen with " + peer.trim() + " • Tap to return"
                : "Live screen sharing active • Tap to return";

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.presence_video_online)
                .setContentTitle("Salam Caller Screen Share")
                .setContentText(subtitle)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(pi)
                .build();
    }
}
