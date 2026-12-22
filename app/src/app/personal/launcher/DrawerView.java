package app.personal.launcher;

import android.content.Context;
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

import java.util.ArrayList;
import java.util.List;

/**
 * App drawer. Letters (the default since 5.3) has two views, Letter Wave (a grid whose letters down
 * the side pick out apps) and the Wheel; Chips, Groups and A–Z are the older layouts.
 */
public class DrawerView extends FrameLayout implements Ui.InsetsAware {
    private final HomeSurface surface;
    private final HomeActivity act;
    private final Pal pal;
    private final View dim;
    private final LinearLayout content;
    private final EditText field;
    private final Ui.IconButton modeBtn, moreBtn;
    private final ScrollView scroll;
    private final android.widget.HorizontalScrollView chipScroll;
    private final LinearLayout chips;
    private final LinearLayout header, dock;
    /** Darkens what scrolls beneath the search bar, so no labels show round it. */
    private View fade;
    private boolean bottomBar;
    private View modeSep;
    private int insTop, insBottom, insLeft, insRight, insIme;
    private int chipCat = -1;
    private final LinearLayout list;
    private float progress;
    private boolean dirty = true;
    private String query = "";
    /** The Letters layout is on; its parts, over the same grid and search bar the other layouts use. */
    private boolean lettersOn;
    private Boolean styledFor;
    private final FrameLayout body, fieldBox;
    private final Ui.IconButton mag;
    private final WheelView wheel;
    private final LettersView letters;
    private final View handle;
    /** The grid of every app in Letter Wave, and the letter it shows (0 for none). */
    private Ui.FlowGrid mainGrid;
    private char lit;
    private boolean handleDown;

    /** Behind the drawer: the blurred wallpaper when it is one of Prism's, otherwise the quiet Duskfall backdrop. */
    void backdrop() {
        if (!pal.night) dim.setBackgroundColor(0xC8F4F6FA);
        else if (Scenes.active()) dim.setBackground(new Frost.Backdrop());
        else {
            AuroraSky sky = AuroraSky.plain(getContext());
            sky.setAlpha(0xEB);
            dim.setBackground(sky);
        }
    }

    public DrawerView(Context c, HomeSurface s) {
        super(c);
        surface = s;
        act = HomeActivity.I;
        pal = act.pal;
        setClickable(false);

        dim = new View(c);
        backdrop();
        addView(dim, new FrameLayout.LayoutParams(-1, -1));

        content = new LinearLayout(c);
        content.setOrientation(LinearLayout.VERTICAL);
        addView(content, new FrameLayout.LayoutParams(-1, -1));

        // search pill: magnifier, field, then the layout and more buttons inside the pill
        header = new LinearLayout(c);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        fieldBox = new FrameLayout(c);
        field = new EditText(c);
        if (Fonts.regular() != null) field.setTypeface(Fonts.regular());
        field.setBackground(null);
        field.setSingleLine(true);
        field.setHint("Search apps");
        field.setHintTextColor(pal.text3);
        field.setTextColor(pal.text);
        field.setTextSize(16f);
        field.setPadding(Util.dp(c, 46), 0, Util.dp(c, 54), 0);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setImeOptions(EditorInfo.IME_ACTION_GO);
        fieldBox.addView(field, new FrameLayout.LayoutParams(-1, Util.dp(c, 48)));
        mag = new Ui.IconButton(c, Glyphs.SEARCH, pal.accent, 19f);
        mag.setClickable(false);
        fieldBox.addView(mag, new FrameLayout.LayoutParams(Util.dp(c, 48), Util.dp(c, 48)));
        LinearLayout trail = new LinearLayout(c);
        trail.setOrientation(LinearLayout.HORIZONTAL);
        trail.setGravity(Gravity.CENTER_VERTICAL);
        modeBtn = new Ui.IconButton(c, Glyphs.GRID, pal.text, 21f);
        modeBtn.setContentDescription("Switch layout");
        trail.addView(modeBtn, new LinearLayout.LayoutParams(Util.dp(c, 42), Util.dp(c, 48)));
        View sep = new View(c);
        modeSep = sep;
        sep.setBackgroundColor(pal.night ? 0x33FFFFFF : 0x22000000);
        LinearLayout.LayoutParams sepLp = new LinearLayout.LayoutParams(Util.dp(c, 1), Util.dp(c, 22));
        sepLp.leftMargin = Util.dp(c, 2);
        sepLp.rightMargin = Util.dp(c, 2);
        trail.addView(sep, sepLp);
        moreBtn = new Ui.IconButton(c, Glyphs.MORE, pal.text, 21f);
        moreBtn.setContentDescription("More");
        trail.addView(moreBtn, new LinearLayout.LayoutParams(Util.dp(c, 42), Util.dp(c, 48)));
        FrameLayout.LayoutParams trLp = new FrameLayout.LayoutParams(-2, -2, Gravity.END | Gravity.CENTER_VERTICAL);
        trLp.rightMargin = Util.dp(c, 4);
        fieldBox.addView(trail, trLp);
        header.addView(fieldBox, new LinearLayout.LayoutParams(0, Util.dp(c, 48), 1f));

        chipScroll = new android.widget.HorizontalScrollView(c);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        chips = new LinearLayout(c);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chipScroll.addView(chips, new FrameLayout.LayoutParams(-2, -2));

        body = new FrameLayout(c);
        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        scroll.setClipToPadding(false);
        list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        // a few apps sit in the middle of the room there is, within reach; more than fit scroll as usual
        scroll.setFillViewport(true);
        list.setGravity(Gravity.CENTER_VERTICAL);
        scroll.addView(list, new FrameLayout.LayoutParams(-1, -2));
        body.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        wheel = new WheelView(c, new WheelView.Listener() {
            @Override
            public void onApp(AppEntry e, AppIconView icon) {
                hideKeyboard();
                LauncherApp.I.apps.launch(e, icon);
            }

            @Override
            public void onAppMenu(AppEntry e, View row, AppIconView icon) {
                Util.longPress(row);
                hideKeyboard();
                surface.showMenu(icon, surface.appEntries(e, icon, false, true));
            }

            @Override
            public void onPrivate() {
                AppRepo r = LauncherApp.I.apps;
                Util.tick(wheel);
                boolean lock = !r.privateLocked();
                if (!r.setPrivateLocked(lock)) {
                    Util.toast(getContext(), "Android didn’t let Prism " + (lock ? "lock" : "unlock") + " the private space");
                }
            }

            @Override
            public void onRow(int row, boolean byLetters) {
                if (byLetters || letters.touching() || wheel.getVisibility() != VISIBLE) return;
                AppEntry e = wheel.isPrivateRow(row) ? null : wheel.at(row);
                letters.show(e == null ? 0 : LettersView.letterOf(e.label));
            }
        });
        wheel.setVisibility(GONE);
        body.addView(wheel, new FrameLayout.LayoutParams(-1, -1));
        letters = new LettersView(c, new LettersView.Listener() {
            @Override
            public void onLetter(char l) {
                stopHello();
                if (wheel.getVisibility() == VISIBLE) {
                    int row = wheel.firstOf(l);
                    if (row >= 0) wheel.spin(row, true);
                } else {
                    removeCallbacks(unlight);
                    light(l);
                }
            }

            @Override
            public void onLift() {
                if (wheel.getVisibility() != VISIBLE) postDelayed(unlight, 1600);
            }
        });
        letters.setVisibility(GONE);
        body.addView(letters, new FrameLayout.LayoutParams(Util.dp(c, 70), -1, Gravity.END));
        handle = new View(c) {
            private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onDraw(android.graphics.Canvas k) {
                float w = Util.dpf(getContext(), 44f), h = Util.dpf(getContext(), 4f), x = (getWidth() - w) / 2f, y = (getHeight() - h) / 2f;
                p.setColor(0x80FFFFFF);
                k.drawRoundRect(x, y, x + w, y + h, h / 2f, h / 2f, p);
            }
        };
        handle.setContentDescription("Close the app drawer");
        handle.setVisibility(GONE);
        handle.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                surface.closeDrawer();
            }
        });
        body.addView(handle, new FrameLayout.LayoutParams(Util.dp(c, 120), Util.dp(c, HANDLE_DP), Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        body.addOnLayoutChangeListener(new OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (b - t != ob - ot) placeLetters();
            }
        });

        fade = new View(c);
        android.graphics.drawable.GradientDrawable dark = new android.graphics.drawable.GradientDrawable();
        dark.setOrientation(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM);
        dark.setColors(new int[]{0x00030610, 0xE0030610, 0xF5030610, 0xF5030610}, new float[]{0f, 0.28f, 0.45f, 1f});
        fade.setBackground(dark);
        fade.setVisibility(GONE);
        body.addView(fade, new FrameLayout.LayoutParams(-1, 0, Gravity.BOTTOM));
        // at the bottom, over the scrolling apps: the chips, then the search bar (style() gives them their glass)
        dock = new LinearLayout(c);
        dock.setOrientation(LinearLayout.VERTICAL);
        body.addView(dock, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        dock.addOnLayoutChangeListener(new OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (b - t != ob - ot) post(new Runnable() {
                    @Override
                    public void run() {
                        applyInsets();
                    }
                });
            }
        });
        content.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
        applyLayout();

        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int d) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int d) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                String q = AppEntry.fold(e.toString().trim());
                if (q.equals(query)) return;
                query = q;
                // fast typing redraws once, not once per letter
                removeCallbacks(filterRun);
                postDelayed(filterRun, q.length() == 0 ? 0 : 70);
            }
        });
        field.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent ev) {
                List<AppEntry> r = filtered();
                if (!r.isEmpty()) {
                    hideKeyboard();
                    LauncherApp.I.apps.launch(r.get(0), null);
                    surface.closeDrawer();
                }
                return true;
            }
        });
        modeBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.tick(v);
                if (lettersOn) switchView();
                else showHidden(chipCat != HIDDEN_CHIP);
            }
        });
        moreBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                showMore();
            }
        });
        setVisibility(INVISIBLE);
    }

    // ---------------------------------------------------------------- Letters: Letter Wave and the Wheel

    private static final float HANDLE_DP = 28f;

    /** Whether the drawer opens and closes the way the Letters layout does (see HomeSurface). */
    boolean lettersLayout() {
        return LauncherApp.I.prefs.drawerMode() == Prefs.DRAWER_WAVE;
    }

    /** The eye in the search bar: only the hidden apps, or every app again. */
    private void showHidden(boolean on) {
        chipCat = on ? HIDDEN_CHIP : -1;
        rebuild();
        scroll.scrollTo(0, 0);
        fadeIn();
    }

    /** Shows or hides the eye. It takes the place of the pills when Hidden Apps would be the only one beside All. */
    private void eye(boolean show) {
        if (lettersOn) return;
        Context c = getContext();
        boolean on = show && chipCat == HIDDEN_CHIP;
        modeBtn.setVisibility(show ? VISIBLE : GONE);
        modeBtn.set(on ? Glyphs.EYE : Glyphs.EYEOFF, false);
        modeBtn.setColor(on ? 0xFFD6F6F2 : pal.text2);
        modeBtn.setBackground(on ? new android.graphics.drawable.InsetDrawable(Gfx.round(0x33BFEDE6, Util.dpf(c, Aurora.R_BTN)), Util.dp(c, 2), Util.dp(c, 5), Util.dp(c, 2), Util.dp(c, 5)) : null);
        modeBtn.setPadding(0, 0, 0, 0);
        modeBtn.setContentDescription(on ? "Show all apps" : "Show hidden apps");
        field.setHint(on ? "Hidden apps" : "Search apps");
        field.setPadding(Util.dp(c, 46), 0, Util.dp(c, show ? 102 : 54), 0);
    }

    /** From Letter Wave to the Wheel or back, remembered for next time. */
    private void switchView() {
        Prefs p = LauncherApp.I.prefs;
        boolean toWheel = !p.drawerWheel();
        p.setDrawerWheel(toWheel);
        stopHello();
        removeCallbacks(unlight);
        // the place in the list carries over: a lit letter becomes the wheel's, and the wheel's app is scrolled to
        char at = letters.chosen();
        AppEntry was = wheel.at(wheel.current());
        rebuild();
        if (toWheel) {
            int row = at == 0 ? 0 : wheel.firstOf(at);
            wheel.jump(Math.max(0, row));
            LauncherApp.I.icons.prewarm(LauncherApp.I.apps.visible());
        } else {
            letters.show((char) 0);
            scroll.scrollTo(0, 0);
            if (was != null && query.length() == 0 && mainGrid != null) {
                final int i = LauncherApp.I.apps.visible().indexOf(was);
                if (i > 0) post(new Runnable() {
                    @Override
                    public void run() {
                        reveal(i, false);
                    }
                });
            }
        }
        View in = wheel.getVisibility() == VISIBLE ? wheel : scroll;
        in.animate().cancel();
        if (Moon.motion()) {
            in.setAlpha(0f);
            in.setScaleX(0.95f);
            in.setScaleY(0.95f);
            in.animate().alpha(1f).setDuration(400).start();
            in.animate().scaleX(1f).scaleY(1f).setDuration(500).setInterpolator(Moon.FLOAT).start();
        }
    }

    /** The search bar and the parts round the list, in the Letters layout's glass or the other layouts' look. */
    private void style() {
        boolean on = lettersLayout();
        lettersOn = on;
        if (styledFor != null && styledFor == on) return;
        styledFor = on;
        Context c = getContext();
        // one bar in every layout: in Letters the dock is it, elsewhere the field is, with the chips loose above
        int pad = on ? Util.dp(c, 5) : 0;
        dock.setBackground(on ? Glass.bar(c, 16f) : null);
        dock.setClickable(on);
        dock.setPadding(pad, pad, pad, pad);
        styleField();
        field.setTextSize(on ? 17f : 16f);
        field.setPadding(Util.dp(c, 46), 0, Util.dp(c, on ? 102 : 54), 0);
        field.setHint("Search apps");
        modeBtn.setColor(pal.text);
        mag.setColor(pal.night ? 0xFFD6F6F2 : pal.accent);
        modeBtn.setVisibility(on ? VISIBLE : GONE);
        modeSep.setVisibility(GONE);
        modeBtn.setBackground(on ? Gfx.round(0x1AFFFFFF, Util.dpf(c, Aurora.R_BTN)) : null);
        modeBtn.setLayoutParams(new LinearLayout.LayoutParams(Util.dp(c, on ? 46 : 42), Util.dp(c, on ? 46 : 48)));
        letters.setVisibility(on ? VISIBLE : GONE);
        handle.setVisibility(on ? VISIBLE : GONE);
        if (!on) wheel.setVisibility(GONE);
        scroll.setVisibility(VISIBLE);
        applyInsets();
    }

    /** In the glass bar the field needs no panel of its own; at the top of the drawer it is the bar. */
    private void styleField() {
        Context c = getContext();
        if (lettersOn) fieldBox.setBackground(bottomBar ? null : Glass.panel(c, 16f));
        else fieldBox.setBackground(pal.night ? Glass.bar(c, 16f) : Gfx.pill(c, pal.field));
    }

    /** Which of the two views shows, and what is in the Wheel. The grid was built just before. */
    private void showViews(List<AppEntry> found) {
        boolean wantWheel = lettersOn && LauncherApp.I.prefs.drawerWheel();
        boolean searching = query.length() > 0;
        AppRepo r = LauncherApp.I.apps;
        List<AppEntry> all = r.visible();
        int hit = -1;
        if (wantWheel) {
            wheel.setApps(all, r.showPrivateSpace() ? (r.privateLocked() ? "Private · Locked" : "Private · Unlocked") : null, r.privateApps());
            // the wheel turns to the best match; a search that finds only hidden apps, or nothing, shows as a list
            if (searching && !found.isEmpty()) hit = wheel.rowOf(found.get(0));
        }
        boolean showWheel = wantWheel && wheel.count() > 0 && (!searching || hit >= 0);
        wheel.setVisibility(showWheel ? VISIBLE : GONE);
        scroll.setVisibility(showWheel ? INVISIBLE : VISIBLE);
        if (lettersOn) {
            modeBtn.set(wantWheel ? Glyphs.GRID : Glyphs.LIST, false);
            modeBtn.setContentDescription(wantWheel ? "Show as Letter Wave" : "Show as Wheel");
            letters.setUsed(LettersView.of(all));
            placeLetters();
        }
        if (showWheel) {
            if (hit >= 0) wheel.spin(hit, false);
            AppEntry e = wheel.isPrivateRow(wheel.current()) ? null : wheel.at(wheel.current());
            if (hit < 0) letters.show(e == null ? 0 : LettersView.letterOf(e.label));
        }
    }

    /** Fits the letters and the Wheel between the top of the screen and the search bar (or the keyboard). */
    private void placeLetters() {
        if (!lettersOn || body.getHeight() == 0) return;
        Context c = getContext();
        int under = Math.max(insBottom, insIme);
        int bottom = body.getHeight() - (bottomBar ? dock.getHeight() + under + Util.dp(c, 16) : under);
        boolean typing = insIme > insBottom + Util.dp(c, 80);
        letters.setVisibility(typing || query.length() > 0 && wheel.getVisibility() != VISIBLE ? INVISIBLE : VISIBLE);
        letters.setArea(Util.dp(c, 16), bottom - Util.dp(c, 22));
        int right = Util.dp(c, 70);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) wheel.getLayoutParams();
        int under2 = body.getHeight() - bottom;
        if (lp.rightMargin != right || lp.bottomMargin != under2) {
            lp.rightMargin = right;
            lp.bottomMargin = under2;
            wheel.setLayoutParams(lp);
        }
        // the middle of what can be seen of the screen, status bar included
        wheel.setCentre((bottom - (bottomBar ? insTop : 0)) / 2);
        // the letters have a column of their own, except while a search's results use the width
        int l = Util.dp(c, 12), r = query.length() > 0 ? l : Util.dp(c, 62);
        if (scroll.getPaddingLeft() != l || scroll.getPaddingRight() != r) scroll.setPadding(l, scroll.getPaddingTop(), r, scroll.getPaddingBottom());
    }

    private final Runnable unlight = new Runnable() {
        @Override
        public void run() {
            light((char) 0);
            letters.show((char) 0);
        }
    };

    /** Letter Wave: apps under this letter grow a little and the rest fade back; 0 brings them all back. */
    private void light(char l) {
        if (lit == l) return;
        lit = l;
        if (mainGrid == null) return;
        int first = -1, top = scroll.getScrollY() - scroll.getHeight(), bottom = scroll.getScrollY() + 2 * scroll.getHeight();
        boolean move = Moon.motion() && progress > 0.5f;
        for (int i = 0; i < mainGrid.getChildCount(); i++) {
            View v = mainGrid.getChildAt(i);
            boolean mine = l != 0 && v instanceof AppIconView && ((AppIconView) v).entry != null
                    && LettersView.letterOf(((AppIconView) v).entry.label) == l;
            if (mine && first < 0) first = i;
            float a = l == 0 || mine ? 1f : 0.28f, s = l == 0 ? 1f : mine ? 1.08f : 0.95f;
            int y = mainGrid.getTop() + v.getTop();
            if (move && y < bottom && y + v.getHeight() > top) {
                v.animate().alpha(a).scaleX(s).scaleY(s).setDuration(380).setInterpolator(Moon.FLOAT).start();
            } else {
                v.animate().cancel();
                v.setAlpha(a);
                v.setScaleX(s);
                v.setScaleY(s);
            }
        }
        if (first >= 0) reveal(first, move);
    }

    private android.animation.ValueAnimator scrollAnim;

    /** Scrolls the grid, if it has to, so that app {@code i} is on screen. */
    private void reveal(int i, boolean move) {
        if (mainGrid == null || i >= mainGrid.getChildCount()) return;
        View v = mainGrid.getChildAt(i);
        int top = mainGrid.getTop() + v.getTop(), bottom = top + v.getHeight();
        int seen = scroll.getHeight() - scroll.getPaddingTop() - scroll.getPaddingBottom();
        int now = scroll.getScrollY(), max = Math.max(0, list.getHeight() - seen);
        // a row's room below too, so a letter with several rows of apps shows more than its first
        int to = top < now ? top : bottom + v.getHeight() > now + seen ? bottom + v.getHeight() - seen : now;
        to = Util.clampi(to, 0, max);
        if (scrollAnim != null) scrollAnim.cancel();
        if (to == now) return;
        if (!move) {
            scroll.scrollTo(0, to);
            return;
        }
        scrollAnim = android.animation.ValueAnimator.ofInt(now, to);
        scrollAnim.setDuration(320);
        scrollAnim.setInterpolator(new android.view.animation.DecelerateInterpolator(2f));
        scrollAnim.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(android.animation.ValueAnimator a) {
                scroll.scrollTo(0, (Integer) a.getAnimatedValue());
            }
        });
        scrollAnim.start();
    }

    /** The first time Letter Wave opens after Prism starts, a wave runs down the letters by itself. */
    private static boolean greeted;
    private int helloStep = -1;
    private static final int[] HELLO = {1, 4, 7, 12, 15, 18};
    private final Runnable hello = new Runnable() {
        @Override
        public void run() {
            if (helloStep < 0) return;
            if (helloStep >= HELLO.length || progress < 0.02f || wheel.getVisibility() == VISIBLE) {
                stopHello();
                if (lit == 0 && wheel.getVisibility() != VISIBLE) letters.show((char) 0);
                return;
            }
            letters.show(letters.nearAlphabet(HELLO[helloStep++]));
            postDelayed(this, helloStep == HELLO.length ? 950 : 170);
        }
    };

    private void startHello() {
        if (greeted || !lettersOn || !Moon.motion() || wheel.getVisibility() == VISIBLE || query.length() > 0) return;
        greeted = true;
        helloStep = 0;
        postDelayed(hello, 500);
    }

    private void stopHello() {
        helloStep = -1;
        removeCallbacks(hello);
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
            // a pull down from the handle closes the drawer wherever the list stands
            handleDown = lettersOn && e.getY() < insTop + Util.dp(getContext(), HANDLE_DP + 6);
        }
        return super.dispatchTouchEvent(e);
    }

    // ---------------------------------------------------------------- menu

    private void showMore() {
        final Prefs p = LauncherApp.I.prefs;
        Sheet s = new Sheet(getContext(), "App Drawer");
        final int next = nextMode(p.drawerMode());
        s.row(next == Prefs.DRAWER_ALPHA ? Glyphs.LIST : Glyphs.GRID, "Show as " + MODE_NAMES[next], null, false, new Runnable() {
            @Override
            public void run() {
                p.setDrawerMode(next);
                rebuild();
                scroll.scrollTo(0, 0);
            }
        });
        int hidden = LauncherApp.I.apps.hiddenApps().size();
        s.row(Glyphs.EYEOFF, "Hidden Apps", hidden == 0 ? "None hidden" : hidden + " hidden", false, new Runnable() {
            @Override
            public void run() {
                act.pushPane(new HiddenAppsPane(getContext()));
            }
        });
        final AppRepo repo = LauncherApp.I.apps;
        if (repo.hasPrivateSpace()) {
            final boolean shown = p.privateShown();
            s.row(shown ? Glyphs.EYEOFF : Glyphs.EYE, shown ? "Hide Private Space" : "Show Private Space",
                    shown ? "Remove it from the drawer" : "Show it at the end of the drawer", false, new Runnable() {
                @Override
                public void run() {
                    // hiding also locks it, so it isn't left open out of sight
                    if (shown && !repo.privateLocked()) repo.setPrivateLocked(true);
                    p.setPrivateShown(!shown);
                    rebuild();
                }
            });
        }
        s.row(Glyphs.SLIDERS, "Launcher Settings", null, false, new Runnable() {
            @Override
            public void run() {
                act.openSettings();
            }
        });
        s.show();
    }

    // ---------------------------------------------------------------- lifecycle

    public void setProgress(float p) {
        progress = p;
        // Letters: the backdrop comes first and the apps after it, from further down
        boolean l = lettersLayout();
        dim.setAlpha(l ? Math.min(1f, 2.4f * p) : p);
        float a = Util.clamp(l ? (p - 0.3f) / 0.7f : p * 1.25f, 0f, 1f);
        content.setAlpha(a);
        float ty = (1f - p) * Util.dpf(getContext(), l ? 170f : 90f);
        content.setTranslationY(ty);
        setVisibility(p <= 0.001f ? INVISIBLE : VISIBLE);
        wave(p);
    }

    private boolean waved;

    /** Rows rise in a short wave as the drawer opens: the lower a row sits, the further it trails. */
    private void wave(float p) {
        float e = 1f - Util.clamp(p, 0f, 1f);
        if (lettersOn || !LauncherApp.I.prefs.drawerWave() || e < 0.004f || !android.animation.ValueAnimator.areAnimatorsEnabled()) e = 0f;
        if (e == 0f && !waved) return;
        waved = e > 0f;
        int h = scroll.getHeight();
        if (h <= 0) return;
        int sy = scroll.getScrollY();
        float shift = Util.dpf(getContext(), 56f) * e * e;
        for (int i = 0; i < list.getChildCount(); i++) {
            View ch = list.getChildAt(i);
            if (ch instanceof Ui.FlowGrid) {
                android.view.ViewGroup g = (android.view.ViewGroup) ch;
                for (int k = 0; k < g.getChildCount(); k++) {
                    View v = g.getChildAt(k);
                    float rel = Util.clamp((ch.getTop() + v.getTop() - sy) / (float) h, 0f, 1f);
                    v.setTranslationY(rel * shift);
                }
            } else {
                float rel = Util.clamp((ch.getTop() - sy) / (float) h, 0f, 1f);
                ch.setTranslationY(rel * shift);
            }
        }
    }

    public void onOpening() {
        if (dirty) rebuild();
        scroll.scrollTo(0, 0);
        startHello();
    }

    public void onOpened() {
        Haptics.drawerTop(this);
    }

    public void onClosed() {
        // only our own keyboard: search may have just opened its own
        if (field.hasFocus()) hideKeyboard();
        if (field.getText().length() > 0) field.setText("");
        field.clearFocus();
        scroll.scrollTo(0, 0);
        if (lettersOn) {
            stopHello();
            removeCallbacks(unlight);
            unlight.run();
            wheel.jump(0);
        }
        if (chipCat != -1) {
            chipCat = -1;
            dirty = true;
            removeCallbacks(lazyRebuild);
            postDelayed(lazyRebuild, 600);
        }
        chipScroll.scrollTo(0, 0);
    }

    public boolean hasQuery() {
        return field.hasFocus() || field.getText().length() > 0;
    }

    /** The launcher went to the background: a finished search should not greet you on return. */
    public void onLeave() {
        if (field.getText().length() > 0) {
            field.setText("");
            field.clearFocus();
            hideKeyboard();
        }
    }

    public boolean onBack() {
        if (field.hasFocus() || field.getText().length() > 0) {
            hideKeyboard();
            field.setText("");
            field.clearFocus();
            return true;
        }
        return false;
    }

    public boolean atTop() {
        if (handleDown) return true;
        return wheel.getVisibility() == VISIBLE ? wheel.atTop() : scroll.getScrollY() <= 0;
    }

    public void hideKeyboard() {
        InputMethodManager im = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(field.getWindowToken(), 0);
    }

    @Override
    public void onInsets(int top, int bottom, int left, int right, int ime) {
        insTop = top;
        insBottom = bottom;
        insLeft = left;
        insRight = right;
        insIme = ime;
        applyInsets();
    }

    /** Puts search and the chips at the top, or in the glass dock at the bottom (a setting). */
    public void applyLayout() {
        bottomBar = LauncherApp.I.prefs.drawerSearchBottom();
        Context c = getContext();
        if (header.getParent() != null) ((android.view.ViewGroup) header.getParent()).removeView(header);
        if (chipScroll.getParent() != null) ((android.view.ViewGroup) chipScroll.getParent()).removeView(chipScroll);
        if (bottomBar) {
            chips.setPadding(0, 0, 0, Util.dp(c, 5));
            header.setPadding(0, 0, 0, 0);
            dock.addView(chipScroll, new LinearLayout.LayoutParams(-1, -2));
            dock.addView(header, new LinearLayout.LayoutParams(-1, -2));
            dock.setVisibility(VISIBLE);
        } else {
            chips.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 2), Util.dp(c, Aurora.PAD_DP - 8), Util.dp(c, 6));
            header.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 8), Util.dp(c, Aurora.PAD_DP), Util.dp(c, 8));
            content.addView(header, 0, new LinearLayout.LayoutParams(-1, -2));
            content.addView(chipScroll, 1, new LinearLayout.LayoutParams(-1, -2));
            dock.setVisibility(GONE);
        }
        if (styledFor != null) styleField();
        dirty = true;
        if (progress > 0.001f) rebuild();
        applyInsets();
    }

    /** Height of what sits at the bottom of the open drawer, above the inset (the search bar, if it is there). */
    int bottomBarHeight() {
        return bottomBar ? dock.getHeight() + Util.dp(getContext(), lettersOn ? 16 : 14) : Util.dp(getContext(), 16);
    }

    private void applyInsets() {
        Context c = getContext();
        content.setPadding(insLeft, insTop, insRight, 0);
        int under = Math.max(insBottom, insIme);
        if (bottomBar) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) dock.getLayoutParams();
            // the same place as the dock on Home: 20dp in from the sides, 14dp up (Letters: 14 and 16, as drawn for it)
            int m = Util.dp(c, lettersOn ? 14 : Aurora.PAD_DP), bm = under + Util.dp(c, lettersOn ? 16 : 14);
            if (lp.leftMargin != m || lp.bottomMargin != bm) {
                lp.leftMargin = m;
                lp.rightMargin = m;
                lp.bottomMargin = bm;
                dock.setLayoutParams(lp);
            }
            FrameLayout.LayoutParams fl = (FrameLayout.LayoutParams) fade.getLayoutParams();
            int fh = dock.getHeight() + bm + Util.dp(c, lettersOn ? 8 : 34);
            if (fl.height != fh) {
                fl.height = fh;
                fade.setLayoutParams(fl);
            }
            // the last row can scroll clear of the dock
            int pb = dock.getHeight() + bm + Util.dp(c, 14);
            setScrollPadding(Util.dp(c, lettersOn ? 4 : 10), pb);
        } else {
            setScrollPadding(0, under + Util.dp(c, 24));
        }
        fade.setVisibility(bottomBar && pal.night ? VISIBLE : GONE);
        // in Letters the grid stops below the handle rather than sliding under it
        FrameLayout.LayoutParams slp = (FrameLayout.LayoutParams) scroll.getLayoutParams();
        int handleRoom = lettersOn ? Util.dp(c, HANDLE_DP) : 0;
        if (slp.topMargin != handleRoom) {
            slp.topMargin = handleRoom;
            scroll.setLayoutParams(slp);
        }
        placeLetters();
    }

    private void setScrollPadding(int top, int bottom) {
        int l = lettersOn ? scroll.getPaddingLeft() : 0, r = lettersOn ? scroll.getPaddingRight() : 0;
        if (scroll.getPaddingBottom() != bottom || scroll.getPaddingTop() != top || scroll.getPaddingLeft() != l || scroll.getPaddingRight() != r) {
            scroll.setPadding(l, top, r, bottom);
        }
    }

    private final Runnable filterRun = new Runnable() {
        @Override
        public void run() {
            rebuild();
            scroll.scrollTo(0, 0);
        }
    };

    /** Icon views are reused between rebuilds (filtering, switching category); cleared when apps change. */
    private final java.util.Map<AppEntry, AppIconView> iconCache = new java.util.HashMap<AppEntry, AppIconView>();

    private final Runnable lazyRebuild = new Runnable() {
        @Override
        public void run() {
            if (dirty && progress <= 0.001f) rebuild();
        }
    };

    public void reload() {
        dirty = true;
        iconCache.clear();
        if (progress > 0.001f) {
            rebuild();
        } else {
            // build ahead of time while closed, so the swipe up never waits on it
            removeCallbacks(lazyRebuild);
            postDelayed(lazyRebuild, 600);
        }
    }

    // ---------------------------------------------------------------- content

    private List<AppEntry> filtered() {
        // hidden apps stay out of the list, but searching by name still finds them
        if (query.length() == 0) return LauncherApp.I.apps.visible();
        List<AppEntry> all = LauncherApp.I.apps.all();
        // best tier first; within a tier, keep alphabetical order
        List<List<AppEntry>> tiers = new ArrayList<List<AppEntry>>();
        for (int i = 0; i <= 5; i++) tiers.add(new ArrayList<AppEntry>());
        for (AppEntry e : all) {
            int m = e.match(query);
            if (m > 0) tiers.get(m).add(e);
        }
        List<AppEntry> out = new ArrayList<AppEntry>();
        for (int i = 5; i >= 1; i--) out.addAll(tiers.get(i));
        return out;
    }

    private View everywhereButton() {
        Context c = getContext();
        final String q = field.getText().toString().trim();
        LinearLayout r = Rows.row(c, pal, Glyphs.SEARCH, "Search everywhere for “" + q + "”", "Messages, settings, files and the web", false);
        r.setBackground(Gfx.glassCard(c, pal, Aurora.R_CARD));
        Ui.pressable(r);
        r.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                field.clearFocus();
                surface.closeDrawer();
                surface.openSearchWith(q);
            }
        });
        return r;
    }

    private LinearLayout.LayoutParams everywhereLp() {
        LinearLayout.LayoutParams lp = cardLp();
        lp.topMargin = Util.dp(getContext(), 14);
        return lp;
    }

    /** Crossfades the list after a layout or category change. */
    private void fadeIn() {
        list.setAlpha(0f);
        list.setTranslationY(Util.dpf(getContext(), 8f));
        list.animate().alpha(1f).translationY(0f).setDuration(200)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
    }

    private AppIconView iconFor(final AppEntry e) {
        AppIconView cached = iconCache.get(e);
        if (cached != null) {
            if (cached.getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) cached.getParent()).removeView(cached);
            cached.animate().cancel();
            cached.setTranslationY(0f);
            cached.setAlpha(1f);
            cached.setScaleX(1f);
            cached.setScaleY(1f);
            return cached;
        }
        final AppIconView v = new AppIconView(getContext());
        v.setShine(true);
        v.setForm(IconStore.GLASS);
        iconCache.put(e, v);
        v.bind(e, true);
        v.setLabelStyle(pal.text, pal.night);
        v.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                hideKeyboard();
                LauncherApp.I.apps.launch(e, v);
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

    /** The drawer's icons are drawn a little smaller than Home's (5.0). */
    static final float ICON_SCALE = 0.88f;
    /** The chip that shows your hidden apps. */
    private static final int HIDDEN_CHIP = -2;
    /** Names of the layouts, by Prefs.DRAWER_*. */
    static final String[] MODE_NAMES = {"Groups", "A–Z", "Chips", "Letters"};

    /** The next layout for the drawer's menu: Letters, Chips, Groups (when categories are on), A–Z. */
    private static int nextMode(int m) {
        boolean cats = LauncherApp.I.prefs.drawerCategories();
        if (m == Prefs.DRAWER_CHIPS) return cats ? Prefs.DRAWER_CATEGORIES : Prefs.DRAWER_ALPHA;
        if (m == Prefs.DRAWER_CATEGORIES) return Prefs.DRAWER_ALPHA;
        if (m == Prefs.DRAWER_ALPHA) return Prefs.DRAWER_WAVE;
        return Prefs.DRAWER_CHIPS;
    }

    private Ui.FlowGrid grid(List<AppEntry> apps) {
        Context c = getContext();
        int cols = LauncherApp.I.prefs.drawerColumns();
        float scale = ICON_SCALE;
        if (lettersOn || IconStore.twoTone()) {
            // as large as Home's, unless the column (narrower beside the letters) has no room for that
            float cell = (getResources().getDisplayMetrics().widthPixels - Util.dp(c, lettersOn ? 74 : 12)) / (float) cols;
            float art = LauncherApp.I.icons.sizePx * (IconStore.twoTone() ? 0.78f : 0.91f);
            scale = Math.min(lettersOn ? 1f : ICON_SCALE, (cell - Util.dp(c, 6)) / art);
        }
        int cellH = Math.round(LauncherApp.I.icons.sizePx * scale) + Util.dp(c, 34);
        Ui.FlowGrid g = new Ui.FlowGrid(c, cols, cellH);
        for (AppEntry e : apps) {
            AppIconView v = iconFor(e);
            v.setArtScale(scale);
            g.addView(v);
        }
        return g;
    }

    private void rebuild() {
        dirty = false;
        style();
        List<AppEntry> apps = filtered();
        mainGrid = null;
        lit = 0;
        buildList(apps);
        showViews(apps);
    }

    private void buildList(List<AppEntry> apps) {
        Context c = getContext();
        list.removeAllViews();
        // Groups needs categories; without them it shows as Chips (All and Hidden Apps)
        boolean cats = LauncherApp.I.prefs.drawerCategories();
        int mode = LauncherApp.I.prefs.drawerMode();
        if (!cats && mode == Prefs.DRAWER_CATEGORIES) mode = Prefs.DRAWER_CHIPS;
        if ((!cats && chipCat >= 0) || mode == Prefs.DRAWER_ALPHA || mode == Prefs.DRAWER_WAVE) chipCat = -1;
        boolean searching = query.length() > 0;
        // search results stay at the top, so they don't move about as you type
        list.setGravity(searching ? Gravity.TOP : Gravity.CENTER_VERTICAL);
        if (apps.isEmpty()) {
            chipScroll.setVisibility(GONE);
            eye(!searching && chipCat == HIDDEN_CHIP);
            TextView t = Ui.text(c, searching ? "No apps match “" + field.getText().toString().trim() + "”" : "No apps", 15f, pal.text2, null);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Util.dp(c, 48), 0, 0);
            list.addView(t, new LinearLayout.LayoutParams(-1, -2));
            if (searching) list.addView(everywhereButton(), everywhereLp());
            return;
        }
        buildChips(apps, searching);
        if (searching) {
            list.addView(card(null, apps), cardLp());
            list.addView(everywhereButton(), everywhereLp());
            return;
        }
        // a chip's apps float like All's, with no card behind them (5.2.1; the private space keeps its card)
        if (chipCat == HIDDEN_CHIP) {
            list.addView(grid(LauncherApp.I.apps.hiddenApps()), gridLp());
            return;
        }
        if (chipCat >= 0) {
            List<AppEntry> sub = new ArrayList<AppEntry>();
            for (AppEntry e : apps) if (e.category == chipCat) sub.add(e);
            list.addView(grid(sub), gridLp());
            return;
        }
        if (mode == Prefs.DRAWER_CATEGORIES) {
            for (int cat = 0; cat < Categories.NAMES.length; cat++) {
                List<AppEntry> sub = new ArrayList<AppEntry>();
                for (AppEntry e : apps) if (e.category == cat) sub.add(e);
                if (sub.isEmpty()) continue;
                list.addView(card(Categories.NAMES[cat], sub), cardLp());
            }
        } else {
            Ui.FlowGrid g = grid(apps);
            if (lettersOn) mainGrid = g;
            list.addView(g, gridLp());
        }
        if (LauncherApp.I.apps.showPrivateSpace()) {
            final View pc = privateCard();
            list.addView(pc, cardLp());
            int now = LauncherApp.I.apps.privateLocked() ? 0 : 1;
            if (privState == 0 && now == 1 && progress > 0.5f) {
                // just unlocked with the drawer open: the space sits at the very end, mostly below
                // the fold, so bring its apps up into view
                scroll.post(new Runnable() {
                    @Override
                    public void run() {
                        int y = pc.getTop() - Util.dp(getContext(), 10);
                        if (y > scroll.getScrollY()) scroll.smoothScrollTo(0, y);
                    }
                });
            }
            privState = now;
        }
    }

    /** The private space's state when the list was last built: -1 not shown, 0 locked, 1 open. */
    private int privState = -1;

    /** The private space: its apps when unlocked, and a button to lock or unlock it. */
    private View privateCard() {
        final Context c = getContext();
        final AppRepo r = LauncherApp.I.apps;
        final boolean locked = r.privateLocked();
        // folded: just the header, apps hidden but the space still unlocked
        final boolean min = !locked && LauncherApp.I.prefs.privateMin();
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Gfx.glassCard(c, pal, Aurora.R_CARD));
        card.setPadding(Util.dp(c, 4), Util.dp(c, 4), Util.dp(c, 4), Util.dp(c, 6));
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Util.dp(c, 14), Util.dp(c, 8), Util.dp(c, 8), Util.dp(c, locked || min ? 4 : 2));
        Ui.IconButton g = new Ui.IconButton(c, Glyphs.EYEOFF, pal.text2, 16f);
        g.setClickable(false);
        head.addView(g, new LinearLayout.LayoutParams(Util.dp(c, 20), Util.dp(c, 20)));
        int count = locked ? 0 : r.privateApps().size();
        TextView t = Ui.text(c, locked ? "Private · Locked" : min && count > 0 ? "Private · " + count : "Private",
                15f, pal.text, Ui.semibold());
        // alone on its side of the row, it shrinks rather than touch the button
        if (locked) Ui.oneLine(t);
        LinearLayout.LayoutParams tl = locked ? new LinearLayout.LayoutParams(0, -2, 1f) : new LinearLayout.LayoutParams(-2, -2);
        tl.leftMargin = Util.dp(c, 8);
        head.addView(t, tl);
        if (!locked) {
            // tap the header to fold the space down or open it again
            Ui.IconButton chev = new Ui.IconButton(c, Glyphs.CHEVRON, pal.text3, 14f);
            chev.setClickable(false);
            chev.setRotation(min ? 0f : 90f);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(Util.dp(c, 16), Util.dp(c, 20));
            cl.leftMargin = Util.dp(c, 6);
            head.addView(chev, cl);
            head.setContentDescription(min ? "Private, minimized. Tap to show apps" : "Private. Tap to minimize");
            Ui.pressable(head);
            head.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    Util.tick(v);
                    LauncherApp.I.prefs.setPrivateMin(!min);
                    rebuild();
                }
            });
        }
        if (!locked) head.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView btn = Ui.text(c, locked ? "Unlock" : "Lock", 13.5f, locked ? pal.onAccent : pal.text, Ui.medium());
        btn.setPadding(Util.dp(c, 18), Util.dp(c, 7), Util.dp(c, 18), Util.dp(c, 7));
        btn.setMinHeight(Util.dp(c, 44));
        btn.setGravity(Gravity.CENTER);
        // Duskfall: 12dp corners like every button and chip; the main one filled, the quiet one white 6%
        btn.setBackground(locked ? Gfx.round(pal.accent, Util.dpf(c, Aurora.R_BTN)) : Aurora.chipOff(c));
        Ui.pressable(btn);
        btn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.tick(v);
                if (!r.setPrivateLocked(!locked)) {
                    Util.toast(c, "Android didn’t let Prism " + (locked ? "unlock" : "lock") + " the private space");
                }
            }
        });
        LinearLayout.LayoutParams btl = new LinearLayout.LayoutParams(-2, -2);
        btl.leftMargin = Util.dp(c, 10);
        head.addView(btn, btl);
        card.addView(head, new LinearLayout.LayoutParams(-1, -2));
        if (!locked && !min) {
            List<AppEntry> apps = r.privateApps();
            if (apps.isEmpty()) {
                TextView e = Ui.text(c, "No apps in your private space yet", 14f, pal.text2, null);
                e.setPadding(Util.dp(c, 14), Util.dp(c, 6), Util.dp(c, 14), Util.dp(c, 10));
                card.addView(e, new LinearLayout.LayoutParams(-1, -2));
            } else {
                card.addView(grid(apps), new LinearLayout.LayoutParams(-1, -2));
            }
        }
        return card;
    }

    private void buildChips(List<AppEntry> apps, boolean searching) {
        Context c = getContext();
        chips.removeAllViews();
        boolean cats = LauncherApp.I.prefs.drawerCategories();
        int hidden = LauncherApp.I.apps.hiddenApps().size();
        if (hidden == 0 && chipCat == HIDDEN_CHIP) chipCat = -1;
        // Letters and A–Z have no chips; Chips and Groups show All, each category (when on) and Hidden Apps
        boolean show = !searching && !lettersOn && LauncherApp.I.prefs.drawerMode() != Prefs.DRAWER_ALPHA && (cats || hidden > 0);
        // with no categories the only choice is Hidden Apps, and an eye in the search bar is enough for that
        eye(show && !cats);
        if (show && !cats) {
            chipScroll.setVisibility(GONE);
            return;
        }
        chipScroll.setVisibility(show ? VISIBLE : GONE);
        if (!show) {
            if (chipCat == HIDDEN_CHIP) chipCat = -1;
            return;
        }
        boolean[] has = new boolean[Categories.NAMES.length];
        for (AppEntry e : apps) if (e.category >= 0 && e.category < has.length) has[e.category] = true;
        if (chipCat >= 0 && !has[chipCat]) chipCat = -1;
        addChip("All", -1);
        if (cats) for (int i = 0; i < has.length; i++) if (has[i]) addChip(Categories.NAMES[i], i);
        if (hidden > 0) addChip("Hidden Apps", HIDDEN_CHIP);
    }

    private void addChip(String label, final int cat) {
        Context c = getContext();
        boolean sel = chipCat == cat;
        TextView t = Ui.text(c, label, 14f, sel ? (pal.night ? 0xFFFFFFFF : pal.onAccent) : pal.night ? pal.text2 : pal.text,
                sel ? Fonts.bai(600) : Fonts.bai(500));
        // slim outlined pills in a 46dp row, so they stay easy to hit; the chosen one is softly lit
        int in = Util.dp(c, 5), side = Util.dp(c, 16);
        t.setBackground(new android.graphics.drawable.InsetDrawable(pal.night ? Glass.pill(c, sel, 18f) : sel ? selectedChip(c) : Aurora.chipOff(c), 0, in, 0, in));
        t.setPadding(side, in, side, in);
        t.setMinHeight(Util.dp(c, 46));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setSelected(sel);
        Ui.pressable(t);
        t.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (chipCat == cat) return;
                Util.tick(v);
                Moon.spark(v, v.getHeight() / 2f);
                chipCat = cat;
                rebuild();
                scroll.scrollTo(0, 0);
                fadeIn();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = Util.dp(c, 8);
        chips.addView(t, lp);
    }

    /** The selected chip: the glyph gradient (accent into its second hue) when that's on. */
    private android.graphics.drawable.Drawable selectedChip(Context c) {
        // Duskfall: the current chip carries the gradient, an active marker
        return Aurora.thickDrawable(Util.dpf(c, Aurora.R_BTN));
    }

    /** Where a grid of floating icons (no card) sits in the list. */
    private LinearLayout.LayoutParams gridLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.leftMargin = lp.rightMargin = Util.dp(getContext(), lettersOn ? 0 : 6);
        lp.topMargin = Util.dp(getContext(), 6);
        return lp;
    }

    private LinearLayout.LayoutParams cardLp() {
        Context c = getContext();
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.leftMargin = lp.rightMargin = Util.dp(c, lettersOn ? Aurora.PAD_DP - 12 : Aurora.PAD_DP);
        lp.topMargin = Util.dp(c, 7);
        lp.bottomMargin = Util.dp(c, 7);
        return lp;
    }

    private View card(String title, List<AppEntry> apps) {
        Context c = getContext();
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Gfx.glassCard(c, pal, Aurora.R_CARD));
        card.setPadding(Util.dp(c, 4), Util.dp(c, 4), Util.dp(c, 4), Util.dp(c, 6));
        if (title != null) {
            TextView t = Ui.text(c, title, 15f, pal.text, pal.night ? Fonts.bai(600) : Ui.semibold());
            t.setPadding(Util.dp(c, 14), Util.dp(c, 12), Util.dp(c, 14), Util.dp(c, 2));
            Rows.heading(t);
            card.addView(t, new LinearLayout.LayoutParams(-1, -2));
        }
        card.addView(grid(apps), new LinearLayout.LayoutParams(-1, -2));
        return card;
    }

    void resumeAurora() {
        Gfx.resume(dim);
    }
}
