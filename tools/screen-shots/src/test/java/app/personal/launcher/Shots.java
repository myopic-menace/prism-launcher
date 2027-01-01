package app.personal.launcher;

import android.content.Context;
import android.content.ComponentName;
import android.content.res.Resources;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.View;
import android.view.ViewGroup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/* Run by tools/screen-shots/shots.sh. Draws Prism's icon looks and screens to PNGs on a computer, with made-up apps
   (fake LauncherApps entries) and feed articles. Network pictures fail to load (no network in the test); that is expected. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Shots {
    /** SIZE=320x640 is a small phone, in dp; Everett's is the usual 411x891. */
    private static final String SIZE = System.getenv("SIZE") == null ? "411x891" : System.getenv("SIZE");
    static final int W = Integer.parseInt(SIZE.split("x")[0]) * 3, H = Integer.parseInt(SIZE.split("x")[1]) * 3;

    /** Before Home is built: the phone is this large. */
    static void size() {
        if (!SIZE.equals("411x891")) RuntimeEnvironment.setQualifiers("+w" + W / 3 + "dp-h" + H / 3 + "dp");
    }

    static File out() { File f = new File(System.getProperty("shots.out")); f.mkdirs(); return f; }

    static void save(Bitmap b, String name) throws Exception {
        FileOutputStream o = new FileOutputStream(new File(out(), name + ".png"));
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
    }

    static void set(Object o, String f, Object v) throws Exception {
        Class<?> k = o.getClass();
        while (k != null) {
            try {
                Field fd = k.getDeclaredField(f);
                fd.setAccessible(true);
                fd.set(o, v);
                return;
            } catch (NoSuchFieldException e) { k = k.getSuperclass(); }
        }
        throw new NoSuchFieldException(f);
    }

    static AppEntry entry(String label, int cat) throws Exception {
        Field uf = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        uf.setAccessible(true);
        sun.misc.Unsafe u = (sun.misc.Unsafe) uf.get(null);
        AppEntry e = (AppEntry) u.allocateInstance(AppEntry.class);
        ComponentName cn = new ComponentName("shot." + label.toLowerCase(), "shot.Main");
        set(e, "cn", cn); set(e, "pkg", cn.getPackageName()); set(e, "cls", "shot.Main");
        set(e, "label", label); set(e, "origLabel", label); set(e, "category", cat);
        set(e, "key", cn.getPackageName() + "|0"); set(e, "componentKey", cn.flattenToShortString() + "|0");
        set(e, "matchKey", label.toLowerCase()); set(e, "initials", label.substring(0, 1).toLowerCase());
        set(e, "stamp", "1"); set(e, "badgeKey", cn.getPackageName());
        return e;
    }

    static boolean FILLED;
    static Drawable glyphIcon(int glyph, int bg) {
        int n = 432; // 108dp at 4px
        Bitmap fg = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(fg);
        Glyphs.draw(c, glyph, n / 2f, n / 2f, n * 0.42f, 0xFFFFFFFF, FILLED);
        Bitmap mono = fg.copy(Bitmap.Config.ARGB_8888, true);
        Resources r = RuntimeEnvironment.getApplication().getResources();
        return new AdaptiveIconDrawable(new ColorDrawable(bg), new BitmapDrawable(r, fg), new BitmapDrawable(r, mono));
    }

    @Test
    public void icons() throws Exception {
        IconStore ic = LauncherApp.I.icons;
        int[] glyphs = {Glyphs.PHONE, Glyphs.MESSAGE, Glyphs.CLOCK, Glyphs.BELL, Glyphs.NOTE, Glyphs.RSS, Glyphs.SEARCH, Glyphs.BOOKMARK};
        String[] names = {"Phone", "Messages", "Clock", "Alerts", "Notes", "Reader", "Search", "Saved"};
        int s = 168, gap = 36, pad = 40, labelW = 300;
        int[] looks = FILLED ? new int[]{IconStore.LOOK_SKYGLASS, IconStore.LOOK_FLOAT_GLASS} : IconStore.LOOK_ORDER;
        int W = labelW + pad + glyphs.length * (s + gap), H = pad * 2 + looks.length * (s + gap);
        Bitmap sheet = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas sc = new Canvas(sheet);
        // a wallpaper-ish backdrop: deep blue with a teal and a purple glow
        Paint bgp = new Paint();
        bgp.setShader(new LinearGradient(0, 0, W, H, 0xFF0B1638, 0xFF1A0F2E, Shader.TileMode.CLAMP));
        sc.drawRect(0, 0, W, H, bgp);
        Paint gl = new Paint(Paint.ANTI_ALIAS_FLAG);
        gl.setShader(new RadialGradient(W * 0.8f, H * 0.2f, W * 0.4f, 0x5530A0A0, 0x0030A0A0, Shader.TileMode.CLAMP));
        sc.drawRect(0, 0, W, H, gl);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG); tp.setColor(0xFFFFFFFF); tp.setTextSize(30f);
        Method probe = IconStore.class.getDeclaredMethod("probe", Drawable.class, int.class);
        probe.setAccessible(true);
        Class<?> srcK = Class.forName("app.personal.launcher.IconStore$Src");
        Method draw = IconStore.class.getDeclaredMethod("drawSmoked", Canvas.class, Drawable.class, srcK, AppEntry.class, int.class);
        draw.setAccessible(true);
        Field lo = IconStore.class.getDeclaredField("lookOverride"); lo.setAccessible(true);
        for (int li = 0; li < looks.length; li++) {
            lo.setInt(ic, looks[li]);
            int y = pad + li * (s + gap);
            sc.drawText(IconStore.LOOK_NAMES[looks[li]], pad, y + s / 2f + 10, tp);
            for (int gi = 0; gi < glyphs.length; gi++) {
                Drawable d = glyphIcon(glyphs[gi], 0xFF3060C0);
                Object src = probe.invoke(ic, d, s);
                Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
                draw.invoke(ic, new Canvas(b), d, src, entry(names[gi], gi % 9), s);
                sc.drawBitmap(b, labelW + gi * (s + gap), y, null);
            }
        }
        save(sheet, FILLED ? "icon-looks-filled" : "icon-looks");
        if (!FILLED) { FILLED = true; icons(); }
    }

    static Bitmap shot(View v, int w, int h) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        v.draw(c); // a first frame, as a phone draws many: views settle what they set up while drawing
        c.drawColor(0xFF000000, android.graphics.PorterDuff.Mode.SRC);
        if (Scenes.active()) wall(c, w);
        scrollClips(v, 1);
        v.draw(c);
        scrollClips(v, -1);
        return b;
    }

    /** SCENE=0 to 3: Home over one of Prism's wallpapers, as if it were set (SCENE_ART=folder has sharper pictures). */
    static void scene(HomeActivity a) {
        String s = System.getenv("SCENE");
        if (s == null || s.isEmpty()) return;
        LauncherApp.I.prefs.setScene(Integer.parseInt(s));
        LauncherApp.I.prefs.setSceneOn(true);
        a.wallpaperChanged();
    }

    private static void wall(Canvas c, int w) {
        Bitmap b = Scenes.still(LauncherApp.I, Scenes.current());
        String dir = System.getenv("SCENE_ART");
        if (dir != null) {
            try {
                byte[] f = java.nio.file.Files.readAllBytes(new File(dir, Scenes.current() + ".png").toPath());
                b = android.graphics.BitmapFactory.decodeByteArray(f, 0, f.length);
            } catch (Exception ignored) {
            }
        }
        c.drawBitmap(b, null, new android.graphics.RectF(0, 0, w, b.getHeight() * w / (float) b.getWidth()), new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
    }

    /**
     * Drawing to a bitmap applies a view's clip bounds after its scroll offset (a phone applies them
     * before), so a scrolled list would be cut off. Moves each clip along with its scroll for the picture.
     */
    static void scrollClips(View v, int dir) {
        Rect r = v.getClipBounds();
        if (r != null && (v.getScrollX() != 0 || v.getScrollY() != 0)) {
            r.offset(dir * v.getScrollX(), dir * v.getScrollY());
            v.setClipBounds(r);
        }
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) scrollClips(((ViewGroup) v).getChildAt(i), dir);
    }

    static boolean seeded;

    static void seedFeed() {
        if (seeded) return;
        seeded = true;
        FeedDb db = LauncherApp.I.feedDb;
        long f = db.addFeed("https://example.com/feed", "The Verge", "https://example.com", "Tech", null);
        long g = db.addFeed("https://example.org/feed", "Ars Technica", "https://example.org", "Tech", null);
        String[] t = {"Google's new Pixel update brings a calmer lock screen and smarter widgets",
            "The quiet return of the RSS reader, and why it matters now",
            "A first look at Android 17's redesigned quick settings",
            "Why your phone battery drains faster in the cold",
            "Ten small apps that make a big difference"};
        String body = "<p>" + "The update arrives this week for most phones, and it is mostly about calm: fewer colours, softer glass and text that is easier to read in the dark. ".repeat(3) + "</p><p>" + "Settings are shorter too, and most of the old switches have moved into one place. ".repeat(4) + "</p>";
        for (int i = 0; i < t.length; i++) {
            java.util.List<Article> l = new java.util.ArrayList<Article>();
            Article a = new Article();
            a.guid = "g" + i; a.link = "https://example.com/a" + i; a.title = t[i];
            a.summary = "A short summary of the story for the card."; a.content = body; a.author = "Sam Lee";
            a.published = System.currentTimeMillis() - (i + 1) * 3600_000L * 3;
            a.image = i % 2 == 0 ? "https://example.com/i" + i + ".jpg" : null;
            l.add(a);
            db.insertArticles(i % 2 == 0 ? f : g, l);
        }
        java.util.List<Article> all = db.articles(FeedDb.UNREAD, 0, null, null, 50);
        if (all.size() > 3) { db.setRead(all.get(3).id, true); db.setRead(all.get(4).id, true); }
    }

    /** An icon from a picture: adaptive (its 66 dp safe area holds the picture) or plain. */
    static Drawable pictureIcon(java.io.File file, String kind, int bg) throws Exception {
        byte[] raw = java.nio.file.Files.readAllBytes(file.toPath());
        Bitmap b = android.graphics.BitmapFactory.decodeByteArray(raw, 0, raw.length);
        Resources r = RuntimeEnvironment.getApplication().getResources();
        if (!kind.equals("a") && !kind.equals("m")) return new BitmapDrawable(r, b);
        int n = 432;
        Bitmap fg = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        new Canvas(fg).drawBitmap(b, null, new Rect(72, 72, n - 72, n - 72), new Paint(Paint.FILTER_BITMAP_FLAG));
        Drawable d = new BitmapDrawable(r, fg);
        return kind.equals("a") ? new AdaptiveIconDrawable(new ColorDrawable(bg), d)
                : new AdaptiveIconDrawable(new ColorDrawable(bg), d, new BitmapDrawable(r, fg.copy(Bitmap.Config.ARGB_8888, true)));
    }

    static void install(Context ctx, java.lang.reflect.Constructor<android.content.pm.LauncherActivityInfo> k, String name, String pkg, Drawable d) throws Exception {
        android.content.pm.LauncherApps la = ctx.getSystemService(android.content.pm.LauncherApps.class);
        android.content.pm.PackageManager pm = ctx.getPackageManager();
        android.os.UserHandle me = android.os.Process.myUserHandle();
        android.content.pm.ApplicationInfo ap = new android.content.pm.ApplicationInfo();
        ap.packageName = pkg; ap.sourceDir = "/data/app/" + pkg; ap.publicSourceDir = ap.sourceDir;
        ap.flags = android.content.pm.ApplicationInfo.FLAG_INSTALLED; ap.enabled = true;
        android.content.pm.ActivityInfo ai = new android.content.pm.ActivityInfo();
        ai.packageName = pkg; ai.name = pkg + ".Main"; ai.applicationInfo = ap; ai.nonLocalizedLabel = name; ai.enabled = true; ai.exported = true;
        android.content.pm.PackageInfo pi = new android.content.pm.PackageInfo();
        pi.packageName = pkg; pi.applicationInfo = ap; pi.activities = new android.content.pm.ActivityInfo[]{ai};
        Shadows.shadowOf(pm).installPackage(pi);
        Shadows.shadowOf(pm).setUnbadgedApplicationIcon(pkg, d);
        Shadows.shadowOf(pm).setApplicationIcon(pkg, d);
        Shadows.shadowOf(pm).addActivityIcon(new ComponentName(pkg, ai.name), d);
        android.content.pm.LauncherActivityInfoInternal in = new android.content.pm.LauncherActivityInfoInternal(ai, null, me, false);
        Shadows.shadowOf(la).addActivity(me, k.newInstance(ctx, in));
    }

    /** Every app's icon in the look in use (Two-tone's three forms side by side with APPS set), to look over in one picture. */
    @Test
    public void sheet() throws Exception {
        seedApps();
        java.util.List<AppEntry> l = LauncherApp.I.apps.all();
        IconStore ic = LauncherApp.I.icons;
        int s = ic.sizePx, cols = 9, cw = s + 10, ch = s + 44, form = 0;
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG); tp.setColor(0xFFFFFFFF); tp.setTextSize(24f); tp.setTextAlign(Paint.Align.CENTER);
        for (String name : new String[]{"sheet-home", "sheet-drawer", "sheet-bare"}) {
            Bitmap b = Bitmap.createBitmap(cols * cw, (l.size() + cols - 1) / cols * ch, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            c.drawColor(0xFF141B33);
            for (int i = 0; i < l.size(); i++) {
                float x = i % cols * cw, y = i / cols * ch;
                c.drawBitmap(ic.get(l.get(i), Prefs.ICON_GLASS, form), x + 5, y, null);
                c.drawText(l.get(i).label, x + cw / 2f, y + s + 20, tp);
            }
            save(b, name);
            form++;
        }
    }

    static boolean appsSeeded;

    static void seedApps() throws Exception {
        if (appsSeeded) return;
        appsSeeded = true;
        Context ctx = RuntimeEnvironment.getApplication();
        android.content.pm.LauncherApps la = ctx.getSystemService(android.content.pm.LauncherApps.class);
        android.content.pm.PackageManager pm = ctx.getPackageManager();
        android.os.UserHandle me = android.os.Process.myUserHandle();
        String[] names = {"Phone", "Messages", "Camera", "Photos", "Clock", "Calendar", "Maps", "Music", "Files", "Notes",
            "Weather", "Reader", "Mail", "Browser", "Wallet", "Settings", "Lumen", "Folio", "Signal", "Podcasts", "Vanadium"};
        int[] gl = {Glyphs.PHONE, Glyphs.MESSAGE, Glyphs.WALLPAPER, Glyphs.GRID, Glyphs.CLOCK, Glyphs.PAGE, Glyphs.PIN, Glyphs.BELL,
            Glyphs.LIST, Glyphs.NOTE, Glyphs.BOLT, Glyphs.RSS, Glyphs.MESSAGE, Glyphs.SEARCH, Glyphs.BOOKMARK, Glyphs.SLIDERS,
            Glyphs.TIMER, Glyphs.TEXT, Glyphs.MESSAGE, Glyphs.STACK, Glyphs.SEARCH};
        java.lang.reflect.Constructor<android.content.pm.LauncherActivityInfo> k = android.content.pm.LauncherActivityInfo.class
            .getDeclaredConstructor(Context.class, android.content.pm.LauncherActivityInfoInternal.class);
        k.setAccessible(true);
        // APPS=folder: a longer, more varied list from apps.txt, one app a line: name|package|picture.png|kind|#background,
        // kind a (adaptive icon: the picture is its foreground), m (the same with a monochrome layer), or anything else (an old plain icon)
        String dir = System.getenv("APPS");
        if (dir != null && dir.length() > 0) {
            for (String line : new String(java.nio.file.Files.readAllBytes(new java.io.File(dir, "apps.txt").toPath()), "UTF-8").split("\n")) {
                String[] p = line.trim().split("\\|");
                if (p.length < 5) continue;
                install(ctx, k, p[0], p[1], pictureIcon(new java.io.File(dir, p[2]), p[3], Color.parseColor(p[4])));
            }
        } else for (int i = 0; i < names.length; i++) {
            install(ctx, k, names[i], "com.example." + names[i].toLowerCase(), glyphIcon(gl[i], 0xFF2A5BD7));
        }
        LauncherApp.I.apps.reload();
        for (int i = 0; i < 80; i++) { Thread.sleep(25); ShadowLooper.idleMainLooper(100, java.util.concurrent.TimeUnit.MILLISECONDS); }
        System.out.println("SHOT apps " + LauncherApp.I.apps.all().size() + " profiles " + la.getProfiles() + " list " + la.getActivityList(null, me).size());
    }

    /** A private-space copy of an app takes the main profile's glyph style and icon unless it has its own. */
    @Test
    public void twins() throws Exception {
        AppEntry main = entry("Vanadium", 0);
        AppEntry priv = entry("Vanadium", 0);
        set(priv, "componentKey", "shot.vanadium/shot.Main|11"); set(priv, "isPrivate", true);
        Customize.setGlyphStyle(main, IconStore.STYLE_DETAIL);
        int got = Customize.glyphStyle(priv);
        Customize.setGlyphStyle(priv, IconStore.STYLE_OUTLINE);
        int own = Customize.glyphStyle(priv), still = Customize.glyphStyle(main);
        System.out.println("SHOT twins private=" + got + " ownAfterSet=" + own + " main=" + still);
        org.junit.Assert.assertEquals(IconStore.STYLE_DETAIL, got);
        org.junit.Assert.assertEquals(IconStore.STYLE_OUTLINE, own);
        org.junit.Assert.assertEquals(IconStore.STYLE_DETAIL, still);
    }

    /** Lets waiting work on the main thread and the background threads finish, without the animations' full length. */
    static void settle(int ms) {
        for (; ms > 0; ms -= 100) {
            try { Thread.sleep(5); } catch (InterruptedException e) { }
            ShadowLooper.idleMainLooper(100, java.util.concurrent.TimeUnit.MILLISECONDS);
        }
    }

    static void idle() {
        // long enough for Duskfall's 0.48s travel and 0.9s entrances (plus their stagger) to finish
        for (int i = 0; i < 45; i++) {
            try { Thread.sleep(30); } catch (InterruptedException e) { }
            ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS);
        }
    }

    @Test
    public void screens() throws Exception {
        seedFeed();
        seedApps();
        int w = W, h = H;
        float font = Float.parseFloat(System.getProperty("shots.font", "1"));
        size();
        if (font != 1f) RuntimeEnvironment.setFontScale(font);
        String which = System.getProperty("shots.screens", "settings");
        for (String s : which.split(",")) {
            try {
                HomeActivity a = Robolectric.buildActivity(HomeActivity.class).setup().get();
                bars(a);
                idle();
                scene(a);
                idle();
                shotRoot = null;
                if (!s.equals("home")) Shots.class.getDeclaredMethod("open_" + s, HomeActivity.class).invoke(null, a);
                idle();
                save(shot(shotRoot != null ? shotRoot : a.getWindow().getDecorView(), w, h), s);
            } catch (Throwable t) {
                System.out.println("SHOT FAIL " + s + ": " + t);
                t.printStackTrace(System.out);
            }
        }
    }

    /** Another window's root to draw instead of Home (the quick note box is its own activity). */
    static View shotRoot;

    /** The phone's status bar and gesture bar (Robolectric has none), so what sits against them is drawn where it will be. */
    static void bars(HomeActivity a) throws Exception {
        a.insetTop = Util.dp(a, 44);
        a.insetBottom = Util.dp(a, 24);
        a.hud.setInsets(a.insetBottom);
        Method m = HomeActivity.class.getDeclaredMethod("dispatchInsets");
        m.setAccessible(true);
        m.invoke(a);
    }

    static void open_settings(HomeActivity a) { a.openSettings(); }
    static void open_icons(HomeActivity a) { a.openSettingsAt("Icons"); }
    static void open_drawerset(HomeActivity a) { a.openSettingsAt("App drawer"); }
    static void open_homeset(HomeActivity a) { a.openSettingsAt("Home screen"); }
    static void open_clock(HomeActivity a) { a.surface.addPrismWidget("clock"); a.surface.addPrismWidget("note"); }
    static void open_drawer(HomeActivity a) { a.surface.openDrawer(); }
    static void open_colours(HomeActivity a) { a.pushPane(new ColoursPane(a)); }
    static void open_drawerchips(HomeActivity a) {
        LauncherApp.I.prefs.putBool("drawer_categories", true);
        java.util.Set<String> h = new java.util.HashSet<String>();
        h.add(LauncherApp.I.apps.all().get(3).key());
        LauncherApp.I.prefs.setHidden(h);
        a.surface.drawer.reload();
        a.surface.openDrawer();
    }
    /** The drawer showing the Hidden Apps chip (tapped once the drawer is open). */
    static void open_hidden(final HomeActivity a) throws Exception {
        java.util.Set<String> h = new java.util.HashSet<String>();
        for (int i = 3; i < 9; i++) h.add(LauncherApp.I.apps.all().get(i).key());
        LauncherApp.I.prefs.setHidden(h);
        a.surface.drawer.reload();
        a.surface.openDrawer();
        a.surface.drawer.postDelayed(new Runnable() {
            public void run() { tap(a.surface.drawer, "Hidden Apps"); }
        }, 300);
    }
    /** A finger tap at a fraction of a view's width, sent through the window as a real touch is. */
    static void touch(HomeActivity a, View v, float fx) {
        int[] at = new int[2];
        v.getLocationInWindow(at);
        float x = at[0] + v.getWidth() * fx, y = at[1] + v.getHeight() / 2f;
        long t = android.os.SystemClock.uptimeMillis();
        View d = a.getWindow().getDecorView();
        d.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_DOWN, x, y, 0));
        d.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t + 40, android.view.MotionEvent.ACTION_UP, x, y, 0));
    }
    static <T extends View> void all(View v, Class<T> k, java.util.List<T> out) {
        if (k.isInstance(v)) out.add(k.cast(v));
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) all(((ViewGroup) v).getChildAt(i), k, out);
    }

    /** Home with a clock, two rows of apps and a full dock, then Settings > Home screen > Columns tapped. */
    @Test
    public void columns() throws Exception {
        seedApps();
        int w = W, h = H;
        HomeActivity a = Robolectric.buildActivity(HomeActivity.class).setup().get();
        idle();
        java.util.List<AppEntry> apps = LauncherApp.I.apps.all();
        HomeModel m = a.surface.model;
        m.items.clear();
        m.addClockCard();
        for (int i = 0; i < 8; i++) m.items.add(HomeItem.forApp(apps.get(i), 0, i % 4, HomeModel.HEADER_ROWS + i / 4));
        for (int i = 0; i < 4; i++) m.items.add(HomeItem.forApp(apps.get(8 + i), HomeItem.DOCK, i, 0));
        a.surface.syncHome(false);
        idle();
        save(shot(a.getWindow().getDecorView(), w, h), "cols-4");
        a.openSettingsAt("Home screen");
        idle();
        shot(a.getWindow().getDecorView(), w, h);
        String four = m.snapshot();
        for (int n : new int[]{5, 6, 4, 3}) {
            java.util.List<Rows.Segmented> segs = new java.util.ArrayList<Rows.Segmented>();
            all(a.getWindow().getDecorView(), Rows.Segmented.class, segs);
            touch(a, segs.get(segs.size() - 2), (n - 2.5f) / 4f);
            idle();
            StringBuilder b = new StringBuilder();
            for (HomeItem it : m.items) b.append(it.page + ":" + it.cx + "," + it.cy + "x" + it.sx + " ");
            System.out.println("SHOT columns tapped " + n + " got " + LauncherApp.I.prefs.homeCols() + " | " + b);
            org.junit.Assert.assertEquals(n, LauncherApp.I.prefs.homeCols());
            org.junit.Assert.assertEquals(n, a.surface.dockLayout.cols);
            org.junit.Assert.assertEquals("the clock keeps the full width", n, m.items.get(0).sx);
            for (HomeItem it : m.items) {
                org.junit.Assert.assertTrue("inside the grid", it.cx >= 0 && it.cx + it.sx <= n);
                org.junit.Assert.assertSame("nothing shares a cell", it, m.itemAt(it.page, it.cx, it.cy, null));
            }
            org.junit.Assert.assertEquals("nothing lost", 13, m.items.size());
            if (n == 4) org.junit.Assert.assertEquals("back as it was", four, m.snapshot());
            save(shot(a.getWindow().getDecorView(), w, h), "cols-set-" + n);
            while (a.topPane() != null) a.popPane(a.topPane());
            idle();
            save(shot(a.getWindow().getDecorView(), w, h), "cols-" + n);
            a.openSettingsAt("Home screen");
            idle();
            shot(a.getWindow().getDecorView(), w, h);
        }
    }

    /** The feed's tab underline, drawn at even steps on its way from Unread to Saved. */
    @Test
    public void underline() throws Exception {
        seedFeed();
        HomeActivity a = Robolectric.buildActivity(HomeActivity.class).setup().get();
        a.surface.showFeed();
        idle();
        View d = a.getWindow().getDecorView();
        shot(d, W, H);
        java.util.List<Rows.Segmented> segs = new java.util.ArrayList<Rows.Segmented>();
        all(d, Rows.Segmented.class, segs);
        Rows.Segmented seg = segs.get(0);
        seg.select(2);
        Field tf = Rows.Segmented.class.getDeclaredField("travel");
        tf.setAccessible(true);
        int n = 9, w = seg.getWidth(), h = seg.getHeight();
        Bitmap strip = Bitmap.createBitmap(w, h * n, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(strip);
        c.drawColor(0xFF0A0E18);
        for (int i = 0; i < n; i++) {
            ((android.animation.ValueAnimator) tf.get(seg)).setCurrentFraction(i / (n - 1f));
            c.save();
            c.translate(0, i * h);
            seg.draw(c);
            c.restore();
        }
        save(strip, "underline");
    }

    /** A drawer that isn't full: 16 apps in five columns. */
    static void open_drawerfew(HomeActivity a) {
        java.util.Set<String> h = new java.util.HashSet<String>();
        for (int i = 0; i < 5; i++) h.add(LauncherApp.I.apps.all().get(i).key());
        LauncherApp.I.prefs.setHidden(h);
        LauncherApp.I.prefs.setDrawerColumns(5);
        a.surface.drawer.reload();
        a.surface.openDrawer();
    }
    /** More than fits, scrolled to the end. */
    static void open_drawermany(final HomeActivity a) throws Exception {
        LauncherApp.I.prefs.setHidden(new java.util.HashSet<String>());
        LauncherApp.I.prefs.putBool("drawer_categories", true);
        LauncherApp.I.prefs.setDrawerMode(Prefs.DRAWER_CATEGORIES);
        a.surface.drawer.reload();
        a.surface.openDrawer();
    }

    /** The Chips layout with only All and Hidden Apps, as Ev has it. */
    static void open_drawerbar(HomeActivity a) {
        LauncherApp.I.prefs.setDrawerMode(Prefs.DRAWER_CHIPS);
        LauncherApp.I.prefs.putBool("drawer_categories", false);
        java.util.Set<String> h = new java.util.HashSet<String>();
        for (int i = 3; i < 9; i++) h.add(LauncherApp.I.apps.all().get(i).key());
        LauncherApp.I.prefs.setHidden(h);
        a.surface.drawer.reload();
        a.surface.openDrawer();
    }

    static void open_drawerbarhidden(HomeActivity a) {
        open_drawerbar(a);
        idle();
        eye(a.surface.drawer).performClick();
    }

    /** The eye in the drawer's search bar, by what it says to a screen reader; null when it isn't there. */
    static View eye(View v) {
        CharSequence d = v.getContentDescription();
        if (d != null && (d.toString().equals("Show hidden apps") || d.toString().equals("Show all apps"))) return v.getVisibility() == View.VISIBLE ? v : null;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            View f = eye(((ViewGroup) v).getChildAt(i));
            if (f != null) return f;
        }
        return null;
    }

    static void open_drawerbartop(HomeActivity a) {
        LauncherApp.I.prefs.setDrawerSearchBottom(false);
        a.surface.drawer.applyLayout();
        open_drawerbar(a);
    }

    static boolean tap(View v, String text) {
        if (v instanceof android.widget.TextView && text.contentEquals(((android.widget.TextView) v).getText())) { v.performClick(); return true; }
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) if (tap(((ViewGroup) v).getChildAt(i), text)) return true;
        return false;
    }
    static void open_feed(HomeActivity a) { a.surface.showFeed(); }
    static void open_reader(HomeActivity a) {
        java.util.List<Article> l = LauncherApp.I.feedDb.articles(FeedDb.ALL, 0, null, null, 50);
        long[] ids = new long[l.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = l.get(i).id;
        a.openReader(ids, 0);
    }
    static void open_search(HomeActivity a) { a.surface.openSearchWith("cal"); }
    static void open_widgets(HomeActivity a) { a.pushPane(new WidgetPicker(a)); }
    static void open_cards(HomeActivity a) { a.surface.addPrismWidget("clock"); a.surface.addPrismWidget("note"); a.surface.addPrismWidget("feed"); }
    static void open_confirm(HomeActivity a) {
        Prompts.confirm(a, "Reset Home?", "Icons and widgets return to their defaults. Your apps are not affected.", "Reset",
                new Runnable() { public void run() { } }).show();
    }
    static void open_prompt(HomeActivity a) {
        Prompts.text(a, "Add a feed", "Website or feed address", "", "Add", new Prompts.TextCallback() {
            public void onText(String t) { }
        }).show();
    }
    static void open_sheet(HomeActivity a) {
        Sheet sh = new Sheet(a, "Text & Theme");
        sh.row(Glyphs.TEXT, "Text Size", "Medium", false, null);
        sh.row(Glyphs.PAGE, "Serif", null, false, null);
        sh.row(Glyphs.BOOKMARK, "Save for Later", null, false, null);
        sh.show();
    }

    // --------------------------------------------------------------- Home with things on it

    /** Home as someone uses it: the clock, a widget row, a folder, single apps and a full dock. */
    static void fillHome(HomeActivity a) {
        HomeModel m = a.surface.model;
        m.items.clear();
        java.util.List<AppEntry> l = LauncherApp.I.apps.all();
        m.addClockCard();
        HomeItem note = HomeItem.card("note:" + Notes.MAIN);
        note.sx = 2; note.sy = 2;
        m.addBlock(note);
        Notes.set(Notes.idOf(note.provider), "Milk\n[ ] Post the parcel\n[x] Call the dentist\nBook for the flight");
        HomeItem st = new HomeItem();
        st.type = HomeItem.STACK;
        st.kids.add(HomeItem.card(PrismCards.FEED));
        st.kids.add(HomeItem.card("note:shop"));
        st.sx = 2; st.sy = 2;
        m.addBlock(st);
        for (int i = 0; i < 4; i++) m.items.add(HomeItem.forApp(l.get(i), HomeItem.DOCK, i, 0));
        java.util.List<HomeItem> g = new java.util.ArrayList<HomeItem>();
        for (int i = 4; i < 11; i++) g.add(m.addApp(l.get(i)));
        HomeItem f = m.groupIntoFolder(g);
        f.title = "Everyday";
        for (int i = 11; i < 16; i++) m.addApp(l.get(i));
        m.save();
        a.surface.syncHome(false);
        a.surface.pager.snapTo(1, 0);
    }
    static HomeItem first(HomeActivity a, int type) {
        for (HomeItem i : a.surface.model.items) if (i.type == type && !i.isDock()) return i;
        return null;
    }
    static void later(HomeActivity a, Runnable r) { a.surface.postDelayed(r, 700); }

    static void open_homefull(HomeActivity a) { LauncherApp.I.prefs.putBool("labels", false); fillHome(a); a.surface.refreshLabels(); }
    static void open_homelabels(HomeActivity a) { LauncherApp.I.prefs.putBool("labels", true); fillHome(a); a.surface.refreshLabels(); }
    static void open_folder(final HomeActivity a) {
        fillHome(a);
        later(a, new Runnable() { public void run() { HomeItem f = first(a, HomeItem.FOLDER); a.surface.openFolder(f, a.surface.viewOf(f)); } });
    }
    static void open_appmenu(final HomeActivity a) {
        fillHome(a);
        later(a, new Runnable() { public void run() { HomeItem f = first(a, HomeItem.APP); a.surface.onItemLongPress(a.surface.viewOf(f), f); } });
    }
    /** Search before anything is typed, once Prism has seen some use. */
    static void open_likely(final HomeActivity a) {
        fillHome(a);
        int n = 0;
        for (AppEntry e : LauncherApp.I.apps.all()) if (n++ % 3 == 0) LauncherApp.I.apps.launch(e, null);
        later(a, new Runnable() { public void run() { a.surface.openSearch(); } });
    }
    /** An icon's menu with what is waiting, and an action of the app's that can go on Home. */
    static void open_peek(final HomeActivity a) {
        fillHome(a);
        later(a, new Runnable() { public void run() {
            HomeItem f = first(a, HomeItem.APP);
            View v = a.surface.viewOf(f);
            java.util.List<MenuOverlay.Entry> es = new java.util.ArrayList<MenuOverlay.Entry>();
            Runnable none = new Runnable() { public void run() { } };
            String[][] said = {{"Sam", "Running late, see you at six"}, {"Hiking group", "Lee: the upper trail is open again"}};
            for (String[] s : said) {
                MenuOverlay.Entry e = new MenuOverlay.Entry(0, s[0], false, none).aside(none, "Clear " + s[0], Glyphs.CLOSE, true);
                e.sub = s[1];
                es.add(e);
            }
            es.add(new MenuOverlay.Entry(0, "New message", false, none, true).aside(none, "Add New message to Home"));
            es.addAll(a.surface.appEntries(((AppIconView) v).entry, v, true, false));
            a.surface.showMenu(v, es);
        } });
    }
    /** What a swipe up on an icon can do. */
    static void open_swipeup(final HomeActivity a) {
        fillHome(a);
        later(a, new Runnable() { public void run() {
            HomeItem f = first(a, HomeItem.APP);
            try {
                Method m = HomeSurface.class.getDeclaredMethod("chooseSwipe", HomeItem.class, AppEntry.class);
                m.setAccessible(true);
                m.invoke(a.surface, f, LauncherApp.I.apps.find(f));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        } });
    }
    static void open_stackmenu(final HomeActivity a) {
        fillHome(a);
        later(a, new Runnable() { public void run() { HomeItem f = first(a, HomeItem.STACK); a.surface.onItemLongPress(a.surface.viewOf(f), f); } });
    }
    static void open_edit(final HomeActivity a) {
        android.animation.ValueAnimator.setDurationScale(0f);
        fillHome(a);
        later(a, new Runnable() { public void run() { a.surface.enterEdit(first(a, HomeItem.APP)); } });
    }
    static void open_resize(final HomeActivity a) {
        fillHome(a);
        later(a, new Runnable() { public void run() { a.surface.startResize(first(a, HomeItem.STACK)); } });
    }
    static void drag(final HomeActivity a, final boolean remove) {
        fillHome(a);
        later(a, new Runnable() { public void run() {
            HomeItem f = first(a, HomeItem.APP), over = first(a, HomeItem.FOLDER);
            View v = a.surface.viewOf(f), o = a.surface.viewOf(over);
            int[] at = new int[2], to = new int[2];
            v.getLocationOnScreen(at);
            o.getLocationOnScreen(to);
            a.surface.drag.arm(v, f);
            a.surface.drag.begin(at[0] + v.getWidth() / 2f, at[1] + v.getHeight() / 2f);
            if (remove) a.surface.drag.move(Util.dpf(a, 205), a.insetTop + Util.dpf(a, 30));
            else a.surface.drag.move(to[0] + o.getWidth() / 2f, to[1] + o.getHeight() / 2f);
        } });
    }
    static void open_dragfolder(HomeActivity a) { drag(a, false); }
    static void open_dragremove(HomeActivity a) { drag(a, true); }
    static void moreFeeds() {
        FeedDb db = LauncherApp.I.feedDb;
        String[][] f = {{"Trail Notes", "Outdoors"}, {"Field Kitchen", "Cooking"}, {"Night Sky Weekly", "Science"}, {"Small Web", "Tech"}};
        String[] t = {"The ridge loop opens again on Saturday", "Bread that waits for you", "Three planets in one evening", "A site that fits on a floppy"};
        for (int i = 0; i < f.length; i++) {
            long id = db.addFeed("https://example.net/q" + i, f[i][0], "https://example.net", f[i][1], null);
            java.util.List<Article> l = new java.util.ArrayList<Article>();
            Article a = new Article();
            a.guid = "q" + i; a.link = "https://example.net/a" + i; a.title = t[i]; a.summary = "A short summary of the story for the card.";
            a.content = "<p>" + a.summary + "</p>"; a.author = "Sam Lee"; a.published = System.currentTimeMillis() - (i + 20) * 3600_000L;
            l.add(a);
            db.insertArticles(id, l);
        }
    }
    static void open_feedmany(HomeActivity a) { moreFeeds(); a.surface.showFeed(); }
    static void open_feedmanmany(HomeActivity a) { moreFeeds(); a.openFeedManager(); }
    static void open_homefeeds(HomeActivity a) { moreFeeds(); open_homefull(a); }
    static void open_searchno(HomeActivity a) { a.surface.openSearchWith("no"); }
    static void open_searchca(HomeActivity a) { a.surface.openSearchWith("ca"); }
    static void open_hiddenmany(HomeActivity a) {
        java.util.Set<String> h = new java.util.HashSet<String>();
        for (int i = 3; i < 9; i++) h.add(LauncherApp.I.apps.all().get(i).key());
        LauncherApp.I.prefs.setHidden(h);
        a.pushPane(new HiddenAppsPane(a));
    }
    // what is folded up, opened
    private static void presses(final HomeActivity a, final boolean hold, final String... names) {
        later(a, new Runnable() { public void run() {
            settle(400); // what is read first
            press(a, hold, names);
        } });
    }
    private static void press(HomeActivity a, boolean hold, String... names) {
        View in = a.topPane() == null ? a.getWindow().getDecorView() : a.topPane();
        for (String n : names) {
            View v = null;
            for (View x : views(in)) if (x instanceof android.widget.TextView && n.contentEquals(((android.widget.TextView) x).getText())) { v = x; break; }
            while (v != null && !(hold ? v.isLongClickable() : v.hasOnClickListeners())) v = v.getParent() instanceof View ? (View) v.getParent() : null;
            if (v == null) throw new AssertionError("nothing says " + n);
            if (hold) v.performLongClick();
            else v.performClick();
        }
    }
    static void open_appmenumore(final HomeActivity a) {
        fillHome(a);
        // in one go: leaving Home closes a menu, so a press that comes later may find it gone
        later(a, new Runnable() { public void run() {
            HomeItem f = first(a, HomeItem.APP);
            a.surface.onItemLongPress(a.surface.viewOf(f), f);
            press(a, false, "More");
        } });
    }
    static void open_feedpick(final HomeActivity a) {
        open_feedmany(a);
        later(a, new Runnable() { public void run() {
            settle(400);
            // it is named after what is chosen now, so it is found by what it does
            for (View v : views(a.surface.feedPage)) if (v.getContentDescription() != null && v.getContentDescription().toString().endsWith("Choose a category or a site")) { v.performClick(); return; }
            throw new AssertionError("no row chooses what the feed shows");
        } });
    }
    static void open_feedfolds(HomeActivity a) { open_feedmanmany(a); presses(a, false, "Categories", "Updates", "Suggestions"); }
    static void open_coloursfolds(HomeActivity a) { open_colours(a); presses(a, false, "Colours", "Gradient", "Shine", "Dock"); }
    static void open_widgetspicture(HomeActivity a) { open_widgets(a); presses(a, false, "Smart Stack", "Cut Glass Clock"); }
    static void open_timerown(HomeActivity a) { open_timerset(a); presses(a, false, "Another length, or a name"); }
    static void open_homewhy(HomeActivity a) { open_homeset(a); presses(a, true, "Tilt-reactive glass", "Icon depth", "Columns", "Rows", "Double-tap Home"); }
    static void open_drawerwhy(HomeActivity a) { open_drawerset(a); presses(a, true, "Categories", "Hidden apps", "Private space"); }
    static void open_searchwhy(HomeActivity a) { open_searchset(a); presses(a, true, "Likely apps", "Web suggestions", "Contacts", "Folders to search"); }
    static void open_notewhy(HomeActivity a) { open_noteset(a); presses(a, true, "New lines go to", "Add Quick Settings tiles"); }
    static void open_motionwhy(HomeActivity a) { open_motion(a); presses(a, true, "Settle-in", "Glyph lift"); }
    static void open_generalwhy(HomeActivity a) { open_general(a); presses(a, true, "Back up…", "Weekly backup", "Restore…", "Error log"); end(a); }
    static void open_badgeswhy(HomeActivity a) throws Exception { open_badges(a); presses(a, true, "Colour", "Hold to see what’s waiting"); }
    static void open_homemenu(final HomeActivity a) throws Exception { fillHome(a); call(a.surface, "showHomeMenu"); }
    static void open_stackedit(HomeActivity a) { fillHome(a); a.pushPane(new StackEditor(a, a.surface, first(a, HomeItem.STACK))); }
    static void open_noteedit(HomeActivity a) { fillHome(a); PrismCards.edit(a, Notes.MAIN); }
    static void open_undo(final HomeActivity a) {
        fillHome(a);
        later(a, new Runnable() { public void run() { a.surface.removeItem(first(a, HomeItem.APP)); } });
    }

    // --------------------------------------------------------------- the rest of Settings

    static void call(Object o, String method) throws Exception {
        Method m = o.getClass().getDeclaredMethod(method);
        m.setAccessible(true);
        m.invoke(o);
    }
    static void open_searchset(HomeActivity a) { a.openSettingsAt("Search"); }
    static void open_noteset(HomeActivity a) { a.openSettingsAt("Quick Note"); }
    static void open_feedset(HomeActivity a) { a.openSettingsAt("Feed"); }
    static void open_motion(HomeActivity a) { a.openSettingsAt("Motion"); }
    static void open_general(HomeActivity a) { a.openSettingsAt("General"); }
    static void open_badges(HomeActivity a) throws Exception { a.openSettingsAt("Icons"); call(a.topPane(), "showBadges"); }
    static void open_engines(HomeActivity a) throws Exception { a.openSettingsAt("Search"); tap(a.topPane(), "Search engine"); }
    static void open_hiddenapps(HomeActivity a) { a.pushPane(new HiddenAppsPane(a)); }
    static void open_apppicker(HomeActivity a) {
        a.pushPane(new AppPickerPane(a, "Double-tap opens", new AppPickerPane.Picked() { public void onPicked(AppEntry e) { } }));
    }
    static void open_customize(HomeActivity a) { CustomizeSheet.show(a, LauncherApp.I.apps.all().get(2)); }
    static void open_glyphstyles(HomeActivity a) { CustomizeSheet.glyphStyles(a, LauncherApp.I.apps.all().get(2)); }
    static void open_coloursend(final HomeActivity a) { a.pushPane(new ColoursPane(a)); end(a); }
    static void open_homesetend(final HomeActivity a) { a.openSettingsAt("Home screen"); end(a); }
    static void open_generalend(final HomeActivity a) { a.openSettingsAt("General"); end(a); }
    static void end(final HomeActivity a) {
        later(a, new Runnable() { public void run() { View v = scroller(a.topPane()); if (v != null) v.scrollTo(0, 1000000); } });
    }
    static View scroller(View v) {
        if (v instanceof android.widget.ScrollView) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            View f = scroller(((ViewGroup) v).getChildAt(i));
            if (f != null) return f;
        }
        return null;
    }
    static boolean tapDesc(View v, String desc) {
        if (v.getContentDescription() != null && desc.contentEquals(v.getContentDescription())) { v.performClick(); return true; }
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) if (tapDesc(((ViewGroup) v).getChildAt(i), desc)) return true;
        return false;
    }

    // --------------------------------------------------------------- the feed, the reader, search

    static void open_feedman(HomeActivity a) { a.openFeedManager(); }
    static void open_feedone(final HomeActivity a) {
        a.openFeedManager();
        later(a, new Runnable() { public void run() {
            try {
                Method m = FeedManagerView.class.getDeclaredMethod("showFeed", Feed.class);
                m.setAccessible(true);
                m.invoke(a.topPane(), LauncherApp.I.feedDb.feeds().get(0));
            } catch (Exception e) { throw new RuntimeException(e); }
        } });
    }
    static void open_refresh(final HomeActivity a) {
        a.openFeedManager();
        later(a, new Runnable() { public void run() {
            try { call(a.topPane(), "showIntervals"); } catch (Exception e) { throw new RuntimeException(e); }
        } });
    }
    static void open_addfeed(final HomeActivity a) {
        a.openFeedManager();
        later(a, new Runnable() { public void run() { ((FeedManagerView) a.topPane()).showAdd(""); } });
    }
    static void open_feedempty(final HomeActivity a) throws Exception {
        a.surface.showFeed();
        later(a, new Runnable() { public void run() {
            try {
                Method m = FeedPageView.class.getDeclaredMethod("setQuery", String.class);
                m.setAccessible(true);
                m.invoke(a.surface.feedPage, "zebra crossing");
            } catch (Exception e) { throw new RuntimeException(e); }
        } });
    }
    static void open_feedmenu(final HomeActivity a) {
        a.surface.showFeed();
        later(a, new Runnable() { public void run() {
            try {
                Method m = FeedPageView.class.getDeclaredMethod("showArticleMenu", Article.class);
                m.setAccessible(true);
                m.invoke(a.surface.feedPage, LauncherApp.I.feedDb.articles(FeedDb.ALL, 0, null, null, 5).get(0));
            } catch (Exception e) { throw new RuntimeException(e); }
        } });
    }
    static void open_readerend(final HomeActivity a) { open_reader(a); end(a); }
    /** An article with every kind of block, for the gaps between them. */
    static void open_readerkinds(HomeActivity a) {
        java.util.List<Article> l = LauncherApp.I.feedDb.articles(FeedDb.ALL, 0, null, null, 50);
        Article x = new Article();
        x.guid = "kinds"; x.link = "https://example.com/kinds"; x.title = "Every kind of block";
        x.author = "Sam Lee"; x.published = System.currentTimeMillis() - 60_000L;
        x.content = "<p>A short opening paragraph that runs over two lines on a phone.</p><h2>A heading</h2>"
                + "<p>The text under it, long enough to take up two lines of the screen.</p><p>Then a list:</p>"
                + "<ul><li>One thing that is long enough to need a second line</li><li>Another thing</li><li>A third</li></ul>"
                + "<blockquote><p>A quote from somebody, which also takes two lines or so.</p></blockquote>"
                + "<p>After the quote.</p><pre>some code\nand more</pre><p>After the code.</p><hr><p>After the rule.</p>";
        java.util.List<Article> one = new java.util.ArrayList<Article>();
        one.add(x);
        LauncherApp.I.feedDb.insertArticles(l.get(0).feedId, one);
        for (Article y : LauncherApp.I.feedDb.articles(FeedDb.ALL, 0, null, null, 50)) {
            if (x.title.equals(y.title)) { a.openReader(new long[]{y.id}, 0); return; }
        }
    }
    static void open_readertheme(final HomeActivity a) {
        open_reader(a);
        later(a, new Runnable() { public void run() { if (!tapDesc(a.topPane(), "Text size")) tapDesc(a.topPane(), "Text and theme"); } });
    }
    static void open_searchempty(HomeActivity a) { a.surface.openSearch(); }
    static void open_searchcalc(HomeActivity a) { a.surface.openSearchWith("12*4.5"); }
    static void open_searchnone(HomeActivity a) { a.surface.openSearchWith("zzqx"); }
    static void open_quicknote(HomeActivity a) {
        fillHome(a);
        shotRoot = Robolectric.buildActivity(QuickNoteActivity.class).setup().get().getWindow().getDecorView();
    }

    // --------------------------------------------------------------- the drawer's other states

    static void priv(HomeActivity a, boolean locked) throws Exception {
        java.util.List<AppEntry> l = new java.util.ArrayList<AppEntry>();
        for (int i = 0; i < 6; i++) l.add(LauncherApp.I.apps.all().get(i + 8));
        set(LauncherApp.I.apps, "privateUser", android.os.Process.myUserHandle());
        set(LauncherApp.I.apps, "privateApps", l);
        set(LauncherApp.I.apps, "privateLocked", locked);
        a.surface.drawer.reload();
        a.surface.openDrawer();
        final View d = a.surface.drawer;
        later(a, new Runnable() { public void run() { View v = scroller(d); if (v != null) v.scrollTo(0, 1000000); } });
    }
    static void open_private(HomeActivity a) throws Exception { priv(a, false); }
    static void open_privatelocked(HomeActivity a) throws Exception { priv(a, true); }
    static void open_drawersearch(final HomeActivity a) {
        a.surface.openDrawer();
        later(a, new Runnable() { public void run() {
            try {
                Field f = DrawerView.class.getDeclaredField("field");
                f.setAccessible(true);
                ((android.widget.EditText) f.get(a.surface.drawer)).setText("zzqx");
            } catch (Exception e) { throw new RuntimeException(e); }
        } });
    }

    // --------------------------------------------------------------- Letters: Letter Wave and the Wheel

    static <T> T part(HomeActivity a, String field, Class<T> k) {
        try {
            Field f = DrawerView.class.getDeclaredField(field);
            f.setAccessible(true);
            return k.cast(f.get(a.surface.drawer));
        } catch (Exception e) { throw new RuntimeException(e); }
    }
    /** A finger put down on the letters (and left there), as a fraction of the way from A to Z. */
    static void letterDown(HomeActivity a, float f) {
        LettersView v = part(a, "letters", LettersView.class);
        int[] at = new int[2];
        v.getLocationInWindow(at);
        try {
            Field top = LettersView.class.getDeclaredField("top"), cell = LettersView.class.getDeclaredField("cell");
            top.setAccessible(true); cell.setAccessible(true);
            float y = at[1] + top.getFloat(v) + cell.getFloat(v) * 26 * f;
            long t = android.os.SystemClock.uptimeMillis();
            a.getWindow().getDecorView().dispatchTouchEvent(android.view.MotionEvent.obtain(t, t,
                    android.view.MotionEvent.ACTION_DOWN, at[0] + v.getWidth() * 0.7f, y, 0));
        } catch (Exception e) { throw new RuntimeException(e); }
    }
    static void lettersAt(final HomeActivity a, boolean wheel, final float f) {
        LauncherApp.I.prefs.setDrawerMode(Prefs.DRAWER_WAVE);
        LauncherApp.I.prefs.setDrawerWheel(wheel);
        a.surface.drawer.reload();
        a.surface.openDrawer();
        a.surface.postDelayed(new Runnable() { public void run() { letterDown(a, f); } }, 1300);
    }
    static void open_letterwave(HomeActivity a) { lettersAt(a, false, 0.73f); }
    static void open_letterfirst(HomeActivity a) { lettersAt(a, false, 0.1f); }
    static void open_wheel(HomeActivity a) { lettersAt(a, true, 0.35f); }
    static void open_wheelsearch(final HomeActivity a) {
        lettersAt(a, true, 0.35f);
        a.surface.postDelayed(new Runnable() { public void run() { part(a, "field", android.widget.EditText.class).setText("sig"); } }, 1500);
    }
    static void open_wavesearch(final HomeActivity a) {
        LauncherApp.I.prefs.setDrawerMode(Prefs.DRAWER_WAVE);
        LauncherApp.I.prefs.setDrawerWheel(false);
        a.surface.openDrawer();
        later(a, new Runnable() { public void run() { part(a, "field", android.widget.EditText.class).setText("s"); } });
    }
    static void open_wheelprivate(final HomeActivity a) throws Exception {
        LauncherApp.I.prefs.setDrawerMode(Prefs.DRAWER_WAVE);
        LauncherApp.I.prefs.setDrawerWheel(true);
        priv(a, false);
        a.surface.postDelayed(new Runnable() { public void run() {
            WheelView w = part(a, "wheel", WheelView.class);
            w.jump(w.count() - 6);
        } }, 1500);
    }
    static void open_letterstop(HomeActivity a) {
        LauncherApp.I.prefs.setDrawerSearchBottom(false);
        a.surface.drawer.applyLayout();
        lettersAt(a, false, 0.5f);
    }
    static void open_letterscols(HomeActivity a) {
        LauncherApp.I.prefs.setDrawerColumns(6);
        lettersAt(a, false, 0.5f);
    }
    /** Home with the 5.5 widgets: CLOCK, then music, a running timer and a checklist. */
    static void open_glass(HomeActivity a) {
        for (HomeItem i : new java.util.ArrayList<HomeItem>(a.surface.model.items)) if (i.type != 0 && !i.isDock()) a.surface.model.items.remove(i);
        a.surface.model.items.removeIf(new java.util.function.Predicate<HomeItem>() { public boolean test(HomeItem i) { return !i.isDock(); } });
        a.surface.addPrismWidget("cutclock");
        a.surface.addPrismWidget("music");
        a.surface.addPrismWidget("timer");
        a.surface.addPrismWidget("note");
        for (HomeItem i : a.surface.model.items) {
            String n = Notes.idOf(i.provider);
            if (n == null) continue;
            Notes.setName(n, "Groceries");
            Notes.set(n, "\u2610 Oat milk\n\u2611 Coffee\n\u2610 Lemons\n");
        }
        PrismTimer.start(a, 600000, "Pasta");
        for (View v : views(a.getWindow().getDecorView())) if (v instanceof MusicCard) ((MusicCard) v).sample();
    }
    static java.util.List<View> views(View v) {
        java.util.List<View> out = new java.util.ArrayList<View>();
        all(v, View.class, out);
        return out;
    }
    static void open_timerset(HomeActivity a) { fillHome(a); Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS); TimerCard.set(a); }

    static void open_lockclock(HomeActivity a) { SettingsView.lockClock(a); }
    static void open_wallpapers(HomeActivity a) { WallpaperSheet.show(a); }
    static void open_drawings(HomeActivity a) { CustomizeSheet.drawings(a, LauncherApp.I.apps.all().get(2)); }
}
