package app.personal.launcher;

import android.content.Context;
import android.graphics.Bitmap;

/** Rename an app or give it a different icon. */
final class CustomizeSheet {
    private CustomizeSheet() {}

    /** After one app was renamed or given a new icon: redraw just that one. */
    static void applyOne(AppEntry e, boolean iconChanged) {
        if (iconChanged) LauncherApp.I.icons.evict(e);
        LauncherApp.I.apps.reload();
    }

    static void show(final Context c, final AppEntry e) {
        Sheet sh = new Sheet(c, e.origLabel);
        sh.row(Glyphs.PENCIL, "Rename", e.label.equals(e.origLabel) ? null : e.label, false, new Runnable() {
            @Override
            public void run() {
                Prompts.text(c, "Rename App", e.origLabel, e.label, "Save", new Prompts.TextCallback() {
                    @Override
                    public void onText(String t) {
                        Customize.setLabel(e, t.equals(e.origLabel) ? null : t);
                        applyOne(e, false);
                    }
                }).show();
            }
        });
        sh.row(Glyphs.WALLPAPER, "Choose icon image…", Customize.hasCustomIcon(e) ? "Using a custom image" : null, false, new Runnable() {
            @Override
            public void run() {
                HomeActivity.I.pickImage(new HomeActivity.ImageCallback() {
                    @Override
                    public void onImage(Bitmap b) {
                        Customize.setIconBitmap(c, e, b);
                        applyOne(e, true);
                    }
                });
            }
        });
        if (IconStore.twoTone() && !Customize.hasCustomIcon(e)) {
            int own = Customize.drawing(e), now = IconDrawings.of(e);
            sh.row(Glyphs.GRID, "Drawing", own == Customize.DRAWING_AUTO
                    ? (now < 0 ? "The app’s own glyph" : TwoTone.NAMES[now] + " (chosen for this app)")
                    : now < 0 ? "The app’s own glyph" : TwoTone.NAMES[now], false, new Runnable() {
                @Override
                public void run() {
                    drawings(c, e);
                }
            });
        }
        if (IconStore.layered() && !Customize.hasCustomIcon(e) && !(IconStore.twoTone() && IconDrawings.of(e) >= 0)) {
            int st = Customize.glyphStyle(e);
            sh.row(Glyphs.WALLPAPER, "Glyph style", IconStore.STYLE_NAMES[st] + (st == 0 ? " (chosen for this icon)" : ""), false,
                    new Runnable() {
                        @Override
                        public void run() {
                            glyphStyles(c, e);
                        }
                    });
        }
        if (Customize.isCustomized(e)) {
            sh.row(Glyphs.REFRESH, "Reset to original", null, true, new Runnable() {
                @Override
                public void run() {
                    Customize.reset(c, e);
                    applyOne(e, true);
                }
            });
        }
        sh.show();
    }

    /** Picks one of the Two-tone drawings, the app's own glyph, or Prism's choice. */
    static void drawings(final Context c, final AppEntry e) {
        final Pal pal = HomeActivity.I.panePal;
        final Sheet sh = new Sheet(c, "Drawing");
        final int cur = Customize.drawing(e);
        sh.row(cur == Customize.DRAWING_AUTO ? Glyphs.CHECK : 0, "Automatic", null, false, new Runnable() {
            @Override
            public void run() {
                Customize.setDrawing(e, Customize.DRAWING_AUTO);
                applyOne(e, true);
            }
        });
        sh.row(cur == Customize.DRAWING_NONE ? Glyphs.CHECK : 0, "The app’s own glyph", null, false, new Runnable() {
            @Override
            public void run() {
                Customize.setDrawing(e, Customize.DRAWING_NONE);
                applyOne(e, true);
            }
        });
        float cell = Ui.bigText(c) ? 96 : 84;
        Ui.FlowGrid g = new Ui.FlowGrid(c, 4, Util.dp(c, cell));
        final int art = Util.dp(c, 44);
        for (int i = 0; i < TwoTone.NAMES.length; i++) {
            final int id = i;
            android.widget.LinearLayout col = new android.widget.LinearLayout(c);
            col.setOrientation(android.widget.LinearLayout.VERTICAL);
            col.setGravity(android.view.Gravity.CENTER);
            if (id == cur) col.setBackground(Gfx.round(pal.accentSoft, Util.dpf(c, Aurora.R_BTN)));
            col.setSelected(id == cur);
            Bitmap b = Bitmap.createBitmap(art, art, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas k = new android.graphics.Canvas(b);
            k.scale(art / TwoTone.GRID, art / TwoTone.GRID);
            TwoTone.draw(k, id);
            android.widget.ImageView iv = new android.widget.ImageView(c);
            iv.setImageBitmap(b);
            col.addView(iv, new android.widget.LinearLayout.LayoutParams(art, art));
            android.widget.TextView t = Ui.text(c, TwoTone.NAMES[i], 12.5f, id == cur ? pal.text : pal.text2, id == cur ? Ui.semibold() : null);
            t.setGravity(android.view.Gravity.CENTER);
            Ui.oneLine(t);
            android.widget.LinearLayout.LayoutParams tl = new android.widget.LinearLayout.LayoutParams(-1, -2);
            tl.topMargin = Util.dp(c, 6);
            col.addView(t, tl);
            Ui.pressable(col);
            col.setOnClickListener(new android.view.View.OnClickListener() {
                @Override
                public void onClick(android.view.View v) {
                    Util.tick(v);
                    Customize.setDrawing(e, id);
                    applyOne(e, true);
                    sh.dismiss();
                }
            });
            g.addView(col);
        }
        android.widget.LinearLayout.LayoutParams gl = new android.widget.LinearLayout.LayoutParams(-1, -2);
        gl.leftMargin = gl.rightMargin = Util.dp(c, Aurora.PAD_DP - 4);
        gl.topMargin = Util.dp(c, 6);
        sh.body.addView(g, gl);
        sh.body.addView(Rows.footer(c, pal, "Each drawing is given to one app. Picking one here takes it from the app that has it now."));
        sh.show();
    }

    /** Picks how this app's glyph is drawn, with a preview of each style. */
    static void glyphStyles(final Context c, final AppEntry e) {
        final Pal pal = HomeActivity.I.panePal;
        final Sheet sh = new Sheet(c, "Glyph style");
        android.widget.LinearLayout row = new android.widget.LinearLayout(c);
        row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        row.setPadding(Util.dp(c, Aurora.PAD_DP - 4), Util.dp(c, 6), Util.dp(c, Aurora.PAD_DP - 4), Util.dp(c, 8));
        final int cur = Customize.glyphStyle(e);
        final android.widget.ImageView[] views = new android.widget.ImageView[IconStore.STYLE_NAMES.length];
        for (int i = 0; i < IconStore.STYLE_NAMES.length; i++) {
            final int st = i;
            android.widget.LinearLayout col = new android.widget.LinearLayout(c);
            col.setOrientation(android.widget.LinearLayout.VERTICAL);
            col.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            col.setPadding(0, Util.dp(c, 8), 0, Util.dp(c, 8));
            if (st == cur) col.setBackground(Gfx.round(pal.accentSoft, Util.dpf(c, Aurora.R_BTN)));
            col.setSelected(st == cur);
            android.widget.ImageView iv = new android.widget.ImageView(c);
            views[i] = iv;
            col.addView(iv, new android.widget.LinearLayout.LayoutParams(Util.dp(c, 54), Util.dp(c, 54)));
            android.widget.TextView t = Ui.text(c, IconStore.STYLE_NAMES[i], 12.5f, st == cur ? pal.text : pal.text2,
                    st == cur ? Ui.semibold() : null);
            t.setGravity(android.view.Gravity.CENTER);
            Ui.oneLine(t);
            android.widget.LinearLayout.LayoutParams tl = new android.widget.LinearLayout.LayoutParams(-1, -2);
            tl.topMargin = Util.dp(c, 6);
            tl.leftMargin = tl.rightMargin = Util.dp(c, 3);
            col.addView(t, tl);
            Ui.pressable(col);
            col.setOnClickListener(new android.view.View.OnClickListener() {
                @Override
                public void onClick(android.view.View v) {
                    Util.tick(v);
                    Customize.setGlyphStyle(e, st);
                    applyOne(e, true);
                    sh.dismiss();
                }
            });
            row.addView(col, new android.widget.LinearLayout.LayoutParams(0, -2, 1f));
        }
        sh.body.addView(row, new android.widget.LinearLayout.LayoutParams(-1, -2));
        sh.body.addView(Rows.footer(c, pal, "Auto picks a style from the icon itself. Detail suits a symbol on a solid badge; "
                + "Outline draws the icon’s edges as fine lines."));
        sh.show();
        final int size = Util.dp(c, 54);
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap[] out = new Bitmap[views.length];
                for (int i = 0; i < views.length; i++) out[i] = LauncherApp.I.icons.preview(e, size, i);
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        for (int i = 0; i < views.length; i++) if (out[i] != null) views[i].setImageBitmap(out[i]);
                    }
                });
            }
        });
    }
}
