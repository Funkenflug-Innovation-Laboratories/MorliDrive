package at.mlautner.morlidrive;
import android.Manifest;import android.app.*;import android.content.*;import android.content.pm.PackageManager;import android.os.*;import android.view.*;import android.widget.*;import org.json.*;import java.io.*;import java.text.*;import java.util.*;

/* JADX INFO: loaded from: classes.dex */
public final class MainActivity extends android.app.Activity {
    private static final int BLUE = -8141313;
    private static final java.util.concurrent.atomic.AtomicBoolean IMPORTING_MAP = new java.util.concurrent.atomic.AtomicBoolean();
    private static final int MUTED = -4996399;
    private static final int TEXT = -1051140;
    private Runnable backAction;
    private android.widget.TextView clock;
    private DawarichSettings dawarich;
    private android.view.View drivePage;
    private boolean driveShown;
    private MapView fullMap;
    private android.widget.EditText introKm;
    private android.widget.EditText introName;
    private android.widget.EditText introPlate;
    private long lastWarningCheck;
    private MapView map;
    private MarkerSettings markerSettings;
    private android.widget.LinearLayout navigationBar;
    private android.widget.TextView obdText;
    private android.widget.TextView odo;
    private android.widget.FrameLayout pages;
    private CockpitActions shortcuts;
    private android.widget.TextView speed;
    private android.widget.TextView status;
    private Store store;
    private FuelModule tankBook;
    private android.widget.TextView trip;
    private DriveUi ui;
    private VehicleDashboard vehicle;
    private boolean vehicleOpen;
    private android.widget.TextView vehicleTitle;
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
        this.navigationBar.setBackgroundColor(-15722720);
        linearLayoutColumn.addView(this.navigationBar, new android.widget.LinearLayout.LayoutParams(-1, -2));
        setContentView(linearLayoutColumn);
        if (!introSeen() || (bundle != null && MainActivity.Area.INTRO.name().equals(bundle.getString("area")))) {
            introduction(bundle == null ? null : bundle.getString("introName"), bundle == null ? null : bundle.getString("introPlate"), bundle != null ? bundle.getString("introKm") : null);
        } else if (bundle != null && MainActivity.Area.FUEL.name().equals(bundle.getString("area"))) {
            this.tankBook.open();
        } else if (bundle != null && MainActivity.Area.SETTINGS.name().equals(bundle.getString("area"))) {
            setup();
        } else if (bundle != null && bundle.getBoolean("vehicleOpen")) {
            openVehicle();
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
        if (this.area == MainActivity.Area.INTRO) {
            bundle.putString("introName", value(this.introName));
            bundle.putString("introPlate", value(this.introPlate));
            bundle.putString("introKm", value(this.introKm));
        }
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
        view.requestFocus();
        this.driveShown = view == this.drivePage;
        this.vehicleOpen = false;
        this.area = area;
        this.backAction = runnable;
        this.navigationBar.setVisibility(area != MainActivity.Area.INTRO ? android.view.View.VISIBLE : android.view.View.GONE);
        this.navigationBar.removeAllViews();
        add(this.navigationBar, this.ui.button("Fahren", BLUE, area == MainActivity.Area.DRIVE, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda42
            @Override // Runnable
            public final void run() {
                m49lambda$show$0$atmlautnermorlidriveMainActivity();
            }
        }), 0, 52, 1.0f);
        add(this.navigationBar, this.ui.button("Tanken", -7872586, area == MainActivity.Area.FUEL, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda44
            @Override // Runnable
            public final void run() {
                m50lambda$show$1$atmlautnermorlidriveMainActivity(area);
            }
        }), 0, 52, 1.0f);
        add(this.navigationBar, this.ui.button("Einstellungen", -3688961, area == MainActivity.Area.SETTINGS, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda45
            @Override // Runnable
            public final void run() {
                m51lambda$show$2$atmlautnermorlidriveMainActivity(area);
            }
        }), 0, 52, 1.0f);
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
        }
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

    /* JADX WARN: Failed to analyze thrown exceptions
    java.util.ConcurrentModificationException
    	at java.base/java.util.ArrayList$Itr.checkForComodification(ArrayList.java:1013)
    	at java.base/java.util.ArrayList$Itr.next(ArrayList.java:967)
    	at jadx.core.dex.visitors.MethodThrowsVisitor.processInstructions(MethodThrowsVisitor.java:130)
    	at jadx.core.dex.visitors.MethodThrowsVisitor.visit(MethodThrowsVisitor.java:68)
    	at jadx.core.dex.visitors.MethodThrowsVisitor.checkInsn(MethodThrowsVisitor.java:178)
    	at jadx.core.dex.visitors.MethodThrowsVisitor.processInstructions(MethodThrowsVisitor.java:131)
    	at jadx.core.dex.visitors.MethodThrowsVisitor.visit(MethodThrowsVisitor.java:68)
    	at jadx.core.dex.visitors.MethodThrowsVisitor.checkInsn(MethodThrowsVisitor.java:178)
    	at jadx.core.dex.visitors.MethodThrowsVisitor.processInstructions(MethodThrowsVisitor.java:131)
    	at jadx.core.dex.visitors.MethodThrowsVisitor.visit(MethodThrowsVisitor.java:68)
     */
    private android.view.View buildDrive() {
        Runnable mainActivity$$ExternalSyntheticLambda56;
        int i;
        Runnable runnable;
        boolean z = getResources().getConfiguration().orientation == 1;
        android.widget.LinearLayout linearLayoutBox = box(true);
        linearLayoutBox.setBackgroundColor(-15722720);
        linearLayoutBox.setPadding(dp(9), dp(5), dp(9), dp(2));
        android.widget.LinearLayout linearLayoutBox2 = box(false);
        add(linearLayoutBox, linearLayoutBox2, -1, 44, 0.0f);
        android.widget.TextView textViewTitle = this.ui.title(vehicleCaption(), 17, TEXT);
        this.vehicleTitle = textViewTitle;
        textViewTitle.setMaxLines(2);
        this.vehicleTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        this.vehicleTitle.setGravity(16);
        this.vehicleTitle.setOnClickListener(new android.view.View.OnClickListener() { // from class: MainActivity$$ExternalSyntheticLambda4
            @Override // android.view.View.OnClickListener
            public final void onClick(android.view.View view) {
                m24lambda$buildDrive$3$atmlautnermorlidriveMainActivity(view);
            }
        });
        this.vehicleTitle.setContentDescription("Fahrzeugprofil wechseln");
        add(linearLayoutBox2, this.vehicleTitle, 0, -1, 3.0f);
        android.widget.TextView textViewLabel = label("GPS wartet", 14, BLUE);
        this.status = textViewLabel;
        add(linearLayoutBox2, textViewLabel, 0, -1, 2.0f);
        android.widget.TextView textViewLabel2 = label("", 16, TEXT);
        this.clock = textViewLabel2;
        add(linearLayoutBox2, textViewLabel2, 0, -1, 1.0f);
        android.widget.TextView textViewLabel3 = label("OBD aus", 13, MUTED);
        this.obdText = textViewLabel3;
        obdText.setOnClickListener(v -> {
            if (!settingsAllowed()) return;
            if (!hasGps()) requestLocation();
            else if (store.obdMac().isEmpty()) obdSetup();
            else obdCheck();
        });
        add(linearLayoutBox, textViewLabel3, -1, -2, 0.0f);
        android.widget.LinearLayout linearLayoutBox3 = box(z);
        add(linearLayoutBox, linearLayoutBox3, -1, 0, 1.0f);
        android.widget.FrameLayout frameLayout = new android.widget.FrameLayout(this);
        frameLayout.setBackground(this.ui.panel(-15063758, 16, -13351852));
        frameLayout.setClipToOutline(true);
        MapView mapViewCreateMap = createMap();
        this.map = mapViewCreateMap;
        frameLayout.addView(mapViewCreateMap, new android.widget.FrameLayout.LayoutParams(-1, -1));
        mapViewCreateMap.attachCenter(frameLayout, this::ensureGps);
        android.widget.LinearLayout linearLayoutBox4 = box(true);
        linearLayoutBox4.addView(btn("+", new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda5
            @Override // Runnable
            public final void run() {
                m25lambda$buildDrive$4$atmlautnermorlidriveMainActivity();
            }
        }));
        linearLayoutBox4.addView(btn("-", new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda6
            @Override // Runnable
            public final void run() {
                m26lambda$buildDrive$5$atmlautnermorlidriveMainActivity();
            }
        }));
        frameLayout.addView(linearLayoutBox4, new android.widget.FrameLayout.LayoutParams(dp(54), -2, 8388661));
        android.widget.FrameLayout.LayoutParams layoutParams = new android.widget.FrameLayout.LayoutParams(dp(108), dp(48), 8388659);
        layoutParams.setMargins(dp(5), dp(5), 0, 0);
        frameLayout.addView(this.ui.button("Vollbild", BLUE, false, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda7
            @Override // Runnable
            public final void run() {
                m27lambda$buildDrive$6$atmlautnermorlidriveMainActivity();
            }
        }), layoutParams);
        android.widget.LinearLayout linearLayoutBox5 = box(true);
        linearLayoutBox5.setBackground(this.ui.panel(-15063758, 16, -13351852));
        linearLayoutBox5.setPadding(dp(8), dp(6), dp(8), dp(8));
        add(linearLayoutBox5, label("GPS-Tacho", 14, MUTED), -1, -2, 0.0f);
        android.widget.TextView textViewLabel4 = label("–", z ? 38 : 68, TEXT);
        this.speed = textViewLabel4;
        textViewLabel4.setTypeface(android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL));
        add(linearLayoutBox5, this.speed, -1, -2, 0.0f);
        add(linearLayoutBox5, label("km/h", 18, MUTED), -1, -2, 0.0f);
        android.widget.TextView textViewLabel5 = label("Keine Fahrt", 16, BLUE);
        this.trip = textViewLabel5;
        add(linearLayoutBox5, textViewLabel5, -1, -2, 0.0f);
        android.widget.TextView textViewLabel6 = label("Kilometerstand: -", 15, TEXT);
        this.odo = textViewLabel6;
        add(linearLayoutBox5, textViewLabel6, -1, -2, 0.0f);
        android.widget.TextView textViewLabel7 = label("", 14, -16535);
        this.warning = textViewLabel7;
        add(linearLayoutBox5, textViewLabel7, -1, -2, 0.0f);
        android.widget.ScrollView scrollView = new android.widget.ScrollView(this);
        scrollView.addView(linearLayoutBox5);
        scrollView.setFillViewport(true);
        if (z) {
            add(linearLayoutBox3, scrollView, -1, -2, 0.0f);
            add(linearLayoutBox3, frameLayout, -1, 0, 1.0f);
        } else {
            add(linearLayoutBox3, frameLayout, 0, -1, 3.0f);
            add(linearLayoutBox3, scrollView, 0, -1, 2.0f);
        }
        android.widget.LinearLayout linearLayoutBox6 = box(false);
        add(linearLayoutBox, linearLayoutBox6, -1, 54, 0.0f);
        android.widget.HorizontalScrollView horizontalScrollView = new android.widget.HorizontalScrollView(this);
        horizontalScrollView.setFillViewport(true);
        android.widget.LinearLayout linearLayoutBox7 = box(false);
        horizontalScrollView.addView(linearLayoutBox7);
        add(linearLayoutBox6, horizontalScrollView, 0, -1, 1.0f);
        for (String str : this.shortcuts.visible()) {
            str.hashCode();
            switch (str) {
                case "Parken":
                    mainActivity$$ExternalSyntheticLambda56 = new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda10
                        @Override // Runnable
                        public final void run() {
                            m30lambda$buildDrive$9$atmlautnermorlidriveMainActivity();
                        }
                    };
                    i = -7872586;
                    add(linearLayoutBox7, this.ui.button(str, i, false, mainActivity$$ExternalSyntheticLambda56), 86, -1, 1.0f);
                    break;
                case "Navi":
                    mainActivity$$ExternalSyntheticLambda56 = new MainActivity$$ExternalSyntheticLambda56(this);
                    i = BLUE;
                    add(linearLayoutBox7, this.ui.button(str, i, false, mainActivity$$ExternalSyntheticLambda56), 86, -1, 1.0f);
                    break;
                case "Radar":
                    mainActivity$$ExternalSyntheticLambda56 = new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda8
                        @Override // Runnable
                        public final void run() {
                            m28lambda$buildDrive$7$atmlautnermorlidriveMainActivity();
                        }
                    };
                    i = -13181;
                    add(linearLayoutBox7, this.ui.button(str, i, false, mainActivity$$ExternalSyntheticLambda56), 86, -1, 1.0f);
                    break;
                case "Fahrten":
                    runnable = new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda12
                        @Override // Runnable
                        public final void run() {
                            history();
                        }
                    };
                    i = -3688961;
                    mainActivity$$ExternalSyntheticLambda56 = runnable;
                    add(linearLayoutBox7, this.ui.button(str, i, false, mainActivity$$ExternalSyntheticLambda56), 86, -1, 1.0f);
                    break;
                case "Fahrzeug":
                    runnable = new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda13
                        @Override // Runnable
                        public final void run() {
                            showVehicle();
                        }
                    };
                    i = -3688961;
                    mainActivity$$ExternalSyntheticLambda56 = runnable;
                    add(linearLayoutBox7, this.ui.button(str, i, false, mainActivity$$ExternalSyntheticLambda56), 86, -1, 1.0f);
                    break;
                case "Gefahr":
                    mainActivity$$ExternalSyntheticLambda56 = new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda9
                        @Override // Runnable
                        public final void run() {
                            m29lambda$buildDrive$8$atmlautnermorlidriveMainActivity();
                        }
                    };
                    i = -22619;
                    add(linearLayoutBox7, this.ui.button(str, i, false, mainActivity$$ExternalSyntheticLambda56), 86, -1, 1.0f);
                    break;
            }
        }
        if (linearLayoutBox7.getChildCount() == 0) {
            linearLayoutBox.removeView(linearLayoutBox6);
        }
        return linearLayoutBox;
    }

    /* JADX INFO: renamed from: lambda$buildDrive$3$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m24lambda$buildDrive$3$atmlautnermorlidriveMainActivity(android.view.View view) {
        vehiclePicker();
    }

    /* JADX INFO: renamed from: lambda$buildDrive$4$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m25lambda$buildDrive$4$atmlautnermorlidriveMainActivity() {
        this.map.zoom(1);
    }

    /* JADX INFO: renamed from: lambda$buildDrive$5$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m26lambda$buildDrive$5$atmlautnermorlidriveMainActivity() {
        this.map.zoom(-1);
    }

    /* JADX INFO: renamed from: lambda$buildDrive$6$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m27lambda$buildDrive$6$atmlautnermorlidriveMainActivity() {
        openFullMap(null);
    }

    /* JADX INFO: renamed from: lambda$buildDrive$7$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m28lambda$buildDrive$7$atmlautnermorlidriveMainActivity() {
        mark("Radar");
    }

    /* JADX INFO: renamed from: lambda$buildDrive$8$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m29lambda$buildDrive$8$atmlautnermorlidriveMainActivity() {
        mark("Gefahr");
    }

    /* JADX INFO: renamed from: lambda$buildDrive$9$at-mlautner-morlidrive-MainActivity, reason: not valid java name */
    /* synthetic */ void m30lambda$buildDrive$9$atmlautnermorlidriveMainActivity() {
        mark("Parken");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void navigation() {
        if (settingsAllowed()) {
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED) startGPS();
            startActivity(new Intent(this, NavigationActivity.class));
        }
    }

    private MapView createMap() {
        MapView mapView = new MapView(this);
        mapView.setOfflineOnly("true".equals(this.store.get("offline_only", "false")));
        mapView.setMarks(visibleMapMarks());
        return mapView;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openFullMap(org.json.JSONObject jSONObject) {
        android.widget.LinearLayout linearLayoutColumn = this.ui.column();
        android.widget.LinearLayout linearLayoutRow = this.ui.row();
        add(linearLayoutRow, this.ui.button("‹ Zurück", BLUE, false, jSONObject == null ? new MainActivity$$ExternalSyntheticLambda21(this) : new MainActivity$$ExternalSyntheticLambda55(this)), 82, 48, 0.0f);
        add(linearLayoutRow, this.ui.button("Navi", BLUE, false, new MainActivity$$ExternalSyntheticLambda56(this)), 55, 48, 0.0f);
        final MapView mapViewCreateMap = createMap();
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
        FrameLayout fullFrame = new FrameLayout(this);
        fullFrame.addView(mapViewCreateMap, new FrameLayout.LayoutParams(-1,-1));
        mapViewCreateMap.attachCenter(fullFrame, this::ensureGps);
        linearLayoutColumn.addView(fullFrame, new android.widget.LinearLayout.LayoutParams(-1, 0, 1.0f));
        show(MainActivity.Area.DRIVE, linearLayoutColumn, jSONObject == null ? new MainActivity$$ExternalSyntheticLambda21(this) : new MainActivity$$ExternalSyntheticLambda55(this));
        this.fullMap = mapViewCreateMap;
        this.navigationBar.setVisibility(android.view.View.GONE);
    }

    private org.json.JSONArray visibleMapMarks() {
        return this.store.query("SELECT kind,lat,lon FROM marks WHERE deleted=0 AND (kind='Parken' OR time>?) ORDER BY time DESC LIMIT 1000", Long.toString(System.currentTimeMillis() - 604800000));
    }

    void updateMapMarks() {
        org.json.JSONArray jSONArrayVisibleMapMarks = visibleMapMarks();
        MapView mapView = this.map;
        if (mapView != null) {
            mapView.setMarks(jSONArrayVisibleMapMarks);
        }
        MapView mapView2 = this.fullMap;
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
            ui.action(linearLayoutCard, "Navi-Karten herunterladen", BLUE, this::navigation);
            if (OfflineTiles.file(this).isFile()) {
                str = "Offline-Kartendatei installiert.";
            } else {
                str = "Für die eingebaute Karte eine Raster-MBTiles-Datei mit den gewünschten Regionen importieren.";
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
        new android.app.AlertDialog.Builder(this).setTitle("Lokale Kartendatei entfernen?").setNegativeButton("Abbrechen", (android.content.DialogInterface.OnClickListener) null).setPositiveButton("Entfernen", new android.content.DialogInterface.OnClickListener() { // from class: MainActivity$$ExternalSyntheticLambda48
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
        this.map = null;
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
        if (safe()) {
            openVehicle();
        }
    }

    private void openVehicle() {
        show(MainActivity.Area.DRIVE, this.vehicle.create(), new MainActivity$$ExternalSyntheticLambda21(this));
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
        new AlertDialog.Builder(this).setTitle(gps?"Genauer Standort fehlt":"Bluetooth-Freigabe fehlt")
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
        show(MainActivity.Area.INTRO, page("Willkommen bei Morli Drive", BLUE, linearLayoutColumn, null), null);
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

    private String vehicleCaption() {
        org.json.JSONObject jSONObjectVehicle = this.store.vehicle();
        String strOptString = jSONObjectVehicle.optString("name");
        String strOptString2 = jSONObjectVehicle.optString("plate");
        if (strOptString.isEmpty()) {
            return "Morli Drive";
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
                        m52lambda$vehiclePicker$21$atmlautnermorlidriveMainActivity(jOptLong);
                    }
                });
            }
            this.ui.action(linearLayoutCard, "Fahrzeug hinzufügen", -3688961, new Runnable() { // from class: MainActivity$$ExternalSyntheticLambda34
                @Override // Runnable
                public final void run() {
                    addVehicle();
                }
            });
            show(MainActivity.Area.DRIVE, page("Fahrzeuge", BLUE, linearLayoutColumn, new MainActivity$$ExternalSyntheticLambda21(this)), new MainActivity$$ExternalSyntheticLambda21(this));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX INFO: renamed from: switchVehicle, reason: merged with bridge method [inline-methods] */
    public void m52lambda$vehiclePicker$21$atmlautnermorlidriveMainActivity(long j) {
        if (profileSwitchAllowed()) {
            if (this.store.activeVehicle() != j) {
                this.store.selectVehicle(j);
                if (DriveService.running) {
                    startGPS();
                }
            }
            openDrive();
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
        startActivityForResult(new android.content.Intent("android.intent.action.CREATE_DOCUMENT").setType("application/json").addCategory("android.intent.category.OPENABLE").putExtra("android.intent.extra.TITLE", "morli-drive-export.json"), 12);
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
        immersive();
    }

    @Override // android.app.Activity
    protected void onPause() {
        this.h.removeCallbacks(this.tick);
        super.onPause();
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        this.h.removeCallbacksAndMessages(null);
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
        if (intentRegisterReceiver == null || intentRegisterReceiver.getIntExtra("plugged", 0) == 0) {
            getWindow().clearFlags(128);
        } else {
            getWindow().addFlags(128);
        }
        MapView mapView = this.fullMap;
        if (mapView != null) {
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
            this.speed.setText(zFresh ? String.valueOf(Math.round(fix.kmh)) : "–");
            this.status.setText(hasGps()?DriveService.status:"GPS · Standort fehlt");
            this.clock.setText(new java.text.SimpleDateFormat("HH:mm", java.util.Locale.GERMANY).format(new java.util.Date()));
            this.trip.setText(DriveService.driving ? "● Fahrt   " + fmt(DriveService.tripMeters / 1000.0d, 1) + " km" : "Bereit / Standby");
            this.odo.setText(this.store.calibrated() ? "GPS-km: " + fmt(this.store.odo(), 1) : "Kilometerstand kalibrieren");
            this.map.update(fix, DriveService.driving);
            ObdClient.Snapshot snapshot = ObdClient.latest;
            if (!hasGps()) obdText.setText("OBD · Standort für Fahrdienst erlauben ›");
            else if (!hasBluetooth()) obdText.setText("OBD · Geräte in der Nähe erlauben ›");
            else if (snapshot==null && "OBD aus".equals(ObdClient.status) && store.obdMac().isEmpty())
                obdText.setText("OBD · Adapter auswählen ›");
            else this.obdText.setText((snapshot == null || android.os.SystemClock.elapsedRealtime() - snapshot.time > TripEngine.MAX_GAP_MS) ? ObdClient.status : "OBD  " + obdValue(snapshot, 12, " U/min", 0) + "   " + obdValue(snapshot, 5, " °C", 0) + "\n" + obdValue(snapshot, 66, " V", 1) + "   Tank " + obdValue(snapshot, 47, " %", 0));
            if (android.os.SystemClock.elapsedRealtime() - this.lastWarningCheck > 5000) {
                this.lastWarningCheck = android.os.SystemClock.elapsedRealtime();
                nearby(zFresh ? fix : null);
            }
        }
    }

    private void nearby(TripEngine.Fix fix) {
        if (fix == null) {
            this.warning.setText("");
            return;
        }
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
        this.warning.setText(strOptString.isEmpty() ? "" : strOptString + "-Markierung ca. " + (Math.round(d / 10.0d) * 10) + " m (ungeprüft)");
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
    public void history() {
        if (safe()) {
            Store store = this.store;
            org.json.JSONArray jSONArrayQuery = store.query("SELECT * FROM trips WHERE vehicle_id=? ORDER BY id DESC LIMIT 50", store.vehicleArg());
            Store store2 = this.store;
            org.json.JSONArray jSONArrayQuery2 = store2.query("SELECT * FROM fuel WHERE vehicle_id=? ORDER BY id DESC LIMIT 50", store2.vehicleArg());
            StringBuilder sb = new StringBuilder("Gesamt: " + fmt(this.store.totalKm(), 1) + " km\n\nFAHRTEN\n");
            java.text.SimpleDateFormat simpleDateFormat = new java.text.SimpleDateFormat("dd.MM. HH:mm", java.util.Locale.GERMANY);
            for (int i = 0; i < jSONArrayQuery.length(); i++) {
                org.json.JSONObject jSONObjectOptJSONObject = jSONArrayQuery.optJSONObject(i);
                sb.append(simpleDateFormat.format(new java.util.Date(jSONObjectOptJSONObject.optLong("started")))).append("   ").append(fmt(jSONObjectOptJSONObject.optDouble("meters") / 1000.0d, 1)).append(" km\n");
            }
            sb.append("\nTANKBUCH\n");
            for (int i2 = 0; i2 < jSONArrayQuery2.length(); i2++) {
                org.json.JSONObject jSONObjectOptJSONObject2 = jSONArrayQuery2.optJSONObject(i2);
                StringBuilder sbAppend = sb.append(simpleDateFormat.format(new java.util.Date(jSONObjectOptJSONObject2.optLong("time")))).append("   ").append(fmt(jSONObjectOptJSONObject2.optDouble("liters"), 2)).append(" l   ").append(fmt(jSONObjectOptJSONObject2.optDouble("total"), 2)).append(" €");
                String str = "";
                if (!jSONObjectOptJSONObject2.optString("paperless", "").isEmpty()) {
                    str = " · Paperless #" + jSONObjectOptJSONObject2.optString("paperless");
                }
                sbAppend.append(str).append("\n");
            }
            showText("Fahrten und Tankbuch", sb.toString(), MainActivity.Area.DRIVE, new MainActivity$$ExternalSyntheticLambda21(this));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void obdDetails() {
        if (!fresh() || stopped()) {
            ObdClient.Snapshot snapshot = ObdClient.latest;
            if (snapshot == null || android.os.SystemClock.elapsedRealtime() - snapshot.time > TripEngine.MAX_GAP_MS) {
                toast(ObdClient.status);
                return;
            }
            String[] strArr = {"Drehzahl", "ECU-Geschwindigkeit", "Kühlwasser", "Motorlast", "Ansaugluft", "Drosselklappe", "Tankfüllstand", "Steuergerätespannung", "Kraftstoffrate"};
            String[] strArr2 = {" U/min", " km/h", " °C", " %", " °C", " %", " %", " V", " l/h"};
            int[] iArr = {12, 13, 5, 4, 15, 17, 47, 66, 94};
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 9; i++) {
                sb.append(strArr[i]).append(": ").append(obdValue(snapshot, iArr[i], strArr2[i], 1)).append("\n");
            }
            showText("OBD-Momentaufnahme", sb.toString(), MainActivity.Area.SETTINGS, new MainActivity$$ExternalSyntheticLambda19(this));
        }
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
                    String[] strArr = new String[arrayList.size() + 1];
                    strArr[0] = "OBD deaktivieren";
                    while (i < arrayList.size()) {
                        int i2 = i + 1;
                        android.bluetooth.BluetoothDevice device=arrayList.get(i);
                        strArr[i2] = ("Android-Vlink".equalsIgnoreCase(device.getName()) ? "★ Android-Vlink · Vgate" : device.getName()) + " / " + device.getAddress();
                        i = i2;
                    }
                    new android.app.AlertDialog.Builder(this).setTitle("Vgate · Android-Vlink wählen\nErstkopplung in Android mit PIN 1234").setItems(strArr, new android.content.DialogInterface.OnClickListener() { // from class: MainActivity$$ExternalSyntheticLambda46
                        @Override // android.content.DialogInterface.OnClickListener
                        public final void onClick(android.content.DialogInterface dialogInterface, int i3) {
                            m45lambda$obdSetup$33$atmlautnermorlidriveMainActivity(arrayList, dialogInterface, i3);
                        }
                    }).setNeutralButton("Bluetooth-Einstellungen", new android.content.DialogInterface.OnClickListener() { // from class: MainActivity$$ExternalSyntheticLambda47
                        @Override // android.content.DialogInterface.OnClickListener
                        public final void onClick(android.content.DialogInterface dialogInterface, int i3) {
                            m46lambda$obdSetup$34$atmlautnermorlidriveMainActivity(dialogInterface, i3);
                        }
                    }).setNegativeButton("Abbrechen", (android.content.DialogInterface.OnClickListener) null).show();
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
            int i = 1;
            double dSum = store.sum("SELECT COALESCE(SUM(liters),0) FROM fuel WHERE vehicle_id=?", store.vehicleArg());
            Store store2 = this.store;
            StringBuilder sbAppend = new StringBuilder("GPS-Strecke: ").append(fmt(this.store.totalKm(), 1)).append(" km\nTankmenge: ").append(fmt(dSum, 2)).append(" l\nTankkosten: ").append(fmt(store2.sum("SELECT COALESCE(SUM(total),0) FROM fuel WHERE vehicle_id=?", store2.vehicleArg()), 2)).append(" €\nTankvorgänge: ");
            Store store3 = this.store;
            String string = sbAppend.append(fmt(store3.sum("SELECT COUNT(*) FROM fuel WHERE vehicle_id=?", store3.vehicleArg()), 0)).toString();
            Store store4 = this.store;
            org.json.JSONArray jSONArrayQuery = store4.query("SELECT * FROM fuel WHERE vehicle_id=? AND odo IS NOT NULL ORDER BY time,id", store4.vehicleArg());
            double d = -1.0d;
            int i2 = 0;
            double d2 = 0.0d;
            double d3 = 0.0d;
            double dOptDouble = 0.0d;
            while (i2 < jSONArrayQuery.length()) {
                org.json.JSONObject jSONObjectOptJSONObject = jSONArrayQuery.optJSONObject(i2);
                double dOptDouble2 = jSONObjectOptJSONObject.optDouble("odo");
                int i3 = jSONObjectOptJSONObject.optInt("full") == i ? i : 0;
                if (d >= 0.0d) {
                    dOptDouble += jSONObjectOptJSONObject.optDouble("liters");
                    if (i3 != 0) {
                        if (dOptDouble2 > d) {
                            d2 += dOptDouble2 - d;
                            d3 += dOptDouble;
                        }
                        dOptDouble = 0.0d;
                        d = dOptDouble2;
                    }
                } else if (i3 != 0) {
                    dOptDouble = 0.0d;
                    d = dOptDouble2;
                }
                i2++;
                i = 1;
            }
            if (d2 > 0.0d) {
                string = string + "\nØ Volltank-Verbrauch: " + fmt((d3 * 100.0d) / d2, 2) + " l/100 km";
            }
            showText("Fahrzeugstatistik", string, MainActivity.Area.SETTINGS, new MainActivity$$ExternalSyntheticLambda0(this));
        }
    }

    @Override // android.app.Activity
    protected void onActivityResult(int i, int i2, android.content.Intent intent) {
        super.onActivityResult(i, i2, intent);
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
                    device = name + " unterstützt nur BLE. Morli Drive benötigt Bluetooth Classic (SPP).";
                else {
                    device = name + " ist gekoppelt";
                    ready = true;
                }
            }
        } catch (SecurityException | IllegalArgumentException e) {
            device = "Bitte Adapter erneut auswählen";
        }
        AlertDialog.Builder dialog = new AlertDialog.Builder(this).setTitle("OBD-Verbindung")
                .setMessage(device + "\nGPS-Berechtigung: " + (gps ? "erteilt" : "fehlt")
                        + "\nLadestrom: " + (plugged ? "ja" : "fehlt · Test ohne Kabel möglich")
                        + "\nStatus: " + ObdClient.status)
                .setNegativeButton("Schließen", null)
                .setNeutralButton("Adapter wählen", (d, w) -> obdSetup());
        if (ready) dialog.setPositiveButton("OBD 5 Min. testen", (d, w) -> { ObdClient.testForFiveMinutes(); requestLocation(); });
        dialog.show();
    }

}
