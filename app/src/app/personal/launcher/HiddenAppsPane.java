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
            TextView t = Ui.text(c, "No hidden apps.\nTouch and hold an app, then choose Hide App.", 15f,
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
            row.setPadding(Util.dp(c, Rows.IN_DP), Util.dp(c, 8), Util.dp(c, Rows.IN_DP), Util.dp(c, 8));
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
            TextView add = Ui.text(c, "Add to Home", 14f, pal.text, Ui.medium());
            add.setGravity(Gravity.CENTER);
            add.setBackground(Aurora.quietButton(c));
            add.setMinHeight(Util.dp(c, 44));
            add.setPadding(Util.dp(c, 14), Util.dp(c, 8), Util.dp(c, 14), Util.dp(c, 8));
            add.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Util.tick(v);
                    HomeActivity.I.surface.addToHome(e);
                }
            });
            Ui.pressable(add);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-2, -2);
            alp.rightMargin = Util.dp(c, 8);
            TextView btn = Ui.text(c, "Unhide", 14f, pal.onAccent, Ui.semibold());
            btn.setGravity(Gravity.CENTER);
            btn.setBackground(Gfx.accentPill(c, pal));
            btn.setMinHeight(Util.dp(c, 44));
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
            // the name gets what the buttons leave; when that's too little for it, they go on a line of their own
            int any = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
            name.measure(any, any);
            add.measure(any, any);
            btn.measure(any, any);
            int wide = getResources().getDisplayMetrics().widthPixels - insetLeft - insetRight - 2 * Util.dp(c, Aurora.PAD_DP) - 2 * Util.dp(c, Rows.IN_DP);
            int around = Util.dp(c, 44 + 14 + 8 + 12) + add.getMeasuredWidth() + btn.getMeasuredWidth();
            if (name.getMeasuredWidth() + around <= wide) {
                row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
                row.addView(add, alp);
                row.addView(btn);
            } else {
                name.setMaxLines(2);
                name.setSingleLine(false);
                LinearLayout col = new LinearLayout(c), keys = new LinearLayout(c);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(name, new LinearLayout.LayoutParams(-1, -2));
                keys.addView(add, alp);
                if (Util.dp(c, 44 + 14 + 8) + add.getMeasuredWidth() + btn.getMeasuredWidth() > wide) {
                    // the largest text: the buttons don't fit side by side either
                    keys.setOrientation(LinearLayout.VERTICAL);
                    alp.rightMargin = 0;
                    alp.bottomMargin = Util.dp(c, 8);
                }
                keys.addView(btn);
                LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(-2, -2);
                klp.topMargin = Util.dp(c, 8);
                col.addView(keys, klp);
                row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            }
            g.add(row, false);
        }
        addGroup(g);
        addFooter("Hidden apps stay out of the drawer’s list. Tap one here to open it, find it in search, or keep it on Home.");
    }
}
