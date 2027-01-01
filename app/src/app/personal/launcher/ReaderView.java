package app.personal.launcher;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.Html;
import android.text.method.LinkMovementMethod;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** In-app article reader with full-text extraction. */
public class ReaderView extends Pane {
    private static final int[] SIZES = {15, 17, 19, 21, 24};

    private final long[] ids;
    private final int index;
    private final LinearLayout column;
    private final LinearLayout bar;
    private final ScrollView scroll;
    private final LinearLayout body;
    private final Ui.IconButton saveBtn, fullBtn;
    private Ui.IconButton backBtn, textBtn, moreBtn;
    private final View progressDot;
    private Article article;
    private List<Prepared> prepared;
    private boolean fullLoaded;
    private boolean destroyed;

    private static final class Prepared {
        HtmlBlocks.Block b;
        CharSequence text;
    }

    private int bgc, tx, tx2, tx3;
    private boolean lightTheme, serif;

    private void applyTheme() {
        int th = LauncherApp.I.prefs.getInt("reader_theme", 0);
        serif = LauncherApp.I.prefs.getInt("reader_font", 0) == 1;
        switch (th) {
            case 1: bgc = 0xFFFBFAF7; tx = 0xFF1C1C1E; lightTheme = true; break;
            case 2: bgc = 0xFFF4ECD8; tx = 0xFF3B3226; lightTheme = true; break;
            case 3: bgc = 0xFF000000; tx = 0xFFE8E8EA; lightTheme = false; break;
            default: bgc = pal.paneBg; tx = pal.text; lightTheme = false; break;
        }
        if (th == 0) {
            tx2 = pal.text2;
            tx3 = pal.text3;
        } else {
            tx2 = Util.withAlpha(tx, 0xBF);
            tx3 = Util.withAlpha(tx, 0x80);
        }
    }

    boolean lightTheme() {
        return lightTheme;
    }

    // Serif reads in Literata; Sans in the interface font
    private Typeface bodyFace() {
        return serif ? Fonts.serif(400) : Fonts.regular();
    }

    private Typeface boldFace() {
        return serif ? Fonts.serif(700) : Ui.bold();
    }

    /** Accent colours that read on the current reader theme (deeper on paper and sepia). */
    private int accentA() {
        if (aurora()) return Aurora.A1;
        return lightTheme ? Tint.startDeep() : Tint.start();
    }

    /**
     * Accent for the reader's own controls: the pane accent when the reader theme matches the
     * phone's light/dark mode, otherwise one that reads on the page (3.10.1: on Paper or Sepia in
     * dark mode the toolbar, links and Previous/Next were nearly invisible).
     */
    private int accent() {
        return !lightTheme ? pal.accent : accentA();
    }

    /** Recolours the toolbar and progress line for the current reader theme. */
    private void tintBar() {
        int a = accent();
        backBtn.setColor(a);
        textBtn.setColor(a);
        moreBtn.setColor(a);
        saveBtn.setColor(a);
        fullBtn.setColor(fullLoaded ? tx3 : a);
        Context c = getContext();
        if (aurora()) {
            // Moonglass's no-blur glass (solid #111522, edge, top line, inner line): the article's text
            // scrolls underneath, so it must not show through the icons. No glare: the page stays calm.
            bar.setBackground(new GlassDrawable(Aurora.GLASS_SOLID, Aurora.EDGE, Util.dpf(c, 1f), Util.dpf(c, Aurora.R_READ))
                    .moonglass());
        } else {
            // the bar in the page's own colour, a shade apart from it, on Paper, Sepia and Black
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setColor(Util.mix(bgc, tx, 0.07f));
            g.setStroke(Math.max(1, Util.dp(c, 1f)), Util.withAlpha(tx, 0x24));
            g.setCornerRadius(Util.dpf(c, Aurora.R_READ));
            bar.setBackground(g);
        }
        if (aurora()) {
            // Moonglass: the reading progress is the palette gradient, still (no shimmer on the reading page)
            progressDot.setBackground(Aurora.thickDrawable(Util.dpf(getContext(), 1.5f)));
        } else if (!lightTheme) {
            // still: a shimmer here redrew the page the whole time you read
            progressDot.setBackground(Aurora.stillFill(0));
        } else {
            progressDot.setBackground(new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, new int[]{accentA(), accentB()}));
        }
    }

    /** Northlight applies: the default reader theme in dark mode. */
    private boolean aurora() {
        return !lightTheme && LauncherApp.I.prefs.getInt("reader_theme", 0) == 0;
    }

    /** The Aurora backdrop behind the reader's default theme in dark mode; a flat page colour otherwise. */
    private void paintBackground() {
        // Northlight's calm blue backdrop with no band of light: long text needs an even, dark page behind it
        if (aurora()) setBackground(new AuroraSky());
        else setBackgroundColor(bgc);
    }

    private int accentB() {
        if (aurora()) return Aurora.A3;
        return lightTheme ? Tint.endDeep() : Tint.end();
    }

    private boolean dropCapPending;
    private int lastType = -1; // the block above the one being added, for the gap between them

    public ReaderView(Context c, long[] ids, int index) {
        super(c, PUSH);
        this.ids = ids;
        this.index = index;
        applyTheme();
        paintBackground();
        column = new LinearLayout(c);
        column.setOrientation(LinearLayout.VERTICAL);
        addView(column, new FrameLayout.LayoutParams(-1, -1));

        bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Util.dp(c, 8), 0, Util.dp(c, 8), 0);
        Ui.IconButton back = new Ui.IconButton(c, Glyphs.BACK, pal.accent, 24f);
        backBtn = back;
        back.setContentDescription("Back");
        back.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
        bar.addView(back, new LinearLayout.LayoutParams(Util.dp(c, 44), Util.dp(c, 48)));
        View fill = new View(c);
        bar.addView(fill, new LinearLayout.LayoutParams(0, 1, 1f));
        progressDot = new View(c);
        saveBtn = new Ui.IconButton(c, Glyphs.BOOKMARK, pal.accent, 22f);
        saveBtn.setContentDescription("Save");
        fullBtn = new Ui.IconButton(c, Glyphs.PAGE, pal.accent, 22f);
        fullBtn.setContentDescription("Load full article");
        textBtn = new Ui.IconButton(c, Glyphs.TEXT, pal.accent, 24f);
        textBtn.setContentDescription("Text and theme");
        moreBtn = new Ui.IconButton(c, Glyphs.MORE, pal.accent, 22f);
        moreBtn.setContentDescription("More");
        bar.addView(fullBtn, new LinearLayout.LayoutParams(Util.dp(c, 44), Util.dp(c, 48)));
        bar.addView(textBtn, new LinearLayout.LayoutParams(Util.dp(c, 44), Util.dp(c, 48)));
        bar.addView(saveBtn, new LinearLayout.LayoutParams(Util.dp(c, 44), Util.dp(c, 48)));
        bar.addView(moreBtn, new LinearLayout.LayoutParams(Util.dp(c, 44), Util.dp(c, 48)));
        // Skyglass (Reader B): the controls float in a glass bar at the bottom, in thumb reach,
        // and the page runs to the top with only the reading progress above it
        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(-1, Util.dp(c, 60), Gravity.BOTTOM);
        barLp.leftMargin = barLp.rightMargin = Util.dp(c, Aurora.PAD_DP);
        addView(bar, barLp);
        bar.setElevation(Util.dpf(c, 8f));
        // reading progress: a hairline at the top that fills as you scroll
        tintBar();
        progressDot.setPivotX(0f);
        progressDot.setScaleX(0f);
        column.addView(progressDot, new LinearLayout.LayoutParams(-1, Util.dp(c, 3)));

        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body, new FrameLayout.LayoutParams(-1, -2));
        column.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        scroll.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            @Override
            public void onScrollChange(View v, int x, int y, int ox, int oy) {
                updateProgress();
                if (returning != null) return;
                removeCallbacks(keepPlace);
                postDelayed(keepPlace, 700);
            }
        });
        // pictures above still load and grow: the line you left at stays put until you touch the page
        body.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (returning != null && b - t != ob - ot) scroll.post(goBack);
            }
        });
        scroll.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, android.view.MotionEvent e) {
                returning = null;
                return false;
            }
        });

        saveBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleSaved();
            }
        });
        fullBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                loadFull(true);
            }
        });
        textBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                showTextSize();
            }
        });
        moreBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                showMore();
            }
        });
        setVisibility(INVISIBLE);
        load();
    }

    @Override
    protected void applyInsets() {
        Context c = getContext();
        column.setPadding(insetLeft, insetTop, insetRight, 0);
        FrameLayout.LayoutParams blp = (FrameLayout.LayoutParams) bar.getLayoutParams();
        // where the dock and the drawer's bar are: 20dp in from the sides, 14dp up
        blp.bottomMargin = insetBottom + Util.dp(c, 14);
        blp.leftMargin = insetLeft + Util.dp(c, Aurora.PAD_DP);
        blp.rightMargin = insetRight + Util.dp(c, Aurora.PAD_DP);
        bar.setLayoutParams(blp);
        // room to read the last lines above the floating bar
        scroll.setPadding(0, Util.dp(c, 8), 0, insetBottom + Util.dp(c, 14 + 60 + 28));
    }

    @Override
    public void onHidden() {
        removeCallbacks(keepPlace);
        rememberPlace();
        destroyed = true;
    }

    // ---------------------------------------------------------------- your place

    /** Where you left off last time, until the page has settled there or you touch it. */
    private ReadPlaces.Place returning;
    private boolean placed;
    private final Runnable keepPlace = new Runnable() {
        @Override
        public void run() {
            rememberPlace();
        }
    };
    private final Runnable goBack = new Runnable() {
        @Override
        public void run() {
            if (destroyed || returning == null || body.getHeight() == 0) return;
            int y;
            if (body.getChildCount() == returning.blocks && returning.block < returning.blocks) {
                View v = body.getChildAt(returning.block);
                y = v.getTop() + Math.round(returning.into * v.getHeight());
            } else {
                y = Math.round(returning.part * range()); // the article changed since
            }
            scroll.scrollTo(0, y);
            updateProgress();
        }
    };

    private int range() {
        return body.getHeight() - (scroll.getHeight() - scroll.getPaddingBottom());
    }

    private void rememberPlace() {
        if (article == null || fetching || destroyed || !placed || returning != null || scroll.getHeight() == 0) return;
        int range = range(), y = scroll.getScrollY();
        float part = range <= 0 ? 1f : y / (float) range;
        // short enough to see at a glance, only just opened, or read to the end: nothing to come back to
        if (range < scroll.getHeight() / 2 || part < ReadPlaces.BEGUN || part > ReadPlaces.DONE) {
            ReadPlaces.forget(article.id);
            return;
        }
        ReadPlaces.Place p = new ReadPlaces.Place();
        p.blocks = body.getChildCount();
        p.part = part;
        p.at = System.currentTimeMillis();
        for (int i = 0; i < p.blocks; i++) {
            View v = body.getChildAt(i);
            if (v.getHeight() == 0 || v.getBottom() <= y) continue;
            p.block = i;
            p.into = (y - v.getTop()) / (float) v.getHeight();
            break;
        }
        ReadPlaces.put(article.id, p);
    }

    /** Opened again: back to the line you left, with a way to the top. */
    private void returnToPlace() {
        placed = true;
        returning = ReadPlaces.of(article.id);
        if (returning == null) return;
        goBack.run();
        final HomeActivity act = HomeActivity.I;
        if (act != null) act.toast("Back where you left off", "Top", new Runnable() {
            @Override
            public void run() {
                returning = null;
                scroll.smoothScrollTo(0, 0);
            }
        }, null);
    }

    // ---------------------------------------------------------------- loading

    private void load() {
        showMessage("Loading…");
        final long id = ids[index];
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                final FeedDb db = LauncherApp.I.feedDb;
                final Article a = db.article(id);
                if (a != null && !a.read) {
                    FeedDb.keepVisible(id);
                    db.setRead(id, true);
                }
                // read here, so its notification has done its job
                if (a != null) FeedSync.clearNotification(getContext(), a);
                final List<Prepared> prep = a == null ? null : prepare(a.content, a.link);
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed) return;
                        article = a;
                        prepared = prep;
                        if (a == null) {
                            showMessage("This article is no longer available.");
                            return;
                        }
                        showSaved(a.saved);
                        boolean more = shortText(prep) && a.link != null;
                        fetching = more;
                        render();
                        if (more) loadFull(false);
                    }
                });
            }
        });
    }

    private static boolean shortText(List<Prepared> prep) {
        if (prep == null) return true;
        int n = 0;
        for (Prepared p : prep) if (p.text != null) n += p.text.length();
        return n < 500;
    }

    private List<Prepared> prepare(String html, String base) {
        List<Prepared> out = new ArrayList<Prepared>();
        if (html == null || html.length() == 0) return out;
        List<HtmlBlocks.Block> blocks = HtmlBlocks.parse(html, base);
        for (HtmlBlocks.Block b : blocks) {
            Prepared p = new Prepared();
            p.b = b;
            if (b.html != null) {
                try {
                    p.text = Html.fromHtml(b.html, Html.FROM_HTML_MODE_COMPACT);
                } catch (Exception e) {
                    p.text = b.html;
                }
                p.text = trimTrailing(p.text);
            }
            out.add(p);
        }
        return out;
    }

    private static CharSequence trimTrailing(CharSequence s) {
        int e = s.length();
        while (e > 0 && Character.isWhitespace(s.charAt(e - 1))) e--;
        return s.subSequence(0, e);
    }

    /** The full article is on its way; a line under the short text says so. */
    private boolean fetching;

    private void loadFull(final boolean manual) {
        if (article == null || article.link == null || fullLoaded) {
            if (manual) Util.toast(getContext(), article != null && article.link == null ? "This article has no page to load" : "Already showing the full article");
            return;
        }
        fullLoaded = true;
        fullBtn.setColor(tx3);
        final Article a = article;
        if (manual) Util.toast(getContext(), "Loading full article…");
        LauncherApp.I.net.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    ArticleExtractor.Extracted x = ArticleExtractor.extract(a.link);
                    List<HtmlBlocks.Block> blocks = HtmlBlocks.parse(x.html, x.base);
                    final List<Prepared> prep = new ArrayList<Prepared>();
                    for (HtmlBlocks.Block b : blocks) {
                        Prepared p = new Prepared();
                        p.b = b;
                        if (b.html != null) {
                            try {
                                p.text = trimTrailing(Html.fromHtml(b.html, Html.FROM_HTML_MODE_COMPACT));
                            } catch (Exception e) {
                                p.text = b.html;
                            }
                        }
                        prep.add(p);
                    }
                    final boolean better = !prep.isEmpty() && (!shortText(prep) || shortText(prepared));
                    if (better) LauncherApp.I.feedDb.updateContent(a.id, x.html);
                    LauncherApp.I.main.post(new Runnable() {
                        @Override
                        public void run() {
                            fetching = false;
                            if (destroyed) return;
                            if (better) {
                                prepared = prep;
                                fullBtn.setContentDescription("Full article shown");
                            } else {
                                // the page had nothing to add: don't say it is shown
                                fullLoaded = false;
                                fullBtn.setColor(accent());
                                if (manual) Util.toast(getContext(), "The page has no more than this");
                            }
                            render();
                        }
                    });
                } catch (Exception e) {
                    final String msg = FeedSync.friendly(e, a.link);
                    LauncherApp.I.main.post(new Runnable() {
                        @Override
                        public void run() {
                            fullLoaded = false;
                            fetching = false;
                            if (destroyed) return;
                            fullBtn.setColor(accent());
                            render(); // takes the "loading" line away again
                            if (manual) Util.toast(getContext(), msg);
                        }
                    });
                }
            }
        });
    }

    private void updateProgress() {
        int range = range();
        float f = range <= 0 ? 0f : Util.clamp(scroll.getScrollY() / (float) range, 0f, 1f);
        progressDot.setScaleX(f);
    }

    private void showMessage(String s) {
        Context c = getContext();
        body.removeAllViews();
        TextView t = Ui.text(c, s, 15f, tx2, null);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Util.dp(c, 32), Util.dp(c, 80), Util.dp(c, 32), 0);
        body.addView(t, new LinearLayout.LayoutParams(-1, -2));
    }

    // ---------------------------------------------------------------- rendering

    private int textSp() {
        int s = LauncherApp.I.prefs.readerTextSize();
        return s < 12 || s > 30 ? 18 : s;
    }

    private void render() {
        if (article == null) return;
        final Context c = getContext();
        final Article a = article;
        // the paragraph at the top of the screen stays there when only its size or face changes
        final int keep = scroll.getScrollY();
        final int kids = body.getChildCount();
        int first = -1;
        float into = 0f;
        for (int i = 0; keep > 0 && first < 0 && i < kids; i++) {
            View v = body.getChildAt(i);
            if (v.getHeight() == 0 || v.getBottom() <= keep) continue;
            first = i;
            into = (keep - v.getTop()) / (float) v.getHeight();
        }
        body.removeAllViews();
        int pad = Util.dp(c, Aurora.PAD_DP);
        float sp = textSp();

        TextView meta;
        if (aurora()) {
            // Moonglass kicker: Bai Jamjuree capitals in the soft accent
            meta = Aurora.label(c, a.feedTitle == null ? "" : a.feedTitle, 10.5f);
            meta.setTextColor(accent());
            meta.setSingleLine(true);
            meta.setEllipsize(android.text.TextUtils.TruncateAt.END);
        } else {
            meta = Ui.ellipsized(c, a.feedTitle == null ? "" : a.feedTitle.toUpperCase(), 12.5f, accent(), Ui.semibold(), 1);
            meta.setLetterSpacing(0.05f);
        }
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-1, -2);
        mlp.setMargins(pad, Util.dp(c, 6), pad, 0);
        body.addView(meta, mlp);

        TextView title = Ui.text(c, a.title == null ? "" : a.title, sp * 1.55f, tx,
                aurora() && !serif ? Fonts.bai(600) : boldFace());
        title.setLineSpacing(0, 1.08f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.setMargins(pad, Util.dp(c, 8), pad, 0);
        body.addView(title, tlp);

        StringBuilder sb = new StringBuilder();
        if (a.author != null && a.author.length() > 0) sb.append(a.author).append("  ·  ");
        if (a.published > 0) {
            sb.append(DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(a.published)));
        }
        if (sb.length() > 0) {
            TextView by = Ui.text(c, sb.toString(), 13.5f, tx3, null);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
            blp.setMargins(pad, Util.dp(c, 8), pad, Util.dp(c, 4));
            body.addView(by, blp);
        }

        boolean hasLeadImage = false;
        if (prepared != null) {
            for (Prepared p : prepared) {
                if (p.b.type == HtmlBlocks.IMG) {
                    hasLeadImage = true;
                    break;
                }
                if (p.b.type == HtmlBlocks.P) break;
            }
        }
        if (!hasLeadImage && a.image != null && a.image.length() > 0 && LauncherApp.I.prefs.feedImages()) {
            addImage(a.image, pad);
        }

        int count = 0;
        dropCapPending = LauncherApp.I.prefs.getBool("reader_dropcap", true);
        lastType = -1;
        if (prepared != null) {
            for (Prepared p : prepared) {
                View v = blockView(p, pad, sp);
                if (v != null) {
                    body.addView(v);
                    lastType = p.b.type;
                    count++;
                }
            }
        }
        if (count == 0) {
            String sum = a.summary == null ? "" : a.summary;
            TextView t = Ui.text(c, sum.length() == 0 ? "No preview available. Open the full article." : sum, sp, tx2, bodyFace());
            t.setLineSpacing(0, 1.3f);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(pad, Util.dp(c, 16), pad, 0);
            body.addView(t, lp);
        }
        if (fetching) {
            TextView t = Ui.text(c, "Loading the full article…", 13.5f, tx3, null);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(pad, Util.dp(c, 16), pad, 0);
            body.addView(t, lp);
        }
        addFooter(pad);
        final int at = first;
        final float part = into;
        scroll.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                scroll.getViewTreeObserver().removeOnPreDrawListener(this);
                int y = keep;
                if (at >= 0 && body.getChildCount() == kids) {
                    View v = body.getChildAt(at);
                    y = v.getTop() + Math.round(part * v.getHeight());
                }
                if (!placed && !fetching) {
                    returnToPlace();
                    if (returning != null) return true;
                }
                scroll.scrollTo(0, y);
                updateProgress();
                return true;
            }
        });
    }

    private void addImage(final String url, int pad) {
        final Context c = getContext();
        final ImageView iv = new ImageView(c);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setBackground(Gfx.round(Util.withAlpha(tx, 0x12), Util.dpf(c, 14f)));
        iv.setMinimumHeight(Util.dp(c, 160));
        iv.setClipToOutline(true);
        iv.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), Util.dpf(v.getContext(), 14f));
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(pad, Util.dp(c, 14), pad, Util.dp(c, 6));
        body.addView(iv, lp);
        iv.setTag(url);
        int w = c.getResources().getDisplayMetrics().widthPixels;
        LauncherApp.I.images.load(url, w, new ImageLoader.Callback() {
            @Override
            public void onLoaded(Bitmap b) {
                if (!url.equals(iv.getTag())) return;
                showLoaded(iv, iv, b);
            }
        });
    }

    /**
     * Puts a loaded image in place: small images keep their natural size instead of being blown up
     * to the full width, and images that fail disappear rather than leaving an empty box.
     */
    private void showLoaded(ImageView iv, View box, Bitmap b) {
        if (destroyed) return;
        if (b == null) {
            box.setVisibility(GONE);
            return;
        }
        iv.setMinimumHeight(0);
        iv.setBackground(null);
        float d = getResources().getDisplayMetrics().density;
        int avail = body.getWidth() - 2 * Util.dp(getContext(), Aurora.PAD_DP);
        int natural = Math.round(b.getWidth() * Math.min(d, 2f));
        if (avail > 0 && natural < avail * 0.8f) {
            android.view.ViewGroup.LayoutParams lp = iv.getLayoutParams();
            lp.width = natural;
            if (lp instanceof LinearLayout.LayoutParams) ((LinearLayout.LayoutParams) lp).gravity = Gravity.CENTER_HORIZONTAL;
            if (lp instanceof FrameLayout.LayoutParams) ((FrameLayout.LayoutParams) lp).gravity = Gravity.CENTER_HORIZONTAL;
            iv.setLayoutParams(lp);
        }
        iv.setImageBitmap(b);
        iv.setAlpha(0f);
        iv.animate().alpha(1f).setDuration(200).start();
        scroll.post(new Runnable() {
            @Override
            public void run() {
                updateProgress();
            }
        });
    }

    /**
     * The gap above a block. A line of text ends without its line spacing, so a gap under about
     * 10dp reads as no gap at all; a block sits close to its own heading and clear of anything else.
     */
    private int gapAbove(int type) {
        int dp;
        if (lastType < 0) dp = type == HtmlBlocks.H ? 18 : 12;
        else if (type == HtmlBlocks.H) dp = lastType == HtmlBlocks.HR ? 6 : 30;
        else if (lastType == HtmlBlocks.H) dp = 10;
        else if (lastType == HtmlBlocks.HR) dp = 4;
        else if (type == HtmlBlocks.LI && lastType == HtmlBlocks.LI) dp = 13;
        else if (lastType == HtmlBlocks.IMG) dp = 14;
        else dp = 20;
        return Util.dp(getContext(), dp);
    }

    private View blockView(Prepared p, int pad, float sp) {
        final Context c = getContext();
        HtmlBlocks.Block b = p.b;
        switch (b.type) {
            case HtmlBlocks.IMG: {
                if (!LauncherApp.I.prefs.feedImages()) return null;
                FrameLayout holder = new FrameLayout(c);
                final ImageView iv = new ImageView(c);
                iv.setAdjustViewBounds(true);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iv.setMinimumHeight(Util.dp(c, 140));
                iv.setBackground(Gfx.round(Util.withAlpha(tx, 0x12), Util.dpf(c, 14f)));
                iv.setClipToOutline(true);
                iv.setOutlineProvider(new android.view.ViewOutlineProvider() {
                    @Override
                    public void getOutline(View v, android.graphics.Outline o) {
                        o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), Util.dpf(v.getContext(), 14f));
                    }
                });
                holder.addView(iv, new FrameLayout.LayoutParams(-1, -2));
                holder.setPadding(pad, gapAbove(b.type), pad, Util.dp(c, 6));
                final String url = b.url;
                final FrameLayout box = holder;
                iv.setTag(url);
                int w = c.getResources().getDisplayMetrics().widthPixels;
                LauncherApp.I.images.load(url, w, new ImageLoader.Callback() {
                    @Override
                    public void onLoaded(Bitmap bmp) {
                        if (!url.equals(iv.getTag())) return;
                        showLoaded(iv, box, bmp);
                    }
                });
                if (b.alt != null && b.alt.length() > 12) iv.setContentDescription(b.alt);
                return holder;
            }
            case HtmlBlocks.HR: {
                View d = new View(c);
                d.setBackgroundColor(Util.withAlpha(tx, 0x24));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, Util.dp(c, 1)));
                lp.setMargins(pad, Util.dp(c, 24), pad, Util.dp(c, 18));
                d.setLayoutParams(lp);
                return d;
            }
            case HtmlBlocks.H: {
                float scale = b.level <= 1 ? 1.45f : (b.level == 2 ? 1.3f : (b.level == 3 ? 1.15f : 1.05f));
                TextView t = textView(p.text, sp * scale, boldFace());
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(pad, gapAbove(b.type), pad, 0);
                t.setLayoutParams(lp);
                return t;
            }
            case HtmlBlocks.QUOTE: {
                LinearLayout q = new LinearLayout(c);
                q.setOrientation(LinearLayout.HORIZONTAL);
                View bar = new View(c);
                // a gradient bar down the side, and the quote in the body face's italic
                android.graphics.drawable.GradientDrawable gb = new android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{accentA(), accentB()});
                gb.setCornerRadius(Util.dpf(c, 2f));
                bar.setBackground(gb);
                q.addView(bar, new LinearLayout.LayoutParams(Util.dp(c, 3), -1));
                Typeface face = bodyFace();
                TextView t = textView(p.text, sp * 1.02f, Typeface.create(face != null ? face : Typeface.DEFAULT, Typeface.ITALIC));
                t.setTextColor(tx2);
                LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1f);
                tl.leftMargin = Util.dp(c, 14);
                q.addView(t, tl);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(pad + Util.dp(c, 4) * Math.max(0, b.depth - 1), gapAbove(b.type), pad, 0);
                q.setLayoutParams(lp);
                return q;
            }
            case HtmlBlocks.LI: {
                LinearLayout r = new LinearLayout(c);
                r.setOrientation(LinearLayout.HORIZONTAL);
                TextView m = Ui.text(c, b.marker == null ? "•" : b.marker, sp, tx2, Ui.semibold());
                m.setGravity(Gravity.END);
                r.addView(m, new LinearLayout.LayoutParams(Util.dp(c, 24), -2));
                TextView t = textView(p.text, sp, bodyFace());
                LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1f);
                tl.leftMargin = Util.dp(c, 8);
                r.addView(t, tl);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(pad + Util.dp(c, 14) * Math.max(0, b.depth - 1), gapAbove(b.type), pad, 0);
                r.setLayoutParams(lp);
                return r;
            }
            case HtmlBlocks.CODE: {
                TextView t = textView(p.text, sp * 0.8f, Typeface.MONOSPACE);
                t.setBackground(Gfx.round(Util.withAlpha(tx, 0x14), Util.dpf(c, 10f)));
                t.setPadding(Util.dp(c, 12), Util.dp(c, 10), Util.dp(c, 12), Util.dp(c, 10));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(pad, gapAbove(b.type), pad, 0);
                t.setLayoutParams(lp);
                return t;
            }
            default: {
                TextView t = textView(p.text, sp, bodyFace());
                if (dropCapPending && b.type == HtmlBlocks.P) {
                    dropCapPending = false;
                    addDropCap(t, p.text);
                }
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(pad, gapAbove(b.type), pad, 0);
                t.setLayoutParams(lp);
                return t;
            }
        }
    }

    /**
     * Opens the article with a drop cap: the first letter of the first paragraph, large across its
     * first three lines, in the accent gradient. Short paragraphs and ones that open with
     * punctuation (a quote mark) keep their normal first letter.
     */
    private void addDropCap(TextView t, CharSequence text) {
        int i = 0;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) i++;
        if (i >= text.length()) return;
        // only the opening paragraph: a block can hold several, separated by line breaks
        int nl = android.text.TextUtils.indexOf(text, '\n', i);
        int pe = nl < 0 ? text.length() : nl;
        if (pe - i < 160) return;
        int cp = Character.codePointAt(text, i);
        int n = Character.charCount(cp);
        // letters of scripts that stand alone (not joined to the next letter, no combining marks)
        Character.UnicodeScript sc = Character.UnicodeScript.of(cp);
        if (!Character.isLetter(cp) || (sc != Character.UnicodeScript.LATIN && sc != Character.UnicodeScript.GREEK
                && sc != Character.UnicodeScript.CYRILLIC)) return;
        if (i + n < text.length()) {
            int t2 = Character.getType(text.charAt(i + n));
            if (t2 == Character.NON_SPACING_MARK || t2 == Character.COMBINING_SPACING_MARK || t2 == Character.ENCLOSING_MARK) return;
        }
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(text, i + n, text.length());
        DropCap cap = new DropCap(new String(Character.toChars(cp)), t, 3, aurora() && !serif ? Fonts.bai(600)
                : boldFace() != null ? boldFace() : Typeface.DEFAULT_BOLD,
                aurora() ? Aurora.A1 : accentA(), aurora() ? Aurora.A3 : accentB());
        int spanEnd = nl < 0 ? sb.length() : nl + 1 - (i + n);
        sb.setSpan(cap, 0, spanEnd, android.text.Spanned.SPAN_INCLUSIVE_EXCLUSIVE);
        t.setText(sb);
        t.setContentDescription(text);
    }

    /** A large first letter spanning the opening lines of a paragraph, filled with a gradient. */
    private static final class DropCap implements android.text.style.LeadingMarginSpan.LeadingMarginSpan2 {
        private final String letter;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int lines, width, c1, c2;

        DropCap(String letter, TextView body, int lines, Typeface face, int c1, int c2) {
            this.letter = letter;
            this.lines = lines;
            this.c1 = c1;
            this.c2 = c2;
            paint.setTypeface(face);
            float ts = body.getTextSize();
            int lh = body.getLineHeight();
            // the letter's cap height (about 0.7 of its size) reaches from the first line's cap top
            // down to the last spanned line's baseline
            paint.setTextSize(((lines - 1) * lh + 0.70f * ts) / 0.70f);
            width = Math.round(paint.measureText(letter) + ts * 0.32f);
        }

        @Override
        public int getLeadingMarginLineCount() {
            return lines;
        }

        @Override
        public int getLeadingMargin(boolean first) {
            return first ? width : 0;
        }

        @Override
        public void drawLeadingMargin(Canvas c, Paint p, int x, int dir, int top, int baseline, int bottom,
                CharSequence text, int start, int end, boolean first, android.text.Layout layout) {
            if (layout == null || layout.getLineForOffset(start) != 0) return; // once, beside the first line
            // the opening paragraph's lines only (a block can hold more after a line break)
            int nl = android.text.TextUtils.indexOf(text, '\n');
            int paraLast = nl < 0 ? layout.getLineCount() - 1 : layout.getLineForOffset(nl);
            int last = Math.min(paraLast, lines - 1);
            float base = layout.getLineBaseline(last);
            float capTop = baseline - 0.70f * p.getTextSize();
            float size = paint.getTextSize();
            if (last < lines - 1) {
                // a short paragraph (wide screen): shrink the letter to the lines there are
                paint.setTextSize((base - capTop) / 0.70f);
            }
            paint.setShader(new android.graphics.LinearGradient(0, capTop, 0, base, c1, c2, android.graphics.Shader.TileMode.CLAMP));
            float lx = dir < 0 ? x - width : x;
            c.drawText(letter, lx, base, paint);
            paint.setTextSize(size);
        }
    }

    private TextView textView(CharSequence text, float sp, Typeface tf) {
        TextView t = Ui.text(getContext(), text, sp, tx, tf);
        t.setLineSpacing(0, serif ? 1.38f : 1.32f);
        t.setLinkTextColor(accent());
        t.setMovementMethod(LinkMovementMethod.getInstance());
        t.setTextIsSelectable(false);
        return t;
    }

    private void addFooter(int pad) {
        final Context c = getContext();
        LinearLayout f = new LinearLayout(c);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setPadding(pad, Util.dp(c, 28), pad, Util.dp(c, 16));
        // one button stands out: the next article, or the site when this is the only one (it is always in the three dots)
        if (article.link != null && ids.length < 2) {
            TextView open = Ui.text(c, "Open in Browser", 16f, pal.onAccent, Ui.semibold());
            open.setGravity(Gravity.CENTER);
            // the palette fill, held still: the reading page stays calm (no shimmer here)
            open.setBackground(Aurora.stillFill(Util.dpf(c, Aurora.R_BTN)));
            open.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    HomeActivity.I.startSafely(new Intent(Intent.ACTION_VIEW, Uri.parse(article.link)));
                }
            });
            Ui.pressable(open);
            f.addView(open, new LinearLayout.LayoutParams(-1, Util.dp(c, Aurora.BTN_DP)));
        }
        LinearLayout nav = new LinearLayout(c);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        if (index > 0) nav.addView(navButton("Previous", index - 1), new LinearLayout.LayoutParams(0, Util.dp(c, 48), 1f));
        if (index > 0 && index < ids.length - 1) nav.addView(Ui.space(c, 10, 1));
        if (index < ids.length - 1) {
            TextView next = (TextView) navButton("Next", index + 1);
            next.setTextColor(pal.onAccent);
            next.setBackground(Aurora.stillFill(Util.dpf(c, Aurora.R_BTN)));
            nav.addView(next, new LinearLayout.LayoutParams(0, Util.dp(c, 48), 1f));
        }
        if (nav.getChildCount() > 0) {
            LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-1, -2);
            nl.topMargin = Util.dp(c, 12);
            f.addView(nav, nl);
        }
        body.addView(f, new LinearLayout.LayoutParams(-1, -2));
    }

    private View navButton(String label, final int target) {
        Context c = getContext();
        TextView t = Ui.text(c, label, 15f, accent(), Ui.semibold());
        t.setGravity(Gravity.CENTER);
        t.setBackground(Gfx.round(!lightTheme ? pal.accentSoft : Util.withAlpha(accent(), 0x2E), Util.dpf(c, Aurora.R_BTN)));
        t.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                HomeActivity.I.replaceReader(ReaderView.this, ids, target);
            }
        });
        Ui.pressable(t);
        return t;
    }

    // ---------------------------------------------------------------- actions

    private void showSaved(boolean saved) {
        saveBtn.set(Glyphs.BOOKMARK, saved);
        saveBtn.setContentDescription(saved ? "Saved. Tap to remove" : "Save");
    }

    private void toggleSaved() {
        if (article == null) return;
        article.saved = !article.saved;
        final boolean s = article.saved;
        final long id = article.id;
        showSaved(s);
        Util.confirm(saveBtn);
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                LauncherApp.I.feedDb.setSaved(id, s);
            }
        });
        Util.toast(getContext(), s ? "Saved" : "Removed from Saved");
    }

    private void showTextSize() {
        final Context c = getContext();
        Sheet s = new Sheet(c, "Text & Theme");
        int cur = textSp();
        int sel = 1;
        for (int i = 0; i < SIZES.length; i++) if (SIZES[i] <= cur) sel = i;
        Rows.Segmented seg = new Rows.Segmented(c, pal, new String[]{"S", "M", "L", "XL", "XXL"}, sel, new Rows.Choice() {
            @Override
            public void onChoice(int i) {
                LauncherApp.I.prefs.setReaderTextSize(SIZES[i]);
                render();
            }
        });
        seg.name = "Text size";
        s.body.addView(seg, segLp(c));
        Rows.Segmented font = new Rows.Segmented(c, pal, new String[]{"Sans", "Serif"},
                LauncherApp.I.prefs.getInt("reader_font", 0), new Rows.Choice() {
            @Override
            public void onChoice(int i) {
                LauncherApp.I.prefs.putInt("reader_font", i);
                restyle();
            }
        });
        font.name = "Font";
        s.body.addView(font, segLp(c));
        Rows.Segmented theme = new Rows.Segmented(c, pal, new String[]{"Auto", "Paper", "Sepia", "Dark"},
                LauncherApp.I.prefs.getInt("reader_theme", 0), new Rows.Choice() {
            @Override
            public void onChoice(int i) {
                LauncherApp.I.prefs.putInt("reader_theme", i);
                restyle();
            }
        });
        theme.name = "Page colour";
        s.body.addView(theme, segLp(c));
        Rows.Group g = new Rows.Group(c, pal);
        g.add(new Rows.SwitchRow(c, pal, Glyphs.TEXT, "Drop cap", "A large first letter to open each article",
                LauncherApp.I.prefs.getBool("reader_dropcap", true), new Ui.IosSwitch.Listener() {
                    @Override
                    public void onChanged(boolean on) {
                        LauncherApp.I.prefs.putBool("reader_dropcap", on);
                        render();
                    }
                }));
        s.body.addView(g, Rows.groupLp(c, pal));
        s.show();
    }

    private LinearLayout.LayoutParams segLp(Context c) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(Util.dp(c, Aurora.PAD_DP), 0, Util.dp(c, Aurora.PAD_DP), Util.dp(c, 12));
        return lp;
    }

    private void restyle() {
        applyTheme();
        paintBackground();
        tintBar();
        render();
        HomeActivity.I.updateSystemBars();
    }

    private void showMore() {
        if (article == null) return;
        Sheet s = new Sheet(getContext(), null);
        final Article a = article;
        s.row(Glyphs.EYEOFF, "Mark as Unread", null, false, new Runnable() {
            @Override
            public void run() {
                LauncherApp.I.io.execute(new Runnable() {
                    @Override
                    public void run() {
                        LauncherApp.I.feedDb.setRead(a.id, false);
                    }
                });
                dismiss();
            }
        });
        if (a.link != null) {
            s.row(Glyphs.SHARE, "Share Link", null, false, new Runnable() {
                @Override
                public void run() {
                    HomeActivity.I.share(a.title, a.link);
                }
            });
            s.row(Glyphs.OPEN, "Open in Browser", null, false, new Runnable() {
                @Override
                public void run() {
                    HomeActivity.I.startSafely(new Intent(Intent.ACTION_VIEW, Uri.parse(a.link)));
                }
            });
        }
        s.show();
    }
}
