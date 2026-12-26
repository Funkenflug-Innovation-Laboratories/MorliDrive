package at.mlautner.morlidrive;

/** Navigation display policy, independent of Android sensors and rendering. */
final class MapMode {
    static final long DELAY = 3500;
    static boolean desired(boolean dark, float lux) {
        return dark ? lux < 95 : lux <= 35;
    }

    static float course(boolean tracking,double bearing) {
        return tracking && Double.isFinite(bearing) ? (float)bearing : 0;
    }

    // Keep an anchor across short fixes until the displacement exceeds GPS noise.
    static final class Course {
        private TripEngine.Fix anchor,previous;
        private final StepCheck steps=new StepCheck();
        private double pending=Double.NaN;
        private long pendingAt;
        double update(TripEngine.Fix f,double gps,double last) {
            if(!f.valid() || previous!=null && f.mono<=previous.mono)return last;
            if(previous!=null && !steps.accept(previous,f))return last;
            TripEngine.Fix from=previous;
            previous=f;
            if(f.kmh<5 || f.accuracy>25){
                anchor=null;pending=Double.NaN;return last;
            }
            if(anchor!=null && f.mono-anchor.mono>TripEngine.MAX_GAP_MS)anchor=null;
            double movement=bearing(anchor,f,Double.NaN,Double.NaN);
            boolean measured=Double.isFinite(movement);
            if(measured || anchor==null)anchor=f;
            // Do not turn the map around on a course report that contradicts a clear displacement.
            double raw=gps;
            if(measured && (!Double.isFinite(raw) || Math.abs(delta(raw,movement))>110))raw=movement;
            if(!Double.isFinite(raw))return last;
            if(Double.isFinite(last) && Math.abs(delta(last,raw))>115){
                boolean confirmed=Double.isFinite(pending) && f.mono-pendingAt<=3500 &&
                        Math.abs(delta(pending,raw))<45;
                if(!confirmed){
                    pending=raw;pendingAt=f.mono;
                    return last;
                }
                pending=Double.NaN;
                return (raw+360)%360;
            }
            pending=Double.NaN;
            // The displacement across a bend points between the old and new courses.
            // Trust the fresh course sooner only when the position confirms that turn.
            if(raw==gps && confirmsTurn(from,f,last,gps))
                return (last+delta(last,gps)*.95+360)%360;
            return bearing(null,f,raw,last);
        }

        private boolean confirmsTurn(TripEngine.Fix from,TripEngine.Fix to,double last,double gps){
            if(from==null || !Double.isFinite(last) || to.mono-from.mono>2000 ||
                    Math.min(from.kmh,to.kmh)<10 || Math.max(from.accuracy,to.accuracy)>10)return false;
            double change=delta(last,gps);
            if(Math.abs(change)<8 || Math.abs(change)>65)return false;
            double meters=TripEngine.meters(from,to);
            if(meters<Math.max(4,Math.max(from.accuracy,to.accuracy)))return false;
            double east=(to.lon-from.lon)*Math.cos(Math.toRadians(to.lat));
            double course=Math.toDegrees(Math.atan2(east,to.lat-from.lat));
            double progress=delta(last,course)/change;
            return progress>=.2 && progress<=1.2;
        }
    }

    static double delta(double from,double to){return ((to-from)%360+540)%360-180;}
    static boolean reachable(TripEngine.Fix from,TripEngine.Fix to){
        long dt=to.mono-from.mono;
        if(dt>TripEngine.MAX_GAP_MS)return true;
        if(dt<=0)return false;
        double speed=Math.max(from.kmh,to.kmh)/3.6;
        double limit=(speed+8)*dt/1000d+from.accuracy+to.accuracy+5;
        return TripEngine.meters(from,to)<=Math.min(Math.max(35,dt*.085),limit);
    }

    // Test a displacement before it can modify either the bearing anchor or the camera.
    static final class StepCheck {
        TripEngine.Fix suspect;
        boolean accept(TripEngine.Fix from,TripEngine.Fix to){
            if(!reachable(from,to))return false;
            long dt=to.mono-from.mono;
            double expected=Math.max(from.kmh,to.kmh)*dt/3600d;
            double allowance=Math.max(12,Math.min(14,(from.accuracy+to.accuracy)*.65));
            if(dt<=TripEngine.MAX_GAP_MS && TripEngine.meters(from,to)>expected+allowance){
                TripEngine.Fix prior=suspect;
                suspect=to;
                if(prior==null || to.mono-prior.mono>3500 || !reachable(prior,to))return false;
            }
            suspect=null;
            return true;
        }
    }

    // Only the camera uses this filter. The logbook receives the original fixes.
    static final class Camera {
        private TripEngine.Fix last;
        private int backwards;
        private long lastSeen=-1;
        private final StepCheck steps=new StepCheck();
        void clear(){last=null;backwards=0;lastSeen=-1;steps.suspect=null;}
        boolean accept(TripEngine.Fix fix,double heading){
            if(!fix.valid() || fix.mono<=lastSeen)return false;
            boolean continuous=last!=null && fix.mono-lastSeen<=TripEngine.MAX_GAP_MS;
            lastSeen=fix.mono;
            if(continuous){
                if(!steps.accept(last,fix))return false;
                double meters=TripEngine.meters(last,fix);
                double noise=Math.max(3,Math.min(14,(last.accuracy+fix.accuracy)*.65));
                // Rejected stationary samples still prove that reception has not stopped.
                if(fix.kmh<3 && meters<Math.max(10,noise))return false;
                if(Double.isFinite(heading) && meters>.5){
                    double north=fix.lat-last.lat;
                    double east=(fix.lon-last.lon)*Math.cos(Math.toRadians(fix.lat));
                    double motion=Math.toDegrees(Math.atan2(east,north));
                    if(Math.abs(delta(heading,motion))>115){
                        if(meters<noise)return false;
                        if(backwards==0){backwards=1;return false;}
                    }
                }
            }
            steps.suspect=null;backwards=0;last=fix;return true;
        }
    }

    static double bearing(TripEngine.Fix previous, TripEngine.Fix fix, double gps, double last) {
        if (fix.kmh<5 || fix.accuracy>25) return last;
        double raw = gps;
        if (!Double.isFinite(raw) && previous!=null && fix.mono-previous.mono<=TripEngine.MAX_GAP_MS
                && TripEngine.meters(previous,fix)>=Math.max(6,Math.max(fix.accuracy,previous.accuracy))) {
            double a=Math.toRadians(previous.lat), b=Math.toRadians(fix.lat);
            double dl=Math.toRadians(fix.lon-previous.lon);
            raw=Math.toDegrees(Math.atan2(Math.sin(dl)*Math.cos(b),
                    Math.cos(a)*Math.sin(b)-Math.sin(a)*Math.cos(b)*Math.cos(dl)));
        }
        if (!Double.isFinite(raw)) return last;
        raw=(raw+360)%360;
        if (!Double.isFinite(last)) return raw;
        double delta=(raw-last+540)%360-180;
        if (Math.abs(delta)<2) return last;
        return (last+delta*(Math.abs(delta)>35 ? .85 : .6)+360)%360;
    }
}
