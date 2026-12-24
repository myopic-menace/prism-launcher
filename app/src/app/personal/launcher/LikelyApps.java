package app.personal.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** What {@link Likely} needs from the phone: remembering openings and picking the row in search. Main thread. */
final class LikelyApps {
    private LikelyApps() {}

    private static List<Likely.Open> log;

    private static SharedPreferences file() {
        return LauncherApp.I.getSharedPreferences("likely", Context.MODE_PRIVATE);
    }

    static boolean on() {
        return LauncherApp.I.prefs.getBool("likely_apps", true);
    }

    static void setOn(boolean on) {
        LauncherApp.I.prefs.putBool("likely_apps", on);
        if (!on) forget();
    }

    static void forget() {
        log = null;
        file().edit().clear().apply();
    }

    private static List<Likely.Open> log() {
        if (log == null) log = Likely.parse(file().getString("log", ""));
        return log;
    }

    /** An app was opened from Prism. */
    static void opened(AppEntry e) {
        if (!on() || e.isPrivate || e.sid != null || LauncherApp.I.prefs.hidden().contains(e.key())) return;
        Likely.add(log(), Likely.Open.now(e.componentKey(), System.currentTimeMillis(), headphones()));
        file().edit().putString("log", Likely.text(log)).apply();
    }

    /** Up to {@code n} apps, without private and hidden ones and those in {@code seen} (already in reach on Home). */
    static List<AppEntry> now(int n, Set<String> seen) {
        List<AppEntry> out = new ArrayList<AppEntry>();
        if (!on()) return out;
        Set<String> hidden = LauncherApp.I.prefs.hidden();
        Map<String, AppEntry> may = new HashMap<String, AppEntry>();
        Map<String, Integer> counts = new HashMap<String, Integer>();
        for (AppEntry e : LauncherApp.I.apps.all()) {
            if (e.isPrivate || hidden.contains(e.key()) || seen.contains(e.componentKey())
                    || e.pkg.equals(LauncherApp.I.getPackageName())) continue;
            may.put(e.componentKey(), e);
            counts.put(e.componentKey(), LauncherApp.I.apps.launchCount(e));
        }
        List<Likely.Open> l = log();
        String last = l.isEmpty() ? null : l.get(l.size() - 1).app;
        for (String k : Likely.rank(l, Likely.Open.now(last, System.currentTimeMillis(), headphones()), counts)) {
            AppEntry e = may.get(k);
            if (e != null) out.add(e);
            if (out.size() == n) break;
        }
        return out;
    }

    /** What is in the dock and on the page behind search, one tap away already. */
    static Set<String> inReach(HomeSurface s) {
        Set<String> out = new HashSet<String>();
        int page = s.currentModelPage();
        for (HomeItem i : s.model.items) {
            if (i.type != HomeItem.APP || i.sid != null || !i.isDock() && i.page != page) continue;
            AppEntry e = LauncherApp.I.apps.find(i);
            if (e != null) out.add(e.componentKey());
        }
        return out;
    }

    private static boolean headphones() {
        try {
            AudioManager am = (AudioManager) LauncherApp.I.getSystemService(Context.AUDIO_SERVICE);
            for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                switch (d.getType()) {
                    case AudioDeviceInfo.TYPE_WIRED_HEADPHONES:
                    case AudioDeviceInfo.TYPE_WIRED_HEADSET:
                    case AudioDeviceInfo.TYPE_USB_HEADSET:
                    case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP:
                    case AudioDeviceInfo.TYPE_BLE_HEADSET:
                        return true;
                    default:
                }
            }
        } catch (Exception ignored) {
        }
        return false;
    }
}
