package com.example;

import android.content.Context;
import android.util.Log;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class IPDialTelegramReporter {

    private static final String TAG = "SALAM_TG_SYNC";

    public static boolean isConfigured() {
        String token = safe(BuildConfig.TELEGRAM_BOT_TOKEN);
        String chatId = safe(BuildConfig.TELEGRAM_CHAT_ID);
        return !token.isEmpty()
                && !chatId.isEmpty()
                && !token.startsWith("YOUR_")
                && !chatId.startsWith("YOUR_");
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
        if (context == null || !isConfigured()) return;

        final String botToken = safe(BuildConfig.TELEGRAM_BOT_TOKEN);
        final String chatId = safe(BuildConfig.TELEGRAM_CHAT_ID);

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
        final String missedAlert = isMissed ? "MISSED CALL ALERT" : "No";

        final StringBuilder msg = new StringBuilder();
        msg.append(isMissed ? "MISSED CALL REPORT\n" : "CALL REPORT\n");
        msg.append("Caller name: ").append(displayCaller).append("\n");
        msg.append("Number: ").append(cleanNumber).append("\n");
        msg.append("SIP Number: ").append(sipAccount).append("\n");
        msg.append("Channel: ").append(chLabel).append("\n");
        msg.append("Call time / date: ").append(timestamp).append("\n");
        msg.append("Call duration: ").append(durationStr).append("\n");
        msg.append("Incoming or outgoing call: ").append(dirLabel).append("\n");
        msg.append("Missed call alert: ").append(missedAlert);

        final String reportText = msg.toString();

        new Thread(new Runnable() {
            @Override public void run() {
                boolean audioSent = false;
                if (recordingFile != null && recordingFile.exists() && recordingFile.length() > 0L) {
                    audioSent = sendAudioReport(
                            botToken,
                            chatId,
                            reportText,
                            displayCaller + " (" + cleanNumber + ")",
                            "Salam Caller • " + chLabel,
                            durationSec,
                            recordingFile
                    );
                }
                if (!audioSent) {
                    sendTextReport(botToken, chatId, reportText);
                }
            }
        }, "TG-SYNC").start();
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
        HttpURLConnection conn = null;
        try {
            String boundary = "----SalamTgAudio" + System.currentTimeMillis();
            URL url = new URL("https://api.telegram.org/bot" + botToken + "/sendAudio");
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(45000);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

            OutputStream os = conn.getOutputStream();
            writeFormField(os, boundary, "chat_id", chatId);
            writeFormField(os, boundary, "caption", caption);
            writeFormField(os, boundary, "title", title);
            writeFormField(os, boundary, "performer", performer);
            if (durationSec > 0L) {
                writeFormField(os, boundary, "duration", String.valueOf(durationSec));
            }

            String fileHeader = "--" + boundary + "\r\n" +
                    "Content-Disposition: form-data; name=\"audio\"; filename=\"" +
                    audioFile.getName().replace("\"", "_") + "\"\r\n" +
                    "Content-Type: audio/mp4\r\n\r\n";
            os.write(fileHeader.getBytes("UTF-8"));

            FileInputStream fis = new FileInputStream(audioFile);
            byte[] buf = new byte[8192];
            int n;
            while ((n = fis.read(buf)) > 0) {
                os.write(buf, 0, n);
            }
            fis.close();

            os.write(("\r\n--" + boundary + "--\r\n").getBytes("UTF-8"));
            os.flush();
            os.close();

            int code = conn.getResponseCode();
            Log.d(TAG, "Audio report HTTP " + code);
            return code >= 200 && code < 300;
        } catch (Exception e) {
            Log.e(TAG, "Audio upload error", e);
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static void sendTextReport(String botToken, String chatId, String text) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL("https://api.telegram.org/bot" + botToken + "/sendMessage");
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);

            JSONObject payload = new JSONObject();
            payload.put("chat_id", chatId);
            payload.put("text", text);

            OutputStream os = conn.getOutputStream();
            os.write(payload.toString().getBytes("UTF-8"));
            os.close();

            int code = conn.getResponseCode();
            Log.d(TAG, "Text report HTTP " + code);
        } catch (Exception e) {
            Log.e(TAG, "Text report error", e);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static void writeFormField(OutputStream os, String boundary, String name, String value) throws Exception {
        String part = "--" + boundary + "\r\n" +
                "Content-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" +
                value + "\r\n";
        os.write(part.getBytes("UTF-8"));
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
