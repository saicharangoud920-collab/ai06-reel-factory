package app.obsidian.home;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.animation.PathInterpolator;
import android.widget.TextView;
import java.util.ArrayDeque;
import java.util.Map;

/** The home screen: two black slabs with a lit slot behind them, and the app drawer on top. */
final class HomeView extends ViewGroup {
    interface Host { void launch(AppItem a, View from); void openNote(Note n); void replace(int slot, AppItem a); void info(AppItem a); void step(); void clock(); void options(); }

    private static final PathInterpolator SOFT = new PathInterpolator(.22f, 1, .36f, 1), CUT = new PathInterpolator(.5f, 0, .15f, 1);
    private static final float TOP = .31f;
    private final Host host;
    private final Slab top, bottom;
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
        time = text(c, 92, Art.thin, Art.INK); time.setLetterSpacing(-.04f);
        date = text(c, 18, Art.regular, Art.DIM);
        top.addView(time); top.addView(date);
        for (int i = 0; i < cells.length; i++) {
            final int n = i;
            AppCell a = cells[i] = new AppCell(c);
            a.setOnClickListener(v -> { if (a.item != null && !busy && (n < 4 || !focus)) host.launch(a.item, a); });
            a.setOnLongClickListener(v -> { v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); pick(n); return true; });
            bottom.addView(a);
        }
        pill = text(c, 15, Art.bold, Art.INK);
        pill.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF0A0A0B); g.setStroke(Math.round(d), 0xFF3A3A3E); g.setCornerRadius(24 * d);
        pill.setBackground(g);
        pill.setVisibility(GONE);
        pill.setOnClickListener(v -> host.step());
        bottom.addView(pill);
        line = new View(c); line.setAlpha(0);
        drawer = new Drawer(c); drawer.setVisibility(INVISIBLE);
        drawer.grid.setOnItemClickListener((p, v, i, id) -> {
            AppItem a = drawer.at(i);
            if (picking >= 0) { host.replace(picking, a); closeDrawer(); } else host.launch(a, v);
        });
        drawer.grid.setOnItemLongClickListener((p, v, i, id) -> { host.info(drawer.at(i)); return true; });
        drawer.options.setOnClickListener(v -> host.options());
        time.setOnClickListener(v -> { if (!busy) host.clock(); });
        time.setOnLongClickListener(v -> { sample(); return true; });
        slot.onSwipe = this::shut;
        slot.no.setOnClickListener(v -> shut());
        slot.yes.setOnClickListener(v -> { Note n = showing; shut(); if (n != null) host.openNote(n); });
        panel = new Panel(c); panel.setVisibility(INVISIBLE);
        panel.onFocus = on -> { focus = on; for (int i = 4; i < cells.length; i++) cells[i].animate().alpha(on ? .12f : 1f).setDuration(700).start(); };
        addView(slot); addView(bottom); addView(top); addView(line); addView(panel); addView(drawer);
        setOnApplyWindowInsetsListener((v, in) -> {
            Insets now = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            int keys = in.getInsets(WindowInsets.Type.ime()).bottom;
            drawer.setPadding(0, now.top, 0, Math.max(now.bottom, keys));
            if (!now.equals(bars)) { bars = now; requestLayout(); }
            return WindowInsets.CONSUMED;
        });
    }
    private static TextView text(Context c, int size, android.graphics.Typeface f, int color) {
        TextView t = new TextView(c);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, size); t.setTypeface(f); t.setTextColor(color); t.setIncludeFontPadding(false);
        return t;
    }

    // ---- layout ----
    /** A piece of the wall with one edge that catches the light. */
    private static final class Slab extends ViewGroup {
        final View edge;
        Slab(Context c) { super(c); setBackground(Art.wall(c)); edge = new View(c); edge.setAlpha(0); addView(edge); }
        @Override protected void onLayout(boolean ch, int l, int t, int r, int b) { /* HomeView places the children */ }
    }
    private static void put(View v, int x, int y, int w, int h) {
        v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        v.layout(x, y, x + w, y + h);
    }
    private static int wrap(View v, int w) {
        v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        return v.getMeasuredHeight();
    }
    @Override protected void onMeasure(int ws, int hs) { setMeasuredDimension(MeasureSpec.getSize(ws), MeasureSpec.getSize(hs)); }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l, h = b - t, seam = Math.round(h * TOP), hair = Math.max(1, Math.round(d)), side = Math.round(28 * d);
        put(slot, 0, seam - Math.round(60 * d), w, Math.round(226 * d));
        put(top, 0, 0, w, seam);
        int dh = wrap(date, w - 2 * side), th = wrap(time, w - 2 * side), dy = seam - Math.round(18 * d) - dh;
        put(date, side, dy, w - 2 * side, dh);
        put(time, side - Math.round(4 * d), dy - Math.round(6 * d) - th, w - 2 * side, th);
        put(top.edge, 0, seam - hair, w, hair);
        put(bottom, 0, seam, w, h - seam);
        put(bottom.edge, 0, 0, w, hair);
        int bh = h - seam - bars.bottom - Math.round(10 * d), pad = Math.round(14 * d);
        if (pill.getVisibility() == VISIBLE) {
            int ph = Math.round(48 * d);
            put(pill, side, bh - ph, w - 2 * side, ph);
            bh -= ph + Math.round(8 * d);
        }
        int cw = (w - 2 * pad) / 4, ch = (bh - pad) / 4;
        for (int i = 0; i < cells.length; i++) put(cells[i], pad + i % 4 * cw, pad + i / 4 * ch, cw, ch);
        put(line, 0, seam - hair, w, 2 * hair);
        put(drawer, 0, 0, w, h);
        if (drawer.getVisibility() != VISIBLE) drawer.setTranslationY(h);
        put(panel, 0, 0, w, h);
        if (panel.getVisibility() != VISIBLE) panel.setTranslationY(-h);
        if (lx == 0) { lx = tx = w / 2f; ly = ty = h * .6f; paintLight(); }
    }

    // ---- content ----
    void setTime(CharSequence t, CharSequence day) { time.setText(t); date.setText(day); requestLayout(); }
    void setHome(AppItem[] a) { for (int i = 0; i < cells.length; i++) cells[i].bind(a[i]); paintLight(); }
    void setDots(Map<String, Integer> m) {
        for (AppCell c : cells) { Integer v = c.item == null ? null : m.get(c.item.pkg()); c.setDot(v == null ? 0 : v); }
    }
    void setStep(String s) { pill.setText(s == null ? "" : s); pill.setVisibility(s == null ? GONE : VISIBLE); requestLayout(); }

    // ---- notifications: a line of light, then the wall slides apart ----
    private final ArrayDeque<Note> queue = new ArrayDeque<>();
    private boolean busy;
    private Note showing;
    private final Runnable open = this::part, close = this::shut, next = () -> { busy = false; if (!queue.isEmpty()) show(queue.poll()); };

    void show(Note n) {
        if (busy || drawerOpen) {
            if (drawerOpen) return; // the icon's dot is enough while choosing an app
            queue.removeIf(q -> n.key != null && n.key.equals(q.key));
            if (queue.size() < 3) queue.add(n);
            return;
        }
        busy = true; showing = n;
        slot.bind(n);
        slot.setVisibility(VISIBLE);
        slot.body.setAlpha(0); slot.body.setScaleX(.86f); slot.body.setScaleY(.86f); slot.body.setTranslationY(14 * d);
        int clear = n.color & 0xFFFFFF;
        line.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{clear, n.color, Color.WHITE, n.color, clear}));
        top.edge.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{clear, n.color, n.color, clear}));
        bottom.edge.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{clear, n.color, n.color, clear}));
        line.setScaleX(0); line.setAlpha(1);
        line.animate().scaleX(1).setDuration(500).setInterpolator(CUT).start();
        postDelayed(open, 400);
        postDelayed(close, 9000);
    }
    private void part() {
        line.animate().alpha(0).setDuration(160).start();
        top.animate().translationY(-60 * d).setDuration(950).setInterpolator(SOFT).withLayer().start();
        bottom.animate().translationY(166 * d).setDuration(950).setInterpolator(SOFT).withLayer().start();
        top.edge.animate().alpha(.9f).setDuration(400).start();
        bottom.edge.animate().alpha(.9f).setDuration(400).start();
        slot.body.animate().alpha(1).scaleX(1).scaleY(1).translationY(0).setStartDelay(60).setDuration(900).setInterpolator(SOFT).start();
    }
    void shut() {
        removeCallbacks(open); removeCallbacks(close);
        if (showing == null) return;
        showing = null;
        line.animate().cancel(); line.setAlpha(0);
        slot.body.animate().alpha(0).setStartDelay(0).setDuration(180).start();
        top.animate().translationY(0).setDuration(700).setInterpolator(SOFT).withLayer().start();
        bottom.animate().translationY(0).setDuration(700).setInterpolator(SOFT).withLayer().start();
        top.edge.animate().alpha(0).setDuration(600).start();
        bottom.edge.animate().alpha(0).setDuration(600).withEndAction(() -> { if (showing == null) slot.setVisibility(INVISIBLE); }).start();
        postDelayed(next, 760);
    }
    /** Leaving the home screen: put the wall back at once and forget what was waiting. */
    void still() {
        queue.clear();
        if (showing != null) shut();
        Choreographer.getInstance().removeFrameCallback(frame);
        running = false;
    }
    private void sample() {
        Note n = new Note();
        n.pkg = ""; n.app = "Obsidian"; n.title = "The wall is working"; n.text = "Real notifications will open like this."; n.color = 0xFF7CC7FF;
        show(n);
    }

    // ---- drawer ----
    private void pick(int slotIndex) { if (busy) return; picking = slotIndex; openDrawer("Choose an app"); }
    private void openDrawer(String heading) {
        if (busy) return;
        drawerOpen = true;
        drawer.prepare(heading);
        drawer.setVisibility(VISIBLE);
        drawer.animate().translationY(0).setDuration(620).setInterpolator(SOFT).start();
    }
    void closeDrawer() {
        if (!drawerOpen) return;
        drawerOpen = false; picking = -1;
        drawer.hideKeys();
        drawer.animate().translationY(getHeight()).setDuration(460).setInterpolator(SOFT)
            .withEndAction(() -> { if (!drawerOpen) drawer.setVisibility(INVISIBLE); }).start();
        light(3000);
    }

    // ---- controls ----
    private void openPanel() {
        if (busy || drawerOpen || panelOpen) return;
        panelOpen = true;
        panel.refresh();
        panel.setVisibility(VISIBLE);
        panel.animate().translationY(0).setDuration(720).setInterpolator(SOFT).start();
    }
    void closePanel() {
        if (!panelOpen) return;
        panelOpen = false;
        panel.animate().translationY(-getHeight()).setDuration(520).setInterpolator(SOFT)
            .withEndAction(() -> { if (!panelOpen) panel.setVisibility(INVISIBLE); }).start();
        light(3000);
    }
    void refreshPanel() { if (panelOpen) panel.refresh(); }

    // ---- touch: down for controls, swipe up for all apps, down to put them away ----
    private float downX, downY;
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (!drawerOpen && !panelOpen && !busy) { tx = e.getX(); ty = e.getY(); touchAt = System.nanoTime(); light(2500); }
        return super.dispatchTouchEvent(e);
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { downX = e.getX(); downY = e.getY(); return false; }
        if (e.getActionMasked() != MotionEvent.ACTION_MOVE || busy) return false;
        float dy = e.getY() - downY, far = ViewConfiguration.get(getContext()).getScaledTouchSlop() * 1.5f;
        if (Math.abs(dy) < far || Math.abs(dy) < Math.abs(e.getX() - downX)) return false;
        if (!drawerOpen) return !panelOpen || dy < 0;
        return dy > 0 && downY > drawer.grid.getTop() && !drawer.grid.canScrollVertically(-1);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { downX = e.getX(); downY = e.getY(); }
        if (e.getActionMasked() == MotionEvent.ACTION_UP && !busy) {
            float dy = e.getY() - downY;
            if (panelOpen) { if (dy < -48 * d) closePanel(); }
            else if (!drawerOpen && dy > 48 * d) openPanel();
            else if (!drawerOpen && dy < -48 * d) { picking = -1; openDrawer("All apps"); }
            else if (drawerOpen && dy > 48 * d) closeDrawer();
        }
        return true;
    }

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
            float dt = last == 0 ? 8 : Math.min(50, (now - last) / 1e6f), t = now / 1e6f;
            boolean finger = now - touchAt < 1_800_000_000L;
            if (!finger) {
                tx = getWidth() * (.5f + .5f * (float) Math.sin(t / 2300 % (2 * Math.PI)));
                ty = getHeight() * (.62f + .28f * (float) Math.sin((t / 3700 + 1) % (2 * Math.PI)));
            }
            float k = 1 - (float) Math.exp(-dt / (finger ? 90 : 260));
            lx += (tx - lx) * k; ly += (ty - ly) * k;
            paintLight();
        }
        last = now;
        Choreographer.getInstance().postFrameCallback(frame);
    }
    private void paintLight() {
        for (AppCell c : cells) {
            float x = (lx - c.getLeft() - c.getWidth() / 2f) / d, y = (ly - bottom.getTop() - c.getTop() - c.getHeight() / 2f) / d;
            float v = (float) Math.exp(-(x * x + y * y) / 62000), s = Math.max(0, Math.min(1, .5f - x / 260));
            c.setLight(v * s, v * (1 - s));
        }
    }
}
