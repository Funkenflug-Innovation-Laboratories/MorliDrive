package at.mlautner.morlidrive;
import android.Manifest;import android.app.*;import android.content.*;import android.content.pm.PackageManager;import android.graphics.Color;import android.os.*;import android.view.*;import android.widget.*;import org.json.*;import java.io.*;import java.text.*;import java.util.*;

public final class MainActivity extends Activity {
    private static final int BG=0xff101820,PANEL=0xff1d2b37,BLUE=0xff62b4ff,TEXT=0xffeef4fa,MUTED=0xffaebfce;
    private static final java.util.concurrent.atomic.AtomicBoolean syncing=new java.util.concurrent.atomic.AtomicBoolean();private Store store;private FuelModule tankBook;private CockpitActions shortcuts;private VehicleDashboard vehicle;private boolean vehicleOpen;private Handler h=new Handler();private TextView speed,status,odo,trip,clock;private MapView map;private boolean kiosk=true;private TextView warning,obdText;private long lastWarningCheck;private final Runnable tick=new Runnable(){public void run(){refresh();h.postDelayed(this,1000);}};
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        store = new Store(this);
        tankBook = new FuelModule(this, store, this::fuelAllowed);
        shortcuts = new CockpitActions(store);
        vehicle = new VehicleDashboard(this, store, () -> {
            vehicleOpen = false;
            build();
            immersive();
        });
        kiosk = Boolean.parseBoolean(store.get("immersive", "true"));
        build();
        immersive();
        if (state == null) {
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                startGPS();
            } else {
                requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 11);
            }
        } else if (state.getBoolean("vehicleOpen")) {
            vehicleOpen = true;
            setContentView(vehicle.create());
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("vehicleOpen", vehicleOpen);
        super.onSaveInstanceState(state);
    }
    private int dp(int d){return (int)(getResources().getDisplayMetrics().density*d+.5f);}
    private LinearLayout box(boolean vertical){LinearLayout l=new LinearLayout(this);l.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);return l;}
    private TextView label(String t,int size,int color){TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(color);v.setGravity(Gravity.CENTER);return v;}
    private Button btn(String t,Runnable r){Button b=new Button(this);b.setText(t);b.setTextColor(TEXT);b.setAllCaps(false);b.setTextSize(15);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(PANEL));b.setOnClickListener(v->r.run());return b;}
    private void add(LinearLayout l,View v,int w,int ht,float weight){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w<0?w:dp(w),ht<0?ht:dp(ht),weight);p.setMargins(dp(3),dp(3),dp(3),dp(3));l.addView(v,p);}
    private void build() {
        android.content.res.Configuration config = getResources().getConfiguration();
        boolean portrait = config.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT;
        LinearLayout root = box(true);
        root.setBackgroundColor(BG);
        root.setPadding(dp(7), dp(4), dp(7), dp(4));
        setContentView(root);

        LinearLayout top = box(false);
        add(root, top, -1, 44, 0);
        add(top, label("MORLI DRIVE  /  VW", 16, TEXT), 0, -1, 2);
        status = label("GPS wartet", 14, BLUE);
        add(top, status, 0, -1, 2);
        clock = label("", 16, TEXT);
        add(top, clock, 0, -1, 1);

        LinearLayout middle = box(portrait);
        add(root, middle, -1, 0, 1);
        FrameLayout mapFrame = new FrameLayout(this);
        map = new MapView(this);
        mapFrame.addView(map, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout zoom = box(true);
        zoom.addView(btn("+", () -> map.zoom(1)));
        zoom.addView(btn("-", () -> map.zoom(-1)));
        mapFrame.addView(zoom, new FrameLayout.LayoutParams(dp(54), -2, Gravity.TOP | Gravity.END));

        LinearLayout side = box(true);
        side.setBackgroundColor(PANEL);
        add(side, label("GPS-GESCHWINDIGKEIT", 14, MUTED), -1, -2, 0);
        speed = label("-", 64, TEXT);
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
        ScrollView instruments = scroll(side);
        instruments.setFillViewport(true);
        if (portrait) {
            add(middle, instruments, -1, 0, 2);
            add(middle, mapFrame, -1, 0, 3);
        } else {
            add(middle, mapFrame, 0, -1, 3);
            add(middle, instruments, 0, -1, 2);
        }

        LinearLayout actionBar = box(false);
        add(root, actionBar, -1, 58, 0);
        HorizontalScrollView actionScroll = new HorizontalScrollView(this);
        actionScroll.setFillViewport(true);
        LinearLayout actions = box(false);
        actionScroll.addView(actions);
        add(actionBar, actionScroll, 0, -1, 1);
        for (String name : shortcuts.visible()) {
            Runnable action;
            switch (name) {
                case "Navi": action = this::navigation; break;
                case "Radar": action = () -> mark("Radar"); break;
                case "Gefahr": action = () -> mark("Gefahr"); break;
                case "Tanken": action = this::fuel; break;
                case "Parken": action = () -> mark("Parken"); break;
                case "Fahrten": action = this::history; break;
                case "Fahrzeug": action = this::showVehicle; break;
                default: continue;
            }
            add(actions, btn(name, action), 86, -1, 1);
        }
        add(actionBar, btn("Setup", this::setup), 80, -1, 0);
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
        new AlertDialog.Builder(this).setTitle("Offline-Navigation – OsmAnd")
            .setMessage("OsmAnd installieren und einmal im WLAN alle neun österreichischen Bundesländer als Standardkarten herunterladen. Offline-Navigation im Auto-Profil und deutsche Offline-Sprachausgabe einstellen. Danach startet der Navi-Button OsmAnd. Mit Zurück gelangst du wieder zu Morli Drive.")
            .setPositiveButton("Schließen",null).show();
    }
    private void showVehicle(){if(!safe())return;vehicleOpen=true;setContentView(vehicle.create());immersive();}
    @Override public void onBackPressed(){if(vehicleOpen){vehicleOpen=false;build();immersive();}else super.onBackPressed();}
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
    private void refresh(){Intent battery=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));if(battery!=null&&battery.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);if(vehicleOpen){vehicle.update();return;}TripEngine.Fix f=DriveService.latest;boolean valid=fresh();speed.setText(valid?String.valueOf(Math.round(f.kmh)):"–");status.setText(DriveService.status);clock.setText(new SimpleDateFormat("HH:mm",Locale.GERMANY).format(new Date()));trip.setText(DriveService.driving?"● Fahrt   "+fmt(DriveService.tripMeters/1000,1)+" km":"Bereit / Standby");odo.setText(store.calibrated()?"GPS-km: "+fmt(store.odo(),1):"Kilometerstand kalibrieren");map.update(f,DriveService.driving);ObdClient.Snapshot o=ObdClient.latest;obdText.setText(o==null||SystemClock.elapsedRealtime()-o.time>15000?ObdClient.status: "OBD  "+obdValue(o,0x0C," U/min",0)+"   "+obdValue(o,0x05," °C",0)+"\n"+obdValue(o,0x42," V",1)+"   Tank "+obdValue(o,0x2F," %",0));if(SystemClock.elapsedRealtime()-lastWarningCheck>5000){lastWarningCheck=SystemClock.elapsedRealtime();nearby(valid?f:null);}}
    private void nearby(TripEngine.Fix f){if(f==null){warning.setText("");return;}long now=System.currentTimeMillis();JSONArray marks=store.query("SELECT * FROM marks WHERE (kind='Radar' OR kind='Gefahr') AND time>? AND lat BETWEEN ? AND ? AND lon BETWEEN ? AND ?",Long.toString(now-7*86400000L),Double.toString(f.lat-.01),Double.toString(f.lat+.01),Double.toString(f.lon-.03),Double.toString(f.lon+.03));double nearest=501;String kind="";for(int i=0;i<marks.length();i++){JSONObject j=marks.optJSONObject(i);double d=TripEngine.meters(f,new TripEngine.Fix(0,0,j.optDouble("lat"),j.optDouble("lon"),0,1));if(d<nearest){nearest=d;kind=j.optString("kind");}}warning.setText(kind.isEmpty()?"":kind+"-Markierung ca. "+Math.round(nearest/10)*10+" m (ungeprüft)");}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private void mark(String kind){if(!safe())return;store.mark(DriveService.latest,kind);toast(kind+" lokal gespeichert");}
    private EditText field(LinearLayout l,String hint,String value,boolean numeric){EditText e=new EditText(this);e.setHint(hint);e.setText(value);e.setSingleLine(true);e.setTextColor(TEXT);if(numeric)e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);l.addView(e);return e;}
    private ScrollView scroll(LinearLayout l){ScrollView s=new ScrollView(this);s.addView(l);return s;}
    private LinearLayout form(){LinearLayout l=box(true);l.setPadding(dp(20),dp(6),dp(20),dp(6));return l;}
    private double number(EditText e){double n=Double.parseDouble(e.getText().toString().trim().replace(',','.'));if(!Double.isFinite(n))throw new NumberFormatException();return n;}
    private boolean fuelAllowed(){if(DriveService.driving||(fresh()&&!stopped())){toast("Tankbuch nur im Stand bedienen");return false;}return true;}
    private void fuel(){if(!fuelAllowed())return;if(!fresh())new AlertDialog.Builder(this).setTitle("Kein gültiges GPS").setMessage("Tankbuch nur im geparkten Fahrzeug oder zuhause bedienen.").setNegativeButton("Abbrechen",null).setPositiveButton("Ich bin im Stand",(d,w)->tankBook.open()).show();else tankBook.open();}
    private void history(){if(!safe())return;JSONArray trips=store.query("SELECT * FROM trips ORDER BY id DESC LIMIT 50"),fuels=store.query("SELECT * FROM fuel ORDER BY id DESC LIMIT 50");StringBuilder s=new StringBuilder("Gesamt: "+fmt(store.totalKm(),1)+" km\n\nFAHRTEN\n");DateFormat df=new SimpleDateFormat("dd.MM. HH:mm",Locale.GERMANY);for(int i=0;i<trips.length();i++){JSONObject j=trips.optJSONObject(i);s.append(df.format(new Date(j.optLong("started")))).append("   ").append(fmt(j.optDouble("meters")/1000,1)).append(" km\n");}s.append("\nTANKBUCH\n");for(int i=0;i<fuels.length();i++){JSONObject j=fuels.optJSONObject(i);s.append(df.format(new Date(j.optLong("time")))).append("   ").append(fmt(j.optDouble("liters"),2)).append(" l   ").append(fmt(j.optDouble("total"),2)).append(" €").append(j.optString("paperless","").isEmpty()?"":" · Paperless #"+j.optString("paperless")).append("\n");}new AlertDialog.Builder(this).setTitle("Fahrten und Tankbuch").setMessage(s).setPositiveButton("Schließen",null).show();}
    private void obdDetails(){if(fresh()&&!stopped())return;ObdClient.Snapshot o=ObdClient.latest;if(o==null||SystemClock.elapsedRealtime()-o.time>15000){toast(ObdClient.status);return;}String[] labels={"Drehzahl","ECU-Geschwindigkeit","Kühlwasser","Motorlast","Ansaugluft","Drosselklappe","Tankfüllstand","Steuergerätespannung","Kraftstoffrate"};String[] units={" U/min"," km/h"," °C"," %"," °C"," %"," %"," V"," l/h"};int[] ids={0x0C,0x0D,0x05,0x04,0x0F,0x11,0x2F,0x42,0x5E};StringBuilder b=new StringBuilder();for(int i=0;i<ids.length;i++)b.append(labels[i]).append(": ").append(obdValue(o,ids[i],units[i],1)).append("\n");new AlertDialog.Builder(this).setTitle("OBD-Momentaufnahme").setMessage(b.toString()).setPositiveButton("Schließen",null).show();}
    private String obdValue(ObdClient.Snapshot o,int p,String unit,int dec){double v=o.get(p);return Double.isFinite(v)?fmt(v,dec)+unit:"–";}
    private void obdSetup(){if(fresh()&&!stopped())return;if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},14);return;}try{android.bluetooth.BluetoothManager manager=(android.bluetooth.BluetoothManager)getSystemService(BLUETOOTH_SERVICE);android.bluetooth.BluetoothAdapter a=manager.getAdapter();if(a==null||!a.isEnabled()){toast("Bluetooth in Android aktivieren");return;}java.util.ArrayList<android.bluetooth.BluetoothDevice> devices=new java.util.ArrayList<>(a.getBondedDevices());String[] names=new String[devices.size()+1];names[0]="OBD deaktivieren";for(int i=0;i<devices.size();i++)names[i+1]=devices.get(i).getName()+" / "+devices.get(i).getAddress();new AlertDialog.Builder(this).setTitle("Gekoppelter Bluetooth-Classic OBD-Adapter").setItems(names,(d,i)->{store.set("obd_mac",i==0?"":devices.get(i-1).getAddress());if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)startGPS();}).setNeutralButton("Bluetooth-Einstellungen",(d,w)->startActivity(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))).setNegativeButton("Abbrechen",null).show();}catch(Exception e){toast("Bluetooth nicht verfügbar");}}
    private void integrations(){if(fresh()&&!stopped())return;new AlertDialog.Builder(this).setTitle("HomeLAB – manuelle API-Aktionen").setItems(new String[]{"Paperless Tankbeleg konfigurieren", "Dawarich: GPS-Punkte übertragen"},(d,i)->{if(i==0)tankBook.setup();else apiForm(true);}).show();}
    private void apiForm(boolean daw){LinearLayout l=form();EditText url=field(l,"HTTPS Serveradresse",store.get("dawarich_url",""),false),token=field(l,"API-Key (nur für diese Aktion)","",false);token.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);l.addView(label("Nur aktivieren, wenn das VW-Handy NICHT dieselben Fahrten sendet. Max. 100 Punkte je Aufruf.",14,TEXT));new AlertDialog.Builder(this).setTitle("Dawarich – manuell senden").setView(scroll(l)).setNegativeButton("Abbrechen",null).setPositiveButton("100 Punkte senden",(d,w)->{if(fresh()&&!stopped())return;String u=url.getText().toString(),t=token.getText().toString();if(t.trim().isEmpty()){toast("API-Key fehlt");return;}if(!syncing.compareAndSet(false,true)){toast("Übertragung läuft bereits");return;}try{HomeLabApi.base(u);}catch(Exception e){syncing.set(false);toast("Gültige HTTPS-Adresse ohne API-Key eingeben");return;}store.set("dawarich_url",u);new Thread(()->{try{int sent=0;try(Store db=new Store(this)){JSONArray a=db.pending();for(int i=0;i<a.length();i++){JSONObject p=a.getJSONObject(i);HomeLabApi.sendPoint(u,t,p);db.synced(p.getLong("id"));sent++;}}final int n=sent;runOnUiThread(()->toast(n+" Punkte übertragen"));}catch(Exception e){runOnUiThread(()->toast("API-Aktion fehlgeschlagen; nicht bestätigte Punkte bleiben lokal"));}finally{syncing.set(false);}}).start();}).show();}
    private void stats(){if(!safe())return;double liters=store.sum("SELECT COALESCE(SUM(liters),0) FROM fuel"),cost=store.sum("SELECT COALESCE(SUM(total),0) FROM fuel");String text="GPS-Strecke: "+fmt(store.totalKm(),1)+" km\nTankmenge: "+fmt(liters,2)+" l\nTankkosten: "+fmt(cost,2)+" €\nTankvorgänge: "+fmt(store.sum("SELECT COUNT(*) FROM fuel"),0);JSONArray a=store.query("SELECT * FROM fuel WHERE odo IS NOT NULL ORDER BY time,id");double start=-1,used=0,dist=0,volume=0;for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);double od=j.optDouble("odo");boolean full=j.optInt("full")==1;if(start>=0){used+=j.optDouble("liters");if(full){if(od>start){dist+=od-start;volume+=used;}start=od;used=0;}}else if(full){start=od;used=0;}}if(dist>0)text+="\nØ Volltank-Verbrauch: "+fmt(volume*100/dist,2)+" l/100 km";new AlertDialog.Builder(this).setTitle("Fahrzeugstatistik").setMessage(text).setPositiveButton("Schließen",null).show();}
    private void editShortcuts(){if(!fuelAllowed())return;java.util.List<String> draft=new ArrayList<>(shortcuts.visible());LinearLayout l=form();Runnable[] render=new Runnable[1];render[0]=()->{l.removeAllViews();l.addView(label("Reihenfolge der sichtbaren Cockpit-Buttons",15,TEXT));for(int i=0;i<draft.size();i++){final int index=i;LinearLayout row=box(false);add(row,label(draft.get(i),15,TEXT),0,44,1);add(row,btn("↑",()->{if(index>0){Collections.swap(draft,index,index-1);render[0].run();}}),52,44,0);add(row,btn("↓",()->{if(index+1<draft.size()){Collections.swap(draft,index,index+1);render[0].run();}}),52,44,0);add(row,btn("×",()->{draft.remove(index);render[0].run();}),52,44,0);l.addView(row);}for(String name:CockpitActions.DEFAULT)if(!draft.contains(name))l.addView(btn("+ "+name,()->{draft.add(name);render[0].run();}));};render[0].run();new AlertDialog.Builder(this).setTitle("Cockpit modular anpassen").setView(scroll(l)).setNegativeButton("Abbrechen",null).setNeutralButton("Standard",(d,w)->{if(fuelAllowed()){shortcuts.save(Arrays.asList(CockpitActions.DEFAULT));build();}}).setPositiveButton("Speichern",(d,w)->{if(fuelAllowed()){shortcuts.save(draft);build();}}).show();}
    private void setup(){if(fresh()&&!stopped()){toast("Setup nur im Stand");return;}LinearLayout l=form();EditText km=field(l,"Echter Kilometerstand",store.calibrated()?String.format(Locale.US,"%.1f",store.odo()):"",true);l.addView(btn("Kilometerstand kalibrieren",()->{try{if(fresh()&&!stopped()){toast("Nur im Stand");return;}double k=number(km);if(k<0||k>3000000)throw new NumberFormatException();store.calibrate(k);toast("Kalibriert");}catch(Exception e){toast("Ungültiger Kilometerstand");}}));l.addView(btn("GPS starten",()->{if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)startGPS();else requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},11);}));l.addView(btn("Cockpit-Buttons anpassen",this::editShortcuts));l.addView(btn("Tankbuch öffnen",this::fuel));l.addView(btn("OBD-II Adapter auswählen",this::obdSetup));l.addView(btn("OBD Livewerte",this::obdDetails));l.addView(btn("Fahrzeugstatistik",this::stats));l.addView(btn("HomeLAB / Paperless / Dawarich",this::integrations));if(Build.VERSION.SDK_INT>=33)l.addView(btn("Benachrichtigungen erlauben",()->requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},13)));l.addView(btn("GPS stoppen",()->stopService(new Intent(this,DriveService.class))));l.addView(btn("Kiosk / App anheften oder lösen",this::toggleScreenPinning));l.addView(btn("Vollbild umschalten",()->{kiosk=!kiosk;store.set("immersive",Boolean.toString(kiosk));immersive();}));l.addView(btn("Daten als JSON exportieren",()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"morli-drive-export.json");startActivityForResult(i,12);}));new AlertDialog.Builder(this).setTitle("Setup – v0.5").setView(scroll(l)).setPositiveButton("Schließen",null).show();}
    @Override protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r==12&&c==RESULT_OK&&d!=null&&d.getData()!=null){try(OutputStream out=getContentResolver().openOutputStream(d.getData())){out.write(store.export().toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));toast("Export gespeichert");}catch(Exception e){toast("Export fehlgeschlagen");}}}
}
