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
            TextView t = Ui.text(c, "No hidden apps.\nTouch and hold an app, press More, then Hide App.", 15f,
                    pal.text2, null);
            t.setGravity(Gravity.CENTER);
            t.setLineSpacing(0, 1.15f);
            t.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 60), Util.dp(c, Aurora.PAD_DP), 0);
            body.addView(t, new LinearLayout.LayoutParams(-1, -2));
            return;
        }
        Rows.Group g = new Rows.Group(c, pal);
        for (final AppEntry e : hidden) {
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(Util.dp(c, Aurora.ROW_DP));
            row.setPadding(Util.dp(c, Rows.IN_DP), Util.dp(c, 4), Util.dp(c, 8), Util.dp(c, 4));
            ImageView iv = new ImageView(c);
            Bitmap b = LauncherApp.I.icons.get(e);
            iv.setImageBitmap(b);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Util.dp(c, 44), Util.dp(c, 44));
            ilp.rightMargin = Util.dp(c, 14);
            row.addView(iv, ilp);
            TextView name = Ui.ellipsized(c, e.label, 15f, pal.text, Fonts.jost(400), 1);
            // tap the row to open the app without unhiding it
            row.setClickable(true);
            Rows.dim(row);
            row.setContentDescription("Open " + e.label);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    LauncherApp.I.apps.launch(e, v);
                }
            });
            name.setMaxLines(Ui.bigText(c) ? 2 : 1);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            row.addView(icon(Glyphs.EYE, pal.text, "Unhide " + e.label, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    LauncherApp.I.apps.setHidden(e, false);
                    Util.tick(v);
                    rebuild();
                    HomeActivity.I.toast(e.label + " is no longer hidden", "Undo", new Runnable() {
                        @Override
                        public void run() {
                            LauncherApp.I.apps.setHidden(e, true);
                            rebuild();
                        }
                    }, null);
                }
            }));
            row.addView(icon(Glyphs.MORE, pal.text2, "More for " + e.label, new View.OnClickListener() {
                @Override
                public void onClick(final View v) {
                    Sheet s = new Sheet(getContext(), e.label);
                    s.row(Glyphs.PLUS, "Add to Home", null, false, new Runnable() {
                        @Override
                        public void run() {
                            HomeActivity.I.surface.addToHome(e);
                        }
                    });
                    s.row(Glyphs.INFO, "App Info", null, false, new Runnable() {
                        @Override
                        public void run() {
                            LauncherApp.I.apps.appInfo(e, v);
                        }
                    });
                    s.show();
                }
            }));
            g.add(row, false);
        }
        addGroup(g);
    }

    private View icon(int glyph, int colour, String says, View.OnClickListener l) {
        Context c = getContext();
        Ui.IconButton b = new Ui.IconButton(c, glyph, colour, 20f);
        b.setContentDescription(says);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(Util.dp(c, 46), Util.dp(c, 48)));
        return b;
    }
}
