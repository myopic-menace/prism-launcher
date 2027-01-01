package app.personal.launcher;

import android.app.ActivityOptions;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Bundle;
import android.os.UserHandle;
import android.os.UserManager;
import android.provider.Settings;
import android.view.View;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/** Loads launchable apps across all profiles and keeps them current. */
public final class AppRepo {
    public interface Listener {
        void onAppsChanged();
    }

    private final Context ctx;
    private final LauncherApps la;
    private final UserManager um;
    private volatile List<AppEntry> apps = new ArrayList<AppEntry>();
    private final List<Listener> listeners = new CopyOnWriteArrayList<Listener>();
    private boolean loaded;
    /** False when the last load couldn't read everything; Home then keeps icons it can't find. */
    private boolean complete = true;
    private int retries;
    /** Re-reads while the private space is still opening (see reloadNow). */
    private int privateChecks;

    private final Runnable reloadRunnable = new Runnable() {
        @Override
        public void run() {
            reloadNow();
        }
    };

    private final LauncherApps.Callback callback = new LauncherApps.Callback() {
        @Override public void onPackageRemoved(String p, UserHandle u) { reload(); }
        // an app's icon can change with an update: drop the old rendering before the list reloads
        @Override public void onPackageAdded(String p, UserHandle u) { iconsChanged(p); reload(); }
        @Override public void onPackageChanged(String p, UserHandle u) { iconsChanged(p); reload(); }
        @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) {
            if (p != null) for (String s : p) iconsChanged(s);
            reload();
        }
        @Override public void onShortcutsChanged(String p, List<android.content.pm.ShortcutInfo> l, UserHandle u) {
            Pins.changed(la, p);
        }
        @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { reload(); }
    };

    private static void iconsChanged(String pkg) {
        if (pkg != null && LauncherApp.I.icons != null) LauncherApp.I.icons.evictPackage(pkg);
    }

    public AppRepo(Context c) {
        ctx = c.getApplicationContext();
        la = (LauncherApps) ctx.getSystemService(Context.LAUNCHER_APPS_SERVICE);
        um = (UserManager) ctx.getSystemService(Context.USER_SERVICE);
        la.registerCallback(callback, LauncherApp.I.main);
        BroadcastReceiver r = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                reload();
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PROFILE_AVAILABLE);
        f.addAction(Intent.ACTION_PROFILE_UNAVAILABLE);
        // sent once an opened profile's storage is unlocked: only then are all its apps listed
        f.addAction(Intent.ACTION_PROFILE_ACCESSIBLE);
        f.addAction(Intent.ACTION_PROFILE_INACCESSIBLE);
        f.addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE);
        f.addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE);
        f.addAction(Intent.ACTION_MANAGED_PROFILE_ADDED);
        f.addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED);
        ctx.registerReceiver(r, f, Context.RECEIVER_NOT_EXPORTED);
        reloadNow();
        catchUp(); // notes where Android's change count stands now
    }

    public void addListener(Listener l) {
        listeners.add(l);
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    /** Whether the app list is known to be whole (see {@link HomeModel#prune}). */
    public boolean isComplete() {
        return complete;
    }

    public boolean isLoaded() {
        return loaded;
    }

    /** Android's count of package changes when Prism last looked (see {@link #catchUp()}). */
    private volatile int pkgSeq = -1;

    /**
     * Back on Home: if any app was installed, updated or removed while Prism wasn't told (its
     * callbacks can be missed while it sits in the background), drop those apps' icons and reload.
     */
    public void catchUp() {
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                // a new default browser or messages app changes who wears its drawing, with no app installed
                if (loaded && IconStore.twoTone() && IconDrawings.assign(ctx, apps)) {
                    LauncherApp.I.main.post(new Runnable() {
                        @Override
                        public void run() {
                            reload();
                        }
                    });
                }
                try {
                    android.content.pm.PackageManager pm = ctx.getPackageManager();
                    int seq = pkgSeq;
                    if (seq < 0) {
                        android.content.pm.ChangedPackages none = pm.getChangedPackages(0);
                        pkgSeq = none != null ? none.getSequenceNumber() : 0;
                        return;
                    }
                    final android.content.pm.ChangedPackages ch = pm.getChangedPackages(seq);
                    if (ch == null) return;
                    pkgSeq = ch.getSequenceNumber();
                    LauncherApp.I.main.post(new Runnable() {
                        @Override
                        public void run() {
                            for (String p : ch.getPackageNames()) iconsChanged(p);
                            reload();
                        }
                    });
                } catch (Exception ignored) {
                }
            }
        });
    }

    public void reload() {
        retries = 0; // a fresh change gets a fresh set of retries
        LauncherApp.I.main.removeCallbacks(reloadRunnable);
        LauncherApp.I.main.postDelayed(reloadRunnable, 250);
    }

    private final java.util.concurrent.atomic.AtomicInteger reloadGen = new java.util.concurrent.atomic.AtomicInteger();

    private void reloadNow() {
        final int g = reloadGen.incrementAndGet();
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                final List<AppEntry> list = new ArrayList<AppEntry>();
                final List<AppEntry> priv = new ArrayList<AppEntry>();
                UserHandle pu = null;
                boolean pLocked = false, pHidden = false;
                // the private space is open but its storage isn't unlocked yet: Android then lists
                // only its few direct-boot apps, so the full list has to be read again shortly
                boolean pStarting = false;
                // a profile whose apps couldn't be read: the list is then incomplete, and must
                // not be taken to mean those apps are gone
                boolean failed = false;
                // an app listed with a stand-in label because its own couldn't be read yet:
                // the list is complete, but worth reading again shortly
                boolean partial = false;
                try {
                    // LauncherApps lists the private space too, but only for a launcher Android lets see it
                    List<UserHandle> users;
                    try {
                        users = la.getProfiles();
                    } catch (Exception e) {
                        users = um.getUserProfiles();
                    }
                    UserHandle me = android.os.Process.myUserHandle();
                    for (UserHandle u : users) {
                        boolean isPriv = isPrivateProfile(u);
                        if (isPriv) {
                            pu = u;
                            pLocked = um.isQuietModeEnabled(u);
                            pHidden = entryHidden(u);
                            if (pLocked) continue; // a locked space's apps are never listed
                            pStarting = !um.isUserUnlocked(u);
                        }
                        long serial = um.getSerialNumberForUser(u);
                        boolean work = !isPriv && !u.equals(me);
                        List<LauncherActivityInfo> infos;
                        try {
                            infos = la.getActivityList(null, u);
                        } catch (Exception e) {
                            failed = true;
                            continue;
                        }
                        for (LauncherActivityInfo i : infos) {
                            try {
                                String pkg = i.getComponentName().getPackageName();
                                if (pkg.equals(ctx.getPackageName())) continue;
                                String label;
                                int sysCat = -1;
                                try {
                                    label = String.valueOf(i.getLabel());
                                    sysCat = i.getApplicationInfo().category;
                                } catch (Exception e) {
                                    // keep the app, named by its package, rather than drop it
                                    label = pkg;
                                    partial = true;
                                }
                                int cat = Categories.classify(pkg, label, sysCat);
                                if (isPriv) {
                                    priv.add(new AppEntry(i, label, label, serial, false, true, cat));
                                    continue;
                                }
                                String shown = Customize.labelFor(i.getComponentName().flattenToShortString() + "|" + serial);
                                list.add(new AppEntry(i, label, shown != null ? shown : label, serial, work, cat));
                            } catch (Exception e) {
                                // one app that can't be read (mid-update, say) doesn't cost the rest
                                failed = true;
                            }
                        }
                    }
                } catch (Exception e) {
                    failed = true;
                }
                final boolean fFailed = failed;
                final boolean fPartial = partial;
                final UserHandle fpu = pu;
                final boolean fLocked = pLocked, fHidden = pHidden, fStarting = pStarting;
                final Collator col = Collator.getInstance();
                Collections.sort(list, new Comparator<AppEntry>() {
                    @Override
                    public int compare(AppEntry a, AppEntry b) {
                        int c = col.compare(a.label, b.label);
                        return c != 0 ? c : a.pkg.compareTo(b.pkg);
                    }
                });
                Collections.sort(priv, new Comparator<AppEntry>() {
                    @Override
                    public int compare(AppEntry a, AppEntry b) {
                        return col.compare(a.label, b.label);
                    }
                });
                // before the list is shown, so icons are drawn once with the right drawing
                if (!list.isEmpty()) IconDrawings.assign(ctx, list);
                final Pins.Read pins = Pins.read(la, list);
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        // an older reload that finished late must not replace a newer list
                        if (g != reloadGen.get()) return;
                        if ((fFailed || fPartial) && retries < 3) {
                            // try again shortly; meanwhile keep the last good list if there is one
                            retries++;
                            LauncherApp.I.main.removeCallbacks(reloadRunnable);
                            LauncherApp.I.main.postDelayed(reloadRunnable, 1500);
                            if (loaded) return;
                        }
                        if (!fFailed && !fPartial) retries = 0;
                        complete = !fFailed;
                        apps = list;
                        privateApps = priv;
                        privateUser = fpu;
                        privateLocked = fLocked;
                        privateHidden = fHidden;
                        loaded = true;
                        Pins.publish(pins);
                        if (fStarting && privateChecks < 20) {
                            // keep looking until the space has finished opening (about 20 s at most)
                            privateChecks++;
                            LauncherApp.I.main.removeCallbacks(reloadRunnable);
                            LauncherApp.I.main.postDelayed(reloadRunnable, 1000);
                        } else if (!fStarting) {
                            privateChecks = 0;
                        }
                        for (Listener l : listeners) l.onAppsChanged();
                    }
                });
            }
        });
    }

    // ---------------------------------------------------------------- private space

    private volatile List<AppEntry> privateApps = new ArrayList<AppEntry>();
    private volatile UserHandle privateUser;
    private volatile boolean privateLocked, privateHidden;

    private boolean isPrivateProfile(UserHandle u) {
        try {
            android.content.pm.LauncherUserInfo i = la.getLauncherUserInfo(u);
            return i != null && UserManager.USER_TYPE_PROFILE_PRIVATE.equals(i.getUserType());
        } catch (Exception e) {
            return false;
        }
    }

    /** The user chose "hide private space when locked": then not even the entry point shows. */
    private boolean entryHidden(UserHandle u) {
        try {
            android.os.Bundle b = la.getLauncherUserInfo(u).getUserConfig();
            return b != null && b.getBoolean(android.content.pm.LauncherUserInfo.PRIVATE_SPACE_ENTRYPOINT_HIDDEN, false);
        } catch (Exception e) {
            return false;
        }
    }

    /** True when the drawer should show the Private section (unlocked, or locked but not hidden). */
    public boolean showPrivateSpace() {
        return privateUser != null && !(privateLocked && privateHidden) && LauncherApp.I.prefs.privateShown();
    }

    public boolean hasPrivateSpace() {
        return privateUser != null;
    }

    public boolean privateLocked() {
        return privateLocked;
    }

    public List<AppEntry> privateApps() {
        return privateLocked ? new ArrayList<AppEntry>() : privateApps;
    }

    /** Asks Android to lock or unlock the private space (unlocking shows the system's own prompt). */
    public boolean setPrivateLocked(boolean lock) {
        UserHandle u = privateUser;
        if (u == null) return false;
        try {
            um.requestQuietModeEnabled(lock, u);
            reload();
            return true;
        } catch (RuntimeException e) { // not allowed, or the private space was just deleted
            return false;
        }
    }

    /** Opens the system's private space settings, if Android allows it. */
    public boolean openPrivateSettings(android.app.Activity a) {
        try {
            android.content.IntentSender s = la.getPrivateSpaceSettingsIntent();
            if (s == null) return false;
            a.startIntentSender(s, null, 0, 0, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** A short diagnosis for Settings: whether Android lets Prism see the private space. */
    public String privateStatus() {
        if (privateUser != null) return privateLocked ? "Connected · locked" : "Connected · unlocked";
        boolean perm = ctx.checkSelfPermission("android.permission.ACCESS_HIDDEN_PROFILES") == android.content.pm.PackageManager.PERMISSION_GRANTED
                || ctx.checkSelfPermission("android.permission.ACCESS_HIDDEN_PROFILES_FULL") == android.content.pm.PackageManager.PERMISSION_GRANTED;
        boolean home = false;
        try {
            android.app.role.RoleManager rm = ctx.getSystemService(android.app.role.RoleManager.class);
            home = rm != null && rm.isRoleHeld(android.app.role.RoleManager.ROLE_HOME);
        } catch (Exception ignored) {
        }
        if (!perm) return "Not available · Android didn’t grant Prism access";
        if (!home) return "Make Prism the default home app first";
        return "Access granted · no private space found";
    }

    /** The same in a word or two, for the end of its line in Settings. */
    String privateShort() {
        String s = privateStatus();
        return s.startsWith("Connected") ? (privateLocked ? "Locked" : "Unlocked") : s.startsWith("Make") ? "Needs Home" : s.startsWith("Access") ? "None" : "Not available";
    }

    /** All apps including hidden. */
    public List<AppEntry> all() {
        return apps;
    }

    public boolean isHidden(AppEntry e) {
        return LauncherApp.I.prefs.hiddenView().contains(e.key());
    }

    public List<AppEntry> visible() {
        Set<String> hidden = LauncherApp.I.prefs.hiddenView();
        List<AppEntry> out = new ArrayList<AppEntry>();
        for (AppEntry e : apps) if (!hidden.contains(e.key())) out.add(e);
        return out;
    }

    public List<AppEntry> hiddenApps() {
        Set<String> hidden = LauncherApp.I.prefs.hiddenView();
        List<AppEntry> out = new ArrayList<AppEntry>();
        for (AppEntry e : apps) if (hidden.contains(e.key())) out.add(e);
        return out;
    }

    public void setHidden(AppEntry e, boolean hide) {
        Set<String> h = LauncherApp.I.prefs.hidden();
        if (hide) h.add(e.key());
        else h.remove(e.key());
        LauncherApp.I.prefs.setHidden(h);
        for (Listener l : listeners) l.onAppsChanged();
    }

    public AppEntry find(String pkg, String cls, long serial) {
        AppEntry fallback = null;
        for (AppEntry e : apps) {
            if (!e.pkg.equals(pkg) || e.serial != serial) continue;
            if (cls == null || e.cls.equals(cls)) return e;
            if (fallback == null) fallback = e;
        }
        return fallback;
    }

    /** What an icon on Home stands for: its app, or its shortcut into the app. Null when the app isn't there. */
    AppEntry find(HomeItem it) {
        AppEntry app = find(it.pkg, it.cls, it.serial);
        return app == null || it.sid == null ? app : Pins.entry(app, it.sid, it.title);
    }

    /** The newest entry for the same app or shortcut, after the list was read again. */
    AppEntry find(AppEntry e) {
        AppEntry app = find(e.pkg, e.cls, e.serial);
        return app == null || e.sid == null ? app : Pins.entry(app, e.sid, e.origLabel);
    }

    /** The shortcuts on Home were read again: show them. */
    void pinsChanged() {
        for (Listener l : listeners) l.onAppsChanged();
    }

    private org.json.JSONObject counts;

    public synchronized int launchCount(AppEntry e) {
        if (counts == null) {
            try {
                counts = new org.json.JSONObject(LauncherApp.I.prefs.getString("launch_counts", "{}"));
            } catch (Exception ex) {
                counts = new org.json.JSONObject();
            }
        }
        return counts.optInt(e.componentKey(), 0);
    }

    /** Forgets cached launch counts (after a backup restore replaced them). */
    public synchronized void invalidateCounts() {
        counts = null;
    }

    private synchronized void bump(AppEntry e) {
        launchCount(e);
        try {
            counts.put(e.componentKey(), counts.optInt(e.componentKey(), 0) + 1);
            LauncherApp.I.prefs.putString("launch_counts", counts.toString());
        } catch (Exception ignored) {
        }
    }

    public void launch(AppEntry e, View src) {
        if (!e.isPrivate && e.sid == null) bump(e); // private apps leave no trace in launch history
        ActivityOptions ao;
        Rect bounds = null;
        if (src != null && src.isAttachedToWindow() && src.getWidth() > 0) {
            int[] loc = new int[2];
            src.getLocationOnScreen(loc);
            // grow the app out of the icon itself, not the whole cell with its label
            int l = 0, t = 0, w = src.getWidth(), h = src.getHeight();
            if (src instanceof AppIconView) {
                int sz = LauncherApp.I.icons.sizePx;
                float cy = AppIconView.iconCenterY(src.getContext(), h, ((AppIconView) src).labelShown());
                l = Math.round((w - sz) / 2f);
                t = Math.round(cy - sz / 2f);
                w = sz;
                h = sz;
            }
            bounds = new Rect(loc[0] + l, loc[1] + t, loc[0] + l + w, loc[1] + t + h);
            ao = ActivityOptions.makeScaleUpAnimation(src, l, t, w, h);
        } else {
            ao = ActivityOptions.makeBasic();
        }
        try {
            ao.setSplashScreenStyle(android.window.SplashScreen.SPLASH_SCREEN_STYLE_ICON);
        } catch (Throwable ignored) {
        }
        Bundle opts = ao.toBundle();
        try {
            if (e.sid != null) la.startShortcut(e.pkg, e.sid, bounds, opts, e.user);
            else la.startMainActivity(e.cn, e.user, bounds, opts);
            LikelyApps.opened(e);
        } catch (Exception ex) {
            if (e.sid != null && Pins.allowed(la)) {
                Util.toast(ctx, e.origLabel + " is no longer offered by its app. Hold the icon to remove it");
                return;
            }
            Util.toast(ctx, "Can’t open " + e.label);
        }
    }

    public void appInfo(AppEntry e, View src) {
        try {
            Rect bounds = null;
            if (src != null) {
                int[] loc = new int[2];
                src.getLocationOnScreen(loc);
                bounds = new Rect(loc[0], loc[1], loc[0] + src.getWidth(), loc[1] + src.getHeight());
            }
            la.startAppDetailsActivity(e.cn, e.user, bounds, null);
        } catch (Exception ex) {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + e.pkg));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                ctx.startActivity(i);
            } catch (Exception ignored) {
            }
        }
    }

    public void uninstall(AppEntry e) {
        Intent i = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + e.pkg));
        i.putExtra(Intent.EXTRA_USER, e.user);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            ctx.startActivity(i);
        } catch (Exception ex) {
            Util.toast(ctx, "Can’t uninstall " + e.label);
        }
    }

    public boolean isSystemApp(AppEntry e) {
        return (e.info.getApplicationInfo().flags & ApplicationInfo.FLAG_SYSTEM) != 0;
    }

    public LauncherApps launcherApps() {
        return la;
    }

    /** Resolves the first launcher entry that handles an intent (used for dock defaults). */
    public AppEntry resolve(Intent intent) {
        try {
            android.content.pm.ResolveInfo ri = ctx.getPackageManager().resolveActivity(intent, 0);
            if (ri == null || ri.activityInfo == null) return null;
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals("android")) return null;
            long serial = um.getSerialNumberForUser(android.os.Process.myUserHandle());
            ComponentName cn = new ComponentName(pkg, ri.activityInfo.name);
            AppEntry e = find(cn.getPackageName(), cn.getClassName(), serial);
            return e != null ? e : find(pkg, null, serial);
        } catch (Exception ex) {
            return null;
        }
    }
}
