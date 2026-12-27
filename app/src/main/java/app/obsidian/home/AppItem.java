package app.obsidian.home;

import android.content.ComponentName;
import android.graphics.Bitmap;

/** One installed app. */
final class AppItem {
    final ComponentName name;
    final String label;
    final int glyph;          // our own drawn icon, or 0
    volatile Bitmap flat;     // drawer picture
    volatile Bitmap[] lit;    // home pictures: dim, lit from the left, lit from the right

    AppItem(ComponentName name, String label, int glyph) {
        this.name = name; this.label = label; this.glyph = glyph;
    }
    String key() { return name.flattenToString(); }
    String pkg() { return name.getPackageName(); }
}
