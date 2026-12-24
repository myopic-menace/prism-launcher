package app.personal.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Iterator;

/** Per-app names and icons. (Icon packs were taken out in 5.2.1.) */
final class Customize {
    private Customize() {}

    private static JSONObject labels, icons, styles, drawings;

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
        if (drawings == null) drawings = read("icon_drawings");
    }

    /** Re-reads stored values (after a restore). */
    static synchronized void reset() {
        labels = null;
        icons = null;
        styles = null;
        drawings = null;
    }

    /**
     * The key {@code e}'s setting is stored under in {@code map}: its own, or, for an app in the private
     * space or a work profile that has none of its own, the same app's in the main profile. So the
     * private copy of an app looks like the one you set up (5.2.1: a Vanadium set to Detail on Home
     * showed as a plain disc in the private space). Setting the copy by hand still gives it its own.
     */
    private static String own(JSONObject map, AppEntry e) {
        String k = e.componentKey();
        if (map.has(k) || !(e.isPrivate || e.isWork)) return k;
        int bar = k.lastIndexOf('|');
        if (bar < 0) return k;
        String prefix = k.substring(0, bar + 1);
        long mine = mainSerial();
        String any = null;
        Iterator<String> it = map.keys();
        while (it.hasNext()) {
            String o = it.next();
            if (!o.startsWith(prefix) || o.equals(k)) continue;
            if (mine >= 0 && o.equals(prefix + mine)) return o;
            if (any == null) any = o;
        }
        return any != null && mine < 0 ? any : k;
    }

    /** The main profile's serial number, or -1 if it can't be read. */
    private static long mainSerial() {
        try {
            android.os.UserManager um = LauncherApp.I.getSystemService(android.os.UserManager.class);
            return um.getSerialNumberForUser(android.os.Process.myUserHandle());
        } catch (Throwable t) {
            return -1;
        }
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
        return icons.has(e.componentKey()) || labels.has(e.componentKey()) || styles.has(e.componentKey())
                || drawings.has(e.componentKey());
    }

    /** How this app's glyph is drawn in the tinted glass style (IconStore.STYLE_*; 0 = automatic). */
    static synchronized int glyphStyle(AppEntry e) {
        load();
        return styles.optInt(own(styles, e), 0);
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

    /** A Two-tone drawing picked by hand: DRAWING_AUTO lets Prism decide, DRAWING_NONE keeps the app's own glyph. */
    static final int DRAWING_AUTO = -2, DRAWING_NONE = -1;

    static synchronized int drawing(AppEntry e) {
        load();
        int i = drawings.optInt(own(drawings, e), DRAWING_AUTO);
        return i >= DRAWING_NONE && i < TwoTone.NAMES.length ? i : DRAWING_AUTO;
    }

    static synchronized void setDrawing(AppEntry e, int id) {
        load();
        try {
            if (id == DRAWING_AUTO) drawings.remove(e.componentKey());
            else drawings.put(e.componentKey(), id);
        } catch (Exception ignored) {
        }
        LauncherApp.I.prefs.putString("icon_drawings", drawings.toString());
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
        setDrawing(e, DRAWING_AUTO);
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
            spec = icons.optString(own(icons, e), null);
        }
        if (spec == null || !spec.startsWith("file:")) return null;
        Bitmap b = BitmapFactory.decodeFile(new File(dir(c), spec.substring(5)).getPath());
        return b == null ? null : new BitmapDrawable(c.getResources(), b);
    }

    /** A chosen picture, shrunk to a sensible size and the way up its camera held it. Throws if it can't be read. */
    static Bitmap picture(byte[] file) throws java.io.IOException {
        ImageDecoder.Source from = ImageDecoder.createSource(java.nio.ByteBuffer.wrap(file));
        return ImageDecoder.decodeBitmap(from, new ImageDecoder.OnHeaderDecodedListener() {
            @Override
            public void onHeaderDecoded(ImageDecoder d, ImageDecoder.ImageInfo info, ImageDecoder.Source s) {
                d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); // its pixels are read
                // by the longest side, so a tall panorama is shrunk too
                int by = 1, side = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                while (side / by > 1024) by *= 2;
                d.setTargetSampleSize(by);
            }
        });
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
                if (!f.isFile()) continue; // one lost picture mustn't stop the whole backup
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
