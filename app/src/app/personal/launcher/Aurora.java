package app.personal.launcher;

import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.widget.TextView;

/**
 * Northlight, the finished Aurora look (Dec 2026), for Prism's own screens in dark mode: the
 * painted blue backdrop ({@link AuroraSky}), the Open interface (no boxes, big Michroma titles,
 * Sora text, hairlines between rows), blue frosted glass for raised panels, a soft teal accent for
 * what is active, and the thick teal-blue-violet aurora only on sliders, progress bars, rings and
 * charts. Tabs, buttons, toggles, checks and labels stay plain: no gradient on them.
 */
final class Aurora {
    private Aurora() {}

    // the sleep-stage colours Ev picked: the thick aurora keeps them at full strength
    static final int TEAL = 0xFF5EE9D4, BLUE = 0xFF7AA7FF, VIOLET = 0xFFA78BFA;
    /** The soft teal for what is active or done (tabs, on switches, glyphs). */
    static final int ACCENT = 0xFF8DE3D4;
    /** Dark ink on a teal fill. */
    static final int INK = 0xFF06181D;
    // secondary text is bright enough for 4.5:1 (SUB) and 3.7:1 (MUTE) on the brightest part of the backdrop
    static final int TITLE = 0xFFF6F9FC, TEXT = 0xFFF0F4FA, SUB = 0xFFCDD6E4, MUTE = 0xFFB4C0D1, LABEL = 0xFFE3E9F2;
    /** Hairline between rows (white 8%) and the edge of the blue glass (pale blue 20%). */
    static final int LINE = 0x14FFFFFF, EDGE = 0x33ADCDFC;
    /** Blue frosted glass: the Discovery window's gradient, top-left to bottom-right, at 65%. */
    static final int[] GLASS = {0xA6222D44, 0xA61B243B, 0xA6131A2E, 0xA60E1427};
    static final float[] GLASS_STOPS = {0f, 0.24f, 0.52f, 1f};
    /** Empty part of a slider or progress track (white 12%). */
    static final int TRACK = 0x1FFFFFFF;
    /** Side margin of the Open layout. */
    static final int PAD_DP = 24;

    /** The thick aurora, left to right: teal, blue a little past the middle, violet. */
    static Shader thick(float x0, float x1) {
        return new LinearGradient(x0, 0, Math.max(x0 + 1, x1), 0, new int[]{TEAL, BLUE, VIOLET}, new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP);
    }

    /** The same aurora as a drawable, for a bar that is a view (the reader's progress line). */
    static GradientDrawable thickDrawable(float radiusPx) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{TEAL, BLUE, VIOLET});
        g.setCornerRadius(radiusPx);
        return g;
    }

    private static final Paint GLOW = new Paint(Paint.ANTI_ALIAS_FLAG);

    /**
     * A thick aurora bar: the white-12% track, the filled part in the aurora with a soft blue glow
     * under it. {@code track} is the whole bar; {@code x} is where the value stops.
     */
    static void bar(Context c, Canvas cv, Paint p, RectF track, float x, Shader fill) {
        float h = track.height(), r = h / 2f;
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(TRACK);
        cv.drawRoundRect(track, r, r, p);
        if (x <= track.left + 0.5f) return;
        RectF f = new RectF(track.left, track.top, Math.max(track.left + h, x), track.bottom);
        // glow: the blue of the aurora, blurred, 55%
        GLOW.setColor(Util.withAlpha(BLUE, 0x8C));
        GLOW.setMaskFilter(new BlurMaskFilter(Util.dpf(c, 6f), BlurMaskFilter.Blur.NORMAL));
        cv.drawRoundRect(f, r, r, GLOW);
        p.setColor(0xFFFFFFFF); // opaque, so the shader is not dimmed by the track's alpha
        p.setShader(fill);
        cv.drawRoundRect(f, r, r, p);
        p.setShader(null);
    }

    /** A slider knob: near-white, a violet halo ring and a violet glow. */
    static void knob(Context c, Canvas cv, Paint p, float x, float cy) {
        float r = Util.dpf(c, 9f);
        GLOW.setColor(Util.withAlpha(VIOLET, 0xCC));
        GLOW.setMaskFilter(new BlurMaskFilter(Util.dpf(c, 7f), BlurMaskFilter.Blur.NORMAL));
        cv.drawCircle(x, cy, r, GLOW);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Util.withAlpha(VIOLET, 0x59));
        cv.drawCircle(x, cy, r + Util.dpf(c, 3f), p);
        p.setColor(0xFFF4F1FF);
        cv.drawCircle(x, cy, r, p);
    }

    /** A screen title in the Open style: Michroma capitals, widely spaced; long titles wrap. */
    static TextView title(Context c, String s, float sizeSp) {
        TextView t = Ui.text(c, s.toUpperCase(java.util.Locale.ROOT), sizeSp, TITLE, Fonts.michroma());
        t.setLetterSpacing(0.14f);
        t.setLineSpacing(Util.dpf(c, 4f), 1f);
        return t;
    }

    /** A small label: Michroma capitals, very widely spaced (section names, app-bar titles). */
    static TextView label(Context c, String s) {
        return label(c, s, 10f);
    }

    static TextView label(Context c, String s, float sizeSp) {
        TextView t = Ui.text(c, s.toUpperCase(java.util.Locale.ROOT), sizeSp, LABEL, Fonts.michroma());
        t.setLetterSpacing(0.32f);
        return t;
    }

    /** Puts the Aurora fonts on a screen: Sora for every text that isn't Michroma, now and after each layout. */
    static void fonts(final android.view.View root) {
        Fonts.applySora(root);
        root.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                Fonts.applySora(root);
            }
        });
    }

    /**
     * A raised panel (sheets, Quick Note): Northlight's blue frosted glass, 65% over whatever is
     * behind (which is blurred: see {@link Sheet}), a faint white sheen fading out by 38% from the
     * top and a pale blue edge.
     */
    static android.graphics.drawable.Drawable panel(Context c, float radiusPx, boolean squareBottom) {
        float[] radii = squareBottom ? new float[]{radiusPx, radiusPx, radiusPx, radiusPx, 0, 0, 0, 0}
                : new float[]{radiusPx, radiusPx, radiusPx, radiusPx, radiusPx, radiusPx, radiusPx, radiusPx};
        GradientDrawable body = new GradientDrawable();
        body.setOrientation(GradientDrawable.Orientation.TL_BR);
        body.setColors(GLASS, GLASS_STOPS);
        body.setCornerRadii(radii);
        body.setStroke(Math.max(1, Util.dp(c, 1)), EDGE);
        GradientDrawable sheen = new GradientDrawable();
        sheen.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
        sheen.setColors(new int[]{0x11FFFFFF, 0x00FFFFFF, 0x00FFFFFF}, new float[]{0f, 0.38f, 1f});
        sheen.setCornerRadii(radii);
        return new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{body, sheen});
    }
}
