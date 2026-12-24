package app.personal.launcher;

import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Small, dependency-free HTTP client plus feed discovery. */
public final class FeedFetcher {
    private FeedFetcher() {}

    public static final String UA = "Mozilla/5.0 (Android 16; Mobile; rv:130.0) Gecko/130.0 Firefox/130.0 Prism/1.0";

    public static final class Response {
        public int code;
        public byte[] body = new byte[0];
        public String contentType, etag, lastModified, finalUrl;
    }

    public static final class Found {
        public String feedUrl, etag, lastModified;
        public FeedParser.Result result;
    }

    /** Cleartext is blocked by the platform, so always prefer https. */
    static String upgrade(String url) {
        if (url.startsWith("http://")) return "https://" + url.substring(7);
        return url;
    }

    public static String resolve(String base, String rel) {
        if (rel == null) return null;
        rel = rel.trim();
        if (rel.length() == 0) return rel;
        try {
            if (base == null) return rel;
            return new URL(new URL(base), rel).toString();
        } catch (Exception e) {
            return rel;
        }
    }

    public static Response get(String url, String etag, String lastModified, int maxBytes) throws IOException {
        String cur = upgrade(url.trim());
        for (int hop = 0; hop < 7; hop++) {
            URL u = new URL(cur);
            String proto = u.getProtocol();
            if (!proto.equals("http") && !proto.equals("https")) throw new IOException("Unsupported URL: " + cur);
            HttpURLConnection c = (HttpURLConnection) u.openConnection();
            try {
                c.setConnectTimeout(12000);
                c.setReadTimeout(20000);
                c.setInstanceFollowRedirects(false);
                c.setRequestProperty("User-Agent", UA);
                c.setRequestProperty("Accept", "application/rss+xml, application/atom+xml, application/feed+json,"
                        + " application/xml;q=0.9, text/xml;q=0.8, text/html;q=0.7, */*;q=0.5");
                if (etag != null) c.setRequestProperty("If-None-Match", etag);
                if (lastModified != null) c.setRequestProperty("If-Modified-Since", lastModified);
                int code = c.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String loc = c.getHeaderField("Location");
                    if (loc == null) throw new IOException("Redirect without Location");
                    cur = upgrade(resolve(cur, loc));
                    continue;
                }
                Response r = new Response();
                r.code = code;
                r.finalUrl = cur;
                r.contentType = c.getContentType();
                r.etag = c.getHeaderField("ETag");
                r.lastModified = c.getHeaderField("Last-Modified");
                if (code == 304) return r;
                if (code >= 400) throw new IOException("HTTP " + code);
                r.body = readAll(c.getInputStream(), maxBytes);
                return r;
            } finally {
                c.disconnect();
            }
        }
        throw new IOException("Too many redirects");
    }

    /**
     * Worth one more try: name lookups and dropped connections (common right after the network
     * changes), and a server that says it is busy. A timeout is not: the server is slow, and waiting
     * again only stalls the rest.
     */
    static boolean worthAnotherTry(Throwable e) {
        if (e instanceof java.net.SocketTimeoutException) return false;
        if (e instanceof java.net.UnknownHostException || e instanceof java.net.SocketException
                || e instanceof javax.net.ssl.SSLException || e instanceof java.io.EOFException) return true;
        String m = e.getMessage();
        return e instanceof IOException && m != null && (m.equals("HTTP 502") || m.equals("HTTP 503") || m.equals("HTTP 504"));
    }

    /** The page itself could not be had, as opposed to a server that answered that it isn't there. */
    static boolean unreached(Throwable e) {
        return worthAnotherTry(e) || e instanceof java.net.SocketTimeoutException;
    }

    /** How long to wait before the second try. */
    static long pauseMs = 1200L;

    /** Like get, and tries once more when the connection dropped. For pictures, pages and finding feeds. */
    static Response getTwice(String url, int maxBytes) throws IOException {
        try {
            return get(url, null, null, maxBytes);
        } catch (IOException e) {
            if (!worthAnotherTry(e)) throw e;
            try {
                Thread.sleep(pauseMs);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw e;
            }
            return get(url, null, null, maxBytes);
        }
    }

    private static byte[] readAll(InputStream in, int max) throws IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream(16 * 1024);
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > max) throw new IOException("Response too large");
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    static Charset charsetOf(Response r) {
        if (r.contentType != null) {
            Matcher m = CHARSET.matcher(r.contentType);
            if (m.find()) {
                try {
                    return Charset.forName(m.group(1));
                } catch (Exception ignored) {
                }
            }
        }
        // the server didn't say: older pages name their encoding in a <meta> tag near the top
        if (r.body != null) {
            String top = new String(r.body, 0, Math.min(r.body.length, 2048), Charset.forName("ISO-8859-1"));
            Matcher m = META_CHARSET.matcher(top);
            if (m.find()) {
                try {
                    return Charset.forName(m.group(1));
                } catch (Exception ignored) {
                }
            }
        }
        return Charset.forName("UTF-8");
    }

    public static String text(Response r) {
        return new String(r.body, charsetOf(r));
    }

    // ------------------------------------------------------------- parsing

    public static FeedParser.Result parseBytes(byte[] body, String baseUrl) throws Exception {
        int start = 0;
        // skip UTF-8 BOM and leading whitespace so strict parsers do not choke
        if (body.length >= 3 && (body[0] & 0xff) == 0xEF && (body[1] & 0xff) == 0xBB && (body[2] & 0xff) == 0xBF) start = 3;
        while (start < body.length && (body[start] == ' ' || body[start] == '\n' || body[start] == '\r' || body[start] == '\t')) start++;
        if (start < body.length && body[start] == '{') {
            return FeedParser.parseJson(new String(body, start, body.length - start, Charset.forName("UTF-8")), baseUrl);
        }
        try {
            return parseXml(body, start, baseUrl, false);
        } catch (XmlPullParserException e) {
            // an HTML name such as &nbsp; or &eacute; that the feed never declared: strictly an error,
            // but common enough that readers accept it
            if (e.getMessage() == null || !e.getMessage().contains("unresolved")) throw e;
            return parseXml(body, start, baseUrl, true);
        }
    }

    private static FeedParser.Result parseXml(byte[] body, int start, String baseUrl, boolean htmlNames) throws Exception {
        XmlPullParser xp = Xml.newPullParser();
        xp.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
        // names can only be added while the feed's own declarations are ignored
        if (htmlNames) xp.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false);
        xp.setInput(new ByteArrayInputStream(body, start, body.length - start), null);
        if (htmlNames) HtmlNames.define(xp);
        return FeedParser.parse(xp, baseUrl);
    }

    private static boolean looksLikeFeed(Response r) {
        int n = Math.min(r.body.length, 3000);
        String head = new String(r.body, 0, n, Charset.forName("UTF-8")).toLowerCase(Locale.ROOT);
        String t = head.trim();
        // JSON Feed names its version first; "items" can come after a long description
        if (t.startsWith("{")) return head.contains("jsonfeed.org/version") || head.contains("\"items\"");
        // whichever root comes first decides: a feed can quote "<html" in an early item
        int feed = first(head, "<rss", "<feed", "<rdf:rdf");
        int html = first(head, "<html", "<!doctype html");
        return feed >= 0 && (html < 0 || feed < html);
    }

    /** Where the earliest of these appears, or -1. */
    private static int first(String s, String... needles) {
        int best = -1;
        for (String n : needles) {
            int i = s.indexOf(n);
            if (i >= 0 && (best < 0 || i < best)) best = i;
        }
        return best;
    }

    private static Found tryFeed(Response r, String url) {
        if (r.body == null || r.body.length == 0 || !looksLikeFeed(r)) return null;
        try {
            Found f = new Found();
            f.result = parseBytes(r.body, r.finalUrl != null ? r.finalUrl : url);
            f.feedUrl = r.finalUrl != null ? r.finalUrl : url;
            f.etag = r.etag;
            f.lastModified = r.lastModified;
            return f;
        } catch (Exception e) {
            return null;
        }
    }

    // ----------------------------------------------------------- discovery

    private static final Pattern CHARSET = Pattern.compile("charset=[\"']?([\\w-]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern META_CHARSET = Pattern.compile("<meta[^>]+charset=[\"']?([\\w-]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern LINK_TAG = Pattern.compile("<link\\b[^>]*>", Pattern.CASE_INSENSITIVE);

    static List<String> findAlternates(String html, String base) {
        List<String> out = new ArrayList<String>();
        Matcher m = LINK_TAG.matcher(html);
        while (m.find()) {
            String tag = m.group();
            String low = tag.toLowerCase(Locale.ROOT);
            if (!low.contains("alternate")) continue;
            if (!(low.contains("rss+xml") || low.contains("atom+xml") || low.contains("feed+json"))) continue;
            String href = HtmlBlocks.attr(tag, "href");
            if (href == null || href.length() == 0) continue;
            href = resolve(base, href);
            if (href.toLowerCase(Locale.ROOT).contains("comments")) continue;
            if (!out.contains(href)) out.add(href);
        }
        return out;
    }

    /** Accepts a feed URL, a site URL, or a bare domain; returns the first working feed. */
    public static Found discover(String input) throws Exception {
        String url = Util.ensureScheme(input);
        Response r = getTwice(url, 6000000);
        Found f = tryFeed(r, url);
        if (f != null) return f;
        String html = text(r);
        List<String> cands = findAlternates(html, r.finalUrl);
        // a feed the site names but that could not be reached is not the same as a site without one
        Exception missed = null;
        for (String c : cands) {
            try {
                Response rr = getTwice(c, 6000000);
                Found ff = tryFeed(rr, c);
                if (ff != null) return ff;
            } catch (Exception e) {
                if (missed == null && unreached(e)) missed = e;
            }
        }
        String origin;
        try {
            URL u = new URL(r.finalUrl);
            origin = u.getProtocol() + "://" + u.getHost() + (u.getPort() > 0 ? ":" + u.getPort() : "");
        } catch (Exception e) {
            origin = url;
        }
        String[] paths = {"/feed", "/feed/", "/rss", "/rss.xml", "/atom.xml", "/feed.xml", "/index.xml",
            "/feeds/posts/default", "/blog/feed", "/feed.json"};
        for (String path : paths) {
            try {
                String c = origin + path;
                Response rr = get(c, null, null, 6000000);
                Found ff = tryFeed(rr, c);
                if (ff != null) return ff;
            } catch (Exception ignored) {
            }
        }
        if (missed != null) throw new IOException("Couldn’t reach the feed at " + Util.host(url) + ". Try again in a moment.");
        throw new IOException("No feed found at " + Util.host(url));
    }
}
