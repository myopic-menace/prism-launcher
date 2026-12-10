package app.personal.launcher;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.FrameLayout;
import app.personal.launcher.HomeActivity;
import app.personal.launcher.Spring;
import app.personal.launcher.Ui;

/* loaded from: classes.dex */
public abstract class Pane extends FrameLayout implements Ui.InsetsAware {
    public static final int PUSH = 0;
    public static final int SHEET = 1;
    private Spring anim;
    private boolean announced;
    public View below;
    private boolean closing;
    private boolean everShown;
    protected int insetBottom;
    protected int insetIme;
    protected int insetLeft;
    protected int insetRight;
    protected int insetTop;
    private boolean instant;
    protected final Pal pal;
    private float shown;
    private final int style;

    public Pane(Context context, int i) {
        super(context);
        this.style = i;
        this.pal = HomeActivity.I.panePal;
        setClickable(true);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void settleOpen() {
        if (this.closing) {
            return;
        }
        if (this.anim != null) {
            this.anim.cancel();
        }
        this.anim = new Spring(0.32f, 1.0f, new Spring.Adapter() { // from class: app.personal.launcher.Pane.2
            @Override // app.personal.launcher.Spring.Adapter, app.personal.launcher.Spring.Listener
            public void onEnd() {
                if (Pane.this.announced) {
                    return;
                }
                Pane.this.announced = true;
                Pane.this.onShown();
            }

            @Override // app.personal.launcher.Spring.Listener
            public void onValue(float f) {
                Pane.this.show(f);
            }
        });
        this.anim.start(this.shown, 1.0f, 0.0f);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void show(float f) {
        this.shown = f;
        if (f > 0.0f) {
            this.everShown = true;
        }
        setShowProgress(f);
    }

    public void animateIn() {
        if (this.closing) {
            return;
        }
        if (this.instant) {
            this.instant = false;
            setVisibility(0);
            show(1.0f);
            this.announced = true;
            onShown();
            return;
        }
        show(0.0f);
        setVisibility(0);
        if (this.anim != null) {
            this.anim.cancel();
        }
        this.anim = new Spring(0.44f, springRatio(), new Spring.Adapter() { // from class: app.personal.launcher.Pane.3
            @Override // app.personal.launcher.Spring.Adapter, app.personal.launcher.Spring.Listener
            public void onEnd() {
                Pane.this.announced = true;
                Pane.this.onShown();
            }

            @Override // app.personal.launcher.Spring.Listener
            public void onValue(float f) {
                Pane.this.show(f);
            }
        });
        this.anim.start(0.0f, 1.0f, 0.0f);
    }

    public void animateOut(final Runnable runnable) {
        if (this.closing) {
            return;
        }
        this.closing = true;
        if (this.anim != null) {
            this.anim.cancel();
        }
        float max = this.everShown ? Math.max(0.001f, this.shown) : 1.0f;
        this.anim = new Spring(0.34f, 1.0f, new Spring.Adapter() { // from class: app.personal.launcher.Pane.4
            @Override // app.personal.launcher.Spring.Adapter, app.personal.launcher.Spring.Listener
            public void onEnd() {
                if (Pane.this.below != null) {
                    Pane.this.below.setTranslationX(0.0f);
                }
                Pane.this.onHidden();
                runnable.run();
            }

            @Override // app.personal.launcher.Spring.Listener
            public void onValue(float f) {
                Pane.this.show(Math.max(0.0f, f));
            }
        }).epsilon(0.002f);
        this.anim.start(max, 0.0f, 0.0f);
    }

    protected void applyInsets() {
    }

    public HomeActivity.BackPreview backPreview() {
        if (this.closing) {
            return null;
        }
        if (this.anim != null) {
            this.anim.cancel();
        }
        final float f = this.shown;
        return new HomeActivity.BackPreview() { // from class: app.personal.launcher.Pane.1
            @Override // app.personal.launcher.HomeActivity.BackPreview
            public void cancel() {
                Pane.this.settleOpen();
            }

            @Override // app.personal.launcher.HomeActivity.BackPreview
            public void commit() {
                if (Pane.this.onBack()) {
                    Pane.this.settleOpen();
                } else {
                    Pane.this.dismiss();
                }
            }

            @Override // app.personal.launcher.HomeActivity.BackPreview
            public void progress(float f2) {
                Pane.this.show(Math.max(0.001f, f - ((1.0f - ((float) Math.pow(1.0f - Util.clamp(f2, 0.0f, 1.0f), 2.0d))) * Pane.this.backTravel())));
            }
        };
    }

    protected float backTravel() {
        return this.style == 0 ? 0.32f : 0.3f;
    }

    public void dismiss() {
        HomeActivity.I.popPane(this);
    }

    public Pane instantly() {
        this.instant = true;
        return this;
    }

    public boolean isClosing() {
        return this.closing;
    }

    public boolean onBack() {
        return false;
    }

    public void onHidden() {
    }

    @Override // app.personal.launcher.Ui.InsetsAware
    public void onInsets(int i, int i2, int i3, int i4, int i5) {
        this.insetTop = i;
        this.insetBottom = i2;
        this.insetLeft = i3;
        this.insetRight = i4;
        this.insetIme = i5;
        applyInsets();
    }

    public void onPermissionResult(int i, String[] strArr, int[] iArr) {
    }

    public boolean onResult(int i, int i2, Intent intent) {
        return false;
    }

    public void onShown() {
    }

    public void onUncovered() {
    }

    protected void setShowProgress(float f) {
        switch (this.style) {
            case 0:
                setTranslationX((1.0f - f) * getWidth());
                if (this.below != null) {
                    this.below.setTranslationX((-f) * 0.22f * getWidth());
                    break;
                }
                break;
        }
    }

    protected float springRatio() {
        return this.style == 1 ? 1.0f : 0.92f;
    }

    public int style() {
        return this.style;
    }

    protected void syncShown(float f) {
        this.shown = f;
    }
}
