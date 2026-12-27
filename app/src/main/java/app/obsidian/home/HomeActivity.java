package app.obsidian.home;

import android.app.Activity;
import android.app.ActivityOptions;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.Display;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class HomeActivity extends Activity implements HomeView.Host, NoteService.Sink {
    private final ExecutorService work = Executors.newSingleThreadExecutor();
    private HomeView view;
    private List<AppItem> all = new ArrayList<>();
    private AppItem[] home = new AppItem[Apps.SLOTS];
    private boolean front;

    private final BroadcastReceiver clock = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { tick(); } };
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
        front = true;
        tick(); nextStep();
        NoteService.sink = this;
        NoteService.refresh();
        view.light(6000);
    }
    @Override protected void onPause() { front = false; view.still(); super.onPause(); }
    @Override protected void onDestroy() {
        if (NoteService.sink == this) NoteService.sink = null;
        unregisterReceiver(clock); unregisterReceiver(packages);
        work.shutdownNow();
        super.onDestroy();
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); view.closeDrawer(); view.shut(); }
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { view.closeDrawer(); view.shut(); } // a home screen never closes

    private void tick() {
        Date now = new Date();
        view.setTime(DateFormat.format(DateFormat.is24HourFormat(this) ? "H:mm" : "h:mm", now),
            DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM"), now));
    }

    private void load() {
        work.execute(() -> {
            List<AppItem> list = Apps.load(this);
            AppItem[] h = Apps.home(this, list);
            for (AppItem a : h) if (a != null) lights(a);
            runOnUiThread(() -> { all = list; home = h; view.setHome(h); view.drawer.set(list); NoteService.refresh(); });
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
        work.execute(() -> { if (a.lit == null) lights(a); runOnUiThread(() -> { view.setHome(home); NoteService.refresh(); }); });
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
                if (n.autoCancel) NoteService.done(n);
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
            .setItems(new String[]{"Switch home screen", "Uninstall Obsidian"}, (x, i) -> {
                if (i == 0) go(new Intent(Settings.ACTION_HOME_SETTINGS), null);
                else go(new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", getPackageName(), null)), null);
            }).setNegativeButton("Cancel", null).show();
    }

    // ---- setup, one button at a time ----
    private boolean isHome() { RoleManager r = getSystemService(RoleManager.class); return !r.isRoleAvailable(RoleManager.ROLE_HOME) || r.isRoleHeld(RoleManager.ROLE_HOME); }
    private ComponentName listener() { return new ComponentName(this, NoteService.class); }
    private boolean canRead() { return getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(listener()); }
    private void nextStep() { view.setStep(!isHome() ? "Make Obsidian my home screen" : !canRead() ? "Turn on notifications" : null); }
    @SuppressWarnings("deprecation")
    @Override public void step() {
        try {
            if (!isHome()) startActivityForResult(getSystemService(RoleManager.class).createRequestRoleIntent(RoleManager.ROLE_HOME), 1);
            else startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener().flattenToString()));
        } catch (ActivityNotFoundException e) { go(new Intent(Settings.ACTION_SETTINGS), null); }
    }

    // ---- from the notification service ----
    @Override public void posted(Note n) { if (front) view.show(n); }
    @Override public void dots(Map<String, Integer> m) { view.setDots(m); }
}
