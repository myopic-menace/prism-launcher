package app.personal.launcher;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/* loaded from: classes.dex */
final class Backup {
    private Backup() {
    }

    private static String blankNull(String str) {
        if (str == null || str.length() == 0) {
            return null;
        }
        return str;
    }

    static JSONObject build(Context context) throws Exception {
        JSONObject jSONObject = new JSONObject();
        jSONObject.put("app", "prism");
        jSONObject.put("version", 1);
        jSONObject.put("created", System.currentTimeMillis());
        JSONObject jSONObject2 = new JSONObject();
        for (Map.Entry<String, ?> entry : LauncherApp.I.prefs.all().entrySet()) {
            Object value = entry.getValue();
            JSONObject jSONObject3 = new JSONObject();
            if (value instanceof Boolean) {
                jSONObject3.put("b", value);
            } else if (value instanceof Integer) {
                jSONObject3.put("i", value);
            } else if (value instanceof Long) {
                jSONObject3.put("l", value);
            } else if (value instanceof Float) {
                jSONObject3.put("f", ((Float) value).floatValue());
            } else if (value instanceof String) {
                jSONObject3.put("s", value);
            } else if (value instanceof Set) {
                JSONArray jSONArray = new JSONArray();
                Iterator it = ((Set) value).iterator();
                while (it.hasNext()) {
                    jSONArray.put(String.valueOf(it.next()));
                }
                jSONObject3.put("set", jSONArray);
            }
            jSONObject2.put(entry.getKey(), jSONObject3);
        }
        jSONObject.put("prefs", jSONObject2);
        jSONObject.put("custom", Customize.exportJson(context));
        FeedDb feedDb = LauncherApp.I.feedDb;
        JSONArray jSONArray2 = new JSONArray();
        for (Feed feed : feedDb.feeds()) {
            JSONObject jSONObject4 = new JSONObject();
            jSONObject4.put("url", feed.url).put("title", feed.title == null ? "" : feed.title).put("site", feed.siteUrl == null ? "" : feed.siteUrl).put("category", feed.category == null ? "" : feed.category).put("notify", feed.notify).put("icon", feed.iconUrl == null ? "" : feed.iconUrl);
            jSONArray2.put(jSONObject4);
        }
        jSONObject.put(FeedSync.CHANNEL, jSONArray2);
        jSONObject.put(FeedDb.SAVED, feedDb.exportSaved());
        return jSONObject;
    }

    /* JADX WARN: Can't wrap try/catch for region: R(15:5|(4:8|(3:51|52|53)(3:10|11|(3:48|49|50)(3:13|14|(3:45|46|47)(3:16|17|(3:42|43|44)(3:19|20|(5:35|36|(1:38)(1:41)|39|40)(3:22|23|(6:25|26|(2:29|27)|30|31|32)(1:34))))))|33|6)|54|55|56|57|(1:59)|61|(2:62|63)|(5:(2:82|(5:84|(1:86)(1:96)|87|(1:95)(2:89|(2:91|92)(1:94))|93)(0))|66|(1:68)|70|(1:72)(2:74|75))(0)|65|66|(0)|70|(0)(0)) */
    /* JADX WARN: Code restructure failed: missing block: B:76:0x01a5, code lost:
    
        r1 = move-exception;
     */
    /* JADX WARN: Code restructure failed: missing block: B:77:0x01a6, code lost:
    
        app.personal.launcher.ErrorLog.record("Restoring saved articles", r1);
     */
    /* JADX WARN: Code restructure failed: missing block: B:78:0x01af, code lost:
    
        if (r7.length() > 0) goto L76;
     */
    /* JADX WARN: Code restructure failed: missing block: B:79:0x01b1, code lost:
    
        r1 = ", ";
     */
    /* JADX WARN: Code restructure failed: missing block: B:80:0x01b3, code lost:
    
        r7.append(r1).append("saved articles");
     */
    /* JADX WARN: Code restructure failed: missing block: B:81:0x01bd, code lost:
    
        r1 = "";
     */
    /* JADX WARN: Removed duplicated region for block: B:68:0x0181 A[Catch: Exception -> 0x01a5, TRY_LEAVE, TryCatch #1 {Exception -> 0x01a5, blocks: (B:66:0x0179, B:68:0x0181), top: B:65:0x0179 }] */
    /* JADX WARN: Removed duplicated region for block: B:72:0x01a0 A[ORIG_RETURN, RETURN] */
    /* JADX WARN: Removed duplicated region for block: B:74:0x01c0  */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    static java.lang.String restore(android.content.Context r10, org.json.JSONObject r11) throws java.lang.Exception {
        /*
            Method dump skipped, instructions count: 453
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: app.personal.launcher.Backup.restore(android.content.Context, org.json.JSONObject):java.lang.String");
    }

    private static String unbindWidgets(Context context, String str) {
        try {
            JSONArray jSONArray = new JSONArray(str);
            for (int i = 0; i < jSONArray.length(); i++) {
                JSONObject jSONObject = jSONArray.getJSONObject(i);
                if (jSONObject.optInt("t") == 1 && !widgetLives(context, jSONObject)) {
                    jSONObject.remove("wid");
                }
                JSONArray optJSONArray = jSONObject.optInt("t") == 3 ? jSONObject.optJSONArray("kids") : null;
                if (optJSONArray != null) {
                    for (int i2 = 0; i2 < optJSONArray.length(); i2++) {
                        JSONObject jSONObject2 = optJSONArray.getJSONObject(i2);
                        if (jSONObject2.optInt("t") == 1 && !widgetLives(context, jSONObject2)) {
                            jSONObject2.remove("wid");
                        }
                    }
                }
            }
            return jSONArray.toString();
        } catch (Exception e) {
            return str;
        }
    }

    private static boolean widgetLives(Context context, JSONObject jSONObject) {
        AppWidgetProviderInfo appWidgetInfo;
        try {
            int optInt = jSONObject.optInt("wid", -1);
            if (optInt < 0 || (appWidgetInfo = AppWidgetManager.getInstance(context).getAppWidgetInfo(optInt)) == null || appWidgetInfo.provider == null) {
                return false;
            }
            return appWidgetInfo.provider.flattenToString().equals(jSONObject.optString("prov"));
        } catch (Exception e) {
            return false;
        }
    }
}
