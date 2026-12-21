package app.personal.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * The Duskfall backdrop behind Prism's own screens: a fixed vertical gradient from #04091A through
 * #141F38 at 55% to #000103. Quiet by rule: no stars, moving glows, outlines, stripes or added blue
 * wash, and nothing moves, so it is drawn once and only again when its size changes. (The class
 * keeps its Moonglass name; the sky, moons and comets it used to draw are gone.)
 */
final class AuroraSky extends Drawable {
    /** The backdrop's bottom colour (for code that needs a flat colour behind a screen). */
    static int bottom() {
        return Aurora.SKY;
    }

    private final Paint paint = new Paint(Paint.DITHER_FLAG);
    private int lh = -1, lt = -1;
    private int alpha = 255;

    AuroraSky(Context c, boolean glow) {
    }

    AuroraSky(Context c, boolean glow, boolean onHome) {
    }

    /** The plain backdrop, for code that only wants the colours. */
    static AuroraSky plain(Context c) {
        return new AuroraSky(c, false);
    }

    /** Kept for callers: the backdrop never moves, so there is nothing to start or stop. */
    void setActive(boolean on) {
    }

    /** The backdrop's gradient over a screen [top, top + h]. */
    static Shader shader(float top, float h) {
        return new LinearGradient(0, top, 0, top + Math.max(1f, h), new int[]{Aurora.SKY_TOP, Aurora.SKY_MID, Aurora.SKY},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        if (b.height() != lh || b.top != lt) {
            lh = b.height();
            lt = b.top;
            paint.setShader(shader(b.top, b.height()));
        }
        paint.setAlpha(alpha);
        c.drawRect(b, paint);
    }

    @Override public void setAlpha(int a) { alpha = a; invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
    @Override public int getOpacity() { return alpha == 255 ? PixelFormat.OPAQUE : PixelFormat.TRANSLUCENT; }
}
