package com.example;

import android.content.Intent;
import android.os.Build;
import android.telecom.Call;
import android.telecom.InCallService;
import androidx.annotation.RequiresApi;

/**
 * Required Telecom InCallService so Android RoleManager recognizes Salam Caller
 * as an eligible Default Phone App (ROLE_DIALER) on Android 7 through 16.
 */
@RequiresApi(api = Build.VERSION_CODES.M)
public class IPDialInCallService extends InCallService {

    private static volatile Call activeCall = null;

    public static Call getActiveCall() {
        return activeCall;
    }

    public static void disconnectActiveCall() {
        Call c = activeCall;
        if (c != null) {
            try {
                c.disconnect();
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void onCallAdded(Call call) {
        super.onCallAdded(call);
        activeCall = call;
        try {
            Intent launch = new Intent(this, MainActivity.class);
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(launch);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onCallRemoved(Call call) {
        super.onCallRemoved(call);
        if (activeCall == call) {
            activeCall = null;
        }
    }
}
