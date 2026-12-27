package app.obsidian.home;

import android.content.Context;
import android.os.Build;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Keeps the last problem on the phone so it can be copied from Settings. Turns the vault off if the vault caused it. */
final class Crash {
    private Crash() { }
    private static File file(Context c) { return new File(c.getFilesDir(), "problem.txt"); }
    static void watch(Context c) {
        Thread.UncaughtExceptionHandler system = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            StringWriter w = new StringWriter();
            e.printStackTrace(new PrintWriter(w));
            String s = w.toString();
            try { Files.write(file(c).toPath(), ("Obsidian " + version(c) + ", Android " + Build.VERSION.RELEASE + ", " + Build.MODEL + "\n" + s).getBytes(StandardCharsets.UTF_8)); }
            catch (IOException ignored) { /* nothing more can be done here */ }
            if (s.contains("LockActivity") || s.contains("LockView")) Prefs.of(c).edit().putBoolean("vault", false).commit();
            if (system != null) system.uncaughtException(t, e);
        });
    }
    static String last(Context c) {
        try { return file(c).exists() ? new String(Files.readAllBytes(file(c).toPath()), StandardCharsets.UTF_8) : null; }
        catch (IOException e) { return null; }
    }
    static String version(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; }
        catch (android.content.pm.PackageManager.NameNotFoundException e) { return "?"; }
    }
}
