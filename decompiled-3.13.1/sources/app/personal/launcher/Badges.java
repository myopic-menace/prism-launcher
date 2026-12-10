package app.personal.launcher;

import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.view.View;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/* loaded from: classes.dex */
final class Badges {
    static final int DOTS = 1;
    static final int NUMBERS = 2;
    static final int OFF = 0;
    private static Map<String, Integer> counts = new HashMap();
    private static final Set<View> views = Collections.newSetFromMap(new WeakHashMap());

    private Badges() {
    }

    static int count(String str) {
        if (style() == 0 || str == null) {
            return 0;
        }
        Integer num = counts.get(str);
        if (num == null) {
            return 0;
        }
        return num.intValue();
    }

    static boolean hasAccess(Context context) {
        try {
            return ((NotificationManager) context.getSystemService("notification")).isNotificationListenerAccessGranted(new ComponentName(context, (Class<?>) BadgeService.class));
        } catch (Exception e) {
            return false;
        }
    }

    private static String key(String str, long j) {
        return str + "|" + j;
    }

    static String keyFor(String str, long j) {
        return key(str, j);
    }

    static void redraw() {
        Iterator it = new ArrayList(views).iterator();
        while (it.hasNext()) {
            ((View) it.next()).invalidate();
        }
    }

    static void set(Map<String, Integer> map) {
        if (map.equals(counts)) {
            return;
        }
        counts = map;
        redraw();
    }

    static void setStyle(int i) {
        LauncherApp.I.prefs.putInt("badges", i);
        redraw();
    }

    static int style() {
        return LauncherApp.I.prefs.badges();
    }

    static void track(View view) {
        views.add(view);
    }

    static void untrack(View view) {
        views.remove(view);
    }
}
