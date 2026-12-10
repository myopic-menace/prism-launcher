package app.personal.launcher;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * Keeps crashes on the phone (in Prism's private storage, never sent anywhere) so they can be
 * read in Settings and shared. The log is capped at about 64 KB, newest kept.
 */
final class ErrorLog {
    private ErrorLog() {}

    private static final long MAX = 64 * 1024;
    private static File file;
    private static String version = "?";

    static void install(Context c) {
        file = new File(c.getFilesDir(), "errors.log");
        try {
            version = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Throwable ignored) {
        }
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                record("Crash on " + t.getName(), e);
                if (prev != null) prev.uncaughtException(t, e);
            }
        });
    }

    static synchronized void record(String what, Throwable e) {
        if (file == null) return;
        try {
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            pw.println("— " + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(new java.util.Date())
                    + "  Prism " + version + "  " + what);
            e.printStackTrace(pw);
            pw.println();
            pw.flush();
            String entry = sw.toString();
            String old = read();
            String all = old + entry;
            if (all.length() > MAX) all = all.substring((int) (all.length() - MAX));
            FileOutputStream out = new FileOutputStream(file);
            try {
                out.write(all.getBytes("UTF-8"));
            } finally {
                out.close();
            }
        } catch (Throwable ignored) {
        }
    }

    static synchronized String read() {
        if (file == null || !file.exists()) return "";
        try {
            byte[] b = new byte[(int) Math.min(file.length(), MAX * 2)];
            java.io.FileInputStream in = new java.io.FileInputStream(file);
            try {
                int n = 0;
                while (n < b.length) {
                    int r = in.read(b, n, b.length - n);
                    if (r < 0) break;
                    n += r;
                }
                return new String(b, 0, n, "UTF-8");
            } finally {
                in.close();
            }
        } catch (Throwable e) {
            return "";
        }
    }

    static synchronized void clear() {
        if (file != null) file.delete();
    }

    /** Shows the log with Share and Clear. */
    static void show(final Context c) {
        final Pal pal = HomeActivity.I.panePal;
        final String log = read();
        final Sheet s = new Sheet(c, "Error log");
        android.widget.TextView t = Ui.text(c, log.length() == 0 ? "No errors recorded." : log, 11.5f, pal.text2, android.graphics.Typeface.MONOSPACE);
        t.setTextIsSelectable(true);
        t.setPadding(Util.dp(c, 20), Util.dp(c, 4), Util.dp(c, 20), Util.dp(c, 12));
        android.widget.ScrollView sv = new android.widget.ScrollView(c);
        sv.addView(t);
        s.body.addView(sv, new android.widget.LinearLayout.LayoutParams(-1, Util.dp(c, log.length() == 0 ? 60 : 320)));
        if (log.length() > 0) {
            s.row(Glyphs.SHARE, "Share log", "Send it to whoever is fixing Prism", false, new Runnable() {
                @Override
                public void run() {
                    android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
                    i.setType("text/plain");
                    i.putExtra(android.content.Intent.EXTRA_SUBJECT, "Prism error log");
                    i.putExtra(android.content.Intent.EXTRA_TEXT, log);
                    HomeActivity.I.startSafely(android.content.Intent.createChooser(i, "Share log"));
                }
            });
            s.row(Glyphs.TRASH, "Clear log", null, true, new Runnable() {
                @Override
                public void run() {
                    clear();
                }
            });
        }
        s.show();
    }
}
