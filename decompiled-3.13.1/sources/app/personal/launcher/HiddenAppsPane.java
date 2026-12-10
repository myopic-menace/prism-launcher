package app.personal.launcher;

import android.content.Context;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.personal.launcher.Rows;
import java.util.List;

/* loaded from: classes.dex */
public class HiddenAppsPane extends ListPane {
    public HiddenAppsPane(Context context) {
        super(context, "Hidden Apps");
        rebuild();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void rebuild() {
        Context context = getContext();
        while (this.body.getChildCount() > 1) {
            this.body.removeViewAt(1);
        }
        List<AppEntry> hiddenApps = LauncherApp.I.apps.hiddenApps();
        if (hiddenApps.isEmpty()) {
            TextView text = Ui.text(context, "No hidden apps.\nTouch and hold an app, then choose Hide App.", 15.0f, this.pal.text2, null);
            text.setGravity(17);
            text.setLineSpacing(0.0f, 1.15f);
            text.setPadding(Util.dp(context, 32.0f), Util.dp(context, 60.0f), Util.dp(context, 32.0f), 0);
            this.body.addView(text, new LinearLayout.LayoutParams(-1, -2));
            return;
        }
        Rows.Group group = new Rows.Group(context, this.pal);
        for (final AppEntry appEntry : hiddenApps) {
            LinearLayout linearLayout = new LinearLayout(context);
            linearLayout.setOrientation(0);
            linearLayout.setGravity(16);
            linearLayout.setPadding(Util.dp(context, 14.0f), Util.dp(context, 8.0f), Util.dp(context, 14.0f), Util.dp(context, 8.0f));
            ImageView imageView = new ImageView(context);
            imageView.setImageBitmap(LauncherApp.I.icons.get(appEntry));
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(Util.dp(context, 44.0f), Util.dp(context, 44.0f));
            layoutParams.rightMargin = Util.dp(context, 14.0f);
            linearLayout.addView(imageView, layoutParams);
            linearLayout.addView(Ui.ellipsized(context, appEntry.label, 16.0f, this.pal.text, Ui.medium(), 1), new LinearLayout.LayoutParams(0, -2, 1.0f));
            linearLayout.setClickable(true);
            Rows.dim(linearLayout);
            linearLayout.setContentDescription("Open " + appEntry.label);
            linearLayout.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.HiddenAppsPane.1
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    LauncherApp.I.apps.launch(appEntry, view);
                }
            });
            TextView text2 = Ui.text(context, "Add to Home", 14.0f, this.pal.text, Ui.medium());
            text2.setGravity(17);
            text2.setBackground(Gfx.pill(context, this.pal.field));
            text2.setPadding(Util.dp(context, 14.0f), Util.dp(context, 8.0f), Util.dp(context, 14.0f), Util.dp(context, 8.0f));
            text2.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.HiddenAppsPane.2
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    Util.tick(view);
                    HomeActivity.I.surface.addToHome(appEntry);
                }
            });
            Ui.pressable(text2);
            LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-2, -2);
            layoutParams2.rightMargin = Util.dp(context, 8.0f);
            linearLayout.addView(text2, layoutParams2);
            TextView text3 = Ui.text(context, "Unhide", 14.0f, this.pal.onAccent, Ui.semibold());
            text3.setGravity(17);
            text3.setBackground(Gfx.pill(context, this.pal.accent));
            text3.setPadding(Util.dp(context, 16.0f), Util.dp(context, 8.0f), Util.dp(context, 16.0f), Util.dp(context, 8.0f));
            text3.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.HiddenAppsPane.3
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    LauncherApp.I.apps.setHidden(appEntry, false);
                    Util.tick(view);
                    HiddenAppsPane.this.rebuild();
                }
            });
            Ui.pressable(text3);
            linearLayout.addView(text3);
            group.add(linearLayout, false);
        }
        addGroup(group);
        this.body.addView(Rows.footer(context, this.pal, "Hidden apps stay out of the drawer’s list. Tap one here to open it, find it in search, or keep it on Home."));
    }
}
