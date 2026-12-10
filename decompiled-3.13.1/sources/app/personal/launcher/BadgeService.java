package app.personal.launcher;

import android.app.Notification;
import android.os.UserManager;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.HashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/* loaded from: classes.dex */
public class BadgeService extends NotificationListenerService {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Runnable recount = new Runnable() { // from class: app.personal.launcher.BadgeService.1
        @Override // java.lang.Runnable
        public void run() {
            BadgeService.this.worker.execute(new Runnable() { // from class: app.personal.launcher.BadgeService.1.1
                @Override // java.lang.Runnable
                public void run() {
                    BadgeService.this.recountNow();
                }
            });
        }
    };

    /* JADX INFO: Access modifiers changed from: private */
    public void recountNow() {
        NotificationListenerService.RankingMap rankingMap;
        long j;
        final HashMap hashMap = new HashMap();
        try {
            StatusBarNotification[] activeNotifications = getActiveNotifications();
            if (activeNotifications == null) {
                return;
            }
            try {
                rankingMap = getCurrentRanking();
            } catch (Exception e) {
                rankingMap = null;
            }
            UserManager userManager = (UserManager) getSystemService("user");
            NotificationListenerService.Ranking ranking = new NotificationListenerService.Ranking();
            for (StatusBarNotification statusBarNotification : activeNotifications) {
                Notification notification = statusBarNotification.getNotification();
                if (notification != null) {
                    int i = notification.flags;
                    if ((i & 2) == 0 && (i & 64) == 0 && (i & 512) == 0 && (rankingMap == null || !rankingMap.getRanking(statusBarNotification.getKey(), ranking) || ranking.canShowBadge())) {
                        try {
                            j = userManager.getSerialNumberForUser(statusBarNotification.getUser());
                        } catch (Exception e2) {
                            j = 0;
                        }
                        String keyFor = Badges.keyFor(statusBarNotification.getPackageName(), j);
                        int i2 = notification.number > 0 ? notification.number : 1;
                        Integer num = (Integer) hashMap.get(keyFor);
                        hashMap.put(keyFor, Integer.valueOf((num == null ? 0 : num.intValue()) + i2));
                    }
                }
            }
            LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.BadgeService.2
                @Override // java.lang.Runnable
                public void run() {
                    Badges.set(hashMap);
                }
            });
        } catch (Exception e3) {
        }
    }

    private void schedule() {
        LauncherApp.I.main.removeCallbacks(this.recount);
        LauncherApp.I.main.postDelayed(this.recount, 120L);
    }

    @Override // android.service.notification.NotificationListenerService, android.app.Service
    public void onDestroy() {
        LauncherApp.I.main.removeCallbacks(this.recount);
        this.worker.shutdownNow();
        super.onDestroy();
    }

    @Override // android.service.notification.NotificationListenerService
    public void onListenerConnected() {
        schedule();
    }

    @Override // android.service.notification.NotificationListenerService
    public void onListenerDisconnected() {
        LauncherApp.I.main.removeCallbacks(this.recount);
        Badges.set(new HashMap());
    }

    @Override // android.service.notification.NotificationListenerService
    public void onNotificationPosted(StatusBarNotification statusBarNotification) {
        schedule();
    }

    @Override // android.service.notification.NotificationListenerService
    public void onNotificationRankingUpdate(NotificationListenerService.RankingMap rankingMap) {
        schedule();
    }

    @Override // android.service.notification.NotificationListenerService
    public void onNotificationRemoved(StatusBarNotification statusBarNotification) {
        schedule();
    }
}
