package app.personal.launcher;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import java.util.Random;

/* loaded from: classes.dex */
final class GlassDrawable extends Drawable {
    private static Bitmap noise;
    private boolean frost;
    private RadialGradient glintShader;
    private final float radius;
    private RadialGradient spotShader;
    private boolean squareBottom;
    private final int strokeColor;
    private final float strokeW;
    private final Paint fill = new Paint(1);
    private final Paint stroke = new Paint(1);
    private final Paint spot = new Paint(1);
    private final Paint glint = new Paint(1);
    private final RectF r = new RectF();
    private final Matrix m = new Matrix();
    private int shaderW = -1;
    private int shaderH = -1;
    private int edgeH = -1;
    private final Paint haze = new Paint(1);
    private final Paint grain = new Paint(1);
    private int hazeH = -1;

    GlassDrawable(int i, int i2, float f, float f2) {
        this.radius = f2;
        this.strokeW = f;
        this.fill.setColor(i);
        this.stroke.setStyle(Paint.Style.STROKE);
        this.stroke.setStrokeWidth(f);
        this.stroke.setColor(i2);
        this.strokeColor = i2;
        this.glint.setStyle(Paint.Style.STROKE);
        this.glint.setStrokeWidth(Math.max(f, 1.2f) * 1.4f);
        Tilt.I.watch(this);
    }

    private void ensureEdge(int i) {
        if (i == this.edgeH) {
            return;
        }
        this.edgeH = i;
        int alpha = Color.alpha(this.strokeColor);
        int i2 = this.strokeColor & 16777215;
        this.stroke.setShader(new LinearGradient(0.0f, 0.0f, 0.0f, Math.max(1, i), new int[]{(Math.min(176, Math.round(alpha * 2.2f)) << 24) | (i2 != 0 ? i2 : 16777215), this.strokeColor, i2 | (Math.round(alpha * 0.55f) << 24)}, new float[]{0.0f, 0.28f, 1.0f}, Shader.TileMode.CLAMP));
        this.stroke.setColor(-16777216);
    }

    private void ensureShaders(int i, int i2) {
        if (i == this.shaderW && i2 == this.shaderH && this.spotShader != null) {
            return;
        }
        this.shaderW = i;
        this.shaderH = i2;
        float max = Math.max(i, i2);
        this.spotShader = new RadialGradient(0.0f, 0.0f, Math.max(1.0f, 0.55f * max), new int[]{536870911, 184549375, 16777215}, new float[]{0.0f, 0.45f, 1.0f}, Shader.TileMode.CLAMP);
        this.glintShader = new RadialGradient(0.0f, 0.0f, Math.max(1.0f, 0.42f * max), new int[]{-1711276033, 16777215}, (float[]) null, Shader.TileMode.CLAMP);
        this.spot.setShader(this.spotShader);
        this.glint.setShader(this.glintShader);
    }

    private static Bitmap makeNoise() {
        int[] iArr = new int[9216];
        Random random = new Random(7L);
        for (int i = 0; i < iArr.length; i++) {
            iArr[i] = (random.nextInt(256) > 128 ? 16777215 : 0) | ((random.nextInt(16) + 6) << 24);
        }
        return Bitmap.createBitmap(iArr, 96, 96, Bitmap.Config.ARGB_8888);
    }

    static synchronized Bitmap noiseTile() {
        Bitmap bitmap;
        synchronized (GlassDrawable.class) {
            if (noise == null) {
                noise = makeNoise();
            }
            bitmap = noise;
        }
        return bitmap;
    }

    @Override // android.graphics.drawable.Drawable
    public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        float f = this.strokeW / 2.0f;
        this.r.set(bounds.left + f, bounds.top + f, bounds.right - f, bounds.bottom - f);
        float min = Math.min(this.radius, Math.min(this.r.width(), this.r.height()) / 2.0f);
        if (this.squareBottom) {
            this.r.bottom += this.strokeW + min;
        }
        ensureEdge(bounds.height());
        canvas.drawRoundRect(this.r, min, min, this.fill);
        if (this.frost) {
            if (this.hazeH != bounds.height()) {
                this.hazeH = bounds.height();
                this.haze.setShader(new LinearGradient(0.0f, 0.0f, 0.0f, bounds.height(), new int[]{1023410175, 385875967, 150994943}, new float[]{0.0f, 0.5f, 1.0f}, Shader.TileMode.CLAMP));
            }
            canvas.save();
            canvas.translate(bounds.left, bounds.top);
            this.r.offset(-bounds.left, -bounds.top);
            canvas.drawRoundRect(this.r, min, min, this.haze);
            this.r.offset(bounds.left, bounds.top);
            canvas.restore();
            canvas.drawRoundRect(this.r, min, min, this.grain);
        }
        canvas.save();
        canvas.translate(bounds.left, bounds.top);
        this.r.offset(-bounds.left, -bounds.top);
        canvas.drawRoundRect(this.r, min, min, this.stroke);
        this.r.offset(bounds.left, bounds.top);
        canvas.restore();
        if (LauncherApp.I.prefs.tilt()) {
            ensureShaders(bounds.width(), bounds.height());
            this.m.setTranslate(bounds.left + (bounds.width() * (0.5f - (0.42f * Tilt.I.x))), bounds.top + (bounds.height() * (0.18f - (0.3f * Tilt.I.y))));
            this.spotShader.setLocalMatrix(this.m);
            this.glintShader.setLocalMatrix(this.m);
            canvas.drawRoundRect(this.r, min, min, this.spot);
            canvas.drawRoundRect(this.r, min, min, this.glint);
        }
    }

    GlassDrawable frosted() {
        this.frost = true;
        if (noise == null) {
            noise = makeNoise();
        }
        this.grain.setShader(new BitmapShader(noise, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        return this;
    }

    @Override // android.graphics.drawable.Drawable
    public int getOpacity() {
        return -3;
    }

    @Override // android.graphics.drawable.Drawable
    public void getOutline(Outline outline) {
        Rect bounds = getBounds();
        float min = Math.min(this.radius, Math.min(bounds.width(), bounds.height()) / 2.0f);
        if (this.squareBottom) {
            outline.setRoundRect(bounds.left, bounds.top, bounds.right, Math.round(min) + bounds.bottom, min);
        } else {
            outline.setRoundRect(bounds, min);
        }
        outline.setAlpha(Math.max(0.2f, Color.alpha(this.fill.getColor()) / 255.0f));
    }

    @Override // android.graphics.drawable.Drawable
    public void setAlpha(int i) {
    }

    @Override // android.graphics.drawable.Drawable
    public void setColorFilter(ColorFilter colorFilter) {
        this.fill.setColorFilter(colorFilter);
    }

    GlassDrawable squareBottom() {
        this.squareBottom = true;
        return this;
    }
}
