package app.personal.launcher;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/* loaded from: classes.dex */
public class Sheet extends Pane {
    public final LinearLayout body;
    private final LinearLayout card;
    private float downY;
    private boolean dragging;
    private final View scrim;
    private final CappedScroll scroll;
    private Spring settle;
    private final int slop;
    private float startTy;
    private final TextView titleView;
    private VelocityTracker vt;

    static final class CappedScroll extends ScrollView {
        CappedScroll(Context context) {
            super(context);
            setOverScrollMode(2);
            setVerticalScrollBarEnabled(false);
        }

        @Override // android.widget.ScrollView, android.widget.FrameLayout, android.view.View
        protected void onMeasure(int i, int i2) {
            int i3 = (int) (getResources().getDisplayMetrics().heightPixels * 0.72f);
            int size = View.MeasureSpec.getSize(i2);
            if (size == 0 || size > i3) {
                size = i3;
            }
            super.onMeasure(i, View.MeasureSpec.makeMeasureSpec(size, Integer.MIN_VALUE));
        }
    }

    public Sheet(Context context, String str) {
        super(context, 1);
        this.slop = ViewConfiguration.get(context).getScaledTouchSlop();
        this.scrim = new View(context);
        this.scrim.setBackgroundColor(1711276032);
        this.scrim.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.Sheet.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Sheet.this.dismiss();
            }
        });
        addView(this.scrim, new FrameLayout.LayoutParams(-1, -1));
        this.card = new LinearLayout(context);
        this.card.setOrientation(1);
        float dpf = Util.dpf(context, 28.0f);
        if (this.pal.night) {
            this.card.setBackground(new GlassDrawable(this.pal.glow ? this.pal.surface : -266986974, this.pal.cardStroke, Util.dpf(context, 0.8f), dpf).frosted().squareBottom());
        } else {
            GradientDrawable gradientDrawable = new GradientDrawable();
            gradientDrawable.setColor(this.pal.surface);
            gradientDrawable.setCornerRadii(new float[]{dpf, dpf, dpf, dpf, 0.0f, 0.0f, 0.0f, 0.0f});
            gradientDrawable.setStroke(Math.max(1, Util.dp(context, 0.7f)), this.pal.cardStroke);
            this.card.setBackground(gradientDrawable);
        }
        this.card.setClickable(true);
        addView(this.card, new FrameLayout.LayoutParams(-1, -2, 80));
        View view = new View(context);
        view.setBackground(Gfx.pill(context, Util.withAlpha(this.pal.text, 51)));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(Util.dp(context, 36.0f), Util.dp(context, 5.0f));
        layoutParams.gravity = 1;
        layoutParams.topMargin = Util.dp(context, 8.0f);
        this.card.addView(view, layoutParams);
        this.titleView = Ui.text(context, str == null ? "" : str, 17.0f, this.pal.text, Ui.semibold());
        this.titleView.setGravity(17);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams2.topMargin = Util.dp(context, 14.0f);
        layoutParams2.bottomMargin = Util.dp(context, 8.0f);
        this.card.addView(this.titleView, layoutParams2);
        this.titleView.setVisibility(str == null ? 8 : 0);
        this.scroll = new CappedScroll(context);
        this.body = new LinearLayout(context);
        this.body.setOrientation(1);
        this.scroll.addView(this.body, new FrameLayout.LayoutParams(-1, -2));
        this.card.addView(this.scroll, new LinearLayout.LayoutParams(-1, -2));
        this.card.setPadding(0, 0, 0, Util.dp(context, 12.0f));
        setVisibility(4);
    }

    private boolean inCard(MotionEvent motionEvent) {
        return motionEvent.getY() >= ((float) this.card.getTop()) + this.card.getTranslationY();
    }

    public Sheet add(View view) {
        this.body.addView(view);
        return this;
    }

    @Override // app.personal.launcher.Pane
    protected void applyInsets() {
        this.card.setPadding(this.insetLeft, 0, this.insetRight, Math.max(this.insetBottom, this.insetIme) + Util.dp(getContext(), 12.0f));
    }

    @Override // android.view.ViewGroup
    public boolean onInterceptTouchEvent(MotionEvent motionEvent) {
        switch (motionEvent.getActionMasked()) {
            case 0:
                this.downY = motionEvent.getRawY();
                this.dragging = false;
                if (this.settle != null) {
                    this.settle.cancel();
                }
                this.startTy = this.card.getTranslationY();
                break;
            case 2:
                if (!this.dragging && inCard(motionEvent) && motionEvent.getRawY() - this.downY > this.slop && this.scroll.getScrollY() == 0) {
                    this.dragging = true;
                    this.downY = motionEvent.getRawY() - 0.0f;
                    this.vt = VelocityTracker.obtain();
                    return true;
                }
                break;
        }
        return false;
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    /* JADX WARN: Code restructure failed: missing block: B:6:0x0015, code lost:
    
        return true;
     */
    @Override // android.view.View
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public boolean onTouchEvent(android.view.MotionEvent r10) {
        /*
            r9 = this;
            r4 = 0
            r1 = 0
            r8 = 1065353216(0x3f800000, float:1.0)
            r3 = 1
            android.view.VelocityTracker r0 = r9.vt
            if (r0 == 0) goto Le
            android.view.VelocityTracker r0 = r9.vt
            r0.addMovement(r10)
        Le:
            int r0 = r10.getActionMasked()
            switch(r0) {
                case 1: goto L45;
                case 2: goto L16;
                case 3: goto L45;
                default: goto L15;
            }
        L15:
            return r3
        L16:
            boolean r0 = r9.dragging
            if (r0 == 0) goto L15
            float r0 = r10.getRawY()
            float r2 = r9.downY
            float r0 = r0 - r2
            float r0 = java.lang.Math.max(r1, r0)
            android.widget.LinearLayout r2 = r9.card
            float r4 = r9.startTy
            float r4 = r4 + r0
            r2.setTranslationY(r4)
            android.view.View r2 = r9.scrim
            android.widget.LinearLayout r4 = r9.card
            int r4 = r4.getHeight()
            int r4 = java.lang.Math.max(r3, r4)
            float r4 = (float) r4
            float r0 = r0 / r4
            float r0 = app.personal.launcher.Util.clamp(r0, r1, r8)
            float r0 = r8 - r0
            r2.setAlpha(r0)
            goto L15
        L45:
            boolean r0 = r9.dragging
            if (r0 == 0) goto L15
            android.view.VelocityTracker r0 = r9.vt
            if (r0 == 0) goto Lca
            android.view.VelocityTracker r0 = r9.vt
            r2 = 1000(0x3e8, float:1.401E-42)
            r0.computeCurrentVelocity(r2)
            android.view.VelocityTracker r0 = r9.vt
            float r0 = r0.getYVelocity()
        L5a:
            android.widget.LinearLayout r2 = r9.card
            float r5 = r2.getTranslationY()
            int r2 = r10.getActionMasked()
            if (r2 != r3) goto La7
            r2 = 1147207680(0x44610000, float:900.0)
            int r2 = (r0 > r2 ? 1 : (r0 == r2 ? 0 : -1))
            if (r2 > 0) goto L7b
            android.widget.LinearLayout r2 = r9.card
            int r2 = r2.getHeight()
            float r2 = (float) r2
            r6 = 1051931443(0x3eb33333, float:0.35)
            float r2 = r2 * r6
            int r2 = (r5 > r2 ? 1 : (r5 == r2 ? 0 : -1))
            if (r2 <= 0) goto La7
        L7b:
            r2 = r3
        L7c:
            android.view.VelocityTracker r6 = r9.vt
            if (r6 == 0) goto L88
            android.view.VelocityTracker r6 = r9.vt
            r6.recycle()
            r6 = 0
            r9.vt = r6
        L88:
            r9.dragging = r4
            if (r2 == 0) goto La9
            android.widget.LinearLayout r0 = r9.card
            int r0 = r0.getHeight()
            float r0 = (float) r0
            float r0 = java.lang.Math.max(r8, r0)
            float r0 = r5 / r0
            float r0 = r8 - r0
            float r0 = app.personal.launcher.Util.clamp(r0, r1, r8)
            r9.syncShown(r0)
            r9.dismiss()
            goto L15
        La7:
            r2 = r4
            goto L7c
        La9:
            android.widget.LinearLayout r2 = r9.card
            int r2 = r2.getHeight()
            int r2 = java.lang.Math.max(r3, r2)
            float r2 = (float) r2
            app.personal.launcher.Spring r4 = new app.personal.launcher.Spring
            r6 = 1052938076(0x3ec28f5c, float:0.38)
            app.personal.launcher.Sheet$3 r7 = new app.personal.launcher.Sheet$3
            r7.<init>()
            r4.<init>(r6, r8, r7)
            r9.settle = r4
            app.personal.launcher.Spring r2 = r9.settle
            r2.start(r5, r1, r0)
            goto L15
        Lca:
            r0 = r1
            goto L5a
        */
        throw new UnsupportedOperationException("Method not decompiled: app.personal.launcher.Sheet.onTouchEvent(android.view.MotionEvent):boolean");
    }

    public Sheet row(int i, String str, String str2, boolean z, final Runnable runnable) {
        LinearLayout row = Rows.row(getContext(), this.pal, i, str, str2, z);
        row.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.Sheet.2
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Sheet.this.dismiss();
                if (runnable != null) {
                    runnable.run();
                }
            }
        });
        this.body.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return this;
    }

    @Override // app.personal.launcher.Pane
    protected void setShowProgress(float f) {
        this.scrim.setAlpha(Util.clamp(f, 0.0f, 1.0f));
        this.card.setTranslationY((this.card.getHeight() > 0 ? this.card.getHeight() : getHeight()) * (1.0f - f));
    }

    public void show() {
        HomeActivity.I.pushPane(this);
    }
}
