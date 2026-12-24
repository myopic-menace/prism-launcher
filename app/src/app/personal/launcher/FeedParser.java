package app.personal.launcher;

import android.text.Html;

import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** RSS 2.0 / RSS 1.0 (RDF) / Atom / JSON Feed parser. */
public final class FeedParser {
    private FeedParser() {}

    public static final class Result {
        public String title, siteUrl, iconUrl;
        public final List<Article> items = new ArrayList<Article>();
    }

    static final String NS_ATOM = "http://www.w3.org/2005/Atom";
    static final String NS_MEDIA = "http://search.yahoo.com/mrss/";
    static final String NS_CONTENT = "http://purl.org/rss/1.0/modules/content/";
    static final String NS_ITUNES = "http://www.itunes.com/dtds/podcast-1.0.dtd";

    private static final Pattern IMG = Pattern.compile("<img\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern TINY = Pattern.compile("\\b(width|height)\\s*=\\s*[\"']?[01][\"']?[\\s/>]",
            Pattern.CASE_INSENSITIVE);

    // ------------------------------------------------------------------- XML

    public static Result parse(XmlPullParser p, String baseUrl) throws Exception {
        Result r = new Result();
        int ev = p.getEventType();
        while (ev != XmlPullParser.START_TAG && ev != XmlPullParser.END_DOCUMENT) ev = p.next();
        if (ev == XmlPullParser.END_DOCUMENT) throw new Exception("Empty document");
        String root = p.getName().toLowerCase(Locale.ROOT);
        if (!root.equals("rss") && !root.equals("rdf") && !root.equals("feed")) {
            throw new Exception("Not a feed (<" + root + ">)");
        }
        boolean atom = root.equals("feed");
        int metaDepth = atom ? 2 : 3;
        while ((ev = p.next()) != XmlPullParser.END_DOCUMENT) {
            if (ev != XmlPullParser.START_TAG) continue;
            String name = p.getName();
            if (name.equals("item") || name.equals("entry")) {
                Article a = readItem(p, baseUrl, atom);
                if (a != null) r.items.add(a);
                continue;
            }
            if (p.getDepth() != metaDepth) continue;
            String ns = nz(p.getNamespace());
            if (name.equals("title")) {
                String t = readInner(p, false);
                if (r.title == null) r.title = decode(t);
            } else if (name.equals("link")) {
                if (atom || ns.equals(NS_ATOM)) {
                    String href = p.getAttributeValue(null, "href");
                    String rel = p.getAttributeValue(null, "rel");
                    if (href != null && (rel == null || rel.equals("alternate")) && r.siteUrl == null) {
                        r.siteUrl = FeedFetcher.resolve(baseUrl, href);
                    }
                    readInner(p, false);
                } else {
                    String t = readInner(p, false).trim();
                    if (t.length() > 0 && r.siteUrl == null) r.siteUrl = FeedFetcher.resolve(baseUrl, t);
                }
            } else if (name.equals("image") && ns.equals(NS_ITUNES)) {
                String href = p.getAttributeValue(null, "href");
                if (href != null && r.iconUrl == null) r.iconUrl = FeedFetcher.resolve(baseUrl, href);
            } else if (name.equals("image")) {
                String u = readChildText(p, "url");
                if (u != null && u.trim().length() > 0 && r.iconUrl == null) {
                    r.iconUrl = FeedFetcher.resolve(baseUrl, u.trim());
                }
            } else if (name.equals("icon") || name.equals("logo")) {
                String u = readInner(p, false).trim();
                if (u.length() > 0 && (r.iconUrl == null || name.equals("icon"))) {
                    r.iconUrl = FeedFetcher.resolve(baseUrl, u);
                }
            }
        }
        return r;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static String readChildText(XmlPullParser p, String child) throws Exception {
        int d = p.getDepth();
        String out = null;
        while (true) {
            int ev = p.next();
            if (ev == XmlPullParser.END_DOCUMENT) break;
            if (ev == XmlPullParser.END_TAG && p.getDepth() == d) break;
            if (ev == XmlPullParser.START_TAG && p.getName().equals(child) && out == null) {
                out = readInner(p, false);
            }
        }
        return out;
    }

    /** Reads everything inside the current element; the parser ends on its END_TAG. */
    static String readInner(XmlPullParser p, boolean markup) throws Exception {
        int d = p.getDepth();
        StringBuilder sb = new StringBuilder();
        while (true) {
            int ev = p.next();
            if (ev == XmlPullParser.END_DOCUMENT) break;
            if (ev == XmlPullParser.END_TAG && p.getDepth() == d) break;
            if (ev == XmlPullParser.TEXT) {
                String t = p.getText();
                if (t != null) sb.append(markup ? escape(t) : t);
            } else if (markup && ev == XmlPullParser.START_TAG) {
                sb.append('<').append(p.getName());
                for (int i = 0; i < p.getAttributeCount(); i++) {
                    sb.append(' ').append(p.getAttributeName(i)).append("=\"")
                            .append(escape(p.getAttributeValue(i))).append('"');
                }
                sb.append('>');
            } else if (markup && ev == XmlPullParser.END_TAG) {
                sb.append("</").append(p.getName()).append('>');
            }
        }
        return sb.toString();
    }

    /** Plain text as HTML: a blank line starts a new paragraph, a single line break stays one. */
    static String paragraphs(String text) {
        String t = escape(text.replace("\r\n", "\n").trim());
        return "<p>" + t.replaceAll("\n[ \t]*\n\\s*", "</p><p>").replace("\n", "<br>") + "</p>";
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static String readAtomAuthor(XmlPullParser p) throws Exception {
        int d = p.getDepth();
        String name = null;
        while (true) {
            int ev = p.next();
            if (ev == XmlPullParser.END_DOCUMENT) break;
            if (ev == XmlPullParser.END_TAG && p.getDepth() == d) break;
            if (ev == XmlPullParser.START_TAG && p.getName().equals("name") && name == null) {
                name = readInner(p, false).trim();
            }
        }
        return name;
    }

    private static String mediaImage(XmlPullParser p, String name) {
        String url = p.getAttributeValue(null, "url");
        if (url == null) return null;
        if (name.equals("thumbnail")) return url;
        String medium = p.getAttributeValue(null, "medium");
        String type = p.getAttributeValue(null, "type");
        if ("image".equals(medium) || (type != null && type.startsWith("image/"))) return url;
        if (medium == null && type == null) {
            // untyped media:content: go by the file extension
            String path = url.toLowerCase(java.util.Locale.ROOT);
            int q = path.indexOf('?');
            if (q >= 0) path = path.substring(0, q);
            if (path.endsWith(".jpg") || path.endsWith(".jpeg") || path.endsWith(".png") || path.endsWith(".webp")
                    || path.endsWith(".gif") || path.endsWith(".avif")) return url;
        }
        return null;
    }

    private static Article readItem(XmlPullParser p, String base, boolean atom) throws Exception {
        int d = p.getDepth();
        String title = null, guid = null, link = null, altLink = null, author = null;
        String pub = null, upd = null, summaryRaw = null, contentRaw = null, atomContent = null;
        String image = null, enclosureImage = null, itTitle = null, itSummary = null;
        String about = p.getAttributeValue(null, "about");
        while (true) {
            int ev = p.next();
            if (ev == XmlPullParser.END_DOCUMENT) break;
            if (ev == XmlPullParser.END_TAG && p.getDepth() == d) break;
            if (ev != XmlPullParser.START_TAG) continue;
            String name = p.getName();
            String ns = nz(p.getNamespace());
            if (p.getDepth() != d + 1) {
                if (ns.equals(NS_MEDIA) && image == null) image = mediaImage(p, name);
                continue;
            }
            if (name.equals("title") || name.equals("description") || name.equals("summary")) {
                // a picture's caption is not the article's, and a podcast's own fields only fill a gap
                String t = readInner(p, false);
                boolean head = name.equals("title");
                if (ns.equals(NS_MEDIA)) continue;
                if (ns.equals(NS_ITUNES)) {
                    if (head) itTitle = t;
                    else itSummary = t;
                } else if (head) title = t;
                else summaryRaw = t;
            } else if (name.equals("link")) {
                if (atom || ns.equals(NS_ATOM)) {
                    String href = p.getAttributeValue(null, "href");
                    String rel = p.getAttributeValue(null, "rel");
                    String type = p.getAttributeValue(null, "type");
                    if (href != null) {
                        if (rel == null || rel.equals("alternate")) {
                            if (altLink == null || (type != null && type.contains("html"))) altLink = href;
                        } else if (rel.equals("enclosure") && type != null && type.startsWith("image/")) {
                            enclosureImage = href;
                        }
                    }
                    readInner(p, false);
                } else {
                    link = readInner(p, false).trim();
                }
            } else if (name.equals("guid") || name.equals("id")) {
                guid = readInner(p, false).trim();
            } else if (name.equals("pubDate") || name.equals("published") || name.equals("date")
                    || name.equals("issued") || name.equals("created")) {
                String t = readInner(p, false);
                if (pub == null) pub = t;
            } else if (name.equals("updated") || name.equals("modified")) {
                upd = readInner(p, false);
            } else if (name.equals("encoded") && ns.equals(NS_CONTENT)) {
                contentRaw = readInner(p, false);
            } else if (name.equals("content")) {
                if (ns.equals(NS_MEDIA)) {
                    if (image == null) image = mediaImage(p, name);
                } else {
                    String type = p.getAttributeValue(null, "type");
                    atomContent = readInner(p, "xhtml".equals(type));
                }
            } else if (name.equals("thumbnail") && ns.equals(NS_MEDIA)) {
                if (image == null) image = mediaImage(p, name);
            } else if (name.equals("enclosure")) {
                String type = p.getAttributeValue(null, "type");
                String url = p.getAttributeValue(null, "url");
                if (url != null && type != null && type.startsWith("image/")) enclosureImage = url;
            } else if (name.equals("image") && ns.equals(NS_ITUNES)) {
                String href = p.getAttributeValue(null, "href");
                if (href != null && image == null) image = href;
            } else if (name.equals("author") && (atom || ns.equals(NS_ATOM))) {
                String n = readAtomAuthor(p);
                if (n != null && n.length() > 0) author = n;
            } else if (name.equals("author") || name.equals("creator")) {
                String n = readInner(p, false).trim();
                if (n.length() > 0 && (author == null || name.equals("creator"))) author = n;
            }
        }
        if (title == null || title.trim().length() == 0) title = itTitle;
        if (summaryRaw == null || summaryRaw.trim().length() == 0) summaryRaw = itSummary;
        Article a = new Article();
        String resolvedLink = altLink != null ? altLink : (link != null && link.length() > 0 ? link : about);
        if (resolvedLink != null) resolvedLink = FeedFetcher.resolve(base, resolvedLink.trim());
        if ((resolvedLink == null || resolvedLink.length() == 0) && guid != null && guid.startsWith("http")) {
            resolvedLink = guid;
        }
        a.link = resolvedLink;
        String content = contentRaw != null && contentRaw.trim().length() > 0 ? contentRaw
                : (atomContent != null && atomContent.trim().length() > 0 ? atomContent : summaryRaw);
        String summarySource = summaryRaw != null && summaryRaw.trim().length() > 0 ? summaryRaw : content;
        a.title = decode(title);
        if (a.title.length() == 0) {
            String s = plain(summarySource, 120);
            a.title = s.length() > 0 ? s : (a.link != null ? a.link : "(untitled)");
        }
        a.summary = plain(summarySource, 320);
        a.content = content != null && content.length() > 400000 ? content.substring(0, 400000) : content;
        a.author = author;
        long t = Dates.parse(pub);
        if (t == 0) t = Dates.parse(upd);
        a.published = t;
        String img = image != null ? image : enclosureImage;
        if (img == null) img = firstImage(content != null ? content : summarySource, a.link != null ? a.link : base);
        a.image = img != null ? FeedFetcher.resolve(a.link != null ? a.link : base, img) : null;
        if (guid != null && guid.length() > 0) a.guid = guid;
        else if (a.link != null) a.guid = a.link;
        else a.guid = a.title + "|" + a.published;
        return a;
    }

    // ------------------------------------------------------------------ JSON

    public static Result parseJson(String body, String baseUrl) throws Exception {
        JSONObject o = new JSONObject(body);
        Result r = new Result();
        r.title = str(o, "title");
        r.siteUrl = str(o, "home_page_url");
        r.iconUrl = str(o, "icon", "favicon");
        JSONArray items = o.optJSONArray("items");
        if (items == null) throw new Exception("JSON feed has no items");
        for (int i = 0; i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null) continue;
            Article a = new Article();
            a.link = str(it, "url", "external_url");
            a.guid = str(it, "id");
            if (a.guid == null) a.guid = a.link;
            if (a.guid == null) a.guid = "json-" + i;
            String html = str(it, "content_html");
            String text = str(it, "content_text");
            a.content = html != null ? html : (text != null ? paragraphs(text) : null);
            String summary = str(it, "summary");
            a.title = decode(str(it, "title"));
            a.summary = plain(summary != null ? summary : a.content, 320);
            if (a.title.length() == 0) a.title = a.summary.length() > 0 ? a.summary : "(untitled)";
            a.published = Dates.parse(str(it, "date_published", "date_modified"));
            // JSON Feed 1.1 has "authors"; 1.0 feeds still send a single "author".
            JSONArray authors = it.optJSONArray("authors");
            JSONObject author = authors != null && authors.length() > 0 ? authors.optJSONObject(0) : it.optJSONObject("author");
            if (author != null) a.author = str(author, "name");
            String img = str(it, "image", "banner_image");
            if (img == null) img = firstImage(a.content, a.link != null ? a.link : baseUrl);
            a.image = img != null ? FeedFetcher.resolve(baseUrl, img) : null;
            r.items.add(a);
        }
        return r;
    }

    /**
     * The first of these keys that holds some text. A key that is missing, empty or an explicit JSON null gives null:
     * optString() would hand back the word "null" for the last, which then shows up as a title, a link or a picture.
     */
    static String str(JSONObject o, String... keys) {
        for (String k : keys) {
            if (o.isNull(k)) continue;
            String v = o.optString(k, null);
            if (v != null && v.trim().length() > 0) return v;
        }
        return null;
    }

    // ----------------------------------------------------------------- utils

    /** A "<" in a title that starts no formatting: "Vec<T>", "Using <dialog>", "a < b". */
    private static final Pattern NOT_A_TAG = Pattern.compile("<(?!!--|/?(?:a|abbr|acronym|b|bdi|big|br|center|cite|code|del|div|em|font|h[1-6]|i|img|ins|kbd|mark|p|q|s"
            + "|small|span|strike|strong|sub|sup|tt|u|var|wbr)(?:\\s[^>]*)?/?>|[a-z][a-z0-9:-]*\\s+[a-z:-]+=)", Pattern.CASE_INSENSITIVE);

    /** Decodes entities / strips tags from short text such as titles. */
    static String decode(String s) {
        if (s == null) return "";
        s = NOT_A_TAG.matcher(s.trim()).replaceAll("&lt;");
        if (s.indexOf('&') >= 0 || s.indexOf('<') >= 0) {
            s = Html.fromHtml(s, Html.FROM_HTML_MODE_COMPACT).toString();
        }
        return s.replace('\uFFFC', ' ').replaceAll("\\s+", " ").trim();
    }

    /** HTML to a whitespace-collapsed plain snippet. */
    static String plain(String html, int max) {
        if (html == null) return "";
        if (html.length() > 6000) html = html.substring(0, 6000);
        String s = Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT).toString();
        s = s.replace('\uFFFC', ' ').replaceAll("\\s+", " ").trim();
        if (s.length() > max) {
            int cut = s.lastIndexOf(' ', max);
            s = s.substring(0, cut > max / 2 ? cut : max).trim() + "\u2026";
        }
        return s;
    }

    static String firstImage(String html, String base) {
        if (html == null) return null;
        Matcher m = IMG.matcher(html);
        while (m.find()) {
            String tag = m.group();
            String src = HtmlBlocks.attr(tag, "data-src");
            if (src == null) src = HtmlBlocks.attr(tag, "src");
            if (src == null || HtmlBlocks.unwanted(src)) continue;
            if (TINY.matcher(tag).find()) continue;
            return src;
        }
        return null;
    }
}
