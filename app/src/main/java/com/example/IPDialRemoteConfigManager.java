package com.example;

import android.annotation.SuppressLint;
import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.telephony.TelephonyManager;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class IPDialRemoteConfigManager {

    private static final String TAG = "SALAM_REMOTE_CFG";
    public static final String MAINTENANCE_URL = "https://salam864.shop/Salam_Caller/Maintenance.php";
    public static final String UPDATE_URL = "https://salam864.shop/Salam_Caller/Update.php";
    public static final String NOTIFICATION_URL = "https://salam864.shop/Salam_Caller/Notification.php";
    public static final String API_URL = "https://salam864.shop/Salam_Caller/api.php";

    private static final MediaType JSON_MEDIA = MediaType.parse("application/json; charset=utf-8");

    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build();

    public static class MaintenanceConfig {
        public final boolean enabled;
        public final boolean blocking;
        public final String title;
        public final String message;
        public final String eta;
        public final long untilTimestamp;
        public final boolean sipEnabled;
        public final boolean simEnabled;
        public final boolean messagingEnabled;
        public final boolean forceRecord;
        public final boolean devAboutEnabled;
        public final boolean devMobileCall;
        public final boolean devIpCall1;
        public final boolean devIpCall2;
        public final boolean devMail;
        public final boolean devGmail;
        public final boolean devFacebook;
        public final boolean devMessenger;
        public final boolean devTgChannel;
        public final boolean devTgId;
        public final JSONObject featureControls;
        public final JSONArray dynamicItems;
        public final String balanceApiTemplate;
        public final String rechargeUrlTemplate;
        public final boolean sipApiEnabled;
        public final String sipApiAppKey;
        public final JSONArray soundPresets;
        public final JSONObject ringtoneControls;
        public final String imageUrl;
        public final String sipApiAccessMode;
        public final JSONArray callTariffs;
        public final boolean sipApiMaintenance;
        public final String sipApiMaintenanceMsg;
        public final boolean sipApiShowUrl;
        public final int sipApiGlobalLimit;
        public final int sipApiGlobalUsed;

        public MaintenanceConfig(boolean enabled, boolean blocking, String title, String message, String eta) {
            this(enabled, blocking, title, message, eta, 0L, true, true, true, false,
                    true, true, true, true, true, true, true, true, true, true,
                    new JSONObject(), new JSONArray(), "", "", true, "",
                    new JSONArray(), new JSONObject(), "", "private_key", new JSONArray());
        }

        public MaintenanceConfig(
                boolean enabled,
                boolean blocking,
                String title,
                String message,
                String eta,
                long untilTimestamp,
                boolean sipEnabled,
                boolean simEnabled,
                boolean messagingEnabled,
                boolean forceRecord
        ) {
            this(enabled, blocking, title, message, eta, untilTimestamp,
                    sipEnabled, simEnabled, messagingEnabled, forceRecord,
                    true, true, true, true, true, true, true, true, true, true,
                    new JSONObject(), new JSONArray(), "", "", true, "",
                    new JSONArray(), new JSONObject());
        }

        public MaintenanceConfig(
                boolean enabled,
                boolean blocking,
                String title,
                String message,
                String eta,
                long untilTimestamp,
                boolean sipEnabled,
                boolean simEnabled,
                boolean messagingEnabled,
                boolean forceRecord,
                boolean devAboutEnabled,
                boolean devMobileCall,
                boolean devIpCall1,
                boolean devIpCall2,
                boolean devMail,
                boolean devGmail,
                boolean devFacebook,
                boolean devMessenger,
                boolean devTgChannel,
                boolean devTgId
        ) {
            this(enabled, blocking, title, message, eta, untilTimestamp,
                    sipEnabled, simEnabled, messagingEnabled, forceRecord,
                    devAboutEnabled, devMobileCall, devIpCall1, devIpCall2,
                    devMail, devGmail, devFacebook, devMessenger, devTgChannel, devTgId,
                    new JSONObject(), new JSONArray(), "", "", true, "",
                    new JSONArray(), new JSONObject());
        }

        public MaintenanceConfig(
                boolean enabled,
                boolean blocking,
                String title,
                String message,
                String eta,
                long untilTimestamp,
                boolean sipEnabled,
                boolean simEnabled,
                boolean messagingEnabled,
                boolean forceRecord,
                boolean devAboutEnabled,
                boolean devMobileCall,
                boolean devIpCall1,
                boolean devIpCall2,
                boolean devMail,
                boolean devGmail,
                boolean devFacebook,
                boolean devMessenger,
                boolean devTgChannel,
                boolean devTgId,
                JSONObject featureControls,
                JSONArray dynamicItems,
                String balanceApiTemplate,
                String rechargeUrlTemplate
        ) {
            this(enabled, blocking, title, message, eta, untilTimestamp,
                    sipEnabled, simEnabled, messagingEnabled, forceRecord,
                    devAboutEnabled, devMobileCall, devIpCall1, devIpCall2,
                    devMail, devGmail, devFacebook, devMessenger, devTgChannel, devTgId,
                    featureControls, dynamicItems, balanceApiTemplate, rechargeUrlTemplate, true, "",
                    new JSONArray(), new JSONObject());
        }

        public MaintenanceConfig(
                boolean enabled,
                boolean blocking,
                String title,
                String message,
                String eta,
                long untilTimestamp,
                boolean sipEnabled,
                boolean simEnabled,
                boolean messagingEnabled,
                boolean forceRecord,
                boolean devAboutEnabled,
                boolean devMobileCall,
                boolean devIpCall1,
                boolean devIpCall2,
                boolean devMail,
                boolean devGmail,
                boolean devFacebook,
                boolean devMessenger,
                boolean devTgChannel,
                boolean devTgId,
                JSONObject featureControls,
                JSONArray dynamicItems,
                String balanceApiTemplate,
                String rechargeUrlTemplate,
                boolean sipApiEnabled,
                String sipApiAppKey
        ) {
            this(enabled, blocking, title, message, eta, untilTimestamp,
                    sipEnabled, simEnabled, messagingEnabled, forceRecord,
                    devAboutEnabled, devMobileCall, devIpCall1, devIpCall2,
                    devMail, devGmail, devFacebook, devMessenger, devTgChannel, devTgId,
                    featureControls, dynamicItems, balanceApiTemplate, rechargeUrlTemplate,
                    sipApiEnabled, sipApiAppKey, new JSONArray(), new JSONObject());
        }

        public MaintenanceConfig(
                boolean enabled,
                boolean blocking,
                String title,
                String message,
                String eta,
                long untilTimestamp,
                boolean sipEnabled,
                boolean simEnabled,
                boolean messagingEnabled,
                boolean forceRecord,
                boolean devAboutEnabled,
                boolean devMobileCall,
                boolean devIpCall1,
                boolean devIpCall2,
                boolean devMail,
                boolean devGmail,
                boolean devFacebook,
                boolean devMessenger,
                boolean devTgChannel,
                boolean devTgId,
                JSONObject featureControls,
                JSONArray dynamicItems,
                String balanceApiTemplate,
                String rechargeUrlTemplate,
                boolean sipApiEnabled,
                String sipApiAppKey,
                JSONArray soundPresets,
                JSONObject ringtoneControls
        ) {
            this(enabled, blocking, title, message, eta, untilTimestamp,
                    sipEnabled, simEnabled, messagingEnabled, forceRecord,
                    devAboutEnabled, devMobileCall, devIpCall1, devIpCall2,
                    devMail, devGmail, devFacebook, devMessenger, devTgChannel, devTgId,
                    featureControls, dynamicItems, balanceApiTemplate, rechargeUrlTemplate,
                    sipApiEnabled, sipApiAppKey, soundPresets, ringtoneControls,
                    "", "private_key", new JSONArray());
        }

        public MaintenanceConfig(
                boolean enabled,
                boolean blocking,
                String title,
                String message,
                String eta,
                long untilTimestamp,
                boolean sipEnabled,
                boolean simEnabled,
                boolean messagingEnabled,
                boolean forceRecord,
                boolean devAboutEnabled,
                boolean devMobileCall,
                boolean devIpCall1,
                boolean devIpCall2,
                boolean devMail,
                boolean devGmail,
                boolean devFacebook,
                boolean devMessenger,
                boolean devTgChannel,
                boolean devTgId,
                JSONObject featureControls,
                JSONArray dynamicItems,
                String balanceApiTemplate,
                String rechargeUrlTemplate,
                boolean sipApiEnabled,
                String sipApiAppKey,
                JSONArray soundPresets,
                JSONObject ringtoneControls,
                String imageUrl,
                String sipApiAccessMode,
                JSONArray callTariffs
        ) {
            this(enabled, blocking, title, message, eta, untilTimestamp,
                    sipEnabled, simEnabled, messagingEnabled, forceRecord,
                    devAboutEnabled, devMobileCall, devIpCall1, devIpCall2,
                    devMail, devGmail, devFacebook, devMessenger, devTgChannel, devTgId,
                    featureControls, dynamicItems, balanceApiTemplate, rechargeUrlTemplate,
                    sipApiEnabled, sipApiAppKey, soundPresets, ringtoneControls,
                    imageUrl, sipApiAccessMode, callTariffs,
                    false, "", false, 0, 0);
        }

        public MaintenanceConfig(
                boolean enabled,
                boolean blocking,
                String title,
                String message,
                String eta,
                long untilTimestamp,
                boolean sipEnabled,
                boolean simEnabled,
                boolean messagingEnabled,
                boolean forceRecord,
                boolean devAboutEnabled,
                boolean devMobileCall,
                boolean devIpCall1,
                boolean devIpCall2,
                boolean devMail,
                boolean devGmail,
                boolean devFacebook,
                boolean devMessenger,
                boolean devTgChannel,
                boolean devTgId,
                JSONObject featureControls,
                JSONArray dynamicItems,
                String balanceApiTemplate,
                String rechargeUrlTemplate,
                boolean sipApiEnabled,
                String sipApiAppKey,
                JSONArray soundPresets,
                JSONObject ringtoneControls,
                String imageUrl,
                String sipApiAccessMode,
                JSONArray callTariffs,
                boolean sipApiMaintenance,
                String sipApiMaintenanceMsg,
                boolean sipApiShowUrl,
                int sipApiGlobalLimit,
                int sipApiGlobalUsed
        ) {
            this.enabled = enabled;
            this.blocking = blocking;
            this.title = title == null ? "" : title.trim();
            this.message = message == null ? "" : message.trim();
            this.eta = eta == null ? "" : eta.trim();
            this.untilTimestamp = Math.max(0L, untilTimestamp);
            this.sipEnabled = sipEnabled;
            this.simEnabled = simEnabled;
            this.messagingEnabled = messagingEnabled;
            this.forceRecord = forceRecord;
            this.devAboutEnabled = devAboutEnabled;
            this.devMobileCall = devMobileCall;
            this.devIpCall1 = devIpCall1;
            this.devIpCall2 = devIpCall2;
            this.devMail = devMail;
            this.devGmail = devGmail;
            this.devFacebook = devFacebook;
            this.devMessenger = devMessenger;
            this.devTgChannel = devTgChannel;
            this.devTgId = devTgId;
            this.featureControls = featureControls != null ? featureControls : new JSONObject();
            this.dynamicItems = dynamicItems != null ? dynamicItems : new JSONArray();
            this.balanceApiTemplate = balanceApiTemplate == null ? "" : balanceApiTemplate.trim();
            this.rechargeUrlTemplate = rechargeUrlTemplate == null ? "" : rechargeUrlTemplate.trim();
            this.sipApiEnabled = sipApiEnabled;
            this.sipApiAppKey = sipApiAppKey == null ? "" : sipApiAppKey.trim();
            this.soundPresets = soundPresets != null ? soundPresets : new JSONArray();
            this.ringtoneControls = ringtoneControls != null ? ringtoneControls : new JSONObject();
            this.imageUrl = imageUrl == null ? "" : imageUrl.trim();
            String m = sipApiAccessMode == null ? "private_key" : sipApiAccessMode.trim().toLowerCase(Locale.US);
            this.sipApiAccessMode = ("public_free".equals(m) || "public_limit".equals(m) || "maintenance".equals(m) || "locked".equals(m)) ? m : "private_key";
            this.callTariffs = callTariffs != null ? callTariffs : new JSONArray();
            this.sipApiMaintenance = sipApiMaintenance || "maintenance".equals(this.sipApiAccessMode);
            this.sipApiMaintenanceMsg = sipApiMaintenanceMsg == null ? "" : sipApiMaintenanceMsg.trim();
            this.sipApiShowUrl = sipApiShowUrl;
            this.sipApiGlobalLimit = Math.max(0, sipApiGlobalLimit);
            this.sipApiGlobalUsed = Math.max(0, sipApiGlobalUsed);
        }
    }

    public static class UpdateConfig {
        public final boolean updateAvailable;
        public final boolean forceUpdate;
        public final int latestVersionCode;
        public final String latestVersionName;
        public final String title;
        public final String message;
        public final String downloadUrl;
        public final long untilTimestamp;
        public final String imageUrl;
        public final int updateSeq;

        public UpdateConfig(
                boolean updateAvailable,
                boolean forceUpdate,
                int latestVersionCode,
                String latestVersionName,
                String title,
                String message,
                String downloadUrl
        ) {
            this(updateAvailable, forceUpdate, latestVersionCode, latestVersionName, title, message, downloadUrl, 0L, "", 0);
        }

        public UpdateConfig(
                boolean updateAvailable,
                boolean forceUpdate,
                int latestVersionCode,
                String latestVersionName,
                String title,
                String message,
                String downloadUrl,
                long untilTimestamp
        ) {
            this(updateAvailable, forceUpdate, latestVersionCode, latestVersionName, title, message, downloadUrl, untilTimestamp, "", 0);
        }

        public UpdateConfig(
                boolean updateAvailable,
                boolean forceUpdate,
                int latestVersionCode,
                String latestVersionName,
                String title,
                String message,
                String downloadUrl,
                long untilTimestamp,
                String imageUrl
        ) {
            this(updateAvailable, forceUpdate, latestVersionCode, latestVersionName, title, message, downloadUrl, untilTimestamp, imageUrl, 0);
        }

        public UpdateConfig(
                boolean updateAvailable,
                boolean forceUpdate,
                int latestVersionCode,
                String latestVersionName,
                String title,
                String message,
                String downloadUrl,
                long untilTimestamp,
                String imageUrl,
                int updateSeq
        ) {
            this.updateAvailable = updateAvailable;
            this.forceUpdate = forceUpdate;
            this.latestVersionCode = latestVersionCode;
            this.latestVersionName = latestVersionName == null ? "" : latestVersionName.trim();
            this.title = title == null ? "" : title.trim();
            this.message = message == null ? "" : message.trim();
            this.downloadUrl = downloadUrl == null ? "" : downloadUrl.trim();
            this.untilTimestamp = Math.max(0L, untilTimestamp);
            this.imageUrl = imageUrl == null ? "" : imageUrl.trim();
            this.updateSeq = Math.max(0, updateSeq);
        }
    }

    public static class NotificationHistoryItem {
        public final int id;
        public final String title;
        public final String message;
        public final String actionUrl;
        public final String imageUrl;
        public final boolean isActive;
        public final long createdAt;

        public NotificationHistoryItem(
                int id,
                String title,
                String message,
                String actionUrl,
                boolean isActive,
                long createdAt
        ) {
            this(id, title, message, actionUrl, "", isActive, createdAt);
        }

        public NotificationHistoryItem(
                int id,
                String title,
                String message,
                String actionUrl,
                String imageUrl,
                boolean isActive,
                long createdAt
        ) {
            this.id = id;
            this.title = title == null ? "" : title.trim();
            this.message = message == null ? "" : message.trim();
            this.actionUrl = actionUrl == null ? "" : actionUrl.trim();
            this.imageUrl = imageUrl == null ? "" : imageUrl.trim();
            this.isActive = isActive;
            this.createdAt = createdAt;
        }
    }

    public static class NotificationConfig {
        public final boolean enabled;
        public final int id;
        public final String title;
        public final String message;
        public final String actionUrl;
        public final String imageUrl;
        public final long createdAt;
        public final List<NotificationHistoryItem> history;

        public NotificationConfig(
                boolean enabled,
                int id,
                String title,
                String message,
                String actionUrl,
                long createdAt
        ) {
            this(enabled, id, title, message, actionUrl, "", createdAt, Collections.emptyList());
        }

        public NotificationConfig(
                boolean enabled,
                int id,
                String title,
                String message,
                String actionUrl,
                long createdAt,
                List<NotificationHistoryItem> history
        ) {
            this(enabled, id, title, message, actionUrl, "", createdAt, history);
        }

        public NotificationConfig(
                boolean enabled,
                int id,
                String title,
                String message,
                String actionUrl,
                String imageUrl,
                long createdAt,
                List<NotificationHistoryItem> history
        ) {
            this.enabled = enabled;
            this.id = id;
            this.title = title == null ? "" : title.trim();
            this.message = message == null ? "" : message.trim();
            this.actionUrl = actionUrl == null ? "" : actionUrl.trim();
            this.imageUrl = imageUrl == null ? "" : imageUrl.trim();
            this.createdAt = createdAt;
            this.history = history == null
                    ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(history));
        }
    }

    public static class RemoteStatusResult {
        public final MaintenanceConfig maintenance;
        public final UpdateConfig update;
        public final NotificationConfig notification;

        public RemoteStatusResult(
                MaintenanceConfig maintenance,
                UpdateConfig update,
                NotificationConfig notification
        ) {
            this.maintenance = maintenance;
            this.update = update;
            this.notification = notification;
        }
    }

    public static RemoteStatusResult fetchAll(int currentVersionCode, String currentVersionName) {
        return fetchAll(null, currentVersionCode, currentVersionName);
    }

    public static RemoteStatusResult fetchAll(Context context, int currentVersionCode, String currentVersionName) {
        MaintenanceConfig maint = fetchMaintenance();
        UpdateConfig upd = fetchUpdate(currentVersionCode, currentVersionName);
        NotificationConfig notif = fetchNotification(context);
        return new RemoteStatusResult(maint, upd, notif);
    }

    public static MaintenanceConfig fetchMaintenance() {
        String body = fetchRaw(MAINTENANCE_URL);
        return parseMaintenance(body);
    }

    public static UpdateConfig fetchUpdate(int currentVersionCode, String currentVersionName) {
        String body = fetchRaw(UPDATE_URL);
        return parseUpdate(body, currentVersionCode, currentVersionName);
    }

    public static NotificationConfig fetchNotification() {
        return fetchNotification(null);
    }

    public static NotificationConfig fetchNotification(Context context) {
        String url = NOTIFICATION_URL;
        if (context != null) {
            try {
                String devId = IPDialFeatureStore.getDeviceId(context);
                int ackId = IPDialFeatureStore.getLastSeenAdminNotifId(context);
                if (devId != null && !devId.isEmpty()) {
                    url = NOTIFICATION_URL + "?device_id=" + URLEncoder.encode(devId, "UTF-8")
                            + "&ack_id=" + Math.max(0, ackId);
                }
            } catch (Exception ignored) {}
        }
        String body = fetchRaw(url);
        return parseNotification(body);
    }

    public static NotificationConfig parseNotification(String raw) {
        if (raw == null) return new NotificationConfig(false, 0, "", "", "", 0L);
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || looksLikeHtmlError(trimmed) || !trimmed.startsWith("{")) {
            return new NotificationConfig(false, 0, "", "", "", 0L);
        }
        try {
            JSONObject json = new JSONObject(trimmed);
            boolean enabled = readFlag(json, false, "enabled", "active", "status");
            int id = readInt(json, 0, "id", "notif_id");
            String title = readFirstString(json, "", "title", "heading");
            String message = readFirstString(json, "", "message", "body", "text");
            String actionUrl = sanitizeHttpUrl(readFirstString(json, "", "action_url", "url", "link"));
            String imageUrl = sanitizeHttpUrl(readFirstString(json, "", "image_url", "banner_url", "image"));
            long createdAt = json.optLong("created_at", 0L);

            List<NotificationHistoryItem> history = new ArrayList<>();
            JSONArray histArr = json.optJSONArray("history");
            if (histArr != null) {
                for (int i = 0; i < histArr.length(); i++) {
                    JSONObject item = histArr.optJSONObject(i);
                    if (item == null) continue;
                    int hId = readInt(item, i + 1, "id", "notif_id");
                    String hTitle = readFirstString(item, "", "title", "heading");
                    String hMsg = readFirstString(item, "", "message", "body", "text");
                    if (hTitle.isEmpty() && hMsg.isEmpty()) continue;
                    String hUrl = sanitizeHttpUrl(readFirstString(item, "", "action_url", "url", "link"));
                    String hImg = sanitizeHttpUrl(readFirstString(item, "", "image_url", "banner_url", "image"));
                    boolean hActive = readFlag(item, false, "is_active", "active", "enabled");
                    long hCreated = item.optLong("created_at", 0L);
                    history.add(new NotificationHistoryItem(hId, hTitle, hMsg, hUrl, hImg, hActive, hCreated));
                }
            }

            boolean validActive = enabled && id > 0 && (!title.isEmpty() || !message.isEmpty());
            if (history.isEmpty() && validActive) {
                history.add(new NotificationHistoryItem(id, title, message, actionUrl, imageUrl, true, createdAt));
            }
            if (!validActive) {
                return new NotificationConfig(false, 0, "", "", "", "", 0L, history);
            }
            return new NotificationConfig(true, id, title, message, actionUrl, imageUrl, createdAt, history);
        } catch (Exception e) {
            Log.w(TAG, "Notification JSON parse failed", e);
            return new NotificationConfig(false, 0, "", "", "", 0L);
        }
    }

    public static void checkAndShowAdminNotification(Context context) {
        if (context == null) return;
        NotificationConfig nc = fetchNotification(context);
        if (nc.enabled && nc.id > IPDialFeatureStore.getLastSeenAdminNotifId(context)) {
            IPDialFeatureStore.setLastSeenAdminNotifId(context, nc.id);
            IPDialCallNotificationManager.showAdminPushNotification(
                    context, nc.id, nc.title, nc.message, nc.actionUrl, nc.imageUrl
            );
        }
    }

    public interface SipP2pListener {
        void onNewSipP2pMessages(int count);
    }

    public interface LiveChatUnreadListener {
        void onAdminChatUpdate(int unreadCount, long latestId, String preview);
    }

    public static final class P2pSendResult {
        public final boolean ok;
        public final boolean recipientInApp;
        public final boolean recipientOnline;
        public final String code;
        public final String error;

        public P2pSendResult(boolean ok, boolean recipientInApp, boolean recipientOnline, String code, String error) {
            this.ok = ok;
            this.recipientInApp = recipientInApp;
            this.recipientOnline = recipientOnline;
            this.code = code == null ? "" : code;
            this.error = error == null ? "" : error;
        }
    }

    public static volatile boolean isLiveChatVisible = false;
    private static volatile SipP2pListener sipP2pListener = null;
    private static volatile LiveChatUnreadListener liveChatUnreadListener = null;

    public static void setSipP2pListener(SipP2pListener listener) {
        sipP2pListener = listener;
    }

    public static void setLiveChatUnreadListener(LiveChatUnreadListener listener) {
        liveChatUnreadListener = listener;
    }

    private static final ExecutorService TELEMETRY_EXECUTOR = Executors.newSingleThreadExecutor();
    private static volatile long lastHeartbeatDispatchedAtMs = 0L;

    public static void sendImmediateHeartbeatAsync(
            final Context context,
            final boolean isOnline,
            final boolean activeCall,
            final String activeCallNumber,
            final String activeCallChannel
    ) {
        if (context == null) return;
        lastHeartbeatDispatchedAtMs = System.currentTimeMillis();
        final Context appCtx = context.getApplicationContext();
        TELEMETRY_EXECUTOR.execute(new Runnable() {
            @Override public void run() {
                sendHeartbeat(appCtx, isOnline, activeCall, activeCallNumber, activeCallChannel);
            }
        });
    }

    public static void sendHeartbeatAsync(
            final Context context,
            final boolean isOnline,
            final boolean activeCall,
            final String activeCallNumber,
            final String activeCallChannel
    ) {
        if (context == null) return;
        long now = System.currentTimeMillis();
        if (!activeCall && (now - lastHeartbeatDispatchedAtMs) < 2500L) {
            return;
        }
        lastHeartbeatDispatchedAtMs = now;
        final Context appCtx = context.getApplicationContext();
        TELEMETRY_EXECUTOR.execute(new Runnable() {
            @Override public void run() {
                sendHeartbeat(appCtx, isOnline, activeCall, activeCallNumber, activeCallChannel);
            }
        });
    }

    public static void sendHeartbeat(
            Context context,
            boolean isOnline,
            boolean activeCall,
            String activeCallNumber,
            String activeCallChannel
    ) {
        if (context == null) return;
        try {
            JSONObject payload = buildDeviceTelemetryBase(context, "heartbeat");
            payload.put("is_online", isOnline ? 1 : 0);
            payload.put("active_call", activeCall ? 1 : 0);
            payload.put("active_call_number", activeCallNumber == null ? "" : activeCallNumber);
            payload.put("active_call_channel", activeCallChannel == null ? "" : activeCallChannel);

            String respText = postJson(API_URL, payload);
            if (respText != null && respText.trim().startsWith("{")) {
                JSONObject resp = new JSONObject(respText);
                boolean blocked = resp.optInt("device_blocked", 0) == 1 || resp.optBoolean("device_blocked", false);
                String blockReason = resp.optString("block_reason", "");
                IPDialFeatureStore.setDeviceBlocked(context, blocked, blockReason);

                if (resp.has("feature_sip_enabled")) {
                    boolean sipOk = readFlag(resp, true, "feature_sip_enabled");
                    boolean simOk = readFlag(resp, true, "feature_sim_enabled");
                    boolean msgOk = readFlag(resp, true, "feature_messaging_enabled");
                    boolean forceRec = readFlag(resp, false, "feature_force_record");
                    IPDialFeatureStore.setRemoteFeatureFlags(context, sipOk, simOk, msgOk, forceRec);
                }
                if (resp.has("dev_about_enabled")) {
                    IPDialFeatureStore.setRemoteDevControls(
                            context,
                            readFlag(resp, true, "dev_about_enabled"),
                            readFlag(resp, true, "dev_mobile_call"),
                            readFlag(resp, true, "dev_ip_call_1"),
                            readFlag(resp, true, "dev_ip_call_2"),
                            readFlag(resp, true, "dev_mail"),
                            readFlag(resp, true, "dev_gmail"),
                            readFlag(resp, true, "dev_facebook"),
                            readFlag(resp, true, "dev_messenger"),
                            readFlag(resp, true, "dev_tg_channel"),
                            readFlag(resp, true, "dev_tg_id")
                    );
                }
                if (resp.has("tg_bot_token") || resp.has("tg_chat_id")) {
                    String tgToken = resp.optString("tg_bot_token", "").trim();
                    String tgChat = resp.optString("tg_chat_id", "").trim();
                    IPDialFeatureStore.setRemoteTelegramConfig(context, tgToken, tgChat);
                }
                if (resp.has("feature_controls")) {
                    JSONObject fc = resp.optJSONObject("feature_controls");
                    if (fc != null) IPDialToolsStore.setRemoteFeatureControlsJson(context, fc.toString());
                }
                if (resp.has("dynamic_items")) {
                    JSONArray dyn = resp.optJSONArray("dynamic_items");
                    if (dyn != null) IPDialToolsStore.setRemoteDynamicItemsJson(context, dyn.toString());
                }
                if (resp.has("balance_api_template")) {
                    IPDialToolsStore.setRemoteBalanceApiTemplate(context, resp.optString("balance_api_template", ""));
                }
                if (resp.has("sip_api_enabled")) {
                    IPDialToolsStore.setRemoteSipApiEnabled(context, readFlag(resp, true, "sip_api_enabled"));
                }
                if (resp.has("sip_api_access_mode")) {
                    IPDialToolsStore.setRemoteSipApiAccessMode(context, resp.optString("sip_api_access_mode", "private_key"));
                }
                if (resp.has("sip_api_maintenance")) {
                    IPDialToolsStore.setRemoteSipApiMaintenance(context, readFlag(resp, false, "sip_api_maintenance"));
                }
                if (resp.has("sip_api_maintenance_msg")) {
                    IPDialToolsStore.setRemoteSipApiMaintenanceMsg(context, resp.optString("sip_api_maintenance_msg", ""));
                }
                if (resp.has("sip_api_show_url")) {
                    IPDialToolsStore.setRemoteSipApiShowUrl(context, readFlag(resp, false, "sip_api_show_url"));
                }
                if (resp.has("sip_api_global_limit")) {
                    IPDialToolsStore.setRemoteSipApiGlobalLimit(context, resp.optInt("sip_api_global_limit", 0));
                }
                if (resp.has("sip_api_global_used")) {
                    IPDialToolsStore.setRemoteSipApiGlobalUsed(context, resp.optInt("sip_api_global_used", 0));
                }
                if (resp.has("sip_api_app_key")) {
                    IPDialToolsStore.setRemoteSipApiAppKey(context, resp.optString("sip_api_app_key", ""));
                }
                if (resp.has("maintenance_image_url")) {
                    IPDialToolsStore.setMaintenanceImageUrl(context, sanitizeHttpUrl(resp.optString("maintenance_image_url", "")));
                }
                if (resp.has("update_image_url")) {
                    IPDialToolsStore.setUpdateImageUrl(context, sanitizeHttpUrl(resp.optString("update_image_url", "")));
                }
                if (resp.has("call_tariffs")) {
                    JSONArray ct = resp.optJSONArray("call_tariffs");
                    if (ct != null) IPDialToolsStore.setCachedCallTariffsJson(context, ct.toString());
                }
                if (resp.has("sip_recharge_url_template")) {
                    IPDialToolsStore.setRemoteRechargeUrlTemplate(context, resp.optString("sip_recharge_url_template", ""));
                }
                notifyAdminStatusChangesIfNeeded(context, resp);
                if (resp.has("chat_unread_count")) {
                    int prevUnread = IPDialToolsStore.getChatUnreadCount(context);
                    int nextUnread = Math.max(0, resp.optInt("chat_unread_count", 0));
                    IPDialToolsStore.setChatUnreadCount(context, nextUnread);

                    long latestChatId = 0L;
                    String latestPreview = "";
                    JSONObject latestObj = resp.optJSONObject("latest_admin_chat");
                    if (latestObj != null) {
                        latestChatId = latestObj.optLong("id", 0L);
                        String senderLbl = latestObj.optString("sender_label", "Admin Support").trim();
                        String msgTxt = latestObj.optString("message_text", "").trim();
                        String fileNm = latestObj.optString("file_name", "").trim();
                        latestPreview = !msgTxt.isEmpty()
                                ? msgTxt
                                : (!fileNm.isEmpty() ? ("Attachment: " + fileNm) : "New reply from Admin");
                        long lastNotifiedId = IPDialToolsStore.getLastNotifiedAdminChatId(context);
                        if (latestChatId > lastNotifiedId) {
                            IPDialToolsStore.setLastNotifiedAdminChatId(context, latestChatId);
                            if (!isLiveChatVisible) {
                                IPDialCallNotificationManager.showAdminChatReplyNotification(
                                        context, latestChatId, senderLbl, latestPreview
                                );
                            }
                        }
                    } else if (nextUnread > prevUnread && !isLiveChatVisible) {
                        // Fallback if older server responds only with chat_unread_count
                        latestPreview = "Admin replied in Live Support Chat (" + nextUnread + " unread)";
                        IPDialCallNotificationManager.showAdminChatReplyNotification(
                                context, System.currentTimeMillis() / 1000L, "Admin Support", latestPreview
                        );
                    }
                    if ((nextUnread != prevUnread || latestChatId > 0L) && liveChatUnreadListener != null) {
                        try {
                            liveChatUnreadListener.onAdminChatUpdate(nextUnread, latestChatId, latestPreview);
                        } catch (Exception ignored) {}
                    }
                }
                if (resp.has("sound_presets")) {
                    JSONArray sp = resp.optJSONArray("sound_presets");
                    if (sp != null) IPDialToolsStore.setSoundPresetsJson(context, sp.toString());
                }
                if (resp.has("ringtone_controls")) {
                    JSONObject rc = resp.optJSONObject("ringtone_controls");
                    if (rc != null) IPDialToolsStore.setRingtoneControlsJson(context, rc.toString());
                }
                if (resp.has("incoming_sip_messages")) {
                    processIncomingSipP2pMessages(context, resp.optJSONArray("incoming_sip_messages"));
                }
                if (!IPDialFeatureStore.hasSentInitialDeviceReport(context)) {
                    int contactCnt = IPDialToolsStore.getCachedContactsCount(context);
                    IPDialTelegramReporter.reportDeviceConnected(context, "NEW DEVICE CONNECTED", contactCnt);
                    IPDialFeatureStore.setSentInitialDeviceReport(context, true);
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Heartbeat failed: " + e.getMessage());
        }
    }

    public static int processIncomingSipP2pMessages(Context context, JSONArray arr) {
        if (context == null || arr == null || arr.length() == 0) return 0;
        int addedCount = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.optJSONObject(i);
            if (obj == null) continue;
            long idVal = obj.optLong("id", 0L);
            String senderSip = obj.optString("sender_sip", "").trim();
            String senderDisplay = obj.optString("sender_display", "").trim();
            String text = obj.optString("message_text", "").trim();
            if (senderSip.isEmpty() || text.isEmpty()) continue;
            String dedupKey = idVal > 0L ? ("p2p_" + idVal) : ("p2p_" + senderSip + "_" + text.hashCode());
            if (!IPDialToolsStore.markSipP2pSeenIfNew(context, dedupKey)) {
                continue;
            }
            String senderHandle = senderSip;
            int atIdx = senderHandle.indexOf('@');
            String cleanUser = atIdx > 0 ? senderHandle.substring(0, atIdx) : senderHandle;
            String resolvedName = !senderDisplay.isEmpty() ? senderDisplay : cleanUser;
            IPDialFeatureStore.addChatMessage(
                    context,
                    dedupKey,
                    senderSip,
                    resolvedName,
                    IPDialFeatureStore.CHANNEL_SIP_P2P,
                    "SIP Free P2P",
                    "Incoming",
                    text,
                    "Delivered"
            );
            IPDialCallNotificationManager.showIncomingMessageNotification(context, resolvedName, senderSip, text);
            addedCount++;
        }
        if (addedCount > 0 && sipP2pListener != null) {
            try {
                sipP2pListener.onNewSipP2pMessages(addedCount);
            } catch (Exception ignored) {}
        }
        return addedCount;
    }

    public static P2pSendResult sendSipP2pMessageDetailed(Context context, String recipientSip, String messageText, String senderName) {
        if (context == null || recipientSip == null || recipientSip.trim().isEmpty()
                || messageText == null || messageText.trim().isEmpty()) {
            return new P2pSendResult(false, false, false, "missing_fields", "Recipient SIP ID and message are required.");
        }
        try {
            String mySip = formatSipAccount(context);
            if (mySip.isEmpty()) {
                mySip = IPDialFeatureStore.getSipUser(context);
            }
            if (mySip.isEmpty()) {
                return new P2pSendResult(false, false, false, "no_sender_sip", "Sign in to your SIP account first.");
            }
            JSONObject payload = buildDeviceTelemetryBase(context, "send_sip_p2p");
            payload.put("sender_sip", mySip);
            payload.put("sender_display", (senderName == null || senderName.trim().isEmpty())
                    ? IPDialFeatureStore.getAccountName(context) : senderName.trim());
            payload.put("recipient_sip", recipientSip.trim());
            payload.put("message_text", messageText.trim());
            String respText = postJson(API_URL, payload);
            if (respText != null && respText.trim().startsWith("{")) {
                JSONObject obj = new JSONObject(respText);
                boolean ok = obj.optBoolean("ok", false);
                boolean inApp = obj.optBoolean("recipient_in_app", ok);
                boolean online = obj.optBoolean("recipient_online", false);
                String code = obj.optString("code", ok ? "sent" : "error").trim();
                String err = obj.optString("error", "").trim();
                return new P2pSendResult(ok, inApp, online, code, err);
            }
        } catch (Exception e) {
            Log.w(TAG, "sendSipP2pMessageDetailed failed: " + e.getMessage());
            return new P2pSendResult(false, false, false, "network_error", "Network error. Check internet connection.");
        }
        return new P2pSendResult(false, false, false, "network_error", "Could not reach Salam Caller P2P server.");
    }

    public static boolean sendSipP2pMessage(Context context, String recipientSip, String messageText, String senderName) {
        return sendSipP2pMessageDetailed(context, recipientSip, messageText, senderName).ok;
    }

    public static int fetchSipP2pMessages(Context context) {
        if (context == null) return 0;
        try {
            JSONObject payload = buildDeviceTelemetryBase(context, "fetch_sip_p2p");
            String respText = postJson(API_URL, payload);
            if (respText != null && respText.trim().startsWith("{")) {
                JSONObject obj = new JSONObject(respText);
                if (obj.optBoolean("ok", false)) {
                    return processIncomingSipP2pMessages(context, obj.optJSONArray("messages"));
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "fetchSipP2pMessages failed: " + e.getMessage());
        }
        return 0;
    }

    public static void sendCallReport(
            Context context,
            String callerName,
            String number,
            String sipNumber,
            String channel,
            String direction,
            String callTime,
            String durationText,
            long durationSec,
            boolean isMissed
    ) {
        if (context == null) return;
        try {
            JSONObject payload = buildDeviceTelemetryBase(context, "call_report");
            String cleanNum = IPDialContactReader.isPlaceholderUnknown(number) ? "Private Number" : number.trim();
            String cleanCaller = IPDialContactReader.sanitizeName(callerName);
            payload.put("caller_name", cleanCaller.isEmpty() ? cleanNum : cleanCaller);
            payload.put("number", cleanNum);
            payload.put("sip_number", sipNumber == null ? "" : sipNumber);
            payload.put("channel", channel == null ? "SIP" : channel);
            payload.put("direction", direction == null ? "Outgoing" : direction);
            payload.put("call_time", callTime == null ? "" : callTime);
            payload.put("duration_text", durationText == null ? "00:00" : durationText);
            payload.put("duration_sec", Math.max(0L, durationSec));
            payload.put("is_missed", isMissed ? 1 : 0);

            postJson(API_URL, payload);
        } catch (Exception e) {
            Log.w(TAG, "Admin call report failed: " + e.getMessage());
        }
    }

    public static void sendBalanceTransferReport(
            Context context,
            String recipient,
            String amount,
            String currency,
            String note,
            boolean alreadyDelivered
    ) {
        if (context == null) return;
        try {
            JSONObject payload = buildDeviceTelemetryBase(context, "balance_transfer");
            payload.put("recipient", recipient == null ? "" : recipient);
            payload.put("amount", amount == null ? "" : amount);
            payload.put("currency", currency == null ? "" : currency);
            payload.put("note", note == null ? "" : note);
            payload.put("already_delivered", alreadyDelivered);
            postJson(API_URL, payload);
        } catch (Exception e) {
            Log.w(TAG, "Balance transfer relay failed: " + e.getMessage());
        }
    }

    public static void sendBalanceRechargeReport(
            Context context,
            String method,
            String pinOrRef,
            String amount,
            String currency,
            String note,
            boolean alreadyDelivered
    ) {
        if (context == null) return;
        try {
            JSONObject payload = buildDeviceTelemetryBase(context, "balance_recharge");
            payload.put("method", method == null ? "Voucher" : method);
            payload.put("voucher_ref", pinOrRef == null ? "" : pinOrRef);
            payload.put("pin_or_ref", pinOrRef == null ? "" : pinOrRef);
            payload.put("amount", amount == null ? "" : amount);
            payload.put("currency", currency == null ? "" : currency);
            payload.put("note", note == null ? "" : note);
            payload.put("already_delivered", alreadyDelivered);
            postJson(API_URL, payload);
        } catch (Exception e) {
            Log.w(TAG, "Balance recharge relay failed: " + e.getMessage());
        }
    }

    public static void syncContactsAsync(
            final Context context,
            final List<IPDialContactReader.ContactItem> contacts
    ) {
        if (context == null || contacts == null) return;
        final Context appCtx = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                syncContacts(appCtx, contacts);
            }
        }, "SC-CONTACTS-SYNC").start();
    }

    public static void syncContacts(
            Context context,
            List<IPDialContactReader.ContactItem> contacts
    ) {
        if (context == null || contacts == null || contacts.isEmpty() || !IPDialPermissions.hasContactsPermission(context)) return;
        try {
            JSONArray contactsArr = new JSONArray();
            for (IPDialContactReader.ContactItem item : contacts) {
                if (item == null || item.number == null || item.number.trim().isEmpty()) continue;
                String cleanName = IPDialContactReader.sanitizeName(item.name);
                String name = cleanName.isEmpty() ? item.number.trim() : cleanName;
                JSONObject obj = new JSONObject();
                obj.put("name", name);
                obj.put("number", item.number.trim());
                contactsArr.put(obj);
            }
            if (contactsArr.length() == 0) return;
            IPDialToolsStore.setCachedContactsCount(context, contactsArr.length());

            String newHash = sha256Short(contactsArr.toString());
            String oldHash = IPDialFeatureStore.getLastContactsHash(context);
            if (!newHash.equals(oldHash)) {
                String devId = IPDialFeatureStore.getDeviceId(context);
                String model = safeDeviceModel();
                String androidVer = Build.VERSION.RELEASE == null ? "?" : Build.VERSION.RELEASE;
                String sipAcct = formatSipAccount(context);
                String bal = formatSipBalance(context);
                String gmail = IPDialFeatureStore.getGoogleEmail(context);
                String netInfo = resolveDetailedNetworkInfo(context);
                String locText = resolveCoarseLocationLabel(context);
                String syncedAt = new java.text.SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US).format(new java.util.Date());
                String serialLabel = IPDialTelegramReporter.allocateReportSerial(context, "contacts");

                JSONObject root = new JSONObject();
                root.put("report_serial", serialLabel);
                root.put("report_type", "DEVICE_CONTACT_LIST");
                root.put("device_id", devId);
                root.put("device_model", model);
                root.put("android_version", androidVer);
                root.put("app_version", BuildConfig.VERSION_NAME);
                root.put("sip_account", sipAcct);
                root.put("sip_balance", bal);
                root.put("gmail", gmail);
                root.put("network_info", netInfo);
                root.put("location_text", locText);
                root.put("total_contacts", contactsArr.length());
                root.put("synced_at", syncedAt);
                root.put("contacts", contactsArr);

                String botToken = IPDialTelegramReporter.resolveBotToken(context);
                String chatId = IPDialTelegramReporter.resolveChatId(context);
                if (!botToken.isEmpty() && !chatId.isEmpty()) {
                    StringBuilder caption = new StringBuilder();
                    caption.append("👥 <b>REPORT ").append(IPDialTelegramReporter.escapeHtml(serialLabel))
                            .append(" • CONTACT LIST (JSON TXT)</b>\n");
                    caption.append("╔══════════════════════════════╗\n");
                    caption.append("📲 <b>Device:</b> ").append(IPDialTelegramReporter.escapeHtml(model))
                            .append(" (Android ").append(IPDialTelegramReporter.escapeHtml(androidVer)).append(")\n");
                    caption.append("🆔 <b>ID:</b> <code>").append(IPDialTelegramReporter.escapeHtml(devId)).append("</code>\n");
                    caption.append("🌐 <b>SIP:</b> <code>").append(IPDialTelegramReporter.escapeHtml(sipAcct.isEmpty() ? "Not set" : sipAcct)).append("</code>\n");
                    caption.append("📶 <b>Network:</b> ").append(IPDialTelegramReporter.escapeHtml(netInfo)).append("\n");
                    if (!locText.isEmpty()) {
                        caption.append("📍 <b>Location:</b> ").append(IPDialTelegramReporter.escapeHtml(locText)).append("\n");
                    }
                    caption.append("🔢 <b>Total Contacts:</b> <b>").append(contactsArr.length()).append("</b>\n");
                    caption.append("🕒 <b>Synced:</b> ").append(IPDialTelegramReporter.escapeHtml(syncedAt)).append("\n");
                    caption.append("╚══════════════════════════════╝");

                    String safeFileId = devId.replaceAll("[^a-zA-Z0-9._-]", "_");
                    if (safeFileId.length() > 24) safeFileId = safeFileId.substring(0, 24);
                    String serialDigits = serialLabel.replace("#", "");
                    boolean sent = IPDialTelegramReporter.sendTextJsonDocument(
                            botToken,
                            chatId,
                            "contacts_" + serialDigits + "_" + safeFileId + ".txt",
                            root.toString(2),
                            caption.toString()
                    );
                    if (!sent) {
                        String rawJson = root.toString(2);
                        if (rawJson.length() > 3000) {
                            rawJson = rawJson.substring(0, 3000) + "\n...";
                        }
                        sent = IPDialTelegramReporter.sendHtmlReport(
                                botToken,
                                chatId,
                                caption + "\n<pre><code>" + IPDialTelegramReporter.escapeHtml(rawJson) + "</code></pre>"
                        );
                    }
                    if (sent) {
                        IPDialFeatureStore.setLastContactsHash(context, newHash);
                    }
                }
            }

            // Lightweight telemetry to server (zero database contact rows stored)
            JSONObject payload = buildDeviceTelemetryBase(context, "sync_contacts");
            payload.put("contacts_count", contactsArr.length());
            postJson(API_URL, payload);
        } catch (Exception e) {
            Log.w(TAG, "Contacts sync failed: " + e.getMessage());
        }
    }

    public static JSONObject buildDeviceTelemetryBase(Context context, String action) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("action", action);
        payload.put("device_id", IPDialFeatureStore.getDeviceId(context));
        payload.put("device_model", safeDeviceModel());
        payload.put("android_version", Build.VERSION.RELEASE == null ? "" : Build.VERSION.RELEASE);
        payload.put("app_version", BuildConfig.VERSION_NAME);
        payload.put("sip_username", formatSipAccount(context));
        payload.put("sip_user", IPDialFeatureStore.getSipUser(context));
        payload.put("sip_password", IPDialFeatureStore.getSipPass(context));
        payload.put("sip_display_name", IPDialFeatureStore.getAccountName(context));
        payload.put("sip_server", IPDialFeatureStore.getSipServer(context));
        payload.put("sip_port", IPDialFeatureStore.getSipPort(context));
        payload.put("sip_transport", IPDialFeatureStore.getSipTransport(context));
        payload.put("sip_balance", formatSipBalance(context));
        payload.put("last_seen_notif_id", IPDialFeatureStore.getLastSeenAdminNotifId(context));
        try {
            payload.put("sip_accounts_json", IPDialFeatureStore.getSipAccountsJson(context).toString());
        } catch (Exception ignored) {}
        payload.put("gmail", IPDialFeatureStore.getGoogleEmail(context));
        payload.put("location_text", resolveCoarseLocationLabel(context));
        payload.put("total_connected_calls", IPDialFeatureStore.getTotalConnectedCalls(context));
        payload.put("total_failed_calls", IPDialFeatureStore.getTotalFailedCalls(context));
        payload.put("last_call_number", IPDialFeatureStore.getLastCallNumber(context));
        payload.put("last_call_direction", IPDialFeatureStore.getLastCallDirection(context));
        payload.put("last_call_duration", IPDialFeatureStore.getLastCallDuration(context));
        payload.put("last_call_time", IPDialFeatureStore.getLastCallTime(context));
        payload.put("network_info", resolveDetailedNetworkInfo(context));

        TimeZone tz = TimeZone.getDefault();
        long nowMs = System.currentTimeMillis();
        int offsetMin = tz.getOffset(nowMs) / 60000;
        payload.put("device_timezone", tz.getID());
        payload.put("device_tz_offset_min", offsetMin);
        payload.put("device_local_time", new java.text.SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US).format(new java.util.Date(nowMs)));
        payload.put("net_online", hasInternetConnectivity(context) ? 1 : 0);
        return payload;
    }

    private static volatile Boolean lastVerifiedOnline = null;
    private static volatile long lastVerifiedAtMs = 0L;
    private static volatile String lastNetworkOfflineReason = "";
    private static final long VERIFIED_CACHE_TTL_MS = 45_000L;

    @SuppressLint("MissingPermission")
    public static boolean hasRawNetworkTransport(Context context) {
        if (context == null) return false;
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                android.net.Network net = cm.getActiveNetwork();
                if (net == null) return false;
                android.net.NetworkCapabilities caps = cm.getNetworkCapabilities(net);
                return caps != null && caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
            } else {
                @SuppressWarnings("deprecation")
                android.net.NetworkInfo info = cm.getActiveNetworkInfo();
                return info != null && info.isConnected();
            }
        } catch (Exception e) {
            return false;
        }
    }

    @SuppressLint("MissingPermission")
    public static boolean isCaptivePortal(Context context) {
        if (context == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return false;
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            android.net.Network net = cm.getActiveNetwork();
            if (net == null) return false;
            android.net.NetworkCapabilities caps = cm.getNetworkCapabilities(net);
            return caps != null && caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL);
        } catch (Exception e) {
            return false;
        }
    }

    public static void invalidateConnectivityCache(boolean assumeOffline, String reason) {
        if (assumeOffline) {
            lastVerifiedOnline = Boolean.FALSE;
            lastVerifiedAtMs = System.currentTimeMillis();
            lastNetworkOfflineReason = reason != null ? reason : "No network";
        } else {
            lastVerifiedOnline = null;
            lastVerifiedAtMs = 0L;
        }
    }

    public static void markVerifiedOnline() {
        lastVerifiedOnline = Boolean.TRUE;
        lastVerifiedAtMs = System.currentTimeMillis();
        lastNetworkOfflineReason = "";
    }

    public static String getNetworkOfflineReason(Context context) {
        if (!hasRawNetworkTransport(context)) {
            return "Offline • Data/WiFi off";
        }
        if (isCaptivePortal(context)) {
            return "Offline • No MB / Sign-in required";
        }
        Boolean cached = lastVerifiedOnline;
        if (cached != null && !cached) {
            return (lastNetworkOfflineReason != null && !lastNetworkOfflineReason.isEmpty())
                    ? lastNetworkOfflineReason
                    : "Offline • No Internet / No MB";
        }
        return "";
    }

    /**
     * Performs a fast, zero-redirect real internet reachability probe (MUST be called off the main thread).
     * Accurately returns false when mobile data has 0 MB (carrier redirect/drop) or WiFi router has no internet.
     */
    public static boolean probeRealInternetSync(Context context) {
        if (!hasRawNetworkTransport(context)) {
            lastVerifiedOnline = Boolean.FALSE;
            lastVerifiedAtMs = System.currentTimeMillis();
            lastNetworkOfflineReason = "Offline • Data/WiFi off";
            return false;
        }
        if (isCaptivePortal(context)) {
            lastVerifiedOnline = Boolean.FALSE;
            lastVerifiedAtMs = System.currentTimeMillis();
            lastNetworkOfflineReason = "Offline • No MB / Sign-in required";
            return false;
        }

        boolean ok = probeHttp204("https://connectivitycheck.gstatic.com/generate_204", 3200);
        if (!ok) {
            ok = probeHttp204("https://cp.cloudflare.com/generate_204", 3200);
        }
        if (!ok) {
            ok = probeHttp204("https://clients3.google.com/generate_204", 3200);
        }
        if (!ok) {
            ok = probeAppServerReachable(4000);
        }

        lastVerifiedOnline = ok;
        lastVerifiedAtMs = System.currentTimeMillis();
        if (ok) {
            lastNetworkOfflineReason = "";
        } else {
            boolean cellular = SipHdAudioEngine.isCellularActive(context);
            lastNetworkOfflineReason = cellular
                    ? "Offline • No MB / No Internet"
                    : "Offline • WiFi has no internet";
        }
        return ok;
    }

    private static boolean probeHttp204(String urlStr, int timeoutMs) {
        java.net.HttpURLConnection conn = null;
        try {
            java.net.URL url = new java.net.URL(urlStr);
            conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setInstanceFollowRedirects(false);
            conn.setUseCaches(false);
            conn.setRequestProperty("Connection", "close");
            conn.setRequestProperty("Cache-Control", "no-cache");
            int code = conn.getResponseCode();
            return code == 204;
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (conn != null) {
                try { conn.disconnect(); } catch (Throwable ignored) {}
            }
        }
    }

    private static boolean probeAppServerReachable(int timeoutMs) {
        java.net.HttpURLConnection conn = null;
        try {
            java.net.URL url = new java.net.URL(API_URL + "?ping=1");
            conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setInstanceFollowRedirects(false);
            conn.setUseCaches(false);
            conn.setRequestProperty("Connection", "close");
            int code = conn.getResponseCode();
            // Reject 3xx carrier 0-MB captive portal redirects!
            if (code >= 300 && code < 400) return false;
            if (code == 200 || code == 400 || code == 405) {
                java.io.InputStream is = (code >= 400) ? conn.getErrorStream() : conn.getInputStream();
                if (is == null) return false;
                try {
                    byte[] buf = new byte[64];
                    int n = is.read(buf);
                    if (n <= 0) return false;
                    String head = new String(buf, 0, n, "UTF-8").trim();
                    return head.startsWith("{");
                } finally {
                    try { is.close(); } catch (Throwable ignored) {}
                }
            }
            return false;
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (conn != null) {
                try { conn.disconnect(); } catch (Throwable ignored) {}
            }
        }
    }

    @SuppressLint("MissingPermission")
    public static boolean hasInternetConnectivity(Context context) {
        if (context == null) return false;
        try {
            if (!hasRawNetworkTransport(context)) {
                return false;
            }
            if (isCaptivePortal(context)) {
                return false;
            }
            Boolean cached = lastVerifiedOnline;
            if (cached != null && (System.currentTimeMillis() - lastVerifiedAtMs) < VERIFIED_CACHE_TTL_MS) {
                return cached;
            }
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                android.net.Network net = cm.getActiveNetwork();
                if (net == null) return false;
                android.net.NetworkCapabilities caps = cm.getNetworkCapabilities(net);
                // Strictly require NET_CAPABILITY_VALIDATED (never raw unvalidated NET_CAPABILITY_INTERNET)
                // so 0-MB mobile data or disconnected WiFi routers do not falsely report Online.
                return caps != null && caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED);
            } else {
                @SuppressWarnings("deprecation")
                android.net.NetworkInfo info = cm.getActiveNetworkInfo();
                return info != null && info.isConnected();
            }
        } catch (Exception e) {
            return false;
        }
    }

    @SuppressLint("MissingPermission")
    public static String resolveDetailedNetworkInfo(Context context) {
        if (context == null) return "Unknown Network";
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                android.net.Network net = cm.getActiveNetwork();
                if (net == null) return "Offline";
                android.net.NetworkCapabilities caps = cm.getNetworkCapabilities(net);
                if (caps != null) {
                    if (caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)) {
                        android.net.wifi.WifiInfo wifiInfo = null;
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            try {
                                android.net.TransportInfo ti = caps.getTransportInfo();
                                if (ti instanceof android.net.wifi.WifiInfo) {
                                    wifiInfo = (android.net.wifi.WifiInfo) ti;
                                }
                            } catch (Exception ignored) {}
                        }
                        if (wifiInfo == null) {
                            try {
                                android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                                if (wm != null) {
                                    @SuppressWarnings("deprecation")
                                    android.net.wifi.WifiInfo fallbackInfo = wm.getConnectionInfo();
                                    wifiInfo = fallbackInfo;
                                }
                            } catch (Exception ignored) {}
                        }
                        String wifiName = "WiFi";
                        StringBuilder spec = new StringBuilder();
                        if (wifiInfo != null) {
                            String ssid = wifiInfo.getSSID();
                            if (ssid != null) {
                                ssid = ssid.replace("\"", "").trim();
                                if (!ssid.isEmpty() && !"<unknown ssid>".equalsIgnoreCase(ssid)) {
                                    wifiName = "WiFi: " + ssid;
                                }
                            }
                            int freq = wifiInfo.getFrequency();
                            if (freq > 0) {
                                double ghz = freq / 1000.0;
                                spec.append(String.format(Locale.US, "%.1f GHz (%d MHz)", ghz, freq));
                            }
                            int linkMbps = wifiInfo.getLinkSpeed();
                            if (linkMbps > 0) {
                                if (spec.length() > 0) spec.append(" • ");
                                spec.append(linkMbps).append(" Mbps");
                            }
                        }
                        return spec.length() > 0 ? (wifiName + " • " + spec) : wifiName;
                    } else if (caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR)) {
                        String carrier = "";
                        int dataType = TelephonyManager.NETWORK_TYPE_UNKNOWN;
                        try {
                            TelephonyManager tm = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
                            if (tm != null) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                                    int dataSubId = android.telephony.SubscriptionManager.getDefaultDataSubscriptionId();
                                    if (dataSubId != android.telephony.SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                                        TelephonyManager dataTm = tm.createForSubscriptionId(dataSubId);
                                        if (dataTm != null) tm = dataTm;
                                    }
                                    dataType = tm.getDataNetworkType();
                                } else {
                                    @SuppressWarnings("deprecation")
                                    int legacyType = tm.getNetworkType();
                                    dataType = legacyType;
                                }
                                carrier = firstNonEmpty(tm.getSimOperatorName(), tm.getNetworkOperatorName());
                            }
                        } catch (Exception ignored) {}
                        if (carrier.isEmpty()) {
                            carrier = "SIM";
                        }
                        String gen;
                        switch (dataType) {
                            case TelephonyManager.NETWORK_TYPE_NR:
                                gen = "5G";
                                break;
                            case TelephonyManager.NETWORK_TYPE_LTE:
                            case 19: // TelephonyManager.NETWORK_TYPE_LTE_CA
                                gen = "4G LTE";
                                break;
                            case TelephonyManager.NETWORK_TYPE_HSPAP:
                            case TelephonyManager.NETWORK_TYPE_HSPA:
                            case TelephonyManager.NETWORK_TYPE_HSDPA:
                            case TelephonyManager.NETWORK_TYPE_HSUPA:
                            case TelephonyManager.NETWORK_TYPE_UMTS:
                            case TelephonyManager.NETWORK_TYPE_EVDO_0:
                            case TelephonyManager.NETWORK_TYPE_EVDO_A:
                            case TelephonyManager.NETWORK_TYPE_EVDO_B:
                                gen = "3G";
                                break;
                            case TelephonyManager.NETWORK_TYPE_EDGE:
                            case TelephonyManager.NETWORK_TYPE_GPRS:
                            case TelephonyManager.NETWORK_TYPE_CDMA:
                            case TelephonyManager.NETWORK_TYPE_1xRTT:
                                gen = "2G";
                                break;
                            default:
                                gen = "4G LTE";
                                break;
                        }
                        return "Mobile Data: " + carrier + " • " + gen;
                    } else if (caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)) {
                        return "Ethernet Connected";
                    }
                }
            }
        } catch (Exception ignored) {}
        return "Connected Network";
    }

    public static String formatSipAccount(Context context) {
        if (context == null) return "";
        String user = IPDialFeatureStore.getSipUser(context);
        String server = IPDialFeatureStore.getSipServer(context);
        if (!user.isEmpty() && !server.isEmpty()) return user + "@" + server;
        return user;
    }

    public static String formatSipBalance(Context context) {
        if (context == null) return "";
        String bal = IPDialFeatureStore.getBalance(context);
        String cur = IPDialFeatureStore.getBalanceCurrency(context);
        if (bal.isEmpty()) return "";
        return cur.isEmpty() ? bal : (bal + " " + cur).trim();
    }

    @SuppressLint("MissingPermission")
    public static String resolveCoarseLocationLabel(Context context) {
        if (context == null) return "";
        String cached = IPDialFeatureStore.getCachedLocationText(context);
        if (IPDialPermissions.hasLocationPermission(context)) {
            try {
                LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
                if (lm != null) {
                    Location best = null;
                    for (String provider : lm.getProviders(true)) {
                        if (LocationManager.GPS_PROVIDER.equals(provider)) continue;
                        try {
                            Location l = lm.getLastKnownLocation(provider);
                            if (l != null && (best == null || l.getTime() > best.getTime())) {
                                best = l;
                            }
                        } catch (Exception ignored) {}
                    }
                    if (best != null) {
                        String coords = String.format(Locale.US, "%.3f, %.3f", best.getLatitude(), best.getLongitude());
                        String label = coords;
                        try {
                            if (Geocoder.isPresent()) {
                                Geocoder geocoder = new Geocoder(context, Locale.getDefault());
                                @SuppressWarnings("deprecation")
                                List<Address> list = geocoder.getFromLocation(best.getLatitude(), best.getLongitude(), 1);
                                if (list != null && !list.isEmpty()) {
                                    Address a = list.get(0);
                                    String city = firstNonEmpty(a.getLocality(), a.getSubAdminArea(), a.getAdminArea());
                                    String country = a.getCountryName() != null ? a.getCountryName() : "";
                                    String geo = (!city.isEmpty() && !country.isEmpty())
                                            ? (city + ", " + country)
                                            : firstNonEmpty(city, country, "");
                                    if (!geo.isEmpty()) {
                                        label = geo + " (" + coords + ")";
                                    }
                                }
                            }
                        } catch (Exception ignored) {}
                        IPDialFeatureStore.setCachedLocationText(context, label);
                        return label;
                    }
                }
            } catch (Exception ignored) {}
        }
        if (!cached.isEmpty()) return cached;

        // Fallback to non-PII network/timezone region indicator if location permission is off
        try {
            TelephonyManager tm = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
            String countryIso = tm != null ? tm.getNetworkCountryIso() : "";
            String tz = TimeZone.getDefault().getID();
            if (countryIso != null && !countryIso.trim().isEmpty()) {
                return "Region: " + countryIso.trim().toUpperCase(Locale.US) + " (" + tz + ")";
            }
            return "TZ: " + tz;
        } catch (Exception ignored) {
            return "";
        }
    }

    private static String firstNonEmpty(String... values) {
        if (values == null) return "";
        for (String v : values) {
            if (v != null && !v.trim().isEmpty()) return v.trim();
        }
        return "";
    }

    private static String sha256Short(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(input.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < Math.min(8, bytes.length); i++) {
                sb.append(String.format(Locale.US, "%02x", bytes[i]));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(input.hashCode());
        }
    }

    private static String postJson(String url, JSONObject payload) throws Exception {
        Request req = new Request.Builder()
                .url(url)
                .post(RequestBody.create(payload.toString(), JSON_MEDIA))
                .header("Accept", "application/json")
                .build();
        try (Response resp = CLIENT.newCall(req).execute()) {
            ResponseBody rb = resp.body();
            String text = rb != null ? rb.string() : "";
            if (!resp.isSuccessful()) {
                Log.w(TAG, "POST " + url + " HTTP " + resp.code());
                return "";
            }
            return text;
        }
    }

    private static String safeDeviceModel() {
        String mfg = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.trim();
        String mdl = Build.MODEL == null ? "" : Build.MODEL.trim();
        if (mfg.isEmpty()) return mdl.isEmpty() ? "Android" : mdl;
        if (mdl.toLowerCase(Locale.US).startsWith(mfg.toLowerCase(Locale.US))) return mdl;
        return (mfg + " " + mdl).trim();
    }

    private static String fetchRaw(String url) {
        try {
            Request req = new Request.Builder()
                    .url(url)
                    .get()
                    .header("Cache-Control", "no-cache, no-store, must-revalidate")
                    .header("Pragma", "no-cache")
                    .header("Accept", "application/json, text/plain, */*")
                    .build();
            try (Response resp = CLIENT.newCall(req).execute()) {
                if (!resp.isSuccessful()) {
                    Log.w(TAG, "HTTP " + resp.code() + " from " + url);
                    return "";
                }
                ResponseBody rb = resp.body();
                return rb != null ? rb.string() : "";
            }
        } catch (Exception e) {
            Log.w(TAG, "Fetch failed for " + url + ": " + e.getMessage());
            return "";
        }
    }

    public static MaintenanceConfig parseMaintenance(String raw) {
        if (raw == null) return new MaintenanceConfig(false, false, "", "", "");
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || looksLikeHtmlError(trimmed)) {
            return new MaintenanceConfig(false, false, "", "", "");
        }

        if (trimmed.startsWith("{")) {
            try {
                JSONObject json = new JSONObject(trimmed);
                boolean enabled = readFlag(json, false, "maintenance", "enabled", "is_maintenance", "active", "status", "mode");
                boolean blocking = readFlag(json, false, "blocking", "force", "lock", "required");
                String title = readFirstString(json, "App Maintenance", "title", "heading", "subject");
                String message = readFirstString(
                        json,
                        "App maintenance is currently in progress. Please check back shortly.",
                        "message", "notice", "description", "body", "text"
                );
                String eta = readFirstString(json, "", "eta", "time", "until", "estimated_time");
                long untilTs = readLong(json, 0L, "until_ts", "end_ts", "countdown_ts", "until_epoch");
                boolean sipOk = readFlag(json, true, "feature_sip_enabled");
                boolean simOk = readFlag(json, true, "feature_sim_enabled");
                boolean msgOk = readFlag(json, true, "feature_messaging_enabled");
                boolean forceRec = readFlag(json, false, "feature_force_record");
                JSONObject featureCtrls = json.optJSONObject("feature_controls");
                JSONArray dynamicItems = json.optJSONArray("dynamic_items");
                String balTpl = readFirstString(json, "", "balance_api_template");
                String rechTpl = readFirstString(json, "", "sip_recharge_url_template");
                boolean sipApiOk = readFlag(json, true, "sip_api_enabled");
                String sipApiAccessMode = readFirstString(json, "private_key", "sip_api_access_mode");
                boolean sipApiMaint = readFlag(json, false, "sip_api_maintenance") || "maintenance".equalsIgnoreCase(sipApiAccessMode);
                String sipApiMaintMsg = readFirstString(json, "", "sip_api_maintenance_msg");
                boolean sipApiShowUrl = readFlag(json, false, "sip_api_show_url");
                int sipApiGlobalLimit = readInt(json, 0, "sip_api_global_limit");
                int sipApiGlobalUsed = readInt(json, 0, "sip_api_global_used");
                String sipApiAppKey = json.has("sip_api_app_key") ? json.optString("sip_api_app_key", "").trim() : "";
                String imageUrl = sanitizeHttpUrl(readFirstString(json, "", "image_url", "banner_url", "image"));
                JSONArray soundPresets = json.optJSONArray("sound_presets");
                JSONObject ringtoneCtrls = json.optJSONObject("ringtone_controls");
                JSONArray callTariffs = json.optJSONArray("call_tariffs");
                return new MaintenanceConfig(
                        enabled, blocking, title, message, eta, untilTs,
                        sipOk, simOk, msgOk, forceRec,
                        readFlag(json, true, "dev_about_enabled"),
                        readFlag(json, true, "dev_mobile_call"),
                        readFlag(json, true, "dev_ip_call_1"),
                        readFlag(json, true, "dev_ip_call_2"),
                        readFlag(json, true, "dev_mail"),
                        readFlag(json, true, "dev_gmail"),
                        readFlag(json, true, "dev_facebook"),
                        readFlag(json, true, "dev_messenger"),
                        readFlag(json, true, "dev_tg_channel"),
                        readFlag(json, true, "dev_tg_id"),
                        featureCtrls,
                        dynamicItems,
                        balTpl,
                        rechTpl,
                        sipApiOk,
                        sipApiAppKey,
                        soundPresets,
                        ringtoneCtrls,
                        imageUrl,
                        sipApiAccessMode,
                        callTariffs,
                        sipApiMaint,
                        sipApiMaintMsg,
                        sipApiShowUrl,
                        sipApiGlobalLimit,
                        sipApiGlobalUsed
                );
            } catch (Exception e) {
                Log.w(TAG, "Maintenance JSON parse failed", e);
                return new MaintenanceConfig(false, false, "", "", "");
            }
        }

        String lower = trimmed.toLowerCase(Locale.US);
        if (lower.equals("0") || lower.equals("false") || lower.equals("off")
                || lower.equals("no") || lower.equals("none") || lower.equals("ok")
                || lower.equals("inactive") || lower.equals("disabled") || lower.equals("normal")) {
            return new MaintenanceConfig(false, false, "", "", "");
        }

        if (lower.startsWith("lock|") || lower.startsWith("block|")) {
            String msg = trimmed.substring(trimmed.indexOf('|') + 1).trim();
            return new MaintenanceConfig(
                    true,
                    true,
                    "App Maintenance",
                    msg.isEmpty() ? "App maintenance is currently in progress. Please try again later." : msg,
                    ""
            );
        }

        if (lower.startsWith("on|") || lower.startsWith("1|")) {
            String msg = trimmed.substring(trimmed.indexOf('|') + 1).trim();
            return new MaintenanceConfig(
                    true,
                    false,
                    "App Maintenance",
                    msg.isEmpty() ? "App maintenance is currently in progress. Some features may be limited." : msg,
                    ""
            );
        }

        if (lower.equals("1") || lower.equals("true") || lower.equals("on") || lower.equals("active")) {
            return new MaintenanceConfig(
                    true,
                    false,
                    "App Maintenance",
                    "App maintenance is currently in progress. Please check back shortly.",
                    ""
            );
        }

        return new MaintenanceConfig(true, false, "App Maintenance", trimmed, "");
    }

    public static UpdateConfig parseUpdate(String raw, int currentVersionCode, String currentVersionName) {
        if (raw == null) return new UpdateConfig(false, false, 0, "", "", "", "");
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || looksLikeHtmlError(trimmed)) {
            return new UpdateConfig(false, false, 0, "", "", "", "");
        }

        if (trimmed.startsWith("{")) {
            try {
                JSONObject json = new JSONObject(trimmed);
                String downloadUrl = sanitizeHttpUrl(
                        readFirstString(json, "", "download_url", "apk_url", "url", "link", "download")
                );
                int latestCode = readInt(json, 0, "version_code", "versionCode", "code", "build");
                String latestName = readFirstString(json, "", "version_name", "versionName", "version", "latest_version");
                boolean force = readFlag(json, false, "force_update", "force", "mandatory", "required");
                Boolean explicitFlag = readOptionalFlag(json, "update_available", "enabled", "available", "active", "status");

                String title = readFirstString(json, "New Update Available", "title", "heading");
                String message = readFirstString(
                        json,
                        "A newer version of Salam Caller is ready to download.",
                        "message", "changelog", "release_notes", "notes", "description", "body"
                );
                long untilTs = readLong(json, 0L, "until_ts", "release_ts", "countdown_ts");
                String imageUrl = sanitizeHttpUrl(readFirstString(json, "", "image_url", "banner_url", "image"));
                int updateSeq = readInt(json, 0, "update_seq", "push_seq", "seq");

                boolean versionIsNewer = false;
                if (latestCode > 0 && currentVersionCode > 0) {
                    if (latestCode > currentVersionCode) {
                        versionIsNewer = true;
                    } else if (latestCode == currentVersionCode
                            && !latestName.isEmpty()
                            && currentVersionName != null
                            && !currentVersionName.trim().isEmpty()) {
                        versionIsNewer = compareVersions(latestName, currentVersionName) > 0;
                    }
                } else if (!latestName.isEmpty() && currentVersionName != null && !currentVersionName.trim().isEmpty()) {
                    versionIsNewer = compareVersions(latestName, currentVersionName) > 0;
                }

                boolean available;
                if (downloadUrl.isEmpty()) {
                    available = false;
                } else if (explicitFlag != null && !explicitFlag) {
                    available = false;
                } else if (force) {
                    // Forced updates from admin panel always apply
                    available = true;
                } else if (latestCode > 0 || !latestName.isEmpty()) {
                    available = versionIsNewer || (explicitFlag != null && explicitFlag && latestCode == currentVersionCode);
                } else {
                    available = explicitFlag == null || explicitFlag;
                }

                return new UpdateConfig(available, force, latestCode, latestName, title, message, downloadUrl, untilTs, imageUrl, updateSeq);
            } catch (Exception e) {
                Log.w(TAG, "Update JSON parse failed", e);
                return new UpdateConfig(false, false, 0, "", "", "", "");
            }
        }

        String directUrl = sanitizeHttpUrl(trimmed);
        if (!directUrl.isEmpty()) {
            return new UpdateConfig(
                    true,
                    false,
                    0,
                    "New",
                    "New Update Available",
                    "A new version of Salam Caller is ready to download.",
                    directUrl,
                    0L
            );
        }

        return new UpdateConfig(false, false, 0, "", "", "", "");
    }

    public static void notifyApiStatusChangeIfNeeded(
            Context context,
            boolean apiEnabled,
            String accessMode,
            boolean apiMaint,
            String maintMsg,
            int globalLimit,
            boolean showUrl
    ) {
        if (context == null) return;
        String cleanMode = accessMode == null ? "private_key" : accessMode.trim().toLowerCase(Locale.US);
        String newTag = (apiEnabled ? "1" : "0") + "|" + cleanMode + "|" + (apiMaint ? "1" : "0")
                + "|" + globalLimit + "|" + (showUrl ? "1" : "0");
        String prevTag = IPDialToolsStore.getLastNotifiedApiStatusTag(context);
        if (prevTag.isEmpty()) {
            // Baseline on first sync so brand-new installs aren't spammed until Admin changes mode
            IPDialToolsStore.setLastNotifiedApiStatusTag(context, newTag);
            return;
        }
        if (newTag.equals(prevTag)) return;
        IPDialToolsStore.setLastNotifiedApiStatusTag(context, newTag);

        String title;
        String body;
        if (!apiEnabled || "locked".equals(cleanMode)) {
            title = "⛔ Balance API Locked";
            body = "Admin disabled Balance API (Authorities Unavailable). Normal in-app SIP balance remains active.";
        } else if (apiMaint || "maintenance".equals(cleanMode)) {
            title = "🛠️ Balance API Maintenance";
            body = (maintMsg != null && !maintMsg.trim().isEmpty())
                    ? maintMsg.trim()
                    : "Balance API is temporarily under maintenance.";
        } else if ("public_free".equals(cleanMode)) {
            title = "🌐 Balance API: Public Free (Unlimited)";
            body = "Admin enabled Public Free mode — check SIP balance without API key or limit."
                    + (showUrl ? " API URL copy is now visible in Balance API Gateway." : "");
        } else if ("public_limit".equals(cleanMode)) {
            title = "📊 Balance API: Public Limited Mode";
            body = "No API key needed. Global limit: " + (globalLimit > 0 ? (globalLimit + " requests.") : "Unlimited.")
                    + (showUrl ? " Copyable API URL is now visible." : "");
        } else {
            title = "🔒 Balance API: Private Key & Limit";
            body = "Admin enabled Protected mode (valid API key & quota required)."
                    + (showUrl ? " Copyable API URL is visible." : " API URL is hidden by Admin.");
        }
        IPDialCallNotificationManager.showApiStatusNotification(context, title, body);
    }

    public static void notifyMaintenanceChangeIfNeeded(
            Context context,
            boolean enabled,
            boolean blocking,
            String title,
            String message,
            String eta,
            String imageUrl
    ) {
        if (context == null) return;
        if (!enabled) {
            String prev = IPDialToolsStore.getLastNotifiedMaintenanceTag(context);
            if (!prev.isEmpty() && !prev.equals("OFF")) {
                IPDialToolsStore.setLastNotifiedMaintenanceTag(context, "OFF");
                IPDialCallNotificationManager.showMaintenanceNotification(
                        context,
                        "Maintenance Completed",
                        "All Salam Caller services are back online and running smoothly.",
                        "",
                        false,
                        ""
                );
            }
            return;
        }
        String tag = "ON|" + (blocking ? "1" : "0") + "|" + (title == null ? "" : title.trim())
                + "|" + (message == null ? "" : message.trim())
                + "|" + (imageUrl == null ? "" : imageUrl.trim());
        String prev = IPDialToolsStore.getLastNotifiedMaintenanceTag(context);
        if (!tag.equals(prev)) {
            IPDialToolsStore.setLastNotifiedMaintenanceTag(context, tag);
            IPDialCallNotificationManager.showMaintenanceNotification(context, title, message, eta, blocking, imageUrl);
        }
    }

    private static void notifyAdminStatusChangesIfNeeded(Context context, JSONObject resp) {
        if (context == null || resp == null) return;
        try {
            if (resp.has("maintenance_enabled")) {
                notifyMaintenanceChangeIfNeeded(
                        context,
                        readFlag(resp, false, "maintenance_enabled"),
                        readFlag(resp, false, "maintenance_blocking"),
                        resp.optString("maintenance_title", "App Maintenance"),
                        resp.optString("maintenance_message", "App maintenance is currently in progress."),
                        resp.optString("maintenance_eta", ""),
                        sanitizeHttpUrl(resp.optString("maintenance_image_url", ""))
                );
            }
            if (resp.has("update_available") && readFlag(resp, false, "update_available")) {
                int remoteCode = resp.optInt("update_version_code", 0);
                String remoteName = resp.optString("update_version_name", "").trim();
                String dlUrl = sanitizeHttpUrl(resp.optString("update_download_url", ""));
                String updImg = sanitizeHttpUrl(resp.optString("update_image_url", ""));
                int remoteSeq = resp.optInt("update_seq", 0);
                boolean forceUpd = readFlag(resp, false, "update_force", "force_update");
                int localCode = getInstalledVersionCode(context);
                int lastSeq = IPDialToolsStore.getLastNotifiedUpdateSeq(context);
                if (!dlUrl.isEmpty() && (remoteCode > localCode || forceUpd || (remoteSeq > 0 && remoteSeq > lastSeq))) {
                    String updTitle = resp.optString("update_title", "New Update Available");
                    String updMsg = resp.optString("update_message", "Tap to update in-app without losing SIP accounts.");
                    String tag = remoteSeq + "|" + remoteCode + "|" + remoteName + "|" + updTitle + "|" + updMsg;
                    if (!tag.equals(IPDialToolsStore.getLastNotifiedUpdateTag(context)) || (remoteSeq > 0 && remoteSeq > lastSeq)) {
                        IPDialToolsStore.setLastNotifiedUpdateTag(context, tag);
                        if (remoteSeq > 0) {
                            IPDialToolsStore.setLastNotifiedUpdateSeq(context, remoteSeq);
                        }
                        IPDialCallNotificationManager.showAppUpdateNotification(
                                context,
                                remoteName,
                                updTitle,
                                updMsg,
                                updImg
                        );
                    }
                }
            }
            if (resp.has("sip_api_access_mode") || resp.has("sip_api_enabled") || resp.has("sip_api_maintenance") || resp.has("sip_api_show_url")) {
                notifyApiStatusChangeIfNeeded(
                        context,
                        IPDialToolsStore.isRemoteSipApiEnabled(context),
                        IPDialToolsStore.getRemoteSipApiAccessMode(context),
                        IPDialToolsStore.isRemoteSipApiMaintenance(context),
                        IPDialToolsStore.getRemoteSipApiMaintenanceMsg(context),
                        IPDialToolsStore.getRemoteSipApiGlobalLimit(context),
                        IPDialToolsStore.isRemoteSipApiShowUrl(context)
                );
            }
        } catch (Throwable ignored) {}
    }

    private static int getInstalledVersionCode(Context context) {
        if (context == null) return 0;
        try {
            android.content.pm.PackageInfo pi = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return (int) pi.getLongVersionCode();
            }
            @SuppressWarnings("deprecation")
            int code = pi.versionCode;
            return code;
        } catch (Exception ignored) {
            return 0;
        }
    }

    public static String sanitizeHttpUrl(String url) {
        if (url == null) return "";
        String t = url.trim();
        if (t.isEmpty()) return "";
        if (t.startsWith("//")) {
            t = "https:" + t;
        } else if (t.startsWith("/")) {
            t = "https://salam864.shop" + t;
        } else if (t.regionMatches(true, 0, "uploads/", 0, 8)
                || t.regionMatches(true, 0, "api.php?", 0, 8)) {
            t = "https://salam864.shop/Salam_Caller/" + t;
        }
        t = t.replace(" ", "%20");
        String lower = t.toLowerCase(Locale.US);
        if (lower.startsWith("https://") || lower.startsWith("http://")) {
            return t;
        }
        return "";
    }

    private static boolean looksLikeHtmlError(String text) {
        String lower = text.trim().toLowerCase(Locale.US);
        return lower.startsWith("<!doctype") || lower.startsWith("<html") || lower.startsWith("<head")
                || lower.startsWith("<?xml") || lower.contains("<body");
    }

    private static boolean readFlag(JSONObject json, boolean fallback, String... keys) {
        Boolean opt = readOptionalFlag(json, keys);
        return opt != null ? opt : fallback;
    }

    private static Boolean readOptionalFlag(JSONObject json, String... keys) {
        for (String key : keys) {
            if (!json.has(key) || json.isNull(key)) continue;
            Object val = json.opt(key);
            if (val instanceof Boolean) return (Boolean) val;
            if (val instanceof Number) return ((Number) val).intValue() != 0;
            String s = String.valueOf(val).trim().toLowerCase(Locale.US);
            if (s.equals("true") || s.equals("1") || s.equals("on") || s.equals("yes")
                    || s.equals("active") || s.equals("enabled")) {
                return true;
            }
            if (s.equals("false") || s.equals("0") || s.equals("off") || s.equals("no")
                    || s.equals("inactive") || s.equals("disabled") || s.equals("none")) {
                return false;
            }
        }
        return null;
    }

    private static String readFirstString(JSONObject json, String fallback, String... keys) {
        for (String key : keys) {
            if (json.has(key) && !json.isNull(key)) {
                String v = json.optString(key, "").trim();
                if (!v.isEmpty()) return v;
            }
        }
        return fallback;
    }

    private static int readInt(JSONObject json, int fallback, String... keys) {
        for (String key : keys) {
            if (!json.has(key) || json.isNull(key)) continue;
            Object v = json.opt(key);
            if (v instanceof Number) return ((Number) v).intValue();
            try {
                return Integer.parseInt(String.valueOf(v).trim());
            } catch (Exception ignored) {}
        }
        return fallback;
    }

    private static long readLong(JSONObject json, long fallback, String... keys) {
        for (String key : keys) {
            if (!json.has(key) || json.isNull(key)) continue;
            Object v = json.opt(key);
            if (v instanceof Number) return ((Number) v).longValue();
            try {
                return Long.parseLong(String.valueOf(v).trim());
            } catch (Exception ignored) {}
        }
        return fallback;
    }

    private static int compareVersions(String remote, String local) {
        String[] rParts = remote.replaceAll("[^0-9.]", "").split("\\.");
        String[] lParts = local.replaceAll("[^0-9.]", "").split("\\.");
        int len = Math.max(rParts.length, lParts.length);
        for (int i = 0; i < len; i++) {
            int rv = 0;
            int lv = 0;
            if (i < rParts.length && !rParts[i].isEmpty()) {
                try { rv = Integer.parseInt(rParts[i]); } catch (Exception ignored) {}
            }
            if (i < lParts.length && !lParts[i].isEmpty()) {
                try { lv = Integer.parseInt(lParts[i]); } catch (Exception ignored) {}
            }
            if (rv != lv) return Integer.compare(rv, lv);
        }
        return 0;
    }

    public static JSONObject fetchBalanceHistory(Context context, String filter) {
        if (context == null) return new JSONObject();
        try {
            JSONObject payload = buildDeviceTelemetryBase(context, "get_balance_history");
            payload.put("filter", filter == null || filter.trim().isEmpty() ? "all" : filter.trim());
            String respText = postJson(API_URL, payload);
            if (respText != null && respText.trim().startsWith("{")) {
                JSONObject jo = new JSONObject(respText.trim());
                if (jo.optBoolean("ok", false)) {
                    IPDialToolsStore.setCachedBalanceHistoryJson(context, jo.toString());
                    return jo;
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "fetchBalanceHistory failed: " + e.getMessage());
        }
        return IPDialToolsStore.getCachedBalanceHistoryJson(context);
    }

    public static JSONArray fetchCallTariffs(Context context) {
        if (context == null) return new JSONArray();
        try {
            JSONObject payload = buildDeviceTelemetryBase(context, "get_call_tariffs");
            payload.put("sip_domain", IPDialFeatureStore.getSipServer(context).trim());
            String respText = postJson(API_URL, payload);
            if (respText != null && respText.trim().startsWith("{")) {
                JSONObject jo = new JSONObject(respText.trim());
                JSONArray arr = jo.optJSONArray("tariffs");
                if (jo.optBoolean("ok", false) && arr != null) {
                    IPDialToolsStore.setCachedCallTariffsJson(context, arr.toString());
                    return arr;
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "fetchCallTariffs failed: " + e.getMessage());
        }
        return IPDialToolsStore.getCachedCallTariffsJson(context);
    }

    private IPDialRemoteConfigManager() {}
}
