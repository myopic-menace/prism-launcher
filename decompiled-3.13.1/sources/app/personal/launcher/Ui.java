package app.personal.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/* loaded from: classes.dex */
public final class Ui {

    public static final class FlowGrid extends ViewGroup {
        private int cellHeight;
        private int cols;

        public FlowGrid(Context context, int i, int i2) {
            super(context);
            this.cols = i;
            this.cellHeight = i2;
        }

        @Override // android.view.ViewGroup, android.view.View
        protected void onLayout(boolean z, int i, int i2, int i3, int i4) {
            int i5 = (i3 - i) / this.cols;
            for (int i6 = 0; i6 < getChildCount(); i6++) {
                int i7 = i6 / this.cols;
                int i8 = i6 % this.cols;
                getChildAt(i6).layout(i8 * i5, this.cellHeight * i7, (i8 + 1) * i5, (i7 + 1) * this.cellHeight);
            }
        }

        @Override // android.view.View
        protected void onMeasure(int i, int i2) {
            int size = View.MeasureSpec.getSize(i);
            int i3 = size / this.cols;
            int childCount = getChildCount();
            int i4 = ((this.cols + childCount) - 1) / this.cols;
            for (int i5 = 0; i5 < childCount; i5++) {
                getChildAt(i5).measure(View.MeasureSpec.makeMeasureSpec(i3, 1073741824), View.MeasureSpec.makeMeasureSpec(this.cellHeight, 1073741824));
            }
            setMeasuredDimension(size, this.cellHeight * i4);
        }
    }

    public static final class IconButton extends View {
        private int bg;
        private final Paint bgPaint;
        private boolean circleBg;
        private int color;
        private boolean filled;
        private int glyph;
        private final float iconDp;
        private float press;
        private ValueAnimator pressAnim;

        public IconButton(Context context, int i, int i2, float f) {
            super(context);
            this.bgPaint = new Paint(1);
            this.glyph = i;
            this.color = i2;
            this.iconDp = f;
            setClickable(true);
        }

        private void animatePress(float f) {
            if (this.pressAnim != null) {
                this.pressAnim.cancel();
            }
            ValueAnimator ofFloat = ValueAnimator.ofFloat(this.press, f);
            this.pressAnim = ofFloat;
            ofFloat.setDuration(f > this.press ? 80L : 200L);
            ofFloat.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: app.personal.launcher.Ui.IconButton.1
                @Override // android.animation.ValueAnimator.AnimatorUpdateListener
                public void onAnimationUpdate(ValueAnimator valueAnimator) {
                    IconButton.this.press = ((Float) valueAnimator.getAnimatedValue()).floatValue();
                    IconButton.this.invalidate();
                }
            });
            ofFloat.start();
        }

        public IconButton circle(int i) {
            this.circleBg = true;
            this.bg = i;
            return this;
        }

        @Override // android.view.View
        protected void onDraw(Canvas canvas) {
            float width = getWidth() / 2.0f;
            float height = getHeight() / 2.0f;
            float f = 1.0f - (0.12f * this.press);
            canvas.save();
            canvas.scale(f, f, width, height);
            if (this.circleBg) {
                this.bgPaint.setColor(this.bg);
                canvas.drawCircle(width, height, Math.min(getWidth(), getHeight()) / 2.0f, this.bgPaint);
            }
            Glyphs.draw(canvas, this.glyph, width, height, Util.dpf(getContext(), this.iconDp), this.color, this.filled);
            canvas.restore();
        }

        @Override // android.view.View
        public boolean onTouchEvent(MotionEvent motionEvent) {
            int actionMasked = motionEvent.getActionMasked();
            if (actionMasked == 0) {
                animatePress(1.0f);
            } else if (actionMasked == 1 || actionMasked == 3) {
                animatePress(0.0f);
            }
            return super.onTouchEvent(motionEvent);
        }

        public void set(int i, boolean z) {
            this.glyph = i;
            this.filled = z;
            invalidate();
        }

        public void setColor(int i) {
            this.color = i;
            invalidate();
        }
    }

    public interface InsetsAware {
        void onInsets(int i, int i2, int i3, int i4, int i5);
    }

    public static final class IosSwitch extends View {
        private boolean gradOn;
        private Shader gradShader;
        private String gradSig;
        private float gradW;
        private Listener listener;
        private final int offColor;
        private boolean on;
        private final int onColor;
        private final Paint paint;
        private float t;
        private int thumbOn;
        private final RectF track;

        public interface Listener {
            void onChanged(boolean z);
        }

        public IosSwitch(Context context, boolean z, int i, int i2) {
            super(context);
            this.thumbOn = -1;
            this.gradW = -1.0f;
            this.paint = new Paint(1);
            this.track = new RectF();
            this.on = z;
            this.t = z ? 1.0f : 0.0f;
            this.onColor = i;
            this.offColor = i2;
            setClickable(true);
            setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.Ui.IosSwitch.1
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    IosSwitch.this.setChecked(!IosSwitch.this.on, true);
                    if (IosSwitch.this.listener != null) {
                        IosSwitch.this.listener.onChanged(IosSwitch.this.on);
                    }
                    Util.tick(view);
                }
            });
        }

        public boolean isChecked() {
            return this.on;
        }

        @Override // android.view.View
        protected void onDraw(Canvas canvas) {
            int i = -1;
            float width = getWidth();
            float height = getHeight();
            Paint paint = this.paint;
            paint.clearShadowLayer();
            this.track.set(0.0f, 0.0f, width, height);
            if (HomeActivity.I != null && (this.gradW != width || this.gradOn != Gfx.gradientOn() || !Tint.signature().equals(this.gradSig))) {
                this.gradW = width;
                this.gradSig = Tint.signature();
                this.gradOn = Gfx.gradientOn();
                this.gradShader = Gfx.accentShader(HomeActivity.I.pal, 0.0f, width);
            }
            Shader shader = this.gradShader;
            if (shader != null) {
                paint.setColor(this.offColor);
                canvas.drawRoundRect(this.track, height / 2.0f, height / 2.0f, paint);
                paint.setShader(shader);
                paint.setAlpha(Math.round(255.0f * this.t));
                canvas.drawRoundRect(this.track, height / 2.0f, height / 2.0f, paint);
                paint.setShader(null);
                paint.setAlpha(255);
            } else {
                paint.setColor(Util.mix(this.offColor, this.onColor, this.t));
                canvas.drawRoundRect(this.track, height / 2.0f, height / 2.0f, paint);
            }
            float dpf = Util.dpf(getContext(), 2.0f);
            float f = (height / 2.0f) - dpf;
            float f2 = (((width - (dpf * 2.0f)) - (2.0f * f)) * this.t) + dpf + f;
            if (shader == null && this.thumbOn != -1) {
                i = Util.mix(-1, this.thumbOn, this.t);
            }
            paint.setColor(i);
            paint.setShadowLayer(Util.dpf(getContext(), 2.0f), 0.0f, Util.dpf(getContext(), 1.0f), 1073741824);
            canvas.drawCircle(f2, height / 2.0f, f, paint);
        }

        @Override // android.view.View
        protected void onMeasure(int i, int i2) {
            setMeasuredDimension(Util.dp(getContext(), 51.0f), Util.dp(getContext(), 31.0f));
        }

        public void setChecked(boolean z, boolean z2) {
            this.on = z;
            if (!z2) {
                this.t = z ? 1.0f : 0.0f;
                invalidate();
                return;
            }
            float[] fArr = new float[2];
            fArr[0] = this.t;
            fArr[1] = z ? 1.0f : 0.0f;
            ValueAnimator ofFloat = ValueAnimator.ofFloat(fArr);
            ofFloat.setDuration(220L);
            ofFloat.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: app.personal.launcher.Ui.IosSwitch.2
                @Override // android.animation.ValueAnimator.AnimatorUpdateListener
                public void onAnimationUpdate(ValueAnimator valueAnimator) {
                    IosSwitch.this.t = ((Float) valueAnimator.getAnimatedValue()).floatValue();
                    IosSwitch.this.invalidate();
                }
            });
            ofFloat.start();
        }

        public void setListener(Listener listener) {
            this.listener = listener;
        }

        public IosSwitch thumbOn(int i) {
            this.thumbOn = i;
            return this;
        }
    }

    public static abstract class LongPress implements View.OnLongClickListener {
        @Override // android.view.View.OnLongClickListener
        public boolean onLongClickUseDefaultHapticFeedback(View view) {
            return false;
        }
    }

    private Ui() {
    }

    public static Typeface bold() {
        return Fonts.ui(700);
    }

    public static TextView ellipsized(Context context, CharSequence charSequence, float f, int i, Typeface typeface, int i2) {
        TextView text = text(context, charSequence, f, i, typeface);
        text.setMaxLines(i2);
        text.setEllipsize(TextUtils.TruncateAt.END);
        return text;
    }

    public static LinearLayout.LayoutParams lp(int i, int i2) {
        return new LinearLayout.LayoutParams(i, i2);
    }

    public static Typeface medium() {
        return Fonts.ui(500);
    }

    public static void pressable(View view) {
        view.setOnTouchListener(new View.OnTouchListener() { // from class: app.personal.launcher.Ui.1
            @Override // android.view.View.OnTouchListener
            public boolean onTouch(View view2, MotionEvent motionEvent) {
                int actionMasked = motionEvent.getActionMasked();
                if (actionMasked == 0) {
                    view2.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90L).start();
                    return false;
                }
                if (actionMasked != 1 && actionMasked != 3) {
                    return false;
                }
                view2.animate().scaleX(1.0f).scaleY(1.0f).setDuration(180L).start();
                return false;
            }
        });
    }

    public static Typeface semibold() {
        return Fonts.ui(600);
    }

    public static View space(Context context, int i, int i2) {
        View view = new View(context);
        view.setLayoutParams(new ViewGroup.LayoutParams(Util.dp(context, i), Util.dp(context, i2)));
        return view;
    }

    public static TextView text(Context context, CharSequence charSequence, float f, int i, Typeface typeface) {
        TextView textView = new TextView(context);
        textView.setText(charSequence);
        textView.setTextSize(f);
        textView.setTextColor(i);
        if (typeface == null) {
            typeface = Fonts.regular();
        }
        if (typeface != null) {
            textView.setTypeface(typeface);
        }
        textView.setIncludeFontPadding(false);
        return textView;
    }
}
