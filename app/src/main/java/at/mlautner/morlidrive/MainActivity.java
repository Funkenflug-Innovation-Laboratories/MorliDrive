package at.mlautner.morlidrive;
import android.Manifest;import android.app.*;import android.content.*;import android.content.pm.PackageManager;import android.os.*;import android.view.*;import android.widget.*;import org.json.*;import java.io.*;import java.text.*;import java.util.*;

/* JADX INFO: loaded from: classes.dex */
public final class MainActivity extends android.app.Activity {
    String[] sensorExport;
    @Override protected void onRestoreInstanceState(android.os.Bundle state){
        super.onRestoreInstanceState(state);
        sensorExport=state.getStringArray("sensorExport");
    }
    private static final int BLUE = -8141313;
    private static final java.util.concurrent.atomic.AtomicBoolean IMPORTING_MAP = new java.util.concurrent.atomic.AtomicBoolean();
    private static final int MUTED = -4996399;
    private static final int TEXT = -1051140;
    private Runnable backAction;
    private android.widget.TextView clock,heat,fuelLevel;
    private Comfort comfort;

    @Override public void onUserInteraction(){
        super.onUserInteraction();
        if(comfort!=null)comfort.wake();
    }
    private DawarichSettings dawarich;
    private android.view.View drivePage;
    private boolean driveShown;
    private DriveMap fullMap;
    private GuidanceBar directions, fullDirections;
    private android.widget.EditText introKm;
    private android.widget.EditText introName;
    private android.widget.EditText introPlate;
    private long lastWarningCheck;
    private DriveMap map;
    private MarkerSettings markerSettings;
    private android.widget.LinearLayout navigationBar;
    private android.widget.TextView odo;
    private android.widget.FrameLayout pages;
    private CockpitActions shortcuts;
    private SpeedDial speed;
    private Cockpit97 layout97;
    private long cockpitVehicle;
    private boolean autoExpanded;
    private long warnedAt;

    void rebuildCockpit(){resetDrivePage();openDrive();}
    private void favorite(String key){
        if(!settingsAllowed())return;
        if(!new Places(this).all().containsKey(key)){toast("Bitte im Navi einen Ort als „"+key+"“ speichern");return;}
        startActivity(new Intent(this,NavigationActivity.class).putExtra("favorite",key));
    }
    private Store store;
    private FuelModule tankBook;
    private android.widget.TextView trip;
    private DriveUi ui;
    private VehicleDashboard vehicle;
    private boolean vehicleOpen;
    private android.widget.TextView vehicleTitle, totalDistance;
    private android.widget.TextView warning;
    private MainActivity.Area area = MainActivity.Area.DRIVE;
    private final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean kiosk = true;
    private final Runnable tick = new Runnable() { // from class: MainActivity.1
        @Override // Runnable
        public void run() {
            MainActivity.this.refresh();
            MainActivity.this.h.postDelayed(this, 1000L);
        }
    };

    /* JADX INFO: Access modifiers changed from: private */
    enum Area {
        DRIVE,
        FUEL,
        SETTINGS,
        INTRO
    }

    @Override // android.app.Activity
    public void onCreate(android.os.Bundle bundle) {
        super.onCreate(bundle);
        Privacy99.diagnostics(this);
        pendingAccess=bundle==null?0:bundle.getInt("accessPending");
        returningFromSettings=bundle==null?0:bundle.getInt("accessSettings");
        hadGps=bundle==null?hasGps():bundle.getBoolean("hadGps");
        hadBluetooth=bundle==null?hasBluetooth():bundle.getBoolean("hadBluetooth");
        this.store = new Store(this);
        this.ui = new DriveUi(this);
        this.tankBook = new FuelModule(this, this.store, this.ui, new java.util.function.BooleanSupplier() { // from class: MainActivity$$ExternalSyntheticLambda24
            @Override // java.util.function.BooleanSupplier
            public final boolean getAsBoolean() {
                return fuelAllowed();
            }
        });
        this.dawarich = new DawarichSettings(this, this.store, this.ui, new java.util.function.BooleanSupplier() { // from class: MainActivity$$ExternalSyntheticLambda25
            @Override // java.util.function.BooleanSupplier
            public final boolean getAsBoolean() {
                return settingsAllowed();
            }
        });
        this.markerSettings = new MarkerSettings(this, this.store, this.ui, new java.util.function.BooleanSupplier() { // from class: MainActivity$$ExternalSyntheticLambda25
            @Override // java.util.function.BooleanSupplier
            public final boolean getAsBoolean() {
                return settingsAllowed();
            }
        });
        this.shortcuts = new CockpitActions(this.store);
        this.vehicle = new VehicleDashboard(this, this.store, new MainActivity$$ExternalSyntheticLambda21(this));
        this.kiosk = Boolean.parseBoolean(this.store.get("immersive", "true"));
        android.widget.LinearLayout linearLayoutColumn = this.ui.column();
        linearLayoutColumn.setBackgroundColor(-15722720);
        android.widget.FrameLayout frameLayout = new android.widget.FrameLayout(this);
        this.pages = frameLayout;
        linearLayoutColumn.addView(frameLayout, new android.widget.LinearLayout.LayoutParams(-1, 0, 1.0f));
        android.widget.LinearLayout linearLayoutRow = this.ui.row();
        this.navigationBar = linearLayoutRow;
        linearLayoutRow.setPadding(dp(9), dp(6), dp(9), dp(8));
        this.navigationBar.setBackgroundColor(DriveUi.BACKGROUND);
        linearLayoutColumn.addView(this.navigationBar, new android.widget.LinearLayout.LayoutParams(-1, -2));
        setContentView(linearLayoutColumn);
        comfort=new Comfort(this,linearLayoutColumn);
        if (!introSeen() || (bundle != null && MainActivity.Area.INTRO.name().equals(bundle.getString("area")))) {
            introduction(bundle == null ? null : bundle.getString("introName"), bundle == null ? null : bundle.getString("introPlate"), bundle != null ? bundle.getString("introKm") : null);
        } else if (bundle != null && MainActivity.Area.FUEL.name().equals(bundle.getString("area"))) {
            this.tankBook.open();
        } else if (bundle != null && MainActivity.Area.SETTINGS.name().equals(bundle.getString("area"))) {
            setup();
        } else if (bundle != null && bundle.getBoolean("vehicleOpen")) {
            if (bundle.getBoolean("sensorTab")) openSensors(); else openVehicle();
        } else {
            openDrive();
        }
        immersive();
        if (bundle == null && introSeen()) {
            requestDrive(false);
        }
    }

    @Override // android.app.Activity
    protected void onSaveInstanceState(android.os.Bundle bundle) {
        bundle.putInt("accessPending",pendingAccess);
        bundle.putInt("accessSettings",returningFromSettings);
        bundle.putBoolean("hadGps",hadGps);
        bundle.putBoolean("hadBluetooth",hadBluetooth);
        bundle.putString("area", this.area.name());
        bundle.putBoolean("vehicleOpen", this.vehicleOpen);
        bundle.putBoolean("sensorTab",vehicleOpen && vehicle.showingSensors());
        if (this.area == MainActivity.Area.INTRO) {
            bundle.putString("introName", value(this.introName));
            bundle.putString("introPlate", value(this.introPlate));
            bundle.putString("introKm", value(this.introKm));
        }
        bundle.putStringArray("sensorExport",sensorExport);
        super.onSaveInstanceState(bundle);
    }

    private int dp(int i) {
        return this.ui.dp(i);
    }

    private android.widget.LinearLayout box(boolean z) {
        return z ? this.ui.column() : this.ui.row();
    }

    private android.widget.TextView label(String str, int i, int i2) {
        android.widget.TextView textViewText = this.ui.text(str, i, i2);
        textViewText.setGravity(17);
        return textViewText;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public android.widget.Button btn(String str, Runnable runnable) {
        return this.ui.button(str, TEXT, false, runnable);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void add(android.widget.LinearLayout linearLayout, android.view.View view, int i, int i2, float f) {
        if (i >= 0) {
            i = dp(i);
        }
        if (i2 >= 0) {
            i2 = dp(i2);
        }
        android.widget.LinearLayout.LayoutParams layoutParams = new android.widget.LinearLayout.LayoutParams(i, i2, f);
        layoutParams.setMargins(dp(3), dp(3), dp(3), dp(3));
        linearLayout.addView(view, layoutParams);
    }

    private void show(final MainActivity.Area area, android.view.View view, Runnable runnable) {
        if (fullMap!=null) fullMap.release();
        this.fullMap = null;
        if (area != MainActivity.Area.FUEL) {
            this.tankBook.deactivate();
        }
        view.setFocusableInTouchMode(true);
        android.view.View currentFocus = getCurrentFocus();
        if (currentFocus != null && currentFocus != view) {
            ((android.view.inputmethod.InputMethodManager) getSystemService(android.view.inputmethod.InputMethodManager.class)).hideSoftInputFromWindow(currentFocus.getWindowToken(), 0);
            currentFocus.clearFocus();
        }
        for (int childCount = this.pages.getChildCount() - 1; childCount >= 0; childCount--) {
            android.view.View childAt = this.pages.getChildAt(childCount);
            if (childAt != this.drivePage && childAt != view) {
                this.pages.removeViewAt(childCount);
            }
        }
        android.view.View view2 = this.drivePage;
        if (view2 != null) {
            view2.setVisibility(view == view2 ? android.view.View.VISIBLE : android.view.View.GONE);
        }
        if (view.getParent() == null) {
            this.pages.addView(view, new android.widget.FrameLayout.LayoutParams(-1, -1));
        }
        if(view!=drivePage || !driveShown){
            view.animate().cancel();
            view.setAlpha(.65f);view.setTranslationY(dp(5));
            view.animate().alpha(1).translationY(0).setDuration(235)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }
        view.requestFocus();
        this.driveShown = view == this.drivePage;
        boolean compact=driveShown && getResources().getConfiguration().orientation==
                android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        if(compact)chrome.bind(navigationBar,zoomBar,gpsButton);
        else if (driveShown) chrome.bind(shortcutsBar,zoomBar,gpsButton,navigationBar);
        else chrome.bind();
        if (this.vehicleOpen) ObdClient.exploreUntil=0;
        this.vehicleOpen = false;
        this.area = area;
        this.backAction = runnable;
        this.navigationBar.setVisibility(area != MainActivity.Area.INTRO ? android.view.View.VISIBLE : android.view.View.GONE);
        this.navigationBar.removeAllViews();
        if(compact)navigationBar.setPadding(dp(6),0,dp(6),0);
        else navigationBar.setPadding(dp(9),dp(6),dp(9),dp(8));
        add(this.navigationBar, this.ui.tab("Fahren", R.drawable.ic_car, area == MainActivity.Area.DRIVE, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda42
            @Override // Runnable
            public final void run() {
                m49lambda$show$0$atmlautnermorlidriveMainActivity();
            }
        }), 0, 52, 1.0f);
        add(this.navigationBar, this.ui.tab("Tanken", R.drawable.ic_fuel, area == MainActivity.Area.FUEL, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda44
            @Override // Runnable
            public final void run() {
                m50lambda$show$1$atmlautnermorlidriveMainActivity(area);
            }
        }), 0, 52, 1.0f);
        add(this.navigationBar, this.ui.tab("Einstellungen", R.drawable.ic_sliders, area == MainActivity.Area.SETTINGS, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda45
            @Override // Runnable
            public final void run() {
                m51lambda$show$2$atmlautnermorlidriveMainActivity(area);
            }
        }), 0, 52, 1.0f);
        if(compact){
            // One row in landscape. The shortcuts scroll and the three tabs stay pinned.
            for(int i=0;i<navigationBar.getChildCount();i++){
                Button tab=(Button)navigationBar.getChildAt(i);
                ui.compactTile(tab);
                LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)tab.getLayoutParams();
                lp.width=dp(i==2?88:60);
                lp.height=dp(48);
                lp.weight=0;
                tab.setAutoSizeTextTypeUniformWithConfiguration(9,11,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            }
            navigationBar.addView(shortcutsBar,0,new LinearLayout.LayoutParams(0,-2,1));
        }
        immersive();
    }

    /* JADX INFO: renamed from: lambda$show$0$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m49lambda$show$0$atmlautnermorlidriveMainActivity() {
        if (this.driveShown) {
            return;
        }
        openDrive();
    }

    /* JADX INFO: renamed from: lambda$show$1$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m50lambda$show$1$atmlautnermorlidriveMainActivity(MainActivity.Area area) {
        if (area == MainActivity.Area.FUEL && this.backAction == null) {
            return;
        }
        fuel();
    }

    /* JADX INFO: renamed from: lambda$show$2$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m51lambda$show$2$atmlautnermorlidriveMainActivity(MainActivity.Area area) {
        if (area == MainActivity.Area.SETTINGS && this.backAction == null) {
            return;
        }
        setup();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openDrive() {
        if (this.drivePage == null) {
            this.drivePage = buildDrive();
        }else if(layout97!=null)layout97.recalc();
        this.vehicleTitle.setText(vehicleCaption());
        show(MainActivity.Area.DRIVE, this.drivePage, null);
        refresh();
    }

    void showFuel(String str, android.widget.LinearLayout linearLayout, Runnable runnable) {
        show(MainActivity.Area.FUEL, page(str, -7872586, linearLayout, runnable), runnable);
    }

    void showSettings(String str, android.widget.LinearLayout linearLayout) {
        show(MainActivity.Area.SETTINGS, page(str, -3688961, linearLayout, new MainActivity$$ExternalSyntheticLambda0(this)), new MainActivity$$ExternalSyntheticLambda0(this));
    }

    private android.view.View page(String str, int i, android.widget.LinearLayout linearLayout, Runnable runnable) {
        android.widget.LinearLayout linearLayoutColumn = this.ui.column();
        android.widget.LinearLayout linearLayoutRow = this.ui.row();
        linearLayoutRow.setPadding(dp(13), dp(6), dp(13), dp(2));
        if (runnable != null) {
            add(linearLayoutRow, this.ui.button("‹ Zurück", i, false, runnable), 85, 48, 0.0f);
        }
        add(linearLayoutRow, this.ui.title(str, 24, i), 0, -2, 1.0f);
        linearLayoutColumn.addView(linearLayoutRow, new android.widget.LinearLayout.LayoutParams(-1, -2));
        linearLayoutColumn.addView(this.ui.scroll(linearLayout), new android.widget.LinearLayout.LayoutParams(-1, 0, 1.0f));
        return linearLayoutColumn;
    }

    private final MapControls chrome = new MapControls();
    private View shortcutsBar, zoomBar, gpsButton;

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if(comfort!=null && comfort.consume(event))return true;
        chrome.touch(event);
        return super.dispatchTouchEvent(event);
    }

    private void openObdStatus() {
        if (DriveService.driving || fresh() && !stopped()) {openSensors();return;}
        if (!hasGps()) { requestLocation(); return; }
        if (store.obdMac().isEmpty()) { obdSetup(); return; }
        ObdClient.Snapshot data = ObdClient.latest;
        if (!hasBluetooth() || data==null || SystemClock.elapsedRealtime()-data.time>TripEngine.MAX_GAP_MS) {
            obdCheck();
            return;
        }
        new DriveDialog(this).setTitle("OBD · Momentaufnahme")
                .setMessage("Drehzahl   "+obdValue(data,12," U/min",0)
                    +"\nKühlmittel   "+obdValue(data,5," °C",0)
                    +"\nSpannung   "+obdValue(data,66," V",1)
                    +"\nTank   "+ObdClient.tankLabel(data))
                .setPositiveButton("Schließen",null)
                .setNegativeButton("Fehlercodes",(d,i)->Faults.show(this))
                .setNeutralButton("Verbindung",(d,i)->obdCheck()).show();
    }

    private View buildDrive() {
        boolean portrait = getResources().getConfiguration().orientation == 1;
        LinearLayout root = ui.column();
        root.setBackgroundColor(DriveUi.BACKGROUND);
        root.setPadding(dp(6),0,dp(6),0);
        LinearLayout header = ui.row();
        root.addView(header,-1,dp(52));
        vehicleTitle = ui.title(vehicleCaption(),16,TEXT);
        vehicleTitle.setSingleLine();
        vehicleTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        vehicleTitle.setGravity(Gravity.CENTER_VERTICAL);
        vehicleTitle.setOnClickListener(v -> vehiclePicker());
        vehicleTitle.setContentDescription("Fahrzeugprofil wechseln");
        android.graphics.drawable.Drawable car = getDrawable(R.drawable.ic_car).mutate();
        car.setTint(DriveUi.BLUE);
        vehicleTitle.setCompoundDrawablesRelativeWithIntrinsicBounds(car,null,null,null);
        vehicleTitle.setCompoundDrawablePadding(dp(7));
        LinearLayout identity=ui.column();
        identity.setGravity(Gravity.CENTER_VERTICAL);
        identity.addView(vehicleTitle,-1,dp(26));
        totalDistance=ui.title("",12,DriveUi.MUTED);
        totalDistance.setSingleLine();
        totalDistance.setOnClickListener(v->{if(safe())vehicleSettings();});
        identity.addView(totalDistance,-1,dp(20));
        add(header,identity,0,-1,1);
        LinearLayout health=ui.column();
        health.setGravity(Gravity.CENTER);
        heat=ui.title("",12,DriveUi.AMBER);
        fuelLevel=ui.title("",12,DriveUi.GREEN);
        for(TextView v:new TextView[]{heat,fuelLevel}){
            v.setMaxLines(1);v.setGravity(Gravity.CENTER);
            v.setAutoSizeTextTypeUniformWithConfiguration(9,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            health.addView(v,-1,dp(20));
        }
        health.setVisibility(View.GONE);
        add(header,health,getResources().getConfiguration().orientation==2?184:114,-1,0);
        clock = label("",16,TEXT);
        LinearLayout device=ui.column();
        device.setGravity(Gravity.CENTER);
        device.addView(clock,-1,dp(24));
        device.addView(new PhoneBattery(this),-1,dp(19));
        add(header,device,68,-1,0);

        extraMetrics=ui.text("",13,DriveUi.BLUE);
        extraMetrics.setGravity(Gravity.CENTER);
        extraMetrics.setPadding(0,0,0,dp(4));
        extraMetrics.setVisibility(View.GONE);
        root.addView(extraMetrics,-1,-2);
        directions=new GuidanceBar(this);
        directions.setOnClickListener(v->navigation());
        root.addView(directions,-1,-2);
        LinearLayout body = box(portrait);
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout panel = ui.column();
        android.graphics.drawable.GradientDrawable surface = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{0xff17394b,0xff14263a,0xff111e30});
        surface.setCornerRadius(dp(20));
        panel.setBackground(surface);
        LinearLayout metrics = portrait?ui.row():ui.column();
        panel.addView(metrics,-1,portrait ? dp(122) : -1);
        layout97=new Cockpit97(store);cockpitVehicle=store.activeVehicle();
        speed = new SpeedDial(this);
        speed.setOnClickListener(v -> {
            if(!hasGps()) requestLocation();
            else new GpsPanel(this);
        });
        speed.setOnLongClickListener(v -> {openObdStatus();return true;});
        speed.setTooltipText("GPS-Details · für OBD gedrückt halten");
        speed.accent=Palette.color(this,"gps",layout97.accent);
        speed.dual=Palette.prefs(this).getBoolean("dual",true);
        speed.stacked=!portrait;
        LinearLayout readings=ui.column();
        if(portrait){
            readings.setGravity(Gravity.CENTER_VERTICAL);
            readings.setPadding(dp(8),0,dp(8),0);
            if(!layout97.reverse)add(metrics,speed,0,-1,speed.dual?1.45f:1);
            add(metrics,readings,0,-1,1);
            if(layout97.reverse)add(metrics,speed,0,-1,speed.dual?1.45f:1);
        }else{
            add(metrics,speed,-1,96,1);
            readings.setGravity(Gravity.CENTER_HORIZONTAL);
            readings.setPadding(dp(6),0,dp(6),dp(4));
            add(metrics,readings,-1,-2,0);
        }
        trip=reading(readings,Cockpit97.labels[layout97.top].toUpperCase(java.util.Locale.GERMAN),Palette.color(this,"upper",layout97.accent));
        odo=reading(readings,Cockpit97.labels[layout97.bottom].toUpperCase(java.util.Locale.GERMAN),Palette.color(this,"lower",TEXT));
        warning = label("",15,DriveUi.AMBER);
        warning.setVisibility(View.GONE);
        add(root,warning,-1,-2,0);

        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(ui.panel(DriveUi.SURFACE,18,0));
        frame.setClipToOutline(true);
        map = createMap(false);
        frame.addView(map,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout controls = ui.row();
        controls.setPadding(dp(5),dp(5),dp(5),0);
        ImageButton expand = new ImageButton(this);
        expand.setBackground(ui.panel(DriveUi.SURFACE,14,DriveUi.BORDER));
        expand.setImageResource(R.drawable.ic_expand);
        expand.setOnClickListener(v -> openFullMap(null));
        expand.setContentDescription("Vollbild");
        add(controls,expand,48,48,0);
        if (frame.getChildAt(0).findViewWithTag("cockpit-offline-map")!=null) {
            Button style=ui.button("Ansicht",DriveUi.BLUE,false,()->{
                if (settingsAllowed()) MapScene.options(this);
            });
            style.setTextSize(13);
            add(controls,style,74,48,0);
        }
        add(controls,new Space(this),0,1,1);
        for (int step : new int[]{-1,1}) {
            Button zoom = ui.button(step>0 ? "+" : "−",TEXT,false,()->map.zoom(step));
            zoom.setContentDescription(step>0 ? "Vergrößern" : "Verkleinern");
            zoom.setTextSize(24);
            add(controls,zoom,48,48,0);
        }
        frame.addView(controls,new FrameLayout.LayoutParams(-1,-2));
        map.attachCenter(frame,this::ensureGps);
        zoomBar = controls;
        gpsButton = frame.findViewWithTag("gps-center");
        if (portrait) {
            add(body,panel,-1,-2,0);
            add(body,frame,-1,0,1);
        } else {
            int widthDp=getResources().getConfiguration().screenWidthDp;
            // Keep the 0.9.19 dial scale independent of the narrower panel.
            speed.referenceWidthPx=dp(Math.max(152,Math.min(212,widthDp/5)))-2*dp(3);
            int panelWidth=Math.max(130,Math.min(178,widthDp/6));
            add(body,frame,0,-1,1);
            ScrollView scroll = new ScrollView(this);
            scroll.setFillViewport(true);
            scroll.addView(panel);
            add(body,scroll,panelWidth,-1,0);
        }
        HorizontalScrollView strip = new HorizontalScrollView(this);
        strip.setFillViewport(true);
        strip.setHorizontalScrollBarEnabled(false);
        LinearLayout actions = ui.row();
        for (String name : shortcuts.visible()) {
            int icon, color = DriveUi.BLUE;
            Runnable action;
            switch(name) {
                case "Navi": icon=R.drawable.ic_nav; action=this::navigation; break;
                case "Radar": icon=R.drawable.ic_radar; color=DriveUi.AMBER; action=()->mark(name); break;
                case "Gefahr": icon=R.drawable.ic_warning; color=DriveUi.RED; action=()->mark(name); break;
                case "Parken": icon=R.drawable.ic_park; action=()->mark(name); break;
                case "Fahrten": icon=R.drawable.ic_history; color=DriveUi.VIOLET; action=this::history; break;
                case "Fahrzeug": icon=R.drawable.ic_car; action=this::showVehicle; break;
                case "Tanken": continue; // Already pinned in the bottom bar.
                default: continue;
            }
            Button tile = ui.tile(name,icon,name.equals("Navi")?layout97.accent:color,name.equals("Navi"),action);
            tile.setMinWidth(dp(74));
            if(!portrait)ui.compactTile(tile);
            add(actions,tile,-2,portrait?62:48,1);
        }
        for(String favorite:new String[]{"Zuhause","Arbeit"}){
            Button b=ui.tile(favorite,R.drawable.ic_nav,layout97.accent,false,()->favorite(favorite));
            if(!portrait)ui.compactTile(b);
            add(actions,b,-2,portrait?62:48,1);
        }
        strip.addView(actions);
        shortcutsBar = strip;
        if (portrait && actions.getChildCount()>0) root.addView(strip,-1,-2);
        return root;
    }

    private TextView reading(LinearLayout parent,String name,int color) {
        TextView caption = ui.title(name,11,MUTED);
        if(speed.stacked){
            caption.setMaxLines(1);
            caption.setGravity(Gravity.CENTER);
        }else caption.setSingleLine();
        caption.setAutoSizeTextTypeUniformWithConfiguration(8,11,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        caption.setLetterSpacing(0.07f);
        if(speed.stacked)parent.addView(caption,-1,dp(15));
        else parent.addView(caption);
        TextView value = ui.title("–",19,color);
        value.setMaxLines(1);
        value.setAutoSizeTextTypeUniformWithConfiguration(11,19,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        if(speed.stacked)value.setGravity(Gravity.CENTER_HORIZONTAL);
        parent.addView(value,-1,dp(31));
        return value;
    }

    private TextView extraMetrics;
    private boolean offered;
    private void offerRoute(){
        if(offered || RouteOverlay.active!=null || NavTools.saved(this)==null || !driveShown || !introSeen() || !hasGps())return;
        offered=true;
        new DriveDialog(this).setTitle("Zielführung fortsetzen?")
            .setMessage("Letztes Ziel ab deiner aktuellen Position neu berechnen · "+(NavTools.prefs(this).getBoolean("short",false)?"Strecke":"Zeit"))
            .setPositiveButton("Fortsetzen",(d,i)->{
                startGPS();
                startActivity(new Intent(this,NavigationActivity.class).putExtra("resumeRoute",true));
            }).setNegativeButton("Verwerfen",(d,i)->NavTools.clear(this)).show();
    }
    public void navigation() {
        if (RouteOverlay.active!=null || settingsAllowed()) {
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED) startGPS();
            startActivity(new Intent(this, NavigationActivity.class));
        }
    }

    private DriveMap createMap(boolean full) {
        DriveMap mapView = new DriveMap(this,full,"true".equals(store.get("offline_only","false")));
        mapView.setMarks(visibleMapMarks());
        return mapView;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openFullMap(org.json.JSONObject jSONObject) {
        android.widget.LinearLayout linearLayoutColumn = this.ui.column();
        android.widget.LinearLayout linearLayoutRow = this.ui.row();
        add(linearLayoutRow, this.ui.button("‹ Zurück", BLUE, false, jSONObject == null ? new MainActivity$$ExternalSyntheticLambda21(this) : new MainActivity$$ExternalSyntheticLambda55(this)), 82, 48, 0.0f);
        add(linearLayoutRow, this.ui.button("Navi", BLUE, false, new MainActivity$$ExternalSyntheticLambda56(this)), 55, 48, 0.0f);
        final DriveMap mapViewCreateMap = createMap(true);
        mapViewCreateMap.update(DriveService.latest, DriveService.driving);
        if (jSONObject != null) {
            mapViewCreateMap.focus(jSONObject.optDouble("lat"), jSONObject.optDouble("lon"));
        }
        DriveUi driveUi = this.ui;
        java.util.Objects.requireNonNull(mapViewCreateMap);
        add(linearLayoutRow, driveUi.button("GPS", BLUE, false, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda57
            @Override // Runnable
            public final void run() {
                mapViewCreateMap.followGps();
            }
        }), 52, 48, 0.0f);
        add(linearLayoutRow, btn("−", new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda1
            @Override // Runnable
            public final void run() {
                mapViewCreateMap.zoom(-1);
            }
        }), 38, 48, 0.0f);
        add(linearLayoutRow, btn("+", new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda2
            @Override // Runnable
            public final void run() {
                mapViewCreateMap.zoom(1);
            }
        }), 38, 48, 0.0f);
        linearLayoutColumn.addView(linearLayoutRow, new android.widget.LinearLayout.LayoutParams(-1, -2));
        fullDirections=new GuidanceBar(this);
        fullDirections.setOnClickListener(v->navigation());
        linearLayoutColumn.addView(fullDirections,-1,-2);
        FrameLayout fullFrame = new FrameLayout(this);
        fullFrame.addView(mapViewCreateMap, new FrameLayout.LayoutParams(-1,-1));
        LinearLayout info=ui.column();
        info.setBackground(ui.panel(0xed09121e,18,DriveUi.BORDER));
        info.setPadding(dp(10),dp(4),dp(10),dp(5));
        info.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView floatSpeed=ui.title("– km/h",21,layout97==null?DriveUi.BLUE:layout97.accent);
        info.addView(floatSpeed);
        info.addView(new PhoneBattery(this),-2,dp(18));
        floatSpeed.post(new Runnable(){
            final DisplaySpeed filter=new DisplaySpeed();
            @Override public void run(){
                if(!floatSpeed.isAttachedToWindow())return;
                if(floatSpeed.isShown()){
                    long now=SystemClock.elapsedRealtime();
                    double motor=SpeedDial.liveObd(ObdClient.latest,now);
                    double raw=Double.isFinite(motor)?motor:fresh()?DriveService.latest.kmh:Double.NaN;
                    double n=filter.update(raw,now,Double.isFinite(motor));
                    String text=Double.isFinite(n)?Math.round(n)+" km/h":"– km/h";
                    if(!text.contentEquals(floatSpeed.getText()))floatSpeed.setText(text);
                }
                floatSpeed.postDelayed(this,100);
            }
        });
        FrameLayout.LayoutParams badge=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);
        badge.setMargins(dp(10),dp(10),0,0);
        fullFrame.addView(info,badge);
        mapViewCreateMap.attachCenter(fullFrame, this::ensureGps);
        linearLayoutColumn.addView(fullFrame, new android.widget.LinearLayout.LayoutParams(-1, 0, 1.0f));
        show(MainActivity.Area.DRIVE, linearLayoutColumn, jSONObject == null ? new MainActivity$$ExternalSyntheticLambda21(this) : new MainActivity$$ExternalSyntheticLambda55(this));
        this.fullMap = mapViewCreateMap;
        chrome.bind(linearLayoutRow, fullFrame.findViewWithTag("gps-center"));
        this.navigationBar.setVisibility(android.view.View.GONE);
    }

    private org.json.JSONArray visibleMapMarks() {
        return this.store.query("SELECT kind,lat,lon FROM marks WHERE deleted=0 AND (kind='Parken' OR time>?) ORDER BY time DESC LIMIT 1000", Long.toString(System.currentTimeMillis() - 604800000));
    }

    void updateMapMarks() {
        org.json.JSONArray jSONArrayVisibleMapMarks = visibleMapMarks();
        DriveMap mapView = this.map;
        if (mapView != null) {
            mapView.setMarks(jSONArrayVisibleMapMarks);
        }
        DriveMap mapView2 = this.fullMap;
        if (mapView2 != null) {
            mapView2.setMarks(jSONArrayVisibleMapMarks);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void markers() {
        if (settingsAllowed()) {
            this.markerSettings.m62lambda$list$1$atmlautnermorlidriveMarkerSettings(new java.util.function.Consumer() { // from class: MainActivity$$ExternalSyntheticLambda28
                @Override // java.util.function.Consumer
                public final void accept(Object obj) {
                    openFullMap((org.json.JSONObject) obj);
                }
            });
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void mapSettings() {
        String str;
        if (settingsAllowed()) {
            android.widget.LinearLayout linearLayoutColumn = this.ui.column();
            android.widget.LinearLayout linearLayoutCard = this.ui.card(linearLayoutColumn, "Offline-Karten", BLUE);
            DriveUi driveUi = this.ui;
            ui.action(linearLayoutCard,"Fahransicht und OBD",DriveUi.GREEN,()->NavTools.options(this));
              ui.action(linearLayoutCard,"Tempolimit und Warnton",DriveUi.AMBER,()->SpeedWarning.settings(this));
            ui.action(linearLayoutCard,"Kartenansicht und Ausrichtung",BLUE,()->MapScene.options(this));
            ui.action(linearLayoutCard, "Kartenmanager öffnen", BLUE, ()->startActivity(new Intent(this,NavigationActivity.class).putExtra("catalog",true)));
            if (new MapPacks(this).files(".map").length>0) {
                str = "Cockpit und Navi verwenden dieselben Offline-Karten. Die Raster-Einstellungen gelten nur als Ersatz, falls keine Navi-Karte lesbar ist.";
            } else if (OfflineTiles.file(this).isFile()) {
                str = "Rasterkarte installiert. Für Cockpit und Navi eine Region unter Karten laden.";
            } else {
                str = "Unter Navi → Karten eine Region für Cockpit und Navi herunterladen. Alternativ eine Rasterkarte fürs Cockpit importieren.";
            }
            driveUi.add(linearLayoutCard, driveUi.text(str, 15, MUTED));
            this.ui.action(linearLayoutCard, "MBTiles-Datei importieren", BLUE, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda29
                @Override // Runnable
                public final void run() {
                    m39lambda$mapSettings$14$atmlautnermorlidriveMainActivity();
                }
            });
            final boolean zEquals = "true".equals(this.store.get("offline_only", "false"));
            this.ui.action(linearLayoutCard, zEquals ? "Online-Ergänzung einschalten" : "Nur Offline-Datei verwenden", BLUE, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda30
                @Override // Runnable
                public final void run() {
                    m40lambda$mapSettings$15$atmlautnermorlidriveMainActivity(zEquals);
                }
            });
            if (OfflineTiles.file(this).isFile()) {
                this.ui.action(linearLayoutCard, "Offline-Datei entfernen", -22619, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda31
                    @Override // Runnable
                    public final void run() {
                        m42lambda$mapSettings$17$atmlautnermorlidriveMainActivity();
                    }
                });
            }
            showSettings("Karte", linearLayoutColumn);
        }
    }

    /* JADX INFO: renamed from: lambda$mapSettings$14$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m39lambda$mapSettings$14$atmlautnermorlidriveMainActivity() {
        if (settingsAllowed()) {
            if (IMPORTING_MAP.get()) {
                toast("Ein Kartenimport läuft bereits.");
            } else {
                startActivityForResult(new android.content.Intent("android.intent.action.OPEN_DOCUMENT").setType("*/*").addCategory("android.intent.category.OPENABLE"), 15);
            }
        }
    }

    /* JADX INFO: renamed from: lambda$mapSettings$15$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m40lambda$mapSettings$15$atmlautnermorlidriveMainActivity(boolean z) {
        if (settingsAllowed()) {
            this.store.set("offline_only", Boolean.toString(!z));
            resetDrivePage();
            mapSettings();
        }
    }

    /* JADX INFO: renamed from: lambda$mapSettings$17$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m42lambda$mapSettings$17$atmlautnermorlidriveMainActivity() {
        if (!settingsAllowed() || IMPORTING_MAP.get()) {
            return;
        }
        new DriveDialog(this).setTitle("Lokale Kartendatei entfernen?").setNegativeButton("Abbrechen", (android.content.DialogInterface.OnClickListener) null).setPositiveButton("Entfernen", new android.content.DialogInterface.OnClickListener() { // from class: MainActivity$$ExternalSyntheticLambda48
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(android.content.DialogInterface dialogInterface, int i) {
                m41lambda$mapSettings$16$atmlautnermorlidriveMainActivity(dialogInterface, i);
            }
        }).show();
    }

    /* JADX INFO: renamed from: lambda$mapSettings$16$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m41lambda$mapSettings$16$atmlautnermorlidriveMainActivity(android.content.DialogInterface dialogInterface, int i) {
        if (!settingsAllowed() || IMPORTING_MAP.get()) {
            return;
        }
        if (OfflineTiles.file(this).delete()) {
            resetDrivePage();
            mapSettings();
        } else {
            toast("Kartendatei konnte nicht entfernt werden.");
        }
    }

    private void resetDrivePage() {
        android.view.View view = this.drivePage;
        if (view != null) {
            this.pages.removeView(view);
        }
        this.drivePage = null;
        if (map!=null) map.release();
        map=null;
        if (this.driveShown) {
            openDrive();
        }
    }

    private void importOfflineMap(final android.net.Uri uri) {
        if (IMPORTING_MAP.compareAndSet(false, true)) {
            toast("Offline-Karte wird kopiert …");
            final android.content.Context applicationContext = getApplicationContext();
            new Thread(new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda51
                @Override // Runnable
                public final void run() {
                    m37lambda$importOfflineMap$19$atmlautnermorlidriveMainActivity(applicationContext, uri);
                }
            }, "Offline map import").start();
        }
    }

    /* JADX INFO: renamed from: lambda$importOfflineMap$19$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m37lambda$importOfflineMap$19$atmlautnermorlidriveMainActivity(android.content.Context context, android.net.Uri uri) {
        boolean success = false;
        try {
            OfflineTiles.importFile(context, uri);
            IMPORTING_MAP.set(false);
            success = true;
        } catch (Exception unused) {
            IMPORTING_MAP.set(false);
        } catch (Throwable th) {
            IMPORTING_MAP.set(false);
            throw th;
        }
        final boolean z = success;
        runOnUiThread(new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda3
            @Override // Runnable
            public final void run() {
                m36lambda$importOfflineMap$18$atmlautnermorlidriveMainActivity(z);
            }
        });
    }

    /* JADX INFO: renamed from: lambda$importOfflineMap$18$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m36lambda$importOfflineMap$18$atmlautnermorlidriveMainActivity(boolean z) {
        String str;
        if (isFinishing() || isDestroyed()) {
            return;
        }
        if (z) {
            resetDrivePage();
        }
        if (z) {
            str = "Offline-Karte installiert. Karte bei Bedarf erneut öffnen.";
        } else {
            str = "Import fehlgeschlagen. Raster-MBTiles und freien Speicher prüfen.";
        }
        toast(str);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showVehicle() {
        openVehicle();
    }

    private void openVehicle() {
        show(MainActivity.Area.DRIVE, this.vehicle.create(false), new MainActivity$$ExternalSyntheticLambda21(this));
        this.vehicleOpen = true;
    }

    @Override // android.app.Activity
    public void onBackPressed() {
        Runnable runnable = this.backAction;
        if (runnable != null) {
            runnable.run();
        } else if (this.area == MainActivity.Area.DRIVE || !introSeen()) {
            super.onBackPressed();
        } else {
            openDrive();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void ensureGps() {
        if (!DriveService.running) requestLocation();
        if (DriveService.latest == null || SystemClock.elapsedRealtime()-DriveService.latest.mono>12000)
            toast("Warte auf aktuelle GPS-Position …");
    }

    private static final int GPS_ACCESS=11, PICK_OBD=14, RESTORE_OBD=15, CHECK_OBD=16;
    private int pendingAccess, returningFromSettings;
    private boolean hadGps, hadBluetooth;

    private boolean hasGps() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasBluetooth() {
        return Build.VERSION.SDK_INT<31 ||
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED;
    }

    public void requestLocation() { requestDrive(true); }

    private void requestDrive(boolean explicit) {
        if (!ensureAccess(GPS_ACCESS,explicit)) return;
        startGPS();
        if (!store.obdMac().isEmpty()) ensureAccess(RESTORE_OBD,explicit);
    }

    private boolean ensureAccess(int code,boolean explicit) {
        boolean gps=code==GPS_ACCESS;
        if (gps ? hasGps() : hasBluetooth()) return true;
        if (pendingAccess!=0 || returningFromSettings!=0) return false;
        String permission=gps?Manifest.permission.ACCESS_FINE_LOCATION:Manifest.permission.BLUETOOTH_CONNECT;
        SharedPreferences prefs=getSharedPreferences("access",MODE_PRIVATE);
        boolean asked=prefs.getBoolean(permission,false);
        if (asked && !explicit) return false;
        if (asked && !shouldShowRequestPermissionRationale(permission)) {
            explainAccess(code);
        } else {
            pendingAccess=code;
            prefs.edit().putBoolean(permission,true).apply();
            requestPermissions(gps ? new String[]{permission,Manifest.permission.ACCESS_COARSE_LOCATION}
                                   : new String[]{permission},code);
        }
        return false;
    }

    private void explainAccess(int code) {
        if (isFinishing() || isDestroyed()) return;
        boolean gps=code==GPS_ACCESS;
        new DriveDialog(this).setTitle(gps?"Genauer Standort fehlt":"Bluetooth-Freigabe fehlt")
            .setMessage(gps?"Für den Fahrdienst unter Berechtigungen den genauen Standort erlauben."
                           :"Für den gekoppelten OBD-Adapter unter Berechtigungen „Geräte in der Nähe“ erlauben. GPS bleibt unabhängig nutzbar.")
            .setNegativeButton("Später",null)
            .setPositiveButton("App-Einstellungen",(dialog,which)->{
                returningFromSettings=code;
                startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:"+getPackageName())));
            }).show();
    }

    private void continueAccess(int code) {
        if (code==GPS_ACCESS) requestDrive(false);
        else {
            if (hasGps() && !store.obdMac().isEmpty()) startGPS();
            if (code==PICK_OBD) obdSetup();
            else if (code==CHECK_OBD) obdCheck();
        }
    }

    private boolean introSeen() {
        return "true".equals(this.store.get("intro_seen", "false"));
    }

    private void introduction(String str, String str2, String str3) {
        android.widget.LinearLayout linearLayoutColumn = this.ui.column();
        DriveUi driveUi = this.ui;
        driveUi.add(linearLayoutColumn, driveUi.text("Dein Cockpit, Tankbuch und die App-Einstellungen auf einen Blick.", 16, MUTED));
        android.widget.LinearLayout linearLayoutCard = this.ui.card(linearLayoutColumn, "Fahrzeugprofil", BLUE);
        DriveUi driveUi2 = this.ui;
        if (str == null) {
            str = this.store.vehicle().optString("name");
        }
        this.introName = driveUi2.field(linearLayoutCard, "Name", "z. B. Golf", str, 1);
        DriveUi driveUi3 = this.ui;
        if (str2 == null) {
            str2 = this.store.vehicle().optString("plate");
        }
        this.introPlate = driveUi3.field(linearLayoutCard, "Kennzeichen", "z. B. VO 123 AB", str2, 4097);
        if (str3 == null) {
            str3 = this.store.calibrated() ? String.format(java.util.Locale.US, "%.1f", Double.valueOf(this.store.odo())) : "";
        }
        this.introKm = mileageField(linearLayoutCard, str3);
        this.ui.action(linearLayoutCard, "Profil speichern und starten", BLUE, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda49
            @Override // Runnable
            public final void run() {
                m38lambda$introduction$20$atmlautnermorlidriveMainActivity();
            }
        });
        this.ui.action(linearLayoutCard, introSeen() ? "Zum Cockpit" : "Später einrichten", MUTED, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda50
            @Override // Runnable
            public final void run() {
                finishIntroduction();
            }
        });
        android.widget.LinearLayout linearLayoutCard2 = this.ui.card(linearLayoutColumn, "So findest du dich zurecht", -3688961);
        guideLine(linearLayoutCard2, "Fahren", "Karte, GPS-Tacho, Navi und Schnellaktionen.", BLUE);
        guideLine(linearLayoutCard2, "Tanken", "Tankvorgänge erfassen und Paperless-Belege übernehmen.", -7872586);
        guideLine(linearLayoutCard2, "Einstellungen", "Profil, GPS, Anzeige, Paperless und Dawarich verwalten.", -3688961);
        show(MainActivity.Area.INTRO, page("Willkommen bei Spurfalke", BLUE, linearLayoutColumn, null), null);
    }

    /* JADX INFO: renamed from: lambda$introduction$20$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m38lambda$introduction$20$atmlautnermorlidriveMainActivity() {
        Double dOptionalMileage = optionalMileage(this.introKm);
        if (dOptionalMileage == null || !saveProfile(this.introName, this.introPlate)) {
            return;
        }
        if (dOptionalMileage.doubleValue() >= 0.0d) {
            this.store.calibrate(dOptionalMileage.doubleValue());
        }
        finishIntroduction();
    }

    private void guideLine(android.widget.LinearLayout linearLayout, String str, String str2, int i) {
        DriveUi driveUi = this.ui;
        driveUi.add(linearLayout, driveUi.title(str, 16, i));
        DriveUi driveUi2 = this.ui;
        driveUi2.add(linearLayout, driveUi2.text(str2, 15, MUTED));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void finishIntroduction() {
        boolean zIntroSeen = introSeen();
        this.store.set("intro_seen", "true");
        this.introName = null;
        this.introPlate = null;
        this.introKm = null;
        openDrive();
        if (zIntroSeen) {
            return;
        }
        requestLocation();
    }

    String vehicleCaption() {
        org.json.JSONObject jSONObjectVehicle = this.store.vehicle();
        String strOptString = jSONObjectVehicle.optString("name");
        String strOptString2 = jSONObjectVehicle.optString("plate");
        if (strOptString.isEmpty()) {
            return "Spurfalke";
        }
        return strOptString2.isEmpty() ? strOptString : strOptString + " · " + strOptString2;
    }

    private boolean saveProfile(android.widget.EditText editText, android.widget.EditText editText2) {
        if (!settingsAllowed() || !validProfile(editText, editText2)) {
            return false;
        }
        this.store.saveVehicleProfile(value(editText), value(editText2).toUpperCase(java.util.Locale.ROOT));
        return true;
    }

    private boolean validProfile(android.widget.EditText editText, android.widget.EditText editText2) {
        String strValue = value(editText);
        String upperCase = value(editText2).toUpperCase(java.util.Locale.ROOT);
        if (strValue.isEmpty() || strValue.length() > 40) {
            editText.setError("Name mit höchstens 40 Zeichen eingeben");
            return false;
        }
        if (!upperCase.isEmpty() && upperCase.length() <= 20) {
            return true;
        }
        editText2.setError("Kennzeichen mit höchstens 20 Zeichen eingeben");
        return false;
    }

    private android.widget.EditText mileageField(android.widget.LinearLayout linearLayout, String str) {
        return this.ui.field(linearLayout, "Kilometerstand am Fahrzeug (optional)", "km", str, 8194);
    }

    private Double optionalMileage(android.widget.EditText editText) {
        if (value(editText).isEmpty()) {
            return Double.valueOf(-1.0d);
        }
        try {
            double dNumber = number(editText);
            if (dNumber < 0.0d || dNumber > 3000000.0d) {
                throw new NumberFormatException();
            }
            return Double.valueOf(dNumber);
        } catch (NumberFormatException unused) {
            editText.setError("Gültigen Kilometerstand eingeben");
            return null;
        }
    }

    private boolean profileSwitchAllowed() {
        if (DriveService.driving) {
            toast("Fahrzeugwechsel nach dem Ende der laufenden Fahrt.");
            return false;
        }
        return settingsAllowed();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void vehiclePicker() {
        if (profileSwitchAllowed()) {
            boolean dashboard=vehicleOpen;
            boolean sensors=dashboard && vehicle.showingSensors();
            Runnable back=dashboard?(sensors?this::openSensors:this::openVehicle):this::openDrive;
            android.widget.LinearLayout linearLayoutColumn = this.ui.column();
            android.widget.LinearLayout linearLayoutCard = this.ui.card(linearLayoutColumn, "Fahrzeug wechseln", BLUE);
            org.json.JSONArray jSONArrayVehicles = this.store.vehicles();
            for (int i = 0; i < jSONArrayVehicles.length(); i++) {
                org.json.JSONObject jSONObjectOptJSONObject = jSONArrayVehicles.optJSONObject(i);
                final long jOptLong = jSONObjectOptJSONObject.optLong("id");
                String strOptString = jSONObjectOptJSONObject.optString("name");
                String strOptString2 = jSONObjectOptJSONObject.optString("plate");
                StringBuilder sb = new StringBuilder();
                if (strOptString.isEmpty()) {
                    strOptString = "Erstes Fahrzeug";
                }
                String str = "";
                String string = sb.append(strOptString).append(strOptString2.isEmpty() ? "" : " · " + strOptString2).toString();
                DriveUi driveUi = this.ui;
                StringBuilder sb2 = new StringBuilder();
                if (this.store.activeVehicle() == jOptLong) {
                    str = "Aktiv · ";
                }
                driveUi.action(linearLayoutCard, sb2.append(str).append(string).toString(), BLUE, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda33
                    @Override // Runnable
                    public final void run() {
                        selectProfile(jOptLong,back);
                    }
                });
            }
            this.ui.action(linearLayoutCard, "Fahrzeug hinzufügen", -3688961, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda34
                @Override // Runnable
                public final void run() {
                    addVehicle();
                }
            });
            show(MainActivity.Area.DRIVE, page("Fahrzeuge", BLUE, linearLayoutColumn, back), back);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX INFO: renamed from: switchVehicle, reason: merged with bridge method [inline-methods] */
    public void m52lambda$vehiclePicker$21$atmlautnermorlidriveMainActivity(long j) {
        selectProfile(j,this::openDrive);
    }

    private void selectProfile(long j,Runnable done) {
        if (profileSwitchAllowed()) {
            if (this.store.activeVehicle() != j) {
                this.store.selectVehicle(j);
                resetDrivePage();
                if (DriveService.running) {
                    startGPS();
                }
            }
            done.run();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void addVehicle() {
        android.widget.LinearLayout linearLayoutColumn = this.ui.column();
        android.widget.LinearLayout linearLayoutCard = this.ui.card(linearLayoutColumn, "Neues Fahrzeug", BLUE);
        final android.widget.EditText editTextField = this.ui.field(linearLayoutCard, "Name", "z. B. Motorrad", "", 1);
        final android.widget.EditText editTextField2 = this.ui.field(linearLayoutCard, "Kennzeichen", "z. B. VO 123 AB", "", 4097);
        final android.widget.EditText editTextMileageField = mileageField(linearLayoutCard, "");
        this.ui.action(linearLayoutCard, "Speichern und auswählen", BLUE, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda52
            @Override // Runnable
            public final void run() {
                m23lambda$addVehicle$22$atmlautnermorlidriveMainActivity(editTextField, editTextField2, editTextMileageField);
            }
        });
        show(MainActivity.Area.DRIVE, page("Fahrzeug hinzufügen", BLUE, linearLayoutColumn, new MainActivity$$ExternalSyntheticLambda16(this)), new MainActivity$$ExternalSyntheticLambda16(this));
    }

    /* JADX INFO: renamed from: lambda$addVehicle$22$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m23lambda$addVehicle$22$atmlautnermorlidriveMainActivity(android.widget.EditText editText, android.widget.EditText editText2, android.widget.EditText editText3) {
        Double dOptionalMileage;
        if (profileSwitchAllowed() && validProfile(editText, editText2) && (dOptionalMileage = optionalMileage(editText3)) != null) {
            m52lambda$vehiclePicker$21$atmlautnermorlidriveMainActivity(this.store.addVehicle(value(editText), value(editText2).toUpperCase(java.util.Locale.ROOT)));
            if (dOptionalMileage.doubleValue() >= 0.0d) {
                this.store.calibrate(dOptionalMileage.doubleValue());
                refresh();
            }
        }
    }

    private static String value(android.widget.EditText editText) {
        return editText.getText().toString().trim();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean settingsAllowed() {
        if (!fresh() || stopped()) {
            return true;
        }
        toast("Einstellungen bitte im Stand ändern.");
        return false;
    }

    private void fuel() {
        if (fuelAllowed()) {
            this.tankBook.deactivate();
            if (fresh()) {
                this.tankBook.open();
                return;
            }
            android.widget.LinearLayout linearLayoutColumn = this.ui.column();
            android.widget.LinearLayout linearLayoutCard = this.ui.card(linearLayoutColumn, "Tankbuch im Stand bedienen", -7872586);
            DriveUi driveUi = this.ui;
            driveUi.add(linearLayoutCard, driveUi.text("Der aktuelle GPS-Stand ist unbekannt.", 15, MUTED));
            this.ui.action(linearLayoutCard, "Ich bin im Stand", -7872586, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda11
                @Override // Runnable
                public final void run() {
                    m35lambda$fuel$23$atmlautnermorlidriveMainActivity();
                }
            });
            showFuel("Tanken", linearLayoutColumn, new MainActivity$$ExternalSyntheticLambda21(this));
        }
    }

    /* JADX INFO: renamed from: lambda$fuel$23$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m35lambda$fuel$23$atmlautnermorlidriveMainActivity() {
        if (fuelAllowed()) {
            this.tankBook.open();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    private final Archive97 archive=new Archive97(this);
    void garage(){if(settingsAllowed())new Garage(this,store).show();}
    void backupTools(){if(settingsAllowed())archive.menu(store);}
    public void setup() {
        if (!settingsAllowed()) {
            if (this.pages.getChildCount() == 0) {
                openDrive();
                return;
            }
            return;
        }
        android.widget.LinearLayout linearLayoutColumn = this.ui.column();
        android.widget.LinearLayout linearLayoutCard = this.ui.card(linearLayoutColumn, "Fahrzeug und Cockpit", BLUE);
        ui.action(linearLayoutCard,"Fahrkomfort und virtueller Tank",DriveUi.GREEN,()->Comfort.show(this,store));
        ui.action(linearLayoutCard,"Automatische NAS-Sicherung",DriveUi.BLUE,()->NasJob.settings(this));
        ui.action(linearLayoutCard,"Fahrzeugstatus und Fehlercodes",DriveUi.AMBER,()->Faults.show(this));
        ui.action(linearLayoutCard,"Garage · Wartung und Kosten",DriveUi.GREEN,this::garage);
        ui.action(linearLayoutCard,"Datenschutz, Berechtigungen und Lizenzen",DriveUi.VIOLET,()->Privacy99.show(this));
        ui.action(linearLayoutCard,"Belegabgleich und Synchronisierung",DriveUi.BLUE,()->PaperJob.menu(this,store,tankBook));
        ui.action(linearLayoutCard,"Sicherung, PDF und Excel",DriveUi.VIOLET,this::backupTools);
        ui.action(linearLayoutCard,"Sensoraufzeichnung, FIN und Warnungen",DriveUi.AMBER,()->Telemetry.settings(this,store));
        ui.action(linearLayoutCard,"Kartenbewegung und Leisten",DriveUi.BLUE,()->MotionOptions.show(this));
        ui.action(linearLayoutCard,"Farben und Tempoanzeige",DriveUi.BLUE,()->Palette.options(this));
        ui.action(linearLayoutCard,"Cockpit gestalten",DriveUi.BLUE,()->Cockpit97.options(this,store));
        DriveUi driveUi = this.ui;
        driveUi.add(linearLayoutCard, driveUi.text(vehicleCaption(), 16, MUTED));
        this.ui.action(linearLayoutCard, "Fahrzeugprofil und Kilometerstand", BLUE, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda14
            @Override // Runnable
            public final void run() {
                vehicleSettings();
            }
        });
        this.ui.action(linearLayoutCard, "Fahrzeuge wechseln oder hinzufügen", BLUE, new MainActivity$$ExternalSyntheticLambda16(this));
        this.ui.action(linearLayoutCard, "Karte und Offline-Daten", BLUE, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda17
            @Override // Runnable
            public final void run() {
                mapSettings();
            }
        });
        this.ui.action(linearLayoutCard, "Cockpit-Schnellaktionen sortieren", BLUE, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda18
            @Override // Runnable
            public final void run() {
                editShortcuts();
            }
        });
        this.ui.action(linearLayoutCard, "GPS, Anzeige und Bluetooth", BLUE, new MainActivity$$ExternalSyntheticLambda19(this));
        android.widget.LinearLayout linearLayoutCard2 = this.ui.card(linearLayoutColumn, "Verbindungen", -3688961);
        DriveUi driveUi2 = this.ui;
        final DawarichSettings dawarichSettings = this.dawarich;
        java.util.Objects.requireNonNull(dawarichSettings);
        driveUi2.action(linearLayoutCard2, "Dawarich", -3688961, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda20
            @Override // Runnable
            public final void run() {
                dawarichSettings.show();
            }
        });
        this.ui.action(linearLayoutCard2, "Paperless", -7872586, new FuelModule$$ExternalSyntheticLambda9(this));
        this.ui.action(linearLayoutCard2, "Radar, Gefahr und Parken verwalten", -13181, new MainActivity$$ExternalSyntheticLambda55(this));
        android.widget.LinearLayout linearLayoutCard3 = this.ui.card(linearLayoutColumn, "Daten und Hilfe", TEXT);
        this.ui.action(linearLayoutCard3, "Fahrzeugstatistik", TEXT, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda22
            @Override // Runnable
            public final void run() {
                stats();
            }
        });
        this.ui.action(linearLayoutCard3, "Daten als JSON exportieren", TEXT, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda23
            @Override // Runnable
            public final void run() {
                m47lambda$setup$24$atmlautnermorlidriveMainActivity();
            }
        });
        this.ui.action(linearLayoutCard3, "Einführung öffnen", -3688961, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda15
            @Override // Runnable
            public final void run() {
                m48lambda$setup$25$atmlautnermorlidriveMainActivity();
            }
        });
        show(MainActivity.Area.SETTINGS, page("Einstellungen", -3688961, linearLayoutColumn, null), null);
    }

    /* JADX INFO: renamed from: lambda$setup$24$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m47lambda$setup$24$atmlautnermorlidriveMainActivity() {
        startActivityForResult(new android.content.Intent("android.intent.action.CREATE_DOCUMENT").setType("application/json").addCategory("android.intent.category.OPENABLE").putExtra("android.intent.extra.TITLE", "spurfalke-export.json"), 12);
    }

    /* JADX INFO: renamed from: lambda$setup$25$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m48lambda$setup$25$atmlautnermorlidriveMainActivity() {
        introduction(null, null, null);
    }

    void openPaperlessSettings() {
        if (settingsAllowed()) {
            this.tankBook.settings();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void vehicleSettings() {
        android.widget.LinearLayout linearLayoutColumn = this.ui.column();
        android.widget.LinearLayout linearLayoutCard = this.ui.card(linearLayoutColumn, "Fahrzeugprofil", BLUE);
        final android.widget.EditText editTextField = this.ui.field(linearLayoutCard, "Name", "z. B. Golf", this.store.vehicle().optString("name"), 1);
        final android.widget.EditText editTextField2 = this.ui.field(linearLayoutCard, "Kennzeichen", "z. B. VO 123 AB", this.store.vehicle().optString("plate"), 4097);
        this.ui.action(linearLayoutCard, "Profil speichern", BLUE, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda26
            @Override // Runnable
            public final void run() {
                m53lambda$vehicleSettings$26$atmlautnermorlidriveMainActivity(editTextField, editTextField2);
            }
        });
        android.widget.LinearLayout linearLayoutCard2 = this.ui.card(linearLayoutColumn, "Kilometerstand", BLUE);
        final android.widget.EditText editTextField3 = this.ui.field(linearLayoutCard2, "Kilometerstand am Fahrzeug", "km", this.store.calibrated() ? String.format(java.util.Locale.US, "%.1f", Double.valueOf(this.store.odo())) : "", 8194);
        OdometerSync.attach(this,store,ui,linearLayoutCard2,editTextField3);
        this.ui.action(linearLayoutCard2, "Kilometerstand kalibrieren", BLUE, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda27
            @Override // Runnable
            public final void run() {
                m54lambda$vehicleSettings$27$atmlautnermorlidriveMainActivity(editTextField3);
            }
        });
        showSettings("Fahrzeugprofil", linearLayoutColumn);
    }

    /* JADX INFO: renamed from: lambda$vehicleSettings$26$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m53lambda$vehicleSettings$26$atmlautnermorlidriveMainActivity(android.widget.EditText editText, android.widget.EditText editText2) {
        if (saveProfile(editText, editText2)) {
            editText2.setText(this.store.vehicle().optString("plate"));
            toast("Profil gespeichert");
        }
    }

    /* JADX INFO: renamed from: lambda$vehicleSettings$27$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m54lambda$vehicleSettings$27$atmlautnermorlidriveMainActivity(android.widget.EditText editText) {
        if (settingsAllowed()) {
            try {
                double dNumber = number(editText);
                if (dNumber < 0.0d || dNumber > 3000000.0d) {
                    throw new NumberFormatException();
                }
                this.store.calibrate(dNumber);
                toast("Kilometerstand kalibriert");
            } catch (NumberFormatException unused) {
                editText.setError("Gültigen Kilometerstand eingeben");
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void displaySettings() {
        android.widget.LinearLayout linearLayoutColumn = this.ui.column();
        android.widget.LinearLayout linearLayoutCard = this.ui.card(linearLayoutColumn, "GPS-Aufzeichnung", BLUE);
        this.ui.action(linearLayoutCard, "GPS starten", BLUE, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda35
            @Override // Runnable
            public final void run() {
                requestLocation();
            }
        });
        this.ui.action(linearLayoutCard, "GPS stoppen", TEXT, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda36
            @Override // Runnable
            public final void run() {
                m31lambda$displaySettings$28$atmlautnermorlidriveMainActivity();
            }
        });
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            this.ui.action(linearLayoutCard, "Benachrichtigungen erlauben", TEXT, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda37
                @Override // Runnable
                public final void run() {
                    m32lambda$displaySettings$29$atmlautnermorlidriveMainActivity();
                }
            });
        }
        android.widget.LinearLayout linearLayoutCard2 = this.ui.card(linearLayoutColumn, "OBD und Bluetooth", BLUE);
        this.ui.action(linearLayoutCard2, "OBD-II-Adapter auswählen", BLUE, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda38
            @Override // Runnable
            public final void run() {
                obdSetup();
            }
        });
        this.ui.action(linearLayoutCard2, "Verbindung prüfen", TEXT, this::obdCheck);
        this.ui.action(linearLayoutCard2, "OBD-Livewerte", TEXT, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda39
            @Override // Runnable
            public final void run() {
                obdDetails();
            }
        });
        android.widget.LinearLayout linearLayoutCard3 = this.ui.card(linearLayoutColumn, "Anzeige", -3688961);
        this.ui.action(linearLayoutCard3, this.kiosk ? "Vollbild ausschalten" : "Vollbild einschalten", -3688961, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda40
            @Override // Runnable
            public final void run() {
                m33lambda$displaySettings$30$atmlautnermorlidriveMainActivity();
            }
        });
        this.ui.action(linearLayoutCard3, "Kiosk / App anheften oder lösen", TEXT, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda41
            @Override // Runnable
            public final void run() {
                toggleScreenPinning();
            }
        });
        showSettings("GPS, Anzeige und Bluetooth", linearLayoutColumn);
    }

    /* JADX INFO: renamed from: lambda$displaySettings$28$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m31lambda$displaySettings$28$atmlautnermorlidriveMainActivity() {
        stopService(new android.content.Intent(this, (Class<?>) DriveService.class));
    }

    /* JADX INFO: renamed from: lambda$displaySettings$29$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m32lambda$displaySettings$29$atmlautnermorlidriveMainActivity() {
        requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 13);
    }

    /* JADX INFO: renamed from: lambda$displaySettings$30$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m33lambda$displaySettings$30$atmlautnermorlidriveMainActivity() {
        if (settingsAllowed()) {
            boolean z = !this.kiosk;
            this.kiosk = z;
            this.store.set("immersive", Boolean.toString(z));
            displaySettings();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void editShortcuts() {
        if (settingsAllowed()) {
            final java.util.ArrayList arrayList = new java.util.ArrayList(this.shortcuts.visible());
            arrayList.remove("Tanken");
            android.widget.LinearLayout linearLayoutColumn = this.ui.column();
            android.widget.LinearLayout linearLayoutCard = this.ui.card(linearLayoutColumn, "Angezeigte Schnellaktionen", BLUE);
            android.widget.LinearLayout linearLayoutColumn2 = this.ui.column();
            this.ui.add(linearLayoutCard, linearLayoutColumn2);
            final MainActivity.AnonymousClass2 anonymousClass2 = new MainActivity.AnonymousClass2(linearLayoutColumn2, arrayList);
            anonymousClass2.run();
            this.ui.action(linearLayoutCard, "Reihenfolge speichern", BLUE, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda53
                @Override // Runnable
                public final void run() {
                    m34lambda$editShortcuts$31$atmlautnermorlidriveMainActivity(arrayList);
                }
            });
            this.ui.action(linearLayoutCard, "Standardreihenfolge einsetzen", MUTED, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda54
                @Override // Runnable
                public final void run() {
                    MainActivity.lambda$editShortcuts$32(arrayList, anonymousClass2);
                }
            });
            showSettings("Schnellaktionen", linearLayoutColumn);
        }
    }

    /* JADX INFO: renamed from: MainActivity$2, reason: invalid class name */
    class AnonymousClass2 implements Runnable {
        final /* synthetic */ java.util.ArrayList val$draft;
        final /* synthetic */ android.widget.LinearLayout val$entries;

        AnonymousClass2(android.widget.LinearLayout linearLayout, java.util.ArrayList arrayList) {
            this.val$entries = linearLayout;
            this.val$draft = arrayList;
        }

        @Override // Runnable
        public void run() {
            this.val$entries.removeAllViews();
            for (int index = 0; index < this.val$draft.size(); index++) {
                final int i = index;
                android.widget.LinearLayout linearLayoutRow = MainActivity.this.ui.row();
                MainActivity mainActivity = MainActivity.this;
                mainActivity.add(linearLayoutRow, mainActivity.ui.text((String) this.val$draft.get(i), 16, MainActivity.TEXT), 0, -2, 1.0f);
                MainActivity mainActivity2 = MainActivity.this;
                final java.util.ArrayList arrayList = this.val$draft;
                mainActivity2.add(linearLayoutRow, mainActivity2.btn("↑", new Runnable() { // from class: MainActivity$2$$ExternalSyntheticLambda0
                    @Override // Runnable
                    public final void run() {
                        m55lambda$run$0$atmlautnermorlidriveMainActivity$2(i, arrayList);
                    }
                }), 44, 48, 0.0f);
                MainActivity mainActivity3 = MainActivity.this;
                final java.util.ArrayList arrayList2 = this.val$draft;
                mainActivity3.add(linearLayoutRow, mainActivity3.btn("↓", new Runnable() { // from class: MainActivity$2$$ExternalSyntheticLambda1
                    @Override // Runnable
                    public final void run() {
                        m56lambda$run$1$atmlautnermorlidriveMainActivity$2(i, arrayList2);
                    }
                }), 44, 48, 0.0f);
                MainActivity mainActivity4 = MainActivity.this;
                final java.util.ArrayList arrayList3 = this.val$draft;
                mainActivity4.add(linearLayoutRow, mainActivity4.btn("×", new Runnable() { // from class: MainActivity$2$$ExternalSyntheticLambda2
                    @Override // Runnable
                    public final void run() {
                        m57lambda$run$2$atmlautnermorlidriveMainActivity$2(arrayList3, i);
                    }
                }), 44, 48, 0.0f);
                MainActivity.this.ui.add(this.val$entries, linearLayoutRow);
            }
            for (final String str : CockpitActions.DEFAULT) {
                if (!"Tanken".equals(str) && !this.val$draft.contains(str)) {
                    final java.util.ArrayList arrayList4 = this.val$draft;
                    MainActivity.this.ui.action(this.val$entries, "+ " + str, MainActivity.TEXT, new Runnable() { // from class: MainActivity$2$$ExternalSyntheticLambda3
                        @Override // Runnable
                        public final void run() {
                            m58lambda$run$3$atmlautnermorlidriveMainActivity$2(arrayList4, str);
                        }
                    });
                }
            }
        }

        /* JADX INFO: renamed from: lambda$run$0$at-mlautner-morlidrive-MainActivity$2, reason: not valid java name */
        /* synthetic */ void m55lambda$run$0$atmlautnermorlidriveMainActivity$2(int i, java.util.ArrayList arrayList) {
            if (i > 0) {
                java.util.Collections.swap(arrayList, i, i - 1);
                run();
            }
        }

        /* JADX INFO: renamed from: lambda$run$1$at-mlautner-morlidrive-MainActivity$2, reason: not valid java name */
        /* synthetic */ void m56lambda$run$1$atmlautnermorlidriveMainActivity$2(int i, java.util.ArrayList arrayList) {
            int i2 = i + 1;
            if (i2 < arrayList.size()) {
                java.util.Collections.swap(arrayList, i, i2);
                run();
            }
        }

        /* JADX INFO: renamed from: lambda$run$2$at-mlautner-morlidrive-MainActivity$2, reason: not valid java name */
        /* synthetic */ void m57lambda$run$2$atmlautnermorlidriveMainActivity$2(java.util.ArrayList arrayList, int i) {
            arrayList.remove(i);
            run();
        }

        /* JADX INFO: renamed from: lambda$run$3$at-mlautner-morlidrive-MainActivity$2, reason: not valid java name */
        /* synthetic */ void m58lambda$run$3$atmlautnermorlidriveMainActivity$2(java.util.ArrayList arrayList, String str) {
            arrayList.add(str);
            run();
        }
    }

    /* JADX INFO: renamed from: lambda$editShortcuts$31$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m34lambda$editShortcuts$31$atmlautnermorlidriveMainActivity(java.util.ArrayList arrayList) {
        if (settingsAllowed()) {
            this.shortcuts.save(arrayList);
            android.view.View view = this.drivePage;
            if (view != null) {
                this.pages.removeView(view);
            }
            this.drivePage = null;
        if (map!=null) map.release();
        map=null;
            setup();
        }
    }

    static /* synthetic */ void lambda$editShortcuts$32(java.util.ArrayList arrayList, Runnable runnable) {
        arrayList.clear();
        arrayList.addAll(java.util.Arrays.asList(CockpitActions.DEFAULT));
        arrayList.remove("Tanken");
        runnable.run();
    }

    private void showText(String str, String str2, MainActivity.Area area, Runnable runnable) {
        android.widget.LinearLayout linearLayoutColumn = this.ui.column();
        DriveUi driveUi = this.ui;
        driveUi.add(linearLayoutColumn, driveUi.text(str2, 16, TEXT));
        show(area, page(str, area == MainActivity.Area.SETTINGS ? -3688961 : BLUE, linearLayoutColumn, runnable), runnable);
    }

    private void startGPS() {
        if (!hasGps()) { ensureAccess(GPS_ACCESS,true); return; }
        startForegroundService(new android.content.Intent(this, (Class<?>) DriveService.class));
    }

    @Override // android.app.Activity
    public void onRequestPermissionsResult(int i, String[] strArr, int[] iArr) {
        super.onRequestPermissionsResult(i, strArr, iArr);
        if (i!=GPS_ACCESS && i!=PICK_OBD && i!=CHECK_OBD && i!=RESTORE_OBD) return;
        pendingAccess=0;
        hadGps=hasGps();
        hadBluetooth=hasBluetooth();
        if (i==GPS_ACCESS ? hadGps : hadBluetooth) continueAccess(i);
        else if(iArr.length>0) explainAccess(i);
    }

    @Override
    protected void onResume() {
        super.onResume();
        CarConnect.foreground=new java.lang.ref.WeakReference<>(this);
        chrome.resume();
        if (map!=null && map.packsChanged()) resetDrivePage();
        boolean gps=hasGps(), bt=hasBluetooth();
        int back=returningFromSettings;
        returningFromSettings=0;
        if (back!=0 && (back==GPS_ACCESS ? gps : bt)) continueAccess(back);
        else if (pendingAccess==0 && introSeen() && gps &&
                 (!hadGps || (bt!=hadBluetooth && DriveService.running))) requestDrive(false);
        hadGps=gps;
        hadBluetooth=bt;
        this.h.removeCallbacks(this.tick);
        this.h.post(this.tick);
        offerRoute();
        immersive();
    }

    @Override // android.app.Activity
    protected void onPause() {
        this.h.removeCallbacks(this.tick);
        ObdClient.exploreUntil=0;
        chrome.pause();
        CarConnect.foreground.clear();
        super.onPause();
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        this.h.removeCallbacksAndMessages(null);
        if (map!=null) map.release();
        if (fullMap!=null) fullMap.release();
        if(isFinishing())NavTools.closeVoice();
        this.store.close();
        super.onDestroy();
    }

    @Override // android.app.Activity, android.view.Window.Callback
    public void onWindowFocusChanged(boolean z) {
        super.onWindowFocusChanged(z);
        if (z) {
            immersive();
        }
    }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(this.kiosk ? 5894 : 0);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void toggleScreenPinning() {
        if (fresh() && !stopped()) {
            toast("App nur im Stand anheften oder lösen.");
            return;
        }
        try {
            if (((android.app.ActivityManager) getSystemService(android.app.ActivityManager.class)).getLockTaskModeState() == 0) {
                startLockTask();
            } else {
                stopLockTask();
            }
        } catch (IllegalStateException | SecurityException unused) {
            toast("App-Anheftung in den Android-Einstellungen prüfen.");
        }
    }

    private boolean fresh() {
        TripEngine.Fix fix = DriveService.latest;
        return fix != null && android.os.SystemClock.elapsedRealtime() - fix.mono <= TripEngine.START_MS;
    }

    private boolean stopped() {
        return fresh() && DriveService.latest.kmh < 3.0d;
    }

    private boolean safe() {
        if (stopped()) {
            return true;
        }
        toast("Nur im Stand mit gültigem GPS bedienen.");
        return false;
    }

    private String fmt(double d, int i) {
        return String.format(java.util.Locale.GERMANY, "%,." + i + "f", Double.valueOf(d));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void refresh() {
        android.content.Intent intentRegisterReceiver = registerReceiver(null, new android.content.IntentFilter("android.intent.action.BATTERY_CHANGED"));
        boolean plugged=intentRegisterReceiver!=null && intentRegisterReceiver.getIntExtra("plugged",0)!=0;
        int keep=android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
        if(((getWindow().getAttributes().flags & keep)!=0)!=plugged)
            getWindow().setFlags(plugged?keep:0,keep);
        comfort.tick(driveShown && fullMap==null && kiosk,plugged);
        if(!DriveService.driving)autoExpanded=false;
        if(driveShown && cockpitVehicle!=store.activeVehicle()){recreate();return;}
        if(driveShown && DriveService.driving && !autoExpanded && NavTools.prefs(this).getBoolean("autoFull",false)){
            autoExpanded=true;openFullMap(null);return;
        }
        if((driveShown || fullMap!=null || vehicleOpen) && SystemClock.elapsedRealtime()-warnedAt>15000){
            String warning=Telemetry.warning(store,ObdClient.latest);
            if(!warning.isEmpty()){toast(warning);warnedAt=SystemClock.elapsedRealtime();}
        }
        DriveMap mapView = this.fullMap;
        if (mapView != null) {
            fullDirections.update(DriveService.latest);
            mapView.update(DriveService.latest, DriveService.driving);
            return;
        }
        if (this.vehicleOpen) {
            this.vehicle.update();
            return;
        }
        if (this.driveShown) {
            TripEngine.Fix fix = DriveService.latest;
            boolean zFresh = fresh();
            speed.refreshSpeed();
            DriveUi.updateText(totalDistance,store.calibrated()?"Gesamt · "+layout97.value(2,null):"Gesamt · nicht kalibriert");
            DriveUi.updateText(this.clock,new java.text.SimpleDateFormat("HH:mm", java.util.Locale.GERMANY).format(new java.util.Date()));
            DriveUi.updateText(this.trip,layout97.value(layout97.top,ObdClient.latest));
            DriveUi.updateText(this.odo,layout97.value(layout97.bottom,ObdClient.latest));
            directions.update(fix);
            this.map.update(fix, DriveService.driving);
            ObdClient.Snapshot snapshot = ObdClient.latest;
            boolean live = snapshot!=null && SystemClock.elapsedRealtime()-snapshot.time<=TripEngine.MAX_GAP_MS;
            String warm=NavTools.prefs(this).getBoolean("showHeat",true)?Comfort.warmth(snapshot):"";
            boolean hasFuel=snapshot!=null && Double.isFinite(snapshot.get(47)) || Double.isFinite(layout97.estimate());
            if(getResources().getConfiguration().orientation!=2)warm=warm.replace("Wasser ","W ").replace(" · wärmt"," ↑").replace(" · kalt"," ↓");
            DriveUi.updateText(heat,warm);
            heat.setVisibility(warm.isEmpty()?View.GONE:View.VISIBLE);
            DriveUi.updateText(fuelLevel,hasFuel?"Tank "+layout97.fuel(snapshot):"");
            fuelLevel.setVisibility(hasFuel?View.VISIBLE:View.GONE);
            ((View)heat.getParent()).setVisibility(hasFuel || !warm.isEmpty()?View.VISIBLE:View.GONE);
            String extras=NavTools.metrics(this,zFresh?fix:null,live?snapshot:null,!speed.dual);
            extraMetrics.setVisibility(extras.isEmpty()?View.GONE:View.VISIBLE);
            DriveUi.updateText(extraMetrics,extras);
            if (android.os.SystemClock.elapsedRealtime() - this.lastWarningCheck > 5000) {
                this.lastWarningCheck = android.os.SystemClock.elapsedRealtime();
                String message=nearby(zFresh ? fix : null);
                DriveUi.updateText(warning,message.isEmpty()?Garage.alert(store):message);
                warning.setVisibility(warning.length()==0 ? View.GONE : View.VISIBLE);
            }
        }
    }

    private String nearby(TripEngine.Fix fix) {
        if(fix==null)return "";
        org.json.JSONArray jSONArrayQuery = this.store.query("SELECT * FROM marks WHERE deleted=0 AND (kind='Radar' OR kind='Gefahr') AND time>? AND lat BETWEEN ? AND ? AND lon BETWEEN ? AND ?", Long.toString(System.currentTimeMillis() - 604800000), Double.toString(fix.lat - 0.01d), Double.toString(fix.lat + 0.01d), Double.toString(fix.lon - 0.03d), Double.toString(fix.lon + 0.03d));
        double d = 501.0d;
        String strOptString = "";
        for (int i = 0; i < jSONArrayQuery.length(); i++) {
            org.json.JSONObject jSONObjectOptJSONObject = jSONArrayQuery.optJSONObject(i);
            double dMeters = TripEngine.meters(fix, new TripEngine.Fix(0L, 0L, jSONObjectOptJSONObject.optDouble("lat"), jSONObjectOptJSONObject.optDouble("lon"), 0.0d, 1.0d));
            if (dMeters < d) {
                strOptString = jSONObjectOptJSONObject.optString("kind");
                d = dMeters;
            }
        }
        return strOptString.isEmpty() ? "" : strOptString + "-Markierung ca. " + (Math.round(d / 10.0d) * 10) + " m (ungeprüft)";
    }

    void toast(String str) {
        android.widget.Toast.makeText(this, str, android.widget.Toast.LENGTH_SHORT).show();
    }

    private void mark(String str) {
        if (safe()) {
            this.store.mark(DriveService.latest, str);
            updateMapMarks();
            toast(str + " lokal gespeichert");
        }
    }

    private double number(android.widget.EditText editText) {
        double d = Double.parseDouble(editText.getText().toString().trim().replace(',', '.'));
        if (Double.isFinite(d)) {
            return d;
        }
        throw new NumberFormatException();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean fuelAllowed() {
        if (!DriveService.driving && (!fresh() || stopped())) {
            return true;
        }
        toast("Tankbuch nur im Stand bedienen");
        return false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void history(){
        if(safe())new Logbook(this,store).show();
    }
    void openTankBook(){fuel();}
    void showLogbook(LinearLayout box){
        show(Area.DRIVE,page("Fahrten · "+vehicleCaption(),DriveUi.VIOLET,box,this::openDrive),this::openDrive);
    }

    public void obdDetails() {
        openSensors();
    }

    private void openSensors() {
        show(Area.DRIVE, vehicle.create(true), this::openDrive);
        vehicleOpen=true;
    }

    private String obdValue(ObdClient.Snapshot snapshot, int i, String str, int i2) {
        double d = snapshot.get(i);
        return Double.isFinite(d) ? fmt(d, i2) + str : "–";
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void obdSetup() {
        if (!fresh() || stopped()) {
            int i = 0;
            if (!ensureAccess(PICK_OBD,true)) return;
            try {
                android.bluetooth.BluetoothAdapter adapter = ((android.bluetooth.BluetoothManager) getSystemService(BLUETOOTH_SERVICE)).getAdapter();
                if (adapter != null && adapter.isEnabled()) {
                    final ArrayList<android.bluetooth.BluetoothDevice> arrayList = new ArrayList<>(adapter.getBondedDevices());
                    arrayList.removeIf(d -> "IOS-Vlink".equalsIgnoreCase(d.getName()) || d.getType()==android.bluetooth.BluetoothDevice.DEVICE_TYPE_LE);
                    arrayList.sort(Comparator.comparingInt(d -> "Android-Vlink".equalsIgnoreCase(d.getName()) ? 0 : 1));
                    DriveUi u=new DriveUi(this);
                    android.widget.LinearLayout box=u.column();
                    AlertDialog pick=new DriveDialog(this).setTitle("OBD-Adapter")
                            .setView(u.scroll(box)).setNegativeButton("Schließen",null).create();
                    String current=store.obdMac();
                    u.add(box,u.title(vehicleCaption(),16,DriveUi.TEXT));
                    u.add(box,u.text("Für Vgate zuerst Android-Vlink in den Bluetooth-Einstellungen koppeln. PIN 1234.",14,DriveUi.MUTED));
                    u.action(box,"Bluetooth-Einstellungen",DriveUi.BLUE,()->{
                        pick.dismiss();m46lambda$obdSetup$34$atmlautnermorlidriveMainActivity(pick,0);
                    });
                    u.add(box,u.title("Gekoppelte Geräte",15,DriveUi.MUTED));
                    if(arrayList.isEmpty())u.add(box,u.text("Kein passendes Gerät gekoppelt.",14,DriveUi.TEXT));
                    for(int j=0;j<arrayList.size();j++){
                        android.bluetooth.BluetoothDevice device=arrayList.get(j);
                        String name=device.getName();
                        String address=device.getAddress();
                        boolean active=address.equalsIgnoreCase(current);
                        boolean vgate="Android-Vlink".equalsIgnoreCase(name);
                        final int index=j+1;
                        String label=(active?"✓  ":"")+(vgate?"Android-Vlink · Vgate":name==null?"Bluetooth-Gerät":name);
                        android.widget.Button b=u.button(label+"\n"+(active?"Ausgewählt  ·  ":"")+address.substring(12),active?DriveUi.GREEN:DriveUi.BLUE,active,()->{
                            pick.dismiss();m45lambda$obdSetup$33$atmlautnermorlidriveMainActivity(arrayList,pick,index);
                        });
                        b.setGravity(android.view.Gravity.START|android.view.Gravity.CENTER_VERTICAL);
                        b.setMaxLines(3);
                        b.setPadding(u.dp(16),u.dp(10),u.dp(12),u.dp(10));
                        u.add(box,b);
                    }
                    if(!current.isEmpty())u.action(box,"OBD deaktivieren",DriveUi.RED,()->{
                        pick.dismiss();m45lambda$obdSetup$33$atmlautnermorlidriveMainActivity(arrayList,pick,0);
                    });
                    pick.show();
                    return;
                }
                toast("Bluetooth in Android aktivieren");
            } catch (Exception unused) {
                toast("Bluetooth nicht verfügbar");
            }
        }
    }

    /* JADX INFO: renamed from: lambda$obdSetup$33$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m45lambda$obdSetup$33$atmlautnermorlidriveMainActivity(java.util.ArrayList arrayList, android.content.DialogInterface dialogInterface, int i) {
        this.store.setObdMac(i == 0 ? "" : ((android.bluetooth.BluetoothDevice) arrayList.get(i - 1)).getAddress());
        if (i != 0) { ObdClient.testForFiveMinutes(); requestLocation(); toast("OBD-Test aktiv · 5 Minuten auch ohne Ladekabel"); }
        else if (checkSelfPermission("android.permission.ACCESS_FINE_LOCATION") == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            startGPS();
        }
    }

    /* JADX INFO: renamed from: lambda$obdSetup$34$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m46lambda$obdSetup$34$atmlautnermorlidriveMainActivity(android.content.DialogInterface dialogInterface, int i) {
        startActivity(new android.content.Intent("android.settings.BLUETOOTH_SETTINGS"));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void stats() {
        if (safe()) {
            Store store = this.store;
            double dSum = store.sum("SELECT COALESCE(SUM(liters),0) FROM fuel WHERE vehicle_id=?", store.vehicleArg());
            Store store2 = this.store;
            StringBuilder sbAppend = new StringBuilder("GPS-Strecke: ").append(fmt(this.store.totalKm(), 1)).append(" km\nTankmenge: ").append(fmt(dSum, 2)).append(" l\nTankkosten: ").append(fmt(store2.sum("SELECT COALESCE(SUM(total),0) FROM fuel WHERE vehicle_id=?", store2.vehicleArg()), 2)).append(" €\nTankvorgänge: ");
            Store store3 = this.store;
            String string = sbAppend.append(fmt(store3.sum("SELECT COUNT(*) FROM fuel WHERE vehicle_id=?", store3.vehicleArg()), 0)).toString();
            Logbook.Rate rate=new Logbook.Rate(store.query("SELECT odo,full,liters,total FROM fuel WHERE vehicle_id=? ORDER BY time,id",store.vehicleArg()));
            if(rate.km>0)string+="\nØ Volltank-Verbrauch "+fmt(rate.litres*100/rate.km,2)+" l/100 km";
            showText("Fahrzeugstatistik", string, MainActivity.Area.SETTINGS, new MainActivity$$ExternalSyntheticLambda0(this));
        }
    }

    @Override // android.app.Activity
    protected void onActivityResult(int i, int i2, android.content.Intent intent) {
        super.onActivityResult(i, i2, intent);
        if(i==SensorReport.SAVE){if(i2==RESULT_OK && intent!=null && intent.getData()!=null)SensorReport.save(this,intent.getData());return;}
        if(i>=970 && i<=973){archive.result(store,i,i2,intent);return;}
        if (i == 15 && i2 == -1 && intent != null && intent.getData() != null) {
            importOfflineMap(intent.getData());
            return;
        }
        if (i != 12 || i2 != -1 || intent == null || intent.getData() == null) {
            return;
        }
        try {
            java.io.OutputStream outputStreamOpenOutputStream = getContentResolver().openOutputStream(intent.getData());
            try {
                outputStreamOpenOutputStream.write(this.store.export().toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                toast("Export gespeichert");
                if (outputStreamOpenOutputStream != null) {
                    outputStreamOpenOutputStream.close();
                }
            } catch (Throwable th) {
                if (outputStreamOpenOutputStream != null) {
                    try {
                        outputStreamOpenOutputStream.close();
                    } catch (Throwable th2) {
                        th.addSuppressed(th2);
                    }
                }
                throw th;
            }
        } catch (Exception unused) {
            toast("Export fehlgeschlagen");
        }
    }
    private void obdCheck() {
        if (fresh() && !stopped()) return;
        if (!ensureAccess(CHECK_OBD,true)) return;
        String mac = store.obdMac();
        boolean allowed = Build.VERSION.SDK_INT < 31 ||
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
        boolean gps = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        boolean plugged = battery != null && battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
        String device = mac.isEmpty() ? "Kein Adapter ausgewählt" : "Kopplung unbekannt";
        boolean ready = false;
        if (!allowed) device = "Berechtigung für Geräte in der Nähe fehlt";
        else try {
            android.bluetooth.BluetoothManager manager = getSystemService(android.bluetooth.BluetoothManager.class);
            android.bluetooth.BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
            if (adapter == null || !adapter.isEnabled()) device = "Bluetooth ist aus oder fehlt";
            else if (!mac.isEmpty()) {
                android.bluetooth.BluetoothDevice d = adapter.getRemoteDevice(mac);
                String name = d.getName() == null ? "Adapter" : d.getName();
                if (d.getBondState() != android.bluetooth.BluetoothDevice.BOND_BONDED)
                    device = name + " ist nicht gekoppelt";
                else if (d.getType() == android.bluetooth.BluetoothDevice.DEVICE_TYPE_LE)
                    device = name + " unterstützt nur BLE. Spurfalke benötigt Bluetooth Classic (SPP).";
                else {
                    device = name + " ist gekoppelt";
                    ready = true;
                }
            }
        } catch (SecurityException | IllegalArgumentException e) {
            device = "Bitte Adapter erneut auswählen";
        }
        DriveUi u=new DriveUi(this);
        android.widget.LinearLayout box=u.column();
        AlertDialog dialog=new DriveDialog(this).setTitle("OBD-Verbindung")
                .setView(u.scroll(box)).setNegativeButton("Schließen",null).create();
        android.widget.LinearLayout status=u.card(box,device,ready?DriveUi.GREEN:DriveUi.AMBER);
        u.add(status,u.text(ObdClient.status,15,DriveUi.TEXT));
        u.add(status,u.text(gps?"GPS freigegeben":"GPS-Freigabe fehlt",14,gps?DriveUi.GREEN:DriveUi.AMBER));
        u.add(status,u.text(plugged?"Ladekabel verbunden":"Test auch ohne Ladekabel möglich",14,DriveUi.MUTED));
        u.action(box,"Adapter wählen",DriveUi.BLUE,()->{dialog.dismiss();obdSetup();});
        if(ready)u.action(box,"5 Minuten testen",DriveUi.GREEN,()->{
            dialog.dismiss();ObdClient.testForFiveMinutes();requestLocation();
        });
        dialog.show();
    }

}
