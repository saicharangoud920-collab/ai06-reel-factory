package app.obsidian.home;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The lit space behind the wall, where a notification appears. */
final class SlotView extends LinearLayout {
    final LinearLayout body;
    final TextView yes, no;
    private final TextView app, title, text;
    private final Paint glow = new Paint(), shade = new Paint();
    private int color = Color.WHITE;
    private float downY;
    Runnable onSwipe;

    SlotView(Context c) {
        super(c);
        setWillNotDraw(false);
        setClickable(true);
        body = new LinearLayout(c);
        body.setOrientation(VERTICAL);
        body.setGravity(Gravity.CENTER_VERTICAL);
        int side = Math.round(Art.dp(c, 28));
        body.setPadding(side, 0, side, 0);
        addView(body, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        app = label(c, 15, Art.regular, 1);
        title = label(c, 26, Art.bold, 1);
        text = label(c, 17, Art.regular, 2);
        text.setTextColor(0xFFDCDCDF);
        LinearLayout row = new LinearLayout(c);
        yes = button(c, "Open"); no = button(c, "Later");
        int gap = Math.round(Art.dp(c, 10)), h = Math.round(Art.dp(c, 44));
        LayoutParams b = new LayoutParams(LayoutParams.WRAP_CONTENT, h);
        b.setMarginEnd(gap);
        row.addView(yes, b);
        row.addView(no, new LayoutParams(LayoutParams.WRAP_CONTENT, h));
        LayoutParams r = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        r.topMargin = Math.round(Art.dp(c, 12));
        body.addView(app); body.addView(title); body.addView(text); body.addView(row, r);
    }
    private static TextView label(Context c, int size, Typeface f, int lines) {
        TextView t = new TextView(c);
        t.setTextSize(size); t.setTypeface(f); t.setTextColor(Art.INK);
        t.setMaxLines(lines); t.setEllipsize(TextUtils.TruncateAt.END); t.setIncludeFontPadding(false);
        t.setPadding(0, Math.round(Art.dp(c, 4)), 0, 0);
        return t;
    }
    private static TextView button(Context c, String s) {
        TextView t = label(c, 16, Art.bold, 1);
        int p = Math.round(Art.dp(c, 22));
        t.setText(s); t.setGravity(Gravity.CENTER); t.setPadding(p, 0, p, 0);
        return t;
    }
    private GradientDrawable pill(int fill, int line) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setCornerRadius(Art.dp(getContext(), 22)); g.setStroke(Math.round(Art.dp(getContext(), 1)), line);
        return g;
    }

    void bind(Note n) {
        color = n.color;
        yes.setText(n.button);
        no.setVisibility(n.action == null ? GONE : VISIBLE);
        app.setText(n.app); app.setTextColor(color);
        title.setText(n.title);
        text.setText(n.text); text.setVisibility(n.text.isEmpty() ? GONE : VISIBLE);
        yes.setBackground(pill(color, color)); yes.setTextColor(0xFF070707);
        no.setBackground(pill(0x99000000, 0x59FFFFFF));
        paints(getWidth(), getHeight());
        invalidate();
    }
    private void paints(int w, int h) {
        if (w == 0 || h == 0) return;
        RadialGradient g = new RadialGradient(0, 0, 1, (color & 0xFFFFFF) | 0x52000000, color & 0xFFFFFF, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setScale(w * .75f, h * .72f); m.postTranslate(w / 2f, h / 2f);
        g.setLocalMatrix(m);
        glow.setShader(g);
        float e = Math.min(.25f, Art.dp(getContext(), 30) / h);
        shade.setShader(new LinearGradient(0, 0, 0, h, new int[]{Color.BLACK, 0, 0, Color.BLACK}, new float[]{0, e, 1 - e, 1}, Shader.TileMode.CLAMP));
    }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { paints(w, h); }
    @Override protected void onDraw(Canvas k) {
        k.drawColor(Color.BLACK);
        k.drawRect(0, 0, getWidth(), getHeight(), glow);
        k.drawRect(0, 0, getWidth(), getHeight(), shade);
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) downY = e.getY();
        return e.getActionMasked() == MotionEvent.ACTION_MOVE && Math.abs(e.getY() - downY) > Art.dp(getContext(), 14);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_UP && Math.abs(e.getY() - downY) > Art.dp(getContext(), 24) && onSwipe != null) onSwipe.run();
        return true;
    }
}
