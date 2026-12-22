package app.personal.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.app.NotificationManager;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Notification counts per app, fed by {@link BadgeService}, drawn by app icons. */
final class Badges {
    private Badges() {}

    static final int OFF = 0, DOTS = 1, NUMBERS = 2;

    private static Map<String, Integer> counts = new HashMap<String, Integer>();
    private static final Set<View> views = Collections.newSetFromMap(new WeakHashMap<View, Boolean>());

    static int style() {
        return LauncherApp.I.prefs.badges();
    }

    static void setStyle(int s) {
        LauncherApp.I.prefs.putInt("badges", s);
        redraw();
    }

    /** Opens the phone's screen for notification access (for badges, and for the Music widget). */
    static void askAccess(HomeActivity a) {
        android.content.Intent i = new android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS);
        i.putExtra(android.provider.Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, new ComponentName(a, BadgeService.class).flattenToString());
        try {
            a.startActivity(i);
        } catch (Exception e) {
            a.startSafely(new android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        }
    }

    static boolean hasAccess(Context c) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            return nm.isNotificationListenerAccessGranted(new ComponentName(c, BadgeService.class));
        } catch (Exception e) {
            return false;
        }
    }

    private static String key(String pkg, long serial) {
        return pkg + "|" + serial;
    }

    static int count(String key) {
        if (style() == OFF || key == null) return 0;
        Integer n = counts.get(key);
        return n == null ? 0 : n;
    }

    /** Main thread. Replaces all counts at once. */
    static void set(Map<String, Integer> next) {
        if (next.equals(counts)) return;
        counts = next;
        redraw();
    }

    static String keyFor(String pkg, long serial) {
        return key(pkg, serial);
    }

    static void track(View v) {
        views.add(v);
    }

    static void untrack(View v) {
        views.remove(v);
    }

    static void redraw() {
        // hidden icons too: their old drawing would be reused when they next appear
        for (View v : new ArrayList<View>(views)) v.invalidate();
    }
}
