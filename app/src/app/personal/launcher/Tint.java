package app.personal.launcher;

import android.graphics.Color;

/**
 * The glyph and accent gradient, from the Colours & Gradient settings: a start and end hue,
 * how vivid they are, how far the gradient travels toward the end colour, the glow under each
 * glyph, and the gradient's direction. Icons, filled controls, page dots and aurora backgrounds
 * all take their colours from here.
 */
final class Tint {
    private Tint() {}

    static final int DIAGONAL = 0, VERTICAL = 1, HORIZONTAL = 2;

    /** Set when colours changed: Home is rebuilt once the settings close, so everything picks them up. */
    static boolean pendingRefresh;

    /** A ready-made combination: start hue (-1 follows the theme), end hue (-1 is start + 50°), vividness. */
    static final class Preset {
        final String name;
        final int hueA, hueB, vivid;

        Preset(String name, int hueA, int hueB, int vivid) {
            this.name = name;
            this.hueA = hueA;
            this.hueB = hueB;
            this.vivid = vivid;
        }
    }

    /** Hue value meaning "take it from the wallpaper". */
    static final int WALLPAPER = -2;

    static final Preset[] PRESETS = {
        new Preset("Aurora", -1, -1, 60),
        new Preset("Wallpaper", WALLPAPER, WALLPAPER, 60),
        new Preset("Glacier", 188, 212, 38),
        new Preset("Lagoon", 172, 128, 60),
        new Preset("Nebula", 215, 278, 58),
        new Preset("Sunset", 32, 335, 62),
        new Preset("Ember", 8, 44, 70),
        new Preset("Mono", -1, -1, 0),
    };

    private static Prefs p() {
        return LauncherApp.I.prefs;
    }

    /** Bumped whenever a colour setting changes; the computed colours below are cached against it. */
    private static volatile int version;
    /** The last theme accent seen, for renders that run while Home is being rebuilt. */
    private static volatile int lastAccent = 0xFF7FE3EA;

    static void changed() {
        version++;
        if (LauncherApp.I != null && LauncherApp.I.icons != null) LauncherApp.I.icons.invalidateRenders();
    }

    private static int themeAccent() {
        HomeActivity a = HomeActivity.I;
        if (a != null && a.pal != null) lastAccent = a.pal.homeAccent;
        return lastAccent;
    }

    // the wallpaper's own colours (from WallpaperColors; 0 when unknown)
    private static volatile int wallA, wallB, wallC;

    /**
     * Called when the wallpaper (or its colours) change. The new colours are only taken up when
     * they'd visibly change the gradient or the glass (live wallpapers report small changes
     * often). Returns true if the colours in use changed.
     */
    static boolean setWallpaperColors(android.app.WallpaperColors wc) {
        int a = 0, b = 0, c = 0;
        if (wc != null) {
            a = wc.getPrimaryColor().toArgb();
            if (wc.getSecondaryColor() != null) b = wc.getSecondaryColor().toArgb();
            if (wc.getTertiaryColor() != null) c = wc.getTertiaryColor().toArgb();
        }
        if (a == wallA && b == wallB && c == wallC) return false;
        boolean first = wallA == 0;
        float[] before = wallA == 0 ? null : hues(wallA, wallB, wallC);
        float[] after = a == 0 ? null : hues(a, b, c);
        boolean visible = first || before == null || after == null
                || hueGap(before[0], after[0]) > 6f || hueGap(before[1], after[1]) > 6f || Math.abs(before[2] - after[2]) > 0.06f
                || Math.abs(before[3] - after[3]) > 0.04f;
        if (!visible && followsWallpaper()) return false; // too small to notice: keep the colours in use
        wallA = a;
        wallB = b;
        wallC = c;
        if (followsWallpaper()) {
            changed();
            return true;
        }
        return false;
    }

    private static float hueGap(float x, float y) {
        float d = Math.abs(x - y) % 360f;
        return Math.min(d, 360f - d);
    }

    /** The hues the gradient would take from these colours, the first's saturation and its brightness. */
    private static float[] hues(int a, int b, int c) {
        float[] h = wallpaperHues(a, b, c);
        float[] v = new float[3];
        Color.colorToHSV(a, v);
        return new float[]{h[0], h[1], h[2], v[2]};
    }

    static boolean followsWallpaper() {
        return p().glyphHueA() == WALLPAPER || p().glyphHueB() == WALLPAPER;
    }

    /** The wallpaper's two most distinct hues, as [hueA, hueB, saturation of A]; null if unknown. */
    static float[] wallpaperHues() {
        return wallpaperHues(wallA, wallB, wallC);
    }

    private static float[] wallpaperHues(int a, int wb, int wc) {
        if (a == 0) return null;
        float[] ha = new float[3];
        Color.colorToHSV(a, ha);
        float hb = -1f;
        int[] others = {wb, wc};
        for (int o : others) {
            if (o == 0) continue;
            float[] h = new float[3];
            Color.colorToHSV(o, h);
            float d = Math.abs(h[0] - ha[0]);
            d = Math.min(d, 360f - d);
            if (h[1] > 0.08f && d > 22f) {
                hb = h[0];
                break;
            }
        }
        if (hb < 0) hb = (ha[0] + 50f) % 360f;
        return new float[]{ha[0], hb, ha[1]};
    }

    /** Glass picks up a little of the wallpaper's colour when the colours follow the wallpaper; else 0. */
    static int glassTint() {
        if (p().glyphHueA() != WALLPAPER || wallA == 0) return 0;
        float[] h = new float[3];
        Color.colorToHSV(wallA, h);
        h[1] = Math.min(h[1], 0.45f);
        h[2] = Math.min(h[2], 0.34f);
        return Color.HSVToColor(h);
    }

    private static final class Colours {
        int ver, accent;
        float hueA, hueB, sat;
        int start, end, startDeep, endDeep;
        String sig;
    }

    private static volatile Colours cur;

    /** The current colours, worked out once per settings change (cheap enough for onDraw). */
    private static Colours now() {
        int acc = themeAccent();
        Colours c = cur;
        if (c != null && c.ver == version && c.accent == acc) return c;
        Prefs q = p();
        c = new Colours();
        c.ver = version;
        c.accent = acc;
        float[] hsv = new float[3];
        Color.colorToHSV(acc, hsv);
        float[] wall = q.glyphHueA() == WALLPAPER || q.glyphHueB() == WALLPAPER ? wallpaperHues() : null;
        boolean followsTheme = q.glyphHueA() == -1 || (q.glyphHueA() == WALLPAPER && wall == null);
        boolean grey = (followsTheme && hsv[1] < 0.12f) || (q.glyphHueA() == WALLPAPER && wall != null && wall[2] < 0.06f);
        c.hueA = q.glyphHueA() == WALLPAPER && wall != null ? wall[0] : (followsTheme ? hsv[0] : q.glyphHueA());
        if (q.glyphHueB() == WALLPAPER && wall != null) c.hueB = q.glyphHueA() == WALLPAPER ? wall[1] : (c.hueA + 50f) % 360f;
        else c.hueB = q.glyphHueB() >= 0 ? q.glyphHueB() : (c.hueA + 50f) % 360f;
        int v = q.glyphVivid();
        c.sat = grey || v == 0 ? 0.03f : 0.10f + 0.80f * v / 100f;
        float k = q.glyphStrength() / 100f;
        c.start = Color.HSVToColor(new float[]{c.hueA, c.sat, 1f});
        c.end = Util.mix(c.start, Color.HSVToColor(new float[]{c.hueB, c.sat, 1f}), k);
        // deeper versions for filled controls on light backgrounds (white text sits on them);
        // grey stays grey
        float ds = c.sat <= 0.03f ? c.sat : Math.max(0.55f, c.sat);
        c.startDeep = Color.HSVToColor(new float[]{c.hueA, ds, 0.55f});
        c.endDeep = Util.mix(c.startDeep, Color.HSVToColor(new float[]{c.hueB, ds, 0.55f}), k);
        c.sig = Integer.toHexString(c.start) + "-" + Integer.toHexString(c.end) + "-" + q.glyphGlow() + "-" + q.glyphDirection()
                + "-" + Integer.toHexString(glassTint());
        cur = c;
        return c;
    }

    /** True when the theme is grey and the start colour follows it (Mono): then there's no hue to show. */
    static boolean greyTheme() {
        if (p().glyphHueA() != -1) return false;
        float[] hsv = new float[3];
        Color.colorToHSV(themeAccent(), hsv);
        return hsv[1] < 0.12f;
    }

    static float hueA() {
        return now().hueA;
    }

    static float hueB() {
        return now().hueB;
    }

    static float saturation() {
        return now().sat;
    }

    /** Start colour, for use on dark glass and the wallpaper. */
    static int start() {
        return now().start;
    }

    /** End colour: the second hue, reached as far as the gradient strength says. */
    static int end() {
        return now().end;
    }

    static int startDeep() {
        return now().startDeep;
    }

    static int endDeep() {
        return now().endDeep;
    }

    /** Glow under glyphs, 0-255 alpha. */
    static int glowAlpha() {
        return Math.round(p().glyphGlow() / 100f * 0x9A);
    }

    static int direction() {
        return p().glyphDirection();
    }

    /** Everything that changes how a glyph is drawn, for icon cache keys. */
    static String signature() {
        return now().sig;
    }
}
