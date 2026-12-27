package app.obsidian.home;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Matte black metal: soft light falling from the top, fading to deep black, under a very fine grain. */
final class Wall extends Drawable {
    private final Paint light = new Paint(Paint.DITHER_FLAG), grain = new Paint(), foot = new Paint(Paint.DITHER_FLAG);
    private float x, y, w, h;
    private boolean placed;

    Wall(Bitmap noise) { grain.setShader(new BitmapShader(noise, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)); }

    /** For one piece of a larger wall: where the whole wall starts, and its size, so that the pieces match at the joins. */
    void place(float x, float y, float w, float h) {
        if (placed && this.x == x && this.y == y && this.w == w && this.h == h) return;
        placed = true; this.x = x; this.y = y; this.w = w; this.h = h;
        shade();
    }
    @Override protected void onBoundsChange(Rect b) { if (!placed) { x = 0; y = 0; w = b.width(); h = b.height(); shade(); } }
    private void shade() {
        if (w <= 0 || h <= 0) return;
        Matrix m = new Matrix();
        m.setScale(w * 1.15f, h * .78f); m.postTranslate(x + w * .5f, y - h * .06f);
        RadialGradient g = new RadialGradient(0, 0, 1, new int[]{0xFF17171A, 0xFF101012, 0xFF09090A, 0xFF050506}, new float[]{0, .34f, .7f, 1}, Shader.TileMode.CLAMP);
        g.setLocalMatrix(m);
        light.setShader(g);
        foot.setShader(new LinearGradient(0, y + h * .7f, 0, y + h, 0x00000000, 0x8C000000, Shader.TileMode.CLAMP));
        invalidateSelf();
    }
    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        c.drawRect(b, light); c.drawRect(b, foot); c.drawRect(b, grain);
    }
    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @SuppressWarnings("deprecation")
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
