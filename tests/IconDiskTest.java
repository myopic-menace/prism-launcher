import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for the stored-icon files (IconDisk.java), run on a computer:
 *
 *     javac -d /tmp/icondisk app/src/app/personal/launcher/IconDisk.java tests/IconDiskTest.java
 *     java -cp /tmp/icondisk IconDiskTest
 *
 * What must hold: an icon comes back bit for bit; a file is only ever used for the exact key and
 * size it was written for; anything damaged or cut short is refused and removed, never shown;
 * dropping one app, one package or everything removes exactly those; housekeeping removes the
 * oldest first and leaves a write in progress alone.
 */
public class IconDiskTest {
    static int n, failed;

    static void check(String name, boolean ok) {
        n++;
        if (!ok) {
            failed++;
            System.out.println("FAIL " + name);
        } else System.out.println("  ok " + name);
    }

    // IconDisk is package-private in app.personal.launcher: reach it by reflection
    static Class<?> D;
    static Object disk(File dir) throws Exception {
        Constructor<?> c = D.getDeclaredConstructor(File.class);
        c.setAccessible(true);
        return c.newInstance(dir);
    }
    static Object call(Object on, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = D.getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(on, args);
    }
    static final Class<?>[] RW = {String.class, String.class, String.class, int.class, int.class};
    static Object read(Object d, String pkg, String comp, String key, int w, int h) throws Exception {
        return call(d, "read", RW, pkg, comp, key, w, h);
    }
    static boolean write(Object d, String pkg, String comp, String key, int w, int h, boolean glass, byte[] px) throws Exception {
        return (Boolean) call(d, "write", new Class<?>[]{String.class, String.class, String.class, int.class, int.class, boolean.class, byte[].class},
                pkg, comp, key, w, h, glass, px);
    }
    static byte[] pixels(Object entry) throws Exception {
        Field f = entry.getClass().getDeclaredField("pixels");
        f.setAccessible(true);
        return (byte[]) f.get(entry);
    }
    static boolean glass(Object entry) throws Exception {
        Field f = entry.getClass().getDeclaredField("glass");
        f.setAccessible(true);
        return f.getBoolean(entry);
    }
    static String name(String pkg, String comp, String key) throws Exception {
        return (String) call(null, "name", new Class<?>[]{String.class, String.class, String.class}, pkg, comp, key);
    }

    static byte[] icon(int size, long seed) {
        // like a real icon: mostly clear, a soft-edged tile, some noise in the glyph
        byte[] px = new byte[size * size * 4];
        Random r = new Random(seed);
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            int i = (y * size + x) * 4;
            boolean in = x > size / 8 && x < size * 7 / 8 && y > size / 8 && y < size * 7 / 8;
            if (!in) continue;
            px[i] = (byte) (40 + y); px[i + 1] = (byte) (60 + x); px[i + 2] = (byte) (r.nextInt(256)); px[i + 3] = (byte) (x % 7 == 0 ? r.nextInt(256) : 255);
        }
        return px;
    }

    public static void main(String[] a) throws Exception {
        D = Class.forName("app.personal.launcher.IconDisk");
        File dir = Files.createTempDirectory("icondisk").toFile();
        File sub = new File(dir, "icons"); // not there yet: the first write makes it
        Object d = disk(sub);
        String pkg = "com.example.mail", comp = "com.example.mail/.Main|0", key = comp + "#v1a2b#2#1#0#168#tabc|p4600|o1f";
        byte[] px = icon(168, 1);

        check("nothing stored yet reads as nothing", read(d, pkg, comp, key, 168, 168) == null);
        check("an icon is written", write(d, pkg, comp, key, 168, 168, true, px));
        Object back = read(d, pkg, comp, key, 168, 168);
        check("and comes back bit for bit, with its glass mark", back != null && Arrays.equals(pixels(back), px) && glass(back));
        File f = new File(sub, name(pkg, comp, key));
        check("stored smaller than the raw pixels", f.length() > 0 && f.length() < px.length / 2);
        check("no side file is left behind", sub.list().length == 1);

        check("without the glass mark", write(d, pkg, comp, key + "x", 168, 168, false, px) && !glass(read(d, pkg, comp, key + "x", 168, 168)));
        check("fully clear and fully random icons survive too",
                write(d, pkg, comp, "clear", 64, 64, false, new byte[64 * 64 * 4]) && Arrays.equals(pixels(read(d, pkg, comp, "clear", 64, 64)), new byte[64 * 64 * 4])
                && roundTripRandom(d));
        check("wrong pixel count is refused at writing", !write(d, pkg, comp, "bad", 168, 168, false, new byte[10]));

        // a file is only good for the exact key and size
        byte[] file = Files.readAllBytes(f.toPath());
        Class<?>[] DEC = {byte[].class, String.class, int.class, int.class};
        check("decodes for its own key", call(null, "decode", DEC, file, key, 168, 168) != null);
        check("refused for another key", call(null, "decode", DEC, file, key + "!", 168, 168) == null);
        check("refused for another size", call(null, "decode", DEC, file, key, 167, 168) == null && call(null, "decode", DEC, file, key, 168, 192) == null);
        // a clash of names: the bytes of one icon sitting under another icon's file name
        String other = comp + "#other";
        Files.write(new File(sub, name(pkg, comp, other)).toPath(), file);
        check("another icon's bytes under this name are refused and removed", read(d, pkg, comp, other, 168, 168) == null && !new File(sub, name(pkg, comp, other)).exists());

        // damage
        int bad = 0;
        Random r = new Random(7);
        for (int i = 0; i < 400; i++) {
            byte[] c = file.clone();
            int at = i < 40 ? i : r.nextInt(c.length);
            c[at] ^= (byte) (1 << r.nextInt(8));
            Object got = call(null, "decode", DEC, c, key, 168, 168);
            if (got != null && !Arrays.equals(pixels(got), px)) bad++;
        }
        check("a flipped bit never yields different pixels (deflate's checksum catches it)", bad == 0);
        boolean cutOk = true;
        for (int len : new int[]{0, 1, 3, 4, 8, 20, file.length / 2, file.length - 5, file.length - 1}) {
            if (call(null, "decode", DEC, Arrays.copyOf(file, len), key, 168, 168) != null) cutOk = false;
        }
        check("a file cut short at any point is refused", cutOk);
        byte[] longer = Arrays.copyOf(file, file.length + 3);
        check("a file with extra bytes after the icon is refused", call(null, "decode", DEC, longer, key, 168, 168) == null);
        check("null and empty are refused", call(null, "decode", DEC, null, key, 168, 168) == null && call(null, "decode", DEC, new byte[0], key, 168, 168) == null);
        Files.write(f.toPath(), Arrays.copyOf(file, file.length / 2));
        check("a damaged file on storage reads as nothing and is removed", read(d, pkg, comp, key, 168, 168) == null && !f.exists());

        // dropping
        for (File x : sub.listFiles()) x.delete();
        String p2 = "com.example.maps", c2a = p2 + "/.A|0", c2b = p2 + "/.B|0";
        write(d, pkg, comp, "k1", 8, 8, false, new byte[256]);
        write(d, pkg, comp, "k2", 8, 8, false, new byte[256]);
        write(d, p2, c2a, "k1", 8, 8, false, new byte[256]);
        write(d, p2, c2b, "k1", 8, 8, false, new byte[256]);
        call(d, "evictComponent", new Class<?>[]{String.class, String.class}, p2, c2a);
        check("dropping one app leaves its neighbours", read(d, p2, c2a, "k1", 8, 8) == null && read(d, p2, c2b, "k1", 8, 8) != null && read(d, pkg, comp, "k1", 8, 8) != null);
        call(d, "evictPackage", new Class<?>[]{String.class}, pkg);
        check("dropping a package drops all its icons and nothing else", read(d, pkg, comp, "k1", 8, 8) == null && read(d, pkg, comp, "k2", 8, 8) == null && read(d, p2, c2b, "k1", 8, 8) != null);
        call(d, "clear", new Class<?>[0]);
        check("clearing drops everything", sub.list().length == 0);
        check("a package named like the start of another is a different package", !name("com.a", "com.a/.M|0", "k").split("-")[0].equals(name("com.ab", "com.ab/.M|0", "k").split("-")[0]));

        // housekeeping
        long now = System.currentTimeMillis();
        for (int i = 0; i < 10; i++) {
            write(d, "p" + i, "c" + i, "k", 8, 8, false, new byte[256]);
            new File(sub, name("p" + i, "c" + i, "k")).setLastModified(now - (10 - i) * 86400000L); // p0 oldest
        }
        File stale = new File(sub, "x.pi.tmp"), fresh = new File(sub, "y.pi.tmp");
        new FileOutputStream(stale).close();
        new FileOutputStream(fresh).close();
        stale.setLastModified(now - 3600000L);
        call(d, "prune", new Class<?>[]{int.class, long.class}, 100, 1L << 40);
        check("under the limits nothing finished is removed", read(d, "p0", "c0", "k", 8, 8) != null && sub.list().length == 11);
        check("an abandoned side file goes, one being written stays", !stale.exists() && fresh.exists());
        call(d, "prune", new Class<?>[]{int.class, long.class}, 4, 1L << 40);
        boolean oldestGone = true, newestKept = true;
        for (int i = 0; i < 6; i++) if (new File(sub, name("p" + i, "c" + i, "k")).exists()) oldestGone = false;
        for (int i = 6; i < 10; i++) if (!new File(sub, name("p" + i, "c" + i, "k")).exists()) newestKept = false;
        check("over the count, the oldest go first", oldestGone && newestKept);
        long one = new File(sub, name("p9", "c9", "k")).length();
        call(d, "prune", new Class<?>[]{int.class, long.class}, 100, one * 2);
        check("over the size, down to what fits, newest kept", new File(sub, name("p9", "c9", "k")).exists() && new File(sub, name("p8", "c8", "k")).exists() && !new File(sub, name("p7", "c7", "k")).exists());
        Object none = disk(new File(dir, "never-made"));
        call(none, "prune", new Class<?>[0]);
        call(none, "clear", new Class<?>[0]);
        check("a folder that was never made is fine", read(none, "a", "b", "c", 8, 8) == null);

        for (File x : sub.listFiles()) x.delete();
        sub.delete();
        dir.delete();
        System.out.println();
        System.out.println(n + " stored-icon checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    static boolean roundTripRandom(Object d) throws Exception {
        Random r = new Random(3);
        for (int s : new int[]{1, 7, 96, 192, 256}) {
            byte[] px = new byte[s * s * 4];
            r.nextBytes(px);
            if (!write(d, "r", "r/" + s, "k" + s, s, s, s % 2 == 0, px)) return false;
            Object e = read(d, "r", "r/" + s, "k" + s, s, s);
            if (e == null || !Arrays.equals(pixels(e), px) || glass(e) != (s % 2 == 0)) return false;
        }
        return true;
    }
}
