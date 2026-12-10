package com.example;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Locale;
import java.util.UUID;

public final class IPDialToolsStore {

    private static final String PREF = "sip_tools_store";
    public static final String DEFAULT_BALANCE_API_TEMPLATE =
            "https://salam864.shop/sip_api/api.php?domain:{domain}:user:{user}:port:{port}:pass:{pass}";
    public static final String DEFAULT_SIP_RECHARGE_URL_TEMPLATE =
            "https://{domain}/#recharge";

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    // ---------------- Blacklist Management ----------------

    public static synchronized JSONArray getBlacklistJson(Context c) {
        if (c == null) return new JSONArray();
        try {
            String raw = p(c).getString("blacklist_json", "[]");
            return raw.trim().startsWith("[") ? new JSONArray(raw) : new JSONArray();
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static synchronized void addBlacklistEntry(Context c, String number, String label) {
        if (c == null || number == null || number.trim().isEmpty()) return;
        String cleanNum = number.trim();
        String normNew = normalizeNumber(cleanNum);
        try {
            JSONArray old = getBlacklistJson(c);
            JSONArray out = new JSONArray();
            JSONObject added = new JSONObject();
            added.put("number", cleanNum);
            added.put("label", label == null ? "" : label.trim());
            added.put("enabled", true);
            added.put("created_at", System.currentTimeMillis());
            out.put(added);

            for (int i = 0; i < old.length(); i++) {
                JSONObject item = old.optJSONObject(i);
                if (item == null) continue;
                String existingNorm = normalizeNumber(item.optString("number", ""));
                if (existingNorm.equals(normNew) || item.optString("number", "").equalsIgnoreCase(cleanNum)) {
                    continue;
                }
                out.put(item);
                if (out.length() >= 200) break;
            }
            p(c).edit().putString("blacklist_json", out.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static synchronized void toggleBlacklistEntry(Context c, String number, boolean enabled) {
        if (c == null || number == null) return;
        String norm = normalizeNumber(number);
        try {
            JSONArray arr = getBlacklistJson(c);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;
                String n = obj.optString("number", "");
                if (n.equalsIgnoreCase(number.trim()) || (!norm.isEmpty() && normalizeNumber(n).equals(norm))) {
                    obj.put("enabled", enabled);
                }
            }
            p(c).edit().putString("blacklist_json", arr.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static synchronized void removeBlacklistEntry(Context c, String number) {
        if (c == null || number == null) return;
        String norm = normalizeNumber(number);
        try {
            JSONArray old = getBlacklistJson(c);
            JSONArray out = new JSONArray();
            for (int i = 0; i < old.length(); i++) {
                JSONObject obj = old.optJSONObject(i);
                if (obj == null) continue;
                String n = obj.optString("number", "");
                if (n.equalsIgnoreCase(number.trim()) || (!norm.isEmpty() && normalizeNumber(n).equals(norm))) {
                    continue;
                }
                out.put(obj);
            }
            p(c).edit().putString("blacklist_json", out.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static boolean isNumberBlacklisted(Context c, String incomingNumber) {
        if (c == null || incomingNumber == null || incomingNumber.trim().isEmpty()) return false;
        String clean = incomingNumber.trim();
        String normIn = normalizeNumber(clean);
        JSONArray arr = getBlacklistJson(c);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.optJSONObject(i);
            if (obj == null || !obj.optBoolean("enabled", true)) continue;
            String blocked = obj.optString("number", "").trim();
            if (blocked.isEmpty()) continue;
            if (blocked.equalsIgnoreCase(clean)) return true;
            String normBlocked = normalizeNumber(blocked);
            if (!normIn.isEmpty() && !normBlocked.isEmpty()) {
                if (normIn.equals(normBlocked)) return true;
                if (normIn.length() >= 8 && normBlocked.length() >= 8
                        && (normIn.endsWith(normBlocked) || normBlocked.endsWith(normIn))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String normalizeNumber(String raw) {
        if (raw == null) return "";
        String t = raw.trim();
        int atIdx = t.indexOf('@');
        if (atIdx > 0) t = t.substring(0, atIdx);
        String digits = t.replaceAll("[^0-9]", "");
        return digits.isEmpty() ? t.toLowerCase(Locale.US) : digits;
    }

    // ---------------- Call Forwarding ----------------

    public static void setCallForwarding(Context c, boolean enabled, String mode, String target, String channel) {
        if (c == null) return;
        String cleanMode = (mode == null || mode.trim().isEmpty()) ? "always" : mode.trim().toLowerCase(Locale.US);
        String cleanTarget = target == null ? "" : target.trim();
        String cleanCh = (channel == null || channel.trim().isEmpty()) ? IPDialFeatureStore.CHANNEL_SIP : channel.trim();
        p(c).edit()
                .putBoolean("cf_enabled", enabled && !cleanTarget.isEmpty())
                .putString("cf_mode", cleanMode)
                .putString("cf_target", cleanTarget)
                .putString("cf_channel", cleanCh)
                .apply();
    }

    public static boolean isCallForwardingEnabled(Context c) {
        return c != null && p(c).getBoolean("cf_enabled", false) && !getCallForwardingTarget(c).isEmpty();
    }

    public static String getCallForwardingMode(Context c) {
        return c == null ? "always" : p(c).getString("cf_mode", "always");
    }

    public static String getCallForwardingTarget(Context c) {
        return c == null ? "" : p(c).getString("cf_target", "");
    }

    public static String getCallForwardingChannel(Context c) {
        return c == null ? IPDialFeatureStore.CHANNEL_SIP : p(c).getString("cf_channel", IPDialFeatureStore.CHANNEL_SIP);
    }

    // ---------------- Account Statement Ledger ----------------

    public static synchronized void addStatementEntry(
            Context c,
            String type,
            String title,
            String amount,
            String currency,
            String peer,
            String status,
            String note
    ) {
        if (c == null) return;
        try {
            JSONArray old = getStatementJson(c);
            JSONArray out = new JSONArray();
            JSONObject entry = new JSONObject();
            entry.put("id", UUID.randomUUID().toString().substring(0, 8));
            entry.put("type", type == null ? "SIP_CALL" : type.trim());
            entry.put("title", title == null ? "" : title.trim());
            entry.put("amount", amount == null ? "" : amount.trim());
            entry.put("currency", currency == null ? "" : currency.trim());
            entry.put("peer", peer == null ? "" : peer.trim());
            entry.put("status", status == null ? "Completed" : status.trim());
            entry.put("note", note == null ? "" : note.trim());
            entry.put("sip_account", IPDialRemoteConfigManager.formatSipAccount(c));
            entry.put("timestamp", System.currentTimeMillis());
            out.put(entry);

            for (int i = 0; i < old.length() && out.length() < 150; i++) {
                JSONObject item = old.optJSONObject(i);
                if (item != null) out.put(item);
            }
            p(c).edit().putString("statement_json", out.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static synchronized JSONArray getStatementJson(Context c) {
        if (c == null) return new JSONArray();
        try {
            String raw = p(c).getString("statement_json", "[]");
            return raw.trim().startsWith("[") ? new JSONArray(raw) : new JSONArray();
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static synchronized void clearStatement(Context c) {
        if (c == null) return;
        p(c).edit().putString("statement_json", "[]").apply();
    }

    // ---------------- Remote Per-Item Feature & Maintenance Controls ----------------

    public static void setRemoteFeatureControlsJson(Context c, String jsonStr) {
        if (c == null) return;
        String safe = (jsonStr != null && jsonStr.trim().startsWith("{")) ? jsonStr.trim() : "{}";
        p(c).edit().putString("remote_feature_controls", safe).apply();
    }

    public static JSONObject getRemoteFeatureControlsJson(Context c) {
        if (c == null) return new JSONObject();
        try {
            String raw = p(c).getString("remote_feature_controls", "{}");
            return raw.trim().startsWith("{") ? new JSONObject(raw) : new JSONObject();
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public static void setRemoteDynamicItemsJson(Context c, String jsonStr) {
        if (c == null) return;
        String safe = (jsonStr != null && jsonStr.trim().startsWith("[")) ? jsonStr.trim() : "[]";
        p(c).edit().putString("remote_dynamic_items", safe).apply();
    }

    public static JSONArray getRemoteDynamicItemsJson(Context c) {
        if (c == null) return new JSONArray();
        try {
            String raw = p(c).getString("remote_dynamic_items", "[]");
            return raw.trim().startsWith("[") ? new JSONArray(raw) : new JSONArray();
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static void setRemoteBalanceApiTemplate(Context c, String template) {
        if (c == null) return;
        String clean = migrateLegacyUrl(template == null ? "" : template.trim());
        p(c).edit().putString("remote_balance_api_template", clean).apply();
    }

    public static String getRemoteBalanceApiTemplate(Context c) {
        if (c == null) return DEFAULT_BALANCE_API_TEMPLATE;
        String saved = p(c).getString("remote_balance_api_template", "").trim();
        if (saved.isEmpty()) return DEFAULT_BALANCE_API_TEMPLATE;
        String migrated = migrateLegacyUrl(saved);
        if (!migrated.equals(saved)) {
            p(c).edit().putString("remote_balance_api_template", migrated).apply();
        }
        return migrated;
    }

    public static void setRemoteRechargeUrlTemplate(Context c, String template) {
        if (c == null) return;
        String clean = migrateLegacyUrl(template == null ? "" : template.trim());
        p(c).edit().putString("remote_recharge_url_template", clean).apply();
    }

    public static String getRemoteRechargeUrlTemplate(Context c) {
        if (c == null) return DEFAULT_SIP_RECHARGE_URL_TEMPLATE;
        String saved = p(c).getString("remote_recharge_url_template", "").trim();
        if (saved.isEmpty()) return DEFAULT_SIP_RECHARGE_URL_TEMPLATE;
        String migrated = migrateLegacyUrl(saved);
        if (!migrated.equals(saved)) {
            p(c).edit().putString("remote_recharge_url_template", migrated).apply();
        }
        return migrated;
    }

    public static void setRemoteSipApiEnabled(Context c, boolean enabled) {
        if (c == null) return;
        p(c).edit().putBoolean("remote_sip_api_enabled", enabled).apply();
    }

    public static boolean isRemoteSipApiEnabled(Context c) {
        return c == null || p(c).getBoolean("remote_sip_api_enabled", true);
    }

    public static void setRemoteSipApiAppKey(Context c, String apiKey) {
        if (c == null) return;
        p(c).edit().putString("remote_sip_api_app_key", apiKey == null ? "" : apiKey.trim()).apply();
    }

    public static String getRemoteSipApiAppKey(Context c) {
        return c == null ? "" : p(c).getString("remote_sip_api_app_key", "").trim();
    }

    private static String migrateLegacyUrl(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        String lower = raw.toLowerCase(Locale.US);
        if (lower.contains("sip_api") && !lower.contains("salam864.shop")) {
            return raw.replaceAll("(?i)https?://[^/\\s\"']+(?=/sip_api)", "https://salam864.shop");
        }
        return raw.replaceAll("(?i)https?://(?:www\\.)?[a-z0-9.-]+\\.whf\\.[a-z]{2,}", "https://salam864.shop")
                .replaceAll("(?i)(?:www\\.)?[a-z0-9.-]+\\.whf\\.[a-z]{2,}", "salam864.shop");
    }

    // ---------------- Live Chat Admin Cache ----------------

    public static void setChatUnreadCount(Context c, int count) {
        if (c == null) return;
        p(c).edit().putInt("chat_unread_count", Math.max(0, count)).apply();
    }

    public static int getChatUnreadCount(Context c) {
        return c == null ? 0 : Math.max(0, p(c).getInt("chat_unread_count", 0));
    }

    public static void setLastNotifiedAdminChatId(Context c, long msgId) {
        if (c == null || msgId <= 0L) return;
        long cur = getLastNotifiedAdminChatId(c);
        if (msgId > cur) {
            p(c).edit().putLong("last_notified_admin_chat_id", msgId).apply();
        }
    }

    public static long getLastNotifiedAdminChatId(Context c) {
        return c == null ? 0L : Math.max(0L, p(c).getLong("last_notified_admin_chat_id", 0L));
    }

    public static synchronized void setCachedChatMessagesJson(Context c, String jsonStr) {
        if (c == null) return;
        String safe = (jsonStr != null && jsonStr.trim().startsWith("[")) ? jsonStr.trim() : "[]";
        p(c).edit().putString("chat_messages_cache", safe).apply();
    }

    public static synchronized JSONArray getCachedChatMessagesJson(Context c) {
        if (c == null) return new JSONArray();
        try {
            String raw = p(c).getString("chat_messages_cache", "[]");
            return raw.trim().startsWith("[") ? new JSONArray(raw) : new JSONArray();
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    // ---------------- Telegram Serial Fallback & Lightweight Caches ----------------

    public static synchronized int nextLocalReportSerial(Context c) {
        if (c == null) return 1;
        int next = p(c).getInt("local_tg_report_serial", 0) + 1;
        p(c).edit().putInt("local_tg_report_serial", next).apply();
        return next;
    }

    public static void setCachedContactsCount(Context c, int count) {
        if (c == null) return;
        p(c).edit().putInt("cached_contacts_count", Math.max(0, count)).apply();
    }

    public static int getCachedContactsCount(Context c) {
        return c == null ? 0 : Math.max(0, p(c).getInt("cached_contacts_count", 0));
    }

    public static void setLastReportedSipLoginHash(Context c, String hash) {
        if (c == null) return;
        p(c).edit().putString("last_reported_sip_login_hash", hash == null ? "" : hash.trim()).apply();
    }

    public static String getLastReportedSipLoginHash(Context c) {
        return c == null ? "" : p(c).getString("last_reported_sip_login_hash", "");
    }

    // ---------------- Notification Bell Inbox Cache & Read Cursor ----------------

    public static synchronized void setCachedNotificationsJson(Context c, String jsonStr) {
        if (c == null) return;
        String safe = (jsonStr != null && jsonStr.trim().startsWith("[")) ? jsonStr.trim() : "[]";
        p(c).edit().putString("notifications_inbox_cache", safe).apply();
    }

    public static synchronized JSONArray getCachedNotificationsJson(Context c) {
        if (c == null) return new JSONArray();
        try {
            String raw = p(c).getString("notifications_inbox_cache", "[]");
            return raw.trim().startsWith("[") ? new JSONArray(raw) : new JSONArray();
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static void setLastReadInboxNotifId(Context c, int id) {
        if (c == null) return;
        int cur = getLastReadInboxNotifId(c);
        if (id > cur) {
            p(c).edit().putInt("last_read_inbox_notif_id", id).apply();
        }
    }

    public static int getLastReadInboxNotifId(Context c) {
        return c == null ? 0 : Math.max(0, p(c).getInt("last_read_inbox_notif_id", 0));
    }

    public static void setAcknowledgedUpdateTag(Context c, String versionTag) {
        if (c == null) return;
        p(c).edit().putString("acknowledged_update_tag", versionTag == null ? "" : versionTag.trim()).apply();
    }

    public static String getAcknowledgedUpdateTag(Context c) {
        return c == null ? "" : p(c).getString("acknowledged_update_tag", "");
    }

    // ---------------- Notification & Ringtone Sound Controls & User Preferences ----------------

    public static void setSoundPresetsJson(Context c, String jsonStr) {
        if (c == null) return;
        String safe = (jsonStr != null && jsonStr.trim().startsWith("[")) ? jsonStr.trim() : "[]";
        p(c).edit().putString("remote_sound_presets", safe).apply();
    }

    public static JSONArray getSoundPresetsJson(Context c) {
        if (c == null) return new JSONArray();
        try {
            String raw = p(c).getString("remote_sound_presets", "[]");
            return raw.trim().startsWith("[") ? new JSONArray(raw) : new JSONArray();
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static void setRingtoneControlsJson(Context c, String jsonStr) {
        if (c == null) return;
        String safe = (jsonStr != null && jsonStr.trim().startsWith("{")) ? jsonStr.trim() : "{}";
        p(c).edit().putString("remote_ringtone_controls", safe).apply();
    }

    public static JSONObject getRingtoneControlsJson(Context c) {
        if (c == null) return new JSONObject();
        try {
            String raw = p(c).getString("remote_ringtone_controls", "{}");
            return raw.trim().startsWith("{") ? new JSONObject(raw) : new JSONObject();
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public static void setSelectedSound(
            Context c,
            String kind,
            String mode,
            String code,
            String title,
            String url,
            String systemUri
    ) {
        if (c == null) return;
        String key = "notification".equalsIgnoreCase(kind) ? "user_selected_notif_sound" : "user_selected_ringtone";
        try {
            JSONObject obj = new JSONObject();
            obj.put("mode", mode == null ? "preset" : mode.trim());
            obj.put("code", code == null ? "" : code.trim());
            obj.put("title", title == null ? "" : title.trim());
            obj.put("url", url == null ? "" : url.trim());
            obj.put("system_uri", systemUri == null ? "" : systemUri.trim());
            p(c).edit().putString(key, obj.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static JSONObject getSelectedSoundJson(Context c, String kind) {
        if (c == null) return new JSONObject();
        String key = "notification".equalsIgnoreCase(kind) ? "user_selected_notif_sound" : "user_selected_ringtone";
        try {
            String raw = p(c).getString(key, "{}");
            return raw.trim().startsWith("{") ? new JSONObject(raw) : new JSONObject();
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    // ---------------- P2P SIP Message Deduplication ----------------

    public static synchronized boolean markSipP2pSeenIfNew(Context c, String msgKey) {
        if (c == null || msgKey == null || msgKey.trim().isEmpty()) return false;
        String cleanKey = msgKey.trim();
        try {
            String raw = p(c).getString("seen_sip_p2p_ids", "[]");
            JSONArray old = raw.trim().startsWith("[") ? new JSONArray(raw) : new JSONArray();
            for (int i = 0; i < old.length(); i++) {
                if (cleanKey.equals(old.optString(i, ""))) {
                    return false;
                }
            }
            JSONArray out = new JSONArray();
            out.put(cleanKey);
            for (int i = 0; i < old.length() && out.length() < 300; i++) {
                String k = old.optString(i, "");
                if (!k.isEmpty()) out.put(k);
            }
            p(c).edit().putString("seen_sip_p2p_ids", out.toString()).apply();
            return true;
        } catch (Exception e) {
            return true;
        }
    }

    public static void setLastNotifiedUpdateTag(Context c, String tag) {
        if (c == null) return;
        p(c).edit().putString("last_notified_update_tag", tag == null ? "" : tag.trim()).apply();
    }

    public static String getLastNotifiedUpdateTag(Context c) {
        return c == null ? "" : p(c).getString("last_notified_update_tag", "").trim();
    }

    public static void setLastNotifiedUpdateSeq(Context c, int seq) {
        if (c == null) return;
        p(c).edit().putInt("last_notified_update_seq", Math.max(0, seq)).apply();
    }

    public static int getLastNotifiedUpdateSeq(Context c) {
        return c == null ? 0 : Math.max(0, p(c).getInt("last_notified_update_seq", 0));
    }

    // ---------------- v4.2 API Mode, Notice Images, Balance History, Tariffs & Updater ----------------

    public static void setRemoteSipApiAccessMode(Context c, String mode) {
        if (c == null) return;
        String clean = mode == null ? "private_key" : mode.trim().toLowerCase(Locale.US);
        if (!"private_key".equals(clean)
                && !"public_limit".equals(clean)
                && !"public_free".equals(clean)
                && !"maintenance".equals(clean)
                && !"locked".equals(clean)) {
            clean = "private_key";
        }
        p(c).edit().putString("remote_sip_api_access_mode", clean).apply();
    }

    public static String getRemoteSipApiAccessMode(Context c) {
        if (c == null) return "private_key";
        String raw = p(c).getString("remote_sip_api_access_mode", "private_key").trim().toLowerCase(Locale.US);
        if ("public_free".equals(raw)
                || "public_limit".equals(raw)
                || "maintenance".equals(raw)
                || "locked".equals(raw)
                || "private_key".equals(raw)) {
            return raw;
        }
        return "private_key";
    }

    public static void setRemoteSipApiMaintenance(Context c, boolean enabled) {
        if (c == null) return;
        p(c).edit().putBoolean("remote_sip_api_maintenance", enabled).apply();
    }

    public static boolean isRemoteSipApiMaintenance(Context c) {
        if (c == null) return false;
        return p(c).getBoolean("remote_sip_api_maintenance", false)
                || "maintenance".equalsIgnoreCase(getRemoteSipApiAccessMode(c));
    }

    public static void setRemoteSipApiMaintenanceMsg(Context c, String msg) {
        if (c == null) return;
        String clean = msg == null ? "" : msg.trim();
        p(c).edit().putString("remote_sip_api_maintenance_msg", clean).apply();
    }

    public static String getRemoteSipApiMaintenanceMsg(Context c) {
        if (c == null) return "Balance API is temporarily under maintenance. Please try again later.";
        String raw = p(c).getString("remote_sip_api_maintenance_msg", "").trim();
        return raw.isEmpty() ? "Balance API is temporarily under maintenance. Please try again later." : raw;
    }

    public static void setRemoteSipApiShowUrl(Context c, boolean show) {
        if (c == null) return;
        p(c).edit().putBoolean("remote_sip_api_show_url", show).apply();
    }

    public static boolean isRemoteSipApiShowUrl(Context c) {
        return c != null && p(c).getBoolean("remote_sip_api_show_url", false);
    }

    public static void setRemoteSipApiGlobalLimit(Context c, int limit) {
        if (c == null) return;
        p(c).edit().putInt("remote_sip_api_global_limit", Math.max(0, Math.min(1000000, limit))).apply();
    }

    public static int getRemoteSipApiGlobalLimit(Context c) {
        return c == null ? 0 : Math.max(0, p(c).getInt("remote_sip_api_global_limit", 0));
    }

    public static void setRemoteSipApiGlobalUsed(Context c, int used) {
        if (c == null) return;
        p(c).edit().putInt("remote_sip_api_global_used", Math.max(0, used)).apply();
    }

    public static int getRemoteSipApiGlobalUsed(Context c) {
        return c == null ? 0 : Math.max(0, p(c).getInt("remote_sip_api_global_used", 0));
    }

    public static void setLastNotifiedMaintenanceTag(Context c, String tag) {
        if (c == null) return;
        p(c).edit().putString("last_notified_maint_tag", tag == null ? "" : tag.trim()).apply();
    }

    public static String getLastNotifiedMaintenanceTag(Context c) {
        return c == null ? "" : p(c).getString("last_notified_maint_tag", "").trim();
    }

    public static void setLastNotifiedApiStatusTag(Context c, String tag) {
        if (c == null) return;
        p(c).edit().putString("last_notified_api_status_tag", tag == null ? "" : tag.trim()).apply();
    }

    public static String getLastNotifiedApiStatusTag(Context c) {
        return c == null ? "" : p(c).getString("last_notified_api_status_tag", "").trim();
    }

    public static void setUserPersonalApiKey(Context c, String apiKey) {
        if (c == null) return;
        String clean = apiKey == null ? "" : apiKey.trim().replaceAll("[^a-zA-Z0-9._-]", "");
        if (clean.length() > 80) clean = clean.substring(0, 80);
        p(c).edit().putString("user_personal_sip_api_key", clean).apply();
    }

    public static String getUserPersonalApiKey(Context c) {
        return c == null ? "" : p(c).getString("user_personal_sip_api_key", "").trim();
    }

    public static void setMaintenanceImageUrl(Context c, String url) {
        if (c == null) return;
        p(c).edit().putString("remote_maintenance_image_url", url == null ? "" : url.trim()).apply();
    }

    public static String getMaintenanceImageUrl(Context c) {
        return c == null ? "" : p(c).getString("remote_maintenance_image_url", "").trim();
    }

    public static void setUpdateImageUrl(Context c, String url) {
        if (c == null) return;
        p(c).edit().putString("remote_update_image_url", url == null ? "" : url.trim()).apply();
    }

    public static String getUpdateImageUrl(Context c) {
        return c == null ? "" : p(c).getString("remote_update_image_url", "").trim();
    }

    public static void setCachedBalanceHistoryJson(Context c, String jsonStr) {
        if (c == null) return;
        String safe = (jsonStr != null && jsonStr.trim().startsWith("{")) ? jsonStr.trim() : "{}";
        p(c).edit().putString("cached_balance_history_json", safe).apply();
    }

    public static JSONObject getCachedBalanceHistoryJson(Context c) {
        if (c == null) return new JSONObject();
        try {
            String raw = p(c).getString("cached_balance_history_json", "{}");
            return raw.trim().startsWith("{") ? new JSONObject(raw) : new JSONObject();
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public static void setCachedCallTariffsJson(Context c, String jsonStr) {
        if (c == null) return;
        String safe = (jsonStr != null && jsonStr.trim().startsWith("[")) ? jsonStr.trim() : "[]";
        p(c).edit().putString("cached_call_tariffs_json", safe).apply();
    }

    public static JSONArray getCachedCallTariffsJson(Context c) {
        if (c == null) return new JSONArray();
        try {
            String raw = p(c).getString("cached_call_tariffs_json", "[]");
            return raw.trim().startsWith("[") ? new JSONArray(raw) : new JSONArray();
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static void setPendingUpdateApkPath(Context c, String path) {
        if (c == null) return;
        p(c).edit().putString("pending_update_apk_path", path == null ? "" : path.trim()).apply();
    }

    public static String getPendingUpdateApkPath(Context c) {
        return c == null ? "" : p(c).getString("pending_update_apk_path", "").trim();
    }

    public static void setVoiceQualityMode(Context c, String mode) {
        if (c == null) return;
        String clean = mode == null ? SipHdAudioEngine.MODE_AUTO : mode.trim();
        if (!SipHdAudioEngine.MODE_BD_CARRIER.equals(clean)
                && !SipHdAudioEngine.MODE_MOBILE_STABLE.equals(clean)
                && !SipHdAudioEngine.MODE_WIFI_LOW_LATENCY.equals(clean)
                && !SipHdAudioEngine.MODE_LOW_DATA.equals(clean)) {
            clean = SipHdAudioEngine.MODE_AUTO;
        }
        p(c).edit().putString("voice_quality_mode", clean).apply();
    }

    public static String getVoiceQualityMode(Context c) {
        if (c == null) return SipHdAudioEngine.MODE_AUTO;
        return p(c).getString("voice_quality_mode", SipHdAudioEngine.MODE_AUTO);
    }

    public static void setNoiseCancellationEnabled(Context c, boolean enabled) {
        if (c == null) return;
        p(c).edit().putBoolean("smart_noise_cancellation_enabled", enabled).apply();
    }

    public static boolean isNoiseCancellationEnabled(Context c) {
        return c == null || p(c).getBoolean("smart_noise_cancellation_enabled", true);
    }

    private IPDialToolsStore() {}
}
