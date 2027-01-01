package app.personal.launcher;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.text.Layout;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.AbsListView;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Measures the looks of every screen, sheet and menu, at the phone's size: text that is cut off, overlaps, sits against
 * an edge or is hard to read, buttons too small to hit, and screens that don't scroll to their end or don't close with Back.
 * SIZE=320x640 looks at them on a small phone.
 * Run it at the usual text size and larger: FONT=1.3 tools/screen-shots/shots.sh /tmp/out LookChecks
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class LookChecks {
    private static final int W = Shots.W, H = Shots.H;
    private final float font = Float.parseFloat(System.getProperty("shots.font", "1"));
    private final Set<String> faults = new LinkedHashSet<String>();
    private HomeActivity a;
    private float dp;

    @Before
    public void home() throws Exception {
        Shots.size();
        if (font != 1f) RuntimeEnvironment.setFontScale(font);
        Shots.appsSeeded = false;
        Shots.seeded = false;
        Shots.seedFeed();
        Shots.seedApps();
        start();
    }

    private void start() throws Exception {
        a = Robolectric.buildActivity(HomeActivity.class).setup().get();
        dp = Util.dpf(a, 1f);
        Shots.bars(a);
        Shots.idle();
    }

    private static void quick() {
        for (int i = 0; i < 12; i++) {
            try {
                Thread.sleep(6);
            } catch (InterruptedException ignored) {
            }
            org.robolectric.shadows.ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS);
        }
    }

    private void done() {
        for (String f : faults) System.out.println("LOOK " + f);
        assertEquals(faults.size() + " faults, listed as LOOK in the log", 0, faults.size());
    }

    // ------------------------------------------------------------------ the screens

    /** Every state Shots can open. */
    @Test
    public void everyScreen() throws Exception {
        TreeMap<String, Method> open = new TreeMap<String, Method>();
        for (Method m : Shots.class.getDeclaredMethods()) if (m.getName().startsWith("open_")) open.put(m.getName().substring(5), m);
        String only = System.getProperty("shots.screens", "");
        List<String> names = Arrays.asList(only.split(","));
        boolean all = only.length() == 0 || only.equals("home,settings,drawer,feed,reader,sheet"); // shots.sh's own short list means no list was given
        Shots.shotRoot = null;
        look("home", a.getWindow().getDecorView());
        for (java.util.Map.Entry<String, Method> e : open.entrySet()) {
            if (!all && !names.contains(e.getKey())) continue;
            start();
            Shots.shotRoot = null;
            e.getValue().invoke(null, a);
            Shots.idle();
            View root = Shots.shotRoot != null ? Shots.shotRoot : a.getWindow().getDecorView();
            Bitmap b = look(e.getKey(), root);
            Shots.save(b, e.getKey() + "-" + font);
        }
        done();
    }

    private Bitmap look(String name, View root) throws Exception {
        Bitmap b = Shots.shot(root, W, H);
        View top = Shots.shotRoot == null && a.topPane() != null ? a.topPane() : root;
        measure(name, top, b);
        return b;
    }

    // ------------------------------------------------------------------ every button of Settings and the sheets

    /** Presses each row and button of each page of Settings, looks at what opens, and goes Back to where it was. */
    @Test
    public void everyButton() throws Exception {
        int opened = 0;
        for (String page : new String[]{"", "Icons", "Home screen", "App drawer", "Search", "Quick Note", "Feed", "Motion", "General", "Colours", "Feeds", "Widgets", "Hidden"}) {
            int n = 1;
            for (int i = 0; i < n; i++) {
                start();
                Pane p = open(page);
                List<View> press = buttons(p);
                n = press.size();
                if (i >= n) break;
                View v = press.get(i);
                String what = (page.length() == 0 ? "Settings" : page) + " > " + words(v);
                if (what.contains("Reset")) continue;
                try {
                    v.performClick();
                    quick();
                } catch (Throwable t) {
                    faults.add(what + ": breaks: " + t);
                    continue;
                }
                Pane now = a.topPane();
                if (now == null || now == p) continue;
                opened++;
                look(what, a.getWindow().getDecorView());
                back();
                Pane after = a.topPane();
                if (after != p) {
                    back(); // the first Back may only leave a field or a search
                    after = a.topPane();
                }
                if (after != p) faults.add(what + ": Back went to " + (after == null ? "Home" : after.getClass().getSimpleName()));
            }
        }
        assertTrue("only " + opened + " screens opened", opened > 25);
        done();
    }

    private Pane open(String page) throws Exception {
        if (page.length() == 0) a.openSettings();
        else if (page.equals("Colours")) a.pushPane(new ColoursPane(a));
        else if (page.equals("Feeds")) a.openFeedManager();
        else if (page.equals("Widgets")) a.pushPane(new WidgetPicker(a));
        else if (page.equals("Hidden")) a.pushPane(new HiddenAppsPane(a));
        else a.openSettingsAt(page);
        quick();
        // what is folded up has buttons too
        for (View v : Shots.views(a.topPane())) if ("fold".equals(v.getTag()) && v.isShown()) ((View) v.getParent()).performClick();
        quick();
        return a.topPane();
    }

    private void back() throws Exception {
        Shots.call(a, "handleBack");
        quick();
    }

    private static List<View> buttons(View root) {
        List<View> out = new ArrayList<View>();
        for (View v : Shots.views(root)) {
            if (v == root || !v.isShown() || !v.hasOnClickListeners() || v instanceof EditText) continue;
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().startsWith("Back")) continue;
            out.add(v);
        }
        return out;
    }

    private static String words(View v) {
        if (v.getContentDescription() != null) return v.getContentDescription().toString();
        for (View t : Shots.views(v)) if (t instanceof TextView && ((TextView) t).getText().length() > 0) return ((TextView) t).getText().toString();
        return v.getClass().getSimpleName();
    }

    /** Every other button there is: each one of Home, the drawer, search, the feed, the reader and the menus is pressed and held once. */
    @Test
    public void everyOtherButton() throws Exception {
        TreeMap<String, Method> open = new TreeMap<String, Method>();
        for (Method m : Shots.class.getDeclaredMethods()) if (m.getName().startsWith("open_")) open.put(m.getName().substring(5), m);
        if (font != 1f) return; // the same at every text size
        Set<String> tried = new java.util.HashSet<String>();
        int pressed = 0;
        for (java.util.Map.Entry<String, Method> e : open.entrySet()) {
            System.out.println("SHOT buttons of " + e.getKey() + ", " + pressed + " so far");
            for (int hold = 0; hold < 2; hold++) {
                boolean fresh = true;
                for (boolean more = true; more; ) {
                    more = false;
                    if (!fresh) { // gone Home already? Then the state can be opened again on the same Home
                        for (int i = 0; i < 4 && a.topPane() != null; i++) back();
                        if (HomeActivity.I != a || a.topPane() != null) fresh = true;
                        else a.surface.goHome();
                    }
                    if (fresh) start();
                    fresh = false;
                    Shots.shotRoot = null;
                    try {
                        e.getValue().invoke(null, a);
                    } catch (java.lang.reflect.InvocationTargetException x) { // what was pressed changed what it needs
                        start();
                        e.getValue().invoke(null, a);
                    }
                    quick();
                    for (View v : Shots.views(a.getWindow().getDecorView())) {
                        if (!v.isShown() || (hold == 0 ? !v.hasOnClickListeners() : !v.isLongClickable()) || v instanceof EditText) continue;
                        String what = (hold == 0 ? "press " : "hold ") + v.getClass().getSimpleName() + " " + (v instanceof AppIconView ? "app" : words(v));
                        if (!tried.add(what)) continue;
                        more = true;
                        pressed++;
                        System.out.println("SHOT at " + System.currentTimeMillis() / 1000 % 10000 + " " + what);
                        try {
                            if (hold == 0) v.performClick();
                            else v.performLongClick();
                            quick();
                            back();
                            quick();
                        } catch (Throwable t) {
                            System.out.println("SHOT breaks " + e.getKey() + " " + what + " " + t);
                            t.printStackTrace(System.out);
                            faults.add(e.getKey() + ": " + what + ": breaks: " + t);
                            fresh = true;
                        }
                        break;
                    }
                }
            }
        }
        System.out.println("SHOT pressed " + pressed);
        assertTrue("only " + pressed + " buttons found", pressed > 100);
        done();
    }

    // ------------------------------------------------------------------ the rules

    private void measure(String name, View top, Bitmap b) throws Exception {
        rules(name, top, b);
        View s = scroller(top);
        if (s == null) return;
        // down to the end: the last thing must clear the gesture bar
        if (s instanceof ScrollView) s.scrollTo(0, 1000000);
        else ((AbsListView) s).setSelection(((AbsListView) s).getCount() - 1);
        quick();
        Bitmap end = Shots.shot(top.getRootView(), W, H);
        rules(name + " (end)", top, end);
        Rect last = null;
        String words = "";
        for (View v : Shots.views(s)) {
            if (!(v instanceof TextView) || !v.isShown() || ((TextView) v).getText().length() == 0) continue;
            Rect r = text((TextView) v);
            if (last == null || r.bottom > last.bottom) {
                last = r;
                words = short_(((TextView) v).getText());
            }
        }
        if (last != null && last.bottom > H - a.insetBottom) add(name, "ends under the gesture bar", words, last);
        if (s instanceof ScrollView) s.scrollTo(0, 0);
    }

    private static View scroller(View v) {
        if (!v.isShown()) return null;
        if (v instanceof ScrollView || v instanceof AbsListView) return v.canScrollVertically(1) ? v : null;
        if (v instanceof ViewGroup) for (int i = ((ViewGroup) v).getChildCount() - 1; i >= 0; i--) {
            View f = scroller(((ViewGroup) v).getChildAt(i));
            if (f != null) return f;
        }
        return null;
    }

    private void rules(String name, View top, Bitmap b) {
        List<TextView> shown = new ArrayList<TextView>();
        for (View v : Shots.views(top)) {
            if (!v.isShown() || alpha(v) < 0.1f || v.getWidth() == 0) continue;
            Rect vis = new Rect();
            if (!v.getGlobalVisibleRect(vis) || vis.height() < 2) continue;
            if (v.hasOnClickListeners() && !(v instanceof AppIconView) && !smallOnPurpose(v) && (v.getWidth() < 40 * dp - 1 || v.getHeight() < 40 * dp - 1)
                    && v.getTouchDelegate() == null && vis.height() == v.getHeight()) {
                add(name, "small button " + Math.round(v.getWidth() / dp) + "x" + Math.round(v.getHeight() / dp), words(v), vis);
            }
            if (v instanceof TextView && ((TextView) v).getText().length() > 0 && ((TextView) v).getText().toString().trim().length() > 0) shown.add((TextView) v);
        }
        for (TextView t : shown) {
            Layout l = t.getLayout();
            if (l == null) continue;
            String words = short_(t.getText());
            Rect r = text(t);
            Rect vis = new Rect();
            t.getGlobalVisibleRect(vis);
            int lines = lines(t);
            // cut off by its own box
            int room = t.getHeight() - t.getCompoundPaddingTop() - t.getCompoundPaddingBottom();
            if (!(t instanceof EditText) && l.getLineBottom(lines - 1) > room + 1.5 * dp) add(name, "cut off at the bottom by " + Math.round((l.getLineBottom(lines - 1) - room) / dp) + "dp", words, r);
            for (int i = 0; i < lines; i++) {
                if (l.getEllipsisCount(i) > 0 && !given(t)) add(name, "shortened with …", words, r);
            }
            // a word split over two lines
            for (int i = 0; i + 1 < lines; i++) {
                int e = l.getLineEnd(i);
                if (e > 0 && e < t.length() && Character.isLetter(t.getText().charAt(e - 1)) && Character.isLetter(t.getText().charAt(e)) && !given(t) && !(t instanceof EditText) && !reading(t)) add(name, "a word split over two lines", words, r);
            }
            // cut off by what holds it
            boolean scrolls = inside(t, true), sideways = inside(t, false);
            if (!scrolls && !sideways && (r.left < vis.left - 2 || r.right > vis.right + 2 || r.top < vis.top - 4 * dp || r.bottom > vis.bottom + 4 * dp)) add(name, "cut off by its surroundings", words, r);
            if (scrolls && (r.top > vis.bottom || r.bottom < vis.top)) continue;
            // the edges of the screen
            if (!sideways && (r.left < 12 * dp || r.right > W - 12 * dp)) add(name, "against the side", words, r);
            if (!scrolls && r.top < a.insetTop - 2) add(name, "under the status bar", words, r);
            if (!scrolls && r.bottom > H - a.insetBottom + 2) add(name, "under the gesture bar", words, r);
            // the edges of its card
            for (ViewParent p = t.getParent(); p instanceof View && p != top; p = p.getParent()) {
                View box = (View) p;
                android.graphics.drawable.Drawable d = box.getBackground();
                if (d == null || d instanceof android.graphics.drawable.RippleDrawable || !box.isShown()) continue;
                int[] at = new int[2];
                box.getLocationInWindow(at);
                if (r.left - at[0] < 7 * dp / font || at[0] + box.getWidth() - r.right < 5 * dp / font) {
                    if (!sideways) add(name, "against the side of its card", words, r);
                }
                if (vis.height() >= t.getHeight() - 2) if (r.top - at[1] < 2 * dp / font || at[1] + box.getHeight() - r.bottom < 2 * dp / font) add(name, "against the top or bottom of its card", words, r);
                break;
            }
            if (!reading(t) || r.bottom < H - a.insetBottom - 80 * dp) contrast(name, t, words, r, vis, b); // the reader's bar floats over its text
        }
        for (int i = 0; i < shown.size(); i++) for (int j = i + 1; j < shown.size(); j++) {
            TextView p = shown.get(i), q = shown.get(j);
            Rect r = clipped(p), s = clipped(q), x = new Rect();
            boolean line = Math.abs(r.centerY() - s.centerY()) < 6 * dp;
            int gap = Math.max(r.left, s.left) - Math.min(r.right, s.right);
            if (line && gap >= 0 && gap < 4 * dp && !r.isEmpty() && !s.isEmpty() && !layered(p, q)) add(name, "no gap before “" + short_(q.getText()) + "”", short_(p.getText()), r);
            if (!x.setIntersect(r, s) || x.width() < 3 * dp || x.height() < 4 * dp) continue;
            if (layered(p, q)) continue;
            add(name, "overlaps “" + short_(q.getText()) + "”", short_(p.getText()), x);
        }
    }

    /** A switch (its whole row does the same), a headline of the Feed card (four to a card, and a miss opens its neighbour), the clock's date, the drawer's handle (a swipe does it), and the feed's title. */
    private boolean smallOnPurpose(View v) {
        CharSequence d = v.getContentDescription();
        return v instanceof Ui.IosSwitch || (d != null && d.toString().startsWith("Close the app drawer")) || v.getParent() instanceof HomeHeader
                || (v.getParent() != null && v.getParent().getParent() != null && v.getParent().getParent().getParent() instanceof PrismCards.FeedCard)
                || (v instanceof TextView && v.getHeight() >= 36 * dp && v.getRootView() == a.surface.getRootView() && Shots.views(a.surface.feedPage).contains(v));
    }

    /** Words that come from articles, apps and notes may be shortened; Prism's own may not. */
    private static boolean given(TextView t) {
        if (t.getText().toString().startsWith("“")) return true; // what you typed
        for (ViewParent p = t.getParent(); p instanceof View; p = p.getParent()) {
            if (p instanceof AbsListView || p instanceof PrismCards.FeedCard || p instanceof MusicCard || p instanceof PrismCards.NoteCard) return true;
        }
        return false;
    }

    private static boolean reading(View v) {
        for (ViewParent p = v.getParent(); p != null; p = p.getParent()) if (p instanceof ReaderView) return true;
        return false;
    }

    /** One is on a sheet, menu or page of its own above the other. */
    private boolean layered(View p, View q) {
        List<View> up = new ArrayList<View>();
        for (ViewParent x = p.getParent(); x instanceof View; x = x.getParent()) up.add((View) x);
        View common = null;
        for (ViewParent x = q.getParent(); x instanceof View; x = x.getParent()) if (up.contains(x)) {
            common = (View) x;
            break;
        }
        return common == null || common == a.surface || common == a.surface.dragLayer || common.getParent() == null || common.getId() == android.R.id.content || common instanceof PagerView;
    }

    /** An open folder, a menu or a message covers or dims what's behind it. */
    private boolean behind(View v) {
        boolean open = false;
        for (View x : Shots.views(a.surface)) if (x instanceof FolderView || x instanceof MenuOverlay) open = true;
        for (Object p = v; p instanceof View; p = ((View) p).getParent()) if (p instanceof FolderView || p instanceof MenuOverlay) return false;
        return open;
    }

    private void contrast(String name, TextView t, String words, Rect r, Rect vis, Bitmap b) {
        Rect in = new Rect(r);
        if (behind(t) || vis.height() < r.height() * 0.8f || !in.intersect(vis) || !in.intersect(0, 0, W, H) || in.width() < 6 || in.height() < 6 || t instanceof EditText) return;
        if (!t.isEnabled() || alpha(t) < 0.9f) return;
        // what's behind the words is most of what's in their box
        int[] px = new int[in.width() * in.height()];
        b.getPixels(px, 0, in.width(), in.left, in.top, in.width(), in.height());
        double[] lum = new double[px.length / 7 + 1];
        for (int i = 0, n = 0; i < px.length; i += 7) lum[n++] = Color.luminance(px[i]);
        Arrays.sort(lum);
        double mid = lum[lum.length / 2], low = lum[lum.length / 50], high = lum[lum.length - 1 - lum.length / 50];
        double best = Math.max((high + 0.05) / (mid + 0.05), (mid + 0.05) / (low + 0.05));
        if (best < 3) add(name, "hard to read, contrast " + Math.round(best * 10) / 10.0, words, r);
    }

    private void add(String name, String fault, String words, Rect r) {
        faults.add(name + ": " + fault + ": “" + words + "” at " + Math.round(r.left / dp) + "," + Math.round(r.top / dp) + " to " + Math.round(r.right / dp) + "," + Math.round(r.bottom / dp));
    }

    private static int lines(TextView t) {
        int n = t.getLayout().getLineCount();
        return t.getMaxLines() > 0 ? Math.min(n, t.getMaxLines()) : n;
    }

    /** Where the words themselves are, in the window. */
    private static Rect text(TextView t) {
        Layout l = t.getLayout();
        int[] at = new int[2];
        t.getLocationInWindow(at);
        if (l == null) return new Rect(at[0], at[1], at[0] + t.getWidth(), at[1] + t.getHeight());
        int n = lines(t);
        float left = Float.MAX_VALUE, right = 0;
        for (int i = 0; i < n; i++) {
            left = Math.min(left, l.getLineLeft(i));
            right = Math.max(right, l.getLineLeft(i) + l.getLineMax(i));
        }
        int x = at[0] + t.getCompoundPaddingLeft() - t.getScrollX(), y = at[1] + t.getExtendedPaddingTop() - t.getScrollY();
        int spare = t.getHeight() - t.getExtendedPaddingTop() - t.getExtendedPaddingBottom() - l.getHeight();
        int g = t.getGravity() & android.view.Gravity.VERTICAL_GRAVITY_MASK;
        if (spare > 0) y += g == android.view.Gravity.CENTER_VERTICAL ? spare / 2 : g == android.view.Gravity.BOTTOM ? spare : 0;
        return new Rect(Math.round(x + left), y + l.getLineTop(0), Math.round(x + right), y + l.getLineBottom(n - 1));
    }

    private static Rect clipped(TextView t) {
        Rect r = text(t), vis = new Rect();
        if (!t.getGlobalVisibleRect(vis) || !r.intersect(vis)) r.setEmpty();
        return r;
    }

    private static float alpha(View v) {
        float f = 1;
        for (Object p = v; p instanceof View; p = ((View) p).getParent()) f *= ((View) p).getAlpha();
        return f;
    }

    private static boolean inside(View v, boolean upright) {
        for (ViewParent p = v.getParent(); p != null; p = p.getParent()) {
            if (upright ? p instanceof ScrollView || p instanceof AbsListView : p instanceof HorizontalScrollView) return true;
        }
        return false;
    }

    private static String short_(CharSequence s) {
        String t = s.toString().replace('\n', ' ').trim();
        return t.length() > 36 ? t.substring(0, 36) + "…" : t;
    }
}
