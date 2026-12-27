package app.obsidian.home;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.HashMap;
import java.util.Map;

/** Reads notifications on the phone and hands them to the home screen. Nothing is stored or sent. */
public final class NoteService extends NotificationListenerService {
    interface Sink { void posted(Note n); void dots(Map<String, Integer> byPackage); }
    static Sink sink;                 // main thread only
    private static NoteService live;  // main thread only
    private final Map<String, String> seen = new HashMap<>();

    @Override public void onListenerConnected() {
        live = this;
        StatusBarNotification[] now = active();
        for (StatusBarNotification s : now) seen.put(s.getKey(), body(s));
        refresh();
    }
    @Override public void onListenerDisconnected() { live = null; }
    @Override public void onDestroy() { live = null; super.onDestroy(); }

    @Override public void onNotificationPosted(StatusBarNotification s, RankingMap ranks) {
        refresh();
        String body = body(s);
        boolean same = body.equals(seen.put(s.getKey(), body));
        if (same || !worth(s)) return;
        Ranking r = new Ranking();
        if (ranks.getRanking(s.getKey(), r) && (r.getImportance() < NotificationManager.IMPORTANCE_DEFAULT || !r.matchesInterruptionFilter())) return;
        if (sink != null) sink.posted(note(s));
    }
    @Override public void onNotificationRemoved(StatusBarNotification s) { seen.remove(s.getKey()); refresh(); }

    private boolean worth(StatusBarNotification s) {
        Notification n = s.getNotification();
        if (s.isOngoing() || !s.isClearable() || s.getPackageName().equals(getPackageName())) return false;
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return false;
        String c = n.category;
        if (Notification.CATEGORY_CALL.equals(c) || Notification.CATEGORY_TRANSPORT.equals(c) || Notification.CATEGORY_PROGRESS.equals(c)) return false;
        return !body(s).equals("\n");
    }
    private static String str(Bundle b, String k) { CharSequence v = b.getCharSequence(k); return v == null ? "" : v.toString().trim(); }
    private static String body(StatusBarNotification s) {
        Bundle b = s.getNotification().extras;
        return str(b, Notification.EXTRA_TITLE) + "\n" + str(b, Notification.EXTRA_TEXT);
    }
    private Note note(StatusBarNotification s) {
        Notification x = s.getNotification();
        Note n = new Note();
        n.key = s.getKey(); n.pkg = s.getPackageName();
        try {
            PackageManager pm = getPackageManager();
            n.app = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(n.pkg, PackageManager.ApplicationInfoFlags.of(0))));
        } catch (PackageManager.NameNotFoundException e) { n.app = ""; }
        n.title = str(x.extras, Notification.EXTRA_TITLE);
        n.text = str(x.extras, Notification.EXTRA_TEXT);
        if (n.title.isEmpty()) { n.title = n.text; n.text = ""; }
        n.color = Art.glow(x.color, n.pkg);
        n.open = x.contentIntent;
        n.autoCancel = (x.flags & Notification.FLAG_AUTO_CANCEL) != 0;
        return n;
    }

    private StatusBarNotification[] active() {
        try { StatusBarNotification[] a = getActiveNotifications(); return a == null ? new StatusBarNotification[0] : a; }
        catch (RuntimeException e) { return new StatusBarNotification[0]; } // the system can drop the connection at any time
    }
    static void refresh() {
        if (sink == null) return;
        Map<String, Integer> m = new HashMap<>();
        if (live != null) for (StatusBarNotification s : live.active())
            if (live.worth(s)) m.put(s.getPackageName(), Art.glow(s.getNotification().color, s.getPackageName()));
        sink.dots(m);
    }
    static void done(Note n) {
        if (live == null || n.key == null) return;
        try { live.cancelNotification(n.key); } catch (RuntimeException ignored) { /* already gone */ }
    }
}
