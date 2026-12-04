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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class IPDialBalanceManager {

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
            "user_credit", "bal", "remain", "talktime", "amount", "points", "money", "wallet", "cash"
    };

    private static final String[] CURRENCY_KEYS = new String[] {
            "currency", "currency_code", "unit", "symbol"
    };

    private static final String[] NESTED_KEYS = new String[] {
            "data", "client", "user", "account", "wallet", "result", "info", "rows", "record", "response"
    };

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

    public static void refresh(final Context context, final Listener listener) {
        final String customEndpoint = IPDialFeatureStore.getBalanceApi(context);
        final String token = IPDialFeatureStore.getBalanceToken(context);
        final String user = IPDialFeatureStore.getSipUser(context);
        final String pass = IPDialFeatureStore.getSipPass(context);
        final String rawServer = IPDialFeatureStore.getSipServer(context).trim();
        final String server = normalizeHost(rawServer);
        final int port = IPDialFeatureStore.getSipPort(context);
        final String remoteTemplate = IPDialToolsStore.getRemoteBalanceApiTemplate(context);
        final String snapshotKey = buildAccountSnapshotKey(user, rawServer, port);

        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    if (!isSameActiveAccount(context, snapshotKey)) {
                        return;
                    }

                    // Priority 0: User-configured explicit custom Balance API endpoint
                    if (customEndpoint != null && !customEndpoint.trim().isEmpty()) {
                        String resolvedUrl = expandTemplate(customEndpoint.trim(), server.isEmpty() ? rawServer : server, user, port, pass);
                        ParsedBalance customParsed = tryCustomEndpoint(resolvedUrl, token, user, pass, server, port);
                        if (customParsed.found && isSameActiveAccount(context, snapshotKey)) {
                            IPDialFeatureStore.setBalance(context, customParsed.balance, customParsed.currency);
                            if (listener != null) postBalance(listener, customParsed.balance, customParsed.currency);
                            return;
                        }
                    }

                    if (user.isEmpty() || pass.isEmpty() || server.isEmpty()) {
                        if (listener != null) postError(listener, "Sign in with SIP credentials first");
                        return;
                    }

                    // Ask registered SIP socket for in-band balance if not already cached
                    SipEngine sip = IPDialCore.sip(context);
                    if (sip.isRegistered()) {
                        sip.requestSipBalanceProbe();
                    }

                    // Priority 1: Admin-configured live SIP Balance API proxy
                    if (remoteTemplate != null && !remoteTemplate.trim().isEmpty()) {
                        try {
                            String apiUrl = expandTemplate(remoteTemplate.trim(), server, user, port, pass);
                            HttpResp tplResp = requestHttp("GET", apiUrl, null, null, authHeaders(token), null);
                            ParsedBalance pb = parseBalanceResponse(tplResp.body);
                            if (pb.found && isSameActiveAccount(context, snapshotKey)) {
                                IPDialFeatureStore.setBalance(context, pb.balance, pb.currency);
                                if (listener != null) postBalance(listener, pb.balance, pb.currency);
                                return;
                            }
                        } catch (Exception ignored) {}
                    }

                    // Priority 2: SIP protocol in-band balance (REGISTER/NOTIFY/MESSAGE headers)
                    String inBandBal = sip.getLastSipBalance();
                    if (inBandBal != null && !inBandBal.isEmpty() && !"Active".equalsIgnoreCase(inBandBal)) {
                        if (isSameActiveAccount(context, snapshotKey)) {
                            String inBandCur = sip.getLastSipBalanceCurrency();
                            IPDialFeatureStore.setBalance(context, inBandBal, inBandCur);
                            if (listener != null) postBalance(listener, inBandBal, inBandCur);
                            return;
                        }
                    }

                    // Priority 3: Direct on-device multi-protocol softswitch discovery
                    ParsedBalance directParsed = discoverDirectBillingBalance(server, user, port, pass);
                    if (directParsed.found && isSameActiveAccount(context, snapshotKey)) {
                        IPDialFeatureStore.setBalance(context, directParsed.balance, directParsed.currency);
                        if (listener != null) postBalance(listener, directParsed.balance, directParsed.currency);
                        return;
                    }

                    // Priority 4: Re-check SIP in-band balance in case SUBSCRIBE/NOTIFY arrived during HTTP check
                    inBandBal = sip.getLastSipBalance();
                    if (inBandBal != null && !inBandBal.isEmpty() && !"Active".equalsIgnoreCase(inBandBal)) {
                        if (isSameActiveAccount(context, snapshotKey)) {
                            String inBandCur = sip.getLastSipBalanceCurrency();
                            IPDialFeatureStore.setBalance(context, inBandBal, inBandCur);
                            if (listener != null) postBalance(listener, inBandBal, inBandCur);
                            return;
                        }
                    }

                    if (!isSameActiveAccount(context, snapshotKey)) {
                        return;
                    }

                    // Preserve only a real numeric/valid cached balance for this exact account (never "Active")
                    String existingBal = IPDialFeatureStore.getBalance(context);
                    String existingCur = IPDialFeatureStore.getBalanceCurrency(context);
                    if (!existingBal.isEmpty() && !"Active".equalsIgnoreCase(existingBal)) {
                        if (listener != null) postBalance(listener, existingBal, existingCur);
                    } else {
                        IPDialFeatureStore.setBalance(context, "", "");
                        if (listener != null) {
                            postError(listener, "Balance API not exposed by " + server);
                        }
                    }
                } catch (final Exception e) {
                    if (!isSameActiveAccount(context, snapshotKey)) {
                        return;
                    }
                    String existingBal = IPDialFeatureStore.getBalance(context);
                    String existingCur = IPDialFeatureStore.getBalanceCurrency(context);
                    if (!existingBal.isEmpty() && !"Active".equalsIgnoreCase(existingBal)) {
                        if (listener != null) postBalance(listener, existingBal, existingCur);
                    } else {
                        IPDialFeatureStore.setBalance(context, "", "");
                        if (listener != null) {
                            postError(listener, e.getMessage() != null ? e.getMessage() : "Unable to fetch balance");
                        }
                    }
                }
            }
        }, "SIP-BALANCE").start();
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
                    String rawTpl = (endpointOrTemplate == null || endpointOrTemplate.trim().isEmpty())
                            ? IPDialToolsStore.getRemoteBalanceApiTemplate(context)
                            : endpointOrTemplate.trim();
                    String url = expandTemplate(rawTpl, server, user, port, pass);
                    HttpResp resp = requestHttp("GET", url, null, null, authHeaders(token), null);
                    ParsedBalance parsed = parseBalanceResponse(resp.body);

                    // If default template returned no balance, run direct multi-protocol discovery as fallback test
                    String previewBody = resp.body;
                    if (!parsed.found && !server.isEmpty() && !user.isEmpty() && !pass.isEmpty()
                            && (endpointOrTemplate == null || endpointOrTemplate.trim().isEmpty()
                            || rawTpl.contains("salam864.shop/sip_api"))) {
                        ParsedBalance direct = discoverDirectBillingBalance(server, user, port, pass);
                        if (direct.found) {
                            parsed = direct;
                            previewBody = "Matched directly via provider billing endpoint: "
                                    + direct.balance + (direct.currency.isEmpty() ? "" : " " + direct.currency);
                        }
                    }

                    if (parsed.found) {
                        IPDialFeatureStore.setBalance(context, parsed.balance, parsed.currency);
                    }
                    final String preview = previewBody != null && previewBody.length() > 1200
                            ? previewBody.substring(0, 1200) + "..."
                            : (previewBody == null ? "" : previewBody);
                    final ParsedBalance finalParsed = parsed;
                    new Handler(Looper.getMainLooper()).post(new Runnable() {
                        @Override public void run() {
                            if (listener != null) {
                                listener.onResult(finalParsed.found, finalParsed.balance, finalParsed.currency, preview);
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

    private static String buildAccountSnapshotKey(String user, String server, int port) {
        return (user == null ? "" : user.trim()) + "@" + (server == null ? "" : server.trim()) + ":" + (port > 0 ? port : 5060);
    }

    private static boolean isSameActiveAccount(Context c, String snapshotKey) {
        String cur = buildAccountSnapshotKey(
                IPDialFeatureStore.getSipUser(c),
                IPDialFeatureStore.getSipServer(c),
                IPDialFeatureStore.getSipPort(c)
        );
        return snapshotKey.equals(cur);
    }

    private static ParsedBalance tryCustomEndpoint(String url, String token, String user, String pass, String server, int port) {
        try {
            HttpResp getResp = requestHttp("GET", url, null, null, authHeaders(token), null);
            ParsedBalance pb = parseBalanceResponse(getResp.body);
            if (pb.found) return pb;
        } catch (Exception ignored) {}

        try {
            HttpResp postJson = requestHttp("POST", url, buildJsonCredentials(user, pass, server, port),
                    "application/json", authHeaders(token), null);
            ParsedBalance pb = parseBalanceResponse(postJson.body);
            if (pb.found) return pb;
        } catch (Exception ignored) {}

        try {
            String form = "user=" + urlEncodeRaw(user) + "&username=" + urlEncodeRaw(user)
                    + "&pass=" + urlEncodeRaw(pass) + "&password=" + urlEncodeRaw(pass);
            HttpResp postForm = requestHttp("POST", url, form, "application/x-www-form-urlencoded", authHeaders(token), null);
            ParsedBalance pb = parseBalanceResponse(postForm.body);
            if (pb.found) return pb;
        } catch (Exception ignored) {}

        return new ParsedBalance(false, "", "");
    }

    private static ParsedBalance discoverDirectBillingBalance(String server, String user, int port, String pass) {
        List<String> candidates = buildCandidateHosts(server);
        List<String> liveHosts = filterReachableHosts(candidates);
        if (liveHosts.isEmpty()) {
            return new ParsedBalance(false, "", "");
        }

        String jsonCreds = buildJsonCredentials(user, pass, server, port);
        String uEnc = urlEncodeRaw(user);
        String pEnc = urlEncodeRaw(pass);

        String[] jsonPaths = new String[] {
                "/api/mobile/login",
                "/api/mobile/balance",
                "/api/login",
                "/api/auth/login",
                "/api/v1/login",
                "/api/v1/mobile/login",
                "/api/v1/balance",
                "/api/balance",
                "/api/user/balance",
                "/api/client/balance",
                "/api/account/balance",
                "/api/sip/balance",
                "/mobile/login",
                "/mobile/balance"
        };

        String[] queryPaths = new String[] {
                "/getbalance.php",
                "/balance.php",
                "/get_balance.php",
                "/checkbalance.php",
                "/check_balance.php",
                "/api/getbalance.php",
                "/api/balance.php",
                "/api/get_balance.php",
                "/api/balance",
                "/api/getbalance",
                "/getbalance",
                "/balance",
                "/mobile/getbalance",
                "/mobile/balance",
                "/itelbilling/getbalance.php",
                "/billing/getbalance.php",
                "/billing/balance.php",
                "/vsservices/rest/balance",
                "/vsservices/getbalance",
                "/sip/balance",
                "/user/balance"
        };

        String[] formPaths = new String[] {
                "/getbalance.php",
                "/balance.php",
                "/api/balance.php",
                "/api/getbalance.php",
                "/index.php/authentication/login",
                "/mbilling/index.php/authentication/login",
                "/user/login"
        };

        for (String baseUrl : liveHosts) {
            // 1. JSON POST endpoints + Bearer token follow-up
            for (String path : jsonPaths) {
                HttpResp res = requestHttp("POST", baseUrl + path, jsonCreds, "application/json", null, null);
                if (res.code >= 200 && res.code < 300 && !res.body.trim().isEmpty()) {
                    ParsedBalance pb = parseBalanceResponse(res.body);
                    if (pb.found) return pb;

                    String tok = extractTokenFromJson(res.body);
                    if (tok != null && !tok.isEmpty()) {
                        Map<String, String> bearerHdr = authHeaders(tok);
                        String[] followPaths = new String[] {
                                "/api/mobile/balance", "/api/mobile/profile", "/api/balance",
                                "/api/user/balance", "/api/user", "/api/v1/balance", "/api/v1/profile"
                        };
                        for (String fp : followPaths) {
                            HttpResp fRes = requestHttp("GET", baseUrl + fp, null, null, bearerHdr, res.cookies);
                            if (fRes.code >= 200 && fRes.code < 300) {
                                ParsedBalance fpb = parseBalanceResponse(fRes.body);
                                if (fpb.found) return fpb;
                            }
                        }
                    }
                }
            }

            // 2. BD iTelSwitch / VoipSwitch / PHP GET Query APIs
            for (String qPath : queryPaths) {
                String[] queries = new String[] {
                        "?user=" + uEnc + "&pass=" + pEnc,
                        "?username=" + uEnc + "&password=" + pEnc
                };
                for (String qs : queries) {
                    HttpResp res = requestHttp("GET", baseUrl + qPath + qs, null, null, null, null);
                    if (res.code == 404 || res.code == 405 || res.code == 0) {
                        break;
                    }
                    if (res.code >= 200 && res.code < 300 && !res.body.trim().isEmpty()) {
                        ParsedBalance pb = parseBalanceResponse(res.body);
                        if (pb.found) return pb;
                    }
                }
            }

            // 3. Form POST + Cookie Session (MagnusBilling / ASTPP / PHP portals)
            String formBody = "user=" + uEnc + "&username=" + uEnc + "&pass=" + pEnc + "&password=" + pEnc;
            for (String fPath : formPaths) {
                HttpResp res = requestHttp("POST", baseUrl + fPath, formBody, "application/x-www-form-urlencoded", null, null);
                if (res.code == 404 || res.code == 405 || res.code == 0) {
                    continue;
                }
                if (res.code >= 200 && res.code < 300 && !res.body.trim().isEmpty()) {
                    ParsedBalance pb = parseBalanceResponse(res.body);
                    if (pb.found) return pb;

                    if (res.cookies != null && !res.cookies.isEmpty()) {
                        String[] followPaths = new String[] {
                                "/index.php/user/read", "/mbilling/index.php/user/read",
                                "/user/getBalance", "/user/balance", "/api/balance"
                        };
                        for (String fp : followPaths) {
                            HttpResp fRes = requestHttp("GET", baseUrl + fp, null, null, null, res.cookies);
                            if (fRes.code >= 200 && fRes.code < 300) {
                                ParsedBalance fpb = parseBalanceResponse(fRes.body);
                                if (fpb.found) return fpb;
                            }
                        }
                    }
                }
            }

            // 4. HTTP Basic Auth GET
            try {
                String basic = "Basic " + Base64.encodeToString((user + ":" + pass).getBytes("UTF-8"), Base64.NO_WRAP);
                Map<String, String> basicHdr = new LinkedHashMap<>();
                basicHdr.put("Authorization", basic);
                for (String bPath : new String[] {"/api/balance", "/api/v1/balance", "/user/balance"}) {
                    HttpResp res = requestHttp("GET", baseUrl + bPath, null, null, basicHdr, null);
                    if (res.code >= 200 && res.code < 300) {
                        ParsedBalance pb = parseBalanceResponse(res.body);
                        if (pb.found) return pb;
                    }
                }
            } catch (Exception ignored) {}
        }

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
        if (!isIp) {
            String[] parts = domain.split("\\.");
            String root = null;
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
                for (String sub : new String[] {"billing", "portal", "my", "user", "client", "app", "panel", "voip", "account", "cp", "reseller"}) {
                    hosts.add("https://" + sub + "." + root);
                    hosts.add("http://" + sub + "." + root);
                }
                hosts.add("https://" + root);
                hosts.add("http://" + root);
            } else {
                for (String sub : new String[] {"billing", "portal", "my", "panel", "user"}) {
                    hosts.add("https://" + sub + "." + domain);
                    hosts.add("http://" + sub + "." + domain);
                }
            }
        }

        hosts.add("http://" + domain + ":8080");
        hosts.add("https://" + domain + ":8443");
        hosts.add("http://" + domain + ":8000");
        hosts.add("http://" + domain + ":8888");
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
        HttpResp(int code, String body, String cookies) {
            this.code = code;
            this.body = body == null ? "" : body;
            this.cookies = cookies == null ? "" : cookies;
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
        return requestHttpInternal(method, urlStr, bodyPayload, contentType, extraHeaders, cookies, 0);
    }

    private static HttpResp requestHttpInternal(
            String method,
            String urlStr,
            String bodyPayload,
            String contentType,
            Map<String, String> extraHeaders,
            String cookies,
            int depth
    ) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(6500);
            conn.setRequestMethod(method);
            conn.setRequestProperty("Accept", "application/json, text/plain, application/xml, text/html, */*");
            conn.setRequestProperty("User-Agent", "SalamCaller-Balance/3.0");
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
            if ((code == 301 || code == 302 || code == 303 || code == 307 || code == 308) && depth < 2) {
                String loc = conn.getHeaderField("Location");
                if (loc != null && !loc.trim().isEmpty()) {
                    URL nextUrl = new URL(url, loc.trim());
                    String nextMethod = (code == 301 || code == 302 || code == 303) ? "GET" : method;
                    String nextBody = "GET".equals(nextMethod) ? null : bodyPayload;
                    return requestHttpInternal(nextMethod, nextUrl.toString(), nextBody, contentType, extraHeaders, mergedCookies, depth + 1);
                }
            }

            InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            String body = read(in);
            return new HttpResp(code, body, mergedCookies);
        } catch (Exception e) {
            return new HttpResp(0, "", cookies == null ? "" : cookies);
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
        if ((o.has("ok") && !o.optBoolean("ok", true)) || (o.has("success") && !o.optBoolean("success", true))) {
            // Still check if a numeric balance was somehow present alongside false? Usually false means failure
            String status = o.optString("status", "");
            if ("error".equalsIgnoreCase(status) || "auth_failed".equalsIgnoreCase(status) || !o.has("balance")) {
                return new ParsedBalance(false, "", "");
            }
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
        if ((lower.contains("<html") || lower.contains("<!doctype")) && trimmed.length() > 600) {
            return new ParsedBalance(false, "", "");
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
