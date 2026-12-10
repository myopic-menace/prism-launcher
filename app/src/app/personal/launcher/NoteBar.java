package app.personal.launcher;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Icon;
import android.service.quicksettings.TileService;

/**
 * The optional "Quick note" notification (3.12): a Jot reply box in the shade that adds a line to
 * the quick note. Off by default; turned on or off from Settings › Quick Note, the "Note in shade"
 * tile ({@link NoteBarTile}), its Hide button, or by swiping it away. Re-posted when the launcher
 * process starts ({@link LauncherApp#onCreate}).
 */
final class NoteBar {
    private NoteBar() {}

    static final String CHANNEL = "quicknote";
    static final int ID = 7001;
    static final String KEY_TEXT = "jot";
    static final String ACTION_JOT = "app.personal.launcher.NOTE_JOT";
    static final String ACTION_HIDE = "app.personal.launcher.NOTE_HIDE";
    /** Sent to HomeActivity by the tile when the notification permission still has to be asked for. */
    static final String ACTION_TURN_ON = "app.personal.launcher.NOTE_BAR_ON";

    private static Bitmap icon;

    static boolean allowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    static boolean on(Context c) {
        return LauncherApp.I.prefs.noteBar() && allowed(c);
    }

    static void set(Context c, boolean on) {
        LauncherApp.I.prefs.setNoteBar(on);
        if (on) show(c, null);
        else hide(c);
        try {
            TileService.requestListeningState(c, new ComponentName(c, NoteBarTile.class));
        } catch (Exception e) {
            // the tile isn't added; nothing to refresh
        }
    }

    /** Re-posts the notification if it is meant to be on (it doesn't survive a reboot or update). */
    static void sync(Context c) {
        try {
            if (on(c)) show(c, null);
        } catch (Exception e) {
            ErrorLog.record("Quick note notification", e);
        }
    }

    /** Posts or updates the notification; {@code added} is the line just jotted, shown as confirmation. */
    static void show(Context c, String added) {
        if (!allowed(c)) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Quick note", NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("A note box that stays in your notifications");
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
        PendingIntent open = PendingIntent.getActivity(c, 71,
                new Intent(c, QuickNoteActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        // the reply action must be mutable so the system can attach the typed text
        PendingIntent jot = PendingIntent.getBroadcast(c, 72,
                new Intent(c, NoteBarReceiver.class).setAction(ACTION_JOT),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
        PendingIntent hide = PendingIntent.getBroadcast(c, 73,
                new Intent(c, NoteBarReceiver.class).setAction(ACTION_HIDE),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Icon ic = Icon.createWithBitmap(glyph());
        Notification.Action jotAction = new Notification.Action.Builder(ic, "Jot", jot)
                .addRemoteInput(new RemoteInput.Builder(KEY_TEXT).setLabel("Jot something down").build())
                .setAllowGeneratedReplies(false)
                .build();
        Notification.Action hideAction = new Notification.Action.Builder(ic, "Hide", hide).build();
        String text;
        if (added == null) {
            text = "Tap Jot to add a line to your note";
        } else {
            String t = added.replaceAll("\\s+", " ").trim();
            text = "Added: " + (t.length() > 80 ? t.substring(0, 79) + "…" : t);
        }
        nm.notify(ID, new Notification.Builder(c, CHANNEL)
                .setSmallIcon(ic)
                .setColor(0xFFBFD2FF)
                .setContentTitle("Quick note")
                .setContentText(text)
                .setShowWhen(false)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(open)
                .setDeleteIntent(hide) // swiping it away turns it off
                .addAction(jotAction)
                .addAction(hideAction)
                .build());
    }

    private static void hide(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(ID);
    }

    /** The note glyph as a white bitmap, for the status bar icon and actions. */
    static synchronized Bitmap glyph() {
        if (icon == null) {
            int s = 96;
            Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Glyphs.draw(new Canvas(b), Glyphs.NOTE, s / 2f, s / 2f, s * 0.92f, 0xFFFFFFFF, false);
            icon = b;
        }
        return icon;
    }
}
