package app.obsidian.home;

import android.app.PendingIntent;

/** What the wall shows for one notification. */
final class Note {
    String key, pkg, app, title, text;
    int color;
    PendingIntent open;
    boolean autoCancel;
}
