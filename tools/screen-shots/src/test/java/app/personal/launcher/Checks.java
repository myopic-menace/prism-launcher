package app.personal.launcher;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Behaviour checks on the real screens, run like the pictures: tools/screen-shots/shots.sh /tmp/out Checks */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Checks {
    private HomeActivity a;

    @Before
    public void home() throws Exception {
        // each test has a fresh app, so what an earlier one seeded is gone
        Shots.appsSeeded = false;
        Shots.seeded = false;
        Shots.seedApps();
        a = Robolectric.buildActivity(HomeActivity.class).setup().get();
        Shots.bars(a);
        Shots.idle();
    }

    // ---------------------------------------------------------------- feeds

    private static FeedParser.Result feed(String xml) throws Exception {
        return FeedFetcher.parseBytes(xml.getBytes("UTF-8"), "https://example.com/feed");
    }

    @Test
    public void htmlNamesInFeeds() throws Exception {
        FeedParser.Result r = feed("<?xml version=\"1.0\"?><rss version=\"2.0\"><channel><title>Caf&eacute;</title>"
                + "<item><title>One&nbsp;two &hellip;</title><link>https://example.com/1</link><guid>1</guid></item></channel></rss>");
        assertEquals("Café", r.title);
        assertEquals(1, r.items.size());
        assertTrue(r.items.get(0).title, r.items.get(0).title.endsWith("…"));
        // names a feed declares for itself still work, and an unknown one is still an error
        r = feed("<?xml version=\"1.0\"?><!DOCTYPE rss [<!ENTITY co \"Example Co\">]><rss version=\"2.0\"><channel><title>&co;</title></channel></rss>");
        assertEquals("Example Co", r.title);
        try {
            feed("<?xml version=\"1.0\"?><rss version=\"2.0\"><channel><title>&nosuchname;</title></channel></rss>");
        } catch (Exception expected) {
            return;
        }
        assertTrue("an unknown name should fail", false);
    }

    @Test
    public void jsonFeedTextKeepsParagraphs() {
        assertEquals("<p>One</p><p>Two<br>lines &lt;b&gt;</p>", FeedParser.paragraphs("One\n\nTwo\nlines <b>\n"));
    }

    @Test
    public void pageNamesItsOwnEncoding() throws Exception {
        FeedFetcher.Response r = new FeedFetcher.Response();
        r.contentType = "text/html";
        r.body = "<html><head><meta charset=\"windows-1252\"><title>Café</title>".getBytes("windows-1252");
        assertTrue(FeedFetcher.text(r).contains("Café"));
        r.contentType = "text/html; charset=utf-8";
        r.body = "<title>Café</title>".getBytes("UTF-8");
        assertTrue(FeedFetcher.text(r).contains("Café"));
    }

    /** A picture's caption, or a podcast's own fields, don't stand in for the article's. */
    @Test
    public void captionsAreNotTitles() throws Exception {
        String ns = " xmlns:media=\"http://search.yahoo.com/mrss/\" xmlns:itunes=\"http://www.itunes.com/dtds/podcast-1.0.dtd\"";
        FeedParser.Result r = feed("<?xml version=\"1.0\"?><rss version=\"2.0\"" + ns + "><channel><title>T</title>"
                + "<item><title>The story</title><description>What happened</description><guid>1</guid>"
                + "<media:title>photo.jpg</media:title><media:description>A photo</media:description><itunes:title>Ep</itunes:title><itunes:summary>Ep notes</itunes:summary></item>"
                + "<item><itunes:title>Episode 2</itunes:title><itunes:summary>Only here</itunes:summary><guid>2</guid></item></channel></rss>");
        assertEquals("The story", r.items.get(0).title);
        assertEquals("What happened", r.items.get(0).summary);
        assertEquals("Episode 2", r.items.get(1).title);
        assertEquals("Only here", r.items.get(1).summary);
    }

    /** The links you saved are not a subscription: nothing takes the whole list away. */
    @Test
    public void savedLinksStay() {
        FeedDb db = LauncherApp.I.feedDb;
        long id = db.saveLink("https://example.com/page", "A page");
        Article art = db.article(id);
        assertTrue(art.savedLink);
        db.deleteFeed(art.feedId);
        assertNotNull(db.article(id));
    }

    @Test
    public void deletedCategoryCanComeBack() throws Exception {
        Shots.seedFeed();
        FeedManagerView.deleteCategory("Tech");
        Shots.idle();
        assertTrue(LauncherApp.I.feedDb.categories().isEmpty());
        undo();
        assertEquals(1, LauncherApp.I.feedDb.categories().size());
        for (Feed f : LauncherApp.I.feedDb.feeds()) assertEquals("Tech", f.category);
    }

    @Test
    public void readerKeepsItsPlace() throws Exception {
        FeedDb db = LauncherApp.I.feedDb;
        Article art = new Article();
        art.guid = "long";
        art.title = "A long read";
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 40; i++) text.append("<p>").append("Paragraph " + i + " has a few plain words in it, enough for some lines. ".repeat(3)).append("</p>");
        art.content = text.toString();
        art.published = System.currentTimeMillis();
        List<Article> one = new ArrayList<Article>();
        one.add(art);
        db.insertArticles(db.addFeed("https://example.com/long", "Long", null, null, null), one);
        LauncherApp.I.prefs.setReaderTextSize(18);
        a.openReader(new long[]{db.articles(FeedDb.ALL, 0, null, null, 5).get(0).id}, 0);
        Shots.idle();
        ReaderView r = (ReaderView) a.topPane();
        ViewGroup scroll = (ViewGroup) get(r, "scroll"), body = (ViewGroup) get(r, "body");
        View p = body.getChildAt(12);
        scroll.scrollTo(0, p.getTop() + p.getHeight() / 2);
        int before = top(body, scroll.getScrollY());
        LauncherApp.I.prefs.setReaderTextSize(24);
        Shots.call(r, "render");
        Shots.idle();
        assertEquals(12, before);
        assertEquals(before, top(body, scroll.getScrollY()));
        float part = (scroll.getScrollY() - at12(body).getTop()) / (float) at12(body).getHeight();
        assertEquals(0.5f, part, 0.02f);
    }

    private static View at12(ViewGroup body) {
        return body.getChildAt(12);
    }

    private static int top(ViewGroup body, int y) {
        for (int i = 0; i < body.getChildCount(); i++) if (body.getChildAt(i).getBottom() > y) return i;
        return -1;
    }

    // ---------------------------------------------------------------- search and settings

    @Test
    public void settingsAreFoundByWord() {
        for (SettingsIndex.Entry e : SettingsIndex.match("cal")) assertFalse("cal finds " + e.title, e.title.equals("Languages"));
        assertEquals("Bluetooth", SettingsIndex.match("blue").get(0).title);
        assertEquals("Icon size", SettingsIndex.match("icon size").get(0).title);
    }

    /** Every Prism setting that search lists opens the page it is on. */
    @Test
    public void searchedSettingsExist() throws Exception {
        Field f = SettingsIndex.class.getDeclaredField("ALL");
        f.setAccessible(true);
        List<String> special = java.util.Arrays.asList("Launcher settings", "Icon style", "Hidden apps", "RSS feeds", "Colours & Gradient");
        for (Object o : (List<?>) f.get(null)) {
            SettingsIndex.Entry e = (SettingsIndex.Entry) o;
            if (!e.own) continue;
            if (!special.contains(e.title)) {
                assertNotNull(e.title, SettingsView.pageOf(a, e.title));
                assertNotNull(e.title + " is missing in SettingsIndex.ON", SettingsIndex.page(e.title));
            }
            if (SettingsIndex.page(e.title) != null) assertEquals(e.title, SettingsView.pageOf(a, e.title), SettingsIndex.page(e.title));
        }
    }

    // ---------------------------------------------------------------- undo

    private void undo() throws Exception {
        TextView action = (TextView) get(a.hud, "action");
        assertEquals("Undo", action.getText().toString());
        assertEquals(View.VISIBLE, action.getVisibility());
        action.performClick();
        Shots.idle();
    }

    @Test
    public void removedFolderAndResetComeBack() throws Exception {
        Shots.fillHome(a);
        Shots.idle();
        String before = a.surface.model.snapshot();
        a.surface.resetHome();
        assertFalse(before.equals(a.surface.model.snapshot()));
        undo();
        assertEquals(sorted(before), sorted(a.surface.model.snapshot()));

        HomeItem folder = Shots.first(a, HomeItem.FOLDER);
        a.surface.onItemLongPress(a.surface.viewOf(folder), folder);
        assertTrue(press(a.surface, "Remove Folder"));
        Shots.idle();
        assertNull(Shots.first(a, HomeItem.FOLDER));
        undo();
        assertEquals(sorted(before), sorted(a.surface.model.snapshot()));
    }

    private static List<String> sorted(String json) throws Exception {
        List<String> out = new ArrayList<String>();
        org.json.JSONArray j = new org.json.JSONArray(json);
        for (int i = 0; i < j.length(); i++) out.add(j.get(i).toString());
        java.util.Collections.sort(out);
        return out;
    }

    @Test
    public void stackCardComesBackWithItsNote() throws Exception {
        Shots.fillHome(a);
        Notes.set("shop", "Bread");
        HomeItem st = Shots.first(a, HomeItem.STACK);
        StackEditor ed = new StackEditor(a, a.surface, st);
        a.pushPane(ed);
        Shots.idle();
        Method remove = StackEditor.class.getDeclaredMethod("remove", HomeItem.class);
        remove.setAccessible(true);
        remove.invoke(ed, st.kids.get(1));
        assertEquals(1, st.kids.size());
        assertEquals("Bread", Notes.get("shop"));
        undo();
        assertEquals(2, st.kids.size());
        assertEquals("Bread", Notes.get("shop"));
        remove.invoke(ed, st.kids.get(1));
        a.hud.commit();
        assertEquals("", Notes.get("shop"));
    }

    // ---------------------------------------------------------------- sheets

    /** One sheet opening as another closes keeps the screen behind them blurred, and only until the last is gone. */
    @Test
    public void blurLastsAsLongAsTheSheets() throws Exception {
        final Sheet second = new Sheet(a, "Second");
        second.row(0, "Row", null, false, null);
        Sheet first = new Sheet(a, "First");
        first.row(0, "Next", null, false, new Runnable() {
            @Override
            public void run() {
                second.show();
            }
        });
        first.show();
        Shots.idle();
        assertEquals(1, blurs());
        assertTrue(press(first, "Next"));
        Shots.idle();
        assertTrue(second.isAttachedToWindow());
        assertFalse(first.isAttachedToWindow());
        assertEquals(1, blurs());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS, a.surface.getImportantForAccessibility());
        second.dismiss();
        Shots.idle();
        assertEquals(0, blurs());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO, a.surface.getImportantForAccessibility());
    }

    /** Presses the row that carries this text. */
    private static boolean press(View root, String text) {
        List<TextView> all = new ArrayList<TextView>();
        Shots.all(root, TextView.class, all);
        for (TextView t : all) {
            if (!text.contentEquals(t.getText())) continue;
            View v = t;
            while (v != root && !v.hasOnClickListeners()) v = (View) v.getParent();
            return v.performClick();
        }
        return false;
    }

    private static int blurs() throws Exception {
        Field f = Sheet.class.getDeclaredField("blurs");
        f.setAccessible(true);
        int n = 0;
        for (Object v : ((Map<?, ?>) f.get(null)).values()) n += (Integer) v;
        return n;
    }

    // ---------------------------------------------------------------- touch

    @Test
    public void swipingUpOnTheClockOpensTheDrawer() throws Exception {
        Shots.fillHome(a);
        Shots.idle();
        HomeItem clock = null;
        for (HomeItem i : a.surface.model.items) if (PrismCards.CLOCK.equals(i.provider)) clock = i;
        View v = a.surface.viewOf(clock);
        int[] at = new int[2];
        v.getLocationInWindow(at);
        float x = at[0] + v.getWidth() / 2f, y = at[1] + v.getHeight() * 0.8f;
        View d = a.getWindow().getDecorView();
        long t = android.os.SystemClock.uptimeMillis();
        d.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0));
        for (int i = 1; i <= 12; i++) {
            d.dispatchTouchEvent(MotionEvent.obtain(t, t + i * 8, MotionEvent.ACTION_MOVE, x, y - i * 40, 0));
        }
        d.dispatchTouchEvent(MotionEvent.obtain(t, t + 100, MotionEvent.ACTION_UP, x, y - 485, 0));
        Shots.idle();
        assertTrue(a.surface.overlayOpen());
    }

    // ---------------------------------------------------------------- backup

    @Test
    public void backupSurvivesALostPicture() throws Exception {
        Customize.exportJson(a); // loads what is stored
        Field f = Customize.class.getDeclaredField("icons");
        f.setAccessible(true);
        ((org.json.JSONObject) f.get(null)).put("shot.gone|0", "file:not-there.png");
        assertEquals(0, Customize.exportJson(a).getJSONObject("icons").length());
    }

    static Object get(Object o, String name) throws Exception {
        for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException next) {
            }
        }
        throw new NoSuchFieldException(name);
    }
}
