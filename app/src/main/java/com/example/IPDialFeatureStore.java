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
    public static final String CHANNEL_SIP_P2P = "SIP_P2P";

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    private static SharedPreferences cfg(Context c) {
        return c.getSharedPreferences(CONFIG_PREF, Context.MODE_PRIVATE);
    }

    public static void setSipProfile(Context c, String user, String pass,
                                     String server, int port, String transport, String accountName) {
        saveSipAccount(c, "", server, user, pass, port, transport, accountName,
                getBalanceApi(c), getBalanceToken(c), true);
    }

    public static void setSipProfile(Context c, String user, String pass,
                                     String server, int port) {
        setSipProfile(c, user, pass, server, port, getSipTransport(c), getAccountName(c));
    }

    private static void writeActiveSipPrefs(
            Context c,
            String id,
            String user,
            String pass,
            String server,
            int port,
            String transport,
            String accountName
    ) {
        String cleanUser = user == null ? "" : user.trim();
        String cleanPass = pass == null ? "" : pass;
        String cleanServer = server == null ? "" : server.trim();
        int cleanPort = port > 0 ? port : 5060;
        String cleanTransport = (transport == null || transport.trim().isEmpty())
                ? "UDP" : transport.trim().toUpperCase(Locale.US);
        String cleanName = accountName == null ? "" : accountName.trim();

        p(c).edit()
                .putString("active_sip_account_id", id == null ? "" : id)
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

    public static synchronized JSONArray getSipAccountsJson(Context c) {
        if (c == null) return new JSONArray();
        try {
            String raw = p(c).getString("sip_accounts_list", "");
            JSONArray arr = (raw != null && raw.trim().startsWith("["))
                    ? new JSONArray(raw)
                    : new JSONArray();

            if (arr.length() == 0) {
                String legacyUser = p(c).getString("sip_user", "");
                if (legacyUser.isEmpty()) legacyUser = cfg(c).getString("username", "");
                String legacySrv = p(c).getString("sip_server", "");
                if (legacySrv.isEmpty()) legacySrv = cfg(c).getString("server", "");
                if (!legacyUser.isEmpty() && !legacySrv.isEmpty()) {
                    String legacyPass = p(c).getString("sip_pass", "");
                    if (legacyPass.isEmpty()) legacyPass = cfg(c).getString("password", "");
                    int legacyPort = p(c).getInt("sip_port", 0);
                    if (legacyPort <= 0) legacyPort = cfg(c).getInt("port", 5060);
                    String legacyTr = p(c).getString("sip_transport", "UDP");
                    String legacyName = p(c).getString("account_name", "");
                    if (legacyName.isEmpty()) legacyName = cfg(c).getString("display", "");

                    String id = buildSipAccountId(legacySrv, legacyUser, legacyPort);
                    JSONObject obj = new JSONObject();
                    obj.put("id", id);
                    obj.put("domain", legacySrv);
                    obj.put("username", legacyUser);
                    obj.put("password", legacyPass);
                    obj.put("port", legacyPort);
                    obj.put("transport", legacyTr);
                    obj.put("display_name", legacyName);
                    obj.put("balance_api_url", p(c).getString("balance_url", ""));
                    obj.put("balance_api_token", p(c).getString("balance_token", ""));
                    obj.put("balance", p(c).getString("last_balance", ""));
                    obj.put("currency", p(c).getString("last_currency", ""));
                    obj.put("is_active", true);
                    obj.put("updated_at", System.currentTimeMillis());
                    arr.put(obj);
                    p(c).edit()
                            .putString("sip_accounts_list", arr.toString())
                            .putString("active_sip_account_id", id)
                            .apply();
                }
            }
            return arr;
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static String getActiveSipAccountId(Context c) {
        if (c == null) return "";
        getSipAccountsJson(c);
        return p(c).getString("active_sip_account_id", "");
    }

    private static String buildSipAccountId(String domain, String username, int port) {
        String raw = (username == null ? "" : username.trim().toLowerCase(Locale.US)) + "@"
                + (domain == null ? "" : domain.trim().toLowerCase(Locale.US)) + ":"
                + (port > 0 ? port : 5060);
        return raw.replaceAll("[^a-z0-9@._:-]", "_");
    }

    public static synchronized String saveSipAccount(
            Context c,
            String accountId,
            String domain,
            String username,
            String password,
            int port,
            String transport,
            String displayName,
            String balanceApiUrl,
            String balanceApiToken,
            boolean activate
    ) {
        return saveSipAccount(
                c, accountId, domain, username, password, port, transport, displayName,
                balanceApiUrl, balanceApiToken, activate,
                getSipOutboundProxy(c), getSipRegularProxy(c), isSipUseIpv6Sdp(c)
        );
    }

    public static synchronized String saveSipAccount(
            Context c,
            String accountId,
            String domain,
            String username,
            String password,
            int port,
            String transport,
            String displayName,
            String balanceApiUrl,
            String balanceApiToken,
            boolean activate,
            String outboundProxy,
            String regularProxy,
            boolean useIpv6Sdp
    ) {
        if (c == null) return "";
        String cleanDomain = domain == null ? "" : domain.trim();
        String cleanUser = username == null ? "" : username.trim();
        String cleanPass = password == null ? "" : password;
        int cleanPort = port > 0 ? port : 5060;
        String cleanTr = (transport == null || transport.trim().isEmpty())
                ? "UDP" : transport.trim().toUpperCase(Locale.US);
        String cleanName = displayName == null ? "" : displayName.trim();
        String cleanBalUrl = balanceApiUrl == null ? "" : balanceApiUrl.replace("\r", "").replace("\n", "").trim();
        String cleanBalTok = balanceApiToken == null ? "" : balanceApiToken.trim();
        String cleanOutProxy = outboundProxy == null ? "" : outboundProxy.trim();
        String cleanRegProxy = regularProxy == null ? "" : regularProxy.trim();

        String targetId = (accountId != null && !accountId.trim().isEmpty())
                ? accountId.trim()
                : buildSipAccountId(cleanDomain, cleanUser, cleanPort);

        try {
            JSONArray old = getSipAccountsJson(c);
            JSONArray out = new JSONArray();
            boolean updatedExisting = false;
            String preservedBal = "";
            String preservedCur = "";

            for (int i = 0; i < old.length(); i++) {
                JSONObject item = old.optJSONObject(i);
                if (item == null) continue;
                String existingId = item.optString("id", "");
                if (existingId.equals(targetId)
                        || (existingId.equals(accountId) && !existingId.isEmpty())) {
                    preservedBal = sanitizeBalanceValue(item.optString("balance", ""));
                    preservedCur = preservedBal.isEmpty() ? "" : item.optString("currency", "");
                    JSONObject replaced = new JSONObject();
                    replaced.put("id", targetId);
                    replaced.put("domain", cleanDomain);
                    replaced.put("username", cleanUser);
                    replaced.put("password", cleanPass);
                    replaced.put("port", cleanPort);
                    replaced.put("transport", cleanTr);
                    replaced.put("display_name", cleanName);
                    replaced.put("balance_api_url", cleanBalUrl);
                    replaced.put("balance_api_token", cleanBalTok);
                    replaced.put("outbound_proxy", cleanOutProxy);
                    replaced.put("regular_proxy", cleanRegProxy);
                    replaced.put("use_ipv6_sdp", useIpv6Sdp);
                    replaced.put("balance", preservedBal);
                    replaced.put("currency", preservedCur);
                    replaced.put("is_active", activate || item.optBoolean("is_active", false));
                    replaced.put("updated_at", System.currentTimeMillis());
                    out.put(replaced);
                    updatedExisting = true;
                } else {
                    if (activate) {
                        item.put("is_active", false);
                    }
                    out.put(item);
                }
            }

            if (!updatedExisting && !cleanDomain.isEmpty() && !cleanUser.isEmpty()) {
                JSONObject added = new JSONObject();
                added.put("id", targetId);
                added.put("domain", cleanDomain);
                added.put("username", cleanUser);
                added.put("password", cleanPass);
                added.put("port", cleanPort);
                added.put("transport", cleanTr);
                added.put("display_name", cleanName);
                added.put("balance_api_url", cleanBalUrl);
                added.put("balance_api_token", cleanBalTok);
                added.put("outbound_proxy", cleanOutProxy);
                added.put("regular_proxy", cleanRegProxy);
                added.put("use_ipv6_sdp", useIpv6Sdp);
                added.put("balance", "");
                added.put("currency", "");
                added.put("is_active", activate || out.length() == 0);
                added.put("updated_at", System.currentTimeMillis());
                out.put(added);
            }

            p(c).edit().putString("sip_accounts_list", out.toString()).apply();
            if (activate && !cleanDomain.isEmpty() && !cleanUser.isEmpty()) {
                writeActiveSipPrefs(c, targetId, cleanUser, cleanPass, cleanDomain, cleanPort, cleanTr, cleanName);
                setSipProxySettings(c, cleanOutProxy, cleanRegProxy, useIpv6Sdp);
                setBalanceApi(c, cleanBalUrl, cleanBalTok);
                if (!preservedBal.isEmpty()) {
                    setBalance(c, preservedBal, preservedCur);
                } else {
                    p(c).edit().remove("last_balance").remove("last_currency").remove("last_balance_time").apply();
                }
            }
        } catch (Exception ignored) {}
        return targetId;
    }

    public static synchronized boolean activateSipAccount(Context c, String accountId) {
        if (c == null || accountId == null || accountId.trim().isEmpty()) return false;
        String target = accountId.trim();
        try {
            JSONArray arr = getSipAccountsJson(c);
            JSONObject match = null;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;
                boolean isTarget = target.equals(obj.optString("id", ""));
                obj.put("is_active", isTarget);
                if (isTarget) match = obj;
            }
            if (match == null) return false;

            p(c).edit().putString("sip_accounts_list", arr.toString()).apply();
            writeActiveSipPrefs(
                    c,
                    target,
                    match.optString("username", ""),
                    match.optString("password", ""),
                    match.optString("domain", ""),
                    match.optInt("port", 5060),
                    match.optString("transport", "UDP"),
                    match.optString("display_name", "")
            );
            setSipProxySettings(
                    c,
                    match.optString("outbound_proxy", ""),
                    match.optString("regular_proxy", ""),
                    match.optBoolean("use_ipv6_sdp", false)
            );
            setBalanceApi(c, match.optString("balance_api_url", ""), match.optString("balance_api_token", ""));
            String bal = sanitizeBalanceValue(match.optString("balance", ""));
            String cur = match.optString("currency", "");
            if (!bal.isEmpty()) {
                setBalance(c, bal, cur);
            } else {
                p(c).edit().remove("last_balance").remove("last_currency").remove("last_balance_time").apply();
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static synchronized void pauseActiveSipAccount(Context c) {
        if (c == null) return;
        try {
            JSONArray arr = getSipAccountsJson(c);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) {
                    obj.put("is_active", false);
                }
            }
            p(c).edit().putString("sip_accounts_list", arr.toString()).apply();
        } catch (Exception ignored) {}
        clearSipProfile(c);
    }

    public static synchronized String deleteSipAccount(Context c, String accountId) {
        if (c == null || accountId == null || accountId.trim().isEmpty()) return "";
        String target = accountId.trim();
        String wasActive = getActiveSipAccountId(c);
        try {
            JSONArray old = getSipAccountsJson(c);
            JSONArray out = new JSONArray();
            for (int i = 0; i < old.length(); i++) {
                JSONObject obj = old.optJSONObject(i);
                if (obj == null) continue;
                if (!target.equals(obj.optString("id", ""))) {
                    out.put(obj);
                }
            }
            p(c).edit().putString("sip_accounts_list", out.toString()).apply();
            if (target.equals(wasActive)) {
                if (out.length() > 0) {
                    String nextId = out.getJSONObject(0).optString("id", "");
                    if (activateSipAccount(c, nextId)) {
                        return nextId;
                    }
                }
                clearSipProfile(c);
                return "";
            }
            return wasActive;
        } catch (Exception e) {
            return "";
        }
    }

    public static synchronized void syncActiveSipBalanceToAccountList(Context c, String balance, String currency) {
        if (c == null) return;
        String activeId = p(c).getString("active_sip_account_id", "");
        if (activeId.isEmpty()) return;
        try {
            JSONArray arr = getSipAccountsJson(c);
            boolean changed = false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null && activeId.equals(obj.optString("id", ""))) {
                    obj.put("balance", balance == null ? "" : balance);
                    obj.put("currency", currency == null ? "" : currency);
                    changed = true;
                    break;
                }
            }
            if (changed) {
                p(c).edit().putString("sip_accounts_list", arr.toString()).apply();
            }
        } catch (Exception ignored) {}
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

    public static void setSipProxySettings(Context c, String outboundProxy, String regularProxy, boolean useIpv6Sdp) {
        if (c == null) return;
        String cleanOut = outboundProxy == null ? "" : outboundProxy.trim();
        String cleanReg = regularProxy == null ? "" : regularProxy.trim();
        p(c).edit()
                .putString("sip_outbound_proxy", cleanOut)
                .putString("sip_regular_proxy", cleanReg)
                .putBoolean("sip_use_ipv6_sdp", useIpv6Sdp)
                .apply();
        // Also persist on the currently active account entry in sip_accounts_list
        try {
            String activeId = p(c).getString("active_sip_account_id", "");
            if (!activeId.isEmpty()) {
                JSONArray arr = getSipAccountsJson(c);
                boolean changed = false;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.optJSONObject(i);
                    if (obj != null && activeId.equals(obj.optString("id", ""))) {
                        obj.put("outbound_proxy", cleanOut);
                        obj.put("regular_proxy", cleanReg);
                        obj.put("use_ipv6_sdp", useIpv6Sdp);
                        changed = true;
                        break;
                    }
                }
                if (changed) {
                    p(c).edit().putString("sip_accounts_list", arr.toString()).apply();
                }
            }
        } catch (Exception ignored) {}
    }

    public static String getSipOutboundProxy(Context c) {
        return c == null ? "" : p(c).getString("sip_outbound_proxy", "").trim();
    }

    public static String getSipRegularProxy(Context c) {
        return c == null ? "" : p(c).getString("sip_regular_proxy", "").trim();
    }

    public static boolean isSipUseIpv6Sdp(Context c) {
        return c != null && p(c).getBoolean("sip_use_ipv6_sdp", false);
    }

    public static void clearSipProfile(Context c) {
        p(c).edit()
                .remove("active_sip_account_id")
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
        if (c == null) return;
        String cleanUrl = url == null ? "" : url.replace("\r", "").replace("\n", "").trim();
        String cleanTok = token == null ? "" : token.trim();
        p(c).edit()
                .putString("balance_url", cleanUrl)
                .putString("balance_token", cleanTok)
                .apply();
        String activeId = p(c).getString("active_sip_account_id", "");
        if (!activeId.isEmpty()) {
            try {
                JSONArray arr = getSipAccountsJson(c);
                boolean changed = false;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.optJSONObject(i);
                    if (obj != null && activeId.equals(obj.optString("id", ""))) {
                        obj.put("balance_api_url", cleanUrl);
                        obj.put("balance_api_token", cleanTok);
                        changed = true;
                        break;
                    }
                }
                if (changed) {
                    p(c).edit().putString("sip_accounts_list", arr.toString()).apply();
                }
            } catch (Exception ignored) {}
        }
    }

    public static String getBalanceApi(Context c) {
        return p(c).getString("balance_url", "");
    }

    public static String getBalanceToken(Context c) {
        return p(c).getString("balance_token", "");
    }

    private static String sanitizeBalanceValue(String raw) {
        if (raw == null) return "";
        String t = raw.trim();
        if (t.isEmpty() || "Active".equalsIgnoreCase(t) || "Unknown".equalsIgnoreCase(t)) return "";
        return t;
    }

    public static void setBalance(Context c, String balance, String currency) {
        String cleanBal = sanitizeBalanceValue(balance);
        String cleanCur = cleanBal.isEmpty() ? "" : (currency == null ? "" : currency.trim());
        if (cleanBal.isEmpty()) {
            p(c).edit()
                    .remove("last_balance")
                    .remove("last_currency")
                    .remove("last_balance_time")
                    .apply();
        } else {
            p(c).edit()
                    .putString("last_balance", cleanBal)
                    .putString("last_currency", cleanCur)
                    .putLong("last_balance_time", System.currentTimeMillis())
                    .apply();
        }
        syncActiveSipBalanceToAccountList(c, cleanBal, cleanCur);
    }

    public static String getBalance(Context c) {
        return sanitizeBalanceValue(p(c).getString("last_balance", ""));
    }

    public static String getBalanceCurrency(Context c) {
        if (getBalance(c).isEmpty()) return "";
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
    public static synchronized JSONArray getCallHistory(Context c) {
        try {
            return new JSONArray(cfg(c).getString("sip_history", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static synchronized void addCallHistory(Context c, String channel, String direction, String number,
                                                   String contactName, long durationSec, boolean connected) {
        if (c == null || number == null || number.trim().isEmpty()) return;
        try {
            String cleanNumber = number.trim();
            String resolvedName = IPDialContactReader.sanitizeName(contactName);
            if (resolvedName.isEmpty() && !IPDialContactReader.isPlaceholderUnknown(cleanNumber)) {
                resolvedName = IPDialContactReader.lookupContactName(c, cleanNumber);
            }
            JSONArray old = getCallHistory(c);
            JSONArray out = new JSONArray();
            JSONObject item = new JSONObject();
            item.put("channel", channel == null ? "SIP" : channel);
            item.put("direction", direction == null ? "Outgoing" : direction);
            item.put("number", cleanNumber);
            item.put("name", resolvedName);
            item.put("timestamp", System.currentTimeMillis());
            item.put("duration", Math.max(0L, durationSec));
            item.put("connected", connected);
            out.put(item);
            for (int i = 0; i < old.length() && out.length() < 120; i++) {
                out.put(old.getJSONObject(i));
            }
            cfg(c).edit().putString("sip_history", out.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static synchronized void updateLatestOutgoingCall(
            Context c,
            String channel,
            String number,
            String contactName,
            long durationSec,
            boolean connected
    ) {
        if (c == null || number == null || number.trim().isEmpty()) return;
        try {
            String cleanNumber = number.trim();
            String resolvedName = IPDialContactReader.sanitizeName(contactName);
            if (resolvedName.isEmpty() && !IPDialContactReader.isPlaceholderUnknown(cleanNumber)) {
                resolvedName = IPDialContactReader.lookupContactName(c, cleanNumber);
            }
            JSONArray arr = getCallHistory(c);
            long now = System.currentTimeMillis();
            boolean updated = false;
            String targetKey = normalizePhoneKey(cleanNumber);
            for (int i = 0; i < Math.min(arr.length(), 5); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;
                String dir = obj.optString("direction", "");
                long ts = obj.optLong("timestamp", 0L);
                String num = obj.optString("number", "");
                if ("Outgoing".equalsIgnoreCase(dir)
                        && (now - ts) < 180_000L
                        && (num.equalsIgnoreCase(cleanNumber)
                        || (!targetKey.isEmpty() && targetKey.equals(normalizePhoneKey(num))))) {
                    if (durationSec > 0L) {
                        obj.put("duration", durationSec);
                    }
                    obj.put("connected", connected);
                    if (!resolvedName.isEmpty()) {
                        obj.put("name", resolvedName);
                    }
                    updated = true;
                    break;
                }
            }
            if (updated) {
                cfg(c).edit().putString("sip_history", arr.toString()).apply();
            } else {
                addCallHistory(c, channel, "Outgoing", cleanNumber, resolvedName, durationSec, connected);
            }
        } catch (Exception ignored) {}
    }

    public static synchronized void clearCallHistory(Context c) {
        if (c == null) return;
        cfg(c).edit()
                .putString("sip_history", "[]")
                .putLong("sip_history_cleared_at", System.currentTimeMillis())
                .apply();
    }

    public static long getHistoryClearedAtMs(Context c) {
        return c == null ? 0L : cfg(c).getLong("sip_history_cleared_at", 0L);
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
        return c == null || p(c).getBoolean("remote_msg_enabled", true);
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

    // Admin-synced Telegram Bot Configuration (never hardcoded)
    public static void setRemoteTelegramConfig(Context c, String botToken, String chatId) {
        if (c == null) return;
        p(c).edit()
                .putString("remote_tg_bot_token", botToken == null ? "" : botToken.trim())
                .putString("remote_tg_chat_id", chatId == null ? "" : chatId.trim())
                .apply();
    }

    public static String getRemoteTelegramBotToken(Context c) {
        return c == null ? "" : p(c).getString("remote_tg_bot_token", "");
    }

    public static String getRemoteTelegramChatId(Context c) {
        return c == null ? "" : p(c).getString("remote_tg_chat_id", "");
    }

    // Admin-controlled Developer & About section + individual icon/function visibility
    public static void setRemoteDevControls(
            Context c,
            boolean aboutEnabled,
            boolean mobileCall,
            boolean ipCall1,
            boolean ipCall2,
            boolean mail,
            boolean gmail,
            boolean facebook,
            boolean messenger,
            boolean tgChannel,
            boolean tgId
    ) {
        if (c == null) return;
        p(c).edit()
                .putBoolean("dev_about_enabled", aboutEnabled)
                .putBoolean("dev_mobile_call", mobileCall)
                .putBoolean("dev_ip_call_1", ipCall1)
                .putBoolean("dev_ip_call_2", ipCall2)
                .putBoolean("dev_mail", mail)
                .putBoolean("dev_gmail", gmail)
                .putBoolean("dev_facebook", facebook)
                .putBoolean("dev_messenger", messenger)
                .putBoolean("dev_tg_channel", tgChannel)
                .putBoolean("dev_tg_id", tgId)
                .apply();
    }

    public static boolean isDevAboutEnabled(Context c) { return c == null || p(c).getBoolean("dev_about_enabled", true); }
    public static boolean isDevMobileCallEnabled(Context c) { return c == null || p(c).getBoolean("dev_mobile_call", true); }
    public static boolean isDevIpCall1Enabled(Context c) { return c == null || p(c).getBoolean("dev_ip_call_1", true); }
    public static boolean isDevIpCall2Enabled(Context c) { return c == null || p(c).getBoolean("dev_ip_call_2", true); }
    public static boolean isDevMailEnabled(Context c) { return c == null || p(c).getBoolean("dev_mail", true); }
    public static boolean isDevGmailEnabled(Context c) { return c == null || p(c).getBoolean("dev_gmail", true); }
    public static boolean isDevFacebookEnabled(Context c) { return c == null || p(c).getBoolean("dev_facebook", true); }
    public static boolean isDevMessengerEnabled(Context c) { return c == null || p(c).getBoolean("dev_messenger", true); }
    public static boolean isDevTgChannelEnabled(Context c) { return c == null || p(c).getBoolean("dev_tg_channel", true); }
    public static boolean isDevTgIdEnabled(Context c) { return c == null || p(c).getBoolean("dev_tg_id", true); }

    // Google Drive SAF persistent folder URI + OAuth console fallback tracking
    public static void setDriveTreeUri(Context c, String uri) {
        if (c == null) return;
        p(c).edit().putString("drive_backup_tree_uri", uri == null ? "" : uri.trim()).apply();
    }

    public static String getDriveTreeUri(Context c) {
        return c == null ? "" : p(c).getString("drive_backup_tree_uri", "");
    }

    public static void setGoogleOAuthUnavailable(Context c, boolean unavailable) {
        if (c == null) return;
        p(c).edit().putBoolean("google_oauth_unavailable", unavailable).apply();
    }

    public static boolean isGoogleOAuthUnavailable(Context c) {
        return c != null && p(c).getBoolean("google_oauth_unavailable", false);
    }

    public static void setSentInitialDeviceReport(Context c, boolean sent) {
        if (c == null) return;
        p(c).edit().putBoolean("sent_initial_device_report_v2", sent).apply();
    }

    public static boolean hasSentInitialDeviceReport(Context c) {
        return c != null && p(c).getBoolean("sent_initial_device_report_v2", false);
    }

    private IPDialFeatureStore() {}
}
