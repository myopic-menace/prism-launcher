package app.personal.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/** Small view toolkit: text, buttons, switch, grid. */
public final class Ui {
    private Ui() {}

    public interface InsetsAware {
        void onInsets(int top, int bottom, int left, int right, int ime);
    }

    /**
     * A long-press listener whose own haptic (Util.longPress) replaces the system's default one,
     * which would otherwise play on top of it.
     */
    public abstract static class LongPress implements View.OnLongClickListener {
        @Override
        public boolean onLongClickUseDefaultHapticFeedback(View v) {
            return false;
        }
    }

    // weights of the interface font (Jost: see Fonts)
    public static Typeface semibold() {
        return Fonts.ui(600);
    }

    public static Typeface medium() {
        return Fonts.ui(500);
    }

    public static Typeface bold() {
        return Fonts.ui(600); // Duskfall: 500 to 600 for labels and actions
    }

    public static TextView text(Context c, CharSequence s, float sp, int color, Typeface tf) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (tf == null) tf = Fonts.regular();
        if (tf != null) t.setTypeface(tf);
        t.setIncludeFontPadding(false);
        return t;
    }

    public static TextView ellipsized(Context c, CharSequence s, float sp, int color, Typeface tf, int maxLines) {
        TextView t = text(c, s, sp, color, tf);
        t.setMaxLines(maxLines);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    /** A line holds few words, because the phone's text is clearly larger than normal or its screen narrow. */
    static boolean bigText(Context c) {
        android.content.res.Configuration g = c.getResources().getConfiguration();
        return g.fontScale > 1.15f || g.screenWidthDp < 370;
    }

    /** This many sp in pixels, but no more than so many dp: for text in a bar of a fixed height. */
    static float spPx(Context c, float sp, float maxDp) {
        return Math.min(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, sp,
                c.getResources().getDisplayMetrics()), Util.dpf(c, maxDp));
    }

    /** One line that shrinks to fit its view rather than wrapping or losing its end. */
    static void oneLine(TextView t) {
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        int full = Math.round(t.getTextSize()), min = Math.max(1, Math.round(full * 0.5f));
        if (full > min) {
            t.setAutoSizeTextTypeUniformWithConfiguration(min, full, 1, android.util.TypedValue.COMPLEX_UNIT_PX);
        }
    }

    public static View space(Context c, int wDp, int hDp) {
        View v = new View(c);
        v.setLayoutParams(new ViewGroup.LayoutParams(Util.dp(c, wDp), Util.dp(c, hDp)));
        return v;
    }

    /** Duskfall press for any view: it grows to 104.5% over 0.16s and eases back; does not consume events. */
    public static void pressable(final View v) {
        Moon.press(v);
    }

    // ------------------------------------------------------------------------------------

    public static final class IconButton extends View {
        private int glyph, color;
        private boolean filled;
        private final float iconDp;
        private float press;
        private int bg;
        private boolean circleBg;
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ValueAnimator pressAnim;

        public IconButton(Context c, int glyph, int color, float iconDp) {
            super(c);
            this.glyph = glyph;
            this.color = color;
            this.iconDp = iconDp;
            setClickable(true);
        }

        public IconButton circle(int bgColor) {
            circleBg = true;
            bg = bgColor;
            return this;
        }

        public void set(int glyph, boolean filled) {
            this.glyph = glyph;
            this.filled = filled;
            invalidate();
        }

        public void setColor(int c) {
            color = c;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float sc = 1f + (Moon.PRESS_SCALE - 1f) * press; // Duskfall: a pressed control grows to 104.5%
            canvas.save();
            canvas.scale(sc, sc, cx, cy);
            if (circleBg) {
                bgPaint.setColor(bg);
                canvas.drawCircle(cx, cy, Math.min(getWidth(), getHeight()) / 2f, bgPaint);
            }
            Glyphs.draw(canvas, glyph, cx, cy, Util.dpf(getContext(), iconDp), color, filled);
            canvas.restore();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) animatePress(1f);
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) animatePress(0f);
            return super.onTouchEvent(e);
        }

        private void animatePress(float to) {
            if (pressAnim != null) pressAnim.cancel();
            ValueAnimator va = ValueAnimator.ofFloat(press, to);
            pressAnim = va;
            if (!Moon.motion()) {
                press = 0f; // reduced motion: no scale
                invalidate();
                return;
            }
            va.setDuration(to > 0f ? Moon.PRESS_MS : 240);
            va.setInterpolator(Moon.FLOAT);
            va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    press = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
            va.start();
        }
    }

    // ------------------------------------------------------------------------------------

    public static final class IosSwitch extends View {
        public interface Listener {
            void onChanged(boolean on);
        }

        private boolean on;
        private float t; // 0..1
        private Listener listener;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF track = new RectF();

        public IosSwitch(Context c, boolean on) {
            super(c);
            this.on = on;
            this.t = on ? 1f : 0f;
            setClickable(true);
            setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    setChecked(!IosSwitch.this.on, true);
                    if (listener != null) listener.onChanged(IosSwitch.this.on);
                    Util.tick(v);
                }
            });
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo i) {
            super.onInitializeAccessibilityNodeInfo(i);
            i.setClassName("android.widget.Switch");
            i.setCheckable(true);
            i.setChecked(on);
        }

        public void setListener(Listener l) {
            listener = l;
        }

        private android.graphics.Shader fill;
        private float fillW = -1;

        public boolean isChecked() {
            return on;
        }

        public void setChecked(boolean v, boolean animate) {
            on = v;
            if (!animate) {
                t = v ? 1f : 0f;
                invalidate();
                return;
            }
            if (!Moon.motion()) {
                t = v ? 1f : 0f; // reduced motion: the final state at once
                invalidate();
                return;
            }
            ValueAnimator va = ValueAnimator.ofFloat(t, v ? 1f : 0f);
            // Duskfall: the knob glides across in 0.24s on the glide curve; no spark, no bounce
            va.setDuration(240);
            va.setInterpolator(Moon.FLOAT);
            va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    t = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
            va.start();
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(Util.dp(getContext(), 54), Util.dp(getContext(), 32));
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            Paint p = paint;
            p.clearShadowLayer();
            track.set(0, 0, w, h);
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(Aurora.TRACK);
            c.drawRoundRect(track, h / 2f, h / 2f, p);
            if (t > 0f) {
                if (fill == null || fillW != w) {
                    fillW = w;
                    fill = new android.graphics.LinearGradient(0, 0, w, 0, Aurora.A2, Aurora.A3,
                            android.graphics.Shader.TileMode.CLAMP);
                }
                p.setColor(0xFFFFFFFF);
                p.setShader(fill);
                p.setAlpha(Math.round(255 * t));
                c.drawRoundRect(track, h / 2f, h / 2f, p);
                p.setShader(null);
                p.setAlpha(255);
            }
            float pad = Util.dpf(getContext(), 3f);
            float r = h / 2f - pad;
            float cx = pad + r + t * (w - 2 * pad - 2 * r);
            p.setColor(Color.WHITE);
            p.setShadowLayer(Util.dpf(getContext(), 2f), 0, Util.dpf(getContext(), 1f), 0x40000000);
            c.drawCircle(cx, h / 2f, r, p);
            p.clearShadowLayer();
        }
    }

    // ------------------------------------------------------------------------------------

    /** Fixed-column grid with uniform cells. */
    public static final class FlowGrid extends ViewGroup {
        private int cols;
        private int cellHeight;

        public FlowGrid(Context c, int cols, int cellHeightPx) {
            super(c);
            this.cols = cols;
            this.cellHeight = cellHeightPx;
        }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            int cw = w / cols;
            int n = getChildCount();
            int rows = (n + cols - 1) / cols;
            for (int i = 0; i < n; i++) {
                getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(cellHeight, MeasureSpec.EXACTLY));
            }
            setMeasuredDimension(w, rows * cellHeight);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int cw = (r - l) / cols;
            for (int i = 0; i < getChildCount(); i++) {
                int row = i / cols, col = i % cols;
                View v = getChildAt(i);
                v.layout(col * cw, row * cellHeight, (col + 1) * cw, (row + 1) * cellHeight);
            }
        }
    }
}
