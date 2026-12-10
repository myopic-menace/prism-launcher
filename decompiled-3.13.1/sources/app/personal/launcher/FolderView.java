package app.personal.launcher;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import app.personal.launcher.MenuOverlay;
import app.personal.launcher.Prompts;
import app.personal.launcher.Ui;
import java.util.ArrayList;

/* loaded from: classes.dex */
final class FolderView extends FrameLayout {
    private final LinearLayout card;
    private boolean closing;
    final HomeItem folder;
    private final LinearLayout holder;
    private final Pal pal;
    private final float pivotX;
    private final float pivotY;
    private final HomeSurface s;
    private final View scrim;
    private final ScrollView scroll;
    private final TextView title;

    FolderView(Context context, HomeSurface homeSurface, HomeItem homeItem, float f, float f2) {
        super(context);
        this.s = homeSurface;
        this.folder = homeItem;
        this.pal = HomeActivity.I.pal;
        this.pivotX = f;
        this.pivotY = f2;
        setClickable(true);
        this.scrim = new View(context);
        this.scrim.setBackgroundColor(this.pal.night ? -1207630068 : Integer.MIN_VALUE);
        this.scrim.setClickable(true);
        this.scrim.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FolderView.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                FolderView.this.s.closeFolder();
            }
        });
        addView(this.scrim, new FrameLayout.LayoutParams(-1, -1));
        this.card = new LinearLayout(context);
        this.card.setOrientation(1);
        this.card.setBackground(Gfx.stroked(this.pal.night ? -350938328 : -218103809, this.pal.night ? 956301311 : this.pal.cardStroke, Util.dpf(context, 0.8f), Util.dpf(context, 32.0f)));
        this.card.setClickable(true);
        this.card.setPadding(Util.dp(context, 8.0f), Util.dp(context, 6.0f), Util.dp(context, 8.0f), Util.dp(context, 10.0f));
        this.title = Ui.text(context, homeItem.title, 20.0f, this.pal.text, Ui.semibold());
        this.title.setGravity(17);
        this.title.setPadding(Util.dp(context, 12.0f), Util.dp(context, 14.0f), Util.dp(context, 12.0f), Util.dp(context, 8.0f));
        this.title.setClickable(true);
        this.title.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FolderView.2
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                FolderView.this.rename();
            }
        });
        this.card.addView(this.title, new LinearLayout.LayoutParams(-1, -2));
        this.scroll = new ScrollView(context);
        this.scroll.setVerticalScrollBarEnabled(false);
        this.scroll.setOverScrollMode(1);
        this.holder = new LinearLayout(context);
        this.holder.setOrientation(1);
        this.scroll.addView(this.holder, new FrameLayout.LayoutParams(-1, -2));
        this.card.addView(this.scroll, new LinearLayout.LayoutParams(-1, -2));
        addView(this.card, new FrameLayout.LayoutParams(-1, -2, 17));
        rebuild();
    }

    private int cols() {
        return Math.min(4, LauncherApp.I.prefs.homeCols());
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void rename() {
        Prompts.text(getContext(), "Rename Folder", "Name", this.folder.title, "Save", new Prompts.TextCallback() { // from class: app.personal.launcher.FolderView.3
            @Override // app.personal.launcher.Prompts.TextCallback
            public void onText(String str) {
                if (str.length() == 0) {
                    return;
                }
                FolderView.this.folder.title = str;
                FolderView.this.title.setText(str);
                FolderView.this.s.model.save();
                FolderView.this.s.refreshFolderIcon(FolderView.this.folder);
            }
        }).show();
    }

    void backProgress(float f) {
        if (this.closing) {
            return;
        }
        this.card.setPivotX(this.pivotX - this.card.getLeft());
        this.card.setPivotY(this.pivotY - this.card.getTop());
        if (f < 0.0f) {
            this.card.animate().scaleX(1.0f).scaleY(1.0f).alpha(1.0f).setDuration(220L).setInterpolator(new DecelerateInterpolator(2.0f)).start();
            this.scrim.animate().alpha(1.0f).setDuration(220L).start();
            return;
        }
        this.card.animate().cancel();
        this.scrim.animate().cancel();
        float f2 = 1.0f - (0.12f * f);
        this.card.setScaleX(f2);
        this.card.setScaleY(f2);
        this.scrim.setAlpha(1.0f - (0.4f * f));
    }

    void close(final Runnable runnable) {
        if (this.closing) {
            return;
        }
        this.closing = true;
        this.scrim.animate().alpha(0.0f).setDuration(180L).start();
        this.card.setPivotX(this.pivotX - this.card.getLeft());
        this.card.setPivotY(this.pivotY - this.card.getTop());
        this.card.animate().alpha(0.0f).scaleX(0.4f).scaleY(0.4f).setDuration(200L).setInterpolator(new AccelerateInterpolator(1.4f)).withEndAction(new Runnable() { // from class: app.personal.launcher.FolderView.7
            @Override // java.lang.Runnable
            public void run() {
                runnable.run();
            }
        }).start();
    }

    void open() {
        this.scrim.setAlpha(0.0f);
        this.scrim.animate().alpha(1.0f).setDuration(200L).start();
        this.card.setAlpha(0.0f);
        this.card.setScaleX(0.4f);
        this.card.setScaleY(0.4f);
        post(new Runnable() { // from class: app.personal.launcher.FolderView.6
            @Override // java.lang.Runnable
            public void run() {
                FolderView.this.card.setPivotX(FolderView.this.pivotX - FolderView.this.card.getLeft());
                FolderView.this.card.setPivotY(FolderView.this.pivotY - FolderView.this.card.getTop());
                FolderView.this.card.animate().alpha(1.0f).scaleX(1.0f).scaleY(1.0f).setDuration(260L).setInterpolator(new DecelerateInterpolator(2.0f)).start();
            }
        });
    }

    void rebuild() {
        Context context = getContext();
        this.holder.removeAllViews();
        ArrayList arrayList = new ArrayList();
        ArrayList arrayList2 = new ArrayList();
        for (HomeItem homeItem : this.folder.kids) {
            AppEntry find = LauncherApp.I.apps.find(homeItem.pkg, homeItem.cls, homeItem.serial);
            if (find != null) {
                arrayList.add(find);
                arrayList2.add(homeItem);
            }
        }
        int cols = cols();
        int dp = Util.dp(context, LauncherApp.I.prefs.iconSizeDp() + 34);
        Ui.FlowGrid flowGrid = new Ui.FlowGrid(context, cols, dp);
        for (int i = 0; i < arrayList.size(); i++) {
            final AppEntry appEntry = (AppEntry) arrayList.get(i);
            final HomeItem homeItem2 = (HomeItem) arrayList2.get(i);
            final AppIconView appIconView = new AppIconView(context);
            appIconView.setShine(true);
            appIconView.bind(appEntry, true);
            appIconView.setLabelStyle(this.pal.text, false);
            appIconView.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FolderView.4
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    LauncherApp.I.apps.launch(appEntry, appIconView);
                    FolderView.this.s.closeFolder();
                }
            });
            appIconView.setOnLongClickListener(new Ui.LongPress() { // from class: app.personal.launcher.FolderView.5
                @Override // android.view.View.OnLongClickListener
                public boolean onLongClick(View view) {
                    Util.longPress(view);
                    ArrayList arrayList3 = new ArrayList();
                    arrayList3.add(new MenuOverlay.Entry(11, "Move Out of Folder", false, new Runnable() { // from class: app.personal.launcher.FolderView.5.1
                        @Override // java.lang.Runnable
                        public void run() {
                            FolderView.this.s.model.removeFromFolder(FolderView.this.folder, homeItem2);
                            FolderView.this.s.syncHome(true);
                        }
                    }));
                    arrayList3.addAll(FolderView.this.s.appEntries(appEntry, appIconView, true, false));
                    FolderView.this.s.showMenu(appIconView, arrayList3);
                    return true;
                }
            });
            flowGrid.addView(appIconView);
        }
        this.holder.addView(flowGrid, new LinearLayout.LayoutParams(-1, -2));
        int i2 = (int) (getResources().getDisplayMetrics().heightPixels * 0.56f);
        ViewGroup.LayoutParams layoutParams = this.scroll.getLayoutParams();
        layoutParams.height = Math.min((((arrayList.size() + cols) - 1) / cols) * dp, i2);
        this.scroll.setLayoutParams(layoutParams);
        FrameLayout.LayoutParams layoutParams2 = (FrameLayout.LayoutParams) this.card.getLayoutParams();
        layoutParams2.leftMargin = Util.dp(context, 20.0f) + this.s.insetLeftPx();
        layoutParams2.rightMargin = Util.dp(context, 20.0f) + this.s.insetRightPx();
        this.card.setLayoutParams(layoutParams2);
    }
}
