package app.personal.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import java.io.InputStream;

/**
 * The Northlight backdrop behind Prism's own screens in dark mode: deep blue, lighter top-left,
 * with one soft band of aurora light (teal, blue, violet) a third of the way down, scattered wide
 * as if seen through frosted glass. The light is the painted backdrop Ev approved on the Aurora
 * canvas, shipped as a small image (assets/aurora_sky.webp, all blur, so it scales up cleanly) and
 * drawn to cover the screen. With "Aurora glow" off only the blue base remains.
 */
final class AuroraSky extends Drawable {
    /** The base when there is no image: lighter blue top-left, deep blue top-right, night blue at the bottom. */
    static final int TL = 0xFF243149, TR = 0xFF171F38, BOTTOM = 0xFF0E1427;

    private static Bitmap shared;
    private static boolean tried;

    private final boolean light;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Rect src = new Rect();
    private int lw = -1, lh = -1;
    private Shader top, fall;

    AuroraSky(Context c, boolean light) {
        this.light = light;
        if (light) load(c);
    }

    private static synchronized Bitmap load(Context c) {
        if (tried) return shared;
        tried = true;
        InputStream in = null;
        try {
            in = c.getAssets().open("aurora_sky.webp");
            shared = BitmapFactory.decodeStream(in);
        } catch (Throwable t) {
            shared = null; // fall back to the base gradient
        } finally {
            try {
                if (in != null) in.close();
            } catch (Exception ignored) {
            }
        }
        return shared;
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        int w = b.width(), h = b.height();
        if (w <= 0 || h <= 0) return;
        Bitmap bm = light ? shared : null;
        if (bm != null) {
            // cover: scale to fill, cropping the sides (or the bottom, which is plain night) evenly
            float s = Math.max(w / (float) bm.getWidth(), h / (float) bm.getHeight());
            int sw = Math.round(w / s), sh = Math.round(h / s);
            int sx = (bm.getWidth() - sw) / 2;
            src.set(sx, 0, sx + sw, Math.min(bm.getHeight(), sh));
            c.drawBitmap(bm, src, b, paint);
            return;
        }
        if (w != lw || h != lh) {
            lw = w;
            lh = h;
            top = new LinearGradient(b.left, 0, b.right, 0, TL, TR, Shader.TileMode.CLAMP);
            fall = new LinearGradient(0, b.top, 0, b.top + h * 0.82f, new int[]{BOTTOM & 0x00FFFFFF, BOTTOM},
                    null, Shader.TileMode.CLAMP);
        }
        paint.setShader(top);
        c.drawRect(b, paint);
        paint.setShader(fall);
        c.drawRect(b, paint);
        paint.setShader(null);
    }

    @Override public void setAlpha(int a) {}
    @Override public void setColorFilter(ColorFilter cf) {}
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
