package app.personal.launcher;

import android.content.Context;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.drawable.Drawable;
import android.os.UserHandle;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Shortcuts put on Home: a website, a chat, a playlist, or anything in an app's hold menu (5.9).
 *
 * Android keeps a shortcut for as long as the launcher has it pinned, so Home stores only the app and
 * the shortcut's id (HomeItem.sid) and asks for the rest. Everywhere else in Prism one is an {@link AppEntry}
 * like an app's, so folders, the dock, dragging, renaming and Undo work on it as they do on an app.
 */
final class Pins {
    private Pins() {}

    /** What was read of the shortcuts on Home. Off the main thread it is made, on it shown ({@link #publish}). */
    static final class Read {
        /** By {@link #key}. */
        final Map<String, AppEntry> found = new HashMap<String, AppEntry>();
        /** Apps Android wouldn't answer for just now: what was known about theirs still stands. */
        final Set<String> unread = new HashSet<String>();
        int since;
    }

    private static volatile Map<String, AppEntry> known = Collections.emptyMap();
    private static volatile int gen;

    private static String key(String pkg, long serial, String sid) {
        return pkg + "|" + serial + "|" + sid;
    }

    private static String appKey(String key) {
        return key.substring(0, key.indexOf('|', key.indexOf('|') + 1) + 1);
    }

    /** The entry for a shortcut on Home. One its app no longer offers keeps its place and name, in the app's icon. */
    static AppEntry entry(AppEntry app, String sid, String name) {
        AppEntry e = known.get(key(app.pkg, app.serial, sid));
        return e != null ? e : new AppEntry(app, sid, null, name == null ? app.origLabel : name);
    }

    static AppEntry of(AppEntry app, ShortcutInfo si) {
        CharSequence l = si.getShortLabel();
        if (l == null || l.length() == 0) l = si.getLongLabel();
        return new AppEntry(app, si.getId(), si, l == null || l.length() == 0 ? app.origLabel : l.toString());
    }

    /** Keeps the newest name of each shortcut with Home's layout, for when its app no longer offers it. */
    static void learnNames(HomeModel m) {
        boolean any = false;
        for (HomeItem i : m.items) {
            any |= learnName(i) | (i.up != null && learnName(i.up));
            if (i.isFolder()) for (HomeItem k : i.kids) any |= learnName(k) | (k.up != null && learnName(k.up));
        }
        if (any) m.save();
    }

    private static boolean learnName(HomeItem i) {
        if (i.type != HomeItem.APP || i.sid == null) return false;
        AppEntry e = known.get(key(i.pkg, i.serial, i.sid));
        if (e == null || e.shortcut == null || e.origLabel.equals(i.title)) return false;
        i.title = e.origLabel;
        return true;
    }

    /** Only the default home app may ask Android about shortcuts. */
    static boolean allowed(LauncherApps la) {
        try {
            return la.hasShortcutHostPermission();
        } catch (Exception e) {
            return false;
        }
    }

    /** A person or a group chat: its picture is a face, never redrawn as a shape. */
    static boolean isChat(AppEntry e) {
        try {
            Set<String> c = e.shortcut.getCategories();
            return c != null && c.contains(ShortcutInfo.SHORTCUT_CATEGORY_CONVERSATION);
        } catch (Exception x) {
            return false;
        }
    }

    static Drawable icon(Context c, AppEntry e) {
        try {
            return LauncherApp.I.apps.launcherApps().getShortcutIconDrawable(e.shortcut, android.util.DisplayMetrics.DENSITY_XXXHIGH);
        } catch (Exception x) {
            return null; // the app's own icon stands in
        }
    }

    // ------------------------------------------------------------------ reading

    /** The shortcuts Home's saved layout holds, by app. Nothing is asked of Android when there are none. */
    private static Map<String, List<HomeItem>> onHome() {
        Map<String, List<HomeItem>> out = new HashMap<String, List<HomeItem>>();
        String json = LauncherApp.I.prefs.homeJson();
        if (json == null || !json.contains("\"sid\"")) return out;
        try {
            JSONArray a = new JSONArray(json);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                collect(HomeItem.fromJson(o), out);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private static void collect(HomeItem it, Map<String, List<HomeItem>> out) {
        if (it.type == HomeItem.FOLDER) for (HomeItem k : it.kids) collect(k, out);
        if (it.up != null) collect(it.up, out);
        if (it.type != HomeItem.APP || it.sid == null || it.pkg == null) return;
        String k = it.pkg + "|" + it.serial + "|";
        List<HomeItem> l = out.get(k);
        if (l == null) out.put(k, l = new ArrayList<HomeItem>());
        l.add(it);
    }

    private static List<ShortcutInfo> ask(LauncherApps la, String pkg, List<String> ids, int flags, UserHandle user) {
        LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery();
        q.setPackage(pkg);
        if (ids != null) q.setShortcutIds(ids);
        q.setQueryFlags(flags);
        return la.getShortcuts(q, user);
    }

    static Read read(LauncherApps la, List<AppEntry> apps) {
        Read r = new Read();
        r.since = gen;
        for (Map.Entry<String, List<HomeItem>> en : onHome().entrySet()) {
            AppEntry app = null;
            HomeItem first = en.getValue().get(0);
            for (AppEntry e : apps) {
                if (e.serial != first.serial || !e.pkg.equals(first.pkg)) continue;
                if (app == null || e.cls.equals(first.cls)) app = e;
            }
            if (app == null) continue;
            List<String> want = new ArrayList<String>();
            for (HomeItem i : en.getValue()) if (!want.contains(i.sid)) want.add(i.sid);
            try {
                List<ShortcutInfo> got = ask(la, app.pkg, want, LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                        | LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST, app.user);
                if (got == null) {
                    r.unread.add(en.getKey());
                    continue;
                }
                boolean loose = false;
                for (ShortcutInfo si : got) {
                    r.found.put(key(app.pkg, app.serial, si.getId()), of(app, si));
                    if (!si.isPinned()) loose = true;
                }
                // Home came back from a backup: Android has to be told again to keep them
                if (loose) keep(la, app, null, null);
            } catch (Exception e) {
                // not the default home app, or that profile is still locked
                r.unread.add(en.getKey());
            }
        }
        return r;
    }

    /** Main thread. */
    static void publish(Read r) {
        Map<String, AppEntry> next = new HashMap<String, AppEntry>(r.found);
        for (Map.Entry<String, AppEntry> e : known.entrySet()) {
            // added while this was being read, or not read at all
            boolean keep = r.since != gen || r.unread.contains(appKey(e.getKey()));
            if (keep && !next.containsKey(e.getKey())) next.put(e.getKey(), e.getValue());
        }
        known = next;
    }

    /** An app changed its shortcuts: only matters when one of them is on Home. Chat apps do this all day. */
    static void changed(final LauncherApps la, String pkg) {
        boolean ours = false;
        for (String k : known.keySet()) if (k.startsWith(pkg + "|")) ours = true;
        if (!ours) return;
        LauncherApp.I.main.removeCallbacks(again);
        LauncherApp.I.main.postDelayed(again, 1500);
    }

    private static final Runnable again = new Runnable() {
        @Override
        public void run() {
            LauncherApp.I.io.execute(new Runnable() {
                @Override
                public void run() {
                    final Read r = read(LauncherApp.I.apps.launcherApps(), LauncherApp.I.apps.all());
                    LauncherApp.I.main.post(new Runnable() {
                        @Override
                        public void run() {
                            Map<String, String> before = looks();
                            publish(r);
                            if (!before.equals(looks())) LauncherApp.I.apps.pinsChanged();
                        }
                    });
                }
            });
        }
    };

    /** What shows of each: its name and which picture. */
    private static Map<String, String> looks() {
        Map<String, String> out = new HashMap<String, String>();
        for (Map.Entry<String, AppEntry> e : known.entrySet()) out.put(e.getKey(), e.getValue().label + "\n" + e.getValue().stamp);
        return out;
    }

    // ------------------------------------------------------------------ adding and letting go

    /**
     * Tells Android which of an app's shortcuts Home keeps: those it kept before and those Home holds,
     * with {@code add} and without {@code drop}. Android takes the whole list each time.
     */
    private static void keep(LauncherApps la, AppEntry app, String add, String drop) {
        Set<String> ids = new HashSet<String>();
        List<ShortcutInfo> had = ask(la, app.pkg, null, LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED, app.user);
        if (had != null) for (ShortcutInfo s : had) ids.add(s.getId());
        List<HomeItem> home = onHome().get(app.pkg + "|" + app.serial + "|");
        if (home != null) for (HomeItem i : home) ids.add(i.sid);
        if (drop != null) ids.remove(drop);
        if (add != null) ids.add(add);
        la.pinShortcuts(app.pkg, new ArrayList<String>(ids), app.user);
    }

    /** Remembers one that was just added, before the next reading finds it. */
    static AppEntry remember(AppEntry e) {
        gen++;
        Map<String, AppEntry> next = new HashMap<String, AppEntry>(known);
        next.put(key(e.pkg, e.serial, e.sid), e);
        known = next;
        return e;
    }

    /** Keeps a shortcut from an app's hold menu, so it can go on Home. False when Android won't. */
    static boolean pin(AppEntry e) {
        try {
            keep(LauncherApp.I.apps.launcherApps(), e, e.sid, null);
            remember(e);
            return true;
        } catch (Exception x) {
            return false;
        }
    }

    /** After Undo has passed: Android may forget these, unless Home has one again. */
    static void letGo(final List<HomeItem> gone) {
        final List<HomeItem> pins = new ArrayList<HomeItem>();
        for (HomeItem g : gone) {
            if (g.type == HomeItem.APP && g.sid != null) pins.add(g);
            if (g.up != null && g.up.sid != null) pins.add(g.up);
            if (g.isFolder()) for (HomeItem k : g.kids) {
                if (k.sid != null) pins.add(k);
                if (k.up != null && k.up.sid != null) pins.add(k.up);
            }
        }
        if (pins.isEmpty()) return;
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                if (HomeModel.frozen) return;
                Map<String, List<HomeItem>> home = onHome();
                for (HomeItem p : pins) {
                    AppEntry app = LauncherApp.I.apps.find(p.pkg, p.cls, p.serial);
                    List<HomeItem> still = home.get(p.pkg + "|" + p.serial + "|");
                    boolean back = app == null;
                    if (still != null) for (HomeItem s : still) if (p.sid.equals(s.sid)) back = true;
                    if (back) continue;
                    try {
                        keep(LauncherApp.I.apps.launcherApps(), app, null, p.sid);
                    } catch (Exception ignored) {
                    }
                }
            }
        });
    }
}
