package app.personal.launcher;

import android.R;
import android.app.Activity;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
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

/* loaded from: classes.dex */
public class QuickNoteActivity extends Activity {
    private static final int FIELD_ID = 5352193;
    private boolean done;
    private EditText field;
    private Pal pal;
    private String target;
    private final List<TextView> chips = new ArrayList();
    private final List<String> chipIds = new ArrayList();

    /* JADX INFO: Access modifiers changed from: private */
    public void finishNote() {
        if (this.done) {
            return;
        }
        this.done = true;
        String trim = this.field.getText().toString().trim();
        if (trim.length() > 0) {
            Notes.add(this.target, trim);
            Notes.flush();
            Toast.makeText(getApplicationContext(), Notes.addedTo(this.target), 0).show();
            if (NoteBar.on(this)) {
                NoteBar.show(this, trim);
            }
        }
        finish();
        overridePendingTransition(0, R.anim.fade_out);
    }

    private static String nameOf(String str) {
        if (Notes.name(str).length() > 0) {
            return Notes.name(str);
        }
        String trim = Notes.get(str).trim();
        int indexOf = trim.indexOf(10);
        if (indexOf >= 0) {
            trim = trim.substring(0, indexOf);
        }
        while (trim.length() > 0 && (NoteText.isMarker(trim.charAt(0)) || trim.charAt(0) == ' ')) {
            trim = trim.substring(1);
        }
        return trim.length() == 0 ? "Empty note" : trim.length() > 18 ? trim.substring(0, 17).trim() + "…" : trim;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void paintChips() {
        int i = 0;
        while (true) {
            int i2 = i;
            if (i2 >= this.chips.size()) {
                return;
            }
            boolean equals = this.chipIds.get(i2).equals(this.target);
            TextView textView = this.chips.get(i2);
            textView.setBackground(Gfx.pill(this, equals ? this.pal.accent : this.pal.field));
            textView.setTextColor(equals ? this.pal.onAccent : this.pal.text2);
            i = i2 + 1;
        }
    }

    @Override // android.app.Activity
    public void onBackPressed() {
        finishNote();
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        this.pal = Pal.pane(this);
        Window window = getWindow();
        window.setSoftInputMode(21);
        window.setDecorFitsSystemWindows(false);
        window.addFlags(6);
        window.setDimAmount(0.42f);
        WindowManager.LayoutParams attributes = window.getAttributes();
        attributes.setBlurBehindRadius(Util.dp(this, 18.0f));
        window.setAttributes(attributes);
        this.target = (bundle == null || bundle.getString("target") == null) ? Notes.target() : bundle.getString("target");
        FrameLayout frameLayout = new FrameLayout(this);
        frameLayout.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.QuickNoteActivity.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                QuickNoteActivity.this.finishNote();
            }
        });
        frameLayout.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { // from class: app.personal.launcher.QuickNoteActivity.2
            @Override // android.view.View.OnApplyWindowInsetsListener
            public WindowInsets onApplyWindowInsets(View view, WindowInsets windowInsets) {
                Insets insets = windowInsets.getInsets(WindowInsets.Type.ime() | WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(insets.left, insets.top, insets.right, insets.bottom);
                return WindowInsets.CONSUMED;
            }
        });
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setClickable(true);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setCornerRadius(Util.dpf(this, 26.0f));
        gradientDrawable.setColor(this.pal.glow ? -233168064 : Util.withAlpha(this.pal.surface, 245));
        gradientDrawable.setStroke(Math.max(1, Util.dp(this, 1.0f)), this.pal.glow ? 1037299703 : this.pal.divider);
        linearLayout.setBackground(gradientDrawable);
        linearLayout.setPadding(Util.dp(this, 14.0f), Util.dp(this, 12.0f), Util.dp(this, 14.0f), Util.dp(this, 14.0f));
        linearLayout.setElevation(Util.dpf(this, 12.0f));
        TextView text = Ui.text(this, "Quick note", 13.0f, this.pal.text2, Ui.semibold());
        text.setPadding(Util.dp(this, 4.0f), 0, 0, Util.dp(this, 8.0f));
        linearLayout.addView(text);
        List<String> onHome = Notes.onHome();
        if (onHome.size() > 1) {
            if (!onHome.contains(this.target)) {
                this.target = onHome.get(0);
            }
            HorizontalScrollView horizontalScrollView = new HorizontalScrollView(this);
            horizontalScrollView.setHorizontalScrollBarEnabled(false);
            LinearLayout linearLayout2 = new LinearLayout(this);
            linearLayout2.setOrientation(0);
            for (final String str : onHome) {
                TextView text2 = Ui.text(this, nameOf(str), 13.0f, this.pal.text2, Ui.medium());
                text2.setSingleLine(true);
                text2.setPadding(Util.dp(this, 12.0f), Util.dp(this, 7.0f), Util.dp(this, 12.0f), Util.dp(this, 7.0f));
                text2.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.QuickNoteActivity.3
                    @Override // android.view.View.OnClickListener
                    public void onClick(View view) {
                        QuickNoteActivity.this.target = str;
                        QuickNoteActivity.this.paintChips();
                    }
                });
                LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
                layoutParams.rightMargin = Util.dp(this, 8.0f);
                linearLayout2.addView(text2, layoutParams);
                this.chips.add(text2);
                this.chipIds.add(str);
            }
            horizontalScrollView.addView(linearLayout2);
            LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, -2);
            layoutParams2.bottomMargin = Util.dp(this, 10.0f);
            linearLayout.addView(horizontalScrollView, layoutParams2);
            paintChips();
        }
        this.field = new EditText(this);
        this.field.setId(FIELD_ID);
        this.field.setBackground(Gfx.round(this.pal.field, Util.dpf(this, 16.0f)));
        this.field.setTextColor(this.pal.text);
        this.field.setHintTextColor(this.pal.text3);
        this.field.setHint("Jot something down…");
        this.field.setTextSize(17.0f);
        this.field.setGravity(8388659);
        this.field.setInputType(180225);
        this.field.setSingleLine(false);
        this.field.setMinLines(2);
        this.field.setMaxLines(6);
        this.field.setPadding(Util.dp(this, 14.0f), Util.dp(this, 12.0f), Util.dp(this, 14.0f), Util.dp(this, 12.0f));
        linearLayout.addView(this.field, new LinearLayout.LayoutParams(-1, -2));
        TextView text3 = Ui.text(this, "Add", 16.5f, this.pal.onAccent, Ui.semibold());
        text3.setGravity(17);
        text3.setBackground(Gfx.pill(this, this.pal.accent));
        Ui.pressable(text3);
        text3.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.QuickNoteActivity.4
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                QuickNoteActivity.this.finishNote();
            }
        });
        LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(-1, Util.dp(this, 48.0f));
        layoutParams3.topMargin = Util.dp(this, 12.0f);
        linearLayout.addView(text3, layoutParams3);
        FrameLayout.LayoutParams layoutParams4 = new FrameLayout.LayoutParams(-1, -2, 80);
        int dp = Util.dp(this, 10.0f);
        layoutParams4.setMargins(dp, dp, dp, dp);
        frameLayout.addView(linearLayout, layoutParams4);
        setContentView(frameLayout);
        this.field.requestFocus();
        linearLayout.setAlpha(0.0f);
        linearLayout.setTranslationY(Util.dpf(this, 24.0f));
        linearLayout.animate().alpha(1.0f).translationY(0.0f).setDuration(180L).start();
    }

    @Override // android.app.Activity
    protected void onSaveInstanceState(Bundle bundle) {
        super.onSaveInstanceState(bundle);
        bundle.putString("target", this.target);
    }

    @Override // android.app.Activity
    protected void onStop() {
        super.onStop();
        if (isChangingConfigurations()) {
            return;
        }
        finishNote();
    }
}
