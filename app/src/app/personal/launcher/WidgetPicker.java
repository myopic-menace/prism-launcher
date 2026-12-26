package app.personal.launcher;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RemoteViews;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lists installed widgets, grouped by app. */
public class WidgetPicker extends ListPane {
    private final HomeItem stack;

    public WidgetPicker(Context c) {
        this(c, null);
    }

    /** @param stack when non-null, picked widgets go into this Smart Stack */
    public WidgetPicker(Context c, HomeItem stack) {
        this(c, stack, null);
    }

    /** @param first an app (its package) whose widgets come before everything else */
    WidgetPicker(Context c, HomeItem stack, String first) {
        super(c, stack == null ? "Widgets" : "Add to Stack");
        this.stack = stack;
        this.first = first;
        build();
    }

    private final String first;

    /** Whether this app has widgets that can go on Home. */
    static boolean has(Context c, AppEntry e) {
        if (e.isPrivate || !android.os.Process.myUserHandle().equals(e.user)) return false;
        try {
            for (AppWidgetProviderInfo i : AppWidgetManager.getInstance(c).getInstalledProvidersForPackage(e.pkg, e.user)) {
                if (offered(i)) return true;
            }
        } catch (RuntimeException ignored) {
        }
        return false;
    }

    /** False for one its app asks not to be offered here (it adds it itself, or no longer wants it). */
    private static boolean offered(AppWidgetProviderInfo i) {
        return (i.widgetFeatures & AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER) == 0;
    }

    private void section(Group g) {
        Context c = getContext();
        body.addView(Rows.sectionHeader(c, pal, g.label));
        Rows.Group rg = new Rows.Group(c, pal);
        for (int k = 0; k < g.list.size(); k++) {
            rg.add(widgetRow(g.list.get(k), g.labels.get(k), g.generated.get(k)), false);
        }
        addGroup(rg);
    }

    private void prismSection() {
        final Context c = getContext();
        body.addView(Rows.sectionHeader(c, pal, "Prism"));
        Rows.Group g = new Rows.Group(c, pal);
        if (stack == null) {
            g.add(prismRow(Glyphs.STACK, "Smart Stack", "Several widgets in one place; swipe to flip", "stack"), false);
        }
        for (String[] k : PrismCards.KINDS) g.add(prismRow(PrismCards.glyph(k[0]), k[1], k[2], k[0]), false);
        addGroup(g);
    }

    private View prismRow(int glyph, String title, String sub, final String what) {
        final Context c = getContext();
        int[] cell = cellPx();
        int[] span = PrismCards.span(what);
        int sx = span[0], sy = span[1];
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(Util.dp(c, Rows.IN_DP), Util.dp(c, 14), Util.dp(c, Rows.IN_DP), Util.dp(c, 14));
        // the card itself, as it will look on Home, with fictional content (Duskfall section 13: a
        // picker never shows your notes or headlines)
        int gap = 2 * Util.dp(c, CellLayout.INSET_DP);
        PreviewBox box = new PreviewBox(c, sx * cell[0] - gap, sy * cell[1] - gap);
        box.setBackground(previewWell(c));
        box.setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
        try {
            box.showWidget(PrismCards.preview(c, what), false);
        } catch (Throwable ignored) {
            // no preview is better than no picker
        }
        r.addView(box, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout bottom = new LinearLayout(c);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        boolean big = Ui.bigText(c);
        col.addView(Ui.ellipsized(c, title, 15f, pal.text, Fonts.jost(400), big ? 2 : 1));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-2, -2);
        sl.topMargin = Util.dp(c, 2);
        col.addView(Ui.ellipsized(c, sub, 13f, pal.text2, null, big ? 5 : 2), sl);
        bottom.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        bottom.addView(gridSize(c, sx, sy));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.topMargin = Util.dp(c, 12);
        r.addView(bottom, blp);
        r.setContentDescription(title + ", " + sx + " by " + sy + ". Add to Home");
        r.setClickable(true);
        Rows.dim(r);
        r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
                HomeSurface hs = HomeActivity.I.surface;
                if (stack != null) {
                    hs.addCardToStack(stack, "note".equals(what) ? "note:" + hs.freshNoteId() : what);
                    StackEditor.refreshOpen();
                } else {
                    hs.addPrismWidget(what);
                }
            }
        });
        return r;
    }

    /** The well a preview sits in: a quiet white-4% panel with 12dp corners. */
    private static android.graphics.drawable.Drawable previewWell(Context c) {
        return Gfx.round(0x0AFFFFFF, Util.dpf(c, Aurora.R_BTN));
    }

    /** The widget's grid size ("4 × 2") in tabular figures, then the add glyph. */
    private View gridSize(Context c, int sx, int sy) {
        LinearLayout g = new LinearLayout(c);
        g.setOrientation(LinearLayout.HORIZONTAL);
        g.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.TextView t = Ui.text(c, sx + " × " + sy, 15f, pal.text2, Fonts.jost(400));
        t.setFontFeatureSettings("tnum");
        g.addView(t);
        Ui.IconButton plus = new Ui.IconButton(c, Glyphs.PLUS, pal.text, 22f);
        plus.setClickable(false);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(Util.dp(c, 30), Util.dp(c, 30));
        pl.leftMargin = Util.dp(c, 10);
        g.addView(plus, pl);
        return g;
    }

    private static final class Group {
        String label;
        List<AppWidgetProviderInfo> list = new ArrayList<AppWidgetProviderInfo>();
        List<String> labels = new ArrayList<String>();
        /** Previews the system made from the widget itself (null where there's none). */
        List<RemoteViews> generated = new ArrayList<RemoteViews>();
    }

    /**
     * The Prism section shows at once; the installed widgets are listed off the UI thread (asking
     * every app for its widgets and labels is slow), and each preview image loads on its own.
     */
    private void build() {
        final Context c = getContext();
        if (first == null) prismSection();
        final View loading = Ui.text(c, "Loading widgets…", 14f, pal.text3, null);
        loading.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 18), Util.dp(c, Aurora.PAD_DP), 0);
        body.addView(loading);
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                PackageManager pm = c.getPackageManager();
                AppWidgetManager awm = AppWidgetManager.getInstance(c);
                List<AppWidgetProviderInfo> all;
                try {
                    all = awm.getInstalledProviders();
                } catch (Exception e) {
                    all = new ArrayList<AppWidgetProviderInfo>();
                }
                Map<String, Group> groups = new LinkedHashMap<String, Group>();
                for (AppWidgetProviderInfo i : all) {
                    if (!offered(i)) continue;
                    String pkg = i.provider.getPackageName();
                    Group g = groups.get(pkg);
                    if (g == null) {
                        g = new Group();
                        try {
                            g.label = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
                        } catch (Exception e) {
                            g.label = pkg;
                        }
                        groups.put(pkg, g);
                    }
                    g.list.add(i);
                    String label;
                    try {
                        label = i.loadLabel(pm);
                    } catch (Exception e) {
                        label = i.provider.getShortClassName();
                    }
                    g.labels.add(label);
                    RemoteViews gen = null;
                    try {
                        // a live-looking preview the app (or system) generated, when there is one
                        if ((i.generatedPreviewCategories & AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) != 0) {
                            gen = awm.getWidgetPreview(i.provider, i.getProfile(), AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN);
                        }
                    } catch (Throwable ignored) {
                    }
                    g.generated.add(gen);
                }
                final Group wanted = first == null ? null : groups.remove(first);
                final List<Group> sorted = new ArrayList<Group>(groups.values());
                final Collator col = Collator.getInstance();
                Collections.sort(sorted, new Comparator<Group>() {
                    @Override
                    public int compare(Group a, Group b) {
                        return col.compare(a.label, b.label);
                    }
                });
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (HomeActivity.I == null || !isAttachedToWindow()) return;
                        body.removeView(loading);
                        if (wanted != null) section(wanted);
                        if (first != null) prismSection();
                        if (sorted.isEmpty() && wanted == null) {
                            View none = Ui.text(c, "Your apps don’t offer any widgets.", 15f, pal.text2, null);
                            none.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 18), Util.dp(c, Aurora.PAD_DP), 0);
                            body.addView(none, new LinearLayout.LayoutParams(-1, -2));
                            return;
                        }
                        for (Group g : sorted) section(g);
                        pump();
                    }
                });
            }
        });
    }

    /** The cells a widget starts with on Home. */
    static int[] span(Context c, AppWidgetProviderInfo info) {
        if (info.targetCellWidth > 0 && info.targetCellHeight > 0) {
            return new int[]{Util.clampi(info.targetCellWidth, 1, HomeModel.cols()),
                Util.clampi(info.targetCellHeight, 1, HomeModel.rows())};
        }
        float d = c.getResources().getDisplayMetrics().density;
        float cw = 92f, ch = 108f;
        HomeActivity a = HomeActivity.I;
        CellLayout cl = a == null || a.surface == null ? null : a.surface.currentPageLayout();
        if (cl != null && cl.getWidth() > 0) {
            cw = cl.cellW() / d;
            ch = cl.cellH() / d;
        }
        float minW = info.minWidth / d, minH = info.minHeight / d;
        int sx = (int) Math.ceil(minW / cw), sy = (int) Math.ceil(minH / ch);
        return new int[]{Util.clampi(sx, 1, HomeModel.cols()), Util.clampi(sy, 1, HomeModel.rows())};
    }

    // ---------------------------------------------------------------- previews

    /** Previews still to be drawn, top first; one is drawn per frame so scrolling stays smooth. */
    private final List<Runnable> pending = new ArrayList<Runnable>();
    private final Runnable pumper = new Runnable() {
        @Override
        public void run() {
            if (pending.isEmpty() || !isAttachedToWindow()) return;
            try {
                pending.remove(0).run();
            } catch (Throwable t) {
                // one app's broken preview never stops the others
            }
            if (!pending.isEmpty()) postOnAnimation(this);
        }
    };

    private void pump() {
        removeCallbacks(pumper);
        if (!pending.isEmpty()) postOnAnimation(pumper);
    }

    /** One cell on Home, in pixels, for drawing previews at their real size. */
    private int[] cellPx() {
        Context c = getContext();
        HomeActivity a = HomeActivity.I;
        CellLayout cl = a == null || a.surface == null ? null : a.surface.currentPageLayout();
        if (cl != null && cl.cellW() > 0 && cl.cellH() > 0) return new int[]{cl.cellW(), cl.cellH()};
        return new int[]{Util.dp(c, 92), Util.dp(c, 108)};
    }

    private View widgetRow(final AppWidgetProviderInfo info, String label, final RemoteViews generated) {
        final Context c = getContext();
        final int[] sp = span(c, info);
        int[] cell = cellPx();
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(Util.dp(c, Rows.IN_DP), Util.dp(c, 14), Util.dp(c, Rows.IN_DP), Util.dp(c, 14));

        // the preview: the widget drawn at its real size on Home, scaled to fit
        int gap = 2 * Util.dp(c, CellLayout.INSET_DP);
        final PreviewBox box = new PreviewBox(c, sp[0] * cell[0] - gap, sp[1] * cell[1] - gap);
        box.setBackground(previewWell(c));
        box.setClipToOutline(true);
        row.addView(box, new LinearLayout.LayoutParams(-1, -2));
        if (generated != null || info.previewLayout != 0) {
            pending.add(new Runnable() {
                @Override
                public void run() {
                    RemoteViews rv = generated != null ? generated : new RemoteViews(info.provider.getPackageName(), info.previewLayout);
                    android.appwidget.AppWidgetHostView hv = new android.appwidget.AppWidgetHostView(c);
                    hv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                    hv.setAppWidget(-1, info);
                    hv.setPadding(0, 0, 0, 0);
                    hv.updateAppWidget(rv);
                    box.showWidget(hv);
                }
            });
        } else {
            LauncherApp.I.io.execute(new Runnable() {
                @Override
                public void run() {
                    Drawable d = null;
                    boolean icon = false;
                    try {
                        d = info.loadPreviewImage(c, 0);
                        if (d == null) {
                            d = info.loadIcon(c, 0);
                            icon = true;
                        }
                    } catch (Exception ignored) {
                    }
                    final Drawable dd = d;
                    final boolean ic = icon;
                    LauncherApp.I.main.post(new Runnable() {
                        @Override
                        public void run() {
                            // Duskfall section 13: a provider with no preview gets a clearly labelled
                            // fallback (its icon, if any, and the words "No preview from this app")
                            box.showImage(dd, ic || dd == null);
                        }
                    });
                }
            });
        }

        LinearLayout bottom = new LinearLayout(c);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Ui.ellipsized(c, label, 15f, pal.text, Fonts.jost(400), 2));
        bottom.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        bottom.addView(gridSize(c, sp[0], sp[1]));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.topMargin = Util.dp(c, 12);
        row.addView(bottom, blp);

        row.setContentDescription(label + ", " + sp[0] + " by " + sp[1] + ". Add to Home");
        row.setClickable(true);
        Rows.dim(row);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
                HomeActivity.I.addWidget(info, sp[0], sp[1], stack);
            }
        });
        return row;
    }

    /**
     * Holds a widget preview. A live preview is laid out at the widget's real size on Home and
     * scaled down to fit, so it looks exactly as it will; a picture just fits inside. Touches go
     * to the row (the preview's own buttons do nothing here).
     */
    private static final class PreviewBox extends FrameLayout {
        private final int widgetW, widgetH, pad, minH, maxH;
        private View content;
        private boolean live;

        PreviewBox(Context c, int widgetW, int widgetH) {
            super(c);
            this.widgetW = Math.max(1, widgetW);
            this.widgetH = Math.max(1, widgetH);
            pad = Util.dp(c, 10);
            minH = Util.dp(c, 76);
            maxH = Util.dp(c, 196);
        }

        void showWidget(View v) {
            showWidget(v, true);
        }

        void showWidget(View v, boolean fade) {
            setContent(v, true, fade);
        }

        void showImage(Drawable d, boolean icon) {
            if (icon) {
                // no preview from the app: its icon, small, and a plain label saying so, so the
                // fallback never passes for a preview
                Context c = getContext();
                LinearLayout col = new LinearLayout(c);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(Gravity.CENTER);
                if (d != null) {
                    ImageView iv = new ImageView(c);
                    iv.setImageDrawable(d);
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    int s = Util.dp(c, 40);
                    col.addView(iv, new LinearLayout.LayoutParams(s, s));
                }
                android.widget.TextView t = Ui.text(c, "No preview from this app", 13f, Aurora.SUB, Fonts.jost(400));
                t.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
                tl.topMargin = Util.dp(c, d != null ? 8 : 0);
                col.addView(t, tl);
                col.setTag("icon");
                setContent(col, false, true);
                return;
            }
            // the app's picture, fitted whole: never stretched or cropped
            ImageView iv = new ImageView(getContext());
            iv.setImageDrawable(d);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            setContent(iv, false, true);
        }

        private void setContent(View v, boolean isLive, boolean fade) {
            removeAllViews();
            content = v;
            live = isLive;
            addView(v, new FrameLayout.LayoutParams(-1, -1));
            if (fade && Moon.motion()) {
                v.setAlpha(0f);
                v.animate().alpha(1f).setDuration(240).setInterpolator(Moon.FLOAT).start();
            }
        }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            float aspect = widgetW / (float) widgetH;
            int h = Math.round((w - 2 * pad) / aspect) + 2 * pad;
            h = Math.max(minH, Math.min(maxH, h));
            setMeasuredDimension(w, h);
            if (content == null) return;
            if (live) {
                content.measure(MeasureSpec.makeMeasureSpec(widgetW, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(widgetH, MeasureSpec.EXACTLY));
            } else if ("icon".equals(content.getTag())) {
                content.measure(MeasureSpec.makeMeasureSpec(Math.max(1, w - 2 * pad), MeasureSpec.AT_MOST),
                        MeasureSpec.makeMeasureSpec(Math.max(1, h - 2 * pad), MeasureSpec.AT_MOST));
            } else {
                content.measure(MeasureSpec.makeMeasureSpec(Math.max(1, w - 2 * pad), MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(Math.max(1, h - 2 * pad), MeasureSpec.EXACTLY));
            }
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            if (content == null) return;
            int w = r - l, h = b - t;
            if (live) {
                content.layout(0, 0, widgetW, widgetH);
                float s = Math.min(1f, Math.min((w - 2f * pad) / widgetW, (h - 2f * pad) / widgetH));
                content.setPivotX(0f);
                content.setPivotY(0f);
                content.setScaleX(s);
                content.setScaleY(s);
                content.setTranslationX((w - widgetW * s) / 2f);
                content.setTranslationY((h - widgetH * s) / 2f);
            } else {
                int cw = content.getMeasuredWidth(), ch = content.getMeasuredHeight();
                int x = (w - cw) / 2, y = (h - ch) / 2;
                content.layout(x, y, x + cw, y + ch);
            }
        }

        @Override
        public boolean onInterceptTouchEvent(android.view.MotionEvent e) {
            return true;
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent e) {
            return false;
        }
    }
}
