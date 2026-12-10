package app.personal.launcher;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/* loaded from: classes.dex */
final class WidgetFrame extends FrameLayout {
    private float downX;
    private float downY;
    private final Runnable fire;
    private boolean fired;
    private final int slop;

    WidgetFrame(Context context) {
        super(context);
        this.fire = new Runnable() { // from class: app.personal.launcher.WidgetFrame.1
            @Override // java.lang.Runnable
            public void run() {
                WidgetFrame.this.fired = true;
                WidgetFrame.this.performLongClick();
            }
        };
        this.slop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    @Override // android.view.ViewGroup, android.view.View
    public boolean dispatchTouchEvent(MotionEvent motionEvent) {
        switch (motionEvent.getActionMasked()) {
            case 0:
                this.fired = false;
                this.downX = motionEvent.getRawX();
                this.downY = motionEvent.getRawY();
                removeCallbacks(this.fire);
                postDelayed(this.fire, ViewConfiguration.getLongPressTimeout());
                break;
            case 1:
            case 3:
                removeCallbacks(this.fire);
                break;
            case 2:
                if (!this.fired && Math.hypot(motionEvent.getRawX() - this.downX, motionEvent.getRawY() - this.downY) > this.slop) {
                    removeCallbacks(this.fire);
                    break;
                }
                break;
        }
        return super.dispatchTouchEvent(motionEvent);
    }

    @Override // android.view.ViewGroup
    public boolean onInterceptTouchEvent(MotionEvent motionEvent) {
        return this.fired && motionEvent.getActionMasked() != 0;
    }

    @Override // android.view.View
    public boolean onTouchEvent(MotionEvent motionEvent) {
        return true;
    }

    @Override // android.view.ViewGroup, android.view.ViewParent
    public void requestDisallowInterceptTouchEvent(boolean z) {
        if (this.fired) {
            return;
        }
        super.requestDisallowInterceptTouchEvent(z);
    }
}
