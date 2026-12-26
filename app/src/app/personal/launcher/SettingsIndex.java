package app.personal.launcher;

import android.content.Intent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Searchable index of system settings pages (and this launcher's own). */
public final class SettingsIndex {
    private SettingsIndex() {}

    public static final class Entry {
        public final String title, keywords, action;
        public final int glyph;
        public final boolean own;

        Entry(String title, String keywords, String action, int glyph, boolean own) {
            this.title = title;
            this.keywords = keywords.toLowerCase(Locale.ROOT);
            this.action = action;
            this.glyph = glyph;
            this.own = own;
        }

        public Intent intent() {
            return new Intent(action);
        }
    }

    private static final List<Entry> ALL = new ArrayList<Entry>();

    private static void s(String title, String kw, String action) {
        ALL.add(new Entry(title, kw, action, Glyphs.SLIDERS, false));
    }

    private static void own(String title, String kw, int glyph) {
        ALL.add(new Entry(title, kw, null, glyph, true));
    }

    static {
        s("Wi‑Fi", "wifi wi-fi wireless network internet hotspot", "android.settings.WIFI_SETTINGS");
        s("Network & internet", "network internet mobile data sim cellular roaming", "android.settings.WIRELESS_SETTINGS");
        s("Bluetooth", "bluetooth pair devices headphones", "android.settings.BLUETOOTH_SETTINGS");
        s("Airplane mode", "airplane flight mode radio", "android.settings.AIRPLANE_MODE_SETTINGS");
        s("Display", "display brightness dark theme screen timeout auto lock sleep font size text size night light", "android.settings.DISPLAY_SETTINGS");
        s("Sound & vibration", "sound volume ringtone vibration silent mute ringer", "android.settings.SOUND_SETTINGS");
        s("Notifications", "notifications notification settings alerts", "android.settings.NOTIFICATION_SETTINGS");
        s("Do Not Disturb", "do not disturb dnd focus zen priority", "android.settings.ZEN_MODE_SETTINGS");
        s("Battery", "battery saver power saving low battery usage charging", "android.settings.BATTERY_SAVER_SETTINGS");
        s("Storage", "storage space files free", "android.settings.INTERNAL_STORAGE_SETTINGS");
        s("Apps", "apps applications permissions installed", "android.settings.MANAGE_ALL_APPLICATIONS_SETTINGS");
        s("Default apps", "default apps browser launcher home sms dialer", "android.settings.MANAGE_DEFAULT_APPS_SETTINGS");
        s("Permission manager", "permissions app permissions privacy microphone camera location access", "android.intent.action.MANAGE_PERMISSIONS");
        s("Location", "location gps", "android.settings.LOCATION_SOURCE_SETTINGS");
        s("Security", "security lock screen fingerprint face unlock pin password", "android.settings.SECURITY_SETTINGS");
        s("Privacy", "privacy dashboard clipboard", "android.settings.PRIVACY_SETTINGS");
        s("Accessibility", "accessibility talkback magnification", "android.settings.ACCESSIBILITY_SETTINGS");
        s("Date & time", "date time clock timezone", "android.settings.DATE_SETTINGS");
        s("Languages", "language locale region", "android.settings.LOCALE_SETTINGS");
        s("Keyboard", "keyboard input method typing", "android.settings.INPUT_METHOD_SETTINGS");
        s("NFC", "nfc tap pay tap to pay contactless", "android.settings.NFC_SETTINGS");
        s("VPN", "vpn private network", "android.settings.VPN_SETTINGS");
        s("Accounts & sync", "accounts sync backup", "android.settings.SYNC_SETTINGS");
        s("Developer options", "developer options usb debugging adb", "android.settings.APPLICATION_DEVELOPMENT_SETTINGS");
        s("About phone", "about phone device info version build model", "android.settings.DEVICE_INFO_SETTINGS");
        s("System update", "system update software update android version upgrade", "android.settings.SYSTEM_UPDATE_SETTINGS");
        s("Data usage", "data usage mobile data limit", "android.settings.DATA_USAGE_SETTINGS");
        s("Saved networks", "saved networks wifi password", "android.settings.WIFI_SAVED_NETWORK_SETTINGS");
        s("Cast", "cast screen mirror tv wireless display", "android.settings.CAST_SETTINGS");
        s("Printing", "printing printer print", "android.settings.ACTION_PRINT_SETTINGS");
        s("Phone wallpaper", "phone wallpaper background", "android.intent.action.SET_WALLPAPER");
        s("Settings", "settings system", "android.settings.SETTINGS");
        s("Default home app", "default home app launcher", "android.settings.HOME_SETTINGS");
        own("Launcher settings", "launcher settings prism settings home screen", Glyphs.SLIDERS);
        own("Icon style", "icon style change icons glass themed material you original", Glyphs.GRID);
        own("Hidden apps", "hidden apps unhide", Glyphs.EYEOFF);
        own("Search engine", "search engine web duckduckgo google brave", Glyphs.SEARCH);
        own("RSS feeds", "rss feeds subscriptions opml import export", Glyphs.RSS);
        // every Prism setting, so typing its name goes straight to it
        String[][] mine = {
            {"Colours & Gradient", "colors colours gradient presets hue look glass duskfall skyglass floating glass aurora neon chrome shimmer tilt shimmer floor reflection category hues dock style outline dock strength two-tone two tone drawings"},
            {"Notification badges", "notification badges dots counts hold to see what's waiting peek"}, {"Icon labels", "icon labels names text"},
            {"Icon size", "icon size bigger smaller"}, {"Label size", "label size text bigger smaller"},
            {"New lines go to", "quick note new lines top bottom jot"},
            {"Note in notifications", "quick note notification shade jot bar"},
            {"Add Quick Settings tiles", "quick note tile quick settings shade"},
            {"Tilt-reactive glass", "tilt reactive glass motion sensor light"}, {"Icon depth", "icon depth parallax 3d float"},
            {"Search pill", "search pill bar dock"}, {"Columns", "columns grid size dock"}, {"Rows", "rows grid size"},
            {"Folders", "folders"}, {"Double-tap Home", "double tap home gestures gesture assistant"},
            {"Categories", "categories chips drawer groups"}, {"Search at the bottom", "search bottom drawer bar"},
            {"Wallpaper", "wallpaper wallpapers background two fireballs fan star trails aurora"}, {"Layout", "drawer layout letters letter wave wheel chips groups a-z"}, {"Private space", "private space hidden profile"}, {"Web suggestions", "web suggestions autocomplete"}, {"Likely apps", "likely apps suggested apps predictions usual"},
            {"Getting around", "guide tips gestures swipe swipe down swipe up how do i tutorial"},
            {"What you can type", "commands help examples what can i type search commands"},
            {"Folders to search", "folders to search files documents"},
            {"Show images", "feed images pictures"}, {"Settle-in", "settle in animation unlock"},
            {"Wallpaper parallax", "wallpaper parallax scroll"},
            {"Charging glow", "charging glow plug in"}, {"Drawer wave", "drawer wave animation"}, {"Glyph lift", "glyph lift launch open animation"},
            {"Background blur", "background blur"}, {"Lock screen clock", "lock screen clock cut glass lockscreen numerals"}, {"Haptic feedback", "haptic feedback vibration"},
            {"Error log", "error log crash bug"}, {"Reset Home layout", "reset home layout"},
            {"Back up…", "backup back up export"}, {"Weekly backup", "weekly automatic backup auto back up"}, {"Restore…", "restore import backup"},
        };
        for (String[] m : mine) own(m[0], m[1].toLowerCase(Locale.ROOT), Glyphs.SLIDERS);
    }

    /** Which page of Prism's Settings each setting is on: the page, then its settings. Kept true by a check. */
    private static final String[][] ON = {
        {"App drawer", "Hidden apps", "Categories", "Search at the bottom", "Layout", "Private space"},
        {"Search", "Search engine", "Web suggestions", "Likely apps", "What you can type", "Folders to search"},
        {"Icons", "Notification badges", "Icon labels", "Icon size", "Label size"},
        {"Quick Note", "New lines go to", "Note in notifications", "Add Quick Settings tiles"},
        {"Home screen", "Tilt-reactive glass", "Icon depth", "Search pill", "Columns", "Rows", "Folders", "Double-tap Home"},
        {"Feed", "Show images"},
        {"Motion", "Settle-in", "Wallpaper parallax", "Charging glow", "Drawer wave", "Glyph lift"},
        {"General", "Wallpaper", "Getting around", "Background blur", "Lock screen clock", "Haptic feedback", "Error log", "Reset Home layout", "Back up…", "Weekly backup", "Restore…"}
    };

    /** The page a Prism setting is on, or null when it isn't listed. */
    static String page(String title) {
        for (String[] p : ON) for (int i = 1; i < p.length; i++) if (p[i].equals(title)) return p[0];
        return null;
    }

    /** Whether a word in {@code text} begins with {@code q}: "cal" is a calendar, not the end of "locale". */
    static boolean startsWord(String text, String q) {
        for (int i = text.indexOf(q); i >= 0; i = text.indexOf(q, i + 1)) {
            if (i == 0 || !Character.isLetterOrDigit(text.charAt(i - 1))) return true;
        }
        return false;
    }

    /** The setting with exactly this name; its hyphen may be an ordinary one. */
    static Entry named(String q) {
        String n = q.trim().replace('\u2011', '-');
        for (Entry e : ALL) if (e.title.replace('\u2011', '-').equalsIgnoreCase(n)) return e;
        return null;
    }

    /** The setting to open for a word that is one of its own, "volume" or "screen timeout"; null for the start of one. */
    static Entry known(String q) {
        String n = q.trim().toLowerCase(Locale.ROOT).replace('\u2011', '-').replaceFirst("^(?:open |change |go to )?(?:the |my )?", "").replaceFirst(" (?:settings?|options)$", "");
        if (n.length() < 3) return null;
        for (Entry e : ALL) if ((" " + e.keywords + " ").contains(" " + n + " ")) return e;
        return null;
    }

    public static List<Entry> match(String q) {
        String ql = q.toLowerCase(Locale.ROOT).replaceFirst("^(?:open|change|go to) (?=...)", "").replaceFirst("(?<=...) settings?$", "");
        List<Entry> first = new ArrayList<Entry>(), rest = new ArrayList<Entry>();
        for (Entry e : ALL) {
            String t = e.title.toLowerCase(Locale.ROOT);
            if (t.startsWith(ql)) first.add(e);
            else if (startsWord(t, ql) || startsWord(e.keywords, ql)) rest.add(e);
        }
        first.addAll(rest);
        return first.size() > 5 ? new ArrayList<Entry>(first.subList(0, 5)) : first;
    }
}
