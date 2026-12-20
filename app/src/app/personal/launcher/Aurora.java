package app.personal.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

/**
 * Skyglass (Dec 2026), Ev's look for all his apps, on Prism's own screens: a dark sky with a faint
 * blue and violet glow ({@link AuroraSky}), everything on the same frosted glass (14dp corners, a
 * 26% white edge and a brighter line along the top), Sora for headlines and numbers, Inter for the
 * rest, and one light, the aurora (mint, blue, violet, always left to right), used once or twice a
 * screen: the screen headline, the main action, progress and the current choice.
 * The class keeps its old name so every screen that used the Northlight tokens follows.
 */
final class Aurora {
    private Aurora() {}

    // the aurora: mint, blue, violet
    static final int MINT = 0xFF35E0A6, BLUE = 0xFF6FA8FF, VIOLET = 0xFFA98BFF;
    static final int TEAL = MINT;
    /** Soft mint: secondary links, glyphs, a source name, the kicker over a card. */
    static final int ACCENT = 0xFF9FE8D2;
    /** Dark ink on an aurora fill. */
    static final int INK = 0xFF04101F;
    /** White for content, soft blue-grey for secondary text (4.5:1 or better on the glass). */
    static final int TITLE = 0xFFFFFFFF, TEXT = 0xFFFFFFFF, SUB = 0xFFC6CFE6, MUTE = 0xFFB4BED8, LABEL = 0xFFC6CFE6;
    /** Status colours, for status only: good, close, behind. */
    static final int OK = 0xFF7FEBC6, NEAR = 0xFF9CC3FF, LOW = 0xFFFFA9C4;
    /** Hairline between rows (white 12%), the glass edge (white 26%) and the light along its top (white 24%). */
    static final int LINE = 0x1FFFFFFF, EDGE = 0x42FFFFFF, TOPLINE = 0x3DFFFFFF;
    /** The glass body (Native Android value from the standard), and the sheet's denser glass. */
    static final int GLASS_FILL = 0x6B080E28, SHEET_FILL = 0xD80C1230;
    /** Glass where nothing can be blurred behind it. */
    static final int GLASS_SOLID = 0xFF131A33;
    /** Empty part of a slider or progress track (white 14%). */
    static final int TRACK = 0x24FFFFFF;
    /** Kept for screens that still ask for the old four-stop panel gradient. */
    static final int[] GLASS = {0xA6131A33, 0xA6131A33};
    static final float[] GLASS_STOPS = {0f, 1f};
    /** Side gutter. */
    static final int PAD_DP = 16;
    /** Corners: cards and fields, nav bars, sheet tops. */
    static final float R_CARD = 14f, R_NAV = 34f, R_SHEET = 28f;

    /** The aurora, left to right across [x0, x1]. */
    static Shader thick(float x0, float x1) {
        return new LinearGradient(x0, 0, Math.max(x0 + 1, x1), 0, new int[]{MINT, BLUE, VIOLET}, new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP);
    }

    /** The aurora as a drawable, for a bar that is a view (the reader's progress line). */
    static GradientDrawable thickDrawable(float radiusPx) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{MINT, BLUE, VIOLET});
        g.setCornerRadius(radiusPx);
        return g;
    }

    /** The aurora as a pill fill (main button, chosen chip, switch that is on). */
    static GradientDrawable fill(float radiusPx) {
        return thickDrawable(radiusPx);
    }

    /**
     * A slider or progress bar: the white-14% track, the filled part in the aurora. No glow: the
     * standard rules out glowing bars. {@code track} is the whole bar; {@code x} is where the value stops.
     */
    static void bar(Context c, Canvas cv, Paint p, RectF track, float x, Shader fill) {
        float h = track.height(), r = h / 2f;
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.clearShadowLayer();
        p.setColor(TRACK);
        cv.drawRoundRect(track, r, r, p);
        if (x <= track.left + 0.5f) return;
        RectF f = new RectF(track.left, track.top, Math.max(track.left + h, x), track.bottom);
        p.setColor(0xFFFFFFFF); // opaque, so the shader is not dimmed by the track's alpha
        p.setShader(fill);
        cv.drawRoundRect(f, r, r, p);
        p.setShader(null);
    }

    /** A slider thumb: a white 26dp disc in a 6dp white-18% halo, with a soft shadow. */
    static void knob(Context c, Canvas cv, Paint p, float x, float cy) {
        float r = Util.dpf(c, 13f);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x2EFFFFFF);
        cv.drawCircle(x, cy, r + Util.dpf(c, 6f), p);
        p.setColor(0xFFFFFFFF);
        p.setShadowLayer(Util.dpf(c, 6f), 0, Util.dpf(c, 2f), 0x80000000);
        cv.drawCircle(x, cy, r, p);
        p.clearShadowLayer();
    }

    /** The screen headline: Sora 700, title case, in aurora text. */
    static TextView title(Context c, String s, float sizeSp) {
        TextView t = Ui.text(c, s, sizeSp <= 0 ? 30f : sizeSp, TITLE, Fonts.sora(700));
        t.setLetterSpacing(-0.01f);
        t.setLineSpacing(Util.dpf(c, 2f), 1f);
        auroraText(t);
        return t;
    }

    /** Paints a text view's letters in the aurora, across the width of its longest line. */
    static void auroraText(final TextView t) {
        t.setTextColor(0xFFFFFFFF);
        t.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            private float lastW = -1;

            @Override
            public void onLayoutChange(View v, int l, int tp, int r, int b, int ol, int ot, int or, int ob) {
                android.text.Layout lay = t.getLayout();
                float w = 0;
                if (lay != null) for (int i = 0; i < lay.getLineCount(); i++) w = Math.max(w, lay.getLineWidth(i));
                if (w <= 0) w = t.getPaint().measureText(String.valueOf(t.getText()));
                if (Math.abs(w - lastW) < 0.5f) return;
                lastW = w;
                float x0 = t.getTotalPaddingLeft();
                t.getPaint().setShader(new LinearGradient(x0, 0, x0 + Math.max(1f, w), 0, new int[]{MINT, BLUE, VIOLET},
                        new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
                t.invalidate();
            }
        });
    }

    /** A kicker: Inter 600, 11sp capitals, spaced 0.16em, soft blue-grey. */
    static TextView label(Context c, String s) {
        return label(c, s, 11f);
    }

    static TextView label(Context c, String s, float sizeSp) {
        TextView t = Ui.text(c, s.toUpperCase(java.util.Locale.ROOT), sizeSp, LABEL, Fonts.inter(600));
        t.setLetterSpacing(0.16f);
        return t;
    }

    /** A card title or section head: Sora 600, 19sp, white. */
    static TextView heading(Context c, String s) {
        return Ui.text(c, s, 19f, TITLE, Fonts.sora(600));
    }

    /** Puts the Skyglass fonts on a screen: Inter for every text that isn't Sora, now and after each layout. */
    static void fonts(final View root) {
        Fonts.applyBody(root);
        root.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                Fonts.applyBody(root);
            }
        });
    }

    /** The glass: body, a white sheen 14% fading to 3% at 150 degrees, a 26% edge and a 24% line along the top. */
    static Drawable glass(Context c, float radiusDp) {
        return glassOf(c, Util.dpf(c, radiusDp), GLASS_FILL, 0x24FFFFFF, 0x08FFFFFF, false);
    }

    /** A raised panel (sheets, Quick Note, menus): the sheet glass, denser (white 18% to 6% over deep blue at 72%). */
    static Drawable panel(Context c, float radiusPx, boolean squareBottom) {
        return glassOf(c, radiusPx, SHEET_FILL, 0x2EFFFFFF, 0x0FFFFFFF, squareBottom);
    }

    private static Drawable glassOf(Context c, float rpx, int fill, int sheenTop, int sheenEnd, boolean squareBottom) {
        float[] radii = squareBottom ? new float[]{rpx, rpx, rpx, rpx, 0, 0, 0, 0}
                : new float[]{rpx, rpx, rpx, rpx, rpx, rpx, rpx, rpx};
        GradientDrawable body = new GradientDrawable();
        body.setColor(fill);
        body.setCornerRadii(radii);
        GradientDrawable sheen = new GradientDrawable();
        sheen.setOrientation(GradientDrawable.Orientation.TL_BR);
        sheen.setColors(new int[]{sheenTop, sheenEnd, sheenEnd}, new float[]{0f, 0.5f, 1f});
        sheen.setCornerRadii(radii);
        sheen.setStroke(Math.max(1, Util.dp(c, 1)), EDGE);
        GradientDrawable top = new GradientDrawable();
        top.setColor(TOPLINE);
        LayerDrawable ld = new LayerDrawable(new Drawable[]{body, sheen, top});
        int one = Math.max(1, Util.dp(c, 1));
        int inset = Math.round(rpx);
        ld.setLayerGravity(2, Gravity.TOP | Gravity.FILL_HORIZONTAL);
        ld.setLayerHeight(2, one);
        ld.setLayerInset(2, inset, one, inset, 0);
        return ld;
    }

    /** A pill outline chip, off: white 6% with a white 30% edge. */
    static Drawable chipOff(Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x0FFFFFFF);
        g.setCornerRadius(Util.dpf(c, 999f));
        g.setStroke(Math.max(1, Util.dp(c, 1)), 0x4DFFFFFF);
        return g;
    }

    /** A 44dp glass circle behind a header icon button. */
    static Drawable circle(Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColors(new int[]{0x24FFFFFF, 0x08FFFFFF});
        g.setOrientation(GradientDrawable.Orientation.TL_BR);
        g.setStroke(Math.max(1, Util.dp(c, 1)), EDGE);
        return g;
    }
}
