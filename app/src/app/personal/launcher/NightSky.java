package app.personal.launcher;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Discovery's night sky behind Prism's own screens when Glow is off: darkest at the top, a navy glow top-right, a few faint stars. */
final class NightSky extends Drawable {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int lw = -1, lh = -1;
    private LinearGradient sky;
    private RadialGradient glow;
    private final float[] stars = new float[40 * 3];

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        if (b.width() != lw || b.height() != lh) {
            lw = b.width();
            lh = b.height();
            sky = new LinearGradient(0, 0, 0, lh, new int[]{0xFF0B1220, 0xFF0F1626, 0xFF151D33}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
            glow = new RadialGradient(lw * 0.9f, 0, Math.max(lw, lh) * 0.55f, 0xA022305A, 0x0022305A, Shader.TileMode.CLAMP);
            long seed = 7;
            for (int i = 0; i < 40; i++) {
                seed = seed * 16807 % 2147483647; stars[i * 3] = lw * (seed / 2147483647f);
                seed = seed * 16807 % 2147483647; stars[i * 3 + 1] = lh * 0.3f * (seed / 2147483647f);
                seed = seed * 16807 % 2147483647; stars[i * 3 + 2] = seed / 2147483647f;
            }
        }
        p.setShader(sky);
        c.drawRect(b, p);
        p.setShader(glow);
        c.drawRect(b, p);
        p.setShader(null);
        float dp = lw / 412f;
        for (int i = 0; i < 40; i++) {
            float k = stars[i * 3 + 2];
            p.setColor(Util.withAlpha(0xFFD3EFF7, (int) (40 + 110 * k)));
            c.drawCircle(b.left + stars[i * 3], b.top + stars[i * 3 + 1], dp * (0.4f + 0.8f * k), p);
        }
    }

    @Override public void setAlpha(int a) {}
    @Override public void setColorFilter(ColorFilter cf) {}
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
