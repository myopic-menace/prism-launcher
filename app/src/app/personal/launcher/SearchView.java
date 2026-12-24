package app.personal.launcher;

import android.Manifest;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;
import android.provider.Telephony;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Spotlight-style search over apps, settings, contacts, messages, files and the web. */
public class SearchView extends FrameLayout implements Ui.InsetsAware {
    private final HomeSurface surface;
    private final HomeActivity act;
    private final Pal pal;
    private final View dim;
    private final LinearLayout content;
    private final EditText field;
    private final Ui.IconButton clearBtn;
    private final ScrollView scroll;
    private final LinearLayout results;
    private float progress;
    private String query = "";
    /** Bumped for every new query; background lookups for an older one stop or are dropped. */
    private volatile int gen;
    /** Per search session: names for message senders, app shortcuts and app names, loaded once. */
    private final java.util.Map<String, String> senderNames = new java.util.concurrent.ConcurrentHashMap<String, String>();
    private volatile List<android.content.pm.ShortcutInfo> shortcuts;
    private java.util.concurrent.Future<?> suggestTask;

    interface Maker<T> {
        View make(T item);
    }
    private Runnable topHit;
    private String lastRun;
    /** Rows shown per section before "See all". */
    private static final int FEW = 3;
    private final Runnable runner = new Runnable() {
        @Override
        public void run() {
            // opening search has already built this page by itself
            if (!query.equals(lastRun)) SearchView.this.run(query);
        }
    };

    public SearchView(Context c, HomeSurface s) {
        super(c);
        surface = s;
        act = HomeActivity.I;
        pal = act.panePal; // the same rows, headings and 20dp gutters as Prism's other screens

        dim = new View(c);
        // Duskfall: the quiet backdrop over the wallpaper (no moving glows)
        AuroraSky sky = new AuroraSky();
        sky.setAlpha(0xEB);
        dim.setBackground(sky);
        addView(dim, new FrameLayout.LayoutParams(-1, -1));

        content = new LinearLayout(c);
        content.setOrientation(LinearLayout.VERTICAL);
        addView(content, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 8), Util.dp(c, Aurora.PAD_DP - 10), Util.dp(c, 8));
        FrameLayout box = new FrameLayout(c);
        box.setBackground(Raised.card(c, Aurora.R_CARD));
        field = new EditText(c);
        if (Fonts.regular() != null) field.setTypeface(Fonts.regular());
        field.setBackground(null);
        field.setSingleLine(true);
        field.setHint("Search");
        field.setHintTextColor(pal.text3);
        field.setTextColor(pal.text);
        field.setTextSize(17f);
        field.setPadding(Util.dp(c, 44), 0, Util.dp(c, 48), 0);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        box.addView(field, new FrameLayout.LayoutParams(-1, Util.dp(c, 48)));
        Ui.IconButton mag = new Ui.IconButton(c, Glyphs.SEARCH, pal.text3, 19f);
        mag.setClickable(false);
        box.addView(mag, new FrameLayout.LayoutParams(Util.dp(c, 44), Util.dp(c, 48)));
        clearBtn = new Ui.IconButton(c, Glyphs.CLOSE, pal.text3, 16f);
        clearBtn.setVisibility(GONE);
        clearBtn.setContentDescription("Clear search");
        box.addView(clearBtn, new FrameLayout.LayoutParams(Util.dp(c, 48), Util.dp(c, 48), Gravity.END));
        bar.addView(box, new LinearLayout.LayoutParams(0, Util.dp(c, 48), 1f));
        TextView cancel = Ui.text(c, "Cancel", 16f, pal.accent, Ui.medium());
        cancel.setPadding(Util.dp(c, 14), 0, Util.dp(c, 10), 0);
        cancel.setGravity(Gravity.CENTER);
        cancel.setMinHeight(Util.dp(c, 48));
        cancel.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                surface.closeSearch();
            }
        });
        Rows.dim(cancel);
        bar.addView(cancel);
        content.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        scroll.setClipToPadding(false);
        scroll.setOnTouchListener(new OnTouchListener() {
            @Override
            public boolean onTouch(View v, android.view.MotionEvent e) {
                if (e.getActionMasked() == android.view.MotionEvent.ACTION_MOVE && field.hasFocus()
                        && scroll.getScrollY() > 0) {
                    hideKeyboard();
                }
                return false;
            }
        });
        results = new LinearLayout(c);
        results.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(results, new FrameLayout.LayoutParams(-1, -2));
        content.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        clearBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                field.setText("");
            }
        });
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int d) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int d) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                query = e.toString().trim();
                clearBtn.setVisibility(e.length() > 0 ? VISIBLE : GONE);
                LauncherApp.I.main.removeCallbacks(runner);
                LauncherApp.I.main.postDelayed(runner, query.length() == 0 ? 0 : 90);
            }
        });
        field.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent ev) {
                if (query.length() == 0) return true;
                LauncherApp.I.main.removeCallbacks(runner);
                if (!query.equals(lastRun)) run(query);
                if (topHit != null) topHit.run();
                return true;
            }
        });
        setVisibility(INVISIBLE);
    }

    // ---------------------------------------------------------------- lifecycle

    public void setProgress(float p) {
        progress = p;
        dim.setAlpha(p);
        content.setAlpha(Util.clamp(p * 1.3f, 0f, 1f));
        content.setTranslationY((1f - p) * -Util.dpf(getContext(), 28f));
        setVisibility(p <= 0.001f ? INVISIBLE : VISIBLE);
    }

    /** What was typed and not run when a call, the lock or another app took over, and when. Offered when search opens again. */
    private static String left = "";
    private static long leftAt;
    private boolean ran;

    /** Prism is going out of sight with search open. */
    void onInterrupted() {
        String q = field.getText().toString().trim();
        if (!ran && q.length() >= 4) {
            left = q;
            leftAt = android.os.SystemClock.elapsedRealtime();
        }
    }

    public void onOpening() {
        ran = false;
        cascadeNext = true;
        field.setText("");
        run("");
        scroll.scrollTo(0, 0);
        FileIndex.ensureFresh(getContext());
        senderNames.clear();
        loadShortcuts();
    }

    /** All apps' shortcuts, fetched once per search session instead of on every keystroke. */
    private void loadShortcuts() {
        shortcuts = null;
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                List<android.content.pm.ShortcutInfo> out = new ArrayList<android.content.pm.ShortcutInfo>();
                try {
                    android.content.pm.LauncherApps.ShortcutQuery sq = new android.content.pm.LauncherApps.ShortcutQuery();
                    sq.setQueryFlags(android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC
                            | android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST);
                    List<android.content.pm.ShortcutInfo> all = LauncherApp.I.apps.launcherApps().getShortcuts(sq, android.os.Process.myUserHandle());
                    if (all != null) {
                        for (android.content.pm.ShortcutInfo si : all) {
                            if (si.isEnabled() && si.getShortLabel() != null) out.add(si);
                        }
                    }
                } catch (Exception ignored) {
                }
                shortcuts = out;
            }
        });
    }

    /** Like fillFew, but builds rows from data and only builds the hidden ones if "See all" is tapped. */
    private <T> void fillFewData(final LinearLayout sec, final String title, final List<T> data, final Maker<T> maker, boolean late) {
        List<View> rows = new ArrayList<View>();
        boolean more = data.size() > FEW + 1;
        int n = more ? FEW : data.size();
        for (int i = 0; i < n; i++) rows.add(maker.make(data.get(i)));
        if (more) {
            rows.add(seeAll(data.size(), new Runnable() {
                @Override
                public void run() {
                    List<View> all = new ArrayList<View>();
                    for (T t : data) all.add(maker.make(t));
                    fill(sec, title, all);
                }
            }));
        }
        if (late) fillLate(sec, title, rows);
        else fill(sec, title, rows);
    }

    public void onOpened() {
        field.requestFocus();
        InputMethodManager im = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null) im.showSoftInput(field, InputMethodManager.SHOW_IMPLICIT);
    }

    public void onClosed() {
        hideKeyboard();
        field.clearFocus();
        field.setText("");
        gen++;
        // nothing is shown until search opens again, and that builds a fresh page
        LauncherApp.I.main.removeCallbacks(runner);
        results.removeAllViews();
        topHit = null;
        lastRun = null;
    }

    /** Puts text in the field as if it had been typed. */
    public void prefill(String q) {
        if (q == null) return;
        field.setText(q);
        field.setSelection(field.getText().length());
    }

    public boolean hasQuery() {
        return field.getText().length() > 0;
    }

    public boolean onBack() {
        if (field.getText().length() > 0) {
            field.setText("");
            return true;
        }
        return false;
    }

    /** True when swiping up should close search (nothing left to scroll). */
    public boolean atTop() {
        return scroll.getScrollY() <= 0 && !scroll.canScrollVertically(1);
    }

    public void hideKeyboard() {
        InputMethodManager im = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(field.getWindowToken(), 0);
    }

    @Override
    public void onInsets(int top, int bottom, int left, int right, int ime) {
        content.setPadding(left, top, right, 0);
        scroll.setPadding(0, 0, 0, Math.max(bottom, ime) + Util.dp(getContext(), 24));
    }

    /** Called after permissions or folder choices change. */
    public void refresh() {
        if (progress > 0.5f) run(query);
    }

    // ---------------------------------------------------------------- helpers

    private boolean has(String perm) {
        return getContext().checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }

    private LinearLayout newSection() {
        LinearLayout l = new LinearLayout(getContext());
        l.setOrientation(LinearLayout.VERTICAL);
        results.addView(l, new LinearLayout.LayoutParams(-1, -2));
        return l;
    }

    /** Shows the first few rows, with a "See all" row that expands the section in place. */
    private void fillFew(final LinearLayout sec, final String title, final List<View> rows, boolean late) {
        if (rows.size() <= FEW + 1) {
            if (late) fillLate(sec, title, rows);
            else fill(sec, title, rows);
            return;
        }
        List<View> few = new ArrayList<View>(rows.subList(0, FEW));
        few.add(seeAll(rows.size(), new Runnable() {
            @Override
            public void run() {
                fill(sec, title, rows);
            }
        }));
        if (late) fillLate(sec, title, few);
        else fill(sec, title, few);
    }

    private View seeAll(int n, final Runnable expand) {
        Context c = getContext();
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(Util.dp(c, 48));
        r.setPadding(Util.dp(c, Rows.IN_DP), 0, Util.dp(c, Rows.IN_DP - 3), 0);
        TextView t = Ui.text(c, "See all " + n, 15f, pal.accent, Ui.medium());
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        Ui.IconButton chev = new Ui.IconButton(c, Glyphs.CHEVRON, pal.accent, 16f);
        chev.setClickable(false);
        chev.setRotation(90f);
        r.addView(chev, new LinearLayout.LayoutParams(Util.dp(c, 22), Util.dp(c, 22)));
        r.setClickable(true);
        Rows.dim(r);
        r.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.tick(v);
                hideKeyboard();
                expand.run();
            }
        });
        return r;
    }

    /** Fills a section that arrives after the rest, fading it in rather than popping it in. */
    private void fillLate(LinearLayout sec, String title, List<View> rows) {
        boolean was = sec.getChildCount() > 0;
        fill(sec, title, rows);
        if (!was && sec.getChildCount() > 0) {
            sec.setAlpha(0f);
            sec.animate().alpha(1f).setDuration(180).start();
        }
    }

    private void fill(LinearLayout sec, String title, List<View> rows) {
        Context c = getContext();
        sec.removeAllViews();
        if (rows.isEmpty()) return;
        if (title != null) sec.addView(Rows.sectionHeader(c, pal, title));
        else sec.addView(Rows.pad(c, 8));
        Rows.Group g = new Rows.Group(c, pal);
        for (View r : rows) g.add(r);
        sec.addView(g, cardLp());
    }

    /** A results card: the usual side gutters, but closer to the next section than in Settings. */
    private LinearLayout.LayoutParams cardLp() {
        LinearLayout.LayoutParams lp = Rows.groupLp(getContext(), pal);
        lp.bottomMargin = Util.dp(getContext(), 14);
        return lp;
    }

    private View resultRow(int glyph, String title, String sub, final Runnable action) {
        LinearLayout r = Rows.row(getContext(), pal, glyph, title, sub, false);
        r.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                go(action);
            }
        });
        return r;
    }

    private void go(Runnable action) {
        ran = true;
        left = "";
        remember(query);
        hideKeyboard();
        surface.closeSearch();
        if (action != null) action.run();
    }

    private List<String> recents() {
        String s = LauncherApp.I.prefs.getString("recent_q", "");
        List<String> out = new ArrayList<String>();
        for (String p : s.split("\n")) if (p.length() > 0) out.add(p);
        return out;
    }

    private void remember(String q) {
        if (q == null || q.trim().length() < 2) return;
        List<String> r = recents();
        r.remove(q);
        r.add(0, q);
        while (r.size() > 8) r.remove(r.size() - 1);
        StringBuilder sb = new StringBuilder();
        for (String x : r) sb.append(x.replace('\n', ' ')).append('\n');
        LauncherApp.I.prefs.putString("recent_q", sb.toString());
    }

    // ---------------------------------------------------------------- empty state

    private void showEmpty() {
        Context c = getContext();
        final Prefs p = LauncherApp.I.prefs;
        // always first, so it is in the same place each time
        List<AppEntry> likely = LikelyApps.now(4, LikelyApps.inReach(surface));
        if (!likely.isEmpty()) {
            LinearLayout sec = newSection();
            sec.addView(Rows.sectionHeader(c, pal, "Likely now"));
            LinearLayout card = appCard();
            Ui.FlowGrid grid = appGrid();
            for (AppEntry e : likely) grid.addView(appIcon(e));
            card.addView(grid, new LinearLayout.LayoutParams(-1, -2));
            sec.addView(card, cardLp());
        }
        if (left.length() > 0 && android.os.SystemClock.elapsedRealtime() - leftAt < 30 * 60000L) {
            final String was = left;
            List<View> one = new ArrayList<View>();
            one.add(resultRowNoClose(Glyphs.SEARCH, "Carry on: " + was, "What you were typing", new Runnable() {
                @Override
                public void run() {
                    field.setText(was);
                    field.setSelection(field.getText().length());
                    onOpened();
                }
            }));
            fill(newSection(), null, one);
        }
        View clip = clipboardRow();
        if (clip != null) {
            List<View> one = new ArrayList<View>();
            one.add(clip);
            fill(newSection(), null, one);
        }
        List<String> rec = recents();
        if (!rec.isEmpty()) {
            LinearLayout sec = newSection();
            LinearLayout head = new LinearLayout(c);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.BOTTOM);
            View h = Rows.sectionHeader(c, pal, "Recent");
            head.addView(h, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView clear = Ui.text(c, "Clear", 14f, pal.accent, Ui.medium());
            clear.setContentDescription("Clear recent searches");
            clear.setPadding(Util.dp(c, 14), Util.dp(c, 8), Util.dp(c, Aurora.PAD_DP), Util.dp(c, 12));
            clear.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    p.putString("recent_q", "");
                    run("");
                }
            });
            head.addView(clear);
            sec.addView(head);
            Rows.Group g = new Rows.Group(c, pal);
            for (final String q : rec) {
                LinearLayout row = Rows.row(c, pal, Glyphs.SEARCH, q, null, false);
                row.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        field.setText(q);
                        field.setSelection(q.length());
                    }
                });
                g.add(row);
            }
            sec.addView(g, cardLp());
        }
        List<View> needs = new ArrayList<View>();
        if (p.searchContacts() && !has(Manifest.permission.READ_CONTACTS)) {
            needs.add(resultRowNoClose(Glyphs.PERSON, "Search contacts", "Allow access to your contacts", new Runnable() {
                @Override
                public void run() {
                    act.requestPerms(new String[]{Manifest.permission.READ_CONTACTS});
                }
            }));
        }
        if (p.searchMessages() && !has(Manifest.permission.READ_SMS)) {
            needs.add(resultRowNoClose(Glyphs.MESSAGE, "Search messages", "Allow access to text messages", new Runnable() {
                @Override
                public void run() {
                    act.requestPerms(new String[]{Manifest.permission.READ_SMS});
                }
            }));
        }
        if (p.searchFiles() && FileIndex.roots().isEmpty()) {
            needs.add(resultRowNoClose(Glyphs.FOLDER, "Search files", "Choose folders to include", new Runnable() {
                @Override
                public void run() {
                    act.pickFolder();
                }
            }));
        }
        if (!needs.isEmpty()) {
            LinearLayout sec = newSection();
            fill(sec, "Get more from search", needs);
        }
        TextView foot = Ui.text(c, "Web results use " + SearchEngines.displayName(SearchEngines.current())
                + ". Change this in Launcher Settings.", 13f, pal.text3, null);
        foot.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 6), Util.dp(c, Aurora.PAD_DP), 0);
        results.addView(foot);
        topHit = null;
    }

    /**
     * Something copied in the last ten minutes: one tap opens it (a link), dials it (a number) or
     * searches it. Only the clip's type and time are looked at until you tap, so Android doesn't
     * show its "pasted from your clipboard" notice just for opening search.
     */
    private View clipboardRow() {
        final android.content.ClipboardManager cb = (android.content.ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (cb == null || !cb.hasPrimaryClip()) return null;
        android.content.ClipDescription d = cb.getPrimaryClipDescription();
        if (d == null || !d.hasMimeType("text/*")) return null;
        long age = System.currentTimeMillis() - d.getTimestamp();
        if (age < 0 || age > 10 * 60 * 1000L) return null;
        String when = age < 60000 ? "just now" : (age / 60000) + " min ago";
        return resultRowNoClose(Glyphs.COPY, "Use what you copied", "Copied " + when + " · opens a link, dials a number or searches it",
                new Runnable() {
                    @Override
                    public void run() {
                        CharSequence t = null;
                        try {
                            android.content.ClipData cd = cb.getPrimaryClip();
                            if (cd != null && cd.getItemCount() > 0) t = cd.getItemAt(0).coerceToText(getContext());
                        } catch (Exception ignored) {
                        }
                        if (t == null) return;
                        final String v = t.toString().trim();
                        if (v.isEmpty()) return;
                        boolean email = v.contains("@") && !v.contains("://");
                        if (!email && android.util.Patterns.WEB_URL.matcher(v).matches() && !v.contains(" ")) {
                            final String url = v.matches("(?i)^[a-z][a-z0-9+.-]*://.*") ? v : "https://" + v;
                            go(new Runnable() {
                                @Override
                                public void run() {
                                    act.startSafely(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)));
                                }
                            });
                        } else if (v.matches("^[+(\\d][\\d\\s().-]{5,}$")) {
                            go(new Runnable() {
                                @Override
                                public void run() {
                                    act.startSafely(new Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + android.net.Uri.encode(v))));
                                }
                            });
                        } else {
                            String q = v.length() > 200 ? v.substring(0, 200) : v;
                            field.setText(q);
                            field.setSelection(q.length());
                        }
                    }
                });
    }

    private View resultRowNoClose(int glyph, String title, String sub, final Runnable action) {
        LinearLayout r = Rows.row(getContext(), pal, glyph, title, sub, false);
        r.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                action.run();
            }
        });
        return r;
    }

    // ---------------------------------------------------------------- query

    private boolean cascadeNext = true, lastEmpty = true;

    private final Runnable cascade = new Runnable() {
        @Override
        public void run() {
            float dy = Util.dpf(getContext(), 12f);
            android.view.animation.DecelerateInterpolator in = new android.view.animation.DecelerateInterpolator(2f);
            int n = 0;
            for (int i = 0; i < results.getChildCount(); i++) {
                View v = results.getChildAt(i);
                // an empty section is filled later, and fades in by itself
                if (v instanceof android.view.ViewGroup && ((android.view.ViewGroup) v).getChildCount() == 0) continue;
                v.setAlpha(0f);
                v.setTranslationY(dy);
                v.animate().alpha(1f).translationY(0f).setStartDelay(Math.min(n, 6) * 35L).setDuration(240)
                        .setInterpolator(in).start();
                n++;
            }
        }
    };

    private void run(final String q) {
        lastRun = q;
        gen++;
        final int g = gen;
        results.removeAllViews();
        // results cascade in when search opens and when it switches between its empty page and
        // results; not on every keystroke
        boolean empty = q.length() == 0;
        if (cascadeNext || empty != lastEmpty) {
            results.removeCallbacks(cascade);
            results.post(cascade);
        }
        cascadeNext = false;
        lastEmpty = empty;
        topHit = null;
        if (q.length() == 0) {
            showEmpty();
            return;
        }
        final Context c = getContext();
        final String ql = q.toLowerCase(Locale.ROOT);
        final Prefs p = LauncherApp.I.prefs;

        // typed commands, then calculator / url
        LinearLayout secTop = newSection();
        List<View> top = new ArrayList<View>();
        List<Commands.Command> cmds;
        try {
            cmds = Commands.parse(q);
        } catch (RuntimeException ex) {
            // a typed answer that can't be worked out never takes search down with it
            ErrorLog.record("Search answer for \"" + q + "\"", ex);
            cmds = new ArrayList<Commands.Command>();
        }
        for (final Commands.Command cmd : cmds) {
            top.add(commandRow(cmd));
            if (topHit == null && !cmd.guess) {
                topHit = new Runnable() {
                    @Override
                    public void run() {
                        go(cmd.run);
                    }
                };
            }
        }
        final LinearLayout secPeople = newSection();
        final Commands.PersonQuery person = Commands.person(q);
        if (person != null) people(secPeople, person, g);
        // a typed command that already answers (calculator "= …" or a unit conversion) wins,
        // so the same sum or conversion doesn't show twice with different rounding
        boolean cmdCalc = false, cmdConv = false;
        for (Commands.Command cmd : cmds) {
            if (cmd.title != null && cmd.title.startsWith("= ")) cmdCalc = true;
            if (cmd.glyph == Glyphs.SLIDERS && cmd.title != null && cmd.title.contains(" = ")) cmdConv = true;
        }
        final String calc = cmdCalc ? null : Calc.eval(q);
        if (calc != null) {
            top.add(resultRow(Glyphs.COPY, "= " + calc, "Tap to copy", new Runnable() {
                @Override
                public void run() {
                    act.copy(calc);
                }
            }));
            topHit = new Runnable() {
                @Override
                public void run() {
                    act.copy(calc);
                }
            };
        }
        final String conv = calc == null && !cmdCalc && !cmdConv ? Units.convert(q) : null;
        if (conv != null) {
            top.add(resultRow(Glyphs.COPY, "= " + conv, "Tap to copy", new Runnable() {
                @Override
                public void run() {
                    act.copy(conv);
                }
            }));
            topHit = new Runnable() {
                @Override
                public void run() {
                    act.copy(conv);
                }
            };
        }
        if (Util.looksLikeUrl(q)) {
            final String url = Util.ensureScheme(q);
            Runnable open = new Runnable() {
                @Override
                public void run() {
                    act.startSafely(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                }
            };
            top.add(resultRow(Glyphs.OPEN, "Open " + Util.host(url), url, open));
            if (topHit == null) topHit = open;
        }
        fill(secTop, null, top);

        // apps
        LinearLayout secApps = newSection();
        // the best match first, the most used first among equals; hidden apps stay searchable
        final AppSearch.Found found = AppSearch.find(LauncherApp.I.apps.all(), q);
        final List<AppEntry> starts = found.apps;
        Runnable exactHit = null;
        if (!starts.isEmpty() && starts.get(0).isExact(AppSearch.name(q))) {
            final AppEntry ex = starts.get(0);
            exactHit = new Runnable() {
                @Override
                public void run() {
                    go(new Runnable() {
                        @Override
                        public void run() {
                            LauncherApp.I.apps.launch(ex, null);
                        }
                    });
                }
            };
        }
        if (!starts.isEmpty()) {
            final List<AppEntry> hits = starts.size() > 8 ? new ArrayList<AppEntry>(starts.subList(0, 8)) : starts;
            secApps.addView(Rows.sectionHeader(c, pal, "Apps"));
            final LinearLayout card = appCard();
            final Ui.FlowGrid grid = appGrid();
            final List<AppEntry> allHits = starts;
            for (final AppEntry e : hits) grid.addView(appIcon(e));
            card.addView(grid, new LinearLayout.LayoutParams(-1, -2));
            if (allHits.size() > hits.size()) {
                final View more = seeAll(allHits.size(), null);
                more.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Util.tick(v);
                        hideKeyboard();
                        card.removeView(v);
                        for (int i = grid.getChildCount(); i < allHits.size(); i++) grid.addView(appIcon(allHits.get(i)));
                    }
                });
                card.addView(more, new LinearLayout.LayoutParams(-1, -2));
            }
            secApps.addView(card, cardLp());
            if (topHit == null && !found.unsure) {
                final AppEntry first = hits.get(0);
                topHit = new Runnable() {
                    @Override
                    public void run() {
                        go(new Runnable() {
                            @Override
                            public void run() {
                                LauncherApp.I.apps.launch(first, null);
                            }
                        });
                    }
                };
            }
        }
        // settings
        LinearLayout secSettings = newSection();
        List<View> srows = new ArrayList<View>();
        for (final SettingsIndex.Entry e : SettingsIndex.match(ql)) {
            srows.add(resultRow(e.glyph, e.title, e.own ? "Launcher" : "Settings", new Runnable() {
                @Override
                public void run() {
                    openSetting(e);
                }
            }));
        }
        fillFew(secSettings, "Settings", srows, false);
        final SettingsIndex.Entry named = topHit != null ? null : SettingsIndex.named(q) != null ? SettingsIndex.named(q) : SettingsIndex.known(q);
        if (named != null) {
            // Enter opens the setting you named, by its title or a word for it, before the web
            topHit = new Runnable() {
                @Override
                public void run() {
                    go(new Runnable() {
                        @Override
                        public void run() {
                            openSetting(named);
                        }
                    });
                }
            };
        }

        final LinearLayout secShortcuts = newSection();
        List<android.content.pm.ShortcutInfo> sc = shortcuts;
        if (ql.length() >= 2 && sc != null) {
            List<android.content.pm.ShortcutInfo> hits = new ArrayList<android.content.pm.ShortcutInfo>();
            for (android.content.pm.ShortcutInfo si : sc) {
                String lab = String.valueOf(si.getShortLabel()).toLowerCase(Locale.ROOT);
                String lng = si.getLongLabel() == null ? "" : String.valueOf(si.getLongLabel()).toLowerCase(Locale.ROOT);
                if (lab.contains(ql) || lng.contains(ql)) hits.add(si);
                if (hits.size() >= 20) break;
            }
            final java.util.Map<String, String> appNames = new java.util.HashMap<String, String>();
            for (AppEntry ae : LauncherApp.I.apps.all()) if (!appNames.containsKey(ae.pkg)) appNames.put(ae.pkg, ae.label);
            fillFewData(secShortcuts, "Shortcuts", hits, new Maker<android.content.pm.ShortcutInfo>() {
                @Override
                public View make(final android.content.pm.ShortcutInfo si) {
                    String appName = appNames.containsKey(si.getPackage()) ? appNames.get(si.getPackage()) : si.getPackage();
                    return resultRow(Glyphs.OPEN, String.valueOf(si.getShortLabel()), appName, new Runnable() {
                        @Override
                        public void run() {
                            try {
                                LauncherApp.I.apps.launcherApps().startShortcut(si, null, null);
                            } catch (Exception ex) {
                                Util.toast(getContext(), "Can’t open shortcut");
                            }
                        }
                    });
                }
            }, false);
        }

        // async sources
        final LinearLayout secContacts = newSection();
        final LinearLayout secMessages = newSection();
        final LinearLayout secFiles = newSection();
        final LinearLayout secWeb = newSection();
        boolean askPeople = topHit == null && person == null && p.searchContacts() && has(Manifest.permission.READ_CONTACTS);
        webOnly = null;
        peopleDue = askPeople;
        webWaits = false;

        if (p.searchFiles()) {
            LauncherApp.I.io.execute(new Runnable() {
                @Override
                public void run() {
                    if (g != gen) return;
                    final List<FileIndex.Doc> docs = FileIndex.search(ql, 40);
                    LauncherApp.I.main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (g != gen) return;
                            fillFewData(secFiles, "Files", docs, new Maker<FileIndex.Doc>() {
                                @Override
                                public View make(final FileIndex.Doc d) {
                                    String sub = FileIndex.readable(d.size);
                                    return resultRow(Glyphs.PAGE, d.name, sub.length() == 0 ? null : sub, new Runnable() {
                                        @Override
                                        public void run() {
                                            Intent i = new Intent(Intent.ACTION_VIEW);
                                            i.setDataAndType(d.uri, d.mime);
                                            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                            act.startSafely(i);
                                        }
                                    });
                                }
                            }, true);
                        }
                    });
                }
            });
        }

        fillWeb(secWeb, q, new ArrayList<String>());

        if (p.searchContacts() && has(Manifest.permission.READ_CONTACTS)) {
            LauncherApp.I.io.execute(new Runnable() {
                @Override
                public void run() {
                    if (g != gen) return;
                    final List<String[]> hits = closest(queryContacts(ql, ""), ql);
                    LauncherApp.I.main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (g != gen) return;
                            someone(hits, ql);
                            fillFewData(secContacts, "Contacts", hits, new Maker<String[]>() {
                                @Override
                                public View make(final String[] h) {
                                    return resultRow(Glyphs.PERSON, h[2], h[3], new Runnable() {
                                        @Override
                                        public void run() {
                                            openContact(h);
                                        }
                                    });
                                }
                            }, true);
                        }
                    });
                }
            });
        }
        if (p.searchMessages() && ql.length() >= 2 && has(Manifest.permission.READ_SMS)) {
            LauncherApp.I.io.execute(new Runnable() {
                @Override
                public void run() {
                    if (g != gen) return;
                    final List<String[]> hits = querySms(ql, g);
                    LauncherApp.I.main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (g != gen) return;
                            fillFewData(secMessages, "Messages", hits, new Maker<String[]>() {
                                @Override
                                public View make(final String[] h) {
                                    // a draft has no address
                                    String who = h[3] != null ? h[3] : h[0] != null ? h[0] : "Draft";
                                    String when = Util.relativeTime(Long.parseLong(h[2]));
                                    return resultRow(Glyphs.MESSAGE, who + "  ·  " + when, h[1], new Runnable() {
                                        @Override
                                        public void run() {
                                            if (h[0] != null) {
                                                act.startSafely(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", h[0], null)));
                                            } else {
                                                act.startSafely(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN,
                                                        Intent.CATEGORY_APP_MESSAGING).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                                            }
                                        }
                                    });
                                }
                            }, true);
                        }
                    });
                }
            });
        }
        // Enter: an app named exactly what you typed wins; "call/text <name>" runs the contact once found
        if (exactHit != null) {
            topHit = exactHit;
        } else if (person != null && has(Manifest.permission.READ_CONTACTS)) {
            final Runnable fallback = topHit;
            personFallback = fallback;
            topHit = new Runnable() {
                @Override
                public void run() {
                    if (firstPerson != null) firstPerson.run();
                    else if (personDone) {
                        if (fallback != null) fallback.run();
                    } else {
                        enterPending = true;
                    }
                }
            };
        }

        final String sugUrl = p.webSuggestions() ? SearchEngines.suggestUrl(q) : null;
        if (suggestTask != null) suggestTask.cancel(true);
        if (sugUrl != null && q.length() >= 2) {
            suggestTask = LauncherApp.I.net.submit(new Runnable() {
                @Override
                public void run() {
                    if (g != gen) return;
                    final List<String> sug = new ArrayList<String>();
                    try {
                        FeedFetcher.Response r = FeedFetcher.get(sugUrl, null, null, 200000);
                        JSONArray arr = new JSONArray(FeedFetcher.text(r));
                        JSONArray list = arr.getJSONArray(1);
                        for (int i = 0; i < list.length() && sug.size() < 5; i++) sug.add(list.getString(i));
                    } catch (Exception ignored) {
                    }
                    LauncherApp.I.main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (g != gen || sug.isEmpty()) return;
                            fillWeb(secWeb, q, sug);
                        }
                    });
                }
            });
        }
    }

    /** The card and the grid that apps sit in, found or likely. */
    private LinearLayout appCard() {
        Context c = getContext();
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Aurora.glass(c, Aurora.R_CARD));
        card.setPadding(Util.dp(c, 4), Util.dp(c, 6), Util.dp(c, 4), Util.dp(c, 6));
        return card;
    }

    private Ui.FlowGrid appGrid() {
        Context c = getContext();
        return new Ui.FlowGrid(c, 4, Math.max(Util.dp(c, 92), LauncherApp.I.icons.sizePx + Util.dp(c, 34)));
    }

    private AppIconView appIcon(final AppEntry e) {
        final AppIconView v = new AppIconView(getContext());
        v.bind(e, true);
        v.setLabelStyle(pal.text, true);
        v.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                remember(query);
                ran = true;
                left = "";
                hideKeyboard();
                LauncherApp.I.apps.launch(e, v);
                surface.closeSearch();
            }
        });
        v.setOnLongClickListener(new Ui.LongPress() {
            @Override
            public boolean onLongClick(View view) {
                Util.longPress(view);
                hideKeyboard();
                surface.showMenu(v, surface.appEntries(e, v, false, true));
                return true;
            }
        });
        return v;
    }

    private View commandRow(final Commands.Command cmd) {
        LinearLayout r = Rows.row(getContext(), pal, cmd.glyph, cmd.title, cmd.sub, false);
        Rows.addTrailing(r, Rows.chevron(getContext(), pal));
        r.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.confirm(v);
                go(cmd.run);
            }
        });
        return r;
    }

    private Runnable firstPerson, personFallback;
    private boolean personDone, enterPending;

    /** "call …" / "text …" by name: looks the person up in contacts. */
    private void people(final LinearLayout sec, final Commands.PersonQuery pq, final int g) {
        firstPerson = null;
        personDone = false;
        enterPending = false;
        if (!has(Manifest.permission.READ_CONTACTS)) {
            // "phone case", "mail proton": more likely about something else than worth asking for
            if (query.trim().toLowerCase(java.util.Locale.ROOT).matches("(?:phone|mail) .*")) return;
            List<View> rows = new ArrayList<View>();
            rows.add(resultRowNoClose(pq.email ? Glyphs.MESSAGE : pq.text ? Glyphs.MESSAGE : Glyphs.PHONE, verb(pq) + "by name",
                    "Allow access to your contacts", new Runnable() {
                        @Override
                        public void run() {
                            act.requestPerms(new String[]{Manifest.permission.READ_CONTACTS});
                        }
                    }));
            fill(sec, null, rows);
            return;
        }
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                // for a text, the name is the longest start of what was typed that matches someone
                String[] words = pq.name.split("\\s+");
                List<String[]> hits = new ArrayList<String[]>();
                String msg = "";
                for (int n = pq.text ? Math.min(3, words.length) : words.length; n >= 1 && hits.isEmpty(); n--) {
                    StringBuilder nm = new StringBuilder();
                    for (int i = 0; i < n; i++) nm.append(i > 0 ? " " : "").append(words[i]);
                    String who = nm.toString().toLowerCase(Locale.ROOT);
                    List<String[]> found = pq.email ? queryEmails(who) : queryContacts(who, pq.text ? "text" : pq.kind);
                    if (!found.isEmpty()) {
                        hits = closest(found, nm.toString());
                        StringBuilder rest = new StringBuilder();
                        for (int i = n; i < words.length; i++) rest.append(rest.length() > 0 ? " " : "").append(words[i]);
                        msg = rest.toString().replaceFirst("(?i)^that ", ""); // "text mom that I'm late"
                    }
                    if (!pq.text) break;
                }
                final List<String[]> res = hits.size() > 3 ? hits.subList(0, 3) : hits;
                final String message = msg;
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (g != gen) return;
                        List<View> rows = new ArrayList<View>();
                        for (final String[] h : res) {
                            final String number = h[3];
                            if (number == null) continue;
                            final Runnable act1 = new Runnable() {
                                @Override
                                public void run() {
                                    if (pq.email) Commands.start(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Uri.encode(number))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                                    else if (pq.text) Commands.sms(number, message);
                                    else Commands.start(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                                }
                            };
                            if (firstPerson == null) {
                                firstPerson = new Runnable() {
                                    @Override
                                    public void run() {
                                        go(act1);
                                    }
                                };
                            }
                            String title = verb(pq) + h[2];
                            String sub = pq.text && message.length() > 0 ? "“" + message + "”  ·  " + number : number;
                            rows.add(commandRow(new Commands.Command(pq.email ? Glyphs.MESSAGE : pq.text ? Glyphs.MESSAGE : Glyphs.PHONE, title, sub, act1)));
                        }
                        fillLate(sec, null, rows);
                        personDone = true;
                        if (enterPending) {
                            enterPending = false;
                            if (firstPerson != null) firstPerson.run();
                            else if (personFallback != null) personFallback.run();
                        }
                    }
                });
            }
        });
    }

    private static String verb(Commands.PersonQuery pq) {
        return pq.email ? "Email " : pq.text ? "Text " : "Call ";
    }

    /** One row for each person: {id, lookup key, name, address}. */
    private List<String[]> queryEmails(String q) {
        List<String[]> out = new ArrayList<String[]>();
        java.util.Set<String> seen = new java.util.HashSet<String>();
        Cursor c = null;
        try {
            c = getContext().getContentResolver().query(Uri.withAppendedPath(ContactsContract.CommonDataKinds.Email.CONTENT_FILTER_URI, Uri.encode(q)), new String[]{
                ContactsContract.CommonDataKinds.Email.CONTACT_ID, ContactsContract.CommonDataKinds.Email.LOOKUP_KEY,
                ContactsContract.CommonDataKinds.Email.DISPLAY_NAME, ContactsContract.CommonDataKinds.Email.ADDRESS}, null, null,
                ContactsContract.CommonDataKinds.Email.IS_SUPER_PRIMARY + " DESC, " + ContactsContract.CommonDataKinds.Email.IS_PRIMARY + " DESC");
            while (c != null && c.moveToNext() && out.size() < 20) {
                if (c.getString(3) != null && seen.add(c.getString(0))) out.add(new String[]{c.getString(0), c.getString(1), c.getString(2), c.getString(3)});
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return out;
    }

    private void fillWeb(LinearLayout sec, final String q, List<String> suggestions) {
        List<View> rows = new ArrayList<View>();
        final Runnable search = new Runnable() {
            @Override
            public void run() {
                act.startSafely(new Intent(Intent.ACTION_VIEW, Uri.parse(SearchEngines.searchUrl(q))));
            }
        };
        rows.add(resultRow(Glyphs.SEARCH, "Search " + SearchEngines.displayName(SearchEngines.current()) + " for “" + q + "”",
                null, search));
        for (final String s : suggestions) {
            if (s.equalsIgnoreCase(q)) continue;
            rows.add(resultRow(Glyphs.SEARCH, s, null, new Runnable() {
                @Override
                public void run() {
                    act.startSafely(new Intent(Intent.ACTION_VIEW, Uri.parse(SearchEngines.searchUrl(s))));
                }
            }));
        }
        fill(sec, "Web", rows);
        if (topHit == null) {
            topHit = webOnly = new Runnable() {
                @Override
                public void run() {
                    if (peopleDue) webWaits = true; // the contacts are still being read: it may be someone's name
                    else go(search);
                }
            };
        }
    }

    /** Set while nothing but the web answers Enter. */
    private Runnable webOnly;
    private boolean peopleDue, webWaits;

    /** The contacts are read: someone whose name is just what was typed goes before the web. */
    private void someone(List<String[]> hits, String typed) {
        if (!peopleDue) return;
        peopleDue = false;
        if (topHit == webOnly && !hits.isEmpty() && rank(AppEntry.fold(hits.get(0)[2] == null ? "" : hits.get(0)[2].trim()), AppEntry.fold(typed.trim())) == 0) {
            final String[] h = hits.get(0);
            topHit = new Runnable() {
                @Override
                public void run() {
                    go(new Runnable() {
                        @Override
                        public void run() {
                            openContact(h);
                        }
                    });
                }
            };
        }
        if (webWaits) {
            webWaits = false;
            if (topHit != null) topHit.run();
        }
    }

    private void openContact(String[] h) {
        try {
            act.startSafely(new Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.getLookupUri(Long.parseLong(h[0]), h[1])));
        } catch (Exception ignored) {
        }
    }

    private void openSetting(SettingsIndex.Entry e) {
        if (e.own) {
            if (e.title.equals("RSS feeds")) act.openFeedManager();
            else if (e.title.equals("Hidden apps")) act.pushPane(new HiddenAppsPane(getContext()));
            else if (e.title.equals("Launcher settings")) act.openSettings();
            else if (e.title.equals("Icon style")) act.openSettingsAt("Icons");
            else act.openSettingsAt(e.title);
            return;
        }
        try {
            act.startActivity(e.intent());
        } catch (Exception ex) {
            try {
                act.startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
            } catch (Exception ignored) {
                Util.toast(getContext(), "Can’t open settings");
            }
        }
    }

    // ---------------------------------------------------------------- providers

    /**
     * The people whose name fits best first, as Enter calls the first one: the whole name, then the first name,
     * then another whole word of it, then the start of a word. Within each the order stays.
     */
    static List<String[]> closest(List<String[]> hits, String typed) {
        List<String[]> out = new ArrayList<String[]>();
        String q = AppEntry.fold(typed.trim());
        for (int rank = 0; rank < 4; rank++) {
            for (String[] h : hits) if (rank(h[2] == null ? "" : AppEntry.fold(h[2].trim()), q) == rank) out.add(h);
        }
        return out;
    }

    private static int rank(String name, String q) {
        if (name.equals(q)) return 0;
        if (name.startsWith(q + " ")) return 1;
        return (" " + name + " ").contains(" " + q + " ") ? 2 : 3;
    }

    /** How well a number suits: the person's default, then a mobile; for a text a mobile first, and never a fax. */
    static int suits(int type, boolean primary, boolean superPrimary, boolean text) {
        boolean mobile = type == ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE || type == ContactsContract.CommonDataKinds.Phone.TYPE_WORK_MOBILE;
        boolean fax = type == ContactsContract.CommonDataKinds.Phone.TYPE_FAX_HOME || type == ContactsContract.CommonDataKinds.Phone.TYPE_FAX_WORK
                || type == ContactsContract.CommonDataKinds.Phone.TYPE_OTHER_FAX;
        return (superPrimary ? 4 : 0) + (primary ? 2 : 0) + (mobile ? (text ? 8 : 1) : 0) - (fax ? 16 : 0);
    }

    /** One row for each person: {id, lookup key, name, number}. {@code want}: "text", or "mobile", "home", "work" when that number was asked for. */
    private List<String[]> queryContacts(String q, String want) {
        boolean text = want.equals("text");
        List<String[]> out = new ArrayList<String[]>();
        Cursor c = null;
        try {
            ContentResolver cr = getContext().getContentResolver();
            Uri uri = Uri.withAppendedPath(ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI, Uri.encode(q))
                    .buildUpon().appendQueryParameter(ContactsContract.LIMIT_PARAM_KEY, "80").build();
            c = cr.query(uri, new String[]{
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.TYPE,
                ContactsContract.CommonDataKinds.Phone.IS_PRIMARY,
                ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY}, null, null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE NOCASE ASC");
            java.util.Map<String, String[]> seen = new java.util.HashMap<String, String[]>();
            java.util.Map<String, Integer> best = new java.util.HashMap<String, Integer>();
            while (c != null && c.moveToNext()) {
                String id = c.getString(0);
                if (id == null) continue;
                int type = c.getInt(4), fit = suits(type, c.getInt(5) != 0, c.getInt(6) != 0, text);
                if (want.equals("mobile") && type == ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE || want.equals("home") && type == ContactsContract.CommonDataKinds.Phone.TYPE_HOME
                        || want.equals("work") && (type == ContactsContract.CommonDataKinds.Phone.TYPE_WORK || type == ContactsContract.CommonDataKinds.Phone.TYPE_WORK_MOBILE)) fit += 32;
                String[] had = seen.get(id);
                if (had != null) {
                    if (fit > best.get(id)) {
                        had[3] = c.getString(3);
                        best.put(id, fit);
                    }
                    continue;
                }
                if (out.size() >= 40) continue;
                String[] row = {id, c.getString(1), c.getString(2), c.getString(3)};
                seen.put(id, row);
                best.put(id, fit);
                out.add(row);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return out;
    }

    private String contactName(ContentResolver cr, String address) {
        if (address == null || !has(Manifest.permission.READ_CONTACTS)) return null;
        Cursor c = null;
        try {
            Uri u = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(address));
            c = cr.query(u, new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return null;
    }

    private List<String[]> querySms(String q, int g) {
        List<String[]> out = new ArrayList<String[]>();
        Cursor c = null;
        try {
            ContentResolver cr = getContext().getContentResolver();
            android.os.Bundle args = new android.os.Bundle();
            args.putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "body LIKE ?");
            args.putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, new String[]{"%" + q + "%"});
            args.putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "date DESC");
            args.putInt(ContentResolver.QUERY_ARG_LIMIT, 60);
            c = cr.query(Telephony.Sms.CONTENT_URI, new String[]{"address", "body", "date"}, args, null);
            java.util.Map<String, String> names = senderNames;
            while (c != null && c.moveToNext() && out.size() < 60 && g == gen) {
                String address = c.getString(0), body = c.getString(1);
                if (body == null) continue;
                int idx = body.toLowerCase(Locale.ROOT).indexOf(q);
                // % and _ match anything in that query: "50%" means the sign itself
                if (idx < 0 && (q.indexOf('%') >= 0 || q.indexOf('_') >= 0)) continue;
                if (idx > 40) body = "…" + body.substring(idx - 30);
                String name = null;
                if (address != null) {
                    // "" marks "looked up, no contact" (the map can't hold null)
                    String known = names.get(address);
                    if (known == null) {
                        String found = contactName(cr, address);
                        names.put(address, found == null ? "" : found);
                        name = found;
                    } else if (known.length() > 0) {
                        name = known;
                    }
                }
                out.add(new String[]{address, body, String.valueOf(c.getLong(2)), name});
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return out;
    }
}
