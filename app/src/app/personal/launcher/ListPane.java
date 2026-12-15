package app.personal.launcher;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** A pushed full-screen pane: back button, optional actions, large title and a scrolling body. */
public class ListPane extends Pane {
    protected final LinearLayout column;
    protected final LinearLayout bar;
    protected final ScrollView scroll;
    protected final LinearLayout body;
    protected final TextView largeTitle;
    private final TextView smallTitle;

    public ListPane(Context c, String title) {
        super(c, PUSH);
        if (pal.disc) setBackground(new AuroraSky(c, pal.glow));
        else setBackgroundColor(pal.paneBg);
        column = new LinearLayout(c);
        column.setOrientation(LinearLayout.VERTICAL);
        addView(column, new FrameLayout.LayoutParams(-1, -1));

        bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Util.dp(c, 6), 0, Util.dp(c, 6), 0);
        Ui.IconButton back = new Ui.IconButton(c, Glyphs.BACK, pal.disc ? pal.text : pal.accent, 24f);
        back.setContentDescription("Back");
        back.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
        bar.addView(back, new LinearLayout.LayoutParams(Util.dp(c, 44), Util.dp(c, 48)));
        if (pal.disc) {
            // Aurora: the collapsed title is the app-bar label, small widely spaced capitals
            smallTitle = Ui.text(c, title.toUpperCase(java.util.Locale.ROOT), 12f, pal.text, Fonts.ui(400));
            smallTitle.setLetterSpacing(0.3f);
            smallTitle.setSingleLine(true);
            smallTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        } else {
            smallTitle = Ui.text(c, title, 17f, pal.text, Ui.semibold());
        }
        smallTitle.setAlpha(0f);
        smallTitle.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(smallTitle, new LinearLayout.LayoutParams(0, -1, 1f));
        column.addView(bar, new LinearLayout.LayoutParams(-1, Util.dp(c, 48)));

        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        scroll.setClipToPadding(false);
        body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body, new FrameLayout.LayoutParams(-1, -2));
        column.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        if (pal.disc) {
            // Aurora (Open): a big title in wide capitals, with room around it
            largeTitle = Aurora.title(c, title, 28f);
            largeTitle.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 14), Util.dp(c, Aurora.PAD_DP), Util.dp(c, 14));
        } else {
            largeTitle = Ui.text(c, title, 32f, pal.text, Ui.bold());
            largeTitle.setPadding(Util.dp(c, 20), Util.dp(c, 2), Util.dp(c, 20), Util.dp(c, 8));
        }
        body.addView(largeTitle, new LinearLayout.LayoutParams(-1, -2));

        scroll.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            @Override
            public void onScrollChange(View v, int x, int y, int ox, int oy) {
                float t = Util.clamp((y - largeTitle.getTop() - largeTitle.getHeight() * 0.3f)
                        / Math.max(1f, largeTitle.getHeight() * 0.5f), 0f, 1f);
                smallTitle.setAlpha(t);
                largeTitle.setAlpha(1f - t * 0.6f);
            }
        });
        setVisibility(INVISIBLE);
    }

    public void addAction(View v, int wDp) {
        bar.addView(v, new LinearLayout.LayoutParams(Util.dp(getContext(), wDp), Util.dp(getContext(), 48)));
    }

    /** Adds a block with the standard side margins. */
    protected void addGroup(Rows.Group g) {
        body.addView(g, Rows.groupLp(getContext(), pal));
    }

    @Override
    protected void applyInsets() {
        column.setPadding(insetLeft, insetTop, insetRight, 0);
        scroll.setPadding(0, 0, 0, Math.max(insetBottom, insetIme) + Util.dp(getContext(), 28));
    }
}
