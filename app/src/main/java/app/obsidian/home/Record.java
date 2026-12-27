package app.obsidian.home;

import android.content.Context;
import android.graphics.*;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A small black record with previous, play and next. It spins while music plays. */
final class Record extends LinearLayout {
    private final Disc disc;
    private final TextView play;
    private boolean on;
    private final Runnable look = this::refresh;

    Record(Context c) {
        super(c);
        setGravity(Gravity.CENTER);
        disc = new Disc(c);
        addView(disc, new LayoutParams(Ui.px(c, 64), Ui.px(c, 64)));
        add(c, "Previous", KeyEvent.KEYCODE_MEDIA_PREVIOUS);
        play = add(c, "Play", KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        add(c, "Next", KeyEvent.KEYCODE_MEDIA_NEXT);
    }
    private TextView add(Context c, String s, int code) {
        TextView t = Ui.button(c, s);
        t.setOnClickListener(v -> { Media.key(c, code); removeCallbacks(look); postDelayed(look, 450); });
        LayoutParams l = new LayoutParams(Ui.px(c, 84), Ui.px(c, 48));
        l.setMarginStart(Ui.px(c, 8));
        addView(t, l);
        return t;
    }
    void refresh() {
        on = Media.playing(getContext());
        play.setText(on ? "Pause" : "Play");
        disc.spin();
    }
    boolean playing() { return on; }
    @Override protected void onDetachedFromWindow() { removeCallbacks(look); super.onDetachedFromWindow(); }

    private final class Disc extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), shine = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean turning; private float a; private double last;
        private final Choreographer.FrameCallback f = this::step;
        Disc(Context c) { super(c); }
        void spin() { if (on && !turning) { turning = true; last = 0; Choreographer.getInstance().postFrameCallback(f); } invalidate(); }
        private void step(long n) {
            if (!on || !isShown()) { turning = false; return; }
            double t = Ui.seconds(n);
            if (last > 0) a = (a + (float) (t - last) * 110) % 360;
            last = t; invalidate();
            Choreographer.getInstance().postFrameCallback(f);
        }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            shine.setShader(new SweepGradient(w / 2f, h / 2f, new int[]{0, 0x44FFFFFF, 0, 0, 0x33FFFFFF, 0, 0}, new float[]{0, .1f, .2f, .5f, .6f, .7f, 1}));
        }
        @Override protected void onDraw(Canvas k) {
            float m = getWidth() / 2f, r = m - 1;
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF080809); k.drawCircle(m, m, r, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1); p.setColor(0xFF1D1D20);
            for (float q = r * .45f; q < r; q += r * .075f) k.drawCircle(m, m, q, p);
            p.setColor(0xFF3A3A3F); k.drawCircle(m, m, r, p);
            k.drawCircle(m, m, r, shine);
            k.save(); k.rotate(a, m, m);
            p.setStyle(Paint.Style.FILL); p.setColor(0xFFEDEDF0); k.drawCircle(m, m, r * .34f, p);
            p.setColor(0xFF8E8E95); k.drawArc(m - r * .34f, m - r * .34f, m + r * .34f, m + r * .34f, 0, 180, true, p);
            k.restore();
            p.setColor(0xFF050506); k.drawCircle(m, m, r * .06f, p);
        }
    }
}
