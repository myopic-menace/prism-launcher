package app.personal.launcher;

import android.content.Context;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** iOS-style floating context menu anchored to a view. */
public class MenuOverlay extends FrameLayout {
    public static final class Entry {
        public final int glyph;
        public final String label;
        public final boolean destructive;
        public final Runnable action;
        public final boolean plain; // no trailing glyph (e.g. shortcut rows)
        /** A quieter second line (null: none). */
        String sub;
        /** One of the less used ones: they wait together under More at the end of the menu. */
        boolean rest;

        Entry rest() {
            rest = true;
            return this;
        }

        /** A second thing the row can do, from a glyph at its end (null: none), and what it says to a screen reader. */
        Runnable aside;
        String asideSays;
        int asideGlyph;
        /** The second thing takes only this row away, and the menu stays. */
        boolean asideStays;

        Entry aside(Runnable r, String says) {
            return aside(r, says, Glyphs.PLUS, false);
        }

        Entry aside(Runnable r, String says, int glyph, boolean stays) {
            aside = r;
            asideSays = says;
            asideGlyph = glyph;
            asideStays = stays;
            return this;
        }

        public Entry(int glyph, String label, boolean destructive, Runnable action) {
            this(glyph, label, destructive, action, false);
        }

        public Entry(int glyph, String label, boolean destructive, Runnable action, boolean plain) {
            this.glyph = glyph;
            this.label = label;
            this.destructive = destructive;
            this.action = action;
            this.plain = plain;
        }
    }

    public interface Dismiss {
        void onDismiss();
    }

    private final FrameLayout card;
    private final LinearLayout list;
    /** Opened above the icon: the card's foot stays put when a row goes. */
    private final boolean above;
    private final Dismiss dismissCb;
    private boolean gone;
    private final float pivotX, pivotY;
    private View focusView;
    private android.graphics.drawable.ColorDrawable dimBg;
    private android.animation.ValueAnimator dimAnim;

    /** @param anchor screen-space rect of the pressed view (relative to this overlay) */
    public MenuOverlay(Context c, Rect anchor, List<Entry> entries, Dismiss d) {
        super(c);
        final Pal pal = HomeActivity.I.pal;
        dismissCb = d;
        setClickable(true);
        card = new FrameLayout(c);
        list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(new GlassDrawable(Aurora.SHEET_FILL, Aurora.EDGE, Util.dpf(c, 1f), Util.dpf(c, Aurora.R_CARD))
                        .moonglass().frosted());
        // wide and tall enough for its longest label at the phone's text size
        int rowH = Util.dp(c, 48);
        float widest = 0;
        List<LinearLayout> rows = new ArrayList<LinearLayout>();
        for (int i = 0; i < entries.size(); i++) {
            final Entry e = entries.get(i);
            if (i > 0) list.addView(Rows.divider(c, pal, 18, 18));
            final LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Util.dp(c, 18), 0, Util.dp(c, 18), 0);
            TextView t = Ui.ellipsized(c, e.label, 16f, e.destructive ? pal.danger : pal.text, e.sub != null ? Ui.medium() : null, 1);
            float text = t.getPaint().measureText(e.label);
            if (e.sub != null) {
                LinearLayout two = new LinearLayout(c);
                two.setOrientation(LinearLayout.VERTICAL);
                two.addView(t);
                TextView u = Ui.ellipsized(c, e.sub, 14f, pal.text2, null, 2);
                two.addView(u);
                text = Math.max(text, u.getPaint().measureText(e.sub));
                two.setPadding(0, Util.dp(c, 9), 0, Util.dp(c, 9));
                row.setMinimumHeight(Util.dp(c, 60));
                row.addView(two, new LinearLayout.LayoutParams(0, -2, 1f));
            } else {
                rowH = Math.max(rowH, t.getLineHeight() + Util.dp(c, 18));
                row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
            }
            widest = Math.max(widest, text + (e.aside != null ? Util.dp(c, 40) : e.plain || e.glyph == 0 ? 0 : Util.dp(c, 36)));
            if (!e.plain && e.glyph != 0) {
                Ui.IconButton g = new Ui.IconButton(c, e.glyph, e.destructive ? pal.danger : pal.text, 20f);
                g.setClickable(false);
                LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(Util.dp(c, 24), Util.dp(c, 24));
                glp.leftMargin = Util.dp(c, 12);
                row.addView(g, glp);
            }
            if (e.aside != null) {
                Ui.IconButton more = new Ui.IconButton(c, e.asideGlyph, pal.text2, 20f);
                more.setContentDescription(e.asideSays);
                more.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (gone || row.getVisibility() != VISIBLE) return;
                        Util.tick(v);
                        if (e.asideStays) takeAway(row);
                        else hide(true);
                        e.aside.run();
                    }
                });
                // a finger's width, reaching to the menu's edge; it lines up with the glyphs below it
                row.setPadding(Util.dp(c, 18), 0, Util.dp(c, 6), 0);
                row.addView(more, new LinearLayout.LayoutParams(Util.dp(c, 48), -1));
            }
            row.setClickable(true);
            Rows.dim(row);
            row.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (gone) return; // a second tap while the menu closes
                    hide(true);
                    if (e.action != null) e.action.run();
                }
            });
            list.addView(row);
            rows.add(row);
        }
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).setLayoutParams(new LinearLayout.LayoutParams(-1, entries.get(i).sub != null ? -2 : rowH));
        }
        int cardW = Math.max(Util.dp(c, 238), Math.min((int) Math.ceil(widest) + Util.dp(c, 38),
                c.getResources().getDisplayMetrics().widthPixels - Util.dp(c, 28)));
        int screenW = c.getResources().getDisplayMetrics().widthPixels;
        int screenH = c.getResources().getDisplayMetrics().heightPixels;
        int margin = Util.dp(c, 14);
        int gap = Util.dp(c, 10);
        // a long menu at a large text size scrolls instead of running off the screen
        int top = HomeActivity.I.insetTop + margin;
        list.measure(MeasureSpec.makeMeasureSpec(cardW, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        int cardH = Math.min(list.getMeasuredHeight(), screenH - top - HomeActivity.I.insetBottom - margin);
        android.widget.ScrollView scroll = new android.widget.ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        scroll.addView(list, new FrameLayout.LayoutParams(-1, -2));
        card.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        int x = anchor.centerX() - cardW / 2;
        x = Util.clampi(x, margin, screenW - cardW - margin);
        int y;
        boolean below = anchor.bottom + gap + cardH + HomeActivity.I.insetBottom < screenH;
        if (below) y = anchor.bottom + gap;
        else y = Math.max(top, anchor.top - gap - cardH);
        above = !below;
        LayoutParams lp = new LayoutParams(cardW, cardH);
        lp.leftMargin = x;
        lp.topMargin = y;
        addView(card, lp);
        pivotX = Util.clamp(anchor.centerX() - x, 0, cardW);
        pivotY = below ? 0 : cardH;
        card.setPivotX(pivotX);
        card.setPivotY(pivotY);
        card.setScaleX(0.4f);
        card.setScaleY(0.4f);
        card.setAlpha(0f);
        // Moonglass: no overshoot; the menu floats open on the Float curve
        card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(Moon.PRESS_MS)
                .setInterpolator(Moon.FLOAT).start();
        animate().setDuration(0);
    }

    /** One row goes and the rest close up; the menu goes with its last row. */
    private void takeAway(View row) {
        int at = list.indexOfChild(row), full = list.getHeight();
        View line = list.getChildAt(at == 0 ? 1 : at - 1);
        if (line == null) {
            hide(true);
            return;
        }
        int off = row.getHeight() + line.getHeight();
        row.setVisibility(GONE);
        list.removeView(line);
        list.removeView(row);
        LayoutParams lp = (LayoutParams) card.getLayoutParams();
        int h = Math.min(lp.height, full - off);
        if (above) lp.topMargin += lp.height - h;
        lp.height = h;
        card.setLayoutParams(lp);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            hide(true);
        }
        return true;
    }

    /**
     * Dims everything behind the menu except the pressed item, which is redrawn on top (lifted),
     * so attention goes to the item and its actions.
     */
    public void focus(final android.graphics.Bitmap bmp, android.graphics.RectF dst) {
        focus(bmp, dst, 0f);
    }

    public void focus(final android.graphics.Bitmap bmp, android.graphics.RectF dst, final float radius) {
        if (bmp == null || dst == null) return;
        final android.graphics.RectF r = new android.graphics.RectF(dst);
        final android.graphics.Path clip = new android.graphics.Path();
        if (radius > 0) clip.addRoundRect(r, radius, radius, android.graphics.Path.Direction.CW);
        final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG
                | android.graphics.Paint.FILTER_BITMAP_FLAG);
        focusView = new View(getContext()) {
            @Override
            protected void onDraw(android.graphics.Canvas c) {
                if (radius > 0) {
                    c.save();
                    c.clipPath(clip);
                    c.drawBitmap(bmp, null, r, p);
                    c.restore();
                } else {
                    c.drawBitmap(bmp, null, r, p);
                }
            }
        };
        addView(focusView, 0, new LayoutParams(-1, -1));
        dimBg = new android.graphics.drawable.ColorDrawable(0x70000000);
        dimBg.setAlpha(0);
        setBackground(dimBg);
        animateDim(255, 220);
    }

    private void animateDim(int to, long ms) {
        if (dimBg == null) return;
        if (dimAnim != null) dimAnim.cancel();
        dimAnim = android.animation.ValueAnimator.ofInt(dimBg.getAlpha(), to);
        dimAnim.setDuration(ms);
        dimAnim.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(android.animation.ValueAnimator a) {
                dimBg.setAlpha((Integer) a.getAnimatedValue());
            }
        });
        dimAnim.start();
    }

    public void hide(boolean animate) {
        if (gone) return;
        gone = true;
        if (dismissCb != null) dismissCb.onDismiss();
        if (animate) {
            animateDim(0, 160);
            if (focusView != null) focusView.animate().alpha(0f).setDuration(160).start();
            card.animate().scaleX(0.6f).scaleY(0.6f).alpha(0f).setDuration(150).withEndAction(new Runnable() {
                @Override
                public void run() {
                    detach();
                }
            }).start();
        } else {
            detach();
        }
    }

    private void detach() {
        if (getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) getParent()).removeView(this);
    }

    public boolean isGone() {
        return gone;
    }

    public static List<Entry> list() {
        return new ArrayList<Entry>();
    }
}
