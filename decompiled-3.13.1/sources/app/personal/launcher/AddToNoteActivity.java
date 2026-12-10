package app.personal.launcher;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

/* loaded from: classes.dex */
public class AddToNoteActivity extends Activity {
    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        Intent intent = getIntent();
        CharSequence charSequenceExtra = intent == null ? null : intent.getCharSequenceExtra("android.intent.extra.PROCESS_TEXT");
        if (charSequenceExtra != null && charSequenceExtra.toString().trim().length() > 0) {
            String target = Notes.target();
            Notes.add(target, charSequenceExtra.toString());
            Notes.flush();
            Toast.makeText(this, Notes.addedTo(target), 0).show();
        }
        finish();
    }
}
