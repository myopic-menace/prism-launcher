package app.personal.launcher;

import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Prism's own widgets: Quick Note and Feed headlines. They fit any size and live in stacks too. */
final class PrismCards {
    private PrismCards() {}

    static final String FEED = "feed";
    /** The big clock and date (5.0; it used to be a fixed header on the first page). */
    static final String CLOCK = "clock";
    /** The Cut Glass clock, the player and the timer (5.5). */
    static final String CUT = "cutclock", MUSIC = "music", TIMER = "timer";
    /** What the picker and the stack editor offer, in order: kind, name, a line about it. */
    static final String[][] KINDS = {
            {CUT, "Cut Glass Clock", "Big glass numerals, with the date"},
            {CLOCK, "Clock", "The time and date, big"},
            {MUSIC, "Music", "What’s playing, with controls"},
            {TIMER, "Timer", "Tap to set, pause and carry on"},
            {"note", "Quick Note", "Jot something down, right on Home"},
            {FEED, "Feed Headlines", "The newest unread articles"}};

    static int glyph(String provider) {
        if (Notes.idOf(provider) != null || "note".equals(provider)) return Glyphs.NOTE;
        if (FEED.equals(provider)) return Glyphs.RSS;
        if (CLOCK.equals(provider) || CUT.equals(provider)) return Glyphs.CLOCK;
        if (TIMER.equals(provider)) return Glyphs.TIMER;
        if (MUSIC.equals(provider)) return Glyphs.MUSIC;
        return Glyphs.WIDGETS;
    }

    /** The size a kind starts at on Home, in cells. */
    static int[] span(String what) {
        int cols = HomeModel.cols();
        if ("note".equals(what) || TIMER.equals(what)) return new int[]{2, 2};
        if (CLOCK.equals(what) || CUT.equals(what)) return new int[]{cols, HomeModel.HEADER_ROWS};
        return new int[]{Math.min(4, cols), 2};
    }

    static View make(Context c, HomeItem card) {
        String id = Notes.idOf(card.provider);
        if (id != null) return new NoteCard(c, id);
        if (CLOCK.equals(card.provider)) return new HomeHeader(c, null);
        if (CUT.equals(card.provider)) return new CutClock(c);
        if (MUSIC.equals(card.provider)) return new MusicCard(c);
        if (TIMER.equals(card.provider)) return new TimerCard(c);
        return new FeedCard(c);
    }

    /**
     * A card for the widget picker (Duskfall section 13): drawn exactly as it will be on Home but
     * with fictional content, never your notes or headlines, so it works offline and on a fresh
     * install. The clock shows the real time (nothing private).
     */
    static View preview(Context c, String what) {
        if ("note".equals(what)) {
            NoteCard n = new NoteCard(c, "picker_preview");
            n.sample("Review the trail map before the weekend hike.");
            return n;
        }
        if (CLOCK.equals(what)) return new HomeHeader(c, null);
        if (CUT.equals(what)) return new CutClock(c);
        if (MUSIC.equals(what)) {
            MusicCard m = new MusicCard(c);
            m.sample();
            return m;
        }
        if (TIMER.equals(what)) {
            TimerCard t = new TimerCard(c);
            t.sample();
            return t;
        }
        FeedCard f = new FeedCard(c);
        f.sample = true;
        return f;
    }

    static String label(HomeItem card) {
        if (card.type == HomeItem.WIDGET) return null;
        for (String[] k : KINDS) if (k[0].equals(card.provider)) return k[1];
        return Notes.idOf(card.provider) != null ? "Quick Note" : "Feed Headlines";
    }

    /** The card every Prism widget sits on. */
    static android.graphics.drawable.Drawable glass(Context c) {
        return Glass.card(c);
    }

    private static LinearLayout header(Context c, int glyph, String title, TextView trailing) {
        Pal pal = HomeActivity.I.pal;
        LinearLayout h = new LinearLayout(c);
        h.setOrientation(LinearLayout.HORIZONTAL);
        h.setGravity(Gravity.CENTER_VERTICAL);
        Ui.IconButton g = new Ui.IconButton(c, glyph, pal.homeAccent, 15f);
        g.setClickable(false);
        // Duskfall's Quick Note: the card's label alone, no icon in front of it
        g.setVisibility(View.GONE);
        h.addView(g, new LinearLayout.LayoutParams(Util.dp(c, 18), Util.dp(c, 18)));
        TextView t = Aurora.cardTitle(c, title);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1f);
        h.addView(t, tl);
        if (trailing != null) {
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2);
            rl.leftMargin = Util.dp(c, 6);
            h.addView(trailing, rl);
        }
        return h;
    }

    // ------------------------------------------------------------------ note

    static final class NoteCard extends FrameLayout implements Notes.Listener {
        private final String id;
        private final TextView body;
        /** The header label: the note's name, or "NOTE". */
        private final TextView title;
        private String shown = "";
        private float downX, downY;
        /** Picker preview text; when set the card never reads or writes the real note. */
        private String sampleText;

        void sample(String text) {
            sampleText = text;
            bind();
        }

        NoteCard(final Context c, String noteId) {
            super(c);
            id = noteId;
            setBackground(glass(c));
            int pad = Util.dp(c, Aurora.PAD_DP);
            setPadding(pad, pad, pad, pad);
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            LinearLayout head = header(c, Glyphs.NOTE, Notes.label(id), null);
            title = (TextView) head.getChildAt(1);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(head, new LinearLayout.LayoutParams(-1, -2));
            body = Ui.text(c, "", 16f, Aurora.TEXT, null);
            body.setLineSpacing(0, 1.15f);
            body.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, 0, 1f);
            bl.topMargin = Util.dp(c, 4);
            col.addView(body, bl);
            addView(col, new FrameLayout.LayoutParams(-1, -1));
            setOnTouchListener(new OnTouchListener() {
                @Override
                public boolean onTouch(View v, android.view.MotionEvent e) {
                    if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
                        downX = e.getRawX();
                        downY = e.getRawY();
                    }
                    return false;
                }
            });
            setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (tappedCheckbox()) return;
                    Util.tick(v);
                    edit(getContext(), id);
                }
            });
            bind();
        }

        /** A tap on an open task's checkbox completes it instead of opening the editor. */
        private boolean tappedCheckbox() {
            android.text.Layout lay = body.getLayout();
            if (lay == null || shown.length() == 0) return false;
            int[] loc = new int[2];
            body.getLocationOnScreen(loc);
            float lx = downX - loc[0] - body.getTotalPaddingLeft();
            float ly = downY - loc[1] - body.getTotalPaddingTop();
            if (ly < 0 || ly > lay.getHeight()) return false;
            int off = lay.getLineStart(lay.getLineForVertical((int) ly));
            int ls = NoteText.lineStart(shown, off);
            int le = NoteText.lineEnd(shown, ls);
            if (off != ls || !NoteText.marked(shown, ls, le) || shown.charAt(ls) != NoteText.TODO) return false;
            if (lx < -Util.dpf(getContext(), 10f) || lx > Util.dpf(getContext(), 40f)) return false; // the box's 44dp row
            int idx = 0;
            for (int i = 0; i < ls; i++) if (shown.charAt(i) == '\n') idx++;
            String next = NoteText.toggleTask(shown, idx);
            if (next == null) return false;
            Haptics.complete(this);
            complete(next);
            return true;
        }

        private void complete(String checked) {
            final String before = shown;
            Notes.set(id, checked);
            LauncherApp.I.main.postDelayed(new Runnable() {
                @Override
                public void run() {
                    String cur = Notes.get(id);
                    String swept = NoteText.sweepDone(cur);
                    if (swept.equals(cur)) return;
                    Notes.set(id, swept);
                    HomeActivity a = HomeActivity.I;
                    if (a != null) {
                        final String after = swept;
                        a.toast("Task completed", "Undo", new Runnable() {
                            @Override
                            public void run() {
                                Notes.set(id, NoteText.undone(before, after, Notes.get(id)));
                            }
                        }, null);
                    }
                }
            }, 450);
        }

        private void bind() {
            if (sampleText != null) {
                title.setText("QUICK NOTE");
                shown = sampleText;
                body.setTextColor(Aurora.TEXT);
                body.setText(sampleText);
                return;
            }
            String label = Notes.label(id);
            if (!label.toUpperCase().contentEquals(title.getText())) title.setText(label.toUpperCase());
            shown = NoteText.normalize(Notes.get(id));
            String called = Notes.name(id).length() > 0 ? label + " note" : "Quick note";
            setContentDescription(shown.trim().length() == 0 ? called + ", empty" : called + ". " + shown.trim());
            if (shown.trim().length() == 0) {
                shown = "";
                body.setText("Tap to write a note");
                body.setTextColor(Aurora.SUB);
            } else {
                body.setTextColor(Aurora.TEXT);
                body.setText(NoteText.card(shown, body.getPaint(), Util.dpf(getContext(), 1f), body.getTextSize(), Aurora.TEXT));
            }
            body.post(new Runnable() {
                @Override
                public void run() {
                    int w = body.getWidth(), h = body.getHeight();
                    if (w <= 0 || h <= 0) return;
                    // checklist rows are taller than plain lines, so count the lines that really fit
                    CharSequence t = body.getText();
                    android.text.StaticLayout l = android.text.StaticLayout.Builder.obtain(t, 0, t.length(), body.getPaint(), w).setLineSpacing(0, 1.15f).build();
                    int n = 0;
                    while (n < l.getLineCount() && l.getLineBottom(n) <= h) n++;
                    body.setMaxLines(Math.max(1, n));
                }
            });
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            bind();
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            Glass.follow(this);
            Notes.addListener(this);
            bind();
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            Glass.unfollow(this);
            Notes.removeListener(this);
        }

        @Override
        public void onNoteChanged(String changed) {
            if (id.equals(changed)) bind();
        }
    }

    /** The editor's text field: list markers are drawn as bullets and tappable checkboxes. */
    private static final class NoteEdit extends EditText {
        private float dx, dy;
        private boolean cand;
        private final Runnable sweep = new Runnable() {
            @Override
            public void run() {
                Editable t = getText();
                String cur = t.toString();
                String swept = NoteText.sweepDone(cur);
                if (swept.equals(cur)) return;
                int sel = getSelectionStart();
                t.replace(0, t.length(), swept);
                setSelection(Math.max(0, Math.min(sel, swept.length())));
            }
        };

        NoteEdit(Context c) {
            super(c);
            if (Fonts.regular() != null) setTypeface(Fonts.regular());
        }

        private int checkboxLine(android.view.MotionEvent ev) {
            android.text.Layout l = getLayout();
            if (l == null) return -1;
            float x = ev.getX() - getTotalPaddingLeft() + getScrollX();
            float y = ev.getY() - getTotalPaddingTop() + getScrollY();
            if (y < 0 || y > l.getHeight()) return -1;
            int off = l.getLineStart(l.getLineForVertical((int) y));
            Editable t = getText();
            int ls = NoteText.lineStart(t, off), le = NoteText.lineEnd(t, ls);
            if (off != ls || !NoteText.marked(t, ls, le) || t.charAt(ls) == NoteText.BULLET) return -1;
            return NoteText.onCheckbox(x, getTextSize()) ? ls : -1;
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent ev) {
            int slop = android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop();
            switch (ev.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    cand = checkboxLine(ev) >= 0;
                    dx = ev.getX();
                    dy = ev.getY();
                    break;
                case android.view.MotionEvent.ACTION_MOVE:
                    if (cand && (Math.abs(ev.getX() - dx) > slop || Math.abs(ev.getY() - dy) > slop)) cand = false;
                    break;
                case android.view.MotionEvent.ACTION_UP: {
                    int ls = cand ? checkboxLine(ev) : -1;
                    cand = false;
                    if (ls >= 0) {
                        ev.setAction(android.view.MotionEvent.ACTION_CANCEL);
                        super.onTouchEvent(ev);
                        Editable t = getText();
                        boolean open = t.charAt(ls) == NoteText.TODO;
                        t.replace(ls, ls + 1, String.valueOf(open ? NoteText.DONE : NoteText.TODO));
                        if (open) Haptics.complete(this);
                        else Util.tick(this);
                        removeCallbacks(sweep);
                        if (open) postDelayed(sweep, 450);
                        return true;
                    }
                    break;
                }
                case android.view.MotionEvent.ACTION_CANCEL:
                    cand = false;
                    break;
                default:
                    break;
            }
            return super.onTouchEvent(ev);
        }
    }

    /** The note editor: a sheet that saves as you type, with bullet and checklist buttons. */
    static void edit(Context c, final String id) {
        final Pal pal = HomeActivity.I.panePal;
        final NoteEdit f = new NoteEdit(c);
        f.setBackground(Gfx.round(pal.field, Util.dpf(c, Aurora.R_BTN)));
        f.setTextColor(pal.text);
        f.setHintTextColor(pal.text3);
        f.setHint("Write anything…");
        f.setTextSize(17f);
        f.setLineSpacing(0, 1.15f);
        f.setGravity(Gravity.TOP | Gravity.START);
        f.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT);
        f.setSingleLine(false);
        f.setMinLines(6);
        f.setMaxLines(14);
        f.setVerticalScrollBarEnabled(true);
        f.setPadding(Util.dp(c, 16), Util.dp(c, 14), Util.dp(c, 16), Util.dp(c, 14));
        final int accent = pal.accent;
        final boolean[] busy = {false};
        final int[] ch = new int[3];
        String init = NoteText.tidy(NoteText.normalize(Notes.get(id)));
        Notes.set(id, init);
        final String[] saved = {init};
        Notes.touched(id);
        // open on a fresh line where quick notes go (top or bottom), continuing a list there;
        // an unused fresh line is dropped again on close (NoteText.tidy)
        int cursor = 0;
        if (init.length() > 0) {
            if (LauncherApp.I.prefs.noteTop()) {
                String m = NoteText.markerForTop(init);
                init = m + "\n" + init;
                cursor = m.length();
            } else {
                init = init + "\n" + NoteText.markerForAppend(init);
                cursor = init.length();
            }
        }
        f.setText(init);
        NoteText.style(f.getText(), f.getPaint(), f.getTextSize(), pal.text, accent);
        f.setSelection(cursor);
        f.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int d) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int d) {
                if (!busy[0]) {
                    ch[0] = a;
                    ch[1] = b;
                    ch[2] = d;
                }
            }

            @Override
            public void afterTextChanged(Editable e) {
                if (busy[0]) return;
                busy[0] = true;
                try {
                    NoteText.afterEdit(e, ch[0], ch[1], ch[2]);
                    NoteText.style(e, f.getPaint(), f.getTextSize(), pal.text, accent);
                } finally {
                    busy[0] = false;
                }
                saved[0] = e.toString();
                Notes.set(id, saved[0]);
            }
        });
        // a line added from outside while this is open (a shared text, the quick note in the shade)
        final Notes.Listener outside = new Notes.Listener() {
            @Override
            public void onNoteChanged(String changed) {
                String now = Notes.get(id);
                if (!id.equals(changed) || now.equals(saved[0]) || now.equals(f.getText().toString())) return;
                saved[0] = now;
                busy[0] = true;
                try {
                    f.setText(now);
                    NoteText.style(f.getText(), f.getPaint(), f.getTextSize(), pal.text, accent);
                    f.setSelection(f.length());
                } finally {
                    busy[0] = false;
                }
            }
        };
        Notes.addListener(outside);
        final Sheet s = new Sheet(c, "Quick Note") {
            @Override
            public void onShown() {
                Prompts.focus(f);
            }

            @Override
            public void onHidden() {
                super.onHidden();
                Notes.removeListener(outside);
                // finish checking off tasks even if the sheet closed before the short delay ran
                Notes.set(id, NoteText.tidy(NoteText.sweepDone(Notes.get(id))));
            }
        };
        // optional name (3.13): shown on the widget, the quick note chips and in toasts
        EditText name = Prompts.field(c, pal, "Name (optional), like Groceries", Notes.name(id));
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        name.setTextSize(15f);
        name.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(24)});
        name.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int d) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int d) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                Notes.setName(id, e.toString());
            }
        });
        name.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int action, android.view.KeyEvent e) {
                f.requestFocus();
                return true;
            }
        });
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, Util.dp(c, 48));
        nlp.setMargins(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 4), Util.dp(c, Aurora.PAD_DP), Util.dp(c, 10));
        s.body.addView(name, nlp);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, -2);
        flp.setMargins(Util.dp(c, Aurora.PAD_DP), 0, Util.dp(c, Aurora.PAD_DP), Util.dp(c, 10));
        s.body.addView(f, flp);

        LinearLayout tools = new LinearLayout(c);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        int[] glyphs = {Glyphs.LIST, Glyphs.CHECK};
        final char[] kinds = {NoteText.BULLET, NoteText.TODO};
        String[] names = {"Bulleted list", "Checklist"};
        for (int i = 0; i < 2; i++) {
            final char kind = kinds[i];
            Ui.IconButton b = new Ui.IconButton(c, glyphs[i], pal.homeAccent, 20f).circle(pal.field);
            b.setContentDescription(names[i]);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Util.tick(v);
                    busy[0] = true;
                    try {
                        NoteText.toggleList(f.getText(), f.getSelectionStart(), f.getSelectionEnd(), kind);
                        NoteText.style(f.getText(), f.getPaint(), f.getTextSize(), pal.text, accent);
                    } finally {
                        busy[0] = false;
                    }
                    saved[0] = f.getText().toString();
                    Notes.set(id, saved[0]);
                }
            });
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(Util.dp(c, 48), Util.dp(c, 48));
            bp.rightMargin = Util.dp(c, 10);
            tools.addView(b, bp);
        }
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, -2);
        tl.setMargins(Util.dp(c, Aurora.PAD_DP), 0, Util.dp(c, Aurora.PAD_DP), Util.dp(c, 14));
        s.body.addView(tools, tl);

        TextView done = Prompts.primaryButton(c, pal, "Done");
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, Util.dp(c, Aurora.BTN_DP));
        dl.setMargins(Util.dp(c, Aurora.PAD_DP), 0, Util.dp(c, Aurora.PAD_DP), Util.dp(c, 8));
        s.body.addView(done, dl);
        done.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                s.dismiss();
            }
        });
        s.show();
        Prompts.focus(f); // keyboard comes up with the sheet, not after it
    }

    // ------------------------------------------------------------------ feed

    static final class FeedCard extends FrameLayout implements FeedDb.Listener {
        private final LinearLayout rows;
        private final TextView count;
        private int gen;
        private int fit = 2;
        /** Too low for a whole headline: it goes without its source and age. */
        private boolean tight;
        /** Picker preview: fictional headlines, never the feed database. */
        boolean sample;

        FeedCard(Context c) {
            super(c);
            setBackground(glass(c));
            int pad = Util.dp(c, Aurora.PAD_DP);
            setPadding(pad, pad, pad, pad);
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            count = Ui.text(c, "", 11.5f, Aurora.SUB, Ui.medium());
            count.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.spPx(c, 11.5f, 17f)); // leaves room for "Feed" beside it
            col.addView(header(c, Glyphs.RSS, "Feed", count), new LinearLayout.LayoutParams(-1, -2));
            rows = new LinearLayout(c);
            rows.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, 0, 1f);
            rl.topMargin = Util.dp(c, 6);
            col.addView(rows, rl);
            addView(col, new FrameLayout.LayoutParams(-1, -1));
            setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    Util.tick(v);
                    if (HomeActivity.I != null) HomeActivity.I.surface.showFeed();
                }
            });
            setContentDescription("Feed headlines");
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            Context c = getContext();
            // larger text makes the heading (12sp) and each headline (14.5sp over 11sp) taller; only whole ones show
            float head = Util.dpf(c, 24f) + 1.45f * (Ui.spPx(c, 12f, 99f) - Util.dpf(c, 12f));
            float row = Util.dpf(c, 46f) + 1.45f * (Ui.spPx(c, 14.5f, 99f) + Ui.spPx(c, 11f, 99f) - Util.dpf(c, 25.5f));
            float room = h - getPaddingTop() - getPaddingBottom() - head;
            int n = Math.max(1, (int) (room / row));
            boolean t = room < row;
            if (n != fit || t != tight) {
                fit = n;
                tight = t;
                load();
            }
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            Glass.follow(this);
            LauncherApp.I.feedDb.addListener(this);
            load();
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            Glass.unfollow(this);
            LauncherApp.I.feedDb.removeListener(this);
        }

        @Override
        public void onFeedDataChanged() {
            load();
        }

        /** When the headlines were last read, so "5 min ago" isn't hours old when you come back. */
        private long loadedAt;

        @Override
        public void onVisibilityAggregated(boolean visible) {
            super.onVisibilityAggregated(visible);
            if (visible && !sample && isAttachedToWindow() && android.os.SystemClock.elapsedRealtime() - loadedAt > 60000L) load();
        }

        private void load() {
            final int g = ++gen;
            loadedAt = android.os.SystemClock.elapsedRealtime();
            final int n = fit;
            if (sample) {
                long now = System.currentTimeMillis();
                String[][] demo = {{"Trail crews reopen the north ridge loop", "Outdoors Weekly", "45"},
                        {"A quieter way to plan the week ahead", "Field Notes", "120"},
                        {"Night sky guide: what to look for in January", "Stargazer", "300"}};
                final List<Article> list = new ArrayList<Article>();
                for (int i = 0; i < demo.length; i++) {
                    Article a = new Article();
                    a.id = -1 - i;
                    a.title = demo[i][0];
                    a.feedTitle = demo[i][1];
                    a.published = now - Long.parseLong(demo[i][2]) * 60000L;
                    list.add(a);
                }
                // after this layout pass, like the real headlines (rows added during layout aren't measured)
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (g == gen) show(list, 12, n, true);
                    }
                });
                return;
            }
            LauncherApp.I.io.execute(new Runnable() {
                @Override
                public void run() {
                    FeedDb db = LauncherApp.I.feedDb;
                    final int count = db.countArticles(FeedDb.UNREAD, 0, null, null, 100);
                    final List<Article> un = db.articles(FeedDb.UNREAD, 0, null, null, n);
                    final boolean any = db.hasFeeds();
                    LauncherApp.I.main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (g != gen) return;
                            show(un, count, n, any);
                        }
                    });
                }
            });
        }

        /** What the card shows now; a feed refresh that changes nothing here rebuilds nothing. */
        private String shownSig;

        private void show(List<Article> un, int total, int n, boolean any) {
            Context c = getContext();
            StringBuilder sig = new StringBuilder().append(total).append(any).append(n).append(tight);
            for (int i = 0; i < Math.min(n, un.size()); i++) {
                Article a = un.get(i);
                sig.append('|').append(a.id).append(a.title).append(a.feedTitle).append(Util.relativeTime(a.published));
            }
            String sg = sig.toString();
            if (sg.equals(shownSig)) return;
            shownSig = sg;
            rows.removeAllViews();
            count.setText(total == 0 ? "" : (total > 99 ? "99+ new" : total + " new"));
            List<Article> shown = new ArrayList<Article>(un.subList(0, Math.min(n, un.size())));
            if (shown.isEmpty()) {
                TextView t = Ui.text(c, any ? "All caught up" : "Add feeds to see headlines here", 14f, Aurora.SUB, null);
                rows.addView(t, new LinearLayout.LayoutParams(-1, -2));
                return;
            }
            final long[] ids = new long[shown.size()];
            for (int i = 0; i < ids.length; i++) ids[i] = shown.get(i).id;
            for (int i = 0; i < shown.size(); i++) {
                Article a = shown.get(i);
                final int idx = i;
                LinearLayout r = new LinearLayout(c);
                r.setOrientation(LinearLayout.VERTICAL);
                r.setPadding(0, Util.dp(c, 4), 0, Util.dp(c, 4));
                TextView title = Ui.ellipsized(c, a.title == null ? "(untitled)" : a.title, 14.5f, Aurora.TEXT, Fonts.jost(400), 1);
                r.addView(title);
                String src = (a.feedTitle == null ? "" : a.feedTitle) + "  ·  " + Util.relativeTime(a.published);
                TextView meta = Ui.ellipsized(c, src, 11f, Aurora.SUB, null, 1);
                LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-2, -2);
                ml.topMargin = Util.dp(c, 2);
                if (!tight) r.addView(meta, ml);
                r.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Util.tick(v);
                        if (HomeActivity.I != null) HomeActivity.I.openReader(ids, idx);
                    }
                });
                Rows.dim(r);
                rows.addView(r, new LinearLayout.LayoutParams(-1, -2));
            }
        }
    }
}
