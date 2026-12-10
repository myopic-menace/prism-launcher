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
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import java.util.Random;

/* loaded from: classes.dex */
final class GlowDrawable extends Drawable {
    private static final float BAND = 0.25f;
    static final int BASE = -15986144;
    private static final int[] RIBBON = {-8395054, -6300678, -4665601, -5333776, -810296};
    private static final float[] STOPS = {0.0f, 0.27f, 0.52f, 0.76f, 1.0f};
    private static final float STREAK = 0.05f;
    private static Bitmap shared;
    private static int sharedH;
    private static int sharedW;
    private final Paint paint = new Paint(6);
    private final Rect src = new Rect();

    GlowDrawable(Context context) {
    }

    private static int clamp(int i) {
        if (i < 0) {
            return 0;
        }
        if (i > 255) {
            return 255;
        }
        return i;
    }

    private static void corner(Canvas canvas, Paint paint, float f, float f2, float f3, float f4, int i) {
        canvas.save();
        canvas.translate(f, f2);
        canvas.scale(1.0f, f4 / f3);
        paint.setShader(new RadialGradient(0.0f, 0.0f, f3, new int[]{855638016 | i, 335544320 | i, i}, new float[]{0.0f, 0.42f, 0.7f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(0.0f, 0.0f, f3, paint);
        paint.setShader(null);
        canvas.restore();
    }

    private static synchronized Bitmap get(int i, int i2) {
        Bitmap bitmap;
        synchronized (GlowDrawable.class) {
            if (shared != null && sharedW == i && sharedH == i2) {
                bitmap = shared;
            } else {
                try {
                    shared = render(i, i2);
                } catch (Throwable th) {
                    shared = null;
                }
                sharedW = i;
                sharedH = i2;
                bitmap = shared;
            }
        }
        return bitmap;
    }

    private static Bitmap render(int i, int i2) {
        int max = Math.max(2, i / 4);
        int max2 = Math.max(2, i2 / 4);
        Bitmap createBitmap = Bitmap.createBitmap(max, max2, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(createBitmap);
        canvas.drawColor(BASE);
        Paint paint = new Paint(5);
        corner(canvas, paint, 0.0f, 0.0f, max * 0.6f, max2 * 0.42f, 4749964);
        corner(canvas, paint, max, max2, max * 0.62f, max2 * 0.44f, 6441606);
        float f = max / 412.0f;
        float f2 = max2 / 892.0f;
        canvas.save();
        canvas.scale(f, f2);
        canvas.rotate(-5.0f, 206.0f, 380.0f);
        Path path = new Path();
        path.moveTo(-160.0f, 330.0f);
        path.cubicTo(0.0f, 250.0f, 150.0f, 300.0f, 240.0f, 350.0f);
        path.cubicTo(330.0f, 400.0f, 470.0f, 420.0f, 580.0f, 330.0f);
        path.lineTo(580.0f, 455.0f);
        path.cubicTo(470.0f, 520.0f, 330.0f, 470.0f, 240.0f, 440.0f);
        path.cubicTo(150.0f, 410.0f, 0.0f, 380.0f, -160.0f, 450.0f);
        path.close();
        paint.setShader(new LinearGradient(-160.0f, 0.0f, 580.0f, 0.0f, RIBBON, STOPS, Shader.TileMode.CLAMP));
        paint.setBlendMode(BlendMode.SCREEN);
        paint.setAlpha(Math.round(63.75f));
        paint.setMaskFilter(new BlurMaskFilter(Math.max(1.0f, (((58.0f * (f + f2)) / 2.0f) - 0.5f) / 0.57735f), BlurMaskFilter.Blur.NORMAL));
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.6f);
        paint.setAlpha(Math.round(12.75f));
        paint.setMaskFilter(new BlurMaskFilter(Math.max(0.6f, (3.4f * (f + f2)) / 2.0f), BlurMaskFilter.Blur.NORMAL));
        for (float f3 : new float[]{0.0f, 20.0f, 38.0f}) {
            Path path2 = new Path();
            path2.moveTo(-60.0f, 372.0f + f3);
            path2.cubicTo(60.0f + (0.5f * f3), 318.0f + (1.25f * f3), 170.0f, 352.0f + f3, 250.0f, 384.0f + (0.85f * f3));
            path2.cubicTo(330.0f, 416.0f + (0.8f * f3), 420.0f, 430.0f + (0.75f * f3), 500.0f, 380.0f + (f3 * 0.95f));
            canvas.drawPath(path2, paint);
        }
        canvas.restore();
        int[] iArr = new int[max * max2];
        createBitmap.getPixels(iArr, 0, max, 0, 0, max, max2);
        Random random = new Random(11L);
        for (int i3 = 0; i3 < iArr.length; i3++) {
            int nextInt = random.nextInt(3) - 1;
            if (nextInt != 0) {
                int i4 = iArr[i3];
                iArr[i3] = clamp(nextInt + (i4 & 255)) | (-16777216) | (clamp(((i4 >> 16) & 255) + nextInt) << 16) | (clamp(((i4 >> 8) & 255) + nextInt) << 8);
            }
        }
        createBitmap.setPixels(iArr, 0, max, 0, 0, max, max2);
        return createBitmap;
    }

    @Override // android.graphics.drawable.Drawable
    public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        if (bounds.width() <= 0 || bounds.height() <= 0) {
            return;
        }
        Bitmap bitmap = get(bounds.width(), bounds.height());
        if (bitmap == null) {
            canvas.drawColor(BASE);
        } else {
            this.src.set(0, 0, bitmap.getWidth(), bitmap.getHeight());
            canvas.drawBitmap(bitmap, this.src, bounds, this.paint);
        }
    }

    @Override // android.graphics.drawable.Drawable
    public int getOpacity() {
        return -1;
    }

    @Override // android.graphics.drawable.Drawable
    public void setAlpha(int i) {
    }

    @Override // android.graphics.drawable.Drawable
    public void setColorFilter(ColorFilter colorFilter) {
    }
}
