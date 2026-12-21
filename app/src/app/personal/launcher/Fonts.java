package app.personal.launcher;

import android.graphics.Typeface;

/**
 * Prism's typefaces: Duskfall's bundled Jost (OFL, assets/fonts) for everything, the system font
 * as a fallback for any character Jost lacks or if a file can't load, and the reader's serif.
 * Duskfall weights: 300 for numbers, 400 for titles and body, 500 to 600 for labels and actions.
 */
final class Fonts {
    private Fonts() {}

    private static final Typeface[] UI = new Typeface[10];

    /** The interface font at a weight (300 light, 400 regular, 500 medium, 600 semibold): Jost since Duskfall. */
    static Typeface ui(int weight) {
        return jost(weight);
    }

    /** The system font at a weight: the fallback when a bundled font can't load. */
    static Typeface sys(int weight) {
        int i = Math.max(1, Math.min(9, weight / 100));
        Typeface t = UI[i];
        if (t == null) UI[i] = t = Typeface.create(Typeface.DEFAULT, i * 100, false);
        return t;
    }

    /** Regular text: Jost 400. */
    static Typeface regular() {
        return jost(400);
    }

    /** Headings: Jost 400 (Duskfall sets titles at 400, in capitals with 0.16em tracking). */
    static Typeface display() {
        return jost(400);
    }

    static float displaySpacing() {
        return 0.16f;
    }

    /** The big Home clock: Jost Light (300), as Duskfall sets numbers. */
    static Typeface clock() {
        return jost(300);
    }

    static float clockSpacing() {
        return 0f;
    }

    /** Numbers: Jost Light with tabular figures, so digits line up and don't shift as they change. */
    static void numbers(android.widget.TextView t) {
        t.setTypeface(jost(300));
        t.setFontFeatureSettings("tnum");
    }

    // ------------------------------------------------------------------ Duskfall (bundled, OFL)

    private static final String[] JOST_FILES = {"Light", "Regular", "Medium", "SemiBold"};
    private static final Typeface[] JOST = new Typeface[4];

    /**
     * Jost at a weight: 300, 400, 500 or 600 (lighter asks get 300, heavier 600; bold words inside
     * an article use 600). The system sans-serif fills in any character Jost doesn't have, and
     * stands in entirely if the file can't load.
     */
    static synchronized Typeface jost(int weight) {
        int i = Math.max(0, Math.min(3, Math.round(weight / 100f) - 3));
        Typeface t = JOST[i];
        if (t == null) {
            try {
                t = new Typeface.Builder(LauncherApp.I.getAssets(), "fonts/Jost-" + JOST_FILES[i] + ".ttf")
                        .setWeight(300 + i * 100).setFallback("sans-serif").build();
            } catch (Throwable e) {
                t = null;
            }
            if (t == null) t = sys(300 + i * 100);
            JOST[i] = t;
        }
        return t;
    }

    /** Old name, kept so nothing breaks: the interface font at a weight (Jost since Duskfall). */
    static Typeface bai(int weight) {
        return jost(weight);
    }

    /** The weight a text view is drawn at (400 when it has no typeface of its own). */
    static int weightOf(android.widget.TextView v) {
        Typeface t = v.getTypeface();
        if (t == null) return 400;
        return t.getWeight() > 0 ? t.getWeight() : t.isBold() ? 700 : 400;
    }

    /**
     * Sets every text in this tree in Jost at the weight it already had, leaving the reader's serif,
     * italic quotes and fixed-width code alone. Prism's own screens call it as they lay out, so rows
     * added later follow.
     */
    static void applyBody(android.view.View v) {
        if (v instanceof android.widget.TextView) {
            android.widget.TextView tv = (android.widget.TextView) v;
            Typeface t = tv.getTypeface();
            if (isOurs(t)) return;
            tv.setTypeface(jost(weightOf(tv)));
            return;
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) applyBody(g.getChildAt(i));
        }
    }

    private static boolean isOurs(Typeface t) {
        if (t == null) return false;
        if (t == Typeface.MONOSPACE || t.isItalic()) return true; // set on purpose
        for (Typeface s : JOST) if (s == t) return true;
        for (Typeface s : SERIF) if (s == t) return true;
        return false;
    }

    private static final Typeface[] SERIF = new Typeface[10];

    /** The reader's serif (the system's), kept as chosen when Duskfall sets the rest in Jost. */
    static synchronized Typeface serif(int weight) {
        int i = Math.max(1, Math.min(9, Math.round(weight / 100f)));
        if (SERIF[i] == null) SERIF[i] = Typeface.create(Typeface.SERIF, i * 100, false);
        return SERIF[i];
    }
}
