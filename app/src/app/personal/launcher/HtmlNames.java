package app.personal.launcher;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** HTML's names for characters (&amp;nbsp;, &amp;eacute;, &amp;hellip;), for feeds that use them without declaring them. */
final class HtmlNames {
    private HtmlNames() {}

    /** U+00A0 to U+00FF, in order. */
    private static final String LATIN = "nbsp iexcl cent pound curren yen brvbar sect uml copy ordf laquo not shy reg macr "
            + "deg plusmn sup2 sup3 acute micro para middot cedil sup1 ordm raquo frac14 frac12 frac34 iquest "
            + "Agrave Aacute Acirc Atilde Auml Aring AElig Ccedil Egrave Eacute Ecirc Euml Igrave Iacute Icirc Iuml "
            + "ETH Ntilde Ograve Oacute Ocirc Otilde Ouml times Oslash Ugrave Uacute Ucirc Uuml Yacute THORN szlig "
            + "agrave aacute acirc atilde auml aring aelig ccedil egrave eacute ecirc euml igrave iacute icirc iuml "
            + "eth ntilde ograve oacute ocirc otilde ouml divide oslash ugrave uacute ucirc uuml yacute thorn yuml";

    /** The rest that feeds use, each with its character. */
    private static final String[] MORE = {
        "OElig", "\u0152", "oelig", "\u0153", "Scaron", "\u0160", "scaron", "\u0161", "Yuml", "\u0178", "fnof", "\u0192",
        "circ", "\u02C6", "tilde", "\u02DC", "ensp", "\u2002", "emsp", "\u2003", "thinsp", "\u2009", "zwnj", "\u200C",
        "zwj", "\u200D", "ndash", "\u2013", "mdash", "\u2014", "lsquo", "\u2018", "rsquo", "\u2019", "sbquo", "\u201A",
        "ldquo", "\u201C", "rdquo", "\u201D", "bdquo", "\u201E", "dagger", "\u2020", "Dagger", "\u2021", "bull", "\u2022",
        "hellip", "\u2026", "permil", "\u2030", "prime", "\u2032", "Prime", "\u2033", "lsaquo", "\u2039", "rsaquo", "\u203A",
        "euro", "\u20AC", "trade", "\u2122", "larr", "\u2190", "uarr", "\u2191", "rarr", "\u2192", "darr", "\u2193",
        "minus", "\u2212", "infin", "\u221E", "asymp", "\u2248", "ne", "\u2260", "le", "\u2264", "ge", "\u2265",
        "hearts", "\u2665",
    };

    private static java.util.Map<String, String> byName;

    /** The character with this name, or null. */
    static synchronized String character(String name) {
        if (byName == null) {
            byName = new java.util.HashMap<String, String>();
            byName.put("amp", "&");
            byName.put("lt", "<");
            byName.put("gt", ">");
            byName.put("quot", "\"");
            byName.put("apos", "'");
            String[] latin = LATIN.split(" ");
            for (int i = 0; i < latin.length; i++) byName.put(latin[i], String.valueOf((char) (0xA0 + i)));
            for (int i = 0; i < MORE.length; i += 2) byName.put(MORE[i], MORE[i + 1]);
        }
        return byName.get(name);
    }

    /** Call after setInput, with the parser's own DOCTYPE processing off. */
    static void define(XmlPullParser p) throws XmlPullParserException {
        String[] latin = LATIN.split(" ");
        for (int i = 0; i < latin.length; i++) p.defineEntityReplacementText(latin[i], String.valueOf((char) (0xA0 + i)));
        for (int i = 0; i < MORE.length; i += 2) p.defineEntityReplacementText(MORE[i], MORE[i + 1]);
    }
}
