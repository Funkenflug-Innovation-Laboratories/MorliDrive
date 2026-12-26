package at.mlautner.morlidrive;
import android.bluetooth.*;import android.content.*;import android.os.*;import java.io.*;import java.util.*;import java.util.concurrent.*;
/** Bluetooth Classic SPP; only paired adapters and fixed read-only commands. */
final class ObdClient implements AutoCloseable {
    static volatile String identity="";
    volatile boolean recordExtra;
    static volatile long exploreUntil,scanUntil,scannedAt;
    static volatile String diagnostic="";
    static volatile String status="OBD aus"; static volatile Snapshot latest; static volatile Set<Integer> supported=null; static volatile Set<Integer> requested=Collections.emptySet();
    static final class Snapshot {final String adapter;final long time;final Map<Integer,Double> values;final Map<Integer,Long> times;Snapshot(Map<Integer,Double> v,Map<Integer,Long> t){this(v,t,"");}Snapshot(Map<Integer,Double> v,Map<Integer,Long> t,String mac){adapter=mac;time=SystemClock.elapsedRealtime();values=Collections.unmodifiableMap(new HashMap<>(v));times=Collections.unmodifiableMap(new HashMap<>(t));}
        boolean stopped(){
            Long at=times.get(0x0D);
            return at!=null && SystemClock.elapsedRealtime()-at<=3000 && get(0x0D)==0;
        }
        double get(int p){Long at=times.get(p);return at==null||SystemClock.elapsedRealtime()-at>15000?Double.NaN:values.getOrDefault(p,Double.NaN);}}
    static String tankLabel(Snapshot data){
        double value=data==null?Double.NaN:data.get(0x2F);
        if(Double.isFinite(value))return Garage.fmt("%.0f %%",value);
        return data==null?"OBD offline":"Kein Messwert";
    }
    static boolean pollPid(int pid,Set<Integer> reported,boolean probed){
        return ObdCodec.find(pid)!=null && (reported==null || reported.contains(pid) ||
                pid==0x2F && !probed);
    }
    private final Context ctx;private final String mac;private volatile boolean closed;private volatile BluetoothSocket socket;private final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor();private final Thread thread;
    private final java.util.function.BiConsumer<Long,Double> speedListener;
    ObdClient(Context c,String m,java.util.function.BiConsumer<Long,Double> listener){speedListener=listener;ctx=c.getApplicationContext();mac=m;thread=new Thread(this::run,"OBD-SPP");thread.start();}
    private static volatile long manualUntil;
    static void testForFiveMinutes(){ manualUntil=SystemClock.elapsedRealtime()+300000L; }
    private boolean vinFailed, plugged, fuelProbeTimedOut;
    private long nextBatteryCheck;
    private boolean powered(){if(DriveService.driving && DriveService.latest!=null && SystemClock.elapsedRealtime()-DriveService.latest.mono<15000)return true;if(SystemClock.elapsedRealtime()<manualUntil)return true;long now=SystemClock.elapsedRealtime();if(now<nextBatteryCheck)return plugged;Intent i=ctx.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));plugged=i!=null&&i.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0;nextBatteryCheck=now+3000;return plugged;}
    private void run(){int failures=0;while(!closed){String failure="OBD: Bluetooth prüfen";try{if (Build.VERSION.SDK_INT >= 31 && ctx.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            status = "OBD: Bluetooth-Berechtigung fehlt";
            break;
        }
        if(!powered()){status="OBD: Ladekabel oder 5-Minuten-Test";latest=null;Thread.sleep(3000);continue;}BluetoothManager manager=(BluetoothManager)ctx.getSystemService(Context.BLUETOOTH_SERVICE);BluetoothAdapter a=manager.getAdapter();if(a==null||!a.isEnabled()){failure="OBD: Bluetooth aus";throw new IOException(failure);}BluetoothDevice d=a.getRemoteDevice(mac);if(d.getBondState()!=BluetoothDevice.BOND_BONDED){failure="OBD: Adapter nicht gekoppelt";throw new IOException(failure);}
        if(d.getType()==BluetoothDevice.DEVICE_TYPE_LE){status="OBD: Nur BLE, Classic erforderlich";break;}
        failure="OBD: Bluetooth Classic (SPP) fehlgeschlagen";
        status="OBD: Bluetooth verbindet …";BluetoothSocket s=d.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"));socket=s;if(closed){s.close();break;}ScheduledFuture<?> deadline=timer.schedule(()->quietClose(s),12,TimeUnit.SECONDS);try{s.connect();}finally{deadline.cancel(false);}
        status="Bluetooth verbunden – prüfe ELM327";
        failure="OBD: ELM327 antwortet nicht";
        InputStream in=s.getInputStream();OutputStream out=s.getOutputStream();for(String cmd:new String[]{"ATZ","ATE0","ATL0","ATS0","ATH0","ATSP0"})exchange(s,in,out,cmd,12000);
        status="Adapter antwortet – prüfe Fahrzeug";
        failure="OBD: Fahrzeugabfrage fehlgeschlagen";
        if(!vinFailed && !DriveService.driving && ctx.getSharedPreferences("obd99",0).getBoolean("read_vin",false)){
                // A timeout must not block normal sensor polling on reconnect.
                vinFailed=true;
                String detectedVin=Telemetry.vin(exchange(s,in,out,"0902",6000));
                vinFailed=false;
                if(!closed)identity=Telemetry.fingerprint(detectedVin);
            }
            Set<Integer> detected=new HashSet<>();for(int base=0;base<=0xA0&&!closed&&powered();base+=32){Set<Integer> page=ObdCodec.supported(exchange(s,in,out,String.format(Locale.US,"01%02X",base),base==0?18000:6000),base);detected.addAll(page);if(!page.contains(base+32))break;}supported=detected.isEmpty()?null:Collections.unmodifiableSet(detected);Map<Integer,Double> values=new HashMap<>();Map<Integer,Long> times=new HashMap<>();int noData=0, cursor=0;boolean fuelProbed=false;while(!closed&&powered()){
            if(scanUntil>SystemClock.elapsedRealtime()){
                scanUntil=0;
                diagnostic=Faults.decode(exchange(s,in,out,"03",8000));
                scannedAt=SystemClock.elapsedRealtime();
            }
            Set<Integer> poll=new LinkedHashSet<>(Arrays.asList(0x0D,0x0C,0x05,0x42,0x2F,0x04,0x0F,0x11,0x5E));if(supported!=null && supported.contains(0x5C))poll.add(0x5C);if(supported!=null && supported.contains(0xA6))poll.add(0xA6);
            poll.addAll(requested);
            if(recordExtra || SystemClock.elapsedRealtime()<exploreUntil)cursor=LiveData.extend(poll,supported,cursor);
            boolean got=false;
            for(int p:poll){
                if(closed||!powered())break;
                if(!pollPid(p,supported,fuelProbed || fuelProbeTimedOut))continue;
                // Some ECUs omit 2F in the capability bitmap. Probe once per connection.
                if(p==0x2F){
                    fuelProbed=true;
                    // If the adapter hangs on this optional request, skip it on reconnect.
                    fuelProbeTimedOut=supported!=null && !supported.contains(p);
                }
                String response=exchange(s,in,out,String.format(Locale.US,"01%02X",p),6000);
                if(closed)break;
                if(p==0x2F)fuelProbeTimedOut=false;
                double v=ObdCodec.decode(response,p);
                if(Double.isFinite(v)){
                    if(p==0x2F && supported!=null && !supported.contains(p)){
                        Set<Integer> corrected=new HashSet<>(supported);
                        corrected.add(p);
                        supported=Collections.unmodifiableSet(corrected);
                    }
                    values.put(p,v);
                    times.put(p,SystemClock.elapsedRealtime());
                    got=true;failures=0;
                    latest=new Snapshot(values,times,mac);
                    status="OBD verbunden";
                    if(p==0x0D)speedListener.accept(times.get(p),v);
                }else{
                    values.remove(p);times.remove(p);
                    latest=new Snapshot(values,times,mac);
                }
            }
            if(!got){status="OBD: keine ECU-Daten";if(++noData>=2)break;}else noData=0;Thread.sleep(500);}}catch(SecurityException denied){if (!closed) status = "OBD: Bluetooth-Berechtigung fehlt"; break;}catch(Exception e){if(!closed)status=failure;}finally{quietClose(socket);socket=null;if(!closed){identity="";latest=null;supported=null;}}if(!closed)try{int delay=retrySeconds(failures++);status+=" · Neuer Versuch in "+delay+" s";Thread.sleep(delay*1000L);}catch(InterruptedException ignored){}}}
    private String exchange(BluetoothSocket s,InputStream in,OutputStream out,String cmd,int ms)throws IOException{ScheduledFuture<?> deadline=timer.schedule(()->quietClose(s),ms,TimeUnit.MILLISECONDS);try{out.write((cmd+"\r").getBytes(java.nio.charset.StandardCharsets.US_ASCII));out.flush();StringBuilder b=new StringBuilder();while(b.length()<8192){int c=in.read();if(c<0)throw new EOFException();if(c=='>')return b.toString();b.append((char)c);}throw new IOException("Antwort zu lang");}finally{deadline.cancel(false);}}
    private static void quietClose(BluetoothSocket s){if(s!=null)try{s.close();}catch(IOException ignored){}}
    static int retrySeconds(int failures){return 2<<Math.min(3,failures);}
    boolean isRunning(){return !closed && thread.isAlive();}
    public void close(){closed=true;identity="";scanUntil=0;quietClose(socket);thread.interrupt();timer.shutdownNow();latest=null;supported=null;status="OBD aus";}
}
