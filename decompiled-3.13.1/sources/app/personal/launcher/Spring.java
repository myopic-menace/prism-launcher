package app.personal.launcher;

import android.view.Choreographer;

/* loaded from: classes.dex */
public final class Spring implements Choreographer.FrameCallback {
    private final float damping;
    private float epsilon = 5.0E-4f;
    private long last;
    private final Listener listener;
    private boolean running;
    private final float stiffness;
    private float target;
    private float v;
    private float x;

    public static abstract class Adapter implements Listener {
        @Override // app.personal.launcher.Spring.Listener
        public void onEnd() {
        }
    }

    public interface Listener {
        void onEnd();

        void onValue(float f);
    }

    public Spring(float f, float f2, Listener listener) {
        float f3 = (float) (6.283185307179586d / f);
        this.stiffness = f3 * f3;
        this.damping = f3 * 2.0f * f2;
        this.listener = listener;
    }

    public void cancel() {
        this.running = false;
        Choreographer.getInstance().removeFrameCallback(this);
    }

    @Override // android.view.Choreographer.FrameCallback
    public void doFrame(long j) {
        if (this.running) {
            float f = this.last == 0 ? 0.016666668f : (j - this.last) / 1.0E9f;
            this.last = j;
            if (f > 0.05f) {
                f = 0.05f;
            }
            int max = Math.max(1, (int) Math.ceil(f / 0.004f));
            float f2 = f / max;
            for (int i = 0; i < max; i++) {
                this.v = ((((-this.stiffness) * (this.x - this.target)) - (this.damping * this.v)) * f2) + this.v;
                this.x += this.v * f2;
            }
            if (Math.abs(this.x - this.target) >= this.epsilon || Math.abs(this.v) >= this.epsilon * 20.0f) {
                this.listener.onValue(this.x);
                Choreographer.getInstance().postFrameCallback(this);
                return;
            }
            this.x = this.target;
            this.v = 0.0f;
            this.running = false;
            this.listener.onValue(this.x);
            this.listener.onEnd();
        }
    }

    public Spring epsilon(float f) {
        this.epsilon = f;
        return this;
    }

    public boolean isRunning() {
        return this.running;
    }

    public void start(float f, float f2, float f3) {
        this.x = f;
        this.v = f3;
        this.target = f2;
        this.last = 0L;
        if (this.running) {
            return;
        }
        this.running = true;
        Choreographer.getInstance().postFrameCallback(this);
    }

    public float value() {
        return this.x;
    }
}
