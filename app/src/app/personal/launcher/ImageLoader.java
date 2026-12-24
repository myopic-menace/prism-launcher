package app.personal.launcher;

import android.content.ComponentCallbacks2;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Memory + disk image cache for feed images. Main-thread API; fetching and decoding happen on `net`. */
public final class ImageLoader {
    public interface Callback {
        /** @param b the image, or null if it could not be loaded (or is a tracking pixel). */
        void onLoaded(Bitmap b);
    }

    /** Disk cache limits: old images go first, then the oldest until it fits. */
    private static final long DISK_MAX_BYTES = 50L * 1024 * 1024, DISK_MAX_AGE = 14L * 24 * 3600 * 1000;

    private final File dir;
    private final android.util.LruCache<String, Bitmap> mem;
    private final Map<String, List<Callback>> pending = new HashMap<String, List<Callback>>();
    /** A picture that isn't one is left alone for a while; one that only could not be reached is asked for again soon. */
    private static final long BAD_MS = 10 * 60 * 1000L, UNREACHED_MS = 20 * 1000L;
    /** Images that failed recently, with when they may be tried again. */
    private final Map<String, Long> failed = new HashMap<String, Long>();
    /** Striped locks so one address is never downloaded twice at once. */
    private final Object[] locks = new Object[32];

    public ImageLoader(Context c) {
        dir = new File(c.getCacheDir(), "img");
        dir.mkdirs();
        for (int i = 0; i < locks.length; i++) locks[i] = new Object();
        int size = (int) Math.min(16L * 1024 * 1024, Runtime.getRuntime().maxMemory() / 8);
        mem = new android.util.LruCache<String, Bitmap>(size) {
            @Override
            protected int sizeOf(String k, Bitmap b) {
                return b.getAllocationByteCount();
            }
        };
    }

    private static String key(String url, int w) {
        return url + "@" + w;
    }

    private static String sha1(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-1").digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder(40);
            for (byte b : d) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(s.hashCode());
        }
    }

    public Bitmap peek(String url, int w) {
        return mem.get(key(url, w));
    }

    /** Called from {@link LauncherApp#onTrimMemory}. */
    public void trim(int level) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) mem.evictAll();
        else if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) mem.trimToSize(mem.maxSize() / 2);
    }

    /** @param reqW the width in pixels the image will be shown at */
    public void load(final String url, final int reqW, Callback cb) {
        final String k = key(url, reqW);
        Bitmap b = mem.get(k);
        if (b != null) {
            cb.onLoaded(b);
            return;
        }
        Long when = failed.get(k);
        if (when != null) {
            if (System.currentTimeMillis() < when) {
                cb.onLoaded(null);
                return;
            }
            failed.remove(k);
        }
        List<Callback> l = pending.get(k);
        if (l != null) {
            l.add(cb);
            return;
        }
        l = new ArrayList<Callback>();
        l.add(cb);
        pending.put(k, l);
        LauncherApp.I.net.execute(new Runnable() {
            @Override
            public void run() {
                final boolean[] unreached = {false};
                final Bitmap bmp = fetch(url, reqW, unreached);
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        List<Callback> cbs = pending.remove(k);
                        if (bmp == null) {
                            if (failed.size() > 500) failed.clear();
                            failed.put(k, System.currentTimeMillis() + (unreached[0] ? UNREACHED_MS : BAD_MS));
                            if (cbs != null) for (Callback c : cbs) c.onLoaded(null);
                            return;
                        }
                        mem.put(k, bmp);
                        if (cbs != null) for (Callback c : cbs) c.onLoaded(bmp);
                    }
                });
            }
        });
    }

    /**
     * The image right away, downloading it if needed: for background work only (a notification's
     * thumbnail). Null if it can't be had. The memory cache is shared with the screen.
     */
    public Bitmap loadNow(String url, int reqW) {
        String k = key(url, reqW);
        Bitmap b = mem.get(k);
        if (b != null) return b;
        b = fetch(url, reqW, new boolean[1]);
        if (b != null) mem.put(k, b);
        return b;
    }

    /** Forgets which pictures failed, so a refresh by hand tries them again now. */
    void retryFailed() {
        failed.clear();
    }

    /**
     * Loads into an ImageView; the view's tag guards against recycling races. Hides the view if it
     * fails. A picture already in memory shows at once; one that had to be fetched fades in. The
     * fade is on the picture itself, never the view's alpha, which belongs to the caller (read
     * articles dim their thumbnails; until 5.1.1 a cached picture reset that and flickered bright).
     */
    public void into(final ImageView iv, final String url, int reqW) {
        iv.setTag(url);
        Bitmap b = peek(url, reqW);
        if (b != null) {
            iv.setImageBitmap(b);
            return;
        }
        iv.setImageDrawable(null);
        load(url, reqW, new Callback() {
            @Override
            public void onLoaded(Bitmap bmp) {
                if (!url.equals(iv.getTag())) return;
                if (bmp == null) {
                    iv.setVisibility(android.view.View.GONE);
                    return;
                }
                if (!iv.isShown() || !android.animation.ValueAnimator.areAnimatorsEnabled()) {
                    iv.setImageBitmap(bmp);
                    return;
                }
                final android.graphics.drawable.BitmapDrawable d =
                        new android.graphics.drawable.BitmapDrawable(iv.getResources(), bmp);
                d.setAlpha(0);
                iv.setImageDrawable(d);
                android.animation.ValueAnimator va = android.animation.ValueAnimator.ofInt(0, 255);
                va.setDuration(180);
                va.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
                    @Override
                    public void onAnimationUpdate(android.animation.ValueAnimator a) {
                        d.setAlpha((Integer) a.getAnimatedValue());
                    }
                });
                va.start();
            }
        });
    }

    /** Thrown for images too small to show (tracking pixels); the file itself is fine. */
    private static final class TooSmall extends RuntimeException {
        TooSmall() {
            super("too small", null, false, false);
        }
    }

    /** @param unreached set to true when it failed because the connection did */
    private Bitmap fetch(String url, final int reqW, boolean[] unreached) {
        File f = new File(dir, sha1(url));
        try {
            // one download per address, written to a temp file and renamed so nobody reads half a file
            synchronized (locks[(url.hashCode() & 0x7fffffff) % locks.length]) {
                if (!f.exists() || f.length() == 0) {
                    FeedFetcher.Response r = FeedFetcher.getTwice(url, 8000000);
                    File tmp = new File(dir, f.getName() + ".part");
                    FileOutputStream out = new FileOutputStream(tmp);
                    try {
                        out.write(r.body);
                    } finally {
                        out.close();
                    }
                    if (!tmp.renameTo(f)) {
                        tmp.delete();
                        return null;
                    }
                }
            }
            // decode straight to the size it will be shown at (and never absurdly tall)
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(f), new ImageDecoder.OnHeaderDecodedListener() {
                @Override
                public void onHeaderDecoded(ImageDecoder d, ImageDecoder.ImageInfo info, ImageDecoder.Source s) {
                    int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                    // tracking pixels, spacers and tiny emoji images are not worth showing
                    if (w < 48 || h < 32) throw new TooSmall();
                    float scale = Math.min(1f, Math.min(reqW / (float) w, reqW * 3f / h));
                    if (scale < 1f) d.setTargetSize(Math.max(1, Math.round(w * scale)), Math.max(1, Math.round(h * scale)));
                }
            });
        } catch (Throwable e) {
            unreached[0] = FeedFetcher.unreached(e);
            // not an image (an error page saved in its place, or a cut-off download): drop it so a
            // later try downloads it again, instead of failing on the same file for two weeks
            if (!isTooSmall(e) && f.exists()) f.delete();
            return null;
        }
    }

    private static boolean isTooSmall(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) if (t instanceof TooSmall) return true;
        return false;
    }

    /** Keeps the disk cache from growing forever. Runs on a background thread after a refresh. */
    public void pruneDisk() {
        File[] files = dir.listFiles();
        if (files == null) return;
        long now = System.currentTimeMillis(), total = 0;
        List<File> keep = new ArrayList<File>();
        for (File f : files) {
            if (now - f.lastModified() > DISK_MAX_AGE) f.delete();
            else {
                keep.add(f);
                total += f.length();
            }
        }
        if (total <= DISK_MAX_BYTES) return;
        File[] arr = keep.toArray(new File[0]);
        Arrays.sort(arr, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return Long.compare(a.lastModified(), b.lastModified());
            }
        });
        for (File f : arr) {
            if (total <= DISK_MAX_BYTES * 3 / 4) break;
            total -= f.length();
            f.delete();
        }
    }
}
