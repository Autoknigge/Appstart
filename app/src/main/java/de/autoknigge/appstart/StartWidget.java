package de.autoknigge.appstart;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.RemoteViews;

/** Startbildschirm-Widget: ein Tipp startet die gewählte Routine. */
public class StartWidget extends AppWidgetProvider {
    static void update(Context c, AppWidgetManager m, int wid) {
        String id = c.getSharedPreferences("app", Context.MODE_PRIVATE).getString("w" + wid, "");
        String name = "";
        for (String n : Routines.names(c)) if (Routines.id(c, n).equals(id)) name = n;
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setTextViewText(R.id.widget_text, name.isEmpty() ? "AppStart" : "▶ " + name);
        Intent i = new Intent(c, RunActivity.class).putExtra("id", id)
                .setData(Uri.parse("appstart://widget/" + wid));
        v.setOnClickPendingIntent(R.id.widget_text, PendingIntent.getActivity(c, wid, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        m.updateAppWidget(wid, v);
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) update(c, m, id);
    }

    @Override
    public void onDeleted(Context c, int[] ids) {
        SharedPreferences.Editor e = c.getSharedPreferences("app", Context.MODE_PRIVATE).edit();
        for (int id : ids) e.remove("w" + id);
        e.apply();
    }
}
