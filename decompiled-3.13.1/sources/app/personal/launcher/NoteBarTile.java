package app.personal.launcher;

import android.app.PendingIntent;
import android.content.Intent;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/* loaded from: classes.dex */
public class NoteBarTile extends TileService {
    private void refresh() {
        Tile qsTile = getQsTile();
        if (qsTile == null) {
            return;
        }
        boolean on = NoteBar.on(this);
        qsTile.setState(on ? 2 : 1);
        qsTile.setLabel("Note in shade");
        qsTile.setSubtitle(on ? "On" : "Off");
        qsTile.updateTile();
    }

    @Override // android.service.quicksettings.TileService
    public void onClick() {
        if (NoteBar.on(this)) {
            NoteBar.set(this, false);
        } else {
            if (!NoteBar.allowed(this)) {
                startActivityAndCollapse(PendingIntent.getActivity(this, 74, new Intent(this, (Class<?>) HomeActivity.class).setAction("app.personal.launcher.NOTE_BAR_ON").addFlags(268435456), 201326592));
                return;
            }
            NoteBar.set(this, true);
        }
        refresh();
    }

    @Override // android.service.quicksettings.TileService
    public void onStartListening() {
        refresh();
    }
}
