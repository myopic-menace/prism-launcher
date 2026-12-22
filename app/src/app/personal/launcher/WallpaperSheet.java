package app.personal.launcher;

import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** "Wallpapers": Prism's four scenes to tap, and a way to any other picture. */
final class WallpaperSheet {
    private WallpaperSheet() {}

    static void show(final HomeActivity act) {
        final Context c = act;
        final Sheet s = new Sheet(c, "Wallpapers");
        LinearLayout row = new LinearLayout(c);
        row.setPadding(Util.dp(c, 14), Util.dp(c, 6), Util.dp(c, 14), Util.dp(c, 10));
        final Thumb[] thumbs = new Thumb[Scenes.NAMES.length];
        for (int i = 0; i < thumbs.length; i++) {
            final int scene = i;
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            thumbs[i] = new Thumb(c);
            col.addView(thumbs[i], new LinearLayout.LayoutParams(-1, -2));
            TextView t = Ui.text(c, Scenes.NAMES[i], 13f, act.pal.text, Fonts.jost(500));
            t.setGravity(Gravity.CENTER_HORIZONTAL);
            t.setPadding(0, Util.dp(c, 6), 0, 0);
            col.addView(t, new LinearLayout.LayoutParams(-1, -2));
            col.setContentDescription(Scenes.NAMES[i]);
            col.setClickable(true);
            Rows.dim(col);
            col.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Util.tick(v);
                    if (pick(act, scene)) mark(thumbs);
                    else s.dismiss();
                }
            });
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        mark(thumbs);
        s.add(row);
        s.row(Glyphs.CLOCK, "Lock screen clock", "Show the Cut Glass time on the lock screen", false, new Runnable() {
            @Override
            public void run() {
                SettingsView.lockClock(act);
            }
        });
        s.row(Glyphs.WALLPAPER, "Another picture", "A photo, or any other wallpaper on your phone", false, new Runnable() {
            @Override
            public void run() {
                act.openWallpaper();
            }
        });
        s.show();
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < thumbs.length; i++) {
                    final Bitmap b = Scenes.still(c, i);
                    final Thumb t = thumbs[i];
                    LauncherApp.I.main.post(new Runnable() {
                        @Override
                        public void run() {
                            t.set(b);
                        }
                    });
                }
            }
        });
    }

    private static void mark(Thumb[] thumbs) {
        for (int i = 0; i < thumbs.length; i++) {
            thumbs[i].on = Scenes.active() && Scenes.current() == i;
            thumbs[i].invalidate();
            ((View) thumbs[i].getParent()).setSelected(thumbs[i].on);
        }
    }

    /**
     * Shows a scene: at once when Prism's wallpaper is already set, otherwise through Android's own
     * confirmation screen, which only has to be passed the first time. True if it changed at once.
     */
    static boolean pick(HomeActivity act, int scene) {
        LauncherApp.I.prefs.setScene(scene);
        if (Scenes.active()) {
            PrismWallpaper.sceneChanged();
            act.wallpaperChanged();
            return true;
        }
        Intent i = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
        i.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(act, PrismWallpaper.class));
        if (i.resolveActivity(act.getPackageManager()) == null) i = new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER);
        act.startSafely(i);
        return false;
    }

    /** One tall picture; the current one has the gradient ring. */
    private static final class Thumb extends View {
        boolean on;
        private final Paint pic = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Bitmap b;

        Thumb(Context c) {
            super(c);
            ring.setStyle(Paint.Style.STROKE);
            pic.setColor(Aurora.SKY_TOP);
        }

        void set(Bitmap still) {
            b = still;
            fit();
        }

        private void fit() {
            if (b == null || getWidth() == 0) return;
            float in = Util.dpf(getContext(), 6f), s = (getWidth() - 2 * in) / b.getWidth();
            BitmapShader sh = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setScale(s, s);
            m.postTranslate(in, in);
            sh.setLocalMatrix(m);
            pic.setColor(0xFF000000);
            pic.setShader(sh);
            invalidate();
        }

        @Override
        protected void onMeasure(int w, int h) {
            int ww = MeasureSpec.getSize(w), in = Util.dp(getContext(), 6);
            setMeasuredDimension(ww, Math.round((ww - 2 * in) * 915f / 412f) + 2 * in);
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            ring.setShader(Aurora.thick(0, w));
            fit();
        }

        @Override
        protected void onDraw(Canvas c) {
            float in = Util.dpf(getContext(), 6f), r = Util.dpf(getContext(), 12f);
            c.drawRoundRect(in, in, getWidth() - in, getHeight() - in, r, r, pic);
            ring.setStrokeWidth(Util.dpf(getContext(), on ? 2.5f : 1f));
            float e = on ? Util.dpf(getContext(), 2f) : in;
            if (on) ring.setShader(Aurora.thick(0, getWidth()));
            else {
                ring.setShader(null);
                ring.setColor(0x33FFFFFF);
            }
            ring.setAlpha(on ? 255 : 0x33);
            c.drawRoundRect(e, e, getWidth() - e, getHeight() - e, r + in - e, r + in - e, ring);
        }
    }
}
