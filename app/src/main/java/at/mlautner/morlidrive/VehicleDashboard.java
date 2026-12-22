package at.mlautner.morlidrive;

/* JADX INFO: loaded from: classes.dex */
final class VehicleDashboard {
    static final int BG = -15722464;
    static final int BLUE = -10308353;
    static final int CONSUMPTION = -4;
    static final int GPS = -1;
    static final int MUTED = -5324850;
    static final int ODO = -3;
    static final int PANEL = -14865609;
    static final int TEXT = -1116934;
    static final int TRIP = -2;
    private final MainActivity activity;
    private final Runnable back;
    private android.widget.LinearLayout grid;
    private android.widget.LinearLayout root;
    private android.widget.TextView status;
    private final Store store;
    private final java.util.ArrayList<VehicleDashboard.Tile> tiles = new java.util.ArrayList<>();
    private final java.util.ArrayList<VehicleDashboard.Meter> meters = new java.util.ArrayList<>();
    private int columns = 3;

    static final class Tile {
        boolean gauge;
        int id;
        boolean wide;

        Tile(int i, boolean z, boolean z2) {
            this.id = i;
            this.wide = z;
            this.gauge = z2;
        }
    }

    VehicleDashboard(MainActivity mainActivity, Store store, Runnable runnable) {
        this.activity = mainActivity;
        this.store = store;
        this.back = runnable;
        load();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int dp(int i) {
        return Math.round(i * this.activity.getResources().getDisplayMetrics().density);
    }

    private android.widget.LinearLayout box(boolean z) {
        android.widget.LinearLayout linearLayout = new android.widget.LinearLayout(this.activity);
        linearLayout.setOrientation(z ? android.widget.LinearLayout.VERTICAL : android.widget.LinearLayout.HORIZONTAL);
        return linearLayout;
    }

    private android.widget.TextView text(String str, int i, int i2) {
        android.widget.TextView textView = new android.widget.TextView(this.activity);
        textView.setText(str);
        textView.setTextSize(i);
        textView.setTextColor(i2);
        textView.setGravity(17);
        return textView;
    }

    private android.widget.Button btn(String str, final Runnable runnable) {
        android.widget.Button button = new android.widget.Button(this.activity);
        button.setText(str);
        button.setAllCaps(false);
        button.setTextColor(TEXT);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(PANEL));
        button.setOnClickListener(new android.view.View.OnClickListener() { // from class: VehicleDashboard$$ExternalSyntheticLambda4
            @Override // android.view.View.OnClickListener
            public final void onClick(android.view.View view) {
                runnable.run();
            }
        });
        return button;
    }

    private void load() {
        try {
            this.columns = Math.max(2, Math.min(4, Integer.parseInt(this.store.get("vehicle_columns", "3"))));
            org.json.JSONArray jSONArray = new org.json.JSONArray(this.store.get("vehicle_tiles", "[]"));
            java.util.HashSet hashSet = new java.util.HashSet();
            for (int i = 0; i < jSONArray.length(); i++) {
                org.json.JSONObject jSONObject = jSONArray.getJSONObject(i);
                int i2 = jSONObject.getInt("id");
                if (valid(i2) && hashSet.add(Integer.valueOf(i2))) {
                    this.tiles.add(new VehicleDashboard.Tile(i2, jSONObject.optBoolean("wide"), jSONObject.optBoolean("gauge")));
                }
            }
        } catch (Exception unused) {
        }
        if (this.tiles.isEmpty()) {
            int[] iArr = {GPS, 12, 5, 66, 47, 4, TRIP, ODO};
            for (int i3 = 0; i3 < 8; i3++) {
                int i4 = iArr[i3];
                this.tiles.add(new VehicleDashboard.Tile(i4, false, i4 == GPS || i4 == 12));
            }
        }
        request();
    }

    private boolean valid(int i) {
        return (i >= CONSUMPTION && i <= GPS) || ObdCodec.find(i) != null;
    }

    private void request() {
        java.util.LinkedHashSet linkedHashSet = new java.util.LinkedHashSet();
        for (VehicleDashboard.Tile tile : this.tiles) {
            if (tile.id > 0) {
                linkedHashSet.add(Integer.valueOf(tile.id));
            }
            if (tile.id == CONSUMPTION) {
                linkedHashSet.add(13);
                linkedHashSet.add(94);
            }
        }
        ObdClient.requested = java.util.Collections.unmodifiableSet(linkedHashSet);
    }

    private void save() {
        org.json.JSONArray jSONArray = new org.json.JSONArray();
        for (VehicleDashboard.Tile tile : this.tiles) {
            try {
                jSONArray.put(new org.json.JSONObject().put("id", tile.id).put("wide", tile.wide).put("gauge", tile.gauge));
            } catch (org.json.JSONException unused) {
            }
        }
        this.store.set("vehicle_columns", Integer.toString(this.columns));
        this.store.set("vehicle_tiles", jSONArray.toString());
        request();
    }

    android.view.View create() {
        android.widget.LinearLayout linearLayoutBox = box(true);
        this.root = linearLayoutBox;
        linearLayoutBox.setBackgroundColor(BG);
        android.widget.LinearLayout linearLayoutBox2 = box(false);
        linearLayoutBox2.addView(btn("‹ Cockpit", this.back));
        android.widget.TextView textViewText = text("Fahrzeugdaten", 16, TEXT);
        this.status = textViewText;
        linearLayoutBox2.addView(textViewText, new android.widget.LinearLayout.LayoutParams(0, GPS, 1.0f));
        linearLayoutBox2.addView(btn("Bearbeiten", new Runnable() { // from class: VehicleDashboard$$ExternalSyntheticLambda0
            @Override // Runnable
            public final void run() {
                edit();
            }
        }));
        this.root.addView(linearLayoutBox2, new android.widget.LinearLayout.LayoutParams(GPS, dp(52)));
        android.widget.ScrollView scrollView = new android.widget.ScrollView(this.activity);
        android.widget.LinearLayout linearLayoutBox3 = box(true);
        this.grid = linearLayoutBox3;
        scrollView.addView(linearLayoutBox3);
        this.root.addView(scrollView, new android.widget.LinearLayout.LayoutParams(GPS, 0, 1.0f));
        rebuild();
        return this.root;
    }

    private void rebuild() {
        android.widget.LinearLayout linearLayout = this.grid;
        if (linearLayout == null) {
            return;
        }
        linearLayout.removeAllViews();
        this.meters.clear();
        android.widget.LinearLayout linearLayoutBox = null;
        int i = 0;
        for (VehicleDashboard.Tile tile : this.tiles) {
            int i2 = tile.wide ? this.columns : 1;
            if (linearLayoutBox == null || i + i2 > this.columns) {
                if (linearLayoutBox != null && i < this.columns) {
                    linearLayoutBox.addView(new android.view.View(this.activity), new android.widget.LinearLayout.LayoutParams(0, 1, this.columns - i));
                }
                linearLayoutBox = box(false);
                this.grid.addView(linearLayoutBox, new android.widget.LinearLayout.LayoutParams(GPS, dp(155)));
                i = 0;
            }
            VehicleDashboard.Meter meter = new VehicleDashboard.Meter(tile);
            android.widget.LinearLayout.LayoutParams layoutParams = new android.widget.LinearLayout.LayoutParams(0, GPS, i2);
            layoutParams.setMargins(dp(4), dp(4), dp(4), dp(4));
            linearLayoutBox.addView(meter, layoutParams);
            this.meters.add(meter);
            i += i2;
        }
        if (linearLayoutBox != null && i < this.columns) {
            linearLayoutBox.addView(new android.view.View(this.activity), new android.widget.LinearLayout.LayoutParams(0, 1, this.columns - i));
        }
        update();
    }

    private boolean canEdit() {
        TripEngine.Fix fix = DriveService.latest;
        boolean z = fix != null && android.os.SystemClock.elapsedRealtime() - fix.mono <= TripEngine.START_MS && fix.kmh < 3.0d;
        if (!z) {
            android.widget.Toast.makeText(this.activity, "Bearbeiten nur im Stand mit gültigem GPS", android.widget.Toast.LENGTH_SHORT).show();
        }
        return z;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void edit() {
        if (canEdit()) {
            android.widget.LinearLayout linearLayoutBox = box(true);
            linearLayoutBox.addView(btn("+ Messwert hinzufügen", new Runnable() { // from class: VehicleDashboard$$ExternalSyntheticLambda10
                @Override // Runnable
                public final void run() {
                    choose();
                }
            }));
            linearLayoutBox.addView(btn("Spalten: " + this.columns, new Runnable() { // from class: VehicleDashboard$$ExternalSyntheticLambda11
                @Override // Runnable
                public final void run() {
                    m74lambda$edit$2$atmlautnermorlidriveVehicleDashboard();
                }
            }));
            for (final VehicleDashboard.Tile tile : new java.util.ArrayList<VehicleDashboard.Tile>(this.tiles)) {
                linearLayoutBox.addView(btn(name(tile.id) + "  •  " + (tile.wide ? "Breit" : "Kompakt") + " / " + (tile.gauge ? "Tacho" : "Zahl"), new Runnable() { // from class: VehicleDashboard$$ExternalSyntheticLambda1
                    @Override // Runnable
                    public final void run() {
                        m75lambda$edit$3$atmlautnermorlidriveVehicleDashboard(tile);
                    }
                }));
            }
            android.widget.ScrollView scrollView = new android.widget.ScrollView(this.activity);
            scrollView.addView(linearLayoutBox);
            final android.app.AlertDialog alertDialogCreate = new android.app.AlertDialog.Builder(this.activity).setTitle("Dashboard bearbeiten – Stand").setView(scrollView).setPositiveButton("Fertig", (android.content.DialogInterface.OnClickListener) null).create();
            alertDialogCreate.show();
            for (int index = 0; index < linearLayoutBox.getChildCount(); index++) {
                final int i = index;
                linearLayoutBox.getChildAt(i).setOnClickListener(new android.view.View.OnClickListener() { // from class: VehicleDashboard$$ExternalSyntheticLambda2
                    @Override // android.view.View.OnClickListener
                    public final void onClick(android.view.View view) {
                        m77lambda$edit$5$atmlautnermorlidriveVehicleDashboard(alertDialogCreate, i, view);
                    }
                });
            }
        }
    }

    /* JADX INFO: renamed from: lambda$edit$1$at-mlautner-morlidrive-VehicleDashboard, reason: not valid java name */
    /* synthetic */ void m73lambda$edit$1$atmlautnermorlidriveVehicleDashboard(android.content.DialogInterface dialogInterface, int i) {
        if (canEdit()) {
            this.columns = i + 2;
            save();
            rebuild();
        }
    }

    /* JADX INFO: renamed from: lambda$edit$2$at-mlautner-morlidrive-VehicleDashboard, reason: not valid java name */
    /* synthetic */ void m74lambda$edit$2$atmlautnermorlidriveVehicleDashboard() {
        if (canEdit()) {
            new android.app.AlertDialog.Builder(this.activity).setTitle("Spaltenzahl").setItems(new String[]{"2", "3", "4"}, new android.content.DialogInterface.OnClickListener() { // from class: VehicleDashboard$$ExternalSyntheticLambda3
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(android.content.DialogInterface dialogInterface, int i) {
                    m73lambda$edit$1$atmlautnermorlidriveVehicleDashboard(dialogInterface, i);
                }
            }).show();
        }
    }

    /* JADX INFO: renamed from: lambda$edit$4$at-mlautner-morlidrive-VehicleDashboard, reason: not valid java name */
    /* synthetic */ void m76lambda$edit$4$atmlautnermorlidriveVehicleDashboard(android.content.DialogInterface dialogInterface, int i) {
        if (canEdit()) {
            this.columns = i + 2;
            save();
            rebuild();
            edit();
        }
    }

    /* JADX INFO: renamed from: lambda$edit$5$at-mlautner-morlidrive-VehicleDashboard, reason: not valid java name */
    /* synthetic */ void m77lambda$edit$5$atmlautnermorlidriveVehicleDashboard(android.app.AlertDialog alertDialog, int i, android.view.View view) {
        alertDialog.dismiss();
        if (i == 0) {
            choose();
            return;
        }
        if (i == 1) {
            if (canEdit()) {
                new android.app.AlertDialog.Builder(this.activity).setTitle("Spaltenzahl").setItems(new String[]{"2", "3", "4"}, new android.content.DialogInterface.OnClickListener() { // from class: VehicleDashboard$$ExternalSyntheticLambda5
                    @Override // android.content.DialogInterface.OnClickListener
                    public final void onClick(android.content.DialogInterface dialogInterface, int i2) {
                        m76lambda$edit$4$atmlautnermorlidriveVehicleDashboard(dialogInterface, i2);
                    }
                }).show();
            }
        } else {
            int i2 = i - 2;
            if (i2 < this.tiles.size()) {
                m75lambda$edit$3$atmlautnermorlidriveVehicleDashboard(this.tiles.get(i2));
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void choose() {
        String str;
        if (canEdit()) {
            final java.util.ArrayList arrayList = new java.util.ArrayList();
            int[] iArr = {GPS, TRIP, ODO, CONSUMPTION};
            for (int i = 0; i < 4; i++) {
                arrayList.add(Integer.valueOf(iArr[i]));
            }
            for (ObdCodec.Signal signal : ObdCodec.SIGNALS) {
                arrayList.add(Integer.valueOf(signal.pid));
            }
            java.util.Iterator<VehicleDashboard.Tile> it = this.tiles.iterator();
            while (it.hasNext()) {
                arrayList.remove(Integer.valueOf(it.next().id));
            }
            java.util.Set<Integer> set = ObdClient.supported;
            String[] strArr = new String[arrayList.size()];
            for (int i2 = 0; i2 < arrayList.size(); i2++) {
                int iIntValue = ((Integer) arrayList.get(i2)).intValue();
                StringBuilder sbAppend = new StringBuilder().append(name(iIntValue));
                if (iIntValue < 0) {
                    str = "";
                } else if (set == null) {
                    str = " · noch ungeprüft";
                } else {
                    str = set.contains(Integer.valueOf(iIntValue)) ? " · unterstützt" : " · nicht gemeldet";
                }
                strArr[i2] = sbAppend.append(str).toString();
            }
            new android.app.AlertDialog.Builder(this.activity).setTitle("Messwert hinzufügen").setItems(strArr, new android.content.DialogInterface.OnClickListener() { // from class: VehicleDashboard$$ExternalSyntheticLambda6
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(android.content.DialogInterface dialogInterface, int i3) {
                    m71lambda$choose$6$atmlautnermorlidriveVehicleDashboard(arrayList, dialogInterface, i3);
                }
            }).setNegativeButton("Zurück", new android.content.DialogInterface.OnClickListener() { // from class: VehicleDashboard$$ExternalSyntheticLambda7
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(android.content.DialogInterface dialogInterface, int i3) {
                    m72lambda$choose$7$atmlautnermorlidriveVehicleDashboard(dialogInterface, i3);
                }
            }).show();
        }
    }

    /* JADX INFO: renamed from: lambda$choose$6$at-mlautner-morlidrive-VehicleDashboard, reason: not valid java name */
    /* synthetic */ void m71lambda$choose$6$atmlautnermorlidriveVehicleDashboard(java.util.List list, android.content.DialogInterface dialogInterface, int i) {
        if (canEdit()) {
            this.tiles.add(new VehicleDashboard.Tile(((Integer) list.get(i)).intValue(), false, false));
            save();
            rebuild();
            edit();
        }
    }

    /* JADX INFO: renamed from: lambda$choose$7$at-mlautner-morlidrive-VehicleDashboard, reason: not valid java name */
    /* synthetic */ void m72lambda$choose$7$atmlautnermorlidriveVehicleDashboard(android.content.DialogInterface dialogInterface, int i) {
        edit();
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX INFO: renamed from: tileOptions, reason: merged with bridge method [inline-methods] */
    public void m75lambda$edit$3$atmlautnermorlidriveVehicleDashboard(final VehicleDashboard.Tile tile) {
        if (canEdit()) {
            new android.app.AlertDialog.Builder(this.activity).setTitle(name(tile.id)).setItems(new String[]{"Nach vorne verschieben", "Nach hinten verschieben", "Kompakt / ganze Zeile", "Zahl / Tacho", "Entfernen"}, new android.content.DialogInterface.OnClickListener() { // from class: VehicleDashboard$$ExternalSyntheticLambda8
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(android.content.DialogInterface dialogInterface, int i) {
                    m78lambda$tileOptions$8$atmlautnermorlidriveVehicleDashboard(tile, dialogInterface, i);
                }
            }).setNegativeButton("Zurück", new android.content.DialogInterface.OnClickListener() { // from class: VehicleDashboard$$ExternalSyntheticLambda9
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(android.content.DialogInterface dialogInterface, int i) {
                    m79lambda$tileOptions$9$atmlautnermorlidriveVehicleDashboard(dialogInterface, i);
                }
            }).show();
        }
    }

    /* JADX INFO: renamed from: lambda$tileOptions$8$at-mlautner-morlidrive-VehicleDashboard, reason: not valid java name */
    /* synthetic */ void m78lambda$tileOptions$8$atmlautnermorlidriveVehicleDashboard(VehicleDashboard.Tile tile, android.content.DialogInterface dialogInterface, int i) {
        int iIndexOf;
        if (canEdit() && (iIndexOf = this.tiles.indexOf(tile)) >= 0) {
            if (i == 0 && iIndexOf > 0) {
                java.util.Collections.swap(this.tiles, iIndexOf, iIndexOf + GPS);
            }
            if (i == 1 && iIndexOf < this.tiles.size() - 1) {
                java.util.Collections.swap(this.tiles, iIndexOf, iIndexOf + 1);
            }
            if (i == 2) {
                tile.wide = !tile.wide;
            }
            if (i == 3) {
                tile.gauge = !tile.gauge;
            }
            if (i == 4 && this.tiles.size() > 1) {
                this.tiles.remove(tile);
            }
            save();
            rebuild();
            edit();
        }
    }

    /* JADX INFO: renamed from: lambda$tileOptions$9$at-mlautner-morlidrive-VehicleDashboard, reason: not valid java name */
    /* synthetic */ void m79lambda$tileOptions$9$atmlautnermorlidriveVehicleDashboard(android.content.DialogInterface dialogInterface, int i) {
        edit();
    }

    void update() {
        android.widget.TextView textView = this.status;
        if (textView == null) {
            return;
        }
        textView.setText("Fahrzeugdaten · " + ObdClient.status);
        java.util.Iterator<VehicleDashboard.Meter> it = this.meters.iterator();
        while (it.hasNext()) {
            it.next().invalidate();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public String name(int i) {
        if (i == CONSUMPTION) {
            return "Momentanverbrauch (berechnet)";
        }
        if (i == ODO) {
            return "GPS-Kilometerstand";
        }
        if (i != TRIP) {
            return i != GPS ? ObdCodec.find(i).name : "GPS-Geschwindigkeit";
        }
        return "Fahrtstrecke";
    }

    /* JADX INFO: Access modifiers changed from: private */
    public String unit(int i) {
        if (i == CONSUMPTION) {
            return "l/100 km";
        }
        if (i == ODO || i == TRIP) {
            return "km";
        }
        return i != GPS ? ObdCodec.find(i).unit : "km/h";
    }

    /* JADX INFO: Access modifiers changed from: private */
    final class Meter extends android.view.View {
        final android.graphics.Paint p;
        final VehicleDashboard.Tile t;

        Meter(VehicleDashboard.Tile tile) {
            super(VehicleDashboard.this.activity);
            this.p = new android.graphics.Paint(3);
            this.t = tile;
            setBackgroundColor(VehicleDashboard.PANEL);
            setOnLongClickListener(new android.view.View.OnLongClickListener() { // from class: VehicleDashboard$Meter$$ExternalSyntheticLambda0
                @Override // android.view.View.OnLongClickListener
                public final boolean onLongClick(android.view.View view) {
                    return m80lambda$new$0$atmlautnermorlidriveVehicleDashboard$Meter(view);
                }
            });
        }

        private void line(android.graphics.Canvas canvas, String str, float f, int i, int i2) {
            this.p.setColor(i2);
            this.p.setTextAlign(android.graphics.Paint.Align.CENTER);
            float fDp = VehicleDashboard.this.dp(i);
            while (true) {
                this.p.setTextSize(fDp);
                if (this.p.measureText(str) <= getWidth() - VehicleDashboard.this.dp(12) || fDp <= VehicleDashboard.this.dp(8)) {
                    break;
                } else {
                    fDp -= 1.0f;
                }
            }
            canvas.drawText(str, getWidth() / 2.0f, f, this.p);
        }

        /* JADX INFO: renamed from: lambda$new$0$at-mlautner-morlidrive-VehicleDashboard$Meter, reason: not valid java name */
        /* synthetic */ boolean m80lambda$new$0$atmlautnermorlidriveVehicleDashboard$Meter(android.view.View view) {
            VehicleDashboard.this.m75lambda$edit$3$atmlautnermorlidriveVehicleDashboard(this.t);
            return true;
        }

        @Override // android.view.View
        protected void onDraw(android.graphics.Canvas canvas) {
            int i;
            double d;
            int i2;
            super.onDraw(canvas);
            float width = getWidth();
            float height = getHeight();
            double dValue = VehicleDashboard.this.value(this.t.id);
            line(canvas, VehicleDashboard.this.name(this.t.id), VehicleDashboard.this.dp(22), 14, VehicleDashboard.MUTED);
            if (this.t.gauge) {
                ObdCodec.Signal signalFind = ObdCodec.find(this.t.id);
                double d2 = signalFind == null ? 0.0d : signalFind.min;
                if (signalFind == null) {
                    if (this.t.id == VehicleDashboard.GPS) {
                        i2 = 240;
                    } else if (this.t.id == VehicleDashboard.CONSUMPTION) {
                        i2 = 30;
                    } else {
                        i2 = this.t.id == VehicleDashboard.TRIP ? 500 : 500000;
                    }
                    d = i2;
                } else {
                    d = signalFind.max;
                }
                float fMin = Math.min(0.38f * width, 0.34f * height);
                float f = width / 2.0f;
                float f2 = 0.56f * height;
                this.p.setStyle(android.graphics.Paint.Style.STROKE);
                this.p.setStrokeWidth(VehicleDashboard.this.dp(7));
                this.p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                this.p.setColor(-13285803);
                android.graphics.RectF rectF = new android.graphics.RectF(f - fMin, f2 - fMin, f + fMin, f2 + fMin);
                canvas.drawArc(rectF, 150.0f, 240.0f, false, this.p);
                if (Double.isFinite(dValue)) {
                    this.p.setColor(VehicleDashboard.BLUE);
                    canvas.drawArc(rectF, 150.0f, (float) (Math.max(0.0d, Math.min(1.0d, (dValue - d2) / (d - d2))) * 240.0d), false, this.p);
                }
                this.p.setStyle(android.graphics.Paint.Style.FILL);
            }
            if (this.t.id < 0) {
                i = this.t.id == VehicleDashboard.GPS ? 0 : 1;
            } else {
                i = ObdCodec.find(this.t.id).decimals;
            }
            line(canvas, Double.isFinite(dValue) ? String.format(java.util.Locale.GERMANY, "%,." + i + "f", Double.valueOf(dValue)) : "–", height * 0.64f, 31, VehicleDashboard.TEXT);
            line(canvas, VehicleDashboard.this.unit(this.t.id), height * 0.84f, 12, VehicleDashboard.MUTED);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public double value(int i) {
        TripEngine.Fix fix = DriveService.latest;
        ObdClient.Snapshot snapshot = ObdClient.latest;
        if (i == CONSUMPTION) {
            if (snapshot == null) {
                return Double.NaN;
            }
            double d = snapshot.get(13);
            double d2 = snapshot.get(94);
            if (d >= 5.0d) {
                return (d2 * 100.0d) / d;
            }
            return Double.NaN;
        }
        if (i == ODO) {
            if (this.store.calibrated()) {
                return this.store.odo();
            }
            return Double.NaN;
        }
        if (i == TRIP) {
            return DriveService.tripMeters / 1000.0d;
        }
        if (i != GPS) {
            if (snapshot == null) {
                return Double.NaN;
            }
            return snapshot.get(i);
        }
        if (fix == null || android.os.SystemClock.elapsedRealtime() - fix.mono > TripEngine.START_MS) {
            return Double.NaN;
        }
        return fix.kmh;
    }
}

