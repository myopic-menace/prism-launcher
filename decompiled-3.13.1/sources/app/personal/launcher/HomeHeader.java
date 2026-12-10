package app.personal.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.provider.CalendarContract;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;
import app.personal.launcher.FeedDb;
import app.personal.launcher.Ui;
import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
final class HomeHeader extends LinearLayout implements FeedDb.Listener {
    private final TextClock clock;
    private int gen;
    private final TextView sub;
    private final HomeSurface surface;
    private final TextView title;

    HomeHeader(Context context, HomeSurface homeSurface) {
        super(context);
        this.surface = homeSurface;
        Pal pal = HomeActivity.I.pal;
        setOrientation(1);
        setGravity(16);
        setPadding(Util.dp(context, 10.0f), 0, Util.dp(context, 10.0f), 0);
        this.clock = new TextClock(context);
        this.clock.setFormat12Hour("h:mm");
        this.clock.setFormat24Hour("HH:mm");
        this.clock.setTextSize(78.0f);
        this.clock.setTypeface(Fonts.clock());
        this.clock.setTextColor(-722945);
        this.clock.setLetterSpacing(Fonts.clockSpacing());
        this.clock.setIncludeFontPadding(false);
        this.clock.setShadowLayer(Util.dpf(context, 8.0f), 0.0f, Util.dpf(context, 1.0f), 1711276032);
        addView(this.clock, new LinearLayout.LayoutParams(-2, -2));
        TextClock textClock = new TextClock(context);
        textClock.setFormat12Hour("EEEE, MMM d");
        textClock.setFormat24Hour("EEEE, MMM d");
        textClock.setTextSize(13.0f);
        textClock.setTextColor(pal.homeAccent);
        textClock.setTypeface(Ui.semibold());
        textClock.setLetterSpacing(0.06f);
        textClock.setAllCaps(true);
        textClock.setIncludeFontPadding(false);
        textClock.setShadowLayer(Util.dpf(context, 6.0f), 0.0f, Util.dpf(context, 1.0f), 1711276032);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.topMargin = Util.dp(context, 4.0f);
        addView(textClock, layoutParams);
        this.clock.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.HomeHeader.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Util.tick(view);
                HomeHeader.this.openClock();
            }
        });
        textClock.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.HomeHeader.2
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Util.tick(view);
                HomeHeader.this.open(new Intent("android.intent.action.VIEW", CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(String.valueOf(System.currentTimeMillis())).build()));
            }
        });
        Rows.dim(this.clock);
        Rows.dim(textClock);
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(16);
        linearLayout.setPadding(Util.dp(context, 14.0f), Util.dp(context, 11.0f), Util.dp(context, 12.0f), Util.dp(context, 11.0f));
        linearLayout.setBackground(new GlassDrawable(1075059240, 872415231, Util.dpf(context, 0.8f), Util.dpf(context, 20.0f)));
        Ui.IconButton iconButton = new Ui.IconButton(context, 16, pal.homeAccent, 20.0f);
        iconButton.setClickable(false);
        iconButton.setBackground(Gfx.round(Util.withAlpha(pal.homeAccent, 42), Util.dpf(context, 12.0f)));
        linearLayout.addView(iconButton, new LinearLayout.LayoutParams(Util.dp(context, 36.0f), Util.dp(context, 36.0f)));
        LinearLayout linearLayout2 = new LinearLayout(context);
        linearLayout2.setOrientation(1);
        this.title = Ui.text(context, "Your feed", 14.0f, -854273, Ui.semibold());
        this.sub = Ui.ellipsized(context, "Swipe right to read", 12.0f, -1278619168, null, 1);
        linearLayout2.addView(this.title);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams2.topMargin = Util.dp(context, 2.0f);
        linearLayout2.addView(this.sub, layoutParams2);
        LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(0, -2, 1.0f);
        layoutParams3.leftMargin = Util.dp(context, 12.0f);
        linearLayout.addView(linearLayout2, layoutParams3);
        Ui.IconButton iconButton2 = new Ui.IconButton(context, 20, -1714826784, 16.0f);
        iconButton2.setClickable(false);
        linearLayout.addView(iconButton2, new LinearLayout.LayoutParams(Util.dp(context, 20.0f), Util.dp(context, 24.0f)));
        Ui.pressable(linearLayout);
        linearLayout.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.HomeHeader.3
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Util.tick(view);
                HomeHeader.this.surface.showFeed();
            }
        });
        LinearLayout.LayoutParams layoutParams4 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams4.topMargin = Util.dp(context, 14.0f);
        addView(linearLayout, layoutParams4);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void open(Intent intent) {
        intent.addFlags(268435456);
        try {
            getContext().startActivity(intent);
        } catch (Exception e) {
            Util.toast(getContext(), "No app can open this");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openClock() {
        PackageManager packageManager = getContext().getPackageManager();
        Intent intent = new Intent("android.intent.action.SHOW_ALARMS");
        intent.addFlags(268435456);
        try {
            getContext().startActivity(intent);
        } catch (Exception e) {
            for (String str : new String[]{"com.android.deskclock", "com.google.android.deskclock", "app.grapheneos.deskclock"}) {
                Intent launchIntentForPackage = packageManager.getLaunchIntentForPackage(str);
                if (launchIntentForPackage != null) {
                    open(launchIntentForPackage);
                    return;
                }
            }
            Util.toast(getContext(), "No clock app found");
        }
    }

    @Override // android.view.ViewGroup, android.view.View
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        LauncherApp.I.feedDb.addListener(this);
        refresh();
    }

    @Override // android.view.ViewGroup, android.view.View
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        LauncherApp.I.feedDb.removeListener(this);
    }

    @Override // app.personal.launcher.FeedDb.Listener
    public void onFeedDataChanged() {
        refresh();
    }

    @Override // android.widget.LinearLayout, android.view.View
    protected void onMeasure(int i, int i2) {
        float max = Math.max(40.0f, Math.min(72.0f, ((View.MeasureSpec.getSize(i2) / getResources().getDisplayMetrics().density) - 96.0f) / 1.22f));
        if (Math.abs((this.clock.getTextSize() / getResources().getDisplayMetrics().scaledDensity) - max) > 0.5f) {
            this.clock.setTextSize(max);
        }
        super.onMeasure(i, i2);
    }

    void refresh() {
        final int i = this.gen + 1;
        this.gen = i;
        LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.HomeHeader.4
            @Override // java.lang.Runnable
            public void run() {
                FeedDb feedDb = LauncherApp.I.feedDb;
                final boolean hasFeeds = feedDb.hasFeeds();
                final int countArticles = feedDb.countArticles(FeedDb.UNREAD, 0L, null, null, 99);
                final List<Article> arrayList = countArticles == 0 ? new ArrayList<>() : feedDb.articles(FeedDb.UNREAD, 0L, null, null, 1);
                LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.HomeHeader.4.1
                    @Override // java.lang.Runnable
                    public void run() {
                        if (i != HomeHeader.this.gen) {
                            return;
                        }
                        if (!hasFeeds) {
                            HomeHeader.this.title.setText("Set up your feed");
                            HomeHeader.this.sub.setText("Swipe right to add sources");
                            return;
                        }
                        if (arrayList.isEmpty()) {
                            HomeHeader.this.title.setText("All caught up");
                            HomeHeader.this.sub.setText("Swipe right for your feed");
                            return;
                        }
                        HomeHeader.this.title.setText(countArticles >= 99 ? "99+ new in your feed" : countArticles + " new in your feed");
                        String str = ((Article) arrayList.get(0)).title;
                        TextView textView = HomeHeader.this.sub;
                        if (str == null || str.length() == 0) {
                            str = "Swipe right to read";
                        }
                        textView.setText(str);
                    }
                });
            }
        });
    }
}
