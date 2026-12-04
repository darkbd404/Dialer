package com.example;

import android.Manifest;
import android.content.ContentProviderOperation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.ContactsContract;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class IPDialContactReader {

    private static final ConcurrentHashMap<String, String> EXACT_NAME_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, String> SUFFIX_NAME_CACHE = new ConcurrentHashMap<>();
    private static volatile long lastCacheLoadedAtMs = 0L;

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
            this.name = sanitizeName(n);
            this.number = p != null ? p.trim() : "";
            this.lastChannel = ch != null ? ch : "";
        }
    }

    public static boolean isPlaceholderUnknown(String value) {
        if (value == null) return true;
        String s = value.trim();
        if (s.isEmpty()) return true;
        String lower = s.toLowerCase(java.util.Locale.US);
        return "unknown".equals(lower)
                || "unknown caller".equals(lower)
                || "null".equals(lower)
                || "anonymous".equals(lower)
                || "private".equals(lower)
                || "private number".equals(lower)
                || "withheld".equals(lower)
                || "-1".equals(lower)
                || "-2".equals(lower)
                || "-3".equals(lower);
    }

    public static String sanitizeName(String value) {
        if (isPlaceholderUnknown(value)) return "";
        return value.trim();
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

    private static String normalizePhoneKeyFast(String number) {
        if (number == null) return "";
        StringBuilder sb = new StringBuilder(number.length());
        for (int i = 0; i < number.length(); i++) {
            char ch = number.charAt(i);
            if ((ch >= '0' && ch <= '9') || ch == '+' || ch == '@'
                    || (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')) {
                sb.append(ch);
            }
        }
        String digits = sb.toString();
        if (digits.length() > 10 && digits.indexOf('@') < 0) {
            return digits.substring(digits.length() - 10);
        }
        return digits;
    }

    private static String extractDigitsFast(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') sb.append(ch);
        }
        return sb.toString();
    }

    public static ArrayList<ContactItem> read(Context context) {
        ArrayList<ContactItem> list = new ArrayList<>();
        if (context == null || !hasPermission(context)) return list;

        Map<String, ?> featurePrefs = Collections.emptyMap();
        try {
            SharedPreferences sp = context.getSharedPreferences("sip_features", Context.MODE_PRIVATE);
            Map<String, ?> loaded = sp.getAll();
            if (loaded != null) featurePrefs = loaded;
        } catch (Exception ignored) {}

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
                    String trimmedNum = num.trim();
                    String trimmedName = name == null ? "" : name.trim();
                    String dedupeKey = trimmedName + "|" + trimmedNum.replaceAll("\\s+", "");
                    if (!seen.add(dedupeKey)) continue;

                    String chKey = normalizePhoneKeyFast(trimmedNum);
                    String lastCh = "";
                    if (!chKey.isEmpty()) {
                        Object val = featurePrefs.get("last_ch_" + chKey);
                        if (val instanceof String) lastCh = (String) val;
                    }
                    ContactItem item = new ContactItem(contactId, rawContactId, dataId, lookupKey, name, trimmedNum, lastCh);
                    list.add(item);

                    if (!item.name.isEmpty()) {
                        EXACT_NAME_CACHE.put(trimmedNum, item.name);
                        String digits = extractDigitsFast(trimmedNum);
                        if (digits.length() >= 7) {
                            String suffix8 = digits.substring(Math.max(0, digits.length() - 8));
                            SUFFIX_NAME_CACHE.put(suffix8, item.name);
                            if (digits.length() >= 10) {
                                String suffix10 = digits.substring(digits.length() - 10);
                                SUFFIX_NAME_CACHE.put(suffix10, item.name);
                            }
                        }
                    }
                }
                lastCacheLoadedAtMs = System.currentTimeMillis();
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
            EXACT_NAME_CACHE.clear();
            SUFFIX_NAME_CACHE.clear();
            lastCacheLoadedAtMs = 0L;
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

    public static boolean addContact(Context context, String name, String number) {
        if (context == null || !hasWritePermission(context)) return false;
        String cleanNumber = number == null ? "" : number.trim();
        String cleanName = sanitizeName(name);
        if (cleanNumber.isEmpty() || isPlaceholderUnknown(cleanNumber)) return false;
        try {
            ArrayList<ContentProviderOperation> ops = new ArrayList<>();
            ops.add(ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                    .build());
            if (!cleanName.isEmpty()) {
                ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, cleanName)
                        .build());
            }
            ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, cleanNumber)
                    .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
                    .build());
            context.getContentResolver().applyBatch(ContactsContract.AUTHORITY, ops);
            EXACT_NAME_CACHE.clear();
            SUFFIX_NAME_CACHE.clear();
            lastCacheLoadedAtMs = 0L;
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static Intent createSystemInsertIntent(String number, String name) {
        Intent intent = new Intent(ContactsContract.Intents.Insert.ACTION);
        intent.setType(ContactsContract.RawContacts.CONTENT_TYPE);
        if (number != null && !number.trim().isEmpty()) {
            intent.putExtra(ContactsContract.Intents.Insert.PHONE, number.trim());
        }
        String cleanName = sanitizeName(name);
        if (!cleanName.isEmpty()) {
            intent.putExtra(ContactsContract.Intents.Insert.NAME, cleanName);
        }
        intent.putExtra("finishActivityOnSaveCompleted", true);
        return intent;
    }

    public static String lookupContactName(Context context, String phoneNumber) {
        if (context == null || isPlaceholderUnknown(phoneNumber)) return "";
        if (!hasPermission(context)) return "";

        String clean = phoneNumber.trim();
        if (clean.startsWith("<") && clean.endsWith(">") && clean.length() > 2) {
            clean = clean.substring(1, clean.length() - 1).trim();
        }
        int semiIdx = clean.indexOf(';');
        if (semiIdx > 0) {
            clean = clean.substring(0, semiIdx).trim();
        }
        String lower = clean.toLowerCase(java.util.Locale.US);
        if (lower.startsWith("sips:")) {
            clean = clean.substring(5).trim();
        } else if (lower.startsWith("sip:")) {
            clean = clean.substring(4).trim();
        } else if (lower.startsWith("tel:")) {
            clean = clean.substring(4).trim();
        }
        if (clean.contains("@")) {
            clean = clean.substring(0, clean.indexOf('@')).trim();
        }
        if (isPlaceholderUnknown(clean)) return "";

        String cachedExact = sanitizeName(EXACT_NAME_CACHE.get(clean));
        if (!cachedExact.isEmpty()) {
            return cachedExact;
        }
        String digits = extractDigitsFast(clean);
        String suffix10 = digits.length() >= 10 ? digits.substring(digits.length() - 10) : "";
        String suffix8 = digits.length() >= 7 ? digits.substring(Math.max(0, digits.length() - 8)) : "";
        if (!suffix10.isEmpty()) {
            String cached10 = sanitizeName(SUFFIX_NAME_CACHE.get(suffix10));
            if (!cached10.isEmpty()) return cached10;
        }
        if (!suffix8.isEmpty()) {
            String cached8 = sanitizeName(SUFFIX_NAME_CACHE.get(suffix8));
            if (!cached8.isEmpty()) return cached8;
        }

        String found = queryPhoneLookup(context, clean);
        if (found.isEmpty() && !digits.isEmpty()) {
            if (digits.startsWith("880") && digits.length() >= 13 && !clean.startsWith("+")) {
                found = queryPhoneLookup(context, "+" + digits);
                if (found.isEmpty()) {
                    found = queryPhoneLookup(context, "0" + digits.substring(3));
                }
            } else if (digits.startsWith("01") && digits.length() == 11) {
                found = queryPhoneLookup(context, "+88" + digits);
            }
        }
        if (!found.isEmpty()) {
            EXACT_NAME_CACHE.put(clean, found);
            if (!suffix8.isEmpty()) SUFFIX_NAME_CACHE.put(suffix8, found);
            if (!suffix10.isEmpty()) SUFFIX_NAME_CACHE.put(suffix10, found);
            return found;
        }

        if (!suffix8.isEmpty() && (System.currentTimeMillis() - lastCacheLoadedAtMs > 30_000L)) {
            read(context);
            if (!suffix10.isEmpty()) {
                String after10 = sanitizeName(SUFFIX_NAME_CACHE.get(suffix10));
                if (!after10.isEmpty()) return after10;
            }
            String after8 = sanitizeName(SUFFIX_NAME_CACHE.get(suffix8));
            if (!after8.isEmpty()) return after8;
        }
        return "";
    }

    private static String queryPhoneLookup(Context context, String queryNumber) {
        if (queryNumber == null || queryNumber.trim().isEmpty()) return "";
        Cursor c = null;
        try {
            Uri lookupUri = Uri.withAppendedPath(
                    ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                    Uri.encode(queryNumber.trim())
            );
            c = context.getContentResolver().query(
                    lookupUri,
                    new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME},
                    null, null, null
            );
            if (c != null && c.moveToFirst()) {
                return sanitizeName(c.getString(0));
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return "";
    }

    private IPDialContactReader() {}
}
