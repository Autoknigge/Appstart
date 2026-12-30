package de.autoknigge.appstart;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        String id = intent.getData() == null ? null : intent.getData().getLastPathSegment();
        if (id == null) return;
        String kind = intent.getData().getHost();
        Plan.schedule(c, id, kind); // nur den eigenen Wecker neu stellen
        if ("stop".equals(kind)) Runner.stop(c, id);
        else if (Plan.timedOn(c) && Routines.prefs(c, id).getBoolean("active", false)) Runner.run(c, id);
    }
}
