package app.personal.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** The timer's alarm and its notification's buttons, and setting it again after a restart ({@link PrismTimer}). */
public class TimerReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String a = i == null ? null : i.getAction();
        if (a == null || LauncherApp.I == null) return;
        if (PrismTimer.RING.equals(a)) PrismTimer.ring(c);
        else if (PrismTimer.STOP.equals(a)) PrismTimer.stop(c);
        else if (PrismTimer.MORE.equals(a)) PrismTimer.oneMore(c);
        else if (Intent.ACTION_TIME_CHANGED.equals(a)) PrismTimer.restore(c, true);
        else if (Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) PrismTimer.restore(c, false);
    }
}
