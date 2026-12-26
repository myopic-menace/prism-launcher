package app.personal.launcher;

import android.app.Activity;
import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** The launcher's single activity. Owns the window, insets, panes and system hand-offs. */
public class HomeActivity extends Activity {
    public static HomeActivity I;

    static final int REQ_BIND = 101, REQ_CONFIGURE = 102, REQ_FOLDER = 103, REQ_PERMS = 104, REQ_WALLPAPER = 105, REQ_ICON = 106;
    private static final int HOST_ID = 1024;

    public Pal pal;
    /** Colours for Prism's own screens (see {@link Pal#pane}). */
    public Pal panePal;
    /** Waiting for the notification permission before turning on the quick-note notification. */
    private boolean pendingNoteBar;
    public int insetTop, insetBottom, insetLeft, insetRight, imeBottom;
    public HomeSurface surface;
    public AppWidgetHost widgetHost;
    public AppWidgetManager widgetManager;

    private FrameLayout root;
    private FrameLayout paneLayer;
    private final List<Pane> panes = new ArrayList<Pane>();
    private View scrimView;
    private int lastRadius = -1;
    private float blurAmount;
    private OnBackInvokedCallback backCallback;
    private BackPreview backPreview;
    Hud hud;
    private boolean resumed;
    private WallpaperManager.OnColorsChangedListener wallColors;

    /** A back gesture in progress: the layer that will close follows the finger. */
    interface BackPreview {
        void progress(float p);

        void cancel();

        void commit();
    }

    /** Another app asked to put its widget on Home and you said yes (see {@link PinActivity}). */
    static final String ACTION_PIN_WIDGET = "app.personal.launcher.PIN_WIDGET";
    static android.content.pm.LauncherApps.PinItemRequest pinWidget;
    /** That request, while its widget is being set up: the app is told once it is on Home. */
    private android.content.pm.LauncherApps.PinItemRequest pendingPin;

    // widget add flow
    private int pendingWidgetId = -1;
    private AppWidgetProviderInfo pendingInfo;
    private int pendingSx, pendingSy;
    private HomeItem pendingStack;
    /** A widget tile being set up again (after a restore): the new widget takes its place. */
    private HomeItem pendingRebind;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        config = new android.content.res.Configuration(getResources().getConfiguration());
        pal = Pal.of(this);
        panePal = Pal.pane(this);
        I = this;
        Tint.changed(); // settings may have been restored from a backup
        try {
            // the wallpaper's colours, for the "Wallpaper" colour preset
            Tint.setWallpaperColors(WallpaperManager.getInstance(this).getWallpaperColors(WallpaperManager.FLAG_SYSTEM));
        } catch (Exception ignored) {
        }
        Window w = getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.setDecorFitsSystemWindows(false);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        w.setNavigationBarContrastEnforced(false);
        w.setStatusBarContrastEnforced(false);

        widgetManager = AppWidgetManager.getInstance(this);
        widgetHost = new WidgetHost(this, HOST_ID);

        root = new FrameLayout(this);
        scrimView = new View(this);
        scrimView.setBackgroundColor(Color.BLACK);
        scrimView.setVisibility(View.GONE);
        root.addView(scrimView, new FrameLayout.LayoutParams(-1, -1));
        surface = new HomeSurface(this);
        root.addView(surface, new FrameLayout.LayoutParams(-1, -1));
        paneLayer = new FrameLayout(this) {
            private boolean drop;

            /** A quick second tap, while the screen the first one opened slides in, would open it twice. */
            @Override
            public boolean dispatchTouchEvent(android.view.MotionEvent e) {
                if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
                    Pane top = topPane();
                    drop = top != null && (top.getVisibility() != VISIBLE || e.getX() < top.getTranslationX());
                }
                return drop || super.dispatchTouchEvent(e);
            }
        };
        root.addView(paneLayer, new FrameLayout.LayoutParams(-1, -1));
        hud = new Hud(this);
        root.addView(hud, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                Insets sys = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                Insets ime = in.getInsets(WindowInsets.Type.ime());
                insetTop = sys.top;
                insetBottom = sys.bottom;
                insetLeft = sys.left;
                insetRight = sys.right;
                imeBottom = ime.bottom;
                hud.setInsets(Math.max(sys.bottom, ime.bottom));
                dispatchInsets();
                return WindowInsets.CONSUMED;
            }
        });
        root.requestApplyInsets();

        backCallback = new android.window.OnBackAnimationCallback() {
            @Override
            public void onBackStarted(android.window.BackEvent e) {
                if (backPreview != null) backPreview.cancel();
                backPreview = beginBackPreview();
            }

            @Override
            public void onBackProgressed(android.window.BackEvent e) {
                if (backPreview != null) backPreview.progress(e.getProgress());
            }

            @Override
            public void onBackCancelled() {
                BackPreview b = backPreview;
                backPreview = null;
                if (b != null) b.cancel();
            }

            @Override
            public void onBackInvoked() {
                BackPreview b = backPreview;
                backPreview = null;
                if (b != null) b.commit();
                else handleBack();
            }
        };
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, backCallback);
        wallColors = new WallpaperManager.OnColorsChangedListener() {
            @Override
            public void onColorsChanged(WallpaperColors colors, int which) {
                wallDarkText = null;
                updateSystemBars();
                checkWallpaper();
                if ((which & WallpaperManager.FLAG_SYSTEM) != 0 && Tint.setWallpaperColors(colors)) {
                    // colours follow the wallpaper: rebuild Home in the new ones, but never under
                    // your finger; while Home is out of sight (the wallpaper picker is open) it
                    // happens right away, otherwise the next time you leave Home
                    wallRefresh = true;
                    if (!resumed) applyWallpaperColours();
                }
            }
        };
        try {
            WallpaperManager.getInstance(this).addOnColorsChangedListener(wallColors, LauncherApp.I.main);
        } catch (Exception ignored) {
        }

        // charging starts: greet it with the glow (now, or when you next come back to Home)
        chargeReceiver = new android.content.BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent i) {
                if (resumed && inFront && panes.isEmpty()) surface.playChargeGlow();
                else chargePendingAt = android.os.SystemClock.uptimeMillis();
            }
        };
        try {
            registerReceiver(chargeReceiver, new android.content.IntentFilter(Intent.ACTION_POWER_CONNECTED), Context.RECEIVER_NOT_EXPORTED);
        } catch (Exception ignored) {
        }

        if (b != null && b.getInt("pw_id", -1) >= 0) {
            // Android closed Prism while a widget was being set up: pick the add back up
            pendingWidgetId = b.getInt("pw_id", -1);
            pendingSx = b.getInt("pw_sx", 2);
            pendingSy = b.getInt("pw_sy", 2);
            int st = b.getInt("pw_stack", -1);
            if (st >= 0 && st < surface.model.items.size() && surface.model.items.get(st).isStack()) {
                pendingStack = surface.model.items.get(st);
            }
            int rb = b.getInt("pw_rebind", -1), kid = b.getInt("pw_rebind_kid", -1);
            if (rb >= 0 && rb < surface.model.items.size()) {
                HomeItem at = surface.model.items.get(rb);
                if (kid < 0) pendingRebind = at;
                else if (at.isStack() && kid < at.kids.size()) pendingRebind = at.kids.get(kid);
            }
        }

        if (sayWhenReady != null) {
            final String said = sayWhenReady;
            sayWhenReady = null;
            LauncherApp.I.main.postDelayed(new Runnable() {
                @Override
                public void run() {
                    Util.toast(HomeActivity.this, said);
                }
            }, 700);
        }

        watchBlurSupport();
        setBlur(0f);
        Torch.listen(this);
        handleIntent(getIntent(), false);
    }

    private android.content.res.Configuration config;

    /** Text size, display size and language change every measure and name on Home, so it is built again; dark or light only what follows it. */
    @Override
    public void onConfigurationChanged(android.content.res.Configuration now) {
        super.onConfigurationChanged(now);
        int what = config.updateFrom(now);
        if ((what & (android.content.pm.ActivityInfo.CONFIG_FONT_SCALE | android.content.pm.ActivityInfo.CONFIG_DENSITY
                | android.content.pm.ActivityInfo.CONFIG_LOCALE | android.content.pm.ActivityInfo.CONFIG_LAYOUT_DIRECTION)) != 0) {
            Notes.flush();
            LauncherApp.I.icons.applySize();
            LauncherApp.I.apps.reload(); // names in the new language
            recreate();
        } else if ((what & android.content.pm.ActivityInfo.CONFIG_UI_MODE) != 0) {
            surface.nightChanged();
        }
    }

    /** Turns on the quick-note notification, asking for the notification permission first if needed. */
    void turnOnNoteBar() {
        if (NoteBar.allowed(this)) {
            NoteBar.set(this, true);
        } else {
            pendingNoteBar = true;
            requestPerms(new String[]{android.Manifest.permission.POST_NOTIFICATIONS});
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (pendingWidgetId >= 0) {
            out.putInt("pw_id", pendingWidgetId);
            out.putInt("pw_sx", pendingSx);
            out.putInt("pw_sy", pendingSy);
            out.putInt("pw_stack", pendingStack == null ? -1 : surface.model.items.indexOf(pendingStack));
            if (pendingRebind != null) {
                // a widget being set up again: where it sits, so it isn't added as a second copy
                List<HomeItem> items = surface.model.items;
                int top = items.indexOf(pendingRebind), kid = -1;
                for (int i = 0; top < 0 && i < items.size(); i++) {
                    if (items.get(i).isStack() && items.get(i).kids.contains(pendingRebind)) {
                        top = i;
                        kid = items.get(i).kids.indexOf(pendingRebind);
                    }
                }
                out.putInt("pw_rebind", top);
                out.putInt("pw_rebind_kid", kid);
            }
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        resumed = true;
        try {
            widgetHost.startListening();
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        try {
            widgetHost.stopListening();
        } catch (Exception ignored) {
        }
        resumed = false;
        stopped = true;
        if (wallRefresh) applyWallpaperColours();
        hud.commit();
        Notes.flush();
        AutoBackup.leaving(this);
        surface.onLeave();
    }

    @Override
    protected void onResume() {
        super.onResume();
        surface.syncBlur();
        updateSystemBars();
        inFront = true;
        updateTilt();
        surface.onReturn();
        AutoBackup.tell(this);
        LauncherApp.I.apps.catchUp();
        checkWallpaper();
        openWallpaperScene(0);
        if (stopped) {
            // back from an app, or just unlocked
            stopped = false;
            if (panes.isEmpty()) surface.playSettle();
        }
        if (chargePendingAt > 0 && android.os.SystemClock.uptimeMillis() - chargePendingAt < 60000 && panes.isEmpty()) {
            LauncherApp.I.main.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (inFront) surface.playChargeGlow();
                }
            }, 350);
        }
        chargePendingAt = 0;
    }

    @Override
    protected void onPause() {
        super.onPause();
        inFront = false;
        updateTilt();
    }

    private boolean inFront;
    /** Set when Home went fully out of view, so its return can be greeted with the settle-in. */
    private boolean stopped;
    private android.content.BroadcastReceiver chargeReceiver;
    /** When charging started while Home was out of view (0 if not), to glow on return. */
    private long chargePendingAt;

    /** New wallpaper colours are waiting to be applied (the colours follow the wallpaper). */
    private boolean wallRefresh;

    private void applyWallpaperColours() {
        wallRefresh = false;
        LauncherApp.I.icons.clear();
        LauncherApp.I.main.post(new Runnable() {
            @Override
            public void run() {
                if (!isFinishing() && !isDestroyed()) recreate();
            }
        });
    }

    /** The tilt sensor runs only while Home itself is showing (not a pane, the drawer, search or the feed). */
    void updateTilt() {
        if (inFront && topPane() == null && surface != null && surface.wantsTilt()) Tilt.I.start(this);
        else Tilt.I.stop();
    }

    /** Shows a message in the launcher's own toast; with an action (such as Undo) when given. */
    public void toast(String text, String actionLabel, Runnable action, Runnable expire) {
        hud.show(text, actionLabel, action, expire);
    }

    boolean isResumedNow() {
        return resumed;
    }

    private BackPreview beginBackPreview() {
        Pane top = topPane();
        if (top != null) return top.backPreview();
        return surface.backPreview();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (backCallback != null) getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backCallback);
        try {
            if (blurListener != null) ((WindowManager) getSystemService(Context.WINDOW_SERVICE)).removeCrossWindowBlurEnabledListener(blurListener);
        } catch (Exception ignored) {
        }
        try {
            if (wallColors != null) WallpaperManager.getInstance(this).removeOnColorsChangedListener(wallColors);
        } catch (Exception ignored) {
        }
        try {
            if (chargeReceiver != null) unregisterReceiver(chargeReceiver);
        } catch (Exception ignored) {
        }
        if (I == this) I = null;
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        handleIntent(i, true);
    }

    private void handleIntent(Intent i, boolean fromNew) {
        if (i == null) return;
        if (FeedSync.ACTION_OPEN_ARTICLE.equals(i.getAction())) {
            long id = i.getLongExtra(FeedSync.EXTRA_ARTICLE, -1);
            i.setAction(null);
            dismissPanes();
            surface.goHome();
            if (id > 0) openReader(new long[]{id}, 0);
            else surface.pager.snapTo(0, 0f);
            return;
        }
        if (ACTION_PIN_WIDGET.equals(i.getAction())) {
            i.setAction(null);
            android.content.pm.LauncherApps.PinItemRequest r = pinWidget;
            pinWidget = null;
            // nothing to do when anyone else sends this: the request itself never travels in the intent
            AppWidgetProviderInfo info = r == null || !r.isValid() ? null : r.getAppWidgetProviderInfo(this);
            if (info == null) return;
            dismissPanes();
            surface.goHome();
            int[] sp = WidgetPicker.span(this, info);
            addWidget(info, sp[0], sp[1], null);
            // set after, as starting to add a widget forgets an earlier request
            if (pendingWidgetId >= 0) pendingPin = r;
            else tellPinned(r, lastAdded);
            return;
        }
        if (NoteBar.ACTION_TURN_ON.equals(i.getAction())) {
            // from the "Note in shade" tile when the permission is still needed
            i.setAction(null);
            turnOnNoteBar();
        } else if (fromNew && Intent.ACTION_MAIN.equals(i.getAction())) {
            dismissPanes();
            surface.goHome();
        }
    }

    // ------------------------------------------------------------------ system bars & blur

    private Boolean wallDarkText;

    private boolean wallpaperWantsDarkText() {
        if (wallDarkText == null) {
            boolean d = false;
            try {
                WallpaperColors wc = WallpaperManager.getInstance(this).getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
                if (wc != null) d = (wc.getColorHints() & WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0;
            } catch (Exception ignored) {
            }
            wallDarkText = d;
        }
        return wallDarkText;
    }

    void updateSystemBars() {
        if (surface == null) return;
        boolean darkText = wallpaperWantsDarkText();
        boolean paneOpen = topPane() != null && topPane().style() == Pane.PUSH;
        if (paneOpen || surface.coversWallpaper()) darkText = false;
        if (topPane() instanceof ReaderView) darkText = ((ReaderView) topPane()).lightTheme();
        if (hud != null) hud.setOverPane(paneOpen);
        updateTilt();
        WindowInsetsController ic = getWindow().getInsetsController();
        if (ic != null) {
            int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            ic.setSystemBarsAppearance(darkText ? mask : 0, mask);
        }
    }

    /** @param amount 0 (none) to 1 (full): scrim and wallpaper blur behind the launcher. */
    // whether the system can blur behind windows right now (battery saver turns it off); followed
    // with a listener instead of asked on every frame of a swipe
    private volatile boolean blurSupported;
    private int blurMaxPx;

    private void watchBlurSupport() {
        blurMaxPx = Util.dp(this, 34);
        try {
            WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
            blurSupported = wm.isCrossWindowBlurEnabled();
            blurListener = new java.util.function.Consumer<Boolean>() {
                @Override
                public void accept(final Boolean on) {
                    blurSupported = on;
                    LauncherApp.I.main.post(new Runnable() {
                        @Override
                        public void run() {
                            applyBlurPref();
                        }
                    });
                }
            };
            wm.addCrossWindowBlurEnabledListener(LauncherApp.I.io, blurListener);
        } catch (Exception ignored) {
        }
    }

    private java.util.function.Consumer<Boolean> blurListener;

    public void setBlur(float amount) {
        blurAmount = Util.clamp(amount, 0f, 1f);
        // nothing of the wallpaper shows behind the feed or a full-screen pane: blurring it anyway made
        // the system redo the blur on every frame the feed's sky moved
        boolean hidden = wallpaperHidden();
        int radius = !hidden && LauncherApp.I.prefs.blur() && blurSupported ? Math.round(blurAmount * blurMaxPx) : 0;
        if (radius != lastRadius) {
            lastRadius = radius;
            try {
                getWindow().setBackgroundBlurRadius(radius);
            } catch (Exception ignored) {
            }
        }
        float a = blurAmount < 0.01f || hidden ? 0f : blurAmount * (radius > 0 ? 0.24f : 0.39f);
        if (a <= 0f) {
            if (scrimView.getVisibility() != View.GONE) scrimView.setVisibility(View.GONE);
        } else {
            scrimView.setAlpha(a);
            if (scrimView.getVisibility() != View.VISIBLE) scrimView.setVisibility(View.VISIBLE);
        }
    }

    /** True while an opaque screen (the feed, or a full-screen pane) covers the whole wallpaper. */
    private boolean wallpaperHidden() {
        return surface != null && (surface.getVisibility() != View.VISIBLE || surface.feedCoversAll());
    }

    /** A full-screen pane finished opening over the layer beneath it, or began to leave it. */
    void coverChanged() {
        if (surface != null) surface.syncBlur();
    }

    public void applyBlurPref() {
        lastRadius = -1;
        setBlur(blurAmount);
    }

    // ------------------------------------------------------------------ insets

    private void dispatchInsets() {
        surface.onInsets(insetTop, insetBottom, insetLeft, insetRight, imeBottom);
        for (Pane p : panes) p.onInsets(insetTop, insetBottom, insetLeft, insetRight, imeBottom);
    }

    // ------------------------------------------------------------------ panes

    Pane topPane() {
        for (int i = panes.size() - 1; i >= 0; i--) if (!panes.get(i).isClosing()) return panes.get(i);
        return null;
    }

    public void pushPane(final Pane p) {
        Pane top = topPane();
        if (p.style() == Pane.PUSH) p.below = top != null ? top : surface;
        panes.add(p);
        paneLayer.addView(p, new FrameLayout.LayoutParams(-1, -1));
        readOnlyTop();
        p.onInsets(insetTop, insetBottom, insetLeft, insetRight, imeBottom);
        p.post(new Runnable() {
            @Override
            public void run() {
                p.animateIn();
                updateSystemBars();
            }
        });
    }

    public void popPane(final Pane p) {
        if (!panes.contains(p) || p.isClosing()) return;
        android.view.inputmethod.InputMethodManager im =
                (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(p.getWindowToken(), 0);
        p.animateOut(new Runnable() {
            @Override
            public void run() {
                paneLayer.removeView(p);
                panes.remove(p);
                readOnlyTop();
                updateSystemBars();
                Pane top = topPane();
                if (top != null) top.onUncovered();
                if (Tint.pendingRefresh && panes.isEmpty()) {
                    // new colours: rebuild Home so backgrounds, controls and icons all pick them up
                    Tint.pendingRefresh = false;
                    LauncherApp.I.icons.clear();
                    recreate();
                }
            }
        });
    }

    /** A screen reader reads the top screen only, not what lies hidden or dimmed beneath it. */
    private void readOnlyTop() {
        Pane top = topPane();
        for (Pane p : panes) p.setImportantForAccessibility(p == top ? View.IMPORTANT_FOR_ACCESSIBILITY_AUTO : View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        surface.setImportantForAccessibility(top == null ? View.IMPORTANT_FOR_ACCESSIBILITY_AUTO : View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }

    private void removeImmediately(Pane p) {
        panes.remove(p);
        paneLayer.removeView(p);
        readOnlyTop();
        p.onHidden();
    }

    private void dismissPanes() {
        for (Pane p : new ArrayList<Pane>(panes)) popPane(p);
    }

    private <T extends Pane> boolean topIs(Class<T> c) {
        Pane t = topPane();
        return t != null && c.isInstance(t);
    }

    public void openSettings() {
        if (!topIs(SettingsView.class)) pushPane(new SettingsView(this));
    }

    /** Opens Settings at one setting (from search), or the screen that holds it. */
    public void openSettingsAt(String title) {
        if ("Colours & Gradient".equals(title)) {
            openSettings();
            pushPane(new ColoursPane(this));
            return;
        }
        // Aurora: Settings is split into pages; open the tile page, then the page that holds the setting
        String page = SettingsIndex.page(title);
        if (page == null) page = SettingsView.pageOf(this, title);
        // searching for a setting while its page is open scrolls it instead of stacking a second copy
        Pane top = topPane();
        if (top instanceof SettingsView && (page == null || page.equals(((SettingsView) top).page))) {
            ((SettingsView) top).focusOn(title);
            return;
        }
        if (page != null) {
            if (!(top instanceof SettingsView)) pushPane(new SettingsView(this));
            SettingsView sv = new SettingsView(this, page);
            sv.pendingFocus = title;
            pushPane(sv);
            return;
        }
        SettingsView sv = new SettingsView(this);
        sv.pendingFocus = title;
        pushPane(sv);
    }

    public void openFeedManager() {
        if (!topIs(FeedManagerView.class)) pushPane(new FeedManagerView(this));
    }

    public void openWidgetPicker() {
        pushPane(new WidgetPicker(this));
    }

    public void openReader(long[] ids, int index) {
        pushPane(new ReaderView(this, ids, index));
    }

    public void replaceReader(final Pane old, long[] ids, int index) {
        if (topPane() != old) return; // a second tap while the next article is already on its way in
        ReaderView nr = new ReaderView(this, ids, index);
        pushPane(nr);
        nr.below = old.below;
        LauncherApp.I.main.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (panes.contains(old)) removeImmediately(old);
            }
        }, 520);
    }

    /** Closes whatever is open and shows search with this typed in it. */
    void typeInSearch(String q) {
        for (Pane p : new ArrayList<Pane>(panes)) if (p != topPane()) removeImmediately(p);
        Pane top = topPane();
        if (top != null) top.dismiss();
        surface.openSearchWith(q);
    }

    private void handleBack() {
        Pane top = topPane();
        if (top != null) {
            if (!top.onBack()) top.dismiss();
            return;
        }
        surface.onBack();
    }

    // ------------------------------------------------------------------ hand-offs

    public void startSafely(Intent i) {
        try {
            startActivity(i);
        } catch (Exception e) {
            Util.toast(this, "No app can open this");
        }
    }

    public void startForResult(Intent i, int req) {
        try {
            startActivityForResult(i, req);
        } catch (Exception e) {
            Util.toast(this, "No app on this phone can do that");
        }
    }

    public void share(String title, String link) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, (title == null ? "" : title + "\n") + link);
        startSafely(Intent.createChooser(i, null));
    }

    public void copy(String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("result", text));
        Util.toast(this, "Copied " + text);
    }

    /** The Timer widget rings through a notification. */
    void askNotifications() {
        requestPerms(new String[]{android.Manifest.permission.POST_NOTIFICATIONS});
    }

    public void requestPerms(String[] perms) {
        requestPermissions(perms, REQ_PERMS);
    }

    public interface ImageCallback {
        void onImage(android.graphics.Bitmap b);
    }

    private ImageCallback imageCb;

    /** Shown by the next Home, when this one is about to be rebuilt. */
    static String sayWhenReady;

    public void pickImage(ImageCallback cb) {
        imageCb = cb;
        Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
        pick.setType("image/*");
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        startForResult(pick, REQ_ICON);
    }

    public void pickFolder() {
        startForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQ_FOLDER);
    }

    /** Prism's wallpaper was switched, set or replaced: the glass on Home and the drawer follows it. */
    void wallpaperChanged() {
        surface.applyDock();
        if (surface.drawer != null) surface.drawer.backdrop();
        surface.updateWallpaperOffset(true);
        Glass.moved(true);
    }

    /** Tells Prism's wallpaper that Home is showing; asks again shortly if the lock screen is still on its way out. */
    private void openWallpaperScene(final int again) {
        PrismWallpaper.homeShown();
        if (again == 4) return;
        LauncherApp.I.main.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (inFront) openWallpaperScene(again + 1);
            }
        }, 120L << again);
    }

    /** Looks up which wallpaper is set, as it may have been changed while Home was away. */
    private void checkWallpaper() {
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                if (!Scenes.check(HomeActivity.this)) return;
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!isDestroyed()) wallpaperChanged();
                    }
                });
            }
        });
    }

    public void openWallpaper() {
        Intent set = new Intent(Intent.ACTION_SET_WALLPAPER);
        if (set.resolveActivity(getPackageManager()) != null) {
            startSafely(Intent.createChooser(set, "Wallpaper"));
        } else {
            Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
            pick.setType("image/*");
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            startForResult(pick, REQ_WALLPAPER);
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] results) {
        super.onRequestPermissionsResult(req, perms, results);
        if (pendingNoteBar) {
            pendingNoteBar = false;
            if (NoteBar.allowed(this)) {
                NoteBar.set(this, true);
            } else {
                LauncherApp.I.prefs.setNoteBar(false);
                Util.toast(this, "Notifications are off for Prism, so the note can’t be shown there");
            }
        }
        if (surface.search != null) surface.search.refresh();
        for (Pane p : new ArrayList<Pane>(panes)) p.onPermissionResult(req, perms, results);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if ((req == REQ_BIND || req == REQ_CONFIGURE) && pendingInfo == null && pendingWidgetId >= 0) {
            // restored after Prism was closed mid-add: the widget's details come back from its id
            try {
                pendingInfo = widgetManager.getAppWidgetInfo(pendingWidgetId);
            } catch (Exception ignored) {
            }
        }
        switch (req) {
            case REQ_BIND:
                if (res == RESULT_OK && pendingInfo != null) configureOrAdd(pendingWidgetId, pendingInfo, pendingSx, pendingSy);
                else cancelPendingWidget();
                return;
            case REQ_CONFIGURE:
                if (res == RESULT_OK && pendingInfo != null) finishAdd(pendingWidgetId, pendingInfo, pendingSx, pendingSy);
                else cancelPendingWidget();
                return;
            case REQ_FOLDER:
                if (res == RESULT_OK && data != null && data.getData() != null) {
                    FileIndex.addRoot(this, data.getData());
                    Util.toast(this, "Indexing folder…");
                    Pane top = topPane();
                    if (top != null) top.onUncovered();
                    LauncherApp.I.main.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            if (surface.search != null) surface.search.refresh();
                        }
                    }, 2500);
                }
                return;
            case REQ_ICON:
                if (res != RESULT_OK) imageCb = null;
                if (res == RESULT_OK && imageCb == null) {
                    // Android closed Prism while the picker was open, and what the picture was for went with it
                    Util.toast(this, "Prism was closed meanwhile. Please choose the picture again");
                }
                if (res == RESULT_OK && data != null && data.getData() != null && imageCb != null) {
                    final Uri iu = data.getData();
                    final ImageCallback cb = imageCb;
                    imageCb = null;
                    LauncherApp.I.io.execute(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                InputStream in = getContentResolver().openInputStream(iu);
                                if (in == null) throw new java.io.IOException("No data");
                                android.graphics.Bitmap bm;
                                try {
                                    java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                                    byte[] buf = new byte[16384];
                                    int n;
                                    while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                                    bm = Customize.picture(bo.toByteArray());
                                } finally {
                                    in.close();
                                }
                                final android.graphics.Bitmap fb = bm;
                                LauncherApp.I.main.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        cb.onImage(fb);
                                    }
                                });
                            } catch (Throwable ex) {
                                // includes running out of memory on a huge image
                                LauncherApp.I.main.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        Util.toast(HomeActivity.this, "Couldn’t read that image");
                                    }
                                });
                            }
                        }
                    });
                }
                return;
            case REQ_WALLPAPER:
                if (res == RESULT_OK && data != null && data.getData() != null) setWallpaperFrom(data.getData());
                return;
            default:
                for (int i = panes.size() - 1; i >= 0; i--) {
                    if (panes.get(i).onResult(req, res, data)) return;
                }
                // the screen that asked is gone (Prism was closed behind the file picker): do it anyway
                if (!SettingsView.fileChosen(this, req, res, data)) FeedManagerView.fileChosen(this, req, res, data);
        }
    }

    private void setWallpaperFrom(final Uri uri) {
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                String msg;
                try {
                    InputStream in = getContentResolver().openInputStream(uri);
                    try {
                        WallpaperManager.getInstance(HomeActivity.this).setStream(in);
                    } finally {
                        if (in != null) in.close();
                    }
                    msg = "Wallpaper updated";
                } catch (Exception e) {
                    msg = "Couldn’t set wallpaper";
                }
                final String m = msg;
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        Util.toast(HomeActivity.this, m);
                        wallDarkText = null;
                        updateSystemBars();
                    }
                });
            }
        });
    }

    // ------------------------------------------------------------------ widgets

    /** @param stack when non-null, the widget goes into this Smart Stack instead of onto Home */
    public void addWidget(AppWidgetProviderInfo info, int sx, int sy, HomeItem stack) {
        pendingRebind = null;
        beginAdd(info, sx, sy, stack);
    }

    /** The widget an item names, if its app is still installed. */
    private AppWidgetProviderInfo findProvider(String flat) {
        android.content.ComponentName cn = flat == null ? null : android.content.ComponentName.unflattenFromString(flat);
        if (cn == null) return null;
        try {
            for (AppWidgetProviderInfo p : widgetManager.getInstalledProviders()) {
                if (cn.equals(p.provider)) return p;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /**
     * Sets up again a widget whose link to its app was lost (a restored backup, or the app was
     * reinstalled). It keeps its place and size on Home or in its stack.
     */
    void rebindWidget(HomeItem it) {
        AppWidgetProviderInfo info = findProvider(it.provider);
        if (info == null) {
            Util.toast(this, "That widget’s app isn’t installed");
            return;
        }
        pendingRebind = it;
        beginAdd(info, it.sx, it.sy, null);
    }

    /** The widget last put on Home, or -1 when there was no room for it. */
    private int lastAdded = -1;

    private void tellPinned(android.content.pm.LauncherApps.PinItemRequest r, int id) {
        if (r == null || id < 0) return;
        Bundle b = new Bundle();
        b.putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        try {
            if (r.isValid()) r.accept(b);
        } catch (Exception ignored) {
            // it is on Home either way
        }
    }

    private void beginAdd(AppWidgetProviderInfo info, int sx, int sy, HomeItem stack) {
        pendingPin = null;
        lastAdded = -1;
        pendingStack = stack;
        int id = widgetHost.allocateAppWidgetId();
        pendingWidgetId = id;
        pendingInfo = info;
        pendingSx = sx;
        pendingSy = sy;
        boolean ok = false;
        try {
            ok = widgetManager.bindAppWidgetIdIfAllowed(id, info.getProfile(), info.provider, WidgetHost.firstOptions());
        } catch (Exception ignored) {
        }
        if (ok) {
            configureOrAdd(id, info, sx, sy);
        } else {
            Intent i = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND);
            i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
            i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider);
            i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.getProfile());
            i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, WidgetHost.firstOptions());
            startForResult(i, REQ_BIND);
        }
    }

    private void configureOrAdd(int id, AppWidgetProviderInfo info, int sx, int sy) {
        if (info.configure != null) {
            try {
                widgetHost.startAppWidgetConfigureActivityForResult(this, id, 0, REQ_CONFIGURE, null);
                return;
            } catch (Exception e) {
                // fall through and add without configuring
            }
        }
        finishAdd(id, info, sx, sy);
    }

    private void finishAdd(int id, AppWidgetProviderInfo info, int sx, int sy) {
        pendingInfo = null;
        pendingWidgetId = -1;
        HomeItem st = pendingStack;
        pendingStack = null;
        HomeItem rb = pendingRebind;
        pendingRebind = null;
        if (rb != null) {
            surface.rebound(rb, id);
            return;
        }
        if (st != null) surface.addWidgetToStack(st, id, info.provider.flattenToString());
        else if (surface.addWidgetItem(id, info.provider.flattenToString(), sx, sy)) lastAdded = id;
        tellPinned(pendingPin, lastAdded);
        pendingPin = null;
    }

    private void cancelPendingWidget() {
        if (pendingWidgetId >= 0) deleteWidget(pendingWidgetId);
        pendingWidgetId = -1;
        pendingInfo = null;
        pendingStack = null;
        pendingRebind = null;
        pendingPin = null;
    }

    public void deleteWidget(int id) {
        try {
            widgetHost.deleteAppWidgetId(id);
        } catch (Exception ignored) {
        }
    }

    public View makeWidgetView(HomeItem it) {
        View hv = makeWidgetHostView(it);
        if (!(hv instanceof AppWidgetHostView)) return hv;
        WidgetFrame frame = new WidgetFrame(this);
        frame.addView(hv, new FrameLayout.LayoutParams(-1, -1));
        if (!ownWidget((AppWidgetHostView) hv)) Glass.behind(frame);
        return frame;
    }

    /** The same for a Smart Stack, with the card on the widget itself so the two flip together. */
    View makeStackedWidgetView(HomeItem it) {
        View hv = makeWidgetHostView(it);
        if (hv instanceof AppWidgetHostView && !ownWidget((AppWidgetHostView) hv)) Glass.behind(hv);
        return hv;
    }

    /** Prism's Cut Glass clock as an Android widget: it stands on the wallpaper, with no card. */
    private boolean ownWidget(AppWidgetHostView v) {
        AppWidgetProviderInfo i = v.getAppWidgetInfo();
        return i != null && getPackageName().equals(i.provider.getPackageName());
    }

    /** A system widget's view with rounded corners that keeps the widget told about its size. */
    private View makeWidgetHostView(final HomeItem it) {
        final int widgetId = it.widgetId;
        AppWidgetProviderInfo info = null;
        try {
            if (widgetId >= 0) info = widgetManager.getAppWidgetInfo(widgetId);
        } catch (Exception ignored) {
        }
        if (info == null) {
            // the link to the widget is gone; when its app is still here, a tap sets it up again
            AppWidgetProviderInfo again = findProvider(it.provider);
            String name = null;
            try {
                if (again != null) name = again.loadLabel(getPackageManager());
            } catch (Exception ignored) {
            }
            TextView t = Ui.text(this, again == null ? "Widget unavailable"
                    : "Tap to set up " + (name == null ? "this widget" : name) + " again", 13f, 0xFFFFFFFF, null);
            t.setGravity(Gravity.CENTER);
            int pad = Util.dp(this, 12);
            t.setPadding(pad, pad, pad, pad);
            Glass.behind(t);
            if (again != null) {
                t.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        rebindWidget(it);
                    }
                });
            }
            return t;
        }
        final AppWidgetHostView hv = widgetHost.createView(this, widgetId, info);
        hv.setClipToOutline(true);
        hv.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), Util.dpf(v.getContext(), 22f));
            }
        });
        hv.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (r - l == or - ol && b - t == ob - ot) return;
                WidgetHost.tell(HomeActivity.this, widgetId, r - l, b - t);
            }
        });
        return hv;
    }
}
