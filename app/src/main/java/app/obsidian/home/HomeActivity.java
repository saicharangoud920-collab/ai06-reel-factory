package app.obsidian.home;

import android.app.Activity;
import android.app.ActivityOptions;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.app.WallpaperManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.Display;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Toast;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class HomeActivity extends Activity implements HomeView.Host {
    private final ExecutorService work = Executors.newSingleThreadExecutor();
    private HomeView view;
    private int level;
    private List<AppItem> all = new ArrayList<>();
    private AppItem[] home = new AppItem[Apps.SLOTS];

    private final BroadcastReceiver clock = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { battery(); tick(); } };
    private final BroadcastReceiver packages = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { load(); } };

    @SuppressWarnings("deprecation")
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Art.init(this);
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
        hideBars(); battery(); tick(); nextStep(); view.refreshPanel();
        view.light(6000);
    }
    /** Samsung's status bar stays away on our screens. A swipe from the very top still brings it back. */
    private void hideBars() {
        WindowInsetsController w = getWindow().getInsetsController();
        if (w == null) return;
        w.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        w.hide(WindowInsets.Type.statusBars());
    }
    private void battery() { level = getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY); }
    @Override protected void onPause() { view.still(); super.onPause(); }
    @Override protected void onDestroy() {
        unregisterReceiver(clock); unregisterReceiver(packages);
        work.shutdownNow();
        super.onDestroy();
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); view.closeDrawer(); view.closePanel(); view.shut(); }
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { view.closeDrawer(); view.closePanel(); view.shut(); } // a home screen never closes

    private void tick() {
        Date now = new Date();
        view.setTime(DateFormat.format(DateFormat.is24HourFormat(this) ? "H:mm" : "h:mm", now),
            DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM"), now) + "   " + level + "%");
    }

    private void load() {
        work.execute(() -> {
            List<AppItem> list = Apps.load(this);
            AppItem[] h = Apps.home(this, list);
            for (AppItem a : h) if (a != null) lights(a);
            runOnUiThread(() -> { all = list; home = h; view.setHome(h); view.drawer.set(list); });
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
        int s = AppCell.tilePx(this);
        a.lit = new Bitmap[]{Art.tile(this, a, s, Art.DARK), Art.tile(this, a, s, Art.LEFT), Art.tile(this, a, s, Art.RIGHT)};
    }

    // ---- what the home screen asks for ----
    @Override public void launch(AppItem a, View v) {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(a.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        go(i, ActivityOptions.makeClipRevealAnimation(v, 0, 0, v.getWidth(), v.getHeight()).toBundle());
        view.postDelayed(view::closeDrawer, 500);
    }
    @Override public void replace(int slot, AppItem a) {
        AppItem old = home[slot];
        for (int i = 0; i < home.length; i++) if (home[i] == a) home[i] = old; // already on the home screen: swap places
        home[slot] = a;
        Apps.save(this, home);
        work.execute(() -> { if (a.lit == null) lights(a); runOnUiThread(() -> { view.setHome(home); }); });
    }
    @Override public void info(AppItem a) { go(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", a.pkg(), null)), null); }
    @Override public void clock() {
        for (AppItem a : all) if (a.glyph == R.drawable.g_clock) { launch(a, view); return; }
        go(new Intent(AlarmClock.ACTION_SHOW_ALARMS), null);
    }
    @Override public void openNote(Note n) {
        try {
            if (n.open != null) {
                ActivityOptions o = ActivityOptions.makeBasic();
                if (Build.VERSION.SDK_INT >= 34) o.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                n.open.send(this, 0, null, null, null, null, o.toBundle());
                return;
            }
        } catch (PendingIntent.CanceledException e) { /* the app took it back: open the app instead */ }
        for (AppItem a : all) if (a.pkg().equals(n.pkg)) { launch(a, view); return; }
    }
    private void go(Intent i, Bundle options) {
        try { startActivity(i, options); }
        catch (ActivityNotFoundException | SecurityException e) { Toast.makeText(this, "This app cannot be opened", Toast.LENGTH_SHORT).show(); }
    }

    @Override public void options() {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle("Obsidian")
            .setItems(new String[]{ObsidianApp.vaultReady(this) ? "Turn off the vault lock" : "Turn on the vault lock", "Make my wallpapers black",
                "Samsung notification settings", "Switch home screen", "Uninstall Obsidian"}, (x, i) -> {
                if (i == 0) vault(!ObsidianApp.vaultReady(this));
                else if (i == 1) blackWallpapers();
                else if (i == 2) go(new Intent("android.settings.NOTIFICATION_SETTINGS"), null);
                else if (i == 3) go(new Intent(Settings.ACTION_HOME_SETTINGS), null);
                else go(new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", getPackageName(), null)), null);
            }).setNegativeButton("Cancel", null).show();
    }

    private void vault(boolean on) {
        ObsidianApp.wantVault(this, on);
        if (on && !Settings.canDrawOverlays(this)) go(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", getPackageName(), null)), null);
        nextStep();
    }
    private void blackWallpapers() {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle("Make wallpapers black?")
            .setMessage("This replaces your current home and lock screen wallpapers. To get them back, set them again in Settings.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Make black", (x, i) -> work.execute(() -> {
                Bitmap b = Bitmap.createBitmap(1080, 2340, Bitmap.Config.ARGB_8888);
                Drawable w = Art.wall(this);
                w.setBounds(0, 0, 1080, 2340);
                w.draw(new Canvas(b));
                String done;
                try {
                    WallpaperManager.getInstance(this).setBitmap(b, null, false, WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK);
                    done = "Your wallpapers are black";
                } catch (IOException | SecurityException e) { done = "Samsung did not allow the change"; }
                String say = done;
                runOnUiThread(() -> Toast.makeText(this, say, Toast.LENGTH_LONG).show());
            })).show();
    }

    // ---- setup, one button at a time ----
    private boolean isHome() { RoleManager r = getSystemService(RoleManager.class); return !r.isRoleAvailable(RoleManager.ROLE_HOME) || r.isRoleHeld(RoleManager.ROLE_HOME); }
    private void nextStep() { view.setStep(!isHome() ? "Make Obsidian my home screen" : ObsidianApp.vaultWanted(this) && !ObsidianApp.vaultReady(this) ? "Turn on the vault lock" : null); }
    @SuppressWarnings("deprecation")
    @Override public void step() {
        try {
            if (isHome()) { vault(true); return; }
            startActivityForResult(getSystemService(RoleManager.class).createRequestRoleIntent(RoleManager.ROLE_HOME), 1);
        } catch (ActivityNotFoundException e) { go(new Intent(Settings.ACTION_SETTINGS), null); }
    }

}
