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
    private static final String ONGOING_CHANNEL_ID = "ongoing_sip_calls_v1";
    private static final String MISSED_CHANNEL_ID = "missed_calls_v1";
    private static final int INCOMING_NOTIFICATION_ID = 4301;
    private static final int INCOMING_TAG_NOTIFICATION_ID = 4305;
    private static final int ONGOING_NOTIFICATION_ID = 4310;
    private static final int MISSED_NOTIFICATION_BASE_ID = 4400;

    private static boolean canPostNotifications(Context c) {
        if (Build.VERSION.SDK_INT >= 33) {
            return c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    public static void showOngoingCallNotification(
            Context c,
            String callerNumber,
            String callerName,
            String statusText,
            boolean isConnected,
            long connectedSinceMs,
            boolean isMuted,
            boolean isSpeaker,
            boolean isMediaActive
    ) {
        if (c == null || !canPostNotifications(c)) return;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (nm.getNotificationChannel(ONGOING_CHANNEL_ID) == null) {
                    NotificationChannel ch = new NotificationChannel(
                            ONGOING_CHANNEL_ID,
                            "Active SIP Calls",
                            NotificationManager.IMPORTANCE_DEFAULT
                    );
                    ch.setDescription("Persistent status bar notification to return to an active call");
                    ch.setSound(null, null);
                    ch.enableVibration(false);
                    ch.setShowBadge(false);
                    ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
                    nm.createNotificationChannel(ch);
                }
            }

            String cleanName = IPDialContactReader.sanitizeName(callerName);
            boolean hasNum = !IPDialContactReader.isPlaceholderUnknown(callerNumber);
            String cleanNum = hasNum ? callerNumber.trim() : "";
            String displayTitle = !cleanName.isEmpty() ? cleanName : (!cleanNum.isEmpty() ? cleanNum : "SIP Call");

            StringBuilder sub = new StringBuilder();
            if (isConnected) {
                sub.append(isMediaActive ? "HD Video / Screen" : "HD Clear Voice");
                if (isMuted) sub.append(" • Muted");
                if (isSpeaker) sub.append(" • Speaker");
            } else {
                sub.append((statusText != null && !statusText.trim().isEmpty()) ? statusText.trim() : "Calling via SIP...");
            }
            sub.append(" • Tap to return to call");

            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT |
                    (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);

            Intent returnIntent = new Intent(c, MainActivity.class);
            returnIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            returnIntent.putExtra("incoming_action", "RETURN_TO_CALL");
            PendingIntent returnPi = PendingIntent.getActivity(c, 4310, returnIntent, piFlags);

            Intent muteIntent = new Intent(c, MainActivity.class);
            muteIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            muteIntent.putExtra("incoming_action", "TOGGLE_MUTE");
            PendingIntent mutePi = PendingIntent.getActivity(c, 4311, muteIntent, piFlags);

            Intent hangupIntent = new Intent(c, MainActivity.class);
            hangupIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            hangupIntent.putExtra("incoming_action", "HANGUP");
            PendingIntent hangupPi = PendingIntent.getActivity(c, 4312, hangupIntent, piFlags);

            NotificationCompat.Builder b = new NotificationCompat.Builder(c, ONGOING_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_call)
                    .setColor(0xFF0F9D58)
                    .setColorized(true)
                    .setContentTitle((isConnected ? "Ongoing Call • " : "Calling • ") + displayTitle)
                    .setContentText(sub.toString())
                    .setSubText(!cleanNum.isEmpty() && !cleanNum.equalsIgnoreCase(displayTitle) ? cleanNum : "Salam Caller")
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .setOnlyAlertOnce(true)
                    .setShowWhen(isConnected && connectedSinceMs > 0L)
                    .setUsesChronometer(isConnected && connectedSinceMs > 0L)
                    .setWhen(isConnected && connectedSinceMs > 0L ? connectedSinceMs : System.currentTimeMillis())
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_CALL)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(returnPi)
                    .addAction(android.R.drawable.sym_action_call, "Open", returnPi)
                    .addAction(android.R.drawable.ic_btn_speak_now, isMuted ? "Unmute" : "Mute", mutePi)
                    .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Hang Up", hangupPi);

            nm.notify(ONGOING_NOTIFICATION_ID, b.build());
        } catch (Throwable e) {
            Log.e(TAG, "Failed ongoing call notification", e);
        }
    }

    public static void cancelOngoingCallNotification(Context c) {
        if (c == null) return;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(ONGOING_NOTIFICATION_ID);
        } catch (Throwable ignored) {}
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
            fullScreenIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            fullScreenIntent.putExtra("caller", numberSub);
            fullScreenIntent.putExtra("incoming_action", "OPEN");
            PendingIntent fullScreenPi = PendingIntent.getActivity(c, 4301, fullScreenIntent, piFlags);

            Intent answerIntent = new Intent(c, MainActivity.class);
            answerIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            answerIntent.putExtra("caller", numberSub);
            answerIntent.putExtra("incoming_action", "ANSWER");
            PendingIntent answerPi = PendingIntent.getActivity(c, 4302, answerIntent, piFlags);

            Intent rejectIntent = new Intent(c, MainActivity.class);
            rejectIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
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

    public static void showIncomingTagCallNotification(
            Context c,
            String callId,
            String callerTag,
            String callerDisplay,
            boolean lowData
    ) {
        if (c == null || !canPostNotifications(c)) return;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            // Briefly wake screen if phone is asleep so full-screen call ring appears immediately
            try {
                android.os.PowerManager pm = (android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE);
                if (pm != null && !pm.isInteractive()) {
                    @SuppressWarnings("deprecation")
                    android.os.PowerManager.WakeLock wl = pm.newWakeLock(
                            android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                                    | android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP
                                    | android.os.PowerManager.ON_AFTER_RELEASE,
                            "SalamCaller:IncomingTagCall"
                    );
                    wl.acquire(6000L);
                }
            } catch (Throwable ignored) {}

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = new NotificationChannel(
                        INCOMING_CHANNEL_ID,
                        "Incoming SIP Calls",
                        NotificationManager.IMPORTANCE_HIGH
                );
                ch.setDescription("High-priority alerts for incoming SIP & @Tag voice calls");
                ch.enableVibration(true);
                ch.setVibrationPattern(new long[]{0L, 400L, 250L, 400L, 250L, 400L});
                ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
                ch.setSound(null, null);
                nm.createNotificationChannel(ch);
            }

            String cleanTag = callerTag == null ? "" : callerTag.trim().replaceFirst("^@", "");
            String tagLabel = cleanTag.isEmpty() ? "@salam_user" : ("@" + cleanTag);
            String titleName = (callerDisplay != null && !callerDisplay.trim().isEmpty())
                    ? callerDisplay.trim()
                    : tagLabel;
            String modeSub = lowData
                    ? (tagLabel + " • Low-Data Voice Call (No number shared)")
                    : (tagLabel + " • HD @Tag Voice Call (No number shared)");

            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT |
                    (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);

            Intent fullScreenIntent = new Intent(c, MainActivity.class);
            fullScreenIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            fullScreenIntent.putExtra("tag_call_action", "OPEN");
            fullScreenIntent.putExtra("tag_call_id", callId);
            fullScreenIntent.putExtra("tag_caller_handle", cleanTag);
            fullScreenIntent.putExtra("tag_caller_display", titleName);
            fullScreenIntent.putExtra("tag_call_low_data", lowData);
            PendingIntent fullScreenPi = PendingIntent.getActivity(c, 4305, fullScreenIntent, piFlags);

            Intent answerIntent = new Intent(c, MainActivity.class);
            answerIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            answerIntent.putExtra("tag_call_action", "ANSWER");
            answerIntent.putExtra("tag_call_id", callId);
            answerIntent.putExtra("tag_caller_handle", cleanTag);
            answerIntent.putExtra("tag_caller_display", titleName);
            answerIntent.putExtra("tag_call_low_data", lowData);
            PendingIntent answerPi = PendingIntent.getActivity(c, 4306, answerIntent, piFlags);

            Intent rejectIntent = new Intent(c, MainActivity.class);
            rejectIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            rejectIntent.putExtra("tag_call_action", "REJECT");
            rejectIntent.putExtra("tag_call_id", callId);
            rejectIntent.putExtra("tag_caller_handle", cleanTag);
            PendingIntent rejectPi = PendingIntent.getActivity(c, 4307, rejectIntent, piFlags);

            NotificationCompat.Builder b = new NotificationCompat.Builder(c, INCOMING_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_call)
                    .setColor(0xFF00838F)
                    .setColorized(true)
                    .setContentTitle("Incoming @Tag Call • " + titleName)
                    .setContentText(modeSub)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(titleName + "\n" + modeSub))
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .setVibrate(new long[]{0L, 400L, 250L, 400L})
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setCategory(NotificationCompat.CATEGORY_CALL)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(fullScreenPi)
                    .setFullScreenIntent(fullScreenPi, true)
                    .addAction(android.R.drawable.sym_action_call, "Answer", answerPi)
                    .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Decline", rejectPi);

            nm.notify(INCOMING_TAG_NOTIFICATION_ID, b.build());
        } catch (Throwable e) {
            Log.e(TAG, "Failed incoming @tag call notification", e);
        }
    }

    public static void cancelIncomingTagCallNotification(Context c) {
        if (c == null) return;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(INCOMING_TAG_NOTIFICATION_ID);
        } catch (Throwable ignored) {}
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
            String channelId = "incoming_sip_messages_v3_" + soundKey;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // Clean up older muted v2 channels if present
                try {
                    for (NotificationChannel existing : nm.getNotificationChannels()) {
                        String id = existing.getId();
                        if (id != null && id.startsWith("incoming_sip_messages_v2_")) {
                            nm.deleteNotificationChannel(id);
                        }
                    }
                } catch (Exception ignored) {}
                ensureCustomNotificationChannel(
                        c,
                        nm,
                        channelId,
                        "incoming_sip_messages_v3_",
                        "Free P2P Messages",
                        "High-priority sound alerts for incoming Salam Caller app-to-app P2P messages"
                );
            }

            String cleanSenderName = IPDialContactReader.sanitizeName(senderName);
            String cleanNum = (senderNumber == null) ? "" : senderNumber.trim();
            String displaySender = !cleanSenderName.isEmpty()
                    ? cleanSenderName
                    : (cleanNum.isEmpty() ? "Salam Caller User" : cleanNum);
            String title = "Free P2P • " + displaySender;
            String bodyText = messageBody == null ? "" : messageBody.trim();
            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT |
                    (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
            Intent open = new Intent(c, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            open.putExtra("open_tab", 3);
            if (!cleanNum.isEmpty()) {
                open.putExtra("peer_number", cleanNum);
            }
            PendingIntent pi = PendingIntent.getActivity(
                    c,
                    4501 + Math.abs(cleanNum.hashCode() % 40),
                    open,
                    piFlags
            );

            Uri soundUri = IPDialSoundManager.getNotificationChannelSoundUri(c);
            NotificationCompat.Builder b = new NotificationCompat.Builder(c, channelId)
                    .setSmallIcon(R.drawable.ic_stat_message)
                    .setColor(0xFF10B981)
                    .setColorized(false)
                    .setContentTitle(title)
                    .setSubText("Salam Caller P2P")
                    .setContentText(bodyText)
                    .setTicker(displaySender + ": " + bodyText)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(bodyText))
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(false)
                    .setShowWhen(true)
                    .setWhen(System.currentTimeMillis())
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setVibrate(new long[]{0L, 220L, 120L, 220L})
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                    .setContentIntent(pi);
            if (soundUri != null) {
                b.setSound(soundUri);
            }

            int notifId = 4500 + (int) (System.currentTimeMillis() % 50);
            nm.notify(notifId, b.build());
        } catch (Exception e) {
            Log.e(TAG, "Failed message notification", e);
        }
    }

    public static void showAdminChatReplyNotification(Context c, long msgId, String senderName, String messageBody) {
        if (c == null || !canPostNotifications(c)) return;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            String soundKey = IPDialSoundManager.getNotificationSoundChannelKey(c);
            String channelId = "live_chat_admin_v1_" + soundKey;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ensureCustomNotificationChannel(
                        c,
                        nm,
                        channelId,
                        "live_chat_admin_v1_",
                        "Admin Live Chat Replies",
                        "Instant sound & status-bar alerts when Admin replies in Live Chat"
                );
            }

            String cleanSender = (senderName == null || senderName.trim().isEmpty()) ? "Admin Support" : senderName.trim();
            String bodyText = (messageBody == null || messageBody.trim().isEmpty())
                    ? "Admin sent you an attachment. Tap to open Live Chat."
                    : messageBody.trim();
            String title = "Admin Reply • " + cleanSender;

            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT |
                    (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
            Intent open = new Intent(c, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            open.putExtra("open_tab", 4);
            open.putExtra("open_live_chat", true);
            PendingIntent pi = PendingIntent.getActivity(
                    c,
                    4801 + (int) (Math.abs(msgId) % 40),
                    open,
                    piFlags
            );

            Uri soundUri = IPDialSoundManager.getNotificationChannelSoundUri(c);
            NotificationCompat.Builder b = new NotificationCompat.Builder(c, channelId)
                    .setSmallIcon(R.drawable.ic_stat_message)
                    .setColor(0xFF0B57D0)
                    .setColorized(false)
                    .setContentTitle(title)
                    .setSubText("Live Support Chat")
                    .setContentText(bodyText)
                    .setTicker(title + ": " + bodyText)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(bodyText))
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(false)
                    .setShowWhen(true)
                    .setWhen(System.currentTimeMillis())
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setVibrate(new long[]{0L, 220L, 120L, 220L})
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                    .setContentIntent(pi);
            if (soundUri != null) {
                b.setSound(soundUri);
            }

            int notifId = 4800 + (int) (Math.abs(msgId) % 50);
            nm.notify(notifId, b.build());
        } catch (Exception e) {
            Log.e(TAG, "Failed admin chat reply notification", e);
        }
    }

    public static void showAdminPushNotification(
            Context c,
            int adminNotifId,
            String title,
            String message,
            String actionUrl
    ) {
        showAdminPushNotification(c, adminNotifId, title, message, actionUrl, "");
    }

    public static void showAdminPushNotification(
            final Context c,
            final int adminNotifId,
            final String title,
            final String message,
            final String actionUrl,
            final String imageUrl
    ) {
        if (c == null || !canPostNotifications(c)) return;
        final String safeImg = IPDialRemoteConfigManager.sanitizeHttpUrl(imageUrl);
        if (!safeImg.isEmpty() && android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            final Context appCtx = c.getApplicationContext();
            new Thread(new Runnable() {
                @Override public void run() {
                    showAdminPushNotificationInternal(appCtx, adminNotifId, title, message, actionUrl, safeImg);
                }
            }, "SC-NOTIF-IMG").start();
            return;
        }
        showAdminPushNotificationInternal(c, adminNotifId, title, message, actionUrl, safeImg);
    }

    private static void showAdminPushNotificationInternal(
            Context c,
            int adminNotifId,
            String title,
            String message,
            String actionUrl,
            String safeImg
    ) {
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

            android.graphics.Bitmap bannerBmp = safeImg.isEmpty() ? null : downloadNotificationBitmap(safeImg);

            NotificationCompat.Builder b = new NotificationCompat.Builder(c, channelId)
                    .setSmallIcon(R.drawable.ic_stat_message)
                    .setColor(0xFF0B57D0)
                    .setColorized(false)
                    .setContentTitle(finalTitle)
                    .setContentText(finalMsg)
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(pi);

            if (bannerBmp != null) {
                b.setLargeIcon(bannerBmp)
                        .setStyle(new NotificationCompat.BigPictureStyle()
                                .bigPicture(bannerBmp)
                                .bigLargeIcon((android.graphics.Bitmap) null)
                                .setBigContentTitle(finalTitle)
                                .setSummaryText(finalMsg));
            } else {
                b.setStyle(new NotificationCompat.BigTextStyle().bigText(finalMsg));
            }

            nm.notify(4600 + Math.abs(adminNotifId % 90), b.build());
        } catch (Exception e) {
            Log.e(TAG, "Failed admin notification", e);
        }
    }

    private static android.graphics.Bitmap downloadNotificationBitmap(String urlStr) {
        java.net.HttpURLConnection conn = null;
        try {
            java.net.URL u = new java.net.URL(urlStr);
            String scheme = u.getProtocol();
            if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)) return null;
            conn = (java.net.HttpURLConnection) u.openConnection();
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(7000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "SalamCaller/4.1 Android");
            if (conn.getResponseCode() < 200 || conn.getResponseCode() >= 300) return null;
            try (java.io.InputStream is = conn.getInputStream();
                 java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream()) {
                byte[] buf = new byte[8192];
                int n;
                int total = 0;
                while ((n = is.read(buf)) != -1) {
                    total += n;
                    if (total > 5 * 1024 * 1024) return null;
                    baos.write(buf, 0, n);
                }
                byte[] bytes = baos.toByteArray();
                android.graphics.BitmapFactory.Options bounds = new android.graphics.BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
                int sample = 1;
                while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) {
                    sample *= 2;
                }
                android.graphics.BitmapFactory.Options opts = new android.graphics.BitmapFactory.Options();
                opts.inSampleSize = sample;
                return android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
            }
        } catch (Exception ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static void showAppUpdateNotification(
            Context c,
            String versionName,
            String title,
            String message
    ) {
        if (c == null || !canPostNotifications(c)) return;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            String soundKey = IPDialSoundManager.getNotificationSoundChannelKey(c);
            String channelId = "app_updates_v1_" + soundKey;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ensureCustomNotificationChannel(
                        c,
                        nm,
                        channelId,
                        "app_updates_v1_",
                        "App Updates",
                        "Optional notifications when a new Salam Caller update is available"
                );
            }

            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT |
                    (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
            Intent open = new Intent(c, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            open.putExtra("open_update_dialog", true);
            PendingIntent pi = PendingIntent.getActivity(c, 4701, open, piFlags);

            String verLabel = (versionName != null && !versionName.trim().isEmpty()) ? ("v" + versionName.trim()) : "";
            String finalTitle = (title == null || title.trim().isEmpty())
                    ? ("Update Available" + (verLabel.isEmpty() ? "" : " (" + verLabel + ")"))
                    : title.trim();
            String finalMsg = (message == null || message.trim().isEmpty())
                    ? "Tap to view and install the latest version inside the app whenever you're ready."
                    : message.trim();

            NotificationCompat.Builder b = new NotificationCompat.Builder(c, channelId)
                    .setSmallIcon(R.drawable.ic_stat_call)
                    .setColor(0xFF10B981)
                    .setColorized(false)
                    .setContentTitle(finalTitle)
                    .setContentText(finalMsg)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(finalMsg))
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(pi);

            nm.notify(4701, b.build());
        } catch (Exception e) {
            Log.e(TAG, "Failed update notification", e);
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
        ch.setShowBadge(true);
        ch.enableLights(true);
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[]{0L, 220L, 120L, 220L});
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
