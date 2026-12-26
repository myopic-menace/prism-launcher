package app.personal.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.MediaStore;
import android.provider.Settings;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Which app gets which of the Two-tone drawings (see {@link TwoTone}). Android's own answer comes
 * first: the default phone, messages and browser apps, then the apps that open the camera, clock,
 * settings and so on; then packages Prism knows. Each drawing goes to one app only, so no two icons
 * look the same. A drawing picked by hand in Customize always wins and is not given to another app.
 */
final class IconDrawings {
    private IconDrawings() {}

    /** Component ("pkg/cls") to drawing. Replaced whole, never changed, so any thread can read it. */
    private static volatile Map<String, Integer> auto = Collections.emptyMap();

    /** Packages for each drawing, in order of preference. */
    private static final Object[][] KNOWN = {
        {TwoTone.PHONE, "com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer"},
        {TwoTone.MESSAGES, "com.google.android.apps.messaging", "com.android.messaging", "org.fossify.messages", "com.simplemobiletools.smsmessenger"},
        {TwoTone.BROWSER, "app.vanadium.browser", "com.android.chrome", "org.mozilla.firefox", "com.brave.browser", "org.mozilla.fennec_fdroid"},
        {TwoTone.CAMERA, "app.grapheneos.camera", "com.google.android.GoogleCamera", "com.android.camera2"},
        {TwoTone.LUMEN, "com.ev.lumen"},
        {TwoTone.FOLIO, "com.ev.folio"},
        {TwoTone.ENGRAM, "com.ev.engram"},
        {TwoTone.NOTES, "com.google.android.keep", "org.fossify.notes", "com.simplemobiletools.notes.pro", "net.gsantner.markor",
            "com.automattic.simplenote", "it.niedermann.owncloud.notes", "com.philkes.notallyx", "com.omgodse.notally", "net.cozic.joplin"},
        {TwoTone.CALENDAR, "com.google.android.calendar", "org.fossify.calendar", "com.simplemobiletools.calendar.pro", "com.android.calendar",
            "ws.xsoh.etar", "at.bitfire.davdroid.calendar", "me.proton.android.calendar"},
        {TwoTone.MAIL, "com.google.android.gm", "ch.protonmail.android", "net.thunderbird.android", "com.fsck.k9", "eu.faircode.email",
            "com.microsoft.office.outlook", "com.tutao.tutanota", "com.android.email"},
        {TwoTone.PHOTOS, "com.google.android.apps.photos", "org.fossify.gallery", "com.simplemobiletools.gallery.pro", "com.android.gallery3d",
            "deckers.thibault.aves.libre", "deckers.thibault.aves", "app.alextran.immich", "io.ente.photos"},
        {TwoTone.MAPS, "com.google.android.apps.maps", "app.organicmaps", "app.comaps", "net.osmand.plus", "net.osmand", "com.generalmagic.magicearth"},
        {TwoTone.MUSIC, "com.spotify.music", "com.google.android.apps.youtube.music", "com.apple.android.music", "com.aspiro.tidal",
            "org.oxycblt.auxio", "code.name.monkey.retromusic", "org.fossify.musicplayer", "com.android.music"},
        {TwoTone.CLOCK, "com.google.android.deskclock", "com.android.deskclock", "org.fossify.clock", "com.best.deskclock"},
        {TwoTone.FILES, "com.google.android.apps.nbu.files", "com.android.documentsui", "com.google.android.documentsui",
            "me.zhanghai.android.files", "org.fossify.filemanager", "com.simplemobiletools.filemanager.pro"},
        {TwoTone.SETTINGS, "com.android.settings"},
        {TwoTone.WEATHER, "com.google.android.apps.weather", "org.breezyweather", "com.google.android.apps.pixel.weather", "com.accuweather.android",
            "com.weather.Weather", "wangdaye.com.geometricweather", "app.weathermaster"},
        {TwoTone.WALLET, "com.google.android.apps.walletnfcrel", "me.hackerchick.catima", "com.samsung.android.spay"},
        {TwoTone.READER, "app.grapheneos.pdfviewer", "org.koreader.launcher", "com.amazon.kindle", "org.readera", "com.google.android.apps.books"},
        {TwoTone.GAMES, "com.google.android.play.games", "com.valvesoftware.android.steam.community", "com.retroarch"},
        {TwoTone.HEALTH, "com.google.android.apps.fitness", "com.google.android.apps.healthdata", "com.google.android.healthconnect.controller",
            "com.fitbit.FitbitMobile", "com.sec.android.app.shealth"},
        {TwoTone.CALCULATOR, "com.google.android.calculator", "com.android.calculator2", "org.fossify.math", "com.darkempire78.opencalculator"},
        {TwoTone.HOME, "com.google.android.apps.chromecast.app", "io.homeassistant.companion.android",
            "io.homeassistant.companion.android.minimal", "com.samsung.android.oneconnect"},
        {TwoTone.PODCASTS, "de.danoeh.antennapod", "au.com.shiftyjelly.pocketcasts", "com.google.android.apps.podcasts", "com.bambuna.podcastaddict"},
    };

    /** The drawing {@code e} wears, or -1 for its own glyph. */
    static int of(AppEntry e) {
        int hand = Customize.drawing(e);
        if (hand != Customize.DRAWING_AUTO) return hand;
        if (e.shortcut != null) return -1; // a website doesn't wear the browser's drawing
        Integer i = auto.get(e.cn.flattenToShortString());
        return i == null ? -1 : i;
    }

    /**
     * Works out who gets what for this list of apps (off the main thread; it asks Android a few
     * questions). True if anything changed.
     */
    static boolean assign(Context c, List<AppEntry> apps) {
        Map<String, Integer> next = new HashMap<String, Integer>();
        boolean[] taken = new boolean[TwoTone.NAMES.length];
        for (AppEntry e : apps) {
            if (e.isWork || e.isPrivate) continue;
            int hand = Customize.drawing(e);
            if (hand >= 0) taken[hand] = true;
        }
        try {
            PackageManager pm = c.getPackageManager();
            // The owner’s own apps, before anything else can claim them
            for (int id : new int[]{TwoTone.LUMEN, TwoTone.FOLIO, TwoTone.ENGRAM}) give(next, taken, apps, id, known(id));
            // the defaults
            String[] phone = new String[1], sms = new String[1], web = new String[1];
            try {
                android.telecom.TelecomManager tm = c.getSystemService(android.telecom.TelecomManager.class);
                if (tm != null) phone[0] = tm.getDefaultDialerPackage();
            } catch (Throwable ignored) {
            }
            try {
                sms[0] = android.provider.Telephony.Sms.getDefaultSmsPackage(c);
            } catch (Throwable ignored) {
            }
            web[0] = resolve(pm, new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE));
            give(next, taken, apps, TwoTone.PHONE, phone);
            give(next, taken, apps, TwoTone.MESSAGES, sms);
            give(next, taken, apps, TwoTone.BROWSER, web);
            // the apps that open things
            opens(pm, next, taken, apps, TwoTone.CAMERA, new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));
            opens(pm, next, taken, apps, TwoTone.CLOCK, new Intent(AlarmClock.ACTION_SHOW_ALARMS));
            opens(pm, next, taken, apps, TwoTone.SETTINGS, new Intent(Settings.ACTION_SETTINGS));
            for (Object[] o : CATEGORIES) opens(pm, next, taken, apps, (Integer) o[0], main((String) o[1]));
            // packages Prism knows
            for (Object[] k : KNOWN) give(next, taken, apps, (Integer) k[0], known((Integer) k[0]));
            // several apps could open it and none is the default: the first of them
            for (Object[] o : CATEGORIES) {
                int id = (Integer) o[0];
                if (taken[id]) continue;
                List<ResolveInfo> all = pm.queryIntentActivities(main((String) o[1]), 0);
                String[] pk = new String[all.size()];
                for (int i = 0; i < pk.length; i++) pk[i] = all.get(i).activityInfo == null ? null : all.get(i).activityInfo.packageName;
                give(next, taken, apps, id, pk);
            }
        } catch (Throwable t) {
            ErrorLog.record("Icon drawings", t); // the rest keep their own glyphs
        }
        boolean changed = !next.equals(auto);
        auto = next;
        return changed;
    }

    private static final Object[][] CATEGORIES = {
        {TwoTone.CALENDAR, Intent.CATEGORY_APP_CALENDAR}, {TwoTone.MAIL, Intent.CATEGORY_APP_EMAIL},
        {TwoTone.PHOTOS, Intent.CATEGORY_APP_GALLERY}, {TwoTone.MAPS, Intent.CATEGORY_APP_MAPS},
        {TwoTone.MUSIC, Intent.CATEGORY_APP_MUSIC}, {TwoTone.FILES, Intent.CATEGORY_APP_FILES},
        {TwoTone.CALCULATOR, Intent.CATEGORY_APP_CALCULATOR}, {TwoTone.WEATHER, Intent.CATEGORY_APP_WEATHER},
    };

    private static Intent main(String category) {
        return new Intent(Intent.ACTION_MAIN).addCategory(category);
    }

    private static String[] known(int id) {
        for (Object[] k : KNOWN) {
            if ((Integer) k[0] != id) continue;
            String[] out = new String[k.length - 1];
            for (int i = 0; i < out.length; i++) out[i] = (String) k[i + 1];
            return out;
        }
        return new String[0];
    }

    private static void opens(PackageManager pm, Map<String, Integer> next, boolean[] taken, List<AppEntry> apps, int id, Intent i) {
        if (!taken[id]) give(next, taken, apps, id, new String[]{resolve(pm, i)});
    }

    /** The package that opens this, or null when Android would ask. */
    private static String resolve(PackageManager pm, Intent i) {
        try {
            ResolveInfo r = pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
            if (r == null || r.activityInfo == null || "android".equals(r.activityInfo.packageName)) return null;
            return r.activityInfo.packageName;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Gives a drawing to the first of these packages that has an app without one. */
    private static void give(Map<String, Integer> next, boolean[] taken, List<AppEntry> apps, int id, String[] pkgs) {
        if (taken[id]) return;
        for (String p : pkgs) {
            if (p == null) continue;
            for (AppEntry e : apps) {
                if (e.isWork || e.isPrivate || !e.pkg.equals(p)) continue;
                String k = e.cn.flattenToShortString();
                if (next.containsKey(k) || Customize.drawing(e) != Customize.DRAWING_AUTO) continue;
                next.put(k, id);
                taken[id] = true;
                return;
            }
        }
    }
}
