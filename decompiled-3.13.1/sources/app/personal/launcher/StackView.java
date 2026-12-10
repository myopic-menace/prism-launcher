package app.personal.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.TextView;
import app.personal.launcher.Spring;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;

/* loaded from: classes.dex */
final class StackView extends FrameLayout {
    private final Paint dot;
    private float dotsAlpha;
    private ValueAnimator dotsAnim;
    private float downX;
    private float downY;
    private float dragY;
    private boolean dragging;
    private final Runnable fadeDots;
    private final Runnable fire;
    private boolean fired;
    private boolean grip;
    private final int[] loc;
    private final List<View> pages;
    private float pos;
    private final HomeSurface s;
    private long seenUnread;
    private String signature;
    private final int slop;
    private final Spring spring;
    final HomeItem stack;
    private float startPos;
    private VelocityTracker vt;
    private boolean yielded;

    StackView(Context context, HomeSurface homeSurface, HomeItem homeItem) {
        super(context);
        this.pages = new ArrayList();
        this.signature = null;
        this.loc = new int[2];
        this.dot = new Paint(1);
        this.seenUnread = -1L;
        this.fire = new Runnable() { // from class: app.personal.launcher.StackView.1
            @Override // java.lang.Runnable
            public void run() {
                StackView.this.fired = true;
                StackView.this.performLongClick();
            }
        };
        this.fadeDots = new Runnable() { // from class: app.personal.launcher.StackView.2
            @Override // java.lang.Runnable
            public void run() {
                StackView.this.animateDots(0.0f);
            }
        };
        this.s = homeSurface;
        this.stack = homeItem;
        this.slop = ViewConfiguration.get(context).getScaledTouchSlop();
        setWillNotDraw(false);
        setClipToOutline(true);
        setOutlineProvider(new ViewOutlineProvider() { // from class: app.personal.launcher.StackView.3
            @Override // android.view.ViewOutlineProvider
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), Util.dpf(view.getContext(), 22.0f));
            }
        });
        this.spring = new Spring(0.38f, 0.86f, new Spring.Listener() { // from class: app.personal.launcher.StackView.4
            @Override // app.personal.launcher.Spring.Listener
            public void onEnd() {
                StackView.this.settled();
            }

            @Override // app.personal.launcher.Spring.Listener
            public void onValue(float f) {
                StackView.this.setPos(f);
            }
        });
        sync();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void animateDots(float f) {
        if (this.dotsAnim != null) {
            this.dotsAnim.cancel();
        }
        this.dotsAnim = ValueAnimator.ofFloat(this.dotsAlpha, f);
        this.dotsAnim.setDuration(f > this.dotsAlpha ? 120L : 360L);
        this.dotsAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: app.personal.launcher.StackView.8
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public void onAnimationUpdate(ValueAnimator valueAnimator) {
                StackView.this.dotsAlpha = ((Float) valueAnimator.getAnimatedValue()).floatValue();
                StackView.this.invalidate();
            }
        });
        this.dotsAnim.start();
    }

    private void beginDrag(float f) {
        this.dragY = f;
        this.dragging = true;
        removeCallbacks(this.fire);
        this.spring.cancel();
        this.startPos = this.pos;
        removeCallbacks(this.fadeDots);
        animateDots(1.0f);
        if (getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(true);
        }
    }

    private boolean isFeed(int i) {
        return i >= 0 && i < this.stack.kids.size() && "feed".equals(this.stack.kids.get(i).provider);
    }

    private void noteSeen() {
        LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.StackView.5
            @Override // java.lang.Runnable
            public void run() {
                final long newestArticleId = LauncherApp.I.feedDb.newestArticleId();
                LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.StackView.5.1
                    @Override // java.lang.Runnable
                    public void run() {
                        StackView.this.seenUnread = newestArticleId;
                    }
                });
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void rotateLater(final int i) {
        postDelayed(new Runnable() { // from class: app.personal.launcher.StackView.7
            @Override // java.lang.Runnable
            public void run() {
                if (StackView.this.dragging) {
                    return;
                }
                StackView.this.showPage(i, true);
            }
        }, 450L);
    }

    private boolean scrollsUnder(View view, float f, float f2, int i) {
        if (view == null || view.getVisibility() != 0) {
            return false;
        }
        view.getLocationOnScreen(this.loc);
        float width = view.getWidth() * view.getScaleX();
        float height = view.getHeight() * view.getScaleY();
        if (f < this.loc[0] || f2 < this.loc[1] || f > width + this.loc[0] || f2 > this.loc[1] + height) {
            return false;
        }
        if (view.canScrollVertically(i)) {
            return true;
        }
        if (view instanceof ViewGroup) {
            ViewGroup viewGroup = (ViewGroup) view;
            for (int childCount = viewGroup.getChildCount() - 1; childCount >= 0; childCount--) {
                if (scrollsUnder(viewGroup.getChildAt(childCount), f, f2, i)) {
                    return true;
                }
            }
        }
        return false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void setPos(float f) {
        this.pos = f;
        int max = Math.max(1, getHeight());
        for (int i = 0; i < this.pages.size(); i++) {
            View view = this.pages.get(i);
            float f2 = i - f;
            boolean z = Math.abs(f2) < 0.999f;
            view.setVisibility(z ? 0 : 4);
            if (z) {
                float abs = Math.abs(f2);
                view.setTranslationY(max * f2);
                float f3 = 1.0f - (0.08f * abs);
                view.setScaleX(f3);
                view.setScaleY(f3);
                view.setAlpha(1.0f - (abs * 0.45f));
            }
        }
        invalidate();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void settled() {
        int current = current();
        if (current != this.stack.stackIndex) {
            this.stack.stackIndex = current;
            this.s.model.saveQuiet();
        }
        if (isFeed(current)) {
            noteSeen();
        }
        removeCallbacks(this.fadeDots);
        postDelayed(this.fadeDots, 900L);
    }

    private static String sig(HomeItem homeItem) {
        StringBuilder sb = new StringBuilder();
        for (HomeItem homeItem2 : homeItem.kids) {
            sb.append(homeItem2.type).append(':').append(homeItem2.widgetId).append(':').append(homeItem2.provider).append(';');
        }
        return sb.toString();
    }

    int current() {
        return Util.clampi(Math.round(this.pos), 0, Math.max(0, this.pages.size() - 1));
    }

    @Override // android.view.ViewGroup, android.view.View
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        int size = this.pages.size();
        if (size < 2 || this.dotsAlpha <= 0.01f) {
            return;
        }
        float dpf = Util.dpf(getContext(), 2.6f);
        float dpf2 = Util.dpf(getContext(), 9.0f);
        float width = getWidth() - Util.dpf(getContext(), 9.0f);
        float height = (getHeight() / 2.0f) - (((size - 1) * dpf2) / 2.0f);
        for (int i = 0; i < size; i++) {
            float clamp = Util.clamp(1.0f - Math.abs(i - this.pos), 0.0f, 1.0f);
            this.dot.setColor(Util.mix(1728053247, -1, clamp));
            this.dot.setAlpha(Math.round(this.dot.getAlpha() * this.dotsAlpha));
            canvas.drawCircle(width, (i * dpf2) + height, ((clamp * 0.3f) + 1.0f) * dpf, this.dot);
        }
    }

    @Override // android.view.ViewGroup, android.view.View
    public boolean dispatchTouchEvent(MotionEvent motionEvent) {
        switch (motionEvent.getActionMasked()) {
            case 0:
                this.fired = false;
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

    @Override // android.view.ViewGroup, android.view.View
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        this.spring.cancel();
        removeCallbacks(this.fire);
        removeCallbacks(this.fadeDots);
        if (this.dotsAnim != null) {
            this.dotsAnim.cancel();
        }
        if (this.vt != null) {
            this.vt.recycle();
            this.vt = null;
        }
    }

    @Override // android.view.ViewGroup
    public boolean onInterceptTouchEvent(MotionEvent motionEvent) {
        switch (motionEvent.getActionMasked()) {
            case 0:
                this.downX = motionEvent.getRawX();
                this.downY = motionEvent.getRawY();
                this.dragging = false;
                this.yielded = false;
                this.grip = this.pages.size() > 1 && motionEvent.getX() > ((float) getWidth()) - Util.dpf(getContext(), 30.0f);
                if (this.grip) {
                    removeCallbacks(this.fadeDots);
                    animateDots(1.0f);
                }
                if (this.vt != null) {
                    this.vt.recycle();
                }
                this.vt = VelocityTracker.obtain();
                this.vt.addMovement(motionEvent);
                return false;
            case 1:
            case 3:
                if (this.grip && !this.dragging) {
                    postDelayed(this.fadeDots, 900L);
                }
                return this.fired;
            case 2:
                if (this.vt != null) {
                    this.vt.addMovement(motionEvent);
                }
                if (this.fired) {
                    return true;
                }
                if (this.yielded) {
                    return false;
                }
                float rawX = motionEvent.getRawX() - this.downX;
                float rawY = motionEvent.getRawY() - this.downY;
                if (Math.abs(rawY) <= this.slop || Math.abs(rawY) <= Math.abs(rawX) * 1.2f) {
                    return false;
                }
                if (!this.grip) {
                    if (scrollsUnder(this.pages.get(current()), this.downX, this.downY, rawY < 0.0f ? 1 : -1)) {
                        this.yielded = true;
                        return false;
                    }
                }
                if (this.pages.size() <= 1) {
                    return false;
                }
                beginDrag(motionEvent.getRawY());
                return true;
            default:
                return this.fired;
        }
    }

    @Override // android.view.View
    protected void onSizeChanged(int i, int i2, int i3, int i4) {
        super.onSizeChanged(i, i2, i3, i4);
        setPos(this.pos);
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    /* JADX WARN: Code restructure failed: missing block: B:8:0x001c, code lost:
    
        return true;
     */
    @Override // android.view.View
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public boolean onTouchEvent(android.view.MotionEvent r9) {
        /*
            Method dump skipped, instructions count: 282
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: app.personal.launcher.StackView.onTouchEvent(android.view.MotionEvent):boolean");
    }

    @Override // android.view.ViewGroup, android.view.ViewParent
    public void requestDisallowInterceptTouchEvent(boolean z) {
        if (getParent() == null || !z) {
            return;
        }
        getParent().requestDisallowInterceptTouchEvent(true);
    }

    void showPage(int i, boolean z) {
        int clampi = Util.clampi(i, 0, Math.max(0, this.pages.size() - 1));
        if (z) {
            animateDots(1.0f);
            this.spring.start(this.pos, clampi, 0.0f);
        } else {
            this.spring.cancel();
            setPos(clampi);
            settled();
        }
    }

    void smartRotate() {
        if (!this.stack.smartRotate || this.pages.size() < 2 || this.dragging) {
            return;
        }
        if (Notes.lastTouched != null && System.currentTimeMillis() - Notes.lastTouchedAt < 90000) {
            for (int i = 0; i < this.stack.kids.size(); i++) {
                if (Notes.lastTouched.equals(Notes.idOf(this.stack.kids.get(i).provider))) {
                    Notes.lastTouched = null;
                    if (i != current()) {
                        rotateLater(i);
                        return;
                    }
                    return;
                }
            }
        }
        final int i2 = -1;
        for (int i3 = 0; i3 < this.stack.kids.size(); i3++) {
            if (isFeed(i3)) {
                i2 = i3;
            }
        }
        if (i2 < 0 || i2 == current()) {
            return;
        }
        LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.StackView.6
            @Override // java.lang.Runnable
            public void run() {
                final long newestArticleId = LauncherApp.I.feedDb.newestArticleId();
                LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.StackView.6.1
                    @Override // java.lang.Runnable
                    public void run() {
                        if (StackView.this.seenUnread < 0) {
                            StackView.this.seenUnread = newestArticleId;
                        } else if (newestArticleId > StackView.this.seenUnread) {
                            StackView.this.rotateLater(i2);
                        }
                    }
                });
            }
        });
    }

    void sync() {
        View view;
        String sig = sig(this.stack);
        if (sig.equals(this.signature)) {
            return;
        }
        this.signature = sig;
        HashMap hashMap = new HashMap();
        for (View view2 : this.pages) {
            if (view2.getTag() instanceof String) {
                hashMap.put((String) view2.getTag(), view2);
            }
        }
        this.pages.clear();
        Context context = getContext();
        for (HomeItem homeItem : this.stack.kids) {
            String str = homeItem.type + ":" + homeItem.widgetId + ":" + homeItem.provider;
            View view3 = (View) hashMap.remove(str);
            if (view3 == null) {
                view = homeItem.type == 1 ? HomeActivity.I.makeWidgetHostView(homeItem) : PrismCards.make(context, homeItem);
                view.setTag(str);
                addView(view, new FrameLayout.LayoutParams(-1, -1));
            } else {
                view = view3;
            }
            this.pages.add(view);
        }
        Iterator it = hashMap.values().iterator();
        while (it.hasNext()) {
            removeView((View) it.next());
        }
        for (int childCount = getChildCount() - 1; childCount >= 0; childCount--) {
            View childAt = getChildAt(childCount);
            if (!this.pages.contains(childAt)) {
                removeView(childAt);
            }
        }
        if (this.pages.isEmpty()) {
            TextView text = Ui.text(context, "Empty stack. Touch and hold to add widgets.", 13.0f, -1278619168, null);
            text.setGravity(17);
            text.setBackground(PrismCards.glass(context));
            this.pages.add(text);
            addView(text, new FrameLayout.LayoutParams(-1, -1));
        }
        this.stack.stackIndex = Util.clampi(this.stack.stackIndex, 0, this.pages.size() - 1);
        setPos(this.stack.stackIndex);
    }
}
