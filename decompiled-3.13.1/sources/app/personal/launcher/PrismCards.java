package app.personal.launcher;

import android.content.Context;
import android.text.Editable;
import android.text.InputFilter;
import android.text.Layout;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.personal.launcher.FeedDb;
import app.personal.launcher.Notes;
import app.personal.launcher.Ui;
import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
final class PrismCards {
    static final String FEED = "feed";

    static final class FeedCard extends FrameLayout implements FeedDb.Listener {
        private final TextView count;
        private int fit;
        private int gen;
        private final LinearLayout rows;

        FeedCard(Context context) {
            super(context);
            this.fit = 2;
            setBackground(PrismCards.glass(context));
            setPadding(Util.dp(context, 14.0f), Util.dp(context, 12.0f), Util.dp(context, 14.0f), Util.dp(context, 10.0f));
            LinearLayout linearLayout = new LinearLayout(context);
            linearLayout.setOrientation(1);
            this.count = Ui.text(context, "", 11.5f, -1278619168, Ui.medium());
            linearLayout.addView(PrismCards.header(context, 16, "Feed", this.count), new LinearLayout.LayoutParams(-1, -2));
            this.rows = new LinearLayout(context);
            this.rows.setOrientation(1);
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, 0, 1.0f);
            layoutParams.topMargin = Util.dp(context, 6.0f);
            linearLayout.addView(this.rows, layoutParams);
            addView(linearLayout, new FrameLayout.LayoutParams(-1, -1));
            setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.PrismCards.FeedCard.1
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    Util.tick(view);
                    if (HomeActivity.I != null) {
                        HomeActivity.I.surface.showFeed();
                    }
                }
            });
            setContentDescription("Feed headlines");
        }

        private void load() {
            final int i = this.gen + 1;
            this.gen = i;
            final int i2 = this.fit;
            LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.PrismCards.FeedCard.2
                @Override // java.lang.Runnable
                public void run() {
                    FeedDb feedDb = LauncherApp.I.feedDb;
                    final int countArticles = feedDb.countArticles(FeedDb.UNREAD, 0L, null, null, 99);
                    final List<Article> articles = feedDb.articles(FeedDb.UNREAD, 0L, null, null, i2);
                    final boolean hasFeeds = feedDb.hasFeeds();
                    LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.PrismCards.FeedCard.2.1
                        @Override // java.lang.Runnable
                        public void run() {
                            if (i != FeedCard.this.gen) {
                                return;
                            }
                            FeedCard.this.show(articles, countArticles, i2, hasFeeds);
                        }
                    });
                }
            });
        }

        /* JADX INFO: Access modifiers changed from: private */
        public void show(List<Article> list, int i, int i2, boolean z) {
            Context context = getContext();
            this.rows.removeAllViews();
            this.count.setText(i == 0 ? "" : i >= 99 ? "99+ new" : i + " new");
            ArrayList arrayList = new ArrayList(list.subList(0, Math.min(i2, list.size())));
            if (arrayList.isEmpty()) {
                this.rows.addView(Ui.text(context, z ? "All caught up" : "Add feeds to see headlines here", 14.0f, -1714826784, null), new LinearLayout.LayoutParams(-1, -2));
                return;
            }
            final long[] jArr = new long[arrayList.size()];
            int i3 = 0;
            while (true) {
                int i4 = i3;
                if (i4 >= jArr.length) {
                    break;
                }
                jArr[i4] = ((Article) arrayList.get(i4)).id;
                i3 = i4 + 1;
            }
            int i5 = 0;
            while (true) {
                final int i6 = i5;
                if (i6 >= arrayList.size()) {
                    return;
                }
                Article article = (Article) arrayList.get(i6);
                LinearLayout linearLayout = new LinearLayout(context);
                linearLayout.setOrientation(1);
                linearLayout.setPadding(0, Util.dp(context, 4.0f), 0, Util.dp(context, 4.0f));
                linearLayout.addView(Ui.ellipsized(context, article.title == null ? "(untitled)" : article.title, 13.5f, -854273, Ui.semibold(), 1));
                TextView ellipsized = Ui.ellipsized(context, (article.feedTitle == null ? "" : article.feedTitle) + "  ·  " + Util.relativeTime(article.published), 11.0f, -1714826784, null, 1);
                LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
                layoutParams.topMargin = Util.dp(context, 2.0f);
                linearLayout.addView(ellipsized, layoutParams);
                linearLayout.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.PrismCards.FeedCard.3
                    @Override // android.view.View.OnClickListener
                    public void onClick(View view) {
                        Util.tick(view);
                        if (HomeActivity.I != null) {
                            HomeActivity.I.openReader(jArr, i6);
                        }
                    }
                });
                Rows.dim(linearLayout);
                this.rows.addView(linearLayout, new LinearLayout.LayoutParams(-1, -2));
                i5 = i6 + 1;
            }
        }

        @Override // android.view.ViewGroup, android.view.View
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            LauncherApp.I.feedDb.addListener(this);
            load();
        }

        @Override // android.view.ViewGroup, android.view.View
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            LauncherApp.I.feedDb.removeListener(this);
        }

        @Override // app.personal.launcher.FeedDb.Listener
        public void onFeedDataChanged() {
            load();
        }

        @Override // android.view.View
        protected void onSizeChanged(int i, int i2, int i3, int i4) {
            super.onSizeChanged(i, i2, i3, i4);
            int max = Math.max(1, (((i2 - getPaddingTop()) - getPaddingBottom()) - Util.dp(getContext(), 24.0f)) / Util.dp(getContext(), 46.0f));
            if (max != this.fit) {
                this.fit = max;
                load();
            }
        }
    }

    static final class NoteCard extends FrameLayout implements Notes.Listener {
        private final TextView body;
        private float downX;
        private float downY;
        private final String id;
        private String shown;
        private final TextView title;

        NoteCard(Context context, String str) {
            super(context);
            this.shown = "";
            this.id = str;
            setBackground(PrismCards.frostedGlass(context));
            setPadding(Util.dp(context, 14.0f), Util.dp(context, 12.0f), Util.dp(context, 14.0f), Util.dp(context, 12.0f));
            LinearLayout linearLayout = new LinearLayout(context);
            linearLayout.setOrientation(1);
            LinearLayout header = PrismCards.header(context, 36, Notes.label(this.id), null);
            this.title = (TextView) header.getChildAt(1);
            this.title.setSingleLine(true);
            this.title.setEllipsize(TextUtils.TruncateAt.END);
            linearLayout.addView(header, new LinearLayout.LayoutParams(-1, -2));
            this.body = Ui.text(context, "", 15.0f, -854273, null);
            this.body.setLineSpacing(0.0f, 1.15f);
            this.body.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, 0, 1.0f);
            layoutParams.topMargin = Util.dp(context, 8.0f);
            linearLayout.addView(this.body, layoutParams);
            addView(linearLayout, new FrameLayout.LayoutParams(-1, -1));
            setOnTouchListener(new View.OnTouchListener() { // from class: app.personal.launcher.PrismCards.NoteCard.1
                @Override // android.view.View.OnTouchListener
                public boolean onTouch(View view, MotionEvent motionEvent) {
                    if (motionEvent.getActionMasked() != 0) {
                        return false;
                    }
                    NoteCard.this.downX = motionEvent.getRawX();
                    NoteCard.this.downY = motionEvent.getRawY();
                    return false;
                }
            });
            setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.PrismCards.NoteCard.2
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    if (NoteCard.this.tappedCheckbox()) {
                        return;
                    }
                    Util.tick(view);
                    PrismCards.edit(NoteCard.this.getContext(), NoteCard.this.id);
                }
            });
            bind();
        }

        private void bind() {
            String label = Notes.label(this.id);
            if (!label.toUpperCase().contentEquals(this.title.getText())) {
                this.title.setText(label.toUpperCase());
            }
            setContentDescription(Notes.name(this.id).length() > 0 ? label + " note" : "Quick note");
            this.shown = NoteText.normalize(Notes.get(this.id));
            if (this.shown.trim().length() == 0) {
                this.shown = "";
                this.body.setText("Tap to write a note");
                this.body.setTextColor(-1714826784);
            } else {
                this.body.setTextColor(-854273);
                this.body.setText(NoteText.render(this.shown, this.body.getPaint(), this.body.getTextSize(), -854273, HomeActivity.I.pal.homeAccent));
            }
            this.body.post(new Runnable() { // from class: app.personal.launcher.PrismCards.NoteCard.4
                @Override // java.lang.Runnable
                public void run() {
                    int lineHeight = NoteCard.this.body.getLineHeight();
                    if (lineHeight <= 0 || NoteCard.this.body.getHeight() <= 0) {
                        return;
                    }
                    NoteCard.this.body.setMaxLines(Math.max(1, NoteCard.this.body.getHeight() / lineHeight));
                }
            });
        }

        private void complete(String str) {
            final String str2 = this.shown;
            Notes.set(this.id, str);
            LauncherApp.I.main.postDelayed(new Runnable() { // from class: app.personal.launcher.PrismCards.NoteCard.3
                @Override // java.lang.Runnable
                public void run() {
                    String str3 = Notes.get(NoteCard.this.id);
                    String sweepDone = NoteText.sweepDone(str3);
                    if (sweepDone.equals(str3)) {
                        return;
                    }
                    Notes.set(NoteCard.this.id, sweepDone);
                    HomeActivity homeActivity = HomeActivity.I;
                    if (homeActivity != null) {
                        homeActivity.toast("Task completed", "Undo", new Runnable() { // from class: app.personal.launcher.PrismCards.NoteCard.3.1
                            @Override // java.lang.Runnable
                            public void run() {
                                Notes.set(NoteCard.this.id, str2);
                            }
                        }, null);
                    }
                }
            }, 450L);
        }

        /* JADX INFO: Access modifiers changed from: private */
        public boolean tappedCheckbox() {
            Layout layout = this.body.getLayout();
            if (layout == null || this.shown.length() == 0) {
                return false;
            }
            this.body.getLocationOnScreen(new int[2]);
            float totalPaddingLeft = (this.downX - r3[0]) - this.body.getTotalPaddingLeft();
            float totalPaddingTop = (this.downY - r3[1]) - this.body.getTotalPaddingTop();
            if (totalPaddingTop < 0.0f || totalPaddingTop > layout.getHeight()) {
                return false;
            }
            int lineStart = layout.getLineStart(layout.getLineForVertical((int) totalPaddingTop));
            int lineStart2 = NoteText.lineStart(this.shown, lineStart);
            int lineEnd = NoteText.lineEnd(this.shown, lineStart2);
            if (lineStart != lineStart2 || !NoteText.marked(this.shown, lineStart2, lineEnd) || this.shown.charAt(lineStart2) != 9744) {
                return false;
            }
            if (!NoteText.onCheckbox(totalPaddingLeft, this.body.getTextSize())) {
                return false;
            }
            int i = 0;
            for (int i2 = 0; i2 < lineStart2; i2++) {
                if (this.shown.charAt(i2) == '\n') {
                    i++;
                }
            }
            String str = NoteText.toggleTask(this.shown, i);
            if (str == null) {
                return false;
            }
            Haptics.complete(this);
            complete(str);
            return true;
        }

        @Override // android.view.ViewGroup, android.view.View
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            Notes.addListener(this);
            bind();
        }

        @Override // android.view.ViewGroup, android.view.View
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            Notes.removeListener(this);
        }

        @Override // app.personal.launcher.Notes.Listener
        public void onNoteChanged(String str) {
            if (this.id.equals(str)) {
                bind();
            }
        }

        @Override // android.view.View
        protected void onSizeChanged(int i, int i2, int i3, int i4) {
            super.onSizeChanged(i, i2, i3, i4);
            bind();
        }
    }

    private static final class NoteEdit extends EditText {
        private boolean cand;
        private float dx;
        private float dy;
        private final Runnable sweep;

        NoteEdit(Context context) {
            super(context);
            this.sweep = new Runnable() { // from class: app.personal.launcher.PrismCards.NoteEdit.1
                @Override // java.lang.Runnable
                public void run() {
                    Editable text = NoteEdit.this.getText();
                    String editable = text.toString();
                    String sweepDone = NoteText.sweepDone(editable);
                    if (sweepDone.equals(editable)) {
                        return;
                    }
                    int selectionStart = NoteEdit.this.getSelectionStart();
                    text.replace(0, text.length(), sweepDone);
                    NoteEdit.this.setSelection(Math.max(0, Math.min(selectionStart, sweepDone.length())));
                }
            };
            if (Fonts.regular() != null) {
                setTypeface(Fonts.regular());
            }
        }

        private int checkboxLine(MotionEvent motionEvent) {
            Layout layout = getLayout();
            if (layout == null) {
                return -1;
            }
            float x = (motionEvent.getX() - getTotalPaddingLeft()) + getScrollX();
            float y = (motionEvent.getY() - getTotalPaddingTop()) + getScrollY();
            if (y < 0.0f || y > layout.getHeight()) {
                return -1;
            }
            int lineStart = layout.getLineStart(layout.getLineForVertical((int) y));
            Editable text = getText();
            int lineStart2 = NoteText.lineStart(text, lineStart);
            int lineEnd = NoteText.lineEnd(text, lineStart2);
            if (lineStart != lineStart2 || !NoteText.marked(text, lineStart2, lineEnd) || text.charAt(lineStart2) == 8226) {
                return -1;
            }
            if (!NoteText.onCheckbox(x, getTextSize())) {
                lineStart2 = -1;
            }
            return lineStart2;
        }

        @Override // android.widget.TextView, android.view.View
        public boolean onTouchEvent(MotionEvent motionEvent) {
            int scaledTouchSlop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
            switch (motionEvent.getActionMasked()) {
                case 0:
                    this.cand = checkboxLine(motionEvent) >= 0;
                    this.dx = motionEvent.getX();
                    this.dy = motionEvent.getY();
                    break;
                case 1:
                    int checkboxLine = this.cand ? checkboxLine(motionEvent) : -1;
                    this.cand = false;
                    if (checkboxLine >= 0) {
                        motionEvent.setAction(3);
                        super.onTouchEvent(motionEvent);
                        Editable text = getText();
                        boolean z = text.charAt(checkboxLine) == 9744;
                        text.replace(checkboxLine, checkboxLine + 1, String.valueOf(z ? (char) 9745 : (char) 9744));
                        if (z) {
                            Haptics.complete(this);
                        } else {
                            Util.tick(this);
                        }
                        removeCallbacks(this.sweep);
                        if (!z) {
                            return true;
                        }
                        postDelayed(this.sweep, 450L);
                        return true;
                    }
                    break;
                case 2:
                    if (this.cand && (Math.abs(motionEvent.getX() - this.dx) > scaledTouchSlop || Math.abs(motionEvent.getY() - this.dy) > scaledTouchSlop)) {
                        this.cand = false;
                        break;
                    }
                    break;
                case 3:
                    this.cand = false;
                    break;
            }
            return super.onTouchEvent(motionEvent);
        }
    }

    private PrismCards() {
    }

    static void edit(Context context, final String str) {
        final Pal pal = HomeActivity.I.panePal;
        final NoteEdit noteEdit = new NoteEdit(context);
        noteEdit.setBackground(Gfx.round(pal.field, Util.dpf(context, 16.0f)));
        noteEdit.setTextColor(pal.text);
        noteEdit.setHintTextColor(pal.text3);
        noteEdit.setHint("Write anything…");
        noteEdit.setTextSize(17.0f);
        noteEdit.setLineSpacing(0.0f, 1.15f);
        noteEdit.setGravity(8388659);
        noteEdit.setInputType(180225);
        noteEdit.setSingleLine(false);
        noteEdit.setMinLines(6);
        noteEdit.setMaxLines(14);
        noteEdit.setVerticalScrollBarEnabled(true);
        noteEdit.setPadding(Util.dp(context, 16.0f), Util.dp(context, 14.0f), Util.dp(context, 16.0f), Util.dp(context, 14.0f));
        final int i = pal.accent;
        final boolean[] zArr = {false};
        final int[] iArr = new int[3];
        String tidy = NoteText.tidy(NoteText.normalize(Notes.get(str)));
        Notes.set(str, tidy);
        Notes.touched(str);
        int i2 = 0;
        if (tidy.length() > 0) {
            if (LauncherApp.I.prefs.noteTop()) {
                String markerForTop = NoteText.markerForTop(tidy);
                tidy = markerForTop + "\n" + tidy;
                i2 = markerForTop.length();
            } else {
                tidy = tidy + "\n" + NoteText.markerForAppend(tidy);
                i2 = tidy.length();
            }
        }
        noteEdit.setText(tidy);
        NoteText.style(noteEdit.getText(), noteEdit.getPaint(), noteEdit.getTextSize(), pal.text, i);
        noteEdit.setSelection(i2);
        noteEdit.addTextChangedListener(new TextWatcher() { // from class: app.personal.launcher.PrismCards.1
            @Override // android.text.TextWatcher
            public void afterTextChanged(Editable editable) {
                if (zArr[0]) {
                    return;
                }
                zArr[0] = true;
                try {
                    NoteText.afterEdit(editable, iArr[0], iArr[1], iArr[2]);
                    NoteText.style(editable, noteEdit.getPaint(), noteEdit.getTextSize(), pal.text, i);
                    zArr[0] = false;
                    Notes.set(str, editable.toString());
                } catch (Throwable th) {
                    zArr[0] = false;
                    throw th;
                }
            }

            @Override // android.text.TextWatcher
            public void beforeTextChanged(CharSequence charSequence, int i3, int i4, int i5) {
            }

            @Override // android.text.TextWatcher
            public void onTextChanged(CharSequence charSequence, int i3, int i4, int i5) {
                if (zArr[0]) {
                    return;
                }
                iArr[0] = i3;
                iArr[1] = i4;
                iArr[2] = i5;
            }
        });
        final Sheet sheet = new Sheet(context, "Quick Note") { // from class: app.personal.launcher.PrismCards.2
            @Override // app.personal.launcher.Pane
            public void onHidden() {
                super.onHidden();
                Notes.set(str, NoteText.tidy(NoteText.sweepDone(Notes.get(str))));
            }

            @Override // app.personal.launcher.Pane
            public void onShown() {
                Prompts.focus(noteEdit);
            }
        };
        EditText field = Prompts.field(context, pal, "Name (optional), like Groceries", Notes.name(str));
        field.setInputType(8193);
        field.setTextSize(15.0f);
        field.setImeOptions(5);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(24)});
        field.addTextChangedListener(new TextWatcher() { // from class: app.personal.launcher.PrismCards.3
            @Override // android.text.TextWatcher
            public void afterTextChanged(Editable editable) {
                Notes.setName(str, editable.toString());
            }

            @Override // android.text.TextWatcher
            public void beforeTextChanged(CharSequence charSequence, int i3, int i4, int i5) {
            }

            @Override // android.text.TextWatcher
            public void onTextChanged(CharSequence charSequence, int i3, int i4, int i5) {
            }
        });
        field.setOnEditorActionListener(new TextView.OnEditorActionListener() { // from class: app.personal.launcher.PrismCards.4
            @Override // android.widget.TextView.OnEditorActionListener
            public boolean onEditorAction(TextView textView, int i3, KeyEvent keyEvent) {
                NoteEdit.this.requestFocus();
                return true;
            }
        });
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, Util.dp(context, 42.0f));
        layoutParams.setMargins(Util.dp(context, 16.0f), Util.dp(context, 4.0f), Util.dp(context, 16.0f), Util.dp(context, 6.0f));
        sheet.body.addView(field, layoutParams);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams2.setMargins(Util.dp(context, 16.0f), Util.dp(context, 4.0f), Util.dp(context, 16.0f), Util.dp(context, 4.0f));
        sheet.body.addView(noteEdit, layoutParams2);
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(16);
        int[] iArr2 = {14, 5};
        char[] cArr = {8226, 9744};
        String[] strArr = {"Bulleted list", "Checklist"};
        for (int i3 = 0; i3 < 2; i3++) {
            final char c = cArr[i3];
            Ui.IconButton circle = new Ui.IconButton(context, iArr2[i3], pal.homeAccent, 20.0f).circle(pal.field);
            circle.setContentDescription(strArr[i3]);
            circle.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.PrismCards.5
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    Util.tick(view);
                    zArr[0] = true;
                    try {
                        NoteText.toggleList(noteEdit.getText(), noteEdit.getSelectionStart(), noteEdit.getSelectionEnd(), c);
                        NoteText.style(noteEdit.getText(), noteEdit.getPaint(), noteEdit.getTextSize(), pal.text, i);
                        zArr[0] = false;
                        Notes.set(str, noteEdit.getText().toString());
                    } catch (Throwable th) {
                        zArr[0] = false;
                        throw th;
                    }
                }
            });
            LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(Util.dp(context, 42.0f), Util.dp(context, 42.0f));
            layoutParams3.rightMargin = Util.dp(context, 10.0f);
            linearLayout.addView(circle, layoutParams3);
        }
        LinearLayout.LayoutParams layoutParams4 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams4.setMargins(Util.dp(context, 16.0f), Util.dp(context, 4.0f), Util.dp(context, 16.0f), Util.dp(context, 8.0f));
        sheet.body.addView(linearLayout, layoutParams4);
        TextView primaryButton = Prompts.primaryButton(context, pal, "Done");
        LinearLayout.LayoutParams layoutParams5 = new LinearLayout.LayoutParams(-1, Util.dp(context, 50.0f));
        layoutParams5.setMargins(Util.dp(context, 16.0f), 0, Util.dp(context, 16.0f), Util.dp(context, 8.0f));
        sheet.body.addView(primaryButton, layoutParams5);
        primaryButton.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.PrismCards.6
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Sheet.this.dismiss();
            }
        });
        sheet.show();
        Prompts.focus(noteEdit);
    }

    static GlassDrawable frostedGlass(Context context) {
        return new GlassDrawable(-1340728278, 1308622847, Util.dpf(context, 0.9f), Util.dpf(context, 22.0f)).frosted();
    }

    static GlassDrawable glass(Context context) {
        return new GlassDrawable(1544689702, 872415231, Util.dpf(context, 0.8f), Util.dpf(context, 22.0f));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static LinearLayout header(Context context, int i, String str, TextView textView) {
        Pal pal = HomeActivity.I.pal;
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(16);
        Ui.IconButton iconButton = new Ui.IconButton(context, i, pal.homeAccent, 15.0f);
        iconButton.setClickable(false);
        linearLayout.addView(iconButton, new LinearLayout.LayoutParams(Util.dp(context, 18.0f), Util.dp(context, 18.0f)));
        TextView text = Ui.text(context, str.toUpperCase(), 11.5f, pal.homeAccent, Ui.semibold());
        text.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, -2, 1.0f);
        layoutParams.leftMargin = Util.dp(context, 6.0f);
        linearLayout.addView(text, layoutParams);
        if (textView != null) {
            linearLayout.addView(textView);
        }
        return linearLayout;
    }

    static String label(HomeItem homeItem) {
        if (homeItem.type == 1) {
            return null;
        }
        return Notes.idOf(homeItem.provider) != null ? "Quick Note" : "Feed Headlines";
    }

    static View make(Context context, HomeItem homeItem) {
        String idOf = Notes.idOf(homeItem.provider);
        return idOf != null ? new NoteCard(context, idOf) : new FeedCard(context);
    }
}
