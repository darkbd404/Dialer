package com.example;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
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

    public static String lookupContactName(Context context, String phoneNumber) {
        if (context == null || phoneNumber == null || phoneNumber.trim().isEmpty()) return "";
        if (!hasPermission(context)) return "";

        String clean = phoneNumber.trim();
        if (clean.contains("@")) {
            clean = clean.substring(0, clean.indexOf('@'));
        }
        if (clean.toLowerCase().startsWith("sip:")) {
            clean = clean.substring(4);
        }

        Cursor c = null;
        try {
            Uri lookupUri = Uri.withAppendedPath(
                    ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                    Uri.encode(clean)
            );
            c = context.getContentResolver().query(
                    lookupUri,
                    new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME},
                    null, null, null
            );
            if (c != null && c.moveToFirst()) {
                String found = c.getString(0);
                if (found != null && !found.trim().isEmpty()) {
                    return found.trim();
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }

        // Fallback suffix match (e.g. local vs country code)
        String digits = clean.replaceAll("[^0-9]", "");
        if (digits.length() >= 7) {
            String suffix = digits.substring(Math.max(0, digits.length() - 8));
            for (ContactItem item : read(context)) {
                String itemDigits = item.number.replaceAll("[^0-9]", "");
                if (itemDigits.endsWith(suffix)) {
                    return item.name;
                }
            }
        }
        return "";
    }

    private IPDialContactReader() {}
}
