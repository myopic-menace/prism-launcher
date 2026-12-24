package app.personal.launcher;

import android.app.Notification;
import android.os.UserHandle;
import android.os.UserManager;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.HashMap;
import java.util.Map;

/**
 * Reads which apps have notifications waiting so their icons can show a badge. Only counts are
 * kept, in memory; what notifications say is never stored, and only read, once you have turned that on,
 * while an icon's menu shows it ({@link Peek}). The same access lets the Music
 * widget ({@link MusicCard}) see the phone's media players: what is playing, and its controls.
 *
 * All notifications are read once, when Android connects this service. After that each one is added
 * or taken off as it comes and goes, so a download reporting its progress costs next to nothing.
 */
public class BadgeService extends NotificationListenerService {
    /** What one waiting notification adds to its app's badge. */
    private static final class Waiting {
        String badge;
        int count;
        boolean allowed;
        long posted;
    }

    /** The service while Android has it connected. Main thread. */
    static BadgeService connected;

    private final java.util.concurrent.ExecutorService worker = java.util.concurrent.Executors.newSingleThreadExecutor();
    /** By notification key. Main thread, where Android calls this service. */
    private final Map<String, Waiting> waiting = new HashMap<String, Waiting>();
    private final Map<UserHandle, Long> serials = new HashMap<UserHandle, Long>();
    private final Ranking rank = new Ranking();
    /** What came or went while all of them were being read (null: taken off), to put on top of what was read. */
    private Map<String, Waiting> meanwhile;
    /** The reading that counts: a later connection replaces an earlier one. */
    private int reading;

    private final Runnable show = new Runnable() {
        @Override
        public void run() {
            Map<String, Integer> out = new HashMap<String, Integer>(), many = new HashMap<String, Integer>();
            java.util.Set<String> differ = new java.util.HashSet<String>();
            for (Waiting w : waiting.values()) {
                if (!w.allowed) continue;
                Integer cur = out.get(w.badge), n = many.get(w.badge);
                if (cur != null && cur != w.count * n) differ.add(w.badge);
                out.put(w.badge, (cur == null ? 0 : cur) + w.count);
                many.put(w.badge, n == null ? 1 : n + 1);
            }
            // several that all carry the same number are each telling the app's total, not their own share
            for (Map.Entry<String, Integer> e : out.entrySet()) {
                int n = many.get(e.getKey()), each = e.getValue() / n;
                if (n > 1 && each >= n && !differ.contains(e.getKey())) e.setValue(each);
            }
            Badges.set(out);
        }
    };

    @Override
    public void onDestroy() {
        reading++;
        if (connected == this) connected = null;
        LauncherApp.I.main.removeCallbacks(show);
        worker.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void onListenerConnected() {
        final int mine = ++reading;
        connected = this;
        meanwhile = new HashMap<String, Waiting>();
        try {
            worker.execute(new Runnable() {
                @Override
                public void run() {
                    readAll(mine);
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException gone) {
            // connected as it was being closed
        }
    }

    @Override
    public void onListenerDisconnected() {
        reading++;
        if (connected == this) connected = null;
        meanwhile = null;
        waiting.clear();
        LauncherApp.I.main.removeCallbacks(show);
        Badges.set(new HashMap<String, Integer>());
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn, RankingMap ranking) {
        if (sbn == null) return;
        put(sbn.getKey(), waiting(sbn, ranking));
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn, RankingMap ranking, int reason) {
        if (sbn != null) put(sbn.getKey(), null);
    }

    /** Also sent when an app's badges are turned on or off in the phone's settings. */
    @Override
    public void onNotificationRankingUpdate(RankingMap ranking) {
        boolean changed = false;
        for (Map.Entry<String, Waiting> e : waiting.entrySet()) changed |= rank(e.getKey(), e.getValue(), ranking);
        if (meanwhile != null) {
            for (Map.Entry<String, Waiting> e : meanwhile.entrySet()) if (e.getValue() != null) rank(e.getKey(), e.getValue(), ranking);
        }
        if (changed) schedule();
    }

    private boolean rank(String key, Waiting w, RankingMap ranking) {
        boolean ok = allowed(key, ranking);
        if (ok == w.allowed) return false;
        w.allowed = ok;
        return true;
    }

    private boolean allowed(String key, RankingMap ranking) {
        return ranking == null || !ranking.getRanking(key, rank) || rank.canShowBadge();
    }

    private void put(String key, Waiting w) {
        if (meanwhile != null) meanwhile.put(key, w);
        Waiting old = w == null ? waiting.remove(key) : waiting.put(key, w);
        // an update with the same number was put in place above, and shows nothing new
        if (w == null ? old == null : old != null && old.count == w.count && old.allowed == w.allowed) return;
        schedule();
    }

    private void schedule() {
        // notifications often arrive in bursts; show them once they settle
        LauncherApp.I.main.removeCallbacks(show);
        LauncherApp.I.main.postDelayed(show, 120);
    }

    /** What this notification adds, or null for one that isn't waiting for anybody (ongoing, or a group's summary). */
    private Waiting waiting(StatusBarNotification sbn, RankingMap ranking) {
        Notification n = sbn.getNotification();
        if (n == null || (n.flags & (Notification.FLAG_ONGOING_EVENT | Notification.FLAG_FOREGROUND_SERVICE | Notification.FLAG_GROUP_SUMMARY)) != 0) return null;
        // the controls of a paused player aren't news
        if (n.extras != null && n.extras.containsKey(Notification.EXTRA_MEDIA_SESSION) || Notification.CATEGORY_TRANSPORT.equals(n.category)) return null;
        Waiting w = new Waiting();
        w.badge = Badges.keyFor(sbn.getPackageName(), serial(sbn.getUser()));
        w.count = n.number > 0 ? n.number : 1;
        w.posted = sbn.getPostTime();
        w.allowed = allowed(sbn.getKey(), ranking);
        return w;
    }

    /** An app's newest waiting notifications, asked of Android now. */
    java.util.List<StatusBarNotification> newest(String badge, int most) {
        java.util.List<String> keys = new java.util.ArrayList<String>();
        for (Map.Entry<String, Waiting> e : waiting.entrySet()) {
            if (e.getValue().allowed && badge.equals(e.getValue().badge)) keys.add(e.getKey());
        }
        java.util.Collections.sort(keys, new java.util.Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                return Long.compare(waiting.get(b).posted, waiting.get(a).posted);
            }
        });
        java.util.List<StatusBarNotification> out = new java.util.ArrayList<StatusBarNotification>();
        if (keys.isEmpty()) return out;
        if (keys.size() > most) keys = keys.subList(0, most);
        try {
            StatusBarNotification[] got = getActiveNotifications(keys.toArray(new String[0]));
            // in the order asked for, whatever order they come in
            for (String k : keys) for (StatusBarNotification n : got) if (n != null && k.equals(n.getKey())) out.add(n);
        } catch (Exception ignored) {
        }
        return out;
    }

    private long serial(UserHandle u) {
        Long s = serials.get(u);
        if (s == null) {
            try {
                s = ((UserManager) getSystemService(USER_SERVICE)).getSerialNumberForUser(u);
            } catch (Exception e) {
                return 0;
            }
            if (s >= 0) serials.put(u, s);
        }
        return s;
    }

    /** On the worker thread, as it can be a lot to hand over; what it finds goes to the main thread. */
    private void readAll(final int mine) {
        StatusBarNotification[] got = null;
        RankingMap order = null;
        try {
            got = getActiveNotifications();
            order = getCurrentRanking();
        } catch (Exception ignored) {
        }
        final StatusBarNotification[] all = got;
        final RankingMap ranking = order;
        LauncherApp.I.main.post(new Runnable() {
            @Override
            public void run() {
                if (mine != reading) return;
                Map<String, Waiting> since = meanwhile;
                meanwhile = null;
                if (all == null) return;
                waiting.clear();
                for (StatusBarNotification sbn : all) {
                    Waiting w = waiting(sbn, ranking);
                    if (w != null) waiting.put(sbn.getKey(), w);
                }
                if (since != null) {
                    for (Map.Entry<String, Waiting> e : since.entrySet()) {
                        if (e.getValue() == null) waiting.remove(e.getKey());
                        else waiting.put(e.getKey(), e.getValue());
                    }
                }
                show.run();
            }
        });
    }
}
