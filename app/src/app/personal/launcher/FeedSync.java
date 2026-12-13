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
            if (existing != null && existing.getIntervalMillis() == interval && existing.isRequireBatteryNotLow()) return;
            js.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(c, FeedJobService.class))
                    .setPeriodic(interval)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setRequiresBatteryNotLow(true)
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
    static final class JobRequest { volatile boolean cancelled; }
    static final class RunControl {
        final JobRequest job;
        volatile boolean manual, cancelled, acceptingManual = true;
        final java.util.concurrent.ConcurrentLinkedQueue<Feed> skipped = new java.util.concurrent.ConcurrentLinkedQueue<>();
        final java.util.concurrent.ConcurrentHashMap<String, String> paceUpdates = new java.util.concurrent.ConcurrentHashMap<>();
        final java.util.Set<java.net.HttpURLConnection> connections = java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<java.net.HttpURLConnection, Boolean>());
        RunControl(JobRequest job) { this.job = job; manual = job == null; }
        void check() throws java.io.InterruptedIOException { if (cancelled) throw new java.io.InterruptedIOException("Feed refresh stopped"); }
    }
    private static RunControl control;
    static synchronized void cancelScheduled(JobRequest job) {
        job.cancelled = true;
        if (control != null && control.job == job && !control.manual) {
            final RunControl stopped = control; stopped.cancelled = true;
            runner.execute(new Runnable() { public void run() { for (java.net.HttpURLConnection c : stopped.connections) c.disconnect(); } });
        }
    }
    static int refreshScheduled(Context ctx, JobRequest job) { return refreshAll(ctx, true, job); }
    static int refreshAutomatic(Context ctx) { return refreshAll(ctx, false, new JobRequest()); }
    /**
     * Runs refresh requests from the UI. Separate from the shared network pool, because a caller
     * that joins a running refresh waits for all of it, and shouldn't hold up images meanwhile.
     */
    public static final ExecutorService runner = Executors.newCachedThreadPool(LauncherApp.backgroundThreads("feed-sync"));

    /**
     * Blocking. Returns the number of new articles. A refresh asked for while one is running
     * joins it and gets its result, instead of starting a second one.
     */
    public static int refreshAll(final Context ctx, final boolean notify) { return refreshAll(ctx, notify, null); }
    private static int refreshAll(final Context ctx, final boolean notify, final JobRequest job) {
        java.util.concurrent.FutureTask<Integer> task;
        boolean mine = false;
        synchronized (FeedSync.class) {
            while (control != null && (control.cancelled || (job == null && !control.acceptingManual))) {
                if (job != null && job.cancelled) return 0;
                try { FeedSync.class.wait(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); return 0; }
            }
            if (job != null && job.cancelled) return 0;
            if (notify) wantNotify = true;
            if (inFlight == null) {
                final RunControl run = new RunControl(job); control = run;
                inFlight = new java.util.concurrent.FutureTask<Integer>(new Callable<Integer>() {
                    @Override
                    public Integer call() {
                        return refreshAllNow(ctx, run);
                    }
                });
                mine = true;
            }
            if (job == null) control.manual = true;
            task = inFlight;
        }
        if (mine) {
            running.set(true);
            try {
                task.run();
            } finally {
                synchronized (FeedSync.class) {
                    inFlight = null; control = null;
                    wantNotify = false; running.set(false);
                    FeedSync.class.notifyAll();
                }
            }
        }
        try {
            return task.get();
        } catch (Exception e) {
            return 0;
        }
    }

    private static android.content.SharedPreferences pace(Context c) { return c.getSharedPreferences("feed-pace", Context.MODE_PRIVATE); }
    private static String paceKey(Feed f) { return f.id + ":" + Integer.toHexString(f.url.hashCode()); }
    private static int[] streak(Context c, Feed f) {
        String[] parts = pace(c).getString(paceKey(f), "0:0").split(":");
        try { return new int[]{Integer.parseInt(parts[0]), Integer.parseInt(parts[1])}; } catch (Exception e) { return new int[]{0,0}; }
    }
    private static boolean due(Context c, Feed f) {
        if (f.lastFetch <= 0 || System.currentTimeMillis() < f.lastFetch) return true;
        long base = Math.max(15, LauncherApp.I.prefs.feedIntervalMin()) * 60000L;
        int[] st = streak(c, f);
        long delay = base;
        if (f.error != null) delay = Math.max(base, Math.min(24 * 3600000L, 30 * 60000L * (1L << Math.min(5, Math.max(1, st[0])))));
        else if (!f.notify) {
            long factor = st[1] >= 8 ? 4 : st[1] >= 3 ? 2 : 1;
            android.os.PowerManager pm = (android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE);
            if (pm != null && (pm.isPowerSaveMode() || (android.os.Build.VERSION.SDK_INT >= 29 && pm.getCurrentThermalStatus() >= android.os.PowerManager.THERMAL_STATUS_MODERATE))) factor = Math.max(2, factor);
            delay = Math.max(base, Math.min(6 * 3600000L, base * factor));
        }
        return System.currentTimeMillis() - f.lastFetch >= Math.max(0L, delay - 60000L);
    }
    private static void recordPace(Context c, Feed f, int result, RunControl run) {
        if (run != null && run.cancelled) return;
        int[] st = streak(c, f);
        String v = result < 0 ? Math.min(10, st[0] + 1) + ":0" : result == 0 ? "0:" + Math.min(20, st[1] + 1) : "0:0";
        if (run == null) pace(c).edit().putString(paceKey(f), v).apply(); else run.paceUpdates.put(paceKey(f), v);
    }
    private static int refreshAllNow(final Context ctx, final RunControl run) {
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
            if (run.cancelled) break;
            fs.add(fetchPool.submit(new Callable<Integer>() {
                @Override
                public Integer call() {
                    if (run.cancelled) return 0;
                    if (!run.manual && !due(ctx, f)) { run.skipped.add(f); return 0; }
                    return refreshFeed(ctx, f, wantNotify, run);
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
        // If a manual refresh joined a paced scheduled run, process every skipped feed.
        // Close the join window before testing the flag, so a late manual caller starts a new run.
        synchronized (FeedSync.class) { run.acceptingManual = false; }
        if (run.manual && !run.cancelled) {
            List<Future<Integer>> missed = new ArrayList<>();
            for (final Feed f : run.skipped) missed.add(fetchPool.submit(new Callable<Integer>() { public Integer call() { return refreshFeed(ctx, f, wantNotify, run); } }));
            for (Future<Integer> x : missed) try { int n = x.get(); if (n < 0) lastFailed++; else total += n; } catch (Exception e) { lastFailed++; }
        }
        android.content.SharedPreferences p = pace(ctx);
        android.content.SharedPreferences.Editor edit = p.edit();
        for (java.util.Map.Entry<String,String> e : run.paceUpdates.entrySet()) edit.putString(e.getKey(), e.getValue());
        long now = System.currentTimeMillis(), lastMaintenance = p.getLong("maintenance", 0);
        if (!run.cancelled && (total > 0 || now - lastMaintenance >= 86400000L || now < lastMaintenance)) {
            db.trim(); LauncherApp.I.images.pruneDisk(); edit.putLong("maintenance", now);
        }
        edit.apply();
        if (!run.cancelled || total > 0) db.changed();
        return total;
    }

    /**
     * Worth one more try: name lookups and dropped connections (common right after the network
     * changes). A timeout is not: the server is slow, and waiting again only stalls the refresh.
     */
    private static boolean transientError(Exception e) {
        if (e instanceof java.net.SocketTimeoutException) return false;
        return e instanceof java.net.UnknownHostException || e instanceof java.net.ConnectException
                || e instanceof java.net.SocketException || e instanceof javax.net.ssl.SSLException;
    }

    private static String friendly(Exception e, String url) {
        String host = url;
        try {
            host = new java.net.URL(url).getHost();
        } catch (Exception ignored) {
        }
        if (e instanceof java.net.UnknownHostException) return "Can’t reach " + host + " (network or DNS problem)";
        if (e instanceof java.net.SocketTimeoutException) return "Timed out reaching " + host;
        String m = e.getMessage();
        return m != null ? m : e.getClass().getSimpleName();
    }

    /** Returns the number of new articles, or -1 if the feed could not be refreshed. */
    public static int refreshFeed(Context ctx, Feed f, boolean notify) { return refreshFeed(ctx, f, notify, null); }
    private static int refreshFeed(Context ctx, Feed f, boolean notify, RunControl run) {
        FeedDb db = LauncherApp.I.feedDb;
        Exception last = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                if (run != null) run.check();
                FeedFetcher.Response r = FeedFetcher.get(f.url, f.etag, f.lastModified, 8000000, run);
                if (run != null) run.check();
                if (r.code == 304) {
                    db.updateFeedFetch(f.id, null, null, null, f.etag, f.lastModified, null);
                    recordPace(ctx, f, 0, run); return 0;
                }
                FeedParser.Result res = FeedFetcher.parseBytes(r.body, r.finalUrl != null ? r.finalUrl : f.url);
                if (run != null) run.check();
                List<Article> added = db.insertArticles(f.id, res.items);
                boolean blankTitle = f.title == null || f.title.trim().length() == 0;
                db.updateFeedFetch(f.id, blankTitle ? res.title : null,
                        f.siteUrl == null ? res.siteUrl : null,
                        f.iconUrl == null ? res.iconUrl : null,
                        r.etag, r.lastModified, null);
                boolean first = f.lastFetch == 0;
                if (notify && f.notify && !first && !added.isEmpty()) postNotifications(ctx, f, added);
                recordPace(ctx, f, added.size(), run);
                return added.size();
            } catch (Exception e) {
                if (run != null && run.cancelled) return 0;
                last = e;
                if (!transientError(e) || attempt == 1) break;
                try {
                    Thread.sleep(1200L);
                } catch (InterruptedException ie) {
                    break;
                }
            }
        }
        if (run != null && run.cancelled) return 0;
        db.setFeedError(f.id, friendly(last, f.url));
        recordPace(ctx, f, -1, run); return -1;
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
            for (android.service.notification.StatusBarNotification sbn : nm.getActiveNotifications()) {
                Notification n = sbn.getNotification();
                if (!group.equals(n.getGroup()) || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) continue;
                if (sbn.getId() == mine) had = true;
                else others = true;
            }
            if (!had) return;
            nm.cancel(mine);
            if (!others) nm.cancel(summaryNotificationId(a.feedId));
        } catch (Exception ignored) {
        }
    }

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
            nm.notify(articleNotificationId(a.id), b.build());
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
