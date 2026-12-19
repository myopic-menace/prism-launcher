package app.personal.launcher;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Comparator;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * Rendered icons kept on storage between runs (4.6). Drawing an icon means opening the app's own
 * package, reading its art and working it into glass, pixel by pixel; after Android has closed
 * Prism (a reboot, a heavy game) every icon on Home used to be drawn again before Home could show.
 * Now a finished icon is also written here, and read back, exactly as it was drawn, the next time.
 *
 * One small file per icon in the app's cache folder (Android may empty it; the icon is then simply
 * drawn again). The file holds the full cache key it was made for and its pixels, deflated. A file
 * that is damaged, cut short, or made for another key or size is never used and is removed.
 * No Android classes here, so the format and the housekeeping are tested on a computer
 * (tests/IconDiskTest.java).
 */
final class IconDisk {
    /** "PRI" and a format number: raise it if the layout below changes. */
    static final int MAGIC = 0x50524901;
    static final String EXT = ".pi";
    /** Roughly Home plus the drawer, twice over (light and dark, or an old colour scheme). */
    static final int MAX_FILES = 900;
    static final long MAX_BYTES = 40L * 1024 * 1024;

    static final class Entry {
        final byte[] pixels;
        final boolean glass;

        Entry(byte[] pixels, boolean glass) {
            this.pixels = pixels;
            this.glass = glass;
        }
    }

    private final File dir;

    IconDisk(File dir) {
        this.dir = dir;
    }

    // ------------------------------------------------------------------ names

    /** FNV-1a over the string's characters, as 16 hex digits. */
    static String hash(String s) {
        long h = 0xcbf29ce484222325L;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            h ^= ch & 0xff;
            h *= 0x100000001b3L;
            h ^= ch >>> 8;
            h *= 0x100000001b3L;
        }
        String x = Long.toHexString(h);
        return "0000000000000000".substring(x.length()) + x;
    }

    /** Package first, then the app within it, then the exact look: so one app or one package can be dropped by prefix. */
    static String name(String pkg, String component, String key) {
        return hash(pkg) + "-" + hash(component) + "-" + hash(key) + EXT;
    }

    // ------------------------------------------------------------------ format

    /** The file for an icon of w by h pixels (4 bytes each, as the bitmap holds them). */
    static byte[] encode(String key, int w, int h, boolean glass, byte[] pixels) throws IOException {
        if (w <= 0 || h <= 0 || pixels == null || pixels.length != w * h * 4) throw new IOException("bad icon");
        byte[] k = key.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(pixels.length / 3 + k.length + 32);
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(MAGIC);
        out.writeInt(k.length);
        out.write(k);
        out.writeInt(w);
        out.writeInt(h);
        out.writeByte(glass ? 1 : 0);
        Deflater d = new Deflater(Deflater.BEST_SPEED);
        try {
            d.setInput(pixels);
            d.finish();
            byte[] buf = new byte[16384];
            while (!d.finished()) {
                int n = d.deflate(buf);
                out.write(buf, 0, n);
            }
        } finally {
            d.end();
        }
        out.flush();
        return bytes.toByteArray();
    }

    /** The icon in a file, or null unless it is whole and was made for exactly this key and size. */
    static Entry decode(byte[] file, String key, int w, int h) {
        if (file == null || w <= 0 || h <= 0) return null;
        try {
            DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(file));
            if (in.readInt() != MAGIC) return null;
            int kl = in.readInt();
            byte[] want = key.getBytes(StandardCharsets.UTF_8);
            if (kl != want.length) return null;
            byte[] k = new byte[kl];
            in.readFully(k);
            if (!Arrays.equals(k, want)) return null;
            if (in.readInt() != w || in.readInt() != h) return null;
            int flags = in.readUnsignedByte();
            if (flags > 1) return null;
            int at = 4 + 4 + kl + 4 + 4 + 1;
            byte[] px = new byte[w * h * 4];
            Inflater inf = new Inflater();
            try {
                inf.setInput(file, at, file.length - at);
                int got = 0;
                while (got < px.length) {
                    int n = inf.inflate(px, got, px.length - got);
                    if (n == 0) break; // out of input (cut short) or needs a dictionary: not ours
                    got += n;
                }
                if (got != px.length) return null;
                // exactly the pixels: no more of them, the stream properly ended, nothing after it
                if (!inf.finished() && (inf.inflate(new byte[1]) != 0 || !inf.finished())) return null;
                if (inf.getRemaining() != 0) return null;
            } finally {
                inf.end();
            }
            return new Entry(px, flags == 1);
        } catch (IOException e) {
            return null;
        } catch (DataFormatException e) {
            return null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ files

    /** The stored icon, or null. A file that can't be used is removed. */
    Entry read(String pkg, String component, String key, int w, int h) {
        File f = new File(dir, name(pkg, component, key));
        byte[] data;
        try {
            long len = f.length();
            if (len <= 0) return null; // not there (the usual miss): one cheap look
            if (len > 64L * 1024 * 1024) {
                f.delete();
                return null;
            }
            data = new byte[(int) len];
            FileInputStream in = new FileInputStream(f);
            try {
                int got = 0;
                while (got < data.length) {
                    int n = in.read(data, got, data.length - got);
                    if (n < 0) break;
                    got += n;
                }
                if (got != data.length) data = null;
            } finally {
                in.close();
            }
        } catch (IOException e) {
            return null;
        } catch (RuntimeException e) {
            return null;
        }
        Entry en = decode(data, key, w, h);
        if (en == null) f.delete();
        return en;
    }

    /** Writes an icon: to a side file first, renamed into place, so a half-written icon is never read. */
    boolean write(String pkg, String component, String key, int w, int h, boolean glass, byte[] pixels) {
        try {
            byte[] data = encode(key, w, h, glass, pixels);
            if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) return false;
            File f = new File(dir, name(pkg, component, key));
            File tmp = new File(dir, f.getName() + ".tmp");
            FileOutputStream out = new FileOutputStream(tmp);
            try {
                out.write(data);
            } finally {
                out.close();
            }
            if (!tmp.renameTo(f)) {
                tmp.delete();
                return false;
            }
            return true;
        } catch (IOException e) {
            return false;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Every stored icon. */
    void clear() {
        remove("");
    }

    /** One app's icons (its icon was customised). */
    void evictComponent(String pkg, String component) {
        remove(hash(pkg) + "-" + hash(component) + "-");
    }

    /** Every icon of a package (it was installed, updated or changed). */
    void evictPackage(String pkg) {
        remove(hash(pkg) + "-");
    }

    private void remove(String prefix) {
        try {
            String[] names = dir.list();
            if (names == null) return;
            for (String n : names) if (n.startsWith(prefix)) new File(dir, n).delete();
        } catch (RuntimeException ignored) {
        }
    }

    /**
     * Housekeeping, off the main thread: drops leftovers of interrupted writes and, past the
     * limits, the icons written longest ago (old colour schemes, apps since removed).
     */
    void prune() {
        prune(MAX_FILES, MAX_BYTES);
    }

    void prune(int maxFiles, long maxBytes) {
        try {
            File[] all = dir.listFiles();
            if (all == null) return;
            long now = System.currentTimeMillis();
            java.util.ArrayList<File> keep = new java.util.ArrayList<File>();
            final java.util.HashMap<File, long[]> info = new java.util.HashMap<File, long[]>();
            long total = 0;
            for (File f : all) {
                String n = f.getName();
                long mod = f.lastModified(), len = f.length();
                if (!n.endsWith(EXT)) {
                    // a side file from a write that never finished; one in progress is seconds old
                    if (now - mod > 60000L || mod > now) f.delete();
                    continue;
                }
                info.put(f, new long[]{mod, len});
                keep.add(f);
                total += len;
            }
            if (keep.size() <= maxFiles && total <= maxBytes) return;
            java.util.Collections.sort(keep, new Comparator<File>() {
                @Override
                public int compare(File a, File b) {
                    int c = Long.compare(info.get(a)[0], info.get(b)[0]);
                    return c != 0 ? c : a.getName().compareTo(b.getName());
                }
            });
            int count = keep.size();
            for (int i = 0; i < keep.size() && (count > maxFiles || total > maxBytes); i++) {
                File f = keep.get(i);
                if (f.delete()) {
                    count--;
                    total -= info.get(f)[1];
                }
            }
        } catch (RuntimeException ignored) {
        }
    }
}
