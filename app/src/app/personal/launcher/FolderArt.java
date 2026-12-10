package app.personal.launcher;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.List;

/**
 * Draws the closed-folder icon: a glass tile previewing its apps. With tinted glyphs the preview
 * is the apps' own gradient glyphs on one shared tile (and can float with icon depth); otherwise
 * it shows small copies of their icons.
 */
final class FolderArt {
    private FolderArt() {}

    /** The folder's icon, and its two layers when it is drawn as glass with glyphs. */
    static final class Result {
        final Bitmap icon;
        final IconStore.Layers layers;

        Result(Bitmap icon, IconStore.Layers layers) {
            this.icon = icon;
            this.layers = layers;
        }
    }

    static Result make(List<AppEntry> apps, int s, boolean night) {
        if (IconStore.layered()) {
            Result r = glyphs(apps, s);
            if (r != null) return r;
        }
        return new Result(render(apps, s, night), null);
    }

    /** One glass tile with the apps' glyphs in a 2x2 (up to four apps) or 3x3 grid. */
    private static Result glyphs(List<AppEntry> apps, int s) {
        IconStore icons = LauncherApp.I.icons;
        Bitmap base = icons.emptyTile(s);
        Bitmap tile = base.copy(Bitmap.Config.ARGB_8888, true);
        Bitmap glyphs = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas tc = new Canvas(tile), gc = new Canvas(glyphs);
        int n = Math.min(9, apps.size());
        int grid = n <= 4 ? 2 : 3;
        boolean round = IconStore.roundLook(LauncherApp.I.prefs.glassLook());
        // a round tile has less room near its edge
        float pad = s * (round ? (grid == 2 ? 0.22f : 0.21f) : (grid == 2 ? 0.17f : 0.15f));
        float cell = (s - 2 * pad) / grid;
        // a glyph bitmap holds its glyph at about half its size, so draw it larger than the cell
        float gsz = cell * (grid == 2 ? 1.5f : 1.6f);
        Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        sp.setColorFilter(new android.graphics.ColorMatrixColorFilter(new float[]{
            0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.42f, 0}));
        Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        RectF dst = new RectF();
        for (int i = 0; i < n; i++) {
            int col = i % grid, row = i / grid;
            float cx = pad + cell * col + cell / 2f, cy = pad + cell * row + cell / 2f;
            IconStore.Layers l = icons.layersNow(apps.get(i));
            if (l != null) {
                dst.set(cx - gsz / 2, cy - gsz / 2, cx + gsz / 2, cy + gsz / 2);
                // each glyph's small shadow sits on the glass; the glyphs themselves are one layer
                dst.offset(0, s * 0.012f);
                tc.drawBitmap(l.glyph, null, dst, sp);
                dst.offset(0, -s * 0.012f);
                gc.drawBitmap(l.glyph, null, dst, gp);
            } else {
                // an icon whose art is its own tile: a small copy of the whole icon
                Bitmap b = icons.get(apps.get(i), Prefs.ICON_GLASS);
                float isz = cell * 0.86f;
                dst.set(cx - isz / 2, cy - isz / 2, cx + isz / 2, cy + isz / 2);
                gc.drawBitmap(b, null, dst, ip);
            }
        }
        Bitmap out = tile.copy(Bitmap.Config.ARGB_8888, true);
        new Canvas(out).drawBitmap(glyphs, 0, 0, null);
        return new Result(out, new IconStore.Layers(tile, glyphs));
    }

    static Bitmap render(List<AppEntry> apps, int s, boolean night) {        Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        float inset = s * 0.045f;
        Path tile = Gfx.squircle(inset, inset, s - inset, s - inset);

        Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadow.setColor(0x38000000);
        shadow.setMaskFilter(new BlurMaskFilter(s * 0.05f, BlurMaskFilter.Blur.NORMAL));
        c.save();
        c.translate(0, s * 0.028f);
        c.drawPath(tile, shadow);
        c.restore();

        c.save();
        c.clipPath(tile);
        Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        body.setColor(night ? 0x66E8ECF5 : 0x88FFFFFF);
        c.drawRect(0, 0, s, s, body);
        Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
        sheen.setShader(new LinearGradient(0, 0, 0, s,
                new int[]{0x55FFFFFF, 0x10FFFFFF, 0x00FFFFFF, 0x22000000},
                new float[]{0f, 0.4f, 0.65f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, s, s, sheen);

        int n = Math.min(9, apps.size());
        float pad = s * 0.15f;
        float cell = (s - 2 * pad) / 3f;
        float isz = cell * 0.88f;
        Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        for (int i = 0; i < n; i++) {
            Bitmap b = LauncherApp.I.icons.get(apps.get(i), LauncherApp.I.prefs.iconMode());
            int col = i % 3, row = i / 3;
            float cx = pad + cell * col + cell / 2f, cy = pad + cell * row + cell / 2f;
            c.drawBitmap(b, null, new RectF(cx - isz / 2, cy - isz / 2, cx + isz / 2, cy + isz / 2), ip);
        }
        c.restore();

        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(s * 0.022f);
        rim.setShader(new LinearGradient(0, 0, s, s,
                new int[]{0xCCFFFFFF, 0x1AFFFFFF, 0x1AFFFFFF, 0x70FFFFFF},
                new float[]{0f, 0.42f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(tile, rim);
        return out;
    }
}
