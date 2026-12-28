package at.mlautner.morlidrive;

/* JADX INFO: loaded from: classes.dex */
public final class DriveService extends android.app.Service implements android.location.LocationListener {
    static final TripTrail trail=new TripTrail();
    private final MapMode.Course course = new MapMode.Course();
    static volatile double heading = Double.NaN;
    public static volatile boolean driving = false;
    static volatile TripEngine.Fix lastMeasurement;
    public static volatile TripEngine.Fix latest = null;
    public static volatile boolean running = false;
    public static volatile String status = "GPS wartet";
    public static volatile double tripMeters;
    public static volatile long tripStarted;
    private android.os.Handler handler;
    private android.location.LocationManager lm;
    private ObdClient obd;
    private long observedVehicle;
    private String checkedVin="";
    private Store store;
    private String obdMac = "";
    private TripEngine engine = new TripEngine();
    private long trip = -1;
    private final java.util.ArrayList<TripEngine.Fix> pre = new java.util.ArrayList<>();
    private long lastValid = -1, nextUpload;
    static final SensorHistory history=new SensorHistory();
    private final Runnable collect=new Runnable(){
        @Override public void run(){
            long now=android.os.SystemClock.elapsedRealtime();
            ensureVehicle();
            Navigator.tick(DriveService.this,latest);
            SpeedLimits.request(DriveService.this,latest,now);
            long vehicle=store.activeVehicle();
            if(obd!=null)obd.recordExtra="1".equals(store.get("record_extra","1"));
            ObdClient.Snapshot data=ObdClient.latest;
            if(data!=null && !data.adapter.equals(store.obdMac()))data=null;
            if(Edition.OBD)history.collect(vehicle,now,data,latest,tripMeters);
            handler.postDelayed(this,1000-now%1000);
        }
    };
    private final Runnable watchdog = new Runnable() { // from class: DriveService.1
        @Override // Runnable
        public void run() {
            if (DriveService.this.lastValid >= 0 && android.os.SystemClock.elapsedRealtime() - DriveService.this.lastValid > 30000) {
                DriveService.status = "GPS-Signal fehlt";
            }
            DriveService.this.handler.postDelayed(this, 5000L);
        }
    };

    @Override // android.app.Service
    public android.os.IBinder onBind(android.content.Intent intent) {
        return null;
    }

    @Override // android.location.LocationListener
    public void onStatusChanged(String str, int i, android.os.Bundle bundle) {
    }

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        Store store = new Store(this);
        this.store = store;
        trail.clear();
        trip=store.resumeRecent(engine,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime());
        SyncJob.schedule(this,store);
        this.observedVehicle = this.store.activeVehicle();
        heading = Double.NaN;
        lastMeasurement = null;
        latest = null;
        driving = engine.active;
        tripMeters = engine.distanceM;
        tripStarted = driving?(long)store.sum("SELECT started FROM trips WHERE id=?",Long.toString(trip)):0;
        running = true;
        android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
        this.handler = handler;
        handler.post(this.watchdog);
        handler.post(collect);
    }

    @Override // android.app.Service
    public int onStartCommand(android.content.Intent intent, int i, int i2) {
        if (intent != null && "stop".equals(intent.getAction())) {
            Navigator.cancel(RouteOverlay.active);
            stopSelf();
            return START_NOT_STICKY;
        }
        ((android.app.NotificationManager) getSystemService(android.app.NotificationManager.class)).createNotificationChannel(new android.app.NotificationChannel("drive", "GPS-Fahrtenbuch", android.app.NotificationManager.IMPORTANCE_LOW));
        android.app.Notification notificationBuild = new android.app.Notification.Builder(this, "drive").setSmallIcon(android.R.drawable.ic_menu_mylocation).setContentTitle(Edition.TITLE+" – GPS aktiv").setContentText("Automatische Fahrterkennung läuft").setContentIntent(android.app.PendingIntent.getActivity(this, 0, new android.content.Intent(this, (Class<?>) MainActivity.class), android.app.PendingIntent.FLAG_IMMUTABLE | android.app.PendingIntent.FLAG_UPDATE_CURRENT)).setOngoing(true).addAction(new android.app.Notification.Action.Builder((android.graphics.drawable.Icon) null, "GPS stoppen", android.app.PendingIntent.getService(this, 1, new android.content.Intent(this, (Class<?>) DriveService.class).setAction("stop"), android.app.PendingIntent.FLAG_IMMUTABLE)).build()).build();
        String strObdMac = this.store.obdMac();
        boolean z = android.os.Build.VERSION.SDK_INT < 31 || checkSelfPermission("android.permission.BLUETOOTH_CONNECT") == android.content.pm.PackageManager.PERMISSION_GRANTED;
        try {
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                startForeground(12, notificationBuild, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION | (z && !strObdMac.isEmpty() ? android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE : 0));
            } else {
                startForeground(12, notificationBuild);
            }
            if (!z || !strObdMac.equals(this.obdMac) || (obd!=null && !obd.isRunning())) {
                ObdClient obdClient = this.obd;
                if (obdClient != null) {
                    obdClient.close();
                }
                this.obd = null;
                this.obdMac = "";
            }
            if (z && !strObdMac.isEmpty() && this.obd == null) {
                int generation=++obdGeneration;
                this.obd = new ObdClient(this, strObdMac,(at,speed)->handler.post(()->{
                    if(running && obd!=null && generation==obdGeneration && obdMac.equals(store.obdMac()))
                        onSpeed(at,speed);
                }));
                this.obdMac = strObdMac;
            }
            if (this.lm == null) {
                try {
                    android.location.LocationManager locationManager = (android.location.LocationManager) getSystemService(android.location.LocationManager.class);
                    this.lm = locationManager;
                    locationManager.requestLocationUpdates("gps", 1000L, 0.0f, this, android.os.Looper.getMainLooper());
                } catch (Exception unused) {
                    status = "GPS nicht verfügbar / Berechtigung fehlt";
                    stopSelf();
                }
            }
            return START_NOT_STICKY;
        } catch (SecurityException unused2) {
            stopSelf();
            return START_NOT_STICKY;
        }
    }

    private int obdGeneration;
    private void ensureVehicle(){
        long vehicle=store.activeVehicle();
        if(vehicle==observedVehicle)return;
        if(trip>=0)store.end(trip,Math.max(tripStarted,System.currentTimeMillis()));
        observedVehicle=vehicle;
        trip=-1;driving=false;tripMeters=0;
        engine=new TripEngine();
        pre.clear();trail.clear();history.clear();
    }
    void onSpeed(long at,double speed){
        long age=android.os.SystemClock.elapsedRealtime()-at;
        if(age<0 || age>3000)return;
        ensureVehicle();
        engine.navigating=RouteOverlay.active!=null;
        long wall=System.currentTimeMillis()-age;
        TripEngine.Event event=engine.obdSpeed(at,speed);
        if(event==TripEngine.Event.START){
            boolean buffered=engine.candidateFirst!=null && !pre.isEmpty();
            tripStarted=buffered?engine.candidateFirst.wall:wall;
            trip=buffered?store.startBuffered(pre,engine.distanceM):store.start(wall);
            trail.clear();
            if(buffered)for(TripEngine.Fix point:pre)trail.add(point);
            pre.clear();
            tripMeters=engine.distanceM;
            driving=true;
        }else if(event==TripEngine.Event.STOP && trip>=0){
            trail.clear();
            store.end(trip,wall);NasJob.schedule(this);
            Garage.commute(this,store,trip);
            SyncJob.schedule(this,store);
            trip=-1;
            tripMeters=0;
            driving=false;
        }
    }

    @Override // android.location.LocationListener
    public void onLocationChanged(android.location.Location location) {
        String vin=ObdClient.identity;
        if(!checkedVin.equals(vin) && !engine.active && location.hasSpeed() && location.getSpeed()<0.8f &&
                location.hasAccuracy() && location.getAccuracy()<=25 && android.os.SystemClock.elapsedRealtime()-location.getElapsedRealtimeNanos()/1000000<3000){
            checkedVin=vin;
            Telemetry.recognize(store,vin,obdMac);
        }
        ensureVehicle();
        engine.navigating=RouteOverlay.active!=null;
        long elapsedRealtimeNanos = location.getElapsedRealtimeNanos() / 1000000;
        if (android.os.SystemClock.elapsedRealtime() - elapsedRealtimeNanos > TripEngine.MAX_GAP_MS) {
            return;
        }
        TripEngine.Fix fix = new TripEngine.Fix(elapsedRealtimeNanos, location.getTime(), location.getLatitude(), location.getLongitude(), location.hasSpeed() ? ((double) location.getSpeed()) * 3.6d : Double.NaN, location.hasAccuracy() ? location.getAccuracy() : 999.0d);
        if(lastMeasurement==null || fix.mono>lastMeasurement.mono)lastMeasurement=fix;
        if (!fix.valid()) {
            status = "GPS ungenau / Geschwindigkeit fehlt";
            return;
        }
        if (latest == null || elapsedRealtimeNanos > latest.mono) {
            boolean reliable = location.hasBearing() &&
                    (!location.hasBearingAccuracy() || location.getBearingAccuracyDegrees()<=35);
            if(reliable && (!location.hasBearingAccuracy() || location.getBearingAccuracyDegrees()<=20))
                fix.measuredCourse=location.getBearing();
            heading = course.update(fix,reliable ? location.getBearing() : Double.NaN,heading);
            latest = fix;
            this.lastValid = android.os.SystemClock.elapsedRealtime();
            status = "GPS ±" + Math.round(fix.accuracy) + " m";
            boolean recording=Edition.OBD && (engine.navigating || engine.active || fix.kmh>=8) && Telemetry.enabled(store);
            if(recording)fix.sensors=Telemetry.sample(ObdClient.latest,fix.mono);
            boolean z = this.engine.active;
            ObdClient.Snapshot data=ObdClient.latest;
            boolean stopped=obd!=null && data!=null && data.stopped() && obdMac.equals(data.adapter) && obdMac.equals(store.obdMac());
            TripEngine.Event eventAccept = this.engine.accept(fix,stopped);
            if (!z) {
                if (this.engine.candidate < 0) {
                    this.pre.clear();
                } else {
                    if (!this.pre.isEmpty()) {
                        java.util.ArrayList<TripEngine.Fix> arrayList = this.pre;
                        if (arrayList.get(arrayList.size() - 1).mono < this.engine.candidate) {
                            this.pre.clear();
                        }
                    }
                    this.pre.add(fix);
                }
            }
            if (eventAccept == TripEngine.Event.START) {
                this.trip = store.startBuffered(pre,engine.distanceM);
                trail.clear();
                for(TripEngine.Fix point:pre)trail.add(point);
                tripStarted = engine.candidateFirst.wall;
                pre.clear();
            } else if (z) {
                long j = this.trip;
                if (j >= 0) {
                    this.store.point(j, fix, this.engine.distanceM);
                    if(engine.active)trail.add(fix);else trail.clear();
                    if (eventAccept == TripEngine.Event.STOP) {
                        this.store.end(this.trip, fix.wall);NasJob.schedule(this);Garage.commute(this,store,this.trip);SyncJob.schedule(this,store);
                        this.trip = -1L;
                    }
                }
            }
            driving = this.engine.active;
            Navigator.tick(this,fix);
            SpeedLimits.request(this,fix,lastValid);
            if(driving && fix.mono>=nextUpload){
                nextUpload=fix.mono+10000;
                SyncJob.schedule(this,store);
            }
            tripMeters = this.engine.active ? this.engine.distanceM : 0.0d;
        }
    }

    @Override // android.location.LocationListener
    public void onProviderDisabled(String str) {
        lastMeasurement=null;
        status = "GPS deaktiviert";
    }

    @Override // android.location.LocationListener
    public void onProviderEnabled(String str) {
        status = "GPS wartet";
    }

    @Override protected void dump(java.io.FileDescriptor fd, java.io.PrintWriter out, String[] args) {
        out.println("MorliDrive: gps="+running+" configured="+!store.obdMac().isEmpty()+" obdWorker="+(obd!=null && obd.isRunning())+" status="+ObdClient.status);
        if((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0){
            ObdClient.Snapshot data=ObdClient.latest;
            out.println("Voice: "+NavTools.voiceState+" limit="+SpeedLimits.current(latest,android.os.SystemClock.elapsedRealtime()));
            out.println("Drive: recording="+driving+" trail="+trail.size()+" gpsStopped="+
                    (latest!=null && android.os.SystemClock.elapsedRealtime()-latest.mono<5000 && latest.kmh<3));
            if(data!=null)out.println("OBD: pids="+ObdClient.supported+" active="+data.values.keySet()
                    +" speed="+SpeedDial.liveObd(data,android.os.SystemClock.elapsedRealtime())+" rpm="+data.get(12)
                    +" tank="+data.get(47)+" oil="+data.get(92)+" flow="+data.get(94)+" fuelType="+data.get(81)
                    +" history="+history.seconds(12));
        }
    }

    @Override // android.app.Service
    public void onDestroy() {
        obdGeneration++;
        ObdClient obdClient = this.obd;
        if (obdClient != null) {
            obdClient.close();
        }
        android.location.LocationManager locationManager = this.lm;
        if (locationManager != null) {
            locationManager.removeUpdates(this);
        }
        long j = this.trip;
        if (j >= 0) {
            this.store.end(j, Math.max(tripStarted,latest != null ? latest.wall : System.currentTimeMillis()));NasJob.schedule(this);SyncJob.schedule(this,store);
        }
        this.handler.removeCallbacksAndMessages(null);
        this.store.close();
        trail.clear();
        history.clear();
        running = false;
        driving = false;
        heading = Double.NaN;
        lastMeasurement = null;
        latest = null;
        status = "GPS aus";
        super.onDestroy();
    }
}
