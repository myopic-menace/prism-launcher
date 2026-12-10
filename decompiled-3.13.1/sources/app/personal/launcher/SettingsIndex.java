package app.personal.launcher;

import android.content.Intent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/* loaded from: classes.dex */
public final class SettingsIndex {
    private static final List<Entry> ALL = new ArrayList();

    public static final class Entry {
        public final String action;
        public final int glyph;
        public final String keywords;
        public final boolean own;
        public final String title;

        Entry(String str, String str2, String str3, int i, boolean z) {
            this.title = str;
            this.keywords = str2.toLowerCase(Locale.ROOT);
            this.action = str3;
            this.glyph = i;
            this.own = z;
        }

        public Intent intent() {
            return new Intent(this.action);
        }
    }

    static {
        s("Wi‑Fi", "wifi wi-fi wireless network internet hotspot", "android.settings.WIFI_SETTINGS");
        s("Network & internet", "network internet mobile data sim cellular roaming", "android.settings.WIRELESS_SETTINGS");
        s("Bluetooth", "bluetooth pair devices headphones", "android.settings.BLUETOOTH_SETTINGS");
        s("Airplane mode", "airplane flight mode radio", "android.settings.AIRPLANE_MODE_SETTINGS");
        s("Display", "display brightness dark theme screen timeout font size", "android.settings.DISPLAY_SETTINGS");
        s("Sound & vibration", "sound volume ringtone vibration silent", "android.settings.SOUND_SETTINGS");
        s("Notifications", "notifications alerts", "android.settings.NOTIFICATION_SETTINGS");
        s("Do Not Disturb", "do not disturb dnd focus zen priority", "android.settings.ZEN_MODE_SETTINGS");
        s("Battery", "battery power saver usage charging", "android.settings.BATTERY_SAVER_SETTINGS");
        s("Storage", "storage space files free", "android.settings.INTERNAL_STORAGE_SETTINGS");
        s("Apps", "apps applications permissions installed", "android.settings.MANAGE_ALL_APPLICATIONS_SETTINGS");
        s("Default apps", "default apps browser launcher home sms dialer", "android.settings.MANAGE_DEFAULT_APPS_SETTINGS");
        s("Permission manager", "permissions privacy microphone camera location access", "android.intent.action.MANAGE_PERMISSIONS");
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
        s("Wallpaper", "wallpaper background", "android.intent.action.SET_WALLPAPER");
        s("Settings", "settings system", "android.settings.SETTINGS");
        own("Launcher settings", "launcher settings prism home screen", 8);
        own("Icon style", "icon style glass themed material you original", 13);
        own("Hidden apps", "hidden apps unhide", 17);
        own("Search engine", "search engine web duckduckgo google brave", 9);
        own("RSS feeds", "rss feeds subscriptions opml import export", 16);
        for (String[] strArr : new String[][]{new String[]{"Colours & Gradient", "colors colours gradient presets hue look glass smoked clear frosted neon holographic chrome orbs hud engraved floating prism shimmer tilt shimmer floor reflection category hues dock style dock strength"}, new String[]{"Uniform tiles", "uniform tiles same tile"}, new String[]{"Tinted glyphs", "tinted glyphs accent colour"}, new String[]{"Gradient glyphs", "gradient glyphs"}, new String[]{"Icon pack", "icon pack theme"}, new String[]{"Notification badges", "notification badges dots counts"}, new String[]{"Icon labels", "icon labels names text"}, new String[]{"New lines go to", "quick note new lines top bottom jot"}, new String[]{"Note in notifications", "quick note notification shade jot bar"}, new String[]{"Add Quick Settings tiles", "quick note tile quick settings shade"}, new String[]{"Theme", "theme cyan material you mono"}, new String[]{"Noctilucent Glow", "glow background navy glass ribbon theme"}, new String[]{"Clock & feed card", "clock feed card header"}, new String[]{"Tilt-reactive glass", "tilt reactive glass motion sensor light"}, new String[]{"Icon depth", "icon depth parallax 3d float"}, new String[]{"Search pill", "search pill bar dock"}, new String[]{"Columns", "columns grid size"}, new String[]{"Rows", "rows grid size"}, new String[]{"Folders", "folders"}, new String[]{"Double-tap Home", "double tap home gesture assistant"}, new String[]{"Categories", "categories chips drawer groups"}, new String[]{"Search at the bottom", "search bottom drawer bar"}, new String[]{"Private space", "private space hidden profile"}, new String[]{"Web suggestions", "web suggestions autocomplete"}, new String[]{"Show images", "feed images pictures"}, new String[]{"Settle-in", "settle in animation unlock"}, new String[]{"Wallpaper parallax", "wallpaper parallax scroll"}, new String[]{"Moving aurora", "aurora moving glow background"}, new String[]{"Charging glow", "charging glow plug in"}, new String[]{"Drawer wave", "drawer wave animation"}, new String[]{"Glyph lift", "glyph lift launch open animation"}, new String[]{"Background blur", "background blur"}, new String[]{"Haptic feedback", "haptic feedback vibration"}, new String[]{"Error log", "error log crash bug"}, new String[]{"Reset Home layout", "reset home layout"}, new String[]{"Back up…", "backup back up export"}, new String[]{"Restore…", "restore import backup"}}) {
            own(strArr[0], strArr[1].toLowerCase(Locale.ROOT), 8);
        }
    }

    private SettingsIndex() {
    }

    public static List<Entry> match(String str) {
        String lowerCase = str.toLowerCase(Locale.ROOT);
        ArrayList arrayList = new ArrayList();
        ArrayList arrayList2 = new ArrayList();
        for (Entry entry : ALL) {
            String lowerCase2 = entry.title.toLowerCase(Locale.ROOT);
            if (lowerCase2.startsWith(lowerCase)) {
                arrayList.add(entry);
            } else if (lowerCase2.contains(lowerCase) || entry.keywords.contains(lowerCase)) {
                arrayList2.add(entry);
            }
        }
        arrayList.addAll(arrayList2);
        return arrayList.size() > 5 ? new ArrayList(arrayList.subList(0, 5)) : arrayList;
    }

    private static void own(String str, String str2, int i) {
        ALL.add(new Entry(str, str2, null, i, true));
    }

    private static void s(String str, String str2, String str3) {
        ALL.add(new Entry(str, str2, str3, 8, false));
    }
}
