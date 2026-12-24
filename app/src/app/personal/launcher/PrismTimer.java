package app.personal.launcher;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.SystemClock;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.List;

/**
 * Prism's own timer: one at a time, shown by the Timer widget. (Typed timers still go to the Clock app.)
 * When it ends is kept in the settings and handed to the system's alarm clock, so it rings with Prism
 * closed and the phone idle; {@link TimerReceiver} sets it again after a restart.
 */
final class PrismTimer {
    private PrismTimer() {}

    static final int IDLE = 0, RUNNING = 1, PAUSED = 2, RINGING = 3;
    static final String RING = "app.personal.launcher.TIMER_RING", STOP = "app.personal.launcher.TIMER_STOP", MORE = "app.personal.launcher.TIMER_MORE";
    static final String CHANNEL = "timer";
    static final int ID = 7002;
    /** A ringing timer nobody answers goes quiet after this long. */
    private static final long RINGS_FOR = 5 * 60000L;

    interface Listener {
        void onTimer();
    }

    private static final List<Listener> listeners = new ArrayList<Listener>();

    static void listen(Listener l) {
        if (!listeners.contains(l)) listeners.add(l);
    }

    static void forget(Listener l) {
        listeners.remove(l);
    }

    private static SharedPreferences sp() {
        return LauncherApp.I.prefs.raw();
    }

    static int state() {
        int s = sp().getInt("timer_state", IDLE);
        // nobody answered it, or its alarm never came (a restored backup): it's over
        return (s == RINGING || s == RUNNING) && System.currentTimeMillis() - sp().getLong("timer_end", 0) > RINGS_FOR ? IDLE : s;
    }

    /** The whole length of the timer that is set, or that was last. */
    static long length() {
        return Math.max(1000L, sp().getLong("timer_len", 5 * 60000L));
    }

    static String name() {
        return sp().getString("timer_name", "");
    }

    static long left() {
        switch (state()) {
            case RUNNING:
                return Math.max(0, sp().getLong("timer_end", 0) - System.currentTimeMillis());
            case PAUSED:
                return sp().getLong("timer_left", 0);
            default:
                return 0;
        }
    }

    static void start(Context c, long ms, String name) {
        quiet(c);
        sp().edit().putLong("timer_len", ms).putString("timer_name", name == null ? "" : name.trim()).apply();
        run(c, ms);
    }

    private static void run(Context c, long ms) {
        sp().edit().putInt("timer_state", RUNNING).putLong("timer_end", System.currentTimeMillis() + ms)
                .putLong("timer_up", SystemClock.elapsedRealtime() + ms).putInt("timer_boot", boot(c)).commit();
        alarm(c);
        tell();
    }

    static void pause(Context c) {
        if (state() != RUNNING) return;
        long left = left();
        cancelAlarm(c);
        sp().edit().putInt("timer_state", PAUSED).putLong("timer_left", Math.max(1000, left)).commit();
        tell();
    }

    static void resume(Context c) {
        if (state() == PAUSED) run(c, left());
    }

    /** Ends it, whatever it was doing. */
    static void stop(Context c) {
        cancelAlarm(c);
        quiet(c);
        sp().edit().putInt("timer_state", IDLE).commit();
        tell();
    }

    static void oneMore(Context c) {
        quiet(c);
        sp().edit().putLong("timer_len", 60000L).apply();
        run(c, 60000L);
    }

    /** Past this, the moment it was for is gone: it's told without a sound. */
    private static final long TOO_LATE = 3 * 60000L;

    /** It ended while the phone was off or asleep: said once, quietly, with when it was. */
    private static void missed(Context c, long end) {
        sp().edit().putInt("timer_state", IDLE).commit();
        cancelAlarm(c);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel ch = new NotificationChannel("timer_missed", "Missed timer", NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("Tells you, without a sound, about a timer that ended while the phone was off");
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
        String n = name(), at = android.text.format.DateFormat.getTimeFormat(c).format(new java.util.Date(end));
        boolean today = android.text.format.DateUtils.isToday(end);
        nm.notify(ID, new Notification.Builder(c, "timer_missed")
                .setSmallIcon(Icon.createWithBitmap(glyph()))
                .setColor(0xFFBFD2FF)
                .setContentTitle((n.length() > 0 ? n : "Your timer") + " ended at " + at + (today ? "" : " " + new java.text.SimpleDateFormat("EEEE", java.util.Locale.getDefault()).format(new java.util.Date(end))))
                .setContentText("The phone was off or restarting")
                .setContentIntent(home(c))
                .setAutoCancel(true)
                .build());
        tell();
    }

    /** Time's up (from the alarm). A late or stray alarm for a timer that was paused or stopped does nothing. */
    static void ring(Context c) {
        if (sp().getInt("timer_state", IDLE) != RUNNING) return;
        long early = sp().getLong("timer_end", 0) - System.currentTimeMillis();
        if (sp().getInt("timer_boot", -1) == boot(c)) {
            // the timer counts real time: the phone's clock may just have been moved, and this alarm with it
            early = sp().getLong("timer_up", 0) - SystemClock.elapsedRealtime();
            if (early > 2000) sp().edit().putLong("timer_end", System.currentTimeMillis() + early).commit();
        }
        if (early > 2000) {
            alarm(c); // it was moved on in the meantime
            tell();
            return;
        }
        if (-early > TOO_LATE) {
            missed(c, System.currentTimeMillis() + early);
            return;
        }
        sp().edit().putInt("timer_state", RINGING).putLong("timer_end", System.currentTimeMillis()).commit();
        sound(c);
        tell();
    }

    /** After a restart or an update of Prism, or when the phone's clock was changed: the alarm is set again. */
    static void restore(Context c, boolean clockMoved) {
        if (sp().getInt("timer_state", IDLE) != RUNNING) return;
        if (clockMoved && sp().getInt("timer_boot", -1) == boot(c)) {
            // the timer counts real time, not what the clock says
            long left = sp().getLong("timer_up", 0) - SystemClock.elapsedRealtime();
            sp().edit().putLong("timer_end", System.currentTimeMillis() + Math.max(0, left)).commit();
        }
        if (left() <= 0) ring(c);
        else alarm(c);
        tell();
    }

    private static int boot(Context c) {
        return Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
    }

    private static void tell() {
        LauncherApp.I.main.post(new Runnable() {
            @Override
            public void run() {
                for (Listener l : new ArrayList<Listener>(listeners)) l.onTimer();
            }
        });
    }

    // ------------------------------------------------------------------ the alarm

    private static PendingIntent to(Context c, String action, int code) {
        return PendingIntent.getBroadcast(c, code, new Intent(c, TimerReceiver.class).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent home(Context c) {
        return PendingIntent.getActivity(c, 84, new Intent(c, HomeActivity.class).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void alarm(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        long at = sp().getLong("timer_end", 0);
        PendingIntent ring = to(c, RING, 81);
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, home(c)), ring);
        } catch (SecurityException e) { // exact alarms were taken away: as close as the system allows
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, ring);
        }
    }

    private static void cancelAlarm(Context c) {
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).cancel(to(c, RING, 81));
    }

    private static void quiet(Context c) {
        ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(ID);
    }

    /** Without notifications there is nothing to ring with, so the Timer sheet asks for them. */
    static boolean canRing(Context c) {
        if (!NoteBar.allowed(c)) return false;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel ch = nm.getNotificationChannel(CHANNEL);
        return nm.areNotificationsEnabled() && (ch == null || ch.getImportance() > NotificationManager.IMPORTANCE_LOW);
    }

    private static void sound(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Timer", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Rings when Prism’s timer ends");
        ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[]{0, 500, 500});
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
        String n = name();
        Icon ic = Icon.createWithBitmap(glyph());
        Notification.Builder b = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(ic)
                .setColor(0xFFBFD2FF)
                .setContentTitle(n.length() > 0 ? n + ": time’s up" : "Time’s up")
                .setContentText(Commands.describe((int) (length() / 1000)) + " timer")
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(home(c))
                .setDeleteIntent(to(c, STOP, 82)) // swiping it away stops it
                .setTimeoutAfter(RINGS_FOR)
                .addAction(new Notification.Action.Builder(ic, "Stop", to(c, STOP, 82)).build())
                .addAction(new Notification.Action.Builder(ic, "+1 min", to(c, MORE, 83)).build());
        Notification note = b.build();
        note.flags |= Notification.FLAG_INSISTENT; // the sound repeats until it's answered
        nm.notify(ID, note);
    }

    private static Bitmap glyph() {
        Bitmap b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        Glyphs.draw(new Canvas(b), Glyphs.TIMER, 48, 48, 88, 0xFFFFFFFF, false);
        return b;
    }
}
