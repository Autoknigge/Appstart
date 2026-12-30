package de.autoknigge.appstart;

import android.app.Activity;
import android.nfc.tech.NdefFormatable;
import android.nfc.tech.Ndef;
import android.nfc.Tag;
import android.nfc.NdefRecord;
import android.nfc.NdefMessage;
import android.nfc.FormatException;
import android.widget.ToggleButton;
import android.graphics.Color;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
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
import android.graphics.PorterDuff;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.text.format.DateFormat;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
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
    // Markenfarben der autoknigge-Apps (wie Solarprognose)
    private static final int FOREST = 0xFF0B2A21;
    private static final int GOLD = 0xFFE3B341;
    private static final int LIGHT = 0xFFEAF2EE;
    private static final int DARK = 0xFF000000;
    private static final int ORANGE = 0xFFEC9006;
    private static final int ORANGE_END = 0xFFDC6601;
    private static final int GREEN = 0xFF276221;
    private static final int GREEN_END = 0xFF5BB450;
    private LinearLayout box;
    private EditText quietFrom, quietTo, pauseUntil;
    private ToggleButton needCharger, needWifi, waitCall;
    private EditText times, minutes, from, to, seconds, gap, links, stopTimes, randomMin, randomMax;
    private ToggleButton active, together, onBoot, btOn, btOff, needLocation, stopBtOn, stopBtOff, stopAtEnd, random;
    private final ToggleButton[] days = new ToggleButton[7];
    private LinearLayout week, monthBox, yearBox;
    private EditText monthDay, date;
    private Button repeatButton, setup;
    private int repeat;
    private int ink = LIGHT;
    private boolean setupOpened;
    private static boolean setupShown;
    private final Set<String> devices = new HashSet<>();
    private TextView status, overview;
    private Button saveButton, appsButton;
    private boolean saving;
    private com.google.android.gms.ads.AdView adView;
    private LinearLayout root;
    private String baseline = "";
    private String lastSnap = "", autoFailed = "";
    private long lastChange = 0;
    private LinearLayout chosen;
    private String pendingExport;
    private final List<String> selected = new ArrayList<>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = new LinearLayout(this);
        root = page;
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(12), dp(12), dp(12), dp(12));
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(FOREST);
        scroll.addView(page);
        LinearLayout frame = new LinearLayout(this);
        frame.setOrientation(LinearLayout.VERTICAL);
        frame.setFitsSystemWindows(true);
        frame.setBackgroundColor(FOREST);
        frame.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(frame);
        adView = Ads.attach(this, frame);
        ImageView header = new ImageView(this);
        header.setImageResource(R.drawable.header);
        header.setAdjustViewBounds(true);
        header.setContentDescription("AppStart");
        header.setBackground(round(FOREST, 0xFF2B5848, 18));
        header.setClipToOutline(true);
        LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(-1, -2);
        headerParams.bottomMargin = dp(12);
        FrameLayout banner = new FrameLayout(this);
        banner.addView(header, new FrameLayout.LayoutParams(-1, -2));
        TextView version = new TextView(this);
        version.setTextColor(GOLD);
        version.setTextSize(10);
        version.setTypeface(Typeface.DEFAULT_BOLD);
        try {
            version.setText(String.valueOf(getPackageManager()
                    .getPackageInfo(getPackageName(), 0).getLongVersionCode()));
        } catch (PackageManager.NameNotFoundException ignored) { }
        banner.addView(version, new FrameLayout.LayoutParams(-2, -2));
        // Lage relativ zum Logo (1234 x 352)
        banner.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            version.setTranslationX((r - l) * 0.068f);
            version.setTranslationY((b - t) * 0.40f);
        });
        page.addView(banner, headerParams);
        selected.addAll(Plan.apps(Plan.prefs(this)));
        devices.addAll(Plan.prefs(this).getStringSet("btDevices", Collections.emptySet()));

        tile(page, "Routinen", 0xFF123A2E, 0xFF2B5848, LIGHT);
        addTimedSwitch();
        active = new ToggleButton(this); // nicht sichtbar; der Schalter ist der Quadrat-Button
        active.setChecked(Plan.prefs(this).getBoolean("active", false));
        LinearLayout squares = new LinearLayout(this);
        box.addView(squares);
        String cur = Routines.currentName(this);
        square(squares, "Bearbeite\nRoutine\n" + (cur.length() > 12 ? cur.substring(0, 11) + "…" : cur), this::switchRoutine);
        Button[] activeBtn = new Button[1];
        activeBtn[0] = square(squares, "", () -> {
            active.setChecked(!active.isChecked());
            if (!save()) active.setChecked(!active.isChecked()); // wirkt sofort; bei Fehler zurück
            styleActive(activeBtn[0]);
        });
        styleActive(activeBtn[0]);
        square(squares, "＋\nNeue\nRoutine", this::newRoutine);
        LinearLayout squares2 = new LinearLayout(this);
        box.addView(squares2);
        square(squares2, "✕\nRoutine\nlöschen", this::deleteRoutine);
        square(squares2, "📋\nRoutine\nkopieren", this::copyRoutine);
        square(squares2, "📤\nRoutine\nteilen", () -> { if (save()) share(Routines.currentName(this)); });
        LinearLayout squares3 = new LinearLayout(this);
        box.addView(squares3);
        square(squares3, "💾\nAlle\nexportieren", () -> { if (save()) exportRoutines(Routines.names(this)); });
        square(squares3, "📥\nRoutinen\nimportieren", this::importRoutines);
        square(squares3, "🕘\nVerlauf\nanzeigen", this::showHistory);
        overview = text("");

        tile(page, "", 0xFFD47E30, 0xFFFFB27A, DARK);
        saveButton = button("Speichern", () -> { });
        saveButton.setOnClickListener(v -> {
            buzz(v);
            saving = true;
            spin(saveButton, "Speichere …", () -> saving, 0);
            saveButton.postDelayed(() -> {
                saving = false;
                if (!save()) { // Fehler wird als Hinweis angezeigt
                    saveButton.setText("Speichern");
                    return;
                }
                saveButton.setText("✓ Gespeichert");
                toast("Gespeichert");
                Ads.showInter(this);
                saveButton.postDelayed(() -> { if (!dirty()) saveButton.setText("Speichern"); }, 2500);
            }, 900);
        });
        button("Testen: " + cur, () -> { if (save()) Runner.run(this, Routines.currentId(this), true); });
        status = text("");
        text("Mehrere aktive Routinen laufen unabhängig nebeneinander; zwei App-Starts liegen mindestens 4 Sekunden auseinander.");

        tile(page, "Apps", GREEN, 0xFF5BB450, Color.WHITE);
        appsButton = button("Apps auswählen", this::pickApps);
        chosen = new LinearLayout(this);
        chosen.setOrientation(LinearLayout.VERTICAL);
        box.addView(chosen);
        text("Webseiten und YouTube-Kanäle (eine Adresse je Zeile)");
        links = field(Plan.prefs(this).getString("links", ""),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        links.setHint("youtube.com/@Kanalname");
        links.setHintTextColor(0xB3FFFFFF);

        tile(page, "Zeitplan", ORANGE, 0xFFFFC266, DARK);
        text("Uhrzeiten täglich (z. B. 7:00, 18:30)");
        times = field(Plan.prefs(this).getString("times", ""), InputType.TYPE_CLASS_TEXT);
        text("Alle … Minuten (0 = aus)");
        minutes = field("" + Plan.prefs(this).getInt("minutes", 0), InputType.TYPE_CLASS_NUMBER);
        random = toggle("Zufälliger Abstand (ersetzt „Alle … Minuten“; ohne „schnell hintereinander“ öffnet jede App/Webseite zu eigener Zufallszeit)", "random");
        text("Frühestens nach … Minuten");
        randomMin = field("" + Plan.prefs(this).getInt("randomMin", 5), InputType.TYPE_CLASS_NUMBER);
        text("Spätestens nach … Minuten");
        randomMax = field("" + Plan.prefs(this).getInt("randomMax", 15), InputType.TYPE_CLASS_NUMBER);
        text("Zeitfenster von (z. B. 8:00, leer = ganztags)");
        from = field(Plan.prefs(this).getString("from", ""), InputType.TYPE_CLASS_TEXT);
        text("Zeitfenster bis (z. B. 20:00)");
        to = field(Plan.prefs(this).getString("to", ""), InputType.TYPE_CLASS_TEXT);
        text("Wiederholung (gilt für alle Auslöser)");
        repeat = Plan.prefs(this).getInt("repeat", 0);
        repeatButton = button("", this::pickRepeat);
        week = new LinearLayout(this);
        String[] names = {"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};
        for (int i = 0; i < 7; i++) {
            ToggleButton b = new ToggleButton(this);
            b.setText(names[i]);
            b.setTextOn(names[i]);
            b.setTextOff(names[i]);
            b.setAllCaps(false);
            b.setPadding(0, 0, 0, 0);
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setOnCheckedChangeListener((v, on) -> {
                v.setBackground(on ? framed(0xFF2E8B2E, 0xFF5BB450, 10) : framed(0xFFB3261E, 0xFFE0503F, 10));
                v.setTextColor(Color.WHITE);
            });
            b.setBackground(framed(0xFFB3261E, 0xFFE0503F, 10));
            b.setTextColor(Color.WHITE);
            b.setChecked((Plan.prefs(this).getInt("days", 127) & (1 << i)) != 0);
            b.setOnClickListener(this::buzz);
            days[i] = b;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1);
            lp.setMargins(dp(2), 0, dp(2), 0);
            week.addView(b, lp);
        }
        box.addView(week);
        LinearLayout tile = box;
        monthBox = box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        text("Tag im Monat (1 bis 31; in kurzen Monaten der letzte Tag)");
        monthDay = field("" + Plan.prefs(this).getInt("monthDay", 1), InputType.TYPE_CLASS_NUMBER);
        tile.addView(monthBox);
        yearBox = box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        text("Datum im Jahr (z. B. 24.12.)");
        date = field(Plan.prefs(this).getString("date", ""), InputType.TYPE_CLASS_TEXT);
        tile.addView(yearBox);
        box = tile;
        showRepeat();

        tile(page, "Ablauf", GREEN, 0xFF5BB450, Color.WHITE);
        together = toggle("Apps schnell hintereinander starten (ohne Pause je App)", "together");
        needLocation = toggle("Vor dem Start prüfen, ob der Standort an ist (z. B. Blitzer-App)", "needLocation");
        TextView gapText = text("Sekunden zwischen den App-Starts (z. B. 5–10)");
        gap = field("" + Plan.prefs(this).getInt("gap", 5), InputType.TYPE_CLASS_NUMBER);
        together.setOnCheckedChangeListener((v, on) -> {
            gapText.setVisibility(on ? View.VISIBLE : View.GONE);
            gap.setVisibility(on ? View.VISIBLE : View.GONE);
        });
        gapText.setVisibility(together.isChecked() ? View.VISIBLE : View.GONE);
        gap.setVisibility(together.isChecked() ? View.VISIBLE : View.GONE);
        text("Wartezeit (mind. 5 sek)");
        seconds = field("" + Plan.prefs(this).getInt("seconds", 30), InputType.TYPE_CLASS_NUMBER);
        text("Normal: Pause nach jeder App.\nBei „schnell hintereinander“ oder Zufallsabstand: Pause nach der letzten App der Routine.\nDanach: Startbildschirm.");

        tile(page, "Bedingungen", GREEN, 0xFF5BB450, Color.WHITE);
        needCharger = toggle("Nur starten, wenn das Handy lädt", "needCharger");
        needWifi = toggle("Nur starten, wenn WLAN verbunden ist", "needWifi");
        waitCall = toggle("Bei laufendem Anruf bis zu 10 Minuten warten", "waitCall");
        text("Ruhezeit: nicht starten von (z. B. 22:00)");
        quietFrom = field(Plan.prefs(this).getString("quietFrom", ""), InputType.TYPE_CLASS_TEXT);
        text("bis (z. B. 06:00)");
        quietTo = field(Plan.prefs(this).getString("quietTo", ""), InputType.TYPE_CLASS_TEXT);
        text("Pausieren bis einschließlich (z. B. 31.12.2026, leer = nicht pausiert)");
        pauseUntil = field(Plan.prefs(this).getString("pauseUntil", ""), InputType.TYPE_CLASS_TEXT);
        text("Gilt für automatische Starts. „Jetzt testen“, Kachel, Widget und NFC starten immer.");

        tile(page, "Auslöser", GREEN, 0xFF5BB450, Color.WHITE);
        onBoot = toggle("Nach Handy-Neustart starten", "onBoot");
        btOn = toggle("Bei Bluetooth-Verbindung starten", "btOn");
        btOff = toggle("Bei Bluetooth-Trennung starten", "btOff");
        button("Bluetooth-Geräte auswählen", this::pickDevices);
        button("NFC-/RFID-Tag anlernen (Starten)", () -> chooseTagScope(false));
        button("Tags dieser Routine entfernen", () -> {
            Plan.prefs(this).edit().remove("tags").remove("stopTags").apply();
            getSharedPreferences("app", MODE_PRIVATE).edit().remove("stopTags").remove("tags").apply();
            toast("Tags dieser Routine und Tags „für alle“ entfernt");
        });
        text("Optional, Start mit einem Tipp: Zweimal vom oberen Bildschirmrand nach unten wischen, "
                + "die Symbole bearbeiten und „AppStart starten“ dazuziehen. "
                + "Das Symbol startet die angezeigte Routine.");

        tile(page, "Stoppen", GREEN, 0xFF5BB450, Color.WHITE);
        stopBtOn = toggle("Bei Bluetooth-Verbindung stoppen", "stopBtOn");
        stopBtOff = toggle("Bei Bluetooth-Trennung stoppen", "stopBtOff");
        stopAtEnd = toggle("Am Ende des Zeitfensters stoppen", "stopAtEnd");
        text("Stopp-Uhrzeiten täglich (z. B. 18:00)");
        stopTimes = field(Plan.prefs(this).getString("stopTimes", ""), InputType.TYPE_CLASS_TEXT);
        button("Stopp-Tag anlernen", () -> chooseTagScope(true));
        text("Bluetooth nutzt die unter „Auslöser“ gewählten Geräte. Auch das Symbol „AppStart stoppen“ "
                + "in den Schnelleinstellungen stoppt alles. Apps werden nicht beendet.");

        tile(page, "Hinweise und Rechtliches", 0xFF123A2E, 0xFF2B5848, LIGHT);
        setup = button("Einrichtung prüfen", this::showSetup);
        button("Werbe-Einstellungen", () -> Ads.privacyOptions(this));
        button("Datenschutz", () -> web("https://autoknigge.de/appstart/datenschutz.html"));
        button("Impressum", () -> web("https://autoknigge.de/impressum"));
        button("Eine Idee von autoknigge.de", () -> web("https://autoknigge.de"));

        baseline = snapshot();
        watchChanges();
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::confirmExit);
        }
    }

    /** Alle Eingaben als Text, um Änderungen seit dem letzten Speichern zu erkennen. */
    private String snapshot() {
        StringBuilder sb = new StringBuilder();
        collect(root, sb);
        return sb.append(selected).append(devices).append(repeat).append(active.isChecked()).toString();
    }

    private void collect(View v, StringBuilder sb) {
        if (v instanceof EditText) sb.append('|').append(((EditText) v).getText());
        else if (v instanceof android.widget.CompoundButton) sb.append(((android.widget.CompoundButton) v).isChecked() ? '1' : '0');
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), sb);
        }
    }

    private boolean dirty() {
        return !snapshot().equals(baseline);
    }

    /** Speichern-Knopf rot, solange etwas nicht gespeichert ist. */
    private void watchChanges() {
        saveButton.postDelayed(new Runnable() {
            @Override
            public void run() {
                boolean d = dirty();
                if (saving) { // Sanduhr läuft, Knopf nicht überschreiben
                    saveButton.postDelayed(this, 400);
                    return;
                }
                // Automatisch speichern, wenn 2 Sekunden lang nichts mehr geändert wurde und alles gültig ist
                String now = snapshot();
                long t = android.os.SystemClock.uptimeMillis();
                if (!now.equals(lastSnap)) {
                    lastSnap = now;
                    lastChange = t;
                } else if (d && t - lastChange >= 2000 && !now.equals(autoFailed)) {
                    if (autoSave()) {
                        d = false;
                        saveButton.setText("✓ Automatisch gespeichert");
                        saveButton.postDelayed(() -> { if (!dirty()) saveButton.setText("Speichern"); }, 2500);
                    } else {
                        autoFailed = now; // erst nach der nächsten Änderung wieder versuchen
                    }
                }
                saveButton.setBackground(d ? framed(0xFFC62828, 0xFFE53935, 14) : orange());
                saveButton.setTextColor(d ? Color.WHITE : DARK);
                if (d) saveButton.setText("Speichern (nicht gespeichert)");
                else if (saveButton.getText().toString().startsWith("Speichern (")) saveButton.setText("Speichern");
                saveButton.postDelayed(this, 400);
            }
        }, 400);
    }

    private void confirmExit() {
        if (!dirty() || autoSave()) {
            finish();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Nicht gespeichert")
                .setMessage("Die Änderungen an dieser Routine sind noch nicht gespeichert.")
                .setPositiveButton("Speichern", (d, w) -> { if (save()) finish(); })
                .setNegativeButton("Verwerfen", (d, w) -> finish())
                .setNeutralButton("Zurück", null)
                .show();
    }

    @Override
    protected void onPause() {
        if (saveButton != null && !saving && dirty()) autoSave();
        if (adView != null) adView.pause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (adView != null) adView.destroy();
        super.onDestroy();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        confirmExit();
    }

    private void web(String url) {
        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    }

    /** Neue Kachel mit Verlauf wie in den anderen autoknigge-Apps. */
    private void tile(LinearLayout page, String title, int color, int line, int textColor) {
        ink = textColor;
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        float darken = textColor == DARK ? 0.8f : 0.6f;
        int end = Color.rgb((int) (Color.red(color) * darken), (int) (Color.green(color) * darken),
                (int) (Color.blue(color) * darken));
        if (color == ORANGE) end = ORANGE_END;
        if (color == GREEN) end = GREEN_END;
        GradientDrawable shadow = new GradientDrawable();
        shadow.setColor(0xFF010A06);
        shadow.setCornerRadius(dp(18));
        GradientDrawable light = new GradientDrawable();
        light.setColor(line); // helle Kante oben links
        light.setCornerRadius(dp(18));
        GradientDrawable face = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{color, end});
        face.setCornerRadius(dp(17));
        LayerDrawable background = new LayerDrawable(new Drawable[]{shadow, light, face});
        background.setLayerInset(1, 0, 0, dp(4), dp(6));
        background.setLayerInset(2, dp(2), dp(2), dp(4), dp(6));
        box.setBackground(background);
        box.setPadding(dp(16), dp(8), dp(20), dp(22));
        box.setElevation(dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(12);
        page.addView(box, lp);
        if (title.isEmpty()) return;
        TextView head = text(title);
        head.setTextSize(19);
        head.setTypeface(Typeface.DEFAULT_BOLD);
    }

    /** Setzt „alle an/aus“ samt Schalter rechts neben die Überschrift „Routinen“. */
    private void addTimedSwitch() {
        View head = box.getChildAt(box.getChildCount() - 1);
        ViewGroup.LayoutParams old = head.getLayoutParams();
        box.removeView(head);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(head, new LinearLayout.LayoutParams(0, -2, 1f));
        Switch all = new Switch(this);
        all.setText("alle an/aus");
        all.setTextColor(LIGHT);
        all.setTextSize(15);
        all.setSwitchPadding(dp(10));
        all.setMinHeight(dp(48));
        int[][] states = {{android.R.attr.state_checked}, {}};
        all.setThumbTintList(new ColorStateList(states, new int[]{0xFFFFFFFF, 0xFFCFD6D2}));
        all.setTrackTintList(new ColorStateList(states, new int[]{0xFF6FD36A, 0xFF7A8680}));
        all.setTrackTintMode(PorterDuff.Mode.SRC_IN);
        all.setChecked(Plan.timedOn(this));
        all.setOnCheckedChangeListener((v, on) -> {
            buzz(v);
            Plan.setTimedOn(this, on);
            updatePlanInfo();
            toast(on ? "Zeitsteuerung an" : "Zeitsteuerung aus – Start von Hand geht weiterhin");
        });
        row.addView(all, new LinearLayout.LayoutParams(-2, -2));
        box.addView(row, new LinearLayout.LayoutParams(-1, old == null ? -2 : old.height));
    }

    /** Weiße Schrift fett mit dunklem Schatten, damit sie auch auf hellem Grün lesbar bleibt. */
    private void readable(TextView v, int color) {
        if (color != Color.WHITE) return;
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setShadowLayer(dp(2), 0, dp(1), 0xE6000000);
    }

    /** Fläche mit feinem schwarzem Außen- und goldenem Innenrand. */
    private LayerDrawable framed(int from, int to, int radius) {
        GradientDrawable black = new GradientDrawable();
        black.setColor(Color.BLACK);
        black.setCornerRadius(dp(radius));
        GradientDrawable gold = new GradientDrawable();
        gold.setColor(GOLD);
        gold.setCornerRadius(dp(radius - 1));
        GradientDrawable face = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{from, to});
        face.setCornerRadius(dp(radius - 3));
        LayerDrawable layers = new LayerDrawable(new Drawable[]{black, gold, face});
        layers.setLayerInset(1, dp(1), dp(1), dp(1), dp(1));
        layers.setLayerInset(2, dp(3), dp(3), dp(3), dp(3));
        return layers;
    }

    // 3D-Kacheln wie im PDF-Profi: gelb, amber, rot, braun, oliv, grün, ocker
    private static final int[][] TILE_COLORS = {
            {0xFFFFD75F, 0xFFE59B00, 0xFF704E02}, {0xFFFFBD62, 0xFFE17601, 0xFF6D3C05},
            {0xFFF1836F, 0xFFAE3019, 0xFF551A0F}, {0xFFAA7D5D, 0xFF723E1B, 0xFF381F0F},
            {0xFF98A853, 0xFF5D710F, 0xFF2E3709}, {0xFF4A7761, 0xFF204632, 0xFF0E2316},
            {0xFFFFB753, 0xFFD88120, 0xFF914B0B}};
    private int tileNr = 0;

    private int tileInk(int idx) {
        return idx % TILE_COLORS.length < 2 ? 0xFF2A1A06 : 0xFFFFE9A0;
    }

    private GradientDrawable shape(GradientDrawable.Orientation o, int[] colors, float[] radii) {
        GradientDrawable d = new GradientDrawable(o, colors);
        d.setCornerRadii(radii);
        return d;
    }

    private float[] radii(int r) {
        return new float[]{dp(r), dp(r), dp(r), dp(r), dp(r), dp(r), dp(r), dp(r)};
    }

    /** Glänzende 3D-Kachel: Schatten, Goldrahmen, gewölbte Fläche, Glanzlicht oben. */
    private LayerDrawable tile3d(int idx) {
        int[] c = TILE_COLORS[idx % TILE_COLORS.length];
        GradientDrawable shadow = shape(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x99000000, 0x99000000}, radii(18));
        GradientDrawable rim = shape(GradientDrawable.Orientation.TL_BR, new int[]{0xFFFFF3BD, 0xFFD9A93A, 0xFF4A2E10}, radii(18));
        GradientDrawable face = shape(GradientDrawable.Orientation.TOP_BOTTOM, c, radii(15));
        GradientDrawable sheen = shape(GradientDrawable.Orientation.TL_BR, new int[]{0x33FFFFFF, 0x00FFFFFF, 0x33000000}, radii(15));
        GradientDrawable gloss = shape(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x80FFFFFF, 0x05FFFFFF},
                new float[]{dp(12), dp(12), dp(12), dp(12), dp(26), dp(26), dp(26), dp(26)});
        LayerDrawable l = new LayerDrawable(new Drawable[]{shadow, rim, face, sheen, gloss});
        l.setLayerInset(0, dp(3), dp(7), 0, 0);
        l.setLayerInset(1, 0, 0, dp(3), dp(6));
        l.setLayerInset(2, dp(3), dp(3), dp(6), dp(9));
        l.setLayerInset(3, dp(3), dp(3), dp(6), dp(9));
        l.setLayerInset(4, dp(9), dp(6), dp(12), 0);
        l.setLayerHeight(4, dp(34));
        return l;
    }

    private LayerDrawable orange() {
        return tile3d(0);
    }

    private Button square(LinearLayout row, String label, Runnable action) {
        Button b = new Button(this) {
            @Override
            protected void onMeasure(int width, int height) {
                super.onMeasure(width, width); // Höhe = Breite
            }
        };
        b.setText(label);
        b.setAllCaps(false);
        int idx = tileNr++;
        b.setTextColor(tileInk(idx));
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(6), dp(4), dp(10), dp(12));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setBackground(tile3d(idx));
        b.setOnClickListener(v -> {
            buzz(v);
            action.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(dp(4), dp(4), dp(4), 0);
        row.addView(b, lp);
        return b;
    }

    private void styleActive(Button b) {
        boolean on = active.isChecked();
        b.setText(on ? "●\nRoutine\nAN" : "○\nRoutine\nAUS");
        b.setBackground(on ? framed(0xFF2E8B2E, 0xFF5BB450, 14) : framed(0xFFB3261E, 0xFFE0503F, 14));
        b.setTextColor(Color.WHITE);
        b.setShadowLayer(dp(2), 0, dp(1), 0xE6000000);
    }

    private GradientDrawable round(int fill, int line, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setStroke(dp(1), line);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private void showRepeat() {
        repeatButton.setText(new String[]{"Wöchentlich (Wochentage)", "Monatlich", "Jährlich"}[repeat]);
        week.setVisibility(repeat == 0 ? View.VISIBLE : View.GONE);
        monthBox.setVisibility(repeat == 1 ? View.VISIBLE : View.GONE);
        yearBox.setVisibility(repeat == 2 ? View.VISIBLE : View.GONE);
    }

    private void pickRepeat() {
        new AlertDialog.Builder(this)
                .setTitle("Wiederholung")
                .setSingleChoiceItems(new String[]{"Wöchentlich (alle Tage = täglich)", "Monatlich", "Jährlich"},
                        repeat, (d, i) -> {
                            repeat = i;
                            showRepeat();
                            d.dismiss();
                        })
                .show();
    }

    private boolean needsExact() {
        return android.os.Build.VERSION.SDK_INT >= 31
                && !getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    private void buzz(View v) {
        v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
    }

    private boolean hasTrigger(android.content.SharedPreferences p) {
        boolean bluetooth = (p.getBoolean("btOn", false) || p.getBoolean("btOff", false))
                && !p.getStringSet("btDevices", Collections.emptySet()).isEmpty();
        return p.getBoolean("onBoot", false) || bluetooth
                || !p.getStringSet("tags", Collections.emptySet()).isEmpty()
                || !getSharedPreferences("app", MODE_PRIVATE)
                        .getStringSet("tags", Collections.emptySet()).isEmpty();
    }

    private void showCrash() {
        android.content.SharedPreferences p = getSharedPreferences("app", MODE_PRIVATE);
        String crash = p.getString("crash", null);
        if (crash == null) return;
        p.edit().remove("crash").apply();
        new AlertDialog.Builder(this)
                .setTitle("AppStart ist zuletzt abgestürzt")
                .setMessage("Magst du den Fehlerbericht teilen? Er enthält nur technische Angaben.")
                .setNegativeButton("Verwerfen", null)
                .setPositiveButton("Teilen", (d, w) -> startActivity(Intent.createChooser(
                        new Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, crash), "Fehlerbericht teilen")))
                .show();
    }

    /** Fragt die nötigen Berechtigungen nacheinander ab. */
    private void showSetup() {
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        labels.add((Settings.canDrawOverlays(this) ? "✓ " : "○ ") + "Über anderen Apps anzeigen");
        actions.add(() -> open(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            labels.add((needsExact() ? "○ " : "✓ ") + "Wecker und Erinnerungen");
            actions.add(() -> open(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM));
        }
        if ("Xiaomi".equalsIgnoreCase(android.os.Build.MANUFACTURER)) {
            // Diese Schalter kann eine App nicht auslesen
            labels.add("Autostart erlauben (bitte selbst prüfen)");
            actions.add(() -> openXiaomi(new Intent().setClassName("com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity")));
            labels.add("Pop-ups im Hintergrund (bitte selbst prüfen)");
            actions.add(() -> openXiaomi(new Intent("miui.intent.action.APP_PERM_EDITOR")
                    .putExtra("extra_pkgname", getPackageName())));
            labels.add("Akku: Keine Beschränkungen (bitte selbst prüfen)");
            actions.add(() -> open(Settings.ACTION_APPLICATION_DETAILS_SETTINGS));
        }
        new AlertDialog.Builder(this)
                .setTitle("Einrichtung: Was möchtest du erlauben?")
                .setItems(labels.toArray(new String[0]), (d, i) -> {
                    setupOpened = true;
                    actions.get(i).run();
                })
                .setPositiveButton("Schließen", null)
                .setNegativeButton("Nicht mehr automatisch fragen", (d, w) ->
                        getSharedPreferences("app", MODE_PRIVATE).edit().putBoolean("setupDone", true).apply())
                .show();
    }

    private void openXiaomi(Intent intent) {
        try {
            startActivity(intent);
        } catch (RuntimeException e) {
            open(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adView != null) adView.resume();
        setup.setText(Settings.canDrawOverlays(this) && !needsExact()
                ? "Einrichtung prüfen" : "Einrichtung: Berechtigung fehlt");
        // nach der Rückkehr aus den Einstellungen weiterfragen
        if (setupOpened || (!setupShown
                && !getSharedPreferences("app", MODE_PRIVATE).getBoolean("setupDone", false))) {
            setupOpened = false;
            setupShown = true;
            showSetup();
        }
        Plan.schedule(this);
        refresh();
        showCrash();
    }

    private void open(String action) {
        startActivity(new Intent(action, Uri.parse("package:" + getPackageName())));
    }

    private boolean save() {
        String t = times.getText().toString().trim();
        String f = from.getText().toString().trim();
        String u = to.getText().toString().trim();
        if (Plan.parseTimes(t) == null || Plan.parseTimes(f) == null || Plan.parseTimes(u) == null) {
            toast("Uhrzeit bitte als 7:00, 18:30");
            return false;
        }
        if (Plan.parseLinks(links.getText().toString()) == null) {
            toast("Bitte gültige Web-Adressen eingeben, eine je Zeile");
            return false;
        }
        if (Plan.parseTimes(stopTimes.getText().toString().trim()) == null) {
            toast("Stopp-Uhrzeit bitte als 18:00");
            return false;
        }
        if ((btOn.isChecked() && stopBtOn.isChecked()) || (btOff.isChecked() && stopBtOff.isChecked())) {
            toast("Dasselbe Bluetooth-Ereignis kann nicht starten und stoppen");
            return false;
        }
        String qf = quietFrom.getText().toString().trim();
        String qt = quietTo.getText().toString().trim();
        List<Integer> qfl = Plan.parseTimes(qf);
        List<Integer> qtl = Plan.parseTimes(qt);
        if (qfl == null || qtl == null || (qf.isEmpty() != qt.isEmpty())) {
            toast("Ruhezeit: beide Uhrzeiten als 22:00 und 06:00 eingeben");
            return false;
        }
        String pu = pauseUntil.getText().toString().trim();
        if (!pu.isEmpty() && Plan.endOfDay(pu) == 0) {
            toast("Pause-Datum bitte als 31.12.2026");
            return false;
        }
        int low = number(randomMin, 5);
        int high = number(randomMax, 15);
        if (random.isChecked() && (low < 1 || high < low)) {
            toast("Zufall: mindestens 1 Minute, „spätestens“ nicht kleiner als „frühestens“");
            return false;
        }
        // neu auslosen, wenn sich die Vorgaben ändern
        android.content.SharedPreferences old = Plan.prefs(this);
        boolean wasActive = old.getBoolean("active", false);
        if (random.isChecked() != old.getBoolean("random", false) || low != old.getInt("randomMin", 5)
                || high != old.getInt("randomMax", 15) || repeat != old.getInt("repeat", 0)
                || dayMask() != old.getInt("days", 127)
                || !from.getText().toString().trim().equals(old.getString("from", ""))
                || !to.getText().toString().trim().equals(old.getString("to", ""))
                || !date.getText().toString().trim().equals(old.getString("date", ""))
                || number(monthDay, 1) != old.getInt("monthDay", 1)
                || !active.isChecked()) {
            old.edit().remove("randomAt").apply();
        }
        if (repeat == 2 && Plan.parseDate(date.getText().toString()) == null) {
            toast("Datum bitte als 24.12.");
            return false;
        }
        Plan.prefs(this).edit()
                .putInt("repeat", repeat)
                .putBoolean("random", random.isChecked())
                .putInt("randomMin", low)
                .putInt("randomMax", high)
                .putString("stopTimes", stopTimes.getText().toString().trim())
                .putBoolean("stopBtOn", stopBtOn.isChecked())
                .putBoolean("stopBtOff", stopBtOff.isChecked())
                .putBoolean("stopAtEnd", stopAtEnd.isChecked())
                .putString("links", links.getText().toString().trim())
                .putInt("monthDay", Math.max(1, Math.min(31, number(monthDay, 1))))
                .putString("date", date.getText().toString().trim())
                .putString("apps", String.join(",", selected))
                .putString("times", t)
                .putInt("minutes", number(minutes, 0))
                .putString("from", f)
                .putString("to", u)
                .putBoolean("together", together.isChecked())
                .putBoolean("needLocation", needLocation.isChecked())
                .putBoolean("needCharger", needCharger.isChecked())
                .putBoolean("needWifi", needWifi.isChecked())
                .putBoolean("waitCall", waitCall.isChecked())
                .putString("quietFrom", qf)
                .putString("quietTo", qt)
                .putString("pauseUntil", pu)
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
        if (wasActive && !active.isChecked()) Runner.stop(this, Routines.currentId(this)); // laufende Routine beenden
        refresh();
        baseline = snapshot();
        return true;
    }

    private void refresh() {
        PackageManager pm = getPackageManager();
        chosen.removeAllViews();
        for (String pkg : selected) {
            try {
                ApplicationInfo info = pm.getApplicationInfo(pkg, 0);
                TextView row = appRow(new TextView(this), pm.getApplicationLabel(info), pm.getApplicationIcon(info));
                row.setTextColor(Color.WHITE);
                readable(row, Color.WHITE);
                chosen.addView(row);
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
        if (chosen.getChildCount() == 0) {
            TextView none = new TextView(this);
            none.setText("Keine App ausgewählt");
            none.setTextColor(Color.WHITE);
            readable(none, Color.WHITE);
            chosen.addView(none);
        }
        updatePlanInfo();
    }

    private void updatePlanInfo() {
        boolean timed = Plan.timedOn(this);
        StringBuilder all = new StringBuilder(Runner.state(this));
        for (String name : Routines.names(this)) {
            android.content.SharedPreferences p = Routines.prefs(this, Routines.id(this, name));
            if (!p.getBoolean("active", false)) continue;
            long at = timed ? Plan.next(p) : 0;
            all.append("\n• ").append(name).append(": ").append(at != 0
                    ? DateFormat.format("dd.MM. HH:mm", at).toString()
                    : !timed && Plan.next(p) != 0 ? "Zeitsteuerung aus"
                    : hasTrigger(p) ? "kein Termin, startet per Auslöser"
                    : "kein Zeitplan und kein Auslöser eingestellt");
        }
        overview.setText("Aktive Routinen (nächster Start):" + (all.toString().contains("•") ? "" : " keine") + all);
        long next = Plan.next(Plan.prefs(this));
        status.setText(!timed ? "Zeitsteuerung für alle Routinen ist aus"
                : next == 0 ? "Kein Lauf geplant"
                : "Nächster Lauf: " + DateFormat.format("dd.MM. HH:mm", next));
    }

    private boolean loadingApps;

    private void pickApps() {
        if (loadingApps) return;
        loadingApps = true;
        spin(appsButton, "Apps auswählen", () -> loadingApps, 0);
        PackageManager pm = getPackageManager();
        new Thread(() -> {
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
            runOnUiThread(() -> {
                loadingApps = false;
                appsButton.setText("Apps auswählen");
                if (!isFinishing() && !isDestroyed()) showApps(packages, labels, icons);
            });
        }).start();
    }

    private void showApps(List<String> packages, List<CharSequence> labels, List<Drawable> icons) {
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

    /** Für welche Routinen soll der Tag gelten? */
    private void chooseTagScope(boolean stopTag) {
        if (!save()) return;
        List<String> names = Routines.names(this);
        String[] labels = new String[names.size() + 1];
        boolean[] checked = new boolean[labels.length];
        labels[0] = "Alle Routinen (auch künftige)";
        for (int i = 0; i < names.size(); i++) {
            labels[i + 1] = names.get(i);
            checked[i + 1] = names.get(i).equals(Routines.currentName(this));
        }
        new AlertDialog.Builder(this)
                .setTitle(stopTag ? "Tag stoppt …" : "Tag startet …")
                .setMultiChoiceItems(labels, checked, (d, i, on) -> checked[i] = on)
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Weiter", (d, w) -> {
                    List<String> ids = new ArrayList<>();
                    for (int i = 0; i < names.size(); i++)
                        if (checked[i + 1]) ids.add(Routines.id(this, names.get(i)));
                    if (!checked[0] && ids.isEmpty()) toast("Nichts ausgewählt");
                    else askWrite(stopTag, checked[0], ids);
                })
                .show();
    }

    private void askWrite(boolean stopTag, boolean all, List<String> ids) {
        new AlertDialog.Builder(this)
                .setTitle("Tag beschreiben?")
                .setMessage("Dann öffnet der Tag direkt AppStart. Der bisherige Inhalt des Tags wird "
                        + "überschrieben. Geht nur mit beschreibbaren Tags, nicht mit Bank- oder Ausweiskarten.")
                .setPositiveButton("Beschreiben", (d, w) -> learnTag(stopTag, all, ids, true))
                .setNegativeButton("Nur anlernen", (d, w) -> learnTag(stopTag, all, ids, false))
                .show();
    }

    /** Schreibt den AppStart-Eintrag auf den Tag; false, wenn das nicht möglich ist. */
    private boolean writeTag(Tag tag) {
        NdefMessage message = new NdefMessage(
                NdefRecord.createMime("application/vnd.de.autoknigge.appstart", new byte[0]),
                NdefRecord.createApplicationRecord(getPackageName()));
        try {
            Ndef ndef = Ndef.get(tag);
            if (ndef != null) {
                try (Ndef n = ndef) {
                    n.connect();
                    if (!n.isWritable() || n.getMaxSize() < message.toByteArray().length) return false;
                    n.writeNdefMessage(message);
                    return true;
                }
            }
            NdefFormatable blank = NdefFormatable.get(tag);
            if (blank == null) return false;
            try (NdefFormatable f = blank) {
                f.connect();
                f.format(message);
                return true;
            }
        } catch (IOException | FormatException | RuntimeException e) {
            return false;
        }
    }

    private void addTag(android.content.SharedPreferences p, String key, String uid, boolean add) {
        Set<String> tags = new HashSet<>(p.getStringSet(key, Collections.emptySet()));
        if (add ? tags.add(uid) : tags.remove(uid)) p.edit().putStringSet(key, tags).apply();
    }

    /** Neu anlernen ersetzt die bisherige Zuordnung des Tags. */
    private void assignTag(String uid, boolean stopTag, boolean all, List<String> ids) {
        android.content.SharedPreferences app = getSharedPreferences("app", MODE_PRIVATE);
        String key = stopTag ? "stopTags" : "tags";
        addTag(app, "tags", uid, false);
        addTag(app, "stopTags", uid, false);
        for (String name : Routines.names(this)) {
            android.content.SharedPreferences p = Routines.prefs(this, Routines.id(this, name));
            addTag(p, "tags", uid, false);
            addTag(p, "stopTags", uid, false);
        }
        if (all) addTag(app, key, uid, true);
        else for (String id : ids) addTag(Routines.prefs(this, id), key, uid, true);
    }

    private void learnTag(boolean stopTag, boolean all, List<String> ids, boolean write) {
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
        nfc.enableReaderMode(this, tag -> {
            boolean written = write && writeTag(tag); // außerhalb des Oberflächen-Threads
            runOnUiThread(() -> {
            if (!dialog.isShowing()) return;
            assignTag(NfcActivity.uid(tag), stopTag, all, ids);
            toast((stopTag ? "Stopp-Tag angelernt" : "Tag angelernt. Routinen müssen aktiv sein.")
                    + (!write ? "" : written ? " Tag beschrieben."
                    : " Beschreiben nicht möglich, nur angelernt."));
            // erst Tag wegnehmen lassen, sonst löst er sofort aus
            new Handler(Looper.getMainLooper()).postDelayed(dialog::dismiss, 2000);
            });
        }, NfcAdapter.FLAG_READER_NFC_A | NfcAdapter.FLAG_READER_NFC_B
                | NfcAdapter.FLAG_READER_NFC_F | NfcAdapter.FLAG_READER_NFC_V, null);
    }

    private void switchRoutine() {
        if (!save()) return;
        List<String> names = Routines.names(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(8), dp(16), dp(8));
        AlertDialog[] dialog = new AlertDialog[1];
        for (String name : names) {
            boolean on = Routines.prefs(this, Routines.id(this, name)).getBoolean("active", false);
            Button b = new Button(this);
            b.setAllCaps(false);
            b.setText(name + (on ? "  (aktiv)" : "  (inaktiv)"));
            b.setTextColor(Color.WHITE);
            b.setTypeface(Typeface.DEFAULT_BOLD);
            b.setShadowLayer(dp(2), 0, dp(1), 0xE6000000);
            b.setBackground(on ? framed(0xFF2E8B2E, 0xFF5BB450, 14) : framed(0xFFB3261E, 0xFFE0503F, 14));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(8);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> {
                buzz(v);
                Routines.select(this, name);
                dialog[0].dismiss();
                recreate();
            });
            list.addView(b);
        }
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(list);
        TextView title = new TextView(this);
        title.setText("Routinen");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(24), dp(20), dp(24), dp(4));
        dialog[0] = new AlertDialog.Builder(this).setCustomTitle(title).setView(scroll).create();
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(FOREST);
        bg.setCornerRadius(dp(18));
        dialog[0].show();
        dialog[0].getWindow().setBackgroundDrawable(bg);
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

    private void copyRoutine() {
        if (!save()) return;
        android.content.SharedPreferences old = Plan.prefs(this);
        EditText name = new EditText(this);
        name.setText(Routines.currentName(this) + " Kopie");
        new AlertDialog.Builder(this)
                .setTitle("Routine kopieren")
                .setView(name)
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Kopieren", (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.isEmpty() || Routines.names(this).contains(n)) {
                        toast("Bitte einen neuen Namen eingeben");
                        return;
                    }
                    java.util.Map<String, ?> all = old.getAll();
                    Routines.create(this, n);
                    android.content.SharedPreferences.Editor e = Plan.prefs(this).edit();
                    for (java.util.Map.Entry<String, ?> en : all.entrySet()) {
                        String k = en.getKey();
                        Object v = en.getValue();
                        if (k.equals("randomAt") || k.equals("tags") || k.equals("stopTags") || k.equals("active")) continue;
                        if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
                        else if (v instanceof Integer) e.putInt(k, (Integer) v);
                        else if (v instanceof Long) e.putLong(k, (Long) v);
                        else if (v instanceof String) e.putString(k, (String) v);
                        else if (v instanceof Set) {
                            @SuppressWarnings("unchecked") Set<String> set = new HashSet<>((Set<String>) v);
                            e.putStringSet(k, set);
                        }
                    }
                    e.putBoolean("active", false).apply(); // Kopie startet erst nach dem Aktivieren
                    recreate();
                })
                .show();
    }

    private void showHistory() {
        String h = History.text(this);
        // Verlaufstext, darunter (falls erlaubt und geladen) eine native Anzeige
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(8), dp(24), dp(8));
        TextView tv = new TextView(this);
        tv.setText(h.isEmpty() ? "Noch keine Starts." : h);
        tv.setTextSize(14);
        box.addView(tv, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout adBox = new LinearLayout(this);
        adBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams la = new LinearLayout.LayoutParams(-1, -2);
        la.topMargin = dp(14);
        box.addView(adBox, la);
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(box);
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Verlauf")
                .setView(sv)
                .setPositiveButton("Schließen", null)
                .setNeutralButton("Leeren", (d, w) -> History.clear(this))
                .create();
        dlg.setOnDismissListener(x -> Ads.releaseNative());
        dlg.show();
        Ads.loadNative(this, adBox);
    }

    private void deleteRoutine() {
        String name = Routines.currentName(this);
        new AlertDialog.Builder(this)
                .setMessage("„" + name + "“ löschen?")
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Löschen", (d, w) -> {
                    Routines.delete(this, name);
                    toast("Gelöscht: " + name);
                    recreate();
                })
                .show();
    }

    private void share(String name) {
        try {
            File dir = new File(getCacheDir(), "share");
            dir.mkdirs();
            File file = new File(dir, "Appstart-" + fileName(name) + ".json");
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

    /** Routinenname als Dateiname: nur Buchstaben, Ziffern, Leerzeichen, Punkt, Unterstrich, Bindestrich. */
    private static String fileName(String name) {
        String n = name.replaceAll("[^\\p{L}\\p{N} ._-]", "").trim();
        return n.isEmpty() ? "Routine" : n;
    }

    private void exportRoutines(List<String> names) {
        if (names.isEmpty()) { toast("Noch keine Routine gespeichert"); return; }
        try {
            pendingExport = Routines.export(this, names);
        } catch (JSONException e) { toast("Export fehlgeschlagen"); return; }
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/json")
                .putExtra(Intent.EXTRA_TITLE, names.size() == 1
                        ? "Appstart-" + fileName(names.get(0)) + ".json" : "Appstart-Routinen.json"), 2);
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
                Ads.showInter(this);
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
                Ads.showInter(this);
            }
        } catch (IOException | JSONException | SecurityException e) {
            toast("Datei konnte nicht verarbeitet werden");
        }
    }

    private boolean silent = false; // beim automatischen Speichern keine Fehlermeldungen einblenden

    private void toast(String s) {
        if (silent) return;
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    /** Speichert still, wenn alle Angaben gültig sind. Bei Fehlern passiert nichts (der Knopf bleibt rot). */
    private boolean autoSave() {
        silent = true;
        try {
            return save();
        } finally {
            silent = false;
        }
    }

    /** Schalter als Knopf: grün „AN“, rot „AUS“, mit schwarzem und goldenem Rand. */
    /** Große, sich „drehende“ Sanduhr vor dem Text, solange on wahr ist. */
    private void spin(Button b, String label, java.util.function.BooleanSupplier on, int frame) {
        if (!on.getAsBoolean()) return;
        String g = frame % 2 == 0 ? "⏳" : "⌛";
        android.text.SpannableString sp = new android.text.SpannableString(g + "  " + label);
        sp.setSpan(new android.text.style.RelativeSizeSpan(1.7f), 0, g.length(), 0);
        b.setText(sp);
        b.postDelayed(() -> spin(b, label, on, frame + 1), 250);
    }

    private void paint(ToggleButton b) {
        boolean on = b.isChecked();
        b.setText(on ? "AN" : "AUS");
        b.setBackground(on ? framed(0xFF2E8B2E, 0xFF5BB450, 10) : framed(0xFFB3261E, 0xFFE0503F, 10));
        b.setTextColor(Color.WHITE);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setShadowLayer(dp(2), 0, dp(1), 0xE6000000);
    }

    private ToggleButton toggle(String label, String key) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(ink);
        readable(t, ink);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        ToggleButton b = new ToggleButton(this) {
            @Override
            public void setChecked(boolean checked) {
                super.setChecked(checked);
                paint(this);
            }
        };
        b.setAllCaps(false);
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setTextOn("AN");
        b.setTextOff("AUS");
        b.setOnClickListener(this::buzz);
        b.setChecked(Plan.prefs(this).getBoolean(key, false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(64), dp(40));
        lp.setMargins(dp(8), 0, 0, 0);
        row.addView(b, lp);
        box.addView(row);
        return b;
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
        v.setTextColor(ink);
        readable(v, ink);
        v.setPadding(0, 24, 0, 8);
        box.addView(v);
        return v;
    }

    private EditText field(String value, int type) {
        EditText e = new EditText(this);
        e.setInputType(type);
        e.setText(value);
        e.setTextColor(ink);
        e.setBackgroundTintList(ColorStateList.valueOf(ink));
        box.addView(e);
        return e;
    }

    private Button button(String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        int idx = tileNr++;
        b.setTextColor(tileInk(idx));
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(10), dp(6), dp(14), dp(14));
        b.setBackground(tile3d(idx));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        b.setLayoutParams(lp);
        b.setOnClickListener(v -> {
            buzz(v);
            action.run();
        });
        box.addView(b);
        return b;
    }
}
