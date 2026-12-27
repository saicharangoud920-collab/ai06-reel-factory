package app.obsidian.home;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;

/** Puts the vault in place whenever the screen goes off. The phone's secure lock stays underneath it. */
public final class ObsidianApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Crash.watch(this);
        Art.init(this);
        AppCell.labels = Prefs.on(this, "labels", true);
        IntentFilter when = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        when.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                boolean fast = Prefs.on(c, "fast", false), opened = Intent.ACTION_USER_PRESENT.equals(i.getAction());
                android.util.Log.i("Obsidian", (opened ? "unlocked" : "screen off") + ", one-touch " + fast + ", vault " + Prefs.vaultReady(c) + ", call " + CallHub.busy() + ", audio " + c.getSystemService(AudioManager.class).getMode());
                if (!Prefs.vaultReady(c) || CallHub.busy() || fast != opened || opened && !LockActivity.trulyOpen(c)) return;
                if (c.getSystemService(AudioManager.class).getMode() != AudioManager.MODE_NORMAL) return; // never cover a call
                startActivity(new Intent(c, LockActivity.class).putExtra(LockActivity.OPEN, opened).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION | Intent.FLAG_ACTIVITY_NO_USER_ACTION));
            }
        }, when, Context.RECEIVER_EXPORTED); // "unlocked" comes from System UI. Both are protected: no other app can send them
    }
}
