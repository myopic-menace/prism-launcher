package app.personal.launcher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/* loaded from: classes.dex */
public final class Glyphs {
    public static final int ARROWUP = 21;
    public static final int BACK = 1;
    public static final int BELL = 22;
    public static final int BOLT = 35;
    public static final int BOOKMARK = 4;
    public static final int CHECK = 5;
    public static final int CHECKALL = 6;
    public static final int CHEVRON = 20;
    public static final int CLOCK = 31;
    public static final int CLOSE = 2;
    public static final int EXPORT = 26;
    public static final int EYE = 18;
    public static final int EYEOFF = 17;
    public static final int GRID = 13;
    public static final int IMPORT = 25;
    public static final int INFO = 29;
    public static final int LIST = 14;
    public static final int MESSAGE = 33;
    public static final int MORE = 15;
    public static final int MOREH = 23;
    public static final int NOTE = 36;
    public static final int OPEN = 11;
    public static final int PAGE = 30;
    public static final int PENCIL = 24;
    public static final int PHONE = 32;
    public static final int PIN = 34;
    public static final int PLUS = 7;
    public static final int REFRESH = 3;
    public static final int RSS = 16;
    public static final int SEARCH = 9;
    public static final int SHARE = 10;
    public static final int SLIDERS = 8;
    public static final int STACK = 37;
    public static final int TEXT = 19;
    public static final int TIMER = 38;
    public static final int TRASH = 12;
    public static final int WALLPAPER = 28;
    public static final int WIDGETS = 27;
    private static final Paint P = new Paint(1);
    private static final Path PATH = new Path();
    private static final Path PATH2 = new Path();
    private static final RectF R = new RectF();

    private Glyphs() {
    }

    public static void draw(Canvas canvas, int i, float f, float f2, float f3, int i2, boolean z) {
        Paint paint = P;
        paint.reset();
        paint.setAntiAlias(true);
        paint.setColor(i2);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.0f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        canvas.save();
        canvas.translate(f - (f3 / 2.0f), f2 - (f3 / 2.0f));
        float f4 = f3 / 24.0f;
        canvas.scale(f4, f4);
        Path path = PATH;
        path.rewind();
        switch (i) {
            case 1:
                path.moveTo(15.0f, 5.0f);
                path.lineTo(8.0f, 12.0f);
                path.lineTo(15.0f, 19.0f);
                canvas.drawPath(path, paint);
                break;
            case 2:
                path.moveTo(6.0f, 6.0f);
                path.lineTo(18.0f, 18.0f);
                path.moveTo(18.0f, 6.0f);
                path.lineTo(6.0f, 18.0f);
                canvas.drawPath(path, paint);
                break;
            case 3:
                canvas.drawArc(rect(5.0f, 5.0f, 19.0f, 19.0f), 30.0f, 280.0f, false, paint);
                path.moveTo(18.8f, 3.8f);
                path.lineTo(18.8f, 8.8f);
                path.lineTo(13.8f, 8.8f);
                canvas.drawPath(path, paint);
                break;
            case 4:
                path.moveTo(7.0f, 4.0f);
                path.lineTo(17.0f, 4.0f);
                path.lineTo(17.0f, 20.0f);
                path.lineTo(12.0f, 16.0f);
                path.lineTo(7.0f, 20.0f);
                path.close();
                if (z) {
                    paint.setStyle(Paint.Style.FILL_AND_STROKE);
                }
                canvas.drawPath(path, paint);
                break;
            case 5:
                path.moveTo(5.0f, 12.5f);
                path.lineTo(10.0f, 17.5f);
                path.lineTo(19.0f, 7.0f);
                canvas.drawPath(path, paint);
                break;
            case 6:
                path.moveTo(2.5f, 12.5f);
                path.lineTo(7.0f, 17.0f);
                path.lineTo(15.0f, 8.0f);
                path.moveTo(11.0f, 16.5f);
                path.lineTo(12.0f, 17.5f);
                path.lineTo(21.5f, 7.0f);
                canvas.drawPath(path, paint);
                break;
            case 7:
                path.moveTo(12.0f, 5.0f);
                path.lineTo(12.0f, 19.0f);
                path.moveTo(5.0f, 12.0f);
                path.lineTo(19.0f, 12.0f);
                canvas.drawPath(path, paint);
                break;
            case 8:
                path.moveTo(4.0f, 7.0f);
                path.lineTo(20.0f, 7.0f);
                path.moveTo(4.0f, 12.0f);
                path.lineTo(20.0f, 12.0f);
                path.moveTo(4.0f, 17.0f);
                path.lineTo(20.0f, 17.0f);
                canvas.drawPath(path, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(9.0f, 7.0f, 2.6f, paint);
                canvas.drawCircle(15.0f, 12.0f, 2.6f, paint);
                canvas.drawCircle(8.0f, 17.0f, 2.6f, paint);
                break;
            case 9:
                canvas.drawCircle(10.5f, 10.5f, 6.0f, paint);
                path.moveTo(15.0f, 15.0f);
                path.lineTo(20.0f, 20.0f);
                canvas.drawPath(path, paint);
                break;
            case 10:
                path.moveTo(12.0f, 15.0f);
                path.lineTo(12.0f, 4.0f);
                path.moveTo(8.0f, 8.0f);
                path.lineTo(12.0f, 4.0f);
                path.lineTo(16.0f, 8.0f);
                path.moveTo(7.0f, 11.0f);
                path.lineTo(5.0f, 11.0f);
                path.lineTo(5.0f, 20.0f);
                path.lineTo(19.0f, 20.0f);
                path.lineTo(19.0f, 11.0f);
                path.lineTo(17.0f, 11.0f);
                canvas.drawPath(path, paint);
                break;
            case 11:
                path.moveTo(11.0f, 5.0f);
                path.lineTo(5.0f, 5.0f);
                path.lineTo(5.0f, 19.0f);
                path.lineTo(19.0f, 19.0f);
                path.lineTo(19.0f, 13.0f);
                path.moveTo(14.0f, 4.0f);
                path.lineTo(20.0f, 4.0f);
                path.lineTo(20.0f, 10.0f);
                path.moveTo(20.0f, 4.0f);
                path.lineTo(11.0f, 13.0f);
                canvas.drawPath(path, paint);
                break;
            case TRASH /* 12 */:
                path.moveTo(5.0f, 7.0f);
                path.lineTo(19.0f, 7.0f);
                path.moveTo(9.0f, 7.0f);
                path.lineTo(9.0f, 4.5f);
                path.lineTo(15.0f, 4.5f);
                path.lineTo(15.0f, 7.0f);
                path.moveTo(7.0f, 7.0f);
                path.lineTo(8.0f, 20.0f);
                path.lineTo(16.0f, 20.0f);
                path.lineTo(17.0f, 7.0f);
                path.moveTo(10.5f, 11.0f);
                path.lineTo(10.5f, 16.0f);
                path.moveTo(13.5f, 11.0f);
                path.lineTo(13.5f, 16.0f);
                canvas.drawPath(path, paint);
                break;
            case GRID /* 13 */:
                canvas.drawRoundRect(rect(4.0f, 4.0f, 10.5f, 10.5f), 2.0f, 2.0f, paint);
                canvas.drawRoundRect(rect(13.5f, 4.0f, 20.0f, 10.5f), 2.0f, 2.0f, paint);
                canvas.drawRoundRect(rect(4.0f, 13.5f, 10.5f, 20.0f), 2.0f, 2.0f, paint);
                canvas.drawRoundRect(rect(13.5f, 13.5f, 20.0f, 20.0f), 2.0f, 2.0f, paint);
                break;
            case LIST /* 14 */:
                path.moveTo(4.0f, 6.5f);
                path.lineTo(20.0f, 6.5f);
                path.moveTo(4.0f, 12.0f);
                path.lineTo(20.0f, 12.0f);
                path.moveTo(4.0f, 17.5f);
                path.lineTo(14.0f, 17.5f);
                canvas.drawPath(path, paint);
                break;
            case MORE /* 15 */:
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(12.0f, 5.5f, 1.8f, paint);
                canvas.drawCircle(12.0f, 12.0f, 1.8f, paint);
                canvas.drawCircle(12.0f, 18.5f, 1.8f, paint);
                break;
            case RSS /* 16 */:
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(6.0f, 18.0f, 2.0f, paint);
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawArc(rect(-1.0f, 11.0f, 13.0f, 25.0f), -90.0f, 90.0f, false, paint);
                canvas.drawArc(rect(-7.0f, 5.0f, 19.0f, 31.0f), -90.0f, 90.0f, false, paint);
                break;
            case EYEOFF /* 17 */:
            case EYE /* 18 */:
                path.moveTo(2.5f, 12.0f);
                path.quadTo(12.0f, 3.5f, 21.5f, 12.0f);
                path.quadTo(12.0f, 20.5f, 2.5f, 12.0f);
                canvas.drawPath(path, paint);
                canvas.drawCircle(12.0f, 12.0f, 3.0f, paint);
                if (i == 17) {
                    Path path2 = PATH2;
                    path2.rewind();
                    path2.moveTo(4.5f, 4.5f);
                    path2.lineTo(19.5f, 19.5f);
                    canvas.drawPath(path2, paint);
                    break;
                }
                break;
            case TEXT /* 19 */:
                paint.setStyle(Paint.Style.FILL);
                paint.setTextSize(16.0f);
                paint.setFakeBoldText(true);
                canvas.drawText("Aa", 2.5f, 17.0f, paint);
                break;
            case CHEVRON /* 20 */:
                path.moveTo(9.0f, 5.0f);
                path.lineTo(16.0f, 12.0f);
                path.lineTo(9.0f, 19.0f);
                canvas.drawPath(path, paint);
                break;
            case ARROWUP /* 21 */:
                path.moveTo(12.0f, 19.0f);
                path.lineTo(12.0f, 5.0f);
                path.moveTo(6.0f, 11.0f);
                path.lineTo(12.0f, 5.0f);
                path.lineTo(18.0f, 11.0f);
                canvas.drawPath(path, paint);
                break;
            case BELL /* 22 */:
                path.moveTo(5.5f, 17.0f);
                path.lineTo(18.5f, 17.0f);
                path.lineTo(17.0f, 15.0f);
                path.lineTo(17.0f, 10.5f);
                path.cubicTo(17.0f, 7.5f, 14.8f, 5.5f, 12.0f, 5.5f);
                path.cubicTo(9.2f, 5.5f, 7.0f, 7.5f, 7.0f, 10.5f);
                path.lineTo(7.0f, 15.0f);
                path.close();
                canvas.drawPath(path, paint);
                Path path3 = PATH2;
                path3.rewind();
                path3.moveTo(10.0f, 19.8f);
                path3.quadTo(12.0f, 21.6f, 14.0f, 19.8f);
                canvas.drawPath(path3, paint);
                break;
            case MOREH /* 23 */:
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(5.5f, 12.0f, 1.8f, paint);
                canvas.drawCircle(12.0f, 12.0f, 1.8f, paint);
                canvas.drawCircle(18.5f, 12.0f, 1.8f, paint);
                break;
            case PENCIL /* 24 */:
                path.moveTo(5.0f, 19.0f);
                path.lineTo(6.0f, 14.5f);
                path.lineTo(15.5f, 5.0f);
                path.lineTo(19.0f, 8.5f);
                path.lineTo(9.5f, 18.0f);
                path.close();
                canvas.drawPath(path, paint);
                break;
            case IMPORT /* 25 */:
                path.moveTo(12.0f, 4.0f);
                path.lineTo(12.0f, 15.0f);
                path.moveTo(8.0f, 11.5f);
                path.lineTo(12.0f, 15.5f);
                path.lineTo(16.0f, 11.5f);
                path.moveTo(5.0f, 18.0f);
                path.lineTo(19.0f, 18.0f);
                canvas.drawPath(path, paint);
                break;
            case EXPORT /* 26 */:
                path.moveTo(12.0f, 15.0f);
                path.lineTo(12.0f, 4.0f);
                path.moveTo(8.0f, 7.5f);
                path.lineTo(12.0f, 3.5f);
                path.lineTo(16.0f, 7.5f);
                path.moveTo(5.0f, 18.0f);
                path.lineTo(19.0f, 18.0f);
                canvas.drawPath(path, paint);
                break;
            case WIDGETS /* 27 */:
                canvas.drawRoundRect(rect(4.0f, 4.0f, 11.0f, 11.0f), 2.0f, 2.0f, paint);
                canvas.drawRoundRect(rect(4.0f, 14.0f, 11.0f, 20.0f), 2.0f, 2.0f, paint);
                canvas.drawRoundRect(rect(14.0f, 14.0f, 20.0f, 20.0f), 2.0f, 2.0f, paint);
                path.moveTo(17.0f, 3.5f);
                path.lineTo(17.0f, 10.5f);
                path.moveTo(13.5f, 7.0f);
                path.lineTo(20.5f, 7.0f);
                canvas.drawPath(path, paint);
                break;
            case WALLPAPER /* 28 */:
                canvas.drawRoundRect(rect(4.0f, 4.0f, 20.0f, 20.0f), 3.0f, 3.0f, paint);
                path.moveTo(4.0f, 16.0f);
                path.lineTo(9.0f, 11.0f);
                path.lineTo(13.0f, 15.0f);
                path.lineTo(16.0f, 12.0f);
                path.lineTo(20.0f, 16.0f);
                canvas.drawPath(path, paint);
                canvas.drawCircle(15.5f, 8.5f, 1.4f, paint);
                break;
            case INFO /* 29 */:
                canvas.drawCircle(12.0f, 12.0f, 8.5f, paint);
                path.moveTo(12.0f, 11.0f);
                path.lineTo(12.0f, 16.5f);
                canvas.drawPath(path, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(12.0f, 7.8f, 1.3f, paint);
                break;
            case PAGE /* 30 */:
                canvas.drawRoundRect(rect(6.0f, 3.5f, 18.0f, 20.5f), 2.5f, 2.5f, paint);
                path.moveTo(9.0f, 8.5f);
                path.lineTo(15.0f, 8.5f);
                path.moveTo(9.0f, 12.5f);
                path.lineTo(15.0f, 12.5f);
                canvas.drawPath(path, paint);
                break;
            case CLOCK /* 31 */:
                canvas.drawCircle(12.0f, 12.0f, 8.5f, paint);
                path.moveTo(12.0f, 7.0f);
                path.lineTo(12.0f, 12.0f);
                path.lineTo(15.5f, 14.0f);
                canvas.drawPath(path, paint);
                break;
            case PHONE /* 32 */:
                path.moveTo(6.5f, 4.0f);
                path.lineTo(9.5f, 4.0f);
                path.lineTo(11.0f, 8.0f);
                path.lineTo(9.0f, 9.5f);
                path.cubicTo(10.0f, 11.8f, 12.2f, 14.0f, 14.5f, 15.0f);
                path.lineTo(16.0f, 13.0f);
                path.lineTo(20.0f, 14.5f);
                path.lineTo(20.0f, 17.5f);
                path.cubicTo(20.0f, 19.0f, 18.8f, 20.0f, 17.5f, 20.0f);
                path.cubicTo(10.5f, 19.5f, 4.5f, 13.5f, 4.0f, 6.5f);
                path.cubicTo(4.0f, 5.2f, 5.0f, 4.0f, 6.5f, 4.0f);
                path.close();
                canvas.drawPath(path, paint);
                break;
            case MESSAGE /* 33 */:
                path.moveTo(5.0f, 5.5f);
                path.lineTo(19.0f, 5.5f);
                path.quadTo(20.5f, 5.5f, 20.5f, 7.0f);
                path.lineTo(20.5f, 15.0f);
                path.quadTo(20.5f, 16.5f, 19.0f, 16.5f);
                path.lineTo(10.0f, 16.5f);
                path.lineTo(6.0f, 20.0f);
                path.lineTo(6.0f, 16.5f);
                path.lineTo(5.0f, 16.5f);
                path.quadTo(3.5f, 16.5f, 3.5f, 15.0f);
                path.lineTo(3.5f, 7.0f);
                path.quadTo(3.5f, 5.5f, 5.0f, 5.5f);
                path.close();
                canvas.drawPath(path, paint);
                break;
            case PIN /* 34 */:
                path.moveTo(12.0f, 21.0f);
                path.cubicTo(12.0f, 21.0f, 5.5f, 14.5f, 5.5f, 9.5f);
                path.cubicTo(5.5f, 5.9f, 8.4f, 3.0f, 12.0f, 3.0f);
                path.cubicTo(15.6f, 3.0f, 18.5f, 5.9f, 18.5f, 9.5f);
                path.cubicTo(18.5f, 14.5f, 12.0f, 21.0f, 12.0f, 21.0f);
                path.close();
                canvas.drawPath(path, paint);
                canvas.drawCircle(12.0f, 9.5f, 2.4f, paint);
                break;
            case BOLT /* 35 */:
                path.moveTo(13.0f, 3.0f);
                path.lineTo(5.5f, 13.5f);
                path.lineTo(11.5f, 13.5f);
                path.lineTo(10.5f, 21.0f);
                path.lineTo(18.5f, 10.0f);
                path.lineTo(12.5f, 10.0f);
                path.close();
                if (z) {
                    paint.setStyle(Paint.Style.FILL_AND_STROKE);
                }
                canvas.drawPath(path, paint);
                break;
            case NOTE /* 36 */:
                canvas.drawRoundRect(rect(5.0f, 4.0f, 19.0f, 20.0f), 3.0f, 3.0f, paint);
                path.moveTo(8.5f, 9.0f);
                path.lineTo(15.5f, 9.0f);
                path.moveTo(8.5f, 12.5f);
                path.lineTo(15.5f, 12.5f);
                path.moveTo(8.5f, 16.0f);
                path.lineTo(12.5f, 16.0f);
                canvas.drawPath(path, paint);
                break;
            case STACK /* 37 */:
                canvas.drawRoundRect(rect(5.0f, 8.0f, 19.0f, 20.0f), 3.0f, 3.0f, paint);
                path.moveTo(7.0f, 5.5f);
                path.lineTo(17.0f, 5.5f);
                path.moveTo(9.0f, 3.0f);
                path.lineTo(15.0f, 3.0f);
                canvas.drawPath(path, paint);
                break;
            case TIMER /* 38 */:
                canvas.drawCircle(12.0f, 13.5f, 7.5f, paint);
                path.moveTo(10.0f, 3.5f);
                path.lineTo(14.0f, 3.5f);
                path.moveTo(12.0f, 13.5f);
                path.lineTo(12.0f, 9.5f);
                path.moveTo(18.0f, 6.5f);
                path.lineTo(19.5f, 5.0f);
                canvas.drawPath(path, paint);
                break;
        }
        canvas.restore();
    }

    private static RectF rect(float f, float f2, float f3, float f4) {
        R.set(f, f2, f3, f4);
        return R;
    }
}
