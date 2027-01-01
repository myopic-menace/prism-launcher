package app.personal.launcher;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.IPinItemRequest;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.UserHandle;
import android.view.View;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowLauncherApps;
import org.robolectric.shadows.ShadowToast;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Shortcuts and widgets that other apps add to Home (5.9): tools/screen-shots/shots.sh /tmp/out PinChecks
 * Android's side of it is played by {@link Phone}, which keeps to its rules: an app's list of kept
 * shortcuts is replaced whole, and one that is neither kept nor offered is gone.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-night-xxhdpi", shadows = PinChecks.Phone.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PinChecks {
    private static final int DYNAMIC = 1, PINNED = 2;

    @Implements(LauncherApps.class)
    public static class Phone extends ShadowLauncherApps {
        static final Map<String, ShortcutInfo> has = new LinkedHashMap<String, ShortcutInfo>();
        static final Map<String, Drawable> art = new LinkedHashMap<String, Drawable>();
        static final List<String> opened = new ArrayList<String>();
        static boolean ours = true;
        static int asked;

        static void offer(String pkg, String id, String name, boolean kept, boolean chat, Drawable d) {
            Context c = RuntimeEnvironment.getApplication();
            ShortcutInfo.Builder b = new ShortcutInfo.Builder(c, id).setShortLabel(name)
                    .setIntent(new Intent(Intent.ACTION_VIEW)).setActivity(new ComponentName(pkg, pkg + ".Main"));
            if (chat) b.setCategories(Collections.singleton(ShortcutInfo.SHORTCUT_CATEGORY_CONVERSATION));
            ShortcutInfo si = b.build();
            try {
                Shots.set(si, "mPackageName", pkg);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            si.addFlags(kept ? PINNED : DYNAMIC);
            has.put(pkg + "/" + id, si);
            art.put(id, d);
        }

        static Set<String> kept(String pkg) {
            Set<String> s = new TreeSet<String>();
            for (ShortcutInfo i : has.values()) if (i.getPackage().equals(pkg) && i.isPinned()) s.add(i.getId());
            return s;
        }

        @Implementation
        @Override
        protected boolean hasShortcutHostPermission() {
            return ours;
        }

        @Implementation
        @Override
        protected List<ShortcutInfo> getShortcuts(LauncherApps.ShortcutQuery q, UserHandle u) {
            if (!ours) throw new SecurityException("not the home app");
            asked++;
            try {
                String pkg = (String) get(q, "mPackage");
                List<?> ids = (List<?>) get(q, "mShortcutIds");
                int f = (Integer) get(q, "mQueryFlags");
                List<ShortcutInfo> out = new ArrayList<ShortcutInfo>();
                for (ShortcutInfo s : has.values()) {
                    if (!s.getPackage().equals(pkg) || ids != null && !ids.contains(s.getId())) continue;
                    boolean want = s.isPinned() && (f & LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED) != 0
                            || s.isDynamic() && (f & LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC) != 0;
                    if (want) out.add(s);
                }
                return out;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }

        @Implementation
        @Override
        protected void pinShortcuts(String pkg, List<String> ids, UserHandle u) {
            if (!ours) throw new SecurityException("not the home app");
            for (ShortcutInfo s : new ArrayList<ShortcutInfo>(has.values())) {
                if (!s.getPackage().equals(pkg)) continue;
                if (ids.contains(s.getId())) s.addFlags(PINNED);
                else {
                    s.clearFlags(PINNED);
                    if (!s.isDynamic()) has.remove(pkg + "/" + s.getId());
                }
            }
        }

        @Implementation
        @Override
        protected void startShortcut(String pkg, String id, Rect r, Bundle b, UserHandle u) {
            if (!has.containsKey(pkg + "/" + id)) throw new android.content.ActivityNotFoundException();
            opened.add(pkg + "/" + id);
        }

        @Implementation
        protected Drawable getShortcutIconDrawable(ShortcutInfo s, int density) {
            return art.get(s.getId());
        }

        @Implementation
        protected LauncherApps.PinItemRequest getPinItemRequest(Intent i) {
            return request;
        }
    }

    static LauncherApps.PinItemRequest request;

    /** What a browser or a chat app sends; accepting it is what makes Android keep the shortcut. */
    static final class Ask extends IPinItemRequest.Stub {
        final ShortcutInfo si;
        final AppWidgetProviderInfo widget;
        boolean valid = true;
        int accepted, widgetId = -1;

        Ask(ShortcutInfo si, AppWidgetProviderInfo widget) {
            this.si = si;
            this.widget = widget;
            request = new LauncherApps.PinItemRequest(this, si != null ? 1 : 2);
        }

        @Override public boolean isValid() { return valid; }
        @Override public boolean accept(Bundle b) {
            if (!valid) return false;
            valid = false;
            accepted++;
            if (b != null) widgetId = b.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
            if (si != null) si.addFlags(PINNED);
            return true;
        }
        @Override public ShortcutInfo getShortcutInfo() { return si; }
        @Override public AppWidgetProviderInfo getAppWidgetProviderInfo() { return widget; }
        @Override public Bundle getExtras() { return null; }
    }

    private static final String WEB = "com.example.vanadium", CHAT = "com.example.signal", TUNES = "com.example.music";
    private HomeActivity a;
    private float font;

    @Before
    public void home() throws Exception {
        Shots.appsSeeded = false;
        Phone.has.clear();
        Phone.art.clear();
        Phone.opened.clear();
        Phone.ours = true;
        font = Float.parseFloat(System.getProperty("shots.font", "1"));
        if (font != 1f) RuntimeEnvironment.setFontScale(font);
        Shots.seedApps();
        a = Robolectric.buildActivity(HomeActivity.class).setup().get();
        Shots.bars(a);
        Shots.idle();
        while (Shadows.shadowOf(a.getApplication()).getNextStartedActivity() != null) { }
    }

    static Object get(Object o, String f) throws Exception {
        java.lang.reflect.Field fd = o.getClass().getDeclaredField(f);
        fd.setAccessible(true);
        return fd.get(o);
    }

    /** A site's icon as a browser hands it over: a square picture, or one with a clear background. */
    private static Drawable site(int color, String mark, boolean clear) {
        int n = 432;
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        if (!clear) c.drawColor(color);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(clear ? color : Color.WHITE);
        p.setTextSize(170f);
        p.setTextAlign(Paint.Align.CENTER);
        p.setFakeBoldText(true);
        c.drawText(mark, n / 2f, n / 2f + 60, p);
        return new AdaptiveIconDrawable(new ColorDrawable(Color.WHITE), new BitmapDrawable(RuntimeEnvironment.getApplication().getResources(), b));
    }

    private static Drawable face() {
        int n = 432;
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, n, 0xFF9AC6E8, 0xFF3E6A53, Shader.TileMode.CLAMP));
        c.drawPaint(p);
        p.setShader(null);
        p.setColor(0xFF5A3A28);
        c.drawCircle(n / 2f, n * 0.42f, 74, p);
        p.setColor(0xFFE6B998);
        c.drawCircle(n / 2f, n * 0.46f, 60, p);
        p.setColor(0xFFB5453C);
        c.drawOval(n * 0.27f, n * 0.62f, n * 0.73f, n * 1.1f, p);
        return new AdaptiveIconDrawable(new BitmapDrawable(RuntimeEnvironment.getApplication().getResources(), b), new ColorDrawable(0));
    }

    private static ShortcutInfo info(String pkg, String id) {
        return Phone.has.get(pkg + "/" + id);
    }

    private static TextView says(View root, String text) {
        List<TextView> l = new ArrayList<TextView>();
        Shots.all(root, TextView.class, l);
        for (TextView t : l) if (t.isShown() && t.getText().toString().equals(text)) return t;
        return null;
    }

    private static PinActivity ask() {
        ActivityController<PinActivity> c = Robolectric.buildActivity(PinActivity.class, new Intent(LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT)).setup();
        Shots.settle(1200);
        return c.get();
    }

    private static View box(PinActivity p) {
        return p.getWindow().getDecorView();
    }

    private AppIconView icon(String label) {
        for (HomeItem i : a.surface.model.items) {
            View v = a.surface.viewOf(i);
            if (v instanceof AppIconView && ((AppIconView) v).entry.label.equals(label)) return (AppIconView) v;
        }
        return null;
    }

    private HomeItem pin(String pkg, String id) {
        AppEntry app = LauncherApp.I.apps.find(pkg, pkg + ".Main", 0);
        assertNotNull(app);
        a.surface.pinToHome(Pins.of(app, info(pkg, id)));
        Shots.settle(500);
        HomeItem it = a.surface.model.findApp(Pins.of(app, info(pkg, id)));
        assertNotNull(it);
        return it;
    }

    private static void reload() {
        LauncherApp.I.apps.reload();
        Shots.idle();
    }

    /** "Add to Home screen" in a browser: the box asks, the site gets an icon, a tap opens it. */
    @Test
    public void aSiteFromTheBrowser() throws Exception {
        Phone.offer(WEB, "site-1", "Mountain Weather", false, false, site(0xFF1E6FB8, "W", false));
        Ask q = new Ask(info(WEB, "site-1"), null);
        String before = a.surface.model.snapshot();
        PinActivity p = ask();
        assertNotNull(says(box(p), "Mountain Weather"));
        assertNotNull(says(box(p), "From Vanadium"));
        Shots.save(Shots.shot(box(p), 1233, 2673), "pin-box");
        says(box(p), "Cancel").performClick();
        assertTrue(p.isFinishing());
        assertEquals("nothing changes on Cancel", before, a.surface.model.snapshot());
        assertEquals(0, q.accepted);

        p = ask();
        TextView add = says(box(p), "Add");
        add.performClick();
        add.performClick(); // twice in a hurry
        Shots.settle(800);
        assertEquals(1, q.accepted);
        assertTrue(p.isFinishing());
        assertEquals("Added Mountain Weather to Home", ShadowToast.getTextOfLatestToast());
        AppIconView v = icon("Mountain Weather");
        assertNotNull("on Home at once", v);
        v.performClick();
        Shots.settle(800);
        assertEquals(Arrays.asList(WEB + "/site-1"), Phone.opened);
        assertEquals("opening it doesn't count for the browser", 0, LauncherApp.I.apps.launchCount(LauncherApp.I.apps.find(WEB, WEB + ".Main", 0)));

        new Ask(info(WEB, "site-1"), null);
        p = ask();
        assertNotNull(says(box(p), "Already on Home"));
        assertNull(says(box(p), "Add"));
        says(box(p), "OK").performClick();
        assertTrue(p.isFinishing());
        int n = 0;
        for (HomeItem i : a.surface.model.items) if ("site-1".equals(i.sid)) n++;
        assertEquals(1, n);
    }

    /** A request that has run out, or was never one, closes without a trace. */
    @Test
    public void aStaleRequest() throws Exception {
        request = null;
        assertTrue(ask().isFinishing());
        Phone.offer(WEB, "s", "Old", false, false, site(0xFF884422, "O", false));
        Ask q = new Ask(info(WEB, "s"), null);
        PinActivity p = ask();
        q.valid = false; // the browser was closed while the box was up
        String before = a.surface.model.snapshot();
        says(box(p), "Add").performClick();
        assertTrue(p.isFinishing());
        assertEquals("no icon is left behind", before, a.surface.model.snapshot());
        assertTrue(ShadowToast.getTextOfLatestToast().startsWith("Couldn’t add"));
        // an app Home can't show, as in the private space
        Phone.offer("com.example.secret", "x", "Secret", false, false, site(0, "S", false));
        q = new Ask(info("com.example.secret", "x"), null);
        assertTrue(ask().isFinishing());
        assertEquals(0, q.accepted);
    }

    /** Home closed by Android while the browser is in front: the icon is there when Home comes back. */
    @Test
    public void homeIsNotRunning() throws Exception {
        Phone.offer(WEB, "site-1", "Mountain Weather", false, false, site(0xFF1E6FB8, "W", false));
        HomeActivity was = HomeActivity.I;
        HomeActivity.I = null;
        try {
            new Ask(info(WEB, "site-1"), null);
            says(box(ask()), "Add").performClick();
            Shots.settle(500);
        } finally {
            HomeActivity.I = was;
        }
        a = Robolectric.buildActivity(HomeActivity.class).setup().get();
        Shots.idle();
        assertNotNull(icon("Mountain Weather"));
    }

    /** The plus beside an app's actions, and an app's other kept shortcuts staying kept. */
    @Test
    public void fromTheHoldMenu() throws Exception {
        Phone.offer(TUNES, "run", "Running mix", false, false, site(0xFF8A3FBF, "R", false));
        Phone.offer(TUNES, "sleep", "Sleep sounds and very long rain recordings", false, false, site(0xFF224488, "S", false));
        Phone.offer(TUNES, "elsewhere", "Kept before", true, false, site(0xFF224488, "S", false));
        HomeItem it = a.surface.model.addApp(LauncherApp.I.apps.find(TUNES, TUNES + ".Main", 0));
        a.surface.syncHome(false);
        Shots.settle(500);
        a.surface.onItemLongPress(a.surface.viewOf(it), it);
        Shots.settle(800);
        View d = a.getWindow().getDecorView();
        Shots.save(Shots.shot(d, 1233, 2673), "pin-menu");
        List<Ui.IconButton> plus = new ArrayList<Ui.IconButton>();
        Shots.all(d, Ui.IconButton.class, plus);
        View add = null;
        for (View v : plus) if ("Add Running mix to Home".contentEquals(String.valueOf(v.getContentDescription()))) add = v;
        assertNotNull(add);
        assertTrue("a finger's width", add.getWidth() >= Util.dp(a, 48) && add.getHeight() >= Util.dp(a, 48));
        add.performClick();
        Shots.settle(800);
        assertNotNull(icon("Running mix"));
        assertTrue("the menu's action itself wasn't run", Phone.opened.isEmpty());
        assertEquals(new HashSet<String>(Arrays.asList("run", "elsewhere")), Phone.kept(TUNES));
        pin(TUNES, "sleep");
        assertEquals(3, Phone.kept(TUNES).size());
        assertNotNull("the app itself is still its own icon", icon("Music"));
        // Remove, then Undo: it was never let go
        AppIconView v = icon("Running mix");
        a.surface.removeItem(a.surface.model.findApp(v.entry));
        assertNull(icon("Running mix"));
        assertTrue(Phone.kept(TUNES).contains("run"));
        assertNotNull(says(d, "Removed Running mix from Home"));
        says(d, "Undo").performClick();
        Shots.settle(800);
        assertNotNull(icon("Running mix"));
        assertTrue(Phone.kept(TUNES).contains("run"));
        // Remove for good: only this one is let go
        a.surface.removeItem(a.surface.model.findApp(icon("Running mix").entry));
        Shots.settle(12000);
        assertEquals(new HashSet<String>(Arrays.asList("sleep", "elsewhere")), Phone.kept(TUNES));
    }

    /** In and out of folders, saved and read back, and through a new list of apps. */
    @Test
    public void foldersAndRestarts() throws Exception {
        Phone.offer(WEB, "one", "One", false, false, site(0xFF1E6FB8, "1", false));
        Phone.offer(WEB, "two", "Two", false, false, site(0xFF1E8F58, "2", false));
        HomeItem x = pin(WEB, "one"), y = pin(WEB, "two");
        HomeModel m = a.surface.model;
        HomeItem f = m.dropIntoFolder(x, y);
        assertNotNull(f);
        a.surface.syncHome(false);
        reload();
        m = HomeModel.load(LauncherApp.I.prefs);
        HomeItem g = null;
        for (HomeItem i : m.items) if (i.isFolder()) g = i;
        assertNotNull(g);
        assertEquals("two", g.kids.get(0).sid);
        assertEquals("One", LauncherApp.I.apps.find(g.kids.get(1)).label);
        a.surface.openFolder(f, a.surface.viewOf(f));
        Shots.settle(1200);
        View d = a.getWindow().getDecorView();
        Set<String> open = new TreeSet<String>();
        List<AppIconView> in = new ArrayList<AppIconView>();
        Shots.all(d, AppIconView.class, in);
        for (AppIconView i : in) if (i.entry != null && i.entry.sid != null) open.add(i.entry.label);
        assertEquals(new TreeSet<String>(Arrays.asList("One", "Two")), open);
        Shots.save(Shots.shot(d, 1233, 2673), "pin-folder");
        m.removeFromFolder(g, g.kids.get(0));
        Set<String> left = new TreeSet<String>();
        for (HomeItem i : m.items) if (i.sid != null) left.add(i.sid + " " + i.title);
        assertEquals("both are icons again", new TreeSet<String>(Arrays.asList("one One", "two Two")), left);
    }

    /** The app stops offering it, comes back with another name, or Prism stops being the home app. */
    @Test
    public void whatTheAppDoesLater() throws Exception {
        Phone.offer(CHAT, "sam", "Sam", false, true, face());
        pin(CHAT, "sam");
        Phone.offer(CHAT, "sam", "Sam Lee", true, true, face());
        Pins.changed(LauncherApp.I.apps.launcherApps(), CHAT);
        Shots.settle(4000);
        Shots.idle();
        assertNotNull("its new name shows", icon("Sam Lee"));
        Phone.ours = false;
        reload();
        assertNotNull("another home app for a while: nothing is lost", icon("Sam Lee"));
        Phone.ours = true;
        Phone.has.clear();
        reload();
        AppIconView v = icon("Sam Lee");
        assertNotNull("no longer offered: it keeps its place and name", v);
        v.performClick();
        Shots.settle(800);
        assertNotNull(says(a.getWindow().getDecorView(), "Sam Lee is no longer offered by its app. Hold the icon to remove it"));
        int asked = Phone.asked;
        Pins.changed(LauncherApp.I.apps.launcherApps(), "com.example.mail");
        Shots.settle(4000);
        assertEquals("apps with nothing on Home cost nothing", asked, Phone.asked);
    }

    /** A layout from before 5.9 comes through untouched, and a restored one has its shortcuts kept again. */
    @Test
    public void layoutsCarryOver() throws Exception {
        HomeModel m = a.surface.model;
        List<AppEntry> apps = LauncherApp.I.apps.all();
        for (int i = 0; i < 5; i++) if (m.findApp(apps.get(i)) == null) m.addApp(apps.get(i));
        assertFalse("nothing new is written for plain layouts", m.snapshot().contains("sid"));
        String old = LauncherApp.I.prefs.homeJson();
        int asked = Phone.asked;
        reload();
        assertEquals("nothing is asked of Android", asked, Phone.asked);
        HomeModel again = HomeModel.load(LauncherApp.I.prefs);
        again.save();
        assertEquals(old, LauncherApp.I.prefs.homeJson());

        Phone.offer(WEB, "one", "One", false, false, site(0xFF1E6FB8, "1", false));
        pin(WEB, "one");
        info(WEB, "one").clearFlags(PINNED); // a new phone, or Prism's data restored
        reload();
        assertTrue(Phone.kept(WEB).contains("one"));
    }

    /** A widget another app offers: placed on Home, and the app hears which one it became. */
    @Test
    public void aWidgetFromAnApp() throws Exception {
        AppWidgetProviderInfo w = new AppWidgetProviderInfo();
        w.provider = new ComponentName("com.example.weather", "com.example.weather.Main");
        android.content.pm.ActivityInfo ai = a.getPackageManager().getActivityInfo(w.provider, 0);
        Shots.set(w, "providerInfo", ai);
        w.minWidth = Util.dp(a, 150);
        w.minHeight = Util.dp(a, 80);
        w.label = "Forecast";
        Shadows.shadowOf(AppWidgetManager.getInstance(a)).setAllowedToBindAppWidgets(true);
        Ask q = new Ask(null, w);
        PinActivity p = ask();
        Shots.save(Shots.shot(box(p), 1233, 2673), "pin-widget");
        assertNotNull(says(box(p), "Widget from Weather"));
        says(box(p), "Add").performClick();
        Intent i = Shadows.shadowOf(a.getApplication()).getNextStartedActivity();
        assertEquals(HomeActivity.ACTION_PIN_WIDGET, i.getAction());
        Method on = HomeActivity.class.getDeclaredMethod("onNewIntent", Intent.class);
        on.setAccessible(true);
        on.invoke(a, i);
        Shots.settle(1500);
        // Android asks once whether Prism may show this app's widgets
        assertEquals("not told until it is on Home", 0, q.accepted);
        Intent bind = Shadows.shadowOf(a.getApplication()).getNextStartedActivity();
        assertEquals(AppWidgetManager.ACTION_APPWIDGET_BIND, bind.getAction());
        Method back = HomeActivity.class.getDeclaredMethod("onActivityResult", int.class, int.class, Intent.class);
        back.setAccessible(true);
        java.lang.reflect.Field code = HomeActivity.class.getDeclaredField("REQ_BIND");
        code.setAccessible(true);
        back.invoke(a, code.getInt(null), android.app.Activity.RESULT_OK, null);
        Shots.settle(1500);
        assertEquals(1, q.accepted);
        HomeItem got = null;
        for (HomeItem it : a.surface.model.items) if (it.type == HomeItem.WIDGET) got = it;
        assertNotNull(got);
        assertEquals(got.widgetId, q.widgetId);
        int n = a.surface.model.items.size();
        on.invoke(a, new Intent(HomeActivity.ACTION_PIN_WIDGET)); // from anyone else: nothing
        assertEquals(n, a.surface.model.items.size());
    }

    /** Pictures: sites, a chat and an action beside ordinary apps, on Home and in the dock. */
    @Test
    public void looks() throws Exception {
        Phone.offer(WEB, "w", "Mountain Weather", false, false, site(0xFF1E6FB8, "W", false));
        Phone.offer(WEB, "g", "Garden Forum", false, false, site(0xFF2F8F4E, "gf", true));
        Phone.offer(WEB, "plain", "Library", false, false, new ColorDrawable(0xFFB5453C));
        Phone.offer(CHAT, "sam", "Sam", false, true, face());
        Phone.offer(TUNES, "run", "Running mix", false, false, Shots.glyphIcon(Glyphs.TIMER, 0xFF8A3FBF));
        LauncherApp.I.prefs.putBool("labels", true);
        HomeModel m = a.surface.model;
        List<AppEntry> apps = LauncherApp.I.apps.all();
        for (int i = 0; i < 4; i++) if (m.findApp(apps.get(i)) == null) m.addApp(apps.get(i));
        for (String s : new String[]{WEB + "/w", WEB + "/g", WEB + "/plain", CHAT + "/sam", TUNES + "/run"}) pin(s.split("/")[0], s.split("/")[1]);
        HomeItem dock = pin(CHAT, "sam");
        a.surface.refreshLabels();
        a.surface.syncHome(false);
        Shots.settle(9000); // the last Undo bar goes
        Shots.scene(a);
        View d = a.getWindow().getDecorView();
        Shots.save(Shots.shot(d, 1233, 2673), "pin-home");
        a.surface.onItemLongPress(a.surface.viewOf(dock), dock);
        Shots.settle(800);
        assertNotNull(says(d, "Remove from Home"));
        assertNull("not the app's own actions", says(d, "Uninstall"));
        Shots.save(Shots.shot(d, 1233, 2673), "pin-iconmenu");
        ((View) says(d, "More").getParent()).performClick();
        Shots.settle(800);
        assertNotNull(says(d, "App Info"));
        assertNull("not under More either", says(d, "Uninstall"));
        assertNull(says(d, "Hide App"));
    }
}
