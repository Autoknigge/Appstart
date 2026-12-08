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
import java.util.ArrayDeque;
import java.util.List;

/**
 * Öffnet die Apps nacheinander und geht danach zum Startbildschirm.
 * Der sichtbare Stopp-Knopf (Overlay) erlaubt den Start aus dem Hintergrund und hält den Prozess aktiv.
 */
final class Runner {
    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static Button stop;
    private static String running;
    private static final ArrayDeque<String> queue = new ArrayDeque<>();

    /** Läuft schon eine Routine, wird die nächste hinten angestellt. */
    static void run(Context context, String id) {
        run(context, id, false, 0);
    }

    /** force = von Hand gestartet (Test, Kachel, Widget, NFC): keine Bedingungen. */
    static void run(Context context, String id, boolean force) {
        run(context, id, force, 0);
    }

    private static void run(Context context, String id, boolean force, int tries) {
        Context c = context.getApplicationContext();
        if (stop != null) {
            if (!id.equals(running) && !queue.contains(id)) queue.add(id);
            return;
        }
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
        running = id;
        History.add(c, "▶ " + name(c, id));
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
        stop.setText("AppStart stoppen");
        stop.setOnClickListener(v -> {
            queue.clear();
            finish(c);
        });
        c.getSystemService(WindowManager.class).addView(stop, lp);

        String name = name(c, id);
        stop.setText("Stopp: " + name);
        LocationManager location = c.getSystemService(LocationManager.class);
        if (p.getBoolean("needLocation", false) && !location.isLocationEnabled()) {
            stop.setText("Standort einschalten (Antippen bricht ab)");
            c.startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            waitForLocation(c, p, apps, location, name, 30);
        } else {
            openApps(c, p, apps);
        }
    }

    /** Alle 2 s prüfen; nach einer Minute geht es auch ohne Standort weiter. */
    private static void waitForLocation(Context c, SharedPreferences p, List<String> apps,
                                        LocationManager location, String name, int tries) {
        handler.postDelayed(() -> {
            if (location.isLocationEnabled() || tries <= 0) {
                stop.setText("Stopp: " + name);
                openApps(c, p, apps);
            } else {
                waitForLocation(c, p, apps, location, name, tries - 1);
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
        if (running == null) return "";
        StringBuilder s = new StringBuilder("\n▶ Läuft jetzt: " + name(c, running));
        for (String id : queue) s.append("\n⏳ Wartet auf den Start: ").append(name(c, id));
        return s.toString();
    }

    private static void openApps(Context c, SharedPreferences p, List<String> apps) {
        long wait = Math.max(5, p.getInt("seconds", 30)) * 1000L;
        boolean together = p.getBoolean("together", false);
        long gap = Math.max(1, p.getInt("gap", 5)) * 1000L;
        boolean random = p.getBoolean("random", false);
        long delay = 700;
        for (String pkg : apps) {
            handler.postDelayed(() -> {
                Intent i = pkg.contains("://") ? new Intent(Intent.ACTION_VIEW, Uri.parse(pkg))
                        : c.getPackageManager().getLaunchIntentForPackage(pkg);
                if (i == null) return;
                if (pkg.contains("://")) i.putExtra("com.android.browser.create_new_tab", true); // neuer Tab (Chrome)
                try {
                    c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(c, "AppStart: Kein Programm für " + pkg, Toast.LENGTH_LONG).show();
                }
            }, delay);
            if (together) delay += gap;
            else if (random) {
                int mn = Math.max(1, p.getInt("randomMin", 5));
                int mx = Math.max(mn, p.getInt("randomMax", 15));
                delay += (mn * 60L + (long) (Math.random() * ((mx - mn) * 60L + 1))) * 1000; // je App zufällig
            } else delay += wait;
        }
        if (random && !together) delay += wait;
        if (together) delay += wait; // alle gestartet, dann gemeinsam warten
        handler.postDelayed(() -> {
            c.startActivity(new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            handler.postDelayed(() -> finish(c), 1000);
        }, delay);
    }

    /** Bricht laufende und wartende Routinen ab und geht zum Startbildschirm. */
    static void stopAll(Context context) {
        queue.clear();
        Context c = context.getApplicationContext();
        if (stop == null) home(context);
        else abort(c);
    }

    /** Stoppt nur diese Routine; läuft sie nicht, passiert nichts. */
    static void stop(Context context, String id) {
        queue.remove(id);
        if (stop != null && id.equals(running)) abort(context.getApplicationContext());
    }

    private static void abort(Context c) {
        handler.removeCallbacksAndMessages(null);
        home(c);
        handler.postDelayed(() -> finish(c), 1000);
    }

    private static void home(Context c) {
        c.startActivity(new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private static void finish(Context c) {
        handler.removeCallbacksAndMessages(null);
        if (stop != null) c.getSystemService(WindowManager.class).removeView(stop);
        stop = null;
        running = null;
        String next = queue.poll();
        if (next != null) handler.post(() -> run(c, next));
    }
}
