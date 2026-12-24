package app.personal.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Smart Stack: several widgets in one spot. Swipe up or down to flip through them; with Smart
 * Rotate on, the stack turns to what's new when you come back to Home.
 *
 * A widget with a list of its own (a calendar's agenda) keeps the swipe while its list can still
 * move that way; the stack flips once the list is at its end. A swipe that starts on the right
 * edge, where the dots are, always flips the stack.
 */
final class StackView extends FrameLayout {
    private final HomeSurface s;
    final HomeItem stack;
    private final List<View> pages = new ArrayList<View>();
    private String signature = null;
    /** The stack's own shadow; its cards are cut off at its edge, so they can't cast one. */
    private final Raised shadow;
    private final android.graphics.Path window = new android.graphics.Path();
    private float pos;
    private final Spring spring;
    private final int slop;
    private float downX, downY, startPos;
    private boolean dragging, fired;
    /** This gesture went to the widget's own list; the stack stays out of it. */
    private boolean yielded;
    /** The touch began on the right-edge strip, which always belongs to the stack. */
    private boolean grip;
    private final int[] loc = new int[2];
    private VelocityTracker vt;
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float dotsAlpha;
    private long seenUnread = -1;
    private final Runnable fire = new Runnable() {
        @Override
        public void run() {
            fired = true;
            performLongClick();
        }
    };
    private final Runnable fadeDots = new Runnable() {
        @Override
        public void run() {
            animateDots(0f);
        }
    };

    StackView(Context c, HomeSurface surface, HomeItem it) {
        super(c);
        s = surface;
        stack = it;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        setWillNotDraw(false);
        shadow = Raised.shadow(c, Aurora.R_CARD);
        setBackground(shadow);
        spring = new Spring(0.38f, 0.86f, new Spring.Listener() {
            @Override
            public void onValue(float v) {
                setPos(v);
            }

            @Override
            public void onEnd() {
                settled();
            }
        });
        sync();
    }

    private static String sig(HomeItem it) {
        StringBuilder b = new StringBuilder();
        for (HomeItem k : it.kids) b.append(k.type).append(':').append(k.widgetId).append(':').append(k.provider).append(';');
        return b.toString();
    }

    /** Makes the hosted widgets again at the next {@link #sync}: all of them, or only the tiles standing in for a lost one. */
    void renew(boolean all) {
        for (View v : pages) {
            if (!(v.getTag() instanceof String) || !((String) v.getTag()).startsWith(HomeItem.WIDGET + ":")) continue;
            if (!all && v instanceof android.appwidget.AppWidgetHostView) continue;
            v.setTag(null);
            signature = null;
        }
    }

    /** Rebuilds the pages when the stack's contents changed. */
    void sync() {
        String now = sig(stack);
        if (now.equals(signature)) return;
        signature = now;
        // keep the views of cards that are still there (a widget's view is costly to recreate,
        // and a feed card would reload); make only the new ones
        java.util.Map<String, View> old = new java.util.HashMap<String, View>();
        for (View v : pages) if (v.getTag() instanceof String) old.put((String) v.getTag(), v);
        pages.clear();
        Context c = getContext();
        for (HomeItem k : stack.kids) {
            String key = k.type + ":" + k.widgetId + ":" + k.provider;
            View v = old.remove(key);
            if (v == null) {
                v = k.type == HomeItem.WIDGET ? HomeActivity.I.makeStackedWidgetView(k) : PrismCards.make(c, k);
                v.setTag(key);
                addView(v, new FrameLayout.LayoutParams(-1, -1));
            }
            pages.add(v);
        }
        for (View v : old.values()) removeView(v);
        for (int i = getChildCount() - 1; i >= 0; i--) {
            View v = getChildAt(i);
            if (!pages.contains(v)) removeView(v);
        }
        if (pages.isEmpty()) {
            View empty = Ui.text(c, "Empty stack. Touch and hold to add widgets.", 13f, 0xB3C9D1E0, null);
            ((android.widget.TextView) empty).setGravity(android.view.Gravity.CENTER);
            empty.setBackground(PrismCards.glass(c));
            pages.add(empty);
            addView(empty, new FrameLayout.LayoutParams(-1, -1));
        }
        stack.stackIndex = Util.clampi(stack.stackIndex, 0, pages.size() - 1);
        setPos(stack.stackIndex);
    }

    int current() {
        return Util.clampi(Math.round(pos), 0, Math.max(0, pages.size() - 1));
    }

    private void setPos(float p) {
        pos = p;
        int h = Math.max(1, getHeight());
        for (int i = 0; i < pages.size(); i++) {
            View v = pages.get(i);
            float d = i - p;
            boolean vis = Math.abs(d) < 0.999f;
            v.setVisibility(vis ? VISIBLE : INVISIBLE);
            if (!vis) continue;
            float ad = Math.abs(d);
            v.setTranslationY(d * h);
            float sc = 1f - 0.08f * ad;
            v.setScaleX(sc);
            v.setScaleY(sc);
            v.setAlpha(1f - 0.45f * ad);
        }
        Glass.moved(false);
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        float r = Util.dpf(getContext(), Aurora.R_CARD);
        window.reset();
        window.addRoundRect(0, 0, w, h, r, r, android.graphics.Path.Direction.CW);
        setPos(pos);
    }

    private void settled() {
        int i = current();
        if (i != stack.stackIndex) {
            if (isFeed(stack.stackIndex)) noteSeen(); // what came in while the feed was showing is seen too
            stack.stackIndex = i;
            s.model.saveQuiet();
        }
        if (isFeed(i)) noteSeen();
        removeCallbacks(fadeDots);
        postDelayed(fadeDots, 900);
    }

    private boolean isFeed(int i) {
        return i >= 0 && i < stack.kids.size() && PrismCards.FEED.equals(stack.kids.get(i).provider);
    }

    void showPage(int i, boolean animate) {
        i = Util.clampi(i, 0, Math.max(0, pages.size() - 1));
        if (!animate) {
            spring.cancel();
            setPos(i);
            settled();
            return;
        }
        animateDots(1f);
        spring.start(pos, i, 0f);
    }

    // ------------------------------------------------------------- smart rotate

    private void noteSeen() {
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                final long n = LauncherApp.I.feedDb.newestArticleId();
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        seenUnread = n;
                    }
                });
            }
        });
    }

    /**
     * Back on Home: turn to a note you just added to from search, or to the feed when new
     * articles have come in since you last saw it there.
     */
    void smartRotate() {
        if (!stack.smartRotate || pages.size() < 2 || dragging) return;
        if (Notes.lastTouched != null && System.currentTimeMillis() - Notes.lastTouchedAt < 90000L) {
            for (int i = 0; i < stack.kids.size(); i++) {
                if (Notes.lastTouched.equals(Notes.idOf(stack.kids.get(i).provider))) {
                    // turn once, then let you swipe away
                    Notes.lastTouched = null;
                    if (i != current()) rotateLater(i);
                    return;
                }
            }
        }
        int feed = -1;
        for (int i = 0; i < stack.kids.size(); i++) if (isFeed(i)) feed = i;
        if (feed < 0) return;
        if (feed == current()) {
            noteSeen(); // its newest articles are in front of you now
            return;
        }
        final int target = feed;
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                final long n = LauncherApp.I.feedDb.newestArticleId();
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (seenUnread < 0) {
                            seenUnread = n;
                            return;
                        }
                        if (n > seenUnread) rotateLater(target);
                    }
                });
            }
        });
    }

    private void rotateLater(final int i) {
        postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!dragging) showPage(i, true);
            }
        }, 450);
    }

    // ------------------------------------------------------------- indicator

    private android.animation.ValueAnimator dotsAnim;

    private void animateDots(float to) {
        if (dotsAnim != null) dotsAnim.cancel();
        dotsAnim = android.animation.ValueAnimator.ofFloat(dotsAlpha, to);
        dotsAnim.setDuration(to > dotsAlpha ? 120 : 360);
        dotsAnim.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(android.animation.ValueAnimator a) {
                dotsAlpha = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        dotsAnim.start();
    }

    @Override
    public void draw(Canvas c) {
        // the clocks stand on the wallpaper with no card, so the shadow comes and goes with the cards
        float s = 0f;
        for (int i = 0; i < pages.size(); i++) {
            if (pages.get(i).getBackground() instanceof Raised) s += Math.max(0f, 1f - Math.abs(i - pos));
        }
        shadow.shade(Math.min(1f, s));
        super.draw(c);
    }

    @Override
    protected void dispatchDraw(Canvas c) {
        c.save();
        c.clipPath(window);
        super.dispatchDraw(c);
        c.restore();
        int n = pages.size();
        if (n < 2 || dotsAlpha <= 0.01f) return;
        float r = Util.dpf(getContext(), 2.6f), gap = Util.dpf(getContext(), 9f);
        float x = getWidth() - Util.dpf(getContext(), 9f);
        float y0 = getHeight() / 2f - gap * (n - 1) / 2f;
        for (int i = 0; i < n; i++) {
            float t = Util.clamp(1f - Math.abs(i - pos), 0f, 1f);
            dot.setColor(Util.mix(0x66FFFFFF, 0xFFFFFFFF, t));
            dot.setAlpha(Math.round(dot.getAlpha() * dotsAlpha));
            c.drawCircle(x, y0 + gap * i, r * (1f + 0.3f * t), dot);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        spring.cancel();
        removeCallbacks(fire);
        removeCallbacks(fadeDots);
        if (dotsAnim != null) dotsAnim.cancel();
        if (vt != null) {
            vt.recycle();
            vt = null;
        }
    }

    // ------------------------------------------------------------- touch

    private final Finger finger = new Finger();

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        finger.track(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                fired = false;
                removeCallbacks(fire);
                postDelayed(fire, ViewConfiguration.getLongPressTimeout());
                break;
            case MotionEvent.ACTION_MOVE:
                if (!fired && Math.hypot(finger.x(e) - downX, finger.y(e) - downY) > slop) removeCallbacks(fire);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(fire);
                break;
            default:
                break;
        }
        return super.dispatchTouchEvent(e);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = finger.x(e);
                downY = finger.y(e);
                dragging = false;
                yielded = false;
                grip = pages.size() > 1 && e.getX() > getWidth() - Util.dpf(getContext(), 30f);
                if (grip) {
                    removeCallbacks(fadeDots);
                    animateDots(1f);
                }
                if (vt != null) vt.recycle();
                vt = VelocityTracker.obtain();
                vt.addMovement(e);
                return false;
            case MotionEvent.ACTION_MOVE: {
                if (vt != null) vt.addMovement(e);
                if (fired) return true;
                if (yielded) return false;
                float dx = finger.x(e) - downX, dy = finger.y(e) - downY;
                if (Math.abs(dy) > slop && Math.abs(dy) > Math.abs(dx) * 1.2f) {
                    // finger up means the list moves on (direction 1); finger down, back (-1)
                    if (!grip && scrollsUnder(pages.get(current()), downX, downY, dy < 0 ? 1 : -1)) {
                        yielded = true;
                        return false;
                    }
                    if (pages.size() > 1) {
                        beginDrag(finger.y(e));
                        return true;
                    }
                }
                return false;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (grip && !dragging) postDelayed(fadeDots, 900);
                return fired;
            default:
                return fired;
        }
    }

    /**
     * Whether something under the touch, inside this card, can still scroll vertically in the
     * given direction (a widget's list or grid, a card's own scroller).
     */
    private boolean scrollsUnder(View v, float rawX, float rawY, int dir) {
        if (v == null || v.getVisibility() != VISIBLE) return false;
        v.getLocationOnScreen(loc);
        float w = v.getWidth() * v.getScaleX(), h = v.getHeight() * v.getScaleY();
        if (rawX < loc[0] || rawY < loc[1] || rawX > loc[0] + w || rawY > loc[1] + h) return false;
        if (v.canScrollVertically(dir)) return true;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = g.getChildCount() - 1; i >= 0; i--) {
                if (scrollsUnder(g.getChildAt(i), rawX, rawY, dir)) return true;
            }
        }
        return false;
    }

    /** Where the finger was when the drag took over, so the card doesn't jump by the touch slop. */
    private float dragY;

    private void beginDrag(float y) {
        dragY = y;
        dragging = true;
        removeCallbacks(fire);
        spring.cancel();
        startPos = pos;
        removeCallbacks(fadeDots);
        animateDots(1f);
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (vt != null && e.getActionMasked() != MotionEvent.ACTION_DOWN) vt.addMovement(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = finger.x(e);
                downY = finger.y(e);
                if (vt != null) vt.recycle();
                vt = VelocityTracker.obtain();
                vt.addMovement(e);
                return true;
            case MotionEvent.ACTION_MOVE: {
                if (!dragging) {
                    float dx = finger.x(e) - downX, dy = finger.y(e) - downY;
                    if (pages.size() > 1 && Math.abs(dy) > slop && Math.abs(dy) > Math.abs(dx) * 1.2f) beginDrag(finger.y(e));
                    else return true;
                }
                float p = startPos - (finger.y(e) - dragY) / Math.max(1, getHeight());
                float max = pages.size() - 1;
                if (p < 0) p *= 0.3f;
                else if (p > max) p = max + (p - max) * 0.3f;
                setPos(p);
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    dragging = false;
                    float v = 0;
                    if (vt != null) {
                        vt.computeCurrentVelocity(1000);
                        v = -vt.getYVelocity() / Math.max(1, getHeight());
                    }
                    int base = Math.round(startPos);
                    int t = Math.round(pos + v * 0.15f);
                    t = Util.clampi(t, base - 1, base + 1);
                    t = Util.clampi(t, 0, pages.size() - 1);
                    if (t != base) Util.tick(this);
                    spring.start(pos, t, v);
                }
                if (vt != null) {
                    vt.recycle();
                    vt = null;
                }
                return true;
            default:
                return true;
        }
    }

    @Override
    public void requestDisallowInterceptTouchEvent(boolean disallow) {
        // widgets inside a stack don't get to keep the vertical swipe from the stack
        if (getParent() != null && disallow) getParent().requestDisallowInterceptTouchEvent(true);
    }
}
