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

/**
 * The Skyglass backdrop behind Prism's own screens: near-black navy (sky top #080C1C down to sky
 * #050814) with a faint blue glow from the top-left corner and a faint violet one from the
 * bottom-right. Nothing brighter sits behind the glass. With "Sky glow" off, or on a reading
 * page, only the plain sky remains.
 */
final class AuroraSky extends Drawable {
    static final int TOP = 0xFF080C1C, BOTTOM = 0xFF050814;
    /** Glow colours from the standard: blue rgba(60,90,255,.22), violet rgba(130,90,255,.18). */
    static final int GLOW_BLUE = 0x383C5AFF, GLOW_VIOLET = 0x2E825AFF;

    private final boolean glow;
    private final Paint paint = new Paint(Paint.DITHER_FLAG);
    private int lw = -1, lh = -1;
    private Shader fall, blue, violet;

    AuroraSky(Context c, boolean glow) {
        this.glow = glow;
    }

    private static Shader ellipse(float cx, float cy, float rx, float ry, int color) {
        RadialGradient g = new RadialGradient(0, 0, 1f, new int[]{color, color & 0x00FFFFFF}, new float[]{0f, 0.7f},
                Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setScale(rx, ry);
        m.postTranslate(cx, cy);
        g.setLocalMatrix(m);
        return g;
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        int w = b.width(), h = b.height();
        if (w <= 0 || h <= 0) return;
        if (w != lw || h != lh) {
            lw = w;
            lh = h;
            fall = new LinearGradient(0, b.top, 0, b.bottom, TOP, BOTTOM, Shader.TileMode.CLAMP);
            blue = ellipse(b.left, b.top, w * 0.9f, h * 0.55f, GLOW_BLUE);
            violet = ellipse(b.right, b.bottom, w * 0.8f, h * 0.5f, GLOW_VIOLET);
        }
        paint.setShader(fall);
        c.drawRect(b, paint);
        if (glow) {
            paint.setShader(blue);
            c.drawRect(b, paint);
            paint.setShader(violet);
            c.drawRect(b, paint);
        }
        paint.setShader(null);
    }

    @Override public void setAlpha(int a) {}
    @Override public void setColorFilter(ColorFilter cf) {}
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
