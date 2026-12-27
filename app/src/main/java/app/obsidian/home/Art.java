package app.obsidian.home;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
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
        int[] px = new int[256 * 256];
        Random r = new Random(7);
        for (int i = 0; i < px.length; i++) px[i] = r.nextBoolean() ? Color.argb(r.nextInt(7), 255, 255, 255) : Color.argb(r.nextInt(16), 0, 0, 0);
        grain = Bitmap.createBitmap(px, 256, 256, Bitmap.Config.ARGB_8888);
    }

    static Wall wall(Context c) { return new Wall(grain); }

    /** A raised black surface: lighter at the top edge, darker below. For buttons, fields and menus. */
    static Drawable raised(Context c, float... radii) {
        GradientDrawable rim = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF3D3D43, 0xFF222226, 0xFF151517});
        GradientDrawable face = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF19191C, 0xFF111113, 0xFF0B0B0C});
        rim.setCornerRadii(radii); face.setCornerRadii(radii);
        rim.setDither(true); face.setDither(true);
        LayerDrawable l = new LayerDrawable(new Drawable[]{rim, face});
        int one = Math.max(1, Math.round(dp(c, 1)));
        l.setLayerInset(1, one, one, one, one);
        return l;
    }
    static Drawable raised(Context c, float radiusDp) { float r = dp(c, radiusDp); return raised(c, r, r, r, r, r, r, r, r); }

    /** The soft shadow under every icon, painted once and shared. */
    static Bitmap shadow(int tile) {
        if (shadow != null && shadowFor == tile) return shadow;
        int pad = tile / 3, n = tile + 2 * pad;
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xD9000000); p.setMaskFilter(new BlurMaskFilter(tile * .13f, BlurMaskFilter.Blur.NORMAL));
        new Canvas(b).drawRoundRect(pad + tile * .03f, pad + tile * .12f, pad + tile * .97f, pad + tile * 1.1f, tile * .32f, tile * .32f, p);
        shadow = b; shadowFor = tile;
        return b;
    }
    private static Bitmap shadow; private static int shadowFor;

    static float dp(Context c, float v) { return v * c.getResources().getDisplayMetrics().density; }

    /** Paints one icon tile. Runs on a background thread. */
    static Bitmap tile(Context c, AppItem a, int s, int mode) {
        Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(out);
        boolean lit = mode == LEFT || mode == RIGHT;
        float x0 = mode == RIGHT ? s : 0, x1 = s - x0, rad = s * .32f, line = Math.max(1f, s / 64f);
        RectF box = new RectF(line / 2, line / 2, s - line / 2, s - line / 2);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (lit) p.setShader(ramp(x0, x1, s, 0xFF3A3A3F, 0xFF121214, .75f)); else p.setShader(new LinearGradient(0, 0, 0, s, new int[]{0xFF1B1B1E, 0xFF111113, 0xFF09090A}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP));
        p.setDither(true);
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
            if (lit) ink.setShader(ramp(x0, x1, s, 0xFFFFFFFF, 0xFF9D9DA3, 1f)); else ink.setColor(mode == FLAT ? 0xFFC4C4CA : 0xFF8B8B91);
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
        if (lit) e.setShader(ramp(x0, x1, s, 0xFFE2E2E6, 0xFF232326, .75f)); else e.setShader(new LinearGradient(0, 0, 0, s, new int[]{0xFF45454B, 0xFF232327, 0xFF141416}, new float[]{0, .45f, 1}, Shader.TileMode.CLAMP));
        k.drawRoundRect(box, rad, rad, e);
        return out;
    }

    private static Shader ramp(float x0, float x1, float s, int a, int b, float end) {
        return new LinearGradient(x0, 0, x1, s, new int[]{a, b, b}, new float[]{0, end, 1}, Shader.TileMode.CLAMP);
    }
}
