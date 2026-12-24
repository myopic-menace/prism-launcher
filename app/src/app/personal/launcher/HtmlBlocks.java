package app.personal.launcher;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Converts article HTML into a flat list of renderable blocks (no Android dependencies). */
public final class HtmlBlocks {
    private HtmlBlocks() {}

    public static final int P = 0, H = 1, IMG = 2, QUOTE = 3, LI = 4, CODE = 5, HR = 6;

    public static final class Block {
        public int type;
        public int level;          // heading level
        public String html;        // inline html (a, b, i, u, tt, sup, sub, br)
        public String url, alt;    // images
        public String marker;      // list marker
        public int depth;          // quote / list nesting
    }

    /** Past this many blocks, paragraphs that follow each other share one; past the most, the rest is left out. */
    private static final int MANY = 500, MOST = 3000, LONGEST = 4000;

    private static final Pattern STRIP = Pattern.compile("<(script|style|noscript|svg|template|head)\\b.*?</\\1>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern TOKEN = Pattern.compile("<!--.*?-->|<(/?)([a-zA-Z][a-zA-Z0-9]*)\\b([^>]*)>", Pattern.DOTALL);

    /** Compiled once per attribute name (only a handful are ever asked for). */
    private static final java.util.Map<String, Pattern> ATTRS = new java.util.concurrent.ConcurrentHashMap<String, Pattern>();
    private static final Pattern YOUTUBE = Pattern.compile("youtube(?:-nocookie)?\\.com/embed/([\\w-]{6,})");

    /** The value of an attribute, quoted either way or not at all; null if it isn't there. */
    static String attr(String attrs, String name) {
        Pattern p = ATTRS.get(name);
        if (p == null) {
            p = Pattern.compile("(?:^|\\s)" + name + "\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))", Pattern.CASE_INSENSITIVE);
            ATTRS.put(name, p);
        }
        Matcher m = p.matcher(attrs);
        if (!m.find()) return null;
        String v = m.group(1) != null ? m.group(1) : (m.group(2) != null ? m.group(2) : m.group(3));
        return v == null ? null : unescape(v).trim();
    }

    private static final Pattern ENTITY = Pattern.compile("&(?:#(\\d{1,7})|#[xX]([0-9a-fA-F]{1,6})|([a-zA-Z][a-zA-Z0-9]*));");

    /** Characters written as "&amp;amp;", "&amp;#038;" or "&amp;rsquo;", as themselves; anything unknown stays as it is. */
    static String unescape(String v) {
        if (v.indexOf('&') < 0) return v;
        Matcher m = ENTITY.matcher(v);
        StringBuffer sb = new StringBuffer(v.length());
        while (m.find()) {
            String c = null;
            if (m.group(3) != null) {
                c = HtmlNames.character(m.group(3));
            } else {
                int n = m.group(1) != null ? Integer.parseInt(m.group(1)) : Integer.parseInt(m.group(2), 16);
                if (n > 0 && Character.isValidCodePoint(n)) c = new String(Character.toChars(n));
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(c == null ? m.group() : c));
        }
        return m.appendTail(sb).toString();
    }

    private static String bestSrcset(String srcset) {
        String best = null;
        float bestW = -1;
        // an address can hold commas of its own (Substack's do): one ends it only when a space follows,
        // or after the size
        Matcher m = SRCSET.matcher(srcset);
        while (m.find()) {
            String url = m.group(1);
            float w = 1;
            if (url.endsWith(",")) {
                url = url.replaceAll(",+$", "");
                m.region(m.end(1), srcset.length());
            } else if (m.group(2) != null) {
                try {
                    w = Float.parseFloat(m.group(2).trim().replaceAll("[^0-9.]", ""));
                } catch (Exception ignored) {
                }
            }
            if (url.length() > 0 && w > bestW) {
                bestW = w;
                best = url;
            }
        }
        return best;
    }

    private static final Pattern SRCSET = Pattern.compile("([^\\s,]\\S*)(\\s+[^\\s,]+)?");
    private static final Pattern TRACKER_FILE = Pattern.compile(
            "(?:(?:tracking|track|spacer|blank|clear|transparent|open|email)[-_]?)?(?:pixel|tracker|beacon)s?(?:\\.(?:gif|png|php|aspx?))?");

    /** An image nobody is meant to see (one that counts readers), or one Prism can't show. */
    static boolean unwanted(String src) {
        String low = src.toLowerCase(Locale.ROOT);
        if (low.length() == 0 || low.startsWith("data:") || low.contains("/emoji/") || low.contains("feedburner.com/~")) return true;
        int q = low.indexOf('?');
        String path = q >= 0 ? low.substring(0, q) : low;
        if (path.endsWith(".svg") || path.endsWith("1x1.gif") || path.endsWith("1x1.png")) return true;
        // by the name of the file itself: a photo of a Pixel phone or a fitness tracker is a photo
        return TRACKER_FILE.matcher(path.substring(path.lastIndexOf('/') + 1)).matches();
    }

    public static List<Block> parse(String html, String base) {
        List<Block> out = new ArrayList<Block>();
        if (html == null) return out;
        html = STRIP.matcher(html).replaceAll("");
        StringBuilder buf = new StringBuilder();
        int headLevel = 0, quoteDepth = 0;
        boolean inPre = false, inLi = false;
        List<int[]> lists = new ArrayList<int[]>();
        // what stands before the item's next line of text: only its first line has the number or the dot
        String[] liMarker = {null};
        Matcher m = TOKEN.matcher(html);
        int last = 0;
        while (m.find()) {
            String text = html.substring(last, m.start());
            last = m.end();
            if (text.length() > 0) buf.append(text);
            if (m.group(2) == null) continue; // comment
            boolean close = m.group(1).length() > 0;
            String tag = m.group(2).toLowerCase(Locale.ROOT);
            String attrs = m.group(3) == null ? "" : m.group(3);

            // inside <pre>, inline formatting tags are dropped so the code keeps its layout
            if (inPre && isInlineTag(tag)) continue;
            if (tag.equals("a")) {
                if (close) buf.append("</a>");
                else {
                    String href = attr(attrs, "href");
                    if (href != null && !href.toLowerCase(Locale.ROOT).startsWith("javascript:")
                            && !href.startsWith("#")) {
                        buf.append("<a href=\"").append(link(base, href)).append("\">");
                    } else {
                        buf.append("<a>");
                    }
                }
            } else if (tag.equals("b") || tag.equals("strong")) {
                buf.append(close ? "</b>" : "<b>");
            } else if (tag.equals("i") || tag.equals("em") || tag.equals("cite") || tag.equals("dfn")) {
                buf.append(close ? "</i>" : "<i>");
            } else if (tag.equals("u") || tag.equals("ins")) {
                buf.append(close ? "</u>" : "<u>");
            } else if (tag.equals("code") || tag.equals("tt") || tag.equals("kbd") || tag.equals("samp")) {
                buf.append(close ? "</tt>" : "<tt>");
            } else if (tag.equals("sup") || tag.equals("sub")) {
                buf.append(close ? "</" + tag + ">" : "<" + tag + ">");
            } else if (tag.equals("br")) {
                buf.append(inPre ? "\n" : "<br>");
            } else if (tag.equals("img")) {
                flush(out, buf, headLevel, quoteDepth, inPre, inLi, liMarker, lists.size());
                if (close) continue;
                String src = attr(attrs, "data-src");
                if (src == null) src = attr(attrs, "data-lazy-src");
                if (src == null) src = attr(attrs, "data-original");
                String srcset = attr(attrs, "srcset");
                if (src == null && srcset != null) src = bestSrcset(srcset);
                if (src == null || src.startsWith("data:")) src = attr(attrs, "src");
                if (src == null || unwanted(src)) continue;
                String w = attr(attrs, "width"), h = attr(attrs, "height");
                if (isTiny(w) || isTiny(h)) continue;
                Block b = new Block();
                b.type = IMG;
                b.url = FeedFetcher.resolve(base, src);
                b.alt = attr(attrs, "alt");
                if (!out.isEmpty()) {
                    Block prev = out.get(out.size() - 1);
                    if (prev.type == IMG && b.url.equals(prev.url)) continue;
                }
                out.add(b);
            } else if (tag.equals("iframe")) {
                flush(out, buf, headLevel, quoteDepth, inPre, inLi, liMarker, lists.size());
                if (close) continue;
                String src = attr(attrs, "src");
                if (src == null) src = attr(attrs, "data-src");
                if (src == null) continue;
                src = FeedFetcher.resolve(base, src);
                Block b = new Block();
                b.type = P;
                Matcher yt = YOUTUBE.matcher(src);
                if (yt.find()) {
                    b.html = "<a href=\"https://www.youtube.com/watch?v=" + yt.group(1) + "\">\u25B6 Watch on YouTube</a>";
                } else {
                    b.html = "<a href=\"" + link(null, src) + "\">Open embedded content</a>";
                }
                out.add(b);
            } else if (tag.equals("hr")) {
                flush(out, buf, headLevel, quoteDepth, inPre, inLi, liMarker, lists.size());
                Block b = new Block();
                b.type = HR;
                out.add(b);
            } else if (tag.length() == 2 && tag.charAt(0) == 'h' && Character.isDigit(tag.charAt(1))) {
                flush(out, buf, headLevel, quoteDepth, inPre, inLi, liMarker, lists.size());
                headLevel = close ? 0 : (tag.charAt(1) - '0');
            } else if (tag.equals("blockquote")) {
                flush(out, buf, headLevel, quoteDepth, inPre, inLi, liMarker, lists.size());
                quoteDepth = Math.max(0, quoteDepth + (close ? -1 : 1));
            } else if (tag.equals("pre")) {
                flush(out, buf, headLevel, quoteDepth, inPre, inLi, liMarker, lists.size());
                inPre = !close;
            } else if (tag.equals("ul") || tag.equals("ol")) {
                flush(out, buf, headLevel, quoteDepth, inPre, inLi, liMarker, lists.size());
                if (close) {
                    if (!lists.isEmpty()) lists.remove(lists.size() - 1);
                } else {
                    lists.add(new int[]{tag.equals("ol") ? 1 : 0, number(attr(attrs, "start"), 1) - 1});
                }
            } else if (tag.equals("li")) {
                flush(out, buf, headLevel, quoteDepth, inPre, inLi, liMarker, lists.size());
                if (close) {
                    inLi = false;
                } else {
                    inLi = true;
                    if (!lists.isEmpty()) {
                        int[] l = lists.get(lists.size() - 1);
                        if (l[0] == 1) {
                            l[1] = number(attr(attrs, "value"), l[1] + 1);
                            liMarker[0] = l[1] + ".";
                        } else {
                            liMarker[0] = "\u2022";
                        }
                    } else {
                        liMarker[0] = "\u2022";
                    }
                }
            } else if (isBlockTag(tag)) {
                flush(out, buf, headLevel, quoteDepth, inPre, inLi, liMarker, lists.size());
            }
            // unknown / presentational tags are dropped
            if (out.size() > MOST) {
                last = html.length();
                buf.setLength(0);
                break;
            }
        }
        if (last < html.length()) buf.append(html.substring(last));
        flush(out, buf, headLevel, quoteDepth, inPre, inLi, liMarker, lists.size());
        return out;
    }

    /** An address ready to stand in an href. */
    private static String link(String base, String href) {
        return (base == null ? href : FeedFetcher.resolve(base, href)).replace("&", "&amp;").replace("\"", "%22").replace("<", "%3C").replace(">", "%3E");
    }

    private static int number(String v, int otherwise) {
        try {
            return v == null ? otherwise : Integer.parseInt(v);
        } catch (Exception e) {
            return otherwise;
        }
    }

    /** Blocks written out as HTML again, so that {@link #parse} gives the same ones back. */
    static String toHtml(List<Block> in) {
        StringBuilder sb = new StringBuilder();
        for (Block b : in) {
            switch (b.type) {
                case H:
                    sb.append("<h").append(b.level).append('>').append(b.html).append("</h").append(b.level).append('>');
                    break;
                case IMG:
                    sb.append("<img src=\"").append(quoted(b.url)).append('"');
                    if (b.alt != null) sb.append(" alt=\"").append(quoted(b.alt)).append('"');
                    sb.append('>');
                    break;
                case QUOTE:
                    wrap(sb, "blockquote", b.depth, b.html);
                    break;
                case LI:
                    if (b.marker == null || b.marker.length() == 0) {
                        sb.append("<p>").append(b.html).append("</p>");
                    } else if (b.marker.endsWith(".")) {
                        String n = b.marker.substring(0, b.marker.length() - 1);
                        wrap(sb, "ul", b.depth - 1, "<ol start=\"" + n + "\"><li>" + b.html + "</li></ol>");
                    } else {
                        wrap(sb, "ul", b.depth, "<li>" + b.html + "</li>");
                    }
                    break;
                case CODE:
                    sb.append("<pre>").append(b.html).append("</pre>");
                    break;
                case HR:
                    sb.append("<hr>");
                    break;
                default:
                    sb.append("<p>").append(b.html).append("</p>");
            }
        }
        return sb.toString();
    }

    private static void wrap(StringBuilder sb, String tag, int times, String html) {
        for (int i = 0; i < times; i++) sb.append('<').append(tag).append('>');
        sb.append(html);
        for (int i = 0; i < times; i++) sb.append("</").append(tag).append('>');
    }

    private static String quoted(String v) {
        return v.replace("&", "&amp;").replace("\"", "&quot;").replace(">", "&gt;");
    }

    private static boolean isTiny(String v) {
        if (v == null) return false;
        try {
            return Integer.parseInt(v.replaceAll("[^0-9]", "")) <= 2;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isBlockTag(String t) {
        return t.equals("p") || t.equals("div") || t.equals("section") || t.equals("article") || t.equals("main")
                || t.equals("header") || t.equals("footer") || t.equals("aside") || t.equals("nav")
                || t.equals("table") || t.equals("tr") || t.equals("td") || t.equals("th") || t.equals("thead")
                || t.equals("tbody") || t.equals("figure") || t.equals("figcaption") || t.equals("details")
                || t.equals("summary") || t.equals("dd") || t.equals("dt") || t.equals("dl") || t.equals("address")
                || t.equals("form") || t.equals("fieldset");
    }

    private static boolean isInlineTag(String t) {
        return t.equals("a") || t.equals("b") || t.equals("strong") || t.equals("i") || t.equals("em")
                || t.equals("cite") || t.equals("dfn") || t.equals("u") || t.equals("ins") || t.equals("code")
                || t.equals("tt") || t.equals("kbd") || t.equals("samp") || t.equals("sup") || t.equals("sub");
    }

    private static void flush(List<Block> out, StringBuilder buf, int headLevel, int quoteDepth, boolean inPre,
                              boolean inLi, String[] liMarker, int listDepth) {
        String text = buf.toString();
        buf.setLength(0);
        if (!inPre) {
            text = text.replaceAll("[\\s\\u00a0]+", " ").trim();
            while (text.startsWith("<br>")) text = text.substring(4).trim();
            while (text.endsWith("<br>")) text = text.substring(0, text.length() - 4).trim();
        } else {
            // entities stay as they are; leading spaces and tabs keep their indentation
            String raw = text.replace("\r", "").replace("<", "&lt;").replace("\t", "    ").replaceAll("^\\n+|\\n+$", "");
            StringBuilder sb = new StringBuilder(raw.length() + 32);
            String[] lines = raw.split("\n", -1);
            for (int i = 0; i < lines.length; i++) {
                if (i > 0) sb.append("<br>");
                String ln = lines[i];
                int k = 0;
                while (k < ln.length() && ln.charAt(k) == ' ') {
                    sb.append("&nbsp;");
                    k++;
                }
                sb.append(ln.substring(k).replace("  ", "&nbsp; "));
            }
            text = sb.toString();
        }
        String visible = text.replaceAll("<[^>]+>", "").replace("&nbsp;", " ").trim();
        if (visible.length() == 0) return;
        Block b = new Block();
        b.html = text;
        if (headLevel > 0) {
            b.type = H;
            b.level = headLevel;
        } else if (inPre) {
            b.type = CODE;
        } else if (quoteDepth > 0) {
            b.type = QUOTE;
            b.depth = quoteDepth;
        } else if (inLi) {
            b.type = LI;
            b.marker = liMarker[0];
            liMarker[0] = "";
            b.depth = listDepth;
        } else {
            b.type = P;
            Block prev = out.size() > MANY ? out.get(out.size() - 1) : null;
            if (prev != null && prev.type == P && prev.html.length() < LONGEST) {
                prev.html += "<br><br>" + b.html;
                return;
            }
        }
        out.add(b);
    }

    /** For pages without a clear article container: keep headings, images and substantial paragraphs. */
    public static List<Block> filterLoose(List<Block> in) {
        List<Block> out = new ArrayList<Block>();
        boolean seenBody = false;
        for (Block b : in) {
            if (b.type == P || b.type == QUOTE || b.type == LI) {
                int n = b.html.replaceAll("<[^>]+>", "").length();
                if (n >= 90) {
                    seenBody = true;
                    out.add(b);
                }
            } else if (b.type == H && b.level >= 2) {
                if (seenBody || out.isEmpty()) out.add(b);
            } else if (b.type == IMG && seenBody) {
                out.add(b);
            }
        }
        return out;
    }
}
