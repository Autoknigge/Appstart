package de.autoknigge.appstart;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Verlauf der letzten Starts (neueste zuerst, höchstens 40 Zeilen). */
final class History {
    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences("app", Context.MODE_PRIVATE);
    }

    static void add(Context c, String text) {
        String line = new SimpleDateFormat("dd.MM. HH:mm", Locale.GERMANY).format(new Date()) + "  " + text;
        String old = p(c).getString("history", "");
        String[] parts = old.isEmpty() ? new String[0] : old.split("\n");
        StringBuilder sb = new StringBuilder(line);
        for (int i = 0; i < Math.min(parts.length, 39); i++) sb.append('\n').append(parts[i]);
        p(c).edit().putString("history", sb.toString()).apply();
    }

    static String text(Context c) {
        return p(c).getString("history", "");
    }

    static void clear(Context c) {
        p(c).edit().remove("history").apply();
    }
}
