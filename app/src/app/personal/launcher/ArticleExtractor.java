package app.personal.launcher;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lightweight "reader mode": pulls the main article out of a web page. */
public final class ArticleExtractor {
    private ArticleExtractor() {}

    public static final class Extracted {
        /** html is null when the page has no text that reads like an article. */
        public String title, html, image, byline, base;
        public boolean loose; // true when no clear article container was found
    }

    private static final Pattern JUNK = Pattern.compile("<(nav|aside|footer|form|button|dialog|menu|select)\\b.*?</\\1>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    /** The page without its menus and buttons. Some sites wrap everything in one form: then the form stays. */
    static String withoutJunk(String body) {
        String s = JUNK.matcher(body).replaceAll("");
        int n = words(s);
        if (n > 400) return s;
        String whole = JUNK.matcher(FORM.matcher(body).replaceAll("")).replaceAll("");
        return words(whole) > 2 * n + 200 ? whole : s;
    }

    /** How many characters of a page are text to read. */
    private static int words(String html) {
        return CODE.matcher(html).replaceAll("").replaceAll("<[^>]*>", "").trim().length();
    }

    private static final Pattern CODE = Pattern.compile("<(script|style)\\b.*?</\\1>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern FORM = Pattern.compile("</?form\\b[^>]*>", Pattern.CASE_INSENSITIVE);

    /** A whole meta tag, whatever its quoted values hold ("It's here", "a > b"). */
    private static final Pattern META = Pattern.compile("<meta\\b((?:[^>\"']+|\"[^\"]*\"|'[^']*')*)>", Pattern.CASE_INSENSITIVE);
    private static final Pattern TITLE = Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    /** What the page says about itself under this name, or null. */
    static String meta(String html, String prop) {
        Matcher m = META.matcher(html);
        while (m.find()) {
            String tag = m.group(1), of = HtmlBlocks.attr(tag, "property");
            if (!prop.equalsIgnoreCase(of) && !prop.equalsIgnoreCase(HtmlBlocks.attr(tag, "name"))) continue;
            String v = HtmlBlocks.attr(tag, "content");
            if (v != null && v.length() > 0) return v;
        }
        return null;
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
        String by = meta(head, "author");
        e.byline = by == null ? null : FeedParser.decode(by);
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
        e.html = withoutJunk(body);
        if (e.loose) {
            // the whole page, menus and all: keep only what reads like an article, here, so that what is
            // stored is what was shown
            java.util.List<HtmlBlocks.Block> kept = HtmlBlocks.filterLoose(HtmlBlocks.parse(e.html, e.base));
            e.html = kept.isEmpty() ? null : HtmlBlocks.toHtml(kept);
        }
        return e;
    }
}
