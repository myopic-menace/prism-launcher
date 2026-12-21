package app.personal.launcher;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** An open folder: a card over a dimmed Home with the folder's apps in a grid. */
final class FolderView extends FrameLayout {
    private final HomeSurface s;
    final HomeItem folder;
    private final Pal pal;
    private final View scrim;
    private final LinearLayout card;
    private final TextView title;
    private final ScrollView scroll;
    private final LinearLayout holder;
    private final float pivotX, pivotY;
    private boolean closing;

    FolderView(Context c, HomeSurface s, HomeItem folder, float pivotX, float pivotY) {
        super(c);
        this.s = s;
        this.folder = folder;
        this.pal = HomeActivity.I.pal;
        this.pivotX = pivotX;
        this.pivotY = pivotY;
        setClickable(true);

        scrim = new View(c);
        scrim.setBackgroundColor(pal.night ? 0xB805070C : 0x80000000);
        scrim.setClickable(true);
        scrim.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                FolderView.this.s.closeFolder();
            }
        });
        addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        // Duskfall: the raised surface with the sheet's dense fill, as menus and sheets have
        card.setBackground(pal.night ? Aurora.panel(c, Util.dpf(c, Aurora.R_CARD), false)
                : Gfx.stroked(0xF2FFFFFF, pal.cardStroke, Util.dpf(c, 0.8f), Util.dpf(c, Aurora.R_CARD)));
        card.setClickable(true);
        card.setPadding(Util.dp(c, 8), Util.dp(c, 6), Util.dp(c, 8), Util.dp(c, 10));

        title = Ui.text(c, folder.title, 20f, pal.text, Ui.semibold());
        title.setGravity(Gravity.CENTER);
        title.setPadding(Util.dp(c, 12), Util.dp(c, 14), Util.dp(c, 12), Util.dp(c, 8));
        title.setClickable(true);
        describeTitle();
        title.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                rename();
            }
        });
        card.addView(title, new LinearLayout.LayoutParams(-1, -2));

        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        holder = new LinearLayout(c);
        holder.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(holder, new FrameLayout.LayoutParams(-1, -2));
        card.addView(scroll, new LinearLayout.LayoutParams(-1, -2));
        addView(card, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        rebuild();
    }

    private void describeTitle() {
        title.setContentDescription((folder.title == null ? "Folder" : folder.title) + ". Tap to rename");
    }

    private void rename() {
        final Context c = getContext();
        Prompts.text(c, "Rename Folder", "Name", folder.title, "Save", new Prompts.TextCallback() {
            @Override
            public void onText(String t) {
                if (t.length() == 0) return;
                folder.title = t;
                title.setText(t);
                describeTitle();
                s.model.save();
                s.refreshFolderIcon(folder);
            }
        }).show();
    }

    private int cols() {
        return Math.min(4, LauncherApp.I.prefs.homeCols());
    }

    /** Rebuilds the grid from the folder's current contents. */
    void rebuild() {
        Context c = getContext();
        holder.removeAllViews();
        List<AppEntry> apps = new ArrayList<AppEntry>();
        final List<HomeItem> kids = new ArrayList<HomeItem>();
        for (HomeItem k : folder.kids) {
            AppEntry e = LauncherApp.I.apps.find(k.pkg, k.cls, k.serial);
            if (e != null) {
                apps.add(e);
                kids.add(k);
            }
        }
        int cols = cols();
        int cellH = Util.dp(c, LauncherApp.I.prefs.iconSizeDp() + 34);
        Ui.FlowGrid g = new Ui.FlowGrid(c, cols, cellH);
        for (int i = 0; i < apps.size(); i++) {
            final AppEntry e = apps.get(i);
            final HomeItem kid = kids.get(i);
            final AppIconView v = new AppIconView(c);
            v.setShine(true);
            v.bind(e, true);
            v.setLabelStyle(pal.text, false);
            v.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View view) {
                    LauncherApp.I.apps.launch(e, v);
                    s.closeFolder();
                }
            });
            v.setOnLongClickListener(new Ui.LongPress() {
                @Override
                public boolean onLongClick(View view) {
                    Util.longPress(view);
                    List<MenuOverlay.Entry> es = new ArrayList<MenuOverlay.Entry>();
                    es.add(new MenuOverlay.Entry(Glyphs.OPEN, "Move Out of Folder", false, new Runnable() {
                        @Override
                        public void run() {
                            s.model.removeFromFolder(folder, kid);
                            s.syncHome(true);
                        }
                    }));
                    es.addAll(s.appEntries(e, v, true, false));
                    s.showMenu(v, es);
                    return true;
                }
            });
            g.addView(v);
        }
        holder.addView(g, new LinearLayout.LayoutParams(-1, -2));
        // cap the card's height: scroll when the grid is taller than about 60% of the screen
        int rows = (apps.size() + cols - 1) / cols;
        int max = (int) (getResources().getDisplayMetrics().heightPixels * 0.56f);
        android.view.ViewGroup.LayoutParams slp = scroll.getLayoutParams();
        slp.height = Math.min(rows * cellH, max);
        scroll.setLayoutParams(slp);
        FrameLayout.LayoutParams clp = (FrameLayout.LayoutParams) card.getLayoutParams();
        clp.leftMargin = Util.dp(c, 20) + s.insetLeftPx();
        clp.rightMargin = Util.dp(c, 20) + s.insetRightPx();
        card.setLayoutParams(clp);
    }

    void open() {
        scrim.setAlpha(0f);
        scrim.animate().alpha(1f).setDuration(200).start();
        card.setAlpha(0f);
        card.setScaleX(0.4f);
        card.setScaleY(0.4f);
        post(new Runnable() {
            @Override
            public void run() {
                card.setPivotX(pivotX - card.getLeft());
                card.setPivotY(pivotY - card.getTop());
                card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
            }
        });
    }

    /** Follows a back gesture: the card shrinks toward its icon. Negative progress springs it back. */
    void backProgress(float p) {
        if (closing) return;
        card.setPivotX(pivotX - card.getLeft());
        card.setPivotY(pivotY - card.getTop());
        if (p < 0f) {
            card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(220)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
            scrim.animate().alpha(1f).setDuration(220).start();
            return;
        }
        card.animate().cancel();
        scrim.animate().cancel();
        float sc = 1f - 0.12f * p;
        card.setScaleX(sc);
        card.setScaleY(sc);
        scrim.setAlpha(1f - 0.4f * p);
    }

    void close(final Runnable done) {
        if (closing) return;
        closing = true;
        scrim.animate().alpha(0f).setDuration(180).start();
        card.setPivotX(pivotX - card.getLeft());
        card.setPivotY(pivotY - card.getTop());
        card.animate().alpha(0f).scaleX(0.4f).scaleY(0.4f).setDuration(200)
                .setInterpolator(new android.view.animation.AccelerateInterpolator(1.4f))
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        done.run();
                    }
                }).start();
    }

}
