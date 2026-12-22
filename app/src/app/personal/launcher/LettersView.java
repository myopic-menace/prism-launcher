package app.personal.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.animation.PathInterpolator;

import java.util.Collections;
import java.util.List;

/**
 * The letters down the drawer's right side (5.3), shared by Letter Wave and the Wheel. Sliding a
 * finger along them picks a letter: it grows and moves in from the edge, and the letters near it
 * bend with it. Letters no app starts with are dim and are skipped. Names that start with anything
 * else share a # at the top, which is only there when something needs it.
 */
final class LettersView extends Rows.Adjustable {
    interface Listener {
        /** The finger (or a screen reader) chose this letter. */
        void onLetter(char c);

        /** The finger lifted. */
        void onLift();
    }

    private static final int N = 27; // # then A to Z
    private static final PathInterpolator EASE = new PathInterpolator(.3f, .05f, .15f, 1f);
    private static final int CHOSEN = 0xFFBAF8F0;

    /** The letter an app is under: A to Z, or # for a digit, a symbol or another script. */
    static char letterOf(String label) {
        String s = label == null ? "" : AppEntry.fold(label.trim());
        char c = s.isEmpty() ? '#' : Character.toUpperCase(s.charAt(0));
        return c >= 'A' && c <= 'Z' ? c : '#';
    }

    private final Listener listener;
    private final boolean[] used = new boolean[N];
    private boolean hash;
    private int sel = -1;
    private boolean down;
    // each letter's place now, and where its current move started
    private final float[] x = new float[N], y = new float[N], scale = new float[N], on = new float[N];
    private final float[] x0 = new float[N], y0 = new float[N], s0 = new float[N], o0 = new float[N];
    private ValueAnimator anim;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private float top, cell;
    private int areaTop, areaBottom;

    LettersView(Context c, Listener l) {
        super(c);
        listener = l;
        paint.setTypeface(Fonts.jost(500));
        paint.setTextAlign(Paint.Align.CENTER);
        java.util.Arrays.fill(scale, 1f);
    }

    /** The letters apps start with. */
    void setUsed(java.util.Set<Character> letters) {
        for (int i = 0; i < N; i++) used[i] = letters.contains(charAt(i));
        hash = used[0];
        measureCells();
        invalidate();
    }

    /** The part of the view the letters may fill (the rest sits under the search bar or the status bar). */
    void setArea(int topPx, int bottomPx) {
        if (areaTop == topPx && areaBottom == bottomPx) return;
        areaTop = topPx;
        areaBottom = bottomPx;
        measureCells();
        invalidate();
    }

    private void measureCells() {
        int n = count();
        float room = Math.max(1, areaBottom - areaTop);
        cell = Math.min(Util.dpf(getContext(), 26f), room / n);
        top = areaTop + (room - cell * n) / 2f;
    }

    private int first() {
        return hash ? 0 : 1;
    }

    private int count() {
        return N - first();
    }

    private static char charAt(int i) {
        return i == 0 ? '#' : (char) ('A' + i - 1);
    }

    private static int indexOf(char c) {
        return c == '#' ? 0 : c - 'A' + 1;
    }

    char chosen() {
        return sel < 0 ? 0 : charAt(sel);
    }

    boolean touching() {
        return down;
    }

    /** The nearest letter in use to slot {@code i}, or -1 when no app has any. */
    private int nearest(int i) {
        for (int d = 0; d < N; d++) {
            if (i - d >= first() && used[i - d]) return i - d;
            if (i + d < N && used[i + d]) return i + d;
        }
        return -1;
    }

    /** The letter in use nearest to the {@code i}th of the alphabet (for the first wave down the letters). */
    char nearAlphabet(int i) {
        int k = nearest(Math.min(N - 1, i + 1));
        return k < 0 ? 0 : charAt(k);
    }

    /** Bends the letters round this one; 0 lets them lie straight again. */
    void show(char c) {
        int i = c == 0 ? -1 : indexOf(c);
        if (i == sel) return;
        sel = i;
        float dp = Util.dpf(getContext(), 1f);
        final float[] tx = new float[N], ty = new float[N], ts = new float[N], to = new float[N];
        for (int k = 0; k < N; k++) {
            ts[k] = 1f;
            if (sel >= 0) {
                int d = k - sel;
                float b = (float) Math.exp(-d * d / 7.0);
                tx[k] = -25f * b * dp;
                ty[k] = d == 0 ? 0f : Math.signum(d) * 13f * (float) Math.exp(-Math.abs(d) / 3.0) * dp;
                ts[k] = d == 0 ? 2.9f : 1f + 0.5f * b;
                to[k] = d == 0 ? 1f : 0f;
            }
        }
        if (anim != null) anim.cancel();
        if (!Moon.motion() || !isShown()) {
            move(tx, ty, ts, to, 1f, x, y, scale, on);
            return;
        }
        System.arraycopy(x, 0, x0, 0, N);
        System.arraycopy(y, 0, y0, 0, N);
        System.arraycopy(scale, 0, s0, 0, N);
        System.arraycopy(on, 0, o0, 0, N);
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(300);
        anim.setInterpolator(EASE);
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                move(tx, ty, ts, to, (Float) a.getAnimatedValue(), x0, y0, s0, o0);
            }
        });
        anim.start();
    }

    private void move(float[] tx, float[] ty, float[] ts, float[] to, float f, float[] fx, float[] fy, float[] fs, float[] fo) {
        for (int k = 0; k < N; k++) {
            x[k] = fx[k] + (tx[k] - fx[k]) * f;
            y[k] = fy[k] + (ty[k] - fy[k]) * f;
            scale[k] = fs[k] + (ts[k] - fs[k]) * f;
            on[k] = fo[k] + (to[k] - fo[k]) * f;
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float dp = Util.dpf(getContext(), 1f);
        float cx = getWidth() - 26f * dp; // a 20 dp box, 16 dp in from the edge: clear of the back swipe
        float size = Math.min(12f * dp, cell * 0.62f);
        paint.setTextSize(size);
        float base = -(paint.ascent() + paint.descent()) / 2f;
        for (int pass = 0; pass < 2; pass++) { // the chosen letter goes over its neighbours
            for (int k = first(); k < N; k++) {
                if ((k == sel) != (pass == 1)) continue;
                paint.setColor(Util.mix(0xFFFFFFFF, CHOSEN, on[k]));
                paint.setAlpha(Math.round(255 * (used[k] ? 0.92f + 0.08f * on[k] : 0.5f)));
                c.save();
                c.translate(cx + x[k], top + (k - first() + 0.5f) * cell + y[k]);
                c.scale(scale[k], scale[k]);
                c.drawText(String.valueOf(charAt(k)), 0, base, paint);
                c.restore();
            }
        }
    }

    // ------------------------------------------------------------------ touch

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            if (e.getY() < areaTop - cell || e.getY() > areaBottom + cell || nearest(first()) < 0) return false;
            // claimed at once: Home would otherwise take a downward drag as closing the drawer
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            down = true;
            pick(e.getY());
            return true;
        }
        if (!down) return false;
        if (a == MotionEvent.ACTION_MOVE) pick(e.getY());
        else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            down = false;
            listener.onLift();
        }
        return true;
    }

    private void pick(float py) {
        int slot = first() + Util.clampi((int) Math.floor((py - top) / Math.max(1f, cell)), 0, count() - 1);
        int k = nearest(slot);
        if (k < 0 || k == sel) return;
        Haptics.letter(this);
        show(charAt(k));
        listener.onLetter(charAt(k));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        // Android honours only 200 dp of each edge; sliding up or down is told apart from a back swipe anyway
        int w = r - l, mid = Math.round(top + cell * count() / 2f), half = Util.dp(getContext(), 100);
        setSystemGestureExclusionRects(Collections.singletonList(new Rect(w - Util.dp(getContext(), 40), mid - half, w, mid + half)));
    }

    // ------------------------------------------------------------------ screen readers

    @Override
    CharSequence spokenName() {
        return "Letters";
    }

    @Override
    CharSequence spokenValue() {
        return sel < 0 ? "None chosen" : sel == 0 ? "Numbers and symbols" : String.valueOf(charAt(sel));
    }

    @Override
    boolean step(int dir) {
        for (int k = sel < 0 ? (dir > 0 ? first() - 1 : N) : sel; ; ) {
            k += dir;
            if (k < first() || k >= N) return false;
            if (!used[k]) continue;
            show(charAt(k));
            listener.onLetter(charAt(k));
            listener.onLift();
            return true;
        }
    }

    /** The letters a list of apps starts with. */
    static java.util.Set<Character> of(List<AppEntry> apps) {
        java.util.Set<Character> s = new java.util.HashSet<Character>();
        for (AppEntry e : apps) s.add(letterOf(e.label));
        return s;
    }
}
