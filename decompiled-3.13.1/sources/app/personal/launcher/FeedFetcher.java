package app.personal.launcher;

import android.util.Xml;
import app.personal.launcher.FeedParser;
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
import org.xmlpull.v1.XmlPullParser;

/* loaded from: classes.dex */
public final class FeedFetcher {
    private static final Pattern CHARSET = Pattern.compile("charset=([\\w-]+)", 2);
    private static final Pattern HREF = Pattern.compile("href\\s*=\\s*[\"']([^\"']+)[\"']", 2);
    private static final Pattern LINK_TAG = Pattern.compile("<link\\b[^>]*>", 2);
    public static final String UA = "Mozilla/5.0 (Android 16; Mobile; rv:130.0) Gecko/130.0 Firefox/130.0 Prism/1.0";

    public static final class Found {
        public String etag;
        public String feedUrl;
        public String lastModified;
        public FeedParser.Result result;
    }

    public static final class Response {
        public byte[] body = new byte[0];
        public int code;
        public String contentType;
        public String etag;
        public String finalUrl;
        public String lastModified;
    }

    private FeedFetcher() {
    }

    static Charset charsetOf(Response response) {
        if (response.contentType != null) {
            Matcher matcher = CHARSET.matcher(response.contentType);
            if (matcher.find()) {
                try {
                    return Charset.forName(matcher.group(1));
                } catch (Exception e) {
                }
            }
        }
        return Charset.forName("UTF-8");
    }

    public static Found discover(String str) throws Exception {
        String str2;
        Found tryFeed;
        Found tryFeed2;
        String ensureScheme = Util.ensureScheme(str);
        Response response = get(ensureScheme, null, null, 6000000);
        Found tryFeed3 = tryFeed(response, ensureScheme);
        if (tryFeed3 != null) {
            return tryFeed3;
        }
        for (String str3 : findAlternates(text(response), response.finalUrl)) {
            try {
                tryFeed2 = tryFeed(get(str3, null, null, 6000000), str3);
            } catch (Exception e) {
            }
            if (tryFeed2 != null) {
                return tryFeed2;
            }
        }
        try {
            URL url = new URL(response.finalUrl);
            str2 = url.getProtocol() + "://" + url.getHost() + (url.getPort() > 0 ? ":" + url.getPort() : "");
        } catch (Exception e2) {
            str2 = ensureScheme;
        }
        for (String str4 : new String[]{"/feed", "/feed/", "/rss", "/rss.xml", "/atom.xml", "/feed.xml", "/index.xml", "/feeds/posts/default", "/blog/feed", "/feed.json"}) {
            try {
                String str5 = str2 + str4;
                tryFeed = tryFeed(get(str5, null, null, 6000000), str5);
            } catch (Exception e3) {
            }
            if (tryFeed != null) {
                return tryFeed;
            }
        }
        throw new IOException("No feed found at " + Util.host(ensureScheme));
    }

    static List<String> findAlternates(String str, String str2) {
        ArrayList arrayList = new ArrayList();
        Matcher matcher = LINK_TAG.matcher(str);
        while (matcher.find()) {
            String group = matcher.group();
            String lowerCase = group.toLowerCase(Locale.ROOT);
            if (lowerCase.contains("alternate") && (lowerCase.contains("rss+xml") || lowerCase.contains("atom+xml") || lowerCase.contains("feed+json"))) {
                Matcher matcher2 = HREF.matcher(group);
                if (matcher2.find()) {
                    String resolve = resolve(str2, matcher2.group(1).replace("&amp;", "&"));
                    if (!resolve.toLowerCase(Locale.ROOT).contains("comments") && !arrayList.contains(resolve)) {
                        arrayList.add(resolve);
                    }
                }
            }
        }
        return arrayList;
    }

    public static Response get(String str, String str2, String str3, int i) throws IOException {
        int i2 = 0;
        String upgrade = upgrade(str.trim());
        while (true) {
            int i3 = i2;
            if (i3 >= 7) {
                throw new IOException("Too many redirects");
            }
            URL url = new URL(upgrade);
            String protocol = url.getProtocol();
            if (!protocol.equals("http") && !protocol.equals("https")) {
                throw new IOException("Unsupported URL: " + upgrade);
            }
            HttpURLConnection httpURLConnection = (HttpURLConnection) url.openConnection();
            try {
                httpURLConnection.setConnectTimeout(12000);
                httpURLConnection.setReadTimeout(20000);
                httpURLConnection.setInstanceFollowRedirects(false);
                httpURLConnection.setRequestProperty("User-Agent", UA);
                httpURLConnection.setRequestProperty("Accept", "application/rss+xml, application/atom+xml, application/feed+json, application/xml;q=0.9, text/xml;q=0.8, text/html;q=0.7, */*;q=0.5");
                if (str2 != null) {
                    httpURLConnection.setRequestProperty("If-None-Match", str2);
                }
                if (str3 != null) {
                    httpURLConnection.setRequestProperty("If-Modified-Since", str3);
                }
                int responseCode = httpURLConnection.getResponseCode();
                if (responseCode != 301 && responseCode != 302 && responseCode != 303 && responseCode != 307 && responseCode != 308) {
                    Response response = new Response();
                    response.code = responseCode;
                    response.finalUrl = upgrade;
                    response.contentType = httpURLConnection.getContentType();
                    response.etag = httpURLConnection.getHeaderField("ETag");
                    response.lastModified = httpURLConnection.getHeaderField("Last-Modified");
                    if (responseCode == 304) {
                        return response;
                    }
                    if (responseCode >= 400) {
                        throw new IOException("HTTP " + responseCode);
                    }
                    response.body = readAll(httpURLConnection.getInputStream(), i);
                    return response;
                }
                String headerField = httpURLConnection.getHeaderField("Location");
                if (headerField == null) {
                    throw new IOException("Redirect without Location");
                }
                upgrade = upgrade(resolve(upgrade, headerField));
                httpURLConnection.disconnect();
                i2 = i3 + 1;
            } finally {
                httpURLConnection.disconnect();
            }
        }
    }

    private static boolean looksLikeFeed(Response response) {
        String lowerCase = new String(response.body, 0, Math.min(response.body.length, 3000), Charset.forName("UTF-8")).toLowerCase(Locale.ROOT);
        if (lowerCase.contains("<html") || lowerCase.contains("<!doctype html")) {
            return false;
        }
        return lowerCase.contains("<rss") || lowerCase.contains("<feed") || lowerCase.contains("<rdf:rdf") || (lowerCase.trim().startsWith("{") && lowerCase.contains("\"items\""));
    }

    public static FeedParser.Result parseBytes(byte[] bArr, String str) throws Exception {
        int i = (bArr.length >= 3 && (bArr[0] & 255) == 239 && (bArr[1] & 255) == 187 && (bArr[2] & 255) == 191) ? 3 : 0;
        while (i < bArr.length && (bArr[i] == 32 || bArr[i] == 10 || bArr[i] == 13 || bArr[i] == 9)) {
            i++;
        }
        if (i < bArr.length && bArr[i] == 123) {
            return FeedParser.parseJson(new String(bArr, i, bArr.length - i, Charset.forName("UTF-8")), str);
        }
        XmlPullParser newPullParser = Xml.newPullParser();
        newPullParser.setFeature("http://xmlpull.org/v1/doc/features.html#process-namespaces", true);
        newPullParser.setInput(new ByteArrayInputStream(bArr, i, bArr.length - i), null);
        return FeedParser.parse(newPullParser, str);
    }

    private static byte[] readAll(InputStream inputStream, int i) throws IOException {
        try {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream(16384);
            byte[] bArr = new byte[16384];
            do {
                int read = inputStream.read(bArr);
                if (read <= 0) {
                    return byteArrayOutputStream.toByteArray();
                }
                byteArrayOutputStream.write(bArr, 0, read);
            } while (byteArrayOutputStream.size() <= i);
            throw new IOException("Response too large");
        } finally {
            inputStream.close();
        }
    }

    public static String resolve(String str, String str2) {
        if (str2 == null) {
            return null;
        }
        String trim = str2.trim();
        if (trim.length() == 0 || str == null) {
            return trim;
        }
        try {
            return new URL(new URL(str), trim).toString();
        } catch (Exception e) {
            return trim;
        }
    }

    public static String text(Response response) {
        return new String(response.body, charsetOf(response));
    }

    private static Found tryFeed(Response response, String str) {
        if (response.body == null || response.body.length == 0 || !looksLikeFeed(response)) {
            return null;
        }
        try {
            Found found = new Found();
            found.result = parseBytes(response.body, response.finalUrl != null ? response.finalUrl : str);
            if (response.finalUrl != null) {
                str = response.finalUrl;
            }
            found.feedUrl = str;
            found.etag = response.etag;
            found.lastModified = response.lastModified;
            return found;
        } catch (Exception e) {
            return null;
        }
    }

    static String upgrade(String str) {
        return str.startsWith("http://") ? "https://" + str.substring(7) : str;
    }
}
