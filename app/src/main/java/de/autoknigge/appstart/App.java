package de.autoknigge.appstart;

import android.app.Application;
import android.util.Log;

/** Merkt sich den letzten Absturz, damit er beim nächsten Start geteilt werden kann. */
public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Thread.UncaughtExceptionHandler next = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            getSharedPreferences("app", MODE_PRIVATE).edit()
                    .putString("crash", Log.getStackTraceString(error)).commit();
            if (next != null) next.uncaughtException(thread, error);
        });
    }
}
