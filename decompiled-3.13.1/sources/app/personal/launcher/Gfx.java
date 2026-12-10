package app.personal.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.View;

/* loaded from: classes.dex */
public final class Gfx {
    static volatile boolean driftPaused;

    public static final class Orbs extends Drawable implements Runnable {
        private final int base;
        private final int c1;
        private final int c2;
        private final float density;
        private boolean drift;
        private Shader g1;
        private Shader g2;
        private final Paint p = new Paint(1);
        private final Matrix m1 = new Matrix();
        private final Matrix m2 = new Matrix();
        private int a1 = 64;
        private int a2 = 54;

        public Orbs(Context context, int i, int i2, int i3) {
            this.base = i;
            this.c1 = i2;
            this.c2 = i3;
            this.density = context.getResources().getDisplayMetrics().density;
        }

        @Override // android.graphics.drawable.Drawable
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (this.g1 == null) {
                onBoundsChange(bounds);
            }
            double uptimeMillis = this.drift ? SystemClock.uptimeMillis() / 1000.0d : 0.0d;
            float width = bounds.width();
            float height = bounds.height();
            float sin = ((float) Math.sin(0.24d * uptimeMillis)) * width * 0.1f;
            float cos = ((float) Math.cos(uptimeMillis * 0.17d)) * height * 0.05f;
            float cos2 = width * ((float) Math.cos(0.17d * uptimeMillis)) * 0.12f;
            float sin2 = ((float) Math.sin(uptimeMillis * 0.21d)) * height * 0.06f;
            this.m1.setTranslate((bounds.right - (this.density * 20.0f)) + sin, bounds.top + (60.0f * this.density) + cos);
            this.m2.setTranslate(cos2 + bounds.left + (this.density * 20.0f), sin2 + (bounds.bottom - (180.0f * this.density)));
            this.g1.setLocalMatrix(this.m1);
            this.g2.setLocalMatrix(this.m2);
            this.p.setShader(null);
            this.p.setColor(this.base);
            canvas.drawRect(bounds, this.p);
            this.p.setColor(-16777216);
            this.p.setShader(this.g1);
            canvas.drawRect(bounds, this.p);
            this.p.setShader(this.g2);
            canvas.drawRect(bounds, this.p);
            if (this.drift && !Gfx.driftPaused && LauncherApp.I.prefs.auroraMotion()) {
                unscheduleSelf(this);
                scheduleSelf(this, SystemClock.uptimeMillis() + 40);
            }
        }

        public Orbs drift() {
            this.drift = true;
            return this;
        }

        @Override // android.graphics.drawable.Drawable
        public int getOpacity() {
            return -3;
        }

        @Override // android.graphics.drawable.Drawable
        protected void onBoundsChange(Rect rect) {
            float f = 280.0f * this.density;
            float f2 = 240.0f * this.density;
            this.g1 = new RadialGradient(0.0f, 0.0f, f, new int[]{Util.withAlpha(this.c1, this.a1), Util.withAlpha(this.c1, this.a1 / 3), Util.withAlpha(this.c1, 0)}, new float[]{0.0f, 0.55f, 1.0f}, Shader.TileMode.CLAMP);
            this.g2 = new RadialGradient(0.0f, 0.0f, f2, new int[]{Util.withAlpha(this.c2, this.a2), Util.withAlpha(this.c2, this.a2 / 3), Util.withAlpha(this.c2, 0)}, new float[]{0.0f, 0.55f, 1.0f}, Shader.TileMode.CLAMP);
        }

        @Override // java.lang.Runnable
        public void run() {
            invalidateSelf();
        }

        @Override // android.graphics.drawable.Drawable
        public void setAlpha(int i) {
        }

        @Override // android.graphics.drawable.Drawable
        public void setColorFilter(ColorFilter colorFilter) {
        }

        public Orbs strength(int i, int i2) {
            this.a1 = i;
            this.a2 = i2;
            this.g1 = null;
            return this;
        }
    }

    private Gfx() {
    }

    public static Drawable accentFill(Context context, Pal pal, float f) {
        if (!gradientOn()) {
            return round(pal.accent, f);
        }
        GradientDrawable gradientDrawable = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{gradA(pal), gradB(pal)});
        gradientDrawable.setCornerRadius(f);
        return gradientDrawable;
    }

    public static Drawable accentPill(Context context, Pal pal) {
        return accentFill(context, pal, Util.dpf(context, 100.0f));
    }

    public static Shader accentShader(Pal pal, float f, float f2) {
        if (gradientOn()) {
            return new LinearGradient(f, 0.0f, Math.max(1.0f + f, f2), 0.0f, gradA(pal), gradB(pal), Shader.TileMode.CLAMP);
        }
        return null;
    }

    public static Drawable glassCard(Context context, Pal pal, float f) {
        return new GlassDrawable(pal.card, pal.cardStroke, Util.dpf(context, 1.0f) * 0.8f, Util.dpf(context, f));
    }

    public static int gradA(Pal pal) {
        return pal.night ? Tint.start() : Tint.startDeep();
    }

    public static int gradB(Pal pal) {
        return pal.night ? Tint.end() : Tint.endDeep();
    }

    public static boolean gradientOn() {
        Prefs prefs = LauncherApp.I.prefs;
        return prefs.glassTint() && prefs.glassGradient();
    }

    public static int homeGradA(Pal pal) {
        return Tint.start();
    }

    public static int homeGradB(Pal pal) {
        return Tint.end();
    }

    public static GradientDrawable pill(Context context, int i) {
        return round(i, Util.dpf(context, 100.0f));
    }

    static void resume(View view) {
        if (view == null || view.getBackground() == null) {
            return;
        }
        view.getBackground().invalidateSelf();
    }

    public static GradientDrawable round(int i, float f) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(i);
        gradientDrawable.setCornerRadius(f);
        return gradientDrawable;
    }

    public static Path squircle(float f, float f2, float f3, float f4) {
        return squircle(f, f2, f3, f4, 5.0f);
    }

    public static Path squircle(float f, float f2, float f3, float f4, float f5) {
        Path path = new Path();
        float f6 = (f + f3) / 2.0f;
        float f7 = (f2 + f4) / 2.0f;
        float f8 = (f3 - f) / 2.0f;
        float f9 = (f4 - f2) / 2.0f;
        float f10 = 2.0f / f5;
        for (int i = 0; i <= 96; i++) {
            double d = (6.283185307179586d * i) / 96;
            double cos = Math.cos(d);
            double sin = Math.sin(d);
            float pow = (float) ((Math.pow(Math.abs(cos), f10) * f8 * Math.signum(cos)) + f6);
            float pow2 = (float) ((Math.pow(Math.abs(sin), f10) * f9 * Math.signum(sin)) + f7);
            if (i == 0) {
                path.moveTo(pow, pow2);
            } else {
                path.lineTo(pow, pow2);
            }
        }
        path.close();
        return path;
    }

    public static GradientDrawable stroked(int i, int i2, float f, float f2) {
        GradientDrawable round = round(i, f2);
        round.setStroke(Math.max(1, Math.round(f)), i2);
        return round;
    }
}
