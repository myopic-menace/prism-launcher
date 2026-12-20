package app.personal.launcher;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Launcher settings. */
public class SettingsView extends ListPane {
    private static final String[] STYLE_NAMES = {"Original", "Material You", "Glass"};

    private final LinearLayout[] styleCards = new LinearLayout[3];

    /**
     * The page this view shows. In the Aurora look Settings is a set of tiles, and each tile opens
     * its own page (one of {@link #PAGES}) with that part's settings; null is the tile page.
     * Otherwise (light mode) everything is on one page and this is null.
     */
    final String page;

    public SettingsView(Context c) {
        this(c, null);
    }

    public SettingsView(Context c, String page) {
        super(c, page == null ? "Settings" : page);
        this.page = page;
        build();
    }

    /** Whether this view shows the named part of Settings. */
    private boolean shows(String name) {
        if (!pal.disc) return true;
        return name.equals(page);
    }

    /** The page that holds the setting with this title, or null when none does. */
    static String pageOf(Context c, String title) {
        for (String[] pg : PAGES) {
            SettingsView v = new SettingsView(c, pg[0]);
            if (findText(v.body, title) != null) return pg[0];
        }
        return null;
    }

    private TextView dtVal;

    private static LinearLayout segRow(Context c, String label, String[] opts, int sel, Rows.Choice ch) {
        Pal pal = HomeActivity.I.panePal;
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(Util.dp(c, 16), Util.dp(c, 12), Util.dp(c, 16), Util.dp(c, 12));
        r.addView(Ui.text(c, label, 16f, pal.text, Ui.medium()));
        Rows.Segmented sg = new Rows.Segmented(c, pal, opts, sel, ch);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Util.dp(c, 34));
        lp.topMargin = Util.dp(c, 10);
        r.addView(sg, lp);
        return r;
    }

    private String doubleTapSummary() {
        String v = LauncherApp.I.prefs.doubleTap();
        if ("off".equals(v)) return "Off";
        if ("assist".equals(v)) return "System assistant";
        if (v.startsWith("app:")) {
            String rest = v.substring(4);
            int bar = rest.lastIndexOf('|');
            if (bar > 0) {
                try {
                    AppEntry e = LauncherApp.I.apps.find(rest.substring(0, bar), null, Long.parseLong(rest.substring(bar + 1)));
                    if (e != null) return e.label;
                } catch (NumberFormatException ignored) {
                }
            }
            return "App missing";
        }
        return "Automatic";
    }

    private TextView packVal;

    /** Installed icon packs, looked up once per visit (it asks the system about several kinds of app). */
    private List<Customize.Pack> packs;

    private List<Customize.Pack> packs() {
        if (packs == null) packs = Customize.packs(getContext());
        return packs;
    }

    private String packSummary() {
        String p = Customize.pack();
        if (p == null || p.length() == 0) return "None";
        for (Customize.Pack k : packs()) if (k.pkg.equals(p)) return k.label;
        return "None";
    }

    private void showPacks() {
        final Context c = getContext();
        Sheet s = new Sheet(c, "Icon pack");
        s.row(Glyphs.CLOSE, "None", "Use the style chosen above", false, new Runnable() {
            @Override
            public void run() {
                Customize.setPack(null);
                packVal.setText(packSummary());
                CustomizeSheet.applyAll();
            }
        });
        for (final Customize.Pack k : packs()) {
            s.row(Glyphs.WIDGETS, k.label, null, false, new Runnable() {
                @Override
                public void run() {
                    Customize.setPack(k.pkg);
                    packVal.setText(packSummary());
                    CustomizeSheet.applyAll();
                }
            });
        }
        if (packs().isEmpty()) {
            s.add(Rows.footer(c, pal, "No icon packs found. Install one (Lawnicons, Delta, Whicons…) and it will appear here. "
                    + "Apps a pack doesn't cover keep the normal style."));
        }
        s.show();
    }

    private void showDoubleTap() {
        final Context c = getContext();
        final Prefs p = LauncherApp.I.prefs;
        Sheet s = new Sheet(c, "Double-tap Home");
        s.row(Glyphs.SEARCH, "Automatic", "Claude if installed, otherwise the system assistant", false, new Runnable() {
            @Override
            public void run() {
                p.setDoubleTap("auto");
                dtVal.setText(doubleTapSummary());
            }
        });
        s.row(Glyphs.SEARCH, "System assistant", "Whatever assistant Android has set", false, new Runnable() {
            @Override
            public void run() {
                p.setDoubleTap("assist");
                dtVal.setText(doubleTapSummary());
            }
        });
        s.row(Glyphs.OPEN, "Choose an app…", null, false, new Runnable() {
            @Override
            public void run() {
                HomeActivity.I.pushPane(new AppPickerPane(c, "Double-tap opens", new AppPickerPane.Picked() {
                    @Override
                    public void onPicked(AppEntry e) {
                        p.setDoubleTap("app:" + e.pkg + "|" + e.serial);
                        dtVal.setText(doubleTapSummary());
                    }
                }));
            }
        });
        s.row(Glyphs.CLOSE, "Off", null, false, new Runnable() {
            @Override
            public void run() {
                p.setDoubleTap("off");
                dtVal.setText(doubleTapSummary());
            }
        });
        s.show();
    }

    private HomeSurface surface() {
        return HomeActivity.I.surface;
    }

    private final java.util.HashMap<String, View> sections = new java.util.HashMap<>();

    private View section(Context c, String name) {
        // on its own page the page title already names the part
        View h = page != null && page.equals(name) ? Rows.pad(c, 4) : Rows.sectionHeader(c, pal, name);
        sections.put(name, h);
        return h;
    }

    static final String[][] PAGES = {
                {"Icons", "Style, tiles and glyphs"},
                {"Home screen", "Grid, dock and pages"},
                {"App drawer", "Categories and hidden apps"},
                {"Search", "Commands and sources"},
                {"Quick Note", "Tiles, shade and targets"},
                {"Feed", "Sources and reading"},
                {"Motion", "Animation and glow"},
                {"General", "Behaviour and backup"}
    };
    private static final int[] PAGE_GLYPHS = {Glyphs.WALLPAPER, Glyphs.GRID, Glyphs.LIST, Glyphs.SEARCH, Glyphs.NOTE, Glyphs.RSS, Glyphs.BOLT, Glyphs.SLIDERS};

    /**
     * The Aurora Settings home: two columns of tiles (glyph, name, a line on what is inside), each
     * opening its page. Open style: no boxes, just the teal glyph and text on the backdrop.
     */
    private View pageTiles(final Context c) {
        LinearLayout grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(Util.dp(c, 16), Util.dp(c, 4), Util.dp(c, 16), Util.dp(c, 4));
        if (pal.disc) grid.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 4), Util.dp(c, Aurora.PAD_DP), Util.dp(c, 8));
        LinearLayout row = null;
        for (int i = 0; i < PAGES.length; i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
                if (i > 0) rl.topMargin = Util.dp(c, 10);
                grid.addView(row, rl);
            }
            final String name = PAGES[i][0];
            LinearLayout t = new LinearLayout(c);
            t.setOrientation(LinearLayout.VERTICAL);
            t.setPadding(Util.dp(c, 14), Util.dp(c, 14), Util.dp(c, 14), Util.dp(c, 15));
            if (pal.disc) {
                // Moonglass (Settings A): a glass tile with the icon and the name, nothing else
                t.setPadding(Util.dp(c, 16), Util.dp(c, 16), Util.dp(c, 12), Util.dp(c, 16));
                t.setBackground(Aurora.glass(c, Aurora.R_CARD));
                t.addView(new Rows.Tile(c, PAGE_GLYPHS[i], 0, pal.accent), new LinearLayout.LayoutParams(Util.dp(c, 26), Util.dp(c, 26)));
            } else {
                t.setBackground(new GlassDrawable(0xFF1F2B42, pal.cardStroke, Util.dpf(c, 1f), Util.dpf(c, 14f)));
                t.addView(new Rows.Tile(c, PAGE_GLYPHS[i], pal.accentSoft, pal.accent), new LinearLayout.LayoutParams(Util.dp(c, 30), Util.dp(c, 30)));
            }
            TextView n = Ui.text(c, name, 15f, pal.text, pal.disc ? Fonts.bai(600) : Ui.semibold());
            n.setPadding(0, Util.dp(c, pal.disc ? 14 : 9), 0, 0);
            t.addView(n);
            if (!pal.disc) {
                TextView d = Ui.ellipsized(c, PAGES[i][1], 13f, pal.text2, null, 2);
                d.setPadding(0, Util.dp(c, 2), 0, 0);
                t.addView(d);
            } else {
                t.setContentDescription(name + ". " + PAGES[i][1]);
            }
            t.setClickable(true);
            Rows.dim(t);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    HomeActivity.I.pushPane(new SettingsView(c, name));
                }
            });
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -1, 1f);
            if (i % 2 == 1) tl.leftMargin = Util.dp(c, pal.disc ? 12 : 10);
            row.addView(t, tl);
        }
        return grid;
    }

    private void build() {
        final Context c = getContext();
        final Prefs p = LauncherApp.I.prefs;
        final HomeActivity act = HomeActivity.I;

        // ---------------------------------------------------------- Aurora: tiles that open each page
        if (pal.disc && page == null) body.addView(pageTiles(c));

        // ---------------------------------------------------------- icons
        if (shows("Icons")) {
            body.addView(section(c, "Icons"));
            LinearLayout styles = new LinearLayout(c);
            styles.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = 0; i < 3; i++) {
                final int mode = i;
                LinearLayout card = styleCard(mode);
                styleCards[i] = card;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                int edge = pal.disc ? Aurora.PAD_DP : 16;
                lp.leftMargin = Util.dp(c, i == 0 ? edge : 5);
                lp.rightMargin = Util.dp(c, i == 2 ? edge : 5);
                styles.addView(card, lp);
                card.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (p.iconMode() == mode) return;
                        p.setIconMode(mode);
                        Util.tick(v);
                        surface().refreshIcons();
                        for (int k = 0; k < 3; k++) styleCards[k].setBackground(styleBg(k));
                    }
                });
            }
            body.addView(styles, new LinearLayout.LayoutParams(-1, -2));
            body.addView(Rows.footer(c, pal, "Material You tints icons with your wallpaper colours. Glass draws every icon in glass; pick its look in Colours & Gradient."));

            Rows.Group ig = new Rows.Group(c, pal);
            ig.add(new Rows.SwitchRow(c, pal, Glyphs.GRID, "Uniform tiles", "Same tile for every app; icons with their own background lose it", p.uniformIcons(),
                    new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.setUniformIcons(on);
                            surface().refreshIcons();
                            for (int k = 0; k < 3; k++) {
                                if (styleCards[k] != null) styleCards[k].setBackground(styleBg(k));
                            }
                        }
                    }));
            ig.add(new Rows.SwitchRow(c, pal, Glyphs.WALLPAPER, "Tinted glyphs", "Glass style: draw every icon in your accent colour on smoked glass", p.glassTint(),
                    new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.setGlassTint(on);
                            surface().refreshIcons();
                            for (int k = 0; k < 3; k++) {
                                if (styleCards[k] != null) styleCards[k].setBackground(styleBg(k));
                            }
                        }
                    }));
            ig.add(new Rows.SwitchRow(c, pal, Glyphs.WALLPAPER, "Gradient glyphs", "Tinted glyphs blend your accent into a second hue", p.glassGradient(),
                    new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.setGlassGradient(on);
                            surface().refreshIcons();
                            for (int k = 0; k < 3; k++) {
                                if (styleCards[k] != null) styleCards[k].setBackground(styleBg(k));
                            }
                        }
                    }));
            LinearLayout colours = Rows.row(c, pal, Glyphs.WALLPAPER, "Colours & Gradient", "Presets, colours, strength and glow", false);
            Rows.addTrailing(colours, Rows.chevron(c, pal));
            colours.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    act.pushPane(new ColoursPane(c));
                }
            });
            ig.add(colours);
            LinearLayout pk = Rows.row(c, pal, Glyphs.WIDGETS, "Icon pack", null, false);
            packVal = Rows.value(c, pal, packSummary());
            Rows.addTrailing(pk, packVal);
            Rows.addTrailing(pk, Rows.chevron(c, pal));
            pk.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showPacks();
                }
            });
            ig.add(pk);
            badgeRow = Rows.row(c, pal, Glyphs.BELL, "Notification badges", badgeSummary(), false);
            badgeVal = Rows.value(c, pal, badgeStyleName());
            Rows.addTrailing(badgeRow, badgeVal);
            Rows.addTrailing(badgeRow, Rows.chevron(c, pal));
            badgeRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showBadges();
                }
            });
            ig.add(badgeRow);
            ig.add(new Rows.SwitchRow(c, pal, Glyphs.TEXT, "Icon labels", "Show names under icons on Home", p.labels(),
                    new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.setLabels(on);
                            surface().refreshLabels();
                        }
                    }));
            ig.add(Rows.sliderRow(c, pal, "Icon size", 44, 72, p.iconSizeDp(), " dp", new Rows.Slider.Listener() {
                @Override
                public void onValue(int v, boolean user) {
                }

                @Override
                public void onStop(int v) {
                    if (v == p.iconSizeDp()) return;
                    p.setIconSizeDp(v);
                    surface().refreshIcons();
                }
            }), false);
            ig.add(Rows.sliderRow(c, pal, "Label size", 10, 16, p.labelSizeSp(), " sp", new Rows.Slider.Listener() {
                @Override
                public void onValue(int v, boolean user) {
                }

                @Override
                public void onStop(int v) {
                    if (v == p.labelSizeSp()) return;
                    p.setLabelSizeSp(v);
                    surface().refreshIcons();
                }
            }), false);
            body.addView(Rows.pad(c, 12));
            addGroup(ig);
        }

        // ---------------------------------------------------------- home screen
        if (shows("Home screen")) {
            body.addView(section(c, "Home screen"));
            Rows.Group hg = new Rows.Group(c, pal);
            // Moonglass: exactly its three palettes, Selenite first (the default)
            hg.add(segRow(c, "Theme", Aurora.PALETTES, p.palette(), new Rows.Choice() {
                @Override
                public void onChoice(int i) {
                    if (p.palette() == i) return;
                    p.setPalette(i);
                    Aurora.use(i);
                    Tint.changed();
                    HomeActivity.I.recreateInSettings(page, scroll.getScrollY());
                }
            }));
            if (pal.night) {
                hg.add(new Rows.SwitchRow(c, pal, Glyphs.WALLPAPER, "Sky glow", "Glow, stars and orbits behind Settings and Feeds", p.glow(),
                        new Ui.IosSwitch.Listener() {
                            @Override
                            public void onChanged(boolean on) {
                                p.setGlow(on);
                                HomeActivity.I.recreateInSettings(page, scroll.getScrollY());
                            }
                        }));
            }
            // 5.0: the clock is a widget now (Add widget › Clock), so it has no switch here
            hg.add(new Rows.SwitchRow(c, pal, Glyphs.WALLPAPER, "Tilt-reactive glass", "Light moves across glass as you tilt the phone",
                    p.getBool("tilt_glass", true), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.putBool("tilt_glass", on);
                            HomeActivity.I.updateTilt();
                            surface().refreshIconWatch();
                        }
                    }));
            hg.add(new Rows.SwitchRow(c, pal, Glyphs.STACK, "Icon depth", "Glyphs float above the glass and shift as you tilt (with tilt-reactive glass)",
                    p.depth(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.putBool("icon_depth", on);
                            surface().refreshIcons();
                        }
                    }));
            hg.add(new Rows.SwitchRow(c, pal, Glyphs.SEARCH, "Search pill", "A search bar above the dock", p.searchPill(),
                    new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.setSearchPill(on);
                            surface().applyChrome();
                        }
                    }));
            hg.add(segRow(c, "Columns", new String[]{"3", "4", "5", "6"}, p.homeCols() - 3, new Rows.Choice() {
                @Override
                public void onChoice(int i) {
                    p.setHomeCols(i + 3);
                    surface().applyGrid();
                }
            }), false);
            hg.add(segRow(c, "Rows", new String[]{"4", "5", "6", "7", "8"}, p.homeRows() - 4, new Rows.Choice() {
                @Override
                public void onChoice(int i) {
                    p.setHomeRows(i + 4);
                    surface().applyGrid();
                }
            }), false);
            hg.add(new Rows.SwitchRow(c, pal, Glyphs.GRID, "Folders", "Drop one app on another to make a folder", p.folders(),
                    new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.setFolders(on);
                        }
                    }));
            LinearLayout dt = Rows.row(c, pal, Glyphs.SEARCH, "Double-tap Home", null, false);
            dtVal = Rows.value(c, pal, doubleTapSummary());
            Rows.addTrailing(dt, dtVal);
            Rows.addTrailing(dt, Rows.chevron(c, pal));
            dt.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showDoubleTap();
                }
            });
            hg.add(dt);
            addGroup(hg);
            body.addView(Rows.footer(c, pal, "Changing the grid moves anything that no longer fits to the next page. "
                    + "Double-tapping empty space on Home opens your assistant."));
        }

        // ---------------------------------------------------------- drawer
        if (shows("App drawer")) {
            body.addView(section(c, "App drawer"));
            Rows.Group dg = new Rows.Group(c, pal);
            LinearLayout segRow = new LinearLayout(c);
            segRow.setOrientation(LinearLayout.VERTICAL);
            segRow.setPadding(Util.dp(c, 16), Util.dp(c, 12), Util.dp(c, 16), Util.dp(c, 12));
            TextView lbl = Ui.text(c, "Layout", 16f, pal.text, Ui.medium());
            segRow.addView(lbl);
            // Chips first: it is the default (Prefs.DRAWER_*: 2, 0, 1)
            final int[] modes = {Prefs.DRAWER_CHIPS, Prefs.DRAWER_CATEGORIES, Prefs.DRAWER_ALPHA};
            int cur = p.drawerMode() == Prefs.DRAWER_CHIPS ? 0 : p.drawerMode() == Prefs.DRAWER_CATEGORIES ? 1 : 2;
            Rows.Segmented seg = new Rows.Segmented(c, pal, new String[]{"Chips", "Groups", "A–Z"}, cur, new Rows.Choice() {
                @Override
                public void onChoice(int i) {
                    p.setDrawerMode(modes[i]);
                    surface().drawer.reload();
                }
            });
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, Util.dp(c, 34));
            slp.topMargin = Util.dp(c, 10);
            segRow.addView(seg, slp);
            dg.add(segRow, false);
            LinearLayout colRow = new LinearLayout(c);
            colRow.setOrientation(LinearLayout.VERTICAL);
            colRow.setPadding(Util.dp(c, 16), Util.dp(c, 12), Util.dp(c, 16), Util.dp(c, 12));
            colRow.addView(Ui.text(c, "Columns", 16f, pal.text, Ui.medium()));
            Rows.Segmented cols = new Rows.Segmented(c, pal, new String[]{"3", "4", "5", "6"}, p.drawerColumns() - 3, new Rows.Choice() {
                @Override
                public void onChoice(int i) {
                    p.setDrawerColumns(i + 3);
                    surface().drawer.reload();
                }
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, Util.dp(c, 34));
            clp.topMargin = Util.dp(c, 10);
            colRow.addView(cols, clp);
            dg.add(colRow, false);
            dg.add(new Rows.SwitchRow(c, pal, Glyphs.GRID, "Categories", "A chip for each kind of app, and the Groups layout",
                    p.drawerCategories(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.putBool("drawer_categories", on);
                            surface().drawer.reload();
                        }
                    }));
            dg.add(new Rows.SwitchRow(c, pal, Glyphs.SEARCH, "Search at the bottom", "Search and categories sit in a glass bar within thumb reach", p.drawerSearchBottom(),
                    new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.setDrawerSearchBottom(on);
                            surface().drawer.applyLayout();
                        }
                    }));
            LinearLayout hidden = Rows.row(c, pal, Glyphs.EYEOFF, "Hidden apps", hiddenSummary(), false);
            Rows.addTrailing(hidden, Rows.chevron(c, pal));
            hidden.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    act.pushPane(new HiddenAppsPane(c));
                }
            });
            dg.add(hidden);
            hiddenRow = hidden;
            LinearLayout ps = Rows.row(c, pal, Glyphs.EYEOFF, "Private space", LauncherApp.I.apps.privateStatus(), false);
            ps.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!LauncherApp.I.apps.openPrivateSettings(act)) Util.toast(c, LauncherApp.I.apps.privateStatus());
                }
            });
            dg.add(ps);
            addGroup(dg);
        }

        // ---------------------------------------------------------- search
        if (shows("Search")) {
            body.addView(section(c, "Search"));
            Rows.Group sg = new Rows.Group(c, pal);
            final LinearLayout engine = Rows.row(c, pal, Glyphs.SEARCH, "Search engine", null, false);
            final TextView engVal = Rows.value(c, pal, SearchEngines.displayName(SearchEngines.current()));
            Rows.addTrailing(engine, engVal);
            Rows.addTrailing(engine, Rows.chevron(c, pal));
            engine.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showEngines(engVal);
                }
            });
            sg.add(engine);
            sg.add(new Rows.SwitchRow(c, pal, Glyphs.TEXT, "Web suggestions", "Ask the engine for suggestions as you type",
                    p.webSuggestions(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.setWebSuggestions(on);
                        }
                    }));
            addGroup(sg);
            body.addView(Rows.footer(c, pal, "Suggestions are off by default. When on, what you type is sent to the search engine."));
            body.addView(Rows.pad(c, 6));
            Rows.Group src = new Rows.Group(c, pal);
            src.add(new Rows.SwitchRow(c, pal, Glyphs.INFO, "Contacts", null, p.searchContacts(), new Ui.IosSwitch.Listener() {
                @Override
                public void onChanged(boolean on) {
                    p.setSearchContacts(on);
                }
            }));
            src.add(new Rows.SwitchRow(c, pal, Glyphs.PAGE, "Messages", null, p.searchMessages(), new Ui.IosSwitch.Listener() {
                @Override
                public void onChanged(boolean on) {
                    p.setSearchMessages(on);
                }
            }));
            src.add(new Rows.SwitchRow(c, pal, Glyphs.PAGE, "Files", null, p.searchFiles(), new Ui.IosSwitch.Listener() {
                @Override
                public void onChanged(boolean on) {
                    p.setSearchFiles(on);
                }
            }));
            LinearLayout folders = Rows.row(c, pal, Glyphs.LIST, "Folders to search", folderSummary(), false);
            Rows.addTrailing(folders, Rows.chevron(c, pal));
            folders.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showFolders();
                }
            });
            src.add(folders);
            foldersRow = folders;
            addGroup(src);
            body.addView(Rows.footer(c, pal, "Contacts and messages ask for permission the first time you search. "
                    + "Files are only searched in folders you choose."));
        }

        // ---------------------------------------------------------- quick note
        if (shows("Quick Note")) {
            body.addView(section(c, "Quick Note"));
            Rows.Group ng = new Rows.Group(c, pal);
            ng.add(segRow(c, "New lines go to", new String[]{"Top", "Bottom"}, p.noteTop() ? 0 : 1, new Rows.Choice() {
                @Override
                public void onChoice(int i) {
                    p.setNoteTop(i == 0);
                }
            }));
            noteBarRow = new Rows.SwitchRow(c, pal, Glyphs.NOTE, "Note in notifications", "Keeps a Quick note box in the shade: tap Jot and type, in any app", NoteBar.on(c),
                    new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            if (on) act.turnOnNoteBar();
                            else NoteBar.set(c, false);
                        }
                    });
            ng.add(noteBarRow);
            LinearLayout tiles = Rows.row(c, pal, Glyphs.GRID, "Add Quick Settings tiles", "Quick note opens a note box over any app. Note in shade turns the notification on and off.", false);
            tiles.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    addNoteTiles();
                }
            });
            ng.add(tiles);
            addGroup(ng);
            body.addView(Rows.footer(c, pal, "Also: share text to Save to Prism, or choose Add to note after selecting text in any app. "
                    + "Lines go to the note you last wrote in."));
        }

        // ---------------------------------------------------------- feed
        if (shows("Feed")) {
            body.addView(section(c, "Feed"));
            Rows.Group fg = new Rows.Group(c, pal);
            LinearLayout feeds = Rows.row(c, pal, Glyphs.RSS, "Manage feeds", feedSummary(), false);
            Rows.addTrailing(feeds, Rows.chevron(c, pal));
            feeds.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    act.openFeedManager();
                }
            });
            fg.add(feeds);
            feedsRow = feeds;
            fg.add(new Rows.SwitchRow(c, pal, Glyphs.WALLPAPER, "Show images", null, p.feedImages(), new Ui.IosSwitch.Listener() {
                @Override
                public void onChanged(boolean on) {
                    p.setFeedImages(on);
                    LauncherApp.I.feedDb.changed();
                }
            }));
            addGroup(fg);
        }

        // ---------------------------------------------------------- general
        if (shows("Motion")) {
            body.addView(section(c, "Motion"));
            Rows.Group mg = new Rows.Group(c, pal);
            mg.add(new Rows.SwitchRow(c, pal, Glyphs.GRID, "Settle-in", "Home icons ease in when you unlock or come back from an app",
                    p.settleAnim(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.putBool("settle_anim", on);
                        }
                    }));
            mg.add(new Rows.SwitchRow(c, pal, Glyphs.WALLPAPER, "Wallpaper parallax", "The wallpaper drifts as you swipe between pages, if it supports scrolling",
                    p.parallax(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.putBool("wall_parallax", on);
                            surface().updateWallpaperOffset(true);
                        }
                    }));
            mg.add(new Rows.SwitchRow(c, pal, Glyphs.WALLPAPER, "Moving sky", "The moons, comets and twinkling stars behind Settings and the feed, and the glow behind the drawer and search, move slowly; off keeps them still and saves a little battery",
                    p.auroraMotion(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.putBool("aurora_motion", on);
                            if (on) surface().resumeAurora();
                        }
                    }));
            mg.add(new Rows.SwitchRow(c, pal, Glyphs.BOLT, "Charging glow", "A pulse of light rises through the dock when you plug in",
                    p.getBool("charge_glow", true), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.putBool("charge_glow", on);
                        }
                    }));
            mg.add(new Rows.SwitchRow(c, pal, Glyphs.ARROWUP, "Glyph lift", "Opening an app from Home lifts its glyph off the glass first",
                    p.launchLift(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.putBool("launch_lift", on);
                        }
                    }));
            mg.add(new Rows.SwitchRow(c, pal, Glyphs.LIST, "Drawer wave", "Rows rise in a short wave as the app drawer opens",
                    p.drawerWave(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.putBool("drawer_wave", on);
                        }
                    }));
            addGroup(mg);
            body.addView(Rows.footer(c, pal, "Android's own \"Remove animations\" setting turns all of these off."));
        }

        if (shows("General")) {
            body.addView(section(c, "General"));
            Rows.Group gg = new Rows.Group(c, pal);
            gg.add(new Rows.SwitchRow(c, pal, Glyphs.WALLPAPER, "Background blur", "Blur the wallpaper behind the drawer and feed",
                    p.blur(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.setBlur(on);
                            act.applyBlurPref();
                        }
                    }));
            gg.add(new Rows.SwitchRow(c, pal, Glyphs.MOREH, "Haptic feedback", null, p.haptics(), new Ui.IosSwitch.Listener() {
                @Override
                public void onChanged(boolean on) {
                    p.setHaptics(on);
                }
            }));
            LinearLayout el = Rows.row(c, pal, Glyphs.INFO, "Error log", "Crashes are kept here on the phone, to share if something breaks", false);
            Rows.addTrailing(el, Rows.chevron(c, pal));
            el.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    ErrorLog.show(c);
                }
            });
            gg.add(el);
            LinearLayout wp = Rows.row(c, pal, Glyphs.WALLPAPER, "Wallpaper", null, false);
            wp.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    act.openWallpaper();
                }
            });
            gg.add(wp);
            LinearLayout def = Rows.row(c, pal, Glyphs.GRID, "Default home app", "Make Prism your launcher", false);
            def.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    act.startSafely(new Intent(Settings.ACTION_HOME_SETTINGS));
                }
            });
            gg.add(def);
            LinearLayout reset = Rows.row(c, pal, Glyphs.REFRESH, "Reset Home layout", null, true);
            reset.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Prompts.confirm(c, "Reset Home?", "Icons and widgets return to their defaults. Your apps are not affected.",
                            "Reset", new Runnable() {
                                @Override
                                public void run() {
                                    surface().resetHome();
                                }
                            }).show();
                }
            });
            gg.add(reset);
            addGroup(gg);

            body.addView(Rows.sectionHeader(c, pal, "Backup"));
            Rows.Group bg = new Rows.Group(c, pal);
            LinearLayout bk = Rows.row(c, pal, Glyphs.EXPORT, "Back up…", "Settings, Home layout, feeds, saved articles, custom icons", false);
            bk.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("application/json");
                    i.putExtra(Intent.EXTRA_TITLE, "prism-backup.json");
                    HomeActivity.I.startForResult(i, REQ_BACKUP);
                }
            });
            bg.add(bk);
            LinearLayout rs = Rows.row(c, pal, Glyphs.IMPORT, "Restore…", "Replaces current settings and layout", false);
            rs.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("*/*");
                    HomeActivity.I.startForResult(i, REQ_RESTORE);
                }
            });
            bg.add(rs);
            addGroup(bg);
            body.addView(Rows.footer(c, pal, "Widgets keep their place and size. After restoring onto a new install, tap each one on Home to set it up again."));
        }

        if (shows("General")) {
            String ver = "";
            try {
                String vn = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
                if (vn != null) ver = " " + vn;
            } catch (Exception ignored) {
            }
            TextView about = Ui.text(c, "Prism Launcher" + ver, 12.5f, pal.text3, null);
            about.setGravity(Gravity.CENTER);
            about.setPadding(0, Util.dp(c, 26), 0, 0);
            body.addView(about, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private LinearLayout badgeRow;
    private TextView badgeVal;

    private String badgeStyleName() {
        int st = Badges.style();
        return st == Badges.OFF ? "Off" : (st == Badges.DOTS ? "Dots" : "Numbers");
    }

    private String badgeSummary() {
        if (Badges.style() == Badges.OFF) return null;
        return Badges.hasAccess(getContext()) ? null : "Needs notification access. Tap to allow.";
    }

    private void refreshBadgeRow() {
        if (badgeVal != null) badgeVal.setText(badgeStyleName());
        if (badgeRow != null) {
            String sub = badgeSummary();
            Rows.setSub(badgeRow, sub == null ? "" : sub);
            View sv = badgeRow.findViewWithTag("sub");
            if (sv != null) sv.setVisibility(sub == null ? GONE : VISIBLE);
        }
    }

    private void showBadges() {
        final Context c = getContext();
        Sheet s = new Sheet(c, "Notification badges");
        final int cur = Badges.style();
        String[] names = {"Numbers", "Dots", "Off"};
        final int[] vals = {Badges.NUMBERS, Badges.DOTS, Badges.OFF};
        for (int i = 0; i < 3; i++) {
            final int v = vals[i];
            s.row(v == cur ? Glyphs.CHECK : 0, names[i], i == 0 ? "How many notifications are waiting" : (i == 1 ? "Just a dot" : null),
                    false, new Runnable() {
                        @Override
                        public void run() {
                            Badges.setStyle(v);
                            refreshBadgeRow();
                            if (v != Badges.OFF && !Badges.hasAccess(c)) askAccess();
                        }
                    });
        }
        if (cur != Badges.OFF) {
            final boolean red = LauncherApp.I.prefs.badgeRed();
            s.add(Rows.sectionHeader(c, pal, "Colour"));
            s.row(!red ? Glyphs.CHECK : 0, "Accent gradient", "Your glyph colours, with a soft glow", false, new Runnable() {
                @Override
                public void run() {
                    LauncherApp.I.prefs.putBool("badge_red", false);
                    Badges.redraw();
                }
            });
            s.row(red ? Glyphs.CHECK : 0, "Classic red", null, false, new Runnable() {
                @Override
                public void run() {
                    LauncherApp.I.prefs.putBool("badge_red", true);
                    Badges.redraw();
                }
            });
        }
        if (cur != Badges.OFF && !Badges.hasAccess(c)) {
            s.row(Glyphs.BELL, "Allow notification access…", "Prism only counts notifications; it never reads them", false,
                    new Runnable() {
                        @Override
                        public void run() {
                            askAccess();
                        }
                    });
        }
        s.show();
    }

    private void askAccess() {
        Intent i = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS);
        i.putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                new android.content.ComponentName(getContext(), BadgeService.class).flattenToString());
        try {
            HomeActivity.I.startActivity(i);
        } catch (Exception e) {
            HomeActivity.I.startSafely(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        if (v == VISIBLE) refreshBadgeRow();
    }

    private String hiddenSummary() {
        int n = LauncherApp.I.apps.hiddenApps().size();
        return n == 0 ? "None hidden" : n + (n == 1 ? " app" : " apps");
    }

    private String folderSummary() {
        int n = FileIndex.roots().size();
        return n == 0 ? "None chosen" : n + (n == 1 ? " folder" : " folders");
    }

    private String feedSummary() {
        int n = LauncherApp.I.feedDb.feedCount();
        return n == 0 ? "No subscriptions yet" : n + (n == 1 ? " subscription" : " subscriptions");
    }

    private android.graphics.drawable.Drawable styleBg(int mode) {
        Context c = getContext();
        boolean sel = LauncherApp.I.prefs.iconMode() == mode;
        if (pal.disc) {
            // Aurora: open choices; the chosen one gets a teal ring and a faint teal wash, like a lit toggle
            return Gfx.stroked(sel ? pal.accentSoft : 0, sel ? pal.accent : 0x1FFFFFFF,
                    sel ? Util.dpf(c, 1.5f) : Util.dpf(c, 1f), Util.dpf(c, 18f));
        }
        return Gfx.stroked(sel ? pal.accentSoft : pal.card, sel ? pal.accent : pal.cardStroke,
                sel ? Util.dpf(c, 2f) : Util.dpf(c, 0.8f), Util.dpf(c, 18f));
    }

    private LinearLayout styleCard(int mode) {
        Context c = getContext();
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(Util.dp(c, 6), Util.dp(c, 12), Util.dp(c, 6), Util.dp(c, 10));
        card.setBackground(styleBg(mode));
        LinearLayout icons = new LinearLayout(c);
        icons.setOrientation(LinearLayout.HORIZONTAL);
        icons.setGravity(Gravity.CENTER);
        List<AppEntry> apps = LauncherApp.I.apps.visible();
        int shown = 0;
        for (AppEntry e : apps) {
            if (shown >= 2) break;
            Bitmap b = LauncherApp.I.icons.get(e, mode);
            ImageView iv = new ImageView(c);
            iv.setImageBitmap(b);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Util.dp(c, 36), Util.dp(c, 36));
            lp.leftMargin = Util.dp(c, 3);
            lp.rightMargin = Util.dp(c, 3);
            icons.addView(iv, lp);
            shown++;
        }
        card.addView(icons, new LinearLayout.LayoutParams(-2, -2));
        TextView t = Ui.text(c, STYLE_NAMES[mode], 12.5f, pal.text, Ui.medium());
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.topMargin = Util.dp(c, 10);
        card.addView(t, tl);
        card.setClickable(true);
        Ui.pressable(card);
        return card;
    }

    private void showEngines(final TextView value) {
        final Context c = getContext();
        Sheet s = new Sheet(c, "Search engine");
        String cur = LauncherApp.I.prefs.engine();
        for (final SearchEngines.Engine e : SearchEngines.ALL) {
            s.row(e.id.equals(cur) ? Glyphs.CHECK : 0, e.id.equals("custom") ? "Custom…" : e.name,
                    e.id.equals("custom") ? "Use your own address, e.g. a SearXNG instance" : null, false, new Runnable() {
                        @Override
                        public void run() {
                            if (e.id.equals("custom")) {
                                Prompts.text(c, "Custom search", "https://example.com/search?q=%s",
                                        LauncherApp.I.prefs.customEngine(), "Use", new Prompts.TextCallback() {
                                            @Override
                                            public void onText(String t) {
                                                if (t.length() == 0) return;
                                                if (!t.startsWith("http")) t = "https://" + t;
                                                LauncherApp.I.prefs.setCustomEngine(t);
                                                LauncherApp.I.prefs.setEngine("custom");
                                                value.setText(SearchEngines.displayName(SearchEngines.current()));
                                            }
                                        }).show();
                            } else {
                                LauncherApp.I.prefs.setEngine(e.id);
                                value.setText(SearchEngines.displayName(e));
                            }
                        }
                    });
        }
        s.show();
    }

    private void showFolders() {
        final Context c = getContext();
        Sheet s = new Sheet(c, "Folders to search");
        for (final String r : FileIndex.roots()) {
            s.row(Glyphs.TRASH, FileIndex.label(r), "Tap to stop searching this folder", true, new Runnable() {
                @Override
                public void run() {
                    FileIndex.removeRoot(c, r);
                }
            });
        }
        s.row(Glyphs.PLUS, "Add Folder…", "Downloads, Documents, anywhere", false, new Runnable() {
            @Override
            public void run() {
                HomeActivity.I.pickFolder();
            }
        });
        s.show();
    }

    static final int REQ_BACKUP = 301, REQ_RESTORE = 302;

    @Override
    public boolean onResult(final int req, int res, final Intent data) {
        if (req != REQ_BACKUP && req != REQ_RESTORE) return false;
        if (res != android.app.Activity.RESULT_OK || data == null || data.getData() == null) return true;
        final android.net.Uri uri = data.getData();
        final Context app = getContext().getApplicationContext();
        Notes.flush();
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                String msg;
                boolean restored = false;
                try {
                    if (req == REQ_BACKUP) {
                        byte[] bytes = Backup.build(app).toString().getBytes("UTF-8");
                        java.io.OutputStream out = app.getContentResolver().openOutputStream(uri, "wt");
                        try {
                            out.write(bytes);
                        } finally {
                            if (out != null) out.close();
                        }
                        msg = "Backup saved";
                    } else {
                        java.io.InputStream in = app.getContentResolver().openInputStream(uri);
                        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                        try {
                            byte[] buf = new byte[16384];
                            int n;
                            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                        } finally {
                            if (in != null) in.close();
                        }
                        String failed = Backup.restore(app, new org.json.JSONObject(new String(bo.toByteArray(), "UTF-8")));
                        msg = failed == null ? "Restored" : "Restored, except " + failed;
                        restored = true;
                    }
                } catch (Exception e) {
                    HomeModel.frozen = false;
                    msg = "That didn’t work: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
                }
                final String m = msg;
                final boolean re = restored;
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        Util.toast(app, m);
                        if (re && HomeActivity.I != null) HomeActivity.I.recreate();
                    }
                });
            }
        });
        return true;
    }

    /** A setting to scroll to and highlight once the pane is open (from search). */
    String pendingFocus;
    /** Scroll position to return to after the activity is recreated from Settings (theme, Glow). */
    int restoreScrollY = -1;
    private View hiddenRow, foldersRow, feedsRow;
    private Rows.SwitchRow noteBarRow;

    @Override
    public void onShown() {
        super.onShown();
        if (pendingFocus != null) {
            focusOn(pendingFocus);
            pendingFocus = null;
        }
        if (restoreScrollY >= 0) {
            final int y = restoreScrollY;
            restoreScrollY = -1;
            scroll.post(new Runnable() {
                @Override
                public void run() {
                    scroll.scrollTo(0, y);
                }
            });
        }
    }

    /** Back from a sub-page (Hidden apps, Folders, Feeds): refresh the counts it may have changed. */
    @Override
    public void onUncovered() {
        setSub(hiddenRow, hiddenSummary());
        setSub(foldersRow, folderSummary());
        setSub(feedsRow, feedSummary());
        syncNoteBar();
    }

    @Override
    public void onPermissionResult(int req, String[] perms, int[] results) {
        super.onPermissionResult(req, perms, results);
        syncNoteBar();
    }

    private void syncNoteBar() {
        if (noteBarRow == null || noteBarRow.sw.isChecked() == NoteBar.on(getContext())) return;
        noteBarRow.sw.setChecked(NoteBar.on(getContext()), true);
    }

    private static void setSub(View row, String sub) {
        if (row == null) return;
        View t = row.findViewWithTag("sub");
        if (t instanceof TextView) ((TextView) t).setText(sub);
    }

    /** Asks Android to add the Quick note and Note in shade tiles, one after the other. */
    private void addNoteTiles() {
        final Context c = getContext();
        final android.app.StatusBarManager sbm = c.getSystemService(android.app.StatusBarManager.class);
        if (sbm == null) return;
        final android.graphics.drawable.Icon icon = android.graphics.drawable.Icon.createWithBitmap(NoteBar.glyph());
        final java.util.concurrent.Executor main = c.getMainExecutor();
        try {
            sbm.requestAddTileService(new android.content.ComponentName(c, QuickNoteTile.class), "Quick note", icon, main,
                    new java.util.function.Consumer<Integer>() {
                        @Override
                        public void accept(Integer result) {
                            try {
                                sbm.requestAddTileService(new android.content.ComponentName(c, NoteBarTile.class), "Note in shade", icon, main,
                                        new java.util.function.Consumer<Integer>() {
                                            @Override
                                            public void accept(Integer r2) {
                                            }
                                        });
                            } catch (Exception e) {
                                ErrorLog.record("Adding the Note in shade tile", e);
                            }
                        }
                    });
        } catch (Exception e) {
            ErrorLog.record("Adding the Quick note tile", e);
            Util.toast(c, "Add them from the Quick Settings editor instead");
        }
    }

    /** Scrolls to the row with this title and gives it a brief glow, so you see where it is. */
    void focusOn(String title) {
        final View row = findRow(body, title);
        if (row == null) return;
        int y = 0;
        View v = row;
        while (v != null && v != body) {
            y += v.getTop();
            v = v.getParent() instanceof View ? (View) v.getParent() : null;
        }
        scroll.smoothScrollTo(0, Math.max(0, y - Util.dp(getContext(), 120)));
        final android.graphics.drawable.Drawable old = row.getBackground();
        final android.graphics.drawable.GradientDrawable hl = Gfx.round(Util.withAlpha(pal.accent, 0x00), Util.dpf(getContext(), 12f));
        row.setBackground(hl);
        android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(1400);
        a.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(android.animation.ValueAnimator va) {
                float t = (Float) va.getAnimatedValue();
                hl.setColor(Util.withAlpha(pal.accent, Math.round(0x50 * (float) Math.sin(Math.PI * t))));
            }
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator x) {
                row.setBackground(old);
            }
        });
        a.setStartDelay(250);
        a.start();
    }

    /** The row holding a text equal to the title: the child of its settings group (or of the page). */
    private View findRow(android.view.ViewGroup g, String title) {
        TextView t = findText(g, title);
        if (t == null) return null;
        View v = t;
        while (v.getParent() instanceof View && v.getParent() != body && !(v.getParent() instanceof Rows.Group)) {
            v = (View) v.getParent();
        }
        return v;
    }

    static TextView findText(android.view.ViewGroup g, String title) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (c instanceof TextView && title.equalsIgnoreCase(String.valueOf(((TextView) c).getText()))) return (TextView) c;
            if (c instanceof android.view.ViewGroup) {
                TextView r = findText((android.view.ViewGroup) c, title);
                if (r != null) return r;
            }
        }
        return null;
    }
}
