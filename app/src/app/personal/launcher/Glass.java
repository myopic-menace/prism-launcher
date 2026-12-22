package app.personal.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Outline Glass (5.3): a dark translucent fill under a faint gradient, inside one fine bright line.
 * Since Duskfall 2.1 only the dock wears it (Ev's pick: "Dock: Outline only"); cards and bars are
 * {@link Raised}'s one card, and the drawer's pills the same without a shadow.
 */
final class Glass extends Drawable {
    /** The line: bright at the top left, fainter in the middle, the whole at 62%. */
    private static final int[] LINE = {0x9EFFFFFF, 0x42E3EAFF, 0x77F3EBFF};
    private static final float[] LINE_AT = {0f, 0.45f, 1f};

    private final int base;
    private final int[] tint;
    private final float[] tintAt;
    private final float angle, rad;
    private float lineW;
    private boolean faint;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint over = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private int forW = -1, forH = -1;
    /** The blurred wallpaper behind the glass, and the lighter fill that goes over it; null where glass is always solid. */
    private Frost.Lined frost;
    private int overFrost, frostAlpha = 255;

    private Glass(Context c, int base, int[] tint, float[] tintAt, float angle, float radiusDp) {
        this.base = base;
        this.tint = tint;
        this.tintAt = tintAt;
        this.angle = angle;
        rad = Util.dpf(c, radiusDp);
        lineW = Util.dpf(c, 1.3f);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(lineW);
        fill.setColor(base);
    }

    /**
     * The dock. {@code f} scales the fill (1 is the design), never the line. Over one of Prism's own
     * wallpapers it is frosted; with any other there is no picture to blur, so the fill is the plain raised one.
     */
    static Glass dock(Context c, float f) {
        Glass g = new Glass(c, DockGlass.a(Aurora.GLASS_SOLID, f), new int[]{DockGlass.a(0x3D8FE0DE, f), DockGlass.a(0x3893A0F2, f), DockGlass.a(0x3DCBA2EA, f)},
                new float[]{0f, 0.5f, 1f}, 100f, 22f);
        g.frost = new Frost.Lined(Frost.PANEL);
        g.overFrost = DockGlass.a(0x6B090D1B, f);
        g.frostAlpha = Math.min(255, Math.round(255 * f)); // a weaker dock is clearer, not a black box
        return g;
    }

    /** The widgets' card: frosted over one of Prism's wallpapers, solid over any other. */
    static Drawable card(Context c) {
        return Raised.home(c, Aurora.R_CARD);
    }

    /** Puts that card behind something on Home that doesn't follow the wallpaper by itself (another app's widget). */
    static void behind(android.view.View v) {
        v.setBackground(card(v.getContext()));
        v.addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(android.view.View v) {
                follow(v);
            }

            @Override
            public void onViewDetachedFromWindow(android.view.View v) {
                unfollow(v);
            }
        });
    }

    /** Views on Home that show the frost; it stays with the screen, so they redraw as pages slide. */
    private static final java.util.Set<android.view.View> followers =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<android.view.View, Boolean>());

    static void follow(android.view.View v) {
        followers.add(v);
    }

    static void unfollow(android.view.View v) {
        followers.remove(v);
    }

    /** Something moved the widgets, or the wallpaper changed. With a plain wallpaper there's nothing to line up. */
    static void moved(boolean always) {
        if (!always && !Scenes.active()) return;
        for (android.view.View v : followers) {
            if (v.getBackground() != null) v.getBackground().invalidateSelf();
            v.invalidate();
        }
    }

    /** A bar or box over the drawer's own dark backdrop. */
    static Drawable panel(Context c) {
        return Raised.card(c, Aurora.R_CARD);
    }

    /** The same over things that scroll beneath it: nearly solid, so what passes behind can't be read through it. */
    static Drawable bar(Context c) {
        return Raised.card(c, Aurora.R_CARD, 0xF20A0E18);
    }

    /** A small button by the search bar, over the same scrolling things; the chosen one is lit from within. */
    static Glass pill(Context c, boolean on, float radiusDp) {
        Glass g = new Glass(c, on ? 0xF2333B5C : 0xF20A0E18, on ? new int[]{0x4DBFEDE6, 0x33B4B4FA, 0x40DCB4F0} : Raised.CARD_LIGHT, null, on ? 100f : 145f, radiusDp);
        g.faint = true;
        g.line.setStrokeWidth(g.lineW = Math.max(1f, Util.dpf(c, 1f)));
        return g;
    }

    /** A gradient at a CSS angle (0 up, 90 to the right) across a w by h box. */
    static LinearGradient css(float deg, float x, float y, float w, float h, int[] colours, float[] at) {
        double a = Math.toRadians(deg);
        float dx = (float) Math.sin(a), dy = (float) -Math.cos(a);
        float half = (Math.abs(w * dx) + Math.abs(h * dy)) / 2f;
        float cx = x + w / 2f, cy = y + h / 2f;
        return new LinearGradient(cx - dx * half, cy - dy * half, cx + dx * half, cy + dy * half, colours, at, Shader.TileMode.CLAMP);
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        int w = b.width(), h = b.height();
        if (w <= 0 || h <= 0) return;
        if (w != forW || h != forH) {
            forW = w;
            forH = h;
            over.setColor(0xFF000000);
            over.setShader(css(angle, 0, 0, w, h, tint, tintAt));
            line.setColor(faint ? Raised.CARD_LINE : 0xFF000000);
            line.setShader(faint ? null : css(140, 0, 0, w, h, LINE, LINE_AT));
        }
        c.save();
        c.translate(b.left, b.top);
        r.set(0, 0, w, h);
        float q = Math.min(rad, Math.min(w, h) / 2f);
        boolean frosted = frost != null && getCallback() instanceof android.view.View && frost.place((android.view.View) getCallback());
        if (frosted) {
            frost.paint.setAlpha(frostAlpha);
            c.drawRoundRect(r, q, q, frost.paint);
        }
        fill.setColor(frosted ? overFrost : base);
        c.drawRoundRect(r, q, q, fill);
        c.drawRoundRect(r, q, q, over);
        r.inset(lineW / 2f, lineW / 2f);
        c.drawRoundRect(r, q - lineW / 2f, q - lineW / 2f, line);
        c.restore();
    }

    @Override
    public void getOutline(android.graphics.Outline o) {
        o.setEmpty(); // no shadow: glass casts none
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
