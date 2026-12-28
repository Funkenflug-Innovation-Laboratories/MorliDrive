package at.mlautner.morlidrive;

/** Pure Java state machine; milliseconds use a monotonic clock. */
public final class TripEngine {
    public static final long START_MS=10000, STOP_MS=300000, MAX_GAP_MS=15000;
    public enum Event { NONE, START, STOP }
    public static final class Fix {
        double[] sensors;
        double measuredCourse=Double.NaN;
        public final long mono, wall; public final double lat, lon, kmh, accuracy;
        public Fix(long mono,long wall,double lat,double lon,double kmh,double accuracy){this.mono=mono;this.wall=wall;this.lat=lat;this.lon=lon;this.kmh=kmh;this.accuracy=accuracy;}
        public boolean valid(){return Double.isFinite(lat)&&Double.isFinite(lon)&&Math.abs(lat)<=90&&Math.abs(lon)<=180&&Double.isFinite(kmh)&&kmh>=0&&kmh<=250&&accuracy>0&&accuracy<=35;}
    }
    public boolean active, navigating; public long lastMoving=-1, candidate=-1; public double distanceM, candidateM;
    public Fix previous, candidateFirst;
    // Speed events arrive independently of GPS. Never invent a position for them.
    public Event obdSpeed(long mono,double kmh){
        if(!Double.isFinite(kmh) || kmh<0 || kmh>250 || mono<lastMoving)return Event.NONE;
        if(kmh==0){
            if(active && !navigating && lastMoving>=0 && mono-lastMoving>=STOP_MS){finish();return Event.STOP;}
            return Event.NONE;
        }
        lastMoving=mono;
        if(active)return Event.NONE;
        active=true;
        boolean buffered=candidate>=0 && previous!=null && mono-previous.mono<=MAX_GAP_MS;
        distanceM=buffered?candidateM:0;
        if(!buffered){previous=null;candidateFirst=null;}
        candidate=-1;candidateM=0;
        return Event.START;
    }
    public Event accept(Fix f){return accept(f,false);}
    public Event accept(Fix f,boolean obdStopped){
        if(!f.valid() || (previous!=null && f.mono<=previous.mono))return Event.NONE;
        boolean connected=previous!=null && f.mono-previous.mono<=MAX_GAP_MS;
        double d=connected?meters(previous,f):0;
        double dt=connected?(f.mono-previous.mono)/1000.0:0;
        boolean plausible=connected && d<=Math.max(35, dt*85) && d>=2 && f.kmh>=3;
        previous=f;
        if(!active){
            if(navigating || (!obdStopped && f.kmh>=8)){
                if(candidate<0 || !connected || d>Math.max(35,dt*85)){candidate=f.mono;candidateFirst=f;candidateM=0;}
                else if(plausible)candidateM+=d;
                if(navigating || f.mono-candidate>=START_MS){active=true;distanceM=candidateM;lastMoving=f.mono;return Event.START;}
            }else{candidate=-1;candidateM=0;candidateFirst=null;}
            return Event.NONE;
        }
        if(!obdStopped && f.kmh>=3)lastMoving=Math.max(lastMoving,f.mono);
        if(!obdStopped && plausible)distanceM+=d;
        if(!navigating && lastMoving>=0&&f.mono-lastMoving>=STOP_MS){finish();return Event.STOP;}
        return Event.NONE;
    }
    public void finish(){active=false;candidate=-1;candidateM=0;candidateFirst=null;lastMoving=-1;}
    public static double meters(Fix a,Fix b){double p=Math.toRadians(b.lat-a.lat),q=Math.toRadians(b.lon-a.lon);double h=Math.sin(p/2)*Math.sin(p/2)+Math.cos(Math.toRadians(a.lat))*Math.cos(Math.toRadians(b.lat))*Math.sin(q/2)*Math.sin(q/2);return 6371000*2*Math.asin(Math.sqrt(Math.min(1,h)));}
}
