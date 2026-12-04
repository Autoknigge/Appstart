package de.autoknigge.appstart;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.TileService;

public class RunTile extends TileService {
    @Override
    @SuppressWarnings("deprecation")
    public void onClick() {
        unlockAndRun(() -> {
            Intent i = new Intent(this, RunActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (Build.VERSION.SDK_INT >= 34)
                startActivityAndCollapse(PendingIntent.getActivity(this, 1, i, PendingIntent.FLAG_IMMUTABLE));
            else
                startActivityAndCollapse(i);
        });
    }
}
