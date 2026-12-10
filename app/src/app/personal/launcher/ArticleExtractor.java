package app.personal.launcher;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lightweight "reader mode": pulls the main article out of a web page. */
public final class ArticleExtractor {
    private ArticleExtractor() {}

    public static final class Extracted {
        public String title, html, image, byline, base;
        public boolean loose; // true when no clear article container was found
    }

    private static final Pattern JUNK = Pattern.compile("<(nav|aside|footer|form|button|dialog|menu|select)\\b.*?</\\1>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private static final Pattern CONTENT = Pattern.compile("content\\s*=\\s*[\"']([^\"']*)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern TITLE = Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private static String meta(String html, String prop) {
        Matcher m = Pattern.compile("<meta\\b[^>]*(?:property|name)\\s*=\\s*[\"']" + Pattern.quote(prop)
                + "[\"'][^>]*>", Pattern.CASE_INSENSITIVE).matcher(html);
        if (m.find()) {
            Matcher c = CONTENT.matcher(m.group());
            if (c.find()) return c.group(1).replace("&amp;", "&");
        }
        m = Pattern.compile("<meta\\b[^>]*content\\s*=\\s*[\"']([^\"']*)[\"'][^>]*(?:property|name)\\s*=\\s*[\"']"
                + Pattern.quote(prop) + "[\"']", Pattern.CASE_INSENSITIVE).matcher(html);
        return m.find() ? m.group(1).replace("&amp;", "&") : null;
    }

    private static String largest(String tag, String html) {
        Matcher m = Pattern.compile("<" + tag + "\\b[^>]*>(.*?)</" + tag + ">", Pattern.CASE_INSENSITIVE | Pattern.DOTALL)
                .matcher(html);
        String best = null;
        while (m.find()) {
            String g = m.group(1);
            if (best == null || g.length() > best.length()) best = g;
        }
        return best;
    }

    public static Extracted extract(String url) throws IOException {
        FeedFetcher.Response r = FeedFetcher.get(url, null, null, 5000000);
        String html = FeedFetcher.text(r);
        Extracted e = new Extracted();
        e.base = r.finalUrl != null ? r.finalUrl : url;
        // page metadata lives in <head>; don't scan the whole page for it several times
        int he = html.toLowerCase(java.util.Locale.ROOT).indexOf("</head>");
        String head = he > 0 ? html.substring(0, he) : html;
        String t = meta(head, "og:title");
        if (t == null) {
            Matcher tm = TITLE.matcher(head);
            if (tm.find()) t = tm.group(1);
        }
        e.title = t == null ? null : FeedParser.decode(t);
        String img = meta(head, "og:image");
        e.image = img == null ? null : FeedFetcher.resolve(e.base, img);
        e.byline = meta(head, "author");
        String body = largest("article", html);
        if (body == null || body.length() < 700) {
            String main = largest("main", html);
            if (main != null && (body == null || main.length() > body.length())) body = main;
        }
        if (body == null || body.length() < 700) {
            body = largest("body", html);
            e.loose = true;
        }
        if (body == null) throw new IOException("Could not read this page");
        e.html = JUNK.matcher(body).replaceAll("");
        return e;
    }
}
