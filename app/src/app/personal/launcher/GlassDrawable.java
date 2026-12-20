package app.personal.launcher;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * A rounded glass panel (dock, search pill, cards). With tilt-reactive glass on, a soft light
 * and a glint along the rim slide across it as the phone moves.
 */
final class GlassDrawable extends Drawable {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint spot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float radius, strokeW;
    private final RectF r = new RectF();
    private final Matrix m = new Matrix();
    private int shaderW = -1, shaderH = -1;
    private boolean frost, squareBottom;
    private final int strokeColor;
    private int edgeH = -1;
    private final Paint haze = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grain = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int hazeH = -1;
    private static Bitmap noise;

    /**
     * Frosted look: a denser body, a soft milky haze fading down from the top edge, a fine grain
     * and a light inner edge, so the panel reads as sandblasted glass instead of clear tint.
     */
    GlassDrawable frosted() {
        frost = true;
        // only frosted glass carries the moving light, so only it is redrawn as the phone tilts
        // (every glass panel used to be, even the still ones in lists)
        Tilt.I.watch(this);
        if (noise == null) noise = makeNoise();
        grain.setShader(new BitmapShader(noise, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        return this;
    }

    private boolean moon;
    private int fillBottom;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int sheenH = -1, sheenW = -1;
    private final RectF ir = new RectF();
    private float innerInset;

    /**
     * Moonglass glass (Frosted Satin): the body fades from {@code fillColor} at the top to
     * {@code bottomColor}, a white sheen 13% to 3% at 150 degrees, a flat 1px edge in the stroke
     * colour, a 1px white-20% line just inside the top, and the inner line (white 10%, 6dp inside).
     */
    GlassDrawable moonglass(int bottomColor, float innerPx) {
        moon = true;
        fillBottom = bottomColor;
        innerInset = innerPx;
        stroke.setShader(null);
        line.setStyle(Paint.Style.STROKE);
        return this;
    }

    /** Moonglass glass in the current palette: the satin body at 55% to 66% over whatever is behind. */
    static GlassDrawable moon(android.content.Context c, float radiusDp) {
        return new GlassDrawable(Aurora.GLASS_TOP, Aurora.EDGE, Util.dpf(c, 1f), Util.dpf(c, radiusDp)).moonglass(Aurora.GLASS_BOTTOM, Util.dpf(c, Aurora.INNER_DP));
    }

    /**
     * Moonglass glass for text that sits on Home, over the wallpaper: nothing can be blurred behind a
     * widget there, so it takes the standard's no-blur glass, #111522 (90% at the top to 94% at the
     * bottom), with the same sheen, edge and lines. White and muted text keep 4.5:1 or better even
     * over a white wallpaper.
     */
    static GlassDrawable home(android.content.Context c, float radiusDp) {
        return new GlassDrawable(0xE6111522, Aurora.EDGE, Util.dpf(c, 1f), Util.dpf(c, radiusDp)).moonglass(0xF0111522,
                Util.dpf(c, Aurora.INNER_DP));
    }

    /** Square lower corners (a sheet rising from the bottom edge). */
    GlassDrawable squareBottom() {
        squareBottom = true;
        return this;
    }

    /**
     * The rim catches light along the top: brighter there, the given stroke colour down the sides,
     * fading toward the bottom. Every glass panel shares this, so they read as one material.
     */
    private void ensureEdge(int h) {
        if (h == edgeH) return;
        edgeH = h;
        int a = android.graphics.Color.alpha(strokeColor);
        int rgb = strokeColor & 0xFFFFFF;
        // Frostline: the top edge carries the faint highlight (white at ~22%), the sides the 16% ice edge
        int top = (Math.min(0x38, Math.max(a, Math.round(a * 1.4f))) << 24) | 0xFFFFFF;
        int bottom = (Math.round(a * 0.55f) << 24) | rgb;
        stroke.setShader(new LinearGradient(0, 0, 0, Math.max(1, h), new int[]{top, strokeColor, bottom},
                new float[]{0f, 0.28f, 1f}, Shader.TileMode.CLAMP));
        stroke.setColor(0xFF000000); // with a shader, the colour's alpha would dim the gradient
    }

    /** The shared fine-grain tile used for frosting. */
    static synchronized Bitmap noiseTile() {
        if (noise == null) noise = makeNoise();
        return noise;
    }

    private static Bitmap makeNoise() {
        int n = 96;
        int[] px = new int[n * n];
        java.util.Random rnd = new java.util.Random(7);
        for (int i = 0; i < px.length; i++) {
            int v = rnd.nextInt(256);
            int a = 6 + rnd.nextInt(16);
            px[i] = (a << 24) | (v > 128 ? 0xFFFFFF : 0x000000);
        }
        return Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888);
    }
    private RadialGradient spotShader, glintShader;

    GlassDrawable(int fillColor, int strokeColor, float strokePx, float radiusPx) {
        radius = radiusPx;
        strokeW = strokePx;
        fill.setColor(fillColor);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(strokePx);
        stroke.setColor(strokeColor);
        this.strokeColor = strokeColor;
        glint.setStyle(Paint.Style.STROKE);
        glint.setStrokeWidth(Math.max(strokePx, 1.2f) * 1.4f);
    }

    private void ensureShaders(int w, int h) {
        if (w == shaderW && h == shaderH && spotShader != null) return;
        shaderW = w;
        shaderH = h;
        float big = Math.max(w, h);
        spotShader = new RadialGradient(0, 0, Math.max(1f, big * 0.55f),
                new int[]{0x1FFFFFFF, 0x0AFFFFFF, 0x00FFFFFF}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
        glintShader = new RadialGradient(0, 0, Math.max(1f, big * 0.42f),
                new int[]{0x99FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP);
        spot.setShader(spotShader);
        glint.setShader(glintShader);
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        float half = strokeW / 2f;
        r.set(b.left + half, b.top + half, b.right - half, b.bottom - half);
        float rad = Math.min(radius, Math.min(r.width(), r.height()) / 2f);
        if (squareBottom) r.bottom += rad + strokeW; // the rounded bottom falls outside the view
        if (moon) {
            drawMoon(c, b, rad);
            return;
        }
        ensureEdge(b.height());
        c.drawRoundRect(r, rad, rad, fill);
        if (frost) {
            if (hazeH != b.height()) {
                hazeH = b.height();
                // Frostline sheen: white 10% at the top left fading to 2% by 44%, then clear
                float hw = b.width() * 0.36f;
                haze.setShader(new LinearGradient(0, 0, hw, b.height(),
                        new int[]{0x1AFFFFFF, 0x05FFFFFF, 0x00FFFFFF}, new float[]{0f, 0.44f, 1f}, Shader.TileMode.CLAMP));
            }
            c.save();
            c.translate(b.left, b.top);
            r.offset(-b.left, -b.top);
            c.drawRoundRect(r, rad, rad, haze);
            r.offset(b.left, b.top);
            c.restore();
        }
        c.save();
        c.translate(b.left, b.top);
        r.offset(-b.left, -b.top);
        c.drawRoundRect(r, rad, rad, stroke);
        r.offset(b.left, b.top);
        c.restore();
        // Frostline: the moving light belongs to glass only; solid cards (settings, results) stay still and flat
        if (!frost || !LauncherApp.I.prefs.tilt()) return;
        ensureShaders(b.width(), b.height());
        // the light sits near the top and drifts with the tilt; the rim catches it where it's closest
        float lx = b.left + b.width() * (0.5f - 0.42f * Tilt.I.x);
        float ly = b.top + b.height() * (0.18f - 0.30f * Tilt.I.y);
        m.setTranslate(lx, ly);
        spotShader.setLocalMatrix(m);
        glintShader.setLocalMatrix(m);
        c.drawRoundRect(r, rad, rad, spot);
        c.drawRoundRect(r, rad, rad, glint);
    }

    private void drawMoon(Canvas c, Rect b, float rad) {
        int w = b.width(), h = b.height();
        if (h != sheenH || w != sheenW) {
            sheenH = h;
            sheenW = w;
            fill.setShader(new LinearGradient(0, b.top, 0, b.bottom, fill.getColor(), fillBottom, Shader.TileMode.CLAMP));
            // 150 degrees: from the top left toward the bottom right, mostly downward
            sheen.setShader(new LinearGradient(b.left, b.top, b.left + h * 0.5f, b.top + h * 0.866f,
                    new int[]{0x21FFFFFF, 0x08FFFFFF, 0x08FFFFFF}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        }
        c.drawRoundRect(r, rad, rad, fill);
        c.drawRoundRect(r, rad, rad, sheen);
        float one = Math.max(1f, innerInset / 6f);
        // the line inside the top, between the corners
        line.setStyle(Paint.Style.FILL);
        line.setColor(Aurora.TOPLINE);
        c.drawRect(b.left + rad, b.top + one, b.right - rad, b.top + 2 * one, line);
        // the inner line, 6dp inside the edge
        float in = innerInset;
        if (w > 4 * in && h > 4 * in) {
            ir.set(b.left + in, b.top + in, b.right - in, b.bottom - in);
            if (squareBottom) ir.bottom = b.bottom + rad;
            float irad = Math.max(rad - in, Math.min(rad, 4f * one));
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(one);
            line.setColor(Aurora.INNER);
            c.drawRoundRect(ir, irad, irad, line);
        }
        c.drawRoundRect(r, rad, rad, stroke);
        if (!frost || !LauncherApp.I.prefs.tilt()) return;
        ensureShaders(w, h);
        float lx = b.left + w * (0.5f - 0.42f * Tilt.I.x);
        float ly = b.top + h * (0.18f - 0.30f * Tilt.I.y);
        m.setTranslate(lx, ly);
        spotShader.setLocalMatrix(m);
        glintShader.setLocalMatrix(m);
        c.drawRoundRect(r, rad, rad, spot);
        c.drawRoundRect(r, rad, rad, glint);
    }

    @Override
    public void getOutline(android.graphics.Outline o) {
        Rect b = getBounds();
        float rad = Math.min(radius, Math.min(b.width(), b.height()) / 2f);
        if (squareBottom) o.setRoundRect(b.left, b.top, b.right, b.bottom + Math.round(rad), rad);
        else o.setRoundRect(b, rad);
        o.setAlpha(Math.max(0.2f, android.graphics.Color.alpha(fill.getColor()) / 255f));
    }

    @Override
    public void setAlpha(int a) {
        // the panel's own colours carry their translucency; views fade with View.setAlpha
    }

    @Override
    public void setColorFilter(ColorFilter cf) {
        fill.setColorFilter(cf);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
