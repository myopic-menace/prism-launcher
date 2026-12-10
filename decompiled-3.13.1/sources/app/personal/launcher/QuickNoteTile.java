package app.personal.launcher;

import android.app.PendingIntent;
import android.content.Intent;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/* loaded from: classes.dex */
public class QuickNoteTile extends TileService {
    @Override // android.service.quicksettings.TileService
    public void onClick() {
        final PendingIntent activity = PendingIntent.getActivity(this, 75, new Intent(this, (Class<?>) QuickNoteActivity.class).addFlags(268435456), 201326592);
        if (isLocked()) {
            unlockAndRun(new Runnable() { // from class: app.personal.launcher.QuickNoteTile.1
                @Override // java.lang.Runnable
                public void run() {
                    QuickNoteTile.this.startActivityAndCollapse(activity);
                }
            });
        } else {
            startActivityAndCollapse(activity);
        }
    }

    @Override // android.service.quicksettings.TileService
    public void onStartListening() {
        Tile qsTile = getQsTile();
        if (qsTile == null) {
            return;
        }
        qsTile.setState(1);
        qsTile.setLabel("Quick note");
        qsTile.updateTile();
    }
}
