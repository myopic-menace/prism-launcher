package app.personal.launcher;

import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** App drawer: categorised or A-Z, with filtering, hiding and a fast scroller. */
public class DrawerView extends FrameLayout implements Ui.InsetsAware {
    private final HomeSurface surface;
    private final HomeActivity act;
    private final Pal pal;
    private final View dim;
    private final LinearLayout content;
    private final EditText field;
    private final Ui.IconButton modeBtn, moreBtn;
    private final ScrollView scroll;
    private final android.widget.HorizontalScrollView chipScroll;
    private final LinearLayout chips;
    private final LinearLayout header, dock;
    private boolean bottomBar;
    private View modeSep;
    private int insTop, insBottom, insLeft, insRight, insIme;
    private int chipCat = -1;
    private final LinearLayout list;
    private float progress;
    private boolean dirty = true;
    private String query = "";

    public DrawerView(Context c, HomeSurface s) {
        super(c);
        surface = s;
        act = HomeActivity.I;
        pal = act.pal;
        setClickable(false);

        dim = new View(c);
        if (pal.night) {
            // Duskfall: the quiet backdrop over the wallpaper (no moving glows)
            AuroraSky sky = AuroraSky.plain(c);
            sky.setAlpha(0xEB);
            dim.setBackground(sky);
        }
        else dim.setBackgroundColor(0xC8F4F6FA);
        addView(dim, new FrameLayout.LayoutParams(-1, -1));

        content = new LinearLayout(c);
        content.setOrientation(LinearLayout.VERTICAL);
        addView(content, new FrameLayout.LayoutParams(-1, -1));

        // search pill: magnifier, field, then the layout and more buttons inside the pill
        header = new LinearLayout(c);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout fieldBox = new FrameLayout(c);
        fieldBox.setBackground(pal.night ? GlassDrawable.moon(c, Aurora.R_BTN).frosted()
                : Gfx.pill(c, pal.field));
        field = new EditText(c);
        if (Fonts.regular() != null) field.setTypeface(Fonts.regular());
        field.setBackground(null);
        field.setSingleLine(true);
        field.setHint("Search apps");
        field.setHintTextColor(pal.text3);
        field.setTextColor(pal.text);
        field.setTextSize(16f);
        field.setPadding(Util.dp(c, 46), 0, Util.dp(c, 54), 0);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setImeOptions(EditorInfo.IME_ACTION_GO);
        fieldBox.addView(field, new FrameLayout.LayoutParams(-1, Util.dp(c, 48)));
        Ui.IconButton mag = new Ui.IconButton(c, Glyphs.SEARCH, pal.accent, 19f);
        mag.setClickable(false);
        fieldBox.addView(mag, new FrameLayout.LayoutParams(Util.dp(c, 48), Util.dp(c, 48)));
        LinearLayout trail = new LinearLayout(c);
        trail.setOrientation(LinearLayout.HORIZONTAL);
        trail.setGravity(Gravity.CENTER_VERTICAL);
        modeBtn = new Ui.IconButton(c, Glyphs.GRID, pal.text, 21f);
        modeBtn.setContentDescription("Switch layout");
        trail.addView(modeBtn, new LinearLayout.LayoutParams(Util.dp(c, 42), Util.dp(c, 48)));
        View sep = new View(c);
        modeSep = sep;
        sep.setBackgroundColor(pal.night ? 0x33FFFFFF : 0x22000000);
        LinearLayout.LayoutParams sepLp = new LinearLayout.LayoutParams(Util.dp(c, 1), Util.dp(c, 22));
        sepLp.leftMargin = Util.dp(c, 2);
        sepLp.rightMargin = Util.dp(c, 2);
        trail.addView(sep, sepLp);
        moreBtn = new Ui.IconButton(c, Glyphs.MORE, pal.text, 21f);
        moreBtn.setContentDescription("More");
        trail.addView(moreBtn, new LinearLayout.LayoutParams(Util.dp(c, 42), Util.dp(c, 48)));
        FrameLayout.LayoutParams trLp = new FrameLayout.LayoutParams(-2, -2, Gravity.END | Gravity.CENTER_VERTICAL);
        trLp.rightMargin = Util.dp(c, 4);
        fieldBox.addView(trail, trLp);
        header.addView(fieldBox, new LinearLayout.LayoutParams(0, Util.dp(c, 48), 1f));

        chipScroll = new android.widget.HorizontalScrollView(c);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        chips = new LinearLayout(c);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chipScroll.addView(chips, new FrameLayout.LayoutParams(-2, -2));

        FrameLayout body = new FrameLayout(c);
        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        scroll.setClipToPadding(false);
        list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        // a few apps sit in the middle of the room there is, within reach; more than fit scroll as usual
        scroll.setFillViewport(true);
        list.setGravity(Gravity.CENTER_VERTICAL);
        scroll.addView(list, new FrameLayout.LayoutParams(-1, -2));
        body.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        // the bottom dock: chips above the search pill, on frosted glass, over the scrolling apps
        dock = new LinearLayout(c);
        dock.setOrientation(LinearLayout.VERTICAL);
        // Duskfall: a raised navigation surface (14dp corners, #0A0E18: nothing is blurred behind it)
        dock.setBackground(new GlassDrawable(Aurora.GLASS_SOLID, Aurora.EDGE, Util.dpf(c, 1f), Util.dpf(c, Aurora.R_NAV))
                .moonglass(Aurora.GLASS_SOLID, Util.dpf(c, Aurora.INNER_DP)).frosted());
        dock.setPadding(Util.dp(c, 10), Util.dp(c, 10), Util.dp(c, 10), Util.dp(c, 10));
        dock.setClickable(true);
        body.addView(dock, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        dock.addOnLayoutChangeListener(new OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (b - t != ob - ot) post(new Runnable() {
                    @Override
                    public void run() {
                        applyInsets();
                    }
                });
            }
        });
        content.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
        applyLayout();

        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int d) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int d) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                String q = AppEntry.fold(e.toString().trim());
                if (q.equals(query)) return;
                query = q;
                // fast typing redraws once, not once per letter
                removeCallbacks(filterRun);
                postDelayed(filterRun, q.length() == 0 ? 0 : 70);
            }
        });
        field.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent ev) {
                List<AppEntry> r = filtered();
                if (!r.isEmpty()) {
                    hideKeyboard();
                    LauncherApp.I.apps.launch(r.get(0), null);
                    surface.closeDrawer();
                }
                return true;
            }
        });
        modeBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Prefs p = LauncherApp.I.prefs;
                p.setDrawerMode(nextMode(p.drawerMode()));
                Util.tick(v);
                rebuild();
                scroll.scrollTo(0, 0);
                fadeIn();
            }
        });
        moreBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                showMore();
            }
        });
        setVisibility(INVISIBLE);
    }

    private void showMore() {
        final Prefs p = LauncherApp.I.prefs;
        Sheet s = new Sheet(getContext(), "App Drawer");
        final int next = nextMode(p.drawerMode());
        s.row(next == Prefs.DRAWER_ALPHA ? Glyphs.LIST : Glyphs.GRID, "Show as " + MODE_NAMES[next], null, false, new Runnable() {
            @Override
            public void run() {
                p.setDrawerMode(next);
                rebuild();
            }
        });
        int hidden = LauncherApp.I.apps.hiddenApps().size();
        s.row(Glyphs.EYEOFF, "Hidden Apps", hidden == 0 ? "None hidden" : hidden + " hidden", false, new Runnable() {
            @Override
            public void run() {
                act.pushPane(new HiddenAppsPane(getContext()));
            }
        });
        final AppRepo repo = LauncherApp.I.apps;
        if (repo.hasPrivateSpace()) {
            final boolean shown = p.privateShown();
            s.row(shown ? Glyphs.EYEOFF : Glyphs.EYE, shown ? "Hide Private Space" : "Show Private Space",
                    shown ? "Remove it from the drawer" : "Show it at the end of the drawer", false, new Runnable() {
                @Override
                public void run() {
                    // hiding also locks it, so it isn't left open out of sight
                    if (shown && !repo.privateLocked()) repo.setPrivateLocked(true);
                    p.setPrivateShown(!shown);
                    rebuild();
                }
            });
        }
        s.row(Glyphs.SLIDERS, "Launcher Settings", null, false, new Runnable() {
            @Override
            public void run() {
                act.openSettings();
            }
        });
        s.show();
    }

    // ---------------------------------------------------------------- lifecycle

    public void setProgress(float p) {
        progress = p;
        dim.setAlpha(p);
        float a = Util.clamp(p * 1.25f, 0f, 1f);
        content.setAlpha(a);
        float ty = (1f - p) * Util.dpf(getContext(), 90f);
        content.setTranslationY(ty);
        setVisibility(p <= 0.001f ? INVISIBLE : VISIBLE);
        wave(p);
    }

    private boolean waved;

    /** Rows rise in a short wave as the drawer opens: the lower a row sits, the further it trails. */
    private void wave(float p) {
        float e = 1f - Util.clamp(p, 0f, 1f);
        if (!LauncherApp.I.prefs.drawerWave() || e < 0.004f || !android.animation.ValueAnimator.areAnimatorsEnabled()) e = 0f;
        if (e == 0f && !waved) return;
        waved = e > 0f;
        int h = scroll.getHeight();
        if (h <= 0) return;
        int sy = scroll.getScrollY();
        float shift = Util.dpf(getContext(), 56f) * e * e;
        for (int i = 0; i < list.getChildCount(); i++) {
            View ch = list.getChildAt(i);
            if (ch instanceof Ui.FlowGrid) {
                android.view.ViewGroup g = (android.view.ViewGroup) ch;
                for (int k = 0; k < g.getChildCount(); k++) {
                    View v = g.getChildAt(k);
                    float rel = Util.clamp((ch.getTop() + v.getTop() - sy) / (float) h, 0f, 1f);
                    v.setTranslationY(rel * shift);
                }
            } else {
                float rel = Util.clamp((ch.getTop() - sy) / (float) h, 0f, 1f);
                ch.setTranslationY(rel * shift);
            }
        }
    }

    public void onOpening() {
        if (dirty) rebuild();
        scroll.scrollTo(0, 0);
    }

    public void onOpened() {
        Haptics.drawerTop(this);
    }

    public void onClosed() {
        // only our own keyboard: search may have just opened its own
        if (field.hasFocus()) hideKeyboard();
        if (field.getText().length() > 0) field.setText("");
        field.clearFocus();
        scroll.scrollTo(0, 0);
        if (chipCat != -1) {
            chipCat = -1;
            dirty = true;
            removeCallbacks(lazyRebuild);
            postDelayed(lazyRebuild, 600);
        }
        chipScroll.scrollTo(0, 0);
    }

    public boolean hasQuery() {
        return field.hasFocus() || field.getText().length() > 0;
    }

    /** The launcher went to the background: a finished search should not greet you on return. */
    public void onLeave() {
        if (field.getText().length() > 0) {
            field.setText("");
            field.clearFocus();
            hideKeyboard();
        }
    }

    public boolean onBack() {
        if (field.hasFocus() || field.getText().length() > 0) {
            hideKeyboard();
            field.setText("");
            field.clearFocus();
            return true;
        }
        return false;
    }

    public boolean atTop() {
        return scroll.getScrollY() <= 0;
    }

    public void hideKeyboard() {
        InputMethodManager im = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(field.getWindowToken(), 0);
    }

    @Override
    public void onInsets(int top, int bottom, int left, int right, int ime) {
        insTop = top;
        insBottom = bottom;
        insLeft = left;
        insRight = right;
        insIme = ime;
        applyInsets();
    }

    /** Puts search and the chips at the top, or in the glass dock at the bottom (a setting). */
    public void applyLayout() {
        bottomBar = LauncherApp.I.prefs.drawerSearchBottom();
        Context c = getContext();
        if (header.getParent() != null) ((android.view.ViewGroup) header.getParent()).removeView(header);
        if (chipScroll.getParent() != null) ((android.view.ViewGroup) chipScroll.getParent()).removeView(chipScroll);
        if (bottomBar) {
            chips.setPadding(Util.dp(c, 2), 0, Util.dp(c, 2), Util.dp(c, 8));
            header.setPadding(0, 0, 0, 0);
            dock.addView(chipScroll, new LinearLayout.LayoutParams(-1, -2));
            dock.addView(header, new LinearLayout.LayoutParams(-1, -2));
            dock.setVisibility(VISIBLE);
        } else {
            chips.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 2), Util.dp(c, Aurora.PAD_DP - 8), Util.dp(c, 6));
            header.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 8), Util.dp(c, Aurora.PAD_DP), Util.dp(c, 8));
            content.addView(header, 0, new LinearLayout.LayoutParams(-1, -2));
            content.addView(chipScroll, 1, new LinearLayout.LayoutParams(-1, -2));
            dock.setVisibility(GONE);
        }
        dirty = true;
        if (progress > 0.001f) rebuild();
        applyInsets();
    }

    /** Height of what sits at the bottom of the open drawer, above the inset (the search bar, if it is there). */
    int bottomBarHeight() {
        return bottomBar ? dock.getHeight() + Util.dp(getContext(), 14) : Util.dp(getContext(), 16);
    }

    private void applyInsets() {
        Context c = getContext();
        content.setPadding(insLeft, insTop, insRight, 0);
        int under = Math.max(insBottom, insIme);
        if (bottomBar) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) dock.getLayoutParams();
            // the same place as the dock on Home: 20dp in from the sides, 14dp up
            int m = Util.dp(c, Aurora.PAD_DP), bm = under + Util.dp(c, 14);
            if (lp.leftMargin != m || lp.bottomMargin != bm) {
                lp.leftMargin = m;
                lp.rightMargin = m;
                lp.bottomMargin = bm;
                dock.setLayoutParams(lp);
            }
            // the last row can scroll clear of the dock
            int pb = dock.getHeight() + bm + Util.dp(c, 14);
            if (scroll.getPaddingBottom() != pb || scroll.getPaddingTop() != Util.dp(c, 10)) scroll.setPadding(0, Util.dp(c, 10), 0, pb);
        } else {
            scroll.setPadding(0, 0, 0, under + Util.dp(c, 24));
        }
    }

    private final Runnable filterRun = new Runnable() {
        @Override
        public void run() {
            rebuild();
            scroll.scrollTo(0, 0);
        }
    };

    /** Icon views are reused between rebuilds (filtering, switching category); cleared when apps change. */
    private final java.util.Map<AppEntry, AppIconView> iconCache = new java.util.HashMap<AppEntry, AppIconView>();

    private final Runnable lazyRebuild = new Runnable() {
        @Override
        public void run() {
            if (dirty && progress <= 0.001f) rebuild();
        }
    };

    public void reload() {
        dirty = true;
        iconCache.clear();
        if (progress > 0.001f) {
            rebuild();
        } else {
            // build ahead of time while closed, so the swipe up never waits on it
            removeCallbacks(lazyRebuild);
            postDelayed(lazyRebuild, 600);
        }
    }

    // ---------------------------------------------------------------- content

    private List<AppEntry> filtered() {
        // hidden apps stay out of the list, but searching by name still finds them
        if (query.length() == 0) return LauncherApp.I.apps.visible();
        List<AppEntry> all = LauncherApp.I.apps.all();
        // best tier first; within a tier, keep alphabetical order
        List<List<AppEntry>> tiers = new ArrayList<List<AppEntry>>();
        for (int i = 0; i <= 5; i++) tiers.add(new ArrayList<AppEntry>());
        for (AppEntry e : all) {
            int m = e.match(query);
            if (m > 0) tiers.get(m).add(e);
        }
        List<AppEntry> out = new ArrayList<AppEntry>();
        for (int i = 5; i >= 1; i--) out.addAll(tiers.get(i));
        return out;
    }

    private View everywhereButton() {
        Context c = getContext();
        final String q = field.getText().toString().trim();
        LinearLayout r = Rows.row(c, pal, Glyphs.SEARCH, "Search everywhere for “" + q + "”", "Messages, settings, files and the web", false);
        r.setBackground(Gfx.glassCard(c, pal, Aurora.R_CARD));
        Ui.pressable(r);
        r.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                field.clearFocus();
                surface.closeDrawer();
                surface.openSearchWith(q);
            }
        });
        return r;
    }

    private LinearLayout.LayoutParams everywhereLp() {
        LinearLayout.LayoutParams lp = cardLp();
        lp.topMargin = Util.dp(getContext(), 14);
        return lp;
    }

    /** Crossfades the list after a layout or category change. */
    private void fadeIn() {
        list.setAlpha(0f);
        list.setTranslationY(Util.dpf(getContext(), 8f));
        list.animate().alpha(1f).translationY(0f).setDuration(200)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
    }

    private AppIconView iconFor(final AppEntry e) {
        AppIconView cached = iconCache.get(e);
        if (cached != null) {
            if (cached.getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) cached.getParent()).removeView(cached);
            cached.setTranslationY(0f);
            return cached;
        }
        final AppIconView v = new AppIconView(getContext());
        v.setShine(true);
        iconCache.put(e, v);
        v.bind(e, true);
        v.setLabelStyle(pal.text, pal.night);
        v.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                hideKeyboard();
                LauncherApp.I.apps.launch(e, v);
            }
        });
        v.setOnLongClickListener(new Ui.LongPress() {
            @Override
            public boolean onLongClick(View view) {
                Util.longPress(view);
                hideKeyboard();
                surface.showMenu(v, surface.appEntries(e, v, false, true));
                return true;
            }
        });
        return v;
    }

    /** The drawer's icons are drawn a little smaller than Home's (5.0). */
    static final float ICON_SCALE = 0.88f;
    /** The chip that shows your hidden apps. */
    private static final int HIDDEN_CHIP = -2;
    /** Names of the layouts, by Prefs.DRAWER_*. */
    static final String[] MODE_NAMES = {"Groups", "A–Z", "Chips"};

    /** The next layout for the drawer's switch: Chips, Groups (when categories are on), A–Z. */
    private static int nextMode(int m) {
        boolean cats = LauncherApp.I.prefs.drawerCategories();
        if (m == Prefs.DRAWER_CHIPS) return cats ? Prefs.DRAWER_CATEGORIES : Prefs.DRAWER_ALPHA;
        if (m == Prefs.DRAWER_CATEGORIES) return Prefs.DRAWER_ALPHA;
        return Prefs.DRAWER_CHIPS;
    }

    private Ui.FlowGrid grid(List<AppEntry> apps) {
        Context c = getContext();
        int size = Math.round(LauncherApp.I.prefs.iconSizeDp() * ICON_SCALE);
        Ui.FlowGrid g = new Ui.FlowGrid(c, LauncherApp.I.prefs.drawerColumns(), Util.dp(c, size + 34));
        for (AppEntry e : apps) {
            AppIconView v = iconFor(e);
            v.setArtScale(ICON_SCALE);
            g.addView(v);
        }
        return g;
    }

    private void rebuild() {
        dirty = false;
        Context c = getContext();
        list.removeAllViews();
        List<AppEntry> apps = filtered();
        // Groups needs categories; without them it shows as Chips (All and Hidden Apps)
        boolean cats = LauncherApp.I.prefs.drawerCategories();
        int mode = LauncherApp.I.prefs.drawerMode();
        if (!cats && mode == Prefs.DRAWER_CATEGORIES) mode = Prefs.DRAWER_CHIPS;
        // the layout is chosen in Settings (and the drawer's menu); the bar stays quiet
        modeBtn.setVisibility(GONE);
        if (modeSep != null) modeSep.setVisibility(GONE);
        if ((!cats && chipCat >= 0) || mode == Prefs.DRAWER_ALPHA) chipCat = -1;
        boolean searching = query.length() > 0;
        // search results stay at the top, so they don't move about as you type
        list.setGravity(searching ? Gravity.TOP : Gravity.CENTER_VERTICAL);
        if (apps.isEmpty()) {
            chipScroll.setVisibility(GONE);
            TextView t = Ui.text(c, searching ? "No apps match “" + field.getText().toString().trim() + "”" : "No apps", 15f, pal.text2, null);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Util.dp(c, 48), 0, 0);
            list.addView(t, new LinearLayout.LayoutParams(-1, -2));
            if (searching) list.addView(everywhereButton(), everywhereLp());
            return;
        }
        buildChips(apps, searching);
        if (searching) {
            list.addView(card(null, apps), cardLp());
            list.addView(everywhereButton(), everywhereLp());
            return;
        }
        // a chip's apps float like All's, with no card behind them (5.2.1; the private space keeps its card)
        if (chipCat == HIDDEN_CHIP) {
            list.addView(grid(LauncherApp.I.apps.hiddenApps()), gridLp());
            return;
        }
        if (chipCat >= 0) {
            List<AppEntry> sub = new ArrayList<AppEntry>();
            for (AppEntry e : apps) if (e.category == chipCat) sub.add(e);
            list.addView(grid(sub), gridLp());
            return;
        }
        if (mode == Prefs.DRAWER_CATEGORIES) {
            for (int cat = 0; cat < Categories.NAMES.length; cat++) {
                List<AppEntry> sub = new ArrayList<AppEntry>();
                for (AppEntry e : apps) if (e.category == cat) sub.add(e);
                if (sub.isEmpty()) continue;
                list.addView(card(Categories.NAMES[cat], sub), cardLp());
            }
        } else {
            list.addView(grid(apps), gridLp());
        }
        if (LauncherApp.I.apps.showPrivateSpace()) {
            final View pc = privateCard();
            list.addView(pc, cardLp());
            int now = LauncherApp.I.apps.privateLocked() ? 0 : 1;
            if (privState == 0 && now == 1 && progress > 0.5f) {
                // just unlocked with the drawer open: the space sits at the very end, mostly below
                // the fold, so bring its apps up into view
                scroll.post(new Runnable() {
                    @Override
                    public void run() {
                        int y = pc.getTop() - Util.dp(getContext(), 10);
                        if (y > scroll.getScrollY()) scroll.smoothScrollTo(0, y);
                    }
                });
            }
            privState = now;
        }
    }

    /** The private space's state when the list was last built: -1 not shown, 0 locked, 1 open. */
    private int privState = -1;

    /** The private space: its apps when unlocked, and a button to lock or unlock it. */
    private View privateCard() {
        final Context c = getContext();
        final AppRepo r = LauncherApp.I.apps;
        final boolean locked = r.privateLocked();
        // folded: just the header, apps hidden but the space still unlocked
        final boolean min = !locked && LauncherApp.I.prefs.privateMin();
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Gfx.glassCard(c, pal, Aurora.R_CARD));
        card.setPadding(Util.dp(c, 4), Util.dp(c, 4), Util.dp(c, 4), Util.dp(c, 6));
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Util.dp(c, 14), Util.dp(c, 8), Util.dp(c, 8), Util.dp(c, locked || min ? 4 : 2));
        Ui.IconButton g = new Ui.IconButton(c, Glyphs.EYEOFF, pal.text2, 16f);
        g.setClickable(false);
        head.addView(g, new LinearLayout.LayoutParams(Util.dp(c, 20), Util.dp(c, 20)));
        int count = locked ? 0 : r.privateApps().size();
        TextView t = Ui.text(c, locked ? "Private · Locked" : min && count > 0 ? "Private · " + count : "Private",
                15f, pal.text, Ui.semibold());
        // alone on its side of the row, it shrinks rather than touch the button
        if (locked) Ui.oneLine(t);
        LinearLayout.LayoutParams tl = locked ? new LinearLayout.LayoutParams(0, -2, 1f) : new LinearLayout.LayoutParams(-2, -2);
        tl.leftMargin = Util.dp(c, 8);
        head.addView(t, tl);
        if (!locked) {
            // tap the header to fold the space down or open it again
            Ui.IconButton chev = new Ui.IconButton(c, Glyphs.CHEVRON, pal.text3, 14f);
            chev.setClickable(false);
            chev.setRotation(min ? 0f : 90f);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(Util.dp(c, 16), Util.dp(c, 20));
            cl.leftMargin = Util.dp(c, 6);
            head.addView(chev, cl);
            head.setContentDescription(min ? "Private, minimized. Tap to show apps" : "Private. Tap to minimize");
            Ui.pressable(head);
            head.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    Util.tick(v);
                    LauncherApp.I.prefs.setPrivateMin(!min);
                    rebuild();
                }
            });
        }
        if (!locked) head.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView btn = Ui.text(c, locked ? "Unlock" : "Lock", 13.5f, locked ? pal.onAccent : pal.text, Ui.medium());
        btn.setPadding(Util.dp(c, 18), Util.dp(c, 7), Util.dp(c, 18), Util.dp(c, 7));
        btn.setMinHeight(Util.dp(c, 44));
        btn.setGravity(Gravity.CENTER);
        // Duskfall: 12dp corners like every button and chip; the main one filled, the quiet one white 6%
        btn.setBackground(locked ? Gfx.round(pal.accent, Util.dpf(c, Aurora.R_BTN)) : Aurora.chipOff(c));
        Ui.pressable(btn);
        btn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.tick(v);
                if (!r.setPrivateLocked(!locked)) {
                    Util.toast(c, "Android didn’t let Prism " + (locked ? "unlock" : "lock") + " the private space");
                }
            }
        });
        LinearLayout.LayoutParams btl = new LinearLayout.LayoutParams(-2, -2);
        btl.leftMargin = Util.dp(c, 10);
        head.addView(btn, btl);
        card.addView(head, new LinearLayout.LayoutParams(-1, -2));
        if (!locked && !min) {
            List<AppEntry> apps = r.privateApps();
            if (apps.isEmpty()) {
                TextView e = Ui.text(c, "No apps in your private space yet", 14f, pal.text2, null);
                e.setPadding(Util.dp(c, 14), Util.dp(c, 6), Util.dp(c, 14), Util.dp(c, 10));
                card.addView(e, new LinearLayout.LayoutParams(-1, -2));
            } else {
                card.addView(grid(apps), new LinearLayout.LayoutParams(-1, -2));
            }
        }
        return card;
    }

    private void buildChips(List<AppEntry> apps, boolean searching) {
        Context c = getContext();
        chips.removeAllViews();
        boolean cats = LauncherApp.I.prefs.drawerCategories();
        int hidden = LauncherApp.I.apps.hiddenApps().size();
        if (hidden == 0 && chipCat == HIDDEN_CHIP) chipCat = -1;
        // A–Z has no chips; Chips and Groups show All, each category (when on) and Hidden Apps
        boolean show = !searching && LauncherApp.I.prefs.drawerMode() != Prefs.DRAWER_ALPHA && (cats || hidden > 0);
        chipScroll.setVisibility(show ? VISIBLE : GONE);
        if (!show) {
            if (chipCat == HIDDEN_CHIP) chipCat = -1;
            return;
        }
        boolean[] has = new boolean[Categories.NAMES.length];
        for (AppEntry e : apps) if (e.category >= 0 && e.category < has.length) has[e.category] = true;
        if (chipCat >= 0 && !has[chipCat]) chipCat = -1;
        addChip("All", -1);
        if (cats) for (int i = 0; i < has.length; i++) if (has[i]) addChip(Categories.NAMES[i], i);
        if (hidden > 0) addChip("Hidden Apps", HIDDEN_CHIP);
    }

    private void addChip(String label, final int cat) {
        Context c = getContext();
        boolean sel = chipCat == cat;
        TextView t = Ui.text(c, label, bottomBar ? 14.5f : 13.5f, sel ? (pal.night ? Aurora.INK : pal.onAccent) : pal.text,
                sel ? Fonts.bai(600) : Fonts.bai(500));
        t.setPadding(Util.dp(c, bottomBar ? 18 : 14), Util.dp(c, bottomBar ? 9 : 7), Util.dp(c, bottomBar ? 18 : 14), Util.dp(c, bottomBar ? 9 : 7));
        // Duskfall chips: 12dp corners, a quiet white-6% fill; the chosen one carries the gradient
        if (sel) t.setBackground(selectedChip(c));
        else t.setBackground(Aurora.chipOff(c));
        t.setMinHeight(Util.dp(c, 44));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setSelected(sel);
        Ui.pressable(t);
        t.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (chipCat == cat) return;
                Util.tick(v);
                Moon.spark(v, v.getHeight() / 2f);
                chipCat = cat;
                rebuild();
                scroll.scrollTo(0, 0);
                fadeIn();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = Util.dp(c, 8);
        chips.addView(t, lp);
    }

    /** The selected chip: the glyph gradient (accent into its second hue) when that's on. */
    private android.graphics.drawable.Drawable selectedChip(Context c) {
        // Duskfall: the current chip carries the gradient, an active marker
        return Aurora.thickDrawable(Util.dpf(c, Aurora.R_BTN));
    }

    /** Where a grid of floating icons (no card) sits in the list. */
    private LinearLayout.LayoutParams gridLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.leftMargin = Util.dp(getContext(), 6);
        lp.rightMargin = Util.dp(getContext(), 6);
        lp.topMargin = Util.dp(getContext(), 6);
        return lp;
    }

    private LinearLayout.LayoutParams cardLp() {
        Context c = getContext();
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.leftMargin = Util.dp(c, Aurora.PAD_DP);
        lp.rightMargin = Util.dp(c, Aurora.PAD_DP);
        lp.topMargin = Util.dp(c, 7);
        lp.bottomMargin = Util.dp(c, 7);
        return lp;
    }

    private View card(String title, List<AppEntry> apps) {
        Context c = getContext();
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Gfx.glassCard(c, pal, Aurora.R_CARD));
        card.setPadding(Util.dp(c, 4), Util.dp(c, 4), Util.dp(c, 4), Util.dp(c, 6));
        if (title != null) {
            TextView t = Ui.text(c, title, 15f, pal.text, pal.night ? Fonts.bai(600) : Ui.semibold());
            t.setPadding(Util.dp(c, 14), Util.dp(c, 12), Util.dp(c, 14), Util.dp(c, 2));
            Rows.heading(t);
            card.addView(t, new LinearLayout.LayoutParams(-1, -2));
        }
        card.addView(grid(apps), new LinearLayout.LayoutParams(-1, -2));
        return card;
    }

    void resumeAurora() {
        Gfx.resume(dim);
    }
}
