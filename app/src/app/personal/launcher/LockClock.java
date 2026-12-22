package app.personal.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * The Cut Glass numerals {@link PrismWallpaper} draws on the lock screen, as one picture and where it goes.
 * Android's own clock still shows above them: an app can't replace that. Off unless it is switched on in Settings.
 */
final class LockClock {
    final String time;
    final Bitmap picture;
    final int x, y, w, h;

    private static Bitmap frost;
    private static int frostFor = -1;

    static boolean on() {
        return LauncherApp.I.prefs.lockClock();
    }

    /** The frost is the opened scene's, as on Home. Kept, so a new minute costs only the numerals. */
    private static synchronized Bitmap frost(Context c, int scene) {
        if (frost == null || frostFor != scene) {
            frost = Frost.numerals(c, scene);
            frostFor = scene;
        }
        return frost;
    }

    static synchronized void forget() {
        frost = null;
    }

    /** For a screen of w by h pixels. Takes some milliseconds, so not on the main thread. */
    LockClock(Context c, String time, int scene, int w, int h) {
        this.time = time;
        this.w = w;
        this.h = h;
        float dp = Util.dpf(c, 1f), across = Math.min(w, h);
        CutGlass g = new CutGlass(time, CutGlass.sizeFor(time) * across / 412f);
        float room = across - 24 * dp;
        if (g.w > room) g = new CutGlass(time, g.size * room / g.w);
        float m = (float) Math.ceil(g.size * 0.22f);
        x = Math.round((w - g.w) / 2f - m);
        y = Math.round(Math.min(128 * dp, h * 0.2f) - m);
        Bitmap f = frost(c, scene), shadow = g.shadowBitmap(m);
        Bitmap top = g.glassBitmap(m, f != null, 1.4f * dp);
        picture = Bitmap.createBitmap(top.getWidth(), top.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas o = new Canvas(picture);
        o.drawBitmap(shadow, null, new RectF(0, 0, shadow.getWidth() * 4, shadow.getHeight() * 4), new Paint(Paint.FILTER_BITMAP_FLAG));
        Paint base = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        base.setColor(f == null ? CutGlass.PLAIN : 0xFF000000);
        if (f != null) {
            BitmapShader s = new BitmapShader(f, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix k = new Matrix();
            k.setScale(w / (float) f.getWidth(), w / (float) f.getWidth());
            k.postTranslate(-x - m, -y - m);
            s.setLocalMatrix(k);
            base.setShader(s);
        }
        o.save();
        o.translate(m, m);
        o.drawPath(g.all, base);
        o.restore();
        o.drawBitmap(top, 0, 0, null);
    }
}
