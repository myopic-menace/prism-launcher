package app.personal.launcher;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import app.personal.launcher.Rows;
import app.personal.launcher.Ui;

/* loaded from: classes.dex */
public class ListPane extends Pane {
    protected final LinearLayout bar;
    protected final LinearLayout body;
    protected final LinearLayout column;
    protected final TextView largeTitle;
    protected final ScrollView scroll;
    private final TextView smallTitle;

    public ListPane(Context context, String str) {
        super(context, 0);
        if (this.pal.glow) {
            setBackground(new GlowDrawable(context));
        } else {
            setBackgroundColor(this.pal.paneBg);
        }
        this.column = new LinearLayout(context);
        this.column.setOrientation(1);
        addView(this.column, new FrameLayout.LayoutParams(-1, -1));
        this.bar = new LinearLayout(context);
        this.bar.setOrientation(0);
        this.bar.setGravity(16);
        this.bar.setPadding(Util.dp(context, 6.0f), 0, Util.dp(context, 6.0f), 0);
        Ui.IconButton iconButton = new Ui.IconButton(context, 1, this.pal.accent, 24.0f);
        iconButton.setContentDescription("Back");
        iconButton.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.ListPane.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                ListPane.this.dismiss();
            }
        });
        this.bar.addView(iconButton, new LinearLayout.LayoutParams(Util.dp(context, 44.0f), Util.dp(context, 48.0f)));
        this.smallTitle = Ui.text(context, str, 17.0f, this.pal.text, Ui.semibold());
        this.smallTitle.setAlpha(0.0f);
        this.smallTitle.setGravity(16);
        this.bar.addView(this.smallTitle, new LinearLayout.LayoutParams(0, -1, 1.0f));
        this.column.addView(this.bar, new LinearLayout.LayoutParams(-1, Util.dp(context, 48.0f)));
        this.scroll = new ScrollView(context);
        this.scroll.setVerticalScrollBarEnabled(false);
        this.scroll.setOverScrollMode(0);
        this.scroll.setClipToPadding(false);
        this.body = new LinearLayout(context);
        this.body.setOrientation(1);
        this.scroll.addView(this.body, new FrameLayout.LayoutParams(-1, -2));
        this.column.addView(this.scroll, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        this.largeTitle = Ui.text(context, str, 32.0f, this.pal.text, Ui.bold());
        this.largeTitle.setPadding(Util.dp(context, 20.0f), Util.dp(context, 2.0f), Util.dp(context, 20.0f), Util.dp(context, 8.0f));
        this.body.addView(this.largeTitle, new LinearLayout.LayoutParams(-1, -2));
        this.scroll.setOnScrollChangeListener(new View.OnScrollChangeListener() { // from class: app.personal.launcher.ListPane.2
            @Override // android.view.View.OnScrollChangeListener
            public void onScrollChange(View view, int i, int i2, int i3, int i4) {
                float clamp = Util.clamp(((i2 - ListPane.this.largeTitle.getTop()) - (ListPane.this.largeTitle.getHeight() * 0.3f)) / Math.max(1.0f, ListPane.this.largeTitle.getHeight() * 0.5f), 0.0f, 1.0f);
                ListPane.this.smallTitle.setAlpha(clamp);
                ListPane.this.largeTitle.setAlpha(1.0f - (clamp * 0.6f));
            }
        });
        setVisibility(4);
    }

    public void addAction(View view, int i) {
        this.bar.addView(view, new LinearLayout.LayoutParams(Util.dp(getContext(), i), Util.dp(getContext(), 48.0f)));
    }

    protected void addGroup(Rows.Group group) {
        this.body.addView(group, Rows.groupLp(getContext()));
    }

    @Override // app.personal.launcher.Pane
    protected void applyInsets() {
        this.column.setPadding(this.insetLeft, this.insetTop, this.insetRight, 0);
        this.scroll.setPadding(0, 0, 0, Math.max(this.insetBottom, this.insetIme) + Util.dp(getContext(), 28.0f));
    }
}
