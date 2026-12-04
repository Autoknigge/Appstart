package de.autoknigge.appstart;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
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
        Context c = context.getApplicationContext();
        if (stop != null) {
            if (!id.equals(running) && !queue.contains(id)) queue.add(id);
            return;
        }
        SharedPreferences p = Routines.prefs(c, id);
        List<String> apps = Plan.apps(p);
        if (apps.isEmpty()) return;
        running = id;
        if (!Settings.canDrawOverlays(c)) {
            Toast.makeText(c, "Appstart: Berechtigung „Über anderen Apps anzeigen“ fehlt", Toast.LENGTH_LONG).show();
            return;
        }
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
        stop.setText("Appstart stoppen");
        stop.setOnClickListener(v -> {
            queue.clear();
            finish(c);
        });
        c.getSystemService(WindowManager.class).addView(stop, lp);

        long wait = Math.max(5, p.getInt("seconds", 30)) * 1000L;
        boolean together = p.getBoolean("together", false);
        long gap = Math.max(1, p.getInt("gap", 5)) * 1000L;
        long delay = 700;
        for (String pkg : apps) {
            handler.postDelayed(() -> {
                Intent i = c.getPackageManager().getLaunchIntentForPackage(pkg);
                if (i != null) c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }, delay);
            delay += together ? gap : wait;
        }
        if (together) delay += wait; // alle gestartet, dann gemeinsam warten
        handler.postDelayed(() -> {
            c.startActivity(new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            handler.postDelayed(() -> finish(c), 1000);
        }, delay);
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
