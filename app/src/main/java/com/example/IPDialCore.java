package com.example;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.telecom.PhoneAccount;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import java.util.ArrayList;
import java.util.List;

public class IPDialCore {

    public static class SimSlotInfo {
        public final int slotIndex;
        public final String label;
        public final String customName;
        public final String carrier;
        public final String phoneNumber;
        public final PhoneAccountHandle handle;

        public SimSlotInfo(int slotIndex, String label, String customName, String carrier, String phoneNumber, PhoneAccountHandle handle) {
            this.slotIndex = slotIndex;
            this.label = label;
            this.customName = customName == null ? "" : customName.trim();
            this.carrier = carrier == null ? "Ready" : carrier.trim();
            this.phoneNumber = phoneNumber == null ? "" : phoneNumber.trim();
            this.handle = handle;
        }

        public String displayTitle() {
            return customName.isEmpty() ? label : customName;
        }

        public String displaySubtitle() {
            if (!phoneNumber.isEmpty() && !carrier.equals("Ready")) {
                return carrier + " • " + phoneNumber;
            }
            if (!phoneNumber.isEmpty()) {
                return phoneNumber;
            }
            return carrier;
        }
    }

    private static SipEngine engine;

    public static void start(Context context) {
        try {
            if (engine == null) {
                engine = SipEngine.get(context);
            }
            engine.start();
            registerSelfManagedPhoneAccount(context);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static SipEngine sip(Context context) {
        if (engine == null) {
            engine = SipEngine.get(context);
        }
        return engine;
    }

    public static void setSpeakerAudioEnabled(Context context, boolean enabled) {
        if (context == null) return;
        try {
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            am.setMode(AudioManager.MODE_IN_COMMUNICATION);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (enabled) {
                    List<AudioDeviceInfo> devices = am.getAvailableCommunicationDevices();
                    for (AudioDeviceInfo dev : devices) {
                        if (dev.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
                            am.setCommunicationDevice(dev);
                            break;
                        }
                    }
                } else {
                    am.clearCommunicationDevice();
                }
            }
            @SuppressWarnings("deprecation")
            boolean ignored = false;
            am.setSpeakerphoneOn(enabled);
        } catch (Exception ignored) {}
    }

    public static void registerSelfManagedPhoneAccount(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        try {
            TelecomManager tm = (TelecomManager) context.getSystemService(Context.TELECOM_SERVICE);
            if (tm == null) return;
            ComponentName cn = new ComponentName(context, IPDialConnectionService.class);
            PhoneAccountHandle handle = new PhoneAccountHandle(cn, "SALAM_SIP_ACCOUNT");
            PhoneAccount account = PhoneAccount.builder(handle, "Salam SIP VoIP")
                    .setCapabilities(PhoneAccount.CAPABILITY_SELF_MANAGED)
                    .addSupportedUriScheme(PhoneAccount.SCHEME_SIP)
                    .build();
            tm.registerPhoneAccount(account);
        } catch (Exception ignored) {}
    }

    public static List<SimSlotInfo> getSimSlots(Context context) {
        ArrayList<SimSlotInfo> result = new ArrayList<>();
        List<PhoneAccountHandle> handles = new ArrayList<>();
        List<SubscriptionInfo> subs = new ArrayList<>();

        try {
            TelecomManager tm = (TelecomManager) context.getSystemService(Context.TELECOM_SERVICE);
            if (tm != null && (Build.VERSION.SDK_INT < 23 ||
                    context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED)) {
                List<PhoneAccountHandle> raw = tm.getCallCapablePhoneAccounts();
                if (raw != null) {
                    for (PhoneAccountHandle h : raw) {
                        if (!context.getPackageName().equals(h.getComponentName().getPackageName())) {
                            handles.add(h);
                        }
                    }
                }
            }
        } catch (Exception ignored) {}

        SubscriptionManager sm = null;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1 &&
                    (Build.VERSION.SDK_INT < 23 ||
                     context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED)) {
                sm = (SubscriptionManager) context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE);
                if (sm != null) {
                    List<SubscriptionInfo> active = sm.getActiveSubscriptionInfoList();
                    if (active != null) subs.addAll(active);
                }
            }
        } catch (Exception ignored) {}

        for (int i = 0; i < 2; i++) {
            PhoneAccountHandle h = i < handles.size() ? handles.get(i) : null;
            String carrier = "Ready";
            String number = "";
            SubscriptionInfo matched = null;

            for (SubscriptionInfo sub : subs) {
                if (sub.getSimSlotIndex() == i) {
                    matched = sub;
                    break;
                }
            }
            if (matched == null && i < subs.size()) {
                matched = subs.get(i);
            }
            if (matched != null) {
                CharSequence cn = matched.getCarrierName();
                if (cn != null && cn.length() > 0) {
                    carrier = cn.toString();
                } else {
                    CharSequence dn = matched.getDisplayName();
                    if (dn != null && dn.length() > 0) carrier = dn.toString();
                }
                number = extractSubNumber(sm, matched);
            }

            String customName = IPDialFeatureStore.getCustomSimName(context, i);
            result.add(new SimSlotInfo(i, "SIM " + (i + 1), customName, carrier, number, h));
        }
        return result;
    }

    @SuppressWarnings("deprecation")
    private static String extractSubNumber(SubscriptionManager sm, SubscriptionInfo sub) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && sm != null) {
                String n = sm.getPhoneNumber(sub.getSubscriptionId());
                if (n != null && !n.trim().isEmpty()) return n.trim();
            }
            String n = sub.getNumber();
            return n != null ? n.trim() : "";
        } catch (Exception ignored) {
            return "";
        }
    }

    public static int getSubscriptionIdForSlot(Context context, int slotIndex) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1 &&
                    (Build.VERSION.SDK_INT < 23 ||
                     context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED)) {
                SubscriptionManager sm = (SubscriptionManager) context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE);
                if (sm != null) {
                    List<SubscriptionInfo> active = sm.getActiveSubscriptionInfoList();
                    if (active != null && !active.isEmpty()) {
                        for (SubscriptionInfo sub : active) {
                            if (sub.getSimSlotIndex() == slotIndex) {
                                return sub.getSubscriptionId();
                            }
                        }
                        if (slotIndex >= 0 && slotIndex < active.size()) {
                            return active.get(slotIndex).getSubscriptionId();
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return -1;
    }

    public static void placeSimCall(Context context, String number, int simSlot) throws Exception {
        if (number == null || number.trim().isEmpty()) {
            throw new Exception("Phone number is empty");
        }
        if (Build.VERSION.SDK_INT >= 23 &&
                context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            throw new Exception("CALL_PHONE permission is required");
        }

        String channelCode = simSlot == 0 ? IPDialFeatureStore.CHANNEL_SIM1 : IPDialFeatureStore.CHANNEL_SIM2;
        String channelDisplay = "SIM " + (simSlot + 1);
        String customSim = IPDialFeatureStore.getCustomSimName(context, simSlot);
        if (!customSim.isEmpty()) {
            channelDisplay = customSim;
        }
        String contactName = IPDialContactReader.lookupContactName(context, number);

        IPDialFeatureStore.setLastChannelForNumber(context, number, channelCode);
        IPDialFeatureStore.addCallHistory(context, "SIM " + (simSlot + 1), "Outgoing", number, contactName, 0L, true);
        IPDialBackgroundService.markOutgoingSimCall(number, contactName, channelDisplay);
        IPDialBackgroundService.start(context);

        Uri uri = Uri.fromParts("tel", number.trim(), null);
        List<SimSlotInfo> slots = getSimSlots(context);
        PhoneAccountHandle selectedHandle = (simSlot >= 0 && simSlot < slots.size()) ? slots.get(simSlot).handle : null;

        TelecomManager tm = (TelecomManager) context.getSystemService(Context.TELECOM_SERVICE);
        if (tm != null && selectedHandle != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Bundle extras = new Bundle();
            extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, selectedHandle);
            tm.placeCall(uri, extras);
            return;
        }

        Intent callIntent = new Intent(Intent.ACTION_CALL, uri);
        callIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        callIntent.putExtra("simSlot", simSlot);
        callIntent.putExtra("com.android.phone.extra.slot", simSlot);
        callIntent.putExtra("simnum", simSlot);
        if (selectedHandle != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            callIntent.putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, selectedHandle);
        }
        context.startActivity(callIntent);
    }

    public static void placeSipCall(Context context, String number) throws Exception {
        SipEngine sipEngine = sip(context);
        if (!sipEngine.isRegistered()) {
            throw new Exception("SIP account is not registered");
        }
        IPDialFeatureStore.setLastChannelForNumber(context, number, IPDialFeatureStore.CHANNEL_SIP);
        sipEngine.call(number);
    }
}
