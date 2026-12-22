package app.personal.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.view.MotionEvent;
import android.view.View;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Letter Wave, the Wheel, who gets which drawing, and the 5.3 move: tools/screen-shots/shots.sh /tmp/out DrawerChecks */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DrawerChecks {
    private HomeActivity a;
    private DrawerView d;
    private WheelView wheel;
    private LettersView letters;

    @Before
    public void home() throws Exception {
        Shots.appsSeeded = false;
        Shots.seeded = false;
        Shots.seedApps();
        a = Robolectric.buildActivity(HomeActivity.class).setup().get();
        Shots.bars(a);
        Shots.idle();
        d = a.surface.drawer;
        wheel = Shots.part(a, "wheel", WheelView.class);
        letters = Shots.part(a, "letters", LettersView.class);
    }

    private void open(boolean wheelView) {
        LauncherApp.I.prefs.setDrawerWheel(wheelView);
        d.reload();
        a.surface.openDrawer();
        Shots.idle();
        lay();
    }

    private void lay() {
        Shots.shot(a.getWindow().getDecorView(), 1233, 2673);
    }

    /** Puts a finger on (or moves it to) a letter's own place in the column. */
    private void finger(int action, char c) throws Exception {
        Field top = LettersView.class.getDeclaredField("top"), cell = LettersView.class.getDeclaredField("cell"), hash = LettersView.class.getDeclaredField("hash");
        top.setAccessible(true);
        cell.setAccessible(true);
        hash.setAccessible(true);
        int[] at = new int[2];
        letters.getLocationInWindow(at);
        int slot = (c == '#' ? 0 : c - 'A' + 1) - (hash.getBoolean(letters) ? 0 : 1);
        float y = at[1] + top.getFloat(letters) + (slot + 0.5f) * cell.getFloat(letters);
        long t = android.os.SystemClock.uptimeMillis();
        a.getWindow().getDecorView().dispatchTouchEvent(MotionEvent.obtain(t, t, action, at[0] + letters.getWidth() * 0.65f, y, 0));
    }

    @Test
    public void newInstallAndUpdateGetTheNewLook() {
        Prefs p = LauncherApp.I.prefs;
        assertEquals(IconStore.LOOK_TWOTONE, p.glassLook());
        assertEquals(Prefs.DOCK_OUTLINE, p.dockStyle());
        assertEquals(Prefs.DRAWER_WAVE, p.drawerMode());
        // an earlier choice moves once, and what is chosen after that stays
        p.edit().remove("twotone_53").putInt("glass_look", IconStore.LOOK_CHROME).putInt("dock_style", Prefs.DOCK_HIDDEN)
                .putInt("drawer_mode", Prefs.DRAWER_ALPHA).putInt("drawer_cols", 5).commit();
        Context c = RuntimeEnvironment.getApplication();
        Prefs again = new Prefs(c);
        assertEquals(IconStore.LOOK_TWOTONE, again.glassLook());
        assertEquals(Prefs.DOCK_OUTLINE, again.dockStyle());
        assertEquals(Prefs.DRAWER_WAVE, again.drawerMode());
        assertEquals("other settings are left alone", 5, again.drawerColumns());
        again.setGlassLook(IconStore.LOOK_DUSKFALL);
        again.putInt("dock_style", Prefs.DOCK_PANEL);
        again.setDrawerMode(Prefs.DRAWER_CHIPS);
        again = new Prefs(c);
        assertEquals(IconStore.LOOK_DUSKFALL, again.glassLook());
        assertEquals(Prefs.DOCK_PANEL, again.dockStyle());
        assertEquals(Prefs.DRAWER_CHIPS, again.drawerMode());
    }

    @Test
    public void lettersPickAppsInTheGrid() throws Exception {
        open(false);
        finger(MotionEvent.ACTION_DOWN, 'M');
        Shots.idle();
        assertEquals('M', letters.chosen());
        Ui.FlowGrid g = Shots.part(a, "mainGrid", Ui.FlowGrid.class);
        for (int i = 0; i < g.getChildCount(); i++) {
            AppIconView v = (AppIconView) g.getChildAt(i);
            assertEquals(v.entry.label, v.entry.label.startsWith("M") ? 1f : 0.28f, v.getAlpha(), 0.01f);
        }
        // a downward slide stays with the letters: it must not start closing the drawer
        finger(MotionEvent.ACTION_MOVE, 'V');
        Shots.idle();
        assertEquals('V', letters.chosen());
        assertTrue(a.surface.overlayOpen());
        // no app starts with X or Y or Z: the finger skips to the nearest letter in use
        finger(MotionEvent.ACTION_MOVE, 'Z');
        assertEquals('W', letters.chosen());
        finger(MotionEvent.ACTION_UP, 'Z');
        Shots.idle();
        assertEquals("cleared a while after the finger lifts", 0, letters.chosen());
        for (int i = 0; i < g.getChildCount(); i++) assertEquals(1f, g.getChildAt(i).getAlpha(), 0.01f);
        assertEquals(1f, part(a.surface, "drawerP"), 0f);
    }

    private static float part(Object o, String f) throws Exception {
        Field x = o.getClass().getDeclaredField(f);
        x.setAccessible(true);
        return x.getFloat(o);
    }

    @Test
    public void lettersAndWheelMoveTogether() throws Exception {
        open(true);
        assertEquals(View.VISIBLE, wheel.getVisibility());
        finger(MotionEvent.ACTION_DOWN, 'P');
        Shots.idle();
        assertEquals("the first app under P", "Phone", wheel.at(wheel.current()).label);
        finger(MotionEvent.ACTION_UP, 'P');
        wheel.spin(wheel.firstOf('W'), false);
        Shots.idle();
        assertEquals("turning the wheel moves the letters", 'W', letters.chosen());
        // a flick down past the start rests on the first app
        wheel.spin(-5, false);
        Shots.idle();
        assertEquals(0, wheel.current());
        assertTrue(d.atTop());
    }

    @Test
    public void switchingViewsIsRemembered() {
        open(false);
        assertEquals(View.GONE, wheel.getVisibility());
        assertTrue(Shots.tapDesc(d, "Show as Wheel"));
        Shots.idle();
        assertEquals(View.VISIBLE, wheel.getVisibility());
        assertTrue(LauncherApp.I.prefs.drawerWheel());
        assertTrue(Shots.tapDesc(d, "Show as Letter Wave"));
        Shots.idle();
        assertEquals(View.GONE, wheel.getVisibility());
        assertFalse(LauncherApp.I.prefs.drawerWheel());
    }

    @Test
    public void searchTurnsTheWheelAndFindsHiddenApps() throws Exception {
        java.util.Set<String> h = new java.util.HashSet<String>();
        for (AppEntry e : LauncherApp.I.apps.all()) if (e.label.equals("Wallet")) h.add(e.key());
        LauncherApp.I.prefs.setHidden(h);
        d.reload();
        open(true);
        android.widget.EditText f = Shots.part(a, "field", android.widget.EditText.class);
        f.setText("mai");
        Shots.idle();
        assertEquals("Mail", wheel.at(wheel.current()).label);
        // a hidden app isn't on the wheel, so its result shows in the list
        f.setText("wallet");
        Shots.idle();
        assertEquals(View.GONE, wheel.getVisibility());
        f.setText("");
        Shots.idle();
        assertEquals(View.VISIBLE, wheel.getVisibility());
        for (int i = 0; i < wheel.count(); i++) assertFalse("Wallet".equals(wheel.at(i).label));
    }

    @Test
    public void digitsAndOtherScriptsShareTheHash() {
        assertEquals('#', LettersView.letterOf("1Password"));
        assertEquals('#', LettersView.letterOf("Яндекс"));
        assertEquals('#', LettersView.letterOf(""));
        assertEquals('E', LettersView.letterOf(" Écran"));
    }

    @Test
    public void olderLayoutsStillWork() {
        for (int m : new int[]{Prefs.DRAWER_CHIPS, Prefs.DRAWER_CATEGORIES, Prefs.DRAWER_ALPHA, Prefs.DRAWER_WAVE}) {
            LauncherApp.I.prefs.setDrawerMode(m);
            d.reload();
            open(false);
            assertEquals(m == Prefs.DRAWER_WAVE ? View.VISIBLE : View.GONE, letters.getVisibility());
            List<AppIconView> icons = new ArrayList<AppIconView>();
            Shots.all(d.getChildAt(1), AppIconView.class, icons);
            int shown = 0;
            for (AppIconView v : icons) if (v.entry != null && !inWheel(v)) shown++;
            assertEquals(LauncherApp.I.apps.visible().size(), shown);
            a.surface.closeDrawer();
            Shots.idle();
        }
    }

    private boolean inWheel(View v) {
        for (android.view.ViewParent p = v.getParent(); p != null; p = p.getParent()) if (p == wheel) return true;
        return false;
    }

    // ---------------------------------------------------------------- wallpapers

    @Test
    public void frostFollowsTheWallpaper() {
        assertTrue("no frost over someone else's wallpaper", Frost.get(a, Frost.PANEL) == null);
        LauncherApp.I.prefs.setSceneOn(true);
        for (int s = 0; s < Scenes.NAMES.length; s++) {
            LauncherApp.I.prefs.setScene(s);
            assertTrue(Scenes.shader(a, s).contains("void main()"));
            assertEquals(412, Scenes.still(a, s).getWidth());
            android.graphics.Bitmap b = Frost.get(a, Frost.DRAWER);
            assertTrue("kept, not made again", b == Frost.get(a, Frost.DRAWER));
            assertEquals(206, b.getWidth());
        }
        // the system says another wallpaper is set: back to plain glass
        assertTrue(Scenes.check(a));
        assertFalse(Scenes.active());
        assertTrue(Frost.get(a, Frost.PANEL) == null);
    }

    @Test
    public void firstWallpaperAsksAndroidThenSwitchesAtOnce() {
        org.robolectric.shadows.ShadowActivity sh = org.robolectric.Shadows.shadowOf(a);
        while (sh.getNextStartedActivity() != null) { }
        assertFalse(WallpaperSheet.pick(a, Scenes.FAN));
        assertTrue("Android's own screen opens", sh.getNextStartedActivity() != null);
        LauncherApp.I.prefs.setSceneOn(true);
        assertTrue(WallpaperSheet.pick(a, Scenes.AURORA));
        assertEquals(Scenes.AURORA, Scenes.current());
        assertTrue(sh.getNextStartedActivity() == null);
    }

    // ---------------------------------------------------------------- who gets which drawing

    private static AppEntry app(String label, String pkg) throws Exception {
        AppEntry e = Shots.entry(label, 0);
        ComponentName cn = new ComponentName(pkg, pkg + ".Main");
        Shots.set(e, "cn", cn);
        Shots.set(e, "pkg", pkg);
        Shots.set(e, "componentKey", cn.flattenToShortString() + "|0");
        return e;
    }

    @Test
    public void eachDrawingGoesToOneApp() throws Exception {
        List<AppEntry> l = new ArrayList<AppEntry>();
        AppEntry lumen = app("Lumen", "com.ev.lumen"), fire = app("Firefox", "org.mozilla.firefox"), van = app("Vanadium", "app.vanadium.browser"),
                other = app("Something", "org.example.something");
        l.add(fire);
        l.add(lumen);
        l.add(other);
        l.add(van);
        Context c = RuntimeEnvironment.getApplication();
        IconDrawings.assign(c, l);
        assertEquals(TwoTone.LUMEN, IconDrawings.of(lumen));
        assertEquals(TwoTone.BROWSER, IconDrawings.of(van));
        assertEquals("the second browser keeps its own glyph", -1, IconDrawings.of(fire));
        assertEquals(-1, IconDrawings.of(other));
        // picked by hand, it moves over
        Customize.setDrawing(fire, TwoTone.BROWSER);
        IconDrawings.assign(c, l);
        assertEquals(TwoTone.BROWSER, IconDrawings.of(fire));
        assertEquals(-1, IconDrawings.of(van));
        Customize.setDrawing(lumen, Customize.DRAWING_NONE);
        assertEquals(-1, IconDrawings.of(lumen));
        assertTrue(Customize.isCustomized(lumen));
        Customize.reset(c, lumen);
        IconDrawings.assign(c, l);
        assertEquals(TwoTone.LUMEN, IconDrawings.of(lumen));
    }

    private static boolean hasIcon(View v, String label) throws Exception {
        if (v instanceof AppIconView) {
            Field f = AppIconView.class.getDeclaredField("label");
            f.setAccessible(true);
            return label.equals(f.get(v));
        }
        if (v instanceof android.view.ViewGroup) for (int i = 0; i < ((android.view.ViewGroup) v).getChildCount(); i++) {
            if (hasIcon(((android.view.ViewGroup) v).getChildAt(i), label)) return true;
        }
        return false;
    }

    /** With no categories, an eye in the search bar shows the hidden apps and brings the rest back. */
    @Test
    public void eyeShowsHiddenApps() throws Exception {
        Shots.open_drawerbar(a);
        Shots.idle();
        View drawer = a.surface.drawer;
        assertFalse("no pills", Shots.tap(drawer, "Hidden Apps"));
        assertTrue("every app first", "Show hidden apps".contentEquals(Shots.eye(drawer).getContentDescription()));
        String hidden = LauncherApp.I.apps.hiddenApps().get(0).label, shown = LauncherApp.I.apps.visible().get(0).label;
        assertFalse(hasIcon(drawer, hidden));
        Shots.eye(drawer).performClick();
        Shots.idle();
        assertTrue(hasIcon(drawer, hidden));
        assertFalse(hasIcon(drawer, shown));
        Shots.eye(drawer).performClick();
        Shots.idle();
        assertTrue(hasIcon(drawer, shown));
        // nothing hidden: nothing to show, so no eye
        LauncherApp.I.prefs.setHidden(new java.util.HashSet<String>());
        a.surface.drawer.reload();
        Shots.idle();
        assertTrue(Shots.eye(drawer) == null);
        // categories bring the pills back, with Hidden Apps among them
        java.util.Set<String> h = new java.util.HashSet<String>();
        h.add(LauncherApp.I.apps.all().get(3).key());
        LauncherApp.I.prefs.setHidden(h);
        LauncherApp.I.prefs.putBool("drawer_categories", true);
        a.surface.drawer.reload();
        Shots.idle();
        assertTrue(Shots.eye(drawer) == null);
        assertTrue(Shots.tap(drawer, "Hidden Apps"));
    }

    /** However Hidden Apps is left, the drawer's next visit starts with every app. */
    @Test
    public void hiddenAppsLastOneVisit() throws Exception {
        Shots.open_drawerbar(a);
        Shots.idle();
        View drawer = a.surface.drawer;
        String hidden = LauncherApp.I.apps.hiddenApps().get(0).label;
        for (int way = 0; way < 4; way++) {
            Shots.eye(drawer).performClick();
            Shots.idle();
            assertTrue(hasIcon(drawer, hidden));
            if (way == 0) assertTrue(a.surface.onBack());
            else if (way == 1) a.surface.goHome();
            else if (way == 2) a.surface.onLeave(); // an app opened, or the screen went off
            else a.surface.closeDrawer(); // opened again below before it finishes closing
            if (way < 3) Shots.idle();
            if (way != 2) a.surface.openDrawer();
            Shots.idle();
            assertEquals(1f, part(a.surface, "drawerP"), 0f);
            assertFalse("way " + way, hasIcon(drawer, hidden));
            assertTrue("Show hidden apps".contentEquals(Shots.eye(drawer).getContentDescription()));
        }
    }
}
