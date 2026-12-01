package com.example;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import android.telephony.SmsManager;
import java.util.ArrayList;

public final class IPDialSmsManager {

    public interface Callback {
        void onResult(boolean success, String statusMessage);
    }

    public static void sendSimSms(
            final Context context,
            final String number,
            final String message,
            final int slotIndex,
            final Callback callback
    ) {
        if (context == null || number == null || number.trim().isEmpty() || message == null || message.trim().isEmpty()) {
            if (callback != null) callback.onResult(false, "Enter number and message");
            return;
        }

        if (!IPDialPermissions.hasSmsPermission(context)) {
            openSmsComposerFallback(context, number, message);
            if (callback != null) callback.onResult(false, "SMS permission needed — opened SMS app");
            return;
        }

        try {
            final Context appCtx = context.getApplicationContext();
            int subId = IPDialCore.getSubscriptionIdForSlot(appCtx, slotIndex);
            SmsManager smsManager = resolveSmsManager(appCtx, subId);

            final String action = "com.example.SMS_SENT_" + System.currentTimeMillis();
            int piFlags = PendingIntent.FLAG_ONE_SHOT |
                    (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);

            BroadcastReceiver sentReceiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context c, Intent intent) {
                    try { appCtx.unregisterReceiver(this); } catch (Exception ignored) {}
                    if (getResultCode() == Activity.RESULT_OK) {
                        if (callback != null) callback.onResult(true, "Sent");
                    } else {
                        String reason = "Failed (" + getResultCode() + ")";
                        if (callback != null) callback.onResult(false, reason);
                    }
                }
            };

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appCtx.registerReceiver(sentReceiver, new IntentFilter(action), Context.RECEIVER_NOT_EXPORTED);
            } else {
                appCtx.registerReceiver(sentReceiver, new IntentFilter(action));
            }

            PendingIntent sentPi = PendingIntent.getBroadcast(appCtx, 0, new Intent(action), piFlags);
            ArrayList<String> parts = smsManager.divideMessage(message);
            if (parts.size() > 1) {
                ArrayList<PendingIntent> sentIntents = new ArrayList<>();
                for (int i = 0; i < parts.size(); i++) {
                    sentIntents.add(i == parts.size() - 1 ? sentPi : null);
                }
                smsManager.sendMultipartTextMessage(number.trim(), null, parts, sentIntents, null);
            } else {
                smsManager.sendTextMessage(number.trim(), null, message, sentPi, null);
            }
        } catch (Exception e) {
            if (callback != null) callback.onResult(false, "SMS error: " + e.getMessage());
        }
    }

    @SuppressWarnings("deprecation")
    private static SmsManager resolveSmsManager(Context context, int subId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SmsManager base = context.getSystemService(SmsManager.class);
            if (base != null) {
                return subId > 0 ? base.createForSubscriptionId(subId) : base;
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1 && subId > 0) {
            return SmsManager.getSmsManagerForSubscriptionId(subId);
        }
        return SmsManager.getDefault();
    }

    public static void openSmsComposerFallback(Context context, String number, String body) {
        try {
            Intent intent = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number.trim())));
            intent.putExtra("sms_body", body);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception ignored) {}
    }

    private IPDialSmsManager() {}
}
