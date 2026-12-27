package app.obsidian.home;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.PhoneAccount;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.telecom.VideoProfile;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The black call screen. Also plays a demo call from Settings, which never touches the network. */
public final class CallActivity extends Activity implements CallView.Slide {
    static final String DEMO = "demo";
    static boolean shown;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService work = Executors.newSingleThreadExecutor();
    private final Map<String, String> names = new HashMap<>();
    private CallView view;
    private PowerManager.WakeLock near;
    private String kind = "", typed = "";
    private boolean keypad;
    private TextView digits;
    private final Runnable changed = this::refresh, second = this::tick;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setShowWhenLocked(true); setTurnScreenOn(true);
        getWindow().setDecorFitsSystemWindows(false);
        PowerManager p = getSystemService(PowerManager.class);
        if (p.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) near = p.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "obsidian:near");
        fresh();
        demo(getIntent());
        if (demo == null) { CallHub.changed = changed; refresh(); }
    }
    private void fresh() { view = new CallView(this); view.onSlide(this); setContentView(view); kind = ""; keypad = false; typed = ""; }
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (view.ended()) fresh();
        if (CallHub.busy()) { stopDemo(); CallHub.changed = changed; refresh(); } else demo(i);
        view.run(true);
    }
    @Override protected void onResume() { super.onResume(); shown = true; Ui.hideBars(this, WindowInsets.Type.statusBars()); view.run(true); if (demo == null) refresh(); }
    @Override protected void onPause() { shown = false; view.run(false); super.onPause(); }
    @Override protected void onDestroy() {
        if (CallHub.changed == changed) CallHub.changed = null;
        main.removeCallbacksAndMessages(null); work.shutdown(); near(false);
        super.onDestroy();
    }
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { if (Sheet.close(this)) return; if (keypad) { keypad = false; kind = ""; refresh(); } else moveTaskToBack(true); }

    private void near(boolean on) {
        if (near == null || on == near.isHeld()) return;
        if (on) near.acquire(4 * 60 * 60 * 1000L); else near.release();
    }

    // ---- real calls ----
    private void refresh() {
        if (demo != null) { demoScreen(); return; }
        if (view.ended()) return;
        Call c = CallHub.main();
        if (c == null) { leave(CallHub.lastEnd); return; }
        int s = CallHub.state(c);
        boolean in = c.getDetails().getCallDirection() == Call.Details.DIRECTION_INCOMING, ring = s == Call.STATE_RINGING, live = s == Call.STATE_ACTIVE || s == Call.STATE_HOLDING;
        view.who(title(c), Ui.initials(nameOf(c)));
        view.state(in, ring, live);
        view.status(status(c, s));
        Call o = CallHub.other(c);
        view.second.setVisibility(o == null ? View.GONE : View.VISIBLE);
        if (o != null) {
            boolean r2 = CallHub.state(o) == Call.STATE_RINGING;
            view.second.setText(r2 ? title(o) + " is calling. Tap to choose" : title(o) + " on hold. Tap to swap");
            view.second.setOnClickListener(v -> { if (r2) waiting(c, o); else swap(c, o); });
        }
        view.requestLayout();
        buttons(c, s, ring, live);
        CallAudioState a = audio();
        near(!ring && (a == null || a.getRoute() == CallAudioState.ROUTE_EARPIECE));
        main.removeCallbacks(second);
        if (live) main.postDelayed(second, 1000);
    }
    private void tick() {
        Call c = CallHub.main();
        if (c == null || view.ended()) return;
        view.status(status(c, CallHub.state(c)));
        main.postDelayed(second, 1000);
    }
    private String nameOf(Call c) {
        if (c.getDetails().hasProperty(Call.Details.PROPERTY_CONFERENCE)) return "Group call";
        String n = CallService.number(c), given = c.getDetails().getContactDisplayName();
        if (given != null && !given.isEmpty()) return given;
        if (!names.containsKey(n)) {
            names.put(n, null);
            work.execute(() -> { String found = People.name(this, n); if (found != null) main.post(() -> { names.put(n, found); refresh(); }); });
        }
        return names.get(n);
    }
    private String title(Call c) { String n = nameOf(c), num = CallService.number(c); return n != null ? n : num.isEmpty() ? "Private number" : People.pretty(num); }
    private String status(Call c, int s) {
        switch (s) {
            case Call.STATE_RINGING: return "Incoming call" + sim(c);
            case Call.STATE_DIALING: return "Ringing" + sim(c);
            case Call.STATE_HOLDING: return "On hold";
            case Call.STATE_SELECT_PHONE_ACCOUNT: return "Which SIM?";
            case Call.STATE_ACTIVE: return clock((System.currentTimeMillis() - c.getDetails().getConnectTimeMillis()) / 1000);
            case Call.STATE_DISCONNECTING: return "Ending";
            default: return "Calling" + sim(c);
        }
    }
    private static String clock(long s) { s = Math.max(0, s); return s >= 3600 ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(java.util.Locale.ROOT, "%d:%02d", s / 60, s % 60); }
    private String label(PhoneAccountHandle h) {
        try { PhoneAccount a = getSystemService(TelecomManager.class).getPhoneAccount(h); return a == null || a.getLabel() == null ? "SIM" : a.getLabel().toString(); }
        catch (SecurityException e) { return "SIM"; }
    }
    /** Names the SIM only when the phone has more than one. */
    private String sim(Call c) {
        try {
            PhoneAccountHandle h = c.getDetails().getAccountHandle();
            return h == null || getSystemService(TelecomManager.class).getCallCapablePhoneAccounts().size() < 2 ? "" : " on " + label(h);
        } catch (SecurityException e) { return ""; }
    }
    @SuppressWarnings("deprecation")
    private CallAudioState audio() { return CallHub.service == null ? null : CallHub.service.getCallAudioState(); }

    private void buttons(Call c, int s, boolean ring, boolean live) {
        CallAudioState a = audio();
        boolean many = CallHub.other(c) == null && live, join = !c.getConferenceableCalls().isEmpty() || c.getDetails().can(Call.Details.CAPABILITY_MERGE_CONFERENCE);
        String k = keypad ? "keys" : s == Call.STATE_SELECT_PHONE_ACCOUNT ? "sim" : ring ? "ring" : (live ? "live" : "out") + many + join
            + (a == null ? "" : a.isMuted() + "," + a.getRoute() + "," + a.getSupportedRouteMask()) + s;
        if (k.equals(kind)) return;
        kind = k;
        view.buttons.removeAllViews();
        if (s == Call.STATE_SELECT_PHONE_ACCOUNT) {
            for (PhoneAccountHandle h : sims(c)) row(58, button(label(h), false, () -> c.phoneAccountSelected(h, false)));
            row(58, red("Cancel", c::disconnect));
        } else if (ring) {
            if (c.getDetails().can(Call.Details.CAPABILITY_RESPOND_VIA_TEXT)) row(48, button("Decline with a message", false, () -> message(c)));
            row(58, red("Decline", this::decline), button("Answer", true, this::answer));
        } else if (keypad) {
            digits = Ui.text(this, 28, Art.thin, Art.INK); digits.setGravity(android.view.Gravity.CENTER); digits.setText(typed);
            view.buttons.addView(digits, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.px(this, 40)));
            for (String line : new String[]{"123", "456", "789", "*0#"}) {
                TextView[] t = new TextView[3];
                for (int i = 0; i < 3; i++) t[i] = tone(c, line.charAt(i));
                row(54, t);
            }
            row(54, button("Hide keypad", false, () -> { keypad = false; refresh(); }), red("End", c::disconnect));
        } else {
            boolean muted = a != null && a.isMuted(), loud = a != null && a.getRoute() != CallAudioState.ROUTE_EARPIECE && a.getRoute() != CallAudioState.ROUTE_WIRED_HEADSET;
            boolean blue = a != null && (a.getSupportedRouteMask() & CallAudioState.ROUTE_BLUETOOTH) != 0;
            String out = a != null && a.getRoute() == CallAudioState.ROUTE_BLUETOOTH ? "Bluetooth" : blue ? "Sound" : "Speaker";
            row(58, button("Mute", muted, () -> mute(!muted)), button(out, loud, () -> { if (blue) route(); else speak(!loud); }), button("Keypad", false, () -> { keypad = true; refresh(); }));
            if (live) {
                boolean held = s == Call.STATE_HOLDING;
                TextView hold = button(held ? "Resume" : "Hold", held, () -> { if (held) c.unhold(); else c.hold(); });
                TextView add = join ? button("Join calls", false, () -> join(c)) : button("Add call", false, () -> startActivity(new Intent(this, PhoneActivity.class)));
                row(58, hold, add);
            }
            row(58, red("End", c::disconnect));
        }
        view.requestLayout();
    }
    @SuppressWarnings("deprecation")
    private static List<PhoneAccountHandle> sims(Call c) {
        for (Bundle b : new Bundle[]{c.getDetails().getIntentExtras(), c.getDetails().getExtras()}) {
            List<PhoneAccountHandle> l = b == null ? null : b.getParcelableArrayList(Call.AVAILABLE_PHONE_ACCOUNTS);
            if (l != null) return l;
        }
        return new ArrayList<>();
    }
    private TextView button(String s, boolean on, Runnable r) { TextView t = Ui.button(this, s); Ui.paint(t, on); t.setOnClickListener(v -> r.run()); return t; }
    private TextView red(String s, Runnable r) { TextView t = button(s, false, r); t.setTextColor(0xFFFF7A69); return t; }
    private TextView tone(Call c, char k) {
        TextView t = Ui.button(this, String.valueOf(k));
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 24);
        t.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { c.playDtmfTone(k); typed += k; digits.setText(typed); v.setAlpha(.5f); }
            else if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) { c.stopDtmfTone(); v.setAlpha(1); }
            return true;
        });
        return t;
    }
    private void row(int height, TextView... all) {
        LinearLayout r = new LinearLayout(this); r.setBaselineAligned(false);
        for (TextView t : all) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, Ui.px(this, height), 1); l.setMargins(Ui.px(this, 4), Ui.px(this, 4), Ui.px(this, 4), Ui.px(this, 4)); r.addView(t, l); }
        view.buttons.addView(r);
    }
    @SuppressWarnings("deprecation") private void mute(boolean on) { if (CallHub.service != null) CallHub.service.setMuted(on); }
    @SuppressWarnings("deprecation") private void audioTo(int route) { if (CallHub.service != null) CallHub.service.setAudioRoute(route); }
    private void speak(boolean on) { audioTo(on ? CallAudioState.ROUTE_SPEAKER : CallAudioState.ROUTE_WIRED_OR_EARPIECE); }
    private void route() {
        Map<String, Runnable> m = Sheet.items();
        m.put("Bluetooth", () -> audioTo(CallAudioState.ROUTE_BLUETOOTH));
        m.put("Speaker", () -> audioTo(CallAudioState.ROUTE_SPEAKER));
        m.put("Phone", () -> audioTo(CallAudioState.ROUTE_WIRED_OR_EARPIECE));
        Sheet.show(this, "Play sound on", m);
    }
    private void message(Call c) {
        Map<String, Runnable> m = Sheet.items();
        for (String s : new String[]{"I will call you back soon", "I am driving, call you later", "In a meeting. Please send a message"}) m.put(s, () -> c.reject(true, s));
        Sheet.show(this, "Decline and send", m);
    }
    private void waiting(Call now, Call next) {
        Map<String, Runnable> m = Sheet.items();
        m.put("Hold this call and answer", () -> next.answer(VideoProfile.STATE_AUDIO_ONLY));
        m.put("End this call and answer", () -> { now.disconnect(); next.answer(VideoProfile.STATE_AUDIO_ONLY); });
        m.put("Decline " + title(next), () -> next.reject(false, null));
        Sheet.show(this, title(next), m);
    }
    private void swap(Call now, Call held) { if (CallHub.state(now) == Call.STATE_ACTIVE) now.hold(); held.unhold(); }
    private void join(Call c) { if (!c.getConferenceableCalls().isEmpty()) c.conference(c.getConferenceableCalls().get(0)); else c.mergeConference(); }

    @Override public void answer() {
        if (demo != null) { demoLive(); return; }
        Call c = CallHub.with(Call.STATE_RINGING);
        if (c != null) c.answer(VideoProfile.STATE_AUDIO_ONLY);
    }
    @Override public void decline() {
        if (demo != null) { leave("Declined"); return; }
        Call c = CallHub.with(Call.STATE_RINGING);
        if (c != null) c.reject(false, null);
    }
    @SuppressWarnings("deprecation")
    private void leave(String why) {
        near(false); if (demo != null) demoEnd = why; stopDemo(); Sheet.close(this);
        boolean pretend = why.equals(demoEnd);
        demoEnd = null;
        view.end(why, () -> {
            if (CallHub.main() != null) { fresh(); view.run(true); CallHub.changed = changed; refresh(); return; } // another call began meanwhile
            if (!pretend && !Prefs.on(this, "fast", false) && Prefs.vaultReady(this) && getSystemService(KeyguardManager.class).isKeyguardLocked())
                startActivity(new Intent(this, LockActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
            finishAndRemoveTask(); overridePendingTransition(0, 0);
        });
    }

    // ---- the demo call ----
    private String demo, demoEnd; private long demoSince;
    private final Runnable demoTick = this::demoScreen;
    static void demo(Context c, boolean incoming) { c.startActivity(new Intent(c, CallActivity.class).putExtra(DEMO, incoming ? "in" : "out")); }
    private void demo(Intent i) {
        demo = i.getStringExtra(DEMO); demoSince = 0;
        if (demo == null) return;
        demoScreen();
        if (demo.equals("out")) main.postDelayed(this::demoLive, 5000);
    }
    private void stopDemo() { demo = null; main.removeCallbacks(demoTick); }
    private void demoLive() { if (demo == null || demoSince > 0) return; demoSince = System.currentTimeMillis(); demoScreen(); }
    private void demoScreen() {
        if (demo == null || view.ended()) return;
        boolean in = demo.equals("in"), live = demoSince > 0;
        view.who(in ? "Arjun Rao" : "Meera Iyer", in ? "AR" : "MI");
        view.state(in, in && !live, live);
        view.status(live ? clock((System.currentTimeMillis() - demoSince) / 1000) + ", demo" : in ? "Demo incoming call" : "Demo call, ringing");
        String k = in && !live ? "dring" : "dlive";
        if (!k.equals(kind)) {
            kind = k;
            view.buttons.removeAllViews();
            if (in && !live) row(58, red("Decline", this::decline), button("Answer", true, this::answer)); else row(58, red("End", () -> leave("Call ended")));
            view.requestLayout();
        }
        main.removeCallbacks(demoTick);
        if (live) main.postDelayed(demoTick, 1000);
    }
}
