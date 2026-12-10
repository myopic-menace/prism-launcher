package app.personal.launcher;

import android.R;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.util.LruCache;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/* loaded from: classes.dex */
public final class IconStore {
    private static final int KIND_FG = 3;
    private static final int KIND_KEYED = 1;
    private static final int KIND_LEGACY = 4;
    private static final int KIND_LETTER = 2;
    private static final int KIND_MONO = 0;
    public static final int LOOK_CHROME = 5;
    public static final int LOOK_CLEAR = 1;
    public static final int LOOK_ENGRAVED = 8;
    public static final int LOOK_FLOATING = 9;
    public static final int LOOK_FLOAT_GLASS = 11;
    public static final int LOOK_FROSTED = 2;
    public static final int LOOK_HOLO = 4;
    public static final int LOOK_HUD = 7;
    public static final int LOOK_NEON = 3;
    public static final int LOOK_ORBS = 6;
    public static final int LOOK_PRISM = 10;
    public static final int LOOK_SMOKED = 0;
    public static final int STYLE_AUTO = 0;
    public static final int STYLE_DETAIL = 3;
    public static final int STYLE_OUTLINE = 4;
    public static final int STYLE_SHADED = 2;
    public static final int STYLE_SOLID = 1;
    private volatile int clearGen;
    private final Context ctx;
    private volatile Bitmap folderTile;
    private volatile String folderTileSig;
    private Layers lastLayers;
    private Bitmap mask;
    private boolean maskLook;
    private boolean previewing;
    public volatile int sizePx;
    private volatile int warmGen;
    public static final String[] LOOK_NAMES = {"Smoked", "Clear", "Frosted", "Neon", "Holographic", "Chrome", "Orbs", "HUD", "Engraved", "Floating", "Prism", "Floating glass"};
    private static final float[] CAT_POS = {0.0f, 0.1f, 0.45f, 0.4f, 0.2f, 0.15f, 0.05f, 0.3f, 0.25f};
    private static final float[] CAT_HUE = {-10.0f, -6.0f, 10.0f, 14.0f, 0.0f, -4.0f, -12.0f, 8.0f, 2.0f};
    public static final String[] STYLE_NAMES = {"Auto", "Solid", "Shaded", "Detail", "Outline"};
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(20971520) { // from class: app.personal.launcher.IconStore.1
        /* JADX INFO: Access modifiers changed from: protected */
        @Override // android.util.LruCache
        public int sizeOf(String str, Bitmap bitmap) {
            return bitmap.getByteCount();
        }
    };
    private final LruCache<String, Layers> layerCache = new LruCache<String, Layers>(10485760) { // from class: app.personal.launcher.IconStore.2
        /* JADX INFO: Access modifiers changed from: protected */
        @Override // android.util.LruCache
        public int sizeOf(String str, Layers layers) {
            return layers.bytes();
        }
    };
    private final Set<String> wantLayers = Collections.newSetFromMap(new ConcurrentHashMap());
    private final Set<String> noLayers = Collections.newSetFromMap(new ConcurrentHashMap());
    private int styleOverride = -1;
    private final Set<String> loggedFailures = Collections.newSetFromMap(new ConcurrentHashMap());
    private final Object renderLock = new Object();
    private final Set<String> glassKeys = Collections.newSetFromMap(new ConcurrentHashMap());
    private final ExecutorService warm = Executors.newSingleThreadExecutor();
    private int lookOverride = -1;

    private interface GlyphArt {
        void draw(Canvas canvas);
    }

    public static final class Layers {
        public final Bitmap glyph;
        public final Bitmap tile;

        Layers(Bitmap bitmap, Bitmap bitmap2) {
            this.tile = bitmap;
            this.glyph = bitmap2;
        }

        int bytes() {
            return this.tile.getAllocationByteCount() + this.glyph.getAllocationByteCount();
        }
    }

    public interface LayersReady {
        void onLayers(AppEntry appEntry, Layers layers);
    }

    private static final class Src {
        boolean blank;
        Bitmap layer;
        Rect tile;
        int tileColor;

        private Src() {
        }
    }

    public IconStore(Context context) {
        this.ctx = context.getApplicationContext();
        this.sizePx = Util.dp(this.ctx, LauncherApp.I.prefs.iconSizeDp());
    }

    private static int accent() {
        HomeActivity homeActivity = HomeActivity.I;
        if (homeActivity != null) {
            return homeActivity.pal.homeAccent;
        }
        return -8395798;
    }

    private static int autoStyle(Bitmap bitmap, int i) {
        if (i == 0 || i == 2) {
            return 1;
        }
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int[] iArr = new int[width * height];
        bitmap.getPixels(iArr, 0, width, 0, 0, width, height);
        int i2 = -1;
        int i3 = -1;
        int i4 = 0;
        int i5 = 0;
        int i6 = height;
        int i7 = width;
        while (i5 < height) {
            int i8 = i4;
            for (int i9 = 0; i9 < width; i9++) {
                int i10 = iArr[(i5 * width) + i9] >>> 24;
                if (i10 > 24) {
                    if (i9 < i7) {
                        i7 = i9;
                    }
                    if (i9 > i2) {
                        i2 = i9;
                    }
                    if (i5 < i6) {
                        i6 = i5;
                    }
                    if (i5 > i3) {
                        i3 = i5;
                    }
                }
                if (i10 > 200) {
                    i8++;
                }
            }
            i5++;
            i4 = i8;
        }
        if (i4 < 50 || i2 < i7) {
            return 2;
        }
        float f = i4 / (((i3 - i6) + 1) * ((i2 - i7) + 1));
        int[] dominant = dominant(iArr);
        if (dominant == null) {
            return 2;
        }
        int i11 = 0;
        int i12 = 0;
        int i13 = 0;
        int i14 = 0;
        while (true) {
            int i15 = i14;
            if (i15 >= height - 1) {
                break;
            }
            int i16 = 0;
            while (true) {
                int i17 = i16;
                if (i17 < width - 1) {
                    int i18 = (i15 * width) + i17;
                    int i19 = iArr[i18];
                    if ((i19 >>> 24) > 200) {
                        if (colourDistance(i19, dominant[0], dominant[1], dominant[2]) > 0.18f) {
                            i11++;
                        }
                        int[] iArr2 = {iArr[i18 + 1], iArr[i18 + width]};
                        for (int i20 : iArr2) {
                            if ((i20 >>> 24) > 200) {
                                if (colourDistance(i19, i20) > 0.25f) {
                                    i12++;
                                }
                                if (Math.abs(Util.luminance(i19) - Util.luminance(i20)) > 0.14f) {
                                    i13++;
                                }
                            }
                        }
                    }
                    i16 = i17 + 1;
                }
            }
            i14 = i15 + 1;
        }
        float f2 = i11 / i4;
        float f3 = i12 / i4;
        float f4 = i13 / i4;
        if (f <= 0.72f || f2 <= 0.04f || f2 >= 0.55f || f3 <= 0.012f) {
            return f4 > 0.22f ? 1 : 2;
        }
        return 3;
    }

    private static int averageColor(Drawable drawable, boolean z) {
        Bitmap createBitmap = Bitmap.createBitmap(12, 12, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(createBitmap);
        if (z) {
            float f = 12 * 1.5f;
            float f2 = (12 - f) / 2.0f;
            drawable.setBounds(Math.round(f2), Math.round(f2), Math.round(f2 + f), Math.round(f + f2));
        } else {
            drawable.setBounds(0, 0, 12, 12);
        }
        drawable.draw(canvas);
        long j = 0;
        long j2 = 0;
        long j3 = 0;
        long j4 = 0;
        for (int i = 0; i < 12; i++) {
            for (int i2 = 0; i2 < 12; i2++) {
                if (Color.alpha(createBitmap.getPixel(i2, i)) >= 80) {
                    j += Color.red(r14);
                    j2 += Color.green(r14);
                    j3 += Color.blue(r14);
                    j4++;
                }
            }
        }
        createBitmap.recycle();
        if (j4 == 0) {
            return -7695450;
        }
        return Color.rgb((int) (j / j4), (int) (j2 / j4), (int) (j3 / j4));
    }

    private static int averageOf(int[] iArr, int i, Rect rect) {
        long j = 0;
        long j2 = 0;
        long j3 = 0;
        long j4 = 0;
        int max = Math.max(1, rect.width() / 16);
        int max2 = Math.max(1, rect.height() / 16);
        for (int i2 = rect.top; i2 < rect.bottom; i2 += max2) {
            for (int i3 = rect.left; i3 < rect.right; i3 += max) {
                if (Color.alpha(iArr[(i2 * i) + i3]) >= 200) {
                    j += Color.red(r14);
                    j2 += Color.green(r14);
                    j3 += Color.blue(r14);
                    j4++;
                }
            }
        }
        if (j4 == 0) {
            return -7695450;
        }
        return Color.rgb((int) (j / j4), (int) (j2 / j4), (int) (j3 / j4));
    }

    private static Bitmap balancedGlyph(GlyphArt glyphArt, int i, int i2) {
        Bitmap paintArt = paintArt(glyphArt, i2, null);
        if (i == 2) {
            return paintArt;
        }
        int[] iArr = new int[i2 * i2];
        paintArt.getPixels(iArr, 0, i2, 0, 0, i2, i2);
        int i3 = -1;
        int i4 = -1;
        double d = 0.0d;
        double d2 = 0.0d;
        double d3 = 0.0d;
        int i5 = i2;
        int i6 = i2;
        for (int i7 = 0; i7 < i2; i7++) {
            for (int i8 = 0; i8 < i2; i8++) {
                int i9 = iArr[(i7 * i2) + i8] >>> 24;
                if (i9 != 0) {
                    double d4 = i9 / 255.0d;
                    d += d4;
                    d2 += i8 * d4;
                    d3 += d4 * i7;
                    if (i9 > 24) {
                        if (i8 < i6) {
                            i6 = i8;
                        }
                        if (i8 > i3) {
                            i3 = i8;
                        }
                        if (i7 < i5) {
                            i5 = i7;
                        }
                        if (i7 > i4) {
                            i4 = i7;
                        }
                    }
                }
            }
        }
        if (i3 < i6 || d < 4.0d || i6 <= 1 || i5 <= 1 || i3 >= i2 - 2 || i4 >= i2 - 2) {
            return paintArt;
        }
        float max = Math.max((i3 - i6) + 1, (i4 - i5) + 1);
        float min = Math.min(Util.clamp((float) ((0.5d * i2) / (Math.pow(Math.max(1.0d, Math.sqrt(d)), 0.2d) * Math.pow(max, 0.8d))), 0.72f, 1.45f), (0.7f * i2) / max);
        float f = (((float) (d2 / d)) * 0.2f) + ((0.8f * ((i6 + i3) + 1)) / 2.0f);
        float f2 = (((float) (d3 / d)) * 0.2f) + ((0.8f * ((i5 + i4) + 1)) / 2.0f);
        if (Math.abs(min - 1.0f) < 0.015f && Math.abs(f - (i2 / 2.0f)) < 0.6f && Math.abs(f2 - (i2 / 2.0f)) < 0.6f) {
            return paintArt;
        }
        Matrix matrix = new Matrix();
        matrix.setTranslate(-f, -f2);
        matrix.postScale(min, min);
        matrix.postTranslate(i2 / 2.0f, i2 / 2.0f);
        paintArt.recycle();
        return paintArt(glyphArt, i2, matrix);
    }

    public static boolean bareLook(int i) {
        return i == 3 || i == 9 || i == 11;
    }

    static int[] categoryColours(int i, int i2, int i3, boolean z) {
        if (i < 0 || i >= CAT_POS.length) {
            return new int[]{i2, i3};
        }
        if (z && i2 != i3) {
            float f = CAT_POS[i];
            int mix = Util.mix(i2, i3, f);
            i3 = Util.mix(i2, i3, Math.min(1.0f, f + 0.55f));
            i2 = mix;
        }
        return new int[]{hueShift(i2, CAT_HUE[i]), hueShift(i3, CAT_HUE[i])};
    }

    private static float colourDistance(int i, int i2) {
        return colourDistance(i, (i2 >> 16) & 255, (i2 >> 8) & 255, i2 & 255);
    }

    private static float colourDistance(int i, int i2, int i3, int i4) {
        float f = ((i >> 16) & 255) - i2;
        float f2 = ((i >> 8) & 255) - i3;
        float f3 = (i & 255) - i4;
        return ((float) Math.sqrt(((f * f) + (f2 * f2)) + (f3 * f3))) / 441.7f;
    }

    private static void detailAlpha(int[] iArr, int i, int i2) {
        int[] dominant = dominant(iArr);
        if (dominant == null) {
            return;
        }
        int max = Math.max(1, Math.round(i * 0.012f));
        int[] iArr2 = new int[iArr.length];
        for (int i3 = 0; i3 < i2; i3++) {
            for (int i4 = 0; i4 < i; i4++) {
                int i5 = (i3 * i) + i4;
                int i6 = iArr[i5];
                int i7 = i6 >>> 24;
                if (i7 != 0) {
                    float clamp = Util.clamp((colourDistance(i6, dominant[0], dominant[1], dominant[2]) - 0.14f) / 0.2f, 0.0f, 1.0f);
                    iArr2[i5] = (Math.round(Math.max(0.16f, Math.max((clamp * clamp) * (3.0f - (clamp * 2.0f)), i4 - max < 0 || i4 + max >= i || i3 - max < 0 || i3 + max >= i2 || (iArr[i5 - max] >>> 24) < 96 || (iArr[i5 + max] >>> 24) < 96 || (iArr[i5 - (max * i)] >>> 24) < 96 || (iArr[(max * i) + i5] >>> 24) < 96 ? 0.85f : 0.0f)) * i7) << 24) | (i6 & 16777215);
                }
            }
        }
        System.arraycopy(iArr2, 0, iArr, 0, iArr.length);
    }

    private static int[] dominant(int[] iArr) {
        int[] iArr2 = new int[4096];
        int i = 0;
        for (int i2 : iArr) {
            if ((i2 >>> 24) > 200) {
                int i3 = ((i2 >> 4) & 15) | (((i2 >> 20) & 15) << 8) | (((i2 >> 12) & 15) << 4);
                iArr2[i3] = iArr2[i3] + 1;
                i++;
            }
        }
        if (i == 0) {
            return null;
        }
        int i4 = 0;
        for (int i5 = 1; i5 < iArr2.length; i5++) {
            if (iArr2[i5] > iArr2[i4]) {
                i4 = i5;
            }
        }
        return new int[]{(((i4 >> 8) & 15) * 16) + 8, (((i4 >> 4) & 15) * 16) + 8, ((i4 & 15) * 16) + 8};
    }

    private void drawGlass(Canvas canvas, Drawable drawable, Src src, AppEntry appEntry, int i, boolean z) {
        int averageColor;
        if (LauncherApp.I.prefs.glassTint()) {
            drawSmoked(canvas, drawable, src, appEntry, i);
            return;
        }
        float f = i * 0.045f;
        Path squircle = Gfx.squircle(f, f, i - f, i - f);
        boolean z2 = drawable instanceof AdaptiveIconDrawable;
        boolean uniformIcons = LauncherApp.I.prefs.uniformIcons();
        Bitmap keyTile = (!uniformIcons || src.tile == null) ? null : keyTile(src.layer, src.tile);
        boolean z3 = uniformIcons && src.tile != null && keyTile == null && Util.luminance(src.tileColor) < 0.25f;
        boolean z4 = (src.tile == null || keyTile != null || z3) ? false : true;
        if (uniformIcons && !z4) {
            averageColor = -1;
        } else if (src.tile != null) {
            averageColor = src.tileColor;
        } else if (z2) {
            Drawable background = ((AdaptiveIconDrawable) drawable).getBackground();
            averageColor = background != null ? averageColor(background, true) : -7695450;
        } else {
            averageColor = averageColor(drawable, false);
        }
        int mix = Util.mix(averageColor, z ? -14998992 : -1, Util.luminance(averageColor) > 0.8f ? 0.45f : 0.22f);
        Paint paint = new Paint(1);
        paint.setColor(939524096);
        paint.setMaskFilter(new BlurMaskFilter(i * 0.05f, BlurMaskFilter.Blur.NORMAL));
        canvas.save();
        canvas.translate(0.0f, i * 0.028f);
        canvas.drawPath(squircle, paint);
        canvas.restore();
        canvas.save();
        canvas.clipPath(squircle);
        Paint paint2 = new Paint(1);
        paint2.setColor(Util.withAlpha(mix, z ? 176 : 166));
        canvas.drawRect(0.0f, 0.0f, i, i, paint2);
        if (keyTile != null) {
            drawSheen(canvas, i, 255);
            drawGlyphBitmap(canvas, keyTile, i, 0.84f, true);
        } else if (z4) {
            Paint paint3 = new Paint(3);
            canvas.save();
            canvas.translate(f, f);
            canvas.scale((i - (2.0f * f)) / i, (i - (2.0f * f)) / i);
            drawTile(canvas, src, i, paint3);
            canvas.restore();
            drawSheen(canvas, i, 190);
        } else {
            drawSheen(canvas, i, 255);
            if (src.blank || z3) {
                drawLetter(canvas, appEntry.label, i, -218103809);
            } else if (z2) {
                AdaptiveIconDrawable adaptiveIconDrawable = (AdaptiveIconDrawable) drawable;
                drawGlyphShadow(canvas, adaptiveIconDrawable.getForeground(), i, 0.8f);
                drawLayer(canvas, adaptiveIconDrawable.getForeground(), i, 0.8f);
            } else {
                float f2 = i * 0.7f;
                float f3 = (i - f2) / 2.0f;
                drawable.setBounds(Math.round(f3), Math.round(f3), Math.round(f3 + f2), Math.round(f2 + f3));
                drawable.draw(canvas);
            }
        }
        canvas.restore();
        Paint paint4 = new Paint(1);
        paint4.setStyle(Paint.Style.STROKE);
        paint4.setStrokeWidth(i * 0.022f);
        paint4.setShader(new LinearGradient(0.0f, 0.0f, i, i, new int[]{-855638017, 452984831, 452984831, 1895825407}, new float[]{0.0f, 0.42f, 0.62f, 1.0f}, Shader.TileMode.CLAMP));
        canvas.drawPath(squircle, paint4);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void drawGlyphBitmap(Canvas canvas, Bitmap bitmap, int i, float f, boolean z) {
        float f2 = i * f;
        float f3 = (i - f2) / 2.0f;
        RectF rectF = new RectF(f3, f3, f3 + f2, f2 + f3);
        Paint paint = new Paint(3);
        if (z) {
            Paint paint2 = new Paint(paint);
            paint2.setColorFilter(new ColorMatrixColorFilter(new float[]{0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3f, 0.0f}));
            canvas.save();
            canvas.translate(0.0f, i * 0.018f);
            canvas.drawBitmap(bitmap, (Rect) null, rectF, paint2);
            canvas.restore();
        }
        canvas.drawBitmap(bitmap, (Rect) null, rectF, paint);
    }

    private static void drawGlyphShadow(Canvas canvas, Drawable drawable, int i, float f) {
        if (drawable == null) {
            return;
        }
        Bitmap createBitmap = Bitmap.createBitmap(i, i, Bitmap.Config.ARGB_8888);
        drawLayer(new Canvas(createBitmap), drawable, i, f);
        Paint paint = new Paint(1);
        paint.setColorFilter(new ColorMatrixColorFilter(new float[]{0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3f, 0.0f}));
        canvas.save();
        canvas.translate(0.0f, i * 0.018f);
        canvas.drawBitmap(createBitmap, 0.0f, 0.0f, paint);
        canvas.restore();
        createBitmap.recycle();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void drawLayer(Canvas canvas, Drawable drawable, int i, float f) {
        if (drawable == null) {
            return;
        }
        float f2 = i * 1.5f * f;
        float f3 = (i - f2) / 2.0f;
        drawable.setBounds(Math.round(f3), Math.round(f3), Math.round(f3 + f2), Math.round(f2 + f3));
        drawable.draw(canvas);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void drawLetter(Canvas canvas, String str, int i, int i2) {
        Paint paint = new Paint(1);
        paint.setColor(i2);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(i * 0.46f);
        paint.setTypeface(Ui.semibold());
        canvas.drawText((str == null || str.trim().isEmpty()) ? "?" : str.trim().substring(0, Character.charCount(str.trim().codePointAt(0))).toUpperCase(), i / 2.0f, (i / 2.0f) - ((paint.ascent() + paint.descent()) / 2.0f), paint);
    }

    private static void drawOriginal(Canvas canvas, Drawable drawable, int i) {
        drawable.setBounds(0, 0, i, i);
        drawable.draw(canvas);
    }

    private static void drawSheen(Canvas canvas, int i, int i2) {
        Paint paint = new Paint(1);
        paint.setAlpha(i2);
        paint.setShader(new LinearGradient(0.0f, 0.0f, 0.0f, i, new int[]{1728053247, 352321535, 16777215, 637534208}, new float[]{0.0f, 0.38f, 0.62f, 1.0f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0.0f, 0.0f, i, i, paint);
        Paint paint2 = new Paint(1);
        paint2.setAlpha(i2);
        paint2.setShader(new RadialGradient(0.28f * i, 0.12f * i, 0.7f * i, new int[]{1442840575, 16777215}, (float[]) null, Shader.TileMode.CLAMP));
        canvas.drawRect(0.0f, 0.0f, i, i, paint2);
    }

    private void drawSmoked(Canvas canvas, final Drawable drawable, Src src, AppEntry appEntry, final int i) {
        int i2;
        int i3;
        GlyphArt glyphArt;
        float f = i * 0.045f;
        boolean z = drawable instanceof AdaptiveIconDrawable;
        boolean uniformIcons = LauncherApp.I.prefs.uniformIcons();
        final Bitmap keyTile = (!uniformIcons || src.tile == null) ? null : keyTile(src.layer, src.tile);
        boolean z2 = uniformIcons && src.tile != null && keyTile == null && Util.luminance(src.tileColor) < 0.25f;
        boolean z3 = (src.tile == null || keyTile != null || z2) ? false : true;
        boolean glassGradient = LauncherApp.I.prefs.glassGradient();
        int start = Tint.start();
        int end = glassGradient ? Tint.end() : start;
        if (LauncherApp.I.prefs.categoryHues()) {
            int[] categoryColours = categoryColours(appEntry.category, start, end, glassGradient);
            start = categoryColours[0];
            i2 = categoryColours[1];
        } else {
            i2 = end;
        }
        int mix = glassGradient ? start : Util.mix(start, -1, 0.35f);
        int direction = glassGradient ? Tint.direction() : 1;
        int look = look();
        if (z3) {
            Bitmap createBitmap = Bitmap.createBitmap(i, i, Bitmap.Config.ARGB_8888);
            Canvas canvas2 = new Canvas(createBitmap);
            canvas2.translate(f, f);
            canvas2.scale((i - (2.0f * f)) / i, (i - (f * 2.0f)) / i);
            drawTile(canvas2, src, i, new Paint(3));
            tintGlyph(createBitmap, mix, i2, true, direction, 2, 0);
            if (bareLook(look)) {
                look = 1;
            }
            Bitmap smokedTile = smokedTile(i, createBitmap, null, mix, i2, glassGradient, i2, look);
            createBitmap.recycle();
            canvas.drawBitmap(smokedTile, 0.0f, 0.0f, (Paint) null);
            smokedTile.recycle();
            return;
        }
        Drawable monochrome = z ? ((AdaptiveIconDrawable) drawable).getMonochrome() : null;
        if (monochrome != null) {
            i3 = 0;
            final Drawable mutate = monochrome.mutate();
            glyphArt = new GlyphArt() { // from class: app.personal.launcher.IconStore.5
                @Override // app.personal.launcher.IconStore.GlyphArt
                public void draw(Canvas canvas3) {
                    IconStore.drawLayer(canvas3, mutate, i, 0.86f);
                }
            };
        } else if (keyTile != null) {
            i3 = 1;
            glyphArt = new GlyphArt() { // from class: app.personal.launcher.IconStore.6
                @Override // app.personal.launcher.IconStore.GlyphArt
                public void draw(Canvas canvas3) {
                    IconStore.drawGlyphBitmap(canvas3, keyTile, i, 0.84f, false);
                }
            };
        } else if (src.blank || z2) {
            i3 = 2;
            final String str = appEntry.label;
            glyphArt = new GlyphArt() { // from class: app.personal.launcher.IconStore.7
                @Override // app.personal.launcher.IconStore.GlyphArt
                public void draw(Canvas canvas3) {
                    IconStore.drawLetter(canvas3, str, i, -1);
                }
            };
        } else if (z) {
            i3 = 3;
            final Drawable foreground = ((AdaptiveIconDrawable) drawable).getForeground();
            glyphArt = new GlyphArt() { // from class: app.personal.launcher.IconStore.8
                @Override // app.personal.launcher.IconStore.GlyphArt
                public void draw(Canvas canvas3) {
                    IconStore.drawLayer(canvas3, foreground, i, 0.8f);
                }
            };
        } else {
            i3 = 4;
            glyphArt = new GlyphArt() { // from class: app.personal.launcher.IconStore.9
                @Override // app.personal.launcher.IconStore.GlyphArt
                public void draw(Canvas canvas3) {
                    float f2 = i * 0.7f;
                    float f3 = (i - f2) / 2.0f;
                    drawable.setBounds(Math.round(f3), Math.round(f3), Math.round(f3 + f2), Math.round(f2 + f3));
                    drawable.draw(canvas3);
                }
            };
        }
        Bitmap balancedGlyph = balancedGlyph(glyphArt, i3, i);
        int glyphStyle = this.styleOverride >= 0 ? this.styleOverride : Customize.glyphStyle(appEntry);
        if (glyphStyle == 0) {
            glyphStyle = autoStyle(balancedGlyph, i3);
        }
        if (look == 3 || look == 7) {
            glyphStyle = 4;
        }
        tintGlyph(balancedGlyph, mix, i2, false, direction, glyphStyle, look);
        if (look == 3) {
            neonCore(balancedGlyph);
        }
        if (look == 8) {
            engrave(balancedGlyph);
        }
        if (look == 11) {
            glassify(balancedGlyph);
        }
        Bitmap smokedTile2 = smokedTile(i, null, balancedGlyph, mix, i2, glassGradient, i2, look);
        canvas.drawBitmap(smokedTile2, 0.0f, 0.0f, (Paint) null);
        canvas.drawBitmap(balancedGlyph, 0.0f, 0.0f, new Paint(2));
        if (appEntry.isWork) {
            return;
        }
        this.lastLayers = new Layers(smokedTile2, balancedGlyph);
    }

    private void drawThemed(Canvas canvas, Drawable drawable, Src src, AppEntry appEntry, int i, boolean z) {
        boolean z2;
        Bitmap bitmap;
        Drawable monochrome;
        int color = this.ctx.getColor(z ? R.color.system_accent1_800 : R.color.system_accent1_100);
        int color2 = this.ctx.getColor(z ? R.color.system_accent1_100 : R.color.system_accent1_700);
        Path squircle = Gfx.squircle(0.0f, 0.0f, i, i);
        canvas.save();
        canvas.clipPath(squircle);
        Paint paint = new Paint(1);
        paint.setColor(color);
        canvas.drawRect(0.0f, 0.0f, i, i, paint);
        if (!(drawable instanceof AdaptiveIconDrawable) || (monochrome = ((AdaptiveIconDrawable) drawable).getMonochrome()) == null) {
            z2 = false;
        } else {
            Drawable mutate = monochrome.mutate();
            mutate.setTint(color2);
            drawLayer(canvas, mutate, i, 0.86f);
            z2 = true;
        }
        if (!z2 && src.blank) {
            drawLetter(canvas, appEntry.label, i, color2);
            z2 = true;
        }
        if (!z2) {
            Bitmap createBitmap = Bitmap.createBitmap(i, i, Bitmap.Config.ARGB_8888);
            Canvas canvas2 = new Canvas(createBitmap);
            Paint paint2 = new Paint(3);
            Bitmap keyTile = (!LauncherApp.I.prefs.uniformIcons() || src.tile == null) ? null : keyTile(src.layer, src.tile);
            if (keyTile != null) {
                drawGlyphBitmap(canvas2, keyTile, i, 0.84f, false);
                bitmap = Bitmap.createBitmap(i, i, Bitmap.Config.ARGB_8888);
                Canvas canvas3 = new Canvas(bitmap);
                canvas3.drawColor(-16777216);
                canvas3.drawBitmap(createBitmap, 0.0f, 0.0f, (Paint) null);
                createBitmap.recycle();
            } else if (src.tile != null) {
                drawTile(canvas2, src, i, paint2);
                bitmap = createBitmap;
            } else if (drawable instanceof AdaptiveIconDrawable) {
                AdaptiveIconDrawable adaptiveIconDrawable = (AdaptiveIconDrawable) drawable;
                drawLayer(canvas2, adaptiveIconDrawable.getBackground(), i, 0.92f);
                drawLayer(canvas2, adaptiveIconDrawable.getForeground(), i, 0.92f);
                bitmap = createBitmap;
            } else {
                drawable.setBounds(Math.round(i * 0.12f), Math.round(i * 0.12f), Math.round(i * 0.88f), Math.round(i * 0.88f));
                drawable.draw(canvas2);
                bitmap = createBitmap;
            }
            ColorMatrix colorMatrix = new ColorMatrix();
            colorMatrix.setSaturation(0.0f);
            colorMatrix.postConcat(new ColorMatrix(new float[]{(Color.red(color2) - Color.red(color)) / 255.0f, 0.0f, 0.0f, 0.0f, Color.red(color), 0.0f, (Color.green(color2) - Color.green(color)) / 255.0f, 0.0f, 0.0f, Color.green(color), 0.0f, 0.0f, (Color.blue(color2) - Color.blue(color)) / 255.0f, 0.0f, Color.blue(color), 0.0f, 0.0f, 0.0f, 1.0f, 0.0f}));
            Paint paint3 = new Paint(3);
            paint3.setColorFilter(new ColorMatrixColorFilter(colorMatrix));
            canvas.drawBitmap(bitmap, 0.0f, 0.0f, paint3);
            bitmap.recycle();
        }
        canvas.restore();
    }

    private static void drawTile(Canvas canvas, Src src, int i, Paint paint) {
        canvas.drawBitmap(src.layer, src.tile, new Rect(0, 0, i, i), paint);
    }

    private void drawWorkBadge(Canvas canvas, int i) {
        float f = i * 0.17f;
        float f2 = (i - f) - (i * 0.02f);
        float f3 = (i - f) - (i * 0.02f);
        Paint paint = new Paint(1);
        paint.setColor(-15043608);
        canvas.drawCircle(f2, f3, f, paint);
        Paint paint2 = new Paint(1);
        paint2.setColor(-1);
        float f4 = f * 1.0f;
        float f5 = f * 0.7f;
        canvas.drawRoundRect(f2 - (f4 / 2.0f), (0.1f * f) + (f3 - (f5 / 2.0f)), f2 + (f4 / 2.0f), (0.1f * f) + (f5 / 2.0f) + f3, f * 0.12f, f * 0.12f, paint2);
        paint2.setStyle(Paint.Style.STROKE);
        paint2.setStrokeWidth(0.14f * f);
        canvas.drawRoundRect(f2 - (0.2f * f4), (f3 - (f5 / 2.0f)) - (0.12f * f), f2 + (0.2f * f4), (0.2f * f) + (f3 - (f5 / 2.0f)), f * 0.08f, f * 0.08f, paint2);
    }

    private static void engrave(Bitmap bitmap) {
        int round;
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int[] iArr = new int[width * height];
        bitmap.getPixels(iArr, 0, width, 0, 0, width, height);
        int max = Math.max(1, Math.round(height * 0.012f));
        int[] iArr2 = new int[iArr.length];
        for (int i = 0; i < height; i++) {
            for (int i2 = 0; i2 < width; i2++) {
                int i3 = (i * width) + i2;
                int i4 = iArr[i3] >>> 24;
                int max2 = Math.max(0, (i - max >= 0 ? iArr[i3 - (max * width)] >>> 24 : 0) - i4);
                if (i4 > 0) {
                    int i5 = (i4 <= 0 || (i - max >= 0 ? iArr[i3 - (max * width)] >>> 24 : 0) >= i4) ? 14 : 5;
                    iArr2[i3] = (i5 + 6) | (Math.round(i4 * 0.88f) << 24) | (i5 << 16) | ((i5 + 2) << 8);
                }
                if (max2 > 0 && (round = Math.round(max2 * 0.55f)) > (iArr2[i3] >>> 24)) {
                    iArr2[i3] = (round << 24) | 16777215;
                }
            }
        }
        bitmap.setPixels(iArr2, 0, width, 0, 0, width, height);
    }

    private static Rect findTile(int[] iArr, int i, Rect rect) {
        int i2 = rect.right;
        int i3 = rect.bottom;
        int i4 = rect.left - 1;
        int i5 = rect.top - 1;
        for (int i6 = rect.top; i6 < rect.bottom; i6++) {
            for (int i7 = rect.left; i7 < rect.right; i7++) {
                if (Color.alpha(iArr[(i6 * i) + i7]) > 128) {
                    if (i7 < i2) {
                        i2 = i7;
                    }
                    if (i7 > i4) {
                        i4 = i7;
                    }
                    if (i6 < i3) {
                        i3 = i6;
                    }
                    if (i6 > i5) {
                        i5 = i6;
                    }
                }
            }
        }
        if (i4 < i2 || i5 < i3) {
            return null;
        }
        int i8 = (i4 - i2) + 1;
        int i9 = (i5 - i3) + 1;
        if (i8 < rect.width() * 0.45f || i9 < rect.height() * 0.45f) {
            return null;
        }
        float f = i8 / i9;
        if (f < 0.8f || f > 1.25f) {
            return null;
        }
        int max = Math.max(2, Math.round(Math.min(i8, i9) * 0.03f));
        int i10 = i2 + (i8 / 4);
        int i11 = i2 + ((i8 * 3) / 4);
        int i12 = i3 + (i9 / 4);
        int i13 = i3 + ((i9 * 3) / 4);
        int i14 = 0;
        int i15 = 0;
        int i16 = 0;
        int i17 = 0;
        for (int i18 = i10; i18 < i11; i18++) {
            i14 += opaque(iArr[((i3 + max) * i) + i18]);
            i15 += opaque(iArr[((i5 - max) * i) + i18]);
        }
        for (int i19 = i12; i19 < i13; i19++) {
            i16 += opaque(iArr[(i19 * i) + i2 + max]);
            i17 += opaque(iArr[((i19 * i) + i4) - max]);
        }
        float max2 = Math.max(1, i11 - i10);
        float max3 = Math.max(1, i13 - i12);
        if (i14 / max2 < 0.9f || i15 / max2 < 0.9f || i16 / max3 < 0.9f || i17 / max3 < 0.9f) {
            return null;
        }
        return new Rect(i2, i3, i4 + 1, i5 + 1);
    }

    private static void glassify(Bitmap bitmap) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int[] iArr = new int[width * height];
        bitmap.getPixels(iArr, 0, width, 0, 0, width, height);
        int max = Math.max(1, Math.round(height * 0.016f));
        int i = -1;
        int i2 = -1;
        int i3 = 0;
        int i4 = height;
        int i5 = width;
        while (i3 < height) {
            int i6 = i4;
            for (int i7 = 0; i7 < width; i7++) {
                if ((iArr[(i3 * width) + i7] >>> 24) > 24) {
                    if (i7 < i5) {
                        i5 = i7;
                    }
                    if (i7 > i) {
                        i = i7;
                    }
                    if (i3 < i6) {
                        i6 = i3;
                    }
                    if (i3 > i2) {
                        i2 = i3;
                    }
                }
            }
            i3++;
            i4 = i6;
        }
        if (i < i5) {
            return;
        }
        float max2 = Math.max(1, i - i5);
        float max3 = Math.max(1, i2 - i4);
        int[] iArr2 = new int[iArr.length];
        for (int i8 = 0; i8 < height; i8++) {
            float clamp = Util.clamp((i8 - i4) / max3, 0.0f, 1.0f);
            for (int i9 = 0; i9 < width; i9++) {
                int i10 = (i8 * width) + i9;
                int i11 = iArr[i10];
                int i12 = i11 >>> 24;
                if (i12 != 0) {
                    float clamp2 = Util.clamp((i9 - i5) / max2, 0.0f, 1.0f);
                    int i13 = (i9 - max < 0 || i8 - max < 0) ? 0 : iArr[(i10 - (max * width)) - max] >>> 24;
                    int i14 = (i9 + max >= width || i8 + max >= height) ? 0 : iArr[((max * width) + i10) + max] >>> 24;
                    float max4 = Math.max(0, i12 - i13) / 255.0f;
                    float max5 = Math.max(0, i12 - i14) / 255.0f;
                    int mix = Util.mix(i11 | (-16777216), -1, Math.max(0.0f, 0.45f - clamp) * 0.55f);
                    float f = (clamp2 + clamp) / 2.0f;
                    float smooth = (1.0f - smooth(0.58f, 0.68f, f)) * smooth(0.46f, 0.54f, f);
                    int mix2 = Util.mix(Util.mix(mix, -1, 0.3f * smooth), -1, 0.85f * max4);
                    iArr2[i10] = (Math.round(Util.clamp((((Math.max(max4, max5) * 0.5f) + 0.5f) + (0.14f * smooth)) + (Math.max(0.0f, 0.3f - clamp) * 0.2f), 0.0f, 1.0f) * i12) << 24) | (16777215 & Util.mix(mix2, Util.mix(mix2, -16379872, 0.55f), 0.45f * max5));
                }
            }
        }
        bitmap.setPixels(iArr2, 0, width, 0, 0, width, height);
    }

    public static int gradientEnd(int i) {
        float[] fArr = new float[3];
        Color.colorToHSV(i, fArr);
        if (fArr[1] < 0.12f) {
            return Util.mix(i, -4603178, 0.5f);
        }
        fArr[0] = (fArr[0] + 42.0f) % 360.0f;
        fArr[1] = Math.max(0.38f, Math.min(0.52f, fArr[1]));
        fArr[2] = 1.0f;
        return Color.HSVToColor(fArr);
    }

    private static int hueShift(int i, float f) {
        float[] fArr = new float[3];
        Color.colorToHSV(i, fArr);
        fArr[0] = ((fArr[0] + f) + 360.0f) % 360.0f;
        return Color.HSVToColor(Color.alpha(i), fArr);
    }

    private String keyFor(AppEntry appEntry, int i, boolean z, int i2) {
        String str;
        Prefs prefs = LauncherApp.I.prefs;
        StringBuilder append = new StringBuilder().append(appEntry.componentKey()).append("#").append(i).append("#").append(z ? 1 : 0).append("#").append(prefs.uniformIcons() ? 1 : 0).append("#").append(i2);
        if (i == 2 && prefs.glassTint()) {
            str = "#t" + Tint.signature() + (prefs.glassGradient() ? "g" : "") + "s" + Customize.glyphStyle(appEntry) + "l" + prefs.glassLook() + (prefs.categoryHues() ? "c" + appEntry.category : "");
        } else {
            str = "";
        }
        return append.append(str).toString();
    }

    private static Bitmap keyTile(Bitmap bitmap, Rect rect) {
        float f;
        int i;
        int width = rect.width();
        int height = rect.height();
        if (width < 8 || height < 8) {
            return null;
        }
        int[] iArr = new int[width * height];
        bitmap.getPixels(iArr, 0, width, rect.left, rect.top, width, height);
        int[][] iArr2 = {new int[]{(int) (width * 0.13f), (int) (height * 0.13f)}, new int[]{((int) (width * (1.0f - 0.13f))) - 1, (int) (height * 0.13f)}, new int[]{(int) (width * 0.13f), ((int) (height * (1.0f - 0.13f))) - 1}, new int[]{((int) (width * (1.0f - 0.13f))) - 1, ((int) ((1.0f - 0.13f) * height)) - 1}};
        int i2 = iArr[(Math.max(2, height / 30) * width) + (width / 2)];
        int[] iArr3 = new int[4];
        int i3 = 0;
        while (true) {
            int i4 = i3;
            if (i4 >= 4) {
                break;
            }
            int i5 = iArr[(iArr2[i4][1] * width) + iArr2[i4][0]];
            if (Color.alpha(i5) <= 200) {
                i5 = i2;
            }
            iArr3[i4] = i5;
            i3 = i4 + 1;
        }
        float[] fArr = new float[width * height];
        float[] fArr2 = new float[width * height];
        float[] fArr3 = new float[width * height];
        float[] fArr4 = new float[width * height];
        int[] iArr4 = new int[256];
        int i6 = 0;
        int i7 = 0;
        while (i7 < height) {
            float f2 = i7 / (height - 1);
            int i8 = 0;
            int i9 = i6;
            while (i8 < width) {
                float f3 = i8 / (width - 1);
                int i10 = (i7 * width) + i8;
                float f4 = 0.0f;
                float f5 = 0.0f;
                float f6 = 0.0f;
                int i11 = 0;
                while (true) {
                    int i12 = i11;
                    f = f6;
                    if (i12 >= 4) {
                        break;
                    }
                    float f7 = (i12 < 2 ? 1.0f - f2 : f2) * ((i12 & 1) == 0 ? 1.0f - f3 : f3);
                    f4 += Color.red(iArr3[i12]) * f7;
                    f5 += Color.green(iArr3[i12]) * f7;
                    f6 = f + (f7 * Color.blue(iArr3[i12]));
                    i11 = i12 + 1;
                }
                fArr2[i10] = f4;
                fArr3[i10] = f5;
                fArr4[i10] = f;
                int i13 = iArr[i10];
                float red = Color.red(i13) - f4;
                float green = Color.green(i13) - f5;
                float blue = Color.blue(i13) - f;
                fArr[i10] = (float) Math.sqrt((red * red) + (green * green) + (blue * blue));
                if (Color.alpha(i13) >= 128) {
                    int min = Math.min(255, (int) fArr[i10]);
                    iArr4[min] = iArr4[min] + 1;
                    i = i9 + 1;
                } else {
                    i = i9;
                }
                i8++;
                i9 = i;
            }
            i7++;
            i6 = i9;
        }
        if (i6 == 0) {
            return null;
        }
        int i14 = 0;
        int i15 = 0;
        int i16 = 0;
        while (true) {
            if (i16 >= 256) {
                break;
            }
            i14 += iArr4[i16];
            if (i14 >= i6 * 0.95f) {
                i15 = i16;
                break;
            }
            i16++;
        }
        boolean z = i15 < 70;
        if (i15 < 6) {
            return null;
        }
        float f8 = z ? 3.0f : 10.0f;
        float max = z ? Math.max(12.0f, i15 * 0.85f) : 48.0f;
        int[] iArr5 = new int[width * height];
        int i17 = 0;
        for (int i18 = 0; i18 < width * height; i18++) {
            int alpha = Color.alpha(iArr[i18]);
            if (alpha >= 8) {
                float clamp = Util.clamp((fArr[i18] - f8) / (max - f8), 0.0f, 1.0f);
                float f9 = (3.0f - (clamp * 2.0f)) * clamp * clamp;
                if (f9 >= 0.02f) {
                    float f10 = (alpha * f9) / 255.0f;
                    if (z) {
                        iArr5[i18] = Color.argb(Math.round(255.0f * f10), 22, 22, 26);
                    } else {
                        iArr5[i18] = Color.argb(Math.round(255.0f * f10), Util.clampi(Math.round(((Color.red(r11) - fArr2[i18]) / f9) + fArr2[i18]), 0, 255), Util.clampi(Math.round(((Color.green(r11) - fArr3[i18]) / f9) + fArr3[i18]), 0, 255), Util.clampi(Math.round(((Color.blue(r11) - fArr4[i18]) / f9) + fArr4[i18]), 0, 255));
                    }
                    if (f10 > 0.3f) {
                        i17++;
                    }
                }
            }
        }
        float f11 = i17 / (width * height);
        if (f11 < (z ? 0.012f : 0.03f) || f11 > 0.85f) {
            return null;
        }
        return Bitmap.createBitmap(iArr5, width, height, Bitmap.Config.ARGB_8888);
    }

    public static boolean layered() {
        Prefs prefs = LauncherApp.I.prefs;
        return prefs.iconMode() == 2 && prefs.glassTint();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public Layers layersFor(AppEntry appEntry, boolean z, int i, String str) {
        synchronized (this.renderLock) {
            Layers layers = this.layerCache.get(str);
            if (layers != null || this.noLayers.contains(str)) {
                return layers;
            }
            if (i != this.sizePx || !layered() || !str.equals(keyFor(appEntry, 2, z, i))) {
                return null;
            }
            int i2 = this.clearGen;
            this.lastLayers = null;
            try {
                Bitmap render = render(appEntry, 2, z, i);
                if (i2 == this.clearGen && this.cache.get(str) == null) {
                    this.cache.put(str, render);
                }
            } catch (Throwable th) {
                this.lastLayers = null;
            }
            Layers layers2 = this.lastLayers;
            this.lastLayers = null;
            if (i2 == this.clearGen) {
                if (layers2 != null) {
                    this.layerCache.put(str, layers2);
                } else {
                    this.noLayers.add(str);
                }
            }
            return layers2;
        }
    }

    private int look() {
        return this.lookOverride >= 0 ? this.lookOverride : LauncherApp.I.prefs.glassLook();
    }

    private void markGlass(AppEntry appEntry, int i, boolean z) {
        if (i != 2 || this.previewing) {
            return;
        }
        if (z) {
            this.glassKeys.add(appEntry.componentKey());
        } else {
            this.glassKeys.remove(appEntry.componentKey());
        }
    }

    private static void neonCore(Bitmap bitmap) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int[] iArr = new int[width * height];
        bitmap.getPixels(iArr, 0, width, 0, 0, width, height);
        for (int i = 0; i < iArr.length; i++) {
            int i2 = iArr[i];
            int i3 = i2 >>> 24;
            if (i3 != 0) {
                iArr[i] = (Util.mix(i2 | (-16777216), -1, Util.clamp(((i3 / 255.0f) - 0.5f) * 1.6f, 0.0f, 1.0f) * 0.55f) & 16777215) | (i3 << 24);
            }
        }
        bitmap.setPixels(iArr, 0, width, 0, 0, width, height);
    }

    private static int opaque(int i) {
        return Color.alpha(i) > 200 ? 1 : 0;
    }

    private static void outlineAlpha(int[] iArr, int i, int i2) {
        int i3 = i * i2;
        float[] fArr = new float[i3];
        float[] fArr2 = new float[i3];
        for (int i4 = 0; i4 < i3; i4++) {
            float f = (iArr[i4] >>> 24) / 255.0f;
            fArr[i4] = f;
            fArr2[i4] = f * Util.luminance(iArr[i4]);
        }
        float[] fArr3 = new float[i3];
        int i5 = 1;
        while (true) {
            int i6 = i5;
            if (i6 >= i2 - 1) {
                break;
            }
            for (int i7 = 1; i7 < i - 1; i7++) {
                int i8 = (i6 * i) + i7;
                float f2 = ((((fArr[(i8 - i) + 1] + (2.0f * fArr[i8 + 1])) + fArr[(i8 + i) + 1]) - fArr[(i8 - i) - 1]) - (2.0f * fArr[i8 - 1])) - fArr[(i8 + i) - 1];
                float f3 = ((((fArr[(i8 + i) - 1] + (2.0f * fArr[i8 + i])) + fArr[(i8 + i) + 1]) - fArr[(i8 - i) - 1]) - (2.0f * fArr[i8 - i])) - fArr[(i8 - i) + 1];
                float f4 = ((((fArr2[(i8 - i) + 1] + (2.0f * fArr2[i8 + 1])) + fArr2[(i8 + i) + 1]) - fArr2[(i8 - i) - 1]) - (2.0f * fArr2[i8 - 1])) - fArr2[(i8 + i) - 1];
                float f5 = ((((fArr2[(i8 + i) - 1] + (2.0f * fArr2[i8 + i])) + fArr2[(i8 + i) + 1]) - fArr2[(i8 - i) - 1]) - (2.0f * fArr2[i8 - i])) - fArr2[(i8 - i) + 1];
                fArr3[i8] = Util.clamp((Math.max((float) Math.sqrt((f2 * f2) + (f3 * f3)), 1.4f * ((float) Math.sqrt((f4 * f4) + (f5 * f5)))) / 4.0f) * 2.4f, 0.0f, 1.0f);
            }
            i5 = i6 + 1;
        }
        for (int i9 = 0; i9 < i2; i9++) {
            for (int i10 = 0; i10 < i; i10++) {
                float f6 = 0.0f;
                int i11 = -1;
                while (true) {
                    int i12 = i11;
                    if (i12 <= 1) {
                        int i13 = i9 + i12;
                        if (i13 >= 0 && i13 < i2) {
                            for (int i14 = -1; i14 <= 1; i14++) {
                                int i15 = i10 + i14;
                                if (i15 >= 0 && i15 < i) {
                                    f6 = Math.max(f6, fArr3[i15 + (i13 * i)]);
                                }
                            }
                        }
                        i11 = i12 + 1;
                    }
                }
                iArr[(i9 * i) + i10] = (Math.round(f6 * 255.0f) << 24) | 16777215;
            }
        }
    }

    private static Bitmap paintArt(GlyphArt glyphArt, int i, Matrix matrix) {
        Bitmap createBitmap = Bitmap.createBitmap(i, i, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(createBitmap);
        if (matrix != null) {
            canvas.concat(matrix);
        }
        glyphArt.draw(canvas);
        return createBitmap;
    }

    private Src probe(Drawable drawable, int i) {
        Rect rect;
        Src src = new Src();
        if (drawable instanceof AdaptiveIconDrawable) {
            int round = Math.round(i * 1.5f);
            Drawable foreground = ((AdaptiveIconDrawable) drawable).getForeground();
            if (foreground == null) {
                src.blank = true;
                return src;
            }
            src.layer = renderLayer(foreground, round);
            int round2 = Math.round(round / 6.0f);
            rect = new Rect(round2, round2, round - round2, round - round2);
        } else {
            src.layer = renderLayer(drawable, i);
            rect = new Rect(0, 0, i, i);
        }
        int[] iArr = new int[src.layer.getWidth() * src.layer.getHeight()];
        src.layer.getPixels(iArr, 0, src.layer.getWidth(), 0, 0, src.layer.getWidth(), src.layer.getHeight());
        int width = src.layer.getWidth();
        int i2 = 0;
        for (int i3 = rect.top; i3 < rect.bottom; i3++) {
            for (int i4 = rect.left; i4 < rect.right; i4++) {
                if (Color.alpha(iArr[(i3 * width) + i4]) > 16) {
                    i2++;
                }
            }
        }
        src.blank = ((float) i2) < ((float) (rect.width() * rect.height())) * 0.004f;
        if (!src.blank) {
            src.tile = findTile(iArr, width, rect);
        }
        if (src.tile != null) {
            src.tileColor = averageOf(iArr, width, src.tile);
        }
        return src;
    }

    private Bitmap render(AppEntry appEntry, int i, boolean z, int i2) {
        Drawable drawable;
        Bitmap createBitmap = Bitmap.createBitmap(i2, i2, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(createBitmap);
        Drawable customIcon = Customize.customIcon(this.ctx, appEntry);
        if (customIcon != null) {
            Path path = new Path();
            path.addRoundRect(new RectF(0.0f, 0.0f, i2, i2), i2 * 0.225f, i2 * 0.225f, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(path);
            drawOriginal(canvas, customIcon, i2);
            canvas.restore();
            if (appEntry.isWork) {
                drawWorkBadge(canvas, i2);
            }
            markGlass(appEntry, i, false);
            return createBitmap;
        }
        Drawable packIcon = Customize.packIcon(this.ctx, appEntry);
        if (packIcon != null) {
            drawOriginal(canvas, packIcon, i2);
            if (appEntry.isWork) {
                drawWorkBadge(canvas, i2);
            }
            markGlass(appEntry, i, false);
            return createBitmap;
        }
        Drawable override = BuiltinIcons.override(this.ctx, appEntry);
        if (override == null) {
            try {
                override = appEntry.info.getIcon(640);
            } catch (Throwable th) {
                override = null;
            }
            if (override == null) {
                override = appEntry.info.getIcon(0);
            }
        }
        if (i == 0) {
            drawOriginal(canvas, override, i2);
        } else {
            Src probe = probe(override, i2);
            if (probe.blank) {
                try {
                    drawable = this.ctx.getPackageManager().getActivityIcon(appEntry.cn);
                    Src probe2 = probe(drawable, i2);
                    if (probe2.blank) {
                        probe2 = probe;
                        drawable = override;
                    }
                    probe = probe2;
                } catch (Throwable th2) {
                    drawable = override;
                }
            } else {
                drawable = override;
            }
            if (i == 1) {
                drawThemed(canvas, drawable, probe, appEntry, i2, z);
            } else {
                drawGlass(canvas, drawable, probe, appEntry, i2, z);
            }
        }
        if (appEntry.isWork) {
            drawWorkBadge(canvas, i2);
        }
        markGlass(appEntry, i, i == 2);
        return createBitmap;
    }

    private Bitmap renderCached(AppEntry appEntry, int i, boolean z, int i2, String str) {
        Bitmap bitmap;
        boolean z2 = false;
        synchronized (this.renderLock) {
            bitmap = this.cache.get(str);
            if (bitmap == null) {
                int i3 = this.clearGen;
                this.lastLayers = null;
                try {
                    bitmap = render(appEntry, i, z, i2);
                } catch (Throwable th) {
                    bitmap = Bitmap.createBitmap(i2, i2, Bitmap.Config.ARGB_8888);
                    this.lastLayers = null;
                    z2 = true;
                    markGlass(appEntry, i, false);
                    if (this.loggedFailures.add(appEntry.componentKey())) {
                        ErrorLog.record("Icon for " + appEntry.pkg, th);
                    }
                }
                if (i3 == this.clearGen && !z2) {
                    this.cache.put(str, bitmap);
                    if (i == 2 && this.wantLayers.contains(appEntry.componentKey())) {
                        if (this.lastLayers != null) {
                            this.layerCache.put(str, this.lastLayers);
                        } else if (layered()) {
                            this.noLayers.add(str);
                        }
                    }
                }
                this.lastLayers = null;
            }
        }
        return bitmap;
    }

    private static Bitmap renderLayer(Drawable drawable, int i) {
        Bitmap createBitmap = Bitmap.createBitmap(i, i, Bitmap.Config.ARGB_8888);
        drawable.setBounds(0, 0, i, i);
        drawable.draw(new Canvas(createBitmap));
        return createBitmap;
    }

    public static boolean roundLook(int i) {
        return i == 6 || i == 7;
    }

    private static Bitmap smokedTile(int i, Bitmap bitmap, Bitmap bitmap2, int i2, int i3, boolean z, int i4, int i5) {
        int i6;
        int i7;
        float f;
        float f2;
        int i8;
        int i9;
        int i10;
        Bitmap createBitmap = Bitmap.createBitmap(i, i, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(createBitmap);
        int mix = Util.mix(i2, i3, 0.5f);
        if (bareLook(i5)) {
            if (bitmap2 == null) {
                return createBitmap;
            }
            Bitmap extractAlpha = bitmap2.extractAlpha();
            if (i5 == 3) {
                Paint paint = new Paint(1);
                paint.setColor(Util.withAlpha(mix, 140));
                paint.setMaskFilter(new BlurMaskFilter(i * 0.07f, BlurMaskFilter.Blur.NORMAL));
                canvas.drawBitmap(extractAlpha, 0.0f, 0.0f, paint);
                Paint paint2 = new Paint(1);
                paint2.setColor(Util.withAlpha(Util.mix(mix, -1, 0.2f), 200));
                paint2.setMaskFilter(new BlurMaskFilter(i * 0.025f, BlurMaskFilter.Blur.NORMAL));
                canvas.drawBitmap(extractAlpha, 0.0f, 0.0f, paint2);
            } else if (i5 == 11) {
                Paint paint3 = new Paint(1);
                paint3.setColor(Util.withAlpha(mix, 90));
                paint3.setMaskFilter(new BlurMaskFilter(i * 0.045f, BlurMaskFilter.Blur.NORMAL));
                canvas.drawBitmap(extractAlpha, i * 0.01f, i * 0.06f, paint3);
                Paint paint4 = new Paint(1);
                paint4.setColor(1275068416);
                paint4.setMaskFilter(new BlurMaskFilter(i * 0.02f, BlurMaskFilter.Blur.NORMAL));
                canvas.drawBitmap(extractAlpha, 0.0f, i * 0.03f, paint4);
                if (Tint.glowAlpha() > 0) {
                    Paint paint5 = new Paint(1);
                    paint5.setColor(Util.withAlpha(mix, Math.min(255, Tint.glowAlpha())));
                    paint5.setMaskFilter(new BlurMaskFilter(i * 0.08f, BlurMaskFilter.Blur.NORMAL));
                    canvas.drawBitmap(extractAlpha, 0.0f, 0.0f, paint5);
                }
            } else {
                Paint paint6 = new Paint(1);
                paint6.setColor(-1946157056);
                paint6.setMaskFilter(new BlurMaskFilter(i * 0.035f, BlurMaskFilter.Blur.NORMAL));
                canvas.drawBitmap(extractAlpha, 0.0f, i * 0.05f, paint6);
                if (Tint.glowAlpha() > 0) {
                    Paint paint7 = new Paint(1);
                    paint7.setColor(Util.withAlpha(mix, Math.min(255, Tint.glowAlpha() + 32)));
                    paint7.setMaskFilter(new BlurMaskFilter(i * 0.08f, BlurMaskFilter.Blur.NORMAL));
                    canvas.drawBitmap(extractAlpha, 0.0f, 0.0f, paint7);
                }
            }
            extractAlpha.recycle();
            return createBitmap;
        }
        roundLook(i5);
        Path tilePath = tilePath(i, i5);
        float f3 = (i / 2.0f) - (i * 0.045f);
        Paint paint8 = new Paint(1);
        paint8.setColor(i5 == 6 ? 1711276032 : 1241513984);
        paint8.setMaskFilter(new BlurMaskFilter(i * 0.055f, BlurMaskFilter.Blur.NORMAL));
        canvas.save();
        canvas.translate(0.0f, i * 0.03f);
        canvas.drawPath(tilePath, paint8);
        canvas.restore();
        switch (i5) {
            case 1:
                i6 = 1077955674;
                i7 = 1611930146;
                f = 1.2f;
                f2 = 0.8f;
                i8 = 255;
                break;
            case 2:
                i6 = -1337306014;
                i7 = -1071239624;
                f = 0.8f;
                f2 = 1.0f;
                i8 = 180;
                break;
            case 3:
            case 9:
            default:
                i6 = -1506393520;
                i7 = -1139664864;
                f = 1.0f;
                f2 = 1.0f;
                i8 = 215;
                break;
            case 4:
                i6 = -1340728798;
                i7 = -938865648;
                f = 1.0f;
                f2 = 1.0f;
                i8 = 128;
                break;
            case 5:
                i6 = -535290846;
                i7 = -268040439;
                f = 0.7f;
                f2 = 1.2f;
                i8 = 115;
                break;
            case 6:
                i6 = -669376208;
                i7 = -401862632;
                f = 0.0f;
                f2 = 0.0f;
                i8 = 0;
                break;
            case 7:
                i6 = -1945628648;
                i7 = -1945628648;
                f = 0.0f;
                f2 = 0.0f;
                i8 = 0;
                break;
            case 8:
                i6 = -1068475802;
                i7 = -803067856;
                f = 1.0f;
                f2 = 1.0f;
                i8 = 200;
                break;
            case 10:
                i6 = -1708115384;
                i7 = -1274014176;
                f = 1.0f;
                f2 = 1.0f;
                i8 = 215;
                break;
        }
        int glassTint = Tint.glassTint();
        if (glassTint == 0 || i5 == 7) {
            i9 = i7;
            i10 = i6;
        } else {
            int withAlpha = Util.withAlpha(Util.mix((-16777216) | i6, glassTint, 0.34f), i6 >>> 24);
            i9 = Util.withAlpha(Util.mix((-16777216) | i7, glassTint, 0.24f), i7 >>> 24);
            i10 = withAlpha;
        }
        canvas.save();
        canvas.clipPath(tilePath);
        Paint paint9 = new Paint(1);
        paint9.setShader(new LinearGradient(0.0f, 0.0f, 0.0f, i, i10, i9, Shader.TileMode.CLAMP));
        canvas.drawRect(0.0f, 0.0f, i, i, paint9);
        if (i5 == 6) {
            Paint paint10 = new Paint(1);
            paint10.setShader(new RadialGradient(i / 2.0f, i / 2.0f, f3, new int[]{0, 0, Util.withAlpha(mix, 96)}, new float[]{0.0f, 0.62f, 1.0f}, Shader.TileMode.CLAMP));
            canvas.drawRect(0.0f, 0.0f, i, i, paint10);
        }
        if (i8 > 0) {
            drawSheen(canvas, i, i8);
        }
        if (i5 == 2) {
            Paint paint11 = new Paint(1);
            paint11.setColor(352321535);
            canvas.drawRect(0.0f, 0.0f, i, i, paint11);
            Paint paint12 = new Paint(1);
            paint12.setShader(new BitmapShader(GlassDrawable.noiseTile(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
            canvas.drawRect(0.0f, 0.0f, i, i, paint12);
        }
        if (bitmap != null) {
            canvas.drawBitmap(bitmap, 0.0f, 0.0f, new Paint(2));
        }
        if (f2 > 0.0f) {
            Paint paint13 = new Paint(1);
            paint13.setStyle(Paint.Style.STROKE);
            paint13.setStrokeWidth(i * 0.075f);
            paint13.setShader(new LinearGradient(0.0f, 0.0f, 0.0f, i, new int[]{788529151, 16777215, 0, 1174405120}, new float[]{0.0f, 0.3f, 0.6f, 1.0f}, Shader.TileMode.CLAMP));
            paint13.setAlpha(Math.round(255.0f * Math.min(1.0f, f2)));
            canvas.drawPath(tilePath, paint13);
            Path path = new Path(tilePath);
            Matrix matrix = new Matrix();
            matrix.setScale(0.925f, 0.925f, i / 2.0f, i / 2.0f);
            path.transform(matrix);
            Paint paint14 = new Paint(1);
            paint14.setStyle(Paint.Style.STROKE);
            paint14.setStrokeWidth(Math.max(1.0f, i * 0.009f));
            paint14.setShader(new LinearGradient(0.0f, 0.0f, 0.0f, i, new int[]{1023410175, 218103807, 117440511}, new float[]{0.0f, 0.45f, 1.0f}, Shader.TileMode.CLAMP));
            canvas.drawPath(path, paint14);
        }
        if (bitmap2 != null && i5 != 8) {
            Bitmap extractAlpha2 = bitmap2.extractAlpha();
            if (i5 != 7) {
                Paint paint15 = new Paint(1);
                paint15.setColor(1845493760);
                paint15.setMaskFilter(new BlurMaskFilter(Math.max(1.0f, i * 0.022f), BlurMaskFilter.Blur.NORMAL));
                canvas.drawBitmap(extractAlpha2, 0.0f, i * 0.026f, paint15);
            }
            int glowAlpha = i5 == 7 ? 102 : i5 == 5 ? Tint.glowAlpha() / 3 : Tint.glowAlpha();
            if (glowAlpha > 0) {
                Paint paint16 = new Paint(1);
                paint16.setColor(Util.withAlpha(mix, glowAlpha));
                paint16.setMaskFilter(new BlurMaskFilter((i5 == 7 ? 0.03f : 0.07f) * i, BlurMaskFilter.Blur.NORMAL));
                canvas.drawBitmap(extractAlpha2, 0.0f, 0.0f, paint16);
            }
            extractAlpha2.recycle();
        }
        if (i5 == 6) {
            Paint paint17 = new Paint(1);
            paint17.setShader(new RadialGradient((i / 2.0f) - (0.32f * f3), (i / 2.0f) - (0.45f * f3), 0.5f * f3, new int[]{-1929379841, 16777215}, (float[]) null, Shader.TileMode.CLAMP));
            canvas.drawRect(0.0f, 0.0f, i, i, paint17);
        }
        canvas.restore();
        if (i5 != 7) {
            if (i5 == 6) {
                Paint paint18 = new Paint(1);
                paint18.setStyle(Paint.Style.STROKE);
                paint18.setStrokeWidth(Math.max(1.0f, i * 0.01f));
                paint18.setColor(1509949439);
                canvas.drawCircle(i / 2.0f, i / 2.0f, f3, paint18);
                return createBitmap;
            }
            if (i5 == 10) {
                int[] iArr = {-1929428890, -1941045351, -1941077761};
                float[] fArr = {(-i) * 0.009f, 0.0f, i * 0.009f};
                for (int i11 = 0; i11 < 3; i11++) {
                    Paint paint19 = new Paint(1);
                    paint19.setStyle(Paint.Style.STROKE);
                    paint19.setStrokeWidth(i * 0.016f);
                    paint19.setColor(iArr[i11]);
                    canvas.save();
                    canvas.translate(fArr[i11], fArr[i11]);
                    canvas.drawPath(tilePath, paint19);
                    canvas.restore();
                }
                return createBitmap;
            }
            Paint paint20 = new Paint(1);
            paint20.setStyle(Paint.Style.STROKE);
            paint20.setStrokeWidth(i * 0.024f);
            float f4 = i;
            float f5 = i;
            int[] iArr2 = new int[4];
            iArr2[0] = -1191182337;
            iArr2[1] = 956301311;
            iArr2[2] = 754974719;
            iArr2[3] = z ? Util.withAlpha(Util.mix(i4, -1, 0.35f), 128) : 1627389951;
            paint20.setShader(new LinearGradient(0.0f, 0.0f, f4, f5, iArr2, new float[]{0.0f, 0.4f, 0.65f, 1.0f}, Shader.TileMode.CLAMP));
            paint20.setAlpha(Math.round(255.0f * Math.min(1.0f, f)));
            canvas.drawPath(tilePath, paint20);
            if (f > 1.0f) {
                paint20.setAlpha(Math.round(255.0f * (f - 1.0f)));
                canvas.drawPath(tilePath, paint20);
            }
            return createBitmap;
        }
        Paint paint21 = new Paint(1);
        paint21.setStyle(Paint.Style.STROKE);
        paint21.setStrokeWidth(Math.max(1.5f, i * 0.012f));
        paint21.setColor(Util.withAlpha(i2, 89));
        paint21.setMaskFilter(new BlurMaskFilter(i * 0.03f, BlurMaskFilter.Blur.NORMAL));
        canvas.drawCircle(i / 2.0f, i / 2.0f, f3, paint21);
        paint21.setMaskFilter(null);
        paint21.setColor(Util.withAlpha(i2, 230));
        canvas.drawCircle(i / 2.0f, i / 2.0f, f3, paint21);
        Paint paint22 = new Paint(1);
        paint22.setStrokeWidth(Math.max(1.0f, i * 0.008f));
        paint22.setColor(Util.withAlpha(i2, 140));
        int i12 = 0;
        while (true) {
            int i13 = i12;
            if (i13 >= 360) {
                Paint paint23 = new Paint(1);
                paint23.setStyle(Paint.Style.STROKE);
                paint23.setStrokeCap(Paint.Cap.ROUND);
                paint23.setStrokeWidth(Math.max(1.5f, i * 0.014f));
                paint23.setColor(-419430401);
                canvas.drawArc(new RectF((i / 2.0f) - f3, (i / 2.0f) - f3, (i / 2.0f) + f3, (i / 2.0f) + f3), 200.0f, 100.0f, false, paint23);
                return createBitmap;
            }
            double radians = Math.toRadians(i13);
            float f6 = 0.86f * f3;
            float f7 = f3 * 0.93f;
            canvas.drawLine((i / 2.0f) + (((float) Math.cos(radians)) * f6), (i / 2.0f) + (f6 * ((float) Math.sin(radians))), (((float) Math.cos(radians)) * f7) + (i / 2.0f), (f7 * ((float) Math.sin(radians))) + (i / 2.0f), paint22);
            i12 = i13 + 15;
        }
    }

    private static float smooth(float f, float f2, float f3) {
        float clamp = Util.clamp((f3 - f) / (f2 - f), 0.0f, 1.0f);
        return (3.0f - (clamp * 2.0f)) * clamp * clamp;
    }

    private static Path tilePath(int i, int i2) {
        float f = 0.045f * i;
        if (!roundLook(i2)) {
            return Gfx.squircle(f, f, i - f, i - f);
        }
        Path path = new Path();
        path.addCircle(i / 2.0f, i / 2.0f, (i / 2.0f) - f, Path.Direction.CW);
        return path;
    }

    private static void tintGlyph(Bitmap bitmap, int i, int i2, boolean z, int i3, int i4, int i5) {
        int i6;
        int mix;
        float f;
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int[] iArr = new int[width * height];
        bitmap.getPixels(iArr, 0, width, 0, 0, width, height);
        if (!z && i4 == 3) {
            detailAlpha(iArr, width, height);
        } else if (!z && i4 == 4) {
            outlineAlpha(iArr, width, height);
        }
        boolean z2 = !z && (i4 != 2 || i5 == 4 || i5 == 5);
        float f2 = 1.0f;
        float f3 = 0.0f;
        float[] fArr = new float[iArr.length];
        if (!z2) {
            for (int i7 = 0; i7 < iArr.length; i7++) {
                int i8 = iArr[i7];
                if (Color.alpha(i8) >= 128) {
                    float luminance = Util.luminance(i8);
                    fArr[i7] = luminance;
                    if (luminance < f2) {
                        f2 = luminance;
                    }
                    if (luminance > f3) {
                        f3 = luminance;
                    }
                }
            }
        }
        float f4 = f2;
        float f5 = f3 - f4;
        boolean z3 = z2 || (!z && f5 < 0.12f);
        int i9 = -1;
        int i10 = -1;
        int i11 = height;
        int i12 = width;
        for (int i13 = 0; i13 < height; i13++) {
            for (int i14 = 0; i14 < width; i14++) {
                if (Color.alpha(iArr[(i13 * width) + i14]) > 24) {
                    if (i14 < i12) {
                        i12 = i14;
                    }
                    if (i14 > i9) {
                        i9 = i14;
                    }
                    if (i13 < i11) {
                        i11 = i13;
                    }
                    if (i13 > i10) {
                        i10 = i13;
                    }
                }
            }
        }
        if (i9 < i12) {
            i12 = 0;
            i6 = width - 1;
            i10 = height - 1;
            i11 = 0;
        } else {
            i6 = i9;
        }
        float max = Math.max(1.0f, (i6 - i12) + (i10 - i11));
        for (int i15 = 0; i15 < height; i15++) {
            for (int i16 = 0; i16 < width; i16++) {
                int i17 = (i15 * width) + i16;
                int alpha = Color.alpha(iArr[i17]);
                if (alpha != 0) {
                    float max2 = i3 == 0 ? ((i16 - i12) + (i15 - i11)) / max : i3 == 2 ? (i16 - i12) / Math.max(1, i6 - i12) : (i15 - i11) / Math.max(1, i10 - i11);
                    if (i5 == 4) {
                        float clamp = ((Util.clamp(max2, 0.0f, 1.0f) * 1.7f) + 0.15f) % 1.0f;
                        int[] iArr2 = {i, Util.mix(i2, -1, 0.45f), i2, Util.mix(i, -1, 0.55f)};
                        float f6 = clamp * 4.0f;
                        int i18 = ((int) f6) % 4;
                        mix = Util.mix(Util.mix(iArr2[i18], iArr2[(i18 + 1) % 4], f6 - ((int) f6)), -1, Util.clamp(((float) Math.sin(((i16 - i15) / width) * 9.0f)) * 0.5f, 0.0f, 1.0f) * 0.35f);
                    } else if (i5 == 5) {
                        double cos = Math.cos((i15 / height) * 9.0d);
                        int clampi = Util.clampi(Math.round(((((float) ((cos * 0.45d * cos * cos) + 0.55d)) * 0.9f) + 0.08f) * 255.0f), 0, 255);
                        mix = Util.mix(clampi | (-16777216) | (Math.round(clampi * 0.92f) << 16) | (Math.round(clampi * 0.96f) << 8), Util.mix(i, i2, 0.5f), 0.12f);
                    } else {
                        mix = Util.mix(i, i2, Util.clamp(max2, 0.0f, 1.0f));
                    }
                    if (z3) {
                        f = 1.0f;
                    } else {
                        float max3 = f5 > 0.0f ? Math.max(0.0f, Math.min(1.0f, (fArr[i17] - f4) / f5)) : 1.0f;
                        f = z ? (max3 * 0.84f) + 0.16f : (max3 * 0.32f) + 0.68f;
                    }
                    iArr[i17] = Color.argb(alpha, Math.round(Color.red(mix) * f), Math.round(Color.green(mix) * f), Math.round(f * Color.blue(mix)));
                }
            }
        }
        bitmap.setPixels(iArr, 0, width, 0, 0, width, height);
    }

    public void applySize() {
        this.sizePx = Util.dp(this.ctx, LauncherApp.I.prefs.iconSizeDp());
        clear();
    }

    public Layers cachedLayers(AppEntry appEntry) {
        if (layered()) {
            return this.layerCache.get(keyFor(appEntry, 2, Util.isNight(this.ctx), this.sizePx));
        }
        return null;
    }

    public void clear() {
        this.clearGen++;
        this.warmGen++;
        this.cache.evictAll();
        this.layerCache.evictAll();
        this.noLayers.clear();
        this.folderTile = null;
    }

    public Bitmap emptyTile(int i) {
        boolean glassGradient = LauncherApp.I.prefs.glassGradient();
        int glassLook = LauncherApp.I.prefs.glassLook();
        String str = i + "|" + Tint.signature() + "|" + glassGradient + "|" + glassLook;
        Bitmap bitmap = this.folderTile;
        if (bitmap != null && str.equals(this.folderTileSig)) {
            return bitmap;
        }
        int start = Tint.start();
        int end = glassGradient ? Tint.end() : start;
        if (!glassGradient) {
            start = Util.mix(start, -1, 0.35f);
        }
        if (bareLook(glassLook)) {
            glassLook = 1;
        }
        Bitmap smokedTile = smokedTile(i, null, null, start, end, glassGradient, end, glassLook);
        this.folderTile = smokedTile;
        this.folderTileSig = str;
        return smokedTile;
    }

    public void evict(AppEntry appEntry) {
        this.clearGen++;
        String str = appEntry.componentKey() + "#";
        for (String str2 : this.cache.snapshot().keySet()) {
            if (str2.startsWith(str)) {
                this.cache.remove(str2);
            }
        }
        for (String str3 : this.layerCache.snapshot().keySet()) {
            if (str3.startsWith(str)) {
                this.layerCache.remove(str3);
            }
        }
        Iterator it = new ArrayList(this.noLayers).iterator();
        while (it.hasNext()) {
            String str4 = (String) it.next();
            if (str4.startsWith(str)) {
                this.noLayers.remove(str4);
            }
        }
    }

    public int generation() {
        return this.clearGen;
    }

    public Bitmap get(AppEntry appEntry) {
        return get(appEntry, LauncherApp.I.prefs.iconMode());
    }

    public Bitmap get(AppEntry appEntry, int i) {
        boolean isNight = Util.isNight(this.ctx);
        int i2 = this.sizePx;
        String keyFor = keyFor(appEntry, i, isNight, i2);
        Bitmap bitmap = this.cache.get(keyFor);
        return bitmap != null ? bitmap : renderCached(appEntry, i, isNight, i2, keyFor);
    }

    public Bitmap glassMask() {
        int i = this.sizePx;
        int glassLook = layered() ? LauncherApp.I.prefs.glassLook() : 0;
        if (bareLook(glassLook)) {
            return null;
        }
        Bitmap bitmap = this.mask;
        if (bitmap != null && bitmap.getWidth() == i && this.maskLook == roundLook(glassLook)) {
            return bitmap;
        }
        Bitmap createBitmap = Bitmap.createBitmap(i, i, Bitmap.Config.ALPHA_8);
        Canvas canvas = new Canvas(createBitmap);
        Paint paint = new Paint(1);
        paint.setColor(-1);
        canvas.drawPath(tilePath(i, glassLook), paint);
        this.mask = createBitmap;
        this.maskLook = roundLook(glassLook);
        return createBitmap;
    }

    public void invalidateRenders() {
        this.clearGen++;
    }

    public boolean isGlass(AppEntry appEntry) {
        return LauncherApp.I.prefs.iconMode() == 2 && this.glassKeys.contains(appEntry.componentKey());
    }

    public Layers layersNow(AppEntry appEntry) {
        if (!layered()) {
            return null;
        }
        this.wantLayers.add(appEntry.componentKey());
        boolean isNight = Util.isNight(this.ctx);
        int i = this.sizePx;
        String keyFor = keyFor(appEntry, 2, isNight, i);
        Layers layers = this.layerCache.get(keyFor);
        return (layers != null || this.noLayers.contains(keyFor)) ? layers : layersFor(appEntry, isNight, i, keyFor);
    }

    public Bitmap preview(AppEntry appEntry, int i) {
        return preview(appEntry, i, -1);
    }

    public Bitmap preview(AppEntry appEntry, int i, int i2) {
        return preview(appEntry, i, i2, -1);
    }

    /* JADX WARN: Finally extract failed */
    public Bitmap preview(AppEntry appEntry, int i, int i2, int i3) {
        Bitmap bitmap = null;
        synchronized (this.renderLock) {
            this.styleOverride = i2;
            this.lookOverride = i3;
            this.previewing = true;
            try {
                try {
                    bitmap = render(appEntry, 2, Util.isNight(this.ctx), i);
                    this.lastLayers = null;
                    this.styleOverride = -1;
                    this.lookOverride = -1;
                    this.previewing = false;
                } catch (Throwable th) {
                    this.lastLayers = null;
                    this.styleOverride = -1;
                    this.lookOverride = -1;
                    this.previewing = false;
                    throw th;
                }
            } catch (Throwable th2) {
                this.lastLayers = null;
                this.styleOverride = -1;
                this.lookOverride = -1;
                this.previewing = false;
            }
        }
        return bitmap;
    }

    public void prewarm(List<AppEntry> list) {
        final int i = this.warmGen + 1;
        this.warmGen = i;
        final ArrayList arrayList = new ArrayList(list);
        this.warm.execute(new Runnable() { // from class: app.personal.launcher.IconStore.4
            @Override // java.lang.Runnable
            public void run() {
                for (AppEntry appEntry : arrayList) {
                    if (i != IconStore.this.warmGen) {
                        return;
                    } else {
                        try {
                            IconStore.this.get(appEntry);
                        } catch (Throwable th) {
                        }
                    }
                }
            }
        });
    }

    public void requestLayers(final AppEntry appEntry, final LayersReady layersReady) {
        if (layered()) {
            this.wantLayers.add(appEntry.componentKey());
            final boolean isNight = Util.isNight(this.ctx);
            final int i = this.sizePx;
            final String keyFor = keyFor(appEntry, 2, isNight, i);
            Layers layers = this.layerCache.get(keyFor);
            if (layers != null) {
                layersReady.onLayers(appEntry, layers);
            } else {
                if (this.noLayers.contains(keyFor)) {
                    return;
                }
                this.warm.execute(new Runnable() { // from class: app.personal.launcher.IconStore.3
                    @Override // java.lang.Runnable
                    public void run() {
                        final Layers layersFor = IconStore.this.layersFor(appEntry, isNight, i, keyFor);
                        if (layersFor == null) {
                            return;
                        }
                        LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.IconStore.3.1
                            @Override // java.lang.Runnable
                            public void run() {
                                layersReady.onLayers(appEntry, layersFor);
                            }
                        });
                    }
                });
            }
        }
    }

    public void trim() {
        this.cache.trimToSize(this.cache.maxSize() / 2);
        this.layerCache.trimToSize(this.layerCache.maxSize() / 2);
    }
}
