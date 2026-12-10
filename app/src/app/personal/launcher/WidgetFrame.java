package app.personal.launcher;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/**
 * Wraps a widget so a long press always reaches the launcher, even when the widget's own
 * content is clickable and would otherwise swallow the touch.
 */
final class WidgetFrame extends FrameLayout {
    private final int slop;
    private float downX, downY;
    private boolean fired;
    private final Runnable fire = new Runnable() {
        @Override
        public void run() {
            fired = true;
            performLongClick();
        }
    };

    WidgetFrame(Context c) {
        super(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                fired = false;
                downX = e.getRawX();
                downY = e.getRawY();
                removeCallbacks(fire);
                postDelayed(fire, ViewConfiguration.getLongPressTimeout());
                break;
            case MotionEvent.ACTION_MOVE:
                if (!fired && Math.hypot(e.getRawX() - downX, e.getRawY() - downY) > slop) removeCallbacks(fire);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(fire);
                break;
            default:
                break;
        }
        return super.dispatchTouchEvent(e);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        return fired && e.getActionMasked() != MotionEvent.ACTION_DOWN;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        return true;
    }

    @Override
    public void requestDisallowInterceptTouchEvent(boolean disallow) {
        // once the launcher owns the gesture, widget content may not take it back
        if (fired) return;
        super.requestDisallowInterceptTouchEvent(disallow);
    }
}
