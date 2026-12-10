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
        f.setBackground(Gfx.round(pal.field, Util.dpf(c, 14f)));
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

    /** A sheet with one text field and a button. */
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
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, Util.dp(c, 50));
        flp.setMargins(Util.dp(c, 16), Util.dp(c, 4), Util.dp(c, 16), Util.dp(c, 12));
        s.body.addView(f, flp);
        TextView b = primaryButton(c, pal, button);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, Util.dp(c, 50));
        blp.setMargins(Util.dp(c, 16), 0, Util.dp(c, 16), Util.dp(c, 8));
        s.body.addView(b, blp);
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

    public static Sheet confirm(Context c, String title, String message, String button, final Runnable action) {
        Pal pal = HomeActivity.I.panePal;
        final Sheet s = new Sheet(c, title);
        if (message != null) {
            TextView m = Ui.text(c, message, 14.5f, pal.text2, null);
            m.setGravity(Gravity.CENTER);
            m.setLineSpacing(0, 1.12f);
            m.setPadding(Util.dp(c, 28), 0, Util.dp(c, 28), Util.dp(c, 12));
            s.body.addView(m, new LinearLayout.LayoutParams(-1, -2));
        }
        TextView b = Ui.text(c, button, 16.5f, pal.onDanger, Ui.semibold());
        b.setGravity(Gravity.CENTER);
        b.setBackground(Gfx.pill(c, pal.danger));
        Ui.pressable(b);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, Util.dp(c, 50));
        blp.setMargins(Util.dp(c, 16), 0, Util.dp(c, 16), Util.dp(c, 8));
        s.body.addView(b, blp);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                s.dismiss();
                action.run();
            }
        });
        TextView cancel = Ui.text(c, "Cancel", 16.5f, pal.accent, Ui.medium());
        cancel.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, Util.dp(c, 46));
        clp.setMargins(Util.dp(c, 16), 0, Util.dp(c, 16), 0);
        s.body.addView(cancel, clp);
        Rows.dim(cancel);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                s.dismiss();
            }
        });
        return s;
    }

    public static FrameLayout.LayoutParams fl(int w, int h) {
        return new FrameLayout.LayoutParams(w, h);
    }
}
