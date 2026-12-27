package app.obsidian.home;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** All apps, with search. */
final class Drawer extends LinearLayout {
    final GridView grid;
    final EditText search;
    final TextView options;
    private final TextView title;
    private List<AppItem> all = new ArrayList<>(), shown = new ArrayList<>();

    Drawer(Context c) {
        super(c);
        setOrientation(VERTICAL);
        setBackground(Art.wall(c));
        setClickable(true);
        int d = Math.round(Art.dp(c, 1));
        title = new TextView(c);
        title.setTypeface(Art.thin); title.setTextSize(34); title.setTextColor(Art.INK);
        title.setPadding(28 * d, 18 * d, 28 * d, 14 * d);
        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        options = new TextView(c);
        options.setText("Options"); options.setTypeface(Art.bold); options.setTextSize(15); options.setTextColor(Art.INK);
        options.setGravity(Gravity.CENTER); options.setPadding(20 * d, 0, 20 * d, 0);
        GradientDrawable o = new GradientDrawable();
        o.setColor(0xFF0A0A0B); o.setStroke(d, 0xFF3A3A3E); o.setCornerRadius(24 * d);
        options.setBackground(o);
        LayoutParams op = new LayoutParams(LayoutParams.WRAP_CONTENT, 48 * d);
        op.setMarginEnd(20 * d);
        head.addView(options, op);
        addView(head);
        search = new EditText(c);
        search.setTypeface(Art.regular); search.setTextSize(17); search.setTextColor(Art.INK);
        search.setHint("Search apps"); search.setHintTextColor(0xFF8E8E92);
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(EditorInfo.IME_ACTION_DONE);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF0A0A0B); g.setStroke(d, 0xFF29292C); g.setCornerRadius(24 * d);
        search.setBackground(g);
        search.setPadding(22 * d, 0, 22 * d, 0);
        LayoutParams s = new LayoutParams(LayoutParams.MATCH_PARENT, 48 * d);
        s.setMargins(20 * d, 0, 20 * d, 10 * d);
        addView(search, s);
        grid = new GridView(c);
        grid.setNumColumns(4);
        grid.setSelector(new ColorDrawable(0));
        grid.setVerticalScrollBarEnabled(false);
        grid.setPadding(10 * d, 0, 10 * d, 24 * d);
        grid.setClipToPadding(false);
        grid.setAdapter(adapter);
        addView(grid, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence t, int a, int b, int n) { }
            @Override public void onTextChanged(CharSequence t, int a, int b, int n) { }
            @Override public void afterTextChanged(Editable e) { filter(); }
        });
    }

    AppItem at(int i) { return shown.get(i); }
    void set(List<AppItem> list) { all = list; filter(); }
    void refresh() { adapter.notifyDataSetChanged(); }
    void prepare(String heading) { title.setText(heading); search.setText(""); grid.setSelection(0); }
    void hideKeys() {
        search.clearFocus();
        getContext().getSystemService(InputMethodManager.class).hideSoftInputFromWindow(getWindowToken(), 0);
    }
    private void filter() {
        String q = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        List<AppItem> out = new ArrayList<>();
        for (AppItem a : all) if (a.label.toLowerCase(Locale.getDefault()).contains(q)) out.add(a);
        shown = out;
        adapter.notifyDataSetChanged();
    }

    private final BaseAdapter adapter = new BaseAdapter() {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View old, ViewGroup parent) {
            AppCell v = (AppCell) old;
            if (v == null) {
                v = new AppCell(getContext());
                v.setLayoutParams(new GridView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.round(Art.dp(getContext(), 104))));
                v.setLight(.55f, 0);
            }
            v.bind(shown.get(i));
            return v;
        }
    };
}
