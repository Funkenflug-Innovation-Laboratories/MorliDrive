package at.mlautner.morlidrive;
import android.Manifest;import android.app.*;import android.content.*;import android.content.pm.PackageManager;import android.os.*;import android.view.*;import android.widget.*;import org.json.*;import java.io.*;import java.text.*;import java.util.*;

public final class MainActivity extends Activity {
    private enum Area { DRIVE, FUEL, SETTINGS, INTRO }
    private static final int BLUE=DriveUi.BLUE,TEXT=DriveUi.TEXT,MUTED=DriveUi.MUTED;
    private Store store;
    private DriveUi ui;
    private FuelModule tankBook;
    private DawarichSettings dawarich;
    private CockpitActions shortcuts;
    private VehicleDashboard vehicle;
    private Area area = Area.DRIVE;
    private boolean vehicleOpen, driveShown;
    private final Handler h = new Handler(Looper.getMainLooper());
    private FrameLayout pages;
    private LinearLayout navigationBar;
    private View drivePage;
    private Runnable backAction;
    private EditText introName, introPlate;
    private TextView speed,status,odo,trip,clock,warning,obdText,vehicleTitle;
    private MapView map;
    private boolean kiosk = true;
    private long lastWarningCheck;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            refresh();
            h.postDelayed(this, 1000);
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        store = new Store(this);
        ui = new DriveUi(this);
        tankBook = new FuelModule(this, store, ui, this::fuelAllowed);
        dawarich = new DawarichSettings(this, store, ui, this::settingsAllowed);
        shortcuts = new CockpitActions(store);
        vehicle = new VehicleDashboard(this, store, this::openDrive);
        kiosk = Boolean.parseBoolean(store.get("immersive", "true"));
        LinearLayout shell = ui.column();
        shell.setBackgroundColor(DriveUi.BACKGROUND);
        pages = new FrameLayout(this);
        shell.addView(pages, new LinearLayout.LayoutParams(-1, 0, 1));
        navigationBar = ui.row();
        navigationBar.setPadding(dp(9), dp(6), dp(9), dp(8));
        navigationBar.setBackgroundColor(DriveUi.BACKGROUND);
        shell.addView(navigationBar, new LinearLayout.LayoutParams(-1, -2));
        setContentView(shell);
        if (!introSeen() || state != null && Area.INTRO.name().equals(state.getString("area"))) {
            introduction(state == null ? null : state.getString("introName"),
                    state == null ? null : state.getString("introPlate"));
        } else if (state != null && Area.FUEL.name().equals(state.getString("area"))) {
            tankBook.open();
        } else if (state != null && Area.SETTINGS.name().equals(state.getString("area"))) {
            setup();
        } else if (state != null && state.getBoolean("vehicleOpen")) {
            openVehicle();
        } else {
            openDrive();
        }
        immersive();
        if (state == null && introSeen()) requestLocation();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("area", area.name());
        state.putBoolean("vehicleOpen", vehicleOpen);
        if (area == Area.INTRO) {
            state.putString("introName", value(introName));
            state.putString("introPlate", value(introPlate));
        }
        super.onSaveInstanceState(state);
    }
    private int dp(int d){return ui.dp(d);}
    private LinearLayout box(boolean vertical){return vertical ? ui.column() : ui.row();}
    private TextView label(String t,int size,int color){TextView v=ui.text(t,size,color);v.setGravity(Gravity.CENTER);return v;}
    private Button btn(String t,Runnable r){return ui.button(t, TEXT, false, r);}
    private void add(LinearLayout l,View v,int w,int ht,float weight){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w<0?w:dp(w),ht<0?ht:dp(ht),weight);p.setMargins(dp(3),dp(3),dp(3),dp(3));l.addView(v,p);}

    private void show(Area next, View view, Runnable back) {
        if (next != Area.FUEL) tankBook.deactivate();
        view.setFocusableInTouchMode(true);
        View focus = getCurrentFocus();
        if (focus != null && focus != view) {
            getSystemService(android.view.inputmethod.InputMethodManager.class)
                    .hideSoftInputFromWindow(focus.getWindowToken(), 0);
            focus.clearFocus();
        }
        for (int i = pages.getChildCount() - 1; i >= 0; i--) {
            View child = pages.getChildAt(i);
            if (child != drivePage && child != view) pages.removeViewAt(i);
        }
        if (drivePage != null) drivePage.setVisibility(view == drivePage ? View.VISIBLE : View.GONE);
        if (view.getParent() == null) pages.addView(view, new FrameLayout.LayoutParams(-1, -1));
        view.requestFocus();
        driveShown = view == drivePage;
        vehicleOpen = false;
        area = next;
        backAction = back;
        navigationBar.setVisibility(next == Area.INTRO ? View.GONE : View.VISIBLE);
        navigationBar.removeAllViews();
        add(navigationBar, ui.button("Fahren", BLUE, next == Area.DRIVE,
                () -> { if (!driveShown) openDrive(); }), 0, 52, 1);
        add(navigationBar, ui.button("Tanken", DriveUi.GREEN, next == Area.FUEL,
                () -> { if (next != Area.FUEL || backAction != null) fuel(); }), 0, 52, 1);
        add(navigationBar, ui.button("Einstellungen", DriveUi.VIOLET, next == Area.SETTINGS,
                () -> { if (next != Area.SETTINGS || backAction != null) setup(); }), 0, 52, 1);
        immersive();
    }

    private void openDrive() {
        if (drivePage == null) drivePage = buildDrive();
        vehicleTitle.setText(vehicleCaption());
        show(Area.DRIVE, drivePage, null);
        refresh();
    }

    void showFuel(String title, LinearLayout content, Runnable back) {
        show(Area.FUEL, page(title, DriveUi.GREEN, content, back), back);
    }

    void showSettings(String title, LinearLayout content) {
        show(Area.SETTINGS, page(title, DriveUi.VIOLET, content, this::setup), this::setup);
    }

    private View page(String title, int accent, LinearLayout content, Runnable back) {
        LinearLayout page = ui.column();
        LinearLayout header = ui.row();
        header.setPadding(dp(13), dp(6), dp(13), dp(2));
        if (back != null) add(header, ui.button("‹ Zurück", accent, false, back), 85, 48, 0);
        add(header, ui.title(title, 24, accent), 0, -2, 1);
        page.addView(header, new LinearLayout.LayoutParams(-1, -2));
        page.addView(ui.scroll(content), new LinearLayout.LayoutParams(-1, 0, 1));
        return page;
    }

    private View buildDrive() {
        android.content.res.Configuration config = getResources().getConfiguration();
        boolean portrait = config.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT;
        LinearLayout root = box(true);
        root.setBackgroundColor(DriveUi.BACKGROUND);
        root.setPadding(dp(9), dp(5), dp(9), dp(2));

        LinearLayout top = box(false);
        add(root, top, -1, 44, 0);
        vehicleTitle = ui.title(vehicleCaption(), 17, TEXT);
        vehicleTitle.setMaxLines(2);
        vehicleTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        vehicleTitle.setGravity(Gravity.CENTER_VERTICAL);
        add(top, vehicleTitle, 0, -1, 3);
        status = label("GPS wartet", 14, BLUE);
        add(top, status, 0, -1, 2);
        clock = label("", 16, TEXT);
        add(top, clock, 0, -1, 1);

        LinearLayout middle = box(portrait);
        add(root, middle, -1, 0, 1);
        FrameLayout mapFrame = new FrameLayout(this);
        mapFrame.setBackground(ui.panel(DriveUi.SURFACE, 16, DriveUi.BORDER));
        mapFrame.setClipToOutline(true);
        map = new MapView(this);
        mapFrame.addView(map, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout zoom = box(true);
        zoom.addView(btn("+", () -> map.zoom(1)));
        zoom.addView(btn("-", () -> map.zoom(-1)));
        mapFrame.addView(zoom, new FrameLayout.LayoutParams(dp(54), -2, Gravity.TOP | Gravity.END));

        LinearLayout side = box(true);
        side.setBackground(ui.panel(DriveUi.SURFACE, 16, DriveUi.BORDER));
        side.setPadding(dp(8), dp(6), dp(8), dp(8));
        add(side, label("GPS-Tacho", 14, MUTED), -1, -2, 0);
        speed = label("–", 68, TEXT);
        speed.setTypeface(android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL));
        add(side, speed, -1, -2, 0);
        add(side, label("km/h", 18, MUTED), -1, -2, 0);
        trip = label("Keine Fahrt", 16, BLUE);
        add(side, trip, -1, -2, 0);
        odo = label("Kilometerstand: -", 15, TEXT);
        add(side, odo, -1, -2, 0);
        warning = label("", 14, 0xffffbf69);
        add(side, warning, -1, -2, 0);
        obdText = label("OBD aus", 13, MUTED);
        add(side, obdText, -1, -2, 0);
        ScrollView instruments = new ScrollView(this);
        instruments.addView(side);
        instruments.setFillViewport(true);
        if (portrait) {
            add(middle, instruments, -1, 0, 2);
            add(middle, mapFrame, -1, 0, 3);
        } else {
            add(middle, mapFrame, 0, -1, 3);
            add(middle, instruments, 0, -1, 2);
        }

        LinearLayout actionBar = box(false);
        add(root, actionBar, -1, 54, 0);
        HorizontalScrollView actionScroll = new HorizontalScrollView(this);
        actionScroll.setFillViewport(true);
        LinearLayout actions = box(false);
        actionScroll.addView(actions);
        add(actionBar, actionScroll, 0, -1, 1);
        for (String name : shortcuts.visible()) {
            Runnable action;
            int accent;
            switch (name) {
                case "Navi": action = this::navigation; accent = BLUE; break;
                case "Radar": action = () -> mark("Radar"); accent = DriveUi.AMBER; break;
                case "Gefahr": action = () -> mark("Gefahr"); accent = DriveUi.RED; break;
                case "Tanken": continue;
                case "Parken": action = () -> mark("Parken"); accent = DriveUi.GREEN; break;
                case "Fahrten": action = this::history; accent = DriveUi.VIOLET; break;
                case "Fahrzeug": action = this::showVehicle; accent = DriveUi.VIOLET; break;
                default: continue;
            }
            add(actions, ui.button(name, accent, false, action), 86, -1, 1);
        }
        if (actions.getChildCount() == 0) root.removeView(actionBar);
        return root;
    }
    // Offline navigation is provided by an installed OsmAnd application.
    // Keep the existing foreground GPS service active when leaving this Activity.
    private void navigation(){
        if(fresh()&&!stopped()){toast("Navi-Ziel nur im Stand eingeben.");return;}
        String[] packages={"net.osmand.plus","net.osmand","net.osmand.dev"};
        for(String pkg:packages){
            Intent launch=getPackageManager().getLaunchIntentForPackage(pkg);
            if(launch!=null){
                try{startActivity(launch);return;}catch(ActivityNotFoundException|SecurityException ignored){}
            }
        }
        showText("Offline-Navigation mit OsmAnd",
                "Installiere OsmAnd und lade im WLAN die Standardkarten für alle neun österreichischen Bundesländer herunter. "
                        + "Wähle das Auto-Profil und die deutsche Offline-Sprachausgabe. "
                        + "Anschließend öffnet die Schaltfläche Navi OsmAnd.",
                Area.DRIVE, this::openDrive);
    }
    private void showVehicle() {
        if (safe()) openVehicle();
    }

    private void openVehicle() {
        show(Area.DRIVE, vehicle.create(), this::openDrive);
        vehicleOpen = true;
    }

    @Override public void onBackPressed() {
        if (backAction != null) backAction.run();
        else if (area != Area.DRIVE && introSeen()) openDrive();
        else super.onBackPressed();
    }

    private void requestLocation() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) startGPS();
        else requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 11);
    }

    private boolean introSeen() {
        return "true".equals(store.get("intro_seen", "false"));
    }

    private void introduction(String draftName, String draftPlate) {
        LinearLayout content = ui.column();
        ui.add(content, ui.text("Dein Cockpit, Tankbuch und die App-Einstellungen auf einen Blick.", 16, MUTED));
        LinearLayout profile = ui.card(content, "Fahrzeugprofil", BLUE);
        introName = ui.field(profile, "Name", "z. B. Golf", draftName == null
                ? store.get("vehicle_name", "") : draftName, android.text.InputType.TYPE_CLASS_TEXT);
        introPlate = ui.field(profile, "Kennzeichen", "z. B. VO 123 AB", draftPlate == null
                ? store.get("vehicle_plate", "") : draftPlate,
                android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        ui.action(profile, "Profil speichern und starten", BLUE, () -> {
            if (saveProfile(introName, introPlate)) finishIntroduction();
        });
        ui.action(profile, introSeen() ? "Zum Cockpit" : "Später einrichten", MUTED, this::finishIntroduction);
        LinearLayout guide = ui.card(content, "So findest du dich zurecht", DriveUi.VIOLET);
        guideLine(guide, "Fahren", "Karte, GPS-Tacho, Navi und Schnellaktionen.", BLUE);
        guideLine(guide, "Tanken", "Tankvorgänge erfassen und Paperless-Belege übernehmen.", DriveUi.GREEN);
        guideLine(guide, "Einstellungen", "Profil, GPS, Anzeige, Paperless und Dawarich verwalten.", DriveUi.VIOLET);
        show(Area.INTRO, page("Willkommen bei Morli Drive", BLUE, content, null), null);
    }

    private void guideLine(LinearLayout card, String title, String detail, int color) {
        ui.add(card, ui.title(title, 16, color));
        ui.add(card, ui.text(detail, 15, MUTED));
    }

    private void finishIntroduction() {
        boolean firstTime = !introSeen();
        store.set("intro_seen", "true");
        introName = null;
        introPlate = null;
        openDrive();
        if (firstTime) requestLocation();
    }

    private String vehicleCaption() {
        String name = store.get("vehicle_name", "");
        String plate = store.get("vehicle_plate", "");
        if (name.isEmpty()) return "Morli Drive";
        return plate.isEmpty() ? name : name + " · " + plate;
    }

    private boolean saveProfile(EditText name, EditText plate) {
        if (!settingsAllowed()) return false;
        String vehicleName = value(name);
        String numberPlate = value(plate).toUpperCase(Locale.ROOT);
        if (vehicleName.isEmpty() || vehicleName.length() > 40) {
            name.setError("Name mit höchstens 40 Zeichen eingeben");
            return false;
        }
        if (numberPlate.isEmpty() || numberPlate.length() > 20) {
            plate.setError("Kennzeichen mit höchstens 20 Zeichen eingeben");
            return false;
        }
        store.saveVehicleProfile(vehicleName, numberPlate);
        return true;
    }

    private static String value(EditText input) {
        return input.getText().toString().trim();
    }

    private boolean settingsAllowed() {
        if (fresh() && !stopped()) {
            toast("Einstellungen bitte im Stand ändern.");
            return false;
        }
        return true;
    }

    private void fuel() {
        if (!fuelAllowed()) return;
        tankBook.deactivate();
        if (fresh()) {
            tankBook.open();
        } else {
            LinearLayout content = ui.column();
            LinearLayout stopped = ui.card(content, "Tankbuch im Stand bedienen", DriveUi.GREEN);
            ui.add(stopped, ui.text("Der aktuelle GPS-Stand ist unbekannt.", 15, MUTED));
            ui.action(stopped, "Ich bin im Stand", DriveUi.GREEN, () -> {
                if (fuelAllowed()) tankBook.open();
            });
            showFuel("Tanken", content, this::openDrive);
        }
    }

    private void setup() {
        if (!settingsAllowed()) {
            if (pages.getChildCount() == 0) openDrive();
            return;
        }
        LinearLayout content = ui.column();
        LinearLayout vehicle = ui.card(content, "Fahrzeug und Cockpit", BLUE);
        ui.add(vehicle, ui.text(vehicleCaption(), 16, MUTED));
        ui.action(vehicle, "Fahrzeugprofil und Kilometerstand", BLUE, this::vehicleSettings);
        ui.action(vehicle, "Cockpit-Schnellaktionen sortieren", BLUE, this::editShortcuts);
        ui.action(vehicle, "GPS, Anzeige und Bluetooth", BLUE, this::displaySettings);
        LinearLayout connections = ui.card(content, "Verbindungen", DriveUi.VIOLET);
        ui.action(connections, "Dawarich", DriveUi.VIOLET, dawarich::show);
        ui.action(connections, "Paperless", DriveUi.GREEN, this::openPaperlessSettings);
        LinearLayout data = ui.card(content, "Daten und Hilfe", TEXT);
        ui.action(data, "Fahrzeugstatistik", TEXT, this::stats);
        ui.action(data, "Daten als JSON exportieren", TEXT, () -> {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
                    .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "morli-drive-export.json");
            startActivityForResult(intent, 12);
        });
        ui.action(data, "Einführung öffnen", DriveUi.VIOLET, () -> introduction(null, null));
        show(Area.SETTINGS, page("Einstellungen", DriveUi.VIOLET, content, null), null);
    }

    void openPaperlessSettings() {
        if (settingsAllowed()) tankBook.settings();
    }

    private void vehicleSettings() {
        LinearLayout content = ui.column();
        LinearLayout profile = ui.card(content, "Fahrzeugprofil", BLUE);
        EditText name = ui.field(profile, "Name", "z. B. Golf", store.get("vehicle_name", ""),
                android.text.InputType.TYPE_CLASS_TEXT);
        EditText plate = ui.field(profile, "Kennzeichen", "z. B. VO 123 AB", store.get("vehicle_plate", ""),
                android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        ui.action(profile, "Profil speichern", BLUE, () -> {
            if (saveProfile(name, plate)) {
                plate.setText(store.get("vehicle_plate", ""));
                toast("Profil gespeichert");
            }
        });
        LinearLayout distance = ui.card(content, "Kilometerstand", BLUE);
        EditText km = ui.field(distance, "Kilometerstand am Fahrzeug", "km",
                store.calibrated() ? String.format(Locale.US, "%.1f", store.odo()) : "",
                android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        ui.action(distance, "Kilometerstand kalibrieren", BLUE, () -> {
            if (!settingsAllowed()) return;
            try {
                double reading = number(km);
                if (reading < 0 || reading > 3000000) throw new NumberFormatException();
                store.calibrate(reading);
                toast("Kilometerstand kalibriert");
            } catch (NumberFormatException e) {
                km.setError("Gültigen Kilometerstand eingeben");
            }
        });
        showSettings("Fahrzeugprofil", content);
    }

    private void displaySettings() {
        LinearLayout content = ui.column();
        LinearLayout tracking = ui.card(content, "GPS-Aufzeichnung", BLUE);
        ui.action(tracking, "GPS starten", BLUE, this::requestLocation);
        ui.action(tracking, "GPS stoppen", TEXT, () -> stopService(new Intent(this, DriveService.class)));
        if (Build.VERSION.SDK_INT >= 33) ui.action(tracking, "Benachrichtigungen erlauben", TEXT,
                () -> requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 13));
        LinearLayout bluetooth = ui.card(content, "OBD und Bluetooth", BLUE);
        ui.action(bluetooth, "OBD-II-Adapter auswählen", BLUE, this::obdSetup);
        ui.action(bluetooth, "OBD-Livewerte", TEXT, this::obdDetails);
        LinearLayout display = ui.card(content, "Anzeige", DriveUi.VIOLET);
        ui.action(display, kiosk ? "Vollbild ausschalten" : "Vollbild einschalten", DriveUi.VIOLET, () -> {
            if (!settingsAllowed()) return;
            kiosk = !kiosk;
            store.set("immersive", Boolean.toString(kiosk));
            displaySettings();
        });
        ui.action(display, "Kiosk / App anheften oder lösen", TEXT, this::toggleScreenPinning);
        showSettings("GPS, Anzeige und Bluetooth", content);
    }

    private void editShortcuts() {
        if (!settingsAllowed()) return;
        ArrayList<String> draft = new ArrayList<>(shortcuts.visible());
        draft.remove("Tanken");
        LinearLayout content = ui.column();
        LinearLayout editor = ui.card(content, "Angezeigte Schnellaktionen", BLUE);
        LinearLayout entries = ui.column();
        ui.add(editor, entries);
        Runnable render = new Runnable() {
            @Override public void run() {
                entries.removeAllViews();
                for (int i = 0; i < draft.size(); i++) {
                    int index = i;
                    LinearLayout row = ui.row();
                    add(row, ui.text(draft.get(i), 16, TEXT), 0, -2, 1);
                    add(row, btn("↑", () -> {
                        if (index > 0) { Collections.swap(draft, index, index - 1); run(); }
                    }), 44, 48, 0);
                    add(row, btn("↓", () -> {
                        if (index + 1 < draft.size()) { Collections.swap(draft, index, index + 1); run(); }
                    }), 44, 48, 0);
                    add(row, btn("×", () -> { draft.remove(index); run(); }), 44, 48, 0);
                    ui.add(entries, row);
                }
                for (String name : CockpitActions.DEFAULT) {
                    if (!"Tanken".equals(name) && !draft.contains(name)) {
                        ui.action(entries, "+ " + name, TEXT, () -> { draft.add(name); run(); });
                    }
                }
            }
        };
        render.run();
        ui.action(editor, "Reihenfolge speichern", BLUE, () -> {
            if (!settingsAllowed()) return;
            shortcuts.save(draft);
            if (drivePage != null) pages.removeView(drivePage);
            drivePage = null;
            setup();
        });
        ui.action(editor, "Standardreihenfolge einsetzen", MUTED, () -> {
            draft.clear();
            draft.addAll(Arrays.asList(CockpitActions.DEFAULT));
            draft.remove("Tanken");
            render.run();
        });
        showSettings("Schnellaktionen", content);
    }
    private void showText(String title, String detail, Area next, Runnable back) {
        LinearLayout content = ui.column();
        ui.add(content, ui.text(detail, 16, TEXT));
        show(next, page(title, next == Area.SETTINGS ? DriveUi.VIOLET : BLUE, content, back), back);
    }
    private void startGPS(){startForegroundService(new Intent(this,DriveService.class));}
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==11&&checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)startGPS();else if(r==11)toast("GPS-Berechtigung erforderlich");if(r==14&&g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)obdSetup();}
    @Override protected void onResume(){super.onResume();h.removeCallbacks(tick);h.post(tick);immersive();}
    @Override protected void onPause(){h.removeCallbacks(tick);super.onPause();}
    @Override protected void onDestroy(){h.removeCallbacksAndMessages(null);store.close();super.onDestroy();}
    @Override public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(f)immersive();}
    private void immersive(){getWindow().getDecorView().setSystemUiVisibility(kiosk?(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION):0);}
    private void toggleScreenPinning() {
        if (fresh() && !stopped()) {
            toast("App nur im Stand anheften oder lösen.");
            return;
        }
        ActivityManager manager = getSystemService(ActivityManager.class);
        try {
            if (manager.getLockTaskModeState() == ActivityManager.LOCK_TASK_MODE_NONE) {
                startLockTask();
            } else {
                stopLockTask();
            }
        } catch (IllegalStateException | SecurityException unavailable) {
            toast("App-Anheftung in den Android-Einstellungen prüfen.");
        }
    }
    private boolean fresh(){TripEngine.Fix f=DriveService.latest;return f!=null&&SystemClock.elapsedRealtime()-f.mono<=10000;}
    private boolean stopped(){return fresh()&&DriveService.latest.kmh<3;}
    private boolean safe(){if(!stopped()){toast("Nur im Stand mit gültigem GPS bedienen.");return false;}return true;}
    private String fmt(double v,int decimals){return String.format(Locale.GERMANY,"%,."+decimals+"f",v);}
    private void refresh(){Intent battery=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));if(battery!=null&&battery.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);if(vehicleOpen){vehicle.update();return;}if(!driveShown)return;TripEngine.Fix f=DriveService.latest;boolean valid=fresh();speed.setText(valid?String.valueOf(Math.round(f.kmh)):"–");status.setText(DriveService.status);clock.setText(new SimpleDateFormat("HH:mm",Locale.GERMANY).format(new Date()));trip.setText(DriveService.driving?"● Fahrt   "+fmt(DriveService.tripMeters/1000,1)+" km":"Bereit / Standby");odo.setText(store.calibrated()?"GPS-km: "+fmt(store.odo(),1):"Kilometerstand kalibrieren");map.update(f,DriveService.driving);ObdClient.Snapshot o=ObdClient.latest;obdText.setText(o==null||SystemClock.elapsedRealtime()-o.time>15000?ObdClient.status: "OBD  "+obdValue(o,0x0C," U/min",0)+"   "+obdValue(o,0x05," °C",0)+"\n"+obdValue(o,0x42," V",1)+"   Tank "+obdValue(o,0x2F," %",0));if(SystemClock.elapsedRealtime()-lastWarningCheck>5000){lastWarningCheck=SystemClock.elapsedRealtime();nearby(valid?f:null);}}
    private void nearby(TripEngine.Fix f){if(f==null){warning.setText("");return;}long now=System.currentTimeMillis();JSONArray marks=store.query("SELECT * FROM marks WHERE (kind='Radar' OR kind='Gefahr') AND time>? AND lat BETWEEN ? AND ? AND lon BETWEEN ? AND ?",Long.toString(now-7*86400000L),Double.toString(f.lat-.01),Double.toString(f.lat+.01),Double.toString(f.lon-.03),Double.toString(f.lon+.03));double nearest=501;String kind="";for(int i=0;i<marks.length();i++){JSONObject j=marks.optJSONObject(i);double d=TripEngine.meters(f,new TripEngine.Fix(0,0,j.optDouble("lat"),j.optDouble("lon"),0,1));if(d<nearest){nearest=d;kind=j.optString("kind");}}warning.setText(kind.isEmpty()?"":kind+"-Markierung ca. "+Math.round(nearest/10)*10+" m (ungeprüft)");}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private void mark(String kind){if(!safe())return;store.mark(DriveService.latest,kind);toast(kind+" lokal gespeichert");}
    private double number(EditText e){double n=Double.parseDouble(e.getText().toString().trim().replace(',','.'));if(!Double.isFinite(n))throw new NumberFormatException();return n;}
    private boolean fuelAllowed(){if(DriveService.driving||(fresh()&&!stopped())){toast("Tankbuch nur im Stand bedienen");return false;}return true;}
    private void history(){if(!safe())return;JSONArray trips=store.query("SELECT * FROM trips ORDER BY id DESC LIMIT 50"),fuels=store.query("SELECT * FROM fuel ORDER BY id DESC LIMIT 50");StringBuilder s=new StringBuilder("Gesamt: "+fmt(store.totalKm(),1)+" km\n\nFAHRTEN\n");DateFormat df=new SimpleDateFormat("dd.MM. HH:mm",Locale.GERMANY);for(int i=0;i<trips.length();i++){JSONObject j=trips.optJSONObject(i);s.append(df.format(new Date(j.optLong("started")))).append("   ").append(fmt(j.optDouble("meters")/1000,1)).append(" km\n");}s.append("\nTANKBUCH\n");for(int i=0;i<fuels.length();i++){JSONObject j=fuels.optJSONObject(i);s.append(df.format(new Date(j.optLong("time")))).append("   ").append(fmt(j.optDouble("liters"),2)).append(" l   ").append(fmt(j.optDouble("total"),2)).append(" €").append(j.optString("paperless","").isEmpty()?"":" · Paperless #"+j.optString("paperless")).append("\n");}showText("Fahrten und Tankbuch", s.toString(), Area.DRIVE, this::openDrive);}
    private void obdDetails(){if(fresh()&&!stopped())return;ObdClient.Snapshot o=ObdClient.latest;if(o==null||SystemClock.elapsedRealtime()-o.time>15000){toast(ObdClient.status);return;}String[] labels={"Drehzahl","ECU-Geschwindigkeit","Kühlwasser","Motorlast","Ansaugluft","Drosselklappe","Tankfüllstand","Steuergerätespannung","Kraftstoffrate"};String[] units={" U/min"," km/h"," °C"," %"," °C"," %"," %"," V"," l/h"};int[] ids={0x0C,0x0D,0x05,0x04,0x0F,0x11,0x2F,0x42,0x5E};StringBuilder b=new StringBuilder();for(int i=0;i<ids.length;i++)b.append(labels[i]).append(": ").append(obdValue(o,ids[i],units[i],1)).append("\n");showText("OBD-Momentaufnahme", b.toString(), Area.SETTINGS, this::displaySettings);}
    private String obdValue(ObdClient.Snapshot o,int p,String unit,int dec){double v=o.get(p);return Double.isFinite(v)?fmt(v,dec)+unit:"–";}
    private void obdSetup(){if(fresh()&&!stopped())return;if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},14);return;}try{android.bluetooth.BluetoothManager manager=(android.bluetooth.BluetoothManager)getSystemService(BLUETOOTH_SERVICE);android.bluetooth.BluetoothAdapter a=manager.getAdapter();if(a==null||!a.isEnabled()){toast("Bluetooth in Android aktivieren");return;}java.util.ArrayList<android.bluetooth.BluetoothDevice> devices=new java.util.ArrayList<>(a.getBondedDevices());String[] names=new String[devices.size()+1];names[0]="OBD deaktivieren";for(int i=0;i<devices.size();i++)names[i+1]=devices.get(i).getName()+" / "+devices.get(i).getAddress();new AlertDialog.Builder(this).setTitle("Gekoppelter Bluetooth-Classic OBD-Adapter").setItems(names,(d,i)->{store.set("obd_mac",i==0?"":devices.get(i-1).getAddress());if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)startGPS();}).setNeutralButton("Bluetooth-Einstellungen",(d,w)->startActivity(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))).setNegativeButton("Abbrechen",null).show();}catch(Exception e){toast("Bluetooth nicht verfügbar");}}
    private void stats(){if(!safe())return;double liters=store.sum("SELECT COALESCE(SUM(liters),0) FROM fuel"),cost=store.sum("SELECT COALESCE(SUM(total),0) FROM fuel");String text="GPS-Strecke: "+fmt(store.totalKm(),1)+" km\nTankmenge: "+fmt(liters,2)+" l\nTankkosten: "+fmt(cost,2)+" €\nTankvorgänge: "+fmt(store.sum("SELECT COUNT(*) FROM fuel"),0);JSONArray a=store.query("SELECT * FROM fuel WHERE odo IS NOT NULL ORDER BY time,id");double start=-1,used=0,dist=0,volume=0;for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);double od=j.optDouble("odo");boolean full=j.optInt("full")==1;if(start>=0){used+=j.optDouble("liters");if(full){if(od>start){dist+=od-start;volume+=used;}start=od;used=0;}}else if(full){start=od;used=0;}}if(dist>0)text+="\nØ Volltank-Verbrauch: "+fmt(volume*100/dist,2)+" l/100 km";showText("Fahrzeugstatistik", text, Area.SETTINGS, this::setup);}
    @Override protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r==12&&c==RESULT_OK&&d!=null&&d.getData()!=null){try(OutputStream out=getContentResolver().openOutputStream(d.getData())){out.write(store.export().toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));toast("Export gespeichert");}catch(Exception e){toast("Export fehlgeschlagen");}}}
}
