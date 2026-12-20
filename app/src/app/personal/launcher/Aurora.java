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
 * Moonglass (Dec 2026, replaces Skyglass), Ev's look for all his apps, on Prism's own screens: a
 * night sky with a faint palette glow, stars, orbit rings and passing comets ({@link AuroraSky}),
 * everything on Frosted Satin glass (22dp corners, a 21% white edge, a brighter line along the top
 * and the inner line 6dp inside), Bai Jamjuree for all text, and one light, the palette gradient
 * (first colour to third, always left to right), used once or twice a screen: the screen headline,
 * the main action, progress and the current choice. Three palettes: Selenite (the default),
 * Moonstone and Holo; {@link #use(int)} switches them. Motion and the three effects (shimmer,
 * spark, glare) are in {@link Moon}.
 * The class keeps its old name so every screen that used the earlier tokens follows.
 */
final class Aurora {
    private Aurora() {}

    // ------------------------------------------------------------------ palettes

    /** Palette names, by Prefs.PAL_*: what the Theme setting offers, and nothing else. */
    static final String[] PALETTES = {"Selenite", "Moonstone", "Holo"};

    // per palette: accent 1, 2, 3, soft accent text, muted text, ink, sky top, sky, glow 1, glow 2, panel rgb, star rgb
    private static final int[][] P = {
        // Selenite (default): mint and pink cooled toward silver and periwinkle
        {0xFFBDF5EE, 0xFFB4C0FF, 0xFFE3C2F2, 0xFFD6F6F2, 0xFFC6CDE0, 0xFF0B0E1C, 0xFF0A0D16, 0xFF06070D,
                0x1F8CE6EB, 0x1ADCB4FF, 0x0E1220, 0xE8EEFF},
        // Moonstone: silver-white, periwinkle and soft violet
        {0xFFD8E8FF, 0xFFA9C4FF, 0xFFC9B8FF, 0xFFDCE7FF, 0xFFC3CCE0, 0xFF0A1020, 0xFF0A0E18, 0xFF05070D,
                0x2196BEFF, 0x17D2C8FF, 0x0C1222, 0xE1EBFF},
        // Holo: mint, lilac and pink pearl
        {0xFF9FFFE6, 0xFFC3B5FF, 0xFFFFC2E6, 0xFFCFFFF2, 0xFFC9CDE0, 0xFF0D0B18, 0xFF0B0C14, 0xFF07080D,
                0x1C78FFDC, 0x1CFF96DC, 0x10121E, 0xF0F0FF},
    };

    private static int palette = -1;

    /** The palette gradient's three colours, first to third. */
    static int A1, A2, A3;
    /** Soft accent: secondary links, glyphs, a source name, the kicker over a card. */
    static int ACCENT;
    /** Dark ink on a palette fill. */
    static int INK;
    /** Soft blue-grey for secondary text (4.5:1 or better on the glass). */
    static int SUB, MUTE, LABEL;
    /** The backdrop: sky top and sky, the glow top left and bottom right, and the stars. */
    static int SKY_TOP, SKY, GLOW_1, GLOW_2, STAR_RGB;
    /** The glass body, top to bottom (Frosted Satin), and the sheet's denser glass. */
    static int GLASS_TOP, GLASS_BOTTOM, SHEET_FILL;

    static {
        use(0);
    }

    /** Switches to a palette (Prefs.PAL_*). Screens built after this take its colours. */
    static synchronized void use(int pal) {
        pal = Math.max(0, Math.min(P.length - 1, pal));
        if (pal == palette) return;
        palette = pal;
        int[] v = P[pal];
        A1 = v[0];
        A2 = v[1];
        A3 = v[2];
        ACCENT = v[3];
        SUB = MUTE = LABEL = v[4];
        INK = v[5];
        SKY_TOP = v[6];
        SKY = v[7];
        GLOW_1 = v[8];
        GLOW_2 = v[9];
        GLASS_TOP = 0x8C000000 | v[10];
        GLASS_BOTTOM = 0xA8000000 | v[10];
        SHEET_FILL = 0xD9000000 | v[10];
        STAR_RGB = v[11];
    }

    /** The palette in use (Prefs.PAL_*). */
    static int palette() {
        return palette;
    }

    // ------------------------------------------------------------------ fixed tokens

    /** White for content and headlines. */
    static final int TITLE = 0xFFFFFFFF, TEXT = 0xFFFFFFFF;
    /** Status colours, for status only: good, close, behind. */
    static final int OK = 0xFF9FFFE6, NEAR = 0xFFC3D4FF, LOW = 0xFFFFB0C8;
    /** Hairline between rows (white 12%), the glass edge (white 21%), the line inside the top (white 20%), the inner line (white 10%). */
    static final int LINE = 0x1FFFFFFF, EDGE = 0x36FFFFFF, TOPLINE = 0x33FFFFFF, INNER = 0x1AFFFFFF;
    /** Glass where nothing can be blurred behind it. */
    static final int GLASS_SOLID = 0xFF111522;
    /** Empty part of a slider or progress track (white 14%). */
    static final int TRACK = 0x24FFFFFF;
    /** Side gutter, and the space between cards. */
    static final int PAD_DP = 16, GAP_DP = 18;
    /** Corners: cards and fields, the nav bar, sheet tops; the inner line sits this far inside. */
    static final float R_CARD = 22f, R_NAV = 40f, R_SHEET = 34f, INNER_DP = 6f;

    // ------------------------------------------------------------------ the palette gradient

    static int[] colors() {
        return new int[]{A1, A2, A3};
    }

    /** The palette gradient, left to right across [x0, x1]. */
    static Shader thick(float x0, float x1) {
        return new LinearGradient(x0, 0, Math.max(x0 + 1, x1), 0, colors(), new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP);
    }

    /** The palette gradient as a plain drawable, for a bar that is a view (the reader's progress line). */
    static GradientDrawable thickDrawable(float radiusPx) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, colors());
        g.setCornerRadius(radiusPx);
        return g;
    }

    /** The main button's palette fill, with Moonglass's shimmer crossing it. */
    static Drawable fill(float radiusPx) {
        return new Moon.Shimmer(radiusPx);
    }

    /**
     * The same palette fill held still: a chosen chip, a progress line, anything that isn't the one
     * main action. (A shimmer on every chosen chip kept the whole screen redrawing all the time.)
     */
    static Drawable stillFill(float radiusPx) {
        return thickDrawable(radiusPx);
    }

    /**
     * A slider or progress bar: the white-14% track, the filled part in the palette gradient. No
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

    /** A slider thumb: a white 26dp disc in a 6dp white-18% halo, with a soft shadow. */
    static void knob(Context c, Canvas cv, Paint p, float x, float cy) {
        float r = Util.dpf(c, 13f);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x2EFFFFFF);
        cv.drawCircle(x, cy, r + Util.dpf(c, 6f), p);
        p.setColor(0xFFFFFFFF);
        p.setShadowLayer(Util.dpf(c, 6f), 0, Util.dpf(c, 2f), 0x66000000);
        cv.drawCircle(x, cy, r, p);
        p.clearShadowLayer();
    }

    // ------------------------------------------------------------------ type

    /** The screen headline: Bai Jamjuree 600, 30sp, title case, in the palette gradient. */
    static TextView title(Context c, String s, float sizeSp) {
        TextView t = Ui.text(c, s, sizeSp <= 0 ? 30.6f : sizeSp, TITLE, Fonts.bai(600));
        t.setLetterSpacing(0f);
        t.setLineSpacing(Util.dpf(c, 2f), 1f);
        auroraText(t);
        return t;
    }

    /** Paints a text view's letters in the palette gradient, across the width of its longest line. */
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
                t.getPaint().setShader(new LinearGradient(x0, 0, x0 + Math.max(1f, w), 0, colors(),
                        new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
                t.invalidate();
            }
        });
    }

    /** A kicker: Bai Jamjuree 600, 11sp capitals, spaced 0.16em, soft blue-grey. */
    static TextView label(Context c, String s) {
        return label(c, s, 11f);
    }

    static TextView label(Context c, String s, float sizeSp) {
        TextView t = Ui.text(c, s.toUpperCase(java.util.Locale.ROOT), sizeSp, LABEL, Fonts.bai(600));
        t.setLetterSpacing(0.16f);
        return t;
    }

    /** A card title or section head: Bai Jamjuree 600, 19sp, white. */
    static TextView heading(Context c, String s) {
        return Ui.text(c, s, 19.4f, TITLE, Fonts.bai(600));
    }

    /** Puts Bai Jamjuree on every text of a screen, now and after each layout (the reader's serif choice stays). */
    static void fonts(final View root) {
        Fonts.applyBody(root);
        root.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                Fonts.applyBody(root);
            }
        });
    }

    // ------------------------------------------------------------------ glass

    /**
     * Frosted Satin glass for a card: the body (panel colour at 55% to 66%, top to bottom), a white
     * sheen 13% fading to 3% at 150 degrees, a 21% white edge, a 20% line inside the top, the inner
     * line (white 10%, 6dp inside), and the glare that crosses it every 8 seconds.
     */
    static Drawable glass(Context c, float radiusDp) {
        return glassOf(c, Util.dpf(c, radiusDp), GLASS_TOP, GLASS_BOTTOM, 0x21FFFFFF, 0x08FFFFFF, false, true, true);
    }

    /** The same glass without the glare (a field, or glass that sits on Home). */
    static Drawable stillGlass(Context c, float radiusDp) {
        return glassOf(c, Util.dpf(c, radiusDp), GLASS_TOP, GLASS_BOTTOM, 0x21FFFFFF, 0x08FFFFFF, false, true, false);
    }

    /** A raised panel (sheets, Quick Note, menus): the sheet glass, denser (white 18% to 6% over the panel at 85%), no glare. */
    static Drawable panel(Context c, float radiusPx, boolean squareBottom) {
        return glassOf(c, radiusPx, SHEET_FILL, SHEET_FILL, 0x2EFFFFFF, 0x0FFFFFFF, squareBottom, !squareBottom, false);
    }

    private static Drawable glassOf(Context c, float rpx, int fillTop, int fillBottom, int sheenTop, int sheenEnd,
            boolean squareBottom, boolean inner, boolean glare) {
        float[] radii = squareBottom ? new float[]{rpx, rpx, rpx, rpx, 0, 0, 0, 0}
                : new float[]{rpx, rpx, rpx, rpx, rpx, rpx, rpx, rpx};
        GradientDrawable body = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{fillTop, fillBottom});
        body.setCornerRadii(radii);
        GradientDrawable sheen = new GradientDrawable();
        sheen.setOrientation(GradientDrawable.Orientation.TL_BR);
        sheen.setColors(new int[]{sheenTop, sheenEnd, sheenEnd}, new float[]{0f, 0.5f, 1f});
        sheen.setCornerRadii(radii);
        sheen.setStroke(Math.max(1, Util.dp(c, 1)), EDGE);
        GradientDrawable top = new GradientDrawable();
        top.setColor(TOPLINE);
        java.util.ArrayList<Drawable> layers = new java.util.ArrayList<Drawable>();
        layers.add(body);
        layers.add(sheen);
        layers.add(top);
        int inset = Util.dp(c, INNER_DP);
        if (inner) {
            GradientDrawable in = new GradientDrawable();
            in.setColor(0);
            float ir = Math.max(Util.dpf(c, 4f), rpx - inset);
            in.setCornerRadius(ir);
            in.setStroke(Math.max(1, Util.dp(c, 1)), INNER);
            layers.add(in);
        }
        if (glare) layers.add(new Moon.Glare(rpx));
        LayerDrawable ld = new LayerDrawable(layers.toArray(new Drawable[0]));
        int one = Math.max(1, Util.dp(c, 1));
        int topInset = Math.round(rpx);
        ld.setLayerGravity(2, Gravity.TOP | Gravity.FILL_HORIZONTAL);
        ld.setLayerHeight(2, one);
        ld.setLayerInset(2, topInset, one, topInset, 0);
        if (inner) ld.setLayerInset(3, inset, inset, inset, inset);
        return ld;
    }

    /** A pill chip, off: white 6% with a white 30% edge. */
    static Drawable chipOff(Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x0FFFFFFF);
        g.setCornerRadius(Util.dpf(c, 999f));
        g.setStroke(Math.max(1, Util.dp(c, 1)), 0x4DFFFFFF);
        return g;
    }

    /** A second action: white 6% with a white 60% edge, a full pill. */
    static Drawable glassButton(Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x0FFFFFFF);
        g.setCornerRadius(Util.dpf(c, 999f));
        g.setStroke(Math.max(1, Util.dp(c, 1)), 0x99FFFFFF);
        return g;
    }

    /** A glass circle behind a header icon button. */
    static Drawable circle(Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColors(new int[]{0x21FFFFFF, 0x08FFFFFF});
        g.setOrientation(GradientDrawable.Orientation.TL_BR);
        g.setStroke(Math.max(1, Util.dp(c, 1)), EDGE);
        return g;
    }
}
