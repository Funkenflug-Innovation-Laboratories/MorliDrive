package at.mlautner.morlidrive;

/* JADX INFO: loaded from: classes.dex */
final class VehicleDashboard {
    static final int BG = 0xff0c1522;
    static final int BLUE = 0xff69cfff;
    static final int PER_MINUTE = -5;
    static final int CONSUMPTION = -4;
    static final int GPS = -1;
    static final int MUTED = -5324850;
    static final int ODO = -3;
    static final int PANEL = 0xff172536;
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
        return new DriveUi(activity).button(str,BLUE,false,runnable);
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
            int[] iArr = {GPS, 12, 5, 92, 47, 94, PER_MINUTE, 66, 4, 15, 13, TRIP, ODO};
            for (int i3 = 0; i3 < iArr.length; i3++) {
                int i4 = iArr[i3];
                this.tiles.add(new VehicleDashboard.Tile(i4, false, i4 == GPS || i4 == 12));
            }
        }
        request();
    }

    private boolean valid(int i) {
        return (i >= PER_MINUTE && i <= GPS) || ObdCodec.find(i) != null;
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

    boolean showingSensors() { return all; }
    private boolean all;
    private java.util.Set<Integer> displayed;
    private android.widget.ScrollView scroll;
    private android.widget.Button overview, sensors, customize, profile;
    private long profileId;
    private Cockpit97 tank;
    private android.widget.TextView raw;
    private GuidanceBar guidance;
    private boolean estimated,manual,calculatedFlow;
    private double fallback;
    private java.util.Set<Integer> unreported=java.util.Collections.emptySet();
    private static final int[] FIRST={47,92,94,PER_MINUTE};

    android.view.View create(boolean showAll) {
        all=showAll;
        if(!store.obdMac().isEmpty())ObdClient.testForFiveMinutes();
        root=box(true);
        root.setBackgroundColor(BG);
        root.setPadding(dp(6),dp(4),dp(6),0);
        android.widget.LinearLayout bar=box(false);
        bar.setGravity(android.view.Gravity.CENTER_VERTICAL);
        bar.addView(btn("‹ Cockpit",back));
        profile=btn("",activity::vehiclePicker);
        profile.setSingleLine(true);
        profile.setEllipsize(android.text.TextUtils.TruncateAt.END);
        android.widget.LinearLayout.LayoutParams slot=new android.widget.LinearLayout.LayoutParams(0,dp(48),1);
        slot.setMargins(dp(5),0,dp(5),0);
        bar.addView(profile,slot);
        showProfile();
        customize=btn("Anpassen",()->{ if(canEdit()){mode(false);edit();} });
        bar.addView(customize);
        root.addView(bar,new android.widget.LinearLayout.LayoutParams(-1,dp(54)));
        guidance=new GuidanceBar(activity);
        root.addView(guidance,-1,-2);
        android.widget.LinearLayout tabs=box(false);
        overview=btn("Meine Anzeigen",()->mode(false));
        sensors=btn("Live-Sensoren",()->mode(true));
        for(android.widget.Button b:new android.widget.Button[]{overview,sensors}){
            android.widget.LinearLayout.LayoutParams lp=new android.widget.LinearLayout.LayoutParams(0,dp(48),1);
            lp.setMargins(dp(4),0,dp(4),0);
            tabs.addView(b,lp);
        }
        root.addView(tabs);
        status=text("",13,MUTED);
        status.setPadding(dp(6),dp(7),dp(6),dp(7));
        root.addView(status,new android.widget.LinearLayout.LayoutParams(-1,-2));
        scroll=new android.widget.ScrollView(activity);
        grid=box(true);
        scroll.addView(grid);
        root.addView(scroll,new android.widget.LinearLayout.LayoutParams(-1,0,1));
        rebuild();
        return root;
    }

    private void mode(boolean showAll) {
        if (all==showAll) return;
        if (!showAll) ObdClient.exploreUntil=0;
        all=showAll;
        rebuild();
        scroll.scrollTo(0,0);
    }

    private void styleTab(android.widget.Button button, boolean selected) {
        button.setSelected(selected);
        button.setBackground(new DriveUi(activity).panel(selected?0xff16435a:PANEL,14,
                selected?BLUE:0xff2b4155));
        button.setTextColor(selected?0xffb7edff:MUTED);
    }

    private void rebuild() {
        if(grid==null)return;
        styleTab(overview,!all);
        styleTab(sensors,all);
        displayed=ObdClient.supported;
        java.util.List<Tile> visible=new java.util.ArrayList<>();
        if(!all) visible.addAll(tiles);
        else {
            java.util.Set<Integer> ids=new java.util.LinkedHashSet<>();
            for(int id:FIRST)ids.add(id);
            ObdClient.Snapshot data=ObdClient.latest;
            unreported=data==null?java.util.Collections.emptySet():data.values.keySet();
            for(ObdCodec.Signal s:ObdCodec.SIGNALS)
                if((displayed==null?unreported:displayed).contains(s.pid))ids.add(s.pid);
            for(int id:ids)visible.add(new Tile(id,false,false));
        }
        grid.removeAllViews();
        meters.clear();
        int width=activity.getResources().getConfiguration().screenWidthDp;
        int count=Math.min(all?4:columns,Math.max(1,(width-12)/151));
        android.widget.LinearLayout row=null;
        int used=0;
        for(Tile tile:visible) {
            int span=tile.wide?count:1;
            if(row==null||used+span>count){
                if(row!=null && used<count) row.addView(new android.view.View(activity),new android.widget.LinearLayout.LayoutParams(0,1,count-used));
                row=box(false);
                grid.addView(row,new android.widget.LinearLayout.LayoutParams(-1,dp(168)));
                used=0;
            }
            Meter meter=new Meter(tile);
            android.widget.LinearLayout.LayoutParams lp=new android.widget.LinearLayout.LayoutParams(0,-1,span);
            lp.setMargins(dp(4),dp(4),dp(4),dp(4));
            row.addView(meter,lp);meters.add(meter);used+=span;
        }
        if(row!=null && used<count)row.addView(new android.view.View(activity),new android.widget.LinearLayout.LayoutParams(0,1,count-used));
        raw=null;
        if(all){
            raw=text("",13,MUTED);
            raw.setGravity(android.view.Gravity.START);
            raw.setPadding(dp(14),dp(10),dp(14),dp(18));
            raw.setTypeface(android.graphics.Typeface.MONOSPACE);
            grid.addView(raw,new android.widget.LinearLayout.LayoutParams(-1,-2));
        }
        update();
    }

    static double speed(){
        long now=android.os.SystemClock.elapsedRealtime();
        double obd=SpeedDial.liveObd(ObdClient.latest,now);
        if(Double.isFinite(obd))return obd;
        TripEngine.Fix fix=DriveService.latest;
        if(fix==null || now<fix.mono || now-fix.mono>TripEngine.START_MS)return Double.NaN;
        return fix.kmh<3 ? 0 : fix.kmh;
    }
    static boolean editable(){return speed()==0;}
    static boolean moving(){return speed()>0;}

    private boolean canEdit() {
        boolean z=!NavTools.locked(activity);
        if (!z) {
            android.widget.Toast.makeText(this.activity, "Bearbeiten nur im Stand", android.widget.Toast.LENGTH_SHORT).show();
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
            final android.app.AlertDialog alertDialogCreate = new DriveDialog(this.activity).setTitle("Dashboard bearbeiten – Stand").setView(scrollView).setPositiveButton("Fertig", (android.content.DialogInterface.OnClickListener) null).create();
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
            new DriveDialog(this.activity).setTitle("Spaltenzahl").setItems(new String[]{"2", "3", "4"}, new android.content.DialogInterface.OnClickListener() { // from class: VehicleDashboard$$ExternalSyntheticLambda3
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
                new DriveDialog(this.activity).setTitle("Spaltenzahl").setItems(new String[]{"2", "3", "4"}, new android.content.DialogInterface.OnClickListener() { // from class: VehicleDashboard$$ExternalSyntheticLambda5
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
            int[] iArr = {GPS, TRIP, ODO, CONSUMPTION, PER_MINUTE};
            for (int i = 0; i < iArr.length; i++) {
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
            new DriveDialog(this.activity).setTitle("Messwert hinzufügen").setItems(strArr, new android.content.DialogInterface.OnClickListener() { // from class: VehicleDashboard$$ExternalSyntheticLambda6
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
            new DriveDialog(this.activity).setTitle(name(tile.id)).setItems(new String[]{"Nach vorne verschieben", "Nach hinten verschieben", "Kompakt / ganze Zeile", "Zahl / Tacho", "Entfernen"}, new android.content.DialogInterface.OnClickListener() { // from class: VehicleDashboard$$ExternalSyntheticLambda8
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

    private void showProfile(){
        profileId=store.activeVehicle();
        tank=new Cockpit97(store);
        String caption=activity.vehicleCaption();
        profile.setText("▾  "+caption);
        profile.setContentDescription("Fahrzeug wechseln · "+caption);
    }

    void update() {
        if(status==null)return;
        guidance.update(DriveService.latest);
        if(profileId!=store.activeVehicle()){
            showProfile();
            rebuild();
            return;
        }
        profile.setEnabled(!NavTools.locked(activity));
        customize.setVisibility(!NavTools.locked(activity)?android.view.View.VISIBLE:android.view.View.INVISIBLE);
        if(all && displayed!=ObdClient.supported){rebuild();return;}
        long now=android.os.SystemClock.elapsedRealtime();
        if(all)ObdClient.exploreUntil=now+2500;
        ObdClient.Snapshot data=ObdClient.latest;
        if(all && displayed==null && data!=null && !unreported.equals(data.values.keySet())){rebuild();return;}
        estimated=data==null || !Double.isFinite(data.get(47));
        calculatedFlow=data!=null && data.estimatedFlow();
        fallback=estimated?tank.estimate():Double.NaN;
        manual=estimated && !Double.isFinite(fallback) && Double.isFinite(tank.manualPercent);
        if(manual)fallback=tank.manualPercent;
        int received=0;
        for(Meter m:meters){
            double v=value(m.t.id);
            if(m.t.id>0 && data!=null && Double.isFinite(data.get(m.t.id)))received++;
            m.refresh(now/1000,v);
        }
        boolean connected="OBD verbunden".equals(ObdClient.status);
        status.setTextColor(connected?0xff75e4c4:MUTED);
        String count=all?"   ·   "+received+" Messwerte   ·   Verlauf 60 s":"";
        DriveUi.updateText(status,(connected?"●  Verbunden":ObdClient.status)+count);
        if(raw!=null){
            StringBuilder rows=new StringBuilder("OBD-Rohdaten · Modus 01");
            if(displayed!=null || data!=null){
                java.util.Set<Integer> ids=new java.util.TreeSet<>(displayed!=null?displayed:data.raw.keySet());
                if(data!=null)ids.addAll(data.raw.keySet());
                for(int p:ids){
                    String hex=data!=null && data.fresh(p)?data.raw.get(p):null;
                    rows.append(String.format(java.util.Locale.ROOT,"\n%02X  ",p));
                    ObdCodec.Signal signal=ObdCodec.find(p);
                    if(signal!=null)rows.append(signal.name).append("  ");
                    rows.append(hex==null?"–":hex);
                }
            }
            DriveUi.updateText(raw,rows.toString());
        }
    }

    public String name(int i) {
        if(i==PER_MINUTE)return "Verbrauch · Minute";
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
        if(i==PER_MINUTE)return "l/min";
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
        final Tile t;
        final LiveData series;
        final android.graphics.Paint ink=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        final android.graphics.Path plot=new android.graphics.Path();
        final android.graphics.RectF arc=new android.graphics.RectF();
        final int accent;
        final String title,unitText;
        final ObdCodec.Signal signal;
        String reading="–",range="";
        double current=Double.NaN;

        Meter(Tile tile) {
            super(activity);
            t=tile;signal=ObdCodec.find(tile.id);
            series=DriveService.history.series(profileId,tile.id);
            title=name(t.id);unitText=unit(t.id);
            accent=unitText.equals("°C")?0xffffbb72:
                    unitText.equals("%")?0xff73e0bc:t.id==66?0xffc7afff:BLUE;
            setBackground(new DriveUi(activity).panel(PANEL,18,0xff293c51));
            if(t.id==47)setOnClickListener(v->Comfort.tank(activity,store,()->{
                tank.recalc();
                update();
            }));
            if(!all)setOnLongClickListener(v->{m75lambda$edit$3$atmlautnermorlidriveVehicleDashboard(t);return true;});
        }
        String format(double v){
            if(!Double.isFinite(v))return "–";
            int decimals=signal!=null?signal.decimals:t.id==PER_MINUTE?3:t.id==GPS?0:1;
            return String.format(java.util.Locale.GERMANY,"%,."+decimals+"f",v);
        }
        void refresh(long sec,double v){
            current=v;
            series.add(sec,v);
            boolean approx=t.id==47 && estimated && !manual ||
                    calculatedFlow && (t.id==94 || t.id==PER_MINUTE || t.id==CONSUMPTION);
            reading=(approx && Double.isFinite(v)?"≈ ":"")+format(v);
            range=Double.isFinite(series.min())?"Min "+format(series.min())+"   Max "+format(series.max()):"";
            if(t.id==47 && manual)range="Manuell eingetragen";
            if(!Double.isFinite(v) && (t.id==47 || t.id==92 || t.id==94 || t.id==PER_MINUTE)){
                range=t.id==47?"Antippen zum Einstellen":ObdClient.latest==null?"Warte auf OBD":"Kein OBD-Wert";
            }
            setContentDescription(title+", "+(Double.isFinite(v)?reading+" "+unitText:"kein Messwert")+", "+range);
            invalidate();
        }
        void caption(android.graphics.Canvas c,String s,float y,int size,int color,boolean bold){
            ink.setStyle(android.graphics.Paint.Style.FILL);
            ink.setTextAlign(android.graphics.Paint.Align.CENTER);
            ink.setTypeface(bold?android.graphics.Typeface.DEFAULT_BOLD:android.graphics.Typeface.DEFAULT);
            ink.setColor(color);
            ink.setTextSize(dp(size));
            float max=getWidth()-dp(18);
            float actual=ink.measureText(s);
            if(actual>max && max>0)ink.setTextSize(ink.getTextSize()*max/actual);
            c.drawText(s,getWidth()/2f,dp(Math.round(y)),ink);
        }
        @Override protected void onDraw(android.graphics.Canvas c){
            float w=getWidth(), mid=w/2;
            boolean live=Double.isFinite(current);
            caption(c,title,23,14,0xffd0deef,true);
            ink.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            ink.setStyle(android.graphics.Paint.Style.STROKE);
            if(t.gauge){
                float r=Math.min(dp(49),mid-dp(13));
                arc.set(mid-r,dp(91)-r,mid+r,dp(91)+r);
                ink.setStrokeWidth(dp(6));ink.setColor(0xff304258);
                c.drawArc(arc,150,240,false,ink);
                double low=signal==null?0:signal.min;
                double high=signal!=null?signal.max:t.id==GPS?240:t.id==PER_MINUTE?1:t.id==CONSUMPTION?30:t.id==TRIP?500:500000;
                if(live){
                    ink.setColor(accent);
                    c.drawArc(arc,150,(float)(240*Math.max(0,Math.min(1,(current-low)/(high-low)))),false,ink);
                }
            }else{
                float x0=dp(14),x1=w-x0;
                ink.setColor(0xff33485e);ink.setStrokeWidth(dp(1));
                c.drawLine(x0,dp(113),x1,dp(113),ink);
                double lo=series.min(),hi=series.max();
                plot.rewind();boolean start=true;
                for(int age=LiveData.WINDOW-1;age>=0;age--){
                    double v=series.at(age);
                    if(!Double.isFinite(v)){start=true;continue;}
                    float x=x1-(x1-x0)*age/(LiveData.WINDOW-1);
                    float y=dp(113)-(float)((hi==lo?0:(v-lo)/(hi-lo)-.5)*dp(25));
                    if(start)plot.moveTo(x,y);else plot.lineTo(x,y);
                    start=false;
                }
                ink.setColor(accent);ink.setStrokeWidth(dp(2));c.drawPath(plot,ink);
            }
            caption(c,reading,t.gauge?90:65,t.gauge?27:34,live?TEXT:MUTED,true);
            caption(c,unitText,t.gauge?109:86,13,accent,false);
            caption(c,range.isEmpty()?"Kein Messwert":range,148,12,MUTED,false);
        }
    }

    public double value(int i) {
        TripEngine.Fix fix = DriveService.latest;
        ObdClient.Snapshot snapshot = ObdClient.latest;
        if(i==47 && estimated)return fallback;
        if(i==94)return snapshot==null?Double.NaN:snapshot.litresPerHour();
        if(i==PER_MINUTE)return snapshot==null?Double.NaN:snapshot.litresPerHour()/60;
        if (i == CONSUMPTION) {
            if (snapshot == null) {
                return Double.NaN;
            }
            double d = snapshot.get(13);
            double d2 = snapshot.litresPerHour();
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
