package app.personal.launcher;

import java.net.URLEncoder;

/** Web search engines the launcher can use. */
public final class SearchEngines {
    private SearchEngines() {}

    public static final class Engine {
        public final String id, name, url, suggest;

        Engine(String id, String name, String url, String suggest) {
            this.id = id;
            this.name = name;
            this.url = url;
            this.suggest = suggest;
        }
    }

    public static final Engine[] ALL = {
        new Engine("ddg", "DuckDuckGo", "https://duckduckgo.com/?q=%s", "https://duckduckgo.com/ac/?q=%s&type=list"),
        new Engine("brave", "Brave Search", "https://search.brave.com/search?q=%s", "https://search.brave.com/api/suggest?q=%s"),
        new Engine("google", "Google", "https://www.google.com/search?q=%s",
                "https://suggestqueries.google.com/complete/search?client=firefox&q=%s"),
        new Engine("startpage", "Startpage", "https://www.startpage.com/sp/search?query=%s", null),
        new Engine("bing", "Bing", "https://www.bing.com/search?q=%s", "https://api.bing.com/osjson.aspx?query=%s"),
        new Engine("ecosia", "Ecosia", "https://www.ecosia.org/search?q=%s", null),
        new Engine("qwant", "Qwant", "https://www.qwant.com/?q=%s", null),
        new Engine("mojeek", "Mojeek", "https://www.mojeek.com/search?q=%s", null),
        new Engine("kagi", "Kagi", "https://kagi.com/search?q=%s", null),
        new Engine("wikipedia", "Wikipedia", "https://en.wikipedia.org/w/index.php?search=%s",
                "https://en.wikipedia.org/w/api.php?action=opensearch&search=%s&limit=6&format=json"),
        new Engine("custom", "Custom", "", null)
    };

    public static Engine byId(String id) {
        for (Engine e : ALL) if (e.id.equals(id)) return e;
        return ALL[0];
    }

    public static Engine current() {
        return byId(LauncherApp.I.prefs.engine());
    }

    public static String displayName(Engine e) {
        if (e.id.equals("custom")) return Util.host(LauncherApp.I.prefs.customEngine().replace("%s", "x"));
        return e.name;
    }

    private static String enc(String q) {
        try {
            return URLEncoder.encode(q, "UTF-8");
        } catch (Exception e) {
            return q;
        }
    }

    public static String searchUrl(String q) {
        Engine e = current();
        String t = e.id.equals("custom") ? LauncherApp.I.prefs.customEngine() : e.url;
        if (t.indexOf("%s") < 0) t = t + (t.indexOf('?') >= 0 ? "&q=" : "?q=") + "%s";
        return t.replace("%s", enc(q));
    }

    public static String suggestUrl(String q) {
        Engine e = current();
        if (e.suggest == null) return null;
        return e.suggest.replace("%s", enc(q));
    }
}
