package app.personal.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
public class CellLayout extends ViewGroup {
    private static final Interpolator SETTLE = new DecelerateInterpolator(2.0f);
    private boolean animateNext;
    public final int cols;
    private View header;
    private int headerRows;
    private boolean hoverFolder;
    private boolean hoverOk;
    private final RectF hoverRect;
    private final Paint hp;
    private int hsx;
    private int hsy;
    private int hx;
    private int hy;
    public final int rows;
    private final int widgetInset;

    public CellLayout(Context context, int i, int i2) {
        super(context);
        this.hx = -1;
        this.hy = -1;
        this.hsx = 1;
        this.hsy = 1;
        this.hp = new Paint(1);
        this.hoverRect = new RectF();
        this.cols = i;
        this.rows = i2;
        setWillNotDraw(false);
        setClipChildren(false);
        setClipToPadding(false);
        this.widgetInset = Util.dp(context, 5.0f);
    }

    public void addItemView(View view, HomeItem homeItem) {
        view.setTag(homeItem);
        addView(view);
    }

    public void animateNextLayout() {
        this.animateNext = true;
        requestLayout();
    }

    public int[] cellAt(float f, float f2) {
        int cellW = cellW();
        int cellH = cellH();
        float paddingLeft = f - getPaddingLeft();
        float paddingTop = f2 - getPaddingTop();
        if (paddingLeft < 0.0f || paddingTop < 0.0f || paddingLeft >= this.cols * cellW || paddingTop >= this.rows * cellH) {
            return null;
        }
        return new int[]{(int) (paddingLeft / cellW), (int) (paddingTop / cellH)};
    }

    public int cellH() {
        return Math.max(1, ((getHeight() - getPaddingTop()) - getPaddingBottom()) / this.rows);
    }

    public int cellW() {
        return Math.max(1, ((getWidth() - getPaddingLeft()) - getPaddingRight()) / this.cols);
    }

    public void clearHover() {
        if (this.hx < 0) {
            return;
        }
        this.hx = -1;
        invalidate();
    }

    public HomeItem itemOf(View view) {
        Object tag = view.getTag();
        if (tag instanceof HomeItem) {
            return (HomeItem) tag;
        }
        return null;
    }

    public List<View> itemViews() {
        ArrayList arrayList = new ArrayList();
        for (int i = 0; i < getChildCount(); i++) {
            if (itemOf(getChildAt(i)) != null) {
                arrayList.add(getChildAt(i));
            }
        }
        return arrayList;
    }

    @Override // android.view.View
    protected void onDraw(Canvas canvas) {
        if (this.hx < 0) {
            return;
        }
        int cellW = cellW();
        int cellH = cellH();
        float dpf = Util.dpf(getContext(), 4.0f);
        RectF rectF = this.hoverRect;
        rectF.set(getPaddingLeft() + (this.hx * cellW) + dpf, getPaddingTop() + (this.hy * cellH) + dpf, (getPaddingLeft() + ((this.hx + this.hsx) * cellW)) - dpf, (getPaddingTop() + ((this.hy + this.hsy) * cellH)) - dpf);
        float dpf2 = Util.dpf(getContext(), 18.0f);
        if (!this.hoverFolder) {
            this.hp.setStyle(Paint.Style.FILL);
            this.hp.setColor(this.hoverOk ? 788529151 : 788481338);
            canvas.drawRoundRect(rectF, dpf2, dpf2, this.hp);
            return;
        }
        float min = Math.min(cellW, cellH) * 0.4f;
        float f = (rectF.left + rectF.right) / 2.0f;
        float iconCenterY = AppIconView.iconCenterY(getContext(), cellH, true) + getPaddingTop() + (this.hy * cellH);
        this.hp.setStyle(Paint.Style.FILL);
        this.hp.setColor(872415231);
        canvas.drawCircle(f, iconCenterY, min, this.hp);
        this.hp.setStyle(Paint.Style.STROKE);
        this.hp.setStrokeWidth(Util.dpf(getContext(), 2.0f));
        this.hp.setColor(-1711276033);
        canvas.drawCircle(f, iconCenterY, min, this.hp);
    }

    @Override // android.view.ViewGroup, android.view.View
    protected void onLayout(boolean z, int i, int i2, int i3, int i4) {
        int cellW = cellW();
        int cellH = cellH();
        boolean z2 = this.animateNext && !z;
        this.animateNext = false;
        if (this.header != null) {
            this.header.layout(getPaddingLeft(), getPaddingTop(), getPaddingLeft() + this.header.getMeasuredWidth(), getPaddingTop() + this.header.getMeasuredHeight());
        }
        for (int i5 = 0; i5 < getChildCount(); i5++) {
            View childAt = getChildAt(i5);
            HomeItem itemOf = itemOf(childAt);
            if (itemOf != null) {
                int i6 = itemOf.isBlock() ? this.widgetInset : 0;
                int paddingLeft = getPaddingLeft() + (itemOf.cx * cellW) + i6;
                int paddingTop = (itemOf.cy * cellH) + getPaddingTop() + i6;
                int left = childAt.getLeft();
                int top = childAt.getTop();
                boolean z3 = childAt.getWidth() > 0;
                childAt.layout(paddingLeft, paddingTop, childAt.getMeasuredWidth() + paddingLeft, childAt.getMeasuredHeight() + paddingTop);
                if (z2 && z3 && (left != paddingLeft || top != paddingTop)) {
                    childAt.setTranslationX((left - paddingLeft) + childAt.getTranslationX());
                    childAt.setTranslationY((top - paddingTop) + childAt.getTranslationY());
                    childAt.animate().translationX(0.0f).translationY(0.0f).setDuration(320L).setInterpolator(SETTLE).start();
                }
            }
        }
    }

    @Override // android.view.View
    protected void onMeasure(int i, int i2) {
        int size = View.MeasureSpec.getSize(i);
        int size2 = View.MeasureSpec.getSize(i2);
        setMeasuredDimension(size, size2);
        int max = Math.max(1, ((size - getPaddingLeft()) - getPaddingRight()) / this.cols);
        int max2 = Math.max(1, ((size2 - getPaddingTop()) - getPaddingBottom()) / this.rows);
        if (this.header != null) {
            this.header.measure(View.MeasureSpec.makeMeasureSpec(this.cols * max, 1073741824), View.MeasureSpec.makeMeasureSpec(this.headerRows * max2, 1073741824));
        }
        for (int i3 = 0; i3 < getChildCount(); i3++) {
            View childAt = getChildAt(i3);
            HomeItem itemOf = itemOf(childAt);
            if (itemOf != null) {
                int i4 = itemOf.isBlock() ? this.widgetInset : 0;
                childAt.measure(View.MeasureSpec.makeMeasureSpec(Math.max(1, (itemOf.sx * max) - (i4 * 2)), 1073741824), View.MeasureSpec.makeMeasureSpec(Math.max(1, (itemOf.sy * max2) - (i4 * 2)), 1073741824));
            }
        }
    }

    public void setHeader(View view, int i) {
        if (this.header == view && this.headerRows == i) {
            return;
        }
        if (this.header != null && this.header != view && this.header.getParent() == this) {
            removeView(this.header);
        }
        this.header = view;
        this.headerRows = i;
        if (view != null && view.getParent() != this) {
            if (view.getParent() instanceof ViewGroup) {
                ((ViewGroup) view.getParent()).removeView(view);
            }
            addView(view);
        }
        requestLayout();
    }

    public void setHover(int i, int i2, int i3, int i4, boolean z) {
        setHover(i, i2, i3, i4, z, false);
    }

    public void setHover(int i, int i2, int i3, int i4, boolean z, boolean z2) {
        if (i == this.hx && i2 == this.hy && i3 == this.hsx && i4 == this.hsy && z == this.hoverOk && z2 == this.hoverFolder) {
            return;
        }
        this.hoverFolder = z2;
        this.hx = i;
        this.hy = i2;
        this.hsx = i3;
        this.hsy = i4;
        this.hoverOk = z;
        invalidate();
    }
}
