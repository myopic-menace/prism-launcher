package app.personal.launcher;

import android.graphics.Typeface;

/** Prism's typefaces: the system font at the weights the interface uses, and Skyglass's bundled Sora and Inter. */
final class Fonts {
    private Fonts() {}

    private static final Typeface[] UI = new Typeface[10];

    /** The interface font at a weight (400 regular, 500 medium, 600 semibold, 700 bold): Inter since Skyglass. */
    static Typeface ui(int weight) {
        return inter(weight);
    }

    /** The system font at a weight: the fallback when a bundled font can't load. */
    static Typeface sys(int weight) {
        int i = Math.max(1, Math.min(9, weight / 100));
        Typeface t = UI[i];
        if (t == null) UI[i] = t = Typeface.create(Typeface.DEFAULT, i * 100, false);
        return t;
    }

    /** Regular text: Inter 400. */
    static Typeface regular() {
        return inter(400);
    }

    /** Headings: Sora 600 (Skyglass). */
    static Typeface display() {
        return sora(600);
    }

    static float displaySpacing() {
        return -0.01f;
    }

    /** The big Home clock: Sora 700, as Skyglass sets numbers. */
    static Typeface clock() {
        return sora(700);
    }

    static float clockSpacing() {
        return -0.02f;
    }

    // ------------------------------------------------------------------ Skyglass (bundled, OFL)

    private static final Typeface[] SORA = new Typeface[10];
    private static final Typeface[] INTER = new Typeface[10];

    /** Sora at a weight (variable font, 100 to 800): Skyglass headlines and numbers; the system font if it can't load. */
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
            if (t == null) t = sys(i * 100);
            SORA[i] = t;
        }
        return t;
    }

    /** Inter at a weight (variable font, 100 to 900): every other Skyglass text; the system font if it can't load. */
    static synchronized Typeface inter(int weight) {
        int i = Math.max(1, Math.min(9, Math.round(weight / 100f)));
        Typeface t = INTER[i];
        if (t == null) {
            try {
                t = new Typeface.Builder(LauncherApp.I.getAssets(), "fonts/Inter.ttf")
                        .setFontVariationSettings("'wght' " + (i * 100) + ", 'opsz' 14").setWeight(i * 100).build();
            } catch (Throwable e) {
                t = null;
            }
            if (t == null) t = sys(i * 100);
            INTER[i] = t;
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
     * Sets every text in this tree in Inter at the weight it already had, leaving Sora (headlines,
     * numbers) and the reader's serif alone. Prism's own screens call it as they lay out, so rows
     * added later follow.
     */
    static void applyBody(android.view.View v) {
        if (v instanceof android.widget.TextView) {
            android.widget.TextView tv = (android.widget.TextView) v;
            Typeface t = tv.getTypeface();
            if (isOurs(t)) return;
            tv.setTypeface(inter(weightOf(tv)));
            return;
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) applyBody(g.getChildAt(i));
        }
    }

    private static boolean isOurs(Typeface t) {
        if (t == null) return false;
        for (Typeface s : SORA) if (s == t) return true;
        for (Typeface s : INTER) if (s == t) return true;
        for (Typeface s : SERIF) if (s == t) return true;
        return false;
    }

    private static final Typeface[] SERIF = new Typeface[10];

    /** The reader's serif (the system's), kept as chosen when Skyglass sets the rest in Inter. */
    static synchronized Typeface serif(int weight) {
        int i = Math.max(1, Math.min(9, Math.round(weight / 100f)));
        if (SERIF[i] == null) SERIF[i] = Typeface.create(Typeface.SERIF, i * 100, false);
        return SERIF[i];
    }
}
