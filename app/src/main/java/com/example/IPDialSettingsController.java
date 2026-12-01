package com.example;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;

public final class IPDialSettingsController {

    public interface ChoiceListener {
        void onSelected(String value);
    }

    public static void showTheme(Activity a, final ChoiceListener l) {
        final String[] items = {"System", "Dark", "Light"};
        show(a, "Select App Theme", items, IPDialFeatureStore.getTheme(a), l);
    }

    public static void showDefaultChannel(Activity a, final ChoiceListener l) {
        final String[] items = {
            IPDialFeatureStore.CHANNEL_ASK,
            IPDialFeatureStore.CHANNEL_SIM1,
            IPDialFeatureStore.CHANNEL_SIM2,
            IPDialFeatureStore.CHANNEL_SIP
        };
        show(a, "Default Call Channel", items, IPDialFeatureStore.getDefaultChannel(a), l);
    }

    public static void showAutoRecord(Activity a, final ChoiceListener l) {
        final String[] items = {"Off", "On"};
        show(a, "Auto Call Record (With Disclosure)", items,
                IPDialFeatureStore.isAutoRecord(a) ? "On" : "Off", l);
    }

    public static void showBackground(Activity a, final ChoiceListener l) {
        final String[] items = {"Enabled", "Disabled"};
        show(a, "Background SIP Service", items,
                IPDialFeatureStore.isBackgroundEnabled(a) ? "Enabled" : "Disabled", l);
    }

    private static void show(Activity a, String title, String[] items,
                             String current, final ChoiceListener listener) {
        int checked = 0;
        for (int i = 0; i < items.length; i++) {
            if (items[i].equalsIgnoreCase(current)) {
                checked = i;
                break;
            }
        }

        final String[] values = items;
        AlertDialog d = new AlertDialog.Builder(a)
                .setTitle(title)
                .setSingleChoiceItems(items, checked, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        listener.onSelected(values[which]);
                        dialog.dismiss();
                    }
                })
                .setNegativeButton("Cancel", null)
                .create();
        d.show();
    }

    private IPDialSettingsController() {}
}
