package app.personal.launcher;

import android.app.RemoteInput;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

/** Jot and Hide on the quick-note notification ({@link NoteBar}). */
public class NoteBarReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (i == null || LauncherApp.I == null) return;
        if (NoteBar.ACTION_HIDE.equals(i.getAction())) {
            NoteBar.set(c, false);
        } else if (NoteBar.ACTION_JOT.equals(i.getAction())) {
            Bundle in = RemoteInput.getResultsFromIntent(i);
            CharSequence cs = in == null ? null : in.getCharSequence(NoteBar.KEY_TEXT);
            String line = cs == null ? "" : cs.toString().trim();
            if (line.length() > 0) {
                Notes.add(Notes.target(), line);
                Notes.flush();
            }
            // re-post so the reply box resets and shows what was added
            NoteBar.show(c, line.length() > 0 ? line : null);
        }
    }
}
