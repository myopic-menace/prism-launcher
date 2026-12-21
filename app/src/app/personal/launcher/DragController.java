package app.personal.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Long-press drag of icons and widgets between pages and the dock. */
final class DragController {
    /** The floating copy of the dragged thing. */
    static final class Proxy extends View {
        private final Bitmap bmp;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        Proxy(Context c, Bitmap b) {
            super(c);
            bmp = b;
            setElevation(Util.dpf(c, 14f));
        }

        private final android.graphics.Rect dst = new android.graphics.Rect();

        @Override
        protected void onDraw(Canvas c) {
            dst.set(0, 0, getWidth(), getHeight());
            c.drawBitmap(bmp, null, dst, paint);
        }
    }

    static final class Target {
        CellLayout layout;
        int page, cx, cy;
        boolean remove, valid, folder;
        HomeItem occupant;
    }

    private final HomeSurface s;
    HomeItem item;
    View source;
    boolean armed, active;
    private Proxy proxy;
    private View removeZone;
    private TextView removeLabel;
    private Ui.IconButton removeGlyph;
    private float offX, offY; // finger offset from proxy centre
    private int lastKey = -1;
    private int edgeDir;
    private boolean overRemove;
    private final Runnable edgeRun = new Runnable() {
        @Override
        public void run() {
            if (!active || edgeDir == 0) return;
            s.stepPage(edgeDir);
            LauncherApp.I.main.postDelayed(this, 750);
        }
    };

    DragController(HomeSurface s) {
        this.s = s;
    }

    /** Stops edge page-flipping (Home is going away). */
    void stopEdgeFlip() {
        edgeDir = 0;
        LauncherApp.I.main.removeCallbacks(edgeRun);
    }

    boolean isBusy() {
        return armed || active;
    }

    void arm(View v, HomeItem it) {
        source = v;
        item = it;
        armed = true;
    }

    void disarm() {
        armed = false;
        if (!active) {
            item = null;
            source = null;
        }
    }

    private Bitmap snapshot(View v) {
        if (v instanceof AppIconView && ((AppIconView) v).iconBitmap() != null) {
            return ((AppIconView) v).iconBitmap();
        }
        int w = Math.max(1, v.getWidth()), h = Math.max(1, v.getHeight());
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        try {
            v.draw(c);
        } catch (Throwable t) {
            // some widgets can't be drawn off-screen: drag a plain glass shape instead
            b.eraseColor(0);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0x80202838);
            float r = Util.dpf(v.getContext(), Aurora.R_CARD);
            c.drawRoundRect(new android.graphics.RectF(0, 0, w, h), r, r, p);
        }
        return b;
    }

    void begin(float rawX, float rawY) {
        if (!armed || source == null || item == null) return;
        armed = false;
        active = true;
        s.dismissMenu();
        // an undo offered earlier no longer applies once the layout changes again
        if (HomeActivity.I != null && HomeActivity.I.hud != null) HomeActivity.I.hud.commit();
        Context c = s.getContext();
        int[] loc = new int[2];
        source.getLocationOnScreen(loc);
        int[] dl = new int[2];
        s.dragLayer.getLocationOnScreen(dl);
        Bitmap bmp = snapshot(source);
        int pw, ph;
        float cx, cy;
        if (source instanceof AppIconView) {
            pw = ph = LauncherApp.I.icons.sizePx;
            AppIconView av = (AppIconView) source;
            cx = loc[0] - dl[0] + source.getWidth() / 2f;
            cy = loc[1] - dl[1] + AppIconView.iconCenterY(c, source.getHeight(), av.labelShown());
        } else {
            pw = source.getWidth();
            ph = source.getHeight();
            cx = loc[0] - dl[0] + pw / 2f;
            cy = loc[1] - dl[1] + ph / 2f;
        }
        proxy = new Proxy(c, bmp);
        s.dragLayer.addView(proxy, new FrameLayout.LayoutParams(pw, ph));
        proxy.layout(0, 0, pw, ph);
        proxy.setX(cx - pw / 2f);
        proxy.setY(cy - ph / 2f);
        offX = rawX - dl[0] - cx;
        offY = rawY - dl[1] - cy;
        proxy.setScaleX(1f);
        proxy.setScaleY(1f);
        proxy.animate().scaleX(1.14f).scaleY(1.14f).setDuration(180).start();
        source.setAlpha(0f);
        Util.longPress(proxy);
        showRemoveZone();
        s.requestDisallow();
        move(rawX, rawY);
    }

    private void showRemoveZone() {
        Context c = s.getContext();
        LinearLayout z = new LinearLayout(c);
        z.setOrientation(LinearLayout.HORIZONTAL);
        z.setGravity(Gravity.CENTER);
        z.setBackground(GlassDrawable.home(c, Aurora.R_BTN).frosted());
        removeLabel = Ui.text(c, item.isStack() ? "Remove stack" : (item.isBlock() ? "Remove widget" : "Remove from Home"), 14f,
                Aurora.TEXT, Ui.semibold());
        removeGlyph = new Ui.IconButton(c, Glyphs.TRASH, Aurora.TEXT, 18f);
        removeGlyph.setClickable(false);
        z.addView(removeGlyph, new LinearLayout.LayoutParams(Util.dp(c, 20), Util.dp(c, 20)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = Util.dp(c, 8);
        z.addView(removeLabel, lp);
        z.setPadding(Util.dp(c, 18), 0, Util.dp(c, 20), 0);
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(-2, Util.dp(c, 40), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        flp.topMargin = HomeActivity.I.insetTop + Util.dp(c, 4);
        s.dragLayer.addView(z, flp);
        z.setAlpha(0f);
        z.setTranslationY(-Util.dpf(c, 20f));
        z.animate().alpha(1f).translationY(0f).setDuration(220).start();
        removeZone = z;
    }

    void move(float rawX, float rawY) {
        if (!active || proxy == null) return;
        int[] dl = new int[2];
        s.dragLayer.getLocationOnScreen(dl);
        float cx = rawX - dl[0] - offX, cy = rawY - dl[1] - offY;
        proxy.setX(cx - proxy.getWidth() / 2f);
        proxy.setY(cy - proxy.getHeight() / 2f);

        // edge page flipping
        float w = s.getResources().getDisplayMetrics().widthPixels;
        float edge = Util.dpf(s.getContext(), 28f);
        int dir = rawX < edge ? -1 : (rawX > w - edge ? 1 : 0);
        if (dir != edgeDir) {
            LauncherApp.I.main.removeCallbacks(edgeRun);
            edgeDir = dir;
            if (dir != 0) LauncherApp.I.main.postDelayed(edgeRun, 520);
        }

        Target t = resolve(rawX, rawY);
        boolean rem = t.remove;
        if (rem != overRemove) {
            overRemove = rem;
            if (removeZone != null) {
                // about to be removed: the pill fills with the danger colour, its words turn dark on it
                removeZone.setBackground(rem ? Gfx.round(HomeActivity.I.pal.danger, Util.dpf(s.getContext(), Aurora.R_BTN))
                        : GlassDrawable.home(s.getContext(), Aurora.R_BTN).frosted());
                removeLabel.setTextColor(rem ? Aurora.INK : Aurora.TEXT);
                removeGlyph.setColor(rem ? Aurora.INK : Aurora.TEXT);
            }
            Util.tick(proxy);
        }
        // only the page under the finger keeps a hover; leave it alone so it redraws only when the cell changes
        s.clearHoversExcept(rem ? null : t.layout);
        if (!rem && t.layout != null) {
            t.layout.setHover(t.cx, t.cy, item.sx, item.sy, t.valid, t.folder);
            int key = (t.page + 2) * 10000 + t.cx * 100 + t.cy + (t.folder ? 1000000 : 0);
            if (key != lastKey) {
                lastKey = key;
                Util.tick(proxy);
            }
        } else {
            lastKey = -1;
        }
    }

    private Target resolve(float rawX, float rawY) {
        Target t = new Target();
        Context c = s.getContext();
        // the pill and a little under it, so the first row of Home stays free to drop on
        if (rawY < HomeActivity.I.insetTop + Util.dp(c, 52)) {
            t.remove = true;
            return t;
        }
        boolean widget = item.isBlock();
        float fx = proxy.getX() + proxy.getWidth() / 2f, fy = proxy.getY() + proxy.getHeight() / 2f;
        int[] dl = new int[2];
        s.dragLayer.getLocationOnScreen(dl);
        float sx = fx + dl[0], sy = fy + dl[1];
        int[] dloc = new int[2];
        s.dockBox.getLocationOnScreen(dloc);
        boolean dock = !widget && sy > dloc[1] - Util.dp(c, 10);
        CellLayout layout = dock ? s.dockLayout : s.currentPageLayout();
        if (layout == null) return t;
        int page = dock ? HomeItem.DOCK : s.currentModelPage();
        int[] ll = new int[2];
        layout.getLocationOnScreen(ll);
        float px = sx - ll[0], py = sy - ll[1];
        if (widget) {
            px = proxy.getX() + dl[0] - ll[0] + layout.cellW() / 2f;
            py = proxy.getY() + dl[1] - ll[1] + layout.cellH() / 2f;
        }
        int[] cell = layout.cellAt(px, py);
        if (cell == null) {
            // clamp to the nearest cell so the target does not flicker at the grid border
            int cw = layout.cellW(), ch = layout.cellH();
            int cxx = Util.clampi((int) ((px - layout.getPaddingLeft()) / cw), 0, layout.cols - 1);
            int cyy = Util.clampi((int) ((py - layout.getPaddingTop()) / ch), 0, layout.rows - 1);
            cell = new int[]{cxx, cyy};
        }
        int cx = cell[0], cy = cell[1];
        if (widget) {
            cx = Util.clampi(cx, 0, layout.cols - item.sx);
            cy = Util.clampi(cy, 0, layout.rows - item.sy);
        }
        t.layout = layout;
        t.page = page;
        t.cx = cx;
        t.cy = cy;
        HomeModel m = s.model;
        if (m.isFree(page, cx, cy, item.sx, item.sy, item)) {
            t.valid = true;
        } else if (!widget) {
            HomeItem occ = m.itemAt(page, cx, cy, item);
            if (occ != null && (occ.type == HomeItem.APP || occ.type == HomeItem.FOLDER)) {
                t.valid = true;
                t.occupant = occ;
                if (!dock && item.type == HomeItem.APP && LauncherApp.I.prefs.folders()) {
                    int cw = layout.cellW(), ch = layout.cellH();
                    float icx = layout.getPaddingLeft() + occ.cx * cw + cw / 2f;
                    float icy = layout.getPaddingTop() + occ.cy * ch + AppIconView.iconCenterY(c, ch, LauncherApp.I.prefs.labels());
                    float dx = px - icx, dy = py - icy;
                    float lim = Math.min(cw, ch) * 0.34f;
                    if (dx * dx + dy * dy <= lim * lim) t.folder = true;
                }
            }
        }
        return t;
    }

    void end(float rawX, float rawY, boolean cancel) {
        if (!active) return;
        active = false;
        LauncherApp.I.main.removeCallbacks(edgeRun);
        edgeDir = 0;
        final View src = source;
        final HomeItem it = item;
        Target t = cancel ? null : resolve(rawX, rawY);
        s.clearHovers();
        if (removeZone != null) {
            final View rz = removeZone;
            rz.animate().alpha(0f).setDuration(160).withEndAction(new Runnable() {
                @Override
                public void run() {
                    s.dragLayer.removeView(rz);
                }
            }).start();
            removeZone = null;
        }
        final Proxy px = proxy;
        proxy = null;
        source = null;
        item = null;
        armed = false;
        overRemove = false;
        lastKey = -1;
        if (t != null && t.remove) {
            s.tempPage = false;
            px.animate().scaleX(0.2f).scaleY(0.2f).alpha(0f).setDuration(200).withEndAction(new Runnable() {
                @Override
                public void run() {
                    s.dragLayer.removeView(px);
                }
            }).start();
            s.removeItem(it);
            Util.confirm(s);
            return;
        }
        if (t != null && t.valid && t.layout != null && t.folder && t.occupant != null) {
            final HomeItem fo = s.model.dropIntoFolder(it, t.occupant);
            s.tempPage = false;
            s.syncHome(true);
            Util.confirm(s);
            if (src != null) src.setAlpha(1f);
            s.post(new Runnable() {
                @Override
                public void run() {
                    View fv = s.viewOf(fo);
                    if (fv != null) {
                        int[] loc = new int[2], dl = new int[2];
                        fv.getLocationOnScreen(loc);
                        s.dragLayer.getLocationOnScreen(dl);
                        px.animate().x(loc[0] - dl[0] + fv.getWidth() / 2f - px.getWidth() / 2f)
                                .y(loc[1] - dl[1] + AppIconView.iconCenterY(fv.getContext(), fv.getHeight(), LauncherApp.I.prefs.labels() && !fo.isDock()) - px.getHeight() / 2f);
                    }
                    px.animate().scaleX(0.5f).scaleY(0.5f).alpha(0f).setDuration(220).withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            s.dragLayer.removeView(px);
                        }
                    }).start();
                }
            });
            return;
        }
        s.tempPage = false;
        if (t != null && t.valid && t.layout != null) {
            int op = it.page, ox = it.cx, oy = it.cy;
            if (t.occupant != null) {
                t.occupant.page = op;
                t.occupant.cx = ox;
                t.occupant.cy = oy;
            }
            it.page = t.page;
            it.cx = t.cx;
            it.cy = t.cy;
            s.model.compact();
            s.model.save();
            s.syncHome(true);
            Util.confirm(s);
        } else {
            s.syncHome(false);
        }
        landProxy(px, src, it);
    }

    /** After layout, fly the proxy into the final cell and reveal the real view. */
    private void landProxy(final Proxy px, final View src, final HomeItem it) {
        s.post(new Runnable() {
            @Override
            public void run() {
                View v = s.viewOf(it);
                if (v == null || v.getWidth() == 0) {
                    s.dragLayer.removeView(px);
                    if (src != null) src.setAlpha(1f);
                    return;
                }
                int[] loc = new int[2], dl = new int[2];
                v.getLocationOnScreen(loc);
                s.dragLayer.getLocationOnScreen(dl);
                float cx, cy;
                if (v instanceof AppIconView) {
                    cx = loc[0] - dl[0] + v.getWidth() / 2f;
                    cy = loc[1] - dl[1] + AppIconView.iconCenterY(v.getContext(), v.getHeight(),
                            ((AppIconView) v).labelShown());
                } else {
                    cx = loc[0] - dl[0] + v.getWidth() / 2f;
                    cy = loc[1] - dl[1] + v.getHeight() / 2f;
                }
                v.setAlpha(0f);
                final View fv = v;
                px.animate().x(cx - px.getWidth() / 2f).y(cy - px.getHeight() / 2f).scaleX(1f).scaleY(1f)
                        .setDuration(260).setInterpolator(new android.view.animation.DecelerateInterpolator(2f))
                        .withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                fv.setAlpha(1f);
                                if (src != null) src.setAlpha(1f);
                                s.dragLayer.removeView(px);
                            }
                        }).start();
            }
        });
    }
}
