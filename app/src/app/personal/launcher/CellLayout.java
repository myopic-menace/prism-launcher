package app.personal.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;

/** Grid of fixed cells. Child views carry their HomeItem in the tag. */
public class CellLayout extends ViewGroup {
    public int cols;
    public final int rows;
    private boolean animateNext;
    private int hx = -1, hy = -1, hsx = 1, hsy = 1;
    private boolean hoverOk, hoverFolder;
    private final Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** Room kept free round a widget in its cells: two side by side are 20dp apart. */
    static final int INSET_DP = Aurora.GAP_DP / 2;
    private final int widgetInset;
    private final RectF hoverRect = new RectF();
    private static final android.view.animation.Interpolator SETTLE = new android.view.animation.DecelerateInterpolator(2f);

    public CellLayout(Context c, int cols, int rows) {
        super(c);
        this.cols = cols;
        this.rows = rows;
        setWillNotDraw(false);
        setClipChildren(false);
        setClipToPadding(false);
        widgetInset = Util.dp(c, INSET_DP);
    }

    /** Changes the number of columns (the dock follows Home's). */
    public void setCols(int n) {
        if (n == cols) return;
        cols = n;
        requestLayout();
    }

    public int cellW() {
        return Math.max(1, (getWidth() - getPaddingLeft() - getPaddingRight()) / cols);
    }

    public int cellH() {
        return Math.max(1, (getHeight() - getPaddingTop() - getPaddingBottom()) / rows);
    }

    private View header;
    private int headerRows;

    /** A free-form block that fills the top rows of this page (the clock and feed card). */
    public void setHeader(View v, int rows) {
        if (header == v && headerRows == rows) return;
        if (header != null && header != v && header.getParent() == this) removeView(header);
        header = v;
        headerRows = rows;
        if (v != null && v.getParent() != this) {
            if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
            addView(v);
        }
        requestLayout();
    }

    public void addItemView(View v, HomeItem it) {
        v.setTag(it);
        addView(v);
    }

    public HomeItem itemOf(View v) {
        Object t = v.getTag();
        return t instanceof HomeItem ? (HomeItem) t : null;
    }

    public List<View> itemViews() {
        List<View> out = new ArrayList<View>();
        for (int i = 0; i < getChildCount(); i++) {
            if (itemOf(getChildAt(i)) != null) out.add(getChildAt(i));
        }
        return out;
    }

    /** Cell under a point in this layout's coordinates, or null if outside the grid. */
    public int[] cellAt(float x, float y) {
        int cw = cellW(), ch = cellH();
        float lx = x - getPaddingLeft(), ly = y - getPaddingTop();
        if (lx < 0 || ly < 0 || lx >= cw * cols || ly >= ch * rows) return null;
        return new int[]{(int) (lx / cw), (int) (ly / ch)};
    }

    public void animateNextLayout() {
        animateNext = true;
        requestLayout();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec), h = MeasureSpec.getSize(hSpec);
        setMeasuredDimension(w, h);
        int cw = Math.max(1, (w - getPaddingLeft() - getPaddingRight()) / cols);
        int ch = Math.max(1, (h - getPaddingTop() - getPaddingBottom()) / rows);
        if (header != null) {
            header.measure(MeasureSpec.makeMeasureSpec(cw * cols, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(ch * headerRows, MeasureSpec.EXACTLY));
        }
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            HomeItem it = itemOf(v);
            if (it == null) continue;
            int inset = it.isBlock() ? widgetInset : 0;
            v.measure(MeasureSpec.makeMeasureSpec(Math.max(1, it.sx * cw - 2 * inset), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(Math.max(1, it.sy * ch - 2 * inset), MeasureSpec.EXACTLY));
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int cw = cellW(), ch = cellH();
        boolean anim = animateNext && !changed;
        animateNext = false;
        if (header != null) {
            header.layout(getPaddingLeft(), getPaddingTop(), getPaddingLeft() + header.getMeasuredWidth(),
                    getPaddingTop() + header.getMeasuredHeight());
        }
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            HomeItem it = itemOf(v);
            if (it == null) continue;
            int inset = it.isBlock() ? widgetInset : 0;
            int nl = getPaddingLeft() + it.cx * cw + inset;
            int nt = getPaddingTop() + it.cy * ch + inset;
            int ol = v.getLeft(), ot = v.getTop();
            boolean had = v.getWidth() > 0;
            v.layout(nl, nt, nl + v.getMeasuredWidth(), nt + v.getMeasuredHeight());
            if (anim && had && (ol != nl || ot != nt)) {
                v.setTranslationX(ol - nl + v.getTranslationX());
                v.setTranslationY(ot - nt + v.getTranslationY());
                v.animate().translationX(0).translationY(0).setDuration(320)
                        .setInterpolator(SETTLE).start();
            }
        }
    }

    // ----------------------------------------------------------------- drop hover

    public void setHover(int cx, int cy, int sx, int sy, boolean ok) {
        setHover(cx, cy, sx, sy, ok, false);
    }

    public void setHover(int cx, int cy, int sx, int sy, boolean ok, boolean folder) {
        if (cx == hx && cy == hy && sx == hsx && sy == hsy && ok == hoverOk && folder == hoverFolder) return;
        hoverFolder = folder;
        hx = cx;
        hy = cy;
        hsx = sx;
        hsy = sy;
        hoverOk = ok;
        invalidate();
    }

    public void clearHover() {
        if (hx < 0) return;
        hx = -1;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (hx < 0) return;
        int cw = cellW(), ch = cellH();
        float pad = hsx * hsy > 1 ? widgetInset : Util.dpf(getContext(), 4f);
        RectF rf = hoverRect;
        rf.set(getPaddingLeft() + hx * cw + pad, getPaddingTop() + hy * ch + pad,
                getPaddingLeft() + (hx + hsx) * cw - pad, getPaddingTop() + (hy + hsy) * ch - pad);
        float rad = Util.dpf(getContext(), Aurora.R_CARD);
        if (hoverFolder) {
            // a frame just outside the icon it would join, the shape of its tile
            float r = Math.min(LauncherApp.I.icons.sizePx, cw * 0.86f) / 2f + Util.dpf(getContext(), 2f);
            float ccx = (rf.left + rf.right) / 2f;
            float ccy = getPaddingTop() + hy * ch + AppIconView.iconCenterY(getContext(), ch, LauncherApp.I.prefs.labels());
            rf.set(ccx - r, ccy - r, ccx + r, ccy + r);
            float corner = r * 0.52f;
            hp.setStyle(Paint.Style.FILL);
            hp.setColor(0x33FFFFFF);
            c.drawRoundRect(rf, corner, corner, hp);
            hp.setStyle(Paint.Style.STROKE);
            hp.setStrokeWidth(Util.dpf(getContext(), 2f));
            hp.setColor(0x99FFFFFF);
            c.drawRoundRect(rf, corner, corner, hp);
            return;
        }
        hp.setStyle(Paint.Style.FILL);
        hp.setColor(hoverOk ? 0x2EFFFFFF : Util.withAlpha(Aurora.LOW, 0x3D));
        c.drawRoundRect(rf, rad, rad, hp);
    }
}
