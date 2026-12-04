package de.autoknigge.appstart;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.text.format.DateFormat;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {
    private LinearLayout box;
    private EditText times, minutes, from, to, seconds, gap;
    private Switch active, together, onBoot, btOn, btOff;
    private final CheckBox[] days = new CheckBox[7];
    private final Set<String> devices = new HashSet<>();
    private TextView chosen, status;
    private Button overlay, exact;
    private final List<String> selected = new ArrayList<>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 40, 40, 40);
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(box);
        setContentView(scroll);

        selected.addAll(Plan.apps(this));
        button("Apps auswählen", this::pickApps);
        chosen = text("");
        text("Uhrzeiten täglich (z. B. 7:00, 18:30)");
        times = field(Plan.prefs(this).getString("times", ""), InputType.TYPE_CLASS_TEXT);
        text("Alle … Minuten (0 = aus)");
        minutes = field("" + Plan.prefs(this).getInt("minutes", 0), InputType.TYPE_CLASS_NUMBER);
        text("Zeitfenster von (z. B. 8:00, leer = ganztags)");
        from = field(Plan.prefs(this).getString("from", ""), InputType.TYPE_CLASS_TEXT);
        text("Zeitfenster bis (z. B. 20:00)");
        to = field(Plan.prefs(this).getString("to", ""), InputType.TYPE_CLASS_TEXT);
        together = new Switch(this);
        together.setText("Alle Apps direkt nacheinander öffnen ");
        together.setChecked(Plan.prefs(this).getBoolean("together", false));
        box.addView(together);
        text("Abstand beim direkten Öffnen in Sekunden (z. B. 5 bis 10)");
        gap = field("" + Plan.prefs(this).getInt("gap", 5), InputType.TYPE_CLASS_NUMBER);
        text("Wartezeit in Sekunden (je App bzw. nach dem gemeinsamen Öffnen, mindestens 5)");
        seconds = field("" + Plan.prefs(this).getInt("seconds", 30), InputType.TYPE_CLASS_NUMBER);
        active = new Switch(this);
        active.setText("Zeitplan aktiv");
        active.setChecked(Plan.prefs(this).getBoolean("active", false));
        box.addView(active);
        text("Wochentage (gilt für alle automatischen Auslöser)");
        LinearLayout week = new LinearLayout(this);
        String[] names = {"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};
        for (int i = 0; i < 7; i++) {
            days[i] = new CheckBox(this);
            days[i].setText(names[i]);
            days[i].setChecked((Plan.prefs(this).getInt("days", 127) & (1 << i)) != 0);
            week.addView(days[i], new LinearLayout.LayoutParams(0, -2, 1));
        }
        box.addView(week);
        onBoot = toggle("Nach Handy-Neustart starten", "onBoot");
        btOn = toggle("Bei Bluetooth-Verbindung starten", "btOn");
        btOff = toggle("Bei Bluetooth-Trennung starten", "btOff");
        devices.addAll(Plan.prefs(this).getStringSet("btDevices", Collections.emptySet()));
        button("Bluetooth-Geräte auswählen", this::pickDevices);
        button("Speichern", () -> save());
        text("Schnellkachel: Schnelleinstellungen bearbeiten und „Appstart starten“ hineinziehen.");
        button("Jetzt testen", () -> { if (save()) Runner.run(this); });
        status = text("");
        overlay = button("Erlauben: Über anderen Apps anzeigen",
                () -> open(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
        exact = button("Erlauben: Wecker und Erinnerungen",
                () -> open(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM));
        text("Xiaomi/HyperOS: zusätzlich Autostart, „Pop-ups im Hintergrund“ und Akku „Keine Beschränkungen“ erlauben. "
                + "Bei gesperrtem Display (PIN) erscheinen die Apps nicht.");
        button("Eine Idee von autoknigge.de", () ->
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://autoknigge.de"))));
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean needExact = android.os.Build.VERSION.SDK_INT >= 31
                && !getSystemService(AlarmManager.class).canScheduleExactAlarms();
        overlay.setVisibility(Settings.canDrawOverlays(this) ? Button.GONE : Button.VISIBLE);
        exact.setVisibility(needExact ? Button.VISIBLE : Button.GONE);
        Plan.schedule(this);
        refresh();
    }

    private void open(String action) {
        startActivity(new Intent(action, Uri.parse("package:" + getPackageName())));
    }

    private boolean save() {
        String t = times.getText().toString().trim();
        String f = from.getText().toString().trim();
        String u = to.getText().toString().trim();
        if (Plan.parseTimes(t) == null || Plan.parseTimes(f) == null || Plan.parseTimes(u) == null) {
            Toast.makeText(this, "Uhrzeit bitte als 7:00, 18:30", Toast.LENGTH_LONG).show();
            return false;
        }
        Plan.prefs(this).edit()
                .putString("apps", String.join(",", selected))
                .putString("times", t)
                .putInt("minutes", number(minutes, 0))
                .putString("from", f)
                .putString("to", u)
                .putBoolean("together", together.isChecked())
                .putInt("seconds", Math.max(5, number(seconds, 30)))
                .putInt("gap", Math.max(1, number(gap, 5)))
                .putInt("days", dayMask())
                .putBoolean("onBoot", onBoot.isChecked())
                .putBoolean("btOn", btOn.isChecked())
                .putBoolean("btOff", btOff.isChecked())
                .putStringSet("btDevices", new HashSet<>(devices))
                .putBoolean("active", active.isChecked())
                .apply();
        Plan.schedule(this);
        refresh();
        return true;
    }

    private void refresh() {
        PackageManager pm = getPackageManager();
        StringBuilder names = new StringBuilder();
        for (String pkg : selected) {
            try {
                names.append("• ").append(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0))).append('\n');
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
        chosen.setText(names.length() == 0 ? "Keine App ausgewählt" : names.toString().trim());
        long next = Plan.next(this);
        status.setText(next == 0 ? "Kein Lauf geplant"
                : "Nächster Lauf: " + DateFormat.format("dd.MM. HH:mm", next));
    }

    private void pickApps() {
        PackageManager pm = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = pm.queryIntentActivities(launcher, 0);
        found.sort((a, b) -> a.loadLabel(pm).toString().compareToIgnoreCase(b.loadLabel(pm).toString()));
        List<String> packages = new ArrayList<>();
        List<CharSequence> labels = new ArrayList<>();
        for (ResolveInfo r : found) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName()) || packages.contains(pkg)) continue;
            packages.add(pkg);
            labels.add(r.loadLabel(pm));
        }
        boolean[] checked = new boolean[packages.size()];
        for (int i = 0; i < checked.length; i++) checked[i] = selected.contains(packages.get(i));
        new AlertDialog.Builder(this)
                .setTitle("Apps auswählen")
                .setMultiChoiceItems(labels.toArray(new CharSequence[0]), checked, (d, i, on) -> {
                    if (on) selected.add(packages.get(i));
                    else selected.remove(packages.get(i));
                })
                .setPositiveButton("Fertig", null)
                .setOnDismissListener(d -> save())
                .show();
    }

    private Switch toggle(String label, String key) {
        Switch s = new Switch(this);
        s.setText(label);
        s.setChecked(Plan.prefs(this).getBoolean(key, false));
        box.addView(s);
        return s;
    }

    private int dayMask() {
        int mask = 0;
        for (int i = 0; i < 7; i++) if (days[i].isChecked()) mask |= 1 << i;
        return mask;
    }

    private void pickDevices() {
        if (android.os.Build.VERSION.SDK_INT >= 31 && checkSelfPermission(
                android.Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT}, 1);
            return; // nach dem Erlauben erneut tippen
        }
        BluetoothAdapter adapter = getSystemService(BluetoothManager.class).getAdapter();
        List<BluetoothDevice> bonded = adapter == null
                ? new ArrayList<>() : new ArrayList<>(adapter.getBondedDevices());
        if (bonded.isEmpty()) {
            Toast.makeText(this, "Keine gekoppelten Geräte (Bluetooth eingeschaltet?)", Toast.LENGTH_LONG).show();
            return;
        }
        CharSequence[] labels = new CharSequence[bonded.size()];
        boolean[] checked = new boolean[bonded.size()];
        for (int i = 0; i < labels.length; i++) {
            String name = bonded.get(i).getName();
            labels[i] = name != null ? name : bonded.get(i).getAddress();
            checked[i] = devices.contains(bonded.get(i).getAddress());
        }
        new AlertDialog.Builder(this)
                .setTitle("Bluetooth-Geräte")
                .setMultiChoiceItems(labels, checked, (d, i, on) -> {
                    if (on) devices.add(bonded.get(i).getAddress());
                    else devices.remove(bonded.get(i).getAddress());
                })
                .setPositiveButton("Fertig", null)
                .setOnDismissListener(d -> save())
                .show();
    }

    private static int number(EditText e, int fallback) {
        try {
            return Integer.parseInt(e.getText().toString().trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private TextView text(String s) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setPadding(0, 24, 0, 8);
        box.addView(v);
        return v;
    }

    private EditText field(String value, int type) {
        EditText e = new EditText(this);
        e.setInputType(type);
        e.setText(value);
        box.addView(e);
        return e;
    }

    private Button button(String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(v -> action.run());
        box.addView(b);
        return b;
    }
}
