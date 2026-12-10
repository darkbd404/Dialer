package com.example;

import android.Manifest;
import android.app.Activity;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.telecom.TelecomManager;
import java.util.ArrayList;

public class IPDialPermissions {

    public static final int REQUEST = 7001;

    public static String[] requiredPermissions() {
        ArrayList<String> list = new ArrayList<>();
        list.add(Manifest.permission.READ_PHONE_STATE);
        list.add(Manifest.permission.READ_CALL_LOG);
        list.add(Manifest.permission.CALL_PHONE);
        list.add(Manifest.permission.READ_CONTACTS);
        list.add(Manifest.permission.WRITE_CONTACTS);
        list.add(Manifest.permission.SEND_SMS);
        list.add(Manifest.permission.READ_SMS);
        list.add(Manifest.permission.RECORD_AUDIO);
        list.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        list.add(Manifest.permission.ACCESS_FINE_LOCATION);
        if (Build.VERSION.SDK_INT >= 31) {
            list.add(Manifest.permission.BLUETOOTH_CONNECT);
        }
        if (Build.VERSION.SDK_INT >= 33) {
            list.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        return list.toArray(new String[0]);
    }

    public static boolean hasPermission(Context c, String perm) {
        if (Build.VERSION.SDK_INT < 23) return true;
        return c.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean hasPhonePermissions(Context c) {
        return hasPermission(c, Manifest.permission.READ_PHONE_STATE)
                && hasPermission(c, Manifest.permission.CALL_PHONE);
    }

    public static boolean hasCallLogPermission(Context c) {
        return hasPermission(c, Manifest.permission.READ_CALL_LOG);
    }

    public static boolean hasContactsPermission(Context c) {
        return hasPermission(c, Manifest.permission.READ_CONTACTS);
    }

    public static boolean hasWriteContactsPermission(Context c) {
        return hasPermission(c, Manifest.permission.WRITE_CONTACTS);
    }

    public static boolean hasSmsPermission(Context c) {
        return hasPermission(c, Manifest.permission.SEND_SMS);
    }

    public static boolean hasReadSmsPermission(Context c) {
        return hasPermission(c, Manifest.permission.READ_SMS);
    }

    public static boolean hasAudioPermission(Context c) {
        return hasPermission(c, Manifest.permission.RECORD_AUDIO);
    }

    public static boolean hasLocationPermission(Context c) {
        return hasPermission(c, Manifest.permission.ACCESS_FINE_LOCATION)
                || hasPermission(c, Manifest.permission.ACCESS_COARSE_LOCATION);
    }

    public static boolean hasNotificationPermission(Context c) {
        if (Build.VERSION.SDK_INT < 33) return true;
        return hasPermission(c, Manifest.permission.POST_NOTIFICATIONS);
    }

    public static boolean hasBluetoothPermission(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        return hasPermission(c, Manifest.permission.BLUETOOTH_CONNECT);
    }

    public static void request(Activity activity) {
        if (Build.VERSION.SDK_INT < 23) return;
        ArrayList<String> missing = new ArrayList<>();
        for (String p : requiredPermissions()) {
            if (activity.checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) {
                missing.add(p);
            }
        }
        if (!missing.isEmpty()) {
            activity.requestPermissions(missing.toArray(new String[0]), REQUEST);
        }
    }

    public static boolean isDefaultDialer(Context c) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                RoleManager rm = (RoleManager) c.getSystemService(Context.ROLE_SERVICE);
                if (rm != null && rm.isRoleHeld(RoleManager.ROLE_DIALER)) {
                    return true;
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                TelecomManager tm = (TelecomManager) c.getSystemService(Context.TELECOM_SERVICE);
                return tm != null && c.getPackageName().equals(tm.getDefaultDialerPackage());
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    public static Intent createDefaultDialerIntent(Context c) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                RoleManager rm = (RoleManager) c.getSystemService(Context.ROLE_SERVICE);
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                    return rm.createRequestRoleIntent(RoleManager.ROLE_DIALER);
                }
            }
        } catch (Exception ignored) {
        }
        try {
            Intent intent = new Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER);
            intent.putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, c.getPackageName());
            if (intent.resolveActivity(c.getPackageManager()) != null) {
                return intent;
            }
        } catch (Exception ignored) {
        }
        return new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS);
    }

    public static boolean isIgnoringBatteryOptimizations(Context c) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true;
        try {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
        } catch (Exception e) {
            return false;
        }
    }

    public static Intent createBatteryOptimizationIntent(Context c) {
        Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
        intent.setData(Uri.parse("package:" + c.getPackageName()));
        return intent;
    }
}
