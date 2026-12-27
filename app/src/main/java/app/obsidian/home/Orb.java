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
        if (picture == null || getWidth() == 0) return;
        int p = Math.round(radius * .5f), m = getWidth() / 2;
        picture.setBounds(m - p, m - p, m + p, m + p);
    }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        float m = w / 2f, r = radius;
        edge.setShader(new SweepGradient(m, m, new int[]{0, 0, 0xFF85858C, Color.WHITE, 0xFF85858C, 0, 0}, new float[]{0, .2f, .38f, .5f, .62f, .8f, 1}));
        ball.setShader(new RadialGradient(m - r * .36f, m - r * .72f, r * 1.7f, new int[]{0xFF303035, 0xFF0E0E10, 0xFF030304}, new float[]{0, .4f, 1}, Shader.TileMode.CLAMP));
        glow.setShader(new RadialGradient(m, m, m, new int[]{0x59FFFFFF, 0x59FFFFFF, 0x00FFFFFF}, new float[]{0, r / m, 1}, Shader.TileMode.CLAMP));
        full.setShader(new RadialGradient(m, m, r, new int[]{0xFF1C1C1F, 0xFF1C1C1F, 0xFF8C8C92, Color.WHITE, Color.WHITE}, new float[]{0, .55f, .86f, .96f, 1}, Shader.TileMode.CLAMP));
        bounds();
    }
    @Override protected void onDraw(Canvas k) {
        float m = getWidth() / 2f, r = radius;
        int a = Math.round(Math.max(0, Math.min(1, light)) * 255);
        if (a > 0) { glow.setAlpha(a); k.drawCircle(m, m, m, glow); }
        k.save(); k.rotate(angle, m, m); k.drawCircle(m, m, r, edge); k.restore();
        if (a > 0) { full.setAlpha(a); k.drawCircle(m, m, r, full); }
        k.save(); k.translate(slide, 0);
        k.drawCircle(m, m, r - 3 * d, ball);
        if (picture != null) picture.draw(k);
        else k.drawText(label, m, m + text.getTextSize() * .34f, text);
        k.restore();
    }
}
