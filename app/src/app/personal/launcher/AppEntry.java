package app.personal.launcher;

import android.content.ComponentName;
import android.content.pm.LauncherActivityInfo;
import android.os.UserHandle;

public final class AppEntry {
    public final ComponentName cn;
    public final String pkg, cls, label, origLabel;
    /** Keys built once: hiding/grouping (package + profile), per-activity, and for badges. */
    private final String key, componentKey;
    public final String badgeKey;
    /** Lower-case label without accents, and the first letter of each word: for search. */
    private final String matchKey, initials;
    public final UserHandle user;
    public final long serial;
    public final boolean isWork;
    /** In the private space: shown only in the drawer's Private section, never saved anywhere. */
    public final boolean isPrivate;
    public final LauncherActivityInfo info;
    public int category;
    /**
     * Changes whenever the app is installed again or updated (Android gives every install its own
     * folder), so icons rendered from an older copy of the app are never reused for this one.
     */
    public final String stamp;
    /** Set when this stands for a shortcut into the app rather than the app itself: its id there (see {@link Pins}). */
    final String sid;
    /** What the app says about that shortcut, or null when it no longer offers it. */
    final android.content.pm.ShortcutInfo shortcut;

    public AppEntry(LauncherActivityInfo info, String origLabel, String label, long serial, boolean isWork, int category) {
        this(info, origLabel, label, serial, isWork, false, category);
    }

    public AppEntry(LauncherActivityInfo info, String origLabel, String label, long serial, boolean isWork, boolean isPrivate, int category) {
        this.isPrivate = isPrivate;
        this.info = info;
        this.cn = info.getComponentName();
        this.pkg = cn.getPackageName();
        this.cls = cn.getClassName();
        this.origLabel = origLabel;
        this.label = label;
        this.matchKey = fold(label);
        StringBuilder in = new StringBuilder();
        boolean start = true;
        for (int i = 0; i < matchKey.length(); i++) {
            char ch = matchKey.charAt(i);
            boolean word = Character.isLetterOrDigit(ch);
            if (word && start) in.append(ch);
            start = !word;
        }
        this.initials = in.toString();
        this.user = info.getUser();
        this.serial = serial;
        this.isWork = isWork;
        this.category = category;
        this.key = pkg + "|" + serial;
        this.componentKey = cn.flattenToShortString() + "|" + serial;
        this.badgeKey = Badges.keyFor(pkg, serial);
        String st;
        try {
            android.content.pm.ApplicationInfo ai = info.getApplicationInfo();
            st = Integer.toHexString((ai.sourceDir + "|" + ai.publicSourceDir).hashCode());
        } catch (Exception ex) {
            st = "0";
        }
        this.stamp = st;
        this.sid = null;
        this.shortcut = null;
    }

    /** A shortcut into {@code host}, put on Home as an icon of its own. */
    AppEntry(AppEntry host, String sid, android.content.pm.ShortcutInfo si, String origLabel) {
        this.isPrivate = host.isPrivate;
        this.info = host.info;
        this.cn = host.cn;
        this.pkg = host.pkg;
        this.cls = host.cls;
        this.user = host.user;
        this.serial = host.serial;
        this.isWork = host.isWork;
        this.category = host.category;
        this.sid = sid;
        this.shortcut = si;
        // the same shape as an app's own keys, which other code takes apart
        this.componentKey = host.cn.flattenToShortString() + "@" + Integer.toHexString(sid.hashCode()) + "|" + serial;
        this.key = pkg + "|" + serial;
        this.badgeKey = null; // the app's own icon carries its badge
        String own = Customize.labelFor(componentKey);
        this.origLabel = origLabel;
        this.label = own != null ? own : origLabel;
        this.matchKey = fold(label);
        this.initials = "";
        this.stamp = host.stamp + "." + (si == null ? "gone" : Long.toHexString(si.getLastChangedTimestamp()));
    }

    private static final java.util.regex.Pattern MARKS = java.util.regex.Pattern.compile("\\p{M}+");

    /** Lower case with accents removed, so "cafe" finds "Café". */
    public static String fold(String s) {
        if (s == null) return "";
        String n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD);
        return MARKS.matcher(n).replaceAll("").toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * How well a search matches this app: 0 not at all; higher is better. Name start beats a
     * later word, which beats initials ("gm" for Google Maps), which beats anywhere in the name.
     * @param q the query, already passed through {@link #fold(String)}
     */
    public int match(String q) {
        if (q.length() == 0) return 1;
        if (matchKey.startsWith(q)) return 5;
        int i = matchKey.indexOf(q);
        while (i > 0) {
            if (!Character.isLetterOrDigit(matchKey.charAt(i - 1))) return 4;
            i = matchKey.indexOf(q, i + 1);
        }
        if (q.length() >= 2 && initials.startsWith(q)) return 3;
        if (matchKey.contains(q)) return 2;
        if (q.length() >= 3 && pkg.contains(q)) return 1;
        return 0;
    }

    /** Words that say little about which app is meant. */
    private static final java.util.Set<String> FILLER = new java.util.HashSet<String>(java.util.Arrays.asList("the", "my", "app", "a", "bank", "mobile", "for", "android"));

    /** Without its spaces, or with its words in any order: "you tube", "whats app", "mail proton", "google maps". */
    boolean loose(String q) {
        String tight = q.replaceAll("[^\\p{L}\\p{Nd}]+", ""), mine = matchKey.replaceAll("[^\\p{L}\\p{Nd}]+", "");
        if (tight.length() >= 3 && mine.startsWith(tight)) return true;
        String[] words = q.split("[^\\p{L}\\p{Nd}]+"), has = matchKey.split("[^\\p{L}\\p{Nd}]+");
        if (words.length < 2) return false;
        boolean named = false;
        for (String w : words) {
            if (w.length() == 0) continue;
            boolean hit = false;
            for (String h : has) hit |= h.startsWith(w);
            named |= hit;
            if (!hit && !FILLER.contains(w) && !(w.length() >= 4 && (pkg.contains("." + w + ".") || pkg.startsWith(w + ".")))) return false;
        }
        return named;
    }

    /** 1 when what was typed is this app's name with one letter wrong, missing, extra or swapped (two in a long one), 2 when it's the start of it, else 0. */
    int slip(String q) {
        int best = 0;
        String tight = q.replace(" ", "");
        for (String n : (matchKey.replace(" ", "") + " " + matchKey).split(" ")) {
            if (n.length() < 4 || n.charAt(0) != tight.charAt(0) && (n.length() < 2 || n.charAt(1) != tight.charAt(0) && n.charAt(0) != tight.charAt(Math.min(1, tight.length() - 1)))) continue;
            int allowed = tight.length() >= 8 ? 2 : 1;
            if (Math.abs(n.length() - tight.length()) <= allowed && apart(n, tight) <= allowed) return 1;
            for (int len = tight.length() - 1; len <= tight.length() + 1; len++) {
                if (len < n.length() && len >= 4 && apart(n.substring(0, len), tight) <= 1) best = 2;
            }
        }
        return best;
    }

    /** How many slips (a letter wrong, missing, extra, or two swapped) lie between two words. */
    static int apart(String a, String b) {
        int[][] d = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) d[i][0] = i;
        for (int j = 0; j <= b.length(); j++) d[0][j] = j;
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int same = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j], d[i][j - 1]) + 1, d[i - 1][j - 1] + same);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
            }
        }
        return d[a.length()][b.length()];
    }

    /** Hide / grouping key: package and profile. */
    public String key() {
        return key;
    }

    public String componentKey() {
        return componentKey;
    }

    /** True when the search is exactly this app's name (ignoring case and accents). */
    public boolean isExact(String folded) {
        return matchKey.equals(folded);
    }
}
