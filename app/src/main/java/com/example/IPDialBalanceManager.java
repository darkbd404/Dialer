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
import java.util.Locale;

public final class IPDialBalanceManager {

    public interface Listener {
        void onBalance(String balance, String currency);
        void onError(String message);
    }

    public static void refresh(final Context context, final Listener listener) {
        final String customEndpoint = IPDialFeatureStore.getBalanceApi(context);
        final String token = IPDialFeatureStore.getBalanceToken(context);
        final String user = IPDialFeatureStore.getSipUser(context);
        final String pass = IPDialFeatureStore.getSipPass(context);
        final String server = IPDialFeatureStore.getSipServer(context).toLowerCase(Locale.US).trim();

        new Thread(new Runnable() {
            @Override public void run() {
                HttpURLConnection conn = null;
                try {
                    String responseBody;
                    if (customEndpoint != null && !customEndpoint.trim().isEmpty()) {
                        URL url = new URL(customEndpoint.trim());
                        conn = (HttpURLConnection) url.openConnection();
                        conn.setConnectTimeout(10000);
                        conn.setReadTimeout(10000);
                        conn.setRequestMethod("GET");
                        conn.setRequestProperty("Accept", "application/json");
                        if (token != null && !token.trim().isEmpty()) {
                            conn.setRequestProperty("Authorization", "Bearer " + token.trim());
                        }
                        int code = conn.getResponseCode();
                        InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
                        responseBody = read(in);
                        if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
                    } else if (!user.isEmpty() && !pass.isEmpty() && !server.isEmpty()) {
                        String api = (server.contains("webvoice") || server.contains("103.129.202.202"))
                                ? "https://billing.webvoice.net/api/mobile/login"
                                : "https://sip.amarip.net/api/mobile/login";
                        URL url = new URL(api);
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
                        responseBody = read(in);
                        if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
                    } else {
                        if (listener != null) postError(listener, "Sign in with SIP credentials first");
                        return;
                    }

                    String cleanVal = "0.00";
                    String cur = "";
                    try {
                        JSONObject o = new JSONObject(responseBody);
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
                        }
                        if (currency != null) {
                            cur = currency.trim();
                        }
                    } catch (Exception parseEx) {
                        if (responseBody != null && responseBody.length() < 30 && !responseBody.contains("<")) {
                            cleanVal = responseBody.trim();
                        } else {
                            cleanVal = "Active";
                        }
                    }

                    if (!cur.isEmpty() && cleanVal.toLowerCase(Locale.US).contains(cur.toLowerCase(Locale.US))) {
                        cur = "";
                    }
                    IPDialFeatureStore.setBalance(context, cleanVal, cur);
                    if (listener != null) postBalance(listener, cleanVal, cur);
                } catch (final Exception e) {
                    IPDialFeatureStore.setBalance(context, "Active", "");
                    if (listener != null) {
                        postBalance(listener, "Active", "");
                    }
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
        }, "SIP-BALANCE").start();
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
