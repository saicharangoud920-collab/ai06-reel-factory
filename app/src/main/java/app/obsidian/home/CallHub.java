package app.obsidian.home;

import android.telecom.Call;
import java.util.ArrayList;
import java.util.List;

/** The calls happening right now. Main thread only. */
final class CallHub {
    static final List<Call> calls = new ArrayList<>();
    static final List<Note> missed = new ArrayList<>();
    static CallService service;
    static Runnable changed;
    static String lastEnd = "Call ended";
    private CallHub() { }

    static boolean busy() { return !calls.isEmpty(); }
    static int state(Call c) { return c.getDetails().getState(); }
    static void tell() {
        for (Call c : calls) if (state(c) == Call.STATE_DISCONNECTED) lastEnd = CallService.why(c); // the call that just ended, not an earlier one
        if (changed != null) changed.run(); if (HomeActivity.live != null) HomeActivity.live.pillText();
    }
    static Call with(int... states) { for (int s : states) for (Call c : calls) if (c.getParent() == null && state(c) == s) return c; return null; }
    /** The call to show large: one being talked on first, then one being made, then one ringing. */
    static Call main() {
        Call c = with(Call.STATE_SELECT_PHONE_ACCOUNT, Call.STATE_ACTIVE, Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_PULLING_CALL, Call.STATE_RINGING, Call.STATE_SIMULATED_RINGING, Call.STATE_HOLDING, Call.STATE_NEW, Call.STATE_DISCONNECTING);
        return c;
    }
    static Call other(Call main) {
        for (Call c : calls) if (c != main && c.getParent() == null && state(c) != Call.STATE_DISCONNECTED && state(c) != Call.STATE_DISCONNECTING) return c;
        return null;
    }
}
