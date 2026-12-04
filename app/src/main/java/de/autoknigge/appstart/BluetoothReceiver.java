package de.autoknigge.appstart;

import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.util.Calendar;
import java.util.Collections;

/** Startet den Lauf, wenn sich ein ausgewähltes Gerät verbindet oder trennt. */
public class BluetoothReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        String key;
        if (BluetoothDevice.ACTION_ACL_CONNECTED.equals(intent.getAction())) key = "btOn";
        else if (BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(intent.getAction())) key = "btOff";
        else return;
        BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
        if (device == null) return;
        long now = System.currentTimeMillis();
        for (String name : Routines.names(c)) {
            String id = Routines.id(c, name);
            SharedPreferences p = Routines.prefs(c, id);
            if (!p.getBoolean("active", false)
                    || !p.getStringSet("btDevices", Collections.emptySet()).contains(device.getAddress())) continue;
            if (p.getBoolean(key.equals("btOn") ? "stopBtOn" : "stopBtOff", false)) {
                Runner.stop(c, id);
                continue;
            }
            if (!p.getBoolean(key, false) || !Plan.dayAllowed(p, Calendar.getInstance())) continue;
            // kurze Funkabbrüche nicht doppelt auslösen
            if (now - p.getLong(key + "Last", 0) < 60000) continue;
            p.edit().putLong(key + "Last", now).apply();
            Runner.run(c, id);
        }
    }
}
