package app.personal.launcher;

import android.app.Activity;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.Insets;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * "Add to Home screen" in another app (5.9): a browser's website, a chat, an app's own widget. Android
 * hands the request to the default home app, which asks first. The box opens over that app and leaves
 * you there; a widget is placed on Home, as it may still have something to set up.
 */
public class PinActivity extends Activity implements AppRepo.Listener {
    private LauncherApps.PinItemRequest request;
    private FrameLayout root;
    private LinearLayout box;
    private boolean done;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LauncherApps la = (LauncherApps) getSystemService(Context.LAUNCHER_APPS_SERVICE);
        try {
            request = la.getPinItemRequest(getIntent());
        } catch (Exception ignored) {
        }
        if (request == null || !request.isValid()) {
            finish();
            return;
        }
        Window w = getWindow();
        w.setDecorFitsSystemWindows(false);
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND | WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
        w.setDimAmount(0.42f);
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.setBlurBehindRadius(Util.dp(this, 18));
        w.setAttributes(lp);
        root = new FrameLayout(this);
        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                close();
            }
        });
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return WindowInsets.CONSUMED;
            }
        });
        setContentView(root);
        // Prism may only just have started, and not know the phone's apps yet
        if (LauncherApp.I.apps.isLoaded()) ask();
        else LauncherApp.I.apps.addListener(this);
    }

    @Override
    public void onAppsChanged() {
        LauncherApp.I.apps.removeListener(this);
        if (!isFinishing() && box == null) ask();
    }

    @Override
    protected void onDestroy() {
        LauncherApp.I.apps.removeListener(this);
        super.onDestroy();
    }

    private AppEntry app(String pkg, android.os.UserHandle user) {
        AppEntry first = null;
        for (AppEntry e : LauncherApp.I.apps.all()) if (e.pkg.equals(pkg) && e.user.equals(user) && first == null) first = e;
        return first;
    }

    private void ask() {
        if (request.getRequestType() == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT) {
            ShortcutInfo si = request.getShortcutInfo();
            AppEntry app = si == null ? null : app(si.getPackage(), si.getUserHandle());
            if (app == null) {
                // an app in the private space: Home is no place for what is in there
                refuse("This can’t go on Home");
                return;
            }
            final AppEntry e = Pins.of(app, si);
            HomeModel m = model();
            boolean there = m.findApp(e) != null;
            android.graphics.Bitmap art = LauncherApp.I.icons.get(e);
            show(art, e.label, there ? "Already on Home" : "From " + app.label, there ? null : new Runnable() {
                @Override
                public void run() {
                    addShortcut(e);
                }
            });
        } else if (request.getRequestType() == LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET) {
            final AppWidgetProviderInfo info = request.getAppWidgetProviderInfo(this);
            AppEntry app = info == null ? null : app(info.provider.getPackageName(), info.getProfile());
            if (app == null) {
                refuse("This widget can’t go on Home");
                return;
            }
            String name;
            try {
                name = info.loadLabel(getPackageManager());
            } catch (Exception x) {
                name = app.label;
            }
            show(LauncherApp.I.icons.get(app), name, "Widget from " + app.label, new Runnable() {
                @Override
                public void run() {
                    HomeActivity.pinWidget = request;
                    startActivity(new Intent(PinActivity.this, HomeActivity.class).setAction(HomeActivity.ACTION_PIN_WIDGET)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    close();
                }
            });
        } else {
            refuse("Prism can’t add this");
        }
    }

    private void refuse(String why) {
        Toast.makeText(getApplicationContext(), why, Toast.LENGTH_SHORT).show();
        finish();
    }

    /** Home's layout: the one on screen, or, when Android has closed Home, the saved one. */
    private HomeModel model() {
        HomeActivity a = HomeActivity.I;
        return a != null && a.surface != null ? a.surface.model : HomeModel.load(LauncherApp.I.prefs);
    }

    private void addShortcut(AppEntry e) {
        // room first: the other app is only told yes once the icon has a place
        HomeModel m = model();
        HomeItem it = m.addApp(e);
        if (it == null) {
            refuse("Home is full");
            return;
        }
        boolean kept = false;
        try {
            kept = request.isValid() && request.accept();
        } catch (Exception ignored) {
        }
        if (!kept) {
            m.removeApp(e);
            refuse("Couldn’t add " + e.label + ". Try again from the app it came from");
            return;
        }
        Pins.remember(e);
        HomeActivity a = HomeActivity.I;
        if (a != null && a.surface != null) a.surface.syncHome(false);
        Toast.makeText(getApplicationContext(), it.page == 0 ? "Added " + e.label + " to Home"
                : "Added " + e.label + " to Home, page " + (it.page + 1), Toast.LENGTH_SHORT).show();
        close();
    }

    private void close() {
        if (done) return;
        done = true;
        finish();
        overridePendingTransition(0, android.R.anim.fade_out);
    }

    /** @param add null when there is nothing left to do but close */
    private void show(android.graphics.Bitmap art, String name, String from, final Runnable add) {
        final Pal pal = Pal.pane(this);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setClickable(true);
        box.setBackground(Aurora.panel(this, Util.dpf(this, Aurora.R_CARD), false));
        int pad = Util.dp(this, Aurora.PAD_DP);
        box.setPadding(pad, pad, pad, pad);
        box.addView(Aurora.label(this, "Add to Home"));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView iv = new ImageView(this);
        iv.setImageBitmap(art);
        int sz = LauncherApp.I.icons.sizePx;
        row.addView(iv, new LinearLayout.LayoutParams(sz, sz));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Ui.ellipsized(this, name, 18f, pal.text, Ui.medium(), 2));
        col.addView(Ui.ellipsized(this, from, 14f, pal.text2, null, 2));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1f);
        cl.leftMargin = Util.dp(this, 14);
        row.addView(col, cl);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
        rl.topMargin = Util.dp(this, 14);
        rl.bottomMargin = Util.dp(this, 18);
        box.addView(row, rl);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        if (add != null) {
            TextView cancel = Ui.text(this, "Cancel", 16f, pal.text2, Ui.medium());
            cancel.setGravity(Gravity.CENTER);
            Rows.dim(cancel);
            cancel.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    close();
                }
            });
            buttons.addView(cancel, new LinearLayout.LayoutParams(0, Util.dp(this, Aurora.BTN_DP), 1f));
        }
        TextView yes = Prompts.primaryButton(this, pal, add == null ? "OK" : "Add");
        yes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (done) return; // two quick taps
                if (add == null) {
                    close();
                    return;
                }
                Util.confirm(v);
                add.run();
            }
        });
        LinearLayout.LayoutParams yl = new LinearLayout.LayoutParams(0, Util.dp(this, Aurora.BTN_DP), 1f);
        if (add != null) yl.leftMargin = Util.dp(this, 10);
        buttons.addView(yes, yl);
        box.addView(buttons, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        int up = Util.dp(this, 14);
        bl.setMargins(pad, up, pad, up);
        root.addView(box, bl);
        Aurora.fonts(root);
        box.setAlpha(0f);
        box.setTranslationY(Util.dpf(this, 24));
        box.animate().alpha(1f).translationY(0f).setDuration(180).start();
    }
}
