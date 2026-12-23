package app.personal.launcher;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.List;

/** Horizontal pager with spring snapping. Gestures are fed in by HomeSurface. */
public class PagerView extends FrameLayout {
    public interface Listener {
        void onPosition(float pos);

        void onSettled(int page);
    }

    private final List<View> pages = new ArrayList<View>();
    private float pos;
    private float dragStart;
    private Listener listener;
    private final Spring spring;
    private int target;

    public PagerView(Context c) {
        super(c);
        setClipChildren(false);
        spring = new Spring(0.40f, 0.9f, new Spring.Listener() {
            @Override
            public void onValue(float v) {
                setPosition(v);
            }

            @Override
            public void onEnd() {
                if (listener != null) listener.onSettled(target);
            }
        });
    }

    public void setListener(Listener l) {
        listener = l;
    }

    /**
     * Sets the pages, touching only what changed: pages that stay are not detached, so the feed,
     * widgets and cards on them don't reload when a page is added or removed.
     */
    public void setPages(List<View> list) {
        for (View v : pages) if (!list.contains(v)) removeView(v);
        for (View v : list) if (v.getParent() != this) addView(v, new FrameLayout.LayoutParams(-1, -1));
        pages.clear();
        pages.addAll(list);
        int last = Math.max(0, pages.size() - 1);
        pos = Util.clamp(pos, 0, last);
        if (target > last) {
            // it was on the way to a page that has just gone
            target = last;
            if (spring.isRunning()) spring.start(pos, last, 0f);
        }
        apply();
    }

    public int count() {
        return pages.size();
    }

    public float position() {
        return pos;
    }

    public int page() {
        return Util.clampi(Math.round(pos), 0, Math.max(0, pages.size() - 1));
    }

    public boolean isAnimating() {
        return spring.isRunning();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        apply();
    }

    public void setPosition(float p) {
        pos = p;
        apply();
        if (listener != null) listener.onPosition(p);
    }

    private static float smooth(float x, float lo, float hi) {
        float t = Util.clamp((x - lo) / (hi - lo), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    /**
     * Pages slide as a strip, except between the feed and the first home page: those cross-fade
     * (like the search and drawer overlays) so the wallpaper darkens and the icons dissolve
     * instead of a panel sweeping across the screen. While they fade, each is drawn once into a
     * layer and the layer is faded (a half-transparent page would otherwise be redrawn off screen
     * on every frame of the swipe).
     */
    private void apply() {
        int w = getWidth();
        for (int i = 0; i < pages.size(); i++) {
            View v = pages.get(i);
            float off = i - pos;
            if (pos < 1f && (i == 0 || i == 1)) {
                float r = 1f - pos; // 0 at home, 1 on the feed
                if (i == 0) {
                    float tx = pos >= 0f ? -pos * w * 0.16f : -pos * w;
                    float a = smooth(r, 0.08f, 0.85f);
                    v.setTranslationX(tx);
                    v.setAlpha(a);
                    v.setScaleX(1f);
                    v.setScaleY(1f);
                    v.setVisibility(a > 0.005f ? VISIBLE : INVISIBLE);
                    Util.layerWhile(v, a > 0.005f && a < 1f);
                } else {
                    float rc = Util.clamp(r, 0f, 1f);
                    float a = 1f - smooth(rc, 0f, 0.6f);
                    float sc = 1f - 0.05f * rc;
                    v.setTranslationX(rc * w * 0.07f);
                    v.setAlpha(a);
                    v.setScaleX(sc);
                    v.setScaleY(sc);
                    v.setVisibility(a > 0.005f ? VISIBLE : INVISIBLE);
                    Util.layerWhile(v, a > 0.005f && (a < 1f || sc < 1f));
                }
                continue;
            }
            v.setAlpha(1f);
            v.setScaleX(1f);
            v.setScaleY(1f);
            Util.layerWhile(v, false);
            v.setTranslationX(off * w);
            boolean vis = off > -0.999f && off < 1.001f;
            v.setVisibility(vis ? VISIBLE : INVISIBLE);
        }
    }

    /** The page the pager is on or heading to. */
    public int targetPage() {
        return target;
    }

    private boolean userSnap;

    /** True when the last settle came from a swipe (not from code, such as pressing Home). */
    public boolean settledByUser() {
        return userSnap;
    }

    public void jumpTo(int page) {
        userSnap = false;
        spring.cancel();
        target = Util.clampi(page, 0, Math.max(0, pages.size() - 1));
        setPosition(target);
        if (listener != null) listener.onSettled(target);
    }

    public void snapTo(int page, float velPagesPerSec) {
        userSnap = false;
        target = Util.clampi(page, 0, Math.max(0, pages.size() - 1));
        spring.start(pos, target, velPagesPerSec);
    }

    public void beginDrag() {
        spring.cancel();
        dragStart = pos;
    }

    public void dragBy(float dxPx) {
        float p = dragStart - dxPx / Math.max(1, getWidth());
        float max = Math.max(0, pages.size() - 1);
        if (p < 0) p = p * 0.28f;
        else if (p > max) p = max + (p - max) * 0.28f;
        setPosition(p);
    }

    public void endDrag(float vxPxPerSec) {
        float w = Math.max(1, getWidth());
        float vel = -vxPxPerSec / w;
        float proj = pos + vel * 0.16f;
        int t = Math.round(proj);
        int base = Math.round(dragStart);
        t = Util.clampi(t, base - 1, base + 1);
        t = Util.clampi(t, 0, Math.max(0, pages.size() - 1));
        snapTo(t, vel);
        userSnap = true;
    }
}
