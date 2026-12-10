package app.personal.launcher;

import android.app.WallpaperColors;
import android.graphics.Color;

/* loaded from: classes.dex */
final class Tint {
    static final int DIAGONAL = 0;
    static final int HORIZONTAL = 2;
    static final int VERTICAL = 1;
    private static volatile Colours cur;
    static boolean pendingRefresh;
    private static volatile int version;
    private static volatile int wallA;
    private static volatile int wallB;
    private static volatile int wallC;
    static final int WALLPAPER = -2;
    static final Preset[] PRESETS = {new Preset("Aurora", -1, -1, 60), new Preset("Wallpaper", WALLPAPER, WALLPAPER, 60), new Preset("Glacier", 188, 212, 38), new Preset("Lagoon", 172, 128, 60), new Preset("Nebula", 215, 278, 58), new Preset("Sunset", 32, 335, 62), new Preset("Ember", 8, 44, 70), new Preset("Mono", -1, -1, 0)};
    private static volatile int lastAccent = -8395798;

    private static final class Colours {
        int accent;
        int end;
        int endDeep;
        float hueA;
        float hueB;
        float sat;
        String sig;
        int start;
        int startDeep;
        int ver;

        private Colours() {
        }
    }

    static final class Preset {
        final int hueA;
        final int hueB;
        final String name;
        final int vivid;

        Preset(String str, int i, int i2, int i3) {
            this.name = str;
            this.hueA = i;
            this.hueB = i2;
            this.vivid = i3;
        }
    }

    private Tint() {
    }

    static void changed() {
        version++;
        if (LauncherApp.I == null || LauncherApp.I.icons == null) {
            return;
        }
        LauncherApp.I.icons.invalidateRenders();
    }

    static int direction() {
        return p().glyphDirection();
    }

    static int end() {
        return now().end;
    }

    static int endDeep() {
        return now().endDeep;
    }

    static boolean followsWallpaper() {
        return p().glyphHueA() == WALLPAPER || p().glyphHueB() == WALLPAPER;
    }

    static int glassTint() {
        if (p().glyphHueA() != WALLPAPER || wallA == 0) {
            return 0;
        }
        float[] fArr = new float[3];
        Color.colorToHSV(wallA, fArr);
        fArr[1] = Math.min(fArr[1], 0.45f);
        fArr[2] = Math.min(fArr[2], 0.34f);
        return Color.HSVToColor(fArr);
    }

    static int glowAlpha() {
        return Math.round((p().glyphGlow() / 100.0f) * 154.0f);
    }

    static boolean greyTheme() {
        if (p().glyphHueA() != -1) {
            return false;
        }
        float[] fArr = new float[3];
        Color.colorToHSV(themeAccent(), fArr);
        return fArr[1] < 0.12f;
    }

    static float hueA() {
        return now().hueA;
    }

    static float hueB() {
        return now().hueB;
    }

    private static float hueGap(float f, float f2) {
        float abs = Math.abs(f - f2) % 360.0f;
        return Math.min(abs, 360.0f - abs);
    }

    private static float[] hues(int i, int i2, int i3) {
        float[] wallpaperHues = wallpaperHues(i, i2, i3);
        float[] fArr = new float[3];
        Color.colorToHSV(i, fArr);
        return new float[]{wallpaperHues[0], wallpaperHues[1], wallpaperHues[2], fArr[2]};
    }

    private static Colours now() {
        int themeAccent = themeAccent();
        Colours colours = cur;
        if (colours != null && colours.ver == version && colours.accent == themeAccent) {
            return colours;
        }
        Prefs p = p();
        Colours colours2 = new Colours();
        colours2.ver = version;
        colours2.accent = themeAccent;
        float[] fArr = new float[3];
        Color.colorToHSV(themeAccent, fArr);
        float[] wallpaperHues = (p.glyphHueA() == WALLPAPER || p.glyphHueB() == WALLPAPER) ? wallpaperHues() : null;
        boolean z = p.glyphHueA() == -1 || (p.glyphHueA() == WALLPAPER && wallpaperHues == null);
        boolean z2 = (z && fArr[1] < 0.12f) || (p.glyphHueA() == WALLPAPER && wallpaperHues != null && wallpaperHues[2] < 0.06f);
        colours2.hueA = (p.glyphHueA() != WALLPAPER || wallpaperHues == null) ? z ? fArr[0] : p.glyphHueA() : wallpaperHues[0];
        if (p.glyphHueB() != WALLPAPER || wallpaperHues == null) {
            colours2.hueB = p.glyphHueB() >= 0 ? p.glyphHueB() : (colours2.hueA + 50.0f) % 360.0f;
        } else {
            colours2.hueB = p.glyphHueA() == WALLPAPER ? wallpaperHues[1] : (colours2.hueA + 50.0f) % 360.0f;
        }
        int glyphVivid = p.glyphVivid();
        colours2.sat = (z2 || glyphVivid == 0) ? 0.03f : ((glyphVivid * 0.8f) / 100.0f) + 0.1f;
        float glyphStrength = p.glyphStrength() / 100.0f;
        colours2.start = Color.HSVToColor(new float[]{colours2.hueA, colours2.sat, 1.0f});
        colours2.end = Util.mix(colours2.start, Color.HSVToColor(new float[]{colours2.hueB, colours2.sat, 1.0f}), glyphStrength);
        float max = colours2.sat <= 0.03f ? colours2.sat : Math.max(0.55f, colours2.sat);
        colours2.startDeep = Color.HSVToColor(new float[]{colours2.hueA, max, 0.55f});
        colours2.endDeep = Util.mix(colours2.startDeep, Color.HSVToColor(new float[]{colours2.hueB, max, 0.55f}), glyphStrength);
        colours2.sig = Integer.toHexString(colours2.start) + "-" + Integer.toHexString(colours2.end) + "-" + p.glyphGlow() + "-" + p.glyphDirection() + "-" + Integer.toHexString(glassTint());
        cur = colours2;
        return colours2;
    }

    private static Prefs p() {
        return LauncherApp.I.prefs;
    }

    static float saturation() {
        return now().sat;
    }

    static boolean setWallpaperColors(WallpaperColors wallpaperColors) {
        int i;
        int i2;
        int i3;
        if (wallpaperColors != null) {
            i3 = wallpaperColors.getPrimaryColor().toArgb();
            i2 = wallpaperColors.getSecondaryColor() != null ? wallpaperColors.getSecondaryColor().toArgb() : 0;
            i = wallpaperColors.getTertiaryColor() != null ? wallpaperColors.getTertiaryColor().toArgb() : 0;
        } else {
            i = 0;
            i2 = 0;
            i3 = 0;
        }
        if (i3 == wallA && i2 == wallB && i == wallC) {
            return false;
        }
        boolean z = wallA == 0;
        float[] hues = wallA == 0 ? null : hues(wallA, wallB, wallC);
        float[] hues2 = i3 == 0 ? null : hues(i3, i2, i);
        if (!(z || hues == null || hues2 == null || hueGap(hues[0], hues2[0]) > 6.0f || hueGap(hues[1], hues2[1]) > 6.0f || Math.abs(hues[2] - hues2[2]) > 0.06f || Math.abs(hues[3] - hues2[3]) > 0.04f) && followsWallpaper()) {
            return false;
        }
        wallA = i3;
        wallB = i2;
        wallC = i;
        if (!followsWallpaper()) {
            return false;
        }
        changed();
        return true;
    }

    static String signature() {
        return now().sig;
    }

    static int start() {
        return now().start;
    }

    static int startDeep() {
        return now().startDeep;
    }

    private static int themeAccent() {
        HomeActivity homeActivity = HomeActivity.I;
        if (homeActivity != null && homeActivity.pal != null) {
            lastAccent = homeActivity.pal.homeAccent;
        }
        return lastAccent;
    }

    static float[] wallpaperHues() {
        return wallpaperHues(wallA, wallB, wallC);
    }

    private static float[] wallpaperHues(int i, int i2, int i3) {
        if (i == 0) {
            return null;
        }
        float[] fArr = new float[3];
        Color.colorToHSV(i, fArr);
        float f = -1.0f;
        int[] iArr = {i2, i3};
        int length = iArr.length;
        int i4 = 0;
        while (true) {
            if (i4 >= length) {
                break;
            }
            int i5 = iArr[i4];
            if (i5 != 0) {
                float[] fArr2 = new float[3];
                Color.colorToHSV(i5, fArr2);
                float abs = Math.abs(fArr2[0] - fArr[0]);
                float min = Math.min(abs, 360.0f - abs);
                if (fArr2[1] > 0.08f && min > 22.0f) {
                    f = fArr2[0];
                    break;
                }
            }
            i4++;
        }
        if (f < 0.0f) {
            f = (fArr[0] + 50.0f) % 360.0f;
        }
        return new float[]{fArr[0], f, fArr[1]};
    }
}
