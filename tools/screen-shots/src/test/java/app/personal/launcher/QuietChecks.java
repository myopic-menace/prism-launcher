package app.personal.launcher;

import android.Manifest;
import android.view.View;
import android.widget.EditText;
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

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The shorter screens of 5.11: what was folded up or moved is still there, and works: tools/screen-shots/shots.sh /tmp/out QuietChecks */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class QuietChecks {
    private HomeActivity a;

    @Before
    public void home() throws Exception {
        Shots.appsSeeded = false;
        float font = Float.parseFloat(System.getProperty("shots.font", "1"));
        if (font != 1f) RuntimeEnvironment.setFontScale(font);
        Shots.seedApps();
        a = Robolectric.buildActivity(HomeActivity.class).setup().get();
        Shots.bars(a);
        Shots.idle();
        Shots.shot(a.getWindow().getDecorView(), 1233, 2673);
    }

    private View top() {
        return a.topPane() != null ? a.topPane() : a.getWindow().getDecorView();
    }

    /** What is on screen with these words, or null. */
    private TextView says(String words) {
        for (View v : Shots.views(top())) if (v instanceof TextView && v.isShown() && words.contentEquals(((TextView) v).getText())) return (TextView) v;
        return null;
    }

    private View line(String words, boolean hold) {
        View v = says(words);
        assertNotNull("nothing says " + words, v);
        while (!(hold ? v.isLongClickable() : v.hasOnClickListeners())) v = (View) v.getParent();
        return v;
    }

    private void press(String words) {
        line(words, false).performClick();
        Shots.settle(800);
    }

    private void hold(String words) {
        line(words, true).performLongClick();
        Shots.settle(800);
    }

    private void pressSaid(String description) {
        for (View v : Shots.views(top())) {
            if (v.isShown() && v.getContentDescription() != null && description.contentEquals(v.getContentDescription())) {
                v.performClick();
                Shots.settle(800);
                return;
            }
        }
        throw new AssertionError("nothing is called " + description);
    }

    private AppEntry app(String label) {
        for (AppEntry e : LauncherApp.I.apps.all()) if (e.label.equals(label)) return e;
        throw new AssertionError(label);
    }

    @Test
    public void everyAppActionIsStillThere() throws Exception {
        AppEntry mail = app("Mail");
        HomeItem it = a.surface.model.findApp(mail);
        if (it == null) it = a.surface.model.addApp(mail);
        a.surface.syncHome(false);
        Shots.shot(a.getWindow().getDecorView(), 1233, 2673);
        a.surface.onItemLongPress(a.surface.viewOf(it), it);
        Shots.settle(800);
        for (String s : new String[]{"Customize…", "Swipe Up…", "Remove from Home", "More"}) assertNotNull(s, says(s));
        for (String s : new String[]{"App Info", "Hide App", "Uninstall", "Select Apps"}) assertNull(s, says(s));
        press("More");
        for (String s : new String[]{"App Info", "Hide App", "Uninstall", "Select Apps"}) assertNotNull(s, says(s));
        assertNull(says("Remove from Home"));
        press("Hide App");
        assertTrue(LauncherApp.I.apps.isHidden(mail));
        a.surface.onItemLongPress(a.surface.viewOf(it), it);
        Shots.settle(800);
        press("More");
        press("Select Apps");
        assertNull("the menu is gone", says("App Info"));
    }

    @Test
    public void holdingHomeOffersTheSameFour() throws Exception {
        Shots.call(a.surface, "showHomeMenu");
        Shots.settle(800);
        for (String s : new String[]{"Edit", "Widgets", "Wallpaper"}) assertNotNull(s, says(s));
        press("Settings");
        assertTrue(a.topPane() instanceof SettingsView);
        a.topPane().dismiss();
        Shots.settle(800);
        Shots.call(a.surface, "showHomeMenu");
        Shots.settle(800);
        press("Widgets");
        assertTrue(a.topPane() instanceof WidgetPicker);
    }

    @Test
    public void holdingALineReadsIt() throws Exception {
        a.openSettingsAt("Home screen");
        Shots.settle(800);
        String why = "Light moves across glass as you tilt the phone";
        boolean was = LauncherApp.I.prefs.getBool("tilt_glass", true);
        assertNull(says(why));
        hold("Tilt-reactive glass");
        assertNotNull(says(why));
        assertEquals("reading changes nothing", was, LauncherApp.I.prefs.getBool("tilt_glass", true));
        hold("Tilt-reactive glass");
        assertNull(says(why));
        press("Tilt-reactive glass");
        assertEquals(!was, LauncherApp.I.prefs.getBool("tilt_glass", true));
        // every line of every page has something to read
        for (String[] pg : SettingsView.PAGES) {
            SettingsView v = new SettingsView(a, pg[0]);
            for (View x : Shots.views(v)) {
                if (!"title".equals(x.getTag())) continue;
                View r = x;
                while (r != v && !r.hasOnClickListeners()) r = (View) r.getParent();
                if (((TextView) x).getText().toString().equals("Reset Home layout")) continue; // it asks first, and says so there
                assertNotNull(pg[0] + ": " + ((TextView) x).getText(), r.findViewWithTag("why"));
            }
        }
    }

    @Test
    public void badgesTakeEffectAtOnce() throws Exception {
        Shots.open_badges(a);
        Shots.settle(800);
        assertEquals(Badges.NUMBERS, Badges.style());
        assertNotNull(says("Allow notification access…"));
        seg("Show").step(1);
        assertEquals(Badges.DOTS, Badges.style());
        seg("Colour").step(1);
        assertTrue(LauncherApp.I.prefs.badgeRed());
        press("Hold to see what’s waiting");
        assertEquals(Peek.ON, Peek.state());
        seg("Show").step(1);
        assertEquals(Badges.OFF, Badges.style());
        assertNull("nothing to colour when they're off", says("Hold to see what’s waiting"));
        assertEquals("turning badges off forgets none of it", Peek.ON, Peek.state());
        seg("Show").step(-1);
        assertNotNull(says("Hold to see what’s waiting"));
    }

    private Rows.Segmented seg(String name) {
        for (View v : Shots.views(top())) if (v instanceof Rows.Segmented && name.equals(((Rows.Segmented) v).name)) return (Rows.Segmented) v;
        throw new AssertionError(name);
    }

    /** A category chosen before the update is still the one shown, and the list does what the chips did. */
    @Test
    public void feedScopeCarriesOn() throws Exception {
        Shots.seedFeed();
        Shots.moreFeeds();
        FeedDb db = LauncherApp.I.feedDb;
        Feed quiet = null;
        for (Feed f : db.feeds()) if (f.displayTitle().equals("Small Web")) quiet = f;
        db.setMuted(quiet.id, true);
        LauncherApp.I.prefs.putString("feed_scope", "c:Outdoors");
        a.surface.showFeed();
        db.changed();
        Shots.idle();
        assertNotNull(says("Outdoors"));
        assertNotNull("its own count", says("1 unread"));
        press("Outdoors");
        assertNotNull("the muted one is there too", says("Small Web"));
        press("All feeds");
        assertEquals("", LauncherApp.I.prefs.getString("feed_scope", "?"));
        Shots.idle();
        press("All feeds");
        hold("Small Web");
        press("Unmute");
        Shots.idle();
        assertFalse(db.feed(quiet.id).muted);
        press("All feeds");
        hold("Cooking");
        assertNotNull(says("Rename Category"));
        a.topPane().dismiss();
        Shots.settle(800);
        // a feed that is gone gives way to all of them
        LauncherApp.I.prefs.putString("feed_scope", "f:99999");
        db.changed();
        Shots.idle();
        assertNotNull(says("All feeds"));
        assertEquals("", LauncherApp.I.prefs.getString("feed_scope", "?"));
    }

    @Test
    public void feedsFirstAndNothingLost() throws Exception {
        Shots.seedFeed();
        Shots.moreFeeds();
        FeedDb db = LauncherApp.I.feedDb;
        Feed one = db.feeds().get(0);
        db.setFeedError(one.id, "Timed out");
        a.openFeedManager();
        Shots.idle();
        assertNotNull("trouble still shows", says("Couldn’t refresh: Timed out"));
        for (String s : new String[]{"Show images", "Muted words", "Keep articles for"}) assertNull(s, says(s));
        press("Updates");
        for (String s : new String[]{"Check for new articles", "Show images", "Keep articles for", "Mark read as you scroll", "Muted words"}) assertNotNull(s, says(s));
        boolean was = LauncherApp.I.prefs.feedImages();
        press("Show images");
        Shots.idle();
        assertEquals(!was, LauncherApp.I.prefs.feedImages());
        assertNotNull("it stays open as the page is built again", says("Muted words"));
        press("Categories");
        press("Outdoors");
        assertNotNull(says("Delete Category"));
        a.topPane().dismiss();
        Shots.settle(800);
        pressSaid("More");
        for (String s : new String[]{"Refresh now", "Import OPML…", "Export OPML…"}) assertNotNull(s, says(s));
        press("Import OPML…");
        assertEquals("android.intent.action.OPEN_DOCUMENT", Shadows.shadowOf(a).getNextStartedActivityForResult().intent.getAction());
    }

    @Test
    public void theEyeUnhidesWithAWayBack() throws Exception {
        AppEntry mail = app("Mail");
        LauncherApp.I.prefs.setHidden(new HashSet<String>(Arrays.asList(mail.key())));
        a.pushPane(new HiddenAppsPane(a));
        Shots.settle(800);
        pressSaid("More for Mail");
        press("Add to Home");
        assertNotNull(a.surface.model.findApp(mail));
        assertTrue("still hidden from the drawer", LauncherApp.I.apps.isHidden(mail));
        pressSaid("Unhide Mail");
        assertFalse(LauncherApp.I.apps.isHidden(mail));
        for (View v : Shots.views(a.getWindow().getDecorView())) {
            if (v instanceof TextView && v.isShown() && "Undo".contentEquals(((TextView) v).getText())) {
                while (!v.hasOnClickListeners()) v = (View) v.getParent();
                v.performClick();
                break;
            }
        }
        Shots.settle(800);
        assertTrue(LauncherApp.I.apps.isHidden(mail));
        assertNotNull(says("Mail"));
    }

    @Test
    public void aLineShowsTheWidgetAndThePlusAddsIt() throws Exception {
        a.openWidgetPicker();
        Shots.settle(1200);
        int had = widgets();
        press("Timer");
        assertTrue("only looked at", a.topPane() instanceof WidgetPicker);
        assertEquals(had, widgets());
        pressSaid("Add Timer, 2 by 2");
        assertFalse(a.topPane() instanceof WidgetPicker);
        assertEquals(had + 1, widgets());
    }

    private int widgets() {
        int n = 0;
        for (HomeItem i : a.surface.model.items) if (i.provider != null) n++;
        return n;
    }

    @Test
    public void aPresetTakesTheNameToo() throws Exception {
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
        TimerCard.set(a);
        Shots.settle(800);
        assertNull(says("Start"));
        press("Another length, or a name");
        for (View v : Shots.views(top())) if (v instanceof EditText && String.valueOf(((EditText) v).getHint()).startsWith("Name")) ((EditText) v).setText("Pasta");
        press("5 min");
        assertEquals(PrismTimer.RUNNING, PrismTimer.state());
        assertEquals("Pasta", PrismTimer.name());
        TimerCard.set(a);
        Shots.settle(800);
        press("Cancel Timer");
        assertEquals(PrismTimer.IDLE, PrismTimer.state());
    }
}
