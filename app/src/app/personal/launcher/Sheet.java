package app.personal.launcher;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Duskfall sheets and dialogs (section 10). By default an anchored, full-width bottom sheet with a
 * handle (22dp top corners), for quick actions, editing and settings; it scrolls above the
 * keyboard and can be dragged down by its handle. {@link #centered} makes a centred dialog for
 * confirmations and destructive choices (14dp corners, no handle, no drag). Both sit over the
 * screen dimmed and blurred by 5dp, have no X button, close with Back or a tap outside, and keep
 * Cancel visible where they ask for something.
 */
public class Sheet extends Pane {
    private final View scrim;
    private final LinearLayout card;
    private final CappedScroll scroll;
    public final LinearLayout body;
    private final TextView titleView;

    private float downY, startTy;
    private boolean dragging;
    private VelocityTracker vt;
    private final int slop;
    private Spring settle;

    static final class CappedScroll extends ScrollView {
        CappedScroll(Context c) {
            super(c);
            setOverScrollMode(OVER_SCROLL_NEVER);
            setVerticalScrollBarEnabled(false);
        }

        @Override
        protected void onMeasure(int w, int h) {
            int max = (int) (getResources().getDisplayMetrics().heightPixels * 0.72f);
            int size = MeasureSpec.getSize(h);
            if (size == 0 || size > max) size = max;
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(size, MeasureSpec.AT_MOST));
        }
    }

    /** True for a centred dialog (a confirmation or a destructive choice). */
    private final boolean center;

    public Sheet(Context c, String title) {
        this(c, title, false);
    }

    /** A centred dialog: for confirmations, consequential decisions and destructive actions. */
    static Sheet centered(Context c, String title) {
        return new Sheet(c, title, true);
    }

    Sheet(Context c, String title, boolean center) {
        super(c, SHEET);
        this.center = center;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        scrim = new View(c);
        scrim.setBackgroundColor(pal.disc ? pal.scrim : 0x66000000);
        scrim.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
        addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        float r = Util.dpf(c, center ? Aurora.R_CARD : Aurora.R_SHEET);
        if (pal.night) {
            // Duskfall: the raised surface with the sheet's dense fill, square at the bottom edge
            if (pal.disc) card.setBackground(Aurora.panel(c, r, !center));
            else card.setBackground(new GlassDrawable(0xF0161A22, pal.cardStroke, Util.dpf(c, 0.8f), r).frosted().squareBottom());
        } else {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(pal.surface);
            bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
            bg.setStroke(Math.max(1, Util.dp(c, 0.7f)), pal.cardStroke);
            card.setBackground(bg);
        }
        card.setClickable(true);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(-1, -2, center ? Gravity.CENTER : Gravity.BOTTOM);
        if (center) {
            clp.leftMargin = clp.rightMargin = Util.dp(c, Aurora.PAD_DP + 4);
            card.setPadding(0, Util.dp(c, 10), 0, Util.dp(c, 12));
        }
        addView(card, clp);

        View grab = new View(c);
        grab.setBackground(Gfx.pill(c, Util.withAlpha(pal.text, pal.disc ? 0x66 : 0x33)));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(Util.dp(c, pal.disc ? 44 : 36), Util.dp(c, 5));
        glp.gravity = Gravity.CENTER_HORIZONTAL;
        glp.topMargin = Util.dp(c, 10);
        grab.setContentDescription("Drag down to close");
        if (!center) card.addView(grab, glp);

        if (pal.disc) {
            // Duskfall: the sheet's title as a card heading (Jost 500, capitals, tracked 0.16em)
            titleView = Aurora.heading(c, title == null ? "" : title);
        } else {
            titleView = Ui.text(c, title == null ? "" : title, 17f, pal.text, Ui.semibold());
        }
        titleView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = Util.dp(c, 14);
        tlp.bottomMargin = Util.dp(c, 8);
        card.addView(titleView, tlp);
        titleView.setVisibility(title == null ? GONE : VISIBLE);

        scroll = new CappedScroll(c);
        body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body, new FrameLayout.LayoutParams(-1, -2));
        card.addView(scroll, new LinearLayout.LayoutParams(-1, -2));
        if (!center) card.setPadding(0, 0, 0, Util.dp(c, 12));
        setVisibility(INVISIBLE);
    }

    /** The layer under this sheet, blurred while it is open so the glass reads as frosted. */
    private View frosted;

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!pal.disc || !(getParent() instanceof android.view.ViewGroup)) return;
        android.view.ViewGroup layer = (android.view.ViewGroup) getParent();
        int i = layer.indexOfChild(this);
        View under = i > 0 ? layer.getChildAt(i - 1) : null;
        if (under == null) return;
        // Duskfall: the screen under a sheet or dialog is dimmed and blurred by 5dp
        float r = Util.dpf(getContext(), 5f);
        under.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(r, r, android.graphics.Shader.TileMode.CLAMP));
        frosted = under;
    }

    @Override
    protected void onDetachedFromWindow() {
        if (frosted != null) {
            frosted.setRenderEffect(null);
            frosted = null;
        }
        super.onDetachedFromWindow();
    }

    public Sheet row(int glyph, String title, String sub, boolean destructive, final Runnable action) {
        LinearLayout r = Rows.row(getContext(), pal, glyph, title, sub, destructive);
        r.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
                if (action != null) action.run();
            }
        });
        body.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return this;
    }

    public Sheet add(View v) {
        body.addView(v);
        return this;
    }

    public void show() {
        HomeActivity.I.pushPane(this);
    }

    @Override
    protected void applyInsets() {
        if (center) {
            // a dialog stays clear of the keyboard and the system bars
            setPadding(insetLeft, insetTop, insetRight, Math.max(insetBottom, insetIme));
            return;
        }
        card.setPadding(insetLeft, 0, insetRight, Math.max(insetBottom, insetIme) + Util.dp(getContext(), 12));
    }

    @Override
    protected void setShowProgress(float p) {
        scrim.setAlpha(Util.clamp(p, 0f, 1f));
        if (center) {
            // a dialog fades in and rises the last 24dp; with less motion it is simply there
            card.setAlpha(Util.clamp(p, 0f, 1f));
            card.setTranslationY((1f - p) * Util.dpf(getContext(), Moon.RISE_DP));
            return;
        }
        card.setTranslationY((1f - p) * (card.getHeight() > 0 ? card.getHeight() : getHeight()));
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downY = e.getRawY();
                dragging = false;
                if (settle != null) settle.cancel();
                startTy = card.getTranslationY();
                break;
            case MotionEvent.ACTION_MOVE:
                if (!center && !dragging && inCard(e) && e.getRawY() - downY > slop && scroll.getScrollY() == 0) {
                    dragging = true;
                    downY = e.getRawY() - 0;
                    vt = VelocityTracker.obtain();
                    return true;
                }
                break;
            default:
                break;
        }
        return false;
    }

    private boolean inCard(MotionEvent e) {
        return e.getY() >= card.getTop() + card.getTranslationY();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (vt != null) vt.addMovement(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                if (dragging) {
                    float dy = Math.max(0f, e.getRawY() - downY);
                    card.setTranslationY(startTy + dy);
                    scrim.setAlpha(1f - Util.clamp(dy / Math.max(1, card.getHeight()), 0f, 1f));
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    float vy = 0;
                    if (vt != null) {
                        vt.computeCurrentVelocity(1000);
                        vy = vt.getYVelocity();
                    }
                    float ty = card.getTranslationY();
                    boolean close = e.getActionMasked() == MotionEvent.ACTION_UP
                            && (vy > 900 || ty > card.getHeight() * 0.35f);
                    if (vt != null) {
                        vt.recycle();
                        vt = null;
                    }
                    dragging = false;
                    if (close) {
                        syncShown(Util.clamp(1f - ty / Math.max(1f, card.getHeight()), 0f, 1f));
                        dismiss();
                    } else {
                        final float h = Math.max(1, card.getHeight());
                        settle = new Spring(0.38f, 1f, new Spring.Adapter() {
                            @Override
                            public void onValue(float v) {
                                card.setTranslationY(v);
                                scrim.setAlpha(1f - Util.clamp(v / h, 0f, 1f));
                            }
                        });
                        settle.start(ty, 0f, vy);
                    }
                }
                return true;
            default:
                return true;
        }
    }
}
