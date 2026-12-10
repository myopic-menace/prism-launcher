package app.personal.launcher;

import android.content.Context;
import android.graphics.Color;
import android.os.Looper;
import android.view.View;
import android.widget.Toast;
import java.net.URI;
import java.util.Locale;

/* loaded from: classes.dex */
public final class Util {
    private Util() {
    }

    public static int alpha(int i, float f) {
        return (clampi(Math.round(Color.alpha(i) * f), 0, 255) << 24) | (16777215 & i);
    }

    public static float clamp(float f, float f2, float f3) {
        return f < f2 ? f2 : f > f3 ? f3 : f;
    }

    public static int clampi(int i, int i2, int i3) {
        return i < i2 ? i2 : i > i3 ? i3 : i;
    }

    public static void confirm(View view) {
        if (view == null || !haptics()) {
            return;
        }
        view.performHapticFeedback(16);
    }

    public static int dp(Context context, float f) {
        return Math.round(context.getResources().getDisplayMetrics().density * f);
    }

    public static float dpf(Context context, float f) {
        return context.getResources().getDisplayMetrics().density * f;
    }

    public static String ensureScheme(String str) {
        String trim = str.trim();
        return (trim.startsWith("http://") || trim.startsWith("https://")) ? trim : "https://" + trim;
    }

    private static boolean haptics() {
        return LauncherApp.I == null || LauncherApp.I.prefs.haptics();
    }

    public static String host(String str) {
        if (str == null) {
            return "";
        }
        try {
            String host = new URI(str).getHost();
            if (host == null) {
                return str;
            }
            if (host.startsWith("www.")) {
                host = host.substring(4);
            }
            return host;
        } catch (Exception e) {
            return str;
        }
    }

    public static boolean isNight(Context context) {
        return (context.getResources().getConfiguration().uiMode & 48) == 32;
    }

    public static float lerp(float f, float f2, float f3) {
        return ((f2 - f) * f3) + f;
    }

    public static void longPress(View view) {
        Haptics.longPress(view);
    }

    public static boolean looksLikeUrl(String str) {
        if (str == null) {
            return false;
        }
        String trim = str.trim();
        if (trim.length() < 4 || trim.indexOf(32) >= 0) {
            return false;
        }
        if (trim.startsWith("http://") || trim.startsWith("https://")) {
            return true;
        }
        int lastIndexOf = trim.lastIndexOf(46);
        if (lastIndexOf <= 0 || lastIndexOf >= trim.length() - 2) {
            return false;
        }
        String substring = trim.substring(lastIndexOf + 1);
        int indexOf = substring.indexOf(47);
        if (indexOf >= 0) {
            substring = substring.substring(0, indexOf);
        }
        if (substring.length() < 2 || substring.length() > 24) {
            return false;
        }
        for (int i = 0; i < substring.length(); i++) {
            if (!Character.isLetter(substring.charAt(i))) {
                return false;
            }
        }
        return trim.indexOf(64) < 0;
    }

    public static String lower(String str) {
        return str == null ? "" : str.toLowerCase(Locale.ROOT);
    }

    public static float luminance(int i) {
        return (((0.2126f * Color.red(i)) + (0.7152f * Color.green(i))) + (0.0722f * Color.blue(i))) / 255.0f;
    }

    public static int mix(int i, int i2, float f) {
        float clamp = clamp(f, 0.0f, 1.0f);
        int alpha = Color.alpha(i);
        int red = Color.red(i);
        int green = Color.green(i);
        int blue = Color.blue(i);
        int alpha2 = Color.alpha(i2);
        int red2 = Color.red(i2);
        int green2 = Color.green(i2);
        int blue2 = Color.blue(i2);
        return Color.argb(Math.round(((alpha2 - alpha) * clamp) + alpha), Math.round(((red2 - red) * clamp) + red), Math.round(((green2 - green) * clamp) + green), Math.round((clamp * (blue2 - blue)) + blue));
    }

    public static String relativeTime(long j) {
        long currentTimeMillis = System.currentTimeMillis() - j;
        long j2 = (currentTimeMillis >= 0 ? currentTimeMillis : 0L) / 60000;
        if (j2 < 1) {
            return "now";
        }
        if (j2 < 60) {
            return j2 + "m";
        }
        long j3 = j2 / 60;
        if (j3 < 24) {
            return j3 + "h";
        }
        long j4 = j3 / 24;
        return j4 < 7 ? j4 + "d" : j4 < 60 ? (j4 / 7) + "w" : (j4 / 30) + "mo";
    }

    public static void tick(View view) {
        if (view == null || !haptics()) {
            return;
        }
        view.performHapticFeedback(4);
    }

    public static void toast(final Context context, final String str) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            if (LauncherApp.I != null) {
                LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.Util.1
                    @Override // java.lang.Runnable
                    public void run() {
                        Util.toast(context, str);
                    }
                });
                return;
            }
            return;
        }
        HomeActivity homeActivity = HomeActivity.I;
        if (homeActivity == null || homeActivity.hud == null || !homeActivity.isResumedNow()) {
            Toast.makeText(context.getApplicationContext(), str, 0).show();
        } else {
            homeActivity.toast(str, null, null, null);
        }
    }

    public static int withAlpha(int i, int i2) {
        return (16777215 & i) | (clampi(i2, 0, 255) << 24);
    }
}
