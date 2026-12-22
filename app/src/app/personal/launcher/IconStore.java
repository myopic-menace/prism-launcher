package app.personal.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.util.LruCache;

/** Renders and caches icon bitmaps for the three icon styles. */
public final class IconStore {
    private final Context ctx;
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(48 * 1024 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap b) {
            return b.getByteCount();
        }
    };
    public volatile int sizePx;

    /** Smoked-glass icons in two parts (tile and glyph), for icon depth and folder previews. */
    private final LruCache<String, Layers> layerCache = new LruCache<String, Layers>(10 * 1024 * 1024) {
        @Override
        protected int sizeOf(String key, Layers l) {
            return l.bytes();
        }
    };
    /** Apps whose layers are kept when they're rendered (Home icons with depth, folder contents). */
    private final java.util.Set<String> wantLayers = java.util.Collections.newSetFromMap(
            new java.util.concurrent.ConcurrentHashMap<String, Boolean>());
    /** Icons whose art has no separate glyph (it fills the tile), so they have no layers. */
    private final java.util.Set<String> noLayers = java.util.Collections.newSetFromMap(
            new java.util.concurrent.ConcurrentHashMap<String, Boolean>());
    /** The layers made by the render in progress (only touched while holding renderLock). */
    private Layers lastLayers;

    public IconStore(Context c) {
        ctx = c.getApplicationContext();
        sizePx = wantedSize();
        disk = new IconDisk(new java.io.File(ctx.getCacheDir(), "icons"));
        diskWork.execute(new Runnable() {
            @Override
            public void run() {
                disk.prune();
            }
        });
    }

    /**
     * The square an icon is drawn in. A Two-tone tile keeps the room its shadow needs outside the size
     * you set, so its tile is about 62 dp at the usual 60 dp setting, as designed.
     */
    private int wantedSize() {
        return Util.dp(ctx, LauncherApp.I.prefs.iconSizeDp() * (twoTone() ? 1.32f : 1f));
    }

    /** True when icons are drawn in the Two-tone look. */
    static boolean twoTone() {
        return LauncherApp.I.prefs.glassLook() == LOOK_TWOTONE && layered();
    }

    /**
     * How a Two-tone icon is drawn: on its raised tile (Home, search, folders), on clear glass (the
     * drawer), or as the drawing alone (the Outline dock and the Wheel). Other looks have one form.
     */
    static final int FULL = 0, GLASS = 1, BARE = 2;
    /** How much of a BARE icon's square its art covers (icons in other looks fill most of theirs). */
    static float artFraction() {
        return twoTone() ? TWO_BARE : 0.86f;
    }

    /** The form being rendered (only touched while holding renderLock). */
    private int form;

    /** Re-reads the icon size setting. */
    public void applySize() {
        sizePx = wantedSize();
        clear();
    }

    public void clear() {
        clearGen++;
        warmGen++;
        cache.evictAll();
        layerCache.evictAll();
        noLayers.clear();
        folderTile = null;
        synchronized (diskLock) {
            disk.clear();
        }
    }

    /** Drops the rendered icons of one app (after its icon was customised). */
    public void evict(AppEntry e) {
        clearGen++;
        String prefix = e.componentKey() + "#";
        for (String k : cache.snapshot().keySet()) if (k.startsWith(prefix)) cache.remove(k);
        for (String k : layerCache.snapshot().keySet()) if (k.startsWith(prefix)) layerCache.remove(k);
        for (String k : new java.util.ArrayList<String>(noLayers)) if (k.startsWith(prefix)) noLayers.remove(k);
        synchronized (diskLock) {
            disk.evictComponent(e.pkg, e.componentKey());
        }
    }

    /**
     * Drops the rendered icons of every app in a package (after it was installed, updated or
     * changed), so a new icon shows instead of the one cached before the update.
     */
    public void evictPackage(String pkg) {
        clearGen++;
        String prefix = pkg + "/";
        for (String k : cache.snapshot().keySet()) if (k.startsWith(prefix)) cache.remove(k);
        for (String k : layerCache.snapshot().keySet()) if (k.startsWith(prefix)) layerCache.remove(k);
        for (String k : new java.util.ArrayList<String>(noLayers)) if (k.startsWith(prefix)) noLayers.remove(k);
        synchronized (diskLock) {
            disk.evictPackage(pkg);
        }
    }

    /** Renders already under way are not cached (the colours changed while they ran). */
    public void invalidateRenders() {
        clearGen++;
    }

    /** Memory is critical: keep only about half the icons. */
    public void trim() {
        cache.trimToSize(cache.maxSize() / 2);
        layerCache.trimToSize(layerCache.maxSize() / 2);
    }

    public Bitmap get(AppEntry e) {
        return get(e, LauncherApp.I.prefs.iconMode());
    }

    public Bitmap get(AppEntry e, int mode) {
        return get(e, mode, FULL);
    }

    /** As above, in one of the Two-tone forms (FULL for every other look). */
    Bitmap get(AppEntry e, int mode, int form) {
        boolean night = Util.isNight(ctx);
        int size = sizePx;
        String key = keyFor(e, mode, night, size, form);
        Bitmap b = cache.get(key);
        if (b != null) return b;
        b = fromDisk(e, mode, night, size, key);
        if (b != null) return b;
        return renderCached(e, mode, night, size, key, form);
    }

    // ---------------------------------------------------------------- kept between runs

    /*
     * 4.6: a finished icon is also kept on storage (IconDisk), so after Android has closed Prism
     * the icons are read back instead of each being drawn again from its app's package. Only what
     * the in-memory cache would hand out is kept: the same key, plus the few things that key
     * leaves to "the process restarted" (diskKey). Left out, and always drawn fresh: private-space
     * apps, and icons you set yourself or that come from an icon pack. Everything that empties
     * the in-memory cache empties this the same way (clear, evict, evictPackage).
     */
    private final IconDisk disk;
    /** Held for every change to the stored files, so a write can't land after its icons were dropped. */
    private final Object diskLock = new Object();
    private final java.util.concurrent.ExecutorService diskWork =
            java.util.concurrent.Executors.newSingleThreadExecutor(LauncherApp.backgroundThreads("icons"));
    /** Whether the render just finished drew the app's own icon (only touched while holding renderLock). */
    private boolean lastPlain;
    private String diskBase;

    /** What the in-memory key takes for granted while Prism stays running. */
    private String diskKey(AppEntry e, String key, int mode, boolean night) {
        String base = diskBase;
        if (base == null) {
            long version = 0;
            try {
                version = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).getLongVersionCode();
            } catch (Throwable ignored) {
            }
            // the system's icon shape, which icons drawn as they are take on
            String shape = "";
            try {
                android.content.res.Resources sys = android.content.res.Resources.getSystem();
                int id = sys.getIdentifier("config_icon_mask", "string", "android");
                if (id != 0) shape = sys.getString(id);
            } catch (Throwable ignored) {
            }
            // a new Prism may draw icons differently; a system update may bring new art for built-in apps
            diskBase = base = "|p" + version + "|o" + Integer.toHexString(String.valueOf(android.os.Build.FINGERPRINT).hashCode())
                    + "|m" + Integer.toHexString(String.valueOf(shape).hashCode());
        }
        // line widths inside an icon follow the screen's density, which the display size setting changes
        String extra = "|d" + ctx.getResources().getDisplayMetrics().densityDpi;
        if (mode == Prefs.ICON_THEMED) {
            // the system's own colours, which follow the wallpaper
            extra += "|a" + Integer.toHexString(ctx.getColor(night ? android.R.color.system_accent1_800 : android.R.color.system_accent1_100))
                    + "," + Integer.toHexString(ctx.getColor(night ? android.R.color.system_accent1_100 : android.R.color.system_accent1_700));
        } else if (mode == Prefs.ICON_GLASS && LauncherApp.I.prefs.glassTint()) {
            extra += "|g" + Integer.toHexString(Tint.glassTint()) + "," + Tint.glowAlpha() + "," + Tint.direction()
                    + "," + Integer.toHexString(Tint.start()) + "," + Integer.toHexString(Tint.end());
        }
        // an app with no art of its own gets a tile with its initial
        return key + base + extra + "|n" + Integer.toHexString(String.valueOf(e.origLabel).hashCode());
    }

    private Bitmap fromDisk(AppEntry e, int mode, boolean night, int size, String key) {
        if (e.isPrivate || size <= 0) return null;
        try {
            int gen = clearGen;
            IconDisk.Entry en = disk.read(e.pkg, e.componentKey(), diskKey(e, key, mode, night), size, size);
            if (en == null) return null;
            Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            b.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(en.pixels));
            if (gen != clearGen) return null; // dropped while it was being read
            cache.put(key, b);
            if (mode == Prefs.ICON_GLASS) {
                // what the render recorded (markGlass), so the tilt light plays on the same icons
                if (en.glass) glassKeys.add(e.componentKey());
                else glassKeys.remove(e.componentKey());
            }
            return b;
        } catch (Throwable t) {
            return null; // anything at all wrong: draw it as before
        }
    }

    /**
     * Keeps a freshly drawn icon for next time. Not at once: a few seconds on, and only if it is
     * still the icon in use, so dragging a colour slider doesn't write every shade it passes.
     */
    private void keepOnDisk(final AppEntry e, final int mode, final boolean night, final int size, final String key, final Bitmap b, final boolean glass, final int form) {
        if (e.isPrivate) return;
        LauncherApp.I.main.postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    if (cache.get(key) != b || size != sizePx || night != Util.isNight(ctx)
                            || !key.equals(keyFor(e, mode, night, size, form))) return;
                    final int gen = clearGen;
                    final String dk = diskKey(e, key, mode, night);
                    diskWork.execute(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                if (gen != clearGen || b.isRecycled() || b.getWidth() != size || b.getHeight() != size
                                        || b.getConfig() != Bitmap.Config.ARGB_8888) return;
                                java.nio.ByteBuffer px = java.nio.ByteBuffer.allocate(size * size * 4);
                                b.copyPixelsToBuffer(px);
                                synchronized (diskLock) {
                                    if (gen != clearGen) return;
                                    disk.write(e.pkg, e.componentKey(), dk, size, size, glass, px.array());
                                }
                            } catch (Throwable ignored) {
                            }
                        }
                    });
                } catch (Throwable ignored) {
                }
            }
        }, 3000);
    }

    /** Everything that changes how this app's icon looks. */
    private String keyFor(AppEntry e, int mode, boolean night, int size, int form) {
        Prefs p = LauncherApp.I.prefs;
        return e.componentKey() + "#v" + e.stamp + "#" + mode + "#" + (night ? 1 : 0) + "#" + (p.uniformIcons() ? 1 : 0) + "#" + size
                + (mode == Prefs.ICON_GLASS && p.glassTint() ? "#t" + Tint.signature()
                        + (p.glassGradient() ? "g" : "") + "s" + Customize.glyphStyle(e) + "l" + p.glassLook()
                        + (p.categoryHues() ? "c" + e.category : "") + "m" + Aurora.palette()
                        + (p.glassLook() == LOOK_TWOTONE ? "d" + IconDrawings.of(e) + "f" + form : "") : "");
    }

    // ---------------------------------------------------------------- layers

    /** A smoked-glass icon in two parts, so the glyph can float above the glass. */
    public static final class Layers {
        /** The tile is null for a Two-tone drawing with none (the Outline dock). */
        public final Bitmap tile, glyph;

        Layers(Bitmap tile, Bitmap glyph) {
            this.tile = tile;
            this.glyph = glyph;
        }

        int bytes() {
            return (tile == null ? 0 : tile.getAllocationByteCount()) + glyph.getAllocationByteCount();
        }
    }

    public interface LayersReady {
        void onLayers(AppEntry e, Layers l);
    }

    /** True when icons are drawn as smoked glass, the only style with separate layers. */
    public static boolean layered() {
        Prefs p = LauncherApp.I.prefs;
        return p.iconMode() == Prefs.ICON_GLASS && p.glassTint();
    }

    /** Cached layers, or null. */
    public Layers cachedLayers(AppEntry e, int form) {
        if (!layered()) return null;
        return layerCache.get(keyFor(e, Prefs.ICON_GLASS, Util.isNight(ctx), sizePx, form));
    }

    /**
     * Makes an icon's layers in the background and hands them over on the main thread. Icons whose
     * art fills the tile (no separate glyph) never get any, and the callback isn't called.
     */
    public void requestLayers(final AppEntry e, final int form, final LayersReady cb) {
        if (!layered()) return;
        wantLayers.add(e.componentKey());
        final boolean night = Util.isNight(ctx);
        final int size = sizePx;
        final String key = keyFor(e, Prefs.ICON_GLASS, night, size, form);
        Layers l = layerCache.get(key);
        if (l != null) {
            cb.onLayers(e, l);
            return;
        }
        if (noLayers.contains(key)) return;
        warm.execute(new Runnable() {
            @Override
            public void run() {
                final Layers got = layersFor(e, night, size, key, form);
                if (got == null) return;
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        cb.onLayers(e, got);
                    }
                });
            }
        });
    }

    /** Layers right away (rendering them if needed): for folder previews. Null if the app has none. */
    public Layers layersNow(AppEntry e) {
        if (!layered()) return null;
        wantLayers.add(e.componentKey());
        boolean night = Util.isNight(ctx);
        int size = sizePx;
        String key = keyFor(e, Prefs.ICON_GLASS, night, size, FULL);
        Layers l = layerCache.get(key);
        if (l != null || noLayers.contains(key)) return l;
        return layersFor(e, night, size, key, FULL);
    }

    private Layers layersFor(AppEntry e, boolean night, int size, String key, int form) {
        synchronized (renderLock) {
            Layers got = layerCache.get(key);
            if (got != null || noLayers.contains(key)) return got;
            // asked for before the size or colours changed: that icon is gone, don't make it
            if (size != sizePx || !layered() || !key.equals(keyFor(e, Prefs.ICON_GLASS, night, size, form))) return null;
            int gen = clearGen;
            lastLayers = null;
            this.form = form;
            try {
                Bitmap b = render(e, Prefs.ICON_GLASS, night, size);
                if (gen == clearGen && cache.get(key) == null) cache.put(key, b);
            } catch (Throwable t) {
                lastLayers = null;
            } finally {
                this.form = FULL;
            }
            got = lastLayers;
            lastLayers = null;
            if (gen == clearGen) {
                if (got != null) layerCache.put(key, got);
                else noLayers.add(key);
            }
            return got;
        }
    }

    /** Draws one icon in the glass style without caching it (the colour settings' live preview). */
    public Bitmap preview(AppEntry e, int size) {
        return preview(e, size, -1);
    }

    /** As above, with a glyph style other than the app's own (the glyph style picker). */
    public Bitmap preview(AppEntry e, int size, int style) {
        return preview(e, size, style, -1);
    }

    /** A preview in a given look (the look picker). */
    public Bitmap preview(AppEntry e, int size, int style, int look) {
        synchronized (renderLock) {
            styleOverride = style;
            lookOverride = look;
            previewing = true;
            try {
                return render(e, Prefs.ICON_GLASS, Util.isNight(ctx), size);
            } catch (Throwable t) {
                return null;
            } finally {
                lastLayers = null;
                styleOverride = -1;
                lookOverride = -1;
                previewing = false;
            }
        }
    }

    /** A glyph style forced for a preview render (only touched while holding renderLock). */
    private int styleOverride = -1;
    private final java.util.Set<String> loggedFailures = java.util.Collections.newSetFromMap(
            new java.util.concurrent.ConcurrentHashMap<String, Boolean>());

    private Bitmap renderCached(AppEntry e, int mode, boolean night, int size, String key, int form) {
        Bitmap b;
        // one render at a time: icon drawables share state that isn't safe to draw from two threads
        synchronized (renderLock) {
            b = cache.get(key);
            if (b != null) return b;
            int gen = clearGen;
            lastLayers = null;
            lastPlain = false;
            boolean failed = false;
            this.form = form;
            try {
                b = render(e, mode, night, size);
            } catch (Throwable t) {
                b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                lastLayers = null;
                failed = true;
                markGlass(e, mode, false); // a blank stand-in shouldn't get the glass lighting
                // once per app: the next time it's shown it tries again instead of staying blank
                if (loggedFailures.add(e.componentKey())) ErrorLog.record("Icon for " + e.pkg, t);
            } finally {
                this.form = FULL;
            }
            if (gen == clearGen && !failed) {
                cache.put(key, b);
                // keep the parts too when something will draw them separately
                if (mode == Prefs.ICON_GLASS && form != GLASS && wantLayers.contains(e.componentKey())) {
                    if (lastLayers != null) layerCache.put(key, lastLayers);
                    else if (layered()) noLayers.add(key);
                }
                if (lastPlain) keepOnDisk(e, mode, night, size, key, b, mode == Prefs.ICON_GLASS && glassKeys.contains(e.componentKey()), form);
            }
            lastLayers = null;
        }
        return b;
    }

    /**
     * The second colour of the glyph gradient: the accent turned about 42° around the colour
     * wheel and kept light, so cyan runs into a soft periwinkle blue rather than purple.
     * Grey accents stay grey.
     */
    public static int gradientEnd(int accent) {
        float[] hsv = new float[3];
        Color.colorToHSV(accent, hsv);
        if (hsv[1] < 0.12f) return Util.mix(accent, 0xFFB9C2D6, 0.5f);
        hsv[0] = (hsv[0] + 42f) % 360f;
        hsv[1] = Math.max(0.38f, Math.min(0.52f, hsv[1]));
        hsv[2] = 1f;
        return Color.HSVToColor(hsv);
    }

    private static int accent() {
        HomeActivity a = HomeActivity.I;
        return a != null ? a.pal.homeAccent : 0xFF7FE3EA;
    }

    private final Object renderLock = new Object();
    private final java.util.Set<String> glassKeys = java.util.Collections.newSetFromMap(
            new java.util.concurrent.ConcurrentHashMap<String, Boolean>());
    private Bitmap mask;

    /** True when this app's icon is drawn as a glass tile (so the tilt light can play on it). */
    public boolean isGlass(AppEntry e) {
        return LauncherApp.I.prefs.iconMode() == Prefs.ICON_GLASS && glassKeys.contains(e.componentKey());
    }

    /** The glass tile's shape as an alpha mask, for lighting effects drawn on top of icons. */
    public Bitmap glassMask() {
        int s = sizePx;
        int look = layered() ? LauncherApp.I.prefs.glassLook() : LOOK_SMOKED;
        if (bareLook(look)) return null; // nothing for light to play on
        Bitmap m = mask;
        if (m != null && m.getWidth() == s && maskLook == look) return m;
        Bitmap a = Bitmap.createBitmap(s, s, Bitmap.Config.ALPHA_8);
        Canvas c = new Canvas(a);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFFFFFF);
        c.drawPath(tilePath(s, look), p);
        mask = a;
        maskLook = look;
        return a;
    }

    private int maskLook = -1;

    /** The tile's outline for a look: a squircle, or a circle for the round looks. */
    private static Path tilePath(int s, int look) {
        if (look == LOOK_TWOTONE) {
            Path p = new Path();
            float w = s * (1f - 2 * DUSK_INSET), in = s * DUSK_INSET;
            p.addRoundRect(new RectF(in - s * 0.012f, in - s * 0.016f, in + w - s * 0.012f, in + w - s * 0.016f),
                    w * TWO_CORNER, w * TWO_CORNER, Path.Direction.CW);
            return p;
        }
        float inset = s * 0.045f;
        if (roundLook(look)) {
            Path p = new Path();
            p.addCircle(s / 2f, s / 2f, s / 2f - inset, Path.Direction.CW);
            return p;
        }
        return Gfx.squircle(inset, inset, s - inset, s - inset);
    }
    private volatile int clearGen;

    /** Changes whenever cached icons are thrown away, so composed art (folders) knows to redraw. */
    public int generation() {
        return clearGen;
    }

    // Not lowered to background priority: the UI thread may wait on renderLock while this thread
    // holds it, and a low-priority holder would make that wait long.
    private final java.util.concurrent.ExecutorService warm = java.util.concurrent.Executors.newSingleThreadExecutor();
    private volatile int warmGen;

    /**
     * Renders icons in the background ahead of time, so opening the drawer or search the first
     * time (or after changing the icon style) doesn't stutter while dozens of icons are drawn.
     */
    public void prewarm(final java.util.List<AppEntry> apps) {
        // the drawer shows every app, in its own form of the Two-tone icons; Home asks for its few itself
        final boolean two = twoTone();
        final boolean wheel = LauncherApp.I.prefs.drawerMode() == Prefs.DRAWER_WAVE && LauncherApp.I.prefs.drawerWheel();
        final int g = ++warmGen;
        final java.util.List<AppEntry> list = new java.util.ArrayList<AppEntry>(apps);
        warm.execute(new Runnable() {
            @Override
            public void run() {
                for (AppEntry e : list) {
                    if (g != warmGen) return;
                    try {
                        get(e, LauncherApp.I.prefs.iconMode(), !two ? FULL : wheel ? BARE : GLASS);
                    } catch (Throwable ignored) {
                    }
                }
            }
        });
    }

    // ---------------------------------------------------------------- rendering

    private Bitmap render(AppEntry e, int mode, boolean night, int s) {
        Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Drawable custom = Customize.customIcon(ctx, e);
        if (custom != null) {
            Path clip = new Path();
            clip.addRoundRect(new RectF(0, 0, s, s), s * 0.225f, s * 0.225f, Path.Direction.CW);
            c.save();
            if (mode == Prefs.ICON_GLASS && look() == LOOK_TWOTONE) {
                // the size of the tiles or drawings around it: those leave room for a shadow
                float k = form == BARE ? TWO_BARE : 1f - 2 * DUSK_INSET;
                c.scale(k, k, s / 2f, s / 2f);
            }
            c.clipPath(clip);
            drawOriginal(c, custom, s);
            c.restore();
            if (e.isWork) drawWorkBadge(c, s);
            markGlass(e, mode, false);
            return out;
        }
        lastPlain = true; // the app's own icon, not one set in Customize
        Drawable d = BuiltinIcons.override(ctx, e);
        if (d == null) {
            // ask for the sharpest density the app ships, so large icon sizes stay crisp
            try {
                d = e.info.getIcon(android.util.DisplayMetrics.DENSITY_XXXHIGH);
            } catch (Throwable t) {
                d = null;
            }
            if (d == null) d = e.info.getIcon(0);
        }
        if (mode == Prefs.ICON_ORIGINAL) {
            drawOriginal(c, d, s);
        } else {
            Src src = probe(d, s);
            if (src.blank) {
                // some icons resolve to an empty foreground; try the package manager's copy
                try {
                    Drawable alt = ctx.getPackageManager().getActivityIcon(e.cn);
                    Src s2 = probe(alt, s);
                    if (!s2.blank) {
                        d = alt;
                        src = s2;
                    }
                } catch (Throwable ignored) {
                }
            }
            if (mode == Prefs.ICON_THEMED) drawThemed(c, d, src, e, s, night);
            else drawGlass(c, d, src, e, s, night);
        }
        if (e.isWork) drawWorkBadge(c, s);
        markGlass(e, mode, mode == Prefs.ICON_GLASS);
        return out;
    }

    /**
     * Records whether the icon came out as a glass tile, once, at the end of a glass render, so
     * isGlass() never sees a half-finished render. Previews (other styles) leave it alone.
     */
    private void markGlass(AppEntry e, int mode, boolean glass) {
        if (mode != Prefs.ICON_GLASS || previewing) return;
        if (glass) glassKeys.add(e.componentKey());
        else glassKeys.remove(e.componentKey());
    }

    /** True while a preview render runs (only touched while holding renderLock). */
    private boolean previewing;

    // ---------------------------------------------------------------- icon analysis

    /** What the foreground (or whole legacy icon) looks like. */
    private static final class Src {
        Bitmap layer;
        Rect tile; // non-null when the art is a solid tile that should fill the whole shape
        boolean blank;
        int tileColor;
    }

    private static Bitmap renderLayer(Drawable layer, int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        layer.setBounds(0, 0, size, size);
        layer.draw(new Canvas(b));
        return b;
    }

    private Src probe(Drawable d, int s) {
        Src r = new Src();
        Rect limit;
        if (d instanceof AdaptiveIconDrawable) {
            int big = Math.round(s * 1.5f);
            Drawable fg = ((AdaptiveIconDrawable) d).getForeground();
            if (fg == null) {
                r.blank = true;
                return r;
            }
            r.layer = renderLayer(fg, big);
            int o = Math.round(big / 6f);
            limit = new Rect(o, o, big - o, big - o);
        } else {
            r.layer = renderLayer(d, s);
            limit = new Rect(0, 0, s, s);
        }
        int[] px = new int[r.layer.getWidth() * r.layer.getHeight()];
        r.layer.getPixels(px, 0, r.layer.getWidth(), 0, 0, r.layer.getWidth(), r.layer.getHeight());
        int w = r.layer.getWidth();
        int seen = 0;
        for (int y = limit.top; y < limit.bottom; y++)
            for (int x = limit.left; x < limit.right; x++)
                if (Color.alpha(px[y * w + x]) > 16) seen++;
        r.blank = seen < limit.width() * limit.height() * 0.004f;
        if (!r.blank) r.tile = findTile(px, w, limit);
        if (r.tile != null) r.tileColor = averageOf(px, w, r.tile);
        return r;
    }

    private static int opaque(int p) {
        return Color.alpha(p) > 200 ? 1 : 0;
    }

    /** A tile is a roughly square, solid block whose four edges are opaque. */
    private static Rect findTile(int[] px, int w, Rect lim) {
        int x0 = lim.right, y0 = lim.bottom, x1 = lim.left - 1, y1 = lim.top - 1;
        for (int y = lim.top; y < lim.bottom; y++) {
            for (int x = lim.left; x < lim.right; x++) {
                if (Color.alpha(px[y * w + x]) > 128) {
                    if (x < x0) x0 = x;
                    if (x > x1) x1 = x;
                    if (y < y0) y0 = y;
                    if (y > y1) y1 = y;
                }
            }
        }
        if (x1 < x0 || y1 < y0) return null;
        int bw = x1 - x0 + 1, bh = y1 - y0 + 1;
        if (bw < lim.width() * 0.45f || bh < lim.height() * 0.45f) return null;
        float ar = bw / (float) bh;
        if (ar < 0.8f || ar > 1.25f) return null;
        int depth = Math.max(2, Math.round(Math.min(bw, bh) * 0.03f));
        int xs = x0 + bw / 4, xe = x0 + bw * 3 / 4, ys = y0 + bh / 4, ye = y0 + bh * 3 / 4;
        int top = 0, bot = 0, left = 0, right = 0;
        for (int x = xs; x < xe; x++) {
            top += opaque(px[(y0 + depth) * w + x]);
            bot += opaque(px[(y1 - depth) * w + x]);
        }
        for (int y = ys; y < ye; y++) {
            left += opaque(px[y * w + x0 + depth]);
            right += opaque(px[y * w + x1 - depth]);
        }
        float nx = Math.max(1, xe - xs), ny = Math.max(1, ye - ys);
        if (top / nx < 0.9f || bot / nx < 0.9f || left / ny < 0.9f || right / ny < 0.9f) return null;
        return new Rect(x0, y0, x1 + 1, y1 + 1);
    }

    private static int averageOf(int[] px, int w, Rect r) {
        long a = 0, g = 0, b = 0, n = 0;
        int stepX = Math.max(1, r.width() / 16), stepY = Math.max(1, r.height() / 16);
        for (int y = r.top; y < r.bottom; y += stepY) {
            for (int x = r.left; x < r.right; x += stepX) {
                int p = px[y * w + x];
                if (Color.alpha(p) < 200) continue;
                a += Color.red(p);
                g += Color.green(p);
                b += Color.blue(p);
                n++;
            }
        }
        if (n == 0) return 0xFF8A93A6;
        return Color.rgb((int) (a / n), (int) (g / n), (int) (b / n));
    }

    /**
     * Removes a tile icon's solid background (which may be a gradient) so only its glyph is left.
     * Returns null if that did not work out: nothing left, or almost everything left.
     */
    private static Bitmap keyTile(Bitmap layer, Rect box) {
        int w = box.width(), h = box.height();
        if (w < 8 || h < 8) return null;
        int[] px = new int[w * h];
        layer.getPixels(px, 0, w, box.left, box.top, w, h);
        float f = 0.13f;
        int[][] pts = {
            {(int) (w * f), (int) (h * f)}, {(int) (w * (1 - f)) - 1, (int) (h * f)},
            {(int) (w * f), (int) (h * (1 - f)) - 1}, {(int) (w * (1 - f)) - 1, (int) (h * (1 - f)) - 1}};
        int edge = px[Math.max(2, h / 30) * w + w / 2];
        int[] ref = new int[4];
        for (int i = 0; i < 4; i++) {
            int p = px[pts[i][1] * w + pts[i][0]];
            ref[i] = Color.alpha(p) > 200 ? p : edge;
        }
        // distance of every pixel from the (interpolated) tile colour
        float[] dist = new float[w * h];
        float[] rr = new float[w * h], rg = new float[w * h], rb = new float[w * h];
        int[] hist = new int[256];
        int counted = 0;
        for (int y = 0; y < h; y++) {
            float v = y / (float) (h - 1);
            for (int x = 0; x < w; x++) {
                float u = x / (float) (w - 1);
                int i = y * w + x;
                float r = 0, g = 0, b = 0;
                for (int k = 0; k < 4; k++) {
                    float wt = ((k & 1) == 0 ? 1 - u : u) * (k < 2 ? 1 - v : v);
                    r += Color.red(ref[k]) * wt;
                    g += Color.green(ref[k]) * wt;
                    b += Color.blue(ref[k]) * wt;
                }
                rr[i] = r;
                rg[i] = g;
                rb[i] = b;
                int p = px[i];
                float dr = Color.red(p) - r, dg = Color.green(p) - g, db = Color.blue(p) - b;
                dist[i] = (float) Math.sqrt(dr * dr + dg * dg + db * db);
                if (Color.alpha(p) >= 128) {
                    hist[Math.min(255, (int) dist[i])]++;
                    counted++;
                }
            }
        }
        if (counted == 0) return null;
        // 95th percentile: how strongly the glyph stands out from its tile
        int acc = 0, p95 = 0;
        for (int i = 0; i < 256; i++) {
            acc += hist[i];
            if (acc >= counted * 0.95f) {
                p95 = i;
                break;
            }
        }
        boolean faint = p95 < 70; // dark-on-dark icons such as Calculator and Gallery
        if (p95 < 6) return null;
        float lo = faint ? 3f : 10f;
        float hi = faint ? Math.max(12f, p95 * 0.85f) : 48f;
        int[] out = new int[w * h];
        int cover = 0;
        for (int i = 0; i < w * h; i++) {
            int p = px[i];
            int pa = Color.alpha(p);
            if (pa < 8) continue;
            float t = Util.clamp((dist[i] - lo) / (hi - lo), 0f, 1f);
            float ak = t * t * (3f - 2f * t);
            if (ak < 0.02f) continue;
            float oa = ak * pa / 255f;
            if (faint) {
                // too little contrast to keep the original colours: draw the glyph as a dark shape
                out[i] = Color.argb(Math.round(oa * 255f), 0x16, 0x16, 0x1A);
            } else {
                float dr = Color.red(p) - rr[i], dg = Color.green(p) - rg[i], db = Color.blue(p) - rb[i];
                int r = Util.clampi(Math.round(rr[i] + dr / ak), 0, 255);
                int g = Util.clampi(Math.round(rg[i] + dg / ak), 0, 255);
                int b = Util.clampi(Math.round(rb[i] + db / ak), 0, 255);
                out[i] = Color.argb(Math.round(oa * 255f), r, g, b);
            }
            if (oa > 0.3f) cover++;
        }
        float frac = cover / (float) (w * h);
        if (frac < (faint ? 0.012f : 0.03f) || frac > 0.85f) return null;
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888);
    }

    private static void drawGlyphBitmap(Canvas c, Bitmap g, int s, float scale, boolean shadow) {
        float size = s * scale;
        float o = (s - size) / 2f;
        RectF dst = new RectF(o, o, o + size, o + size);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (shadow) {
            Paint sp = new Paint(p);
            sp.setColorFilter(new ColorMatrixColorFilter(new float[]{
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
                0, 0, 0, 0.30f, 0}));
            c.save();
            c.translate(0, s * 0.018f);
            c.drawBitmap(g, null, dst, sp);
            c.restore();
        }
        c.drawBitmap(g, null, dst, p);
    }

    private static void drawTile(Canvas c, Src src, int s, Paint p) {
        c.drawBitmap(src.layer, src.tile, new Rect(0, 0, s, s), p);
    }

    private static void drawLetter(Canvas c, String label, int s, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(s * 0.46f);
        p.setTypeface(Ui.semibold());
        // First character of the trimmed label, keeping surrogate pairs (emoji, some scripts) whole.
        String t = label == null ? "" : label.trim();
        String ch = t.isEmpty() ? "?" : t.substring(0, Character.charCount(t.codePointAt(0))).toUpperCase();
        c.drawText(ch, s / 2f, s / 2f - (p.ascent() + p.descent()) / 2f, p);
    }

    private static void drawOriginal(Canvas c, Drawable d, int s) {
        d.setBounds(0, 0, s, s);
        d.draw(c);
    }

    private static void drawLayer(Canvas c, Drawable layer, int s, float scale) {
        if (layer == null) return;
        float size = s * 1.5f * scale;
        float off = (s - size) / 2f;
        layer.setBounds(Math.round(off), Math.round(off), Math.round(off + size), Math.round(off + size));
        layer.draw(c);
    }

    private static int averageColor(Drawable d, boolean adaptiveLayer) {
        int n = 12;
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        if (adaptiveLayer) {
            float size = n * 1.5f;
            float off = (n - size) / 2f;
            d.setBounds(Math.round(off), Math.round(off), Math.round(off + size), Math.round(off + size));
        } else {
            d.setBounds(0, 0, n, n);
        }
        d.draw(c);
        long r = 0, g = 0, bl = 0, cnt = 0;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                int p = b.getPixel(x, y);
                int a = Color.alpha(p);
                if (a < 80) continue;
                r += Color.red(p);
                g += Color.green(p);
                bl += Color.blue(p);
                cnt++;
            }
        }
        b.recycle();
        if (cnt == 0) return 0xFF8A93A6;
        return Color.rgb((int) (r / cnt), (int) (g / cnt), (int) (bl / cnt));
    }

    // ---------------------------------------------------------------- themed (Material You)

    private void drawThemed(Canvas c, Drawable d, Src src, AppEntry e, int s, boolean night) {
        int bg = ctx.getColor(night ? android.R.color.system_accent1_800 : android.R.color.system_accent1_100);
        int fg = ctx.getColor(night ? android.R.color.system_accent1_100 : android.R.color.system_accent1_700);
        Path tile = Gfx.squircle(0, 0, s, s);
        c.save();
        c.clipPath(tile);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(bg);
        c.drawRect(0, 0, s, s, p);
        boolean drawn = false;
        if (d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable ai = (AdaptiveIconDrawable) d;
            Drawable mono = ai.getMonochrome();
            if (mono != null) {
                Drawable m = mono.mutate();
                m.setTint(fg);
                drawLayer(c, m, s, 0.86f);
                drawn = true;
            }
        }
        if (!drawn && src.blank) {
            drawLetter(c, e.label, s, fg);
            drawn = true;
        }
        if (!drawn) {
            // duotone fallback: map the icon's luminance between the two theme colours
            Bitmap tmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas tc = new Canvas(tmp);
            Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            Bitmap keyed = LauncherApp.I.prefs.uniformIcons() && src.tile != null ? keyTile(src.layer, src.tile) : null;
            if (keyed != null) {
                drawGlyphBitmap(tc, keyed, s, 0.84f, false);
                // glyph only: paint the tile colour behind it so the duotone map has a floor
                Bitmap flat = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
                Canvas fc = new Canvas(flat);
                fc.drawColor(0xFF000000);
                fc.drawBitmap(tmp, 0, 0, null);
                tmp.recycle();
                tmp = flat;
            } else if (src.tile != null) {
                drawTile(tc, src, s, bp);
            } else if (d instanceof AdaptiveIconDrawable) {
                AdaptiveIconDrawable ai = (AdaptiveIconDrawable) d;
                drawLayer(tc, ai.getBackground(), s, 0.92f);
                drawLayer(tc, ai.getForeground(), s, 0.92f);
            } else {
                d.setBounds(Math.round(s * 0.12f), Math.round(s * 0.12f), Math.round(s * 0.88f), Math.round(s * 0.88f));
                d.draw(tc);
            }
            ColorMatrix gray = new ColorMatrix();
            gray.setSaturation(0f);
            ColorMatrix map = new ColorMatrix(new float[]{
                (Color.red(fg) - Color.red(bg)) / 255f, 0, 0, 0, Color.red(bg),
                0, (Color.green(fg) - Color.green(bg)) / 255f, 0, 0, Color.green(bg),
                0, 0, (Color.blue(fg) - Color.blue(bg)) / 255f, 0, Color.blue(bg),
                0, 0, 0, 1, 0});
            gray.postConcat(map);
            Paint dp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            dp.setColorFilter(new ColorMatrixColorFilter(gray));
            c.drawBitmap(tmp, 0, 0, dp);
            tmp.recycle();
        }
        c.restore();
    }

    // ---------------------------------------------------------------- glass

    private static void drawSheen(Canvas c, int s, int alpha) {
        Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
        sheen.setAlpha(alpha);
        sheen.setShader(new LinearGradient(0, 0, 0, s,
                new int[]{0x66FFFFFF, 0x14FFFFFF, 0x00FFFFFF, 0x26000000},
                new float[]{0f, 0.38f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, s, s, sheen);
        Paint bloom = new Paint(Paint.ANTI_ALIAS_FLAG);
        bloom.setAlpha(alpha);
        bloom.setShader(new RadialGradient(s * 0.28f, s * 0.12f, s * 0.7f,
                new int[]{0x55FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, s, s, bloom);
    }

    private void drawGlass(Canvas c, Drawable d, Src src, AppEntry e, int s, boolean night) {
        if (LauncherApp.I.prefs.glassTint()) {
            drawSmoked(c, d, src, e, s);
            return;
        }
        float inset = s * 0.045f;
        Path tile = Gfx.squircle(inset, inset, s - inset, s - inset);
        boolean adaptive = d instanceof AdaptiveIconDrawable;
        boolean uniform = LauncherApp.I.prefs.uniformIcons();
        Bitmap keyed = uniform && src.tile != null ? keyTile(src.layer, src.tile) : null;
        // a dark tile whose glyph could not be separated: show a letter rather than a black square
        boolean letterFallback = uniform && src.tile != null && keyed == null && Util.luminance(src.tileColor) < 0.25f;
        boolean fillTile = src.tile != null && keyed == null && !letterFallback;
        int tint;
        if (uniform && !fillTile) {
            tint = 0xFFFFFFFF; // the same neutral glass for every app
        } else if (src.tile != null) {
            tint = src.tileColor;
        } else if (adaptive) {
            AdaptiveIconDrawable ai = (AdaptiveIconDrawable) d;
            Drawable bgl = ai.getBackground();
            tint = bgl != null ? averageColor(bgl, true) : 0xFF8A93A6;
        } else {
            tint = averageColor(d, false);
        }
        // keep the tint lively but never muddy
        float lum = Util.luminance(tint);
        int base = Util.mix(tint, night ? 0xFF1B2230 : 0xFFFFFFFF, lum > 0.8f ? 0.45f : 0.22f);

        // soft shadow under the tile
        Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadow.setColor(0x38000000);
        shadow.setMaskFilter(new BlurMaskFilter(s * 0.05f, BlurMaskFilter.Blur.NORMAL));
        c.save();
        c.translate(0, s * 0.028f);
        c.drawPath(tile, shadow);
        c.restore();

        c.save();
        c.clipPath(tile);
        // translucent tinted body
        Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        body.setColor(Util.withAlpha(base, night ? 0xB0 : 0xA6));
        c.drawRect(0, 0, s, s, body);

        if (keyed != null) {
            drawSheen(c, s, 255);
            drawGlyphBitmap(c, keyed, s, 0.84f, true);
        } else if (fillTile) {
            // the icon art is its own tile: let it fill the glass, then lay the sheen over it
            Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            c.save();
            c.translate(inset, inset);
            c.scale((s - 2 * inset) / s, (s - 2 * inset) / s);
            drawTile(c, src, s, bp);
            c.restore();
            drawSheen(c, s, 190);
        } else {
            drawSheen(c, s, 255);
            if (src.blank || letterFallback) {
                drawLetter(c, e.label, s, 0xF2FFFFFF);
            } else if (adaptive) {
                AdaptiveIconDrawable ai = (AdaptiveIconDrawable) d;
                drawGlyphShadow(c, ai.getForeground(), s, 0.80f);
                drawLayer(c, ai.getForeground(), s, 0.80f);
            } else {
                float g = s * 0.70f;
                float o = (s - g) / 2f;
                d.setBounds(Math.round(o), Math.round(o), Math.round(o + g), Math.round(o + g));
                d.draw(c);
            }
        }
        c.restore();

        // glass rim: bright upper-left edge, faint lower-right
        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(s * 0.022f);
        rim.setShader(new LinearGradient(0, 0, s, s,
                new int[]{0xCCFFFFFF, 0x1AFFFFFF, 0x1AFFFFFF, 0x70FFFFFF},
                new float[]{0f, 0.42f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(tile, rim);
    }


    // ---------------------------------------------------------------- smoked glass

    /** Looks for the tinted glass icons (a setting; see Colours & Gradient). */
    public static final int LOOK_SMOKED = 0, LOOK_CLEAR = 1, LOOK_FROSTED = 2, LOOK_NEON = 3, LOOK_HOLO = 4,
            LOOK_CHROME = 5, LOOK_ORBS = 6, LOOK_HUD = 7, LOOK_ENGRAVED = 8, LOOK_FLOATING = 9, LOOK_PRISM = 10,
            LOOK_FLOAT_GLASS = 11, LOOK_SKYGLASS = 12, LOOK_DUSKFALL = 13, LOOK_TWOTONE = 14;
    public static final String[] LOOK_NAMES = {"Smoked", "Clear", "Frosted", "Neon", "Holographic", "Chrome", "Orbs",
            "HUD", "Engraved", "Floating", "Prism", "Floating Glass", "Skyglass", "Duskfall", "Two-tone"};
    /**
     * The looks offered in Colours, in order. Orbs, HUD and Engraved are no longer offered (5.0);
     * nor are Smoked, Clear, Frosted, Holographic, Floating and Prism (5.2.1): anyone still on one
     * of those is moved to Chrome (see Prefs).
     */
    public static final int[] LOOK_ORDER = {LOOK_TWOTONE, LOOK_DUSKFALL, LOOK_SKYGLASS, LOOK_FLOAT_GLASS, LOOK_NEON, LOOK_CHROME};
    /** Skyglass's aurora: mint, blue, violet. */
    // Skyglass icon look (5.0), recoloured by Moonglass (5.1): the glyph takes the palette gradient (see Aurora)

    /** Looks drawn as a floating piece of glass with no tile (Floating glass and Skyglass). */
    public static boolean glassGlyphLook(int look) {
        return look == LOOK_FLOAT_GLASS || look == LOOK_SKYGLASS;
    }

    /** A look forced for a preview render (only touched while holding renderLock). */
    private int lookOverride = -1;

    private int look() {
        return lookOverride >= 0 ? lookOverride : LauncherApp.I.prefs.glassLook();
    }

    // Category hues: where each kind of app sits within the gradient (0 is the start colour), and
    // a small lean of hue, cooler for talking and getting around, warmer for media and play.
    // Indexed by Categories.*.
    private static final float[] CAT_POS = {0.00f, 0.10f, 0.45f, 0.40f, 0.20f, 0.15f, 0.05f, 0.30f, 0.25f};
    private static final float[] CAT_HUE = {-10f, -6f, 10f, 14f, 0f, -4f, -12f, 8f, 2f};

    /** The start and end colours for an app of this category. */
    static int[] categoryColours(int cat, int start, int end, boolean grad) {
        if (cat < 0 || cat >= CAT_POS.length) return new int[]{start, end};
        int s = start, e = end;
        if (grad && start != end) {
            float a = CAT_POS[cat];
            s = Util.mix(start, end, a);
            e = Util.mix(start, end, Math.min(1f, a + 0.55f));
        }
        return new int[]{hueShift(s, CAT_HUE[cat]), hueShift(e, CAT_HUE[cat])};
    }

    private static int hueShift(int c, float d) {
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(c, hsv);
        hsv[0] = (hsv[0] + d + 360f) % 360f;
        return android.graphics.Color.HSVToColor(android.graphics.Color.alpha(c), hsv);
    }

    /** Looks drawn on a round tile. */
    public static boolean roundLook(int look) {
        return look == LOOK_ORBS || look == LOOK_HUD;
    }

    /** Looks with no tile at all: the glyph alone. */
    public static boolean bareLook(int look) {
        return look == LOOK_NEON || look == LOOK_FLOATING || look == LOOK_FLOAT_GLASS || look == LOOK_SKYGLASS;
    }

    /** Glyph styles for the tinted glass look (chosen per app in Customize; AUTO decides itself). */
    public static final int STYLE_AUTO = 0, STYLE_SOLID = 1, STYLE_SHADED = 2, STYLE_DETAIL = 3, STYLE_OUTLINE = 4;
    public static final String[] STYLE_NAMES = {"Auto", "Solid", "Shaded", "Detail", "Outline"};

    private static final int KIND_MONO = 0, KIND_KEYED = 1, KIND_LETTER = 2, KIND_FG = 3, KIND_LEGACY = 4;

    /** Draws an app's glyph art (before tinting) under the canvas's current transform. */
    private interface GlyphArt {
        void draw(Canvas c);
    }

    private volatile Bitmap folderTile;
    private volatile String folderTileSig;

    /**
     * Smoked glass: a dark translucent tile with a soft top light, a bevel and a bright rim, and
     * the app's glyph redrawn in the accent gradient. The glyph is sized by its visual weight so
     * every icon looks equally large, and is kept as a separate layer for icon depth.
     */
    private void drawSmoked(Canvas c, Drawable d, Src src, AppEntry e, final int s) {
        if (look() == LOOK_TWOTONE && IconDrawings.of(e) >= 0) {
            drawTwoTone(c, e, s, null, 0);
            return;
        }
        final float inset = s * 0.045f;
        boolean adaptive = d instanceof AdaptiveIconDrawable;
        boolean uniform = LauncherApp.I.prefs.uniformIcons();
        final Bitmap keyed = uniform && src.tile != null ? keyTile(src.layer, src.tile) : null;
        final int look = look();
        // Two-tone has no recoloured pictures: art with no glyph to take out of it becomes a letter
        boolean letterFallback = uniform && src.tile != null && keyed == null
                && (look == LOOK_TWOTONE || Util.luminance(src.tileColor) < 0.25f);
        boolean fillTile = src.tile != null && keyed == null && !letterFallback;
        boolean grad = LauncherApp.I.prefs.glassGradient();
        int startCol = Tint.start();
        int end = grad ? Tint.end() : startCol;
        if (LauncherApp.I.prefs.categoryHues()) {
            int[] ce = categoryColours(e.category, startCol, end, grad);
            startCol = ce[0];
            end = ce[1];
        }
        // gradient: the start colour into the end colour across the glyph; without it, one colour
        // with a little light at the top
        int top = grad ? startCol : Util.mix(startCol, 0xFFFFFFFF, 0.35f);
        int bottom = end;
        int dir = grad ? Tint.direction() : Tint.VERTICAL;

        if (fillTile) {
            // the art is its own tile: map it into the tint inside the glass (it has no separate glyph)
            Bitmap art = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas gc = new Canvas(art);
            gc.translate(inset, inset);
            gc.scale((s - 2 * inset) / s, (s - 2 * inset) / s);
            drawTile(gc, src, s, new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
            tintGlyph(art, top, bottom, true, dir, STYLE_SHADED, LOOK_SMOKED);
            if (look == LOOK_DUSKFALL) {
                // Duskfall: the app's own art, recoloured as folded gradient artwork, on a raised tile
                Bitmap folded = duskGlyph(art, s, 0.91f, 0.50f);
                art.recycle();
                Bitmap tile = duskTile(s);
                c.drawBitmap(tile, 0, 0, null);
                c.drawBitmap(folded, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
                tile.recycle();
                folded.recycle();
                return;
            }
            Bitmap tile = smokedTile(s, art, null, top, bottom, grad, end, bareLook(look) ? LOOK_CLEAR : look);
            art.recycle();
            c.drawBitmap(tile, 0, 0, null);
            tile.recycle();
            return;
        }

        int kind;
        GlyphArt art;
        Drawable mono = adaptive ? ((AdaptiveIconDrawable) d).getMonochrome() : null;
        if (mono != null) {
            kind = KIND_MONO;
            final Drawable m = mono.mutate();
            art = new GlyphArt() {
                @Override
                public void draw(Canvas g) {
                    drawLayer(g, m, s, 0.86f);
                }
            };
        } else if (keyed != null) {
            kind = KIND_KEYED;
            art = new GlyphArt() {
                @Override
                public void draw(Canvas g) {
                    drawGlyphBitmap(g, keyed, s, 0.84f, false);
                }
            };
        } else if (src.blank || letterFallback) {
            kind = KIND_LETTER;
            final String label = e.label;
            art = new GlyphArt() {
                @Override
                public void draw(Canvas g) {
                    drawLetter(g, label, s, 0xFFFFFFFF);
                }
            };
        } else if (adaptive) {
            kind = KIND_FG;
            final Drawable fg = ((AdaptiveIconDrawable) d).getForeground();
            art = new GlyphArt() {
                @Override
                public void draw(Canvas g) {
                    drawLayer(g, fg, s, 0.80f);
                }
            };
        } else {
            kind = KIND_LEGACY;
            final Drawable dd = d;
            art = new GlyphArt() {
                @Override
                public void draw(Canvas g) {
                    float gs = s * 0.70f, o = (s - gs) / 2f;
                    dd.setBounds(Math.round(o), Math.round(o), Math.round(o + gs), Math.round(o + gs));
                    dd.draw(g);
                }
            };
        }
        if (look == LOOK_TWOTONE) {
            drawTwoTone(c, e, s, kind == KIND_LETTER ? null : art, kind);
            return;
        }
        Bitmap glyph = balancedGlyph(art, kind, s);
        int style = styleOverride >= 0 ? styleOverride : Customize.glyphStyle(e);
        if (style == STYLE_AUTO) style = autoStyle(glyph, kind);
        // neon tubes and HUD lines are drawn from the glyph's outline
        if (look == LOOK_NEON || look == LOOK_HUD) style = STYLE_OUTLINE;
        tintGlyph(glyph, top, bottom, false, dir, style, look);
        if (look == LOOK_NEON) neonCore(glyph);
        if (look == LOOK_ENGRAVED) engrave(glyph);
        if (glassGlyphLook(look)) glassify(glyph, look == LOOK_SKYGLASS);
        if (look == LOOK_DUSKFALL) {
            Bitmap folded = duskGlyph(glyph, s, 0.84f, DUSK_GLYPH);
            glyph.recycle();
            glyph = folded;
        }
        Bitmap tile = smokedTile(s, null, glyph, top, bottom, grad, end, look);
        c.drawBitmap(tile, 0, 0, null);
        c.drawBitmap(glyph, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
        // work apps carry a badge drawn over the whole icon, so they stay in one piece; an
        // engraved glyph is cut into the glass, so it doesn't float
        if (!e.isWork) lastLayers = new Layers(tile, glyph);
    }

    // ------------------------------------------------------------------ Two-tone look (5.3)

    /** The tile's corner, and how much of the icon's square the 48-unit drawing covers on a tile and on its own. */
    private static final float TWO_CORNER = 0.274f, TWO_ART = 0.66f * (1f - 2 * 0.11f), TWO_BARE = 0.633f;

    /** An app in two tones: its drawing if it has one, else its own glyph ({@code art}), else its first letter. */
    private void drawTwoTone(Canvas c, AppEntry e, int s, GlyphArt art, int kind) {
        float size = s * (form == BARE ? TWO_BARE : TWO_ART);
        // the raised tile sits a touch up and left of the middle, leaving room for its shadow
        float cx = s / 2f - (form == FULL ? s * 0.012f : 0f), cy = s / 2f - (form == FULL ? s * 0.016f : 0f);
        Bitmap glyph = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas g = new Canvas(glyph);
        g.translate(cx - size / 2f, cy - size / 2f);
        g.scale(size / TwoTone.GRID, size / TwoTone.GRID);
        int id = IconDrawings.of(e);
        if (id >= 0) TwoTone.draw(g, id);
        else {
            int style = styleOverride >= 0 ? styleOverride : Customize.glyphStyle(e);
            Bitmap[] parts = art == null ? null : silhouette(art, kind, style, s, Math.max(24, Math.round(size)));
            if (parts == null) TwoTone.drawLetter(g, e.label);
            else TwoTone.drawGlyph(g, parts[0], parts[1]);
        }
        Bitmap tile = form == BARE ? null : form == GLASS ? TwoTone.glassTile(s, DUSK_INSET, TWO_CORNER) : duskTile(s, TWO_CORNER);
        if (tile != null) c.drawBitmap(tile, 0, 0, null);
        c.drawBitmap(glyph, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
        if (!e.isWork) lastLayers = new Layers(tile, glyph);
    }

    /**
     * An app's glyph (art drawn for an s x s icon) as a silhouette, n x n pixels for the whole 48-unit grid, and (or null) the parts
     * that stand out inside it, such as the symbol on a badge. Null when the art says nothing as a
     * silhouette: a plain disc or square, or a picture that fills its frame.
     */
    private static Bitmap[] silhouette(GlyphArt art, int kind, int style, int s, int n) {
        Bitmap raw = paintArt(art, s, null);
        int[] px = new int[s * s];
        raw.getPixels(px, 0, s, 0, 0, s, s);
        raw.recycle();
        int x0 = s, y0 = s, x1 = -1, y1 = -1;
        double ink = 0;
        for (int y = 0; y < s; y++) {
            for (int x = 0; x < s; x++) {
                int a = px[y * s + x] >>> 24;
                ink += a / 255.0;
                if (a <= 40) continue;
                if (x < x0) x0 = x;
                if (x > x1) x1 = x;
                if (y < y0) y0 = y;
                if (y > y1) y1 = y;
            }
        }
        if (x1 < x0) return null;
        float w = x1 - x0 + 1, h = y1 - y0 + 1, max = Math.max(w, h);
        if (max < s * 0.06f) return null;
        // as big as the drawings: about 30 of the 48 units, thin shapes a little larger, solid ones a little smaller
        float dense = (float) Math.sqrt(ink / (max * max));
        float k = Util.clamp(33.5f - 6.5f * dense, 27.5f, 32.5f) * n / TwoTone.GRID / max;
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setTranslate(-(x0 + x1 + 1) / 2f, -(y0 + y1 + 1) / 2f);
        m.postScale(k, k);
        m.postTranslate(n / 2f, n / 2f);
        Bitmap b = paintArt(art, n, m);
        int[] q = new int[n * n];
        b.getPixels(q, 0, n, 0, 0, n, n);
        b.recycle();
        if (style == STYLE_OUTLINE) {
            outlineAlpha(q, n, n);
            return new Bitmap[]{alphaBitmap(q, n), null};
        }
        // a glyph drawn faintly (a monochrome layer with shades) still counts as a solid shape
        int top = 0;
        for (int p : q) top = Math.max(top, p >>> 24);
        if (top < 24) return null;
        int[] cut = null;
        if (style != STYLE_SOLID && kind != KIND_MONO) {
            cut = new int[q.length];
            int verdict = standsOut(q, cut, n, (float) (ink / (w * h)), style == STYLE_DETAIL);
            if (verdict < 0 && style == STYLE_AUTO) return null;
            if (verdict <= 0) cut = null;
        }
        if (top < 250) for (int i = 0; i < q.length; i++) q[i] = Math.min(255, (q[i] >>> 24) * 255 / top) << 24;
        return new Bitmap[]{alphaBitmap(q, n), cut == null ? null : alphaBitmap(cut, n)};
    }

    /**
     * Finds what stands out from a shape's own main colour (into {@code cut}, as alpha). 1: something
     * does. 0: nothing worth showing, but the outline speaks for itself. -1: a plain or busy block,
     * no use as a silhouette.
     */
    private static int standsOut(int[] px, int[] cut, int n, float fill, boolean asked) {
        int[] mode = dominant(px);
        // a disc, a square, a shield: nothing about the outline itself says which app this is
        boolean block = fill > 0.76f && solidity(px, n) > 0.965f;
        if (mode == null) return block ? -1 : 0;
        int solid = 0, out = 0, busy = 0;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                int i = y * n + x, p = px[i], a = p >>> 24;
                if (a < 40) continue;
                float t = Util.clamp((colourDistance(p, mode[0], mode[1], mode[2]) - 0.16f) / 0.18f, 0f, 1f);
                t = t * t * (3f - 2f * t);
                cut[i] = Math.round(a * t) << 24;
                if (a <= 200) continue;
                solid++;
                if (t > 0.5f) out++;
                if (x + 1 < n && (px[i + 1] >>> 24) > 200 && Math.abs(Util.luminance(p) - Util.luminance(px[i + 1])) > 0.14f) busy++;
            }
        }
        if (solid < 20) return block ? -1 : 0;
        float part = out / (float) solid;
        if (asked) return part > 0.01f ? 1 : 0;
        if (busy / (float) solid > 0.2f) return block ? -1 : 0;
        if (part > 0.03f && part < (block ? 0.58f : 0.42f)) return 1;
        return block ? -1 : 0;
    }

    /** How much of its own convex outline a shape fills: 1 for a disc or a square, less with a hole or a notch. */
    private static float solidity(int[] px, int n) {
        int[] hx = new int[2 * n + 2], hy = new int[2 * n + 2];
        long area = 0;
        double hull = 0;
        for (int side = 0; side < 2; side++) {
            int k = 0;
            // the outermost pixel edge of every row, down one side, keeping only the turns outward
            for (int y = 0; y < n; y++) {
                int l = -1, r = -1;
                for (int x = 0; x < n; x++) {
                    if ((px[y * n + x] >>> 24) < 128) continue;
                    if (l < 0) l = x;
                    r = x;
                    if (side == 0) area++;
                }
                if (l < 0) continue;
                int e = side == 0 ? -l : r + 1; // mirrored on the left, so both sides turn the same way
                while (k >= 2 && (long) (hx[k - 1] - hx[k - 2]) * (y - hy[k - 2]) <= (long) (e - hx[k - 2]) * (hy[k - 1] - hy[k - 2])) k--;
                hx[k] = e;
                hy[k++] = y;
            }
            for (int i = 1; i < k; i++) hull += (hx[i] + hx[i - 1]) / 2.0 * (hy[i] - hy[i - 1]);
            if (k > 0) hull += (hx[0] + hx[k - 1]) / 2.0; // the first and last half rows
        }
        return hull <= 0 ? 1f : (float) (area / hull);
    }

    private static Bitmap alphaBitmap(int[] px, int n) {
        Bitmap b = Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888);
        Bitmap a = b.extractAlpha();
        b.recycle();
        return a;
    }

    /**
     * The glass itself, in the chosen look: shadow, body (tinted toward the wallpaper when the
     * colours follow it), top light, a bevel that gives the slab thickness, an inner rim, then the
     * glyph's shadow and glow, and the rim. Round looks use a circle; bare looks (neon, floating)
     * have no tile, only the glyph's light and shadow. {@code inner} is art drawn inside the glass
     * (a tile-shaped icon); {@code glyph} is only used for its shadow and glow.
     */
    private static Bitmap smokedTile(int s, Bitmap inner, Bitmap glyph, int top, int bottom, boolean grad, int end, int look) {
        if (look == LOOK_DUSKFALL) return duskTile(s);
        if (look == LOOK_TWOTONE) return duskTile(s, TWO_CORNER);
        Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        int mid = Util.mix(top, bottom, 0.5f);
        if (bareLook(look)) {
            if (glyph == null) return out;
            Bitmap alpha = glyph.extractAlpha();
            if (look == LOOK_NEON) {
                // the tube's light: a wide soft halo and a tighter bright one
                Paint g1 = new Paint(Paint.ANTI_ALIAS_FLAG);
                g1.setColor(Util.withAlpha(mid, 0x8C));
                g1.setMaskFilter(new BlurMaskFilter(s * 0.07f, BlurMaskFilter.Blur.NORMAL));
                c.drawBitmap(alpha, 0, 0, g1);
                Paint g2 = new Paint(Paint.ANTI_ALIAS_FLAG);
                g2.setColor(Util.withAlpha(Util.mix(mid, 0xFFFFFFFF, 0.2f), 0xC8));
                g2.setMaskFilter(new BlurMaskFilter(s * 0.025f, BlurMaskFilter.Blur.NORMAL));
                c.drawBitmap(alpha, 0, 0, g2);
            } else if (glassGlyphLook(look)) {
                // a soft dark drop shadow so the glass reads on any wallpaper; Floating glass also has
                // a gentle glow in its tint. Moonglass allows no glows beyond its three effects, so the
                // Skyglass look (Ev's icons) keeps only the shadow.
                boolean sky = look == LOOK_SKYGLASS;
                int glowA = mid, glowB = Util.mix(mid, 0xFFFFFFFF, 0.2f);
                Paint drop = new Paint(Paint.ANTI_ALIAS_FLAG);
                drop.setColor(sky ? 0x80000000 : 0x66000000);
                drop.setMaskFilter(new BlurMaskFilter(s * 0.04f, BlurMaskFilter.Blur.NORMAL));
                c.drawBitmap(alpha, 0, s * 0.045f, drop);
                if (sky) {
                    // nothing more: no glow
                } else {
                int ga = Math.max(0x30, Math.min(0x70, Tint.glowAlpha()));
                Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
                glow.setShader(new LinearGradient(0, s, s, 0, Util.withAlpha(glowA, ga), Util.withAlpha(glowB, ga),
                        Shader.TileMode.CLAMP));
                glow.setMaskFilter(new BlurMaskFilter(s * 0.09f, BlurMaskFilter.Blur.NORMAL));
                c.drawBitmap(alpha, 0, s * 0.02f, glow);
                }
            } else {
                // floating: a soft shadow well below the glyph, and a gentle glow in its colours
                Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG);
                sh.setColor(0x8C000000);
                sh.setMaskFilter(new BlurMaskFilter(s * 0.035f, BlurMaskFilter.Blur.NORMAL));
                c.drawBitmap(alpha, 0, s * 0.05f, sh);
                if (Tint.glowAlpha() > 0) {
                    Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
                    glow.setColor(Util.withAlpha(mid, Math.min(255, Tint.glowAlpha() + 0x20)));
                    glow.setMaskFilter(new BlurMaskFilter(s * 0.08f, BlurMaskFilter.Blur.NORMAL));
                    c.drawBitmap(alpha, 0, 0, glow);
                }
            }
            alpha.recycle();
            return out;
        }

        boolean round = roundLook(look);
        Path tile = tilePath(s, look);
        float r = s / 2f - s * 0.045f;

        Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadow.setColor(look == LOOK_ORBS ? 0x66000000 : 0x4A000000);
        shadow.setMaskFilter(new BlurMaskFilter(s * 0.055f, BlurMaskFilter.Blur.NORMAL));
        c.save();
        c.translate(0, s * 0.03f);
        c.drawPath(tile, shadow);
        c.restore();

        // body colours, top and bottom, and how strong the top light, bevel and rim are
        int bodyTop, bodyBottom, sheen = 215;
        float bevelK = 1f, rimK = 1f;
        switch (look) {
            case LOOK_CLEAR: bodyTop = 0x40404C5A; bodyBottom = 0x60141A22; sheen = 255; bevelK = 0.8f; rimK = 1.2f; break;
            case LOOK_FROSTED: bodyTop = 0xB04A5462; bodyBottom = 0xC0262E38; sheen = 180; rimK = 0.8f; break;
            case LOOK_HOLO: bodyTop = 0xB0161A22; bodyBottom = 0xC80A0C10; sheen = 128; break;
            case LOOK_CHROME: bodyTop = 0xE0181C22; bodyBottom = 0xF0060709; sheen = 115; bevelK = 1.2f; rimK = 0.7f; break;
            case LOOK_ENGRAVED: bodyTop = 0xC0505A66; bodyBottom = 0xD0222830; sheen = 200; break;
            case LOOK_PRISM: bodyTop = 0x9A303A48; bodyBottom = 0xB4101620; break;
            case LOOK_ORBS: bodyTop = 0xD81A2130; bodyBottom = 0xE80C1018; sheen = 0; bevelK = 0f; rimK = 0f; break;
            case LOOK_HUD: bodyTop = 0x8C081018; bodyBottom = 0x8C081018; sheen = 0; bevelK = 0f; rimK = 0f; break;
            default: bodyTop = 0xA6364250; bodyBottom = 0xBC121820; break;
        }
        int wall = Tint.glassTint();
        if (wall != 0 && look != LOOK_HUD) {
            bodyTop = Util.withAlpha(Util.mix(bodyTop | 0xFF000000, wall, 0.34f), bodyTop >>> 24);
            bodyBottom = Util.withAlpha(Util.mix(bodyBottom | 0xFF000000, wall, 0.24f), bodyBottom >>> 24);
        }

        c.save();
        c.clipPath(tile);
        Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        body.setShader(new LinearGradient(0, 0, 0, s, bodyTop, bodyBottom, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, s, s, body);
        if (look == LOOK_ORBS) {
            // a bubble: light gathers toward the edge, tinted with the glyph colours
            Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
            edge.setShader(new RadialGradient(s / 2f, s / 2f, r, new int[]{0x00000000, 0x00000000, Util.withAlpha(mid, 0x60)},
                    new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, s, s, edge);
        }
        if (sheen > 0) drawSheen(c, s, sheen);
        if (look == LOOK_FROSTED) {
            // frost: a milky haze and fine grain
            Paint haze = new Paint(Paint.ANTI_ALIAS_FLAG);
            haze.setColor(0x14FFFFFF);
            c.drawRect(0, 0, s, s, haze);
            Paint grain = new Paint(Paint.ANTI_ALIAS_FLAG);
            grain.setShader(new android.graphics.BitmapShader(GlassDrawable.noiseTile(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
            c.drawRect(0, 0, s, s, grain);
        }
        if (inner != null) c.drawBitmap(inner, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));

        if (bevelK > 0f) {
            // thickness: a bevel along the inside of the edge, lit at the top and shadowed at the bottom
            Paint bevel = new Paint(Paint.ANTI_ALIAS_FLAG);
            bevel.setStyle(Paint.Style.STROKE);
            bevel.setStrokeWidth(s * 0.075f);
            bevel.setShader(new LinearGradient(0, 0, 0, s, new int[]{0x2EFFFFFF, 0x00FFFFFF, 0x00000000, 0x46000000},
                    new float[]{0f, 0.3f, 0.6f, 1f}, Shader.TileMode.CLAMP));
            bevel.setAlpha(Math.round(255 * Math.min(1f, bevelK)));
            c.drawPath(tile, bevel);
            // a faint second rim just inside the edge, where light would catch the glass's thickness
            Path innerPath = new Path(tile);
            android.graphics.Matrix im = new android.graphics.Matrix();
            float k = 1f - 0.075f;
            im.setScale(k, k, s / 2f, s / 2f);
            innerPath.transform(im);
            Paint innerRim = new Paint(Paint.ANTI_ALIAS_FLAG);
            innerRim.setStyle(Paint.Style.STROKE);
            innerRim.setStrokeWidth(Math.max(1f, s * 0.009f));
            innerRim.setShader(new LinearGradient(0, 0, 0, s, new int[]{0x3CFFFFFF, 0x0CFFFFFF, 0x06FFFFFF},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            c.drawPath(innerPath, innerRim);
        }

        if (glyph != null && look != LOOK_ENGRAVED) {
            Bitmap alpha = glyph.extractAlpha();
            if (look != LOOK_HUD) {
                // the glyph's shadow lies on the glass (it stays put while the glyph floats with tilt)
                Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG);
                sh.setColor(0x6E000000);
                sh.setMaskFilter(new BlurMaskFilter(Math.max(1f, s * 0.022f), BlurMaskFilter.Blur.NORMAL));
                c.drawBitmap(alpha, 0, s * 0.026f, sh);
            }
            int ga = look == LOOK_HUD ? 0x66 : (look == LOOK_CHROME ? Tint.glowAlpha() / 3 : Tint.glowAlpha());
            if (ga > 0) {
                // a soft coloured glow, as if the glyph lit the glass from inside
                Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
                glow.setColor(Util.withAlpha(mid, ga));
                glow.setMaskFilter(new BlurMaskFilter(s * (look == LOOK_HUD ? 0.03f : 0.07f), BlurMaskFilter.Blur.NORMAL));
                c.drawBitmap(alpha, 0, 0, glow);
            }
            alpha.recycle();
        }
        if (look == LOOK_ORBS) {
            // the bubble's highlight, high on the left
            Paint hl = new Paint(Paint.ANTI_ALIAS_FLAG);
            float hx = s / 2f - r * 0.32f, hy = s / 2f - r * 0.45f;
            hl.setShader(new RadialGradient(hx, hy, r * 0.5f, new int[]{0x8CFFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, s, s, hl);
        }
        c.restore();

        if (look == LOOK_HUD) {
            // an instrument dial: a glowing ring, tick marks and a bright arc
            Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(Math.max(1.5f, s * 0.012f));
            ring.setColor(Util.withAlpha(top, 0x59));
            ring.setMaskFilter(new BlurMaskFilter(s * 0.03f, BlurMaskFilter.Blur.NORMAL));
            c.drawCircle(s / 2f, s / 2f, r, ring);
            ring.setMaskFilter(null);
            ring.setColor(Util.withAlpha(top, 0xE6));
            c.drawCircle(s / 2f, s / 2f, r, ring);
            Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
            tick.setStrokeWidth(Math.max(1f, s * 0.008f));
            tick.setColor(Util.withAlpha(top, 0x8C));
            for (int a = 0; a < 360; a += 15) {
                double rad = Math.toRadians(a);
                float r0 = r * 0.86f, r1 = r * 0.93f;
                c.drawLine(s / 2f + (float) Math.cos(rad) * r0, s / 2f + (float) Math.sin(rad) * r0,
                        s / 2f + (float) Math.cos(rad) * r1, s / 2f + (float) Math.sin(rad) * r1, tick);
            }
            Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
            arc.setStyle(Paint.Style.STROKE);
            arc.setStrokeCap(Paint.Cap.ROUND);
            arc.setStrokeWidth(Math.max(1.5f, s * 0.014f));
            arc.setColor(0xE6FFFFFF);
            c.drawArc(new RectF(s / 2f - r, s / 2f - r, s / 2f + r, s / 2f + r), 200f, 100f, false, arc);
            return out;
        }
        if (look == LOOK_ORBS) {
            Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
            rim.setStyle(Paint.Style.STROKE);
            rim.setStrokeWidth(Math.max(1f, s * 0.01f));
            rim.setColor(0x59FFFFFF);
            c.drawCircle(s / 2f, s / 2f, r, rim);
            return out;
        }
        if (look == LOOK_PRISM) {
            // light split by the glass edge: red, green and blue rims, a hair apart
            int[] cols = {0x8CFF4066, 0x8C4DFF99, 0x8C4D80FF};
            float[] off = {-s * 0.009f, 0f, s * 0.009f};
            for (int i = 0; i < 3; i++) {
                Paint pr = new Paint(Paint.ANTI_ALIAS_FLAG);
                pr.setStyle(Paint.Style.STROKE);
                pr.setStrokeWidth(s * 0.016f);
                pr.setColor(cols[i]);
                c.save();
                c.translate(off[i], off[i]);
                c.drawPath(tile, pr);
                c.restore();
            }
            return out;
        }
        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(s * 0.024f);
        rim.setShader(new LinearGradient(0, 0, s, s,
                new int[]{0xB8FFFFFF, 0x38FFFFFF, 0x2CFFFFFF, grad ? Util.withAlpha(Util.mix(end, 0xFFFFFFFF, 0.35f), 0x80) : 0x60FFFFFF},
                new float[]{0f, 0.4f, 0.65f, 1f}, Shader.TileMode.CLAMP));
        rim.setAlpha(Math.round(255 * Math.min(1f, rimK)));
        c.drawPath(tile, rim);
        if (rimK > 1f) {
            rim.setAlpha(Math.round(255 * (rimK - 1f)));
            c.drawPath(tile, rim);
        }
        return out;
    }

    /**
     * Floating glass: the glyph itself becomes a piece of glass in the gradient. Its body is
     * see-through, brighter toward the top; light catches the edges that face the top left and
     * the far edges sink into a deeper tint; a soft diagonal reflection runs across it.
     */
    // ------------------------------------------------------------------ Duskfall look (5.2)

    /** The Duskfall tile inside an s x s icon: inset so its (scaled) shadow stack fits, 24% corners. */
    private static final float DUSK_INSET = 0.11f, DUSK_CORNER = 0.24f, DUSK_GLYPH = 0.58f;

    /**
     * Duskfall's raised app tile (section 01 and 07): #0A0E18 with the 145-degree sheen, inset
     * edges and the shadow stack, scaled to the icon (the stack is drawn at about a third of its
     * card size so it stays inside the icon's square).
     */
    static Bitmap duskTile(int s) {
        return duskTile(s, DUSK_CORNER);
    }

    private static Bitmap duskTile(int s, float corner) {
        Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        float in = s * DUSK_INSET, w = s - 2 * in;
        RectF r = new RectF(in - s * 0.012f, in - s * 0.016f, s - in - s * 0.012f, s - in - s * 0.016f);
        float rad = w * corner;
        float u = w / 54f * 0.36f; // one dp of the standard's shadow geometry, scaled to fit
        Path shape = new Path();
        shape.addRoundRect(r, rad, rad, Path.Direction.CW);
        // outer layers: upper light, cast shadow, contact shadow (never under the tile itself)
        float[][] outer = {{-5, -6, 16, 0}, {8, 11, 19, -3}, {2, 4, 6, 0}};
        int[] col = {0x1CFFFFFF, 0xCF000000, 0x61000000};
        c.save();
        c.clipOutPath(shape);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < outer.length; i++) {
            float k = i == 2 ? 2.2f : 1f; // the contact shadow keeps its weight at icon scale
            float sig = outer[i][2] * u * k / 2f;
            p.setColor(col[i]);
            p.setMaskFilter(sig > 0.5f ? new BlurMaskFilter((sig - 0.5f) / 0.57735f, BlurMaskFilter.Blur.NORMAL) : null);
            float sp = outer[i][3] * u * k;
            RectF sr = new RectF(r);
            sr.inset(-sp, -sp);
            sr.offset(outer[i][0] * u * k, outer[i][1] * u * k);
            c.drawRoundRect(sr, Math.max(0, rad + sp), Math.max(0, rad + sp), p);
        }
        c.restore();
        p.setMaskFilter(null);
        p.setColor(Raised.SOLID);
        c.drawPath(shape, p);
        p.setColor(0xFFFFFFFF);
        p.setShader(Raised.sheen(r.left, r.top, r.width(), r.height()));
        c.drawPath(shape, p);
        p.setShader(null);
        // inset edges: light top and left, soft dark bottom and right
        c.save();
        c.clipPath(shape);
        float one = Math.max(1f, s / 120f);
        float[][] edges = {{one, one}, {-one * 0.8f, -one * 1.6f}, {-one * 1.6f, -one * 3.2f}};
        int[] ec = {0x26FFFFFF, 0x24000000, 0x14000000};
        for (int i = 0; i < edges.length; i++) {
            Path moved = new Path();
            shape.offset(edges[i][0], edges[i][1], moved);
            Path ring = new Path();
            ring.addRect(-s, -s, 2 * s, 2 * s, Path.Direction.CW);
            ring.op(moved, Path.Op.DIFFERENCE);
            p.setColor(ec[i]);
            c.drawPath(ring, p);
        }
        c.restore();
        return out;
    }

    /**
     * Folded gradient artwork (section 07): the glyph's shape filled with the Duskfall gradient on
     * the diagonal (#BAF8F0, #B4C0FF at 55%, #E4C0F4), lighter on the half facing the light (above
     * and left) and a touch deeper on the other, like a sheet folded along the diagonal; then
     * scaled into the tile.
     */
    static Bitmap duskGlyph(Bitmap glyph, int s, float artFrac, float target) {
        int w = glyph.getWidth(), h = glyph.getHeight();
        Bitmap alpha = glyph.extractAlpha();
        // the glyph's own bounds, so the gradient spans the shape and not the empty square
        int[] px = new int[w * h];
        glyph.getPixels(px, 0, w, 0, 0, w, h);
        int x0 = w, y0 = h, x1 = -1, y1 = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if ((px[y * w + x] >>> 24) > 24) {
                    if (x < x0) x0 = x;
                    if (x > x1) x1 = x;
                    if (y < y0) y0 = y;
                    if (y > y1) y1 = y;
                }
            }
        }
        if (x1 < x0) {
            x0 = 0;
            y0 = 0;
            x1 = w;
            y1 = h;
        }
        Bitmap col = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(col);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        c.drawBitmap(alpha, 0, 0, p);
        p.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN));
        p.setShader(new LinearGradient(x0, y0, x1, y1, new int[]{Aurora.A1, Aurora.A2, Aurora.A3},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        // the fold: the half toward the light a little paler, the far half a little deeper
        p.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_ATOP));
        p.setShader(null);
        Path near = new Path();
        float cx = (x0 + x1) / 2f, cy = (y0 + y1) / 2f;
        // the line through the centre at 45 degrees (top right to bottom left): everything above-left of it
        float d = (x1 - x0) + (y1 - y0);
        near.moveTo(cx + d, cy - d);
        near.lineTo(cx - d, cy + d);
        near.lineTo(cx - 2 * d, cy - 2 * d);
        near.close();
        p.setColor(0x2EFFFFFF);
        c.drawPath(near, p);
        Path far = new Path();
        far.moveTo(cx + d, cy - d);
        far.lineTo(cx - d, cy + d);
        far.lineTo(cx + 2 * d, cy + 2 * d);
        far.close();
        p.setColor(0x1A3A2A6A);
        c.drawPath(far, p);
        alpha.recycle();
        // into the tile: centred on it, {@code target} of the icon (the art fills artFrac of its square)
        Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas oc = new Canvas(out);
        float k = target / artFrac;
        float tx = s / 2f - s * 0.012f, ty = s / 2f - s * 0.016f;
        oc.translate(tx, ty);
        oc.scale(k * s / w, k * s / h);
        oc.translate(-w / 2f, -h / 2f);
        oc.drawBitmap(col, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
        col.recycle();
        return out;
    }

    private static void glassify(Bitmap b, boolean sky) {
        // Skyglass keeps more of the aurora: less white light, a firmer body
        float bodyK = sky ? 0.16f : 0.55f, bandK = sky ? 0.16f : 0.3f, litK = sky ? 0.5f : 0.85f, floor = sky ? 0.92f : 0.5f;
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        int d = Math.max(1, Math.round(h * 0.016f));
        int bx0 = w, by0 = h, bx1 = -1, by1 = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if ((px[y * w + x] >>> 24) > 24) {
                    if (x < bx0) bx0 = x;
                    if (x > bx1) bx1 = x;
                    if (y < by0) by0 = y;
                    if (y > by1) by1 = y;
                }
            }
        }
        if (bx1 < bx0) return;
        float bw = Math.max(1, bx1 - bx0), bh = Math.max(1, by1 - by0);
        int[] out = new int[px.length];
        for (int y = 0; y < h; y++) {
            float t = Util.clamp((y - by0) / bh, 0f, 1f);
            for (int x = 0; x < w; x++) {
                int i = y * w + x, p = px[i], a = p >>> 24;
                if (a == 0) continue;
                float u = Util.clamp((x - bx0) / bw, 0f, 1f);
                int tl = x - d >= 0 && y - d >= 0 ? px[i - d * w - d] >>> 24 : 0;
                int br = x + d < w && y + d < h ? px[i + d * w + d] >>> 24 : 0;
                float lit = Math.max(0, a - tl) / 255f, dark = Math.max(0, a - br) / 255f;
                int col = p | 0xFF000000;
                // body light: brighter toward the top
                col = Util.mix(col, 0xFFFFFFFF, Math.max(0f, 0.45f - t) * bodyK);
                // a soft diagonal reflection
                float diag = (u + t) / 2f;
                float band = smooth(0.46f, 0.54f, diag) * (1f - smooth(0.58f, 0.68f, diag));
                col = Util.mix(col, 0xFFFFFFFF, band * bandK);
                // lit edges facing the light, deeper edges away from it
                col = Util.mix(col, 0xFFFFFFFF, lit * litK);
                col = Util.mix(col, Util.mix(col, 0xFF061020, 0.55f), dark * 0.45f);
                float edge = Math.max(lit, dark);
                float k = Util.clamp(floor + (1f - floor) * edge + band * 0.14f + Math.max(0f, 0.3f - t) * 0.2f, 0f, 1f);
                out[i] = (Math.round(a * k) << 24) | (col & 0xFFFFFF);
            }
        }
        b.setPixels(out, 0, w, 0, 0, w, h);
    }

    private static float smooth(float lo, float hi, float v) {
        float t = Util.clamp((v - lo) / (hi - lo), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    /** Neon: the middle of each line glows nearly white, like a lit tube. */
    private static void neonCore(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        for (int i = 0; i < px.length; i++) {
            int p = px[i], a = p >>> 24;
            if (a == 0) continue;
            float k = Util.clamp((a / 255f - 0.5f) * 1.6f, 0f, 1f) * 0.55f;
            px[i] = (Util.mix(p | 0xFF000000, 0xFFFFFFFF, k) & 0xFFFFFF) | (a << 24);
        }
        b.setPixels(px, 0, w, 0, 0, w, h);
    }

    /** Engraved: the glyph becomes a dark cut in the glass, with light catching its lower edge. */
    private static void engrave(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        int d = Math.max(1, Math.round(h * 0.012f));
        int[] out = new int[px.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int a = px[i] >>> 24;
                int above = y - d >= 0 ? px[i - d * w] >>> 24 : 0;
                int lit = Math.max(0, above - a);
                if (a > 0) {
                    // the cut, darker toward its top edge where the glass shades it
                    int top = y - d >= 0 ? px[i - d * w] >>> 24 : 0;
                    int shade = a > 0 && top < a ? 0x05 : 0x0E;
                    out[i] = (Math.round(a * 0.88f) << 24) | (shade << 16) | ((shade + 2) << 8) | (shade + 6);
                }
                if (lit > 0) {
                    int la = Math.round(lit * 0.55f);
                    int base = out[i] >>> 24;
                    if (la > base) out[i] = (la << 24) | 0xFFFFFF;
                }
            }
        }
        b.setPixels(out, 0, w, 0, 0, w, h);
    }

    /** An empty smoked-glass tile (for folders), cached for the current size and colours. */
    public Bitmap emptyTile(int s) {
        boolean grad = LauncherApp.I.prefs.glassGradient();
        int look = LauncherApp.I.prefs.glassLook();
        String sig = s + "|" + Tint.signature() + "|" + grad + "|" + look + "|" + Aurora.palette();
        Bitmap t = folderTile;
        if (t != null && sig.equals(folderTileSig)) return t;
        int startCol = Tint.start();
        int end = grad ? Tint.end() : startCol;
        int top = grad ? startCol : Util.mix(startCol, 0xFFFFFFFF, 0.35f);
        // a folder needs something to hold its apps: the bare looks use clear glass
        t = smokedTile(s, null, null, top, end, grad, end, bareLook(look) ? LOOK_CLEAR : look);
        folderTile = t;
        folderTileSig = sig;
        return t;
    }

    private static Bitmap paintArt(GlyphArt art, int s, android.graphics.Matrix m) {
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas g = new Canvas(b);
        if (m != null) g.concat(m);
        art.draw(g);
        return b;
    }

    /**
     * Draws the glyph so it looks as big as every other app's: scaled by its visual weight (its
     * extent, softened by how much ink it has, so thin outlines grow a little and solid shapes
     * don't dominate) and centred on its optical middle. Art that runs off the edges (a
     * full-bleed foreground) is left as it is.
     */
    private static Bitmap balancedGlyph(GlyphArt art, int kind, int s) {
        Bitmap raw = paintArt(art, s, null);
        if (kind == KIND_LETTER) return raw;
        int[] px = new int[s * s];
        raw.getPixels(px, 0, s, 0, 0, s, s);
        int bx0 = s, by0 = s, bx1 = -1, by1 = -1;
        double ink = 0, mx = 0, my = 0;
        for (int y = 0; y < s; y++) {
            for (int x = 0; x < s; x++) {
                int a = px[y * s + x] >>> 24;
                if (a == 0) continue;
                double af = a / 255.0;
                ink += af;
                mx += x * af;
                my += y * af;
                if (a > 24) {
                    if (x < bx0) bx0 = x;
                    if (x > bx1) bx1 = x;
                    if (y < by0) by0 = y;
                    if (y > by1) by1 = y;
                }
            }
        }
        if (bx1 < bx0 || ink < 4) return raw;
        if (bx0 <= 1 || by0 <= 1 || bx1 >= s - 2 || by1 >= s - 2) return raw;
        mx /= ink;
        my /= ink;
        float bw = bx1 - bx0 + 1, bh = by1 - by0 + 1, maxDim = Math.max(bw, bh);
        double metric = Math.pow(maxDim, 0.8) * Math.pow(Math.max(1.0, Math.sqrt(ink)), 0.2);
        float f = (float) (0.50 * s / metric);
        f = Util.clamp(f, 0.72f, 1.45f);
        f = Math.min(f, 0.70f * s / maxDim);
        float ox = 0.8f * (bx0 + bx1 + 1) / 2f + 0.2f * (float) mx;
        float oy = 0.8f * (by0 + by1 + 1) / 2f + 0.2f * (float) my;
        if (Math.abs(f - 1f) < 0.015f && Math.abs(ox - s / 2f) < 0.6f && Math.abs(oy - s / 2f) < 0.6f) return raw;
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setTranslate(-ox, -oy);
        m.postScale(f, f);
        m.postTranslate(s / 2f, s / 2f);
        raw.recycle();
        return paintArt(art, s, m);
    }

    private static float colourDistance(int p, int r, int g, int b) {
        float dr = ((p >> 16) & 0xFF) - r, dg = ((p >> 8) & 0xFF) - g, db = (p & 0xFF) - b;
        return (float) Math.sqrt(dr * dr + dg * dg + db * db) / 441.7f;
    }

    private static float colourDistance(int p, int q) {
        return colourDistance(p, (q >> 16) & 0xFF, (q >> 8) & 0xFF, q & 0xFF);
    }

    /** The most common colour among a glyph's solid pixels (as r, g, b), or null if there are none. */
    private static int[] dominant(int[] px) {
        int[] hist = new int[4096];
        int n = 0;
        for (int p : px) {
            if ((p >>> 24) <= 200) continue;
            hist[(((p >> 20) & 15) << 8) | (((p >> 12) & 15) << 4) | ((p >> 4) & 15)]++;
            n++;
        }
        if (n == 0) return null;
        int best = 0;
        for (int i = 1; i < hist.length; i++) if (hist[i] > hist[best]) best = i;
        return new int[]{((best >> 8) & 15) * 16 + 8, ((best >> 4) & 15) * 16 + 8, (best & 15) * 16 + 8};
    }

    /**
     * Chooses how to draw a glyph when the app hasn't been set by hand: monochrome icons and
     * letters as solid shapes; a solid badge or disc with a symbol inside (which would otherwise
     * become a blank blob) as detail; busy illustrations as a clean silhouette; the rest shaded.
     */
    private static int autoStyle(Bitmap g, int kind) {
        if (kind == KIND_MONO || kind == KIND_LETTER) return STYLE_SOLID;
        int w = g.getWidth(), h = g.getHeight();
        int[] px = new int[w * h];
        g.getPixels(px, 0, w, 0, 0, w, h);
        int bx0 = w, by0 = h, bx1 = -1, by1 = -1, solid = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int a = px[y * w + x] >>> 24;
                if (a > 24) {
                    if (x < bx0) bx0 = x;
                    if (x > bx1) bx1 = x;
                    if (y < by0) by0 = y;
                    if (y > by1) by1 = y;
                }
                if (a > 200) solid++;
            }
        }
        if (solid < 50 || bx1 < bx0) return STYLE_SHADED;
        float fill = solid / (float) ((bx1 - bx0 + 1) * (by1 - by0 + 1));
        int[] mode = dominant(px);
        if (mode == null) return STYLE_SHADED;
        int far = 0, sharp = 0, busy = 0;
        for (int y = 0; y < h - 1; y++) {
            for (int x = 0; x < w - 1; x++) {
                int i = y * w + x, p = px[i];
                if ((p >>> 24) <= 200) continue;
                if (colourDistance(p, mode[0], mode[1], mode[2]) > 0.18f) far++;
                int[] nb = {px[i + 1], px[i + w]};
                for (int q : nb) {
                    if ((q >>> 24) <= 200) continue;
                    if (colourDistance(p, q) > 0.25f) sharp++;
                    if (Math.abs(Util.luminance(p) - Util.luminance(q)) > 0.14f) busy++;
                }
            }
        }
        float spread = far / (float) solid, sharpD = sharp / (float) solid, busyD = busy / (float) solid;
        if (fill > 0.72f && spread > 0.04f && spread < 0.55f && sharpD > 0.012f) return STYLE_DETAIL;
        if (busyD > 0.22f) return STYLE_SOLID;
        return STYLE_SHADED;
    }

    /**
     * Detail: the glyph's own base colour turns into faint glass and what stands out from it (the
     * symbol on a badge) becomes the glyph, with a light outline keeping the badge's shape.
     */
    private static void detailAlpha(int[] px, int w, int h) {
        int[] mode = dominant(px);
        if (mode == null) return;
        int r = Math.max(1, Math.round(w * 0.012f));
        int[] out = new int[px.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x, p = px[i], a = p >>> 24;
                if (a == 0) continue;
                float d = colourDistance(p, mode[0], mode[1], mode[2]);
                float t = Util.clamp((d - 0.14f) / 0.20f, 0f, 1f);
                t = t * t * (3f - 2f * t);
                boolean edge = x - r < 0 || x + r >= w || y - r < 0 || y + r >= h
                        || (px[i - r] >>> 24) < 96 || (px[i + r] >>> 24) < 96
                        || (px[i - r * w] >>> 24) < 96 || (px[i + r * w] >>> 24) < 96;
                float k = Math.max(0.16f, Math.max(t, edge ? 0.85f : 0f));
                out[i] = (Math.round(a * k) << 24) | (p & 0xFFFFFF);
            }
        }
        System.arraycopy(out, 0, px, 0, px.length);
    }

    /** Outline: the edges of the glyph's shape and of its inner colours, as fine lines. */
    private static void outlineAlpha(int[] px, int w, int h) {
        int n = w * h;
        float[] A = new float[n], L = new float[n];
        for (int i = 0; i < n; i++) {
            float a = (px[i] >>> 24) / 255f;
            A[i] = a;
            L[i] = a * Util.luminance(px[i]);
        }
        float[] mag = new float[n];
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                int i = y * w + x;
                float gxa = A[i - w + 1] + 2 * A[i + 1] + A[i + w + 1] - A[i - w - 1] - 2 * A[i - 1] - A[i + w - 1];
                float gya = A[i + w - 1] + 2 * A[i + w] + A[i + w + 1] - A[i - w - 1] - 2 * A[i - w] - A[i - w + 1];
                float gxl = L[i - w + 1] + 2 * L[i + 1] + L[i + w + 1] - L[i - w - 1] - 2 * L[i - 1] - L[i + w - 1];
                float gyl = L[i + w - 1] + 2 * L[i + w] + L[i + w + 1] - L[i - w - 1] - 2 * L[i - w] - L[i - w + 1];
                float m = Math.max((float) Math.sqrt(gxa * gxa + gya * gya), 1.4f * (float) Math.sqrt(gxl * gxl + gyl * gyl)) / 4f;
                mag[i] = Util.clamp(m * 2.4f, 0f, 1f);
            }
        }
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float best = 0f;
                for (int dy = -1; dy <= 1; dy++) {
                    int yy = y + dy;
                    if (yy < 0 || yy >= h) continue;
                    for (int dx = -1; dx <= 1; dx++) {
                        int xx = x + dx;
                        if (xx < 0 || xx >= w) continue;
                        best = Math.max(best, mag[yy * w + xx]);
                    }
                }
                px[y * w + x] = (Math.round(best * 255f) << 24) | 0xFFFFFF;
            }
        }
    }

    /**
     * Recolours a glyph bitmap in place with the gradient. Its shape (alpha) is kept or, for the
     * detail and outline styles, re-derived first; the shaded style keeps the glyph's own light and
     * dark areas as light and dim tint. With {@code duotone} the whole bitmap is an opaque tile and
     * its brightness maps the tint between a dark base and the light end.
     */
    private static void tintGlyph(Bitmap b, int top, int bottom, boolean duotone, int dir, int style, int look) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        if (!duotone && style == STYLE_DETAIL) detailAlpha(px, w, h);
        else if (!duotone && style == STYLE_OUTLINE) outlineAlpha(px, w, h);
        boolean flatStyle = !duotone && (style != STYLE_SHADED || look == LOOK_HOLO || look == LOOK_CHROME);
        float lo = 1f, hi = 0f;
        float[] lum = new float[px.length];
        if (!flatStyle) {
            for (int i = 0; i < px.length; i++) {
                int p = px[i];
                if (Color.alpha(p) < 128) continue;
                float l = Util.luminance(p);
                lum[i] = l;
                if (l < lo) lo = l;
                if (l > hi) hi = l;
            }
        }
        float range = hi - lo;
        boolean flat = flatStyle || (!duotone && range < 0.12f);
        // the gradient spans the glyph's own bounds, so every glyph shows both colours fully
        int bx0 = w, by0 = h, bx1 = -1, by1 = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (Color.alpha(px[y * w + x]) > 24) {
                    if (x < bx0) bx0 = x;
                    if (x > bx1) bx1 = x;
                    if (y < by0) by0 = y;
                    if (y > by1) by1 = y;
                }
            }
        }
        if (bx1 < bx0) {
            bx0 = 0;
            by0 = 0;
            bx1 = w - 1;
            by1 = h - 1;
        }
        float span = Math.max(1f, (bx1 - bx0) + (by1 - by0));
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int a = Color.alpha(px[i]);
                if (a == 0) continue;
                float gt = dir == Tint.DIAGONAL ? ((x - bx0) + (y - by0)) / span
                        : dir == Tint.HORIZONTAL ? (x - bx0) / (float) Math.max(1, bx1 - bx0)
                        : (y - by0) / (float) Math.max(1, by1 - by0);
                int base;
                if (look == LOOK_HOLO) {
                    // foil: bands of the gradient repeating across the glyph, with a light shimmer
                    float u = (Util.clamp(gt, 0f, 1f) * 1.7f + 0.15f) % 1f;
                    int[] pal = {top, Util.mix(bottom, 0xFFFFFFFF, 0.45f), bottom, Util.mix(top, 0xFFFFFFFF, 0.55f)};
                    float q = u * 4f;
                    int k0 = (int) q % 4;
                    base = Util.mix(pal[k0], pal[(k0 + 1) % 4], q - (int) q);
                    float shim = Util.clamp((float) Math.sin((x - y) / (float) w * 9f) * 0.5f, 0f, 1f) * 0.35f;
                    base = Util.mix(base, 0xFFFFFFFF, shim);
                } else if (look == LOOK_CHROME) {
                    // polished metal: bright and dark bands across, with a breath of the accent
                    double cv = Math.cos(y / (double) h * 9.0);
                    float v = (float) (0.55 + 0.45 * cv * cv * cv);
                    int g = Util.clampi(Math.round((v * 0.9f + 0.08f) * 255f), 0, 255);
                    int metal = 0xFF000000 | (Math.round(g * 0.92f) << 16) | (Math.round(g * 0.96f) << 8) | g;
                    base = Util.mix(metal, Util.mix(top, bottom, 0.5f), 0.12f);
                } else if (look == LOOK_SKYGLASS) {
                    // the palette gradient across the glyph, first colour at the top left into the third at the bottom right
                    float g = Util.clamp(((x - bx0) + (y - by0)) / span, 0f, 1f);
                    base = g < 0.5f ? Util.mix(Aurora.A1, Aurora.A2, g * 2f) : Util.mix(Aurora.A2, Aurora.A3, (g - 0.5f) * 2f);
                } else {
                    base = Util.mix(top, bottom, Util.clamp(gt, 0f, 1f));
                }
                float shade;
                if (flat) shade = 1f;
                else {
                    float n = range > 0f ? Math.max(0f, Math.min(1f, (lum[i] - lo) / range)) : 1f;
                    shade = duotone ? 0.16f + 0.84f * n : look == LOOK_SKYGLASS ? 0.84f + 0.16f * n : 0.68f + 0.32f * n;
                }
                int r = Math.round(Color.red(base) * shade), g = Math.round(Color.green(base) * shade), bl = Math.round(Color.blue(base) * shade);
                px[i] = Color.argb(a, r, g, bl);
            }
        }
        b.setPixels(px, 0, w, 0, 0, w, h);
    }

    private static void drawGlyphShadow(Canvas c, Drawable fg, int s, float scale) {
        if (fg == null) return;
        // a faint blurred drop shadow gives the glyph depth on the glass
        Bitmap tmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas tc = new Canvas(tmp);
        drawLayer(tc, fg, s, scale);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColorFilter(new ColorMatrixColorFilter(new float[]{
            0, 0, 0, 0, 0,
            0, 0, 0, 0, 0,
            0, 0, 0, 0, 0,
            0, 0, 0, 0.30f, 0}));
        c.save();
        c.translate(0, s * 0.018f);
        c.drawBitmap(tmp, 0, 0, p);
        c.restore();
        tmp.recycle();
    }

    private void drawWorkBadge(Canvas c, int s) {
        float r = s * 0.17f;
        float cx = s - r - s * 0.02f, cy = s - r - s * 0.02f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF1A73E8);
        c.drawCircle(cx, cy, r, p);
        Paint w = new Paint(Paint.ANTI_ALIAS_FLAG);
        w.setColor(Color.WHITE);
        float bw = r * 1.0f, bh = r * 0.7f;
        c.drawRoundRect(cx - bw / 2, cy - bh / 2 + r * 0.1f, cx + bw / 2, cy + bh / 2 + r * 0.1f, r * 0.12f, r * 0.12f, w);
        w.setStyle(Paint.Style.STROKE);
        w.setStrokeWidth(r * 0.14f);
        c.drawRoundRect(cx - bw * 0.2f, cy - bh / 2 - r * 0.12f, cx + bw * 0.2f, cy - bh / 2 + r * 0.2f, r * 0.08f, r * 0.08f, w);
    }
}
