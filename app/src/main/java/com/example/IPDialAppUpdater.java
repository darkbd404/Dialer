package com.example;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class IPDialAppUpdater {

    private static final String TAG = "SALAM_APP_UPDATER";

    private static final OkHttpClient DOWNLOAD_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .build();

    public interface UpdateCallback {
        void onProgress(float progress, String statusText);
        void onReadyToInstall(File apkFile);
        void onFallbackToBrowser(String url, String reason);
        void onError(String message);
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
        final String url = IPDialRemoteConfigManager.sanitizeHttpUrl(rawUrl);
        if (url.isEmpty()) {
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
                    Request req = new Request.Builder()
                            .url(url)
                            .get()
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
                        if (contentType != null && contentType.toLowerCase().contains("text/html")) {
                            if (callback != null) {
                                callback.onFallbackToBrowser(url, "Opening download page in browser...");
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
                                if (callback != null && (now - lastNotify >= 150L || (totalBytes > 0 && downloaded >= totalBytes))) {
                                    lastNotify = now;
                                    if (totalBytes > 0L) {
                                        float pct = Math.min(1f, Math.max(0f, (float) downloaded / (float) totalBytes));
                                        int mbDone = Math.max(1, (int) (downloaded / (1024L * 1024L)));
                                        int mbTotal = Math.max(1, (int) (totalBytes / (1024L * 1024L)));
                                        callback.onProgress(pct, String.format("Downloading %d%% (%d/%d MB)", (int) (pct * 100f), mbDone, mbTotal));
                                    } else {
                                        long kb = downloaded / 1024L;
                                        callback.onProgress(-1f, "Downloading update (" + kb + " KB)...");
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
                                callback.onFallbackToBrowser(url, "Redirecting to download link...");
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
                            callback.onProgress(1f, "Opening installer...");
                            callback.onReadyToInstall(targetApk);
                        }
                    }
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

    /**
     * Launches Android's system package installer for a downloaded APK.
     * Returns true if the installer activity started; false if unknown-app permission needs user toggle first.
     */
    public static boolean launchPackageInstaller(Context context, File apkFile) {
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
    }

    private IPDialAppUpdater() {}
}
