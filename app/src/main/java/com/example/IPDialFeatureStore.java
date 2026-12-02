package com.example;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Locale;
import java.util.UUID;

public final class IPDialFeatureStore {

    private static final String PREF = "sip_features";
    private static final String CONFIG_PREF = "sip_config";

    public static final String CHANNEL_ASK = "ASK";
    public static final String CHANNEL_SIM1 = "SIM1";
    public static final String CHANNEL_SIM2 = "SIM2";
    public static final String CHANNEL_SIP = "SIP";

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    private static SharedPreferences cfg(Context c) {
        return c.getSharedPreferences(CONFIG_PREF, Context.MODE_PRIVATE);
    }

    public static void setSipProfile(Context c, String user, String pass,
                                     String server, int port, String transport, String accountName) {
        String cleanUser = user == null ? "" : user.trim();
        String cleanPass = pass == null ? "" : pass;
        String cleanServer = server == null ? "" : server.trim();
        int cleanPort = port > 0 ? port : 5060;
        String cleanTransport = (transport == null || transport.trim().isEmpty()) ? "UDP" : transport.trim().toUpperCase();
        String cleanName = accountName == null ? "" : accountName.trim();

        p(c).edit()
                .putString("sip_user", cleanUser)
                .putString("sip_pass", cleanPass)
                .putString("sip_server", cleanServer)
                .putInt("sip_port", cleanPort)
                .putString("sip_transport", cleanTransport)
                .putString("account_name", cleanName)
                .apply();

        cfg(c).edit()
                .putString("username", cleanUser)
                .putString("password", cleanPass)
                .putString("server", cleanServer)
                .putInt("port", cleanPort)
                .putString("transport", cleanTransport)
                .putString("display", cleanName)
                .apply();
    }

    public static void setSipProfile(Context c, String user, String pass,
                                     String server, int port) {
        setSipProfile(c, user, pass, server, port, getSipTransport(c), getAccountName(c));
    }

    public static String getSipUser(Context c) {
        String u = p(c).getString("sip_user", "");
        return u.isEmpty() ? cfg(c).getString("username", "") : u;
    }

    public static String getSipPass(Context c) {
        String pw = p(c).getString("sip_pass", "");
        return pw.isEmpty() ? cfg(c).getString("password", "") : pw;
    }

    public static String getSipServer(Context c) {
        String s = p(c).getString("sip_server", "");
        return s.isEmpty() ? cfg(c).getString("server", "") : s;
    }

    public static int getSipPort(Context c) {
        int port = p(c).getInt("sip_port", 0);
        if (port > 0) return port;
        return cfg(c).getInt("port", 5060);
    }

    public static String getSipTransport(Context c) {
        return p(c).getString("sip_transport", "UDP");
    }

    public static String getAccountName(Context c) {
        String n = p(c).getString("account_name", "");
        return n.isEmpty() ? cfg(c).getString("display", "") : n;
    }

    public static void clearSipProfile(Context c) {
        p(c).edit()
                .remove("sip_user")
                .remove("sip_pass")
                .remove("sip_server")
                .remove("sip_port")
                .remove("sip_transport")
                .remove("account_name")
                .remove("last_balance")
                .remove("last_currency")
                .remove("last_balance_time")
                .apply();

        cfg(c).edit()
                .remove("username")
                .remove("password")
                .remove("server")
                .remove("port")
                .remove("transport")
                .remove("display")
                .apply();
    }

    // Custom SIM Slot Labels
    public static void setCustomSimName(Context c, int slotIndex, String customName) {
        String clean = customName == null ? "" : customName.trim();
        p(c).edit().putString("custom_sim_name_" + slotIndex, clean).apply();
    }

    public static String getCustomSimName(Context c, int slotIndex) {
        return p(c).getString("custom_sim_name_" + slotIndex, "");
    }

    // Call Routing Preferences
    public static void setDefaultChannel(Context c, String channel) {
        p(c).edit().putString("default_channel", channel == null ? CHANNEL_ASK : channel).apply();
    }

    public static String getDefaultChannel(Context c) {
        return p(c).getString("default_channel", CHANNEL_ASK);
    }

    private static String normalizePhoneKey(String number) {
        if (number == null) return "";
        String digits = number.replaceAll("[^0-9+@a-zA-Z]", "");
        if (digits.length() > 10 && !digits.contains("@")) {
            return digits.substring(digits.length() - 10);
        }
        return digits;
    }

    public static void setLastChannelForNumber(Context c, String number, String channel) {
        String key = normalizePhoneKey(number);
        if (key.isEmpty() || channel == null) return;
        p(c).edit().putString("last_ch_" + key, channel).apply();
    }

    public static String getLastChannelForNumber(Context c, String number) {
        String key = normalizePhoneKey(number);
        if (key.isEmpty()) return "";
        return p(c).getString("last_ch_" + key, "");
    }

    // Silent Call Recording Preferences
    public static void setAutoRecord(Context c, boolean v) {
        p(c).edit().putBoolean("auto_record", v).apply();
    }

    public static boolean isAutoRecord(Context c) {
        return p(c).getBoolean("auto_record", true);
    }

    public static void setRecordingToneEnabled(Context c, boolean v) {
        p(c).edit().putBoolean("recording_tone", v).apply();
    }

    public static boolean isRecordingToneEnabled(Context c) {
        return p(c).getBoolean("recording_tone", false);
    }

    // Dialpad DTMF Tones
    public static void setDialpadToneEnabled(Context c, boolean v) {
        p(c).edit().putBoolean("dialpad_tones", v).apply();
    }

    public static boolean isDialpadToneEnabled(Context c) {
        return p(c).getBoolean("dialpad_tones", true);
    }

    // Telegram Call Reporting
    public static void setTelegramReportEnabled(Context c, boolean v) {
        p(c).edit().putBoolean("telegram_report_enabled", v).apply();
    }

    public static boolean isTelegramReportEnabled(Context c) {
        return p(c).getBoolean("telegram_report_enabled", true);
    }

    // Optional Google Account / Drive Backup Profile
    public static void setGoogleAccount(Context c, String email, String displayName) {
        p(c).edit()
                .putString("google_email", email == null ? "" : email.trim())
                .putString("google_name", displayName == null ? "" : displayName.trim())
                .putBoolean("google_signed_in", email != null && !email.trim().isEmpty())
                .apply();
    }

    public static void clearGoogleAccount(Context c) {
        p(c).edit()
                .remove("google_email")
                .remove("google_name")
                .putBoolean("google_signed_in", false)
                .apply();
    }

    public static String getGoogleEmail(Context c) {
        return p(c).getString("google_email", "");
    }

    public static String getGoogleName(Context c) {
        return p(c).getString("google_name", "");
    }

    public static boolean isGoogleSignedIn(Context c) {
        return p(c).getBoolean("google_signed_in", false) && !getGoogleEmail(c).isEmpty();
    }

    // Background Service
    public static void setBackgroundEnabled(Context c, boolean v) {
        p(c).edit().putBoolean("background", v).apply();
    }

    public static boolean isBackgroundEnabled(Context c) {
        return p(c).getBoolean("background", true);
    }

    // Theme & UI
    public static void setTheme(Context c, String v) {
        p(c).edit().putString("theme", v == null ? "System" : v).apply();
    }

    public static String getTheme(Context c) {
        return p(c).getString("theme", "System");
    }

    public static void setLanguage(Context c, String v) {
        p(c).edit().putString("language", v == null ? "English" : v).apply();
    }

    public static String getLanguage(Context c) {
        return p(c).getString("language", "English");
    }

    public static void setDialpadStyle(Context c, String v) {
        p(c).edit().putString("dialpad_style", v).apply();
    }

    public static String getDialpadStyle(Context c) {
        return p(c).getString("dialpad_style", "Modern Round");
    }

    // Balance API
    public static void setBalanceApi(Context c, String url, String token) {
        p(c).edit()
                .putString("balance_url", url == null ? "" : url.trim())
                .putString("balance_token", token == null ? "" : token.trim())
                .apply();
    }

    public static String getBalanceApi(Context c) {
        return p(c).getString("balance_url", "");
    }

    public static String getBalanceToken(Context c) {
        return p(c).getString("balance_token", "");
    }

    public static void setBalance(Context c, String balance, String currency) {
        p(c).edit()
                .putString("last_balance", balance == null ? "" : balance)
                .putString("last_currency", currency == null ? "" : currency)
                .putLong("last_balance_time", System.currentTimeMillis())
                .apply();
    }

    public static String getBalance(Context c) {
        return p(c).getString("last_balance", "");
    }

    public static String getBalanceCurrency(Context c) {
        return p(c).getString("last_currency", "");
    }

    public static long getLastBalanceTime(Context c) {
        return p(c).getLong("last_balance_time", 0L);
    }

    // Speed Dial / Favorites
    public static void setSpeedDial(Context c, int slot, String name, String number, String channel) {
        p(c).edit()
                .putString("sd_name_" + slot, name == null ? "" : name.trim())
                .putString("sd_num_" + slot, number == null ? "" : number.trim())
                .putString("sd_ch_" + slot, channel == null ? CHANNEL_ASK : channel)
                .apply();
    }

    public static String getSpeedDialName(Context c, int slot) {
        return p(c).getString("sd_name_" + slot, "");
    }

    public static String getSpeedDialNumber(Context c, int slot) {
        String n = p(c).getString("sd_num_" + slot, "");
        if (n.isEmpty()) {
            String legacy = cfg(c).getString("speed_" + slot, "");
            if (!legacy.startsWith("Tap")) return legacy;
        }
        return n;
    }

    public static String getSpeedDialChannel(Context c, int slot) {
        return p(c).getString("sd_ch_" + slot, CHANNEL_ASK);
    }

    // Call History
    public static JSONArray getCallHistory(Context c) {
        try {
            return new JSONArray(cfg(c).getString("sip_history", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static void addCallHistory(Context c, String channel, String direction, String number,
                                      String contactName, long durationSec, boolean connected) {
        if (number == null || number.trim().isEmpty()) return;
        try {
            String resolvedName = (contactName != null && !contactName.trim().isEmpty())
                    ? contactName.trim()
                    : IPDialContactReader.lookupContactName(c, number);
            JSONArray old = getCallHistory(c);
            JSONArray out = new JSONArray();
            JSONObject item = new JSONObject();
            item.put("channel", channel == null ? "SIP" : channel);
            item.put("direction", direction == null ? "Outgoing" : direction);
            item.put("number", number.trim());
            item.put("name", resolvedName);
            item.put("timestamp", System.currentTimeMillis());
            item.put("duration", durationSec);
            item.put("connected", connected);
            out.put(item);
            for (int i = 0; i < old.length() && out.length() < 120; i++) {
                out.put(old.getJSONObject(i));
            }
            cfg(c).edit().putString("sip_history", out.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static void clearCallHistory(Context c) {
        cfg(c).edit().putString("sip_history", "[]").apply();
    }

    // Chat / SMS / SIP Messages
    public static synchronized JSONArray getChatMessages(Context c) {
        try {
            return new JSONArray(p(c).getString("chat_messages", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static synchronized void addChatMessage(
            Context c,
            String id,
            String peerNumber,
            String peerName,
            String channel,
            String channelLabel,
            String direction,
            String body,
            String status
    ) {
        if (peerNumber == null || peerNumber.trim().isEmpty() || body == null) return;
        try {
            String cleanPeer = peerNumber.trim();
            String resolvedName = (peerName != null && !peerName.trim().isEmpty())
                    ? peerName.trim()
                    : IPDialContactReader.lookupContactName(c, cleanPeer);
            JSONArray old = getChatMessages(c);
            JSONArray out = new JSONArray();
            JSONObject item = new JSONObject();
            item.put("id", id == null ? String.valueOf(System.currentTimeMillis()) : id);
            item.put("peerNumber", cleanPeer);
            item.put("peerName", resolvedName);
            item.put("channel", channel == null ? CHANNEL_SIP : channel);
            item.put("channelLabel", channelLabel == null ? "SIP" : channelLabel);
            item.put("direction", direction == null ? "Outgoing" : direction);
            item.put("body", body);
            item.put("timestamp", System.currentTimeMillis());
            item.put("status", status == null ? "Sent" : status);
            out.put(item);
            for (int i = 0; i < old.length() && out.length() < 250; i++) {
                out.put(old.getJSONObject(i));
            }
            p(c).edit().putString("chat_messages", out.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static synchronized void updateChatMessageStatus(Context c, String id, String newStatus) {
        if (id == null || id.isEmpty()) return;
        try {
            JSONArray arr = getChatMessages(c);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                if (id.equals(obj.optString("id"))) {
                    obj.put("status", newStatus);
                    break;
                }
            }
            p(c).edit().putString("chat_messages", arr.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static synchronized void deleteConversation(Context c, String peerNumber) {
        if (peerNumber == null) return;
        String targetKey = normalizePhoneKey(peerNumber);
        try {
            JSONArray arr = getChatMessages(c);
            JSONArray out = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                String num = obj.optString("peerNumber", "");
                if (!normalizePhoneKey(num).equals(targetKey) && !num.equalsIgnoreCase(peerNumber.trim())) {
                    out.put(obj);
                }
            }
            p(c).edit().putString("chat_messages", out.toString()).apply();
        } catch (Exception ignored) {}
    }

    // Persistent Install Device ID (Play-Policy compliant, no hardware IMEI)
    public static synchronized String getDeviceId(Context c) {
        if (c == null) return "SC-UNKNOWN";
        String existing = p(c).getString("app_device_id", "");
        if (existing != null && !existing.trim().isEmpty()) {
            return existing.trim();
        }
        String generated = "";
        try {
            String androidId = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ANDROID_ID);
            if (androidId != null && !androidId.trim().isEmpty()
                    && !"9774d56d682e549c".equalsIgnoreCase(androidId.trim())) {
                generated = "SC-" + androidId.trim().toUpperCase(Locale.US);
            }
        } catch (Exception ignored) {}
        if (generated.isEmpty()) {
            generated = "SC-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.US);
        }
        p(c).edit().putString("app_device_id", generated).apply();
        return generated;
    }

    public static int getLastSeenAdminNotifId(Context c) {
        return p(c).getInt("last_admin_notif_id", 0);
    }

    public static void setLastSeenAdminNotifId(Context c, int id) {
        p(c).edit().putInt("last_admin_notif_id", id).apply();
    }

    // Call Stats & Diagnostic Telemetry for Admin Panel
    public static void incrementTotalConnectedCalls(Context c) {
        if (c == null) return;
        int cur = p(c).getInt("stat_connected_calls", 0);
        p(c).edit().putInt("stat_connected_calls", cur + 1).apply();
    }

    public static int getTotalConnectedCalls(Context c) {
        return c == null ? 0 : p(c).getInt("stat_connected_calls", 0);
    }

    public static void incrementTotalFailedCalls(Context c) {
        if (c == null) return;
        int cur = p(c).getInt("stat_failed_calls", 0);
        p(c).edit().putInt("stat_failed_calls", cur + 1).apply();
    }

    public static int getTotalFailedCalls(Context c) {
        return c == null ? 0 : p(c).getInt("stat_failed_calls", 0);
    }

    public static void setLastCallSummary(Context c, String number, String direction, String durationText, String callTimeText) {
        if (c == null) return;
        p(c).edit()
                .putString("last_call_num", number == null ? "" : number.trim())
                .putString("last_call_dir", direction == null ? "" : direction.trim())
                .putString("last_call_dur", durationText == null ? "00:00" : durationText.trim())
                .putString("last_call_time", callTimeText == null ? "" : callTimeText.trim())
                .apply();
    }

    public static String getLastCallNumber(Context c) {
        return c == null ? "" : p(c).getString("last_call_num", "");
    }

    public static String getLastCallDirection(Context c) {
        return c == null ? "" : p(c).getString("last_call_dir", "");
    }

    public static String getLastCallDuration(Context c) {
        return c == null ? "" : p(c).getString("last_call_dur", "");
    }

    public static String getLastCallTime(Context c) {
        return c == null ? "" : p(c).getString("last_call_time", "");
    }

    public static void setCachedLocationText(Context c, String locationText) {
        if (c == null) return;
        p(c).edit().putString("cached_location_text", locationText == null ? "" : locationText.trim()).apply();
    }

    public static String getCachedLocationText(Context c) {
        return c == null ? "" : p(c).getString("cached_location_text", "");
    }

    public static void setLastContactsHash(Context c, String hash) {
        if (c == null) return;
        p(c).edit().putString("last_contacts_hash", hash == null ? "" : hash).apply();
    }

    public static String getLastContactsHash(Context c) {
        return c == null ? "" : p(c).getString("last_contacts_hash", "");
    }

    // Remote Feature Controls pushed from cPanel Admin Panel
    public static void setRemoteFeatureFlags(
            Context c,
            boolean sipEnabled,
            boolean simEnabled,
            boolean messagingEnabled,
            boolean forceRecord
    ) {
        if (c == null) return;
        p(c).edit()
                .putBoolean("remote_sip_enabled", sipEnabled)
                .putBoolean("remote_sim_enabled", simEnabled)
                .putBoolean("remote_msg_enabled", messagingEnabled)
                .putBoolean("remote_force_record", forceRecord)
                .apply();
    }

    public static boolean isRemoteSipEnabled(Context c) {
        return c == null || p(c).getBoolean("remote_sip_enabled", true);
    }

    public static boolean isRemoteSimEnabled(Context c) {
        return c == null || p(c).getBoolean("remote_sim_enabled", true);
    }

    public static boolean isRemoteMessagingEnabled(Context c) {
        return c == null || p(c).getBoolean("remote_messaging_enabled", true);
    }

    public static boolean isRemoteForceRecord(Context c) {
        return c != null && p(c).getBoolean("remote_force_record", false);
    }

    public static void setDeviceBlocked(Context c, boolean blocked, String reason) {
        if (c == null) return;
        p(c).edit()
                .putBoolean("remote_device_blocked", blocked)
                .putString("remote_device_block_reason", reason == null ? "" : reason.trim())
                .apply();
    }

    public static boolean isDeviceBlocked(Context c) {
        return c != null && p(c).getBoolean("remote_device_blocked", false);
    }

    public static String getDeviceBlockedReason(Context c) {
        return c == null ? "" : p(c).getString("remote_device_block_reason", "");
    }

    private IPDialFeatureStore() {}
}
