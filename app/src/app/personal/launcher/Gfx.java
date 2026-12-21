package app.personal.launcher;

import android.content.Context;
import android.graphics.Path;
import android.view.View;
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

    /** A card on a dimmed backdrop: the same glass as the dock and widgets, with a lit top edge. */
    public static android.graphics.drawable.Drawable glassCard(Context c, Pal p, float radiusDp) {
        // Moonglass with no blur behind: solid #111522 with the same edge, top line and inner line
        return new GlassDrawable(p.card, p.cardStroke, Util.dpf(c, 1f), Util.dpf(c, radiusDp)).moonglass(p.card, Util.dpf(c, Aurora.INNER_DP));
    }

    // ------------------------------------------------------------------ accent gradient

    /** True while a full-screen pane covers Home: aurora backgrounds stop moving underneath it. */
    static volatile boolean driftPaused;

    /** Restarts a paused aurora (its drawable only reschedules itself while drawing). */
    static void resume(View v) {
        if (v != null && v.getBackground() != null) v.getBackground().invalidateSelf();
    }

    /** Start of the gradient for things drawn over the wallpaper (always the light home accent). */
    public static int homeGradA(Pal p) {
        return Tint.start();
    }

    public static int homeGradB(Pal p) {
        return Tint.end();
    }

    /** Whether accents use the cyan-to-blue gradient (always, since Gradient glyphs became always on in 5.2.1). */
    public static boolean gradientOn() {
        Prefs p = LauncherApp.I.prefs;
        return p.glassTint() && p.glassGradient();
    }

    /** Start of the accent gradient. */
    public static int gradA(Pal p) {
        return p.night ? Tint.start() : Tint.startDeep();
    }

    /** End of the accent gradient: the accent turned toward blue (kept dark in light mode for contrast). */
    public static int gradB(Pal p) {
        return p.night ? Tint.end() : Tint.endDeep();
    }

    /** A filled accent shape: the gradient left to right, or the flat accent. */
    public static android.graphics.drawable.Drawable accentFill(Context c, Pal p, float radiusPx) {
        // Duskfall: primary actions and active markers take the gradient, with ink text on it; on
        // Prism's own screens the primary button also has its soft accent shadow
        if (p.disc) return Aurora.fill(radiusPx);
        if (p.night) return Aurora.thickDrawable(radiusPx);
        if (!gradientOn()) return round(p.accent, radiusPx);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{gradA(p), gradB(p)});
        g.setCornerRadius(radiusPx);
        return g;
    }

    /** The primary button's fill: Duskfall buttons have 12dp corners. */
    public static android.graphics.drawable.Drawable accentPill(Context c, Pal p) {
        return accentFill(c, p, Util.dpf(c, p.night ? Aurora.R_BTN : 100));
    }

    /** A horizontal accent shader between two x positions, for things drawn by hand. */
    public static android.graphics.Shader accentShader(Pal p, float x0, float x1) {
        if (!gradientOn() || p.disc) return null;
        return new android.graphics.LinearGradient(x0, 0, Math.max(x0 + 1, x1), 0, gradA(p), gradB(p),
                android.graphics.Shader.TileMode.CLAMP);
    }

    public static GradientDrawable pill(Context c, int color) {
        return round(color, Util.dpf(c, 100));
    }

    /**
     * Dark base with two soft colour glows (an aurora). With {@code drift} the glows wander
     * slowly; the drawable only animates while it is being drawn, so a hidden screen costs nothing.
     */
    public static final class Orbs extends android.graphics.drawable.Drawable implements Runnable {
        private final int base, c1, c2;
        private final float density;
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Matrix m1 = new android.graphics.Matrix(), m2 = new android.graphics.Matrix();
        private boolean drift;
        private int a1 = 0x40, a2 = 0x36;

        public Orbs(Context c, int base, int c1, int c2) {
            this.base = base;
            this.c1 = c1;
            this.c2 = c2;
            density = c.getResources().getDisplayMetrics().density;
        }

        /** Lets the glows wander slowly. */
        public Orbs drift() {
            drift = true;
            return this;
        }

        /** Glow strengths (0-255). */
        public Orbs strength(int first, int second) {
            a1 = first;
            a2 = second;
            g1 = null;
            return this;
        }

        private android.graphics.Shader g1, g2;

        @Override
        protected void onBoundsChange(android.graphics.Rect b) {
            float r1 = 280 * density, r2 = 240 * density;
            g1 = new android.graphics.RadialGradient(0, 0, r1,
                    new int[]{Util.withAlpha(c1, a1), Util.withAlpha(c1, a1 / 3), Util.withAlpha(c1, 0)},
                    new float[]{0f, 0.55f, 1f}, android.graphics.Shader.TileMode.CLAMP);
            g2 = new android.graphics.RadialGradient(0, 0, r2,
                    new int[]{Util.withAlpha(c2, a2), Util.withAlpha(c2, a2 / 3), Util.withAlpha(c2, 0)},
                    new float[]{0f, 0.55f, 1f}, android.graphics.Shader.TileMode.CLAMP);
        }

        @Override
        public void draw(android.graphics.Canvas cv) {
            android.graphics.Rect b = getBounds();
            if (g1 == null) onBoundsChange(b);
            // seconds as a double: wrapping the clock (as before 3.10.1) made the aurora snap every two minutes
            double t = drift ? android.os.SystemClock.uptimeMillis() / 1000.0 : 0;
            float w = b.width(), h = b.height();
            // two slow, unrelated loops (about 26 s and 37 s) so the motion never visibly repeats
            float dx1 = (float) Math.sin(t * 0.24) * w * 0.10f, dy1 = (float) Math.cos(t * 0.17) * h * 0.05f;
            float dx2 = (float) Math.cos(t * 0.17) * w * 0.12f, dy2 = (float) Math.sin(t * 0.21) * h * 0.06f;
            m1.setTranslate(b.right - 20 * density + dx1, b.top + 60 * density + dy1);
            m2.setTranslate(b.left + 20 * density + dx2, b.bottom - 180 * density + dy2);
            g1.setLocalMatrix(m1);
            g2.setLocalMatrix(m2);
            p.setShader(null);
            p.setColor(base);
            cv.drawRect(b, p);
            p.setColor(0xFF000000); // opaque, so the glow shaders draw at full strength
            p.setShader(g1);
            cv.drawRect(b, p);
            p.setShader(g2);
            cv.drawRect(b, p);
            if (drift && !driftPaused && LauncherApp.I.prefs.auroraMotion()) {
                unscheduleSelf(this);
                scheduleSelf(this, android.os.SystemClock.uptimeMillis() + 40);
            }
        }

        @Override
        public void run() {
            invalidateSelf();
        }

        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(android.graphics.ColorFilter f) {}
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }
}
