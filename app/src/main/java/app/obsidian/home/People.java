package app.obsidian.home;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CallLog;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.PhoneLookup;
import android.telephony.PhoneNumberUtils;
import android.text.format.DateUtils;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Reads contacts and recent calls. Always called on a background thread. */
final class People {
    static final class Row {
        final String name, number, note; final boolean missed;
        Row(String name, String number, String note, boolean missed) { this.name = name; this.number = number; this.note = note; this.missed = missed; }
        String title() { return name == null || name.isEmpty() ? number.isEmpty() ? "Private number" : pretty(number) : name; }
    }
    static String country = "IN";
    /** Numbers are written the way the SIM's country writes them. */
    static void init(Context c) {
        String s = c.getSystemService(android.telephony.TelephonyManager.class).getSimCountryIso();
        if (s == null || s.isEmpty()) s = Locale.getDefault().getCountry();
        if (!s.isEmpty()) country = s.toUpperCase(Locale.ROOT);
    }
    private People() { }
    static boolean may(Context c, String permission) { return c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED; }
    static String pretty(String n) {
        String f = PhoneNumberUtils.formatNumber(n, country);
        return f == null ? n : f;
    }

    static List<Row> contacts(Context c) {
        List<Row> out = new ArrayList<>();
        if (!may(c, Manifest.permission.READ_CONTACTS)) return out;
        Set<String> seen = new HashSet<>();
        String[] cols = {Phone.DISPLAY_NAME_PRIMARY, Phone.NUMBER, Phone.STARRED, Phone.TYPE, Phone.LABEL};
        try (Cursor q = c.getContentResolver().query(Phone.CONTENT_URI, cols, null, null, Phone.STARRED + " DESC, " + Phone.SORT_KEY_PRIMARY)) {
            while (q != null && q.moveToNext()) {
                String name = q.getString(0), number = q.getString(1);
                if (number == null || !seen.add(name + "|" + number.replaceAll("[^0-9+]", ""))) continue;
                CharSequence type = Phone.getTypeLabel(c.getResources(), q.getInt(3), q.getString(4));
                out.add(new Row(name, number, (q.getInt(2) == 1 ? "Favourite, " : "") + type + ", " + pretty(number), false));
            }
        }
        return out;
    }
    static List<Row> recents(Context c) {
        List<Row> out = new ArrayList<>();
        if (!may(c, Manifest.permission.READ_CALL_LOG)) return out;
        String[] cols = {CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE};
        String lastNumber = null; int lastType = -1;
        try (Cursor q = c.getContentResolver().query(CallLog.Calls.CONTENT_URI, cols, null, null, CallLog.Calls.DATE + " DESC")) {
            while (q != null && q.moveToNext() && out.size() < 150) {
                String number = q.getString(1) == null ? "" : q.getString(1);
                int type = q.getInt(2);
                if (number.equals(lastNumber) && type == lastType) continue; // the same call repeated in a row
                lastNumber = number; lastType = type;
                String name = q.getString(0);
                if (name == null || name.isEmpty()) name = name(c, number);
                boolean missed = type == CallLog.Calls.MISSED_TYPE || type == CallLog.Calls.REJECTED_TYPE;
                String kind = type == CallLog.Calls.OUTGOING_TYPE ? "Outgoing" : type == CallLog.Calls.MISSED_TYPE ? "Missed" : type == CallLog.Calls.REJECTED_TYPE ? "Declined" : type == CallLog.Calls.BLOCKED_TYPE ? "Blocked" : "Incoming";
                out.add(new Row(name, number, kind + ", " + ago(q.getLong(3)), missed));
            }
        }
        return out;
    }
    private static String ago(long t) {
        long now = System.currentTimeMillis();
        return now - t < DateUtils.MINUTE_IN_MILLIS ? "just now" : DateUtils.getRelativeTimeSpanString(t, now, DateUtils.MINUTE_IN_MILLIS).toString();
    }
    /** The saved name for a number, or null. */
    static String name(Context c, String number) {
        if (number == null || number.isEmpty() || !may(c, Manifest.permission.READ_CONTACTS)) return null;
        try (Cursor q = c.getContentResolver().query(Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)), new String[]{PhoneLookup.DISPLAY_NAME}, null, null, null)) {
            return q != null && q.moveToFirst() ? q.getString(0) : null;
        } catch (IllegalArgumentException e) { return null; }
    }
}
