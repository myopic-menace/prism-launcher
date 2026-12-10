package app.personal.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.personal.launcher.HomeActivity;
import app.personal.launcher.Prompts;

/* loaded from: classes.dex */
final class CustomizeSheet {
    private CustomizeSheet() {
    }

    static void applyAll() {
        LauncherApp.I.icons.clear();
        LauncherApp.I.apps.reload();
    }

    static void applyOne(AppEntry appEntry, boolean z) {
        if (z) {
            LauncherApp.I.icons.evict(appEntry);
        }
        LauncherApp.I.apps.reload();
    }

    static void glyphStyles(Context context, final AppEntry appEntry) {
        Pal pal = HomeActivity.I.panePal;
        final Sheet sheet = new Sheet(context, "Glyph style");
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(0);
        linearLayout.setPadding(Util.dp(context, 12.0f), Util.dp(context, 6.0f), Util.dp(context, 12.0f), Util.dp(context, 8.0f));
        int glyphStyle = Customize.glyphStyle(appEntry);
        final ImageView[] imageViewArr = new ImageView[IconStore.STYLE_NAMES.length];
        final int i = 0;
        while (i < IconStore.STYLE_NAMES.length) {
            LinearLayout linearLayout2 = new LinearLayout(context);
            linearLayout2.setOrientation(1);
            linearLayout2.setGravity(1);
            linearLayout2.setPadding(0, Util.dp(context, 8.0f), 0, Util.dp(context, 8.0f));
            if (i == glyphStyle) {
                linearLayout2.setBackground(Gfx.round(pal.accentSoft, Util.dpf(context, 16.0f)));
            }
            ImageView imageView = new ImageView(context);
            imageViewArr[i] = imageView;
            linearLayout2.addView(imageView, new LinearLayout.LayoutParams(Util.dp(context, 54.0f), Util.dp(context, 54.0f)));
            TextView text = Ui.text(context, IconStore.STYLE_NAMES[i], 12.5f, i == glyphStyle ? pal.text : pal.text2, i == glyphStyle ? Ui.semibold() : null);
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
            layoutParams.topMargin = Util.dp(context, 6.0f);
            linearLayout2.addView(text, layoutParams);
            Ui.pressable(linearLayout2);
            linearLayout2.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.CustomizeSheet.5
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    Util.tick(view);
                    Customize.setGlyphStyle(AppEntry.this, i);
                    CustomizeSheet.applyOne(AppEntry.this, true);
                    sheet.dismiss();
                }
            });
            linearLayout.addView(linearLayout2, new LinearLayout.LayoutParams(0, -2, 1.0f));
            i++;
        }
        sheet.body.addView(linearLayout, new LinearLayout.LayoutParams(-1, -2));
        sheet.body.addView(Rows.footer(context, pal, "Auto picks a style from the icon itself. Detail suits a symbol on a solid badge; Outline draws the icon's edges as fine lines."));
        sheet.show();
        final int dp = Util.dp(context, 54.0f);
        LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.CustomizeSheet.6
            @Override // java.lang.Runnable
            public void run() {
                final Bitmap[] bitmapArr = new Bitmap[imageViewArr.length];
                for (int i2 = 0; i2 < imageViewArr.length; i2++) {
                    bitmapArr[i2] = LauncherApp.I.icons.preview(appEntry, dp, i2);
                }
                LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.CustomizeSheet.6.1
                    @Override // java.lang.Runnable
                    public void run() {
                        for (int i3 = 0; i3 < imageViewArr.length; i3++) {
                            if (bitmapArr[i3] != null) {
                                imageViewArr[i3].setImageBitmap(bitmapArr[i3]);
                            }
                        }
                    }
                });
            }
        });
    }

    static void show(final Context context, final AppEntry appEntry) {
        Sheet sheet = new Sheet(context, appEntry.origLabel);
        sheet.row(24, "Rename", appEntry.label.equals(appEntry.origLabel) ? null : appEntry.label, false, new Runnable() { // from class: app.personal.launcher.CustomizeSheet.1
            @Override // java.lang.Runnable
            public void run() {
                Prompts.text(context, "Rename App", appEntry.origLabel, appEntry.label, "Save", new Prompts.TextCallback() { // from class: app.personal.launcher.CustomizeSheet.1.1
                    @Override // app.personal.launcher.Prompts.TextCallback
                    public void onText(String str) {
                        AppEntry appEntry2 = appEntry;
                        if (str.equals(appEntry.origLabel)) {
                            str = null;
                        }
                        Customize.setLabel(appEntry2, str);
                        CustomizeSheet.applyOne(appEntry, false);
                    }
                }).show();
            }
        });
        sheet.row(28, "Choose icon image…", Customize.hasCustomIcon(appEntry) ? "Using a custom image" : null, false, new Runnable() { // from class: app.personal.launcher.CustomizeSheet.2
            @Override // java.lang.Runnable
            public void run() {
                HomeActivity.I.pickImage(new HomeActivity.ImageCallback() { // from class: app.personal.launcher.CustomizeSheet.2.1
                    @Override // app.personal.launcher.HomeActivity.ImageCallback
                    public void onImage(Bitmap bitmap) {
                        Customize.setIconBitmap(context, appEntry, bitmap);
                        CustomizeSheet.applyOne(appEntry, true);
                    }
                });
            }
        });
        if (IconStore.layered() && !Customize.hasCustomIcon(appEntry)) {
            int glyphStyle = Customize.glyphStyle(appEntry);
            sheet.row(28, "Glyph style", IconStore.STYLE_NAMES[glyphStyle] + (glyphStyle == 0 ? " (chosen for this icon)" : ""), false, new Runnable() { // from class: app.personal.launcher.CustomizeSheet.3
                @Override // java.lang.Runnable
                public void run() {
                    CustomizeSheet.glyphStyles(context, appEntry);
                }
            });
        }
        if (Customize.isCustomized(appEntry)) {
            sheet.row(3, "Reset to original", null, true, new Runnable() { // from class: app.personal.launcher.CustomizeSheet.4
                @Override // java.lang.Runnable
                public void run() {
                    Customize.reset(context, appEntry);
                    CustomizeSheet.applyOne(appEntry, true);
                }
            });
        }
        sheet.show();
    }
}
