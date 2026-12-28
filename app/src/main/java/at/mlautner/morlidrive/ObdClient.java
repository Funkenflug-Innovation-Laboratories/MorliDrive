package at.mlautner.morlidrive;
import android.bluetooth.*;import android.content.*;import android.os.*;import java.io.*;import java.util.*;import java.util.concurrent.*;
/** Bluetooth Classic SPP; only paired adapters and fixed read-only commands. */
final class ObdClient implements AutoCloseable {
    volatile boolean recordExtra;
    static volatile long exploreUntil,scanUntil,scannedAt;
    static volatile String diagnostic="";
    static volatile String status="OBD aus"; static volatile Snapshot latest; static volatile Set<Integer> supported=null; static volatile Set<Integer> requested=Collections.emptySet();
    static final class Snapshot {
        final String adapter;
        final long time;
        final Map<Integer,Double> values;
        final Map<Integer,Long> times;
        final Map<Integer,String> raw;
        Snapshot(Map<Integer,Double> v,Map<Integer,Long> t){this(v,t,"");}
        Snapshot(Map<Integer,Double> v,Map<Integer,Long> t,String mac){this(v,t,mac,Collections.emptyMap());}
        Snapshot(Map<Integer,Double> v,Map<Integer,Long> t,String mac,Map<Integer,String> hex){
            adapter=mac;
            time=SystemClock.elapsedRealtime();
            values=Collections.unmodifiableMap(new HashMap<>(v));
            times=Collections.unmodifiableMap(new HashMap<>(t));
            raw=Collections.unmodifiableMap(new HashMap<>(hex));
        }
        // Standard PID 5E has priority. Keep estimates separate from reported PID values.
        double litresPerHour(){
            double direct=get(0x5E);
            if(Double.isFinite(direct))return direct;
            double type=get(0x51);
            if(type!=1 && type!=4)return Double.NaN;
            double density=type==1?745:832;
            double mass=get(0x9D);
            if(Double.isFinite(mass) && recent(0x9D))return 3600*mass/density;
            double air=get(0x10);
            if(!Double.isFinite(air) || !recent(0x10))return Double.NaN;
            // Measured front wide-band lambda only. Reject the clipped lean endpoint,
            // especially common on a diesel. Never substitute commanded lambda.
            for(int p:new int[]{0x24,0x34}){
                double lambda=get(p);
                if(lambda>=0.5 && lambda<1.999 && recent(p)
                        && Math.abs(times.get(p)-times.get(0x10))<=1500)
                    return 3600*air/(density*(type==1?14.7:14.5)*lambda);
            }
            return Double.NaN;
        }
        private boolean recent(int pid){return SystemClock.elapsedRealtime()-times.get(pid)<=3000;}
        boolean estimatedFlow(){return !Double.isFinite(get(0x5E)) && Double.isFinite(litresPerHour());}
        boolean stopped(){return SpeedDial.liveObd(this,SystemClock.elapsedRealtime())==0;}
        boolean fresh(int p){
            Long at=times.get(p);
            if(at==null)return false;
            long age=SystemClock.elapsedRealtime()-at;
            return age>=0 && age<=15000;
        }
        double get(int p){return fresh(p)?values.getOrDefault(p,Double.NaN):Double.NaN;}
    }
    static String tankLabel(Snapshot data){
        double value=data==null?Double.NaN:data.get(0x2F);
        if(Double.isFinite(value))return Garage.fmt("%.0f %%",value);
        return data==null?"OBD offline":"Kein Messwert";
    }
    static boolean priority(int pid){return pid==0x2F || pid==0x5C || pid==0x5E;}
    static boolean pollPid(int pid,Set<Integer> reported,boolean probed){
        if(!ObdCodec.dataPid(pid))return false;
        if(reported==null)return ObdCodec.find(pid)!=null;
        return reported.contains(pid) || priority(pid) && !probed;
    }
    private final Set<Integer> timedOut=new HashSet<>();
    private final Context ctx;private final String mac;private volatile boolean closed;private volatile BluetoothSocket socket;private final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor();private final Thread thread;
    private final java.util.function.BiConsumer<Long,Double> speedListener;
    ObdClient(Context c,String m,java.util.function.BiConsumer<Long,Double> listener){speedListener=listener;ctx=c.getApplicationContext();mac=m;thread=new Thread(this::run,"OBD-SPP");thread.start();}
    private static volatile long manualUntil;
    static void testForFiveMinutes(){ manualUntil=SystemClock.elapsedRealtime()+300000L; }
    private boolean plugged;
    private long vinCooldown;
    private int vinRequest;
    private long nextBatteryCheck;
    private boolean powered(){
        Snapshot live=latest;
        if(live!=null && mac.equals(live.adapter) && live.get(12)>0)return true;
        if(DriveService.driving && (RouteOverlay.active!=null || DriveService.latest!=null && SystemClock.elapsedRealtime()-DriveService.latest.mono<15000))return true;if(SystemClock.elapsedRealtime()<manualUntil)return true;long now=SystemClock.elapsedRealtime();if(now<nextBatteryCheck)return plugged;Intent i=ctx.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));plugged=i!=null&&i.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0;nextBatteryCheck=now+3000;return plugged;}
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
            Set<Integer> detected=new HashSet<>();
            for(int base=0;base<=0xE0&&!closed&&powered();base+=32){
                String command=String.format(Locale.US,"01%02X",base);
                Set<Integer> page=ObdCodec.supported(exchange(s,in,out,command,base==0?18000:6000),base);
                detected.addAll(page);
                if(!page.contains(base+32))break;
            }
            detected.removeIf(p->!ObdCodec.dataPid(p));
            supported=detected.isEmpty()?null:Collections.unmodifiableSet(detected);
            Map<Integer,Double> values=new HashMap<>();
            Map<Integer,Long> times=new HashMap<>();
            Map<Integer,String> raw=new HashMap<>();
            Map<Integer,Long> retryAfter=new HashMap<>();
            int noData=0, cursor=0, vinAttempts=0;
            while(!closed&&powered()){
            int request=VehicleIdentity.request;
            if(vinRequest!=request){vinRequest=request;vinAttempts=0;vinCooldown=0;}
            if(VehicleIdentity.enabled(ctx) && vinAttempts<2 && SystemClock.elapsedRealtime()>=vinCooldown){
                // Even if the socket times out, leave room for normal polling after reconnect.
                vinCooldown=SystemClock.elapsedRealtime()+60000;
                vinAttempts++;
                VehicleIdentity.status="FIN wird abgefragt …";
                String vin=Telemetry.vin(exchange(s,in,out,"0902",6000));
                if(!closed && request==VehicleIdentity.request && VehicleIdentity.enabled(ctx)){
                    if(vin.isEmpty())VehicleIdentity.status="Keine gültige FIN vom Fahrzeug";
                    else{
                        vinAttempts=2;vinCooldown=0;
                        VehicleIdentity.pending=new VehicleIdentity(vin,mac);
                    }
                }
            }
            if(scanUntil>SystemClock.elapsedRealtime()){
                scanUntil=0;
                diagnostic=Faults.decode(exchange(s,in,out,"03",8000));
                scannedAt=SystemClock.elapsedRealtime();
            }
            Set<Integer> poll=new LinkedHashSet<>(Arrays.asList(0x0D,0x0C,0x05,0x42,0x2F,0x5C,0x5E,0x04,0x0F,0x11));
            if(supported!=null && supported.contains(0xA6))poll.add(0xA6);
            if(supported!=null && !values.containsKey(0x5E)){
                if(supported.contains(0x51) && nowDue(times.get(0x51),10000))poll.add(0x51);
                if(supported.contains(0x9D))poll.add(0x9D);
                else if(supported.contains(0x10) && (supported.contains(0x24) || supported.contains(0x34))){
                    poll.add(0x10);
                    poll.add(supported.contains(0x24)?0x24:0x34);
                }
            }
            poll.addAll(requested);
            if(recordExtra || SystemClock.elapsedRealtime()<exploreUntil)cursor=LiveData.extend(poll,supported,cursor);
            boolean got=false;
            for(int p:poll){
                if(closed||!powered())break;
                long now=SystemClock.elapsedRealtime();
                boolean coolingDown=now<retryAfter.getOrDefault(p,0L);
                if(!pollPid(p,supported,coolingDown) || coolingDown || timedOut.contains(p))continue;
                // If a non-essential request hangs, omit it when reconnecting.
                boolean optional=priority(p) || ObdCodec.find(p)==null;
                if(optional)timedOut.add(p);
                String response=exchange(s,in,out,String.format(Locale.US,"01%02X",p),6000);
                if(closed)break;
                timedOut.remove(p);
                List<String> hex=ObdCodec.payloads(response,p);
                double v=ObdCodec.decode(response,p);
                if(Double.isFinite(v) || !hex.isEmpty()){
                    if(Double.isFinite(v) && supported!=null && !supported.contains(p)){
                        Set<Integer> corrected=new HashSet<>(supported);
                        corrected.add(p);
                        supported=Collections.unmodifiableSet(corrected);
                    }
                    if(Double.isFinite(v))values.put(p,v);else values.remove(p);
                    raw.put(p,String.join(" / ",hex));
                    times.put(p,SystemClock.elapsedRealtime());
                    got=true;failures=0;
                    latest=new Snapshot(values,times,mac,raw);
                    status="OBD verbunden";
                    if(p==0x0D && Double.isFinite(v))speedListener.accept(times.get(p),v);
                }else{
                    if(priority(p))retryAfter.put(p,now+30000);
                    values.remove(p);times.remove(p);raw.remove(p);
                    latest=new Snapshot(values,times,mac,raw);
                }
            }
            if(!got){status="OBD: keine ECU-Daten";if(++noData>=2)break;}else noData=0;Thread.sleep(150);}}catch(SecurityException denied){if (!closed) status = "OBD: Bluetooth-Berechtigung fehlt"; break;}catch(Exception e){if(!closed)status=failure;}finally{quietClose(socket);socket=null;if(!closed){VehicleIdentity.pending=null;VehicleIdentity.status="";latest=null;supported=null;}}if(!closed)try{int delay=retrySeconds(failures++);status+=" · Neuer Versuch in "+delay+" s";Thread.sleep(delay*1000L);}catch(InterruptedException ignored){}}}
    private static boolean nowDue(Long last,long delay){
        return last==null || SystemClock.elapsedRealtime()-last>=delay;
    }
    private String exchange(BluetoothSocket s,InputStream in,OutputStream out,String cmd,int ms)throws IOException{ScheduledFuture<?> deadline=timer.schedule(()->quietClose(s),ms,TimeUnit.MILLISECONDS);try{out.write((cmd+"\r").getBytes(java.nio.charset.StandardCharsets.US_ASCII));out.flush();StringBuilder b=new StringBuilder();while(b.length()<8192){int c=in.read();if(c<0)throw new EOFException();if(c=='>')return b.toString();b.append((char)c);}throw new IOException("Antwort zu lang");}finally{deadline.cancel(false);}}
    private static void quietClose(BluetoothSocket s){if(s!=null)try{s.close();}catch(IOException ignored){}}
    static int retrySeconds(int failures){return 2<<Math.min(3,failures);}
    boolean isRunning(){return !closed && thread.isAlive();}
    public void close(){closed=true;VehicleIdentity.pending=null;VehicleIdentity.status="";scanUntil=0;quietClose(socket);thread.interrupt();timer.shutdownNow();latest=null;supported=null;status="OBD aus";}
}
