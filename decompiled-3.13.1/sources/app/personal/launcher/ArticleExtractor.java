package app.personal.launcher;

import app.personal.launcher.FeedFetcher;
import java.io.IOException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/* loaded from: classes.dex */
public final class ArticleExtractor {
    private static final Pattern JUNK = Pattern.compile("<(nav|aside|footer|form|button|dialog|menu|select)\\b.*?</\\1>", 34);
    private static final Pattern CONTENT = Pattern.compile("content\\s*=\\s*[\"']([^\"']*)[\"']", 2);
    private static final Pattern TITLE = Pattern.compile("<title[^>]*>(.*?)</title>", 34);

    public static final class Extracted {
        public String base;
        public String byline;
        public String html;
        public String image;
        public boolean loose;
        public String title;
    }

    private ArticleExtractor() {
    }

    public static Extracted extract(String str) throws IOException {
        String largest;
        FeedFetcher.Response response = FeedFetcher.get(str, null, null, 5000000);
        String text = FeedFetcher.text(response);
        Extracted extracted = new Extracted();
        if (response.finalUrl != null) {
            str = response.finalUrl;
        }
        extracted.base = str;
        int indexOf = text.toLowerCase(Locale.ROOT).indexOf("</head>");
        String substring = indexOf > 0 ? text.substring(0, indexOf) : text;
        String meta = meta(substring, "og:title");
        if (meta == null) {
            Matcher matcher = TITLE.matcher(substring);
            if (matcher.find()) {
                meta = matcher.group(1);
            }
        }
        extracted.title = meta == null ? null : FeedParser.decode(meta);
        String meta2 = meta(substring, "og:image");
        extracted.image = meta2 != null ? FeedFetcher.resolve(extracted.base, meta2) : null;
        extracted.byline = meta(substring, "author");
        String largest2 = largest("article", text);
        if ((largest2 == null || largest2.length() < 700) && (largest = largest("main", text)) != null && (largest2 == null || largest.length() > largest2.length())) {
            largest2 = largest;
        }
        if (largest2 == null || largest2.length() < 700) {
            largest2 = largest("body", text);
            extracted.loose = true;
        }
        if (largest2 == null) {
            throw new IOException("Could not read this page");
        }
        extracted.html = JUNK.matcher(largest2).replaceAll("");
        return extracted;
    }

    private static String largest(String str, String str2) {
        Matcher matcher = Pattern.compile("<" + str + "\\b[^>]*>(.*?)</" + str + ">", 34).matcher(str2);
        String str3 = null;
        while (matcher.find()) {
            String group = matcher.group(1);
            if (str3 == null || group.length() > str3.length()) {
                str3 = group;
            }
        }
        return str3;
    }

    private static String meta(String str, String str2) {
        Matcher matcher = Pattern.compile("<meta\\b[^>]*(?:property|name)\\s*=\\s*[\"']" + Pattern.quote(str2) + "[\"'][^>]*>", 2).matcher(str);
        if (matcher.find()) {
            Matcher matcher2 = CONTENT.matcher(matcher.group());
            if (matcher2.find()) {
                return matcher2.group(1).replace("&amp;", "&");
            }
        }
        Matcher matcher3 = Pattern.compile("<meta\\b[^>]*content\\s*=\\s*[\"']([^\"']*)[\"'][^>]*(?:property|name)\\s*=\\s*[\"']" + Pattern.quote(str2) + "[\"']", 2).matcher(str);
        if (matcher3.find()) {
            return matcher3.group(1).replace("&amp;", "&");
        }
        return null;
    }
}
