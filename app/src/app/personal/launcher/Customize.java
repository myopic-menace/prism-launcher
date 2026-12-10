package app.personal.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Per-app names and icons, plus icon packs. */
final class Customize {
    private Customize() {}

    static final class Pack {
        String pkg, label;
    }

    private static JSONObject labels, icons, styles;
    private static String loadedPack;
    private static Map<String, String> byComponent = new HashMap<String, String>();
    private static Map<String, String> byPackage = new HashMap<String, String>();
    private static Resources packRes;

    private static JSONObject read(String k) {
        try {
            String s = LauncherApp.I.prefs.getString(k, null);
            return s == null ? new JSONObject() : new JSONObject(s);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private static synchronized void load() {
        if (labels == null) labels = read("custom_labels");
        if (icons == null) icons = read("custom_icons");
        if (styles == null) styles = read("glyph_styles");
    }

    /** Re-reads stored values (after a restore). */
    static synchronized void reset() {
        labels = null;
        icons = null;
        styles = null;
        loadedPack = null;
    }

    static synchronized String label(AppEntry key) {
        load();
        return labels.optString(key.componentKey(), null);
    }

    static synchronized String labelFor(String componentKey) {
        load();
        String v = labels.optString(componentKey, null);
        return v == null || v.length() == 0 ? null : v;
    }

    static synchronized void setLabel(AppEntry e, String label) {
        load();
        try {
            if (label == null || label.trim().length() == 0) labels.remove(e.componentKey());
            else labels.put(e.componentKey(), label.trim());
        } catch (Exception ignored) {
        }
        LauncherApp.I.prefs.putString("custom_labels", labels.toString());
    }

    static synchronized boolean hasCustomIcon(AppEntry e) {
        load();
        return icons.has(e.componentKey());
    }

    static synchronized boolean isCustomized(AppEntry e) {
        load();
        return icons.has(e.componentKey()) || labels.has(e.componentKey()) || styles.has(e.componentKey());
    }

    /** How this app's glyph is drawn in the tinted glass style (IconStore.STYLE_*; 0 = automatic). */
    static synchronized int glyphStyle(AppEntry e) {
        load();
        return styles.optInt(e.componentKey(), 0);
    }

    static synchronized void setGlyphStyle(AppEntry e, int style) {
        load();
        try {
            if (style == 0) styles.remove(e.componentKey());
            else styles.put(e.componentKey(), style);
        } catch (Exception ignored) {
        }
        LauncherApp.I.prefs.putString("glyph_styles", styles.toString());
    }

    static synchronized void clearIcon(Context c, AppEntry e) {
        load();
        String spec = icons.optString(e.componentKey(), null);
        icons.remove(e.componentKey());
        LauncherApp.I.prefs.putString("custom_icons", icons.toString());
        if (spec != null && spec.startsWith("file:")) new File(dir(c), spec.substring(5)).delete();
    }

    static synchronized void reset(Context c, AppEntry e) {
        clearIcon(c, e);
        setLabel(e, null);
        setGlyphStyle(e, 0);
    }

    private static File dir(Context c) {
        File d = new File(c.getFilesDir(), "icons");
        d.mkdirs();
        return d;
    }

    /** Saves a picked image as the app's icon (centre-cropped square). */
    static synchronized void setIconBitmap(Context c, AppEntry e, Bitmap src) {
        load();
        try {
            int n = 256;
            int side = Math.min(src.getWidth(), src.getHeight());
            Bitmap out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(out);
            android.graphics.Rect from = new android.graphics.Rect((src.getWidth() - side) / 2, (src.getHeight() - side) / 2,
                    (src.getWidth() + side) / 2, (src.getHeight() + side) / 2);
            cv.drawBitmap(src, from, new android.graphics.Rect(0, 0, n, n),
                    new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
            String name = Integer.toHexString(e.componentKey().hashCode()) + "_" + System.currentTimeMillis() + ".png";
            FileOutputStream fo = new FileOutputStream(new File(dir(c), name));
            try {
                out.compress(Bitmap.CompressFormat.PNG, 100, fo);
            } finally {
                fo.close();
            }
            clearIcon(c, e);
            icons.put(e.componentKey(), "file:" + name);
            LauncherApp.I.prefs.putString("custom_icons", icons.toString());
        } catch (Exception ignored) {
        }
    }

    static Drawable customIcon(Context c, AppEntry e) {
        String spec;
        synchronized (Customize.class) {
            load();
            spec = icons.optString(e.componentKey(), null);
        }
        if (spec == null || !spec.startsWith("file:")) return null;
        Bitmap b = BitmapFactory.decodeFile(new File(dir(c), spec.substring(5)).getPath());
        return b == null ? null : new BitmapDrawable(c.getResources(), b);
    }

    // ------------------------------------------------------------------ icon packs

    static List<Pack> packs(Context c) {
        PackageManager pm = c.getPackageManager();
        String[] actions = {"org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.gau.go.launcherex.theme",
                "app.lawnchair.icons.THEMED_ICON", "com.anddoes.launcher.THEME"};
        Map<String, Pack> out = new HashMap<String, Pack>();
        for (String a : actions) {
            try {
                for (ResolveInfo ri : pm.queryIntentActivities(new Intent(a), 0)) {
                    String p = ri.activityInfo.packageName;
                    if (out.containsKey(p)) continue;
                    Pack k = new Pack();
                    k.pkg = p;
                    k.label = String.valueOf(ri.activityInfo.applicationInfo.loadLabel(pm));
                    out.put(p, k);
                }
            } catch (Exception ignored) {
            }
        }
        List<Pack> l = new ArrayList<Pack>(out.values());
        java.util.Collections.sort(l, new java.util.Comparator<Pack>() {
            @Override
            public int compare(Pack a, Pack b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return l;
    }

    static String pack() {
        return LauncherApp.I.prefs.getString("icon_pack", null);
    }

    static void setPack(String pkg) {
        if (pkg == null) LauncherApp.I.prefs.putString("icon_pack", "");
        else LauncherApp.I.prefs.putString("icon_pack", pkg);
        synchronized (Customize.class) {
            loadedPack = null;
        }
    }

    private static synchronized void loadPack(Context c) {
        String p = pack();
        if (p == null) p = "";
        if (p.equals(loadedPack)) return;
        loadedPack = p;
        byComponent = new HashMap<String, String>();
        byPackage = new HashMap<String, String>();
        packRes = null;
        if (p.length() == 0) return;
        try {
            PackageManager pm = c.getPackageManager();
            Resources r = pm.getResourcesForApplication(p);
            XmlPullParser xp = null;
            int id = r.getIdentifier("appfilter", "xml", p);
            if (id != 0) {
                xp = r.getXml(id);
            } else {
                try {
                    InputStream in = r.getAssets().open("appfilter.xml");
                    xp = XmlPullParserFactory.newInstance().newPullParser();
                    xp.setInput(in, "UTF-8");
                } catch (Exception ignored) {
                }
            }
            if (xp == null) return;
            packRes = r;
            int ev = xp.getEventType();
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && "item".equals(xp.getName())) {
                    String comp = xp.getAttributeValue(null, "component");
                    String dr = xp.getAttributeValue(null, "drawable");
                    if (comp != null && dr != null && comp.startsWith("ComponentInfo{") && comp.endsWith("}")) {
                        String cn = comp.substring(14, comp.length() - 1);
                        int sl = cn.indexOf('/');
                        if (sl > 0) {
                            String pk = cn.substring(0, sl), cl = cn.substring(sl + 1);
                            if (cl.startsWith(".")) cl = pk + cl;
                            if (!byComponent.containsKey(pk + "/" + cl)) byComponent.put(pk + "/" + cl, dr);
                            if (!byPackage.containsKey(pk)) byPackage.put(pk, dr);
                        }
                    }
                }
                ev = xp.next();
            }
        } catch (Throwable t) {
            packRes = null;
        }
    }

    static Drawable packIcon(Context c, AppEntry e) {
        loadPack(c);
        if (packRes == null) return null;
        String name = byComponent.get(e.pkg + "/" + e.cls);
        if (name == null) name = byPackage.get(e.pkg);
        if (name == null) return null;
        try {
            int id = packRes.getIdentifier(name, "drawable", pack());
            if (id == 0) id = packRes.getIdentifier(name, "mipmap", pack());
            if (id == 0) return null;
            return packRes.getDrawable(id, null);
        } catch (Throwable t) {
            return null;
        }
    }

    // ------------------------------------------------------------------ backup helpers

    static synchronized JSONObject exportJson(Context c) throws Exception {
        load();
        JSONObject o = new JSONObject();
        o.put("labels", labels);
        JSONObject ic = new JSONObject();
        Iterator<String> it = icons.keys();
        while (it.hasNext()) {
            String k = it.next();
            String spec = icons.getString(k);
            if (spec.startsWith("file:")) {
                File f = new File(dir(c), spec.substring(5));
                byte[] data = new byte[(int) f.length()];
                java.io.FileInputStream in = new java.io.FileInputStream(f);
                try {
                    int off = 0;
                    while (off < data.length) {
                        int n = in.read(data, off, data.length - off);
                        if (n < 0) break;
                        off += n;
                    }
                } finally {
                    in.close();
                }
                ic.put(k, android.util.Base64.encodeToString(data, android.util.Base64.NO_WRAP));
            }
        }
        o.put("icons", ic);
        return o;
    }

    static synchronized void importJson(Context c, JSONObject o) throws Exception {
        JSONObject lb = o.optJSONObject("labels");
        labels = lb == null ? new JSONObject() : lb;
        LauncherApp.I.prefs.putString("custom_labels", labels.toString());
        icons = new JSONObject();
        JSONObject ic = o.optJSONObject("icons");
        if (ic != null) {
            Iterator<String> it = ic.keys();
            while (it.hasNext()) {
                String k = it.next();
                byte[] data = android.util.Base64.decode(ic.getString(k), android.util.Base64.NO_WRAP);
                String name = Integer.toHexString(k.hashCode()) + "_r" + System.currentTimeMillis() + ".png";
                FileOutputStream fo = new FileOutputStream(new File(dir(c), name));
                try {
                    fo.write(data);
                } finally {
                    fo.close();
                }
                icons.put(k, "file:" + name);
            }
        }
        LauncherApp.I.prefs.putString("custom_icons", icons.toString());
    }
}
