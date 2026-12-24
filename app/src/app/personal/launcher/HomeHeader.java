package app.personal.launcher;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import java.util.List;

/**
 * The big clock and the date. Since 5.0 it is a Prism widget (PrismCards.CLOCK) that can be moved,
 * resized, stacked or removed like any other; before that it sat in rows kept at the top of the
 * first Home page (the feed glance card is hidden since 4.0).
 */
final class HomeHeader extends LinearLayout implements FeedDb.Listener {
    private final TextView title, sub;
    private final Steady clock, date;
    private final HomeSurface surface;
    private int gen;

    /**
     * Android's clock sets its text again each time its page comes into view, and with it all of Home is measured
     * in the middle of a swipe. This one only does so when the time has changed.
     */
    private static final class Steady extends TextClock {
        /** Set up. Until then every text counts: turning on capitals, for one, works by setting the same text again. */
        boolean ready;

        Steady(Context c) {
            super(c);
        }

        @Override
        public void setText(CharSequence s, BufferType type) {
            if (ready && s != null && s.toString().equals(String.valueOf(getText()))) return;
            super.setText(s, type);
        }
    }

    HomeHeader(Context c, HomeSurface s) {
        super(c);
        surface = s;
        Pal pal = HomeActivity.I.pal;
        setOrientation(VERTICAL);
        // Duskfall's Prism example: the date in tracked capitals above a centred clock
        setGravity(Gravity.CENTER);
        setPadding(Util.dp(c, 10), 0, Util.dp(c, 10), 0);
        // the soft shadow behind the digits reaches past them; don't cut it off at the edges
        setClipChildren(false);
        setClipToPadding(false);

        date = new Steady(c);
        date.setFormat12Hour("EEEE · MMMM d");
        date.setFormat24Hour("EEEE · MMMM d");
        date.setTextSize(13f);
        date.setAllCaps(true);
        date.setLetterSpacing(0.16f);
        date.setTextColor(Aurora.TEXT);
        date.setTypeface(Fonts.jost(500));
        date.setGravity(Gravity.CENTER);
        date.setIncludeFontPadding(false);
        date.setShadowLayer(Util.dpf(c, 8f), 0, Util.dpf(c, 1f), 0x80000000);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2);
        dlp.bottomMargin = Util.dp(c, 6);
        dlp.gravity = Gravity.CENTER_HORIZONTAL;
        addView(date, dlp);

        clock = new Steady(c);
        clock.setFormat12Hour("h:mm");
        clock.setFormat24Hour("HH:mm");
        clock.setTextSize(70f);
        // Duskfall: the clock is Home's headline, 70sp Jost Light with tabular figures, white (2.1: no gradient on numbers)
        clock.setTypeface(Fonts.clock());
        clock.setTextColor(0xFFFFFFFF);
        clock.setFontFeatureSettings("tnum");
        clock.setGravity(Gravity.CENTER);
        clock.setLetterSpacing(Fonts.clockSpacing());
        clock.setIncludeFontPadding(false);
        clock.setShadowLayer(Util.dpf(c, 10f), 0, Util.dpf(c, 1f), 0x80000000);
        LinearLayout.LayoutParams clockLp = new LinearLayout.LayoutParams(-2, -2);
        clockLp.gravity = Gravity.CENTER_HORIZONTAL;
        addView(clock, clockLp);
        date.ready = clock.ready = true;

        // the clock opens your alarms, the date your calendar
        clock.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.tick(v);
                openClock(getContext());
            }
        });
        date.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.tick(v);
                android.net.Uri u = android.provider.CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
                        .appendPath(String.valueOf(System.currentTimeMillis())).build();
                open(getContext(), new android.content.Intent(android.content.Intent.ACTION_VIEW, u));
            }
        });
        Rows.dim(clock);
        Rows.dim(date);

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(Util.dp(c, 14), Util.dp(c, 11), Util.dp(c, 12), Util.dp(c, 11));
        card.setBackground(Glass.card(c));
        Ui.IconButton ib = new Ui.IconButton(c, Glyphs.RSS, pal.homeAccent, 20f);
        ib.setClickable(false);
        ib.setBackground(Gfx.round(Util.withAlpha(pal.homeAccent, 0x2A), Util.dpf(c, 12f)));
        card.addView(ib, new LinearLayout.LayoutParams(Util.dp(c, 36), Util.dp(c, 36)));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(VERTICAL);
        title = Ui.text(c, "Your feed", 14f, 0xFFF2F6FF, Ui.semibold());
        sub = Ui.ellipsized(c, "Swipe right to read", 12f, 0xB3C9D1E0, null, 1);
        col.addView(title);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.topMargin = Util.dp(c, 2);
        col.addView(sub, slp);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1f);
        clp.leftMargin = Util.dp(c, 12);
        card.addView(col, clp);
        Ui.IconButton chev = new Ui.IconButton(c, Glyphs.CHEVRON, 0x99C9D1E0, 16f);
        chev.setClickable(false);
        card.addView(chev, new LinearLayout.LayoutParams(Util.dp(c, 20), Util.dp(c, 24)));
        Ui.pressable(card);
        card.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.tick(v);
                if (surface != null) surface.showFeed();
            }
        });
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
        cardLp.topMargin = Util.dp(c, 14);
        addView(card, cardLp);
        // 4.0: Home shows only the clock and date; the feed stays one swipe to the right
        card.setVisibility(FEED_CARD ? VISIBLE : GONE);
    }

    /** The phone's clock app, at its alarms. */
    static void openClock(Context c) {
        android.content.pm.PackageManager pm = c.getPackageManager();
        android.content.Intent i = new android.content.Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS);
        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(i);
            return;
        } catch (Exception ignored) {
        }
        // fall back to simply opening a clock app
        String[] pkgs = {"com.android.deskclock", "com.google.android.deskclock", "app.grapheneos.deskclock"};
        for (String p : pkgs) {
            android.content.Intent l = pm.getLaunchIntentForPackage(p);
            if (l != null) {
                open(c, l);
                return;
            }
        }
        Util.toast(c, "No clock app found");
    }

    private static void open(Context c, android.content.Intent i) {
        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(i);
        } catch (Exception e) {
            Util.toast(c, "No app can open this");
        }
    }

    @Override
    protected void onMeasure(int w, int h) {
        Context c = getContext();
        float dp = getResources().getDisplayMetrics().density;
        float room = MeasureSpec.getMode(w) == MeasureSpec.UNSPECIFIED ? 0 : MeasureSpec.getSize(w) - getPaddingLeft() - getPaddingRight();
        // the date keeps to one line, smaller if the widget is narrow or the phone's text is large
        float full = Ui.spPx(c, 13f, 40f), ds = full;
        if (room > 0) {
            android.text.TextPaint tp = new android.text.TextPaint(date.getPaint());
            tp.setTextSize(full);
            float need = tp.measureText(date.getText().toString().toUpperCase(java.util.Locale.getDefault()));
            if (need > room) ds = Math.max(9f * dp, full * room / need * 0.99f);
        }
        if (Math.abs(date.getTextSize() - ds) > 0.5f) date.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, ds);
        // fit the height of the widget and the width of "00:00" in its box
        float byW = room > 0 ? room / 2.9f : Float.MAX_VALUE;
        float byH = (MeasureSpec.getSize(h) - 60f * dp - (ds - 13f * dp) * 1.3f) / 1.22f;
        float size = Math.max(28f * dp, Math.min(Math.min(Ui.spPx(c, 70f, 140f), byW), byH));
        if (Math.abs(clock.getTextSize() - size) > 0.5f) clock.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size);
        super.onMeasure(w, h);
    }

    /** The feed glance card is hidden since 4.0, so Home reads nothing from the feed database. */
    private static final boolean FEED_CARD = false;

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!FEED_CARD) return;
        LauncherApp.I.feedDb.addListener(this);
        refresh();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        LauncherApp.I.feedDb.removeListener(this);
    }

    @Override
    public void onFeedDataChanged() {
        refresh();
    }

    void refresh() {
        final int g = ++gen;
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                FeedDb db = LauncherApp.I.feedDb;
                final boolean any = db.hasFeeds();
                final int count = db.countArticles(FeedDb.UNREAD, 0, null, null, 100);
                final List<Article> un = count == 0 ? new java.util.ArrayList<Article>() : db.articles(FeedDb.UNREAD, 0, null, null, 1);
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (g != gen) return;
                        if (!any) {
                            set(title, "Set up your feed");
                            set(sub, "Swipe right to add sources");
                        } else if (un.isEmpty()) {
                            set(title, "All caught up");
                            set(sub, "Swipe right for your feed");
                        } else {
                            set(title, count > 99 ? "99+ new in your feed" : count + " new in your feed");
                            String t = un.get(0).title;
                            set(sub, t == null || t.length() == 0 ? "Swipe right to read" : t);
                        }
                    }
                });
            }
        });
    }

    /** Sets text only when it differs: setting the same text still lays Home out again. */
    private static void set(android.widget.TextView v, String s) {
        if (!android.text.TextUtils.equals(v.getText(), s)) v.setText(s);
    }
}
