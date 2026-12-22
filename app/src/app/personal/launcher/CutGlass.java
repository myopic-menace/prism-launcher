package app.personal.launcher;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Calendar;

/**
 * The Cut Glass numerals: big Jost Medium digits that overlap, each a tinted pane with one bright line
 * round its outside. Nothing else goes inside a digit: no shine, inner edge or line (Ev's rule).
 * All sizes come from the handoff's 176dp drawing on a 412-wide screen.
 */
final class CutGlass {
    /** Where each glyph's ink starts and ends, in ems: 0 to 9, then the colon. */
    private static final float[] INK_L = {.040f, .075f, .020f, .055f, .018f, .035f, .050f, .030f, .054f, .050f, .084f};
    private static final float[] INK_R = {.585f, .354f, .554f, .537f, .594f, .557f, .564f, .553f, .525f, .564f, .225f};
    /** Tints by slot: hour tens, hour ones, colon, minute tens, minute ones. */
    private static final int[][] TINT = {{0xE6FFFB, 0x8FE0DE, 0x3C7C93}, {0xE2F2FF, 0x93B8F2, 0x3E5AA4}, {0xE4E8FF, 0xA3AEF8, 0x4A52A8},
            {0xE6E4FF, 0xA29AF2, 0x4C4699}, {0xFAEAFF, 0xCBA2EA, 0x64488F}};
    private static final int[] LINE = {0xFFFFFFFF, 0xCCE3EAFF, 0xEBF3EBFF};
    private static final float[] AT = {0f, .42f, 1f};

    private final String text;
    private final Path[] glyph;
    private final int[] slot;
    /** All the numerals as one shape, ink box at 0,0. */
    final Path all = new Path();
    final float w, h, size;

    /** The time as the phone writes it: no leading zero on a 12-hour clock's single digit. */
    static String now(android.content.Context c) {
        Calendar k = Calendar.getInstance();
        boolean full = android.text.format.DateFormat.is24HourFormat(c);
        int hr = k.get(Calendar.HOUR_OF_DAY), mn = k.get(Calendar.MINUTE);
        if (!full) hr = hr % 12 == 0 ? 12 : hr % 12;
        return hr + (mn < 10 ? ":0" : ":") + mn;
    }

    /** The design's size for this time across a width of 412 units: larger with a one-digit hour. */
    static float sizeFor(String t) {
        return t.length() < 5 ? 194f : 176f;
    }

    CutGlass(String time, float sizePx) {
        text = time;
        size = sizePx;
        int n = time.length();
        glyph = new Path[n];
        slot = new int[n];
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Fonts.jost(500));
        p.setTextSize(200f); // outlines are the same at any size; a fixed one keeps them exact
        float k = sizePx / 200f, x = 0;
        RectF zero = new RectF();
        Path z = new Path();
        p.getTextPath("0", 0, 1, 0, 0, z);
        z.computeBounds(zero, true);
        android.graphics.Matrix m = new android.graphics.Matrix();
        for (int i = 0; i < n; i++) {
            int g = time.charAt(i) == ':' ? 10 : time.charAt(i) - '0';
            Path q = new Path();
            p.getTextPath(time, i, i + 1, 0, 0, q);
            // Jost builds 3 and 8 from overlapping pieces: made one shape, or a line would show through them
            q.op(new Path(q), Path.Op.UNION);
            m.setScale(k, k);
            m.postTranslate(x - INK_L[g] * sizePx, -zero.top * k);
            q.transform(m);
            glyph[i] = q;
            slot[i] = 5 - n + i;
            all.op(q, Path.Op.UNION);
            x += (INK_R[g] - INK_L[g]) * sizePx;
            if (i + 1 < n) {
                boolean colon = g == 10 || time.charAt(i + 1) == ':';
                x += (colon ? .032f : g == 1 ? .022f : -.055f) * sizePx;
            }
        }
        w = x;
        h = zero.height() * k;
    }

    /** The soft shadow behind every numeral; draw it first, blurred into a bitmap of its own. */
    void shadow(Canvas c) {
        float k = size / 176f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xD9000103);
        p.setMaskFilter(new BlurMaskFilter((9f * k - .5f) / .57735f, BlurMaskFilter.Blur.NORMAL));
        c.save();
        c.translate(4 * k, 9 * k);
        c.drawPath(all, p);
        c.restore();
    }

    /** What the numerals stand on when there is no picture of the wallpaper to frost. */
    static final int PLAIN = 0xFF0B1226;

    /** Every numeral's tint and outline, left to right. The later of two that overlap covers the earlier completely. */
    void glass(Canvas c, boolean frosted, float linePx) {
        int[] a = frosted ? new int[]{0xF0, 0xA8, 0x75} : new int[]{0xFF, 0xE6, 0x99};
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        Paint wide = new Paint(Paint.ANTI_ALIAS_FLAG);
        wide.setStyle(Paint.Style.STROKE);
        wide.setStrokeWidth(linePx * 2);
        wide.setStrokeJoin(Paint.Join.ROUND);
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF b = new RectF();
        for (int i = 0; i < glyph.length; i++) {
            Path own = new Path(glyph[i]);
            // the outline lies wholly outside the shape
            Path rim = new Path();
            wide.getFillPath(glyph[i], rim);
            rim.op(glyph[i], Path.Op.DIFFERENCE);
            for (int j = i + 1; j < glyph.length; j++) {
                own.op(glyph[j], Path.Op.DIFFERENCE);
                rim.op(glyph[j], Path.Op.DIFFERENCE);
            }
            glyph[i].computeBounds(b, true);
            int[] t = TINT[slot[i]];
            fill.setColor(0xFF000000);
            fill.setShader(new LinearGradient(b.left, b.top, b.right, b.bottom,
                    new int[]{a[0] << 24 | t[0], a[1] << 24 | t[1], a[2] << 24 | t[2]}, AT, Shader.TileMode.CLAMP));
            c.drawPath(own, fill);
            line.setColor(0xFF000000);
            line.setShader(new LinearGradient(b.left, b.top, b.right, b.bottom, LINE, AT, Shader.TileMode.CLAMP));
            c.drawPath(rim, line);
        }
    }

    /** The shadow as a small alpha bitmap: it's soft, so a quarter of the size is plenty. */
    Bitmap shadowBitmap(float margin) {
        Bitmap b = Bitmap.createBitmap(Math.max(1, (int) Math.ceil((w + 2 * margin) / 4)), Math.max(1, (int) Math.ceil((h + 2 * margin) / 4)), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(.25f, .25f);
        c.translate(margin, margin);
        shadow(c);
        return b;
    }

    Bitmap glassBitmap(float margin, boolean frosted, float linePx) {
        Bitmap b = Bitmap.createBitmap(Math.max(1, (int) Math.ceil(w + 2 * margin)), Math.max(1, (int) Math.ceil(h + 2 * margin)), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.translate(margin, margin);
        glass(c, frosted, linePx);
        return b;
    }
}
