package app.obsidian.home;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.Consumer;

/** Our own controls: a dial, music, and eight buttons. */
final class Panel extends LinearLayout {
    private final Dial dial;
    private final Record record;
    private final TextView volume, ring, bright, focus, torch, vibrate;
    private final AudioManager audio;
    private int mode; // 0 media volume, 1 ringer, 2 brightness
    private boolean focused;
    private static boolean torchOn;
    Consumer<Boolean> onFocus;
    Runnable onSettings;

    Panel(Context c) {
        super(c);
        audio = c.getSystemService(AudioManager.class);
        setOrientation(VERTICAL); setGravity(Gravity.CENTER); setClickable(true);
        setBackground(Art.wall(c));
        volume = Ui.button(c, "Volume"); ring = Ui.button(c, "Ringtone"); bright = Ui.button(c, "Brightness");
        addView(row(c, 48, volume, ring, bright));
        dial = new Dial(c);
        int s = Ui.px(c, 258);
        LayoutParams p = new LayoutParams(s, s); p.setMargins(0, Ui.px(c, 28), 0, Ui.px(c, 26));
        addView(dial, p);
        record = new Record(c);
        LayoutParams rp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT); rp.bottomMargin = Ui.px(c, 24);
        addView(record, rp);
        focus = Ui.button(c, "Focus"); vibrate = Ui.button(c, "Vibrate"); torch = Ui.button(c, "Torch");
        TextView net = Ui.button(c, "Internet"), blue = Ui.button(c, "Bluetooth"), alerts = Ui.button(c, "Alerts"), battery = Ui.button(c, "Battery"), more = Ui.button(c, "Settings");
        addView(row(c, 58, focus, vibrate, torch, alerts));
        LinearLayout two = row(c, 58, net, blue, battery, more);
        ((LayoutParams) two.getLayoutParams()).topMargin = Ui.px(c, 8);
        addView(two);

        volume.setOnClickListener(v -> { mode = 0; refresh(); });
        ring.setOnClickListener(v -> { mode = 1; refresh(); });
        bright.setOnClickListener(v -> {
            if (Settings.System.canWrite(c)) { mode = 2; refresh(); }
            else Ui.go(c, new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.fromParts("package", c.getPackageName(), null)), null);
        });
        focus.setOnClickListener(v -> { focused = !focused; if (onFocus != null) onFocus.accept(focused); refresh(); });
        vibrate.setOnClickListener(v -> {
            boolean on = audio.getRingerMode() == AudioManager.RINGER_MODE_NORMAL;
            try { audio.setRingerMode(on ? AudioManager.RINGER_MODE_VIBRATE : AudioManager.RINGER_MODE_NORMAL); }
            catch (SecurityException e) { Ui.say(c, "Turn off Do Not Disturb first"); }
            refresh();
        });
        torch.setOnClickListener(v -> { torch(c); refresh(); });
        alerts.setOnClickListener(v -> shade(c));
        net.setOnClickListener(v -> Ui.go(c, new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY), null));
        blue.setOnClickListener(v -> Ui.go(c, new Intent(Settings.ACTION_BLUETOOTH_SETTINGS), null));
        battery.setOnClickListener(v -> Ui.go(c, new Intent(Intent.ACTION_POWER_USAGE_SUMMARY), null));
        more.setOnClickListener(v -> { if (onSettings != null) onSettings.run(); });
        dial.onChange = this::turned;
    }
    private static LinearLayout row(Context c, int height, TextView... all) {
        LinearLayout r = new LinearLayout(c);
        r.setPadding(Ui.px(c, 16), 0, Ui.px(c, 16), 0);
        for (TextView b : all) { LayoutParams l = new LayoutParams(0, Ui.px(c, height), 1); l.setMargins(Ui.px(c, 4), 0, Ui.px(c, 4), 0); b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 14); b.setPadding(0, 0, 0, 0); r.addView(b, l); }
        r.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        return r;
    }
    void refresh() {
        if (mode == 2 && !Settings.System.canWrite(getContext())) mode = 0;
        Ui.paint(volume, mode == 0); Ui.paint(ring, mode == 1); Ui.paint(bright, mode == 2);
        Ui.paint(focus, focused); Ui.paint(torch, torchOn); Ui.paint(vibrate, audio.getRingerMode() != AudioManager.RINGER_MODE_NORMAL);
        if (mode == 2) dial.set(Math.round((float) Math.pow(Settings.System.getInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128) / 255f, 1 / 2.2) * 100));
        else dial.set(Math.round(100f * audio.getStreamVolume(stream()) / audio.getStreamMaxVolume(stream())));
        record.refresh();
    }
    private int stream() { return mode == 1 ? AudioManager.STREAM_RING : AudioManager.STREAM_MUSIC; }
    private void turned(int v) {
        try {
            if (mode == 2) {
                Settings.System.putInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
                Settings.System.putInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, Math.max(2, Math.round((float) Math.pow(v / 100f, 2.2) * 255)));
            } else {
                int to = Math.round(v / 100f * audio.getStreamMaxVolume(stream()));
                if (mode == 1) to = Math.max(1, to); // silence belongs to the Vibrate button
                if (to != audio.getStreamVolume(stream())) audio.setStreamVolume(stream(), to, 0);
            }
        } catch (SecurityException e) { Ui.say(getContext(), "Turn off Do Not Disturb first"); refresh(); }
    }
    static void torch(Context c) {
        CameraManager m = c.getSystemService(CameraManager.class);
        try {
            for (String id : m.getCameraIdList()) {
                if (!Boolean.TRUE.equals(m.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) continue;
                m.setTorchMode(id, !torchOn);
                torchOn = !torchOn;
                return;
            }
            Ui.say(c, "No torch found");
        } catch (CameraAccessException | IllegalArgumentException e) { Ui.say(c, "The torch is busy right now"); }
    }
    /** Opens the phone's own notification shade. */
    @SuppressLint("WrongConstant")
    static void shade(Context c) {
        try { Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(c.getSystemService("statusbar")); }
        catch (ReflectiveOperationException | RuntimeException e) { Ui.say(c, "Swipe down twice from the very top"); }
    }
}
