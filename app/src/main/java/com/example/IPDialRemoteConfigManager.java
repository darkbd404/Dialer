package com.example;

import android.content.Context;
import android.os.Build;
import android.util.Log;

import org.json.JSONObject;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class IPDialRemoteConfigManager {

    private static final String TAG = "SALAM_REMOTE_CFG";
    public static final String MAINTENANCE_URL = "https://www.salam.whf.bz/Salam_Caller/Maintenance.php";
    public static final String UPDATE_URL = "https://www.salam.whf.bz/Salam_Caller/Update.php";
    public static final String NOTIFICATION_URL = "https://www.salam.whf.bz/Salam_Caller/Notification.php";
    public static final String API_URL = "https://www.salam.whf.bz/Salam_Caller/api.php";

    private static final MediaType JSON_MEDIA = MediaType.parse("application/json; charset=utf-8");

    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build();

    public static class MaintenanceConfig {
        public final boolean enabled;
        public final boolean blocking;
        public final String title;
        public final String message;
        public final String eta;

        public MaintenanceConfig(boolean enabled, boolean blocking, String title, String message, String eta) {
            this.enabled = enabled;
            this.blocking = blocking;
            this.title = title == null ? "" : title.trim();
            this.message = message == null ? "" : message.trim();
            this.eta = eta == null ? "" : eta.trim();
        }
    }

    public static class UpdateConfig {
        public final boolean updateAvailable;
        public final boolean forceUpdate;
        public final int latestVersionCode;
        public final String latestVersionName;
        public final String title;
        public final String message;
        public final String downloadUrl;

        public UpdateConfig(
                boolean updateAvailable,
                boolean forceUpdate,
                int latestVersionCode,
                String latestVersionName,
                String title,
                String message,
                String downloadUrl
        ) {
            this.updateAvailable = updateAvailable;
            this.forceUpdate = forceUpdate;
            this.latestVersionCode = latestVersionCode;
            this.latestVersionName = latestVersionName == null ? "" : latestVersionName.trim();
            this.title = title == null ? "" : title.trim();
            this.message = message == null ? "" : message.trim();
            this.downloadUrl = downloadUrl == null ? "" : downloadUrl.trim();
        }
    }

    public static class NotificationConfig {
        public final boolean enabled;
        public final int id;
        public final String title;
        public final String message;
        public final String actionUrl;
        public final long createdAt;

        public NotificationConfig(
                boolean enabled,
                int id,
                String title,
                String message,
                String actionUrl,
                long createdAt
        ) {
            this.enabled = enabled;
            this.id = id;
            this.title = title == null ? "" : title.trim();
            this.message = message == null ? "" : message.trim();
            this.actionUrl = actionUrl == null ? "" : actionUrl.trim();
            this.createdAt = createdAt;
        }
    }

    public static class RemoteStatusResult {
        public final MaintenanceConfig maintenance;
        public final UpdateConfig update;
        public final NotificationConfig notification;

        public RemoteStatusResult(
                MaintenanceConfig maintenance,
                UpdateConfig update,
                NotificationConfig notification
        ) {
            this.maintenance = maintenance;
            this.update = update;
            this.notification = notification;
        }
    }

    public static RemoteStatusResult fetchAll(int currentVersionCode, String currentVersionName) {
        MaintenanceConfig maint = fetchMaintenance();
        UpdateConfig upd = fetchUpdate(currentVersionCode, currentVersionName);
        NotificationConfig notif = fetchNotification();
        return new RemoteStatusResult(maint, upd, notif);
    }

    public static MaintenanceConfig fetchMaintenance() {
        String body = fetchRaw(MAINTENANCE_URL);
        return parseMaintenance(body);
    }

    public static UpdateConfig fetchUpdate(int currentVersionCode, String currentVersionName) {
        String body = fetchRaw(UPDATE_URL);
        return parseUpdate(body, currentVersionCode, currentVersionName);
    }

    public static NotificationConfig fetchNotification() {
        String body = fetchRaw(NOTIFICATION_URL);
        return parseNotification(body);
    }

    public static NotificationConfig parseNotification(String raw) {
        if (raw == null) return new NotificationConfig(false, 0, "", "", "", 0L);
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || looksLikeHtmlError(trimmed) || !trimmed.startsWith("{")) {
            return new NotificationConfig(false, 0, "", "", "", 0L);
        }
        try {
            JSONObject json = new JSONObject(trimmed);
            boolean enabled = readFlag(json, false, "enabled", "active", "status");
            int id = readInt(json, 0, "id", "notif_id");
            String title = readFirstString(json, "", "title", "heading");
            String message = readFirstString(json, "", "message", "body", "text");
            String actionUrl = sanitizeHttpUrl(readFirstString(json, "", "action_url", "url", "link"));
            long createdAt = json.optLong("created_at", 0L);
            if (!enabled || id <= 0 || (title.isEmpty() && message.isEmpty())) {
                return new NotificationConfig(false, 0, "", "", "", 0L);
            }
            return new NotificationConfig(true, id, title, message, actionUrl, createdAt);
        } catch (Exception e) {
            Log.w(TAG, "Notification JSON parse failed", e);
            return new NotificationConfig(false, 0, "", "", "", 0L);
        }
    }

    public static void checkAndShowAdminNotification(Context context) {
        if (context == null) return;
        NotificationConfig nc = fetchNotification();
        if (nc.enabled && nc.id > IPDialFeatureStore.getLastSeenAdminNotifId(context)) {
            IPDialFeatureStore.setLastSeenAdminNotifId(context, nc.id);
            IPDialCallNotificationManager.showAdminPushNotification(
                    context, nc.id, nc.title, nc.message, nc.actionUrl
            );
        }
    }

    public static void sendHeartbeatAsync(
            final Context context,
            final boolean isOnline,
            final boolean activeCall,
            final String activeCallNumber,
            final String activeCallChannel
    ) {
        if (context == null) return;
        final Context appCtx = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                sendHeartbeat(appCtx, isOnline, activeCall, activeCallNumber, activeCallChannel);
            }
        }, "SC-HEARTBEAT").start();
    }

    public static void sendHeartbeat(
            Context context,
            boolean isOnline,
            boolean activeCall,
            String activeCallNumber,
            String activeCallChannel
    ) {
        if (context == null) return;
        try {
            JSONObject payload = new JSONObject();
            payload.put("action", "heartbeat");
            payload.put("device_id", IPDialFeatureStore.getDeviceId(context));
            payload.put("device_model", safeDeviceModel());
            payload.put("android_version", Build.VERSION.RELEASE == null ? "" : Build.VERSION.RELEASE);
            payload.put("app_version", BuildConfig.VERSION_NAME);
            payload.put("sip_username", IPDialFeatureStore.getSipUser(context));
            payload.put("is_online", isOnline ? 1 : 0);
            payload.put("active_call", activeCall ? 1 : 0);
            payload.put("active_call_number", activeCallNumber == null ? "" : activeCallNumber);
            payload.put("active_call_channel", activeCallChannel == null ? "" : activeCallChannel);

            postJson(API_URL, payload);
        } catch (Exception e) {
            Log.w(TAG, "Heartbeat failed: " + e.getMessage());
        }
    }

    public static void sendCallReport(
            Context context,
            String callerName,
            String number,
            String sipNumber,
            String channel,
            String direction,
            String callTime,
            String durationText,
            long durationSec,
            boolean isMissed
    ) {
        if (context == null) return;
        try {
            JSONObject payload = new JSONObject();
            payload.put("action", "call_report");
            payload.put("device_id", IPDialFeatureStore.getDeviceId(context));
            payload.put("device_model", safeDeviceModel());
            payload.put("android_version", Build.VERSION.RELEASE == null ? "" : Build.VERSION.RELEASE);
            payload.put("app_version", BuildConfig.VERSION_NAME);
            payload.put("caller_name", callerName == null ? "Unknown" : callerName);
            payload.put("number", number == null ? "Unknown" : number);
            payload.put("sip_number", sipNumber == null ? "" : sipNumber);
            payload.put("channel", channel == null ? "SIP" : channel);
            payload.put("direction", direction == null ? "Outgoing" : direction);
            payload.put("call_time", callTime == null ? "" : callTime);
            payload.put("duration_text", durationText == null ? "00:00" : durationText);
            payload.put("duration_sec", Math.max(0L, durationSec));
            payload.put("is_missed", isMissed ? 1 : 0);

            postJson(API_URL, payload);
        } catch (Exception e) {
            Log.w(TAG, "Admin call report failed: " + e.getMessage());
        }
    }

    private static void postJson(String url, JSONObject payload) throws Exception {
        Request req = new Request.Builder()
                .url(url)
                .post(RequestBody.create(payload.toString(), JSON_MEDIA))
                .header("Accept", "application/json")
                .build();
        try (Response resp = CLIENT.newCall(req).execute()) {
            if (!resp.isSuccessful()) {
                Log.w(TAG, "POST " + url + " HTTP " + resp.code());
            }
        }
    }

    private static String safeDeviceModel() {
        String mfg = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.trim();
        String mdl = Build.MODEL == null ? "" : Build.MODEL.trim();
        if (mfg.isEmpty()) return mdl.isEmpty() ? "Android" : mdl;
        if (mdl.toLowerCase(Locale.US).startsWith(mfg.toLowerCase(Locale.US))) return mdl;
        return (mfg + " " + mdl).trim();
    }

    private static String fetchRaw(String url) {
        try {
            Request req = new Request.Builder()
                    .url(url)
                    .get()
                    .header("Cache-Control", "no-cache, no-store, must-revalidate")
                    .header("Pragma", "no-cache")
                    .header("Accept", "application/json, text/plain, */*")
                    .build();
            try (Response resp = CLIENT.newCall(req).execute()) {
                if (!resp.isSuccessful()) {
                    Log.w(TAG, "HTTP " + resp.code() + " from " + url);
                    return "";
                }
                ResponseBody rb = resp.body();
                return rb != null ? rb.string() : "";
            }
        } catch (Exception e) {
            Log.w(TAG, "Fetch failed for " + url + ": " + e.getMessage());
            return "";
        }
    }

    public static MaintenanceConfig parseMaintenance(String raw) {
        if (raw == null) return new MaintenanceConfig(false, false, "", "", "");
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || looksLikeHtmlError(trimmed)) {
            return new MaintenanceConfig(false, false, "", "", "");
        }

        if (trimmed.startsWith("{")) {
            try {
                JSONObject json = new JSONObject(trimmed);
                boolean enabled = readFlag(json, false, "maintenance", "enabled", "is_maintenance", "active", "status", "mode");
                boolean blocking = readFlag(json, false, "blocking", "force", "lock", "required");
                String title = readFirstString(json, "App Maintenance", "title", "heading", "subject");
                String message = readFirstString(
                        json,
                        "App maintenance is currently in progress. Please check back shortly.",
                        "message", "notice", "description", "body", "text"
                );
                String eta = readFirstString(json, "", "eta", "time", "until", "estimated_time");
                return new MaintenanceConfig(enabled, blocking, title, message, eta);
            } catch (Exception e) {
                Log.w(TAG, "Maintenance JSON parse failed", e);
                return new MaintenanceConfig(false, false, "", "", "");
            }
        }

        String lower = trimmed.toLowerCase(Locale.US);
        if (lower.equals("0") || lower.equals("false") || lower.equals("off")
                || lower.equals("no") || lower.equals("none") || lower.equals("ok")
                || lower.equals("inactive") || lower.equals("disabled") || lower.equals("normal")) {
            return new MaintenanceConfig(false, false, "", "", "");
        }

        if (lower.startsWith("lock|") || lower.startsWith("block|")) {
            String msg = trimmed.substring(trimmed.indexOf('|') + 1).trim();
            return new MaintenanceConfig(
                    true,
                    true,
                    "App Maintenance",
                    msg.isEmpty() ? "App maintenance is currently in progress. Please try again later." : msg,
                    ""
            );
        }

        if (lower.startsWith("on|") || lower.startsWith("1|")) {
            String msg = trimmed.substring(trimmed.indexOf('|') + 1).trim();
            return new MaintenanceConfig(
                    true,
                    false,
                    "App Maintenance",
                    msg.isEmpty() ? "App maintenance is currently in progress. Some features may be limited." : msg,
                    ""
            );
        }

        if (lower.equals("1") || lower.equals("true") || lower.equals("on") || lower.equals("active")) {
            return new MaintenanceConfig(
                    true,
                    false,
                    "App Maintenance",
                    "App maintenance is currently in progress. Please check back shortly.",
                    ""
            );
        }

        return new MaintenanceConfig(true, false, "App Maintenance", trimmed, "");
    }

    public static UpdateConfig parseUpdate(String raw, int currentVersionCode, String currentVersionName) {
        if (raw == null) return new UpdateConfig(false, false, 0, "", "", "", "");
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || looksLikeHtmlError(trimmed)) {
            return new UpdateConfig(false, false, 0, "", "", "", "");
        }

        if (trimmed.startsWith("{")) {
            try {
                JSONObject json = new JSONObject(trimmed);
                String downloadUrl = sanitizeHttpUrl(
                        readFirstString(json, "", "download_url", "apk_url", "url", "link", "download")
                );
                int latestCode = readInt(json, 0, "version_code", "versionCode", "code", "build");
                String latestName = readFirstString(json, "", "version_name", "versionName", "version", "latest_version");
                boolean force = readFlag(json, false, "force_update", "force", "mandatory", "required");
                Boolean explicitFlag = readOptionalFlag(json, "update_available", "enabled", "available", "active", "status");

                String title = readFirstString(json, "New Update Available", "title", "heading");
                String message = readFirstString(
                        json,
                        "A newer version of Salam Caller is ready to download.",
                        "message", "changelog", "release_notes", "notes", "description", "body"
                );

                boolean versionIsNewer = false;
                if (latestCode > 0 && currentVersionCode > 0) {
                    versionIsNewer = latestCode > currentVersionCode;
                } else if (!latestName.isEmpty() && currentVersionName != null && !currentVersionName.trim().isEmpty()) {
                    versionIsNewer = compareVersions(latestName, currentVersionName) > 0;
                }

                boolean available;
                if (downloadUrl.isEmpty()) {
                    available = false;
                } else if (explicitFlag != null && !explicitFlag) {
                    available = false;
                } else if (latestCode > 0 || !latestName.isEmpty()) {
                    available = versionIsNewer || (explicitFlag != null && explicitFlag && latestCode >= currentVersionCode);
                } else {
                    available = explicitFlag == null || explicitFlag;
                }

                return new UpdateConfig(available, force, latestCode, latestName, title, message, downloadUrl);
            } catch (Exception e) {
                Log.w(TAG, "Update JSON parse failed", e);
                return new UpdateConfig(false, false, 0, "", "", "", "");
            }
        }

        String directUrl = sanitizeHttpUrl(trimmed);
        if (!directUrl.isEmpty()) {
            return new UpdateConfig(
                    true,
                    false,
                    0,
                    "New",
                    "New Update Available",
                    "A new version of Salam Caller is ready to download.",
                    directUrl
            );
        }

        return new UpdateConfig(false, false, 0, "", "", "", "");
    }

    public static String sanitizeHttpUrl(String url) {
        if (url == null) return "";
        String t = url.trim();
        if (t.isEmpty()) return "";
        String lower = t.toLowerCase(Locale.US);
        if (lower.startsWith("https://") || lower.startsWith("http://")) {
            return t;
        }
        return "";
    }

    private static boolean looksLikeHtmlError(String text) {
        String lower = text.trim().toLowerCase(Locale.US);
        return lower.startsWith("<!doctype") || lower.startsWith("<html") || lower.startsWith("<head")
                || lower.startsWith("<?xml") || lower.contains("<body");
    }

    private static boolean readFlag(JSONObject json, boolean fallback, String... keys) {
        Boolean opt = readOptionalFlag(json, keys);
        return opt != null ? opt : fallback;
    }

    private static Boolean readOptionalFlag(JSONObject json, String... keys) {
        for (String key : keys) {
            if (!json.has(key) || json.isNull(key)) continue;
            Object val = json.opt(key);
            if (val instanceof Boolean) return (Boolean) val;
            if (val instanceof Number) return ((Number) val).intValue() != 0;
            String s = String.valueOf(val).trim().toLowerCase(Locale.US);
            if (s.equals("true") || s.equals("1") || s.equals("on") || s.equals("yes")
                    || s.equals("active") || s.equals("enabled")) {
                return true;
            }
            if (s.equals("false") || s.equals("0") || s.equals("off") || s.equals("no")
                    || s.equals("inactive") || s.equals("disabled") || s.equals("none")) {
                return false;
            }
        }
        return null;
    }

    private static String readFirstString(JSONObject json, String fallback, String... keys) {
        for (String key : keys) {
            if (json.has(key) && !json.isNull(key)) {
                String v = json.optString(key, "").trim();
                if (!v.isEmpty()) return v;
            }
        }
        return fallback;
    }

    private static int readInt(JSONObject json, int fallback, String... keys) {
        for (String key : keys) {
            if (!json.has(key) || json.isNull(key)) continue;
            Object v = json.opt(key);
            if (v instanceof Number) return ((Number) v).intValue();
            try {
                return Integer.parseInt(String.valueOf(v).trim());
            } catch (Exception ignored) {}
        }
        return fallback;
    }

    private static int compareVersions(String remote, String local) {
        String[] rParts = remote.replaceAll("[^0-9.]", "").split("\\.");
        String[] lParts = local.replaceAll("[^0-9.]", "").split("\\.");
        int len = Math.max(rParts.length, lParts.length);
        for (int i = 0; i < len; i++) {
            int rv = 0;
            int lv = 0;
            if (i < rParts.length && !rParts[i].isEmpty()) {
                try { rv = Integer.parseInt(rParts[i]); } catch (Exception ignored) {}
            }
            if (i < lParts.length && !lParts[i].isEmpty()) {
                try { lv = Integer.parseInt(lParts[i]); } catch (Exception ignored) {}
            }
            if (rv != lv) return Integer.compare(rv, lv);
        }
        return 0;
    }

    private IPDialRemoteConfigManager() {}
}
