package app.personal.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * The Wheel (5.3): every app in one list that turns behind a glass box and always comes to rest
 * with an app in it. Names fade, shrink and lean away the further they are from the box. Only the
 * rows on screen exist; they are reused as the list turns.
 */
final class WheelView extends ViewGroup implements Choreographer.FrameCallback {
    interface Listener {
        void onApp(AppEntry e, AppIconView icon);

        void onAppMenu(AppEntry e, View row, AppIconView icon);

        /** The private space's own row was tapped. */
        void onPrivate();

        /** The row in the box changed as the list turned; {@code byLetters} when the letters turned it. */
        void onRow(int row, boolean byLetters);
    }

    static final float ROW_DP = 70f, BOX_DP = 76f;
    private static final int REACH = 7;
    /** How fast the list settles: about 75 ms for the letters and taps, longer after a flick. */
    private static final float QUICK_MS = 75f, FLING_MS = 300f;

    private final Listener listener;
    private final View box;
    private final int slop, rowH;
    private final List<AppEntry> apps = new ArrayList<AppEntry>();
    /** Apps, then (when there is a private space) its own row and its apps. */
    private int privateAt = -1;
    private String privateLabel;
    private final Row[] rows = new Row[2 * REACH + 1];
    private float pos;
    private float target;
    private float tau = QUICK_MS;
    private boolean gliding, byLetters;
    private long last;
    private int shownRow = -1;
    private int centre;

    WheelView(Context c, Listener l) {
        super(c);
        listener = l;
        rowH = Util.dp(c, ROW_DP);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        setClipChildren(false);
        setClipToPadding(false);
        box = new View(c);
        box.setBackground(Glass.panel(c));
        addView(box);
        for (int i = 0; i < rows.length; i++) {
            rows[i] = new Row(c);
            addView(rows[i]);
        }
    }

    /** {@code priv} is null when no private space shows; its apps follow its own row. */
    void setApps(List<AppEntry> main, String privLabel, List<AppEntry> priv) {
        apps.clear();
        apps.addAll(main);
        privateAt = -1;
        privateLabel = privLabel;
        if (privLabel != null) {
            privateAt = apps.size();
            apps.add(null);
            apps.addAll(priv);
        }
        for (Row r : rows) r.index = -1;
        pos = Util.clamp(pos, 0, Math.max(0, apps.size() - 1));
        target = Util.clamp(target, 0, Math.max(0, apps.size() - 1));
        if (!gliding) pos = Math.round(pos);
        shownRow = -1;
        place();
    }

    int count() {
        return apps.size();
    }

    /** The app at a row, or null for the private space's own row. */
    AppEntry at(int row) {
        return row < 0 || row >= apps.size() ? null : apps.get(row);
    }

    boolean isPrivateRow(int row) {
        return privateAt >= 0 && row >= privateAt;
    }

    int current() {
        return Math.round(pos);
    }

    /** The first app under a letter, or -1. */
    int firstOf(char letter) {
        int n = privateAt >= 0 ? privateAt : apps.size();
        for (int i = 0; i < n; i++) if (LettersView.letterOf(apps.get(i).label) == letter) return i;
        return -1;
    }

    int rowOf(AppEntry e) {
        int n = privateAt >= 0 ? privateAt : apps.size();
        for (int i = 0; i < n; i++) if (apps.get(i) == e) return i;
        return -1;
    }

    /** Where the box's middle sits, from the top of this view. */
    void setCentre(int y) {
        if (centre == y) return;
        centre = y;
        requestLayout();
    }

    void jump(int row) {
        stop();
        pos = target = Util.clamp(row, 0, Math.max(0, apps.size() - 1));
        byLetters = false;
        place();
    }

    /** Turns to a row, easing out. */
    void spin(int row, boolean letters) {
        if (apps.isEmpty()) return;
        glide(row, QUICK_MS, letters);
    }

    private void glide(float to, float ms, boolean letters) {
        target = Util.clamp(Math.round(to), 0, apps.size() - 1);
        tau = ms;
        byLetters = letters;
        if (!Moon.motion() || !isShown()) {
            stop();
            pos = target;
            place();
            return;
        }
        if (!gliding) {
            gliding = true;
            last = 0;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    private void stop() {
        gliding = false;
        Choreographer.getInstance().removeFrameCallback(this);
    }

    @Override
    public void doFrame(long nanos) {
        if (!gliding) return;
        float dt = last == 0 ? 16f : Math.min(50f, (nanos - last) / 1e6f);
        last = nanos;
        pos += (target - pos) * (1f - (float) Math.exp(-dt / tau));
        if (Math.abs(target - pos) < 0.003f) {
            pos = target;
            gliding = false;
            place();
            byLetters = false;
            return;
        }
        place();
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (gliding) {
            stop();
            pos = target;
        }
    }

    // ------------------------------------------------------------------ rows

    @Override
    protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
        setMeasuredDimension(w, h);
        box.measure(MeasureSpec.makeMeasureSpec(Math.max(0, w - Util.dp(getContext(), 14)), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Util.dp(getContext(), BOX_DP), MeasureSpec.EXACTLY));
        for (Row r : rows) r.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(rowH, MeasureSpec.EXACTLY));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int left = Util.dp(getContext(), 14), bh = box.getMeasuredHeight();
        box.layout(left, centre - bh / 2, left + box.getMeasuredWidth(), centre - bh / 2 + bh);
        for (Row v : rows) v.layout(0, centre - rowH / 2, r - l, centre - rowH / 2 + rowH);
        place();
    }

    /** Puts the rows round the box where the list stands now. */
    private void place() {
        int mid = Math.round(pos), h = getHeight();
        float dp = Util.dpf(getContext(), 1f);
        box.setVisibility(apps.isEmpty() ? INVISIBLE : VISIBLE);
        for (int i = mid - REACH; i <= mid + REACH; i++) {
            Row v = rows[((i % rows.length) + rows.length) % rows.length];
            float d = i - pos, a = Math.abs(d);
            float y = centre + d * rowH;
            // the list fades out toward the top of the screen and the search bar
            float edge = h <= 0 ? 0f : Math.min(Util.clamp((y - 40 * dp) / (150 * dp), 0f, 1f), Util.clamp((h - y - 20 * dp) / (130 * dp), 0f, 1f));
            float alpha = Math.max(0.16f, 1f - 0.21f * a) * edge;
            if (i < 0 || i >= apps.size() || alpha <= 0.01f) {
                if (v.getVisibility() != INVISIBLE) v.setVisibility(INVISIBLE);
                continue;
            }
            if (v.index != i) v.bind(i);
            if (v.getVisibility() != VISIBLE) v.setVisibility(VISIBLE);
            v.setAlpha(alpha);
            v.setPivotX(0f);
            v.setPivotY(rowH / 2f);
            float s = Math.max(0.62f, 1f - 0.085f * a);
            v.setScaleX(s);
            v.setScaleY(s);
            v.setTranslationX(Math.min(60f, 2.3f * d * d) * dp);
            v.setTranslationY(d * rowH);
            v.middle(a < 0.5f);
        }
        if (mid != shownRow && !apps.isEmpty()) {
            shownRow = mid;
            listener.onRow(mid, byLetters);
        }
    }

    /** One row: the app's drawing and its name. */
    final class Row extends ViewGroup {
        int index = -1;
        private final AppIconView icon;
        private final TextPaint heavy = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final TextPaint light = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private CharSequence nameHeavy = "", nameLight = "";
        private float fit = 1f;
        private String label = "";
        private boolean mid;
        private int forW = -1;

        Row(Context c) {
            super(c);
            setWillNotDraw(false);
            setClipChildren(false);
            float size = Math.min(Util.dpf(c, 31f) * Math.min(1.2f, c.getResources().getConfiguration().fontScale), Util.dpf(c, 37f));
            heavy.setTypeface(Fonts.jost(500));
            light.setTypeface(Fonts.jost(300));
            heavy.setTextSize(size);
            light.setTextSize(size);
            heavy.setColor(0xFFFFFFFF);
            light.setColor(0xFFFFFFFF);
            icon = new AppIconView(c);
            icon.setForm(IconStore.BARE);
            icon.setClickable(false);
            icon.setLongClickable(false);
            icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            addView(icon);
            setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (index != current() || gliding && index != Math.round(target)) {
                        spin(index, false);
                        return;
                    }
                    AppEntry e = at(index);
                    if (e != null) listener.onApp(e, icon);
                    else listener.onPrivate();
                }
            });
            setOnLongClickListener(new Ui.LongPress() {
                @Override
                public boolean onLongClick(View v) {
                    AppEntry e = at(index);
                    if (e == null) return false;
                    listener.onAppMenu(e, Row.this, icon);
                    return true;
                }
            });
        }

        void bind(int i) {
            index = i;
            AppEntry e = at(i);
            label = e == null ? privateLabel : e.label;
            icon.setVisibility(e == null ? INVISIBLE : VISIBLE);
            if (e != null && (icon.entry != e || !icon.current())) {
                icon.bind(e, false);
                // the drawing is 46 dp whatever the icon size setting, which is for Home and the grid
                icon.setArtScale(Util.dpf(getContext(), 46f) / (LauncherApp.I.icons.sizePx * IconStore.artFraction()));
            }
            setContentDescription(label);
            forW = -1;
            invalidate();
        }

        void middle(boolean m) {
            if (mid == m) return;
            mid = m;
            invalidate();
        }

        @Override
        protected void onMeasure(int ws, int hs) {
            setMeasuredDimension(MeasureSpec.getSize(ws), MeasureSpec.getSize(hs));
            int s = MeasureSpec.makeMeasureSpec(rowH, MeasureSpec.EXACTLY);
            icon.measure(s, s);
        }

        @Override
        protected void onLayout(boolean ch, int l, int t, int r, int b) {
            int cx = Util.dp(getContext(), 36 + 23); // the drawing starts 36 dp in and is 46 dp wide
            icon.layout(cx - rowH / 2, 0, cx - rowH / 2 + rowH, rowH);
        }

        @Override
        protected void onDraw(Canvas c) {
            float x = Util.dpf(getContext(), 36 + 46 + 20);
            if (forW != getWidth()) {
                forW = getWidth();
                float room = forW - x - Util.dpf(getContext(), 10f);
                // a name a little too long is drawn smaller; only a very long one is shortened
                fit = Util.clamp(room / Math.max(1f, Math.max(heavy.measureText(label), light.measureText(label))), 0.72f, 1f);
                nameHeavy = TextUtils.ellipsize(label, heavy, room / fit, TextUtils.TruncateAt.END);
                nameLight = TextUtils.ellipsize(label, light, room / fit, TextUtils.TruncateAt.END);
            }
            TextPaint p = mid ? heavy : light;
            CharSequence s = mid ? nameHeavy : nameLight;
            c.save();
            c.scale(fit, fit, x, getHeight() / 2f);
            c.drawText(s, 0, s.length(), x, getHeight() / 2f - (p.ascent() + p.descent()) / 2f, p);
            c.restore();
            if (at(index) == null && index >= 0) {
                Glyphs.draw(c, Glyphs.LOCK, Util.dpf(getContext(), 59f), getHeight() / 2f, Util.dpf(getContext(), 28f), 0xFFFFFFFF, false);
            }
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false; // the drawing and the name never overlap, so a faded row needs no layer of its own
        }
    }

    // ------------------------------------------------------------------ touch

    private float downY, downPos;
    private boolean dragging;
    private VelocityTracker vt;

    private void begin(MotionEvent e) {
        downY = e.getY();
        downPos = pos;
        if (vt == null) vt = VelocityTracker.obtain();
        else vt.clear();
        vt.addMovement(e);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            boolean moving = gliding && Math.abs(target - pos) > 0.3f;
            begin(e);
            dragging = moving; // a finger on a turning list catches it
            if (moving) stop();
            return moving;
        }
        if (vt != null) vt.addMovement(e);
        if (a == MotionEvent.ACTION_MOVE) return drags(e);
        return false;
    }

    /** Whether this has become a drag of the list. At the first app a pull down is left to close the drawer. */
    private boolean drags(MotionEvent e) {
        if (dragging) return true;
        float dy = e.getY() - downY;
        if (Math.abs(dy) < slop || dy > 0 && pos <= 0.01f) return false;
        dragging = true;
        stop();
        downY = e.getY();
        downPos = pos;
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (vt == null) begin(e);
                if (dragging && getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (vt != null) vt.addMovement(e);
                if (drags(e)) {
                    byLetters = false;
                    float p = downPos - (e.getY() - downY) / rowH, max = Math.max(0, apps.size() - 1);
                    // a little give past either end
                    if (p < 0) p = p * 0.35f;
                    if (p > max) p = max + (p - max) * 0.35f;
                    pos = Util.clamp(p, -0.9f, max + 0.9f);
                    place();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging && !apps.isEmpty()) {
                    float v = 0f;
                    if (vt != null && e.getActionMasked() == MotionEvent.ACTION_UP) {
                        vt.addMovement(e);
                        vt.computeCurrentVelocity(1); // pixels a millisecond
                        v = -vt.getYVelocity() / rowH;
                    }
                    // easing out from this speed carries it v * tau rows on: rest on the nearest one to there
                    boolean flick = Math.abs(v) * FLING_MS > 0.6f;
                    glide(pos + (flick ? v * FLING_MS : 0f), flick ? FLING_MS : 110f, false);
                }
                dragging = false;
                if (vt != null) {
                    vt.recycle();
                    vt = null;
                }
                return true;
            default:
                return true;
        }
    }

    /** At the first app, so a pull down can close the drawer. */
    boolean atTop() {
        return pos <= 0.01f && !dragging;
    }

    // ------------------------------------------------------------------ screen readers

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo n) {
        super.onInitializeAccessibilityNodeInfo(n);
        n.setClassName("android.widget.ListView");
        n.setScrollable(apps.size() > 1);
        if (current() < apps.size() - 1) n.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
        if (current() > 0) n.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
    }

    @Override
    public boolean performAccessibilityAction(int action, Bundle args) {
        int dir = action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? 1 : action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD ? -1 : 0;
        if (dir == 0) return super.performAccessibilityAction(action, args);
        int to = Util.clampi(current() + dir * 4, 0, Math.max(0, apps.size() - 1));
        if (to == current()) return false;
        spin(to, false);
        return true;
    }
}
