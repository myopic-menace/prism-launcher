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
        column.setClipChildren(false); // the header buttons' shadows reach below the bar
        addView(column, new FrameLayout.LayoutParams(-1, -1));

        bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        // the round buttons line up with the title and the cards
        bar.setPadding(Util.dp(c, pal.disc ? Aurora.PAD_DP : 6), 0, Util.dp(c, pal.disc ? Aurora.PAD_DP : 6), 0);
        Ui.IconButton back = new Ui.IconButton(c, Glyphs.BACK, pal.disc ? pal.text : pal.accent, pal.disc ? 20f : 24f);
        if (pal.disc) back.setBackground(Aurora.circle(c)); // Duskfall: icon buttons are round, raised, 48dp
        back.setContentDescription("Back");
        back.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(Util.dp(c, pal.disc ? 48 : 44), Util.dp(c, pal.disc ? 48 : 44));
        blp.rightMargin = Util.dp(c, pal.disc ? 14 : 0);
        bar.addView(back, blp);
        if (pal.disc) {
            // Duskfall: the collapsed title, Jost 500 capitals tracked 0.16em
            smallTitle = Ui.text(c, title.toUpperCase(java.util.Locale.getDefault()), 14.5f, pal.text, Fonts.jost(500));
            smallTitle.setLetterSpacing(0.16f);
            Ui.oneLine(smallTitle);
        } else {
            smallTitle = Ui.text(c, title, 17f, pal.text, Ui.semibold());
        }
        smallTitle.setAlpha(0f);
        smallTitle.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); // the large title says it
        smallTitle.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(smallTitle, new LinearLayout.LayoutParams(0, -1, 1f));
        column.addView(bar, new LinearLayout.LayoutParams(-1, Util.dp(c, pal.disc ? 64 : 48)));

        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        scroll.setClipToPadding(false);
        body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body, new FrameLayout.LayoutParams(-1, -2));
        column.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        if (pal.disc) {
            // Duskfall: the page title, Jost 400 22sp, capitals tracked 0.16em, in the content colour
            largeTitle = Aurora.title(c, title, 22f);
            largeTitle.setPadding(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 10), Util.dp(c, Aurora.PAD_DP), Util.dp(c, 22));
        } else {
            largeTitle = Ui.text(c, title, 32f, pal.text, Ui.bold());
            largeTitle.setPadding(Util.dp(c, 20), Util.dp(c, 2), Util.dp(c, 20), Util.dp(c, 8));
        }
        Rows.heading(largeTitle);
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
        if (pal.disc && v instanceof Ui.IconButton) {
            // Duskfall: header actions are round raised icon buttons, 48dp, 10dp apart
            v.setBackground(Aurora.circle(getContext()));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Util.dp(getContext(), 48), Util.dp(getContext(), 48));
            lp.leftMargin = Util.dp(getContext(), 10);
            bar.addView(v, lp);
            return;
        }
        bar.addView(v, new LinearLayout.LayoutParams(Util.dp(getContext(), wDp), Util.dp(getContext(), 48)));
    }

    /** Adds a block with the standard side margins. */
    protected void addGroup(Rows.Group g) {
        body.addView(g, Rows.groupLp(getContext(), pal));
    }

    /** Adds the small note under the card just added (see {@link Rows#addFooter}). */
    protected void addFooter(String text) {
        Rows.addFooter(body, pal, text);
    }

    @Override
    protected void applyInsets() {
        column.setPadding(insetLeft, insetTop, insetRight, 0);
        scroll.setPadding(0, 0, 0, Math.max(insetBottom, insetIme) + Util.dp(getContext(), 28));
    }

    /** Moonglass: a screen's cards and sections rise in as it opens. */
    @Override
    protected android.view.ViewGroup riseTarget() {
        return pal.disc ? body : null;
    }
}
