package at.mlautner.morlidrive;

import android.Manifest;
import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

public final class SmokeInstrumentation extends Instrumentation {
    private static final String RECEIPT_ID = "9910001";
    private String phase;

    @Override public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        phase = arguments.getString("phase", "");
        start();
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            if ("comfort".equals(phase)) {
                jcifs.CIFSContext client=NasJob.client("test","local");
                if(!client.getConfig().isSigningEnforced())throw new AssertionError("SMB signing");
                client.close();
                result.putString("morlidrive","PASS comfort");
                finish(Activity.RESULT_OK,result);
                return;
            }
            if ("obd".equals(phase)) {
                result.putString("morlidrive", testAdapter());
                finish(Activity.RESULT_OK, result);
                return;
            }
            runChecks();
            result.putString("morlidrive", "PASS " + phase);
            finish(Activity.RESULT_OK, result);
        } catch (Exception | AssertionError failure) {
            result.putString("morlidrive", "FAIL " + failure);
            finish(Activity.RESULT_CANCELED, result);
        }
    }

    private String testAdapter() throws Exception {
        Context context=getTargetContext();
        require("at.mlautner.morlidrive.recovered".equals(context.getPackageName()), "Lab only");
        Activity screen=startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        if(Build.VERSION.SDK_INT>=31 && context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){
            runOnMainSync(()->screen.requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},91));
            for(int i=0;i<240 && context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED;i++)Thread.sleep(500);
            require(context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED,"Bluetooth permission missing");
        }
        android.bluetooth.BluetoothAdapter a=context.getSystemService(android.bluetooth.BluetoothManager.class).getAdapter();
        String mac=null;
        for(android.bluetooth.BluetoothDevice device:a.getBondedDevices()){
            if("Android-Vlink".equalsIgnoreCase(device.getName())){
                require(mac==null,"multiple adapters");
                mac=device.getAddress();
            }
        }
        require(mac!=null,"Android-Vlink missing");
        ObdClient.testForFiveMinutes();
        String last="";
        long start=android.os.SystemClock.elapsedRealtime();
        try(java.io.PrintWriter log=new java.io.PrintWriter(context.openFileOutput("obd-test.txt",Context.MODE_PRIVATE),true);
            ObdClient client=new ObdClient(context,mac,(at,speed)->{})){
            long first=0;
            for(int i=0;i<480;i++){
                long now=android.os.SystemClock.elapsedRealtime();
                ObdClient.Snapshot snap=ObdClient.latest;
                String line=ObdClient.status;
                if(snap!=null && !snap.values.isEmpty()){
                    if(first==0)first=now;
                    line+=" RPM="+snap.get(12)+" km/h="+snap.get(13)+" coolant="+snap.get(5)+" volts="+snap.get(66)+" PIDs="+snap.values.size();
                }
                if(!line.equals(last)){log.println((now-start)/1000+"s "+line);last=line;}
                if(first!=0 && now-first>=15000 && snap!=null && Double.isFinite(snap.get(12)) && snap.get(12)>0)return last;
                Thread.sleep(250);
            }
            return "Ende: "+last;
        }
    }

    private void runChecks() {
        Context context = getTargetContext();
        if ("assign-vlink".equals(phase)) {
            require("at.mlautner.morlidrive.recovered".equals(context.getPackageName()), "Lab only");
            require(Build.VERSION.SDK_INT<31 || context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                    ==PackageManager.PERMISSION_GRANTED,"Nearby permission missing");
            android.bluetooth.BluetoothAdapter a=context.getSystemService(android.bluetooth.BluetoothManager.class).getAdapter();
            String addr=null;
            for(android.bluetooth.BluetoothDevice d:a.getBondedDevices()){
                if("Android-Vlink".equalsIgnoreCase(d.getName()) && d.getType()!=android.bluetooth.BluetoothDevice.DEVICE_TYPE_LE){
                    require(addr==null,"multiple adapters");
                    addr=d.getAddress();
                }
            }
            require(addr!=null,"No paired Android-Vlink");
            try(Store store=new Store(context)){
                require(store.obdMac().isEmpty(),"Existing adapter left unchanged");
                store.setObdMac(addr);
                require(addr.equals(store.obdMac()),"Adapter not saved");
            }
            return;
        }
        if (phase.startsWith("key-")) {
            require("at.mlautner.morlidrive.recovered".equals(context.getPackageName()), "Lab only");
            try {
                for (String service : new String[]{"paperless","dawarich"}) {
                    String server = "https://" + service + ".invalid";
                    ApiCredentials api = new ApiCredentials(context, "test_" + service);
                    if ("key-write".equals(phase)) api.save(server, "dummy-" + service);
                    require(("dummy-" + service).equals(api.load(server)), "Token not retained");
                    boolean blocked = false;
                    try { api.load("https://other.invalid"); } catch (Exception expected) { blocked = true; }
                    require(blocked, "Server binding missing");
                    if ("key-read".equals(phase)) api.clear();
                }
            } catch (Exception e) { throw new AssertionError(e); }
            return;
        }
        if ("navi".equals(phase)) {
            Activity nav = startActivitySync(new Intent(context, NavigationActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            waitForIdleSync();
            require(visibleText(nav, "Karten"), "No map switch");
            AtomicBoolean centered=new AtomicBoolean();
            runOnMainSync(()->{
                TripEngine.Fix previous=DriveService.latest;
                try {
                    View root=nav.getWindow().getDecorView();
                    View button=root.findViewWithTag("gps-center");
                    org.mapsforge.map.android.view.MapView map=root.findViewWithTag("offline-map");
                    map.setCenter(new org.mapsforge.core.model.LatLong(48.2,16.3));
                    DriveService.latest=new TripEngine.Fix(android.os.SystemClock.elapsedRealtime(),
                        System.currentTimeMillis(),47.07,15.43,0,5);
                    button.performClick();
                    org.mapsforge.core.model.LatLong pos=map.getModel().mapViewPosition.getCenter();
                    centered.set(button.isSelected() && Math.abs(pos.latitude-47.07)<.0001 && Math.abs(pos.longitude-15.43)<.0001);
                } finally {DriveService.latest=previous;}
            });
            require(centered.get(),"Recenter failed");
            try {
                MapPacks packs=new MapPacks(context);
                require(packs.files(".map").length>0,"No offline map");
                LocalRoute route=LocalRoute.route(packs.root,47.0717,15.4312,47.0463,15.4507);
                require(route.turns.size()>2 && route.meters[route.lat.length-1]>3000,"Graz route missing");
                require(!packs.search("Graz").isEmpty(),"POI lookup failed");
            } catch(Exception e){throw new AssertionError(e);}
            runOnMainSync(nav::finish);
            return;
        }
        boolean denied = "denied".equals(phase);
        boolean location = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        require(location != denied, "Unexpected precise location permission");
        if (Build.VERSION.SDK_INT >= 31) {
            boolean bluetooth = context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                    == PackageManager.PERMISSION_GRANTED;
            require(bluetooth != denied, "Unexpected Bluetooth permission");
        }

        Activity activity = startActivitySync(new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        if (denied) {
            setText(activity, "z. B. Golf", "Testfahrzeug");
            setText(activity, "z. B. VO 123 AB", "vo 123 ab");
            click(activity, "Profil speichern und starten");
            try (Store db = new Store(context)) {
                require("Testfahrzeug".equals(db.get("vehicle_name", "")), "Vehicle name not saved");
                require("VO 123 AB".equals(db.get("vehicle_plate", "")), "Plate not saved");
            }
            return;
        }

        boolean portrait = "portrait".equals(phase);
        require(portrait || "landscape".equals(phase), "Unknown test phase");
        waitForIdleSync();
        int orientation = activity.getResources().getConfiguration().orientation;
        int expected = portrait ? Configuration.ORIENTATION_PORTRAIT : Configuration.ORIENTATION_LANDSCAPE;
        require(orientation == expected, "Unexpected orientation " + orientation);
        require(visibleText(activity, "Testfahrzeug · VO 123 AB"), "Vehicle profile missing after restart");
        click(activity, "Einstellungen");
        click(activity, "Verbindungen");
        click(activity, "Dawarich");
        require(visibleText(activity, "API-Schlüssel"), "Dawarich settings missing");
        String dawUrl = "https://dawarich.example.invalid";
        if (portrait) {
            setText(activity, "https://dawarich.example.at", dawUrl);
            setText(activity, "Noch kein Schlüssel gespeichert", "instrumentation-only");
            click(activity, "Dawarich speichern");
        }
        try (Store db = new Store(context)) {
            require(dawUrl.equals(db.get("dawarich_url", "")), "Dawarich URL missing");
            try {
                ApiCredentials stored = new ApiCredentials(context, "dawarich");
                require("instrumentation-only".equals(stored.load(dawUrl)), "Encrypted Dawarich key missing");
            } catch (Exception e) {
                throw new AssertionError("Could not read the encrypted test key", e);
            }
        }
        click(activity, "Tanken");
        if (visibleText(activity, "Ich bin im Stand")) click(activity, "Ich bin im Stand");
        click(activity, "Paperless-Belege öffnen");
        require(visibleText(activity, "Offene Belege"), "Paperless inbox missing");
        click(activity, "Paperless-Einstellungen");
        require(visibleText(activity, "API-Token"), "Paperless settings missing");
        click(activity, "Fahren");
        require(visibleText(activity, "Navi"), "Driving page missing");

        try (Store db = new Store(context)) {
            require(db.getReadableDatabase().getVersion() == 1, "Unexpected schema version");
            if (portrait) {
                require(db.fuel(1733904000000L, 12345, 28.5, 1.6, 45.6, "Test", true, RECEIPT_ID),
                        "Could not write receipt while offline");
                require(!db.fuel(1733904000000L, 12345, 28.5, 1.6, 45.6, "Test", true, RECEIPT_ID),
                        "Duplicate receipt accepted");
            } else {
                require(db.sum("SELECT COUNT(*) FROM fuel WHERE paperless=? AND liters=?",
                        RECEIPT_ID, "28.5") == 1, "Receipt missing after process restart and reinstall");
            }
        }
    }

    private void click(Activity activity, String text) {
        AtomicBoolean clicked = new AtomicBoolean();
        runOnMainSync(() -> {
            View button = find(activity.getWindow().getDecorView(), v -> v instanceof Button
                    && text.contentEquals(((Button) v).getText()));
            if (button != null) clicked.set(button.performClick());
        });
        require(clicked.get(), "Button missing or inactive: " + text);
        waitForIdleSync();
    }

    private void setText(Activity activity, String hint, String text) {
        AtomicBoolean changed = new AtomicBoolean();
        runOnMainSync(() -> {
            View field = find(activity.getWindow().getDecorView(), v -> v instanceof EditText
                    && hint.contentEquals(((EditText) v).getHint()));
            if (field != null) {
                ((EditText) field).setText(text);
                changed.set(true);
            }
        });
        require(changed.get(), "Field missing: " + hint);
    }

    private boolean visibleText(Activity activity, String text) {
        AtomicReference<View> result = new AtomicReference<>();
        runOnMainSync(() -> result.set(find(activity.getWindow().getDecorView(), v -> v instanceof TextView
                && text.contentEquals(((TextView) v).getText()))));
        return result.get() != null;
    }

    private static View find(View view, Predicate<View> match) {
        if (!view.isShown()) return null;
        if (match.test(view)) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View result = find(group.getChildAt(i), match);
                if (result != null) return result;
            }
        }
        return null;
    }

    private static void require(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }
}
