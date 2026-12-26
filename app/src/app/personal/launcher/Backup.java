package app.personal.launcher;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/** One-file backup of settings, Home layout, custom names and icons, feeds and saved articles. */
final class Backup {
    private Backup() {}

    /** The settings Home's layout can't be read without. */
    private static final String[] GRID = {"home_cols", "home_rows", "home_grid", "clock_header", "clock_card_50", "hdr_migrated"};

    static JSONObject build(Context c) throws Exception {
        JSONObject root = new JSONObject();
        root.put("app", "prism");
        root.put("version", 1);
        root.put("created", System.currentTimeMillis());
        JSONObject prefs = new JSONObject();
        for (Map.Entry<String, ?> en : LauncherApp.I.prefs.all().entrySet()) {
            // this phone's own: article numbers mean nothing elsewhere
            if (en.getKey().equals("reader_places") || en.getKey().equals("last_backup") || AutoBackup.own(en.getKey())) continue;
            Object v = en.getValue();
            JSONObject e = new JSONObject();
            if (v instanceof Boolean) e.put("b", v);
            else if (v instanceof Integer) e.put("i", v);
            else if (v instanceof Long) e.put("l", v);
            else if (v instanceof Float) e.put("f", (double) (Float) v);
            else if (v instanceof String) e.put("s", v);
            else if (v instanceof Set) {
                JSONArray a = new JSONArray();
                for (Object o : (Set<?>) v) a.put(String.valueOf(o));
                e.put("set", a);
            } else continue;
            prefs.put(en.getKey(), e);
        }
        root.put("prefs", prefs);
        root.put("custom", Customize.exportJson(c));
        FeedDb db = LauncherApp.I.feedDb;
        JSONArray feeds = new JSONArray();
        for (Feed f : db.feeds()) {
            JSONObject o = new JSONObject();
            o.put("url", f.url).put("title", f.title == null ? "" : f.title).put("site", f.siteUrl == null ? "" : f.siteUrl)
                    .put("category", f.category == null ? "" : f.category).put("notify", f.notify).put("muted", f.muted)
                    .put("icon", f.iconUrl == null ? "" : f.iconUrl);
            feeds.put(o);
        }
        root.put("feeds", feeds);
        root.put("saved", db.exportSaved());
        return root;
    }

    private static String blankNull(String s) {
        return s == null || s.length() == 0 ? null : s;
    }

    /** Whether a saved widget id still belongs to that widget on this install. */
    private static boolean widgetLives(Context c, JSONObject o) {
        try {
            int id = o.optInt("wid", -1);
            if (id < 0) return false;
            android.appwidget.AppWidgetProviderInfo info = android.appwidget.AppWidgetManager.getInstance(c).getAppWidgetInfo(id);
            return info != null && info.provider != null && info.provider.flattenToString().equals(o.optString("prov"));
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Widgets are bound to ids that only exist on the install that made them. One whose id is no
     * longer good keeps its place, size and which widget it was, and Home shows it as a tile to
     * tap and set up again.
     */
    private static String unbindWidgets(Context c, String json) {
        try {
            JSONArray a = new JSONArray(json);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                if (o.optInt("t") == HomeItem.WIDGET && !widgetLives(c, o)) o.remove("wid");
                JSONArray kids = o.optInt("t") == HomeItem.STACK ? o.optJSONArray("kids") : null;
                if (kids == null) continue;
                for (int k = 0; k < kids.length(); k++) {
                    JSONObject kid = kids.getJSONObject(k);
                    if (kid.optInt("t") == HomeItem.WIDGET && !widgetLives(c, kid)) kid.remove("wid");
                }
            }
            return a.toString();
        } catch (Exception e) {
            return json;
        }
    }

    /**
     * Restores a backup. Settings and Home must restore; after that each part is restored on its
     * own, so one bad part doesn't stop the rest (3.10.1).
     * @return null if everything came back, else the parts that didn't (e.g. "feeds, saved articles")
     */
    static String restore(Context c, JSONObject root) throws Exception {
        if (!"prism".equals(root.optString("app")) || root.optJSONObject("prefs") == null) {
            throw new Exception("This isn’t a Prism backup");
        }
        JSONObject prefs = root.getJSONObject("prefs");
        // the live Home must not write its old layout over the restored one before the reload
        HomeModel.frozen = true;
        android.content.SharedPreferences.Editor ed = LauncherApp.I.prefs.edit();
        // a layout belongs to the grid it was arranged on: what the backup leaves out was at its default then,
        // and this phone's own value would put icons outside the grid
        if (prefs.has("home_json")) for (String k : GRID) if (!prefs.has(k)) ed.remove(k);
        Iterator<String> it = prefs.keys();
        while (it.hasNext()) {
            String k = it.next();
            JSONObject e = prefs.getJSONObject(k);
            if (e.has("b")) ed.putBoolean(k, e.getBoolean("b"));
            else if (e.has("i")) ed.putInt(k, e.getInt("i"));
            else if (e.has("l")) ed.putLong(k, e.getLong("l"));
            else if (e.has("f")) ed.putFloat(k, (float) e.getDouble("f"));
            else if (e.has("s")) ed.putString(k, k.equals("home_json") ? unbindWidgets(c, e.getString("s")) : e.getString("s"));
            else if (e.has("set")) {
                Set<String> s = new HashSet<String>();
                JSONArray a = e.getJSONArray("set");
                for (int i = 0; i < a.length(); i++) s.add(a.getString(i));
                ed.putStringSet(k, s);
            }
        }
        ed.commit();
        StringBuilder failed = new StringBuilder();
        Customize.reset(); // forget cached labels, icons and glyph styles from before the restore
        try {
            JSONObject custom = root.optJSONObject("custom");
            if (custom != null) Customize.importJson(c, custom);
        } catch (Exception e) {
            ErrorLog.record("Restoring custom icons", e);
            failed.append("custom icons");
        }
        FeedDb db = LauncherApp.I.feedDb;
        try {
            JSONArray feeds = root.optJSONArray("feeds");
            if (feeds != null) {
                for (int i = 0; i < feeds.length(); i++) {
                    JSONObject o = feeds.optJSONObject(i);
                    String url = o == null ? "" : o.optString("url");
                    if (url.length() == 0) continue;
                    // a blank title, site, category or icon means unknown: kept as "", a refresh would never fill it in
                    long id = db.addFeed(url, blankNull(o.optString("title")), blankNull(o.optString("site")),
                            blankNull(o.optString("category")), blankNull(o.optString("icon")));
                    if (o.optBoolean("notify")) db.setNotify(id, true);
                    if (o.optBoolean("muted")) db.setMuted(id, true);
                }
            }
        } catch (Exception e) {
            ErrorLog.record("Restoring feeds", e);
            failed.append(failed.length() > 0 ? ", " : "").append("feeds");
        }
        try {
            JSONArray saved = root.optJSONArray("saved");
            if (saved != null) db.importSaved(saved);
        } catch (Exception e) {
            ErrorLog.record("Restoring saved articles", e);
            failed.append(failed.length() > 0 ? ", " : "").append("saved articles");
        }
        db.changed();
        LauncherApp.I.apps.invalidateCounts();
        LauncherApp.I.main.post(new Runnable() {
            @Override
            public void run() {
                LauncherApp.I.icons.clear();
                LauncherApp.I.apps.reload();
            }
        });
        return failed.length() == 0 ? null : failed.toString();
    }
}
