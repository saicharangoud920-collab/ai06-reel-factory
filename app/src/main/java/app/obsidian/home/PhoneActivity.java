package app.obsidian.home;

import android.Manifest;
import android.app.Activity;
import android.app.role.RoleManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.telecom.TelecomManager;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Our phone app: recent calls, contacts and a keypad. */
public final class PhoneActivity extends Activity {
    private final ExecutorService work = Executors.newSingleThreadExecutor();
    private final TextView[] tabs = new TextView[3];
    private LinearLayout root;
    private FrameLayout body;
    private TextView title;
    private int tab = 2;
    private String number = "";
    private List<People.Row> contacts = new ArrayList<>(), recents = new ArrayList<>();

    static boolean ours(Context c) { return c.getSystemService(RoleManager.class).isRoleHeld(RoleManager.ROLE_DIALER); }
    static void call(Context c, String number) {
        if (number == null || number.trim().isEmpty()) return;
        try { c.getSystemService(TelecomManager.class).placeCall(Uri.fromParts("tel", number, null), new Bundle()); }
        catch (SecurityException e) { Ui.go(c, new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), null); }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setDecorFitsSystemWindows(false);
        People.init(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(Art.wall(this));
        title = Ui.text(this, 34, Art.thin, Art.INK);
        title.setPadding(Ui.px(this, 28), Ui.px(this, 20), Ui.px(this, 28), Ui.px(this, 12));
        root.addView(title);
        body = new FrameLayout(this);
        root.addView(body, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout bar = new LinearLayout(this);
        bar.setPadding(Ui.px(this, 16), Ui.px(this, 8), Ui.px(this, 16), Ui.px(this, 10));
        String[] names = {"Recent", "Contacts", "Keypad"};
        for (int i = 0; i < 3; i++) {
            int n = i;
            tabs[i] = Ui.button(this, names[i]);
            tabs[i].setOnClickListener(v -> open(n));
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, Ui.px(this, 50), 1); l.setMargins(Ui.px(this, 4), 0, Ui.px(this, 4), 0);
            bar.addView(tabs[i], l);
        }
        root.addView(bar);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            android.graphics.Insets s = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(0, s.top, 0, Math.max(s.bottom, in.getInsets(WindowInsets.Type.ime()).bottom));
            return WindowInsets.CONSUMED;
        });
        setContentView(root);
        take(getIntent());
        open(number.isEmpty() ? People.may(this, Manifest.permission.READ_CALL_LOG) ? 0 : 2 : 2);
        List<String> ask = new ArrayList<>();
        for (String p : new String[]{Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALL_LOG, Manifest.permission.CALL_PHONE}) if (!People.may(this, p)) ask.add(p);
        if (!ask.isEmpty()) requestPermissions(ask.toArray(new String[0]), 1);
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); take(i); if (!number.isEmpty()) open(2); }
    private void take(Intent i) { Uri u = i.getData(); if (u != null && "tel".equals(u.getScheme()) && u.getSchemeSpecificPart() != null) number = u.getSchemeSpecificPart(); }
    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) { load(); }
    @Override protected void onResume() { super.onResume(); load(); if (People.may(this, Manifest.permission.READ_CALL_LOG)) getContentResolver().registerContentObserver(android.provider.CallLog.Calls.CONTENT_URI, true, log); }
    @Override protected void onPause() { getContentResolver().unregisterContentObserver(log); super.onPause(); }
    @Override protected void onDestroy() { work.shutdownNow(); super.onDestroy(); }

    private final android.database.ContentObserver log = new android.database.ContentObserver(new android.os.Handler(android.os.Looper.getMainLooper())) { @Override public void onChange(boolean self) { load(); } };
    private void load() {
        if (!work.isShutdown()) work.execute(() -> {
            List<People.Row> a = People.recents(this), b = People.contacts(this);
            runOnUiThread(() -> { recents = a; contacts = b; if (tab == 0) open(0); else if (tab == 1 && rows != null) filter(); });
        });
    }
    private void open(int t) {
        tab = t;
        title.setText(new String[]{"Recent calls", "Contacts", "Keypad"}[t]);
        for (int i = 0; i < 3; i++) Ui.paint(tabs[i], i == t);
        body.removeAllViews(); rows = null;
        if (t == 2) keypad(); else list(t == 1);
    }

    // ---- lists ----
    private Rows rows; private String query = "";
    private void list(boolean search) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        query = "";
        if (search) {
            EditText e = new EditText(this);
            e.setHint("Search contacts"); e.setHintTextColor(0xFF8E8E92); e.setTextColor(Art.INK); e.setTypeface(Art.regular); e.setTextSize(17); e.setSingleLine(true);
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setColor(0xFF0A0A0B); g.setStroke(Ui.px(this, 1), 0xFF29292C); g.setCornerRadius(Art.dp(this, 24));
            e.setBackground(g); e.setPadding(Ui.px(this, 22), 0, Ui.px(this, 22), 0);
            e.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void afterTextChanged(Editable s) { query = s.toString(); filter(); }
            });
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.px(this, 48));
            l.setMargins(Ui.px(this, 20), 0, Ui.px(this, 20), Ui.px(this, 8));
            col.addView(e, l);
        }
        ListView v = new ListView(this);
        v.setDivider(null); v.setVerticalScrollBarEnabled(false);
        rows = new Rows();
        v.setAdapter(rows);
        v.setOnItemClickListener((p, x, i, id) -> menu(rows.all.get(i)));
        FrameLayout f = new FrameLayout(this);
        TextView none = Ui.text(this, 17, Art.regular, Art.DIM);
        none.setGravity(Gravity.CENTER_HORIZONTAL); none.setPadding(Ui.px(this, 40), Ui.px(this, 60), Ui.px(this, 40), 0);
        none.setText(search ? People.may(this, Manifest.permission.READ_CONTACTS) ? "No contacts found" : "Allow Contacts for Obsidian to see people here"
            : People.may(this, Manifest.permission.READ_CALL_LOG) ? "No calls yet" : "Allow Call logs for Obsidian to see calls here");
        f.addView(v); f.addView(none); v.setEmptyView(none);
        col.addView(f, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        body.addView(col);
        filter();
    }
    private void filter() {
        if (rows == null) return;
        String q = query.trim().toLowerCase(Locale.getDefault());
        List<People.Row> out = new ArrayList<>();
        for (People.Row r : tab == 0 ? recents : contacts) if (q.isEmpty() || r.title().toLowerCase(Locale.getDefault()).contains(q) || r.number.contains(q)) out.add(r);
        rows.all = out;
        rows.notifyDataSetChanged();
    }
    private void menu(People.Row r) {
        if (r.number.isEmpty()) { Ui.say(this, "This caller hid their number"); return; }
        Map<String, Runnable> m = Sheet.items();
        m.put("Call " + People.pretty(r.number), () -> call(this, r.number));
        m.put("Send a message", () -> Ui.go(this, new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", r.number, null)), null));
        m.put("Copy number", () -> { getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Number", r.number)); });
        if (r.name == null || r.name.isEmpty()) m.put("Save as a contact", () -> save(r.number));
        Sheet.show(this, r.title(), m);
    }
    private void save(String n) { Ui.go(this, new Intent(ContactsContract.Intents.Insert.ACTION).setType(ContactsContract.RawContacts.CONTENT_TYPE).putExtra(ContactsContract.Intents.Insert.PHONE, n), null); }

    private final class Rows extends BaseAdapter {
        List<People.Row> all = new ArrayList<>();
        @Override public int getCount() { return all.size(); }
        @Override public Object getItem(int i) { return all.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View old, ViewGroup parent) {
            LinearLayout r = (LinearLayout) old;
            Context c = PhoneActivity.this;
            if (r == null) {
                r = new LinearLayout(c);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(Ui.px(c, 24), Ui.px(c, 11), Ui.px(c, 24), Ui.px(c, 11));
                r.addView(new Face(c), new LinearLayout.LayoutParams(Ui.px(c, 46), Ui.px(c, 46)));
                LinearLayout t = new LinearLayout(c);
                t.setOrientation(LinearLayout.VERTICAL); t.setPadding(Ui.px(c, 16), 0, 0, 0);
                TextView a = Ui.text(c, 18, Art.regular, Art.INK), b = Ui.text(c, 14, Art.regular, Art.DIM);
                a.setSingleLine(true); a.setEllipsize(TextUtils.TruncateAt.END); b.setSingleLine(true); b.setPadding(0, Ui.px(c, 4), 0, 0);
                t.addView(a); t.addView(b);
                r.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            }
            People.Row p = all.get(i);
            ((Face) r.getChildAt(0)).set(Ui.initials(p.name));
            LinearLayout t = (LinearLayout) r.getChildAt(1);
            ((TextView) t.getChildAt(0)).setText(p.title());
            ((TextView) t.getChildAt(1)).setText(p.note);
            ((TextView) t.getChildAt(1)).setTextColor(p.missed ? 0xFFFF8C7D : Art.DIM);
            return r;
        }
    }
    /** A small stone with initials. */
    private static final class Face extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG), e = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String s = "";
        Face(Context c) {
            super(c);
            t.setTypeface(Art.regular); t.setTextAlign(Paint.Align.CENTER); t.setTextSize(Art.dp(c, 16)); t.setColor(0xFFDADADD);
            e.setStyle(Paint.Style.STROKE); e.setStrokeWidth(Art.dp(c, 1)); e.setColor(0xFF3C3C41);
        }
        void set(String v) { s = v.isEmpty() ? "#" : v; invalidate(); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { p.setShader(new RadialGradient(w * .32f, h * .14f, w * .85f, new int[]{0xFF3C3C42, 0xFF161618, 0xFF070708}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP)); }
        @Override protected void onDraw(Canvas k) { float m = getWidth() / 2f; k.drawCircle(m, m, m - 1, p); k.drawCircle(m, m, m - 1, e); k.drawText(s, m, m + t.getTextSize() * .35f, t); }
    }

    // ---- keypad ----
    private void keypad() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL); col.setGravity(Gravity.BOTTOM);
        TextView match = Ui.text(this, 16, Art.regular, Art.DIM);
        match.setGravity(Gravity.CENTER); match.setMinHeight(Ui.px(this, 44));
        TextView show = Ui.text(this, 40, Art.thin, Art.INK);
        show.setGravity(Gravity.CENTER); show.setSingleLine(true); show.setEllipsize(TextUtils.TruncateAt.START); show.setMinHeight(Ui.px(this, 64)); show.setPadding(Ui.px(this, 20), 0, Ui.px(this, 20), 0);
        col.addView(match); col.addView(show);
        Runnable draw = () -> {
            show.setText(number.isEmpty() ? "" : People.pretty(number));
            People.Row best = null;
            if (number.length() >= 2) for (People.Row r : contacts) if (r.number.replaceAll("[^0-9+]", "").contains(number) || spells(r.title(), number)) { best = r; break; }
            People.Row hit = best;
            match.setText(hit == null ? "" : hit.title() + "  " + People.pretty(hit.number));
            match.setOnClickListener(hit == null ? null : v -> call(this, hit.number));
        };
        String[] under = {"", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ", "", "+", ""};
        String keys = "123456789*0#";
        for (int row = 0; row < 4; row++) {
            LinearLayout r = new LinearLayout(this);
            r.setBaselineAligned(false); r.setPadding(Ui.px(this, 28), 0, Ui.px(this, 28), 0);
            for (int i = 0; i < 3; i++) {
                int n = row * 3 + i; char k = keys.charAt(n);
                android.text.SpannableStringBuilder s = new android.text.SpannableStringBuilder(String.valueOf(k));
                if (!under[n].isEmpty()) { s.append("\n").append(under[n]); s.setSpan(new android.text.style.RelativeSizeSpan(.36f), 1, s.length(), 0); s.setSpan(new android.text.style.ForegroundColorSpan(0xFFA3A3A6), 1, s.length(), 0); }
                TextView t = Ui.button(this, "");
                t.setMaxLines(2); t.setText(s); t.setTypeface(Art.regular); t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 27); t.setPadding(0, 0, 0, 0);
                t.setContentDescription(String.valueOf(k));
                t.setOnClickListener(v -> { v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); number += k; draw.run(); });
                if (k == '0') t.setOnLongClickListener(v -> { number += "+"; draw.run(); return true; });
                LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, Ui.px(this, 70), 1); l.setMargins(Ui.px(this, 5), Ui.px(this, 5), Ui.px(this, 5), Ui.px(this, 5));
                r.addView(t, l);
            }
            col.addView(r);
        }
        LinearLayout last = new LinearLayout(this);
        last.setPadding(Ui.px(this, 28), Ui.px(this, 4), Ui.px(this, 28), Ui.px(this, 8));
        TextView add = Ui.button(this, "Save"), go = Ui.button(this, "Call"), del = Ui.button(this, "Delete");
        Ui.paint(go, true);
        add.setOnClickListener(v -> { if (!number.isEmpty()) save(number); });
        go.setOnClickListener(v -> { if (!number.isEmpty()) call(this, number); else if (!recents.isEmpty()) { number = recents.get(0).number; draw.run(); } });
        del.setOnClickListener(v -> { if (!number.isEmpty()) { number = number.substring(0, number.length() - 1); draw.run(); } });
        del.setOnLongClickListener(v -> { number = ""; draw.run(); return true; });
        for (TextView t : new TextView[]{add, go, del}) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, Ui.px(this, 60), 1); l.setMargins(Ui.px(this, 5), 0, Ui.px(this, 5), 0); last.addView(t, l); }
        col.addView(last);
        body.addView(col);
        draw.run();
    }
    /** True when the digits spell the start of any word in the name, as on old phones. */
    private static boolean spells(String name, String digits) {
        for (String w : name.toLowerCase(Locale.ROOT).split("\\s+")) {
            if (w.length() < digits.length()) continue;
            boolean ok = true;
            for (int i = 0; i < digits.length() && ok; i++) { char c = w.charAt(i); ok = c >= 'a' && c <= 'z' && "22233344455566677778889999".charAt(c - 'a') == digits.charAt(i); }
            if (ok) return true;
        }
        return false;
    }
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { if (!Sheet.close(this)) super.onBackPressed(); }
}
