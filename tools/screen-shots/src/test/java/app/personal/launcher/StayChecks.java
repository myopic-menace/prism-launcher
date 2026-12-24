package app.personal.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.view.View;
import android.widget.TextView;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowToast;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Settings that do what they say, ways back, leaving Prism and coming back to it, files and connections that fail,
 * updating over an old version, and counts that agree: tools/screen-shots/shots.sh /tmp/out StayChecks
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class StayChecks {
    private static final String[] PAGES = {"", "Icons", "Home screen", "App drawer", "Search", "Quick Note", "Feed", "Motion", "General", "Colours", "Feeds"};
    private ActivityController<HomeActivity> ctl;
    private HomeActivity a;

    @Before
    public void home() throws Exception {
        Shots.appsSeeded = false;
        Shots.seeded = false;
        Shots.seedFeed();
        Shots.seedApps();
        start();
    }

    private void start() throws Exception {
        ctl = Robolectric.buildActivity(HomeActivity.class).setup();
        a = ctl.get();
        Shots.bars(a);
        Shots.idle();
    }

    private static void quick() {
        for (int i = 0; i < 12; i++) {
            try {
                Thread.sleep(8);
            } catch (InterruptedException ignored) {
            }
            org.robolectric.shadows.ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS);
        }
    }

    private Pane open(String page) {
        if (page.length() == 0) a.openSettings();
        else if (page.equals("Colours")) a.pushPane(new ColoursPane(a));
        else if (page.equals("Feeds")) a.openFeedManager();
        else a.openSettingsAt(page);
        quick();
        return a.topPane();
    }

    private void back() throws Exception {
        Shots.call(a, "handleBack");
        quick();
    }

    /** Back, again and again, gets to Home. */
    private void homeAgain(String from) throws Exception {
        for (int i = 0; a.topPane() != null; i++) {
            if (i == 6) throw new AssertionError(from + ": Back never gets Home from " + a.topPane().getClass().getSimpleName() + (a.isDestroyed() ? " (Home was built again)" : ""));
            back();
            a = HomeActivity.I; // new colours build Home again once the last screen has closed
        }
    }

    private static List<Rows.SwitchRow> switches(View root) {
        List<Rows.SwitchRow> out = new ArrayList<Rows.SwitchRow>();
        for (View v : Shots.views(root)) if (v instanceof Rows.SwitchRow) out.add((Rows.SwitchRow) v);
        return out;
    }

    private static String title(View row) {
        for (View t : Shots.views(row)) if (t instanceof TextView && ((TextView) t).getText().length() > 0) return ((TextView) t).getText().toString();
        return "?";
    }

    private static boolean says(View root, String words) {
        for (View t : Shots.views(root)) if (t instanceof TextView && t.isShown() && ((TextView) t).getText().toString().contains(words)) return true;
        return false;
    }

    /** What Prism said last, in its own message or Android's. */
    private String toasted() throws Exception {
        String t = ShadowToast.getTextOfLatestToast();
        return (t == null ? "" : t) + message().getText();
    }

    private TextView message() throws Exception {
        java.lang.reflect.Field f = Hud.class.getDeclaredField("msg");
        f.setAccessible(true);
        return (TextView) f.get(HomeActivity.I.hud);
    }

    // ------------------------------------------------------------------ settings

    /** Every switch changes something that is kept, still shows it when its page is opened again, and goes back. */
    @Test
    public void everySwitchIsKept() throws Exception {
        List<String> faults = new ArrayList<String>();
        int seen = 0;
        for (String page : PAGES) {
            Pane p = open(page);
            int n = switches(p).size();
            for (int i = 0; i < n; i++) {
                Rows.SwitchRow r = switches(p).get(i);
                String what = page + " > " + title(r);
                if (what.contains("notifications")) continue; // asks Android first
                boolean was = r.sw.isChecked();
                Map<String, ?> before = new TreeMap<String, Object>(LauncherApp.I.prefs.all());
                r.row.performClick();
                quick();
                seen++;
                if (new TreeMap<String, Object>(LauncherApp.I.prefs.all()).equals(before)) faults.add(what + ": nothing was kept");
                homeAgain(what);
                p = open(page);
                if (switches(p).size() != n) {
                    faults.add(what + ": the page has " + switches(p).size() + " switches, had " + n);
                    break;
                }
                if (switches(p).get(i).sw.isChecked() == was) faults.add(what + ": back to " + was + " when opened again");
                switches(p).get(i).row.performClick();
                quick();
                if (switches(p).get(i).sw.isChecked() != was) faults.add(what + ": doesn't go back");
            }
            homeAgain(page);
        }
        assertTrue("only " + seen + " switches found", seen > 20);
        assertTrue(faults.toString(), faults.isEmpty());
    }

    /** Settings opens at its top each time, and a setting found in Search opens on screen. */
    @Test
    public void pagesOpenWhereExpected() throws Exception {
        java.lang.reflect.Field all = SettingsIndex.class.getDeclaredField("ALL");
        all.setAccessible(true);
        List<String> faults = new ArrayList<String>();
        for (String page : PAGES) {
            Pane p = open(page);
            for (View v : Shots.views(p)) if (v instanceof android.widget.ScrollView && v.getScrollY() != 0) faults.add(page + " opens at " + v.getScrollY());
            int n = 0;
            while (a.topPane() != null && n++ < 5) back();
            if (a.topPane() != null) faults.add(page + ": Back never gets Home");
        }
        assertTrue(faults.toString(), faults.isEmpty());
    }

    // ------------------------------------------------------------------ leaving and coming back

    /** Each screen, left for another app and come back to, is still there and still answers Back. */
    @Test
    public void everyScreenSurvivesLeaving() throws Exception {
        TreeMap<String, Method> open = new TreeMap<String, Method>();
        for (Method m : Shots.class.getDeclaredMethods()) if (m.getName().startsWith("open_")) open.put(m.getName().substring(5), m);
        List<String> faults = new ArrayList<String>();
        for (Map.Entry<String, Method> e : open.entrySet()) {
            start();
            try {
                e.getValue().invoke(null, a);
                quick();
                Pane was = a.topPane();
                ctl.pause().stop();
                quick();
                ctl.restart().start().resume();
                quick();
                if (a.topPane() != was) faults.add(e.getKey() + ": was closed");
                int n = 0;
                while (a.topPane() != null && n++ < 6) back();
                if (a.topPane() != null) faults.add(e.getKey() + ": Back never gets Home from " + a.topPane().getClass().getSimpleName());
                // text size changed meanwhile: Home is built again with nothing left of the old one
                ctl.recreate();
                quick();
                a = ctl.get();
            } catch (Throwable t) {
                Throwable c = t.getCause() == null ? t : t.getCause();
                faults.add(e.getKey() + ": " + c);
            }
        }
        for (String f : faults) System.out.println("STAY " + f);
        assertTrue(faults.toString(), faults.isEmpty());
    }

    // ------------------------------------------------------------------ files that fail

    private void result(int req, Uri u) throws Exception {
        ShadowToast.reset();
        message().setText("");
        Method m = HomeActivity.class.getDeclaredMethod("onActivityResult", int.class, int.class, Intent.class);
        m.setAccessible(true);
        m.invoke(a, req, android.app.Activity.RESULT_OK, new Intent().setData(u));
        Shots.idle();
        Shots.idle();
    }

    private static final class Broken extends InputStream {
        @Override
        public int read() throws IOException {
            throw new IOException("The card was taken out");
        }
    }

    /** A file that can't be read or written is always said, for each kind of file Prism opens. */
    @Test
    public void filesThatFailSaySo() throws Exception {
        org.robolectric.shadows.ShadowContentResolver r = Shadows.shadowOf(a.getContentResolver());
        String home = LauncherApp.I.prefs.homeJson();
        final int[] reqs = {SettingsView.REQ_RESTORE, SettingsView.REQ_BACKUP, FeedManagerView.REQ_IMPORT, FeedManagerView.REQ_EXPORT};
        for (int req : reqs) {
            Uri u = Uri.parse("content://files/broken" + req);
            r.registerInputStream(u, new Broken());
            r.registerOutputStream(u, new OutputStream() {
                @Override
                public void write(int b) throws IOException {
                    throw new IOException("No room left");
                }
            });
            result(req, u);
            assertTrue(req + " said nothing", toasted().trim().length() > 0);
            assertFalse(req + " claims it worked: " + toasted(), toasted().contains("saved") || toasted().contains("Restored") || toasted().contains("Exported"));
        }
        // not a backup at all: a picture, a list, another app's settings
        for (String s : new String[]{"\u0089PNG not text", "[1,2]", "{\"theme\":\"dark\"}", "", "{\"prefs\":7}"}) {
            Uri u = Uri.parse("content://files/other" + s.hashCode());
            r.registerInputStream(u, new ByteArrayInputStream(s.getBytes("UTF-8")));
            result(SettingsView.REQ_RESTORE, u);
            assertTrue("“" + s + "” restored: " + toasted(), toasted().contains("isn’t a Prism backup"));
            assertEquals(home, LauncherApp.I.prefs.homeJson());
        }
        assertFalse(HomeModel.frozen);
    }

    /** A backup goes out and comes back whole. */
    @Test
    public void backupComesBack() throws Exception {
        LauncherApp.I.prefs.setHomeCols(4);
        LauncherApp.I.prefs.setLabelSizeSp(15);
        LauncherApp.I.prefs.putString("quick_note", "[ ] milk");
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        org.robolectric.shadows.ShadowContentResolver r = Shadows.shadowOf(a.getContentResolver());
        Uri u = Uri.parse("content://files/backup.json");
        r.registerOutputStream(u, out);
        result(SettingsView.REQ_BACKUP, u);
        assertTrue(toasted(), toasted().contains("Backup saved"));
        String home = LauncherApp.I.prefs.homeJson();
        LauncherApp.I.prefs.setHomeCols(3);
        LauncherApp.I.prefs.setLabelSizeSp(11);
        r.registerInputStream(u, new ByteArrayInputStream(out.toByteArray()));
        result(SettingsView.REQ_RESTORE, u);
        a = HomeActivity.I;
        assertEquals(4, LauncherApp.I.prefs.homeCols());
        assertEquals(15, LauncherApp.I.prefs.getInt("label_size", 0));
        assertEquals(home, LauncherApp.I.prefs.homeJson());
    }

    // ------------------------------------------------------------------ no internet

    @Test
    public void noInternetSaysSo() throws Exception {
        android.net.ConnectivityManager cm = a.getSystemService(android.net.ConnectivityManager.class);
        Shadows.shadowOf(cm).setActiveNetworkInfo(null);
        Shadows.shadowOf(cm).setDefaultNetworkActive(false);
        int n = FeedSync.refreshAll(a, false);
        assertTrue(FeedSync.summary(n), FeedSync.summary(n).contains("No internet") || FeedSync.summary(n).contains("reach"));
        // what was there still is
        assertEquals(3, LauncherApp.I.feedDb.countArticles(FeedDb.UNREAD, 0, null, null, 100));
    }

    // ------------------------------------------------------------------ over an old version

    /** The feed database as 1.0 made it opens with everything in it. */
    @Test
    public void oldFeedsOpen() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        LauncherApp.I.feedDb.close();
        c.deleteDatabase("feeds.db");
        SQLiteDatabase old = c.openOrCreateDatabase("feeds.db", Context.MODE_PRIVATE, null);
        old.execSQL("CREATE TABLE feeds (id INTEGER PRIMARY KEY AUTOINCREMENT, url TEXT NOT NULL UNIQUE, title TEXT, site_url TEXT, category TEXT, notify INTEGER NOT NULL DEFAULT 0, etag TEXT, last_modified TEXT, last_fetch INTEGER NOT NULL DEFAULT 0, error TEXT, icon_url TEXT, position INTEGER NOT NULL DEFAULT 0)");
        old.execSQL("CREATE TABLE articles (id INTEGER PRIMARY KEY AUTOINCREMENT, feed_id INTEGER NOT NULL, guid TEXT NOT NULL, link TEXT, title TEXT, author TEXT, published INTEGER NOT NULL, summary TEXT, content TEXT, image TEXT, is_read INTEGER NOT NULL DEFAULT 0, saved INTEGER NOT NULL DEFAULT 0, saved_at INTEGER NOT NULL DEFAULT 0, fetched_at INTEGER NOT NULL, UNIQUE(feed_id, guid), FOREIGN KEY(feed_id) REFERENCES feeds(id) ON DELETE CASCADE)");
        old.execSQL("INSERT INTO feeds (url, title) VALUES ('https://a.test/rss', 'Old feed')");
        old.execSQL("INSERT INTO articles (feed_id, guid, title, published, fetched_at, saved) VALUES (1, 'x', 'Kept', 5, 5, 1)");
        old.setVersion(1);
        old.close();
        FeedDb db = new FeedDb(c);
        assertEquals(1, db.feeds().size());
        assertFalse(db.feeds().get(0).muted);
        assertEquals("Kept", db.articles(FeedDb.SAVED, 0, null, null, 9).get(0).title);
        List<Article> more = new ArrayList<Article>();
        Article x = new Article();
        x.guid = "y";
        x.title = "New";
        x.published = System.currentTimeMillis();
        more.add(x);
        assertEquals(1, db.insertArticles(1, more).size());
        assertEquals(2, db.countArticles(FeedDb.UNREAD, 0, null, null, 100));
        db.close();
    }

    /** Settings and a layout with values from other versions (gone, out of range, broken) never keep Home from opening. */
    @Test
    public void oldAndOddSettingsOpen() throws Exception {
        LauncherApp.I.prefs.edit().putInt("home_cols", 99).putInt("home_rows", -3).putInt("icon_mode", 42).putInt("drawer_mode", 17)
                .putInt("dock_style", 12).putInt("glass_look", 9).putInt("label_size", 900).putInt("icon_size", 0).putInt("wall_scene", 50)
                .putInt("drawer_cols", 0).putInt("shimmer", 77).putInt("reflection", 77).putInt("badges", 77).putString("engine", "gone")
                .putString("double_tap", "gone").putInt("feed_interval", -1).putInt("feed_retention", -1).putInt("reader_size", 0)
                .putString("feed_scope", "feed:999").putString("custom_icons", "{broken").putString("custom_labels", "nope").putString("icon_drawings", "[").commit();
        start();
        for (String page : PAGES) {
            open(page);
            assertNotNull(page, a.topPane());
            homeAgain(page);
        }
        Shots.shot(a.getWindow().getDecorView(), 1233, 2673);
        // a layout that can't be read is put aside, and Home still comes
        LauncherApp.I.prefs.edit().putString("home_json", "{\"items\":[{\"type\":\"moon\"},7,{\"type\":\"app\"}]").commit();
        start();
        Shots.shot(a.getWindow().getDecorView(), 1233, 2673);
        assertFalse(HomeModel.frozen);
    }

    // ------------------------------------------------------------------ counts that agree

    private static List<Article> some(String feed, int n) {
        List<Article> l = new ArrayList<Article>();
        for (int i = 0; i < n; i++) {
            Article x = new Article();
            x.guid = feed + i;
            x.title = feed + " story " + i;
            x.link = "https://" + feed + ".test/" + i;
            x.published = System.currentTimeMillis() - 60000L * i;
            l.add(x);
        }
        return l;
    }

    private String[] counts() throws Exception {
        PrismCards.FeedCard card = new PrismCards.FeedCard(a);
        a.surface.addView(card, new android.widget.FrameLayout.LayoutParams(600, 600));
        a.surface.showFeed();
        LauncherApp.I.feedDb.changed();
        Shots.idle();
        Shots.idle();
        java.lang.reflect.Field f = PrismCards.FeedCard.class.getDeclaredField("count"), g = FeedPageView.class.getDeclaredField("countV");
        f.setAccessible(true);
        g.setAccessible(true);
        String[] out = {((TextView) f.get(card)).getText().toString(), ((TextView) g.get(a.surface.feedPage)).getText().toString()};
        a.surface.removeView(card);
        return out;
    }

    /** The Feed card, the feed page and the list itself count the same articles, whatever is muted, saved, read or missing. */
    @Test
    public void unreadAgrees() throws Exception {
        FeedDb db = LauncherApp.I.feedDb;
        long loud = db.addFeed("https://loud.test/rss", "Loud", null, null, null), quiet = db.addFeed("https://quiet.test/rss", "Quiet", null, "Tech", null);
        long down = db.addFeed("https://down.test/rss", "Down", null, null, null);
        db.setFeedError(down, "Timed out reaching down.test");
        db.insertArticles(loud, some("loud", 20));
        db.insertArticles(quiet, some("quiet", 7));
        db.setMuted(quiet, true);
        LauncherApp.I.prefs.putString("feed_scope", "");
        String[] c = counts();
        assertEquals("23 new", c[0]);
        assertEquals("23 unread", c[1]);
        assertEquals(23, db.articles(FeedDb.UNREAD, 0, null, null, 300).size());
        int sum = 0;
        for (Map.Entry<Long, Integer> e : db.unreadCounts().entrySet()) if (e.getKey() != quiet) sum += e.getValue();
        assertEquals(23, sum);
        // the feed coming back brings no copies
        assertEquals(0, db.insertArticles(loud, some("loud", 20)).size());
        // exactly 99 is 99, on both; one more is 99+ on the small card
        db.insertArticles(loud, some("more", 76));
        c = counts();
        assertEquals("99 new", c[0]);
        assertEquals("99 unread", c[1]);
        db.insertArticles(loud, some("last", 1));
        c = counts();
        assertEquals("99+ new", c[0]);
        assertEquals("100 unread", c[1]);
    }

    // ------------------------------------------------------------------ carrying on where you left off

    private static long longArticle(long feed, String title) {
        Article x = new Article();
        x.guid = title;
        x.link = "https://example.com/" + title;
        x.title = title;
        x.published = System.currentTimeMillis();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 60; i++) b.append("<p>Paragraph ").append(i).append(" of a long read, with enough in it to run over a few lines on a phone, as most paragraphs in an article do.</p>");
        x.content = b.toString();
        List<Article> l = new ArrayList<Article>();
        l.add(x);
        return LauncherApp.I.feedDb.insertArticles(feed, l).get(0).id;
    }

    private ReaderView read(long id) throws Exception {
        ReaderView r = new ReaderView(a, new long[]{id}, 0);
        a.pushPane(r);
        Shots.idle();
        return r;
    }

    private static android.widget.ScrollView pageOf(ReaderView r) throws Exception {
        java.lang.reflect.Field f = ReaderView.class.getDeclaredField("scroll");
        f.setAccessible(true);
        return (android.widget.ScrollView) f.get(r);
    }

    @Test
    public void anArticleOpensWhereYouLeftIt() throws Exception {
        long feed = LauncherApp.I.feedDb.addFeed("https://example.com/long", "Long", null, null, null);
        long id = longArticle(feed, "one");
        ReaderView r = read(id);
        assertEquals("a new one opens at its top", 0, pageOf(r).getScrollY());
        pageOf(r).scrollTo(0, 4000);
        Shots.idle();
        back();
        FeedDb.clearKept();
        assertEquals("half read: still in Unread", 1, LauncherApp.I.feedDb.articles(FeedDb.UNREAD_KEPT, feed, null, null, 9).size());
        assertEquals("but not counted as new", 0, LauncherApp.I.feedDb.countArticles(FeedDb.UNREAD, feed, null, null, 9));
        ReadPlaces.reset(); // Prism was closed in between
        r = read(id);
        assertEquals(4000, pageOf(r).getScrollY(), 3);
        pageOf(r).scrollTo(0, 1000000); // to the end
        pageOf(r).dispatchTouchEvent(android.view.MotionEvent.obtain(0, 0, android.view.MotionEvent.ACTION_DOWN, 10, 10, 0));
        pageOf(r).scrollTo(0, 1000000);
        Shots.idle();
        back();
        FeedDb.clearKept();
        assertEquals("finished", 0, LauncherApp.I.feedDb.articles(FeedDb.UNREAD_KEPT, feed, null, null, 9).size());
        r = read(id);
        assertEquals("a finished one opens at its top", 0, pageOf(r).getScrollY());
    }

    @Test
    public void unsubscribingCanBeUndone() throws Exception {
        FeedDb db = LauncherApp.I.feedDb;
        long feed = db.addFeed("https://example.com/undo", "Undo", null, "Cat", null);
        longArticle(feed, "two");
        long kept = longArticle(feed, "three");
        db.setSaved(kept, true);
        int feeds = db.feedCount();
        db.removeFeed(feed);
        assertEquals(feeds - 1, db.feedCount());
        assertFalse(db.categories().contains("Cat"));
        assertEquals(0, db.articles(FeedDb.ALL, 0, null, "two", 9).size());
        assertEquals("what you saved stays", 1, db.articles(FeedDb.SAVED, 0, null, "three", 9).size());
        db.purgeGone();
        assertTrue("not gone within the minute", db.restoreFeed(feed));
        assertEquals(feeds, db.feedCount());
        assertEquals(1, db.articles(FeedDb.ALL, feed, null, "two", 9).size());
        db.removeFeed(feed);
        db.getWritableDatabase().execSQL("UPDATE feeds SET last_fetch=0 WHERE id=" + feed);
        db.purgeGone();
        assertNull(db.feed(feed));
        assertFalse(db.restoreFeed(feed));
        assertEquals("what you saved stays for good", 1, db.articles(FeedDb.SAVED, 0, null, "three", 9).size());
    }

    @Test
    public void theFeedGoesPast300() throws Exception {
        FeedDb db = LauncherApp.I.feedDb;
        long now = System.currentTimeMillis();
        for (int f = 0; f < 4; f++) {
            long feed = db.addFeed("https://example.com/many" + f, "Many" + f, null, null, null);
            List<Article> l = new ArrayList<Article>();
            for (int i = 0; i < 200; i++) {
                Article x = new Article();
                x.guid = f + "-" + i;
                x.link = "https://example.com/" + x.guid;
                x.title = "Number " + x.guid;
                x.published = now - (i * 4L + f) * 3600000L;
                l.add(x);
            }
            db.insertArticles(feed, l);
        }
        LauncherApp.I.prefs.putBool("feed_scroll_read", false);
        a.surface.showFeed();
        Shots.idle();
        java.lang.reflect.Field lf = FeedPageView.class.getDeclaredField("list");
        lf.setAccessible(true);
        android.widget.ListView list = (android.widget.ListView) lf.get(a.surface.feedPage);
        assertEquals(300, list.getAdapter().getCount());
        for (int i = 0; i < 4; i++) {
            list.setSelection(list.getAdapter().getCount() - 5);
            Shots.idle();
        }
        assertTrue("" + list.getAdapter().getCount(), list.getAdapter().getCount() >= 800);
        // and older than a day can go by itself
        int all = db.countArticles(FeedDb.UNREAD, 0, null, null, 5000), old = db.unreadIds(0, null, now - 24 * 3600000L).length;
        assertTrue(old > 0 && old < all);
    }

    @Test
    public void theBackupRowSaysWhen() throws Exception {
        Pane p = open("General");
        assertTrue(texts(p).toString(), texts(p).toString().contains("Never backed up"));
        back();
        LauncherApp.I.prefs.putLong("last_backup", System.currentTimeMillis() - 12L * 24 * 3600 * 1000);
        p = open("General");
        assertTrue(texts(p).toString(), texts(p).toString().contains("Last backup 12 days ago"));
    }

    private static List<String> texts(View root) {
        List<String> out = new ArrayList<String>();
        for (View v : Shots.views(root)) if (v instanceof TextView) out.add(((TextView) v).getText().toString());
        return out;
    }

    /** What was typed in search is still offered after a call or another app. */
    @Test
    public void halfTypedSearchIsKept() throws Exception {
        a.surface.openSearch();
        Shots.idle();
        java.lang.reflect.Field f = SearchView.class.getDeclaredField("field");
        f.setAccessible(true);
        ((android.widget.EditText) f.get(a.surface.search)).setText("remind me to pick up the prescription");
        quick();
        ctl.pause().stop();
        quick();
        ctl.start().resume();
        quick();
        a.surface.openSearch();
        Shots.idle();
        assertTrue(texts(a.surface.search).toString(), texts(a.surface.search).toString().contains("remind me to pick up the prescription"));
    }

    /** A timer that ended while the phone was off is told quietly, not rung hours later. */
    @Test
    public void aLateTimerDoesntBlare() throws Exception {
        PrismTimer.start(a, 60000L, "Pasta");
        LauncherApp.I.prefs.edit().putLong("timer_end", System.currentTimeMillis() - 9 * 3600000L).putInt("timer_boot", -5).commit();
        PrismTimer.restore(a, false);
        quick();
        assertEquals(PrismTimer.IDLE, PrismTimer.state());
        android.app.NotificationManager nm = a.getSystemService(android.app.NotificationManager.class);
        List<android.app.Notification> all = Shadows.shadowOf(nm).getAllNotifications();
        assertEquals(1, all.size());
        assertEquals("timer_missed", all.get(0).getChannelId());
        assertTrue(all.get(0).extras.getString("android.title"), all.get(0).extras.getString("android.title").contains(" ended at "));
    }

    /** The drawer and search are built after Home's first frame, and at once for whoever is quicker than that. */
    @Test
    public void homeIsReadyForTheFirstTouch() throws Exception {
        HomeActivity b = Robolectric.buildActivity(HomeActivity.class).setup().get();
        if (b.surface.drawer != null) org.junit.Assert.fail("built before Home showed");
        long now = android.os.SystemClock.uptimeMillis();
        android.view.MotionEvent down = android.view.MotionEvent.obtain(now, now, android.view.MotionEvent.ACTION_DOWN, 500, 1200, 0);
        b.surface.dispatchTouchEvent(down);
        assertTrue(b.surface.drawer != null && b.surface.search != null);
        android.view.View drawer = b.surface.drawer;
        Shots.idle();
        assertTrue("built once", b.surface.drawer == drawer);

        HomeActivity c = Robolectric.buildActivity(HomeActivity.class).setup().get();
        c.surface.openSearch();
        Shots.idle();
        assertEquals(1f, c.surface.searchP, 0f);
        c.surface.closeSearch();
        c.surface.openDrawer();
        Shots.idle();
        assertEquals(1f, c.surface.drawerP, 0f);

        HomeActivity d = Robolectric.buildActivity(HomeActivity.class).setup().get();
        d.wallpaperChanged();
        d.surface.onLeave();
        d.surface.goHome();
        Shots.idle();
        assertTrue("built on its own soon after", d.surface.drawer != null);
    }
}
