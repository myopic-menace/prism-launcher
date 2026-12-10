package app.personal.launcher;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/* loaded from: classes.dex */
public class LauncherApp extends Application {
    public static LauncherApp I;
    public AppRepo apps;
    public FeedDb feedDb;
    public IconStore icons;
    public ImageLoader images;
    public Prefs prefs;
    public final Handler main = new Handler(Looper.getMainLooper());
    public final ExecutorService io = Executors.newFixedThreadPool(4, threads("io", 0));
    public final ExecutorService net = Executors.newFixedThreadPool(4, backgroundThreads("net"));

    static ThreadFactory backgroundThreads(String str) {
        return threads(str, 10);
    }

    private static ThreadFactory threads(final String str, final int i) {
        return new ThreadFactory() { // from class: app.personal.launcher.LauncherApp.1
            private final AtomicInteger n = new AtomicInteger();

            @Override // java.util.concurrent.ThreadFactory
            public Thread newThread(final Runnable runnable) {
                Thread thread = new Thread(new Runnable() { // from class: app.personal.launcher.LauncherApp.1.1
                    @Override // java.lang.Runnable
                    public void run() {
                        Process.setThreadPriority(i);
                        runnable.run();
                    }
                }, str + "-" + this.n.incrementAndGet());
                thread.setDaemon(true);
                return thread;
            }
        };
    }

    @Override // android.app.Application
    public void onCreate() {
        super.onCreate();
        I = this;
        ErrorLog.install(this);
        this.prefs = new Prefs(this);
        this.icons = new IconStore(this);
        this.apps = new AppRepo(this);
        this.feedDb = new FeedDb(this);
        this.images = new ImageLoader(this);
        FeedSync.schedule(this);
        NoteBar.sync(this);
    }

    @Override // android.app.Application, android.content.ComponentCallbacks2
    public void onTrimMemory(int i) {
        super.onTrimMemory(i);
        if (this.images != null) {
            this.images.trim(i);
        }
        if (this.icons == null || i < 80) {
            return;
        }
        this.icons.trim();
    }
}
