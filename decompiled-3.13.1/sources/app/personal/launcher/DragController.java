package app.personal.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.personal.launcher.Ui;

/* loaded from: classes.dex */
final class DragController {
    boolean active;
    boolean armed;
    private int edgeDir;
    HomeItem item;
    private float offX;
    private float offY;
    private boolean overRemove;
    private Proxy proxy;
    private TextView removeLabel;
    private View removeZone;
    private final HomeSurface s;
    View source;
    private int lastKey = -1;
    private final Runnable edgeRun = new Runnable() { // from class: app.personal.launcher.DragController.1
        @Override // java.lang.Runnable
        public void run() {
            if (!DragController.this.active || DragController.this.edgeDir == 0) {
                return;
            }
            DragController.this.s.stepPage(DragController.this.edgeDir);
            LauncherApp.I.main.postDelayed(this, 750L);
        }
    };

    static final class Proxy extends View {
        private final Bitmap bmp;
        private final Rect dst;
        private final Paint paint;

        Proxy(Context context, Bitmap bitmap) {
            super(context);
            this.paint = new Paint(3);
            this.dst = new Rect();
            this.bmp = bitmap;
            setElevation(Util.dpf(context, 14.0f));
        }

        @Override // android.view.View
        protected void onDraw(Canvas canvas) {
            this.dst.set(0, 0, getWidth(), getHeight());
            canvas.drawBitmap(this.bmp, (Rect) null, this.dst, this.paint);
        }
    }

    static final class Target {
        int cx;
        int cy;
        boolean folder;
        CellLayout layout;
        HomeItem occupant;
        int page;
        boolean remove;
        boolean valid;

        Target() {
        }
    }

    DragController(HomeSurface homeSurface) {
        this.s = homeSurface;
    }

    private void landProxy(final Proxy proxy, final View view, final HomeItem homeItem) {
        this.s.post(new Runnable() { // from class: app.personal.launcher.DragController.5
            @Override // java.lang.Runnable
            public void run() {
                float width;
                float height;
                final View viewOf = DragController.this.s.viewOf(homeItem);
                if (viewOf == null || viewOf.getWidth() == 0) {
                    DragController.this.s.dragLayer.removeView(proxy);
                    if (view != null) {
                        view.setAlpha(1.0f);
                        return;
                    }
                    return;
                }
                viewOf.getLocationOnScreen(new int[2]);
                DragController.this.s.dragLayer.getLocationOnScreen(new int[2]);
                if (viewOf instanceof AppIconView) {
                    width = (r0[0] - r3[0]) + (viewOf.getWidth() / 2.0f);
                    height = AppIconView.iconCenterY(viewOf.getContext(), viewOf.getHeight(), ((AppIconView) viewOf).labelShown()) + (r0[1] - r3[1]);
                } else {
                    width = (r0[0] - r3[0]) + (viewOf.getWidth() / 2.0f);
                    height = (r0[1] - r3[1]) + (viewOf.getHeight() / 2.0f);
                }
                viewOf.setAlpha(0.0f);
                proxy.animate().x(width - (proxy.getWidth() / 2.0f)).y(height - (proxy.getHeight() / 2.0f)).scaleX(1.0f).scaleY(1.0f).setDuration(260L).setInterpolator(new DecelerateInterpolator(2.0f)).withEndAction(new Runnable() { // from class: app.personal.launcher.DragController.5.1
                    @Override // java.lang.Runnable
                    public void run() {
                        viewOf.setAlpha(1.0f);
                        if (view != null) {
                            view.setAlpha(1.0f);
                        }
                        DragController.this.s.dragLayer.removeView(proxy);
                    }
                }).start();
            }
        });
    }

    private Target resolve(float f, float f2) {
        float f3;
        float f4;
        HomeItem itemAt;
        Target target = new Target();
        Context context = this.s.getContext();
        if (f2 < HomeActivity.I.insetTop + Util.dp(context, 70.0f)) {
            target.remove = true;
            return target;
        }
        boolean isBlock = this.item.isBlock();
        float x = this.proxy.getX() + (this.proxy.getWidth() / 2.0f);
        float y = this.proxy.getY() + (this.proxy.getHeight() / 2.0f);
        this.s.dragLayer.getLocationOnScreen(new int[2]);
        float f5 = r3[0] + x;
        float f6 = y + r3[1];
        int[] iArr = new int[2];
        this.s.dockBox.getLocationOnScreen(iArr);
        boolean z = !isBlock && f6 > ((float) (iArr[1] - Util.dp(context, 10.0f)));
        CellLayout currentPageLayout = z ? this.s.dockLayout : this.s.currentPageLayout();
        if (currentPageLayout == null) {
            return target;
        }
        int currentModelPage = z ? -1 : this.s.currentModelPage();
        currentPageLayout.getLocationOnScreen(new int[2]);
        float f7 = f5 - r5[0];
        float f8 = f6 - r5[1];
        if (isBlock) {
            float cellW = (currentPageLayout.cellW() / 2.0f) + ((this.proxy.getX() + r3[0]) - r5[0]);
            f3 = ((this.proxy.getY() + r3[1]) - r5[1]) + (currentPageLayout.cellH() / 2.0f);
            f4 = cellW;
        } else {
            f3 = f8;
            f4 = f7;
        }
        int[] cellAt = currentPageLayout.cellAt(f4, f3);
        if (cellAt == null) {
            cellAt = new int[]{Util.clampi((int) ((f4 - currentPageLayout.getPaddingLeft()) / currentPageLayout.cellW()), 0, currentPageLayout.cols - 1), Util.clampi((int) ((f3 - currentPageLayout.getPaddingTop()) / currentPageLayout.cellH()), 0, currentPageLayout.rows - 1)};
        }
        int i = cellAt[0];
        int i2 = cellAt[1];
        if (isBlock) {
            i = Util.clampi(i, 0, currentPageLayout.cols - this.item.sx);
            i2 = Util.clampi(i2, 0, currentPageLayout.rows - this.item.sy);
        }
        target.layout = currentPageLayout;
        target.page = currentModelPage;
        target.cx = i;
        target.cy = i2;
        HomeModel homeModel = this.s.model;
        if (homeModel.isFree(currentModelPage, i, i2, this.item.sx, this.item.sy, this.item)) {
            target.valid = true;
        } else if (!isBlock && (itemAt = homeModel.itemAt(currentModelPage, i, i2, this.item)) != null && (itemAt.type == 0 || itemAt.type == 2)) {
            target.valid = true;
            target.occupant = itemAt;
            if (!z && this.item.type == 0 && LauncherApp.I.prefs.folders()) {
                int cellW2 = currentPageLayout.cellW();
                float paddingLeft = f4 - ((currentPageLayout.getPaddingLeft() + (itemAt.cx * cellW2)) + (cellW2 / 2.0f));
                float paddingTop = f3 - (((itemAt.cy * r2) + currentPageLayout.getPaddingTop()) + AppIconView.iconCenterY(context, currentPageLayout.cellH(), true));
                float min = Math.min(cellW2, r2) * 0.34f;
                if ((paddingTop * paddingTop) + (paddingLeft * paddingLeft) <= min * min) {
                    target.folder = true;
                }
            }
        }
        return target;
    }

    private void showRemoveZone() {
        Context context = this.s.getContext();
        Pal pal = HomeActivity.I.pal;
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(17);
        linearLayout.setBackground(Gfx.pill(context, 1711276032));
        this.removeLabel = Ui.text(context, this.item.isStack() ? "Remove stack" : this.item.isBlock() ? "Remove widget" : "Remove from Home", 14.0f, -1, Ui.semibold());
        Ui.IconButton iconButton = new Ui.IconButton(context, 12, -1, 18.0f);
        iconButton.setClickable(false);
        linearLayout.addView(iconButton, new LinearLayout.LayoutParams(Util.dp(context, 20.0f), Util.dp(context, 20.0f)));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.leftMargin = Util.dp(context, 8.0f);
        linearLayout.addView(this.removeLabel, layoutParams);
        linearLayout.setPadding(Util.dp(context, 18.0f), 0, Util.dp(context, 20.0f), 0);
        FrameLayout.LayoutParams layoutParams2 = new FrameLayout.LayoutParams(-2, Util.dp(context, 44.0f), 49);
        layoutParams2.topMargin = HomeActivity.I.insetTop + Util.dp(context, 10.0f);
        this.s.dragLayer.addView(linearLayout, layoutParams2);
        linearLayout.setAlpha(0.0f);
        linearLayout.setTranslationY(-Util.dpf(context, 20.0f));
        linearLayout.animate().alpha(1.0f).translationY(0.0f).setDuration(220L).start();
        this.removeZone = linearLayout;
    }

    private Bitmap snapshot(View view) {
        if ((view instanceof AppIconView) && ((AppIconView) view).iconBitmap() != null) {
            return ((AppIconView) view).iconBitmap();
        }
        int max = Math.max(1, view.getWidth());
        int max2 = Math.max(1, view.getHeight());
        Bitmap createBitmap = Bitmap.createBitmap(max, max2, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(createBitmap);
        try {
            view.draw(canvas);
            return createBitmap;
        } catch (Throwable th) {
            createBitmap.eraseColor(0);
            Paint paint = new Paint(1);
            paint.setColor(-2145376200);
            float dpf = Util.dpf(view.getContext(), 22.0f);
            canvas.drawRoundRect(new RectF(0.0f, 0.0f, max, max2), dpf, dpf, paint);
            return createBitmap;
        }
    }

    void arm(View view, HomeItem homeItem) {
        this.source = view;
        this.item = homeItem;
        this.armed = true;
    }

    void begin(float f, float f2) {
        int height;
        float f3;
        float f4;
        int i;
        if (!this.armed || this.source == null || this.item == null) {
            return;
        }
        this.armed = false;
        this.active = true;
        this.s.dismissMenu();
        if (HomeActivity.I != null && HomeActivity.I.hud != null) {
            HomeActivity.I.hud.commit();
        }
        Context context = this.s.getContext();
        this.source.getLocationOnScreen(new int[2]);
        this.s.dragLayer.getLocationOnScreen(new int[2]);
        Bitmap snapshot = snapshot(this.source);
        if (this.source instanceof AppIconView) {
            int i2 = LauncherApp.I.icons.sizePx;
            f3 = (r4[0] - r6[0]) + (this.source.getWidth() / 2.0f);
            f4 = AppIconView.iconCenterY(context, this.source.getHeight(), ((AppIconView) this.source).labelShown()) + (r4[1] - r6[1]);
            height = i2;
            i = i2;
        } else {
            int width = this.source.getWidth();
            height = this.source.getHeight();
            f3 = (width / 2.0f) + (r4[0] - r6[0]);
            f4 = (r4[1] - r6[1]) + (height / 2.0f);
            i = width;
        }
        this.proxy = new Proxy(context, snapshot);
        this.s.dragLayer.addView(this.proxy, new FrameLayout.LayoutParams(i, height));
        this.proxy.layout(0, 0, i, height);
        this.proxy.setX(f3 - (i / 2.0f));
        this.proxy.setY(f4 - (height / 2.0f));
        this.offX = (f - r6[0]) - f3;
        this.offY = (f2 - r6[1]) - f4;
        this.proxy.setScaleX(1.0f);
        this.proxy.setScaleY(1.0f);
        this.proxy.animate().scaleX(1.14f).scaleY(1.14f).setDuration(180L).start();
        this.source.setAlpha(0.0f);
        Util.longPress(this.proxy);
        showRemoveZone();
        this.s.requestDisallow();
        move(f, f2);
    }

    void disarm() {
        this.armed = false;
        if (this.active) {
            return;
        }
        this.item = null;
        this.source = null;
    }

    void end(float f, float f2, boolean z) {
        if (this.active) {
            this.active = false;
            LauncherApp.I.main.removeCallbacks(this.edgeRun);
            this.edgeDir = 0;
            View view = this.source;
            HomeItem homeItem = this.item;
            Target resolve = z ? null : resolve(f, f2);
            this.s.clearHovers();
            if (this.removeZone != null) {
                final View view2 = this.removeZone;
                view2.animate().alpha(0.0f).setDuration(160L).withEndAction(new Runnable() { // from class: app.personal.launcher.DragController.2
                    @Override // java.lang.Runnable
                    public void run() {
                        DragController.this.s.dragLayer.removeView(view2);
                    }
                }).start();
                this.removeZone = null;
            }
            final Proxy proxy = this.proxy;
            this.proxy = null;
            this.source = null;
            this.item = null;
            this.armed = false;
            this.overRemove = false;
            this.lastKey = -1;
            if (resolve != null && resolve.remove) {
                this.s.tempPage = false;
                proxy.animate().scaleX(0.2f).scaleY(0.2f).alpha(0.0f).setDuration(200L).withEndAction(new Runnable() { // from class: app.personal.launcher.DragController.3
                    @Override // java.lang.Runnable
                    public void run() {
                        DragController.this.s.dragLayer.removeView(proxy);
                    }
                }).start();
                this.s.removeItem(homeItem);
                Util.confirm(this.s);
                return;
            }
            if (resolve != null && resolve.valid && resolve.layout != null && resolve.folder && resolve.occupant != null) {
                final HomeItem dropIntoFolder = this.s.model.dropIntoFolder(homeItem, resolve.occupant);
                this.s.tempPage = false;
                this.s.syncHome(true);
                Util.confirm(this.s);
                if (view != null) {
                    view.setAlpha(1.0f);
                }
                this.s.post(new Runnable() { // from class: app.personal.launcher.DragController.4
                    @Override // java.lang.Runnable
                    public void run() {
                        View viewOf = DragController.this.s.viewOf(dropIntoFolder);
                        if (viewOf != null) {
                            viewOf.getLocationOnScreen(new int[2]);
                            DragController.this.s.dragLayer.getLocationOnScreen(new int[2]);
                            proxy.animate().x(((r1[0] - r2[0]) + (viewOf.getWidth() / 2.0f)) - (proxy.getWidth() / 2.0f)).y((AppIconView.iconCenterY(viewOf.getContext(), viewOf.getHeight(), true) + (r1[1] - r2[1])) - (proxy.getHeight() / 2.0f));
                        }
                        proxy.animate().scaleX(0.5f).scaleY(0.5f).alpha(0.0f).setDuration(220L).withEndAction(new Runnable() { // from class: app.personal.launcher.DragController.4.1
                            @Override // java.lang.Runnable
                            public void run() {
                                DragController.this.s.dragLayer.removeView(proxy);
                            }
                        }).start();
                    }
                });
                return;
            }
            this.s.tempPage = false;
            if (resolve == null || !resolve.valid || resolve.layout == null) {
                this.s.syncHome(false);
            } else {
                int i = homeItem.page;
                int i2 = homeItem.cx;
                int i3 = homeItem.cy;
                if (resolve.occupant != null) {
                    resolve.occupant.page = i;
                    resolve.occupant.cx = i2;
                    resolve.occupant.cy = i3;
                }
                homeItem.page = resolve.page;
                homeItem.cx = resolve.cx;
                homeItem.cy = resolve.cy;
                this.s.model.compact();
                this.s.model.save();
                this.s.syncHome(true);
                Util.confirm(this.s);
            }
            landProxy(proxy, view, homeItem);
        }
    }

    boolean isBusy() {
        return this.armed || this.active;
    }

    void move(float f, float f2) {
        int i = 1;
        if (!this.active || this.proxy == null) {
            return;
        }
        this.s.dragLayer.getLocationOnScreen(new int[2]);
        float f3 = (f - r2[0]) - this.offX;
        float f4 = (f2 - r2[1]) - this.offY;
        this.proxy.setX(f3 - (this.proxy.getWidth() / 2.0f));
        this.proxy.setY(f4 - (this.proxy.getHeight() / 2.0f));
        float f5 = this.s.getResources().getDisplayMetrics().widthPixels;
        float dpf = Util.dpf(this.s.getContext(), 28.0f);
        if (f < dpf) {
            i = -1;
        } else if (f <= f5 - dpf) {
            i = 0;
        }
        if (i != this.edgeDir) {
            LauncherApp.I.main.removeCallbacks(this.edgeRun);
            this.edgeDir = i;
            if (i != 0) {
                LauncherApp.I.main.postDelayed(this.edgeRun, 520L);
            }
        }
        Target resolve = resolve(f, f2);
        boolean z = resolve.remove;
        if (z != this.overRemove) {
            this.overRemove = z;
            if (this.removeZone != null) {
                this.removeZone.setBackground(Gfx.pill(this.s.getContext(), z ? Rows.RED : 1711276032));
            }
            Util.tick(this.proxy);
        }
        this.s.clearHoversExcept(z ? null : resolve.layout);
        if (z || resolve.layout == null) {
            this.lastKey = -1;
            return;
        }
        resolve.layout.setHover(resolve.cx, resolve.cy, this.item.sx, this.item.sy, resolve.valid, resolve.folder);
        int i2 = ((resolve.page + 2) * 10000) + (resolve.cx * 100) + resolve.cy + (resolve.folder ? 1000000 : 0);
        if (i2 != this.lastKey) {
            this.lastKey = i2;
            Util.tick(this.proxy);
        }
    }

    void stopEdgeFlip() {
        this.edgeDir = 0;
        LauncherApp.I.main.removeCallbacks(this.edgeRun);
    }
}
