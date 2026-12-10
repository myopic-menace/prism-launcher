package app.personal.launcher;

import android.app.PendingIntent;
import android.content.Intent;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Quick Settings tile "Quick note": opens {@link QuickNoteActivity} over whatever app is showing. */
public class QuickNoteTile extends TileService {
    @Override
    public void onStartListening() {
        Tile t = getQsTile();
        if (t == null) return;
        t.setState(Tile.STATE_INACTIVE);
        t.setLabel("Quick note");
        t.updateTile();
    }

    @Override
    public void onClick() {
        final PendingIntent pi = PendingIntent.getActivity(this, 75,
                new Intent(this, QuickNoteActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (isLocked()) {
            unlockAndRun(new Runnable() {
                @Override
                public void run() {
                    startActivityAndCollapse(pi);
                }
            });
        } else {
            startActivityAndCollapse(pi);
        }
    }
}
