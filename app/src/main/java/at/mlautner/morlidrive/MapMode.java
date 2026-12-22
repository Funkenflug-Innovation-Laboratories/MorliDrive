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
        private TripEngine.Fix anchor;
        double update(TripEngine.Fix f,double gps,double last) {
            if(f.kmh<5 || f.accuracy>25){anchor=null;return last;}
            if(anchor!=null){
                long dt=f.mono-anchor.mono;
                if(dt<=0 || dt>TripEngine.MAX_GAP_MS ||
                        TripEngine.meters(anchor,f)>Math.max(35,dt*.085)) anchor=null;
            }
            double result=bearing(anchor,f,gps,last);
            if(anchor==null || Double.isFinite(gps) || TripEngine.meters(anchor,f)>=
                    Math.max(6,Math.max(f.accuracy,anchor.accuracy))) anchor=f;
            return result;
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
