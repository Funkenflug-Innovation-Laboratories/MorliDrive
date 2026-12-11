package at.mlautner.morlidrive;
import android.app.*;import android.content.*;import android.location.*;import android.os.*;import java.util.*;

public final class DriveService extends Service implements LocationListener {
    public static volatile TripEngine.Fix latest; public static volatile boolean driving; public static volatile double tripMeters; public static volatile long tripStarted; public static volatile String status="GPS wartet";
    private ObdClient obd;private String obdMac="";private Store store;private LocationManager lm;private final TripEngine engine=new TripEngine();private long trip=-1;private final ArrayList<TripEngine.Fix> pre=new ArrayList<>();private Handler handler;private long lastValid=-1;
    private final Runnable watchdog=new Runnable(){public void run(){if(lastValid>=0&&SystemClock.elapsedRealtime()-lastValid>30000)status="GPS-Signal fehlt";handler.postDelayed(this,5000);}};
    @Override public void onCreate(){super.onCreate();store=new Store(this);store.recover();latest=null;driving=false;tripMeters=0;handler=new Handler(Looper.getMainLooper());handler.post(watchdog);}
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent!=null&&"stop".equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
        NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("drive","GPS-Fahrtenbuch",NotificationManager.IMPORTANCE_LOW));
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,DriveService.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
        Notification notification=new Notification.Builder(this,"drive").setSmallIcon(android.R.drawable.ic_menu_mylocation).setContentTitle("Morli Drive – GPS aktiv").setContentText("Automatische Fahrterkennung läuft").setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(null,"GPS stoppen",stop).build()).build();
        String mac=store.get("obd_mac",""); boolean bt=android.os.Build.VERSION.SDK_INT<31||checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)==android.content.pm.PackageManager.PERMISSION_GRANTED;
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                int type = android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION;
                if (bt && !mac.isEmpty()) {
                    type |= android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE;
                }
                startForeground(12, notification, type);
            } else {
                startForeground(12, notification);
            }
        } catch (SecurityException unavailablePermission) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if(!bt||!mac.equals(obdMac)){if(obd!=null)obd.close();obd=null;obdMac="";}
        if(bt&&!mac.isEmpty()&&obd==null){obd=new ObdClient(this,mac);obdMac=mac;}
        if(lm==null){try{lm=getSystemService(LocationManager.class);lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,this,Looper.getMainLooper());}catch(Exception e){status="GPS nicht verfügbar / Berechtigung fehlt";stopSelf();return START_NOT_STICKY;}}
        return START_NOT_STICKY;
    }
    @Override public void onLocationChanged(Location l){
        long mono=l.getElapsedRealtimeNanos()/1000000; if(SystemClock.elapsedRealtime()-mono>15000)return;
        double speed=l.hasSpeed()?l.getSpeed()*3.6:Double.NaN;
        TripEngine.Fix f=new TripEngine.Fix(mono,l.getTime(),l.getLatitude(),l.getLongitude(),speed,l.hasAccuracy()?l.getAccuracy():999);
        if(!f.valid()){status="GPS ungenau / Geschwindigkeit fehlt";return;}
        if(latest!=null&&mono<=latest.mono)return;
        latest=f;lastValid=SystemClock.elapsedRealtime();status="GPS ±"+Math.round(f.accuracy)+" m";
        boolean was=engine.active;TripEngine.Event e=engine.accept(f);
        if(!was){if(engine.candidate<0)pre.clear();else{if(!pre.isEmpty()&&pre.get(pre.size()-1).mono<engine.candidate)pre.clear();pre.add(f);}}
        if(e==TripEngine.Event.START){trip=store.start(engine.candidateFirst.wall);tripStarted=engine.candidateFirst.wall;for(TripEngine.Fix p:pre)store.point(trip,p,engine.distanceM);pre.clear();}
        else if(was&&trip>=0){store.point(trip,f,engine.distanceM);if(e==TripEngine.Event.STOP){store.end(trip,f.wall);trip=-1;}}
        driving=engine.active;tripMeters=engine.active?engine.distanceM:0;
    }
    @Override public void onProviderDisabled(String provider){status="GPS deaktiviert";}
    @Override public void onProviderEnabled(String provider){status="GPS wartet";}
    @Override public void onStatusChanged(String provider,int s,Bundle b){}
    @Override public void onDestroy(){if(obd!=null)obd.close();if(lm!=null)lm.removeUpdates(this);if(trip>=0)store.end(trip,latest!=null?latest.wall:System.currentTimeMillis());handler.removeCallbacksAndMessages(null);store.close();driving=false;latest=null;status="GPS aus";super.onDestroy();}
    @Override public IBinder onBind(Intent i){return null;}
}
