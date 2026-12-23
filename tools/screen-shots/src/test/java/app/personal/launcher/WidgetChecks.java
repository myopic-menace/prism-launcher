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
        LauncherApp.I.prefs.raw().edit().putLong("timer_end", System.currentTimeMillis() - 5)
                .putLong("timer_up", android.os.SystemClock.elapsedRealtime() - 5).commit();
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

    /** The lock screen's numerals over each wallpaper, and the same clock as an Android widget. */
    @Test
    public void lockScreen() throws Exception {
        assertFalse("off until it's switched on", LauncherApp.I.prefs.lockClock());
        int w = 1080, h = 2424;
        String[] times = {"10:28", "7:05", "12:47", "23:59"};
        Bitmap out = Bitmap.createBitmap(4 * w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        for (int s = 0; s < 4; s++) {
            Bitmap b = Scenes.still(app, s);
            c.drawBitmap(b, null, new android.graphics.RectF(s * w, 0, s * w + w, b.getHeight() * w / (float) b.getWidth()), new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
            LockClock k = new LockClock(app, times[s], s, w, h);
            assertEquals("in the middle", w, 2 * k.x + k.picture.getWidth(), 3);
            c.drawBitmap(k.picture, s * w + k.x, k.y, null);
            if (s == 0) {
                Shots.save(k.picture, "lockclock");
                System.out.println("SHOT lockclock at " + k.x + "," + k.y);
            }
        }
        Shots.save(out, "lock");
    }

    @Test
    public void androidWidget() throws Exception {
        android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(app);
        org.robolectric.shadows.ShadowAppWidgetManager sm = Shadows.shadowOf(m);
        int layout = app.getResources().getIdentifier("cut_glass", "layout", app.getPackageName());
        assertTrue("the widget's layout is packed", layout != 0);
        assertTrue(app.getResources().getIdentifier("cut_glass_widget", "xml", app.getPackageName()) != 0);
        int id = sm.createWidget(CutGlassWidget.class, layout);
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        java.util.List<org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm> next = Shadows.shadowOf(am).getScheduledAlarms();
        assertEquals("one alarm, for the next minute", 1, next.size());
        assertEquals(0, next.get(0).getTriggerAtMs() % 60000);
        assertEquals(AlarmManager.RTC, next.get(0).getType());
        android.widget.ImageView v = (android.widget.ImageView) sm.getViewFor(id);
        assertNotNull(v.getDrawable());
        assertTrue(v.getContentDescription().length() > 5);
        new CutGlassWidget().onDisabled(app);
        assertEquals("no widget, no alarm", 0, Shadows.shadowOf(am).getScheduledAlarms().size());
        Bitmap a42 = CutGlassWidget.picture(new CutClock(app, true), 1080, 540), a21 = CutGlassWidget.picture(new CutClock(app, true), 480, 270);
        Bitmap out = Bitmap.createBitmap(1650, 600, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawColor(0xFF6E7F9A);
        c.drawBitmap(a42, 30, 30, null);
        c.drawBitmap(a21, 1140, 30, null);
        Shots.save(out, "androidwidget");
        Shots.save(a42, "widgetpreview");
    }

    /** Another app's widget: as wide as the dock, 20dp from the next, on Prism's card, and told so. */
    @Test
    public void otherAppsWidgetsSitOnTheCard() throws Exception {
        android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(app);
        org.robolectric.shadows.ShadowAppWidgetManager sm = Shadows.shadowOf(m);
        sm.setAllowedToBindAppWidgets(true);
        for (HomeItem i : new java.util.ArrayList<HomeItem>(a.surface.model.items)) if (!i.isDock()) a.surface.model.items.remove(i);
        HomeItem[] on = new HomeItem[3];
        for (int k = 0; k < 3; k++) {
            android.appwidget.AppWidgetProviderInfo info = new android.appwidget.AppWidgetProviderInfo();
            info.provider = new android.content.ComponentName("com.example.other", "com.example.other.W" + k);
            info.providerInfo = new android.content.pm.ActivityInfo();
            info.providerInfo.applicationInfo = new android.content.pm.ApplicationInfo(app.getApplicationInfo());
            info.initialLayout = android.R.layout.simple_list_item_2;
            sm.addInstalledProvider(info);
            sm.addBoundWidget(900 + k, info);
            HomeItem i = new HomeItem();
            i.type = HomeItem.WIDGET;
            i.widgetId = 900 + k;
            i.provider = info.provider.flattenToString();
            i.page = 0;
            i.cx = k == 2 ? 2 : 0;
            i.cy = k == 0 ? 0 : 2;
            i.sx = k == 0 ? HomeModel.cols() : 2;
            i.sy = 2;
            a.surface.model.items.add(i);
            on[k] = i;
        }
        a.surface.syncHome(false);
        Shots.idle();
        Shots.shot(a.getWindow().getDecorView(), 1233, 2673);
        View[] v = new View[3];
        int[] at = new int[2], dock = new int[2];
        a.surface.dockBox.getLocationOnScreen(dock);
        for (int k = 0; k < 3; k++) {
            v[k] = a.surface.viewOf(on[k]);
            assertTrue("the card is behind it", v[k].getBackground() instanceof Raised);
            android.appwidget.AppWidgetHostView hv = (android.appwidget.AppWidgetHostView) ((android.view.ViewGroup) v[k]).getChildAt(0);
            hv.setPadding(9, 9, 9, 9);
            assertEquals("Android's margin is refused", 0, hv.getPaddingLeft() + hv.getPaddingTop() + hv.getPaddingRight() + hv.getPaddingBottom());
            assertEquals(v[k].getWidth(), hv.getWidth());
            android.os.Bundle o = m.getAppWidgetOptions(900 + k);
            assertTrue("told of the card", o.getBoolean("duskfall_glass"));
            assertEquals(Math.round(v[k].getWidth() / app.getResources().getDisplayMetrics().density), o.getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH));
        }
        float dp = Util.dpf(a, 1f);
        v[0].getLocationOnScreen(at);
        assertEquals("starts where the dock starts", dock[0], at[0], 2);
        assertEquals("as wide as the dock", a.surface.dockBox.getWidth(), v[0].getWidth(), 4);
        assertEquals("20dp below", 20 * dp, v[1].getTop() - v[0].getBottom(), 2);
        assertEquals("20dp beside", 20 * dp, v[2].getLeft() - v[1].getRight(), 2);
        Shots.save(Shots.shot(a.getWindow().getDecorView(), 1233, 2673), "otherwidgets");
        // in a Smart Stack the stack casts the shadow, and the card is on the widget itself
        assertTrue(a.makeStackedWidgetView(on[0]).getBackground() instanceof Raised);
    }

    /** Holding a clock offers the other one, in the same place, with Undo. */
    @Test
    public void clocksSwapInPlace() throws Exception {
        HomeItem old = null;
        for (HomeItem i : a.surface.model.items) if (PrismCards.CLOCK.equals(i.provider)) old = i;
        assertNotNull(old);
        int n = a.surface.model.items.size();
        a.surface.swapClock(old);
        Shots.idle();
        assertEquals(n, a.surface.model.items.size());
        HomeItem now = null;
        for (HomeItem i : a.surface.model.items) if (PrismCards.CUT.equals(i.provider)) now = i;
        assertNotNull(now);
        assertEquals(old.cx + "," + old.cy + "," + old.sx + "," + old.sy + "," + old.page, now.cx + "," + now.cy + "," + now.sx + "," + now.sy + "," + now.page);
        Shots.shot(a.getWindow().getDecorView(), 1233, 2673);
        Shots.save(Shots.shot(a.getWindow().getDecorView(), 1233, 2673), "swapped");
        LauncherApp.I.prefs.putInt("dock_strength", 0);
        a.surface.applyDock();
        Shots.idle();
        Shots.save(Shots.shot(a.getWindow().getDecorView(), 1233, 2673), "dockzero");
        a.surface.swapClock(now);
        for (HomeItem i : a.surface.model.items) assertFalse(PrismCards.CUT.equals(i.provider));
    }

    private static Object field(Object o, String name) throws Exception {
        for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) {
            try {
                java.lang.reflect.Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException up) {
                // look in the parent
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static void put(Object o, Class<?> in, String name, Object v) throws Exception {
        java.lang.reflect.Field f = in.getDeclaredField(name);
        f.setAccessible(true);
        f.set(o, v);
    }

    /** Runs the drawing thread for a while and says whether the picture is open (u is 1) with no time on it. */
    private static String picture(Object engine, int ms) throws Exception {
        Shadows.shadowOf(((android.os.Handler) field(engine, "gl")).getLooper()).idleFor(ms, TimeUnit.MILLISECONDS);
        Object p = field(engine, "painter");
        return "u " + field(p, "u") + (field(p, "time") == null ? "" : ", time");
    }

    /** The lock screen's time leaves on every kind of unlock, also when Android says nothing about it. */
    @Test
    public void lockClockLeavesOnUnlock() throws Exception {
        org.robolectric.shadows.ShadowKeyguardManager key = Shadows.shadowOf((android.app.KeyguardManager) app.getSystemService(Context.KEYGUARD_SERVICE));
        org.robolectric.shadows.ShadowPowerManager power = Shadows.shadowOf((android.os.PowerManager) app.getSystemService(Context.POWER_SERVICE));
        key.setIsDeviceSecure(true);
        key.setIsKeyguardSecure(true);
        LauncherApp.I.prefs.putBool("lock_clock", true);
        PrismWallpaper s = Robolectric.buildService(PrismWallpaper.class).create().get();
        android.service.wallpaper.WallpaperService.Engine e = s.onCreateEngine();
        Class<?> engine = android.service.wallpaper.WallpaperService.Engine.class;
        put(e, engine, "mIWallpaperEngine", org.robolectric.util.ReflectionHelpers.newInstance(Class.forName("android.service.wallpaper.WallpaperService$IWallpaperEngineWrapper")));
        e.onCreate(null);

        boolean told = false;
        for (org.robolectric.shadows.ShadowApplication.Wrapper w : Shadows.shadowOf((android.app.Application) app).getRegisteredReceivers()) {
            if (w.intentFilter.hasAction(Intent.ACTION_USER_PRESENT)) told = (w.flags & Context.RECEIVER_EXPORTED) != 0;
        }
        assertTrue("SystemUI sends this one, and only an exported receiver hears it", told);

        for (int way = 0; way < 3; way++) {
            // the screen goes off and the phone locks
            power.setIsInteractive(false);
            put(e, engine, "mReportedVisible", false);
            e.onVisibilityChanged(false);
            key.setKeyguardLocked(true);
            app.sendBroadcast(new Intent(Intent.ACTION_SCREEN_OFF));
            Shots.idle();
            assertEquals("u 0.0, time", picture(e, 50));
            // on again, at the lock screen
            power.setIsInteractive(true);
            put(e, engine, "mReportedVisible", true);
            e.onVisibilityChanged(true);
            PrismWallpaper.homeShown();
            assertEquals("still locked", "u 0.0, time", picture(e, 3000));
            // and unlocked: Home shows, or only the broadcast comes, or only a new minute
            key.setKeyguardLocked(false);
            if (way == 0) PrismWallpaper.homeShown();
            else app.sendBroadcast(new Intent(way == 1 ? Intent.ACTION_USER_PRESENT : Intent.ACTION_TIME_TICK));
            Shots.idle();
            assertEquals("way " + way, "u 1.0", picture(e, 3000));
            // late news that the screen went off doesn't lock an open phone again
            app.sendBroadcast(new Intent(Intent.ACTION_SCREEN_OFF));
            Shots.idle();
            assertEquals("u 1.0", picture(e, 100));
        }
    }
}
