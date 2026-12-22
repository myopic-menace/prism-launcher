package app.personal.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * The blurred wallpaper behind Prism's glass. Nothing is blurred live: each kind of frost is one
 * small blurred copy of the scene, made once and kept, then drawn lined up with the screen. Only
 * for Prism's own wallpapers; with any other there is no picture to use and glass stays solid.
 */
final class Frost {
    private Frost() {}

    /** The dock, the drawer's backdrop, the glass numerals, and cards on Home. */
    static final int PANEL = 0, DRAWER = 1, NUMERAL = 2, CARD = 3;
    /** Blur, saturation and brightness of each kind, in units of a 412-wide screen. */
    private static final float[] SIGMA = {20f, 16f, 7f, 20f}, SAT = {1.35f, 1.2f, 1.25f, 1.3f}, LIGHT = {1f, 1f, 1.4f, 1f};
    /** Pictures are half a unit fine: 206 across. */
    private static final int W = 206;

    private static final Bitmap[] made = new Bitmap[4];
    private static int madeFor = -1;

    /** The blurred scene, or null when the wallpaper isn't one of Prism's. A few milliseconds the first time. */
    static synchronized Bitmap get(Context c, int kind) {
        if (!Scenes.active()) return null;
        int scene = Scenes.current();
        if (madeFor != scene) {
            made[0] = made[1] = made[2] = made[3] = null;
            madeFor = scene;
        }
        if (made[kind] == null) {
            Bitmap s = Scenes.still(c, scene);
            if (s == null) return null;
            made[kind] = blurred(s, SIGMA[kind] * W / 412f, SAT[kind], LIGHT[kind]);
        }
        return made[kind];
    }

    /** The numerals' frost for a scene, whether or not it's the one behind Home. */
    static Bitmap numerals(Context c, int scene) {
        Bitmap s = Scenes.still(c, scene);
        return s == null ? null : blurred(s, SIGMA[NUMERAL] * W / 412f, SAT[NUMERAL], LIGHT[NUMERAL]);
    }

    static Bitmap blurred(Bitmap s, float sigma, float sat, float light) {
        int h = Math.max(1, Math.round(s.getHeight() * W / (float) s.getWidth()));
        Bitmap b = Bitmap.createScaledBitmap(s, W, h, true);
        int[] px = new int[W * h];
        b.getPixels(px, 0, W, 0, 0, W, h);
        float[] f = new float[px.length * 3];
        for (int i = 0; i < px.length; i++) {
            f[i * 3] = px[i] >> 16 & 255;
            f[i * 3 + 1] = px[i] >> 8 & 255;
            f[i * 3 + 2] = px[i] & 255;
        }
        // three box blurs are as good as a gaussian; floats, so dark gradients don't turn into steps
        int r = Math.max(1, Math.round((float) (Math.sqrt(4 * sigma * sigma + 1) - 1) / 2f));
        float[] t = new float[f.length];
        for (int k = 0; k < 3; k++) {
            box(f, t, W, h, r, 3, W * 3);
            box(t, f, h, W, r, W * 3, 3);
        }
        java.util.Random dither = new java.util.Random(7);
        for (int i = 0; i < px.length; i++) {
            float x = f[i * 3], y = f[i * 3 + 1], z = f[i * 3 + 2];
            float l = (0.213f * x + 0.715f * y + 0.072f * z) * (1 - sat), n = dither.nextFloat();
            px[i] = 0xFF000000 | clamp((l + x * sat) * light + n) << 16 | clamp((l + y * sat) * light + n) << 8 | clamp((l + z * sat) * light + n);
        }
        return Bitmap.createBitmap(px, W, h, Bitmap.Config.ARGB_8888);
    }

    private static int clamp(float v) {
        return v < 0 ? 0 : v > 255 ? 255 : (int) v;
    }

    /** One pass of a moving average along lines of n pixels; the ends repeat. */
    private static void box(float[] in, float[] out, int n, int lines, int r, int step, int line) {
        float k = 1f / (2 * r + 1);
        for (int l = 0; l < lines; l++) {
            for (int ch = 0; ch < 3; ch++) {
                int o = l * line + ch;
                float sum = in[o] * (r + 1);
                for (int i = 1; i <= r; i++) sum += in[o + Math.min(i, n - 1) * step];
                for (int i = 0; i < n; i++) {
                    out[o + i * step] = sum * k;
                    sum += in[o + Math.min(i + r + 1, n - 1) * step] - in[o + Math.max(i - r, 0) * step];
                }
            }
        }
    }

    /** A paint that shows the frost lined up with the screen, for a drawable (or view) whose own corner is at x, y on it. */
    static final class Lined {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        private final int kind;
        private final Matrix m = new Matrix();
        private final int[] at = new int[2];
        private Bitmap of;
        private BitmapShader shader;

        Lined(int kind) {
            this.kind = kind;
        }

        /** Lines it up for a view; false when there is no frost to draw. */
        boolean place(View v) {
            return place(v, 0, 0);
        }

        /** The same for something drawn at dx, dy inside the view. */
        boolean place(View v, float dx, float dy) {
            Bitmap b = get(v.getContext(), kind);
            if (b == null) return false;
            if (b != of) {
                of = b;
                shader = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            }
            v.getLocationOnScreen(at);
            float s = v.getResources().getDisplayMetrics().widthPixels / (float) W;
            m.setScale(s, s);
            m.postTranslate(-at[0] - dx, -at[1] - dy);
            shader.setLocalMatrix(m);
            paint.setColor(0xFF000000);
            paint.setShader(shader);
            return true;
        }
    }

    /** The Letters drawer's backdrop: the blurred scene, darkened. */
    static final class Backdrop extends Drawable {
        private final Lined frost = new Lined(DRAWER);

        @Override
        public void draw(Canvas c) {
            Object cb = getCallback();
            if (cb instanceof View && frost.place((View) cb)) c.drawRect(getBounds(), frost.paint);
            else c.drawColor(Aurora.SKY);
            c.drawColor(0x9E030610);
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.OPAQUE;
        }
    }
}
