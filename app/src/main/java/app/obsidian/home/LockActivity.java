package app.obsidian.home;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.WindowInsets;

/** The vault. It sits above the phone's own lock and asks that lock to open. It never replaces it. */
public final class LockActivity extends Activity implements LockView.Host {
    static final String OPEN = "open";
    private LockView view;
    private boolean asking, leaving, plugged;
    private int level;

    private final BroadcastReceiver events = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_USER_PRESENT.equals(i.getAction())) { if (trulyOpen(c)) open(); }
            else { if (Intent.ACTION_BATTERY_CHANGED.equals(i.getAction())) battery(i); tick(); }
        }
    };

    /** The unlock signal can arrive late, after the phone was locked again. */
    static boolean trulyOpen(Context c) {
        return c.getSystemService(android.os.PowerManager.class).isInteractive() && !c.getSystemService(KeyguardManager.class).isKeyguardLocked();
    }

    @SuppressWarnings("deprecation")
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setShowWhenLocked(true);
        getWindow().setDecorFitsSystemWindows(false);
        view = new LockView(this, this);
        setContentView(view);
        IntentFilter f = new IntentFilter(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_TIME_TICK); f.addAction(Intent.ACTION_TIME_CHANGED); f.addAction(Intent.ACTION_BATTERY_CHANGED);
        Intent now = registerReceiver(events, f, Context.RECEIVER_EXPORTED);
        if (now != null && Intent.ACTION_BATTERY_CHANGED.equals(now.getAction())) battery(now);
        tick();
    }
    @Override protected void onResume() {
        super.onResume();
        Ui.hideBars(this, WindowInsets.Type.statusBars());
        tick();
        if (!asking && !leaving) view.reset();
        view.run(true);
        // One-touch fingerprint: the phone is already unlocked, so only the doors are left to open.
        if (getIntent().getBooleanExtra(OPEN, false)) view.post(this::open);
    }
    /** The screen went off again: forget any half-finished unlock and close the doors. */
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); asking = false; leaving = false; view.reset(); }
    @Override protected void onPause() { view.run(false); super.onPause(); }
    @Override protected void onDestroy() { unregisterReceiver(events); super.onDestroy(); }
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { /* a lock does not go back */ }

    private void battery(Intent i) {
        level = 100 * i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
        plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
    }
    private void tick() {
        String alarm = Clock.alarm(this);
        view.set(Clock.time(this), Clock.day() + "\n" + (plugged ? "Charging, " : "") + level + "%" + (alarm == null ? "" : "   Alarm " + alarm), level, plugged, Media.playing(this));
    }

    @Override public void camera() { Ui.go(this, new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE), null); view.reset(); }
    @Override public void unlock() {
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
        setTranslucent(true); // lets the app behind show through as the doors part
        getWindow().setBackgroundDrawable(null);
        view.open(() -> { finish(); overridePendingTransition(0, 0); });
    }
}
