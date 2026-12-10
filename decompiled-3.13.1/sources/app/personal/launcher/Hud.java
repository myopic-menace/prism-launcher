package app.personal.launcher;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/* loaded from: classes.dex */
final class Hud extends FrameLayout {
    private final TextView action;
    private int bottomInset;
    private final TextView msg;
    private Runnable onAction;
    private Runnable onExpire;
    private boolean overPane;
    private final LinearLayout pill;
    private String queued;
    private boolean showing;
    private final Runnable timeout;

    Hud(Context context) {
        super(context);
        this.timeout = new Runnable() { // from class: app.personal.launcher.Hud.1
            @Override // java.lang.Runnable
            public void run() {
                Hud.this.hide(true);
            }
        };
        setClipChildren(false);
        this.pill = new LinearLayout(context);
        this.pill.setOrientation(0);
        this.pill.setGravity(16);
        this.pill.setPadding(Util.dp(context, 18.0f), 0, Util.dp(context, 6.0f), 0);
        this.pill.setBackground(new GlassDrawable(-333963991, 872415231, Util.dpf(context, 0.8f), Util.dpf(context, 24.0f)).frosted());
        this.pill.setElevation(Util.dpf(context, 10.0f));
        this.msg = Ui.ellipsized(context, "", 14.5f, -854534, Ui.medium(), 2);
        this.msg.setPadding(0, Util.dp(context, 12.0f), Util.dp(context, 12.0f), Util.dp(context, 12.0f));
        this.pill.addView(this.msg, new LinearLayout.LayoutParams(0, -2, 1.0f));
        this.action = Ui.text(context, "", 14.5f, -8395798, Ui.semibold());
        this.action.setGravity(17);
        this.action.setPadding(Util.dp(context, 14.0f), Util.dp(context, 12.0f), Util.dp(context, 14.0f), Util.dp(context, 12.0f));
        Rows.dim(this.action);
        this.action.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.Hud.2
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Runnable runnable = Hud.this.onAction;
                Hud.this.onAction = null;
                Hud.this.onExpire = null;
                Util.tick(view);
                Hud.this.hide(true);
                if (runnable != null) {
                    runnable.run();
                }
            }
        });
        this.pill.addView(this.action, new LinearLayout.LayoutParams(-2, -2));
        this.pill.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.Hud.3
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Hud.this.hide(true);
            }
        });
        addView(this.pill, new FrameLayout.LayoutParams(-2, -2, 81));
        this.pill.setVisibility(8);
    }

    private void place() {
        Context context = getContext();
        FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) this.pill.getLayoutParams();
        layoutParams.bottomMargin = Util.dp(context, this.overPane ? 28.0f : 118.0f) + this.bottomInset;
        layoutParams.leftMargin = Util.dp(context, 20.0f);
        layoutParams.rightMargin = Util.dp(context, 20.0f);
        this.pill.setLayoutParams(layoutParams);
    }

    void commit() {
        if (this.onExpire != null || this.showing) {
            hide(false);
        }
    }

    void hide(boolean z) {
        removeCallbacks(this.timeout);
        Runnable runnable = this.onExpire;
        this.onExpire = null;
        this.onAction = null;
        if (runnable != null) {
            runnable.run();
        }
        if (this.showing) {
            this.showing = false;
            this.pill.setClickable(false);
            this.action.setClickable(false);
            this.pill.animate().cancel();
            if (this.queued != null) {
                final String str = this.queued;
                this.queued = null;
                if (z) {
                    postDelayed(new Runnable() { // from class: app.personal.launcher.Hud.4
                        @Override // java.lang.Runnable
                        public void run() {
                            Hud.this.show(str, null, null, null);
                        }
                    }, 200L);
                }
            }
            if (z) {
                this.pill.animate().alpha(0.0f).translationY(Util.dpf(getContext(), 10.0f)).scaleX(0.96f).scaleY(0.96f).setDuration(180L).withEndAction(new Runnable() { // from class: app.personal.launcher.Hud.5
                    @Override // java.lang.Runnable
                    public void run() {
                        if (Hud.this.showing) {
                            return;
                        }
                        Hud.this.pill.setVisibility(8);
                    }
                }).start();
            } else {
                this.pill.setVisibility(8);
            }
        }
    }

    @Override // android.view.ViewGroup
    public boolean onInterceptTouchEvent(MotionEvent motionEvent) {
        return false;
    }

    @Override // android.view.View
    public boolean onTouchEvent(MotionEvent motionEvent) {
        return false;
    }

    void setInsets(int i) {
        this.bottomInset = i;
        place();
    }

    void setOverPane(boolean z) {
        if (this.overPane == z) {
            return;
        }
        this.overPane = z;
        place();
    }

    void show(String str, String str2, Runnable runnable, Runnable runnable2) {
        if (!((str2 == null || runnable == null) ? false : true) && this.showing && this.onAction != null) {
            this.queued = str;
            return;
        }
        Runnable runnable3 = this.onExpire;
        this.onExpire = null;
        this.onAction = null;
        removeCallbacks(this.timeout);
        if (runnable3 != null) {
            runnable3.run();
        }
        this.msg.setText(str);
        boolean z = (str2 == null || runnable == null) ? false : true;
        this.action.setVisibility(z ? 0 : 8);
        TextView textView = this.action;
        if (!z) {
            str2 = "";
        }
        textView.setText(str2);
        this.action.setTextColor(HomeActivity.I != null ? HomeActivity.I.pal.homeAccent : -8395798);
        this.pill.setPadding(Util.dp(getContext(), 18.0f), 0, Util.dp(getContext(), z ? 6.0f : 18.0f), 0);
        this.msg.setPadding(0, Util.dp(getContext(), 12.0f), Util.dp(getContext(), z ? 6.0f : 0.0f), Util.dp(getContext(), 12.0f));
        if (!z) {
            runnable = null;
        }
        this.onAction = runnable;
        this.onExpire = runnable2;
        this.pill.animate().cancel();
        if (!this.showing) {
            this.pill.setVisibility(0);
            this.pill.setAlpha(0.0f);
            this.pill.setTranslationY(Util.dpf(getContext(), 18.0f));
            this.pill.setScaleX(0.94f);
            this.pill.setScaleY(0.94f);
        }
        this.showing = true;
        this.pill.setClickable(true);
        this.action.setClickable(true);
        this.pill.animate().alpha(1.0f).translationY(0.0f).scaleX(1.0f).scaleY(1.0f).setDuration(240L).setInterpolator(new DecelerateInterpolator(2.0f)).start();
        postDelayed(this.timeout, z ? 4500L : Math.min(4000, (str.length() * 25) + 1900));
    }
}
