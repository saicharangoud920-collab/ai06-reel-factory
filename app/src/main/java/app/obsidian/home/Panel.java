package app.obsidian.home;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.function.Consumer;

/** Our own controls: a dial for volume and brightness, and four buttons. */
final class Panel extends LinearLayout {
    private final Dial dial;
    private final TextView volume, bright, focus, torch, vibrate, wifi;
    private final AudioManager audio;
    private boolean light, focused, torchOn;
    Consumer<Boolean> onFocus;

    Panel(Context c) {
        super(c);
        audio = c.getSystemService(AudioManager.class);
        setOrientation(VERTICAL); setGravity(Gravity.CENTER); setClickable(true);
        setBackground(Art.wall(c));
        int d = Math.round(Art.dp(c, 1));
        LinearLayout modes = new LinearLayout(c);
        volume = button(c, "Volume"); bright = button(c, "Brightness");
        LayoutParams m = new LayoutParams(130 * d, 48 * d); m.setMargins(5 * d, 0, 5 * d, 0);
        modes.addView(volume, m); modes.addView(bright, new LayoutParams(m));
        addView(modes, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        dial = new Dial(c);
        LayoutParams p = new LayoutParams(290 * d, 290 * d); p.setMargins(0, 44 * d, 0, 48 * d);
        addView(dial, p);
        LinearLayout row = new LinearLayout(c);
        row.setPadding(16 * d, 0, 16 * d, 0);
        focus = button(c, "Focus"); vibrate = button(c, "Vibrate"); torch = button(c, "Torch"); wifi = button(c, "Internet");
        for (TextView b : new TextView[]{focus, vibrate, torch, wifi}) {
            LayoutParams l = new LayoutParams(0, 62 * d, 1); l.setMargins(4 * d, 0, 4 * d, 0);
            row.addView(b, l);
        }
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        volume.setOnClickListener(v -> { light = false; refresh(); });
        bright.setOnClickListener(v -> {
            if (Settings.System.canWrite(c)) { light = true; refresh(); }
            else open(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.fromParts("package", c.getPackageName(), null)));
        });
        focus.setOnClickListener(v -> { focused = !focused; if (onFocus != null) onFocus.accept(focused); refresh(); });
        vibrate.setOnClickListener(v -> {
            boolean on = audio.getRingerMode() == AudioManager.RINGER_MODE_NORMAL;
            try { audio.setRingerMode(on ? AudioManager.RINGER_MODE_VIBRATE : AudioManager.RINGER_MODE_NORMAL); }
            catch (SecurityException e) { say("Do Not Disturb is on, so Samsung controls this"); }
            refresh();
        });
        torch.setOnClickListener(v -> torch());
        wifi.setOnClickListener(v -> open(new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)));
        dial.onChange = v -> { if (light) setBrightness(v); else setVolume(v); };
    }
    private TextView button(Context c, String s) {
        TextView t = new TextView(c);
        t.setText(s); t.setTypeface(Art.bold); t.setTextSize(15); t.setGravity(Gravity.CENTER); t.setMaxLines(1);
        paint(t, false);
        return t;
    }
    private void paint(TextView t, boolean on) {
        GradientDrawable g = on ? new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFFF4F4F6, 0xFFA9A9AF}) : new GradientDrawable();
        if (!on) { g.setColor(0xFF0A0A0B); g.setStroke(Math.round(Art.dp(getContext(), 1)), 0xFF29292C); }
        g.setCornerRadius(Art.dp(getContext(), 20));
        t.setBackground(g); t.setTextColor(on ? 0xFF0B0B0C : 0xFFB5B5BA); t.setSelected(on);
    }
    void refresh() {
        if (light && !Settings.System.canWrite(getContext())) light = false;
        paint(volume, !light); paint(bright, light); paint(focus, focused); paint(torch, torchOn);
        paint(vibrate, audio.getRingerMode() != AudioManager.RINGER_MODE_NORMAL);
        int s = AudioManager.STREAM_MUSIC;
        if (light) dial.set(Math.round((float) Math.pow(Settings.System.getInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128) / 255f, 1 / 2.2) * 100));
        else dial.set(Math.round(100f * audio.getStreamVolume(s) / audio.getStreamMaxVolume(s)));
    }
    private void setVolume(int v) {
        int s = AudioManager.STREAM_MUSIC, to = Math.round(v / 100f * audio.getStreamMaxVolume(s));
        if (to != audio.getStreamVolume(s)) audio.setStreamVolume(s, to, 0);
    }
    private void setBrightness(int v) {
        try {
            Settings.System.putInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
            Settings.System.putInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, Math.max(2, Math.round((float) Math.pow(v / 100f, 2.2) * 255)));
        } catch (SecurityException e) { light = false; refresh(); }
    }
    private void torch() {
        CameraManager m = getContext().getSystemService(CameraManager.class);
        try {
            for (String id : m.getCameraIdList()) {
                if (!Boolean.TRUE.equals(m.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) continue;
                m.setTorchMode(id, !torchOn);
                torchOn = !torchOn;
                refresh();
                return;
            }
        } catch (CameraAccessException | IllegalArgumentException e) { say("The torch is busy right now"); }
    }
    private void open(Intent i) { try { getContext().startActivity(i); } catch (ActivityNotFoundException e) { say("This phone has no such page"); } }
    private void say(String s) { Toast.makeText(getContext(), s, Toast.LENGTH_SHORT).show(); }
}
