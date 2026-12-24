package app.personal.launcher;

import android.app.ActivityOptions;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.StatusBarNotification;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Hold an icon with a badge to see what is waiting (5.9): the newest few notifications at the top of
 * its menu. Tap one to open it, or clear it there.
 *
 * Off until you turn it on, from the menu itself or under Notification badges. They are asked for as the
 * menu opens, shown, and gone with it: nothing is kept, stored or sent.
 */
final class Peek {
    private Peek() {}

    static final int ASK = 0, ON = 1, OFF = 2;
    static final int MOST = 3;

    static int state() {
        return LauncherApp.I.prefs.getInt("peek", ASK);
    }

    static void set(int s) {
        LauncherApp.I.prefs.putInt("peek", s);
    }

    /** The rows for the top of an app's hold menu: what is waiting, or once, the offer to show it. */
    static List<MenuOverlay.Entry> entries(final HomeSurface s, final AppEntry e, final Runnable again) {
        List<MenuOverlay.Entry> out = new ArrayList<MenuOverlay.Entry>();
        final BadgeService b = BadgeService.connected;
        // what is in the private space stays there
        if (b == null || e.isPrivate || e.badgeKey == null || Badges.count(e.badgeKey) == 0 || state() == OFF) return out;
        if (state() == ASK) {
            out.add(new MenuOverlay.Entry(0, "Show What’s Waiting", false, new Runnable() {
                @Override
                public void run() {
                    set(ON);
                    again.run();
                }
            }).aside(new Runnable() {
                @Override
                public void run() {
                    set(OFF);
                    Util.toast(s.getContext(), "It’s in Settings, Notification badges, if you change your mind");
                }
            }, "Don’t offer this again", Glyphs.CLOSE, true));
            return out;
        }
        for (final StatusBarNotification n : b.newest(e.badgeKey, MOST)) {
            String[] says = says(n.getNotification(), e.label);
            MenuOverlay.Entry row = new MenuOverlay.Entry(0, says[0], false, new Runnable() {
                @Override
                public void run() {
                    open(s.getContext(), n, e);
                }
            });
            row.sub = says[1];
            if (n.isClearable()) {
                row.aside(new Runnable() {
                    @Override
                    public void run() {
                        clear(n);
                    }
                }, "Clear " + says[0], Glyphs.CLOSE, true);
            }
            out.add(row);
        }
        return out;
    }

    private static String line(CharSequence s) {
        return s == null ? "" : s.toString().replaceAll("\\s+", " ").trim();
    }

    /** What to show of one: who or what it is about, and what it says (null when there is no more). */
    static String[] says(Notification n, String app) {
        Bundle x = n.extras == null ? new Bundle() : n.extras;
        String title = line(x.getCharSequence(Notification.EXTRA_TITLE));
        String text = line(x.getCharSequence(Notification.EXTRA_TEXT));
        String talk = line(x.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE));
        try {
            // a conversation: its last message, and who sent it when several people are in it
            Parcelable[] all = x.getParcelableArray(Notification.EXTRA_MESSAGES, Parcelable.class);
            if (all != null && all.length > 0) {
                Bundle last = (Bundle) all[all.length - 1];
                String said = line(last.getCharSequence("text"));
                if (said.length() > 0) text = said;
                String who = line(last.getCharSequence("sender"));
                if (talk.length() > 0 && who.length() > 0 && !who.equals(talk)) text = who + ": " + text;
            }
        } catch (Exception ignored) {
        }
        if (talk.length() > 0) title = talk;
        if (text.length() == 0) text = line(x.getCharSequence(Notification.EXTRA_BIG_TEXT));
        if (text.length() == 0) {
            CharSequence[] lines = x.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
            if (lines != null && lines.length > 0) text = line(lines[lines.length - 1]);
        }
        if (title.length() == 0) {
            title = text.length() > 0 ? text : app;
            text = "";
        }
        return new String[]{title, text.length() == 0 ? null : text};
    }

    private static void open(Context c, StatusBarNotification n, AppEntry e) {
        PendingIntent p = n.getNotification().contentIntent;
        if (p == null) {
            LauncherApp.I.apps.launch(e, null);
            return;
        }
        ActivityOptions o = ActivityOptions.makeBasic();
        o.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
        try {
            p.send(c, 0, null, null, null, null, o.toBundle());
            // as when it is tapped in the shade
            if ((n.getNotification().flags & Notification.FLAG_AUTO_CANCEL) != 0) clear(n);
        } catch (PendingIntent.CanceledException gone) {
            LauncherApp.I.apps.launch(e, null);
        }
    }

    private static void clear(StatusBarNotification n) {
        BadgeService b = BadgeService.connected;
        if (b == null) return;
        try {
            b.cancelNotification(n.getKey());
        } catch (Exception ignored) {
        }
    }
}
