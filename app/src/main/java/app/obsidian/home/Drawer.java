package app.obsidian.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** All apps, with search and an A to Z strip. */
final class Drawer extends LinearLayout {
    final GridView grid;
    final TextView options;
    Consumer<AppItem> onEnter;
    private final EditText search;
    private final TextView title, none;
    private final Letters letters;
    private List<AppItem> all = new ArrayList<>(), shown = new ArrayList<>();

    Drawer(Context c) {
        super(c);
        setOrientation(VERTICAL);
        setBackground(Art.wall(c));
        setClickable(true);
        int d = Ui.px(c, 1);
        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        title = Ui.text(c, 34, Art.thin, Art.INK);
        title.setPadding(28 * d, 20 * d, 12 * d, 16 * d);
        head.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        options = Ui.button(c, "Settings");
        LayoutParams op = new LayoutParams(104 * d, 48 * d); op.setMarginEnd(20 * d);
        head.addView(options, op);
        addView(head);
        search = new EditText(c);
        search.setTypeface(Art.regular); search.setTextSize(17); search.setTextColor(Art.INK);
        search.setHint("Search apps"); search.setHintTextColor(0xFF8E8E92); search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        search.setOnEditorActionListener((v, a, e) -> { if (!shown.isEmpty() && search.length() > 0 && onEnter != null) onEnter.accept(shown.get(0)); return true; });
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF0A0A0B); g.setStroke(d, 0xFF29292C); g.setCornerRadius(24 * d);
        search.setBackground(g);
        search.setPadding(22 * d, 0, 22 * d, 0);
        LayoutParams s = new LayoutParams(LayoutParams.MATCH_PARENT, 48 * d);
        s.setMargins(20 * d, 0, 20 * d, 10 * d);
        addView(search, s);
        FrameLayout f = new FrameLayout(c);
        grid = new GridView(c);
        grid.setNumColumns(4);
        grid.setSelector(new ColorDrawable(0));
        grid.setVerticalScrollBarEnabled(false);
        grid.setPadding(8 * d, 0, 26 * d, 24 * d);
        grid.setClipToPadding(false);
        grid.setAdapter(adapter);
        f.addView(grid);
        none = Ui.text(c, 17, Art.regular, Art.DIM);
        none.setText("No app with that name"); none.setGravity(Gravity.CENTER_HORIZONTAL); none.setPadding(0, 40 * d, 0, 0); none.setVisibility(GONE);
        f.addView(none);
        letters = new Letters(c);
        f.addView(letters, new FrameLayout.LayoutParams(30 * d, LayoutParams.MATCH_PARENT, Gravity.END));
        addView(f, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence t, int a, int b, int n) { }
            @Override public void onTextChanged(CharSequence t, int a, int b, int n) { }
            @Override public void afterTextChanged(Editable e) { filter(); }
        });
    }

    AppItem at(int i) { return shown.get(i); }
    int listTop() { return ((View) grid.getParent()).getTop(); }
    void set(List<AppItem> list) { all = list; filter(); }
    void refresh() { adapter.notifyDataSetChanged(); }
    void prepare(String heading) { title.setText(heading); search.setText(""); grid.setSelection(0); }
    void hideKeys() {
        search.clearFocus();
        getContext().getSystemService(InputMethodManager.class).hideSoftInputFromWindow(getWindowToken(), 0);
    }
    private void filter() {
        String q = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        List<AppItem> first = new ArrayList<>(), rest = new ArrayList<>();
        for (AppItem a : all) {
            String l = a.label.toLowerCase(Locale.getDefault());
            if (l.startsWith(q)) first.add(a); else if (l.contains(q)) rest.add(a);
        }
        first.addAll(rest);
        shown = first;
        none.setVisibility(shown.isEmpty() && !all.isEmpty() ? VISIBLE : GONE);
        letters.setVisibility(q.isEmpty() ? VISIBLE : INVISIBLE);
        adapter.notifyDataSetChanged();
    }

    /** Slide a finger here to jump through the alphabet. */
    private final class Letters extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int at = -1;
        Letters(Context c) { super(c); p.setTypeface(Art.bold); p.setTextSize(Art.dp(c, 11)); p.setTextAlign(Paint.Align.CENTER); setContentDescription("Jump to a letter"); }
        @Override protected void onDraw(Canvas k) {
            float h = getHeight() * .9f / 26;
            for (int i = 0; i < 26; i++) { p.setColor(i == at ? 0xFFFFFFFF : 0xFF8E8E92); k.drawText(String.valueOf((char) ('A' + i)), getWidth() / 2f, h * (i + .8f), p); }
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { at = -1; invalidate(); return true; }
            int i = Math.max(0, Math.min(25, (int) (e.getY() / (getHeight() * .9f / 26))));
            if (i != at) {
                at = i; invalidate(); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                for (int n = 0; n < shown.size(); n++) if (!shown.get(n).label.isEmpty() && Character.toUpperCase(shown.get(n).label.charAt(0)) >= 'A' + i) { grid.setSelection(n); break; }
            }
            return true;
        }
    }

    private final BaseAdapter adapter = new BaseAdapter() {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View old, ViewGroup parent) {
            AppCell v = (AppCell) old;
            if (v == null) {
                v = new AppCell(getContext());
                v.setLayoutParams(new GridView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(getContext(), 104)));
                v.setLight(.55f, 0);
            }
            v.bind(shown.get(i));
            return v;
        }
    };
}
