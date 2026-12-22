package app.personal.launcher;

import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Drag-handle frame around a widget; handles snap to the home grid. */
final class ResizeOverlay extends View {
    private static final int L = 0, T = 1, R = 2, B = 3;

    private final HomeSurface s;
    private final CellLayout layout;
    private final HomeItem it;
    private final int page;
    private final boolean allowH, allowV;
    private final int minSx, minSy, maxSx, maxSy;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] a = new int[2], b = new int[2];
    private int handle = -1;
    private final float grab, hr;

    ResizeOverlay(Context c, HomeSurface s, CellLayout layout, HomeItem it, AppWidgetProviderInfo info) {
        super(c);
        this.s = s;
        this.layout = layout;
        this.it = it;
        this.page = it.page;
        int mode = info != null ? info.resizeMode : AppWidgetProviderInfo.RESIZE_BOTH;
        allowH = (mode & AppWidgetProviderInfo.RESIZE_HORIZONTAL) != 0;
        allowV = (mode & AppWidgetProviderInfo.RESIZE_VERTICAL) != 0;
        int cw = Math.max(1, layout.cellW()), ch = Math.max(1, layout.cellH());
        int cols = layout.cols, rows = layout.rows;
        int mnx = 1, mny = 1, mxx = cols, mxy = rows;
        if (info != null) {
            if (info.minResizeWidth > 0) mnx = Util.clampi((int) Math.ceil(info.minResizeWidth / (float) cw), 1, cols);
            if (info.minResizeHeight > 0) mny = Util.clampi((int) Math.ceil(info.minResizeHeight / (float) ch), 1, rows);
            if (info.maxResizeWidth > 0) mxx = Util.clampi(info.maxResizeWidth / cw, 1, cols);
            if (info.maxResizeHeight > 0) mxy = Util.clampi(info.maxResizeHeight / ch, 1, rows);
        }
        // never lock the widget out of its current size
        minSx = Math.min(mnx, it.sx);
        minSy = Math.min(mny, it.sy);
        maxSx = Math.max(mxx, it.sx);
        maxSy = Math.max(mxy, it.sy);
        grab = Util.dpf(c, 34f);
        hr = Util.dpf(c, 9f);
        handleShadow = new BlurMaskFilter(hr * 0.5f, BlurMaskFilter.Blur.NORMAL);
        savedCx = it.cx;
        savedCy = it.cy;
        savedSx = it.sx;
        savedSy = it.sy;
    }

    /** Placement last saved; a tap on a handle without resizing saves nothing (and keeps a pending Undo). */
    private int savedCx, savedCy, savedSx, savedSy;

    void commit() {
        if (it.cx == savedCx && it.cy == savedCy && it.sx == savedSx && it.sy == savedSy) return;
        savedCx = it.cx;
        savedCy = it.cy;
        savedSx = it.sx;
        savedSy = it.sy;
        s.model.save();
    }

    private final BlurMaskFilter handleShadow;
    private final RectF frame = new RectF();

    boolean canResize() {
        return allowH || allowV;
    }

    private RectF rect() {
        getLocationOnScreen(a);
        layout.getLocationOnScreen(b);
        float ox = b[0] - a[0] + layout.getPaddingLeft(), oy = b[1] - a[1] + layout.getPaddingTop();
        int cw = layout.cellW(), ch = layout.cellH();
        float inset = Util.dp(getContext(), CellLayout.INSET_DP);
        frame.set(ox + it.cx * cw + inset, oy + it.cy * ch + inset,
                ox + (it.cx + it.sx) * cw - inset, oy + (it.cy + it.sy) * ch - inset);
        return frame;
    }

    private float[] handleXY(RectF r, int h) {
        switch (h) {
            case L:
                return new float[]{r.left, r.centerY()};
            case T:
                return new float[]{r.centerX(), r.top};
            case R:
                return new float[]{r.right, r.centerY()};
            default:
                return new float[]{r.centerX(), r.bottom};
        }
    }

    private boolean enabled(int h) {
        return (h == L || h == R) ? allowH : allowV;
    }

    @Override
    protected void onDraw(Canvas c) {
        RectF r = rect();
        float rad = Util.dpf(getContext(), Aurora.R_CARD);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Util.dpf(getContext(), 2f));
        paint.setColor(0xF2FFFFFF);
        paint.setMaskFilter(null);
        c.drawRoundRect(r, rad, rad, paint);
        for (int h = 0; h < 4; h++) {
            if (!enabled(h)) continue;
            float[] p = handleXY(r, h);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x55000000);
            paint.setMaskFilter(handleShadow);
            c.drawCircle(p[0], p[1] + hr * 0.2f, hr * 1.1f, paint);
            paint.setMaskFilter(null);
            paint.setColor(0xFFFFFFFF);
            c.drawCircle(p[0], p[1], hr * (h == handle ? 1.25f : 1f), paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                RectF r = rect();
                handle = -1;
                float best = grab;
                for (int h = 0; h < 4; h++) {
                    if (!enabled(h)) continue;
                    float[] p = handleXY(r, h);
                    float d = (float) Math.hypot(p[0] - x, p[1] - y);
                    if (d < best) {
                        best = d;
                        handle = h;
                    }
                }
                if (handle >= 0) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                    Util.tick(this);
                    invalidate();
                } else {
                    RectF grown = new RectF(r);
                    grown.inset(-Util.dpf(getContext(), 14f), -Util.dpf(getContext(), 14f));
                    if (!grown.contains(x, y)) s.closeResize();
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE:
                if (handle >= 0) drag(x, y);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                handle = -1;
                commit();
                invalidate();
                return true;
            default:
                return true;
        }
    }

    private void drag(float x, float y) {
        getLocationOnScreen(a);
        layout.getLocationOnScreen(b);
        float ox = b[0] - a[0] + layout.getPaddingLeft(), oy = b[1] - a[1] + layout.getPaddingTop();
        int cw = Math.max(1, layout.cellW()), ch = Math.max(1, layout.cellH());
        int gx = Math.round((x - ox) / cw), gy = Math.round((y - oy) / ch);
        int cx = it.cx, cy = it.cy, sx = it.sx, sy = it.sy;
        int right = cx + sx, bottom = cy + sy;
        switch (handle) {
            case L: {
                int nl = Util.clampi(gx, Math.max(0, right - maxSx), right - minSx);
                cx = nl;
                sx = right - nl;
                break;
            }
            case R: {
                int nr = Util.clampi(gx, cx + minSx, Math.min(layout.cols, cx + maxSx));
                sx = nr - cx;
                break;
            }
            case T: {
                int nt = Util.clampi(gy, Math.max(0, bottom - maxSy), bottom - minSy);
                cy = nt;
                sy = bottom - nt;
                break;
            }
            default: {
                int nb = Util.clampi(gy, cy + minSy, Math.min(layout.rows, cy + maxSy));
                sy = nb - cy;
                break;
            }
        }
        if (cx == it.cx && cy == it.cy && sx == it.sx && sy == it.sy) return;
        if (!s.model.isFree(page, cx, cy, sx, sy, it)) return;
        it.cx = cx;
        it.cy = cy;
        it.sx = sx;
        it.sy = sy;
        layout.requestLayout();
        invalidate();
        Util.tick(this);
    }
}
