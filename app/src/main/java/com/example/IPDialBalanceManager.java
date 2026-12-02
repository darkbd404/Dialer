package com.example;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Locale;

public final class IPDialBalanceManager {

    public interface Listener {
        void onBalance(String balance, String currency);
        void onError(String message);
    }

    public interface TestListener {
        void onResult(boolean ok, String balance, String currency, String rawPreview);
    }

    public static void refresh(final Context context, final Listener listener) {
        final String customEndpoint = IPDialFeatureStore.getBalanceApi(context);
        final String token = IPDialFeatureStore.getBalanceToken(context);
        final String user = IPDialFeatureStore.getSipUser(context);
        final String pass = IPDialFeatureStore.getSipPass(context);
        final String server = IPDialFeatureStore.getSipServer(context).trim();
        final int port = IPDialFeatureStore.getSipPort(context);
        final String remoteTemplate = IPDialToolsStore.getRemoteBalanceApiTemplate(context);

        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String responseBody = null;
                    if (customEndpoint != null && !customEndpoint.trim().isEmpty()) {
                        String resolvedUrl = expandTemplate(customEndpoint.trim(), server, user, port, pass);
                        responseBody = fetchGet(resolvedUrl, token);
                    } else if (!user.isEmpty() && !pass.isEmpty() && !server.isEmpty()) {
                        // Strategy 1: Admin-configured live SIP Balance API (supports all domains)
                        if (remoteTemplate != null && !remoteTemplate.trim().isEmpty()) {
                            try {
                                String apiUrl = expandTemplate(remoteTemplate.trim(), server, user, port, pass);
                                String tplBody = fetchGet(apiUrl, token);
                                if (hasParseableBalance(tplBody)) {
                                    responseBody = tplBody;
                                }
                            } catch (Exception ignored) {}
                        }

                        // Strategy 2: Direct provider mobile billing API fallback
                        if (responseBody == null) {
                            String lowerSrv = server.toLowerCase(Locale.US);
                            String directApi = (lowerSrv.contains("webvoice") || lowerSrv.contains("103.129.202.202"))
                                    ? "https://billing.webvoice.net/api/mobile/login"
                                    : "https://" + server + "/api/mobile/login";
                            try {
                                responseBody = fetchPostJsonLogin(directApi, user, pass);
                            } catch (Exception e) {
                                if (!lowerSrv.contains("webvoice") && !lowerSrv.equals("sip.amarip.net")) {
                                    responseBody = fetchPostJsonLogin("https://sip.amarip.net/api/mobile/login", user, pass);
                                } else {
                                    throw e;
                                }
                            }
                        }
                    } else {
                        if (listener != null) postError(listener, "Sign in with SIP credentials first");
                        return;
                    }

                    ParsedBalance parsed = parseBalanceResponse(responseBody);
                    IPDialFeatureStore.setBalance(context, parsed.balance, parsed.currency);
                    if (listener != null) postBalance(listener, parsed.balance, parsed.currency);
                } catch (final Exception e) {
                    String existingBal = IPDialFeatureStore.getBalance(context);
                    String existingCur = IPDialFeatureStore.getBalanceCurrency(context);
                    if (!existingBal.isEmpty() && !"Active".equalsIgnoreCase(existingBal)) {
                        if (listener != null) postBalance(listener, existingBal, existingCur);
                    } else {
                        IPDialFeatureStore.setBalance(context, "Active", "");
                        if (listener != null) postBalance(listener, "Active", "");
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
        final String server = IPDialFeatureStore.getSipServer(context).trim();
        final int port = IPDialFeatureStore.getSipPort(context);

        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String rawTpl = (endpointOrTemplate == null || endpointOrTemplate.trim().isEmpty())
                            ? IPDialToolsStore.getRemoteBalanceApiTemplate(context)
                            : endpointOrTemplate.trim();
                    String url = expandTemplate(rawTpl, server, user, port, pass);
                    String body = fetchGet(url, token);
                    ParsedBalance parsed = parseBalanceResponse(body);
                    if (parsed.found) {
                        IPDialFeatureStore.setBalance(context, parsed.balance, parsed.currency);
                    }
                    final String preview = body != null && body.length() > 380
                            ? body.substring(0, 380) + "..."
                            : (body == null ? "" : body);
                    new Handler(Looper.getMainLooper()).post(new Runnable() {
                        @Override public void run() {
                            if (listener != null) {
                                listener.onResult(parsed.found, parsed.balance, parsed.currency, preview);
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

    public static String expandTemplate(String template, String domain, String user, int port, String pass) {
        if (template == null) return "";
        String out = template;
        out = out.replace("{domain}", urlEncodeSafe(domain));
        out = out.replace("{user}", urlEncodeSafe(user));
        out = out.replace("{port}", String.valueOf(port > 0 ? port : 5060));
        out = out.replace("{pass}", urlEncodeSafe(pass));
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

    private static String fetchGet(String urlStr, String token) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(12000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");
            if (token != null && !token.trim().isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + token.trim());
            }
            int code = conn.getResponseCode();
            InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            String body = read(in);
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
            return body;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String fetchPostJsonLogin(String apiUrl, String user, String pass) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(apiUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "application/json");
            conn.setDoOutput(true);
            JSONObject login = new JSONObject();
            login.put("username", user);
            login.put("password", pass);
            OutputStream os = conn.getOutputStream();
            os.write(login.toString().getBytes("UTF-8"));
            os.close();

            int code = conn.getResponseCode();
            InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            String body = read(in);
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
            return body;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static boolean hasParseableBalance(String body) {
        if (body == null || body.trim().isEmpty()) return false;
        try {
            ParsedBalance pb = parseBalanceResponse(body);
            return pb.found && !"Active".equalsIgnoreCase(pb.balance);
        } catch (Exception e) {
            return false;
        }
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

    private static ParsedBalance parseBalanceResponse(String responseBody) {
        String cleanVal = "0.00";
        String cur = "";
        boolean found = false;
        try {
            JSONObject o = new JSONObject(responseBody);
            if (o.has("ok") && !o.optBoolean("ok", true)) {
                return new ParsedBalance(false, "0.00", "");
            }
            String value = first(o, "balance_text", "balance", "credit", "amount", "points", "money", "wallet", "cash");
            String currency = first(o, "currency", "unit", "currency_code", "symbol");

            if (value == null) {
                JSONObject data = o.optJSONObject("data");
                if (data != null) {
                    value = first(data, "balance_text", "balance", "credit", "amount", "points", "money", "wallet", "cash");
                    if (currency == null) {
                        currency = first(data, "currency", "unit", "currency_code", "symbol");
                    }
                    JSONObject client = data.optJSONObject("client");
                    if (client != null && value == null) {
                        value = first(client, "balance_text", "balance", "credit", "amount", "points", "money", "wallet", "cash");
                        if (currency == null) {
                            currency = first(client, "currency", "unit", "currency_code", "symbol");
                        }
                    }
                }
            }
            if (value != null && !value.trim().isEmpty()) {
                cleanVal = value.trim();
                found = true;
            }
            if (currency != null) {
                cur = currency.trim();
            }
        } catch (Exception parseEx) {
            if (responseBody != null && responseBody.length() < 30 && !responseBody.contains("<") && !responseBody.trim().isEmpty()) {
                cleanVal = responseBody.trim();
                found = true;
            } else {
                cleanVal = "Active";
            }
        }

        if (!cur.isEmpty() && cleanVal.toLowerCase(Locale.US).contains(cur.toLowerCase(Locale.US))) {
            cur = "";
        }
        return new ParsedBalance(found, cleanVal, cur);
    }

    private static String read(InputStream in) throws Exception {
        if (in == null) return "";
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder b = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) b.append(line);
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
