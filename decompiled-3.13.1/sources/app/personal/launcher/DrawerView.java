package app.personal.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import app.personal.launcher.Gfx;
import app.personal.launcher.Ui;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/* loaded from: classes.dex */
public class DrawerView extends FrameLayout implements Ui.InsetsAware {
    private final HomeActivity act;
    private boolean bottomBar;
    private int chipCat;
    private final HorizontalScrollView chipScroll;
    private final LinearLayout chips;
    private final LinearLayout content;
    private final View dim;
    private boolean dirty;
    private final LinearLayout dock;
    private final EditText field;
    private final Runnable filterRun;
    private final LinearLayout header;
    private final Map<AppEntry, AppIconView> iconCache;
    private int insBottom;
    private int insIme;
    private int insLeft;
    private int insRight;
    private int insTop;
    private final Runnable lazyRebuild;
    private final LinearLayout list;
    private final Ui.IconButton modeBtn;
    private View modeSep;
    private final Ui.IconButton moreBtn;
    private final Pal pal;
    private float progress;
    private String query;
    private final ScrollView scroll;
    private final HomeSurface surface;
    private boolean waved;

    public DrawerView(Context context, HomeSurface homeSurface) {
        super(context);
        this.chipCat = -1;
        this.dirty = true;
        this.query = "";
        this.filterRun = new Runnable() { // from class: app.personal.launcher.DrawerView.10
            @Override // java.lang.Runnable
            public void run() {
                DrawerView.this.rebuild();
                DrawerView.this.scroll.scrollTo(0, 0);
            }
        };
        this.iconCache = new HashMap();
        this.lazyRebuild = new Runnable() { // from class: app.personal.launcher.DrawerView.11
            @Override // java.lang.Runnable
            public void run() {
                if (!DrawerView.this.dirty || DrawerView.this.progress > 0.001f) {
                    return;
                }
                DrawerView.this.rebuild();
            }
        };
        this.surface = homeSurface;
        this.act = HomeActivity.I;
        this.pal = this.act.pal;
        setClickable(false);
        this.dim = new View(context);
        if (this.pal.night) {
            this.dim.setBackground(new Gfx.Orbs(context, -804647919, Gfx.gradA(this.pal), Gfx.gradB(this.pal)).strength(48, 42).drift());
        } else {
            this.dim.setBackgroundColor(-923470086);
        }
        addView(this.dim, new FrameLayout.LayoutParams(-1, -1));
        this.content = new LinearLayout(context);
        this.content.setOrientation(1);
        addView(this.content, new FrameLayout.LayoutParams(-1, -1));
        this.header = new LinearLayout(context);
        this.header.setOrientation(0);
        this.header.setGravity(16);
        FrameLayout frameLayout = new FrameLayout(context);
        frameLayout.setBackground(this.pal.night ? new GlassDrawable(352321535, 872415231, Util.dpf(context, 0.8f), Util.dpf(context, 26.0f)) : Gfx.pill(context, this.pal.field));
        this.field = new EditText(context);
        if (Fonts.regular() != null) {
            this.field.setTypeface(Fonts.regular());
        }
        this.field.setBackground(null);
        this.field.setSingleLine(true);
        this.field.setHint("Search apps");
        this.field.setHintTextColor(this.pal.text3);
        this.field.setTextColor(this.pal.text);
        this.field.setTextSize(16.0f);
        this.field.setPadding(Util.dp(context, 46.0f), 0, Util.dp(context, 96.0f), 0);
        this.field.setInputType(524289);
        this.field.setImeOptions(2);
        frameLayout.addView(this.field, new FrameLayout.LayoutParams(-1, Util.dp(context, 48.0f)));
        Ui.IconButton iconButton = new Ui.IconButton(context, 9, this.pal.accent, 19.0f);
        iconButton.setClickable(false);
        frameLayout.addView(iconButton, new FrameLayout.LayoutParams(Util.dp(context, 48.0f), Util.dp(context, 48.0f)));
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(16);
        this.modeBtn = new Ui.IconButton(context, 13, this.pal.text, 21.0f);
        this.modeBtn.setContentDescription("Switch layout");
        linearLayout.addView(this.modeBtn, new LinearLayout.LayoutParams(Util.dp(context, 42.0f), Util.dp(context, 48.0f)));
        View view = new View(context);
        this.modeSep = view;
        view.setBackgroundColor(this.pal.night ? 872415231 : 570425344);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(Util.dp(context, 1.0f), Util.dp(context, 22.0f));
        layoutParams.leftMargin = Util.dp(context, 2.0f);
        layoutParams.rightMargin = Util.dp(context, 2.0f);
        linearLayout.addView(view, layoutParams);
        this.moreBtn = new Ui.IconButton(context, 15, this.pal.text, 21.0f);
        this.moreBtn.setContentDescription("More");
        linearLayout.addView(this.moreBtn, new LinearLayout.LayoutParams(Util.dp(context, 42.0f), Util.dp(context, 48.0f)));
        FrameLayout.LayoutParams layoutParams2 = new FrameLayout.LayoutParams(-2, -2, 8388629);
        layoutParams2.rightMargin = Util.dp(context, 4.0f);
        frameLayout.addView(linearLayout, layoutParams2);
        this.header.addView(frameLayout, new LinearLayout.LayoutParams(0, Util.dp(context, 48.0f), 1.0f));
        this.chipScroll = new HorizontalScrollView(context);
        this.chipScroll.setHorizontalScrollBarEnabled(false);
        this.chipScroll.setOverScrollMode(1);
        this.chips = new LinearLayout(context);
        this.chips.setOrientation(0);
        this.chipScroll.addView(this.chips, new FrameLayout.LayoutParams(-2, -2));
        FrameLayout frameLayout2 = new FrameLayout(context);
        this.scroll = new ScrollView(context);
        this.scroll.setVerticalScrollBarEnabled(false);
        this.scroll.setOverScrollMode(1);
        this.scroll.setClipToPadding(false);
        this.list = new LinearLayout(context);
        this.list.setOrientation(1);
        this.scroll.addView(this.list, new FrameLayout.LayoutParams(-1, -2));
        frameLayout2.addView(this.scroll, new FrameLayout.LayoutParams(-1, -1));
        this.dock = new LinearLayout(context);
        this.dock.setOrientation(1);
        this.dock.setBackground(new GlassDrawable(this.pal.night ? -1072556254 : -655034630, this.pal.night ? 872415231 : 436207616, Util.dpf(context, 0.8f), Util.dpf(context, 30.0f)).frosted());
        this.dock.setPadding(Util.dp(context, 10.0f), Util.dp(context, 10.0f), Util.dp(context, 10.0f), Util.dp(context, 10.0f));
        this.dock.setClickable(true);
        frameLayout2.addView(this.dock, new FrameLayout.LayoutParams(-1, -2, 80));
        this.dock.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { // from class: app.personal.launcher.DrawerView.1
            @Override // android.view.View.OnLayoutChangeListener
            public void onLayoutChange(View view2, int i, int i2, int i3, int i4, int i5, int i6, int i7, int i8) {
                if (i4 - i2 != i8 - i6) {
                    DrawerView.this.post(new Runnable() { // from class: app.personal.launcher.DrawerView.1.1
                        @Override // java.lang.Runnable
                        public void run() {
                            DrawerView.this.applyInsets();
                        }
                    });
                }
            }
        });
        this.content.addView(frameLayout2, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        applyLayout();
        this.field.addTextChangedListener(new TextWatcher() { // from class: app.personal.launcher.DrawerView.2
            @Override // android.text.TextWatcher
            public void afterTextChanged(Editable editable) {
                String fold = AppEntry.fold(editable.toString().trim());
                if (fold.equals(DrawerView.this.query)) {
                    return;
                }
                DrawerView.this.query = fold;
                DrawerView.this.removeCallbacks(DrawerView.this.filterRun);
                DrawerView.this.postDelayed(DrawerView.this.filterRun, fold.length() == 0 ? 0L : 70L);
            }

            @Override // android.text.TextWatcher
            public void beforeTextChanged(CharSequence charSequence, int i, int i2, int i3) {
            }

            @Override // android.text.TextWatcher
            public void onTextChanged(CharSequence charSequence, int i, int i2, int i3) {
            }
        });
        this.field.setOnEditorActionListener(new TextView.OnEditorActionListener() { // from class: app.personal.launcher.DrawerView.3
            @Override // android.widget.TextView.OnEditorActionListener
            public boolean onEditorAction(TextView textView, int i, KeyEvent keyEvent) {
                List filtered = DrawerView.this.filtered();
                if (filtered.isEmpty()) {
                    return true;
                }
                DrawerView.this.hideKeyboard();
                LauncherApp.I.apps.launch((AppEntry) filtered.get(0), null);
                DrawerView.this.surface.closeDrawer();
                return true;
            }
        });
        this.modeBtn.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.DrawerView.4
            @Override // android.view.View.OnClickListener
            public void onClick(View view2) {
                Prefs prefs = LauncherApp.I.prefs;
                prefs.setDrawerMode(prefs.drawerMode() == 0 ? 1 : 0);
                Util.tick(view2);
                DrawerView.this.rebuild();
                DrawerView.this.scroll.scrollTo(0, 0);
                DrawerView.this.fadeIn();
            }
        });
        this.moreBtn.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.DrawerView.5
            @Override // android.view.View.OnClickListener
            public void onClick(View view2) {
                DrawerView.this.showMore();
            }
        });
        setVisibility(4);
    }

    private void addChip(String str, final int i) {
        Context context = getContext();
        boolean z = this.chipCat == i;
        TextView text = Ui.text(context, str, this.bottomBar ? 14.5f : 13.5f, z ? this.pal.onAccent : this.pal.text, Ui.medium());
        text.setPadding(Util.dp(context, this.bottomBar ? 18.0f : 14.0f), Util.dp(context, this.bottomBar ? 9.0f : 7.0f), Util.dp(context, this.bottomBar ? 18.0f : 14.0f), Util.dp(context, this.bottomBar ? 9.0f : 7.0f));
        if (z) {
            text.setBackground(selectedChip(context));
        } else if (this.bottomBar) {
            text.setBackground(null);
        } else {
            text.setBackground(this.pal.night ? Gfx.stroked(268435455, 704643071, Util.dpf(context, 0.8f), Util.dpf(context, 100.0f)) : Gfx.pill(context, this.pal.field));
        }
        Ui.pressable(text);
        text.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.DrawerView.17
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                if (DrawerView.this.chipCat == i) {
                    return;
                }
                Util.tick(view);
                DrawerView.this.chipCat = i;
                DrawerView.this.rebuild();
                DrawerView.this.scroll.scrollTo(0, 0);
                DrawerView.this.fadeIn();
            }
        });
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.rightMargin = Util.dp(context, 8.0f);
        this.chips.addView(text, layoutParams);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applyInsets() {
        Context context = getContext();
        this.content.setPadding(this.insLeft, this.insTop, this.insRight, 0);
        int max = Math.max(this.insBottom, this.insIme);
        if (!this.bottomBar) {
            this.scroll.setPadding(0, 0, 0, Util.dp(context, 24.0f) + max);
            return;
        }
        FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) this.dock.getLayoutParams();
        int dp = Util.dp(context, 12.0f);
        int dp2 = max + Util.dp(context, 10.0f);
        if (layoutParams.leftMargin != dp || layoutParams.bottomMargin != dp2) {
            layoutParams.leftMargin = dp;
            layoutParams.rightMargin = dp;
            layoutParams.bottomMargin = dp2;
            this.dock.setLayoutParams(layoutParams);
        }
        int height = this.dock.getHeight() + dp2 + Util.dp(context, 14.0f);
        if (this.scroll.getPaddingBottom() == height && this.scroll.getPaddingTop() == Util.dp(context, 10.0f)) {
            return;
        }
        this.scroll.setPadding(0, Util.dp(context, 10.0f), 0, height);
    }

    private void buildChips(List<AppEntry> list, boolean z) {
        getContext();
        this.chips.removeAllViews();
        boolean drawerCategories = LauncherApp.I.prefs.drawerCategories();
        this.chipScroll.setVisibility((z || !drawerCategories) ? 8 : 0);
        if (z || !drawerCategories) {
            return;
        }
        boolean[] zArr = new boolean[Categories.NAMES.length];
        for (AppEntry appEntry : list) {
            if (appEntry.category >= 0 && appEntry.category < zArr.length) {
                zArr[appEntry.category] = true;
            }
        }
        if (this.chipCat >= 0 && !zArr[this.chipCat]) {
            this.chipCat = -1;
        }
        addChip("All", -1);
        for (int i = 0; i < zArr.length; i++) {
            if (zArr[i]) {
                addChip(Categories.NAMES[i], i);
            }
        }
    }

    private View card(String str, List<AppEntry> list) {
        Context context = getContext();
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(1);
        linearLayout.setBackground(Gfx.glassCard(context, this.pal, 26.0f));
        linearLayout.setPadding(Util.dp(context, 4.0f), Util.dp(context, 4.0f), Util.dp(context, 4.0f), Util.dp(context, 6.0f));
        if (str != null) {
            TextView text = Ui.text(context, str, 15.0f, this.pal.text, Ui.semibold());
            text.setPadding(Util.dp(context, 14.0f), Util.dp(context, 12.0f), Util.dp(context, 14.0f), Util.dp(context, 2.0f));
            linearLayout.addView(text, new LinearLayout.LayoutParams(-1, -2));
        }
        linearLayout.addView(grid(list), new LinearLayout.LayoutParams(-1, -2));
        return linearLayout;
    }

    private LinearLayout.LayoutParams cardLp() {
        Context context = getContext();
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.leftMargin = Util.dp(context, 14.0f);
        layoutParams.rightMargin = Util.dp(context, 14.0f);
        layoutParams.topMargin = Util.dp(context, 6.0f);
        layoutParams.bottomMargin = Util.dp(context, 6.0f);
        return layoutParams;
    }

    private View everywhereButton() {
        Context context = getContext();
        final String trim = this.field.getText().toString().trim();
        LinearLayout row = Rows.row(context, this.pal, 9, "Search everywhere for “" + trim + "”", "Messages, settings, files and the web", false);
        row.setBackground(Gfx.glassCard(context, this.pal, 20.0f));
        Ui.pressable(row);
        row.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.DrawerView.12
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                DrawerView.this.hideKeyboard();
                DrawerView.this.field.clearFocus();
                DrawerView.this.surface.closeDrawer();
                DrawerView.this.surface.openSearchWith(trim);
            }
        });
        return row;
    }

    private LinearLayout.LayoutParams everywhereLp() {
        LinearLayout.LayoutParams cardLp = cardLp();
        cardLp.topMargin = Util.dp(getContext(), 14.0f);
        return cardLp;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void fadeIn() {
        this.list.setAlpha(0.0f);
        this.list.setTranslationY(Util.dpf(getContext(), 8.0f));
        this.list.animate().alpha(1.0f).translationY(0.0f).setDuration(200L).setInterpolator(new DecelerateInterpolator(2.0f)).start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public List<AppEntry> filtered() {
        if (this.query.length() == 0) {
            return LauncherApp.I.apps.visible();
        }
        List<AppEntry> all = LauncherApp.I.apps.all();
        ArrayList arrayList = new ArrayList();
        for (int i = 0; i <= 5; i++) {
            arrayList.add(new ArrayList());
        }
        for (AppEntry appEntry : all) {
            int match = appEntry.match(this.query);
            if (match > 0) {
                ((List) arrayList.get(match)).add(appEntry);
            }
        }
        ArrayList arrayList2 = new ArrayList();
        for (int i2 = 5; i2 >= 1; i2--) {
            arrayList2.addAll((Collection) arrayList.get(i2));
        }
        return arrayList2;
    }

    private Ui.FlowGrid grid(List<AppEntry> list) {
        Context context = getContext();
        Ui.FlowGrid flowGrid = new Ui.FlowGrid(context, LauncherApp.I.prefs.drawerColumns(), Util.dp(context, LauncherApp.I.prefs.iconSizeDp() + 34));
        Iterator<AppEntry> it = list.iterator();
        while (it.hasNext()) {
            flowGrid.addView(iconFor(it.next()));
        }
        return flowGrid;
    }

    private AppIconView iconFor(final AppEntry appEntry) {
        AppIconView appIconView = this.iconCache.get(appEntry);
        if (appIconView != null) {
            if (appIconView.getParent() instanceof ViewGroup) {
                ((ViewGroup) appIconView.getParent()).removeView(appIconView);
            }
            appIconView.setTranslationY(0.0f);
            return appIconView;
        }
        final AppIconView appIconView2 = new AppIconView(getContext());
        appIconView2.setShine(true);
        this.iconCache.put(appEntry, appIconView2);
        appIconView2.bind(appEntry, true);
        appIconView2.setLabelStyle(this.pal.text, this.pal.night);
        appIconView2.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.DrawerView.13
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                DrawerView.this.hideKeyboard();
                LauncherApp.I.apps.launch(appEntry, appIconView2);
            }
        });
        appIconView2.setOnLongClickListener(new Ui.LongPress() { // from class: app.personal.launcher.DrawerView.14
            @Override // android.view.View.OnLongClickListener
            public boolean onLongClick(View view) {
                Util.longPress(view);
                DrawerView.this.hideKeyboard();
                DrawerView.this.surface.showMenu(appIconView2, DrawerView.this.surface.appEntries(appEntry, appIconView2, false, true));
                return true;
            }
        });
        return appIconView2;
    }

    private View privateCard() {
        float f = 4.0f;
        final Context context = getContext();
        final AppRepo appRepo = LauncherApp.I.apps;
        final boolean privateLocked = appRepo.privateLocked();
        final boolean z = !privateLocked && LauncherApp.I.prefs.privateMin();
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(1);
        linearLayout.setBackground(Gfx.glassCard(context, this.pal, 26.0f));
        linearLayout.setPadding(Util.dp(context, 4.0f), Util.dp(context, 4.0f), Util.dp(context, 4.0f), Util.dp(context, 6.0f));
        LinearLayout linearLayout2 = new LinearLayout(context);
        linearLayout2.setOrientation(0);
        linearLayout2.setGravity(16);
        int dp = Util.dp(context, 14.0f);
        int dp2 = Util.dp(context, 8.0f);
        int dp3 = Util.dp(context, 8.0f);
        if (!privateLocked && !z) {
            f = 2.0f;
        }
        linearLayout2.setPadding(dp, dp2, dp3, Util.dp(context, f));
        Ui.IconButton iconButton = new Ui.IconButton(context, 17, this.pal.text2, 16.0f);
        iconButton.setClickable(false);
        linearLayout2.addView(iconButton, new LinearLayout.LayoutParams(Util.dp(context, 20.0f), Util.dp(context, 20.0f)));
        int size = privateLocked ? 0 : appRepo.privateApps().size();
        TextView text = Ui.text(context, privateLocked ? "Private · Locked" : (!z || size <= 0) ? "Private" : "Private · " + size, 15.0f, this.pal.text, Ui.semibold());
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.leftMargin = Util.dp(context, 8.0f);
        linearLayout2.addView(text, layoutParams);
        if (!privateLocked) {
            Ui.IconButton iconButton2 = new Ui.IconButton(context, 20, this.pal.text3, 14.0f);
            iconButton2.setClickable(false);
            iconButton2.setRotation(z ? 0.0f : 90.0f);
            LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(Util.dp(context, 16.0f), Util.dp(context, 20.0f));
            layoutParams2.leftMargin = Util.dp(context, 6.0f);
            linearLayout2.addView(iconButton2, layoutParams2);
            linearLayout2.setContentDescription(z ? "Private, minimized. Tap to show apps" : "Private. Tap to minimize");
            Ui.pressable(linearLayout2);
            linearLayout2.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.DrawerView.15
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    Util.tick(view);
                    LauncherApp.I.prefs.setPrivateMin(!z);
                    DrawerView.this.rebuild();
                }
            });
        }
        linearLayout2.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1.0f));
        TextView text2 = Ui.text(context, privateLocked ? "Unlock" : "Lock", 13.5f, privateLocked ? this.pal.onAccent : this.pal.text, Ui.medium());
        text2.setPadding(Util.dp(context, 14.0f), Util.dp(context, 7.0f), Util.dp(context, 14.0f), Util.dp(context, 7.0f));
        text2.setBackground(privateLocked ? Gfx.pill(context, this.pal.accent) : this.pal.night ? Gfx.stroked(268435455, 704643071, Util.dpf(context, 0.8f), Util.dpf(context, 100.0f)) : Gfx.pill(context, this.pal.field));
        Ui.pressable(text2);
        text2.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.DrawerView.16
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Util.tick(view);
                if (appRepo.setPrivateLocked(!privateLocked)) {
                    return;
                }
                Util.toast(context, "Android didn’t let Prism " + (privateLocked ? "unlock" : "lock") + " the private space");
            }
        });
        linearLayout2.addView(text2, new LinearLayout.LayoutParams(-2, -2));
        linearLayout.addView(linearLayout2, new LinearLayout.LayoutParams(-1, -2));
        if (!privateLocked && !z) {
            List<AppEntry> privateApps = appRepo.privateApps();
            if (privateApps.isEmpty()) {
                TextView text3 = Ui.text(context, "No apps in your private space yet", 14.0f, this.pal.text2, null);
                text3.setPadding(Util.dp(context, 14.0f), Util.dp(context, 6.0f), Util.dp(context, 14.0f), Util.dp(context, 10.0f));
                linearLayout.addView(text3, new LinearLayout.LayoutParams(-1, -2));
            } else {
                linearLayout.addView(grid(privateApps), new LinearLayout.LayoutParams(-1, -2));
            }
        }
        return linearLayout;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void rebuild() {
        int i = 8;
        this.dirty = false;
        Context context = getContext();
        this.list.removeAllViews();
        List<AppEntry> filtered = filtered();
        boolean drawerCategories = LauncherApp.I.prefs.drawerCategories();
        int drawerMode = drawerCategories ? LauncherApp.I.prefs.drawerMode() : 1;
        this.modeBtn.setVisibility(drawerCategories ? 0 : 8);
        if (this.modeSep != null) {
            this.modeSep.setVisibility(drawerCategories ? 0 : 8);
        }
        if (!drawerCategories) {
            this.chipCat = -1;
        }
        this.modeBtn.set(drawerMode == 0 ? 13 : 14, false);
        boolean z = this.query.length() > 0;
        if (filtered.isEmpty()) {
            HorizontalScrollView horizontalScrollView = this.chipScroll;
            if (!z && drawerCategories) {
                i = 0;
            }
            horizontalScrollView.setVisibility(i);
            TextView text = Ui.text(context, z ? "No apps match “" + this.field.getText().toString().trim() + "”" : "No apps", 15.0f, this.pal.text2, null);
            text.setGravity(17);
            text.setPadding(0, Util.dp(context, 48.0f), 0, 0);
            this.list.addView(text, new LinearLayout.LayoutParams(-1, -2));
            if (z) {
                this.list.addView(everywhereButton(), everywhereLp());
                return;
            }
            return;
        }
        buildChips(filtered, z);
        if (z) {
            this.list.addView(card(null, filtered), cardLp());
            this.list.addView(everywhereButton(), everywhereLp());
            return;
        }
        if (this.chipCat >= 0) {
            ArrayList arrayList = new ArrayList();
            for (AppEntry appEntry : filtered) {
                if (appEntry.category == this.chipCat) {
                    arrayList.add(appEntry);
                }
            }
            this.list.addView(card(Categories.NAMES[this.chipCat], arrayList), cardLp());
            return;
        }
        if (drawerMode == 0) {
            for (int i2 = 0; i2 < Categories.NAMES.length; i2++) {
                ArrayList arrayList2 = new ArrayList();
                for (AppEntry appEntry2 : filtered) {
                    if (appEntry2.category == i2) {
                        arrayList2.add(appEntry2);
                    }
                }
                if (!arrayList2.isEmpty()) {
                    this.list.addView(card(Categories.NAMES[i2], arrayList2), cardLp());
                }
            }
        } else {
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
            layoutParams.leftMargin = Util.dp(context, 6.0f);
            layoutParams.rightMargin = Util.dp(context, 6.0f);
            layoutParams.topMargin = Util.dp(context, 6.0f);
            this.list.addView(grid(filtered), layoutParams);
        }
        if (LauncherApp.I.apps.showPrivateSpace()) {
            this.list.addView(privateCard(), cardLp());
        }
    }

    private Drawable selectedChip(Context context) {
        return Gfx.accentPill(context, this.pal);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showMore() {
        final Prefs prefs = LauncherApp.I.prefs;
        Sheet sheet = new Sheet(getContext(), "App Drawer");
        boolean z = prefs.drawerMode() == 0;
        sheet.row(z ? 14 : 13, z ? "Sort A–Z" : "Group by category", null, false, new Runnable() { // from class: app.personal.launcher.DrawerView.6
            @Override // java.lang.Runnable
            public void run() {
                prefs.setDrawerMode(prefs.drawerMode() == 0 ? 1 : 0);
                DrawerView.this.rebuild();
            }
        });
        int size = LauncherApp.I.apps.hiddenApps().size();
        sheet.row(17, "Hidden Apps", size == 0 ? "None hidden" : size + " hidden", false, new Runnable() { // from class: app.personal.launcher.DrawerView.7
            @Override // java.lang.Runnable
            public void run() {
                DrawerView.this.act.pushPane(new HiddenAppsPane(DrawerView.this.getContext()));
            }
        });
        final AppRepo appRepo = LauncherApp.I.apps;
        if (appRepo.hasPrivateSpace()) {
            final boolean privateShown = prefs.privateShown();
            sheet.row(privateShown ? 17 : 18, privateShown ? "Hide Private Space" : "Show Private Space", privateShown ? "Remove it from the drawer" : "Show it at the end of the drawer", false, new Runnable() { // from class: app.personal.launcher.DrawerView.8
                @Override // java.lang.Runnable
                public void run() {
                    if (privateShown && !appRepo.privateLocked()) {
                        appRepo.setPrivateLocked(true);
                    }
                    prefs.setPrivateShown(privateShown ? false : true);
                    DrawerView.this.rebuild();
                }
            });
        }
        sheet.row(8, "Launcher Settings", null, false, new Runnable() { // from class: app.personal.launcher.DrawerView.9
            @Override // java.lang.Runnable
            public void run() {
                DrawerView.this.act.openSettings();
            }
        });
        sheet.show();
    }

    private void wave(float f) {
        float clamp = 1.0f - Util.clamp(f, 0.0f, 1.0f);
        float f2 = (LauncherApp.I.prefs.drawerWave() && clamp >= 0.004f && ValueAnimator.areAnimatorsEnabled()) ? clamp : 0.0f;
        if (f2 != 0.0f || this.waved) {
            this.waved = f2 > 0.0f;
            int height = this.scroll.getHeight();
            if (height > 0) {
                int scrollY = this.scroll.getScrollY();
                float dpf = Util.dpf(getContext(), 56.0f) * f2 * f2;
                for (int i = 0; i < this.list.getChildCount(); i++) {
                    View childAt = this.list.getChildAt(i);
                    if (childAt instanceof Ui.FlowGrid) {
                        ViewGroup viewGroup = (ViewGroup) childAt;
                        for (int i2 = 0; i2 < viewGroup.getChildCount(); i2++) {
                            viewGroup.getChildAt(i2).setTranslationY(Util.clamp(((childAt.getTop() + r9.getTop()) - scrollY) / height, 0.0f, 1.0f) * dpf);
                        }
                    } else {
                        childAt.setTranslationY(Util.clamp((childAt.getTop() - scrollY) / height, 0.0f, 1.0f) * dpf);
                    }
                }
            }
        }
    }

    public void applyLayout() {
        this.bottomBar = LauncherApp.I.prefs.drawerSearchBottom();
        Context context = getContext();
        if (this.header.getParent() != null) {
            ((ViewGroup) this.header.getParent()).removeView(this.header);
        }
        if (this.chipScroll.getParent() != null) {
            ((ViewGroup) this.chipScroll.getParent()).removeView(this.chipScroll);
        }
        if (this.bottomBar) {
            this.chips.setPadding(Util.dp(context, 2.0f), 0, Util.dp(context, 2.0f), Util.dp(context, 8.0f));
            this.header.setPadding(0, 0, 0, 0);
            this.dock.addView(this.chipScroll, new LinearLayout.LayoutParams(-1, -2));
            this.dock.addView(this.header, new LinearLayout.LayoutParams(-1, -2));
            this.dock.setVisibility(0);
        } else {
            this.chips.setPadding(Util.dp(context, 12.0f), Util.dp(context, 2.0f), Util.dp(context, 12.0f), Util.dp(context, 6.0f));
            this.header.setPadding(Util.dp(context, 16.0f), Util.dp(context, 8.0f), Util.dp(context, 16.0f), Util.dp(context, 8.0f));
            this.content.addView(this.header, 0, new LinearLayout.LayoutParams(-1, -2));
            this.content.addView(this.chipScroll, 1, new LinearLayout.LayoutParams(-1, -2));
            this.dock.setVisibility(8);
        }
        this.dirty = true;
        if (this.progress > 0.001f) {
            rebuild();
        }
        applyInsets();
    }

    public boolean atTop() {
        return this.scroll.getScrollY() <= 0;
    }

    public boolean hasQuery() {
        return this.field.hasFocus() || this.field.getText().length() > 0;
    }

    public void hideKeyboard() {
        InputMethodManager inputMethodManager = (InputMethodManager) getContext().getSystemService("input_method");
        if (inputMethodManager != null) {
            inputMethodManager.hideSoftInputFromWindow(this.field.getWindowToken(), 0);
        }
    }

    public boolean onBack() {
        if (!this.field.hasFocus() && this.field.getText().length() <= 0) {
            return false;
        }
        hideKeyboard();
        this.field.setText("");
        this.field.clearFocus();
        return true;
    }

    public void onClosed() {
        if (this.field.hasFocus()) {
            hideKeyboard();
        }
        if (this.field.getText().length() > 0) {
            this.field.setText("");
        }
        this.field.clearFocus();
        this.scroll.scrollTo(0, 0);
        if (this.chipCat != -1) {
            this.chipCat = -1;
            this.dirty = true;
            removeCallbacks(this.lazyRebuild);
            postDelayed(this.lazyRebuild, 600L);
        }
        this.chipScroll.scrollTo(0, 0);
    }

    @Override // app.personal.launcher.Ui.InsetsAware
    public void onInsets(int i, int i2, int i3, int i4, int i5) {
        this.insTop = i;
        this.insBottom = i2;
        this.insLeft = i3;
        this.insRight = i4;
        this.insIme = i5;
        applyInsets();
    }

    public void onLeave() {
        if (this.field.getText().length() > 0) {
            this.field.setText("");
            this.field.clearFocus();
            hideKeyboard();
        }
    }

    public void onOpened() {
        Haptics.drawerTop(this);
    }

    public void onOpening() {
        if (this.dirty) {
            rebuild();
        }
        this.scroll.scrollTo(0, 0);
    }

    public void reload() {
        this.dirty = true;
        this.iconCache.clear();
        if (this.progress > 0.001f) {
            rebuild();
        } else {
            removeCallbacks(this.lazyRebuild);
            postDelayed(this.lazyRebuild, 600L);
        }
    }

    void resumeAurora() {
        Gfx.resume(this.dim);
    }

    public void setProgress(float f) {
        this.progress = f;
        this.dim.setAlpha(f);
        this.content.setAlpha(Util.clamp(1.25f * f, 0.0f, 1.0f));
        this.content.setTranslationY((1.0f - f) * Util.dpf(getContext(), 90.0f));
        setVisibility(f <= 0.001f ? 4 : 0);
        wave(f);
    }
}
