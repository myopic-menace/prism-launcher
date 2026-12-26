package app.personal.launcher;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Icon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

/** Refreshes feeds, stores new articles and raises notifications. */
public final class FeedSync {
    private FeedSync() {}

    public static final int JOB_ID = 4711;
    public static final String CHANNEL = "feeds";
    public static final String ACTION_OPEN_ARTICLE = "app.personal.launcher.OPEN_ARTICLE";
    public static final String EXTRA_ARTICLE = "article_id";

    private static final AtomicBoolean running = new AtomicBoolean(false);

    public static boolean isRunning() {
        return running.get();
    }

    public static void schedule(Context c) {
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            int min = LauncherApp.I.prefs.feedIntervalMin();
            if (min <= 0) {
                js.cancel(JOB_ID);
                return;
            }
            long interval = min * 60000L;
            JobInfo existing = js.getPendingJob(JOB_ID);
            if (existing != null && existing.getIntervalMillis() == interval) return;
            js.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(c, FeedJobService.class))
                    .setPeriodic(interval)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true)
                    .build());
        } catch (Exception ignored) {
        }
    }

    /** Outcome of the last completed refresh, for the toast. */
    public static volatile int lastFailed, lastTotal;
    public static volatile boolean lastOffline;

    public static boolean online(Context ctx) {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.Network n = cm.getActiveNetwork();
            if (n == null) return false;
            android.net.NetworkCapabilities nc = cm.getNetworkCapabilities(n);
            return nc != null && nc.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Exception e) {
            return true;
        }
    }

    /** A short message for the toast after a refresh. */
    /** The last refresh had no connection, or no feed answered it. */
    static boolean reachedNothing() {
        return lastOffline || (lastTotal > 0 && lastFailed >= lastTotal);
    }

    public static String summary(int n) {
        if (lastOffline) return "No internet connection";
        if (lastTotal > 0 && lastFailed >= lastTotal) return "Couldn’t reach any feeds";
        String base = n > 1 ? n + " new articles" : (n == 1 ? "1 new article" : "You’re up to date");
        if (lastFailed > 0) base += " · " + lastFailed + " couldn’t refresh";
        return base;
    }

    /** Fetches feeds a few at a time, at background priority so scrolling stays smooth. */
    private static final ExecutorService fetchPool = Executors.newFixedThreadPool(3, LauncherApp.backgroundThreads("feed-fetch"));
    private static java.util.concurrent.FutureTask<Integer> inFlight;
    /** Set if any caller of the running refresh wants notifications, even one that joined late. */
    private static volatile boolean wantNotify;
    /**
     * Runs refresh requests from the UI. Separate from the shared network pool, because a caller
     * that joins a running refresh waits for all of it, and shouldn't hold up images meanwhile.
     */
    public static final ExecutorService runner = Executors.newCachedThreadPool(LauncherApp.backgroundThreads("feed-sync"));

    /**
     * Blocking. Returns the number of new articles. A refresh asked for while one is running
     * joins it and gets its result, instead of starting a second one.
     */
    public static int refreshAll(final Context ctx, final boolean notify) {
        java.util.concurrent.FutureTask<Integer> task;
        boolean mine = false;
        synchronized (FeedSync.class) {
            if (notify) wantNotify = true;
            if (inFlight == null) {
                inFlight = new java.util.concurrent.FutureTask<Integer>(new Callable<Integer>() {
                    @Override
                    public Integer call() {
                        return refreshAllNow(ctx);
                    }
                });
                mine = true;
            }
            task = inFlight;
        }
        if (mine) {
            running.set(true);
            try {
                task.run();
            } finally {
                synchronized (FeedSync.class) {
                    inFlight = null;
                    wantNotify = false;
                }
                running.set(false);
            }
        }
        try {
            return task.get();
        } catch (Exception e) {
            return 0;
        }
    }

    private static int refreshAllNow(final Context ctx) {
        FeedDb db = LauncherApp.I.feedDb;
        List<Feed> feeds = db.feeds();
        lastTotal = feeds.size();
        lastFailed = 0;
        lastOffline = false;
        if (feeds.isEmpty()) return 0;
        if (!online(ctx)) {
            lastOffline = true;
            return 0;
        }
        List<Future<Integer>> fs = new ArrayList<Future<Integer>>();
        for (final Feed f : feeds) {
            fs.add(fetchPool.submit(new Callable<Integer>() {
                @Override
                public Integer call() {
                    return refreshFeed(ctx, f, wantNotify);
                }
            }));
        }
        int total = 0;
        for (Future<Integer> x : fs) {
            try {
                int v = x.get();
                if (v < 0) lastFailed++;
                else total += v;
            } catch (Exception e) {
                lastFailed++;
            }
        }
        db.trim();
        db.changed();
        LauncherApp.I.images.pruneDisk();
        return total;
    }

    /** What went wrong with a site, in plain words; {@code address} is a link or whatever was typed for one. */
    static String friendly(Exception e, String address) {
        String host = address.trim().replaceFirst("^[a-zA-Z]+:/*", "").replaceFirst("[/?#].*$", "").replaceFirst("^www\\.", "");
        String m = e == null || e.getMessage() == null ? "" : e.getMessage();
        if (m.contains("’") || m.startsWith("No feed found") || m.startsWith("Could not read")) return m; // Prism's own words
        if (e instanceof java.net.UnknownHostException) return "Can’t find " + host + ". Check the address and your connection";
        if (e instanceof java.net.SocketTimeoutException) return host + " took too long to answer";
        if (e instanceof javax.net.ssl.SSLException) return "No secure connection to " + host;
        if (m.startsWith("HTTP ")) {
            String code = m.substring(5);
            if (code.equals("404") || code.equals("410")) return "This page is gone from " + host + " (" + code + ")";
            if (code.equals("401") || code.equals("403")) return host + " doesn’t let apps read this (" + code + ")";
            if (code.equals("429")) return host + " asks to be checked less often (429)";
            return host + (code.startsWith("5") ? " has trouble of its own (" : " refused (") + code + ")";
        }
        if (m.equals("Response too large")) return "The file from " + host + " is too big";
        if (m.startsWith("Redirect without") || m.startsWith("Too many redirects")) return host + " keeps sending Prism elsewhere";
        if (m.startsWith("Unsupported URL")) return "Only web addresses work here";
        if (m.equals("Empty document") || m.startsWith("Not a feed") || m.startsWith("JSON feed") || e instanceof org.xmlpull.v1.XmlPullParserException
                || e instanceof org.json.JSONException) return host + " sent something that isn’t a feed";
        return "The connection to " + host + " broke off";
    }

    /** Returns the number of new articles, or -1 if the feed could not be refreshed. */
    public static int refreshFeed(Context ctx, Feed f, boolean notify) {
        FeedDb db = LauncherApp.I.feedDb;
        Exception last = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                FeedFetcher.Response r = FeedFetcher.get(f.url, f.etag, f.lastModified, 8000000);
                if (r.code == 304) {
                    db.updateFeedFetch(f.id, null, null, null, f.etag, f.lastModified, null);
                    return 0;
                }
                FeedParser.Result res = FeedFetcher.parseBytes(r.body, r.finalUrl != null ? r.finalUrl : f.url);
                List<Article> added = db.insertArticles(f.id, res.items);
                boolean blankTitle = f.title == null || f.title.trim().length() == 0;
                db.updateFeedFetch(f.id, blankTitle ? res.title : null,
                        f.siteUrl == null ? res.siteUrl : null,
                        f.iconUrl == null ? res.iconUrl : null,
                        r.etag, r.lastModified, null);
                boolean first = f.lastFetch == 0;
                if (notify && f.notify && !first && !added.isEmpty()) postNotifications(ctx, f, added);
                return added.size();
            } catch (Exception e) {
                last = e;
                if (!FeedFetcher.worthAnotherTry(e) || attempt == 1) break;
                try {
                    Thread.sleep(1200L);
                } catch (InterruptedException ie) {
                    break;
                }
            }
        }
        db.setFeedError(f.id, friendly(last, f.url));
        return -1;
    }

    // ----------------------------------------------------------- notifications

    private static Bitmap smallIcon;

    /**
     * The feed mark for the status bar: a dot in the corner and two quarter rings around it,
     * drawn like the standard symbol and centred with a margin (only its shape is used; Android
     * colours it).
     */
    private static synchronized Bitmap glyph() {
        if (smallIcon != null) return smallIcon;
        int s = 96;
        float u = s / 24f;
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        // the corner the rings grow from, in the 24-unit grid icons are drawn on
        float ox = 4f * u, oy = 20f * u;
        c.drawCircle(6.18f * u, 17.82f * u, 2.18f * u, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStrokeWidth(2.83f * u);
        float r1 = (7.07f + 2.83f / 2f) * u, r2 = (12.73f + 2.83f / 2f) * u;
        c.drawArc(new RectF(ox - r1, oy - r1, ox + r1, oy + r1), -90, 90, false, p);
        c.drawArc(new RectF(ox - r2, oy - r2, ox + r2, oy + r2), -90, 90, false, p);
        smallIcon = b;
        return b;
    }

    /** A square, rounded-off thumbnail of the article's picture for the notification, or null. */
    private static Bitmap thumbnail(Article a) {
        if (a.image == null || a.image.length() == 0) return null;
        try {
            Bitmap loaded = LauncherApp.I.images.loadNow(a.image, 320);
            if (loaded == null) return null;
            // hardware bitmaps can't be drawn into a software canvas; this is why
            // notification pictures never showed before 3.10.1
            Bitmap src = loaded.getConfig() == Bitmap.Config.HARDWARE ? loaded.copy(Bitmap.Config.ARGB_8888, false) : loaded;
            if (src == null) return null;
            int side = Math.min(src.getWidth(), src.getHeight());
            if (side < 48) return null;
            int out = Math.min(side, 256);
            Bitmap b = Bitmap.createBitmap(out, out, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            float k = out / (float) side;
            android.graphics.Matrix m = new android.graphics.Matrix();
            m.setTranslate(-(src.getWidth() - side) / 2f, -(src.getHeight() - side) / 2f);
            m.postScale(k, k);
            c.drawBitmap(src, m, new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
            return b;
        } catch (Throwable t) {
            return null;
        }
    }

    private static void ensureChannel(NotificationManager nm) {
        NotificationChannel ch = new NotificationChannel(CHANNEL, "New articles", NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("New articles from feeds you turned notifications on for");
        nm.createNotificationChannel(ch);
    }

    /**
     * Takes an article's notification away once it has been read in Prism, and the feed's summary
     * with it when nothing else from that feed is waiting.
     */
    static void clearNotification(Context ctx, Article a) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            int mine = articleNotificationId(a.id);
            String group = "feed-" + a.feedId;
            boolean had = false, others = false;
            String tag = ARTICLE;
            for (android.service.notification.StatusBarNotification sbn : nm.getActiveNotifications()) {
                Notification n = sbn.getNotification();
                if (!group.equals(n.getGroup()) || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) continue;
                if (sbn.getId() == mine) {
                    had = true;
                    tag = sbn.getTag(); // none on those from before 5.7.6
                } else others = true;
            }
            if (!had) return;
            nm.cancel(tag, mine);
            if (!others) nm.cancel(summaryNotificationId(a.feedId));
        } catch (Exception ignored) {
        }
    }

    /** Keeps an article's notification apart from the quick note's and the timer's, whose numbers it can reach. */
    static final String ARTICLE = "article";

    private static int articleNotificationId(long articleId) {
        return (int) (articleId & 0x7fffffff);
    }

    private static int summaryNotificationId(long feedId) {
        return (int) (1000000000 + (feedId & 0xfffff));
    }

    /**
     * New articles from one feed: each as its own notification (the headline, a line of its
     * summary and its picture), stacked under one summary for the feed, so a busy feed is a single
     * tidy group in the shade. Only the summary makes a sound.
     */
    private static void postNotifications(Context ctx, Feed f, List<Article> added) {
        if (ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        ensureChannel(nm);
        Collections.sort(added, new Comparator<Article>() {
            @Override
            public int compare(Article a, Article b) {
                return a.published < b.published ? 1 : (a.published > b.published ? -1 : 0);
            }
        });
        Icon icon = Icon.createWithBitmap(glyph());
        int color = Tint.start();
        String feedName = f.displayTitle();
        String group = "feed-" + f.id;
        int shown = Math.min(3, added.size());
        // what's already waiting from this feed, read before posting (posting completes later)
        List<String> older = new ArrayList<String>();
        try {
            for (android.service.notification.StatusBarNotification sbn : nm.getActiveNotifications()) {
                Notification n = sbn.getNotification();
                if (!group.equals(n.getGroup()) || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) continue;
                CharSequence t = n.extras.getCharSequence(Notification.EXTRA_TITLE);
                older.add(t == null ? "" : t.toString());
            }
        } catch (Exception ignored) {
        }
        for (int i = 0; i < shown; i++) {
            Article a = added.get(i);
            Intent open = new Intent(ctx, HomeActivity.class)
                    .setAction(ACTION_OPEN_ARTICLE)
                    .putExtra(EXTRA_ARTICLE, a.id)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(ctx, articleNotificationId(a.id), open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            String title = a.title == null || a.title.length() == 0 ? feedName : a.title;
            String summary = a.summary == null ? "" : a.summary.trim();
            // a summary that only repeats the headline adds nothing
            if (summary.startsWith(title)) summary = summary.substring(title.length()).trim();
            Notification.Builder b = new Notification.Builder(ctx, CHANNEL)
                    .setSmallIcon(icon)
                    .setColor(color)
                    .setSubText(feedName)
                    .setContentTitle(title)
                    .setWhen(a.published > 0 ? a.published : System.currentTimeMillis())
                    .setShowWhen(true)
                    .setGroup(group)
                    .setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY)
                    .setAutoCancel(true)
                    .setContentIntent(pi);
            if (summary.length() > 0) {
                b.setContentText(summary);
                b.setStyle(new Notification.BigTextStyle().bigText(summary));
            }
            Bitmap thumb = thumbnail(a);
            if (thumb != null) b.setLargeIcon(thumb);
            nm.notify(ARTICLE, articleNotificationId(a.id), b.build());
        }

        // the feed's summary: how many are waiting, newest headlines first
        int count = added.size() + older.size();
        List<String> titles = new ArrayList<String>();
        for (Article a : added) {
            if (titles.size() >= 5) break;
            if (a.title != null && a.title.length() > 0) titles.add(a.title);
        }
        for (String t : older) {
            if (titles.size() >= 5) break;
            if (t.length() > 0) titles.add(t);
        }
        Notification.InboxStyle inbox = new Notification.InboxStyle();
        for (String t : titles) inbox.addLine(t);
        if (count > titles.size()) inbox.setSummaryText("+" + (count - titles.size()) + " more");
        Intent feed = new Intent(ctx, HomeActivity.class)
                .setAction(ACTION_OPEN_ARTICLE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent fpi = PendingIntent.getActivity(ctx, (int) (-f.id), feed,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification sum = new Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(icon)
                .setColor(color)
                .setContentTitle(feedName)
                .setContentText(count == 1 ? "1 new article" : count + " new articles")
                .setStyle(inbox)
                .setGroup(group)
                .setGroupSummary(true)
                .setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY)
                .setAutoCancel(true)
                .setContentIntent(fpi)
                .build();
        nm.notify(summaryNotificationId(f.id), sum);
    }
}
