package app.personal.launcher;

import android.Manifest;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/** Subscriptions: add, organise, notifications, OPML import and export. */
public class FeedManagerView extends ListPane implements FeedDb.Listener {
    public static final int REQ_IMPORT = 201, REQ_EXPORT = 202;

    private static final String[][] SUGGESTED = {
        {"Hacker News", "https://news.ycombinator.com/rss"},
        {"Ars Technica", "https://feeds.arstechnica.com/arstechnica/index"},
        {"The Verge", "https://www.theverge.com/rss/index.xml"},
        {"GrapheneOS releases", "https://grapheneos.org/releases.atom"},
        {"BBC News", "https://feeds.bbci.co.uk/news/rss.xml"},
        {"NASA Breaking News", "https://www.nasa.gov/rss/dyn/breaking_news.rss"}
    };

    private static final int[] INTERVALS = {15, 30, 60, 180, 360, 720, 0};
    private static final String[] INTERVAL_NAMES = {"15 minutes", "30 minutes", "Hourly", "Every 3 hours", "Every 6 hours",
        "Every 12 hours", "Manual only"};

    private static final int[] KEEP = {7, 14, 30, 45, 90, 180, 365, 0};
    private static final String[] KEEP_NAMES = {"1 week", "2 weeks", "1 month", "45 days", "3 months", "6 months", "1 year",
        "Forever"};

    private static String keepName(int days) {
        for (int i = 0; i < KEEP.length; i++) if (KEEP[i] == days) return KEEP_NAMES[i];
        return days + " days";
    }

    public FeedManagerView(Context c) {
        super(c, "Feeds");
        Ui.IconButton add = new Ui.IconButton(c, Glyphs.PLUS, pal.accent, 26f);
        add.setContentDescription("Add feed");
        add.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                showAdd(null);
            }
        });
        addAction(add, 48);
        rebuild();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        LauncherApp.I.feedDb.addListener(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        LauncherApp.I.feedDb.removeListener(this);
    }

    @Override
    public void onFeedDataChanged() {
        // hidden under another screen (an article open from here): catch up when it closes, instead
        // of laying the whole screen out again for every article read or feed refreshed meanwhile
        if (isCovered()) {
            staleWhileHidden = true;
            return;
        }
        rebuild();
    }

    private boolean staleWhileHidden;

    @Override
    public void onUncovered() {
        super.onUncovered();
        if (staleWhileHidden) {
            staleWhileHidden = false;
            rebuild();
        }
    }

    private int buildGen;

    /** Reads the subscriptions off the UI thread, then lays the screen out. */
    private void rebuild() {
        final int g = ++buildGen;
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                FeedDb db = LauncherApp.I.feedDb;
                final List<Feed> feeds = db.feedsWithUnread();
                final List<String> cats = db.categories();
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (g == buildGen) build(feeds, cats);
                    }
                });
            }
        });
    }

    private void build(final List<Feed> feeds, List<String> cats) {
        final Context c = getContext();
        while (body.getChildCount() > 1) body.removeViewAt(1);
        final FeedDb db = LauncherApp.I.feedDb;
        java.util.Set<String> subscribed = new java.util.HashSet<String>();
        for (Feed f : feeds) subscribed.add(f.url);

        if (feeds.isEmpty()) {
            TextView t = Ui.text(c, "Add sites you like and read them here. Articles are fetched in the background, "
                    + "so your feed is ready when you swipe to it.", 14.5f, pal.text2, null);
            t.setLineSpacing(0, 1.12f);
            t.setPadding(Util.dp(c, 22), Util.dp(c, 4), Util.dp(c, 22), Util.dp(c, 8));
            body.addView(t, new LinearLayout.LayoutParams(-1, -2));
        }

        // import / export
        body.addView(Rows.sectionHeader(c, pal, "Import & export"));
        Rows.Group io = new Rows.Group(c, pal);
        LinearLayout imp = Rows.row(c, pal, Glyphs.IMPORT, "Import OPML…", "From Capy Reader, Feedly, NetNewsWire and others", false);
        imp.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                HomeActivity.I.startForResult(i, REQ_IMPORT);
            }
        });
        io.add(imp);
        LinearLayout exp = Rows.row(c, pal, Glyphs.EXPORT, "Export OPML…", "Save your subscriptions as a file", false);
        exp.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (feeds.isEmpty()) {
                    Util.toast(getContext(), "No feeds to export");
                    return;
                }
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("text/x-opml");
                i.putExtra(Intent.EXTRA_TITLE, "subscriptions.opml");
                HomeActivity.I.startForResult(i, REQ_EXPORT);
            }
        });
        io.add(exp);
        addGroup(io);

        // refresh settings
        body.addView(Rows.sectionHeader(c, pal, "Updates"));
        Rows.Group up = new Rows.Group(c, pal);
        LinearLayout now = Rows.row(c, pal, Glyphs.REFRESH, "Refresh now", null, false);
        now.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.toast(getContext(), FeedSync.isRunning() ? "Already refreshing…" : "Checking feeds…");
                final Context app = getContext().getApplicationContext();
                FeedSync.runner.execute(new Runnable() {
                    @Override
                    public void run() {
                        final int n = FeedSync.refreshAll(app, false);
                        LauncherApp.I.main.post(new Runnable() {
                            @Override
                            public void run() {
                                Util.toast(app, FeedSync.summary(n));
                            }
                        });
                    }
                });
            }
        });
        up.add(now);
        LinearLayout interval = Rows.row(c, pal, Glyphs.REFRESH, "Check for new articles", null, false);
        final TextView val = Rows.value(c, pal, intervalName(LauncherApp.I.prefs.feedIntervalMin()));
        Rows.addTrailing(interval, val);
        Rows.addTrailing(interval, Rows.chevron(c, pal));
        interval.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                showIntervals();
            }
        });
        up.add(interval);
        Rows.SwitchRow img = new Rows.SwitchRow(c, pal, Glyphs.WALLPAPER, "Show images", null,
                LauncherApp.I.prefs.feedImages(), new Ui.IosSwitch.Listener() {
                    @Override
                    public void onChanged(boolean on) {
                        LauncherApp.I.prefs.setFeedImages(on);
                        db.changed();
                    }
                });
        up.add(img);
        LinearLayout keep = Rows.row(c, pal, Glyphs.PAGE, "Keep articles for", null, false);
        final TextView keepVal = Rows.value(c, pal, keepName(LauncherApp.I.prefs.feedRetentionDays()));
        Rows.addTrailing(keep, keepVal);
        Rows.addTrailing(keep, Rows.chevron(c, pal));
        keep.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                showRetention();
            }
        });
        up.add(keep);
        up.add(new Rows.SwitchRow(c, pal, Glyphs.CHECKALL, "Mark read as you scroll", "Articles you scroll past count as read",
                LauncherApp.I.prefs.getBool("feed_scroll_read", false), new Ui.IosSwitch.Listener() {
                    @Override
                    public void onChanged(boolean on) {
                        LauncherApp.I.prefs.putBool("feed_scroll_read", on);
                    }
                }));
        LinearLayout mute = Rows.row(c, pal, Glyphs.EYEOFF, "Muted words", null, false);
        List<String> mw = FeedDb.mutedWords();
        Rows.addTrailing(mute, Rows.value(c, pal, mw.isEmpty() ? "None" : String.valueOf(mw.size())));
        Rows.addTrailing(mute, Rows.chevron(c, pal));
        mute.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Prompts.text(getContext(), "Muted Words", "Separate words with commas",
                        LauncherApp.I.prefs.getString("feed_mute", "").replace("\n", ", "), "Save", new Prompts.TextCallback() {
                            @Override
                            public void onText(String t) {
                                LauncherApp.I.prefs.putString("feed_mute", t);
                                db.changed();
                                rebuild();
                            }
                        }).show();
            }
        });
        up.add(mute);
        addGroup(up);
        addFooter("Feeds refresh in the background at this interval. Android may delay "
                + "background work to save battery. Saved articles are never removed. Articles containing a muted word are hidden and never notify.");

        if (!feeds.isEmpty()) {
            body.addView(Rows.sectionHeader(c, pal, feeds.size() == 1 ? "1 subscription" : feeds.size() + " subscriptions"));
            Rows.Group g = new Rows.Group(c, pal);
            for (final Feed f : feeds) g.add(feedRow(f));
            addGroup(g);

            // categories come from the background load
            if (!cats.isEmpty()) {
                body.addView(Rows.sectionHeader(c, pal, "Categories"));
                Rows.Group cg = new Rows.Group(c, pal);
                for (final String cat : cats) {
                    int n = 0;
                    for (Feed f : feeds) if (cat.equals(f.category)) n++;
                    LinearLayout r = Rows.row(c, pal, Glyphs.LIST, cat, n == 1 ? "1 feed" : n + " feeds", false);
                    Rows.addTrailing(r, Rows.chevron(c, pal));
                    r.setOnClickListener(new OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            showCategoryActions(cat);
                        }
                    });
                    cg.add(r);
                }
                addGroup(cg);
                addFooter("Deleting a category keeps its feeds; they just become uncategorised.");
            }
        }

        // notifications permission
        if (c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            for (Feed f : feeds) {
                if (f.notify) {
                    Rows.Group ng = new Rows.Group(c, pal);
                    LinearLayout r = Rows.row(c, pal, Glyphs.BELL, "Allow notifications", "Needed to alert you about new articles", false);
                    r.setOnClickListener(new OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            HomeActivity.I.requestPerms(new String[]{Manifest.permission.POST_NOTIFICATIONS});
                        }
                    });
                    ng.add(r);
                    body.addView(Rows.pad(c, 14));
                    addGroup(ng);
                    break;
                }
            }
        }


        // suggestions
        List<String[]> sug = new ArrayList<String[]>();
        for (String[] s : SUGGESTED) if (!subscribed.contains(s[1])) sug.add(s);
        if (!sug.isEmpty()) {
            body.addView(Rows.sectionHeader(c, pal, "Suggestions"));
            Rows.Group sg = new Rows.Group(c, pal);
            for (final String[] s : sug) {
                LinearLayout r = Rows.row(c, pal, Glyphs.RSS, s[0], Util.host(s[1]), false);
                Ui.IconButton plus = new Ui.IconButton(c, Glyphs.PLUS, pal.accent, 22f);
                plus.setClickable(false);
                Rows.addTrailing(r, plus);
                ((LinearLayout.LayoutParams) plus.getLayoutParams()).width = Util.dp(c, 28);
                ((LinearLayout.LayoutParams) plus.getLayoutParams()).height = Util.dp(c, 28);
                r.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        addFeed(s[1], null);
                    }
                });
                sg.add(r);
            }
            addGroup(sg);
        }
    }

    private static String intervalName(int min) {
        for (int i = 0; i < INTERVALS.length; i++) if (INTERVALS[i] == min) return INTERVAL_NAMES[i];
        return min + " min";
    }

    private void showIntervals() {
        Sheet s = new Sheet(getContext(), "Check for new articles");
        int cur = LauncherApp.I.prefs.feedIntervalMin();
        for (int i = 0; i < INTERVALS.length; i++) {
            final int m = INTERVALS[i];
            s.row(m == cur ? Glyphs.CHECK : 0, INTERVAL_NAMES[i], null, false, new Runnable() {
                @Override
                public void run() {
                    LauncherApp.I.prefs.setFeedIntervalMin(m);
                    FeedSync.schedule(getContext());
                    rebuild();
                }
            });
        }
        s.show();
    }

    private void showRetention() {
        Sheet s = new Sheet(getContext(), "Keep articles for");
        int cur = LauncherApp.I.prefs.feedRetentionDays();
        for (int i = 0; i < KEEP.length; i++) {
            final int d = KEEP[i];
            s.row(d == cur ? Glyphs.CHECK : 0, KEEP_NAMES[i], null, false, new Runnable() {
                @Override
                public void run() {
                    LauncherApp.I.prefs.setFeedRetentionDays(d);
                    LauncherApp.I.io.execute(new Runnable() {
                        @Override
                        public void run() {
                            LauncherApp.I.feedDb.trim();
                            LauncherApp.I.feedDb.changed();
                        }
                    });
                    rebuild();
                }
            });
        }
        s.show();
    }

    private void showCategoryActions(final String cat) {
        final Context c = getContext();
        final FeedDb db = LauncherApp.I.feedDb;
        Sheet s = new Sheet(c, cat);
        s.row(Glyphs.PENCIL, "Rename", null, false, new Runnable() {
            @Override
            public void run() {
                Prompts.text(c, "Rename Category", "Name", cat, "Save", new Prompts.TextCallback() {
                    @Override
                    public void onText(String t) {
                        String name = t.trim();
                        if (name.length() == 0) return;
                        // keep the feed page on this category under its new name
                        if (LauncherApp.I.prefs.getString("feed_scope", "").equals("c:" + cat)) {
                            LauncherApp.I.prefs.putString("feed_scope", "c:" + name);
                        }
                        db.renameCategory(cat, name);
                    }
                }).show();
            }
        });
        s.row(Glyphs.TRASH, "Delete Category", "Feeds are kept", true, new Runnable() {
            @Override
            public void run() {
                deleteCategory(cat);
            }
        });
        s.show();
    }

    /** Takes a category apart, with Undo; its feeds stay. */
    static void deleteCategory(final String cat) {
        final FeedDb db = LauncherApp.I.feedDb;
        final Prefs prefs = LauncherApp.I.prefs;
        final String scope = prefs.getString("feed_scope", "");
        final boolean on = scope.equals("c:" + cat);
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                final List<Feed> in = new ArrayList<Feed>();
                for (Feed f : db.feeds()) if (cat.equals(f.category)) in.add(f);
                if (on) prefs.putString("feed_scope", "");
                db.renameCategory(cat, null);
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (HomeActivity.I == null) return;
                        HomeActivity.I.toast("Deleted " + cat, "Undo", new Runnable() {
                            @Override
                            public void run() {
                                LauncherApp.I.io.execute(new Runnable() {
                                    @Override
                                    public void run() {
                                        if (on) prefs.putString("feed_scope", scope);
                                        for (Feed f : in) {
                                            Feed now = db.feed(f.id);
                                            // left alone if it was given another category meanwhile
                                            if (now != null && now.category == null) db.setCategory(f.id, cat);
                                        }
                                    }
                                });
                            }
                        }, null);
                    }
                });
            }
        });
    }

    private View feedRow(final Feed f) {
        final Context c = getContext();
        StringBuilder sub = new StringBuilder();
        if (f.error != null && f.error.length() > 0) sub.append("Couldn’t refresh – ").append(f.error);
        else {
            sub.append(f.unread > 0 ? f.unread + " unread" : "Up to date");
            if (f.muted) sub.append("  ·  Muted in All");
            if (f.category != null && f.category.length() > 0) sub.append("  ·  ").append(f.category);
        }
        LinearLayout r = Rows.row(c, pal, Glyphs.RSS, f.displayTitle(), sub.toString(), false);
        if (f.error != null && f.error.length() > 0) {
            TextView st = (TextView) r.findViewWithTag("sub");
            if (st != null) st.setTextColor(pal.danger);
        }
        final Ui.IconButton bell = new Ui.IconButton(c, Glyphs.BELL, f.notify ? pal.accent : pal.text3, 22f);
        bell.set(Glyphs.BELL, f.notify);
        bell.setContentDescription("Notifications");
        bell.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleNotify(f);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Util.dp(c, 40), Util.dp(c, 40));
        r.addView(bell, lp);
        r.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                showFeed(f);
            }
        });
        return r;
    }

    private void toggleNotify(Feed f) {
        boolean on = !f.notify;
        if (on && getContext().checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            HomeActivity.I.requestPerms(new String[]{Manifest.permission.POST_NOTIFICATIONS});
        }
        LauncherApp.I.feedDb.setNotify(f.id, on);
        Util.tick(this);
    }

    private void showFeed(Feed f) {
        showFeed(getContext(), f);
    }

    /** One feed's settings; also opened from its chip on the feed page. */
    static void showFeed(final Context c, final Feed f) {
        final Pal pal = HomeActivity.I.panePal;
        final FeedDb db = LauncherApp.I.feedDb;
        Sheet s = new Sheet(c, f.displayTitle());
        Rows.SwitchRow sw = new Rows.SwitchRow(c, pal, Glyphs.BELL, "Notifications", "Alert me about new articles", f.notify,
                new Ui.IosSwitch.Listener() {
                    @Override
                    public void onChanged(boolean on) {
                        if (on && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                            HomeActivity.I.requestPerms(new String[]{Manifest.permission.POST_NOTIFICATIONS});
                        }
                        db.setNotify(f.id, on);
                    }
                });
        s.body.addView(sw, new LinearLayout.LayoutParams(-1, -2));
        Rows.SwitchRow showAll = new Rows.SwitchRow(c, pal, Glyphs.EYE, "Show in All", "Off mutes it: its articles stay under its own chip", !f.muted,
                new Ui.IosSwitch.Listener() {
                    @Override
                    public void onChanged(boolean on) {
                        db.setMuted(f.id, !on);
                    }
                });
        s.body.addView(showAll, new LinearLayout.LayoutParams(-1, -2));
        s.row(Glyphs.PENCIL, "Rename", null, false, new Runnable() {
            @Override
            public void run() {
                Prompts.text(c, "Rename Feed", "Name", f.displayTitle(), "Save", new Prompts.TextCallback() {
                    @Override
                    public void onText(String t) {
                        if (t.length() > 0) db.renameFeed(f.id, t, f.category);
                    }
                }).show();
            }
        });
        s.row(Glyphs.LIST, "Category", f.category == null || f.category.length() == 0 ? "None" : f.category, false, new Runnable() {
            @Override
            public void run() {
                showCategory(c, f);
            }
        });
        s.row(Glyphs.CHECKALL, "Mark All as Read", null, false, new Runnable() {
            @Override
            public void run() {
                LauncherApp.I.io.execute(new Runnable() {
                    @Override
                    public void run() {
                        db.markAllRead(f.id, null);
                        db.changed();
                    }
                });
            }
        });
        if (f.siteUrl != null && f.siteUrl.length() > 0) {
            s.row(Glyphs.OPEN, "Open Website", Util.host(f.siteUrl), false, new Runnable() {
                @Override
                public void run() {
                    HomeActivity.I.startSafely(new Intent(Intent.ACTION_VIEW, Uri.parse(f.siteUrl)));
                }
            });
        }
        s.row(Glyphs.TRASH, "Unsubscribe", null, true, new Runnable() {
            @Override
            public void run() {
                Prompts.confirm(c, "Unsubscribe from " + f.displayTitle() + "?", "Its articles go too, except the ones you saved.",
                        "Unsubscribe", new Runnable() {
                            @Override
                            public void run() {
                                LauncherApp.I.io.execute(new Runnable() {
                                    @Override
                                    public void run() {
                                        db.removeFeed(f.id);
                                    }
                                });
                                FeedPageView.undoUnsubscribe(HomeActivity.I, f.id, f.displayTitle());
                            }
                        }).show();
            }
        });
        s.show();
    }

    private static void showCategory(final Context c, final Feed f) {
        final FeedDb db = LauncherApp.I.feedDb;
        Sheet s = new Sheet(c, "Category");
        for (final String cat : db.categories()) {
            s.row(cat.equals(f.category) ? Glyphs.CHECK : 0, cat, null, false, new Runnable() {
                @Override
                public void run() {
                    db.setCategory(f.id, cat);
                }
            });
        }
        s.row(Glyphs.PLUS, "New Category…", null, false, new Runnable() {
            @Override
            public void run() {
                Prompts.text(c, "New Category", "Category name", null, "Save", new Prompts.TextCallback() {
                    @Override
                    public void onText(String t) {
                        if (t.length() > 0) db.setCategory(f.id, t);
                    }
                }).show();
            }
        });
        if (f.category != null && f.category.length() > 0) {
            s.row(Glyphs.CLOSE, "Remove from Category", null, false, new Runnable() {
                @Override
                public void run() {
                    db.setCategory(f.id, null);
                }
            });
        }
        s.show();
    }

    // ---------------------------------------------------------------- add feed

    /** @param prefill address to start with (may be null) */
    public void showAdd(String prefill) {
        final Context c = getContext();
        String initial = prefill;
        if (initial == null) {
            try {
                ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
                    CharSequence t = cm.getPrimaryClip().getItemAt(0).getText();
                    if (t != null && Util.looksLikeUrl(t.toString().trim())) initial = t.toString().trim();
                }
            } catch (Exception ignored) {
            }
        }
        final EditText f = Prompts.field(c, pal, "Feed or website address", initial);
        final Sheet s = new Sheet(c, "Add Feed") {
            @Override
            public void onShown() {
                Prompts.focus(f);
            }
        };
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, Util.dp(c, Aurora.BTN_DP));
        flp.setMargins(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 4), Util.dp(c, Aurora.PAD_DP), Util.dp(c, 10));
        s.body.addView(f, flp);
        final TextView msg = Ui.text(c, "Paste a feed link, or just a website. The feed is found for you.", 13f, pal.text3, null);
        msg.setPadding(Util.dp(c, Aurora.PAD_DP), 0, Util.dp(c, Aurora.PAD_DP), Util.dp(c, 14));
        msg.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        s.body.addView(msg, new LinearLayout.LayoutParams(-1, -2));
        final TextView go = Prompts.primaryButton(c, pal, "Add");
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, Util.dp(c, Aurora.BTN_DP));
        blp.setMargins(Util.dp(c, Aurora.PAD_DP), 0, Util.dp(c, Aurora.PAD_DP), Util.dp(c, 4));
        s.body.addView(go, blp);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, Util.dp(c, 48));
        cl.setMargins(Util.dp(c, Aurora.PAD_DP), 0, Util.dp(c, Aurora.PAD_DP), 0);
        s.body.addView(Prompts.cancel(c, pal, s), cl);
        final boolean[] busy = {false};
        final Runnable submit = new Runnable() {
            @Override
            public void run() {
                final String input = f.getText().toString().trim();
                if (input.length() == 0 || busy[0]) return;
                busy[0] = true;
                go.setText("Looking for a feed…");
                go.setAlpha(0.6f);
                msg.setTextColor(pal.text3);
                LauncherApp.I.net.execute(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            final FeedFetcher.Found found = FeedFetcher.discover(input);
                            final FeedDb db = LauncherApp.I.feedDb;
                            final boolean had = db.feedByUrl(found.feedUrl) != null;
                            long id = db.addFeed(found.feedUrl, found.result.title, found.result.siteUrl, null, found.result.iconUrl);
                            Feed nf = db.feed(id);
                            if (nf != null) FeedSync.refreshFeed(getContext(), nf, false);
                            db.changed();
                            LauncherApp.I.main.post(new Runnable() {
                                @Override
                                public void run() {
                                    s.dismiss();
                                    Util.toast(getContext(), (had ? "You already follow " : "Added ")
                                            + (found.result.title != null ? found.result.title : Util.host(found.feedUrl)));
                                }
                            });
                        } catch (final Exception e) {
                            LauncherApp.I.main.post(new Runnable() {
                                @Override
                                public void run() {
                                    busy[0] = false;
                                    go.setText("Add");
                                    go.setAlpha(1f);
                                    msg.setText(e.getMessage() != null ? e.getMessage() : "That didn’t work. Check the address and try again.");
                                    msg.setTextColor(pal.danger);
                                }
                            });
                        }
                    }
                });
            }
        };
        go.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                submit.run();
            }
        });
        f.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent e) {
                submit.run();
                return true;
            }
        });
        s.show();
    }

    private void addFeed(final String url, final String title) {
        Util.toast(getContext(), "Adding…");
        LauncherApp.I.net.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    FeedFetcher.Found found = FeedFetcher.discover(url);
                    FeedDb db = LauncherApp.I.feedDb;
                    long id = db.addFeed(found.feedUrl, found.result.title, found.result.siteUrl, null, found.result.iconUrl);
                    Feed nf = db.feed(id);
                    if (nf != null) FeedSync.refreshFeed(getContext(), nf, false);
                    db.changed();
                    Util.toast(getContext(), "Added " + (nf != null ? nf.displayTitle() : Util.host(found.feedUrl)));
                } catch (final Exception e) {
                    LauncherApp.I.main.post(new Runnable() {
                        @Override
                        public void run() {
                            Util.toast(getContext(), e.getMessage() != null ? e.getMessage() : "Couldn’t add feed");
                        }
                    });
                }
            }
        });
    }

    // ---------------------------------------------------------------- OPML

    @Override
    public boolean onResult(int req, int res, Intent data) {
        return fileChosen(getContext(), req, res, data);
    }

    /** Adds the feeds in an OPML file. Returns how many are new. Not on the main thread. */
    static int importFeeds(Context app, Uri uri) throws Exception {
        FeedDb db = LauncherApp.I.feedDb;
        InputStream in = app.getContentResolver().openInputStream(uri);
        if (in == null) throw new java.io.IOException("the file could not be opened");
        List<Opml.Entry> entries;
        try {
            entries = Opml.parse(in);
        } finally {
            in.close();
        }
        int added = 0;
        for (Opml.Entry e : entries) {
            if (e.xmlUrl == null || db.feedByUrl(e.xmlUrl) != null) continue;
            db.addFeed(e.xmlUrl, e.title, e.htmlUrl, e.category, null);
            added++;
        }
        db.changed();
        return added;
    }

    static String imported(int added) {
        return added == 0 ? "No new feeds found in that file" : "Imported " + added + (added == 1 ? " feed" : " feeds");
    }

    /** Imports or exports feeds once a file is chosen; also when Android closed Prism behind its file picker. */
    static boolean fileChosen(Context c, final int req, int res, Intent data) {
        if (req != REQ_IMPORT && req != REQ_EXPORT) return false;
        if (res != android.app.Activity.RESULT_OK || data == null || data.getData() == null) return true;
        final Uri uri = data.getData();
        final Context app = c.getApplicationContext();
        LauncherApp.I.net.execute(new Runnable() {
            @Override
            public void run() {
                String message;
                boolean refresh = false;
                try {
                    FeedDb db = LauncherApp.I.feedDb;
                    if (req == REQ_IMPORT) {
                        int added = importFeeds(app, uri);
                        message = imported(added);
                        refresh = added > 0;
                    } else {
                        OutputStream out = app.getContentResolver().openOutputStream(uri, "wt");
                        try {
                            out.write(Opml.export(db.feeds()).getBytes("UTF-8"));
                        } finally {
                            if (out != null) out.close();
                        }
                        int n = db.feeds().size();
                        message = "Exported " + n + (n == 1 ? " feed" : " feeds");
                    }
                } catch (Exception e) {
                    message = "That didn’t work: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
                }
                final String m = message;
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        Util.toast(app, m);
                    }
                });
                // said first: reading every new feed can take a while
                if (refresh) FeedSync.refreshAll(app, false);
            }
        });
        return true;
    }
}
