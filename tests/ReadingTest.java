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

    private static java.util.Calendar wednesday(String clock) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.clear();
        c.set(2030, 4, 15, Integer.parseInt(clock.substring(0, 2)), Integer.parseInt(clock.substring(3)), 0);
        return c;
    }

    private static String shown(java.util.Calendar c, java.util.Calendar now) {
        return new java.text.SimpleDateFormat("MM-dd HH:mm").format(c.getTime()) + " | " + (Moments.rings(c, now) ? "alarm" : "calendar");
    }

    public static void main(String[] args) {
        // a dropped connection is worth another try; a page that isn't there, or a slow server, is not
        eq("no address found", FeedFetcher.worthAnotherTry(new java.net.UnknownHostException("a.test")), true);
        eq("connection cut", FeedFetcher.worthAnotherTry(new java.net.SocketException("reset")), true);
        eq("server busy", FeedFetcher.worthAnotherTry(new java.io.IOException("HTTP 503")), true);
        eq("not there", FeedFetcher.worthAnotherTry(new java.io.IOException("HTTP 404")), false);
        eq("slow", FeedFetcher.worthAnotherTry(new java.net.SocketTimeoutException()), false);
        eq("slow is no answer", FeedFetcher.unreached(new java.net.SocketTimeoutException()), true);
        eq("a picture that isn't one", FeedFetcher.unreached(new RuntimeException("bad image")), false);
        eq("not there is an answer", FeedFetcher.unreached(new java.io.IOException("HTTP 404")), false);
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
        // characters written by name or number in an address or a caption
        eq("numbered &", parse("<img src='/a.jpg?w=1&#038;h=2' alt='It&#8217;s &quot;on&quot;'>"), "IMG https://site.test/a.jpg?w=1&h=2");
        eq("caption", HtmlBlocks.parse("<img src='/a.jpg' alt='It&#8217;s &quot;caf&eacute;&quot; &nosuch; &#x2014;'>", null).get(0).alt, "It’s \"café\" &nosuch; —");
        eq("once only", HtmlBlocks.unescape("&amp;lt; &#0; &#99999999; & &amp"), "&lt; &#0; &#99999999; & &amp");
        eq("link", parse("<p><a href=\"/a?x=1&copy=2&amp;y=3\">go</a></p>"), "P <a href=\"https://site.test/a?x=1&amp;copy=2&amp;y=3\">go</a>");
        String linked = HtmlBlocks.toHtml(HtmlBlocks.parse("<p><a href=\"/a?x=1&amp;y=2\">go</a></p>", "https://site.test/"));
        eq("link kept and read again", HtmlBlocks.toHtml(HtmlBlocks.parse(linked, null)), linked);
        eq("cover", ArticleExtractor.meta("<meta property=og:image content='https://a.test/p.jpg?a=1&#038;b=2'>", "og:image"), "https://a.test/p.jpg?a=1&b=2");
        // a very long page keeps its text, as text
        StringBuilder many = new StringBuilder();
        for (int i = 0; i < 1200; i++) many.append("<p>Line <b>").append(i).append("</b></p>").append(i == 900 ? "<img src='/end.jpg'>" : "");
        List<HtmlBlocks.Block> got = HtmlBlocks.parse(many.toString(), "https://site.test/");
        StringBuilder all = new StringBuilder();
        boolean picture = false, raw = false;
        for (HtmlBlocks.Block b : got) {
            if (b.type == HtmlBlocks.IMG) picture = true;
            else all.append(b.html).append(' ');
            raw |= b.html != null && b.html.contains("<p>");
        }
        eq("long page ends", all.toString().contains("Line <b>1199</b>"), true);
        eq("long page picture", picture, true);
        eq("long page raw", raw, false);
        eq("long page blocks", got.size() < 520, true);
        for (int i = 0; i < 5000; i++) many.append("<h2>H").append(i).append("</h2>");
        eq("endless page stops", HtmlBlocks.parse(many.toString(), null).size() <= 3002, true);
        // a page inside one form, and an ordinary one with a search form
        String text = "A paragraph of the page. ".repeat(20);
        eq("page in a form", ArticleExtractor.withoutJunk("<form id=f><nav>menu</nav><p>" + text + "</p></form>"), "<p>" + text + "</p>");
        eq("search form", ArticleExtractor.withoutJunk("<form>search</form><p>" + text + "</p>"), "<p>" + text + "</p>");
        eq("form beside a script", ArticleExtractor.withoutJunk("<script>" + text + text + "</script><form><p>" + text + "</p></form>").endsWith("<p>" + text + "</p>"), true);
        eq("only a form", ArticleExtractor.withoutJunk("<p>Hi</p><form>search</form>"), "<p>Hi</p>");
        // sums and units
        String[][] sums = {{"12345678901.5+1", "12345678902.5"}, {"1234567890.12+1", "1234567891.12"}, {"10/3", "3.333333333"}, {"0.1+0.2", "0.3"}, {"2/3", "0.6666666667"},
                {"0.1+0.2-0.3", "0"}, {"sin(180)", "0"}, {"100000/3", "33333.33333"}, {"1/4000000000", "0.00000000025"}, {"2^40", "1099511627776"}};
        for (String[] s : sums) eq("sum " + s[0], Calc.eval(s[0]), s[1]);
        eq("tiny", Commands.num(0.000001), "0.000001");
        eq("small", Commands.num(0.0123), "0.0123");
        eq("nothing", Commands.num(0), "0");
        eq("large", Commands.num(1609.344), "1,609");
        eq("typed", Commands.typed(1234.5) + " " + Commands.typed(5) + " " + Commands.typed(98.6) + " " + Commands.typed(-40), "1,234.5 5 98.6 -40");
        // the evenings before
        eq("Christmas Eve", new java.text.SimpleDateFormat("MM-dd").format(Commands.parseDay("christmas eve").getTime()), "12-24");
        for (String s : new String[]{"new year's eve", "new years eve", "New Year’s Eve"}) eq(s, new java.text.SimpleDateFormat("MM-dd").format(Commands.parseDay(s).getTime()), "12-31");
        eq("Christmas", new java.text.SimpleDateFormat("MM-dd").format(Commands.parseDay("christmas").getTime()), "12-25");
        // dates typed with a year
        String[][] dates = {{"dec 25 2027", "2027-12-25"}, {"Dec. 25, 2027", "2027-12-25"}, {"25th december 2027", "2027-12-25"}, {"12/25/2027", "2027-12-25"},
                {"12/25/27", "2027-12-25"}, {"2027-12-25", "2027-12-25"}, {"christmas 2027", "2027-12-25"}, {"new year's eve 2030", "2030-12-31"},
                {"halloween, 2029", "2029-10-31"}, {"feb 29 2028", "2028-02-29"}, {"jul 4 1976", "1976-07-04"},
                {"feb 29 2027", null}, {"13/1/2027", null}, {"12/25/202", null}, {"dec 25 0001", null}, {"room 5 2027", null}};
        for (String[] d : dates) {
            java.util.Calendar day = Commands.parseDay(d[0]);
            eq(d[0], day == null ? null : new java.text.SimpleDateFormat("yyyy-MM-dd").format(day.getTime()), d[1]);
        }
        // lengths of time in words
        Object[][] spans = {{"an hour", 3600}, {"half an hour", 1800}, {"half hour", 1800}, {"a half hour", 1800}, {"a minute", 60}, {"an hour and a half", 5400}, {"2 and a half hours", 9000},
                {"an hour and 15 minutes", 4500}, {"1 hour and 30 minutes", 5400}, {"a 10 minute", 600}, {"hour", 3600}, {"10", 600}, {"1h 30m", 5400}, {"a", -1}, {"an oven", -1}, {"the hour", -1}, {"half", -1}};
        for (Object[] s : spans) eq("length " + s[0], Commands.duration((String) s[0]), s[1]);
        // when a reminder or alarm is for; 2030-05-15 is a Wednesday
        String[][] whens = {
                {"10:00", "to call mom tomorrow at 6pm", "call mom | 05-16 18:00 | calendar"}, {"20:00", "to call mom tomorrow at 6pm", "call mom | 05-16 18:00 | alarm"},
                {"20:00", "to call mom tomorrow at 9", "call mom | 05-16 09:00 | alarm"}, {"10:00", "to call mom at 6pm tomorrow", "call mom | 05-16 18:00 | calendar"},
                {"10:00", "tomorrow at 9 to call mom", "call mom | 05-16 09:00 | alarm"}, {"10:00", "tomorrow morning at 7 to run", "run | 05-16 07:00 | alarm"},
                {"10:00", "at 6 to call mom", "call mom | 6"}, {"10:00", "to call mom at 6", "call mom | 6"}, {"10:00", "to stop by the store at 5", "stop by the store | 5"},
                {"10:00", "to read the tuesday report at 6", "read the tuesday report | 6"}, {"10:00", "to call mom tomorrow about dinner at 6", "call mom tomorrow about dinner | 05-16 18:00 | calendar"},
                {"10:00", "to take out the trash tonight at 8", "take out the trash | 05-15 20:00 | alarm"}, {"10:00", "to stretch today at 9", "stretch | 05-15 21:00 | alarm"},
                {"21:00", "to stretch tonight at 8", null}, {"10:00", "to pay rent next friday at 5", null}, {"10:00", "to buy milk", null}, {"10:00", "to buy milk at the store", null},
                {"10:00", "to buy size 10 at noon", "buy size 10 | noon"}};
        for (String[] w : whens) {
            java.util.Calendar now = wednesday(w[0]);
            Moments.Reminder rm = Moments.reminder(w[1], now);
            eq("remind me " + w[1], rm == null ? null : rm.what + " | " + (rm.at == null ? rm.time : shown(rm.at, now)), w[2]);
        }
        String[][] alarms = {{"10:00", "7 tomorrow", "05-16 07:00 | alarm"}, {"10:00", "tomorrow at 7:30", "05-16 07:30 | alarm"}, {"05:00", "7 tomorrow", "05-16 07:00 | calendar"},
                {"23:30", "tomorrow at 6 in the morning", "05-16 06:00 | alarm"}, {"10:00", "7pm tomorrow", "05-16 19:00 | calendar"}, {"10:00", "18:30 today", "05-15 18:30 | alarm"}, {"10:00", "7", null}};
        for (String[] w : alarms) {
            java.util.Calendar now = wednesday(w[0]), c = Moments.alarm(w[1], now);
            eq("alarm " + w[1], c == null ? null : shown(c, now), w[2]);
        }
        eq("noon", java.util.Arrays.toString(Commands.time("noon")), "[12, 0]");
        eq("morning", java.util.Arrays.toString(Commands.time("7 in the morning")), "[7, 0]");
        eq("evening", java.util.Arrays.toString(Commands.time("7:15 in the evening")), "[19, 15]");
        eq("midnight", java.util.Arrays.toString(Commands.time("12 at night")), "[0, 0]");
        eq("o'clock", java.util.Arrays.toString(Commands.time("6 o'clock pm")), "[18, 0]");
        // a setting by its name, and the number that suits a call or a text
        for (String s : new String[]{"wi-fi", "Bluetooth", "location ", "wi\u2011fi"}) eq("setting " + s, SettingsIndex.named(s) != null, true);
        eq("not a setting", SettingsIndex.named("blue"), null);
        eq("text the mobile", SearchView.suits(2, false, false, true) > SearchView.suits(1, true, true, true), true);
        eq("call the default", SearchView.suits(1, true, true, false) > SearchView.suits(2, false, false, false), true);
        eq("call the mobile", SearchView.suits(2, false, false, false) > SearchView.suits(3, false, false, false), true);
        eq("not the fax", SearchView.suits(4, true, true, false) < SearchView.suits(7, false, false, false), true);
        // a line added to a note
        String[][] notes = {{"", "milk", "milk"}, {"☐ eggs", "milk", "☐ eggs\n☐ milk"}, {"☐ eggs\n☐ ", "milk", "☐ eggs\n☐ milk"}, {"• a\n•", "b", "• a\n• b"}, {"☐ ", "milk", "☐ milk"},
                {"plain\n\n", "more", "plain\nmore"}, {"\nkeeps its gap", "x", "\nkeeps its gap\nx"}};
        for (String[] n : notes) eq("added to " + n[0].replace('\n', '/'), NoteText.added(n[0], n[1], false, false), n[2]);
        eq("added on top", NoteText.added("☐ \n☐ eggs", "milk", false, true), "☐ milk\n☐ eggs");
        eq("added on top of text", NoteText.added("a\nb", "c", false, true), "c\na\nb");
        eq("blank first line", NoteText.added("\na", "c", false, true), "c\n\na");
        eq("its own marker", NoteText.added("• a\n• ", "☐ b", true, false), "• a\n☐ b");
        System.out.println(bad == 0 ? "▸ Reading: " + run + " checks passed" : "✗ Reading: " + bad + " of " + run + " failed");
        if (bad > 0) System.exit(1);
    }
}
