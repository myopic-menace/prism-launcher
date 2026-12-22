package app.personal.launcher;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.view.View;
import android.widget.RemoteViews;

/**
 * The Cut Glass clock as an ordinary Android widget, for the lock screen's widget page or another launcher.
 * Such a widget can only show a picture, so it is drawn anew at each minute by an alarm that never wakes
 * the phone: asleep, it waits and catches up when the screen comes on. No widget, no alarm.
 */
public class CutGlassWidget extends AppWidgetProvider {
    static final String TICK = "app.personal.launcher.CLOCK_TICK";

    @Override
    public void onReceive(Context c, Intent i) {
        String a = i == null ? null : i.getAction();
        if (LauncherApp.I == null) return;
        if (TICK.equals(a) || Intent.ACTION_TIME_CHANGED.equals(a) || Intent.ACTION_TIMEZONE_CHANGED.equals(a) || Intent.ACTION_LOCALE_CHANGED.equals(a)) {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            onUpdate(c, m, m.getAppWidgetIds(new ComponentName(c, CutGlassWidget.class)));
        } else super.onReceive(c, i);
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) draw(c, m, id, m.getAppWidgetOptions(id));
        next(c, ids.length > 0);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle options) {
        draw(c, m, id, options);
        next(c, true);
    }

    @Override
    public void onDisabled(Context c) {
        next(c, false);
    }

    private static void next(Context c, boolean on) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent p = PendingIntent.getBroadcast(c, 0, new Intent(c, CutGlassWidget.class).setAction(TICK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (on) am.setExact(AlarmManager.RTC, (System.currentTimeMillis() / 60000 + 1) * 60000, p);
        else am.cancel(p);
    }

    private static void draw(Context c, AppWidgetManager m, int id, Bundle o) {
        // upright, a widget is its least width by its greatest height
        int w = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), h = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        RemoteViews v = new RemoteViews(c.getPackageName(), c.getResources().getIdentifier("cut_glass", "layout", c.getPackageName()));
        CutClock k = new CutClock(c, true);
        v.setImageViewBitmap(android.R.id.icon, picture(k, Util.dp(c, w > 0 ? Math.min(w, 600) : 360), Util.dp(c, h > 0 ? Math.min(h, 260) : 180)));
        v.setContentDescription(android.R.id.icon, k.getContentDescription());
        Intent open = new Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(android.R.id.icon, PendingIntent.getActivity(c, 1, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        try {
            m.updateAppWidget(id, v);
        } catch (RuntimeException e) { // removed meanwhile, or the system turned the picture down
            ErrorLog.record("Cut Glass widget", e);
        }
    }

    static Bitmap picture(CutClock k, int w, int h) {
        k.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        k.layout(0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        k.draw(new Canvas(b));
        return b;
    }
}
