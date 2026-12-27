package app.obsidian.home;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.TextView;
import java.util.ArrayDeque;

/** The home screen: two black slabs with a lit slot behind them, three pages of apps, the app list and the controls. */
final class HomeView extends ViewGroup {
    interface Host {
        void launch(AppItem a, View from); void place(int slot, AppItem a); void swap(int a, int b);
        void menu(int slot, AppItem a); void pill(); void pillHeld(); void clock(); void settings();
    }

    private static final float TOP = .31f;
    private static final int PAGES = Apps.SLOTS / Apps.PAGE;
    private final Host host;
    private final Slab top, bottom;
    private final Strip strip;
    private final Dots dots;
    private final SlotView slot;
    private final View line;
    private final TextView time, date, pill;
    private final AppCell[] cells = new AppCell[Apps.SLOTS];
    final Drawer drawer;
    private final Panel panel;
    private Insets bars = Insets.NONE;
    private final float d;
    private boolean drawerOpen, panelOpen, focus;
    private int picking = -1;

    HomeView(Context c, Host h) {
        super(c);
        host = h;
        d = Art.dp(c, 1);
        slot = new SlotView(c); slot.setVisibility(INVISIBLE);
        top = new Slab(c); bottom = new Slab(c);
        time = Ui.text(c, 92, Art.thin, Art.INK); time.setLetterSpacing(-.04f);
        date = Ui.text(c, 17, Art.regular, Art.DIM); date.setLineSpacing(4 * d, 1);
        top.addView(time); top.addView(date);
        strip = new Strip(c);
        for (int i = 0; i < cells.length; i++) {
            final int n = i;
            AppCell a = cells[i] = new AppCell(c);
            a.empty(); a.bind(null);
            a.setOnClickListener(v -> {
                if (busy) return;
                if (a.item == null) pick(n); else if (!focus || n < 4) host.launch(a.item, a);
            });
            a.setOnLongClickListener(v -> { if (a.item != null && !busy) lift(n); return true; });
            strip.addView(a);
        }
        bottom.addView(strip);
        dots = new Dots(c); bottom.addView(dots);
        pill = Ui.button(c, ""); pill.setVisibility(GONE);
        pill.setOnClickListener(v -> host.pill());
        pill.setOnLongClickListener(v -> { host.pillHeld(); return true; });
        bottom.addView(pill);
        line = new View(c); line.setAlpha(0);
        drawer = new Drawer(c); drawer.setVisibility(INVISIBLE);
        drawer.grid.setOnItemClickListener((p, v, i, id) -> choose(drawer.at(i), v));
        drawer.onEnter = a -> choose(a, drawer);
        drawer.grid.setOnItemLongClickListener((p, v, i, id) -> { v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); host.menu(-1, drawer.at(i)); return true; });
        drawer.options.setOnClickListener(v -> host.settings());
        time.setOnClickListener(v -> { if (!busy) host.clock(); });
        time.setOnLongClickListener(v -> { show(new Note("sample", "Obsidian", "The wall is working", "It opens for charging, low battery and missed calls.", 0xFF7CC7FF, "Nice", null)); return true; });
        slot.onSwipe = this::shut;
        slot.no.setOnClickListener(v -> shut());
        slot.yes.setOnClickListener(v -> { Note n = showing; shut(); if (n != null && n.action != null) n.action.run(); });
        panel = new Panel(c); panel.setVisibility(INVISIBLE);
        panel.onFocus = on -> { focus = on; for (int i = 4; i < cells.length; i++) cells[i].animate().alpha(on ? .12f : 1f).setDuration(700).start(); };
        panel.onSettings = () -> { closePanel(); host.settings(); };
        addView(slot); addView(bottom); addView(top); addView(line); addView(panel); addView(drawer);
        setOnApplyWindowInsetsListener((v, in) -> {
            Insets now = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            int keys = in.getInsets(WindowInsets.Type.ime()).bottom;
            drawer.setPadding(0, now.top, 0, Math.max(now.bottom, keys));
            panel.setPadding(0, now.top, 0, now.bottom);
            if (!now.equals(bars)) { bars = now; requestLayout(); }
            return WindowInsets.CONSUMED;
        });
    }
    private void choose(AppItem a, View from) {
        if (picking >= 0) { int p = picking; closeDrawer(); host.place(p, a); } else host.launch(a, from);
    }

    // ---- layout ----
    /** A piece of the wall with one edge that catches the light. */
    private static final class Slab extends ViewGroup {
        final View edge;
        Slab(Context c) { super(c); setBackground(Art.wall(c)); edge = new View(c); edge.setAlpha(0); addView(edge); }
        @Override protected void onLayout(boolean ch, int l, int t, int r, int b) { /* HomeView places the children */ }
    }
    private static final class Strip extends ViewGroup {
        Strip(Context c) { super(c); setClipChildren(false); }
        @Override protected void onLayout(boolean ch, int l, int t, int r, int b) { /* HomeView places the children */ }
    }
    private static final class Dots extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float at;
        Dots(Context c) { super(c); }
        void at(float v) { at = v; invalidate(); }
        @Override protected void onDraw(Canvas k) {
            float d = Art.dp(getContext(), 1), y = getHeight() / 2f;
            for (int i = 0; i < PAGES; i++) {
                float near = Math.max(0, 1 - Math.abs(at - i)), x = getWidth() / 2f + (i - (PAGES - 1) / 2f) * 18 * d;
                int g = Math.round(60 + 180 * near);
                p.setColor(Color.rgb(g, g, g));
                k.drawRoundRect(x - (3 + 4 * near) * d, y - 3 * d, x + (3 + 4 * near) * d, y + 3 * d, 3 * d, 3 * d, p);
            }
        }
    }
    static void put(View v, int x, int y, int w, int h) {
        v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        v.layout(x, y, x + w, y + h);
    }
    static int tall(View v, int w) {
        v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        return v.getMeasuredHeight();
    }
    private int pad, padTop, cw, ch;
    @Override protected void onMeasure(int ws, int hs) { setMeasuredDimension(MeasureSpec.getSize(ws), MeasureSpec.getSize(hs)); }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l, h = b - t, seam = Math.round(h * TOP), hair = Math.max(1, Math.round(d)), side = Math.round(28 * d);
        ((Wall) top.getBackground()).place(0, 0, w, h); ((Wall) bottom.getBackground()).place(0, -seam, w, h);
        put(slot, 0, seam - Math.round(60 * d), w, Math.round(226 * d));
        put(top, 0, 0, w, seam);
        int dh = tall(date, w - 2 * side), th = tall(time, w - 2 * side), dy = seam - Math.round(14 * d) - dh;
        put(date, side, dy, w - 2 * side, dh);
        put(time, side - Math.round(4 * d), dy - Math.round(6 * d) - th, w - 2 * side, th);
        put(top.edge, 0, seam - hair, w, hair);
        put(bottom, 0, seam, w, h - seam);
        put(bottom.edge, 0, 0, w, hair);
        int bh = h - seam - bars.bottom - Math.round(6 * d);
        if (pill.getVisibility() == VISIBLE) {
            int ph = Math.round(48 * d);
            put(pill, side, bh - ph, w - 2 * side, ph);
            bh -= ph + Math.round(4 * d);
        }
        int dotH = Math.round(18 * d);
        put(dots, 0, bh - dotH, w, dotH);
        bh -= dotH;
        pad = Math.round(14 * d); padTop = Math.round(10 * d);
        cw = (w - 2 * pad) / 4; ch = (bh - padTop) / 4;
        put(strip, 0, 0, w * PAGES, bh);
        for (int i = 0; i < cells.length; i++) {
            int in = i % Apps.PAGE;
            put(cells[i], i / Apps.PAGE * w + pad + in % 4 * cw, padTop + in / 4 * ch, cw, ch);
        }
        put(line, 0, seam - hair, w, 2 * hair);
        put(drawer, 0, 0, w, h);
        if (drawer.getVisibility() != VISIBLE) drawer.setTranslationY(h);
        put(panel, 0, 0, w, h);
        if (panel.getVisibility() != VISIBLE) panel.setTranslationY(-h);
        if (lx == 0) { lx = tx = w / 2f; ly = ty = h * .6f; }
        scroll(scroll);
    }

    // ---- content ----
    void setTime(CharSequence t, CharSequence day) { time.setText(t); date.setText(day); requestLayout(); }
    void setHome(AppItem[] a) { for (int i = 0; i < cells.length; i++) cells[i].bind(a[i]); paintLight(); }
    void setPill(String s) { pill.setText(s == null ? "" : s); pill.setVisibility(s == null ? GONE : VISIBLE); requestLayout(); }
    void relabel() { for (AppCell c : cells) c.invalidate(); drawer.refresh(); }

    // ---- the wall: a line of light, then it slides apart ----
    private final ArrayDeque<Note> queue = new ArrayDeque<>();
    private boolean busy;
    private Note showing;
    private final Runnable open = this::part, close = this::shut, next = () -> { busy = false; if (!queue.isEmpty()) show(queue.poll()); };

    void show(Note n) {
        if (busy || drawerOpen || panelOpen || lifted >= 0) {
            queue.removeIf(q -> n.key.equals(q.key));
            if (queue.size() < 4) queue.add(n);
            return;
        }
        busy = true; showing = n;
        slot.bind(n);
        slot.setVisibility(VISIBLE);
        slot.body.setAlpha(0); slot.body.setScaleX(.86f); slot.body.setScaleY(.86f); slot.body.setTranslationY(14 * d);
        int clear = n.color & 0xFFFFFF;
        line.setBackground(glow(clear, n.color, Color.WHITE, n.color, clear));
        top.edge.setBackground(glow(clear, n.color, n.color, clear));
        bottom.edge.setBackground(glow(clear, n.color, n.color, clear));
        line.setScaleX(0); line.setAlpha(1);
        line.animate().scaleX(1).setDuration(480).setInterpolator(Ui.CUT).start();
        postDelayed(open, Ui.ms(390));
        postDelayed(close, 9000);
    }
    private static GradientDrawable glow(int... c) { return new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, c); }
    private void part() {
        line.animate().alpha(0).setDuration(160).start();
        top.animate().translationY(-60 * d).setDuration(950).setInterpolator(Ui.SOFT).withLayer().start();
        bottom.animate().translationY(166 * d).setDuration(950).setInterpolator(Ui.SOFT).withLayer().start();
        top.edge.animate().alpha(.9f).setDuration(400).start();
        bottom.edge.animate().alpha(.9f).setDuration(400).start();
        slot.body.animate().alpha(1).scaleX(1).scaleY(1).translationY(0).setStartDelay(60).setDuration(900).setInterpolator(Ui.SOFT).start();
    }
    void shut() {
        removeCallbacks(open); removeCallbacks(close);
        if (showing == null) return;
        showing = null;
        line.animate().cancel(); line.setAlpha(0);
        slot.body.animate().alpha(0).setStartDelay(0).setDuration(180).start();
        top.animate().translationY(0).setDuration(700).setInterpolator(Ui.SOFT).withLayer().start();
        bottom.animate().translationY(0).setDuration(700).setInterpolator(Ui.SOFT).withLayer().start();
        top.edge.animate().alpha(0).setDuration(600).start();
        bottom.edge.animate().alpha(0).setDuration(600).withEndAction(() -> { if (showing == null) slot.setVisibility(INVISIBLE); }).start();
        postDelayed(next, Ui.ms(760));
    }
    private void waiting() { if (!busy && !queue.isEmpty()) postDelayed(() -> { if (!busy && !queue.isEmpty()) show(queue.poll()); }, 700); }
    /** Leaving the home screen: put everything back. */
    void still() {
        if (showing != null) shut();
        drop(false);
        Choreographer.getInstance().removeFrameCallback(frame);
        running = false;
    }

    // ---- app list ----
    void pick(int slotIndex) { if (busy) return; openDrawer("Choose an app"); picking = slotIndex; }
    private void openDrawer(String heading) {
        if (busy || drawerOpen) return;
        picking = -1; drawerOpen = true;
        drawer.prepare(heading);
        drawer.setVisibility(VISIBLE);
        drawer.animate().translationY(0).setDuration(560).setInterpolator(Ui.SOFT).withEndAction(null).start();
    }
    boolean closeDrawer() {
        if (!drawerOpen) return false;
        drawerOpen = false; picking = -1;
        drawer.hideKeys();
        drawer.animate().translationY(getHeight()).setDuration(420).setInterpolator(Ui.SOFT)
            .withEndAction(() -> { if (!drawerOpen) drawer.setVisibility(INVISIBLE); }).start();
        light(3000); waiting();
        return true;
    }

    // ---- controls ----
    private void openPanel() {
        if (busy || drawerOpen || panelOpen) return;
        panelOpen = true;
        panel.setVisibility(VISIBLE);
        panel.refresh();
        panel.animate().translationY(0).setDuration(640).setInterpolator(Ui.SOFT).withEndAction(null).start();
    }
    boolean closePanel() {
        if (!panelOpen) return false;
        panelOpen = false;
        panel.animate().translationY(-getHeight()).setDuration(460).setInterpolator(Ui.SOFT)
            .withEndAction(() -> { if (!panelOpen) panel.setVisibility(INVISIBLE); }).start();
        light(3000); waiting();
        return true;
    }
    void refreshPanel() { if (panelOpen) panel.refresh(); }

    // ---- pages ----
    private float scroll;
    private ValueAnimator settle;
    private void scroll(float v) {
        scroll = v;
        strip.setTranslationX(-v);
        if (getWidth() > 0) dots.at(v / getWidth());
        if (lifted >= 0) follow();
        paintLight();
    }
    private int page() { return getWidth() == 0 ? 0 : Math.max(0, Math.min(PAGES - 1, Math.round(scroll / getWidth()))); }
    void toPage(int p) {
        if (settle != null) settle.cancel();
        settle = ValueAnimator.ofFloat(scroll, Math.max(0, Math.min(PAGES - 1, p)) * getWidth()).setDuration(420);
        settle.setInterpolator(Ui.SOFT);
        settle.addUpdateListener(a -> scroll((float) a.getAnimatedValue()));
        settle.start();
    }
    boolean firstPage() { if (page() == 0) return false; toPage(0); return true; }

    // ---- hold to lift an app, then drag it anywhere ----
    private int lifted = -1;
    private float fx, fy, liftX, liftY;
    private boolean dragged;
    private final Runnable flip = new Runnable() {
        @Override public void run() {
            if (lifted < 0 || !dragged) return;
            int go = fx < 30 * d ? -1 : fx > getWidth() - 30 * d ? 1 : 0;
            if (go != 0 && page() + go >= 0 && page() + go < PAGES) toPage(page() + go);
            postDelayed(this, 650);
        }
    };
    private void lift(int n) {
        lifted = n; dragged = false; liftX = fx; liftY = fy;
        cells[n].performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        MotionEvent c = MotionEvent.obtain(0, 0, MotionEvent.ACTION_CANCEL, fx, fy, 0);
        super.dispatchTouchEvent(c);
        c.recycle();
        cells[n].setTranslationZ(12 * d);
        cells[n].animate().scaleX(1.14f).scaleY(1.14f).setDuration(200).setInterpolator(Ui.SOFT).start();
        postDelayed(flip, 650);
    }
    private void follow() {
        AppCell c = cells[lifted];
        if (!dragged) return;
        c.setTranslationX(fx + scroll - c.getLeft() - c.getWidth() / 2f);
        c.setTranslationY(fy - bottom.getTop() - c.getTop() - c.getHeight() / 2f);
    }
    private void drop(boolean keep) {
        if (lifted < 0) return;
        int from = lifted, to = from;
        AppCell c = cells[from];
        lifted = -1;
        removeCallbacks(flip);
        if (dragged && keep && cw > 0) {
            int col = Math.max(0, Math.min(3, (int) ((fx - pad) / cw))), row = Math.max(0, Math.min(3, (int) ((fy - bottom.getTop() - padTop) / ch)));
            to = page() * Apps.PAGE + row * 4 + col;
        }
        c.setTranslationZ(0);
        if (to != from) {
            c.animate().cancel();
            c.setTranslationX(0); c.setTranslationY(0); c.setScaleX(1); c.setScaleY(1);
            host.swap(from, to);
            cells[to].setScaleX(1.14f); cells[to].setScaleY(1.14f);
            cells[to].animate().scaleX(1).scaleY(1).setDuration(320).setInterpolator(Ui.SOFT).start();
        } else {
            c.animate().translationX(0).translationY(0).scaleX(1).scaleY(1).setDuration(320).setInterpolator(Ui.SOFT).start();
            if (keep && !dragged) host.menu(from, c.item);
        }
    }

    // ---- touch ----
    private static final int NONE = 0, UPDOWN = 1, SIDE = 2;
    private int mode;
    private float downX, downY, rawX, startScroll;
    private VelocityTracker speed;
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        fx = e.getX(); fy = e.getY();
        int a = e.getActionMasked();
        if (lifted >= 0) {
            if (a == MotionEvent.ACTION_MOVE) {
                if (!dragged && Math.hypot(fx - liftX, fy - liftY) > 14 * d) dragged = true;
                follow();
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) drop(a == MotionEvent.ACTION_UP);
            return true;
        }
        if (a == MotionEvent.ACTION_DOWN) {
            if (speed == null) speed = VelocityTracker.obtain(); else speed.clear();
            downX = rawX = fx; downY = fy; mode = NONE; startScroll = scroll;
            if (settle != null && settle.isRunning()) settle.cancel();
        }
        if (speed != null) speed.addMovement(e);
        if (!drawerOpen && !panelOpen && !busy) { tx = fx; ty = fy; touchAt = System.nanoTime(); light(2500); }
        return super.dispatchTouchEvent(e);
    }
    private boolean decide() {
        if (mode != NONE) return true;
        if (busy) return false;
        float dx = fx - downX, dy = fy - downY, far = ViewConfiguration.get(getContext()).getScaledTouchSlop() * 1.4f;
        if (Math.max(Math.abs(dx), Math.abs(dy)) < far) return false;
        if (Math.abs(dx) > Math.abs(dy)) {
            if (drawerOpen || panelOpen) return false;
            mode = SIDE; downX = fx; startScroll = scroll;
            return true;
        }
        boolean mine = drawerOpen ? dy > 0 && (downY < drawer.listTop() || !drawer.grid.canScrollVertically(-1)) : !panelOpen || dy < 0;
        if (mine) mode = UPDOWN;
        return mine;
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent e) { return e.getActionMasked() == MotionEvent.ACTION_MOVE && decide(); }
    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_MOVE && decide() && mode == SIDE) {
            float v = startScroll - (fx - downX), max = (PAGES - 1) * getWidth();
            scroll(v < 0 ? v * .3f : v > max ? max + (v - max) * .3f : v);
        } else if (a == MotionEvent.ACTION_UP) {
            float dy = fy - downY, vx = 0;
            if (speed != null) { speed.computeCurrentVelocity(1000); vx = speed.getXVelocity(); }
            if (mode == SIDE) {
                int from = Math.round(startScroll / getWidth()), to = Math.round(scroll / getWidth());
                float all = fx - rawX;
                if (to == from && Math.abs(all) > 40 * d && (Math.abs(all) > getWidth() * .3f || Math.abs(vx) > 300 * d && vx * all > 0)) to = from + (all < 0 ? 1 : -1);
                toPage(to);
            } else if (mode == UPDOWN && Math.abs(dy) > 48 * d) {
                if (panelOpen) closePanel();
                else if (drawerOpen) closeDrawer();
                else if (dy > 0) openPanel();
                else openDrawer("All apps");
            } else settleBack();
        } else if (a == MotionEvent.ACTION_CANCEL) settleBack();
        return true;
    }
    private void settleBack() { if (getWidth() > 0 && scroll % getWidth() != 0) toPage(page()); }

    // ---- one light for all icons. It moves for a few seconds, then rests to save battery ----
    private float lx, ly, tx, ty;
    private long until, last, touchAt;
    private boolean running;
    private final Choreographer.FrameCallback frame = this::step;

    void light(long ms) {
        until = Math.max(until, System.nanoTime() + ms * 1_000_000);
        if (!running) { running = true; last = 0; Choreographer.getInstance().postFrameCallback(frame); }
    }
    private void step(long now) {
        if (now > until) { running = false; return; }
        if (!busy && !drawerOpen && !panelOpen) {
            float dt = last == 0 ? 8 : Math.min(50, (now - last) / 1e6f);
            double t = Ui.seconds(now);
            boolean finger = now - touchAt < 1_800_000_000L;
            if (!finger) {
                tx = getWidth() * (.5f + .5f * (float) Math.sin(t / 2.3));
                ty = getHeight() * (.62f + .28f * (float) Math.sin(t / 3.7 + 1));
            }
            float k = 1 - (float) Math.exp(-dt / (finger ? 90 : 260));
            lx += (tx - lx) * k; ly += (ty - ly) * k;
            paintLight();
        }
        last = now;
        Choreographer.getInstance().postFrameCallback(frame);
    }
    private void paintLight() {
        int w = getWidth();
        for (AppCell c : cells) {
            float cx = c.getLeft() + c.getWidth() / 2f - scroll;
            if (c.item == null || cx < -c.getWidth() || cx > w + c.getWidth()) continue;
            float x = (lx - cx) / d, y = (ly - bottom.getTop() - c.getTop() - c.getHeight() / 2f) / d;
            float v = (float) Math.exp(-(x * x + y * y) / 62000), s = Math.max(0, Math.min(1, .5f - x / 260));
            c.setLight(v * s, v * (1 - s));
        }
    }
}
