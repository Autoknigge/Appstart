package de.autoknigge.appstart;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        Plan.schedule(c);
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())
                && Plan.prefs(c).getBoolean("onBoot", false)
                && Plan.dayAllowed(c, java.util.Calendar.getInstance())) Runner.run(c);
    }
}
