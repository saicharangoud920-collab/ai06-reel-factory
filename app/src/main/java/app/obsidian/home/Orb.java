package app.obsidian.home;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;

/** The polished black stone with light running round its edge. Used by the vault and by calls. */
class Orb extends View {
    protected final float d;
    private final float radius;
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG), ball = new Paint(Paint.ANTI_ALIAS_FLAG), full = new Paint(Paint.ANTI_ALIAS_FLAG),
        glow = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Drawable picture;
    private String label = "";
    private float angle, light, slide;
    private ValueAnimator change;

    Orb(Context c, float radiusDp) {
        super(c);
        d = Art.dp(c, 1);
        radius = radiusDp * d;
        text.setTypeface(Art.thin); text.setColor(0xFFEDEDF0); text.setTextAlign(Paint.Align.CENTER); text.setTextSize(radius * .6f);
    }
    int size() { return Math.round(radius * 2.9f); }
    void picture(Drawable p) { picture = p; bounds(); invalidate(); }
    void label(String s) { label = s; invalidate(); }
    /** How far the stone has been pushed aside, showing the lit ring behind it. */
    void slide(float x) { slide = x; invalidate(); }
    float light() { return light; }
    void light(float v) { if (change != null) change.cancel(); light = v; invalidate(); }
    void lightTo(float v, int ms) {
        if (change != null) change.cancel();
        change = ValueAnimator.ofFloat(light, v).setDuration(ms);
        change.addUpdateListener(a -> { light = (float) a.getAnimatedValue(); invalidate(); });
        change.start();
    }
    void turn(double seconds, float period) { angle = (float) (seconds % period / period * 360); invalidate(); }

    private void bounds() {
        if (picture == null) return;
        int p = Math.round(radius * .5f);
        picture.setBounds(-p, -p, p, p);
    }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        float m = Math.min(w, h) / 2f, r = radius;
        if (m <= 0) return;
        edge.setShader(new SweepGradient(0, 0, new int[]{0, 0, 0xFF85858C, Color.WHITE, 0xFF85858C, 0, 0}, new float[]{0, .2f, .38f, .5f, .62f, .8f, 1}));
        ball.setShader(new RadialGradient(-r * .36f, -r * .72f, r * 1.7f, new int[]{0xFF3A3A40, 0xFF131316, 0xFF040405}, new float[]{0, .4f, 1}, Shader.TileMode.CLAMP));
        glow.setShader(new RadialGradient(0, 0, m, new int[]{0x59FFFFFF, 0x59FFFFFF, 0x00FFFFFF}, new float[]{0, Math.min(.95f, r / m), 1}, Shader.TileMode.CLAMP));
        full.setShader(new RadialGradient(0, 0, r, new int[]{0xFF1C1C1F, 0xFF1C1C1F, 0xFF8C8C92, Color.WHITE, Color.WHITE}, new float[]{0, .55f, .86f, .96f, 1}, Shader.TileMode.CLAMP));
        bounds();
    }
    @Override protected void onDraw(Canvas k) {
        float r = radius;
        int a = Math.round(Math.max(0, Math.min(1, light)) * 255);
        k.save(); k.translate(getWidth() / 2f, getHeight() / 2f);
        if (a > 0) { glow.setAlpha(a); k.drawCircle(0, 0, Math.min(getWidth(), getHeight()) / 2f, glow); }
        k.save(); k.rotate(angle); k.drawCircle(0, 0, r, edge); k.restore();
        if (a > 0) { full.setAlpha(a); k.drawCircle(0, 0, r, full); }
        k.translate(slide, 0);
        k.drawCircle(0, 0, r - 3 * d, ball);
        if (picture != null) picture.draw(k); else k.drawText(label, 0, text.getTextSize() * .34f, text);
        k.restore();
    }
}
