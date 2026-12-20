package app.personal.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowSystemClock;

import java.time.Duration;

/*
 * Counts how often Prism's moving Moonglass effects ask to be redrawn, on a simulated display, with no phone:
 *
 *   tools/screen-shots/shots.sh /tmp/out FrameCount
 *
 * Each effect is drawn into a bitmap the way a view would draw it; when it schedules its next frame, the
 * simulated display redraws it on the first vsync at or after that time. Prints, for each effect, the frames drawn
 * in a minute and the gaps between them, at 60 and 120 Hz. A still effect draws once; a moving one should keep
 * even gaps (all the same number of vsyncs), since uneven gaps are what a stutter looks like.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FrameCount {

    /** Stands in for the view a drawable sits on. */
    static final class Host implements Drawable.Callback {
        boolean dirty = true;
        Runnable task;
        long due = -1;

        @Override public void invalidateDrawable(Drawable who) { dirty = true; }
        @Override public void scheduleDrawable(Drawable who, Runnable what, long when) { task = what; due = when; }
        @Override public void unscheduleDrawable(Drawable who, Runnable what) { if (task == what) due = -1; }
    }

    static String run(String name, Drawable d, int w, int h, double hz, long ms, long lateMs) {
        Host host = new Host();
        d.setCallback(host);
        d.setBounds(0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        double vsync = 1000.0 / hz;
        long start = SystemClock.uptimeMillis();
        int frames = 0, n = 0;
        long last = -1;
        java.util.TreeMap<Long, Integer> gaps = new java.util.TreeMap<Long, Integer>();
        java.util.Random rnd = new java.util.Random(1);
        for (double t = 0; t < ms; t += vsync) {
            long now = start + Math.round(t);
            ShadowSystemClock.advanceBy(Duration.ofMillis(Math.max(0, now - SystemClock.uptimeMillis())));
            if (host.due >= 0 && host.due <= now) {
                host.due = -1;
                host.task.run();
            }
            if (!host.dirty) continue;
            host.dirty = false;
            // the main thread reaches draw() a little after the vsync, by a varying amount
            long late = lateMs > 0 ? rnd.nextInt((int) lateMs + 1) : 0;
            ShadowSystemClock.advanceBy(Duration.ofMillis(late));
            d.draw(c);
            frames++;
            if (last >= 0) {
                long v = Math.round((now - last) / vsync); // the gap in vsyncs
                if (v <= 8) {
                    Integer k = gaps.get(v);
                    gaps.put(v, k == null ? 1 : k + 1);
                } else n++; // a rest between passes
            }
            last = now;
        }
        StringBuilder g = new StringBuilder();
        for (java.util.Map.Entry<Long, Integer> e : gaps.entrySet()) g.append(' ').append(e.getValue()).append('x').append(e.getKey());
        String line = String.format("FRAMES %-8s %3.0f Hz: %5d frames in %ds; gaps in vsyncs:%s; rests: %d", name, hz, frames,
                ms / 1000, g, n);
        System.out.println(line);
        return line;
    }

    @Test
    public void count() throws Exception {
        float dp = RuntimeEnvironment.getApplication().getResources().getDisplayMetrics().density;
        int sw = Math.round(411 * dp), sh = Math.round(891 * dp);
        for (double hz : new double[]{60, 120}) {
            run("shimmer", new Moon.Shimmer(100 * dp), Math.round(320 * dp), Math.round(52 * dp), hz, 60000, 6);
            try {
                Moon.class.getDeclaredMethod("arrived").invoke(null); // 5.1.1: the glare passes once as a screen arrives
            } catch (NoSuchMethodException old) {
            }
            run("glare", new Moon.Glare(22 * dp), Math.round(380 * dp), Math.round(90 * dp), hz, 60000, 6);
            run("sky", new AuroraSky(RuntimeEnvironment.getApplication(), true), sw, sh, hz, 60000, 6);
        }
    }
}
