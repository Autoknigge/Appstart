package de.autoknigge.appstart;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/** Gespeicherte Routinen: Name -> Einstellungen als JSON. */
final class Routines {
    private static final String[] TEXT = {"apps", "times", "from", "to", "date", "links", "stopTimes", "quietFrom", "quietTo", "pauseUntil"};
    private static final String[] NUMBER = {"minutes", "gap", "seconds", "days", "repeat", "monthDay", "randomMin", "randomMax"};
    private static final String[] FLAG = {"together", "onBoot", "btOn", "btOff", "active", "needLocation",
            "stopBtOn", "stopBtOff", "stopAtEnd", "random", "needCharger", "needWifi", "waitCall"};

    /** Verzeichnis: Name -> ID. Jede Routine hat eine eigene Einstellungsdatei. */
    private static SharedPreferences store(Context c) {
        return c.getSharedPreferences("routines", Context.MODE_PRIVATE);
    }

    private static SharedPreferences app(Context c) {
        return c.getSharedPreferences("app", Context.MODE_PRIVATE);
    }

    static SharedPreferences prefs(Context c, String id) {
        return c.getSharedPreferences("r_" + id, Context.MODE_PRIVATE);
    }

    static String id(Context c, String name) {
        return store(c).getString(name, "");
    }

    static List<String> names(Context c) {
        List<String> names = new ArrayList<>(store(c).getAll().keySet());
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    static String currentName(Context c) {
        String name = app(c).getString("current", "");
        if (store(c).contains(name)) return name;
        List<String> names = names(c);
        if (names.isEmpty()) {
            create(c, "Routine 1");
            return "Routine 1";
        }
        select(c, names.get(0));
        return names.get(0);
    }

    static String currentId(Context c) {
        return id(c, currentName(c));
    }

    static void select(Context c, String name) {
        app(c).edit().putString("current", name).apply();
    }

    /** Legt eine leere Routine an und wählt sie aus. */
    static String create(Context c, String name) {
        int n = app(c).getInt("counter", 0) + 1;
        app(c).edit().putInt("counter", n).apply();
        String id = String.valueOf(n);
        store(c).edit().putString(name, id).apply();
        select(c, name);
        return id;
    }

    static void delete(Context c, String name) {
        String id = id(c, name);
        Plan.cancel(c, id);
        prefs(c, id).edit().clear().apply();
        store(c).edit().remove(name).apply();
    }

    private static JSONObject toJson(SharedPreferences p) throws JSONException {
        JSONObject o = new JSONObject();
        for (String k : TEXT) o.put(k, p.getString(k, ""));
        for (String k : NUMBER) if (p.contains(k)) o.put(k, p.getInt(k, 0));
        for (String k : FLAG) o.put(k, p.getBoolean(k, false));
        return o;
    }

    /** Ohne Bluetooth-Adressen, damit geteilte Dateien keine Gerätekennungen enthalten. */
    static String export(Context c, List<String> names) throws JSONException {
        JSONObject all = new JSONObject();
        for (String name : names) all.put(name, toJson(prefs(c, id(c, name))));
        return new JSONObject().put("appstart", 1).put("routines", all).toString(2);
    }

    /** Importierte Routinen sind inaktiv; vorhandene Namen werden nicht überschrieben. */
    static int importAll(Context c, String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        if (root.optInt("appstart") != 1) throw new JSONException("keine Appstart-Datei");
        JSONObject all = root.getJSONObject("routines");
        // erst alles prüfen, dann speichern
        for (Iterator<String> it = all.keys(); it.hasNext(); ) {
            JSONObject o = all.getJSONObject(it.next());
            for (String k : NUMBER) if (o.has(k)) o.getInt(k);
        }
        String current = currentName(c);
        int count = 0;
        for (Iterator<String> it = all.keys(); it.hasNext(); count++) {
            String name = it.next();
            JSONObject o = all.getJSONObject(name);
            String free = name;
            for (int n = 2; store(c).contains(free); n++) free = name + " (" + n + ")";
            SharedPreferences.Editor e = prefs(c, create(c, free)).edit();
            for (String k : TEXT) e.putString(k, o.optString(k, ""));
            for (String k : NUMBER) if (o.has(k)) e.putInt(k, o.getInt(k));
            for (String k : FLAG) e.putBoolean(k, o.optBoolean(k, false));
            e.putBoolean("active", false).apply();
        }
        select(c, current);
        return count;
    }
}
