package app.personal.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * An app or folder icon with its label, drawn directly for speed. Everything onDraw needs is
 * worked out ahead of time (sizes, glass, label text) so a frame is just a few draw calls; it
 * runs at the tilt sensor's rate for glass icons.
 */
public class AppIconView extends View {
    public AppEntry entry;
    public HomeItem item;

    private Bitmap icon;
    /** Icon depth (Home only): the tile and glyph drawn separately, the glyph shifting with tilt. */
    private boolean depth;
    private IconStore.Layers layers;
    private boolean layersAsked;
    private String label = "";
    private boolean showLabel = true;
    private boolean glass;
    private String folderSig;
    /** A folder's apps' badge keys, made when it's bound rather than on every frame. */
    private String[] kidBadgeKeys;
    private IconStore.Layers folderLayers;
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private float press;
    private float lift; // 0..1, used while a context menu is open
    private ValueAnimator pressAnim;

    // sizes in px, refreshed by refreshStyle()
    private float labelH, gap, baseInset, ellipsisPad;
    private final float badgeMinH, dotMinR, shadowR, shadowDy;

    // the ellipsized label, cached for the width and text size it was made for
    private CharSequence shownLabel;
    private int shownFor = -1;
    private float shownSize;

    // tilt light and badge
    private final Paint lightPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private RadialGradient light;
    private int lightFor = -1;
    private final Matrix lightM = new Matrix();
    // touch light: a soft accent glow under the finger, inside the glass tile
    private final Paint touchPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private RadialGradient touchShader;
    private int touchFor;
    private final Matrix touchM = new Matrix();
    private float touchX = -1, touchY = -1;
    // badge pulse when the count goes up
    private int lastBadge = -1;
    private float pulse;
    private ValueAnimator pulseAnim;
    private final Runnable startPulse = new Runnable() {
        @Override
        public void run() {
            if (pulseAnim != null) pulseAnim.cancel();
            pulseAnim = ValueAnimator.ofFloat(0f, 1f);
            pulseAnim.setDuration(520);
            pulseAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    pulse = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
            pulseAnim.start();
        }
    };
    private final Paint badgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint badgeText = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF badgeR = new RectF();

    public AppIconView(Context c) {
        super(c);
        setClickable(true);
        setLongClickable(true);
        textPaint.setTypeface(Ui.medium());
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setShadowLayer(Util.dpf(c, 2.5f), 0, Util.dpf(c, 1f), 0x99000000);
        badgeText.setColor(0xFFFFFFFF);
        badgeText.setTypeface(Ui.bold());
        badgeText.setTextAlign(Paint.Align.CENTER);
        badgePaint.setColor(0xFFFF3B30);
        badgeMinH = Util.dpf(c, 19f);
        dotMinR = Util.dpf(c, 4.5f);
        shadowR = Util.dpf(c, 2f);
        shadowDy = Util.dpf(c, 0.5f);
        badgePaint.setShadowLayer(shadowR, 0, shadowDy, 0x55000000);
        refreshMetrics();
    }

    private void refreshMetrics() {
        Context c = getContext();
        textPaint.setTextSize(Util.dpf(c, LauncherApp.I.prefs.labelSizeSp()));
        labelH = labelHeight(c);
        gap = Util.dpf(c, 5f);
        baseInset = Util.dpf(c, 3f);
        ellipsisPad = Util.dpf(c, 6f);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateTiltWatch();
        Badges.track(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        Tilt.I.unwatch(this);
        Badges.untrack(this);
    }

    /** Home icons get depth; drawer, search and folder contents stay flat. */
    public void setDepth(boolean d) {
        depth = d;
    }

    /** Drawer and folder icons: tilt shimmer without depth or reflections. */
    private boolean shine;

    public void setShine(boolean s) {
        shine = s;
        updateTiltWatch();
    }

    /** Which Two-tone form this view asks for (IconStore.FULL, GLASS or BARE). */
    private int form = IconStore.FULL, shownForm = IconStore.FULL;

    /** Where this icon sits: on Home (FULL), in the drawer (GLASS), or in the dock or the Wheel (BARE). */
    void setForm(int f) {
        form = f;
        if (entry != null && shownForm != form()) refreshIcon();
    }

    /** The form in use now: only Two-tone has more than one. */
    private int form() {
        if (form == IconStore.FULL || !IconStore.twoTone()) return IconStore.FULL;
        return form;
    }

    /** False when the icon it holds was made for another size, look or form. */
    boolean current() {
        return icon != null && shownForm == form() && icon.getWidth() == LauncherApp.I.icons.sizePx
                && loadedGen == LauncherApp.I.icons.generation();
    }

    private int loadedGen = -1;

    private Bitmap load(AppEntry e) {
        loadedGen = LauncherApp.I.icons.generation();
        shownForm = form();
        return LauncherApp.I.icons.get(e, LauncherApp.I.prefs.iconMode(), shownForm);
    }

    private boolean depthOn() {
        // an engraved glyph is cut into the glass, so it doesn't float
        return depth && LauncherApp.I.prefs.depth() && LauncherApp.I.prefs.tilt() && IconStore.layered()
                && LauncherApp.I.prefs.glassLook() != IconStore.LOOK_ENGRAVED;
    }

    private final IconStore.LayersReady layersReady = new IconStore.LayersReady() {
        @Override
        public void onLayers(AppEntry e, IconStore.Layers l) {
            if (e != entry) return; // rebound to another app meanwhile
            if (l.glyph.getWidth() != LauncherApp.I.icons.sizePx) return; // made for an old icon size
            if ((l.tile == null) != (form() == IconStore.BARE)) return; // asked for before it moved in or out of the dock
            layers = l;
            invalidate();
        }
    };

    private void askLayers() {
        layers = null;
        layersAsked = false;
        if (entry == null || !depthOn()) return;
        layers = LauncherApp.I.icons.cachedLayers(entry, form());
        if (layers == null) {
            layersAsked = true;
            LauncherApp.I.icons.requestLayers(entry, form(), layersReady);
        }
    }

    /** Only glass icons move with the tilt, so only they listen for it. */
    private void updateTiltWatch() {
        glass = (entry != null && LauncherApp.I.icons.isGlass(entry)) || (entry == null && folderLayers != null);
        Prefs p = LauncherApp.I.prefs;
        boolean moves = glass && (p.tilt() || ((depth || shine) && p.shimmer() > 0));
        if (isAttachedToWindow() && moves && Tilt.enabled()) Tilt.I.watch(this);
        else Tilt.I.unwatch(this);
    }

    public void bind(AppEntry e, boolean showLabel) {
        entry = e;
        item = null;
        folderSig = null;
        kidBadgeKeys = null;
        label = e.label;
        shownLabel = null;
        lastBadge = -1;
        this.showLabel = showLabel;
        icon = load(e);
        folderLayers = null;
        askLayers();
        setContentDescription(e.label);
        updateTiltWatch();
        invalidate();
    }

    /** Shows a folder: a glass tile previewing its apps. The art is only redrawn when it would change. */
    public void bindFolder(HomeItem folder, boolean showLabel) {
        item = folder;
        entry = null;
        label = folder.title == null ? "Folder" : folder.title;
        shownLabel = null;
        lastBadge = -1;
        this.showLabel = showLabel;
        boolean night = Util.isNight(getContext());
        StringBuilder sig = new StringBuilder();
        sig.append(LauncherApp.I.icons.sizePx).append('|').append(LauncherApp.I.prefs.iconMode()).append('|').append(night)
            .append('|').append(LauncherApp.I.icons.generation());
        List<AppEntry> apps = new ArrayList<AppEntry>();
        for (HomeItem k : folder.kids) {
            AppEntry e = LauncherApp.I.apps.find(k.pkg, k.cls, k.serial);
            if (e != null) {
                apps.add(e);
                sig.append('|').append(e.componentKey()).append('@').append(e.stamp);
            }
        }
        String s = sig.toString();
        kidBadgeKeys = new String[folder.kids.size()];
        for (int i = 0; i < kidBadgeKeys.length; i++) {
            HomeItem k = folder.kids.get(i);
            kidBadgeKeys[i] = Badges.keyFor(k.pkg, k.serial);
        }
        if (icon == null || !s.equals(folderSig)) {
            FolderArt.Result r = FolderArt.make(apps, LauncherApp.I.icons.sizePx, night);
            icon = r.icon;
            folderLayers = r.layers;
            folderSig = s;
        }
        layers = null;
        setContentDescription(label + " folder");
        updateTiltWatch();
        invalidate();
    }

    /** Label height for the current label size setting. */
    public static float labelHeight(Context c) {
        return Util.dpf(c, LauncherApp.I.prefs.labelSizeSp() * 1.17f);
    }

    public void refreshStyle() {
        refreshMetrics();
        shownLabel = null;
        invalidate();
    }

    public void setLabelStyle(int color, boolean shadow) {
        textPaint.setColor(color);
        if (shadow) textPaint.setShadowLayer(Util.dpf(getContext(), 2.5f), 0, Util.dpf(getContext(), 1f), 0x99000000);
        else textPaint.clearShadowLayer();
        invalidate();
    }

    public void setShowLabel(boolean v) {
        if (showLabel == v) return;
        showLabel = v;
        invalidate();
    }

    public void refreshIcon() {
        if (entry == null && item != null && item.isFolder()) {
            folderSig = null;
            bindFolder(item, showLabel);
        } else if (entry != null) {
            icon = load(entry);
            askLayers();
            updateTiltWatch();
            invalidate();
        }
    }

    public Bitmap iconBitmap() {
        return icon;
    }

    /** Vertical centre of the icon artwork inside a view of height h. */
    public static float iconCenterY(Context c, float h, boolean label) {
        int sz = LauncherApp.I.icons.sizePx;
        float labelH = label ? labelHeight(c) : 0;
        float gap = label ? Util.dpf(c, 5f) : 0;
        return (h - (sz + gap + labelH)) / 2f + sz / 2f;
    }

    public boolean labelShown() {
        return showLabel;
    }

    /** Draws the icon art this much smaller (the drawer's icons are a little smaller than Home's). */
    private float artScale = 1f;

    public void setArtScale(float k) {
        artScale = k;
        invalidate();
    }

    public void setLift(float v) {
        lift = v;
        invalidate();
    }

    @Override
    public boolean hasOverlappingRendering() {
        return false; // faded (the drawer's Letter Wave fades many at once), it needs no layer of its own
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void onDraw(Canvas c) {
        if (icon == null) return;
        int w = getWidth(), h = getHeight();
        int sz = LauncherApp.I.icons.sizePx;
        float lh = showLabel ? labelH : 0, g = showLabel ? gap : 0;
        float a = artScale;
        // a smaller icon keeps its place just above the name: it shrinks toward its bottom edge
        float top = (h - (sz * a + g + lh)) / 2f - sz * (1f - a);
        float cx = w / 2f, left = cx - sz / 2f;
        float scale = 1f - 0.10f * press + 0.06f * lift + (picked ? 0.04f : 0f);
        c.save();
        if (a != 1f) c.scale(a, a, cx, top + sz);
        c.scale(scale, scale, cx, top + sz / 2f);
        IconStore.Layers l = depthOn() ? (entry != null ? layers : folderLayers) : null;
        if (l != null && l.glyph.getWidth() != sz) l = null;
        if (depth && glass) drawReflection(c, left, top, sz);
        float gx = left, gy = top;
        if (l != null) {
            // depth: the glyph floats a little above the glass, so it slides against its own
            // shadow as the phone tilts
            float k = sz * 0.035f;
            gx = left - Tilt.I.x * k;
            gy = top - Tilt.I.y * k;
            if (l.tile != null) c.drawBitmap(l.tile, left, top, iconPaint);
            int gs = c.save();
            if (launchP > 0f) {
                // opening: the glyph rises off the glass and swells
                gy -= sz * 0.10f * launchP;
                float sc = 1f + 0.16f * launchP;
                c.scale(sc, sc, gx + sz / 2f, gy + sz / 2f);
            }
            c.drawBitmap(l.glyph, gx, gy, iconPaint);
            // floating glass: a glint slides across the glyph itself as the phone tilts
            if (IconStore.glassGlyphLook(LauncherApp.I.prefs.glassLook())) drawGlint(c, l, gx, gy, sz);
            c.restoreToCount(gs);
        } else {
            int gs = c.save();
            if (launchP > 0f) {
                float sc = 1f + 0.10f * launchP;
                c.translate(0, -sz * 0.06f * launchP);
                c.scale(sc, sc, cx, top + sz / 2f);
            }
            c.drawBitmap(icon, left, top, iconPaint);
            c.restoreToCount(gs);
        }
        // Duskfall tiles keep one neutral sheen: no tilt light or shimmer band over them
        boolean dusk = still();
        if (glass && !dusk && LauncherApp.I.prefs.tilt()) drawLight(c, left, top, sz);
        if (glass && !dusk && (depth || shine) && launchP == 0f) drawShimmer(c, left, top, sz, l, gx, gy);
        if (glass && press > 0.01f && touchX >= 0) drawTouch(c, left, top, sz);
        if (editing) drawPick(c, left, top, sz);
        else drawBadge(c, left, top, sz);
        c.restore();
        if (showLabel) {
            if (shownLabel == null || shownFor != w || shownSize != textPaint.getTextSize()) {
                shownLabel = TextUtils.ellipsize(label, textPaint, w - ellipsisPad, TextUtils.TruncateAt.END);
                shownFor = w;
                shownSize = textPaint.getTextSize();
            }
            c.drawText(shownLabel, 0, shownLabel.length(), cx, top + sz + g + lh - baseInset, textPaint);
        }
    }

    /** Duskfall and Two-tone tiles hold still: no moving light and no mirror image. */
    private static boolean still() {
        int look = LauncherApp.I.prefs.glassLook();
        return look == IconStore.LOOK_DUSKFALL || look == IconStore.LOOK_TWOTONE;
    }

    // ------------------------------------------------------------------ launch lift

    private float launchP;
    private ValueAnimator launchAnim;
    private final Runnable launchReset = new Runnable() {
        @Override
        public void run() {
            launchP = 0f;
            invalidate();
        }
    };

    /** Lifts the glyph off the glass, then runs {@code then} (opens the app). */
    public void liftThen(final Runnable then) {
        if (launchAnim != null && launchAnim.isRunning()) return; // a second tap while lifting
        removeCallbacks(launchReset);
        if (!LauncherApp.I.prefs.launchLift() || !ValueAnimator.areAnimatorsEnabled()) {
            then.run();
            return;
        }
        launchAnim = ValueAnimator.ofFloat(0f, 1f);
        launchAnim.setDuration(130);
        launchAnim.setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f));
        launchAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                launchP = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        launchAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationCancel(android.animation.Animator a) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(android.animation.Animator a) {
                if (!cancelled) then.run();
                // settle back once the app has covered Home
                postDelayed(launchReset, 650);
            }
        });
        launchAnim.start();
    }

    // ------------------------------------------------------------------ edit mode

    private boolean editing, picked;
    private final Paint pickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Path tick = new android.graphics.Path();
    private Shader pickShader;
    private float pickX = -1, pickY, pickR;
    private String pickSig;

    @Override
    public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo n) {
        super.onInitializeAccessibilityNodeInfo(n);
        if (editing) {
            n.setCheckable(true);
            n.setChecked(picked);
            return;
        }
        int badge = badgeCount();
        if (badge > 0) n.setStateDescription(badge == 1 ? "1 notification" : badge + " notifications");
    }

    public void setEditing(boolean on, boolean sel) {
        if (editing == on && picked == sel) return;
        editing = on;
        picked = on && sel;
        invalidate();
    }

    /** A selection circle at the icon's top-left corner: hollow, or filled with a tick. */
    private void drawPick(Canvas c, float left, float top, int sz) {
        float r = Math.max(Util.dpf(getContext(), 9f), sz * 0.15f);
        float x = left + r * 0.55f, y = Math.max(top + r * 0.55f, r + 2f);
        pickPaint.setShader(null);
        pickPaint.setStyle(Paint.Style.FILL);
        if (picked) {
            String sig = Tint.signature();
            if (pickShader == null || x != pickX || y != pickY || r != pickR || !sig.equals(pickSig)) {
                pickShader = new LinearGradient(x - r, y - r, x + r, y + r, Tint.start(), Tint.end(), Shader.TileMode.CLAMP);
                pickX = x;
                pickY = y;
                pickR = r;
                pickSig = sig;
            }
            pickPaint.setColor(0xFF000000); // opaque: with a shader, the colour's alpha still applies
            pickPaint.setShader(pickShader);
            pickPaint.setShadowLayer(r * 0.5f, 0, 0, Util.withAlpha(Tint.start(), 0x99));
            c.drawCircle(x, y, r, pickPaint);
            pickPaint.clearShadowLayer();
            pickPaint.setShader(null);
            pickPaint.setStyle(Paint.Style.STROKE);
            pickPaint.setStrokeWidth(r * 0.22f);
            pickPaint.setStrokeCap(Paint.Cap.ROUND);
            pickPaint.setStrokeJoin(Paint.Join.ROUND);
            pickPaint.setColor(0xFF071A22);
            tick.reset();
            tick.moveTo(x - r * 0.42f, y + r * 0.02f);
            tick.lineTo(x - r * 0.10f, y + r * 0.34f);
            tick.lineTo(x + r * 0.45f, y - r * 0.30f);
            c.drawPath(tick, pickPaint);
        } else {
            pickPaint.setColor(0x73000000);
            c.drawCircle(x, y, r, pickPaint);
            pickPaint.setStyle(Paint.Style.STROKE);
            pickPaint.setStrokeWidth(Math.max(1.5f, r * 0.14f));
            pickPaint.setColor(0xE6FFFFFF);
            c.drawCircle(x, y, r * 0.88f, pickPaint);
        }
    }

    // ------------------------------------------------------------------ reflection

    private Bitmap refl;
    private Bitmap reflFor;
    private final Paint reflPaint = new Paint(Paint.FILTER_BITMAP_FLAG);

    /** A soft mirror image under the icon, as if it hovered over polished glass. */
    private void drawReflection(Canvas c, float left, float top, int sz) {
        int str = LauncherApp.I.prefs.reflection();
        if (str == 0 || still()) return; // Duskfall: raised tiles cast shadows, not mirror images
        
        if (refl == null || reflFor != icon || refl.getWidth() != sz) {
            refl = makeReflection(icon, sz);
            reflFor = icon;
        }
        if (refl == null) return;
        reflPaint.setAlpha(Math.round(255 * str / 100f));
        c.drawBitmap(refl, left + Tilt.I.x * sz * 0.03f, top + sz * 1.02f, reflPaint);
    }

    private static Bitmap makeReflection(Bitmap src, int sz) {
        try {
            int rh = Math.max(4, Math.round(sz * 0.34f));
            Bitmap flip = Bitmap.createBitmap(sz, rh, Bitmap.Config.ARGB_8888);
            Canvas k = new Canvas(flip);
            Matrix m = new Matrix();
            m.setScale(sz / (float) src.getWidth(), -sz / (float) src.getHeight());
            m.postTranslate(0, sz);
            k.drawBitmap(src, m, new Paint(Paint.FILTER_BITMAP_FLAG));
            // a cheap blur: down to a quarter and back up, smoothed
            Bitmap small = Bitmap.createScaledBitmap(flip, Math.max(1, sz / 5), Math.max(1, rh / 5), true);
            flip.recycle();
            Bitmap out = Bitmap.createBitmap(sz, rh, Bitmap.Config.ARGB_8888);
            Canvas o = new Canvas(out);
            o.drawBitmap(small, null, new android.graphics.Rect(0, 0, sz, rh), new Paint(Paint.FILTER_BITMAP_FLAG));
            small.recycle();
            Paint fade = new Paint();
            fade.setShader(new android.graphics.LinearGradient(0, 0, 0, rh, new int[]{0x8C000000, 0x26000000, 0x00000000},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            fade.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
            o.drawRect(0, 0, sz, rh, fade);
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    // ------------------------------------------------------------------ shimmer

    private static final int[] LOC = new int[2];
    private static final float BAND_ANGLE = 28f;
    private static final float NX = (float) Math.cos(Math.toRadians(BAND_ANGLE)), NY = (float) Math.sin(Math.toRadians(BAND_ANGLE));
    private final Paint shPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix bandM = new Matrix();
    private LinearGradient band;
    private int bandLook = -1, bandSize = -1;
    private String bandSig;
    private float bodyK;
    // the glyph's own masks (body and rim), made from whichever bitmap shows it
    private Bitmap shGlyph, shGlyphRim;
    private Object shGlyphFor;
    // the tile's rim, shared by every icon (the tile shape is the same for all)
    private static Bitmap tileRim;
    private static Bitmap tileRimFor;

    /**
     * Tilt shimmer: a band of light lies across the whole screen at an angle and sweeps over the
     * icons as the phone tilts, catching each one in turn. It is brightest on the rims (of the tile
     * and the glyph) and fainter across the body; at rest it fades out. Holographic and prism looks
     * get a rainbow band, chrome a sharp double reflection, neon and HUD their own colours.
     */
    private void drawShimmer(Canvas c, float left, float top, int sz, IconStore.Layers l, float gx, float gy) {
        int str = LauncherApp.I.prefs.shimmer();
        if (str == 0) return;
        float tx = Tilt.I.x, ty = Tilt.I.y;
        float mag = Util.clamp((float) Math.hypot(tx, ty) * 2.6f - 0.06f, 0f, 1f);
        if (mag <= 0f) return;
        int look = LauncherApp.I.prefs.glassLook();
        boolean bare = IconStore.bareLook(look);
        Bitmap tileMask = bare ? null : LauncherApp.I.icons.glassMask();
        // the glyph's masks: from its own layer when it floats, else from the icon when it has no tile
        Bitmap gsrc = l != null ? l.glyph : (bare ? icon : null);
        float ox = l != null ? gx : left, oy = l != null ? gy : top;
        if (gsrc != shGlyphFor) {
            shGlyph = null;
            shGlyphRim = null;
            shGlyphFor = gsrc;
            if (gsrc != null && gsrc.getWidth() == sz) {
                int[] a = alphaOf(gsrc, true);
                if (a != null) {
                    shGlyph = toMask(a, sz, sz);
                    shGlyphRim = toMask(rim(a, sz, sz, Math.max(1, Math.round(sz * 0.02f))), sz, sz);
                }
            }
        }
        if (tileMask != null && (tileRim == null || tileRimFor != tileMask)) {
            int[] a = alphaOf(tileMask, false);
            tileRim = a == null ? null : toMask(rim(a, tileMask.getWidth(), tileMask.getHeight(), Math.max(1, Math.round(sz * 0.025f))),
                    tileMask.getWidth(), tileMask.getHeight());
            tileRimFor = tileMask;
        }
        ensureBand(sz, look);
        View root = getRootView();
        float sw = Math.max(1, root.getWidth()), sh = Math.max(1, root.getHeight());
        getLocationInWindow(LOC);
        float span = sw * NX + sh * NY;
        float t = 0.5f + 0.70f * tx + 0.45f * ty;
        float local = (-0.2f + 1.4f * t) * span - (LOC[0] * NX + LOC[1] * NY);
        bandM.setRotate(BAND_ANGLE);
        bandM.postTranslate(NX * local, NY * local);
        band.setLocalMatrix(bandM);
        float k = str / 100f * mag;
        int body = Math.round(255 * Util.clamp(k * bodyK, 0f, 1f));
        int rim = Math.round(255 * Util.clamp(k * 1.35f, 0f, 1f));
        if (tileMask != null) {
            shPaint.setAlpha(body);
            c.drawBitmap(tileMask, left, top, shPaint);
            if (tileRim != null) {
                shPaint.setAlpha(rim);
                c.drawBitmap(tileRim, left, top, shPaint);
            }
        } else if (shGlyph != null) {
            shPaint.setAlpha(body);
            c.drawBitmap(shGlyph, ox, oy, shPaint);
        }
        if (shGlyphRim != null) {
            shPaint.setAlpha(Math.round(rim * (bare ? 1f : 0.7f)));
            c.drawBitmap(shGlyphRim, ox, oy, shPaint);
        }
    }

    private void ensureBand(int sz, int look) {
        String sig = Tint.signature();
        if (band != null && bandLook == look && bandSize == sz && sig.equals(bandSig)) return;
        float w;
        int[] cols;
        float[] pos = null;
        if (look == IconStore.LOOK_HOLO || look == IconStore.LOOK_PRISM) {
            w = sz * 0.9f;
            cols = new int[]{0x00FF4F7A, 0xB8FF4F7A, 0xB8FFD54A, 0xB86BFF9A, 0xB84AE3FF, 0xB86A7BFF, 0xB8E56BFF, 0x00E56BFF};
            bodyK = look == IconStore.LOOK_HOLO ? 0.6f : 0.22f;
        } else if (look == IconStore.LOOK_CHROME) {
            w = sz * 0.45f;
            cols = new int[]{0x00FFFFFF, 0x40FFFFFF, 0xFFFFFFFF, 0x30FFFFFF, 0x00FFFFFF, 0x8CFFFFFF, 0x00FFFFFF};
            pos = new float[]{0f, 0.28f, 0.40f, 0.50f, 0.62f, 0.74f, 0.9f};
            bodyK = 0.65f;
        } else if (look == IconStore.LOOK_NEON || look == IconStore.LOOK_HUD) {
            int a = Tint.start(), b = Tint.end();
            w = sz * 0.55f;
            cols = new int[]{Util.withAlpha(a, 0), Util.withAlpha(a, 0xC0), 0xF0FFFFFF, Util.withAlpha(b, 0xC0), Util.withAlpha(b, 0)};
            bodyK = 0.55f;
        } else {
            w = sz * 0.6f;
            int warm = Util.mix(0xFFFFFFFF, Tint.start(), 0.18f);
            cols = new int[]{0x00FFFFFF, Util.withAlpha(warm, 0x55), 0xE6FFFFFF, Util.withAlpha(warm, 0x55), 0x00FFFFFF};
            bodyK = IconStore.glassGlyphLook(look) || look == IconStore.LOOK_FLOATING ? 0.5f : 0.32f;
        }
        band = new LinearGradient(-w, 0, w, 0, cols, pos, Shader.TileMode.CLAMP);
        shPaint.setShader(band);
        bandLook = look;
        bandSize = sz;
        bandSig = sig;
    }

    /** A bitmap's alpha channel; {@code firm} drops faint pixels (shadows and glow halos). */
    private static int[] alphaOf(Bitmap b, boolean firm) {
        try {
            int w = b.getWidth(), h = b.getHeight();
            int[] px = new int[w * h];
            b.getPixels(px, 0, w, 0, 0, w, h);
            for (int i = 0; i < px.length; i++) {
                int a = px[i] >>> 24;
                if (firm) a = a < 110 ? 0 : Math.min(255, (a - 110) * 255 / 90);
                px[i] = a;
            }
            return px;
        } catch (Throwable t) {
            return null;
        }
    }

    /** The outer band of a shape: its alpha minus the alpha a few pixels in. */
    private static int[] rim(int[] a, int w, int h, int d) {
        int[] out = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int v = a[i];
                if (v == 0) continue;
                int m = v;
                m = Math.min(m, x - d >= 0 ? a[i - d] : 0);
                m = Math.min(m, x + d < w ? a[i + d] : 0);
                m = Math.min(m, y - d >= 0 ? a[i - d * w] : 0);
                m = Math.min(m, y + d < h ? a[i + d * w] : 0);
                out[i] = v - m;
            }
        }
        return out;
    }

    private static Bitmap toMask(int[] a, int w, int h) {
        int[] px = new int[w * h];
        for (int i = 0; i < px.length; i++) px[i] = a[i] << 24;
        Bitmap b = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
        Bitmap m = b.extractAlpha();
        b.recycle();
        return m;
    }

    private IconStore.Layers glintFor;
    private Bitmap glintMask;
    private final Paint glintPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private RadialGradient glint;
    private int glintSize = -1;
    private final Matrix glintM = new Matrix();

    private void drawGlint(Canvas c, IconStore.Layers l, float gx, float gy, int sz) {
        if (glintFor != l) {
            glintMask = l.glyph.extractAlpha();
            glintFor = l;
        }
        if (glint == null || glintSize != sz) {
            glint = new RadialGradient(0, 0, sz * 0.42f, new int[]{0x99FFFFFF, 0x26FFFFFF, 0x00FFFFFF},
                    new float[]{0f, 0.4f, 1f}, Shader.TileMode.CLAMP);
            glintSize = sz;
            glintPaint.setShader(glint);
        }
        glintM.setTranslate(gx + sz * (0.42f - 0.55f * Tilt.I.x), gy + sz * (0.28f - 0.45f * Tilt.I.y));
        glint.setLocalMatrix(glintM);
        c.drawBitmap(glintMask, gx, gy, glintPaint);
    }

    private void drawLight(Canvas c, float left, float top, int sz) {
        if (light == null || lightFor != sz) {
            light = new RadialGradient(0, 0, sz * 0.62f, new int[]{0x42FFFFFF, 0x14FFFFFF, 0x00FFFFFF},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
            lightFor = sz;
            lightPaint.setShader(light);
        }
        lightM.setTranslate(left + sz * (0.5f - 0.40f * Tilt.I.x), top + sz * (0.22f - 0.32f * Tilt.I.y));
        light.setLocalMatrix(lightM);
        Bitmap m = LauncherApp.I.icons.glassMask();
        if (m != null) c.drawBitmap(m, left, top, lightPaint);
    }

    private void drawTouch(Canvas c, float left, float top, int sz) {
        if (touchShader == null || touchFor != sz) {
            Pal p = HomeActivity.I != null ? HomeActivity.I.pal : null;
            int col = p != null ? Util.mix(Gfx.homeGradA(p), Gfx.homeGradB(p), 0.35f) : 0xFF9FE6F0;
            touchShader = new RadialGradient(0, 0, sz * 0.7f,
                    new int[]{Util.withAlpha(col, 0x80), Util.withAlpha(col, 0x26), Util.withAlpha(col, 0)},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
            touchFor = sz;
            touchPaint.setShader(touchShader);
        }
        float x = Util.clamp(touchX, left, left + sz), y = Util.clamp(touchY, top, top + sz);
        touchM.setTranslate(x, y);
        touchShader.setLocalMatrix(touchM);
        touchPaint.setAlpha(Math.round(255 * Util.clamp(press, 0f, 1f)));
        Bitmap tm = entry != null && shownForm == IconStore.BARE ? null : LauncherApp.I.icons.glassMask();
        if (tm != null) c.drawBitmap(tm, left, top, touchPaint);
    }

    /** Waiting notifications for this icon: the app's, or for a folder all of its apps'. */
    private int badgeCount() {
        if (Badges.style() == Badges.OFF) return 0;
        if (entry != null) return Badges.count(entry.badgeKey);
        if (item != null && item.isFolder() && kidBadgeKeys != null) {
            int n = 0;
            for (String k : kidBadgeKeys) n += Badges.count(k);
            return n;
        }
        return 0;
    }

    private void drawBadge(Canvas c, float left, float top, int sz) {
        int n = badgeCount();
        if (lastBadge >= 0 && n > lastBadge) post(startPulse);
        lastBadge = n;
        if (n <= 0) return;
        // Two-tone leaves room for the tile's shadow around it: the badge sits on the tile's corner
        float in = IconStore.twoTone() ? sz * (entry != null && shownForm == IconStore.BARE ? 0.14f : 0.07f) : 0f;
        left -= in;
        top += in;
        float ps = pulse > 0f && pulse < 1f ? 1f + 0.3f * (float) Math.sin(Math.PI * pulse) : 1f;
        float right = left + sz - sz * 0.02f;
        float h = Math.max(badgeMinH, sz * 0.34f);
        // keep the badge and its glow inside the view (the dock has no room above its icons)
        float halo = LauncherApp.I.prefs.badgeRed() ? shadowR : shadowR * (Badges.style() == Badges.DOTS ? 2.6f : 1.8f);
        float cy = Math.max(top + sz * 0.10f, h / 2f + halo);
        if (Badges.style() == Badges.DOTS) {
            float r = Math.max(dotMinR, sz * 0.10f);
            float dx = right - r * 0.6f;
            badgeColours(dx - r, dx + r, true);
            c.drawCircle(dx, cy + r * 0.2f, r * ps, badgePaint);
            return;
        }
        String t = n > 99 ? "99+" : String.valueOf(n);
        badgeText.setTextSize(h * 0.62f);
        float bw = Math.max(h, badgeText.measureText(t) + h * 0.55f);
        badgeR.set(right - bw + h * 0.25f, cy - h * 0.5f, right + h * 0.25f, cy + h * 0.5f);
        badgeColours(badgeR.left, badgeR.right, false);
        int save = c.save();
        if (ps != 1f) c.scale(ps, ps, badgeR.centerX(), badgeR.centerY());
        c.drawRoundRect(badgeR, h / 2f, h / 2f, badgePaint);
        c.drawText(t, badgeR.centerX(), badgeR.centerY() - (badgeText.ascent() + badgeText.descent()) / 2f, badgeText);
        c.restoreToCount(save);
    }

    private Shader badgeShader;
    private float badgeShaderL = -1, badgeShaderR = -1;
    private String badgeSig;

    /**
     * Badges in the accent gradient with a soft glow (or the classic red, a setting). The text is
     * dark on the light gradient.
     */
    private void badgeColours(float l, float r, boolean dot) {
        if (LauncherApp.I.prefs.badgeRed()) {
            badgePaint.setShader(null);
            badgePaint.setColor(0xFFFF3B30);
            badgePaint.setShadowLayer(shadowR, 0, shadowDy, 0x55000000);
            badgeText.setColor(0xFFFFFFFF);
            return;
        }
        String sig = Tint.signature();
        if (badgeShader == null || l != badgeShaderL || r != badgeShaderR || !sig.equals(badgeSig)) {
            badgeShader = new android.graphics.LinearGradient(l, 0, Math.max(l + 1, r), 0, Tint.start(), Tint.end(),
                    Shader.TileMode.CLAMP);
            badgeShaderL = l;
            badgeShaderR = r;
            badgeSig = sig;
        }
        badgePaint.setColor(0xFF000000);
        badgePaint.setShader(badgeShader);
        badgePaint.setShadowLayer(dot ? shadowR * 2.6f : shadowR * 1.8f, 0, 0, Util.withAlpha(Tint.start(), dot ? 0xCC : 0x8C));
        badgeText.setColor(0xFF071A22);
    }

    // ------------------------------------------------------------------ press

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            touchX = e.getX();
            touchY = e.getY();
            animatePress(1f);
        }
        else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) animatePress(0f);
        return super.onTouchEvent(e);
    }

    private final ValueAnimator.AnimatorUpdateListener pressUpdate = new ValueAnimator.AnimatorUpdateListener() {
        @Override
        public void onAnimationUpdate(ValueAnimator a) {
            press = (Float) a.getAnimatedValue();
            invalidate();
        }
    };

    private void animatePress(float to) {
        if (pressAnim != null) pressAnim.cancel();
        pressAnim = ValueAnimator.ofFloat(press, to);
        pressAnim.setDuration(to > press ? 90 : 220);
        pressAnim.addUpdateListener(pressUpdate);
        pressAnim.start();
    }
}
