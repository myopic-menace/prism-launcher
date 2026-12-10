package app.personal.launcher;

import android.text.Html;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

/* loaded from: classes.dex */
public final class FeedParser {
    static final String NS_ATOM = "http://www.w3.org/2005/Atom";
    static final String NS_CONTENT = "http://purl.org/rss/1.0/modules/content/";
    static final String NS_ITUNES = "http://www.itunes.com/dtds/podcast-1.0.dtd";
    static final String NS_MEDIA = "http://search.yahoo.com/mrss/";
    private static final Pattern IMG = Pattern.compile("<img\\b[^>]*>", 2);
    private static final Pattern SRC = Pattern.compile("\\bsrc\\s*=\\s*[\"']([^\"']+)[\"']", 2);
    private static final Pattern TINY = Pattern.compile("\\b(width|height)\\s*=\\s*[\"']?[01][\"']?[\\s/>]", 2);

    public static final class Result {
        public String iconUrl;
        public final List<Article> items = new ArrayList();
        public String siteUrl;
        public String title;
    }

    private FeedParser() {
    }

    static String decode(String str) {
        if (str == null) {
            return "";
        }
        String trim = str.trim();
        if (trim.indexOf(38) >= 0 || trim.indexOf(60) >= 0) {
            trim = Html.fromHtml(trim, 63).toString();
        }
        return trim.replace((char) 65532, ' ').replaceAll("\\s+", " ").trim();
    }

    private static String escape(String str) {
        return str.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    static String firstImage(String str, String str2) {
        if (str == null) {
            return null;
        }
        Matcher matcher = IMG.matcher(str);
        while (matcher.find()) {
            String group = matcher.group();
            Matcher matcher2 = SRC.matcher(group);
            if (matcher2.find()) {
                String group2 = matcher2.group(1);
                String lowerCase = group2.toLowerCase(Locale.ROOT);
                if (!lowerCase.startsWith("data:") && !lowerCase.contains("pixel") && !lowerCase.contains("tracker") && !lowerCase.contains("feedburner.com/~") && !lowerCase.contains("/emoji/") && !lowerCase.endsWith(".svg") && !TINY.matcher(group).find()) {
                    return group2.replace("&amp;", "&");
                }
            }
        }
        return null;
    }

    private static String mediaImage(XmlPullParser xmlPullParser, String str) {
        String attributeValue = xmlPullParser.getAttributeValue(null, "url");
        if (attributeValue == null) {
            return null;
        }
        if (str.equals("thumbnail")) {
            return attributeValue;
        }
        String attributeValue2 = xmlPullParser.getAttributeValue(null, "medium");
        String attributeValue3 = xmlPullParser.getAttributeValue(null, "type");
        if ("image".equals(attributeValue2) || (attributeValue3 != null && attributeValue3.startsWith("image/"))) {
            return attributeValue;
        }
        if (attributeValue2 == null && attributeValue3 == null) {
            String lowerCase = attributeValue.toLowerCase(Locale.ROOT);
            int indexOf = lowerCase.indexOf(63);
            if (indexOf >= 0) {
                lowerCase = lowerCase.substring(0, indexOf);
            }
            if (lowerCase.endsWith(".jpg") || lowerCase.endsWith(".jpeg") || lowerCase.endsWith(".png") || lowerCase.endsWith(".webp") || lowerCase.endsWith(".gif") || lowerCase.endsWith(".avif")) {
                return attributeValue;
            }
        }
        return null;
    }

    private static String nz(String str) {
        return str == null ? "" : str;
    }

    public static Result parse(XmlPullParser xmlPullParser, String str) throws Exception {
        Result result = new Result();
        int eventType = xmlPullParser.getEventType();
        while (eventType != 2 && eventType != 1) {
            eventType = xmlPullParser.next();
        }
        if (eventType == 1) {
            throw new Exception("Empty document");
        }
        String lowerCase = xmlPullParser.getName().toLowerCase(Locale.ROOT);
        if (!lowerCase.equals("rss") && !lowerCase.equals("rdf") && !lowerCase.equals("feed")) {
            throw new Exception("Not a feed (<" + lowerCase + ">)");
        }
        boolean equals = lowerCase.equals("feed");
        int i = equals ? 2 : 3;
        while (true) {
            int next = xmlPullParser.next();
            if (next == 1) {
                return result;
            }
            if (next == 2) {
                String name = xmlPullParser.getName();
                if (name.equals("item") || name.equals("entry")) {
                    Article readItem = readItem(xmlPullParser, str, equals);
                    if (readItem != null) {
                        result.items.add(readItem);
                    }
                } else if (xmlPullParser.getDepth() == i) {
                    String nz = nz(xmlPullParser.getNamespace());
                    if (name.equals("title")) {
                        String readInner = readInner(xmlPullParser, false);
                        if (result.title == null) {
                            result.title = decode(readInner);
                        }
                    } else if (name.equals("link")) {
                        if (equals || nz.equals(NS_ATOM)) {
                            String attributeValue = xmlPullParser.getAttributeValue(null, "href");
                            String attributeValue2 = xmlPullParser.getAttributeValue(null, "rel");
                            if (attributeValue != null && ((attributeValue2 == null || attributeValue2.equals("alternate")) && result.siteUrl == null)) {
                                result.siteUrl = FeedFetcher.resolve(str, attributeValue);
                            }
                            readInner(xmlPullParser, false);
                        } else {
                            String trim = readInner(xmlPullParser, false).trim();
                            if (trim.length() > 0 && result.siteUrl == null) {
                                result.siteUrl = FeedFetcher.resolve(str, trim);
                            }
                        }
                    } else if (name.equals("image") && nz.equals(NS_ITUNES)) {
                        String attributeValue3 = xmlPullParser.getAttributeValue(null, "href");
                        if (attributeValue3 != null && result.iconUrl == null) {
                            result.iconUrl = FeedFetcher.resolve(str, attributeValue3);
                        }
                    } else if (name.equals("image")) {
                        String readChildText = readChildText(xmlPullParser, "url");
                        if (readChildText != null && readChildText.trim().length() > 0 && result.iconUrl == null) {
                            result.iconUrl = FeedFetcher.resolve(str, readChildText.trim());
                        }
                    } else if (name.equals("icon") || name.equals("logo")) {
                        String trim2 = readInner(xmlPullParser, false).trim();
                        if (trim2.length() > 0 && (result.iconUrl == null || name.equals("icon"))) {
                            result.iconUrl = FeedFetcher.resolve(str, trim2);
                        }
                    }
                }
            }
        }
    }

    public static Result parseJson(String str, String str2) throws Exception {
        JSONObject jSONObject = new JSONObject(str);
        Result result = new Result();
        result.title = jSONObject.optString("title", null);
        result.siteUrl = jSONObject.optString("home_page_url", null);
        result.iconUrl = jSONObject.optString("icon", jSONObject.optString("favicon", null));
        JSONArray optJSONArray = jSONObject.optJSONArray("items");
        if (optJSONArray == null) {
            throw new Exception("JSON feed has no items");
        }
        for (int i = 0; i < optJSONArray.length(); i++) {
            JSONObject jSONObject2 = optJSONArray.getJSONObject(i);
            Article article = new Article();
            article.link = jSONObject2.optString("url", jSONObject2.optString("external_url", null));
            article.guid = jSONObject2.optString("id", article.link);
            if (article.guid == null) {
                article.guid = "json-" + i;
            }
            String optString = jSONObject2.optString("content_html", null);
            String optString2 = jSONObject2.optString("content_text", null);
            if (optString == null) {
                optString = optString2 != null ? "<p>" + escape(optString2) + "</p>" : null;
            }
            article.content = optString;
            String optString3 = jSONObject2.optString("summary", null);
            article.title = decode(jSONObject2.optString("title", ""));
            if (optString3 == null) {
                optString3 = article.content;
            }
            article.summary = plain(optString3, 320);
            if (article.title.length() == 0) {
                article.title = article.summary.length() > 0 ? article.summary : "(untitled)";
            }
            article.published = Dates.parse(jSONObject2.optString("date_published", jSONObject2.optString("date_modified", null)));
            JSONArray optJSONArray2 = jSONObject2.optJSONArray("authors");
            if (optJSONArray2 != null && optJSONArray2.length() > 0) {
                article.author = optJSONArray2.getJSONObject(0).optString("name", null);
            }
            String optString4 = jSONObject2.optString("image", jSONObject2.optString("banner_image", null));
            if (optString4 == null) {
                optString4 = firstImage(article.content, article.link != null ? article.link : str2);
            }
            article.image = optString4 != null ? FeedFetcher.resolve(str2, optString4) : null;
            result.items.add(article);
        }
        return result;
    }

    static String plain(String str, int i) {
        if (str == null) {
            return "";
        }
        if (str.length() > 6000) {
            str = str.substring(0, 6000);
        }
        String trim = Html.fromHtml(str, 63).toString().replace((char) 65532, ' ').replaceAll("\\s+", " ").trim();
        if (trim.length() <= i) {
            return trim;
        }
        int lastIndexOf = trim.lastIndexOf(32, i);
        StringBuilder sb = new StringBuilder();
        if (lastIndexOf > i / 2) {
            i = lastIndexOf;
        }
        return sb.append(trim.substring(0, i).trim()).append("…").toString();
    }

    private static String readAtomAuthor(XmlPullParser xmlPullParser) throws Exception {
        int depth = xmlPullParser.getDepth();
        String str = null;
        while (true) {
            int next = xmlPullParser.next();
            if (next != 1 && (next != 3 || xmlPullParser.getDepth() != depth)) {
                if (next == 2 && xmlPullParser.getName().equals("name") && str == null) {
                    str = readInner(xmlPullParser, false).trim();
                }
            }
        }
        return str;
    }

    private static String readChildText(XmlPullParser xmlPullParser, String str) throws Exception {
        int depth = xmlPullParser.getDepth();
        String str2 = null;
        while (true) {
            int next = xmlPullParser.next();
            if (next != 1 && (next != 3 || xmlPullParser.getDepth() != depth)) {
                if (next == 2 && xmlPullParser.getName().equals(str) && str2 == null) {
                    str2 = readInner(xmlPullParser, false);
                }
            }
        }
        return str2;
    }

    static String readInner(XmlPullParser xmlPullParser, boolean z) throws Exception {
        int depth = xmlPullParser.getDepth();
        StringBuilder sb = new StringBuilder();
        while (true) {
            int next = xmlPullParser.next();
            if (next != 1 && (next != 3 || xmlPullParser.getDepth() != depth)) {
                if (next == 4) {
                    String text = xmlPullParser.getText();
                    if (text != null) {
                        if (z) {
                            text = escape(text);
                        }
                        sb.append(text);
                    }
                } else if (z && next == 2) {
                    sb.append('<').append(xmlPullParser.getName());
                    for (int i = 0; i < xmlPullParser.getAttributeCount(); i++) {
                        sb.append(' ').append(xmlPullParser.getAttributeName(i)).append("=\"").append(escape(xmlPullParser.getAttributeValue(i))).append('\"');
                    }
                    sb.append('>');
                } else if (z && next == 3) {
                    sb.append("</").append(xmlPullParser.getName()).append('>');
                }
            }
        }
        return sb.toString();
    }

    private static Article readItem(XmlPullParser xmlPullParser, String str, boolean z) throws Exception {
        String str2;
        String str3;
        int depth = xmlPullParser.getDepth();
        String str4 = null;
        String str5 = null;
        String str6 = null;
        String str7 = null;
        String str8 = null;
        String str9 = null;
        String str10 = null;
        String str11 = null;
        String str12 = null;
        String str13 = null;
        String str14 = null;
        String str15 = null;
        String attributeValue = xmlPullParser.getAttributeValue(null, "about");
        while (true) {
            int next = xmlPullParser.next();
            if (next != 1 && (next != 3 || xmlPullParser.getDepth() != depth)) {
                if (next == 2) {
                    String name = xmlPullParser.getName();
                    String nz = nz(xmlPullParser.getNamespace());
                    if (xmlPullParser.getDepth() != depth + 1) {
                        if (nz.equals(NS_MEDIA) && str14 == null) {
                            str14 = mediaImage(xmlPullParser, name);
                        }
                    } else if (name.equals("title")) {
                        str4 = readInner(xmlPullParser, false);
                    } else if (name.equals("link")) {
                        if (z || nz.equals(NS_ATOM)) {
                            String attributeValue2 = xmlPullParser.getAttributeValue(null, "href");
                            String attributeValue3 = xmlPullParser.getAttributeValue(null, "rel");
                            String attributeValue4 = xmlPullParser.getAttributeValue(null, "type");
                            if (attributeValue2 != null) {
                                if (attributeValue3 == null || attributeValue3.equals("alternate")) {
                                    if (str7 == null || (attributeValue4 != null && attributeValue4.contains("html"))) {
                                        str3 = attributeValue2;
                                        readInner(xmlPullParser, false);
                                        str7 = str3;
                                    }
                                } else if (attributeValue3.equals("enclosure") && attributeValue4 != null && attributeValue4.startsWith("image/")) {
                                    str15 = attributeValue2;
                                    str3 = str7;
                                    readInner(xmlPullParser, false);
                                    str7 = str3;
                                }
                            }
                            str3 = str7;
                            readInner(xmlPullParser, false);
                            str7 = str3;
                        } else {
                            str6 = readInner(xmlPullParser, false).trim();
                        }
                    } else if (name.equals("guid") || name.equals("id")) {
                        str5 = readInner(xmlPullParser, false).trim();
                    } else if (name.equals("pubDate") || name.equals("published") || name.equals("date") || name.equals("issued") || name.equals("created")) {
                        String readInner = readInner(xmlPullParser, false);
                        if (str9 == null) {
                            str9 = readInner;
                        }
                    } else if (name.equals("updated") || name.equals("modified")) {
                        str10 = readInner(xmlPullParser, false);
                    } else if (name.equals("description") || name.equals("summary")) {
                        str11 = readInner(xmlPullParser, false);
                    } else if (name.equals("encoded") && nz.equals(NS_CONTENT)) {
                        str12 = readInner(xmlPullParser, false);
                    } else if (name.equals("content")) {
                        if (!nz.equals(NS_MEDIA)) {
                            str13 = readInner(xmlPullParser, "xhtml".equals(xmlPullParser.getAttributeValue(null, "type")));
                        } else if (str14 == null) {
                            str14 = mediaImage(xmlPullParser, name);
                        }
                    } else if (name.equals("thumbnail") && nz.equals(NS_MEDIA)) {
                        if (str14 == null) {
                            str14 = mediaImage(xmlPullParser, name);
                        }
                    } else if (name.equals("enclosure")) {
                        String attributeValue5 = xmlPullParser.getAttributeValue(null, "type");
                        String attributeValue6 = xmlPullParser.getAttributeValue(null, "url");
                        if (attributeValue6 != null && attributeValue5 != null && attributeValue5.startsWith("image/")) {
                            str15 = attributeValue6;
                        }
                    } else if (name.equals("image") && nz.equals(NS_ITUNES)) {
                        String attributeValue7 = xmlPullParser.getAttributeValue(null, "href");
                        if (attributeValue7 != null && str14 == null) {
                            str14 = attributeValue7;
                        }
                    } else if (name.equals("author") && (z || nz.equals(NS_ATOM))) {
                        String readAtomAuthor = readAtomAuthor(xmlPullParser);
                        if (readAtomAuthor != null && readAtomAuthor.length() > 0) {
                            str8 = readAtomAuthor;
                        }
                    } else if (name.equals("author") || name.equals("creator")) {
                        String trim = readInner(xmlPullParser, false).trim();
                        if (trim.length() > 0 && (str8 == null || name.equals("creator"))) {
                            str8 = trim;
                        }
                    }
                }
            }
        }
        Article article = new Article();
        String str16 = str7 != null ? str7 : (str6 == null || str6.length() <= 0) ? attributeValue : str6;
        if (str16 != null) {
            str16 = FeedFetcher.resolve(str, str16.trim());
        }
        if ((str16 == null || str16.length() == 0) && str5 != null && str5.startsWith("http")) {
            str16 = str5;
        }
        article.link = str16;
        if (str12 != null && str12.trim().length() > 0) {
            str13 = str12;
        } else if (str13 == null || str13.trim().length() <= 0) {
            str13 = str11;
        }
        if (str11 == null || str11.trim().length() <= 0) {
            str11 = str13;
        }
        article.title = decode(str4);
        if (article.title.length() == 0) {
            String plain = plain(str11, 120);
            if (plain.length() <= 0) {
                plain = article.link != null ? article.link : "(untitled)";
            }
            article.title = plain;
        }
        article.summary = plain(str11, 320);
        article.content = (str13 == null || str13.length() <= 400000) ? str13 : str13.substring(0, 400000);
        article.author = str8;
        long parse = Dates.parse(str9);
        if (parse == 0) {
            parse = Dates.parse(str10);
        }
        article.published = parse;
        if (str14 != null) {
            str15 = str14;
        }
        if (str15 == null) {
            if (str13 == null) {
                str13 = str11;
            }
            str15 = firstImage(str13, article.link != null ? article.link : str);
        }
        if (str15 != null) {
            if (article.link != null) {
                str = article.link;
            }
            str2 = FeedFetcher.resolve(str, str15);
        } else {
            str2 = null;
        }
        article.image = str2;
        if (str5 != null && str5.length() > 0) {
            article.guid = str5;
        } else if (article.link != null) {
            article.guid = article.link;
        } else {
            article.guid = article.title + "|" + article.published;
        }
        return article;
    }
}
