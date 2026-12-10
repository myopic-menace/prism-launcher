package app.personal.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.Base64;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParserFactory;

/* loaded from: classes.dex */
final class Customize {
    private static Map<String, String> byComponent = new HashMap();
    private static Map<String, String> byPackage = new HashMap();
    private static JSONObject icons;
    private static JSONObject labels;
    private static String loadedPack;
    private static Resources packRes;
    private static JSONObject styles;

    static final class Pack {
        String label;
        String pkg;

        Pack() {
        }
    }

    private Customize() {
    }

    static synchronized void clearIcon(Context context, AppEntry appEntry) {
        synchronized (Customize.class) {
            load();
            String optString = icons.optString(appEntry.componentKey(), null);
            icons.remove(appEntry.componentKey());
            LauncherApp.I.prefs.putString("custom_icons", icons.toString());
            if (optString != null && optString.startsWith("file:")) {
                new File(dir(context), optString.substring(5)).delete();
            }
        }
    }

    static Drawable customIcon(Context context, AppEntry appEntry) {
        String optString;
        Bitmap decodeFile;
        synchronized (Customize.class) {
            load();
            optString = icons.optString(appEntry.componentKey(), null);
        }
        if (optString == null || !optString.startsWith("file:") || (decodeFile = BitmapFactory.decodeFile(new File(dir(context), optString.substring(5)).getPath())) == null) {
            return null;
        }
        return new BitmapDrawable(context.getResources(), decodeFile);
    }

    private static File dir(Context context) {
        File file = new File(context.getFilesDir(), "icons");
        file.mkdirs();
        return file;
    }

    static synchronized JSONObject exportJson(Context context) throws Exception {
        JSONObject jSONObject;
        int read;
        synchronized (Customize.class) {
            load();
            jSONObject = new JSONObject();
            jSONObject.put("labels", labels);
            JSONObject jSONObject2 = new JSONObject();
            Iterator<String> keys = icons.keys();
            while (keys.hasNext()) {
                String next = keys.next();
                String string = icons.getString(next);
                if (string.startsWith("file:")) {
                    File file = new File(dir(context), string.substring(5));
                    byte[] bArr = new byte[(int) file.length()];
                    FileInputStream fileInputStream = new FileInputStream(file);
                    int i = 0;
                    while (i < bArr.length && (read = fileInputStream.read(bArr, i, bArr.length - i)) >= 0) {
                        try {
                            i += read;
                        } catch (Throwable th) {
                            fileInputStream.close();
                            throw th;
                        }
                    }
                    fileInputStream.close();
                    jSONObject2.put(next, Base64.encodeToString(bArr, 2));
                }
            }
            jSONObject.put("icons", jSONObject2);
        }
        return jSONObject;
    }

    static synchronized int glyphStyle(AppEntry appEntry) {
        int optInt;
        synchronized (Customize.class) {
            load();
            optInt = styles.optInt(appEntry.componentKey(), 0);
        }
        return optInt;
    }

    static synchronized boolean hasCustomIcon(AppEntry appEntry) {
        boolean has;
        synchronized (Customize.class) {
            load();
            has = icons.has(appEntry.componentKey());
        }
        return has;
    }

    static synchronized void importJson(Context context, JSONObject jSONObject) throws Exception {
        synchronized (Customize.class) {
            JSONObject optJSONObject = jSONObject.optJSONObject("labels");
            if (optJSONObject == null) {
                optJSONObject = new JSONObject();
            }
            labels = optJSONObject;
            LauncherApp.I.prefs.putString("custom_labels", labels.toString());
            icons = new JSONObject();
            JSONObject optJSONObject2 = jSONObject.optJSONObject("icons");
            if (optJSONObject2 != null) {
                Iterator<String> keys = optJSONObject2.keys();
                while (keys.hasNext()) {
                    String next = keys.next();
                    byte[] decode = Base64.decode(optJSONObject2.getString(next), 2);
                    String str = Integer.toHexString(next.hashCode()) + "_r" + System.currentTimeMillis() + ".png";
                    FileOutputStream fileOutputStream = new FileOutputStream(new File(dir(context), str));
                    try {
                        fileOutputStream.write(decode);
                        fileOutputStream.close();
                        icons.put(next, "file:" + str);
                    } catch (Throwable th) {
                        fileOutputStream.close();
                        throw th;
                    }
                }
            }
            LauncherApp.I.prefs.putString("custom_icons", icons.toString());
        }
    }

    static synchronized boolean isCustomized(AppEntry appEntry) {
        boolean z;
        synchronized (Customize.class) {
            load();
            if (!icons.has(appEntry.componentKey()) && !labels.has(appEntry.componentKey())) {
                z = styles.has(appEntry.componentKey());
            }
        }
        return z;
    }

    static synchronized String label(AppEntry appEntry) {
        String optString;
        synchronized (Customize.class) {
            load();
            optString = labels.optString(appEntry.componentKey(), null);
        }
        return optString;
    }

    /* JADX WARN: Code restructure failed: missing block: B:7:0x0014, code lost:
    
        if (r0.length() == 0) goto L8;
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    static synchronized java.lang.String labelFor(java.lang.String r4) {
        /*
            r1 = 0
            java.lang.Class<app.personal.launcher.Customize> r2 = app.personal.launcher.Customize.class
            monitor-enter(r2)
            load()     // Catch: java.lang.Throwable -> L19
            org.json.JSONObject r0 = app.personal.launcher.Customize.labels     // Catch: java.lang.Throwable -> L19
            r3 = 0
            java.lang.String r0 = r0.optString(r4, r3)     // Catch: java.lang.Throwable -> L19
            if (r0 == 0) goto L16
            int r3 = r0.length()     // Catch: java.lang.Throwable -> L19
            if (r3 != 0) goto L17
        L16:
            r0 = r1
        L17:
            monitor-exit(r2)
            return r0
        L19:
            r0 = move-exception
            monitor-exit(r2)
            throw r0
        */
        throw new UnsupportedOperationException("Method not decompiled: app.personal.launcher.Customize.labelFor(java.lang.String):java.lang.String");
    }

    private static synchronized void load() {
        synchronized (Customize.class) {
            if (labels == null) {
                labels = read("custom_labels");
            }
            if (icons == null) {
                icons = read("custom_icons");
            }
            if (styles == null) {
                styles = read("glyph_styles");
            }
        }
    }

    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Type inference failed for: r0v0 */
    /* JADX WARN: Type inference failed for: r0v4 */
    /* JADX WARN: Type inference failed for: r0v5, types: [org.xmlpull.v1.XmlPullParser] */
    private static synchronized void loadPack(Context context) {
        XmlResourceParser xmlResourceParser;
        String substring;
        int indexOf;
        ?? r0 = 0;
        synchronized (Customize.class) {
            String pack = pack();
            if (pack == null) {
                pack = "";
            }
            if (!pack.equals(loadedPack)) {
                loadedPack = pack;
                byComponent = new HashMap();
                byPackage = new HashMap();
                packRes = null;
                if (pack.length() != 0) {
                    try {
                        Resources resourcesForApplication = context.getPackageManager().getResourcesForApplication(pack);
                        int identifier = resourcesForApplication.getIdentifier("appfilter", "xml", pack);
                        if (identifier != 0) {
                            xmlResourceParser = resourcesForApplication.getXml(identifier);
                        } else {
                            try {
                                InputStream open = resourcesForApplication.getAssets().open("appfilter.xml");
                                r0 = XmlPullParserFactory.newInstance().newPullParser();
                                r0.setInput(open, "UTF-8");
                                xmlResourceParser = r0;
                            } catch (Exception e) {
                                xmlResourceParser = r0;
                            }
                        }
                        if (xmlResourceParser != null) {
                            packRes = resourcesForApplication;
                            for (int eventType = xmlResourceParser.getEventType(); eventType != 1; eventType = xmlResourceParser.next()) {
                                if (eventType == 2) {
                                    if ("item".equals(xmlResourceParser.getName())) {
                                        String attributeValue = xmlResourceParser.getAttributeValue(null, "component");
                                        String attributeValue2 = xmlResourceParser.getAttributeValue(null, "drawable");
                                        if (attributeValue != null && attributeValue2 != null && attributeValue.startsWith("ComponentInfo{") && attributeValue.endsWith("}") && (indexOf = (substring = attributeValue.substring(14, attributeValue.length() - 1)).indexOf(47)) > 0) {
                                            String substring2 = substring.substring(0, indexOf);
                                            String substring3 = substring.substring(indexOf + 1);
                                            if (substring3.startsWith(".")) {
                                                substring3 = substring2 + substring3;
                                            }
                                            if (!byComponent.containsKey(substring2 + "/" + substring3)) {
                                                byComponent.put(substring2 + "/" + substring3, attributeValue2);
                                            }
                                            if (!byPackage.containsKey(substring2)) {
                                                byPackage.put(substring2, attributeValue2);
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } catch (Throwable th) {
                        packRes = null;
                    }
                }
            }
        }
    }

    static String pack() {
        return LauncherApp.I.prefs.getString("icon_pack", null);
    }

    static Drawable packIcon(Context context, AppEntry appEntry) {
        loadPack(context);
        if (packRes == null) {
            return null;
        }
        String str = byComponent.get(appEntry.pkg + "/" + appEntry.cls);
        String str2 = str == null ? byPackage.get(appEntry.pkg) : str;
        if (str2 == null) {
            return null;
        }
        try {
            int identifier = packRes.getIdentifier(str2, "drawable", pack());
            if (identifier == 0) {
                identifier = packRes.getIdentifier(str2, "mipmap", pack());
            }
            if (identifier == 0) {
                return null;
            }
            return packRes.getDrawable(identifier, null);
        } catch (Throwable th) {
            return null;
        }
    }

    static List<Pack> packs(Context context) {
        PackageManager packageManager = context.getPackageManager();
        HashMap hashMap = new HashMap();
        for (String str : new String[]{"org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.gau.go.launcherex.theme", "app.lawnchair.icons.THEMED_ICON", "com.anddoes.launcher.THEME"}) {
            try {
                for (ResolveInfo resolveInfo : packageManager.queryIntentActivities(new Intent(str), 0)) {
                    String str2 = resolveInfo.activityInfo.packageName;
                    if (!hashMap.containsKey(str2)) {
                        Pack pack = new Pack();
                        pack.pkg = str2;
                        pack.label = String.valueOf(resolveInfo.activityInfo.applicationInfo.loadLabel(packageManager));
                        hashMap.put(str2, pack);
                    }
                }
            } catch (Exception e) {
            }
        }
        ArrayList arrayList = new ArrayList(hashMap.values());
        Collections.sort(arrayList, new Comparator<Pack>() { // from class: app.personal.launcher.Customize.1
            @Override // java.util.Comparator
            public int compare(Pack pack2, Pack pack3) {
                return pack2.label.compareToIgnoreCase(pack3.label);
            }
        });
        return arrayList;
    }

    private static JSONObject read(String str) {
        try {
            String string = LauncherApp.I.prefs.getString(str, null);
            return string == null ? new JSONObject() : new JSONObject(string);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    static synchronized void reset() {
        synchronized (Customize.class) {
            labels = null;
            icons = null;
            styles = null;
            loadedPack = null;
        }
    }

    static synchronized void reset(Context context, AppEntry appEntry) {
        synchronized (Customize.class) {
            clearIcon(context, appEntry);
            setLabel(appEntry, null);
            setGlyphStyle(appEntry, 0);
        }
    }

    static synchronized void setGlyphStyle(AppEntry appEntry, int i) {
        synchronized (Customize.class) {
            load();
            try {
                if (i == 0) {
                    styles.remove(appEntry.componentKey());
                } else {
                    styles.put(appEntry.componentKey(), i);
                }
            } catch (Exception e) {
            }
            LauncherApp.I.prefs.putString("glyph_styles", styles.toString());
        }
    }

    static synchronized void setIconBitmap(Context context, AppEntry appEntry, Bitmap bitmap) {
        synchronized (Customize.class) {
            load();
            try {
                int min = Math.min(bitmap.getWidth(), bitmap.getHeight());
                Bitmap createBitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
                new Canvas(createBitmap).drawBitmap(bitmap, new Rect((bitmap.getWidth() - min) / 2, (bitmap.getHeight() - min) / 2, (bitmap.getWidth() + min) / 2, (min + bitmap.getHeight()) / 2), new Rect(0, 0, 256, 256), new Paint(2));
                String str = Integer.toHexString(appEntry.componentKey().hashCode()) + "_" + System.currentTimeMillis() + ".png";
                FileOutputStream fileOutputStream = new FileOutputStream(new File(dir(context), str));
                try {
                    createBitmap.compress(Bitmap.CompressFormat.PNG, 100, fileOutputStream);
                    fileOutputStream.close();
                    clearIcon(context, appEntry);
                    icons.put(appEntry.componentKey(), "file:" + str);
                    LauncherApp.I.prefs.putString("custom_icons", icons.toString());
                } catch (Throwable th) {
                    fileOutputStream.close();
                    throw th;
                }
            } catch (Exception e) {
            }
        }
    }

    static synchronized void setLabel(AppEntry appEntry, String str) {
        synchronized (Customize.class) {
            load();
            if (str != null) {
                if (str.trim().length() != 0) {
                    labels.put(appEntry.componentKey(), str.trim());
                    LauncherApp.I.prefs.putString("custom_labels", labels.toString());
                }
            }
            labels.remove(appEntry.componentKey());
            LauncherApp.I.prefs.putString("custom_labels", labels.toString());
        }
    }

    static void setPack(String str) {
        if (str == null) {
            LauncherApp.I.prefs.putString("icon_pack", "");
        } else {
            LauncherApp.I.prefs.putString("icon_pack", str);
        }
        synchronized (Customize.class) {
            loadedPack = null;
        }
    }
}
