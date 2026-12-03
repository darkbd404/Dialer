package com.example;

import android.content.Context;
import android.database.Cursor;
import android.provider.CallLog;
import android.telecom.PhoneAccountHandle;
import java.util.ArrayList;
import java.util.List;

public final class IPDialCallLogReader {

    public static final class SystemCallInfo {
        public final String number;
        public final String contactName;
        public final String direction;
        public final String channel;
        public final long timestamp;
        public final long durationSec;
        public final boolean connected;

        public SystemCallInfo(
                String number,
                String contactName,
                String direction,
                String channel,
                long timestamp,
                long durationSec,
                boolean connected
        ) {
            this.number = number == null ? "" : number.trim();
            this.contactName = contactName == null ? "" : contactName.trim();
            this.direction = direction == null ? "Outgoing" : direction.trim();
            this.channel = channel == null ? "SIM 1" : channel.trim();
            this.timestamp = timestamp;
            this.durationSec = Math.max(0L, durationSec);
            this.connected = connected;
        }
    }

    public static List<SystemCallInfo> readRecentCalls(Context context, long minTimestampMs, int limit) {
        ArrayList<SystemCallInfo> result = new ArrayList<>();
        if (context == null || !IPDialPermissions.hasCallLogPermission(context)) {
            return result;
        }
        int safeLimit = Math.max(1, Math.min(limit, 200));

        String sim1AccountId = "";
        String sim2AccountId = "";
        try {
            List<IPDialCore.SimSlotInfo> slots = IPDialCore.getSimSlots(context);
            if (!slots.isEmpty() && slots.get(0).handle != null) {
                sim1AccountId = slots.get(0).handle.getId();
            }
            if (slots.size() > 1 && slots.get(1).handle != null) {
                sim2AccountId = slots.get(1).handle.getId();
            }
        } catch (Exception ignored) {}

        Cursor c = null;
        try {
            String selection = minTimestampMs > 0L ? (CallLog.Calls.DATE + ">=?") : null;
            String[] selectionArgs = minTimestampMs > 0L ? new String[]{String.valueOf(minTimestampMs)} : null;
            c = context.getContentResolver().query(
                    CallLog.Calls.CONTENT_URI,
                    new String[]{
                            CallLog.Calls.NUMBER,
                            CallLog.Calls.CACHED_NAME,
                            CallLog.Calls.TYPE,
                            CallLog.Calls.DATE,
                            CallLog.Calls.DURATION,
                            CallLog.Calls.PHONE_ACCOUNT_ID,
                            CallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME,
                            CallLog.Calls.NUMBER_PRESENTATION
                    },
                    selection,
                    selectionArgs,
                    CallLog.Calls.DATE + " DESC"
            );
            if (c == null) return result;

            while (c.moveToNext() && result.size() < safeLimit) {
                String rawNumber = c.getString(0);
                String cachedName = c.getString(1);
                int type = c.getInt(2);
                long dateMs = c.getLong(3);
                long durSec = Math.max(0L, c.getLong(4));
                String acctId = c.getString(5);
                String acctComp = c.getString(6);
                int presentation = c.getInt(7);

                // Skip our own self-managed SIP ConnectionService entries if system wrote one
                if (acctComp != null && acctComp.contains("IPDialConnectionService")) {
                    continue;
                }

                String cleanNumber = rawNumber == null ? "" : rawNumber.trim();
                if (IPDialContactReader.isPlaceholderUnknown(cleanNumber)
                        || presentation == CallLog.Calls.PRESENTATION_RESTRICTED
                        || presentation == CallLog.Calls.PRESENTATION_UNKNOWN) {
                    // Only treat as private if the device truly has no caller number
                    if (IPDialContactReader.isPlaceholderUnknown(cleanNumber)) {
                        cleanNumber = "";
                    }
                }

                String cleanName = IPDialContactReader.sanitizeName(cachedName);
                if (!cleanNumber.isEmpty()) {
                    String liveName = IPDialContactReader.lookupContactName(context, cleanNumber);
                    if (!liveName.isEmpty()) {
                        cleanName = liveName;
                    }
                }

                // Do not insert completely empty calls with no number and no name
                if (cleanNumber.isEmpty() && cleanName.isEmpty()) {
                    cleanNumber = "Private Number";
                }

                String direction;
                boolean connected;
                switch (type) {
                    case CallLog.Calls.INCOMING_TYPE:
                    case CallLog.Calls.ANSWERED_EXTERNALLY_TYPE:
                        direction = "Incoming";
                        connected = true;
                        break;
                    case CallLog.Calls.MISSED_TYPE:
                    case CallLog.Calls.REJECTED_TYPE:
                    case CallLog.Calls.BLOCKED_TYPE:
                        direction = "Missed";
                        connected = false;
                        break;
                    case CallLog.Calls.OUTGOING_TYPE:
                    default:
                        direction = "Outgoing";
                        connected = durSec > 0L;
                        break;
                }

                String channel = resolveSimChannel(acctId, sim1AccountId, sim2AccountId);
                result.add(new SystemCallInfo(cleanNumber, cleanName, direction, channel, dateMs, durSec, connected));
            }
        } catch (SecurityException ignored) {
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return result;
    }

    public static SystemCallInfo findLatestMatchingCall(
            Context context,
            boolean expectIncomingOrMissed,
            long sinceTimestampMs
    ) {
        List<SystemCallInfo> recent = readRecentCalls(context, Math.max(0L, sinceTimestampMs - 5000L), 10);
        for (SystemCallInfo item : recent) {
            if (expectIncomingOrMissed) {
                if ("Incoming".equals(item.direction) || "Missed".equals(item.direction)) {
                    return item;
                }
            } else {
                if ("Outgoing".equals(item.direction)) {
                    return item;
                }
            }
        }
        return recent.isEmpty() ? null : recent.get(0);
    }

    public static SystemCallInfo findNearbyCallByTimestamp(
            Context context,
            long targetTimestampMs,
            String expectedDirection
    ) {
        if (context == null || !IPDialPermissions.hasCallLogPermission(context)) return null;
        List<SystemCallInfo> recent = readRecentCalls(context, Math.max(0L, targetTimestampMs - 90_000L), 30);
        SystemCallInfo best = null;
        long bestDiff = 75_000L;
        for (SystemCallInfo item : recent) {
            if (expectedDirection != null && !expectedDirection.isEmpty()
                    && !expectedDirection.equalsIgnoreCase(item.direction)) {
                continue;
            }
            long diff = Math.abs(item.timestamp - targetTimestampMs);
            if (diff <= bestDiff && !IPDialContactReader.isPlaceholderUnknown(item.number)) {
                bestDiff = diff;
                best = item;
            }
        }
        return best;
    }

    private static String resolveSimChannel(String acctId, String sim1Id, String sim2Id) {
        if (acctId == null || acctId.trim().isEmpty()) return "SIM 1";
        String id = acctId.trim();
        if (!sim2Id.isEmpty() && id.equals(sim2Id)) return "SIM 2";
        if (!sim1Id.isEmpty() && id.equals(sim1Id)) return "SIM 1";
        String lower = id.toLowerCase();
        if (lower.contains("sim2") || lower.endsWith("_2") || lower.endsWith(":1")) {
            return "SIM 2";
        }
        return "SIM 1";
    }

    private IPDialCallLogReader() {}
}
