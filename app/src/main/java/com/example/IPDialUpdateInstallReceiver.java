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

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);

        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirmIntent = getParcelableIntentCompat(intent);
            if (confirmIntent != null) {
                confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    context.startActivity(confirmIntent);
                    emitStatus(context, "pending_user_action", "Tap Install to overwrite & update in-place.");
                    return;
                } catch (Exception e) {
                    Log.w(TAG, "Failed to start confirmIntent", e);
                }
            }
            emitStatus(context, "error", "Please confirm package installation in prompt.");
        } else if (status == PackageInstaller.STATUS_SUCCESS) {
            emitStatus(context, "success", "Update installed successfully!");
        } else if (status == PackageInstaller.STATUS_FAILURE_CONFLICT) {
            emitStatus(
                    context,
                    "conflict",
                    "Signature conflict with installed app. Install failed: " + (msg == null ? "" : msg)
            );
        } else if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
            emitStatus(context, "aborted", "Update installation cancelled.");
        } else {
            String errText = (msg == null || msg.trim().isEmpty())
                    ? ("Install failed (code " + status + ")")
                    : msg.trim();
            emitStatus(context, "error", errText);
        }
    }

    @SuppressWarnings("deprecation")
    private static Intent getParcelableIntentCompat(Intent intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
        }
        return intent.getParcelableExtra(Intent.EXTRA_INTENT);
    }

    private static void emitStatus(Context context, String state, String message) {
        try {
            Intent b = new Intent(ACTION_APK_INSTALL_STATUS);
            b.setPackage(context.getPackageName());
            b.putExtra("status", state);
            b.putExtra("message", message);
            context.sendBroadcast(b);
        } catch (Exception ignored) {}
    }
}
