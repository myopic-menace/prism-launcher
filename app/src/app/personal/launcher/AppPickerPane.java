package app.personal.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Choose one installed app. */
public class AppPickerPane extends ListPane {
    public interface Picked {
        void onPicked(AppEntry e);
    }

    public AppPickerPane(Context c, String title, final Picked cb) {
        super(c, title);
        Rows.Group g = new Rows.Group(c, pal);
        for (final AppEntry e : LauncherApp.I.apps.all()) {
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(Util.dp(c, Aurora.ROW_DP));
            row.setPadding(Util.dp(c, Rows.IN_DP), Util.dp(c, 8), Util.dp(c, Rows.IN_DP), Util.dp(c, 8));
            ImageView iv = new ImageView(c);
            Bitmap b = LauncherApp.I.icons.get(e);
            iv.setImageBitmap(b);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Util.dp(c, 40), Util.dp(c, 40));
            ilp.rightMargin = Util.dp(c, 14);
            row.addView(iv, ilp);
            TextView name = Ui.ellipsized(c, e.label, 15f, pal.text, Fonts.jost(400), 1);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            row.setClickable(true);
            Rows.dim(row);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dismiss();
                    cb.onPicked(e);
                }
            });
            g.add(row, false);
        }
        addGroup(g);
    }
}
