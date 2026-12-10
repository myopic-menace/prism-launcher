package app.personal.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.personal.launcher.Ui;

/* loaded from: classes.dex */
public final class Rows {
    public static final int RED = -47814;

    public interface Choice {
        void onChoice(int i);
    }

    public static final class Group extends LinearLayout {
        private final int dividerLeft;
        private final Pal pal;

        public Group(Context context, Pal pal) {
            super(context);
            this.pal = pal;
            this.dividerLeft = 60;
            setOrientation(1);
            setBackground(Gfx.glassCard(context, pal, 16.0f));
            setClipToOutline(true);
            setOutlineProvider(new ViewOutlineProvider() { // from class: app.personal.launcher.Rows.Group.1
                @Override // android.view.ViewOutlineProvider
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), Util.dpf(view.getContext(), 16.0f));
                }
            });
        }

        public Group add(View view) {
            return add(view, true);
        }

        public Group add(View view, boolean z) {
            if (getChildCount() > 0) {
                addView(Rows.divider(getContext(), this.pal, z ? this.dividerLeft : 16));
            }
            addView(view, new LinearLayout.LayoutParams(-1, -2));
            return this;
        }
    }

    public static final class Segmented extends View {
        private float anim;
        private final String[] labels;
        private final Choice listener;
        private final Paint paint;
        private final Pal pal;
        private final RectF rf;
        private int selected;

        public Segmented(Context context, Pal pal, String[] strArr, int i, Choice choice) {
            super(context);
            this.paint = new Paint(1);
            this.rf = new RectF();
            this.labels = strArr;
            this.selected = i;
            this.anim = i;
            this.listener = choice;
            this.pal = pal;
            setClickable(true);
        }

        @Override // android.view.View
        protected void onDraw(Canvas canvas) {
            float width = getWidth();
            float height = getHeight();
            float dpf = Util.dpf(getContext(), 2.5f);
            this.paint.setColor(this.pal.field);
            this.paint.setStyle(Paint.Style.FILL);
            this.rf.set(0.0f, 0.0f, width, height);
            canvas.drawRoundRect(this.rf, height / 2.0f, height / 2.0f, this.paint);
            float length = (width - (2.0f * dpf)) / this.labels.length;
            this.paint.setColor(this.pal.glow ? this.pal.accent : this.pal.night ? 1728053247 : -1);
            this.rf.set((this.anim * length) + dpf, dpf, ((this.anim + 1.0f) * length) + dpf, height - dpf);
            canvas.drawRoundRect(this.rf, height / 2.0f, height / 2.0f, this.paint);
            this.paint.setTextAlign(Paint.Align.CENTER);
            this.paint.setTextSize(Util.dpf(getContext(), 13.5f));
            this.paint.setTypeface(Ui.semibold());
            for (int i = 0; i < this.labels.length; i++) {
                this.paint.setColor(Util.mix(this.pal.text2, this.pal.glow ? this.pal.onAccent : this.pal.night ? -1 : -16777216, Util.clamp(1.0f - Math.abs(this.anim - i), 0.0f, 1.0f)));
                canvas.drawText(this.labels[i], ((i + 0.5f) * length) + dpf, (height / 2.0f) + Util.dpf(getContext(), 4.7f), this.paint);
            }
        }

        @Override // android.view.View
        protected void onMeasure(int i, int i2) {
            setMeasuredDimension(View.MeasureSpec.getSize(i), Util.dp(getContext(), 34.0f));
        }

        @Override // android.view.View
        public boolean onTouchEvent(MotionEvent motionEvent) {
            int clampi;
            if (motionEvent.getActionMasked() == 1 && (clampi = Util.clampi((int) (motionEvent.getX() / (getWidth() / this.labels.length)), 0, this.labels.length - 1)) != this.selected) {
                select(clampi);
                Util.tick(this);
                this.listener.onChoice(clampi);
            }
            if (!super.onTouchEvent(motionEvent)) {
            }
            return true;
        }

        public void select(int i) {
            this.selected = i;
            ValueAnimator ofFloat = ValueAnimator.ofFloat(this.anim, i);
            ofFloat.setDuration(220L);
            ofFloat.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: app.personal.launcher.Rows.Segmented.1
                @Override // android.animation.ValueAnimator.AnimatorUpdateListener
                public void onAnimationUpdate(ValueAnimator valueAnimator) {
                    Segmented.this.anim = ((Float) valueAnimator.getAnimatedValue()).floatValue();
                    Segmented.this.invalidate();
                }
            });
            ofFloat.start();
        }
    }

    public static final class Slider extends View {
        private Shader fillShader;
        private Listener listener;
        private final int max;
        private final int min;
        private final Paint paint;
        private final Pal pal;
        private final RectF rf;
        private String shSig;
        private float shX0;
        private float shX1;
        private int value;

        public interface Listener {
            void onStop(int i);

            void onValue(int i, boolean z);
        }

        public Slider(Context context, Pal pal, int i, int i2, int i3) {
            super(context);
            this.shX0 = -1.0f;
            this.shX1 = -1.0f;
            this.paint = new Paint(1);
            this.rf = new RectF();
            this.min = i;
            this.max = i2;
            this.value = i3;
            this.pal = pal;
            setClickable(true);
        }

        private int valueAt(float f) {
            float dpf = Util.dpf(getContext(), 14.0f);
            return Math.round(Util.clamp((f - dpf) / Math.max(1.0f, getWidth() - (dpf * 2.0f)), 0.0f, 1.0f) * (this.max - this.min)) + this.min;
        }

        @Override // android.view.View
        protected void onDraw(Canvas canvas) {
            float dpf = Util.dpf(getContext(), 14.0f);
            float height = getHeight() / 2.0f;
            float dpf2 = Util.dpf(getContext(), 4.0f);
            float width = getWidth() - dpf;
            float max = (((this.value - this.min) / Math.max(1, this.max - this.min)) * (width - dpf)) + dpf;
            this.paint.setStyle(Paint.Style.FILL);
            this.paint.setColor(this.pal.field);
            this.rf.set(dpf, height - (dpf2 / 2.0f), width, (dpf2 / 2.0f) + height);
            canvas.drawRoundRect(this.rf, dpf2, dpf2, this.paint);
            this.paint.setColor(this.pal.accent);
            if (this.fillShader != null ? this.shX0 != dpf || this.shX1 != width || !Tint.signature().equals(this.shSig) || !Gfx.gradientOn() : Gfx.gradientOn()) {
                this.shX0 = dpf;
                this.shX1 = width;
                this.shSig = Tint.signature();
                this.fillShader = Gfx.accentShader(this.pal, dpf, width);
            }
            this.paint.setShader(this.fillShader);
            this.rf.set(dpf, height - (dpf2 / 2.0f), max, (dpf2 / 2.0f) + height);
            canvas.drawRoundRect(this.rf, dpf2, dpf2, this.paint);
            this.paint.setShader(null);
            float dpf3 = Util.dpf(getContext(), 11.0f);
            this.paint.setColor(855638016);
            canvas.drawCircle(max, Util.dpf(getContext(), 1.2f) + height, 1.0f + dpf3, this.paint);
            this.paint.setColor(-1);
            canvas.drawCircle(max, height, dpf3, this.paint);
        }

        @Override // android.view.View
        protected void onMeasure(int i, int i2) {
            setMeasuredDimension(View.MeasureSpec.getSize(i), Util.dp(getContext(), 34.0f));
        }

        @Override // android.view.View
        public boolean onTouchEvent(MotionEvent motionEvent) {
            int actionMasked = motionEvent.getActionMasked();
            if (actionMasked == 0) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            if (actionMasked == 0 || actionMasked == 2) {
                int valueAt = valueAt(motionEvent.getX());
                if (valueAt != this.value) {
                    this.value = valueAt;
                    Util.tick(this);
                    invalidate();
                    if (this.listener != null) {
                        this.listener.onValue(valueAt, true);
                    }
                }
            } else if ((actionMasked == 1 || actionMasked == 3) && this.listener != null) {
                this.listener.onStop(this.value);
            }
            return true;
        }

        public void setListener(Listener listener) {
            this.listener = listener;
        }
    }

    public static final class SwitchRow extends LinearLayout {
        public final View row;
        public final Ui.IosSwitch sw;

        public SwitchRow(Context context, Pal pal, int i, String str, String str2, boolean z, Ui.IosSwitch.Listener listener) {
            super(context);
            setOrientation(1);
            LinearLayout row = Rows.row(context, pal, i, str, str2, false);
            this.row = row;
            this.sw = new Ui.IosSwitch(context, z, pal.glow ? pal.accent : -13318311, Util.withAlpha(pal.text, 48));
            if (pal.glow) {
                this.sw.thumbOn(pal.onAccent);
            }
            this.sw.setListener(listener);
            Rows.addTrailing(row, this.sw);
            row.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.Rows.SwitchRow.1
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    SwitchRow.this.sw.performClick();
                }
            });
            addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    public static final class Tile extends View {
        private final int bg;
        private final int fg;
        private final int glyph;
        private final Paint p;
        private final RectF rf;

        public Tile(Context context, int i, int i2, int i3) {
            super(context);
            this.p = new Paint(1);
            this.rf = new RectF();
            this.glyph = i;
            this.bg = i2;
            this.fg = i3;
        }

        @Override // android.view.View
        protected void onDraw(Canvas canvas) {
            this.p.setColor(this.bg);
            float dpf = Util.dpf(getContext(), 8.0f);
            this.rf.set(0.0f, 0.0f, getWidth(), getHeight());
            canvas.drawRoundRect(this.rf, dpf, dpf, this.p);
            Glyphs.draw(canvas, this.glyph, getWidth() / 2.0f, getHeight() / 2.0f, Util.dpf(getContext(), 18.0f), this.fg, false);
        }
    }

    private Rows() {
    }

    public static void addTrailing(LinearLayout linearLayout, View view) {
        LinearLayout.LayoutParams layoutParams;
        ViewGroup.LayoutParams layoutParams2 = view.getLayoutParams();
        if (layoutParams2 == null && (view instanceof Ui.IconButton)) {
            int dp = Util.dp(linearLayout.getContext(), 28.0f);
            layoutParams = new LinearLayout.LayoutParams(dp, dp);
        } else {
            layoutParams = new LinearLayout.LayoutParams(layoutParams2 != null ? layoutParams2.width : -2, layoutParams2 != null ? layoutParams2.height : -2);
        }
        layoutParams.leftMargin = Util.dp(linearLayout.getContext(), 10.0f);
        linearLayout.addView(view, layoutParams);
    }

    public static View chevron(Context context, Pal pal) {
        Ui.IconButton iconButton = new Ui.IconButton(context, 20, pal.text3, 16.0f);
        iconButton.setClickable(false);
        iconButton.setLayoutParams(new LinearLayout.LayoutParams(Util.dp(context, 16.0f), Util.dp(context, 24.0f)));
        return iconButton;
    }

    public static View dim(View view) {
        view.setOnTouchListener(new View.OnTouchListener() { // from class: app.personal.launcher.Rows.1
            @Override // android.view.View.OnTouchListener
            public boolean onTouch(View view2, MotionEvent motionEvent) {
                int actionMasked = motionEvent.getActionMasked();
                if (actionMasked == 0) {
                    view2.setAlpha(0.55f);
                    return false;
                }
                if (actionMasked != 1 && actionMasked != 3) {
                    return false;
                }
                view2.animate().alpha(1.0f).setDuration(160L).start();
                return false;
            }
        });
        return view;
    }

    public static View divider(Context context, Pal pal, int i) {
        View view = new View(context);
        view.setBackgroundColor(pal.divider);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, Math.max(1, Util.dp(context, 0.5f)));
        layoutParams.leftMargin = Util.dp(context, i);
        view.setLayoutParams(layoutParams);
        return view;
    }

    public static View footer(Context context, Pal pal, String str) {
        TextView text = Ui.text(context, str, 12.5f, pal.text3, null);
        text.setPadding(Util.dp(context, 32.0f), Util.dp(context, 8.0f), Util.dp(context, 24.0f), Util.dp(context, 4.0f));
        text.setLineSpacing(0.0f, 1.1f);
        return text;
    }

    public static LinearLayout.LayoutParams groupLp(Context context) {
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.leftMargin = Util.dp(context, 16.0f);
        layoutParams.rightMargin = Util.dp(context, 16.0f);
        return layoutParams;
    }

    public static View pad(Context context, int i) {
        View view = new View(context);
        view.setLayoutParams(new ViewGroup.LayoutParams(1, Util.dp(context, i)));
        return view;
    }

    public static LinearLayout row(Context context, Pal pal, int i, String str, String str2, boolean z) {
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(16);
        linearLayout.setMinimumHeight(Util.dp(context, str2 == null ? 52.0f : 60.0f));
        linearLayout.setPadding(Util.dp(context, 16.0f), Util.dp(context, 8.0f), Util.dp(context, 16.0f), Util.dp(context, 8.0f));
        if (i != 0) {
            int withAlpha = z ? Util.withAlpha(pal.danger, 46) : pal.accentSoft;
            int i2 = z ? pal.danger : pal.accent;
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(Util.dp(context, 30.0f), Util.dp(context, 30.0f));
            layoutParams.rightMargin = Util.dp(context, 14.0f);
            linearLayout.addView(new Tile(context, i, withAlpha, i2), layoutParams);
        }
        LinearLayout linearLayout2 = new LinearLayout(context);
        linearLayout2.setOrientation(1);
        TextView ellipsized = Ui.ellipsized(context, str, 16.0f, z ? pal.danger : pal.text, Ui.medium(), 1);
        ellipsized.setTag("title");
        linearLayout2.addView(ellipsized);
        if (str2 != null) {
            TextView ellipsized2 = Ui.ellipsized(context, str2, 13.0f, pal.text2, null, 2);
            ellipsized2.setTag("sub");
            LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-2, -2);
            layoutParams2.topMargin = Util.dp(context, 2.0f);
            linearLayout2.addView(ellipsized2, layoutParams2);
        }
        linearLayout.addView(linearLayout2, new LinearLayout.LayoutParams(0, -2, 1.0f));
        linearLayout.setClickable(true);
        dim(linearLayout);
        return linearLayout;
    }

    public static View sectionHeader(Context context, Pal pal, String str) {
        TextView text = Ui.text(context, str.toUpperCase(), 12.5f, pal.text3, Ui.semibold());
        text.setLetterSpacing(0.04f);
        text.setPadding(Util.dp(context, 32.0f), Util.dp(context, 22.0f), Util.dp(context, 16.0f), Util.dp(context, 8.0f));
        return text;
    }

    public static void setSub(View view, String str) {
        TextView textView = (TextView) view.findViewWithTag("sub");
        if (textView != null) {
            textView.setText(str);
        }
    }

    public static LinearLayout sliderRow(Context context, Pal pal, String str, int i, int i2, int i3, final String str2, final Slider.Listener listener) {
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(Util.dp(context, 16.0f), Util.dp(context, 12.0f), Util.dp(context, 16.0f), Util.dp(context, 6.0f));
        LinearLayout linearLayout2 = new LinearLayout(context);
        linearLayout2.setOrientation(0);
        linearLayout2.addView(Ui.text(context, str, 16.0f, pal.text, Ui.medium()), new LinearLayout.LayoutParams(0, -2, 1.0f));
        final TextView text = Ui.text(context, i3 + str2, 15.0f, pal.text2, null);
        linearLayout2.addView(text);
        linearLayout.addView(linearLayout2, new LinearLayout.LayoutParams(-1, -2));
        Slider slider = new Slider(context, pal, i, i2, i3);
        slider.setListener(new Slider.Listener() { // from class: app.personal.launcher.Rows.2
            @Override // app.personal.launcher.Rows.Slider.Listener
            public void onStop(int i4) {
                listener.onStop(i4);
            }

            @Override // app.personal.launcher.Rows.Slider.Listener
            public void onValue(int i4, boolean z) {
                text.setText(i4 + str2);
                listener.onValue(i4, z);
            }
        });
        linearLayout.addView(slider, new LinearLayout.LayoutParams(-1, Util.dp(context, 34.0f)));
        return linearLayout;
    }

    public static TextView value(Context context, Pal pal, String str) {
        return Ui.text(context, str, 15.0f, pal.text2, null);
    }
}
