package com.example;

import android.Manifest;
import android.content.ContentProviderOperation;
import android.content.Context;
import android.content.Intent;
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
        public final long contactId;
        public final long rawContactId;
        public final long phoneDataId;
        public final String lookupKey;
        public final String name;
        public final String number;
        public final String lastChannel;

        public ContactItem(String n, String p, String ch) {
            this(0L, 0L, 0L, "", n, p, ch);
        }

        public ContactItem(
                long contactId,
                long rawContactId,
                long phoneDataId,
                String lookupKey,
                String n,
                String p,
                String ch
        ) {
            this.contactId = contactId;
            this.rawContactId = rawContactId;
            this.phoneDataId = phoneDataId;
            this.lookupKey = lookupKey != null ? lookupKey : "";
            this.name = (n != null && !n.trim().isEmpty()) ? n.trim() : "Unknown";
            this.number = p != null ? p.trim() : "";
            this.lastChannel = ch != null ? ch : "";
        }
    }

    public static boolean hasPermission(Context c) {
        return Build.VERSION.SDK_INT < 23 ||
                c.checkSelfPermission(Manifest.permission.READ_CONTACTS)
                        == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean hasWritePermission(Context c) {
        return Build.VERSION.SDK_INT < 23 ||
                c.checkSelfPermission(Manifest.permission.WRITE_CONTACTS)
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
                            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                            ContactsContract.CommonDataKinds.Phone.RAW_CONTACT_ID,
                            ContactsContract.CommonDataKinds.Phone._ID,
                            ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                            ContactsContract.CommonDataKinds.Phone.NUMBER
                    }, null, null,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC");

            if (c != null) {
                while (c.moveToNext()) {
                    long contactId = c.getLong(0);
                    long rawContactId = c.getLong(1);
                    long dataId = c.getLong(2);
                    String lookupKey = c.getString(3);
                    String name = c.getString(4);
                    String num = c.getString(5);
                    if (num == null || num.trim().isEmpty()) continue;
                    String dedupeKey = (name == null ? "" : name.trim()) + "|" + num.replaceAll("\\s+", "");
                    if (!seen.add(dedupeKey)) continue;
                    String lastCh = IPDialFeatureStore.getLastChannelForNumber(context, num);
                    list.add(new ContactItem(contactId, rawContactId, dataId, lookupKey, name, num, lastCh));
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return list;
    }

    public static boolean updateContact(Context context, ContactItem item, String newName, String newNumber) {
        if (context == null || item == null) return false;
        if (!hasWritePermission(context)) return false;

        String cleanName = newName == null ? "" : newName.trim();
        String cleanNumber = newNumber == null ? "" : newNumber.trim();
        if (cleanNumber.isEmpty()) return false;

        try {
            ArrayList<ContentProviderOperation> ops = new ArrayList<>();

            if (item.phoneDataId > 0L) {
                ops.add(ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                        .withSelection(
                                ContactsContract.Data._ID + "=?",
                                new String[]{String.valueOf(item.phoneDataId)}
                        )
                        .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, cleanNumber)
                        .build());
            }

            if (!cleanName.isEmpty() && item.rawContactId > 0L) {
                boolean hasStructuredName = false;
                Cursor nameCursor = null;
                try {
                    nameCursor = context.getContentResolver().query(
                            ContactsContract.Data.CONTENT_URI,
                            new String[]{ContactsContract.Data._ID},
                            ContactsContract.Data.RAW_CONTACT_ID + "=? AND " + ContactsContract.Data.MIMETYPE + "=?",
                            new String[]{
                                    String.valueOf(item.rawContactId),
                                    ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                            },
                            null
                    );
                    if (nameCursor != null && nameCursor.moveToFirst()) {
                        hasStructuredName = true;
                    }
                } finally {
                    if (nameCursor != null) nameCursor.close();
                }

                if (hasStructuredName) {
                    ops.add(ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                            .withSelection(
                                    ContactsContract.Data.RAW_CONTACT_ID + "=? AND " + ContactsContract.Data.MIMETYPE + "=?",
                                    new String[]{
                                            String.valueOf(item.rawContactId),
                                            ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                                    }
                            )
                            .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, cleanName)
                            .build());
                } else {
                    ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, item.rawContactId)
                            .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                            .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, cleanName)
                            .build());
                }
            }

            if (ops.isEmpty()) return false;
            context.getContentResolver().applyBatch(ContactsContract.AUTHORITY, ops);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static Intent createSystemEditIntent(ContactItem item) {
        Intent intent = new Intent(Intent.ACTION_EDIT);
        if (item != null && item.contactId > 0L && !item.lookupKey.isEmpty()) {
            Uri uri = ContactsContract.Contacts.getLookupUri(item.contactId, item.lookupKey);
            intent.setDataAndType(uri, ContactsContract.Contacts.CONTENT_ITEM_TYPE);
        } else {
            intent.setType(ContactsContract.Contacts.CONTENT_ITEM_TYPE);
        }
        intent.putExtra("finishActivityOnSaveCompleted", true);
        return intent;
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
