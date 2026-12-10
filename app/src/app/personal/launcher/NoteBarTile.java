package app.personal.launcher;

import android.app.PendingIntent;
import android.content.Intent;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Quick Settings tile "Note in shade": turns the quick-note notification on or off. */
public class NoteBarTile extends TileService {
    @Override
    public void onStartListening() {
        refresh();
    }

    @Override
    public void onClick() {
        if (NoteBar.on(this)) {
            NoteBar.set(this, false);
        } else if (!NoteBar.allowed(this)) {
            // the permission can only be asked for from an activity
            startActivityAndCollapse(PendingIntent.getActivity(this, 74,
                    new Intent(this, HomeActivity.class).setAction(NoteBar.ACTION_TURN_ON).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            return;
        } else {
            NoteBar.set(this, true);
        }
        refresh();
    }

    private void refresh() {
        Tile t = getQsTile();
        if (t == null) return;
        boolean on = NoteBar.on(this);
        t.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setLabel("Note in shade");
        t.setSubtitle(on ? "On" : "Off");
        t.updateTile();
    }
}
