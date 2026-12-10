package app.personal.launcher;

import android.graphics.Typeface;

/* loaded from: classes.dex */
final class Fonts {
    private static final Typeface[] UI = new Typeface[10];

    private Fonts() {
    }

    static Typeface clock() {
        return Typeface.create(Typeface.create("sans-serif", 0), 250, false);
    }

    static float clockSpacing() {
        return -0.05f;
    }

    static Typeface regular() {
        return null;
    }

    static Typeface serif(int i) {
        return Typeface.create(Typeface.SERIF, i, false);
    }

    static Typeface ui(int i) {
        int max = Math.max(1, Math.min(9, i / 100));
        Typeface typeface = UI[max];
        if (typeface != null) {
            return typeface;
        }
        Typeface[] typefaceArr = UI;
        Typeface create = Typeface.create(Typeface.DEFAULT, max * 100, false);
        typefaceArr[max] = create;
        return create;
    }
}
