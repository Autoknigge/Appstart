package de.autoknigge.appstart;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Einstellungen und Wecker. */
final class Plan {
    /** Einstellungen der gerade bearbeiteten Routine. */
    static SharedPreferences prefs(Context c) {
        return Routines.prefs(c, Routines.currentId(c));
    }

    static List<String> apps(SharedPreferences p) {
        List<String> list = new ArrayList<>();
        for (String s : p.getString("apps", "").split(",")) if (!s.isEmpty()) list.add(s);
        return list;
    }

    /** "7:00, 18:30" -> Minuten seit Mitternacht; null bei Fehler. */
    static List<Integer> parseTimes(String text) {
        List<Integer> out = new ArrayList<>();
        Pattern p = Pattern.compile("([01]?\\d|2[0-3]):([0-5]\\d)");
        for (String s : text.split("[,; ]+")) {
            if (s.isEmpty()) continue;
            Matcher m = p.matcher(s);
            if (!m.matches()) return null;
            out.add(Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2)));
        }
        return out;
    }

    /** Nächster Lauf in Millisekunden, 0 = keiner. */
    static long next(SharedPreferences p) {
        if (!p.getBoolean("active", false)) return 0;
        long now = System.currentTimeMillis();
        List<Integer> times = parseTimes(p.getString("times", ""));
        List<Integer> offsets = new ArrayList<>(); // Minuten ab Mitternacht, auch > 24 h
        if (times != null) offsets.addAll(times);
        int step = p.getInt("minutes", 0);
        List<Integer> from = parseTimes(p.getString("from", ""));
        List<Integer> to = parseTimes(p.getString("to", ""));
        if (step > 0 && from != null && to != null) {
            int begin = from.isEmpty() ? 0 : from.get(0);
            int end = to.isEmpty() ? 24 * 60 - 1 : to.get(0);
            int length = (end - begin + 24 * 60) % (24 * 60); // Fenster darf über Mitternacht gehen
            for (int offset = 0; offset <= length; offset += step) offsets.add(begin + offset);
        }
        long best = Long.MAX_VALUE;
        for (int day = -1; day <= 8; day++) {
            for (int offset : offsets) {
                Calendar cal = Calendar.getInstance();
                cal.setTimeInMillis(now);
                cal.add(Calendar.DAY_OF_MONTH, day);
                cal.set(Calendar.HOUR_OF_DAY, offset / 60 % 24);
                cal.set(Calendar.MINUTE, offset % 60);
                cal.set(Calendar.SECOND, 0);
                cal.set(Calendar.MILLISECOND, 0);
                if (offset >= 24 * 60) cal.add(Calendar.DAY_OF_MONTH, 1);
                long at = cal.getTimeInMillis();
                if (at > now && at < best && dayAllowed(p, cal)) best = at;
            }
        }
        return best == Long.MAX_VALUE ? 0 : best;
    }

    /** Bit 0 = Montag ... Bit 6 = Sonntag. */
    static boolean dayAllowed(SharedPreferences p, Calendar cal) {
        int bit = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        return (p.getInt("days", 127) & (1 << bit)) != 0;
    }

    /** Jede Routine hat ihren eigenen Wecker. */
    static void schedule(Context c) {
        for (String name : Routines.names(c)) schedule(c, Routines.id(c, name));
    }

    static void schedule(Context c, String id) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = alarm(c, id);
        am.cancel(pi);
        long at = next(Routines.prefs(c, id));
        if (at == 0) return;
        if (android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        else
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
    }

    static void cancel(Context c, String id) {
        c.getSystemService(AlarmManager.class).cancel(alarm(c, id));
    }

    private static PendingIntent alarm(Context c, String id) {
        Intent i = new Intent(c, AlarmReceiver.class).setData(Uri.parse("appstart://routine/" + id));
        return PendingIntent.getBroadcast(c, 0, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
