package app.personal.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** iOS-like page indicator. The first slot is the feed and is drawn as a small RSS glyph. */
public class PageDots extends View {
    private int count = 2;
    private float pos = 1f;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.RectF rf = new android.graphics.RectF();
    private Listener listener;
    private float downX, downY;

    public interface Listener {
        void onDotTapped(int index);
    }

    public PageDots(Context c) {
        super(c);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    public void setListener(Listener l) {
        listener = l;
    }

    private static final int MAX = 24;
    private final float[] cx = new float[MAX];
    private final float[] wd = new float[MAX];
    private float left, right;
    private float gradL = -1, gradR = -1;
    private boolean gradOn;
    private String gradSig;
    private android.graphics.Shader gradShader;

    private float dp(float v) {
        return Util.dpf(getContext(), v);
    }

    /**
     * Lays the indicator out from the real width of each item (the feed glyph, small dots and the
     * stretched capsule), with one constant gap between neighbours, and centres the whole group.
     * Items trade width as the pager moves, so the group stays put and no gap gets squeezed.
     */
    private void layout() {
        int n = Math.min(count, MAX);
        float dot = dp(5.2f), cap = dp(19f), feed = dp(12f), gap = dp(9f);
        float total = gap * Math.max(0, n - 1);
        for (int i = 0; i < n; i++) {
            float t = Util.clamp(1f - Math.abs(i - pos), 0f, 1f);
            // the feed slot grows like a capsule does, so the group's width never changes mid-swipe
            wd[i] = (i == 0 ? feed : dot) + (cap - dot) * t;
            total += wd[i];
        }
        float x = (getWidth() - total) / 2f;
        left = x;
        for (int i = 0; i < n; i++) {
            cx[i] = x + wd[i] / 2f;
            x += wd[i] + gap;
        }
        right = x - gap;
    }

    /** Tapping a dot goes to that page, as on iOS. Touches beside the dots fall through. */
    @Override
    public boolean onTouchEvent(android.view.MotionEvent e) {
        if (listener == null || getAlpha() < 0.5f) return false;
        float pad = dp(14f);
        switch (e.getActionMasked()) {
            case android.view.MotionEvent.ACTION_DOWN: {
                layout();
                if (e.getX() < left - pad || e.getX() > right + pad) return false;
                downX = e.getX();
                downY = e.getY();
                return true;
            }
            case android.view.MotionEvent.ACTION_UP: {
                int slop = android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop();
                if (Math.abs(e.getX() - downX) > slop || Math.abs(e.getY() - downY) > slop) return true;
                layout();
                int best = 0;
                for (int i = 1; i < Math.min(count, MAX); i++) {
                    if (Math.abs(cx[i] - e.getX()) < Math.abs(cx[best] - e.getX())) best = i;
                }
                Util.tick(this);
                listener.onDotTapped(best);
                return true;
            }
            default:
                return true;
        }
    }

    public void set(int count, float pos) {
        this.count = count;
        this.pos = pos;
        invalidate();
    }

    /** Spoken as "Feed" or "Page 2 of 3"; swiping up or down on it turns the page. */
    @Override
    public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo n) {
        super.onInitializeAccessibilityNodeInfo(n);
        int at = Util.clampi(Math.round(pos), 0, count - 1);
        n.setClassName(android.widget.SeekBar.class.getName());
        n.setContentDescription(at == 0 ? "Feed" : "Page " + at + " of " + (count - 1));
        if (at < count - 1) n.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
        if (at > 0) n.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
    }

    @Override
    public boolean performAccessibilityAction(int action, android.os.Bundle args) {
        int dir = action == android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? 1
                : action == android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD ? -1 : 0;
        int to = Math.round(pos) + dir;
        if (dir == 0 || listener == null || to < 0 || to >= count) return super.performAccessibilityAction(action, args);
        listener.onDotTapped(to);
        return true;
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Util.dp(getContext(), 20));
    }

    @Override
    protected void onDraw(Canvas c) {
        layout();
        float r = dp(2.6f);
        float cy = getHeight() / 2f;
        int accent = HomeActivity.I != null ? HomeActivity.I.pal.homeAccent : 0xFF7FE3EA;
        if (HomeActivity.I != null && (gradL != left || gradR != right || gradOn != Gfx.gradientOn() || !Tint.signature().equals(gradSig))) {
            gradSig = Tint.signature();
            gradL = left;
            gradR = right;
            gradOn = Gfx.gradientOn();
            Pal pal = HomeActivity.I.pal;
            // Duskfall: the current page's capsule is an active marker, so it takes the Duskfall gradient
            gradShader = Aurora.thick(left, right);
        }
        android.graphics.Shader grad = gradShader;
        for (int i = 0; i < Math.min(count, MAX); i++) {
            float t = Util.clamp(1f - Math.abs(i - pos), 0f, 1f);
            if (i == 0) {
                int col = Util.mix(0x88FFFFFF, accent, t);
                Glyphs.draw(c, Glyphs.RSS, cx[i], cy, dp(9f + 2f * t), col, false);
            } else {
                p.setStyle(Paint.Style.FILL);
                float half = wd[i] / 2f;
                rf.set(cx[i] - half, cy - r, cx[i] + half, cy + r);
                p.setColor(0x66FFFFFF);
                c.drawRoundRect(rf, r, r, p);
                if (t > 0f) {
                    // the gradient spans the whole group, so the capsule's colour slides as it moves
                    if (grad != null) {
                        p.setShader(grad);
                        p.setAlpha(Math.round(255 * t));
                    } else {
                        p.setColor(Util.withAlpha(accent, Math.round(255 * t)));
                    }
                    c.drawRoundRect(rf, r, r, p);
                    p.setShader(null);
                    p.setAlpha(255);
                }
            }
        }
    }
}
