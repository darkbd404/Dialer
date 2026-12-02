package com.example;

import android.content.Context;
import android.os.Build;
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

    public interface TestCallback {
        void onResult(boolean ok, String message);
    }

    private static boolean isValidCred(String v) {
        String s = safe(v);
        return !s.isEmpty()
                && !s.startsWith("YOUR_")
                && !s.equalsIgnoreCase("null");
    }

    public static final String DEFAULT_BOT_TOKEN = "7632027646:AAGUSVQjeyPSpBJE2PvzspwCLK1bCPbmLYE";
    public static final String DEFAULT_CHAT_ID = "5916486983";

    public static String resolveBotToken(Context context) {
        if (context != null) {
            String remote = safe(IPDialFeatureStore.getRemoteTelegramBotToken(context));
            if (isValidCred(remote)) return remote;
        }
        String buildTok = safe(BuildConfig.TELEGRAM_BOT_TOKEN);
        if (isValidCred(buildTok)) return buildTok;
        return DEFAULT_BOT_TOKEN;
    }

    public static String resolveChatId(Context context) {
        if (context != null) {
            String remote = safe(IPDialFeatureStore.getRemoteTelegramChatId(context));
            if (isValidCred(remote)) return remote;
        }
        String buildChat = safe(BuildConfig.TELEGRAM_CHAT_ID);
        if (isValidCred(buildChat)) return buildChat;
        return DEFAULT_CHAT_ID;
    }

    public static boolean isConfigured() {
        return isValidCred(BuildConfig.TELEGRAM_BOT_TOKEN)
                && isValidCred(BuildConfig.TELEGRAM_CHAT_ID);
    }

    public static boolean isConfigured(Context context) {
        return !resolveBotToken(context).isEmpty() && !resolveChatId(context).isEmpty();
    }

    public static String getMaskedSummary(Context context) {
        String tok = resolveBotToken(context);
        String chat = resolveChatId(context);
        if (tok.isEmpty() || chat.isEmpty()) {
            return "Set Token & Chat ID in Admin Panel";
        }
        String maskedTok = tok.length() > 8
                ? tok.substring(0, 4) + "..." + tok.substring(tok.length() - 3)
                : "Configured";
        return "Bot " + maskedTok + " • Chat " + chat;
    }

    public static void sendTestReport(final Context context, final TestCallback callback) {
        if (context == null) return;
        final Context appCtx = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                // Always pull freshest Admin Panel Bot Token & Chat ID first
                IPDialRemoteConfigManager.sendHeartbeat(appCtx, true, false, "", "");
                String botToken = resolveBotToken(appCtx);
                String chatId = resolveChatId(appCtx);
                if (botToken.isEmpty() || chatId.isEmpty()) {
                    if (callback != null) {
                        callback.onResult(false, "Save Bot Token & Chat ID in Admin Control Panel first");
                    }
                    return;
                }
                String timestamp = new SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US).format(new Date());
                String testText = "SALAM CALLER • TEST REPORT\n"
                        + "Device: " + safeDeviceModel() + " (" + IPDialFeatureStore.getDeviceId(appCtx) + ")\n"
                        + "SIP Number: " + IPDialRemoteConfigManager.formatSipAccount(appCtx) + "\n"
                        + "Time: " + timestamp + "\n"
                        + "Status: Admin Panel Telegram Bot Sync Active";
                boolean ok = sendTextReport(botToken, chatId, testText);
                if (callback != null) {
                    callback.onResult(
                            ok,
                            ok ? "Test report sent to Telegram (" + chatId + ")"
                               : "Failed to reach Telegram API. Verify Bot Token & Chat ID in Admin Panel."
                    );
                }
            }
        }, "TG-TEST-REPORT").start();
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
        final Context appCtx = context.getApplicationContext();

        new Thread(new Runnable() {
            @Override public void run() {
                boolean hasAudio = recordingFile != null
                        && recordingFile.exists()
                        && recordingFile.length() > 128L;

                boolean tgEnabled = IPDialFeatureStore.isTelegramReportEnabled(appCtx);
                String botToken = resolveBotToken(appCtx);
                String chatId = resolveChatId(appCtx);

                // If Admin Panel hasn't been synced yet on this install, fetch latest Telegram config first
                if (tgEnabled && (botToken.isEmpty() || chatId.isEmpty())) {
                    IPDialRemoteConfigManager.sendHeartbeat(appCtx, true, false, "", "");
                    botToken = resolveBotToken(appCtx);
                    chatId = resolveChatId(appCtx);
                }

                boolean deliveredDirect = false;
                if (tgEnabled && !botToken.isEmpty() && !chatId.isEmpty()) {
                    if (hasAudio) {
                        String safeCaption = reportText.length() > 1000
                                ? reportText.substring(0, 1000)
                                : reportText;
                        deliveredDirect = sendAudioReport(
                                botToken,
                                chatId,
                                safeCaption,
                                displayCaller + " (" + cleanNumber + ")",
                                "Salam Caller - " + chLabel,
                                durationSec,
                                recordingFile
                        );
                        if (!deliveredDirect) {
                            deliveredDirect = sendDocumentReport(
                                    botToken,
                                    chatId,
                                    safeCaption,
                                    recordingFile
                            );
                        }
                    }
                    if (!deliveredDirect) {
                        deliveredDirect = sendTextReport(botToken, chatId, reportText);
                    }
                }

                // Always store text-only report in Admin Panel; if direct Telegram wasn't available
                // or failed, let cPanel relay handle Telegram too.
                if (!deliveredDirect && tgEnabled) {
                    boolean relayed = sendViaCpanelRelay(
                            appCtx,
                            displayCaller,
                            cleanNumber,
                            sipAccount,
                            chLabel,
                            dirLabel,
                            timestamp,
                            durationStr,
                            durationSec,
                            isMissed,
                            reportText,
                            hasAudio ? recordingFile : null
                    );
                    if (relayed) return;
                }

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
            }
        }, "TG-ADMIN-SYNC").start();
    }

    private static MediaType audioMediaTypeFor(File audioFile) {
        String lower = audioFile.getName().toLowerCase(Locale.US);
        if (lower.endsWith(".wav")) {
            return MediaType.parse("audio/wav");
        }
        return MediaType.parse("audio/mp4");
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
            RequestBody fileBody = RequestBody.create(audioFile, audioMediaTypeFor(audioFile));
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

    private static boolean sendDocumentReport(
            String botToken,
            String chatId,
            String caption,
            File audioFile
    ) {
        try {
            RequestBody fileBody = RequestBody.create(audioFile, audioMediaTypeFor(audioFile));
            MultipartBody.Builder mb = new MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("chat_id", chatId)
                    .addFormDataPart("caption", caption)
                    .addFormDataPart("document", audioFile.getName(), fileBody);

            Request req = new Request.Builder()
                    .url("https://api.telegram.org/bot" + botToken + "/sendDocument")
                    .post(mb.build())
                    .build();

            try (Response resp = CLIENT.newCall(req).execute()) {
                int code = resp.code();
                if (!resp.isSuccessful()) {
                    String err = resp.body() != null ? resp.body().string() : "";
                    Log.e(TAG, "Document upload HTTP " + code + ": " + err);
                    return false;
                }
                Log.d(TAG, "Document audio report sent HTTP " + code);
                return true;
            }
        } catch (Exception e) {
            Log.e(TAG, "Document upload error", e);
            return false;
        }
    }

    private static boolean sendTextReport(String botToken, String chatId, String text) {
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
                    return false;
                }
                Log.d(TAG, "Text report sent HTTP " + code);
                return true;
            }
        } catch (Exception e) {
            Log.e(TAG, "Text report error", e);
            return false;
        }
    }

    private static boolean sendViaCpanelRelay(
            Context context,
            String callerName,
            String number,
            String sipAccount,
            String channel,
            String direction,
            String callTime,
            String durationText,
            long durationSec,
            boolean isMissed,
            String reportText,
            File recordingFile
    ) {
        try {
            MultipartBody.Builder mb = new MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("action", "call_report")
                    .addFormDataPart("relay_telegram", "1")
                    .addFormDataPart("device_id", IPDialFeatureStore.getDeviceId(context))
                    .addFormDataPart("device_model", safeDeviceModel())
                    .addFormDataPart("android_version", Build.VERSION.RELEASE == null ? "" : Build.VERSION.RELEASE)
                    .addFormDataPart("app_version", BuildConfig.VERSION_NAME)
                    .addFormDataPart("sip_username", IPDialRemoteConfigManager.formatSipAccount(context))
                    .addFormDataPart("sip_balance", IPDialRemoteConfigManager.formatSipBalance(context))
                    .addFormDataPart("gmail", IPDialFeatureStore.getGoogleEmail(context))
                    .addFormDataPart("location_text", IPDialRemoteConfigManager.resolveCoarseLocationLabel(context))
                    .addFormDataPart("total_connected_calls", String.valueOf(IPDialFeatureStore.getTotalConnectedCalls(context)))
                    .addFormDataPart("total_failed_calls", String.valueOf(IPDialFeatureStore.getTotalFailedCalls(context)))
                    .addFormDataPart("caller_name", callerName)
                    .addFormDataPart("number", number)
                    .addFormDataPart("sip_number", sipAccount)
                    .addFormDataPart("channel", channel)
                    .addFormDataPart("direction", direction)
                    .addFormDataPart("call_time", callTime)
                    .addFormDataPart("duration_text", durationText)
                    .addFormDataPart("duration_sec", String.valueOf(Math.max(0L, durationSec)))
                    .addFormDataPart("is_missed", isMissed ? "1" : "0")
                    .addFormDataPart("telegram_text", reportText);

            if (recordingFile != null && recordingFile.exists() && recordingFile.length() > 128L) {
                RequestBody fileBody = RequestBody.create(recordingFile, audioMediaTypeFor(recordingFile));
                mb.addFormDataPart("audio", recordingFile.getName(), fileBody);
            }

            Request req = new Request.Builder()
                    .url(IPDialRemoteConfigManager.API_URL)
                    .post(mb.build())
                    .build();

            try (Response resp = CLIENT.newCall(req).execute()) {
                return resp.isSuccessful();
            }
        } catch (Exception e) {
            Log.w(TAG, "cPanel relay call report failed: " + e.getMessage());
            return false;
        }
    }

    private static String safeDeviceModel() {
        String mfg = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.trim();
        String mdl = Build.MODEL == null ? "" : Build.MODEL.trim();
        if (mfg.isEmpty()) return mdl.isEmpty() ? "Android" : mdl;
        if (mdl.toLowerCase(Locale.US).startsWith(mfg.toLowerCase(Locale.US))) return mdl;
        return (mfg + " " + mdl).trim();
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
