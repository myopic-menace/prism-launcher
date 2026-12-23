package app.personal.launcher;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * How the phone is tilted relative to how you have been holding it, as two numbers from -1 to 1.
 * A slowly following baseline means only movement counts: hold still and the light drifts back
 * to centre, updates stop, and the sensor is read ten times a second until the phone moves again.
 */
final class Tilt implements SensorEventListener {
    static final Tilt I = new Tilt();

    /** Smoothed tilt: x is left/right lean, y forward/back. */
    volatile float x, y;

    private final Set<Object> watchers = Collections.newSetFromMap(new WeakHashMap<Object, Boolean>());
    private SensorManager sm;
    private boolean running;
    private float bx, by, sx, sy, lastX, lastY;
    private long lastT;
    private boolean primed;
    /** Home wants the tilt; the sensor itself runs only when something there follows it. */
    private boolean wanted;
    /** The phone is held still, so the sensor is read slowly. */
    private boolean slow;
    private Sensor sensor;
    /** Where the phone was when it last moved, and when that was (sensor time). */
    private float restX, restY;
    private long movedT;
    private static final long SLOW_AFTER = 2000000000L;
    /** Microseconds between readings then: soon enough that a tilt is followed without a wait. */
    private static final int SLOW = 100000;

    private Tilt() {}

    /** Something follows the tilt: the glass light, or the shimmer (which only glass icons show). */
    static boolean enabled() {
        Prefs p = LauncherApp.I.prefs;
        return p.tilt() || (p.shimmer() > 0 && p.iconMode() == Prefs.ICON_GLASS);
    }

    /** Views and drawables to redraw when the tilt changes (held weakly). */
    void watch(Object viewOrDrawable) {
        watchers.add(viewOrDrawable);
        if (wanted && !running) recheck();
    }

    void unwatch(Object o) {
        if (watchers.remove(o) && running) recheck();
    }

    private void recheck() {
        LauncherApp.I.main.removeCallbacks(check);
        LauncherApp.I.main.post(check);
    }

    /** Afterwards, not at once: icons leave and come back while Home is laid out. */
    private final Runnable check = new Runnable() {
        @Override
        public void run() {
            if (!wanted || !enabled() || watchers.isEmpty()) halt();
            else if (!running) listen(false);
        }
    };

    void start(Context c) {
        if (wanted || !enabled()) return;
        if (sm == null) sm = (SensorManager) c.getApplicationContext().getSystemService(Context.SENSOR_SERVICE);
        if (sm == null) return;
        if (sensor == null) sensor = sm.getDefaultSensor(Sensor.TYPE_GRAVITY);
        if (sensor == null) sensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (sensor == null) return;
        wanted = true;
        primed = false;
        if (!watchers.isEmpty()) listen(false);
    }

    /** Reads the sensor at one of the two speeds, from now on. */
    private void listen(boolean slowly) {
        if (running) sm.unregisterListener(this);
        slow = slowly;
        movedT = 0;
        running = sm.registerListener(this, sensor, slowly ? SLOW : SensorManager.SENSOR_DELAY_GAME, LauncherApp.I.main);
    }

    void stop() {
        wanted = false;
        halt();
    }

    private void halt() {
        if (!running) return;
        running = false;
        try {
            sm.unregisterListener(this);
        } catch (Exception ignored) {
        }
        // settle back to the resting look
        x = y = sx = sy = lastX = lastY = 0f;
        LauncherApp.I.main.removeCallbacks(settle);
        redraw(true);
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        float gx = e.values[0], gy = e.values[1], gz = e.values[2];
        float n = (float) Math.sqrt(gx * gx + gy * gy + gz * gz);
        if (n < 1f) return;
        float ax = (float) Math.asin(Util.clamp(gx / n, -1f, 1f));
        float ay = (float) Math.atan2(gz, gy);
        long now = e.timestamp;
        float dt = lastT == 0 ? 0.02f : Util.clamp((now - lastT) / 1e9f, 0.001f, 0.2f);
        lastT = now;
        if (!primed) {
            bx = ax;
            by = ay;
            primed = true;
        }
        // the baseline follows how you hold the phone within a couple of seconds
        float k = dt / 1.8f;
        bx += (ax - bx) * k;
        by += (ay - by) * k;
        float range = 0.32f; // about 18 degrees for the full effect
        float tx = Util.clamp((ax - bx) / range, -1f, 1f);
        float ty = Util.clamp((ay - by) / range, -1f, 1f);
        // Floating icons travel a few pixels in all: a step under a tenth of a pixel isn't worth a frame, and a
        // quarter of one is a hand holding still. The looks with a moving light show smaller changes.
        boolean still = AppIconView.still();
        float step = still ? 0.02f : 0.006f, rest = still ? 0.05f : 0.02f;
        if (movedT == 0 || Math.abs(tx - restX) > rest || Math.abs(ty - restY) > rest) {
            restX = tx;
            restY = ty;
            if (slow && movedT != 0) {
                // it moves again: follow closely, starting from where things are now
                listen(false);
                dt = 0.02f;
            }
            movedT = now;
        } else if (!slow && now - movedT > SLOW_AFTER) {
            listen(true);
        }
        // the same easing at either speed: 22% of the way every 20 ms
        float ease = 1f - (float) Math.pow(0.78, dt / 0.02f);
        sx += (tx - sx) * ease;
        sy += (ty - sy) * ease;
        if (Math.abs(sx - lastX) < step && Math.abs(sy - lastY) < step) return;
        lastX = sx;
        lastY = sy;
        x = sx;
        y = sy;
        notifyWatchers();
    }

    private final List<Object> scratch = new ArrayList<Object>();
    private final android.graphics.Rect vis = new android.graphics.Rect();
    private int tick;
    /** Once the phone is still, everything gets one last redraw, on screen or not. */
    private final Runnable settle = new Runnable() {
        @Override
        public void run() {
            redraw(true);
        }
    };

    private void notifyWatchers() {
        redraw(false);
        LauncherApp.I.main.removeCallbacks(settle);
        LauncherApp.I.main.postDelayed(settle, 300);
    }

    /**
     * Redraws what follows the tilt. Views scrolled out of sight (most of the app drawer) are
     * only redrawn on every eighth change and once motion stops, so they're never far behind
     * when they scroll back in, but don't cost a frame each time the phone moves.
     */
    private void redraw(boolean everyone) {
        boolean sweep = everyone || (++tick & 7) == 0;
        // copy first: invalidating can attach or detach views, which changes the set
        scratch.clear();
        scratch.addAll(watchers);
        for (Object o : scratch) {
            if (o instanceof View) {
                View v = (View) o;
                if (v.isShown() && (sweep || v.getGlobalVisibleRect(vis))) v.invalidate();
            }
            else if (o instanceof android.graphics.drawable.Drawable) {
                android.graphics.drawable.Drawable d = (android.graphics.drawable.Drawable) o;
                // skip glass whose view is hidden (a closed drawer, a covered screen)
                android.graphics.drawable.Drawable.Callback cb = d.getCallback();
                if (cb instanceof View && !((View) cb).isShown()) continue;
                d.invalidateSelf();
            }
        }
        scratch.clear();
    }

    @Override
    public void onAccuracyChanged(Sensor s, int a) {
    }
}
