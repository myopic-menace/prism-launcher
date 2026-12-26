package app.personal.launcher;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.ProviderInfo;
import android.database.Cursor;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Swiping up on an icon, and the weekly backup (5.10): tools/screen-shots/shots.sh /tmp/out SwipeChecks */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-night-xxhdpi", shadows = PinChecks.Phone.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SwipeChecks {
    private static final int W = 1233, H = 2673;
    private HomeActivity a;

    @Before
    public void home() throws Exception {
        Shots.appsSeeded = false;
        PinChecks.Phone.has.clear();
        PinChecks.Phone.opened.clear();
        PinChecks.Phone.ours = true;
        float font = Float.parseFloat(System.getProperty("shots.font", "1"));
        if (font != 1f) RuntimeEnvironment.setFontScale(font);
        Shots.seedApps();
        a = Robolectric.buildActivity(HomeActivity.class).setup().get();
        Shots.bars(a);
        Shots.idle();
        frame();
    }

    private View root() {
        return a.getWindow().getDecorView();
    }

    private void frame() {
        Shots.shot(root(), W, H);
    }

    private static AppEntry app(String name) {
        for (AppEntry e : LauncherApp.I.apps.all()) if (e.origLabel.equals(name)) return e;
        throw new AssertionError(name);
    }

    private TextView says(String text) {
        List<TextView> l = new ArrayList<TextView>();
        for (View r : roots()) Shots.all(r, TextView.class, l);
        for (TextView t : l) if (t.isShown() && t.getText().toString().equals(text)) return t;
        return null;
    }

    private List<View> roots() {
        List<View> l = new ArrayList<View>();
        l.add(root());
        android.app.Dialog d = org.robolectric.shadows.ShadowDialog.getLatestDialog();
        if (d != null && d.isShowing()) l.add(d.getWindow().getDecorView());
        return l;
    }

    private void tap(String text) {
        View v = says(text);
        assertNotNull(text, v);
        while (!v.hasOnClickListeners()) v = (View) v.getParent();
        v.performClick();
        Shots.settle(800);
        frame();
    }

    /** A finger from the middle of a view, moved by dy pixels in steps. */
    private void swipe(View v, float dy, float back) {
        int[] at = new int[2];
        v.getLocationInWindow(at);
        float x = at[0] + v.getWidth() / 2f, y = at[1] + v.getHeight() / 2f;
        long t = android.os.SystemClock.uptimeMillis();
        int n = 12;
        send(t, t, MotionEvent.ACTION_DOWN, x, y);
        for (int i = 1; i <= n; i++) send(t, t + i * 16, MotionEvent.ACTION_MOVE, x, y + dy * i / n);
        for (int i = 1; back != 0 && i <= n; i++) send(t, t + (n + i) * 16, MotionEvent.ACTION_MOVE, x, y + dy + back * i / n);
        send(t, t + 2 * n * 16 + 16, MotionEvent.ACTION_UP, x, y + dy + back);
        Shots.settle(1500);
        frame();
    }

    private void send(long down, long at, int what, float x, float y) {
        MotionEvent e = MotionEvent.obtain(down, at, what, x, y, 0);
        root().dispatchTouchEvent(e);
        e.recycle();
    }

    private HomeItem put(HomeItem it) {
        a.surface.model.items.add(it);
        a.surface.model.save();
        a.surface.syncHome(false);
        Shots.settle(400);
        frame();
        return it;
    }

    private String launched() {
        Intent i = Shadows.shadowOf(a.getApplication()).getNextStartedActivity();
        return i == null || i.getComponent() == null ? null : i.getComponent().getPackageName();
    }

    private int count(String name) {
        return LauncherApp.I.apps.launchCount(app(name));
    }

    private boolean drawerOpen() throws Exception {
        java.lang.reflect.Field f = HomeSurface.class.getDeclaredField("drawerP");
        f.setAccessible(true);
        return f.getFloat(a.surface) > 0.5f;
    }

    private void closeDrawer() {
        a.surface.goHome();
        Shots.settle(1500);
        frame();
    }

    @Test
    public void anIconWithASwipe() throws Exception {
        PinChecks.Phone.offer("com.example.messages", "new", "New message", false, false, new ColorDrawable(0xFF336699));
        HomeItem it = put(HomeItem.forApp(app("Messages"), HomeItem.DOCK, 1, 0));
        View v = a.surface.viewOf(it);
        swipe(v, -400, 0);
        assertTrue("no swipe set: the drawer, as always", drawerOpen());
        closeDrawer();

        a.surface.onItemLongPress(v, it);
        Shots.settle(800);
        frame();
        Shots.save(Shots.shot(root(), W, H), "swipe-menu");
        tap("Swipe Up…");
        for (View r : roots()) Shots.save(Shots.shot(r, W, H), "swipe-sheet" + (r == root() ? "" : "-window"));
        assertNotNull(says("Open the app drawer"));
        tap("New message");
        assertEquals("new", it.up.sid);
        assertTrue("Android keeps it", PinChecks.Phone.kept("com.example.messages").contains("new"));
        v = a.surface.viewOf(it);
        swipe(v, -400, 0);
        assertFalse(drawerOpen());
        assertEquals(Arrays.asList("com.example.messages/new"), PinChecks.Phone.opened);
        assertEquals("back in its place", 0f, v.getTranslationY(), 0.01f);
        swipe(v, -400, 380);
        assertEquals("back down again: nothing", 1, PinChecks.Phone.opened.size());
        assertFalse(drawerOpen());
        swipe(v, 500, 0);
        assertEquals("down is still search", View.VISIBLE, a.surface.search.getVisibility());
        closeDrawer();
        int was = count("Messages");
        v.performClick();
        Shots.settle(800);
        assertEquals("a tap still opens the app", was + 1, count("Messages"));

        // kept through a restart, a backup and Undo
        HomeItem read = HomeItem.fromJson(new org.json.JSONObject(it.toJson().toString()));
        assertEquals("new", read.up.sid);
        LauncherApp.I.apps.reload();
        Shots.idle();
        assertEquals("New message", LauncherApp.I.apps.find(it.up).label);
        // to another app
        setSwipe(it, app("Phone"));
        Shots.settle(1000);
        assertFalse("let go once nothing on Home uses it", PinChecks.Phone.kept("com.example.messages").contains("new"));
        was = count("Phone");
        swipe(a.surface.viewOf(it), -400, 0);
        assertEquals(was + 1, count("Phone"));
        // the app it opened is gone: the drawer again
        it.up.pkg = "com.example.gone";
        it.up.cls = "com.example.gone.Main";
        swipe(a.surface.viewOf(it), -400, 0);
        assertTrue(drawerOpen());
        closeDrawer();
        setSwipe(it, null);
        assertFalse("nothing extra is written without one", it.toJson().has("up"));
    }

    private void setSwipe(HomeItem it, AppEntry e) throws Exception {
        java.lang.reflect.Method m = HomeSurface.class.getDeclaredMethod("setSwipe", HomeItem.class, AppEntry.class);
        m.setAccessible(true);
        m.invoke(a.surface, it, e);
    }

    @Test
    public void aFolderThatOpensItsFirstApp() throws Exception {
        HomeItem x = put(HomeItem.forApp(app("Maps"), 0, 0, HomeModel.HEADER_ROWS)), y = put(HomeItem.forApp(app("Weather"), 0, 1, HomeModel.HEADER_ROWS));
        HomeItem f = a.surface.model.dropIntoFolder(y, x);
        a.surface.syncHome(false);
        Shots.settle(600);
        frame();
        int maps = count("Maps");
        assertFalse(f.toJson().has("cover"));
        a.surface.onItemLongPress(a.surface.viewOf(f), f);
        Shots.settle(800);
        frame();
        Shots.save(Shots.shot(root(), W, H), "swipe-folder");
        tap("Tap Opens Maps");
        assertTrue(f.cover);
        a.surface.viewOf(f).performClick();
        Shots.settle(1000);
        assertEquals(maps + 1, count("Maps"));
        swipe(a.surface.viewOf(f), -400, 0);
        java.lang.reflect.Field open = HomeSurface.class.getDeclaredField("folderView");
        open.setAccessible(true);
        assertNotNull("swiping up opens it", open.get(a.surface));
        a.surface.goHome();
        Shots.settle(1200);
        frame();
        assertTrue(HomeItem.fromJson(new org.json.JSONObject(f.toJson().toString())).cover);
        a.surface.onItemLongPress(a.surface.viewOf(f), f);
        Shots.settle(800);
        assertNotNull(says("Open Folder"));
        tap("Tap Opens the Folder");
        a.surface.viewOf(f).performClick();
        Shots.settle(1000);
        assertNotNull(open.get(a.surface));
    }

    // ------------------------------------------------------------------ weekly backup

    /** A folder on the phone, as Android's Files app offers it. */
    public static class Folder extends ContentProvider {
        static File dir;
        static boolean broken;

        @Override public boolean onCreate() { return true; }
        @Override public Bundle call(String method, String arg, Bundle x) {
            Uri u = x.getParcelable("uri", Uri.class);
            Bundle out = new Bundle();
            try {
                if (method.equals("android:createDocument")) {
                    if (broken) throw new IllegalStateException("Storage is gone");
                    String name = x.getString(DocumentsContract.Document.COLUMN_DISPLAY_NAME);
                    File f = new File(dir, name);
                    for (int i = 1; f.exists(); i++) f = new File(dir, name.replace(".json", " (" + i + ").json"));
                    f.createNewFile();
                    Uri made = DocumentsContract.buildDocumentUriUsingTree(u, "primary:Backups/" + f.getName());
                    // Robolectric can't hand over real file descriptors on newer Javas
                    Shadows.shadowOf(RuntimeEnvironment.getApplication().getContentResolver()).registerOutputStream(made, new java.io.FileOutputStream(f));
                    out.putParcelable("uri", made);
                } else if (method.equals("android:deleteDocument")) {
                    file(u).delete();
                }
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
            return out;
        }
        private static File file(Uri u) {
            return new File(dir, DocumentsContract.getDocumentId(u).replace("primary:Backups/", ""));
        }
        @Override public Cursor query(Uri u, String[] p, String s, String[] w, String o) { return null; }
        @Override public String getType(Uri u) { return "application/json"; }
        @Override public Uri insert(Uri u, ContentValues v) { return null; }
        @Override public int delete(Uri u, String s, String[] w) { return 0; }
        @Override public int update(Uri u, ContentValues v, String s, String[] w) { return 0; }
    }

    private static final long DAY = 86400000L;

    private int files() {
        return Folder.dir.list().length;
    }

    private void leave() {
        AutoBackup.leaving(a);
        Shots.settle(2500);
    }

    private String row() {
        List<TextView> l = new ArrayList<TextView>();
        Shots.all(root(), TextView.class, l);
        for (int i = 0; i < l.size(); i++) if (l.get(i).getText().toString().equals("Weekly backup")) return l.get(i + 1).getText().toString();
        return null;
    }

    @Test
    public void aBackupEveryWeek() throws Exception {
        Folder.dir = Files.createTempDirectory("weekly").toFile();
        Folder.broken = false;
        ProviderInfo pi = new ProviderInfo();
        pi.authority = "files.test";
        Robolectric.buildContentProvider(Folder.class).create(pi);
        Prefs p = LauncherApp.I.prefs;
        leave();
        assertEquals("off until a folder is picked", 0, files());
        a.openSettingsAt("Weekly backup");
        Shots.idle();
        frame();
        assertTrue(row(), row().startsWith("Off."));
        Shots.save(Shots.shot(root(), W, H), "weekly-off");
        Uri tree = DocumentsContract.buildTreeDocumentUri("files.test", "primary:Backups");
        assertTrue(SettingsView.fileChosen(a, SettingsView.REQ_WEEKLY, android.app.Activity.RESULT_OK, new Intent().setData(tree)));
        Shots.settle(3000);
        assertEquals("the first one at once", 1, files());
        assertTrue(row(), row().startsWith("On, to Backups"));
        String text = new String(Files.readAllBytes(Folder.dir.listFiles()[0].toPath()), "UTF-8");
        org.json.JSONObject made = new org.json.JSONObject(text);
        assertEquals("prism", made.getString("app"));
        assertFalse("not the folder itself", text.contains("auto_backup"));
        leave();
        assertEquals("not again the same week", 1, files());
        new File(Folder.dir, "mine.json").createNewFile();
        for (int i = 0; i < 6; i++) {
            p.putLong(AutoBackup.OK, System.currentTimeMillis() - 8 * DAY);
            p.putLong(AutoBackup.TRIED, 0);
            leave();
        }
        assertEquals("the last four, and never a file that isn't its own", AutoBackup.KEEP + 1, files());
        assertTrue(new File(Folder.dir, "mine.json").exists());

        // the folder goes: said once, tried again later, and an old backup is never lost for it
        Folder.broken = true;
        p.putLong(AutoBackup.OK, System.currentTimeMillis() - 8 * DAY);
        p.putLong(AutoBackup.TRIED, 0);
        leave();
        assertTrue(AutoBackup.failed());
        assertEquals(AutoBackup.KEEP + 1, files());
        AutoBackup.tell(a);
        Shots.settle(300);
        assertNotNull(says("The weekly backup couldn’t be saved. See Settings, General"));
        assertTrue(p.getBool(AutoBackup.TOLD, false));
        assertFalse("not at every return to Home", AutoBackup.due(System.currentTimeMillis()));
        assertTrue(AutoBackup.due(System.currentTimeMillis() + DAY));
        Folder.broken = false;
        p.putLong(AutoBackup.TRIED, 0);
        leave();
        assertFalse(AutoBackup.failed());
        // a clock that was wrong for a while
        p.putLong(AutoBackup.OK, System.currentTimeMillis() + 400 * DAY);
        p.putLong(AutoBackup.TRIED, System.currentTimeMillis() + 400 * DAY);
        assertTrue(AutoBackup.due(System.currentTimeMillis()));
        // it can be put back, and doesn't switch anything on
        assertNull(Backup.restore(a, made));
        HomeModel.frozen = false;
        AutoBackup.turnOff(a);
        assertFalse(AutoBackup.on());
        assertEquals("what was made stays", AutoBackup.KEEP + 1, files());
        leave();
        assertEquals(AutoBackup.KEEP + 1, files());
    }
}
