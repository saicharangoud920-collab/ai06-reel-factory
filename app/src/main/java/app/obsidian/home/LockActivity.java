package app.obsidian.home;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import java.util.Date;
import java.util.Locale;

/** The vault. It sits above the phone's own lock, and asks that lock to open. It never replaces it. */
public final class LockActivity extends Activity {
    private LockView view;
    private boolean asking, leaving;

    private final BroadcastReceiver events = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            if (Intent.ACTION_USER_PRESENT.equals(a)) open();
            else if (Intent.ACTION_BATTERY_CHANGED.equals(a)) battery(i);
            else tick();
        }
    };

    @SuppressWarnings("deprecation")
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setShowWhenLocked(true);
        getWindow().setDecorFitsSystemWindows(false);
        view = new LockView(this, this::ask);
        setContentView(view);
        IntentFilter f = new IntentFilter(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_TIME_TICK); f.addAction(Intent.ACTION_TIME_CHANGED); f.addAction(Intent.ACTION_BATTERY_CHANGED);
        Intent now = registerReceiver(events, f, Context.RECEIVER_NOT_EXPORTED);
        if (now != null && Intent.ACTION_BATTERY_CHANGED.equals(now.getAction())) battery(now);
        tick();
    }
    @Override protected void onResume() {
        super.onResume();
        WindowInsetsController w = getWindow().getInsetsController();
        if (w != null) {
            w.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            w.hide(WindowInsets.Type.systemBars());
        }
        tick();
        if (!asking && !leaving) view.reset();
        view.run(true);
    }
    /** The screen went off again: forget any half-finished unlock and close the doors. */
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); asking = false; leaving = false; view.reset(); }
    @Override protected void onPause() { view.run(false); super.onPause(); }
    @Override protected void onDestroy() { unregisterReceiver(events); super.onDestroy(); }
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { /* a lock does not go back */ }

    private void tick() {
        Date now = new Date();
        view.setTime(DateFormat.format(DateFormat.is24HourFormat(this) ? "H:mm" : "h:mm", now),
            DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM"), now));
    }
    private void battery(Intent i) {
        int level = 100 * i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
        view.setBattery(level, i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0);
    }

    private void ask() {
        KeyguardManager k = getSystemService(KeyguardManager.class);
        if (!k.isKeyguardLocked()) { open(); return; }
        asking = true;
        k.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
            @Override public void onDismissSucceeded() { asking = false; open(); }
            @Override public void onDismissCancelled() { asking = false; view.reset(); }
            @Override public void onDismissError() { asking = false; if (k.isKeyguardLocked()) view.reset(); else open(); }
        });
    }
    @SuppressWarnings("deprecation")
    private void open() {
        if (leaving) return;
        leaving = true;
        if (!view.isAttachedToWindow() || !hasWindowFocus() && !view.isShown()) { finish(); return; }
        setTranslucent(true); // lets the app behind show through as the doors part
        getWindow().setBackgroundDrawable(null);
        view.open(() -> { finish(); overridePendingTransition(0, 0); });
    }
}
