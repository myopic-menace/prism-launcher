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
 * to centre and updates stop, so a resting phone costs nothing.
 */
final class Tilt implements SensorEventListener {
    static final Tilt I = new Tilt();

    /** Smoothed tilt: x is left/right lean, y forward/back. */
    volatile float x, y;

    private final Set<Object> watchers = Collections.newSetFromMap(new WeakHashMap<Object, Boolean>());
    private SensorManager sm;
    private boolean running;
    private float bx, by, sx, sy, lastX, lastY;
    private long lastT, lastDraw, lastMotion;
    private float lastAx, lastAy;
    private Sensor sensor;
    private int periodUs;
    private android.os.PowerManager power;
    private long lastPolicy;
    private boolean constrained;
    private boolean primed;

    private Tilt() {}

    /** Something follows the tilt: the glass light, or the shimmer (which only glass icons show). */
    static boolean enabled() {
        Prefs p = LauncherApp.I.prefs;
        return p.tilt() || (p.shimmer() > 0 && p.iconMode() == Prefs.ICON_GLASS);
    }

    /** Views and drawables to redraw when the tilt changes (held weakly). */
    void watch(Object viewOrDrawable) {
        watchers.add(viewOrDrawable);
    }

    void unwatch(Object o) {
        watchers.remove(o);
    }

    void start(Context c) {
        if (running || !enabled()) return;
        if (sm == null) sm = (SensorManager) c.getApplicationContext().getSystemService(Context.SENSOR_SERVICE);
        if (sm == null) return;
        Sensor s = sm.getDefaultSensor(Sensor.TYPE_GRAVITY);
        if (s == null) s = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (s == null) return;
        primed = false; lastT = lastDraw = lastMotion = lastPolicy = 0;
        lastX = lastY = 0f;
        sensor = s;
        power = (android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE);
        constrained = power != null && (power.isPowerSaveMode() || (android.os.Build.VERSION.SDK_INT >= 29 && power.getCurrentThermalStatus() >= android.os.PowerManager.THERMAL_STATUS_MODERATE));
        periodUs = constrained ? 100000 : 33333;
        running = sm.registerListener(this, sensor, periodUs, LauncherApp.I.main);
    }

    void stop() {
        if (!running) return;
        running = false;
        try {
            sm.unregisterListener(this);
        } catch (Exception ignored) {
        }
        // settle back to the resting look
        x = y = sx = sy = 0f;
        LauncherApp.I.main.removeCallbacks(settle);
        redraw(true);
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        if (!running) return;
        float gx = e.values[0], gy = e.values[1], gz = e.values[2];
        float n = (float) Math.sqrt(gx * gx + gy * gy + gz * gz);
        if (n < 1f) return;
        float ax = (float) Math.asin(Util.clamp(gx / n, -1f, 1f));
        float ay = (float) Math.atan2(gz, gy);
        long now = e.timestamp;
        float dt = lastT == 0 ? 0.02f : Util.clamp((now - lastT) / 1e9f, 0.001f, 0.2f);
        lastT = now;
        if (now - lastPolicy >= 1000000000L || lastPolicy == 0) {
            lastPolicy = now;
            constrained = power != null && (power.isPowerSaveMode() || (android.os.Build.VERSION.SDK_INT >= 29 && power.getCurrentThermalStatus() >= android.os.PowerManager.THERMAL_STATUS_MODERATE));
        }
        if (!primed || Math.abs(ax - lastAx) > 0.002f || Math.abs(ay - lastAy) > 0.002f) lastMotion = now;
        lastAx = ax; lastAy = ay;
        int desired = constrained ? 100000 : now - lastMotion < 600000000L ? 16667 : now - lastMotion < 2000000000L ? 33333 : 100000;
        if (desired != periodUs) {
            sm.unregisterListener(this, sensor);
            running = sm.registerListener(this, sensor, desired, LauncherApp.I.main);
            periodUs = desired;
            if (!running) return;
        }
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
        float smooth = 1f - (float) Math.exp(-dt / 0.08f);
        sx += (tx - sx) * smooth;
        sy += (ty - sy) * smooth;
        if (Math.abs(sx - lastX) < 0.006f && Math.abs(sy - lastY) < 0.006f) return;
        if (now - lastDraw < (constrained ? 100000000L : 16000000L)) return;
        lastDraw = now;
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
        boolean sweep = everyone;
        // copy first: invalidating can attach or detach views, which changes the set
        scratch.clear();
        scratch.addAll(watchers);
        for (Object o : scratch) {
            if (o instanceof View) {
                View v = (View) o;
                if (v.isShown() && (sweep || v.getGlobalVisibleRect(vis))) v.invalidate();
            }
            else if (o instanceof android.graphics.drawable.Drawable) ((android.graphics.drawable.Drawable) o).invalidateSelf();
        }
        scratch.clear();
    }

    @Override
    public void onAccuracyChanged(Sensor s, int a) {
    }
}
