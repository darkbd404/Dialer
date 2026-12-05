package com.example;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.util.Log;

public class IPDialUpdateInstallReceiver extends BroadcastReceiver {

    private static final String TAG = "SALAM_UPD_RECEIVER";
    public static final String ACTION_APK_INSTALL_STATUS = "com.example.ACTION_APK_INSTALL_STATUS";
    public static final String EXTRA_CONFIRM_INTENT = "extra_confirm_intent";

    /** Set by MainActivity in onResume/onPause so confirmation intents launch from the foreground Activity (bypasses Android 10-15 BAL block). */
    public static volatile boolean isForegroundActivityActive = false;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);

        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirmIntent = getParcelableIntentCompat(intent);
            if (confirmIntent != null) {
                if (isForegroundActivityActive) {
                    emitStatus(
                            context,
                            "pending_user_action",
                            "Tap Update/Install in the prompt — your SIP accounts stay logged in.",
                            confirmIntent
                    );
                    return;
                }
                confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    context.startActivity(confirmIntent);
                    emitStatus(context, "pending_user_action", "Tap Update/Install in the prompt — your SIP accounts stay logged in.", null);
                    return;
                } catch (Exception e) {
                    Log.w(TAG, "Background confirmIntent launch blocked, forwarding to activity", e);
                    emitStatus(context, "pending_user_action", "Tap Install to complete in-app update.", confirmIntent);
                    return;
                }
            }
            emitStatus(context, "error", "Please confirm package installation in prompt.", null);
        } else if (status == PackageInstaller.STATUS_SUCCESS) {
            IPDialToolsStore.setPendingUpdateApkPath(context, "");
            emitStatus(context, "success", "Update installed in-place! Your SIP accounts are preserved.", null);
        } else if (status == PackageInstaller.STATUS_FAILURE_CONFLICT) {
            IPDialToolsStore.setPendingUpdateApkPath(context, "");
            emitStatus(
                    context,
                    "conflict",
                    "Signature mismatch with installed APK. To update without uninstalling, the new APK must be signed with the same keystore key and have a higher versionCode."
            , null);
        } else if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
            emitStatus(context, "aborted", "Update installation cancelled.", null);
        } else if (status == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE) {
            IPDialToolsStore.setPendingUpdateApkPath(context, "");
            emitStatus(context, "error", "APK is incompatible with this Android device or older version.", null);
        } else {
            String errText = (msg == null || msg.trim().isEmpty())
                    ? ("Install failed (code " + status + ")")
                    : msg.trim();
            emitStatus(context, "error", errText, null);
        }
    }

    @SuppressWarnings("deprecation")
    private static Intent getParcelableIntentCompat(Intent intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
        }
        return intent.getParcelableExtra(Intent.EXTRA_INTENT);
    }

    private static void emitStatus(Context context, String state, String message, Intent confirmIntent) {
        try {
            Intent b = new Intent(ACTION_APK_INSTALL_STATUS);
            b.setPackage(context.getPackageName());
            b.putExtra("status", state);
            b.putExtra("message", message);
            if (confirmIntent != null) {
                b.putExtra(EXTRA_CONFIRM_INTENT, confirmIntent);
            }
            context.sendBroadcast(b);
        } catch (Exception ignored) {}
    }
}
