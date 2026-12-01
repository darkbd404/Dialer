package com.example;

import android.util.Log;

import org.json.JSONObject;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class IPDialRemoteConfigManager {

    private static final String TAG = "SALAM_REMOTE_CFG";
    public static final String MAINTENANCE_URL = "https://www.salam.whf.bz/Salam_Caller/Maintenance.php";
    public static final String UPDATE_URL = "https://www.salam.whf.bz/Salam_Caller/Update.php";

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

    public static class RemoteStatusResult {
        public final MaintenanceConfig maintenance;
        public final UpdateConfig update;

        public RemoteStatusResult(MaintenanceConfig maintenance, UpdateConfig update) {
            this.maintenance = maintenance;
            this.update = update;
        }
    }

    public static RemoteStatusResult fetchAll(int currentVersionCode, String currentVersionName) {
        MaintenanceConfig maint = fetchMaintenance();
        UpdateConfig upd = fetchUpdate(currentVersionCode, currentVersionName);
        return new RemoteStatusResult(maint, upd);
    }

    public static MaintenanceConfig fetchMaintenance() {
        String body = fetchRaw(MAINTENANCE_URL);
        return parseMaintenance(body);
    }

    public static UpdateConfig fetchUpdate(int currentVersionCode, String currentVersionName) {
        String body = fetchRaw(UPDATE_URL);
        return parseUpdate(body, currentVersionCode, currentVersionName);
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
