package app.personal.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/* loaded from: classes.dex */
public class PageDots extends View {
    private static final int MAX = 24;
    private int count;
    private final float[] cx;
    private float downX;
    private float downY;
    private float gradL;
    private boolean gradOn;
    private float gradR;
    private Shader gradShader;
    private String gradSig;
    private float left;
    private Listener listener;
    private final Paint p;
    private float pos;
    private final RectF rf;
    private float right;
    private final float[] wd;

    public interface Listener {
        void onDotTapped(int i);
    }

    public PageDots(Context context) {
        super(context);
        this.count = 2;
        this.pos = 1.0f;
        this.p = new Paint(1);
        this.rf = new RectF();
        this.cx = new float[24];
        this.wd = new float[24];
        this.gradL = -1.0f;
        this.gradR = -1.0f;
    }

    private float dp(float f) {
        return Util.dpf(getContext(), f);
    }

    private void layout() {
        int min = Math.min(this.count, 24);
        float dp = dp(5.2f);
        float dp2 = dp(19.0f);
        float dp3 = dp(12.0f);
        float dp4 = dp(9.0f);
        int i = 0;
        float max = Math.max(0, min - 1) * dp4;
        while (i < min) {
            this.wd[i] = (i == 0 ? dp3 : dp) + (Util.clamp(1.0f - Math.abs(i - this.pos), 0.0f, 1.0f) * (dp2 - dp));
            max += this.wd[i];
            i++;
        }
        float width = (getWidth() - max) / 2.0f;
        this.left = width;
        for (int i2 = 0; i2 < min; i2++) {
            this.cx[i2] = (this.wd[i2] / 2.0f) + width;
            width += this.wd[i2] + dp4;
        }
        this.right = width - dp4;
    }

    @Override // android.view.View
    protected void onDraw(Canvas canvas) {
        layout();
        float dp = dp(2.6f);
        float height = getHeight() / 2.0f;
        int i = HomeActivity.I != null ? HomeActivity.I.pal.homeAccent : -8395798;
        if (HomeActivity.I != null && (this.gradL != this.left || this.gradR != this.right || this.gradOn != Gfx.gradientOn() || !Tint.signature().equals(this.gradSig))) {
            this.gradSig = Tint.signature();
            this.gradL = this.left;
            this.gradR = this.right;
            this.gradOn = Gfx.gradientOn();
            Pal pal = HomeActivity.I.pal;
            this.gradShader = this.gradOn ? new LinearGradient(this.left, 0.0f, Math.max(this.left + 1.0f, this.right), 0.0f, Gfx.homeGradA(pal), Gfx.homeGradB(pal), Shader.TileMode.CLAMP) : null;
        }
        Shader shader = this.gradShader;
        int i2 = 0;
        while (true) {
            int i3 = i2;
            if (i3 >= Math.min(this.count, 24)) {
                return;
            }
            float clamp = Util.clamp(1.0f - Math.abs(i3 - this.pos), 0.0f, 1.0f);
            if (i3 == 0) {
                Glyphs.draw(canvas, 16, this.cx[i3], height, dp((clamp * 2.0f) + 9.0f), Util.mix(-1996488705, i, clamp), false);
            } else {
                this.p.setStyle(Paint.Style.FILL);
                float f = this.wd[i3] / 2.0f;
                this.rf.set(this.cx[i3] - f, height - dp, f + this.cx[i3], height + dp);
                this.p.setColor(1728053247);
                canvas.drawRoundRect(this.rf, dp, dp, this.p);
                if (clamp > 0.0f) {
                    if (shader != null) {
                        this.p.setShader(shader);
                        this.p.setAlpha(Math.round(clamp * 255.0f));
                    } else {
                        this.p.setColor(Util.withAlpha(i, Math.round(clamp * 255.0f)));
                    }
                    canvas.drawRoundRect(this.rf, dp, dp, this.p);
                    this.p.setShader(null);
                    this.p.setAlpha(255);
                }
            }
            i2 = i3 + 1;
        }
    }

    @Override // android.view.View
    protected void onMeasure(int i, int i2) {
        setMeasuredDimension(View.MeasureSpec.getSize(i), Util.dp(getContext(), 20.0f));
    }

    @Override // android.view.View
    public boolean onTouchEvent(MotionEvent motionEvent) {
        int i = 0;
        if (this.listener == null || getAlpha() < 0.5f) {
            return false;
        }
        float dp = dp(14.0f);
        switch (motionEvent.getActionMasked()) {
            case 0:
                layout();
                if (motionEvent.getX() < this.left - dp || motionEvent.getX() > dp + this.right) {
                    break;
                } else {
                    this.downX = motionEvent.getX();
                    this.downY = motionEvent.getY();
                    break;
                }
            case 1:
                int scaledTouchSlop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
                if (Math.abs(motionEvent.getX() - this.downX) <= scaledTouchSlop && Math.abs(motionEvent.getY() - this.downY) <= scaledTouchSlop) {
                    layout();
                    for (int i2 = 1; i2 < Math.min(this.count, 24); i2++) {
                        if (Math.abs(this.cx[i2] - motionEvent.getX()) < Math.abs(this.cx[i] - motionEvent.getX())) {
                            i = i2;
                        }
                    }
                    Util.tick(this);
                    this.listener.onDotTapped(i);
                    break;
                }
                break;
        }
        return false;
    }

    public void set(int i, float f) {
        this.count = i;
        this.pos = f;
        invalidate();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }
}
