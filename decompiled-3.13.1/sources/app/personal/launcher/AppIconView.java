package app.personal.launcher;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import app.personal.launcher.FolderArt;
import app.personal.launcher.IconStore;
import java.util.ArrayList;

/* loaded from: classes.dex */
public class AppIconView extends View {
    private static final float BAND_ANGLE = 28.0f;
    private static final int[] LOC = new int[2];
    private static final float NX = (float) Math.cos(Math.toRadians(28.0d));
    private static final float NY = (float) Math.sin(Math.toRadians(28.0d));
    private static Bitmap tileRim;
    private static Bitmap tileRimFor;
    private final float badgeMinH;
    private final Paint badgePaint;
    private final RectF badgeR;
    private Shader badgeShader;
    private float badgeShaderL;
    private float badgeShaderR;
    private String badgeSig;
    private final TextPaint badgeText;
    private LinearGradient band;
    private int bandLook;
    private final Matrix bandM;
    private String bandSig;
    private int bandSize;
    private float baseInset;
    private float bodyK;
    private boolean depth;
    private final float dotMinR;
    private boolean editing;
    private float ellipsisPad;
    public AppEntry entry;
    private IconStore.Layers folderLayers;
    private String folderSig;
    private float gap;
    private boolean glass;
    private RadialGradient glint;
    private IconStore.Layers glintFor;
    private final Matrix glintM;
    private Bitmap glintMask;
    private final Paint glintPaint;
    private int glintSize;
    private Bitmap icon;
    private final Paint iconPaint;
    public HomeItem item;
    private String[] kidBadgeKeys;
    private String label;
    private float labelH;
    private int lastBadge;
    private ValueAnimator launchAnim;
    private float launchP;
    private final Runnable launchReset;
    private IconStore.Layers layers;
    private boolean layersAsked;
    private final IconStore.LayersReady layersReady;
    private float lift;
    private RadialGradient light;
    private int lightFor;
    private final Matrix lightM;
    private final Paint lightPaint;
    private final Paint pickPaint;
    private float pickR;
    private Shader pickShader;
    private String pickSig;
    private float pickX;
    private float pickY;
    private boolean picked;
    private float press;
    private ValueAnimator pressAnim;
    private final ValueAnimator.AnimatorUpdateListener pressUpdate;
    private float pulse;
    private ValueAnimator pulseAnim;
    private Bitmap refl;
    private Bitmap reflFor;
    private final Paint reflPaint;
    private Bitmap shGlyph;
    private Object shGlyphFor;
    private Bitmap shGlyphRim;
    private final Paint shPaint;
    private final float shadowDy;
    private final float shadowR;
    private boolean shine;
    private boolean showLabel;
    private int shownFor;
    private CharSequence shownLabel;
    private float shownSize;
    private final Runnable startPulse;
    private final TextPaint textPaint;
    private final Path tick;
    private int touchFor;
    private final Matrix touchM;
    private final Paint touchPaint;
    private RadialGradient touchShader;
    private float touchX;
    private float touchY;

    public AppIconView(Context context) {
        super(context);
        this.label = "";
        this.showLabel = true;
        this.iconPaint = new Paint(3);
        this.textPaint = new TextPaint(1);
        this.shownFor = -1;
        this.lightPaint = new Paint(3);
        this.lightFor = -1;
        this.lightM = new Matrix();
        this.touchPaint = new Paint(3);
        this.touchM = new Matrix();
        this.touchX = -1.0f;
        this.touchY = -1.0f;
        this.lastBadge = -1;
        this.startPulse = new Runnable() { // from class: app.personal.launcher.AppIconView.1
            @Override // java.lang.Runnable
            public void run() {
                if (AppIconView.this.pulseAnim != null) {
                    AppIconView.this.pulseAnim.cancel();
                }
                AppIconView.this.pulseAnim = ValueAnimator.ofFloat(0.0f, 1.0f);
                AppIconView.this.pulseAnim.setDuration(520L);
                AppIconView.this.pulseAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: app.personal.launcher.AppIconView.1.1
                    @Override // android.animation.ValueAnimator.AnimatorUpdateListener
                    public void onAnimationUpdate(ValueAnimator valueAnimator) {
                        AppIconView.this.pulse = ((Float) valueAnimator.getAnimatedValue()).floatValue();
                        AppIconView.this.invalidate();
                    }
                });
                AppIconView.this.pulseAnim.start();
            }
        };
        this.badgePaint = new Paint(1);
        this.badgeText = new TextPaint(1);
        this.badgeR = new RectF();
        this.layersReady = new IconStore.LayersReady() { // from class: app.personal.launcher.AppIconView.2
            @Override // app.personal.launcher.IconStore.LayersReady
            public void onLayers(AppEntry appEntry, IconStore.Layers layers) {
                if (appEntry == AppIconView.this.entry && layers.tile.getWidth() == LauncherApp.I.icons.sizePx) {
                    AppIconView.this.layers = layers;
                    AppIconView.this.invalidate();
                }
            }
        };
        this.launchReset = new Runnable() { // from class: app.personal.launcher.AppIconView.3
            @Override // java.lang.Runnable
            public void run() {
                AppIconView.this.launchP = 0.0f;
                AppIconView.this.invalidate();
            }
        };
        this.pickPaint = new Paint(1);
        this.tick = new Path();
        this.pickX = -1.0f;
        this.reflPaint = new Paint(2);
        this.shPaint = new Paint(3);
        this.bandM = new Matrix();
        this.bandLook = -1;
        this.bandSize = -1;
        this.glintPaint = new Paint(3);
        this.glintSize = -1;
        this.glintM = new Matrix();
        this.badgeShaderL = -1.0f;
        this.badgeShaderR = -1.0f;
        this.pressUpdate = new ValueAnimator.AnimatorUpdateListener() { // from class: app.personal.launcher.AppIconView.6
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public void onAnimationUpdate(ValueAnimator valueAnimator) {
                AppIconView.this.press = ((Float) valueAnimator.getAnimatedValue()).floatValue();
                AppIconView.this.invalidate();
            }
        };
        setClickable(true);
        setLongClickable(true);
        this.textPaint.setTypeface(Ui.medium());
        this.textPaint.setColor(-1);
        this.textPaint.setTextAlign(Paint.Align.CENTER);
        this.textPaint.setShadowLayer(Util.dpf(context, 2.5f), 0.0f, Util.dpf(context, 1.0f), -1728053248);
        this.badgeText.setColor(-1);
        this.badgeText.setTypeface(Ui.bold());
        this.badgeText.setTextAlign(Paint.Align.CENTER);
        this.badgePaint.setColor(-50384);
        this.badgeMinH = Util.dpf(context, 19.0f);
        this.dotMinR = Util.dpf(context, 4.5f);
        this.shadowR = Util.dpf(context, 2.0f);
        this.shadowDy = Util.dpf(context, 0.5f);
        this.badgePaint.setShadowLayer(this.shadowR, 0.0f, this.shadowDy, 1426063360);
        refreshMetrics();
    }

    private static int[] alphaOf(Bitmap bitmap, boolean z) {
        try {
            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            int[] iArr = new int[width * height];
            bitmap.getPixels(iArr, 0, width, 0, 0, width, height);
            for (int i = 0; i < iArr.length; i++) {
                int i2 = iArr[i] >>> 24;
                if (z) {
                    i2 = i2 < 110 ? 0 : Math.min(255, ((i2 - 110) * 255) / 90);
                }
                iArr[i] = i2;
            }
            return iArr;
        } catch (Throwable th) {
            return null;
        }
    }

    private void animatePress(float f) {
        if (this.pressAnim != null) {
            this.pressAnim.cancel();
        }
        this.pressAnim = ValueAnimator.ofFloat(this.press, f);
        this.pressAnim.setDuration(f > this.press ? 90L : 220L);
        this.pressAnim.addUpdateListener(this.pressUpdate);
        this.pressAnim.start();
    }

    private void askLayers() {
        this.layers = null;
        this.layersAsked = false;
        if (this.entry == null || !depthOn()) {
            return;
        }
        this.layers = LauncherApp.I.icons.cachedLayers(this.entry);
        if (this.layers == null) {
            this.layersAsked = true;
            LauncherApp.I.icons.requestLayers(this.entry, this.layersReady);
        }
    }

    private void badgeColours(float f, float f2, boolean z) {
        if (LauncherApp.I.prefs.badgeRed()) {
            this.badgePaint.setShader(null);
            this.badgePaint.setColor(-50384);
            this.badgePaint.setShadowLayer(this.shadowR, 0.0f, this.shadowDy, 1426063360);
            this.badgeText.setColor(-1);
            return;
        }
        String signature = Tint.signature();
        if (this.badgeShader == null || f != this.badgeShaderL || f2 != this.badgeShaderR || !signature.equals(this.badgeSig)) {
            this.badgeShader = new LinearGradient(f, 0.0f, Math.max(1.0f + f, f2), 0.0f, Tint.start(), Tint.end(), Shader.TileMode.CLAMP);
            this.badgeShaderL = f;
            this.badgeShaderR = f2;
            this.badgeSig = signature;
        }
        this.badgePaint.setColor(-16777216);
        this.badgePaint.setShader(this.badgeShader);
        this.badgePaint.setShadowLayer(z ? this.shadowR * 2.6f : this.shadowR * 1.8f, 0.0f, 0.0f, Util.withAlpha(Tint.start(), z ? 204 : 140));
        this.badgeText.setColor(-16311774);
    }

    private int badgeCount() {
        if (Badges.style() == 0) {
            return 0;
        }
        if (this.entry != null) {
            return Badges.count(this.entry.badgeKey);
        }
        if (this.item == null || !this.item.isFolder() || this.kidBadgeKeys == null) {
            return 0;
        }
        int i = 0;
        for (String str : this.kidBadgeKeys) {
            i += Badges.count(str);
        }
        return i;
    }

    private boolean depthOn() {
        return this.depth && LauncherApp.I.prefs.depth() && LauncherApp.I.prefs.tilt() && IconStore.layered() && LauncherApp.I.prefs.glassLook() != 8;
    }

    private void drawBadge(Canvas canvas, float f, float f2, int i) {
        float f3;
        int badgeCount = badgeCount();
        if (this.lastBadge >= 0 && badgeCount > this.lastBadge) {
            post(this.startPulse);
        }
        this.lastBadge = badgeCount;
        if (badgeCount <= 0) {
            return;
        }
        float sin = (this.pulse <= 0.0f || this.pulse >= 1.0f) ? 1.0f : 1.0f + (0.3f * ((float) Math.sin(3.141592653589793d * this.pulse)));
        float f4 = (i + f) - (i * 0.02f);
        float max = Math.max(this.badgeMinH, i * 0.34f);
        if (LauncherApp.I.prefs.badgeRed()) {
            f3 = this.shadowR;
        } else {
            f3 = (Badges.style() == 1 ? 2.6f : 1.8f) * this.shadowR;
        }
        float max2 = Math.max((i * 0.1f) + f2, f3 + (max / 2.0f));
        if (Badges.style() == 1) {
            float max3 = Math.max(this.dotMinR, i * 0.1f);
            float f5 = f4 - (0.6f * max3);
            badgeColours(f5 - max3, f5 + max3, true);
            canvas.drawCircle(f5, (0.2f * max3) + max2, sin * max3, this.badgePaint);
            return;
        }
        String valueOf = badgeCount > 99 ? "99+" : String.valueOf(badgeCount);
        this.badgeText.setTextSize(0.62f * max);
        this.badgeR.set((f4 - Math.max(max, this.badgeText.measureText(valueOf) + (0.55f * max))) + (0.25f * max), max2 - (0.5f * max), f4 + (0.25f * max), max2 + (0.5f * max));
        badgeColours(this.badgeR.left, this.badgeR.right, false);
        int save = canvas.save();
        if (sin != 1.0f) {
            canvas.scale(sin, sin, this.badgeR.centerX(), this.badgeR.centerY());
        }
        canvas.drawRoundRect(this.badgeR, max / 2.0f, max / 2.0f, this.badgePaint);
        canvas.drawText(valueOf, this.badgeR.centerX(), this.badgeR.centerY() - ((this.badgeText.ascent() + this.badgeText.descent()) / 2.0f), this.badgeText);
        canvas.restoreToCount(save);
    }

    private void drawGlint(Canvas canvas, IconStore.Layers layers, float f, float f2, int i) {
        if (this.glintFor != layers) {
            this.glintMask = layers.glyph.extractAlpha();
            this.glintFor = layers;
        }
        if (this.glint == null || this.glintSize != i) {
            this.glint = new RadialGradient(0.0f, 0.0f, i * 0.42f, new int[]{-1711276033, 654311423, 16777215}, new float[]{0.0f, 0.4f, 1.0f}, Shader.TileMode.CLAMP);
            this.glintSize = i;
            this.glintPaint.setShader(this.glint);
        }
        this.glintM.setTranslate((i * (0.42f - (0.55f * Tilt.I.x))) + f, (i * (0.28f - (0.45f * Tilt.I.y))) + f2);
        this.glint.setLocalMatrix(this.glintM);
        canvas.drawBitmap(this.glintMask, f, f2, this.glintPaint);
    }

    private void drawLight(Canvas canvas, float f, float f2, int i) {
        if (this.light == null || this.lightFor != i) {
            this.light = new RadialGradient(0.0f, 0.0f, 0.62f * i, new int[]{1124073471, 352321535, 16777215}, new float[]{0.0f, 0.5f, 1.0f}, Shader.TileMode.CLAMP);
            this.lightFor = i;
            this.lightPaint.setShader(this.light);
        }
        this.lightM.setTranslate((i * (0.5f - (0.4f * Tilt.I.x))) + f, (i * (0.22f - (0.32f * Tilt.I.y))) + f2);
        this.light.setLocalMatrix(this.lightM);
        Bitmap glassMask = LauncherApp.I.icons.glassMask();
        if (glassMask != null) {
            canvas.drawBitmap(glassMask, f, f2, this.lightPaint);
        }
    }

    private void drawPick(Canvas canvas, float f, float f2, int i) {
        float max = Math.max(Util.dpf(getContext(), 9.0f), i * 0.15f);
        float f3 = f + (0.55f * max);
        float max2 = Math.max((0.55f * max) + f2, 2.0f + max);
        this.pickPaint.setShader(null);
        this.pickPaint.setStyle(Paint.Style.FILL);
        if (!this.picked) {
            this.pickPaint.setColor(1929379840);
            canvas.drawCircle(f3, max2, max, this.pickPaint);
            this.pickPaint.setStyle(Paint.Style.STROKE);
            this.pickPaint.setStrokeWidth(Math.max(1.5f, 0.14f * max));
            this.pickPaint.setColor(-419430401);
            canvas.drawCircle(f3, max2, 0.88f * max, this.pickPaint);
            return;
        }
        String signature = Tint.signature();
        if (this.pickShader == null || f3 != this.pickX || max2 != this.pickY || max != this.pickR || !signature.equals(this.pickSig)) {
            this.pickShader = new LinearGradient(f3 - max, max2 - max, f3 + max, max2 + max, Tint.start(), Tint.end(), Shader.TileMode.CLAMP);
            this.pickX = f3;
            this.pickY = max2;
            this.pickR = max;
            this.pickSig = signature;
        }
        this.pickPaint.setColor(-16777216);
        this.pickPaint.setShader(this.pickShader);
        this.pickPaint.setShadowLayer(0.5f * max, 0.0f, 0.0f, Util.withAlpha(Tint.start(), 153));
        canvas.drawCircle(f3, max2, max, this.pickPaint);
        this.pickPaint.clearShadowLayer();
        this.pickPaint.setShader(null);
        this.pickPaint.setStyle(Paint.Style.STROKE);
        this.pickPaint.setStrokeWidth(0.22f * max);
        this.pickPaint.setStrokeCap(Paint.Cap.ROUND);
        this.pickPaint.setStrokeJoin(Paint.Join.ROUND);
        this.pickPaint.setColor(-16311774);
        this.tick.reset();
        this.tick.moveTo(f3 - (0.42f * max), (0.02f * max) + max2);
        this.tick.lineTo(f3 - (0.1f * max), (0.34f * max) + max2);
        this.tick.lineTo((0.45f * max) + f3, max2 - (0.3f * max));
        canvas.drawPath(this.tick, this.pickPaint);
    }

    private void drawReflection(Canvas canvas, float f, float f2, int i) {
        if (LauncherApp.I.prefs.reflection() == 0) {
            return;
        }
        if (this.refl == null || this.reflFor != this.icon || this.refl.getWidth() != i) {
            this.refl = makeReflection(this.icon, i);
            this.reflFor = this.icon;
        }
        if (this.refl != null) {
            this.reflPaint.setAlpha(Math.round((r0 * 255) / 100.0f));
            canvas.drawBitmap(this.refl, (Tilt.I.x * i * 0.03f) + f, (i * 1.02f) + f2, this.reflPaint);
        }
    }

    private void drawShimmer(Canvas canvas, float f, float f2, int i, IconStore.Layers layers, float f3, float f4) {
        int[] alphaOf;
        int shimmer = LauncherApp.I.prefs.shimmer();
        if (shimmer == 0) {
            return;
        }
        float clamp = Util.clamp((((float) Math.hypot(Tilt.I.x, Tilt.I.y)) * 2.6f) - 0.06f, 0.0f, 1.0f);
        if (clamp > 0.0f) {
            int glassLook = LauncherApp.I.prefs.glassLook();
            boolean bareLook = IconStore.bareLook(glassLook);
            Bitmap glassMask = bareLook ? null : LauncherApp.I.icons.glassMask();
            Bitmap bitmap = layers != null ? layers.glyph : bareLook ? this.icon : null;
            if (layers == null) {
                f3 = f;
            }
            if (layers == null) {
                f4 = f2;
            }
            if (bitmap != this.shGlyphFor) {
                this.shGlyph = null;
                this.shGlyphRim = null;
                this.shGlyphFor = bitmap;
                if (bitmap != null && bitmap.getWidth() == i && (alphaOf = alphaOf(bitmap, true)) != null) {
                    this.shGlyph = toMask(alphaOf, i, i);
                    this.shGlyphRim = toMask(rim(alphaOf, i, i, Math.max(1, Math.round(i * 0.02f))), i, i);
                }
            }
            if (glassMask != null && (tileRim == null || tileRimFor != glassMask)) {
                int[] alphaOf2 = alphaOf(glassMask, false);
                tileRim = alphaOf2 == null ? null : toMask(rim(alphaOf2, glassMask.getWidth(), glassMask.getHeight(), Math.max(1, Math.round(i * 0.025f))), glassMask.getWidth(), glassMask.getHeight());
                tileRimFor = glassMask;
            }
            ensureBand(i, glassLook);
            View rootView = getRootView();
            float max = Math.max(1, rootView.getWidth());
            float max2 = Math.max(1, rootView.getHeight());
            getLocationInWindow(LOC);
            float f5 = (((max2 * NY) + (max * NX)) * (((((r7 * 0.7f) + 0.5f) + (r8 * 0.45f)) * 1.4f) - 0.2f)) - ((LOC[0] * NX) + (LOC[1] * NY));
            this.bandM.setRotate(BAND_ANGLE);
            this.bandM.postTranslate(NX * f5, f5 * NY);
            this.band.setLocalMatrix(this.bandM);
            float f6 = (shimmer / 100.0f) * clamp;
            int round = Math.round(255.0f * Util.clamp(this.bodyK * f6, 0.0f, 1.0f));
            int round2 = Math.round(Util.clamp(f6 * 1.35f, 0.0f, 1.0f) * 255.0f);
            if (glassMask != null) {
                this.shPaint.setAlpha(round);
                canvas.drawBitmap(glassMask, f, f2, this.shPaint);
                if (tileRim != null) {
                    this.shPaint.setAlpha(round2);
                    canvas.drawBitmap(tileRim, f, f2, this.shPaint);
                }
            } else if (this.shGlyph != null) {
                this.shPaint.setAlpha(round);
                canvas.drawBitmap(this.shGlyph, f3, f4, this.shPaint);
            }
            if (this.shGlyphRim != null) {
                this.shPaint.setAlpha(Math.round((bareLook ? 1.0f : 0.7f) * round2));
                canvas.drawBitmap(this.shGlyphRim, f3, f4, this.shPaint);
            }
        }
    }

    private void drawTouch(Canvas canvas, float f, float f2, int i) {
        if (this.touchShader == null || this.touchFor != i) {
            Pal pal = HomeActivity.I != null ? HomeActivity.I.pal : null;
            int mix = pal != null ? Util.mix(Gfx.homeGradA(pal), Gfx.homeGradB(pal), 0.35f) : -6297872;
            this.touchShader = new RadialGradient(0.0f, 0.0f, i * 0.7f, new int[]{Util.withAlpha(mix, 128), Util.withAlpha(mix, 38), Util.withAlpha(mix, 0)}, new float[]{0.0f, 0.45f, 1.0f}, Shader.TileMode.CLAMP);
            this.touchFor = i;
            this.touchPaint.setShader(this.touchShader);
        }
        this.touchM.setTranslate(Util.clamp(this.touchX, f, i + f), Util.clamp(this.touchY, f2, i + f2));
        this.touchShader.setLocalMatrix(this.touchM);
        this.touchPaint.setAlpha(Math.round(Util.clamp(this.press, 0.0f, 1.0f) * 255.0f));
        Bitmap glassMask = LauncherApp.I.icons.glassMask();
        if (glassMask != null) {
            canvas.drawBitmap(glassMask, f, f2, this.touchPaint);
        }
    }

    private void ensureBand(int i, int i2) {
        float f;
        int[] iArr;
        String signature = Tint.signature();
        if (this.band != null && this.bandLook == i2 && this.bandSize == i && signature.equals(this.bandSig)) {
            return;
        }
        float[] fArr = null;
        if (i2 == 4 || i2 == 10) {
            f = i * 0.9f;
            iArr = new int[]{16732026, -1191227526, -1191193270, -1200881766, -1203051521, -1200980993, -1192924161, 15035391};
            this.bodyK = i2 == 4 ? 0.6f : 0.22f;
        } else if (i2 == 5) {
            f = i * 0.45f;
            iArr = new int[]{16777215, 1090519039, -1, 822083583, 16777215, -1929379841, 16777215};
            fArr = new float[]{0.0f, 0.28f, 0.4f, 0.5f, 0.62f, 0.74f, 0.9f};
            this.bodyK = 0.65f;
        } else if (i2 == 3 || i2 == 7) {
            int start = Tint.start();
            int end = Tint.end();
            f = 0.55f * i;
            iArr = new int[]{Util.withAlpha(start, 0), Util.withAlpha(start, 192), -251658241, Util.withAlpha(end, 192), Util.withAlpha(end, 0)};
            this.bodyK = 0.55f;
        } else {
            f = i * 0.6f;
            int mix = Util.mix(-1, Tint.start(), 0.18f);
            iArr = new int[]{16777215, Util.withAlpha(mix, 85), -419430401, Util.withAlpha(mix, 85), 16777215};
            this.bodyK = (i2 == 11 || i2 == 9) ? 0.5f : 0.32f;
        }
        this.band = new LinearGradient(-f, 0.0f, f, 0.0f, iArr, fArr, Shader.TileMode.CLAMP);
        this.shPaint.setShader(this.band);
        this.bandLook = i2;
        this.bandSize = i;
        this.bandSig = signature;
    }

    public static float iconCenterY(Context context, float f, boolean z) {
        int i = LauncherApp.I.icons.sizePx;
        return ((f - (((z ? Util.dpf(context, 5.0f) : 0.0f) + i) + (z ? labelHeight(context) : 0.0f))) / 2.0f) + (i / 2.0f);
    }

    public static float labelHeight(Context context) {
        return Util.dpf(context, LauncherApp.I.prefs.labelSizeSp() * 1.17f);
    }

    private static Bitmap makeReflection(Bitmap bitmap, int i) {
        try {
            int max = Math.max(4, Math.round(i * 0.34f));
            Bitmap createBitmap = Bitmap.createBitmap(i, max, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(createBitmap);
            Matrix matrix = new Matrix();
            matrix.setScale(i / bitmap.getWidth(), (-i) / bitmap.getHeight());
            matrix.postTranslate(0.0f, i);
            canvas.drawBitmap(bitmap, matrix, new Paint(2));
            Bitmap createScaledBitmap = Bitmap.createScaledBitmap(createBitmap, Math.max(1, i / 5), Math.max(1, max / 5), true);
            createBitmap.recycle();
            Bitmap createBitmap2 = Bitmap.createBitmap(i, max, Bitmap.Config.ARGB_8888);
            Canvas canvas2 = new Canvas(createBitmap2);
            canvas2.drawBitmap(createScaledBitmap, (Rect) null, new Rect(0, 0, i, max), new Paint(2));
            createScaledBitmap.recycle();
            Paint paint = new Paint();
            paint.setShader(new LinearGradient(0.0f, 0.0f, 0.0f, max, new int[]{-1946157056, 637534208, 0}, new float[]{0.0f, 0.45f, 1.0f}, Shader.TileMode.CLAMP));
            paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            canvas2.drawRect(0.0f, 0.0f, i, max, paint);
            return createBitmap2;
        } catch (Throwable th) {
            return null;
        }
    }

    private void refreshMetrics() {
        Context context = getContext();
        this.textPaint.setTextSize(Util.dpf(context, LauncherApp.I.prefs.labelSizeSp()));
        this.labelH = labelHeight(context);
        this.gap = Util.dpf(context, 5.0f);
        this.baseInset = Util.dpf(context, 3.0f);
        this.ellipsisPad = Util.dpf(context, 6.0f);
    }

    private static int[] rim(int[] iArr, int i, int i2, int i3) {
        int[] iArr2 = new int[i * i2];
        for (int i4 = 0; i4 < i2; i4++) {
            for (int i5 = 0; i5 < i; i5++) {
                int i6 = (i4 * i) + i5;
                int i7 = iArr[i6];
                if (i7 != 0) {
                    iArr2[i6] = i7 - Math.min(Math.min(Math.min(Math.min(i7, i5 - i3 >= 0 ? iArr[i6 - i3] : 0), i5 + i3 < i ? iArr[i6 + i3] : 0), i4 - i3 >= 0 ? iArr[i6 - (i3 * i)] : 0), i4 + i3 < i2 ? iArr[(i3 * i) + i6] : 0);
                }
            }
        }
        return iArr2;
    }

    private static Bitmap toMask(int[] iArr, int i, int i2) {
        int[] iArr2 = new int[i * i2];
        for (int i3 = 0; i3 < iArr2.length; i3++) {
            iArr2[i3] = iArr[i3] << 24;
        }
        Bitmap createBitmap = Bitmap.createBitmap(iArr2, i, i2, Bitmap.Config.ARGB_8888);
        Bitmap extractAlpha = createBitmap.extractAlpha();
        createBitmap.recycle();
        return extractAlpha;
    }

    private void updateTiltWatch() {
        boolean z = true;
        this.glass = (this.entry != null && LauncherApp.I.icons.isGlass(this.entry)) || (this.entry == null && this.folderLayers != null);
        Prefs prefs = LauncherApp.I.prefs;
        if (!this.glass || (!prefs.tilt() && ((!this.depth && !this.shine) || prefs.shimmer() <= 0))) {
            z = false;
        }
        if (isAttachedToWindow() && z && Tilt.enabled()) {
            Tilt.I.watch(this);
        } else {
            Tilt.I.unwatch(this);
        }
    }

    public void bind(AppEntry appEntry, boolean z) {
        this.entry = appEntry;
        this.item = null;
        this.folderSig = null;
        this.kidBadgeKeys = null;
        this.label = appEntry.label;
        this.shownLabel = null;
        this.lastBadge = -1;
        this.showLabel = z;
        this.icon = LauncherApp.I.icons.get(appEntry);
        this.folderLayers = null;
        askLayers();
        setContentDescription(appEntry.label);
        updateTiltWatch();
        invalidate();
    }

    public void bindFolder(HomeItem homeItem, boolean z) {
        this.item = homeItem;
        this.entry = null;
        this.label = homeItem.title == null ? "Folder" : homeItem.title;
        this.shownLabel = null;
        this.lastBadge = -1;
        this.showLabel = z;
        boolean isNight = Util.isNight(getContext());
        StringBuilder sb = new StringBuilder();
        sb.append(LauncherApp.I.icons.sizePx).append('|').append(LauncherApp.I.prefs.iconMode()).append('|').append(isNight).append('|').append(LauncherApp.I.icons.generation());
        ArrayList arrayList = new ArrayList();
        for (HomeItem homeItem2 : homeItem.kids) {
            AppEntry find = LauncherApp.I.apps.find(homeItem2.pkg, homeItem2.cls, homeItem2.serial);
            if (find != null) {
                arrayList.add(find);
                sb.append('|').append(find.componentKey());
            }
        }
        String sb2 = sb.toString();
        this.kidBadgeKeys = new String[homeItem.kids.size()];
        int i = 0;
        while (true) {
            int i2 = i;
            if (i2 >= this.kidBadgeKeys.length) {
                break;
            }
            HomeItem homeItem3 = homeItem.kids.get(i2);
            this.kidBadgeKeys[i2] = Badges.keyFor(homeItem3.pkg, homeItem3.serial);
            i = i2 + 1;
        }
        if (this.icon == null || !sb2.equals(this.folderSig)) {
            FolderArt.Result make = FolderArt.make(arrayList, LauncherApp.I.icons.sizePx, isNight);
            this.icon = make.icon;
            this.folderLayers = make.layers;
            this.folderSig = sb2;
        }
        this.layers = null;
        setContentDescription(this.label + " folder");
        updateTiltWatch();
        invalidate();
    }

    public Bitmap iconBitmap() {
        return this.icon;
    }

    public boolean labelShown() {
        return this.showLabel;
    }

    public void liftThen(final Runnable runnable) {
        if (this.launchAnim == null || !this.launchAnim.isRunning()) {
            removeCallbacks(this.launchReset);
            if (!LauncherApp.I.prefs.launchLift() || !ValueAnimator.areAnimatorsEnabled()) {
                runnable.run();
                return;
            }
            this.launchAnim = ValueAnimator.ofFloat(0.0f, 1.0f);
            this.launchAnim.setDuration(130L);
            this.launchAnim.setInterpolator(new DecelerateInterpolator(1.6f));
            this.launchAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: app.personal.launcher.AppIconView.4
                @Override // android.animation.ValueAnimator.AnimatorUpdateListener
                public void onAnimationUpdate(ValueAnimator valueAnimator) {
                    AppIconView.this.launchP = ((Float) valueAnimator.getAnimatedValue()).floatValue();
                    AppIconView.this.invalidate();
                }
            });
            this.launchAnim.addListener(new AnimatorListenerAdapter() { // from class: app.personal.launcher.AppIconView.5
                private boolean cancelled;

                @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
                public void onAnimationCancel(Animator animator) {
                    this.cancelled = true;
                }

                @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
                public void onAnimationEnd(Animator animator) {
                    if (!this.cancelled) {
                        runnable.run();
                    }
                    AppIconView.this.postDelayed(AppIconView.this.launchReset, 650L);
                }
            });
            this.launchAnim.start();
        }
    }

    @Override // android.view.View
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateTiltWatch();
        Badges.track(this);
    }

    @Override // android.view.View
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        Tilt.I.unwatch(this);
        Badges.untrack(this);
    }

    @Override // android.view.View
    protected void onDraw(Canvas canvas) {
        float f;
        float f2;
        if (this.icon == null) {
            return;
        }
        int width = getWidth();
        int height = getHeight();
        int i = LauncherApp.I.icons.sizePx;
        float f3 = this.showLabel ? this.labelH : 0.0f;
        float f4 = this.showLabel ? this.gap : 0.0f;
        float f5 = (height - ((i + f4) + f3)) / 2.0f;
        float f6 = width / 2.0f;
        float f7 = f6 - (i / 2.0f);
        float f8 = (this.picked ? 0.04f : 0.0f) + (0.06f * this.lift) + (1.0f - (0.1f * this.press));
        canvas.save();
        canvas.scale(f8, f8, f6, (i / 2.0f) + f5);
        IconStore.Layers layers = depthOn() ? this.entry != null ? this.layers : this.folderLayers : null;
        if (layers != null && layers.tile.getWidth() != i) {
            layers = null;
        }
        if (this.depth && this.glass) {
            drawReflection(canvas, f7, f5, i);
        }
        if (layers != null) {
            float f9 = i * 0.035f;
            float f10 = f7 - (Tilt.I.x * f9);
            float f11 = f5 - (f9 * Tilt.I.y);
            canvas.drawBitmap(layers.tile, f7, f5, this.iconPaint);
            int save = canvas.save();
            if (this.launchP > 0.0f) {
                f11 -= (i * 0.1f) * this.launchP;
                float f12 = 1.0f + (0.16f * this.launchP);
                canvas.scale(f12, f12, (i / 2.0f) + f10, (i / 2.0f) + f11);
            }
            canvas.drawBitmap(layers.glyph, f10, f11, this.iconPaint);
            if (LauncherApp.I.prefs.glassLook() == 11) {
                drawGlint(canvas, layers, f10, f11, i);
            }
            canvas.restoreToCount(save);
            f = f11;
            f2 = f10;
        } else {
            int save2 = canvas.save();
            if (this.launchP > 0.0f) {
                float f13 = 1.0f + (0.1f * this.launchP);
                canvas.translate(0.0f, (-i) * 0.06f * this.launchP);
                canvas.scale(f13, f13, f6, (i / 2.0f) + f5);
            }
            canvas.drawBitmap(this.icon, f7, f5, this.iconPaint);
            canvas.restoreToCount(save2);
            f = f5;
            f2 = f7;
        }
        if (this.glass && LauncherApp.I.prefs.tilt()) {
            drawLight(canvas, f7, f5, i);
        }
        if (this.glass && ((this.depth || this.shine) && this.launchP == 0.0f)) {
            drawShimmer(canvas, f7, f5, i, layers, f2, f);
        }
        if (this.glass && this.press > 0.01f && this.touchX >= 0.0f) {
            drawTouch(canvas, f7, f5, i);
        }
        if (this.editing) {
            drawPick(canvas, f7, f5, i);
        } else {
            drawBadge(canvas, f7, f5, i);
        }
        canvas.restore();
        if (this.showLabel) {
            if (this.shownLabel == null || this.shownFor != width || this.shownSize != this.textPaint.getTextSize()) {
                this.shownLabel = TextUtils.ellipsize(this.label, this.textPaint, width - this.ellipsisPad, TextUtils.TruncateAt.END);
                this.shownFor = width;
                this.shownSize = this.textPaint.getTextSize();
            }
            canvas.drawText(this.shownLabel, 0, this.shownLabel.length(), f6, (((i + f5) + f4) + f3) - this.baseInset, this.textPaint);
        }
    }

    @Override // android.view.View
    public boolean onTouchEvent(MotionEvent motionEvent) {
        int actionMasked = motionEvent.getActionMasked();
        if (actionMasked == 0) {
            this.touchX = motionEvent.getX();
            this.touchY = motionEvent.getY();
            animatePress(1.0f);
        } else if (actionMasked == 1 || actionMasked == 3) {
            animatePress(0.0f);
        }
        return super.onTouchEvent(motionEvent);
    }

    public void refreshIcon() {
        if (this.entry == null && this.item != null && this.item.isFolder()) {
            this.folderSig = null;
            bindFolder(this.item, this.showLabel);
        } else if (this.entry != null) {
            this.icon = LauncherApp.I.icons.get(this.entry);
            askLayers();
            updateTiltWatch();
            invalidate();
        }
    }

    public void refreshStyle() {
        refreshMetrics();
        this.shownLabel = null;
        invalidate();
    }

    public void setDepth(boolean z) {
        this.depth = z;
    }

    public void setEditing(boolean z, boolean z2) {
        if (this.editing == z && this.picked == z2) {
            return;
        }
        this.editing = z;
        this.picked = z && z2;
        invalidate();
    }

    public void setLabelStyle(int i, boolean z) {
        this.textPaint.setColor(i);
        if (z) {
            this.textPaint.setShadowLayer(Util.dpf(getContext(), 2.5f), 0.0f, Util.dpf(getContext(), 1.0f), -1728053248);
        } else {
            this.textPaint.clearShadowLayer();
        }
        invalidate();
    }

    public void setLift(float f) {
        this.lift = f;
        invalidate();
    }

    public void setShine(boolean z) {
        this.shine = z;
        updateTiltWatch();
    }

    public void setShowLabel(boolean z) {
        if (this.showLabel == z) {
            return;
        }
        this.showLabel = z;
        invalidate();
    }
}
