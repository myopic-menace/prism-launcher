package app.personal.launcher;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Bundle;
import android.os.Process;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.widget.TextView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Likely apps in search, and what is waiting in an icon's menu (5.9): tools/screen-shots/shots.sh /tmp/out HandyChecks */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HandyChecks {
    private static final String CHAT = "com.example.signal";
    private HomeActivity a;
    private BadgeService service;
    private int next;

    @Before
    public void home() throws Exception {
        Shots.appsSeeded = false;
        float font = Float.parseFloat(System.getProperty("shots.font", "1"));
        if (font != 1f) RuntimeEnvironment.setFontScale(font);
        LikelyApps.forget();
        Shots.seedApps();
        a = Robolectric.buildActivity(HomeActivity.class).setup().get();
        Shots.bars(a);
        Shots.idle();
        while (started() != null) { }
    }

    @After
    public void done() {
        if (service != null) service.onListenerDisconnected();
        service = null;
        LikelyApps.forget();
    }

    private Intent started() {
        return Shadows.shadowOf(a.getApplication()).getNextStartedActivity();
    }

    private static AppEntry app(String name) {
        for (AppEntry e : LauncherApp.I.apps.all()) if (e.origLabel.equals(name)) return e;
        throw new AssertionError(name);
    }

    private View root() {
        return a.getWindow().getDecorView();
    }

    private TextView says(String text) {
        List<TextView> l = new ArrayList<TextView>();
        Shots.all(root(), TextView.class, l);
        for (TextView t : l) if (t.isShown() && t.getText().toString().equals(text)) return t;
        return null;
    }

    private View button(String description) {
        List<View> l = new ArrayList<View>();
        Shots.all(root(), View.class, l);
        for (View v : l) if (v.isShown() && description.contentEquals(String.valueOf(v.getContentDescription()))) return v;
        return null;
    }

    private void picture(String name) throws Exception {
        Shots.save(Shots.shot(root(), 1233, 2673), name);
    }

    // ------------------------------------------------------------------ likely now

    private static List<String> names(List<AppEntry> l) {
        List<String> out = new ArrayList<String>();
        for (AppEntry e : l) out.add(e.label);
        return out;
    }

    private static List<String> likely(int n) {
        return names(LikelyApps.now(n, new HashSet<String>()));
    }

    @Test
    public void whatYouOpenIsLearned() throws Exception {
        assertTrue("nothing used yet: no row", likely(4).isEmpty());
        for (int i = 0; i < 3; i++) for (String s : new String[]{"Weather", "Mail"}) LauncherApp.I.apps.launch(app(s), null);
        LauncherApp.I.apps.launch(app("Wallet"), null);
        assertEquals(3, likely(4).size());
        assertTrue(likely(2).contains("Weather") && likely(2).contains("Mail"));
        // read back as after a restart
        java.lang.reflect.Field f = LikelyApps.class.getDeclaredField("log");
        f.setAccessible(true);
        List<String> was = likely(4);
        f.set(null, null);
        assertEquals(was, likely(4));
        // a hidden app is neither suggested nor written down
        Set<String> h = new HashSet<String>();
        h.add(app("Weather").key());
        h.add(app("Photos").key());
        LauncherApp.I.prefs.setHidden(h);
        LauncherApp.I.apps.launch(app("Photos"), null);
        assertFalse(likely(4).contains("Weather"));
        String file = LauncherApp.I.getSharedPreferences("likely", 0).getString("log", "");
        assertTrue(file.contains("mail"));
        assertFalse(file.contains("photos"));
        LauncherApp.I.prefs.setHidden(new HashSet<String>());
        // off: no row, nothing kept
        LikelyApps.setOn(false);
        LauncherApp.I.apps.launch(app("Mail"), null);
        assertTrue(likely(4).isEmpty());
        assertEquals("", LauncherApp.I.getSharedPreferences("likely", 0).getString("log", ""));
        LikelyApps.setOn(true);
    }

    @Test
    public void theRowInSearch() throws Exception {
        String[] used = {"Weather", "Mail", "Wallet", "Podcasts", "Maps", "Notes"};
        for (int i = 0; i < used.length; i++) for (int k = i; k < 7; k++) LauncherApp.I.apps.launch(app(used[i]), null);
        HomeItem dock = HomeItem.forApp(app("Weather"), HomeItem.DOCK, 0, 0);
        a.surface.model.items.add(dock);
        a.surface.model.addApp(app("Mail"));
        a.surface.syncHome(false);
        while (started() != null) { }
        a.surface.openSearch();
        Shots.idle();
        picture("likely");
        List<AppIconView> icons = new ArrayList<AppIconView>();
        Shots.all(a.surface.search, AppIconView.class, icons);
        List<String> got = new ArrayList<String>();
        for (AppIconView v : icons) got.add(v.entry.label);
        assertEquals("four, without those on Home already", 4, new HashSet<String>(got).size());
        assertFalse(got.contains("Weather") || got.contains("Mail"));
        assertTrue(got.contains("Wallet"));
        icons.get(0).performClick();
        Shots.settle(1500);
        assertFalse("a tap opens it and search closes", a.surface.search.getVisibility() == View.VISIBLE && a.surface.search.getAlpha() > 0);
        a.surface.openSearchWith("mail");
        Shots.idle();
        icons.clear();
        Shots.all(a.surface.search, AppIconView.class, icons);
        for (AppIconView v : icons) assertFalse("only before you type: " + v.entry.label, v.entry.label.equals("Wallet"));
    }

    // ------------------------------------------------------------------ what's waiting

    private Notification note(String title, String text, boolean goes) {
        Notification.Builder b = new Notification.Builder(a, "c").setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title).setContentText(text).setAutoCancel(true);
        if (goes) b.setContentIntent(PendingIntent.getActivity(a, ++next, new Intent("open." + title), PendingIntent.FLAG_IMMUTABLE));
        return b.build();
    }

    private StatusBarNotification post(String pkg, Notification n) {
        next++;
        StatusBarNotification s = new StatusBarNotification(pkg, pkg, next, null, 10001, 1, 0, n, Process.myUserHandle(), 1000L * next);
        Shadows.shadowOf(service).addActiveNotification(s);
        service.onNotificationPosted(s, null);
        Shots.settle(400);
        return s;
    }

    private AppIconView hold(String name) {
        HomeItem it = a.surface.model.findApp(app(name));
        if (it == null) {
            it = a.surface.model.addApp(app(name));
            a.surface.syncHome(false);
            Shots.shot(root(), 1233, 2673);
        }
        a.surface.dismissMenu();
        a.surface.onItemLongPress(a.surface.viewOf(it), it);
        Shots.settle(800);
        Shots.shot(root(), 1233, 2673);
        return (AppIconView) a.surface.viewOf(it);
    }

    private void listen() {
        service = Robolectric.buildService(BadgeService.class).create().get();
        service.onListenerConnected();
        Shots.settle(600);
    }

    @Test
    public void theOfferComesFirst() throws Exception {
        hold("Signal");
        assertNull("no access: nothing about it", says("Show What’s Waiting"));
        listen();
        hold("Signal");
        assertNull("nothing waiting", says("Show What’s Waiting"));
        post(CHAT, note("Sam", "Running late, see you at six", true));
        hold("Signal");
        assertNull("not a word of it before you say so", says("Sam"));
        assertNotNull(says("Show What’s Waiting"));
        picture("peek-offer");
        ((View) says("Show What’s Waiting").getParent()).performClick();
        Shots.settle(800);
        assertNotNull("the same menu, with it in", says("Sam"));
        assertNotNull(says("Running late, see you at six"));
        Peek.set(Peek.ASK);
        hold("Signal");
        button("Don’t offer this again").performClick();
        Shots.settle(500);
        assertNotNull("the menu stays", says("More"));
        assertNull(says("Show What’s Waiting"));
        hold("Signal");
        assertNull(says("Show What’s Waiting"));
        assertNull(says("Sam"));
    }

    @Test
    public void openAndClear() throws Exception {
        Peek.set(Peek.ON);
        listen();
        StatusBarNotification old = post(CHAT, note("Oldest", "Not shown", true));
        StatusBarNotification lee = post(CHAT, note("Lee", "Photos from Saturday are up, and there are quite a lot of them this time around", true));
        post(CHAT, note("Sam", "Running late", true));
        post(CHAT, note(null, "Only text", false));
        post("com.example.mail", note("Someone else", "Another app", true));
        hold("Signal");
        picture("peek");
        assertNotNull(says("Only text"));
        assertNotNull(says("Sam"));
        assertNotNull(says("Lee"));
        assertNull("the newest three", says("Oldest"));
        assertNull("only this app's", says("Someone else"));
        View clear = button("Clear Lee");
        assertTrue(clear.getWidth() >= Util.dp(a, 48) && clear.getHeight() >= Util.dp(a, 48));
        View infoRow = (View) says("More").getParent();
        clear.performClick();
        clear.performClick();
        Shots.settle(400);
        Shots.shot(root(), 1233, 2673);
        assertNull(says("Lee"));
        assertNotNull("the menu stays, whole", says("More"));
        Set<String> left = new HashSet<String>();
        for (StatusBarNotification s : service.getActiveNotifications()) left.add(s.getKey());
        assertFalse(left.contains(lee.getKey()));
        assertTrue(left.contains(old.getKey()));
        assertEquals(4, left.size());
        service.onNotificationRemoved(lee, null, 0);
        while (started() != null) { }
        ((View) says("Sam").getParent().getParent()).performClick();
        Shots.settle(600);
        Intent i = started();
        assertNotNull(i);
        assertEquals("open.Sam", i.getAction());
        assertEquals("opened from here, it goes from the shade", 3, service.getActiveNotifications().length);
        // one that opens nothing of its own opens its app
        hold("Signal");
        ((View) says("Only text").getParent()).performClick();
        Shots.settle(600);
        assertNull("no crash and the menu is gone", says("More"));
        service.onListenerDisconnected();
        Shots.settle(400);
        hold("Signal");
        assertNull("access taken away", says("Oldest"));
    }

    @Test
    public void whatItSays() throws Exception {
        assertArray(Peek.says(note("  Two\nlines ", "a\n\n b", false), "App"), "Two lines", "a b");
        assertArray(Peek.says(note(null, null, false), "App"), "App", null);
        Notification.MessagingStyle m = new Notification.MessagingStyle(new android.app.Person.Builder().setName("Me").build())
                .setConversationTitle("Hike").setGroupConversation(true)
                .addMessage("first", 1, new android.app.Person.Builder().setName("Sam").build())
                .addMessage("Bring water", 2, new android.app.Person.Builder().setName("Lee").build());
        Notification n = new Notification.Builder(a, "c").setSmallIcon(android.R.drawable.ic_dialog_info).setStyle(m).build();
        String[] s = Peek.says(n, "App");
        assertEquals("Hike", s[0]);
        assertTrue(s[1], s[1].endsWith("Bring water"));
        Notification bare = new Notification();
        bare.extras = null;
        assertArray(Peek.says(bare, "App"), "App", null);
    }

    private static void assertArray(String[] got, String... want) {
        assertEquals(java.util.Arrays.asList(want), java.util.Arrays.asList(got));
    }

    /** A full menu at any text size stays on the screen and scrolls to its end. */
    @Test
    public void aLongMenuFits() throws Exception {
        Peek.set(Peek.ON);
        listen();
        for (int i = 0; i < 3; i++) post(CHAT, note("Person " + i, "Message " + i, true));
        android.view.ViewGroup layer = a.surface.dragLayer;
        for (int extra : new int[]{0, 8}) {
            AppIconView v = hold("Signal");
            List<MenuOverlay.Entry> es = new ArrayList<MenuOverlay.Entry>(a.surface.appEntries(app("Signal"), v, true, false));
            for (int i = 0; i < extra; i++) es.add(new MenuOverlay.Entry(Glyphs.INFO, "Row " + i, false, null));
            a.surface.showMenu(v, es);
            Shots.settle(800);
            picture("peek-long-" + extra);
            List<android.widget.ScrollView> l = new ArrayList<android.widget.ScrollView>();
            Shots.all(layer.getChildAt(layer.getChildCount() - 1), android.widget.ScrollView.class, l);
            android.widget.ScrollView sc = l.get(0);
            int[] at = new int[2];
            sc.getLocationInWindow(at);
            assertTrue("top " + at[1], at[1] >= a.insetTop);
            assertTrue("foot " + (at[1] + sc.getHeight()), at[1] + sc.getHeight() <= 2673 - a.insetBottom);
            sc.scrollTo(0, 99999);
            assertEquals("its last row can be reached", sc.getChildAt(0).getHeight(), sc.getScrollY() + sc.getHeight());
        }
    }
}
