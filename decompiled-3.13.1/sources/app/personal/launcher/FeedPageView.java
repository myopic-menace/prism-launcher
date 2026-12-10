package app.personal.launcher;

import android.R;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.graphics.Outline;
import android.net.Uri;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.TextView;
import app.personal.launcher.FeedDb;
import app.personal.launcher.Gfx;
import app.personal.launcher.Prompts;
import app.personal.launcher.Rows;
import app.personal.launcher.Ui;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/* loaded from: classes.dex */
public class FeedPageView extends FrameLayout implements Ui.InsetsAware, FeedDb.Listener {
    private static final String[] FILTERS = {"Unread", "All", "Saved"};
    private static long lastAuto;
    private final HomeActivity act;
    private final ArticleAdapter adapter;
    private boolean armedTick;
    private boolean attached;
    private final HorizontalScrollView chipScroll;
    private final LinearLayout chips;
    private final LinearLayout column;
    private final TextView countV;
    private final LinearLayout emptyBox;
    private final TextView emptyBtn;
    private final TextView emptySub;
    private final TextView emptyTitle;
    private boolean hasFeeds;
    private int insetBottom;
    private int insetTop;
    private List<Article> items;
    private float lastY;
    private final ListView list;
    private int loadGen;
    private final Ui.IconButton manageBtn;
    private final Ui.IconButton markBtn;
    private final Pal pal;
    private float pull;
    private final View pullIndicator;
    private boolean pulling;
    private String query;
    private final Ui.IconButton searchBtn;
    private final Rows.Segmented segmented;
    private ValueAnimator spin;
    private boolean staleKept;
    private final TextView title;

    /* renamed from: app.personal.launcher.FeedPageView$20, reason: invalid class name */
    class AnonymousClass20 implements Runnable {
        final /* synthetic */ Context val$c;
        final /* synthetic */ String val$cat;

        AnonymousClass20(Context context, String str) {
            this.val$c = context;
            this.val$cat = str;
        }

        @Override // java.lang.Runnable
        public void run() {
            Prompts.text(this.val$c, "Rename Category", "Name", this.val$cat, "Save", new Prompts.TextCallback() { // from class: app.personal.launcher.FeedPageView.20.1
                @Override // app.personal.launcher.Prompts.TextCallback
                public void onText(final String str) {
                    if (str.length() == 0) {
                        return;
                    }
                    if (LauncherApp.I.prefs.getString("feed_scope", "").equals("c:" + AnonymousClass20.this.val$cat)) {
                        LauncherApp.I.prefs.putString("feed_scope", "c:" + str);
                    }
                    LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.FeedPageView.20.1.1
                        @Override // java.lang.Runnable
                        public void run() {
                            LauncherApp.I.feedDb.renameCategory(AnonymousClass20.this.val$cat, str);
                        }
                    });
                }
            }).show();
        }
    }

    private final class ArticleAdapter extends BaseAdapter {
        private ArticleAdapter() {
        }

        @Override // android.widget.Adapter
        public int getCount() {
            return FeedPageView.this.items.size();
        }

        @Override // android.widget.Adapter
        public Object getItem(int i) {
            return FeedPageView.this.items.get(i);
        }

        @Override // android.widget.Adapter
        public long getItemId(int i) {
            return ((Article) FeedPageView.this.items.get(i)).id;
        }

        @Override // android.widget.BaseAdapter, android.widget.Adapter
        public int getItemViewType(int i) {
            return (i == 0 && FeedPageView.hasImage((Article) FeedPageView.this.items.get(0))) ? 1 : 0;
        }

        @Override // android.widget.Adapter
        public View getView(int i, View view, ViewGroup viewGroup) {
            Card card;
            View view2;
            if (view == null) {
                Context context = viewGroup.getContext();
                FrameLayout frameLayout = new FrameLayout(context);
                frameLayout.setPadding(Util.dp(context, 12.0f), Util.dp(context, 5.0f), Util.dp(context, 12.0f), Util.dp(context, 5.0f));
                card = FeedPageView.this.new Card(context, getItemViewType(i) == 1);
                frameLayout.addView(card, new FrameLayout.LayoutParams(-1, -2));
                frameLayout.setTag(card);
                view2 = frameLayout;
            } else {
                card = (Card) view.getTag();
                view2 = view;
            }
            card.bind((Article) FeedPageView.this.items.get(i));
            return view2;
        }

        @Override // android.widget.BaseAdapter, android.widget.Adapter
        public int getViewTypeCount() {
            return 2;
        }
    }

    private final class Card extends LinearLayout {
        private final boolean hero;
        private final TextView metaV;
        private final TextView summaryV;
        private final LinearLayout textCol;
        private final ImageView thumb;
        private final TextView titleV;

        Card(Context context, boolean z) {
            super(context);
            this.hero = z;
            setOrientation(z ? 1 : 0);
            setBackground(new GlassDrawable(FeedPageView.this.pal.night ? 352321535 : FeedPageView.this.pal.card, FeedPageView.this.pal.night ? 704643071 : FeedPageView.this.pal.cardStroke, Util.dpf(context, 0.8f), Util.dpf(context, z ? 22.0f : 18.0f)));
            if (z) {
                setPadding(Util.dp(context, 14.0f), Util.dp(context, 14.0f), Util.dp(context, 14.0f), Util.dp(context, 14.0f));
            } else {
                setPadding(Util.dp(context, 12.0f), Util.dp(context, 12.0f), Util.dp(context, 12.0f), Util.dp(context, 12.0f));
            }
            this.textCol = new LinearLayout(context);
            this.textCol.setOrientation(1);
            this.metaV = Ui.ellipsized(context, "", z ? 12.0f : 11.5f, FeedPageView.this.pal.text3, Ui.medium(), 1);
            this.titleV = Ui.ellipsized(context, "", z ? 18.0f : 14.5f, FeedPageView.this.pal.text, Ui.semibold(), z ? 3 : 2);
            this.titleV.setLineSpacing(0.0f, 1.08f);
            this.summaryV = Ui.ellipsized(context, "", 13.5f, FeedPageView.this.pal.text2, null, 2);
            if (z) {
                this.textCol.addView(this.metaV, new LinearLayout.LayoutParams(-1, -2));
                LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
                layoutParams.topMargin = Util.dp(context, 5.0f);
                this.textCol.addView(this.titleV, layoutParams);
                LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, -2);
                layoutParams2.topMargin = Util.dp(context, 6.0f);
                this.textCol.addView(this.summaryV, layoutParams2);
            } else {
                this.textCol.addView(this.titleV, new LinearLayout.LayoutParams(-1, -2));
                LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(-1, -2);
                layoutParams3.topMargin = Util.dp(context, 5.0f);
                this.textCol.addView(this.metaV, layoutParams3);
            }
            this.thumb = new ImageView(context);
            this.thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            this.thumb.setBackground(Gfx.round(Util.withAlpha(FeedPageView.this.pal.text, 20), Util.dpf(context, 12.0f)));
            this.thumb.setClipToOutline(true);
            this.thumb.setOutlineProvider(new ViewOutlineProvider() { // from class: app.personal.launcher.FeedPageView.Card.1
                @Override // android.view.ViewOutlineProvider
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), Util.dpf(view.getContext(), 12.0f));
                }
            });
            if (z) {
                addView(this.thumb, new LinearLayout.LayoutParams(-1, Util.dp(context, 150.0f)));
                LinearLayout.LayoutParams layoutParams4 = new LinearLayout.LayoutParams(-1, -2);
                layoutParams4.topMargin = Util.dp(context, 12.0f);
                addView(this.textCol, layoutParams4);
                return;
            }
            addView(this.textCol, new LinearLayout.LayoutParams(0, -2, 1.0f));
            LinearLayout.LayoutParams layoutParams5 = new LinearLayout.LayoutParams(Util.dp(context, 60.0f), Util.dp(context, 60.0f));
            layoutParams5.leftMargin = Util.dp(context, 12.0f);
            layoutParams5.gravity = 16;
            addView(this.thumb, layoutParams5);
        }

        void bind(Article article) {
            StringBuilder sb = new StringBuilder();
            sb.append((article.feedTitle == null || article.feedTitle.length() <= 0) ? "Feed" : article.feedTitle);
            sb.append("  ·  ").append(Util.relativeTime(article.published));
            if (article.saved) {
                sb.append("  ·  Saved");
            }
            this.metaV.setText(sb.toString());
            this.titleV.setText(article.title == null ? "(untitled)" : article.title);
            setAlpha(article.read ? 0.58f : 1.0f);
            this.metaV.setTextColor(article.read ? FeedPageView.this.pal.text3 : FeedPageView.this.pal.accent);
            String trim = article.summary == null ? "" : article.summary.trim();
            this.summaryV.setText(trim);
            this.summaryV.setVisibility((!this.hero || trim.length() <= 0) ? 8 : 0);
            boolean z = article.image != null && article.image.length() > 0 && LauncherApp.I.prefs.feedImages();
            this.thumb.setVisibility(z ? 0 : 8);
            if (z) {
                LauncherApp.I.images.into(this.thumb, article.image, this.hero ? getResources().getDisplayMetrics().widthPixels : Util.dp(getContext(), 60.0f));
            } else {
                this.thumb.setTag(null);
            }
        }
    }

    public FeedPageView(Context context) {
        super(context);
        this.query = "";
        this.adapter = new ArticleAdapter();
        this.items = new ArrayList();
        this.act = HomeActivity.I;
        this.pal = this.act.pal;
        if (this.pal.night) {
            setBackground(new Gfx.Orbs(context, -234288109, Gfx.gradA(this.pal), Gfx.gradB(this.pal)).drift());
        } else {
            setBackgroundColor(this.pal.surface);
        }
        this.column = new LinearLayout(context);
        this.column.setOrientation(1);
        addView(this.column, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(16);
        linearLayout.setPadding(Util.dp(context, 20.0f), Util.dp(context, 6.0f), Util.dp(context, 8.0f), 0);
        this.title = Ui.text(context, "Feed", 32.0f, this.pal.text, Ui.bold());
        this.countV = Ui.text(context, "", 12.5f, this.pal.accent, Ui.medium());
        LinearLayout linearLayout2 = new LinearLayout(context);
        linearLayout2.setOrientation(1);
        linearLayout2.addView(this.title, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.topMargin = Util.dp(context, 2.0f);
        linearLayout2.addView(this.countV, layoutParams);
        linearLayout.addView(linearLayout2, new LinearLayout.LayoutParams(0, -2, 1.0f));
        this.searchBtn = new Ui.IconButton(context, 9, this.pal.accent, 24.0f);
        this.searchBtn.setContentDescription("Search articles");
        this.markBtn = new Ui.IconButton(context, 6, this.pal.accent, 24.0f);
        this.markBtn.setContentDescription("Mark all as read");
        this.manageBtn = new Ui.IconButton(context, 8, this.pal.accent, 24.0f);
        this.manageBtn.setContentDescription("Manage feeds");
        linearLayout.addView(this.searchBtn, new LinearLayout.LayoutParams(Util.dp(context, 44.0f), Util.dp(context, 44.0f)));
        linearLayout.addView(this.markBtn, new LinearLayout.LayoutParams(Util.dp(context, 44.0f), Util.dp(context, 44.0f)));
        linearLayout.addView(this.manageBtn, new LinearLayout.LayoutParams(Util.dp(context, 44.0f), Util.dp(context, 44.0f)));
        this.column.addView(linearLayout, new LinearLayout.LayoutParams(-1, -2));
        this.segmented = new Rows.Segmented(context, this.pal, FILTERS, LauncherApp.I.prefs.getInt("feed_filter", 0), new Rows.Choice() { // from class: app.personal.launcher.FeedPageView.1
            @Override // app.personal.launcher.Rows.Choice
            public void onChoice(int i) {
                LauncherApp.I.prefs.putInt("feed_filter", i);
                FeedDb.clearKept();
                FeedPageView.this.load();
            }
        });
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, Util.dp(context, 34.0f));
        layoutParams2.leftMargin = Util.dp(context, 16.0f);
        layoutParams2.rightMargin = Util.dp(context, 16.0f);
        layoutParams2.topMargin = Util.dp(context, 10.0f);
        this.column.addView(this.segmented, layoutParams2);
        this.chipScroll = new HorizontalScrollView(context);
        this.chipScroll.setHorizontalScrollBarEnabled(false);
        this.chipScroll.setOverScrollMode(1);
        this.chips = new LinearLayout(context);
        this.chips.setOrientation(0);
        this.chips.setPadding(Util.dp(context, 12.0f), Util.dp(context, 4.0f), Util.dp(context, 12.0f), Util.dp(context, 4.0f));
        this.chipScroll.addView(this.chips, new FrameLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams3.topMargin = Util.dp(context, 6.0f);
        this.column.addView(this.chipScroll, layoutParams3);
        FrameLayout frameLayout = new FrameLayout(context);
        this.list = new ListView(context);
        this.list.setDivider(null);
        this.list.setDividerHeight(0);
        this.list.setSelector(R.color.transparent);
        this.list.setVerticalScrollBarEnabled(false);
        this.list.setClipToPadding(false);
        this.list.setOverScrollMode(2);
        this.list.setAdapter((ListAdapter) this.adapter);
        frameLayout.addView(this.list, new FrameLayout.LayoutParams(-1, -1));
        this.emptyBox = new LinearLayout(context);
        this.emptyBox.setOrientation(1);
        this.emptyBox.setGravity(17);
        this.emptyBox.setPadding(Util.dp(context, 36.0f), 0, Util.dp(context, 36.0f), Util.dp(context, 60.0f));
        Ui.IconButton iconButton = new Ui.IconButton(context, 16, this.pal.text3, 44.0f);
        iconButton.setClickable(false);
        this.emptyBox.addView(iconButton, new LinearLayout.LayoutParams(Util.dp(context, 64.0f), Util.dp(context, 64.0f)));
        this.emptyTitle = Ui.text(context, "", 19.0f, this.pal.text, Ui.semibold());
        this.emptyTitle.setGravity(17);
        LinearLayout.LayoutParams layoutParams4 = new LinearLayout.LayoutParams(-2, -2);
        layoutParams4.topMargin = Util.dp(context, 12.0f);
        this.emptyBox.addView(this.emptyTitle, layoutParams4);
        this.emptySub = Ui.text(context, "", 14.5f, this.pal.text2, null);
        this.emptySub.setGravity(17);
        this.emptySub.setLineSpacing(0.0f, 1.15f);
        LinearLayout.LayoutParams layoutParams5 = new LinearLayout.LayoutParams(-2, -2);
        layoutParams5.topMargin = Util.dp(context, 6.0f);
        this.emptyBox.addView(this.emptySub, layoutParams5);
        this.emptyBtn = Ui.text(context, "Add a feed", 16.0f, this.pal.onAccent, Ui.semibold());
        this.emptyBtn.setGravity(17);
        this.emptyBtn.setBackground(Gfx.accentPill(context, this.pal));
        this.emptyBtn.setPadding(Util.dp(context, 24.0f), Util.dp(context, 12.0f), Util.dp(context, 24.0f), Util.dp(context, 12.0f));
        LinearLayout.LayoutParams layoutParams6 = new LinearLayout.LayoutParams(-2, -2);
        layoutParams6.topMargin = Util.dp(context, 18.0f);
        this.emptyBox.addView(this.emptyBtn, layoutParams6);
        Ui.pressable(this.emptyBtn);
        this.emptyBtn.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedPageView.2
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                FeedPageView.this.act.openFeedManager();
            }
        });
        frameLayout.addView(this.emptyBox, new FrameLayout.LayoutParams(-1, -1));
        this.emptyBox.setVisibility(8);
        this.pullIndicator = new Ui.IconButton(context, 3, this.pal.accent, 22.0f);
        ((Ui.IconButton) this.pullIndicator).circle(this.pal.surface);
        this.pullIndicator.setAlpha(0.0f);
        this.pullIndicator.setElevation(Util.dpf(context, 6.0f));
        frameLayout.addView(this.pullIndicator, new FrameLayout.LayoutParams(Util.dp(context, 40.0f), Util.dp(context, 40.0f), 49));
        this.column.addView(frameLayout, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        this.searchBtn.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedPageView.3
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                if (FeedPageView.this.query.length() <= 0) {
                    FeedPageView.this.askQuery();
                } else {
                    Util.tick(view);
                    FeedPageView.this.setQuery("");
                }
            }
        });
        this.title.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedPageView.4
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                if (FeedPageView.this.query.length() > 0) {
                    FeedPageView.this.askQuery();
                }
            }
        });
        this.markBtn.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedPageView.5
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                FeedPageView.this.markAllRead();
            }
        });
        this.manageBtn.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedPageView.6
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                FeedPageView.this.act.openFeedManager();
            }
        });
        this.list.setOnItemClickListener(new AdapterView.OnItemClickListener() { // from class: app.personal.launcher.FeedPageView.7
            @Override // android.widget.AdapterView.OnItemClickListener
            public void onItemClick(AdapterView<?> adapterView, View view, int i, long j) {
                FeedPageView.this.openArticle(i);
            }
        });
        this.list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() { // from class: app.personal.launcher.FeedPageView.8
            @Override // android.widget.AdapterView.OnItemLongClickListener
            public boolean onItemLongClick(AdapterView<?> adapterView, View view, int i, long j) {
                if (i < 0 || i >= FeedPageView.this.items.size()) {
                    return false;
                }
                FeedPageView.this.showArticleMenu((Article) FeedPageView.this.items.get(i));
                return true;
            }
        });
        this.list.setOnScrollListener(new AbsListView.OnScrollListener() { // from class: app.personal.launcher.FeedPageView.9
            private final ArrayList<Long> pending = new ArrayList<>();
            private int topSeen;

            @Override // android.widget.AbsListView.OnScrollListener
            public void onScroll(AbsListView absListView, int i, int i2, int i3) {
                if (LauncherApp.I.prefs.getBool("feed_scroll_read", false)) {
                    if (i <= this.topSeen) {
                        this.topSeen = i;
                        return;
                    }
                    if (absListView.getScrollY() == 0 && i > 0 && FeedPageView.this.list.getChildCount() > 0) {
                        for (int i4 = this.topSeen; i4 < i && i4 < FeedPageView.this.items.size(); i4++) {
                            Article article = (Article) FeedPageView.this.items.get(i4);
                            if (!article.read) {
                                article.read = true;
                                this.pending.add(Long.valueOf(article.id));
                                FeedDb.keepVisible(article.id);
                            }
                        }
                    }
                    this.topSeen = i;
                }
            }

            @Override // android.widget.AbsListView.OnScrollListener
            public void onScrollStateChanged(AbsListView absListView, int i) {
                if (i != 0 || this.pending.isEmpty()) {
                    return;
                }
                final long[] jArr = new long[this.pending.size()];
                int i2 = 0;
                while (true) {
                    int i3 = i2;
                    if (i3 >= jArr.length) {
                        this.pending.clear();
                        FeedPageView.this.adapter.notifyDataSetChanged();
                        LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.FeedPageView.9.1
                            @Override // java.lang.Runnable
                            public void run() {
                                LauncherApp.I.feedDb.setReadQuiet(jArr);
                            }
                        });
                        return;
                    }
                    jArr[i3] = this.pending.get(i3).longValue();
                    i2 = i3 + 1;
                }
            }
        });
        this.list.setOnTouchListener(new View.OnTouchListener() { // from class: app.personal.launcher.FeedPageView.10
            @Override // android.view.View.OnTouchListener
            public boolean onTouch(View view, MotionEvent motionEvent) {
                return FeedPageView.this.handlePull(motionEvent);
            }
        });
    }

    private void addChip(final String str, final String str2, boolean z) {
        final long j;
        Context context = getContext();
        TextView ellipsized = Ui.ellipsized(context, str, 14.0f, z ? this.pal.onAccent : this.pal.text, Ui.medium(), 1);
        ellipsized.setMaxWidth(Util.dp(context, 180.0f));
        ellipsized.setPadding(Util.dp(context, 14.0f), Util.dp(context, 7.0f), Util.dp(context, 14.0f), Util.dp(context, 7.0f));
        ellipsized.setBackground(z ? Gfx.accentPill(context, this.pal) : Gfx.pill(context, this.pal.field));
        ellipsized.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.FeedPageView.13
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Util.tick(view);
                LauncherApp.I.prefs.putString("feed_scope", str2);
                FeedDb.clearKept();
                FeedPageView.this.list.setSelection(0);
                FeedPageView.this.load();
            }
        });
        if (str2.startsWith("f:")) {
            try {
                j = Long.parseLong(str2.substring(2));
            } catch (Exception e) {
                j = 0;
            }
            ellipsized.setOnLongClickListener(new Ui.LongPress() { // from class: app.personal.launcher.FeedPageView.14
                @Override // android.view.View.OnLongClickListener
                public boolean onLongClick(View view) {
                    Util.longPress(view);
                    FeedPageView.this.showFeedMenu(j, str);
                    return true;
                }
            });
        }
        if (str2.startsWith("c:")) {
            final String substring = str2.substring(2);
            ellipsized.setOnLongClickListener(new Ui.LongPress() { // from class: app.personal.launcher.FeedPageView.15
                @Override // android.view.View.OnLongClickListener
                public boolean onLongClick(View view) {
                    Util.longPress(view);
                    FeedPageView.this.showCategoryMenu(substring);
                    return true;
                }
            });
        }
        Ui.pressable(ellipsized);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.rightMargin = Util.dp(context, 8.0f);
        this.chips.addView(ellipsized, layoutParams);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void askQuery() {
        Prompts.text(getContext(), "Search Articles", "Words in title, summary or source", this.query, "Search", new Prompts.TextCallback() { // from class: app.personal.launcher.FeedPageView.11
            @Override // app.personal.launcher.Prompts.TextCallback
            public void onText(String str) {
                FeedPageView.this.setQuery(str.trim());
            }
        }).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void buildChips(List<Feed> list, List<String> list2) {
        boolean z;
        String str;
        getContext();
        this.chips.removeAllViews();
        String string = LauncherApp.I.prefs.getString("feed_scope", "");
        if (string.startsWith("f:")) {
            Iterator<Feed> it = list.iterator();
            z = true;
            while (it.hasNext()) {
                z = string.equals(new StringBuilder().append("f:").append(it.next().id).toString()) ? false : z;
            }
        } else {
            z = false;
        }
        if (z || (string.startsWith("c:") && !list2.contains(string.substring(2)))) {
            LauncherApp.I.prefs.putString("feed_scope", "");
            load();
            str = "";
        } else {
            str = string;
        }
        addChip("All", "", str.length() == 0);
        for (String str2 : list2) {
            addChip(str2, "c:" + str2, str.equals("c:" + str2));
        }
        for (Feed feed : list) {
            addChip(feed.displayTitle(), "f:" + feed.id, str.equals("f:" + feed.id));
        }
        this.chipScroll.setVisibility(list.isEmpty() ? 8 : 0);
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    /* JADX WARN: Code restructure failed: missing block: B:3:0x000e, code lost:
    
        return false;
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public boolean handlePull(android.view.MotionEvent r10) {
        /*
            Method dump skipped, instructions count: 366
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: app.personal.launcher.FeedPageView.handlePull(android.view.MotionEvent):boolean");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static boolean hasImage(Article article) {
        return article.image != null && article.image.length() > 0 && LauncherApp.I.prefs.feedImages();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void load() {
        if (this.attached) {
            final int i = this.loadGen + 1;
            this.loadGen = i;
            int i2 = LauncherApp.I.prefs.getInt("feed_filter", 0);
            final String str = this.query;
            final String str2 = (str.length() <= 0 || i2 != 0) ? i2 == 0 ? FeedDb.UNREAD_KEPT : i2 == 2 ? FeedDb.SAVED : FeedDb.ALL : FeedDb.ALL;
            final long scopeFeed = scopeFeed();
            final String scopeCategory = scopeCategory();
            LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.FeedPageView.12
                @Override // java.lang.Runnable
                public void run() {
                    FeedDb feedDb = LauncherApp.I.feedDb;
                    final List<Article> articles = feedDb.articles(str2, scopeFeed, scopeCategory, str, 300);
                    final List<Feed> feeds = feedDb.feeds();
                    final List<String> categories = feedDb.categories();
                    final int countArticles = feedDb.countArticles(FeedDb.UNREAD, 0L, null, null, 999);
                    LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.FeedPageView.12.1
                        @Override // java.lang.Runnable
                        public void run() {
                            String str3;
                            if (i != FeedPageView.this.loadGen) {
                                return;
                            }
                            FeedPageView.this.items = articles;
                            FeedPageView.this.hasFeeds = !feeds.isEmpty();
                            TextView textView = FeedPageView.this.countV;
                            if (feeds.isEmpty()) {
                                str3 = "";
                            } else if (countArticles == 0) {
                                str3 = "All caught up";
                            } else {
                                str3 = countArticles + (countArticles >= 999 ? "+" : "") + " unread";
                            }
                            textView.setText(str3);
                            FeedPageView.this.adapter.notifyDataSetChanged();
                            FeedPageView.this.buildChips(feeds, categories);
                            FeedPageView.this.updateEmpty(feeds, str2);
                        }
                    });
                }
            });
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void markAllRead() {
        final long[] jArr;
        final long scopeFeed = scopeFeed();
        final String scopeCategory = scopeCategory();
        Util.confirm(this);
        FeedDb.clearKept();
        if (this.query.length() > 0) {
            ArrayList arrayList = new ArrayList();
            for (Article article : this.items) {
                if (!article.read) {
                    arrayList.add(Long.valueOf(article.id));
                }
            }
            jArr = new long[arrayList.size()];
            int i = 0;
            while (true) {
                int i2 = i;
                if (i2 >= jArr.length) {
                    break;
                }
                jArr[i2] = ((Long) arrayList.get(i2)).longValue();
                i = i2 + 1;
            }
        } else {
            jArr = null;
        }
        LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.FeedPageView.24

            /* renamed from: app.personal.launcher.FeedPageView$24$1, reason: invalid class name */
            class AnonymousClass1 implements Runnable {
                final /* synthetic */ long[] val$ids;

                AnonymousClass1(long[] jArr) {
                    this.val$ids = jArr;
                }

                @Override // java.lang.Runnable
                public void run() {
                    if (this.val$ids.length == 0) {
                        FeedPageView.this.act.toast("Nothing unread", null, null, null);
                    } else {
                        FeedPageView.this.act.toast(this.val$ids.length == 1 ? "Marked 1 article as read" : "Marked " + this.val$ids.length + " articles as read", "Undo", new Runnable() { // from class: app.personal.launcher.FeedPageView.24.1.1
                            @Override // java.lang.Runnable
                            public void run() {
                                LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.FeedPageView.24.1.1.1
                                    @Override // java.lang.Runnable
                                    public void run() {
                                        LauncherApp.I.feedDb.setUnread(AnonymousClass1.this.val$ids);
                                    }
                                });
                            }
                        }, null);
                    }
                }
            }

            @Override // java.lang.Runnable
            public void run() {
                FeedDb feedDb = LauncherApp.I.feedDb;
                long[] unreadIds = jArr != null ? jArr : feedDb.unreadIds(scopeFeed, scopeCategory);
                feedDb.markRead(unreadIds);
                LauncherApp.I.main.post(new AnonymousClass1(unreadIds));
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openArticle(int i) {
        if (i < 0 || i >= this.items.size()) {
            return;
        }
        long[] jArr = new long[this.items.size()];
        int i2 = 0;
        while (true) {
            int i3 = i2;
            if (i3 >= jArr.length) {
                this.act.openReader(jArr, i);
                return;
            } else {
                jArr[i3] = this.items.get(i3).id;
                i2 = i3 + 1;
            }
        }
    }

    private void refresh(final boolean z) {
        if (this.spin != null) {
            return;
        }
        startSpin(!z);
        if (!z) {
            FeedDb.clearKept();
        }
        FeedSync.runner.execute(new Runnable() { // from class: app.personal.launcher.FeedPageView.22
            @Override // java.lang.Runnable
            public void run() {
                final int refreshAll = FeedSync.refreshAll(FeedPageView.this.getContext(), false);
                LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.FeedPageView.22.1
                    @Override // java.lang.Runnable
                    public void run() {
                        FeedPageView.this.stopSpin();
                        if (!z || refreshAll > 0) {
                            Util.toast(FeedPageView.this.getContext(), FeedSync.summary(refreshAll));
                        }
                    }
                });
            }
        });
    }

    private String scopeCategory() {
        String string = LauncherApp.I.prefs.getString("feed_scope", "");
        if (string.startsWith("c:")) {
            return string.substring(2);
        }
        return null;
    }

    private long scopeFeed() {
        String string = LauncherApp.I.prefs.getString("feed_scope", "");
        if (!string.startsWith("f:")) {
            return 0L;
        }
        try {
            return Long.parseLong(string.substring(2));
        } catch (Exception e) {
            return 0L;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void setQuery(String str) {
        this.query = str;
        this.title.setText(this.query.length() == 0 ? "Feed" : "“" + this.query + "”");
        this.title.setTextSize(this.query.length() == 0 ? 32.0f : 24.0f);
        this.searchBtn.set(this.query.length() == 0 ? 9 : 2, false);
        this.searchBtn.setContentDescription(this.query.length() == 0 ? "Search articles" : "Clear search");
        this.list.setSelection(0);
        load();
    }

    private void settleList() {
        if (this.list.getTranslationY() == 0.0f) {
            return;
        }
        this.list.animate().translationY(0.0f).setDuration(280L).setInterpolator(new DecelerateInterpolator(1.6f)).start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showArticleMenu(final Article article) {
        Sheet sheet = new Sheet(getContext(), null);
        sheet.row(article.read ? 17 : 5, article.read ? "Mark as Unread" : "Mark as Read", null, false, new Runnable() { // from class: app.personal.launcher.FeedPageView.25
            @Override // java.lang.Runnable
            public void run() {
                article.read = !article.read;
                final boolean z = article.read;
                if (z) {
                    FeedDb.keepVisible(article.id);
                }
                LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.FeedPageView.25.1
                    @Override // java.lang.Runnable
                    public void run() {
                        LauncherApp.I.feedDb.setRead(article.id, z);
                    }
                });
            }
        });
        sheet.row(4, article.saved ? "Remove from Saved" : "Save for Later", null, false, new Runnable() { // from class: app.personal.launcher.FeedPageView.26
            @Override // java.lang.Runnable
            public void run() {
                article.saved = !article.saved;
                final boolean z = article.saved;
                LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.FeedPageView.26.1
                    @Override // java.lang.Runnable
                    public void run() {
                        LauncherApp.I.feedDb.setSaved(article.id, z);
                    }
                });
            }
        });
        if (article.link != null) {
            sheet.row(11, "Open in Browser", null, false, new Runnable() { // from class: app.personal.launcher.FeedPageView.27
                @Override // java.lang.Runnable
                public void run() {
                    FeedPageView.this.act.startSafely(new Intent("android.intent.action.VIEW", Uri.parse(article.link)));
                }
            });
            sheet.row(10, "Share Link", null, false, new Runnable() { // from class: app.personal.launcher.FeedPageView.28
                @Override // java.lang.Runnable
                public void run() {
                    FeedPageView.this.act.share(article.title, article.link);
                }
            });
        }
        if (article.feedId > 0 && article.feedTitle != null && article.feedTitle.trim().length() > 0) {
            final String trim = article.feedTitle.trim();
            sheet.row(12, "Unsubscribe from " + trim, "Removes this source and its articles; saved ones are kept", true, new Runnable() { // from class: app.personal.launcher.FeedPageView.29
                @Override // java.lang.Runnable
                public void run() {
                    FeedPageView.this.unsubscribe(article.feedId, trim);
                }
            });
        }
        sheet.show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showCategoryMenu(final String str) {
        Context context = getContext();
        Sheet sheet = new Sheet(context, str);
        sheet.row(24, "Rename Category", null, false, new AnonymousClass20(context, str));
        sheet.row(12, "Delete Category", "Feeds are kept", true, new Runnable() { // from class: app.personal.launcher.FeedPageView.21
            @Override // java.lang.Runnable
            public void run() {
                LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.FeedPageView.21.1
                    @Override // java.lang.Runnable
                    public void run() {
                        LauncherApp.I.feedDb.renameCategory(str, null);
                    }
                });
            }
        });
        sheet.show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showFeedMenu(final long j, final String str) {
        Sheet sheet = new Sheet(getContext(), str);
        sheet.row(6, "Mark All as Read", null, false, new Runnable() { // from class: app.personal.launcher.FeedPageView.16
            @Override // java.lang.Runnable
            public void run() {
                LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.FeedPageView.16.1
                    @Override // java.lang.Runnable
                    public void run() {
                        LauncherApp.I.feedDb.markAllRead(j, null);
                    }
                });
            }
        });
        sheet.row(8, "Feed Settings", "Rename, category, notifications", false, new Runnable() { // from class: app.personal.launcher.FeedPageView.17
            @Override // java.lang.Runnable
            public void run() {
                FeedPageView.this.act.openFeedManager();
            }
        });
        sheet.row(12, "Unsubscribe", "Removes the feed and its articles; saved ones are kept", true, new Runnable() { // from class: app.personal.launcher.FeedPageView.18
            @Override // java.lang.Runnable
            public void run() {
                FeedPageView.this.unsubscribe(j, str);
            }
        });
        sheet.show();
    }

    private void startSpin(boolean z) {
        if (this.spin != null) {
            return;
        }
        this.spin = ValueAnimator.ofFloat(0.0f, 360.0f);
        this.spin.setDuration(900L);
        this.spin.setRepeatCount(-1);
        this.spin.setInterpolator(new LinearInterpolator());
        this.spin.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: app.personal.launcher.FeedPageView.23
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public void onAnimationUpdate(ValueAnimator valueAnimator) {
                FeedPageView.this.pullIndicator.setRotation(((Float) valueAnimator.getAnimatedValue()).floatValue());
            }
        });
        this.spin.start();
        if (z) {
            this.pullIndicator.animate().alpha(1.0f).translationY(Util.dpf(getContext(), 14.0f)).setDuration(160L).start();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void stopSpin() {
        if (this.spin != null) {
            this.spin.cancel();
            this.spin = null;
        }
        this.pullIndicator.animate().alpha(0.0f).translationY(0.0f).setDuration(200L).start();
        this.pullIndicator.setRotation(0.0f);
        settleList();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void unsubscribe(final long j, final String str) {
        Prompts.confirm(getContext(), "Unsubscribe from " + str + "?", "Its articles go too, except the ones you saved.", "Unsubscribe", new Runnable() { // from class: app.personal.launcher.FeedPageView.19
            @Override // java.lang.Runnable
            public void run() {
                if (LauncherApp.I.prefs.getString("feed_scope", "").equals("f:" + j)) {
                    LauncherApp.I.prefs.putString("feed_scope", "");
                }
                LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.FeedPageView.19.1
                    @Override // java.lang.Runnable
                    public void run() {
                        LauncherApp.I.feedDb.deleteFeed(j);
                    }
                });
                FeedPageView.this.act.toast("Unsubscribed from " + str, null, null, null);
            }
        }).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateEmpty(List<Feed> list, String str) {
        boolean isEmpty = this.items.isEmpty();
        this.emptyBox.setVisibility(isEmpty ? 0 : 8);
        if (isEmpty) {
            if (list.isEmpty()) {
                this.emptyTitle.setText("No feeds yet");
                this.emptySub.setText("Add a site, import an OPML file, or paste a feed address.");
                this.emptyBtn.setVisibility(0);
                this.emptyBtn.setText("Add a feed");
                return;
            }
            if (this.query.length() > 0) {
                this.emptyTitle.setText("No matches");
                this.emptySub.setText("Nothing found for “" + this.query + "”. Clear the search to see everything.");
                this.emptyBtn.setVisibility(8);
            } else if (FeedDb.SAVED.equals(str)) {
                this.emptyTitle.setText("Nothing saved");
                this.emptySub.setText("Touch and hold an article, then choose Save.");
                this.emptyBtn.setVisibility(8);
            } else if (FeedDb.UNREAD_KEPT.equals(str)) {
                this.emptyTitle.setText("All caught up");
                this.emptySub.setText("You’ve read everything. Pull down to check for new articles.");
                this.emptyBtn.setVisibility(8);
            } else {
                this.emptyTitle.setText("No articles");
                this.emptySub.setText("Pull down to refresh.");
                this.emptyBtn.setVisibility(8);
            }
        }
    }

    public boolean isOverHScroller(float f, float f2) {
        int[] iArr = new int[2];
        this.chipScroll.getLocationOnScreen(iArr);
        return f2 >= ((float) iArr[1]) && f2 <= ((float) (iArr[1] + this.chipScroll.getHeight())) && this.chipScroll.getWidth() > 0;
    }

    @Override // android.view.ViewGroup, android.view.View
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        this.attached = true;
        LauncherApp.I.feedDb.addListener(this);
        load();
    }

    @Override // android.view.ViewGroup, android.view.View
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        this.attached = false;
        LauncherApp.I.feedDb.removeListener(this);
    }

    @Override // app.personal.launcher.FeedDb.Listener
    public void onFeedDataChanged() {
        load();
    }

    @Override // app.personal.launcher.Ui.InsetsAware
    public void onInsets(int i, int i2, int i3, int i4, int i5) {
        this.insetTop = i;
        this.insetBottom = i2;
        this.column.setPadding(i3, i, i4, 0);
        this.list.setPadding(0, Util.dp(getContext(), 4.0f), 0, Util.dp(getContext(), 48.0f) + i2);
    }

    public void onSettled(boolean z) {
        if (!z) {
            if (FeedDb.clearKept()) {
                this.staleKept = true;
                return;
            }
            return;
        }
        if (this.staleKept) {
            this.staleKept = false;
            load();
        }
        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis - lastAuto <= 900000 || !this.hasFeeds) {
            return;
        }
        lastAuto = currentTimeMillis;
        refresh(true);
    }

    public void refresh() {
        refresh(false);
    }
}
