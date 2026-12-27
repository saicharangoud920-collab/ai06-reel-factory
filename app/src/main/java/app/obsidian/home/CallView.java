package app.obsidian.home;

import android.content.Context;
import android.graphics.*;
import android.text.TextUtils;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** One call. Incoming: the stone rises out of the depth and waves close in. Outgoing: it lifts off and waves travel away. */
final class CallView extends ViewGroup {
    interface Slide { void answer(); void decline(); }
    private final float d;
    private final Waves waves;
    private final Stone stone;
    private final TextView name, status, hint;
    final TextView second;
    final LinearLayout buttons;
    private Slide slide;
    private boolean small, incoming, live, ringing, started, ended, running;

    CallView(Context c) {
        super(c);
        d = Art.dp(c, 1);
        setBackground(Art.wall(c));
        waves = new Waves(c); stone = new Stone(c);
        second = Ui.button(c, ""); second.setVisibility(GONE);
        name = Ui.text(c, 38, Art.thin, Art.INK); name.setGravity(Gravity.CENTER); name.setMaxLines(2); name.setEllipsize(TextUtils.TruncateAt.END);
        status = Ui.text(c, 17, Art.regular, 0xFFBEBEC3); status.setGravity(Gravity.CENTER); status.setMaxLines(2);
        hint = Ui.text(c, 15, Art.regular, 0xFFA8A8AD); hint.setGravity(Gravity.CENTER); hint.setText("Slide the stone: right to answer, left to decline");
        buttons = new LinearLayout(c); buttons.setOrientation(LinearLayout.VERTICAL);
        for (View v : new View[]{waves, stone, second, name, status, hint, buttons}) addView(v);
        for (View v : new View[]{name, status, hint, buttons}) v.setAlpha(0);
        stone.setVisibility(INVISIBLE);
    }
    void onSlide(Slide s) { slide = s; }

    void who(String n, String initials) { if (!TextUtils.equals(name.getText(), n)) { name.setText(n); requestLayout(); } stone.label(initials); }
    void status(String s) { if (!TextUtils.equals(status.getText(), s)) { status.setText(s); requestLayout(); } }
    void state(boolean incoming, boolean ringing, boolean live) {
        if (!started) { this.incoming = incoming; }
        this.ringing = ringing;
        hint.setVisibility(ringing ? VISIBLE : INVISIBLE);
        if (live != this.live) { this.live = live; stone.settle(); stone.lightTo(live ? 1 : 0, 520); waves.animate().alpha(live ? 0 : 1).setDuration(500).start(); }
        if (!started && getWidth() > 0) enter();
    }
    private void enter() {
        started = true;
        stone.setVisibility(VISIBLE);
        if (incoming) { stone.setScaleX(.02f); stone.setScaleY(.02f); }
        else { stone.setScaleX(.35f); stone.setScaleY(.35f); stone.setTranslationY(getHeight() * .62f); }
        stone.animate().scaleX(1).scaleY(1).translationY(0).setDuration(1250).setInterpolator(new android.view.animation.PathInterpolator(.16f, 1, .3f, 1)).start();
        int delay = 260;
        for (View v : new View[]{name, status, buttons, hint}) {
            v.setTranslationY(24 * d);
            v.animate().alpha(1).translationY(0).setStartDelay(delay).setDuration(620).setInterpolator(Ui.SOFT).start();
            delay += 60;
        }
    }
    /** Plays the ending. Incoming calls sink back into the depth, outgoing ones leave upward. */
    void end(String why, Runnable done) {
        if (ended) return;
        ended = true; ringing = false;
        status(why);
        stone.settle();
        for (View v : new View[]{hint, buttons, second}) v.animate().alpha(0).setStartDelay(0).setDuration(200).start();
        waves.animate().alpha(0).setDuration(250).start();
        android.view.animation.PathInterpolator go = new android.view.animation.PathInterpolator(.6f, 0, .8f, .25f);
        if (incoming) stone.animate().scaleX(.02f).scaleY(.02f).setStartDelay(300).setDuration(620).setInterpolator(go).start();
        else stone.animate().translationY(-getHeight() * .8f).scaleX(.4f).scaleY(.4f).setStartDelay(300).setDuration(700).setInterpolator(go).start();
        animate().alpha(0).setStartDelay(880).setDuration(260).withEndAction(done).start();
    }
    boolean ended() { return ended; }

    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), MeasureSpec.getSize(h)); }
    @Override protected void onLayout(boolean ch, int l, int t, int r, int b) {
        int w = r - l, h = b - t, side = Math.round(24 * d), s = stone.size(), foot = Ui.bottomInset(this) + Math.round(22 * d);
        int bh = HomeView.tall(buttons, w - 2 * side), nh = HomeView.tall(name, w - 2 * side);
        boolean tight = h - foot - bh < h * .33f + 210 * d + nh; // the keypad needs the room, so the stone steps back
        int cy = Math.round(h * (tight ? .17f : .33f));
        if (tight != small) { small = tight; if (started && !ended) stone.animate().scaleX(tight ? .55f : 1).scaleY(tight ? .55f : 1).setStartDelay(0).setDuration(380).setInterpolator(Ui.SOFT).start(); }
        HomeView.put(waves, 0, 0, w, h);
        waves.cy = cy;
        HomeView.put(stone, 0, cy - s / 2, w, s);
        if (second.getVisibility() == VISIBLE) HomeView.put(second, side, Math.round(52 * d), w - 2 * side, Math.round(48 * d));
        HomeView.put(buttons, side, h - foot - bh, w - 2 * side, bh);
        int hh = HomeView.tall(hint, w - 2 * side);
        HomeView.put(hint, side, h - foot - bh - hh - Math.round(20 * d), w - 2 * side, hh);
        int ny = cy + Math.round((tight ? 78 : 150) * d);
        HomeView.put(name, side, ny, w - 2 * side, nh);
        HomeView.put(status, side, ny + nh + Math.round(6 * d), w - 2 * side, HomeView.tall(status, w - 2 * side));
        if (!started) enter();
    }

    private final Choreographer.FrameCallback frame = this::step;
    void run(boolean on) {
        if (on == running) return;
        running = on;
        if (on) Choreographer.getInstance().postFrameCallback(frame); else Choreographer.getInstance().removeFrameCallback(frame);
    }
    private void step(long now) {
        if (!running) return;
        double t = Ui.seconds(now);
        stone.turn(incoming ? t : 1000 - t % 1000, live ? 7 : incoming ? 4.5f : 2.5f);
        if (!live && !ended) waves.move(t);
        Choreographer.getInstance().postFrameCallback(frame);
    }

    /** Raised black rings, like ripples pressed into the wall. */
    private final class Waves extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float R = 300 * d;
        private double t; int cy;
        Waves(Context c) {
            super(c);
            p.setShader(new RadialGradient(0, 0, R, new int[]{0, 0, 0xFF36363B, 0xFF101012, 0xFF000000, 0}, new float[]{0, .86f, .92f, .95f, .975f, 1}, Shader.TileMode.CLAMP));
        }
        void move(double now) { t = now; invalidate(); }
        @Override protected void onDraw(Canvas k) {
            for (int i = 0; i < 3; i++) {
                float v = (float) ((t / 3.6 + i / 3.0) % 1), s = incoming ? 1.25f - .92f * v : .33f + .92f * v;
                float edge = incoming ? Math.min(1, v / .35f) * Math.min(1, (1 - v) / .15f) : Math.min(1, v / .15f) * Math.min(1, (1 - v) / .35f);
                p.setAlpha(Math.round(255 * edge));
                k.save(); k.translate(getWidth() / 2f, cy); k.scale(s, s); k.drawCircle(0, 0, R, p); k.restore();
            }
        }
    }

    private final class Stone extends Orb {
        private float from; private boolean told;
        Stone(Context c) { super(c, 94); }
        void settle() { slide(0); }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (!ringing || ended) return false;
            float dx = Math.max(-140 * d, Math.min(140 * d, e.getX() - from));
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: from = e.getX(); told = false; return Math.abs(from - getWidth() / 2f) < getHeight() / 2f;
                case MotionEvent.ACTION_MOVE:
                    slide(dx); light(Math.min(1, Math.abs(dx) / (70 * d)) * (dx < 0 ? .35f : 1));
                    boolean far = Math.abs(dx) > 84 * d;
                    if (far && !told) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    told = far;
                    hint.setText(!far ? "Slide the stone: right to answer, left to decline" : dx > 0 ? "Release to answer" : "Release to decline");
                    return true;
                case MotionEvent.ACTION_UP:
                    if (dx > 84 * d) { back(dx); slide.answer(); return true; }
                    if (dx < -84 * d) { back(dx); slide.decline(); return true; }
                    back(dx); lightTo(live ? 1 : 0, 240); hint.setText("Slide the stone: right to answer, left to decline"); return true;
                default: back(dx); lightTo(live ? 1 : 0, 240); hint.setText("Slide the stone: right to answer, left to decline"); return true;
            }
        }
        private void back(float x) {
            android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(x, 0).setDuration(420);
            a.setInterpolator(Ui.SOFT);
            a.addUpdateListener(v -> slide((float) v.getAnimatedValue()));
            a.start();
        }
    }
}
