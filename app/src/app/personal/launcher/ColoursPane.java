package app.personal.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Colours & Gradient: presets, the start and end colours, vividness, gradient strength, glow and
 * direction, with a live preview drawn from your own apps.
 */
final class ColoursPane extends ListPane {
    private final Prefs p = LauncherApp.I.prefs;
    private final List<ImageView> previews = new ArrayList<ImageView>();
    private final List<AppEntry> sample = new ArrayList<AppEntry>();
    private View swatch;
    private boolean changed;
    private volatile int previewGen;
    /** One preview at a time, off the shared pools; stale requests skip themselves. */
    private static final java.util.concurrent.ExecutorService PREVIEW = java.util.concurrent.Executors.newSingleThreadExecutor();

    ColoursPane(Context c) {
        super(c, "Colours & Gradient");
        // a few of your own apps for the preview, preferring familiar ones
        String[] like = {"clock", "messag", "camera", "settings", "calendar", "phone", "mail", "photos", "gallery"};
        List<AppEntry> all = LauncherApp.I.apps.visible();
        for (String k : like) {
            for (AppEntry e : all) {
                if (sample.size() < 4 && !sample.contains(e) && e.label.toLowerCase().contains(k)) {
                    sample.add(e);
                    break;
                }
            }
        }
        for (AppEntry e : all) if (sample.size() < 4 && !sample.contains(e)) sample.add(e);
        build();
    }

    private void build() {
        final Context c = getContext();
        // rebuilt after each choice: the rows of looks and presets stay where they were scrolled to
        final int looksX = looksRow == null ? 0 : looksRow.getScrollX(), presetsX = presetsRow == null ? 0 : presetsRow.getScrollX();
        while (body.getChildCount() > 1) body.removeViewAt(1);
        previews.clear();

        // preview
        Rows.Group pv = new Rows.Group(c, pal);
        LinearLayout icons = new LinearLayout(c);
        icons.setOrientation(LinearLayout.HORIZONTAL);
        icons.setGravity(Gravity.CENTER);
        icons.setPadding(Util.dp(c, 8), Util.dp(c, 18), Util.dp(c, 8), Util.dp(c, 10));
        for (int i = 0; i < sample.size(); i++) {
            ImageView iv = new ImageView(c);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Util.dp(c, 60), Util.dp(c, 60));
            lp.leftMargin = Util.dp(c, 8);
            lp.rightMargin = Util.dp(c, 8);
            icons.addView(iv, lp);
            previews.add(iv);
        }
        swatch = new View(c);
        LinearLayout both = new LinearLayout(c); // the icons and the gradient are one preview, with no line between them
        both.setOrientation(LinearLayout.VERTICAL);
        both.addView(icons, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams sw = new LinearLayout.LayoutParams(-1, Util.dp(c, 8));
        sw.setMargins(Util.dp(c, Rows.IN_DP), Util.dp(c, 6), Util.dp(c, Rows.IN_DP), Util.dp(c, 20));
        both.addView(swatch, sw);
        pv.add(both, false);
        addGroup(pv);

        // looks
        body.addView(Rows.sectionHeader(c, pal, "Look"));
        final HorizontalScrollView ls = new HorizontalScrollView(c);
        looksRow = ls;
        ls.setHorizontalScrollBarEnabled(false);
        LinearLayout lrow = new LinearLayout(c);
        lrow.setOrientation(LinearLayout.HORIZONTAL);
        lrow.setPadding(Util.dp(c, Aurora.PAD_DP - 2), 0, Util.dp(c, Aurora.PAD_DP - 2), 0);
        final int[] order = IconStore.LOOK_ORDER;
        final ImageView[] lookViews = new ImageView[order.length];
        for (int i = 0; i < order.length; i++) {
            final int look = order[i];
            boolean sel = p.glassLook() == look;
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            col.setPadding(Util.dp(c, 8), Util.dp(c, 8), Util.dp(c, 8), Util.dp(c, 8));
            if (sel) col.setBackground(Aurora.glass(c, Aurora.R_BTN));
            ImageView iv = new ImageView(c);
            lookViews[i] = iv;
            col.addView(iv, new LinearLayout.LayoutParams(Util.dp(c, 56), Util.dp(c, 56)));
            TextView t = Ui.text(c, IconStore.LOOK_NAMES[look], 12.5f, sel ? pal.text : pal.text2, sel ? Ui.semibold() : null);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
            tl.topMargin = Util.dp(c, 6);
            col.addView(t, tl);
            Ui.pressable(col);
            col.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    Util.tick(v);
                    p.setGlassLook(look);
                    LauncherApp.I.icons.invalidateRenders();
                    touched();
                    build();
                }
            });
            lrow.addView(col);
        }
        ls.addView(lrow);
        body.addView(ls, stripLp(c));
        if (!sample.isEmpty()) {
            final AppEntry first = sample.get(0);
            final int lsz = Util.dp(c, 56);
            PREVIEW.execute(new Runnable() {
                @Override
                public void run() {
                    final Bitmap[] out = new Bitmap[lookViews.length];
                    for (int i = 0; i < out.length; i++) out[i] = LauncherApp.I.icons.preview(first, lsz, -1, order[i]);
                    LauncherApp.I.main.post(new Runnable() {
                        @Override
                        public void run() {
                            for (int i = 0; i < out.length; i++) if (out[i] != null) lookViews[i].setImageBitmap(out[i]);
                        }
                    });
                }
            });
        }

        // presets
        body.addView(Rows.sectionHeader(c, pal, "Presets"));
        final HorizontalScrollView hs = new HorizontalScrollView(c);
        presetsRow = hs;
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(Util.dp(c, Aurora.PAD_DP - 6), 0, Util.dp(c, Aurora.PAD_DP - 6), 0);
        for (final Tint.Preset pr : Tint.PRESETS) {
            row.addView(presetChip(c, pr));
        }
        hs.addView(row);
        body.addView(hs, stripLp(c));
        if (looksX > 0 || presetsX > 0) {
            body.post(new Runnable() {
                @Override
                public void run() {
                    ls.scrollTo(looksX, 0);
                    hs.scrollTo(presetsX, 0);
                }
            });
        }

        // the sliders, each kind folded up under its name
        Rows.Group g = new Rows.Group(c, pal);
        LinearLayout in = inside(c);
        in.addView(hueRow(c, "Start colour", "glyph_hue_a", Tint.hueA()));
        in.addView(hueRow(c, "End colour", "glyph_hue_b", Tint.hueB()));
        in.addView(Rows.sliderRow(c, pal, "Vividness", 0, 100, p.glyphVivid(), "%", setter("glyph_vivid")));
        g.add(Rows.folding(c, pal, 0, "Colours", null, in, open));

        in = inside(c);
        in.addView(Rows.sliderRow(c, pal, "Strength", 0, 100, p.glyphStrength(), "%", setter("glyph_strength")));
        in.addView(Rows.sliderRow(c, pal, "Glow", 0, 100, p.glyphGlow(), "%", setter("glyph_glow")));
        in.addView(Rows.segRow(c, pal, "Direction", new String[]{"Diagonal", "Top–bottom", "Left–right"},
                p.glyphDirection(), new Rows.Choice() {
            @Override
            public void onChoice(int i) {
                p.setGlyph("glyph_dir", i);
                touched();
            }
        }));
        g.add(Rows.folding(c, pal, 0, "Gradient", null, in, open));

        in = inside(c);
        LinearLayout shimmer = Rows.sliderRow(c, pal, "Tilt shimmer", 0, 100, p.shimmer(), "%", homeSetter("shimmer", false));
        Rows.explain(shimmer, shimmer, pal, "Sweeps a band of light across Home as you tilt the phone; it rests when you hold still.");
        in.addView(shimmer);
        LinearLayout floor = Rows.sliderRow(c, pal, "Floor reflection", 0, 100, p.reflection(), "%", homeSetter("reflection", false));
        Rows.explain(floor, floor, pal, "A faint reflection under Home and dock icons.");
        in.addView(floor);
        in.addView(Rows.lineSwitch(c, pal, 0, "Category hues", "Each kind of app takes its own part of the gradient.",
                p.categoryHues(), new Ui.IosSwitch.Listener() {
                    @Override
                    public void onChanged(boolean on) {
                        p.putBool("category_hues", on);
                        LauncherApp.I.icons.invalidateRenders();
                        touched();
                    }
                }));
        g.add(Rows.folding(c, pal, 0, "Shine", null, in, open));

        in = inside(c);
        in.addView(Rows.segRow(c, pal, "Style", new String[]{"Match", "Classic", "Hidden", "Panel", "Outline"},
                p.dockStyle(), new Rows.Choice() {
            @Override
            public void onChoice(int i) {
                p.putInt("dock_style", i);
                if (HomeActivity.I.surface != null) HomeActivity.I.surface.applyDock();
            }
        }));
        in.addView(Rows.sliderRow(c, pal, "Strength", 0, 100, p.dockStrength(), "%", homeSetter("dock_strength", true)));
        g.add(Rows.folding(c, pal, 0, "Dock", null, in, open));

        LinearLayout reset = Rows.row(c, pal, 0, "Reset to theme colours", null, false);
        reset.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.tick(v);
                p.resetGlyphColours();
                touched();
                build();
            }
        });
        g.add(reset);
        addGroup(g);
        refreshPreview();
    }

    /** The open folds, kept as the page is built again after a choice. */
    private final java.util.Set<String> open = new java.util.HashSet<String>();

    private static LinearLayout inside(Context c) {
        LinearLayout in = new LinearLayout(c);
        in.setOrientation(LinearLayout.VERTICAL);
        in.setPadding(0, 0, 0, Util.dp(c, 8));
        return in;
    }

    private HorizontalScrollView looksRow, presetsRow;

    /** The scrolling rows of looks and presets keep the same gap below them as the cards do. */
    private static LinearLayout.LayoutParams stripLp(Context c) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Util.dp(c, Aurora.GAP_DP);
        return lp;
    }

    private View presetChip(final Context c, final Tint.Preset pr) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(Util.dp(c, 6), Util.dp(c, 4), Util.dp(c, 6), Util.dp(c, 4));
        boolean sel = p.glyphHueA() == pr.hueA && p.glyphHueB() == pr.hueB && p.glyphVivid() == pr.vivid;
        View dot = new View(c);
        float a = pr.hueA >= 0 ? pr.hueA : Tint.hueA();
        float b = pr.hueB >= 0 ? pr.hueB : (a + 50f) % 360f;
        if (pr.hueA == Tint.WALLPAPER) {
            float[] w = Tint.wallpaperHues();
            if (w != null) {
                a = w[0];
                b = w[1];
            }
        }
        float sat = pr.vivid == 0 || (pr.hueA < 0 && Tint.greyTheme()) ? 0.03f : 0.10f + 0.80f * pr.vivid / 100f;
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{Color.HSVToColor(new float[]{a, sat, 1f}), Color.HSVToColor(new float[]{b, sat, 1f})});
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        if (sel) g.setStroke(Util.dp(c, 2), pal.text);
        dot.setBackground(g);
        col.addView(dot, new LinearLayout.LayoutParams(Util.dp(c, 46), Util.dp(c, 46)));
        TextView t = Ui.text(c, pr.name, 12.5f, sel ? pal.text : pal.text2, sel ? Ui.semibold() : null);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.topMargin = Util.dp(c, 6);
        col.addView(t, tl);
        Ui.pressable(col);
        col.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.tick(v);
                p.setGlyph("glyph_hue_a", pr.hueA);
                p.setGlyph("glyph_hue_b", pr.hueB);
                p.setGlyph("glyph_vivid", pr.vivid);
                touched();
                build();
            }
        });
        return col;
    }

    /** A slider for a Home effect: saved as it moves; the dock is rebuilt, or Home redrawn. */
    private Rows.Slider.Listener homeSetter(final String key, final boolean dock) {
        return new Rows.Slider.Listener() {
            @Override
            public void onValue(int v, boolean user) {
                if (!user) return;
                p.putInt(key, v);
                HomeSurface s = HomeActivity.I.surface;
                if (s == null) return;
                if (dock) s.applyDock();
                else s.invalidateIcons();
            }

            @Override
            public void onStop(int v) {
                HomeSurface s = HomeActivity.I.surface;
                // shimmer turning on or off changes which icons follow the tilt
                if (s != null && !dock) s.refreshIconWatch();
            }
        };
    }

    private Rows.Slider.Listener setter(final String key) {
        return new Rows.Slider.Listener() {
            @Override
            public void onValue(int v, boolean user) {
                if (!user) return;
                p.setGlyph(key, v);
                touched();
            }

            @Override
            public void onStop(int v) {
            }
        };
    }

    private View hueRow(Context c, String title, final String key, float hue) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(Util.dp(c, Rows.IN_DP), Util.dp(c, 14), Util.dp(c, Rows.IN_DP), Util.dp(c, 6));
        r.addView(Ui.text(c, title, 15f, pal.text, Fonts.jost(400)));
        HueBar bar = new HueBar(c, hue, new HueBar.Listener() {
            @Override
            public void onHue(int h) {
                // choosing a start colour by hand also pins the end, so it no longer follows the theme
                if (key.equals("glyph_hue_a") && p.glyphHueB() < 0) p.setGlyph("glyph_hue_b", Math.round(Tint.hueB()));
                p.setGlyph(key, h);
                touched();
            }
        });
        bar.name = title;
        r.addView(bar, Rows.trackLp(c, 44));
        return r;
    }

    private void touched() {
        changed = true;
        refreshPreview();
    }

    /** Redraws the preview icons off the main thread; only the latest request is shown. */
    private void refreshPreview() {
        final Context c = getContext();
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Tint.start(), Tint.end()});
        g.setCornerRadius(Util.dpf(c, 100f));
        swatch.setBackground(g);
        final int gen = ++previewGen;
        final int size = Util.dp(c, 60);
        final List<AppEntry> apps = new ArrayList<AppEntry>(sample);
        PREVIEW.execute(new Runnable() {
            @Override
            public void run() {
                if (gen != previewGen) return;
                final List<Bitmap> out = new ArrayList<Bitmap>();
                for (AppEntry e : apps) {
                    if (gen != previewGen) return;
                    out.add(LauncherApp.I.icons.preview(e, size));
                }
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (gen != previewGen) return;
                        for (int i = 0; i < out.size() && i < previews.size(); i++) previews.get(i).setImageBitmap(out.get(i));
                    }
                });
            }
        });
    }

    @Override
    public void onHidden() {
        super.onHidden();
        if (!changed) return;
        // icons now; backgrounds and controls when Settings closes (Home is rebuilt then)
        Tint.pendingRefresh = true;
        // (Home is rebuilt when Settings closes, which redraws every icon once)
    }

    /** A rainbow track with a thumb: picks a hue. */
    static final class HueBar extends Rows.Adjustable {
        interface Listener {
            void onHue(int hue);
        }

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private final Listener listener;
        private float hue;
        private Shader rainbow;
        private int shaderW = -1;
        private float startHue;
        String name;

        HueBar(Context c, float hue, Listener l) {
            super(c);
            this.hue = hue;
            listener = l;
        }

        private float pad() {
            return Util.dpf(getContext(), 14f);
        }

        @Override
        protected void onDraw(Canvas c) {
            float pad = pad(), cy = getHeight() / 2f, th = Util.dpf(getContext(), 10f);
            float x0 = pad, x1 = getWidth() - pad;
            if (rainbow == null || shaderW != getWidth()) {
                shaderW = getWidth();
                int[] cols = new int[13];
                for (int i = 0; i < cols.length; i++) cols[i] = Color.HSVToColor(new float[]{i * 30f % 360f, 0.6f, 1f});
                rainbow = new LinearGradient(x0, 0, x1, 0, cols, null, Shader.TileMode.CLAMP);
            }
            paint.setShader(rainbow);
            rf.set(x0, cy - th / 2, x1, cy + th / 2);
            c.drawRoundRect(rf, th / 2, th / 2, paint);
            paint.setShader(null);
            float x = x0 + (x1 - x0) * (hue / 360f);
            float r = Util.dpf(getContext(), 12f);
            paint.setColor(0x40000000);
            c.drawCircle(x, cy + Util.dpf(getContext(), 1.2f), r + 1, paint);
            paint.setColor(0xFFFFFFFF);
            c.drawCircle(x, cy, r, paint);
            paint.setColor(Color.HSVToColor(new float[]{hue, 0.6f, 1f}));
            c.drawCircle(x, cy, r - Util.dpf(getContext(), 3f), paint);
        }

        private void put(int h) {
            if (h == Math.round(hue)) return;
            hue = h;
            invalidate();
            listener.onHue(h);
        }

        private static final String[] HUES = {"Red", "Orange", "Yellow", "Lime", "Green", "Mint", "Cyan", "Azure", "Blue",
            "Violet", "Magenta", "Pink"};

        @Override
        CharSequence spokenName() {
            return name;
        }

        @Override
        CharSequence spokenValue() {
            return HUES[Math.round(hue / 30f) % 12];
        }

        @Override
        boolean step(int dir) {
            int h = Util.clampi(Math.round(hue) + dir * 15, 0, 359);
            if (h == Math.round(hue)) return false;
            put(h);
            return true;
        }

        private final Rows.SlideTouch touch = new Rows.SlideTouch(this) {
            @Override
            void start() {
                startHue = hue;
            }

            @Override
            void at(float x) {
                float pad = pad();
                put(Math.round(Util.clamp((x - pad) / Math.max(1f, getWidth() - 2 * pad), 0f, 1f) * 359f));
            }

            @Override
            void done(boolean cancelled) {
                if (cancelled) put(Math.round(startHue));
            }
        };

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            return touch.on(e);
        }
    }
}
