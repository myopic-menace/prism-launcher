package app.personal.launcher;

import android.content.Context;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/* loaded from: classes.dex */
public final class Prompts {

    public interface TextCallback {
        void onText(String str);
    }

    private Prompts() {
    }

    public static Sheet confirm(Context context, String str, String str2, String str3, final Runnable runnable) {
        Pal pal = HomeActivity.I.panePal;
        final Sheet sheet = new Sheet(context, str);
        if (str2 != null) {
            TextView text = Ui.text(context, str2, 14.5f, pal.text2, null);
            text.setGravity(17);
            text.setLineSpacing(0.0f, 1.12f);
            text.setPadding(Util.dp(context, 28.0f), 0, Util.dp(context, 28.0f), Util.dp(context, 12.0f));
            sheet.body.addView(text, new LinearLayout.LayoutParams(-1, -2));
        }
        TextView text2 = Ui.text(context, str3, 16.5f, pal.onDanger, Ui.semibold());
        text2.setGravity(17);
        text2.setBackground(Gfx.pill(context, pal.danger));
        Ui.pressable(text2);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, Util.dp(context, 50.0f));
        layoutParams.setMargins(Util.dp(context, 16.0f), 0, Util.dp(context, 16.0f), Util.dp(context, 8.0f));
        sheet.body.addView(text2, layoutParams);
        text2.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.Prompts.6
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Sheet.this.dismiss();
                runnable.run();
            }
        });
        TextView text3 = Ui.text(context, "Cancel", 16.5f, pal.accent, Ui.medium());
        text3.setGravity(17);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, Util.dp(context, 46.0f));
        layoutParams2.setMargins(Util.dp(context, 16.0f), 0, Util.dp(context, 16.0f), 0);
        sheet.body.addView(text3, layoutParams2);
        Rows.dim(text3);
        text3.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.Prompts.7
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Sheet.this.dismiss();
            }
        });
        return sheet;
    }

    public static EditText field(Context context, Pal pal, String str, String str2) {
        EditText editText = new EditText(context);
        if (Fonts.regular() != null) {
            editText.setTypeface(Fonts.regular());
        }
        editText.setBackground(Gfx.round(pal.field, Util.dpf(context, 14.0f)));
        editText.setSingleLine(true);
        editText.setHint(str);
        editText.setHintTextColor(pal.text3);
        editText.setTextColor(pal.text);
        editText.setTextSize(16.5f);
        editText.setPadding(Util.dp(context, 16.0f), 0, Util.dp(context, 16.0f), 0);
        editText.setInputType(17);
        editText.setImeOptions(6);
        if (str2 != null) {
            editText.setText(str2);
            editText.setSelection(str2.length());
        }
        return editText;
    }

    public static FrameLayout.LayoutParams fl(int i, int i2) {
        return new FrameLayout.LayoutParams(i, i2);
    }

    public static void focus(final EditText editText) {
        editText.post(new Runnable() { // from class: app.personal.launcher.Prompts.1
            @Override // java.lang.Runnable
            public void run() {
                editText.requestFocus();
                InputMethodManager inputMethodManager = (InputMethodManager) editText.getContext().getSystemService("input_method");
                if (inputMethodManager != null) {
                    inputMethodManager.showSoftInput(editText, 1);
                }
            }
        });
    }

    public static TextView primaryButton(Context context, Pal pal, String str) {
        TextView text = Ui.text(context, str, 16.5f, pal.onAccent, Ui.semibold());
        text.setGravity(17);
        text.setBackground(Gfx.accentPill(context, pal));
        Ui.pressable(text);
        return text;
    }

    public static Sheet text(Context context, String str, String str2, String str3, String str4, final TextCallback textCallback) {
        Pal pal = HomeActivity.I.panePal;
        final EditText field = field(context, pal, str2, str3);
        field.setInputType(16385);
        final Sheet sheet = new Sheet(context, str) { // from class: app.personal.launcher.Prompts.2
            @Override // app.personal.launcher.Pane
            public void onShown() {
                Prompts.focus(field);
            }
        };
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, Util.dp(context, 50.0f));
        layoutParams.setMargins(Util.dp(context, 16.0f), Util.dp(context, 4.0f), Util.dp(context, 16.0f), Util.dp(context, 12.0f));
        sheet.body.addView(field, layoutParams);
        TextView primaryButton = primaryButton(context, pal, str4);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, Util.dp(context, 50.0f));
        layoutParams2.setMargins(Util.dp(context, 16.0f), 0, Util.dp(context, 16.0f), Util.dp(context, 8.0f));
        sheet.body.addView(primaryButton, layoutParams2);
        final Runnable runnable = new Runnable() { // from class: app.personal.launcher.Prompts.3
            @Override // java.lang.Runnable
            public void run() {
                String trim = field.getText().toString().trim();
                sheet.dismiss();
                textCallback.onText(trim);
            }
        };
        primaryButton.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.Prompts.4
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                runnable.run();
            }
        });
        field.setOnEditorActionListener(new TextView.OnEditorActionListener() { // from class: app.personal.launcher.Prompts.5
            @Override // android.widget.TextView.OnEditorActionListener
            public boolean onEditorAction(TextView textView, int i, KeyEvent keyEvent) {
                runnable.run();
                return true;
            }
        });
        return sheet;
    }
}
