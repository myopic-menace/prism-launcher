package app.personal.launcher;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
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
                {"Search", "What it finds, and where"},
                {"Quick Note", "Jot from any app"},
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
        grid.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 4), Util.dp(c, Aurora.PAD_DP), Util.dp(c, 8));
        LinearLayout row = null;
        for (int i = 0; i < PAGES.length; i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
                if (i > 0) rl.topMargin = Util.dp(c, Aurora.GAP_DP);
                grid.addView(row, rl);
            }
            final String name = PAGES[i][0];
            LinearLayout t = new LinearLayout(c);
            t.setOrientation(LinearLayout.VERTICAL);
            t.setPadding(Util.dp(c, 14), Util.dp(c, 14), Util.dp(c, 14), Util.dp(c, 15));
            // Moonglass (Settings A): a glass tile with the icon and the name, nothing else
            t.setPadding(Util.dp(c, 20), Util.dp(c, 18), Util.dp(c, 12), Util.dp(c, 18));
            t.setBackground(Aurora.glass(c, Aurora.R_CARD));
            LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(Util.dp(c, 26), Util.dp(c, 26));
            gl.leftMargin = -Util.dp(c, 5); // the glyph's own edge sits over the first letter of the name
            t.addView(new Rows.Tile(c, PAGE_GLYPHS[i], 0, pal.accent), gl);
            TextView n = Ui.text(c, name, 15f, pal.text, Fonts.bai(600));
            n.setPadding(0, Util.dp(c, 14), 0, 0);
            t.addView(n);
            t.setContentDescription(name + ". " + PAGES[i][1]);
            t.setClickable(true);
            Rows.dim(t);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    HomeActivity.I.pushPane(new SettingsView(c, name));
                }
            });
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -1, 1f);
            if (i % 2 == 1) tl.leftMargin = Util.dp(c, Aurora.GAP_DP);
            row.addView(t, tl);
        }
        return grid;
    }

    private void build() {
        final Context c = getContext();
        final Prefs p = LauncherApp.I.prefs;
        final HomeActivity act = HomeActivity.I;

        // ---------------------------------------------------------- Aurora: tiles that open each page
        if (page == null) body.addView(pageTiles(c));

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
                int edge = Aurora.PAD_DP;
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
            // what the styles do, while you want to know: hold any of them
            final View about = Rows.footer(c, pal, "Material You tints icons with your wallpaper colours. Glass draws every icon in glass; pick its look in Colours & Gradient.");
            about.setVisibility(GONE);
            body.addView(about, new LinearLayout.LayoutParams(-1, -2));
            body.addView(Rows.pad(c, Aurora.GAP_DP - 4));
            for (LinearLayout card : styleCards) {
                card.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        about.setVisibility(about.getVisibility() == VISIBLE ? GONE : VISIBLE);
                        return true;
                    }
                });
            }

            Rows.Group ig = new Rows.Group(c, pal);
            LinearLayout colours = Rows.line(c, pal, Glyphs.WALLPAPER, "Colours & Gradient", "Presets, colours, strength and glow", false);
            Rows.addTrailing(colours, Rows.chevron(c, pal));
            colours.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    act.pushPane(new ColoursPane(c));
                }
            });
            ig.add(colours);
            badgeRow = Rows.line(c, pal, Glyphs.BELL, "Notification badges", "How many notifications are waiting, on each app’s icon.", false);
            badgeVal = Rows.state(badgeRow, pal, badgeState());
            Rows.addTrailing(badgeRow, Rows.chevron(c, pal));
            badgeRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showBadges();
                }
            });
            ig.add(badgeRow);
            ig.add(Rows.lineSwitch(c, pal, Glyphs.TEXT, "Icon labels", "Show names under icons on Home", p.labels(),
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
            addGroup(ig);
        }

        // ---------------------------------------------------------- home screen
        if (shows("Home screen")) {
            body.addView(section(c, "Home screen"));
            Rows.Group hg = new Rows.Group(c, pal);
            // Duskfall has one palette and no theme picker, and its backdrop has no glow, so the
            // 5.0: the clock is a widget now (Add widget › Clock), so it has no switch here
            hg.add(Rows.lineSwitch(c, pal, Glyphs.TILT, "Tilt-reactive glass", "Light moves across glass as you tilt the phone",
                    p.getBool("tilt_glass", true), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.putBool("tilt_glass", on);
                            HomeActivity.I.updateTilt();
                            surface().refreshIconWatch();
                        }
                    }));
            hg.add(Rows.lineSwitch(c, pal, Glyphs.STACK, "Icon depth", "Glyphs float above the glass and shift as you tilt (with tilt-reactive glass)",
                    p.depth(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.putBool("icon_depth", on);
                            surface().refreshIcons();
                        }
                    }));
            hg.add(Rows.lineSwitch(c, pal, Glyphs.SEARCH, "Search pill", "A search bar above the dock", p.searchPill(),
                    new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.setSearchPill(on);
                            surface().applyChrome();
                        }
                    }));
            hg.add(Rows.segLine(c, pal, "Columns", "For the dock too. Anything that no longer fits moves to a page with room.", new String[]{"3", "4", "5", "6"}, p.homeCols() - 3, new Rows.Choice() {
                @Override
                public void onChoice(int i) {
                    p.setHomeCols(i + 3);
                    surface().applyGrid();
                }
            }), false);
            hg.add(Rows.segLine(c, pal, "Rows", "Anything that no longer fits moves to a page with room.", new String[]{"4", "5", "6", "7", "8"}, p.homeRows() - 4, new Rows.Choice() {
                @Override
                public void onChoice(int i) {
                    p.setHomeRows(i + 4);
                    surface().applyGrid();
                }
            }), false);
            hg.add(Rows.lineSwitch(c, pal, Glyphs.FOLDER, "Folders", "Drop one app on another to make a folder", p.folders(),
                    new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.setFolders(on);
                        }
                    }));
            LinearLayout dt = Rows.line(c, pal, Glyphs.HOME, "Double-tap Home", "What double-tapping an empty spot on Home opens.", false);
            dtVal = Rows.state(dt, pal, doubleTapSummary());
            Rows.addTrailing(dt, Rows.chevron(c, pal));
            dt.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showDoubleTap();
                }
            });
            hg.add(dt);
            addGroup(hg);
        }

        // ---------------------------------------------------------- drawer
        if (shows("App drawer")) {
            body.addView(section(c, "App drawer"));
            Rows.Group dg = new Rows.Group(c, pal);
            // Letters first: it is the default
            final int[] modes = {Prefs.DRAWER_WAVE, Prefs.DRAWER_CHIPS, Prefs.DRAWER_CATEGORIES, Prefs.DRAWER_ALPHA};
            int cur = 0;
            for (int i = 0; i < modes.length; i++) if (modes[i] == p.drawerMode()) cur = i;
            dg.add(Rows.segLine(c, pal, "Layout", null, new String[]{"Letters", "Chips", "Groups", "A–Z"}, cur, new Rows.Choice() {
                @Override
                public void onChoice(int i) {
                    p.setDrawerMode(modes[i]);
                    surface().drawer.reload();
                }
            }), false);
            dg.add(Rows.segLine(c, pal, "Columns", null, new String[]{"3", "4", "5", "6"}, p.drawerColumns() - 3, new Rows.Choice() {
                @Override
                public void onChoice(int i) {
                    p.setDrawerColumns(i + 3);
                    surface().drawer.reload();
                }
            }), false);
            dg.add(Rows.lineSwitch(c, pal, Glyphs.GRID, "Categories", "A chip for each kind of app, and the Groups layout",
                    p.drawerCategories(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.putBool("drawer_categories", on);
                            surface().drawer.reload();
                        }
                    }));
            dg.add(Rows.lineSwitch(c, pal, Glyphs.SEARCH, "Search at the bottom", "Search and categories sit in a glass bar within thumb reach", p.drawerSearchBottom(),
                    new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.setDrawerSearchBottom(on);
                            surface().drawer.applyLayout();
                        }
                    }));
            LinearLayout hidden = Rows.line(c, pal, Glyphs.EYEOFF, "Hidden apps", "They stay out of the drawer’s list. Search still finds them.", false);
            Rows.state(hidden, pal, hiddenSummary());
            Rows.addTrailing(hidden, Rows.chevron(c, pal));
            hidden.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    act.pushPane(new HiddenAppsPane(c));
                }
            });
            dg.add(hidden);
            hiddenRow = hidden;
            LinearLayout ps = Rows.line(c, pal, Glyphs.LOCK, "Private space", LauncherApp.I.apps.privateStatus(), false);
            Rows.state(ps, pal, LauncherApp.I.apps.privateShort());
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
            final LinearLayout engine = Rows.line(c, pal, Glyphs.SEARCH, "Search engine", "Where a search goes when nothing on the phone answers it.", false);
            final TextView engVal = Rows.state(engine, pal, SearchEngines.displayName(SearchEngines.current()));
            Rows.addTrailing(engine, Rows.chevron(c, pal));
            engine.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showEngines(engVal);
                }
            });
            LinearLayout help = Rows.line(c, pal, Glyphs.LIST, "What you can type", "Timers, reminders, calls, sums and more, by example", false);
            Rows.addTrailing(help, Rows.chevron(c, pal));
            help.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    HomeActivity.I.pushPane(new CommandsPane(getContext()));
                }
            });
            sg.add(help);
            sg.add(engine);
            sg.add(Rows.lineSwitch(c, pal, Glyphs.CLOCK, "Likely apps", "What you usually open around now, before you type. Worked out on this phone; turning it off forgets what was learned.",
                    LikelyApps.on(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            LikelyApps.setOn(on);
                        }
                    }));
            final View[] web = new View[1];
            web[0] = Rows.lineSwitch(c, pal, Glyphs.TEXT, "Web suggestions", "Suggestions as you type. When on, what you type is sent to the search engine.",
                    p.webSuggestions(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.setWebSuggestions(on);
                            if (on) Rows.showWhy(web[0]); // what you type leaves the phone from here on, so it says so
                        }
                    });
            sg.add(web[0]);
            addGroup(sg);
            Rows.Group src = new Rows.Group(c, pal);
            src.add(Rows.lineSwitch(c, pal, Glyphs.PERSON, "Contacts", "Asks for permission the first time you search.", p.searchContacts(), new Ui.IosSwitch.Listener() {
                @Override
                public void onChanged(boolean on) {
                    p.setSearchContacts(on);
                }
            }));
            src.add(Rows.lineSwitch(c, pal, Glyphs.MESSAGE, "Messages", "Asks for permission the first time you search.", p.searchMessages(), new Ui.IosSwitch.Listener() {
                @Override
                public void onChanged(boolean on) {
                    p.setSearchMessages(on);
                }
            }));
            src.add(Rows.lineSwitch(c, pal, Glyphs.PAGE, "Files", "Only searched in folders you choose.", p.searchFiles(), new Ui.IosSwitch.Listener() {
                @Override
                public void onChanged(boolean on) {
                    p.setSearchFiles(on);
                }
            }));
            LinearLayout folders = Rows.line(c, pal, Glyphs.FOLDER, "Folders to search", "Files are only searched in these.", false);
            Rows.state(folders, pal, folderSummary());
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
        }

        // ---------------------------------------------------------- quick note
        if (shows("Quick Note")) {
            body.addView(section(c, "Quick Note"));
            Rows.Group ng = new Rows.Group(c, pal);
            ng.add(Rows.segLine(c, pal, "New lines go to", "Lines go to the note you last wrote in.", new String[]{"Top", "Bottom"}, p.noteTop() ? 0 : 1, new Rows.Choice() {
                @Override
                public void onChoice(int i) {
                    p.setNoteTop(i == 0);
                }
            }));
            noteBarRow = Rows.lineSwitch(c, pal, Glyphs.NOTE, "Note in notifications", "A note box in your notifications: tap Jot and type", NoteBar.on(c),
                    new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            if (on) act.turnOnNoteBar();
                            else NoteBar.set(c, false);
                        }
                    });
            ng.add(noteBarRow);
            LinearLayout tiles = Rows.line(c, pal, Glyphs.GRID, "Add Quick Settings tiles", "Quick note opens a note box over any app. Note in shade turns the notification on and off. You can also share text to Save to Prism, or choose Add to note after selecting text in any app.", false);
            tiles.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    addNoteTiles();
                }
            });
            ng.add(tiles);
            addGroup(ng);
        }

        // ---------------------------------------------------------- feed
        if (shows("Feed")) {
            body.addView(section(c, "Feed"));
            Rows.Group fg = new Rows.Group(c, pal);
            LinearLayout feeds = Rows.line(c, pal, Glyphs.RSS, "Manage feeds", "Add, sort and remove feeds.", false);
            Rows.state(feeds, pal, feedSummary());
            Rows.addTrailing(feeds, Rows.chevron(c, pal));
            feeds.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    act.openFeedManager();
                }
            });
            fg.add(feeds);
            feedsRow = feeds;
            fg.add(Rows.lineSwitch(c, pal, Glyphs.WALLPAPER, "Show images", "Pictures beside articles in the feed.", p.feedImages(), new Ui.IosSwitch.Listener() {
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
            mg.add(Rows.lineSwitch(c, pal, Glyphs.HOME, "Settle-in", "Home icons ease in when you unlock or come back from an app. Android’s own “Remove animations” turns it off too.",
                    p.settleAnim(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.putBool("settle_anim", on);
                        }
                    }));
            mg.add(Rows.lineSwitch(c, pal, Glyphs.WALLPAPER, "Wallpaper parallax", "The wallpaper drifts as you swipe between pages, if it supports scrolling. Android’s own “Remove animations” turns it off too.",
                    p.parallax(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.putBool("wall_parallax", on);
                            surface().updateWallpaperOffset(true);
                        }
                    }));
            // Duskfall: nothing behind the screens moves, so the Moonglass "Moving sky" switch is gone
            mg.add(Rows.lineSwitch(c, pal, Glyphs.BOLT, "Charging glow", "A pulse of light rises through the dock when you plug in. Android’s own “Remove animations” turns it off too.",
                    p.getBool("charge_glow", true), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.putBool("charge_glow", on);
                        }
                    }));
            mg.add(Rows.lineSwitch(c, pal, Glyphs.ARROWUP, "Glyph lift", "Opening an app from Home lifts its glyph off the glass first. Android’s own “Remove animations” turns it off too.",
                    p.launchLift(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.putBool("launch_lift", on);
                        }
                    }));
            mg.add(Rows.lineSwitch(c, pal, Glyphs.LIST, "Drawer wave", "Rows rise in a short wave as the app drawer opens. Android’s own “Remove animations” turns it off too.",
                    p.drawerWave(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.putBool("drawer_wave", on);
                        }
                    }));
            addGroup(mg);
        }

        if (shows("General")) {
            body.addView(section(c, "General"));
            Rows.Group gg = new Rows.Group(c, pal);
            gg.add(Rows.lineSwitch(c, pal, Glyphs.WALLPAPER, "Background blur", "Blur the wallpaper behind the drawer and feed",
                    p.blur(), new Ui.IosSwitch.Listener() {
                        @Override
                        public void onChanged(boolean on) {
                            p.setBlur(on);
                            act.applyBlurPref();
                        }
                    }));
            gg.add(Rows.lineSwitch(c, pal, Glyphs.VIBRATE, "Haptic feedback", "Small vibrations as you press and hold.", p.haptics(), new Ui.IosSwitch.Listener() {
                @Override
                public void onChanged(boolean on) {
                    p.setHaptics(on);
                }
            }));
            LinearLayout ga = Rows.line(c, pal, Glyphs.PAGE, "Getting around", "Where everything is, and what to hold", false);
            Rows.addTrailing(ga, Rows.chevron(c, pal));
            ga.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    act.pushPane(new GuidePane(c));
                }
            });
            gg.add(ga);
            LinearLayout el = Rows.line(c, pal, Glyphs.INFO, "Error log", "Crashes are kept here on the phone, to share if something breaks", false);
            Rows.addTrailing(el, Rows.chevron(c, pal));
            el.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    ErrorLog.show(c);
                }
            });
            gg.add(el);
            LinearLayout wp = Rows.line(c, pal, Glyphs.WALLPAPER, "Wallpaper", "For Home and the lock screen.", false);
            wp.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    WallpaperSheet.show(act);
                }
            });
            gg.add(wp);
            LinearLayout lc = Rows.line(c, pal, Glyphs.CLOCK, "Lock screen clock", "The Cut Glass time on the lock screen", false);
            Rows.addTrailing(lc, Rows.chevron(c, pal));
            lc.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    lockClock(act);
                }
            });
            gg.add(lc);
            LinearLayout def = Rows.line(c, pal, Glyphs.HOME, "Default home app", "Make Prism your launcher", false);
            def.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    act.startSafely(new Intent(Settings.ACTION_HOME_SETTINGS));
                }
            });
            gg.add(def);
            LinearLayout reset = Rows.line(c, pal, Glyphs.REFRESH, "Reset Home layout", null, true);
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
            LinearLayout bk = Rows.line(c, pal, Glyphs.EXPORT, "Back up…", backupSummary(), false);
            Rows.state(bk, pal, backupState());
            bk.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("application/json");
                    i.putExtra(Intent.EXTRA_TITLE, "prism-backup-" + new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date()) + ".json");
                    HomeActivity.I.startForResult(i, REQ_BACKUP);
                }
            });
            backupRow = bk;
            bg.add(bk);
            weeklyRow = Rows.line(c, pal, Glyphs.REFRESH, "Weekly backup", weeklySummary(), false);
            Rows.state((LinearLayout) weeklyRow, pal, weeklyState());
            weeklyRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (AutoBackup.on()) showWeekly();
                    else pickBackupFolder();
                }
            });
            bg.add(weeklyRow);
            LinearLayout rs = Rows.line(c, pal, Glyphs.IMPORT, "Restore…", "Replaces current settings and layout. Widgets keep their place and size; on a new phone, tap each one on Home to set it up again.", false);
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

    private String badgeState() {
        return Badges.style() == Badges.OFF || Badges.hasAccess(getContext()) ? badgeStyleName() : "Needs access";
    }

    private void refreshBadgeRow() {
        if (badgeVal != null) badgeVal.setText(badgeState());
    }

    /** The choices, each on one line. They take effect at once, and the sheet stays for the next one. */
    private void showBadges() {
        final Context c = getContext();
        final Sheet s = new Sheet(c, "Notification badges");
        final int[] vals = {Badges.NUMBERS, Badges.DOTS, Badges.OFF};
        final int cur = Badges.style();
        // what only counts while there are badges
        final LinearLayout rest = new LinearLayout(c);
        rest.setOrientation(LinearLayout.VERTICAL);
        final View allow = Rows.line(c, pal, 0, "Allow notification access…", "To count what is waiting. It’s only read if you turn on Hold to see what’s waiting.", false);
        s.add(Rows.segLine(c, pal, "Show", null, new String[]{"Numbers", "Dots", "Off"}, cur == Badges.OFF ? 2 : cur == Badges.DOTS ? 1 : 0, new Rows.Choice() {
            @Override
            public void onChoice(int i) {
                Badges.setStyle(vals[i]);
                refreshBadgeRow();
                boolean on = vals[i] != Badges.OFF;
                rest.setVisibility(on ? VISIBLE : GONE);
                allow.setVisibility(Badges.hasAccess(c) ? GONE : VISIBLE);
            }
        }));
        rest.addView(Rows.segLine(c, pal, "Colour", "Gradient is your glyph colours, with a soft glow.", new String[]{"Gradient", "Red"}, LauncherApp.I.prefs.badgeRed() ? 1 : 0, new Rows.Choice() {
            @Override
            public void onChoice(int i) {
                LauncherApp.I.prefs.putBool("badge_red", i == 1);
                Badges.redraw();
            }
        }), new LinearLayout.LayoutParams(-1, -2));
        rest.addView(Rows.lineSwitch(c, pal, 0, "Hold to see what’s waiting", "The newest three, at the top of an icon’s menu. Nothing is kept.", Peek.state() == Peek.ON, new Ui.IosSwitch.Listener() {
            @Override
            public void onChanged(boolean on) {
                Peek.set(on ? Peek.ON : Peek.OFF);
            }
        }), new LinearLayout.LayoutParams(-1, -2));
        Rows.addTrailing((LinearLayout) allow, Rows.chevron(c, pal));
        allow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                s.dismiss();
                askAccess();
            }
        });
        allow.setVisibility(Badges.hasAccess(c) ? GONE : VISIBLE);
        rest.addView(allow, new LinearLayout.LayoutParams(-1, -2));
        rest.setVisibility(cur == Badges.OFF ? GONE : VISIBLE);
        s.add(rest);
        s.show();
    }

    private void askAccess() {
        Badges.askAccess(HomeActivity.I);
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
        return n == 0 ? "None yet" : n + (n == 1 ? " subscription" : " subscriptions");
    }

    private android.graphics.drawable.Drawable styleBg(int mode) {
        Context c = getContext();
        boolean sel = LauncherApp.I.prefs.iconMode() == mode;
        // Aurora: open choices; the chosen one gets a teal ring and a faint teal wash, like a lit toggle
        return Gfx.stroked(sel ? pal.accentSoft : 0, sel ? pal.accent : 0x1FFFFFFF,
                sel ? Util.dpf(c, 1.5f) : Util.dpf(c, 1f), Util.dpf(c, Aurora.R_CARD));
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
        Ui.oneLine(t); // the three tiles stay the same height with large text
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, -2);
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
                                                LauncherApp.I.prefs.setCustomEngine(Util.ensureScheme(t));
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

    private static void pickBackupFolder() {
        HomeActivity.I.startForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQ_WEEKLY);
    }

    private void showWeekly() {
        final Context c = getContext();
        Sheet s = new Sheet(c, "Weekly backup");
        s.row(Glyphs.EXPORT, "Back up now", null, false, new Runnable() {
            @Override
            public void run() {
                backUpNow(c);
            }
        });
        s.row(Glyphs.FOLDER, "Change folder…", AutoBackup.folder(), false, new Runnable() {
            @Override
            public void run() {
                pickBackupFolder();
            }
        });
        s.row(Glyphs.CLOSE, "Turn off", "Backups already made stay in the folder", false, new Runnable() {
            @Override
            public void run() {
                AutoBackup.turnOff(c);
                refreshBackupRows();
            }
        });
        s.show();
    }

    private static void backUpNow(final Context c) {
        AutoBackup.start(c, new Runnable() {
            @Override
            public void run() {
                Util.toast(c, AutoBackup.failed() ? "The backup couldn’t be saved. Try choosing the folder again" : "Backup saved to " + AutoBackup.folder());
                refreshBackupRows();
            }
        });
    }

    private static void refreshBackupRows() {
        HomeActivity a = HomeActivity.I;
        if (a == null || !(a.topPane() instanceof SettingsView)) return;
        SettingsView v = (SettingsView) a.topPane();
        if (v.backupRow == null) return;
        setSub(v.backupRow, backupState());
        Rows.setWhy(v.backupRow, backupSummary());
        setSub(v.weeklyRow, weeklyState());
        Rows.setWhy(v.weeklyRow, weeklySummary());
    }

    private static String weeklyState() {
        return !AutoBackup.on() ? "Off" : AutoBackup.failed() ? "Not saved" : "On";
    }

    private static String weeklySummary() {
        if (!AutoBackup.on()) return "Off. Pick a folder once, and Prism saves one there every week";
        if (AutoBackup.failed()) return "The last one couldn’t be saved to " + AutoBackup.folder() + ". Tap to fix";
        return "On, to " + AutoBackup.folder() + ". Keeps the last four";
    }

    static final int REQ_BACKUP = 301, REQ_RESTORE = 302, REQ_WEEKLY = 303;

    @Override
    public boolean onResult(int req, int res, Intent data) {
        return fileChosen(getContext(), req, res, data);
    }

    /**
     * Saves or restores a backup once a file is chosen. Works without Settings on screen, because
     * Android may have closed Prism while its file picker was open.
     */
    static boolean fileChosen(Context c, final int req, int res, Intent data) {
        if (req != REQ_BACKUP && req != REQ_RESTORE && req != REQ_WEEKLY) return false;
        if (res != android.app.Activity.RESULT_OK || data == null || data.getData() == null) return true;
        if (req == REQ_WEEKLY) {
            // the first one right away, so it is known to work
            if (AutoBackup.turnOn(c, data.getData())) backUpNow(c.getApplicationContext());
            else Util.toast(c, "Prism can’t save to that folder. Try another");
            return true;
        }
        final android.net.Uri uri = data.getData();
        final Context app = c.getApplicationContext();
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
                        LauncherApp.I.prefs.putLong("last_backup", System.currentTimeMillis());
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
                } catch (org.json.JSONException e) {
                    HomeModel.frozen = false;
                    msg = req == REQ_RESTORE ? "This isn’t a Prism backup" : "That didn’t work: " + e.getMessage();
                } catch (Exception e) {
                    HomeModel.frozen = false;
                    msg = "That didn’t work: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
                }
                final String m = msg;
                final boolean re = restored;
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (re && HomeActivity.I != null) {
                            // Home is rebuilt with what was restored; the new one says so
                            HomeActivity.sayWhenReady = m;
                            HomeActivity.I.recreate();
                        } else {
                            Util.toast(app, m);
                            refreshBackupRows();
                        }
                    }
                });
            }
        });
        return true;
    }

    /** A setting to scroll to and highlight once the pane is open (from search). */
    String pendingFocus;
    private View hiddenRow, foldersRow, feedsRow, backupRow, weeklyRow;

    private static String backupState() {
        long at = LauncherApp.I.prefs.getLong("last_backup", 0);
        if (at <= 0) return "Never";
        long days = daysSince(at);
        return days <= 0 ? "Today" : days == 1 ? "Yesterday" : days + " days ago";
    }

    private static long daysSince(long at) {
        return java.time.temporal.ChronoUnit.DAYS.between(java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate(), java.time.LocalDate.now());
    }

    /** What goes in a backup, and when the last one was made. */
    private static String backupSummary() {
        long at = LauncherApp.I.prefs.getLong("last_backup", 0);
        String when = "Never backed up";
        if (at > 0) {
            long days = daysSince(at);
            when = "Last backup " + (days <= 0 ? "today" : days == 1 ? "yesterday" : days + " days ago");
        }
        return "Home, settings, notes, feeds, saved articles and icons. " + when + ".";
    }
    private Rows.SwitchRow noteBarRow;

    @Override
    public void onShown() {
        super.onShown();
        if (pendingFocus != null) {
            focusOn(pendingFocus);
            pendingFocus = null;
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

    /** The lock screen clock's switch, and what it can't do by itself: Android's own clock stays, so it's best made small. */
    static void lockClock(final HomeActivity act) {
        Sheet s = new Sheet(act, "Lock screen clock");
        s.add(new Rows.SwitchRow(act, act.panePal, Glyphs.CLOCK, "Show Cut Glass time", "Fades away as you unlock",
                LauncherApp.I.prefs.lockClock(), new Ui.IosSwitch.Listener() {
            @Override
            public void onChanged(boolean on) {
                LauncherApp.I.prefs.putBool("lock_clock", on);
                PrismWallpaper.clockChanged();
            }
        }));
        TextView t = Ui.text(act, (Scenes.active() ? "" : "It needs one of Prism’s wallpapers, so choose one of those too. ")
                + "Android’s own clock still shows as well, and no app can remove it. Set that one to small so the two don’t overlap.", 14f, act.panePal.text2, null);
        t.setLineSpacing(0, 1.15f);
        t.setPadding(Util.dp(act, 24), Util.dp(act, 8), Util.dp(act, 24), Util.dp(act, 10));
        s.add(t);
        if (!Scenes.active()) {
            s.row(Glyphs.WALLPAPER, "Choose a wallpaper", null, false, new Runnable() {
                @Override
                public void run() {
                    WallpaperSheet.show(act);
                }
            });
        }
        s.row(Glyphs.LOCK, "Lock screen settings", "Android’s clock size, and widgets on the lock screen", false, new Runnable() {
            @Override
            public void run() {
                Intent i = new Intent("android.settings.LOCK_SCREEN_SETTINGS");
                if (i.resolveActivity(act.getPackageManager()) == null) i = new Intent(Settings.ACTION_DISPLAY_SETTINGS);
                act.startSafely(i);
            }
        });
        s.show();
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
