package app.personal.launcher;

import android.graphics.Typeface;

/** Prism's typefaces: the system font at the weights the interface uses. */
final class Fonts {
    private Fonts() {}

    private static final Typeface[] UI = new Typeface[10];

    /** The system font at a weight (400 regular, 500 medium, 600 semibold, 700 bold). */
    static Typeface ui(int weight) {
        int i = Math.max(1, Math.min(9, weight / 100));
        Typeface t = UI[i];
        if (t == null) UI[i] = t = Typeface.create(Typeface.DEFAULT, i * 100, false);
        return t;
    }

    /** Regular text keeps the views' default typeface. */
    static Typeface regular() {
        return null;
    }

    /** Headings: the system font at medium weight, tightly spaced (Discovery's heading style). Switch here to try another face. */
    static Typeface display() {
        return ui(500);
    }

    static float displaySpacing() {
        return -0.02f;
    }

    /** The big Home clock: a thin weight of the system font. */
    static Typeface clock() {
        return Typeface.create(Typeface.create("sans-serif", Typeface.NORMAL), 250, false);
    }

    static float clockSpacing() {
        return -0.05f;
    }

    // ------------------------------------------------------------------ Aurora (bundled, OFL)

    private static Typeface michroma;
    private static final Typeface[] SORA = new Typeface[10];
    private static boolean michromaTried;

    /** Michroma, the wide display face of the Aurora look (titles and capital labels); the system font if it can't load. */
    static synchronized Typeface michroma() {
        if (!michromaTried) {
            michromaTried = true;
            try {
                michroma = Typeface.createFromAsset(LauncherApp.I.getAssets(), "fonts/Michroma-Regular.ttf");
            } catch (Throwable t) {
                michroma = null;
            }
        }
        return michroma != null ? michroma : ui(400);
    }

    /** Sora at a weight (variable font, 100 to 800), the text face of the Aurora look; the system font if it can't load. */
    static synchronized Typeface sora(int weight) {
        int i = Math.max(1, Math.min(8, Math.round(weight / 100f)));
        Typeface t = SORA[i];
        if (t == null) {
            try {
                t = new Typeface.Builder(LauncherApp.I.getAssets(), "fonts/Sora.ttf")
                        .setFontVariationSettings("'wght' " + (i * 100)).setWeight(i * 100).build();
            } catch (Throwable e) {
                t = null;
            }
            if (t == null) t = ui(i * 100);
            SORA[i] = t;
        }
        return t;
    }

    /** The weight a text view is drawn at (400 when it has no typeface of its own). */
    static int weightOf(android.widget.TextView v) {
        Typeface t = v.getTypeface();
        if (t == null) return 400;
        return t.getWeight() > 0 ? t.getWeight() : t.isBold() ? 700 : 400;
    }

    /**
     * Sets every text in this tree in Sora at the weight it already had, leaving Michroma alone.
     * Prism's own screens in the Aurora look call it as they lay out, so rows added later follow.
     */
    static void applySora(android.view.View v) {
        if (v instanceof android.widget.TextView) {
            android.widget.TextView tv = (android.widget.TextView) v;
            Typeface t = tv.getTypeface();
            if (t == michroma || isSora(t)) return;
            tv.setTypeface(sora(weightOf(tv)));
            return;
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) applySora(g.getChildAt(i));
        }
    }

    private static boolean isSora(Typeface t) {
        if (t == null) return false;
        for (Typeface s : SORA) if (s == t) return true;
        return false;
    }

    /** The reader's serif (the system's). */
    static Typeface serif(int weight) {
        return Typeface.create(Typeface.SERIF, weight, false);
    }
}
