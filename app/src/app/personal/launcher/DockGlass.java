package app.personal.launcher;

import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * The dock's panel. It can follow the icon look (frosted, chrome, neon rim, holographic edge, HUD
 * brackets, or for the floating looks no panel at all, only a soft band of light under the
 * glyphs), stay the classic smoked glass, or be hidden. A strength setting scales it.
 */
final class DockGlass {
    private DockGlass() {}

    /** Whether Two-tone icons sit in the dock as bare drawings, with no tiles. */
    static boolean bareIcons() {
        int s = LauncherApp.I.prefs.dockStyle();
        return s == Prefs.DOCK_OUTLINE || s == Prefs.DOCK_MATCH;
    }

    /** The dock background for the current settings; null for none. */
    static Drawable make(Context c) {
        Prefs p = LauncherApp.I.prefs;
        int style = p.dockStyle();
        if (style == Prefs.DOCK_HIDDEN) return null;
        float f = Util.clamp(p.dockStrength() / 60f, 0f, 1.67f);
        if (style == Prefs.DOCK_OUTLINE || (style == Prefs.DOCK_MATCH && IconStore.twoTone())) return Glass.dock(c, f);
        float stroke = Util.dpf(c, 0.8f), rad = Util.dpf(c, 32f);
        if (style == Prefs.DOCK_PANEL || (style == Prefs.DOCK_MATCH && p.glassLook() == IconStore.LOOK_DUSKFALL && IconStore.layered())) {
            // Duskfall: a raised navigation surface, 14dp corners, #0A0E18 (nothing is blurred behind
            // it on Home); the strength setting still scales it
            return new GlassDrawable(a(Aurora.GLASS_SOLID, f), a(Aurora.EDGE, f), Util.dpf(c, 1f), Util.dpf(c, Aurora.R_NAV))
                    .moonglass().frosted();
        }
        int look = style == Prefs.DOCK_CLASSIC || !IconStore.layered() ? IconStore.LOOK_SMOKED : p.glassLook();
        switch (look) {
            case IconStore.LOOK_NEON:
            case IconStore.LOOK_CHROME:
            case IconStore.LOOK_FLOAT_GLASS:
            case IconStore.LOOK_SKYGLASS:
                return new Look(c, look, f);
            default:
                return new GlassDrawable(a(0x40101622, f), a(0x38FFFFFF, f), stroke, rad);
        }
    }

    /** The colour with its alpha scaled. */
    static int a(int color, float f) {
        return Util.withAlpha(color, Math.min(255, Math.round((color >>> 24) * f)));
    }

    /** The looks that need their own drawing. */
    private static final class Look extends Drawable {
        private final int look;
        private final float f, rad, dp;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private int forW = -1, forH = -1;

        Look(Context c, int look, float f) {
            this.look = look;
            this.f = f;
            dp = Util.dpf(c, 1f);
            rad = dp * 32f;
            rim.setStyle(Paint.Style.STROKE);
            glow.setStyle(Paint.Style.STROKE);
        }

        private void shaders(int w, int h) {
            if (w == forW && h == forH) return;
            forW = w;
            forH = h;
            int s = Tint.start(), e = Tint.end();
            fill.setShader(null);
            rim.setShader(null);
            glow.setShader(null);
            glow.setMaskFilter(null);
            switch (look) {
                case IconStore.LOOK_NEON:
                    fill.setColor(a(0x38060A12, f));
                    rim.setStrokeWidth(dp * 1.6f);
                    rim.setColor(0xFF000000);
                    rim.setShader(new LinearGradient(0, 0, w, 0, a(s | 0xFF000000, f * 0.6f), a(e | 0xFF000000, f * 0.6f), Shader.TileMode.CLAMP));
                    glow.setStrokeWidth(dp * 6f);
                    glow.setColor(0xFF000000);
                    glow.setShader(new LinearGradient(0, 0, w, 0, a(s | 0xFF000000, f * 0.28f), a(e | 0xFF000000, f * 0.28f), Shader.TileMode.CLAMP));
                    glow.setMaskFilter(new BlurMaskFilter(dp * 6f, BlurMaskFilter.Blur.NORMAL));
                    break;
                case IconStore.LOOK_CHROME:
                    fill.setColor(0xFF000000);
                    fill.setShader(new LinearGradient(0, 0, 0, h,
                            new int[]{a(0x4CFFFFFF, f), a(0x14FFFFFF, f), a(0x2EC8D2E6, f), a(0x0EFFFFFF, f)},
                            new float[]{0f, 0.45f, 0.55f, 1f}, Shader.TileMode.CLAMP));
                    rim.setStrokeWidth(dp * 1.1f);
                    rim.setColor(0xFF000000);
                    rim.setShader(new LinearGradient(0, 0, 0, h, a(0xD0FFFFFF, f), a(0x30FFFFFF, f), Shader.TileMode.CLAMP));
                    break;
                default: {
                    // floating looks: no panel, a soft band of light the glyphs hover over
                    int tint = Util.mix(0xFFFFFFFF, s, 0.35f);
                    RadialGradient g = new RadialGradient(0, 0, 1f,
                            new int[]{a(Util.withAlpha(tint, 0x40), f), a(Util.withAlpha(tint, 0x14), f), 0}, new float[]{0f, 0.55f, 1f},
                            Shader.TileMode.CLAMP);
                    Matrix m = new Matrix();
                    m.setScale(w * 0.55f, h * 0.42f);
                    m.postTranslate(w / 2f, h * 0.62f);
                    g.setLocalMatrix(m);
                    fill.setColor(0xFF000000);
                    fill.setShader(g);
                    rim.setStrokeWidth(dp);
                    rim.setColor(0xFF000000);
                    rim.setShader(new LinearGradient(0, 0, w, 0, new int[]{0, a(0x8CFFFFFF, f), a(Util.withAlpha(tint, 0xB0), f), a(0x8CFFFFFF, f), 0},
                            null, Shader.TileMode.CLAMP));
                    break;
                }
            }
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            c.save();
            c.translate(b.left, b.top);
            int w = b.width(), h = b.height();
            shaders(w, h);
            if (IconStore.glassGlyphLook(look)) {
                c.drawRect(0, 0, w, h, fill);
                float y = h * 0.86f;
                c.drawLine(w * 0.06f, y, w * 0.94f, y, rim);
                c.restore();
                return;
            }
            float half = rim.getStrokeWidth() / 2f;
            r.set(half, half, w - half, h - half);
            float rr = Math.min(rad, Math.min(r.width(), r.height()) / 2f);
            c.drawRoundRect(r, rr, rr, fill);
            if (look == IconStore.LOOK_NEON) c.drawRoundRect(r, rr, rr, glow);
            c.drawRoundRect(r, rr, rr, rim);
            c.restore();
        }

        @Override
        public void getOutline(android.graphics.Outline o) {
            // no shadow: glass casts none, and the floating looks have no panel
            o.setEmpty();
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
