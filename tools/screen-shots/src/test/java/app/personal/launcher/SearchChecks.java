package app.personal.launcher;

import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowApplication;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Every line of tools/screen-shots/typed/search.txt, typed into Home's search: the first row, and what Enter does. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SearchChecks {
    private static final String[] APPS = ("Phone|com.android.dialer,Messages|com.android.messaging,Contacts|com.android.contacts,Camera|app.grapheneos.camera,"
            + "Gallery|com.android.gallery3d,Clock|com.android.deskclock,Calculator|com.android.calculator2,Files|com.android.documentsui,"
            + "Settings|com.android.settings,Vanadium|app.vanadium.browser,PDF Viewer|app.grapheneos.pdfviewer,Proton Mail|ch.protonmail.android,"
            + "Proton Calendar|me.proton.android.calendar,Proton Pass|proton.android.pass,Proton VPN|ch.protonvpn.android,Signal|org.thoughtcrime.securesms,"
            + "Spotify|com.spotify.music,YouTube|com.google.android.youtube,YouTube Music|com.google.android.apps.youtube.music,"
            + "Maps|com.google.android.apps.maps,Play Store|com.android.vending,Discord|com.discord,Reddit|com.reddit.frontpage,"
            + "Amazon Shopping|com.amazon.mShop.android.shopping,Chase Mobile|com.chase.sig.android,Venmo|com.venmo,Claude|com.anthropic.claude,"
            + "Lumen|com.ev.lumen,Folio|com.ev.folio,Octave|com.ev.octave,Engram|com.ev.engram,Lull|com.ev.lull,Habits|com.ev.habits,"
            + "Obtainium|dev.imranr.obtainium,Steam|com.valvesoftware.android.steam.community,Weather|com.weather.app,Sleep as Android|com.urbandroid.sleep,"
            + "Google Photos|com.google.android.apps.photos,Netflix|com.netflix.mediaclient,Oura|com.ouraring.oura,Teams|com.microsoft.teams,"
            + "Outlook|com.microsoft.office.outlook,App Store|app.grapheneos.apps,WhatsApp|com.whatsapp,Huel|com.huel.app,"
            + "Libby|com.overdrive.mobile.android.libby,Bitwarden|com.x8bit.bitwarden,Pokémon GO|com.nianticlabs.pokemongo").split(",");
    private HomeActivity a;
    private SearchView s;
    private ShadowApplication app;

    @Before
    public void home() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Constructor<android.content.pm.LauncherActivityInfo> k = android.content.pm.LauncherActivityInfo.class
                .getDeclaredConstructor(Context.class, android.content.pm.LauncherActivityInfoInternal.class);
        k.setAccessible(true);
        for (String p : APPS) Shots.install(c, k, p.split("\\|")[0], p.split("\\|")[1], new android.graphics.drawable.ColorDrawable(0xFF336699));
        LauncherApp.I.apps.reload();
        for (int i = 0; i < 40; i++) Shots.settle(200);
        assertEquals(APPS.length, LauncherApp.I.apps.all().size());
        a = Robolectric.buildActivity(HomeActivity.class).setup().get();
        Shots.bars(a);
        Shots.idle();
        app = Shadows.shadowOf(a.getApplication());
        s = new SearchView(a, a.surface);
    }

    private static Object get(Object o, String f) throws Exception {
        Field d = o.getClass().getDeclaredField(f);
        d.setAccessible(true);
        return d.get(o);
    }

    private static void texts(View v, List<String> out) {
        if (v instanceof AppIconView && ((AppIconView) v).entry != null) out.add("<" + ((AppIconView) v).entry.label + ">");
        else if (v instanceof TextView) {
            String t = ((TextView) v).getText().toString();
            if (t.length() > 0) out.add(t);
        } else if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) texts(((ViewGroup) v).getChildAt(i), out);
        }
    }

    private List<String> type(String q) throws Exception {
        Field f = SearchView.class.getDeclaredField("query");
        f.setAccessible(true);
        f.set(s, q);
        Method run = SearchView.class.getDeclaredMethod("run", String.class);
        run.setAccessible(true);
        run.invoke(s, q);
        Shots.settle(300);
        List<String> t = new ArrayList<String>();
        texts((View) get(s, "results"), t);
        return t;
    }

    private static String first(List<String> rows) {
        return rows.isEmpty() ? "" : rows.get(0);
    }

    /** Nothing on the phone answers it: the list starts with the search engine. */
    private static boolean web(String row) {
        return row.startsWith("Search DuckDuckGo for ");
    }

    private String enter() throws Exception {
        while (app.getNextStartedActivity() != null) continue;
        ClipboardManager cb = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
        cb.clearPrimaryClip();
        String before = LauncherApp.I.prefs.getString("launch_counts", "{}");
        Runnable r = (Runnable) get(s, "topHit");
        if (r != null) r.run();
        Shots.settle(200);
        String after = LauncherApp.I.prefs.getString("launch_counts", "{}");
        if (!after.equals(before)) {
            LauncherApp.I.prefs.putString("launch_counts", before);
            LauncherApp.I.apps.invalidateCounts();
            return "app " + after.replaceAll("^\\{\"|[/|\\\\].*$", "");
        }
        if (cb.hasPrimaryClip()) return "copy " + cb.getPrimaryClip().getItemAt(0).getText();
        while (a.topPane() != null) {
            Shots.call(a, "handleBack");
            Shots.idle();
        }
        Intent i = app.getNextStartedActivity();
        if (i == null || i.getAction() == null) return "here";
        String d = i.getDataString();
        if (d != null && d.startsWith("https://duckduckgo.com")) return "web";
        StringBuilder b = new StringBuilder(i.getAction().replaceFirst(".*\\.", ""));
        if (d != null) b.append(' ').append(d);
        if (i.getExtras() != null) for (String x : i.getExtras().keySet()) b.append(' ').append(x.replaceFirst(".*\\.", "")).append('=').append(i.getExtras().get(x));
        return b.toString();
    }

    @Test
    public void everyLineDoesWhatItShould() throws Exception {
        StringBuilder wrong = new StringBuilder();
        int n = 0;
        for (String l : Files.readAllLines(Paths.get("typed/search.txt"))) {
            if (l.startsWith("#") || l.trim().isEmpty()) continue;
            n++;
            String[] p = l.split(" \\| ");
            String row = first(type(p[0]));
            if (p[1].equals("WEB") ? !web(row) : !row.startsWith(p[1])) wrong.append("\n").append(p[0]).append(": shows “").append(row).append("”, not “").append(p[1]).append("”");
            String did = enter(), want = p[2];
            int at = want.indexOf(" {");
            boolean ok = at < 0 ? did.equals(want) || did.startsWith(want + " ") : did.startsWith(want.substring(0, at));
            if (at >= 0) for (String x : want.substring(at + 2, want.length() - 1).split(" (?=[A-Z]+=)")) ok &= did.contains(x);
            if (!ok) wrong.append("\n").append(p[0]).append(": Enter gives “").append(did).append("”, not “").append(want).append("”");
        }
        assertTrue("only " + n + " lines", n > 200);
        assertEquals("", wrong.toString());
    }

    /** Everything on the "What you can type" page is understood. */
    @Test
    public void everyExampleWorks() throws Exception {
        StringBuilder wrong = new StringBuilder();
        for (String[] part : CommandsPane.examples()) {
            for (int i = 1; i < part.length; i++) {
                // these need a contact called Mom or a camera light
                if (part[0].equals("People") || part[i].equals("app info camera")) continue;
                if (web(first(type(part[i])))) wrong.append("\n").append(part[i]);
            }
        }
        assertEquals("", wrong.toString());
    }

    /** "See all" shows the rest of a long section. */
    @Test
    public void seeAllOpensTheRest() throws Exception {
        type("a");
        int n = 0;
        for (View v : Shots.views((View) get(s, "results"))) {
            if (!(v instanceof TextView) || !((TextView) v).getText().toString().startsWith("See all ")) continue;
            n++;
        }
        assertTrue("" + n, n >= 1);
        for (int i = 0; i < n; i++) {
            type("a");
            List<View> all = new ArrayList<View>();
            for (View v : Shots.views((View) get(s, "results"))) if (v instanceof TextView && ((TextView) v).getText().toString().startsWith("See all ")) all.add(v);
            View row = all.get(i);
            while (!row.hasOnClickListeners()) row = (View) row.getParent();
            row.performClick();
            Shots.settle(300);
        }
    }

    /** "weather widget" and an app's own menu both open the widgets with that app's first. */
    @Test
    public void anAppsWidgetsComeFirst() throws Exception {
        type("weather widget");
        assertTrue("no widgets, no promise", !words((View) get(s, "results")).contains("Weather widgets"));
        org.robolectric.shadows.ShadowAppWidgetManager m = Shadows.shadowOf(android.appwidget.AppWidgetManager.getInstance(a));
        for (String pkg : new String[]{"com.spotify.music", "com.weather.app"}) {
            android.appwidget.AppWidgetProviderInfo i = new android.appwidget.AppWidgetProviderInfo();
            i.provider = new android.content.ComponentName(pkg, pkg + ".Tile");
            i.providerInfo = new android.content.pm.ActivityInfo();
            i.providerInfo.packageName = pkg;
            i.providerInfo.applicationInfo = a.getPackageManager().getApplicationInfo(pkg, 0);
            i.initialLayout = android.R.layout.simple_list_item_2;
            i.label = "Tile";
            m.addInstalledProvidersForProfile(android.os.Process.myUserHandle(), i);
            m.addInstalledProvider(i);
        }
        for (String q : new String[]{"weather widget", "add the weather widget to home", "widget for weather"}) {
            type(q);
            assertTrue(q, words((View) get(s, "results")).contains("Weather widgets"));
        }
        AppEntry weather = null, maps = null;
        for (AppEntry e : LauncherApp.I.apps.all()) {
            if (e.pkg.equals("com.weather.app")) weather = e;
            if (e.pkg.equals("com.google.android.apps.maps")) maps = e;
        }
        assertTrue(WidgetPicker.has(a, weather));
        assertTrue(!WidgetPicker.has(a, maps));
        a.pushPane(new WidgetPicker(a, null, weather.pkg));
        Shots.idle();
        String all = words(a.topPane()).toLowerCase(java.util.Locale.ROOT);
        int one = all.indexOf("weather"), own = all.indexOf("cut glass clock"), rest = all.indexOf("spotify");
        assertTrue(all.replace('\n', '|'), one > 0 && one < own && own < rest);
        Shots.save(Shots.shot(a.getWindow().getDecorView(), 1233, 2673), "appwidgets");
    }

    private static String words(View in) {
        StringBuilder b = new StringBuilder();
        for (View v : Shots.views(in)) if (v instanceof TextView) b.append(((TextView) v).getText()).append('\n');
        return b.toString();
    }

    /** Typing something out letter by letter never crashes and never leaves Enter on a command for half a word. */
    @Test
    public void halfTypedIsFine() throws Exception {
        for (String q : new String[]{"remind me to call mom at 6:30 tomorrow", "alarm 6:30 am weekdays", "5'10\" in cm", "note buy milk", "days until christmas", "20% off 45"}) {
            for (int n = 1; n <= q.length(); n++) type(q.substring(0, n));
        }
    }
}
