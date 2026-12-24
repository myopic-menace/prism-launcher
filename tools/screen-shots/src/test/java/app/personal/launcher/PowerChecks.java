package app.personal.launcher;

import android.app.Notification;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.os.Process;
import android.os.SystemClock;
import android.os.UserHandle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowSensorManager;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/** What Prism costs while nothing much happens: tools/screen-shots/shots.sh /tmp/out PowerChecks (numbers: grep POWER in the log) */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PowerChecks {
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

    private static void say(String s) {
        System.out.println("POWER " + s);
    }

    // ------------------------------------------------------------------ closed screens

    @Test
    public void closedScreensAreLetGoOf() throws Exception {
        long before = layoutMicros();
        List<WeakReference<Pane>> old = new ArrayList<WeakReference<Pane>>();
        for (int i = 0; i < 12; i++) {
            a.openSettings();
            Shots.idle();
            Pane p = a.topPane();
            old.add(new WeakReference<Pane>(p));
            p.dismiss();
            p = null;
            Shots.idle();
        }
        int held = 0;
        for (int i = 0; i < 20; i++) {
            System.gc();
            ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS);
            held = 0;
            for (WeakReference<Pane> w : old) if (w.get() != null) held++;
            if (held <= 1) break;
        }
        say("settings screens still held after 12 visits: " + held + ", one layout " + before + " us before, " + layoutMicros() + " us after");
        assertTrue("still held: " + held, held <= 1);
    }

    private long layoutMicros() {
        View root = a.getWindow().getDecorView();
        long best = Long.MAX_VALUE;
        for (int i = 0; i < 300; i++) {
            long t = System.nanoTime();
            root.getViewTreeObserver().dispatchOnGlobalLayout();
            best = Math.min(best, System.nanoTime() - t);
        }
        return best / 1000;
    }

    /** Rows added to an open screen later still come out in Jost, also after it was taken off and put back. */
    @Test
    public void textAddedLaterIsJost() {
        FrameLayout box = new FrameLayout(a);
        Aurora.fonts(box);
        FrameLayout top = (FrameLayout) a.getWindow().getDecorView();
        for (int i = 0; i < 2; i++) {
            top.addView(box);
            Shots.idle();
            TextView t = new TextView(a);
            t.setText("Late");
            box.addView(t);
            Shots.idle();
            assertSame(Fonts.jost(400), t.getTypeface());
            top.removeView(box);
        }
    }

    // ------------------------------------------------------------------ tilt

    /** Counts how often it is asked to redraw. */
    private static final class Counter extends View {
        int n;

        Counter(android.content.Context c) {
            super(c);
        }

        @Override
        public void invalidate() {
            n++;
            super.invalidate();
        }
    }

    private Sensor gravity;
    private long at;
    private int events;
    private final Random rnd = new Random(5);
    private double wobble;

    /** Holds the phone for a while: {@code sway} is how far a hand drifts, in degrees; {@code lean} a steady tilt. */
    private void hold(int ms, double lean, double sway) throws Exception {
        for (long end = at + ms; at < end; ) {
            int step = slow() ? 100 : 20;
            at += step;
            // a slow random drift that keeps returning to the middle
            double k = Math.exp(-step / 700.0);
            wobble = wobble * k + rnd.nextGaussian() * sway * Math.sqrt(1 - k * k);
            double r = Math.toRadians(lean + wobble);
            SensorEvent e = ShadowSensorManager.createSensorEvent(3, Sensor.TYPE_GRAVITY);
            e.values[0] = (float) (9.81 * Math.sin(r));
            e.values[1] = (float) (9.81 * Math.cos(r) * 0.8);
            e.values[2] = (float) (9.81 * Math.cos(r) * 0.6);
            e.timestamp = at * 1000000L;
            events++;
            Tilt.I.onSensorChanged(e);
            ShadowLooper.idleMainLooper(step, java.util.concurrent.TimeUnit.MILLISECONDS);
        }
    }

    private static boolean slow() throws Exception {
        try {
            Field f = Tilt.class.getDeclaredField("slow");
            f.setAccessible(true);
            return f.getBoolean(Tilt.I);
        } catch (NoSuchFieldException x) {
            return false;
        }
    }

    @Test
    public void aQuietPhoneIsLeftAlone() throws Exception {
        Counter v = new Counter(a);
        ((FrameLayout) a.getWindow().getDecorView()).addView(v, 50, 50);
        Shots.idle();
        Tilt.I.watch(v);
        at = SystemClock.uptimeMillis();
        hold(4000, 0, 0);
        int[] n = new int[3], s = new int[3];
        double[] sway = {0, 0.3, 0.8};
        String[] name = {"on a table", "steady hand", "loose hand"};
        for (int i = 0; i < 3; i++) {
            v.n = events = 0;
            hold(30000, 0, sway[i]);
            n[i] = v.n;
            s[i] = events;
            say(name[i] + ", 30 s: " + events + " readings, " + v.n + " redraws");
        }
        // a real tilt still moves the icons, right away and all the way
        hold(4000, 0, 0);
        v.n = 0;
        hold(220, 12, 0);
        float x = Tilt.I.x;
        hold(200, 12, 0);
        say("12 degree tilt: " + x + " after 0.22 s, " + Tilt.I.x + " after 0.42 s, " + v.n + " redraws");
        assertTrue("follows a tilt: " + Tilt.I.x, Tilt.I.x > 0.4f);
        Tilt.I.unwatch(v);
        assertTrue(s[0] <= 400 && n[0] == 0);
        assertTrue(s[1] <= 700 && n[1] <= 60);
    }

    // ------------------------------------------------------------------ badges

    private static int reads;

    public static class Counted extends BadgeService {
        final Map<String, StatusBarNotification> all = new LinkedHashMap<String, StatusBarNotification>();

        @Override
        public StatusBarNotification[] getActiveNotifications() {
            reads++;
            return all.values().toArray(new StatusBarNotification[0]);
        }

        @Override
        public RankingMap getCurrentRanking() {
            return null;
        }

        void post(String pkg, int id, int flags, int number) {
            Notification n = new Notification();
            n.flags = flags;
            n.number = number;
            UserHandle u = Process.myUserHandle();
            StatusBarNotification s = new StatusBarNotification(pkg, pkg, id, null, 10001, 1, 0, n, u, 0);
            all.put(s.getKey(), s);
            onNotificationPosted(s, null);
        }

        void take(String pkg, int id) {
            for (StatusBarNotification s : new ArrayList<StatusBarNotification>(all.values())) {
                if (!s.getPackageName().equals(pkg) || s.getId() != id) continue;
                all.remove(s.getKey());
                onNotificationRemoved(s, null, NotificationListenerService.REASON_CANCEL);
            }
        }
    }

    /** Three chats that each carry the app's total of 3 are 3, not 9; a paused player's controls are nothing. */
    @Test
    public void badgesDontCountTwice() throws Exception {
        Counted b = Robolectric.buildService(Counted.class).create().get();
        b.onListenerConnected();
        for (int i = 0; i < 3; i++) b.post("com.chat", i, 0, 3);
        b.post("com.mail", 9, 0, 2);
        b.post("com.mail", 10, 0, 5);
        Notification n = new Notification();
        n.category = Notification.CATEGORY_TRANSPORT;
        StatusBarNotification s = new StatusBarNotification("com.player", "com.player", 1, null, 10001, 1, 0, n, Process.myUserHandle(), 0);
        b.all.put(s.getKey(), s);
        b.onNotificationPosted(s, null);
        Shots.settle(2000);
        assertEquals(3, badge("com.chat"));
        assertEquals(7, badge("com.mail"));
        assertEquals(0, badge("com.player"));
    }

    private static int badge(String pkg) {
        long serial = LauncherApp.I.getSystemService(android.os.UserManager.class).getSerialNumberForUser(Process.myUserHandle());
        return Badges.count(Badges.keyFor(pkg, serial));
    }

    @Test
    public void aDownloadCostsNoRecount() throws Exception {
        Counted b = Robolectric.buildService(Counted.class).create().get();
        b.post("mail", 1, 0, 3);
        b.onListenerConnected();
        Shots.idle();
        assertEquals(3, badge("mail"));
        reads = 0;
        for (int i = 0; i < 60; i++) {
            b.post("download", 9, Notification.FLAG_ONGOING_EVENT, 0);
            Shots.settle(500);
        }
        say("60 updates of a download: every notification read " + reads + " times");
        int quiet = reads;
        assertEquals(0, badge("download"));
        b.post("chat", 1, Notification.FLAG_GROUP_SUMMARY, 0);
        b.post("chat", 2, 0, 0);
        b.post("chat", 3, 0, 0);
        Shots.settle(500);
        assertEquals(2, badge("chat"));
        b.post("chat", 3, 0, 4); // the same one, saying more
        Shots.settle(500);
        assertEquals(5, badge("chat"));
        b.post("chat", 2, Notification.FLAG_FOREGROUND_SERVICE, 0); // and one that turns ongoing
        Shots.settle(500);
        assertEquals(4, badge("chat"));
        b.take("chat", 3);
        b.take("mail", 1);
        Shots.settle(500);
        assertEquals(0, badge("chat"));
        assertEquals(0, badge("mail"));
        assertEquals("one full read at most", 0, quiet);
        // off, then on again: right at once
        int style = Badges.style();
        Badges.setStyle(Badges.OFF);
        b.post("mail", 5, 0, 0);
        Shots.settle(500);
        assertEquals(0, badge("mail"));
        Badges.setStyle(style);
        assertEquals(1, badge("mail"));
        b.onListenerDisconnected();
        assertEquals(0, badge("mail"));
    }

    // ------------------------------------------------------------------ Home and search

    /** Swiping to a page and back only moves it: nothing on Home is measured again. */
    @Test
    public void aSwipeMeasuresNothing() throws Exception {
        Shots.fillHome(a);
        a.surface.addPrismWidget("clock");
        Shots.idle();
        a.surface.pager.jumpTo(2);
        a.surface.pager.jumpTo(1);
        Shots.idle();
        final int[] n = {0};
        a.surface.pager.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                n[0]++;
            }
        });
        for (int i = 0; i < 3; i++) {
            a.surface.pager.jumpTo(2);
            Shots.settle(300);
            a.surface.pager.jumpTo(1);
            Shots.settle(300);
        }
        say("6 page changes: Home laid out " + n[0] + " times");
        assertTrue("laid out " + n[0], n[0] <= 1); // the minute may turn meanwhile
    }

    @Test
    public void theDateKeepsItsCapitals() {
        HomeHeader h = new HomeHeader(a, a.surface);
        ((FrameLayout) a.getWindow().getDecorView()).addView(h, 1233, 600);
        Shots.settle(300);
        String shown = ((TextView) h.getChildAt(0)).getLayout().getText().toString();
        assertEquals(shown.toUpperCase(java.util.Locale.getDefault()), shown);
        assertTrue(shown.length() > 8);
    }

    @Test
    public void searchBuildsItsPageOnce() throws Exception {
        SearchView s = a.surface.search;
        Field f = SearchView.class.getDeclaredField("results");
        f.setAccessible(true);
        android.view.ViewGroup rows = (android.view.ViewGroup) f.get(s);
        for (int i = 0; i < 2; i++) {
            a.surface.openSearch();
            assertTrue(rows.getChildCount() > 0);
            View first = rows.getChildAt(0);
            Shots.idle();
            assertSame("built twice", first, rows.getChildAt(0));
            s.prefill("ma");
            Shots.idle();
            assertTrue(rows.getChildCount() > 0);
            assertFalse(first == rows.getChildAt(0));
            s.prefill("");
            Shots.idle();
            assertTrue("the empty page comes back", rows.getChildCount() > 0);
            s.prefill("ma");
            Shots.idle();
            a.surface.closeSearch();
            Shots.idle();
            assertEquals(0, rows.getChildCount());
        }
    }
}
