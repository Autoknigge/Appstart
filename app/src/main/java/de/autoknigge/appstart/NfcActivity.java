package de.autoknigge.appstart;

import android.app.Activity;
import android.content.SharedPreferences;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.os.Bundle;
import android.widget.Toast;
import java.util.Calendar;
import java.util.Collections;

/** Unsichtbar: startet die Routinen, für die der erkannte NFC-/RFID-Tag angelernt ist. */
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
        if (tag != null) {
            String uid = uid(tag);
            boolean known = false;
            for (String name : Routines.names(this)) {
                String id = Routines.id(this, name);
                SharedPreferences p = Routines.prefs(this, id);
                if (!p.getStringSet("tags", Collections.emptySet()).contains(uid)) continue;
                known = true;
                if (p.getBoolean("active", false) && Plan.dayAllowed(p, Calendar.getInstance()))
                    Runner.run(this, id);
            }
            if (!known) Toast.makeText(this, "Appstart: Tag nicht angelernt", Toast.LENGTH_SHORT).show();
        }
        finish();
    }
}
