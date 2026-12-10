package app.personal.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/* loaded from: classes.dex */
public final class Prefs {
    private static final Set<String> CACHED = new HashSet(Arrays.asList("icon_mode", "label_size", "badges", "blur", "tilt_glass", "hidden", "glass_look", "glass_tint", "icon_depth", "shimmer", "reflection", "badge_red"));
    public static final int DOCK_CLASSIC = 1;
    public static final int DOCK_HIDDEN = 2;
    public static final int DOCK_MATCH = 0;
    public static final int DRAWER_ALPHA = 1;
    public static final int DRAWER_CATEGORIES = 0;
    public static final int ICON_GLASS = 2;
    public static final int ICON_ORIGINAL = 0;
    public static final int ICON_THEMED = 1;
    public static final int THEME_CYAN = 0;
    public static final int THEME_MONO = 2;
    public static final int THEME_MY = 1;
    private volatile boolean badgeRed;
    private volatile int badges;
    private volatile boolean blur;
    private volatile boolean depth;
    private volatile int glassLook;
    private volatile boolean glassTint;
    private volatile Set<String> hidden;
    private volatile int iconMode;
    private volatile int labelSize;
    private volatile int reflection;
    private volatile int shimmer;
    private final SharedPreferences sp;
    private volatile boolean tilt;
    private final SharedPreferences.OnSharedPreferenceChangeListener watcher = new SharedPreferences.OnSharedPreferenceChangeListener() { // from class: app.personal.launcher.Prefs.1
        @Override // android.content.SharedPreferences.OnSharedPreferenceChangeListener
        public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String str) {
            if (str == null || Prefs.CACHED.contains(str)) {
                Prefs.this.reloadCache();
            }
        }
    };

    public Prefs(Context context) {
        this.sp = context.getSharedPreferences("prism", 0);
        reloadCache();
        this.sp.registerOnSharedPreferenceChangeListener(this.watcher);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void reloadCache() {
        this.iconMode = this.sp.getInt("icon_mode", 2);
        this.labelSize = Math.max(10, Math.min(16, this.sp.getInt("label_size", 12)));
        this.badges = this.sp.getInt("badges", 2);
        this.blur = this.sp.getBoolean("blur", true);
        this.tilt = this.sp.getBoolean("tilt_glass", true);
        this.glassLook = Math.max(0, Math.min(11, this.sp.getInt("glass_look", 0)));
        this.glassTint = this.sp.getBoolean("glass_tint", true);
        this.depth = this.sp.getBoolean("icon_depth", true);
        this.shimmer = Math.max(0, Math.min(100, this.sp.getInt("shimmer", 50)));
        this.reflection = Math.max(0, Math.min(100, this.sp.getInt("reflection", 35)));
        this.badgeRed = this.sp.getBoolean("badge_red", false);
        this.hidden = Collections.unmodifiableSet(new HashSet(this.sp.getStringSet("hidden", Collections.emptySet())));
    }

    public Map<String, ?> all() {
        return this.sp.getAll();
    }

    public boolean auroraMotion() {
        return this.sp.getBoolean("aurora_motion", true);
    }

    public boolean badgeRed() {
        return this.badgeRed;
    }

    public int badges() {
        return this.badges;
    }

    public boolean blur() {
        return this.blur;
    }

    public boolean categoryHues() {
        return this.sp.getBoolean("category_hues", false);
    }

    public boolean clockHeader() {
        return this.sp.getBoolean("clock_header", true);
    }

    public String customEngine() {
        return this.sp.getString("engine_custom", "https://example.com/search?q=%s");
    }

    public boolean depth() {
        return this.depth;
    }

    public int dockStrength() {
        return Math.max(0, Math.min(100, this.sp.getInt("dock_strength", 60)));
    }

    public int dockStyle() {
        return Math.max(0, Math.min(2, this.sp.getInt("dock_style", 0)));
    }

    public String doubleTap() {
        return this.sp.getString("double_tap", "auto");
    }

    public boolean drawerCategories() {
        return this.sp.getBoolean("drawer_categories", true);
    }

    public int drawerColumns() {
        return Math.max(3, Math.min(6, this.sp.getInt("drawer_cols", 4)));
    }

    public int drawerMode() {
        return this.sp.getInt("drawer_mode", 0);
    }

    public boolean drawerSearchBottom() {
        return this.sp.getBoolean("drawer_search_bottom", true);
    }

    public boolean drawerWave() {
        return this.sp.getBoolean("drawer_wave", true);
    }

    public SharedPreferences.Editor edit() {
        return this.sp.edit();
    }

    public String engine() {
        return this.sp.getString("engine", "ddg");
    }

    public boolean feedImages() {
        return this.sp.getBoolean("feed_images", true);
    }

    public int feedIntervalMin() {
        return this.sp.getInt("feed_interval", 60);
    }

    public int feedRetentionDays() {
        return this.sp.getInt("feed_retention", 45);
    }

    public boolean folders() {
        return this.sp.getBoolean("folders", true);
    }

    public boolean getBool(String str, boolean z) {
        return this.sp.getBoolean(str, z);
    }

    public int getInt(String str, int i) {
        return this.sp.getInt(str, i);
    }

    public String getString(String str, String str2) {
        return this.sp.getString(str, str2);
    }

    public boolean glassGradient() {
        return this.sp.getBoolean("glass_gradient", true);
    }

    public int glassLook() {
        return this.glassLook;
    }

    public boolean glassTint() {
        return this.glassTint;
    }

    public boolean glow() {
        return this.sp.getBoolean("glow", true);
    }

    public int glyphDirection() {
        return Math.max(0, Math.min(2, this.sp.getInt("glyph_dir", 0)));
    }

    public int glyphGlow() {
        return Math.max(0, Math.min(100, this.sp.getInt("glyph_glow", 45)));
    }

    public int glyphHueA() {
        return this.sp.getInt("glyph_hue_a", -1);
    }

    public int glyphHueB() {
        return this.sp.getInt("glyph_hue_b", -1);
    }

    public int glyphStrength() {
        return Math.max(0, Math.min(100, this.sp.getInt("glyph_strength", 100)));
    }

    public int glyphVivid() {
        return Math.max(0, Math.min(100, this.sp.getInt("glyph_vivid", 60)));
    }

    public boolean haptics() {
        return this.sp.getBoolean("haptics", true);
    }

    public Set<String> hidden() {
        return new HashSet(this.hidden);
    }

    public Set<String> hiddenView() {
        return this.hidden;
    }

    public int homeCols() {
        return Math.max(3, Math.min(6, this.sp.getInt("home_cols", 4)));
    }

    public String homeJson() {
        return this.sp.getString("home_json", null);
    }

    public int homeRows() {
        return Math.max(4, Math.min(8, this.sp.getInt("home_rows", 6)));
    }

    public int iconMode() {
        return this.iconMode;
    }

    public int iconSizeDp() {
        return Math.max(44, Math.min(72, this.sp.getInt("icon_size", 60)));
    }

    public int labelSizeSp() {
        return this.labelSize;
    }

    public boolean labels() {
        return this.sp.getBoolean("labels", true);
    }

    public boolean launchLift() {
        return this.sp.getBoolean("launch_lift", true);
    }

    public boolean noteBar() {
        return this.sp.getBoolean("qn_bar", false);
    }

    public boolean noteTop() {
        return this.sp.getBoolean("qn_top", false);
    }

    public boolean parallax() {
        return this.sp.getBoolean("wall_parallax", true);
    }

    public boolean privateMin() {
        return this.sp.getBoolean("private_min", false);
    }

    public boolean privateShown() {
        return this.sp.getBoolean("private_shown", true);
    }

    public void putBool(String str, boolean z) {
        this.sp.edit().putBoolean(str, z).apply();
        if (CACHED.contains(str)) {
            reloadCache();
        }
    }

    public void putInt(String str, int i) {
        this.sp.edit().putInt(str, i).apply();
        if (CACHED.contains(str)) {
            reloadCache();
        }
    }

    public void putString(String str, String str2) {
        this.sp.edit().putString(str, str2).apply();
    }

    public int readerTextSize() {
        return this.sp.getInt("reader_size", 18);
    }

    public int reflection() {
        return this.reflection;
    }

    public void resetGlyphColours() {
        this.sp.edit().remove("glyph_hue_a").remove("glyph_hue_b").remove("glyph_vivid").remove("glyph_strength").remove("glyph_glow").remove("glyph_dir").apply();
        Tint.changed();
    }

    public boolean searchContacts() {
        return this.sp.getBoolean("s_contacts", true);
    }

    public boolean searchFiles() {
        return this.sp.getBoolean("s_files", true);
    }

    public boolean searchMessages() {
        return this.sp.getBoolean("s_msgs", true);
    }

    public boolean searchPill() {
        return this.sp.getBoolean("search_pill", true);
    }

    public void setBlur(boolean z) {
        this.blur = z;
        this.sp.edit().putBoolean("blur", z).apply();
    }

    public void setClockHeader(boolean z) {
        this.sp.edit().putBoolean("clock_header", z).apply();
    }

    public void setCustomEngine(String str) {
        this.sp.edit().putString("engine_custom", str).apply();
    }

    public void setDoubleTap(String str) {
        this.sp.edit().putString("double_tap", str).apply();
    }

    public void setDrawerColumns(int i) {
        this.sp.edit().putInt("drawer_cols", i).apply();
    }

    public void setDrawerMode(int i) {
        this.sp.edit().putInt("drawer_mode", i).apply();
    }

    public void setDrawerSearchBottom(boolean z) {
        this.sp.edit().putBoolean("drawer_search_bottom", z).apply();
    }

    public void setEngine(String str) {
        this.sp.edit().putString("engine", str).apply();
    }

    public void setFeedImages(boolean z) {
        this.sp.edit().putBoolean("feed_images", z).apply();
    }

    public void setFeedIntervalMin(int i) {
        this.sp.edit().putInt("feed_interval", i).apply();
    }

    public void setFeedRetentionDays(int i) {
        this.sp.edit().putInt("feed_retention", i).apply();
    }

    public void setFolders(boolean z) {
        this.sp.edit().putBoolean("folders", z).apply();
    }

    public void setGlassGradient(boolean z) {
        this.sp.edit().putBoolean("glass_gradient", z).apply();
    }

    public void setGlassLook(int i) {
        this.glassLook = Math.max(0, Math.min(11, i));
        this.sp.edit().putInt("glass_look", i).apply();
    }

    public void setGlassTint(boolean z) {
        this.glassTint = z;
        this.sp.edit().putBoolean("glass_tint", z).apply();
    }

    public void setGlow(boolean z) {
        this.sp.edit().putBoolean("glow", z).apply();
    }

    public void setGlyph(String str, int i) {
        this.sp.edit().putInt(str, i).apply();
        Tint.changed();
    }

    public void setHaptics(boolean z) {
        this.sp.edit().putBoolean("haptics", z).apply();
    }

    public void setHidden(Set<String> set) {
        this.hidden = Collections.unmodifiableSet(new HashSet(set));
        this.sp.edit().putStringSet("hidden", new HashSet(set)).apply();
    }

    public void setHomeCols(int i) {
        this.sp.edit().putInt("home_cols", i).apply();
    }

    public void setHomeJson(String str) {
        this.sp.edit().putString("home_json", str).apply();
    }

    public void setHomeRows(int i) {
        this.sp.edit().putInt("home_rows", i).apply();
    }

    public void setIconMode(int i) {
        this.iconMode = i;
        this.sp.edit().putInt("icon_mode", i).apply();
    }

    public void setIconSizeDp(int i) {
        this.sp.edit().putInt("icon_size", i).apply();
    }

    public void setLabelSizeSp(int i) {
        this.labelSize = Math.max(10, Math.min(16, i));
        this.sp.edit().putInt("label_size", i).apply();
    }

    public void setLabels(boolean z) {
        this.sp.edit().putBoolean("labels", z).apply();
    }

    public void setNoteBar(boolean z) {
        this.sp.edit().putBoolean("qn_bar", z).apply();
    }

    public void setNoteTop(boolean z) {
        this.sp.edit().putBoolean("qn_top", z).apply();
    }

    public void setPrivateMin(boolean z) {
        this.sp.edit().putBoolean("private_min", z).apply();
    }

    public void setPrivateShown(boolean z) {
        this.sp.edit().putBoolean("private_shown", z).apply();
    }

    public void setReaderTextSize(int i) {
        this.sp.edit().putInt("reader_size", i).apply();
    }

    public void setSearchContacts(boolean z) {
        this.sp.edit().putBoolean("s_contacts", z).apply();
    }

    public void setSearchFiles(boolean z) {
        this.sp.edit().putBoolean("s_files", z).apply();
    }

    public void setSearchMessages(boolean z) {
        this.sp.edit().putBoolean("s_msgs", z).apply();
    }

    public void setSearchPill(boolean z) {
        this.sp.edit().putBoolean("search_pill", z).apply();
    }

    public void setTheme(int i) {
        this.sp.edit().putInt("theme", i).apply();
    }

    public void setUniformIcons(boolean z) {
        this.sp.edit().putBoolean("uniform_icons", z).apply();
    }

    public void setWebSuggestions(boolean z) {
        this.sp.edit().putBoolean("web_suggest", z).apply();
    }

    public boolean settleAnim() {
        return this.sp.getBoolean("settle_anim", true);
    }

    public int shimmer() {
        return this.shimmer;
    }

    public int theme() {
        return Math.max(0, Math.min(2, this.sp.getInt("theme", 0)));
    }

    public boolean tilt() {
        return this.tilt;
    }

    public boolean uniformIcons() {
        return this.sp.getBoolean("uniform_icons", true);
    }

    public boolean webSuggestions() {
        return this.sp.getBoolean("web_suggest", false);
    }
}
