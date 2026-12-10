package app.personal.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlendMode;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import java.util.Random;

/**
 * Ev's "Noctilucent Glow" backdrop (3.10), behind Settings, Feeds, the widget picker, the stack
 * editor, Hidden apps and the reader's default theme: a near-black navy base with a faint teal glow
 * top-left and plum glow bottom-right, and one wide, heavily blurred ribbon of light (teal, sky,
 * periwinkle, violet, rose) slightly above the middle and tilted a few degrees, blended as light at
 * 25%, with faint silk streaks at 5%. Static. Rendered once at quarter size, shared, and scaled up
 * (it is all blur, so nothing is lost).
 */
final class GlowDrawable extends Drawable {
    static final int BASE = 0xFF0C1220;
    private static final int TEAL_GLOW = 0x487A8C, PLUM_GLOW = 0x624A86;
    /** Ribbon colours left to right, a little more saturated than the spec so they read as light. */
    private static final int[] RIBBON = {0xFF7FE6D2, 0xFF9FDBFA, 0xFFB8CEFF, 0xFFAE9CF0, 0xFFF3A2C8};
    private static final float[] STOPS = {0f, 0.27f, 0.52f, 0.76f, 1f};
    /** Strength of the ribbon (screen blend) and of the streak texture. */
    private static final float BAND = 0.25f, STREAK = 0.05f;

    private static Bitmap shared;
    private static int sharedW, sharedH;

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Rect src = new Rect();

    GlowDrawable(Context c) {
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0) return;
        Bitmap bm = get(b.width(), b.height());
        if (bm == null) {
            c.drawColor(BASE);
            return;
        }
        src.set(0, 0, bm.getWidth(), bm.getHeight());
        c.drawBitmap(bm, src, b, paint);
    }

    private static synchronized Bitmap get(int w, int h) {
        if (shared != null && sharedW == w && sharedH == h) return shared;
        try {
            shared = render(w, h);
        } catch (Throwable t) {
            shared = null; // out of memory: fall back to the flat base colour
        }
        sharedW = w;
        sharedH = h;
        return shared;
    }

    private static Bitmap render(int fullW, int fullH) {
        int w = Math.max(2, fullW / 4), h = Math.max(2, fullH / 4);
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        c.drawColor(BASE);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        corner(c, p, 0, 0, w * 0.6f, h * 0.42f, TEAL_GLOW);
        corner(c, p, w, h, w * 0.62f, h * 0.44f, PLUM_GLOW);

        // the ribbon, drawn in a 412 x 892 design space
        float sx = w / 412f, sy = h / 892f;
        c.save();
        c.scale(sx, sy);
        c.rotate(-5f, 206f, 380f);
        Path band = new Path();
        band.moveTo(-160, 330);
        band.cubicTo(0, 250, 150, 300, 240, 350);
        band.cubicTo(330, 400, 470, 420, 580, 330);
        band.lineTo(580, 455);
        band.cubicTo(470, 520, 330, 470, 240, 440);
        band.cubicTo(150, 410, 0, 380, -160, 450);
        band.close();
        p.setShader(new LinearGradient(-160, 0, 580, 0, RIBBON, STOPS, Shader.TileMode.CLAMP));
        p.setBlendMode(BlendMode.SCREEN);
        p.setAlpha(Math.round(255 * BAND));
        p.setMaskFilter(new BlurMaskFilter(Math.max(1f, sigmaToRadius(58f * (sx + sy) / 2f)), BlurMaskFilter.Blur.NORMAL));
        c.drawPath(band, p);

        // fine silk streaks along the ribbon
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f);
        p.setAlpha(Math.round(255 * STREAK));
        p.setMaskFilter(new BlurMaskFilter(Math.max(0.6f, 3.4f * (sx + sy) / 2f), BlurMaskFilter.Blur.NORMAL));
        for (float o : new float[]{0, 20, 38}) {
            Path s = new Path();
            s.moveTo(-60, 372 + o);
            s.cubicTo(60 + o * 0.5f, 318 + o * 1.25f, 170, 352 + o, 250, 384 + o * 0.85f);
            s.cubicTo(330, 416 + o * 0.8f, 420, 430 + o * 0.75f, 500, 380 + o * 0.95f);
            c.drawPath(s, p);
        }
        c.restore();

        // ±1 noise per channel so the scaled-up gradient doesn't band
        int[] px = new int[w * h];
        bm.getPixels(px, 0, w, 0, 0, w, h);
        Random r = new Random(11);
        for (int i = 0; i < px.length; i++) {
            int d = r.nextInt(3) - 1;
            if (d == 0) continue;
            int v = px[i];
            px[i] = 0xFF000000 | clamp(((v >> 16) & 0xFF) + d) << 16 | clamp(((v >> 8) & 0xFF) + d) << 8 | clamp((v & 0xFF) + d);
        }
        bm.setPixels(px, 0, w, 0, 0, w, h);
        return bm;
    }

    /** Blur radius for a Gaussian sigma, matching how BlurMaskFilter reads its radius. */
    private static float sigmaToRadius(float sigma) {
        return (sigma - 0.5f) / 0.57735f;
    }

    /** A soft elliptical corner glow of {@code rgb}, centred on (x, y). */
    private static void corner(Canvas c, Paint p, float x, float y, float rx, float ry, int rgb) {
        c.save();
        c.translate(x, y);
        c.scale(1f, ry / rx);
        p.setShader(new RadialGradient(0, 0, rx, new int[]{0x33000000 | rgb, 0x14000000 | rgb, rgb},
                new float[]{0f, 0.42f, 0.7f}, Shader.TileMode.CLAMP));
        c.drawCircle(0, 0, rx, p);
        p.setShader(null);
        c.restore();
    }

    private static int clamp(int v) {
        return v < 0 ? 0 : v > 255 ? 255 : v;
    }

    @Override public void setAlpha(int a) {}
    @Override public void setColorFilter(ColorFilter f) {}
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
