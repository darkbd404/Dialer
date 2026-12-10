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
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.widget.RemoteViews;

import androidx.core.app.NotificationCompat;

public final class IPDialCallNotificationManager {

    private static final String TAG = "SALAM_NOTIFY";
    private static final String INCOMING_CHANNEL_ID = "incoming_sip_calls_v3";
    private static final String ONGOING_CHANNEL_ID = "ongoing_sip_calls_v1";
    private static final String MISSED_CHANNEL_ID = "missed_calls_v1";
    private static final int INCOMING_NOTIFICATION_ID = 4301;
    private static final int INCOMING_TAG_NOTIFICATION_ID = 4305;
    private static final int INCOMING_SIM_NOTIFICATION_ID = 4308;
    private static final int ONGOING_NOTIFICATION_ID = 4310;
    private static final int MISSED_NOTIFICATION_BASE_ID = 4400;
    private static final int UPDATE_NOTIFICATION_ID = 4701;
    private static final int MAINTENANCE_NOTIFICATION_ID = 4702;
    private static final int API_STATUS_NOTIFICATION_ID = 4703;

    private static final okhttp3.OkHttpClient IMAGE_CLIENT = new okhttp3.OkHttpClient.Builder()
            .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build();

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
        showOngoingCallNotification(
                c, callerNumber, callerName, statusText,
                isConnected, connectedSinceMs, isMuted, isSpeaker, isMediaActive, false
        );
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
            boolean isMediaActive,
            boolean isSimCall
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

            RemoteViews compactRv = new RemoteViews(c.getPackageName(), R.layout.notif_ongoing_call_compact);
            RemoteViews expandedRv = new RemoteViews(c.getPackageName(), R.layout.notif_ongoing_call_expanded);

            String compactTitle = (isConnected ? "" : "Calling • ") + displayTitle;
            String compactSub = isConnected
                    ? ((isSimCall ? "Mobile Carrier Voice" : (isMediaActive ? "HD Video/Screen" : "HD Clear Voice"))
                            + (isMuted ? " • Muted" : "")
                            + (isSpeaker ? " • Speaker" : ""))
                    : ((statusText != null && !statusText.trim().isEmpty())
                            ? statusText.trim()
                            : (isSimCall ? "Dialing via SIM..." : "Dialing via SIP..."));
            String expBadge = isSimCall
                    ? (isConnected ? "SIM VOICE ACTIVE" : "DIALING SIM")
                    : (isMediaActive ? "HD VIDEO / SCREEN" : (isConnected ? "HD VOICE ACTIVE" : "DIALING SIP"));
            String expSub = (!cleanNum.isEmpty() && !cleanNum.equalsIgnoreCase(displayTitle) ? cleanNum + " • " : "")
                    + (isConnected ? "Tap Open to return to call" : (isSimCall ? "Connecting carrier voice..." : "Establishing encrypted HD audio..."));

            compactRv.setTextViewText(R.id.notif_ongoing_compact_title, compactTitle);
            compactRv.setTextViewText(R.id.notif_ongoing_compact_subtitle, compactSub);
            expandedRv.setTextViewText(R.id.notif_ongoing_exp_badge, expBadge);
            expandedRv.setTextViewText(R.id.notif_ongoing_exp_title, displayTitle);
            expandedRv.setTextViewText(R.id.notif_ongoing_exp_subtitle, expSub);
            expandedRv.setTextViewText(R.id.notif_ongoing_exp_mute, isMuted ? "Unmute" : "Mute");

            if (isConnected && connectedSinceMs > 0L) {
                long elapsedMs = Math.max(0L, System.currentTimeMillis() - connectedSinceMs);
                long baseElapsed = SystemClock.elapsedRealtime() - elapsedMs;
                compactRv.setViewVisibility(R.id.notif_ongoing_compact_timer, View.VISIBLE);
                compactRv.setChronometer(R.id.notif_ongoing_compact_timer, baseElapsed, null, true);
                expandedRv.setViewVisibility(R.id.notif_ongoing_exp_timer, View.VISIBLE);
                expandedRv.setChronometer(R.id.notif_ongoing_exp_timer, baseElapsed, null, true);
            } else {
                compactRv.setViewVisibility(R.id.notif_ongoing_compact_timer, View.GONE);
                compactRv.setChronometer(R.id.notif_ongoing_compact_timer, SystemClock.elapsedRealtime(), null, false);
                expandedRv.setViewVisibility(R.id.notif_ongoing_exp_timer, View.GONE);
                expandedRv.setChronometer(R.id.notif_ongoing_exp_timer, SystemClock.elapsedRealtime(), null, false);
            }

            compactRv.setOnClickPendingIntent(R.id.notif_ongoing_compact_root, returnPi);
            compactRv.setOnClickPendingIntent(R.id.notif_ongoing_compact_hangup, hangupPi);
            expandedRv.setOnClickPendingIntent(R.id.notif_ongoing_expanded_root, returnPi);
            expandedRv.setOnClickPendingIntent(R.id.notif_ongoing_exp_open, returnPi);
            expandedRv.setOnClickPendingIntent(R.id.notif_ongoing_exp_mute, mutePi);
            expandedRv.setOnClickPendingIntent(R.id.notif_ongoing_exp_hangup, hangupPi);

            NotificationCompat.Builder b = new NotificationCompat.Builder(c, ONGOING_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_call)
                    .setColor(0xFF0F9D58)
                    .setColorized(false)
                    .setContentTitle((isConnected ? "Ongoing Call • " : "Calling • ") + displayTitle)
                    .setContentText(sub.toString())
                    .setSubText(!cleanNum.isEmpty() && !cleanNum.equalsIgnoreCase(displayTitle) ? cleanNum : "Salam Caller")
                    .setStyle(new NotificationCompat.DecoratedCustomViewStyle())
                    .setCustomContentView(compactRv)
                    .setCustomBigContentView(expandedRv)
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .setOnlyAlertOnce(true)
                    .setShowWhen(isConnected && connectedSinceMs > 0L)
                    .setUsesChronometer(isConnected && connectedSinceMs > 0L)
                    .setWhen(isConnected && connectedSinceMs > 0L ? connectedSinceMs : System.currentTimeMillis())
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_CALL)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(returnPi);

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

            RemoteViews compactRv = new RemoteViews(c.getPackageName(), R.layout.notif_incoming_call_compact);
            RemoteViews expandedRv = new RemoteViews(c.getPackageName(), R.layout.notif_incoming_call_expanded);

            compactRv.setTextViewText(R.id.notif_incoming_compact_title, displayTitle);
            compactRv.setTextViewText(R.id.notif_incoming_compact_subtitle, "Incoming SIP HD • " + numberSub);
            compactRv.setOnClickPendingIntent(R.id.notif_incoming_compact_root, fullScreenPi);
            compactRv.setOnClickPendingIntent(R.id.notif_incoming_compact_answer, answerPi);
            compactRv.setOnClickPendingIntent(R.id.notif_incoming_compact_decline, rejectPi);

            expandedRv.setTextViewText(R.id.notif_incoming_exp_badge, "INCOMING SIP HD CALL");
            expandedRv.setTextViewText(R.id.notif_incoming_exp_title, displayTitle);
            expandedRv.setTextViewText(R.id.notif_incoming_exp_subtitle, numberSub + " • Encrypted HD Voice");
            expandedRv.setOnClickPendingIntent(R.id.notif_incoming_expanded_root, fullScreenPi);
            expandedRv.setOnClickPendingIntent(R.id.notif_incoming_exp_answer, answerPi);
            expandedRv.setOnClickPendingIntent(R.id.notif_incoming_exp_decline, rejectPi);

            NotificationCompat.Builder b = new NotificationCompat.Builder(c, INCOMING_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_call)
                    .setColor(0xFF0B57D0)
                    .setColorized(false)
                    .setContentTitle("Incoming SIP Call • " + displayTitle)
                    .setContentText(numberSub)
                    .setStyle(new NotificationCompat.DecoratedCustomViewStyle())
                    .setCustomContentView(compactRv)
                    .setCustomBigContentView(expandedRv)
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setCategory(NotificationCompat.CATEGORY_CALL)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(fullScreenPi)
                    .setFullScreenIntent(fullScreenPi, true);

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

            RemoteViews compactRv = new RemoteViews(c.getPackageName(), R.layout.notif_incoming_call_compact);
            RemoteViews expandedRv = new RemoteViews(c.getPackageName(), R.layout.notif_incoming_call_expanded);

            compactRv.setInt(R.id.notif_incoming_compact_root, "setBackgroundResource", R.drawable.bg_notif_call_tag);
            expandedRv.setInt(R.id.notif_incoming_expanded_root, "setBackgroundResource", R.drawable.bg_notif_call_tag);

            compactRv.setTextViewText(R.id.notif_incoming_compact_title, titleName);
            compactRv.setTextViewText(R.id.notif_incoming_compact_subtitle, modeSub);
            compactRv.setOnClickPendingIntent(R.id.notif_incoming_compact_root, fullScreenPi);
            compactRv.setOnClickPendingIntent(R.id.notif_incoming_compact_answer, answerPi);
            compactRv.setOnClickPendingIntent(R.id.notif_incoming_compact_decline, rejectPi);

            expandedRv.setTextViewText(R.id.notif_incoming_exp_badge, lowData ? "LOW-DATA @TAG CALL" : "HD @TAG VOICE CALL");
            expandedRv.setTextViewText(R.id.notif_incoming_exp_title, titleName);
            expandedRv.setTextViewText(R.id.notif_incoming_exp_subtitle, modeSub);
            expandedRv.setOnClickPendingIntent(R.id.notif_incoming_expanded_root, fullScreenPi);
            expandedRv.setOnClickPendingIntent(R.id.notif_incoming_exp_answer, answerPi);
            expandedRv.setOnClickPendingIntent(R.id.notif_incoming_exp_decline, rejectPi);

            NotificationCompat.Builder b = new NotificationCompat.Builder(c, INCOMING_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_call)
                    .setColor(0xFF00838F)
                    .setColorized(false)
                    .setContentTitle("Incoming @Tag Call • " + titleName)
                    .setContentText(modeSub)
                    .setStyle(new NotificationCompat.DecoratedCustomViewStyle())
                    .setCustomContentView(compactRv)
                    .setCustomBigContentView(expandedRv)
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .setVibrate(new long[]{0L, 400L, 250L, 400L})
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setCategory(NotificationCompat.CATEGORY_CALL)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(fullScreenPi)
                    .setFullScreenIntent(fullScreenPi, true);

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

    public static void showIncomingSimCallNotification(Context c, String callerNumber, String callerName) {
        if (c == null || !canPostNotifications(c)) return;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            try {
                android.os.PowerManager pm = (android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE);
                if (pm != null && !pm.isInteractive()) {
                    @SuppressWarnings("deprecation")
                    android.os.PowerManager.WakeLock wl = pm.newWakeLock(
                            android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                                    | android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP
                                    | android.os.PowerManager.ON_AFTER_RELEASE,
                            "SalamCaller:IncomingSimCall"
                    );
                    wl.acquire(6000L);
                }
            } catch (Throwable ignored) {}

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = new NotificationChannel(
                        INCOMING_CHANNEL_ID,
                        "Incoming SIP & Carrier Calls",
                        NotificationManager.IMPORTANCE_HIGH
                );
                ch.setDescription("High-priority alerts for incoming SIM, SIP & @Tag calls");
                ch.enableVibration(true);
                ch.setVibrationPattern(new long[]{0L, 450L, 250L, 450L, 250L, 450L});
                ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
                ch.setSound(null, null);
                nm.createNotificationChannel(ch);
            }

            String cleanName = IPDialContactReader.sanitizeName(callerName);
            boolean hasNum = !IPDialContactReader.isPlaceholderUnknown(callerNumber);
            String numberSub = hasNum ? callerNumber.trim() : "Private Number";
            String displayTitle = !cleanName.isEmpty() ? cleanName : numberSub;

            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT |
                    (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);

            Intent fullScreenIntent = new Intent(c, MainActivity.class);
            fullScreenIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            fullScreenIntent.putExtra("caller", numberSub);
            fullScreenIntent.putExtra("incoming_action", "OPEN_SIM_CALL");
            PendingIntent fullScreenPi = PendingIntent.getActivity(c, 4308, fullScreenIntent, piFlags);

            Intent answerIntent = new Intent(c, MainActivity.class);
            answerIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            answerIntent.putExtra("caller", numberSub);
            answerIntent.putExtra("incoming_action", "ANSWER_SIM");
            PendingIntent answerPi = PendingIntent.getActivity(c, 4309, answerIntent, piFlags);

            Intent rejectIntent = new Intent(c, MainActivity.class);
            rejectIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            rejectIntent.putExtra("caller", numberSub);
            rejectIntent.putExtra("incoming_action", "REJECT_SIM");
            PendingIntent rejectPi = PendingIntent.getActivity(c, 4313, rejectIntent, piFlags);

            RemoteViews compactRv = new RemoteViews(c.getPackageName(), R.layout.notif_incoming_call_compact);
            RemoteViews expandedRv = new RemoteViews(c.getPackageName(), R.layout.notif_incoming_call_expanded);

            compactRv.setTextViewText(R.id.notif_incoming_compact_title, displayTitle);
            compactRv.setTextViewText(R.id.notif_incoming_compact_subtitle, "Incoming SIM Call • " + numberSub);
            compactRv.setOnClickPendingIntent(R.id.notif_incoming_compact_root, fullScreenPi);
            compactRv.setOnClickPendingIntent(R.id.notif_incoming_compact_answer, answerPi);
            compactRv.setOnClickPendingIntent(R.id.notif_incoming_compact_decline, rejectPi);

            expandedRv.setTextViewText(R.id.notif_incoming_exp_badge, "INCOMING SIM CALL");
            expandedRv.setTextViewText(R.id.notif_incoming_exp_title, displayTitle);
            expandedRv.setTextViewText(R.id.notif_incoming_exp_subtitle, numberSub + " • Mobile Carrier Voice");
            expandedRv.setOnClickPendingIntent(R.id.notif_incoming_expanded_root, fullScreenPi);
            expandedRv.setOnClickPendingIntent(R.id.notif_incoming_exp_answer, answerPi);
            expandedRv.setOnClickPendingIntent(R.id.notif_incoming_exp_decline, rejectPi);

            NotificationCompat.Builder b = new NotificationCompat.Builder(c, INCOMING_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_call)
                    .setColor(0xFF0F9D58)
                    .setColorized(false)
                    .setContentTitle("Incoming Call • " + displayTitle)
                    .setContentText(numberSub)
                    .setStyle(new NotificationCompat.DecoratedCustomViewStyle())
                    .setCustomContentView(compactRv)
                    .setCustomBigContentView(expandedRv)
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .setVibrate(new long[]{0L, 450L, 250L, 450L})
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setCategory(NotificationCompat.CATEGORY_CALL)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(fullScreenPi)
                    .setFullScreenIntent(fullScreenPi, true);

            nm.notify(INCOMING_SIM_NOTIFICATION_ID, b.build());
        } catch (Throwable e) {
            Log.e(TAG, "Failed incoming SIM call notification", e);
        }
    }

    public static void cancelIncomingSimCallNotification(Context c) {
        if (c == null) return;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(INCOMING_SIM_NOTIFICATION_ID);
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
                android.graphics.Bitmap thumbBmp = createNotificationThumb(bannerBmp);
                NotificationCompat.BigPictureStyle style = new NotificationCompat.BigPictureStyle()
                        .bigPicture(bannerBmp)
                        .bigLargeIcon((android.graphics.Bitmap) null)
                        .setBigContentTitle(finalTitle)
                        .setSummaryText(finalMsg);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    style.showBigPictureWhenCollapsed(true);
                }
                b.setLargeIcon(thumbBmp != null ? thumbBmp : bannerBmp)
                        .setStyle(style);
            } else {
                b.setStyle(new NotificationCompat.BigTextStyle().bigText(finalMsg));
            }

            nm.notify(4600 + Math.abs(adminNotifId % 90), b.build());
        } catch (Exception e) {
            Log.e(TAG, "Failed admin notification", e);
        }
    }

    private static String normalizeDirectImageUrl(String rawUrl) {
        String u = IPDialRemoteConfigManager.sanitizeHttpUrl(rawUrl);
        if (u.isEmpty()) return "";
        try {
            // Convert Google Drive view links into direct download links
            java.util.regex.Matcher gm = java.util.regex.Pattern
                    .compile("https?://drive\\.google\\.com/file/d/([a-zA-Z0-9_-]+)")
                    .matcher(u);
            if (gm.find()) {
                return "https://drive.google.com/uc?export=download&id=" + gm.group(1);
            }
            java.util.regex.Matcher gm2 = java.util.regex.Pattern
                    .compile("https?://drive\\.google\\.com/open\\?id=([a-zA-Z0-9_-]+)")
                    .matcher(u);
            if (gm2.find()) {
                return "https://drive.google.com/uc?export=download&id=" + gm2.group(1);
            }
            // Convert Dropbox preview links into direct file links
            if (u.contains("dropbox.com") && u.contains("dl=0")) {
                return u.replace("dl=0", "dl=1");
            }
        } catch (Exception ignored) {}
        return u;
    }

    private static android.graphics.Bitmap createNotificationThumb(android.graphics.Bitmap src) {
        if (src == null || src.isRecycled()) return null;
        try {
            int size = 144;
            int w = src.getWidth();
            int h = src.getHeight();
            if (w <= 0 || h <= 0) return null;
            int side = Math.min(w, h);
            int x = Math.max(0, (w - side) / 2);
            int y = Math.max(0, (h - side) / 2);
            android.graphics.Bitmap cropped = android.graphics.Bitmap.createBitmap(src, x, y, side, side);
            android.graphics.Bitmap scaled = android.graphics.Bitmap.createScaledBitmap(cropped, size, size, true);
            if (cropped != scaled && cropped != src) {
                cropped.recycle();
            }
            return scaled;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static android.graphics.Bitmap downloadNotificationBitmap(String urlStr) {
        String targetUrl = normalizeDirectImageUrl(urlStr);
        if (targetUrl.isEmpty()) return null;
        try {
            okhttp3.Request req = new okhttp3.Request.Builder()
                    .url(targetUrl)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) SalamCaller/4.2")
                    .header("Accept", "image/webp,image/png,image/jpeg,image/*;q=0.9,*/*;q=0.5")
                    .get()
                    .build();
            try (okhttp3.Response resp = IMAGE_CLIENT.newCall(req).execute()) {
                if (!resp.isSuccessful() || resp.body() == null) {
                    Log.w(TAG, "Notif image HTTP " + resp.code() + " for " + targetUrl);
                    return null;
                }
                String ctype = resp.header("Content-Type", "");
                if (ctype != null && ctype.toLowerCase(java.util.Locale.US).contains("text/html")) {
                    Log.w(TAG, "Notif image URL returned HTML instead of image: " + targetUrl);
                    return null;
                }
                byte[] bytes;
                try (java.io.InputStream is = resp.body().byteStream();
                     java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream()) {
                    byte[] buf = new byte[8192];
                    int n;
                    int total = 0;
                    while ((n = is.read(buf)) != -1) {
                        total += n;
                        if (total > 6 * 1024 * 1024) return null;
                        baos.write(buf, 0, n);
                    }
                    bytes = baos.toByteArray();
                }
                if (bytes.length < 24) return null;

                android.graphics.BitmapFactory.Options bounds = new android.graphics.BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

                // Keep bitmap well under Android's 1 MB Binder IPC limit (prevents silent drop on Android 12-16 / ColorOS)
                int maxW = 720;
                int maxH = 384;
                int sample = 1;
                while ((bounds.outWidth / (sample * 2)) >= maxW || (bounds.outHeight / (sample * 2)) >= maxH) {
                    sample *= 2;
                }
                android.graphics.BitmapFactory.Options opts = new android.graphics.BitmapFactory.Options();
                opts.inSampleSize = sample;
                opts.inPreferredConfig = android.graphics.Bitmap.Config.RGB_565;
                android.graphics.Bitmap decoded = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
                if (decoded == null) {
                    opts.inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888;
                    decoded = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
                }
                if (decoded == null) return null;

                int dw = decoded.getWidth();
                int dh = decoded.getHeight();
                if (dw > maxW || dh > maxH) {
                    float scale = Math.min((float) maxW / dw, (float) maxH / dh);
                    int tw = Math.max(1, Math.round(dw * scale));
                    int th = Math.max(1, Math.round(dh * scale));
                    android.graphics.Bitmap scaled = android.graphics.Bitmap.createScaledBitmap(decoded, tw, th, true);
                    if (scaled != decoded) {
                        decoded.recycle();
                    }
                    return scaled;
                }
                return decoded;
            }
        } catch (Throwable e) {
            Log.w(TAG, "Failed downloading notification image: " + e.getMessage());
            return null;
        }
    }

    public static void showAppUpdateNotification(
            Context c,
            String versionName,
            String title,
            String message
    ) {
        String cachedImg = c == null ? "" : IPDialToolsStore.getUpdateImageUrl(c);
        showAppUpdateNotification(c, versionName, title, message, cachedImg);
    }

    public static void showAppUpdateNotification(
            final Context c,
            final String versionName,
            final String title,
            final String message,
            final String imageUrl
    ) {
        if (c == null || !canPostNotifications(c)) return;
        final String safeImg = IPDialRemoteConfigManager.sanitizeHttpUrl(imageUrl);
        if (!safeImg.isEmpty() && android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            final Context appCtx = c.getApplicationContext();
            new Thread(new Runnable() {
                @Override public void run() {
                    showAppUpdateNotificationInternal(appCtx, versionName, title, message, safeImg);
                }
            }, "SC-UPD-IMG").start();
            return;
        }
        showAppUpdateNotificationInternal(c, versionName, title, message, safeImg);
    }

    private static void showAppUpdateNotificationInternal(
            Context c,
            String versionName,
            String title,
            String message,
            String safeImg
    ) {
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
            PendingIntent pi = PendingIntent.getActivity(c, UPDATE_NOTIFICATION_ID, open, piFlags);

            String verLabel = (versionName != null && !versionName.trim().isEmpty()) ? ("v" + versionName.trim()) : "";
            String finalTitle = (title == null || title.trim().isEmpty())
                    ? ("Update Available" + (verLabel.isEmpty() ? "" : " (" + verLabel + ")"))
                    : title.trim();
            String finalMsg = (message == null || message.trim().isEmpty())
                    ? "Tap to view and install the latest version inside the app whenever you're ready."
                    : message.trim();

            android.graphics.Bitmap bannerBmp = safeImg.isEmpty() ? null : downloadNotificationBitmap(safeImg);

            NotificationCompat.Builder b = new NotificationCompat.Builder(c, channelId)
                    .setSmallIcon(R.drawable.ic_stat_call)
                    .setColor(0xFF10B981)
                    .setColorized(false)
                    .setContentTitle(finalTitle)
                    .setContentText(finalMsg)
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(pi);

            if (bannerBmp != null) {
                android.graphics.Bitmap thumbBmp = createNotificationThumb(bannerBmp);
                NotificationCompat.BigPictureStyle style = new NotificationCompat.BigPictureStyle()
                        .bigPicture(bannerBmp)
                        .bigLargeIcon((android.graphics.Bitmap) null)
                        .setBigContentTitle(finalTitle)
                        .setSummaryText(finalMsg);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    style.showBigPictureWhenCollapsed(true);
                }
                b.setLargeIcon(thumbBmp != null ? thumbBmp : bannerBmp).setStyle(style);
            } else {
                b.setStyle(new NotificationCompat.BigTextStyle().bigText(finalMsg));
            }

            nm.notify(UPDATE_NOTIFICATION_ID, b.build());
        } catch (Exception e) {
            Log.e(TAG, "Failed update notification", e);
        }
    }

    public static void showMaintenanceNotification(
            final Context c,
            final String title,
            final String message,
            final String eta,
            final boolean blocking,
            final String imageUrl
    ) {
        if (c == null || !canPostNotifications(c)) return;
        final String safeImg = IPDialRemoteConfigManager.sanitizeHttpUrl(imageUrl);
        if (!safeImg.isEmpty() && android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            final Context appCtx = c.getApplicationContext();
            new Thread(new Runnable() {
                @Override public void run() {
                    showMaintenanceNotificationInternal(appCtx, title, message, eta, blocking, safeImg);
                }
            }, "SC-MAINT-IMG").start();
            return;
        }
        showMaintenanceNotificationInternal(c, title, message, eta, blocking, safeImg);
    }

    private static void showMaintenanceNotificationInternal(
            Context c,
            String title,
            String message,
            String eta,
            boolean blocking,
            String safeImg
    ) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            String soundKey = IPDialSoundManager.getNotificationSoundChannelKey(c);
            String channelId = "admin_announcements_v2_" + soundKey;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ensureCustomNotificationChannel(
                        c, nm, channelId, "admin_announcements_v2_",
                        "App Announcements",
                        "Important announcements and alerts from Salam Caller Admin"
                );
            }
            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT |
                    (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
            Intent open = new Intent(c, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(c, MAINTENANCE_NOTIFICATION_ID, open, piFlags);

            String baseTitle = (title == null || title.trim().isEmpty()) ? "App Maintenance" : title.trim();
            String finalTitle = blocking ? ("⚠️ " + baseTitle) : ("🛠️ " + baseTitle);
            String cleanMsg = (message == null || message.trim().isEmpty())
                    ? "Maintenance notice from Salam Caller Admin."
                    : message.trim();
            String finalMsg = (eta != null && !eta.trim().isEmpty())
                    ? (cleanMsg + " (ETA: " + eta.trim() + ")")
                    : cleanMsg;

            android.graphics.Bitmap bannerBmp = safeImg.isEmpty() ? null : downloadNotificationBitmap(safeImg);
            NotificationCompat.Builder b = new NotificationCompat.Builder(c, channelId)
                    .setSmallIcon(R.drawable.ic_stat_message)
                    .setColor(0xFFE37400)
                    .setContentTitle(finalTitle)
                    .setContentText(finalMsg)
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(pi);

            if (bannerBmp != null) {
                android.graphics.Bitmap thumbBmp = createNotificationThumb(bannerBmp);
                NotificationCompat.BigPictureStyle style = new NotificationCompat.BigPictureStyle()
                        .bigPicture(bannerBmp)
                        .bigLargeIcon((android.graphics.Bitmap) null)
                        .setBigContentTitle(finalTitle)
                        .setSummaryText(finalMsg);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    style.showBigPictureWhenCollapsed(true);
                }
                b.setLargeIcon(thumbBmp != null ? thumbBmp : bannerBmp).setStyle(style);
            } else {
                b.setStyle(new NotificationCompat.BigTextStyle().bigText(finalMsg));
            }
            nm.notify(MAINTENANCE_NOTIFICATION_ID, b.build());
        } catch (Exception e) {
            Log.e(TAG, "Failed maintenance notification", e);
        }
    }

    public static void showApiStatusNotification(Context c, String title, String message) {
        if (c == null || !canPostNotifications(c)) return;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            String soundKey = IPDialSoundManager.getNotificationSoundChannelKey(c);
            String channelId = "admin_announcements_v2_" + soundKey;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ensureCustomNotificationChannel(
                        c, nm, channelId, "admin_announcements_v2_",
                        "App Announcements",
                        "Important announcements and alerts from Salam Caller Admin"
                );
            }
            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT |
                    (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
            Intent open = new Intent(c, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(c, API_STATUS_NOTIFICATION_ID, open, piFlags);

            String finalTitle = (title == null || title.trim().isEmpty()) ? "Balance API Status Updated" : title.trim();
            String finalMsg = (message == null || message.trim().isEmpty()) ? "Admin updated Balance API access rules." : message.trim();

            NotificationCompat.Builder b = new NotificationCompat.Builder(c, channelId)
                    .setSmallIcon(R.drawable.ic_stat_message)
                    .setColor(0xFF0284C7)
                    .setContentTitle(finalTitle)
                    .setContentText(finalMsg)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(finalMsg))
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(pi);

            nm.notify(API_STATUS_NOTIFICATION_ID, b.build());
        } catch (Exception e) {
            Log.e(TAG, "Failed API status notification", e);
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
