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

    /** Eine Adresse je Zeile; nur Web-Adressen. null bei Fehler. */
    static List<String> parseLinks(String text) {
        List<String> out = new ArrayList<>();
        for (String s : text.split("\\s+")) {
            if (s.isEmpty()) continue;
            if (!s.contains("://")) s = "https://" + s;
            if (!s.matches("(?i)https?://[^/]+\\.[^/]+.*")) return null;
            out.add(s);
        }
        return out;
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

    /** Hauptschalter „alle an/aus“: gilt nur für zeitgesteuerte Starts. */
    static boolean timedOn(Context c) {
        return c.getSharedPreferences("app", Context.MODE_PRIVATE).getBoolean("timedOn", true);
    }

    static void setTimedOn(Context c, boolean on) {
        SharedPreferences.Editor e = c.getSharedPreferences("app", Context.MODE_PRIVATE).edit();
        e.putBoolean("timedOn", on).commit();
        // alte Zufallstermine verwerfen, damit nach dem Einschalten neu gezählt wird
        if (on) for (String name : Routines.names(c)) Routines.prefs(c, Routines.id(c, name)).edit().remove("randomAt").apply();
        schedule(c);
    }

    /** Nächster Lauf in Millisekunden, 0 = keiner. */
    static long next(SharedPreferences p) {
        if (!p.getBoolean("active", false)) return 0;
        long now = System.currentTimeMillis();
        List<Integer> times = parseTimes(p.getString("times", ""));
        List<Integer> offsets = new ArrayList<>(); // Minuten ab Mitternacht, auch > 24 h
        if (times != null) offsets.addAll(times);
        boolean random = p.getBoolean("random", false); // ersetzt den festen Abstand
        int step = random ? 0 : p.getInt("minutes", 0);
        List<Integer> from = parseTimes(p.getString("from", ""));
        List<Integer> to = parseTimes(p.getString("to", ""));
        if (step > 0 && from != null && to != null) {
            int begin = from.isEmpty() ? 0 : from.get(0);
            int end = to.isEmpty() ? 24 * 60 - 1 : to.get(0);
            int length = (end - begin + 24 * 60) % (24 * 60); // Fenster darf über Mitternacht gehen
            for (int offset = 0; offset <= length; offset += step) offsets.add(begin + offset);
        }
        long best = Long.MAX_VALUE;
        int bestDay = Integer.MAX_VALUE;
        // bis zu gut vier Jahre voraus (29. Februar)
        for (int day = -1; day <= 1470 && !offsets.isEmpty() && day <= bestDay; day++) {
            Calendar base = Calendar.getInstance();
            base.setTimeInMillis(now);
            base.set(Calendar.HOUR_OF_DAY, 12);
            base.add(Calendar.DAY_OF_MONTH, day);
            Calendar following = (Calendar) base.clone();
            following.add(Calendar.DAY_OF_MONTH, 1);
            if (!dayAllowed(p, base) && !dayAllowed(p, following)) continue;
            for (int offset : offsets) {
                Calendar cal = (Calendar) base.clone();
                cal.set(Calendar.HOUR_OF_DAY, offset / 60 % 24);
                cal.set(Calendar.MINUTE, offset % 60);
                cal.set(Calendar.SECOND, 0);
                cal.set(Calendar.MILLISECOND, 0);
                if (offset >= 24 * 60) cal.add(Calendar.DAY_OF_MONTH, 1);
                long at = cal.getTimeInMillis();
                if (at > now && at < best && dayAllowed(p, cal)) {
                    best = at;
                    bestDay = Math.min(bestDay, day + 1); // einen Tag weiter prüfen (Mitternacht)
                }
            }
        }
        if (random) {
            long at = randomNext(p, now);
            if (at != 0) best = Math.min(best, at);
        }
        return best == Long.MAX_VALUE ? 0 : best;
    }

    /** Zufälliger Zeitpunkt; bleibt gespeichert, bis er erreicht ist. */
    private static long randomNext(SharedPreferences p, long now) {
        long saved = p.getLong("randomAt", 0);
        if (saved > now) return saved;
        List<Integer> from = parseTimes(p.getString("from", ""));
        List<Integer> to = parseTimes(p.getString("to", ""));
        if (from == null || to == null) return 0;
        int begin = from.isEmpty() ? 0 : from.get(0);
        int end = to.isEmpty() ? 24 * 60 - 1 : to.get(0);
        int min = Math.max(1, p.getInt("randomMin", 5));
        int max = Math.max(min, p.getInt("randomMax", 15));
        long delay = (min * 60L + (long) (Math.random() * ((max - min) * 60L + 1))) * 1000;
        long at = now + delay;
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(at);
        if (!inWindow(cal, begin, end) || !dayAllowed(p, cal)) {
            // außerhalb: ab dem nächsten Fensterbeginn neu zählen
            at = 0;
            for (int day = 0; day <= 1470 && at == 0; day++) {
                Calendar start = Calendar.getInstance();
                start.setTimeInMillis(now);
                start.add(Calendar.DAY_OF_MONTH, day);
                start.set(Calendar.HOUR_OF_DAY, begin / 60);
                start.set(Calendar.MINUTE, begin % 60);
                start.set(Calendar.SECOND, 0);
                start.set(Calendar.MILLISECOND, 0);
                if (start.getTimeInMillis() <= now) continue;
                long candidate = start.getTimeInMillis() + delay;
                Calendar check = Calendar.getInstance();
                check.setTimeInMillis(candidate);
                if (inWindow(check, begin, end) && dayAllowed(p, check)) at = candidate;
            }
        }
        p.edit().putLong("randomAt", at).apply();
        return at;
    }

    private static boolean inWindow(Calendar cal, int begin, int end) {
        int minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        return begin <= end ? minute >= begin && minute <= end : minute >= begin || minute <= end;
    }

    /** "31.12.2026" -> Ende dieses Tages in Millisekunden; 0 bei Fehler. */
    static long endOfDay(String text) {
        Matcher m = Pattern.compile("(\\d{1,2})\\.(\\d{1,2})\\.(\\d{4})").matcher(text.trim());
        if (!m.matches()) return 0;
        Calendar c = Calendar.getInstance();
        c.setLenient(false);
        try {
            c.set(Integer.parseInt(m.group(3)), Integer.parseInt(m.group(2)) - 1, Integer.parseInt(m.group(1)), 23, 59, 59);
            c.set(Calendar.MILLISECOND, 999);
            return c.getTimeInMillis();
        } catch (IllegalArgumentException e) {
            return 0;
        }
    }

    /** "24.12." -> {24, 12}; null bei Fehler. */
    static int[] parseDate(String text) {
        Matcher m = Pattern.compile("(\\d{1,2})\\.(\\d{1,2})\\.?").matcher(text.trim());
        if (!m.matches()) return null;
        int d = Integer.parseInt(m.group(1));
        int mon = Integer.parseInt(m.group(2));
        int[] max = {31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31};
        return mon >= 1 && mon <= 12 && d >= 1 && d <= max[mon - 1] ? new int[]{d, mon} : null;
    }

    /** repeat: 0 = Wochentage (Bit 0 = Montag), 1 = monatlich, 2 = jährlich. */
    static boolean dayAllowed(SharedPreferences p, Calendar cal) {
        int repeat = p.getInt("repeat", 0);
        int day = cal.get(Calendar.DAY_OF_MONTH);
        if (repeat == 1) // 31 bedeutet in kurzen Monaten: letzter Tag
            return day == Math.min(p.getInt("monthDay", 1), cal.getActualMaximum(Calendar.DAY_OF_MONTH));
        if (repeat == 2) {
            int[] date = parseDate(p.getString("date", ""));
            return date != null && day == date[0] && cal.get(Calendar.MONTH) + 1 == date[1];
        }
        int bit = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        return (p.getInt("days", 127) & (1 << bit)) != 0;
    }

    /** Nächster Stopp-Zeitpunkt, 0 = keiner. Gilt täglich. */
    static long nextStop(SharedPreferences p) {
        if (!p.getBoolean("active", false)) return 0;
        List<Integer> offsets = new ArrayList<>();
        List<Integer> times = parseTimes(p.getString("stopTimes", ""));
        if (times != null) offsets.addAll(times);
        List<Integer> to = parseTimes(p.getString("to", ""));
        if (p.getBoolean("stopAtEnd", false) && to != null && !to.isEmpty())
            offsets.add(to.get(0) + 1); // eine Minute später, damit der letzte Start noch erfolgt
        long now = System.currentTimeMillis();
        long best = Long.MAX_VALUE;
        for (int day = 0; day <= 1; day++) {
            for (int offset : offsets) {
                Calendar cal = Calendar.getInstance();
                cal.setTimeInMillis(now);
                cal.add(Calendar.DAY_OF_MONTH, day);
                cal.set(Calendar.HOUR_OF_DAY, offset / 60 % 24);
                cal.set(Calendar.MINUTE, offset % 60);
                cal.set(Calendar.SECOND, 0);
                cal.set(Calendar.MILLISECOND, 0);
                long at = cal.getTimeInMillis();
                if (at > now) best = Math.min(best, at);
            }
        }
        return best == Long.MAX_VALUE ? 0 : best;
    }

    /** Jede Routine hat ihren eigenen Wecker. */
    static void schedule(Context c) {
        for (String name : Routines.names(c)) schedule(c, Routines.id(c, name));
    }

    static void schedule(Context c, String id) {
        schedule(c, id, "routine");
        schedule(c, id, "stop");
    }

    /** kind: "routine" (Start) oder "stop". */
    static void schedule(Context c, String id, String kind) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = alarm(c, id, kind);
        am.cancel(pi);
        SharedPreferences p = Routines.prefs(c, id);
        long at = kind.equals("stop") ? nextStop(p) : next(p);
        if (at == 0) return;
        if (kind.equals("routine") && !timedOn(c)) return; // Stopp-Zeiten bleiben aktiv
        if (android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        else
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
    }

    static void cancel(Context c, String id) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        am.cancel(alarm(c, id, "routine"));
        am.cancel(alarm(c, id, "stop"));
    }

    private static PendingIntent alarm(Context c, String id, String kind) {
        Intent i = new Intent(c, AlarmReceiver.class).setData(Uri.parse("appstart://" + kind + "/" + id));
        return PendingIntent.getBroadcast(c, 0, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
