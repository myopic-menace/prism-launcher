package app.personal.launcher;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.widget.ListView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** What a normal week of use turned up (5.7.9), run like the others: tools/screen-shots/shots.sh /tmp/out WeekChecks */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class WeekChecks {
    private HomeActivity a;

    @Before
    public void home() throws Exception {
        Shots.appsSeeded = false;
        Shots.seeded = false;
        Shots.seedApps();
        a = Robolectric.buildActivity(HomeActivity.class).setup().get();
        Shots.bars(a);
        Shots.idle();
        while (started() != null) { } // whatever opening Home started
    }

    private Intent started() {
        return Shadows.shadowOf(a.getApplication()).getNextStartedActivity();
    }

    private static Object get(Object o, String f) throws Exception {
        Field fd = o.getClass().getDeclaredField(f);
        fd.setAccessible(true);
        return fd.get(o);
    }

    private void enter(String typed) throws Exception {
        SearchView s = new SearchView(a, a.surface);
        Method run = SearchView.class.getDeclaredMethod("run", String.class);
        run.setAccessible(true);
        run.invoke(s, typed);
        ((Runnable) get(s, "topHit")).run();
        Shots.idle();
    }

    /** "remind me to call mom <three days from now> at 6pm" can't be an alarm, which would ring today or tomorrow. */
    @Test
    public void aReminderKeepsItsDay() {
        Calendar day = Calendar.getInstance();
        day.add(Calendar.DAY_OF_MONTH, 3);
        String on = new SimpleDateFormat("EEEE", Locale.US).format(day.getTime()).toLowerCase(Locale.ROOT);
        List<Commands.Command> got = Answers.parse("remind me to call mom " + on + " at 6pm", a);
        assertEquals(1, got.size());
        assertEquals("New event: Call mom", got.get(0).title);
        got.get(0).run.run();
        Intent i = started();
        assertEquals(Intent.ACTION_INSERT, i.getAction());
        Calendar begin = Calendar.getInstance();
        begin.setTimeInMillis(i.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, 0));
        assertTrue(Moments.sameDay(begin, day));
        assertEquals(18, begin.get(Calendar.HOUR_OF_DAY));
        got = Commands.parse("alarm for 7am " + on);
        assertEquals(1, got.size());
        assertEquals("New event: Alarm", got.get(0).title);
    }

    /** A time that passed half an hour ago next rings tomorrow. */
    @Test
    public void anAlarmTomorrowRingsTomorrow() {
        Calendar ago = Calendar.getInstance();
        ago.add(Calendar.MINUTE, -30);
        String t = new SimpleDateFormat("h:mm a", Locale.US).format(ago.getTime()).toLowerCase(Locale.ROOT);
        boolean midnight = !Moments.sameDay(ago, Calendar.getInstance());
        if (midnight) return;
        for (String q : new String[]{"wake me at " + t + " tomorrow", "alarm tomorrow at " + t, "remind me tomorrow at " + t + " to stretch"}) {
            List<Commands.Command> got = Commands.parse(q);
            assertEquals(q, 1, got.size());
            assertTrue(got.get(0).title, got.get(0).title.contains("tomorrow"));
            got.get(0).run.run();
            Intent i = started();
            assertEquals(AlarmClock.ACTION_SET_ALARM, i.getAction());
            assertEquals(ago.get(Calendar.HOUR_OF_DAY), i.getIntExtra(AlarmClock.EXTRA_HOUR, -1));
            assertEquals(ago.get(Calendar.MINUTE), i.getIntExtra(AlarmClock.EXTRA_MINUTES, -1));
        }
    }

    @Test
    public void timersInWords() {
        assertEquals("Start a 1 hour timer", Commands.parse("timer for an hour").get(0).title);
        assertEquals("Start a 30 minute timer", Commands.parse("set a half hour timer").get(0).title);
        assertEquals("Start a 10 minute timer", Commands.parse("set a 10 minute timer").get(0).title);
        assertEquals("Start an 8 minute timer", Commands.parse("8 min timer").get(0).title);
        assertEquals("the usual lengths", 4, Commands.parse("set a timer").size());
        assertEquals("Remind me in 30 minutes: Check the oven", Commands.parse("remind me to check the oven in half an hour").get(0).title);
    }

    @Test
    public void enterOpensTheSettingYouNamed() throws Exception {
        enter("bluetooth");
        assertEquals("android.settings.BLUETOOTH_SETTINGS", started().getAction());
        enter("zzqx");
        assertEquals("anything else still goes to the web", Intent.ACTION_VIEW, started().getAction());
    }

    /** Mom has a landline first and a mobile after it. */
    public static class People extends ContentProvider {
        @Override
        public boolean onCreate() {
            return true;
        }

        @Override
        public Cursor query(Uri u, String[] cols, String sel, String[] args, String sort) {
            MatrixCursor c = new MatrixCursor(cols);
            if (!"mom".equals(u.getLastPathSegment())) return c;
            c.addRow(new Object[]{"1", "k", "Mom", "555 0001", 1, 1, 1});
            c.addRow(new Object[]{"1", "k", "Mom", "555 0002", 2, 0, 0});
            c.addRow(new Object[]{"1", "k", "Mom", "555 0003", 3, 0, 0});
            return c;
        }

        @Override
        public String getType(Uri u) {
            return null;
        }

        @Override
        public Uri insert(Uri u, ContentValues v) {
            return null;
        }

        @Override
        public int delete(Uri u, String s, String[] x) {
            return 0;
        }

        @Override
        public int update(Uri u, ContentValues v, String s, String[] x) {
            return 0;
        }
    }

    @Test
    public void callsTheDefaultAndTextsTheMobile() throws Exception {
        Shadows.shadowOf(a.getApplication()).grantPermissions(android.Manifest.permission.READ_CONTACTS);
        Robolectric.buildContentProvider(People.class).create("com.android.contacts");
        enter("call mom");
        assertEquals("tel:555%200001", started().getData().toString());
        enter("text mom on my way");
        Intent i = started();
        assertEquals("smsto:555%200002", i.getData().toString());
        assertEquals("on my way", i.getStringExtra("sms_body"));
    }

    // ------------------------------------------------------------------ the feed

    private static void arrive(long feed, int from, int n, long newest) {
        List<Article> l = new ArrayList<Article>();
        for (int i = 0; i < n; i++) {
            Article x = new Article();
            x.guid = "w" + (from + i);
            x.link = "https://example.com/w" + (from + i);
            x.title = "Article " + (from + i);
            x.published = newest - i * 60000L;
            l.add(x);
        }
        LauncherApp.I.feedDb.insertArticles(feed, l);
        LauncherApp.I.feedDb.changed();
    }

    private static String topTitle(FeedPageView p) throws Exception {
        ListView list = (ListView) get(p, "list");
        return ((List<Article>) get(p, "items")).get(list.getFirstVisiblePosition()).title;
    }

    @Test
    public void newArticlesDontMoveTheOneYoureReading() throws Exception {
        LauncherApp.I.prefs.putBool("feed_scroll_read", true);
        long feed = LauncherApp.I.feedDb.addFeed("https://example.com/w", "W", null, null, null);
        long now = System.currentTimeMillis();
        arrive(feed, 0, 40, now - 3600000L);
        a.surface.showFeed();
        Shots.idle();
        ListView list = (ListView) get(a.surface.feedPage, "list");
        list.setSelectionFromTop(12, -20);
        Shots.idle();
        assertEquals("Article 12", topTitle(a.surface.feedPage));
        int top = list.getChildAt(0).getTop();
        arrive(feed, 100, 5, now);
        Shots.idle();
        assertEquals("Article 12", topTitle(a.surface.feedPage));
        assertEquals(top, list.getChildAt(0).getTop());
        for (Article x : LauncherApp.I.feedDb.articles(FeedDb.ALL, 0, null, null, 300)) {
            if (x.title.startsWith("Article 10") && x.title.length() == 11) assertFalse(x.title + " was never on screen", x.read);
        }
        // at the very top, new ones show
        list.setSelection(0);
        Shots.idle();
        arrive(feed, 200, 1, now + 1000);
        Shots.idle();
        assertEquals("Article 200", topTitle(a.surface.feedPage));
    }

    @Test
    public void agesAreWrittenAgainWhenYouComeBack() throws Exception {
        Shots.seedFeed();
        Shots.fillHome(a);
        Shots.idle();
        StackView st = (StackView) a.surface.viewOf(Shots.first(a, HomeItem.STACK));
        PrismCards.FeedCard card = (PrismCards.FeedCard) ((List<?>) get(st, "pages")).get(0);
        int before = (Integer) get(card, "gen");
        card.onVisibilityAggregated(true);
        assertEquals("a moment ago is recent enough", before, ((Integer) get(card, "gen")).intValue());
        Shots.set(card, "loadedAt", -120000L);
        card.onVisibilityAggregated(false);
        assertEquals(before, ((Integer) get(card, "gen")).intValue());
        card.onVisibilityAggregated(true);
        assertEquals(before + 1, ((Integer) get(card, "gen")).intValue());
    }

    @Test
    public void theStackDoesntTurnBackToArticlesYouSaw() throws Exception {
        Shots.seedFeed();
        Shots.fillHome(a);
        Shots.idle();
        StackView st = (StackView) a.surface.viewOf(Shots.first(a, HomeItem.STACK));
        long feed = LauncherApp.I.feedDb.feeds().get(0).id, now = System.currentTimeMillis();
        st.showPage(0, false);
        Shots.idle();
        arrive(feed, 300, 2, now);
        a.surface.onReturn(); // the new ones are in front of you
        Shots.idle();
        st.showPage(1, false);
        Shots.idle();
        a.surface.onReturn();
        Shots.idle();
        assertEquals("stays where you left it", 1, st.current());
        arrive(feed, 400, 2, now + 1000);
        a.surface.onReturn();
        Shots.idle();
        assertEquals("turns for ones that came since", 0, st.current());
    }

    @Test
    public void noConnectionIsTriedAgain() throws Exception {
        Shots.seedFeed();
        Field last = FeedPageView.class.getDeclaredField("lastAuto");
        last.setAccessible(true);
        last.set(null, 0L);
        a.surface.showFeed();
        for (int i = 0; i < 20 && (last.getLong(null) != 0 || i == 0); i++) Shots.idle();
        assertTrue(FeedSync.reachedNothing());
        assertEquals("the next visit checks again", 0L, last.getLong(null));
        assertNotNull(a.surface.feedPage);
    }
}
