package app.personal.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

/**
 * The Moonglass backdrop behind Prism's own screens: a night sky (sky top down to sky) with a
 * faint palette glow from the top-left and bottom-right corners, a quiet starfield (some of it
 * twinkling), thin orbit rings every 120dp from the top-right corner with two small moons
 * travelling them, and a comet crossing at 24 degrees every 11 to 13 seconds (never two at once).
 * Nothing brighter sits behind the glass. With "Sky glow" off, or on a reading page, only the
 * plain sky remains.
 *
 * Cost: a handful of rects and dots, drawn directly (no bitmap). It moves only while it is on
 * screen, the phone allows animations and "Background motion" is on: about 30 frames a second
 * for the moons, 60 while a comet passes, timed to the display's frames. Otherwise it is drawn
 * once and stays still. A screen covered by another full-screen pane is hidden, so its sky
 * stops too (see {@link Pane}).
 */
final class AuroraSky extends Drawable implements Runnable {
    /** The plain sky's bottom colour (for code that needs a flat colour behind a screen). */
    static int bottom() {
        return Aurora.SKY;
    }

    // starfield tiles, in dp: x, y, radius, alpha (from the standard's two star layers)
    private static final float[] STILL = {20, 30, 1.2f, .9f, 120, 80, 1f, .6f, 60, 150, 1.4f, .8f, 170, 20, 1f, .5f,
            90, 190, 1f, .7f, 185, 120, 1f, .4f};
    private static final float STILL_W = 200, STILL_H = 210;
    private static final float[] TWINKLE = {50, 60, 1.8f, 1f, 240, 210, 1.5f, .9f, 160, 260, 2f, .8f, 290, 40, 1.4f, .9f};
    private static final float TWINKLE_W = 317, TWINKLE_H = 293;

    private final boolean glow;
    private final float dp;
    private final long born = SystemClock.uptimeMillis();
    private final Paint paint = new Paint(Paint.DITHER_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tail = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix m = new Matrix();
    private int lw = -1, lh = -1, lp = -1;
    private Shader fall, glow1, glow2, moon1, moon3, comet180, comet130;
    /** False while this sky is off screen (the feed page when Home shows another page). */
    private boolean active = true;
    /** The feed page's sky also stops while a full-screen pane covers Home. */
    private final boolean onHome;

    AuroraSky(Context c, boolean glow) {
        this(c, glow, false);
    }

    AuroraSky(Context c, boolean glow, boolean onHome) {
        this.glow = glow;
        this.onHome = onHome;
        active = !onHome; // the feed's sky waits until the feed is the page on screen
        dp = c.getResources().getDisplayMetrics().density;
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(Math.max(1f, dp));
    }

    /** Lets the sky move (it is on screen) or holds it still. */
    void setActive(boolean on) {
        if (active == on) return;
        active = on;
        if (on) invalidateSelf();
        else unscheduleSelf(this);
    }

    private static Shader ellipse(float cx, float cy, float rx, float ry, int color) {
        RadialGradient g = new RadialGradient(0, 0, 1f, new int[]{color, color & 0x00FFFFFF}, new float[]{0f, 0.7f},
                Shader.TileMode.CLAMP);
        Matrix mm = new Matrix();
        mm.setScale(rx, ry);
        mm.postTranslate(cx, cy);
        g.setLocalMatrix(mm);
        return g;
    }

    private Shader moon(int color) {
        // an 8dp moon: a solid core and a soft 6dp halo in the same colour
        float r = 10f * dp;
        return new RadialGradient(0, 0, r, new int[]{color, color, color & 0x88FFFFFF, color & 0x00FFFFFF},
                new float[]{0f, 0.38f, 0.48f, 1f}, Shader.TileMode.CLAMP);
    }

    private Shader comet(float len) {
        int star = Aurora.STAR_RGB;
        return new LinearGradient(-len / 2f, 0, len / 2f, 0, new int[]{star & 0x00FFFFFF, 0xF2000000 | star}, null,
                Shader.TileMode.CLAMP);
    }

    private boolean moving() {
        if (!glow || !active || !Moon.motion() || !LauncherApp.I.prefs.auroraMotion()) return false;
        return !onHome || !Gfx.driftPaused;
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        int w = b.width(), h = b.height();
        if (w <= 0 || h <= 0) return;
        if (w != lw || h != lh || lp != Aurora.palette()) {
            lw = w;
            lh = h;
            lp = Aurora.palette();
            fall = new LinearGradient(0, b.top, 0, b.bottom, Aurora.SKY_TOP, Aurora.SKY, Shader.TileMode.CLAMP);
            glow1 = ellipse(b.left, b.top, w * 0.9f, h * 0.55f, Aurora.GLOW_1);
            glow2 = ellipse(b.right, b.bottom, w * 0.8f, h * 0.5f, Aurora.GLOW_2);
            moon1 = moon(Aurora.A1);
            moon3 = moon(Aurora.A3);
            comet180 = comet(180 * dp);
            comet130 = comet(130 * dp);
        }
        paint.setShader(fall);
        c.drawRect(b, paint);
        paint.setShader(null);
        if (!glow) return;
        paint.setShader(glow1);
        c.drawRect(b, paint);
        paint.setShader(glow2);
        c.drawRect(b, paint);
        paint.setShader(null);

        boolean move = moving();
        // placed by the frame's own time, so the moons and comets advance evenly frame to frame
        long now = Moon.frameMs();
        float t = move ? (now - born) / 1000f : 0f;
        int star = Aurora.STAR_RGB;
        int save = c.save();
        c.clipRect(b);
        c.translate(b.left, b.top);

        // stars: a still layer, and a brighter one that fades to 25% and back every 7.2s
        stars(c, STILL, STILL_W, STILL_H, star, 1f, w, h);
        float tw = 1f;
        if (move) {
            float ph = (t % 7.2f) / 3.6f;
            float e = ph <= 1f ? ph : 2f - ph;
            e = (float) (0.5 - 0.5 * Math.cos(Math.PI * e));
            tw = 1f - 0.75f * e;
        }
        stars(c, TWINKLE, TWINKLE_W, TWINKLE_H, star, tw, w, h);

        // orbit rings every 120dp from the top-right corner, fading out from 35% to 80% of the diagonal
        float diag = (float) Math.hypot(w, h);
        float step = 120 * dp;
        for (float r = step; r < diag * 0.8f; r += step) {
            float k = r <= diag * 0.35f ? 1f : 1f - (r - diag * 0.35f) / (diag * 0.45f);
            ring.setColor(Util.withAlpha(0xFFFFFFFF, Math.round(0x1A * k)));
            c.drawCircle(w, 0, r, ring);
        }
        // two moons: accent 1 on the 240dp ring (48s a turn), accent 3 on the 480dp ring (90s)
        moonAt(c, moon1, w, 0, 240 * dp, (float) (Math.PI / 2 + 2 * Math.PI * (t / 48f)));
        moonAt(c, moon3, w, 0, 480 * dp, (float) (Math.PI + 2 * Math.PI * (t / 90f)));

        // comets: a 180dp streak every 11s from 6% down, a 130dp one every 13s from 38% (5.5s later); one at a time
        boolean comet = false;
        if (move) {
            comet = cometAt(c, comet180, 180 * dp, t, 11f, 0f, 0.06f, w, h);
            if (!comet) comet = cometAt(c, comet130, 130 * dp, t, 13f, 5.5f, 0.38f, w, h);
        }
        c.restoreToCount(save);

        // about 30 frames a second for the moons and stars, 60 while a comet passes, lined up with the display
        if (move) Moon.nextFrame(this, this, now, comet ? 60 : 30);
    }

    private void stars(Canvas c, float[] s, float tileW, float tileH, int rgb, float alpha, int w, int h) {
        float tw = tileW * dp, th = tileH * dp;
        for (float oy = 0; oy < h; oy += th) {
            for (float ox = 0; ox < w; ox += tw) {
                for (int i = 0; i < s.length; i += 4) {
                    float x = ox + s[i] * dp, y = oy + s[i + 1] * dp;
                    if (x > w || y > h) continue;
                    dot.setShader(null);
                    dot.setColor(((Math.round(255 * s[i + 3] * alpha) & 0xFF) << 24) | rgb);
                    c.drawCircle(x, y, Math.max(0.6f, s[i + 2] * 0.6f) * dp, dot);
                }
            }
        }
    }

    private void moonAt(Canvas c, Shader sh, float cx, float cy, float r, float ang) {
        float x = cx + (float) Math.cos(ang) * r, y = cy + (float) Math.sin(ang) * r;
        m.setTranslate(x, y);
        sh.setLocalMatrix(m);
        dot.setShader(sh);
        dot.setColor(0xFF000000);
        c.drawCircle(x, y, 10f * dp, dot);
        dot.setShader(null);
    }

    /** Draws a comet if one is passing; true if it drew. */
    private boolean cometAt(Canvas c, Shader sh, float len, float t, float period, float delay, float top, int w, int h) {
        if (t < delay) return false;
        float f = ((t - delay) % period) / period;
        if (f > 0.12f) return false;
        float p = f / 0.12f;
        float a = f < 0.02f ? f / 0.02f : 1f - (f - 0.02f) / 0.10f;
        float vw = w;
        float x = -0.2f * vw + len / 2f + p * 1.30f * vw;
        float y = top * h + p * 0.58f * vw;
        int save = c.save();
        c.translate(x, y);
        c.rotate(24f);
        m.reset();
        sh.setLocalMatrix(m);
        tail.setShader(sh);
        tail.setColor(0xFF000000);
        tail.setAlpha(Math.round(255 * Util.clamp(a, 0f, 1f)));
        float th = 0.75f * dp;
        c.drawRoundRect(-len / 2f, -th, len / 2f, th, th, th, tail);
        c.restoreToCount(save);
        return true;
    }

    @Override
    public void run() {
        invalidateSelf();
    }

    @Override
    public boolean setVisible(boolean visible, boolean restart) {
        if (!visible) unscheduleSelf(this);
        return super.setVisible(visible, restart);
    }

    @Override public void setAlpha(int a) {}
    @Override public void setColorFilter(ColorFilter cf) {}
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
