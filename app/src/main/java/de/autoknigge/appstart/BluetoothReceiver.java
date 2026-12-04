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
        SharedPreferences p = Plan.prefs(c);
        BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
        if (device == null || !p.getBoolean(key, false)
                || !p.getStringSet("btDevices", Collections.emptySet()).contains(device.getAddress())
                || !Plan.dayAllowed(c, Calendar.getInstance())) return;
        // kurze Funkabbrüche nicht doppelt auslösen
        long now = System.currentTimeMillis();
        if (now - p.getLong(key + "Last", 0) < 60000) return;
        p.edit().putLong(key + "Last", now).apply();
        Runner.run(c);
    }
}
