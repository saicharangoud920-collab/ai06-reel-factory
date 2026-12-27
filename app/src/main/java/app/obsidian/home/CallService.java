package app.obsidian.home;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Person;
import android.content.Intent;
import android.net.Uri;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.DisconnectCause;
import android.telecom.InCallService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Android hands us every call here once Obsidian is the phone app. The network still carries the voice. */
public final class CallService extends InCallService {
    private static final int ID = 7;
    private final ExecutorService work = Executors.newSingleThreadExecutor();
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean loud;
    private final Call.Callback watch = new Call.Callback() {
        @Override public void onStateChanged(Call c, int s) { if (s == Call.STATE_DISCONNECTED) CallHub.lastEnd = why(c); note(); CallHub.tell(); }
        @Override public void onDetailsChanged(Call c, Call.Details d) { CallHub.tell(); }
        @Override public void onParentChanged(Call c, Call p) { CallHub.tell(); }
        @Override public void onConferenceableCallsChanged(Call c, java.util.List<Call> l) { CallHub.tell(); }
    };

    @Override public void onCreate() {
        super.onCreate();
        People.init(this);
        NotificationManager m = getSystemService(NotificationManager.class);
        NotificationChannel in = new NotificationChannel("ringing", "Incoming calls", NotificationManager.IMPORTANCE_HIGH);
        in.setSound(null, null); // Android plays the ringtone itself
        m.createNotificationChannel(in);
        m.createNotificationChannel(new NotificationChannel("ongoing", "Current call", NotificationManager.IMPORTANCE_LOW));
    }
    @Override public void onCallAdded(Call c) {
        CallHub.service = this;
        CallHub.calls.add(c);
        c.registerCallback(watch);
        startActivity(screen());
        note();
        main.postDelayed(() -> { if (!CallActivity.shown && CallHub.with(Call.STATE_RINGING) != null) { loud = true; note(); } }, 1200);
        CallHub.tell();
    }
    @Override public void onCallRemoved(Call c) {
        c.unregisterCallback(watch);
        CallHub.calls.remove(c);
        CallHub.lastEnd = why(c);
        DisconnectCause why = c.getDetails().getDisconnectCause();
        if (why != null && why.getCode() == DisconnectCause.MISSED) missed(number(c));
        note();
        CallHub.tell();
    }
    private static String why(Call c) {
        DisconnectCause why = c.getDetails().getDisconnectCause();
        int code = why == null ? DisconnectCause.UNKNOWN : why.getCode();
        return code == DisconnectCause.BUSY ? "Line busy" : code == DisconnectCause.REJECTED ? "Declined" : code == DisconnectCause.MISSED ? "Missed call"
            : code == DisconnectCause.ERROR && why.getLabel() != null && why.getLabel().length() > 0 ? why.getLabel().toString() : "Call ended";
    }
    @SuppressWarnings("deprecation")
    @Override public void onCallAudioStateChanged(CallAudioState s) { CallHub.tell(); }
    @Override public void onBringToForeground(boolean keypad) { startActivity(screen()); }
    @Override public boolean onUnbind(Intent i) {
        getSystemService(NotificationManager.class).cancel(ID);
        CallHub.calls.clear(); CallHub.service = null; CallHub.tell();
        return super.onUnbind(i);
    }
    @Override public void onDestroy() { work.shutdown(); super.onDestroy(); }

    static String number(Call c) { Uri h = c.getDetails().getHandle(); return h == null || h.getSchemeSpecificPart() == null ? "" : h.getSchemeSpecificPart(); }

    private void missed(String number) {
        work.execute(() -> {
            String n = People.name(this, number);
            String title = n != null ? n : number.isEmpty() ? "Private number" : People.pretty(number);
            main.post(() -> {
                CallHub.missed.add(new Note("missed" + number, "Missed call", title, "Rang at " + Clock.time(this), 0xFFFF9DB0, "Call back", () -> PhoneActivity.call(this, number)));
                if (HomeActivity.live != null) HomeActivity.live.missed();
            });
        });
    }

    private Intent screen() { return new Intent(this, CallActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION | Intent.FLAG_ACTIVITY_NO_ANIMATION); }
    private PendingIntent act(String what) {
        return PendingIntent.getBroadcast(this, what.hashCode(), new Intent(this, CallActions.class).setAction(what), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private void note() {
        NotificationManager m = getSystemService(NotificationManager.class);
        Call c = CallHub.main();
        if (c == null) { loud = false; m.cancel(ID); return; }
        PendingIntent open = PendingIntent.getActivity(this, 0, screen(), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        String who = c.getDetails().getContactDisplayName();
        if (who == null || who.isEmpty()) who = number(c).isEmpty() ? "Private number" : People.pretty(number(c));
        boolean ringing = CallHub.state(c) == Call.STATE_RINGING;
        Notification.Builder b = new Notification.Builder(this, ringing && loud ? "ringing" : "ongoing")
            .setSmallIcon(R.drawable.g_phone).setContentTitle(who).setContentText(ringing ? "Incoming call" : "Tap to return to the call")
            .setContentIntent(open).setOngoing(true).setCategory(Notification.CATEGORY_CALL).setColor(0xFF050506);
        if (ringing && loud) {
            b.setFullScreenIntent(open, true);
            b.setStyle(Notification.CallStyle.forIncomingCall(new Person.Builder().setName(who).setImportant(true).build(), act("end"), act("answer")));
        } else b.addAction(new Notification.Action.Builder(null, ringing ? "Decline" : "End call", act("end")).build());
        m.notify(ID, b.build());
    }
}
