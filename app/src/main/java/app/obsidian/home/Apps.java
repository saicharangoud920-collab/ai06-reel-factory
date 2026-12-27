package app.obsidian.home;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Finds installed apps and remembers where they are on the three home pages. */
final class Apps {
    static final int PAGE = 16, SLOTS = 48;
    private static final Map<String, Integer> GLYPH = new HashMap<>();
    private static final String[] WISH = {
        "com.samsung.android.dialer", "com.google.android.dialer", "com.samsung.android.messaging", "com.google.android.apps.messaging",
        "com.whatsapp", "com.sec.android.app.camera", "com.sec.android.gallery3d", "com.google.android.youtube", "com.instagram.android",
        "com.google.android.apps.maps", "com.spotify.music", "com.google.android.apps.youtube.music", "com.sec.android.app.clockpackage",
        "com.samsung.android.calendar", "com.google.android.gm", "com.anthropic.claude", "com.android.chrome", "com.sec.android.app.sbrowser",
        "com.google.android.apps.nbu.paisa.user", "com.phonepe.app", "org.telegram.messenger", "com.samsung.android.app.notes",
        "com.sec.android.app.myfiles", "com.samsung.android.app.contacts", "com.android.settings", "com.google.android.apps.photos" };

    private static void glyph(int res, String... packages) { for (String p : packages) GLYPH.put(p, res); }
    static {
        glyph(R.drawable.g_phone, "com.samsung.android.dialer", "com.google.android.dialer");
        glyph(R.drawable.g_messages, "com.samsung.android.messaging", "com.google.android.apps.messaging");
        glyph(R.drawable.g_camera, "com.sec.android.app.camera");
        glyph(R.drawable.g_photos, "com.sec.android.gallery3d", "com.google.android.apps.photos");
        glyph(R.drawable.g_music, "com.sec.android.app.music", "com.google.android.apps.youtube.music");
        glyph(R.drawable.g_maps, "com.google.android.apps.maps");
        glyph(R.drawable.g_calendar, "com.samsung.android.calendar", "com.google.android.calendar");
        glyph(R.drawable.g_clock, "com.sec.android.app.clockpackage", "com.google.android.deskclock");
        glyph(R.drawable.g_mail, "com.google.android.gm", "com.samsung.android.email.provider", "com.microsoft.office.outlook");
        glyph(R.drawable.g_weather, "com.sec.android.daemonapp");
        glyph(R.drawable.g_notes, "com.samsung.android.app.notes", "com.google.android.keep");
        glyph(R.drawable.g_wallet, "com.samsung.android.spay", "com.google.android.apps.walletnfcrel");
        glyph(R.drawable.g_files, "com.sec.android.app.myfiles", "com.google.android.apps.nbu.files");
        glyph(R.drawable.g_browser, "com.android.chrome", "com.sec.android.app.sbrowser");
        glyph(R.drawable.g_people, "com.samsung.android.app.contacts", "com.google.android.contacts");
        glyph(R.drawable.g_settings, "com.android.settings");
    }

    static List<AppItem> load(Context c) {
        PackageManager pm = c.getPackageManager();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<AppItem> out = new ArrayList<>();
        for (ResolveInfo r : pm.queryIntentActivities(i, PackageManager.ResolveInfoFlags.of(0))) {
            String p = r.activityInfo.packageName;
            if (p.equals(c.getPackageName())) continue;
            Integer g = GLYPH.get(p);
            out.add(new AppItem(new ComponentName(p, r.activityInfo.name), String.valueOf(r.loadLabel(pm)).trim(), g == null ? 0 : g));
        }
        Collator order = Collator.getInstance();
        out.sort((a, b) -> order.compare(a.label, b.label));
        return out;
    }

    static AppItem[] home(Context c, List<AppItem> all) {
        SharedPreferences sp = prefs(c);
        AppItem[] out = new AppItem[SLOTS];
        boolean[] keep = new boolean[SLOTS];
        List<AppItem> used = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) {
            String k = sp.getString("slot" + i, null);
            keep[i] = k != null && k.isEmpty();
            if (k != null) for (AppItem a : all) if (a.key().equals(k)) { out[i] = a; used.add(a); break; }
        }
        List<AppItem> spare = new ArrayList<>();
        for (String p : WISH) for (AppItem a : all) if (a.pkg().equals(p) && !used.contains(a) && !spare.contains(a)) { spare.add(a); break; }
        for (AppItem a : all) if (!used.contains(a) && !spare.contains(a)) spare.add(a);
        int n = 0;
        for (int i = 0; i < PAGE; i++) if (out[i] == null && !keep[i] && n < spare.size()) out[i] = spare.get(n++);
        return out;
    }

    /** Saves every place, so choosing one app never moves the others. */
    static void save(Context c, AppItem[] home) {
        SharedPreferences.Editor e = prefs(c).edit();
        for (int i = 0; i < SLOTS; i++) e.putString("slot" + i, home[i] == null ? "" : home[i].key());
        e.apply();
    }
    static void reset(Context c) {
        SharedPreferences.Editor e = prefs(c).edit();
        for (int i = 0; i < SLOTS; i++) e.remove("slot" + i);
        e.apply();
    }
    private static SharedPreferences prefs(Context c) { return Prefs.of(c); }
}
