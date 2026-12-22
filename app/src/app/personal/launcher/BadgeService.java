package app.personal.launcher;

import android.app.Notification;
import android.os.UserManager;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.HashMap;
import java.util.Map;

/**
 * Reads which apps have notifications waiting so their icons can show a badge. Only counts are
 * kept, in memory; notification content is never read or stored. The same access lets the Music
 * widget ({@link MusicCard}) see the phone's media players: what is playing, and its controls.
 */
public class BadgeService extends NotificationListenerService {
    private final java.util.concurrent.ExecutorService worker = java.util.concurrent.Executors.newSingleThreadExecutor();
    private final Runnable recount = new Runnable() {
        @Override
        public void run() {
            worker.execute(new Runnable() {
                @Override
                public void run() {
                    recountNow();
                }
            });
        }
    };

    @Override
    public void onDestroy() {
        LauncherApp.I.main.removeCallbacks(recount);
        worker.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void onListenerConnected() {
        schedule();
    }

    @Override
    public void onListenerDisconnected() {
        LauncherApp.I.main.removeCallbacks(recount);
        Badges.set(new HashMap<String, Integer>());
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        schedule();
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        schedule();
    }

    @Override
    public void onNotificationRankingUpdate(RankingMap rankingMap) {
        schedule();
    }

    private void schedule() {
        // notifications often arrive in bursts; count once they settle
        LauncherApp.I.main.removeCallbacks(recount);
        LauncherApp.I.main.postDelayed(recount, 120);
    }

    /** On the worker thread; hands the finished counts to the main thread. */
    private void recountNow() {
        final Map<String, Integer> out = new HashMap<String, Integer>();
        StatusBarNotification[] all;
        try {
            all = getActiveNotifications();
        } catch (Exception e) {
            return;
        }
        if (all == null) return;
        RankingMap rm = null;
        try {
            rm = getCurrentRanking();
        } catch (Exception ignored) {
        }
        UserManager um = (UserManager) getSystemService(USER_SERVICE);
        Ranking r = new Ranking();
        for (StatusBarNotification sbn : all) {
            Notification n = sbn.getNotification();
            if (n == null) continue;
            int f = n.flags;
            if ((f & Notification.FLAG_ONGOING_EVENT) != 0 || (f & Notification.FLAG_FOREGROUND_SERVICE) != 0) continue;
            if ((f & Notification.FLAG_GROUP_SUMMARY) != 0) continue;
            if (rm != null && rm.getRanking(sbn.getKey(), r) && !r.canShowBadge()) continue;
            long serial;
            try {
                serial = um.getSerialNumberForUser(sbn.getUser());
            } catch (Exception e) {
                serial = 0;
            }
            String k = Badges.keyFor(sbn.getPackageName(), serial);
            int add = n.number > 0 ? n.number : 1;
            Integer cur = out.get(k);
            out.put(k, (cur == null ? 0 : cur) + add);
        }
        LauncherApp.I.main.post(new Runnable() {
            @Override
            public void run() {
                Badges.set(out);
            }
        });
    }
}
