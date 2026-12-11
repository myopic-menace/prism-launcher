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

    /** The reader's serif (the system's). */
    static Typeface serif(int weight) {
        return Typeface.create(Typeface.SERIF, weight, false);
    }
}
