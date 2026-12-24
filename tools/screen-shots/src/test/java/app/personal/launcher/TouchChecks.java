package app.personal.launcher;

import android.content.Context;
import android.content.res.Configuration;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowLooper;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/** Quick, clumsy and random touches, and the phone changing under Prism: tools/screen-shots/shots.sh /tmp/out TouchChecks */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class TouchChecks {
    private ActivityController<HomeActivity> ctl;
    private HomeActivity a;

    @Before
    public void home() throws Exception {
        Shots.size();
        Shots.appsSeeded = false;
        Shots.seeded = false;
        Shots.seedApps();
        // movement takes the time it takes on a phone, so a touch can land in the middle of it
        ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
        ShadowChoreographer.setPaused(true);
        ctl = Robolectric.buildActivity(HomeActivity.class).setup();
        a = ctl.get();
        Shots.bars(a);
        Shots.idle();
    }

    private static void ms(int n) {
        for (; n > 0; n -= 16) {
            try {
                ShadowLooper.idleMainLooper(Math.min(n, 16), java.util.concurrent.TimeUnit.MILLISECONDS);
            } catch (NullPointerException x) {
                if (!missing(x)) throw x;
            }
        }
    }

    /** Android's text magnifier, and a screen built anew, need a real window; there is none here. */
    private static boolean missing(NullPointerException x) {
        StackTraceElement[] at = x.getStackTrace();
        for (int i = 0; i < Math.min(3, at.length); i++) {
            String k = at[i].getClassName();
            if (k.startsWith("android.widget.Magnifier") || k.endsWith("controller.ActivityController")) return true;
        }
        return false;
    }

    /** One event with a finger at each x, y pair. */
    private void touch(int action, float... at) {
        int n = at.length / 2;
        MotionEvent.PointerProperties[] p = new MotionEvent.PointerProperties[n];
        MotionEvent.PointerCoords[] c = new MotionEvent.PointerCoords[n];
        for (int i = 0; i < n; i++) {
            p[i] = new MotionEvent.PointerProperties();
            p[i].id = i + gone;
            p[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            c[i] = new MotionEvent.PointerCoords();
            c[i].x = at[2 * i];
            c[i].y = at[2 * i + 1];
            c[i].pressure = c[i].size = 1;
        }
        long now = SystemClock.uptimeMillis();
        if (action == MotionEvent.ACTION_DOWN) down = now;
        MotionEvent e = MotionEvent.obtain(down, now, action, n, p, c, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
        try {
            a.getWindow().getDecorView().dispatchTouchEvent(e);
        } catch (NullPointerException x) {
            if (!missing(x)) throw x;
        }
        e.recycle();
        if (action == MotionEvent.ACTION_POINTER_UP) gone = 1; // the finger left keeps its number
        else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) gone = 0;
    }

    private long down;
    private int gone;

    private void tap(float x, float y) {
        touch(MotionEvent.ACTION_DOWN, x, y);
        ms(30);
        touch(MotionEvent.ACTION_UP, x, y);
        ms(10);
    }

    private static float[] middle(View v) {
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        return new float[]{at[0] + v.getWidth() / 2f, at[1] + v.getHeight() / 2f};
    }

    @Test
    public void aRowTappedTwiceRunsOnce() {
        final int[] ran = {0};
        Sheet s = new Sheet(a, "Test").row(0, "One", null, false, new Runnable() {
            @Override
            public void run() {
                ran[0]++;
            }
        });
        s.show();
        Shots.idle();
        float[] m = middle(s.body.getChildAt(0));
        tap(m[0], m[1]);
        ms(60);
        tap(m[0], m[1]);
        Shots.idle();
        assertEquals(1, ran[0]);
    }

    @Test
    public void anArticleTappedTwiceOpensOnce() throws Exception {
        Shots.seedFeed();
        a.surface.showFeed();
        Shots.idle();
        for (int i = 0; i < 2; i++) {
            tap(Util.dp(a, 60), Util.dp(a, 420));
            ms(130);
        }
        Shots.idle();
        assertTrue(a.topPane() instanceof ReaderView);
        a.popPane(a.topPane());
        Shots.idle();
        assertEquals(null, a.topPane());
    }

    @Test
    public void aSecondFingerDoesNotMoveThePage() {
        Shots.fillHome(a);
        a.surface.pager.jumpTo(1);
        Shots.idle();
        float y = Util.dp(a, 700), x = Util.dp(a, 380);
        touch(MotionEvent.ACTION_DOWN, x, y);
        for (int i = 0; i < 6; i++) touch(MotionEvent.ACTION_MOVE, x -= 20, y);
        for (int i = 0; i < 6; i++) touch(MotionEvent.ACTION_MOVE, x += 60, y);
        float at = a.surface.pager.position();
        touch(MotionEvent.ACTION_POINTER_DOWN | 1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT, x, y, 100, y);
        touch(MotionEvent.ACTION_POINTER_UP, x, y, 100, y);
        touch(MotionEvent.ACTION_MOVE, 100, y);
        assertEquals(at, a.surface.pager.position(), 0.001f);
        assertTrue("it moved at all: " + at, at < 0.99f);
        touch(MotionEvent.ACTION_UP, 100, y);
    }

    @Test
    public void aPageThatGoesTakesThePagerBack() {
        PagerView p = new PagerView(a);
        List<View> pages = new ArrayList<View>();
        for (int i = 0; i < 4; i++) pages.add(new View(a));
        p.setPages(pages);
        p.jumpTo(2);
        p.snapTo(3, 0);
        ms(40);
        p.setPages(new ArrayList<View>(pages.subList(0, 3)));
        Shots.idle();
        assertEquals(2, p.targetPage());
        assertEquals(2f, p.position(), 0.001f);
    }

    @Test
    public void theTimerOutlastsAClockChange() {
        Context c = RuntimeEnvironment.getApplication();
        PrismTimer.start(c, 600000, "");
        // as if the phone's clock had been moved an hour on, which sets the alarm off
        LauncherApp.I.prefs.raw().edit().putLong("timer_end", System.currentTimeMillis() - 3000000).commit();
        PrismTimer.ring(c);
        assertEquals(PrismTimer.RUNNING, PrismTimer.state());
        assertEquals(600000, PrismTimer.left(), 5000);
        PrismTimer.stop(c);
    }

    private static EditText field(View v) {
        List<EditText> l = new ArrayList<EditText>();
        Shots.all(v, EditText.class, l);
        return l.get(1); // the first is the note's name
    }

    @Test
    public void aLineAddedWhileTheNoteIsOpenStays() {
        Notes.set(Notes.MAIN, "Milk");
        PrismCards.edit(a, Notes.MAIN);
        Shots.idle();
        EditText f = field(a.topPane());
        f.append("Eggs");
        Notes.add(Notes.MAIN, "Bread");
        assertEquals("Milk\nEggs\nBread", f.getText().toString());
        f.append("!");
        assertEquals("Milk\nEggs\nBread!", Notes.get(Notes.MAIN));
    }

    @Test
    public void undoOfATaskKeepsWhatWasWrittenSince() {
        assertEquals("A\n☐ B", NoteText.undone("A\n☐ B", "A", "A"));
        assertEquals("☐ B\nA\nC", NoteText.undone("A\n☐ B", "A", "A\nC"));
        assertEquals("☐ B", NoteText.undone("A\n☐ B", "A", ""));
    }

    @Test
    public void darkModeKeepsWhatIsOpenAndTextSizeBuildsAnew() {
        a.openSettings();
        Shots.idle();
        Pane open = a.topPane();
        assertNotNull(open);
        Configuration c = new Configuration(a.getResources().getConfiguration());
        c.uiMode = c.uiMode & ~Configuration.UI_MODE_NIGHT_MASK | Configuration.UI_MODE_NIGHT_NO;
        ctl.configurationChange(c);
        Shots.idle();
        assertSame(a, ctl.get());
        assertSame(open, a.topPane());
        assertFalse(a.isDestroyed());
        c = new Configuration(c);
        c.fontScale = 1.3f;
        try {
            ctl.configurationChange(c);
            Shots.idle();
        } catch (NullPointerException x) {
            if (!missing(x)) throw x;
        }
        assertTrue("Home was built again", HomeActivity.I != null && HomeActivity.I != a);
    }

    @Test
    public void homeIsLetGoOf() throws Exception {
        List<WeakReference<HomeActivity>> old = new ArrayList<WeakReference<HomeActivity>>();
        for (int i = 0; i < 3; i++) {
            Shots.fillHome(a);
            a.surface.addPrismWidget(PrismCards.TIMER);
            a.surface.addPrismWidget(PrismCards.MUSIC);
            a.openSettings();
            Shots.idle();
            a.surface.openDrawer();
            Shots.idle();
            old.add(new WeakReference<HomeActivity>(a));
            ctl.pause().stop().destroy();
            a = null;
            ctl = Robolectric.buildActivity(HomeActivity.class).setup();
            a = ctl.get();
            Shots.idle();
        }
        for (int i = 0; i < 20 && left(old) > 1; i++) {
            System.gc();
            Shots.idle();
        }
        assertTrue("still held: " + left(old), left(old) <= 1);
    }

    private static int left(List<WeakReference<HomeActivity>> l) {
        int n = 0;
        for (WeakReference<HomeActivity> w : l) if (w.get() != null) n++;
        return n;
    }

    /** Random taps, long presses, swipes, second fingers and Back: nothing may break, and Home must still add up. */
    @Test
    public void anythingGoes() throws Exception {
        Shots.seedFeed();
        Shots.fillHome(a);
        Shots.idle();
        String seeds = System.getProperty("touch.seeds", System.getenv("SEEDS") == null ? "1,2" : System.getenv("SEEDS"));
        for (String s : seeds.split(",")) {
            Random r = new Random(Long.parseLong(s));
            StringBuilder did = new StringBuilder();
            try {
                for (int i = 0; i < 260; i++) {
                    if (i % 25 == 24) visit(r.nextInt(10), did);
                    step(r, did);
                    a = HomeActivity.I != null ? HomeActivity.I : a;
                    if (i % 13 == 0) {
                        ms(1500);
                        check();
                    }
                }
            } catch (Throwable t) {
                String d = did.toString();
                throw new AssertionError("seed " + s + ": " + t + "\n" + d.substring(Math.max(0, d.length() - 900)), t);
            }
        }
    }

    /** Taps alone seldom find the deeper screens. */
    private void visit(int k, StringBuilder did) {
        did.append("visit ").append(k).append("; ");
        String[] pages = {"Icons", "App drawer", "Home screen", "Search"};
        if (k < 4) a.openSettingsAt(pages[k]);
        else if (k == 4) a.openFeedManager();
        else if (k == 5) a.openWidgetPicker();
        else if (k == 6) PrismCards.edit(a, Notes.MAIN);
        else if (k == 7) a.surface.showFeed();
        else if (k == 8) a.surface.openSearchWith("ca");
        else a.surface.openDrawer();
        ms(700);
    }

    private void step(Random r, StringBuilder did) {
        float w = a.surface.getWidth(), h = a.surface.getHeight();
        float x = r.nextFloat() * w, y = r.nextFloat() * h;
        int k = r.nextInt(14);
        String on = a.topPane() == null ? "home" : a.topPane().getClass().getSimpleName();
        did.append(on).append(' ').append(k).append('@').append((int) x).append(',').append((int) y).append("; ");
        if (k < 5) {
            tap(x, y);
        } else if (k == 5) {
            tap(x, y);
            tap(x, y);
        } else if (k < 8) { // hold, sometimes then drag and let go
            touch(MotionEvent.ACTION_DOWN, x, y);
            ms(600);
            if (r.nextBoolean()) for (int i = 0; i < 12; i++) {
                x = Util.clamp(x + (r.nextFloat() - 0.5f) * 300, 0, w);
                y = Util.clamp(y + (r.nextFloat() - 0.5f) * 300, 0, h);
                touch(MotionEvent.ACTION_MOVE, x, y);
                ms(60);
            }
            touch(r.nextInt(6) == 0 ? MotionEvent.ACTION_CANCEL : MotionEvent.ACTION_UP, x, y);
        } else if (k < 12) { // a swipe, some with a second finger
            float dx = (r.nextFloat() - 0.5f) * 120, dy = (r.nextFloat() - 0.5f) * 240;
            if (r.nextBoolean()) dx /= 8;
            else dy /= 8;
            touch(MotionEvent.ACTION_DOWN, x, y);
            boolean two = r.nextInt(3) == 0;
            for (int i = 0; i < 8; i++) {
                ms(12);
                touch(MotionEvent.ACTION_MOVE, x += dx, y += dy);
            }
            if (two) {
                touch(MotionEvent.ACTION_POINTER_DOWN | 1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT, x, y, w - x, h - y);
                touch(MotionEvent.ACTION_MOVE, x, y, w - x, h - y);
                touch(MotionEvent.ACTION_POINTER_UP, x, y, w - x, h - y);
                x = w - x;
                y = h - y;
                touch(MotionEvent.ACTION_MOVE, x, y);
            }
            touch(MotionEvent.ACTION_UP, x, y);
        } else {
            try {
                Shots.call(a, "handleBack");
            } catch (java.lang.reflect.InvocationTargetException e) {
                throw new RuntimeException(e.getCause());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
        ms(r.nextInt(3) == 0 ? 700 : 40);
        if (System.getenv("TRACE") != null) System.out.println("SHOT step " + did.substring(Math.max(0, did.lastIndexOf("; ", did.length() - 3))) + " pager " + a.surface.pager.position() + (a.surface.pager.isAnimating() ? " moving" : "") + " drawer " + a.surface.drawerP + " search " + a.surface.searchP);
    }

    private void check() {
        HomeSurface s = a.surface;
        PagerView p = s.pager;
        assertFalse("the pager came to rest", p.isAnimating());
        assertEquals("on a whole page", Math.round(p.position()), p.position(), 0.01f);
        assertTrue("on a page there is: " + p.position() + " of " + p.count(), p.position() >= 0 && p.position() <= p.count() - 1);
        // no two things in one place, and nothing outside the grid
        java.util.Set<String> used = new java.util.HashSet<String>();
        for (HomeItem i : s.model.items) {
            for (int cx = i.cx; cx < i.cx + Math.max(1, i.sx); cx++) for (int cy = i.cy; cy < i.cy + Math.max(1, i.sy); cy++) {
                assertTrue("inside: " + cx + "," + cy, cx >= 0 && cx < HomeModel.cols() && cy >= 0 && cy < HomeModel.rows());
                assertTrue("twice at " + i.page + ":" + cx + "," + cy, used.add(i.page + ":" + cx + "," + cy));
            }
            View v = s.viewOf(i);
            assertNotNull("everything on Home is drawn", v);
            if (!s.drag.isBusy() && a.topPane() == null) {
                assertEquals("nothing left faded", 1f, v.getAlpha(), 0.01f);
                assertEquals("shown", View.VISIBLE, v.getVisibility());
            }
        }
        if (a.topPane() == null) assertEquals("Home shows with nothing over it", View.VISIBLE, s.getVisibility());
    }
}
