package app.personal.launcher;

import android.app.Application;
import android.content.ComponentCallbacks2;
import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/** Process-wide singletons. */
public class LauncherApp extends Application {
    public static LauncherApp I;

    public Prefs prefs;
    public AppRepo apps;
    public IconStore icons;
    public FeedDb feedDb;
    public ImageLoader images;
    public final Handler main = new Handler(Looper.getMainLooper());
    /** Disk and database work the screen is waiting for (app list, feed list, search). */
    public final ExecutorService io = Executors.newFixedThreadPool(4, threads("io", android.os.Process.THREAD_PRIORITY_DEFAULT));
    /** Network work (images, refresh, article fetches), kept apart and below the UI's priority. */
    public final ExecutorService net = Executors.newFixedThreadPool(4, backgroundThreads("net"));

    /** Named worker threads below the UI thread's priority, so background work never competes with frames. */
    static ThreadFactory backgroundThreads(String name) {
        return threads(name, android.os.Process.THREAD_PRIORITY_BACKGROUND);
    }

    private static ThreadFactory threads(final String name, final int priority) {
        return new ThreadFactory() {
            private final AtomicInteger n = new AtomicInteger();

            @Override
            public Thread newThread(final Runnable r) {
                Thread t = new Thread(new Runnable() {
                    @Override
                    public void run() {
                        android.os.Process.setThreadPriority(priority);
                        r.run();
                    }
                }, name + "-" + n.incrementAndGet());
                t.setDaemon(true);
                return t;
            }
        };
    }

    @Override
    public void onCreate() {
        super.onCreate();
        I = this;
        ErrorLog.install(this);
        prefs = new Prefs(this);
        icons = new IconStore(this);
        apps = new AppRepo(this);
        feedDb = new FeedDb(this);
        images = new ImageLoader(this);
        // Scheduling and reposting the optional notification need not block the initial Home frame.
        main.postDelayed(new Runnable() { public void run() {
            FeedSync.schedule(LauncherApp.this);
            NoteBar.sync(LauncherApp.this);
        } }, 500L);
    }

    /**
     * Gives memory back when the system asks. Article images go first; rendered icons only when
     * memory is critical, since redrawing them is what makes returning Home feel slow.
     */
    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (images != null) images.trim(level);
        if (icons != null && level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE) icons.trim();
    }
}
