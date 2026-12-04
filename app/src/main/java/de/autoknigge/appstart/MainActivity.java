package de.autoknigge.appstart;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.nfc.NfcAdapter;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONException;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.io.OutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.io.File;
import java.io.ByteArrayOutputStream;
import androidx.core.content.FileProvider;
import android.widget.ListView;
import android.widget.BaseAdapter;
import android.view.ViewGroup;
import android.view.View;
import android.view.Gravity;
import android.graphics.drawable.Drawable;
import android.content.pm.ApplicationInfo;
import android.content.ClipData;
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
    private TextView status;
    private LinearLayout chosen;
    private String pendingExport;
    private Button overlay, exact;
    private final List<String> selected = new ArrayList<>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(12), dp(12), dp(12), dp(12));
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(page);
        setContentView(scroll);
        selected.addAll(Plan.apps(Plan.prefs(this)));
        devices.addAll(Plan.prefs(this).getStringSet("btDevices", Collections.emptySet()));

        tile(page, "Routine: " + Routines.currentName(this), 0xFFD6E4FF);
        button("Routine wechseln", this::switchRoutine);
        button("Neue Routine", this::newRoutine);

        tile(page, "Apps", 0xFFD9F2D9);
        button("Apps auswählen", this::pickApps);
        chosen = new LinearLayout(this);
        chosen.setOrientation(LinearLayout.VERTICAL);
        box.addView(chosen);

        tile(page, "Zeitplan", 0xFFFFE5C2);
        text("Uhrzeiten täglich (z. B. 7:00, 18:30)");
        times = field(Plan.prefs(this).getString("times", ""), InputType.TYPE_CLASS_TEXT);
        text("Alle … Minuten (0 = aus)");
        minutes = field("" + Plan.prefs(this).getInt("minutes", 0), InputType.TYPE_CLASS_NUMBER);
        text("Zeitfenster von (z. B. 8:00, leer = ganztags)");
        from = field(Plan.prefs(this).getString("from", ""), InputType.TYPE_CLASS_TEXT);
        text("Zeitfenster bis (z. B. 20:00)");
        to = field(Plan.prefs(this).getString("to", ""), InputType.TYPE_CLASS_TEXT);
        text("Wochentage");
        LinearLayout week = new LinearLayout(this);
        String[] names = {"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};
        for (int i = 0; i < 7; i++) {
            days[i] = new CheckBox(this);
            days[i].setText(names[i]);
            days[i].setTextSize(12);
            days[i].setChecked((Plan.prefs(this).getInt("days", 127) & (1 << i)) != 0);
            week.addView(days[i], new LinearLayout.LayoutParams(0, -2, 1));
        }
        box.addView(week);

        tile(page, "Ablauf", 0xFFFFF3B8);
        together = toggle("Alle Apps direkt nacheinander öffnen", "together");
        text("Abstand beim direkten Öffnen in Sekunden (z. B. 5 bis 10)");
        gap = field("" + Plan.prefs(this).getInt("gap", 5), InputType.TYPE_CLASS_NUMBER);
        text("Wartezeit in Sekunden (je App bzw. nach dem gemeinsamen Öffnen, mindestens 5)");
        seconds = field("" + Plan.prefs(this).getInt("seconds", 30), InputType.TYPE_CLASS_NUMBER);

        tile(page, "Auslöser", 0xFFEADBFF);
        onBoot = toggle("Nach Handy-Neustart starten", "onBoot");
        btOn = toggle("Bei Bluetooth-Verbindung starten", "btOn");
        btOff = toggle("Bei Bluetooth-Trennung starten", "btOff");
        button("Bluetooth-Geräte auswählen", this::pickDevices);
        button("NFC-/RFID-Tag anlernen", this::learnTag);
        button("Angelernte Tags entfernen", () -> {
            Plan.prefs(this).edit().remove("tags").apply();
            toast("Tags dieser Routine entfernt");
        });
        text("Schnellkachel: Schnelleinstellungen bearbeiten und „Appstart starten“ hineinziehen. "
                + "Sie startet die angezeigte Routine.");

        tile(page, "Starten", 0xFFC8F0EC);
        active = toggle("Routine aktiv (alle automatischen Auslöser)", "active");
        button("Speichern", () -> save());
        button("Jetzt testen", () -> { if (save()) Runner.run(this, Routines.currentId(this)); });
        status = text("");
        text("Mehrere aktive Routinen laufen parallel; treffen sie zusammen, nacheinander.");

        tile(page, "Verwalten", 0xFFFFD9E3);
        button("Diese Routine teilen", () -> { if (save()) share(Routines.currentName(this)); });
        button("Diese Routine löschen", this::deleteRoutine);
        button("Alle Routinen exportieren", () -> { if (save()) exportRoutines(Routines.names(this)); });
        button("Routinen importieren", this::importRoutines);

        tile(page, "Hinweise und Rechtliches", 0xFFE6E8EC);
        overlay = button("Erlauben: Über anderen Apps anzeigen",
                () -> open(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
        exact = button("Erlauben: Wecker und Erinnerungen",
                () -> open(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM));
        text("Xiaomi/HyperOS: zusätzlich Autostart, „Pop-ups im Hintergrund“ und Akku „Keine Beschränkungen“ erlauben. "
                + "Bei gesperrtem Display (PIN) erscheinen die Apps nicht.");
        button("Datenschutz", () -> web("https://autoknigge.de/appstart/datenschutz.html"));
        button("Impressum", () -> web("https://autoknigge.de/impressum"));
        button("Eine Idee von autoknigge.de", () -> web("https://autoknigge.de"));
    }

    private void web(String url) {
        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    }

    /** Neue farbige Kachel; folgende Elemente landen darin. */
    private void tile(LinearLayout page, String title, int color) {
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(16));
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(18));
        box.setBackground(background);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(12);
        page.addView(box, lp);
        TextView head = text(title);
        head.setTextSize(19);
        head.setTypeface(Typeface.DEFAULT_BOLD);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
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
        chosen.removeAllViews();
        for (String pkg : selected) {
            try {
                ApplicationInfo info = pm.getApplicationInfo(pkg, 0);
                chosen.addView(appRow(new TextView(this), pm.getApplicationLabel(info), pm.getApplicationIcon(info)));
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
        if (chosen.getChildCount() == 0) {
            TextView none = new TextView(this);
            none.setText("Keine App ausgewählt");
            chosen.addView(none);
        }
        long next = Plan.next(Plan.prefs(this));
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
        List<Drawable> icons = new ArrayList<>();
        for (ResolveInfo r : found) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName()) || packages.contains(pkg)) continue;
            packages.add(pkg);
            labels.add(r.loadLabel(pm));
            icons.add(r.loadIcon(pm));
        }
        ListView list = new ListView(this);
        list.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return packages.size(); }
            @Override public Object getItem(int i) { return packages.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View old, ViewGroup parent) {
                CheckBox row = old != null ? (CheckBox) old : new CheckBox(MainActivity.this);
                row.setOnCheckedChangeListener(null);
                appRow(row, labels.get(i), icons.get(i));
                row.setChecked(selected.contains(packages.get(i)));
                row.setOnCheckedChangeListener((v, on) -> {
                    if (!on) selected.remove(packages.get(i));
                    else if (!selected.contains(packages.get(i))) selected.add(packages.get(i));
                });
                return row;
            }
        });
        new AlertDialog.Builder(this)
                .setTitle("Apps auswählen")
                .setView(list)
                .setPositiveButton("Fertig", null)
                .setOnDismissListener(d -> save())
                .show();
    }

    private TextView appRow(TextView row, CharSequence label, Drawable icon) {
        int size = Math.round(36 * getResources().getDisplayMetrics().density);
        icon.setBounds(0, 0, size, size);
        row.setText(label);
        row.setCompoundDrawablesRelative(icon, null, null, null);
        row.setCompoundDrawablePadding(size / 3);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(row instanceof CheckBox ? size / 3 : 0, size / 6, size / 3, size / 6);
        return row;
    }

    private void learnTag() {
        NfcAdapter nfc = NfcAdapter.getDefaultAdapter(this);
        if (nfc == null) { toast("Dieses Gerät hat kein NFC"); return; }
        if (!nfc.isEnabled()) {
            startActivity(new Intent(Settings.ACTION_NFC_SETTINGS));
            return;
        }
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setMessage("Tag jetzt an die Rückseite des Handys halten")
                .setNegativeButton("Abbrechen", null)
                .create();
        dialog.setOnDismissListener(d -> nfc.disableReaderMode(this));
        dialog.show();
        nfc.enableReaderMode(this, tag -> runOnUiThread(() -> {
            if (!dialog.isShowing()) return;
            Set<String> tags = new HashSet<>(Plan.prefs(this).getStringSet("tags", Collections.emptySet()));
            tags.add(NfcActivity.uid(tag));
            Plan.prefs(this).edit().putStringSet("tags", tags).apply();
            toast("Tag angelernt. Routine muss aktiv sein.");
            // erst Tag wegnehmen lassen, sonst löst er sofort aus
            new Handler(Looper.getMainLooper()).postDelayed(dialog::dismiss, 2000);
        }), NfcAdapter.FLAG_READER_NFC_A | NfcAdapter.FLAG_READER_NFC_B
                | NfcAdapter.FLAG_READER_NFC_F | NfcAdapter.FLAG_READER_NFC_V, null);
    }

    private void switchRoutine() {
        if (!save()) return;
        List<String> names = Routines.names(this);
        String[] labels = new String[names.size()];
        for (int i = 0; i < labels.length; i++) {
            boolean on = Routines.prefs(this, Routines.id(this, names.get(i))).getBoolean("active", false);
            labels[i] = names.get(i) + (on ? "  (aktiv)" : "");
        }
        new AlertDialog.Builder(this)
                .setTitle("Routinen")
                .setItems(labels, (d, i) -> {
                    Routines.select(this, names.get(i));
                    recreate();
                })
                .show();
    }

    private void newRoutine() {
        if (!save()) return;
        EditText name = new EditText(this);
        name.setHint("Name, z. B. Auto");
        new AlertDialog.Builder(this)
                .setTitle("Neue Routine")
                .setView(name)
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Anlegen", (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.isEmpty() || Routines.names(this).contains(n)) {
                        toast("Bitte einen neuen Namen eingeben");
                        return;
                    }
                    Routines.create(this, n);
                    recreate();
                })
                .show();
    }

    private void deleteRoutine() {
        String name = Routines.currentName(this);
        new AlertDialog.Builder(this)
                .setMessage("„" + name + "“ löschen?")
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Löschen", (d, w) -> {
                    Routines.delete(this, name);
                    recreate();
                })
                .show();
    }

    private void share(String name) {
        try {
            File dir = new File(getCacheDir(), "share");
            dir.mkdirs();
            File file = new File(dir, "Appstart-Routine.json");
            Files.write(file.toPath(), Routines.export(this, Collections.singletonList(name))
                    .getBytes(StandardCharsets.UTF_8));
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".files", file);
            Intent send = new Intent(Intent.ACTION_SEND)
                    .setType("application/json")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            send.setClipData(ClipData.newRawUri("", uri));
            startActivity(Intent.createChooser(send, "Routine teilen"));
        } catch (IOException | JSONException e) {
            toast("Teilen fehlgeschlagen");
        }
    }

    private void exportRoutines(List<String> names) {
        if (names.isEmpty()) { toast("Noch keine Routine gespeichert"); return; }
        try {
            pendingExport = Routines.export(this, names);
        } catch (JSONException e) { toast("Export fehlgeschlagen"); return; }
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/json")
                .putExtra(Intent.EXTRA_TITLE, "Appstart-Routinen.json"), 2);
    }

    private void importRoutines() {
        // */*, weil manche Dateimanager .json nicht als JSON erkennen
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*"), 3);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        try {
            if (request == 2) {
                // Inhalt neu erzeugen, falls die Activity zwischendurch neu gestartet wurde
                String json = pendingExport != null ? pendingExport : Routines.export(this, Routines.names(this));
                try (OutputStream out = getContentResolver().openOutputStream(data.getData(), "wt")) {
                    out.write(json.getBytes(StandardCharsets.UTF_8));
                }
                toast("Exportiert");
            } else if (request == 3) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                try (InputStream in = getContentResolver().openInputStream(data.getData())) {
                    byte[] part = new byte[4096];
                    for (int n; (n = in.read(part)) > 0; ) {
                        buffer.write(part, 0, n);
                        if (buffer.size() > 1000000) throw new IOException("Datei zu groß");
                    }
                }
                int count = Routines.importAll(this, new String(buffer.toByteArray(), StandardCharsets.UTF_8));
                toast(count + " Routine(n) importiert. Zum Aktivieren laden.");
            }
        } catch (IOException | JSONException | SecurityException e) {
            toast("Datei konnte nicht verarbeitet werden");
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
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
