package app.personal.launcher;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/**
 * Duskfall glide motion (section 05): one curve, cubic-bezier(.45,.05,.25,1); new content enters
 * from 24dp below over 0.9s, each group 65ms after the one before, up to 325ms; travel (a marker
 * moving to a new choice) takes 0.48s; a pressed control grows to 104.5% over 0.16s and eases
 * back. No bounce, flashes, ripples or perpetual motion. Entrances never block input. When the phone asks for less motion (animations off), everything appears in
 * its final state at once.
 */
final class Moon {
    private Moon() {}

    /** The Float curve: cubic-bezier(.45,.05,.25,1), no overshoot. */
    static final Interpolator FLOAT = new PathInterpolator(.45f, .05f, .25f, 1f);
    static final long PRESS_MS = 160, SLIDE_MS = 480, TAB_MS = 320, RISE_MS = 900, STAGGER_MS = 65, STAGGER_MAX_MS = 325;
    static final float RISE_DP = 24f, PRESS_SCALE = 1.045f;

    /** False when the phone asks for less motion (Remove animations, or animator scale 0). */
    static boolean motion() {
        return ValueAnimator.areAnimatorsEnabled();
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

    // ------------------------------------------------------------------ primary fill

    /**
     * The primary action's fill: the Duskfall gradient, held still, with its soft accent shadow
     * (periwinkle at 35%, about 18dp blur, 5dp down), the one glow the standard allows.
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
            if (!unclipped && getCallback() instanceof View && ((View) getCallback()).getWidth() > 0) {
                unclipped = true;
                Raised.unclip((View) getCallback(), Util.dpf(((View) getCallback()).getContext(), 24));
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

}
