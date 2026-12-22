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

    /** Side padding inside a raised card: every row, setting and divider lines up on it. */
    static final int IN_DP = 18;

    public interface Choice {
        void onChoice(int index);
    }

    /**
     * The press for rows and other tappable views, without consuming the touch. Duskfall: pressing
     * never flashes, dims or ripples; the view grows to 104.5% over 0.16s and eases back.
     */
    public static View dim(final View v) {
        Moon.press(v);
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
            // Duskfall draws the line icon alone, without a tile behind it
            if ((bg >>> 24) != 0 && bg != SKY_TILE) {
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
            Glyphs.draw(c, glyph, getWidth() / 2f, getHeight() / 2f, Util.dpf(getContext(), bg == SKY_TILE ? 22f : (bg >>> 24) != 0 ? 18f : 20f), fg, false);
        }
    }

    public static LinearLayout row(Context c, Pal p, int glyph, String title, String sub, boolean destructive) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        // Duskfall: 58dp rows inside a raised card, a 22dp single-colour line icon, titles in Jost 400
        r.setMinimumHeight(Util.dp(c, p.disc ? (sub == null ? Aurora.ROW_DP : 68) : (sub == null ? 52 : 60)));
        r.setPadding(Util.dp(c, p.disc ? IN_DP : 16), Util.dp(c, p.disc ? 12 : 8), Util.dp(c, p.disc ? IN_DP : 16), Util.dp(c, p.disc ? 12 : 8));
        if (glyph != 0) {
            // Duskfall: single-colour line icons with no tile behind them, everywhere
            int bg = p.disc || p.night ? SKY_TILE : destructive ? Util.withAlpha(p.danger, 0x2E) : p.accentSoft;
            int fg = destructive ? p.danger : p.disc || p.night ? p.text : p.accent;
            int size = p.disc ? 28 : 30;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Util.dp(c, size), Util.dp(c, size));
            lp.rightMargin = Util.dp(c, 14);
            r.addView(new Tile(c, glyph, bg, fg), lp);
        }
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        // with large text a line holds few words, so rows grow rather than cut the text off
        boolean big = Ui.bigText(c);
        TextView t = Ui.ellipsized(c, title, p.disc ? 15f : 16f, destructive ? p.danger : p.text, p.disc ? Fonts.jost(400) : Ui.medium(), big ? 2 : 1);
        t.setTag("title");
        col.addView(t);
        if (sub != null) {
            TextView s = Ui.ellipsized(c, sub, 13f, p.text2, null, big ? 6 : 2);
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
        lp.leftMargin = Util.dp(row.getContext(), 14);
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
            // Duskfall: an uppercase heading, Jost 500 12sp tracked 0.16em, in the secondary colour
            TextView v = Aurora.label(c, t, 12f);
            // on the same left edge as the page title and the cards
            v.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 8), Util.dp(c, Aurora.PAD_DP), Util.dp(c, 12));
            heading(v);
            return v;
        }
        TextView v = Ui.text(c, t.toUpperCase(), 12.5f, p.text3, Ui.semibold());
        v.setLetterSpacing(0.04f);
        v.setPadding(Util.dp(c, 32), Util.dp(c, 22), Util.dp(c, 16), Util.dp(c, 8));
        heading(v);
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
        v.setPadding(Util.dp(c, p.disc ? Aurora.PAD_DP : 32), Util.dp(c, 8), Util.dp(c, p.disc ? Aurora.PAD_DP : 24), Util.dp(c, 4));
        v.setLineSpacing(0, 1.1f);
        return v;
    }

    /**
     * Adds the note that explains the card above it: close under that card, with the usual gap
     * after it instead of before it, so it reads as that card's note and not the next one's title.
     */
    static void addFooter(LinearLayout list, Pal p, String t) {
        Context c = list.getContext();
        View above = list.getChildCount() == 0 ? null : list.getChildAt(list.getChildCount() - 1);
        if (above instanceof Group) {
            LinearLayout.LayoutParams al = (LinearLayout.LayoutParams) above.getLayoutParams();
            al.bottomMargin = Util.dp(c, 6);
            above.setLayoutParams(al);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Util.dp(c, Aurora.GAP_DP - 4);
        list.addView(footer(c, p, t), lp);
    }

    /** Tells screen readers this text heads a section, so they can jump between sections. */
    static void heading(View v) {
        v.setAccessibilityHeading(true);
    }

    public static View divider(Context c, Pal p, int leftDp) {
        return divider(c, p, leftDp, p.disc ? IN_DP : 0);
    }

    static View divider(Context c, Pal p, int leftDp, int rightDp) {
        View d = new View(c);
        d.setBackgroundColor(p.divider);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, Util.dp(c, p.disc ? 1f : 0.5f)));
        lp.leftMargin = Util.dp(c, leftDp);
        lp.rightMargin = Util.dp(c, rightDp);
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
            // Duskfall: a raised card (22dp corners, shadow stack, diagonal sheen) with hairlines
            // between its rows; not clipped to its outline, so its shadows show
            setBackground(p.disc ? Aurora.glass(c, Aurora.R_CARD) : Gfx.glassCard(c, p, 16f));
            final float radius = p.disc ? Aurora.R_CARD : 16f;
            setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(View view, android.graphics.Outline o) {
                    o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), Util.dpf(view.getContext(), radius));
                    o.setAlpha(0f);
                }
            });
        }

        public Group add(View v) {
            return add(v, true);
        }

        public Group add(View v, boolean withIcon) {
            if (getChildCount() > 0) addView(divider(getContext(), pal, pal.disc ? IN_DP : withIcon ? dividerLeft : 16));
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
            // Duskfall: 20dp gutters and 20dp between cards
            lp.leftMargin = Util.dp(c, Aurora.PAD_DP);
            lp.rightMargin = Util.dp(c, Aurora.PAD_DP);
            lp.bottomMargin = Util.dp(c, Aurora.GAP_DP);
        }
        return lp;
    }

    /**
     * A control drawn as one view that holds a value (a slider, a row of choices), described to
     * screen readers the way Android's own slider is: its name, its value, and up or down to change it.
     */
    abstract static class Adjustable extends View {
        Adjustable(Context c) {
            super(c);
            setFocusable(true);
        }

        /** What it sets ("Icon size"); null leaves the view's own description. */
        abstract CharSequence spokenName();

        abstract CharSequence spokenValue();

        /** Moves one step up (+1) or down (-1); false when already at that end. */
        abstract boolean step(int dir);

        @Override
        public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo i) {
            super.onInitializeAccessibilityNodeInfo(i);
            i.setClassName("android.widget.SeekBar");
            if (spokenName() != null) i.setContentDescription(spokenName());
            i.setStateDescription(spokenValue());
            i.setClickable(false);
            i.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
            i.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        }

        @Override
        public boolean performAccessibilityAction(int action, android.os.Bundle args) {
            int dir = action == android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? 1
                    : action == android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD ? -1 : 0;
            if (dir == 0) return super.performAccessibilityAction(action, args);
            if (!step(dir)) return false;
            setStateDescription(spokenValue()); // says the new value
            return true;
        }
    }

    /**
     * The touch of a slider that lives in a scrolling page: a drag along it moves it, a tap sets it,
     * and a finger that goes up or down scrolls the page and leaves the value alone.
     */
    abstract static class SlideTouch {
        private final View v;
        private final int slop;
        private float x0, y0;
        private boolean dragging;

        SlideTouch(View v) {
            this.v = v;
            slop = android.view.ViewConfiguration.get(v.getContext()).getScaledTouchSlop();
        }

        abstract void start();

        abstract void at(float x);

        abstract void done(boolean cancelled);

        boolean on(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    x0 = e.getX();
                    y0 = e.getY();
                    dragging = false;
                    start();
                    break;
                case MotionEvent.ACTION_MOVE:
                    float dx = Math.abs(e.getX() - x0), dy = Math.abs(e.getY() - y0);
                    if (!dragging && dx > slop && dx > dy) {
                        dragging = true;
                        if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (dragging) at(e.getX());
                    break;
                case MotionEvent.ACTION_UP:
                    if (!dragging) at(e.getX());
                    done(false);
                    break;
                case MotionEvent.ACTION_CANCEL:
                    if (dragging) done(true);
                    break;
                default:
                    break;
            }
            return true;
        }
    }

    public static final class SwitchRow extends LinearLayout {
        public final Ui.IosSwitch sw;
        public final View row;

        public SwitchRow(Context c, Pal p, int glyph, String title, String sub, boolean on, final Ui.IosSwitch.Listener l) {
            super(c);
            setOrientation(VERTICAL);
            LinearLayout r = Rows.row(c, p, glyph, title, sub, false);
            row = r;
            // Duskfall: the original 54 x 32 switch, white knob, periwinkle-to-lilac track when on
            sw = new Ui.IosSwitch(c, on, p.disc ? p.accent : 0xFF34C759, p.disc ? 0x1AFFFFFF : Util.withAlpha(p.text, 0x30));
            if (p.disc) sw.aurora();
            sw.setListener(l);
            addTrailing(r, sw);
            r.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    sw.performClick();
                    row.setStateDescription(sw.isChecked() ? "On" : "Off");
                }
            });
            // screen readers hear one switch, named by the row, not a row and a nameless switch beside it
            sw.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            r.setAccessibilityDelegate(new AccessibilityDelegate() {
                @Override
                public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo i) {
                    super.onInitializeAccessibilityNodeInfo(host, i);
                    i.setClassName("android.widget.Switch");
                    i.setCheckable(true);
                    i.setChecked(sw.isChecked());
                    i.setStateDescription(sw.isChecked() ? "On" : "Off");
                }
            });
            addView(r, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    /** A setting with a few choices: its name over a row of them. */
    static LinearLayout segRow(Context c, Pal p, String label, String[] opts, int sel, Choice ch) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(Util.dp(c, p.disc ? IN_DP : 16), Util.dp(c, p.disc ? 14 : 12), Util.dp(c, p.disc ? IN_DP : 16), Util.dp(c, p.disc ? 6 : 12));
        r.addView(Ui.text(c, label, p.disc ? 15f : 16f, p.text, p.disc ? Fonts.jost(400) : Ui.medium()));
        Segmented sg = new Segmented(c, p, opts, sel, ch);
        sg.name = label;
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Util.dp(c, p.disc ? 2 : 10);
        r.addView(sg, lp);
        return r;
    }

    /** iOS segmented control. */
    public static final class Segmented extends Adjustable {
        private final String[] labels;
        private int selected;
        private float anim; // fractional selected position
        private final Choice listener;
        private final Pal pal;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        /** What is being chosen ("Columns"), for screen readers. */
        String name;

        public Segmented(Context c, Pal p, String[] labels, int selected, Choice l) {
            super(c);
            this.labels = labels;
            this.selected = selected;
            this.anim = selected;
            this.listener = l;
            this.pal = p;
            setClickable(true);
        }

        @Override
        CharSequence spokenName() {
            return name;
        }

        @Override
        CharSequence spokenValue() {
            return labels[selected] + ", " + (selected + 1) + " of " + labels.length;
        }

        @Override
        boolean step(int dir) {
            int i = selected + dir;
            if (i < 0 || i >= labels.length) return false;
            select(i);
            listener.onChoice(i);
            return true;
        }

        public void select(int i) {
            selected = i;
            android.animation.ValueAnimator va = android.animation.ValueAnimator.ofFloat(anim, i);
            // Duskfall: the underline slides to the choice, its length never changing; a quick
            // second tap retargets from wherever it is
            if (pal.disc) {
                fromX = lineX;
                if (travel != null) travel.cancel();
                if (!Moon.motion()) {
                    anim = i;
                    t = 1f;
                    invalidate();
                    return;
                }
                android.animation.ValueAnimator tv = android.animation.ValueAnimator.ofFloat(0f, 1f);
                travel = tv;
                tv.setDuration(Moon.TAB_MS);
                tv.setInterpolator(Moon.FLOAT);
                t = 0f;
                anim = i;
                tv.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
                    @Override
                    public void onAnimationUpdate(android.animation.ValueAnimator a) {
                        t = (Float) a.getAnimatedValue();
                        invalidate();
                    }
                });
                tv.start();
                return;
            }
            va.setDuration(220);
            va.setInterpolator(Moon.FLOAT);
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
            int width = MeasureSpec.getSize(w), height = Util.dp(getContext(), pal.disc ? 48 : 34);
            if (pal.disc) {
                textPx = fit(width);
                height = Math.max(height, Math.round(textPx * 1.25f + Util.dpf(getContext(), 29f)));
            }
            setMeasuredDimension(width, height);
        }

        private float textPx;

        /** 15sp, or whatever keeps the longest choice inside its share of the width. */
        private float fit(int width) {
            float full = Ui.spPx(getContext(), 15f, 40f), room = width / (float) labels.length - Util.dpf(getContext(), 6f);
            paint.setTypeface(Fonts.jost(500));
            paint.setTextSize(full);
            float widest = 0;
            for (String l : labels) widest = Math.max(widest, paint.measureText(l));
            return widest > room && room > 0 ? full * room / widest : full;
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

        /** Travel, 0 to 1; the underline's centre where it started from and where it is now. */
        private float t = 1f, fromX = -1, lineX = -1;
        private android.animation.ValueAnimator travel;
        private android.graphics.Shader lineShader;
        private float lineL = -1, lineR = -1;

        /**
         * Duskfall's Day / Week / Month control: the choices as text (the chosen one in the content
         * colour, the others secondary) over a 3dp gradient underline that slides to the choice
         * at a constant length. No pill, no chosen tile, nothing shifts.
         */
        private void drawOpen(Canvas c) {
            Context ctx = getContext();
            float w = getWidth(), h = getHeight();
            paint.setShader(null);
            paint.clearShadowLayer();
            paint.setStyle(Paint.Style.FILL);
            float sw = w / labels.length;
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(textPx);
            float base = h / 2f + textPx * 0.133f;
            int sel = Math.round(anim);
            for (int i = 0; i < labels.length; i++) {
                boolean on = i == sel;
                paint.setTypeface(Fonts.jost(on ? 500 : 400));
                paint.setColor(on ? Aurora.TITLE : Aurora.SUB);
                c.drawText(labels[i], sw * (i + 0.5f), base, paint);
            }
            // the underline: 28dp for every choice, 3dp tall, under the text
            float toX = sw * (sel + 0.5f), half = Util.dpf(ctx, 14f);
            lineX = fromX < 0 || t >= 1f ? toX : fromX + (toX - fromX) * t;
            float lh = Util.dpf(ctx, 3f), y = h - Util.dpf(ctx, 8f);
            if (lineShader == null || lineL != 0 || lineR != w) {
                lineL = 0;
                lineR = w;
                lineShader = Aurora.thick(0, w);
            }
            paint.setShader(lineShader);
            paint.setColor(0xFFFFFFFF);
            rf.set(lineX - half, y, lineX + half, y + lh);
            c.drawRoundRect(rf, lh / 2f, lh / 2f, paint);
            paint.setShader(null);
        }
    }

    /** iOS-style slider over integer steps. */
    public static final class Slider extends Adjustable {
        public interface Listener {
            void onValue(int v, boolean user);

            void onStop(int v);
        }

        private android.graphics.Shader fillShader, auroraShader;
        private float shX0 = -1, shX1 = -1;
        private String shSig;
        private final int min, max;
        private int value, startValue;
        private final Pal pal;
        private Listener listener;
        /** What it sets and in what unit, for screen readers. */
        String name, unit = "";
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

        @Override
        CharSequence spokenName() {
            return name;
        }

        @Override
        CharSequence spokenValue() {
            return value + unit;
        }

        @Override
        boolean step(int dir) {
            int by = Math.max(1, (max - min) / 20), v = Util.clampi(value + dir * by, min, max);
            if (v == value) return false;
            put(v);
            if (listener != null) listener.onStop(v);
            return true;
        }

        private void put(int v) {
            if (v == value) return;
            value = v;
            invalidate();
            if (listener != null) listener.onValue(v, true);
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

        private final SlideTouch touch = new SlideTouch(this) {
            @Override
            void start() {
                startValue = value;
            }

            @Override
            void at(float x) {
                int v = valueAt(x);
                if (v == value) return;
                Util.tick(Slider.this);
                put(v);
            }

            @Override
            void done(boolean cancelled) {
                if (cancelled) put(startValue);
                if (listener != null) listener.onStop(value);
            }
        };

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            return touch.on(e);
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
                // Duskfall: the original slider, a 6dp track filled with the gradient only before the white thumb
                float ah = Util.dpf(getContext(), 6f);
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
        r.setPadding(Util.dp(c, p.disc ? IN_DP : 16), Util.dp(c, p.disc ? 14 : 12), Util.dp(c, p.disc ? IN_DP : 16), Util.dp(c, 6));
        LinearLayout top = new LinearLayout(c);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.addView(Ui.text(c, title, p.disc ? 15f : 16f, p.text, p.disc ? Fonts.jost(400) : Ui.medium()), new LinearLayout.LayoutParams(0, -2, 1f));
        final TextView val = Ui.text(c, value + unit, 15f, p.text2, null);
        if (p.disc) val.setFontFeatureSettings("tnum");
        top.addView(val);
        r.addView(top, new LinearLayout.LayoutParams(-1, -2));
        Slider sl = new Slider(c, p, min, max, value);
        sl.name = title;
        sl.unit = unit;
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
        r.addView(sl, trackLp(c, p.disc ? 44 : 34));
        return r;
    }

    /** A slider's own ends are set in to leave room for its thumb; this lines the track up with the text over it. */
    static LinearLayout.LayoutParams trackLp(Context c, int hDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Util.dp(c, hDp));
        lp.leftMargin = lp.rightMargin = -Util.dp(c, 14);
        return lp;
    }

    public static View pad(Context c, int hDp) {
        View v = new View(c);
        v.setLayoutParams(new ViewGroup.LayoutParams(1, Util.dp(c, hDp)));
        return v;
    }
}
