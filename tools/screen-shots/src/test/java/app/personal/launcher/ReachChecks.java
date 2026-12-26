package app.personal.launcher;

import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowToast;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** Files from other apps, and connections that drop: tools/screen-shots/shots.sh /tmp/out ReachChecks */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-night-xxhdpi")
public class ReachChecks {
    private static final String RSS = "<rss version='2.0'><channel><title>Found it</title><item><title>One</title><link>https://a.test/1</link></item></channel></rss>";
    /** What each address answers; the number is how many times it fails first. */
    private static final Map<String, String> PAGES = new HashMap<String, String>();
    private static final Map<String, Integer> FAILS = new HashMap<String, Integer>();
    private static final Map<String, Integer> ASKED = new HashMap<String, Integer>();

    static {
        URL.setURLStreamHandlerFactory(new java.net.URLStreamHandlerFactory() {
            @Override
            public URLStreamHandler createURLStreamHandler(String p) {
                return !p.equals("https") ? null : new URLStreamHandler() {
                    @Override
                    protected URLConnection openConnection(URL u) {
                        return new Page(u);
                    }
                };
            }
        });
    }

    private static final class Page extends HttpURLConnection {
        Page(URL u) {
            super(u);
        }

        @Override
        public void connect() {
        }

        @Override
        public void disconnect() {
        }

        @Override
        public boolean usingProxy() {
            return false;
        }

        @Override
        public int getResponseCode() throws IOException {
            String u = url.toString();
            Integer n = ASKED.get(u), f = FAILS.get(u);
            ASKED.put(u, n == null ? 1 : n + 1);
            if (f != null && (n == null ? 0 : n) < f) throw new java.net.UnknownHostException(url.getHost());
            return PAGES.containsKey(u) ? 200 : 404;
        }

        @Override
        public InputStream getInputStream() throws IOException {
            return new ByteArrayInputStream(PAGES.get(url.toString()).getBytes("UTF-8"));
        }
    }

    @Before
    public void clean() {
        PAGES.clear();
        FAILS.clear();
        ASKED.clear();
        FeedFetcher.pauseMs = 1;
    }

    /** The feed's own address drops once: it is still found. Before, this said "No feed found". */
    @Test
    public void oneDropDoesNotHideAFeed() throws Exception {
        PAGES.put("https://a.test", "<html><head><link rel='alternate' type='application/rss+xml' href='/news.rss'></head></html>");
        PAGES.put("https://a.test/news.rss", RSS);
        FAILS.put("https://a.test/news.rss", 1);
        assertEquals("Found it", FeedFetcher.discover("a.test").result.title);
    }

    @Test
    public void aFeedOutOfReachIsNotAMissingFeed() throws Exception {
        PAGES.put("https://a.test", "<html><head><link rel='alternate' type='application/rss+xml' href='/news.rss'></head></html>");
        FAILS.put("https://a.test/news.rss", 99);
        try {
            FeedFetcher.discover("a.test");
            fail();
        } catch (IOException e) {
            assertTrue(e.getMessage(), e.getMessage().startsWith("Couldn’t reach the feed"));
        }
        PAGES.put("https://b.test", "<html></html>");
        try {
            FeedFetcher.discover("b.test");
            fail();
        } catch (IOException e) {
            assertEquals("No feed found at b.test", e.getMessage());
        }
    }

    @Test
    public void whatIsNotThereIsAskedForOnce() {
        try {
            FeedFetcher.getTwice("https://a.test/none.jpg", 100);
            fail();
        } catch (IOException e) {
            assertEquals("HTTP 404", e.getMessage());
        }
        assertEquals(1, (int) ASKED.get("https://a.test/none.jpg"));
    }

    /** Whatever goes wrong with a site is told in words, never Java's. */
    @Test
    public void troubleIsToldInWords() {
        String at = "https://www.a.test/rss?x=1";
        assertEquals("Can’t find a.test. Check the address and your connection", FeedSync.friendly(new java.net.UnknownHostException("Unable to resolve host"), "a.test"));
        assertEquals("a.test took too long to answer", FeedSync.friendly(new java.net.SocketTimeoutException("timeout"), at));
        assertEquals("This page is gone from a.test (404)", FeedSync.friendly(new IOException("HTTP 404"), at));
        assertEquals("a.test has trouble of its own (503)", FeedSync.friendly(new IOException("HTTP 503"), at));
        assertEquals("No feed found at a.test", FeedSync.friendly(new IOException("No feed found at a.test"), at));
        assertEquals("a.test sent something that isn’t a feed", FeedSync.friendly(new Exception("Not a feed (<html>)"), at));
        assertEquals("The connection to a.test broke off", FeedSync.friendly(new IOException("unexpected end of stream on com.android.okhttp"), at));
        assertEquals("The connection to a.test broke off", FeedSync.friendly(new NullPointerException(), at));
    }

    private static Uri file(String name, String text) throws Exception {
        Uri u = Uri.parse("content://files.test/doc/" + name);
        Shadows.shadowOf(LauncherApp.I.getContentResolver()).registerInputStream(u, new ByteArrayInputStream(text.getBytes("UTF-8")));
        return u;
    }

    private static ImportFeedsActivity open(Intent i) throws Exception {
        ImportFeedsActivity a = Robolectric.buildActivity(ImportFeedsActivity.class, i).setup().get();
        for (int k = 0; k < 100 && !a.isFinishing(); k++) {
            Thread.sleep(20);
            ShadowLooper.idleMainLooper();
        }
        assertTrue(a.isFinishing());
        return a;
    }

    @Test
    public void openedAndSharedListsAreImported() throws Exception {
        FeedDb db = LauncherApp.I.feedDb;
        String one = "<opml version='2.0'><body><outline text='News'><outline text='A' type='rss' xmlUrl='https://one.test/feed'/></outline></body></opml>";
        open(new Intent(Intent.ACTION_VIEW).setDataAndType(file("a.opml", one), "text/x-opml"));
        assertEquals("Imported 1 feed", ShadowToast.getTextOfLatestToast());
        assertNotNull(db.feedByUrl("https://one.test/feed"));
        assertEquals("News", db.feedByUrl("https://one.test/feed").category);

        open(new Intent(Intent.ACTION_SEND).setType("text/xml").putExtra(Intent.EXTRA_STREAM, file("b.opml", one.replace("one.test", "two.test"))));
        assertNotNull(db.feedByUrl("https://two.test/feed"));

        open(new Intent(Intent.ACTION_VIEW).setDataAndType(file("a2.opml", one), "text/x-opml"));
        assertEquals("No new feeds found in that file", ShadowToast.getTextOfLatestToast());

        open(new Intent(Intent.ACTION_VIEW).setDataAndType(file("x.opml", "not a list"), "text/x-opml"));
        assertEquals("This isn’t a list of feeds", ShadowToast.getTextOfLatestToast());

        open(new Intent(Intent.ACTION_VIEW).setDataAndType(Uri.fromFile(new File("/data/x.opml")), "text/x-opml"));
        assertEquals("There’s nothing to import in what you shared", ShadowToast.getTextOfLatestToast());
    }

    /** Would Android offer Prism's feed import for this? Read from the manifest as it ships. */
    private static boolean offered(String action, String type, String uri) throws Exception {
        String ns = "http://schemas.android.com/apk/res/android";
        javax.xml.parsers.DocumentBuilderFactory f = javax.xml.parsers.DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        NodeList acts = f.newDocumentBuilder().parse(new File("../../app/AndroidManifest.xml")).getElementsByTagName("activity");
        for (int i = 0; i < acts.getLength(); i++) {
            Element a = (Element) acts.item(i);
            if (!a.getAttributeNS(ns, "name").equals(".ImportFeedsActivity")) continue;
            NodeList fs = a.getElementsByTagName("intent-filter");
            for (int k = 0; k < fs.getLength(); k++) {
                Element e = (Element) fs.item(k);
                IntentFilter x = new IntentFilter(((Element) e.getElementsByTagName("action").item(0)).getAttributeNS(ns, "name"));
                NodeList ds = e.getElementsByTagName("data");
                for (int j = 0; j < ds.getLength(); j++) {
                    Element d = (Element) ds.item(j);
                    if (d.hasAttributeNS(ns, "mimeType")) x.addDataType(d.getAttributeNS(ns, "mimeType"));
                    if (d.hasAttributeNS(ns, "scheme")) x.addDataScheme(d.getAttributeNS(ns, "scheme"));
                    if (d.hasAttributeNS(ns, "host")) x.addDataAuthority(d.getAttributeNS(ns, "host"), null);
                    if (d.hasAttributeNS(ns, "pathSuffix")) x.addDataPath(d.getAttributeNS(ns, "pathSuffix"), android.os.PatternMatcher.PATTERN_SUFFIX);
                }
                Uri u = uri == null ? null : Uri.parse(uri);
                if (x.match(action, type, u == null ? null : u.getScheme(), u, null, "test") >= 0) return true;
            }
        }
        return false;
    }

    @Test
    public void offeredForListsOfFeedsOnly() throws Exception {
        String v = Intent.ACTION_VIEW, s = Intent.ACTION_SEND;
        assertTrue(offered(v, "text/x-opml", "content://media/external/file/12"));
        assertTrue(offered(v, "text/xml", "content://files.test/root/Download/subscriptions.opml"));
        assertTrue(offered(v, "application/octet-stream", "content://files.test/root/Download/subscriptions.opml"));
        assertTrue(offered(s, "text/x-opml", null));
        assertTrue(offered(s, "application/xml", null));
        assertFalse(offered(v, "application/octet-stream", "content://files.test/root/Download/game.apk"));
        assertFalse(offered(v, "text/plain", "content://files.test/root/Download/list.txt"));
        assertFalse(offered(v, "text/x-opml", "https://a.test/feeds.opml"));
        assertFalse(offered(s, "text/plain", null));
    }
}
