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
 * not drawn under the surface itself.
 * <p>Since Duskfall 2.1 cards are the one card Ev picked ({@link #card}, {@link #home}): frosted glass, #090D1B
 * at 46% under a faint blue light, one line of white 13% just inside the edge, and the outer shadows only.
 * Sheets, menus, the dock's Panel style and the reader's bar keep the 2.0 surface.
 * <p>The outer shadows reach about 30dp past the surface, so the surface's
 * parent stops clipping its children the first time it is drawn.
 */
final class Raised extends Drawable {
    /** The fill over the backdrop (#050810 at 38%), and without blur (#0A0E18). */
    static final int FILL = 0x61050810, SOLID = 0xFF0A0E18;
    /** The one card's fill over a dark or blurred background, its light, its outline, and its fill where nothing can be blurred. */
    static final int CARD = 0x75090D1B, CARD_SOLID = 0xFF0E1424, CARD_LINE = 0x21FFFFFF;
    static final int[] CARD_LIGHT = {0x24D6E2FF, 0x0AA0AAE6};
    /** The middle of that light, for a card drawn in pieces. */
    private static final int CARD_LIGHT_FLAT = 0x17BBC6F5;

    // dx, dy, blur, spread (dp) and colour of the outer layers
    private static final float[][] OUTER = {{-5, -6, 16, 0}, {8, 11, 19, -3}, {2, 4, 6, 0}};
    private static final int[] OUTER_COLOR = {0x18FFFFFF, 0xCF000000, 0x61000000}, CARD_OUTER = {0x17FFFFFF, 0xCC000000, 0x61000000};
    private static final float Q = 0.25f;

    private final float radius;
    private final int fill;
    private final float dp;
    private boolean squareBottom, unclipped;
    /** The one card; whether it sits on Home and blurs one of Prism's wallpapers; whether only its shadow is drawn. */
    private boolean one, shadowOnly;
    private Frost.Lined frost;
    private float shade = 1f;
    /** A row of a card that a list draws row by row: whether the card begins and ends here. */
    private boolean piece, first, last;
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

    /** The one card on Prism's own screens. The backdrop there is a plain fade, so there is nothing to blur. */
    static Raised card(android.content.Context c, float radiusDp) {
        return card(c, radiusDp, CARD);
    }

    /** The one card in another fill: solid, or nearly so where things scroll beneath it. */
    static Raised card(android.content.Context c, float radiusDp, int fill) {
        Raised r = new Raised(Util.dpf(c, radiusDp), fill, c.getResources().getDisplayMetrics().density);
        r.one = true;
        r.edgeP.setStyle(Paint.Style.STROKE);
        r.edgeP.setStrokeWidth(Math.max(1f, r.dp));
        r.edgeP.setColor(CARD_LINE);
        return r;
    }

    /** The one card on Home: frosted over one of Prism's wallpapers, solid over any other. */
    static Raised home(android.content.Context c, float radiusDp) {
        Raised r = card(c, radiusDp);
        r.frost = new Frost.Lined(Frost.CARD);
        return r;
    }

    /** Only the shadow, for a stack whose cards slide past inside it; {@link #shade} says how strong. */
    static Raised shadow(android.content.Context c, float radiusDp) {
        Raised r = card(c, radiusDp);
        r.shadowOnly = true;
        return r;
    }

    void shade(float s) {
        shade = s;
    }

    /** Makes this one row of a longer card, so a list of any length reads as a single card. */
    void piece(boolean isFirst, boolean isLast) {
        if (piece && first == isFirst && last == isLast) return;
        piece = true;
        first = isFirst;
        last = isLast;
        lw = -1;
        invalidateSelf();
    }

    /** Square lower corners: a sheet rising from the bottom edge. */
    Raised squareBottom() {
        squareBottom = true;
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
        if (piece) {
            // the rest of the card is drawn by the rows above and below
            if (!first) r.top -= REACH_DP * dp + rad;
            if (!last) r.bottom += REACH_DP * dp + rad;
        }
        if (w != lw || h != lh) {
            lw = w;
            lh = h;
            shape.reset();
            shape.addRoundRect(r, rad, rad, Path.Direction.CW);
            if (!one) sheenP.setShader(sheen(r.left, r.top, w, h));
            else if (piece) sheenP.setColor(CARD_LIGHT_FLAT);
            else sheenP.setShader(Glass.css(145, r.left, r.top, w, h, CARD_LIGHT, null));
            masks = null;
        }
        if (one) {
            drawCard(c, b, rad);
            return;
        }
        drawShadows(c, rad);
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

    private void drawCard(Canvas c, Rect b, float rad) {
        View v = getCallback() instanceof View ? (View) getCallback() : null;
        if (piece) {
            c.save();
            float out = 2 * REACH_DP * dp;
            c.clipRect(b.left - out, first ? b.top - out : b.top, b.right + out, last ? b.bottom + out : b.bottom);
        }
        // in a Smart Stack the stack itself casts the shadow, as its cards are cut off at its edge
        if (v == null || !(v.getParent() instanceof StackView)) drawShadows(c, rad);
        if (!shadowOnly) {
            boolean frosted = frost != null && v != null && frost.place(v);
            if (frosted) c.drawPath(shape, frost.paint);
            if (frost != null) fillP.setColor(frosted ? CARD : CARD_SOLID);
            c.drawPath(shape, fillP);
            if (frost == null || frosted) c.drawPath(shape, sheenP);
            float in = edgeP.getStrokeWidth() / 2f;
            c.drawRoundRect(r.left + in, r.top + in, r.right - in, r.bottom - in, rad - in, rad - in, edgeP);
        }
        if (piece) c.restore();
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
        if (shade <= 0f) return;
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
        if (!piece) clipOutNeighbours(c);
        for (int i = 0; i < masks.length; i++) {
            Bitmap m = masks[i];
            if (m == null) continue;
            maskP.setColor(DockGlass.a(one ? CARD_OUTER[i] : OUTER_COLOR[i], shade));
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

    /** How far the outer shadows reach past the surface, in dp (the cast shadow: 11 + 3 x 9.5 - 3). */
    static final float REACH_DP = 38;

    /**
     * The shadows reach past the surface: let every container around it draw them. A container that
     * clips its children cuts the soft shadow off with a straight edge (the square dark or light
     * corners next to cards and buttons), so each one whose clip would cut into the shadow stops
     * clipping, up to the first one that holds the whole shadow, or a scrolling one (which keeps its
     * clip, so content never draws over the screen's header, and only stops clipping to its padding).
     */
    private void unclipParent() {
        Callback cb = getCallback();
        if (!(cb instanceof View)) return;
        View v = (View) cb;
        if (v.getWidth() <= 0 || v.getParent() == null) return; // not laid out yet: try again next draw
        unclipped = true;
        unclip(v, REACH_DP * dp);
    }

    /** Lets every container around {@code v} draw {@code reachPx} past its edges (see unclipParent). */
    static void unclip(View v, float reachPx) {
        float l = v.getLeft() + v.getTranslationX() - reachPx, t = v.getTop() + v.getTranslationY() - reachPx;
        float rr = v.getRight() + v.getTranslationX() + reachPx, bb = v.getBottom() + v.getTranslationY() + reachPx;
        android.view.ViewParent vp = v.getParent();
        ViewGroup changed = null;
        for (int depth = 0; vp instanceof ViewGroup && depth < 12; depth++) {
            ViewGroup g = (ViewGroup) vp;
            boolean inside = l >= 0 && t >= 0 && rr <= g.getWidth() && bb <= g.getHeight();
            boolean inPad = l >= g.getPaddingLeft() && t >= g.getPaddingTop()
                    && rr <= g.getWidth() - g.getPaddingRight() && bb <= g.getHeight() - g.getPaddingBottom();
            if (!inPad && g.getClipToPadding()) { g.setClipToPadding(false); changed = g; }
            if (inside) break;
            if (scrolls(g)) {
                // a scrolling container must keep its content inside its window; it can't stop clipping,
                // because clipping is what hides the content scrolled away. But Android clips each child
                // to the child's own bounds, which cut the shadows off at the end of the content (a flat
                // edge right under the last card). So it clips to its own window instead, and along the
                // edges it does not scroll it lets the shadows out.
                if (g.getClipChildren()) { windowClip(g, reachPx); changed = g; }
                boolean across = g instanceof android.widget.HorizontalScrollView;
                if (across) { l = Math.max(l, 0); rr = Math.min(rr, g.getWidth()); }
                else { t = Math.max(t, 0); bb = Math.min(bb, g.getHeight()); }
                if (l >= 0 && t >= 0 && rr <= g.getWidth() && bb <= g.getHeight()) break;
            } else if (g.getClipChildren()) {
                g.setClipChildren(false);
                changed = g;
                // that clip also kept a scroller sitting beside the raised view inside its own window
                // (a row of chips ran past the edge of its bar), so the scroller now clips itself
                for (int i = 0; i < g.getChildCount(); i++) {
                    View k = g.getChildAt(i);
                    if (k instanceof ViewGroup && scrolls((ViewGroup) k) && ((ViewGroup) k).getClipChildren()) windowClip((ViewGroup) k, reachPx);
                }
            }
            float dx = g.getLeft() + g.getTranslationX() - g.getScrollX(), dy = g.getTop() + g.getTranslationY() - g.getScrollY();
            l += dx; rr += dx; t += dy; bb += dy;
            vp = g.getParent();
        }
        // this frame was already clipped by the old settings: draw again with the new ones
        if (changed != null) changed.invalidate();
    }

    /** Clips a scrolling container to its own window (plus reach along the edges it doesn't scroll). */
    private static void windowClip(final ViewGroup g, final float reachPx) {
        g.setClipChildren(false);
        final int out = Math.round(reachPx) + 1;
        final boolean across = g instanceof android.widget.HorizontalScrollView;
        View.OnLayoutChangeListener fit = new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                int w = r - l, h = b - t;
                v.setClipBounds(across ? new Rect(0, -out, w, h + out) : new Rect(-out, 0, w + out, h));
            }
        };
        g.addOnLayoutChangeListener(fit);
        fit.onLayoutChange(g, g.getLeft(), g.getTop(), g.getRight(), g.getBottom(), 0, 0, 0, 0);
    }

    private static boolean scrolls(ViewGroup g) {
        return g instanceof android.widget.ScrollView || g instanceof android.widget.HorizontalScrollView
                || g instanceof android.widget.AbsListView || g.getClass().getSimpleName().contains("Scroll");
    }

    /** True if {@code v}'s background is a raised surface. */
    static boolean hosts(View v) {
        Drawable d = v.getBackground();
        return d instanceof Raised || (d instanceof GlassDrawable && ((GlassDrawable) d).raised());
    }

    private final int[] here = new int[2], there = new int[2];
    private final RectF nb = new RectF();
    private final Path other = new Path();

    /**
     * Keeps the shadows off the raised surfaces around this one. The surfaces are see-through, so a
     * neighbour's cast shadow or upper light painted under or over a card showed through it as a dark
     * or light band (the ghosting between tiles side by side). Like a stack of real cards, a shadow
     * now falls only on the backdrop, and on the surface this one sits inside.
     */
    private void clipOutNeighbours(Canvas c) {
        Callback cb = getCallback();
        if (!(cb instanceof View)) return;
        View self = (View) cb;
        android.view.ViewParent p1 = self.getParent();
        if (!(p1 instanceof ViewGroup)) return;
        ViewGroup scope = (ViewGroup) p1;
        // look two levels up, so tiles in rows of a grid (and cards in a list) see each other
        if (scope.getParent() instanceof ViewGroup && !scrolls(scope)) scope = (ViewGroup) scope.getParent();
        self.getLocationInWindow(here);
        Rect b = getBounds();
        float ox = b.left - here[0], oy = b.top - here[1];
        clipOutIn(c, scope, self, ox, oy, 0);
    }

    private void clipOutIn(Canvas c, ViewGroup g, View self, float ox, float oy, int depth) {
        for (int i = 0, n = g.getChildCount(); i < n; i++) {
            View k = g.getChildAt(i);
            if (k == self || k.getVisibility() != View.VISIBLE || k.getWidth() <= 0) continue;
            if (isAncestor(k, self)) {
                if (depth < 3 && k instanceof ViewGroup) clipOutIn(c, (ViewGroup) k, self, ox, oy, depth + 1);
                continue;
            }
            if (hosts(k)) {
                k.getLocationInWindow(there);
                float kr = k.getBackground() instanceof Raised ? ((Raised) k.getBackground()).radius
                        : ((GlassDrawable) k.getBackground()).radius();
                nb.set(there[0] + ox, there[1] + oy, there[0] + ox + k.getWidth(), there[1] + oy + k.getHeight());
                float rad = Math.min(kr, Math.min(nb.width(), nb.height()) / 2f);
                other.reset();
                other.addRoundRect(nb, rad, rad, Path.Direction.CW);
                c.clipOutPath(other);
            } else if (depth < 3 && k instanceof ViewGroup && !scrolls((ViewGroup) k)) {
                clipOutIn(c, (ViewGroup) k, self, ox, oy, depth + 1);
            }
        }
    }

    private static boolean isAncestor(View a, View v) {
        for (android.view.ViewParent p = v.getParent(); p instanceof View; p = p.getParent()) if (p == a) return true;
        return false;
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
