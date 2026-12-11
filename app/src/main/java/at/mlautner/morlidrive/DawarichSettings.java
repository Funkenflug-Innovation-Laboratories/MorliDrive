package at.mlautner.morlidrive;

import android.content.Context;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

final class DawarichSettings {
    private static final AtomicBoolean SYNCING = new AtomicBoolean();
    private final MainActivity activity;
    private final Context context;
    private final Store store;
    private final DriveUi ui;
    private final BooleanSupplier allowed;
    private final ApiCredentials secrets;

    DawarichSettings(MainActivity activity, Store store, DriveUi ui, BooleanSupplier allowed) {
        this.activity = activity;
        this.context = activity.getApplicationContext();
        this.store = store;
        this.ui = ui;
        this.allowed = allowed;
        secrets = new ApiCredentials(context, "dawarich");
    }

    void show() {
        LinearLayout content = ui.column();
        LinearLayout connection = ui.card(content, "Verbindung", DriveUi.VIOLET);
        EditText url = ui.field(connection, "Serveradresse", "https://dawarich.example.at",
                store.get("dawarich_url", ""), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        EditText key = ui.field(connection, "API-Schlüssel", "Leer lassen, um den gespeicherten Schlüssel zu behalten",
                "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setSaveEnabled(false);
        ui.action(connection, "Dawarich speichern", DriveUi.VIOLET, () -> {
            if (!allowed.getAsBoolean()) return;
            try {
                String server = HomeLabApi.base(url.getText().toString());
                String token = key.getText().toString().trim();
                if (token.isEmpty()) token = secrets.load(server);
                if (token.isEmpty()) {
                    key.setError("API-Schlüssel eingeben");
                    return;
                }
                secrets.save(server, token);
                store.set("dawarich_url", server);
                url.setText(server);
                key.setText("");
                activity.toast("Dawarich gespeichert");
            } catch (Exception e) {
                activity.toast("HTTPS-Adresse und API-Schlüssel prüfen.");
            }
        });
        ui.action(connection, "API-Schlüssel entfernen", DriveUi.AMBER, () -> {
            if (!allowed.getAsBoolean()) return;
            secrets.clear();
            key.setText("");
            activity.toast("Dawarich-Schlüssel entfernt");
        });
        LinearLayout transfer = ui.card(content, "GPS-Punkte übertragen", DriveUi.BLUE);
        ui.add(transfer, ui.text("Pro Aufruf werden bis zu 100 offene Punkte gesendet. Übertrage jede Fahrt nur von einem Gerät.", 15, DriveUi.MUTED));
        TextView status = ui.text(SYNCING.get() ? "Übertragung läuft …" : "", 15, DriveUi.MUTED);
        ui.add(transfer, status);
        ui.action(transfer, "Mit gespeicherter Verbindung senden", DriveUi.BLUE, () -> send(status));
        activity.showSettings("Dawarich", content);
    }

    private void send(TextView status) {
        if (!allowed.getAsBoolean()) return;
        String server = store.get("dawarich_url", "");
        String token;
        try {
            HomeLabApi.base(server);
            token = secrets.load(server);
            if (token.isEmpty()) throw new IllegalStateException();
        } catch (Exception e) {
            status.setText("Zuerst Serveradresse und API-Schlüssel speichern.");
            return;
        }
        if (!SYNCING.compareAndSet(false, true)) {
            status.setText("Übertragung läuft bereits.");
            return;
        }
        status.setText("GPS-Punkte werden übertragen …");
        new Thread(() -> {
            String result;
            int sent = 0;
            try (Store db = new Store(context)) {
                JSONArray pending = db.pending();
                for (int i = 0; i < pending.length(); i++) {
                    JSONObject point = pending.getJSONObject(i);
                    HomeLabApi.sendPoint(server, token, point);
                    db.synced(point.getLong("id"));
                    sent++;
                }
                result = sent == 0 ? "Keine offenen GPS-Punkte." : sent + " Punkte übertragen.";
            } catch (Exception e) {
                result = sent + " Punkte übertragen. Offene Punkte bleiben lokal gespeichert.";
            } finally {
                SYNCING.set(false);
            }
            String message = result;
            activity.runOnUiThread(() -> {
                if (!activity.isFinishing() && !activity.isDestroyed()) {
                    status.setText(message);
                    activity.toast(message);
                }
            });
        }, "Dawarich transfer").start();
    }
}
