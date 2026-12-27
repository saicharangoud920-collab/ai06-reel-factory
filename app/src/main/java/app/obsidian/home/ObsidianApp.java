package app.obsidian.home;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.provider.Settings;

/** Puts the vault in place whenever the screen goes off. Samsung's secure lock stays underneath it. */
public final class ObsidianApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Art.init(this);
        registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                if (!vaultReady(c)) return;
                if (c.getSystemService(AudioManager.class).getMode() != AudioManager.MODE_NORMAL) return; // never cover a call
                startActivity(new Intent(c, LockActivity.class).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION | Intent.FLAG_ACTIVITY_NO_USER_ACTION));
            }
        }, new IntentFilter(Intent.ACTION_SCREEN_OFF), Context.RECEIVER_NOT_EXPORTED);
    }
    static boolean vaultWanted(Context c) { return c.getSharedPreferences("home", MODE_PRIVATE).getBoolean("vault", true); }
    static void wantVault(Context c, boolean on) { c.getSharedPreferences("home", MODE_PRIVATE).edit().putBoolean("vault", on).apply(); }
    static boolean vaultReady(Context c) { return vaultWanted(c) && Settings.canDrawOverlays(c); }
}
