package app.personal.launcher;

import android.content.Context;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small input sheets. */
public final class Prompts {
    private Prompts() {}

    public interface TextCallback {
        void onText(String s);
    }

    public static EditText field(Context c, Pal pal, String hint, String initial) {
        EditText f = new EditText(c);
        if (Fonts.regular() != null) f.setTypeface(Fonts.regular());
        f.setBackground(Gfx.round(pal.field, Util.dpf(c, Aurora.R_BTN)));
        f.setSingleLine(true);
        f.setHint(hint);
        f.setHintTextColor(pal.text3);
        f.setTextColor(pal.text);
        f.setTextSize(16.5f);
        f.setPadding(Util.dp(c, 16), 0, Util.dp(c, 16), 0);
        f.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        f.setImeOptions(EditorInfo.IME_ACTION_DONE);
        if (initial != null) {
            f.setText(initial);
            f.setSelection(initial.length());
        }
        return f;
    }

    public static void focus(final EditText f) {
        f.post(new Runnable() {
            @Override
            public void run() {
                f.requestFocus();
                InputMethodManager im = (InputMethodManager) f.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
                if (im != null) im.showSoftInput(f, InputMethodManager.SHOW_IMPLICIT);
            }
        });
    }

    public static TextView primaryButton(Context c, Pal pal, String label) {
        TextView b = Ui.text(c, label, 16.5f, pal.onAccent, Ui.semibold());
        b.setGravity(Gravity.CENTER);
        b.setBackground(Gfx.accentPill(c, pal));
        Ui.pressable(b);
        return b;
    }

    /** Quiet text, the Cancel of a sheet or dialog: closes it and changes nothing. */
    static TextView cancel(Context c, Pal pal, final Sheet s) {
        TextView cancel = Ui.text(c, "Cancel", 16f, pal.text2, Ui.medium());
        cancel.setGravity(Gravity.CENTER);
        Rows.dim(cancel);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                s.dismiss();
            }
        });
        return cancel;
    }

    /** A sheet with one text field, the button, and Cancel. */
    public static Sheet text(Context c, String title, String hint, String initial, String button, final TextCallback cb) {
        final Pal pal = HomeActivity.I.panePal;
        final EditText f = field(c, pal, hint, initial);
        f.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        final Sheet s = new Sheet(c, title) {
            @Override
            public void onShown() {
                focus(f);
            }
        };
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, Util.dp(c, Aurora.BTN_DP));
        flp.setMargins(Util.dp(c, Aurora.PAD_DP), Util.dp(c, 4), Util.dp(c, Aurora.PAD_DP), Util.dp(c, 14));
        s.body.addView(f, flp);
        TextView b = primaryButton(c, pal, button);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, Util.dp(c, Aurora.BTN_DP));
        blp.setMargins(Util.dp(c, Aurora.PAD_DP), 0, Util.dp(c, Aurora.PAD_DP), Util.dp(c, 4));
        s.body.addView(b, blp);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, Util.dp(c, 48));
        cl.setMargins(Util.dp(c, Aurora.PAD_DP), 0, Util.dp(c, Aurora.PAD_DP), 0);
        s.body.addView(cancel(c, pal, s), cl);
        final Runnable submit = new Runnable() {
            @Override
            public void run() {
                String t = f.getText().toString().trim();
                s.dismiss();
                cb.onText(t);
            }
        };
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                submit.run();
            }
        });
        f.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent e) {
                submit.run();
                return true;
            }
        });
        return s;
    }

    /**
     * A destructive confirmation: Duskfall puts it in a centred dialog with the consequence spelled
     * out, the action named on its button (muted rose) and Cancel beside it, quiet text.
     */
    public static Sheet confirm(Context c, String title, String message, String button, final Runnable action) {
        Pal pal = HomeActivity.I.panePal;
        final Sheet s = Sheet.centered(c, title);
        if (message != null) {
            TextView m = Ui.text(c, message, 15f, pal.text2, null);
            m.setGravity(Gravity.CENTER);
            m.setLineSpacing(0, 1.15f);
            m.setPadding(Util.dp(c, 26), 0, Util.dp(c, 26), Util.dp(c, 18));
            s.body.addView(m, new LinearLayout.LayoutParams(-1, -2));
        }
        LinearLayout buttons = new LinearLayout(c);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(Util.dp(c, 18), 0, Util.dp(c, 18), Util.dp(c, 6));
        TextView cancel = cancel(c, pal, s);
        buttons.addView(cancel, new LinearLayout.LayoutParams(0, Util.dp(c, Aurora.BTN_DP), 1f));
        TextView b = Ui.text(c, button, 16f, pal.onDanger, Ui.semibold());
        b.setGravity(Gravity.CENTER);
        b.setBackground(Gfx.round(pal.danger, Util.dpf(c, Aurora.R_PILL)));
        Ui.pressable(b);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, Util.dp(c, Aurora.BTN_DP), 1f);
        blp.leftMargin = Util.dp(c, 10);
        buttons.addView(b, blp);
        s.body.addView(buttons, new LinearLayout.LayoutParams(-1, -2));
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                s.dismiss();
                action.run();
            }
        });
        return s;
    }

    public static FrameLayout.LayoutParams fl(int w, int h) {
        return new FrameLayout.LayoutParams(w, h);
    }
}
