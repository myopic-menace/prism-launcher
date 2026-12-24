package app.personal.launcher;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.Toast;

import java.net.URI;

public final class Util {
    private Util() {}

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static float dpf(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    public static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    public static int clampi(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    public static boolean isNight(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    public static int withAlpha(int color, int a) {
        return (color & 0x00ffffff) | (clampi(a, 0, 255) << 24);
    }

    public static int mix(int a, int b, float t) {
        t = clamp(t, 0f, 1f);
        int ar = Color.alpha(a), rr = Color.red(a), gr = Color.green(a), br = Color.blue(a);
        int a2 = Color.alpha(b), r2 = Color.red(b), g2 = Color.green(b), b2 = Color.blue(b);
        return Color.argb(Math.round(ar + (a2 - ar) * t), Math.round(rr + (r2 - rr) * t),
                Math.round(gr + (g2 - gr) * t), Math.round(br + (b2 - br) * t));
    }

    public static float luminance(int c) {
        return (0.2126f * Color.red(c) + 0.7152f * Color.green(c) + 0.0722f * Color.blue(c)) / 255f;
    }

    private static boolean haptics() {
        return LauncherApp.I == null || LauncherApp.I.prefs.haptics();
    }

    public static void tick(View v) {
        if (v != null && haptics()) v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }

    public static void confirm(View v) {
        if (v != null && haptics()) v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
    }

    public static void longPress(View v) {
        Haptics.longPress(v);
    }

    /** In the launcher's own glass toast when it is on screen, a system toast otherwise. */
    public static void toast(final Context c, final String s) {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            if (LauncherApp.I != null) {
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        toast(c, s);
                    }
                });
            }
            return;
        }
        HomeActivity a = HomeActivity.I;
        if (a != null && a.hud != null && a.isResumedNow()) {
            a.toast(s, null, null, null);
            return;
        }
        Toast.makeText(c.getApplicationContext(), s, Toast.LENGTH_SHORT).show();
    }

    public static String relativeTime(long ts) {
        long diff = System.currentTimeMillis() - ts;
        if (diff < 0) diff = 0;
        long m = diff / 60000L;
        if (m < 1) return "now";
        if (m < 60) return m + "m";
        long h = m / 60;
        if (h < 24) return h + "h";
        long d = h / 24;
        if (d < 7) return d + "d";
        if (d < 60) return (d / 7) + "w";
        return (d / 30) + "mo";
    }

    public static String host(String url) {
        if (url == null) return "";
        try {
            String h = new URI(url).getHost();
            if (h == null) return url;
            return h.startsWith("www.") ? h.substring(4) : h;
        } catch (Exception e) {
            return url;
        }
    }

    private static final java.util.regex.Pattern LINK =
            java.util.regex.Pattern.compile("https?://(?:[^\\s<>\"']|'(?=\\w))+", java.util.regex.Pattern.CASE_INSENSITIVE);

    /** The first link in some shared text, without the punctuation of the sentence round it; null if there is none. */
    static String firstLink(String text) {
        if (text == null) return null;
        java.util.regex.Matcher m = LINK.matcher(text);
        if (!m.find()) return null;
        String u = m.group();
        while (u.length() > 0) {
            char end = u.charAt(u.length() - 1);
            // a closing bracket is the link's own when it was opened there: /wiki/Mercury_(planet)
            boolean loose = end == ')' ? count(u, ')') > count(u, '(') : ".,;!?".indexOf(end) >= 0;
            if (!loose) break;
            u = u.substring(0, u.length() - 1);
        }
        return u;
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static boolean hasScheme(String s) {
        return s.regionMatches(true, 0, "http://", 0, 7) || s.regionMatches(true, 0, "https://", 0, 8);
    }

    private static final java.util.regex.Pattern HOME_NET = java.util.regex.Pattern.compile("(?:\\d{1,3}\\.){3}\\d{1,3}");
    private static final java.util.regex.Pattern A_FILE = java.util.regex.Pattern.compile("(?i)md|js|ts|txt|pdf|docx?|xlsx?|pptx?|csv|jpe?g|png|gif|webp|mp3|mp4|mkv|zip|apk|json|xml|html?|css|exe|epub|sh|py");

    public static boolean looksLikeUrl(String s) {
        if (s == null) return false;
        s = s.trim();
        if (s.length() < 4 || s.indexOf(' ') >= 0) return false;
        if (hasScheme(s)) return true;
        // the site's name decides, not what follows it: example.com/v1.2, example.com:8080, medium.com/@name
        int end = 0;
        while (end < s.length() && "/?#".indexOf(s.charAt(end)) < 0) end++;
        String host = s.substring(0, end).replaceAll(":\\d{1,5}$", "");
        if (host.indexOf('@') >= 0 || end == s.length() - 1 && s.charAt(end) == '?') return false;
        int dot = host.lastIndexOf('.');
        if (dot <= 0) return false;
        String tld = host.substring(dot + 1);
        if (HOME_NET.matcher(host).matches()) return true;
        if (tld.length() < 2 || tld.length() > 24) return false;
        for (int i = 0; i < tld.length(); i++) {
            if (!Character.isLetter(tld.charAt(i))) return false;
        }
        // "readme.md" and "node.js" are files, though both endings are countries or nothing at all
        return end < s.length() || !A_FILE.matcher(tld).matches();
    }

    public static String ensureScheme(String url) {
        String u = url.trim();
        if (!hasScheme(u)) return (HOME_NET.matcher(u.split("[:/?#]")[0]).matches() ? "http://" : "https://") + u;
        // some keyboards write "Https"
        int colon = u.indexOf(':');
        return u.substring(0, colon).toLowerCase(java.util.Locale.ROOT) + u.substring(colon);
    }

    /**
     * Gives a view a hardware layer while it is being faded or scaled, and takes it away after.
     * Faded with a layer, a page is drawn once and the layer is blended, instead of the whole page
     * being redrawn into a temporary buffer on every frame. Only changes anything when the state flips.
     */
    static void layerWhile(android.view.View v, boolean on) {
        int want = on ? android.view.View.LAYER_TYPE_HARDWARE : android.view.View.LAYER_TYPE_NONE;
        if (v.getLayerType() != want) v.setLayerType(want, null);
    }
}
