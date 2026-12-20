package app.personal.launcher;

import android.graphics.Typeface;

/** Prism's typefaces: Moonglass's bundled Bai Jamjuree for everything, the system font as a fallback, and the reader's serif. */
final class Fonts {
    private Fonts() {}

    private static final Typeface[] UI = new Typeface[10];

    /** The interface font at a weight (400 regular, 500 medium, 600 semibold): Bai Jamjuree since Moonglass. */
    static Typeface ui(int weight) {
        return bai(weight);
    }

    /** The system font at a weight: the fallback when a bundled font can't load. */
    static Typeface sys(int weight) {
        int i = Math.max(1, Math.min(9, weight / 100));
        Typeface t = UI[i];
        if (t == null) UI[i] = t = Typeface.create(Typeface.DEFAULT, i * 100, false);
        return t;
    }

    /** Regular text: Bai Jamjuree 400. */
    static Typeface regular() {
        return bai(400);
    }

    /** Headings: Bai Jamjuree 600. */
    static Typeface display() {
        return bai(600);
    }

    static float displaySpacing() {
        return 0f;
    }

    /** The big Home clock: Bai Jamjuree 600, as Moonglass sets numbers. */
    static Typeface clock() {
        return bai(600);
    }

    static float clockSpacing() {
        return 0f;
    }

    // ------------------------------------------------------------------ Moonglass (bundled, OFL)

    private static final String[] BAI_FILES = {"Regular", "Medium", "SemiBold", "Bold"};
    private static final Typeface[] BAI = new Typeface[4];

    /**
     * Bai Jamjuree at a weight: 400, 500, 600 or 700 (lighter asks get 400, heavier 700). Moonglass
     * uses 600 for headlines and numbers and 400 to 600 for the rest; 700 is kept for bold words
     * inside an article. The system font if the file can't load.
     */
    static synchronized Typeface bai(int weight) {
        int i = Math.max(0, Math.min(3, Math.round(weight / 100f) - 4));
        Typeface t = BAI[i];
        if (t == null) {
            try {
                t = new Typeface.Builder(LauncherApp.I.getAssets(), "fonts/BaiJamjuree-" + BAI_FILES[i] + ".ttf")
                        .setWeight(400 + i * 100).build();
            } catch (Throwable e) {
                t = null;
            }
            if (t == null) t = sys(400 + i * 100);
            BAI[i] = t;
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
     * Sets every text in this tree in Bai Jamjuree at the weight it already had, leaving the
     * reader's serif alone. Prism's own screens call it as they lay out, so rows added later follow.
     */
    static void applyBody(android.view.View v) {
        if (v instanceof android.widget.TextView) {
            android.widget.TextView tv = (android.widget.TextView) v;
            Typeface t = tv.getTypeface();
            if (isOurs(t)) return;
            tv.setTypeface(bai(weightOf(tv)));
            return;
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) applyBody(g.getChildAt(i));
        }
    }

    private static boolean isOurs(Typeface t) {
        if (t == null) return false;
        for (Typeface s : BAI) if (s == t) return true;
        for (Typeface s : SERIF) if (s == t) return true;
        return false;
    }

    private static final Typeface[] SERIF = new Typeface[10];

    /** The reader's serif (the system's), kept as chosen when Moonglass sets the rest in Bai Jamjuree. */
    static synchronized Typeface serif(int weight) {
        int i = Math.max(1, Math.min(9, Math.round(weight / 100f)));
        if (SERIF[i] == null) SERIF[i] = Typeface.create(Typeface.SERIF, i * 100, false);
        return SERIF[i];
    }
}
