package at.mlautner.morlidrive;

/* JADX INFO: loaded from: classes.dex */
final class MarkerSettings {
    private static final java.util.concurrent.atomic.AtomicBoolean SYNCING = new java.util.concurrent.atomic.AtomicBoolean();
    private final MainActivity activity;
    private final java.util.function.BooleanSupplier allowed;
    private final android.content.Context context;
    private final ApiCredentials secrets;
    private final Store store;
    private final DriveUi ui;

    MarkerSettings(MainActivity mainActivity, Store store, DriveUi driveUi, java.util.function.BooleanSupplier booleanSupplier) {
        this.activity = mainActivity;
        android.content.Context applicationContext = mainActivity.getApplicationContext();
        this.context = applicationContext;
        this.store = store;
        this.ui = driveUi;
        this.allowed = booleanSupplier;
        this.secrets = new ApiCredentials(applicationContext, "markers");
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* JADX INFO: renamed from: show, reason: merged with bridge method [inline-methods] */
    public void m62lambda$list$1$atmlautnermorlidriveMarkerSettings(final java.util.function.Consumer<org.json.JSONObject> consumer) {
        android.widget.LinearLayout linearLayoutColumn = this.ui.column();
        android.widget.LinearLayout linearLayoutCard = this.ui.card(linearLayoutColumn, "Gespeicherte Punkte", -13181);
        String[] strArr = {"Radar", "Gefahr", "Parken"};
        for (int i = 0; i < 3; i++) {
            final String str = strArr[i];
            this.ui.action(linearLayoutCard, str + " · " + ((long) this.store.sum("SELECT COUNT(*) FROM marks WHERE deleted=0 AND kind=?", str)), color(str), new Runnable() { // from class: MarkerSettings$$ExternalSyntheticLambda2
                @Override // Runnable
                public final void run() {
                    m65lambda$show$0$atmlautnermorlidriveMarkerSettings(str, consumer);
                }
            });
        }
        this.ui.action(linearLayoutCard, "Radar und Gefahren synchronisieren", -3688961, new Runnable() { // from class: MarkerSettings$$ExternalSyntheticLambda3
            @Override // Runnable
            public final void run() {
                syncSettings();
            }
        });
        this.activity.showSettings("Markierungen", linearLayoutColumn);
    }

    private static int color(String str) {
        if ("Radar".equals(str)) {
            return -13181;
        }
        return "Gefahr".equals(str) ? -22619 : -7872586;
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX INFO: renamed from: list, reason: merged with bridge method [inline-methods] */
    public void m65lambda$show$0$atmlautnermorlidriveMarkerSettings(final String str, final java.util.function.Consumer<org.json.JSONObject> consumer) {
        android.widget.LinearLayout linearLayoutColumn = this.ui.column();
        this.ui.action(linearLayoutColumn, "Alle Markierungsarten", -1051140, new Runnable() { // from class: MarkerSettings$$ExternalSyntheticLambda6
            @Override // Runnable
            public final void run() {
                m62lambda$list$1$atmlautnermorlidriveMarkerSettings(consumer);
            }
        });
        org.json.JSONArray jSONArrayQuery = this.store.query("SELECT * FROM marks WHERE deleted=0 AND kind=? ORDER BY time DESC,id DESC", str);
        java.text.SimpleDateFormat simpleDateFormat = new java.text.SimpleDateFormat("dd.MM.yyyy · HH:mm", java.util.Locale.GERMANY);
        if (jSONArrayQuery.length() == 0) {
            DriveUi driveUi = this.ui;
            driveUi.add(linearLayoutColumn, driveUi.text("Keine gespeicherten Punkte.", 16, -4996399));
        }
        for (int i = 0; i < jSONArrayQuery.length(); i++) {
            final org.json.JSONObject jSONObjectOptJSONObject = jSONArrayQuery.optJSONObject(i);
            android.widget.LinearLayout linearLayoutCard = this.ui.card(linearLayoutColumn, simpleDateFormat.format(new java.util.Date(jSONObjectOptJSONObject.optLong("time"))), color(str));
            DriveUi driveUi2 = this.ui;
            driveUi2.add(linearLayoutCard, driveUi2.text(String.format(java.util.Locale.GERMANY, "%.5f / %.5f", Double.valueOf(jSONObjectOptJSONObject.optDouble("lat")), Double.valueOf(jSONObjectOptJSONObject.optDouble("lon"))), 14, -4996399));
            this.ui.action(linearLayoutCard, "Auf der Karte öffnen", -8141313, new Runnable() { // from class: MarkerSettings$$ExternalSyntheticLambda7
                @Override // Runnable
                public final void run() {
                    consumer.accept(jSONObjectOptJSONObject);
                }
            });
            this.ui.action(linearLayoutCard, "Markierung löschen", -22619, new Runnable() { // from class: MarkerSettings$$ExternalSyntheticLambda8
                @Override // Runnable
                public final void run() {
                    m64lambda$list$4$atmlautnermorlidriveMarkerSettings(str, jSONObjectOptJSONObject, consumer);
                }
            });
        }
        this.activity.showSettings(str, linearLayoutColumn);
    }

    /* JADX INFO: renamed from: lambda$list$4$at-mlautner-morlidrive-MarkerSettings, reason: not valid java name */
    /* synthetic */ void m64lambda$list$4$atmlautnermorlidriveMarkerSettings(final String str, final org.json.JSONObject jSONObject, final java.util.function.Consumer consumer) {
        if (this.allowed.getAsBoolean()) {
            new DriveDialog(this.activity).setTitle("Markierung löschen?").setMessage("Parken".equals(str) ? "Dieser Parkplatz ist nur auf diesem Gerät gespeichert." : "Beim nächsten Abgleich wird der Punkt auch auf der gemeinsamen Karte entfernt.").setNegativeButton("Abbrechen", (android.content.DialogInterface.OnClickListener) null).setPositiveButton("Löschen", new android.content.DialogInterface.OnClickListener() { // from class: MarkerSettings$$ExternalSyntheticLambda5
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(android.content.DialogInterface dialogInterface, int i) {
                    m63lambda$list$3$atmlautnermorlidriveMarkerSettings(jSONObject, str, consumer, dialogInterface, i);
                }
            }).show();
        }
    }

    /* JADX INFO: renamed from: lambda$list$3$at-mlautner-morlidrive-MarkerSettings, reason: not valid java name */
    /* synthetic */ void m63lambda$list$3$atmlautnermorlidriveMarkerSettings(org.json.JSONObject jSONObject, String str, java.util.function.Consumer consumer, android.content.DialogInterface dialogInterface, int i) {
        this.store.removeMark(jSONObject.optString("uuid"));
        m65lambda$show$0$atmlautnermorlidriveMarkerSettings(str, consumer);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void syncSettings() {
        android.widget.LinearLayout linearLayoutColumn = this.ui.column();
        android.widget.LinearLayout linearLayoutCard = this.ui.card(linearLayoutColumn, "Gemeinsame WebDAV-Datei", -3688961);
        DriveUi driveUi = this.ui;
        driveUi.add(linearLayoutCard, driveUi.text("Auf allen Geräten dieselbe HTTPS-Dateiadresse verwenden. Übertragen werden Radar- und Gefahrenpunkte.", 15, -4996399));
        final android.widget.EditText editTextField = this.ui.field(linearLayoutCard, "Dateiadresse", "https://server.example.at/dav/morli-markierungen.json", this.store.get("marks_url", ""), 17);
        final android.widget.EditText editTextField2 = this.ui.field(linearLayoutCard, "Benutzer", "Optional", this.store.get("marks_user", ""), 1);
        final android.widget.EditText editTextField3 = this.ui.field(linearLayoutCard, "App-Passwort", "Leer lassen für gespeicherten Zugang", "", 129);
        editTextField3.setHint(secrets.status(store.get("marks_url","")));
        SecretField.attach(ui,editTextField3,activity.getWindow(),()->{
            String auth=secrets.load(HomeLabApi.base(editTextField.getText().toString()));
            String user=editTextField2.getText().toString().trim()+":";
            return auth.startsWith(user)?auth.substring(user.length()):"";
        },editTextField,editTextField2);
        final android.widget.TextView textViewText = this.ui.text("", 15, -1051140);
        this.ui.add(linearLayoutCard, textViewText);
        this.ui.action(linearLayoutCard, "Speichern und synchronisieren", -3688961, new Runnable() { // from class: MarkerSettings$$ExternalSyntheticLambda4
            @Override // Runnable
            public final void run() {
                m68lambda$syncSettings$5$atmlautnermorlidriveMarkerSettings(editTextField, editTextField2, editTextField3, textViewText);
            }
        });
        this.activity.showSettings("Markierungen synchronisieren", linearLayoutColumn);
    }

    /* JADX INFO: renamed from: lambda$syncSettings$5$at-mlautner-morlidrive-MarkerSettings, reason: not valid java name */
    /* synthetic */ void m68lambda$syncSettings$5$atmlautnermorlidriveMarkerSettings(android.widget.EditText editText, android.widget.EditText editText2, android.widget.EditText editText3, android.widget.TextView textView) {
        String str;
        if (this.allowed.getAsBoolean()) {
            try {
                String strBase = HomeLabApi.base(editText.getText().toString());
                if (!strBase.toLowerCase(java.util.Locale.ROOT).endsWith(".json")) {
                    throw new IllegalArgumentException();
                }
                String strTrim = editText2.getText().toString().trim();
                if (strTrim.contains(":")) {
                    throw new IllegalArgumentException();
                }
                if (!strTrim.isEmpty()) {
                    if (editText3.length() > 0) {
                        str = strTrim + ":" + ((Object) editText3.getText());
                        this.secrets.save(strBase, str);
                    } else {
                        String strLoad = this.secrets.load(strBase);
                        if (!strLoad.startsWith(strTrim + ":")) {
                            throw new IllegalArgumentException();
                        }
                        str = strLoad;
                    }
                } else {
                    this.secrets.clear();
                    str = "";
                }
                this.store.set("marks_url", strBase);
                this.store.set("marks_user", strTrim);
                editText3.setText("");
                editText3.setHint(secrets.status(strBase));
                sync(strBase, str, textView);
            } catch (Exception unused) {
                textView.setText("Bitte HTTPS-Adresse einer .json-Datei und bei Anmeldung gültige Zugangsdaten eingeben.");
            }
        }
    }

    private void sync(final String str, final String str2, final android.widget.TextView textView) {
        if (!SYNCING.compareAndSet(false, true)) {
            textView.setText("Synchronisierung läuft bereits …");
        } else {
            textView.setText("Synchronisierung läuft …");
            new Thread(new Runnable() { // from class: MarkerSettings$$ExternalSyntheticLambda1
                @Override // Runnable
                public final void run() {
                    m67lambda$sync$7$atmlautnermorlidriveMarkerSettings(str, str2, textView);
                }
            }, "Marker synchronization").start();
        }
    }

    /* JADX INFO: renamed from: lambda$sync$7$at-mlautner-morlidrive-MarkerSettings, reason: not valid java name */
    /* synthetic */ void m67lambda$sync$7$atmlautnermorlidriveMarkerSettings(String str, String str2, final android.widget.TextView textView) {
        String message;
        try {
            try {
                Store store = new Store(this.context);
                try {
                    message = MarkerSync.synchronize(store, str, str2) + " Radar- und Gefahrenpunkte auf der gemeinsamen Karte.";
                    store.close();
                } catch (Throwable th) {
                    try {
                        store.close();
                    } catch (Throwable th2) {
                        th.addSuppressed(th2);
                    }
                    throw th;
                }
            } catch (java.io.IOException e) {
                message = (e.getMessage() == null || !(e.getMessage().startsWith("WebDAV") || e.getMessage().contains("ETag"))) ? "Abgleich fehlgeschlagen. WebDAV-Adresse, Verbindung und Zugang prüfen." : e.getMessage();
            } catch (Exception unused) {
                message = "Abgleich fehlgeschlagen. WebDAV-Datei prüfen.";
            }
            SYNCING.set(false);
            final String result = message;
            this.activity.runOnUiThread(new Runnable() { // from class: MarkerSettings$$ExternalSyntheticLambda0
                @Override // Runnable
                public final void run() {
                    m66lambda$sync$6$atmlautnermorlidriveMarkerSettings(textView, result);
                }
            });
        } catch (Throwable th3) {
            SYNCING.set(false);
            throw th3;
        }
    }

    /* JADX INFO: renamed from: lambda$sync$6$at-mlautner-morlidrive-MarkerSettings, reason: not valid java name */
    /* synthetic */ void m66lambda$sync$6$atmlautnermorlidriveMarkerSettings(android.widget.TextView textView, String str) {
        if (this.activity.isDestroyed() || this.activity.isFinishing()) {
            return;
        }
        textView.setText(str);
        this.activity.updateMapMarks();
    }
}
