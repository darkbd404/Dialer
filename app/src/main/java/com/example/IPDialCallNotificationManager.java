package com.example;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;

public final class IPDialCallNotificationManager {

    private static final String TAG = "SALAM_NOTIFY";
    private static final String INCOMING_CHANNEL_ID = "incoming_sip_calls_v3";
    private static final String MISSED_CHANNEL_ID = "missed_calls_v1";
    private static final int INCOMING_NOTIFICATION_ID = 4301;
    private static final int MISSED_NOTIFICATION_BASE_ID = 4400;

    private static boolean canPostNotifications(Context c) {
        if (Build.VERSION.SDK_INT >= 33) {
            return c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    public static void showIncomingCallNotification(Context c, String callerNumber, String callerName) {
        if (c == null || !canPostNotifications(c)) return;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = new NotificationChannel(
                        INCOMING_CHANNEL_ID,
                        "Incoming SIP Calls",
                        NotificationManager.IMPORTANCE_HIGH
                );
                ch.setDescription("High-priority alerts for incoming SIP & VoIP calls");
                ch.enableVibration(true);
                ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
                // Custom ringtone / admin preset playback is handled by IPDialSoundManager
                ch.setSound(null, null);
                nm.createNotificationChannel(ch);
            }

            String cleanName = IPDialContactReader.sanitizeName(callerName);
            boolean hasNum = !IPDialContactReader.isPlaceholderUnknown(callerNumber);
            String numberSub = hasNum ? callerNumber.trim() : "SIP Call";
            String displayTitle = !cleanName.isEmpty() ? cleanName : (hasNum ? callerNumber.trim() : "Private Number");

            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT |
                    (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);

            Intent fullScreenIntent = new Intent(c, MainActivity.class);
            fullScreenIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            fullScreenIntent.putExtra("caller", numberSub);
            fullScreenIntent.putExtra("incoming_action", "OPEN");
            PendingIntent fullScreenPi = PendingIntent.getActivity(c, 4301, fullScreenIntent, piFlags);

            Intent answerIntent = new Intent(c, MainActivity.class);
            answerIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            answerIntent.putExtra("caller", numberSub);
            answerIntent.putExtra("incoming_action", "ANSWER");
            PendingIntent answerPi = PendingIntent.getActivity(c, 4302, answerIntent, piFlags);

            Intent rejectIntent = new Intent(c, MainActivity.class);
            rejectIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            rejectIntent.putExtra("caller", numberSub);
            rejectIntent.putExtra("incoming_action", "REJECT");
            PendingIntent rejectPi = PendingIntent.getActivity(c, 4303, rejectIntent, piFlags);

            NotificationCompat.Builder b = new NotificationCompat.Builder(c, INCOMING_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_call)
                    .setColor(0xFF0B57D0)
                    .setColorized(false)
                    .setContentTitle("Incoming SIP Call • " + displayTitle)
                    .setContentText(numberSub)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(displayTitle + "\n" + numberSub))
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setCategory(NotificationCompat.CATEGORY_CALL)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(fullScreenPi)
                    .setFullScreenIntent(fullScreenPi, true)
                    .addAction(android.R.drawable.sym_action_call, "Answer", answerPi)
                    .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Decline", rejectPi);

            nm.notify(INCOMING_NOTIFICATION_ID, b.build());
        } catch (Exception e) {
            Log.e(TAG, "Failed incoming notification", e);
        }
    }

    public static void cancelIncomingCallNotification(Context c) {
        if (c == null) return;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(INCOMING_NOTIFICATION_ID);
        } catch (Exception ignored) {}
    }

    public static void showMissedCallNotification(Context c, String callerName, String number, String channelLabel) {
        if (c == null || !canPostNotifications(c)) return;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = new NotificationChannel(
                        MISSED_CHANNEL_ID,
                        "Missed Calls",
                        NotificationManager.IMPORTANCE_DEFAULT
                );
                ch.setDescription("Alerts when an incoming SIM or SIP call is missed");
                nm.createNotificationChannel(ch);
            }

            String cleanName = IPDialContactReader.sanitizeName(callerName);
            String cleanNum = IPDialContactReader.isPlaceholderUnknown(number) ? "Private Number" : number.trim();
            String display = (!cleanName.isEmpty() && !cleanName.equalsIgnoreCase(cleanNum))
                    ? (cleanName + " (" + cleanNum + ")")
                    : (!cleanName.isEmpty() ? cleanName : cleanNum);

            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT |
                    (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
            Intent open = new Intent(c, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            open.putExtra("open_tab", 0);
            PendingIntent pi = PendingIntent.getActivity(c, 4401, open, piFlags);

            NotificationCompat.Builder b = new NotificationCompat.Builder(c, MISSED_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_missed)
                    .setColor(0xFFD93025)
                    .setColorized(false)
                    .setContentTitle("Missed Call (" + (channelLabel == null ? "SIP" : channelLabel) + ")")
                    .setContentText(display)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(display))
                    .setAutoCancel(true)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setCategory(NotificationCompat.CATEGORY_MISSED_CALL)
                    .setContentIntent(pi);

            int notifId = MISSED_NOTIFICATION_BASE_ID + (int) (System.currentTimeMillis() % 50);
            nm.notify(notifId, b.build());
        } catch (Exception e) {
            Log.e(TAG, "Failed missed notification", e);
        }
    }

    public static void showIncomingMessageNotification(Context c, String senderName, String senderNumber, String messageBody) {
        if (c == null || !canPostNotifications(c)) return;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            String soundKey = IPDialSoundManager.getNotificationSoundChannelKey(c);
            String channelId = "incoming_sip_messages_v2_" + soundKey;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ensureCustomNotificationChannel(
                        c,
                        nm,
                        channelId,
                        "incoming_sip_messages_v2_",
                        "SIP Messages",
                        "Incoming free app-to-app SIP messages"
                );
            }

            String cleanSenderName = IPDialContactReader.sanitizeName(senderName);
            String title = !cleanSenderName.isEmpty()
                    ? cleanSenderName + " (SIP)"
                    : ((senderNumber == null || senderNumber.trim().isEmpty()) ? "SIP Message" : senderNumber.trim());
            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT |
                    (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
            Intent open = new Intent(c, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            open.putExtra("open_tab", 3);
            PendingIntent pi = PendingIntent.getActivity(c, 4501, open, piFlags);

            NotificationCompat.Builder b = new NotificationCompat.Builder(c, channelId)
                    .setSmallIcon(R.drawable.ic_stat_message)
                    .setColor(0xFF0B57D0)
                    .setColorized(false)
                    .setContentTitle(title)
                    .setContentText(messageBody == null ? "" : messageBody)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(messageBody == null ? "" : messageBody))
                    .setAutoCancel(true)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                    .setContentIntent(pi);

            int notifId = 4500 + (int) (System.currentTimeMillis() % 50);
            nm.notify(notifId, b.build());
        } catch (Exception e) {
            Log.e(TAG, "Failed message notification", e);
        }
    }

    public static void showAdminPushNotification(
            Context c,
            int adminNotifId,
            String title,
            String message,
            String actionUrl
    ) {
        if (c == null || !canPostNotifications(c)) return;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            String soundKey = IPDialSoundManager.getNotificationSoundChannelKey(c);
            String channelId = "admin_announcements_v2_" + soundKey;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ensureCustomNotificationChannel(
                        c,
                        nm,
                        channelId,
                        "admin_announcements_v2_",
                        "App Announcements",
                        "Important announcements and alerts from Salam Caller Admin"
                );
            }

            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT |
                    (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);

            String safeUrl = IPDialRemoteConfigManager.sanitizeHttpUrl(actionUrl);
            Intent targetIntent;
            if (!safeUrl.isEmpty()) {
                targetIntent = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(safeUrl));
                targetIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            } else {
                targetIntent = new Intent(c, MainActivity.class);
                targetIntent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            }
            PendingIntent pi = PendingIntent.getActivity(c, 4600 + (adminNotifId % 100), targetIntent, piFlags);

            String finalTitle = (title == null || title.trim().isEmpty()) ? "Salam Caller Notice" : title.trim();
            String finalMsg = message == null ? "" : message.trim();

            NotificationCompat.Builder b = new NotificationCompat.Builder(c, channelId)
                    .setSmallIcon(R.drawable.ic_stat_message)
                    .setColor(0xFF0B57D0)
                    .setColorized(false)
                    .setContentTitle(finalTitle)
                    .setContentText(finalMsg)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(finalMsg))
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(pi);

            nm.notify(4600 + Math.abs(adminNotifId % 90), b.build());
        } catch (Exception e) {
            Log.e(TAG, "Failed admin notification", e);
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.O)
    private static void ensureCustomNotificationChannel(
            Context c,
            NotificationManager nm,
            String activeChannelId,
            String prefix,
            String name,
            String description
    ) {
        try {
            for (NotificationChannel existing : nm.getNotificationChannels()) {
                String id = existing.getId();
                if (id != null && id.startsWith(prefix) && !id.equals(activeChannelId)) {
                    nm.deleteNotificationChannel(id);
                }
            }
        } catch (Exception ignored) {}

        NotificationChannel ch = new NotificationChannel(activeChannelId, name, NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription(description);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        Uri soundUri = IPDialSoundManager.getNotificationChannelSoundUri(c);
        if (soundUri != null) {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            ch.setSound(soundUri, attrs);
        } else {
            ch.setSound(null, null);
        }
        nm.createNotificationChannel(ch);
    }

    private IPDialCallNotificationManager() {}
}
