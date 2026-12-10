package app.personal.launcher;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/* loaded from: classes.dex */
public final class HomeItem {
    public static final int APP = 0;
    public static final int CARD = 4;
    public static final int DOCK = -1;
    public static final int FOLDER = 2;
    public static final int STACK = 3;
    public static final int WIDGET = 1;
    public String cls;
    public int cx;
    public int cy;
    public int page;
    public String pkg;
    public String provider;
    public long serial;
    public int stackIndex;
    public String title;
    public int type;
    public int sx = 1;
    public int sy = 1;
    public int widgetId = -1;
    public List<HomeItem> kids = new ArrayList();
    public boolean smartRotate = true;

    public static HomeItem card(String str) {
        HomeItem homeItem = new HomeItem();
        homeItem.type = 4;
        homeItem.provider = str;
        return homeItem;
    }

    public static HomeItem forApp(AppEntry appEntry, int i, int i2, int i3) {
        HomeItem homeItem = new HomeItem();
        homeItem.type = 0;
        homeItem.page = i;
        homeItem.cx = i2;
        homeItem.cy = i3;
        homeItem.pkg = appEntry.pkg;
        homeItem.cls = appEntry.cls;
        homeItem.serial = appEntry.serial;
        return homeItem;
    }

    public static HomeItem fromJson(JSONObject jSONObject) {
        HomeItem homeItem = new HomeItem();
        homeItem.type = jSONObject.optInt("t");
        homeItem.page = jSONObject.optInt("p");
        homeItem.cx = jSONObject.optInt("x");
        homeItem.cy = jSONObject.optInt("y");
        homeItem.sx = Math.max(1, jSONObject.optInt("w", 1));
        homeItem.sy = Math.max(1, jSONObject.optInt("h", 1));
        homeItem.pkg = jSONObject.optString("pkg", null);
        homeItem.cls = jSONObject.optString("cls", null);
        homeItem.serial = jSONObject.optLong("u");
        homeItem.widgetId = jSONObject.optInt("wid", -1);
        homeItem.provider = jSONObject.optString("prov", null);
        if (homeItem.type == 3) {
            homeItem.stackIndex = jSONObject.optInt("si", 0);
            homeItem.smartRotate = jSONObject.optBoolean("sr", true);
            JSONArray optJSONArray = jSONObject.optJSONArray("kids");
            if (optJSONArray != null) {
                for (int i = 0; i < optJSONArray.length(); i++) {
                    try {
                        homeItem.kids.add(fromJson(optJSONArray.getJSONObject(i)));
                    } catch (JSONException e) {
                    }
                }
            }
        }
        if (homeItem.type == 2) {
            homeItem.title = jSONObject.optString("title", "Folder");
            JSONArray optJSONArray2 = jSONObject.optJSONArray("kids");
            if (optJSONArray2 != null) {
                for (int i2 = 0; i2 < optJSONArray2.length(); i2++) {
                    try {
                        homeItem.kids.add(fromJson(optJSONArray2.getJSONObject(i2)));
                    } catch (JSONException e2) {
                    }
                }
            }
        }
        return homeItem;
    }

    public boolean isBlock() {
        return this.type == 1 || this.type == 3 || this.type == 4;
    }

    public boolean isDock() {
        return this.page == -1;
    }

    public boolean isFolder() {
        return this.type == 2;
    }

    public boolean isStack() {
        return this.type == 3;
    }

    public boolean sameApp(AppEntry appEntry) {
        return this.type == 0 && appEntry.pkg.equals(this.pkg) && appEntry.serial == this.serial && (this.cls == null || this.cls.equals(appEntry.cls));
    }

    public JSONObject toJson() throws JSONException {
        JSONObject jSONObject = new JSONObject();
        jSONObject.put("t", this.type).put("p", this.page).put("x", this.cx).put("y", this.cy).put("w", this.sx).put("h", this.sy);
        if (this.pkg != null) {
            jSONObject.put("pkg", this.pkg);
        }
        if (this.cls != null) {
            jSONObject.put("cls", this.cls);
        }
        jSONObject.put("u", this.serial);
        if (this.widgetId >= 0) {
            jSONObject.put("wid", this.widgetId);
        }
        if (this.provider != null) {
            jSONObject.put("prov", this.provider);
        }
        if (this.type == 2) {
            jSONObject.put("title", this.title == null ? "Folder" : this.title);
            JSONArray jSONArray = new JSONArray();
            Iterator<HomeItem> it = this.kids.iterator();
            while (it.hasNext()) {
                jSONArray.put(it.next().toJson());
            }
            jSONObject.put("kids", jSONArray);
        }
        if (this.type == 3) {
            JSONArray jSONArray2 = new JSONArray();
            Iterator<HomeItem> it2 = this.kids.iterator();
            while (it2.hasNext()) {
                jSONArray2.put(it2.next().toJson());
            }
            jSONObject.put("kids", jSONArray2);
            jSONObject.put("si", this.stackIndex);
            jSONObject.put("sr", this.smartRotate);
        }
        return jSONObject;
    }
}
