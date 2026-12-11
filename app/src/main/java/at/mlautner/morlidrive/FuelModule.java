package at.mlautner.morlidrive;

import android.app.AlertDialog;
import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.Locale;
import java.util.function.BooleanSupplier;

final class FuelModule {
    private static final int DECIMAL = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;
    private static final int TEXT = InputType.TYPE_CLASS_TEXT;
    private final MainActivity activity;
    private final Context context;
    private final Store db;
    private final DriveUi ui;
    private final BooleanSupplier allowed;
    private final ApiCredentials secrets;
    private int generation;

    FuelModule(MainActivity activity, Store db, DriveUi ui, BooleanSupplier allowed) {
        this.activity = activity;
        this.context = activity.getApplicationContext();
        this.db = db;
        this.ui = ui;
        this.allowed = allowed;
        secrets = new ApiCredentials(context, "paperless");
    }

    void deactivate() {
        generation++;
    }

    private boolean current(int request) {
        return generation == request && !activity.isFinishing() && !activity.isDestroyed();
    }

    void open() {
        deactivate();
        LinearLayout content = ui.column();
        LinearLayout actions = ui.card(content, "Tankbuch", DriveUi.GREEN);
        ui.action(actions, "Tankvorgang erfassen", DriveUi.GREEN, () -> review(null));
        ui.action(actions, "Paperless-Belege öffnen", DriveUi.GREEN, this::inbox);
        JSONArray entries = db.query("SELECT * FROM fuel ORDER BY time DESC,id DESC LIMIT 50");
        LinearLayout recent = ui.card(content, "Letzte Tankvorgänge", DriveUi.TEXT);
        if (entries.length() == 0) ui.add(recent, ui.text("Noch keine Tankvorgänge erfasst.", 15, DriveUi.MUTED));
        SimpleDateFormat date = new SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY);
        for (int i = 0; i < entries.length(); i++) {
            JSONObject item = entries.optJSONObject(i);
            String station = item.optString("station", "");
            String title = date.format(new Date(item.optLong("time"))) + (station.isEmpty() ? "" : " · " + station);
            ui.add(recent, ui.title(title, 16, DriveUi.TEXT));
            String origin = item.optString("paperless", "").isEmpty() ? "" : " · Paperless";
            ui.add(recent, ui.text(String.format(Locale.GERMANY, "%.2f l  ·  %.2f €%s",
                    item.optDouble("liters"), item.optDouble("total"), origin), 15, DriveUi.MUTED));
        }
        activity.showFuel("Tanken", content, null);
    }

    void settings() {
        LinearLayout content = ui.column();
        LinearLayout card = ui.card(content, "Paperless-ngx", DriveUi.GREEN);
        String oldUrl = db.get("paperless_url", "");
        EditText url = ui.field(card, "Serveradresse", "https://paperless.example.at", oldUrl,
                TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        EditText token = ui.field(card, "API-Token", "Leer lassen, um den gespeicherten Token zu behalten", "",
                TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        token.setSaveEnabled(false);
        EditText filter = ui.field(card, "Suchfilter", "tag:Tankbeleg", db.get("fuel_query", "tag:Tankbeleg"), TEXT);
        ui.add(card, ui.text("Ein lesender API-Token reicht für den Import.", 14, DriveUi.MUTED));
        ui.action(card, "Paperless speichern", DriveUi.GREEN, () -> {
            if (!allowed.getAsBoolean()) return;
            try {
                String server = HomeLabApi.base(value(url));
                String query = value(filter);
                if (!oldUrl.isEmpty() && !oldUrl.equals(server)
                        && db.sum("SELECT COUNT(*) FROM fuel WHERE paperless IS NOT NULL AND paperless<>''") > 0) {
                    url.setError("Dieses Tankbuch enthält bereits Belege vom bisherigen Server.");
                    return;
                }
                String key = value(token);
                if (key.isEmpty()) key = secrets.load(server);
                if (key.isEmpty() || query.isEmpty()) throw new IllegalArgumentException();
                secrets.save(server, key);
                db.set("paperless_url", server);
                db.set("fuel_query", query);
                token.setText("");
                activity.toast("Paperless gespeichert");
            } catch (Exception e) {
                activity.toast("HTTPS-Adresse, Suchfilter und API-Token prüfen.");
            }
        });
        ui.action(card, "API-Token entfernen", DriveUi.AMBER, () -> {
            if (!allowed.getAsBoolean()) return;
            secrets.clear();
            token.setText("");
            activity.toast("Paperless-Token entfernt");
        });
        activity.showSettings("Paperless", content);
    }

    private void inbox() {
        if (!allowed.getAsBoolean()) return;
        int request = ++generation;
        String server = db.get("paperless_url", "");
        String query = db.get("fuel_query", "tag:Tankbeleg");
        String token;
        try {
            token = secrets.load(server);
        } catch (Exception e) {
            showInbox(null, "Token kann nicht gelesen werden. Bitte in den Einstellungen erneuern.", false);
            return;
        }
        if (server.isEmpty() || token.isEmpty()) {
            showInbox(null, "Paperless ist noch nicht eingerichtet.", false);
            return;
        }
        showInbox(null, "Belege werden geladen …", false);
        new Thread(() -> {
            try (Store local = new Store(context)) {
                JSONArray pending = new JSONArray();
                boolean more = false;
                for (int page = 1; page <= 10; page++) {
                    JSONObject result = HomeLabApi.receiptPage(server, token, query, page);
                    JSONArray rows = result.getJSONArray("results");
                    for (int i = 0; i < rows.length(); i++) {
                        JSONObject row = rows.getJSONObject(i);
                        long id = row.getLong("id");
                        if (id > 0 && !local.hasReceipt(Long.toString(id))) pending.put(row);
                    }
                    more = !result.isNull("next") && !result.optString("next", "").isEmpty();
                    if (!more) break;
                }
                boolean truncated = more;
                activity.runOnUiThread(() -> {
                    if (current(request)) showInbox(pending,
                            pending.length() == 0 ? "Keine offenen Tankbelege." : "Beleg zum Prüfen auswählen.", truncated);
                });
            } catch (Exception e) {
                activity.runOnUiThread(() -> {
                    if (current(request)) showInbox(null, "Paperless nicht erreichbar. Adresse, Token und Suchfilter prüfen.", false);
                });
            }
        }, "Paperless inbox").start();
    }

    private void showInbox(JSONArray docs, String status, boolean truncated) {
        LinearLayout content = ui.column();
        LinearLayout card = ui.card(content, "Offene Belege", DriveUi.GREEN);
        ui.add(card, ui.text(status, 15, DriveUi.MUTED));
        ui.action(card, "Belege aktualisieren", DriveUi.GREEN, this::inbox);
        ui.action(card, "Paperless-Einstellungen", DriveUi.VIOLET, activity::openPaperlessSettings);
        if (docs != null) {
            for (int i = 0; i < docs.length(); i++) {
                JSONObject doc = docs.optJSONObject(i);
                long id = doc.optLong("id");
                LinearLayout entry = ui.card(content, doc.optString("title", "Tankbeleg"), DriveUi.TEXT);
                ui.add(entry, ui.text(doc.optString("created", "") + " · #" + id, 14, DriveUi.MUTED));
                ui.action(entry, "Beleg prüfen", DriveUi.GREEN, () -> fetch(id));
            }
        }
        if (truncated) ui.add(content, ui.text("Die ersten 200 Suchtreffer wurden durchsucht.", 14, DriveUi.MUTED));
        activity.showFuel("Paperless-Belege", content, this::open);
    }

    private void fetch(long id) {
        if (!allowed.getAsBoolean()) return;
        int request = ++generation;
        String server = db.get("paperless_url", "");
        LinearLayout loading = ui.column();
        ui.add(loading, ui.text("Beleg wird geladen …", 16, DriveUi.MUTED));
        activity.showFuel("Beleg prüfen", loading, this::inbox);
        new Thread(() -> {
            try {
                JSONObject doc = HomeLabApi.receipt(server, secrets.load(server), id);
                activity.runOnUiThread(() -> {
                    if (current(request)) {
                        if (allowed.getAsBoolean()) review(doc);
                        else open();
                    }
                });
            } catch (Exception e) {
                activity.runOnUiThread(() -> {
                    if (current(request)) showInbox(null, "Beleg konnte nicht geladen werden.", false);
                });
            }
        }, "Paperless receipt").start();
    }

    private void review(JSONObject doc) {
        if (!allowed.getAsBoolean()) return;
        deactivate();
        String id = doc == null ? "" : Long.toString(doc.optLong("id"));
        if (doc != null && (doc.optLong("id") <= 0 || db.hasReceipt(id))) {
            activity.toast("Beleg bereits übernommen oder ungültig");
            inbox();
            return;
        }
        String raw = doc == null ? "" : doc.optString("content", "");
        ReceiptParser.Result parsed = ReceiptParser.parse(raw);
        LinearLayout content = ui.column();
        if (doc != null) {
            LinearLayout source = ui.card(content, doc.optString("title", "Tankbeleg") + " · #" + id, DriveUi.GREEN);
            ui.add(source, ui.text(parsed.ambiguous || parsed.liters == null || parsed.price == null || parsed.mismatch()
                    ? "OCR-Angaben bitte ergänzen oder korrigieren."
                    : "OCR-Angaben bitte mit dem Beleg vergleichen.", 15, DriveUi.MUTED));
            TextView original = ui.text(raw.isEmpty() ? "Noch kein OCR-Text verfügbar." : raw, 14, DriveUi.MUTED);
            original.setTextIsSelectable(true);
            original.setVisibility(android.view.View.GONE);
            ui.action(source, "OCR-Originaltext ein- oder ausblenden", DriveUi.GREEN,
                    () -> original.setVisibility(original.isShown() ? android.view.View.GONE : android.view.View.VISIBLE));
            ui.add(source, original);
        }
        LinearLayout form = ui.card(content, "Tankdaten", DriveUi.GREEN);
        String date = doc == null ? LocalDate.now().toString() : doc.optString("created", "");
        EditText when = ui.field(form, "Tankdatum", "JJJJ-MM-TT", date.length() >= 10 ? date.substring(0, 10) : date,
                InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_DATE);
        EditText liters = ui.field(form, "Liter", "", format(parsed.liters, 3), DECIMAL);
        EditText price = ui.field(form, "Preis pro Liter (€)", "", format(parsed.price, 3), DECIMAL);
        EditText total = ui.field(form, "Belegbetrag (€)", "Optional", format(parsed.total, 2), DECIMAL);
        EditText km = ui.field(form, "Kilometerstand zum Tankzeitpunkt", "Optional",
                doc == null && db.calibrated() ? format(db.odo(), 1) : "", DECIMAL);
        EditText station = ui.field(form, "Tankstelle", "Optional", "", TEXT);
        if (db.calibrated()) ui.action(form, "Aktuellen GPS-Kilometerstand übernehmen", DriveUi.BLUE,
                () -> km.setText(format(db.odo(), 1)));
        CheckBox full = new CheckBox(activity);
        full.setText("Vollgetankt");
        full.setTextColor(DriveUi.TEXT);
        ui.add(form, full);
        TextView calculated = ui.title("", 17, DriveUi.GREEN);
        ui.add(form, calculated);
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                try {
                    double sum = number(liters) * number(price);
                    boolean differs = !value(total).isEmpty() && Math.abs(number(total) - sum) > 0.03;
                    calculated.setText(String.format(Locale.GERMANY, "%.2f €%s", sum,
                            differs ? " · Abweichung zum Belegbetrag" : " · berechnet"));
                } catch (IllegalArgumentException e) {
                    calculated.setText("Liter und gültigen Preis eingeben.");
                }
            }
        };
        liters.addTextChangedListener(watcher);
        price.addTextChangedListener(watcher);
        total.addTextChangedListener(watcher);
        watcher.onTextChanged("", 0, 0, 0);
        ui.action(form, "Tankvorgang speichern", DriveUi.GREEN, () -> {
            if (!allowed.getAsBoolean()) return;
            try {
                double li = number(liters);
                double pr = number(price);
                double odometer = value(km).isEmpty() ? -1 : number(km);
                double amount = value(total).isEmpty() ? Math.round(li * pr * 100) / 100.0 : number(total);
                LocalDate day = LocalDate.parse(value(when));
                if (li <= 0 || li > 300 || pr <= 0 || pr > 10 || odometer < -1 || odometer > 3000000
                        || amount <= 0 || amount > 3000 || day.isAfter(LocalDate.now())) {
                    throw new IllegalArgumentException();
                }
                long time = day.equals(LocalDate.now()) ? System.currentTimeMillis()
                        : day.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                String stationName = value(station);
                boolean fullTank = full.isChecked();
                Runnable save = () -> {
                    if (!allowed.getAsBoolean()) return;
                    try {
                        boolean added = db.fuel(time, odometer, li, pr, amount, stationName, fullTank, id);
                        activity.toast(added ? "Tankvorgang gespeichert" : "Beleg bereits übernommen");
                        open();
                    } catch (Exception e) {
                        activity.toast("Speichern fehlgeschlagen");
                    }
                };
                if (Math.abs(amount - li * pr) > 0.03) {
                    new AlertDialog.Builder(activity).setTitle("Abweichender Belegbetrag")
                            .setMessage("Soll der eingegebene Belegbetrag gespeichert werden?")
                            .setNegativeButton("Korrigieren", null)
                            .setPositiveButton("Speichern", (dialog, button) -> save.run()).show();
                } else {
                    save.run();
                }
            } catch (IllegalArgumentException | java.time.DateTimeException e) {
                activity.toast("Datum, Liter, Preis und Betrag prüfen.");
            }
        });
        activity.showFuel(doc == null ? "Tankvorgang erfassen" : "Tankbeleg prüfen", content, doc == null ? this::open : this::inbox);
    }

    private static String value(EditText input) {
        return input.getText().toString().trim();
    }

    private static double number(EditText edit) {
        double number = Double.parseDouble(value(edit).replace(',', '.'));
        if (!Double.isFinite(number)) throw new NumberFormatException();
        return number;
    }

    private static String format(Double number, int decimals) {
        return number == null ? "" : String.format(Locale.US, "%." + decimals + "f", number);
    }
}
