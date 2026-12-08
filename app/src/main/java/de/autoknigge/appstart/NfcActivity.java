package de.autoknigge.appstart;

import android.app.Activity;
import java.util.List;
import java.util.ArrayList;
import android.view.HapticFeedbackConstants;
import android.os.Looper;
import android.widget.Toast;
import android.os.Handler;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.os.Bundle;
import java.util.Calendar;
import java.util.Collections;

/** Zeigt kurz ein Popup und startet die Routinen, für die der erkannte NFC-/RFID-Tag angelernt ist. */
public class NfcActivity extends Activity {
    static String uid(Tag tag) {
        StringBuilder s = new StringBuilder();
        for (byte b : tag.getId()) s.append(String.format("%02X", b));
        return s.toString();
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Tag tag = getIntent().getParcelableExtra(NfcAdapter.EXTRA_TAG);
        if (tag == null) {
            finish();
            return;
        }
        String uid = uid(tag);
        SharedPreferences app = getSharedPreferences("app", MODE_PRIVATE);
        if (app.getStringSet("stopTags", Collections.emptySet()).contains(uid)) {
            Runner.stopAll(this);
            Toast.makeText(this, "AppStart: alles gestoppt (NFC-Tag)", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        boolean startAll = app.getStringSet("tags", Collections.emptySet()).contains(uid);
        List<String> start = new ArrayList<>(); // IDs
        StringBuilder message = new StringBuilder();
        StringBuilder stopped = new StringBuilder();
        for (String name : Routines.names(this)) {
            String id = Routines.id(this, name);
            SharedPreferences p = Routines.prefs(this, id);
            if (p.getStringSet("stopTags", Collections.emptySet()).contains(uid)) {
                Runner.stop(this, id);
                stopped.append(' ').append(name);
                continue;
            }
            if (!startAll && !p.getStringSet("tags", Collections.emptySet()).contains(uid)) continue;
            if (!p.getBoolean("active", false)) {
                message.append("• ").append(name).append(": nicht aktiv\n");
            } else if (!Plan.dayAllowed(p, Calendar.getInstance())) {
                message.append("• ").append(name).append(": heute nicht\n");
            } else {
                message.append("• ").append(name).append(": startet gleich\n");
                start.add(id);
            }
        }
        if (stopped.length() > 0) {
            Toast.makeText(this, "AppStart: gestoppt:" + stopped, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        if (message.length() == 0) message.append("Dieser Tag ist keiner Routine zugeordnet.");

        Handler handler = new Handler(Looper.getMainLooper());
        AlertDialog dialog = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("NFC-Tag erkannt")
                .setMessage(message.toString().trim())
                .setNegativeButton(start.isEmpty() ? "OK" : "Abbrechen", null)
                .create();
        dialog.setOnDismissListener(d -> {
            handler.removeCallbacksAndMessages(null);
            finish();
        });
        dialog.show();
        dialog.getWindow().getDecorView().performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        handler.postDelayed(() -> {
            for (String id : start) Runner.run(this, id, true);
            dialog.dismiss();
        }, 3000);
    }
}
