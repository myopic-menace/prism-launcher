package app.personal.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Finds apps by what was typed, for Home's search and the drawer's alike: the best match first, the most used first among equals. */
final class AppSearch {
    private AppSearch() {}

    static final class Found {
        final List<AppEntry> apps = new ArrayList<AppEntry>();
        /** Only a likely slip away ("camel" for Camera): shown, but Enter shouldn't open it. */
        boolean unsure;
    }

    private static final Comparator<AppEntry> USED = new Comparator<AppEntry>() {
        @Override
        public int compare(AppEntry a, AppEntry b) {
            return LauncherApp.I.apps.launchCount(b) - LauncherApp.I.apps.launchCount(a);
        }
    };

    /** What was typed, without "open" in front or "app" behind. */
    static String name(String typed) {
        String q = AppEntry.fold(typed.trim()).replaceFirst("^(?:open|launch|start|go to|run) (?:up )?(?:the |my )?(?=.)", "");
        return q.replaceFirst("(?<=..) app$", "");
    }

    static Found find(List<AppEntry> all, String typed) {
        Found f = new Found();
        String q = name(typed);
        if (q.length() == 0) return f;
        List<List<AppEntry>> tiers = new ArrayList<List<AppEntry>>();
        for (int i = 0; i <= 5; i++) tiers.add(new ArrayList<AppEntry>());
        for (AppEntry e : all) {
            int m = e.match(q);
            if (m > 0) tiers.get(m).add(e);
        }
        // the whole name first, whatever is used more
        List<AppEntry> exact = new ArrayList<AppEntry>();
        for (AppEntry e : tiers.get(5)) if (e.isExact(q)) exact.add(e);
        add(f, exact);
        for (int i = 5; i >= 2; i--) add(f, tiers.get(i));
        // "email", "texts", "browser": what such an app is called on this phone. Above a match somewhere in a package name
        add(f, byKind(all, q));
        add(f, tiers.get(1));
        if (!f.apps.isEmpty()) return f;
        List<AppEntry> loose = new ArrayList<AppEntry>();
        for (AppEntry e : all) if (e.loose(q)) loose.add(e);
        add(f, loose);
        if (!f.apps.isEmpty() || q.length() < 4) return f;
        // one slip of the finger
        List<AppEntry> near = new ArrayList<AppEntry>(), start = new ArrayList<AppEntry>();
        for (AppEntry e : all) {
            int s = e.slip(q);
            if (s == 1) near.add(e);
            else if (s == 2) start.add(e);
        }
        f.unsure = near.isEmpty();
        add(f, near);
        add(f, start);
        return f;
    }

    private static void add(Found f, List<AppEntry> tier) {
        Collections.sort(tier, USED); // keeps the alphabet among equals
        for (AppEntry e : tier) if (!f.apps.contains(e)) f.apps.add(e);
    }

    // ------------------------------------------------------------------ everyday names

    /** What people type, then how to find it: Android's own word for that kind of app, a link it opens, or its name. */
    private static final String[][] KINDS = {
        {"email|e-mail|mail|inbox|gmail", Intent.CATEGORY_APP_EMAIL, "mail"},
        {"browser|internet|internet browser|web browser|web|chrome", "http://example.com", "browser"},
        {"texts|text|texting|sms|text messages|messages|messaging", Intent.CATEGORY_APP_MESSAGING, "messages|signal"},
        {"photos|photo|pics|pictures|gallery|images|camera roll", Intent.CATEGORY_APP_GALLERY, "photos|gallery"},
        {"music|songs|tunes", Intent.CATEGORY_APP_MUSIC, "music|spotify|octave"},
        {"calendar|schedule|agenda|cal", Intent.CATEGORY_APP_CALENDAR, "calendar"},
        {"contacts|people|address book", Intent.CATEGORY_APP_CONTACTS, "contacts"},
        {"maps|map|gps|navigation", Intent.CATEGORY_APP_MAPS, "maps"},
        {"calculator|calc", Intent.CATEGORY_APP_CALCULATOR, "calculator"},
        {"store|app store|play|playstore|market", Intent.CATEGORY_APP_MARKET, "play store|app store|obtainium"},
        {"dialer|dialler|calls|phone calls", "tel:", "phone"},
        {"files|file manager|downloads|documents", Intent.CATEGORY_APP_FILES, "files"},
        {"weather|forecast", Intent.CATEGORY_APP_WEATHER, "weather"},
        {"notes|note|notepad|memo|memos", "", "notes|keep|obsidian|notion|standard notes|notesnook|joplin"},
        {"bank|banking|my bank", "", "bank|chase|wells fargo|capital one|usaa|credit union|navy federal|citi|ally|schwab|amex"},
        {"alarm|alarms|stopwatch|timer", "", "clock"},
        {"yt", "", "youtube"}, {"ytm|yt music", "", "youtube music"}, {"ig|insta", "", "instagram"}, {"fb", "", "facebook"},
        {"wa", "", "whatsapp"}, {"tv", "", "netflix|hulu|max|disney|prime video|youtube tv|google tv"}, {"ebooks|books|reader|kindle", "", "folio|kindle|libby|books"},
        {"password|passwords|password manager", "", "pass|bitwarden|1password|keepass"}, {"ai|chatbot", "", "claude|chatgpt|gemini"},
        {"workout|fitness|health", "", "lumen|fitbit|health"}, {"podcasts|podcast", "", "pocket casts|podcasts|antennapod"},
    };

    private static List<AppEntry> byKind(List<AppEntry> all, String q) {
        List<AppEntry> out = new ArrayList<AppEntry>();
        String[] kind = null;
        for (String[] k : KINDS) for (String w : k[0].split("\\|")) if (w.equals(q)) kind = k;
        if (kind == null) return out;
        Set<String> pkgs = kind[1].length() == 0 ? new HashSet<String>() : packages(kind[1]);
        for (AppEntry e : all) if (pkgs.contains(e.pkg)) out.add(e);
        if (!out.isEmpty()) return out;
        for (String name : kind[2].split("\\|")) for (AppEntry e : all) if (name.length() > 0 && e.match(name) >= 4) out.add(e);
        return out;
    }

    private static Set<String> packages(String what) {
        Set<String> out = new HashSet<String>();
        try {
            PackageManager pm = LauncherApp.I.getPackageManager();
            Intent i = what.contains(":") ? new Intent(what.startsWith("tel") ? Intent.ACTION_DIAL : Intent.ACTION_VIEW, Uri.parse(what))
                    : new Intent(Intent.ACTION_MAIN).addCategory(what);
            if (what.startsWith("http")) i.addCategory(Intent.CATEGORY_BROWSABLE);
            for (ResolveInfo r : pm.queryIntentActivities(i, 0)) if (r.activityInfo != null) out.add(r.activityInfo.packageName);
        } catch (Exception ignored) {
        }
        return out;
    }
}
