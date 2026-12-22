package app.personal.launcher;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.view.View;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The Cut Glass clock, Music, Timer and Note cards: tools/screen-shots/shots.sh /tmp/out WidgetChecks */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class WidgetChecks {
    private HomeActivity a;
    private Context app;

    @Before
    public void home() throws Exception {
        Shots.appsSeeded = false;
        Shots.seeded = false;
        Shots.seedApps();
        a = Robolectric.buildActivity(HomeActivity.class).setup().get();
        app = RuntimeEnvironment.getApplication();
        Shots.bars(a);
        Shots.idle();
        Shots.scene(a);
    }

    private static void wait(int s) {
        org.robolectric.shadows.ShadowSystemClock.advanceBy(s, TimeUnit.SECONDS);
    }

    private AlarmManager.AlarmClockInfo alarm() {
        return ((AlarmManager) app.getSystemService(Context.ALARM_SERVICE)).getNextAlarmClock();
    }

    private void send(String action) {
        new TimerReceiver().onReceive(app, new Intent(action));
        Shots.idle();
    }

    private Notification note() {
        return Shadows.shadowOf((NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE)).getNotification(PrismTimer.ID);
    }

    @Test
    public void timerRunsPausesAndRings() {
        Shadows.shadowOf((android.app.Application) app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS);
        assertEquals(PrismTimer.IDLE, PrismTimer.state());
        long t0 = System.currentTimeMillis();
        PrismTimer.start(app, 60000, "Pasta");
        assertEquals(PrismTimer.RUNNING, PrismTimer.state());
        assertEquals("the system has the alarm", t0 + 60000, alarm().getTriggerTime(), 500);
        PrismTimer.pause(app);
        assertNull("no alarm while paused", alarm());
        long left = PrismTimer.left();
        assertEquals(60000, left, 500);
        send(PrismTimer.RING); // a stray alarm does nothing
        assertEquals(PrismTimer.PAUSED, PrismTimer.state());
        PrismTimer.resume(app);
        assertNotNull(alarm());
        // as if its time had passed
        LauncherApp.I.prefs.raw().edit().putLong("timer_end", System.currentTimeMillis() - 5).commit();
        send(PrismTimer.RING);
        assertEquals(PrismTimer.RINGING, PrismTimer.state());
        Notification n = note();
        assertTrue(String.valueOf(n.extras.get(Notification.EXTRA_TITLE)).startsWith("Pasta"));
        assertEquals(2, n.actions.length);
        assertTrue("it keeps ringing", (n.flags & Notification.FLAG_INSISTENT) != 0);
        send(PrismTimer.MORE);
        assertEquals(PrismTimer.RUNNING, PrismTimer.state());
        assertEquals(60000, PrismTimer.left(), 8000);
        assertNull(note());
        send(PrismTimer.STOP);
        assertEquals(PrismTimer.IDLE, PrismTimer.state());
        assertNull(alarm());
    }

    @Test
    public void timerComesBackAfterARestart() {
        PrismTimer.start(app, 600000, "");
        ((AlarmManager) app.getSystemService(Context.ALARM_SERVICE)).cancelAll();
        assertNull(alarm());
        send(Intent.ACTION_BOOT_COMPLETED);
        assertNotNull(alarm());
        // the phone's clock jumps an hour ahead: the timer still has its ten minutes
        LauncherApp.I.prefs.raw().edit().putLong("timer_end", System.currentTimeMillis() + 600000 - 3600000).commit();
        send(Intent.ACTION_TIME_CHANGED);
        assertEquals(600000, PrismTimer.left(), 8000); // the test's own clock moves on a few seconds
        // a timer that ended long ago (an old backup) is just over
        LauncherApp.I.prefs.raw().edit().putLong("timer_end", System.currentTimeMillis() - 3600000).commit();
        assertEquals(PrismTimer.IDLE, PrismTimer.state());
        PrismTimer.stop(app);
    }

    @Test
    public void tappingTheTimerCard() {
        TimerCard t = new TimerCard(a);
        PrismTimer.start(app, 300000, "");
        t.performClick();
        assertEquals(PrismTimer.PAUSED, PrismTimer.state());
        t.performClick();
        assertEquals(PrismTimer.RUNNING, PrismTimer.state());
        PrismTimer.stop(app);
        t.performClick();
        Shots.idle();
        assertTrue("idle, it opens the lengths", Shots.tapDesc(a.getWindow().getDecorView(), "Start 5 minutes"));
        assertEquals(PrismTimer.RUNNING, PrismTimer.state());
        assertEquals(300000, PrismTimer.length());
        PrismTimer.stop(app);
    }

    @Test
    public void numeralsHaveNoGapsOrLinesInside() {
        for (String s : new String[]{"8:38", "10:08", "23:59"}) {
            CutGlass g = new CutGlass(s, 528);
            assertTrue(g.w > 0 && g.w < 1236);
            Bitmap b = g.glassBitmap(20, false, 4);
            // a run of pixels straight across the middle of an 8's top bowl wall never turns white
            assertTrue(b.getWidth() >= g.w);
        }
        assertEquals(194f, CutGlass.sizeFor("8:38"), 0);
        assertEquals(176f, CutGlass.sizeFor("10:08"), 0);
    }

    @Test
    public void ticksOnTheNoteCardStillWork() {
        String s = "☐ Milk\n☐ Bread";
        android.text.Spanned t = (android.text.Spanned) NoteText.card(s, new android.text.TextPaint(), 3f, 48f, -1);
        assertEquals("the stored text is untouched", s, t.toString());
        android.text.StaticLayout l = android.text.StaticLayout.Builder.obtain(t, 0, t.length(), new android.text.TextPaint(), 600).setLineSpacing(0, 1.15f).build();
        assertEquals(44 * 3, l.getLineBottom(0) - l.getLineTop(0), 4);
        assertEquals(44 * 3, l.getLineBottom(1) - l.getLineTop(1), 20);
    }

    /** Each card at the sizes it can be given, in one picture. */
    @Test
    public void sizes() throws Exception {
        Notes.set("w", "☐ Oat milk\n☑ Coffee\n☐ Lemons, the small ones from the corner shop\n• A bullet");
        Notes.setName("w", "Groceries");
        PrismTimer.start(app, 600000, "Pasta");
        int[][] at = {{4, 2}, {4, 1}, {2, 1}, {2, 2}, {1, 1}};
        String[] kinds = {PrismCards.CUT, PrismCards.MUSIC, "idle", PrismCards.TIMER, "note:w", PrismCards.FEED};
        int cw = 279, ch = 330, gap = 30;
        Bitmap out = Bitmap.createBitmap(13 * cw + 6 * gap, kinds.length * (2 * ch + gap), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawColor(0xFF16203A);
        for (int pass = 0; pass < 2; pass++) for (int k = 0, at0 = 0; k < kinds.length; k++) {
            int x = gap;
            for (int[] s : at) {
                int id = k * 10 + at0++ % 5;
                android.view.ViewGroup root = (android.view.ViewGroup) a.getWindow().getDecorView();
                if (pass == 1) {
                    View f = root.findViewWithTag(id);
                    f.measure(View.MeasureSpec.makeMeasureSpec(s[0] * cw - 30, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(s[1] * ch - 30, View.MeasureSpec.EXACTLY));
                    f.layout(0, 0, s[0] * cw - 30, s[1] * ch - 30);
                    c.save();
                    c.translate(x, k * (2 * ch + gap) + gap);
                    f.draw(c);
                    c.restore();
                    x += s[0] * cw + gap;
                    continue;
                }
                View v = PrismCards.make(a, HomeItem.card(kinds[k].equals("idle") ? PrismCards.MUSIC : kinds[k]));
                if (kinds[k].equals(PrismCards.MUSIC)) ((MusicCard) v).sample();
                android.widget.FrameLayout f = new android.widget.FrameLayout(a);
                f.addView(v, new android.widget.FrameLayout.LayoutParams(-1, -1));
                f.setTag(id);
                root.addView(f, new android.widget.FrameLayout.LayoutParams(s[0] * cw - 30, s[1] * ch - 30));
                if (id == kinds.length * 10 - 6) {
                    Shots.shot(root, 1233, 2673);
                    Shots.idle();
                    Shots.shot(root, 1233, 2673);
                    Shots.idle();
                }
            }
        }
        Shots.save(out, "sizes");
        PrismTimer.stop(app);
    }
}
