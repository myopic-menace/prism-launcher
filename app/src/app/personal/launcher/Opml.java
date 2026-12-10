package app.personal.launcher;

import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** OPML import / export. */
public final class Opml {
    private Opml() {}

    public static final class Entry {
        public String title, xmlUrl, htmlUrl, category;
    }

    private static String attr(XmlPullParser p, String lowerName) {
        for (int i = 0; i < p.getAttributeCount(); i++) {
            if (p.getAttributeName(i).toLowerCase(Locale.ROOT).equals(lowerName)) return p.getAttributeValue(i);
        }
        return null;
    }

    public static List<Entry> parse(InputStream in) throws Exception {
        List<Entry> out = new ArrayList<Entry>();
        XmlPullParser p = Xml.newPullParser();
        p.setInput(in, null);
        // stack of category names; "" marks a feed outline or an unnamed group
        List<String> stack = new ArrayList<String>();
        int ev = p.getEventType();
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && p.getName().equalsIgnoreCase("outline")) {
                String xml = attr(p, "xmlurl");
                String text = attr(p, "text");
                if (text == null) text = attr(p, "title");
                if (xml != null && xml.trim().length() > 0) {
                    Entry e = new Entry();
                    e.xmlUrl = xml.trim();
                    e.title = text;
                    e.htmlUrl = attr(p, "htmlurl");
                    for (int i = stack.size() - 1; i >= 0; i--) {
                        if (stack.get(i).length() > 0) {
                            e.category = stack.get(i);
                            break;
                        }
                    }
                    out.add(e);
                    stack.add("");
                } else {
                    stack.add(text == null ? "" : text.trim());
                }
            } else if (ev == XmlPullParser.END_TAG && p.getName().equalsIgnoreCase("outline")) {
                if (!stack.isEmpty()) stack.remove(stack.size() - 1);
            }
            ev = p.next();
        }
        return out;
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    public static String export(List<Feed> feeds) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<opml version=\"2.0\">\n  <head>\n    <title>Prism feeds</title>\n");
        sb.append("    <dateCreated>").append(new java.util.Date().toString()).append("</dateCreated>\n");
        sb.append("  </head>\n  <body>\n");
        List<String> cats = new ArrayList<String>();
        for (Feed f : feeds) {
            String c = f.category == null ? "" : f.category;
            if (!cats.contains(c)) cats.add(c);
        }
        for (String c : cats) {
            boolean grouped = c.length() > 0;
            if (grouped) sb.append("    <outline text=\"").append(esc(c)).append("\" title=\"").append(esc(c)).append("\">\n");
            for (Feed f : feeds) {
                String fc = f.category == null ? "" : f.category;
                if (!fc.equals(c)) continue;
                sb.append(grouped ? "      " : "    ");
                sb.append("<outline type=\"rss\" text=\"").append(esc(f.displayTitle()))
                        .append("\" title=\"").append(esc(f.displayTitle()))
                        .append("\" xmlUrl=\"").append(esc(f.url)).append("\"");
                if (f.siteUrl != null) sb.append(" htmlUrl=\"").append(esc(f.siteUrl)).append("\"");
                sb.append("/>\n");
            }
            if (grouped) sb.append("    </outline>\n");
        }
        sb.append("  </body>\n</opml>\n");
        return sb.toString();
    }
}
