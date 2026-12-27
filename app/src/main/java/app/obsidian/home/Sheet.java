package app.obsidian.home;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.LinkedHashMap;
import java.util.Map;

/** A black menu that rises from the bottom. */
final class Sheet extends FrameLayout {
    private final ScrollView body;
    private boolean closing;

    static void show(Activity a, String title, Map<String, Runnable> items) {
        close(a);
        Sheet s = new Sheet(a, title, items);
        ((ViewGroup) a.findViewById(android.R.id.content)).addView(s, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }
    static Map<String, Runnable> items() { return new LinkedHashMap<>(); }
    /** True if a menu was open. */
    static boolean close(Activity a) {
        ViewGroup g = a.findViewById(android.R.id.content);
        for (int i = g.getChildCount() - 1; i >= 0; i--) if (g.getChildAt(i) instanceof Sheet && !((Sheet) g.getChildAt(i)).closing) { ((Sheet) g.getChildAt(i)).dismiss(null); return true; }
        return false;
    }

    private Sheet(Context c, String title, Map<String, Runnable> items) {
        super(c);
        setBackgroundColor(0xB3000000);
        setOnClickListener(v -> dismiss(null));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.px(c, 26);
        TextView t = Ui.text(c, 26, Art.thin, Art.INK);
        t.setText(title); t.setPadding(p, p, p, Ui.px(c, 10));
        col.addView(t);
        for (Map.Entry<String, Runnable> e : items.entrySet()) {
            TextView r = Ui.text(c, 17, Art.regular, 0xFFDADADD);
            r.setText(e.getKey()); r.setGravity(Gravity.CENTER_VERTICAL); r.setMinHeight(Ui.px(c, 54)); r.setPadding(p, 0, p, 0);
            r.setOnClickListener(v -> dismiss(e.getValue()));
            col.addView(r, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }
        body = new ScrollView(c);
        body.addView(col);
        body.setClickable(true);
        body.setVerticalScrollBarEnabled(false);
        GradientDrawable g = new GradientDrawable();
        float r = Art.dp(c, 30);
        g.setColor(0xFF0C0C0D); g.setStroke(Ui.px(c, 1), 0xFF29292C); g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        body.setBackground(g);
        addView(body, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        setAlpha(0);
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        body.setPadding(0, 0, 0, Ui.bottomInset(this) + Ui.px(getContext(), 14));
        body.setTranslationY(Ui.px(getContext(), 320));
        animate().alpha(1).setDuration(200).start();
        body.animate().translationY(0).setDuration(460).setInterpolator(Ui.SOFT).start();
    }
    private void dismiss(Runnable then) {
        if (closing) return;
        closing = true;
        body.animate().translationY(body.getHeight()).setDuration(260).start();
        animate().alpha(0).setDuration(240).withEndAction(() -> { if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this); }).start();
        if (then != null) then.run();
    }
    @Override protected void onMeasure(int w, int h) {
        super.onMeasure(w, h);
        int max = MeasureSpec.getSize(h) * 3 / 4;
        if (body.getMeasuredHeight() > max) body.measure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(w), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(max, MeasureSpec.EXACTLY));
    }
}
