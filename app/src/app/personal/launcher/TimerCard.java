package app.personal.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The Timer widget: a ring that empties as time passes. Tap to set, pause and carry on ({@link PrismTimer}). */
final class TimerCard extends View implements PrismTimer.Listener {
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint head = new TextPaint(Paint.ANTI_ALIAS_FLAG), num = new TextPaint(Paint.ANTI_ALIAS_FLAG), hint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private boolean sample;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            update();
        }
    };

    TimerCard(Context c) {
        super(c);
        setBackground(Glass.card(c));
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeCap(Paint.Cap.ROUND);
        head.setTypeface(Fonts.jost(500));
        head.setLetterSpacing(0.16f);
        head.setColor(Aurora.ACCENT);
        num.setTypeface(Fonts.jost(300));
        num.setFontFeatureSettings("tnum");
        num.setColor(Aurora.TEXT);
        num.setTextAlign(Paint.Align.CENTER);
        hint.setTypeface(Fonts.jost(400));
        hint.setColor(0xFFC9D1E6);
        hint.setTextAlign(Paint.Align.CENTER);
        setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.tick(v);
                tap();
            }
        });
    }

    void sample() {
        sample = true;
        invalidate();
    }

    private void tap() {
        switch (PrismTimer.state()) {
            case PrismTimer.RUNNING:
                PrismTimer.pause(getContext());
                return;
            case PrismTimer.PAUSED:
                PrismTimer.resume(getContext());
                return;
            case PrismTimer.RINGING:
                PrismTimer.stop(getContext());
                return;
            default:
                set(getContext());
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Glass.follow(this);
        PrismTimer.listen(this);
        update();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        Glass.unfollow(this);
        PrismTimer.forget(this);
        removeCallbacks(tick);
    }

    @Override
    public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        update();
    }

    @Override
    public void onTimer() {
        update();
    }

    /** Once a second while it runs and can be seen; never otherwise. */
    private void update() {
        removeCallbacks(tick);
        invalidate();
        if (sample) return;
        int s = PrismTimer.state();
        long left = PrismTimer.left();
        String n = PrismTimer.name(), what = (n.length() > 0 ? n + " timer" : "Timer") + ". ";
        setContentDescription(s == PrismTimer.IDLE ? what + "Not running. Tap to set" : s == PrismTimer.RINGING ? what + "Time’s up. Tap to stop"
                : what + Commands.describe((int) ((left + 999) / 1000)) + " left. " + (s == PrismTimer.PAUSED ? "Paused. Tap to start" : "Tap to pause"));
        if ((s == PrismTimer.RUNNING || s == PrismTimer.RINGING) && isAttachedToWindow() && isShown()) postDelayed(tick, s == PrismTimer.RINGING ? 1000 : left % 1000 + 10);
    }

    @Override
    protected void onDraw(Canvas c) {
        Context x = getContext();
        float w = getWidth(), h = getHeight(), dp = Util.dpf(x, 1f);
        int s = sample ? PrismTimer.RUNNING : PrismTimer.state();
        long len = sample ? 600000 : PrismTimer.length(), left = sample ? 431000 : PrismTimer.left();
        String name = sample ? "Pasta" : PrismTimer.name();
        boolean wide = w > h * 1.35f; // low and wide: the ring on the left, words beside it
        float pad = Aurora.PAD_DP * dp;
        head.setTextSize(Ui.spPx(x, 12.5f, 17f));
        hint.setTextSize(Ui.spPx(x, 13.5f, 18f));
        String title = (name.length() > 0 ? name : "Timer").toUpperCase(java.util.Locale.getDefault());
        String tip = s == PrismTimer.RUNNING ? "Tap to pause" : s == PrismTimer.PAUSED ? "Tap to start" : s == PrismTimer.RINGING ? "Tap to stop" : "Tap to set";
        float hh = head.getTextSize() * 1.3f, th = hint.getTextSize() * 1.3f;
        boolean tight = !wide && h - 2 * pad - hh - th < 92 * dp; // no room for the words above and below
        float d = wide || tight ? h - 2 * pad : Math.min(136 * dp, h - 2 * pad - hh - th - 14 * dp);
        d = Math.min(d, w - 2 * pad);
        float cx = wide ? pad + d / 2f : w / 2f;
        float cy = wide || tight ? h / 2f : pad + hh + (h - 2 * pad - hh - th) / 2f;
        if (!tight) {
            float tx = wide ? pad + d + 18 * dp : pad, room = w - tx - pad;
            String t = TextUtils.ellipsize(title, head, room, TextUtils.TruncateAt.END).toString();
            hint.setTextAlign(wide ? Paint.Align.LEFT : Paint.Align.CENTER);
            float own = hint.measureText(tip);
            if (own > (wide ? room : w - 2 * pad)) hint.setTextSize(hint.getTextSize() * (wide ? room : w - 2 * pad) / own);
            c.drawText(t, tx, wide ? h / 2f - 4 * dp : pad + head.getTextSize(), head);
            c.drawText(tip, wide ? tx : cx, wide ? h / 2f + hint.getTextSize() + 4 * dp : h - pad - hint.descent(), hint);
        }
        float line = d * 7f / 136f;
        r.set(cx - d / 2f + line / 2f, cy - d / 2f + line / 2f, cx + d / 2f - line / 2f, cy + d / 2f - line / 2f);
        ring.setStrokeWidth(line);
        ring.setShader(null);
        ring.setColor(0x24FFFFFF);
        c.drawOval(r, ring);
        float part = s == PrismTimer.IDLE || s == PrismTimer.RINGING ? 0 : Util.clamp(left / (float) len, 0f, 1f);
        if (part > 0) {
            ring.setColor(0xFF000000);
            ring.setShader(Glass.css(135, r.left, r.top, r.width(), r.height(), Aurora.colors(), new float[]{0f, .55f, 1f}));
            if (s == PrismTimer.PAUSED) ring.setAlpha(0x8C);
            c.drawArc(r, -90, 360 * part, false, ring);
        }
        String t = MusicCard.clock(s == PrismTimer.IDLE ? len : s == PrismTimer.RINGING ? 0 : left + 999);
        num.setTextSize(Math.min(36 * dp * d / (136 * dp), 40 * dp));
        float tw = num.measureText(t), max = d - line * 2 - 12 * dp;
        if (tw > max) num.setTextSize(num.getTextSize() * max / tw);
        num.setAlpha(s == PrismTimer.PAUSED || s == PrismTimer.IDLE ? 0x8C : 0xFF);
        c.drawText(t, cx, cy - (num.ascent() + num.descent()) / 2f, num);
    }

    // ------------------------------------------------------------------ setting it

    /** Six lengths to start at once, or a length of your own, and a name if you like. */
    static void set(final Context c) {
        final HomeActivity act = HomeActivity.I;
        final Pal pal = act.panePal;
        final Sheet s = new Sheet(c, "Timer");
        final EditText name = Prompts.field(c, pal, "Name (optional), like Pasta", "");
        name.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(24)});
        int pad = Util.dp(c, Aurora.PAD_DP);
        final int[] mins = {1, 3, 5, 10, 15, 30};
        LinearLayout row = null;
        for (int i = 0; i < mins.length; i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(c);
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
                rl.setMargins(pad, i == 0 ? Util.dp(c, 4) : Util.dp(c, 10), pad, 0);
                s.body.addView(row, rl);
            }
            final int m = mins[i];
            TextView t = Ui.text(c, m + " min", 16f, pal.text, Fonts.jost(500));
            t.setGravity(Gravity.CENTER);
            t.setBackground(Aurora.quietButton(c));
            t.setContentDescription("Start " + Commands.describe(m * 60));
            Rows.dim(t);
            t.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    Util.tick(v);
                    begin(act, m * 60, name.getText().toString());
                    s.dismiss();
                }
            });
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, Util.dp(c, 54), 1f);
            if (i % 3 > 0) tl.leftMargin = Util.dp(c, 10);
            row.addView(t, tl);
        }
        final EditText own = Prompts.field(c, pal, "Another length: 25, 90s or 1h 30m", "");
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-1, Util.dp(c, 48));
        ol.setMargins(pad, Util.dp(c, 4), pad, 0);
        final LinearLayout in = new LinearLayout(c); // folded up until wanted
        in.setOrientation(LinearLayout.VERTICAL);
        in.addView(own, ol);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-1, Util.dp(c, 48));
        nl.setMargins(pad, Util.dp(c, 10), pad, Util.dp(c, 14));
        in.addView(name, nl);
        LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(-1, -2);
        fl.topMargin = Util.dp(c, 8);
        s.body.addView(Rows.folding(c, pal, 0, "Another length, or a name", null, in, new java.util.HashSet<String>()), fl);
        if (!PrismTimer.canRing(c)) {
            TextView w = Ui.text(c, "Notifications are off for Prism, so the timer can’t ring yet. Prism asks when you start it.", 13.5f, Aurora.LOW, Fonts.jost(400));
            w.setPadding(pad, 0, pad, Util.dp(c, 12));
            s.body.addView(w);
        }
        TextView go = Prompts.primaryButton(c, pal, "Start");
        go.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                int secs = Commands.duration(own.getText().toString().toLowerCase(java.util.Locale.ROOT));
                if (secs <= 0) {
                    Util.toast(c, own.length() == 0 ? "Type a length, or tap one above" : "Try 25, 90s or 1h 30m, up to 24 hours");
                    Prompts.focus(own);
                    return;
                }
                begin(act, secs, name.getText().toString());
                s.dismiss();
            }
        });
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, Util.dp(c, Aurora.BTN_DP));
        gl.setMargins(pad, 0, pad, Util.dp(c, 8));
        in.addView(go, gl);
        int st = PrismTimer.state();
        if (st == PrismTimer.RUNNING || st == PrismTimer.PAUSED) {
            s.row(Glyphs.CLOSE, "Cancel Timer", MusicCard.clock(PrismTimer.left() + 999) + " left", true, new Runnable() {
                @Override
                public void run() {
                    PrismTimer.stop(c);
                }
            });
        }
        s.show();
    }

    private static void begin(HomeActivity act, int secs, String name) {
        PrismTimer.start(act.getApplicationContext(), secs * 1000L, name);
        if (NoteBar.allowed(act)) {
            if (!PrismTimer.canRing(act)) Util.toast(act, "Prism’s Timer notifications are off, so it won’t ring");
        } else act.askNotifications();
    }
}
