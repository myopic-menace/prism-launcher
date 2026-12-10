package app.personal.launcher;

import android.content.Context;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import app.personal.launcher.Rows;

/* loaded from: classes.dex */
public class AppPickerPane extends ListPane {

    public interface Picked {
        void onPicked(AppEntry appEntry);
    }

    public AppPickerPane(Context context, String str, final Picked picked) {
        super(context, str);
        Rows.Group group = new Rows.Group(context, this.pal);
        for (final AppEntry appEntry : LauncherApp.I.apps.all()) {
            LinearLayout linearLayout = new LinearLayout(context);
            linearLayout.setOrientation(0);
            linearLayout.setGravity(16);
            linearLayout.setPadding(Util.dp(context, 14.0f), Util.dp(context, 8.0f), Util.dp(context, 14.0f), Util.dp(context, 8.0f));
            ImageView imageView = new ImageView(context);
            imageView.setImageBitmap(LauncherApp.I.icons.get(appEntry));
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(Util.dp(context, 40.0f), Util.dp(context, 40.0f));
            layoutParams.rightMargin = Util.dp(context, 14.0f);
            linearLayout.addView(imageView, layoutParams);
            linearLayout.addView(Ui.ellipsized(context, appEntry.label, 16.0f, this.pal.text, Ui.medium(), 1), new LinearLayout.LayoutParams(0, -2, 1.0f));
            linearLayout.setClickable(true);
            Rows.dim(linearLayout);
            linearLayout.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.AppPickerPane.1
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    AppPickerPane.this.dismiss();
                    picked.onPicked(appEntry);
                }
            });
            group.add(linearLayout, false);
        }
        addGroup(group);
    }
}
