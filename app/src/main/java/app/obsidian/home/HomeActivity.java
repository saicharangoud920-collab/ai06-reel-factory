package app.obsidian.home;

import android.app.Activity;
import android.app.ActivityOptions;
import android.app.role.RoleManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Process;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.view.Display;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class HomeActivity extends Activity implements HomeView.Host {
    static HomeActivity live;   // while the home screen is in front
    static boolean reload;      // set by Settings when the app list must be read again
    private final ExecutorService work = Executors.newSingleThreadExecutor();
    private HomeView view;
    private int level;
    private List<AppItem> all = new ArrayList<>();
    private AppItem[] home = new AppItem[Apps.SLOTS];

    private final BroadcastReceiver clock = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { battery(); tick(); } };
    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            load();
            String p = i.getData() == null ? null : i.getData().getSchemeSpecificPart();
            if (live == null || p == null || p.equals(getPackageName()) || !Intent.ACTION_PACKAGE_ADDED.equals(i.getAction()) || i.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return;
            Intent open = getPackageManager().getLaunchIntentForPackage(p);
            if (open == null) return;
            try { view.show(new Note("new" + p, "New app", String.valueOf(getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(p, 0))), "Ready to use", 0xFF8FE3A9, "Open", () -> Ui.go(HomeActivity.this, open, null))); }
            catch (PackageManager.NameNotFoundException e) { /* removed again already */ }
        }
    };
    private final BroadcastReceiver power = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            battery(); tick();
            if (live == null) return;
            if (Intent.ACTION_POWER_CONNECTED.equals(i.getAction())) view.show(new Note("power", "Battery", "Charging", level + "% now", 0xFF8FE3A9, "Good", null));
            else if (Intent.ACTION_BATTERY_LOW.equals(i.getAction())) view.show(new Note("power", "Battery", level + "% left", "Time to find a charger", 0xFFFFB27A, "Save power", () -> Ui.go(HomeActivity.this, new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS), null)));
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setDecorFitsSystemWindows(false);
        fastest();
        view = new HomeView(this, this);
        setContentView(view);
        IntentFilter t = new IntentFilter(Intent.ACTION_TIME_TICK);
        t.addAction(Intent.ACTION_TIME_CHANGED); t.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(clock, t, Context.RECEIVER_NOT_EXPORTED);
        IntentFilter p = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        p.addAction(Intent.ACTION_PACKAGE_REMOVED); p.addAction(Intent.ACTION_PACKAGE_CHANGED); p.addDataScheme("package");
        registerReceiver(packages, p, Context.RECEIVER_NOT_EXPORTED);
        IntentFilter w = new IntentFilter(Intent.ACTION_POWER_CONNECTED);
        w.addAction(Intent.ACTION_POWER_DISCONNECTED); w.addAction(Intent.ACTION_BATTERY_LOW);
        registerReceiver(power, w, Context.RECEIVER_NOT_EXPORTED);
        load();
    }
    /** Ask for the screen's highest refresh rate (120 Hz on the A55). */
    private void fastest() {
        Display screen = getDisplay();
        if (screen == null) return;
        float best = 0;
        for (Display.Mode m : screen.getSupportedModes()) best = Math.max(best, m.getRefreshRate());
        WindowManager.LayoutParams a = getWindow().getAttributes();
        a.preferredRefreshRate = best;
        getWindow().setAttributes(a);
    }
    @Override protected void onResume() {
        super.onResume();
        live = this;
        if (reload) { reload = false; load(); }
        bars(); battery(); tick();
        pillText();
        view.relabel(); view.refreshPanel(); view.light(6000);
        missed();
    }
    /** The reminder stays until the vault and calls are on, or until it is held to dismiss it. */
    private boolean unfinished() {
        return !Prefs.on(this, "later", false) && (Prefs.on(this, "vault", true) && !Prefs.vaultReady(this) || !PhoneActivity.ours(this));
    }
    @Override public void pillHeld() { if (!CallHub.busy() && SettingsActivity.isHome(this)) { Prefs.set(this, "later", true); pillText(); Ui.say(this, "Hidden. Everything is still in Settings"); } }
    void pillText() {
        view.setPill(CallHub.busy() ? "Return to call" : !SettingsActivity.isHome(this) ? "Make Obsidian my home screen" : unfinished() ? "Finish setting up" : null);
    }
    void missed() { for (Note n : new ArrayList<>(CallHub.missed)) view.show(n); CallHub.missed.clear(); }
    /** The phone's status bar stays away here unless Settings says otherwise. */
    private void bars() {
        if (Prefs.on(this, "hidebar", true)) Ui.hideBars(this, WindowInsets.Type.statusBars());
        else { WindowInsetsController w = getWindow().getInsetsController(); if (w != null) w.show(WindowInsets.Type.statusBars()); }
    }
    private void battery() { 
        Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED), Context.RECEIVER_NOT_EXPORTED);
        if (i != null) level = 100 * i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
    }
    @Override protected void onPause() { live = null; view.still(); super.onPause(); }
    @Override protected void onDestroy() {
        unregisterReceiver(clock); unregisterReceiver(packages); unregisterReceiver(power);
        work.shutdownNow();
        super.onDestroy();
    }
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        boolean open = Sheet.close(this) | view.closeDrawer() | view.closePanel();
        view.shut();
        if (!open) view.firstPage();
    }
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { if (!Sheet.close(this) && !view.closeDrawer() && !view.closePanel()) { view.shut(); view.firstPage(); } } // a home screen never closes

    private void tick() {
        String alarm = Clock.alarm(this);
        view.setTime(Clock.time(this), Clock.day() + "\n" + level + "%" + (alarm == null ? "" : "   Alarm " + alarm));
    }

    private void load() {
        if (work.isShutdown()) return;
        work.execute(() -> {
            List<AppItem> list = Apps.load(this);
            AppItem[] h = Apps.home(this, list);
            for (AppItem a : h) if (a != null) lights(a);
            Set<String> hidden = Prefs.hidden(this);
            List<AppItem> shown = new ArrayList<>();
            for (AppItem a : list) if (!hidden.contains(a.key())) shown.add(a);
            runOnUiThread(() -> { all = list; home = h; view.setHome(h); view.drawer.set(shown); });
            int n = 0;
            for (AppItem a : list) {
                if (Thread.interrupted()) return;
                a.flat = Art.tile(this, a, AppCell.tilePx(this), Art.FLAT);
                if (++n % 12 == 0) runOnUiThread(view.drawer::refresh);
            }
            runOnUiThread(view.drawer::refresh);
        });
    }
    private void lights(AppItem a) {
        if (a.lit != null) return;
        int s = AppCell.tilePx(this);
        a.lit = new Bitmap[]{Art.tile(this, a, s, Art.DARK), Art.tile(this, a, s, Art.LEFT), Art.tile(this, a, s, Art.RIGHT)};
    }

    // ---- what the home screen asks for ----
    @Override public void launch(AppItem a, View v) {
        Bundle o = ActivityOptions.makeClipRevealAnimation(v, 0, 0, v.getWidth(), v.getHeight()).toBundle();
        Intent i = a.glyph == R.drawable.g_phone && PhoneActivity.ours(this) ? new Intent(this, PhoneActivity.class)
            : new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(a.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        Ui.go(this, i, o);
        view.postDelayed(view::closeDrawer, 500);
    }
    private void keep() {
        Apps.save(this, home);
        view.setHome(home);
    }
    @Override public void place(int slot, AppItem a) {
        home[slot] = a;
        work.execute(() -> { lights(a); runOnUiThread(this::keep); });
    }
    @Override public void swap(int a, int b) { AppItem x = home[a]; home[a] = home[b]; home[b] = x; keep(); }
    @Override public void menu(int slot, AppItem a) {
        Map<String, Runnable> m = Sheet.items();
        for (ShortcutInfo s : shortcuts(a)) {
            CharSequence l = s.getShortLabel() == null ? s.getLongLabel() : s.getShortLabel();
            if (l != null) m.put(l.toString(), () -> {
                try { getSystemService(LauncherApps.class).startShortcut(s, null, null); }
                catch (RuntimeException e) { Ui.say(this, "This shortcut is not available now"); }
            });
        }
        if (slot >= 0) {
            m.put("Change this app", () -> view.pick(slot));
            m.put("Remove from home screen", () -> { home[slot] = null; keep(); });
        } else {
            m.put("Add to home screen", () -> add(a));
            m.put("Hide from this list", () -> { Set<String> h = Prefs.hidden(this); h.add(a.key()); Prefs.hidden(this, h); load(); Ui.say(this, "Hidden. Bring it back in Settings"); });
        }
        m.put("App info", () -> Ui.go(this, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", a.pkg(), null)), null));
        if (removable(a)) m.put("Uninstall", () -> Ui.go(this, new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", a.pkg(), null)), null));
        Sheet.show(this, a.label, m);
    }
    private void add(AppItem a) {
        for (AppItem h : home) if (h != null && h.key().equals(a.key())) { Ui.say(this, "Already on the home screen"); return; }
        for (int i = 0; i < home.length; i++) if (home[i] == null) { place(i, a); view.closeDrawer(); view.toPage(i / Apps.PAGE); return; }
        Ui.say(this, "All three pages are full");
    }
    private boolean removable(AppItem a) {
        try { return (getPackageManager().getApplicationInfo(a.pkg(), 0).flags & ApplicationInfo.FLAG_SYSTEM) == 0; }
        catch (PackageManager.NameNotFoundException e) { return false; }
    }
    private List<ShortcutInfo> shortcuts(AppItem a) {
        LauncherApps l = getSystemService(LauncherApps.class);
        List<ShortcutInfo> out = null;
        try {
            if (l.hasShortcutHostPermission()) out = l.getShortcuts(new LauncherApps.ShortcutQuery().setPackage(a.pkg())
                .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST), Process.myUserHandle());
        } catch (SecurityException | IllegalStateException e) { /* only the default home app may read these */ }
        if (out == null) return new ArrayList<>();
        out = new ArrayList<>(out);
        out.removeIf(s -> !s.isEnabled());
        out.sort((x, y) -> Integer.compare(x.getRank(), y.getRank()));
        return out.size() > 4 ? out.subList(0, 4) : out;
    }
    @Override public void clock() {
        for (AppItem a : all) if (a.glyph == R.drawable.g_clock) { launch(a, view); return; }
        Ui.go(this, new Intent(AlarmClock.ACTION_SHOW_ALARMS), null);
    }
    @Override public void settings() { startActivity(new Intent(this, SettingsActivity.class)); view.postDelayed(view::closeDrawer, 500); }
    @SuppressWarnings("deprecation")
    @Override public void pill() {
        if (CallHub.busy()) startActivity(new Intent(this, CallActivity.class));
        else if (SettingsActivity.isHome(this)) settings();
        else startActivityForResult(getSystemService(RoleManager.class).createRequestRoleIntent(RoleManager.ROLE_HOME), 1);
    }
}
