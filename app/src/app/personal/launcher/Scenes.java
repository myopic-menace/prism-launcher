package app.personal.launcher;

import android.app.WallpaperColors;
import android.app.WallpaperInfo;
import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * Prism's own wallpapers: their names, shaders and finished stills (assets/scenes/). A scene is
 * always 412 units across, top aligned, and black below, so one still fits any phone.
 */
final class Scenes {
    private Scenes() {}

    static final int FIREBALLS = 0, FAN = 1, TRAILS = 2, AURORA = 3;
    static final String[] NAMES = {"Two Fireballs", "Fan", "Star Trails", "Aurora"};
    private static final String[] FILES = {"fireballs", "fan", "trails", "aurora"};

    /** Whether one of these is the phone's wallpaper now. Kept in the settings too, so the first frame after a start is right. */
    static boolean active() {
        return LauncherApp.I.prefs.sceneOn();
    }

    static int current() {
        return LauncherApp.I.prefs.scene();
    }

    /** Asks the system which wallpaper is set (slow, so off the main thread); true when the answer changed. */
    static boolean check(Context c) {
        boolean on = false;
        try {
            WallpaperInfo i = WallpaperManager.getInstance(c).getWallpaperInfo();
            on = i != null && PrismWallpaper.class.getName().equals(i.getServiceName()) && c.getPackageName().equals(i.getPackageName());
        } catch (Exception e) {
            return false;
        }
        Prefs p = LauncherApp.I.prefs;
        if (p.sceneOn() == on) return false;
        p.setSceneOn(on);
        return true;
    }

    /** The scene as Home shows it, 412 by 1000. */
    static Bitmap still(Context c, int scene) {
        byte[] b = read(c, "scenes/" + FILES[scene] + ".webp");
        return b == null ? null : BitmapFactory.decodeByteArray(b, 0, b.length);
    }

    static String shader(Context c, int scene) {
        byte[] b = read(c, "scenes/" + FILES[scene] + ".frag");
        return b == null ? "" : new String(b, java.nio.charset.StandardCharsets.UTF_8);
    }

    private static byte[] read(Context c, String name) {
        InputStream in = null;
        try {
            in = c.getAssets().open(name);
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n);
            return o.toByteArray();
        } catch (Exception e) {
            return null;
        } finally {
            try {
                if (in != null) in.close();
            } catch (Exception ignored) {
            }
        }
    }

    /** A scene's main colours, for the "Wallpaper" colour preset and the phone's own theme. */
    static WallpaperColors colours(int scene) {
        int a, b, d;
        switch (scene) {
            case FAN:
                a = 0xFF8F86D6;
                b = 0xFF7FA6D8;
                d = 0xFFC79BE0;
                break;
            case TRAILS:
                a = 0xFF7F8FD0;
                b = 0xFFA9C6E8;
                d = 0xFFB9A0DC;
                break;
            case AURORA:
                a = 0xFF6FC7BE;
                b = 0xFF8C9BE0;
                d = 0xFFB08ACB;
                break;
            default:
                a = 0xFF7D94E0;
                b = 0xFF7FD9D0;
                d = 0xFFB184DC;
        }
        return new WallpaperColors(Color.valueOf(a), Color.valueOf(b), Color.valueOf(d), WallpaperColors.HINT_SUPPORTS_DARK_THEME);
    }
}
