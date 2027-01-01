package app.personal.launcher;

import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The home surface: feed page, home pages, dock, drawer, search, and all the gestures between them. */
public class HomeSurface extends FrameLayout implements Ui.InsetsAware, AppRepo.Listener, PagerView.Listener {
    static final int NONE = 0, PAGER = 1, DRAWER_OPEN = 2, SEARCH_OPEN = 3, DRAWER_CLOSE = 4, SEARCH_CLOSE = 5, DRAG = 6, ICON_UP = 7;

    final HomeActivity act;
    final HomeModel model;
    final FrameLayout homeLayer;
    final PagerView pager;
    final FeedPageView feedPage;
    final List<CellLayout> pageLayouts = new ArrayList<CellLayout>();
    final FrameLayout dockBox;
    private View pill;
    private HomeHeader header;
    final CellLayout dockLayout;
    final PageDots dots;
    /** Null until Home has drawn its first frame; see {@link #ready}. */
    DrawerView drawer;
    SearchView search;
    final FrameLayout dragLayer;
    final DragController drag;
    private final Map<HomeItem, View> views = new IdentityHashMap<HomeItem, View>();
    boolean tempPage;

    float drawerP, searchP;
    private boolean chromeLaidOut;
    private boolean searchResettle;
    private int axis;
    private float downX, downY, startX, startY;
    private boolean downOnWidget;
    private long downTime, lastTapTime;
    private float lastTapX, lastTapY;
    private VelocityTracker vt;
    private final int slop;
    private MenuOverlay menu;
    private ResizeOverlay resizer;
    private FolderView folderView;
    private AppIconView liftView;
    private final Spring drawerSpring, searchSpring;
    private int insetTop, insetBottom, insetLeft, insetRight, insetIme, pageBottom;
    private final Runnable longPressRun = new Runnable() {
        @Override
        public void run() {
            if (axis == NONE && !drag.isBusy()) showHomeMenu();
        }
    };

    public HomeSurface(HomeActivity a) {
        super(a);
        act = a;
        slop = (int) (ViewConfiguration.get(a).getScaledTouchSlop() * 0.9f);
        model = HomeModel.load(LauncherApp.I.prefs);

        homeLayer = new FrameLayout(a);
        addView(homeLayer, new FrameLayout.LayoutParams(-1, -1));
        pager = new PagerView(a);
        pager.setListener(this);
        homeLayer.addView(pager, new FrameLayout.LayoutParams(-1, -1));
        feedPage = new FeedPageView(a);

        dockBox = new FrameLayout(a);
        dockBox.setBackground(DockGlass.make(a));
        dockLayout = new CellLayout(a, HomeModel.cols(), 1);
        dockLayout.setPadding(Util.dp(a, 8), Util.dp(a, 6), Util.dp(a, 8), Util.dp(a, 6));
        dockBox.addView(dockLayout, new FrameLayout.LayoutParams(-1, -1));
        dots = new PageDots(a);
        dots.setListener(new PageDots.Listener() {
            @Override
            public void onDotTapped(int index) {
                if (!overlayOpen()) pager.snapTo(index, 0f);
            }
        });
        pill = makePill(a);
        homeLayer.addView(pill, new FrameLayout.LayoutParams(-1, Util.dp(a, Aurora.BTN_DP), Gravity.BOTTOM));
        homeLayer.addView(dots, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        homeLayer.addView(dockBox, new FrameLayout.LayoutParams(-1, Util.dp(a, 88), Gravity.BOTTOM));
        chargeGlow = new ChargeGlow(a, dockBox);
        homeLayer.addView(chargeGlow, new FrameLayout.LayoutParams(-1, -1));

        dragLayer = new FrameLayout(a);
        dragLayer.setClipChildren(false);
        addView(dragLayer, new FrameLayout.LayoutParams(-1, -1));
        drag = new DragController(this);

        drawerSpring = new Spring(0.46f, 0.9f, new Spring.Listener() {
            @Override
            public void onValue(float v) {
                setDrawerP(v);
            }

            @Override
            public void onEnd() {
                if (drawerP >= 0.99f) drawer.onOpened();
                else drawer.onClosed();
            }
        });
        searchSpring = new Spring(0.46f, 0.9f, new Spring.Listener() {
            @Override
            public void onValue(float v) {
                setSearchP(v);
            }

            @Override
            public void onEnd() {
                // after an abandoned back gesture, don't pop the keyboard back up
                if (searchP >= 0.99f) {
                    if (!searchResettle) search.onOpened();
                } else {
                    search.onClosed();
                }
                searchResettle = false;
            }
        });

        // Home shows first; the drawer and search are built once it has
        postOnAnimation(new Runnable() {
            @Override
            public void run() {
                postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (isAttachedToWindow() && HomeActivity.I == act) ready();
                    }
                }, 200);
            }
        });

        LauncherApp.I.apps.addListener(this);
        if (LauncherApp.I.prefs.clockHeader() && !LauncherApp.I.prefs.getBool("hdr_migrated", false)) {
            LauncherApp.I.prefs.putBool("hdr_migrated", true);
            model.reflow();
        }
        // 5.0: the clock becomes a widget of its own, in the rows it used to keep for itself, so it
        // can be moved, resized, stacked or removed (Add widget › Clock brings it back)
        if (!LauncherApp.I.prefs.getBool("clock_card_50", false)) {
            LauncherApp.I.prefs.putBool("clock_card_50", true);
            if (LauncherApp.I.prefs.clockHeader()) {
                LauncherApp.I.prefs.setClockHeader(false);
                if (LauncherApp.I.prefs.getBool("home_seeded", false)) model.addClockCard();
            }
        }
        // 5.2.2: a layout still arranged for another number of columns (the dock had four, always)
        model.regrid();
        // onAppsChanged builds Home itself when the app list is already there
        if (LauncherApp.I.apps.isLoaded()) onAppsChanged();
        else syncHome(false);
        pager.jumpTo(1);
    }

    // --------------------------------------------------------------- chrome

    private View makePill(final Context a) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Util.dp(a, 20), 0, Util.dp(a, 18), 0);
        // Duskfall: universal search on a raised field (12dp corners, #0A0E18 over the wallpaper)
        row.setBackground(Glass.card(a));
        Ui.IconButton g = new Ui.IconButton(a, Glyphs.SEARCH, Aurora.TEXT, 22f);
        g.setClickable(false);
        row.addView(g, new LinearLayout.LayoutParams(Util.dp(a, 24), Util.dp(a, 24)));
        TextView t = Ui.text(a, "Search apps or type a command", 15f, Aurora.SUB, Fonts.jost(400));
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        // larger text: fewer words instead of a cut-off line
        if (t.getPaint().measureText(t.getText().toString()) > getResources().getDisplayMetrics().widthPixels - Util.dp(a, 120)) t.setText("Search apps");
        row.setContentDescription("Search apps or type a command");
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.leftMargin = Util.dp(a, 14);
        row.addView(t, tl);
        Ui.pressable(row);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.tick(v);
                openSearch();
            }
        });
        return row;
    }

    /** Positions the dock, search pill and page dots, and tells the pages how much room is left. */
    private void layoutChrome() {
        Context c = getContext();
        FrameLayout.LayoutParams dlp = (FrameLayout.LayoutParams) dockBox.getLayoutParams();
        // Duskfall: the dock is inset 20dp from the sides and sits 14dp above the bottom safe area
        dlp.bottomMargin = insetBottom + Util.dp(c, 14);
        dlp.leftMargin = insetLeft + Util.dp(c, Aurora.PAD_DP);
        dlp.rightMargin = insetRight + Util.dp(c, Aurora.PAD_DP);
        dockBox.setLayoutParams(dlp);
        int top = dlp.bottomMargin + dlp.height;
        boolean usePill = LauncherApp.I.prefs.searchPill();
        pill.setVisibility(usePill ? VISIBLE : GONE);
        if (usePill) {
            FrameLayout.LayoutParams pl = (FrameLayout.LayoutParams) pill.getLayoutParams();
            pl.bottomMargin = top + Util.dp(c, 18);
            pl.leftMargin = dlp.leftMargin;
            pl.rightMargin = dlp.rightMargin;
            pill.setLayoutParams(pl);
            top = pl.bottomMargin + pl.height;
        }
        FrameLayout.LayoutParams plp = (FrameLayout.LayoutParams) dots.getLayoutParams();
        plp.bottomMargin = top + Util.dp(c, 6);
        dots.setLayoutParams(plp);
        pageBottom = plp.bottomMargin + Util.dp(c, 24);
        if (editing) {
            // the edit bar sits above the dock; without the search pill there, the pages make room
            int barTop = dlp.bottomMargin + dlp.height + Util.dp(c, EDIT_GAP + EDIT_BAR_DP);
            pageBottom = Math.max(pageBottom, barTop + Util.dp(c, 6));
            placeEditBar();
        }
        for (CellLayout l : pageLayouts) padPage(l);
    }

    /** Applies the clock header and search pill settings. */
    public void applyChrome() {
        layoutChrome();
        applyGrid();
    }

    public void showFeed() {
        pager.snapTo(0, 0f);
    }

    // --------------------------------------------------------------- model sync

    private CellLayout newPageLayout() {
        CellLayout l = new CellLayout(getContext(), HomeModel.cols(), HomeModel.rows());
        padPage(l);
        return l;
    }

    private void padPage(CellLayout l) {
        Context c = getContext();
        // a widget is inset in its cells, so its edges line up with the search pill and the dock at 20dp
        l.setPadding(insetLeft + Util.dp(c, PAGE_SIDE_DP), insetTop + Util.dp(c, 9), insetRight + Util.dp(c, PAGE_SIDE_DP), pageBottom);
    }

    private static final int PAGE_SIDE_DP = Aurora.PAD_DP - CellLayout.INSET_DP;

    /**
     * How far above the bottom inset (or the keyboard) a message floats, in pixels: just over the
     * search pill or dock on Home, over the drawer's bar when that is open, low down elsewhere.
     */
    int toastClearance() {
        Context c = getContext();
        if (drawerP > 0.5f) return drawer.bottomBarHeight() + Util.dp(c, 12);
        if (searchP > 0.5f || pager.position() < 0.5f) return Util.dp(c, 28);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) dockBox.getLayoutParams();
        int top = lp.bottomMargin + lp.height;
        if (editing) {
            top += Util.dp(c, EDIT_GAP + EDIT_BAR_DP);
        } else if (pill.getVisibility() == VISIBLE) {
            lp = (FrameLayout.LayoutParams) pill.getLayoutParams();
            top = lp.bottomMargin + lp.height;
        }
        return top - insetBottom + Util.dp(c, 12);
    }

    CellLayout currentPageLayout() {
        if (pageLayouts.isEmpty()) return null;
        int idx = Util.clampi(pager.page() - 1, 0, pageLayouts.size() - 1);
        return pageLayouts.get(idx);
    }

    int currentModelPage() {
        return Util.clampi(pager.page() - 1, 0, Math.max(0, pageLayouts.size() - 1));
    }

    View viewOf(HomeItem it) {
        return views.get(it);
    }

    /** Icons are drawn a little smaller where a cell is too narrow for them (six columns, or big icons). */
    private float fitScale(boolean dock) {
        int side = dock ? 2 * Util.dp(getContext(), Aurora.PAD_DP + 8) : 2 * Util.dp(getContext(), PAGE_SIDE_DP);
        int w = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        float cell = (w - insetLeft - insetRight - side) / (float) HomeModel.cols();
        return Math.min(1f, cell * 0.86f / LauncherApp.I.icons.sizePx);
    }

    /** In the Outline dock, Two-tone icons are the drawings alone, with no tiles. */
    private static int formFor(HomeItem it) {
        return it.isDock() && DockGlass.bareIcons() ? IconStore.BARE : IconStore.FULL;
    }

    void syncHome(boolean animate) {
        AppRepo repo = LauncherApp.I.apps;
        int need = model.pageCount() + (tempPage ? 1 : 0);
        boolean structure = false;
        while (pageLayouts.size() < need) {
            pageLayouts.add(newPageLayout());
            structure = true;
        }
        if (repo.isLoaded()) {
            Set<HomeItem> live = Collections.newSetFromMap(new IdentityHashMap<HomeItem, Boolean>());
            boolean labels = LauncherApp.I.prefs.labels();
            for (HomeItem it : model.items) {
                CellLayout target = it.isDock() ? dockLayout : (it.page < pageLayouts.size() ? pageLayouts.get(it.page) : null);
                if (target == null) continue;
                View v = views.get(it);
                if (v == null) {
                    v = makeView(it);
                    if (v == null) continue;
                    views.put(it, v);
                }
                live.add(it);
                if (v.getParent() != target) {
                    if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
                    target.addItemView(v, it);
                }
                if (v instanceof AppIconView) {
                    ((AppIconView) v).setShowLabel(!it.isDock() && labels);
                    ((AppIconView) v).setForm(formFor(it));
                    ((AppIconView) v).setArtScale(fitScale(it.isDock()));
                }
                if (v instanceof StackView) ((StackView) v).sync();
                if (it.isFolder() && v instanceof AppIconView) ((AppIconView) v).bindFolder(it, !it.isDock() && labels);
                if (v instanceof AppIconView) ((AppIconView) v).setEditing(editing, picked.contains(it));
            }
            if (editing) {
                picked.retainAll(live);
                updateEditBar();
            }
            Iterator<Map.Entry<HomeItem, View>> iter = views.entrySet().iterator();
            while (iter.hasNext()) {
                Map.Entry<HomeItem, View> en = iter.next();
                if (!live.contains(en.getKey())) {
                    View v = en.getValue();
                    if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
                    iter.remove();
                }
            }
        }
        while (pageLayouts.size() > need) {
            CellLayout l = pageLayouts.remove(pageLayouts.size() - 1);
            l.removeAllViews();
            structure = true;
        }
        boolean hdr = LauncherApp.I.prefs.clockHeader();
        for (int i = 0; i < pageLayouts.size(); i++) {
            if (i == 0 && hdr) {
                if (header == null) header = new HomeHeader(getContext(), this);
                pageLayouts.get(0).setHeader(header, HomeModel.HEADER_ROWS);
            } else {
                pageLayouts.get(i).setHeader(null, 0);
            }
        }
        if (structure) {
            List<View> pages = new ArrayList<View>();
            pages.add(feedPage);
            pages.addAll(pageLayouts);
            pager.setPages(pages);
            if (pager.position() > pages.size() - 1) pager.jumpTo(pages.size() - 1);
        }
        if (animate) {
            for (CellLayout l : pageLayouts) l.animateNextLayout();
            dockLayout.animateNextLayout();
        } else {
            for (CellLayout l : pageLayouts) l.requestLayout();
            dockLayout.requestLayout();
        }
        updateDots(pager.position());
        if (folderView != null) {
            if (!model.items.contains(folderView.folder)) closeFolderNow();
            else folderView.rebuild();
        }
    }

    private View makeView(final HomeItem it) {
        final AppRepo repo = LauncherApp.I.apps;
        if (it.type == HomeItem.APP) {
            final AppEntry e = repo.find(it);
            if (e == null) return null;
            final AppIconView v = new AppIconView(getContext());
            v.setDepth(true);
            v.bind(e, true);
            v.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    if (editing) {
                        togglePick(it);
                        return;
                    }
                    v.liftThen(new Runnable() {
                        @Override
                        public void run() {
                            // the icon may have been handed a newer entry since (its app was updated)
                            repo.launch(v.entry != null ? v.entry : e, v);
                        }
                    });
                }
            });
            v.setOnLongClickListener(new Ui.LongPress() {
                @Override
                public boolean onLongClick(View view) {
                    onItemLongPress(v, it);
                    return true;
                }
            });
            return v;
        }
        if (it.type == HomeItem.FOLDER) {
            final AppIconView fv = new AppIconView(getContext());
            fv.setDepth(true);
            fv.bindFolder(it, true);
            fv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    if (editing) {
                        togglePick(it);
                        return;
                    }
                    final AppEntry first = it.cover ? firstOf(it) : null;
                    if (first == null) {
                        openFolder(it, fv);
                        return;
                    }
                    fv.liftThen(new Runnable() {
                        @Override
                        public void run() {
                            LauncherApp.I.apps.launch(first, fv);
                        }
                    });
                }
            });
            fv.setOnLongClickListener(new Ui.LongPress() {
                @Override
                public boolean onLongClick(View view) {
                    onItemLongPress(fv, it);
                    return true;
                }
            });
            return fv;
        }
        View w;
        if (it.type == HomeItem.STACK) {
            w = new StackView(getContext(), this, it);
        } else if (it.type == HomeItem.CARD) {
            WidgetFrame f = new WidgetFrame(getContext());
            f.addView(PrismCards.make(getContext(), it), new FrameLayout.LayoutParams(-1, -1));
            w = f;
        } else {
            w = act.makeWidgetView(it);
        }
        w.setOnLongClickListener(new Ui.LongPress() {
            @Override
            public boolean onLongClick(View view) {
                onItemLongPress(view, it);
                return true;
            }
        });
        return w;
    }

    void removeItem(final HomeItem it) {
        final String before = model.snapshot();
        final List<String> notes = notesOf(it);
        boolean written = false;
        for (String n : notes) if (Notes.get(n).trim().length() > 0) written = true;
        model.remove(it);
        syncHome(true);
        String what;
        // a note is only its widget: once Undo has passed, what was written goes with it
        if (it.type == HomeItem.CARD && written) what = "Note and its text removed";
        else if (it.isStack() && written) what = "Smart Stack and its notes removed";
        else if (it.type == HomeItem.WIDGET || it.type == HomeItem.CARD) what = "Widget removed";
        else if (it.isStack()) what = "Smart Stack removed";
        else if (it.isFolder()) what = "Removed " + (it.title == null ? "folder" : it.title);
        else {
            AppEntry e = LauncherApp.I.apps.find(it);
            what = "Removed " + (e != null ? e.label : "app") + " from Home";
        }
        offerUndo(what, before, it.isBlock() ? new Runnable() {
            @Override
            public void run() {
                deleteWidgetsOf(it);
                for (String n : notes) if (!hasNote(n)) Notes.forget(n);
            }
        } : letGo(it));
    }

    /** Ids of every Quick Note widget on Home, including ones inside stacks, in layout order. */
    List<String> noteIds() {
        List<String> out = new ArrayList<String>();
        for (HomeItem it : model.items) out.addAll(notesOf(it));
        return out;
    }

    /** Shows a message with Undo that puts Home back exactly as it was. */
    void offerUndo(String message, final String before, final Runnable commit) {
        final int rev = model.revision;
        act.toast(message, "Undo", new Runnable() {
            @Override
            public void run() {
                if (model.revision != rev) {
                    // Home changed since; putting the old layout back would undo that too
                    if (commit != null) commit.run();
                    act.toast("Home has changed since, so this can’t be undone", null, null, null);
                    return;
                }
                model.restore(before);
                syncHome(true);
            }
        }, commit);
    }

    /** Frees the system widgets held by an item (a widget, or every widget in a stack). */
    void deleteWidgetsOf(HomeItem it) {
        if (it.type == HomeItem.WIDGET && it.widgetId >= 0) act.deleteWidget(it.widgetId);
        if (it.isStack()) for (HomeItem k : it.kids) if (k.type == HomeItem.WIDGET && k.widgetId >= 0) act.deleteWidget(k.widgetId);
    }

    /** Back to the default layout; the old one can be put back until the message goes away. */
    public void resetHome() {
        // a widget still waiting on an earlier Undo is let go first
        if (act.hud != null) act.hud.commit();
        final String before = model.snapshot();
        final List<HomeItem> old = new ArrayList<HomeItem>(model.items);
        model.reset();
        model.seed(getContext(), LauncherApp.I.apps);
        syncHome(true);
        offerUndo("Home was reset", before, new Runnable() {
            @Override
            public void run() {
                for (HomeItem i : old) deleteWidgetsOf(i);
            }
        });
    }

    /** Lets go of the hosted widgets' views (or only the tiles standing in for lost ones), for syncHome to make anew. */
    private void renewWidgets(boolean all) {
        Iterator<Map.Entry<HomeItem, View>> i = views.entrySet().iterator();
        while (i.hasNext()) {
            Map.Entry<HomeItem, View> en = i.next();
            View v = en.getValue();
            if (v instanceof StackView) ((StackView) v).renew(all);
            if (en.getKey().type != HomeItem.WIDGET || (!all && v instanceof WidgetFrame)) continue;
            if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
            i.remove();
        }
    }

    /** The phone went from light to dark or back: widgets and icons have a look for each, Prism itself has one. */
    void nightChanged() {
        if (!drag.isBusy() && resizer == null) {
            renewWidgets(true);
            syncHome(false);
        }
        refreshIconWatch();
        LauncherApp.I.icons.prewarm(LauncherApp.I.apps.all());
    }

    /** Called when the icon style changes. */
    public void refreshIcons() {
        LauncherApp.I.icons.applySize();
        for (Map.Entry<HomeItem, View> en : views.entrySet()) {
            View v = en.getValue();
            if (v instanceof AppIconView) {
                ((AppIconView) v).setForm(formFor(en.getKey()));
                ((AppIconView) v).setArtScale(fitScale(en.getKey().isDock()));
                ((AppIconView) v).refreshStyle();
                ((AppIconView) v).refreshIcon();
            }
        }
        for (CellLayout l : pageLayouts) l.requestLayout();
        dockLayout.requestLayout();
        reloadDrawer();
        LauncherApp.I.icons.prewarm(LauncherApp.I.apps.all());
    }

    /** Called when the home grid size changes. */
    public void applyGrid() {
        closeResize();
        model.regrid();
        model.reflow();
        dockLayout.setCols(HomeModel.cols());
        for (CellLayout l : pageLayouts) l.removeAllViews();
        pageLayouts.clear();
        syncHome(false);
    }

    /** Redraws Home's icons (after a shimmer or reflection change). */
    void invalidateIcons() {
        for (View v : views.values()) v.invalidate();
    }

    /** Re-binds icons cheaply (after the tilt setting changes) so the right ones follow the tilt. */
    void refreshIconWatch() {
        for (View v : views.values()) {
            if (v instanceof AppIconView) ((AppIconView) v).refreshIcon();
            else v.invalidate();
        }
        reloadDrawer();
        invalidate();
    }

    public void refreshLabels() {
        syncHome(false);
        reloadDrawer();
    }

    /** Adds a Smart Stack or a Prism card (clock / note / feed headlines) to Home. */
    public void addPrismWidget(String what) {
        HomeItem it;
        if ("stack".equals(what)) {
            it = new HomeItem();
            it.type = HomeItem.STACK;
            it.kids.add(HomeItem.card("note:" + freshNoteId()));
            it.kids.add(HomeItem.card(PrismCards.FEED));
            it.sx = Math.min(4, HomeModel.cols());
            it.sy = 2;
        } else if ("note".equals(what)) {
            it = HomeItem.card("note:" + freshNoteId());
            it.sx = 2;
            it.sy = 2;
        } else {
            it = HomeItem.card(what);
            int[] span = PrismCards.span(what);
            it.sx = span[0];
            it.sy = span[1];
        }
        HomeItem placed = model.addBlock(it);
        if (placed == null) {
            Util.toast(getContext(), "No room on Home for this widget");
            return;
        }
        syncHome(false);
        pager.snapTo(placed.page + 1, 0);
    }

    /** The other of Prism's two clocks, in the same place and size. */
    void swapClock(HomeItem it) {
        int at = model.items.indexOf(it);
        if (at < 0) return;
        String before = model.snapshot();
        HomeItem to = HomeItem.card(PrismCards.CUT.equals(it.provider) ? PrismCards.CLOCK : PrismCards.CUT);
        to.page = it.page;
        to.cx = it.cx;
        to.cy = it.cy;
        to.sx = it.sx;
        to.sy = it.sy;
        model.items.set(at, to);
        model.save();
        syncHome(false);
        offerUndo("Clock changed", before, null);
    }

    /** The main note if nothing uses it yet, otherwise a new one. */
    String freshNoteId() {
        boolean used = false;
        for (HomeItem i : model.items) {
            if (Notes.MAIN.equals(Notes.idOf(i.provider))) used = true;
            if (i.isStack()) for (HomeItem k : i.kids) if (Notes.MAIN.equals(Notes.idOf(k.provider))) used = true;
        }
        return used ? Notes.newId() : Notes.MAIN;
    }

    /** The note a typed "note …" adds to: the first one on Home, else the main note. */
    String targetNoteId() {
        for (HomeItem i : model.items) {
            String id = Notes.idOf(i.provider);
            if (id != null) return id;
            if (i.isStack()) for (HomeItem k : i.kids) {
                id = Notes.idOf(k.provider);
                if (id != null) return id;
            }
        }
        return Notes.MAIN;
    }

    /** Whether a note with this id is on Home (as a card or inside a stack). */
    boolean hasNote(String id) {
        for (HomeItem i : model.items) {
            if (id.equals(Notes.idOf(i.provider))) return true;
            if (i.isStack()) for (HomeItem k : i.kids) if (id.equals(Notes.idOf(k.provider))) return true;
        }
        return false;
    }

    /** Note texts held by an item, to forget once its removal is final. */
    private static List<String> notesOf(HomeItem it) {
        List<String> out = new ArrayList<String>();
        String id = Notes.idOf(it.provider);
        if (id != null) out.add(id);
        if (it.isStack()) for (HomeItem k : it.kids) {
            String kid = Notes.idOf(k.provider);
            if (kid != null) out.add(kid);
        }
        return out;
    }

    void addWidgetToStack(HomeItem st, int widgetId, String provider) {
        if (!model.items.contains(st)) {
            act.deleteWidget(widgetId);
            return;
        }
        HomeItem k = new HomeItem();
        k.type = HomeItem.WIDGET;
        k.widgetId = widgetId;
        k.provider = provider;
        st.kids.add(k);
        st.stackIndex = st.kids.size() - 1;
        model.save();
        syncHome(false);
        View v = views.get(st);
        if (v instanceof StackView) ((StackView) v).showPage(st.stackIndex, false);
        StackEditor.refreshOpen();
    }

    /** A widget tile was set up again: it now shows the new widget, where it was. */
    void rebound(HomeItem it, int widgetId) {
        boolean here = model.items.contains(it);
        if (!here) {
            for (HomeItem st : model.items) if (st.isStack() && st.kids.contains(it)) here = true;
        }
        if (!here) {
            act.deleteWidget(widgetId);
            return;
        }
        it.widgetId = widgetId;
        View old = views.remove(it);
        if (old != null && old.getParent() instanceof ViewGroup) ((ViewGroup) old.getParent()).removeView(old);
        model.save();
        syncHome(false);
    }

    void addCardToStack(HomeItem st, String kind) {
        st.kids.add(HomeItem.card(kind));
        st.stackIndex = st.kids.size() - 1;
        model.save();
        syncHome(false);
        View v = views.get(st);
        if (v instanceof StackView) ((StackView) v).showPage(st.stackIndex, false);
    }

    /** Turns a widget into a one-widget stack in the same place, ready to add more. */
    void makeStack(HomeItem w) {
        View old = views.remove(w);
        if (old != null && old.getParent() instanceof ViewGroup) ((ViewGroup) old.getParent()).removeView(old);
        HomeItem k = new HomeItem();
        k.type = HomeItem.WIDGET;
        k.widgetId = w.widgetId;
        k.provider = w.provider;
        w.type = HomeItem.STACK;
        w.widgetId = -1;
        w.provider = null;
        w.kids.clear();
        w.kids.add(k);
        w.stackIndex = 0;
        model.save();
        syncHome(false);
        act.pushPane(new StackEditor(getContext(), this, w));
    }

    void stackChanged(HomeItem st) {
        model.save();
        syncHome(false);
    }

    /** Back on Home after being away: let stacks turn to what's new. */
    void onReturn() {
        for (View v : views.values()) if (v instanceof StackView) ((StackView) v).smartRotate();
    }

    /** False when Home has no room for it. */
    public boolean addWidgetItem(int widgetId, String provider, int sx, int sy) {
        HomeItem it = model.addWidget(widgetId, provider, sx, sy);
        if (it == null) {
            act.deleteWidget(widgetId);
            Util.toast(getContext(), "No room on Home for this widget");
            return false;
        }
        syncHome(false);
        pager.snapTo(it.page + 1, 0);
        return true;
    }

    /** Adds an app to Home from the drawer or search. */
    public void addToHome(AppEntry e) {
        if (model.findApp(e) != null) {
            Util.toast(getContext(), e.label + " is already on Home");
            return;
        }
        HomeItem it = model.addApp(e);
        if (it == null) {
            Util.toast(getContext(), "Home is full");
            return;
        }
        syncHome(false);
        Util.toast(getContext(), "Added " + e.label + " to Home");
    }

    @Override
    public void onAppsChanged() {
        AppRepo repo = LauncherApp.I.apps;
        model.seed(getContext(), repo);
        model.prune(repo);
        Pins.learnNames(model);
        renewWidgets(false); // a widget's app may be back
        syncHome(false);
        boolean labels = LauncherApp.I.prefs.labels();
        for (Map.Entry<HomeItem, View> en : views.entrySet()) {
            View v = en.getValue();
            if (v instanceof AppIconView && ((AppIconView) v).entry != null) {
                AppIconView av = (AppIconView) v;
                AppEntry ne = repo.find(av.entry);
                if (ne != null && ne != av.entry) av.bind(ne, !en.getKey().isDock() && labels);
            }
        }
        reloadDrawer();
        LauncherApp.I.icons.prewarm(repo.all());
    }

    // ------------------------------------------------------------------ menus

    private static final java.util.Comparator<ShortcutInfo> SHORTCUT_ORDER = new java.util.Comparator<ShortcutInfo>() {
        @Override
        public int compare(ShortcutInfo a, ShortcutInfo b) {
            boolean ma = a.isDeclaredInManifest(), mb = b.isDeclaredInManifest();
            if (ma != mb) return ma ? -1 : 1;
            return Integer.compare(a.getRank(), b.getRank());
        }
    };

    /** An app's own actions, at most four, in the order the app intends as the system launcher shows them:
     *  its built-in ones first, then those it adds as you use it, each by rank. */
    private static List<ShortcutInfo> shortcutsOf(AppEntry e) {
        List<ShortcutInfo> out = new ArrayList<ShortcutInfo>();
        try {
            LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery();
            q.setPackage(e.pkg);
            q.setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST);
            List<ShortcutInfo> got = LauncherApp.I.apps.launcherApps().getShortcuts(q, e.user);
            if (got == null) return out;
            List<ShortcutInfo> l = new ArrayList<ShortcutInfo>(got);
            Collections.sort(l, SHORTCUT_ORDER);
            for (ShortcutInfo si : l) {
                if (!si.isEnabled() || si.getShortLabel() == null) continue;
                if (out.size() >= 4) break;
                out.add(si);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private List<MenuOverlay.Entry> shortcutEntries(final AppEntry e) {
        List<MenuOverlay.Entry> out = new ArrayList<MenuOverlay.Entry>();
        for (final ShortcutInfo si : shortcutsOf(e)) {
            out.add(new MenuOverlay.Entry(0, String.valueOf(si.getShortLabel()), false, new Runnable() {
                @Override
                public void run() {
                    try {
                        LauncherApp.I.apps.launcherApps().startShortcut(si, null, null);
                    } catch (Exception ex) {
                        Util.toast(getContext(), "Can’t open shortcut");
                    }
                }
            }, true).aside(e.isPrivate ? null : new Runnable() {
                @Override
                public void run() {
                    pinToHome(Pins.of(e, si));
                }
            }, "Add " + si.getShortLabel() + " to Home"));
        }
        return out;
    }

    /** From an app's hold menu: one of its actions becomes an icon of its own. */
    void pinToHome(AppEntry e) {
        if (model.findApp(e) != null) {
            Util.toast(getContext(), e.label + " is already on Home");
            return;
        }
        if (!Pins.pin(e)) {
            Util.toast(getContext(), "Make Prism the default home app to add this");
            return;
        }
        final String before = model.snapshot();
        final HomeItem it = model.addApp(e);
        if (it == null) {
            Util.toast(getContext(), "Home is full");
            return;
        }
        syncHome(false);
        if (folderView == null && drawerP < 0.5f) pager.snapTo(it.page + 1, 0);
        offerUndo("Added " + e.label + " to Home", before, null);
    }

    /** The menu of a shortcut on Home. */
    private List<MenuOverlay.Entry> pinEntries(final AppEntry e, final View anchor) {
        List<MenuOverlay.Entry> es = new ArrayList<MenuOverlay.Entry>();
        es.add(new MenuOverlay.Entry(Glyphs.PENCIL, "Customize…", false, new Runnable() {
            @Override
            public void run() {
                CustomizeSheet.show(getContext(), e);
            }
        }));
        es.add(new MenuOverlay.Entry(Glyphs.INFO, "App Info", false, new Runnable() {
            @Override
            public void run() {
                LauncherApp.I.apps.appInfo(e, anchor);
            }
        }).rest());
        es.add(new MenuOverlay.Entry(Glyphs.CLOSE, "Remove from Home", true, new Runnable() {
            @Override
            public void run() {
                String before = model.snapshot();
                model.removeApp(e);
                syncHome(true);
                offerUndo("Removed " + e.label + " from Home", before, letGo(HomeItem.forApp(e, 0, 0, 0)));
            }
        }));
        return es;
    }

    /** What to do once the Undo of taking these off Home has passed. */
    private static Runnable letGo(HomeItem... gone) {
        final List<HomeItem> l = java.util.Arrays.asList(gone);
        return new Runnable() {
            @Override
            public void run() {
                Pins.letGo(l);
            }
        };
    }

    /** Menu entries shared by Home icons and drawer icons. */
    List<MenuOverlay.Entry> appEntries(final AppEntry e, final View anchor, final boolean fromHome, final boolean fromDrawer) {
        final AppRepo repo = LauncherApp.I.apps;
        if (e.sid != null) return pinEntries(e, anchor);
        List<MenuOverlay.Entry> es = Peek.entries(this, e, new Runnable() {
            @Override
            public void run() {
                // turned on just now: the same menu again, with what is waiting in it
                showMenu(anchor, appEntries(e, anchor, fromHome, fromDrawer));
            }
        });
        es.addAll(shortcutEntries(e));
        if (e.isPrivate) {
            // private space apps live only in the drawer's Private section: info and uninstall,
            // nothing that would pin, rename or remember them outside the space
            es.add(new MenuOverlay.Entry(Glyphs.INFO, "App Info", false, new Runnable() {
                @Override
                public void run() {
                    repo.appInfo(e, anchor);
                }
            }));
            if (!repo.isSystemApp(e)) {
                es.add(new MenuOverlay.Entry(Glyphs.TRASH, "Uninstall from Private Space", true, new Runnable() {
                    @Override
                    public void run() {
                        repo.uninstall(e);
                    }
                }));
            }
            return es;
        }
        if (fromDrawer) {
            es.add(new MenuOverlay.Entry(Glyphs.PLUS, "Add to Home", false, new Runnable() {
                @Override
                public void run() {
                    addToHome(e);
                }
            }));
        }
        es.add(new MenuOverlay.Entry(Glyphs.INFO, "App Info", false, new Runnable() {
            @Override
            public void run() {
                repo.appInfo(e, anchor);
            }
        }).rest());
        es.add(new MenuOverlay.Entry(Glyphs.PENCIL, "Customize…", false, new Runnable() {
            @Override
            public void run() {
                CustomizeSheet.show(getContext(), e);
            }
        }));
        if (WidgetPicker.has(getContext(), e)) {
            es.add(new MenuOverlay.Entry(Glyphs.WIDGETS, "Widgets", false, new Runnable() {
                @Override
                public void run() {
                    act.pushPane(new WidgetPicker(act, null, e.pkg));
                }
            }).rest());
        }
        boolean hidden = repo.isHidden(e);
        es.add(new MenuOverlay.Entry(hidden ? Glyphs.EYE : Glyphs.EYEOFF, hidden ? "Unhide App" : "Hide App", false, new Runnable() {
            @Override
            public void run() {
                boolean h = repo.isHidden(e);
                if (h) {
                    repo.setHidden(e, false);
                    act.toast(e.label + " is no longer hidden", null, null, null);
                    return;
                }
                // hiding only takes the app out of the drawer's list; it stays on Home (3.9)
                repo.setHidden(e, true);
                act.toast("Hid " + e.label + " from the drawer", "Undo", new Runnable() {
                    @Override
                    public void run() {
                        repo.setHidden(e, false);
                    }
                }, null);
            }
        }).rest());
        if (fromHome) {
            es.add(new MenuOverlay.Entry(Glyphs.CLOSE, "Remove from Home", true, new Runnable() {
                @Override
                public void run() {
                    String before = model.snapshot();
                    HomeItem was = model.findApp(e);
                    model.removeApp(e);
                    syncHome(true);
                    offerUndo("Removed " + e.label + " from Home", before, was == null ? null : letGo(was));
                }
            }));
        }
        if (!repo.isSystemApp(e)) {
            es.add(new MenuOverlay.Entry(Glyphs.TRASH, "Uninstall", true, new Runnable() {
                @Override
                public void run() {
                    repo.uninstall(e);
                }
            }).rest());
        }
        return es;
    }

    void onItemLongPress(View v, HomeItem it) {
        if (drag.isBusy() || (menu != null && !menu.isGone())) return;
        if (axis != NONE) return;
        // the icons are still easing in: they must not come back into view under the one being dragged
        if (settle != null) settle.end();
        drag.arm(v, it);
        Util.longPress(v);
        requestDisallow();
        List<MenuOverlay.Entry> es;
        if (it.type == HomeItem.FOLDER) {
            es = new ArrayList<MenuOverlay.Entry>();
            final HomeItem folder = it;
            es.add(new MenuOverlay.Entry(Glyphs.PENCIL, "Rename", false, new Runnable() {
                @Override
                public void run() {
                    Prompts.text(getContext(), "Rename Folder", "Name", folder.title, "Save", new Prompts.TextCallback() {
                        @Override
                        public void onText(String t) {
                            if (t.length() == 0) return;
                            folder.title = t;
                            model.save();
                            refreshFolderIcon(folder);
                        }
                    }).show();
                }
            }));
            final View icon = v;
            if (folder.cover) {
                es.add(0, new MenuOverlay.Entry(Glyphs.OPEN, "Open Folder", false, new Runnable() {
                    @Override
                    public void run() {
                        openFolder(folder, icon);
                    }
                }));
            }
            AppEntry lead = firstOf(folder);
            if (lead != null) {
                final String name = lead.label;
                MenuOverlay.Entry way = new MenuOverlay.Entry(Glyphs.ARROWUP, folder.cover ? "Tap Opens the Folder" : "Tap Opens " + name, false, new Runnable() {
                    @Override
                    public void run() {
                        folder.cover = !folder.cover;
                        model.save();
                        Util.toast(getContext(), folder.cover ? "Tap for " + name + ", swipe up for the folder" : "Tap opens the folder again");
                    }
                });
                es.add(way);
            }
            es.add(new MenuOverlay.Entry(Glyphs.CLOSE, "Remove Folder", true, new Runnable() {
                @Override
                public void run() {
                    String before = model.snapshot();
                    model.dissolve(folder);
                    syncHome(true);
                    offerUndo("Folder removed. Its apps are on Home", before, null);
                }
            }));
        } else if (it.type == HomeItem.APP) {
            AppEntry e = LauncherApp.I.apps.find(it);
            if (e == null) {
                drag.disarm();
                return;
            }
            es = appEntries(e, v, true, false);
            final HomeItem icon = it;
            final AppEntry on = e;
            AppEntry up = it.up == null ? null : LauncherApp.I.apps.find(it.up);
            MenuOverlay.Entry way = new MenuOverlay.Entry(Glyphs.ARROWUP, up == null ? "Swipe Up…" : "Swipe Up: " + up.label, false, new Runnable() {
                @Override
                public void run() {
                    chooseSwipe(icon, on);
                }
            });
            // with what is done to the icon, above what takes it away
            int at = es.size();
            for (int i = es.size() - 1; i >= 0; i--) if (es.get(i).destructive) at = i;
            es.add(at, way);
        } else {
            es = null;
        }
        if (es != null && !editing) {
            final HomeItem first = it;
            es.add(new MenuOverlay.Entry(Glyphs.CHECKALL, "Select Apps", false, new Runnable() {
                @Override
                public void run() {
                    enterEdit(first);
                }
            }).rest());
        }
        if (es == null) {
            es = new ArrayList<MenuOverlay.Entry>();
            final HomeItem fit = it;
            if (it.isStack()) {
                es.add(new MenuOverlay.Entry(Glyphs.STACK, "Edit Stack", false, new Runnable() {
                    @Override
                    public void run() {
                        act.pushPane(new StackEditor(getContext(), HomeSurface.this, fit));
                    }
                }));
            }
            final String noteId = Notes.idOf(it.provider);
            if (noteId != null) {
                es.add(new MenuOverlay.Entry(Glyphs.PENCIL, "Edit Note", false, new Runnable() {
                    @Override
                    public void run() {
                        PrismCards.edit(getContext(), noteId);
                    }
                }));
            }
            if (PrismCards.CLOCK.equals(it.provider) || PrismCards.CUT.equals(it.provider)) {
                es.add(new MenuOverlay.Entry(Glyphs.CLOCK, PrismCards.CUT.equals(it.provider) ? "Use Thin Clock" : "Use Cut Glass Clock", false, new Runnable() {
                    @Override
                    public void run() {
                        swapClock(fit);
                    }
                }));
            }
            if (PrismCards.TIMER.equals(it.provider)) {
                es.add(new MenuOverlay.Entry(Glyphs.TIMER, PrismTimer.state() == PrismTimer.IDLE ? "Set Timer" : "Change Timer", false, new Runnable() {
                    @Override
                    public void run() {
                        TimerCard.set(getContext());
                    }
                }));
            }
            es.add(new MenuOverlay.Entry(Glyphs.SLIDERS, "Resize", false, new Runnable() {
                @Override
                public void run() {
                    startResize(fit);
                }
            }));
            if (it.type == HomeItem.WIDGET) {
                es.add(new MenuOverlay.Entry(Glyphs.STACK, "Make a Smart Stack", false, new Runnable() {
                    @Override
                    public void run() {
                        makeStack(fit);
                    }
                }));
            }
            es.add(new MenuOverlay.Entry(Glyphs.TRASH, it.isStack() ? "Remove Stack" : "Remove Widget", true, new Runnable() {
                @Override
                public void run() {
                    removeItem(fit);
                }
            }));
        }
        showMenu(v, es);
    }

    // ------------------------------------------------------------------ dock

    /** Rebuilds the dock panel for the dock style, strength and icon look. */
    void applyDock() {
        dockBox.setBackground(DockGlass.make(getContext()));
        for (Map.Entry<HomeItem, View> en : views.entrySet()) {
            if (en.getValue() instanceof AppIconView) ((AppIconView) en.getValue()).setForm(formFor(en.getKey()));
        }
        invalidate();
    }

    // ------------------------------------------------------------------ edit mode

    /** Edit mode: icons wobble, taps select them, and a bar moves the selection together. */
    boolean editing;
    private final Set<HomeItem> picked = Collections.newSetFromMap(new IdentityHashMap<HomeItem, Boolean>());
    private android.animation.ValueAnimator wobble;
    private LinearLayout editBar;
    private TextView editCount;
    private View editMove, editFolder, editRemove;

    void enterEdit(HomeItem first) {
        if (editing) return;
        dismissMenu();
        if (folderView != null) closeFolder();
        editing = true;
        picked.clear();
        if (first != null && !first.isBlock()) picked.add(first);
        Util.longPress(this);
        if (editBar == null) buildEditBar();
        relayoutPages();
        editBar.setAlpha(0f);
        editBar.setTranslationY(Util.dpf(getContext(), 16f));
        editBar.animate().alpha(1f).translationY(0f).setDuration(220).start();
        pill.animate().alpha(0f).setDuration(160).start();
        dots.animate().alpha(0f).setDuration(160).start();
        markIcons();
        updateEditBar();
        startWobble();
    }

    void exitEdit() {
        if (!editing) return;
        editing = false;
        picked.clear();
        if (wobble != null) {
            wobble.cancel();
            wobble = null;
        }
        for (View v : views.values()) {
            if (v instanceof AppIconView) {
                v.setRotation(0f);
                ((AppIconView) v).setEditing(false, false);
            }
        }
        if (editBar != null && editBar.getParent() != null) {
            final View bar = editBar;
            bar.animate().alpha(0f).setDuration(160).withEndAction(new Runnable() {
                @Override
                public void run() {
                    if (!editing && bar.getParent() instanceof ViewGroup) ((ViewGroup) bar.getParent()).removeView(bar);
                }
            }).start();
        }
        float a = Util.clamp(pager.position(), 0f, 1f);
        pill.animate().alpha(a).setDuration(200).start();
        dots.animate().alpha(a).setDuration(200).start();
        relayoutPages();
    }

    private static final int EDIT_BAR_DP = 62, EDIT_GAP = 8;

    /** Lays out the chrome again, the pages easing to their new room (edit mode needs more). */
    private void relayoutPages() {
        for (CellLayout l : pageLayouts) l.animateNextLayout();
        layoutChrome();
    }

    /** The edit bar: above the dock, so dock icons can be picked too, where the pill and dots sit. */
    private void placeEditBar() {
        if (editBar == null) return;
        Context c = getContext();
        FrameLayout.LayoutParams dl = (FrameLayout.LayoutParams) dockBox.getLayoutParams();
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1, Util.dp(c, EDIT_BAR_DP), Gravity.BOTTOM);
        bl.leftMargin = dl.leftMargin;
        bl.rightMargin = dl.rightMargin;
        bl.bottomMargin = dl.bottomMargin + dl.height + Util.dp(c, EDIT_GAP);
        if (editBar.getParent() == null) homeLayer.addView(editBar, bl);
        else editBar.setLayoutParams(bl);
    }

    private void togglePick(HomeItem it) {
        if (it.isBlock()) return;
        if (!picked.remove(it)) picked.add(it);
        Util.tick(this);
        markIcons();
        updateEditBar();
    }

    private void markIcons() {
        for (Map.Entry<HomeItem, View> en : views.entrySet()) {
            if (en.getValue() instanceof AppIconView) {
                ((AppIconView) en.getValue()).setEditing(editing, picked.contains(en.getKey()));
            }
        }
    }

    /** A gentle glassy wobble; each icon on its own phase so the grid shimmers rather than marches. */
    private void startWobble() {
        if (wobble != null) wobble.cancel();
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return;
        wobble = android.animation.ValueAnimator.ofFloat(0f, 1f);
        wobble.setDuration(10000);
        wobble.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        wobble.setInterpolator(new android.view.animation.LinearInterpolator());
        wobble.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(android.animation.ValueAnimator a) {
                double t = a.getCurrentPlayTime() / 1000.0;
                for (View v : views.values()) {
                    if (!(v instanceof AppIconView) || !v.isShown()) continue;
                    double ph = (System.identityHashCode(v) % 997) / 997.0 * Math.PI * 2;
                    v.setRotation((float) (Math.sin(t * Math.PI * 2 * 2.3 + ph) * 1.5));
                }
            }
        });
        wobble.start();
    }

    private void buildEditBar() {
        Context c = getContext();
        Pal pal = HomeActivity.I.pal;
        editBar = new LinearLayout(c);
        editBar.setOrientation(LinearLayout.HORIZONTAL);
        editBar.setGravity(Gravity.CENTER_VERTICAL);
        editBar.setPadding(Util.dp(c, 20), 0, Util.dp(c, 10), 0);
        editBar.setBackground(Glass.card(c));
        editBar.setClickable(true); // taps on the bar don't fall through to Home
        editCount = Ui.text(c, "", 14f, 0xFFFFFFFF, Ui.semibold());
        // the bar keeps its height, so its text stops growing where it would no longer fit
        editCount.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.spPx(c, 14f, 17f));
        editCount.setMaxLines(2);
        editBar.addView(editCount, new LinearLayout.LayoutParams(0, -2, 1f));
        editMove = editButton(c, pal, Glyphs.PAGE, "Move", new Runnable() {
            @Override
            public void run() {
                chooseMoveTarget();
            }
        });
        editFolder = editButton(c, pal, Glyphs.STACK, "Folder", new Runnable() {
            @Override
            public void run() {
                groupPicked();
            }
        });
        editRemove = editButton(c, pal, Glyphs.CLOSE, "Remove", new Runnable() {
            @Override
            public void run() {
                removePicked();
            }
        });
        View done = editButton(c, pal, Glyphs.CHECK, "Done", new Runnable() {
            @Override
            public void run() {
                exitEdit();
            }
        });
        editBar.addView(editMove);
        editBar.addView(editFolder);
        editBar.addView(editRemove);
        editBar.addView(done);
    }

    private View editButton(Context c, Pal pal, int glyph, String label, final Runnable run) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(Util.dp(c, 9), Util.dp(c, 8), Util.dp(c, 9), Util.dp(c, 8));
        Ui.IconButton ib = new Ui.IconButton(c, glyph, pal.homeAccent, 20f);
        ib.setClickable(false);
        col.addView(ib, new LinearLayout.LayoutParams(Util.dp(c, 24), Util.dp(c, 24)));
        TextView t = Ui.text(c, label, 11f, 0xE6FFFFFF, Ui.medium());
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.spPx(c, 11f, 14f));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.topMargin = Util.dp(c, 3);
        col.addView(t, tl);
        Ui.pressable(col);
        col.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.tick(v);
                run.run();
            }
        });
        return col;
    }

    private void updateEditBar() {
        if (editBar == null) return;
        int n = picked.size();
        editCount.setText(n == 0 ? "Tap icons to select" : n + " selected");
        setUsable(editMove, n > 0);
        setUsable(editFolder, n > 1);
        setUsable(editRemove, n > 0);
    }

    private static void setUsable(View v, boolean on) {
        v.setEnabled(on);
        v.setAlpha(on ? 1f : 0.35f);
    }

    /** The selection in Home order (pages, then rows, then columns; the dock last). */
    private List<HomeItem> pickedInOrder() {
        List<HomeItem> out = new ArrayList<HomeItem>();
        for (HomeItem it : model.items) if (picked.contains(it)) out.add(it);
        Collections.sort(out, HomeModel.ORDER);
        return out;
    }

    private void chooseMoveTarget() {
        final List<HomeItem> sel = pickedInOrder();
        if (sel.isEmpty()) return;
        Sheet sh = new Sheet(getContext(), "Move " + (sel.size() == 1 ? "1 item" : sel.size() + " items"));
        int pages = model.pageCount();
        for (int i = 0; i < pages; i++) {
            final int page = i;
            int free = model.freeCells(page, sel);
            String sub = free >= sel.size() ? null : (free == 0 ? "Full: they’ll go to the next page with room" : "Room for " + free + "; the rest go to the next page with room");
            sh.row(Glyphs.PAGE, "Page " + (i + 1), sub, false, new Runnable() {
                @Override
                public void run() {
                    moveSelection(sel, page);
                }
            });
        }
        sh.row(Glyphs.PLUS, "New page", null, false, new Runnable() {
            @Override
            public void run() {
                moveSelection(sel, model.pageCount());
            }
        });
        if (model.freeCells(HomeItem.DOCK, sel) >= sel.size()) {
            sh.row(Glyphs.GRID, "Dock", null, false, new Runnable() {
                @Override
                public void run() {
                    moveSelection(sel, HomeItem.DOCK);
                }
            });
        }
        sh.show();
    }

    private void moveSelection(List<HomeItem> sel, int page) {
        String before = model.snapshot();
        model.moveGroup(sel, page);
        exitEdit();
        syncHome(true);
        HomeItem first = sel.get(0);
        if (!first.isDock()) pager.snapTo(first.page + 1, 0f);
        offerUndo("Moved " + (sel.size() == 1 ? "1 item" : sel.size() + " items"), before, null);
    }

    private void groupPicked() {
        List<HomeItem> sel = pickedInOrder();
        if (sel.size() < 2) return;
        final String before = model.snapshot();
        final HomeItem folder = model.groupIntoFolder(sel);
        exitEdit();
        syncHome(true);
        Prompts.text(getContext(), "Name Folder", "Name", folder.title, "Save", new Prompts.TextCallback() {
            @Override
            public void onText(String t) {
                if (t.length() == 0 || !model.items.contains(folder)) return;
                folder.title = t;
                model.save();
                refreshFolderIcon(folder);
            }
        }).then(new Runnable() {
            @Override
            public void run() {
                // after naming it, so the message isn't under the keyboard and the name counts too
                if (model.items.contains(folder)) offerUndo("Made a folder of " + folder.kids.size() + " apps", before, null);
            }
        }).show();
    }

    private void removePicked() {
        List<HomeItem> sel = pickedInOrder();
        if (sel.isEmpty()) return;
        String before = model.snapshot();
        for (HomeItem it : sel) model.items.remove(it);
        model.normalizeFolders();
        model.compact();
        model.save();
        exitEdit();
        syncHome(true);
        offerUndo("Removed " + (sel.size() == 1 ? "1 item" : sel.size() + " items") + " from Home", before, letGo(sel.toArray(new HomeItem[0])));
    }

    // ------------------------------------------------------------------ folders

    int insetLeftPx() {
        return insetLeft;
    }

    int insetRightPx() {
        return insetRight;
    }

    void refreshFolderIcon(HomeItem f) {
        View v = views.get(f);
        if (v instanceof AppIconView) ((AppIconView) v).bindFolder(f, !f.isDock() && LauncherApp.I.prefs.labels());
    }

    void openFolder(HomeItem f, View anchor) {
        if (folderView != null || drag.isBusy()) return;
        dismissMenu();
        int[] al = new int[2], dl = new int[2];
        anchor.getLocationOnScreen(al);
        dragLayer.getLocationOnScreen(dl);
        float px = al[0] - dl[0] + anchor.getWidth() / 2f;
        float py = al[1] - dl[1] + anchor.getHeight() / 2f;
        folderView = new FolderView(getContext(), this, f, px, py);
        dragLayer.addView(folderView, new FrameLayout.LayoutParams(-1, -1));
        folderView.open();
        Haptics.open(this);
    }

    void closeFolder() {
        if (folderView == null) return;
        final FolderView fv = folderView;
        folderView = null;
        fv.close(new Runnable() {
            @Override
            public void run() {
                dragLayer.removeView(fv);
            }
        });
    }

    private void closeFolderNow() {
        if (folderView == null) return;
        dragLayer.removeView(folderView);
        folderView = null;
    }

    void startResize(HomeItem it) {
        closeResize();
        View v = views.get(it);
        if (v == null || !(v.getParent() instanceof CellLayout)) return;
        AppWidgetProviderInfo info = null;
        if (it.type == HomeItem.WIDGET) {
            try {
                info = act.widgetManager.getAppWidgetInfo(it.widgetId);
            } catch (Exception ignored) {
            }
        }
        ResizeOverlay ro = new ResizeOverlay(getContext(), this, (CellLayout) v.getParent(), it, info);
        if (!ro.canResize()) {
            Util.toast(getContext(), "This widget can’t be resized");
            return;
        }
        resizer = ro;
        ro.setAlpha(0f);
        dragLayer.addView(ro, new FrameLayout.LayoutParams(-1, -1));
        ro.animate().alpha(1f).setDuration(160).start();
    }

    void closeResize() {
        if (resizer == null) return;
        final ResizeOverlay ro = resizer;
        resizer = null;
        ro.commit();
        ro.animate().alpha(0f).setDuration(140).withEndAction(new Runnable() {
            @Override
            public void run() {
                dragLayer.removeView(ro);
            }
        }).start();
    }

    void showMenu(final View anchor, List<MenuOverlay.Entry> all) {
        dismissMenu();
        // the less used ones wait under More, unless there is only one
        final List<MenuOverlay.Entry> rest = new ArrayList<MenuOverlay.Entry>();
        for (MenuOverlay.Entry e : all) if (e.rest) rest.add(e);
        List<MenuOverlay.Entry> es = all;
        if (rest.size() > 1 && rest.size() < all.size()) {
            es = new ArrayList<MenuOverlay.Entry>(all);
            es.removeAll(rest);
            es.add(new MenuOverlay.Entry(Glyphs.MOREH, "More", false, new Runnable() {
                @Override
                public void run() {
                    if (anchor.isAttachedToWindow()) showMenu(anchor, rest);
                }
            }));
        }
        int[] al = new int[2], dl = new int[2];
        anchor.getLocationOnScreen(al);
        dragLayer.getLocationOnScreen(dl);
        Rect r;
        if (anchor instanceof AppIconView) {
            AppIconView av = (AppIconView) anchor;
            int sz = LauncherApp.I.icons.sizePx;
            float cy = AppIconView.iconCenterY(getContext(), anchor.getHeight(), av.labelShown());
            int cx = al[0] - dl[0] + anchor.getWidth() / 2;
            int top = (int) (al[1] - dl[1] + cy - sz / 2f);
            r = new Rect(cx - sz / 2, top, cx + sz / 2, top + sz);
            liftView = av;
            av.setLift(1f);
        } else {
            r = new Rect(al[0] - dl[0], al[1] - dl[1], al[0] - dl[0] + anchor.getWidth(), al[1] - dl[1] + anchor.getHeight());
        }
        menu = new MenuOverlay(getContext(), r, es, new MenuOverlay.Dismiss() {
            @Override
            public void onDismiss() {
                if (liftView != null) {
                    liftView.setLift(0f);
                    liftView = null;
                }
                if (!drag.active) drag.disarm();
            }
        });
        dragLayer.addView(menu, new FrameLayout.LayoutParams(-1, -1));
        // lift the pressed item above a dimmed Home
        if (anchor instanceof AppIconView && ((AppIconView) anchor).iconBitmap() != null) {
            float grow = r.width() * 0.03f;
            menu.focus(((AppIconView) anchor).iconBitmap(),
                    new android.graphics.RectF(r.left - grow, r.top - grow, r.right + grow, r.bottom + grow));
        } else if (anchor.getWidth() > 0 && anchor.getHeight() > 0) {
            try {
                android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(anchor.getWidth(), anchor.getHeight(),
                        android.graphics.Bitmap.Config.ARGB_8888);
                anchor.draw(new android.graphics.Canvas(b));
                menu.focus(b, new android.graphics.RectF(r), cornerOf(anchor));
            } catch (Throwable ignored) {
                // some widgets can't be drawn off-screen; the menu still works without the lift
            }
        }
    }

    /** The corner a lifted widget is drawn with: a system widget's own, or a Prism card's. */
    private float cornerOf(View v) {
        Object it = v.getTag();
        boolean system = it instanceof HomeItem && ((HomeItem) it).type == HomeItem.WIDGET;
        return Util.dpf(getContext(), system ? 22f : Aurora.R_CARD);
    }

    void dismissMenu() {
        if (menu != null) {
            menu.hide(true);
            menu = null;
        }
    }

    private void showHomeMenu() {
        if (editing) return;
        Util.longPress(this);
        Sheet s = new Sheet(getContext(), null);
        final int[] glyphs = {Glyphs.CHECKALL, Glyphs.WIDGETS, Glyphs.WALLPAPER, Glyphs.SLIDERS};
        final String[] names = {"Edit", "Widgets", "Wallpaper", "Settings"};
        final Runnable[] does = {new Runnable() {
            @Override
            public void run() {
                enterEdit(null);
            }
        }, new Runnable() {
            @Override
            public void run() {
                act.openWidgetPicker();
            }
        }, new Runnable() {
            @Override
            public void run() {
                WallpaperSheet.show(act);
            }
        }, new Runnable() {
            @Override
            public void run() {
                act.openSettings();
            }
        }};
        s.add(fourButtons(s, glyphs, names, does));
        s.show();
    }

    /** What a hold on Home offers, side by side so that Home stays in view. */
    private View fourButtons(final Sheet s, int[] glyphs, String[] names, final Runnable[] does) {
        Context c = getContext();
        LinearLayout row = new LinearLayout(c);
        row.setPadding(Util.dp(c, 12), Util.dp(c, 6), Util.dp(c, 12), Util.dp(c, 10));
        // the names keep to one line at any text size, all four alike
        float px = Ui.spPx(c, 14f, 99f), room = (c.getResources().getDisplayMetrics().widthPixels - Util.dp(c, 24)) / (float) names.length - Util.dp(c, 10);
        android.graphics.Paint m = new android.graphics.Paint();
        m.setTypeface(Fonts.jost(400));
        m.setTextSize(px);
        for (String n : names) if (m.measureText(n) > room) m.setTextSize(m.getTextSize() * room / m.measureText(n));
        for (int i = 0; i < names.length; i++) {
            final Runnable go = does[i];
            LinearLayout b = new LinearLayout(c);
            b.setOrientation(LinearLayout.VERTICAL);
            b.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            b.setPadding(0, Util.dp(c, 10), 0, Util.dp(c, 10));
            b.addView(new Rows.Tile(c, glyphs[i], 0, act.panePal.text), new LinearLayout.LayoutParams(Util.dp(c, 28), Util.dp(c, 28)));
            TextView t = Ui.text(c, names[i], 14f, act.panePal.text, Fonts.jost(400));
            t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, m.getTextSize());
            t.setSingleLine();
            t.setGravity(android.view.Gravity.CENTER);
            t.setPadding(0, Util.dp(c, 8), 0, 0);
            b.addView(t, new LinearLayout.LayoutParams(-1, -2));
            b.setContentDescription(i == 0 ? "Edit Home" : i == 3 ? "Launcher Settings" : names[i]); // said whole to screen readers
            b.setClickable(true);
            Rows.dim(b);
            b.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (s.isClosing()) return;
                    Util.tick(v);
                    s.dismiss();
                    go.run();
                }
            });
            row.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        return row;
    }

    // ------------------------------------------------------------------ overlays

    /** Builds the drawer and search if they aren't there yet. Anything that opens them, and every touch, asks first. */
    void ready() {
        if (drawer != null) return;
        drawer = new DrawerView(act, this);
        search = new SearchView(act, this);
        int at = indexOfChild(homeLayer) + 1; // over Home, under whatever is being dragged
        addView(drawer, at, new FrameLayout.LayoutParams(-1, -1));
        addView(search, at + 1, new FrameLayout.LayoutParams(-1, -1));
        drawer.setVisibility(INVISIBLE);
        search.setVisibility(INVISIBLE);
        if (chromeLaidOut) {
            drawer.onInsets(insetTop, insetBottom, insetLeft, insetRight, insetIme);
            search.onInsets(insetTop, insetBottom, insetLeft, insetRight, insetIme);
        }
        drawer.reload();
    }

    private void reloadDrawer() {
        if (drawer != null) drawer.reload();
    }

    public boolean overlayOpen() {
        return drawerP > 0.02f || searchP > 0.02f;
    }

    private void setDrawerP(float p) {
        ready();
        drawerP = Util.clamp(p, 0f, 1f);
        drawer.setProgress(drawerP);
        applyOverlays();
    }

    private void setSearchP(float p) {
        ready();
        searchP = Util.clamp(p, 0f, 1f);
        search.setProgress(searchP);
        applyOverlays();
    }

    private void applyOverlays() {
        float m = Math.max(drawerP, searchP);
        float s = 1f - 0.06f * m;
        homeLayer.setScaleX(s);
        homeLayer.setScaleY(s);
        float a = 1f - Util.clamp(m * 1.6f, 0f, 1f);
        homeLayer.setAlpha(a);
        homeLayer.setVisibility(a <= 0.01f ? INVISIBLE : VISIBLE);
        // while Home fades and shrinks under the drawer or search, draw it once into a layer and
        // fade that, instead of redrawing every icon and widget off screen on each frame
        Util.layerWhile(homeLayer, a > 0.01f && (a < 1f || s < 1f));
        updateBlur();
    }

    public void syncBlur() {
        updateBlur();
    }

    /**
     * True while the feed fills the whole screen: settled on it, with no drawer or search over Home.
     * Its night sky is opaque, so the wallpaper (and any blur of it) can't be seen.
     */
    boolean feedCoversAll() {
        return pager.position() == 0f && drawerP == 0f && searchP == 0f && feedPage.getVisibility() == VISIBLE
                && feedPage.getAlpha() >= 1f && feedPage.getBackground() != null
                && feedPage.getBackground().getOpacity() == android.graphics.PixelFormat.OPAQUE;
    }

    /** True while something covers the wallpaper (drawer, search or the feed), for status bar contrast. */
    /** The tilt sensor is needed on Home itself, and in the app drawer while shimmer is on. */
    boolean wantsTilt() {
        if (!coversWallpaper()) return true;
        return LauncherApp.I.prefs.shimmer() > 0 && drawerP > 0.5f && searchP <= 0.5f && pager.position() >= 0.5f;
    }

    boolean coversWallpaper() {
        return drawerP > 0.5f || searchP > 0.5f || pager.position() < 0.5f;
    }

    private boolean lastCovered;

    private void updateBlur() {
        float feedReveal = 1f - Util.clamp(pager.position(), 0f, 1f);
        // over one of Prism's wallpapers the drawer brings its own blurred picture, so nothing is blurred live
        act.setBlur(Math.max(Math.max(Scenes.active() ? 0f : drawerP, searchP), feedReveal));
        boolean cov = coversWallpaper();
        if (cov != lastCovered) {
            lastCovered = cov;
            act.updateSystemBars();
        }
    }

    public void openDrawer() {
        ready();
        exitEdit();
        if (searchP > 0.02f) closeSearch();
        dismissMenu();
        drawer.showStandard(); // even when it is caught before it finished closing
        if (drawerP < 0.02f) drawer.onOpening();
        drawerSpring.start(drawerP, 1f, 0f);
    }

    public void closeDrawer() {
        drawerSpring.start(drawerP, 0f, 0f);
    }

    public void openSearch() {
        ready();
        exitEdit();
        if (drawerP > 0.02f) closeDrawer();
        dismissMenu();
        if (searchP < 0.02f) search.onOpening();
        searchSpring.start(searchP, 1f, 0f);
    }

    /** Opens search with text already typed (from the drawer's "search everywhere"). */
    public void openSearchWith(final String q) {
        openSearch();
        search.prefill(q);
    }

    public void closeSearch() {
        ready();
        search.hideKeyboard();
        searchSpring.start(searchP, 0f, 0f);
    }

    void requestDisallow() {
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
    }

    void clearHovers() {
        clearHoversExcept(null);
    }

    void clearHoversExcept(CellLayout keep) {
        for (CellLayout l : pageLayouts) if (l != keep) l.clearHover();
        if (dockLayout != keep) dockLayout.clearHover();
    }

    void stepPage(int dir) {
        int next = pager.page() + dir;
        if (next < 1) return;
        if (next - 1 >= pageLayouts.size()) {
            if (pageLayouts.size() >= 6) return;
            int others = 0;
            for (HomeItem i : model.items) if (i.page == pageLayouts.size() - 1 && i != drag.item) others++;
            if (others == 0) return;
            tempPage = true;
            syncHome(false);
        }
        pager.snapTo(next, 0f);
    }

    public void goHome() {
        dismissMenu();
        if (drag.active) drag.end(0, 0, true);
        if (editing) exitEdit(); // the Home button leaves edit mode too
        if (folderView != null) closeFolder();
        if (resizer != null) closeResize();
        if (drawerP > 0.02f) closeDrawer();
        if (searchP > 0.02f) closeSearch();
        if (pager.position() != 1f) pager.snapTo(1, 0f);
    }

    public boolean onBack() {
        if (editing && (menu == null || menu.isGone()) && !drag.active) {
            exitEdit();
            return true;
        }
        if (folderView != null) {
            // a menu over the folder closes first
            if (menu != null && !menu.isGone()) {
                dismissMenu();
                return true;
            }
            closeFolder();
            return true;
        }
        if (resizer != null) {
            closeResize();
            return true;
        }
        if (menu != null && !menu.isGone()) {
            dismissMenu();
            return true;
        }
        if (drag.active) {
            drag.end(0, 0, true);
            return true;
        }
        if (drawerP > 0.02f) {
            if (!drawer.onBack()) closeDrawer();
            return true;
        }
        if (searchP > 0.02f) {
            if (!search.onBack()) closeSearch();
            return true;
        }
        if (Math.abs(pager.position() - 1f) > 0.01f) {
            pager.snapTo(1, 0f);
            return true;
        }
        return false;
    }

    /** The launcher went to the background (an app opened): finish transient states. */
    void onLeave() {
        dismissMenu();
        exitEdit();
        if (searchP > 0.02f) {
            search.onInterrupted();
            searchSpring.cancel();
            setSearchP(0f);
            search.onClosed();
        }
        if (drawer != null) drawer.onLeave();
    }

    /** What a back gesture from Home would close, following the finger; null if nothing to preview. */
    HomeActivity.BackPreview backPreview() {
        if (menu != null && !menu.isGone()) return null;
        if (editing) return null; // back simply leaves edit mode first
        if (resizer != null || drag.isBusy()) return null;
        if (folderView != null) {
            final FolderView fv = folderView;
            return new HomeActivity.BackPreview() {
                @Override
                public void progress(float p) {
                    fv.backProgress(ease(p));
                }

                @Override
                public void cancel() {
                    fv.backProgress(-1f);
                }

                @Override
                public void commit() {
                    if (folderView == fv) closeFolder();
                }
            };
        }
        if (drawerP > 0.02f) {
            if (drawer.hasQuery() || drawerSpring.isRunning()) return null;
            drawerSpring.cancel();
            final float start = drawerP;
            return new HomeActivity.BackPreview() {
                @Override
                public void progress(float p) {
                    setDrawerP(start - 0.28f * ease(p));
                }

                @Override
                public void cancel() {
                    drawerSpring.start(drawerP, 1f, 0f);
                }

                @Override
                public void commit() {
                    closeDrawer();
                }
            };
        }
        if (searchP > 0.02f) {
            if (search.hasQuery() || searchSpring.isRunning()) return null;
            searchSpring.cancel();
            final float start = searchP;
            return new HomeActivity.BackPreview() {
                @Override
                public void progress(float p) {
                    setSearchP(start - 0.28f * ease(p));
                }

                @Override
                public void cancel() {
                    searchResettle = true;
                    searchSpring.start(searchP, 1f, 0f);
                }

                @Override
                public void commit() {
                    closeSearch();
                }
            };
        }
        final float pos = pager.position();
        if (Math.abs(pos - 1f) > 0.01f && !pager.isAnimating()) {
            final int from = Math.round(pos);
            return new HomeActivity.BackPreview() {
                @Override
                public void progress(float p) {
                    pager.setPosition(pos + (1f - pos) * 0.22f * ease(p));
                }

                @Override
                public void cancel() {
                    pager.snapTo(from, 0f);
                }

                @Override
                public void commit() {
                    pager.snapTo(1, 0f);
                }
            };
        }
        return null;
    }

    private static float ease(float p) {
        float t = Util.clamp(p, 0f, 1f);
        return 1f - (1f - t) * (1f - t);
    }

    // ------------------------------------------------------------------ pager callbacks

    @Override
    public void onPosition(float pos) {
        updateDots(pos);
        updateWallpaperOffset(false);
        Glass.moved(false);
        float a = Util.clamp(pos, 0f, 1f);
        dockBox.setAlpha(a);
        pill.setAlpha(a);
        pill.setTranslationY((1f - a) * Util.dpf(getContext(), 28f));
        pill.setEnabled(a > 0.5f);
        dockBox.setVisibility(a <= 0.01f ? INVISIBLE : VISIBLE);
        dots.setAlpha(a);
        dots.setVisibility(a <= 0.01f ? INVISIBLE : VISIBLE);
        dockBox.setTranslationY((1f - a) * Util.dpf(getContext(), 36f));
        if (editing) {
            // the edit bar sits where the pill and dots are; heading to the feed ends editing
            if (pos < 0.6f) exitEdit();
            else {
                pill.setAlpha(0f);
                dots.setAlpha(0f);
            }
        }
        updateBlur();
    }

    @Override
    public void onSettled(int page) {
        feedPage.onSettled(page == 0);
        if (lastSettled >= 0 && page != lastSettled && pager.settledByUser()) Haptics.pageSnap(this);
        lastSettled = page;
        // drop a temporary page that was never used
        if (tempPage && !drag.active) {
            tempPage = false;
            syncHome(false);
        }
    }

    private void updateDots(float pos) {
        dots.set(pager.count(), pos);
    }

    private int lastSettled = -1;

    // ------------------------------------------------------------------ wallpaper parallax

    private float wallX = -1f;

    /**
     * The wallpaper's offset follows the Home pages (the feed doesn't move it), so a wallpaper that
     * supports scrolling drifts as you swipe. With parallax off, or a single page, it stays centred.
     */
    void updateWallpaperOffset(boolean force) {
        android.os.IBinder token = getWindowToken();
        if (token == null) return;
        int home = Math.max(1, pager.count() - 1);
        float x = 0.5f;
        if (LauncherApp.I.prefs.parallax() && home > 1) x = Util.clamp((pager.position() - 1f) / (home - 1), 0f, 1f);
        if (!force && Math.abs(x - wallX) < 0.0015f) return;
        // Prism's own wallpapers don't drift, so the system isn't asked to move them on every frame of a swipe
        if (!force && Scenes.active()) return;
        wallX = x;
        try {
            android.app.WallpaperManager wm = android.app.WallpaperManager.getInstance(getContext());
            wm.setWallpaperOffsetSteps(home > 1 ? 1f / (home - 1) : 1f, 1f);
            wm.setWallpaperOffsets(token, x, 0.5f);
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        post(new Runnable() {
            @Override
            public void run() {
                updateWallpaperOffset(true);
            }
        });
    }

    // ------------------------------------------------------------------ settle-in

    private ChargeGlow chargeGlow;

    /** The phone started charging: a pulse of light rises through the dock (only on Home itself). */
    void playChargeGlow() {
        if (!LauncherApp.I.prefs.getBool("charge_glow", true)) return;
        if (overlayOpen() || folderView != null || pager.position() < 0.9f) return;
        chargeGlow.play();
        Haptics.open(this);
    }

    private android.animation.ValueAnimator settle;

    /**
     * After unlocking or coming back from an app: the current page's icons, the clock and the dock
     * ease in from slightly smaller and dimmer, in a quick wave out from the middle of the screen.
     * One animator drives every view; each starts a little later the farther it is from the middle.
     */
    void playSettle() {
        if (!LauncherApp.I.prefs.settleAnim()) return;
        if (overlayOpen() || folderView != null || drag.isBusy() || resizer != null || getWidth() == 0) return;
        // the page Home is on or heading to (pressing Home from another page slides back to the first)
        int page = pager.targetPage();
        if (page < 1 || pageLayouts.isEmpty()) return;
        if (settle != null) settle.end();
        final List<View> vs = new ArrayList<View>();
        CellLayout l = pageLayouts.get(Util.clampi(page - 1, 0, pageLayouts.size() - 1));
        if (l != null) vs.addAll(l.itemViews());
        if (header != null && header.getParent() != null && header.isShown()) vs.add(header);
        vs.addAll(dockLayout.itemViews());
        final List<Float> delays = new ArrayList<Float>();
        int[] loc = new int[2], me = new int[2];
        getLocationInWindow(me);
        float cx = getWidth() / 2f, cy = getHeight() * 0.45f;
        float maxD = (float) Math.hypot(getWidth() / 2f, getHeight() / 2f);
        for (int i = vs.size() - 1; i >= 0; i--) {
            View v = vs.get(i);
            // skip anything hidden or mid-way through its own fade (a dragged icon's placeholder)
            if (v.getVisibility() != VISIBLE || v.getAlpha() < 0.99f) {
                vs.remove(i);
            }
        }
        if (vs.isEmpty()) return;
        for (View v : vs) {
            v.getLocationInWindow(loc);
            float vx = loc[0] - me[0] + v.getWidth() / 2f, vy = loc[1] - me[1] + v.getHeight() / 2f;
            delays.add((float) Math.hypot(vx - cx, vy - cy) / maxD * 120f);
        }
        final float dur = 380f;
        final android.view.animation.DecelerateInterpolator ease = new android.view.animation.DecelerateInterpolator(2.2f);
        settle = android.animation.ValueAnimator.ofFloat(0f, dur + 120f);
        settle.setDuration(Math.round(dur + 120f));
        settle.setInterpolator(new android.view.animation.LinearInterpolator());
        settle.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(android.animation.ValueAnimator a) {
                float t = (Float) a.getAnimatedValue();
                for (int i = 0; i < vs.size(); i++) {
                    float k = ease.getInterpolation(Util.clamp((t - delays.get(i)) / dur, 0f, 1f));
                    View v = vs.get(i);
                    float sc = 0.9f + 0.1f * k;
                    v.setScaleX(sc);
                    v.setScaleY(sc);
                    v.setAlpha(0.25f + 0.75f * k);
                }
            }
        });
        settle.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator a) {
                for (View v : vs) {
                    v.setScaleX(1f);
                    v.setScaleY(1f);
                    v.setAlpha(1f);
                }
            }
        });
        // start from the first frame's look right away, so nothing flashes at full size first
        for (View v : vs) {
            v.setScaleX(0.9f);
            v.setScaleY(0.9f);
            v.setAlpha(0.25f);
        }
        settle.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        LauncherApp.I.apps.removeListener(this);
        drag.stopEdgeFlip();
    }

    // ------------------------------------------------------------------ insets

    @Override
    public void onInsets(int top, int bottom, int left, int right, int ime) {
        // the keyboard alone (search opening) doesn't move Home's chrome
        boolean bars = top != insetTop || bottom != insetBottom || left != insetLeft || right != insetRight || !chromeLaidOut;
        insetTop = top;
        insetBottom = bottom;
        insetLeft = left;
        insetRight = right;
        if (bars) {
            chromeLaidOut = true;
            layoutChrome();
        }
        insetIme = ime;
        if (drawer != null) {
            drawer.onInsets(top, bottom, left, right, ime);
            search.onInsets(top, bottom, left, right, ime);
        }
        feedPage.onInsets(top, bottom, left, right, ime);
    }

    // ------------------------------------------------------------------ gestures

    private HomeItem upItem;

    /** The icon under a touch that has a swipe of its own, or null. */
    private HomeItem swiped(float rx, float ry) {
        int[] loc = new int[2];
        for (HomeItem it : model.items) {
            if (it.type == HomeItem.APP ? it.up == null || LauncherApp.I.apps.find(it.up) == null : !it.cover) continue;
            if (!it.isDock() && it.page != currentModelPage()) continue;
            View v = views.get(it);
            if (v == null || !v.isShown()) continue;
            v.getLocationOnScreen(loc);
            if (rx >= loc[0] && rx < loc[0] + v.getWidth() && ry >= loc[1] && ry < loc[1] + v.getHeight()) return it;
        }
        return null;
    }

    private void swipeUp(HomeItem it) {
        View v = views.get(it);
        if (v == null) return;
        Util.tick(v);
        if (it.isFolder()) openFolder(it, v);
        else {
            AppEntry e = LauncherApp.I.apps.find(it.up);
            if (e != null) LauncherApp.I.apps.launch(e, v);
        }
    }

    /** The first app in a folder that is still there. */
    private static AppEntry firstOf(HomeItem folder) {
        for (HomeItem k : folder.kids) {
            AppEntry e = LauncherApp.I.apps.find(k);
            if (e != null) return e;
        }
        return null;
    }

    /** What swiping up on an app's icon does: chosen from the app's own actions or any other app. */
    private void chooseSwipe(final HomeItem it, final AppEntry app) {
        final Context c = getContext();
        Sheet s = new Sheet(c, "Swipe up on " + app.label);
        AppEntry now = it.up == null ? null : LauncherApp.I.apps.find(it.up);
        s.row(now == null ? Glyphs.CHECK : 0, "Open the app drawer", "As anywhere else on Home", false, new Runnable() {
            @Override
            public void run() {
                setSwipe(it, null);
            }
        });
        boolean listed = false;
        for (final ShortcutInfo si : app.sid == null ? shortcutsOf(app) : new ArrayList<ShortcutInfo>()) {
            final AppEntry e = Pins.of(app, si);
            boolean is = now != null && it.up.sameApp(e);
            listed |= is;
            s.row(is ? Glyphs.CHECK : 0, e.label, null, false, new Runnable() {
                @Override
                public void run() {
                    if (Pins.pin(e)) setSwipe(it, e);
                    else Util.toast(c, "Make Prism the default home app to use this");
                }
            });
        }
        s.row(now != null && !listed ? Glyphs.CHECK : 0, "Another app…", now != null && !listed ? now.label : null, false, new Runnable() {
            @Override
            public void run() {
                act.pushPane(new AppPickerPane(c, "Swipe up opens", new AppPickerPane.Picked() {
                    @Override
                    public void onPicked(AppEntry e) {
                        setSwipe(it, e);
                    }
                }));
            }
        });
        s.show();
    }

    private void setSwipe(HomeItem it, AppEntry e) {
        HomeItem was = it.up;
        it.up = e == null ? null : HomeItem.forApp(e, 0, 0, 0);
        model.save();
        if (was != null) Pins.letGo(java.util.Collections.singletonList(was));
        if (e != null) Util.toast(getContext(), "Swipe up on it to open " + e.label);
    }

    /** Whether a touch is on something that may want an up or down swipe itself (a widget, a stack). */
    private boolean hitWidget(float rx, float ry) {
        CellLayout l = currentPageLayout();
        if (l == null) return false;
        int[] loc = new int[2];
        for (View v : l.itemViews()) {
            HomeItem it = l.itemOf(v);
            // the clock, a note and the headlines card don't scroll: a swipe there is a swipe on Home
            if (it == null || !it.isBlock() || it.type == HomeItem.CARD) continue;
            v.getLocationOnScreen(loc);
            if (rx >= loc[0] && rx <= loc[0] + v.getWidth() && ry >= loc[1] && ry <= loc[1] + v.getHeight()) return true;
        }
        return false;
    }

    private final Finger finger = new Finger();

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        finger.track(e);
        return super.dispatchTouchEvent(e);
    }

    private void onDown(MotionEvent e) {
        ready();
        downX = finger.x(e);
        downY = finger.y(e);
        axis = NONE;
        // a new touch ends any earlier long-press that was waiting for a drag
        if (drag.armed && !drag.active) drag.disarm();
        downOnWidget = hitWidget(downX, downY);
        if (vt != null) vt.recycle();
        vt = VelocityTracker.obtain();
        vt.addMovement(e);
    }

    /** A quick tap on empty Home space; two of them in a row run the double-tap action. */
    private void maybeDoubleTap(MotionEvent e) {
        if (e.getEventTime() - downTime >= ViewConfiguration.getLongPressTimeout()) return;
        if (Math.hypot(finger.x(e) - downX, finger.y(e) - downY) > slop) return;
        if (overlayOpen() || pager.position() < 0.9f || pager.isAnimating() || (menu != null && !menu.isGone()) || resizer != null || folderView != null) return;
        long now = e.getEventTime();
        if (lastTapTime != 0 && now - lastTapTime <= ViewConfiguration.getDoubleTapTimeout()
                && Math.hypot(finger.x(e) - lastTapX, finger.y(e) - lastTapY) < slop * 5f) {
            lastTapTime = 0;
            cancelHomeLongPress();
            runDoubleTap();
        } else {
            lastTapTime = now;
            lastTapX = finger.x(e);
            lastTapY = finger.y(e);
        }
    }

    private void runDoubleTap() {
        String v = LauncherApp.I.prefs.doubleTap();
        AppRepo repo = LauncherApp.I.apps;
        if ("off".equals(v)) return;
        if (v.startsWith("app:")) {
            String rest = v.substring(4);
            int bar = rest.lastIndexOf('|');
            if (bar > 0) {
                try {
                    AppEntry e = repo.find(rest.substring(0, bar), null, Long.parseLong(rest.substring(bar + 1)));
                    if (e != null) {
                        Util.confirm(this);
                        repo.launch(e, null);
                        return;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
            Util.toast(getContext(), "The double-tap app isn’t installed");
            return;
        }
        if ("auto".equals(v)) {
            for (AppEntry e : repo.all()) {
                if (e.pkg.equals("com.anthropic.claude")) {
                    Util.confirm(this);
                    repo.launch(e, null);
                    return;
                }
            }
        }
        Util.confirm(this);
        try {
            act.startActivity(new android.content.Intent(android.content.Intent.ACTION_ASSIST)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ex) {
            Util.toast(getContext(), "No assistant app is set. Choose one in Settings.");
        }
    }

    private void cancelHomeLongPress() {
        removeCallbacks(longPressRun);
    }

    private void begin(int a, float rx, float ry) {
        axis = a;
        startX = rx;
        startY = ry;
        cancelHomeLongPress();
        requestDisallow();
        switch (a) {
            case PAGER:
                pager.beginDrag();
                break;
            case DRAWER_OPEN:
                exitEdit();
                drawerSpring.cancel();
                drawer.showStandard();
                if (drawerP < 0.02f) drawer.onOpening();
                break;
            case SEARCH_OPEN:
                exitEdit();
                searchSpring.cancel();
                if (searchP < 0.02f) search.onOpening();
                break;
            case DRAWER_CLOSE:
                drawerSpring.cancel();
                break;
            case SEARCH_CLOSE:
                searchSpring.cancel();
                search.hideKeyboard();
                break;
            default:
                break;
        }
    }

    private boolean claim(MotionEvent e) {
        if (resizer != null || folderView != null) return false;
        if (axis != NONE) return true;
        if (drag.active) {
            axis = DRAG;
            return true;
        }
        float rx = finger.x(e), ry = finger.y(e);
        float dx = rx - downX, dy = ry - downY;
        if (drag.armed) {
            if (Math.hypot(dx, dy) > slop) {
                drag.begin(rx, ry);
                axis = drag.active ? DRAG : NONE;
                return axis == DRAG;
            }
            return false;
        }
        if (Math.abs(dx) < slop && Math.abs(dy) < slop) return false;
        cancelHomeLongPress();
        if (menu != null && !menu.isGone()) return false;
        boolean horiz = Math.abs(dx) > Math.abs(dy) * 1.15f;
        boolean vert = Math.abs(dy) > Math.abs(dx) * 1.15f;
        if (overlayOpen()) {
            if (drawerP > 0.5f && vert && dy > 0 && drawer.atTop()) begin(DRAWER_CLOSE, rx, ry);
            else if (searchP > 0.5f && vert && dy < 0 && search.atTop()) begin(SEARCH_CLOSE, rx, ry);
            return axis != NONE;
        }
        boolean onFeed = pager.position() < 0.5f;
        if (horiz) {
            if (onFeed && dx > 0) return false;
            begin(PAGER, rx, ry);
            return true;
        }
        if (vert && !onFeed && !pager.isAnimating() && !downOnWidget) {
            if (dy < 0) {
                upItem = editing ? null : swiped(downX, downY);
                begin(upItem != null ? ICON_UP : DRAWER_OPEN, rx, ry);
            }
            else begin(SEARCH_OPEN, rx, ry);
            return true;
        }
        return false;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            onDown(e);
            return false;
        }
        if (vt != null) vt.addMovement(e);
        if (a == MotionEvent.ACTION_MOVE) return claim(e);
        return false;
    }

    private float travelDrawer() {
        if (drawer.lettersLayout()) return Util.dpf(getContext(), 420f);
        return Math.max(1f, getHeight() * 0.6f);
    }

    private float travelSearch() {
        return Math.max(1f, getHeight() * 0.42f);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        float rx = finger.x(e), ry = finger.y(e);
        if (a == MotionEvent.ACTION_DOWN) {
            onDown(e);
            downTime = e.getEventTime();
            if (!overlayOpen() && pager.position() > 0.9f && !pager.isAnimating() && (menu == null || menu.isGone())) {
                postDelayed(longPressRun, ViewConfiguration.getLongPressTimeout());
            }
            return true;
        }
        if (vt != null) vt.addMovement(e);
        switch (a) {
            case MotionEvent.ACTION_MOVE:
                if (axis == NONE) {
                    claim(e);
                    return true;
                }
                switch (axis) {
                    case PAGER:
                        pager.dragBy(rx - startX);
                        break;
                    case DRAWER_OPEN:
                        setDrawerP((startY - ry) / travelDrawer());
                        break;
                    case DRAWER_CLOSE:
                        setDrawerP(1f - (ry - startY) / travelDrawer());
                        break;
                    case SEARCH_OPEN:
                        setSearchP((ry - startY) / travelSearch());
                        break;
                    case SEARCH_CLOSE:
                        setSearchP(1f - (startY - ry) / travelSearch());
                        break;
                    case ICON_UP: {
                        // the icon comes along a little, so it is clear what the swipe is for
                        View iv = views.get(upItem);
                        if (iv != null) iv.setTranslationY(-Math.min(Util.dpf(getContext(), 18), Math.max(0, startY - ry) * 0.4f));
                        break;
                    }
                    case DRAG:
                        drag.move(rx, ry);
                        break;
                    default:
                        break;
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                cancelHomeLongPress();
                boolean cancel = a == MotionEvent.ACTION_CANCEL;
                int ax = axis;
                axis = NONE;
                if (ax == NONE) {
                    if (drag.armed && cancel) drag.disarm();
                    if (!cancel && !drag.isBusy()) {
                        if (editing) {
                            if (e.getEventTime() - downTime < ViewConfiguration.getLongPressTimeout()
                                    && Math.hypot(finger.x(e) - downX, finger.y(e) - downY) <= slop) exitEdit();
                        } else {
                            maybeDoubleTap(e);
                        }
                    }
                    return true;
                }
                vt.computeCurrentVelocity(1000);
                float vx = vt.getXVelocity(), vy = vt.getYVelocity();
                switch (ax) {
                    case PAGER:
                        pager.endDrag(cancel ? 0 : vx);
                        break;
                    case DRAWER_OPEN:
                    case DRAWER_CLOSE: {
                        float v = cancel ? 0 : -vy / travelDrawer();
                        // Letters decides after 120 of its 420 dp, or on a quick flick; the others at half way
                        float past = !drawer.lettersLayout() ? 0.5f : ax == DRAWER_OPEN ? 0.29f : 0.71f;
                        boolean open = drawerP + v * 0.12f > past;
                        drawerSpring.start(drawerP, open ? 1f : 0f, v);
                        break;
                    }
                    case SEARCH_OPEN:
                    case SEARCH_CLOSE: {
                        float v = cancel ? 0 : vy / travelSearch();
                        float tgt = (searchP + v * 0.12f > 0.5f) ? 1f : 0f;
                        if (tgt == 0f) search.hideKeyboard();
                        searchSpring.start(searchP, tgt, v);
                        break;
                    }
                    case ICON_UP: {
                        HomeItem it = upItem;
                        upItem = null;
                        View iv = views.get(it);
                        if (iv != null) iv.animate().translationY(0).setDuration(Moon.PRESS_MS).setInterpolator(Moon.FLOAT).start();
                        // far enough, or a flick; back down again changes its mind
                        boolean far = downY - ry > Util.dpf(getContext(), 36) && vy <= 0 || vy < -Util.dpf(getContext(), 500);
                        if (!cancel && far) swipeUp(it);
                        break;
                    }
                    case DRAG:
                        drag.end(rx, ry, cancel);
                        break;
                    default:
                        break;
                }
                return true;
            default:
                return true;
        }
    }
}
