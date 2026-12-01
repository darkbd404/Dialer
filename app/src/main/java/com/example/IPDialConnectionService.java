package com.example;

import android.net.Uri;
import android.os.Build;
import android.telecom.Connection;
import android.telecom.ConnectionRequest;
import android.telecom.ConnectionService;
import android.telecom.DisconnectCause;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import androidx.annotation.RequiresApi;

@RequiresApi(api = Build.VERSION_CODES.O)
public class IPDialConnectionService extends ConnectionService {

    public static class SipConnection extends Connection {
        private final SipEngine engine;

        public SipConnection(SipEngine engine) {
            this.engine = engine;
            setConnectionProperties(PROPERTY_SELF_MANAGED);
            setAudioModeIsVoip(true);
        }

        @Override
        public void onAnswer() {
            setActive();
            if (engine != null) engine.answer();
        }

        @Override
        public void onReject() {
            setDisconnected(new DisconnectCause(DisconnectCause.REJECTED));
            destroy();
            if (engine != null) engine.reject();
        }

        @Override
        public void onDisconnect() {
            setDisconnected(new DisconnectCause(DisconnectCause.LOCAL));
            destroy();
            if (engine != null) engine.hangup();
        }

        @Override
        public void onHold() {
            setOnHold();
            if (engine != null) engine.setMute(true);
        }

        @Override
        public void onUnhold() {
            setActive();
            if (engine != null) engine.setMute(false);
        }

        @Override
        public void onPlayDtmfTone(char c) {
            if (engine != null) engine.sendDtmf(c);
        }
    }

    @Override
    public Connection onCreateOutgoingConnection(PhoneAccountHandle connectionManagerPhoneAccount,
                                                 ConnectionRequest request) {
        SipConnection conn = new SipConnection(IPDialCore.sip(this));
        Uri addr = request != null ? request.getAddress() : null;
        if (addr != null) {
            conn.setAddress(addr, TelecomManager.PRESENTATION_ALLOWED);
        }
        conn.setDialing();
        return conn;
    }

    @Override
    public Connection onCreateIncomingConnection(PhoneAccountHandle connectionManagerPhoneAccount,
                                                 ConnectionRequest request) {
        SipConnection conn = new SipConnection(IPDialCore.sip(this));
        Uri addr = request != null ? request.getAddress() : null;
        if (addr != null) {
            conn.setAddress(addr, TelecomManager.PRESENTATION_ALLOWED);
        }
        conn.setRinging();
        return conn;
    }
}
