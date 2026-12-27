package app.obsidian.home;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Matte black metal: soft light falling from the top, fading to deep black, under a very fine grain. Painted once, then reused by every screen. */
final class Wall extends Drawable {
    private static Bitmap painted;
    private final Bitmap noise;
    private final Paint copy = new Paint();
    private int x, y, w, h;
    private boolean placed;

    Wall(Bitmap noise) { this.noise = noise; }

    /** For one piece of a larger wall: where the whole wall starts, and its size, so that the pieces match at the joins. */
    void place(int x, int y, int w, int h) {
        if (placed && this.x == x && this.y == y && this.w == w && this.h == h) return;
        placed = true; this.x = x; this.y = y; this.w = w; this.h = h;
        invalidateSelf();
    }
    @Override protected void onBoundsChange(Rect b) { if (!placed) { x = 0; y = 0; w = b.width(); h = b.height(); } }

    private static synchronized Bitmap paint(int w, int h, Bitmap noise) {
        if (painted != null && painted.getWidth() == w && painted.getHeight() == h) return painted;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint light = new Paint(Paint.DITHER_FLAG), foot = new Paint(Paint.DITHER_FLAG), grain = new Paint();
        Matrix m = new Matrix();
        m.setScale(w * 1.15f, h * .78f); m.postTranslate(w * .5f, -h * .06f);
        RadialGradient g = new RadialGradient(0, 0, 1, new int[]{0xFF17171A, 0xFF101012, 0xFF09090A, 0xFF050506}, new float[]{0, .34f, .7f, 1}, Shader.TileMode.CLAMP);
        g.setLocalMatrix(m);
        light.setShader(g);
        foot.setShader(new LinearGradient(0, h * .7f, 0, h, 0x00000000, 0x8C000000, Shader.TileMode.CLAMP));
        grain.setShader(new BitmapShader(noise, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        c.drawPaint(light); c.drawPaint(foot); c.drawPaint(grain);
        b.setHasAlpha(false);
        painted = b;
        return b;
    }
    @Override public void draw(Canvas c) {
        if (w <= 0 || h <= 0) return;
        Rect b = getBounds();
        c.save(); c.clipRect(b);
        c.drawBitmap(paint(w, h, noise), b.left + x, b.top + y, copy);
        c.restore();
    }
    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @SuppressWarnings("deprecation")
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
