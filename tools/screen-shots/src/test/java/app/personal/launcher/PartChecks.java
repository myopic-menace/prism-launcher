package app.personal.launcher;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.net.URLStreamHandlerFactory;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** One check for each thing the 5.7.6 audit put right, run like the others: tools/screen-shots/shots.sh /tmp/out PartChecks */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PartChecks {
    private HomeActivity a;

    @Before
    public void home() throws Exception {
        Shots.appsSeeded = false;
        Shots.seeded = false;
        Shots.seedApps();
        a = Robolectric.buildActivity(HomeActivity.class).setup().get();
        Shots.bars(a);
        Shots.idle();
    }

    /** A layout saved on the usual grid brings that grid back, whatever this phone was set to since. */
    @Test
    public void restoredLayoutHasItsGrid() throws Exception {
        Shots.fillHome(a);
        Shots.idle();
        Prefs p = LauncherApp.I.prefs;
        p.edit().remove("home_cols").remove("home_rows").remove("home_grid").commit();
        org.json.JSONObject saved = new org.json.JSONObject(Backup.build(a).toString());
        assertTrue(saved.getJSONObject("prefs").has("home_json"));
        p.edit().putInt("home_cols", 3).putInt("home_rows", 4).putInt("home_grid", 3).putInt("icon_size", 50).commit();
        try {
            assertNull(Backup.restore(a, saved));
            assertEquals(4, p.homeCols());
            assertEquals(6, p.homeRows());
            assertEquals(4, p.getInt("home_grid", 4));
            assertEquals("the rest still merges", 50, p.iconSizeDp());
        } finally {
            HomeModel.frozen = false;
        }
    }

    /** Article 7001 and the pinned quick note, whose notification has that number too. */
    @Test
    public void articleNumbersLeaveTheQuickNoteAlone() throws Exception {
        Shadows.shadowOf(a.getApplication()).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS);
        NotificationManager nm = (NotificationManager) a.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new android.app.NotificationChannel("t", "t", NotificationManager.IMPORTANCE_LOW));
        nm.notify(NoteBar.ID, new Notification.Builder(a, "t").setSmallIcon(android.R.drawable.ic_menu_edit).setContentTitle("My note").build());
        Feed f = new Feed();
        f.id = 5;
        f.title = "News";
        f.url = "https://example.com/feed";
        Article art = new Article();
        art.id = NoteBar.ID;
        art.feedId = 5;
        art.title = "Headline";
        List<Article> one = new ArrayList<Article>();
        one.add(art);
        Method post = FeedSync.class.getDeclaredMethod("postNotifications", Context.class, Feed.class, List.class);
        post.setAccessible(true);
        post.invoke(null, a, f, one);
        assertEquals("note, article, summary", 3, nm.getActiveNotifications().length);
        FeedSync.clearNotification(a, art);
        assertEquals(1, nm.getActiveNotifications().length);
        assertEquals("My note", nm.getActiveNotifications()[0].getNotification().extras.getString(Notification.EXTRA_TITLE));
    }

    @Test
    public void titlesKeepTheirAngleBrackets() {
        assertEquals("Vec<T> and Option<T>", FeedParser.decode("Vec<T> and Option<T>"));
        assertEquals("Using <dialog> well", FeedParser.decode("Using &lt;dialog> well"));
        assertEquals("a < b", FeedParser.decode("a < b"));
        assertEquals("Really good & new", FeedParser.decode("<em>Really</em> <b class=\"x\">good</b> &amp; <font color='red'>new</font>"));
        assertEquals("One two", FeedParser.decode("<a href=\"https://a.test\">One</a><br/>two <img src='x.png'>"));
        assertEquals("Big", FeedParser.decode("<section class=\"t\">Big"));
    }

    /** The first event offered for what is typed. */
    private static Commands.Command event(String q) {
        java.util.List<Commands.Command> out = new java.util.ArrayList<>();
        Answers.events(q, out);
        return out.isEmpty() ? null : out.get(0);
    }

    /** "gym wed 0:01", typed on a Wednesday, is next week's. */
    @Test
    public void eventsAreNeverInThePast() {
        Calendar now = Calendar.getInstance();
        String day = new java.text.SimpleDateFormat("EEE", Locale.US).format(now.getTime()).toLowerCase(Locale.ROOT);
        Calendar next = (Calendar) now.clone();
        next.add(Calendar.DAY_OF_MONTH, 7);
        Commands.Command c = event("gym " + day + " 12:00 am");
        assertNotNull(c);
        String want = new java.text.SimpleDateFormat("EEE MMM d", Locale.getDefault()).format(next.getTime());
        assertTrue(c.sub, c.sub.startsWith(want));
    }

    @Test
    public void countdownsAndUnits() {
        assertTrue(Commands.daysUntil("days until christmas eve").title.endsWith("Christmas Eve") || Commands.daysUntil("days until christmas eve").title.endsWith("is today"));
        assertTrue(Commands.daysUntil("days until new year's eve").sub.contains("December 31"));
        assertTrue(Commands.daysUntil("days until christmas").sub.contains("December 25"));
        assertTrue(Commands.convert("1 mm in km").title, Commands.convert("1 mm in km").title.endsWith("= 0.000001 km"));
        assertTrue(Commands.convert("1234.5 km in m").title, Commands.convert("1234.5 km in m").title.startsWith("1,234.5 km = 1,234,500"));
        assertEquals(1, Answers.parse("18% tip on $1,200", a).size());
        assertEquals("= 180", Answers.parse("15% of 1,200", a).get(0).title);
    }

    /** "days until dec 25 2027": the year typed is the year counted to. */
    @Test
    public void datesWithAYear() {
        int next = java.time.LocalDate.now().getYear() + 2;
        java.time.LocalDate today = java.time.LocalDate.now(), xmas = java.time.LocalDate.of(next, 12, 25);
        long n = java.time.temporal.ChronoUnit.DAYS.between(today, xmas);
        for (String s : new String[]{"dec 25 " + next, "Dec. 25, " + next, "25 december " + next, "12/25/" + next, "12/25/" + next % 100, next + "-12-25"}) {
            Commands.Command c = Commands.daysUntil("days until " + s);
            assertNotNull(s, c);
            assertEquals(s, n + " days until Dec 25, " + next, c.title);
            assertTrue(c.sub, c.sub.endsWith("December 25, " + next));
        }
        assertEquals(n + " days until Christmas " + next, Commands.daysUntil("how many days until christmas " + next + "?").title);
        n = java.time.temporal.ChronoUnit.DAYS.between(today, java.time.LocalDate.of(next, 1, 1));
        assertEquals(n + " days until New Year’s Day " + next, Commands.daysUntil("days until " + next).title);
        n = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.of(2020, 12, 25), today);
        assertEquals(n + " days since Dec 25, 2020", Commands.daysUntil("days until dec 25 2020").title);
        for (String s : new String[]{"feb 29 2027", "dec 25 20", "dec 25 202", "13/1/2027", "0000"}) assertNull(s, Commands.daysUntil("days until " + s));
        assertTrue(Commands.daysUntil("days until dec 25").title.endsWith("Dec 25"));
        assertEquals("Saturday, December 25, 2027", Answers.dateMath("what day is christmas 2027").title);
        Commands.Command e = event("dentist mar 3 " + next + " 2pm");
        assertEquals("New event: Dentist", e.title);
        assertTrue(e.sub, e.sub.contains("Mar 3, " + next));
        assertTrue(event("dentist 3/3/" + next + " at 2pm").sub.contains("Mar 3, " + next));
    }

    /** "call sam" and Enter rings Sam, not whoever comes first in the alphabet. */
    @Test
    public void theClosestNameIsCalled() {
        List<String[]> l = new ArrayList<String[]>();
        for (String n : new String[]{"Adam Samson", "Bo Sam", "José Sam", "Sam", "Sam Adams", "Samantha", null}) l.add(new String[]{"1", "k", n, "555"});
        StringBuilder s = new StringBuilder();
        for (String[] h : SearchView.closest(l, "sam ")) s.append(h[2]).append(", ");
        assertEquals("Sam, Sam Adams, Bo Sam, José Sam, Adam Samson, Samantha, null, ", s.toString());
        assertEquals("José Sam", SearchView.closest(l, "jose").get(0)[2]);
    }

    /** A removed note is no longer where quick notes go. */
    @Test
    public void quickNotesLeaveARemovedNote() {
        Notes.touched("gone");
        Notes.forget("other");
        assertEquals("gone", LauncherApp.I.prefs.getString("qn_target", null));
        Notes.forget("gone");
        assertNull(LauncherApp.I.prefs.getString("qn_target", null));
    }

    @Test
    public void linesJoinTheList() {
        Notes.set("list", "☐ eggs\n☐ ");
        Notes.add("list", "milk");
        assertEquals("☐ eggs\n☐ milk", Notes.get("list"));
    }

    /** A feed that has no name yet still gets its own after being put in a category. */
    @Test
    public void categoriesDontNameFeeds() {
        FeedDb db = LauncherApp.I.feedDb;
        long id = db.addFeed("https://example.com/unnamed", null, null, null, null);
        db.setCategory(id, "Tech");
        assertEquals("Tech", db.feed(id).category);
        assertNull(db.feed(id).title);
        db.setCategory(id, null);
        assertNull(db.feed(id).category);
    }

    /** A photo taken upright is stored on its side with a note saying so. */
    @Test
    public void photosAreTheRightWayUp() throws Exception {
        Bitmap b = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888);
        new Canvas(b).drawColor(0xFF336699);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.JPEG, 90, o);
        byte[] plain = o.toByteArray();
        assertEquals(200, Customize.picture(plain).getWidth());
        // an Exif block with one entry, Orientation = 6 (turn a quarter to the right)
        int[] exif = {0xFF, 0xE1, 0, 34, 'E', 'x', 'i', 'f', 0, 0, 'M', 'M', 0, 42, 0, 0, 0, 8, 0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, 6, 0, 0, 0, 0, 0, 0};
        byte[] turned = new byte[plain.length + exif.length];
        System.arraycopy(plain, 0, turned, 0, 2);
        for (int i = 0; i < exif.length; i++) turned[2 + i] = (byte) exif[i];
        System.arraycopy(plain, 2, turned, 2 + exif.length, plain.length - 2);
        Bitmap up = Customize.picture(turned);
        assertEquals("100x200", up.getWidth() + "x" + up.getHeight());
        try {
            Customize.picture("not a picture".getBytes());
        } catch (java.io.IOException expected) {
            return;
        }
        assertTrue("should not read", false);
    }

    private static String page = "";

    /** The page had nothing to add: the button stays ready instead of saying the full article is shown. */
    @Test
    public void nothingMoreIsNotTheFullArticle() throws Exception {
        URL.setURLStreamHandlerFactory(new URLStreamHandlerFactory() {
            @Override
            public URLStreamHandler createURLStreamHandler(String protocol) {
                if (!protocol.equals("https")) return null;
                return new URLStreamHandler() {
                    @Override
                    protected URLConnection openConnection(URL u) {
                        return new HttpURLConnection(u) {
                            @Override
                            public void connect() {
                            }

                            @Override
                            public void disconnect() {
                            }

                            @Override
                            public boolean usingProxy() {
                                return false;
                            }

                            @Override
                            public int getResponseCode() {
                                return 200;
                            }

                            @Override
                            public String getContentType() {
                                return "text/html; charset=utf-8";
                            }

                            @Override
                            public InputStream getInputStream() {
                                return new ByteArrayInputStream(page.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                            }
                        };
                    }
                };
            }
        });
        String words = "A few plain words of the article, which go on for a while. ";
        Article art = new Article();
        art.guid = "g";
        art.title = "Read";
        art.link = "https://example.com/read";
        art.content = "<p>" + words.repeat(40) + "</p>";
        art.published = System.currentTimeMillis();
        List<Article> one = new ArrayList<Article>();
        one.add(art);
        FeedDb db = LauncherApp.I.feedDb;
        db.insertArticles(db.addFeed("https://example.com/f", "F", null, null, null), one);
        a.openReader(new long[]{db.articles(FeedDb.ALL, 0, null, null, 5).get(0).id}, 0);
        Shots.idle();
        ReaderView r = (ReaderView) a.topPane();
        android.view.View full = (android.view.View) Checks.get(r, "fullBtn");
        page = "<html><body><article><p>Subscribe to read.</p></article></body></html>";
        full.performClick();
        Shots.idle();
        assertEquals("Load full article", full.getContentDescription());
        assertEquals(false, Checks.get(r, "fullLoaded"));
        page = "<html><body><article><p>" + words.repeat(80) + "</p></article></body></html>";
        full.performClick();
        Shots.idle();
        assertEquals("Full article shown", full.getContentDescription());
        assertEquals(true, Checks.get(r, "fullLoaded"));
    }
}
