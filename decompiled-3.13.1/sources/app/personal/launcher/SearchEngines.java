package app.personal.launcher;

import java.net.URLEncoder;

/* loaded from: classes.dex */
public final class SearchEngines {
    public static final Engine[] ALL = {new Engine("ddg", "DuckDuckGo", "https://duckduckgo.com/?q=%s", "https://duckduckgo.com/ac/?q=%s&type=list"), new Engine("brave", "Brave Search", "https://search.brave.com/search?q=%s", "https://search.brave.com/api/suggest?q=%s"), new Engine("google", "Google", "https://www.google.com/search?q=%s", "https://suggestqueries.google.com/complete/search?client=firefox&q=%s"), new Engine("startpage", "Startpage", "https://www.startpage.com/sp/search?query=%s", null), new Engine("bing", "Bing", "https://www.bing.com/search?q=%s", "https://api.bing.com/osjson.aspx?query=%s"), new Engine("ecosia", "Ecosia", "https://www.ecosia.org/search?q=%s", null), new Engine("qwant", "Qwant", "https://www.qwant.com/?q=%s", null), new Engine("mojeek", "Mojeek", "https://www.mojeek.com/search?q=%s", null), new Engine("kagi", "Kagi", "https://kagi.com/search?q=%s", null), new Engine("wikipedia", "Wikipedia", "https://en.wikipedia.org/w/index.php?search=%s", "https://en.wikipedia.org/w/api.php?action=opensearch&search=%s&limit=6&format=json"), new Engine("custom", "Custom", "", null)};

    public static final class Engine {
        public final String id;
        public final String name;
        public final String suggest;
        public final String url;

        Engine(String str, String str2, String str3, String str4) {
            this.id = str;
            this.name = str2;
            this.url = str3;
            this.suggest = str4;
        }
    }

    private SearchEngines() {
    }

    public static Engine byId(String str) {
        for (Engine engine : ALL) {
            if (engine.id.equals(str)) {
                return engine;
            }
        }
        return ALL[0];
    }

    public static Engine current() {
        return byId(LauncherApp.I.prefs.engine());
    }

    public static String displayName(Engine engine) {
        return engine.id.equals("custom") ? Util.host(LauncherApp.I.prefs.customEngine().replace("%s", "x")) : engine.name;
    }

    private static String enc(String str) {
        try {
            return URLEncoder.encode(str, "UTF-8");
        } catch (Exception e) {
            return str;
        }
    }

    public static String searchUrl(String str) {
        Engine current = current();
        String customEngine = current.id.equals("custom") ? LauncherApp.I.prefs.customEngine() : current.url;
        if (customEngine.indexOf("%s") < 0) {
            customEngine = customEngine + (customEngine.indexOf(63) >= 0 ? "&q=" : "?q=") + "%s";
        }
        return customEngine.replace("%s", enc(str));
    }

    public static String suggestUrl(String str) {
        Engine current = current();
        if (current.suggest == null) {
            return null;
        }
        return current.suggest.replace("%s", enc(str));
    }
}
