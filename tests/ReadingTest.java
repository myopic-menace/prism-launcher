package app.personal.launcher;

import java.util.List;

/** The text rules behind the reader, saved links and typed commands. Nothing here needs a phone. Run by app/build.sh. */
public final class ReadingTest {
    private static int run, bad;

    private static void eq(String what, Object got, Object want) {
        run++;
        if (want == null ? got == null : want.equals(got)) return;
        bad++;
        System.out.println("✗ " + what + "\n    got  " + got + "\n    want " + want);
    }

    /** Each block as type, marker and text (or address), one after another. */
    private static String blocks(List<HtmlBlocks.Block> l) {
        String[] names = {"P", "H", "IMG", "QUOTE", "LI", "CODE", "HR"};
        StringBuilder b = new StringBuilder();
        for (HtmlBlocks.Block k : l) {
            if (b.length() > 0) b.append(" | ");
            b.append(names[k.type]);
            if (k.type == HtmlBlocks.H) b.append(k.level);
            if (k.type == HtmlBlocks.LI || k.type == HtmlBlocks.QUOTE) b.append(k.depth);
            if (k.marker != null) b.append('[').append(k.marker).append(']');
            if (k.url != null) b.append(' ').append(k.url);
            if (k.html != null) b.append(' ').append(k.html);
        }
        return b.toString();
    }

    private static String parse(String html) {
        return blocks(HtmlBlocks.parse(html, "https://site.test/post/"));
    }

    public static void main(String[] args) {
        // pictures: only real trackers are left out
        for (String s : new String[]{"https://a.test/google-pixel-10-review.jpg", "https://a.test/pixel/10/hero.jpg", "https://a.test/best-fitness-tracker.png",
                "https://a.test/pixelfed.webp", "https://a.test/i.jpg?crop=1x1"}) {
            eq("shown " + s, parse("<img src='" + s + "'>"), "IMG " + s);
            eq("thumbnail " + s, FeedParser.firstImage("<p>x<img src=\"" + s + "\">", null), s);
        }
        for (String s : new String[]{"https://a.test/pixel.gif", "https://a.test/t/pixel?id=3", "https://a.test/tracking-pixel.png", "https://a.test/1x1.gif",
                "https://a.test/tracker.php?u=2", "https://a.test/logo.svg?v=2", "data:image/gif;base64,R0"}) {
            eq("hidden " + s, parse("<img src='" + s + "'>"), "");
            eq("no thumbnail " + s, FeedParser.firstImage("<img src=\"" + s + "\">", null), null);
        }
        eq("lazy thumbnail", FeedParser.firstImage("<img src='data:image/gif;base64,R0' data-src='https://a.test/b.jpg?x=1&amp;y=2'>", null), "https://a.test/b.jpg?x=1&y=2");
        // srcset: commas inside an address
        eq("commas in srcset", parse("<img srcset=\"https://cdn.test/w_424,c_limit,f_auto/a.jpg 424w, https://cdn.test/w_848,c_limit,f_auto/a.jpg 848w\" src=\"https://cdn.test/s.jpg\">"),
                "IMG https://cdn.test/w_848,c_limit,f_auto/a.jpg");
        eq("plain srcset", parse("<img srcset='/a.jpg 1x,/b.jpg 2x'>"), "IMG https://site.test/b.jpg");
        eq("srcset without sizes", parse("<img srcset='/a.jpg, /b.jpg 2x'>"), "IMG https://site.test/b.jpg");
        eq("srcset of one", parse("<img srcset='/a.jpg'>"), "IMG https://site.test/a.jpg");
        eq("placeholder srcset", parse("<img srcset='data:image/gif;base64,R0' src='/a.jpg'>"), "IMG https://site.test/a.jpg");
        // lists: one number or dot per item
        eq("item of two paragraphs", parse("<ol><li><p>One</p><p>more</p></li><li>Two</li></ol>"), "LI1[1.] One | LI1[] more | LI1[2.] Two");
        eq("list that starts at 4", parse("<ol start=4><li>Four</li><li value='9'>Nine</li><li>Ten</li></ol>"), "LI1[4.] Four | LI1[9.] Nine | LI1[10.] Ten");
        eq("list in a list", parse("<ul><li>A<ul><li>B</li></ul></li><li>C</li></ul>"), "LI1[•] A | LI2[•] B | LI1[•] C");
        // what is stored of a page reads back the same
        String page = "<h2>Head</h2><p>Some <b>bold</b> <a href='/x?a=1&amp;b=2'>link</a> &amp; more</p><img src='/a.jpg?q=1&amp;r=2' alt='He said &quot;hi&quot;'>"
                + "<blockquote>Said</blockquote><ol><li>One</li><li>Two</li></ol><ul><li>A<ol><li>B</li></ol></li></ul><pre>if (a) {\n    b &lt; c;\n}</pre><hr><p>End</p>";
        List<HtmlBlocks.Block> once = HtmlBlocks.parse(page, "https://site.test/post/");
        eq("stored and read back", blocks(HtmlBlocks.parse(HtmlBlocks.toHtml(once), null)), blocks(once));
        // what a page says about itself
        String head = "<meta charset=utf-8><meta property=\"og:title\" content=\"It's a \u201ctest\u201d > all\"><meta content='By \"Al\"' name='author'><meta property=og:image content=https://a.test/p.jpg>";
        eq("title with an apostrophe", ArticleExtractor.meta(head, "og:title"), "It's a \u201ctest\u201d > all");
        eq("content before name", ArticleExtractor.meta(head, "author"), "By \"Al\"");
        eq("no quotes", ArticleExtractor.meta(head, "og:image"), "https://a.test/p.jpg");
        eq("missing", ArticleExtractor.meta(head, "og:description"), null);
        eq("feed link without quotes", FeedFetcher.findAlternates("<link rel=alternate type=application/rss+xml href=/feed.xml><link rel=\"alternate\" type=\"application/atom+xml\" href=\"/a?x=1&amp;y=2\">",
                "https://site.test/").toString(), "[https://site.test/feed.xml, https://site.test/a?x=1&y=2]");
        FeedFetcher.Response r = new FeedFetcher.Response();
        r.contentType = "text/html; charset=\"iso-8859-1\"";
        eq("quoted charset", FeedFetcher.charsetOf(r).name(), "ISO-8859-1");
        // links in shared text
        eq("brackets of its own", Util.firstLink("See https://en.wikipedia.org/wiki/Mercury_(planet)"), "https://en.wikipedia.org/wiki/Mercury_(planet)");
        eq("in brackets", Util.firstLink("Good one (https://a.test/b)."), "https://a.test/b");
        eq("both", Util.firstLink("(see https://a.test/B_(c))."), "https://a.test/B_(c)");
        eq("end of a sentence", Util.firstLink("Read https://a.test/b?c=1, then"), "https://a.test/b?c=1");
        eq("apostrophe", Util.firstLink("'https://a.test/Rubik's_Cube'"), "https://a.test/Rubik's_Cube");
        eq("none", Util.firstLink("no link"), null);
        // typed addresses
        for (String s : new String[]{"example.com", "example.com/v1.2", "a.test/x?y=1.25", "en.wikipedia.org/wiki/St._Louis", "example.com:8080", "example.com:8080/a", "Https://a.test",
                "medium.com/@name/post", "example.com/", "sub.example.co.uk"}) eq("address " + s, Util.looksLikeUrl(s), true);
        for (String s : new String[]{"3.14", "hello", "me@mail.com", "e.g.", "one two.com", "1.5/2.5", "12:30", "what.is?", ".com", "v1.2"}) eq("not an address " + s, Util.looksLikeUrl(s), false);
        eq("capital scheme", Util.ensureScheme("Https://A.test/B"), "https://A.test/B");
        eq("no scheme", Util.ensureScheme(" a.test"), "https://a.test");
        // phone numbers
        String[][] numbers = {{"555 123 4567 on my way", "555 123 4567"}, {"(555) 123-4567 hi", "(555) 123-4567"}, {"5551234567 5 pm works", "5551234567"}, {"+1 555 123 4567", "+1 555 123 4567"},
                {"+44 7700 900123 hello", "+44 7700 900123"}, {"555-1234 hi", "555-1234"}, {"555 1234 hi", "555 1234"}, {"911", "911"}, {"mom hi", null}, {"5 people", null}, {"3 days", null}};
        for (String[] n : numbers) eq("number in " + n[0], Commands.leadingNumber(n[0]), n[1]);
        for (String s : new String[]{"1-555-123-4567", "+1 555-123-4567", "555-123-4567", "2026-12-13"}) eq("not a sum " + s, Calc.eval(s), null);
        eq("a sum", Calc.eval("1500-250-30") != null, true);
        System.out.println(bad == 0 ? "▸ Reading: " + run + " checks passed" : "✗ Reading: " + bad + " of " + run + " failed");
        if (bad > 0) System.exit(1);
    }
}
