package app.personal.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.view.View;

import java.util.Calendar;
import java.util.Locale;

/**
 * The Cut Glass clock widget. Wide, it stands on the wallpaper with the date under it when there's room;
 * two columns wide it sits on a glass card. Redrawn once a minute, never in between.
 */
final class CutClock extends View {
    private String time = "", date = "";
    private CutGlass cut;
    private Bitmap shadow, glass;
    private float margin, x, y;
    private int forScene = -1;
    private boolean card, showDate;
    private final Paint plain = new Paint(Paint.ANTI_ALIAS_FLAG), pic = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Frost.Lined frost = new Frost.Lined(Frost.NUMERAL);
    private final RectF r = new RectF();
    private final BroadcastReceiver minute = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            refresh();
        }
    };

    /** Drawn into a picture for {@link CutGlassWidget}: no card, and no frost, as nobody knows what's behind it. */
    private final boolean alone;

    CutClock(Context c) {
        this(c, false);
    }

    CutClock(Context c, boolean alone) {
        super(c);
        this.alone = alone;
        plain.setColor(CutGlass.PLAIN);
        text.setTypeface(Fonts.jost(500));
        text.setLetterSpacing(0.16f);
        text.setColor(Aurora.TEXT);
        text.setTextAlign(Paint.Align.CENTER);
        text.setShadowLayer(Util.dpf(c, 8f), 0, Util.dpf(c, 1f), 0x99000000);
        setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.tick(v);
                HomeHeader.openClock(getContext());
            }
        });
        read();
    }

    private void read() {
        time = CutGlass.now(getContext());
        date = new java.text.SimpleDateFormat("EEEE · MMMM d", Locale.getDefault()).format(Calendar.getInstance().getTime());
        setContentDescription(android.text.format.DateFormat.getTimeFormat(getContext()).format(Calendar.getInstance().getTime()) + ", " + date);
    }

    void refresh() {
        String t = time, d = date;
        read();
        if (t.equals(time) && d.equals(date)) return;
        make();
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED); // also sent when the 12 or 24 hour setting changes
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        f.addAction(Intent.ACTION_LOCALE_CHANGED);
        getContext().registerReceiver(minute, f, Context.RECEIVER_NOT_EXPORTED);
        Glass.follow(this);
        refresh();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        getContext().unregisterReceiver(minute);
        Glass.unfollow(this);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        make();
    }

    private void make() {
        int w = getWidth(), h = getHeight();
        shadow = glass = null;
        cut = null;
        if (w <= 0 || h <= 0) return;
        Context c = getContext();
        float screen = getResources().getDisplayMetrics().widthPixels, dp = Util.dpf(c, 1f);
        boolean small = !alone && w < screen * 0.62f;
        if (small != card || (small && getBackground() == null)) {
            card = small;
            setBackground(card ? Glass.card(c) : null);
        }
        float room = w - (card ? 32 : 10) * dp, tall = h - (card ? 28 : 16) * dp;
        // the date goes under a wide clock that has the height for both
        float ds = Math.min(Ui.spPx(c, 14f, 22f), 24f * dp), dh = ds + 16 * dp;
        showDate = !card && h >= 150 * dp;
        if (showDate) tall -= dh;
        text.setTextSize(ds);
        float need = text.measureText(date.toUpperCase(Locale.getDefault()));
        if (need > room) text.setTextSize(ds * room / need);
        float size = CutGlass.sizeFor(time) * w / 412f;
        CutGlass g = new CutGlass(time, size);
        float k = Math.min(1f, Math.min(room / g.w, tall / g.h));
        if (card) k = Math.min(room / g.w, tall / g.h);
        if (k != 1f) g = new CutGlass(time, size * k);
        cut = g;
        margin = Math.max(2 * dp, g.size * 0.22f);
        x = (w - g.w) / 2f;
        y = (h - g.h - (showDate ? dh : 0)) / 2f;
        shadow = g.shadowBitmap(margin);
        glass(dp);
    }

    /** The tint is stronger where there's no frost to see through it, so it follows the wallpaper. */
    private void glass(float dp) {
        forScene = !alone && Scenes.active() ? Scenes.current() : -1;
        glass = cut.glassBitmap(margin, forScene >= 0, Math.max(0.8f, Math.min(1.4f, 1.4f * cut.size / (176 * dp) * 1.2f)) * dp);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (cut == null) return;
        int s = !alone && Scenes.active() ? Scenes.current() : -1;
        if ((s >= 0) != (forScene >= 0)) glass(Util.dpf(getContext(), 1f));
        r.set(x - margin, y - margin, x + cut.w + margin, y + cut.h + margin);
        r.right = r.left + shadow.getWidth() * 4;
        r.bottom = r.top + shadow.getHeight() * 4;
        c.drawBitmap(shadow, null, r, pic);
        c.save();
        c.translate(x, y);
        if (!alone && frost.place(this, x, y)) c.drawPath(cut.all, frost.paint);
        else c.drawPath(cut.all, plain);
        c.restore();
        c.drawBitmap(glass, x - margin, y - margin, null);
        if (showDate) {
            c.drawText(date.toUpperCase(Locale.getDefault()), getWidth() / 2f, y + cut.h + Util.dpf(getContext(), 14f) + text.getTextSize(), text);
        }
    }
}
