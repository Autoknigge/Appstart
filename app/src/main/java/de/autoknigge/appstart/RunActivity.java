package de.autoknigge.appstart;

import android.app.Activity;
import android.os.Bundle;

/** Unsichtbar: schließt die Schnelleinstellungen und startet den Lauf. */
public class RunActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String id = getIntent().getStringExtra("id");
        if (id == null || id.isEmpty()) id = Routines.currentId(this);
        Runner.run(this, id, true);
        finish();
    }
}
