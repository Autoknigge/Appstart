package de.autoknigge.appstart;

import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.Toast;
import java.util.List;

/**
 * Öffnet die Apps nacheinander und geht danach zum Startbildschirm.
 * Der sichtbare Stopp-Knopf (Overlay) erlaubt den Start aus dem Hintergrund und hält den Prozess aktiv.
 */
final class Runner {
    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static Button stop;

    static void run(Context context) {
        Context c = context.getApplicationContext();
        List<String> apps = Plan.apps(c);
        if (stop != null || apps.isEmpty()) return;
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
        stop.setOnClickListener(v -> finish(c));
        c.getSystemService(WindowManager.class).addView(stop, lp);

        long wait = Math.max(5, Plan.prefs(c).getInt("seconds", 30)) * 1000L;
        boolean together = Plan.prefs(c).getBoolean("together", false);
        long gap = Math.max(1, Plan.prefs(c).getInt("gap", 5)) * 1000L;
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
    }
}
