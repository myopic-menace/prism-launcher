package app.personal.launcher;

import android.util.Xml;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import org.xmlpull.v1.XmlPullParser;

/* loaded from: classes.dex */
public final class Opml {

    public static final class Entry {
        public String category;
        public String htmlUrl;
        public String title;
        public String xmlUrl;
    }

    private Opml() {
    }

    private static String attr(XmlPullParser xmlPullParser, String str) {
        for (int i = 0; i < xmlPullParser.getAttributeCount(); i++) {
            if (xmlPullParser.getAttributeName(i).toLowerCase(Locale.ROOT).equals(str)) {
                return xmlPullParser.getAttributeValue(i);
            }
        }
        return null;
    }

    private static String esc(String str) {
        return str == null ? "" : str.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    public static String export(List<Feed> list) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<opml version=\"2.0\">\n  <head>\n    <title>Prism feeds</title>\n");
        sb.append("    <dateCreated>").append(new Date().toString()).append("</dateCreated>\n");
        sb.append("  </head>\n  <body>\n");
        ArrayList<String> arrayList = new ArrayList();
        for (Feed feed : list) {
            String str = feed.category == null ? "" : feed.category;
            if (!arrayList.contains(str)) {
                arrayList.add(str);
            }
        }
        for (String str2 : arrayList) {
            boolean z = str2.length() > 0;
            if (z) {
                sb.append("    <outline text=\"").append(esc(str2)).append("\" title=\"").append(esc(str2)).append("\">\n");
            }
            for (Feed feed2 : list) {
                if ((feed2.category == null ? "" : feed2.category).equals(str2)) {
                    sb.append(z ? "      " : "    ");
                    sb.append("<outline type=\"rss\" text=\"").append(esc(feed2.displayTitle())).append("\" title=\"").append(esc(feed2.displayTitle())).append("\" xmlUrl=\"").append(esc(feed2.url)).append("\"");
                    if (feed2.siteUrl != null) {
                        sb.append(" htmlUrl=\"").append(esc(feed2.siteUrl)).append("\"");
                    }
                    sb.append("/>\n");
                }
            }
            if (z) {
                sb.append("    </outline>\n");
            }
        }
        sb.append("  </body>\n</opml>\n");
        return sb.toString();
    }

    public static List<Entry> parse(InputStream inputStream) throws Exception {
        ArrayList arrayList = new ArrayList();
        XmlPullParser newPullParser = Xml.newPullParser();
        newPullParser.setInput(inputStream, null);
        ArrayList arrayList2 = new ArrayList();
        for (int eventType = newPullParser.getEventType(); eventType != 1; eventType = newPullParser.next()) {
            if (eventType == 2 && newPullParser.getName().equalsIgnoreCase("outline")) {
                String attr = attr(newPullParser, "xmlurl");
                String attr2 = attr(newPullParser, "text");
                if (attr2 == null) {
                    attr2 = attr(newPullParser, "title");
                }
                if (attr == null || attr.trim().length() <= 0) {
                    arrayList2.add(attr2 == null ? "" : attr2.trim());
                } else {
                    Entry entry = new Entry();
                    entry.xmlUrl = attr.trim();
                    entry.title = attr2;
                    entry.htmlUrl = attr(newPullParser, "htmlurl");
                    int size = arrayList2.size() - 1;
                    while (true) {
                        if (size < 0) {
                            break;
                        }
                        if (((String) arrayList2.get(size)).length() > 0) {
                            entry.category = (String) arrayList2.get(size);
                            break;
                        }
                        size--;
                    }
                    arrayList.add(entry);
                    arrayList2.add("");
                }
            } else if (eventType == 3 && newPullParser.getName().equalsIgnoreCase("outline") && !arrayList2.isEmpty()) {
                arrayList2.remove(arrayList2.size() - 1);
            }
        }
        return arrayList;
    }
}
