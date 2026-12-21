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
 * Duskfall glide motion (section 05): one curve, cubic-bezier(.45,.05,.25,1); new content enters
 * from 24dp below over 0.9s, each group 65ms after the one before, up to 325ms; travel (a marker
 * moving to a new choice) takes 0.48s; a pressed control grows to 104.5% over 0.16s and eases
 * back. No bounce, flashes, ripples or perpetual motion: the Moonglass shimmer, spark and glare
 * are gone (their names stay so callers compile, and they draw nothing that moves). Entrances
 * never block input. When the phone asks for less motion (animations off), everything appears in
 * its final state at once.
 */
final class Moon {
    private Moon() {}

    /** The Float curve: cubic-bezier(.45,.05,.25,1), no overshoot. */
    static final Interpolator FLOAT = new PathInterpolator(.45f, .05f, .25f, 1f);
    static final long PRESS_MS = 160, SLIDE_MS = 480, RISE_MS = 900, STAGGER_MS = 65, STAGGER_MAX_MS = 325;
    static final float RISE_DP = 24f, PRESS_SCALE = 1.045f;

    /** False when the phone asks for less motion (Remove animations, or animator scale 0). */
    static boolean motion() {
        return ValueAnimator.areAnimatorsEnabled();
    }

    /**
     * The time of the frame being drawn (the display's vsync), not the moment draw() happens to run.
     * Moving effects place themselves by this clock, so they advance by exactly one frame's worth
     * each frame instead of by however late the main thread was.
     */
    static long frameMs() {
        return android.view.animation.AnimationUtils.currentAnimationTimeMillis();
    }

    /**
     * Asks for the next frame of a moving drawable, about {@code fps} times a second, lined up with
     * the display. Waking a little before the wanted frame (and not a fixed 16 or 33 ms after
     * draw() ran) means the redraw always lands on the same vsync, so motion doesn't stutter when
     * the main thread is a few milliseconds late, and a 90 or 120 Hz screen isn't asked for more
     * frames than the effect needs.
     */
    static void nextFrame(Drawable d, Runnable r, long frame, int fps) {
        long gap = fps >= 60 ? 10 : 27; // 60/s: the next vsync at 60 Hz, the 2nd at 120 Hz; 30/s: two at 60, four at 120
        d.unscheduleSelf(r);
        d.scheduleSelf(r, Math.max(SystemClock.uptimeMillis(), frame + gap));
    }

    // ------------------------------------------------------------------ glare clock

    /** When the screen on view last arrived (a pane opened, or the feed came into view); 0 = never. */
    private static long arrivedAt;
    private static final java.util.Set<Glare> glares =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<Glare, Boolean>());

    /**
     * A screen has just arrived: the glare passes once across its glass cards (1.2s to 4.8s from now),
     * then they hold still. Cards that appear later (rebuilt or scrolled into view) don't glare.
     */
    static void arrived() {
        // Duskfall: no glare passes over a new screen; kept so callers compile
    }

    /** A value animator on the Float curve. */
    static ValueAnimator glide(float from, float to, long ms) {
        ValueAnimator va = ValueAnimator.ofFloat(from, to);
        va.setDuration(ms);
        va.setInterpolator(FLOAT);
        return va;
    }

    // ------------------------------------------------------------------ rise

    /** New content enters: each child of {@code g} rises 24dp and fades in over 0.9s, 65ms after the one before (at most 325ms). */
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
            // withLayer: each block is drawn once into a layer and then only moved and faded, so a
            // glass card full of text doesn't have to be redrawn off screen on every frame of its rise
            v.animate().alpha(1f).translationY(0f).setStartDelay(Math.min(n * STAGGER_MS, STAGGER_MAX_MS)).setDuration(RISE_MS)
                    .setInterpolator(FLOAT).withLayer().start();
            n++;
        }
    }

    // ------------------------------------------------------------------ press

    /** The Duskfall press: the view grows to 104.5% over 0.16s and eases back when released. Does not consume the touch. */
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
        if (!motion()) return; // reduced motion: no scale
        float s = down ? PRESS_SCALE : 1f;
        view.animate().scaleX(s).scaleY(s).setStartDelay(0).setDuration(down ? PRESS_MS : 240).setInterpolator(FLOAT).start();
    }

    // ------------------------------------------------------------------ spark

    private static final boolean SPARK_OFF = true;

    /**
     * Spark: the moment a choice is made, a ring of accent 2 grows from the control's edge out to
     * 14dp and fades over 0.7s. Drawn on the window's overlay, so the control's parent never clips it.
     */
    static void spark(View v, float radiusPx) {
        if (SPARK_OFF) return; // Duskfall: no flashes; a choice is confirmed by its check and a light haptic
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

    // ------------------------------------------------------------------ primary fill

    /**
     * The primary action's fill: the Duskfall gradient, held still, with its soft accent shadow
     * (periwinkle at 35%, about 18dp blur, 5dp down), the one glow the standard allows. The name
     * is Moonglass's; the moving shimmer band is gone (no perpetual motion).
     */
    static final class Shimmer extends Drawable {
        private final float radius;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), shade = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private int lw = -1, lh = -1;
        private boolean unclipped;

        Shimmer(float radiusPx) {
            radius = radiusPx;
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            int w = b.width(), h = b.height();
            if (w <= 0 || h <= 0) return;
            if (!unclipped && getCallback() instanceof View) {
                unclipped = true;
                android.view.ViewParent vp = ((View) getCallback()).getParent();
                if (vp instanceof ViewGroup) ((ViewGroup) vp).setClipChildren(false);
            }
            if (w != lw || h != lh) {
                lw = w;
                lh = h;
                fill.setShader(Aurora.thick(b.left, b.right));
                float d = h / 54f; // px per dp, taking the 54dp button as the measure
                shade.setColor(0x01000000);
                shade.setShadowLayer(Math.max(1f, 9f * d), 0, 5f * d, Util.withAlpha(Aurora.A2, 0x59));
            }
            r.set(b);
            float rad = Math.min(radius, h / 2f);
            c.drawRoundRect(r, rad, rad, shade);
            c.drawRoundRect(r, rad, rad, fill);
        }

        @Override public void setAlpha(int a) { fill.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter cf) { fill.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    // ------------------------------------------------------------------ glare

    /**
     * Glare: a reflection (a 15% white band at 115 degrees) glides once across the glass cards of a
     * screen as it arrives, left to right, from 1.2s to 4.8s after it opened ({@link #arrived}).
     * Every card shares that one clock, so they pass together; afterwards they hold still and
     * nothing redraws. (Until 5.1.1 it came back every 8 seconds, redrawing every card on the
     * screen at full frame rate for 3.6s of every 8.)
     */
    private static final boolean GLARE_OFF = true; // Duskfall: no moving highlights

    static final class Glare extends Drawable implements Runnable {
        private static final long FROM = 1200, TO = 4800;
        private final float radius;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Matrix m = new Matrix();
        private Shader shader;
        private int lw = -1;

        Glare(float radiusPx) {
            radius = radiusPx;
            glares.add(this);
        }

        @Override
        public void draw(Canvas c) {
            if (GLARE_OFF || !motion() || arrivedAt == 0) return;
            Rect b = getBounds();
            int w = b.width(), h = b.height();
            if (w <= 0 || h <= 0) return;
            long frame = frameMs();
            long in = frame - arrivedAt;
            if (in > TO) return; // the pass is over: hold still
            if (in < FROM) {
                // the screen is still arriving: wake for the pass
                unscheduleSelf(this);
                scheduleSelf(this, arrivedAt + FROM);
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
            if (in < TO) nextFrame(this, this, frame, 60);
            else unscheduleSelf(this);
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
