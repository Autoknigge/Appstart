package de.autoknigge.appstart;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import java.util.List;

/** Fragt beim Anlegen des Widgets, welche Routine es starten soll. */
public class WidgetConfig extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setResult(RESULT_CANCELED);
        int wid = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0);
        List<String> names = Routines.names(this);
        if (wid == 0 || names.isEmpty()) {
            Toast.makeText(this, "Bitte zuerst in AppStart eine Routine anlegen", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Routine für das Widget")
                .setItems(names.toArray(new String[0]), (d, which) -> {
                    getSharedPreferences("app", MODE_PRIVATE).edit()
                            .putString("w" + wid, Routines.id(this, names.get(which))).apply();
                    StartWidget.update(this, AppWidgetManager.getInstance(this), wid);
                    setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid));
                    finish();
                })
                .setOnCancelListener(d -> finish())
                .show();
    }
}
