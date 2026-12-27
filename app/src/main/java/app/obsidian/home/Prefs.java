package app.obsidian.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import java.util.HashSet;
import java.util.Set;

/** Everything the app remembers. It stays on the phone. */
final class Prefs {
    private Prefs() { }
    static SharedPreferences of(Context c) { return c.getSharedPreferences("home", Context.MODE_PRIVATE); }
    static boolean on(Context c, String key, boolean normal) { return of(c).getBoolean(key, normal); }
    static void set(Context c, String key, boolean v) { of(c).edit().putBoolean(key, v).apply(); }
    static Set<String> hidden(Context c) { return new HashSet<>(of(c).getStringSet("hidden", new HashSet<>())); }
    static void hidden(Context c, Set<String> s) { of(c).edit().putStringSet("hidden", s).apply(); }
    static boolean vaultReady(Context c) { return on(c, "vault", true) && Settings.canDrawOverlays(c); }
}
