package app.personal.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** The leftmost page: your feed, newest first. */
public class FeedPageView extends FrameLayout implements Ui.InsetsAware, FeedDb.Listener {
    private final HomeActivity act;
    private final Pal pal;
    private final LinearLayout column;
    private final TextView title;
    private final TextView countV;
    private final Ui.IconButton markBtn, manageBtn, searchBtn;
    private String query = "";
    private final Rows.Segmented segmented;
    private final HorizontalScrollView chipScroll;
    private final LinearLayout chips;
    private final ListView list;
    private final LinearLayout emptyBox;
    private final TextView emptyTitle, emptySub, emptyBtn;
    private final View pullIndicator;
    private final ArticleAdapter adapter = new ArticleAdapter();
    private List<Article> items = new ArrayList<Article>();
    private int loadGen;
    private ValueAnimator spin;
    private float pull;
    private float lastY;
    private boolean pulling;
    private static long lastAuto;
    private boolean attached;
    /** The highest row reached so far, for "mark as read while scrolling". */
    private int topSeen;
    /** Which filter, feed and search the articles shown are for. */
    private String shownFor = "";
    /** This is the page Home is on. */
    private boolean here;
    /** When the articles' ages were last written out. */
    private long agesAt;

    private static final String[] FILTERS = {"Unread", "All", "Saved"};

    public FeedPageView(Context c) {
        super(c);
        act = HomeActivity.I;
        // Prism's own screen: Northlight in dark mode (same look as Settings), the user's theme otherwise
        pal = Pal.pane(c);
        setBackground(new AuroraSky());

        Aurora.fonts(this);
        column = new LinearLayout(c);
        column.setOrientation(LinearLayout.VERTICAL);
        addView(column, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 6), Util.dp(c, 8), 0);
        title = Aurora.title(c, "Feed", 24f);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setGravity(Gravity.CENTER_VERTICAL);
        Rows.heading(title);
        // what you search for shows here, in smaller letters: the row keeps its height
        title.setTextSize(24f);
        title.setMinHeight(title.getLineHeight());
        countV = Ui.text(c, "", 12.5f, pal.accent, Ui.medium());
        LinearLayout titleCol = new LinearLayout(c);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.addView(title, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams cvl = new LinearLayout.LayoutParams(-2, -2);
        cvl.topMargin = Util.dp(c, 2);
        titleCol.addView(countV, cvl);
        head.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1f));
        searchBtn = new Ui.IconButton(c, Glyphs.SEARCH, pal.accent, 24f);
        searchBtn.setContentDescription("Search articles");
        markBtn = new Ui.IconButton(c, Glyphs.CHECKALL, pal.accent, 24f);
        markBtn.setContentDescription("Mark all as read");
        manageBtn = new Ui.IconButton(c, Glyphs.SLIDERS, pal.accent, 24f);
        manageBtn.setContentDescription("Manage feeds");
        head.addView(searchBtn, new LinearLayout.LayoutParams(Util.dp(c, 48), Util.dp(c, 48)));
        head.addView(markBtn, new LinearLayout.LayoutParams(Util.dp(c, 48), Util.dp(c, 48)));
        head.addView(manageBtn, new LinearLayout.LayoutParams(Util.dp(c, 48), Util.dp(c, 48)));
        column.addView(head, new LinearLayout.LayoutParams(-1, -2));

        segmented = new Rows.Segmented(c, pal, FILTERS, LauncherApp.I.prefs.getInt("feed_filter", 0), new Rows.Choice() {
            @Override
            public void onChoice(int index) {
                LauncherApp.I.prefs.putInt("feed_filter", index);
                FeedDb.clearKept();
                list.setSelection(0);
                load();
            }
        });
        segmented.name = "Show";
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.leftMargin = Util.dp(c, Aurora.PAD_DP);
        slp.rightMargin = Util.dp(c, Aurora.PAD_DP);
        slp.topMargin = Util.dp(c, 10);
        column.addView(segmented, slp);

        chipScroll = new HorizontalScrollView(c);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        chips = new LinearLayout(c);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        // the last chip already has 8dp after it
        chips.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 4), Util.dp(c, Aurora.PAD_DP - 8), Util.dp(c, 4));
        chipScroll.addView(chips, new FrameLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.topMargin = Util.dp(c, 6);
        column.addView(chipScroll, clp);

        FrameLayout body = new FrameLayout(c);
        list = new ListView(c);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setSelector(android.R.color.transparent);
        list.setVerticalScrollBarEnabled(false);
        list.setClipToPadding(false);
        list.setOverScrollMode(OVER_SCROLL_NEVER);
        list.setAdapter(adapter);
        body.addView(list, new FrameLayout.LayoutParams(-1, -1));

        emptyBox = new LinearLayout(c);
        emptyBox.setOrientation(LinearLayout.VERTICAL);
        emptyBox.setGravity(Gravity.CENTER);
        emptyBox.setPadding(Util.dp(c, 36), 0, Util.dp(c, 36), Util.dp(c, 60));
        Ui.IconButton eg = new Ui.IconButton(c, Glyphs.RSS, pal.text3, 44f);
        eg.setClickable(false);
        emptyBox.addView(eg, new LinearLayout.LayoutParams(Util.dp(c, 64), Util.dp(c, 64)));
        emptyTitle = Ui.text(c, "", 19f, pal.text, Ui.semibold());
        emptyTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams etl = new LinearLayout.LayoutParams(-2, -2);
        etl.topMargin = Util.dp(c, 12);
        emptyBox.addView(emptyTitle, etl);
        emptySub = Ui.text(c, "", 14.5f, pal.text2, null);
        emptySub.setGravity(Gravity.CENTER);
        emptySub.setLineSpacing(0, 1.15f);
        LinearLayout.LayoutParams esl = new LinearLayout.LayoutParams(-2, -2);
        esl.topMargin = Util.dp(c, 6);
        emptyBox.addView(emptySub, esl);
        emptyBtn = Ui.text(c, "Add a feed", 16f, pal.onAccent, Ui.semibold());
        emptyBtn.setGravity(Gravity.CENTER);
        emptyBtn.setBackground(Gfx.accentPill(c, pal));
        emptyBtn.setPadding(Util.dp(c, 24), Util.dp(c, 12), Util.dp(c, 24), Util.dp(c, 12));
        LinearLayout.LayoutParams ebl = new LinearLayout.LayoutParams(-2, -2);
        ebl.topMargin = Util.dp(c, 18);
        emptyBox.addView(emptyBtn, ebl);
        Ui.pressable(emptyBtn);
        emptyBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                act.openFeedManager();
            }
        });
        body.addView(emptyBox, new FrameLayout.LayoutParams(-1, -1));
        emptyBox.setVisibility(GONE);

        pullIndicator = new Ui.IconButton(c, Glyphs.REFRESH, pal.accent, 22f);
        ((Ui.IconButton) pullIndicator).circle(pal.surface);
        pullIndicator.setAlpha(0f);
        pullIndicator.setElevation(Util.dpf(c, 6f));
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(Util.dp(c, 40), Util.dp(c, 40), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        body.addView(pullIndicator, plp);

        column.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));

        searchBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (query.length() > 0) {
                    // while searching, this button clears the search
                    Util.tick(v);
                    setQuery("");
                    return;
                }
                askQuery();
            }
        });
        title.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (query.length() > 0) askQuery();
            }
        });
        markBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                markAllRead();
            }
        });
        manageBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                act.openFeedManager();
            }
        });
        markBtn.setOnLongClickListener(new Ui.LongPress() {
            @Override
            public boolean onLongClick(View v) {
                Util.longPress(v);
                showMarkMenu();
                return true;
            }
        });
        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> p, View v, int pos, long id) {
                openArticle(pos);
            }
        });
        list.setOnItemLongClickListener(new android.widget.AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(android.widget.AdapterView<?> p, View v, int pos, long id) {
                // the list plays the system long-press haptic itself
                if (pos < 0 || pos >= items.size()) return false;
                showArticleMenu(items.get(pos));
                return true;
            }
        });
        list.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
            private final java.util.ArrayList<Long> pending = new java.util.ArrayList<Long>();

            @Override
            public void onScrollStateChanged(android.widget.AbsListView v, int state) {
                if (state != SCROLL_STATE_IDLE || pending.isEmpty()) return;
                final long[] ids = new long[pending.size()];
                for (int i = 0; i < ids.length; i++) ids[i] = pending.get(i);
                pending.clear();
                adapter.notifyDataSetChanged();
                LauncherApp.I.io.execute(new Runnable() {
                    @Override
                    public void run() {
                        // markRead tells the home header, the Feed card and the unread count too (they
                        // kept the old number until something else changed, 4.5.1); the articles stay in
                        // the list, because they were kept visible as they were read
                        LauncherApp.I.feedDb.markRead(ids);
                    }
                });
            }

            @Override
            public void onScroll(android.widget.AbsListView v, int first, int visible, int total) {
                if (items.size() >= limit && first + visible > limit - 40) {
                    limit += STEP;
                    load();
                }
                if (!LauncherApp.I.prefs.getBool("feed_scroll_read", false)) return;
                if (first <= topSeen) {
                    topSeen = first;
                    return;
                }
                if (v.getScrollY() == 0 && first > 0 && list.getChildCount() > 0) {
                    for (int i = topSeen; i < first && i < items.size(); i++) {
                        Article a = items.get(i);
                        if (!a.read) {
                            a.read = true;
                            pending.add(a.id);
                            FeedDb.keepVisible(a.id);
                        }
                    }
                }
                topSeen = first;
            }
        });
        list.setOnTouchListener(new OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                return handlePull(e);
            }
        });
    }

    private void askQuery() {
        Prompts.text(getContext(), "Search Articles", "Words in title, summary or source", query, "Search",
                new Prompts.TextCallback() {
                    @Override
                    public void onText(String t) {
                        setQuery(t.trim());
                    }
                }).show();
    }

    private void setQuery(String q) {
        query = q;
        String tt = query.length() == 0 ? "Feed" : "“" + query + "”";
        title.setText(tt.toUpperCase(java.util.Locale.ROOT));
        title.setTextSize(query.length() == 0 ? 24f : 18f);
        searchBtn.set(query.length() == 0 ? Glyphs.SEARCH : Glyphs.CLOSE, false);
        searchBtn.setContentDescription(query.length() == 0 ? "Search articles" : "Clear search");
        list.setSelection(0);
        load();
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        LauncherApp.I.feedDb.addListener(this);
        load();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        attached = false;
        LauncherApp.I.feedDb.removeListener(this);
    }

    @Override
    public void onFeedDataChanged() {
        load();
    }

    @Override
    public void onInsets(int top, int bottom, int left, int right, int ime) {
        column.setPadding(left, top, right, 0);
        list.setPadding(0, Util.dp(getContext(), 4), 0, bottom + Util.dp(getContext(), 48));
    }

    private boolean staleKept;
    /** Known from the last load, so the arrival check needn't query on the UI thread. */
    private boolean hasFeeds;

    public void onSettled(boolean visible) {
        here = visible;
        if (!visible) {
            // articles read during the last visit drop out of Unread the next time you come back
            if (FeedDb.clearKept()) staleKept = true;
            return;
        }
        if (staleKept) {
            staleKept = false;
            load();
        }
        arrived();
    }

    /** Back from another app or a locked screen, with the feed still the page Home is on. */
    @Override
    public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        if (visible && here && attached) arrived();
    }

    private void arrived() {
        if (android.os.SystemClock.elapsedRealtime() - agesAt > 60000L) {
            agesAt = android.os.SystemClock.elapsedRealtime();
            adapter.notifyDataSetChanged();
        }
        long now = System.currentTimeMillis();
        if (now - lastAuto > 15 * 60 * 1000L && hasFeeds) {
            lastAuto = now;
            refresh(true);
        }
    }

    public boolean isOverHScroller(float rawX, float rawY) {
        int[] loc = new int[2];
        chipScroll.getLocationOnScreen(loc);
        return rawY >= loc[1] && rawY <= loc[1] + chipScroll.getHeight() && chipScroll.getWidth() > 0;
    }

    // ---------------------------------------------------------------- data

    private String scopeCategory() {
        String s = LauncherApp.I.prefs.getString("feed_scope", "");
        return s.startsWith("c:") ? s.substring(2) : null;
    }

    private long scopeFeed() {
        String s = LauncherApp.I.prefs.getString("feed_scope", "");
        if (s.startsWith("f:")) {
            try {
                return Long.parseLong(s.substring(2));
            } catch (Exception e) {
                return 0;
            }
        }
        return 0;
    }

    /** How many articles are listed; more join as you near the end. */
    private static final int STEP = 300;
    private int limit = STEP;

    private void load() {
        if (!attached) return;
        final int g = ++loadGen;
        final int f = LauncherApp.I.prefs.getInt("feed_filter", 0);
        final String q = query;
        final String filter = q.length() > 0 && f == 0 ? FeedDb.ALL : (f == 0 ? FeedDb.UNREAD_KEPT : (f == 2 ? FeedDb.SAVED : FeedDb.ALL));
        final long feedId = scopeFeed();
        final String cat = scopeCategory();
        final String what = filter + "|" + feedId + "|" + cat + "|" + q;
        if (!what.equals(shownFor)) limit = STEP;
        final int most = limit;
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                final FeedDb db = LauncherApp.I.feedDb;
                final List<Article> res = db.articles(filter, feedId, cat, q, most);
                final List<Feed> feeds = db.feeds();
                final List<String> cats = db.categories();
                final int unreadN = db.countArticles(FeedDb.UNREAD, 0, null, null, 1000);
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (g != loadGen) return;
                        int[] place = what.equals(shownFor) ? placeIn(res) : null;
                        shownFor = what;
                        items = res;
                        agesAt = android.os.SystemClock.elapsedRealtime();
                        hasFeeds = !feeds.isEmpty();
                        countV.setText(feeds.isEmpty() ? "" : (unreadN == 0 ? "All caught up" : (unreadN > 999 ? "999+" : unreadN) + " unread"));
                        adapter.notifyDataSetChanged();
                        if (place != null) {
                            topSeen = place[0]; // the new ones above haven't been scrolled past
                            list.setSelectionFromTop(place[0], place[1]);
                        }
                        buildChips(feeds, cats);
                        updateEmpty(feeds, filter);
                    }
                });
            }
        });
    }

    /**
     * Where the article at the top of the screen is in the new list, and how far down it sits, so that articles
     * arriving above it don't push it away. Null at the very top, where new ones should show, or when it hasn't moved.
     */
    private int[] placeIn(List<Article> fresh) {
        int first = list.getFirstVisiblePosition();
        if (list.getChildCount() == 0 || (first == 0 && list.getChildAt(0).getTop() >= list.getPaddingTop())) return null;
        for (int i = 0; i < list.getChildCount() && first + i < items.size(); i++) {
            long id = items.get(first + i).id;
            for (int n = 0; n < fresh.size(); n++) {
                if (fresh.get(n).id != id) continue;
                return n == first + i ? null : new int[]{n, list.getChildAt(i).getTop() - list.getPaddingTop()};
            }
        }
        return null;
    }

    private void updateEmpty(List<Feed> feeds, String filter) {
        boolean empty = items.isEmpty();
        emptyBox.setVisibility(empty ? VISIBLE : GONE);
        if (!empty) return;
        if (feeds.isEmpty()) {
            emptyTitle.setText("No feeds yet");
            emptySub.setText("Add a site, import an OPML file, or paste a feed address.");
            emptyBtn.setVisibility(VISIBLE);
            emptyBtn.setText("Add a feed");
        } else if (query.length() > 0) {
            emptyTitle.setText("No matches");
            emptySub.setText("Nothing found for “" + query + "”. Clear the search to see everything.");
            emptyBtn.setVisibility(GONE);
        } else if (FeedDb.SAVED.equals(filter)) {
            emptyTitle.setText("Nothing saved");
            emptySub.setText("Touch and hold an article, then choose Save.");
            emptyBtn.setVisibility(GONE);
        } else if (FeedDb.UNREAD_KEPT.equals(filter)) {
            emptyTitle.setText("All caught up");
            emptySub.setText("You’ve read everything. Pull down to check for new articles.");
            emptyBtn.setVisibility(GONE);
        } else {
            emptyTitle.setText("No articles");
            emptySub.setText("Pull down to refresh.");
            emptyBtn.setVisibility(GONE);
        }
    }

    private void buildChips(List<Feed> feeds, List<String> cats) {
        chips.removeAllViews();
        String scope = LauncherApp.I.prefs.getString("feed_scope", "");
        boolean feedGone = false;
        if (scope.startsWith("f:")) {
            feedGone = true;
            for (Feed f : feeds) if (scope.equals("f:" + f.id)) feedGone = false;
        }
        if (feedGone || (scope.startsWith("c:") && !cats.contains(scope.substring(2)))) {
            // the category was deleted or emptied
            LauncherApp.I.prefs.putString("feed_scope", "");
            scope = "";
            load();
        }
        addChip("All", "", scope.length() == 0, false);
        for (String cat : cats) addChip(cat, "c:" + cat, scope.equals("c:" + cat), false);
        // muted feeds come last, dimmed with a small crossed-out eye, so they're easy to find and unmute
        for (Feed f : feeds) if (!f.muted) addChip(f.displayTitle(), "f:" + f.id, scope.equals("f:" + f.id), false);
        for (Feed f : feeds) if (f.muted) addChip(f.displayTitle(), "f:" + f.id, scope.equals("f:" + f.id), true);
        chipScroll.setVisibility(feeds.isEmpty() ? GONE : VISIBLE);
    }

    private void addChip(String label, final String scope, boolean selected, final boolean muted) {
        Context c = getContext();
        int fg = selected ? pal.onAccent : muted ? pal.text3 : pal.text;
        TextView t = Ui.ellipsized(c, label, 14f, fg, Ui.medium(), 1);
        t.setMaxWidth(Util.dp(c, 180));
        if (muted) {
            t.setCompoundDrawables(glyphIcon(Glyphs.EYEOFF, fg, Util.dp(c, 15)), null, null, null);
            t.setCompoundDrawablePadding(Util.dp(c, 6));
            t.setContentDescription(label + ", muted in All");
        }
        t.setPadding(Util.dp(c, 16), Util.dp(c, 7), Util.dp(c, 16), Util.dp(c, 7));
        // Duskfall chips: 12dp corners, a quiet white-6% fill; the chosen one carries the gradient
        // (an active marker) with dark ink on it
        t.setMinHeight(Util.dp(c, 44));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setSelected(selected);
        if (!muted) t.setTypeface(Fonts.bai(selected ? 600 : 500));
        t.setBackground(selected ? Aurora.stillFill(Util.dpf(c, Aurora.R_BTN)) : Aurora.chipOff(c));
        t.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.tick(v);
                LauncherApp.I.prefs.putString("feed_scope", scope);
                FeedDb.clearKept();
                list.setSelection(0);
                load();
            }
        });
        if (scope.startsWith("f:")) {
            final long fid;
            long parsed;
            try {
                parsed = Long.parseLong(scope.substring(2));
            } catch (Exception e) {
                parsed = 0;
            }
            fid = parsed;
            final String name = label;
            t.setOnLongClickListener(new Ui.LongPress() {
                @Override
                public boolean onLongClick(View v) {
                    Util.longPress(v);
                    showFeedMenu(fid, name, muted);
                    return true;
                }
            });
        }
        if (scope.startsWith("c:")) {
            final String cat = scope.substring(2);
            t.setOnLongClickListener(new Ui.LongPress() {
                @Override
                public boolean onLongClick(View v) {
                    Util.longPress(v);
                    showCategoryMenu(cat);
                    return true;
                }
            });
        }
        Ui.pressable(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = Util.dp(c, 8);
        chips.addView(t, lp);
    }

    private void unsubscribe(final long feedId, final String name) {
        Prompts.confirm(getContext(), "Unsubscribe from " + name + "?", "Its articles go too, except the ones you saved.",
                "Unsubscribe", new Runnable() {
                    @Override
                    public void run() {
                        if (LauncherApp.I.prefs.getString("feed_scope", "").equals("f:" + feedId)) {
                            LauncherApp.I.prefs.putString("feed_scope", "");
                        }
                        LauncherApp.I.io.execute(new Runnable() {
                            @Override
                            public void run() {
                                LauncherApp.I.feedDb.removeFeed(feedId);
                            }
                        });
                        undoUnsubscribe(act, feedId, name);
                    }
                }).show();
    }

    /** Says so, with a way back. */
    static void undoUnsubscribe(final HomeActivity act, final long feedId, final String name) {
        act.toast("Unsubscribed from " + name, "Undo", new Runnable() {
            @Override
            public void run() {
                LauncherApp.I.io.execute(new Runnable() {
                    @Override
                    public void run() {
                        LauncherApp.I.feedDb.restoreFeed(feedId);
                    }
                });
            }
        }, null);
    }

    /** A Glyphs icon as a drawable, for a chip's leading icon. */
    private static android.graphics.drawable.Drawable glyphIcon(final int glyph, final int color, final int size) {
        android.graphics.drawable.Drawable d = new android.graphics.drawable.Drawable() {
            @Override
            public void draw(android.graphics.Canvas cv) {
                android.graphics.Rect b = getBounds();
                Glyphs.draw(cv, glyph, b.exactCenterX(), b.exactCenterY(), b.width(), color, false);
            }

            @Override
            public void setAlpha(int a) {}

            @Override
            public void setColorFilter(android.graphics.ColorFilter f) {}

            @Override
            public int getOpacity() {
                return android.graphics.PixelFormat.TRANSLUCENT;
            }
        };
        d.setBounds(0, 0, size, size);
        return d;
    }

    /** Mutes or unmutes a feed in All, with Undo. */
    private void setMuted(final long feedId, final String name, final boolean mute) {
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                LauncherApp.I.feedDb.setMuted(feedId, mute);
            }
        });
        act.toast(mute ? "Muted " + name + " in All" : name + " is back in All", "Undo", new Runnable() {
            @Override
            public void run() {
                LauncherApp.I.io.execute(new Runnable() {
                    @Override
                    public void run() {
                        LauncherApp.I.feedDb.setMuted(feedId, !mute);
                    }
                });
            }
        }, null);
    }

    private void showFeedMenu(final long feedId, final String name, final boolean muted) {
        Sheet s = new Sheet(getContext(), name);
        s.row(muted ? Glyphs.EYE : Glyphs.EYEOFF, muted ? "Unmute" : "Mute in All",
                muted ? "Show its articles in All again" : "Keep its articles out of All; tap its chip to read it", false, new Runnable() {
            @Override
            public void run() {
                setMuted(feedId, name, !muted);
            }
        });
        s.row(Glyphs.CHECKALL, "Mark All as Read", null, false, new Runnable() {
            @Override
            public void run() {
                LauncherApp.I.io.execute(new Runnable() {
                    @Override
                    public void run() {
                        LauncherApp.I.feedDb.markAllRead(feedId, null);
                    }
                });
            }
        });
        s.row(Glyphs.SLIDERS, "Feed Settings", "Rename, category, notifications, mute", false, new Runnable() {
            @Override
            public void run() {
                Feed f = LauncherApp.I.feedDb.feed(feedId);
                if (f != null) FeedManagerView.showFeed(getContext(), f);
            }
        });
        s.row(Glyphs.TRASH, "Unsubscribe", "Removes the feed and its articles; saved ones are kept", true, new Runnable() {
            @Override
            public void run() {
                unsubscribe(feedId, name);
            }
        });
        s.show();
    }

    private void showCategoryMenu(final String cat) {
        final Context c = getContext();
        Sheet s = new Sheet(c, cat);
        s.row(Glyphs.PENCIL, "Rename Category", null, false, new Runnable() {
            @Override
            public void run() {
                Prompts.text(c, "Rename Category", "Name", cat, "Save", new Prompts.TextCallback() {
                    @Override
                    public void onText(final String t) {
                        if (t.length() == 0) return;
                        if (LauncherApp.I.prefs.getString("feed_scope", "").equals("c:" + cat)) {
                            LauncherApp.I.prefs.putString("feed_scope", "c:" + t);
                        }
                        LauncherApp.I.io.execute(new Runnable() {
                            @Override
                            public void run() {
                                LauncherApp.I.feedDb.renameCategory(cat, t);
                            }
                        });
                    }
                }).show();
            }
        });
        s.row(Glyphs.TRASH, "Delete Category", "Feeds are kept", true, new Runnable() {
            @Override
            public void run() {
                FeedManagerView.deleteCategory(cat);
            }
        });
        s.show();
    }

    // ---------------------------------------------------------------- actions

    /** Unread (0), All (1) or Saved (2), as if chosen at the top. */
    void show(int which) {
        LauncherApp.I.prefs.putInt("feed_filter", which);
        segmented.select(which);
        FeedDb.clearKept();
        list.setSelection(0);
        load();
    }

    public void refresh() {
        refresh(false);
    }

    /** The check now running is a background one, with nothing on screen to show for it. */
    private boolean quiet;

    /** @param auto a background check on arrival: only speaks up when there is something new. */
    private void refresh(final boolean auto) {
        if (spin != null) return;
        quiet = auto;
        startSpin(!auto);
        if (!auto) {
            FeedDb.clearKept();
            LauncherApp.I.images.retryFailed();
        }
        FeedSync.runner.execute(new Runnable() {
            @Override
            public void run() {
                final int n = FeedSync.refreshAll(getContext(), false);
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        stopSpin();
                        // nothing was reached: try again the next time you come, not in a quarter of an hour
                        if (FeedSync.reachedNothing()) lastAuto = 0;
                        if (!quiet || n > 0) Util.toast(getContext(), FeedSync.summary(n));
                    }
                });
            }
        });
    }

    private void startSpin(boolean showIndicator) {
        if (spin != null) return;
        spin = ValueAnimator.ofFloat(0f, 360f);
        spin.setDuration(900);
        spin.setRepeatCount(ValueAnimator.INFINITE);
        spin.setInterpolator(new android.view.animation.LinearInterpolator());
        spin.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float r = (Float) a.getAnimatedValue();
                pullIndicator.setRotation(r);
            }
        });
        spin.start();
        // a quiet check on arrival doesn't put a spinner over the first article
        if (showIndicator) showSpinner();
    }

    private void showSpinner() {
        pullIndicator.animate().alpha(1f).translationY(Util.dpf(getContext(), 14f)).setDuration(160).start();
    }

    private void stopSpin() {
        if (spin != null) {
            spin.cancel();
            spin = null;
        }
        pullIndicator.animate().alpha(0f).translationY(0f).setDuration(200).start();
        pullIndicator.setRotation(0f);
        settleList();
    }

    private boolean armedTick;

    private void settleList() {
        if (list.getTranslationY() == 0f) return;
        list.animate().translationY(0f).setDuration(280)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).start();
    }

    private final Finger finger = new Finger();

    private boolean handlePull(MotionEvent e) {
        finger.track(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastY = finger.y(e);
                pull = 0;
                pulling = false;
                break;
            case MotionEvent.ACTION_MOVE: {
                boolean atTop = list.getChildCount() == 0
                        || (list.getFirstVisiblePosition() == 0 && list.getChildAt(0).getTop() >= list.getPaddingTop());
                float dy = finger.y(e) - lastY;
                lastY = finger.y(e);
                if (atTop && (dy > 0 || pull > 0)) {
                    pull = Math.max(0, pull + dy * 0.55f);
                    pulling = pull > 4f;
                    if (pulling && spin == null) {
                        float t = Util.clamp(pull / Util.dpf(getContext(), 90f), 0f, 1f);
                        pullIndicator.setAlpha(t);
                        pullIndicator.setTranslationY(Util.lerp(-Util.dpf(getContext(), 10f), Util.dpf(getContext(), 18f), t));
                        pullIndicator.setRotation(pull * 2f);
                        // the list follows the finger, with resistance
                        list.animate().cancel();
                        list.setTranslationY(Math.min(pull * 0.8f, Util.dpf(getContext(), 120f)));
                        if (t >= 1f && !armedTick) {
                            armedTick = true;
                            Util.tick(this);
                        } else if (t < 1f) {
                            armedTick = false;
                        }
                    }
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (pulling && e.getActionMasked() == MotionEvent.ACTION_UP && pull > Util.dpf(getContext(), 90f) && spin == null) {
                    Util.confirm(this);
                    // hold the list down under the spinner while checking, like iOS
                    list.animate().translationY(Util.dpf(getContext(), 56f)).setDuration(220)
                            .setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
                    refresh();
                } else if (pulling && e.getActionMasked() == MotionEvent.ACTION_UP && pull > Util.dpf(getContext(), 90f) && quiet) {
                    // pulled while a background check was already running: that one now shows itself and answers
                    quiet = false;
                    Util.confirm(this);
                    LauncherApp.I.images.retryFailed();
                    showSpinner();
                } else if (spin == null) {
                    pullIndicator.animate().alpha(0f).translationY(0f).setDuration(180).start();
                    settleList();
                }
                pull = 0;
                pulling = false;
                armedTick = false;
                break;
            default:
                break;
        }
        return false;
    }

    /** Catching up after a while away: leave today's, let the older ones go. */
    private void showMarkMenu() {
        Sheet s = new Sheet(getContext(), "Mark as read");
        final long day = 24L * 3600 * 1000;
        String[] names = {"Everything", "Older than a day", "Older than three days", "Older than a week"};
        final long[] ages = {0, day, 3 * day, 7 * day};
        for (int i = 0; i < names.length; i++) {
            final long age = ages[i];
            s.row(i == 0 ? Glyphs.CHECKALL : Glyphs.CLOCK, names[i], null, false, new Runnable() {
                @Override
                public void run() {
                    markAllRead(age == 0 ? 0 : System.currentTimeMillis() - age);
                }
            });
        }
        s.show();
    }

    private void markAllRead() {
        markAllRead(0);
    }

    /** Marks what is shown as read, or only what was published before a moment. */
    private void markAllRead(final long before) {
        final long feedId = scopeFeed();
        final String cat = scopeCategory();
        Util.confirm(this);
        FeedDb.clearKept();
        if (before == 0) ReadPlaces.unlist(null);
        // while searching, only what the search shows; otherwise everything in the chosen feed or category
        final long[] shown;
        if (query.length() > 0) {
            List<Long> l = new ArrayList<Long>();
            for (Article a : items) if (!a.read && (before == 0 || a.published < before)) l.add(a.id);
            shown = new long[l.size()];
            for (int i = 0; i < shown.length; i++) shown[i] = l.get(i);
        } else {
            shown = null;
        }
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                final FeedDb db = LauncherApp.I.feedDb;
                final long[] ids = shown != null ? shown : db.unreadIds(feedId, cat, before);
                db.markRead(ids);
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (ids.length == 0) {
                            act.toast(before == 0 ? "Nothing unread" : "Nothing unread that old", null, null, null);
                            return;
                        }
                        act.toast(ids.length == 1 ? "Marked 1 article as read" : "Marked " + ids.length + " articles as read",
                                "Undo", new Runnable() {
                                    @Override
                                    public void run() {
                                        LauncherApp.I.io.execute(new Runnable() {
                                            @Override
                                            public void run() {
                                                LauncherApp.I.feedDb.setUnread(ids);
                                            }
                                        });
                                    }
                                }, null);
                    }
                });
            }
        });
    }

    private void openArticle(int pos) {
        if (pos < 0 || pos >= items.size()) return;
        long[] ids = new long[items.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = items.get(i).id;
        act.openReader(ids, pos);
    }

    private void showArticleMenu(final Article a) {
        Sheet s = new Sheet(getContext(), null);
        s.row(a.read ? Glyphs.EYEOFF : Glyphs.CHECK, a.read ? "Mark as Unread" : "Mark as Read", null, false, new Runnable() {
            @Override
            public void run() {
                a.read = !a.read;
                final boolean r = a.read;
                if (r) FeedDb.keepVisible(a.id);
                LauncherApp.I.io.execute(new Runnable() {
                    @Override
                    public void run() {
                        LauncherApp.I.feedDb.setRead(a.id, r);
                    }
                });
            }
        });
        if (a.read && ReadPlaces.listed(a.id)) {
            s.row(Glyphs.CHECK, "Finished with It", "Takes it out of Unread", false, new Runnable() {
                @Override
                public void run() {
                    ReadPlaces.unlist(a.id);
                    FeedDb.clearKept();
                    load();
                }
            });
        }
        s.row(Glyphs.BOOKMARK, a.saved ? "Remove from Saved" : "Save for Later", null, false, new Runnable() {
            @Override
            public void run() {
                a.saved = !a.saved;
                final boolean sv = a.saved;
                LauncherApp.I.io.execute(new Runnable() {
                    @Override
                    public void run() {
                        LauncherApp.I.feedDb.setSaved(a.id, sv);
                    }
                });
            }
        });
        if (a.link != null) {
            s.row(Glyphs.OPEN, "Open in Browser", null, false, new Runnable() {
                @Override
                public void run() {
                    act.startSafely(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(a.link)));
                }
            });
            s.row(Glyphs.SHARE, "Share Link", null, false, new Runnable() {
                @Override
                public void run() {
                    act.share(a.title, a.link);
                }
            });
        }
        // a link you saved yourself has no subscription behind it
        if (a.feedId > 0 && !a.savedLink && a.feedTitle != null && a.feedTitle.trim().length() > 0) {
            final String src = a.feedTitle.trim();
            s.row(Glyphs.TRASH, "Unsubscribe from " + src, "Removes this source and its articles; saved ones are kept", true, new Runnable() {
                @Override
                public void run() {
                    unsubscribe(a.feedId, src);
                }
            });
        }
        s.show();
    }

    // ---------------------------------------------------------------- list

    private static boolean hasImage(Article a) {
        return a.image != null && a.image.length() > 0 && LauncherApp.I.prefs.feedImages();
    }

    private final class ArticleAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public Object getItem(int i) {
            return items.get(i);
        }

        @Override
        public long getItemId(int i) {
            return i < items.size() ? items.get(i).id : -1; // Android asks for the row it knew before the list got shorter
        }

        @Override
        public int getViewTypeCount() {
            return 2;
        }

        @Override
        public int getItemViewType(int i) {
            return i == 0 && hasImage(items.get(0)) ? 1 : 0;
        }

        @Override
        public View getView(int i, View convert, ViewGroup parent) {
            Card card;
            if (convert == null) {
                Context c = parent.getContext();
                FrameLayout wrap = new FrameLayout(c);
                card = new Card(c, getItemViewType(i) == 1);
                wrap.addView(card, new FrameLayout.LayoutParams(-1, -2));
                wrap.setTag(card);
                convert = wrap;
            } else {
                card = (Card) convert.getTag();
            }
            card.bind(items.get(i));
            card.place(i == 0, i == items.size() - 1);
            return convert;
        }
    }

    private final class Card extends LinearLayout {
        private final TextView titleV, metaV, summaryV;
        private final ImageView thumb;
        private final LinearLayout textCol;
        private final boolean hero;
        private Raised surface;

        /** Which part of the list's one card this article is: its top, its end, or between. */
        void place(boolean first, boolean last) {
            surface.piece(first, last);
            setForeground(last ? null : new Hairline(Util.dp(getContext(), Aurora.PAD_DP), Math.max(1, Util.dp(getContext(), 1))));
            int side = Util.dp(getContext(), Aurora.PAD_DP), end = Util.dp(getContext(), 10);
            ((View) getParent()).setPadding(side, first ? end : 0, side, last ? end : 0);
        }

        Card(Context c, boolean hero) {
            super(c);
            this.hero = hero;
            setOrientation(hero ? VERTICAL : HORIZONTAL);
            // all the articles on one card, a line between them, the picture on the right
            setBackground(surface = Raised.card(c, Aurora.R_CARD));
            setPadding(Util.dp(c, 20), Util.dp(c, 18), Util.dp(c, 20), Util.dp(c, 18));
            textCol = new LinearLayout(c);
            textCol.setOrientation(VERTICAL);
            metaV = Ui.ellipsized(c, "", hero ? 12f : 11.5f, pal.text3, Ui.medium(), 1);
            titleV = Ui.ellipsized(c, "", hero ? 18f : 15.5f, pal.text, Ui.semibold(), (hero ? 3 : 2) + (Ui.bigText(c) ? 2 : 0));
            titleV.setLineSpacing(0, 1.08f);
            summaryV = Ui.ellipsized(c, "", 13.5f, pal.text2, null, 2);
            if (hero) {
                textCol.addView(metaV, new LinearLayout.LayoutParams(-1, -2));
                LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, -2);
                tl.topMargin = Util.dp(c, 5);
                textCol.addView(titleV, tl);
                LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
                sl.topMargin = Util.dp(c, 6);
                textCol.addView(summaryV, sl);
            } else {
                textCol.addView(titleV, new LinearLayout.LayoutParams(-1, -2));
                LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-1, -2);
                ml.topMargin = Util.dp(c, 5);
                textCol.addView(metaV, ml);
            }
            thumb = new ImageView(c);
            thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumb.setBackground(Gfx.round(Util.withAlpha(pal.text, 0x14), Util.dpf(c, 12f)));
            thumb.setClipToOutline(true);
            // a read article's dimmed picture is drawn straight at 70% (its faint placeholder
            // underneath barely differs), not composed in a buffer of its own for every row as you scroll
            thumb.forceHasOverlappingRendering(false);
            thumb.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(View v, android.graphics.Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), Util.dpf(v.getContext(), 12f));
                }
            });
            if (hero) {
                // the space between belongs to the picture, so it goes too when there is none to show
                LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(-1, Util.dp(c, 150));
                il.bottomMargin = Util.dp(c, 12);
                addView(thumb, il);
                addView(textCol, new LinearLayout.LayoutParams(-1, -2));
            } else {
                addView(textCol, new LinearLayout.LayoutParams(0, -2, 1f));
                int ts = Util.dp(c, 64);
                LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(ts, ts);
                il.leftMargin = Util.dp(c, 12);
                il.gravity = Gravity.CENTER_VERTICAL;
                addView(thumb, il);
            }
        }

        void bind(Article a) {
            StringBuilder m = new StringBuilder();
            m.append(a.feedTitle != null && a.feedTitle.length() > 0 ? a.feedTitle : "Feed");
            m.append("  ·  ").append(Util.relativeTime(a.published));
            if (a.saved) m.append("  ·  Saved");
            ReadPlaces.Place left = ReadPlaces.of(a.id);
            if (left != null) m.append("  ·  ").append(Math.round(left.part * 100)).append("% read");
            metaV.setText(m.toString());
            titleV.setText(a.title == null ? "(untitled)" : a.title);
            // new articles have a bold white title (no dot); read ones step down to regular
            // weight in the secondary grey, which stays easy to read; no fading
            titleV.setTextColor(a.read ? pal.text2 : pal.text);
            titleV.setTypeface(Fonts.bai(a.read ? 400 : 600));
            metaV.setTextColor(a.read ? pal.text3 : pal.text2);
            thumb.setAlpha(a.read ? 0.7f : 1f);
            String sum = a.summary == null ? "" : a.summary.trim();
            summaryV.setText(sum);
            summaryV.setVisibility(hero && sum.length() > 0 ? VISIBLE : GONE);
            boolean img = a.image != null && a.image.length() > 0 && LauncherApp.I.prefs.feedImages();
            thumb.setVisibility(img ? VISIBLE : GONE);
            // ask for the pixels the view actually shows: full width for the hero, 60dp for a thumbnail
            if (img) LauncherApp.I.images.into(thumb, a.image,
                    hero ? getResources().getDisplayMetrics().widthPixels : Util.dp(getContext(), 60));
            else thumb.setTag(null);
        }
    }

    /** The line under an article, inside the list's one card. */
    private static final class Hairline extends android.graphics.drawable.Drawable {
        private final android.graphics.Paint p = new android.graphics.Paint();
        private final int inset, thick;

        Hairline(int inset, int thick) {
            this.inset = inset;
            this.thick = thick;
            p.setColor(Aurora.LINE);
        }

        @Override
        public void draw(android.graphics.Canvas cv) {
            android.graphics.Rect b = getBounds();
            cv.drawRect(b.left + inset, b.bottom - thick, b.right - inset, b.bottom, p);
        }

        @Override
        public void setAlpha(int a) {
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter cf) {
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }
}
