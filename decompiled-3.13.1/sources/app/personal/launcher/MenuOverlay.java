package app.personal.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import app.personal.launcher.Ui;
import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
public class MenuOverlay extends FrameLayout {
    private final LinearLayout card;
    private ValueAnimator dimAnim;
    private ColorDrawable dimBg;
    private final Dismiss dismissCb;
    private View focusView;
    private boolean gone;
    private final float pivotX;
    private final float pivotY;

    public interface Dismiss {
        void onDismiss();
    }

    public static final class Entry {
        public final Runnable action;
        public final boolean destructive;
        public final int glyph;
        public final String label;
        public final boolean plain;

        public Entry(int i, String str, boolean z, Runnable runnable) {
            this(i, str, z, runnable, false);
        }

        public Entry(int i, String str, boolean z, Runnable runnable, boolean z2) {
            this.glyph = i;
            this.label = str;
            this.destructive = z;
            this.action = runnable;
            this.plain = z2;
        }
    }

    public MenuOverlay(Context context, Rect rect, List<Entry> list, Dismiss dismiss) {
        super(context);
        Pal pal = HomeActivity.I.pal;
        this.dismissCb = dismiss;
        setClickable(true);
        this.card = new LinearLayout(context);
        this.card.setOrientation(1);
        this.card.setBackground(pal.night ? new GlassDrawable(-334095838, pal.cardStroke, Util.dpf(context, 0.8f), Util.dpf(context, 18.0f)).frosted() : Gfx.stroked(pal.surface, pal.cardStroke, Util.dpf(context, 0.7f), Util.dpf(context, 18.0f)));
        this.card.setElevation(Util.dpf(context, 20.0f));
        this.card.setClipToOutline(true);
        this.card.setOutlineProvider(new ViewOutlineProvider() { // from class: app.personal.launcher.MenuOverlay.1
            @Override // android.view.ViewOutlineProvider
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), Util.dpf(view.getContext(), 18.0f));
            }
        });
        int i = 0;
        while (true) {
            int i2 = i;
            if (i2 >= list.size()) {
                break;
            }
            final Entry entry = list.get(i2);
            if (i2 > 0) {
                this.card.addView(Rows.divider(context, pal, 0));
            }
            LinearLayout linearLayout = new LinearLayout(context);
            linearLayout.setOrientation(0);
            linearLayout.setGravity(16);
            linearLayout.setPadding(Util.dp(context, 18.0f), 0, Util.dp(context, 16.0f), 0);
            linearLayout.addView(Ui.ellipsized(context, entry.label, 16.0f, entry.destructive ? Rows.RED : pal.text, null, 1), new LinearLayout.LayoutParams(0, -2, 1.0f));
            if (!entry.plain && entry.glyph != 0) {
                Ui.IconButton iconButton = new Ui.IconButton(context, entry.glyph, entry.destructive ? Rows.RED : pal.text, 20.0f);
                iconButton.setClickable(false);
                LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(Util.dp(context, 24.0f), Util.dp(context, 24.0f));
                layoutParams.leftMargin = Util.dp(context, 12.0f);
                linearLayout.addView(iconButton, layoutParams);
            }
            linearLayout.setClickable(true);
            Rows.dim(linearLayout);
            linearLayout.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.MenuOverlay.2
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    MenuOverlay.this.hide(true);
                    if (entry.action != null) {
                        entry.action.run();
                    }
                }
            });
            this.card.addView(linearLayout, new LinearLayout.LayoutParams(-1, Util.dp(context, 48.0f)));
            i = i2 + 1;
        }
        int dp = Util.dp(context, 238.0f);
        int dp2 = (Util.dp(context, 48.0f) * list.size()) + Math.max(0, list.size() - 1);
        int i3 = context.getResources().getDisplayMetrics().widthPixels;
        int i4 = context.getResources().getDisplayMetrics().heightPixels;
        int dp3 = Util.dp(context, 14.0f);
        int dp4 = Util.dp(context, 10.0f);
        int clampi = Util.clampi(rect.centerX() - (dp / 2), dp3, (i3 - dp) - dp3);
        boolean z = ((rect.bottom + dp4) + dp2) + HomeActivity.I.insetBottom < i4;
        int max = z ? rect.bottom + dp4 : Math.max(HomeActivity.I.insetTop + dp3, (rect.top - dp4) - dp2);
        FrameLayout.LayoutParams layoutParams2 = new FrameLayout.LayoutParams(dp, dp2);
        layoutParams2.leftMargin = clampi;
        layoutParams2.topMargin = max;
        addView(this.card, layoutParams2);
        this.pivotX = Util.clamp(rect.centerX() - clampi, 0.0f, dp);
        this.pivotY = z ? 0.0f : dp2;
        this.card.setPivotX(this.pivotX);
        this.card.setPivotY(this.pivotY);
        this.card.setScaleX(0.4f);
        this.card.setScaleY(0.4f);
        this.card.setAlpha(0.0f);
        this.card.animate().scaleX(1.0f).scaleY(1.0f).alpha(1.0f).setDuration(260L).setInterpolator(new OvershootInterpolator(1.1f)).start();
        animate().setDuration(0L);
    }

    private void animateDim(int i, long j) {
        if (this.dimBg == null) {
            return;
        }
        if (this.dimAnim != null) {
            this.dimAnim.cancel();
        }
        this.dimAnim = ValueAnimator.ofInt(this.dimBg.getAlpha(), i);
        this.dimAnim.setDuration(j);
        this.dimAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: app.personal.launcher.MenuOverlay.4
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public void onAnimationUpdate(ValueAnimator valueAnimator) {
                MenuOverlay.this.dimBg.setAlpha(((Integer) valueAnimator.getAnimatedValue()).intValue());
            }
        });
        this.dimAnim.start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void detach() {
        if (getParent() instanceof ViewGroup) {
            ((ViewGroup) getParent()).removeView(this);
        }
    }

    public static List<Entry> list() {
        return new ArrayList();
    }

    public void focus(Bitmap bitmap, RectF rectF) {
        focus(bitmap, rectF, 0.0f);
    }

    public void focus(final Bitmap bitmap, RectF rectF, final float f) {
        if (bitmap == null || rectF == null) {
            return;
        }
        final RectF rectF2 = new RectF(rectF);
        final Path path = new Path();
        if (f > 0.0f) {
            path.addRoundRect(rectF2, f, f, Path.Direction.CW);
        }
        final Paint paint = new Paint(3);
        this.focusView = new View(getContext()) { // from class: app.personal.launcher.MenuOverlay.3
            @Override // android.view.View
            protected void onDraw(Canvas canvas) {
                if (f <= 0.0f) {
                    canvas.drawBitmap(bitmap, (Rect) null, rectF2, paint);
                    return;
                }
                canvas.save();
                canvas.clipPath(path);
                canvas.drawBitmap(bitmap, (Rect) null, rectF2, paint);
                canvas.restore();
            }
        };
        addView(this.focusView, 0, new FrameLayout.LayoutParams(-1, -1));
        this.dimBg = new ColorDrawable(1879048192);
        this.dimBg.setAlpha(0);
        setBackground(this.dimBg);
        animateDim(255, 220L);
    }

    public void hide(boolean z) {
        if (this.gone) {
            return;
        }
        this.gone = true;
        if (this.dismissCb != null) {
            this.dismissCb.onDismiss();
        }
        if (!z) {
            detach();
            return;
        }
        animateDim(0, 160L);
        if (this.focusView != null) {
            this.focusView.animate().alpha(0.0f).setDuration(160L).start();
        }
        this.card.animate().scaleX(0.6f).scaleY(0.6f).alpha(0.0f).setDuration(150L).withEndAction(new Runnable() { // from class: app.personal.launcher.MenuOverlay.5
            @Override // java.lang.Runnable
            public void run() {
                MenuOverlay.this.detach();
            }
        }).start();
    }

    public boolean isGone() {
        return this.gone;
    }

    @Override // android.view.View
    public boolean onTouchEvent(MotionEvent motionEvent) {
        if (motionEvent.getActionMasked() == 0) {
            hide(true);
        }
        return true;
    }
}
