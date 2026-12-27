package app.obsidian.home;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.TextView;

/** Two black doors, a clock, and a stone you touch to unlock. Black liquid rises while charging. */
final class LockView extends ViewGroup {
    interface Host { void unlock(); void camera(); }
    private static final PathInterpolator DOOR = new PathInterpolator(.65f, 0, .2f, 1);
    private final View left, right, beam;
    private final View[] front;
    private final Liquid liquid;
    private final Stone stone;
    private final Record record;
    private final TextView time, date, hint, torch, camera;
    private final Host host;
    private final float d;
    private boolean opening, running, plugged, music;

    LockView(Context c, Host h) {
        super(c);
        host = h;
        d = Art.dp(c, 1);
        left = new View(c); left.setBackground(Art.wall(c));
        right = new View(c); right.setBackground(Art.wall(c));
        beam = new View(c);
        beam.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0, Color.WHITE, Color.WHITE, 0}));
        liquid = new Liquid(c);
        stone = new Stone(c);
        time = Ui.text(c, 112, Art.thin, Art.INK); time.setLetterSpacing(-.04f); time.setGravity(Gravity.CENTER);
        date = Ui.text(c, 18, Art.regular, 0xFFB4B4B9); date.setGravity(Gravity.CENTER); date.setLineSpacing(4 * d, 1);
        hint = Ui.text(c, 16, Art.regular, 0xFFC4C4C9); hint.setGravity(Gravity.CENTER);
        record = new Record(c);
        torch = Ui.button(c, "Torch"); torch.setOnClickListener(v -> Panel.torch(c));
        camera = Ui.button(c, "Camera"); camera.setOnClickListener(v -> host.camera());
        front = new View[]{liquid, time, date, record, stone, hint, torch, camera};
        addView(left); addView(right);
        for (View v : front) addView(v);
        addView(beam);
        reset();
    }
    void set(CharSequence t, CharSequence day, int level, boolean plugged, boolean music) {
        this.plugged = plugged; this.music = music;
        time.setText(t); date.setText(day);
        liquid.set(level, plugged);
        record.setVisibility(music ? VISIBLE : GONE);
        record.refresh();
        requestLayout();
    }

    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), MeasureSpec.getSize(h)); }
    @Override protected void onLayout(boolean ch, int l, int t, int r, int b) {
        int w = r - l, h = b - t, half = w / 2, y = Math.round(h * .13f), n = HomeView.tall(time, w);
        ((Wall) left.getBackground()).place(0, 0, w, h); ((Wall) right.getBackground()).place(-half, 0, w, h);
        HomeView.put(left, 0, 0, half, h);
        HomeView.put(right, half, 0, w - half, h);
        HomeView.put(liquid, 0, 0, w, h);
        HomeView.put(time, 0, y, w, n);
        int dy = y + n + Math.round(10 * d), dh = HomeView.tall(date, w);
        HomeView.put(date, 0, dy, w, dh);
        if (music) HomeView.put(record, 0, dy + dh + Math.round(26 * d), w, Math.round(66 * d));
        int s = stone.size(), sy = Math.round(h * .89f) - s;
        HomeView.put(stone, (w - s) / 2, sy, s, s);
        HomeView.put(hint, 0, sy + s - Math.round(18 * d), w, HomeView.tall(hint, w));
        int bw = Math.round(84 * d), bh = Math.round(48 * d), by = h - bh - Math.round(30 * d);
        HomeView.put(torch, Math.round(20 * d), by, bw, bh);
        HomeView.put(camera, w - bw - Math.round(20 * d), by, bw, bh);
        int line = Math.max(2, Math.round(2 * d));
        HomeView.put(beam, half - line / 2, 0, line, h);
    }

    void reset() {
        opening = false;
        for (View v : new View[]{left, right, beam}) v.animate().cancel();
        left.setTranslationX(0); right.setTranslationX(0);
        beam.setAlpha(0); beam.setScaleY(0);
        for (View v : front) { v.animate().cancel(); v.setAlpha(1); }
        stone.release();
    }
    void open(Runnable done) {
        if (opening) return;
        opening = true;
        for (View v : front) v.animate().alpha(0).setDuration(240).start();
        beam.setAlpha(1);
        beam.animate().scaleY(1).setDuration(360).setInterpolator(Ui.SOFT).withEndAction(() -> {
            beam.animate().alpha(0).setDuration(200).start();
            left.animate().translationX(-left.getWidth() - d).setDuration(820).setInterpolator(DOOR).withLayer().start();
            right.animate().translationX(right.getWidth() + d).setDuration(820).setInterpolator(DOOR).withLayer().withEndAction(done).start();
        }).start();
    }

    // ---- moving light and liquid, only while the screen is on ----
    private final Choreographer.FrameCallback frame = this::step;
    void run(boolean on) {
        if (on == running) return;
        running = on;
        if (on) Choreographer.getInstance().postFrameCallback(frame); else Choreographer.getInstance().removeFrameCallback(frame);
    }
    private void step(long now) {
        if (!running) return;
        if (!opening) { double t = Ui.seconds(now); stone.turn(t, 6); if (plugged) liquid.flow(t); }
        Choreographer.getInstance().postFrameCallback(frame);
    }

    /** One touch lights the stone and hands over to the phone's own unlock screen, where the real scanner is. */
    private final class Stone extends Orb {
        Stone(Context c) {
            super(c, 66);
            picture(c.getDrawable(R.drawable.g_finger));
            setContentDescription("Unlock");
        }
        @Override public boolean performClick() { super.performClick(); go(); return true; } // also for screen readers
        void release() { lightTo(0, 280); hint.setText("Touch to unlock"); }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN && !opening) performClick();
            return true;
        }
    }
    private void go() {
        if (opening) return;
        stone.lightTo(1, 200); hint.setText("Use your fingerprint or PIN");
        stone.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
        host.unlock();
    }
    private float downY;
    /** A swipe up anywhere unlocks too. */
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) downY = e.getY();
        else if (e.getActionMasked() == MotionEvent.ACTION_UP && downY - e.getY() > 90 * d) go();
        return true;
    }

    /** Black liquid with a silver edge, as high as the battery level. */
    private final class Liquid extends View {
        private final Path wave = new Path(), back = new Path();
        private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG), far = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean on; private float target, shown; private double t;
        Liquid(Context c) {
            super(c);
            far.setColor(0xFF1E1E22);
            rim.setStyle(Paint.Style.STROKE); rim.setStrokeWidth(1.6f * d); rim.setColor(0xFFE2E2E6);
        }
        void set(int level, boolean plugged) { target = .06f + level / 100f * .5f; if (!plugged) shown = 0; on = plugged; invalidate(); }
        void flow(double now) { t = now % 10000; shown += (target - shown) * .025f; invalidate(); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            body.setShader(new LinearGradient(0, h * .4f, 0, h, new int[]{0xFF2C2C31, 0xFF101013, 0xFF030304}, new float[]{0, .35f, 1}, Shader.TileMode.CLAMP));
        }
        private void shape(Path p, double phase, float amp, boolean close) {
            float w = getWidth(), h = getHeight(), y = h * (1 - shown), step = w / 40f;
            p.rewind();
            for (int i = 0; i <= 40; i++) {
                float x = i * step, v = y + amp * (float) Math.sin(x / w * 2 * Math.PI * 1.1 + phase);
                if (i == 0) p.moveTo(x, v); else p.lineTo(x, v);
            }
            if (close) { p.lineTo(w, h); p.lineTo(0, h); p.close(); }
        }
        @Override protected void onDraw(Canvas k) {
            if (!on) return;
            shape(back, -t * .8, 13 * d, true); k.drawPath(back, far);
            shape(wave, t * 1.25, 10 * d, true); k.drawPath(wave, body);
            shape(wave, t * 1.25, 10 * d, false); k.drawPath(wave, rim);
        }
    }
}
