package app.personal.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/**
 * When the phone starts charging: one soft pulse of light in your colours rises from the bottom
 * edge up through the dock and fades. It draws only while it plays, and ignores touches.
 */
final class ChargeGlow extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix m = new Matrix();
    private RadialGradient glow;
    private float t = -1f;
    private ValueAnimator anim;
    /** Where the dock's top edge is, so the light settles there. */
    private View dock;

    ChargeGlow(Context c, View dock) {
        super(c);
        this.dock = dock;
        setClickable(false);
        setFocusable(false);
        setWillNotDraw(false);
    }

    void play() {
        if (getWidth() == 0 || !android.animation.ValueAnimator.areAnimatorsEnabled()) return;
        int a = Tint.start(), b = Tint.end();
        int mid = Util.mix(a, b, 0.5f);
        glow = new RadialGradient(0, 0, 1f, new int[]{Util.withAlpha(Util.mix(mid, 0xFFFFFFFF, 0.25f), 0x90),
                Util.withAlpha(mid, 0x48), Util.withAlpha(b, 0)}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
        paint.setShader(glow);
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(1700);
        anim.setInterpolator(new android.view.animation.LinearInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator va) {
                t = (Float) va.getAnimatedValue();
                invalidate();
            }
        });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator x) {
                t = -1f;
                invalidate();
            }
        });
        anim.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (anim != null) anim.cancel();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (t < 0f || glow == null) return;
        float w = getWidth(), h = getHeight();
        float dockTop = dock != null && dock.getHeight() > 0 ? dock.getTop() + dock.getTranslationY() : h * 0.86f;
        // rises from below the screen to just above the dock, easing out; brightest in the middle
        float rise = 1f - (1f - t) * (1f - t);
        float cy = (h + h * 0.12f) + (dockTop - h * 0.02f - (h + h * 0.12f)) * rise;
        float env = (float) Math.sin(Math.PI * Math.min(1f, t * 1.1f));
        float rx = w * 0.75f, ry = h * 0.16f;
        m.setScale(rx, ry);
        m.postTranslate(w / 2f, cy);
        glow.setLocalMatrix(m);
        paint.setAlpha(Math.round(255 * env));
        c.drawRect(0, Math.max(0, cy - ry), w, Math.min(h, cy + ry), paint);
    }
}
