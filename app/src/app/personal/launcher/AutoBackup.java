package app.personal.launcher;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.DocumentsContract;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * A backup a week, saved by itself to a folder you picked once (5.10). It is made as you leave Home, so
 * it never gets in the way, and the last four are kept. Only files made here are ever deleted.
 */
final class AutoBackup {
    private AutoBackup() {}

    /** This phone's own settings: a backup never carries them (see {@link Backup}). */
    static final String TREE = "auto_backup_tree", OK = "auto_backup_ok", TRIED = "auto_backup_tried",
            FILES = "auto_backup_files", FAILED = "auto_backup_failed", TOLD = "auto_backup_told";
    private static final List<String> OWN = Arrays.asList(TREE, OK, TRIED, FILES, FAILED, TOLD);
    private static final long DAY = 86400000L;
    static final int KEEP = 4;
    private static final int RW = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;

    private static Prefs p() {
        return LauncherApp.I.prefs;
    }

    static boolean own(String key) {
        return OWN.contains(key);
    }

    static boolean on() {
        return p().getString(TREE, "").length() > 0;
    }

    static String folder() {
        return FileIndex.label(p().getString(TREE, ""));
    }

    static boolean failed() {
        return p().getBool(FAILED, false);
    }

    /** @return false when Android won't let Prism keep the folder */
    static boolean turnOn(Context c, Uri tree) {
        try {
            c.getContentResolver().takePersistableUriPermission(tree, RW);
        } catch (Exception e) {
            return false;
        }
        String was = p().getString(TREE, "");
        if (!was.equals(tree.toString())) {
            release(c, was);
            p().putString(FILES, ""); // those in the old folder stay where they are
        }
        p().putString(TREE, tree.toString());
        p().putBool(FAILED, false);
        return true;
    }

    /** The files already made stay. */
    static void turnOff(Context c) {
        release(c, p().getString(TREE, ""));
        android.content.SharedPreferences.Editor e = p().edit();
        for (String k : OWN) e.remove(k);
        e.apply();
    }

    private static void release(Context c, String tree) {
        if (tree.length() == 0) return;
        // the same folder may be one that search looks in: that needs reading only
        boolean read = FileIndex.roots().contains(tree);
        try {
            c.getContentResolver().releasePersistableUriPermission(Uri.parse(tree), read ? Intent.FLAG_GRANT_WRITE_URI_PERMISSION : RW);
        } catch (Exception ignored) {
        }
    }

    /** Whether it is time. A clock that was set back must not put it off for good. */
    static boolean due(long now) {
        if (!on()) return false;
        long ok = p().getLong(OK, 0), tried = p().getLong(TRIED, 0);
        if (ok <= now && now - ok < 7 * DAY) return false;
        return tried > now || now - tried >= DAY / 4;
    }

    /** Leaving Home: makes one if it is time. */
    static void leaving(Context c) {
        if (due(System.currentTimeMillis())) start(c, null);
    }

    /** @param done told on the main thread whether it was saved */
    static void start(Context c, final Runnable done) {
        final Context app = c.getApplicationContext();
        final long now = System.currentTimeMillis();
        p().putLong(TRIED, now);
        Notes.flush();
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                boolean ok = false;
                try {
                    save(app, now);
                    ok = true;
                } catch (Exception e) {
                    ErrorLog.record("Weekly backup", e);
                }
                android.content.SharedPreferences.Editor e = p().edit();
                e.putBoolean(FAILED, !ok);
                if (ok) e.putLong(OK, now).putLong("last_backup", now).putBoolean(TOLD, false);
                e.apply();
                if (done != null) LauncherApp.I.main.post(done);
            }
        });
    }

    private static void save(Context c, long now) throws Exception {
        if (HomeModel.frozen) throw new Exception("Home is being restored");
        byte[] bytes = Backup.build(c).toString().getBytes("UTF-8");
        ContentResolver r = c.getContentResolver();
        Uri tree = Uri.parse(p().getString(TREE, ""));
        Uri dir = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
        String name = "prism-weekly-" + new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(now)) + ".json";
        Uri file = DocumentsContract.createDocument(r, dir, "application/json", name);
        if (file == null) throw new Exception("No file could be made in the folder");
        try {
            OutputStream out = r.openOutputStream(file, "wt");
            if (out == null) throw new Exception("The file can’t be written");
            try {
                out.write(bytes);
            } finally {
                out.close();
            }
        } catch (Exception e) {
            // half a backup is worse than none
            delete(r, file);
            throw e;
        }
        List<String> files = new ArrayList<String>();
        for (String f : p().getString(FILES, "").split("\n")) if (f.length() > 0) files.add(f);
        files.add(file.toString());
        while (files.size() > KEEP) delete(r, Uri.parse(files.remove(0)));
        StringBuilder b = new StringBuilder();
        for (String f : files) b.append(f).append('\n');
        p().putString(FILES, b.toString());
    }

    private static void delete(ContentResolver r, Uri file) {
        try {
            DocumentsContract.deleteDocument(r, file);
        } catch (Exception ignored) {
            // moved or deleted by hand
        }
    }

    /** Back on Home: said once when it stops working, not every day. */
    static void tell(Context c) {
        if (!on() || !failed() || p().getBool(TOLD, false)) return;
        p().putBool(TOLD, true);
        Util.toast(c, "The weekly backup couldn’t be saved. See Settings, General");
    }
}
