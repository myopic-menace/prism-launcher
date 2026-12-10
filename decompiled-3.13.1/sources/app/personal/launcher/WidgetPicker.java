package app.personal.launcher;

import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.TextView;
import app.personal.launcher.Rows;
import app.personal.launcher.Ui;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;

/* loaded from: classes.dex */
public class WidgetPicker extends ListPane {
    private static final String PREVIEW_NOTE = "picker_preview";
    private final List<Runnable> pending;
    private final Runnable pumper;
    private final HomeItem stack;

    private static final class Group {
        List<RemoteViews> generated;
        String label;
        List<String> labels;
        List<AppWidgetProviderInfo> list;

        private Group() {
            this.list = new ArrayList();
            this.labels = new ArrayList();
            this.generated = new ArrayList();
        }
    }

    private static final class PreviewBox extends FrameLayout {
        private View content;
        private boolean live;
        private final int maxH;
        private final int minH;
        private final int pad;
        private final int widgetH;
        private final int widgetW;

        PreviewBox(Context context, int i, int i2) {
            super(context);
            this.widgetW = Math.max(1, i);
            this.widgetH = Math.max(1, i2);
            this.pad = Util.dp(context, 10.0f);
            this.minH = Util.dp(context, 76.0f);
            this.maxH = Util.dp(context, 196.0f);
        }

        private void setContent(View view, boolean z, boolean z2) {
            removeAllViews();
            this.content = view;
            this.live = z;
            addView(view, new FrameLayout.LayoutParams(-1, -1));
            if (z2) {
                view.setAlpha(0.0f);
                view.animate().alpha(1.0f).setDuration(180L).start();
            }
        }

        @Override // android.view.ViewGroup
        public boolean onInterceptTouchEvent(MotionEvent motionEvent) {
            return true;
        }

        @Override // android.widget.FrameLayout, android.view.ViewGroup, android.view.View
        protected void onLayout(boolean z, int i, int i2, int i3, int i4) {
            if (this.content == null) {
                return;
            }
            int i5 = i3 - i;
            int i6 = i4 - i2;
            if (!this.live) {
                int measuredWidth = this.content.getMeasuredWidth();
                int measuredHeight = this.content.getMeasuredHeight();
                int i7 = (i5 - measuredWidth) / 2;
                int i8 = (i6 - measuredHeight) / 2;
                this.content.layout(i7, i8, measuredWidth + i7, measuredHeight + i8);
                return;
            }
            this.content.layout(0, 0, this.widgetW, this.widgetH);
            float min = Math.min(1.0f, Math.min((i5 - (this.pad * 2.0f)) / this.widgetW, (i6 - (this.pad * 2.0f)) / this.widgetH));
            this.content.setPivotX(0.0f);
            this.content.setPivotY(0.0f);
            this.content.setScaleX(min);
            this.content.setScaleY(min);
            this.content.setTranslationX((i5 - (this.widgetW * min)) / 2.0f);
            this.content.setTranslationY((i6 - (min * this.widgetH)) / 2.0f);
        }

        @Override // android.widget.FrameLayout, android.view.View
        protected void onMeasure(int i, int i2) {
            int size = View.MeasureSpec.getSize(i);
            int max = Math.max(this.minH, Math.min(this.maxH, Math.round((size - (this.pad * 2)) / (this.widgetW / this.widgetH)) + (this.pad * 2)));
            setMeasuredDimension(size, max);
            if (this.content == null) {
                return;
            }
            if (this.live) {
                this.content.measure(View.MeasureSpec.makeMeasureSpec(this.widgetW, 1073741824), View.MeasureSpec.makeMeasureSpec(this.widgetH, 1073741824));
            } else if (!"icon".equals(this.content.getTag())) {
                this.content.measure(View.MeasureSpec.makeMeasureSpec(Math.max(1, size - (this.pad * 2)), 1073741824), View.MeasureSpec.makeMeasureSpec(Math.max(1, max - (this.pad * 2)), 1073741824));
            } else {
                int dp = Util.dp(getContext(), 44.0f);
                this.content.measure(View.MeasureSpec.makeMeasureSpec(dp, 1073741824), View.MeasureSpec.makeMeasureSpec(dp, 1073741824));
            }
        }

        @Override // android.view.View
        public boolean onTouchEvent(MotionEvent motionEvent) {
            return false;
        }

        void showImage(Drawable drawable, boolean z) {
            ImageView imageView = new ImageView(getContext());
            imageView.setImageDrawable(drawable);
            imageView.setScaleType(z ? ImageView.ScaleType.CENTER_INSIDE : ImageView.ScaleType.FIT_CENTER);
            if (z) {
                int dp = Util.dp(getContext(), 44.0f);
                imageView.setMaxWidth(dp);
                imageView.setMaxHeight(dp);
                imageView.setAdjustViewBounds(true);
                imageView.setTag("icon");
            }
            setContent(imageView, false, true);
        }

        void showWidget(View view) {
            showWidget(view, true);
        }

        void showWidget(View view, boolean z) {
            setContent(view, true, z);
        }
    }

    public WidgetPicker(Context context) {
        this(context, null);
    }

    public WidgetPicker(Context context, HomeItem homeItem) {
        super(context, homeItem == null ? "Widgets" : "Add to Stack");
        this.pending = new ArrayList();
        this.pumper = new Runnable() { // from class: app.personal.launcher.WidgetPicker.3
            @Override // java.lang.Runnable
            public void run() {
                if (WidgetPicker.this.pending.isEmpty() || !WidgetPicker.this.isAttachedToWindow()) {
                    return;
                }
                try {
                    ((Runnable) WidgetPicker.this.pending.remove(0)).run();
                } catch (Throwable th) {
                }
                if (WidgetPicker.this.pending.isEmpty()) {
                    return;
                }
                WidgetPicker.this.postOnAnimation(this);
            }
        };
        this.stack = homeItem;
        build();
    }

    private void build() {
        final Context context = getContext();
        prismSection();
        final TextView text = Ui.text(context, "Loading widgets…", 14.0f, this.pal.text3, null);
        text.setPadding(Util.dp(context, 24.0f), Util.dp(context, 18.0f), 0, 0);
        this.body.addView(text);
        LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.WidgetPicker.2
            @Override // java.lang.Runnable
            public void run() {
                List<AppWidgetProviderInfo> arrayList;
                String shortClassName;
                RemoteViews remoteViews;
                PackageManager packageManager = context.getPackageManager();
                AppWidgetManager appWidgetManager = AppWidgetManager.getInstance(context);
                try {
                    arrayList = appWidgetManager.getInstalledProviders();
                } catch (Exception e) {
                    arrayList = new ArrayList<>();
                }
                LinkedHashMap linkedHashMap = new LinkedHashMap();
                for (AppWidgetProviderInfo appWidgetProviderInfo : arrayList) {
                    String packageName = appWidgetProviderInfo.provider.getPackageName();
                    Group group = (Group) linkedHashMap.get(packageName);
                    if (group == null) {
                        group = new Group();
                        try {
                            group.label = String.valueOf(packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)));
                        } catch (Exception e2) {
                            group.label = packageName;
                        }
                        linkedHashMap.put(packageName, group);
                    }
                    group.list.add(appWidgetProviderInfo);
                    try {
                        shortClassName = appWidgetProviderInfo.loadLabel(packageManager);
                    } catch (Exception e3) {
                        shortClassName = appWidgetProviderInfo.provider.getShortClassName();
                    }
                    group.labels.add(shortClassName);
                    try {
                        remoteViews = (appWidgetProviderInfo.generatedPreviewCategories & 1) != 0 ? appWidgetManager.getWidgetPreview(appWidgetProviderInfo.provider, appWidgetProviderInfo.getProfile(), 1) : null;
                    } catch (Throwable th) {
                        remoteViews = null;
                    }
                    group.generated.add(remoteViews);
                }
                final ArrayList arrayList2 = new ArrayList(linkedHashMap.values());
                final Collator collator = Collator.getInstance();
                Collections.sort(arrayList2, new Comparator<Group>() { // from class: app.personal.launcher.WidgetPicker.2.1
                    @Override // java.util.Comparator
                    public int compare(Group group2, Group group3) {
                        return collator.compare(group2.label, group3.label);
                    }
                });
                LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.WidgetPicker.2.2
                    @Override // java.lang.Runnable
                    public void run() {
                        if (HomeActivity.I == null || !WidgetPicker.this.isAttachedToWindow()) {
                            return;
                        }
                        WidgetPicker.this.body.removeView(text);
                        if (arrayList2.isEmpty()) {
                            WidgetPicker.this.body.addView(Ui.text(context, "No widgets are available.", 15.0f, WidgetPicker.this.pal.text2, null), new LinearLayout.LayoutParams(-2, -2));
                            return;
                        }
                        for (Group group2 : arrayList2) {
                            WidgetPicker.this.body.addView(Rows.sectionHeader(context, WidgetPicker.this.pal, group2.label));
                            Rows.Group group3 = new Rows.Group(context, WidgetPicker.this.pal);
                            for (int i = 0; i < group2.list.size(); i++) {
                                group3.add(WidgetPicker.this.widgetRow(group2.list.get(i), group2.labels.get(i), group2.generated.get(i)), false);
                            }
                            WidgetPicker.this.addGroup(group3);
                        }
                        WidgetPicker.this.pump();
                    }
                });
            }
        });
    }

    private int[] cellPx() {
        Context context = getContext();
        HomeActivity homeActivity = HomeActivity.I;
        CellLayout currentPageLayout = (homeActivity == null || homeActivity.surface == null) ? null : homeActivity.surface.currentPageLayout();
        return (currentPageLayout == null || currentPageLayout.cellW() <= 0 || currentPageLayout.cellH() <= 0) ? new int[]{Util.dp(context, 92.0f), Util.dp(context, 108.0f)} : new int[]{currentPageLayout.cellW(), currentPageLayout.cellH()};
    }

    private View prismRow(int i, String str, String str2, final String str3) {
        Context context = getContext();
        int[] cellPx = cellPx();
        boolean equals = "note".equals(str3);
        int min = equals ? 2 : Math.min(4, HomeModel.cols());
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(Util.dp(context, 14.0f), Util.dp(context, 12.0f), Util.dp(context, 14.0f), Util.dp(context, 12.0f));
        PreviewBox previewBox = new PreviewBox(context, cellPx[0] * min, cellPx[1] * 2);
        previewBox.setBackground(Gfx.round(Util.withAlpha(this.pal.text, 13), Util.dpf(context, 18.0f)));
        previewBox.setClipToOutline(true);
        previewBox.setDescendantFocusability(393216);
        try {
            previewBox.showWidget(PrismCards.make(context, HomeItem.card(equals ? "note:picker_preview" : "feed")), false);
        } catch (Throwable th) {
        }
        linearLayout.addView(previewBox, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout linearLayout2 = new LinearLayout(context);
        linearLayout2.setOrientation(0);
        linearLayout2.setGravity(16);
        LinearLayout linearLayout3 = new LinearLayout(context);
        linearLayout3.setOrientation(1);
        linearLayout3.addView(Ui.ellipsized(context, str, 16.0f, this.pal.text, Ui.medium(), 1));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.topMargin = Util.dp(context, 2.0f);
        linearLayout3.addView(Ui.ellipsized(context, str2 + " · " + min + " × 2", 13.0f, this.pal.text2, null, 2), layoutParams);
        linearLayout2.addView(linearLayout3, new LinearLayout.LayoutParams(0, -2, 1.0f));
        Ui.IconButton iconButton = new Ui.IconButton(context, 7, this.pal.accent, 22.0f);
        iconButton.setClickable(false);
        linearLayout2.addView(iconButton, new LinearLayout.LayoutParams(Util.dp(context, 30.0f), Util.dp(context, 30.0f)));
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams2.topMargin = Util.dp(context, 10.0f);
        linearLayout.addView(linearLayout2, layoutParams2);
        linearLayout.setContentDescription(str);
        linearLayout.setClickable(true);
        Rows.dim(linearLayout);
        linearLayout.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.WidgetPicker.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                WidgetPicker.this.dismiss();
                HomeSurface homeSurface = HomeActivity.I.surface;
                if (WidgetPicker.this.stack == null) {
                    homeSurface.addPrismWidget(str3);
                } else {
                    homeSurface.addCardToStack(WidgetPicker.this.stack, "note".equals(str3) ? "note:" + homeSurface.freshNoteId() : "feed");
                    StackEditor.refreshOpen();
                }
            }
        });
        return linearLayout;
    }

    private void prismSection() {
        Context context = getContext();
        this.body.addView(Rows.sectionHeader(context, this.pal, "Prism"));
        Rows.Group group = new Rows.Group(context, this.pal);
        if (this.stack == null) {
            group.add(prismRow(37, "Smart Stack", "Several widgets in one place; swipe to flip", "stack"), false);
        }
        group.add(prismRow(36, "Quick Note", "Jot something down, right on Home", "note"), false);
        group.add(prismRow(16, "Feed Headlines", "The newest unread articles", "feed"), false);
        addGroup(group);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void pump() {
        removeCallbacks(this.pumper);
        if (this.pending.isEmpty()) {
            return;
        }
        postOnAnimation(this.pumper);
    }

    private int[] span(AppWidgetProviderInfo appWidgetProviderInfo) {
        Context context = getContext();
        if (appWidgetProviderInfo.targetCellWidth > 0 && appWidgetProviderInfo.targetCellHeight > 0) {
            return new int[]{Util.clampi(appWidgetProviderInfo.targetCellWidth, 1, HomeModel.cols()), Util.clampi(appWidgetProviderInfo.targetCellHeight, 1, HomeModel.rows())};
        }
        float f = context.getResources().getDisplayMetrics().density;
        float f2 = 92.0f;
        float f3 = 108.0f;
        HomeActivity homeActivity = HomeActivity.I;
        CellLayout currentPageLayout = (homeActivity == null || homeActivity.surface == null) ? null : homeActivity.surface.currentPageLayout();
        if (currentPageLayout != null && currentPageLayout.getWidth() > 0) {
            f2 = currentPageLayout.cellW() / f;
            f3 = currentPageLayout.cellH() / f;
        }
        return new int[]{Util.clampi((int) Math.ceil((appWidgetProviderInfo.minWidth / f) / f2), 1, HomeModel.cols()), Util.clampi((int) Math.ceil((appWidgetProviderInfo.minHeight / f) / f3), 1, HomeModel.rows())};
    }

    /* JADX INFO: Access modifiers changed from: private */
    public View widgetRow(final AppWidgetProviderInfo appWidgetProviderInfo, String str, final RemoteViews remoteViews) {
        final Context context = getContext();
        final int[] span = span(appWidgetProviderInfo);
        int[] cellPx = cellPx();
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(Util.dp(context, 14.0f), Util.dp(context, 12.0f), Util.dp(context, 14.0f), Util.dp(context, 12.0f));
        final PreviewBox previewBox = new PreviewBox(context, span[0] * cellPx[0], cellPx[1] * span[1]);
        previewBox.setBackground(Gfx.round(Util.withAlpha(this.pal.text, 13), Util.dpf(context, 18.0f)));
        previewBox.setClipToOutline(true);
        linearLayout.addView(previewBox, new LinearLayout.LayoutParams(-1, -2));
        if (remoteViews == null && appWidgetProviderInfo.previewLayout == 0) {
            LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.WidgetPicker.5
                @Override // java.lang.Runnable
                public void run() {
                    final boolean z = false;
                    final Drawable drawable = null;
                    try {
                        drawable = appWidgetProviderInfo.loadPreviewImage(context, 0);
                        if (drawable == null) {
                            drawable = appWidgetProviderInfo.loadIcon(context, 0);
                            z = true;
                        }
                    } catch (Exception e) {
                    }
                    if (drawable != null) {
                        LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.WidgetPicker.5.1
                            @Override // java.lang.Runnable
                            public void run() {
                                previewBox.showImage(drawable, z);
                            }
                        });
                    }
                }
            });
        } else {
            this.pending.add(new Runnable() { // from class: app.personal.launcher.WidgetPicker.4
                @Override // java.lang.Runnable
                public void run() {
                    RemoteViews remoteViews2 = remoteViews != null ? remoteViews : new RemoteViews(appWidgetProviderInfo.provider.getPackageName(), appWidgetProviderInfo.previewLayout);
                    AppWidgetHostView appWidgetHostView = new AppWidgetHostView(context);
                    appWidgetHostView.setImportantForAccessibility(4);
                    appWidgetHostView.setAppWidget(-1, appWidgetProviderInfo);
                    appWidgetHostView.setPadding(0, 0, 0, 0);
                    appWidgetHostView.updateAppWidget(remoteViews2);
                    previewBox.showWidget(appWidgetHostView);
                }
            });
        }
        LinearLayout linearLayout2 = new LinearLayout(context);
        linearLayout2.setOrientation(0);
        linearLayout2.setGravity(16);
        LinearLayout linearLayout3 = new LinearLayout(context);
        linearLayout3.setOrientation(1);
        linearLayout3.addView(Ui.ellipsized(context, str, 16.0f, this.pal.text, Ui.medium(), 2));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.topMargin = Util.dp(context, 2.0f);
        linearLayout3.addView(Ui.text(context, span[0] + " × " + span[1], 13.0f, this.pal.text2, null), layoutParams);
        linearLayout2.addView(linearLayout3, new LinearLayout.LayoutParams(0, -2, 1.0f));
        Ui.IconButton iconButton = new Ui.IconButton(context, 7, this.pal.accent, 22.0f);
        iconButton.setClickable(false);
        linearLayout2.addView(iconButton, new LinearLayout.LayoutParams(Util.dp(context, 30.0f), Util.dp(context, 30.0f)));
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams2.topMargin = Util.dp(context, 10.0f);
        linearLayout.addView(linearLayout2, layoutParams2);
        linearLayout.setContentDescription(str + ", " + span[0] + " by " + span[1]);
        linearLayout.setClickable(true);
        Rows.dim(linearLayout);
        linearLayout.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.WidgetPicker.6
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                WidgetPicker.this.dismiss();
                HomeActivity.I.addWidget(appWidgetProviderInfo, span[0], span[1], WidgetPicker.this.stack);
            }
        });
        return linearLayout;
    }
}
