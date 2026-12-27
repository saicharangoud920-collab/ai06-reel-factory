package app.obsidian.home;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telecom.Call;
import android.telecom.VideoProfile;

/** The buttons on the call notification. */
public final class CallActions extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        Call call = CallHub.with(Call.STATE_RINGING);
        if ("answer".equals(i.getAction()) && call != null) call.answer(VideoProfile.STATE_AUDIO_ONLY);
        else if ("end".equals(i.getAction())) {
            if (call != null) call.reject(false, null);
            else if (CallHub.main() != null) CallHub.main().disconnect();
        }
    }
}
