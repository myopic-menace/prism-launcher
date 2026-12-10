package app.personal.launcher;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Icon;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.service.notification.StatusBarNotification;
import app.personal.launcher.FeedFetcher;
import app.personal.launcher.FeedParser;
import java.net.ConnectException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.SSLException;

/* loaded from: classes.dex */
public final class FeedSync {
    public static final String ACTION_OPEN_ARTICLE = "app.personal.launcher.OPEN_ARTICLE";
    public static final String CHANNEL = "feeds";
    public static final String EXTRA_ARTICLE = "article_id";
    public static final int JOB_ID = 4711;
    private static FutureTask<Integer> inFlight;
    public static volatile int lastFailed;
    public static volatile boolean lastOffline;
    public static volatile int lastTotal;
    private static Bitmap smallIcon;
    private static volatile boolean wantNotify;
    private static final AtomicBoolean running = new AtomicBoolean(false);
    private static final ExecutorService fetchPool = Executors.newFixedThreadPool(3, LauncherApp.backgroundThreads("feed-fetch"));
    public static final ExecutorService runner = Executors.newCachedThreadPool(LauncherApp.backgroundThreads("feed-sync"));

    private FeedSync() {
    }

    private static int articleNotificationId(long j) {
        return (int) (2147483647L & j);
    }

    static void clearNotification(Context context, Article article) {
        try {
            NotificationManager notificationManager = (NotificationManager) context.getSystemService("notification");
            if (notificationManager == null) {
                return;
            }
            int articleNotificationId = articleNotificationId(article.id);
            String str = "feed-" + article.feedId;
            boolean z = false;
            boolean z2 = false;
            for (StatusBarNotification statusBarNotification : notificationManager.getActiveNotifications()) {
                Notification notification = statusBarNotification.getNotification();
                if (str.equals(notification.getGroup()) && (notification.flags & 512) == 0) {
                    if (statusBarNotification.getId() == articleNotificationId) {
                        z2 = true;
                    } else {
                        z = true;
                    }
                }
            }
            if (z2) {
                notificationManager.cancel(articleNotificationId);
                if (z) {
                    return;
                }
                notificationManager.cancel(summaryNotificationId(article.feedId));
            }
        } catch (Exception e) {
        }
    }

    private static void ensureChannel(NotificationManager notificationManager) {
        NotificationChannel notificationChannel = new NotificationChannel(CHANNEL, "New articles", 3);
        notificationChannel.setDescription("New articles from feeds you turned notifications on for");
        notificationManager.createNotificationChannel(notificationChannel);
    }

    private static String friendly(Exception exc, String str) {
        try {
            str = new URL(str).getHost();
        } catch (Exception e) {
        }
        if (exc instanceof UnknownHostException) {
            return "Can’t reach " + str + " (network or DNS problem)";
        }
        if (exc instanceof SocketTimeoutException) {
            return "Timed out reaching " + str;
        }
        String message = exc.getMessage();
        return message == null ? exc.getClass().getSimpleName() : message;
    }

    private static synchronized Bitmap glyph() {
        Bitmap bitmap;
        synchronized (FeedSync.class) {
            if (smallIcon != null) {
                bitmap = smallIcon;
            } else {
                float f = 96 / 24.0f;
                Bitmap createBitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(createBitmap);
                Paint paint = new Paint(1);
                paint.setColor(-1);
                float f2 = 4.0f * f;
                float f3 = 20.0f * f;
                canvas.drawCircle(6.18f * f, 17.82f * f, 2.18f * f, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeCap(Paint.Cap.BUTT);
                paint.setStrokeWidth(2.83f * f);
                float f4 = 8.485001f * f;
                float f5 = 14.1449995f * f;
                canvas.drawArc(new RectF(f2 - f4, f3 - f4, f2 + f4, f4 + f3), -90.0f, 90.0f, false, paint);
                canvas.drawArc(new RectF(f2 - f5, f3 - f5, f2 + f5, f3 + f5), -90.0f, 90.0f, false, paint);
                smallIcon = createBitmap;
                bitmap = createBitmap;
            }
        }
        return bitmap;
    }

    public static boolean isRunning() {
        return running.get();
    }

    public static boolean online(Context context) {
        boolean z;
        try {
            ConnectivityManager connectivityManager = (ConnectivityManager) context.getSystemService("connectivity");
            Network activeNetwork = connectivityManager.getActiveNetwork();
            if (activeNetwork == null) {
                return false;
            }
            NetworkCapabilities networkCapabilities = connectivityManager.getNetworkCapabilities(activeNetwork);
            if (networkCapabilities != null) {
                if (networkCapabilities.hasCapability(12)) {
                    z = true;
                    return z;
                }
            }
            z = false;
            return z;
        } catch (Exception e) {
            return true;
        }
    }

    private static void postNotifications(Context context, Feed feed, List<Article> list) {
        NotificationManager notificationManager;
        if (context.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == 0 && (notificationManager = (NotificationManager) context.getSystemService("notification")) != null) {
            ensureChannel(notificationManager);
            Collections.sort(list, new Comparator<Article>() { // from class: app.personal.launcher.FeedSync.3
                @Override // java.util.Comparator
                public int compare(Article article, Article article2) {
                    if (article.published < article2.published) {
                        return 1;
                    }
                    return article.published > article2.published ? -1 : 0;
                }
            });
            Icon createWithBitmap = Icon.createWithBitmap(glyph());
            int start = Tint.start();
            String displayTitle = feed.displayTitle();
            String str = "feed-" + feed.id;
            int min = Math.min(3, list.size());
            ArrayList<String> arrayList = new ArrayList();
            try {
                for (StatusBarNotification statusBarNotification : notificationManager.getActiveNotifications()) {
                    Notification notification = statusBarNotification.getNotification();
                    if (str.equals(notification.getGroup()) && (notification.flags & 512) == 0) {
                        CharSequence charSequence = notification.extras.getCharSequence("android.title");
                        arrayList.add(charSequence == null ? "" : charSequence.toString());
                    }
                }
            } catch (Exception e) {
            }
            for (int i = 0; i < min; i++) {
                Article article = list.get(i);
                PendingIntent activity = PendingIntent.getActivity(context, articleNotificationId(article.id), new Intent(context, (Class<?>) HomeActivity.class).setAction(ACTION_OPEN_ARTICLE).putExtra(EXTRA_ARTICLE, article.id).addFlags(335544320), 201326592);
                String str2 = (article.title == null || article.title.length() == 0) ? displayTitle : article.title;
                String trim = article.summary == null ? "" : article.summary.trim();
                if (trim.startsWith(str2)) {
                    trim = trim.substring(str2.length()).trim();
                }
                Notification.Builder contentIntent = new Notification.Builder(context, CHANNEL).setSmallIcon(createWithBitmap).setColor(start).setSubText(displayTitle).setContentTitle(str2).setWhen(article.published > 0 ? article.published : System.currentTimeMillis()).setShowWhen(true).setGroup(str).setGroupAlertBehavior(1).setAutoCancel(true).setContentIntent(activity);
                if (trim.length() > 0) {
                    contentIntent.setContentText(trim);
                    contentIntent.setStyle(new Notification.BigTextStyle().bigText(trim));
                }
                Bitmap thumbnail = thumbnail(article);
                if (thumbnail != null) {
                    contentIntent.setLargeIcon(thumbnail);
                }
                notificationManager.notify(articleNotificationId(article.id), contentIntent.build());
            }
            int size = arrayList.size() + list.size();
            ArrayList arrayList2 = new ArrayList();
            for (Article article2 : list) {
                if (arrayList2.size() >= 5) {
                    break;
                } else if (article2.title != null && article2.title.length() > 0) {
                    arrayList2.add(article2.title);
                }
            }
            for (String str3 : arrayList) {
                if (arrayList2.size() >= 5) {
                    break;
                } else if (str3.length() > 0) {
                    arrayList2.add(str3);
                }
            }
            Notification.InboxStyle inboxStyle = new Notification.InboxStyle();
            Iterator it = arrayList2.iterator();
            while (it.hasNext()) {
                inboxStyle.addLine((String) it.next());
            }
            if (size > arrayList2.size()) {
                inboxStyle.setSummaryText("+" + (size - arrayList2.size()) + " more");
            }
            notificationManager.notify(summaryNotificationId(feed.id), new Notification.Builder(context, CHANNEL).setSmallIcon(createWithBitmap).setColor(start).setContentTitle(displayTitle).setContentText(size == 1 ? "1 new article" : size + " new articles").setStyle(inboxStyle).setGroup(str).setGroupSummary(true).setGroupAlertBehavior(1).setAutoCancel(true).setContentIntent(PendingIntent.getActivity(context, (int) (-feed.id), new Intent(context, (Class<?>) HomeActivity.class).setAction(ACTION_OPEN_ARTICLE).addFlags(335544320), 201326592)).build());
        }
    }

    public static int refreshAll(final Context context, boolean z) {
        boolean z2;
        FutureTask<Integer> futureTask;
        synchronized (FeedSync.class) {
            if (z) {
                wantNotify = true;
            }
            if (inFlight == null) {
                inFlight = new FutureTask<>(new Callable<Integer>() { // from class: app.personal.launcher.FeedSync.1
                    /* JADX WARN: Can't rename method to resolve collision */
                    @Override // java.util.concurrent.Callable
                    public Integer call() {
                        return Integer.valueOf(FeedSync.refreshAllNow(context));
                    }
                });
                z2 = true;
            } else {
                z2 = false;
            }
            futureTask = inFlight;
        }
        if (z2) {
            running.set(true);
            try {
                futureTask.run();
                synchronized (FeedSync.class) {
                    inFlight = null;
                    wantNotify = false;
                }
                running.set(false);
            } catch (Throwable th) {
                synchronized (FeedSync.class) {
                    inFlight = null;
                    wantNotify = false;
                    running.set(false);
                    throw th;
                }
            }
        }
        try {
            return futureTask.get().intValue();
        } catch (Exception e) {
            return 0;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static int refreshAllNow(final Context context) {
        int i = 0;
        FeedDb feedDb = LauncherApp.I.feedDb;
        List<Feed> feeds = feedDb.feeds();
        lastTotal = feeds.size();
        lastFailed = 0;
        lastOffline = false;
        if (!feeds.isEmpty()) {
            if (online(context)) {
                ArrayList arrayList = new ArrayList();
                for (final Feed feed : feeds) {
                    arrayList.add(fetchPool.submit(new Callable<Integer>() { // from class: app.personal.launcher.FeedSync.2
                        /* JADX WARN: Can't rename method to resolve collision */
                        @Override // java.util.concurrent.Callable
                        public Integer call() {
                            return Integer.valueOf(FeedSync.refreshFeed(context, feed, FeedSync.wantNotify));
                        }
                    }));
                }
                Iterator it = arrayList.iterator();
                while (it.hasNext()) {
                    try {
                        int intValue = ((Integer) ((Future) it.next()).get()).intValue();
                        if (intValue < 0) {
                            lastFailed++;
                        } else {
                            i += intValue;
                        }
                    } catch (Exception e) {
                        lastFailed++;
                    }
                    i = i;
                }
                feedDb.trim();
                feedDb.changed();
                LauncherApp.I.images.pruneDisk();
            } else {
                lastOffline = true;
            }
        }
        return i;
    }

    public static int refreshFeed(Context context, Feed feed, boolean z) {
        FeedDb feedDb = LauncherApp.I.feedDb;
        Exception e = null;
        int i = 0;
        while (true) {
            int i2 = i;
            if (i2 >= 2) {
                break;
            }
            try {
                FeedFetcher.Response response = FeedFetcher.get(feed.url, feed.etag, feed.lastModified, 8000000);
                if (response.code == 304) {
                    feedDb.updateFeedFetch(feed.id, null, null, null, feed.etag, feed.lastModified, null);
                    return 0;
                }
                FeedParser.Result parseBytes = FeedFetcher.parseBytes(response.body, response.finalUrl != null ? response.finalUrl : feed.url);
                List<Article> insertArticles = feedDb.insertArticles(feed.id, parseBytes.items);
                feedDb.updateFeedFetch(feed.id, feed.title == null || feed.title.trim().length() == 0 ? parseBytes.title : null, feed.siteUrl == null ? parseBytes.siteUrl : null, feed.iconUrl == null ? parseBytes.iconUrl : null, response.etag, response.lastModified, null);
                boolean z2 = feed.lastFetch == 0;
                if (z && feed.notify && !z2 && !insertArticles.isEmpty()) {
                    postNotifications(context, feed, insertArticles);
                }
                return insertArticles.size();
            } catch (Exception e2) {
                e = e2;
                if (!transientError(e) || i2 == 1) {
                    break;
                }
                try {
                    Thread.sleep(1200L);
                    i = i2 + 1;
                } catch (InterruptedException e3) {
                }
            }
        }
        feedDb.setFeedError(feed.id, friendly(e, feed.url));
        return -1;
    }

    public static void schedule(Context context) {
        try {
            JobScheduler jobScheduler = (JobScheduler) context.getSystemService("jobscheduler");
            int feedIntervalMin = LauncherApp.I.prefs.feedIntervalMin();
            if (feedIntervalMin <= 0) {
                jobScheduler.cancel(JOB_ID);
            } else {
                long j = feedIntervalMin * 60000;
                JobInfo pendingJob = jobScheduler.getPendingJob(JOB_ID);
                if (pendingJob == null || pendingJob.getIntervalMillis() != j) {
                    jobScheduler.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(context, (Class<?>) FeedJobService.class)).setPeriodic(j).setRequiredNetworkType(1).setPersisted(true).build());
                }
            }
        } catch (Exception e) {
        }
    }

    public static String summary(int i) {
        if (lastOffline) {
            return "No internet connection";
        }
        if (lastTotal > 0 && lastFailed >= lastTotal) {
            return "Couldn’t reach any feeds";
        }
        String str = i > 1 ? i + " new articles" : i == 1 ? "1 new article" : "You’re up to date";
        return lastFailed > 0 ? str + " · " + lastFailed + " couldn’t refresh" : str;
    }

    private static int summaryNotificationId(long j) {
        return (int) (1000000000 + (1048575 & j));
    }

    private static Bitmap thumbnail(Article article) {
        int min;
        if (article.image == null || article.image.length() == 0) {
            return null;
        }
        try {
            Bitmap loadNow = LauncherApp.I.images.loadNow(article.image, 320);
            if (loadNow == null) {
                return null;
            }
            Bitmap copy = loadNow.getConfig() == Bitmap.Config.HARDWARE ? loadNow.copy(Bitmap.Config.ARGB_8888, false) : loadNow;
            if (copy == null || (min = Math.min(copy.getWidth(), copy.getHeight())) < 48) {
                return null;
            }
            int min2 = Math.min(min, 256);
            Bitmap createBitmap = Bitmap.createBitmap(min2, min2, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(createBitmap);
            float f = min2 / min;
            Matrix matrix = new Matrix();
            matrix.setTranslate((-(copy.getWidth() - min)) / 2.0f, (-(copy.getHeight() - min)) / 2.0f);
            matrix.postScale(f, f);
            canvas.drawBitmap(copy, matrix, new Paint(3));
            return createBitmap;
        } catch (Throwable th) {
            return null;
        }
    }

    private static boolean transientError(Exception exc) {
        if (exc instanceof SocketTimeoutException) {
            return false;
        }
        return (exc instanceof UnknownHostException) || (exc instanceof ConnectException) || (exc instanceof SocketException) || (exc instanceof SSLException);
    }
}
