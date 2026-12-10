package app.personal.launcher;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

/* loaded from: classes.dex */
final class ChargeGlow extends View {
    private ValueAnimator anim;
    private View dock;
    private RadialGradient glow;
    private final Matrix m;
    private final Paint paint;
    private float t;

    ChargeGlow(Context context, View view) {
        super(context);
        this.paint = new Paint(1);
        this.m = new Matrix();
        this.t = -1.0f;
        this.dock = view;
        setClickable(false);
        setFocusable(false);
        setWillNotDraw(false);
    }

    @Override // android.view.View
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (this.anim != null) {
            this.anim.cancel();
        }
    }

    @Override // android.view.View
    protected void onDraw(Canvas canvas) {
        if (this.t < 0.0f || this.glow == null) {
            return;
        }
        float width = getWidth();
        float height = getHeight();
        float top = (((((this.dock == null || this.dock.getHeight() <= 0) ? 0.86f * height : this.dock.getTop() + this.dock.getTranslationY()) - (0.02f * height)) - ((height * 0.12f) + height)) * (1.0f - ((1.0f - this.t) * (1.0f - this.t)))) + (height * 0.12f) + height;
        float sin = (float) Math.sin(3.141592653589793d * Math.min(1.0f, this.t * 1.1f));
        float f = 0.16f * height;
        this.m.setScale(0.75f * width, f);
        this.m.postTranslate(width / 2.0f, top);
        this.glow.setLocalMatrix(this.m);
        this.paint.setAlpha(Math.round(sin * 255.0f));
        canvas.drawRect(0.0f, Math.max(0.0f, top - f), width, Math.min(height, top + f), this.paint);
    }

    void play() {
        if (getWidth() == 0 || !ValueAnimator.areAnimatorsEnabled()) {
            return;
        }
        int start = Tint.start();
        int end = Tint.end();
        int mix = Util.mix(start, end, 0.5f);
        this.glow = new RadialGradient(0.0f, 0.0f, 1.0f, new int[]{Util.withAlpha(Util.mix(mix, -1, 0.25f), 144), Util.withAlpha(mix, 72), Util.withAlpha(end, 0)}, new float[]{0.0f, 0.45f, 1.0f}, Shader.TileMode.CLAMP);
        this.paint.setShader(this.glow);
        if (this.anim != null) {
            this.anim.cancel();
        }
        this.anim = ValueAnimator.ofFloat(0.0f, 1.0f);
        this.anim.setDuration(1700L);
        this.anim.setInterpolator(new LinearInterpolator());
        this.anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: app.personal.launcher.ChargeGlow.1
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public void onAnimationUpdate(ValueAnimator valueAnimator) {
                ChargeGlow.this.t = ((Float) valueAnimator.getAnimatedValue()).floatValue();
                ChargeGlow.this.invalidate();
            }
        });
        this.anim.addListener(new AnimatorListenerAdapter() { // from class: app.personal.launcher.ChargeGlow.2
            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationEnd(Animator animator) {
                ChargeGlow.this.t = -1.0f;
                ChargeGlow.this.invalidate();
            }
        });
        this.anim.start();
    }
}
