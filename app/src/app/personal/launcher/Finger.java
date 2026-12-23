package app.personal.launcher;

import android.view.MotionEvent;

/**
 * Where the finger that drags is, in screen pixels. A touch event always speaks of its first finger, so when
 * that one lifts while a second is down, the position leaps to the second. Here it carries on from where it was.
 */
final class Finger {
    private float dx, dy;

    /** Call with every event of the touch, before asking where it is. */
    void track(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) dx = dy = 0;
        if (e.getPointerCount() < 2 || e.getActionIndex() != 0) return;
        // the first finger lifts, or another takes its place as the first
        int k = a == MotionEvent.ACTION_POINTER_UP ? 1 : a == MotionEvent.ACTION_POINTER_DOWN ? -1 : 0;
        dx -= k * (e.getRawX(1) - e.getRawX(0));
        dy -= k * (e.getRawY(1) - e.getRawY(0));
    }

    float x(MotionEvent e) {
        return e.getRawX() + dx;
    }

    float y(MotionEvent e) {
        return e.getRawY() + dy;
    }
}
