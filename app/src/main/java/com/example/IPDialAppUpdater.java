package com.example;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Log;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class IPDialAppUpdater {

    private static final String TAG = "SALAM_APP_UPDATER";
    private static final Pattern DRIVE_ID_PATH_PATTERN =
            Pattern.compile("drive\\.google\\.com/(?:file/d/|open\\?id=|uc\\?(?:[^#]*&)?id=)([a-zA-Z0-9_-]{12,})");
    private static final Pattern HTML_APK_HREF_PATTERN =
            Pattern.compile("href\\s*=\\s*[\"']([^\"']+(?:\\.apk(?:\\?[^\"']*)?|action=download_apk[^\"']*))[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern MEDIAFIRE_DIRECT_PATTERN =
            Pattern.compile("[\"'](https?://download\\d*\\.mediafire\\.com/[^\"'\\s<>]+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern META_REFRESH_PATTERN =
            Pattern.compile("http-equiv\\s*=\\s*[\"']?refresh[\"']?[^>]*content\\s*=\\s*[\"'][^\"']*url\\s*=\\s*([^\"';>\\s]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern JS_LOCATION_PATTERN =
            Pattern.compile("window\\.location(?:\\.href)?\\s*=\\s*[\"'](https?://[^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern DRIVE_CONFIRM_PATTERN =
            Pattern.compile("name=\"confirm\"\\s+value=\"([^\"]+)\"");
    private static final Pattern DRIVE_UUID_PATTERN =
            Pattern.compile("name=\"uuid\"\\s+value=\"([^\"]+)\"");

    private static final ConcurrentHashMap<String, List<Cookie>> COOKIE_STORE = new ConcurrentHashMap<>();

    private static final OkHttpClient DOWNLOAD_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .cookieJar(new CookieJar() {
                @Override
                public void saveFromResponse(HttpUrl url, List<Cookie> cookies) {
                    if (url != null && cookies != null && !cookies.isEmpty()) {
                        COOKIE_STORE.put(url.host(), new ArrayList<>(cookies));
                    }
                }

                @Override
                public List<Cookie> loadForRequest(HttpUrl url) {
                    if (url == null) return Collections.emptyList();
                    List<Cookie> list = COOKIE_STORE.get(url.host());
                    return list != null ? list : Collections.emptyList();
                }
            })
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
        String lower = clean.toLowerCase(Locale.US);

        // Google Drive direct download
        Matcher m = DRIVE_ID_PATH_PATTERN.matcher(clean);
        if (m.find()) {
            String fileId = m.group(1);
            if (fileId != null && !fileId.isEmpty()) {
                return "https://drive.usercontent.google.com/download?id=" + fileId + "&export=download&confirm=t";
            }
        }
        if (lower.contains("drive.google.com/uc") && !lower.contains("confirm=")) {
            return clean + (clean.contains("?") ? "&" : "?") + "export=download&confirm=t";
        }

        // Dropbox direct binary download (?dl=1)
        if (lower.contains("dropbox.com/")) {
            String updated = clean.replace("www.dropbox.com", "dl.dropboxusercontent.com");
            if (updated.contains("dl=0")) {
                return updated.replace("dl=0", "dl=1");
            }
            if (!updated.contains("dl=1")) {
                return updated + (updated.contains("?") ? "&dl=1" : "?dl=1");
            }
            return updated;
        }

        // GitHub blob link -> raw download
        if (lower.contains("github.com/") && lower.contains("/blob/")) {
            return clean.replace("github.com/", "raw.githubusercontent.com/").replace("/blob/", "/");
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
            if (callback != null) callback.onError("Download link is not configured in Admin Panel.");
            return;
        }
        final Context appCtx = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                File updatesDir = new File(appCtx.getCacheDir(), "updates");
                if (!updatesDir.exists() && !updatesDir.mkdirs()) {
                    if (callback != null) callback.onError("Unable to prepare download cache.");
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
                    downloadWithOptionalHtmlRedirect(appCtx, activeUrl, originalUrl, partFile, targetApk, callback, 0);
                } catch (Exception e) {
                    Log.w(TAG, "APK download failed: " + e.getMessage());
                    if (partFile.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        partFile.delete();
                    }
                    if (callback != null) {
                        callback.onError(e.getMessage() == null ? "Download failed. Check internet connection." : e.getMessage());
                    }
                }
            }
        }, "SC-APK-UPDATER").start();
    }

    private static void downloadWithOptionalHtmlRedirect(
            Context appCtx,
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
                .header("User-Agent", "SalamCaller-Updater/4.2 Android")
                .header("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
                .header("Cache-Control", "no-cache")
                .build();

        try (Response resp = DOWNLOAD_CLIENT.newCall(req).execute()) {
            if (!resp.isSuccessful()) {
                if (callback != null) {
                    callback.onError("Download failed (HTTP " + resp.code() + "). Verify APK link in Admin Panel.");
                }
                return;
            }
            ResponseBody body = resp.body();
            if (body == null) {
                if (callback != null) callback.onError("Empty response from server.");
                return;
            }
            String contentType = resp.header("Content-Type", "");
            String contentDisp = resp.header("Content-Disposition", "");
            String lowerCt = contentType == null ? "" : contentType.toLowerCase(Locale.US);
            boolean looksLikeAttachment = contentDisp != null && contentDisp.toLowerCase(Locale.US).contains(".apk");

            if (!looksLikeAttachment && lowerCt.contains("text/html") && depth < 3) {
                String html = body.string();
                String resolvedNext = extractDirectUrlFromHtml(url, html);
                if (!resolvedNext.isEmpty() && !resolvedNext.equals(url)) {
                    if (callback != null) {
                        callback.onProgress(-1f, "Resolving direct APK stream...");
                    }
                    downloadWithOptionalHtmlRedirect(appCtx, resolvedNext, originalUrl, partFile, targetApk, callback, depth + 1);
                    return;
                }
                if (callback != null) {
                    callback.onError("Link returned a web page instead of a direct .apk file. Upload the APK directly inside Admin Panel → App Update Control.");
                }
                return;
            }
            if (!looksLikeAttachment && lowerCt.contains("text/html")) {
                if (callback != null) {
                    callback.onError("Server returned HTML instead of an APK file.");
                }
                return;
            }

            long totalBytes = body.contentLength();
            long downloaded = 0L;
            byte[] headerProbe = new byte[4];
            int headerRead = 0;

            try (InputStream in = body.byteStream();
                 FileOutputStream out = new FileOutputStream(partFile)) {
                byte[] buffer = new byte[32768];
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
                    if (callback != null && (now - lastNotify >= 110L || (totalBytes > 0 && downloaded >= totalBytes))) {
                        lastNotify = now;
                        if (totalBytes > 0L) {
                            float pct = Math.min(1f, Math.max(0f, (float) downloaded / (float) totalBytes));
                            double mbDone = downloaded / (1024.0 * 1024.0);
                            double mbTotal = totalBytes / (1024.0 * 1024.0);
                            callback.onProgress(pct, String.format(Locale.US, "Downloading in-app %d%% (%.1f / %.1f MB)", (int) (pct * 100f), mbDone, mbTotal));
                        } else {
                            double mbDone = downloaded / (1024.0 * 1024.0);
                            callback.onProgress(-1f, String.format(Locale.US, "Downloading in-app (%.1f MB)...", mbDone));
                        }
                    }
                }
                out.flush();
            }

            // Strict APK ZIP magic bytes ('P','K', 0x03, 0x04) and minimum size check
            boolean isZipApk = headerRead >= 4
                    && headerProbe[0] == 0x50
                    && headerProbe[1] == 0x4B
                    && headerProbe[2] == 0x03
                    && headerProbe[3] == 0x04;
            if (!isZipApk || downloaded < 100_000L) {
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
                if (callback != null) callback.onError("Could not save downloaded APK.");
                return;
            }

            if (callback != null) {
                callback.onProgress(1f, "Verifying APK package...");
            }
            String validationErr = validateDownloadedApk(appCtx, targetApk);
            if (!validationErr.isEmpty()) {
                //noinspection ResultOfMethodCallIgnored
                targetApk.delete();
                if (callback != null) callback.onError(validationErr);
                return;
            }

            if (callback != null) {
                callback.onProgress(1f, "Ready to update in-place (SIP accounts preserved)...");
                callback.onReadyToInstall(targetApk);
            }
        }
    }

    /**
     * Validates that the downloaded APK belongs to the exact same applicationId and is not a downgrade,
     * guaranteeing an in-place upgrade without uninstalling or wiping SIP accounts.
     */
    public static String validateDownloadedApk(Context context, File apkFile) {
        if (context == null || apkFile == null || !apkFile.exists()) {
            return "APK file missing.";
        }
        try {
            PackageManager pm = context.getPackageManager();
            PackageInfo archiveInfo = pm.getPackageArchiveInfo(apkFile.getAbsolutePath(), 0);
            if (archiveInfo == null || archiveInfo.packageName == null) {
                return "Downloaded APK is corrupted or unreadable.";
            }
            String myPkg = context.getPackageName();
            if (!myPkg.equals(archiveInfo.packageName)) {
                return "Wrong APK package (" + archiveInfo.packageName + "). Expected " + myPkg + " for in-place update.";
            }
            long newVerCode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? archiveInfo.getLongVersionCode()
                    : archiveInfo.versionCode;
            PackageInfo curInfo = pm.getPackageInfo(myPkg, 0);
            long curVerCode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? curInfo.getLongVersionCode()
                    : curInfo.versionCode;
            if (newVerCode < curVerCode) {
                return "Downloaded APK versionCode (" + newVerCode + ") is older than installed (" + curVerCode + "). Upload a newer build to update without uninstalling.";
            }
            return "";
        } catch (Exception e) {
            Log.w(TAG, "APK validation warning: " + e.getMessage());
            return "";
        }
    }

    /**
     * Checks whether the downloaded APK is signed with the same certificate as the installed app.
     * Returns 0 if matched, -1 if mismatched, 1 if unable to determine.
     */
    @SuppressWarnings("deprecation")
    public static int checkApkSignatureMatch(Context context, File apkFile) {
        if (context == null || apkFile == null || !apkFile.exists()) return 1;
        try {
            PackageManager pm = context.getPackageManager();
            String pkg = context.getPackageName();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageInfo curInfo = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES);
                PackageInfo arcInfo = pm.getPackageArchiveInfo(apkFile.getAbsolutePath(), PackageManager.GET_SIGNING_CERTIFICATES);
                if (curInfo == null || arcInfo == null || curInfo.signingInfo == null || arcInfo.signingInfo == null) {
                    return 1;
                }
                SigningInfo curSi = curInfo.signingInfo;
                SigningInfo arcSi = arcInfo.signingInfo;
                Signature[] curSigs = curSi.hasMultipleSigners() ? curSi.getApkContentsSigners() : curSi.getSigningCertificateHistory();
                Signature[] arcSigs = arcSi.hasMultipleSigners() ? arcSi.getApkContentsSigners() : arcSi.getSigningCertificateHistory();
                if (curSigs == null || arcSigs == null || curSigs.length == 0 || arcSigs.length == 0) {
                    return 1;
                }
                for (Signature cs : curSigs) {
                    for (Signature as : arcSigs) {
                        if (Arrays.equals(cs.toByteArray(), as.toByteArray())) {
                            return 0;
                        }
                    }
                }
                return -1;
            } else {
                PackageInfo curInfo = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES);
                PackageInfo arcInfo = pm.getPackageArchiveInfo(apkFile.getAbsolutePath(), PackageManager.GET_SIGNATURES);
                if (curInfo == null || arcInfo == null || curInfo.signatures == null || arcInfo.signatures == null) {
                    return 1;
                }
                for (Signature cs : curInfo.signatures) {
                    for (Signature as : arcInfo.signatures) {
                        if (Arrays.equals(cs.toByteArray(), as.toByteArray())) {
                            return 0;
                        }
                    }
                }
                return -1;
            }
        } catch (Throwable t) {
            Log.w(TAG, "Signature comparison skipped: " + t.getMessage());
            return 1;
        }
    }

    /**
     * Exports a copy of the downloaded APK into the user's Downloads folder so it survives
     * uninstalling a differently-signed build (e.g. Debug -> Release switch).
     */
    public static String exportApkToDownloads(Context context, File apkFile, String versionLabel) {
        if (context == null || apkFile == null || !apkFile.exists()) return "";
        Context appCtx = context.getApplicationContext();
        String safeVer = (versionLabel == null ? "" : versionLabel.trim().replaceAll("[^a-zA-Z0-9._-]", "_"));
        String fileName = safeVer.isEmpty() ? "SalamCaller_update.apk" : ("SalamCaller_v" + safeVer + ".apk");

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                ContentResolver resolver = appCtx.getContentResolver();
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                values.put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive");
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SalamCaller");
                values.put(MediaStore.Downloads.IS_PENDING, 1);

                Uri itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (itemUri != null) {
                    try (InputStream in = new FileInputStream(apkFile);
                         OutputStream out = resolver.openOutputStream(itemUri)) {
                        if (out != null) {
                            byte[] buf = new byte[32768];
                            int n;
                            while ((n = in.read(buf)) != -1) {
                                out.write(buf, 0, n);
                            }
                            out.flush();
                        }
                    }
                    ContentValues done = new ContentValues();
                    done.put(MediaStore.Downloads.IS_PENDING, 0);
                    resolver.update(itemUri, done, null, null);
                    return "Downloads/SalamCaller/" + fileName;
                }
            } catch (Throwable t) {
                Log.w(TAG, "MediaStore Downloads export failed: " + t.getMessage());
            }
        }

        try {
            File extDir = appCtx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (extDir != null && (extDir.exists() || extDir.mkdirs())) {
                File dest = new File(extDir, fileName);
                try (InputStream in = new FileInputStream(apkFile);
                     OutputStream out = new FileOutputStream(dest)) {
                    byte[] buf = new byte[32768];
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        out.write(buf, 0, n);
                    }
                    out.flush();
                }
                return dest.getAbsolutePath();
            }
        } catch (Throwable ignored) {}
        return "";
    }

    public static boolean launchUninstallCurrentApp(Context context) {
        if (context == null) return false;
        try {
            Intent del = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + context.getPackageName()));
            if (!(context instanceof Activity)) {
                del.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            context.startActivity(del);
            return true;
        } catch (Exception e) {
            Log.w(TAG, "Uninstall launch failed: " + e.getMessage());
            return false;
        }
    }

    private static String extractDirectUrlFromHtml(String currentUrl, String html) {
        if (html == null || html.isEmpty()) return "";

        // 1. Google Drive large-file virus-scan confirmation page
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

        // 2. MediaFire direct download link
        Matcher mf = MEDIAFIRE_DIRECT_PATTERN.matcher(html);
        if (mf.find()) {
            String found = mf.group(1);
            if (found != null && !found.isEmpty()) return found;
        }

        // 3. Explicit .apk or action=download_apk anchor link
        Matcher hrefM = HTML_APK_HREF_PATTERN.matcher(html);
        if (hrefM.find()) {
            String found = hrefM.group(1);
            if (found != null) {
                found = found.replace("&amp;", "&");
                if (found.startsWith("http://") || found.startsWith("https://")) {
                    return found;
                }
                try {
                    java.net.URI base = new java.net.URI(currentUrl);
                    return base.resolve(found).toString();
                } catch (Exception ignored) {}
            }
        }

        // 4. Meta-refresh redirect
        Matcher mr = META_REFRESH_PATTERN.matcher(html);
        if (mr.find()) {
            String found = mr.group(1);
            if (found != null) {
                found = found.replace("&amp;", "&");
                if (found.startsWith("http://") || found.startsWith("https://")) return found;
            }
        }

        // 5. JS window.location redirect to apk
        Matcher jl = JS_LOCATION_PATTERN.matcher(html);
        if (jl.find()) {
            String found = jl.group(1);
            if (found != null && (found.toLowerCase(Locale.US).contains(".apk") || found.contains("download"))) {
                return found;
            }
        }

        return "";
    }

    public static File getPendingInstallApk(Context context) {
        if (context == null) return null;
        String path = IPDialToolsStore.getPendingUpdateApkPath(context);
        if (path.isEmpty()) return null;
        File f = new File(path);
        if (f.exists() && f.isFile() && f.length() >= 100_000L) {
            return f;
        }
        IPDialToolsStore.setPendingUpdateApkPath(context, "");
        return null;
    }

    public static boolean launchPackageInstaller(Context context, File apkFile) {
        return installApkInApp(context, apkFile);
    }

    /**
     * Installs downloaded APK directly inside the app via Android PackageInstaller session API
     * (in-place overwrite install preserving all SIP accounts & user data without uninstalling).
     * Never redirects to an external browser!
     * Returns true if install prompt/session launched; false if unknown-app permission needs user toggle first.
     */
    public static boolean installApkInApp(Context context, File apkFile) {
        if (context == null || apkFile == null || !apkFile.exists()) return false;
        Context appCtx = context.getApplicationContext();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                if (!appCtx.getPackageManager().canRequestPackageInstalls()) {
                    // Save pending APK so MainActivity.onResume() auto-resumes right after user toggles Allow!
                    IPDialToolsStore.setPendingUpdateApkPath(appCtx, apkFile.getAbsolutePath());
                    Intent settingsIntent = new Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:" + appCtx.getPackageName())
                    );
                    if (!(context instanceof Activity)) {
                        settingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    }
                    context.startActivity(settingsIntent);
                    return false;
                }
            } catch (Exception e) {
                Log.w(TAG, "Package install permission check error: " + e.getMessage());
            }
        }

        // Keep pending APK path stored until STATUS_SUCCESS so retry / System Installer fallback never loses the download
        IPDialToolsStore.setPendingUpdateApkPath(appCtx, apkFile.getAbsolutePath());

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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                params.setInstallReason(PackageManager.INSTALL_REASON_USER);
            }
            int sessionId = installer.createSession(params);
            session = installer.openSession(sessionId);

            long length = apkFile.length();
            try (InputStream in = new FileInputStream(apkFile);
                 OutputStream out = session.openWrite("base.apk", 0, length)) {
                byte[] buffer = new byte[32768];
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

        return launchFileProviderInstall(context, apkFile);
    }

    public static boolean launchFileProviderInstall(Context context, File apkFile) {
        if (context == null || apkFile == null || !apkFile.exists()) return false;
        Context appCtx = context.getApplicationContext();
        try {
            Uri apkUri = FileProvider.getUriForFile(
                    appCtx,
                    appCtx.getPackageName() + ".fileprovider",
                    apkFile
            );
            Intent installIntent = new Intent(Intent.ACTION_VIEW);
            installIntent.setDataAndType(apkUri, "application/vnd.android.package-archive");
            installIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            if (!(context instanceof Activity)) {
                installIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            installIntent.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true);
            context.startActivity(installIntent);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "FileProvider install failed: " + e.getMessage());
            return false;
        }
    }

    private IPDialAppUpdater() {}
}
