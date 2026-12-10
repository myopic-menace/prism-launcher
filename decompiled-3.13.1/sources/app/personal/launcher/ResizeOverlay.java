package app.personal.launcher;

import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/* loaded from: classes.dex */
final class ResizeOverlay extends View {
    private static final int B = 3;
    private static final int L = 0;
    private static final int R = 2;
    private static final int T = 1;
    private final int[] a;
    private final boolean allowH;
    private final boolean allowV;
    private final int[] b;
    private final RectF frame;
    private final float grab;
    private int handle;
    private final BlurMaskFilter handleShadow;
    private final float hr;
    private final HomeItem it;
    private final CellLayout layout;
    private final int maxSx;
    private final int maxSy;
    private final int minSx;
    private final int minSy;
    private final int page;
    private final Paint paint;
    private final HomeSurface s;
    private int savedCx;
    private int savedCy;
    private int savedSx;
    private int savedSy;

    ResizeOverlay(Context context, HomeSurface homeSurface, CellLayout cellLayout, HomeItem homeItem, AppWidgetProviderInfo appWidgetProviderInfo) {
        super(context);
        int i;
        int i2;
        this.paint = new Paint(1);
        this.a = new int[2];
        this.b = new int[2];
        this.handle = -1;
        this.frame = new RectF();
        this.s = homeSurface;
        this.layout = cellLayout;
        this.it = homeItem;
        this.page = homeItem.page;
        int i3 = appWidgetProviderInfo != null ? appWidgetProviderInfo.resizeMode : 3;
        this.allowH = (i3 & 1) != 0;
        this.allowV = (i3 & 2) != 0;
        int max = Math.max(1, cellLayout.cellW());
        int max2 = Math.max(1, cellLayout.cellH());
        int i4 = cellLayout.cols;
        int i5 = cellLayout.rows;
        if (appWidgetProviderInfo != null) {
            i2 = appWidgetProviderInfo.minResizeWidth > 0 ? Util.clampi((int) Math.ceil(appWidgetProviderInfo.minResizeWidth / max), 1, i4) : 1;
            i = appWidgetProviderInfo.minResizeHeight > 0 ? Util.clampi((int) Math.ceil(appWidgetProviderInfo.minResizeHeight / max2), 1, i5) : 1;
            i4 = appWidgetProviderInfo.maxResizeWidth > 0 ? Util.clampi(appWidgetProviderInfo.maxResizeWidth / max, 1, i4) : i4;
            if (appWidgetProviderInfo.maxResizeHeight > 0) {
                i5 = Util.clampi(appWidgetProviderInfo.maxResizeHeight / max2, 1, i5);
            }
        } else {
            i = 1;
            i2 = 1;
        }
        this.minSx = Math.min(i2, homeItem.sx);
        this.minSy = Math.min(i, homeItem.sy);
        this.maxSx = Math.max(i4, homeItem.sx);
        this.maxSy = Math.max(i5, homeItem.sy);
        this.grab = Util.dpf(context, 34.0f);
        this.hr = Util.dpf(context, 9.0f);
        this.handleShadow = new BlurMaskFilter(this.hr * 0.5f, BlurMaskFilter.Blur.NORMAL);
        this.savedCx = homeItem.cx;
        this.savedCy = homeItem.cy;
        this.savedSx = homeItem.sx;
        this.savedSy = homeItem.sy;
    }

    private void drag(float f, float f2) {
        getLocationOnScreen(this.a);
        this.layout.getLocationOnScreen(this.b);
        float paddingLeft = (this.b[0] - this.a[0]) + this.layout.getPaddingLeft();
        float paddingTop = (this.b[1] - this.a[1]) + this.layout.getPaddingTop();
        int max = Math.max(1, this.layout.cellW());
        int max2 = Math.max(1, this.layout.cellH());
        int round = Math.round((f - paddingLeft) / max);
        int round2 = Math.round((f2 - paddingTop) / max2);
        int i = this.it.cx;
        int i2 = this.it.cy;
        int i3 = this.it.sx;
        int i4 = this.it.sy;
        int i5 = i + i3;
        int i6 = i2 + i4;
        switch (this.handle) {
            case 0:
                i = Util.clampi(round, Math.max(0, i5 - this.maxSx), i5 - this.minSx);
                i3 = i5 - i;
                break;
            case 1:
                i2 = Util.clampi(round2, Math.max(0, i6 - this.maxSy), i6 - this.minSy);
                i4 = i6 - i2;
                break;
            case 2:
                i3 = Util.clampi(round, this.minSx + i, Math.min(this.layout.cols, this.maxSx + i)) - i;
                break;
            default:
                i4 = Util.clampi(round2, this.minSy + i2, Math.min(this.layout.rows, this.maxSy + i2)) - i2;
                break;
        }
        if (!(i == this.it.cx && i2 == this.it.cy && i3 == this.it.sx && i4 == this.it.sy) && this.s.model.isFree(this.page, i, i2, i3, i4, this.it)) {
            this.it.cx = i;
            this.it.cy = i2;
            this.it.sx = i3;
            this.it.sy = i4;
            this.layout.requestLayout();
            invalidate();
            Util.tick(this);
        }
    }

    private boolean enabled(int i) {
        return (i == 0 || i == 2) ? this.allowH : this.allowV;
    }

    private float[] handleXY(RectF rectF, int i) {
        switch (i) {
            case 0:
                return new float[]{rectF.left, rectF.centerY()};
            case 1:
                return new float[]{rectF.centerX(), rectF.top};
            case 2:
                return new float[]{rectF.right, rectF.centerY()};
            default:
                return new float[]{rectF.centerX(), rectF.bottom};
        }
    }

    private RectF rect() {
        getLocationOnScreen(this.a);
        this.layout.getLocationOnScreen(this.b);
        float paddingLeft = (this.b[0] - this.a[0]) + this.layout.getPaddingLeft();
        float paddingTop = (this.b[1] - this.a[1]) + this.layout.getPaddingTop();
        int cellW = this.layout.cellW();
        int cellH = this.layout.cellH();
        float dpf = Util.dpf(getContext(), 5.0f);
        this.frame.set((this.it.cx * cellW) + paddingLeft + dpf, (this.it.cy * cellH) + paddingTop + dpf, (paddingLeft + (cellW * (this.it.cx + this.it.sx))) - dpf, (paddingTop + ((this.it.cy + this.it.sy) * cellH)) - dpf);
        return this.frame;
    }

    boolean canResize() {
        return this.allowH || this.allowV;
    }

    void commit() {
        if (this.it.cx == this.savedCx && this.it.cy == this.savedCy && this.it.sx == this.savedSx && this.it.sy == this.savedSy) {
            return;
        }
        this.savedCx = this.it.cx;
        this.savedCy = this.it.cy;
        this.savedSx = this.it.sx;
        this.savedSy = this.it.sy;
        this.s.model.save();
    }

    @Override // android.view.View
    protected void onDraw(Canvas canvas) {
        RectF rect = rect();
        float dpf = Util.dpf(getContext(), 22.0f);
        this.paint.setStyle(Paint.Style.STROKE);
        this.paint.setStrokeWidth(Util.dpf(getContext(), 2.0f));
        this.paint.setColor(-218103809);
        this.paint.setMaskFilter(null);
        canvas.drawRoundRect(rect, dpf, dpf, this.paint);
        int i = 0;
        while (i < 4) {
            if (enabled(i)) {
                float[] handleXY = handleXY(rect, i);
                this.paint.setStyle(Paint.Style.FILL);
                this.paint.setColor(1426063360);
                this.paint.setMaskFilter(this.handleShadow);
                canvas.drawCircle(handleXY[0], handleXY[1] + (this.hr * 0.2f), this.hr * 1.1f, this.paint);
                this.paint.setMaskFilter(null);
                this.paint.setColor(-1);
                canvas.drawCircle(handleXY[0], handleXY[1], (i == this.handle ? 1.25f : 1.0f) * this.hr, this.paint);
            }
            i++;
        }
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    /* JADX WARN: Code restructure failed: missing block: B:3:0x0014, code lost:
    
        return true;
     */
    @Override // android.view.View
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public boolean onTouchEvent(android.view.MotionEvent r15) {
        /*
            r14 = this;
            r3 = 0
            r1 = -1
            r13 = 1096810496(0x41600000, float:14.0)
            r12 = 1
            float r4 = r15.getX()
            float r5 = r15.getY()
            int r0 = r15.getActionMasked()
            switch(r0) {
                case 0: goto L15;
                case 1: goto L84;
                case 2: goto L7c;
                case 3: goto L84;
                default: goto L14;
            }
        L14:
            return r12
        L15:
            android.graphics.RectF r6 = r14.rect()
            r14.handle = r1
            float r0 = r14.grab
            r2 = r3
        L1e:
            r1 = 4
            if (r2 >= r1) goto L44
            boolean r1 = r14.enabled(r2)
            if (r1 != 0) goto L2b
        L27:
            int r1 = r2 + 1
            r2 = r1
            goto L1e
        L2b:
            float[] r1 = r14.handleXY(r6, r2)
            r7 = r1[r3]
            float r7 = r7 - r4
            double r8 = (double) r7
            r1 = r1[r12]
            float r1 = r1 - r5
            double r10 = (double) r1
            double r8 = java.lang.Math.hypot(r8, r10)
            float r1 = (float) r8
            int r7 = (r1 > r0 ? 1 : (r1 == r0 ? 0 : -1))
            if (r7 >= 0) goto L27
            r14.handle = r2
            r0 = r1
            goto L27
        L44:
            int r0 = r14.handle
            if (r0 < 0) goto L56
            android.view.ViewParent r0 = r14.getParent()
            r0.requestDisallowInterceptTouchEvent(r12)
            app.personal.launcher.Util.tick(r14)
            r14.invalidate()
            goto L14
        L56:
            android.graphics.RectF r0 = new android.graphics.RectF
            r0.<init>(r6)
            android.content.Context r1 = r14.getContext()
            float r1 = app.personal.launcher.Util.dpf(r1, r13)
            float r1 = -r1
            android.content.Context r2 = r14.getContext()
            float r2 = app.personal.launcher.Util.dpf(r2, r13)
            float r2 = -r2
            r0.inset(r1, r2)
            boolean r0 = r0.contains(r4, r5)
            if (r0 != 0) goto L14
            app.personal.launcher.HomeSurface r0 = r14.s
            r0.closeResize()
            goto L14
        L7c:
            int r0 = r14.handle
            if (r0 < 0) goto L14
            r14.drag(r4, r5)
            goto L14
        L84:
            r14.handle = r1
            r14.commit()
            r14.invalidate()
            goto L14
        */
        throw new UnsupportedOperationException("Method not decompiled: app.personal.launcher.ResizeOverlay.onTouchEvent(android.view.MotionEvent):boolean");
    }
}
