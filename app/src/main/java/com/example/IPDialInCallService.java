package com.example;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.InCallService;
import android.telecom.PhoneAccountHandle;
import android.telecom.VideoProfile;
import android.util.Log;

import androidx.annotation.RequiresApi;

/**
 * Full Telecom InCallService handling incoming & outgoing SIM carrier calls when
 * Salam Caller is set as the device's Default Phone App (ROLE_DIALER).
 */
@RequiresApi(api = Build.VERSION_CODES.M)
public class IPDialInCallService extends InCallService {

    private static final String TAG = "SALAM_INCALL_SVC";
    public static final String ACTION_TELECOM_CALL_CHANGED = "com.example.ACTION_TELECOM_CALL_CHANGED";

    public static final String EXTRA_ACTIVE = "extra_active";
    public static final String EXTRA_STATE = "extra_state";
    public static final String EXTRA_NUMBER = "extra_number";
    public static final String EXTRA_NAME = "extra_name";
    public static final String EXTRA_CONNECTED_SINCE = "extra_connected_since";
    public static final String EXTRA_MUTED = "extra_muted";
    public static final String EXTRA_SPEAKER = "extra_speaker";
    public static final String EXTRA_ON_HOLD = "extra_on_hold";
    public static final String EXTRA_BT_AVAILABLE = "extra_bt_available";
    public static final String EXTRA_BT_ACTIVE = "extra_bt_active";
    public static final String EXTRA_BT_NAME = "extra_bt_name";

    public static class TelecomCallSnapshot {
        public final boolean active;
        public final int state;
        public final String number;
        public final String name;
        public final long connectedSinceMs;
        public final boolean muted;
        public final boolean speaker;
        public final boolean onHold;
        public final boolean btAvailable;
        public final boolean btActive;
        public final String btName;

        public TelecomCallSnapshot(
                boolean active,
                int state,
                String number,
                String name,
                long connectedSinceMs,
                boolean muted,
                boolean speaker,
                boolean onHold,
                boolean btAvailable,
                boolean btActive,
                String btName
        ) {
            this.active = active;
            this.state = state;
            this.number = number == null ? "" : number;
            this.name = name == null ? "" : name;
            this.connectedSinceMs = connectedSinceMs;
            this.muted = muted;
            this.speaker = speaker;
            this.onHold = onHold;
            this.btAvailable = btAvailable;
            this.btActive = btActive;
            this.btName = btName == null ? "" : btName;
        }
    }

    private static volatile IPDialInCallService instance = null;
    private static volatile Call activeCall = null;
    private static volatile int currentCallState = Call.STATE_DISCONNECTED;
    private static volatile String currentNumber = "";
    private static volatile String currentName = "";
    private static volatile long connectedSinceMs = 0L;
    private static volatile boolean currentMuted = false;
    private static volatile boolean currentSpeaker = false;
    private static volatile boolean currentBtAvailable = false;
    private static volatile boolean currentBtActive = false;
    private static volatile String currentBtName = "";
    private static volatile long rejectedByUserAtMs = 0L;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final Call.Callback callCallback = new Call.Callback() {
        @Override
        public void onStateChanged(Call call, int state) {
            handleCallUpdate(call, state);
        }

        @Override
        public void onDetailsChanged(Call call, Call.Details details) {
            handleCallUpdate(call, getCallStateCompat(call));
        }

        @Override
        public void onCallDestroyed(Call call) {
            cleanupCall(call);
        }
    };

    public static Call getActiveCall() {
        return activeCall;
    }

    public static boolean hasActiveCall() {
        Call c = activeCall;
        return c != null && currentCallState != Call.STATE_DISCONNECTED;
    }

    public static boolean wasRecentlyRejectedByUser() {
        return (System.currentTimeMillis() - rejectedByUserAtMs) < 5000L;
    }

    public static TelecomCallSnapshot getSnapshot() {
        Call c = activeCall;
        int st = c != null ? currentCallState : Call.STATE_DISCONNECTED;
        boolean act = c != null && st != Call.STATE_DISCONNECTED;
        return new TelecomCallSnapshot(
                act,
                st,
                currentNumber,
                currentName,
                connectedSinceMs,
                currentMuted,
                currentSpeaker,
                st == Call.STATE_HOLDING,
                currentBtAvailable,
                currentBtActive,
                currentBtName
        );
    }

    public static void answerActiveCall(Context ctx) {
        if (ctx != null) {
            IPDialSoundManager.stopAll();
            IPDialCallNotificationManager.cancelIncomingSimCallNotification(ctx);
        }
        Call c = activeCall;
        if (c != null) {
            try {
                c.answer(VideoProfile.STATE_AUDIO_ONLY);
            } catch (Exception e) {
                Log.w(TAG, "Failed to answer Telecom call", e);
            }
        }
    }

    public static void rejectActiveCall(Context ctx) {
        rejectedByUserAtMs = System.currentTimeMillis();
        if (ctx != null) {
            IPDialSoundManager.stopAll();
            IPDialCallNotificationManager.cancelIncomingSimCallNotification(ctx);
            IPDialCallNotificationManager.cancelOngoingCallNotification(ctx);
        }
        Call c = activeCall;
        if (c != null) {
            try {
                if (getCallStateCompat(c) == Call.STATE_RINGING) {
                    c.reject(false, null);
                } else {
                    c.disconnect();
                }
            } catch (Exception e) {
                try { c.disconnect(); } catch (Exception ignored) {}
            }
        }
    }

    public static void disconnectActiveCall() {
        Call c = activeCall;
        if (c != null) {
            try {
                c.disconnect();
            } catch (Exception ignored) {}
        }
    }

    public static void toggleHoldActiveCall() {
        Call c = activeCall;
        if (c == null) return;
        try {
            if (getCallStateCompat(c) == Call.STATE_HOLDING) {
                c.unhold();
            } else {
                c.hold();
            }
        } catch (Exception ignored) {}
    }

    public static void setCallMuted(boolean muted) {
        currentMuted = muted;
        IPDialInCallService svc = instance;
        if (svc != null) {
            try {
                svc.setMuted(muted);
                svc.refreshOngoingNotificationAndBroadcast();
            } catch (Exception ignored) {}
        }
    }

    @SuppressWarnings("deprecation")
    public static void setCallSpeaker(boolean speaker) {
        currentSpeaker = speaker;
        IPDialInCallService svc = instance;
        if (svc != null) {
            try {
                svc.setAudioRoute(speaker
                        ? CallAudioState.ROUTE_SPEAKER
                        : CallAudioState.ROUTE_WIRED_OR_EARPIECE);
                svc.refreshOngoingNotificationAndBroadcast();
            } catch (Exception ignored) {}
        }
    }

    @SuppressWarnings("deprecation")
    public static void setCallBluetooth(boolean enable) {
        currentBtActive = enable;
        if (enable) currentSpeaker = false;
        IPDialInCallService svc = instance;
        if (svc != null) {
            try {
                svc.setAudioRoute(enable
                        ? CallAudioState.ROUTE_BLUETOOTH
                        : CallAudioState.ROUTE_WIRED_OR_EARPIECE);
                svc.refreshOngoingNotificationAndBroadcast();
            } catch (Exception ignored) {}
        }
    }

    public static void sendDtmfTone(char digit) {
        Call c = activeCall;
        if (c == null) return;
        try {
            c.playDtmfTone(digit);
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                try { c.stopDtmfTone(); } catch (Exception ignored) {}
            }, 140L);
        } catch (Exception ignored) {}
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
    }

    @Override
    public void onDestroy() {
        if (instance == this) instance = null;
        super.onDestroy();
    }

    @Override
    public void onCallAdded(Call call) {
        super.onCallAdded(call);
        if (call == null) return;

        // Do not hijack self-managed SIP ConnectionService calls if ever forwarded
        if (isSelfManagedSipCall(call)) {
            return;
        }

        Call prev = activeCall;
        if (prev != null && prev != call) {
            try { prev.unregisterCallback(callCallback); } catch (Exception ignored) {}
        }

        activeCall = call;
        connectedSinceMs = 0L;
        rejectedByUserAtMs = 0L;
        try {
            call.registerCallback(callCallback, mainHandler);
        } catch (Exception ignored) {
            call.registerCallback(callCallback);
        }

        handleCallUpdate(call, getCallStateCompat(call));
    }

    @Override
    public void onCallRemoved(Call call) {
        super.onCallRemoved(call);
        cleanupCall(call);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onCallAudioStateChanged(CallAudioState audioState) {
        super.onCallAudioStateChanged(audioState);
        if (audioState == null) return;
        currentMuted = audioState.isMuted();
        int route = audioState.getRoute();
        currentSpeaker = (route == CallAudioState.ROUTE_SPEAKER);
        currentBtActive = (route == CallAudioState.ROUTE_BLUETOOTH);
        boolean btAvail = (audioState.getSupportedRouteMask() & CallAudioState.ROUTE_BLUETOOTH) != 0
                || IPDialCore.isBluetoothHeadsetConnected(this);
        currentBtAvailable = btAvail;
        currentBtName = btAvail ? IPDialCore.getConnectedBluetoothName(this) : "";
        refreshOngoingNotificationAndBroadcast();
    }

    private boolean isSelfManagedSipCall(Call call) {
        try {
            Call.Details d = call.getDetails();
            if (d == null) return false;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    (d.getCallProperties() & Call.Details.PROPERTY_SELF_MANAGED) != 0) {
                return true;
            }
            PhoneAccountHandle pah = d.getAccountHandle();
            if (pah != null && getPackageName().equals(pah.getComponentName().getPackageName())) {
                return true;
            }
            Uri h = d.getHandle();
            if (h != null && "sip".equalsIgnoreCase(h.getScheme())) {
                return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    @SuppressWarnings("deprecation")
    private static int getCallStateCompat(Call call) {
        if (call == null) return Call.STATE_DISCONNECTED;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                return call.getDetails().getState();
            } catch (Exception ignored) {}
        }
        return call.getState();
    }

    private void handleCallUpdate(Call call, int state) {
        if (call == null || activeCall != call) return;
        currentCallState = state;
        extractCallerInfo(call);

        if (state == Call.STATE_RINGING) {
            connectedSinceMs = 0L;
            IPDialBackgroundService.startCallForeground(this);
            try {
                IPDialSoundManager.startIncomingRingtone(this);
            } catch (Exception ignored) {}
            IPDialCallNotificationManager.showIncomingSimCallNotification(this, currentNumber, currentName);
            launchMainCallScreen("OPEN_SIM_CALL");
        } else if (state == Call.STATE_DIALING
                || state == Call.STATE_CONNECTING
                || state == Call.STATE_SELECT_PHONE_ACCOUNT
                || state == Call.STATE_ACTIVE
                || state == Call.STATE_HOLDING) {
            IPDialSoundManager.stopAll();
            IPDialCallNotificationManager.cancelIncomingSimCallNotification(this);
            if (state == Call.STATE_ACTIVE && connectedSinceMs <= 0L) {
                connectedSinceMs = System.currentTimeMillis();
            }
            IPDialBackgroundService.startCallForeground(this);
            showOngoingSimNotification(state);
            if (state == Call.STATE_DIALING || state == Call.STATE_CONNECTING || state == Call.STATE_ACTIVE) {
                launchMainCallScreen("OPEN_SIM_CALL");
            }
        } else if (state == Call.STATE_DISCONNECTED || state == Call.STATE_DISCONNECTING) {
            if (state == Call.STATE_DISCONNECTED) {
                cleanupCall(call);
                return;
            }
        }
        broadcastTelecomState();
    }

    private void cleanupCall(Call call) {
        if (call != null) {
            try { call.unregisterCallback(callCallback); } catch (Exception ignored) {}
        }
        if (activeCall == call || activeCall == null) {
            activeCall = null;
            currentCallState = Call.STATE_DISCONNECTED;
            currentNumber = "";
            currentName = "";
            connectedSinceMs = 0L;
            currentMuted = false;
            currentSpeaker = false;
            currentBtActive = false;
            IPDialSoundManager.stopAll();
            IPDialCallNotificationManager.cancelIncomingSimCallNotification(this);
            IPDialCallNotificationManager.cancelOngoingCallNotification(this);
            IPDialBackgroundService.stopCallForeground(this);
            broadcastTelecomState();
        }
    }

    private void extractCallerInfo(Call call) {
        try {
            Call.Details d = call.getDetails();
            if (d == null) return;
            Uri handle = d.getHandle();
            String num = handle != null ? handle.getSchemeSpecificPart() : "";
            if ((num == null || num.trim().isEmpty()) && d.getGatewayInfo() != null && d.getGatewayInfo().getOriginalAddress() != null) {
                num = d.getGatewayInfo().getOriginalAddress().getSchemeSpecificPart();
            }
            if (num != null && !IPDialContactReader.isPlaceholderUnknown(num)) {
                currentNumber = num.trim();
            }

            String name = "";
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try {
                    CharSequence cdn = d.getContactDisplayName();
                    if (cdn != null) name = cdn.toString().trim();
                } catch (Exception ignored) {}
            }
            if (name.isEmpty() && d.getCallerDisplayName() != null) {
                name = d.getCallerDisplayName().trim();
            }
            name = IPDialContactReader.sanitizeName(name);
            if (name.isEmpty() && !currentNumber.isEmpty()) {
                name = IPDialContactReader.lookupContactName(this, currentNumber);
            }
            if (!name.isEmpty()) {
                currentName = name;
            }
        } catch (Exception ignored) {}
    }

    private void showOngoingSimNotification(int state) {
        String statusText;
        boolean connected = (state == Call.STATE_ACTIVE || state == Call.STATE_HOLDING);
        if (state == Call.STATE_HOLDING) {
            statusText = "On Hold";
        } else if (state == Call.STATE_ACTIVE) {
            statusText = "Connected";
        } else if (state == Call.STATE_DIALING) {
            statusText = "Dialing via SIM...";
        } else {
            statusText = "Connecting...";
        }
        IPDialCallNotificationManager.showOngoingCallNotification(
                this,
                currentNumber,
                currentName,
                statusText,
                connected,
                connectedSinceMs,
                currentMuted,
                currentSpeaker,
                false,
                true
        );
    }

    private void refreshOngoingNotificationAndBroadcast() {
        Call c = activeCall;
        if (c != null) {
            int st = currentCallState;
            if (st == Call.STATE_DIALING || st == Call.STATE_CONNECTING || st == Call.STATE_ACTIVE || st == Call.STATE_HOLDING) {
                showOngoingSimNotification(st);
            }
        }
        broadcastTelecomState();
    }

    private void launchMainCallScreen(String actionExtra) {
        try {
            Intent launch = new Intent(this, MainActivity.class);
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            launch.putExtra("incoming_action", actionExtra);
            if (!currentNumber.isEmpty()) {
                launch.putExtra("caller", currentNumber);
            }
            startActivity(launch);
        } catch (Exception ignored) {}
    }

    private void broadcastTelecomState() {
        try {
            TelecomCallSnapshot snap = getSnapshot();
            Intent b = new Intent(ACTION_TELECOM_CALL_CHANGED);
            b.setPackage(getPackageName());
            b.putExtra(EXTRA_ACTIVE, snap.active);
            b.putExtra(EXTRA_STATE, snap.state);
            b.putExtra(EXTRA_NUMBER, snap.number);
            b.putExtra(EXTRA_NAME, snap.name);
            b.putExtra(EXTRA_CONNECTED_SINCE, snap.connectedSinceMs);
            b.putExtra(EXTRA_MUTED, snap.muted);
            b.putExtra(EXTRA_SPEAKER, snap.speaker);
            b.putExtra(EXTRA_ON_HOLD, snap.onHold);
            b.putExtra(EXTRA_BT_AVAILABLE, snap.btAvailable);
            b.putExtra(EXTRA_BT_ACTIVE, snap.btActive);
            b.putExtra(EXTRA_BT_NAME, snap.btName);
            sendBroadcast(b);
        } catch (Exception ignored) {}
    }
}
