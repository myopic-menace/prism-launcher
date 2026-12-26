package app.personal.launcher;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** One thing placed on the home screen or dock. */
public final class HomeItem {
    public static final int APP = 0, WIDGET = 1, FOLDER = 2, STACK = 3, CARD = 4;
    public static final int DOCK = -1;

    public int type, page, cx, cy, sx = 1, sy = 1;
    public String pkg, cls;
    public long serial;
    public int widgetId = -1;
    public String provider;
    public String title; // folders; for a pinned shortcut, its name when it was added
    /** Set when this is a shortcut into the app (a website, a chat, a playlist) and not the app itself: see {@link Pins}. */
    public String sid;
    /** An app or shortcut that opens by swiping up on this icon (null: the swipe opens the drawer, as anywhere on Home). */
    HomeItem up;
    /** A folder whose tap opens its first app; swiping up on it opens the folder. */
    boolean cover;
    public List<HomeItem> kids = new ArrayList<HomeItem>(); // folders: APP items; stacks: WIDGET/CARD items
    public int stackIndex; // stacks: the card showing
    public boolean smartRotate = true; // stacks

    /** Takes up a block of cells and isn't an icon: widgets, stacks and Prism cards. */
    public boolean isBlock() {
        return type == WIDGET || type == STACK || type == CARD;
    }

    public boolean isStack() {
        return type == STACK;
    }

    /** A Prism card ("note:<id>" or "feed"), standalone or inside a stack. */
    public static HomeItem card(String kind) {
        HomeItem i = new HomeItem();
        i.type = CARD;
        i.provider = kind;
        return i;
    }

    public boolean isDock() {
        return page == DOCK;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("t", type).put("p", page).put("x", cx).put("y", cy).put("w", sx).put("h", sy);
        if (pkg != null) o.put("pkg", pkg);
        if (cls != null) o.put("cls", cls);
        o.put("u", serial);
        if (sid != null) {
            o.put("sid", sid);
            if (type == APP && title != null) o.put("title", title);
        }
        if (type == APP && up != null) o.put("up", up.toJson());
        if (type == FOLDER && cover) o.put("cover", true);
        if (widgetId >= 0) o.put("wid", widgetId);
        if (provider != null) o.put("prov", provider);
        if (type == FOLDER) {
            o.put("title", title == null ? "Folder" : title);
            JSONArray a = new JSONArray();
            for (HomeItem k : kids) a.put(k.toJson());
            o.put("kids", a);
        }
        if (type == STACK) {
            JSONArray a = new JSONArray();
            for (HomeItem k : kids) a.put(k.toJson());
            o.put("kids", a);
            o.put("si", stackIndex);
            o.put("sr", smartRotate);
        }
        return o;
    }

    public static HomeItem fromJson(JSONObject o) {
        HomeItem i = new HomeItem();
        i.type = o.optInt("t");
        i.page = o.optInt("p");
        i.cx = o.optInt("x");
        i.cy = o.optInt("y");
        i.sx = Math.max(1, o.optInt("w", 1));
        i.sy = Math.max(1, o.optInt("h", 1));
        i.pkg = o.optString("pkg", null);
        i.cls = o.optString("cls", null);
        i.serial = o.optLong("u");
        i.sid = o.optString("sid", null);
        if (i.sid != null) i.title = o.optString("title", null);
        JSONObject up = o.optJSONObject("up");
        if (up != null && i.type == APP) i.up = fromJson(up);
        i.cover = i.type == FOLDER && o.optBoolean("cover");
        i.widgetId = o.optInt("wid", -1);
        i.provider = o.optString("prov", null);
        if (i.type == STACK) {
            i.stackIndex = o.optInt("si", 0);
            i.smartRotate = o.optBoolean("sr", true);
            JSONArray a = o.optJSONArray("kids");
            if (a != null) {
                for (int k = 0; k < a.length(); k++) {
                    try {
                        i.kids.add(fromJson(a.getJSONObject(k)));
                    } catch (JSONException ignored) {
                    }
                }
            }
        }
        if (i.type == FOLDER) {
            i.title = o.optString("title", "Folder");
            JSONArray a = o.optJSONArray("kids");
            if (a != null) {
                for (int k = 0; k < a.length(); k++) {
                    try {
                        i.kids.add(fromJson(a.getJSONObject(k)));
                    } catch (JSONException ignored) {
                    }
                }
            }
        }
        return i;
    }

    public static HomeItem forApp(AppEntry e, int page, int cx, int cy) {
        HomeItem i = new HomeItem();
        i.type = APP;
        i.page = page;
        i.cx = cx;
        i.cy = cy;
        i.pkg = e.pkg;
        i.cls = e.cls;
        i.serial = e.serial;
        i.sid = e.sid;
        if (e.sid != null) i.title = e.origLabel;
        return i;
    }

    /** The same app or shortcut as a new item, with no place yet. */
    static HomeItem copyOf(HomeItem app) {
        HomeItem i = new HomeItem();
        i.type = APP;
        i.pkg = app.pkg;
        i.cls = app.cls;
        i.serial = app.serial;
        i.sid = app.sid;
        i.title = app.sid != null ? app.title : null;
        i.up = app.up;
        return i;
    }

    public boolean isFolder() {
        return type == FOLDER;
    }

    public boolean sameApp(AppEntry e) {
        if (type != APP || !e.pkg.equals(pkg) || e.serial != serial) return false;
        return sid != null || e.sid != null ? sid != null && sid.equals(e.sid) : cls == null || cls.equals(e.cls);
    }
}
