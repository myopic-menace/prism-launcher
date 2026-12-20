package app.personal.launcher;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.FrameLayout;

/** A full-screen layer pushed over the home screen: settings, reader, sheets... */
public abstract class Pane extends FrameLayout implements Ui.InsetsAware {
    public static final int PUSH = 0, SHEET = 1;

    protected int insetTop, insetBottom, insetLeft, insetRight, insetIme;
    protected final Pal pal;
    private final int style;
    private Spring anim;
    private boolean closing;
    private float shown;
    /** Set by {@link #instantly()}: the next {@link #animateIn()} shows the pane without animating. */
    private boolean instant;
    /** The layer beneath this pane; nudged sideways during a push transition. */
    public View below;

    public Pane(Context c, int style) {
        super(c);
        this.style = style;
        this.pal = HomeActivity.I.panePal;
        setClickable(true);
        if (pal.disc) Aurora.fonts(this); // Moonglass: Bai Jamjuree everywhere
    }

    public int style() {
        return style;
    }

    /** @return true if the back press was handled inside the pane. */
    public boolean onBack() {
        return false;
    }

    public void onShown() {
    }

    /** Called when the pane above this one closes and this one is on top again. */
    public void onUncovered() {
    }

    public void onHidden() {
    }

    /** @return true if this pane consumed the activity result. */
    public boolean onResult(int req, int res, Intent data) {
        return false;
    }

    public void onPermissionResult(int req, String[] perms, int[] results) {
    }

    @Override
    public void onInsets(int top, int bottom, int left, int right, int ime) {
        insetTop = top;
        insetBottom = bottom;
        insetLeft = left;
        insetRight = right;
        insetIme = ime;
        applyInsets();
    }

    protected void applyInsets() {
    }

    public void dismiss() {
        HomeActivity.I.popPane(this);
    }

    /** Show without the slide-in, e.g. when Settings is rebuilt after a theme change. */
    public Pane instantly() {
        instant = true;
        return this;
    }

    public boolean isClosing() {
        return closing;
    }

    protected float springRatio() {
        return 1f;
    }

    /** The column whose blocks rise in as the screen opens (none by default). */
    protected android.view.ViewGroup riseTarget() {
        return null;
    }

    protected void setShowProgress(float p) {
        switch (style) {
            case PUSH:
                setTranslationX((1f - p) * getWidth());
                if (below != null) below.setTranslationX(-p * 0.22f * getWidth());
                break;
            default:
                break;
        }
    }

    /** Records where a pane already is after moving it by hand, so closing continues from there. */
    protected void syncShown(float p) {
        shown = p;
    }

    private boolean everShown;

    private void show(float p) {
        shown = p;
        if (p > 0f) everShown = true;
        setShowProgress(p);
    }

    /** How far a back gesture pulls this pane toward closing, at full gesture progress. */
    protected float backTravel() {
        return style == PUSH ? 0.32f : 0.3f;
    }

    /** Follows a predictive back gesture; commits by closing from wherever the gesture left it. */
    public HomeActivity.BackPreview backPreview() {
        if (closing) return null;
        if (anim != null) anim.cancel();
        final float start = shown;
        return new HomeActivity.BackPreview() {
            @Override
            public void progress(float p) {
                float t = 1f - (float) Math.pow(1f - Util.clamp(p, 0f, 1f), 2.0);
                show(Math.max(0.001f, start - backTravel() * t));
            }

            @Override
            public void cancel() {
                settleOpen();
            }

            @Override
            public void commit() {
                if (onBack()) settleOpen();
                else dismiss();
            }
        };
    }

    private boolean announced;

    /** Springs back to fully shown (a back gesture was abandoned). */
    private void settleOpen() {
        if (closing) return;
        if (anim != null) anim.cancel();
        anim = new Spring(0.32f, 1f, new Spring.Adapter() {
            @Override
            public void onValue(float v) {
                show(v);
            }

            @Override
            public void onEnd() {
                if (!announced) {
                    announced = true;
                    onShown();
                }
            }
        });
        anim.start(shown, 1f, 0f);
    }

    public void animateIn() {
        // a pane closed the instant it opened must not come back and get stuck on screen
        if (closing) return;
        if (instant) {
            instant = false;
            setVisibility(VISIBLE);
            show(1f);
            announced = true;
            onShown();
            return;
        }
        show(0f);
        setVisibility(VISIBLE);
        if (anim != null) anim.cancel();
        // Moonglass: screens slide in over 0.7s (sheets 0.75s) on the Float curve, never bouncing,
        // and their content rises in, one block after another
        Moon.rise(riseTarget());
        anim = Spring.glide(style == SHEET ? Moon.SLIDE_MS + 50 : Moon.SLIDE_MS, new Spring.Adapter() {
            @Override
            public void onValue(float v) {
                show(v);
            }

            @Override
            public void onEnd() {
                announced = true;
                onShown();
            }
        });
        anim.start(0f, 1f, 0f);
    }

    public void animateOut(final Runnable done) {
        if (closing) return;
        closing = true;
        if (anim != null) anim.cancel();
        final float from = everShown ? Math.max(0.001f, shown) : 1f;
        anim = new Spring(0.34f, 1f, new Spring.Adapter() {
            @Override
            public void onValue(float v) {
                show(Math.max(0f, v));
            }

            @Override
            public void onEnd() {
                if (below != null) below.setTranslationX(0f);
                onHidden();
                done.run();
            }
        }).epsilon(0.002f);
        anim.start(from, 0f, 0f);
    }
}
