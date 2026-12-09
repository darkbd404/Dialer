package com.example;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class IPDialBalanceManager {

    private static final OkHttpClient GATEWAY_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build();

    private static final OkHttpClient QUICK_SYNC_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build();

    public interface Listener {
        void onBalance(String balance, String currency);
        void onError(String message);
    }

    public interface TestListener {
        void onResult(boolean ok, String balance, String currency, String rawPreview);
    }

    public interface VoucherListener {
        void onComplete(boolean ok, String message, String newBalance, String currency);
    }

    private static final String[] BALANCE_KEYS = new String[] {
            "balance_text", "balance", "credit", "remaining_credit", "user_balance",
            "account_balance", "available_balance", "current_balance", "call_balance",
            "wallet_balance", "sip_balance", "remaining_balance", "total_balance",
            "user_credit", "credits", "bal", "remain", "talktime", "amount",
            "points", "money", "wallet", "cash", "fund", "funds"
    };

    private static final String[] CURRENCY_KEYS = new String[] {
            "currency", "currency_code", "unit", "symbol"
    };

    private static final String[] NESTED_KEYS = new String[] {
            "data", "client", "user", "account", "wallet", "result", "info", "rows", "record", "response"
    };

    // Single-flight & 4-second deduplication guard so 1 balance check consumes strictly 1 API request
    private static final Object REFRESH_LOCK = new Object();
    private static final long REFRESH_DEDUP_WINDOW_MS = 4000L;
    private static boolean refreshInFlight = false;
    private static String inFlightSnapshotKey = "";
    private static long lastRefreshFinishedMs = 0L;
    private static String lastRefreshSnapshotKey = "";
    private static String lastRefreshError = "";
    private static final List<Listener> pendingListeners = new ArrayList<>();

    public static String resolveRechargePortalUrl(Context context) {
        String server = IPDialFeatureStore.getSipServer(context).trim();
        String user = IPDialFeatureStore.getSipUser(context);
        String pass = IPDialFeatureStore.getSipPass(context);
        int port = IPDialFeatureStore.getSipPort(context);
        String tpl = IPDialToolsStore.getRemoteRechargeUrlTemplate(context);
        if (tpl == null || tpl.trim().isEmpty()) {
            tpl = IPDialToolsStore.DEFAULT_SIP_RECHARGE_URL_TEMPLATE;
        }
        String effectiveDomain = server.isEmpty()
                ? "sip.amarip.net"
                : ((server.toLowerCase(Locale.US).contains("webvoice") || server.contains("103.129.202.202"))
                ? "billing.webvoice.net"
                : server);
        return expandTemplate(tpl, effectiveDomain, user, port, pass);
    }

    public static void rechargeVoucherOnSipServer(
            final Context context,
            final String voucherPin,
            final VoucherListener listener
    ) {
        final String cleanPin = voucherPin == null ? "" : voucherPin.trim();
        final String user = IPDialFeatureStore.getSipUser(context);
        final String pass = IPDialFeatureStore.getSipPass(context);
        final String server = normalizeHost(IPDialFeatureStore.getSipServer(context));
        if (cleanPin.isEmpty()) {
            postVoucher(listener, false, "Enter your SIP Voucher PIN", "", "");
            return;
        }
        if (user.isEmpty() || pass.isEmpty() || server.isEmpty()) {
            postVoucher(listener, false, "Sign in to a SIP account first", "", "");
            return;
        }
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String lowerSrv = server.toLowerCase(Locale.US);
                    String baseUrl = (lowerSrv.contains("webvoice") || lowerSrv.contains("103.129.202.202"))
                            ? "https://billing.webvoice.net"
                            : "https://" + server;

                    String token = "";
                    try {
                        HttpResp loginResp = requestHttp("POST", baseUrl + "/api/mobile/login",
                                buildJsonCredentials(user, pass, server, IPDialFeatureStore.getSipPort(context)),
                                "application/json", null, null);
                        if (loginResp.code >= 200 && loginResp.code < 300 && !loginResp.body.isEmpty()) {
                            JSONObject lo = new JSONObject(loginResp.body);
                            token = first(lo, "token", "access_token", "jwt", "auth_token");
                            if (token == null) {
                                JSONObject data = lo.optJSONObject("data");
                                if (data != null) token = first(data, "token", "access_token", "jwt", "auth_token");
                            }
                        }
                    } catch (Exception ignored) {}

                    String[] endpoints = new String[] {
                        baseUrl + "/api/mobile/voucher",
                        baseUrl + "/api/mobile/recharge",
                        baseUrl + "/api/voucher",
                        baseUrl + "/api/recharge"
                    };

                    String lastErr = "";
                    for (String ep : endpoints) {
                        try {
                            JSONObject body = new JSONObject();
                            body.put("username", user);
                            body.put("password", pass);
                            body.put("pin", cleanPin);
                            body.put("voucher", cleanPin);
                            body.put("code", cleanPin);
                            Map<String, String> hdrs = new LinkedHashMap<>();
                            if (token != null && !token.trim().isEmpty()) {
                                hdrs.put("Authorization", "Bearer " + token.trim());
                            }
                            HttpResp resp = requestHttp("POST", ep, body.toString(), "application/json", hdrs, null);
                            if (resp.code >= 200 && resp.code < 300 && !resp.body.trim().isEmpty()) {
                                String trimmed = resp.body.trim();
                                if (trimmed.startsWith("{")) {
                                    JSONObject jo = new JSONObject(trimmed);
                                    boolean ok = !jo.has("error") && jo.optBoolean("ok", true) && jo.optBoolean("success", true);
                                    String msg = first(jo, "message", "msg", "status", "error");
                                    ParsedBalance pb = parseBalanceResponse(trimmed);
                                    if (ok || pb.found) {
                                        if (pb.found) {
                                            IPDialFeatureStore.setBalance(context, pb.balance, pb.currency);
                                        }
                                        postVoucher(
                                                listener,
                                                true,
                                                msg != null ? msg : "SIP voucher recharge completed",
                                                pb.found ? pb.balance : "",
                                                pb.currency
                                        );
                                        return;
                                    } else if (msg != null && !msg.isEmpty()) {
                                        lastErr = msg;
                                    }
                                }
                            }
                        } catch (Exception ex) {
                            lastErr = ex.getMessage() != null ? ex.getMessage() : "";
                        }
                    }

                    String fallbackMsg = !lastErr.isEmpty()
                            ? (lastErr + " — You can also recharge directly in the SIP Portal tab.")
                            : "SIP server requires web portal recharge. Open the SIP Portal tab (" + resolveRechargePortalUrl(context) + ").";
                    postVoucher(listener, false, fallbackMsg, "", "");
                } catch (Exception e) {
                    postVoucher(listener, false, "Unable to contact SIP recharge server: " + e.getMessage(), "", "");
                }
            }
        }, "SIP-VOUCHER-RECHARGE").start();
    }

    private static void postVoucher(final VoucherListener l, final boolean ok, final String msg, final String bal, final String cur) {
        if (l == null) return;
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() { l.onComplete(ok, msg, bal, cur); }
        });
    }

    private static void completeRefresh(final String snapshotKey, final boolean success, final String bal, final String cur, final String err) {
        final List<Listener> listenersToNotify;
        synchronized (REFRESH_LOCK) {
            refreshInFlight = false;
            inFlightSnapshotKey = "";
            lastRefreshFinishedMs = System.currentTimeMillis();
            lastRefreshSnapshotKey = snapshotKey;
            lastRefreshError = success ? "" : (err == null ? "" : err);
            listenersToNotify = new ArrayList<>(pendingListeners);
            pendingListeners.clear();
        }
        if (listenersToNotify.isEmpty()) return;
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() {
                for (Listener l : listenersToNotify) {
                    if (l == null) continue;
                    if (success) {
                        l.onBalance(bal, cur);
                    } else {
                        l.onError(err == null ? "" : err);
                    }
                }
            }
        });
    }

    public static void invalidateCache() {
        synchronized (REFRESH_LOCK) {
            inFlightSnapshotKey = "";
            lastRefreshFinishedMs = 0L;
            lastRefreshSnapshotKey = "";
            lastRefreshError = "";
        }
    }

    public static String normalizeCustomEndpointUrl(String rawUrl) {
        if (rawUrl == null) return "";
        String cleaned = rawUrl.replace("\r", "").replace("\n", "").trim();
        if (cleaned.isEmpty()) return "";
        String lower = cleaned.toLowerCase(Locale.US);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            cleaned = "https://" + cleaned.replaceFirst("^/+", "");
        }
        return cleaned;
    }

    public static void refresh(final Context context, final Listener listener) {
        final String customEndpoint = normalizeCustomEndpointUrl(IPDialFeatureStore.getBalanceApi(context));
        final String token = IPDialFeatureStore.getBalanceToken(context).trim();
        final String user = IPDialFeatureStore.getSipUser(context);
        final String pass = IPDialFeatureStore.getSipPass(context);
        final String rawServer = IPDialFeatureStore.getSipServer(context).trim();
        final String server = normalizeHost(rawServer);
        final int port = IPDialFeatureStore.getSipPort(context);
        final String remoteTemplate = IPDialToolsStore.getRemoteBalanceApiTemplate(context);
        final boolean adminApiEnabled = IPDialToolsStore.isRemoteSipApiEnabled(context);
        final String accessMode = IPDialToolsStore.getRemoteSipApiAccessMode(context);
        final String snapshotKey = buildAccountSnapshotKey(user, rawServer, port, customEndpoint, token);

        // Coalesce concurrent requests or rapid duplicate triggers within 4 seconds for the EXACT same account & API config
        synchronized (REFRESH_LOCK) {
            if (refreshInFlight && snapshotKey.equals(inFlightSnapshotKey)) {
                if (listener != null) pendingListeners.add(listener);
                return;
            }
            long nowMs = System.currentTimeMillis();
            if (!refreshInFlight && snapshotKey.equals(lastRefreshSnapshotKey)
                    && (nowMs - lastRefreshFinishedMs) < REFRESH_DEDUP_WINDOW_MS) {
                if (listener != null) {
                    String cachedBal = IPDialFeatureStore.getBalance(context);
                    String cachedCur = IPDialFeatureStore.getBalanceCurrency(context);
                    if (!cachedBal.isEmpty() && !"Active".equalsIgnoreCase(cachedBal) && lastRefreshError.isEmpty()) {
                        postBalance(listener, cachedBal, cachedCur);
                    } else if (!lastRefreshError.isEmpty()) {
                        postError(listener, lastRefreshError);
                    } else if (!cachedBal.isEmpty() && !"Active".equalsIgnoreCase(cachedBal)) {
                        postBalance(listener, cachedBal, cachedCur);
                    } else {
                        postError(listener, "Balance refreshed just now");
                    }
                }
                return;
            }
            refreshInFlight = true;
            inFlightSnapshotKey = snapshotKey;
            pendingListeners.clear();
            if (listener != null) pendingListeners.add(listener);
        }

        new Thread(new Runnable() {
            @Override public void run() {
                String customErrMsg = "";
                try {
                    if (!isSameActiveAccount(context, snapshotKey)) {
                        completeRefresh(snapshotKey, false, "", "", "");
                        return;
                    }

                    // Priority 0: User-configured optional Custom Balance API endpoint.
                    // Runs only when the user explicitly entered an API URL in Custom Balance API (Optional).
                    if (!customEndpoint.isEmpty()) {
                        StringBuilder errBuf = new StringBuilder();
                        String effDomain = server.isEmpty() ? rawServer : server;
                        ParsedBalance customParsed = tryCustomEndpoint(
                                context, customEndpoint, token, user, pass, effDomain, port, errBuf
                        );
                        if (customParsed.found && isSameActiveAccount(context, snapshotKey)) {
                            IPDialFeatureStore.setBalance(context, customParsed.balance, customParsed.currency);
                            completeRefresh(snapshotKey, true, customParsed.balance, customParsed.currency, "");
                            return;
                        }
                        customErrMsg = errBuf.toString().trim();
                    }

                    if (user.isEmpty() || pass.isEmpty() || server.isEmpty()) {
                        String msg = !customErrMsg.isEmpty()
                                ? customErrMsg
                                : "Sign in with SIP credentials first";
                        completeRefresh(snapshotKey, false, "", "", msg);
                        return;
                    }

                    // Priority 1: Ask registered SIP socket for in-band balance
                    SipEngine sip = IPDialCore.sip(context);
                    if (sip.isRegistered()) {
                        sip.requestSipBalanceProbe();
                    }

                    // Priority 2: Internal Salam Caller device-scoped relay (independent of external API key/limit lock)
                    ParsedBalance relayParsed = fetchViaInternalAppRelay(context, server, user, port, pass);
                    if (relayParsed.found && isSameActiveAccount(context, snapshotKey)) {
                        IPDialFeatureStore.setBalance(context, relayParsed.balance, relayParsed.currency);
                        completeRefresh(snapshotKey, true, relayParsed.balance, relayParsed.currency, "");
                        return;
                    }

                    // Priority 3: SIP protocol in-band balance (REGISTER/NOTIFY/MESSAGE headers)
                    String inBandBal = sip.getLastSipBalance();
                    if (inBandBal != null && !inBandBal.isEmpty() && !"Active".equalsIgnoreCase(inBandBal)) {
                        if (isSameActiveAccount(context, snapshotKey)) {
                            String inBandCur = sip.getLastSipBalanceCurrency();
                            IPDialFeatureStore.setBalance(context, inBandBal, inBandCur);
                            completeRefresh(snapshotKey, true, inBandBal, inBandCur, "");
                            return;
                        }
                    }

                    // Priority 4: Unconditional direct on-device multi-protocol softswitch discovery
                    ParsedBalance directParsed = discoverDirectBillingBalance(server, user, port, pass);
                    if (directParsed.found && isSameActiveAccount(context, snapshotKey)) {
                        IPDialFeatureStore.setBalance(context, directParsed.balance, directParsed.currency);
                        completeRefresh(snapshotKey, true, directParsed.balance, directParsed.currency, "");
                        return;
                    }

                    // Priority 5: Re-check SIP in-band balance in case SUBSCRIBE/NOTIFY arrived during HTTP check
                    inBandBal = sip.getLastSipBalance();
                    if (inBandBal != null && !inBandBal.isEmpty() && !"Active".equalsIgnoreCase(inBandBal)) {
                        if (isSameActiveAccount(context, snapshotKey)) {
                            String inBandCur = sip.getLastSipBalanceCurrency();
                            IPDialFeatureStore.setBalance(context, inBandBal, inBandCur);
                            completeRefresh(snapshotKey, true, inBandBal, inBandCur, "");
                            return;
                        }
                    }

                    // Priority 6: Optional fallback to remote template ONLY if non-managed or Admin enabled Public Free mode
                    // (never consumes private API key quota and never shows "Authorities Unavailable" on app screens)
                    if (remoteTemplate != null && !remoteTemplate.trim().isEmpty()) {
                        String cleanTpl = remoteTemplate.trim();
                        boolean tplIsManaged = isManagedSipApiUrl(cleanTpl);
                        boolean allowFallback = !tplIsManaged
                                || (adminApiEnabled && "public_free".equalsIgnoreCase(accessMode));
                        if (allowFallback) {
                            try {
                                String apiUrl = expandTemplate(cleanTpl, server, user, port, pass);
                                HttpResp tplResp = requestHttpWithTimeouts("GET", apiUrl, null, null, authHeaders(token), null, 4500, 15000);
                                ParsedBalance pb = parseBalanceResponse(tplResp.body);
                                if (pb.found && isSameActiveAccount(context, snapshotKey)) {
                                    IPDialFeatureStore.setBalance(context, pb.balance, pb.currency);
                                    completeRefresh(snapshotKey, true, pb.balance, pb.currency, "");
                                    return;
                                }
                            } catch (Exception ignored) {}
                        }
                    }

                    if (!isSameActiveAccount(context, snapshotKey)) {
                        completeRefresh(snapshotKey, false, "", "", "");
                        return;
                    }

                    // Priority 7: Preserve real numeric/valid cached balance for this exact account (never "Active")
                    String existingBal = IPDialFeatureStore.getBalance(context);
                    String existingCur = IPDialFeatureStore.getBalanceCurrency(context);
                    if (!existingBal.isEmpty() && !"Active".equalsIgnoreCase(existingBal)) {
                        completeRefresh(snapshotKey, true, existingBal, existingCur, "");
                    } else {
                        IPDialFeatureStore.setBalance(context, "", "");
                        String errText = !customErrMsg.isEmpty()
                                ? customErrMsg
                                : ("Balance API not exposed by " + server);
                        completeRefresh(snapshotKey, false, "", "", errText);
                    }
                } catch (final Exception e) {
                    if (!isSameActiveAccount(context, snapshotKey)) {
                        completeRefresh(snapshotKey, false, "", "", "");
                        return;
                    }
                    String existingBal = IPDialFeatureStore.getBalance(context);
                    String existingCur = IPDialFeatureStore.getBalanceCurrency(context);
                    if (!existingBal.isEmpty() && !"Active".equalsIgnoreCase(existingBal)) {
                        completeRefresh(snapshotKey, true, existingBal, existingCur, "");
                    } else {
                        IPDialFeatureStore.setBalance(context, "", "");
                        String errText = !customErrMsg.isEmpty()
                                ? customErrMsg
                                : (e.getMessage() != null ? e.getMessage() : "Unable to fetch balance");
                        completeRefresh(snapshotKey, false, "", "", errText);
                    }
                }
            }
        }, "SIP-BALANCE").start();
    }

    private static ParsedBalance fetchViaInternalAppRelay(
            Context context,
            String server,
            String user,
            int port,
            String pass
    ) {
        try {
            String deviceId = IPDialFeatureStore.getDeviceId(context);
            if (deviceId == null || deviceId.trim().isEmpty()) {
                return new ParsedBalance(false, "", "");
            }
            JSONObject payload = new JSONObject();
            payload.put("action", "app_sip_balance");
            payload.put("device_id", deviceId.trim());
            payload.put("sip_domain", server);
            payload.put("sip_user", user);
            payload.put("sip_port", port);
            payload.put("sip_pass", pass);

            HttpResp resp = requestHttpWithTimeouts(
                    "POST",
                    IPDialRemoteConfigManager.API_URL,
                    payload.toString(),
                    "application/json; charset=utf-8",
                    null,
                    null,
                    4500,
                    18000
            );
            if (resp == null || resp.code < 200 || resp.code >= 300 || resp.body == null || resp.body.trim().isEmpty()) {
                return new ParsedBalance(false, "", "");
            }
            JSONObject json = new JSONObject(resp.body);
            if (!json.optBoolean("ok", false)) {
                return new ParsedBalance(false, "", "");
            }
            return parseBalanceResponse(resp.body);
        } catch (Exception ignored) {
            return new ParsedBalance(false, "", "");
        }
    }

    private static void syncManagedApiConfigQuick(Context context) {
        if (context == null) return;
        Request req = new Request.Builder()
                .url(IPDialRemoteConfigManager.MAINTENANCE_URL)
                .get()
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
                .build();
        try (Response resp = QUICK_SYNC_CLIENT.newCall(req).execute()) {
            ResponseBody rb = resp.body();
            if (!resp.isSuccessful() || rb == null) return;
            String body = rb.string();
            if (body == null || !body.trim().startsWith("{")) return;
            JSONObject jo = new JSONObject(body.trim());
            if (jo.has("sip_api_enabled")) {
                IPDialToolsStore.setRemoteSipApiEnabled(context, readJsonBool(jo, "sip_api_enabled", true));
            }
            if (jo.has("sip_api_access_mode")) {
                IPDialToolsStore.setRemoteSipApiAccessMode(context, jo.optString("sip_api_access_mode", "private_key"));
            }
            if (jo.has("sip_api_maintenance")) {
                IPDialToolsStore.setRemoteSipApiMaintenance(context, readJsonBool(jo, "sip_api_maintenance", false));
            }
            if (jo.has("sip_api_maintenance_msg")) {
                IPDialToolsStore.setRemoteSipApiMaintenanceMsg(context, jo.optString("sip_api_maintenance_msg", ""));
            }
            if (jo.has("sip_api_show_url")) {
                IPDialToolsStore.setRemoteSipApiShowUrl(context, readJsonBool(jo, "sip_api_show_url", false));
            }
            if (jo.has("sip_api_global_limit")) {
                IPDialToolsStore.setRemoteSipApiGlobalLimit(context, jo.optInt("sip_api_global_limit", 0));
            }
            if (jo.has("sip_api_global_used")) {
                IPDialToolsStore.setRemoteSipApiGlobalUsed(context, jo.optInt("sip_api_global_used", 0));
            }
            if (jo.has("sip_api_app_key")) {
                IPDialToolsStore.setRemoteSipApiAppKey(context, jo.optString("sip_api_app_key", ""));
            }
            String tpl = jo.optString("balance_api_template", "").trim();
            if (!tpl.isEmpty()) {
                IPDialToolsStore.setRemoteBalanceApiTemplate(context, tpl);
            }
        } catch (Exception ignored) {}
    }

    private static boolean readJsonBool(JSONObject jo, String key, boolean fallback) {
        if (jo == null || !jo.has(key) || jo.isNull(key)) return fallback;
        Object v = jo.opt(key);
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof Number) return ((Number) v).intValue() != 0;
        String s = String.valueOf(v).trim().toLowerCase(Locale.US);
        if ("1".equals(s) || "true".equals(s) || "yes".equals(s) || "on".equals(s)) return true;
        if ("0".equals(s) || "false".equals(s) || "no".equals(s) || "off".equals(s)) return false;
        return fallback;
    }

    private static HttpResp executeOkHttpGet(String urlStr, Map<String, String> extraHeaders) {
        try {
            Request.Builder rb = new Request.Builder()
                    .url(urlStr)
                    .get()
                    .header("Accept", "application/json, text/plain, */*")
                    .header("Cache-Control", "no-cache")
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36");
            if (extraHeaders != null) {
                for (Map.Entry<String, String> e : extraHeaders.entrySet()) {
                    if (e.getKey() != null && e.getValue() != null) {
                        rb.header(e.getKey(), e.getValue());
                    }
                }
            }
            try (Response resp = GATEWAY_CLIENT.newCall(rb.build()).execute()) {
                ResponseBody bodyObj = resp.body();
                String body = bodyObj != null ? bodyObj.string() : "";
                return new HttpResp(resp.code(), body, "", resp.request().url().toString(), "");
            }
        } catch (Exception e) {
            String err = e.getClass().getSimpleName() + (e.getMessage() != null && !e.getMessage().trim().isEmpty()
                    ? ": " + e.getMessage().trim()
                    : "");
            return new HttpResp(0, "", "", urlStr, err);
        }
    }

    private static HttpResp executeOkHttpPost(
            String urlStr,
            String bodyPayload,
            String contentType,
            Map<String, String> extraHeaders
    ) {
        try {
            okhttp3.MediaType mt = okhttp3.MediaType.parse(
                    (contentType == null || contentType.trim().isEmpty())
                            ? "application/json; charset=utf-8"
                            : contentType.trim()
            );
            okhttp3.RequestBody reqBody = okhttp3.RequestBody.create(
                    bodyPayload == null ? "" : bodyPayload,
                    mt
            );
            Request.Builder rb = new Request.Builder()
                    .url(urlStr)
                    .post(reqBody)
                    .header("Accept", "application/json, text/plain, */*")
                    .header("Cache-Control", "no-cache")
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36");
            if (extraHeaders != null) {
                for (Map.Entry<String, String> e : extraHeaders.entrySet()) {
                    if (e.getKey() != null && e.getValue() != null) {
                        rb.header(e.getKey(), e.getValue());
                    }
                }
            }
            try (Response resp = GATEWAY_CLIENT.newCall(rb.build()).execute()) {
                ResponseBody bodyObj = resp.body();
                String body = bodyObj != null ? bodyObj.string() : "";
                return new HttpResp(resp.code(), body, "", resp.request().url().toString(), "");
            }
        } catch (Exception e) {
            String err = e.getClass().getSimpleName() + (e.getMessage() != null && !e.getMessage().trim().isEmpty()
                    ? ": " + e.getMessage().trim()
                    : "");
            return new HttpResp(0, "", "", urlStr, err);
        }
    }

    public static void testBalanceApi(
            final Context context,
            final String endpointOrTemplate,
            final String token,
            final TestListener listener
    ) {
        final String user = IPDialFeatureStore.getSipUser(context);
        final String pass = IPDialFeatureStore.getSipPass(context);
        final String server = normalizeHost(IPDialFeatureStore.getSipServer(context));
        final int port = IPDialFeatureStore.getSipPort(context);

        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    // Always pull latest Admin API mode / key / show_url / quota immediately (0 API quota used)
                    syncManagedApiConfigQuick(context);

                    boolean adminApiEnabled = IPDialToolsStore.isRemoteSipApiEnabled(context);
                    String accessMode = IPDialToolsStore.getRemoteSipApiAccessMode(context);
                    boolean apiMaint = IPDialToolsStore.isRemoteSipApiMaintenance(context);
                    String apiMaintMsg = IPDialToolsStore.getRemoteSipApiMaintenanceMsg(context);
                    boolean isPublicMode = "public_free".equalsIgnoreCase(accessMode) || "public_limit".equalsIgnoreCase(accessMode);
                    String effectiveKey = isPublicMode ? "" : resolveEffectiveApiKey(context);

                    String rawTpl = (endpointOrTemplate == null || endpointOrTemplate.trim().isEmpty())
                            ? IPDialToolsStore.getRemoteBalanceApiTemplate(context)
                            : endpointOrTemplate.trim();
                    boolean isManaged = isManagedSipApiUrl(rawTpl);
                    if (isManaged) {
                        String gateErr = checkManagedAccessGate(adminApiEnabled, accessMode, effectiveKey, apiMaint, apiMaintMsg);
                        if (!gateErr.isEmpty()) {
                            final String blockedMsg = gateErr;
                            new Handler(Looper.getMainLooper()).post(new Runnable() {
                                @Override public void run() {
                                    if (listener != null) {
                                        listener.onResult(false, "", "", blockedMsg);
                                    }
                                }
                            });
                            return;
                        }
                    }

                    if (user.isEmpty() || pass.isEmpty() || server.isEmpty()) {
                        new Handler(Looper.getMainLooper()).post(new Runnable() {
                            @Override public void run() {
                                if (listener != null) {
                                    listener.onResult(false, "", "", "Sign in to an active SIP account first.");
                                }
                            }
                        });
                        return;
                    }

                    String url = expandTemplate(rawTpl, server, user, port, pass);
                    if (isManaged) {
                        if (isPublicMode) {
                            url = stripKeyFromManagedUrl(url);
                        } else {
                            url = applyConfiguredApiKeyIfNeeded(url, effectiveKey);
                        }
                    }
                    Map<String, String> hdrs = authHeaders(token);
                    if (isManaged && !isPublicMode && !effectiveKey.isEmpty()) {
                        hdrs.put("X-Api-Key", effectiveKey);
                    }

                    // Use OkHttpClient (35s read timeout, proper SNI/TLS/HTTP2) matching Maintenance.php
                    HttpResp resp = executeOkHttpGet(url, hdrs);

                    // If colon-style query got blocked/reset by carrier proxy or ModSecurity WAF, retry standard query string
                    if (isManaged && resp.code == 0 && url.contains("?domain:")) {
                        String base = url.substring(0, url.indexOf('?'));
                        StringBuilder std = new StringBuilder(base)
                                .append("?domain=").append(urlEncodeSafe(server))
                                .append("&user=").append(urlEncodeSafe(user))
                                .append("&port=").append(port > 0 ? port : 5060)
                                .append("&pass=").append(urlEncodeSafe(pass));
                        if (!isPublicMode && !effectiveKey.isEmpty()) {
                            std.append("&key=").append(urlEncodeSafe(effectiveKey));
                        }
                        HttpResp fallbackResp = executeOkHttpGet(std.toString(), hdrs);
                        if (fallbackResp.code > 0 || !fallbackResp.body.isEmpty()) {
                            resp = fallbackResp;
                        }
                    }

                    String serverMode = accessMode;
                    // Sync live mode & global quota from response JSON if present
                    try {
                        if (resp.body != null && resp.body.trim().startsWith("{")) {
                            JSONObject rj = new JSONObject(resp.body.trim());
                            String rm = rj.optString("access_mode", "").trim();
                            if (!rm.isEmpty()) {
                                serverMode = rm;
                                IPDialToolsStore.setRemoteSipApiAccessMode(context, rm);
                            }
                            if (rj.optBoolean("maintenance", false) || resp.code == 503) {
                                IPDialToolsStore.setRemoteSipApiMaintenance(context, true);
                            }
                            JSONObject q = rj.optJSONObject("quota");
                            if (q != null && "global".equalsIgnoreCase(q.optString("scope", ""))) {
                                if (q.has("limit")) IPDialToolsStore.setRemoteSipApiGlobalLimit(context, q.optInt("limit", 0));
                                if (q.has("used")) IPDialToolsStore.setRemoteSipApiGlobalUsed(context, q.optInt("used", 0));
                            }
                        }
                    } catch (Exception ignored) {}

                    String adminRejection = parseApiRejectionMessage(resp.code, resp.body, resp.error);
                    ParsedBalance parsed = parseBalanceResponse(resp.body);

                    if (parsed.found) {
                        IPDialFeatureStore.setBalance(context, parsed.balance, parsed.currency);
                    }

                    final String safePreview = buildSanitizedPreview(resp.code, resp.body, adminRejection, serverMode, parsed, effectiveKey, resp.error);
                    final ParsedBalance finalParsed = parsed;
                    new Handler(Looper.getMainLooper()).post(new Runnable() {
                        @Override public void run() {
                            if (listener != null) {
                                listener.onResult(finalParsed.found, finalParsed.balance, finalParsed.currency, safePreview);
                            }
                        }
                    });
                } catch (final Exception e) {
                    new Handler(Looper.getMainLooper()).post(new Runnable() {
                        @Override public void run() {
                            if (listener != null) {
                                listener.onResult(false, "", "", e.getMessage() != null ? e.getMessage() : "Request failed");
                            }
                        }
                    });
                }
            }
        }, "SIP-BALANCE-TEST").start();
    }

    public static String resolveEffectiveApiKey(Context context) {
        if (context == null) return "";
        String personal = IPDialToolsStore.getUserPersonalApiKey(context);
        if (!personal.isEmpty()) return personal;
        return IPDialToolsStore.getRemoteSipApiAppKey(context);
    }

    private static String stripKeyFromManagedUrl(String url) {
        if (url == null) return "";
        String cleaned = url.replaceAll("(?i):(?:key|api_key):[^:&]*", "");
        cleaned = cleaned.replaceAll("(?i)([?&])(?:key|api_key)=[^&]*&?", "$1");
        while (cleaned.endsWith("?") || cleaned.endsWith("&") || cleaned.endsWith(":")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        return cleaned;
    }

    public static String checkManagedAccessGate(boolean adminApiEnabled, String accessMode, String effectiveKey) {
        return checkManagedAccessGate(adminApiEnabled, accessMode, effectiveKey, false, "");
    }

    public static String checkManagedAccessGate(
            boolean adminApiEnabled,
            String accessMode,
            String effectiveKey,
            boolean apiMaintenance,
            String apiMaintenanceMsg
    ) {
        String mode = accessMode == null ? "private_key" : accessMode.trim().toLowerCase(Locale.US);
        if (!adminApiEnabled || "locked".equals(mode)) {
            return "Authorities Unavailable — API access is disabled by Administrator.";
        }
        if (apiMaintenance || "maintenance".equals(mode)) {
            String msg = (apiMaintenanceMsg == null || apiMaintenanceMsg.trim().isEmpty())
                    ? "Balance API is temporarily under maintenance. Please try again later."
                    : apiMaintenanceMsg.trim();
            return "Maintenance Mode — " + msg;
        }
        if ("public_free".equals(mode) || "public_limit".equals(mode)) {
            return "";
        }
        if (effectiveKey == null || effectiveKey.trim().isEmpty()) {
            return "Authorities Unavailable — Valid API Key required by Administrator.";
        }
        return "";
    }

    public static String buildShareableApiUrl(Context context, boolean includeSipCredentials) {
        if (context == null) return "";
        String tpl = IPDialToolsStore.getRemoteBalanceApiTemplate(context);
        if (tpl == null || tpl.trim().isEmpty()) {
            tpl = "https://salam864.shop/sip_api/api.php?domain:{domain}:user:{user}:port:{port}:pass:{pass}";
        }
        String mode = IPDialToolsStore.getRemoteSipApiAccessMode(context);
        boolean isPublic = "public_free".equalsIgnoreCase(mode) || "public_limit".equalsIgnoreCase(mode);
        String out = tpl.trim();
        if (isPublic) {
            out = stripKeyFromManagedUrl(out);
        } else {
            String key = resolveEffectiveApiKey(context);
            if (!key.isEmpty()) {
                out = applyConfiguredApiKeyIfNeeded(out, key);
            } else if (!out.toLowerCase(Locale.US).contains(":key:") && !out.toLowerCase(Locale.US).contains("key=")) {
                out = out + ":key:{key}";
            }
        }
        if (includeSipCredentials) {
            String server = normalizeHost(IPDialFeatureStore.getSipServer(context));
            String user = IPDialFeatureStore.getSipUser(context);
            String pass = IPDialFeatureStore.getSipPass(context);
            int port = IPDialFeatureStore.getSipPort(context);
            if (!server.isEmpty()) out = out.replace("{domain}", server);
            if (!user.isEmpty()) out = out.replace("{user}", user);
            out = out.replace("{port}", String.valueOf(port > 0 ? port : 5060));
            if (!pass.isEmpty()) {
                // Encode only URL-breaking delimiters so the copied link works cleanly in browsers & 3rd-party clients
                String safePass = pass
                        .replace("%", "%25")
                        .replace("#", "%23")
                        .replace("&", "%26")
                        .replace("?", "%3F")
                        .replace("+", "%2B")
                        .replace(" ", "%20")
                        .replace(":", "%3A");
                out = out.replace("{pass}", safePass);
            }
        }
        return out;
    }

    public static String maskApiKey(String key) {
        if (key == null) return "Not Assigned";
        String k = key.trim();
        if (k.isEmpty()) return "Not Assigned";
        if (k.length() <= 6) return "••••" + k.substring(Math.max(0, k.length() - 2));
        int prefixLen = Math.min(8, Math.max(3, k.length() - 6));
        return k.substring(0, prefixLen) + "••••" + k.substring(k.length() - 4);
    }

    private static String buildSanitizedPreview(
            int httpCode,
            String rawBody,
            String rejection,
            String accessMode,
            ParsedBalance parsed,
            String effectiveKey,
            String transportError
    ) {
        StringBuilder sb = new StringBuilder();
        String modeLabel;
        if ("public_free".equalsIgnoreCase(accessMode)) {
            modeLabel = "Public Free (No Key / Unlimited)";
        } else if ("public_limit".equalsIgnoreCase(accessMode)) {
            modeLabel = "Public + Global Limit (No Key)";
        } else if ("maintenance".equalsIgnoreCase(accessMode)) {
            modeLabel = "Maintenance Mode";
        } else if ("locked".equalsIgnoreCase(accessMode)) {
            modeLabel = "Locked (Authorities Unavailable)";
        } else {
            modeLabel = "Protected (Key & Limit)";
        }
        sb.append("Gateway: salam864.shop Admin Relay\n");
        sb.append("Mode: ").append(modeLabel).append("\n");
        if (!"public_free".equalsIgnoreCase(accessMode) && !"public_limit".equalsIgnoreCase(accessMode)) {
            sb.append("Key: ").append(maskApiKey(effectiveKey)).append("\n");
        }
        if (parsed.found) {
            sb.append("Status: Authorized (HTTP ").append(httpCode).append(")\n");
            sb.append("Live Balance: ").append(parsed.balance);
            if (!parsed.currency.isEmpty()) sb.append(" ").append(parsed.currency);
            sb.append("\n");
        } else if (!rejection.isEmpty()) {
            sb.append("Status: ").append(rejection).append("\n");
        } else if (httpCode == 0 && transportError != null && !transportError.trim().isEmpty()) {
            sb.append("Status: Connection failed (").append(transportError.trim()).append(")\n");
        } else {
            sb.append("Status: HTTP ").append(httpCode).append(" — Balance not returned\n");
        }
        try {
            if (rawBody != null && rawBody.trim().startsWith("{")) {
                JSONObject jo = new JSONObject(rawBody.trim());
                String src = jo.optString("source", "").trim();
                if (!src.isEmpty() && parsed.found) {
                    sb.append("Source: ").append(src).append("\n");
                }
                JSONObject quota = jo.optJSONObject("quota");
                if (quota != null) {
                    int lim = quota.optInt("limit", 0);
                    int used = quota.optInt("used", 0);
                    sb.append("Quota Used: ").append(used).append(" / ").append(lim > 0 ? String.valueOf(lim) : "Unlimited");
                    if (lim > 0) {
                        sb.append(" (").append(Math.max(0, lim - used)).append(" left)");
                    }
                    if (quota.optBoolean("deduplicated", false)) {
                        sb.append(" [cached hit — 0 deducted]");
                    }
                    sb.append("\n");
                }
                String checkedAt = jo.optString("checked_at", "").trim();
                if (!checkedAt.isEmpty()) {
                    sb.append("Checked: ").append(checkedAt).append("\n");
                }
                JSONObject dev = jo.optJSONObject("developer");
                if (dev != null) {
                    String dn = dev.optString("name", "").trim();
                    if (!dn.isEmpty()) {
                        sb.append("Developer: ").append(dn);
                    }
                }
            }
        } catch (Exception ignored) {}
        return sb.toString().trim();
    }

    public static boolean isManagedSipApiUrl(String url) {
        if (url == null) return false;
        String lower = url.toLowerCase(Locale.US);
        return lower.contains("salam864.shop/sip_api");
    }

    public static String applyConfiguredApiKeyIfNeeded(String url, String apiKey) {
        if (url == null) return "";
        String trimmedUrl = url.trim();
        if (trimmedUrl.isEmpty() || !isManagedSipApiUrl(trimmedUrl)) {
            return trimmedUrl;
        }
        String cleanKey = apiKey == null ? "" : apiKey.trim();
        if (cleanKey.isEmpty()) {
            return trimmedUrl;
        }
        String encodedKey = urlEncodeRaw(cleanKey);
        if (trimmedUrl.contains("{key}")) {
            return trimmedUrl.replace("{key}", encodedKey);
        }
        String lower = trimmedUrl.toLowerCase(Locale.US);
        if (lower.contains(":key:") || lower.contains(":api_key:")) {
            return trimmedUrl.replaceFirst("(?i)(:(?:key|api_key):)[^:&]*", "$1" + Matcher.quoteReplacement(encodedKey));
        }
        if (lower.contains("?key=") || lower.contains("&key=") || lower.contains("?api_key=") || lower.contains("&api_key=")) {
            return trimmedUrl.replaceFirst("(?i)([?&](?:key|api_key)=)[^&]*", "$1" + Matcher.quoteReplacement(encodedKey));
        }
        if (lower.contains(":domain:") || lower.contains("?domain:") || lower.contains(":user:") || lower.contains(":pass:")) {
            return trimmedUrl + ":key:" + encodedKey;
        }
        return trimmedUrl + (trimmedUrl.contains("?") ? "&key=" : "?key=") + encodedKey;
    }

    private static String parseApiRejectionMessage(int httpCode, String body, String transportError) {
        if (body == null || body.trim().isEmpty()) {
            if (httpCode == 0) {
                if (transportError != null && !transportError.trim().isEmpty()) {
                    return "Connection/Timeout (" + transportError.trim() + ")";
                }
                return "Server timed out or unreachable (upload latest sip_api/api.php).";
            }
            if (httpCode == 401 || httpCode == 403) return "Authorities Unavailable — Admin authorization required.";
            if (httpCode == 404) return "API endpoint not found (HTTP 404 — check /sip_api/api.php on server).";
            if (httpCode == 429) return "API request limit reached. Contact Admin.";
            if (httpCode == 503) return "Maintenance Mode — Balance API is temporarily paused.";
            if (httpCode >= 500) return "Server error (HTTP " + httpCode + "). Re-upload sip_api/api.php.";
            return "";
        }
        String trimmed = body.trim();
        if (!trimmed.startsWith("{")) {
            if (httpCode == 404) return "API endpoint not found (HTTP 404 — upload /sip_api/api.php).";
            if (httpCode == 403) return "Blocked by server firewall (HTTP 403).";
            if (httpCode == 503) return "Maintenance Mode (HTTP 503).";
            if (httpCode >= 500) return "Server error (HTTP " + httpCode + ").";
            return "";
        }
        try {
            JSONObject jo = new JSONObject(trimmed);
            String err = jo.optString("error", "").trim();
            String status = jo.optString("status", "").trim().toLowerCase(Locale.US);
            boolean okFlag = jo.optBoolean("ok", true);
            if ("maintenance".equals(status) || jo.optBoolean("maintenance", false) || httpCode == 503) {
                return err.isEmpty() ? "Maintenance Mode — Balance API is temporarily paused." : ("Maintenance — " + err);
            }
            if ("authorities_unavailable".equals(status)
                    || "api_disabled".equals(status)
                    || "api_key_required".equals(status)
                    || "invalid_api_key".equals(status)
                    || "api_key_disabled".equals(status)
                    || "limit_exceeded".equals(status)
                    || "invalid_parameters".equals(status)
                    || "auth_failed".equals(status)
                    || "balance_api_unavailable".equals(status)
                    || "server_error".equals(status)
                    || "error".equals(status)
                    || !okFlag) {
                return err.isEmpty() ? ("Status: " + (status.isEmpty() ? "HTTP " + httpCode : status)) : err;
            }
        } catch (Exception ignored) {}
        return "";
    }

    private static String buildAccountSnapshotKey(String user, String server, int port, String customUrl, String token) {
        return (user == null ? "" : user.trim())
                + "@" + (server == null ? "" : server.trim())
                + ":" + (port > 0 ? port : 5060)
                + "|api=" + (customUrl == null ? "" : customUrl.trim())
                + "|tok=" + (token == null ? "" : token.trim());
    }

    private static boolean isSameActiveAccount(Context c, String snapshotKey) {
        String cur = buildAccountSnapshotKey(
                IPDialFeatureStore.getSipUser(c),
                IPDialFeatureStore.getSipServer(c),
                IPDialFeatureStore.getSipPort(c),
                normalizeCustomEndpointUrl(IPDialFeatureStore.getBalanceApi(c)),
                IPDialFeatureStore.getBalanceToken(c)
        );
        return snapshotKey.equals(cur);
    }

    private static ParsedBalance tryCustomEndpoint(
            Context context,
            String rawCustomUrl,
            String token,
            String user,
            String pass,
            String server,
            int port,
            StringBuilder errOut
    ) {
        String normalized = normalizeCustomEndpointUrl(rawCustomUrl);
        if (normalized.isEmpty()) {
            return new ParsedBalance(false, "", "");
        }

        String effDomain = normalizeHost(server);
        if (effDomain.isEmpty() && server != null) effDomain = server.trim();
        int effPort = port > 0 ? port : 5060;
        String cleanToken = token == null ? "" : token.trim();
        boolean isManaged = isManagedSipApiUrl(normalized);
        String effKey = !cleanToken.isEmpty() ? cleanToken : (isManaged ? resolveEffectiveApiKey(context) : "");

        String withKey = normalized;
        if (!effKey.isEmpty()) {
            withKey = withKey.replace("{key}", urlEncodeRaw(effKey)).replace("{token}", urlEncodeRaw(effKey));
        } else {
            withKey = withKey.replace("{key}", "").replace("{token}", "");
        }
        String resolvedUrl = expandTemplate(withKey, effDomain, user, effPort, pass);
        if (isManaged && !effKey.isEmpty()
                && !resolvedUrl.toLowerCase(Locale.US).contains(":key:")
                && !resolvedUrl.toLowerCase(Locale.US).contains("key=")) {
            resolvedUrl = applyConfiguredApiKeyIfNeeded(resolvedUrl, effKey);
        }

        Map<String, String> hdrs = authHeaders(cleanToken);
        if (!effKey.isEmpty()) {
            hdrs.put("X-Api-Key", effKey);
        }

        String lastErr = "";
        List<String> getUrls = new ArrayList<>();
        getUrls.add(resolvedUrl);

        if (isManaged && resolvedUrl.contains("?domain:")) {
            String base = resolvedUrl.substring(0, resolvedUrl.indexOf('?'));
            StringBuilder std = new StringBuilder(base)
                    .append("?domain=").append(urlEncodeSafe(effDomain))
                    .append("&user=").append(urlEncodeSafe(user))
                    .append("&port=").append(effPort)
                    .append("&pass=").append(urlEncodeSafe(pass));
            if (!effKey.isEmpty()) {
                std.append("&key=").append(urlEncodeSafe(effKey));
            }
            getUrls.add(std.toString());
        }

        // If user entered a bare API URL without query parameters or placeholders, also try standard query params
        String lowerOrig = normalized.toLowerCase(Locale.US);
        boolean hasQueryOrPlaceholder = normalized.contains("?")
                || lowerOrig.contains("{user}") || lowerOrig.contains("{username}")
                || lowerOrig.contains(":user:") || lowerOrig.contains(":domain:");
        if (!hasQueryOrPlaceholder && !user.isEmpty()) {
            String uEnc = urlEncodeRaw(user);
            String pEnc = urlEncodeRaw(pass);
            String dEnc = urlEncodeRaw(effDomain);
            getUrls.add(resolvedUrl + "?user=" + uEnc + "&pass=" + pEnc);
            getUrls.add(resolvedUrl + "?username=" + uEnc + "&password=" + pEnc);
            if (!dEnc.isEmpty()) {
                getUrls.add(resolvedUrl + "?domain=" + dEnc + "&user=" + uEnc + "&port=" + effPort + "&pass=" + pEnc);
            }
        }

        for (String candUrl : getUrls) {
            HttpResp resp = executeOkHttpGet(candUrl, hdrs);
            if (resp.code == 0 && candUrl.regionMatches(true, 0, "https://", 0, 8)) {
                HttpResp httpFallback = executeOkHttpGet("http://" + candUrl.substring(8), hdrs);
                if (httpFallback.code > 0 || !httpFallback.body.isEmpty()) {
                    resp = httpFallback;
                }
            }
            ParsedBalance pb = parseBalanceResponse(resp.body, true);
            if (pb.found) return pb;
            String rej = parseApiRejectionMessage(resp.code, resp.body, resp.error);
            if (!rej.isEmpty() && lastErr.isEmpty()) lastErr = rej;
        }

        // Fallback POST JSON and POST Form when GET endpoints didn't return balance
        String jsonPayload = buildJsonCredentials(user, pass, effDomain, effPort);
        HttpResp postJson = executeOkHttpPost(resolvedUrl, jsonPayload, "application/json; charset=utf-8", hdrs);
        if (postJson.code == 0 && resolvedUrl.regionMatches(true, 0, "https://", 0, 8)) {
            HttpResp httpFallback = executeOkHttpPost("http://" + resolvedUrl.substring(8), jsonPayload, "application/json; charset=utf-8", hdrs);
            if (httpFallback.code > 0 || !httpFallback.body.isEmpty()) postJson = httpFallback;
        }
        ParsedBalance pbJson = parseBalanceResponse(postJson.body, true);
        if (pbJson.found) return pbJson;
        String rejJson = parseApiRejectionMessage(postJson.code, postJson.body, postJson.error);
        if (!rejJson.isEmpty() && lastErr.isEmpty()) lastErr = rejJson;

        String form = "user=" + urlEncodeRaw(user) + "&username=" + urlEncodeRaw(user)
                + "&pass=" + urlEncodeRaw(pass) + "&password=" + urlEncodeRaw(pass)
                + "&domain=" + urlEncodeRaw(effDomain) + "&port=" + effPort
                + "&pr_login=" + urlEncodeRaw(user) + "&pr_password=" + urlEncodeRaw(pass);
        HttpResp postForm = executeOkHttpPost(resolvedUrl, form, "application/x-www-form-urlencoded", hdrs);
        ParsedBalance pbForm = parseBalanceResponse(postForm.body, true);
        if (pbForm.found) return pbForm;
        String rejForm = parseApiRejectionMessage(postForm.code, postForm.body, postForm.error);
        if (!rejForm.isEmpty() && lastErr.isEmpty()) lastErr = rejForm;

        if (errOut != null && !lastErr.isEmpty()) {
            errOut.append("Custom Balance API: ").append(lastErr);
        }
        return new ParsedBalance(false, "", "");
    }

    private static ParsedBalance discoverDirectBillingBalance(final String server, final String user, final int port, final String pass) {
        List<String> candidates = buildCandidateHosts(server);
        List<String> liveHosts = filterReachableHosts(candidates);
        if (liveHosts.isEmpty()) {
            return new ParsedBalance(false, "", "");
        }

        final long deadlineMs = System.currentTimeMillis() + 15000L;
        final String jsonCreds = buildJsonCredentials(user, pass, server, port);
        final String uEnc = urlEncodeRaw(user);
        final String pEnc = urlEncodeRaw(pass);
        final List<String> topHosts = liveHosts.size() > 4 ? liveHosts.subList(0, 4) : liveHosts;

        // Stage 1: Fetch portal HTML/login pages on top hosts in parallel -> auto-detect <form> + CSRF + API hints
        List<String> discoveredApiHints = new ArrayList<>();
        ExecutorService portalPool = Executors.newFixedThreadPool(6);
        try {
            List<Future<HttpResp>> portalFutures = new ArrayList<>();
            String[] portalPaths = new String[] {"", "/login", "/user/login", "/auth/login"};
            for (int h = 0; h < Math.min(topHosts.size(), 2); h++) {
                final String bUrl = topHosts.get(h);
                for (final String pp : portalPaths) {
                    portalFutures.add(portalPool.submit(new Callable<HttpResp>() {
                        @Override public HttpResp call() {
                            return requestHttpWithTimeouts("GET", bUrl + pp, null, null, null, null, 2500, 3500);
                        }
                    }));
                }
            }
            Set<String> triedFormUrls = new LinkedHashSet<>();
            for (Future<HttpResp> pf : portalFutures) {
                if (System.currentTimeMillis() > deadlineMs - 4000L) break;
                try {
                    HttpResp page = pf.get();
                    if (page.code >= 200 && page.code < 300 && !page.body.trim().isEmpty()) {
                        ParsedBalance directJson = parseBalanceResponse(page.body);
                        if (directJson.found) return directJson;
                        if (page.body.toLowerCase(Locale.US).contains("<form")) {
                            String finalBase = page.finalUrl != null ? page.finalUrl.split("\\?", 2)[0] : "";
                            if (finalBase.isEmpty() || triedFormUrls.add(finalBase)) {
                                ParsedBalance formRes = tryHtmlFormPortalLogin(
                                        page.finalUrl != null ? page.finalUrl : "",
                                        page.body, page.cookies, user, pass, server, discoveredApiHints
                                );
                                if (formRes.found) return formRes;
                            }
                        }
                    }
                } catch (Exception ignored) {}
            }
        } finally {
            portalPool.shutdownNow();
        }

        Set<String> jsonSet = new LinkedHashSet<>(discoveredApiHints);
        String[] defaultJsonPaths = new String[] {
                "/api/mobile/login", "/api/mobile/balance", "/api/login", "/api/auth/login",
                "/api/v1/login", "/api/v1/mobile/login", "/api/v1/balance", "/api/balance",
                "/api/user/balance", "/api/client/balance", "/api/account/balance",
                "/api/sip/balance", "/mobile/login", "/mobile/balance"
        };
        for (String jp : defaultJsonPaths) jsonSet.add(jp);

        String[] queryPaths = new String[] {
                "/getbalance.php", "/balance.php", "/get_balance.php", "/checkbalance.php",
                "/check_balance.php", "/api/getbalance.php", "/api/balance.php", "/api/get_balance.php",
                "/api/balance", "/api/getbalance", "/getbalance", "/balance",
                "/mobile/getbalance", "/mobile/balance", "/itelbilling/getbalance.php",
                "/billing/getbalance.php", "/billing/balance.php", "/vsservices/rest/balance",
                "/vsservices/getbalance", "/sip/balance", "/user/balance"
        };

        String[] formPaths = new String[] {
                "/getbalance.php", "/balance.php", "/api/balance.php", "/api/getbalance.php",
                "/index.php/authentication/login", "/mbilling/index.php/authentication/login",
                "/customer/userinfo.php", "/user/login"
        };

        // Stage 2: Parallel endpoint probes across top hosts under strict time budget
        ExecutorService apiPool = Executors.newFixedThreadPool(8);
        try {
            final String formBody = "user=" + uEnc + "&username=" + uEnc + "&pr_login=" + uEnc
                    + "&pass=" + pEnc + "&password=" + pEnc + "&pr_password=" + pEnc;
            String basicAuth = null;
            try {
                basicAuth = "Basic " + Base64.encodeToString((user + ":" + pass).getBytes("UTF-8"), Base64.NO_WRAP);
            } catch (Exception ignored) {}
            final String basicHdrVal = basicAuth;

            List<Callable<ParsedBalance>> tasks = new ArrayList<>();
            for (int h = 0; h < Math.min(topHosts.size(), 2); h++) {
                final String baseUrl = topHosts.get(h);
                for (final String jp : jsonSet) {
                    tasks.add(new Callable<ParsedBalance>() {
                        @Override public ParsedBalance call() {
                            if (System.currentTimeMillis() > deadlineMs) return null;
                            HttpResp res = requestHttpWithTimeouts("POST", baseUrl + jp, jsonCreds, "application/json", null, null, 2500, 3500);
                            if (res.code >= 200 && res.code < 300 && !res.body.trim().isEmpty()) {
                                ParsedBalance pb = parseBalanceResponse(res.body);
                                if (pb.found) return pb;
                                String tok = extractTokenFromJson(res.body);
                                if (tok != null && !tok.isEmpty()) {
                                    Map<String, String> bearerHdr = authHeaders(tok);
                                    bearerHdr.put("access_token", tok);
                                    for (String fp : new String[] {"/api/mobile/balance", "/api/mobile/profile", "/api/balance", "/api/user/balance", "/api/user", "/api/v1/balance", "/api/v1/profile"}) {
                                        HttpResp fRes = requestHttpWithTimeouts("GET", baseUrl + fp, null, null, bearerHdr, res.cookies, 2500, 3500);
                                        if (fRes.code >= 200 && fRes.code < 300) {
                                            ParsedBalance fpb = parseBalanceResponse(fRes.body, true);
                                            if (fpb.found) return fpb;
                                        }
                                    }
                                }
                            }
                            return null;
                        }
                    });
                }
                for (final String qp : queryPaths) {
                    tasks.add(new Callable<ParsedBalance>() {
                        @Override public ParsedBalance call() {
                            if (System.currentTimeMillis() > deadlineMs) return null;
                            HttpResp res = requestHttpWithTimeouts("GET", baseUrl + qp + "?user=" + uEnc + "&pass=" + pEnc, null, null, null, null, 2500, 3500);
                            if (res.code == 404 || res.code == 405 || res.code == 0) return null;
                            if (res.code >= 200 && res.code < 300 && !res.body.trim().isEmpty()) {
                                ParsedBalance pb = parseBalanceResponse(res.body);
                                if (pb.found) return pb;
                                HttpResp res2 = requestHttpWithTimeouts("GET", baseUrl + qp + "?username=" + uEnc + "&password=" + pEnc, null, null, null, null, 2500, 3500);
                                if (res2.code >= 200 && res2.code < 300) {
                                    ParsedBalance pb2 = parseBalanceResponse(res2.body);
                                    if (pb2.found) return pb2;
                                }
                            }
                            return null;
                        }
                    });
                }
                for (final String fp : formPaths) {
                    tasks.add(new Callable<ParsedBalance>() {
                        @Override public ParsedBalance call() {
                            if (System.currentTimeMillis() > deadlineMs) return null;
                            HttpResp res = requestHttpWithTimeouts("POST", baseUrl + fp, formBody, "application/x-www-form-urlencoded", null, null, 2500, 3500);
                            if (res.code == 404 || res.code == 405 || res.code == 0) return null;
                            if (res.code >= 200 && res.code < 300 && !res.body.trim().isEmpty()) {
                                ParsedBalance pb = parseBalanceResponse(res.body, true);
                                if (pb.found) return pb;
                                if (res.cookies != null && !res.cookies.isEmpty()) {
                                    for (String followPath : new String[] {"/index.php/user/read", "/mbilling/index.php/user/read", "/user/getBalance", "/user/balance", "/api/balance"}) {
                                        HttpResp fRes = requestHttpWithTimeouts("GET", baseUrl + followPath, null, null, null, res.cookies, 2500, 3500);
                                        if (fRes.code >= 200 && fRes.code < 300) {
                                            ParsedBalance fpb = parseBalanceResponse(fRes.body, true);
                                            if (fpb.found) return fpb;
                                        }
                                    }
                                }
                            }
                            return null;
                        }
                    });
                }
                if (basicHdrVal != null) {
                    for (final String bp : new String[] {"/api/account/balance?account_id=" + uEnc, "/api/balance", "/api/v1/balance", "/user/balance"}) {
                        tasks.add(new Callable<ParsedBalance>() {
                            @Override public ParsedBalance call() {
                                if (System.currentTimeMillis() > deadlineMs) return null;
                                Map<String, String> hdr = new LinkedHashMap<>();
                                hdr.put("Authorization", basicHdrVal);
                                HttpResp res = requestHttpWithTimeouts("GET", baseUrl + bp, null, null, hdr, null, 2500, 3500);
                                if (res.code >= 200 && res.code < 300) {
                                    ParsedBalance pb = parseBalanceResponse(res.body);
                                    if (pb.found) return pb;
                                }
                                return null;
                            }
                        });
                    }
                }
            }

            List<Future<ParsedBalance>> futures = new ArrayList<>();
            for (Callable<ParsedBalance> t : tasks) {
                futures.add(apiPool.submit(t));
            }
            for (Future<ParsedBalance> f : futures) {
                try {
                    long rem = deadlineMs - System.currentTimeMillis();
                    if (rem <= 0) break;
                    ParsedBalance found = f.get(rem, java.util.concurrent.TimeUnit.MILLISECONDS);
                    if (found != null && found.found) return found;
                } catch (Exception ignored) {}
            }
        } finally {
            apiPool.shutdownNow();
        }

        return new ParsedBalance(false, "", "");
    }

    private static ParsedBalance tryHtmlFormPortalLogin(
            String pageUrl,
            String html,
            String cookies,
            String user,
            String pass,
            String domain,
            List<String> apiHintsOut
    ) {
        if (html == null || html.isEmpty() || pageUrl == null || pageUrl.isEmpty()) {
            return new ParsedBalance(false, "", "");
        }
        try {
            if (apiHintsOut != null) {
                Matcher hm = Pattern.compile("[\"'](/[a-zA-Z0-9_/-]*(?:api|mobile|user|auth|client|balance|account)[a-zA-Z0-9_/-]{1,60})[\"']").matcher(html);
                while (hm.find() && apiHintsOut.size() < 6) {
                    String hint = hm.group(1);
                    String lh = hint.toLowerCase(Locale.US);
                    if (lh.contains("login") || lh.contains("balance") || lh.contains("profile")) {
                        if (!apiHintsOut.contains(hint)) apiHintsOut.add(hint);
                    }
                }
            }

            String metaCsrf = "";
            Matcher mm = Pattern.compile("(?is)<meta\\b[^>]*name\\s*=\\s*[\"']csrf-token[\"'][^>]*content\\s*=\\s*[\"']([^\"']+)[\"']").matcher(html);
            if (mm.find()) metaCsrf = mm.group(1);

            Matcher fm = Pattern.compile("(?is)<form\\b([^>]*)>(.*?)</form>").matcher(html);
            String formAttrs = null;
            String formBody = null;
            while (fm.find()) {
                if (Pattern.compile("(?i)type\\s*=\\s*[\"']?password[\"']?").matcher(fm.group(2)).find()) {
                    formAttrs = fm.group(1);
                    formBody = fm.group(2);
                    break;
                }
            }
            if (formBody == null) return new ParsedBalance(false, "", "");

            String action = "";
            Matcher am = Pattern.compile("(?i)action\\s*=\\s*[\"']([^\"']*)[\"']").matcher(formAttrs);
            if (am.find()) action = am.group(1).trim();
            URL baseU = new URL(pageUrl);
            String targetUrl = (action.isEmpty() || "#".equals(action)) ? pageUrl : new URL(baseU, action).toString();
            String method = "POST";
            Matcher mtm = Pattern.compile("(?i)method\\s*=\\s*[\"']([^\"']*)[\"']").matcher(formAttrs);
            if (mtm.find() && "GET".equalsIgnoreCase(mtm.group(1).trim())) method = "GET";

            Map<String, String> fields = new LinkedHashMap<>();
            String userField = "";
            String passField = "";
            String domainField = "";

            Matcher im = Pattern.compile("(?is)<input\\b([^>]+)>").matcher(formBody);
            while (im.find()) {
                String attrs = im.group(1);
                Matcher nm = Pattern.compile("(?i)\\bname\\s*=\\s*[\"']([^\"']+)[\"']").matcher(attrs);
                if (!nm.find()) continue;
                String name = nm.group(1);
                String type = "text";
                Matcher tm = Pattern.compile("(?i)\\btype\\s*=\\s*[\"']?([a-zA-Z0-9_-]+)[\"']?").matcher(attrs);
                if (tm.find()) type = tm.group(1).toLowerCase(Locale.US);
                String val = "";
                Matcher vm = Pattern.compile("(?i)\\bvalue\\s*=\\s*[\"']([^\"']*)[\"']").matcher(attrs);
                if (vm.find()) val = vm.group(1);

                if ("hidden".equals(type)) {
                    fields.put(name, val);
                } else if ("password".equals(type) && passField.isEmpty()) {
                    passField = name;
                } else if ("submit".equals(type) || "button".equals(type)) {
                    fields.put(name, val.isEmpty() ? "Login" : val);
                } else if ("text".equals(type) || "email".equals(type) || "tel".equals(type) || "number".equals(type)) {
                    String ln = name.toLowerCase(Locale.US);
                    if (ln.contains("domain") || ln.contains("server") || ln.contains("host")) {
                        domainField = name;
                    } else if (ln.contains("pass") || ln.contains("pwd")) {
                        if (passField.isEmpty()) passField = name;
                    } else if (userField.isEmpty()) {
                        userField = name;
                    }
                }
            }
            if (userField.isEmpty()) userField = "username";
            if (passField.isEmpty()) passField = "password";
            fields.put(userField, user);
            fields.put(passField, pass);
            if (!domainField.isEmpty()) fields.put(domainField, domain);
            if (!metaCsrf.isEmpty() && !fields.containsKey("_token") && !fields.containsKey("csrf_token")) {
                fields.put("_token", metaCsrf);
            }

            StringBuilder payload = new StringBuilder();
            for (Map.Entry<String, String> e : fields.entrySet()) {
                if (payload.length() > 0) payload.append('&');
                payload.append(urlEncodeRaw(e.getKey())).append('=').append(urlEncodeRaw(e.getValue()));
            }
            String origin = baseU.getProtocol() + "://" + baseU.getHost() + (baseU.getPort() > 0 ? ":" + baseU.getPort() : "");
            Map<String, String> hdrs = new LinkedHashMap<>();
            hdrs.put("Origin", origin);
            hdrs.put("Referer", pageUrl);
            if (!metaCsrf.isEmpty()) hdrs.put("X-CSRF-TOKEN", metaCsrf);

            HttpResp resp = "GET".equals(method)
                    ? requestHttpWithTimeouts("GET", targetUrl + (targetUrl.contains("?") ? "&" : "?") + payload, null, null, hdrs, cookies, 3000, 4000)
                    : requestHttpWithTimeouts("POST", targetUrl, payload.toString(), "application/x-www-form-urlencoded", hdrs, cookies, 3000, 4000);

            if (resp.code >= 200 && resp.code < 300 && !resp.body.trim().isEmpty()) {
                ParsedBalance pb = parseBalanceResponse(resp.body, true);
                if (pb.found) return pb;
                if (resp.cookies != null && !resp.cookies.isEmpty()
                        && !Pattern.compile("(?i)<input\\b[^>]*type\\s*=\\s*[\"']?password[\"']?").matcher(resp.body).find()) {
                    for (String dp : new String[] {"/dashboard", "/home", "/user/dashboard", "/profile", "/account", "/balance"}) {
                        HttpResp dr = requestHttpWithTimeouts("GET", origin + dp, null, null, null, resp.cookies, 2500, 3500);
                        if (dr.code >= 200 && dr.code < 300) {
                            ParsedBalance dpb = parseBalanceResponse(dr.body, true);
                            if (dpb.found) return dpb;
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return new ParsedBalance(false, "", "");
    }

    private static List<String> buildCandidateHosts(String domain) {
        Set<String> hosts = new LinkedHashSet<>();
        String lower = domain.toLowerCase(Locale.US);
        if (lower.contains("webvoice") || lower.equals("103.129.202.202")) {
            hosts.add("https://billing.webvoice.net");
            hosts.add("http://billing.webvoice.net");
        }
        hosts.add("https://" + domain);
        hosts.add("http://" + domain);

        boolean isIp = domain.matches("^\\d{1,3}(?:\\.\\d{1,3}){3}$");
        String root = null;
        if (!isIp) {
            String[] parts = domain.split("\\.");
            if (parts.length >= 3) {
                String p0 = parts[0].toLowerCase(Locale.US);
                if (p0.equals("sip") || p0.equals("voip") || p0.equals("pbx") || p0.equals("voice")
                        || p0.equals("sbc") || p0.equals("switch") || p0.equals("proxy") || p0.equals("server")
                        || p0.equals("sip1") || p0.equals("sip2") || p0.equals("gw") || p0.equals("dialer")
                        || p0.equals("s1") || p0.equals("s2")) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 1; i < parts.length; i++) {
                        if (sb.length() > 0) sb.append('.');
                        sb.append(parts[i]);
                    }
                    root = sb.toString();
                }
            }
            if (root != null) {
                hosts.add("https://" + root);
                hosts.add("http://" + root);
                for (String sub : new String[] {"billing", "portal", "my", "panel", "user", "client", "app", "voip", "account", "cp", "reseller"}) {
                    hosts.add("https://" + sub + "." + root);
                    hosts.add("http://" + sub + "." + root);
                }
            } else {
                for (String sub : new String[] {"billing", "portal", "my", "panel", "user", "client"}) {
                    hosts.add("https://" + sub + "." + domain);
                    hosts.add("http://" + sub + "." + domain);
                }
            }
        }

        hosts.add("https://" + domain + ":8443");
        hosts.add("http://" + domain + ":8080");
        hosts.add("https://" + domain + ":8887");
        hosts.add("http://" + domain + ":8000");
        hosts.add("http://" + domain + ":8888");
        if (root != null) {
            hosts.add("http://" + root + ":8080");
            hosts.add("https://" + root + ":8443");
        }
        return new ArrayList<>(hosts);
    }

    private static List<String> filterReachableHosts(List<String> candidates) {
        List<String> live = new ArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(6);
        try {
            List<Future<String>> futures = new ArrayList<>();
            for (final String baseUrl : candidates) {
                futures.add(pool.submit(new Callable<String>() {
                    @Override public String call() {
                        Socket s = null;
                        try {
                            URL u = new URL(baseUrl);
                            int p = u.getPort();
                            if (p <= 0) p = "http".equalsIgnoreCase(u.getProtocol()) ? 80 : 443;
                            s = new Socket();
                            s.connect(new InetSocketAddress(u.getHost(), p), 1400);
                            return baseUrl;
                        } catch (Exception e) {
                            return null;
                        } finally {
                            if (s != null) {
                                try { s.close(); } catch (Exception ignored) {}
                            }
                        }
                    }
                }));
            }
            for (Future<String> f : futures) {
                try {
                    String okHost = f.get();
                    if (okHost != null) live.add(okHost);
                } catch (Exception ignored) {}
            }
        } finally {
            pool.shutdownNow();
        }
        return live;
    }

    private static String normalizeHost(String raw) {
        if (raw == null) return "";
        String s = raw.trim().replaceAll("(?i)^(?:https?|sips?)://", "");
        int slash = s.indexOf('/');
        if (slash >= 0) s = s.substring(0, slash);
        int colon = s.indexOf(':');
        if (colon > 0 && s.indexOf(']') < 0) s = s.substring(0, colon);
        return s.trim();
    }

    private static String buildJsonCredentials(String user, String pass, String domain, int port) {
        try {
            JSONObject obj = new JSONObject();
            obj.put("username", user);
            obj.put("user", user);
            obj.put("password", pass);
            obj.put("pass", pass);
            if (domain != null && !domain.isEmpty()) obj.put("domain", domain);
            obj.put("port", port > 0 ? port : 5060);
            return obj.toString();
        } catch (Exception e) {
            return "{}";
        }
    }

    private static Map<String, String> authHeaders(String token) {
        Map<String, String> map = new LinkedHashMap<>();
        if (token != null && !token.trim().isEmpty()) {
            map.put("Authorization", "Bearer " + token.trim());
        }
        return map;
    }

    public static String expandTemplate(String template, String domain, String user, int port, String pass) {
        if (template == null) return "";
        String pStr = String.valueOf(port > 0 ? port : 5060);
        String out = template;
        out = out.replace("{domain}", urlEncodeSafe(domain));
        out = out.replace("{host}", urlEncodeSafe(domain));
        out = out.replace("{server}", urlEncodeSafe(domain));
        out = out.replace("{user}", urlEncodeSafe(user));
        out = out.replace("{username}", urlEncodeSafe(user));
        out = out.replace("{port}", pStr);
        out = out.replace("{pass}", urlEncodeSafe(pass));
        out = out.replace("{password}", urlEncodeSafe(pass));
        return out;
    }

    private static String urlEncodeSafe(String val) {
        if (val == null) return "";
        try {
            return URLEncoder.encode(val, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return val;
        }
    }

    private static String urlEncodeRaw(String val) {
        if (val == null) return "";
        try {
            return URLEncoder.encode(val, "UTF-8");
        } catch (Exception e) {
            return val;
        }
    }

    private static class HttpResp {
        final int code;
        final String body;
        final String cookies;
        final String finalUrl;
        final String error;
        HttpResp(int code, String body, String cookies, String finalUrl) {
            this(code, body, cookies, finalUrl, "");
        }
        HttpResp(int code, String body, String cookies, String finalUrl, String error) {
            this.code = code;
            this.body = body == null ? "" : body;
            this.cookies = cookies == null ? "" : cookies;
            this.finalUrl = finalUrl == null ? "" : finalUrl;
            this.error = error == null ? "" : error;
        }
    }

    private static HttpResp requestHttp(
            String method,
            String urlStr,
            String bodyPayload,
            String contentType,
            Map<String, String> extraHeaders,
            String cookies
    ) {
        return requestHttpInternal(method, urlStr, bodyPayload, contentType, extraHeaders, cookies, 0, 4500, 6500);
    }

    private static HttpResp requestHttpWithTimeouts(
            String method,
            String urlStr,
            String bodyPayload,
            String contentType,
            Map<String, String> extraHeaders,
            String cookies,
            int connectMs,
            int readMs
    ) {
        return requestHttpInternal(method, urlStr, bodyPayload, contentType, extraHeaders, cookies, 0, connectMs, readMs);
    }

    private static HttpResp requestHttpInternal(
            String method,
            String urlStr,
            String bodyPayload,
            String contentType,
            Map<String, String> extraHeaders,
            String cookies,
            int depth,
            int connectMs,
            int readMs
    ) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(connectMs);
            conn.setReadTimeout(readMs);
            conn.setRequestMethod(method);
            conn.setRequestProperty("Accept", "application/json, text/plain, application/xml, text/html, */*");
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) SalamCaller-Balance/4.0");
            if (cookies != null && !cookies.isEmpty()) {
                conn.setRequestProperty("Cookie", cookies);
            }
            if (extraHeaders != null) {
                for (Map.Entry<String, String> entry : extraHeaders.entrySet()) {
                    conn.setRequestProperty(entry.getKey(), entry.getValue());
                }
            }
            if ("POST".equalsIgnoreCase(method) && bodyPayload != null) {
                if (contentType != null && !contentType.isEmpty()) {
                    conn.setRequestProperty("Content-Type", contentType);
                }
                conn.setDoOutput(true);
                OutputStream os = conn.getOutputStream();
                os.write(bodyPayload.getBytes("UTF-8"));
                os.close();
            }

            int code = conn.getResponseCode();
            String mergedCookies = mergeCookies(cookies, conn.getHeaderFields().get("Set-Cookie"));
            if ((code == 301 || code == 302 || code == 303 || code == 307 || code == 308) && depth < 3) {
                String loc = conn.getHeaderField("Location");
                if (loc != null && !loc.trim().isEmpty()) {
                    URL nextUrl = new URL(url, loc.trim());
                    String nextMethod = (code == 301 || code == 302 || code == 303) ? "GET" : method;
                    String nextBody = "GET".equals(nextMethod) ? null : bodyPayload;
                    return requestHttpInternal(nextMethod, nextUrl.toString(), nextBody, contentType, extraHeaders, mergedCookies, depth + 1, connectMs, readMs);
                }
            }

            InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            String body = read(in);
            return new HttpResp(code, body, mergedCookies, urlStr);
        } catch (Exception e) {
            String err = e.getClass().getSimpleName() + (e.getMessage() != null ? ": " + e.getMessage() : "");
            return new HttpResp(0, "", cookies == null ? "" : cookies, urlStr, err);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String mergeCookies(String existing, List<String> setCookieHeaders) {
        Map<String, String> map = new LinkedHashMap<>();
        if (existing != null && !existing.isEmpty()) {
            for (String part : existing.split(";")) {
                String[] kv = part.trim().split("=", 2);
                if (kv.length == 2 && !kv[0].isEmpty()) map.put(kv[0], kv[1]);
            }
        }
        if (setCookieHeaders != null) {
            for (String h : setCookieHeaders) {
                if (h == null) continue;
                String first = h.split(";", 2)[0].trim();
                String[] kv = first.split("=", 2);
                if (kv.length == 2 && !kv[0].isEmpty()) map.put(kv[0], kv[1]);
            }
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }

    private static String extractTokenFromJson(String body) {
        if (body == null || body.trim().isEmpty()) return null;
        try {
            JSONObject o = new JSONObject(body.trim());
            String t = first(o, "token", "access_token", "jwt", "auth_token");
            if (t != null) return t;
            JSONObject data = o.optJSONObject("data");
            if (data != null) return first(data, "token", "access_token", "jwt", "auth_token");
        } catch (Exception ignored) {}
        return null;
    }

    private static class ParsedBalance {
        final boolean found;
        final String balance;
        final String currency;

        ParsedBalance(boolean found, String balance, String currency) {
            this.found = found;
            this.balance = balance;
            this.currency = currency;
        }
    }

    private static ParsedBalance extractFromJsonObject(JSONObject o, int depth) {
        if (o == null || depth > 5) return new ParsedBalance(false, "", "");
        String status = o.optString("status", "").trim().toLowerCase(Locale.US);
        boolean explicitFail = !readJsonBool(o, "ok", true)
                || !readJsonBool(o, "success", true)
                || "error".equals(status)
                || "fail".equals(status)
                || "failed".equals(status)
                || "auth_failed".equals(status);
        if (explicitFail && !o.has("balance") && !o.has("credit")) {
            return new ParsedBalance(false, "", "");
        }

        String cur = first(o, CURRENCY_KEYS);
        if (cur == null) cur = "";

        String rawVal = first(o, BALANCE_KEYS);
        if (rawVal != null && !"Active".equalsIgnoreCase(rawVal.trim())) {
            ParsedBalance split = splitAmountAndCurrency(rawVal, cur);
            if (split.found) return split;
        }

        for (String nested : NESTED_KEYS) {
            JSONObject childObj = o.optJSONObject(nested);
            if (childObj != null) {
                ParsedBalance sub = extractFromJsonObject(childObj, depth + 1);
                if (sub.found) {
                    String resolvedCur = !sub.currency.isEmpty() ? sub.currency : cur;
                    return new ParsedBalance(true, sub.balance, resolvedCur);
                }
            }
            JSONArray childArr = o.optJSONArray(nested);
            if (childArr != null) {
                for (int i = 0; i < Math.min(childArr.length(), 3); i++) {
                    JSONObject item = childArr.optJSONObject(i);
                    if (item != null) {
                        ParsedBalance sub = extractFromJsonObject(item, depth + 1);
                        if (sub.found) {
                            String resolvedCur = !sub.currency.isEmpty() ? sub.currency : cur;
                            return new ParsedBalance(true, sub.balance, resolvedCur);
                        }
                    }
                }
            }
            if ("data".equals(nested) || "result".equals(nested) || "response".equals(nested)) {
                Object scalar = o.opt(nested);
                if (scalar != null && !(scalar instanceof JSONObject) && !(scalar instanceof JSONArray)) {
                    ParsedBalance split = splitAmountAndCurrency(String.valueOf(scalar), cur);
                    if (split.found) return split;
                }
            }
        }
        return new ParsedBalance(false, "", "");
    }

    private static ParsedBalance splitAmountAndCurrency(String raw, String fallbackCur) {
        if (raw == null) return new ParsedBalance(false, "", "");
        String s = raw.trim();
        if (s.isEmpty() || "Active".equalsIgnoreCase(s)) return new ParsedBalance(false, "", "");
        Matcher m = Pattern.compile("(-?\\d+(?:,\\d{3})*(?:\\.\\d+)?)").matcher(s);
        if (!m.find()) return new ParsedBalance(false, "", "");
        String num = m.group(1).replace(",", "");
        String cur = fallbackCur == null ? "" : fallbackCur.trim();
        String rem = (s.substring(0, m.start()) + " " + s.substring(m.end())).trim();
        Matcher cm = Pattern.compile("(BDT|TK|TAKA|USD|EUR|GBP|INR|AED|SAR|QAR|OMR|MYR|SGD|AUD|CAD|PKR|NPR|\\$|৳|€|£|₹)", Pattern.CASE_INSENSITIVE).matcher(rem);
        if (cm.find()) {
            cur = cm.group(1).toUpperCase(Locale.US);
        }
        if (!cur.isEmpty() && num.toLowerCase(Locale.US).contains(cur.toLowerCase(Locale.US))) {
            cur = "";
        }
        return new ParsedBalance(true, num, cur);
    }

    private static ParsedBalance parseBalanceResponse(String responseBody) {
        return parseBalanceResponse(responseBody, false);
    }

    private static ParsedBalance parseBalanceResponse(String responseBody, boolean allowHtmlDashboard) {
        if (responseBody == null) return new ParsedBalance(false, "", "");
        String trimmed = responseBody.trim();
        if (trimmed.isEmpty()) return new ParsedBalance(false, "", "");

        // 1) JSON object or array
        if (trimmed.startsWith("{")) {
            try {
                ParsedBalance pb = extractFromJsonObject(new JSONObject(trimmed), 0);
                if (pb.found) return pb;
            } catch (Exception ignored) {}
        } else if (trimmed.startsWith("[")) {
            try {
                JSONArray arr = new JSONArray(trimmed);
                for (int i = 0; i < Math.min(arr.length(), 3); i++) {
                    JSONObject item = arr.optJSONObject(i);
                    if (item != null) {
                        ParsedBalance pb = extractFromJsonObject(item, 0);
                        if (pb.found) return pb;
                    }
                }
            } catch (Exception ignored) {}
        }

        String lower = trimmed.toLowerCase(Locale.US);
        boolean isHtml = lower.contains("<html") || lower.contains("<!doctype");
        if (isHtml) {
            if (!allowHtmlDashboard && trimmed.length() > 600) {
                return new ParsedBalance(false, "", "");
            }
            if (allowHtmlDashboard) {
                return extractAuthenticatedHtmlBalance(trimmed);
            }
        }
        if (Pattern.compile("(?i)\\b(invalid\\s+(?:user|username|password|login|pin|credentials)|wrong\\s+password|unauthorized|authentication\\s+failed|access\\s+denied)\\b").matcher(trimmed).find()) {
            return new ParsedBalance(false, "", "");
        }

        // 2) XML tags (<balance>125.50</balance>, <Credit>10.0</Credit>)
        String xmlCur = "";
        Matcher xcm = Pattern.compile("(?is)<(?:currency|unit|currency_code)[^>]*>\\s*([^<]{1,16})\\s*</").matcher(trimmed);
        if (xcm.find()) xmlCur = xcm.group(1).trim();
        Matcher xm = Pattern.compile("(?is)<(?:balance|credit|amount|user_balance|account_balance|remaining_credit|bal)[^>]*>\\s*([^<]{1,40})\\s*</").matcher(trimmed);
        if (xm.find()) {
            ParsedBalance pb = splitAmountAndCurrency(xm.group(1), xmlCur);
            if (pb.found) return pb;
        }

        // 3) Key=Value (balance=125.50&currency=BDT)
        String kvCur = "";
        Matcher kcm = Pattern.compile("(?i)(?:^|[&\\r\\n\\s])(?:currency|unit)\\s*=\\s*([A-Za-z$৳€£₹]{1,8})").matcher(trimmed);
        if (kcm.find()) kvCur = kcm.group(1).trim();
        Matcher kvm = Pattern.compile("(?i)(?:^|[&\\r\\n\\s])(?:balance|credit|bal|user_balance|account_balance|amount)\\s*=\\s*([^\\r\\n&]{1,32})").matcher(trimmed);
        if (kvm.find()) {
            ParsedBalance pb = splitAmountAndCurrency(kvm.group(1), kvCur);
            if (pb.found) return pb;
        }

        // 4) Plain text labeled balance ("Balance: 125.50 BDT", "Credit: $10.00")
        String plain = trimmed.replaceAll("<[^>]+>", " ").trim();
        Matcher pm = Pattern.compile("(?i)(?:current\\s+balance|account\\s+balance|your\\s+balance(?:\\s+is)?|remaining\\s+balance|available\\s+balance|balance|credit|talktime|bal)\\s*(?:is|[:=\\-])\\s*([$৳€£₹]?\\s*-?\\d+(?:,\\d{3})*(?:\\.\\d+)?\\s*(?:BDT|TK|TAKA|USD|EUR|GBP|INR|AED|SAR|QAR|OMR|MYR|SGD|AUD|CAD|PKR|NPR|\\$|৳)?)").matcher(plain);
        if (pm.find()) {
            ParsedBalance pb = splitAmountAndCurrency(pm.group(1), "");
            if (pb.found) return pb;
        }

        // 5) Pure standalone numeric / currency response from simple PHP scripts (e.g. "125.50" or "125.50 BDT")
        if (plain.length() <= 32 && Pattern.compile("(?i)^[$৳€£₹]?\\s*-?\\d+(?:,\\d{3})*(?:\\.\\d+)?\\s*(?:BDT|TK|TAKA|USD|EUR|GBP|INR|AED|SAR|QAR|OMR|MYR|SGD|AUD|CAD|PKR|NPR|\\$|৳)?$").matcher(plain).matches()) {
            ParsedBalance pb = splitAmountAndCurrency(plain, "");
            if (pb.found) return pb;
        }

        return new ParsedBalance(false, "", "");
    }

    private static ParsedBalance extractAuthenticatedHtmlBalance(String html) {
        if (html == null || html.trim().isEmpty()) return new ParsedBalance(false, "", "");
        if (Pattern.compile("(?i)<input\\b[^>]*type\\s*=\\s*[\"']?password[\"']?").matcher(html).find()) {
            return new ParsedBalance(false, "", "");
        }
        Matcher dm = Pattern.compile("(?i)data-(?:balance|credit)\\s*=\\s*[\"']([^\"']{1,40})[\"']").matcher(html);
        if (dm.find()) {
            ParsedBalance pb = splitAmountAndCurrency(dm.group(1), "");
            if (pb.found) return pb;
        }
        Matcher jm = Pattern.compile("(?i)[\"']?(?:current_balance|account_balance|available_balance|user_balance|remaining_credit|balance|credit|wallet)[\"']?\\s*[:=]\\s*[\"']?(-?\\d+(?:\\.\\d{1,4})?)[\"']?(?:\\s*,\\s*[\"']?currency[\"']?\\s*[:=]\\s*[\"']([A-Za-z$৳€£₹]{1,6})[\"'])?").matcher(html);
        if (jm.find()) {
            String cur = jm.group(2) != null ? jm.group(2).trim().toUpperCase(Locale.US) : "";
            return new ParsedBalance(true, jm.group(1), cur);
        }
        String noScripts = html.replaceAll("(?is)<(script|style|noscript)\\b[^>]*>.*?</\\1>", " ");
        String spaced = noScripts.replaceAll("(?i)</(?:td|th|div|span|p|li|dd|dt|h[1-6]|label|strong|b|tr)>", "\n");
        String plain = spaced.replaceAll("<[^>]+>", " ").replaceAll("[ \\t]+", " ");
        Matcher pm = Pattern.compile("(?i)(?:current\\s+balance|available\\s+balance|account\\s+balance|remaining\\s+balance|main\\s+balance|wallet\\s+balance|your\\s+balance(?:\\s+is)?|remaining\\s+credit|sip\\s+balance|user\\s+balance|talktime|balance|credit|wallet|bal)\\s*[:=\\-|\\s\\n]{1,6}([$৳€£₹]?\\s*-?\\d+(?:,\\d{3})*(?:\\.\\d{1,4})?\\s*(?:BDT|TK|TAKA|USD|EUR|GBP|INR|AED|SAR|QAR|OMR|MYR|SGD|AUD|CAD|PKR|NPR|\\$|৳|€|£|₹)?)").matcher(plain);
        if (pm.find()) {
            ParsedBalance pb = splitAmountAndCurrency(pm.group(1), "");
            if (pb.found) return pb;
        }
        return new ParsedBalance(false, "", "");
    }

    private static String read(InputStream in) throws Exception {
        if (in == null) return "";
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder b = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) {
            if (b.length() > 0) b.append('\n');
            b.append(line);
        }
        r.close();
        return b.toString();
    }

    private static String first(JSONObject o, String... keys) {
        if (o == null) return null;
        for (String key : keys) {
            if (o.has(key) && !o.isNull(key)) {
                String v = o.optString(key, null);
                if (v != null && !v.trim().isEmpty()) return v;
            }
        }
        return null;
    }

    private static void postBalance(final Listener l, final String b, final String c) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            public void run() { l.onBalance(b, c); }
        });
    }

    private static void postError(final Listener l, final String e) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            public void run() { l.onError(e); }
        });
    }

    private IPDialBalanceManager() {}
}
