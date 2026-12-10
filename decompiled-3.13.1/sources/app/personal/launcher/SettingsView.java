package app.personal.launcher;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.StatusBarManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.personal.launcher.AppPickerPane;
import app.personal.launcher.Customize;
import app.personal.launcher.Prompts;
import app.personal.launcher.Rows;
import app.personal.launcher.SearchEngines;
import app.personal.launcher.Ui;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/* loaded from: classes.dex */
public class SettingsView extends ListPane {
    static final int REQ_BACKUP = 301;
    static final int REQ_RESTORE = 302;
    private static final String[] STYLE_NAMES = {"Original", "Material You", "Glass"};
    private LinearLayout badgeRow;
    private TextView badgeVal;
    private TextView dtVal;
    private View feedsRow;
    private View foldersRow;
    private View hiddenRow;
    private Rows.SwitchRow noteBarRow;
    private TextView packVal;
    private List<Customize.Pack> packs;
    String pendingFocus;
    int restoreScrollY;
    private final LinearLayout[] styleCards;

    public SettingsView(Context context) {
        super(context, "Settings");
        this.styleCards = new LinearLayout[3];
        this.restoreScrollY = -1;
        build();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void addNoteTiles() {
        final Context context = getContext();
        final StatusBarManager statusBarManager = (StatusBarManager) context.getSystemService(StatusBarManager.class);
        if (statusBarManager == null) {
            return;
        }
        final Icon createWithBitmap = Icon.createWithBitmap(NoteBar.glyph());
        final Executor mainExecutor = context.getMainExecutor();
        try {
            statusBarManager.requestAddTileService(new ComponentName(context, (Class<?>) QuickNoteTile.class), "Quick note", createWithBitmap, mainExecutor, new Consumer<Integer>() { // from class: app.personal.launcher.SettingsView.67
                @Override // java.util.function.Consumer
                public void accept(Integer num) {
                    try {
                        statusBarManager.requestAddTileService(new ComponentName(context, (Class<?>) NoteBarTile.class), "Note in shade", createWithBitmap, mainExecutor, new Consumer<Integer>() { // from class: app.personal.launcher.SettingsView.67.1
                            @Override // java.util.function.Consumer
                            public void accept(Integer num2) {
                            }
                        });
                    } catch (Exception e) {
                        ErrorLog.record("Adding the Note in shade tile", e);
                    }
                }
            });
        } catch (Exception e) {
            ErrorLog.record("Adding the Quick note tile", e);
            Util.toast(context, "Add them from the Quick Settings editor instead");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void askAccess() {
        Intent intent = new Intent("android.settings.NOTIFICATION_LISTENER_DETAIL_SETTINGS");
        intent.putExtra("android.provider.extra.NOTIFICATION_LISTENER_COMPONENT_NAME", new ComponentName(getContext(), (Class<?>) BadgeService.class).flattenToString());
        try {
            HomeActivity.I.startActivity(intent);
        } catch (Exception e) {
            HomeActivity.I.startSafely(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
        }
    }

    private String badgeStyleName() {
        int style = Badges.style();
        return style == 0 ? "Off" : style == 1 ? "Dots" : "Numbers";
    }

    private String badgeSummary() {
        if (Badges.style() == 0 || Badges.hasAccess(getContext())) {
            return null;
        }
        return "Needs notification access. Tap to allow.";
    }

    private void build() {
        final Context context = getContext();
        final Prefs prefs = LauncherApp.I.prefs;
        final HomeActivity homeActivity = HomeActivity.I;
        this.body.addView(Rows.sectionHeader(context, this.pal, "Icons"));
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(0);
        int i = 0;
        while (true) {
            final int i2 = i;
            if (i2 >= 3) {
                break;
            }
            LinearLayout styleCard = styleCard(i2);
            this.styleCards[i2] = styleCard;
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, -2, 1.0f);
            layoutParams.leftMargin = Util.dp(context, i2 == 0 ? 16.0f : 5.0f);
            layoutParams.rightMargin = Util.dp(context, i2 == 2 ? 16.0f : 5.0f);
            linearLayout.addView(styleCard, layoutParams);
            styleCard.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SettingsView.7
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    if (prefs.iconMode() == i2) {
                        return;
                    }
                    prefs.setIconMode(i2);
                    Util.tick(view);
                    SettingsView.this.surface().refreshIcons();
                    for (int i3 = 0; i3 < 3; i3++) {
                        SettingsView.this.styleCards[i3].setBackground(SettingsView.this.styleBg(i3));
                    }
                }
            });
            i = i2 + 1;
        }
        this.body.addView(linearLayout, new LinearLayout.LayoutParams(-1, -2));
        this.body.addView(Rows.footer(context, this.pal, "Material You tints icons with your wallpaper colours. Glass gives every icon a frosted tile."));
        Rows.Group group = new Rows.Group(context, this.pal);
        group.add(new Rows.SwitchRow(context, this.pal, 13, "Uniform tiles", "Same tile for every app; icons with their own background lose it", prefs.uniformIcons(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.8
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.setUniformIcons(z);
                SettingsView.this.surface().refreshIcons();
                for (int i3 = 0; i3 < 3; i3++) {
                    if (SettingsView.this.styleCards[i3] != null) {
                        SettingsView.this.styleCards[i3].setBackground(SettingsView.this.styleBg(i3));
                    }
                }
            }
        }));
        group.add(new Rows.SwitchRow(context, this.pal, 28, "Tinted glyphs", "Glass style: draw every icon in your accent colour on smoked glass", prefs.glassTint(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.9
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.setGlassTint(z);
                SettingsView.this.surface().refreshIcons();
                for (int i3 = 0; i3 < 3; i3++) {
                    if (SettingsView.this.styleCards[i3] != null) {
                        SettingsView.this.styleCards[i3].setBackground(SettingsView.this.styleBg(i3));
                    }
                }
            }
        }));
        group.add(new Rows.SwitchRow(context, this.pal, 28, "Gradient glyphs", "Tinted glyphs blend your accent into a second hue", prefs.glassGradient(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.10
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.setGlassGradient(z);
                SettingsView.this.surface().refreshIcons();
                for (int i3 = 0; i3 < 3; i3++) {
                    if (SettingsView.this.styleCards[i3] != null) {
                        SettingsView.this.styleCards[i3].setBackground(SettingsView.this.styleBg(i3));
                    }
                }
            }
        }));
        LinearLayout row = Rows.row(context, this.pal, 28, "Colours & Gradient", "Presets, colours, strength and glow", false);
        Rows.addTrailing(row, Rows.chevron(context, this.pal));
        row.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SettingsView.11
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                homeActivity.pushPane(new ColoursPane(context));
            }
        });
        group.add(row);
        LinearLayout row2 = Rows.row(context, this.pal, 27, "Icon pack", null, false);
        this.packVal = Rows.value(context, this.pal, packSummary());
        Rows.addTrailing(row2, this.packVal);
        Rows.addTrailing(row2, Rows.chevron(context, this.pal));
        row2.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SettingsView.12
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SettingsView.this.showPacks();
            }
        });
        group.add(row2);
        this.badgeRow = Rows.row(context, this.pal, 22, "Notification badges", badgeSummary(), false);
        this.badgeVal = Rows.value(context, this.pal, badgeStyleName());
        Rows.addTrailing(this.badgeRow, this.badgeVal);
        Rows.addTrailing(this.badgeRow, Rows.chevron(context, this.pal));
        this.badgeRow.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SettingsView.13
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SettingsView.this.showBadges();
            }
        });
        group.add(this.badgeRow);
        group.add(new Rows.SwitchRow(context, this.pal, 19, "Icon labels", "Show names under icons on Home", prefs.labels(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.14
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.setLabels(z);
                SettingsView.this.surface().refreshLabels();
            }
        }));
        group.add(Rows.sliderRow(context, this.pal, "Icon size", 44, 72, prefs.iconSizeDp(), " dp", new Rows.Slider.Listener() { // from class: app.personal.launcher.SettingsView.15
            @Override // app.personal.launcher.Rows.Slider.Listener
            public void onStop(int i3) {
                if (i3 == prefs.iconSizeDp()) {
                    return;
                }
                prefs.setIconSizeDp(i3);
                SettingsView.this.surface().refreshIcons();
            }

            @Override // app.personal.launcher.Rows.Slider.Listener
            public void onValue(int i3, boolean z) {
            }
        }), false);
        group.add(Rows.sliderRow(context, this.pal, "Label size", 10, 16, prefs.labelSizeSp(), " sp", new Rows.Slider.Listener() { // from class: app.personal.launcher.SettingsView.16
            @Override // app.personal.launcher.Rows.Slider.Listener
            public void onStop(int i3) {
                if (i3 == prefs.labelSizeSp()) {
                    return;
                }
                prefs.setLabelSizeSp(i3);
                SettingsView.this.surface().refreshIcons();
            }

            @Override // app.personal.launcher.Rows.Slider.Listener
            public void onValue(int i3, boolean z) {
            }
        }), false);
        this.body.addView(Rows.pad(context, 12));
        addGroup(group);
        this.body.addView(Rows.sectionHeader(context, this.pal, "Home screen"));
        Rows.Group group2 = new Rows.Group(context, this.pal);
        group2.add(segRow(context, "Theme", new String[]{"Cyan", "Material You", "Mono"}, prefs.theme(), new Rows.Choice() { // from class: app.personal.launcher.SettingsView.17
            @Override // app.personal.launcher.Rows.Choice
            public void onChoice(int i3) {
                if (prefs.theme() == i3) {
                    return;
                }
                prefs.setTheme(i3);
                HomeActivity.I.recreateInSettings(SettingsView.this.scroll.getScrollY());
            }
        }));
        if (this.pal.night) {
            group2.add(new Rows.SwitchRow(context, this.pal, 28, "Noctilucent Glow", "Navy glass on a soft ribbon of light, behind Settings, Feeds and the reader", prefs.glow(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.18
                @Override // app.personal.launcher.Ui.IosSwitch.Listener
                public void onChanged(boolean z) {
                    prefs.setGlow(z);
                    HomeActivity.I.recreateInSettings(SettingsView.this.scroll.getScrollY());
                }
            }));
        }
        group2.add(new Rows.SwitchRow(context, this.pal, 30, "Clock & feed card", "Big clock and a feed preview on the first page", prefs.clockHeader(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.19
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.setClockHeader(z);
                SettingsView.this.surface().applyChrome();
            }
        }));
        group2.add(new Rows.SwitchRow(context, this.pal, 28, "Tilt-reactive glass", "Light moves across glass as you tilt the phone", prefs.getBool("tilt_glass", true), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.20
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.putBool("tilt_glass", z);
                HomeActivity.I.updateTilt();
                SettingsView.this.surface().refreshIconWatch();
            }
        }));
        group2.add(new Rows.SwitchRow(context, this.pal, 37, "Icon depth", "Glyphs float above the glass and shift as you tilt (with tilt-reactive glass)", prefs.depth(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.21
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.putBool("icon_depth", z);
                SettingsView.this.surface().refreshIcons();
            }
        }));
        group2.add(new Rows.SwitchRow(context, this.pal, 9, "Search pill", "A search bar above the dock", prefs.searchPill(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.22
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.setSearchPill(z);
                SettingsView.this.surface().applyChrome();
            }
        }));
        group2.add(segRow(context, "Columns", new String[]{"3", "4", "5", "6"}, prefs.homeCols() - 3, new Rows.Choice() { // from class: app.personal.launcher.SettingsView.23
            @Override // app.personal.launcher.Rows.Choice
            public void onChoice(int i3) {
                prefs.setHomeCols(i3 + 3);
                SettingsView.this.surface().applyGrid();
            }
        }), false);
        group2.add(segRow(context, "Rows", new String[]{"4", "5", "6", "7", "8"}, prefs.homeRows() - 4, new Rows.Choice() { // from class: app.personal.launcher.SettingsView.24
            @Override // app.personal.launcher.Rows.Choice
            public void onChoice(int i3) {
                prefs.setHomeRows(i3 + 4);
                SettingsView.this.surface().applyGrid();
            }
        }), false);
        group2.add(new Rows.SwitchRow(context, this.pal, 13, "Folders", "Drop one app on another to make a folder", prefs.folders(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.25
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.setFolders(z);
            }
        }));
        LinearLayout row3 = Rows.row(context, this.pal, 9, "Double-tap Home", null, false);
        this.dtVal = Rows.value(context, this.pal, doubleTapSummary());
        Rows.addTrailing(row3, this.dtVal);
        Rows.addTrailing(row3, Rows.chevron(context, this.pal));
        row3.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SettingsView.26
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SettingsView.this.showDoubleTap();
            }
        });
        group2.add(row3);
        addGroup(group2);
        this.body.addView(Rows.footer(context, this.pal, "Changing the grid moves anything that no longer fits to the next page. Double-tapping empty space on Home opens your assistant."));
        this.body.addView(Rows.sectionHeader(context, this.pal, "App drawer"));
        Rows.Group group3 = new Rows.Group(context, this.pal);
        LinearLayout linearLayout2 = new LinearLayout(context);
        linearLayout2.setOrientation(1);
        linearLayout2.setPadding(Util.dp(context, 16.0f), Util.dp(context, 12.0f), Util.dp(context, 16.0f), Util.dp(context, 12.0f));
        linearLayout2.addView(Ui.text(context, "Layout", 16.0f, this.pal.text, Ui.medium()));
        Rows.Segmented segmented = new Rows.Segmented(context, this.pal, new String[]{"Categories", "A–Z"}, prefs.drawerMode(), new Rows.Choice() { // from class: app.personal.launcher.SettingsView.27
            @Override // app.personal.launcher.Rows.Choice
            public void onChoice(int i3) {
                prefs.setDrawerMode(i3);
                SettingsView.this.surface().drawer.reload();
            }
        });
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, Util.dp(context, 34.0f));
        layoutParams2.topMargin = Util.dp(context, 10.0f);
        linearLayout2.addView(segmented, layoutParams2);
        group3.add(linearLayout2, false);
        LinearLayout linearLayout3 = new LinearLayout(context);
        linearLayout3.setOrientation(1);
        linearLayout3.setPadding(Util.dp(context, 16.0f), Util.dp(context, 12.0f), Util.dp(context, 16.0f), Util.dp(context, 12.0f));
        linearLayout3.addView(Ui.text(context, "Columns", 16.0f, this.pal.text, Ui.medium()));
        Rows.Segmented segmented2 = new Rows.Segmented(context, this.pal, new String[]{"3", "4", "5", "6"}, prefs.drawerColumns() - 3, new Rows.Choice() { // from class: app.personal.launcher.SettingsView.28
            @Override // app.personal.launcher.Rows.Choice
            public void onChoice(int i3) {
                prefs.setDrawerColumns(i3 + 3);
                SettingsView.this.surface().drawer.reload();
            }
        });
        LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(-1, Util.dp(context, 34.0f));
        layoutParams3.topMargin = Util.dp(context, 10.0f);
        linearLayout3.addView(segmented2, layoutParams3);
        group3.add(linearLayout3, false);
        group3.add(new Rows.SwitchRow(context, this.pal, 13, "Categories", "Category chips and groups; off shows all your apps in one grid", prefs.drawerCategories(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.29
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.putBool("drawer_categories", z);
                SettingsView.this.surface().drawer.reload();
            }
        }));
        group3.add(new Rows.SwitchRow(context, this.pal, 9, "Search at the bottom", "Search and categories sit in a glass bar within thumb reach", prefs.drawerSearchBottom(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.30
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.setDrawerSearchBottom(z);
                SettingsView.this.surface().drawer.applyLayout();
            }
        }));
        LinearLayout row4 = Rows.row(context, this.pal, 17, "Hidden apps", hiddenSummary(), false);
        Rows.addTrailing(row4, Rows.chevron(context, this.pal));
        row4.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SettingsView.31
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                homeActivity.pushPane(new HiddenAppsPane(context));
            }
        });
        group3.add(row4);
        this.hiddenRow = row4;
        LinearLayout row5 = Rows.row(context, this.pal, 17, "Private space", LauncherApp.I.apps.privateStatus(), false);
        row5.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SettingsView.32
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                if (LauncherApp.I.apps.openPrivateSettings(homeActivity)) {
                    return;
                }
                Util.toast(context, LauncherApp.I.apps.privateStatus());
            }
        });
        group3.add(row5);
        addGroup(group3);
        this.body.addView(Rows.sectionHeader(context, this.pal, "Search"));
        Rows.Group group4 = new Rows.Group(context, this.pal);
        LinearLayout row6 = Rows.row(context, this.pal, 9, "Search engine", null, false);
        final TextView value = Rows.value(context, this.pal, SearchEngines.displayName(SearchEngines.current()));
        Rows.addTrailing(row6, value);
        Rows.addTrailing(row6, Rows.chevron(context, this.pal));
        row6.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SettingsView.33
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SettingsView.this.showEngines(value);
            }
        });
        group4.add(row6);
        group4.add(new Rows.SwitchRow(context, this.pal, 19, "Web suggestions", "Ask the engine for suggestions as you type", prefs.webSuggestions(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.34
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.setWebSuggestions(z);
            }
        }));
        addGroup(group4);
        this.body.addView(Rows.footer(context, this.pal, "Suggestions are off by default. When on, what you type is sent to the search engine."));
        this.body.addView(Rows.pad(context, 6));
        Rows.Group group5 = new Rows.Group(context, this.pal);
        group5.add(new Rows.SwitchRow(context, this.pal, 29, "Contacts", null, prefs.searchContacts(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.35
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.setSearchContacts(z);
            }
        }));
        group5.add(new Rows.SwitchRow(context, this.pal, 30, "Messages", null, prefs.searchMessages(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.36
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.setSearchMessages(z);
            }
        }));
        group5.add(new Rows.SwitchRow(context, this.pal, 30, "Files", null, prefs.searchFiles(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.37
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.setSearchFiles(z);
            }
        }));
        LinearLayout row7 = Rows.row(context, this.pal, 14, "Folders to search", folderSummary(), false);
        Rows.addTrailing(row7, Rows.chevron(context, this.pal));
        row7.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SettingsView.38
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SettingsView.this.showFolders();
            }
        });
        group5.add(row7);
        this.foldersRow = row7;
        addGroup(group5);
        this.body.addView(Rows.footer(context, this.pal, "Contacts and messages ask for permission the first time you search. Files are only searched in folders you choose."));
        this.body.addView(Rows.sectionHeader(context, this.pal, "Quick Note"));
        Rows.Group group6 = new Rows.Group(context, this.pal);
        group6.add(segRow(context, "New lines go to", new String[]{"Top", "Bottom"}, prefs.noteTop() ? 0 : 1, new Rows.Choice() { // from class: app.personal.launcher.SettingsView.39
            @Override // app.personal.launcher.Rows.Choice
            public void onChoice(int i3) {
                prefs.setNoteTop(i3 == 0);
            }
        }));
        this.noteBarRow = new Rows.SwitchRow(context, this.pal, 36, "Note in notifications", "Keeps a Quick note box in the shade: tap Jot and type, in any app", NoteBar.on(context), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.40
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                if (z) {
                    homeActivity.turnOnNoteBar();
                } else {
                    NoteBar.set(context, false);
                }
            }
        });
        group6.add(this.noteBarRow);
        LinearLayout row8 = Rows.row(context, this.pal, 13, "Add Quick Settings tiles", "Quick note opens a note box over any app. Note in shade turns the notification on and off.", false);
        row8.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SettingsView.41
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SettingsView.this.addNoteTiles();
            }
        });
        group6.add(row8);
        addGroup(group6);
        this.body.addView(Rows.footer(context, this.pal, "Also: share text to Save to Prism, or choose Add to note after selecting text in any app. Lines go to the note you last wrote in."));
        this.body.addView(Rows.sectionHeader(context, this.pal, "Feed"));
        Rows.Group group7 = new Rows.Group(context, this.pal);
        LinearLayout row9 = Rows.row(context, this.pal, 16, "Manage feeds", feedSummary(), false);
        Rows.addTrailing(row9, Rows.chevron(context, this.pal));
        row9.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SettingsView.42
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                homeActivity.openFeedManager();
            }
        });
        group7.add(row9);
        this.feedsRow = row9;
        group7.add(new Rows.SwitchRow(context, this.pal, 28, "Show images", null, prefs.feedImages(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.43
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.setFeedImages(z);
                LauncherApp.I.feedDb.changed();
            }
        }));
        addGroup(group7);
        this.body.addView(Rows.sectionHeader(context, this.pal, "Motion"));
        Rows.Group group8 = new Rows.Group(context, this.pal);
        group8.add(new Rows.SwitchRow(context, this.pal, 13, "Settle-in", "Home icons ease in when you unlock or come back from an app", prefs.settleAnim(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.44
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.putBool("settle_anim", z);
            }
        }));
        group8.add(new Rows.SwitchRow(context, this.pal, 28, "Wallpaper parallax", "The wallpaper drifts as you swipe between pages, if it supports scrolling", prefs.parallax(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.45
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.putBool("wall_parallax", z);
                SettingsView.this.surface().updateWallpaperOffset(true);
            }
        }));
        group8.add(new Rows.SwitchRow(context, this.pal, 28, "Moving aurora", "The glow behind the feed, drawer and search drifts slowly; off keeps it still and saves a little battery", prefs.auroraMotion(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.46
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.putBool("aurora_motion", z);
                if (z) {
                    SettingsView.this.surface().resumeAurora();
                }
            }
        }));
        group8.add(new Rows.SwitchRow(context, this.pal, 35, "Charging glow", "A pulse of light rises through the dock when you plug in", prefs.getBool("charge_glow", true), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.47
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.putBool("charge_glow", z);
            }
        }));
        group8.add(new Rows.SwitchRow(context, this.pal, 21, "Glyph lift", "Opening an app from Home lifts its glyph off the glass first", prefs.launchLift(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.48
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.putBool("launch_lift", z);
            }
        }));
        group8.add(new Rows.SwitchRow(context, this.pal, 14, "Drawer wave", "Rows rise in a short wave as the app drawer opens", prefs.drawerWave(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.49
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.putBool("drawer_wave", z);
            }
        }));
        addGroup(group8);
        this.body.addView(Rows.footer(context, this.pal, "Android's own \"Remove animations\" setting turns all of these off."));
        this.body.addView(Rows.sectionHeader(context, this.pal, "General"));
        Rows.Group group9 = new Rows.Group(context, this.pal);
        group9.add(new Rows.SwitchRow(context, this.pal, 28, "Background blur", "Blur the wallpaper behind the drawer and feed", prefs.blur(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.50
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.setBlur(z);
                homeActivity.applyBlurPref();
            }
        }));
        group9.add(new Rows.SwitchRow(context, this.pal, 23, "Haptic feedback", null, prefs.haptics(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.SettingsView.51
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                prefs.setHaptics(z);
            }
        }));
        LinearLayout row10 = Rows.row(context, this.pal, 29, "Error log", "Crashes are kept here on the phone, to share if something breaks", false);
        Rows.addTrailing(row10, Rows.chevron(context, this.pal));
        row10.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SettingsView.52
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                ErrorLog.show(context);
            }
        });
        group9.add(row10);
        LinearLayout row11 = Rows.row(context, this.pal, 28, "Wallpaper", null, false);
        row11.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SettingsView.53
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                homeActivity.openWallpaper();
            }
        });
        group9.add(row11);
        LinearLayout row12 = Rows.row(context, this.pal, 13, "Default home app", "Make Prism your launcher", false);
        row12.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SettingsView.54
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                homeActivity.startSafely(new Intent("android.settings.HOME_SETTINGS"));
            }
        });
        group9.add(row12);
        LinearLayout row13 = Rows.row(context, this.pal, 3, "Reset Home layout", null, true);
        row13.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SettingsView.55
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Prompts.confirm(context, "Reset Home?", "Icons and widgets return to their defaults. Your apps are not affected.", "Reset", new Runnable() { // from class: app.personal.launcher.SettingsView.55.1
                    @Override // java.lang.Runnable
                    public void run() {
                        SettingsView.this.surface().resetHome();
                    }
                }).show();
            }
        });
        group9.add(row13);
        addGroup(group9);
        this.body.addView(Rows.sectionHeader(context, this.pal, "Backup"));
        Rows.Group group10 = new Rows.Group(context, this.pal);
        LinearLayout row14 = Rows.row(context, this.pal, 26, "Back up…", "Settings, Home layout, feeds, saved articles, custom icons", false);
        row14.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SettingsView.56
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Intent intent = new Intent("android.intent.action.CREATE_DOCUMENT");
                intent.addCategory("android.intent.category.OPENABLE");
                intent.setType("application/json");
                intent.putExtra("android.intent.extra.TITLE", "prism-backup.json");
                HomeActivity.I.startForResult(intent, SettingsView.REQ_BACKUP);
            }
        });
        group10.add(row14);
        LinearLayout row15 = Rows.row(context, this.pal, 25, "Restore…", "Replaces current settings and layout", false);
        row15.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SettingsView.57
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Intent intent = new Intent("android.intent.action.OPEN_DOCUMENT");
                intent.addCategory("android.intent.category.OPENABLE");
                intent.setType("*/*");
                HomeActivity.I.startForResult(intent, SettingsView.REQ_RESTORE);
            }
        });
        group10.add(row15);
        addGroup(group10);
        this.body.addView(Rows.footer(context, this.pal, "Widgets keep their place and size. After restoring onto a new install, tap each one on Home to set it up again."));
        TextView text = Ui.text(context, "Prism Launcher 3.13.1", 12.5f, this.pal.text3, null);
        text.setGravity(17);
        text.setPadding(0, Util.dp(context, 26.0f), 0, 0);
        this.body.addView(text, new LinearLayout.LayoutParams(-1, -2));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public String doubleTapSummary() {
        String doubleTap = LauncherApp.I.prefs.doubleTap();
        if ("off".equals(doubleTap)) {
            return "Off";
        }
        if ("assist".equals(doubleTap)) {
            return "System assistant";
        }
        if (!doubleTap.startsWith("app:")) {
            return "Automatic";
        }
        String substring = doubleTap.substring(4);
        int lastIndexOf = substring.lastIndexOf(124);
        if (lastIndexOf > 0) {
            try {
                AppEntry find = LauncherApp.I.apps.find(substring.substring(0, lastIndexOf), null, Long.parseLong(substring.substring(lastIndexOf + 1)));
                if (find != null) {
                    return find.label;
                }
            } catch (NumberFormatException e) {
            }
        }
        return "App missing";
    }

    private String feedSummary() {
        int feedCount = LauncherApp.I.feedDb.feedCount();
        if (feedCount == 0) {
            return "No subscriptions yet";
        }
        return feedCount + (feedCount == 1 ? " subscription" : " subscriptions");
    }

    private View findRow(ViewGroup viewGroup, String str) {
        View findText = findText(viewGroup, str);
        if (findText == null) {
            return null;
        }
        while ((findText.getParent() instanceof View) && findText.getParent() != this.body && !(findText.getParent() instanceof Rows.Group)) {
            findText = (View) findText.getParent();
        }
        return findText;
    }

    private static TextView findText(ViewGroup viewGroup, String str) {
        TextView findText;
        int i = 0;
        while (true) {
            int i2 = i;
            if (i2 >= viewGroup.getChildCount()) {
                return null;
            }
            View childAt = viewGroup.getChildAt(i2);
            if ((childAt instanceof TextView) && str.equalsIgnoreCase(String.valueOf(((TextView) childAt).getText()))) {
                return (TextView) childAt;
            }
            if ((childAt instanceof ViewGroup) && (findText = findText((ViewGroup) childAt, str)) != null) {
                return findText;
            }
            i = i2 + 1;
        }
    }

    private String folderSummary() {
        int size = FileIndex.roots().size();
        if (size == 0) {
            return "None chosen";
        }
        return size + (size == 1 ? " folder" : " folders");
    }

    private String hiddenSummary() {
        int size = LauncherApp.I.apps.hiddenApps().size();
        if (size == 0) {
            return "None hidden";
        }
        return size + (size == 1 ? " app" : " apps");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public String packSummary() {
        String pack = Customize.pack();
        if (pack == null || pack.length() == 0) {
            return "None";
        }
        for (Customize.Pack pack2 : packs()) {
            if (pack2.pkg.equals(pack)) {
                return pack2.label;
            }
        }
        return "None";
    }

    private List<Customize.Pack> packs() {
        if (this.packs == null) {
            this.packs = Customize.packs(getContext());
        }
        return this.packs;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void refreshBadgeRow() {
        if (this.badgeVal != null) {
            this.badgeVal.setText(badgeStyleName());
        }
        if (this.badgeRow != null) {
            String badgeSummary = badgeSummary();
            Rows.setSub(this.badgeRow, badgeSummary == null ? "" : badgeSummary);
            View findViewWithTag = this.badgeRow.findViewWithTag("sub");
            if (findViewWithTag != null) {
                findViewWithTag.setVisibility(badgeSummary == null ? 8 : 0);
            }
        }
    }

    private static LinearLayout segRow(Context context, String str, String[] strArr, int i, Rows.Choice choice) {
        Pal pal = HomeActivity.I.panePal;
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(Util.dp(context, 16.0f), Util.dp(context, 12.0f), Util.dp(context, 16.0f), Util.dp(context, 12.0f));
        linearLayout.addView(Ui.text(context, str, 16.0f, pal.text, Ui.medium()));
        Rows.Segmented segmented = new Rows.Segmented(context, pal, strArr, i, choice);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, Util.dp(context, 34.0f));
        layoutParams.topMargin = Util.dp(context, 10.0f);
        linearLayout.addView(segmented, layoutParams);
        return linearLayout;
    }

    private static void setSub(View view, String str) {
        if (view == null) {
            return;
        }
        View findViewWithTag = view.findViewWithTag("sub");
        if (findViewWithTag instanceof TextView) {
            ((TextView) findViewWithTag).setText(str);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showBadges() {
        final Context context = getContext();
        Sheet sheet = new Sheet(context, "Notification badges");
        int style = Badges.style();
        String[] strArr = {"Numbers", "Dots", "Off"};
        int[] iArr = {2, 1, 0};
        int i = 0;
        while (true) {
            int i2 = i;
            if (i2 >= 3) {
                break;
            }
            final int i3 = iArr[i2];
            sheet.row(i3 == style ? 5 : 0, strArr[i2], i2 == 0 ? "How many notifications are waiting" : i2 == 1 ? "Just a dot" : null, false, new Runnable() { // from class: app.personal.launcher.SettingsView.58
                @Override // java.lang.Runnable
                public void run() {
                    Badges.setStyle(i3);
                    SettingsView.this.refreshBadgeRow();
                    if (i3 == 0 || Badges.hasAccess(context)) {
                        return;
                    }
                    SettingsView.this.askAccess();
                }
            });
            i = i2 + 1;
        }
        if (style != 0) {
            boolean badgeRed = LauncherApp.I.prefs.badgeRed();
            sheet.add(Rows.sectionHeader(context, this.pal, "Colour"));
            sheet.row(!badgeRed ? 5 : 0, "Accent gradient", "Your glyph colours, with a soft glow", false, new Runnable() { // from class: app.personal.launcher.SettingsView.59
                @Override // java.lang.Runnable
                public void run() {
                    LauncherApp.I.prefs.putBool("badge_red", false);
                    Badges.redraw();
                }
            });
            sheet.row(badgeRed ? 5 : 0, "Classic red", null, false, new Runnable() { // from class: app.personal.launcher.SettingsView.60
                @Override // java.lang.Runnable
                public void run() {
                    LauncherApp.I.prefs.putBool("badge_red", true);
                    Badges.redraw();
                }
            });
        }
        if (style != 0 && !Badges.hasAccess(context)) {
            sheet.row(22, "Allow notification access…", "Prism only counts notifications; it never reads them", false, new Runnable() { // from class: app.personal.launcher.SettingsView.61
                @Override // java.lang.Runnable
                public void run() {
                    SettingsView.this.askAccess();
                }
            });
        }
        sheet.show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showDoubleTap() {
        final Context context = getContext();
        final Prefs prefs = LauncherApp.I.prefs;
        Sheet sheet = new Sheet(context, "Double-tap Home");
        sheet.row(9, "Automatic", "Claude if installed, otherwise the system assistant", false, new Runnable() { // from class: app.personal.launcher.SettingsView.3
            @Override // java.lang.Runnable
            public void run() {
                prefs.setDoubleTap("auto");
                SettingsView.this.dtVal.setText(SettingsView.this.doubleTapSummary());
            }
        });
        sheet.row(9, "System assistant", "Whatever assistant Android has set", false, new Runnable() { // from class: app.personal.launcher.SettingsView.4
            @Override // java.lang.Runnable
            public void run() {
                prefs.setDoubleTap("assist");
                SettingsView.this.dtVal.setText(SettingsView.this.doubleTapSummary());
            }
        });
        sheet.row(11, "Choose an app…", null, false, new Runnable() { // from class: app.personal.launcher.SettingsView.5
            @Override // java.lang.Runnable
            public void run() {
                HomeActivity.I.pushPane(new AppPickerPane(context, "Double-tap opens", new AppPickerPane.Picked() { // from class: app.personal.launcher.SettingsView.5.1
                    @Override // app.personal.launcher.AppPickerPane.Picked
                    public void onPicked(AppEntry appEntry) {
                        prefs.setDoubleTap("app:" + appEntry.pkg + "|" + appEntry.serial);
                        SettingsView.this.dtVal.setText(SettingsView.this.doubleTapSummary());
                    }
                }));
            }
        });
        sheet.row(2, "Off", null, false, new Runnable() { // from class: app.personal.launcher.SettingsView.6
            @Override // java.lang.Runnable
            public void run() {
                prefs.setDoubleTap("off");
                SettingsView.this.dtVal.setText(SettingsView.this.doubleTapSummary());
            }
        });
        sheet.show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showEngines(final TextView textView) {
        final Context context = getContext();
        Sheet sheet = new Sheet(context, "Search engine");
        String engine = LauncherApp.I.prefs.engine();
        for (final SearchEngines.Engine engine2 : SearchEngines.ALL) {
            sheet.row(engine2.id.equals(engine) ? 5 : 0, engine2.id.equals("custom") ? "Custom…" : engine2.name, engine2.id.equals("custom") ? "Use your own address, e.g. a SearXNG instance" : null, false, new Runnable() { // from class: app.personal.launcher.SettingsView.62
                @Override // java.lang.Runnable
                public void run() {
                    if (engine2.id.equals("custom")) {
                        Prompts.text(context, "Custom search", "https://example.com/search?q=%s", LauncherApp.I.prefs.customEngine(), "Use", new Prompts.TextCallback() { // from class: app.personal.launcher.SettingsView.62.1
                            @Override // app.personal.launcher.Prompts.TextCallback
                            public void onText(String str) {
                                if (str.length() == 0) {
                                    return;
                                }
                                if (!str.startsWith("http")) {
                                    str = "https://" + str;
                                }
                                LauncherApp.I.prefs.setCustomEngine(str);
                                LauncherApp.I.prefs.setEngine("custom");
                                textView.setText(SearchEngines.displayName(SearchEngines.current()));
                            }
                        }).show();
                    } else {
                        LauncherApp.I.prefs.setEngine(engine2.id);
                        textView.setText(SearchEngines.displayName(engine2));
                    }
                }
            });
        }
        sheet.show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showFolders() {
        final Context context = getContext();
        Sheet sheet = new Sheet(context, "Folders to search");
        for (final String str : FileIndex.roots()) {
            sheet.row(12, FileIndex.label(str), "Tap to stop searching this folder", true, new Runnable() { // from class: app.personal.launcher.SettingsView.63
                @Override // java.lang.Runnable
                public void run() {
                    FileIndex.removeRoot(context, str);
                }
            });
        }
        sheet.row(7, "Add Folder…", "Downloads, Documents, anywhere", false, new Runnable() { // from class: app.personal.launcher.SettingsView.64
            @Override // java.lang.Runnable
            public void run() {
                HomeActivity.I.pickFolder();
            }
        });
        sheet.show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showPacks() {
        Context context = getContext();
        Sheet sheet = new Sheet(context, "Icon pack");
        sheet.row(2, "None", "Use the style chosen above", false, new Runnable() { // from class: app.personal.launcher.SettingsView.1
            @Override // java.lang.Runnable
            public void run() {
                Customize.setPack(null);
                SettingsView.this.packVal.setText(SettingsView.this.packSummary());
                CustomizeSheet.applyAll();
            }
        });
        for (final Customize.Pack pack : packs()) {
            sheet.row(27, pack.label, null, false, new Runnable() { // from class: app.personal.launcher.SettingsView.2
                @Override // java.lang.Runnable
                public void run() {
                    Customize.setPack(pack.pkg);
                    SettingsView.this.packVal.setText(SettingsView.this.packSummary());
                    CustomizeSheet.applyAll();
                }
            });
        }
        if (packs().isEmpty()) {
            sheet.add(Rows.footer(context, this.pal, "No icon packs found. Install one (Lawnicons, Delta, Whicons…) and it will appear here. Apps a pack doesn't cover keep the normal style."));
        }
        sheet.show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public Drawable styleBg(int i) {
        Context context = getContext();
        boolean z = LauncherApp.I.prefs.iconMode() == i;
        return Gfx.stroked(z ? this.pal.accentSoft : this.pal.card, z ? this.pal.accent : this.pal.cardStroke, z ? Util.dpf(context, 2.0f) : Util.dpf(context, 0.8f), Util.dpf(context, 18.0f));
    }

    private LinearLayout styleCard(int i) {
        Context context = getContext();
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(1);
        linearLayout.setGravity(1);
        linearLayout.setPadding(Util.dp(context, 6.0f), Util.dp(context, 12.0f), Util.dp(context, 6.0f), Util.dp(context, 10.0f));
        linearLayout.setBackground(styleBg(i));
        LinearLayout linearLayout2 = new LinearLayout(context);
        linearLayout2.setOrientation(0);
        linearLayout2.setGravity(17);
        int i2 = 0;
        Iterator<AppEntry> it = LauncherApp.I.apps.visible().iterator();
        while (true) {
            int i3 = i2;
            if (!it.hasNext()) {
                break;
            }
            AppEntry next = it.next();
            if (i3 >= 2) {
                break;
            }
            Bitmap bitmap = LauncherApp.I.icons.get(next, i);
            ImageView imageView = new ImageView(context);
            imageView.setImageBitmap(bitmap);
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(Util.dp(context, 36.0f), Util.dp(context, 36.0f));
            layoutParams.leftMargin = Util.dp(context, 3.0f);
            layoutParams.rightMargin = Util.dp(context, 3.0f);
            linearLayout2.addView(imageView, layoutParams);
            i2 = i3 + 1;
        }
        linearLayout.addView(linearLayout2, new LinearLayout.LayoutParams(-2, -2));
        TextView text = Ui.text(context, STYLE_NAMES[i], 12.5f, this.pal.text, Ui.medium());
        text.setGravity(17);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-2, -2);
        layoutParams2.topMargin = Util.dp(context, 10.0f);
        linearLayout.addView(text, layoutParams2);
        linearLayout.setClickable(true);
        Ui.pressable(linearLayout);
        return linearLayout;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public HomeSurface surface() {
        return HomeActivity.I.surface;
    }

    private void syncNoteBar() {
        if (this.noteBarRow == null || this.noteBarRow.sw.isChecked() == NoteBar.on(getContext())) {
            return;
        }
        this.noteBarRow.sw.setChecked(NoteBar.on(getContext()), true);
    }

    void focusOn(String str) {
        final View findRow = findRow(this.body, str);
        if (findRow == null) {
            return;
        }
        View view = findRow;
        int i = 0;
        while (view != null && view != this.body) {
            i += view.getTop();
            view = view.getParent() instanceof View ? (View) view.getParent() : null;
        }
        this.scroll.smoothScrollTo(0, Math.max(0, i - Util.dp(getContext(), 120.0f)));
        final Drawable background = findRow.getBackground();
        final GradientDrawable round = Gfx.round(Util.withAlpha(this.pal.accent, 0), Util.dpf(getContext(), 12.0f));
        findRow.setBackground(round);
        ValueAnimator ofFloat = ValueAnimator.ofFloat(0.0f, 1.0f);
        ofFloat.setDuration(1400L);
        ofFloat.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: app.personal.launcher.SettingsView.68
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public void onAnimationUpdate(ValueAnimator valueAnimator) {
                round.setColor(Util.withAlpha(SettingsView.this.pal.accent, Math.round(((float) Math.sin(3.141592653589793d * ((Float) valueAnimator.getAnimatedValue()).floatValue())) * 80.0f)));
            }
        });
        ofFloat.addListener(new AnimatorListenerAdapter() { // from class: app.personal.launcher.SettingsView.69
            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationEnd(Animator animator) {
                findRow.setBackground(background);
            }
        });
        ofFloat.setStartDelay(250L);
        ofFloat.start();
    }

    @Override // app.personal.launcher.Pane
    public void onPermissionResult(int i, String[] strArr, int[] iArr) {
        super.onPermissionResult(i, strArr, iArr);
        syncNoteBar();
    }

    @Override // app.personal.launcher.Pane
    public boolean onResult(final int i, int i2, Intent intent) {
        if (i != REQ_BACKUP && i != REQ_RESTORE) {
            return false;
        }
        if (i2 != -1 || intent == null || intent.getData() == null) {
            return true;
        }
        final Uri data = intent.getData();
        final Context applicationContext = getContext().getApplicationContext();
        Notes.flush();
        LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.SettingsView.65
            /* JADX WARN: Removed duplicated region for block: B:43:0x0058  */
            /* JADX WARN: Removed duplicated region for block: B:45:0x00c8  */
            @Override // java.lang.Runnable
            /*
                Code decompiled incorrectly, please refer to instructions dump.
                To view partially-correct add '--show-bad-code' argument
            */
            public void run() {
                /*
                    r6 = this;
                    r0 = 0
                    int r1 = r2     // Catch: java.lang.Exception -> L44
                    r2 = 301(0x12d, float:4.22E-43)
                    if (r1 != r2) goto L6a
                    android.content.Context r1 = r3     // Catch: java.lang.Exception -> L44
                    org.json.JSONObject r1 = app.personal.launcher.Backup.build(r1)     // Catch: java.lang.Exception -> L44
                    java.lang.String r1 = r1.toString()     // Catch: java.lang.Exception -> L44
                    java.lang.String r2 = "UTF-8"
                    byte[] r1 = r1.getBytes(r2)     // Catch: java.lang.Exception -> L44
                    android.content.Context r2 = r3     // Catch: java.lang.Exception -> L44
                    android.content.ContentResolver r2 = r2.getContentResolver()     // Catch: java.lang.Exception -> L44
                    android.net.Uri r3 = r4     // Catch: java.lang.Exception -> L44
                    java.lang.String r4 = "wt"
                    java.io.OutputStream r2 = r2.openOutputStream(r3, r4)     // Catch: java.lang.Exception -> L44
                    r2.write(r1)     // Catch: java.lang.Throwable -> L3d
                    if (r2 == 0) goto L2d
                    r2.close()     // Catch: java.lang.Exception -> L44
                L2d:
                    java.lang.String r2 = "Backup saved"
                    r1 = r0
                L30:
                    app.personal.launcher.LauncherApp r0 = app.personal.launcher.LauncherApp.I
                    android.os.Handler r0 = r0.main
                    app.personal.launcher.SettingsView$65$1 r3 = new app.personal.launcher.SettingsView$65$1
                    r3.<init>()
                    r0.post(r3)
                    return
                L3d:
                    r1 = move-exception
                    if (r2 == 0) goto L43
                    r2.close()     // Catch: java.lang.Exception -> L44
                L43:
                    throw r1     // Catch: java.lang.Exception -> L44
                L44:
                    r1 = move-exception
                    app.personal.launcher.HomeModel.frozen = r0
                    java.lang.StringBuilder r2 = new java.lang.StringBuilder
                    r2.<init>()
                    java.lang.String r3 = "That didn’t work: "
                    java.lang.StringBuilder r2 = r2.append(r3)
                    java.lang.String r3 = r1.getMessage()
                    if (r3 != 0) goto Lc8
                    java.lang.Class r1 = r1.getClass()
                    java.lang.String r1 = r1.getSimpleName()
                L60:
                    java.lang.StringBuilder r1 = r2.append(r1)
                    java.lang.String r2 = r1.toString()
                    r1 = r0
                    goto L30
                L6a:
                    android.content.Context r1 = r3     // Catch: java.lang.Exception -> L44
                    android.content.ContentResolver r1 = r1.getContentResolver()     // Catch: java.lang.Exception -> L44
                    android.net.Uri r2 = r4     // Catch: java.lang.Exception -> L44
                    java.io.InputStream r2 = r1.openInputStream(r2)     // Catch: java.lang.Exception -> L44
                    java.io.ByteArrayOutputStream r1 = new java.io.ByteArrayOutputStream     // Catch: java.lang.Exception -> L44
                    r1.<init>()     // Catch: java.lang.Exception -> L44
                    r3 = 16384(0x4000, float:2.2959E-41)
                    byte[] r3 = new byte[r3]     // Catch: java.lang.Throwable -> L8a
                L7f:
                    int r4 = r2.read(r3)     // Catch: java.lang.Throwable -> L8a
                    if (r4 <= 0) goto L91
                    r5 = 0
                    r1.write(r3, r5, r4)     // Catch: java.lang.Throwable -> L8a
                    goto L7f
                L8a:
                    r1 = move-exception
                    if (r2 == 0) goto L90
                    r2.close()     // Catch: java.lang.Exception -> L44
                L90:
                    throw r1     // Catch: java.lang.Exception -> L44
                L91:
                    if (r2 == 0) goto L96
                    r2.close()     // Catch: java.lang.Exception -> L44
                L96:
                    android.content.Context r2 = r3     // Catch: java.lang.Exception -> L44
                    org.json.JSONObject r3 = new org.json.JSONObject     // Catch: java.lang.Exception -> L44
                    java.lang.String r4 = new java.lang.String     // Catch: java.lang.Exception -> L44
                    byte[] r1 = r1.toByteArray()     // Catch: java.lang.Exception -> L44
                    java.lang.String r5 = "UTF-8"
                    r4.<init>(r1, r5)     // Catch: java.lang.Exception -> L44
                    r3.<init>(r4)     // Catch: java.lang.Exception -> L44
                    java.lang.String r1 = app.personal.launcher.Backup.restore(r2, r3)     // Catch: java.lang.Exception -> L44
                    if (r1 != 0) goto Lb4
                    java.lang.String r0 = "Restored"
                Lb0:
                    r1 = 1
                    r2 = r0
                    goto L30
                Lb4:
                    java.lang.StringBuilder r2 = new java.lang.StringBuilder     // Catch: java.lang.Exception -> L44
                    r2.<init>()     // Catch: java.lang.Exception -> L44
                    java.lang.String r3 = "Restored, except "
                    java.lang.StringBuilder r2 = r2.append(r3)     // Catch: java.lang.Exception -> L44
                    java.lang.StringBuilder r1 = r2.append(r1)     // Catch: java.lang.Exception -> L44
                    java.lang.String r0 = r1.toString()     // Catch: java.lang.Exception -> L44
                    goto Lb0
                Lc8:
                    java.lang.String r1 = r1.getMessage()
                    goto L60
                */
                throw new UnsupportedOperationException("Method not decompiled: app.personal.launcher.SettingsView.AnonymousClass65.run():void");
            }
        });
        return true;
    }

    @Override // app.personal.launcher.Pane
    public void onShown() {
        super.onShown();
        if (this.pendingFocus != null) {
            focusOn(this.pendingFocus);
            this.pendingFocus = null;
        }
        if (this.restoreScrollY >= 0) {
            final int i = this.restoreScrollY;
            this.restoreScrollY = -1;
            this.scroll.post(new Runnable() { // from class: app.personal.launcher.SettingsView.66
                @Override // java.lang.Runnable
                public void run() {
                    SettingsView.this.scroll.scrollTo(0, i);
                }
            });
        }
    }

    @Override // app.personal.launcher.Pane
    public void onUncovered() {
        setSub(this.hiddenRow, hiddenSummary());
        setSub(this.foldersRow, folderSummary());
        setSub(this.feedsRow, feedSummary());
        syncNoteBar();
    }

    @Override // android.view.View
    protected void onWindowVisibilityChanged(int i) {
        super.onWindowVisibilityChanged(i);
        if (i == 0) {
            refreshBadgeRow();
        }
    }
}
