package de.autoknigge.appstart;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.BatteryManager;
import java.util.Calendar;
import android.location.LocationManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.Toast;
import android.os.SystemClock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

/**
 * Öffnet die Apps jeder Routine unabhängig von den anderen. Nur der Moment des Öffnens ist
 * gesperrt (mindestens 4 s Abstand); Wartezeiten blockieren keine andere Routine.
 * Der sichtbare Stopp-Knopf (Overlay) erlaubt den Start aus dem Hintergrund und hält den Prozess aktiv.
 */
final class Runner {
    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static final long SLOT = 4000;
    private static Button stop;
    private static final Map<String, Object> sessions = new LinkedHashMap<>(); // Routine-ID -> Marke
    private static long nextFree;

    static void run(Context context, String id) {
        run(context, id, false, 0);
    }

    /** force = von Hand gestartet (Test, Kachel, Widget, NFC): keine Bedingungen. */
    static void run(Context context, String id, boolean force) {
        run(context, id, force, 0);
    }

    private static void run(Context context, String id, boolean force, int tries) {
        Context c = context.getApplicationContext();
        if (sessions.containsKey(id)) return; // läuft schon
        SharedPreferences p = Routines.prefs(c, id);
        List<String> apps = Plan.apps(p);
        List<String> links = Plan.parseLinks(p.getString("links", ""));
        if (links != null) apps.addAll(links); // erst die Apps, dann die Webseiten
        if (apps.isEmpty()) return;
        if (!force) {
            String why = skip(c, p);
            if (why != null) {
                History.add(c, name(c, id) + ": übersprungen (" + why + ")");
                return;
            }
            if (p.getBoolean("waitCall", false) && inCall(c) && tries < 20) { // Anruf läuft: alle 30 s neu versuchen, höchstens 10 Minuten
                if (tries == 0) History.add(c, name(c, id) + ": verschoben (Anruf)");
                handler.postDelayed(() -> run(c, id, false, tries + 1), 30000);
                return;
            }
        }
        if (!Settings.canDrawOverlays(c)) {
            Toast.makeText(c, "AppStart: Berechtigung „Über anderen Apps anzeigen“ fehlt", Toast.LENGTH_LONG).show();
            return;
        }
        Object token = new Object();
        sessions.put(id, token);
        History.add(c, "▶ " + name(c, id));
        showOverlay(c);
        LocationManager location = c.getSystemService(LocationManager.class);
        if (p.getBoolean("needLocation", false) && !location.isLocationEnabled()) {
            stop.setText("Standort einschalten (Antippen bricht ab)");
            c.startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            waitForLocation(c, id, token, p, apps, location, 30);
        } else {
            begin(c, id, token, p, apps);
        }
    }

    private static void showOverlay(Context c) {
        if (stop == null) {
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                            | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.END;
            lp.y = 120;
            stop = new Button(c);
            stop.setOnClickListener(v -> stopAll(c));
            c.getSystemService(WindowManager.class).addView(stop, lp);
        }
        updateOverlay(c);
    }

    private static void updateOverlay(Context c) {
        if (stop == null) return;
        if (sessions.size() == 1) {
            stop.setText("Stopp: " + name(c, sessions.keySet().iterator().next()));
        } else {
            stop.setText("Alle stoppen (" + sessions.size() + " laufen)");
        }
    }

    private static void hideOverlay(Context c) {
        if (stop != null && sessions.isEmpty()) {
            c.getSystemService(WindowManager.class).removeView(stop);
            stop = null;
        }
    }

    /** Alle 2 s prüfen; nach einer Minute geht es auch ohne Standort weiter. */
    private static void waitForLocation(Context c, String id, Object token, SharedPreferences p,
                                        List<String> apps, LocationManager location, int tries) {
        handler.postDelayed(() -> {
            if (sessions.get(id) != token) return;
            if (location.isLocationEnabled() || tries <= 0) {
                updateOverlay(c);
                begin(c, id, token, p, apps);
            } else {
                waitForLocation(c, id, token, p, apps, location, tries - 1);
            }
        }, 2000);
    }

    private static boolean inCall(Context c) {
        int mode = c.getSystemService(AudioManager.class).getMode();
        return mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION
                || mode == AudioManager.MODE_RINGTONE;
    }

    /** Grund, warum jetzt nicht gestartet wird; null = alles in Ordnung. */
    private static String skip(Context c, SharedPreferences p) {
        String until = p.getString("pauseUntil", "").trim();
        if (!until.isEmpty()) {
            long end = Plan.endOfDay(until);
            if (end > 0 && System.currentTimeMillis() < end) return "pausiert bis " + until;
        }
        if (p.getBoolean("needCharger", false) && !c.getSystemService(BatteryManager.class).isCharging()) {
            return "Handy lädt nicht";
        }
        if (p.getBoolean("needWifi", false)) {
            ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
            Network n = cm.getActiveNetwork();
            NetworkCapabilities nc = n == null ? null : cm.getNetworkCapabilities(n);
            if (nc == null || !nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "kein WLAN";
        }
        List<Integer> from = Plan.parseTimes(p.getString("quietFrom", ""));
        List<Integer> to = Plan.parseTimes(p.getString("quietTo", ""));
        if (from != null && to != null && !from.isEmpty() && !to.isEmpty()) {
            Calendar now = Calendar.getInstance();
            int m = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
            int a = from.get(0), b = to.get(0);
            boolean inside = a <= b ? (m >= a && m < b) : (m >= a || m < b);
            if (inside) return "Ruhezeit";
        }
        return null;
    }

    private static String name(Context c, String id) {
        for (String n : Routines.names(c)) if (Routines.id(c, n).equals(id)) return n;
        return "";
    }

    /** Für die Übersicht in der App. */
    static String state(Context c) {
        StringBuilder s = new StringBuilder();
        for (String id : sessions.keySet()) s.append("\n▶ Läuft jetzt: ").append(name(c, id));
        return s.toString();
    }

    private static void begin(Context c, String id, Object token, SharedPreferences p, List<String> apps) {
        handler.postAtTime(() -> step(c, id, token, p, apps, 0), token, SystemClock.uptimeMillis() + 700);
    }

    /** Öffnet eine App; ist gerade eine andere Routine dran, wird um wenige Sekunden verschoben. */
    private static void step(Context c, String id, Object token, SharedPreferences p, List<String> apps, int i) {
        if (sessions.get(id) != token) return; // abgebrochen
        long now = SystemClock.uptimeMillis();
        if (now < nextFree) {
            handler.postAtTime(() -> step(c, id, token, p, apps, i), token, nextFree);
            return;
        }
        nextFree = now + SLOT;
        open(c, apps.get(i));
        long wait = Math.max(5, p.getInt("seconds", 30)) * 1000L;
        boolean together = p.getBoolean("together", false);
        long gap = Math.max(1, p.getInt("gap", 5)) * 1000L;
        boolean random = p.getBoolean("random", false);
        if (i == apps.size() - 1) {
            handler.postAtTime(() -> end(c, id, token), token, now + wait);
            return;
        }
        long pause = wait;
        if (together) pause = gap;
        else if (random) {
            int mn = Math.max(1, p.getInt("randomMin", 5));
            int mx = Math.max(mn, p.getInt("randomMax", 15));
            pause = (mn * 60L + (long) (Math.random() * ((mx - mn) * 60L + 1))) * 1000; // je App zufällig
        }
        handler.postAtTime(() -> step(c, id, token, p, apps, i + 1), token, now + pause);
    }

    private static void open(Context c, String pkg) {
        Intent i = pkg.contains("://") ? new Intent(Intent.ACTION_VIEW, Uri.parse(pkg))
                : c.getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) return;
        if (pkg.contains("://")) i.putExtra("com.android.browser.create_new_tab", true); // neuer Tab (Chrome)
        try {
            c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(c, "AppStart: Kein Programm für " + pkg, Toast.LENGTH_LONG).show();
        }
    }

    /** Routine fertig; der Startbildschirm kommt erst, wenn keine andere mehr läuft. */
    private static void end(Context c, String id, Object token) {
        if (sessions.get(id) != token) return;
        sessions.remove(id);
        afterLeave(c);
    }

    private static void afterLeave(Context c) {
        if (sessions.isEmpty()) {
            home(c);
            handler.postDelayed(() -> hideOverlay(c), 1000);
        } else {
            updateOverlay(c);
        }
    }

    /** Bricht alle laufenden Routinen ab und geht zum Startbildschirm. */
    static void stopAll(Context context) {
        Context c = context.getApplicationContext();
        handler.removeCallbacksAndMessages(null);
        sessions.clear();
        home(c);
        handler.postDelayed(() -> hideOverlay(c), 1000);
    }

    /** Stoppt nur diese Routine; läuft sie nicht, passiert nichts. */
    static void stop(Context context, String id) {
        Object token = sessions.remove(id);
        if (token == null) return;
        handler.removeCallbacksAndMessages(token);
        afterLeave(context.getApplicationContext());
    }

    private static void home(Context c) {
        c.startActivity(new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
