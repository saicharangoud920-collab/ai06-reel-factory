package app.obsidian.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.PathInterpolator;

/** An icon with its name. The light is two finished pictures being blended, so it stays cheap at 120 Hz. */
final class AppCell extends View {
    static final int TILE_DP = 62;
    static boolean labels = true;
    AppItem item;
    private boolean canAdd;
    private final int tile;
    private final Paint pic = new Paint(Paint.FILTER_BITMAP_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private String label = "";
    private int left, right, dotColor;

    AppCell(Context c) {
        super(c);
        setDefaultFocusHighlightEnabled(false);
        tile = tilePx(c);
        text.setTypeface(Art.regular);
        text.setTextSize(Art.dp(c, 13));
        text.setColor(0xFFB9B9BC);
        text.setTextAlign(Paint.Align.CENTER);
    }
    static int tilePx(Context c) { return Math.round(Art.dp(c, TILE_DP)); }

    void bind(AppItem a) { item = a; setContentDescription(a == null ? "Empty place. Tap to add an app" : a.label); fit(); invalidate(); }
    /** An empty place on the home screen that can be filled. */
    void empty() { canAdd = true; }
    void setDot(int color) { if (dotColor != color) { dotColor = color; invalidate(); } }
    void setLight(float a, float b) {
        int l = Math.round(a * 255), r = Math.round(b * 255);
        if (l != left || r != right) { left = l; right = r; invalidate(); }
    }
    private void fit() {
        label = item == null ? "" : TextUtils.ellipsize(item.label, text, Math.max(0, getWidth() - Art.dp(getContext(), 6)), TextUtils.TruncateAt.END).toString();
    }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { fit(); }

    @Override public void setPressed(boolean p) {
        if (p != isPressed()) {
            float s = p ? .9f : 1f;
            animate().scaleX(s).scaleY(s).setDuration(p ? 110 : 320).setInterpolator(new PathInterpolator(.22f, 1, .36f, 1)).start();
        }
        super.setPressed(p);
    }

    @Override protected void onDraw(Canvas k) {
        if (item == null) { if (canAdd) plus(k); return; }
        float d = Art.dp(getContext(), 1), x = (getWidth() - tile) / 2f, y = (getHeight() - tile - (labels ? 23 * d : 0)) / 2f;
        int pad = tile / 3;
        draw(k, Art.shadow(tile), 255, x - pad, y - pad);
        Bitmap[] l = item.lit;
        if (l != null) {
            draw(k, l[0], 255, x, y); draw(k, l[1], left, x, y); draw(k, l[2], right, x, y);
        } else if (item.flat != null) draw(k, item.flat, 255, x, y);
        if (dotColor != 0) {
            dot.setColor(dotColor);
            dot.setAlpha(70); k.drawCircle(x + tile - 4 * d, y + 4 * d, 9 * d, dot);
            dot.setAlpha(255); k.drawCircle(x + tile - 4 * d, y + 4 * d, 5 * d, dot);
        }
        if (labels) k.drawText(label, getWidth() / 2f, y + tile + 19 * d, text);
    }
    private void plus(Canvas k) {
        float d = Art.dp(getContext(), 1), x = getWidth() / 2f, y = getHeight() / 2f - (labels ? 11 * d : 0);
        dot.setColor(0xFF3A3A3E); dot.setStrokeWidth(1.5f * d); dot.setStrokeCap(Paint.Cap.ROUND);
        k.drawLine(x - 7 * d, y, x + 7 * d, y, dot); k.drawLine(x, y - 7 * d, x, y + 7 * d, dot);
    }
    private void draw(Canvas k, Bitmap b, int alpha, float x, float y) {
        if (alpha == 0) return;
        pic.setAlpha(alpha); k.drawBitmap(b, x, y, pic);
    }
}
