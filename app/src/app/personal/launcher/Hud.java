package app.personal.launcher;

import android.content.Context;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The launcher's own toast: a small glass pill that floats above the dock, optionally with an
 * action such as Undo. Replaces system toasts while the launcher is on screen.
 */
final class Hud extends FrameLayout {
    private final LinearLayout pill;
    private final TextView msg, action;
    private Runnable onAction, onExpire;
    private boolean showing;
    private int bottomInset;
    private boolean overPane;
    private final android.view.accessibility.AccessibilityManager access;
    private String queued;
    private final Runnable timeout = new Runnable() {
        @Override
        public void run() {
            hide(true);
        }
    };

    Hud(Context c) {
        super(c);
        access = (android.view.accessibility.AccessibilityManager) c.getSystemService(Context.ACCESSIBILITY_SERVICE);
        setClipChildren(false);
        pill = new LinearLayout(c);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(Util.dp(c, 18), 0, Util.dp(c, 6), 0);
        // Duskfall toast: the raised surface with the sheet fill, full radius
        pill.setBackground(new GlassDrawable(Aurora.SHEET_FILL, Aurora.EDGE, Util.dpf(c, 1f), Util.dpf(c, 100f))
                .moonglass(Aurora.SHEET_FILL, Util.dpf(c, Aurora.INNER_DP)));
        pill.setElevation(Util.dpf(c, 10f));
        msg = Ui.ellipsized(c, "", 14.5f, Aurora.TEXT, Ui.medium(), 2);
        msg.setPadding(0, Util.dp(c, 12), Util.dp(c, 12), Util.dp(c, 12));
        // read aloud by a screen reader when it appears
        msg.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        pill.addView(msg, new LinearLayout.LayoutParams(0, -2, 1f));
        action = Ui.text(c, "", 14.5f, Aurora.ACCENT, Ui.semibold());
        action.setGravity(Gravity.CENTER);
        action.setPadding(Util.dp(c, 14), Util.dp(c, 12), Util.dp(c, 14), Util.dp(c, 12));
        Rows.dim(action);
        action.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Runnable a = onAction;
                onAction = null;
                onExpire = null;
                Util.tick(v);
                hide(true);
                if (a != null) a.run();
            }
        });
        pill.addView(action, new LinearLayout.LayoutParams(-2, -2));
        pill.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                hide(true);
            }
        });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        addView(pill, lp);
        pill.setVisibility(GONE);
    }

    /** Lets touches outside the pill fall through to the launcher. */
    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        return false;
    }

    void setInsets(int bottom) {
        bottomInset = bottom;
        place();
    }

    void setOverPane(boolean p) {
        if (overPane == p) return;
        overPane = p;
        place();
    }

    /** Clear of whatever sits at the bottom of the screen now: the dock and search pill, or the drawer's bar. */
    private void place() {
        Context c = getContext();
        HomeActivity a = HomeActivity.I;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) pill.getLayoutParams();
        int up = overPane || a == null || a.surface == null ? Util.dp(c, 28) : a.surface.toastClearance();
        if (lp.bottomMargin == bottomInset + up && lp.leftMargin == Util.dp(c, 20)) return;
        lp.bottomMargin = bottomInset + up;
        lp.leftMargin = Util.dp(c, 20);
        lp.rightMargin = Util.dp(c, 20);
        pill.setLayoutParams(lp);
    }

    /**
     * @param actionLabel null for a plain message
     * @param expire      runs when the message goes away without the action being used
     */
    void show(String text, String actionLabel, Runnable act, Runnable expire) {
        boolean hasAct = actionLabel != null && act != null;
        if (!hasAct && showing && onAction != null) {
            // don't let an unrelated message push an Undo off screen; show it right after
            queued = text;
            return;
        }
        // whatever was showing is now final
        Runnable prev = onExpire;
        onExpire = null;
        onAction = null;
        removeCallbacks(timeout);
        if (prev != null) prev.run();

        if (!showing) place();
        pill.setVisibility(VISIBLE);
        msg.setText(text);
        boolean hasAction = actionLabel != null && act != null;
        action.setVisibility(hasAction ? VISIBLE : GONE);
        action.setText(hasAction ? actionLabel : "");
        action.setTextColor(HomeActivity.I != null ? HomeActivity.I.pal.homeAccent : 0xFF7FE3EA);
        pill.setPadding(Util.dp(getContext(), 18), 0, Util.dp(getContext(), hasAction ? 6 : 18), 0);
        msg.setPadding(0, Util.dp(getContext(), 12), Util.dp(getContext(), hasAction ? 6 : 0), Util.dp(getContext(), 12));
        onAction = hasAction ? act : null;
        onExpire = expire;

        pill.animate().cancel();
        if (!showing) {
            pill.setAlpha(0f);
            // Moonglass toast: slides up 30dp and fades in, no scaling
            pill.setTranslationY(Util.dpf(getContext(), 30f));
            pill.setScaleX(1f);
            pill.setScaleY(1f);
        }
        showing = true;
        pill.setClickable(true);
        action.setClickable(true);
        pill.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setDuration(Moon.SLIDE_MS)
                .setInterpolator(Moon.FLOAT).start();
        int ms = hasAction ? 4500 : Math.min(4000, 1900 + text.length() * 25);
        // longer for anyone who asked Android for more time to read or act
        if (access != null) {
            ms = access.getRecommendedTimeoutMillis(ms, android.view.accessibility.AccessibilityManager.FLAG_CONTENT_TEXT
                    | (hasAction ? android.view.accessibility.AccessibilityManager.FLAG_CONTENT_CONTROLS : 0));
        }
        postDelayed(timeout, ms);
    }

    /** Ends the current message now, committing whatever it was offering to undo. */
    void commit() {
        if (onExpire != null || showing) hide(false);
    }

    void hide(boolean animate) {
        removeCallbacks(timeout);
        Runnable exp = onExpire;
        onExpire = null;
        onAction = null;
        if (exp != null) exp.run();
        if (!showing) return;
        showing = false;
        pill.setClickable(false);
        action.setClickable(false);
        pill.animate().cancel();
        if (queued != null) {
            final String q = queued;
            queued = null;
            if (animate) {
                postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        show(q, null, null, null);
                    }
                }, 200);
            }
        }
        if (!animate) {
            pill.setVisibility(GONE);
            return;
        }
        pill.animate().alpha(0f).translationY(Util.dpf(getContext(), 30f)).setDuration(250).setInterpolator(Moon.FLOAT)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (!showing) pill.setVisibility(GONE);
                    }
                }).start();
    }
}
