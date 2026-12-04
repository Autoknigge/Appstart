package de.autoknigge.appstart;

import android.service.quicksettings.TileService;

/** Symbol in den Schnelleinstellungen: alles stoppen. */
public class StopTile extends TileService {
    @Override
    public void onClick() {
        Runner.stopAll(this);
    }
}
