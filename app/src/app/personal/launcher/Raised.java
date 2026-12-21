package app.personal.launcher;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.LruCache;
import android.view.View;
import android.view.ViewGroup;

/**
 * Duskfall's raised surface (section 01 and 08 of the standard): a fill (#050810 at 38% over the
 * backdrop, or #0A0E18 where nothing can be blurred behind it), the neutral 145-degree sheen
 * (white 7% fading to clear), and the shadow stack, in order:
 * <pre>
 *   upper light     -5 -6 16  0   white 9.5%
 *   cast shadow      8 11 19 -3   #000000 at 81%
 *   contact shadow   2  4  6  0   #000000 at 38%
 *   inset upper edge 1  1  1  0   white 12.5%
 *   inset lower edge -1 -2 3  0   #000000 at 22%
 * </pre>
 * Geometry is in dp. The outer shadows are blurred once per size into small alpha masks (a
 * quarter of the size: they are soft anyway) and shared between every surface of that size, so a
 * screen of cards costs a few bitmap draws per frame, not a blur. Like CSS box-shadow they are
 * not drawn under the surface itself. They reach about 30dp past the surface, so the surface's
 * parent stops clipping its children the first time it is drawn.
 */
final class Raised extends Drawable {
    /** The fill over the backdrop (#050810 at 38%), and without blur (#0A0E18). */
    static final int FILL = 0x61050810, SOLID = 0xFF0A0E18;

    // dx, dy, blur, spread (dp) and colour of the outer layers
    private static final float[][] OUTER = {{-5, -6, 16, 0}, {8, 11, 19, -3}, {2, 4, 6, 0}};
    private static final int[] OUTER_COLOR = {0x18FFFFFF, 0xCF000000, 0x61000000};
    private static final float Q = 0.25f;

    private final float radius;
    private final int fill;
    private final float dp;
    private boolean squareBottom, shadows = true, unclipped;
    private final Paint fillP = new Paint(Paint.ANTI_ALIAS_FLAG), sheenP = new Paint(Paint.ANTI_ALIAS_FLAG),
            edgeP = new Paint(Paint.ANTI_ALIAS_FLAG), maskP = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF r = new RectF(), dst = new RectF();
    private final Path shape = new Path(), edge = new Path(), moved = new Path();
    private int lw = -1, lh = -1;
    private Bitmap[] masks;
    private final float[] maskOff = new float[6];

    /** A raised surface with {@code radiusPx} corners and the given fill (FILL, SOLID, or another). */
    Raised(float radiusPx, int fill, float density) {
        radius = radiusPx;
        this.fill = fill;
        dp = density;
        fillP.setColor(fill);
    }

    /** A card on Prism's own screens: #050810 at 38% over the Duskfall backdrop. */
    static Raised card(android.content.Context c, float radiusDp) {
        return new Raised(Util.dpf(c, radiusDp), FILL, c.getResources().getDisplayMetrics().density);
    }

    /** A surface over the wallpaper (Home, the dock, search), where nothing is blurred: #0A0E18. */
    static Raised solid(android.content.Context c, float radiusDp) {
        return new Raised(Util.dpf(c, radiusDp), SOLID, c.getResources().getDisplayMetrics().density);
    }

    /** Square lower corners: a sheet rising from the bottom edge. */
    Raised squareBottom() {
        squareBottom = true;
        return this;
    }

    /** No outer shadows (a surface inside another one, where the shade would pile up). */
    Raised flat() {
        shadows = false;
        return this;
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        int w = b.width(), h = b.height();
        if (w <= 0 || h <= 0) return;
        if (!unclipped) unclipParent();
        float rad = Math.min(radius, Math.min(w, h) / 2f);
        r.set(b);
        if (squareBottom) r.bottom += rad + 1;
        if (w != lw || h != lh) {
            lw = w;
            lh = h;
            shape.reset();
            shape.addRoundRect(r, rad, rad, Path.Direction.CW);
            sheenP.setShader(sheen(r.left, r.top, w, h));
            masks = null;
        }
        if (shadows) drawShadows(c, rad);
        c.drawPath(shape, fillP);
        c.drawPath(shape, sheenP);
        // the inset edges: a light line along the top and left, a soft dark one along the bottom and right
        c.save();
        c.clipPath(shape);
        insetEdge(c, 1, 1, 0x20FFFFFF);
        insetEdge(c, -0.6f, -1.2f, 0x1C000000);
        insetEdge(c, -1.2f, -2.4f, 0x12000000);
        insetEdge(c, -1.8f, -3.6f, 0x08000000);
        c.restore();
    }

    /** The region inside the surface that its shape, moved by (dx, dy) dp, no longer covers. */
    private void insetEdge(Canvas c, float dx, float dy, int color) {
        moved.reset();
        shape.offset(dx * dp, dy * dp, moved);
        edge.reset();
        edge.addRect(r.left - 8 * dp, r.top - 8 * dp, r.right + 8 * dp, r.bottom + 8 * dp, Path.Direction.CW);
        edge.op(moved, Path.Op.DIFFERENCE);
        edgeP.setColor(color);
        c.drawPath(edge, edgeP);
    }

    /** CSS linear-gradient(145deg, white 7%, transparent) over a w x h box. */
    static Shader sheen(float left, float top, float w, float h) {
        double a = Math.toRadians(145);
        float sx = (float) Math.sin(a), sy = (float) -Math.cos(a);
        float len = Math.abs(w * sx) + Math.abs(h * sy);
        float cx = left + w / 2f, cy = top + h / 2f;
        return new LinearGradient(cx - sx * len / 2f, cy - sy * len / 2f, cx + sx * len / 2f, cy + sy * len / 2f,
                0x12FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP);
    }

    private void drawShadows(Canvas c, float rad) {
        int w = Math.round(r.width()), h = Math.round(r.height());
        if (masks == null) {
            masks = new Bitmap[OUTER.length];
            for (int i = 0; i < OUTER.length; i++) {
                float blur = OUTER[i][2] * dp, spread = OUTER[i][3] * dp;
                float sigma = blur / 2f, reach = 3 * sigma + Math.max(0, spread);
                masks[i] = mask(w, h, rad, spread, sigma);
                maskOff[2 * i] = OUTER[i][0] * dp - reach;
                maskOff[2 * i + 1] = OUTER[i][1] * dp - reach;
            }
        }
        c.save();
        c.clipOutPath(shape);
        for (int i = 0; i < masks.length; i++) {
            Bitmap m = masks[i];
            if (m == null) continue;
            maskP.setColor(OUTER_COLOR[i]);
            float x = r.left + maskOff[2 * i], y = r.top + maskOff[2 * i + 1];
            dst.set(x, y, x + m.getWidth() / Q, y + m.getHeight() / Q);
            c.drawBitmap(m, null, dst, maskP);
        }
        c.restore();
    }

    private static final LruCache<String, Bitmap> MASKS = new LruCache<String, Bitmap>(2 * 1024 * 1024) {
        @Override
        protected int sizeOf(String k, Bitmap v) {
            return v.getByteCount();
        }
    };

    /** The blurred shape (w x h, corner rad, grown by spread) as a quarter-size alpha mask, shared by size. */
    private static Bitmap mask(int w, int h, float rad, float spread, float sigma) {
        String key = w + "x" + h + "r" + Math.round(rad) + "s" + Math.round(spread) + "b" + Math.round(sigma);
        Bitmap m = MASKS.get(key);
        if (m != null) return m;
        float reach = 3 * sigma + Math.max(0, spread);
        int mw = Math.max(1, Math.round((w + 2 * reach) * Q)), mh = Math.max(1, Math.round((h + 2 * reach) * Q));
        try {
            m = Bitmap.createBitmap(mw, mh, Bitmap.Config.ALPHA_8);
        } catch (Throwable e) {
            return null;
        }
        Canvas mc = new Canvas(m);
        mc.scale(Q, Q);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF000000);
        float qs = sigma * Q; // the blur at mask scale; BlurMaskFilter's radius is sigma's (s - 0.5) / 0.57735
        if (qs > 0.5f) p.setMaskFilter(new BlurMaskFilter((qs - 0.5f) / 0.57735f / Q, BlurMaskFilter.Blur.NORMAL));
        RectF s = new RectF(reach - spread, reach - spread, reach + w + spread, reach + h + spread);
        float sr = Math.max(0, rad + spread);
        mc.drawRoundRect(s, sr, sr, p);
        MASKS.put(key, m);
        return m;
    }

    /** The shadows reach past the surface: let its parent draw them. */
    private void unclipParent() {
        Callback cb = getCallback();
        if (!(cb instanceof View)) return;
        unclipped = true;
        android.view.ViewParent vp = ((View) cb).getParent();
        if (vp instanceof ViewGroup) ((ViewGroup) vp).setClipChildren(false);
    }

    @Override
    public void getOutline(android.graphics.Outline o) {
        Rect b = getBounds();
        float rad = Math.min(radius, Math.min(b.width(), b.height()) / 2f);
        if (squareBottom) o.setRoundRect(b.left, b.top, b.right, b.bottom + Math.round(rad), rad);
        else o.setRoundRect(b, rad);
        o.setAlpha(0f); // the shadows are drawn here, so the system's elevation shadow stays off
    }

    @Override public void setAlpha(int a) { fillP.setAlpha(Math.round((fill >>> 24) * a / 255f)); }
    @Override public void setColorFilter(ColorFilter cf) { fillP.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
