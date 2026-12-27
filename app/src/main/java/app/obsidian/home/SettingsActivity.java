package app.obsidian.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.WallpaperManager;
import android.app.role.RoleManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.IOException;
import java.util.HashSet;
import java.util.Map;

/** Everything a person can turn on, change, fix or undo, in one place. */
public final class SettingsActivity extends Activity {
    private LinearLayout col;
    private ScrollView scroll;

    static boolean isHome(Context c) { RoleManager r = c.getSystemService(RoleManager.class); return !r.isRoleAvailable(RoleManager.ROLE_HOME) || r.isRoleHeld(RoleManager.ROLE_HOME); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setDecorFitsSystemWindows(false);
        Prefs.set(this, "seen", true);
        scroll = new ScrollView(this);
        scroll.setBackground(Art.wall(this)); scroll.setVerticalScrollBarEnabled(false); scroll.setClipToPadding(true);
        col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(col);
        scroll.setOnApplyWindowInsetsListener((v, in) -> {
            android.graphics.Insets s = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(0, s.top, 0, s.bottom + Ui.px(this, 24));
            return WindowInsets.CONSUMED;
        });
        setContentView(scroll);
    }
    @Override protected void onResume() { super.onResume(); draw(); }
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { if (!Sheet.close(this)) super.onBackPressed(); }

    private void draw() {
        int y = scroll.getScrollY();
        col.removeAllViews();
        TextView t = Ui.text(this, 40, Art.thin, Art.INK);
        t.setText("Obsidian"); t.setPadding(Ui.px(this, 28), Ui.px(this, 26), Ui.px(this, 28), Ui.px(this, 4));
        col.addView(t);

        boolean vault = Prefs.vaultReady(this), phone = PhoneActivity.ours(this);
        head("Set up");
        row("Home screen", "Use Obsidian when you press home", isHome(this) ? "On" : "Turn on", isHome(this), () -> role(RoleManager.ROLE_HOME));
        row("Vault lock", "Black doors above your normal lock. Your fingerprint and PIN stay in charge", vault ? "On" : "Turn on", vault, () -> vault(!vault));
        if (vault) toggle("One-touch fingerprint", "Samsung's lock reads your finger first, then the doors open. Off: the black vault comes first and takes one extra touch", "fast", false);
        row("Black calls", phone ? "Obsidian shows your incoming and outgoing calls" : "Replaces Samsung's call screen. Samsung call recording and spam labels do not work with it", phone ? "On" : "Turn on", phone, () -> {
            if (phone) Ui.go(this, new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS), null); else role(RoleManager.ROLE_DIALER);
        });
        boolean write = Settings.System.canWrite(this);
        row("Brightness dial", "Lets the dial change screen brightness", write ? "On" : "Turn on", write, () -> Ui.go(this, new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, pkg()), null));
        row("Black wallpapers", "Replaces your home and lock wallpapers", "Apply", false, this::wallpapers);
        note("If a switch is greyed out: open App info below, tap the three dots, then Allow restricted settings.");
        row("App info", "Permissions and restricted settings", "Open", false, () -> Ui.go(this, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg()), null));

        head("Look");
        toggle("Hide Samsung's status bar", "Only on the home screen. Swipe from the very top to see it", "hidebar", true);
        toggle("App names", "Show names under home screen icons", "labels", true);
        int n = Prefs.hidden(this).size();
        if (n > 0) row("Hidden apps", n == 1 ? "1 app is hidden from the list" : n + " apps are hidden from the list", "Show all", false, () -> { Prefs.hidden(this, new HashSet<>()); changed(); draw(); });
        row("Reset home screen", "Puts the first page back to how it started", "Reset", false, () -> ask("Reset the home screen?", "Your arrangement of apps will be lost. No app is uninstalled.", "Reset", () -> { Apps.reset(this); changed(); Ui.say(this, "Home screen reset"); }));

        head("See it");
        row("Incoming call", "A demo. Nobody is called", "Play", false, () -> CallActivity.demo(this, true));
        row("Outgoing call", "A demo. Nobody is called", "Play", false, () -> CallActivity.demo(this, false));
        row("Vault", "Shows the lock screen now", "Play", false, () -> startActivity(new Intent(this, LockActivity.class)));

        head("Samsung's own screens");
        row("Pop-up notifications", "Choose Brief for small pop-ups", "Open", false, () -> Ui.go(this, new Intent("android.settings.NOTIFICATION_SETTINGS"), null));
        row("Good Lock", "Samsung's free app that can recolour the notification panel", "Open", false, this::goodLock);

        head("Help");
        row("Gestures", "Everything you can do with a finger", "Show", false, this::guide);
        String bad = Crash.last(this);
        if (bad != null) row("Copy last problem", bad.length() > 90 ? "Obsidian stopped once. Copy the details to report it" : bad, "Copy", false, () -> {
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Obsidian problem", bad)); Ui.say(this, "Copied");
        });
        row("Switch home screen", "Go back to One UI Home, or return here", "Open", false, () -> Ui.go(this, new Intent(Settings.ACTION_HOME_SETTINGS), null));
        row("Uninstall Obsidian", "Your Samsung home, lock and calls come back by themselves", "Uninstall", false, () -> Ui.go(this, new Intent(Intent.ACTION_DELETE, pkg()), null));
        note("Version " + Crash.version(this) + ". Obsidian has no internet permission, so nothing it reads can leave this phone.");
        scroll.post(() -> scroll.scrollTo(0, y));
    }
    private Uri pkg() { return Uri.fromParts("package", getPackageName(), null); }
    private void changed() { HomeActivity.reload = true; }

    // ---- rows ----
    private void head(String s) {
        TextView t = Ui.text(this, 22, Art.regular, Art.INK);
        t.setText(s); t.setPadding(Ui.px(this, 28), Ui.px(this, 34), Ui.px(this, 28), Ui.px(this, 6));
        col.addView(t);
    }
    private void note(String s) {
        TextView t = Ui.text(this, 14, Art.regular, 0xFF97979C);
        t.setText(s); t.setLineSpacing(Ui.px(this, 3), 1); t.setPadding(Ui.px(this, 28), Ui.px(this, 12), Ui.px(this, 28), Ui.px(this, 6));
        col.addView(t);
    }
    private void row(String title, String about, String button, boolean on, Runnable r) {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(Ui.px(this, 28), Ui.px(this, 11), Ui.px(this, 20), Ui.px(this, 11));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        TextView a = Ui.text(this, 18, Art.regular, Art.INK), b = Ui.text(this, 14, Art.regular, Art.DIM);
        a.setText(title); b.setText(about); b.setLineSpacing(Ui.px(this, 2), 1); b.setPadding(0, Ui.px(this, 4), Ui.px(this, 14), 0);
        t.addView(a); t.addView(b);
        l.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView go = Ui.button(this, button);
        Ui.paint(go, on);
        go.setContentDescription(title + ", " + button);
        View.OnClickListener click = v -> r.run();
        go.setOnClickListener(click); l.setOnClickListener(click);
        l.addView(go, new LinearLayout.LayoutParams(Ui.px(this, 92), Ui.px(this, 44)));
        col.addView(l);
    }
    private void toggle(String title, String about, String key, boolean normal) {
        boolean on = Prefs.on(this, key, normal);
        row(title, about, on ? "On" : "Off", on, () -> { Prefs.set(this, key, !on); AppCell.labels = Prefs.on(this, "labels", true); draw(); });
    }

    // ---- actions ----
    @SuppressWarnings("deprecation")
    private void role(String role) {
        RoleManager r = getSystemService(RoleManager.class);
        if (!r.isRoleAvailable(role)) { Ui.say(this, "This phone does not offer that"); return; }
        if (r.isRoleHeld(role)) { Ui.go(this, new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS), null); return; }
        startActivityForResult(r.createRequestRoleIntent(role), 1);
    }
    @Override protected void onActivityResult(int code, int result, Intent i) {
        super.onActivityResult(code, result, i);
        if (result != RESULT_OK) Ui.say(this, "Not turned on. You can also choose it under Default apps");
    }
    private void vault(boolean on) {
        Prefs.set(this, "vault", on);
        if (on && !Settings.canDrawOverlays(this)) Ui.go(this, new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg()), null);
        else draw();
    }
    private void ask(String title, String text, String yes, Runnable r) {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(title).setMessage(text)
            .setNegativeButton("Cancel", null).setPositiveButton(yes, (d, i) -> r.run()).show();
    }
    private void wallpapers() {
        ask("Make wallpapers black?", "This replaces your current home and lock screen wallpapers. To get them back, set them again in Settings.", "Make black", () -> new Thread(() -> {
            android.graphics.Rect s = getWindowManager().getMaximumWindowMetrics().getBounds();
            Bitmap b = Bitmap.createBitmap(s.width(), s.height(), Bitmap.Config.ARGB_8888);
            Drawable w = Art.wall(this);
            w.setBounds(0, 0, s.width(), s.height());
            w.draw(new Canvas(b));
            String done = "Your wallpapers are black";
            try { WallpaperManager.getInstance(this).setBitmap(b, null, false, WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK); }
            catch (IOException | SecurityException e) { done = "The phone did not allow the change"; }
            String say = done;
            runOnUiThread(() -> Ui.say(this, say));
        }).start());
    }
    private void goodLock() {
        Intent i = getPackageManager().getLaunchIntentForPackage("com.samsung.android.goodlock");
        if (i == null) i = new Intent(Intent.ACTION_VIEW, Uri.parse("samsungapps://ProductDetail/com.samsung.android.goodlock"));
        Ui.go(this, i, null);
    }
    private void guide() {
        Map<String, Runnable> m = Sheet.items();
        for (String s : new String[]{"Swipe up: all apps", "Swipe down: dial and controls", "Swipe left or right: three home pages", "Hold an icon: menu", "Hold an icon and drag: move it, even to another page",
            "Tap a plus: add an app there", "Tap the clock: alarms", "Hold the clock: see the wall open", "Touch the stone or swipe up: unlock", "Swipe from the very top, twice: Samsung notifications"}) m.put(s, null);
        Sheet.show(this, "Gestures", m);
    }
}
