package app.personal.launcher;

import android.app.Activity;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

/**
 * The quick note box (3.12): a translucent glass box over whatever app is showing, keyboard up,
 * opened from the Quick note tile or the notification. Add, a tap outside, Back, or leaving all
 * save what was typed; an empty box just closes. When Home has more than one note, chips (named
 * notes by name, others by their first line) pick which one it goes to.
 */
public class QuickNoteActivity extends Activity {
    private static final int FIELD_ID = 0x51AB01; // so the typed text survives recreation
    private Pal pal;
    private EditText field;
    private String target;
    private boolean done;
    private final List<TextView> chips = new ArrayList<TextView>();
    private final List<String> chipIds = new ArrayList<String>();

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        pal = Pal.pane(this);
        Window w = getWindow();
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        w.setDecorFitsSystemWindows(false);
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND | WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
        w.setDimAmount(0.42f);
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.setBlurBehindRadius(Util.dp(this, 18));
        w.setAttributes(lp);
        target = saved != null && saved.getString("target") != null ? saved.getString("target") : Notes.target();

        FrameLayout root = new FrameLayout(this);
        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finishNote(); // a tap outside the box saves too
            }
        });
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                Insets i = in.getInsets(WindowInsets.Type.ime() | WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return WindowInsets.CONSUMED;
            }
        });

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setClickable(true); // taps inside don't reach root
        if (pal.disc) {
            box.setBackground(Aurora.panel(this, Util.dpf(this, Aurora.R_CARD), false)); // Duskfall's raised surface over the blurred app behind
        } else {
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(Util.dpf(this, Aurora.R_CARD));
            bg.setColor(Util.withAlpha(pal.surface, 0xF5));
            bg.setStroke(Math.max(1, Util.dp(this, 1)), pal.divider);
            box.setBackground(bg);
        }
        box.setPadding(Util.dp(this, 18), Util.dp(this, 16), Util.dp(this, 18), Util.dp(this, 18));
        if (!pal.disc) box.setElevation(Util.dpf(this, 12)); // the raised surface draws its own shadow

        TextView title = pal.disc ? Aurora.label(this, "Quick note") : Ui.text(this, "Quick note", 13f, pal.text2, Ui.semibold());
        title.setPadding(0, 0, 0, Util.dp(this, 10));
        box.addView(title);

        List<String> notes = Notes.onHome();
        if (notes.size() > 1) {
            if (!notes.contains(target)) target = notes.get(0);
            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (final String id : notes) {
                TextView chip = Ui.text(this, nameOf(id), 13f, pal.text2, Ui.medium());
                chip.setSingleLine(true);
                chip.setPadding(Util.dp(this, 16), Util.dp(this, 7), Util.dp(this, 16), Util.dp(this, 7));
                chip.setMinHeight(Util.dp(this, 44));
                chip.setGravity(Gravity.CENTER_VERTICAL);
                chip.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        target = id;
                        paintChips();
                    }
                });
                LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, -2);
                cl.rightMargin = Util.dp(this, 8);
                row.addView(chip, cl);
                chips.add(chip);
                chipIds.add(id);
            }
            hs.addView(row);
            LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
            hl.bottomMargin = Util.dp(this, 12);
            box.addView(hs, hl);
            paintChips();
        }

        field = new EditText(this);
        field.setId(FIELD_ID);
        field.setBackground(Gfx.round(pal.field, Util.dpf(this, Aurora.R_BTN)));
        field.setTextColor(pal.text);
        field.setHintTextColor(pal.text3);
        field.setHint("Jot something down…");
        field.setTextSize(17f);
        field.setGravity(Gravity.TOP | Gravity.START);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        field.setSingleLine(false);
        field.setMinLines(2);
        field.setMaxLines(6);
        field.setPadding(Util.dp(this, 14), Util.dp(this, 12), Util.dp(this, 14), Util.dp(this, 12));
        box.addView(field, new LinearLayout.LayoutParams(-1, -2));

        TextView add = Prompts.primaryButton(this, pal, "Add");
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finishNote();
            }
        });
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-1, Util.dp(this, Aurora.BTN_DP));
        al.topMargin = Util.dp(this, 14);
        box.addView(add, al);

        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        int m = Util.dp(this, Aurora.PAD_DP), up = Util.dp(this, 14);
        bl.setMargins(m, up, m, up);
        root.addView(box, bl);
        setContentView(root);
        if (pal.disc) Aurora.fonts(root);
        field.requestFocus();
        box.setAlpha(0f);
        box.setTranslationY(Util.dpf(this, 24));
        box.animate().alpha(1f).translationY(0f).setDuration(180).start();
    }

    /** Chip text: the note's name, else its first line without list markers. */
    private static String nameOf(String id) {
        if (Notes.name(id).length() > 0) return Notes.name(id);
        String t = Notes.get(id).trim();
        int nl = t.indexOf('\n');
        if (nl >= 0) t = t.substring(0, nl);
        while (t.length() > 0 && (NoteText.isMarker(t.charAt(0)) || t.charAt(0) == ' ')) t = t.substring(1);
        if (t.length() == 0) return "Empty note";
        return t.length() > 18 ? t.substring(0, 17).trim() + "…" : t;
    }

    private void paintChips() {
        for (int i = 0; i < chips.size(); i++) {
            boolean on = chipIds.get(i).equals(target);
            TextView chip = chips.get(i);
            chip.setBackground(Gfx.round(on ? pal.accent : pal.field, Util.dpf(this, Aurora.R_BTN)));
            chip.setSelected(on);
            chip.setTextColor(on ? pal.onAccent : pal.text2);
        }
    }

    /** Saves what was typed (if anything) to the chosen note and closes. Runs once. */
    private void finishNote() {
        if (done) return;
        done = true;
        String t = field.getText().toString().trim();
        if (t.length() > 0) {
            Notes.add(target, t);
            Notes.flush();
            Toast.makeText(getApplicationContext(), Notes.addedTo(target), Toast.LENGTH_SHORT).show();
            if (NoteBar.on(this)) NoteBar.show(this, t);
        }
        finish();
        overridePendingTransition(0, android.R.anim.fade_out);
    }

    @Override
    public void onBackPressed() {
        finishNote();
    }

    @Override
    protected void onStop() {
        super.onStop();
        // leaving for another app saves too (but not a rotation)
        if (!isChangingConfigurations()) finishNote();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("target", target);
    }
}
