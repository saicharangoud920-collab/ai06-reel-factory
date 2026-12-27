package app.obsidian.home;

import android.app.AlarmManager;
import android.content.Context;
import android.text.format.DateFormat;
import java.util.Date;
import java.util.Locale;

final class Clock {
    private Clock() { }
    static CharSequence time(Context c) { return DateFormat.format(DateFormat.is24HourFormat(c) ? "H:mm" : "h:mm", new Date()); }
    static String day() { return DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM"), new Date()).toString(); }
    /** The next alarm if it rings within a day, or null. */
    static String alarm(Context c) {
        AlarmManager.AlarmClockInfo a = c.getSystemService(AlarmManager.class).getNextAlarmClock();
        if (a == null || a.getTriggerTime() - System.currentTimeMillis() > 86_400_000L) return null;
        return DateFormat.getTimeFormat(c).format(new Date(a.getTriggerTime()));
    }
}
