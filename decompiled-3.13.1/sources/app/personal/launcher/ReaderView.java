package app.personal.launcher;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.Html;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.method.LinkMovementMethod;
import android.text.style.LeadingMarginSpan;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import app.personal.launcher.ArticleExtractor;
import app.personal.launcher.HtmlBlocks;
import app.personal.launcher.ImageLoader;
import app.personal.launcher.Rows;
import app.personal.launcher.Ui;
import java.lang.Character;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;

/* loaded from: classes.dex */
public class ReaderView extends Pane {
    private static final int[] SIZES = {15, 17, 19, 21, 24};
    private Article article;
    private Ui.IconButton backBtn;
    private final LinearLayout bar;
    private int bgc;
    private final LinearLayout body;
    private final LinearLayout column;
    private boolean destroyed;
    private boolean dropCapPending;
    private final Ui.IconButton fullBtn;
    private boolean fullLoaded;
    private final long[] ids;
    private final int index;
    private boolean lightTheme;
    private Ui.IconButton moreBtn;
    private List<Prepared> prepared;
    private final View progressDot;
    private final Ui.IconButton saveBtn;
    private final ScrollView scroll;
    private boolean serif;
    private Ui.IconButton textBtn;
    private int tx;
    private int tx2;
    private int tx3;

    private static final class DropCap implements LeadingMarginSpan.LeadingMarginSpan2 {
        private final int c1;
        private final int c2;
        private final String letter;
        private final int lines;
        private final Paint paint = new Paint(1);
        private final int width;

        DropCap(String str, TextView textView, int i, Typeface typeface, int i2, int i3) {
            this.letter = str;
            this.lines = i;
            this.c1 = i2;
            this.c2 = i3;
            this.paint.setTypeface(typeface);
            float textSize = textView.getTextSize();
            this.paint.setTextSize(((textView.getLineHeight() * (i - 1)) + (0.7f * textSize)) / 0.7f);
            this.width = Math.round((textSize * 0.32f) + this.paint.measureText(str));
        }

        @Override // android.text.style.LeadingMarginSpan
        public void drawLeadingMargin(Canvas canvas, Paint paint, int i, int i2, int i3, int i4, int i5, CharSequence charSequence, int i6, int i7, boolean z, Layout layout) {
            if (layout == null || layout.getLineForOffset(i6) != 0) {
                return;
            }
            int indexOf = TextUtils.indexOf(charSequence, '\n');
            int min = Math.min(indexOf < 0 ? layout.getLineCount() - 1 : layout.getLineForOffset(indexOf), this.lines - 1);
            float lineBaseline = layout.getLineBaseline(min);
            float textSize = i4 - (0.7f * paint.getTextSize());
            float textSize2 = this.paint.getTextSize();
            if (min < this.lines - 1) {
                this.paint.setTextSize((lineBaseline - textSize) / 0.7f);
            }
            this.paint.setShader(new LinearGradient(0.0f, textSize, 0.0f, lineBaseline, this.c1, this.c2, Shader.TileMode.CLAMP));
            canvas.drawText(this.letter, i2 < 0 ? i - this.width : i, lineBaseline, this.paint);
            this.paint.setTextSize(textSize2);
        }

        @Override // android.text.style.LeadingMarginSpan
        public int getLeadingMargin(boolean z) {
            if (z) {
                return this.width;
            }
            return 0;
        }

        @Override // android.text.style.LeadingMarginSpan.LeadingMarginSpan2
        public int getLeadingMarginLineCount() {
            return this.lines;
        }
    }

    private static final class Prepared {
        HtmlBlocks.Block b;
        CharSequence text;

        private Prepared() {
        }
    }

    public ReaderView(Context context, long[] jArr, int i) {
        super(context, 0);
        this.ids = jArr;
        this.index = i;
        applyTheme();
        if (this.pal.glow && LauncherApp.I.prefs.getInt("reader_theme", 0) == 0) {
            setBackground(new GlowDrawable(getContext()));
        } else {
            setBackgroundColor(this.bgc);
        }
        this.column = new LinearLayout(context);
        this.column.setOrientation(1);
        addView(this.column, new FrameLayout.LayoutParams(-1, -1));
        this.bar = new LinearLayout(context);
        this.bar.setOrientation(0);
        this.bar.setGravity(16);
        this.bar.setPadding(Util.dp(context, 6.0f), 0, Util.dp(context, 6.0f), 0);
        Ui.IconButton iconButton = new Ui.IconButton(context, 1, this.pal.accent, 24.0f);
        this.backBtn = iconButton;
        iconButton.setContentDescription("Back");
        iconButton.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.ReaderView.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                ReaderView.this.dismiss();
            }
        });
        this.bar.addView(iconButton, new LinearLayout.LayoutParams(Util.dp(context, 44.0f), Util.dp(context, 48.0f)));
        this.bar.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1.0f));
        this.progressDot = new View(context);
        this.saveBtn = new Ui.IconButton(context, 4, this.pal.accent, 22.0f);
        this.saveBtn.setContentDescription("Save");
        this.fullBtn = new Ui.IconButton(context, 30, this.pal.accent, 22.0f);
        this.fullBtn.setContentDescription("Load full article");
        this.textBtn = new Ui.IconButton(context, 19, this.pal.accent, 24.0f);
        this.textBtn.setContentDescription("Text size");
        this.moreBtn = new Ui.IconButton(context, 15, this.pal.accent, 22.0f);
        this.moreBtn.setContentDescription("More");
        this.bar.addView(this.fullBtn, new LinearLayout.LayoutParams(Util.dp(context, 44.0f), Util.dp(context, 48.0f)));
        this.bar.addView(this.textBtn, new LinearLayout.LayoutParams(Util.dp(context, 44.0f), Util.dp(context, 48.0f)));
        this.bar.addView(this.saveBtn, new LinearLayout.LayoutParams(Util.dp(context, 44.0f), Util.dp(context, 48.0f)));
        this.bar.addView(this.moreBtn, new LinearLayout.LayoutParams(Util.dp(context, 44.0f), Util.dp(context, 48.0f)));
        this.column.addView(this.bar, new LinearLayout.LayoutParams(-1, Util.dp(context, 48.0f)));
        tintBar();
        this.progressDot.setPivotX(0.0f);
        this.progressDot.setScaleX(0.0f);
        this.column.addView(this.progressDot, new LinearLayout.LayoutParams(-1, Math.max(2, Util.dp(context, 2.0f))));
        this.scroll = new ScrollView(context);
        this.scroll.setVerticalScrollBarEnabled(false);
        this.scroll.setClipToPadding(false);
        this.body = new LinearLayout(context);
        this.body.setOrientation(1);
        this.scroll.addView(this.body, new FrameLayout.LayoutParams(-1, -2));
        this.column.addView(this.scroll, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        this.scroll.setOnScrollChangeListener(new View.OnScrollChangeListener() { // from class: app.personal.launcher.ReaderView.2
            @Override // android.view.View.OnScrollChangeListener
            public void onScrollChange(View view, int i2, int i3, int i4, int i5) {
                ReaderView.this.updateProgress();
            }
        });
        this.saveBtn.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.ReaderView.3
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                ReaderView.this.toggleSaved();
            }
        });
        this.fullBtn.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.ReaderView.4
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                ReaderView.this.loadFull(true);
            }
        });
        this.textBtn.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.ReaderView.5
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                ReaderView.this.showTextSize();
            }
        });
        this.moreBtn.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.ReaderView.6
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                ReaderView.this.showMore();
            }
        });
        setVisibility(4);
        load();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int accent() {
        return this.lightTheme == (!this.pal.night) ? this.pal.accent : accentA();
    }

    private int accentA() {
        return this.lightTheme ? Tint.startDeep() : Tint.start();
    }

    private int accentB() {
        return !Gfx.gradientOn() ? accentA() : this.lightTheme ? Tint.endDeep() : Tint.end();
    }

    private void addDropCap(TextView textView, CharSequence charSequence) {
        int type;
        int i = 0;
        while (i < charSequence.length() && Character.isWhitespace(charSequence.charAt(i))) {
            i++;
        }
        if (i >= charSequence.length()) {
            return;
        }
        int indexOf = TextUtils.indexOf(charSequence, '\n', i);
        if ((indexOf < 0 ? charSequence.length() : indexOf) - i >= 160) {
            int codePointAt = Character.codePointAt(charSequence, i);
            int charCount = Character.charCount(codePointAt);
            Character.UnicodeScript of = Character.UnicodeScript.of(codePointAt);
            if (Character.isLetter(codePointAt)) {
                if (of == Character.UnicodeScript.LATIN || of == Character.UnicodeScript.GREEK || of == Character.UnicodeScript.CYRILLIC) {
                    if (i + charCount >= charSequence.length() || !((type = Character.getType(charSequence.charAt(i + charCount))) == 6 || type == 8 || type == 7)) {
                        SpannableStringBuilder spannableStringBuilder = new SpannableStringBuilder(charSequence, i + charCount, charSequence.length());
                        spannableStringBuilder.setSpan(new DropCap(new String(Character.toChars(codePointAt)), textView, 3, boldFace() != null ? boldFace() : Typeface.DEFAULT_BOLD, accentA(), accentB()), 0, indexOf < 0 ? spannableStringBuilder.length() : (indexOf + 1) - (i + charCount), 17);
                        textView.setText(spannableStringBuilder);
                        textView.setContentDescription(charSequence);
                    }
                }
            }
        }
    }

    private void addFooter(int i) {
        Context context = getContext();
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(Util.dp(context, 16.0f), Util.dp(context, 28.0f), Util.dp(context, 16.0f), Util.dp(context, 16.0f));
        if (this.article.link != null) {
            TextView text = Ui.text(context, "Open in Browser", 16.0f, this.pal.onAccent, Ui.semibold());
            text.setGravity(17);
            text.setBackground(Gfx.accentPill(context, this.pal));
            text.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.ReaderView.15
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    HomeActivity.I.startSafely(new Intent("android.intent.action.VIEW", Uri.parse(ReaderView.this.article.link)));
                }
            });
            Ui.pressable(text);
            linearLayout.addView(text, new LinearLayout.LayoutParams(-1, Util.dp(context, 50.0f)));
        }
        LinearLayout linearLayout2 = new LinearLayout(context);
        linearLayout2.setOrientation(0);
        if (this.index > 0) {
            linearLayout2.addView(navButton("Previous", this.index - 1), new LinearLayout.LayoutParams(0, Util.dp(context, 46.0f), 1.0f));
        }
        if (this.index > 0 && this.index < this.ids.length - 1) {
            linearLayout2.addView(Ui.space(context, 10, 1));
        }
        if (this.index < this.ids.length - 1) {
            linearLayout2.addView(navButton("Next", this.index + 1), new LinearLayout.LayoutParams(0, Util.dp(context, 46.0f), 1.0f));
        }
        if (linearLayout2.getChildCount() > 0) {
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
            layoutParams.topMargin = Util.dp(context, 12.0f);
            linearLayout.addView(linearLayout2, layoutParams);
        }
        this.body.addView(linearLayout, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addImage(final String str, int i) {
        Context context = getContext();
        final ImageView imageView = new ImageView(context);
        imageView.setAdjustViewBounds(true);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        imageView.setBackground(Gfx.round(Util.withAlpha(this.tx, 18), Util.dpf(context, 14.0f)));
        imageView.setMinimumHeight(Util.dp(context, 160.0f));
        imageView.setClipToOutline(true);
        imageView.setOutlineProvider(new ViewOutlineProvider() { // from class: app.personal.launcher.ReaderView.10
            @Override // android.view.ViewOutlineProvider
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), Util.dpf(view.getContext(), 14.0f));
            }
        });
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.setMargins(Util.dp(context, 16.0f), Util.dp(context, 14.0f), Util.dp(context, 16.0f), Util.dp(context, 6.0f));
        this.body.addView(imageView, layoutParams);
        imageView.setTag(str);
        LauncherApp.I.images.load(str, context.getResources().getDisplayMetrics().widthPixels, new ImageLoader.Callback() { // from class: app.personal.launcher.ReaderView.11
            @Override // app.personal.launcher.ImageLoader.Callback
            public void onLoaded(Bitmap bitmap) {
                if (str.equals(imageView.getTag())) {
                    ReaderView.this.showLoaded(imageView, imageView, bitmap);
                }
            }
        });
    }

    private void applyTheme() {
        int i = LauncherApp.I.prefs.getInt("reader_theme", 0);
        this.serif = LauncherApp.I.prefs.getInt("reader_font", 0) == 1;
        switch (i) {
            case 1:
                this.bgc = -263433;
                this.tx = -14935010;
                this.lightTheme = true;
                break;
            case 2:
                this.bgc = -725800;
                this.tx = -12897754;
                this.lightTheme = true;
                break;
            case 3:
                this.bgc = -16777216;
                this.tx = -1513238;
                this.lightTheme = false;
                break;
            default:
                this.bgc = this.pal.paneBg;
                this.tx = this.pal.text;
                this.lightTheme = this.pal.night ? false : true;
                break;
        }
        if (i == 0) {
            this.tx2 = this.pal.text2;
            this.tx3 = this.pal.text3;
        } else {
            this.tx2 = Util.withAlpha(this.tx, 191);
            this.tx3 = Util.withAlpha(this.tx, 128);
        }
    }

    private View blockView(Prepared prepared, int i, float f) {
        Context context = getContext();
        HtmlBlocks.Block block = prepared.b;
        switch (block.type) {
            case 1:
                TextView textView = textView(prepared.text, (block.level <= 1 ? 1.45f : block.level == 2 ? 1.3f : block.level == 3 ? 1.15f : 1.05f) * f, boldFace());
                LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
                layoutParams.setMargins(i, Util.dp(context, 22.0f), i, Util.dp(context, 4.0f));
                textView.setLayoutParams(layoutParams);
                return textView;
            case 2:
                if (!LauncherApp.I.prefs.feedImages()) {
                    return null;
                }
                final FrameLayout frameLayout = new FrameLayout(context);
                final ImageView imageView = new ImageView(context);
                imageView.setAdjustViewBounds(true);
                imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                imageView.setMinimumHeight(Util.dp(context, 140.0f));
                imageView.setBackground(Gfx.round(Util.withAlpha(this.tx, 18), Util.dpf(context, 14.0f)));
                imageView.setClipToOutline(true);
                imageView.setOutlineProvider(new ViewOutlineProvider() { // from class: app.personal.launcher.ReaderView.13
                    @Override // android.view.ViewOutlineProvider
                    public void getOutline(View view, Outline outline) {
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), Util.dpf(view.getContext(), 14.0f));
                    }
                });
                frameLayout.addView(imageView, new FrameLayout.LayoutParams(-1, -2));
                frameLayout.setPadding(Util.dp(context, 16.0f), Util.dp(context, 12.0f), Util.dp(context, 16.0f), Util.dp(context, 6.0f));
                final String str = block.url;
                imageView.setTag(str);
                LauncherApp.I.images.load(str, context.getResources().getDisplayMetrics().widthPixels, new ImageLoader.Callback() { // from class: app.personal.launcher.ReaderView.14
                    @Override // app.personal.launcher.ImageLoader.Callback
                    public void onLoaded(Bitmap bitmap) {
                        if (str.equals(imageView.getTag())) {
                            ReaderView.this.showLoaded(imageView, frameLayout, bitmap);
                        }
                    }
                });
                if (block.alt == null || block.alt.length() <= 12) {
                    return frameLayout;
                }
                imageView.setContentDescription(block.alt);
                return frameLayout;
            case 3:
                LinearLayout linearLayout = new LinearLayout(context);
                linearLayout.setOrientation(0);
                View view = new View(context);
                GradientDrawable gradientDrawable = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{accentA(), accentB()});
                gradientDrawable.setCornerRadius(Util.dpf(context, 2.0f));
                view.setBackground(gradientDrawable);
                linearLayout.addView(view, new LinearLayout.LayoutParams(Util.dp(context, 3.0f), -1));
                Typeface bodyFace = bodyFace();
                CharSequence charSequence = prepared.text;
                float f2 = 1.02f * f;
                if (bodyFace == null) {
                    bodyFace = Typeface.DEFAULT;
                }
                TextView textView2 = textView(charSequence, f2, Typeface.create(bodyFace, 2));
                textView2.setTextColor(this.tx2);
                LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(0, -2, 1.0f);
                layoutParams2.leftMargin = Util.dp(context, 14.0f);
                linearLayout.addView(textView2, layoutParams2);
                LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(-1, -2);
                layoutParams3.setMargins((Math.max(0, block.depth - 1) * Util.dp(context, 4.0f)) + i, Util.dp(context, 12.0f), i, Util.dp(context, 6.0f));
                linearLayout.setLayoutParams(layoutParams3);
                return linearLayout;
            case 4:
                LinearLayout linearLayout2 = new LinearLayout(context);
                linearLayout2.setOrientation(0);
                TextView text = Ui.text(context, block.marker == null ? "•" : block.marker, f, this.tx2, Ui.semibold());
                text.setGravity(8388613);
                linearLayout2.addView(text, new LinearLayout.LayoutParams(Util.dp(context, 24.0f), -2));
                TextView textView3 = textView(prepared.text, f, bodyFace());
                LinearLayout.LayoutParams layoutParams4 = new LinearLayout.LayoutParams(0, -2, 1.0f);
                layoutParams4.leftMargin = Util.dp(context, 8.0f);
                linearLayout2.addView(textView3, layoutParams4);
                LinearLayout.LayoutParams layoutParams5 = new LinearLayout.LayoutParams(-1, -2);
                layoutParams5.setMargins((Math.max(0, block.depth - 1) * Util.dp(context, 14.0f)) + i, Util.dp(context, 6.0f), i, 0);
                linearLayout2.setLayoutParams(layoutParams5);
                return linearLayout2;
            case 5:
                TextView textView4 = textView(prepared.text, 0.8f * f, Typeface.MONOSPACE);
                textView4.setBackground(Gfx.round(Util.withAlpha(this.tx, 20), Util.dpf(context, 10.0f)));
                textView4.setPadding(Util.dp(context, 12.0f), Util.dp(context, 10.0f), Util.dp(context, 12.0f), Util.dp(context, 10.0f));
                LinearLayout.LayoutParams layoutParams6 = new LinearLayout.LayoutParams(-1, -2);
                layoutParams6.setMargins(Util.dp(context, 14.0f), Util.dp(context, 12.0f), Util.dp(context, 14.0f), Util.dp(context, 6.0f));
                textView4.setLayoutParams(layoutParams6);
                return textView4;
            case 6:
                View view2 = new View(context);
                view2.setBackgroundColor(Util.withAlpha(this.tx, 36));
                LinearLayout.LayoutParams layoutParams7 = new LinearLayout.LayoutParams(-1, Math.max(1, Util.dp(context, 1.0f)));
                layoutParams7.setMargins(i, Util.dp(context, 18.0f), i, Util.dp(context, 18.0f));
                view2.setLayoutParams(layoutParams7);
                return view2;
            default:
                TextView textView5 = textView(prepared.text, f, bodyFace());
                if (this.dropCapPending && block.type == 0) {
                    this.dropCapPending = false;
                    addDropCap(textView5, prepared.text);
                }
                LinearLayout.LayoutParams layoutParams8 = new LinearLayout.LayoutParams(-1, -2);
                layoutParams8.setMargins(i, Util.dp(context, 12.0f), i, 0);
                textView5.setLayoutParams(layoutParams8);
                return textView5;
        }
    }

    private Typeface bodyFace() {
        return this.serif ? Fonts.serif(400) : Fonts.regular();
    }

    private Typeface boldFace() {
        return this.serif ? Fonts.serif(700) : Ui.bold();
    }

    private void load() {
        showMessage("Loading…");
        final long j = this.ids[this.index];
        LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.ReaderView.7
            @Override // java.lang.Runnable
            public void run() {
                FeedDb feedDb = LauncherApp.I.feedDb;
                final Article article = feedDb.article(j);
                if (article != null && !article.read) {
                    FeedDb.keepVisible(j);
                    feedDb.setRead(j, true);
                }
                if (article != null) {
                    FeedSync.clearNotification(ReaderView.this.getContext(), article);
                }
                final List prepare = article == null ? null : ReaderView.this.prepare(article.content, article.link);
                LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.ReaderView.7.1
                    @Override // java.lang.Runnable
                    public void run() {
                        if (ReaderView.this.destroyed) {
                            return;
                        }
                        ReaderView.this.article = article;
                        ReaderView.this.prepared = prepare;
                        if (article == null) {
                            ReaderView.this.showMessage("This article is no longer available.");
                            return;
                        }
                        ReaderView.this.saveBtn.set(4, article.saved);
                        ReaderView.this.render();
                        if (!ReaderView.shortText(prepare) || article.link == null) {
                            return;
                        }
                        ReaderView.this.loadFull(false);
                    }
                });
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void loadFull(final boolean z) {
        if (this.article == null || this.article.link == null || this.fullLoaded) {
            if (z) {
                Util.toast(getContext(), "Already showing the full article");
            }
        } else {
            this.fullLoaded = true;
            this.fullBtn.setColor(this.tx3);
            final Article article = this.article;
            if (z) {
                Util.toast(getContext(), "Loading full article…");
            }
            LauncherApp.I.net.execute(new Runnable() { // from class: app.personal.launcher.ReaderView.8
                @Override // java.lang.Runnable
                public void run() {
                    try {
                        ArticleExtractor.Extracted extract = ArticleExtractor.extract(article.link);
                        List<HtmlBlocks.Block> parse = HtmlBlocks.parse(extract.html, extract.base);
                        if (extract.loose) {
                            parse = HtmlBlocks.filterLoose(parse);
                        }
                        final ArrayList arrayList = new ArrayList();
                        for (HtmlBlocks.Block block : parse) {
                            Prepared prepared = new Prepared();
                            prepared.b = block;
                            if (block.html != null) {
                                try {
                                    prepared.text = ReaderView.trimTrailing(Html.fromHtml(block.html, 63));
                                } catch (Exception e) {
                                    prepared.text = block.html;
                                }
                            }
                            arrayList.add(prepared);
                        }
                        final boolean z2 = !ReaderView.shortText(arrayList) || ReaderView.shortText(ReaderView.this.prepared);
                        if (z2) {
                            LauncherApp.I.feedDb.updateContent(article.id, extract.html);
                        }
                        LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.ReaderView.8.1
                            @Override // java.lang.Runnable
                            public void run() {
                                if (ReaderView.this.destroyed || !z2) {
                                    return;
                                }
                                ReaderView.this.prepared = arrayList;
                                ReaderView.this.render();
                            }
                        });
                    } catch (Exception e2) {
                        final String message = e2.getMessage() == null ? "Couldn’t load the full article" : e2.getMessage();
                        LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.ReaderView.8.2
                            @Override // java.lang.Runnable
                            public void run() {
                                ReaderView.this.fullLoaded = false;
                                ReaderView.this.fullBtn.setColor(ReaderView.this.accent());
                                if (ReaderView.this.destroyed || !z) {
                                    return;
                                }
                                Util.toast(ReaderView.this.getContext(), message);
                            }
                        });
                    }
                }
            });
        }
    }

    private LinearLayout.LayoutParams lp2(Context context) {
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, Util.dp(context, 34.0f));
        layoutParams.setMargins(Util.dp(context, 20.0f), Util.dp(context, 4.0f), Util.dp(context, 20.0f), Util.dp(context, 12.0f));
        return layoutParams;
    }

    private View navButton(String str, final int i) {
        Context context = getContext();
        TextView text = Ui.text(context, str, 15.0f, accent(), Ui.semibold());
        text.setGravity(17);
        text.setBackground(Gfx.pill(context, this.lightTheme == (!this.pal.night) ? this.pal.accentSoft : Util.withAlpha(accent(), 46)));
        text.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.ReaderView.16
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                HomeActivity.I.replaceReader(ReaderView.this, ReaderView.this.ids, i);
            }
        });
        Ui.pressable(text);
        return text;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public List<Prepared> prepare(String str, String str2) {
        ArrayList arrayList = new ArrayList();
        if (str == null || str.length() == 0) {
            return arrayList;
        }
        for (HtmlBlocks.Block block : HtmlBlocks.parse(str, str2)) {
            Prepared prepared = new Prepared();
            prepared.b = block;
            if (block.html != null) {
                try {
                    prepared.text = Html.fromHtml(block.html, 63);
                } catch (Exception e) {
                    prepared.text = block.html;
                }
                prepared.text = trimTrailing(prepared.text);
            }
            arrayList.add(prepared);
        }
        return arrayList;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void render() {
        boolean z;
        int i;
        if (this.article == null) {
            return;
        }
        Context context = getContext();
        Article article = this.article;
        final int scrollY = this.scroll.getScrollY();
        this.body.removeAllViews();
        int dp = Util.dp(context, 22.0f);
        float textSp = textSp();
        TextView ellipsized = Ui.ellipsized(context, article.feedTitle == null ? "" : article.feedTitle.toUpperCase(), 12.5f, accent(), Ui.semibold(), 1);
        ellipsized.setLetterSpacing(0.05f);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.setMargins(dp, Util.dp(context, 6.0f), dp, 0);
        this.body.addView(ellipsized, layoutParams);
        TextView text = Ui.text(context, article.title == null ? "" : article.title, 1.55f * textSp, this.tx, boldFace());
        text.setLineSpacing(0.0f, 1.08f);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams2.setMargins(dp, Util.dp(context, 8.0f), dp, 0);
        this.body.addView(text, layoutParams2);
        StringBuilder sb = new StringBuilder();
        if (article.author != null && article.author.length() > 0) {
            sb.append(article.author).append("  ·  ");
        }
        if (article.published > 0) {
            sb.append(DateFormat.getDateInstance(2).format(new Date(article.published)));
        }
        if (sb.length() > 0) {
            TextView text2 = Ui.text(context, sb.toString(), 13.5f, this.tx3, null);
            LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(-1, -2);
            layoutParams3.setMargins(dp, Util.dp(context, 8.0f), dp, Util.dp(context, 4.0f));
            this.body.addView(text2, layoutParams3);
        }
        if (this.prepared != null) {
            for (Prepared prepared : this.prepared) {
                if (prepared.b.type != 2) {
                    if (prepared.b.type == 0) {
                        z = false;
                        break;
                    }
                } else {
                    z = true;
                    break;
                }
            }
        }
        z = false;
        if (!z && article.image != null && article.image.length() > 0 && LauncherApp.I.prefs.feedImages()) {
            addImage(article.image, dp);
        }
        int i2 = 0;
        this.dropCapPending = LauncherApp.I.prefs.getBool("reader_dropcap", true);
        if (this.prepared != null) {
            Iterator<Prepared> it = this.prepared.iterator();
            while (true) {
                i = i2;
                if (!it.hasNext()) {
                    break;
                }
                View blockView = blockView(it.next(), dp, textSp);
                if (blockView != null) {
                    this.body.addView(blockView);
                    i2 = i + 1;
                } else {
                    i2 = i;
                }
            }
        } else {
            i = 0;
        }
        if (i == 0) {
            String str = article.summary == null ? "" : article.summary;
            if (str.length() == 0) {
                str = "No preview available. Open the full article.";
            }
            TextView text3 = Ui.text(context, str, textSp, this.tx2, bodyFace());
            text3.setLineSpacing(0.0f, 1.3f);
            LinearLayout.LayoutParams layoutParams4 = new LinearLayout.LayoutParams(-1, -2);
            layoutParams4.setMargins(dp, Util.dp(context, 16.0f), dp, 0);
            this.body.addView(text3, layoutParams4);
        }
        addFooter(dp);
        this.scroll.post(new Runnable() { // from class: app.personal.launcher.ReaderView.9
            @Override // java.lang.Runnable
            public void run() {
                ReaderView.this.scroll.scrollTo(0, scrollY);
                ReaderView.this.updateProgress();
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void restyle() {
        applyTheme();
        if (this.pal.glow && LauncherApp.I.prefs.getInt("reader_theme", 0) == 0) {
            setBackground(new GlowDrawable(getContext()));
        } else {
            setBackgroundColor(this.bgc);
        }
        tintBar();
        render();
        HomeActivity.I.updateSystemBars();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static boolean shortText(List<Prepared> list) {
        if (list == null) {
            return true;
        }
        int i = 0;
        for (Prepared prepared : list) {
            i = prepared.text != null ? prepared.text.length() + i : i;
        }
        return i < 500;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showLoaded(ImageView imageView, View view, Bitmap bitmap) {
        if (this.destroyed) {
            return;
        }
        if (bitmap == null) {
            view.setVisibility(8);
            return;
        }
        imageView.setMinimumHeight(0);
        imageView.setBackground(null);
        float f = getResources().getDisplayMetrics().density;
        int width = this.body.getWidth() - Util.dp(getContext(), 32.0f);
        int round = Math.round(Math.min(f, 2.0f) * bitmap.getWidth());
        if (width > 0 && round < width * 0.8f) {
            ViewGroup.LayoutParams layoutParams = imageView.getLayoutParams();
            layoutParams.width = round;
            if (layoutParams instanceof LinearLayout.LayoutParams) {
                ((LinearLayout.LayoutParams) layoutParams).gravity = 1;
            }
            if (layoutParams instanceof FrameLayout.LayoutParams) {
                ((FrameLayout.LayoutParams) layoutParams).gravity = 1;
            }
            imageView.setLayoutParams(layoutParams);
        }
        imageView.setImageBitmap(bitmap);
        imageView.setAlpha(0.0f);
        imageView.animate().alpha(1.0f).setDuration(200L).start();
        this.scroll.post(new Runnable() { // from class: app.personal.launcher.ReaderView.12
            @Override // java.lang.Runnable
            public void run() {
                ReaderView.this.updateProgress();
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showMessage(String str) {
        Context context = getContext();
        this.body.removeAllViews();
        TextView text = Ui.text(context, str, 15.0f, this.tx2, null);
        text.setGravity(17);
        text.setPadding(Util.dp(context, 32.0f), Util.dp(context, 80.0f), Util.dp(context, 32.0f), 0);
        this.body.addView(text, new LinearLayout.LayoutParams(-1, -2));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showMore() {
        if (this.article == null) {
            return;
        }
        Sheet sheet = new Sheet(getContext(), null);
        final Article article = this.article;
        sheet.row(17, "Mark as Unread", null, false, new Runnable() { // from class: app.personal.launcher.ReaderView.22
            @Override // java.lang.Runnable
            public void run() {
                LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.ReaderView.22.1
                    @Override // java.lang.Runnable
                    public void run() {
                        LauncherApp.I.feedDb.setRead(article.id, false);
                    }
                });
                ReaderView.this.dismiss();
            }
        });
        if (article.link != null) {
            sheet.row(10, "Share Link", null, false, new Runnable() { // from class: app.personal.launcher.ReaderView.23
                @Override // java.lang.Runnable
                public void run() {
                    HomeActivity.I.share(article.title, article.link);
                }
            });
            sheet.row(11, "Open in Browser", null, false, new Runnable() { // from class: app.personal.launcher.ReaderView.24
                @Override // java.lang.Runnable
                public void run() {
                    HomeActivity.I.startSafely(new Intent("android.intent.action.VIEW", Uri.parse(article.link)));
                }
            });
        }
        sheet.show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showTextSize() {
        Context context = getContext();
        Sheet sheet = new Sheet(context, "Text & Theme");
        int textSp = textSp();
        int i = 1;
        for (int i2 = 0; i2 < SIZES.length; i2++) {
            if (SIZES[i2] <= textSp) {
                i = i2;
            }
        }
        Rows.Segmented segmented = new Rows.Segmented(context, this.pal, new String[]{"S", "M", "L", "XL", "XXL"}, i, new Rows.Choice() { // from class: app.personal.launcher.ReaderView.18
            @Override // app.personal.launcher.Rows.Choice
            public void onChoice(int i3) {
                LauncherApp.I.prefs.setReaderTextSize(ReaderView.SIZES[i3]);
                ReaderView.this.render();
            }
        });
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, Util.dp(context, 34.0f));
        layoutParams.setMargins(Util.dp(context, 20.0f), Util.dp(context, 4.0f), Util.dp(context, 20.0f), Util.dp(context, 12.0f));
        sheet.body.addView(segmented, layoutParams);
        sheet.body.addView(new Rows.Segmented(context, this.pal, new String[]{"Sans", "Serif"}, LauncherApp.I.prefs.getInt("reader_font", 0), new Rows.Choice() { // from class: app.personal.launcher.ReaderView.19
            @Override // app.personal.launcher.Rows.Choice
            public void onChoice(int i3) {
                LauncherApp.I.prefs.putInt("reader_font", i3);
                ReaderView.this.restyle();
            }
        }), lp2(context));
        sheet.body.addView(new Rows.Segmented(context, this.pal, new String[]{"Auto", "Paper", "Sepia", "Dark"}, LauncherApp.I.prefs.getInt("reader_theme", 0), new Rows.Choice() { // from class: app.personal.launcher.ReaderView.20
            @Override // app.personal.launcher.Rows.Choice
            public void onChoice(int i3) {
                LauncherApp.I.prefs.putInt("reader_theme", i3);
                ReaderView.this.restyle();
            }
        }), lp2(context));
        Rows.Group group = new Rows.Group(context, this.pal);
        group.add(new Rows.SwitchRow(context, this.pal, 19, "Drop cap", "A large first letter to open each article", LauncherApp.I.prefs.getBool("reader_dropcap", true), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.ReaderView.21
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                LauncherApp.I.prefs.putBool("reader_dropcap", z);
                ReaderView.this.render();
            }
        }));
        sheet.body.addView(group, Rows.groupLp(context));
        sheet.show();
    }

    private int textSp() {
        int readerTextSize = LauncherApp.I.prefs.readerTextSize();
        if (readerTextSize < 12 || readerTextSize > 30) {
            return 18;
        }
        return readerTextSize;
    }

    private TextView textView(CharSequence charSequence, float f, Typeface typeface) {
        TextView text = Ui.text(getContext(), charSequence, f, this.tx, typeface);
        text.setLineSpacing(0.0f, this.serif ? 1.38f : 1.32f);
        text.setLinkTextColor(accent());
        text.setMovementMethod(LinkMovementMethod.getInstance());
        text.setTextIsSelectable(false);
        return text;
    }

    private void tintBar() {
        int accent = accent();
        this.backBtn.setColor(accent);
        this.textBtn.setColor(accent);
        this.moreBtn.setColor(accent);
        this.saveBtn.setColor(accent);
        Ui.IconButton iconButton = this.fullBtn;
        if (this.fullLoaded) {
            accent = this.tx3;
        }
        iconButton.setColor(accent);
        if (this.lightTheme == (!this.pal.night)) {
            this.progressDot.setBackground(Gfx.accentFill(getContext(), this.pal, 0.0f));
        } else {
            this.progressDot.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{accentA(), accentB()}));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void toggleSaved() {
        if (this.article == null) {
            return;
        }
        this.article.saved = !this.article.saved;
        final boolean z = this.article.saved;
        final long j = this.article.id;
        this.saveBtn.set(4, z);
        Util.confirm(this.saveBtn);
        LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.ReaderView.17
            @Override // java.lang.Runnable
            public void run() {
                LauncherApp.I.feedDb.setSaved(j, z);
            }
        });
        Util.toast(getContext(), z ? "Saved" : "Removed from Saved");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static CharSequence trimTrailing(CharSequence charSequence) {
        int length = charSequence.length();
        while (length > 0 && Character.isWhitespace(charSequence.charAt(length - 1))) {
            length--;
        }
        return charSequence.subSequence(0, length);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateProgress() {
        int height = this.body.getHeight() - (this.scroll.getHeight() - this.scroll.getPaddingBottom());
        this.progressDot.setScaleX(height > 0 ? Util.clamp(this.scroll.getScrollY() / height, 0.0f, 1.0f) : 0.0f);
    }

    @Override // app.personal.launcher.Pane
    protected void applyInsets() {
        this.column.setPadding(this.insetLeft, this.insetTop, this.insetRight, 0);
        this.scroll.setPadding(0, 0, 0, this.insetBottom + Util.dp(getContext(), 32.0f));
    }

    boolean lightTheme() {
        return this.lightTheme;
    }

    @Override // app.personal.launcher.Pane
    public void onHidden() {
        this.destroyed = true;
    }
}
