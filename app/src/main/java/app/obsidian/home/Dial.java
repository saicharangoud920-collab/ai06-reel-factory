package app.obsidian.home;

import android.content.Context;
import android.graphics.*;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import java.util.function.IntConsumer;

/** A black metal knob, 0 to 100. */
final class Dial extends View {
    private final Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG), ball = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private float value, last;
    IntConsumer onChange;

    Dial(Context c) {
        super(c);
        d = Art.dp(c, 1);
        tick.setStrokeWidth(2 * d); tick.setStrokeCap(Paint.Cap.ROUND);
        rim.setStyle(Paint.Style.STROKE); rim.setStrokeWidth(d); rim.setColor(0xFF3C3C41);
        text.setTypeface(Art.thin); text.setTextSize(76 * d); text.setColor(Art.INK); text.setTextAlign(Paint.Align.CENTER);
    }
    void set(int v) { value = Math.max(0, Math.min(100, v)); setContentDescription(Math.round(value) + " percent"); invalidate(); }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        float m = w / 2f, r = m * .76f;
        ball.setShader(new RadialGradient(m - r * .36f, m - r * .72f, r * 1.8f, new int[]{0xFF2E2E32, 0xFF111113, 0xFF050506}, new float[]{0, .4f, 1}, Shader.TileMode.CLAMP));
    }
    @Override protected void onDraw(Canvas k) {
        float m = getWidth() / 2f, r = m * .76f;
        for (int i = 0; i <= 40; i++) {
            tick.setColor(value > 0 && i * 2.5f <= value ? Color.WHITE : 0xFF36363A);
            int s = k.save();
            k.rotate(-135 + i * 6.75f, m, m); k.drawLine(m, 3 * d, m, 14 * d, tick);
            k.restoreToCount(s);
        }
        k.drawCircle(m, m, r, ball); k.drawCircle(m, m, r, rim);
        int s = k.save();
        k.rotate(-135 + value * 2.7f, m, m);
        tick.setColor(Color.WHITE); tick.setStrokeWidth(4 * d); k.drawLine(m, m - r * .88f, m, m - r * .68f, tick); tick.setStrokeWidth(2 * d);
        k.restoreToCount(s);
        k.drawText(String.valueOf(Math.round(value)), m, m + 26 * d, text);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        float a = (float) Math.toDegrees(Math.atan2(e.getY() - getHeight() / 2f, e.getX() - getWidth() / 2f));
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { last = a; getParent().requestDisallowInterceptTouchEvent(true); }
        else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            float by = a - last; if (by > 180) by -= 360; if (by < -180) by += 360;
            last = a;
            int before = Math.round(value);
            value = Math.max(0, Math.min(100, value + by / 2.7f));
            int now = Math.round(value);
            if (now != before) {
                if (now / 5 != before / 5) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                if (onChange != null) onChange.accept(now);
            }
            invalidate();
        }
        return true;
    }
}
