package app.personal.launcher;

import android.view.Choreographer;

/** Frame-driven damped spring with initial velocity support (iOS-like settling). */
public final class Spring implements Choreographer.FrameCallback {
    public interface Listener {
        void onValue(float value);

        void onEnd();
    }

    public static abstract class Adapter implements Listener {
        @Override
        public void onEnd() {
        }
    }

    private final float stiffness;
    private final float damping;
    private final Listener listener;
    private float x, v, target;
    private long last;
    private boolean running;
    private float epsilon = 0.0005f;

    /** @param response approx. seconds to settle (0.3-0.5), @param ratio damping ratio (0.7-1.0). */
    public Spring(float response, float ratio, Listener l) {
        float w = (float) (2 * Math.PI / response);
        this.stiffness = w * w;
        this.damping = 2f * ratio * w;
        this.listener = l;
    }

    public Spring epsilon(float e) {
        this.epsilon = e;
        return this;
    }

    public boolean isRunning() {
        return running;
    }

    public float value() {
        return x;
    }

    public void start(float from, float to, float velocity) {
        x = from;
        v = velocity;
        target = to;
        last = 0;
        if (!running) {
            running = true;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    public void cancel() {
        running = false;
        Choreographer.getInstance().removeFrameCallback(this);
    }

    @Override
    public void doFrame(long nanos) {
        if (!running) return;
        float dt = last == 0 ? 1f / 60f : (nanos - last) / 1e9f;
        last = nanos;
        if (dt > 0.05f) dt = 0.05f;
        int steps = Math.max(1, (int) Math.ceil(dt / 0.004f));
        float h = dt / steps;
        for (int i = 0; i < steps; i++) {
            float a = -stiffness * (x - target) - damping * v;
            v += a * h;
            x += v * h;
        }
        if (Math.abs(x - target) < epsilon && Math.abs(v) < epsilon * 20f) {
            x = target;
            v = 0;
            running = false;
            listener.onValue(x);
            listener.onEnd();
            return;
        }
        listener.onValue(x);
        Choreographer.getInstance().postFrameCallback(this);
    }
}
