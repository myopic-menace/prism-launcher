package app.personal.launcher;

import android.content.ComponentName;
import android.content.pm.LauncherActivityInfo;
import android.os.UserHandle;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/* loaded from: classes.dex */
public final class AppEntry {
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    public final String badgeKey;
    public int category;
    public final String cls;
    public final ComponentName cn;
    private final String componentKey;
    public final LauncherActivityInfo info;
    private final String initials;
    public final boolean isPrivate;
    public final boolean isWork;
    private final String key;
    public final String label;
    private final String matchKey;
    public final String origLabel;
    public final String pkg;
    public final long serial;
    public final UserHandle user;

    public AppEntry(LauncherActivityInfo launcherActivityInfo, String str, String str2, long j, boolean z, int i) {
        this(launcherActivityInfo, str, str2, j, z, false, i);
    }

    public AppEntry(LauncherActivityInfo launcherActivityInfo, String str, String str2, long j, boolean z, boolean z2, int i) {
        this.isPrivate = z2;
        this.info = launcherActivityInfo;
        this.cn = launcherActivityInfo.getComponentName();
        this.pkg = this.cn.getPackageName();
        this.cls = this.cn.getClassName();
        this.origLabel = str;
        this.label = str2;
        this.matchKey = fold(str2);
        StringBuilder sb = new StringBuilder();
        boolean z3 = true;
        for (int i2 = 0; i2 < this.matchKey.length(); i2++) {
            char charAt = this.matchKey.charAt(i2);
            boolean isLetterOrDigit = Character.isLetterOrDigit(charAt);
            if (isLetterOrDigit && z3) {
                sb.append(charAt);
            }
            z3 = !isLetterOrDigit;
        }
        this.initials = sb.toString();
        this.user = launcherActivityInfo.getUser();
        this.serial = j;
        this.isWork = z;
        this.category = i;
        this.key = this.pkg + "|" + j;
        this.componentKey = this.cn.flattenToShortString() + "|" + j;
        this.badgeKey = Badges.keyFor(this.pkg, j);
    }

    public static String fold(String str) {
        if (str == null) {
            return "";
        }
        return MARKS.matcher(Normalizer.normalize(str, Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT);
    }

    public String componentKey() {
        return this.componentKey;
    }

    public boolean isExact(String str) {
        return this.matchKey.equals(str);
    }

    public String key() {
        return this.key;
    }

    public int match(String str) {
        if (str.length() == 0) {
            return 1;
        }
        if (this.matchKey.startsWith(str)) {
            return 5;
        }
        int indexOf = this.matchKey.indexOf(str);
        while (indexOf > 0) {
            if (!Character.isLetterOrDigit(this.matchKey.charAt(indexOf - 1))) {
                return 4;
            }
            indexOf = this.matchKey.indexOf(str, indexOf + 1);
        }
        if (str.length() >= 2 && this.initials.startsWith(str)) {
            return 3;
        }
        if (this.matchKey.contains(str)) {
            return 2;
        }
        return (str.length() < 3 || !this.pkg.contains(str)) ? 0 : 1;
    }
}
