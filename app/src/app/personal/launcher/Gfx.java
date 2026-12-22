package app.personal.launcher;

import android.content.Context;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;

public final class Gfx {
    private Gfx() {}

    /** iOS-like continuous-corner shape (superellipse). */
    public static Path squircle(float l, float t, float r, float b) {
        return squircle(l, t, r, b, 5f);
    }

    public static Path squircle(float l, float t, float r, float b, float n) {
        Path p = new Path();
        float cx = (l + r) / 2f, cy = (t + b) / 2f, a = (r - l) / 2f, bb = (b - t) / 2f;
        int steps = 96;
        float e = 2f / n;
        for (int i = 0; i <= steps; i++) {
            double th = 2 * Math.PI * i / steps;
            double c = Math.cos(th), s = Math.sin(th);
            float x = (float) (cx + a * Math.signum(c) * Math.pow(Math.abs(c), e));
            float y = (float) (cy + bb * Math.signum(s) * Math.pow(Math.abs(s), e));
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.close();
        return p;
    }

    public static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    public static GradientDrawable stroked(int fill, int stroke, float strokePx, float radiusPx) {
        GradientDrawable g = round(fill, radiusPx);
        g.setStroke(Math.max(1, Math.round(strokePx)), stroke);
        return g;
    }

    /** A card on a dimmed backdrop: the one card, solid as nothing is blurred behind it. */
    public static android.graphics.drawable.Drawable glassCard(Context c, Pal p, float radiusDp) {
        return Raised.card(c, radiusDp, p.card);
    }

    // ------------------------------------------------------------------ accent gradient

    /** Start of the gradient for things drawn over the wallpaper (always the light home accent). */
    public static int homeGradA(Pal p) {
        return Tint.start();
    }

    public static int homeGradB(Pal p) {
        return Tint.end();
    }

    /** A filled accent shape: the gradient left to right. */
    public static android.graphics.drawable.Drawable accentFill(Context c, Pal p, float radiusPx) {
        // Duskfall: primary actions and active markers take the gradient, with ink text on it; on
        // Prism's own screens the primary button also has its soft accent shadow
        if (p.disc) return Aurora.fill(radiusPx);
        return Aurora.thickDrawable(radiusPx);
    }

    /** The primary button's fill: a pill since Duskfall 2.1. */
    public static android.graphics.drawable.Drawable accentPill(Context c, Pal p) {
        return accentFill(c, p, Util.dpf(c, Aurora.R_PILL));
    }

    public static GradientDrawable pill(Context c, int color) {
        return round(color, Util.dpf(c, 100));
    }
}
