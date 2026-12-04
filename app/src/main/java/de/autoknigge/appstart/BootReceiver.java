package de.autoknigge.appstart;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.util.Calendar;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        Plan.schedule(c);
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        for (String name : Routines.names(c)) {
            String id = Routines.id(c, name);
            SharedPreferences p = Routines.prefs(c, id);
            if (p.getBoolean("active", false) && p.getBoolean("onBoot", false)
                    && Plan.dayAllowed(p, Calendar.getInstance())) Runner.run(c, id);
        }
    }
}
