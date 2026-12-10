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

    public static final class DeviceSmsItem {
        public final String id;
        public final String address;
        public final String body;
        public final long timestamp;
        public final String channel;
        public final String channelLabel;
        public final String direction;
        public final String status;
        public final boolean isUnread;

        public DeviceSmsItem(
                String id,
                String address,
                String body,
                long timestamp,
                String channel,
                String channelLabel,
                String direction,
                String status,
                boolean isUnread
        ) {
            this.id = id;
            this.address = address;
            this.body = body;
            this.timestamp = timestamp;
            this.channel = channel;
            this.channelLabel = channelLabel;
            this.direction = direction;
            this.status = status;
            this.isUnread = isUnread;
        }
    }

    public static java.util.List<DeviceSmsItem> readDeviceSmsMessages(Context context, int limit) {
        java.util.ArrayList<DeviceSmsItem> results = new java.util.ArrayList<>();
        if (context == null || !IPDialPermissions.hasReadSmsPermission(context)) {
            return results;
        }

        android.util.SparseIntArray subIdToSlot = new android.util.SparseIntArray();
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1 &&
                    IPDialPermissions.hasPermission(context, android.Manifest.permission.READ_PHONE_STATE)) {
                android.telephony.SubscriptionManager sm =
                        (android.telephony.SubscriptionManager) context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE);
                if (sm != null) {
                    java.util.List<android.telephony.SubscriptionInfo> active = sm.getActiveSubscriptionInfoList();
                    if (active != null) {
                        for (android.telephony.SubscriptionInfo info : active) {
                            subIdToSlot.put(info.getSubscriptionId(), info.getSimSlotIndex());
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}

        String customSim1 = IPDialFeatureStore.getCustomSimName(context, 0);
        String customSim2 = IPDialFeatureStore.getCustomSimName(context, 1);
        String sim1Label = (customSim1 != null && !customSim1.trim().isEmpty()) ? customSim1.trim() : "SIM 1";
        String sim2Label = (customSim2 != null && !customSim2.trim().isEmpty()) ? customSim2.trim() : "SIM 2";
        int sim1SubId = IPDialCore.getSubscriptionIdForSlot(context, 0);
        int sim2SubId = IPDialCore.getSubscriptionIdForSlot(context, 1);

        android.database.Cursor cursor = null;
        try {
            Uri smsUri = Uri.parse("content://sms");
            String[] projection = new String[] { "_id", "address", "body", "date", "type", "read", "sub_id" };
            cursor = context.getContentResolver().query(smsUri, projection, null, null, "date DESC");
            if (cursor == null) {
                cursor = context.getContentResolver().query(
                        smsUri,
                        new String[] { "_id", "address", "body", "date", "type", "read" },
                        null,
                        null,
                        "date DESC"
                );
            }
            if (cursor != null) {
                int idxId = cursor.getColumnIndex("_id");
                int idxAddr = cursor.getColumnIndex("address");
                int idxBody = cursor.getColumnIndex("body");
                int idxDate = cursor.getColumnIndex("date");
                int idxType = cursor.getColumnIndex("type");
                int idxRead = cursor.getColumnIndex("read");
                int idxSubId = cursor.getColumnIndex("sub_id");

                int count = 0;
                int safeLimit = limit > 0 ? limit : 300;
                while (cursor.moveToNext() && count < safeLimit) {
                    long rowId = idxId >= 0 ? cursor.getLong(idxId) : count;
                    String addr = idxAddr >= 0 ? cursor.getString(idxAddr) : "";
                    String body = idxBody >= 0 ? cursor.getString(idxBody) : "";
                    long ts = idxDate >= 0 ? cursor.getLong(idxDate) : 0L;
                    int type = idxType >= 0 ? cursor.getInt(idxType) : 1;
                    int readFlag = idxRead >= 0 ? cursor.getInt(idxRead) : 1;
                    int subId = idxSubId >= 0 ? cursor.getInt(idxSubId) : -1;

                    if (addr == null || addr.trim().isEmpty()) continue;
                    if (body == null) body = "";
                    if (type == 3) continue; // skip unsent drafts

                    int slotIndex = 0;
                    if (subId > 0) {
                        int mapped = subIdToSlot.get(subId, -1);
                        if (mapped == 1 || (mapped < 0 && subId == sim2SubId && sim2SubId > 0)) {
                            slotIndex = 1;
                        } else if (mapped == 0 || (subId == sim1SubId && sim1SubId > 0)) {
                            slotIndex = 0;
                        }
                    }
                    String channel = slotIndex == 1 ? IPDialFeatureStore.CHANNEL_SIM2 : IPDialFeatureStore.CHANNEL_SIM1;
                    String channelLabel = slotIndex == 1 ? sim2Label : sim1Label;

                    boolean isIncoming = (type == 1);
                    String direction = isIncoming ? "Incoming" : "Outgoing";
                    String status;
                    switch (type) {
                        case 1:
                            status = readFlag == 0 ? "Unread" : "Received";
                            break;
                        case 2:
                            status = "Sent";
                            break;
                        case 5:
                            status = "Failed";
                            break;
                        case 4:
                        case 6:
                            status = "Sending";
                            break;
                        default:
                            status = "Sent";
                            break;
                    }

                    results.add(new DeviceSmsItem(
                            "sms_" + rowId,
                            addr.trim(),
                            body,
                            ts > 0L ? ts : System.currentTimeMillis(),
                            channel,
                            channelLabel,
                            direction,
                            status,
                            isIncoming && readFlag == 0
                    ));
                    count++;
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (cursor != null) {
                try { cursor.close(); } catch (Throwable ignored) {}
            }
        }
        return results;
    }

    private IPDialSmsManager() {}
}
