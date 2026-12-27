package app.obsidian.home;

/** Something the wall opens for. */
final class Note {
    final String key, app, title, text, button;
    final int color;
    final Runnable action;
    Note(String key, String app, String title, String text, int color, String button, Runnable action) {
        this.key = key; this.app = app; this.title = title; this.text = text; this.color = color; this.button = button; this.action = action;
    }
}
