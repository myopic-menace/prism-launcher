package app.personal.launcher;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.os.Bundle;
import android.util.SizeF;

import java.util.ArrayList;

/**
 * Hosts other apps' widgets. They fill their place to the edge, as Prism's own cards do, without the
 * margin Android puts round every widget, and they are told that Prism draws the glass card behind them.
 */
final class WidgetHost extends AppWidgetHost {
    /**
     * Set in a widget's options when the launcher draws Duskfall's card behind it: only the launcher can
     * blur the wallpaper, so a widget that sees this draws no background of its own.
     */
    static final String GLASS = "duskfall_glass";

    WidgetHost(Context c, int id) {
        super(c, id);
    }

    @Override
    protected AppWidgetHostView onCreateView(Context c, int id, AppWidgetProviderInfo info) {
        return new Host(c);
    }

    /** Android sets its margin again whenever the widget's app is updated, so it is refused rather than undone. */
    private static final class Host extends AppWidgetHostView {
        Host(Context c) {
            super(c);
        }

        @Override
        public void setPadding(int l, int t, int r, int b) {
            super.setPadding(0, 0, 0, 0);
        }
    }

    /** What a widget is told as it is added, before it draws for the first time. */
    static Bundle firstOptions() {
        Bundle o = new Bundle();
        o.putBoolean(GLASS, true);
        return o;
    }

    /**
     * Tells a widget its size (in pixels here) and about the card. AppWidgetHostView's own method would take
     * Android's margin off the size. A widget redraws when told, so nothing is sent that it already knows.
     */
    static void tell(Context c, int id, int wPx, int hPx) {
        float d = c.getResources().getDisplayMetrics().density;
        int w = Math.round(wPx / d), h = Math.round(hPx / d);
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            Bundle o = m.getAppWidgetOptions(id);
            if (o.getBoolean(GLASS) && o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) == w && o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH) == w
                    && o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) == h && o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) == h) return;
            Bundle n = firstOptions();
            n.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w);
            n.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w);
            n.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h);
            n.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h);
            ArrayList<SizeF> sizes = new ArrayList<SizeF>();
            sizes.add(new SizeF(w, h));
            n.putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, sizes);
            m.updateAppWidgetOptions(id, n);
        } catch (Exception ignored) {
            // the widget's app was removed meanwhile
        }
    }
}
