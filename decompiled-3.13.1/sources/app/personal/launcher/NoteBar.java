package app.personal.launcher;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Icon;
import android.service.quicksettings.TileService;

/* loaded from: classes.dex */
final class NoteBar {
    static final String ACTION_HIDE = "app.personal.launcher.NOTE_HIDE";
    static final String ACTION_JOT = "app.personal.launcher.NOTE_JOT";
    static final String ACTION_TURN_ON = "app.personal.launcher.NOTE_BAR_ON";
    static final String CHANNEL = "quicknote";
    static final int ID = 7001;
    static final String KEY_TEXT = "jot";
    private static Bitmap icon;

    private NoteBar() {
    }

    static boolean allowed(Context context) {
        return context.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == 0;
    }

    static synchronized Bitmap glyph() {
        Bitmap bitmap;
        synchronized (NoteBar.class) {
            if (icon == null) {
                Bitmap createBitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
                Glyphs.draw(new Canvas(createBitmap), 36, 96 / 2.0f, 96 / 2.0f, 96 * 0.92f, -1, false);
                icon = createBitmap;
            }
            bitmap = icon;
        }
        return bitmap;
    }

    private static void hide(Context context) {
        NotificationManager notificationManager = (NotificationManager) context.getSystemService("notification");
        if (notificationManager != null) {
            notificationManager.cancel(ID);
        }
    }

    static boolean on(Context context) {
        return LauncherApp.I.prefs.noteBar() && allowed(context);
    }

    static void set(Context context, boolean z) {
        LauncherApp.I.prefs.setNoteBar(z);
        if (z) {
            show(context, null);
        } else {
            hide(context);
        }
        try {
            TileService.requestListeningState(context, new ComponentName(context, (Class<?>) NoteBarTile.class));
        } catch (Exception e) {
        }
    }

    static void show(Context context, String str) {
        NotificationManager notificationManager;
        String sb;
        if (allowed(context) && (notificationManager = (NotificationManager) context.getSystemService("notification")) != null) {
            NotificationChannel notificationChannel = new NotificationChannel(CHANNEL, "Quick note", 2);
            notificationChannel.setDescription("A note box that stays in your notifications");
            notificationChannel.setShowBadge(false);
            notificationManager.createNotificationChannel(notificationChannel);
            PendingIntent activity = PendingIntent.getActivity(context, 71, new Intent(context, (Class<?>) QuickNoteActivity.class).addFlags(268435456), 201326592);
            PendingIntent broadcast = PendingIntent.getBroadcast(context, 72, new Intent(context, (Class<?>) NoteBarReceiver.class).setAction(ACTION_JOT), 167772160);
            PendingIntent broadcast2 = PendingIntent.getBroadcast(context, 73, new Intent(context, (Class<?>) NoteBarReceiver.class).setAction(ACTION_HIDE), 201326592);
            Icon createWithBitmap = Icon.createWithBitmap(glyph());
            Notification.Action build = new Notification.Action.Builder(createWithBitmap, "Jot", broadcast).addRemoteInput(new RemoteInput.Builder(KEY_TEXT).setLabel("Jot something down").build()).setAllowGeneratedReplies(false).build();
            Notification.Action build2 = new Notification.Action.Builder(createWithBitmap, "Hide", broadcast2).build();
            if (str == null) {
                sb = "Tap Jot to add a line to your note";
            } else {
                String trim = str.replaceAll("\\s+", " ").trim();
                StringBuilder append = new StringBuilder().append("Added: ");
                if (trim.length() > 80) {
                    trim = trim.substring(0, 79) + "…";
                }
                sb = append.append(trim).toString();
            }
            notificationManager.notify(ID, new Notification.Builder(context, CHANNEL).setSmallIcon(createWithBitmap).setColor(-4205825).setContentTitle("Quick note").setContentText(sb).setShowWhen(false).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(activity).setDeleteIntent(broadcast2).addAction(build).addAction(build2).build());
        }
    }

    static void sync(Context context) {
        try {
            if (on(context)) {
                show(context, null);
            }
        } catch (Exception e) {
            ErrorLog.record("Quick note notification", e);
        }
    }
}
