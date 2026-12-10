package app.personal.launcher;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

/** "Add to note" in the selected-text menu of other apps (PROCESS_TEXT). */
public class AddToNoteActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent i = getIntent();
        CharSequence text = i == null ? null : i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
        if (text != null && text.toString().trim().length() > 0) {
            String target = Notes.target();
            Notes.add(target, text.toString());
            Notes.flush();
            Toast.makeText(this, Notes.addedTo(target), Toast.LENGTH_SHORT).show();
        }
        finish();
    }
}
