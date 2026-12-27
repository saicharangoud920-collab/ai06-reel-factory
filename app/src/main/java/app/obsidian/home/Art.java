package app.obsidian.home;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import java.util.Random;

/** Everything that gives the matte black look. */
final class Art {
    static final int WALL = 0xFF050506, INK = 0xFFF2F1EE, DIM = 0xFFA3A3A6;
    static final int FLAT = 0, DARK = 1, LEFT = 2, RIGHT = 3;
    static Typeface thin, regular, bold;
    private static Bitmap grain;

    static void init(Context c) {
        if (thin != null) return;
        thin = Typeface.createFromAsset(c.getAssets(), "thin.ttf");
        regular = Typeface.createFromAsset(c.getAssets(), "regular.ttf");
        bold = Typeface.createFromAsset(c.getAssets(), "bold.ttf");
        int[] px = new int[128 * 128];
        Random r = new Random(7);
        for (int i = 0; i < px.length; i++) px[i] = Color.argb(r.nextInt(8), 255, 255, 255);
        grain = Bitmap.createBitmap(px, 128, 128, Bitmap.Config.ARGB_8888);
    }

    static Drawable wall(Context c) {
        BitmapDrawable g = new BitmapDrawable(c.getResources(), grain);
        g.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        return new LayerDrawable(new Drawable[]{new ColorDrawable(WALL), g});
    }

    static float dp(Context c, float v) { return v * c.getResources().getDisplayMetrics().density; }

    /** Paints one icon tile. Runs on a background thread. */
    static Bitmap tile(Context c, AppItem a, int s, int mode) {
        Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(out);
        boolean lit = mode == LEFT || mode == RIGHT;
        float x0 = mode == RIGHT ? s : 0, x1 = s - x0, rad = s * .32f, line = Math.max(1f, s / 64f);
        RectF box = new RectF(line / 2, line / 2, s - line / 2, s - line / 2);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (lit) p.setShader(ramp(x0, x1, s, 0xFF313135, 0xFF0E0E10, .7f)); else p.setColor(0xFF0A0A0B);
        k.drawRoundRect(box, rad, rad, p);

        Drawable mono = null, icon = null;
        if (a.glyph != 0) mono = c.getDrawable(a.glyph);
        else {
            try { icon = c.getPackageManager().getActivityIcon(a.name); }
            catch (PackageManager.NameNotFoundException e) { icon = c.getPackageManager().getDefaultActivityIcon(); }
            if (icon instanceof AdaptiveIconDrawable) mono = ((AdaptiveIconDrawable) icon).getMonochrome();
        }
        if (mono != null) {
            int in = Math.round(a.glyph != 0 ? s * .23f : -s * .25f);
            mono = mono.mutate();
            mono.setTint(Color.WHITE);
            mono.setBounds(in, in, s - in, s - in);
            int save = k.saveLayer(0, 0, s, s, null);
            mono.draw(k);
            Paint ink = new Paint();
            ink.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
            if (lit) ink.setShader(ramp(x0, x1, s, 0xFFFFFFFF, 0xFF9D9DA3, 1f)); else ink.setColor(mode == FLAT ? 0xFFC4C4CA : 0xFF7D7D83);
            k.drawPaint(ink);
            k.restoreToCount(save);
        } else {
            // No single-colour version exists: turn the app's own icon to silver.
            int in = Math.round(s * .21f), w = s - 2 * in;
            Bitmap b = Bitmap.createBitmap(w, w, Bitmap.Config.ARGB_8888);
            icon.setBounds(0, 0, w, w);
            icon.draw(new Canvas(b));
            float v = lit ? 1f : mode == FLAT ? .8f : .52f;
            ColorMatrix m = new ColorMatrix();
            m.setSaturation(0);
            m.postConcat(new ColorMatrix(new float[]{v, 0, 0, 0, 0, 0, v, 0, 0, 0, 0, 0, v, 0, 0, 0, 0, 0, 1, 0}));
            Paint g = new Paint(Paint.FILTER_BITMAP_FLAG);
            g.setColorFilter(new ColorMatrixColorFilter(m));
            k.drawBitmap(b, in, in, g);
        }
        Paint e = new Paint(Paint.ANTI_ALIAS_FLAG);
        e.setStyle(Paint.Style.STROKE);
        e.setStrokeWidth(line);
        if (lit) e.setShader(ramp(x0, x1, s, 0xFFE2E2E6, 0xFF232326, .75f)); else e.setColor(mode == FLAT ? 0xFF2A2A2E : 0xFF1D1D20);
        k.drawRoundRect(box, rad, rad, e);
        return out;
    }

    private static Shader ramp(float x0, float x1, float s, int a, int b, float end) {
        return new LinearGradient(x0, 0, x1, s, new int[]{a, b, b}, new float[]{0, end, 1}, Shader.TileMode.CLAMP);
    }

    /** A soft, bright version of an app's colour, for the light inside the wall. */
    static int glow(int color, String pkg) {
        int[] own = {0xFF7CC7FF, 0xFF8FE3A9, 0xFFFFB27A, 0xFFFF9DB0, 0xFFE2E2E6};
        float[] h = new float[3];
        Color.colorToHSV(color, h);
        if (color == 0 || h[1] < .15f) return own[Math.floorMod(pkg.hashCode(), own.length)];
        return Color.HSVToColor(new float[]{h[0], Math.min(h[1], .5f), 1f});
    }
}
