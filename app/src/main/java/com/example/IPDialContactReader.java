package com.example;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.os.Build;
import android.provider.ContactsContract;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;

public final class IPDialContactReader {

    public static class ContactItem {
        public final String name;
        public final String number;
        public final String lastChannel;

        public ContactItem(String n, String p, String ch) {
            name = (n != null && !n.trim().isEmpty()) ? n.trim() : "Unknown";
            number = p != null ? p.trim() : "";
            lastChannel = ch != null ? ch : "";
        }
    }

    public static boolean hasPermission(Context c) {
        return Build.VERSION.SDK_INT < 23 ||
            c.checkSelfPermission(Manifest.permission.READ_CONTACTS)
            == PackageManager.PERMISSION_GRANTED;
    }

    public static ArrayList<ContactItem> read(Context context) {
        ArrayList<ContactItem> list = new ArrayList<>();
        if (!hasPermission(context)) return list;

        Set<String> seen = new LinkedHashSet<>();
        Cursor c = null;
        try {
            c = context.getContentResolver().query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                new String[]{
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                }, null, null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC");

            if (c != null) {
                while (c.moveToNext()) {
                    String name = c.getString(0);
                    String num = c.getString(1);
                    if (num == null || num.trim().isEmpty()) continue;
                    String dedupeKey = (name == null ? "" : name.trim()) + "|" + num.replaceAll("\\s+", "");
                    if (!seen.add(dedupeKey)) continue;
                    String lastCh = IPDialFeatureStore.getLastChannelForNumber(context, num);
                    list.add(new ContactItem(name, num, lastCh));
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return list;
    }

    private IPDialContactReader() {}
}
