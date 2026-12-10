package app.personal.launcher;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.WallpaperManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.IBinder;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.personal.launcher.AppRepo;
import app.personal.launcher.HomeActivity;
import app.personal.launcher.MenuOverlay;
import app.personal.launcher.PageDots;
import app.personal.launcher.PagerView;
import app.personal.launcher.Prompts;
import app.personal.launcher.Spring;
import app.personal.launcher.Ui;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/* loaded from: classes.dex */
public class HomeSurface extends FrameLayout implements Ui.InsetsAware, AppRepo.Listener, PagerView.Listener {
    static final int DRAG = 6;
    static final int DRAWER_CLOSE = 4;
    static final int DRAWER_OPEN = 2;
    private static final int EDIT_BAR_DP = 62;
    private static final int EDIT_GAP = 8;
    static final int NONE = 0;
    static final int PAGER = 1;
    static final int SEARCH_CLOSE = 5;
    static final int SEARCH_OPEN = 3;
    private static final Comparator<ShortcutInfo> SHORTCUT_ORDER = new Comparator<ShortcutInfo>() { // from class: app.personal.launcher.HomeSurface.13
        @Override // java.util.Comparator
        public int compare(ShortcutInfo shortcutInfo, ShortcutInfo shortcutInfo2) {
            boolean isDeclaredInManifest = shortcutInfo.isDeclaredInManifest();
            return isDeclaredInManifest != shortcutInfo2.isDeclaredInManifest() ? isDeclaredInManifest ? -1 : 1 : Integer.compare(shortcutInfo.getRank(), shortcutInfo2.getRank());
        }
    };
    final HomeActivity act;
    private int axis;
    private ChargeGlow chargeGlow;
    private boolean chromeLaidOut;
    final FrameLayout dockBox;
    final CellLayout dockLayout;
    final PageDots dots;
    private boolean downOnWidget;
    private long downTime;
    private float downX;
    private float downY;
    final DragController drag;
    final FrameLayout dragLayer;
    final DrawerView drawer;
    private float drawerP;
    private final Spring drawerSpring;
    private LinearLayout editBar;
    private TextView editCount;
    private View editFolder;
    private View editMove;
    private View editRemove;
    boolean editing;
    final FeedPageView feedPage;
    private FolderView folderView;
    private HomeHeader header;
    final FrameLayout homeLayer;
    private int insetBottom;
    private int insetLeft;
    private int insetRight;
    private int insetTop;
    private boolean lastCovered;
    private int lastSettled;
    private long lastTapTime;
    private float lastTapX;
    private float lastTapY;
    private AppIconView liftView;
    private final Runnable longPressRun;
    private MenuOverlay menu;
    final HomeModel model;
    private int pageBottom;
    final List<CellLayout> pageLayouts;
    final PagerView pager;
    private final Set<HomeItem> picked;
    private View pill;
    private ResizeOverlay resizer;
    final SearchView search;
    private float searchP;
    private boolean searchResettle;
    private final Spring searchSpring;
    private ValueAnimator settle;
    private final int slop;
    private float startX;
    private float startY;
    boolean tempPage;
    private final Map<HomeItem, View> views;
    private VelocityTracker vt;
    private float wallX;
    private ValueAnimator wobble;

    public HomeSurface(HomeActivity homeActivity) {
        super(homeActivity);
        this.pageLayouts = new ArrayList();
        this.views = new IdentityHashMap();
        this.longPressRun = new Runnable() { // from class: app.personal.launcher.HomeSurface.1
            @Override // java.lang.Runnable
            public void run() {
                if (HomeSurface.this.axis != 0 || HomeSurface.this.drag.isBusy()) {
                    return;
                }
                HomeSurface.this.showHomeMenu();
            }
        };
        this.picked = Collections.newSetFromMap(new IdentityHashMap());
        this.lastSettled = -1;
        this.wallX = -1.0f;
        this.act = homeActivity;
        this.slop = (int) (ViewConfiguration.get(homeActivity).getScaledTouchSlop() * 0.9f);
        this.model = HomeModel.load(LauncherApp.I.prefs);
        this.homeLayer = new FrameLayout(homeActivity);
        addView(this.homeLayer, new FrameLayout.LayoutParams(-1, -1));
        this.pager = new PagerView(homeActivity);
        this.pager.setListener(this);
        this.homeLayer.addView(this.pager, new FrameLayout.LayoutParams(-1, -1));
        this.feedPage = new FeedPageView(homeActivity);
        this.dockBox = new FrameLayout(homeActivity);
        this.dockBox.setBackground(DockGlass.make(homeActivity));
        this.dockLayout = new CellLayout(homeActivity, 4, 1);
        this.dockLayout.setPadding(Util.dp(homeActivity, 8.0f), Util.dp(homeActivity, 6.0f), Util.dp(homeActivity, 8.0f), Util.dp(homeActivity, 6.0f));
        this.dockBox.addView(this.dockLayout, new FrameLayout.LayoutParams(-1, -1));
        this.dots = new PageDots(homeActivity);
        this.dots.setListener(new PageDots.Listener() { // from class: app.personal.launcher.HomeSurface.2
            @Override // app.personal.launcher.PageDots.Listener
            public void onDotTapped(int i) {
                if (HomeSurface.this.overlayOpen()) {
                    return;
                }
                HomeSurface.this.pager.snapTo(i, 0.0f);
            }
        });
        this.pill = makePill(homeActivity);
        this.homeLayer.addView(this.pill, new FrameLayout.LayoutParams(-1, Util.dp(homeActivity, 48.0f), 80));
        this.homeLayer.addView(this.dots, new FrameLayout.LayoutParams(-1, -2, 80));
        this.homeLayer.addView(this.dockBox, new FrameLayout.LayoutParams(-1, Util.dp(homeActivity, 88.0f), 80));
        this.chargeGlow = new ChargeGlow(homeActivity, this.dockBox);
        this.homeLayer.addView(this.chargeGlow, new FrameLayout.LayoutParams(-1, -1));
        this.drawer = new DrawerView(homeActivity, this);
        this.search = new SearchView(homeActivity, this);
        addView(this.drawer, new FrameLayout.LayoutParams(-1, -1));
        addView(this.search, new FrameLayout.LayoutParams(-1, -1));
        this.drawer.setVisibility(4);
        this.search.setVisibility(4);
        this.dragLayer = new FrameLayout(homeActivity);
        this.dragLayer.setClipChildren(false);
        addView(this.dragLayer, new FrameLayout.LayoutParams(-1, -1));
        this.drag = new DragController(this);
        this.drawerSpring = new Spring(0.46f, 0.9f, new Spring.Listener() { // from class: app.personal.launcher.HomeSurface.3
            @Override // app.personal.launcher.Spring.Listener
            public void onEnd() {
                if (HomeSurface.this.drawerP >= 0.99f) {
                    HomeSurface.this.drawer.onOpened();
                } else {
                    HomeSurface.this.drawer.onClosed();
                }
            }

            @Override // app.personal.launcher.Spring.Listener
            public void onValue(float f) {
                HomeSurface.this.setDrawerP(f);
            }
        });
        this.searchSpring = new Spring(0.46f, 0.9f, new Spring.Listener() { // from class: app.personal.launcher.HomeSurface.4
            @Override // app.personal.launcher.Spring.Listener
            public void onEnd() {
                if (HomeSurface.this.searchP < 0.99f) {
                    HomeSurface.this.search.onClosed();
                } else if (!HomeSurface.this.searchResettle) {
                    HomeSurface.this.search.onOpened();
                }
                HomeSurface.this.searchResettle = false;
            }

            @Override // app.personal.launcher.Spring.Listener
            public void onValue(float f) {
                HomeSurface.this.setSearchP(f);
            }
        });
        LauncherApp.I.apps.addListener(this);
        if (LauncherApp.I.prefs.clockHeader() && !LauncherApp.I.prefs.getBool("hdr_migrated", false)) {
            LauncherApp.I.prefs.putBool("hdr_migrated", true);
            this.model.reflow();
        }
        if (LauncherApp.I.apps.isLoaded()) {
            onAppsChanged();
        } else {
            syncHome(false);
        }
        this.pager.jumpTo(1);
    }

    private void applyOverlays() {
        float max = Math.max(this.drawerP, this.searchP);
        float f = 1.0f - (0.06f * max);
        this.homeLayer.setScaleX(f);
        this.homeLayer.setScaleY(f);
        float clamp = 1.0f - Util.clamp(max * 1.6f, 0.0f, 1.0f);
        this.homeLayer.setAlpha(clamp);
        this.homeLayer.setVisibility(clamp <= 0.01f ? 4 : 0);
        updateBlur();
    }

    private void begin(int i, float f, float f2) {
        this.axis = i;
        this.startX = f;
        this.startY = f2;
        cancelHomeLongPress();
        requestDisallow();
        switch (i) {
            case 1:
                this.pager.beginDrag();
                break;
            case 2:
                exitEdit();
                this.drawerSpring.cancel();
                if (this.drawerP < 0.02f) {
                    this.drawer.onOpening();
                    break;
                }
                break;
            case 3:
                exitEdit();
                this.searchSpring.cancel();
                if (this.searchP < 0.02f) {
                    this.search.onOpening();
                    break;
                }
                break;
            case 4:
                this.drawerSpring.cancel();
                break;
            case 5:
                this.searchSpring.cancel();
                this.search.hideKeyboard();
                break;
        }
    }

    private void buildEditBar() {
        Context context = getContext();
        Pal pal = HomeActivity.I.pal;
        this.editBar = new LinearLayout(context);
        this.editBar.setOrientation(0);
        this.editBar.setGravity(16);
        this.editBar.setPadding(Util.dp(context, 20.0f), 0, Util.dp(context, 10.0f), 0);
        this.editBar.setBackground(new GlassDrawable(1494226466, 1090519039, Util.dpf(context, 0.8f), Util.dpf(context, 26.0f)).frosted());
        this.editBar.setClickable(true);
        this.editCount = Ui.text(context, "", 14.0f, -1, Ui.semibold());
        this.editBar.addView(this.editCount, new LinearLayout.LayoutParams(0, -2, 1.0f));
        this.editMove = editButton(context, pal, 30, "Move", new Runnable() { // from class: app.personal.launcher.HomeSurface.33
            @Override // java.lang.Runnable
            public void run() {
                HomeSurface.this.chooseMoveTarget();
            }
        });
        this.editFolder = editButton(context, pal, 37, "Folder", new Runnable() { // from class: app.personal.launcher.HomeSurface.34
            @Override // java.lang.Runnable
            public void run() {
                HomeSurface.this.groupPicked();
            }
        });
        this.editRemove = editButton(context, pal, 2, "Remove", new Runnable() { // from class: app.personal.launcher.HomeSurface.35
            @Override // java.lang.Runnable
            public void run() {
                HomeSurface.this.removePicked();
            }
        });
        View editButton = editButton(context, pal, 5, "Done", new Runnable() { // from class: app.personal.launcher.HomeSurface.36
            @Override // java.lang.Runnable
            public void run() {
                HomeSurface.this.exitEdit();
            }
        });
        this.editBar.addView(this.editMove);
        this.editBar.addView(this.editFolder);
        this.editBar.addView(this.editRemove);
        this.editBar.addView(editButton);
    }

    private void cancelHomeLongPress() {
        removeCallbacks(this.longPressRun);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void chooseMoveTarget() {
        final List<HomeItem> pickedInOrder = pickedInOrder();
        if (pickedInOrder.isEmpty()) {
            return;
        }
        Sheet sheet = new Sheet(getContext(), "Move " + (pickedInOrder.size() == 1 ? "1 item" : pickedInOrder.size() + " items"));
        int pageCount = this.model.pageCount();
        for (final int i = 0; i < pageCount; i++) {
            int freeCells = this.model.freeCells(i, pickedInOrder);
            sheet.row(30, "Page " + (i + 1), freeCells >= pickedInOrder.size() ? null : freeCells == 0 ? "Full: they'll go to the next page with room" : "Room for " + freeCells + "; the rest go to the next page with room", false, new Runnable() { // from class: app.personal.launcher.HomeSurface.38
                @Override // java.lang.Runnable
                public void run() {
                    HomeSurface.this.moveSelection(pickedInOrder, i);
                }
            });
        }
        sheet.row(7, "New page", null, false, new Runnable() { // from class: app.personal.launcher.HomeSurface.39
            @Override // java.lang.Runnable
            public void run() {
                HomeSurface.this.moveSelection(pickedInOrder, HomeSurface.this.model.pageCount());
            }
        });
        if (this.model.freeCells(-1, pickedInOrder) >= pickedInOrder.size()) {
            sheet.row(13, "Dock", null, false, new Runnable() { // from class: app.personal.launcher.HomeSurface.40
                @Override // java.lang.Runnable
                public void run() {
                    HomeSurface.this.moveSelection(pickedInOrder, -1);
                }
            });
        }
        sheet.show();
    }

    private boolean claim(MotionEvent motionEvent) {
        if (this.resizer != null || this.folderView != null) {
            return false;
        }
        if (this.axis != 0) {
            return true;
        }
        if (this.drag.active) {
            this.axis = 6;
            return true;
        }
        float rawX = motionEvent.getRawX();
        float rawY = motionEvent.getRawY();
        float f = rawX - this.downX;
        float f2 = rawY - this.downY;
        if (this.drag.armed) {
            if (Math.hypot(f, f2) <= this.slop) {
                return false;
            }
            this.drag.begin(rawX, rawY);
            this.axis = this.drag.active ? 6 : 0;
            return this.axis == 6;
        }
        if (Math.abs(f) < this.slop && Math.abs(f2) < this.slop) {
            return false;
        }
        cancelHomeLongPress();
        if (this.menu != null && !this.menu.isGone()) {
            return false;
        }
        boolean z = Math.abs(f) > Math.abs(f2) * 1.15f;
        boolean z2 = Math.abs(f2) > Math.abs(f) * 1.15f;
        if (overlayOpen()) {
            if (this.drawerP > 0.5f && z2 && f2 > 0.0f && this.drawer.atTop()) {
                begin(4, rawX, rawY);
            } else if (this.searchP > 0.5f && z2 && f2 < 0.0f && this.search.atTop()) {
                begin(5, rawX, rawY);
            }
            return this.axis != 0;
        }
        boolean z3 = this.pager.position() < 0.5f;
        if (z) {
            if (z3 && (f > 0.0f || this.feedPage.isOverHScroller(this.downX, this.downY))) {
                return false;
            }
            begin(1, rawX, rawY);
            return true;
        }
        if (!z2 || z3 || this.pager.isAnimating() || this.downOnWidget) {
            return false;
        }
        if (f2 < 0.0f) {
            begin(2, rawX, rawY);
        } else {
            begin(3, rawX, rawY);
        }
        return true;
    }

    private void closeFolderNow() {
        if (this.folderView == null) {
            return;
        }
        this.dragLayer.removeView(this.folderView);
        this.folderView = null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static float ease(float f) {
        float clamp = Util.clamp(f, 0.0f, 1.0f);
        return 1.0f - ((1.0f - clamp) * (1.0f - clamp));
    }

    private View editButton(Context context, Pal pal, int i, String str, final Runnable runnable) {
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(1);
        linearLayout.setGravity(17);
        linearLayout.setPadding(Util.dp(context, 9.0f), Util.dp(context, 8.0f), Util.dp(context, 9.0f), Util.dp(context, 8.0f));
        Ui.IconButton iconButton = new Ui.IconButton(context, i, pal.homeAccent, 20.0f);
        iconButton.setClickable(false);
        linearLayout.addView(iconButton, new LinearLayout.LayoutParams(Util.dp(context, 24.0f), Util.dp(context, 24.0f)));
        TextView text = Ui.text(context, str, 11.0f, -419430401, Ui.medium());
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.topMargin = Util.dp(context, 3.0f);
        linearLayout.addView(text, layoutParams);
        Ui.pressable(linearLayout);
        linearLayout.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.HomeSurface.37
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Util.tick(view);
                runnable.run();
            }
        });
        return linearLayout;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void groupPicked() {
        List<HomeItem> pickedInOrder = pickedInOrder();
        if (pickedInOrder.size() < 2) {
            return;
        }
        String snapshot = this.model.snapshot();
        final HomeItem groupIntoFolder = this.model.groupIntoFolder(pickedInOrder);
        exitEdit();
        syncHome(true);
        offerUndo("Made a folder of " + groupIntoFolder.kids.size() + " apps", snapshot, null);
        Prompts.text(getContext(), "Name Folder", "Name", groupIntoFolder.title, "Save", new Prompts.TextCallback() { // from class: app.personal.launcher.HomeSurface.41
            @Override // app.personal.launcher.Prompts.TextCallback
            public void onText(String str) {
                if (str.length() == 0 || !HomeSurface.this.model.items.contains(groupIntoFolder)) {
                    return;
                }
                groupIntoFolder.title = str;
                HomeSurface.this.model.save();
                HomeSurface.this.refreshFolderIcon(groupIntoFolder);
            }
        }).show();
    }

    private boolean hitWidget(float f, float f2) {
        CellLayout currentPageLayout = currentPageLayout();
        if (currentPageLayout == null) {
            return false;
        }
        int[] iArr = new int[2];
        for (View view : currentPageLayout.itemViews()) {
            HomeItem itemOf = currentPageLayout.itemOf(view);
            if (itemOf != null && itemOf.isBlock()) {
                view.getLocationOnScreen(iArr);
                if (f >= iArr[0] && f <= iArr[0] + view.getWidth() && f2 >= iArr[1]) {
                    if (f2 <= view.getHeight() + iArr[1]) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void layoutChrome() {
        Context context = getContext();
        FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) this.dockBox.getLayoutParams();
        layoutParams.bottomMargin = Math.max(this.insetBottom, Util.dp(context, 10.0f)) + Util.dp(context, 4.0f);
        layoutParams.leftMargin = this.insetLeft + Util.dp(context, 14.0f);
        layoutParams.rightMargin = this.insetRight + Util.dp(context, 14.0f);
        this.dockBox.setLayoutParams(layoutParams);
        int i = layoutParams.height + layoutParams.bottomMargin;
        boolean searchPill = LauncherApp.I.prefs.searchPill();
        this.pill.setVisibility(searchPill ? 0 : 8);
        if (searchPill) {
            FrameLayout.LayoutParams layoutParams2 = (FrameLayout.LayoutParams) this.pill.getLayoutParams();
            layoutParams2.bottomMargin = i + Util.dp(context, 10.0f);
            layoutParams2.leftMargin = layoutParams.leftMargin;
            layoutParams2.rightMargin = layoutParams.rightMargin;
            this.pill.setLayoutParams(layoutParams2);
            i = layoutParams2.height + layoutParams2.bottomMargin;
        }
        FrameLayout.LayoutParams layoutParams3 = (FrameLayout.LayoutParams) this.dots.getLayoutParams();
        layoutParams3.bottomMargin = i + Util.dp(context, 2.0f);
        this.dots.setLayoutParams(layoutParams3);
        this.pageBottom = layoutParams3.bottomMargin + Util.dp(context, 22.0f);
        if (this.editing) {
            this.pageBottom = Math.max(this.pageBottom, layoutParams.height + layoutParams.bottomMargin + Util.dp(context, 70.0f) + Util.dp(context, 6.0f));
            placeEditBar();
        }
        Iterator<CellLayout> it = this.pageLayouts.iterator();
        while (it.hasNext()) {
            padPage(it.next());
        }
    }

    private View makePill(Context context) {
        Pal pal = HomeActivity.I.pal;
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(16);
        linearLayout.setPadding(Util.dp(context, 18.0f), 0, Util.dp(context, 18.0f), 0);
        linearLayout.setBackground(new GlassDrawable(1074796066, 956301311, Util.dpf(context, 0.8f), Util.dpf(context, 26.0f)));
        Ui.IconButton iconButton = new Ui.IconButton(context, 9, pal.homeAccent, 18.0f);
        iconButton.setClickable(false);
        linearLayout.addView(iconButton, new LinearLayout.LayoutParams(Util.dp(context, 20.0f), Util.dp(context, 20.0f)));
        TextView text = Ui.text(context, "Search apps, messages, web", 14.0f, -859188768, null);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.leftMargin = Util.dp(context, 10.0f);
        linearLayout.addView(text, layoutParams);
        Ui.pressable(linearLayout);
        linearLayout.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.HomeSurface.5
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Util.tick(view);
                HomeSurface.this.openSearch();
            }
        });
        return linearLayout;
    }

    private View makeView(final HomeItem homeItem) {
        View view;
        final AppRepo appRepo = LauncherApp.I.apps;
        if (homeItem.type == 0) {
            final AppEntry find = appRepo.find(homeItem.pkg, homeItem.cls, homeItem.serial);
            if (find == null) {
                return null;
            }
            final AppIconView appIconView = new AppIconView(getContext());
            appIconView.setDepth(true);
            appIconView.bind(find, true);
            appIconView.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.HomeSurface.6
                @Override // android.view.View.OnClickListener
                public void onClick(View view2) {
                    if (HomeSurface.this.editing) {
                        HomeSurface.this.togglePick(homeItem);
                    } else {
                        appIconView.liftThen(new Runnable() { // from class: app.personal.launcher.HomeSurface.6.1
                            @Override // java.lang.Runnable
                            public void run() {
                                appRepo.launch(find, appIconView);
                            }
                        });
                    }
                }
            });
            appIconView.setOnLongClickListener(new Ui.LongPress() { // from class: app.personal.launcher.HomeSurface.7
                @Override // android.view.View.OnLongClickListener
                public boolean onLongClick(View view2) {
                    HomeSurface.this.onItemLongPress(appIconView, homeItem);
                    return true;
                }
            });
            return appIconView;
        }
        if (homeItem.type == 2) {
            final AppIconView appIconView2 = new AppIconView(getContext());
            appIconView2.setDepth(true);
            appIconView2.bindFolder(homeItem, true);
            appIconView2.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.HomeSurface.8
                @Override // android.view.View.OnClickListener
                public void onClick(View view2) {
                    if (HomeSurface.this.editing) {
                        HomeSurface.this.togglePick(homeItem);
                    } else {
                        HomeSurface.this.openFolder(homeItem, appIconView2);
                    }
                }
            });
            appIconView2.setOnLongClickListener(new Ui.LongPress() { // from class: app.personal.launcher.HomeSurface.9
                @Override // android.view.View.OnLongClickListener
                public boolean onLongClick(View view2) {
                    HomeSurface.this.onItemLongPress(appIconView2, homeItem);
                    return true;
                }
            });
            return appIconView2;
        }
        if (homeItem.type == 3) {
            view = new StackView(getContext(), this, homeItem);
        } else if (homeItem.type == 4) {
            WidgetFrame widgetFrame = new WidgetFrame(getContext());
            widgetFrame.addView(PrismCards.make(getContext(), homeItem), new FrameLayout.LayoutParams(-1, -1));
            view = widgetFrame;
        } else {
            view = this.act.makeWidgetView(homeItem);
        }
        view.setOnLongClickListener(new Ui.LongPress() { // from class: app.personal.launcher.HomeSurface.10
            @Override // android.view.View.OnLongClickListener
            public boolean onLongClick(View view2) {
                HomeSurface.this.onItemLongPress(view2, homeItem);
                return true;
            }
        });
        return view;
    }

    private void markIcons() {
        for (Map.Entry<HomeItem, View> entry : this.views.entrySet()) {
            if (entry.getValue() instanceof AppIconView) {
                ((AppIconView) entry.getValue()).setEditing(this.editing, this.picked.contains(entry.getKey()));
            }
        }
    }

    private void maybeDoubleTap(MotionEvent motionEvent) {
        if (motionEvent.getEventTime() - this.downTime < ViewConfiguration.getLongPressTimeout() && Math.hypot(motionEvent.getRawX() - this.downX, motionEvent.getRawY() - this.downY) <= this.slop && !overlayOpen() && this.pager.position() >= 0.9f && !this.pager.isAnimating()) {
            if ((this.menu == null || this.menu.isGone()) && this.resizer == null && this.folderView == null) {
                long eventTime = motionEvent.getEventTime();
                if (this.lastTapTime == 0 || eventTime - this.lastTapTime > ViewConfiguration.getDoubleTapTimeout() || Math.hypot(motionEvent.getRawX() - this.lastTapX, motionEvent.getRawY() - this.lastTapY) >= this.slop * 5.0f) {
                    this.lastTapTime = eventTime;
                    this.lastTapX = motionEvent.getRawX();
                    this.lastTapY = motionEvent.getRawY();
                } else {
                    this.lastTapTime = 0L;
                    cancelHomeLongPress();
                    runDoubleTap();
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void moveSelection(List<HomeItem> list, int i) {
        String snapshot = this.model.snapshot();
        this.model.moveGroup(list, i);
        exitEdit();
        syncHome(true);
        HomeItem homeItem = list.get(0);
        if (!homeItem.isDock()) {
            this.pager.snapTo(homeItem.page + 1, 0.0f);
        }
        offerUndo("Moved " + (list.size() == 1 ? "1 item" : list.size() + " items"), snapshot, null);
    }

    private CellLayout newPageLayout() {
        CellLayout cellLayout = new CellLayout(getContext(), HomeModel.cols(), HomeModel.rows());
        padPage(cellLayout);
        return cellLayout;
    }

    private static List<String> notesOf(HomeItem homeItem) {
        ArrayList arrayList = new ArrayList();
        String idOf = Notes.idOf(homeItem.provider);
        if (idOf != null) {
            arrayList.add(idOf);
        }
        if (homeItem.isStack()) {
            Iterator<HomeItem> it = homeItem.kids.iterator();
            while (it.hasNext()) {
                String idOf2 = Notes.idOf(it.next().provider);
                if (idOf2 != null) {
                    arrayList.add(idOf2);
                }
            }
        }
        return arrayList;
    }

    private void onDown(MotionEvent motionEvent) {
        this.downX = motionEvent.getRawX();
        this.downY = motionEvent.getRawY();
        this.axis = 0;
        if (this.drag.armed && !this.drag.active) {
            this.drag.disarm();
        }
        this.downOnWidget = hitWidget(this.downX, this.downY);
        if (this.vt != null) {
            this.vt.recycle();
        }
        this.vt = VelocityTracker.obtain();
        this.vt.addMovement(motionEvent);
    }

    private void padPage(CellLayout cellLayout) {
        Context context = getContext();
        cellLayout.setPadding(this.insetLeft + Util.dp(context, 10.0f), this.insetTop + Util.dp(context, 14.0f), Util.dp(context, 10.0f) + this.insetRight, this.pageBottom);
    }

    private List<HomeItem> pickedInOrder() {
        ArrayList arrayList = new ArrayList();
        for (HomeItem homeItem : this.model.items) {
            if (this.picked.contains(homeItem)) {
                arrayList.add(homeItem);
            }
        }
        Collections.sort(arrayList, HomeModel.ORDER);
        return arrayList;
    }

    private void placeEditBar() {
        if (this.editBar == null) {
            return;
        }
        Context context = getContext();
        FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) this.dockBox.getLayoutParams();
        FrameLayout.LayoutParams layoutParams2 = new FrameLayout.LayoutParams(-1, Util.dp(context, 62.0f), 80);
        layoutParams2.leftMargin = layoutParams.leftMargin;
        layoutParams2.rightMargin = layoutParams.rightMargin;
        layoutParams2.bottomMargin = layoutParams.height + layoutParams.bottomMargin + Util.dp(context, 8.0f);
        if (this.editBar.getParent() == null) {
            this.homeLayer.addView(this.editBar, layoutParams2);
        } else {
            this.editBar.setLayoutParams(layoutParams2);
        }
    }

    private void relayoutPages() {
        Iterator<CellLayout> it = this.pageLayouts.iterator();
        while (it.hasNext()) {
            it.next().animateNextLayout();
        }
        layoutChrome();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void removePicked() {
        List<HomeItem> pickedInOrder = pickedInOrder();
        if (pickedInOrder.isEmpty()) {
            return;
        }
        String snapshot = this.model.snapshot();
        Iterator<HomeItem> it = pickedInOrder.iterator();
        while (it.hasNext()) {
            this.model.items.remove(it.next());
        }
        this.model.normalizeFolders();
        this.model.compact();
        this.model.save();
        exitEdit();
        syncHome(true);
        offerUndo("Removed " + (pickedInOrder.size() == 1 ? "1 item" : pickedInOrder.size() + " items") + " from Home", snapshot, null);
    }

    private void runDoubleTap() {
        String doubleTap = LauncherApp.I.prefs.doubleTap();
        AppRepo appRepo = LauncherApp.I.apps;
        if ("off".equals(doubleTap)) {
            return;
        }
        if (doubleTap.startsWith("app:")) {
            String substring = doubleTap.substring(4);
            int lastIndexOf = substring.lastIndexOf(124);
            if (lastIndexOf > 0) {
                try {
                    AppEntry find = appRepo.find(substring.substring(0, lastIndexOf), null, Long.parseLong(substring.substring(lastIndexOf + 1)));
                    if (find != null) {
                        Util.confirm(this);
                        appRepo.launch(find, null);
                        return;
                    }
                } catch (NumberFormatException e) {
                }
            }
            Util.toast(getContext(), "The double-tap app isn’t installed");
            return;
        }
        if ("auto".equals(doubleTap)) {
            for (AppEntry appEntry : appRepo.all()) {
                if (appEntry.pkg.equals("com.anthropic.claude")) {
                    Util.confirm(this);
                    appRepo.launch(appEntry, null);
                    return;
                }
            }
        }
        Util.confirm(this);
        try {
            this.act.startActivity(new Intent("android.intent.action.ASSIST").addFlags(268435456));
        } catch (Exception e2) {
            Util.toast(getContext(), "No assistant app is set. Choose one in Settings.");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void setDrawerP(float f) {
        this.drawerP = Util.clamp(f, 0.0f, 1.0f);
        this.drawer.setProgress(this.drawerP);
        applyOverlays();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void setSearchP(float f) {
        this.searchP = Util.clamp(f, 0.0f, 1.0f);
        this.search.setProgress(this.searchP);
        applyOverlays();
    }

    private static void setUsable(View view, boolean z) {
        view.setEnabled(z);
        view.setAlpha(z ? 1.0f : 0.35f);
    }

    private List<MenuOverlay.Entry> shortcutEntries(AppEntry appEntry) {
        ArrayList arrayList = new ArrayList();
        try {
            final LauncherApps launcherApps = LauncherApp.I.apps.launcherApps();
            LauncherApps.ShortcutQuery shortcutQuery = new LauncherApps.ShortcutQuery();
            shortcutQuery.setPackage(appEntry.pkg);
            shortcutQuery.setQueryFlags(9);
            List<ShortcutInfo> shortcuts = launcherApps.getShortcuts(shortcutQuery, appEntry.user);
            if (shortcuts != null) {
                ArrayList<ShortcutInfo> arrayList2 = new ArrayList(shortcuts);
                Collections.sort(arrayList2, SHORTCUT_ORDER);
                for (final ShortcutInfo shortcutInfo : arrayList2) {
                    if (shortcutInfo.isEnabled() && shortcutInfo.getShortLabel() != null) {
                        if (arrayList.size() >= 4) {
                            break;
                        }
                        arrayList.add(new MenuOverlay.Entry(0, String.valueOf(shortcutInfo.getShortLabel()), false, new Runnable() { // from class: app.personal.launcher.HomeSurface.14
                            @Override // java.lang.Runnable
                            public void run() {
                                try {
                                    launcherApps.startShortcut(shortcutInfo, null, null);
                                } catch (Exception e) {
                                    Util.toast(HomeSurface.this.getContext(), "Can't open shortcut");
                                }
                            }
                        }, true));
                    }
                }
            }
        } catch (Exception e) {
        }
        return arrayList;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showHomeMenu() {
        if (this.editing) {
            return;
        }
        Util.longPress(this);
        Sheet sheet = new Sheet(getContext(), null);
        sheet.row(6, "Edit Home", "Select apps and folders to move together", false, new Runnable() { // from class: app.personal.launcher.HomeSurface.45
            @Override // java.lang.Runnable
            public void run() {
                HomeSurface.this.enterEdit(null);
            }
        });
        sheet.row(27, "Widgets", "Add a widget to Home", false, new Runnable() { // from class: app.personal.launcher.HomeSurface.46
            @Override // java.lang.Runnable
            public void run() {
                HomeSurface.this.act.openWidgetPicker();
            }
        });
        sheet.row(28, "Wallpaper", "Change your wallpaper", false, new Runnable() { // from class: app.personal.launcher.HomeSurface.47
            @Override // java.lang.Runnable
            public void run() {
                HomeSurface.this.act.openWallpaper();
            }
        });
        sheet.row(8, "Launcher Settings", "Icons, drawer, search and feed", false, new Runnable() { // from class: app.personal.launcher.HomeSurface.48
            @Override // java.lang.Runnable
            public void run() {
                HomeSurface.this.act.openSettings();
            }
        });
        sheet.show();
    }

    private void startWobble() {
        if (this.wobble != null) {
            this.wobble.cancel();
        }
        if (ValueAnimator.areAnimatorsEnabled()) {
            this.wobble = ValueAnimator.ofFloat(0.0f, 1.0f);
            this.wobble.setDuration(10000L);
            this.wobble.setRepeatCount(-1);
            this.wobble.setInterpolator(new LinearInterpolator());
            this.wobble.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: app.personal.launcher.HomeSurface.32
                @Override // android.animation.ValueAnimator.AnimatorUpdateListener
                public void onAnimationUpdate(ValueAnimator valueAnimator) {
                    double currentPlayTime = valueAnimator.getCurrentPlayTime() / 1000.0d;
                    for (View view : HomeSurface.this.views.values()) {
                        if ((view instanceof AppIconView) && view.isShown()) {
                            view.setRotation((float) (Math.sin((((System.identityHashCode(view) % 997) / 997.0d) * 3.141592653589793d * 2.0d) + (currentPlayTime * 3.141592653589793d * 2.0d * 2.3d)) * 1.5d));
                        }
                    }
                }
            });
            this.wobble.start();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void togglePick(HomeItem homeItem) {
        if (homeItem.isBlock()) {
            return;
        }
        if (!this.picked.remove(homeItem)) {
            this.picked.add(homeItem);
        }
        Util.tick(this);
        markIcons();
        updateEditBar();
    }

    private float travelDrawer() {
        return Math.max(1.0f, getHeight() * 0.6f);
    }

    private float travelSearch() {
        return Math.max(1.0f, getHeight() * 0.42f);
    }

    private void updateBlur() {
        this.act.setBlur(Math.max(Math.max(this.drawerP, this.searchP), 1.0f - Util.clamp(this.pager.position(), 0.0f, 1.0f)));
        boolean coversWallpaper = coversWallpaper();
        if (coversWallpaper != this.lastCovered) {
            this.lastCovered = coversWallpaper;
            this.act.updateSystemBars();
        }
    }

    private void updateDots(float f) {
        this.dots.set(this.pager.count(), f);
    }

    private void updateEditBar() {
        if (this.editBar == null) {
            return;
        }
        int size = this.picked.size();
        this.editCount.setText(size == 0 ? "Tap icons to select" : size + " selected");
        setUsable(this.editMove, size > 0);
        setUsable(this.editFolder, size > 1);
        setUsable(this.editRemove, size > 0);
    }

    void addCardToStack(HomeItem homeItem, String str) {
        homeItem.kids.add(HomeItem.card(str));
        homeItem.stackIndex = homeItem.kids.size() - 1;
        this.model.save();
        syncHome(false);
        View view = this.views.get(homeItem);
        if (view instanceof StackView) {
            ((StackView) view).showPage(homeItem.stackIndex, false);
        }
    }

    public void addPrismWidget(String str) {
        HomeItem card;
        if ("stack".equals(str)) {
            card = new HomeItem();
            card.type = 3;
            card.kids.add(HomeItem.card("note:" + freshNoteId()));
            card.kids.add(HomeItem.card("feed"));
            card.sx = Math.min(4, HomeModel.cols());
            card.sy = 2;
        } else if ("note".equals(str)) {
            card = HomeItem.card("note:" + freshNoteId());
            card.sx = 2;
            card.sy = 2;
        } else {
            card = HomeItem.card("feed");
            card.sx = Math.min(4, HomeModel.cols());
            card.sy = 2;
        }
        HomeItem addBlock = this.model.addBlock(card);
        if (addBlock == null) {
            Util.toast(getContext(), "No room on Home for this widget");
        } else {
            syncHome(false);
            this.pager.snapTo(addBlock.page + 1, 0.0f);
        }
    }

    public void addToHome(AppEntry appEntry) {
        if (this.model.findApp(appEntry) != null) {
            Util.toast(getContext(), appEntry.label + " is already on Home");
        } else if (this.model.addApp(appEntry) == null) {
            Util.toast(getContext(), "Home is full");
        } else {
            syncHome(false);
            Util.toast(getContext(), "Added " + appEntry.label + " to Home");
        }
    }

    public void addWidgetItem(int i, String str, int i2, int i3) {
        HomeItem addWidget = this.model.addWidget(i, str, i2, i3);
        if (addWidget == null) {
            this.act.deleteWidget(i);
            Util.toast(getContext(), "No room on Home for this widget");
        } else {
            syncHome(false);
            this.pager.snapTo(addWidget.page + 1, 0.0f);
        }
    }

    void addWidgetToStack(HomeItem homeItem, int i, String str) {
        if (!this.model.items.contains(homeItem)) {
            this.act.deleteWidget(i);
            return;
        }
        HomeItem homeItem2 = new HomeItem();
        homeItem2.type = 1;
        homeItem2.widgetId = i;
        homeItem2.provider = str;
        homeItem.kids.add(homeItem2);
        homeItem.stackIndex = homeItem.kids.size() - 1;
        this.model.save();
        syncHome(false);
        View view = this.views.get(homeItem);
        if (view instanceof StackView) {
            ((StackView) view).showPage(homeItem.stackIndex, false);
        }
        StackEditor.refreshOpen();
    }

    List<MenuOverlay.Entry> appEntries(final AppEntry appEntry, final View view, boolean z, boolean z2) {
        final AppRepo appRepo = LauncherApp.I.apps;
        ArrayList arrayList = new ArrayList(shortcutEntries(appEntry));
        if (appEntry.isPrivate) {
            arrayList.add(new MenuOverlay.Entry(29, "App Info", false, new Runnable() { // from class: app.personal.launcher.HomeSurface.15
                @Override // java.lang.Runnable
                public void run() {
                    appRepo.appInfo(appEntry, view);
                }
            }));
            if (!appRepo.isSystemApp(appEntry)) {
                arrayList.add(new MenuOverlay.Entry(12, "Uninstall from Private Space", true, new Runnable() { // from class: app.personal.launcher.HomeSurface.16
                    @Override // java.lang.Runnable
                    public void run() {
                        appRepo.uninstall(appEntry);
                    }
                }));
            }
            return arrayList;
        }
        if (z2) {
            arrayList.add(new MenuOverlay.Entry(7, "Add to Home", false, new Runnable() { // from class: app.personal.launcher.HomeSurface.17
                @Override // java.lang.Runnable
                public void run() {
                    HomeSurface.this.addToHome(appEntry);
                }
            }));
        }
        arrayList.add(new MenuOverlay.Entry(29, "App Info", false, new Runnable() { // from class: app.personal.launcher.HomeSurface.18
            @Override // java.lang.Runnable
            public void run() {
                appRepo.appInfo(appEntry, view);
            }
        }));
        arrayList.add(new MenuOverlay.Entry(24, "Customize…", false, new Runnable() { // from class: app.personal.launcher.HomeSurface.19
            @Override // java.lang.Runnable
            public void run() {
                CustomizeSheet.show(HomeSurface.this.getContext(), appEntry);
            }
        }));
        boolean isHidden = appRepo.isHidden(appEntry);
        arrayList.add(new MenuOverlay.Entry(isHidden ? 18 : 17, isHidden ? "Unhide App" : "Hide App", false, new Runnable() { // from class: app.personal.launcher.HomeSurface.20
            @Override // java.lang.Runnable
            public void run() {
                if (appRepo.isHidden(appEntry)) {
                    appRepo.setHidden(appEntry, false);
                    HomeSurface.this.act.toast(appEntry.label + " is no longer hidden", null, null, null);
                } else {
                    appRepo.setHidden(appEntry, true);
                    HomeSurface.this.act.toast("Hid " + appEntry.label + " from the drawer", "Undo", new Runnable() { // from class: app.personal.launcher.HomeSurface.20.1
                        @Override // java.lang.Runnable
                        public void run() {
                            appRepo.setHidden(appEntry, false);
                        }
                    }, null);
                }
            }
        }));
        if (z) {
            arrayList.add(new MenuOverlay.Entry(2, "Remove from Home", true, new Runnable() { // from class: app.personal.launcher.HomeSurface.21
                @Override // java.lang.Runnable
                public void run() {
                    String snapshot = HomeSurface.this.model.snapshot();
                    HomeSurface.this.model.removeApp(appEntry);
                    HomeSurface.this.syncHome(true);
                    HomeSurface.this.offerUndo("Removed " + appEntry.label + " from Home", snapshot, null);
                }
            }));
        }
        if (!appRepo.isSystemApp(appEntry)) {
            arrayList.add(new MenuOverlay.Entry(12, "Uninstall", true, new Runnable() { // from class: app.personal.launcher.HomeSurface.22
                @Override // java.lang.Runnable
                public void run() {
                    appRepo.uninstall(appEntry);
                }
            }));
        }
        return arrayList;
    }

    public void applyChrome() {
        layoutChrome();
        applyGrid();
    }

    void applyDock() {
        this.dockBox.setBackground(DockGlass.make(getContext()));
        invalidate();
    }

    public void applyGrid() {
        closeResize();
        this.model.reflow();
        Iterator<CellLayout> it = this.pageLayouts.iterator();
        while (it.hasNext()) {
            it.next().removeAllViews();
        }
        this.pageLayouts.clear();
        syncHome(false);
    }

    HomeActivity.BackPreview backPreview() {
        if ((this.menu != null && !this.menu.isGone()) || this.editing || this.resizer != null || this.drag.isBusy()) {
            return null;
        }
        if (this.folderView != null) {
            final FolderView folderView = this.folderView;
            return new HomeActivity.BackPreview() { // from class: app.personal.launcher.HomeSurface.49
                @Override // app.personal.launcher.HomeActivity.BackPreview
                public void cancel() {
                    folderView.backProgress(-1.0f);
                }

                @Override // app.personal.launcher.HomeActivity.BackPreview
                public void commit() {
                    if (HomeSurface.this.folderView == folderView) {
                        HomeSurface.this.closeFolder();
                    }
                }

                @Override // app.personal.launcher.HomeActivity.BackPreview
                public void progress(float f) {
                    folderView.backProgress(HomeSurface.ease(f));
                }
            };
        }
        if (this.drawerP > 0.02f) {
            if (this.drawer.hasQuery() || this.drawerSpring.isRunning()) {
                return null;
            }
            this.drawerSpring.cancel();
            final float f = this.drawerP;
            return new HomeActivity.BackPreview() { // from class: app.personal.launcher.HomeSurface.50
                @Override // app.personal.launcher.HomeActivity.BackPreview
                public void cancel() {
                    HomeSurface.this.drawerSpring.start(HomeSurface.this.drawerP, 1.0f, 0.0f);
                }

                @Override // app.personal.launcher.HomeActivity.BackPreview
                public void commit() {
                    HomeSurface.this.closeDrawer();
                }

                @Override // app.personal.launcher.HomeActivity.BackPreview
                public void progress(float f2) {
                    HomeSurface.this.setDrawerP(f - (0.28f * HomeSurface.ease(f2)));
                }
            };
        }
        if (this.searchP > 0.02f) {
            if (this.search.hasQuery() || this.searchSpring.isRunning()) {
                return null;
            }
            this.searchSpring.cancel();
            final float f2 = this.searchP;
            return new HomeActivity.BackPreview() { // from class: app.personal.launcher.HomeSurface.51
                @Override // app.personal.launcher.HomeActivity.BackPreview
                public void cancel() {
                    HomeSurface.this.searchResettle = true;
                    HomeSurface.this.searchSpring.start(HomeSurface.this.searchP, 1.0f, 0.0f);
                }

                @Override // app.personal.launcher.HomeActivity.BackPreview
                public void commit() {
                    HomeSurface.this.closeSearch();
                }

                @Override // app.personal.launcher.HomeActivity.BackPreview
                public void progress(float f3) {
                    HomeSurface.this.setSearchP(f2 - (0.28f * HomeSurface.ease(f3)));
                }
            };
        }
        final float position = this.pager.position();
        if (Math.abs(position - 1.0f) <= 0.01f || this.pager.isAnimating()) {
            return null;
        }
        final int round = Math.round(position);
        return new HomeActivity.BackPreview() { // from class: app.personal.launcher.HomeSurface.52
            @Override // app.personal.launcher.HomeActivity.BackPreview
            public void cancel() {
                HomeSurface.this.pager.snapTo(round, 0.0f);
            }

            @Override // app.personal.launcher.HomeActivity.BackPreview
            public void commit() {
                HomeSurface.this.pager.snapTo(1, 0.0f);
            }

            @Override // app.personal.launcher.HomeActivity.BackPreview
            public void progress(float f3) {
                HomeSurface.this.pager.setPosition(position + ((1.0f - position) * 0.22f * HomeSurface.ease(f3)));
            }
        };
    }

    void clearHovers() {
        clearHoversExcept(null);
    }

    void clearHoversExcept(CellLayout cellLayout) {
        for (CellLayout cellLayout2 : this.pageLayouts) {
            if (cellLayout2 != cellLayout) {
                cellLayout2.clearHover();
            }
        }
        if (this.dockLayout != cellLayout) {
            this.dockLayout.clearHover();
        }
    }

    public void closeDrawer() {
        this.drawerSpring.start(this.drawerP, 0.0f, 0.0f);
    }

    void closeFolder() {
        if (this.folderView == null) {
            return;
        }
        final FolderView folderView = this.folderView;
        this.folderView = null;
        folderView.close(new Runnable() { // from class: app.personal.launcher.HomeSurface.42
            @Override // java.lang.Runnable
            public void run() {
                HomeSurface.this.dragLayer.removeView(folderView);
            }
        });
    }

    void closeResize() {
        if (this.resizer == null) {
            return;
        }
        final ResizeOverlay resizeOverlay = this.resizer;
        this.resizer = null;
        resizeOverlay.commit();
        resizeOverlay.animate().alpha(0.0f).setDuration(140L).withEndAction(new Runnable() { // from class: app.personal.launcher.HomeSurface.43
            @Override // java.lang.Runnable
            public void run() {
                HomeSurface.this.dragLayer.removeView(resizeOverlay);
            }
        }).start();
    }

    public void closeSearch() {
        this.search.hideKeyboard();
        this.searchSpring.start(this.searchP, 0.0f, 0.0f);
    }

    boolean coversWallpaper() {
        return this.drawerP > 0.5f || this.searchP > 0.5f || this.pager.position() < 0.5f;
    }

    int currentModelPage() {
        return Util.clampi(this.pager.page() - 1, 0, Math.max(0, this.pageLayouts.size() - 1));
    }

    CellLayout currentPageLayout() {
        if (this.pageLayouts.isEmpty()) {
            return null;
        }
        return this.pageLayouts.get(Util.clampi(this.pager.page() - 1, 0, this.pageLayouts.size() - 1));
    }

    void deleteWidgetsOf(HomeItem homeItem) {
        if (homeItem.type == 1 && homeItem.widgetId >= 0) {
            this.act.deleteWidget(homeItem.widgetId);
        }
        if (homeItem.isStack()) {
            for (HomeItem homeItem2 : homeItem.kids) {
                if (homeItem2.type == 1 && homeItem2.widgetId >= 0) {
                    this.act.deleteWidget(homeItem2.widgetId);
                }
            }
        }
    }

    void dismissMenu() {
        if (this.menu != null) {
            this.menu.hide(true);
            this.menu = null;
        }
    }

    void enterEdit(HomeItem homeItem) {
        if (this.editing) {
            return;
        }
        dismissMenu();
        if (this.folderView != null) {
            closeFolder();
        }
        this.editing = true;
        this.picked.clear();
        if (homeItem != null && !homeItem.isBlock()) {
            this.picked.add(homeItem);
        }
        Util.longPress(this);
        if (this.editBar == null) {
            buildEditBar();
        }
        relayoutPages();
        this.editBar.setAlpha(0.0f);
        this.editBar.setTranslationY(Util.dpf(getContext(), 16.0f));
        this.editBar.animate().alpha(1.0f).translationY(0.0f).setDuration(220L).start();
        this.pill.animate().alpha(0.0f).setDuration(160L).start();
        this.dots.animate().alpha(0.0f).setDuration(160L).start();
        markIcons();
        updateEditBar();
        startWobble();
    }

    void exitEdit() {
        if (this.editing) {
            this.editing = false;
            this.picked.clear();
            if (this.wobble != null) {
                this.wobble.cancel();
                this.wobble = null;
            }
            for (View view : this.views.values()) {
                if (view instanceof AppIconView) {
                    view.setRotation(0.0f);
                    ((AppIconView) view).setEditing(false, false);
                }
            }
            if (this.editBar != null && this.editBar.getParent() != null) {
                final LinearLayout linearLayout = this.editBar;
                linearLayout.animate().alpha(0.0f).setDuration(160L).withEndAction(new Runnable() { // from class: app.personal.launcher.HomeSurface.31
                    @Override // java.lang.Runnable
                    public void run() {
                        if (HomeSurface.this.editing || !(linearLayout.getParent() instanceof ViewGroup)) {
                            return;
                        }
                        ((ViewGroup) linearLayout.getParent()).removeView(linearLayout);
                    }
                }).start();
            }
            float clamp = Util.clamp(this.pager.position(), 0.0f, 1.0f);
            this.pill.animate().alpha(clamp).setDuration(200L).start();
            this.dots.animate().alpha(clamp).setDuration(200L).start();
            relayoutPages();
        }
    }

    String freshNoteId() {
        boolean z;
        boolean z2 = false;
        Iterator<HomeItem> it = this.model.items.iterator();
        while (true) {
            z = z2;
            if (!it.hasNext()) {
                break;
            }
            HomeItem next = it.next();
            if ("main".equals(Notes.idOf(next.provider))) {
                z = true;
            }
            if (next.isStack()) {
                Iterator<HomeItem> it2 = next.kids.iterator();
                while (it2.hasNext()) {
                    if ("main".equals(Notes.idOf(it2.next().provider))) {
                        z = true;
                    }
                }
            }
            z2 = z;
        }
        return z ? Notes.newId() : "main";
    }

    public void goHome() {
        dismissMenu();
        if (this.drag.active) {
            this.drag.end(0.0f, 0.0f, true);
        }
        if (this.editing) {
            exitEdit();
        }
        if (this.folderView != null) {
            closeFolder();
        }
        if (this.resizer != null) {
            closeResize();
        }
        if (this.drawerP > 0.02f) {
            closeDrawer();
        }
        if (this.searchP > 0.02f) {
            closeSearch();
        }
        if (this.pager.position() != 1.0f) {
            this.pager.snapTo(1, 0.0f);
        }
    }

    boolean hasNote(String str) {
        for (HomeItem homeItem : this.model.items) {
            if (str.equals(Notes.idOf(homeItem.provider))) {
                return true;
            }
            if (homeItem.isStack()) {
                Iterator<HomeItem> it = homeItem.kids.iterator();
                while (it.hasNext()) {
                    if (str.equals(Notes.idOf(it.next().provider))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    int insetLeftPx() {
        return this.insetLeft;
    }

    int insetRightPx() {
        return this.insetRight;
    }

    void invalidateIcons() {
        Iterator<View> it = this.views.values().iterator();
        while (it.hasNext()) {
            it.next().invalidate();
        }
    }

    void makeStack(HomeItem homeItem) {
        View remove = this.views.remove(homeItem);
        if (remove != null && (remove.getParent() instanceof ViewGroup)) {
            ((ViewGroup) remove.getParent()).removeView(remove);
        }
        HomeItem homeItem2 = new HomeItem();
        homeItem2.type = 1;
        homeItem2.widgetId = homeItem.widgetId;
        homeItem2.provider = homeItem.provider;
        homeItem.type = 3;
        homeItem.widgetId = -1;
        homeItem.provider = null;
        homeItem.kids.clear();
        homeItem.kids.add(homeItem2);
        homeItem.stackIndex = 0;
        this.model.save();
        syncHome(false);
        this.act.pushPane(new StackEditor(getContext(), this, homeItem));
    }

    List<String> noteIds() {
        ArrayList arrayList = new ArrayList();
        Iterator<HomeItem> it = this.model.items.iterator();
        while (it.hasNext()) {
            arrayList.addAll(notesOf(it.next()));
        }
        return arrayList;
    }

    void offerUndo(String str, final String str2, final Runnable runnable) {
        final int i = this.model.revision;
        this.act.toast(str, "Undo", new Runnable() { // from class: app.personal.launcher.HomeSurface.12
            @Override // java.lang.Runnable
            public void run() {
                if (HomeSurface.this.model.revision == i) {
                    HomeSurface.this.model.restore(str2);
                    HomeSurface.this.syncHome(true);
                } else {
                    if (runnable != null) {
                        runnable.run();
                    }
                    HomeSurface.this.act.toast("Home has changed since, so this can’t be undone", null, null, null);
                }
            }
        }, runnable);
    }

    @Override // app.personal.launcher.AppRepo.Listener
    public void onAppsChanged() {
        AppRepo appRepo = LauncherApp.I.apps;
        this.model.seed(getContext(), appRepo);
        this.model.prune(appRepo);
        syncHome(false);
        boolean labels = LauncherApp.I.prefs.labels();
        for (Map.Entry<HomeItem, View> entry : this.views.entrySet()) {
            View value = entry.getValue();
            if ((value instanceof AppIconView) && ((AppIconView) value).entry != null) {
                AppIconView appIconView = (AppIconView) value;
                AppEntry find = appRepo.find(appIconView.entry.pkg, appIconView.entry.cls, appIconView.entry.serial);
                if (find != null && find != appIconView.entry) {
                    appIconView.bind(find, !entry.getKey().isDock() && labels);
                }
            }
        }
        this.drawer.reload();
        LauncherApp.I.icons.prewarm(appRepo.all());
    }

    @Override // android.view.ViewGroup, android.view.View
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        post(new Runnable() { // from class: app.personal.launcher.HomeSurface.53
            @Override // java.lang.Runnable
            public void run() {
                HomeSurface.this.updateWallpaperOffset(true);
            }
        });
    }

    public boolean onBack() {
        if (this.editing && ((this.menu == null || this.menu.isGone()) && !this.drag.active)) {
            exitEdit();
            return true;
        }
        if (this.folderView != null) {
            if (this.menu == null || this.menu.isGone()) {
                closeFolder();
                return true;
            }
            dismissMenu();
            return true;
        }
        if (this.resizer != null) {
            closeResize();
            return true;
        }
        if (this.menu != null && !this.menu.isGone()) {
            dismissMenu();
            return true;
        }
        if (this.drag.active) {
            this.drag.end(0.0f, 0.0f, true);
            return true;
        }
        if (this.drawerP > 0.02f) {
            if (this.drawer.onBack()) {
                return true;
            }
            closeDrawer();
            return true;
        }
        if (this.searchP > 0.02f) {
            if (this.search.onBack()) {
                return true;
            }
            closeSearch();
            return true;
        }
        if (Math.abs(this.pager.position() - 1.0f) <= 0.01f) {
            return false;
        }
        this.pager.snapTo(1, 0.0f);
        return true;
    }

    @Override // android.view.ViewGroup, android.view.View
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        LauncherApp.I.apps.removeListener(this);
        this.drag.stopEdgeFlip();
    }

    @Override // app.personal.launcher.Ui.InsetsAware
    public void onInsets(int i, int i2, int i3, int i4, int i5) {
        boolean z = (i == this.insetTop && i2 == this.insetBottom && i3 == this.insetLeft && i4 == this.insetRight && this.chromeLaidOut) ? false : true;
        this.insetTop = i;
        this.insetBottom = i2;
        this.insetLeft = i3;
        this.insetRight = i4;
        if (z) {
            this.chromeLaidOut = true;
            layoutChrome();
        }
        this.drawer.onInsets(i, i2, i3, i4, i5);
        this.search.onInsets(i, i2, i3, i4, i5);
        this.feedPage.onInsets(i, i2, i3, i4, i5);
    }

    @Override // android.view.ViewGroup
    public boolean onInterceptTouchEvent(MotionEvent motionEvent) {
        int actionMasked = motionEvent.getActionMasked();
        if (actionMasked == 0) {
            onDown(motionEvent);
            return false;
        }
        if (this.vt != null) {
            this.vt.addMovement(motionEvent);
        }
        if (actionMasked == 2) {
            return claim(motionEvent);
        }
        return false;
    }

    void onItemLongPress(View view, final HomeItem homeItem) {
        List<MenuOverlay.Entry> list;
        if (this.drag.isBusy()) {
            return;
        }
        if ((this.menu == null || this.menu.isGone()) && this.axis == 0) {
            this.drag.arm(view, homeItem);
            Util.longPress(view);
            requestDisallow();
            if (homeItem.type == 2) {
                list = new ArrayList<>();
                list.add(new MenuOverlay.Entry(24, "Rename", false, new Runnable() { // from class: app.personal.launcher.HomeSurface.23
                    @Override // java.lang.Runnable
                    public void run() {
                        Prompts.text(HomeSurface.this.getContext(), "Rename Folder", "Name", homeItem.title, "Save", new Prompts.TextCallback() { // from class: app.personal.launcher.HomeSurface.23.1
                            @Override // app.personal.launcher.Prompts.TextCallback
                            public void onText(String str) {
                                if (str.length() == 0) {
                                    return;
                                }
                                homeItem.title = str;
                                HomeSurface.this.model.save();
                                HomeSurface.this.refreshFolderIcon(homeItem);
                            }
                        }).show();
                    }
                }));
                list.add(new MenuOverlay.Entry(2, "Remove Folder", true, new Runnable() { // from class: app.personal.launcher.HomeSurface.24
                    @Override // java.lang.Runnable
                    public void run() {
                        HomeSurface.this.model.dissolve(homeItem);
                        HomeSurface.this.syncHome(true);
                    }
                }));
            } else if (homeItem.type == 0) {
                AppEntry find = LauncherApp.I.apps.find(homeItem.pkg, homeItem.cls, homeItem.serial);
                if (find == null) {
                    this.drag.disarm();
                    return;
                }
                list = appEntries(find, view, true, false);
            } else {
                list = null;
            }
            if (list != null && !this.editing) {
                list.add(new MenuOverlay.Entry(6, "Select Apps", false, new Runnable() { // from class: app.personal.launcher.HomeSurface.25
                    @Override // java.lang.Runnable
                    public void run() {
                        HomeSurface.this.enterEdit(homeItem);
                    }
                }));
            }
            if (list == null) {
                ArrayList arrayList = new ArrayList();
                if (homeItem.isStack()) {
                    arrayList.add(new MenuOverlay.Entry(37, "Edit Stack", false, new Runnable() { // from class: app.personal.launcher.HomeSurface.26
                        @Override // java.lang.Runnable
                        public void run() {
                            HomeSurface.this.act.pushPane(new StackEditor(HomeSurface.this.getContext(), HomeSurface.this, homeItem));
                        }
                    }));
                }
                final String idOf = Notes.idOf(homeItem.provider);
                if (idOf != null) {
                    arrayList.add(new MenuOverlay.Entry(24, "Edit Note", false, new Runnable() { // from class: app.personal.launcher.HomeSurface.27
                        @Override // java.lang.Runnable
                        public void run() {
                            PrismCards.edit(HomeSurface.this.getContext(), idOf);
                        }
                    }));
                }
                arrayList.add(new MenuOverlay.Entry(8, "Resize", false, new Runnable() { // from class: app.personal.launcher.HomeSurface.28
                    @Override // java.lang.Runnable
                    public void run() {
                        HomeSurface.this.startResize(homeItem);
                    }
                }));
                if (homeItem.type == 1) {
                    arrayList.add(new MenuOverlay.Entry(37, "Make a Smart Stack", false, new Runnable() { // from class: app.personal.launcher.HomeSurface.29
                        @Override // java.lang.Runnable
                        public void run() {
                            HomeSurface.this.makeStack(homeItem);
                        }
                    }));
                }
                arrayList.add(new MenuOverlay.Entry(12, homeItem.isStack() ? "Remove Stack" : "Remove Widget", true, new Runnable() { // from class: app.personal.launcher.HomeSurface.30
                    @Override // java.lang.Runnable
                    public void run() {
                        HomeSurface.this.removeItem(homeItem);
                    }
                }));
                list = arrayList;
            }
            showMenu(view, list);
        }
    }

    void onLeave() {
        dismissMenu();
        exitEdit();
        if (this.searchP > 0.02f) {
            this.searchSpring.cancel();
            setSearchP(0.0f);
            this.search.onClosed();
        }
        this.drawer.onLeave();
    }

    @Override // app.personal.launcher.PagerView.Listener
    public void onPosition(float f) {
        updateDots(f);
        updateWallpaperOffset(false);
        float clamp = Util.clamp(f, 0.0f, 1.0f);
        this.dockBox.setAlpha(clamp);
        this.pill.setAlpha(clamp);
        this.pill.setTranslationY((1.0f - clamp) * Util.dpf(getContext(), 28.0f));
        this.pill.setEnabled(clamp > 0.5f);
        this.dockBox.setVisibility(clamp <= 0.01f ? 4 : 0);
        this.dots.setAlpha(clamp);
        this.dots.setVisibility(clamp > 0.01f ? 0 : 4);
        this.dockBox.setTranslationY((1.0f - clamp) * Util.dpf(getContext(), 36.0f));
        if (this.editing) {
            if (f < 0.6f) {
                exitEdit();
            } else {
                this.pill.setAlpha(0.0f);
                this.dots.setAlpha(0.0f);
            }
        }
        updateBlur();
    }

    void onReturn() {
        for (View view : this.views.values()) {
            if (view instanceof StackView) {
                ((StackView) view).smartRotate();
            }
        }
    }

    @Override // app.personal.launcher.PagerView.Listener
    public void onSettled(int i) {
        this.feedPage.onSettled(i == 0);
        if (this.lastSettled >= 0 && i != this.lastSettled && this.pager.settledByUser()) {
            Haptics.pageSnap(this);
        }
        this.lastSettled = i;
        if (!this.tempPage || this.drag.active) {
            return;
        }
        this.tempPage = false;
        syncHome(false);
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    @Override // android.view.View
    public boolean onTouchEvent(MotionEvent motionEvent) {
        int actionMasked = motionEvent.getActionMasked();
        float rawX = motionEvent.getRawX();
        float rawY = motionEvent.getRawY();
        if (actionMasked != 0) {
            if (this.vt != null) {
                this.vt.addMovement(motionEvent);
            }
            switch (actionMasked) {
                case 1:
                case 3:
                    cancelHomeLongPress();
                    boolean z = actionMasked == 3;
                    int i = this.axis;
                    this.axis = 0;
                    if (i != 0) {
                        this.vt.computeCurrentVelocity(1000);
                        float xVelocity = this.vt.getXVelocity();
                        float yVelocity = this.vt.getYVelocity();
                        switch (i) {
                            case 1:
                                this.pager.endDrag(z ? 0.0f : xVelocity);
                                break;
                            case 2:
                            case 4:
                                float travelDrawer = z ? 0.0f : (-yVelocity) / travelDrawer();
                                this.drawerSpring.start(this.drawerP, this.drawerP + (travelDrawer * 0.12f) > 0.5f ? 1.0f : 0.0f, travelDrawer);
                                break;
                            case 3:
                            case 5:
                                float travelSearch = z ? 0.0f : yVelocity / travelSearch();
                                float f = this.searchP + (travelSearch * 0.12f) <= 0.5f ? 0.0f : 1.0f;
                                if (f == 0.0f) {
                                    this.search.hideKeyboard();
                                }
                                this.searchSpring.start(this.searchP, f, travelSearch);
                                break;
                            case 6:
                                this.drag.end(rawX, rawY, z);
                                break;
                        }
                    } else {
                        if (this.drag.armed && z) {
                            this.drag.disarm();
                        }
                        if (!z && !this.drag.isBusy()) {
                            if (!this.editing) {
                                maybeDoubleTap(motionEvent);
                                break;
                            } else if (motionEvent.getEventTime() - this.downTime < ViewConfiguration.getLongPressTimeout() && Math.hypot(motionEvent.getRawX() - this.downX, motionEvent.getRawY() - this.downY) <= this.slop) {
                                exitEdit();
                                break;
                            }
                        }
                    }
                    break;
                case 2:
                    if (this.axis != 0) {
                        switch (this.axis) {
                            case 1:
                                this.pager.dragBy(rawX - this.startX);
                                break;
                            case 2:
                                setDrawerP((this.startY - rawY) / travelDrawer());
                                break;
                            case 3:
                                setSearchP((rawY - this.startY) / travelSearch());
                                break;
                            case 4:
                                setDrawerP(1.0f - ((rawY - this.startY) / travelDrawer()));
                                break;
                            case 5:
                                setSearchP(1.0f - ((this.startY - rawY) / travelSearch()));
                                break;
                            case 6:
                                this.drag.move(rawX, rawY);
                                break;
                        }
                    } else {
                        claim(motionEvent);
                        break;
                    }
                    break;
            }
        } else {
            onDown(motionEvent);
            this.downTime = motionEvent.getEventTime();
            if (!overlayOpen() && this.pager.position() > 0.9f && !this.pager.isAnimating() && (this.menu == null || this.menu.isGone())) {
                postDelayed(this.longPressRun, ViewConfiguration.getLongPressTimeout());
            }
        }
        return true;
    }

    public void openDrawer() {
        exitEdit();
        if (this.searchP > 0.02f) {
            closeSearch();
        }
        dismissMenu();
        if (this.drawerP < 0.02f) {
            this.drawer.onOpening();
        }
        this.drawerSpring.start(this.drawerP, 1.0f, 0.0f);
    }

    void openFolder(HomeItem homeItem, View view) {
        if (this.folderView != null || this.drag.isBusy()) {
            return;
        }
        dismissMenu();
        view.getLocationOnScreen(new int[2]);
        this.dragLayer.getLocationOnScreen(new int[2]);
        this.folderView = new FolderView(getContext(), this, homeItem, (r0[0] - r1[0]) + (view.getWidth() / 2.0f), (r0[1] - r1[1]) + (view.getHeight() / 2.0f));
        this.dragLayer.addView(this.folderView, new FrameLayout.LayoutParams(-1, -1));
        this.folderView.open();
        Haptics.open(this);
    }

    public void openSearch() {
        exitEdit();
        if (this.drawerP > 0.02f) {
            closeDrawer();
        }
        dismissMenu();
        if (this.searchP < 0.02f) {
            this.search.onOpening();
        }
        this.searchSpring.start(this.searchP, 1.0f, 0.0f);
    }

    public void openSearchWith(String str) {
        openSearch();
        this.search.prefill(str);
    }

    public boolean overlayOpen() {
        return this.drawerP > 0.02f || this.searchP > 0.02f;
    }

    void playChargeGlow() {
        if (LauncherApp.I.prefs.getBool("charge_glow", true) && !overlayOpen() && this.folderView == null && this.pager.position() >= 0.9f) {
            this.chargeGlow.play();
            Haptics.open(this);
        }
    }

    void playSettle() {
        int targetPage;
        if (LauncherApp.I.prefs.settleAnim() && !overlayOpen() && this.folderView == null && !this.drag.isBusy() && this.resizer == null && getWidth() != 0 && (targetPage = this.pager.targetPage()) >= 1 && !this.pageLayouts.isEmpty()) {
            if (this.settle != null) {
                this.settle.end();
            }
            final ArrayList<View> arrayList = new ArrayList();
            CellLayout cellLayout = this.pageLayouts.get(Util.clampi(targetPage - 1, 0, this.pageLayouts.size() - 1));
            if (cellLayout != null) {
                arrayList.addAll(cellLayout.itemViews());
            }
            if (this.header != null && this.header.getParent() != null && this.header.isShown()) {
                arrayList.add(this.header);
            }
            arrayList.addAll(this.dockLayout.itemViews());
            final ArrayList arrayList2 = new ArrayList();
            int[] iArr = new int[2];
            getLocationInWindow(new int[2]);
            float width = getWidth() / 2.0f;
            float height = getHeight() * 0.45f;
            float hypot = (float) Math.hypot(getWidth() / 2.0f, getHeight() / 2.0f);
            for (int size = arrayList.size() - 1; size >= 0; size--) {
                View view = (View) arrayList.get(size);
                if (view.getVisibility() != 0 || view.getAlpha() < 0.99f) {
                    arrayList.remove(size);
                }
            }
            if (arrayList.isEmpty()) {
                return;
            }
            Iterator it = arrayList.iterator();
            while (it.hasNext()) {
                ((View) it.next()).getLocationInWindow(iArr);
                arrayList2.add(Float.valueOf((((float) Math.hypot(((iArr[0] - r5[0]) + (r0.getWidth() / 2.0f)) - width, ((r0.getHeight() / 2.0f) + (iArr[1] - r5[1])) - height)) / hypot) * 120.0f));
            }
            final DecelerateInterpolator decelerateInterpolator = new DecelerateInterpolator(2.2f);
            this.settle = ValueAnimator.ofFloat(0.0f, 500.0f);
            this.settle.setDuration(Math.round(500.0f));
            this.settle.setInterpolator(new LinearInterpolator());
            this.settle.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: app.personal.launcher.HomeSurface.54
                @Override // android.animation.ValueAnimator.AnimatorUpdateListener
                public void onAnimationUpdate(ValueAnimator valueAnimator) {
                    float floatValue = ((Float) valueAnimator.getAnimatedValue()).floatValue();
                    int i = 0;
                    while (true) {
                        int i2 = i;
                        if (i2 >= arrayList.size()) {
                            return;
                        }
                        float interpolation = decelerateInterpolator.getInterpolation(Util.clamp((floatValue - ((Float) arrayList2.get(i2)).floatValue()) / 380.0f, 0.0f, 1.0f));
                        View view2 = (View) arrayList.get(i2);
                        float f = 0.9f + (0.1f * interpolation);
                        view2.setScaleX(f);
                        view2.setScaleY(f);
                        view2.setAlpha((interpolation * 0.75f) + 0.25f);
                        i = i2 + 1;
                    }
                }
            });
            this.settle.addListener(new AnimatorListenerAdapter() { // from class: app.personal.launcher.HomeSurface.55
                @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
                public void onAnimationEnd(Animator animator) {
                    for (View view2 : arrayList) {
                        view2.setScaleX(1.0f);
                        view2.setScaleY(1.0f);
                        view2.setAlpha(1.0f);
                    }
                }
            });
            for (View view2 : arrayList) {
                view2.setScaleX(0.9f);
                view2.setScaleY(0.9f);
                view2.setAlpha(0.25f);
            }
            this.settle.start();
        }
    }

    void rebound(HomeItem homeItem, int i) {
        boolean z;
        boolean contains = this.model.items.contains(homeItem);
        if (!contains) {
            Iterator<HomeItem> it = this.model.items.iterator();
            while (true) {
                z = contains;
                if (!it.hasNext()) {
                    break;
                }
                HomeItem next = it.next();
                if (next.isStack() && next.kids.contains(homeItem)) {
                    z = true;
                }
                contains = z;
            }
        } else {
            z = contains;
        }
        if (!z) {
            this.act.deleteWidget(i);
            return;
        }
        homeItem.widgetId = i;
        View remove = this.views.remove(homeItem);
        if (remove != null && (remove.getParent() instanceof ViewGroup)) {
            ((ViewGroup) remove.getParent()).removeView(remove);
        }
        this.model.save();
        syncHome(false);
    }

    void refreshFolderIcon(HomeItem homeItem) {
        View view = this.views.get(homeItem);
        if (view instanceof AppIconView) {
            ((AppIconView) view).bindFolder(homeItem, !homeItem.isDock() && LauncherApp.I.prefs.labels());
        }
    }

    void refreshIconWatch() {
        for (View view : this.views.values()) {
            if (view instanceof AppIconView) {
                ((AppIconView) view).refreshIcon();
            } else {
                view.invalidate();
            }
        }
        this.drawer.reload();
        invalidate();
    }

    public void refreshIcons() {
        LauncherApp.I.icons.applySize();
        for (View view : this.views.values()) {
            if (view instanceof AppIconView) {
                ((AppIconView) view).refreshStyle();
                ((AppIconView) view).refreshIcon();
            }
        }
        Iterator<CellLayout> it = this.pageLayouts.iterator();
        while (it.hasNext()) {
            it.next().requestLayout();
        }
        this.dockLayout.requestLayout();
        this.drawer.reload();
        LauncherApp.I.icons.prewarm(LauncherApp.I.apps.all());
    }

    public void refreshLabels() {
        syncHome(false);
        this.drawer.reload();
    }

    void removeItem(final HomeItem homeItem) {
        String str;
        String snapshot = this.model.snapshot();
        this.model.remove(homeItem);
        syncHome(true);
        if (homeItem.type == 1 || homeItem.type == 4) {
            str = "Widget removed";
        } else if (homeItem.isStack()) {
            str = "Smart Stack removed";
        } else if (homeItem.isFolder()) {
            str = "Removed " + (homeItem.title == null ? "folder" : homeItem.title);
        } else {
            AppEntry find = LauncherApp.I.apps.find(homeItem.pkg, homeItem.cls, homeItem.serial);
            str = "Removed " + (find != null ? find.label : "app") + " from Home";
        }
        final List<String> notesOf = notesOf(homeItem);
        offerUndo(str, snapshot, homeItem.isBlock() ? new Runnable() { // from class: app.personal.launcher.HomeSurface.11
            @Override // java.lang.Runnable
            public void run() {
                HomeSurface.this.deleteWidgetsOf(homeItem);
                for (String str2 : notesOf) {
                    if (!HomeSurface.this.hasNote(str2)) {
                        Notes.forget(str2);
                    }
                }
            }
        } : null);
    }

    void requestDisallow() {
        if (getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(true);
        }
    }

    public void resetHome() {
        Iterator it = new ArrayList(this.model.items).iterator();
        while (it.hasNext()) {
            deleteWidgetsOf((HomeItem) it.next());
        }
        this.model.reset();
        this.model.seed(getContext(), LauncherApp.I.apps);
        syncHome(true);
    }

    void resumeAurora() {
        Gfx.resume(this.feedPage);
        this.drawer.resumeAurora();
        this.search.resumeAurora();
    }

    public void showFeed() {
        this.pager.snapTo(0, 0.0f);
    }

    void showMenu(View view, List<MenuOverlay.Entry> list) {
        Rect rect;
        dismissMenu();
        int[] iArr = new int[2];
        int[] iArr2 = new int[2];
        view.getLocationOnScreen(iArr);
        this.dragLayer.getLocationOnScreen(iArr2);
        if (view instanceof AppIconView) {
            AppIconView appIconView = (AppIconView) view;
            int i = LauncherApp.I.icons.sizePx;
            float iconCenterY = AppIconView.iconCenterY(getContext(), view.getHeight(), appIconView.labelShown());
            int width = (iArr[0] - iArr2[0]) + (view.getWidth() / 2);
            int i2 = (int) (((iArr[1] - iArr2[1]) + iconCenterY) - (i / 2.0f));
            rect = new Rect(width - (i / 2), i2, width + (i / 2), i + i2);
            this.liftView = appIconView;
            appIconView.setLift(1.0f);
        } else {
            rect = new Rect(iArr[0] - iArr2[0], iArr[1] - iArr2[1], (iArr[0] - iArr2[0]) + view.getWidth(), (iArr[1] - iArr2[1]) + view.getHeight());
        }
        this.menu = new MenuOverlay(getContext(), rect, list, new MenuOverlay.Dismiss() { // from class: app.personal.launcher.HomeSurface.44
            @Override // app.personal.launcher.MenuOverlay.Dismiss
            public void onDismiss() {
                if (HomeSurface.this.liftView != null) {
                    HomeSurface.this.liftView.setLift(0.0f);
                    HomeSurface.this.liftView = null;
                }
                if (HomeSurface.this.drag.active) {
                    return;
                }
                HomeSurface.this.drag.disarm();
            }
        });
        this.dragLayer.addView(this.menu, new FrameLayout.LayoutParams(-1, -1));
        if ((view instanceof AppIconView) && ((AppIconView) view).iconBitmap() != null) {
            float width2 = rect.width() * 0.03f;
            this.menu.focus(((AppIconView) view).iconBitmap(), new RectF(rect.left - width2, rect.top - width2, rect.right + width2, width2 + rect.bottom));
        } else {
            if (view.getWidth() <= 0 || view.getHeight() <= 0) {
                return;
            }
            try {
                Bitmap createBitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
                view.draw(new Canvas(createBitmap));
                this.menu.focus(createBitmap, new RectF(rect), Util.dpf(getContext(), 22.0f));
            } catch (Throwable th) {
            }
        }
    }

    void stackChanged(HomeItem homeItem) {
        this.model.save();
        syncHome(false);
    }

    void startResize(HomeItem homeItem) {
        closeResize();
        View view = this.views.get(homeItem);
        if (view == null || !(view.getParent() instanceof CellLayout)) {
            return;
        }
        AppWidgetProviderInfo appWidgetProviderInfo = null;
        if (homeItem.type == 1) {
            try {
                appWidgetProviderInfo = this.act.widgetManager.getAppWidgetInfo(homeItem.widgetId);
            } catch (Exception e) {
            }
        }
        ResizeOverlay resizeOverlay = new ResizeOverlay(getContext(), this, (CellLayout) view.getParent(), homeItem, appWidgetProviderInfo);
        if (!resizeOverlay.canResize()) {
            Util.toast(getContext(), "This widget can't be resized");
            return;
        }
        this.resizer = resizeOverlay;
        resizeOverlay.setAlpha(0.0f);
        this.dragLayer.addView(resizeOverlay, new FrameLayout.LayoutParams(-1, -1));
        resizeOverlay.animate().alpha(1.0f).setDuration(160L).start();
    }

    void stepPage(int i) {
        int page = this.pager.page() + i;
        if (page < 1) {
            return;
        }
        if (page - 1 >= this.pageLayouts.size()) {
            if (this.pageLayouts.size() >= 6) {
                return;
            }
            int i2 = 0;
            for (HomeItem homeItem : this.model.items) {
                if (homeItem.page == this.pageLayouts.size() - 1 && homeItem != this.drag.item) {
                    i2++;
                }
                i2 = i2;
            }
            if (i2 == 0) {
                return;
            }
            this.tempPage = true;
            syncHome(false);
        }
        this.pager.snapTo(page, 0.0f);
    }

    public void syncBlur() {
        updateBlur();
    }

    void syncHome(boolean z) {
        View view;
        AppRepo appRepo = LauncherApp.I.apps;
        int pageCount = this.model.pageCount() + (this.tempPage ? 1 : 0);
        boolean z2 = false;
        while (this.pageLayouts.size() < pageCount) {
            this.pageLayouts.add(newPageLayout());
            z2 = true;
        }
        if (appRepo.isLoaded()) {
            Set newSetFromMap = Collections.newSetFromMap(new IdentityHashMap());
            boolean labels = LauncherApp.I.prefs.labels();
            for (HomeItem homeItem : this.model.items) {
                CellLayout cellLayout = homeItem.isDock() ? this.dockLayout : homeItem.page < this.pageLayouts.size() ? this.pageLayouts.get(homeItem.page) : null;
                if (cellLayout != null) {
                    View view2 = this.views.get(homeItem);
                    if (view2 == null) {
                        view = makeView(homeItem);
                        if (view != null) {
                            this.views.put(homeItem, view);
                        }
                    } else {
                        view = view2;
                    }
                    newSetFromMap.add(homeItem);
                    if (view.getParent() != cellLayout) {
                        if (view.getParent() instanceof ViewGroup) {
                            ((ViewGroup) view.getParent()).removeView(view);
                        }
                        cellLayout.addItemView(view, homeItem);
                    }
                    if (view instanceof AppIconView) {
                        ((AppIconView) view).setShowLabel(!homeItem.isDock() && labels);
                    }
                    if (view instanceof StackView) {
                        ((StackView) view).sync();
                    }
                    if (homeItem.isFolder() && (view instanceof AppIconView)) {
                        ((AppIconView) view).bindFolder(homeItem, !homeItem.isDock() && labels);
                    }
                    if (view instanceof AppIconView) {
                        ((AppIconView) view).setEditing(this.editing, this.picked.contains(homeItem));
                    }
                }
            }
            if (this.editing) {
                this.picked.retainAll(newSetFromMap);
                updateEditBar();
            }
            Iterator<Map.Entry<HomeItem, View>> it = this.views.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<HomeItem, View> next = it.next();
                if (!newSetFromMap.contains(next.getKey())) {
                    View value = next.getValue();
                    if (value.getParent() instanceof ViewGroup) {
                        ((ViewGroup) value.getParent()).removeView(value);
                    }
                    it.remove();
                }
            }
        }
        while (this.pageLayouts.size() > pageCount) {
            this.pageLayouts.remove(this.pageLayouts.size() - 1).removeAllViews();
            z2 = true;
        }
        boolean clockHeader = LauncherApp.I.prefs.clockHeader();
        for (int i = 0; i < this.pageLayouts.size(); i++) {
            if (i == 0 && clockHeader) {
                if (this.header == null) {
                    this.header = new HomeHeader(getContext(), this);
                }
                this.pageLayouts.get(0).setHeader(this.header, 2);
            } else {
                this.pageLayouts.get(i).setHeader(null, 0);
            }
        }
        if (z2) {
            ArrayList arrayList = new ArrayList();
            arrayList.add(this.feedPage);
            arrayList.addAll(this.pageLayouts);
            this.pager.setPages(arrayList);
            if (this.pager.position() > arrayList.size() - 1) {
                this.pager.jumpTo(arrayList.size() - 1);
            }
        }
        if (z) {
            Iterator<CellLayout> it2 = this.pageLayouts.iterator();
            while (it2.hasNext()) {
                it2.next().animateNextLayout();
            }
            this.dockLayout.animateNextLayout();
        } else {
            Iterator<CellLayout> it3 = this.pageLayouts.iterator();
            while (it3.hasNext()) {
                it3.next().requestLayout();
            }
            this.dockLayout.requestLayout();
        }
        updateDots(this.pager.position());
        if (this.folderView != null) {
            if (this.model.items.contains(this.folderView.folder)) {
                this.folderView.rebuild();
            } else {
                closeFolderNow();
            }
        }
    }

    String targetNoteId() {
        for (HomeItem homeItem : this.model.items) {
            String idOf = Notes.idOf(homeItem.provider);
            if (idOf != null) {
                return idOf;
            }
            if (homeItem.isStack()) {
                Iterator<HomeItem> it = homeItem.kids.iterator();
                while (it.hasNext()) {
                    String idOf2 = Notes.idOf(it.next().provider);
                    if (idOf2 != null) {
                        return idOf2;
                    }
                }
            }
        }
        return "main";
    }

    void updateWallpaperOffset(boolean z) {
        float f = 0.5f;
        IBinder windowToken = getWindowToken();
        if (windowToken == null) {
            return;
        }
        int max = Math.max(1, this.pager.count() - 1);
        if (LauncherApp.I.prefs.parallax() && max > 1) {
            f = Util.clamp((this.pager.position() - 1.0f) / (max - 1), 0.0f, 1.0f);
        }
        if (z || Math.abs(f - this.wallX) >= 0.0015f) {
            this.wallX = f;
            try {
                WallpaperManager wallpaperManager = WallpaperManager.getInstance(getContext());
                wallpaperManager.setWallpaperOffsetSteps(max > 1 ? 1.0f / (max - 1) : 1.0f, 1.0f);
                wallpaperManager.setWallpaperOffsets(windowToken, f, 0.5f);
            } catch (Exception e) {
            }
        }
    }

    View viewOf(HomeItem homeItem) {
        return this.views.get(homeItem);
    }

    boolean wantsTilt() {
        if (coversWallpaper()) {
            return LauncherApp.I.prefs.shimmer() > 0 && this.drawerP > 0.5f && this.searchP <= 0.5f && this.pager.position() >= 0.5f;
        }
        return true;
    }
}
