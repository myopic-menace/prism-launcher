package app.personal.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** iOS-style grouped list building blocks. */
public final class Rows {
    private Rows() {}

    public static final int RED = 0xFFFF453A;

    public interface Choice {
        void onChoice(int index);
    }

    /** Dims a view while pressed without consuming the touch. */
    public static View dim(final View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) view.setAlpha(0.55f);
                else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) view.animate().alpha(1f).setDuration(160).start();
                return false;
            }
        });
        return v;
    }

    /** The Skyglass row tile: white 8% behind a row's glyph. */
    static final int SKY_TILE = 0x14FFFFFF;

    /** Small rounded icon tile used at the start of rows. */
    public static final class Tile extends View {
        private final int glyph, bg, fg;

        public Tile(Context c, int glyph, int bg, int fg) {
            super(c);
            this.glyph = glyph;
            this.bg = bg;
            this.fg = fg;
        }

        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();

        @Override
        protected void onDraw(Canvas c) {
            // Aurora draws the glyph alone, without its square (bg fully transparent)
            if ((bg >>> 24) != 0) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(bg);
                float r = Util.dpf(getContext(), bg == SKY_TILE ? 12f : 8f);
                rf.set(0, 0, getWidth(), getHeight());
                c.drawRoundRect(rf, r, r, p);
                if (bg == SKY_TILE) {
                    // Skyglass: a white 14% edge just inside the tile
                    float k = Util.dpf(getContext(), 0.5f);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(Util.dpf(getContext(), 1f));
                    p.setColor(0x24FFFFFF);
                    rf.inset(k, k);
                    c.drawRoundRect(rf, r - k, r - k, p);
                    p.setStyle(Paint.Style.FILL);
                }
            }
            Glyphs.draw(c, glyph, getWidth() / 2f, getHeight() / 2f, Util.dpf(getContext(), bg == SKY_TILE ? 20f : (bg >>> 24) != 0 ? 18f : 20f), fg, false);
        }
    }

    public static LinearLayout row(Context c, Pal p, int glyph, String title, String sub, boolean destructive) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        // Skyglass: rows inside a glass card, the glyph white on a small white-8% tile, titles in Inter 600
        r.setMinimumHeight(Util.dp(c, p.disc ? (sub == null ? 56 : 66) : (sub == null ? 52 : 60)));
        r.setPadding(Util.dp(c, 16), Util.dp(c, p.disc ? 9 : 8), Util.dp(c, 16), Util.dp(c, p.disc ? 9 : 8));
        if (glyph != 0) {
            int bg = p.disc ? SKY_TILE : destructive ? Util.withAlpha(p.danger, 0x2E) : p.accentSoft;
            int fg = destructive ? p.danger : p.disc ? p.text : p.accent;
            int size = p.disc ? 38 : 30;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Util.dp(c, size), Util.dp(c, size));
            lp.rightMargin = Util.dp(c, 14);
            r.addView(new Tile(c, glyph, bg, fg), lp);
        }
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = Ui.ellipsized(c, title, p.disc ? 15f : 16f, destructive ? p.danger : p.text, p.disc ? Ui.semibold() : Ui.medium(), 1);
        t.setTag("title");
        col.addView(t);
        if (sub != null) {
            TextView s = Ui.ellipsized(c, sub, 13f, p.text2, null, 2);
            s.setTag("sub");
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-2, -2);
            sl.topMargin = Util.dp(c, 2);
            col.addView(s, sl);
        }
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        r.setClickable(true);
        dim(r);
        return r;
    }

    public static void setSub(View row, String s) {
        TextView t = (TextView) row.findViewWithTag("sub");
        if (t != null) t.setText(s);
    }

    public static void addTrailing(LinearLayout row, View v) {
        ViewGroup.LayoutParams old = v.getLayoutParams();
        LinearLayout.LayoutParams lp;
        if (old == null && v instanceof Ui.IconButton) {
            // an icon has no natural size: left to wrap its content it fills the row, and the
            // title beside it shrinks to nothing
            int s = Util.dp(row.getContext(), 28);
            lp = new LinearLayout.LayoutParams(s, s);
        } else {
            lp = new LinearLayout.LayoutParams(old != null ? old.width : -2, old != null ? old.height : -2);
        }
        lp.leftMargin = Util.dp(row.getContext(), 10);
        row.addView(v, lp);
    }

    public static View chevron(Context c, Pal p) {
        Ui.IconButton b = new Ui.IconButton(c, Glyphs.CHEVRON, p.text3, 16f);
        b.setClickable(false);
        b.setLayoutParams(new LinearLayout.LayoutParams(Util.dp(c, 16), Util.dp(c, 24)));
        return b;
    }

    public static TextView value(Context c, Pal p, String s) {
        return Ui.text(c, s, 15f, p.text2, null);
    }

    public static View sectionHeader(Context c, Pal p, String t) {
        if (p.disc) {
            // Skyglass: a section head in the card-title style (Sora 600, 19sp, white, title case)
            TextView v = Aurora.heading(c, titleCase(t));
            v.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 26), Util.dp(c, Aurora.PAD_DP), Util.dp(c, 12));
            return v;
        }
        TextView v = Ui.text(c, t.toUpperCase(), 12.5f, p.text3, Ui.semibold());
        v.setLetterSpacing(0.04f);
        v.setPadding(Util.dp(c, 32), Util.dp(c, 22), Util.dp(c, 16), Util.dp(c, 8));
        return v;
    }

    /** Title case for headings ("App drawer" becomes "App Drawer"); small joining words stay lower case. */
    static String titleCase(String s) {
        if (s == null) return "";
        String[] w = s.split(" ");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < w.length; i++) {
            String x = w[i];
            if (i > 0) b.append(' ');
            if (x.isEmpty()) continue;
            boolean small = i > 0 && (x.equals("and") || x.equals("or") || x.equals("of") || x.equals("to") || x.equals("in")
                    || x.equals("on") || x.equals("the") || x.equals("a") || x.equals("for") || x.equals("with"));
            b.append(small ? x : Character.toUpperCase(x.charAt(0)) + x.substring(1));
        }
        return b.toString();
    }

    public static View footer(Context c, Pal p, String t) {
        TextView v = Ui.text(c, t, p.disc ? 13f : 12.5f, p.text3, null);
        v.setPadding(Util.dp(c, p.disc ? Aurora.PAD_DP : 32), Util.dp(c, 8), Util.dp(c, 24), Util.dp(c, 4));
        v.setLineSpacing(0, 1.1f);
        return v;
    }

    public static View divider(Context c, Pal p, int leftDp) {
        View d = new View(c);
        d.setBackgroundColor(p.divider);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, Util.dp(c, p.disc ? 1f : 0.5f)));
        lp.leftMargin = Util.dp(c, leftDp);
        if (p.disc) lp.rightMargin = Util.dp(c, 16);
        d.setLayoutParams(lp);
        return d;
    }

    /**
     * Rounded translucent container; dividers are added between children automatically. In the
     * Aurora look (Open) there is no box: rows sit on the backdrop between full-width hairlines.
     */
    public static final class Group extends LinearLayout {
        private final Pal pal;
        private final int dividerLeft;

        public Group(Context c, Pal p) {
            super(c);
            pal = p;
            dividerLeft = 60;
            setOrientation(VERTICAL);
            // Skyglass: a glass card (14dp corners) with hairlines between its rows
            setBackground(p.disc ? Aurora.glass(c, Aurora.R_CARD) : Gfx.glassCard(c, p, 16f));
            final float radius = p.disc ? Aurora.R_CARD : 16f;
            setClipToOutline(true);
            setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(View view, android.graphics.Outline o) {
                    o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), Util.dpf(view.getContext(), radius));
                }
            });
        }

        public Group add(View v) {
            return add(v, true);
        }

        public Group add(View v, boolean withIcon) {
            if (getChildCount() > 0) addView(divider(getContext(), pal, pal.disc ? 16 : withIcon ? dividerLeft : 16));
            addView(v, new LinearLayout.LayoutParams(-1, -2));
            return this;
        }
    }

    public static LinearLayout.LayoutParams groupLp(Context c) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.leftMargin = Util.dp(c, 16);
        lp.rightMargin = Util.dp(c, 16);
        return lp;
    }

    /** Side margins for a group in this palette: Aurora's rows line up with its 24dp titles. */
    public static LinearLayout.LayoutParams groupLp(Context c, Pal p) {
        LinearLayout.LayoutParams lp = groupLp(c);
        if (p.disc) {
            // Skyglass: 16dp gutters, 14dp between cards
            lp.leftMargin = Util.dp(c, Aurora.PAD_DP);
            lp.rightMargin = Util.dp(c, Aurora.PAD_DP);
            lp.bottomMargin = Util.dp(c, 14);
        }
        return lp;
    }

    public static final class SwitchRow extends LinearLayout {
        public final Ui.IosSwitch sw;
        public final View row;

        public SwitchRow(Context c, Pal p, int glyph, String title, String sub, boolean on, final Ui.IosSwitch.Listener l) {
            super(c);
            setOrientation(VERTICAL);
            LinearLayout r = Rows.row(c, p, glyph, title, sub, false);
            row = r;
            // Skyglass: the aurora fills the track when on, the thumb stays white
            sw = new Ui.IosSwitch(c, on, p.disc ? p.accent : 0xFF34C759, p.disc ? 0x1AFFFFFF : Util.withAlpha(p.text, 0x30));
            if (p.disc) sw.aurora();
            sw.setListener(l);
            addTrailing(r, sw);
            r.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    sw.performClick();
                }
            });
            addView(r, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    /** iOS segmented control. */
    public static final class Segmented extends View {
        private final String[] labels;
        private int selected;
        private float anim; // fractional selected position
        private final Choice listener;
        private final Pal pal;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();

        public Segmented(Context c, Pal p, String[] labels, int selected, Choice l) {
            super(c);
            this.labels = labels;
            this.selected = selected;
            this.anim = selected;
            this.listener = l;
            this.pal = p;
            setClickable(true);
        }

        public void select(int i) {
            selected = i;
            android.animation.ValueAnimator va = android.animation.ValueAnimator.ofFloat(anim, i);
            va.setDuration(pal.disc ? 450 : 220);
            // Skyglass: choices slide with a small spring
            if (pal.disc) va.setInterpolator(new android.view.animation.OvershootInterpolator(1.2f));
            va.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(android.animation.ValueAnimator a) {
                    anim = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
            va.start();
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), Util.dp(getContext(), pal.disc ? 50 : 34));
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                int i = Util.clampi((int) (e.getX() / (getWidth() / (float) labels.length)), 0, labels.length - 1);
                if (i != selected) {
                    select(i);
                    Util.tick(this);
                    listener.onChoice(i);
                }
            }
            return super.onTouchEvent(e) || true;
        }

        @Override
        protected void onDraw(Canvas c) {
            if (pal.disc) {
                drawOpen(c);
                return;
            }
            float w = getWidth(), h = getHeight();
            float pad = Util.dpf(getContext(), 2.5f);
            paint.setColor(pal.field);
            paint.setStyle(Paint.Style.FILL);
            rf.set(0, 0, w, h);
            c.drawRoundRect(rf, h / 2f, h / 2f, paint);
            float sw = (w - 2 * pad) / labels.length;
            paint.setColor(pal.disc ? pal.accent : pal.night ? 0x66FFFFFF : 0xFFFFFFFF);
            rf.set(pad + anim * sw, pad, pad + (anim + 1) * sw, h - pad);
            c.drawRoundRect(rf, h / 2f, h / 2f, paint);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(Util.dpf(getContext(), 13.5f));
            paint.setTypeface(Ui.semibold());
            for (int i = 0; i < labels.length; i++) {
                float t = Util.clamp(1f - Math.abs(anim - i), 0f, 1f);
                paint.setColor(Util.mix(pal.text2, pal.disc ? pal.onAccent : pal.night ? 0xFFFFFFFF : 0xFF000000, t));
                c.drawText(labels[i], pad + sw * (i + 0.5f), h / 2f + Util.dpf(getContext(), 4.7f), paint);
            }
        }

        /**
         * Skyglass: a glass pill (white 6% to 3%, 26% edge) and, inside it, a white-16% highlight
         * with a white-30% rim that slides to the choice with a small overshoot.
         */
        private void drawOpen(Canvas c) {
            Context ctx = getContext();
            float w = getWidth(), h = getHeight();
            float pad = Util.dpf(ctx, 5f);
            paint.setShader(null);
            paint.clearShadowLayer();
            paint.setStyle(Paint.Style.FILL);
            rf.set(0.5f, 0.5f, w - 0.5f, h - 0.5f);
            paint.setColor(0x14FFFFFF);
            c.drawRoundRect(rf, h / 2f, h / 2f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Util.dpf(ctx, 1f));
            paint.setColor(Aurora.EDGE);
            c.drawRoundRect(rf, h / 2f, h / 2f, paint);
            float sw = (w - 2 * pad) / labels.length;
            float ih = h - 2 * pad;
            rf.set(pad + anim * sw, pad, pad + (anim + 1) * sw, h - pad);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x29FFFFFF);
            c.drawRoundRect(rf, ih / 2f, ih / 2f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(0x4DFFFFFF);
            c.drawRoundRect(rf, ih / 2f, ih / 2f, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(Util.dpf(ctx, 14f));
            float base = h / 2f + Util.dpf(ctx, 5f);
            for (int i = 0; i < labels.length; i++) {
                float t = Util.clamp(1f - Math.abs(anim - i), 0f, 1f);
                paint.setTypeface(Fonts.inter(t > 0.5f ? 600 : 500));
                paint.setColor(Util.mix(Aurora.SUB, Aurora.TITLE, t));
                c.drawText(labels[i], pad + sw * (i + 0.5f), base, paint);
            }
        }
    }

    /** iOS-style slider over integer steps. */
    public static final class Slider extends View {
        public interface Listener {
            void onValue(int v, boolean user);

            void onStop(int v);
        }

        private android.graphics.Shader fillShader, auroraShader;
        private float shX0 = -1, shX1 = -1;
        private String shSig;
        private final int min, max;
        private int value;
        private final Pal pal;
        private Listener listener;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();

        public Slider(Context c, Pal p, int min, int max, int value) {
            super(c);
            this.min = min;
            this.max = max;
            this.value = value;
            this.pal = p;
            setClickable(true);
        }

        public void setListener(Listener l) {
            listener = l;
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), Util.dp(getContext(), pal.disc ? 44 : 34));
        }

        private int valueAt(float x) {
            float pad = Util.dpf(getContext(), 14f);
            float t = Util.clamp((x - pad) / Math.max(1f, getWidth() - 2 * pad), 0f, 1f);
            return min + Math.round(t * (max - min));
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
            if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) {
                int v = valueAt(e.getX());
                if (v != value) {
                    value = v;
                    Util.tick(this);
                    invalidate();
                    if (listener != null) listener.onValue(v, true);
                }
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                if (listener != null) listener.onStop(value);
            }
            return true;
        }

        @Override
        protected void onDraw(Canvas c) {
            float pad = Util.dpf(getContext(), 14f);
            float cy = getHeight() / 2f;
            float th = Util.dpf(getContext(), 4f);
            float x0 = pad, x1 = getWidth() - pad;
            float t = (value - min) / (float) Math.max(1, max - min);
            float x = x0 + (x1 - x0) * t;
            if (pal.disc) {
                // Skyglass: an 8dp aurora track, empty to the right of a white thumb
                float ah = Util.dpf(getContext(), 8f);
                if (auroraShader == null || shX0 != x0 || shX1 != x1) {
                    shX0 = x0;
                    shX1 = x1;
                    auroraShader = Aurora.thick(x0, x1);
                }
                rf.set(x0, cy - ah / 2, x1, cy + ah / 2);
                Aurora.bar(getContext(), c, paint, rf, x, auroraShader);
                Aurora.knob(getContext(), c, paint, x, cy);
                return;
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(pal.field);
            rf.set(x0, cy - th / 2, x1, cy + th / 2);
            c.drawRoundRect(rf, th, th, paint);
            paint.setColor(pal.accent);
            if (fillShader == null ? Gfx.gradientOn() : (shX0 != x0 || shX1 != x1 || !Tint.signature().equals(shSig) || !Gfx.gradientOn())) {
                shX0 = x0;
                shX1 = x1;
                shSig = Tint.signature();
                fillShader = Gfx.accentShader(pal, x0, x1);
            }
            paint.setShader(fillShader);
            rf.set(x0, cy - th / 2, x, cy + th / 2);
            c.drawRoundRect(rf, th, th, paint);
            paint.setShader(null);
            float r = Util.dpf(getContext(), 11f);
            paint.setColor(0x33000000);
            c.drawCircle(x, cy + Util.dpf(getContext(), 1.2f), r + 1, paint);
            paint.setColor(0xFFFFFFFF);
            c.drawCircle(x, cy, r, paint);
        }
    }

    /** Title with a live value and a slider underneath. */
    public static LinearLayout sliderRow(Context c, Pal p, String title, int min, int max, int value, final String unit,
            final Slider.Listener l) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(Util.dp(c, 16), Util.dp(c, 12), Util.dp(c, 16), Util.dp(c, 6));
        LinearLayout top = new LinearLayout(c);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.addView(Ui.text(c, title, p.disc ? 15f : 16f, p.text, p.disc ? Ui.semibold() : Ui.medium()), new LinearLayout.LayoutParams(0, -2, 1f));
        final TextView val = Ui.text(c, value + unit, 15f, p.text2, null);
        top.addView(val);
        r.addView(top, new LinearLayout.LayoutParams(-1, -2));
        Slider sl = new Slider(c, p, min, max, value);
        sl.setListener(new Slider.Listener() {
            @Override
            public void onValue(int v, boolean user) {
                val.setText(v + unit);
                l.onValue(v, user);
            }

            @Override
            public void onStop(int v) {
                l.onStop(v);
            }
        });
        r.addView(sl, new LinearLayout.LayoutParams(-1, Util.dp(c, p.disc ? 44 : 34)));
        return r;
    }

    public static View pad(Context c, int hDp) {
        View v = new View(c);
        v.setLayoutParams(new ViewGroup.LayoutParams(1, Util.dp(c, hDp)));
        return v;
    }
}
