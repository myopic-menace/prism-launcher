package app.personal.launcher;

import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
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

/* loaded from: classes.dex */
final class DockGlass {

    private static final class Look extends Drawable {
        private final float dp;
        private final float f;
        private final int look;
        private final float rad;
        private final Paint fill = new Paint(1);
        private final Paint rim = new Paint(1);
        private final Paint glow = new Paint(1);
        private final RectF r = new RectF();
        private int forW = -1;
        private int forH = -1;

        Look(Context context, int i, float f) {
            this.look = i;
            this.f = f;
            this.dp = Util.dpf(context, 1.0f);
            this.rad = i == 7 ? this.dp * 12.0f : this.dp * 32.0f;
            this.rim.setStyle(Paint.Style.STROKE);
            this.glow.setStyle(Paint.Style.STROKE);
        }

        private void shaders(int i, int i2) {
            if (i == this.forW && i2 == this.forH) {
            }
            this.forW = i;
            this.forH = i2;
            int start = Tint.start();
            int end = Tint.end();
            this.fill.setShader(null);
            this.rim.setShader(null);
            this.glow.setShader(null);
            this.glow.setMaskFilter(null);
            switch (this.look) {
                case 3:
                    this.fill.setColor(DockGlass.a(939919890, this.f));
                    this.rim.setStrokeWidth(this.dp * 1.6f);
                    this.rim.setColor(-16777216);
                    this.rim.setShader(new LinearGradient(0.0f, 0.0f, i, 0.0f, DockGlass.a((-16777216) | start, this.f * 0.6f), DockGlass.a((-16777216) | end, this.f * 0.6f), Shader.TileMode.CLAMP));
                    this.glow.setStrokeWidth(this.dp * 6.0f);
                    this.glow.setColor(-16777216);
                    this.glow.setShader(new LinearGradient(0.0f, 0.0f, i, 0.0f, DockGlass.a((-16777216) | start, this.f * 0.28f), DockGlass.a((-16777216) | end, this.f * 0.28f), Shader.TileMode.CLAMP));
                    this.glow.setMaskFilter(new BlurMaskFilter(this.dp * 6.0f, BlurMaskFilter.Blur.NORMAL));
                    break;
                case 4:
                case 10:
                    int[] iArr = {-45190, -10934, -9699430, -11869185, -9798657, -1741825, -45190};
                    int[] iArr2 = new int[iArr.length];
                    for (int i3 = 0; i3 < iArr.length; i3++) {
                        iArr2[i3] = DockGlass.a(iArr[i3], (this.look == 4 ? 0.16f : 0.06f) * this.f);
                    }
                    this.fill.setColor(-16777216);
                    this.fill.setShader(new LinearGradient(0.0f, 0.0f, i, i2 * 0.6f, iArr2, (float[]) null, Shader.TileMode.CLAMP));
                    int[] iArr3 = new int[iArr.length];
                    for (int i4 = 0; i4 < iArr.length; i4++) {
                        iArr3[i4] = DockGlass.a(iArr[i4], this.f * 0.55f);
                    }
                    this.rim.setStrokeWidth((this.look == 10 ? 1.6f : 1.1f) * this.dp);
                    this.rim.setColor(-16777216);
                    this.rim.setShader(new LinearGradient(0.0f, 0.0f, i, i2, iArr3, (float[]) null, Shader.TileMode.CLAMP));
                    break;
                case 5:
                    this.fill.setColor(-16777216);
                    this.fill.setShader(new LinearGradient(0.0f, 0.0f, 0.0f, i2, new int[]{DockGlass.a(1291845631, this.f), DockGlass.a(352321535, this.f), DockGlass.a(784913126, this.f), DockGlass.a(251658239, this.f)}, new float[]{0.0f, 0.45f, 0.55f, 1.0f}, Shader.TileMode.CLAMP));
                    this.rim.setStrokeWidth(this.dp * 1.1f);
                    this.rim.setColor(-16777216);
                    this.rim.setShader(new LinearGradient(0.0f, 0.0f, 0.0f, i2, DockGlass.a(-788529153, this.f), DockGlass.a(822083583, this.f), Shader.TileMode.CLAMP));
                    break;
                case 6:
                    this.fill.setColor(-16777216);
                    this.fill.setShader(new LinearGradient(0.0f, 0.0f, i, 0.0f, DockGlass.a((-16777216) | start, this.f * 0.2f), DockGlass.a((-16777216) | end, this.f * 0.2f), Shader.TileMode.CLAMP));
                    this.rim.setStrokeWidth(this.dp * 0.8f);
                    this.rim.setColor(DockGlass.a(1090519039, this.f));
                    break;
                case 7:
                    this.fill.setColor(DockGlass.a(436340236, this.f));
                    this.rim.setStrokeWidth(this.dp * 0.9f);
                    this.rim.setColor(DockGlass.a((-16777216) | start, this.f * 0.45f));
                    this.glow.setStrokeWidth(this.dp * 2.2f);
                    this.glow.setStrokeCap(Paint.Cap.SQUARE);
                    this.glow.setColor(DockGlass.a((-16777216) | start, this.f * 0.95f));
                    break;
                case 8:
                case 9:
                default:
                    int mix = Util.mix(-1, start, 0.35f);
                    RadialGradient radialGradient = new RadialGradient(0.0f, 0.0f, 1.0f, new int[]{DockGlass.a(Util.withAlpha(mix, 64), this.f), DockGlass.a(Util.withAlpha(mix, 20), this.f), 0}, new float[]{0.0f, 0.55f, 1.0f}, Shader.TileMode.CLAMP);
                    Matrix matrix = new Matrix();
                    matrix.setScale(i * 0.55f, i2 * 0.42f);
                    matrix.postTranslate(i / 2.0f, i2 * 0.62f);
                    radialGradient.setLocalMatrix(matrix);
                    this.fill.setColor(-16777216);
                    this.fill.setShader(radialGradient);
                    this.rim.setStrokeWidth(this.dp);
                    this.rim.setColor(-16777216);
                    this.rim.setShader(new LinearGradient(0.0f, 0.0f, i, 0.0f, new int[]{0, DockGlass.a(-1929379841, this.f), DockGlass.a(Util.withAlpha(mix, 176), this.f), DockGlass.a(-1929379841, this.f), 0}, (float[]) null, Shader.TileMode.CLAMP));
                    break;
            }
        }

        @Override // android.graphics.drawable.Drawable
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.width() <= 0 || bounds.height() <= 0) {
                return;
            }
            canvas.save();
            canvas.translate(bounds.left, bounds.top);
            int width = bounds.width();
            int height = bounds.height();
            shaders(width, height);
            if (this.look == 9 || this.look == 11) {
                canvas.drawRect(0.0f, 0.0f, width, height, this.fill);
                float f = height * 0.86f;
                canvas.drawLine(0.06f * width, f, 0.94f * width, f, this.rim);
                canvas.restore();
                return;
            }
            float strokeWidth = this.rim.getStrokeWidth() / 2.0f;
            this.r.set(strokeWidth, strokeWidth, width - strokeWidth, height - strokeWidth);
            float min = Math.min(this.rad, Math.min(this.r.width(), this.r.height()) / 2.0f);
            canvas.drawRoundRect(this.r, min, min, this.fill);
            if (this.look == 3) {
                canvas.drawRoundRect(this.r, min, min, this.glow);
            }
            canvas.drawRoundRect(this.r, min, min, this.rim);
            if (this.look == 7) {
                float f2 = this.dp * 14.0f;
                float f3 = 1.5f * this.dp;
                float f4 = width - f3;
                float f5 = height - f3;
                canvas.drawLine(f3, f3 + f2, f3, f3, this.glow);
                canvas.drawLine(f3, f3, f3 + f2, f3, this.glow);
                canvas.drawLine(f4 - f2, f3, f4, f3, this.glow);
                canvas.drawLine(f4, f3, f4, f3 + f2, this.glow);
                canvas.drawLine(f3, f5 - f2, f3, f5, this.glow);
                canvas.drawLine(f3, f5, f3 + f2, f5, this.glow);
                canvas.drawLine(f4 - f2, f5, f4, f5, this.glow);
                canvas.drawLine(f4, f5, f4, f5 - f2, this.glow);
            }
            canvas.restore();
        }

        @Override // android.graphics.drawable.Drawable
        public int getOpacity() {
            return -3;
        }

        @Override // android.graphics.drawable.Drawable
        public void getOutline(Outline outline) {
            outline.setEmpty();
        }

        @Override // android.graphics.drawable.Drawable
        public void setAlpha(int i) {
        }

        @Override // android.graphics.drawable.Drawable
        public void setColorFilter(ColorFilter colorFilter) {
        }
    }

    private DockGlass() {
    }

    static int a(int i, float f) {
        return Util.withAlpha(i, Math.min(255, Math.round((i >>> 24) * f)));
    }

    static Drawable make(Context context) {
        Prefs prefs = LauncherApp.I.prefs;
        int dockStyle = prefs.dockStyle();
        if (dockStyle == 2) {
            return null;
        }
        float clamp = Util.clamp(prefs.dockStrength() / 60.0f, 0.0f, 1.67f);
        float dpf = Util.dpf(context, 0.8f);
        float dpf2 = Util.dpf(context, 32.0f);
        int glassLook = (dockStyle == 1 || !IconStore.layered()) ? 0 : prefs.glassLook();
        switch (glassLook) {
            case 1:
                return new GlassDrawable(a(385875967, clamp), a(1560281087, clamp), dpf, dpf2);
            case 2:
                return new GlassDrawable(a(982293172, clamp), a(1224736767, clamp), dpf, dpf2).frosted();
            case 3:
            case 4:
            case 5:
            case 6:
            case 7:
            case 9:
            case 10:
            case 11:
                return new Look(context, glassLook, clamp);
            case 8:
                return new GlassDrawable(a(1476790802, clamp), a(654311423, clamp), dpf, dpf2);
            default:
                return new GlassDrawable(a(1074796066, clamp), a(956301311, clamp), dpf, dpf2);
        }
    }
}
