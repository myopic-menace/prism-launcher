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
    static final int IN_DP = Aurora.PAD_DP;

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
            int bg = SKY_TILE;
            int fg = destructive ? p.danger : p.text;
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

    /**
     * A row that keeps to one line, as in Settings: what it does shows under its name while you want it to
     * (hold the line), and how it stands now ("3 apps") goes at the end of it, added with {@link #state}.
     */
    static LinearLayout line(Context c, Pal p, int glyph, String title, String why, boolean destructive) {
        LinearLayout r = row(c, p, glyph, title, null, destructive);
        if (why != null) explain(r, (LinearLayout) r.findViewWithTag("title").getParent(), p, why);
        return r;
    }

    /** A switch on one line; see {@link #line}. */
    static SwitchRow lineSwitch(Context c, Pal p, int glyph, String title, String why, boolean on, Ui.IosSwitch.Listener l) {
        SwitchRow s = new SwitchRow(c, p, glyph, title, null, on, l);
        if (why != null) explain(s.row, (LinearLayout) s.row.findViewWithTag("title").getParent(), p, why);
        return s;
    }

    /** Puts what a row does inside it, out of sight until the row is held, and away again when it is held again. */
    static void explain(View row, LinearLayout in, Pal p, String why) {
        Context c = row.getContext();
        final TextView t = Ui.text(c, why, 13f, p.text2, null);
        t.setTag("why");
        t.setLineSpacing(0, 1.1f);
        t.setVisibility(View.GONE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = lp.bottomMargin = Util.dp(c, 2);
        in.addView(t, lp);
        row.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                boolean show = t.getVisibility() != View.VISIBLE;
                t.setVisibility(show ? View.VISIBLE : View.GONE);
                // large text leaves no room for both: how it stands makes way while you read
                View state = v.findViewWithTag("sub");
                if (state != null && state.getParent() == v && Ui.bigText(v.getContext())) state.setVisibility(show ? View.GONE : View.VISIBLE);
                return true;
            }
        });
        if (!(row.getParent() instanceof SwitchRow)) {
            row.setAccessibilityDelegate(new View.AccessibilityDelegate() {
                @Override
                public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo i) {
                    super.onInitializeAccessibilityNodeInfo(host, i);
                    sayHold(host, i);
                }
            });
        }
    }

    /** Screen readers say what holding a row that explains itself does. */
    private static void sayHold(View row, android.view.accessibility.AccessibilityNodeInfo i) {
        if (row.findViewWithTag("why") == null) return;
        i.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(
                android.view.accessibility.AccessibilityNodeInfo.ACTION_LONG_CLICK, "read what it does"));
    }

    /** Shows what a row does, for a moment when it matters. */
    static void showWhy(View row) {
        View t = row.findViewWithTag("why");
        if (t != null) t.setVisibility(View.VISIBLE);
    }

    static void setWhy(View row, String s) {
        TextView t = (TextView) row.findViewWithTag("why");
        if (t != null) t.setText(s);
    }

    /** How a row stands now, at the end of its line; {@link #setSub} changes it. */
    static TextView state(LinearLayout row, Pal p, String s) {
        Context c = row.getContext();
        TextView v = Ui.ellipsized(c, s, 14f, p.text2, null, Ui.bigText(c) ? 2 : 1);
        v.setTag("sub");
        TextView title = (TextView) row.findViewWithTag("title");
        if (title != null && Ui.bigText(c)) {
            // with large text it goes under the name when both don't fit beside each other
            float room = c.getResources().getDisplayMetrics().widthPixels - Util.dp(c, 2 * Aurora.PAD_DP + 2 * IN_DP + 42 + 30 + 14);
            if (title.getPaint().measureText(title.getText().toString()) + v.getPaint().measureText(s) > room) {
                ((LinearLayout) title.getParent()).addView(v, 1, new LinearLayout.LayoutParams(-2, -2));
                return v;
            }
        }
        v.setGravity(Gravity.END);
        v.setMaxWidth(c.getResources().getDisplayMetrics().widthPixels * 2 / 5);
        addTrailing(row, v);
        return v;
    }

    /** A line that opens more below it: {@link #turn} points its arrow up while it is open. */
    static LinearLayout fold(Context c, Pal p, int glyph, String title, String value, boolean open) {
        LinearLayout r = row(c, p, glyph, title, null, false);
        if (value != null) state(r, p, value);
        View v = chevron(c, p);
        v.setTag("fold");
        addTrailing(r, v);
        turn(r, open);
        return r;
    }

    /** A {@link #fold} with what it opens. The names of the open ones are kept in the given set, for when the page is built again. */
    static LinearLayout folding(Context c, Pal p, int glyph, final String title, String value, final View inside, final java.util.Set<String> open) {
        LinearLayout both = new LinearLayout(c);
        both.setOrientation(LinearLayout.VERTICAL);
        LinearLayout r = fold(c, p, glyph, title, value, open.contains(title));
        inside.setVisibility(open.contains(title) ? View.VISIBLE : View.GONE);
        r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean show = inside.getVisibility() != View.VISIBLE;
                if (show) open.add(title);
                else open.remove(title);
                inside.setVisibility(show ? View.VISIBLE : View.GONE);
                turn(v, show);
            }
        });
        both.addView(r, new LinearLayout.LayoutParams(-1, -2));
        both.addView(inside, new LinearLayout.LayoutParams(-1, -2));
        return both;
    }

    static void turn(View fold, boolean open) {
        fold.findViewWithTag("fold").setRotation(open ? -90f : 90f);
        fold.setStateDescription(open ? "Open" : "Closed");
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
        TextView v = Aurora.cardTitle(c, t);
        // on the same left edge as the page title and the cards
        v.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 8), Util.dp(c, Aurora.PAD_DP), Util.dp(c, 12));
        heading(v);
        return v;
    }

    public static View footer(Context c, Pal p, String t) {
        TextView v = Ui.text(c, t, 13f, p.text3, null);
        v.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 8), Util.dp(c, Aurora.PAD_DP), Util.dp(c, 4));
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
     * Rounded translucent container; dividers are added between children automatically.
     */
    public static final class Group extends LinearLayout {
        private final Pal pal;

        public Group(Context c, Pal p) {
            super(c);
            pal = p;
            setOrientation(VERTICAL);
            // Duskfall: a raised card (22dp corners, shadow stack, diagonal sheen) with hairlines
            // between its rows; not clipped to its outline, so its shadows show
            setBackground(Aurora.glass(c, Aurora.R_CARD));
            setPadding(0, Util.dp(c, 4), 0, Util.dp(c, 4));
            final float radius = Aurora.R_CARD;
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
            // "See all" puts the first few rows on the longer list, taken off the short one
            if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
            if (getChildCount() > 0) addView(divider(getContext(), pal, IN_DP));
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
        // Duskfall: 20dp gutters and 20dp between cards
        lp.leftMargin = Util.dp(c, Aurora.PAD_DP);
        lp.rightMargin = Util.dp(c, Aurora.PAD_DP);
        lp.bottomMargin = Util.dp(c, Aurora.GAP_DP);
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
            sw = new Ui.IosSwitch(c, on);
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
                    sayHold(host, i);
                }
            });
            addView(r, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    /** A setting with a few choices: its name over a row of them. */
    static LinearLayout segRow(Context c, Pal p, String label, String[] opts, int sel, Choice ch) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(Util.dp(c, IN_DP), Util.dp(c, 14), Util.dp(c, IN_DP), Util.dp(c, 6));
        r.addView(Ui.text(c, label, 15f, p.text, Fonts.jost(400)));
        Segmented sg = new Segmented(c, p, opts, sel, ch);
        sg.name = label;
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Util.dp(c, 2);
        r.addView(sg, lp);
        return r;
    }

    /**
     * The same on one line, its name before the choices, when they fit there at their full size;
     * with large text or a narrow screen they go under it as before.
     */
    static LinearLayout segLine(Context c, Pal p, String label, String why, String[] opts, int sel, Choice ch) {
        Paint m = new Paint();
        m.setTypeface(Fonts.jost(500));
        m.setTextSize(Ui.spPx(c, 15f, 40f));
        float widest = 0;
        for (String o : opts) widest = Math.max(widest, m.measureText(o));
        int name = Math.max(Util.dp(c, 92), Math.round(m.measureText(label)) + Util.dp(c, 12));
        float room = c.getResources().getDisplayMetrics().widthPixels - Util.dp(c, 2 * Aurora.PAD_DP + 2 * IN_DP - 8) - name;
        LinearLayout r;
        if (Ui.bigText(c) || (widest + Util.dp(c, 6)) * opts.length * 0.92f > room) {
            r = segRow(c, p, label, opts, sel, ch);
        } else {
            r = new LinearLayout(c);
            r.setOrientation(LinearLayout.VERTICAL);
            r.setPadding(Util.dp(c, IN_DP), 0, Util.dp(c, IN_DP - 8), 0);
            LinearLayout one = new LinearLayout(c);
            one.setGravity(Gravity.CENTER_VERTICAL);
            one.setMinimumHeight(Util.dp(c, Aurora.ROW_DP));
            TextView t = Ui.text(c, label, 15f, p.text, Fonts.jost(400));
            t.setPadding(0, 0, 0, Util.dp(c, 5)); // level with the choices, which sit above their underline
            one.addView(t, new LinearLayout.LayoutParams(name, -2));
            Segmented sg = new Segmented(c, p, opts, sel, ch);
            sg.name = label;
            one.addView(sg, new LinearLayout.LayoutParams(0, -2, 1f));
            r.addView(one, new LinearLayout.LayoutParams(-1, -2));
        }
        if (why != null) {
            explain(r, r, p, why);
            View t = r.getChildAt(r.getChildCount() - 1);
            ((LinearLayout.LayoutParams) t.getLayoutParams()).bottomMargin = Util.dp(c, 12);
            ((LinearLayout.LayoutParams) t.getLayoutParams()).rightMargin = Util.dp(c, 8);
        }
        return r;
    }

    /** iOS segmented control. */
    public static final class Segmented extends Adjustable {
        private final String[] labels;
        private int selected;
        private float anim; // fractional selected position
        private final Choice listener;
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
            // Duskfall: the underline slides to the choice, its length never changing; a quick
            // second tap retargets from wherever it is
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
        }

        @Override
        protected void onMeasure(int w, int h) {
            int width = MeasureSpec.getSize(w), height = Util.dp(getContext(), 48);
            textPx = fit(width);
            height = Math.max(height, Math.round(textPx * 1.25f + Util.dpf(getContext(), 29f)));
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

        /** Holding the choices reads what the setting does, as holding its name does. */
        private final Runnable hold = new Runnable() {
            @Override
            public void run() {
                View v = Segmented.this;
                for (int up = 0; up < 2 && v.getParent() instanceof View; up++) {
                    v = (View) v.getParent();
                    if (!v.isLongClickable()) continue;
                    held = v.performLongClick();
                    return;
                }
            }
        };
        private boolean held;

        @Override
        protected void onDetachedFromWindow() {
            removeCallbacks(hold);
            super.onDetachedFromWindow();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                held = false;
                postDelayed(hold, android.view.ViewConfiguration.getLongPressTimeout());
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                removeCallbacks(hold);
            }
            if (a == MotionEvent.ACTION_UP && !held) {
                int i = Util.clampi((int) (e.getX() / (getWidth() / (float) labels.length)), 0, labels.length - 1);
                if (i != selected) {
                    select(i);
                    Util.tick(this);
                    listener.onChoice(i);
                }
            }
            return true;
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
        @Override
        protected void onDraw(Canvas c) {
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

        private android.graphics.Shader fill;
        private float shX0 = -1, shX1 = -1;
        private final int min, max;
        private int value, startValue;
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
            setMeasuredDimension(MeasureSpec.getSize(w), Util.dp(getContext(), 44));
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
            float x0 = pad, x1 = getWidth() - pad;
            float t = (value - min) / (float) Math.max(1, max - min);
            float x = x0 + (x1 - x0) * t;
            // Duskfall: the original slider, a 6dp track filled with the gradient only before the white thumb
            float ah = Util.dpf(getContext(), 6f);
            if (fill == null || shX0 != x0 || shX1 != x1) {
                shX0 = x0;
                shX1 = x1;
                fill = Aurora.thick(x0, x1);
            }
            rf.set(x0, cy - ah / 2, x1, cy + ah / 2);
            Aurora.bar(getContext(), c, paint, rf, x, fill);
            Aurora.knob(getContext(), c, paint, x, cy);
        }
    }

    /** Title with a live value and a slider underneath. */
    public static LinearLayout sliderRow(Context c, Pal p, String title, int min, int max, int value, final String unit,
            final Slider.Listener l) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(Util.dp(c, IN_DP), Util.dp(c, 14), Util.dp(c, IN_DP), Util.dp(c, 6));
        LinearLayout top = new LinearLayout(c);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.addView(Ui.text(c, title, 15f, p.text, Fonts.jost(400)), new LinearLayout.LayoutParams(0, -2, 1f));
        final TextView val = Ui.text(c, value + unit, 15f, p.text2, null);
        val.setFontFeatureSettings("tnum");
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
        r.addView(sl, trackLp(c, 44));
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
