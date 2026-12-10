package app.personal.launcher;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/* loaded from: classes.dex */
public final class HtmlBlocks {
    public static final int CODE = 5;
    public static final int H = 1;
    public static final int HR = 6;
    public static final int IMG = 2;
    public static final int LI = 4;
    public static final int P = 0;
    public static final int QUOTE = 3;
    private static final Pattern STRIP = Pattern.compile("<(script|style|noscript|svg|template|head)\\b.*?</\\1>", 34);
    private static final Pattern TOKEN = Pattern.compile("<!--.*?-->|<(/?)([a-zA-Z][a-zA-Z0-9]*)\\b([^>]*)>", 32);
    private static final Map<String, Pattern> ATTRS = new ConcurrentHashMap();
    private static final Pattern YOUTUBE = Pattern.compile("youtube(?:-nocookie)?\\.com/embed/([\\w-]{6,})");

    public static final class Block {
        public String alt;
        public int depth;
        public String html;
        public int level;
        public String marker;
        public int type;
        public String url;
    }

    private HtmlBlocks() {
    }

    private static String attr(String str, String str2) {
        Pattern pattern = ATTRS.get(str2);
        if (pattern == null) {
            pattern = Pattern.compile("(?:^|\\s)" + str2 + "\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))", 2);
            ATTRS.put(str2, pattern);
        }
        Matcher matcher = pattern.matcher(str);
        if (!matcher.find()) {
            return null;
        }
        String group = matcher.group(1) != null ? matcher.group(1) : matcher.group(2) != null ? matcher.group(2) : matcher.group(3);
        return group == null ? null : group.replace("&amp;", "&").trim();
    }

    private static String bestSrcset(String str, String str2) {
        String str3 = null;
        float f = -1.0f;
        for (String str4 : str.split(",")) {
            String[] split = str4.trim().split("\\s+");
            if (split.length != 0 && split[0].length() != 0) {
                float f2 = 1.0f;
                if (split.length > 1) {
                    try {
                        f2 = Float.parseFloat(split[1].replaceAll("[^0-9.]", ""));
                    } catch (Exception e) {
                    }
                }
                if (f2 > f) {
                    str3 = split[0];
                    f = f2;
                }
            }
        }
        return str3;
    }

    public static List<Block> filterLoose(List<Block> list) {
        ArrayList arrayList = new ArrayList();
        boolean z = false;
        Iterator<Block> it = list.iterator();
        while (true) {
            boolean z2 = z;
            if (!it.hasNext()) {
                return arrayList;
            }
            Block next = it.next();
            if (next.type == 0 || next.type == 3 || next.type == 4) {
                if (next.html.replaceAll("<[^>]+>", "").length() >= 90) {
                    arrayList.add(next);
                    z2 = true;
                }
            } else if (next.type != 1 || next.level < 2) {
                if (next.type == 2 && z2) {
                    arrayList.add(next);
                }
            } else if (z2 || arrayList.isEmpty()) {
                arrayList.add(next);
            }
            z = z2;
        }
    }

    private static void flush(List<Block> list, StringBuilder sb, int i, int i2, boolean z, boolean z2, String str, int i3) {
        String sb2;
        String sb3 = sb.toString();
        sb.setLength(0);
        if (z) {
            String replaceAll = sb3.replace("\r", "").replace("<", "&lt;").replace("\t", "    ").replaceAll("^\\n+|\\n+$", "");
            StringBuilder sb4 = new StringBuilder(replaceAll.length() + 32);
            String[] split = replaceAll.split("\n", -1);
            for (int i4 = 0; i4 < split.length; i4++) {
                if (i4 > 0) {
                    sb4.append("<br>");
                }
                String str2 = split[i4];
                int i5 = 0;
                while (i5 < str2.length() && str2.charAt(i5) == ' ') {
                    sb4.append("&nbsp;");
                    i5++;
                }
                sb4.append(str2.substring(i5).replace("  ", "&nbsp; "));
            }
            sb2 = sb4.toString();
        } else {
            sb2 = sb3.replaceAll("[\\s\\u00a0]+", " ").trim();
            while (sb2.startsWith("<br>")) {
                sb2 = sb2.substring(4).trim();
            }
            while (sb2.endsWith("<br>")) {
                sb2 = sb2.substring(0, sb2.length() - 4).trim();
            }
        }
        if (sb2.replaceAll("<[^>]+>", "").replace("&nbsp;", " ").trim().length() == 0) {
            return;
        }
        Block block = new Block();
        block.html = sb2;
        if (i > 0) {
            block.type = 1;
            block.level = i;
        } else if (z) {
            block.type = 5;
        } else if (i2 > 0) {
            block.type = 3;
            block.depth = i2;
        } else if (z2) {
            block.type = 4;
            block.marker = str;
            block.depth = i3;
        } else {
            block.type = 0;
        }
        list.add(block);
    }

    private static boolean isBlockTag(String str) {
        return str.equals("p") || str.equals("div") || str.equals("section") || str.equals("article") || str.equals("main") || str.equals("header") || str.equals("footer") || str.equals("aside") || str.equals("nav") || str.equals("table") || str.equals("tr") || str.equals("td") || str.equals("th") || str.equals("thead") || str.equals("tbody") || str.equals("figure") || str.equals("figcaption") || str.equals("details") || str.equals("summary") || str.equals("dd") || str.equals("dt") || str.equals("dl") || str.equals("address") || str.equals("form") || str.equals("fieldset");
    }

    private static boolean isInlineTag(String str) {
        return str.equals("a") || str.equals("b") || str.equals("strong") || str.equals("i") || str.equals("em") || str.equals("cite") || str.equals("dfn") || str.equals("u") || str.equals("ins") || str.equals("code") || str.equals("tt") || str.equals("kbd") || str.equals("samp") || str.equals("sup") || str.equals("sub");
    }

    private static boolean isTiny(String str) {
        if (str == null) {
            return false;
        }
        try {
            return Integer.parseInt(str.replaceAll("[^0-9]", "")) <= 2;
        } catch (Exception e) {
            return false;
        }
    }

    /* JADX WARN: Code restructure failed: missing block: B:230:0x017e, code lost:
    
        r8 = "</tt>";
     */
    /* JADX WARN: Code restructure failed: missing block: B:244:0x0134, code lost:
    
        r8 = "</i>";
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public static java.util.List<app.personal.launcher.HtmlBlocks.Block> parse(java.lang.String r16, java.lang.String r17) {
        /*
            Method dump skipped, instructions count: 1137
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: app.personal.launcher.HtmlBlocks.parse(java.lang.String, java.lang.String):java.util.List");
    }
}
