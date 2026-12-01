package com.example;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;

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

    // Call Recording & Disclosure
    public static void setAutoRecord(Context c, boolean v) {
        p(c).edit().putBoolean("auto_record", v).apply();
    }

    public static boolean isAutoRecord(Context c) {
        return p(c).getBoolean("auto_record", false);
    }

    public static void setRecordingToneEnabled(Context c, boolean v) {
        p(c).edit().putBoolean("recording_tone", v).apply();
    }

    public static boolean isRecordingToneEnabled(Context c) {
        return p(c).getBoolean("recording_tone", true);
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
            JSONArray old = getCallHistory(c);
            JSONArray out = new JSONArray();
            JSONObject item = new JSONObject();
            item.put("channel", channel == null ? "SIP" : channel);
            item.put("direction", direction == null ? "Outgoing" : direction);
            item.put("number", number.trim());
            item.put("name", contactName == null ? "" : contactName.trim());
            item.put("timestamp", System.currentTimeMillis());
            item.put("duration", durationSec);
            item.put("connected", connected);
            out.put(item);
            for (int i = 0; i < old.length() && out.length() < 100; i++) {
                out.put(old.getJSONObject(i));
            }
            cfg(c).edit().putString("sip_history", out.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static void clearCallHistory(Context c) {
        cfg(c).edit().putString("sip_history", "[]").apply();
    }

    private IPDialFeatureStore() {}
}
