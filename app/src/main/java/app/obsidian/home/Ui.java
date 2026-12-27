package app.obsidian.home;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.animation.PathInterpolator;
import android.widget.TextView;
import android.widget.Toast;

/** Small helpers shared by every screen, so they all look and move the same. */
final class Ui {
    static final PathInterpolator SOFT = new PathInterpolator(.22f, 1, .36f, 1), CUT = new PathInterpolator(.5f, 0, .15f, 1);
    private Ui() { }

    static int px(Context c, float dp) { return Math.round(Art.dp(c, dp)); }
    static TextView text(Context c, float size, Typeface f, int color) {
        TextView t = new TextView(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size); t.setTypeface(f); t.setTextColor(color); t.setIncludeFontPadding(false);
        return t;
    }
    static TextView button(Context c, String s) {
        TextView t = text(c, 15, Art.bold, Art.INK);
        t.setText(s); t.setGravity(Gravity.CENTER); t.setMaxLines(1); t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(px(c, 8), 0, px(c, 8), 0);
        t.setClickable(true); t.setDefaultFocusHighlightEnabled(false);
        paint(t, false);
        return t;
    }
    static void paint(TextView t, boolean on) {
        Context c = t.getContext();
        if (on) {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFFF6F6F8, 0xFFD2D2D7, 0xFFABABB1});
            g.setCornerRadius(Art.dp(c, 24)); g.setDither(true);
            t.setBackground(g);
        } else t.setBackground(Art.raised(c, 24));
        t.setTextColor(on ? 0xFF0B0B0C : 0xFFDADADD); t.setSelected(on);
    }
    /** Continuous motion follows the phone's own animation speed setting, and stops when animations are off. */
    static double seconds(long frameNanos) {
        float s = ValueAnimator.getDurationScale();
        return s <= 0 ? 0 : frameNanos / 1e9 / s;
    }
    /** A pause that keeps step with the animations around it. */
    static long ms(long n) { return (long) (n * ValueAnimator.getDurationScale()); }
    static void hideBars(Activity a, int which) {
        WindowInsetsController w = a.getWindow().getInsetsController();
        if (w == null) return;
        w.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        w.hide(which);
    }
    static int bottomInset(View v) {
        WindowInsets i = v.getRootWindowInsets();
        return i == null ? 0 : i.getInsets(WindowInsets.Type.systemBars()).bottom;
    }
    static void say(Context c, String s) { Toast.makeText(c, s, Toast.LENGTH_SHORT).show(); }
    static boolean go(Context c, Intent i, Bundle options) {
        try { c.startActivity(i, options); return true; }
        catch (ActivityNotFoundException | SecurityException e) { say(c, "This cannot be opened on this phone"); return false; }
    }
    static String initials(String n) {
        if (n == null) return "";
        StringBuilder b = new StringBuilder();
        for (String w : n.trim().split("\\s+")) if (!w.isEmpty() && Character.isLetter(w.codePointAt(0)) && b.length() < 3) b.appendCodePoint(Character.toUpperCase(w.codePointAt(0)));
        return b.length() > 2 ? b.substring(0, 2) : b.toString();
    }
}
