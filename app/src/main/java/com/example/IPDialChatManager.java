package com.example;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.OpenableColumns;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class IPDialChatManager {

    private static final int MAX_UPLOAD_BYTES = 15 * 1024 * 1024;
    private static final MediaType JSON_MEDIA = MediaType.parse("application/json; charset=utf-8");

    private static final OkHttpClient CHAT_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(35, TimeUnit.SECONDS)
            .followRedirects(true)
            .build();

    public static class FetchResult {
        public final boolean ok;
        public final int unreadCount;
        public final JSONArray messages;
        public final String error;

        public FetchResult(boolean ok, int unreadCount, JSONArray messages, String error) {
            this.ok = ok;
            this.unreadCount = unreadCount;
            this.messages = messages == null ? new JSONArray() : messages;
            this.error = error == null ? "" : error;
        }
    }

    public static class SendResult {
        public final boolean ok;
        public final JSONObject message;
        public final String error;

        public SendResult(boolean ok, JSONObject message, String error) {
            this.ok = ok;
            this.message = message;
            this.error = error == null ? "" : error;
        }
    }

    public static FetchResult fetchChatMessages(Context context, boolean markRead) {
        if (context == null) {
            return new FetchResult(false, 0, new JSONArray(), "Invalid context");
        }
        try {
            JSONObject payload = new JSONObject();
            payload.put("action", "chat_fetch");
            payload.put("device_id", IPDialFeatureStore.getDeviceId(context));
            payload.put("mark_read", markRead ? 1 : 0);

            Request req = new Request.Builder()
                    .url(IPDialRemoteConfigManager.API_URL)
                    .post(RequestBody.create(payload.toString(), JSON_MEDIA))
                    .header("Accept", "application/json")
                    .build();
            try (Response resp = CHAT_CLIENT.newCall(req).execute()) {
                ResponseBody rb = resp.body();
                String text = rb != null ? rb.string() : "";
                if (!resp.isSuccessful() || !text.trim().startsWith("{")) {
                    return new FetchResult(false, IPDialToolsStore.getChatUnreadCount(context),
                            IPDialToolsStore.getCachedChatMessagesJson(context),
                            "HTTP " + resp.code());
                }
                JSONObject jo = new JSONObject(text);
                if (!jo.optBoolean("ok", false)) {
                    return new FetchResult(false, IPDialToolsStore.getChatUnreadCount(context),
                            IPDialToolsStore.getCachedChatMessagesJson(context),
                            jo.optString("error", "Fetch failed"));
                }
                int unread = jo.optInt("unread_count", 0);
                JSONArray arr = jo.optJSONArray("messages");
                if (arr == null) arr = new JSONArray();
                IPDialToolsStore.setChatUnreadCount(context, unread);
                IPDialToolsStore.setCachedChatMessagesJson(context, arr.toString());
                return new FetchResult(true, unread, arr, "");
            }
        } catch (Exception e) {
            return new FetchResult(false, IPDialToolsStore.getChatUnreadCount(context),
                    IPDialToolsStore.getCachedChatMessagesJson(context),
                    e.getMessage() == null ? "Network error" : e.getMessage());
        }
    }

    public static SendResult sendChatMessage(Context context, String messageText, Uri attachmentUri) {
        if (context == null) {
            return new SendResult(false, null, "Invalid context");
        }
        String cleanText = messageText == null ? "" : messageText.trim();
        if (cleanText.isEmpty() && attachmentUri == null) {
            return new SendResult(false, null, "Write a message or choose a file to send");
        }

        try {
            MultipartBody.Builder mb = new MultipartBody.Builder().setType(MultipartBody.FORM);
            mb.addFormDataPart("action", "chat_send");
            mb.addFormDataPart("device_id", IPDialFeatureStore.getDeviceId(context));
            mb.addFormDataPart("device_model", (Build.MANUFACTURER + " " + Build.MODEL).trim());
            mb.addFormDataPart("android_version", Build.VERSION.RELEASE == null ? "" : Build.VERSION.RELEASE);
            mb.addFormDataPart("app_version", BuildConfig.VERSION_NAME);
            mb.addFormDataPart("sip_username", IPDialRemoteConfigManager.formatSipAccount(context));
            mb.addFormDataPart("message_text", cleanText);

            if (attachmentUri != null) {
                ContentResolver cr = context.getContentResolver();
                String displayName = resolveDisplayName(cr, attachmentUri);
                String mime = cr.getType(attachmentUri);
                if (mime == null || mime.trim().isEmpty()) {
                    mime = "application/octet-stream";
                }
                byte[] fileBytes = readUriBytesCapped(cr, attachmentUri, MAX_UPLOAD_BYTES);
                if (fileBytes == null || fileBytes.length == 0) {
                    return new SendResult(false, null, "Could not read selected file or file exceeds 15 MB limit");
                }
                MediaType fileMedia = MediaType.parse(mime);
                if (fileMedia == null) {
                    fileMedia = MediaType.parse("application/octet-stream");
                }
                mb.addFormDataPart("file", displayName, RequestBody.create(fileBytes, fileMedia));
            }

            Request req = new Request.Builder()
                    .url(IPDialRemoteConfigManager.API_URL)
                    .post(mb.build())
                    .header("Accept", "application/json")
                    .build();

            try (Response resp = CHAT_CLIENT.newCall(req).execute()) {
                ResponseBody rb = resp.body();
                String text = rb != null ? rb.string() : "";
                if (!resp.isSuccessful() || !text.trim().startsWith("{")) {
                    return new SendResult(false, null, "Upload failed (HTTP " + resp.code() + ")");
                }
                JSONObject jo = new JSONObject(text);
                if (!jo.optBoolean("ok", false)) {
                    return new SendResult(false, null, jo.optString("error", "Send failed"));
                }
                return new SendResult(true, jo.optJSONObject("message"), "");
            }
        } catch (Exception e) {
            return new SendResult(false, null, e.getMessage() == null ? "Send failed" : e.getMessage());
        }
    }

    public static String resolveDisplayName(ContentResolver cr, Uri uri) {
        String name = "";
        Cursor cursor = null;
        try {
            cursor = cr.query(uri, new String[] { OpenableColumns.DISPLAY_NAME }, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    name = cursor.getString(idx);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) {
                try { cursor.close(); } catch (Exception ignored) {}
            }
        }
        if (name == null || name.trim().isEmpty()) {
            String last = uri.getLastPathSegment();
            name = (last != null && !last.trim().isEmpty()) ? last.trim() : ("document_" + System.currentTimeMillis());
        }
        return name.replaceAll("[^a-zA-Z0-9._ -]", "_");
    }

    private static byte[] readUriBytesCapped(ContentResolver cr, Uri uri, int maxBytes) {
        InputStream in = null;
        try {
            in = cr.openInputStream(uri);
            if (in == null) return null;
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int total = 0;
            int read;
            while ((read = in.read(buf)) != -1) {
                total += read;
                if (total > maxBytes) {
                    return null;
                }
                bos.write(buf, 0, read);
            }
            return bos.toByteArray();
        } catch (Exception e) {
            return null;
        } finally {
            if (in != null) {
                try { in.close(); } catch (Exception ignored) {}
            }
        }
    }

    private IPDialChatManager() {}
}
