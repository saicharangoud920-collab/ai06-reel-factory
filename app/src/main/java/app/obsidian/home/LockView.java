package app.obsidian.home;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.TextView;

/** Two black doors, a clock, and a stone you hold to unlock. Black liquid rises while charging. */
final class LockView extends ViewGroup {
    private static final PathInterpolator SOFT = new PathInterpolator(.22f, 1, .36f, 1), DOOR = new PathInterpolator(.65f, 0, .2f, 1);
    private final View left, right, beam;
    private final Liquid liquid;
    private final Stone stone;
    private final TextView time, date, hint;
    private final Runnable ask;
    private final float d;
    private boolean opening, running, plugged;
    private int level;
    private CharSequence day = "";

    LockView(Context c, Runnable ask) {
        super(c);
        this.ask = ask;
        d = Art.dp(c, 1);
        left = new View(c); left.setBackground(Art.wall(c));
        right = new View(c); right.setBackground(Art.wall(c));
        beam = new View(c);
        beam.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0, Color.WHITE, Color.WHITE, 0}));
        liquid = new Liquid(c);
        stone = new Stone(c);
        time = text(c, 112, Art.thin, Art.INK); time.setLetterSpacing(-.04f);
        date = text(c, 18, Art.regular, Art.DIM);
        hint = text(c, 16, Art.regular, 0xFFB4B4B9); hint.setText("Hold to unlock");
        for (View v : new View[]{left, right, liquid, time, date, stone, hint, beam}) addView(v);
        reset();
    }
    private static TextView text(Context c, int size, Typeface f, int color) {
        TextView t = new TextView(c);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, size); t.setTypeface(f); t.setTextColor(color);
        t.setGravity(Gravity.CENTER); t.setIncludeFontPadding(false);
        return t;
    }
    void setTime(CharSequence t, CharSequence day) { time.setText(t); this.day = day; words(); }
    void setBattery(int level, boolean plugged) { this.level = level; this.plugged = plugged; liquid.set(level, plugged); words(); }
    private void words() { date.setText(plugged ? day + "\nCharging, " + level + "%" : day + "\n" + level + "%"); requestLayout(); }

    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), MeasureSpec.getSize(h)); }
    private static void put(View v, int x, int y, int w, int h) {
        v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        v.layout(x, y, x + w, y + h);
    }
    private static int tall(View v, int w) {
        v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        return v.getMeasuredHeight();
    }
    @Override protected void onLayout(boolean ch, int l, int t, int r, int b) {
        int w = r - l, h = b - t, half = w / 2, y = Math.round(h * .15f), n = tall(time, w);
        put(left, 0, 0, half, h);
        put(right, half, 0, w - half, h);
        put(liquid, 0, 0, w, h);
        put(time, 0, y, w, n);
        put(date, 0, y + n + Math.round(10 * d), w, tall(date, w));
        int s = Math.round(190 * d), sy = Math.round(h * .9f) - s;
        put(stone, (w - s) / 2, sy, s, s);
        put(hint, 0, sy + s - Math.round(8 * d), w, tall(hint, w));
        int bw = Math.max(2, Math.round(2 * d));
        put(beam, half - bw / 2, 0, bw, h);
    }

    void reset() {
        opening = false;
        for (View v : new View[]{left, right, beam, time, date, stone, hint, liquid}) v.animate().cancel();
        left.setTranslationX(0); right.setTranslationX(0);
        beam.setAlpha(0); beam.setScaleY(0);
        for (View v : new View[]{time, date, stone, hint, liquid}) v.setAlpha(1);
        stone.release();
    }
    void open(Runnable done) {
        if (opening) return;
        opening = true;
        for (View v : new View[]{time, date, stone, hint, liquid}) v.animate().alpha(0).setDuration(240).start();
        beam.setAlpha(1);
        beam.animate().scaleY(1).setDuration(380).setInterpolator(SOFT).withEndAction(() -> {
            beam.animate().alpha(0).setDuration(200).start();
            left.animate().translationX(-left.getWidth() - d).setDuration(850).setInterpolator(DOOR).withLayer().start();
            right.animate().translationX(right.getWidth() + d).setDuration(850).setInterpolator(DOOR).withLayer().withEndAction(done).start();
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
        if (!opening) { stone.turn(now); if (plugged) liquid.flow(now); }
        Choreographer.getInstance().postFrameCallback(frame);
    }

    /** The polished stone. Holding it gathers light around the edge. */
    private final class Stone extends View {
        private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG), ball = new Paint(Paint.ANTI_ALIAS_FLAG), full = new Paint(Paint.ANTI_ALIAS_FLAG), glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Drawable print;
        private float angle, light;
        private ValueAnimator charge;
        private final Runnable held = () -> { performHapticFeedback(HapticFeedbackConstants.CONFIRM); ask.run(); };

        Stone(Context c) {
            super(c);
            print = c.getDrawable(R.drawable.g_finger);
            full.setColor(Color.WHITE);
            setContentDescription("Unlock");
            setOnClickListener(v -> { }); // screen readers use performClick below
        }
        @Override public boolean performClick() { super.performClick(); ask.run(); return true; }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            float m = w / 2f, r = radius();
            edge.setShader(new SweepGradient(m, m, new int[]{0, 0, 0xFF85858C, Color.WHITE, 0xFF85858C, 0, 0}, new float[]{0, .2f, .38f, .5f, .62f, .8f, 1}));
            ball.setShader(new RadialGradient(m - r * .36f, m - r * .72f, r * 1.7f, new int[]{0xFF303035, 0xFF0E0E10, 0xFF030304}, new float[]{0, .4f, 1}, Shader.TileMode.CLAMP));
            glow.setShader(new RadialGradient(m, m, m, new int[]{0x66FFFFFF, 0x66FFFFFF, 0x00FFFFFF}, new float[]{0, r / m, 1}, Shader.TileMode.CLAMP));
            int p = Math.round(r * .5f), k = Math.round(m);
            print.setBounds(k - p, k - p, k + p, k + p);
        }
        private float radius() { return 66 * d; }
        void turn(long now) { angle = (now / 1_000_000 % 6000) * .06f; invalidate(); }
        @Override protected void onDraw(Canvas k) {
            float m = getWidth() / 2f, r = radius();
            if (light > 0) { glow.setAlpha(Math.round(light * 255)); k.drawCircle(m, m, m, glow); }
            int s = k.save();
            k.rotate(angle, m, m); k.drawCircle(m, m, r, edge);
            k.restoreToCount(s);
            if (light > 0) { full.setAlpha(Math.round(light * 255)); k.drawCircle(m, m, r, full); }
            k.drawCircle(m, m, r - (3 + 4 * light) * d, ball);
            print.draw(k);
        }
        private void to(float v, int ms) {
            if (charge != null) charge.cancel();
            charge = ValueAnimator.ofFloat(light, v).setDuration(ms);
            charge.addUpdateListener(a -> { light = (float) a.getAnimatedValue(); invalidate(); });
            charge.start();
        }
        void release() { removeCallbacks(held); to(0, 280); hint.setText("Hold to unlock"); }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (opening) return true;
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) { to(1, 600); hint.setText("Keep holding"); postDelayed(held, 620); }
            else if (a == MotionEvent.ACTION_CANCEL || a == MotionEvent.ACTION_UP && e.getEventTime() - e.getDownTime() < 620) release();
            return true;
        }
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
        void set(int level, boolean plugged) { target = .08f + level / 100f * .5f; if (!plugged) shown = 0; on = plugged; invalidate(); }
        void flow(long now) { t = now / 1e9 % 10000; shown += (target - shown) * .025f; invalidate(); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            body.setShader(new LinearGradient(0, h * .4f, 0, h, new int[]{0xFF242428, 0xFF0C0C0E, 0xFF020203}, new float[]{0, .35f, 1}, Shader.TileMode.CLAMP));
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
