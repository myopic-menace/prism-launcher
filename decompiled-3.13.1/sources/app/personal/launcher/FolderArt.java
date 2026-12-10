package app.personal.launcher;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import app.personal.launcher.IconStore;
import java.util.List;

/* loaded from: classes.dex */
final class FolderArt {

    static final class Result {
        final Bitmap icon;
        final IconStore.Layers layers;

        Result(Bitmap bitmap, IconStore.Layers layers) {
            this.icon = bitmap;
            this.layers = layers;
        }
    }

    private FolderArt() {
    }

    private static Result glyphs(List<AppEntry> list, int i) {
        IconStore iconStore = LauncherApp.I.icons;
        Bitmap copy = iconStore.emptyTile(i).copy(Bitmap.Config.ARGB_8888, true);
        Bitmap createBitmap = Bitmap.createBitmap(i, i, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(copy);
        Canvas canvas2 = new Canvas(createBitmap);
        int min = Math.min(9, list.size());
        int i2 = min <= 4 ? 2 : 3;
        float f = i * (IconStore.roundLook(LauncherApp.I.prefs.glassLook()) ? i2 == 2 ? 0.22f : 0.21f : i2 == 2 ? 0.17f : 0.15f);
        float f2 = (i - (2.0f * f)) / i2;
        float f3 = f2 * (i2 == 2 ? 1.5f : 1.6f);
        Paint paint = new Paint(3);
        Paint paint2 = new Paint(3);
        paint2.setColorFilter(new ColorMatrixColorFilter(new float[]{0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.42f, 0.0f}));
        Paint paint3 = new Paint(3);
        RectF rectF = new RectF();
        for (int i3 = 0; i3 < min; i3++) {
            float f4 = (f2 / 2.0f) + ((i3 % i2) * f2) + f;
            float f5 = (f2 / 2.0f) + ((i3 / i2) * f2) + f;
            IconStore.Layers layersNow = iconStore.layersNow(list.get(i3));
            if (layersNow != null) {
                rectF.set(f4 - (f3 / 2.0f), f5 - (f3 / 2.0f), f4 + (f3 / 2.0f), f5 + (f3 / 2.0f));
                rectF.offset(0.0f, i * 0.012f);
                canvas.drawBitmap(layersNow.glyph, (Rect) null, rectF, paint2);
                rectF.offset(0.0f, (-i) * 0.012f);
                canvas2.drawBitmap(layersNow.glyph, (Rect) null, rectF, paint);
            } else {
                Bitmap bitmap = iconStore.get(list.get(i3), 2);
                float f6 = 0.86f * f2;
                rectF.set(f4 - (f6 / 2.0f), f5 - (f6 / 2.0f), f4 + (f6 / 2.0f), f5 + (f6 / 2.0f));
                canvas2.drawBitmap(bitmap, (Rect) null, rectF, paint3);
            }
        }
        Bitmap copy2 = copy.copy(Bitmap.Config.ARGB_8888, true);
        new Canvas(copy2).drawBitmap(createBitmap, 0.0f, 0.0f, (Paint) null);
        return new Result(copy2, new IconStore.Layers(copy, createBitmap));
    }

    static Result make(List<AppEntry> list, int i, boolean z) {
        Result glyphs;
        return (!IconStore.layered() || (glyphs = glyphs(list, i)) == null) ? new Result(render(list, i, z), null) : glyphs;
    }

    static Bitmap render(List<AppEntry> list, int i, boolean z) {
        Bitmap createBitmap = Bitmap.createBitmap(i, i, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(createBitmap);
        float f = i * 0.045f;
        Path squircle = Gfx.squircle(f, f, i - f, i - f);
        Paint paint = new Paint(1);
        paint.setColor(939524096);
        paint.setMaskFilter(new BlurMaskFilter(i * 0.05f, BlurMaskFilter.Blur.NORMAL));
        canvas.save();
        canvas.translate(0.0f, i * 0.028f);
        canvas.drawPath(squircle, paint);
        canvas.restore();
        canvas.save();
        canvas.clipPath(squircle);
        Paint paint2 = new Paint(1);
        paint2.setColor(z ? 1726541045 : -1996488705);
        canvas.drawRect(0.0f, 0.0f, i, i, paint2);
        Paint paint3 = new Paint(1);
        paint3.setShader(new LinearGradient(0.0f, 0.0f, 0.0f, i, new int[]{1442840575, 285212671, 16777215, 570425344}, new float[]{0.0f, 0.4f, 0.65f, 1.0f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0.0f, 0.0f, i, i, paint3);
        int min = Math.min(9, list.size());
        float f2 = i * 0.15f;
        float f3 = (i - (2.0f * f2)) / 3.0f;
        float f4 = f3 * 0.88f;
        Paint paint4 = new Paint(3);
        for (int i2 = 0; i2 < min; i2++) {
            float f5 = ((i2 % 3) * f3) + f2 + (f3 / 2.0f);
            float f6 = ((i2 / 3) * f3) + f2 + (f3 / 2.0f);
            canvas.drawBitmap(LauncherApp.I.icons.get(list.get(i2), LauncherApp.I.prefs.iconMode()), (Rect) null, new RectF(f5 - (f4 / 2.0f), f6 - (f4 / 2.0f), f5 + (f4 / 2.0f), f6 + (f4 / 2.0f)), paint4);
        }
        canvas.restore();
        Paint paint5 = new Paint(1);
        paint5.setStyle(Paint.Style.STROKE);
        paint5.setStrokeWidth(i * 0.022f);
        paint5.setShader(new LinearGradient(0.0f, 0.0f, i, i, new int[]{-855638017, 452984831, 452984831, 1895825407}, new float[]{0.0f, 0.42f, 0.62f, 1.0f}, Shader.TileMode.CLAMP));
        canvas.drawPath(squircle, paint5);
        return createBitmap;
    }
}
