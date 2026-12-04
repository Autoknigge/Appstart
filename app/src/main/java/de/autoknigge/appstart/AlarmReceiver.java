package de.autoknigge.appstart;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        String id = intent.getData() == null ? null : intent.getData().getLastPathSegment();
        if (id == null) return;
        Plan.schedule(c, id); // nur den eigenen Wecker neu stellen
        if (Routines.prefs(c, id).getBoolean("active", false)) Runner.run(c, id);
    }
}
