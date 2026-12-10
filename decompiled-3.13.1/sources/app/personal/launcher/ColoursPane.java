package app.personal.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.view.MotionEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.personal.launcher.Rows;
import app.personal.launcher.Tint;
import app.personal.launcher.Ui;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/* loaded from: classes.dex */
final class ColoursPane extends ListPane {
    private static final ExecutorService PREVIEW = Executors.newSingleThreadExecutor();
    private boolean changed;
    private final Prefs p;
    private volatile int previewGen;
    private final List<ImageView> previews;
    private final List<AppEntry> sample;
    private View swatch;

    static final class HueBar extends View {
        private float hue;
        private final Listener listener;
        private final Paint paint;
        private Shader rainbow;
        private final RectF rf;
        private int shaderW;

        interface Listener {
            void onHue(int i);
        }

        HueBar(Context context, float f, Listener listener) {
            super(context);
            this.paint = new Paint(1);
            this.rf = new RectF();
            this.shaderW = -1;
            this.hue = f;
            this.listener = listener;
        }

        private float pad() {
            return Util.dpf(getContext(), 14.0f);
        }

        @Override // android.view.View
        protected void onDraw(Canvas canvas) {
            float pad = pad();
            float height = getHeight() / 2.0f;
            float dpf = Util.dpf(getContext(), 10.0f);
            float width = getWidth() - pad;
            if (this.rainbow == null || this.shaderW != getWidth()) {
                this.shaderW = getWidth();
                int[] iArr = new int[13];
                for (int i = 0; i < iArr.length; i++) {
                    iArr[i] = Color.HSVToColor(new float[]{(i * 30.0f) % 360.0f, 0.6f, 1.0f});
                }
                this.rainbow = new LinearGradient(pad, 0.0f, width, 0.0f, iArr, (float[]) null, Shader.TileMode.CLAMP);
            }
            this.paint.setShader(this.rainbow);
            this.rf.set(pad, height - (dpf / 2.0f), width, (dpf / 2.0f) + height);
            canvas.drawRoundRect(this.rf, dpf / 2.0f, dpf / 2.0f, this.paint);
            this.paint.setShader(null);
            float f = ((width - pad) * (this.hue / 360.0f)) + pad;
            float dpf2 = Util.dpf(getContext(), 12.0f);
            this.paint.setColor(1073741824);
            canvas.drawCircle(f, Util.dpf(getContext(), 1.2f) + height, dpf2 + 1.0f, this.paint);
            this.paint.setColor(-1);
            canvas.drawCircle(f, height, dpf2, this.paint);
            this.paint.setColor(Color.HSVToColor(new float[]{this.hue, 0.6f, 1.0f}));
            canvas.drawCircle(f, height, dpf2 - Util.dpf(getContext(), 3.0f), this.paint);
        }

        @Override // android.view.View
        public boolean onTouchEvent(MotionEvent motionEvent) {
            int actionMasked = motionEvent.getActionMasked();
            if (actionMasked == 0) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            if (actionMasked == 0 || actionMasked == 2 || actionMasked == 1) {
                float pad = pad();
                int round = Math.round(Util.clamp((motionEvent.getX() - pad) / Math.max(1.0f, getWidth() - (pad * 2.0f)), 0.0f, 1.0f) * 359.0f);
                if (round != Math.round(this.hue)) {
                    this.hue = round;
                    invalidate();
                    this.listener.onHue(round);
                }
            }
            return true;
        }
    }

    ColoursPane(Context context) {
        super(context, "Colours & Gradient");
        this.p = LauncherApp.I.prefs;
        this.previews = new ArrayList();
        this.sample = new ArrayList();
        List<AppEntry> visible = LauncherApp.I.apps.visible();
        for (String str : new String[]{"clock", "messag", "camera", "settings", "calendar", "phone", "mail", "photos", "gallery"}) {
            Iterator<AppEntry> it = visible.iterator();
            while (true) {
                if (it.hasNext()) {
                    AppEntry next = it.next();
                    if (this.sample.size() < 4 && !this.sample.contains(next) && next.label.toLowerCase().contains(str)) {
                        this.sample.add(next);
                        break;
                    }
                }
            }
        }
        for (AppEntry appEntry : visible) {
            if (this.sample.size() < 4 && !this.sample.contains(appEntry)) {
                this.sample.add(appEntry);
            }
        }
        build();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void build() {
        Context context = getContext();
        while (this.body.getChildCount() > 1) {
            this.body.removeViewAt(1);
        }
        this.previews.clear();
        Rows.Group group = new Rows.Group(context, this.pal);
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(17);
        linearLayout.setPadding(Util.dp(context, 8.0f), Util.dp(context, 16.0f), Util.dp(context, 8.0f), Util.dp(context, 10.0f));
        for (int i = 0; i < this.sample.size(); i++) {
            ImageView imageView = new ImageView(context);
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(Util.dp(context, 60.0f), Util.dp(context, 60.0f));
            layoutParams.leftMargin = Util.dp(context, 8.0f);
            layoutParams.rightMargin = Util.dp(context, 8.0f);
            linearLayout.addView(imageView, layoutParams);
            this.previews.add(imageView);
        }
        group.add(linearLayout, false);
        this.swatch = new View(context);
        LinearLayout linearLayout2 = new LinearLayout(context);
        linearLayout2.setPadding(Util.dp(context, 24.0f), 0, Util.dp(context, 24.0f), Util.dp(context, 16.0f));
        linearLayout2.addView(this.swatch, new LinearLayout.LayoutParams(-1, Util.dp(context, 10.0f)));
        group.add(linearLayout2, false);
        addGroup(group);
        if (!this.p.glassTint()) {
            this.body.addView(Rows.footer(context, this.pal, "These colours apply to the Glass icon style with Tinted glyphs on. Buttons, chips and backgrounds use them too."));
        }
        this.body.addView(Rows.sectionHeader(context, this.pal, "Look"));
        HorizontalScrollView horizontalScrollView = new HorizontalScrollView(context);
        horizontalScrollView.setHorizontalScrollBarEnabled(false);
        LinearLayout linearLayout3 = new LinearLayout(context);
        linearLayout3.setOrientation(0);
        linearLayout3.setPadding(Util.dp(context, 12.0f), Util.dp(context, 4.0f), Util.dp(context, 12.0f), Util.dp(context, 4.0f));
        final ImageView[] imageViewArr = new ImageView[IconStore.LOOK_NAMES.length];
        final int i2 = 0;
        while (i2 < IconStore.LOOK_NAMES.length) {
            boolean z = this.p.glassLook() == i2;
            LinearLayout linearLayout4 = new LinearLayout(context);
            linearLayout4.setOrientation(1);
            linearLayout4.setGravity(1);
            linearLayout4.setPadding(Util.dp(context, 8.0f), Util.dp(context, 8.0f), Util.dp(context, 8.0f), Util.dp(context, 8.0f));
            if (z) {
                linearLayout4.setBackground(Gfx.round(this.pal.accentSoft, Util.dpf(context, 16.0f)));
            }
            ImageView imageView2 = new ImageView(context);
            imageViewArr[i2] = imageView2;
            linearLayout4.addView(imageView2, new LinearLayout.LayoutParams(Util.dp(context, 56.0f), Util.dp(context, 56.0f)));
            TextView text = Ui.text(context, IconStore.LOOK_NAMES[i2], 12.5f, z ? this.pal.text : this.pal.text2, z ? Ui.semibold() : null);
            LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-2, -2);
            layoutParams2.topMargin = Util.dp(context, 6.0f);
            linearLayout4.addView(text, layoutParams2);
            Ui.pressable(linearLayout4);
            linearLayout4.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.ColoursPane.1
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    Util.tick(view);
                    ColoursPane.this.p.setGlassLook(i2);
                    LauncherApp.I.icons.invalidateRenders();
                    ColoursPane.this.touched();
                    ColoursPane.this.build();
                }
            });
            linearLayout3.addView(linearLayout4);
            i2++;
        }
        horizontalScrollView.addView(linearLayout3);
        this.body.addView(horizontalScrollView, new LinearLayout.LayoutParams(-1, -2));
        if (!this.sample.isEmpty()) {
            final AppEntry appEntry = this.sample.get(0);
            final int dp = Util.dp(context, 56.0f);
            PREVIEW.execute(new Runnable() { // from class: app.personal.launcher.ColoursPane.2
                @Override // java.lang.Runnable
                public void run() {
                    final Bitmap[] bitmapArr = new Bitmap[imageViewArr.length];
                    for (int i3 = 0; i3 < bitmapArr.length; i3++) {
                        bitmapArr[i3] = LauncherApp.I.icons.preview(appEntry, dp, -1, i3);
                    }
                    LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.ColoursPane.2.1
                        @Override // java.lang.Runnable
                        public void run() {
                            for (int i4 = 0; i4 < bitmapArr.length; i4++) {
                                if (bitmapArr[i4] != null) {
                                    imageViewArr[i4].setImageBitmap(bitmapArr[i4]);
                                }
                            }
                        }
                    });
                }
            });
        }
        this.body.addView(Rows.sectionHeader(context, this.pal, "Presets"));
        HorizontalScrollView horizontalScrollView2 = new HorizontalScrollView(context);
        horizontalScrollView2.setHorizontalScrollBarEnabled(false);
        LinearLayout linearLayout5 = new LinearLayout(context);
        linearLayout5.setOrientation(0);
        linearLayout5.setPadding(Util.dp(context, 12.0f), Util.dp(context, 4.0f), Util.dp(context, 12.0f), Util.dp(context, 4.0f));
        for (Tint.Preset preset : Tint.PRESETS) {
            linearLayout5.addView(presetChip(context, preset));
        }
        horizontalScrollView2.addView(linearLayout5);
        this.body.addView(horizontalScrollView2, new LinearLayout.LayoutParams(-1, -2));
        this.body.addView(Rows.sectionHeader(context, this.pal, "Colours"));
        Rows.Group group2 = new Rows.Group(context, this.pal);
        group2.add(hueRow(context, "Start colour", "glyph_hue_a", Tint.hueA()), false);
        group2.add(hueRow(context, "End colour", "glyph_hue_b", Tint.hueB()), false);
        group2.add(Rows.sliderRow(context, this.pal, "Vividness", 0, 100, this.p.glyphVivid(), "%", setter("glyph_vivid")), false);
        addGroup(group2);
        this.body.addView(Rows.sectionHeader(context, this.pal, "Gradient"));
        Rows.Group group3 = new Rows.Group(context, this.pal);
        group3.add(Rows.sliderRow(context, this.pal, "Strength", 0, 100, this.p.glyphStrength(), "%", setter("glyph_strength")), false);
        group3.add(Rows.sliderRow(context, this.pal, "Glow", 0, 100, this.p.glyphGlow(), "%", setter("glyph_glow")), false);
        LinearLayout linearLayout6 = new LinearLayout(context);
        linearLayout6.setOrientation(1);
        linearLayout6.setPadding(Util.dp(context, 16.0f), Util.dp(context, 12.0f), Util.dp(context, 16.0f), Util.dp(context, 12.0f));
        linearLayout6.addView(Ui.text(context, "Direction", 16.0f, this.pal.text, Ui.medium()));
        Rows.Segmented segmented = new Rows.Segmented(context, this.pal, new String[]{"Diagonal", "Top–bottom", "Left–right"}, this.p.glyphDirection(), new Rows.Choice() { // from class: app.personal.launcher.ColoursPane.3
            @Override // app.personal.launcher.Rows.Choice
            public void onChoice(int i3) {
                ColoursPane.this.p.setGlyph("glyph_dir", i3);
                ColoursPane.this.touched();
            }
        });
        LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(-1, Util.dp(context, 34.0f));
        layoutParams3.topMargin = Util.dp(context, 10.0f);
        linearLayout6.addView(segmented, layoutParams3);
        group3.add(linearLayout6, false);
        addGroup(group3);
        if (!this.p.glassGradient()) {
            this.body.addView(Rows.footer(context, this.pal, "Gradient glyphs is off in Icons, so glyphs use the start colour alone."));
        }
        this.body.addView(Rows.sectionHeader(context, this.pal, "Shine"));
        Rows.Group group4 = new Rows.Group(context, this.pal);
        group4.add(Rows.sliderRow(context, this.pal, "Tilt shimmer", 0, 100, this.p.shimmer(), "%", homeSetter("shimmer", false)), false);
        group4.add(Rows.sliderRow(context, this.pal, "Floor reflection", 0, 100, this.p.reflection(), "%", homeSetter("reflection", false)), false);
        group4.add(new Rows.SwitchRow(context, this.pal, 13, "Category hues", "Each kind of app takes its own part of the gradient", this.p.categoryHues(), new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.ColoursPane.4
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z2) {
                ColoursPane.this.p.putBool("category_hues", z2);
                LauncherApp.I.icons.invalidateRenders();
                ColoursPane.this.touched();
            }
        }));
        addGroup(group4);
        this.body.addView(Rows.footer(context, this.pal, "Shimmer sweeps a band of light across Home as you tilt the phone; it rests when you hold still. Reflections sit under Home and dock icons."));
        this.body.addView(Rows.sectionHeader(context, this.pal, "Dock"));
        Rows.Group group5 = new Rows.Group(context, this.pal);
        LinearLayout linearLayout7 = new LinearLayout(context);
        linearLayout7.setOrientation(1);
        linearLayout7.setPadding(Util.dp(context, 16.0f), Util.dp(context, 12.0f), Util.dp(context, 16.0f), Util.dp(context, 12.0f));
        linearLayout7.addView(Ui.text(context, "Style", 16.0f, this.pal.text, Ui.medium()));
        Rows.Segmented segmented2 = new Rows.Segmented(context, this.pal, new String[]{"Match look", "Classic", "Hidden"}, this.p.dockStyle(), new Rows.Choice() { // from class: app.personal.launcher.ColoursPane.5
            @Override // app.personal.launcher.Rows.Choice
            public void onChoice(int i3) {
                ColoursPane.this.p.putInt("dock_style", i3);
                if (HomeActivity.I.surface != null) {
                    HomeActivity.I.surface.applyDock();
                }
            }
        });
        LinearLayout.LayoutParams layoutParams4 = new LinearLayout.LayoutParams(-1, Util.dp(context, 34.0f));
        layoutParams4.topMargin = Util.dp(context, 10.0f);
        linearLayout7.addView(segmented2, layoutParams4);
        group5.add(linearLayout7, false);
        group5.add(Rows.sliderRow(context, this.pal, "Strength", 0, 100, this.p.dockStrength(), "%", homeSetter("dock_strength", true)), false);
        addGroup(group5);
        Rows.Group group6 = new Rows.Group(context, this.pal);
        LinearLayout row = Rows.row(context, this.pal, 3, "Reset to theme colours", null, false);
        row.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.ColoursPane.6
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Util.tick(view);
                ColoursPane.this.p.resetGlyphColours();
                ColoursPane.this.touched();
                ColoursPane.this.build();
            }
        });
        group6.add(row);
        addGroup(group6);
        this.body.addView(Rows.pad(context, 40));
        refreshPreview();
    }

    private Rows.Slider.Listener homeSetter(final String str, final boolean z) {
        return new Rows.Slider.Listener() { // from class: app.personal.launcher.ColoursPane.8
            @Override // app.personal.launcher.Rows.Slider.Listener
            public void onStop(int i) {
                HomeSurface homeSurface = HomeActivity.I.surface;
                if (homeSurface == null || z) {
                    return;
                }
                homeSurface.refreshIconWatch();
            }

            @Override // app.personal.launcher.Rows.Slider.Listener
            public void onValue(int i, boolean z2) {
                if (z2) {
                    ColoursPane.this.p.putInt(str, i);
                    HomeSurface homeSurface = HomeActivity.I.surface;
                    if (homeSurface != null) {
                        if (z) {
                            homeSurface.applyDock();
                        } else {
                            homeSurface.invalidateIcons();
                        }
                    }
                }
            }
        };
    }

    private View hueRow(Context context, String str, final String str2, float f) {
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(Util.dp(context, 16.0f), Util.dp(context, 12.0f), Util.dp(context, 16.0f), Util.dp(context, 8.0f));
        linearLayout.addView(Ui.text(context, str, 16.0f, this.pal.text, Ui.medium()));
        HueBar hueBar = new HueBar(context, f, new HueBar.Listener() { // from class: app.personal.launcher.ColoursPane.10
            @Override // app.personal.launcher.ColoursPane.HueBar.Listener
            public void onHue(int i) {
                if (str2.equals("glyph_hue_a") && ColoursPane.this.p.glyphHueB() < 0) {
                    ColoursPane.this.p.setGlyph("glyph_hue_b", Math.round(Tint.hueB()));
                }
                ColoursPane.this.p.setGlyph(str2, i);
                ColoursPane.this.touched();
            }
        });
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, Util.dp(context, 36.0f));
        layoutParams.topMargin = Util.dp(context, 8.0f);
        linearLayout.addView(hueBar, layoutParams);
        return linearLayout;
    }

    private View presetChip(Context context, final Tint.Preset preset) {
        float[] wallpaperHues;
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(1);
        linearLayout.setGravity(1);
        linearLayout.setPadding(Util.dp(context, 6.0f), Util.dp(context, 4.0f), Util.dp(context, 6.0f), Util.dp(context, 4.0f));
        boolean z = this.p.glyphHueA() == preset.hueA && this.p.glyphHueB() == preset.hueB && this.p.glyphVivid() == preset.vivid;
        View view = new View(context);
        float hueA = preset.hueA >= 0 ? preset.hueA : Tint.hueA();
        float f = preset.hueB >= 0 ? preset.hueB : (50.0f + hueA) % 360.0f;
        if (preset.hueA == -2 && (wallpaperHues = Tint.wallpaperHues()) != null) {
            hueA = wallpaperHues[0];
            f = wallpaperHues[1];
        }
        float f2 = (preset.vivid == 0 || (preset.hueA < 0 && Tint.greyTheme())) ? 0.03f : 0.1f + ((0.8f * preset.vivid) / 100.0f);
        GradientDrawable gradientDrawable = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Color.HSVToColor(new float[]{hueA, f2, 1.0f}), Color.HSVToColor(new float[]{f, f2, 1.0f})});
        gradientDrawable.setShape(1);
        if (z) {
            gradientDrawable.setStroke(Util.dp(context, 2.0f), this.pal.text);
        }
        view.setBackground(gradientDrawable);
        linearLayout.addView(view, new LinearLayout.LayoutParams(Util.dp(context, 46.0f), Util.dp(context, 46.0f)));
        TextView text = Ui.text(context, preset.name, 12.5f, z ? this.pal.text : this.pal.text2, z ? Ui.semibold() : null);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.topMargin = Util.dp(context, 6.0f);
        linearLayout.addView(text, layoutParams);
        Ui.pressable(linearLayout);
        linearLayout.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.ColoursPane.7
            @Override // android.view.View.OnClickListener
            public void onClick(View view2) {
                Util.tick(view2);
                ColoursPane.this.p.setGlyph("glyph_hue_a", preset.hueA);
                ColoursPane.this.p.setGlyph("glyph_hue_b", preset.hueB);
                ColoursPane.this.p.setGlyph("glyph_vivid", preset.vivid);
                ColoursPane.this.touched();
                ColoursPane.this.build();
            }
        });
        return linearLayout;
    }

    private void refreshPreview() {
        Context context = getContext();
        GradientDrawable.Orientation orientation = GradientDrawable.Orientation.LEFT_RIGHT;
        int[] iArr = new int[2];
        iArr[0] = Tint.start();
        iArr[1] = this.p.glassGradient() ? Tint.end() : Tint.start();
        GradientDrawable gradientDrawable = new GradientDrawable(orientation, iArr);
        gradientDrawable.setCornerRadius(Util.dpf(context, 100.0f));
        this.swatch.setBackground(gradientDrawable);
        final int i = this.previewGen + 1;
        this.previewGen = i;
        final int dp = Util.dp(context, 60.0f);
        final ArrayList arrayList = new ArrayList(this.sample);
        PREVIEW.execute(new Runnable() { // from class: app.personal.launcher.ColoursPane.11
            @Override // java.lang.Runnable
            public void run() {
                if (i != ColoursPane.this.previewGen) {
                    return;
                }
                final ArrayList arrayList2 = new ArrayList();
                for (AppEntry appEntry : arrayList) {
                    if (i != ColoursPane.this.previewGen) {
                        return;
                    } else {
                        arrayList2.add(LauncherApp.I.icons.preview(appEntry, dp));
                    }
                }
                LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.ColoursPane.11.1
                    @Override // java.lang.Runnable
                    public void run() {
                        if (i != ColoursPane.this.previewGen) {
                            return;
                        }
                        int i2 = 0;
                        while (true) {
                            int i3 = i2;
                            if (i3 >= arrayList2.size() || i3 >= ColoursPane.this.previews.size()) {
                                return;
                            }
                            ((ImageView) ColoursPane.this.previews.get(i3)).setImageBitmap((Bitmap) arrayList2.get(i3));
                            i2 = i3 + 1;
                        }
                    }
                });
            }
        });
    }

    private Rows.Slider.Listener setter(final String str) {
        return new Rows.Slider.Listener() { // from class: app.personal.launcher.ColoursPane.9
            @Override // app.personal.launcher.Rows.Slider.Listener
            public void onStop(int i) {
            }

            @Override // app.personal.launcher.Rows.Slider.Listener
            public void onValue(int i, boolean z) {
                if (z) {
                    ColoursPane.this.p.setGlyph(str, i);
                    ColoursPane.this.touched();
                }
            }
        };
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void touched() {
        this.changed = true;
        refreshPreview();
    }

    @Override // app.personal.launcher.Pane
    public void onHidden() {
        super.onHidden();
        if (this.changed) {
            Tint.pendingRefresh = true;
        }
    }
}
