package app.personal.launcher;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.IntentSender;
import android.content.pm.LauncherApps;
import android.content.pm.LauncherUserInfo;
import android.content.pm.ResolveInfo;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Bundle;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;
import android.view.View;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONObject;

/* loaded from: classes.dex */
public final class AppRepo {
    private JSONObject counts;
    private final Context ctx;
    private final LauncherApps la;
    private boolean loaded;
    private volatile boolean privateHidden;
    private volatile boolean privateLocked;
    private volatile UserHandle privateUser;
    private int retries;
    private final UserManager um;
    private volatile List<AppEntry> apps = new ArrayList();
    private final List<Listener> listeners = new CopyOnWriteArrayList();
    private boolean complete = true;
    private final Runnable reloadRunnable = new Runnable() { // from class: app.personal.launcher.AppRepo.1
        @Override // java.lang.Runnable
        public void run() {
            AppRepo.this.reloadNow();
        }
    };
    private final LauncherApps.Callback callback = new LauncherApps.Callback() { // from class: app.personal.launcher.AppRepo.2
        @Override // android.content.pm.LauncherApps.Callback
        public void onPackageAdded(String str, UserHandle userHandle) {
            AppRepo.this.reload();
        }

        @Override // android.content.pm.LauncherApps.Callback
        public void onPackageChanged(String str, UserHandle userHandle) {
            AppRepo.this.reload();
        }

        @Override // android.content.pm.LauncherApps.Callback
        public void onPackageRemoved(String str, UserHandle userHandle) {
            AppRepo.this.reload();
        }

        @Override // android.content.pm.LauncherApps.Callback
        public void onPackagesAvailable(String[] strArr, UserHandle userHandle, boolean z) {
            AppRepo.this.reload();
        }

        @Override // android.content.pm.LauncherApps.Callback
        public void onPackagesUnavailable(String[] strArr, UserHandle userHandle, boolean z) {
            AppRepo.this.reload();
        }
    };
    private final AtomicInteger reloadGen = new AtomicInteger();
    private volatile List<AppEntry> privateApps = new ArrayList();

    public interface Listener {
        void onAppsChanged();
    }

    public AppRepo(Context context) {
        this.ctx = context.getApplicationContext();
        this.la = (LauncherApps) this.ctx.getSystemService("launcherapps");
        this.um = (UserManager) this.ctx.getSystemService("user");
        this.la.registerCallback(this.callback, LauncherApp.I.main);
        BroadcastReceiver broadcastReceiver = new BroadcastReceiver() { // from class: app.personal.launcher.AppRepo.3
            @Override // android.content.BroadcastReceiver
            public void onReceive(Context context2, Intent intent) {
                AppRepo.this.reload();
            }
        };
        IntentFilter intentFilter = new IntentFilter();
        intentFilter.addAction("android.intent.action.PROFILE_AVAILABLE");
        intentFilter.addAction("android.intent.action.PROFILE_UNAVAILABLE");
        intentFilter.addAction("android.intent.action.MANAGED_PROFILE_AVAILABLE");
        intentFilter.addAction("android.intent.action.MANAGED_PROFILE_UNAVAILABLE");
        intentFilter.addAction("android.intent.action.MANAGED_PROFILE_ADDED");
        intentFilter.addAction("android.intent.action.MANAGED_PROFILE_REMOVED");
        this.ctx.registerReceiver(broadcastReceiver, intentFilter, 4);
        reloadNow();
    }

    static /* synthetic */ int access$708(AppRepo appRepo) {
        int i = appRepo.retries;
        appRepo.retries = i + 1;
        return i;
    }

    private synchronized void bump(AppEntry appEntry) {
        launchCount(appEntry);
        try {
            this.counts.put(appEntry.componentKey(), this.counts.optInt(appEntry.componentKey(), 0) + 1);
            LauncherApp.I.prefs.putString("launch_counts", this.counts.toString());
        } catch (Exception e) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean entryHidden(UserHandle userHandle) {
        try {
            Bundle userConfig = this.la.getLauncherUserInfo(userHandle).getUserConfig();
            if (userConfig != null) {
                return userConfig.getBoolean("private_space_entrypoint_hidden", false);
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean isPrivateProfile(UserHandle userHandle) {
        try {
            LauncherUserInfo launcherUserInfo = this.la.getLauncherUserInfo(userHandle);
            if (launcherUserInfo != null) {
                return "android.os.usertype.profile.PRIVATE".equals(launcherUserInfo.getUserType());
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void reloadNow() {
        final int incrementAndGet = this.reloadGen.incrementAndGet();
        LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.AppRepo.4
            /* JADX WARN: Can't wrap try/catch for region: R(16:7|(3:9|10|(4:12|13|14|15)(2:16|17))(2:82|83)|18|19|(1:75)(1:23)|24|25|27|28|29|(7:33|34|35|(6:37|38|39|40|41|(3:52|53|54)(7:43|44|(1:51)|46|47|48|49))(1:58)|50|30|31)|62|63|64|15|5) */
            /* JADX WARN: Code restructure failed: missing block: B:73:0x00e2, code lost:
            
                r4 = true;
                r10 = r14;
                r9 = r15;
                r8 = r16;
             */
            @Override // java.lang.Runnable
            /*
                Code decompiled incorrectly, please refer to instructions dump.
                To view partially-correct add '--show-bad-code' argument
            */
            public void run() {
                /*
                    Method dump skipped, instructions count: 369
                    To view this dump add '--comments-level debug' option
                */
                throw new UnsupportedOperationException("Method not decompiled: app.personal.launcher.AppRepo.AnonymousClass4.run():void");
            }
        });
    }

    public void addListener(Listener listener) {
        this.listeners.add(listener);
    }

    public List<AppEntry> all() {
        return this.apps;
    }

    public void appInfo(AppEntry appEntry, View view) {
        Rect rect = null;
        if (view != null) {
            try {
                int[] iArr = new int[2];
                view.getLocationOnScreen(iArr);
                rect = new Rect(iArr[0], iArr[1], iArr[0] + view.getWidth(), iArr[1] + view.getHeight());
            } catch (Exception e) {
                Intent intent = new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.parse("package:" + appEntry.pkg));
                intent.addFlags(268435456);
                try {
                    this.ctx.startActivity(intent);
                    return;
                } catch (Exception e2) {
                    return;
                }
            }
        }
        this.la.startAppDetailsActivity(appEntry.cn, appEntry.user, rect, null);
    }

    public AppEntry find(String str, String str2, long j) {
        AppEntry appEntry = null;
        Iterator<AppEntry> it = this.apps.iterator();
        while (it.hasNext()) {
            AppEntry next = it.next();
            if (next.pkg.equals(str) && next.serial == j) {
                if (str2 == null || next.cls.equals(str2)) {
                    return next;
                }
                if (appEntry != null) {
                    next = appEntry;
                }
                appEntry = next;
            }
        }
        return appEntry;
    }

    public boolean hasPrivateSpace() {
        return this.privateUser != null;
    }

    public List<AppEntry> hiddenApps() {
        Set<String> hiddenView = LauncherApp.I.prefs.hiddenView();
        ArrayList arrayList = new ArrayList();
        for (AppEntry appEntry : this.apps) {
            if (hiddenView.contains(appEntry.key())) {
                arrayList.add(appEntry);
            }
        }
        return arrayList;
    }

    public synchronized void invalidateCounts() {
        this.counts = null;
    }

    public boolean isComplete() {
        return this.complete;
    }

    public boolean isHidden(AppEntry appEntry) {
        return LauncherApp.I.prefs.hiddenView().contains(appEntry.key());
    }

    public boolean isLoaded() {
        return this.loaded;
    }

    public boolean isSystemApp(AppEntry appEntry) {
        return (appEntry.info.getApplicationInfo().flags & 1) != 0;
    }

    public void launch(AppEntry appEntry, View view) {
        ActivityOptions makeBasic;
        int i;
        int i2;
        if (!appEntry.isPrivate) {
            bump(appEntry);
        }
        Rect rect = null;
        if (view == null || !view.isAttachedToWindow() || view.getWidth() <= 0) {
            makeBasic = ActivityOptions.makeBasic();
        } else {
            int[] iArr = new int[2];
            view.getLocationOnScreen(iArr);
            int width = view.getWidth();
            int height = view.getHeight();
            if (view instanceof AppIconView) {
                int i3 = LauncherApp.I.icons.sizePx;
                float iconCenterY = AppIconView.iconCenterY(view.getContext(), height, ((AppIconView) view).labelShown());
                i2 = Math.round((width - i3) / 2.0f);
                i = Math.round(iconCenterY - (i3 / 2.0f));
                height = i3;
                width = i3;
            } else {
                i = 0;
                i2 = 0;
            }
            Rect rect2 = new Rect(iArr[0] + i2, iArr[1] + i, iArr[0] + i2 + width, iArr[1] + i + height);
            makeBasic = ActivityOptions.makeScaleUpAnimation(view, i2, i, width, height);
            rect = rect2;
        }
        try {
            makeBasic.setSplashScreenStyle(1);
        } catch (Throwable th) {
        }
        try {
            this.la.startMainActivity(appEntry.cn, appEntry.user, rect, makeBasic.toBundle());
        } catch (Exception e) {
            Util.toast(this.ctx, "Can't open " + appEntry.label);
        }
    }

    public synchronized int launchCount(AppEntry appEntry) {
        if (this.counts == null) {
            try {
                this.counts = new JSONObject(LauncherApp.I.prefs.getString("launch_counts", "{}"));
            } catch (Exception e) {
                this.counts = new JSONObject();
            }
        }
        return this.counts.optInt(appEntry.componentKey(), 0);
    }

    public LauncherApps launcherApps() {
        return this.la;
    }

    public boolean openPrivateSettings(Activity activity) {
        try {
            IntentSender privateSpaceSettingsIntent = this.la.getPrivateSpaceSettingsIntent();
            if (privateSpaceSettingsIntent == null) {
                return false;
            }
            activity.startIntentSender(privateSpaceSettingsIntent, null, 0, 0, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public List<AppEntry> privateApps() {
        return this.privateLocked ? new ArrayList() : this.privateApps;
    }

    public boolean privateLocked() {
        return this.privateLocked;
    }

    /* JADX WARN: Code restructure failed: missing block: B:17:0x0037, code lost:
    
        if (r0.isRoleHeld("android.app.role.HOME") != false) goto L18;
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public java.lang.String privateStatus() {
        /*
            r5 = this;
            r3 = 1
            r2 = 0
            android.os.UserHandle r0 = r5.privateUser
            if (r0 == 0) goto L10
            boolean r0 = r5.privateLocked
            if (r0 == 0) goto Ld
            java.lang.String r0 = "Connected · locked"
        Lc:
            return r0
        Ld:
            java.lang.String r0 = "Connected · unlocked"
            goto Lc
        L10:
            android.content.Context r0 = r5.ctx
            java.lang.String r1 = "android.permission.ACCESS_HIDDEN_PROFILES"
            int r0 = r0.checkSelfPermission(r1)
            if (r0 == 0) goto L24
            android.content.Context r0 = r5.ctx
            java.lang.String r1 = "android.permission.ACCESS_HIDDEN_PROFILES_FULL"
            int r0 = r0.checkSelfPermission(r1)
            if (r0 != 0) goto L3e
        L24:
            r1 = r3
        L25:
            android.content.Context r0 = r5.ctx     // Catch: java.lang.Exception -> L42
            java.lang.Class<android.app.role.RoleManager> r4 = android.app.role.RoleManager.class
            java.lang.Object r0 = r0.getSystemService(r4)     // Catch: java.lang.Exception -> L42
            android.app.role.RoleManager r0 = (android.app.role.RoleManager) r0     // Catch: java.lang.Exception -> L42
            if (r0 == 0) goto L40
            java.lang.String r4 = "android.app.role.HOME"
            boolean r0 = r0.isRoleHeld(r4)     // Catch: java.lang.Exception -> L42
            if (r0 == 0) goto L40
        L39:
            if (r1 != 0) goto L45
            java.lang.String r0 = "Not available · Android didn't grant Prism access"
            goto Lc
        L3e:
            r1 = r2
            goto L25
        L40:
            r3 = r2
            goto L39
        L42:
            r0 = move-exception
            r3 = r2
            goto L39
        L45:
            if (r3 != 0) goto L4a
            java.lang.String r0 = "Make Prism the default home app first"
            goto Lc
        L4a:
            java.lang.String r0 = "Access granted · no private space found"
            goto Lc
        */
        throw new UnsupportedOperationException("Method not decompiled: app.personal.launcher.AppRepo.privateStatus():java.lang.String");
    }

    public void reload() {
        this.retries = 0;
        LauncherApp.I.main.removeCallbacks(this.reloadRunnable);
        LauncherApp.I.main.postDelayed(this.reloadRunnable, 250L);
    }

    public void removeListener(Listener listener) {
        this.listeners.remove(listener);
    }

    public AppEntry resolve(Intent intent) {
        try {
            ResolveInfo resolveActivity = this.ctx.getPackageManager().resolveActivity(intent, 0);
            if (resolveActivity == null || resolveActivity.activityInfo == null) {
                return null;
            }
            String str = resolveActivity.activityInfo.packageName;
            if (str.equals("android")) {
                return null;
            }
            long serialNumberForUser = this.um.getSerialNumberForUser(Process.myUserHandle());
            ComponentName componentName = new ComponentName(str, resolveActivity.activityInfo.name);
            AppEntry find = find(componentName.getPackageName(), componentName.getClassName(), serialNumberForUser);
            return find == null ? find(str, null, serialNumberForUser) : find;
        } catch (Exception e) {
            return null;
        }
    }

    public void setHidden(AppEntry appEntry, boolean z) {
        Set<String> hidden = LauncherApp.I.prefs.hidden();
        if (z) {
            hidden.add(appEntry.key());
        } else {
            hidden.remove(appEntry.key());
        }
        LauncherApp.I.prefs.setHidden(hidden);
        Iterator<Listener> it = this.listeners.iterator();
        while (it.hasNext()) {
            it.next().onAppsChanged();
        }
    }

    public boolean setPrivateLocked(boolean z) {
        UserHandle userHandle = this.privateUser;
        if (userHandle == null) {
            return false;
        }
        try {
            this.um.requestQuietModeEnabled(z, userHandle);
            reload();
            return true;
        } catch (SecurityException e) {
            return false;
        }
    }

    public boolean showPrivateSpace() {
        return this.privateUser != null && !(this.privateLocked && this.privateHidden) && LauncherApp.I.prefs.privateShown();
    }

    public void uninstall(AppEntry appEntry) {
        Intent intent = new Intent("android.intent.action.DELETE", Uri.parse("package:" + appEntry.pkg));
        intent.putExtra("android.intent.extra.USER", appEntry.user);
        intent.addFlags(268435456);
        try {
            this.ctx.startActivity(intent);
        } catch (Exception e) {
            Util.toast(this.ctx, "Can't uninstall " + appEntry.label);
        }
    }

    public List<AppEntry> visible() {
        Set<String> hiddenView = LauncherApp.I.prefs.hiddenView();
        ArrayList arrayList = new ArrayList();
        for (AppEntry appEntry : this.apps) {
            if (!hiddenView.contains(appEntry.key())) {
                arrayList.add(appEntry);
            }
        }
        return arrayList;
    }
}
