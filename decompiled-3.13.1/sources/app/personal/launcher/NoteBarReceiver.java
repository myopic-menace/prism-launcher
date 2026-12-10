package app.personal.launcher;

import android.app.RemoteInput;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

/* loaded from: classes.dex */
public class NoteBarReceiver extends BroadcastReceiver {
    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        if (intent == null || LauncherApp.I == null) {
            return;
        }
        if ("app.personal.launcher.NOTE_HIDE".equals(intent.getAction())) {
            NoteBar.set(context, false);
            return;
        }
        if ("app.personal.launcher.NOTE_JOT".equals(intent.getAction())) {
            Bundle resultsFromIntent = RemoteInput.getResultsFromIntent(intent);
            CharSequence charSequence = resultsFromIntent == null ? null : resultsFromIntent.getCharSequence("jot");
            String trim = charSequence == null ? "" : charSequence.toString().trim();
            if (trim.length() > 0) {
                Notes.add(Notes.target(), trim);
                Notes.flush();
            }
            if (trim.length() <= 0) {
                trim = null;
            }
            NoteBar.show(context, trim);
        }
    }
}
