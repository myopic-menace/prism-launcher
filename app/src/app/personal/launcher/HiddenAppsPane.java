package app.personal.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Lists apps hidden from the drawer so they can be shown again. */
public class HiddenAppsPane extends ListPane {
    public HiddenAppsPane(Context c) {
        super(c, "Hidden Apps");
        rebuild();
    }

    private void rebuild() {
        Context c = getContext();
        while (body.getChildCount() > 1) body.removeViewAt(1);
        List<AppEntry> hidden = LauncherApp.I.apps.hiddenApps();
        if (hidden.isEmpty()) {
            TextView t = Ui.text(c, "No hidden apps.\nTouch and hold an app in the drawer, then choose Hide App.", 15f,
                    pal.text2, null);
            t.setGravity(Gravity.CENTER);
            t.setLineSpacing(0, 1.15f);
            t.setPadding(Util.dp(c, 32), Util.dp(c, 60), Util.dp(c, 32), 0);
            body.addView(t, new LinearLayout.LayoutParams(-1, -2));
            return;
        }
        Rows.Group g = new Rows.Group(c, pal);
        for (final AppEntry e : hidden) {
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Util.dp(c, 14), Util.dp(c, 8), Util.dp(c, 14), Util.dp(c, 8));
            ImageView iv = new ImageView(c);
            Bitmap b = LauncherApp.I.icons.get(e);
            iv.setImageBitmap(b);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Util.dp(c, 44), Util.dp(c, 44));
            ilp.rightMargin = Util.dp(c, 14);
            row.addView(iv, ilp);
            TextView name = Ui.ellipsized(c, e.label, 16f, pal.text, Ui.medium(), 1);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView btn = Ui.text(c, "Unhide", 14f, pal.onAccent, Ui.semibold());
            btn.setGravity(Gravity.CENTER);
            btn.setBackground(Gfx.pill(c, pal.accent));
            btn.setPadding(Util.dp(c, 16), Util.dp(c, 8), Util.dp(c, 16), Util.dp(c, 8));
            btn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    LauncherApp.I.apps.setHidden(e, false);
                    Util.tick(v);
                    rebuild();
                }
            });
            Ui.pressable(btn);
            row.addView(btn);
            g.add(row, false);
        }
        addGroup(g);
        body.addView(Rows.footer(c, pal, "Hidden apps don’t appear in the drawer or on Home, but you can still find them in search."));
    }
}
