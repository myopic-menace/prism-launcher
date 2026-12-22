package app.personal.launcher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Tiny stroke-icon set drawn on a 24x24 grid (no resources needed). */
public final class Glyphs {
    private Glyphs() {}

    public static final int BACK = 1, CLOSE = 2, REFRESH = 3, BOOKMARK = 4, CHECK = 5, CHECKALL = 6, PLUS = 7,
            SLIDERS = 8, SEARCH = 9, SHARE = 10, OPEN = 11, TRASH = 12, GRID = 13, LIST = 14, MORE = 15,
            RSS = 16, EYEOFF = 17, EYE = 18, TEXT = 19, CHEVRON = 20, ARROWUP = 21, BELL = 22, MOREH = 23,
            PENCIL = 24, IMPORT = 25, EXPORT = 26, WIDGETS = 27, WALLPAPER = 28, INFO = 29, PAGE = 30,
            CLOCK = 31, PHONE = 32, MESSAGE = 33, PIN = 34, BOLT = 35, NOTE = 36, STACK = 37, TIMER = 38,
            PERSON = 39, FOLDER = 40, COPY = 41, LOCK = 42, HOME = 43, VIBRATE = 44, TILT = 45, MUSIC = 46;

    // Glyphs are drawn on the UI thread only, so one set of drawing objects is reused for every
    // call instead of allocating new ones each frame.
    private static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path PATH = new Path(), PATH2 = new Path();
    private static final RectF R = new RectF();

    private static RectF rect(float l, float t, float r, float b) {
        R.set(l, t, r, b);
        return R;
    }

    public static void draw(Canvas c, int g, float cx, float cy, float size, int color, boolean filled) {
        Paint p = P;
        p.reset();
        p.setAntiAlias(true);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.1f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        c.save();
        c.translate(cx - size / 2f, cy - size / 2f);
        float s = size / 24f;
        c.scale(s, s);
        Path path = PATH;
        path.rewind();
        switch (g) {
            case BACK:
                path.moveTo(15, 5); path.lineTo(8, 12); path.lineTo(15, 19);
                c.drawPath(path, p);
                break;
            case CHEVRON:
                path.moveTo(9, 5); path.lineTo(16, 12); path.lineTo(9, 19);
                c.drawPath(path, p);
                break;
            case CLOSE:
                path.moveTo(6, 6); path.lineTo(18, 18); path.moveTo(18, 6); path.lineTo(6, 18);
                c.drawPath(path, p);
                break;
            case PLUS:
                path.moveTo(12, 5); path.lineTo(12, 19); path.moveTo(5, 12); path.lineTo(19, 12);
                c.drawPath(path, p);
                break;
            case CHECK:
                path.moveTo(5, 12.5f); path.lineTo(10, 17.5f); path.lineTo(19, 7);
                c.drawPath(path, p);
                break;
            case CHECKALL:
                path.moveTo(2.5f, 12.5f); path.lineTo(7, 17); path.lineTo(15, 8);
                path.moveTo(11, 16.5f); path.lineTo(12, 17.5f); path.lineTo(21.5f, 7);
                c.drawPath(path, p);
                break;
            case REFRESH:
                c.drawArc(rect(5, 5, 19, 19), 30, 280, false, p);
                path.moveTo(18.8f, 3.8f); path.lineTo(18.8f, 8.8f); path.lineTo(13.8f, 8.8f);
                c.drawPath(path, p);
                break;
            case BOOKMARK:
                path.moveTo(7, 4); path.lineTo(17, 4); path.lineTo(17, 20); path.lineTo(12, 16); path.lineTo(7, 20);
                path.close();
                if (filled) p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawPath(path, p);
                break;
            case SLIDERS:
                path.moveTo(4, 7); path.lineTo(20, 7); path.moveTo(4, 12); path.lineTo(20, 12);
                path.moveTo(4, 17); path.lineTo(20, 17);
                c.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(9, 7, 2.6f, p); c.drawCircle(15, 12, 2.6f, p); c.drawCircle(8, 17, 2.6f, p);
                break;
            case SEARCH:
                c.drawCircle(10.5f, 10.5f, 6f, p);
                path.moveTo(15, 15); path.lineTo(20, 20);
                c.drawPath(path, p);
                break;
            case SHARE:
                path.moveTo(12, 15); path.lineTo(12, 4); path.moveTo(8, 8); path.lineTo(12, 4); path.lineTo(16, 8);
                path.moveTo(7, 11); path.lineTo(5, 11); path.lineTo(5, 20); path.lineTo(19, 20); path.lineTo(19, 11);
                path.lineTo(17, 11);
                c.drawPath(path, p);
                break;
            case OPEN:
                path.moveTo(11, 5); path.lineTo(5, 5); path.lineTo(5, 19); path.lineTo(19, 19); path.lineTo(19, 13);
                path.moveTo(14, 4); path.lineTo(20, 4); path.lineTo(20, 10); path.moveTo(20, 4); path.lineTo(11, 13);
                c.drawPath(path, p);
                break;
            case TRASH:
                path.moveTo(5, 7); path.lineTo(19, 7); path.moveTo(9, 7); path.lineTo(9, 4.5f); path.lineTo(15, 4.5f);
                path.lineTo(15, 7); path.moveTo(7, 7); path.lineTo(8, 20); path.lineTo(16, 20); path.lineTo(17, 7);
                path.moveTo(10.5f, 11); path.lineTo(10.5f, 16); path.moveTo(13.5f, 11); path.lineTo(13.5f, 16);
                c.drawPath(path, p);
                break;
            case GRID:
                c.drawRoundRect(rect(4, 4, 10.5f, 10.5f), 2, 2, p);
                c.drawRoundRect(rect(13.5f, 4, 20, 10.5f), 2, 2, p);
                c.drawRoundRect(rect(4, 13.5f, 10.5f, 20), 2, 2, p);
                c.drawRoundRect(rect(13.5f, 13.5f, 20, 20), 2, 2, p);
                break;
            case WIDGETS:
                c.drawRoundRect(rect(4, 4, 11, 11), 2, 2, p);
                c.drawRoundRect(rect(4, 14, 11, 20), 2, 2, p);
                c.drawRoundRect(rect(14, 14, 20, 20), 2, 2, p);
                path.moveTo(17, 3.5f); path.lineTo(17, 10.5f); path.moveTo(13.5f, 7); path.lineTo(20.5f, 7);
                c.drawPath(path, p);
                break;
            case LIST:
                path.moveTo(4, 6.5f); path.lineTo(20, 6.5f); path.moveTo(4, 12); path.lineTo(20, 12);
                path.moveTo(4, 17.5f); path.lineTo(14, 17.5f);
                c.drawPath(path, p);
                break;
            case MORE:
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(12, 5.5f, 1.8f, p); c.drawCircle(12, 12, 1.8f, p); c.drawCircle(12, 18.5f, 1.8f, p);
                break;
            case MOREH:
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(5.5f, 12, 1.8f, p); c.drawCircle(12, 12, 1.8f, p); c.drawCircle(18.5f, 12, 1.8f, p);
                break;
            case RSS:
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(6, 18, 2f, p);
                p.setStyle(Paint.Style.STROKE);
                c.drawArc(rect(-1, 11, 13, 25), -90, 90, false, p);
                c.drawArc(rect(-7, 5, 19, 31), -90, 90, false, p);
                break;
            case EYE:
            case EYEOFF:
                path.moveTo(2.5f, 12); path.quadTo(12, 3.5f, 21.5f, 12); path.quadTo(12, 20.5f, 2.5f, 12);
                c.drawPath(path, p);
                c.drawCircle(12, 12, 3f, p);
                if (g == EYEOFF) {
                    Path sl = PATH2;
                    sl.rewind();
                    sl.moveTo(4.5f, 4.5f); sl.lineTo(19.5f, 19.5f);
                    c.drawPath(sl, p);
                }
                break;
            case TEXT:
                p.setStyle(Paint.Style.FILL);
                p.setTextSize(16f);
                p.setFakeBoldText(true);
                c.drawText("Aa", 2.5f, 17f, p);
                break;
            case ARROWUP:
                path.moveTo(12, 19); path.lineTo(12, 5); path.moveTo(6, 11); path.lineTo(12, 5); path.lineTo(18, 11);
                c.drawPath(path, p);
                break;
            case BELL:
                path.moveTo(5.5f, 17); path.lineTo(18.5f, 17); path.lineTo(17, 15); path.lineTo(17, 10.5f);
                path.cubicTo(17, 7.5f, 14.8f, 5.5f, 12, 5.5f); path.cubicTo(9.2f, 5.5f, 7, 7.5f, 7, 10.5f);
                path.lineTo(7, 15); path.close();
                c.drawPath(path, p);
                Path cl = PATH2;
                cl.rewind();
                cl.moveTo(10, 19.8f); cl.quadTo(12, 21.6f, 14, 19.8f);
                c.drawPath(cl, p);
                break;
            case PENCIL:
                path.moveTo(5, 19); path.lineTo(6, 14.5f); path.lineTo(15.5f, 5); path.lineTo(19, 8.5f);
                path.lineTo(9.5f, 18); path.close();
                c.drawPath(path, p);
                break;
            case IMPORT:
                path.moveTo(12, 4); path.lineTo(12, 15); path.moveTo(8, 11.5f); path.lineTo(12, 15.5f);
                path.lineTo(16, 11.5f); path.moveTo(5, 18); path.lineTo(19, 18);
                c.drawPath(path, p);
                break;
            case EXPORT:
                path.moveTo(12, 15); path.lineTo(12, 4); path.moveTo(8, 7.5f); path.lineTo(12, 3.5f);
                path.lineTo(16, 7.5f); path.moveTo(5, 18); path.lineTo(19, 18);
                c.drawPath(path, p);
                break;
            case WALLPAPER:
                c.drawRoundRect(rect(4, 4, 20, 20), 3, 3, p);
                path.moveTo(4, 16); path.lineTo(9, 11); path.lineTo(13, 15); path.lineTo(16, 12); path.lineTo(20, 16);
                c.drawPath(path, p);
                c.drawCircle(15.5f, 8.5f, 1.4f, p);
                break;
            case INFO:
                c.drawCircle(12, 12, 8.5f, p);
                path.moveTo(12, 11); path.lineTo(12, 16.5f);
                c.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(12, 7.8f, 1.3f, p);
                break;
            case PAGE:
                c.drawRoundRect(rect(6, 3.5f, 18, 20.5f), 2.5f, 2.5f, p);
                path.moveTo(9, 8.5f); path.lineTo(15, 8.5f); path.moveTo(9, 12.5f); path.lineTo(15, 12.5f);
                c.drawPath(path, p);
                break;
            case CLOCK:
                c.drawCircle(12, 12, 8.5f, p);
                path.moveTo(12, 7); path.lineTo(12, 12); path.lineTo(15.5f, 14);
                c.drawPath(path, p);
                break;
            case MUSIC:
                c.drawCircle(7.5f, 17.5f, 2.6f, p);
                c.drawCircle(16.5f, 15.5f, 2.6f, p);
                c.drawLine(10.1f, 17.5f, 10.1f, 6.2f, p);
                c.drawLine(19.1f, 15.5f, 19.1f, 4.2f, p);
                c.drawLine(10.1f, 6.2f, 19.1f, 4.2f, p);
                break;
            case TIMER:
                c.drawCircle(12, 13.5f, 7.5f, p);
                path.moveTo(10, 3.5f); path.lineTo(14, 3.5f); path.moveTo(12, 13.5f); path.lineTo(12, 9.5f);
                path.moveTo(18, 6.5f); path.lineTo(19.5f, 5);
                c.drawPath(path, p);
                break;
            case PHONE:
                path.moveTo(6.5f, 4); path.lineTo(9.5f, 4); path.lineTo(11, 8); path.lineTo(9, 9.5f);
                path.cubicTo(10, 11.8f, 12.2f, 14, 14.5f, 15); path.lineTo(16, 13); path.lineTo(20, 14.5f);
                path.lineTo(20, 17.5f); path.cubicTo(20, 19, 18.8f, 20, 17.5f, 20);
                path.cubicTo(10.5f, 19.5f, 4.5f, 13.5f, 4, 6.5f); path.cubicTo(4, 5.2f, 5, 4, 6.5f, 4);
                path.close();
                c.drawPath(path, p);
                break;
            case MESSAGE:
                path.moveTo(5, 5.5f); path.lineTo(19, 5.5f); path.quadTo(20.5f, 5.5f, 20.5f, 7);
                path.lineTo(20.5f, 15); path.quadTo(20.5f, 16.5f, 19, 16.5f); path.lineTo(10, 16.5f);
                path.lineTo(6, 20); path.lineTo(6, 16.5f); path.lineTo(5, 16.5f); path.quadTo(3.5f, 16.5f, 3.5f, 15);
                path.lineTo(3.5f, 7); path.quadTo(3.5f, 5.5f, 5, 5.5f); path.close();
                c.drawPath(path, p);
                break;
            case PIN:
                path.moveTo(12, 21); path.cubicTo(12, 21, 5.5f, 14.5f, 5.5f, 9.5f);
                path.cubicTo(5.5f, 5.9f, 8.4f, 3, 12, 3); path.cubicTo(15.6f, 3, 18.5f, 5.9f, 18.5f, 9.5f);
                path.cubicTo(18.5f, 14.5f, 12, 21, 12, 21); path.close();
                c.drawPath(path, p);
                c.drawCircle(12, 9.5f, 2.4f, p);
                break;
            case BOLT:
                path.moveTo(13, 3); path.lineTo(5.5f, 13.5f); path.lineTo(11.5f, 13.5f); path.lineTo(10.5f, 21);
                path.lineTo(18.5f, 10); path.lineTo(12.5f, 10); path.close();
                if (filled) p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawPath(path, p);
                break;
            case NOTE:
                c.drawRoundRect(rect(5, 4, 19, 20), 3, 3, p);
                path.moveTo(8.5f, 9); path.lineTo(15.5f, 9); path.moveTo(8.5f, 12.5f); path.lineTo(15.5f, 12.5f);
                path.moveTo(8.5f, 16); path.lineTo(12.5f, 16);
                c.drawPath(path, p);
                break;
            case STACK:
                c.drawRoundRect(rect(5, 8, 19, 20), 3, 3, p);
                path.moveTo(7, 5.5f); path.lineTo(17, 5.5f); path.moveTo(9, 3); path.lineTo(15, 3);
                c.drawPath(path, p);
                break;
            case PERSON:
                c.drawCircle(12, 8.2f, 3.9f, p);
                path.moveTo(4.8f, 20); path.cubicTo(5.4f, 16.4f, 8.2f, 14.8f, 12, 14.8f);
                path.cubicTo(15.8f, 14.8f, 18.6f, 16.4f, 19.2f, 20);
                c.drawPath(path, p);
                break;
            case FOLDER:
                path.moveTo(5.5f, 5); path.lineTo(9.6f, 5); path.lineTo(11.8f, 7.4f); path.lineTo(18.5f, 7.4f);
                path.quadTo(20.5f, 7.4f, 20.5f, 9.4f); path.lineTo(20.5f, 17); path.quadTo(20.5f, 19, 18.5f, 19);
                path.lineTo(5.5f, 19); path.quadTo(3.5f, 19, 3.5f, 17); path.lineTo(3.5f, 7);
                path.quadTo(3.5f, 5, 5.5f, 5); path.close();
                c.drawPath(path, p);
                break;
            case COPY:
                c.drawRoundRect(rect(8.5f, 8.5f, 20, 20), 2.5f, 2.5f, p);
                path.moveTo(5.5f, 15.5f); path.quadTo(4, 15.5f, 4, 14); path.lineTo(4, 6); path.quadTo(4, 4, 6, 4);
                path.lineTo(14, 4); path.quadTo(15.5f, 4, 15.5f, 5.5f);
                c.drawPath(path, p);
                break;
            case LOCK:
                c.drawRoundRect(rect(5, 10.5f, 19, 20.5f), 2.5f, 2.5f, p);
                path.moveTo(8, 10.5f); path.lineTo(8, 7.5f); path.cubicTo(8, 5.2f, 9.6f, 3.5f, 12, 3.5f);
                path.cubicTo(14.4f, 3.5f, 16, 5.2f, 16, 7.5f); path.lineTo(16, 10.5f);
                c.drawPath(path, p);
                break;
            case HOME:
                path.moveTo(3.8f, 11); path.lineTo(12, 4); path.lineTo(20.2f, 11);
                path.moveTo(6, 9.6f); path.lineTo(6, 20); path.lineTo(18, 20); path.lineTo(18, 9.6f);
                c.drawPath(path, p);
                break;
            case VIBRATE:
                c.drawRoundRect(rect(8, 4, 16, 20), 2.2f, 2.2f, p);
                path.moveTo(4.8f, 9); path.lineTo(4.8f, 15); path.moveTo(2, 10.8f); path.lineTo(2, 13.2f);
                path.moveTo(19.2f, 9); path.lineTo(19.2f, 15); path.moveTo(22, 10.8f); path.lineTo(22, 13.2f);
                c.drawPath(path, p);
                break;
            case TILT:
                c.save();
                c.rotate(18, 12, 12);
                c.drawRoundRect(rect(7.5f, 4, 16.5f, 20), 2.2f, 2.2f, p);
                c.restore();
                path.moveTo(3, 14.5f); path.quadTo(2.6f, 17.6f, 4.6f, 20); path.moveTo(21, 9.5f); path.quadTo(21.4f, 6.4f, 19.4f, 4);
                c.drawPath(path, p);
                break;
            default:
                break;
        }
        c.restore();
    }
}
