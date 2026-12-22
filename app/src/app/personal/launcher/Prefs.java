package app.personal.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public final class Prefs {
    public static final int ICON_ORIGINAL = 0, ICON_THEMED = 1, ICON_GLASS = 2;
    public static final int THEME_CYAN = 0, THEME_MY = 1, THEME_MONO = 2;
    /** Moonglass palettes: Selenite (the default), Moonstone, Holo. The Theme setting offers exactly these. */
    public static final int PAL_SELENITE = 0, PAL_MOONSTONE = 1, PAL_HOLO = 2;
    public static final int DRAWER_CATEGORIES = 0, DRAWER_ALPHA = 1, DRAWER_CHIPS = 2, DRAWER_WAVE = 3;

    private final SharedPreferences sp;

    // Values read while drawing (every frame, for every icon) are kept in fields. A change
    // listener refreshes them whenever anything writes the file, including a backup restore.
    private static final Set<String> CACHED = new HashSet<String>(java.util.Arrays.asList(
            "icon_mode", "label_size", "badges", "blur", "tilt_glass", "hidden",
            "glass_look", "glass_tint", "icon_depth", "shimmer", "reflection", "badge_red"));
    private volatile int iconMode, labelSize, badges, glassLook, shimmer, reflection;
    private volatile boolean blur, tilt, depth, badgeRed;
    private volatile Set<String> hidden;
    private final SharedPreferences.OnSharedPreferenceChangeListener watcher =
            new SharedPreferences.OnSharedPreferenceChangeListener() {
                @Override
                public void onSharedPreferenceChanged(SharedPreferences p, String key) {
                    if (key == null || CACHED.contains(key)) reloadCache();
                }
            };

    public Prefs(Context c) {
        sp = c.getSharedPreferences("prism", Context.MODE_PRIVATE);
        // 4.0, the Discovery look: a dock that followed the icon look moves to the floating panel once (Colours & Gradient › Dock puts it back)
        if (!sp.getBoolean("disc_look_4", false)) {
            SharedPreferences.Editor e = sp.edit().putBoolean("disc_look_4", true);
            if (sp.getInt("dock_style", DOCK_MATCH) == DOCK_MATCH) e.putInt("dock_style", DOCK_PANEL);
            e.apply();
        }
        // 5.0, Skyglass: Ev's picks from the Skyglass board, once. Icons become Skyglass (no tile,
        // aurora glass glyphs), names on Home are hidden, and the drawer is Chips with categories off; the looks no longer offered (Orbs,
        // HUD, Engraved) move to Skyglass. All of it can be changed back in Settings.
        if (!sp.getBoolean("skyglass_50", false)) {
            sp.edit().putBoolean("skyglass_50", true)
                    .putInt("icon_mode", ICON_GLASS).putBoolean("glass_tint", true)
                    .putInt("glass_look", IconStore.LOOK_SKYGLASS)
                    .putBoolean("labels", false)
                    .putInt("drawer_mode", DRAWER_CHIPS).putBoolean("drawer_categories", false).apply();
        }
        // 5.1, Moonglass: the Theme setting now picks a Moonglass palette. Cyan and Material You
        // become Selenite (the default); Mono, the silvery one, becomes Moonstone. Once.
        if (!sp.getBoolean("moonglass_51", false)) {
            int old = sp.getInt("theme", THEME_CYAN);
            sp.edit().putBoolean("moonglass_51", true)
                    .putInt("palette", old == THEME_MONO ? PAL_MOONSTONE : PAL_SELENITE).apply();
        }
        // 5.2, Duskfall: launcher icons become folded gradient artwork on raised tiles (the Duskfall
        // look) for anyone on Skyglass, the look Moonglass used. Other looks stay as chosen. Once.
        if (!sp.getBoolean("duskfall_52", false)) {
            android.content.SharedPreferences.Editor e = sp.edit().putBoolean("duskfall_52", true);
            if (sp.getInt("glass_look", IconStore.LOOK_SKYGLASS) == IconStore.LOOK_SKYGLASS) e.putInt("glass_look", IconStore.LOOK_DUSKFALL);
            e.apply();
        }
        // 5.2.1: fewer icon settings. Uniform tiles, Tinted glyphs and Gradient glyphs are always on,
        // icon packs are gone, and six glass looks were taken out (offered() moves them to Chrome).
        // The old values are cleared once, so nothing stale is left behind.
        if (!sp.getBoolean("simple_icons_521", false)) {
            int look = sp.getInt("glass_look", IconStore.LOOK_DUSKFALL);
            sp.edit().putBoolean("simple_icons_521", true).remove("uniform_icons").remove("glass_tint")
                    .remove("glass_gradient").remove("icon_pack").putInt("glass_look", offered(look)).apply();
        }
        // 5.3: the Two-tone icons, the Outline Glass dock and the Letter Wave drawer, once. Everything
        // they replace is still in Settings.
        if (!sp.getBoolean("twotone_53", false)) {
            sp.edit().putBoolean("twotone_53", true).putInt("icon_mode", ICON_GLASS)
                    .putInt("glass_look", IconStore.LOOK_TWOTONE)
                    .putInt("dock_style", DOCK_OUTLINE)
                    .putInt("drawer_mode", DRAWER_WAVE).apply();
        }
        reloadCache();
        sp.registerOnSharedPreferenceChangeListener(watcher);
    }

    private void reloadCache() {
        iconMode = sp.getInt("icon_mode", ICON_GLASS);
        labelSize = Math.max(10, Math.min(16, sp.getInt("label_size", 12)));
        badges = sp.getInt("badges", 2);
        blur = sp.getBoolean("blur", true);
        tilt = sp.getBoolean("tilt_glass", true);
        glassLook = offered(sp.getInt("glass_look", IconStore.LOOK_TWOTONE));
        depth = sp.getBoolean("icon_depth", true);
        shimmer = Math.max(0, Math.min(100, sp.getInt("shimmer", 50)));
        reflection = Math.max(0, Math.min(100, sp.getInt("reflection", 35)));
        badgeRed = sp.getBoolean("badge_red", false);
        hidden = Collections.unmodifiableSet(new HashSet<String>(sp.getStringSet("hidden", Collections.<String>emptySet())));
    }

    public int iconMode() { return iconMode; }
    public void setIconMode(int m) { iconMode = m; sp.edit().putInt("icon_mode", m).apply(); }

    /** The Moonglass palette: Selenite (default), Moonstone or Holo (Settings › Home Screen › Theme). */
    public int palette() { return Math.max(0, Math.min(2, sp.getInt("palette", PAL_SELENITE))); }
    public void setPalette(int t) { sp.edit().putInt("palette", t).apply(); }

    public boolean clockHeader() { return sp.getBoolean("clock_header", true); }
    public void setClockHeader(boolean b) { sp.edit().putBoolean("clock_header", b).apply(); }

    public boolean searchPill() { return sp.getBoolean("search_pill", true); }
    public void setSearchPill(boolean b) { sp.edit().putBoolean("search_pill", b).apply(); }

    /** The drawer's layout: Letters (Letter Wave and Wheel; the default since 5.3), Chips (one grid with chips above), Groups (DRAWER_CATEGORIES) or A–Z. */
    public int drawerMode() { return Math.max(0, Math.min(3, sp.getInt("drawer_mode", DRAWER_WAVE))); }
    public void setDrawerMode(int m) { sp.edit().putInt("drawer_mode", m).apply(); }

    /** Which of Prism's own wallpapers was last chosen ({@link Scenes}), and whether one is showing now. */
    public int scene() { return Math.max(0, Math.min(3, sp.getInt("wall_scene", 0))); }
    public void setScene(int s) { sp.edit().putInt("wall_scene", s).apply(); }
    public boolean sceneOn() { return sp.getBoolean("wall_scene_on", false); }
    public void setSceneOn(boolean b) { sp.edit().putBoolean("wall_scene_on", b).apply(); }

    /** The Cut Glass numerals on the lock screen, drawn by Prism's own wallpaper. */
    public boolean lockClock() { return sp.getBoolean("lock_clock", false); }

    /** Letters: whether the drawer was last on the Wheel (false: on Letter Wave). */
    public boolean drawerWheel() { return sp.getBoolean("drawer_wheel", false); }
    public void setDrawerWheel(boolean b) { sp.edit().putBoolean("drawer_wheel", b).apply(); }

    /**
     * Glass and Material You icons use one neutral tile for every app, extracting the glyph from
     * tile-style icons. Always on since 5.2.1 (it was a switch, Uniform tiles).
     */
    public boolean uniformIcons() { return true; }
    /** Glass tiles with every glyph drawn in the accent colour. Always on since 5.2.1 (was Tinted glyphs). */
    public boolean glassTint() { return true; }
    /** Noctilucent Glow behind Prism's own screens (dark mode only). */
    public boolean glow() { return sp.getBoolean("glow", true); }
    public void setGlow(boolean b) { sp.edit().putBoolean("glow", b).apply(); }
    /** Tinted glyphs blend the accent into a second hue. Always on since 5.2.1 (was Gradient glyphs). */
    public boolean glassGradient() { return true; }
    // glyph colours (see Tint)
    public int glyphHueA() { return sp.getInt("glyph_hue_a", -1); }
    public int glyphHueB() { return sp.getInt("glyph_hue_b", -1); }
    public int glyphVivid() { return Math.max(0, Math.min(100, sp.getInt("glyph_vivid", 60))); }
    public int glyphStrength() { return Math.max(0, Math.min(100, sp.getInt("glyph_strength", 100))); }
    public int glyphGlow() { return Math.max(0, Math.min(100, sp.getInt("glyph_glow", 45))); }
    public int glyphDirection() { return Math.max(0, Math.min(2, sp.getInt("glyph_dir", 0))); }
    public void setGlyph(String key, int v) { sp.edit().putInt(key, v).apply(); Tint.changed(); }
    public void resetGlyphColours() {
        sp.edit().remove("glyph_hue_a").remove("glyph_hue_b").remove("glyph_vivid").remove("glyph_strength")
                .remove("glyph_glow").remove("glyph_dir").apply();
        Tint.changed();
    }
    /** Whether the drawer shows the Private section (toggled from the drawer's menu). */
    public boolean privateShown() { return sp.getBoolean("private_shown", true); }
    public void setPrivateShown(boolean b) { sp.edit().putBoolean("private_shown", b).apply(); }
    /** Private space folded down to its header in the drawer (without locking it). */
    public boolean privateMin() { return sp.getBoolean("private_min", false); }
    public void setPrivateMin(boolean b) { sp.edit().putBoolean("private_min", b).apply(); }
    /** Quick note: new lines at the top of the note (false: at the bottom, the default since 3.13.1). */
    public boolean noteTop() { return sp.getBoolean("qn_top", false); }
    public void setNoteTop(boolean b) { sp.edit().putBoolean("qn_top", b).apply(); }
    /** Quick note notification with a Jot reply box. */
    public boolean noteBar() { return sp.getBoolean("qn_bar", false); }
    public void setNoteBar(boolean b) { sp.edit().putBoolean("qn_bar", b).apply(); }
    /** The drawer's search and category chips sit in a glass dock at the bottom. */
    public boolean drawerSearchBottom() { return sp.getBoolean("drawer_search_bottom", true); }
    public void setDrawerSearchBottom(boolean b) { sp.edit().putBoolean("drawer_search_bottom", b).apply(); }

    public int drawerColumns() { return Math.max(3, Math.min(6, sp.getInt("drawer_cols", 4))); }
    public void setDrawerColumns(int n) { sp.edit().putInt("drawer_cols", n).apply(); }

    public int homeCols() { return Math.max(3, Math.min(6, sp.getInt("home_cols", 4))); }
    public void setHomeCols(int n) { sp.edit().putInt("home_cols", n).apply(); }
    public int homeRows() { return Math.max(4, Math.min(8, sp.getInt("home_rows", 6))); }
    public void setHomeRows(int n) { sp.edit().putInt("home_rows", n).apply(); }

    public int iconSizeDp() { return Math.max(44, Math.min(72, sp.getInt("icon_size", 60))); }
    public void setIconSizeDp(int n) { sp.edit().putInt("icon_size", n).apply(); }
    public int labelSizeSp() { return labelSize; }
    public void setLabelSizeSp(int n) { labelSize = Math.max(10, Math.min(16, n)); sp.edit().putInt("label_size", n).apply(); }

    /** "off", "auto" (Claude if installed, else the system assistant), "assist", or "app:<package>|<profile serial>". */
    public String doubleTap() { return sp.getString("double_tap", "auto"); }
    public void setDoubleTap(String v) { sp.edit().putString("double_tap", v).apply(); }

    public boolean folders() { return sp.getBoolean("folders", true); }
    public void setFolders(boolean b) { sp.edit().putBoolean("folders", b).apply(); }

    public boolean labels() { return sp.getBoolean("labels", true); }
    public void setLabels(boolean b) { sp.edit().putBoolean("labels", b).apply(); }

    public boolean blur() { return blur; }
    public boolean tilt() { return tilt; }
    public int badges() { return badges; }
    public void setBlur(boolean b) { blur = b; sp.edit().putBoolean("blur", b).apply(); }

    public boolean haptics() { return sp.getBoolean("haptics", true); }
    /** Glyphs float above the glass and shift with tilt (needs tilt-reactive glass). */
    public boolean depth() { return depth; }
    /** Home icons ease in after unlocking or returning from an app. */
    public boolean settleAnim() { return sp.getBoolean("settle_anim", true); }
    /** The wallpaper drifts as you swipe between Home pages. */
    public boolean parallax() { return sp.getBoolean("wall_parallax", true); }
    /** The look of tinted glass icons (IconStore.LOOK_*). */
    public int glassLook() { return glassLook; }
    public void setGlassLook(int l) { glassLook = offered(l); sp.edit().putInt("glass_look", glassLook).apply(); }

    /**
     * A look that is still offered. Smoked, Clear, Frosted, Holographic, Floating and Prism (taken out
     * in 5.2.1) become Chrome, the nearest tile look kept; anything else (Orbs, HUD, Engraved,
     * unknown) becomes Duskfall.
     */
    static int offered(int l) {
        for (int k : IconStore.LOOK_ORDER) if (k == l) return l;
        switch (l) {
            case IconStore.LOOK_SMOKED: case IconStore.LOOK_CLEAR: case IconStore.LOOK_FROSTED:
            case IconStore.LOOK_HOLO: case IconStore.LOOK_FLOATING: case IconStore.LOOK_PRISM:
                return IconStore.LOOK_CHROME;
            default:
                return IconStore.LOOK_DUSKFALL;
        }
    }
    /** The drawer groups apps into categories with chips (off: one grid of all apps). */
    public boolean drawerCategories() { return sp.getBoolean("drawer_categories", true); }
    /** The aurora glows behind the feed, drawer and search drift slowly (off: they stay still). */
    public boolean auroraMotion() { return sp.getBoolean("aurora_motion", true); }
    /** Drawer rows rise in a short wave as it opens. */
    public boolean drawerWave() { return sp.getBoolean("drawer_wave", true); }
    /** Tilt shimmer strength, 0 (off) to 100: a band of light sweeps the icons as the phone moves. */
    public int shimmer() { return shimmer; }
    /** Floor reflection strength under Home and dock icons, 0 (off) to 100. */
    public int reflection() { return reflection; }
    /** Dock styles: follow the icon look, the classic smoked panel, no panel, Discovery's floating panel, or Outline Glass (the default since 5.3). */
    public static final int DOCK_MATCH = 0, DOCK_CLASSIC = 1, DOCK_HIDDEN = 2, DOCK_PANEL = 3, DOCK_OUTLINE = 4;
    public int dockStyle() { return Math.max(0, Math.min(4, sp.getInt("dock_style", DOCK_OUTLINE))); }
    /** How strongly the dock panel shows, 0 to 100 (60 is the original). */
    public int dockStrength() { return Math.max(0, Math.min(100, sp.getInt("dock_strength", 60))); }
    /** Each kind of app takes its own part of the gradient. */
    public boolean categoryHues() { return sp.getBoolean("category_hues", false); }
    /** Opening an app lifts its glyph off the glass first. */
    public boolean launchLift() { return sp.getBoolean("launch_lift", true); }
    /** Classic red badges instead of the accent gradient. */
    public boolean badgeRed() { return badgeRed; }
    public void setHaptics(boolean b) { sp.edit().putBoolean("haptics", b).apply(); }

    /** A copy you can change and pass to {@link #setHidden}. */
    public Set<String> hidden() {
        return new HashSet<String>(hidden);
    }

    /** Read-only, no copying: for checks in loops. */
    public Set<String> hiddenView() {
        return hidden;
    }

    public void setHidden(Set<String> s) {
        hidden = Collections.unmodifiableSet(new HashSet<String>(s));
        sp.edit().putStringSet("hidden", new HashSet<String>(s)).apply();
    }

    public String engine() { return sp.getString("engine", "ddg"); }
    public void setEngine(String id) { sp.edit().putString("engine", id).apply(); }

    public String customEngine() { return sp.getString("engine_custom", "https://example.com/search?q=%s"); }
    public void setCustomEngine(String u) { sp.edit().putString("engine_custom", u).apply(); }

    public boolean webSuggestions() { return sp.getBoolean("web_suggest", false); }
    public void setWebSuggestions(boolean b) { sp.edit().putBoolean("web_suggest", b).apply(); }

    public boolean searchMessages() { return sp.getBoolean("s_msgs", true); }
    public void setSearchMessages(boolean b) { sp.edit().putBoolean("s_msgs", b).apply(); }

    public boolean searchFiles() { return sp.getBoolean("s_files", true); }
    public void setSearchFiles(boolean b) { sp.edit().putBoolean("s_files", b).apply(); }

    public boolean searchContacts() { return sp.getBoolean("s_contacts", true); }
    public void setSearchContacts(boolean b) { sp.edit().putBoolean("s_contacts", b).apply(); }

    public String homeJson() { return sp.getString("home_json", null); }
    public void setHomeJson(String s) { sp.edit().putString("home_json", s).apply(); }

    public int feedIntervalMin() { return sp.getInt("feed_interval", 60); }
    public void setFeedIntervalMin(int m) { sp.edit().putInt("feed_interval", m).apply(); }

    public int readerTextSize() { return sp.getInt("reader_size", 18); }
    public void setReaderTextSize(int s) { sp.edit().putInt("reader_size", s).apply(); }

    /** Days to keep unsaved articles; 0 keeps everything. */
    public int feedRetentionDays() { return sp.getInt("feed_retention", 45); }
    public void setFeedRetentionDays(int d) { sp.edit().putInt("feed_retention", d).apply(); }

    public boolean feedImages() { return sp.getBoolean("feed_images", true); }
    public void setFeedImages(boolean b) { sp.edit().putBoolean("feed_images", b).apply(); }

    /** For parts that keep a few values of their own (the timer). */
    SharedPreferences raw() { return sp; }
    public java.util.Map<String, ?> all() { return sp.getAll(); }

    public SharedPreferences.Editor edit() { return sp.edit(); }

    public int getInt(String k, int d) { return sp.getInt(k, d); }
    public void putInt(String k, int v) {
        sp.edit().putInt(k, v).apply();
        // apply() updates memory at once, so the cached copy can be read back right away
        if (CACHED.contains(k)) reloadCache();
    }
    public String getString(String k, String d) { return sp.getString(k, d); }
    public void putString(String k, String v) { sp.edit().putString(k, v).apply(); }
    public boolean getBool(String k, boolean d) { return sp.getBoolean(k, d); }
    public void putBool(String k, boolean v) {
        sp.edit().putBoolean(k, v).apply();
        if (CACHED.contains(k)) reloadCache();
    }
}
