package app.personal.launcher;

import android.content.Context;
import android.graphics.Rect;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/* loaded from: classes.dex */
final class Tilt implements SensorEventListener {
    static final Tilt I = new Tilt();
    private float bx;
    private float by;
    private long lastT;
    private float lastX;
    private float lastY;
    private boolean primed;
    private boolean running;
    private SensorManager sm;
    private float sx;
    private float sy;
    private int tick;
    volatile float x;
    volatile float y;
    private final Set<Object> watchers = Collections.newSetFromMap(new WeakHashMap());
    private final List<Object> scratch = new ArrayList();
    private final Rect vis = new Rect();
    private final Runnable settle = new Runnable() { // from class: app.personal.launcher.Tilt.1
        @Override // java.lang.Runnable
        public void run() {
            Tilt.this.redraw(true);
        }
    };

    private Tilt() {
    }

    static boolean enabled() {
        Prefs prefs = LauncherApp.I.prefs;
        return prefs.tilt() || (prefs.shimmer() > 0 && prefs.iconMode() == 2);
    }

    private void notifyWatchers() {
        redraw(false);
        LauncherApp.I.main.removeCallbacks(this.settle);
        LauncherApp.I.main.postDelayed(this.settle, 300L);
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Removed duplicated region for block: B:8:0x0026  */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public void redraw(boolean r5) {
        /*
            r4 = this;
            if (r5 != 0) goto Lc
            int r0 = r4.tick
            int r0 = r0 + 1
            r4.tick = r0
            r0 = r0 & 7
            if (r0 != 0) goto L44
        Lc:
            r0 = 1
            r1 = r0
        Le:
            java.util.List<java.lang.Object> r0 = r4.scratch
            r0.clear()
            java.util.List<java.lang.Object> r0 = r4.scratch
            java.util.Set<java.lang.Object> r2 = r4.watchers
            r0.addAll(r2)
            java.util.List<java.lang.Object> r0 = r4.scratch
            java.util.Iterator r2 = r0.iterator()
        L20:
            boolean r0 = r2.hasNext()
            if (r0 == 0) goto L51
            java.lang.Object r0 = r2.next()
            boolean r3 = r0 instanceof android.view.View
            if (r3 == 0) goto L47
            android.view.View r0 = (android.view.View) r0
            boolean r3 = r0.isShown()
            if (r3 == 0) goto L20
            if (r1 != 0) goto L40
            android.graphics.Rect r3 = r4.vis
            boolean r3 = r0.getGlobalVisibleRect(r3)
            if (r3 == 0) goto L20
        L40:
            r0.invalidate()
            goto L20
        L44:
            r0 = 0
            r1 = r0
            goto Le
        L47:
            boolean r3 = r0 instanceof android.graphics.drawable.Drawable
            if (r3 == 0) goto L20
            android.graphics.drawable.Drawable r0 = (android.graphics.drawable.Drawable) r0
            r0.invalidateSelf()
            goto L20
        L51:
            java.util.List<java.lang.Object> r0 = r4.scratch
            r0.clear()
            return
        */
        throw new UnsupportedOperationException("Method not decompiled: app.personal.launcher.Tilt.redraw(boolean):void");
    }

    @Override // android.hardware.SensorEventListener
    public void onAccuracyChanged(Sensor sensor, int i) {
    }

    @Override // android.hardware.SensorEventListener
    public void onSensorChanged(SensorEvent sensorEvent) {
        float f = sensorEvent.values[0];
        float f2 = sensorEvent.values[1];
        float f3 = sensorEvent.values[2];
        if (((float) Math.sqrt((f * f) + (f2 * f2) + (f3 * f3))) < 1.0f) {
            return;
        }
        float asin = (float) Math.asin(Util.clamp(f / r3, -1.0f, 1.0f));
        float atan2 = (float) Math.atan2(f3, f2);
        long j = sensorEvent.timestamp;
        float clamp = this.lastT == 0 ? 0.02f : Util.clamp((j - this.lastT) / 1.0E9f, 0.001f, 0.2f);
        this.lastT = j;
        if (!this.primed) {
            this.bx = asin;
            this.by = atan2;
            this.primed = true;
        }
        float f4 = clamp / 1.8f;
        this.bx += (asin - this.bx) * f4;
        this.by = (f4 * (atan2 - this.by)) + this.by;
        float clamp2 = Util.clamp((asin - this.bx) / 0.32f, -1.0f, 1.0f);
        float clamp3 = Util.clamp((atan2 - this.by) / 0.32f, -1.0f, 1.0f);
        this.sx += (clamp2 - this.sx) * 0.22f;
        this.sy = ((clamp3 - this.sy) * 0.22f) + this.sy;
        if (Math.abs(this.sx - this.lastX) >= 0.006f || Math.abs(this.sy - this.lastY) >= 0.006f) {
            this.lastX = this.sx;
            this.lastY = this.sy;
            this.x = this.sx;
            this.y = this.sy;
            notifyWatchers();
        }
    }

    void start(Context context) {
        if (this.running || !enabled()) {
            return;
        }
        if (this.sm == null) {
            this.sm = (SensorManager) context.getApplicationContext().getSystemService("sensor");
        }
        if (this.sm != null) {
            Sensor defaultSensor = this.sm.getDefaultSensor(9);
            if (defaultSensor == null) {
                defaultSensor = this.sm.getDefaultSensor(1);
            }
            if (defaultSensor != null) {
                this.primed = false;
                this.running = this.sm.registerListener(this, defaultSensor, 1, LauncherApp.I.main);
            }
        }
    }

    void stop() {
        if (this.running) {
            this.running = false;
            try {
                this.sm.unregisterListener(this);
            } catch (Exception e) {
            }
            this.sy = 0.0f;
            this.sx = 0.0f;
            this.y = 0.0f;
            this.x = 0.0f;
            LauncherApp.I.main.removeCallbacks(this.settle);
            redraw(true);
        }
    }

    void unwatch(Object obj) {
        this.watchers.remove(obj);
    }

    void watch(Object obj) {
        this.watchers.add(obj);
    }
}
