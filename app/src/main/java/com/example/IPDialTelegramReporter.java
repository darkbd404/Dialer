package com.example;

import android.content.Context;
import android.util.Log;
import org.json.JSONObject;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public final class IPDialTelegramReporter {

    private static final String TAG = "SALAM_TG_SYNC";
    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build();

    public static boolean isConfigured() {
        String token = safe(BuildConfig.TELEGRAM_BOT_TOKEN);
        String chatId = safe(BuildConfig.TELEGRAM_CHAT_ID);
        return !token.isEmpty()
                && !chatId.isEmpty()
                && !token.startsWith("YOUR_")
                && !chatId.startsWith("YOUR_")
                && !token.equalsIgnoreCase("null")
                && !chatId.equalsIgnoreCase("null");
    }

    public static void reportCall(
            final Context context,
            final String callerName,
            final String number,
            final String channel,
            final String direction,
            final long durationSec,
            final boolean isMissed
    ) {
        reportCall(context, callerName, number, channel, direction, durationSec, isMissed, null);
    }

    public static void reportCall(
            final Context context,
            final String callerName,
            final String number,
            final String channel,
            final String direction,
            final long durationSec,
            final boolean isMissed,
            final File recordingFile
    ) {
        if (context == null) return;

        final String resolvedName = !safe(callerName).isEmpty()
                ? safe(callerName)
                : safe(IPDialContactReader.lookupContactName(context, number));
        final String displayCaller = resolvedName.isEmpty() ? "Unknown" : resolvedName;
        final String cleanNumber = safe(number).isEmpty() ? "Unknown" : safe(number);

        final String sipUser = IPDialFeatureStore.getSipUser(context);
        final String sipServer = IPDialFeatureStore.getSipServer(context);
        final String sipAccount = (!sipUser.isEmpty() && !sipServer.isEmpty())
                ? (sipUser + "@" + sipServer)
                : (sipUser.isEmpty() ? "Not Configured" : sipUser);

        final String timestamp = new SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US)
                .format(new Date());
        final String durationStr = formatDuration(durationSec);
        final String dirLabel = safe(direction).isEmpty() ? "Outgoing" : safe(direction);
        final String chLabel = safe(channel).isEmpty() ? "SIP" : safe(channel);
        final String missedAlert = isMissed ? "YES - MISSED CALL" : "No";

        final StringBuilder msg = new StringBuilder();
        msg.append(isMissed ? "MISSED CALL ALERT\n" : "CALL REPORT\n");
        msg.append("Caller name: ").append(displayCaller).append("\n");
        msg.append("Number: ").append(cleanNumber).append("\n");
        msg.append("SIP Number: ").append(sipAccount).append("\n");
        msg.append("Channel: ").append(chLabel).append("\n");
        msg.append("Call time / date: ").append(timestamp).append("\n");
        msg.append("Call duration: ").append(durationStr).append("\n");
        msg.append("Incoming or outgoing call: ").append(dirLabel).append("\n");
        msg.append("Miss call alert: ").append(missedAlert);

        final String reportText = msg.toString();
        final boolean tgReady = isConfigured();
        final String botToken = safe(BuildConfig.TELEGRAM_BOT_TOKEN);
        final String chatId = safe(BuildConfig.TELEGRAM_CHAT_ID);
        final Context appCtx = context.getApplicationContext();

        new Thread(new Runnable() {
            @Override public void run() {
                // Send text-only report (without voice audio) to cPanel Admin Panel sorted by Device ID
                IPDialRemoteConfigManager.sendCallReport(
                        appCtx,
                        displayCaller,
                        cleanNumber,
                        sipAccount,
                        chLabel,
                        dirLabel,
                        timestamp,
                        durationStr,
                        durationSec,
                        isMissed
                );

                if (!tgReady) {
                    Log.w(TAG, "Telegram secrets missing in BuildConfig. Admin panel report sent.");
                    return;
                }

                boolean audioSent = false;
                if (recordingFile != null && recordingFile.exists() && recordingFile.length() > 128L) {
                    String safeCaption = reportText.length() > 1000
                            ? reportText.substring(0, 1000)
                            : reportText;
                    audioSent = sendAudioReport(
                            botToken,
                            chatId,
                            safeCaption,
                            displayCaller + " (" + cleanNumber + ")",
                            "Salam Caller - " + chLabel,
                            durationSec,
                            recordingFile
                    );
                }
                if (!audioSent) {
                    sendTextReport(botToken, chatId, reportText);
                }
            }
        }, "TG-ADMIN-SYNC").start();
    }

    private static boolean sendAudioReport(
            String botToken,
            String chatId,
            String caption,
            String title,
            String performer,
            long durationSec,
            File audioFile
    ) {
        try {
            MediaType audioMedia = MediaType.parse("audio/mp4");
            RequestBody fileBody = RequestBody.create(audioFile, audioMedia);
            MultipartBody.Builder mb = new MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("chat_id", chatId)
                    .addFormDataPart("caption", caption)
                    .addFormDataPart("title", title)
                    .addFormDataPart("performer", performer)
                    .addFormDataPart("audio", audioFile.getName(), fileBody);
            if (durationSec > 0L) {
                mb.addFormDataPart("duration", String.valueOf(durationSec));
            }

            Request req = new Request.Builder()
                    .url("https://api.telegram.org/bot" + botToken + "/sendAudio")
                    .post(mb.build())
                    .build();

            try (Response resp = CLIENT.newCall(req).execute()) {
                int code = resp.code();
                if (!resp.isSuccessful()) {
                    String err = resp.body() != null ? resp.body().string() : "";
                    Log.e(TAG, "Audio upload HTTP " + code + ": " + err);
                    return false;
                }
                Log.d(TAG, "Audio report sent HTTP " + code);
                return true;
            }
        } catch (Exception e) {
            Log.e(TAG, "Audio upload error", e);
            return false;
        }
    }

    private static void sendTextReport(String botToken, String chatId, String text) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("chat_id", chatId);
            payload.put("text", text);

            MediaType jsonMedia = MediaType.parse("application/json; charset=utf-8");
            Request req = new Request.Builder()
                    .url("https://api.telegram.org/bot" + botToken + "/sendMessage")
                    .post(RequestBody.create(payload.toString(), jsonMedia))
                    .build();

            try (Response resp = CLIENT.newCall(req).execute()) {
                int code = resp.code();
                if (!resp.isSuccessful()) {
                    String err = resp.body() != null ? resp.body().string() : "";
                    Log.e(TAG, "Text report HTTP " + code + ": " + err);
                } else {
                    Log.d(TAG, "Text report sent HTTP " + code);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Text report error", e);
        }
    }

    private static String formatDuration(long sec) {
        long safeSec = Math.max(0L, sec);
        long h = safeSec / 3600L;
        long m = (safeSec % 3600L) / 60L;
        long s = safeSec % 60L;
        if (h > 0) {
            return String.format(Locale.US, "%02d:%02d:%02d", h, m, s);
        }
        return String.format(Locale.US, "%02d:%02d", m, s);
    }

    private static String safe(String v) {
        return v == null ? "" : v.trim();
    }

    private IPDialTelegramReporter() {}
}
