package com.example;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.common.api.Scope;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Arrays;
import java.util.List;

public final class IPDialGoogleDriveBackup {

    private static final String DRIVE_FOLDER_NAME = "Salam Caller Recordings";

    public interface AuthCallback {
        void onAuthorized(String accessToken, String email, String displayName);
        void onResolutionRequired(PendingIntent pendingIntent);
        void onError(String message);
    }

    public interface UploadCallback {
        void onSuccess(String fileName, String driveFileId);
        void onError(String message);
    }

    private static List<Scope> requiredScopes() {
        return Arrays.asList(
                new Scope("https://www.googleapis.com/auth/drive.file"),
                new Scope("https://www.googleapis.com/auth/userinfo.email"),
                new Scope("https://www.googleapis.com/auth/userinfo.profile")
        );
    }

    public static void authorizeDrive(final Context context, final AuthCallback callback) {
        try {
            AuthorizationRequest.Builder reqBuilder = AuthorizationRequest.builder()
                    .setRequestedScopes(requiredScopes());

            Identity.getAuthorizationClient(context)
                    .authorize(reqBuilder.build())
                    .addOnSuccessListener(result -> handleAuthorizationResult(context, result, callback))
                    .addOnFailureListener(e -> postError(callback,
                            e.getMessage() == null ? "Google authorization failed" : e.getMessage()));
        } catch (Exception e) {
            postError(callback, e.getMessage() == null ? "Google Drive auth unavailable" : e.getMessage());
        }
    }

    public static void handleResolutionResult(Context context, Intent data, AuthCallback callback) {
        try {
            AuthorizationResult result = Identity.getAuthorizationClient(context)
                    .getAuthorizationResultFromIntent(data);
            handleAuthorizationResult(context, result, callback);
        } catch (Exception e) {
            postError(callback, e.getMessage() == null ? "Google sign-in cancelled" : e.getMessage());
        }
    }

    private static void handleAuthorizationResult(final Context context,
                                                  final AuthorizationResult result,
                                                  final AuthCallback callback) {
        if (result.hasResolution() && result.getPendingIntent() != null) {
            postOnMain(() -> callback.onResolutionRequired(result.getPendingIntent()));
            return;
        }
        final String token = result.getAccessToken();
        if (token == null || token.trim().isEmpty()) {
            postError(callback, "Missing Google Drive access token");
            return;
        }
        new Thread(() -> {
            String email = "";
            String name = "";
            try {
                String userJson = httpGet("https://www.googleapis.com/oauth2/v3/userinfo", token);
                JSONObject o = new JSONObject(userJson);
                email = o.optString("email", "");
                name = o.optString("name", "");
            } catch (Exception ignored) {}

            if (!email.isEmpty()) {
                IPDialFeatureStore.setGoogleAccount(context, email, name);
            } else if (IPDialFeatureStore.getGoogleEmail(context).isEmpty()) {
                IPDialFeatureStore.setGoogleAccount(context, "Google Drive Connected", name);
                email = "Google Drive Connected";
            }
            final String finalEmail = email.isEmpty() ? IPDialFeatureStore.getGoogleEmail(context) : email;
            final String finalName = name.isEmpty() ? IPDialFeatureStore.getGoogleName(context) : name;
            postOnMain(() -> callback.onAuthorized(token, finalEmail, finalName));
        }, "GDRIVE-USERINFO").start();
    }

    public static void signOut(Context context) {
        IPDialFeatureStore.clearGoogleAccount(context);
    }

    public static void uploadRecording(final Context context, final File file, final UploadCallback callback) {
        if (file == null || !file.exists()) {
            postUploadError(callback, "Recording file missing");
            return;
        }
        authorizeDrive(context, new AuthCallback() {
            @Override
            public void onAuthorized(final String accessToken, String email, String displayName) {
                new Thread(() -> {
                    try {
                        String folderId = findOrCreateFolder(accessToken, DRIVE_FOLDER_NAME);
                        String fileId = uploadMultipartFile(accessToken, file, folderId);
                        postOnMain(() -> callback.onSuccess(file.getName(), fileId));
                    } catch (Exception e) {
                        postUploadError(callback, e.getMessage() == null ? "Drive upload failed" : e.getMessage());
                    }
                }, "GDRIVE-UPLOAD").start();
            }

            @Override
            public void onResolutionRequired(PendingIntent pendingIntent) {
                postUploadError(callback, "Please sign in with Google Drive in Settings first");
            }

            @Override
            public void onError(String message) {
                postUploadError(callback, message);
            }
        });
    }

    public static void uploadRecordingWithToken(final String accessToken,
                                                final File file,
                                                final UploadCallback callback) {
        new Thread(() -> {
            try {
                String folderId = findOrCreateFolder(accessToken, DRIVE_FOLDER_NAME);
                String fileId = uploadMultipartFile(accessToken, file, folderId);
                postOnMain(() -> callback.onSuccess(file.getName(), fileId));
            } catch (Exception e) {
                postUploadError(callback, e.getMessage() == null ? "Drive upload failed" : e.getMessage());
            }
        }, "GDRIVE-UPLOAD-TOK").start();
    }

    private static String findOrCreateFolder(String token, String folderName) throws Exception {
        String q = "mimeType='application/vnd.google-apps.folder' and name='" +
                folderName.replace("'", "\\'") + "' and trashed=false";
        String searchUrl = "https://www.googleapis.com/drive/v3/files?q=" +
                URLEncoder.encode(q, "UTF-8") + "&fields=files(id,name)";
        String res = httpGet(searchUrl, token);
        JSONObject obj = new JSONObject(res);
        JSONArray files = obj.optJSONArray("files");
        if (files != null && files.length() > 0) {
            return files.getJSONObject(0).getString("id");
        }

        JSONObject meta = new JSONObject();
        meta.put("name", folderName);
        meta.put("mimeType", "application/vnd.google-apps.folder");
        String created = httpPostJson("https://www.googleapis.com/drive/v3/files", token, meta.toString());
        return new JSONObject(created).getString("id");
    }

    private static String uploadMultipartFile(String token, File file, String folderId) throws Exception {
        String boundary = "----SalamCallerBoundary" + System.currentTimeMillis();
        URL url = new URL("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart");
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("Content-Type", "multipart/related; boundary=" + boundary);

        JSONObject meta = new JSONObject();
        meta.put("name", file.getName());
        if (folderId != null && !folderId.isEmpty()) {
            meta.put("parents", new JSONArray().put(folderId));
        }

        OutputStream os = conn.getOutputStream();
        String part1 = "--" + boundary + "\r\n" +
                "Content-Type: application/json; charset=UTF-8\r\n\r\n" +
                meta.toString() + "\r\n";
        os.write(part1.getBytes("UTF-8"));

        String part2Hdr = "--" + boundary + "\r\n" +
                "Content-Type: audio/mp4\r\n\r\n";
        os.write(part2Hdr.getBytes("UTF-8"));

        FileInputStream fis = new FileInputStream(file);
        byte[] buf = new byte[8192];
        int len;
        while ((len = fis.read(buf)) > 0) {
            os.write(buf, 0, len);
        }
        fis.close();

        os.write(("\r\n--" + boundary + "--\r\n").getBytes("UTF-8"));
        os.flush();
        os.close();

        int code = conn.getResponseCode();
        InputStream is = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
        String resp = readAll(is);
        conn.disconnect();
        if (code < 200 || code >= 300) {
            throw new Exception("Drive upload HTTP " + code);
        }
        return new JSONObject(resp).optString("id", "uploaded");
    }

    private static String httpGet(String urlStr, String token) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);
        conn.setRequestProperty("Authorization", "Bearer " + token);
        int code = conn.getResponseCode();
        String body = readAll(code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream());
        conn.disconnect();
        if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
        return body;
    }

    private static String httpPostJson(String urlStr, String token, String json) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        OutputStream os = conn.getOutputStream();
        os.write(json.getBytes("UTF-8"));
        os.close();
        int code = conn.getResponseCode();
        String body = readAll(code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream());
        conn.disconnect();
        if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
        return body;
    }

    private static String readAll(InputStream in) throws Exception {
        if (in == null) return "";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toString("UTF-8");
    }

    private static void postOnMain(Runnable r) {
        new Handler(Looper.getMainLooper()).post(r);
    }

    private static void postError(AuthCallback cb, String msg) {
        if (cb != null) postOnMain(() -> cb.onError(msg));
    }

    private static void postUploadError(UploadCallback cb, String msg) {
        if (cb != null) postOnMain(() -> cb.onError(msg));
    }

    private IPDialGoogleDriveBackup() {}
}
