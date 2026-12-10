package app.personal.launcher;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import app.personal.launcher.Spring;
import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
public class PagerView extends FrameLayout {
    private float dragStart;
    private Listener listener;
    private final List<View> pages;
    private float pos;
    private final Spring spring;
    private int target;
    private boolean userSnap;

    public interface Listener {
        void onPosition(float f);

        void onSettled(int i);
    }

    public PagerView(Context context) {
        super(context);
        this.pages = new ArrayList();
        setClipChildren(false);
        this.spring = new Spring(0.4f, 0.9f, new Spring.Listener() { // from class: app.personal.launcher.PagerView.1
            @Override // app.personal.launcher.Spring.Listener
            public void onEnd() {
                if (PagerView.this.listener != null) {
                    PagerView.this.listener.onSettled(PagerView.this.target);
                }
            }

            @Override // app.personal.launcher.Spring.Listener
            public void onValue(float f) {
                PagerView.this.setPosition(f);
            }
        });
    }

    private void apply() {
        int width = getWidth();
        for (int i = 0; i < this.pages.size(); i++) {
            View view = this.pages.get(i);
            float f = i - this.pos;
            if (this.pos >= 1.0f || !(i == 0 || i == 1)) {
                view.setAlpha(1.0f);
                view.setScaleX(1.0f);
                view.setScaleY(1.0f);
                view.setTranslationX(width * f);
                view.setVisibility((f > (-0.999f) ? 1 : (f == (-0.999f) ? 0 : -1)) > 0 && (f > 1.001f ? 1 : (f == 1.001f ? 0 : -1)) < 0 ? 0 : 4);
            } else {
                float f2 = 1.0f - this.pos;
                if (i == 0) {
                    float f3 = this.pos >= 0.0f ? (-this.pos) * width * 0.16f : (-this.pos) * width;
                    float smooth = smooth(f2, 0.08f, 0.85f);
                    view.setTranslationX(f3);
                    view.setAlpha(smooth);
                    view.setScaleX(1.0f);
                    view.setScaleY(1.0f);
                    view.setVisibility(smooth > 0.005f ? 0 : 4);
                } else {
                    float clamp = Util.clamp(f2, 0.0f, 1.0f);
                    float smooth2 = 1.0f - smooth(clamp, 0.0f, 0.6f);
                    float f4 = 1.0f - (0.05f * clamp);
                    view.setTranslationX(clamp * width * 0.07f);
                    view.setAlpha(smooth2);
                    view.setScaleX(f4);
                    view.setScaleY(f4);
                    view.setVisibility(smooth2 > 0.005f ? 0 : 4);
                }
            }
        }
    }

    private static float smooth(float f, float f2, float f3) {
        float clamp = Util.clamp((f - f2) / (f3 - f2), 0.0f, 1.0f);
        return (3.0f - (clamp * 2.0f)) * clamp * clamp;
    }

    public void beginDrag() {
        this.spring.cancel();
        this.dragStart = this.pos;
    }

    public int count() {
        return this.pages.size();
    }

    public void dragBy(float f) {
        float max = this.dragStart - (f / Math.max(1, getWidth()));
        float max2 = Math.max(0, this.pages.size() - 1);
        if (max < 0.0f) {
            max *= 0.28f;
        } else if (max > max2) {
            max = ((max - max2) * 0.28f) + max2;
        }
        setPosition(max);
    }

    public void endDrag(float f) {
        float max = (-f) / Math.max(1, getWidth());
        int round = Math.round(this.pos + (0.16f * max));
        int round2 = Math.round(this.dragStart);
        snapTo(Util.clampi(Util.clampi(round, round2 - 1, round2 + 1), 0, Math.max(0, this.pages.size() - 1)), max);
        this.userSnap = true;
    }

    public boolean isAnimating() {
        return this.spring.isRunning();
    }

    public void jumpTo(int i) {
        this.userSnap = false;
        this.spring.cancel();
        this.target = Util.clampi(i, 0, Math.max(0, this.pages.size() - 1));
        setPosition(this.target);
        if (this.listener != null) {
            this.listener.onSettled(this.target);
        }
    }

    @Override // android.view.View
    protected void onSizeChanged(int i, int i2, int i3, int i4) {
        super.onSizeChanged(i, i2, i3, i4);
        apply();
    }

    public int page() {
        return Util.clampi(Math.round(this.pos), 0, Math.max(0, this.pages.size() - 1));
    }

    public float position() {
        return this.pos;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setPages(List<View> list) {
        for (View view : this.pages) {
            if (!list.contains(view)) {
                removeView(view);
            }
        }
        for (View view2 : list) {
            if (view2.getParent() != this) {
                addView(view2, new FrameLayout.LayoutParams(-1, -1));
            }
        }
        this.pages.clear();
        this.pages.addAll(list);
        this.pos = Util.clamp(this.pos, 0.0f, Math.max(0, this.pages.size() - 1));
        apply();
    }

    public void setPosition(float f) {
        this.pos = f;
        apply();
        if (this.listener != null) {
            this.listener.onPosition(f);
        }
    }

    public boolean settledByUser() {
        return this.userSnap;
    }

    public void snapTo(int i, float f) {
        this.userSnap = false;
        this.target = Util.clampi(i, 0, Math.max(0, this.pages.size() - 1));
        this.spring.start(this.pos, this.target, f);
    }

    public int targetPage() {
        return this.target;
    }
}
