package app.personal.launcher;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/**
 * Moonglass motion and effects. Motion floats: slow and weightless, never bouncy; new content
 * rises 34dp over 1.1s, one block after another; highlights slide in 0.7s with no overshoot; a
 * pressed control dips to 96% and eases back in 0.3s, with no ripple. The three effects, always
 * together: shimmer (a light sweep across palette fills every 3.2s), spark (a ring of light when
 * a choice is made) and glare (a reflection gliding across glass cards every 8s). When the phone
 * asks for less motion (animations off), everything appears in place and the effects stop.
 */
final class Moon {
    private Moon() {}

    /** The Float curve: cubic-bezier(.45,.05,.25,1), no overshoot. */
    static final Interpolator FLOAT = new PathInterpolator(.45f, .05f, .25f, 1f);
    static final long PRESS_MS = 300, SLIDE_MS = 700, RISE_MS = 1100, STAGGER_MS = 60;
    static final float RISE_DP = 34f;

    /** False when the phone asks for less motion (Remove animations, or animator scale 0). */
    static boolean motion() {
        return ValueAnimator.areAnimatorsEnabled();
    }

    /** A value animator on the Float curve. */
    static ValueAnimator glide(float from, float to, long ms) {
        ValueAnimator va = ValueAnimator.ofFloat(from, to);
        va.setDuration(ms);
        va.setInterpolator(FLOAT);
        return va;
    }

    // ------------------------------------------------------------------ rise

    /** New content rises in: each child of {@code g} floats up 34dp and fades in, 0.06s after the one before. */
    static void rise(ViewGroup g) {
        if (g == null || !motion()) return;
        float dy = Util.dpf(g.getContext(), RISE_DP);
        int n = 0;
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v.getVisibility() != View.VISIBLE) continue;
            v.animate().cancel();
            v.setAlpha(0f);
            v.setTranslationY(dy);
            v.animate().alpha(1f).translationY(0f).setStartDelay(Math.min(n, 6) * STAGGER_MS).setDuration(RISE_MS)
                    .setInterpolator(FLOAT).start();
            n++;
        }
    }

    // ------------------------------------------------------------------ press

    /** The Moonglass press: the view dips to 96% and eases back over 0.3s. Does not consume the touch. */
    static void press(final View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) dip(view, true);
                else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) dip(view, false);
                return false;
            }
        });
    }

    static void dip(View view, boolean down) {
        float s = down ? 0.96f : 1f;
        view.animate().scaleX(s).scaleY(s).setStartDelay(0).setDuration(PRESS_MS).setInterpolator(FLOAT).start();
    }

    // ------------------------------------------------------------------ spark

    /**
     * Spark: the moment a choice is made, a ring of accent 2 grows from the control's edge out to
     * 14dp and fades over 0.7s. Drawn on the window's overlay, so the control's parent never clips it.
     */
    static void spark(View v, float radiusPx) {
        if (v == null || !motion() || !v.isAttachedToWindow() || v.getWidth() == 0) return;
        View rootV = v.getRootView();
        if (!(rootV instanceof ViewGroup)) return;
        final ViewGroup root = (ViewGroup) rootV;
        int[] a = new int[2], b = new int[2];
        v.getLocationInWindow(a);
        root.getLocationInWindow(b);
        float k = v.getScaleX();
        int w = Math.round(v.getWidth() * k), h = Math.round(v.getHeight() * v.getScaleY());
        final Spark s = new Spark(Util.dpf(v.getContext(), 14f), radiusPx * k);
        int pad = Util.dp(v.getContext(), 16);
        int l = a[0] - b[0], t = a[1] - b[1];
        s.setBounds(l - pad, t - pad, l + w + pad, t + h + pad);
        s.inner.set(pad, pad, pad + w, pad + h);
        root.getOverlay().add(s);
        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(700);
        va.setInterpolator(new android.view.animation.DecelerateInterpolator(1.4f));
        va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator an) {
                s.t = (Float) an.getAnimatedValue();
                s.invalidateSelf();
            }
        });
        va.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator an) {
                root.getOverlay().remove(s);
            }
        });
        va.start();
    }

    private static final class Spark extends Drawable {
        final RectF inner = new RectF();
        private final RectF r = new RectF();
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float reach, radius;
        float t;

        Spark(float reach, float radius) {
            this.reach = reach;
            this.radius = radius;
            p.setStyle(Paint.Style.STROKE);
        }

        @Override
        public void draw(Canvas c) {
            float s = reach * t;
            if (s < 0.5f) return;
            Rect b = getBounds();
            r.set(inner);
            r.offset(b.left, b.top);
            r.inset(-s / 2f, -s / 2f);
            p.setStrokeWidth(s);
            p.setColor(Util.withAlpha(Aurora.A2, Math.round(0xBF * (1f - t))));
            float rr = Math.min(radius, inner.height() / 2f) + s / 2f;
            c.drawRoundRect(r, rr, rr, p);
        }

        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    // ------------------------------------------------------------------ shimmer

    /**
     * A palette fill (main button, chosen chip, progress) with the shimmer: a 55% white band at
     * 110 degrees sweeps across it every 3.2s. Only animates while it is drawn.
     */
    static final class Shimmer extends Drawable implements Runnable {
        private static final long PERIOD = 3200;
        private final float radius;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), band = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Matrix m = new Matrix();
        private int lw = -1, lh = -1, lp = -1;
        private Shader bandShader;

        Shimmer(float radiusPx) {
            radius = radiusPx;
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            int w = b.width(), h = b.height();
            if (w <= 0 || h <= 0) return;
            if (w != lw || h != lh || lp != Aurora.palette()) {
                lw = w;
                lh = h;
                lp = Aurora.palette();
                fill.setShader(new LinearGradient(b.left, 0, b.right, 0, Aurora.colors(), new float[]{0f, 0.5f, 1f},
                        Shader.TileMode.CLAMP));
                // the band: 15% of a 250%-wide image either side of its centre, tilted 110 degrees
                float hw = w * 0.375f;
                float dx = 0.94f * hw, dy = 0.342f * hw;
                bandShader = new LinearGradient(-dx, -dy, dx, dy, new int[]{0x00FFFFFF, 0x8CFFFFFF, 0x00FFFFFF},
                        new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
                band.setShader(bandShader);
            }
            r.set(b);
            float rad = Math.min(radius, h / 2f);
            c.drawRoundRect(r, rad, rad, fill);
            if (!motion()) return;
            float f = (SystemClock.uptimeMillis() % PERIOD) / (float) PERIOD;
            // the band's centre travels from a width left of the fill to 2.15 widths across
            float cx = b.left + w * (-1f + 3.15f * f);
            m.setTranslate(cx, b.top + h / 2f);
            bandShader.setLocalMatrix(m);
            c.drawRoundRect(r, rad, rad, band);
            unscheduleSelf(this);
            scheduleSelf(this, SystemClock.uptimeMillis() + 16);
        }

        @Override
        public void run() {
            invalidateSelf();
        }

        @Override
        public boolean setVisible(boolean visible, boolean restart) {
            if (!visible) unscheduleSelf(this);
            return super.setVisible(visible, restart);
        }

        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    // ------------------------------------------------------------------ glare

    /**
     * Glare: every 8 seconds a reflection (a 15% white band at 115 degrees) glides across a glass
     * card, left to right, from 1.2s to 4.8s into the cycle. Every card shares one clock, so they
     * pass together; between passes nothing redraws.
     */
    static final class Glare extends Drawable implements Runnable {
        private static final long PERIOD = 8000, FROM = 1200, TO = 4800;
        private final float radius;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Matrix m = new Matrix();
        private Shader shader;
        private int lw = -1;

        Glare(float radiusPx) {
            radius = radiusPx;
        }

        @Override
        public void draw(Canvas c) {
            if (!motion()) return;
            Rect b = getBounds();
            int w = b.width(), h = b.height();
            if (w <= 0 || h <= 0) return;
            long now = SystemClock.uptimeMillis();
            long in = now % PERIOD;
            if (in < FROM || in > TO) {
                // resting: wake for the next pass
                long wait = in < FROM ? FROM - in : PERIOD - in + FROM;
                unscheduleSelf(this);
                scheduleSelf(this, now + wait);
                return;
            }
            if (w != lw) {
                lw = w;
                float hw = w * 0.24f;
                float dx = 0.906f * hw, dy = 0.423f * hw;
                shader = new LinearGradient(-dx, -dy, dx, dy, new int[]{0x00FFFFFF, 0x26FFFFFF, 0x00FFFFFF},
                        new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
                p.setShader(shader);
            }
            float f = FLOAT.getInterpolation((in - FROM) / (float) (TO - FROM));
            float cx = b.left + w * (-0.5f + 2f * f);
            m.setTranslate(cx, b.top + h / 2f);
            shader.setLocalMatrix(m);
            r.set(b);
            float rad = Math.min(radius, Math.min(w, h) / 2f);
            c.drawRoundRect(r, rad, rad, p);
            unscheduleSelf(this);
            scheduleSelf(this, now + 16);
        }

        @Override
        public void run() {
            invalidateSelf();
        }

        @Override
        public boolean setVisible(boolean visible, boolean restart) {
            if (!visible) unscheduleSelf(this);
            return super.setVisible(visible, restart);
        }

        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
