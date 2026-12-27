package app.obsidian.home;

import android.content.Context;
import android.media.AudioManager;
import android.view.KeyEvent;

/** Controls whichever music app is playing, the same way headphone buttons do. */
final class Media {
    private Media() { }
    static boolean playing(Context c) { return c.getSystemService(AudioManager.class).isMusicActive(); }
    static void key(Context c, int code) {
        AudioManager a = c.getSystemService(AudioManager.class);
        a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
        a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
    }
}
