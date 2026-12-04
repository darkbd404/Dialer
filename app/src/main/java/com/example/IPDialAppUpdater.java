package com.example;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class IPDialAppUpdater {

    private static final String TAG = "SALAM_APP_UPDATER";
    private static final Pattern DRIVE_ID_PATH_PATTERN =
            Pattern.compile("drive\\.google\\.com/(?:file/d/|open\\?id=|uc\\?(?:[^#]*&)?id=)([a-zA-Z0-9_-]{12,})");
    private static final Pattern HTML_APK_HREF_PATTERN =
            Pattern.compile("href\\s*=\\s*[\"']([^\"']+\\.apk(?:\\?[^\"']*)?)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern DRIVE_CONFIRM_PATTERN =
            Pattern.compile("name=\"confirm\"\\s+value=\"([^\"]+)\"");
    private static final Pattern DRIVE_UUID_PATTERN =
            Pattern.compile("name=\"uuid\"\\s+value=\"([^\"]+)\"");

    private static final OkHttpClient DOWNLOAD_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build();

    public interface UpdateCallback {
        void onProgress(float progress, String statusText);
        void onReadyToInstall(File apkFile);
        void onFallbackToBrowser(String url, String reason);
        void onError(String message);
    }

    public static String resolveDirectDownloadUrl(String rawUrl) {
        String clean = IPDialRemoteConfigManager.sanitizeHttpUrl(rawUrl);
        if (clean.isEmpty()) return "";
        Matcher m = DRIVE_ID_PATH_PATTERN.matcher(clean);
        if (m.find()) {
            String fileId = m.group(1);
            if (fileId != null && !fileId.isEmpty()) {
                return "https://drive.usercontent.google.com/download?id=" + fileId + "&export=download&confirm=t";
            }
        }
        if (clean.contains("drive.google.com/uc") && !clean.contains("confirm=")) {
            return clean + (clean.contains("?") ? "&" : "?") + "export=download&confirm=t";
        }
        return clean;
    }

    public static void downloadApkAsync(
            final Context context,
            final String rawUrl,
            final UpdateCallback callback
    ) {
        if (context == null) {
            if (callback != null) callback.onError("Invalid context");
            return;
        }
        final String originalUrl = IPDialRemoteConfigManager.sanitizeHttpUrl(rawUrl);
        if (originalUrl.isEmpty()) {
            if (callback != null) callback.onError("Download link is not configured");
            return;
        }
        final Context appCtx = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                File updatesDir = new File(appCtx.getCacheDir(), "updates");
                if (!updatesDir.exists() && !updatesDir.mkdirs()) {
                    if (callback != null) callback.onError("Unable to prepare download cache");
                    return;
                }
                File targetApk = new File(updatesDir, "SalamCaller_update.apk");
                File partFile = new File(updatesDir, "SalamCaller_update.apk.part");
                if (partFile.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    partFile.delete();
                }

                if (callback != null) {
                    callback.onProgress(-1f, "Connecting to update server...");
                }

                try {
                    String activeUrl = resolveDirectDownloadUrl(originalUrl);
                    downloadWithOptionalHtmlRedirect(activeUrl, originalUrl, partFile, targetApk, callback, 0);
                } catch (Exception e) {
                    Log.w(TAG, "APK download failed: " + e.getMessage());
                    if (partFile.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        partFile.delete();
                    }
                    if (callback != null) {
                        callback.onError(e.getMessage() == null ? "Download failed" : e.getMessage());
                    }
                }
            }
        }, "SC-APK-UPDATER").start();
    }

    private static void downloadWithOptionalHtmlRedirect(
            String url,
            String originalUrl,
            File partFile,
            File targetApk,
            UpdateCallback callback,
            int depth
    ) throws Exception {
        Request req = new Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", "SalamCaller-Updater/4.0 Android")
                .header("Cache-Control", "no-cache")
                .build();

        try (Response resp = DOWNLOAD_CLIENT.newCall(req).execute()) {
            if (!resp.isSuccessful()) {
                if (callback != null) {
                    callback.onError("Download failed (HTTP " + resp.code() + ")");
                }
                return;
            }
            ResponseBody body = resp.body();
            if (body == null) {
                if (callback != null) callback.onError("Empty response from server");
                return;
            }
            String contentType = resp.header("Content-Type", "");
            String lowerCt = contentType == null ? "" : contentType.toLowerCase(Locale.US);
            if (lowerCt.contains("text/html") && depth < 2) {
                String html = body.string();
                String resolvedNext = extractDirectUrlFromHtml(url, html);
                if (!resolvedNext.isEmpty() && !resolvedNext.equals(url)) {
                    if (callback != null) {
                        callback.onProgress(-1f, "Resolving direct APK stream...");
                    }
                    downloadWithOptionalHtmlRedirect(resolvedNext, originalUrl, partFile, targetApk, callback, depth + 1);
                    return;
                }
                if (callback != null) {
                    callback.onError("Direct APK file not found at update link. Set a direct .apk URL in Admin Panel.");
                }
                return;
            }
            if (lowerCt.contains("text/html")) {
                if (callback != null) {
                    callback.onError("Server returned a web page instead of an APK file.");
                }
                return;
            }

            long totalBytes = body.contentLength();
            long downloaded = 0L;
            byte[] headerProbe = new byte[4];
            int headerRead = 0;

            try (InputStream in = body.byteStream();
                 FileOutputStream out = new FileOutputStream(partFile)) {
                byte[] buffer = new byte[16384];
                int read;
                long lastNotify = 0L;
                while ((read = in.read(buffer)) != -1) {
                    if (headerRead < 4) {
                        int copy = Math.min(read, 4 - headerRead);
                        System.arraycopy(buffer, 0, headerProbe, headerRead, copy);
                        headerRead += copy;
                    }
                    out.write(buffer, 0, read);
                    downloaded += read;

                    long now = System.currentTimeMillis();
                    if (callback != null && (now - lastNotify >= 120L || (totalBytes > 0 && downloaded >= totalBytes))) {
                        lastNotify = now;
                        if (totalBytes > 0L) {
                            float pct = Math.min(1f, Math.max(0f, (float) downloaded / (float) totalBytes));
                            double mbDone = downloaded / (1024.0 * 1024.0);
                            double mbTotal = totalBytes / (1024.0 * 1024.0);
                            callback.onProgress(pct, String.format(Locale.US, "Downloading %d%% (%.1f/%.1f MB)", (int) (pct * 100f), mbDone, mbTotal));
                        } else {
                            double mbDone = downloaded / (1024.0 * 1024.0);
                            callback.onProgress(-1f, String.format(Locale.US, "Downloading update (%.1f MB)...", mbDone));
                        }
                    }
                }
                out.flush();
            }

            // Verify APK ZIP magic bytes ('P','K', 0x03, 0x04) and minimum sensible size
            boolean isZipApk = headerRead >= 2 && headerProbe[0] == 0x50 && headerProbe[1] == 0x4B;
            if (!isZipApk || downloaded < 50_000L) {
                //noinspection ResultOfMethodCallIgnored
                partFile.delete();
                if (callback != null) {
                    callback.onError("Downloaded file is not a valid Android APK package.");
                }
                return;
            }

            if (targetApk.exists()) {
                //noinspection ResultOfMethodCallIgnored
                targetApk.delete();
            }
            if (!partFile.renameTo(targetApk)) {
                if (callback != null) callback.onError("Could not save APK file");
                return;
            }

            if (callback != null) {
                callback.onProgress(1f, "Installing update inside app...");
                callback.onReadyToInstall(targetApk);
            }
        }
    }

    private static String extractDirectUrlFromHtml(String currentUrl, String html) {
        if (html == null || html.isEmpty()) return "";
        Matcher driveId = DRIVE_ID_PATH_PATTERN.matcher(currentUrl);
        if (driveId.find()) {
            String id = driveId.group(1);
            Matcher cm = DRIVE_CONFIRM_PATTERN.matcher(html);
            Matcher um = DRIVE_UUID_PATTERN.matcher(html);
            String confirm = cm.find() ? cm.group(1) : "t";
            String uuid = um.find() ? um.group(1) : "";
            String built = "https://drive.usercontent.google.com/download?id=" + id + "&export=download&confirm=" + confirm;
            if (uuid != null && !uuid.isEmpty()) built += "&uuid=" + uuid;
            return built;
        }
        Matcher hrefM = HTML_APK_HREF_PATTERN.matcher(html);
        if (hrefM.find()) {
            String found = hrefM.group(1);
            if (found != null) {
                if (found.startsWith("http://") || found.startsWith("https://")) {
                    return found;
                }
                try {
                    java.net.URI base = new java.net.URI(currentUrl);
                    return base.resolve(found).toString();
                } catch (Exception ignored) {}
            }
        }
        return "";
    }

    /**
     * Installs downloaded APK directly inside the app via Android PackageInstaller session API
     * (in-place overwrite install preserving existing user data without uninstalling first).
     * Falls back to FileProvider ACTION_VIEW if session creation fails.
     * Returns true if install prompt/session launched; false if unknown-app permission needs user toggle first.
     */
    public static boolean launchPackageInstaller(Context context, File apkFile) {
        return installApkInApp(context, apkFile);
    }

    public static boolean installApkInApp(Context context, File apkFile) {
        if (context == null || apkFile == null || !apkFile.exists()) return false;
        Context appCtx = context.getApplicationContext();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                if (!appCtx.getPackageManager().canRequestPackageInstalls()) {
                    Intent settingsIntent = new Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:" + appCtx.getPackageName())
                    );
                    settingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    appCtx.startActivity(settingsIntent);
                    return false;
                }
            } catch (Exception e) {
                Log.w(TAG, "Package install permission check error: " + e.getMessage());
            }
        }

        PackageInstaller.Session session = null;
        try {
            PackageInstaller installer = appCtx.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL
            );
            params.setAppPackageName(appCtx.getPackageName());
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
            }
            int sessionId = installer.createSession(params);
            session = installer.openSession(sessionId);

            long length = apkFile.length();
            try (InputStream in = new FileInputStream(apkFile);
                 OutputStream out = session.openWrite("base.apk", 0, length)) {
                byte[] buffer = new byte[16384];
                int c;
                while ((c = in.read(buffer)) != -1) {
                    out.write(buffer, 0, c);
                }
                session.fsync(out);
            }

            Intent callbackIntent = new Intent(appCtx, IPDialUpdateInstallReceiver.class);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                flags |= PendingIntent.FLAG_MUTABLE;
            }
            PendingIntent statusIntent = PendingIntent.getBroadcast(appCtx, sessionId, callbackIntent, flags);
            session.commit(statusIntent.getIntentSender());
            return true;
        } catch (Exception e) {
            Log.w(TAG, "PackageInstaller session failed, falling back to FileProvider: " + e.getMessage());
            if (session != null) {
                try { session.abandon(); } catch (Exception ignored) {}
            }
        }

        try {
            Uri apkUri = FileProvider.getUriForFile(
                    appCtx,
                    appCtx.getPackageName() + ".fileprovider",
                    apkFile
            );
            Intent installIntent = new Intent(Intent.ACTION_VIEW);
            installIntent.setDataAndType(apkUri, "application/vnd.android.package-archive");
            installIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            installIntent.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true);
            installIntent.putExtra(Intent.EXTRA_RETURN_RESULT, true);
            appCtx.startActivity(installIntent);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Fallback FileProvider install failed: " + e.getMessage());
            return false;
        }
    }

    private IPDialAppUpdater() {}
}

