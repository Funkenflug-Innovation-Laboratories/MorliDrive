package at.mlautner.morlidrive;

/* JADX INFO: loaded from: classes.dex */
final class DawarichSettings {
    static final java.util.concurrent.atomic.AtomicBoolean SYNCING = new java.util.concurrent.atomic.AtomicBoolean();
    private final MainActivity activity;
    private final java.util.function.BooleanSupplier allowed;
    private final android.content.Context context;
    private final ApiCredentials secrets;
    private final Store store;
    private final DriveUi ui;

    DawarichSettings(MainActivity mainActivity, Store store, DriveUi driveUi, java.util.function.BooleanSupplier booleanSupplier) {
        this.activity = mainActivity;
        android.content.Context applicationContext = mainActivity.getApplicationContext();
        this.context = applicationContext;
        this.store = store;
        this.ui = driveUi;
        this.allowed = booleanSupplier;
        this.secrets = new ApiCredentials(applicationContext, "dawarich");
    }

    void show() {
        android.widget.LinearLayout linearLayoutColumn = this.ui.column();
        android.widget.LinearLayout linearLayoutCard = this.ui.card(linearLayoutColumn, "Verbindung", -3688961);
        final android.widget.EditText editTextField = this.ui.field(linearLayoutCard, "Serveradresse", "https://dawarich.example.at", this.store.get("dawarich_url", ""), 17);
        final android.widget.EditText editTextField2 = this.ui.field(linearLayoutCard, "API-Schlüssel", "Leer lassen, um den gespeicherten Schlüssel zu behalten", "", 129);
        SecretField.attach(ui,editTextField2,activity.getWindow(),
                ()->secrets.load(HomeLabApi.base(editTextField.getText().toString())),editTextField);
        ui.add(linearLayoutCard,ui.text("Leer lassen zum Behalten. Mit dem Auge 20 Sekunden anzeigen.",13,DriveUi.MUTED));
        editTextField2.setHint(secrets.status(this.store.get("dawarich_url", "")));
        boolean firstSetup=store.get("dawarich_url","").isEmpty();
        android.widget.CheckBox initial=new android.widget.CheckBox(activity);
        if(firstSetup){
            initial.setText("Automatisch auch während der Fahrt senden · alle offenen und künftigen GPS-Punkte aller Fahrzeuge, einschließlich Privatfahrten");
            initial.setTextColor(DriveUi.TEXT);
            initial.setChecked(true);
            ui.add(linearLayoutCard,initial);
        }
        this.ui.action(linearLayoutCard, "Dawarich speichern", -3688961, new Runnable() { // from class: DawarichSettings$$ExternalSyntheticLambda0
            @Override // Runnable
            public final void run() {
                m2lambda$show$0$atmlautnermorlidriveDawarichSettings(editTextField, editTextField2, firstSetup && initial.isChecked());
            }
        });
        ServiceCheck.add(activity,ui,linearLayoutCard,store,secrets,false);
        this.ui.action(linearLayoutCard, "API-Schlüssel entfernen", -13181, new Runnable() { // from class: DawarichSettings$$ExternalSyntheticLambda1
            @Override // Runnable
            public final void run() {
                m3lambda$show$1$atmlautnermorlidriveDawarichSettings(editTextField2);
            }
        });
        android.widget.LinearLayout linearLayoutCard2 = this.ui.card(linearLayoutColumn, "Fahrzeug-Kennungen in Dawarich", -8141313);
        org.json.JSONArray jSONArrayVehicles = this.store.vehicles();
        String str = this.store.get("tracker_device", "");
        for (int i = 0; i < jSONArrayVehicles.length(); i++) {
            org.json.JSONObject jSONObjectOptJSONObject = jSONArrayVehicles.optJSONObject(i);
            String strOptString = jSONObjectOptJSONObject.optString("name");
            String strTrackerId = HomeLabApi.trackerId(str, jSONObjectOptJSONObject.optString("tracker"));
            DriveUi driveUi = this.ui;
            StringBuilder sb = new StringBuilder();
            if (strOptString.isEmpty()) {
                strOptString = "Erstes Fahrzeug";
            }
            android.widget.TextView textViewText = driveUi.text(sb.append(strOptString).append("\n").append(strTrackerId).toString(), 15, -4996399);
            textViewText.setTextIsSelectable(true);
            this.ui.add(linearLayoutCard2, textViewText);
        }
        android.widget.LinearLayout linearLayoutCard3 = this.ui.card(linearLayoutColumn, "GPS-Punkte übertragen", -8141313);
        android.widget.CheckBox auto=new android.widget.CheckBox(activity);
        auto.setText("Automatisch an Dawarich senden");
        auto.setTextColor(DriveUi.TEXT);
        auto.setChecked(SyncJob.enabled(store));
        if(!firstSetup)ui.add(linearLayoutCard3,auto);
        ui.add(linearLayoutCard3,ui.text((int)store.sum("SELECT COUNT(*) FROM points WHERE synced=0")+" offene Punkte · Alle Fahrzeuge, auch private Fahrten. Bei Netz auch während der Fahrt. Ohne Netz werden Punkte später nachgesendet.",14,DriveUi.MUTED));
        auto.setOnClickListener(v->{
            if(!auto.isChecked()){SyncJob.enable(context,store,false);return;}
            auto.setChecked(false);
            String url=store.get("dawarich_url","");
            try{
                if(url.isEmpty() || secrets.load(url).isEmpty())throw new IllegalStateException();
            }catch(Exception e){activity.toast("Zuerst die Verbindung speichern");return;}
            new DriveDialog(activity).setTitle("GPS-Punkte übertragen?")
                .setMessage("Alle offenen und künftigen GPS-Punkte aller Fahrzeuge werden automatisch an "+url+" gesendet. Das umfasst auch Privatfahrten.")
                .setNegativeButton("Abbrechen",null).setPositiveButton("Aktivieren",(d,i)->{
                    SyncJob.enable(context,store,true);auto.setChecked(true);
                }).show();
        });
        DriveUi driveUi2 = this.ui;
        driveUi2.add(linearLayoutCard3, driveUi2.text("Manuell bis zu 100 Punkte je Aufruf. Automatisch wird die ganze Warteschlange abgearbeitet. Übertrage jede Fahrt nur von einem Gerät.", 15, -4996399));
        final android.widget.TextView textViewText2 = this.ui.text(SYNCING.get() ? "Übertragung läuft …" : "", 15, -4996399);
        this.ui.add(linearLayoutCard3, textViewText2);
        this.ui.action(linearLayoutCard3, "Mit gespeicherter Verbindung senden", -8141313, new Runnable() { // from class: DawarichSettings$$ExternalSyntheticLambda2
            @Override // Runnable
            public final void run() {
                m4lambda$show$2$atmlautnermorlidriveDawarichSettings(textViewText2);
            }
        });
        this.activity.showSettings("Dawarich", linearLayoutColumn);
    }

    /* JADX INFO: renamed from: lambda$show$0$at-mlautner-morlidrive-DawarichSettings, reason: not valid java name */
    /* synthetic */ void m2lambda$show$0$atmlautnermorlidriveDawarichSettings(android.widget.EditText editText, android.widget.EditText editText2,boolean enable) {
        if (this.allowed.getAsBoolean()) {
            try {
                String strBase = HomeLabApi.base(editText.getText().toString());
                String strTrim = editText2.getText().toString().trim();
                if (strTrim.isEmpty()) {
                    strTrim = this.secrets.load(strBase);
                }
                if (strTrim.isEmpty()) {
                    editText2.setError("API-Schlüssel eingeben");
                    return;
                }
                if(!strBase.equals(store.get("dawarich_url","")) || !editText2.getText().toString().trim().isEmpty())SyncJob.enable(context,store,false);
                if (!editText2.getText().toString().trim().isEmpty()) this.secrets.save(strBase, strTrim);
                editText2.setHint(secrets.status(strBase));
                this.store.set("dawarich_url", strBase);
                if(enable)SyncJob.enable(context,store,true);
                editText.setText(strBase);
                editText2.setText("");
                this.activity.toast("Dawarich gespeichert");show();
            } catch (Exception unused) {
                this.activity.toast("HTTPS-Adresse und API-Schlüssel prüfen.");
            }
        }
    }

    /* JADX INFO: renamed from: lambda$show$1$at-mlautner-morlidrive-DawarichSettings, reason: not valid java name */
    /* synthetic */ void m3lambda$show$1$atmlautnermorlidriveDawarichSettings(android.widget.EditText editText) {
        if (this.allowed.getAsBoolean()) {
            SyncJob.enable(context,store,false);this.secrets.clear();show();
            editText.setHint("Noch kein Schlüssel gespeichert");
            editText.setText("");
            this.activity.toast("Dawarich-Schlüssel entfernt");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX INFO: renamed from: send, reason: merged with bridge method [inline-methods] */
    public void m4lambda$show$2$atmlautnermorlidriveDawarichSettings(final android.widget.TextView textView) {
        if (this.allowed.getAsBoolean()) {
            final String str = this.store.get("dawarich_url", "");
            try {
                HomeLabApi.base(str);
                final String strLoad = this.secrets.load(str);
                if (strLoad.isEmpty()) {
                    throw new IllegalStateException();
                }
                if (!SYNCING.compareAndSet(false, true)) {
                    textView.setText("Übertragung läuft bereits.");
                } else {
                    textView.setText("GPS-Punkte werden übertragen …");
                    new Thread(new Runnable() { // from class: DawarichSettings$$ExternalSyntheticLambda4
                        @Override // Runnable
                        public final void run() {
                            m1lambda$send$4$atmlautnermorlidriveDawarichSettings(str, strLoad, textView);
                        }
                    }, "Dawarich transfer").start();
                }
            } catch (Exception unused) {
                textView.setText("Zuerst Serveradresse und API-Schlüssel speichern.");
            }
        }
    }

    /* JADX INFO: renamed from: lambda$send$4$at-mlautner-morlidrive-DawarichSettings, reason: not valid java name */
    /* synthetic */ void m1lambda$send$4$atmlautnermorlidriveDawarichSettings(String str, String str2, final android.widget.TextView textView) {
        int count = 0;
        String message;
        try (Store store = new Store(this.context)) {
            org.json.JSONArray pending = store.pending();
            for (int i = 0; i < pending.length(); i++) {
                org.json.JSONObject point = pending.getJSONObject(i);
                SyncJob.deliver(store,point,p->HomeLabApi.sendPoint(str,str2,store.get("tracker_device",""),p));
                count++;
            }
            message = count == 0 ? "Keine offenen GPS-Punkte." : count + " Punkte übertragen.";
        } catch (Exception failure) {
            message = count + " Punkte übertragen. Offene Punkte bleiben lokal gespeichert.";
        } finally {
            SYNCING.set(false);
        }
        final String result = message;
        activity.runOnUiThread(() -> m0lambda$send$3$atmlautnermorlidriveDawarichSettings(textView, result));
    }

    /* JADX INFO: renamed from: lambda$send$3$at-mlautner-morlidrive-DawarichSettings, reason: not valid java name */
    /* synthetic */ void m0lambda$send$3$atmlautnermorlidriveDawarichSettings(android.widget.TextView textView, String str) {
        if (this.activity.isFinishing() || this.activity.isDestroyed()) {
            return;
        }
        textView.setText(str);
        this.activity.toast(str);
    }
}
