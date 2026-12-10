package app.personal.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.util.LruCache;
import android.widget.ImageView;
import app.personal.launcher.FeedFetcher;
import java.io.File;
import java.io.FileOutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/* loaded from: classes.dex */
public final class ImageLoader {
    private static final long DISK_MAX_AGE = 1209600000;
    private static final long DISK_MAX_BYTES = 52428800;
    private final File dir;
    private final LruCache<String, Bitmap> mem;
    private final Map<String, List<Callback>> pending = new HashMap();
    private final Map<String, Long> failed = new HashMap();
    private final Object[] locks = new Object[32];

    public interface Callback {
        void onLoaded(Bitmap bitmap);
    }

    private static final class TooSmall extends RuntimeException {
        TooSmall() {
            super("too small", null, false, false);
        }
    }

    public ImageLoader(Context context) {
        this.dir = new File(context.getCacheDir(), "img");
        this.dir.mkdirs();
        for (int i = 0; i < this.locks.length; i++) {
            this.locks[i] = new Object();
        }
        this.mem = new LruCache<String, Bitmap>((int) Math.min(16777216L, Runtime.getRuntime().maxMemory() / 8)) { // from class: app.personal.launcher.ImageLoader.1
            /* JADX INFO: Access modifiers changed from: protected */
            @Override // android.util.LruCache
            public int sizeOf(String str, Bitmap bitmap) {
                return bitmap.getAllocationByteCount();
            }
        };
    }

    /* JADX INFO: Access modifiers changed from: private */
    public Bitmap fetch(String str, final int i) {
        File file = new File(this.dir, sha1(str));
        try {
            synchronized (this.locks[(str.hashCode() & Integer.MAX_VALUE) % this.locks.length]) {
                if (!file.exists() || file.length() == 0) {
                    FeedFetcher.Response response = FeedFetcher.get(str, null, null, 8000000);
                    File file2 = new File(this.dir, file.getName() + ".part");
                    FileOutputStream fileOutputStream = new FileOutputStream(file2);
                    try {
                        fileOutputStream.write(response.body);
                        fileOutputStream.close();
                        if (!file2.renameTo(file)) {
                            file2.delete();
                            return null;
                        }
                    } catch (Throwable th) {
                        fileOutputStream.close();
                        throw th;
                    }
                }
                return ImageDecoder.decodeBitmap(ImageDecoder.createSource(file), new ImageDecoder.OnHeaderDecodedListener() { // from class: app.personal.launcher.ImageLoader.4
                    @Override // android.graphics.ImageDecoder.OnHeaderDecodedListener
                    public void onHeaderDecoded(ImageDecoder imageDecoder, ImageDecoder.ImageInfo imageInfo, ImageDecoder.Source source) {
                        int width = imageInfo.getSize().getWidth();
                        int height = imageInfo.getSize().getHeight();
                        if (width < 48 || height < 32) {
                            throw new TooSmall();
                        }
                        float min = Math.min(1.0f, Math.min(i / width, (i * 3.0f) / height));
                        if (min < 1.0f) {
                            imageDecoder.setTargetSize(Math.max(1, Math.round(width * min)), Math.max(1, Math.round(height * min)));
                        }
                    }
                });
            }
        } catch (Throwable th2) {
            if (isTooSmall(th2) || !file.exists()) {
                return null;
            }
            file.delete();
            return null;
        }
    }

    private static boolean isTooSmall(Throwable th) {
        while (th != null) {
            if (th instanceof TooSmall) {
                return true;
            }
            th = th.getCause();
        }
        return false;
    }

    private static String key(String str, int i) {
        return str + "@" + i;
    }

    private static String sha1(String str) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1").digest(str.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder(40);
            for (byte b : digest) {
                sb.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(str.hashCode());
        }
    }

    public void into(final ImageView imageView, final String str, int i) {
        imageView.setTag(str);
        Bitmap peek = peek(str, i);
        if (peek != null) {
            imageView.setImageBitmap(peek);
            imageView.setAlpha(1.0f);
        } else {
            imageView.setImageDrawable(null);
            load(str, i, new Callback() { // from class: app.personal.launcher.ImageLoader.3
                @Override // app.personal.launcher.ImageLoader.Callback
                public void onLoaded(Bitmap bitmap) {
                    if (str.equals(imageView.getTag())) {
                        if (bitmap == null) {
                            imageView.setVisibility(8);
                            return;
                        }
                        imageView.setImageBitmap(bitmap);
                        imageView.setAlpha(0.0f);
                        imageView.animate().alpha(1.0f).setDuration(180L).start();
                    }
                }
            });
        }
    }

    public void load(final String str, final int i, Callback callback) {
        final String key = key(str, i);
        Bitmap bitmap = this.mem.get(key);
        if (bitmap != null) {
            callback.onLoaded(bitmap);
            return;
        }
        Long l = this.failed.get(key);
        if (l != null) {
            if (System.currentTimeMillis() - l.longValue() < 600000) {
                callback.onLoaded(null);
                return;
            }
            this.failed.remove(key);
        }
        List<Callback> list = this.pending.get(key);
        if (list != null) {
            list.add(callback);
            return;
        }
        ArrayList arrayList = new ArrayList();
        arrayList.add(callback);
        this.pending.put(key, arrayList);
        LauncherApp.I.net.execute(new Runnable() { // from class: app.personal.launcher.ImageLoader.2
            @Override // java.lang.Runnable
            public void run() {
                final Bitmap fetch = ImageLoader.this.fetch(str, i);
                LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.ImageLoader.2.1
                    @Override // java.lang.Runnable
                    public void run() {
                        List list2 = (List) ImageLoader.this.pending.remove(key);
                        if (fetch != null) {
                            ImageLoader.this.mem.put(key, fetch);
                            if (list2 != null) {
                                Iterator it = list2.iterator();
                                while (it.hasNext()) {
                                    ((Callback) it.next()).onLoaded(fetch);
                                }
                                return;
                            }
                            return;
                        }
                        if (ImageLoader.this.failed.size() > 500) {
                            ImageLoader.this.failed.clear();
                        }
                        ImageLoader.this.failed.put(key, Long.valueOf(System.currentTimeMillis()));
                        if (list2 != null) {
                            Iterator it2 = list2.iterator();
                            while (it2.hasNext()) {
                                ((Callback) it2.next()).onLoaded(null);
                            }
                        }
                    }
                });
            }
        });
    }

    public Bitmap loadNow(String str, int i) {
        String key = key(str, i);
        Bitmap bitmap = this.mem.get(key);
        if (bitmap == null && (bitmap = fetch(str, i)) != null) {
            this.mem.put(key, bitmap);
        }
        return bitmap;
    }

    public Bitmap peek(String str, int i) {
        return this.mem.get(key(str, i));
    }

    public void pruneDisk() {
        long length;
        File[] listFiles = this.dir.listFiles();
        if (listFiles == null) {
            return;
        }
        long currentTimeMillis = System.currentTimeMillis();
        long j = 0;
        ArrayList arrayList = new ArrayList();
        int length2 = listFiles.length;
        int i = 0;
        while (i < length2) {
            File file = listFiles[i];
            if (currentTimeMillis - file.lastModified() > DISK_MAX_AGE) {
                file.delete();
                length = j;
            } else {
                arrayList.add(file);
                length = file.length() + j;
            }
            i++;
            j = length;
        }
        if (j > DISK_MAX_BYTES) {
            File[] fileArr = (File[]) arrayList.toArray(new File[0]);
            Arrays.sort(fileArr, new Comparator<File>() { // from class: app.personal.launcher.ImageLoader.5
                @Override // java.util.Comparator
                public int compare(File file2, File file3) {
                    return Long.compare(file2.lastModified(), file3.lastModified());
                }
            });
            for (File file2 : fileArr) {
                if (j <= 39321600) {
                    return;
                }
                j -= file2.length();
                file2.delete();
            }
        }
    }

    public void trim(int i) {
        if (i >= 40) {
            this.mem.evictAll();
        } else if (i >= 10) {
            this.mem.trimToSize(this.mem.maxSize() / 2);
        }
    }
}
