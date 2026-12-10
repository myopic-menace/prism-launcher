package app.personal.launcher;

import android.app.Activity;
import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Insets;
import android.graphics.Outline;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.window.BackEvent;
import android.window.OnBackAnimationCallback;
import android.window.OnBackInvokedCallback;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

/* loaded from: classes.dex */
public class HomeActivity extends Activity {
    private static final int HOST_ID = 1024;
    public static HomeActivity I = null;
    static final int REQ_BIND = 101;
    static final int REQ_CONFIGURE = 102;
    static final int REQ_FOLDER = 103;
    static final int REQ_ICON = 106;
    static final int REQ_PERMS = 104;
    static final int REQ_WALLPAPER = 105;
    private static int reopenSettingsY = -1;
    private OnBackInvokedCallback backCallback;
    private BackPreview backPreview;
    private float blurAmount;
    private Consumer<Boolean> blurListener;
    private int blurMaxPx;
    private volatile boolean blurSupported;
    private long chargePendingAt;
    private BroadcastReceiver chargeReceiver;
    Hud hud;
    private ImageCallback imageCb;
    public int imeBottom;
    private boolean inFront;
    public int insetBottom;
    public int insetLeft;
    public int insetRight;
    public int insetTop;
    public Pal pal;
    private FrameLayout paneLayer;
    public Pal panePal;
    private AppWidgetProviderInfo pendingInfo;
    private boolean pendingNoteBar;
    private HomeItem pendingRebind;
    private HomeItem pendingStack;
    private int pendingSx;
    private int pendingSy;
    private boolean resumed;
    private FrameLayout root;
    private View scrimView;
    private boolean stopped;
    public HomeSurface surface;
    private WallpaperManager.OnColorsChangedListener wallColors;
    private Boolean wallDarkText;
    private boolean wallRefresh;
    public AppWidgetHost widgetHost;
    public AppWidgetManager widgetManager;
    private final List<Pane> panes = new ArrayList();
    private int lastRadius = -1;
    private int pendingWidgetId = -1;

    interface BackPreview {
        void cancel();

        void commit();

        void progress(float f);
    }

    public interface ImageCallback {
        void onImage(Bitmap bitmap);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applyWallpaperColours() {
        this.wallRefresh = false;
        LauncherApp.I.icons.clear();
        LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.HomeActivity.6
            @Override // java.lang.Runnable
            public void run() {
                if (HomeActivity.this.isFinishing() || HomeActivity.this.isDestroyed()) {
                    return;
                }
                HomeActivity.this.recreate();
            }
        });
    }

    private void beginAdd(AppWidgetProviderInfo appWidgetProviderInfo, int i, int i2, HomeItem homeItem) {
        this.pendingStack = homeItem;
        int allocateAppWidgetId = this.widgetHost.allocateAppWidgetId();
        this.pendingWidgetId = allocateAppWidgetId;
        this.pendingInfo = appWidgetProviderInfo;
        this.pendingSx = i;
        this.pendingSy = i2;
        boolean z = false;
        try {
            z = this.widgetManager.bindAppWidgetIdIfAllowed(allocateAppWidgetId, appWidgetProviderInfo.getProfile(), appWidgetProviderInfo.provider, null);
        } catch (Exception e) {
        }
        if (z) {
            configureOrAdd(allocateAppWidgetId, appWidgetProviderInfo, i, i2);
            return;
        }
        Intent intent = new Intent("android.appwidget.action.APPWIDGET_BIND");
        intent.putExtra("appWidgetId", allocateAppWidgetId);
        intent.putExtra("appWidgetProvider", appWidgetProviderInfo.provider);
        intent.putExtra("appWidgetProviderProfile", appWidgetProviderInfo.getProfile());
        startForResult(intent, REQ_BIND);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public BackPreview beginBackPreview() {
        Pane pane = topPane();
        return pane != null ? pane.backPreview() : this.surface.backPreview();
    }

    private void cancelPendingWidget() {
        if (this.pendingWidgetId >= 0) {
            deleteWidget(this.pendingWidgetId);
        }
        this.pendingWidgetId = -1;
        this.pendingInfo = null;
        this.pendingStack = null;
        this.pendingRebind = null;
    }

    private void configureOrAdd(int i, AppWidgetProviderInfo appWidgetProviderInfo, int i2, int i3) {
        if (appWidgetProviderInfo.configure != null) {
            try {
                this.widgetHost.startAppWidgetConfigureActivityForResult(this, i, 0, REQ_CONFIGURE, null);
                return;
            } catch (Exception e) {
            }
        }
        finishAdd(i, appWidgetProviderInfo, i2, i3);
    }

    private void dismissPanes() {
        Iterator it = new ArrayList(this.panes).iterator();
        while (it.hasNext()) {
            popPane((Pane) it.next());
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void dispatchInsets() {
        this.surface.onInsets(this.insetTop, this.insetBottom, this.insetLeft, this.insetRight, this.imeBottom);
        Iterator<Pane> it = this.panes.iterator();
        while (it.hasNext()) {
            it.next().onInsets(this.insetTop, this.insetBottom, this.insetLeft, this.insetRight, this.imeBottom);
        }
    }

    private AppWidgetProviderInfo findProvider(String str) {
        ComponentName unflattenFromString = str == null ? null : ComponentName.unflattenFromString(str);
        if (unflattenFromString == null) {
            return null;
        }
        try {
            for (AppWidgetProviderInfo appWidgetProviderInfo : this.widgetManager.getInstalledProviders()) {
                if (unflattenFromString.equals(appWidgetProviderInfo.provider)) {
                    return appWidgetProviderInfo;
                }
            }
        } catch (Exception e) {
        }
        return null;
    }

    private void finishAdd(int i, AppWidgetProviderInfo appWidgetProviderInfo, int i2, int i3) {
        this.pendingInfo = null;
        this.pendingWidgetId = -1;
        HomeItem homeItem = this.pendingStack;
        this.pendingStack = null;
        HomeItem homeItem2 = this.pendingRebind;
        this.pendingRebind = null;
        if (homeItem2 != null) {
            this.surface.rebound(homeItem2, i);
        } else if (homeItem != null) {
            this.surface.addWidgetToStack(homeItem, i, appWidgetProviderInfo.provider.flattenToString());
        } else {
            this.surface.addWidgetItem(i, appWidgetProviderInfo.provider.flattenToString(), i2, i3);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleBack() {
        Pane pane = topPane();
        if (pane == null) {
            this.surface.onBack();
        } else {
            if (pane.onBack()) {
                return;
            }
            pane.dismiss();
        }
    }

    private void handleIntent(Intent intent, boolean z) {
        if (intent == null) {
            return;
        }
        if (FeedSync.ACTION_OPEN_ARTICLE.equals(intent.getAction())) {
            long longExtra = intent.getLongExtra(FeedSync.EXTRA_ARTICLE, -1L);
            intent.setAction(null);
            dismissPanes();
            this.surface.goHome();
            if (longExtra > 0) {
                openReader(new long[]{longExtra}, 0);
                return;
            } else {
                this.surface.pager.snapTo(0, 0.0f);
                return;
            }
        }
        if ("app.personal.launcher.NOTE_BAR_ON".equals(intent.getAction())) {
            intent.setAction(null);
            turnOnNoteBar();
        } else if (z && "android.intent.action.MAIN".equals(intent.getAction())) {
            dismissPanes();
            this.surface.goHome();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void removeImmediately(Pane pane) {
        this.panes.remove(pane);
        this.paneLayer.removeView(pane);
        pane.onHidden();
        updateAurora();
    }

    private void setWallpaperFrom(final Uri uri) {
        LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.HomeActivity.13
            @Override // java.lang.Runnable
            public void run() {
                final String str;
                try {
                    InputStream openInputStream = HomeActivity.this.getContentResolver().openInputStream(uri);
                    try {
                        WallpaperManager.getInstance(HomeActivity.this).setStream(openInputStream);
                        str = "Wallpaper updated";
                    } finally {
                        if (openInputStream != null) {
                            openInputStream.close();
                        }
                    }
                } catch (Exception e) {
                    str = "Couldn’t set wallpaper";
                }
                LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.HomeActivity.13.1
                    @Override // java.lang.Runnable
                    public void run() {
                        Util.toast(HomeActivity.this, str);
                        HomeActivity.this.wallDarkText = null;
                        HomeActivity.this.updateSystemBars();
                    }
                });
            }
        });
    }

    private <T extends Pane> boolean topIs(Class<T> cls) {
        Pane pane = topPane();
        return pane != null && cls.isInstance(pane);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public Pane topPane() {
        for (int size = this.panes.size() - 1; size >= 0; size--) {
            if (!this.panes.get(size).isClosing()) {
                return this.panes.get(size);
            }
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateAurora() {
        boolean z;
        boolean z2 = false;
        Iterator<Pane> it = this.panes.iterator();
        while (true) {
            z = z2;
            if (!it.hasNext()) {
                break;
            } else {
                z2 = it.next().style() == 0 ? true : z;
            }
        }
        boolean z3 = Gfx.driftPaused;
        Gfx.driftPaused = z;
        if (!z3 || z || this.surface == null) {
            return;
        }
        this.surface.resumeAurora();
    }

    private boolean wallpaperWantsDarkText() {
        boolean z = true;
        if (this.wallDarkText == null) {
            try {
                WallpaperColors wallpaperColors = WallpaperManager.getInstance(this).getWallpaperColors(1);
                if (wallpaperColors == null) {
                    z = false;
                } else if ((wallpaperColors.getColorHints() & 1) == 0) {
                    z = false;
                }
            } catch (Exception e) {
                z = false;
            }
            this.wallDarkText = Boolean.valueOf(z);
        }
        return this.wallDarkText.booleanValue();
    }

    private void watchBlurSupport() {
        this.blurMaxPx = Util.dp(this, 34.0f);
        try {
            WindowManager windowManager = (WindowManager) getSystemService("window");
            this.blurSupported = windowManager.isCrossWindowBlurEnabled();
            this.blurListener = new Consumer<Boolean>() { // from class: app.personal.launcher.HomeActivity.7
                @Override // java.util.function.Consumer
                public void accept(Boolean bool) {
                    HomeActivity.this.blurSupported = bool.booleanValue();
                    LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.HomeActivity.7.1
                        @Override // java.lang.Runnable
                        public void run() {
                            HomeActivity.this.applyBlurPref();
                        }
                    });
                }
            };
            windowManager.addCrossWindowBlurEnabledListener(LauncherApp.I.io, this.blurListener);
        } catch (Exception e) {
        }
    }

    public void addWidget(AppWidgetProviderInfo appWidgetProviderInfo, int i, int i2) {
        addWidget(appWidgetProviderInfo, i, i2, null);
    }

    public void addWidget(AppWidgetProviderInfo appWidgetProviderInfo, int i, int i2, HomeItem homeItem) {
        this.pendingRebind = null;
        beginAdd(appWidgetProviderInfo, i, i2, homeItem);
    }

    public void applyBlurPref() {
        this.lastRadius = -1;
        setBlur(this.blurAmount);
    }

    public void copy(String str) {
        ClipboardManager clipboardManager = (ClipboardManager) getSystemService("clipboard");
        if (clipboardManager != null) {
            clipboardManager.setPrimaryClip(ClipData.newPlainText("result", str));
        }
        Util.toast(this, "Copied " + str);
    }

    public void deleteWidget(int i) {
        try {
            this.widgetHost.deleteAppWidgetId(i);
        } catch (Exception e) {
        }
    }

    boolean isResumedNow() {
        return this.resumed;
    }

    public View makeWidgetHostView(final HomeItem homeItem) {
        AppWidgetProviderInfo appWidgetProviderInfo;
        String str;
        String sb;
        int i = homeItem.widgetId;
        if (i >= 0) {
            try {
                appWidgetProviderInfo = this.widgetManager.getAppWidgetInfo(i);
            } catch (Exception e) {
                appWidgetProviderInfo = null;
            }
        } else {
            appWidgetProviderInfo = null;
        }
        if (appWidgetProviderInfo != null) {
            final AppWidgetHostView createView = this.widgetHost.createView(this, i, appWidgetProviderInfo);
            createView.setClipToOutline(true);
            createView.setOutlineProvider(new ViewOutlineProvider() { // from class: app.personal.launcher.HomeActivity.15
                @Override // android.view.ViewOutlineProvider
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), Util.dpf(view.getContext(), 22.0f));
                }
            });
            createView.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { // from class: app.personal.launcher.HomeActivity.16
                @Override // android.view.View.OnLayoutChangeListener
                public void onLayoutChange(View view, int i2, int i3, int i4, int i5, int i6, int i7, int i8, int i9) {
                    if (i4 - i2 == i8 - i6 && i5 - i3 == i9 - i7) {
                        return;
                    }
                    float f = HomeActivity.this.getResources().getDisplayMetrics().density;
                    int round = Math.round((i4 - i2) / f);
                    int round2 = Math.round((i5 - i3) / f);
                    try {
                        createView.updateAppWidgetSize(new Bundle(), round, round2, round, round2);
                    } catch (Exception e2) {
                    }
                }
            });
            return createView;
        }
        AppWidgetProviderInfo findProvider = findProvider(homeItem.provider);
        if (findProvider != null) {
            try {
                str = findProvider.loadLabel(getPackageManager());
            } catch (Exception e2) {
                str = null;
            }
        } else {
            str = null;
        }
        if (findProvider == null) {
            sb = "Widget unavailable";
        } else {
            StringBuilder append = new StringBuilder().append("Tap to set up ");
            if (str == null) {
                str = "this widget";
            }
            sb = append.append(str).append(" again").toString();
        }
        TextView text = Ui.text(this, sb, 13.0f, -1, null);
        text.setGravity(17);
        int dp = Util.dp(this, 12.0f);
        text.setPadding(dp, dp, dp, dp);
        text.setBackground(Gfx.round(1426063360, Util.dpf(this, 22.0f)));
        if (findProvider == null) {
            return text;
        }
        text.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.HomeActivity.14
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                HomeActivity.this.rebindWidget(homeItem);
            }
        });
        return text;
    }

    public View makeWidgetView(HomeItem homeItem) {
        View makeWidgetHostView = makeWidgetHostView(homeItem);
        if (!(makeWidgetHostView instanceof AppWidgetHostView)) {
            return makeWidgetHostView;
        }
        WidgetFrame widgetFrame = new WidgetFrame(this);
        widgetFrame.addView(makeWidgetHostView, new FrameLayout.LayoutParams(-1, -1));
        return widgetFrame;
    }

    @Override // android.app.Activity
    protected void onActivityResult(int i, int i2, Intent intent) {
        super.onActivityResult(i, i2, intent);
        if ((i == REQ_BIND || i == REQ_CONFIGURE) && this.pendingInfo == null && this.pendingWidgetId >= 0) {
            try {
                this.pendingInfo = this.widgetManager.getAppWidgetInfo(this.pendingWidgetId);
            } catch (Exception e) {
            }
        }
        switch (i) {
            case REQ_BIND /* 101 */:
                if (i2 != -1 || this.pendingInfo == null) {
                    cancelPendingWidget();
                    break;
                } else {
                    configureOrAdd(this.pendingWidgetId, this.pendingInfo, this.pendingSx, this.pendingSy);
                    break;
                }
                break;
            case REQ_CONFIGURE /* 102 */:
                if (i2 != -1 || this.pendingInfo == null) {
                    cancelPendingWidget();
                    break;
                } else {
                    finishAdd(this.pendingWidgetId, this.pendingInfo, this.pendingSx, this.pendingSy);
                    break;
                }
                break;
            case REQ_FOLDER /* 103 */:
                if (i2 == -1 && intent != null && intent.getData() != null) {
                    FileIndex.addRoot(this, intent.getData());
                    Util.toast(this, "Indexing folder…");
                    Pane pane = topPane();
                    if (pane != null) {
                        pane.onUncovered();
                    }
                    LauncherApp.I.main.postDelayed(new Runnable() { // from class: app.personal.launcher.HomeActivity.11
                        @Override // java.lang.Runnable
                        public void run() {
                            HomeActivity.this.surface.search.refresh();
                        }
                    }, 2500L);
                    break;
                }
                break;
            case REQ_PERMS /* 104 */:
            default:
                for (int size = this.panes.size() - 1; size >= 0 && !this.panes.get(size).onResult(i, i2, intent); size--) {
                }
            case REQ_WALLPAPER /* 105 */:
                if (i2 == -1 && intent != null && intent.getData() != null) {
                    setWallpaperFrom(intent.getData());
                    break;
                }
                break;
            case REQ_ICON /* 106 */:
                if (i2 != -1) {
                    this.imageCb = null;
                }
                if (i2 == -1 && intent != null && intent.getData() != null && this.imageCb != null) {
                    final Uri data = intent.getData();
                    final ImageCallback imageCallback = this.imageCb;
                    this.imageCb = null;
                    LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.HomeActivity.12
                        @Override // java.lang.Runnable
                        public void run() {
                            try {
                                InputStream openInputStream = HomeActivity.this.getContentResolver().openInputStream(data);
                                if (openInputStream == null) {
                                    throw new IOException("No data");
                                }
                                BitmapFactory.Options options = new BitmapFactory.Options();
                                options.inSampleSize = 1;
                                try {
                                    BitmapFactory.Options options2 = new BitmapFactory.Options();
                                    options2.inJustDecodeBounds = true;
                                    ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                                    byte[] bArr = new byte[16384];
                                    while (true) {
                                        int read = openInputStream.read(bArr);
                                        if (read <= 0) {
                                            break;
                                        } else {
                                            byteArrayOutputStream.write(bArr, 0, read);
                                        }
                                    }
                                    byte[] byteArray = byteArrayOutputStream.toByteArray();
                                    BitmapFactory.decodeByteArray(byteArray, 0, byteArray.length, options2);
                                    while (Math.max(options2.outWidth, options2.outHeight) / options.inSampleSize > HomeActivity.HOST_ID) {
                                        options.inSampleSize *= 2;
                                    }
                                    final Bitmap decodeByteArray = BitmapFactory.decodeByteArray(byteArray, 0, byteArray.length, options);
                                    if (decodeByteArray != null) {
                                        LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.HomeActivity.12.1
                                            @Override // java.lang.Runnable
                                            public void run() {
                                                imageCallback.onImage(decodeByteArray);
                                            }
                                        });
                                    }
                                } finally {
                                    if (openInputStream != null) {
                                        openInputStream.close();
                                    }
                                }
                            } catch (Throwable th) {
                                LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.HomeActivity.12.2
                                    @Override // java.lang.Runnable
                                    public void run() {
                                        Util.toast(HomeActivity.this, "Couldn’t read that image");
                                    }
                                });
                            }
                        }
                    });
                    break;
                }
                break;
        }
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        this.pal = Pal.of(this);
        this.panePal = Pal.pane(this);
        I = this;
        Tint.changed();
        try {
            Tint.setWallpaperColors(WallpaperManager.getInstance(this).getWallpaperColors(1));
        } catch (Exception e) {
        }
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(0));
        window.setDecorFitsSystemWindows(false);
        window.setSoftInputMode(48);
        window.setNavigationBarContrastEnforced(false);
        window.setStatusBarContrastEnforced(false);
        this.widgetManager = AppWidgetManager.getInstance(this);
        this.widgetHost = new AppWidgetHost(this, HOST_ID);
        this.root = new FrameLayout(this);
        this.scrimView = new View(this);
        this.scrimView.setBackgroundColor(this.pal.night ? -16777216 : -1);
        this.scrimView.setVisibility(8);
        this.root.addView(this.scrimView, new FrameLayout.LayoutParams(-1, -1));
        this.surface = new HomeSurface(this);
        this.root.addView(this.surface, new FrameLayout.LayoutParams(-1, -1));
        this.paneLayer = new FrameLayout(this);
        this.root.addView(this.paneLayer, new FrameLayout.LayoutParams(-1, -1));
        this.hud = new Hud(this);
        this.root.addView(this.hud, new FrameLayout.LayoutParams(-1, -1));
        setContentView(this.root);
        this.root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { // from class: app.personal.launcher.HomeActivity.1
            @Override // android.view.View.OnApplyWindowInsetsListener
            public WindowInsets onApplyWindowInsets(View view, WindowInsets windowInsets) {
                Insets insets = windowInsets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                Insets insets2 = windowInsets.getInsets(WindowInsets.Type.ime());
                HomeActivity.this.insetTop = insets.top;
                HomeActivity.this.insetBottom = insets.bottom;
                HomeActivity.this.insetLeft = insets.left;
                HomeActivity.this.insetRight = insets.right;
                HomeActivity.this.imeBottom = insets2.bottom;
                HomeActivity.this.hud.setInsets(Math.max(insets.bottom, insets2.bottom));
                HomeActivity.this.dispatchInsets();
                return WindowInsets.CONSUMED;
            }
        });
        this.root.requestApplyInsets();
        this.backCallback = new OnBackAnimationCallback() { // from class: app.personal.launcher.HomeActivity.2
            @Override // android.window.OnBackAnimationCallback
            public void onBackCancelled() {
                BackPreview backPreview = HomeActivity.this.backPreview;
                HomeActivity.this.backPreview = null;
                if (backPreview != null) {
                    backPreview.cancel();
                }
            }

            @Override // android.window.OnBackInvokedCallback
            public void onBackInvoked() {
                BackPreview backPreview = HomeActivity.this.backPreview;
                HomeActivity.this.backPreview = null;
                if (backPreview != null) {
                    backPreview.commit();
                } else {
                    HomeActivity.this.handleBack();
                }
            }

            @Override // android.window.OnBackAnimationCallback
            public void onBackProgressed(BackEvent backEvent) {
                if (HomeActivity.this.backPreview != null) {
                    HomeActivity.this.backPreview.progress(backEvent.getProgress());
                }
            }

            @Override // android.window.OnBackAnimationCallback
            public void onBackStarted(BackEvent backEvent) {
                if (HomeActivity.this.backPreview != null) {
                    HomeActivity.this.backPreview.cancel();
                }
                HomeActivity.this.backPreview = HomeActivity.this.beginBackPreview();
            }
        };
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, this.backCallback);
        this.wallColors = new WallpaperManager.OnColorsChangedListener() { // from class: app.personal.launcher.HomeActivity.3
            @Override // android.app.WallpaperManager.OnColorsChangedListener
            public void onColorsChanged(WallpaperColors wallpaperColors, int i) {
                HomeActivity.this.wallDarkText = null;
                HomeActivity.this.updateSystemBars();
                if ((i & 1) == 0 || !Tint.setWallpaperColors(wallpaperColors)) {
                    return;
                }
                HomeActivity.this.wallRefresh = true;
                if (HomeActivity.this.resumed) {
                    return;
                }
                HomeActivity.this.applyWallpaperColours();
            }
        };
        try {
            WallpaperManager.getInstance(this).addOnColorsChangedListener(this.wallColors, LauncherApp.I.main);
        } catch (Exception e2) {
        }
        this.chargeReceiver = new BroadcastReceiver() { // from class: app.personal.launcher.HomeActivity.4
            @Override // android.content.BroadcastReceiver
            public void onReceive(Context context, Intent intent) {
                if (HomeActivity.this.resumed && HomeActivity.this.inFront && HomeActivity.this.panes.isEmpty()) {
                    HomeActivity.this.surface.playChargeGlow();
                } else {
                    HomeActivity.this.chargePendingAt = SystemClock.uptimeMillis();
                }
            }
        };
        try {
            registerReceiver(this.chargeReceiver, new IntentFilter("android.intent.action.ACTION_POWER_CONNECTED"), 4);
        } catch (Exception e3) {
        }
        if (bundle != null && bundle.getInt("pw_id", -1) >= 0) {
            this.pendingWidgetId = bundle.getInt("pw_id", -1);
            this.pendingSx = bundle.getInt("pw_sx", 2);
            this.pendingSy = bundle.getInt("pw_sy", 2);
            int i = bundle.getInt("pw_stack", -1);
            if (i >= 0 && i < this.surface.model.items.size() && this.surface.model.items.get(i).isStack()) {
                this.pendingStack = this.surface.model.items.get(i);
            }
        }
        watchBlurSupport();
        setBlur(0.0f);
        Torch.listen(this);
        handleIntent(getIntent(), false);
        if (reopenSettingsY >= 0) {
            SettingsView settingsView = new SettingsView(this);
            settingsView.restoreScrollY = reopenSettingsY;
            reopenSettingsY = -1;
            settingsView.instantly();
            pushPane(settingsView);
        }
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        super.onDestroy();
        if (this.backCallback != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(this.backCallback);
        }
        try {
            if (this.blurListener != null) {
                ((WindowManager) getSystemService("window")).removeCrossWindowBlurEnabledListener(this.blurListener);
            }
        } catch (Exception e) {
        }
        try {
            if (this.wallColors != null) {
                WallpaperManager.getInstance(this).removeOnColorsChangedListener(this.wallColors);
            }
        } catch (Exception e2) {
        }
        try {
            if (this.chargeReceiver != null) {
                unregisterReceiver(this.chargeReceiver);
            }
        } catch (Exception e3) {
        }
        if (I == this) {
            I = null;
        }
    }

    @Override // android.app.Activity
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent, true);
    }

    @Override // android.app.Activity
    protected void onPause() {
        super.onPause();
        this.inFront = false;
        updateTilt();
    }

    @Override // android.app.Activity
    public void onRequestPermissionsResult(int i, String[] strArr, int[] iArr) {
        super.onRequestPermissionsResult(i, strArr, iArr);
        if (this.pendingNoteBar) {
            this.pendingNoteBar = false;
            if (NoteBar.allowed(this)) {
                NoteBar.set(this, true);
            } else {
                LauncherApp.I.prefs.setNoteBar(false);
                Util.toast(this, "Notifications are off for Prism, so the note can't be shown there");
            }
        }
        this.surface.search.refresh();
        Iterator it = new ArrayList(this.panes).iterator();
        while (it.hasNext()) {
            ((Pane) it.next()).onPermissionResult(i, strArr, iArr);
        }
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        this.surface.syncBlur();
        updateSystemBars();
        this.inFront = true;
        updateTilt();
        this.surface.onReturn();
        if (this.stopped) {
            this.stopped = false;
            if (this.panes.isEmpty()) {
                this.surface.playSettle();
            }
        }
        if (this.chargePendingAt > 0 && SystemClock.uptimeMillis() - this.chargePendingAt < 60000 && this.panes.isEmpty()) {
            LauncherApp.I.main.postDelayed(new Runnable() { // from class: app.personal.launcher.HomeActivity.5
                @Override // java.lang.Runnable
                public void run() {
                    if (HomeActivity.this.inFront) {
                        HomeActivity.this.surface.playChargeGlow();
                    }
                }
            }, 350L);
        }
        this.chargePendingAt = 0L;
    }

    @Override // android.app.Activity
    protected void onSaveInstanceState(Bundle bundle) {
        super.onSaveInstanceState(bundle);
        if (this.pendingWidgetId >= 0) {
            bundle.putInt("pw_id", this.pendingWidgetId);
            bundle.putInt("pw_sx", this.pendingSx);
            bundle.putInt("pw_sy", this.pendingSy);
            bundle.putInt("pw_stack", this.pendingStack == null ? -1 : this.surface.model.items.indexOf(this.pendingStack));
        }
    }

    @Override // android.app.Activity
    protected void onStart() {
        super.onStart();
        this.resumed = true;
        try {
            this.widgetHost.startListening();
        } catch (Exception e) {
        }
    }

    @Override // android.app.Activity
    protected void onStop() {
        super.onStop();
        try {
            this.widgetHost.stopListening();
        } catch (Exception e) {
        }
        this.resumed = false;
        this.stopped = true;
        if (this.wallRefresh) {
            applyWallpaperColours();
        }
        this.hud.commit();
        Notes.flush();
        this.surface.onLeave();
    }

    public void openFeedManager() {
        if (topIs(FeedManagerView.class)) {
            return;
        }
        pushPane(new FeedManagerView(this));
    }

    public void openReader(long[] jArr, int i) {
        pushPane(new ReaderView(this, jArr, i));
    }

    public void openSettings() {
        if (topIs(SettingsView.class)) {
            return;
        }
        pushPane(new SettingsView(this));
    }

    public void openSettingsAt(String str) {
        if ("Colours & Gradient".equals(str)) {
            openSettings();
            pushPane(new ColoursPane(this));
            return;
        }
        Pane pane = topPane();
        if (pane instanceof SettingsView) {
            ((SettingsView) pane).focusOn(str);
            return;
        }
        SettingsView settingsView = new SettingsView(this);
        settingsView.pendingFocus = str;
        pushPane(settingsView);
    }

    public void openWallpaper() {
        Intent intent = new Intent("android.intent.action.SET_WALLPAPER");
        if (intent.resolveActivity(getPackageManager()) != null) {
            startSafely(Intent.createChooser(intent, "Wallpaper"));
            return;
        }
        Intent intent2 = new Intent("android.intent.action.GET_CONTENT");
        intent2.setType("image/*");
        intent2.addCategory("android.intent.category.OPENABLE");
        startForResult(intent2, REQ_WALLPAPER);
    }

    public void openWidgetPicker() {
        pushPane(new WidgetPicker(this));
    }

    public void pickFolder() {
        startForResult(new Intent("android.intent.action.OPEN_DOCUMENT_TREE"), REQ_FOLDER);
    }

    public void pickImage(ImageCallback imageCallback) {
        this.imageCb = imageCallback;
        Intent intent = new Intent("android.intent.action.GET_CONTENT");
        intent.setType("image/*");
        intent.addCategory("android.intent.category.OPENABLE");
        startForResult(intent, REQ_ICON);
    }

    public void popPane(final Pane pane) {
        if (!this.panes.contains(pane) || pane.isClosing()) {
            return;
        }
        InputMethodManager inputMethodManager = (InputMethodManager) getSystemService("input_method");
        if (inputMethodManager != null) {
            inputMethodManager.hideSoftInputFromWindow(pane.getWindowToken(), 0);
        }
        pane.animateOut(new Runnable() { // from class: app.personal.launcher.HomeActivity.9
            @Override // java.lang.Runnable
            public void run() {
                HomeActivity.this.paneLayer.removeView(pane);
                HomeActivity.this.panes.remove(pane);
                HomeActivity.this.updateAurora();
                HomeActivity.this.updateSystemBars();
                Pane pane2 = HomeActivity.this.topPane();
                if (pane2 != null) {
                    pane2.onUncovered();
                }
                if (Tint.pendingRefresh && HomeActivity.this.panes.isEmpty()) {
                    Tint.pendingRefresh = false;
                    LauncherApp.I.icons.clear();
                    HomeActivity.this.recreate();
                }
            }
        });
    }

    public void pushPane(final Pane pane) {
        View view = topPane();
        if (pane.style() == 0) {
            if (view == null) {
                view = this.surface;
            }
            pane.below = view;
        }
        this.panes.add(pane);
        if (pane.style() == 0) {
            Gfx.driftPaused = true;
        }
        this.paneLayer.addView(pane, new FrameLayout.LayoutParams(-1, -1));
        pane.onInsets(this.insetTop, this.insetBottom, this.insetLeft, this.insetRight, this.imeBottom);
        pane.post(new Runnable() { // from class: app.personal.launcher.HomeActivity.8
            @Override // java.lang.Runnable
            public void run() {
                pane.animateIn();
                HomeActivity.this.updateSystemBars();
            }
        });
    }

    void rebindWidget(HomeItem homeItem) {
        AppWidgetProviderInfo findProvider = findProvider(homeItem.provider);
        if (findProvider == null) {
            Util.toast(this, "That widget’s app isn’t installed");
        } else {
            this.pendingRebind = homeItem;
            beginAdd(findProvider, homeItem.sx, homeItem.sy, null);
        }
    }

    void recreateInSettings(int i) {
        reopenSettingsY = Math.max(0, i);
        recreate();
    }

    public void replaceReader(final Pane pane, long[] jArr, int i) {
        ReaderView readerView = new ReaderView(this, jArr, i);
        pushPane(readerView);
        readerView.below = pane.below;
        LauncherApp.I.main.postDelayed(new Runnable() { // from class: app.personal.launcher.HomeActivity.10
            @Override // java.lang.Runnable
            public void run() {
                if (HomeActivity.this.panes.contains(pane)) {
                    HomeActivity.this.removeImmediately(pane);
                }
            }
        }, 520L);
    }

    public void requestPerms(String[] strArr) {
        requestPermissions(strArr, REQ_PERMS);
    }

    public void setBlur(float f) {
        float f2;
        this.blurAmount = Util.clamp(f, 0.0f, 1.0f);
        int round = (LauncherApp.I.prefs.blur() && this.blurSupported) ? Math.round(this.blurAmount * this.blurMaxPx) : 0;
        if (round != this.lastRadius) {
            this.lastRadius = round;
            try {
                getWindow().setBackgroundBlurRadius(round);
            } catch (Exception e) {
            }
        }
        if (this.blurAmount < 0.01f) {
            f2 = 0.0f;
        } else {
            f2 = (round > 0 ? 0.24f : 0.39f) * this.blurAmount;
        }
        if (f2 <= 0.0f) {
            if (this.scrimView.getVisibility() != 8) {
                this.scrimView.setVisibility(8);
            }
        } else {
            this.scrimView.setAlpha(f2);
            if (this.scrimView.getVisibility() != 0) {
                this.scrimView.setVisibility(0);
            }
        }
    }

    public void share(String str, String str2) {
        Intent intent = new Intent("android.intent.action.SEND");
        intent.setType("text/plain");
        intent.putExtra("android.intent.extra.TEXT", (str == null ? "" : str + "\n") + str2);
        startSafely(Intent.createChooser(intent, null));
    }

    public void startForResult(Intent intent, int i) {
        try {
            startActivityForResult(intent, i);
        } catch (Exception e) {
            Util.toast(this, "Nothing available to handle that");
        }
    }

    public void startSafely(Intent intent) {
        try {
            startActivity(intent);
        } catch (Exception e) {
            Util.toast(this, "No app can open this");
        }
    }

    public void toast(String str, String str2, Runnable runnable, Runnable runnable2) {
        this.hud.show(str, str2, runnable, runnable2);
    }

    void turnOnNoteBar() {
        if (NoteBar.allowed(this)) {
            NoteBar.set(this, true);
        } else {
            this.pendingNoteBar = true;
            requestPerms(new String[]{"android.permission.POST_NOTIFICATIONS"});
        }
    }

    void updateSystemBars() {
        boolean z = true;
        if (this.surface == null) {
            return;
        }
        boolean wallpaperWantsDarkText = wallpaperWantsDarkText();
        boolean z2 = topPane() != null && topPane().style() == 0;
        if (!z2 && !this.surface.coversWallpaper()) {
            z = wallpaperWantsDarkText;
        } else if (this.pal.night) {
            z = false;
        }
        if (topPane() instanceof ReaderView) {
            z = ((ReaderView) topPane()).lightTheme();
        }
        if (this.hud != null) {
            this.hud.setOverPane(z2);
        }
        updateTilt();
        WindowInsetsController insetsController = getWindow().getInsetsController();
        if (insetsController != null) {
            insetsController.setSystemBarsAppearance(z ? 24 : 0, 24);
        }
    }

    void updateTilt() {
        if (this.inFront && topPane() == null && this.surface != null && this.surface.wantsTilt()) {
            Tilt.I.start(this);
        } else {
            Tilt.I.stop();
        }
    }
}
