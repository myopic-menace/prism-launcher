package app.personal.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.TextView;

/**
 * Duskfall 2.0 (Dec 2026), Ev's look for all his apps, on Prism's own screens:
 * one dark palette over a quiet vertical backdrop ({@link AuroraSky}), raised surfaces with soft
 * diagonal light and a shadow stack ({@link Raised}), Jost for all text, and one light, the
 * horizontal gradient #BAF8F0 to #B4C0FF (55%) to #E4C0F4, kept for primary actions, key numbers,
 * active markers and data. No palettes, no theme picker, no stars or moving glows. Motion is in
 * {@link Moon}. The class keeps its old name so every screen that used the earlier tokens follows.
 */
final class Aurora {
    private Aurora() {}

    // ------------------------------------------------------------------ palette (one)

    /** Duskfall has a single palette; kept so older callers still compile. */
    static final String[] PALETTES = {"Duskfall"};

    /** The gradient's three colours, first to third. */
    static final int A1 = 0xFFBAF8F0, A2 = 0xFFB4C0FF, A3 = 0xFFE4C0F4;
    /** Soft accent (#D6F6F2): secondary links, glyph accents, a source name. */
    static final int ACCENT = 0xFFD6F6F2;
    /** Dark ink on the gradient. */
    static final int INK = 0xFF060A14;
    /** Secondary text (#AEB6CC). */
    static final int SUB = 0xFFAEB6CC, MUTE = 0xFFAEB6CC, LABEL = 0xFFAEB6CC;
    /** The backdrop: top, middle (at 55%) and bottom. */
    static final int SKY_TOP = 0xFF04091A, SKY_MID = 0xFF141F38, SKY = 0xFF000103;
    /** Raised surface fill over the backdrop (#050810 at 38%), and the sheet's denser fill. */
    static final int GLASS_TOP = Raised.FILL, GLASS_BOTTOM = Raised.FILL, SHEET_FILL = 0xF5090D19;
    /** Kept for older callers: Duskfall has no glows or stars. */
    static final int GLOW_1 = 0, GLOW_2 = 0, STAR_RGB = 0xFFFFFF;

    /** Switching palettes is gone (Duskfall has one); kept as a no-op for older callers. */
    static void use(int pal) {
    }

    static int palette() {
        return 0;
    }

    // ------------------------------------------------------------------ fixed tokens

    /** Content and headlines (#F4F6FA). */
    static final int TITLE = 0xFFF4F6FA, TEXT = 0xFFF4F6FA;
    /** Status colours, for status only and always with text or shape: good, close, behind or error. */
    static final int OK = 0xFF9FFFE6, NEAR = 0xFFC3D4FF, LOW = 0xFFFFB0C8;
    /** Hairline between rows (white 10%); a faint edge for small controls (white 12.5%). */
    static final int LINE = 0x1AFFFFFF, EDGE = 0x20FFFFFF, TOPLINE = 0x00FFFFFF, INNER = 0x00FFFFFF;
    /** A surface where nothing can be blurred behind it (#0A0E18). */
    static final int GLASS_SOLID = Raised.SOLID;
    /** The empty part of a slider, progress bar or off switch (white 16%). */
    static final int TRACK = 0x29FFFFFF;
    /** Screen gutters, and the padding and gap of cards. */
    static final int PAD_DP = 20, GAP_DP = 20;
    /** Corners: cards, bars and sheet tops 22dp, buttons, fields, chips and tiles 12dp, reading pages 14dp (they keep their 1.1 look), checkboxes 7dp. */
    static final float R_CARD = 22f, R_NAV = 22f, R_READ = 14f, R_SHEET = 22f, R_BTN = 12f, R_CHECK = 7f, INNER_DP = 6f;
    /** Button and list row heights. */
    static final int BTN_DP = 54, ROW_DP = 58;

    // ------------------------------------------------------------------ the gradient

    static int[] colors() {
        return new int[]{A1, A2, A3};
    }

    private static final float[] STOPS = {0f, 0.55f, 1f};

    /** The gradient, left to right across [x0, x1]. */
    static Shader thick(float x0, float x1) {
        return new LinearGradient(x0, 0, Math.max(x0 + 1, x1), 0, colors(), STOPS, Shader.TileMode.CLAMP);
    }

    /** The gradient as a plain drawable (a bar that is a view, a primary button). */
    static GradientDrawable thickDrawable(float radiusPx) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, colors());
        g.setCornerRadius(radiusPx);
        return g;
    }

    /** The primary action's gradient fill, with its soft accent shadow (Duskfall allows only that one). */
    static Drawable fill(float radiusPx) {
        return new Moon.Shimmer(radiusPx);
    }

    /** The same gradient with no shadow: a chosen chip, a progress line, an active marker. */
    static Drawable stillFill(float radiusPx) {
        return thickDrawable(radiusPx);
    }

    /**
     * A slider or progress bar: the white-16% track, and the gradient only before the value. No
     * glow. {@code track} is the whole bar; {@code x} is where the value stops.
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

    /** The original slider thumb: a white 24dp disc with a soft shadow. */
    static void knob(Context c, Canvas cv, Paint p, float x, float cy) {
        float r = Util.dpf(c, 12f);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setShadowLayer(Util.dpf(c, 6f), 0, Util.dpf(c, 2f), 0x80000000);
        cv.drawCircle(x, cy, r, p);
        p.clearShadowLayer();
    }

    // ------------------------------------------------------------------ type

    /** A page title: Jost 400, 22sp, capitals with 0.16em tracking, in the content colour. */
    static TextView title(Context c, String s, float sizeSp) {
        TextView t = Ui.text(c, s.toUpperCase(java.util.Locale.getDefault()), 22f, TITLE, Fonts.jost(400));
        t.setLetterSpacing(0.16f);
        t.setLineSpacing(Util.dpf(c, 2f), 1f);
        return t;
    }

    /** Paints a text view's letters in the gradient, across the width of its longest line (key numbers, the clock). */
    static void auroraText(final TextView t) {
        t.setTextColor(0xFFFFFFFF);
        t.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            private float lastW = -1;

            @Override
            public void onLayoutChange(View v, int l, int tp, int r, int b, int ol, int ot, int or, int ob) {
                android.text.Layout lay = t.getLayout();
                float w = 0, left = Float.MAX_VALUE;
                if (lay != null) {
                    for (int i = 0; i < lay.getLineCount(); i++) {
                        w = Math.max(w, lay.getLineWidth(i));
                        left = Math.min(left, lay.getLineLeft(i));
                    }
                }
                if (w <= 0) w = t.getPaint().measureText(String.valueOf(t.getText()));
                if (left == Float.MAX_VALUE) left = 0;
                if (Math.abs(w - lastW) < 0.5f) return;
                lastW = w;
                float x0 = left;
                t.getPaint().setShader(new LinearGradient(x0, 0, x0 + Math.max(1f, w), 0, colors(), STOPS,
                        Shader.TileMode.CLAMP));
                t.invalidate();
            }
        });
    }

    /** A label: Jost 500, 11sp capitals, tracked 0.16em, secondary colour. */
    static TextView label(Context c, String s) {
        return label(c, s, 11f);
    }

    static TextView label(Context c, String s, float sizeSp) {
        TextView t = Ui.text(c, s.toUpperCase(java.util.Locale.getDefault()), sizeSp, LABEL, Fonts.jost(500));
        t.setLetterSpacing(0.16f);
        return t;
    }

    /** A card heading: Jost 500, 14.5sp capitals, tracked 0.16em, content colour. */
    static TextView heading(Context c, String s) {
        TextView t = Ui.text(c, s.toUpperCase(java.util.Locale.getDefault()), 14.5f, TITLE, Fonts.jost(500));
        t.setLetterSpacing(0.16f);
        return t;
    }

    /** Puts Jost on every text of a screen, now and after each layout (the reader's serif choice stays). */
    static void fonts(final View root) {
        Fonts.applyBody(root);
        root.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                Fonts.applyBody(root);
            }
        });
    }

    // ------------------------------------------------------------------ surfaces

    /** A raised card on Prism's own screens (see {@link Raised}). */
    static Drawable glass(Context c, float radiusDp) {
        return Raised.card(c, radiusDp);
    }

    /** The same: Duskfall has no glare, so every raised surface is still. */
    static Drawable stillGlass(Context c, float radiusDp) {
        return Raised.card(c, radiusDp);
    }

    /** A sheet, menu or Quick Note panel: the raised surface with the sheet's denser fill. */
    static Drawable panel(Context c, float radiusPx, boolean squareBottom) {
        Raised r = new Raised(radiusPx, SHEET_FILL, c.getResources().getDisplayMetrics().density);
        return squareBottom ? r.squareBottom() : r;
    }

    /** A chip, off: a quiet white-6% fill, 12dp corners, no outline. */
    static Drawable chipOff(Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x0FFFFFFF);
        g.setCornerRadius(Util.dpf(c, R_BTN));
        return g;
    }

    /** A second action: a raised button, 12dp corners. */
    static Drawable glassButton(Context c) {
        return Raised.card(c, R_BTN);
    }

    /** A round icon button's surface (raised, a full circle). */
    static Drawable circle(Context c) {
        return Raised.card(c, 999f);
    }
}
