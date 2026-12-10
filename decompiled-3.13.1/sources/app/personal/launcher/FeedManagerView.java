package app.personal.launcher;

import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.personal.launcher.FeedDb;
import app.personal.launcher.FeedFetcher;
import app.personal.launcher.Prompts;
import app.personal.launcher.Rows;
import app.personal.launcher.Ui;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;

/* loaded from: classes.dex */
public class FeedManagerView extends ListPane implements FeedDb.Listener {
    public static final int REQ_EXPORT = 202;
    public static final int REQ_IMPORT = 201;
    private int buildGen;
    private static final String[][] SUGGESTED = {new String[]{"Hacker News", "https://news.ycombinator.com/rss"}, new String[]{"Ars Technica", "https://feeds.arstechnica.com/arstechnica/index"}, new String[]{"The Verge", "https://www.theverge.com/rss/index.xml"}, new String[]{"GrapheneOS releases", "https://grapheneos.org/releases.atom"}, new String[]{"BBC News", "https://feeds.bbci.co.uk/news/rss.xml"}, new String[]{"NASA Breaking News", "https://www.nasa.gov/rss/dyn/breaking_news.rss"}};
    private static final int[] INTERVALS = {15, 30, 60, 180, 360, 720, 0};
    private static final String[] INTERVAL_NAMES = {"15 minutes", "30 minutes", "Hourly", "Every 3 hours", "Every 6 hours", "Every 12 hours", "Manual only"};
    private static final int[] KEEP = {7, 14, 30, 45, 90, 180, 365, 0};
    private static final String[] KEEP_NAMES = {"1 week", "2 weeks", "1 month", "45 days", "3 months", "6 months", "1 year", "Forever"};

    /* renamed from: app.personal.launcher.FeedManagerView$25, reason: invalid class name */
    class AnonymousClass25 implements Runnable {
        final /* synthetic */ Context val$c;
        final /* synthetic */ FeedDb val$db;
        final /* synthetic */ Feed val$f;

        AnonymousClass25(Context context, Feed feed, FeedDb feedDb) {
            this.val$c = context;
            this.val$f = feed;
            this.val$db = feedDb;
        }

        @Override // java.lang.Runnable
        public void run() {
            Prompts.confirm(this.val$c, "Unsubscribe?", "“" + this.val$f.displayTitle() + "” and its articles will be removed from this device.", "Unsubscribe", new Runnable() { // from class: app.personal.launcher.FeedManagerView.25.1
                @Override // java.lang.Runnable
                public void run() {
                    LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.FeedManagerView.25.1.1
                        @Override // java.lang.Runnable
                        public void run() {
                            AnonymousClass25.this.val$db.deleteFeed(AnonymousClass25.this.val$f.id);
                        }
                    });
                }
            }).show();
        }
    }

    /* renamed from: app.personal.launcher.FeedManagerView$30, reason: invalid class name */
    class AnonymousClass30 implements Runnable {
        final /* synthetic */ boolean[] val$busy;
        final /* synthetic */ EditText val$f;
        final /* synthetic */ TextView val$go;
        final /* synthetic */ TextView val$msg;
        final /* synthetic */ Sheet val$s;

        AnonymousClass30(EditText editText, boolean[] zArr, TextView textView, TextView textView2, Sheet sheet) {
            this.val$f = editText;
            this.val$busy = zArr;
            this.val$go = textView;
            this.val$msg = textView2;
            this.val$s = sheet;
        }

        @Override // java.lang.Runnable
        public void run() {
            final String trim = this.val$f.getText().toString().trim();
            if (trim.length() == 0 || this.val$busy[0]) {
                return;
            }
            this.val$busy[0] = true;
            this.val$go.setText("Looking for a feed…");
            this.val$go.setAlpha(0.6f);
            this.val$msg.setTextColor(FeedManagerView.this.pal.text3);
            LauncherApp.I.net.execute(new Runnable() { // from class: app.personal.launcher.FeedManagerView.30.1
                @Override // java.lang.Runnable
                public void run() {
                    try {
                        final FeedFetcher.Found discover = FeedFetcher.discover(trim);
                        FeedDb feedDb = LauncherApp.I.feedDb;
                        Feed feed = feedDb.feed(feedDb.addFeed(discover.feedUrl, discover.result.title, discover.result.siteUrl, null, discover.result.iconUrl));
                        if (feed != null) {
                            FeedSync.refreshFeed(FeedManagerView.this.getContext(), feed, false);
                        }
                        feedDb.changed();
                        LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.FeedManagerView.30.1.1
                            @Override // java.lang.Runnable
                            public void run() {
                                AnonymousClass30.this.val$s.dismiss();
                                Util.toast(FeedManagerView.this.getContext(), "Added " + (discover.result.title != null ? discover.result.title : Util.host(discover.feedUrl)));
                            }
                        });
                    } catch (Exception e) {
                        LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.FeedManagerView.30.1.2
                            @Override // java.lang.Runnable
                            public void run() {
                                AnonymousClass30.this.val$busy[0] = false;
                                AnonymousClass30.this.val$go.setText("Add");
                                AnonymousClass30.this.val$go.setAlpha(1.0f);
                                AnonymousClass30.this.val$msg.setText(e.getMessage() != null ? e.getMessage() : "That didn’t work. Check the address and try again.");
                                AnonymousClass30.this.val$msg.setTextColor(FeedManagerView.this.pal.danger);
                            }
                        });
                    }
                }
            });
        }
    }

    public FeedManagerView(Context context) {
        super(context, "Feeds");
        Ui.IconButton iconButton = new Ui.IconButton(context, 7, this.pal.accent, 26.0f);
        iconButton.setContentDescription("Add feed");
        iconButton.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedManagerView.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                FeedManagerView.this.showAdd(null);
            }
        });
        addAction(iconButton, 48);
        rebuild();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void addFeed(final String str, String str2) {
        Util.toast(getContext(), "Adding…");
        LauncherApp.I.net.execute(new Runnable() { // from class: app.personal.launcher.FeedManagerView.33
            @Override // java.lang.Runnable
            public void run() {
                try {
                    FeedFetcher.Found discover = FeedFetcher.discover(str);
                    FeedDb feedDb = LauncherApp.I.feedDb;
                    Feed feed = feedDb.feed(feedDb.addFeed(discover.feedUrl, discover.result.title, discover.result.siteUrl, null, discover.result.iconUrl));
                    if (feed != null) {
                        FeedSync.refreshFeed(FeedManagerView.this.getContext(), feed, false);
                    }
                    feedDb.changed();
                } catch (Exception e) {
                    LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.FeedManagerView.33.1
                        @Override // java.lang.Runnable
                        public void run() {
                            Util.toast(FeedManagerView.this.getContext(), e.getMessage() != null ? e.getMessage() : "Couldn’t add feed");
                        }
                    });
                }
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void build(final List<Feed> list, List<String> list2) {
        int i;
        Context context = getContext();
        while (this.body.getChildCount() > 1) {
            this.body.removeViewAt(1);
        }
        final FeedDb feedDb = LauncherApp.I.feedDb;
        HashSet hashSet = new HashSet();
        Iterator<Feed> it = list.iterator();
        while (it.hasNext()) {
            hashSet.add(it.next().url);
        }
        if (list.isEmpty()) {
            TextView text = Ui.text(context, "Add sites you like and read them here. Articles are fetched in the background, so your feed is ready when you swipe to it.", 14.5f, this.pal.text2, null);
            text.setLineSpacing(0.0f, 1.12f);
            text.setPadding(Util.dp(context, 22.0f), Util.dp(context, 4.0f), Util.dp(context, 22.0f), Util.dp(context, 8.0f));
            this.body.addView(text, new LinearLayout.LayoutParams(-1, -2));
        }
        this.body.addView(Rows.sectionHeader(context, this.pal, "Import & export"));
        Rows.Group group = new Rows.Group(context, this.pal);
        LinearLayout row = Rows.row(context, this.pal, 25, "Import OPML…", "From Capy Reader, Feedly, NetNewsWire and others", false);
        row.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedManagerView.3
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Intent intent = new Intent("android.intent.action.OPEN_DOCUMENT");
                intent.addCategory("android.intent.category.OPENABLE");
                intent.setType("*/*");
                HomeActivity.I.startForResult(intent, FeedManagerView.REQ_IMPORT);
            }
        });
        group.add(row);
        LinearLayout row2 = Rows.row(context, this.pal, 26, "Export OPML…", "Save your subscriptions as a file", false);
        row2.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedManagerView.4
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                if (list.isEmpty()) {
                    Util.toast(FeedManagerView.this.getContext(), "No feeds to export");
                    return;
                }
                Intent intent = new Intent("android.intent.action.CREATE_DOCUMENT");
                intent.addCategory("android.intent.category.OPENABLE");
                intent.setType("text/x-opml");
                intent.putExtra("android.intent.extra.TITLE", "subscriptions.opml");
                HomeActivity.I.startForResult(intent, FeedManagerView.REQ_EXPORT);
            }
        });
        group.add(row2);
        addGroup(group);
        this.body.addView(Rows.sectionHeader(context, this.pal, "Updates"));
        Rows.Group group2 = new Rows.Group(context, this.pal);
        LinearLayout row3 = Rows.row(context, this.pal, 3, "Refresh now", null, false);
        row3.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedManagerView.5
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Util.toast(FeedManagerView.this.getContext(), FeedSync.isRunning() ? "Already refreshing…" : "Checking feeds…");
                final Context applicationContext = FeedManagerView.this.getContext().getApplicationContext();
                FeedSync.runner.execute(new Runnable() { // from class: app.personal.launcher.FeedManagerView.5.1
                    @Override // java.lang.Runnable
                    public void run() {
                        final int refreshAll = FeedSync.refreshAll(applicationContext, false);
                        LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.FeedManagerView.5.1.1
                            @Override // java.lang.Runnable
                            public void run() {
                                Util.toast(applicationContext, FeedSync.summary(refreshAll));
                            }
                        });
                    }
                });
            }
        });
        group2.add(row3);
        LinearLayout row4 = Rows.row(context, this.pal, 3, "Check for new articles", null, false);
        Rows.addTrailing(row4, Rows.value(context, this.pal, intervalName(LauncherApp.I.prefs.feedIntervalMin())));
        Rows.addTrailing(row4, Rows.chevron(context, this.pal));
        row4.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedManagerView.6
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                FeedManagerView.this.showIntervals();
            }
        });
        group2.add(row4);
        group2.add(new Rows.SwitchRow(context, this.pal, 28, "Show images", null, LauncherApp.I.prefs.feedImages(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.FeedManagerView.7
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                LauncherApp.I.prefs.setFeedImages(z);
                feedDb.changed();
            }
        }));
        LinearLayout row5 = Rows.row(context, this.pal, 30, "Keep articles for", null, false);
        Rows.addTrailing(row5, Rows.value(context, this.pal, keepName(LauncherApp.I.prefs.feedRetentionDays())));
        Rows.addTrailing(row5, Rows.chevron(context, this.pal));
        row5.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedManagerView.8
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                FeedManagerView.this.showRetention();
            }
        });
        group2.add(row5);
        group2.add(new Rows.SwitchRow(context, this.pal, 6, "Mark read as you scroll", "Articles you scroll past count as read", LauncherApp.I.prefs.getBool("feed_scroll_read", false), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.FeedManagerView.9
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                LauncherApp.I.prefs.putBool("feed_scroll_read", z);
            }
        }));
        LinearLayout row6 = Rows.row(context, this.pal, 17, "Muted words", null, false);
        List<String> mutedWords = FeedDb.mutedWords();
        Rows.addTrailing(row6, Rows.value(context, this.pal, mutedWords.isEmpty() ? "None" : String.valueOf(mutedWords.size())));
        Rows.addTrailing(row6, Rows.chevron(context, this.pal));
        row6.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedManagerView.10
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Prompts.text(FeedManagerView.this.getContext(), "Muted Words", "Separate words with commas", LauncherApp.I.prefs.getString("feed_mute", "").replace("\n", ", "), "Save", new Prompts.TextCallback() { // from class: app.personal.launcher.FeedManagerView.10.1
                    @Override // app.personal.launcher.Prompts.TextCallback
                    public void onText(String str) {
                        LauncherApp.I.prefs.putString("feed_mute", str);
                        feedDb.changed();
                        FeedManagerView.this.rebuild();
                    }
                }).show();
            }
        });
        group2.add(row6);
        addGroup(group2);
        this.body.addView(Rows.footer(context, this.pal, "Feeds refresh in the background at this interval. Android may delay background work to save battery. Saved articles are never removed. Articles containing a muted word are hidden and never notify."));
        if (!list.isEmpty()) {
            this.body.addView(Rows.sectionHeader(context, this.pal, list.size() == 1 ? "1 subscription" : list.size() + " subscriptions"));
            Rows.Group group3 = new Rows.Group(context, this.pal);
            Iterator<Feed> it2 = list.iterator();
            while (it2.hasNext()) {
                group3.add(feedRow(it2.next()));
            }
            addGroup(group3);
            if (!list2.isEmpty()) {
                this.body.addView(Rows.sectionHeader(context, this.pal, "Categories"));
                Rows.Group group4 = new Rows.Group(context, this.pal);
                for (final String str : list2) {
                    int i2 = 0;
                    Iterator<Feed> it3 = list.iterator();
                    while (true) {
                        i = i2;
                        if (!it3.hasNext()) {
                            break;
                        } else {
                            i2 = str.equals(it3.next().category) ? i + 1 : i;
                        }
                    }
                    LinearLayout row7 = Rows.row(context, this.pal, 14, str, i == 1 ? "1 feed" : i + " feeds", false);
                    Rows.addTrailing(row7, Rows.chevron(context, this.pal));
                    row7.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedManagerView.11
                        @Override // android.view.View.OnClickListener
                        public void onClick(View view) {
                            FeedManagerView.this.showCategoryActions(str);
                        }
                    });
                    group4.add(row7);
                }
                addGroup(group4);
                this.body.addView(Rows.footer(context, this.pal, "Deleting a category keeps its feeds; they just become uncategorised."));
            }
        }
        if (context.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) {
            Iterator<Feed> it4 = list.iterator();
            while (true) {
                if (!it4.hasNext()) {
                    break;
                }
                if (it4.next().notify) {
                    Rows.Group group5 = new Rows.Group(context, this.pal);
                    LinearLayout row8 = Rows.row(context, this.pal, 22, "Allow notifications", "Needed to alert you about new articles", false);
                    row8.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedManagerView.12
                        @Override // android.view.View.OnClickListener
                        public void onClick(View view) {
                            HomeActivity.I.requestPerms(new String[]{"android.permission.POST_NOTIFICATIONS"});
                        }
                    });
                    group5.add(row8);
                    this.body.addView(Rows.pad(context, 14));
                    addGroup(group5);
                    break;
                }
            }
        }
        ArrayList<String[]> arrayList = new ArrayList();
        for (String[] strArr : SUGGESTED) {
            if (!hashSet.contains(strArr[1])) {
                arrayList.add(strArr);
            }
        }
        if (arrayList.isEmpty()) {
            return;
        }
        this.body.addView(Rows.sectionHeader(context, this.pal, "Suggestions"));
        Rows.Group group6 = new Rows.Group(context, this.pal);
        for (final String[] strArr2 : arrayList) {
            LinearLayout row9 = Rows.row(context, this.pal, 16, strArr2[0], Util.host(strArr2[1]), false);
            Ui.IconButton iconButton = new Ui.IconButton(context, 7, this.pal.accent, 22.0f);
            iconButton.setClickable(false);
            Rows.addTrailing(row9, iconButton);
            ((LinearLayout.LayoutParams) iconButton.getLayoutParams()).width = Util.dp(context, 28.0f);
            ((LinearLayout.LayoutParams) iconButton.getLayoutParams()).height = Util.dp(context, 28.0f);
            row9.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedManagerView.13
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    FeedManagerView.this.addFeed(strArr2[1], null);
                }
            });
            group6.add(row9);
        }
        addGroup(group6);
    }

    private View feedRow(final Feed feed) {
        TextView textView;
        Context context = getContext();
        StringBuilder sb = new StringBuilder();
        if (feed.error == null || feed.error.length() <= 0) {
            sb.append(feed.unread > 0 ? feed.unread + " unread" : "Up to date");
            if (feed.category != null && feed.category.length() > 0) {
                sb.append("  ·  ").append(feed.category);
            }
        } else {
            sb.append("Couldn’t refresh – ").append(feed.error);
        }
        LinearLayout row = Rows.row(context, this.pal, 16, feed.displayTitle(), sb.toString(), false);
        if (feed.error != null && feed.error.length() > 0 && (textView = (TextView) row.findViewWithTag("sub")) != null) {
            textView.setTextColor(this.pal.danger);
        }
        Ui.IconButton iconButton = new Ui.IconButton(context, 22, feed.notify ? this.pal.accent : this.pal.text3, 22.0f);
        iconButton.set(22, feed.notify);
        iconButton.setContentDescription("Notifications");
        iconButton.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedManagerView.18
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                FeedManagerView.this.toggleNotify(feed);
            }
        });
        row.addView(iconButton, new LinearLayout.LayoutParams(Util.dp(context, 40.0f), Util.dp(context, 40.0f)));
        row.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedManagerView.19
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                FeedManagerView.this.showFeed(feed);
            }
        });
        return row;
    }

    private static String intervalName(int i) {
        for (int i2 = 0; i2 < INTERVALS.length; i2++) {
            if (INTERVALS[i2] == i) {
                return INTERVAL_NAMES[i2];
            }
        }
        return i + " min";
    }

    private static String keepName(int i) {
        for (int i2 = 0; i2 < KEEP.length; i2++) {
            if (KEEP[i2] == i) {
                return KEEP_NAMES[i2];
            }
        }
        return i + " days";
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void rebuild() {
        final int i = this.buildGen + 1;
        this.buildGen = i;
        LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.FeedManagerView.2
            @Override // java.lang.Runnable
            public void run() {
                FeedDb feedDb = LauncherApp.I.feedDb;
                final List<Feed> feedsWithUnread = feedDb.feedsWithUnread();
                final List<String> categories = feedDb.categories();
                LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.FeedManagerView.2.1
                    @Override // java.lang.Runnable
                    public void run() {
                        if (i == FeedManagerView.this.buildGen) {
                            FeedManagerView.this.build(feedsWithUnread, categories);
                        }
                    }
                });
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showCategory(final Feed feed) {
        final Context context = getContext();
        final FeedDb feedDb = LauncherApp.I.feedDb;
        Sheet sheet = new Sheet(context, "Category");
        for (final String str : feedDb.categories()) {
            sheet.row(str.equals(feed.category) ? 5 : 0, str, null, false, new Runnable() { // from class: app.personal.launcher.FeedManagerView.26
                @Override // java.lang.Runnable
                public void run() {
                    feedDb.renameFeed(feed.id, feed.displayTitle(), str);
                }
            });
        }
        sheet.row(7, "New Category…", null, false, new Runnable() { // from class: app.personal.launcher.FeedManagerView.27
            @Override // java.lang.Runnable
            public void run() {
                Prompts.text(context, "New Category", "Category name", null, "Save", new Prompts.TextCallback() { // from class: app.personal.launcher.FeedManagerView.27.1
                    @Override // app.personal.launcher.Prompts.TextCallback
                    public void onText(String str2) {
                        if (str2.length() > 0) {
                            feedDb.renameFeed(feed.id, feed.displayTitle(), str2);
                        }
                    }
                }).show();
            }
        });
        if (feed.category != null && feed.category.length() > 0) {
            sheet.row(2, "Remove from Category", null, false, new Runnable() { // from class: app.personal.launcher.FeedManagerView.28
                @Override // java.lang.Runnable
                public void run() {
                    feedDb.renameFeed(feed.id, feed.displayTitle(), null);
                }
            });
        }
        sheet.show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showCategoryActions(final String str) {
        final Context context = getContext();
        final FeedDb feedDb = LauncherApp.I.feedDb;
        Sheet sheet = new Sheet(context, str);
        sheet.row(24, "Rename", null, false, new Runnable() { // from class: app.personal.launcher.FeedManagerView.16
            @Override // java.lang.Runnable
            public void run() {
                Prompts.text(context, "Rename Category", "Name", str, "Save", new Prompts.TextCallback() { // from class: app.personal.launcher.FeedManagerView.16.1
                    @Override // app.personal.launcher.Prompts.TextCallback
                    public void onText(String str2) {
                        String trim = str2.trim();
                        if (trim.length() == 0) {
                            return;
                        }
                        if (LauncherApp.I.prefs.getString("feed_scope", "").equals("c:" + str)) {
                            LauncherApp.I.prefs.putString("feed_scope", "c:" + trim);
                        }
                        feedDb.renameCategory(str, trim);
                    }
                }).show();
            }
        });
        sheet.row(12, "Delete Category", "Feeds are kept", true, new Runnable() { // from class: app.personal.launcher.FeedManagerView.17
            @Override // java.lang.Runnable
            public void run() {
                feedDb.renameCategory(str, null);
                if (LauncherApp.I.prefs.getString("feed_scope", "").equals("c:" + str)) {
                    LauncherApp.I.prefs.putString("feed_scope", "");
                }
            }
        });
        sheet.show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showFeed(final Feed feed) {
        final Context context = getContext();
        final FeedDb feedDb = LauncherApp.I.feedDb;
        Sheet sheet = new Sheet(context, feed.displayTitle());
        sheet.body.addView(new Rows.SwitchRow(context, this.pal, 22, "Notifications", "Alert me about new articles", feed.notify, new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.FeedManagerView.20
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                if (z && FeedManagerView.this.getContext().checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) {
                    HomeActivity.I.requestPerms(new String[]{"android.permission.POST_NOTIFICATIONS"});
                }
                feedDb.setNotify(feed.id, z);
            }
        }), new LinearLayout.LayoutParams(-1, -2));
        sheet.row(24, "Rename", null, false, new Runnable() { // from class: app.personal.launcher.FeedManagerView.21
            @Override // java.lang.Runnable
            public void run() {
                Prompts.text(context, "Rename Feed", "Name", feed.displayTitle(), "Save", new Prompts.TextCallback() { // from class: app.personal.launcher.FeedManagerView.21.1
                    @Override // app.personal.launcher.Prompts.TextCallback
                    public void onText(String str) {
                        if (str.length() > 0) {
                            feedDb.renameFeed(feed.id, str, feed.category);
                        }
                    }
                }).show();
            }
        });
        sheet.row(14, "Category", (feed.category == null || feed.category.length() == 0) ? "None" : feed.category, false, new Runnable() { // from class: app.personal.launcher.FeedManagerView.22
            @Override // java.lang.Runnable
            public void run() {
                FeedManagerView.this.showCategory(feed);
            }
        });
        sheet.row(6, "Mark All as Read", null, false, new Runnable() { // from class: app.personal.launcher.FeedManagerView.23
            @Override // java.lang.Runnable
            public void run() {
                LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.FeedManagerView.23.1
                    @Override // java.lang.Runnable
                    public void run() {
                        feedDb.markAllRead(feed.id, null);
                        feedDb.changed();
                    }
                });
            }
        });
        if (feed.siteUrl != null && feed.siteUrl.length() > 0) {
            sheet.row(11, "Open Website", Util.host(feed.siteUrl), false, new Runnable() { // from class: app.personal.launcher.FeedManagerView.24
                @Override // java.lang.Runnable
                public void run() {
                    HomeActivity.I.startSafely(new Intent("android.intent.action.VIEW", Uri.parse(feed.siteUrl)));
                }
            });
        }
        sheet.row(12, "Unsubscribe", null, true, new AnonymousClass25(context, feed, feedDb));
        sheet.show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showIntervals() {
        Sheet sheet = new Sheet(getContext(), "Check for new articles");
        int feedIntervalMin = LauncherApp.I.prefs.feedIntervalMin();
        for (int i = 0; i < INTERVALS.length; i++) {
            final int i2 = INTERVALS[i];
            sheet.row(i2 == feedIntervalMin ? 5 : 0, INTERVAL_NAMES[i], null, false, new Runnable() { // from class: app.personal.launcher.FeedManagerView.14
                @Override // java.lang.Runnable
                public void run() {
                    LauncherApp.I.prefs.setFeedIntervalMin(i2);
                    FeedSync.schedule(FeedManagerView.this.getContext());
                    FeedManagerView.this.rebuild();
                }
            });
        }
        sheet.show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showRetention() {
        Sheet sheet = new Sheet(getContext(), "Keep articles for");
        int feedRetentionDays = LauncherApp.I.prefs.feedRetentionDays();
        for (int i = 0; i < KEEP.length; i++) {
            final int i2 = KEEP[i];
            sheet.row(i2 == feedRetentionDays ? 5 : 0, KEEP_NAMES[i], null, false, new Runnable() { // from class: app.personal.launcher.FeedManagerView.15
                @Override // java.lang.Runnable
                public void run() {
                    LauncherApp.I.prefs.setFeedRetentionDays(i2);
                    LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.FeedManagerView.15.1
                        @Override // java.lang.Runnable
                        public void run() {
                            LauncherApp.I.feedDb.trim();
                            LauncherApp.I.feedDb.changed();
                        }
                    });
                    FeedManagerView.this.rebuild();
                }
            });
        }
        sheet.show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void toggleNotify(Feed feed) {
        boolean z = !feed.notify;
        if (z && getContext().checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) {
            HomeActivity.I.requestPerms(new String[]{"android.permission.POST_NOTIFICATIONS"});
        }
        LauncherApp.I.feedDb.setNotify(feed.id, z);
        Util.tick(this);
    }

    @Override // android.view.ViewGroup, android.view.View
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        LauncherApp.I.feedDb.addListener(this);
    }

    @Override // android.view.ViewGroup, android.view.View
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        LauncherApp.I.feedDb.removeListener(this);
    }

    @Override // app.personal.launcher.FeedDb.Listener
    public void onFeedDataChanged() {
        rebuild();
    }

    @Override // app.personal.launcher.Pane
    public boolean onResult(final int i, int i2, Intent intent) {
        if (i != 201 && i != 202) {
            return false;
        }
        if (i2 != -1 || intent == null || intent.getData() == null) {
            return true;
        }
        final Uri data = intent.getData();
        final Context applicationContext = getContext().getApplicationContext();
        LauncherApp.I.net.execute(new Runnable() { // from class: app.personal.launcher.FeedManagerView.34
            /* JADX WARN: Removed duplicated region for block: B:61:0x0069  */
            /* JADX WARN: Removed duplicated region for block: B:63:0x0108  */
            @Override // java.lang.Runnable
            /*
                Code decompiled incorrectly, please refer to instructions dump.
                To view partially-correct add '--show-bad-code' argument
            */
            public void run() {
                /*
                    Method dump skipped, instructions count: 270
                    To view this dump add '--comments-level debug' option
                */
                throw new UnsupportedOperationException("Method not decompiled: app.personal.launcher.FeedManagerView.AnonymousClass34.run():void");
            }
        });
        return true;
    }

    public void showAdd(String str) {
        CharSequence text;
        Context context = getContext();
        if (str == null) {
            try {
                ClipboardManager clipboardManager = (ClipboardManager) context.getSystemService("clipboard");
                if (clipboardManager != null && clipboardManager.hasPrimaryClip() && clipboardManager.getPrimaryClip().getItemCount() > 0 && (text = clipboardManager.getPrimaryClip().getItemAt(0).getText()) != null && Util.looksLikeUrl(text.toString().trim())) {
                    str = text.toString().trim();
                }
            } catch (Exception e) {
            }
        }
        final EditText field = Prompts.field(context, this.pal, "Feed or website address", str);
        Sheet sheet = new Sheet(context, "Add Feed") { // from class: app.personal.launcher.FeedManagerView.29
            @Override // app.personal.launcher.Pane
            public void onShown() {
                Prompts.focus(field);
            }
        };
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, Util.dp(context, 50.0f));
        layoutParams.setMargins(Util.dp(context, 16.0f), Util.dp(context, 4.0f), Util.dp(context, 16.0f), Util.dp(context, 6.0f));
        sheet.body.addView(field, layoutParams);
        TextView text2 = Ui.text(context, "Paste a feed link, or just a website – the feed is found for you.", 13.0f, this.pal.text3, null);
        text2.setPadding(Util.dp(context, 22.0f), 0, Util.dp(context, 22.0f), Util.dp(context, 10.0f));
        sheet.body.addView(text2, new LinearLayout.LayoutParams(-1, -2));
        TextView primaryButton = Prompts.primaryButton(context, this.pal, "Add");
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, Util.dp(context, 50.0f));
        layoutParams2.setMargins(Util.dp(context, 16.0f), 0, Util.dp(context, 16.0f), Util.dp(context, 8.0f));
        sheet.body.addView(primaryButton, layoutParams2);
        final AnonymousClass30 anonymousClass30 = new AnonymousClass30(field, new boolean[]{false}, primaryButton, text2, sheet);
        primaryButton.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedManagerView.31
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                anonymousClass30.run();
            }
        });
        field.setOnEditorActionListener(new TextView.OnEditorActionListener() { // from class: app.personal.launcher.FeedManagerView.32
            @Override // android.widget.TextView.OnEditorActionListener
            public boolean onEditorAction(TextView textView, int i, KeyEvent keyEvent) {
                anonymousClass30.run();
                return true;
            }
        });
        sheet.show();
    }
}
