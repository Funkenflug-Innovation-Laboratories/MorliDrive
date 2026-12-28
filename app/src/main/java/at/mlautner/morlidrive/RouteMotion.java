package at.mlautner.morlidrive;

import android.os.SystemClock;
import java.util.Arrays;

/** Display-only interpolation. Never submitted to the GPS service, logbook or sync. */
final class RouteMotion {
    final TripEngine.Fix fix;
    final double heading, meters;
    final int segment;

    RouteMotion(LocalRoute r,double distance,double kmh,long now){
        int last=r.lat.length-1;
        meters=Math.max(0,Math.min(distance,r.meters[last]));
        int i=Arrays.binarySearch(r.meters,meters);
        segment=i=Math.min(last,Math.max(1,i<0?-i-1:i+1));
        double t=(meters-r.meters[i-1])/Math.max(.001,r.meters[i]-r.meters[i-1]);
        double dy=r.lat[i]-r.lat[i-1],dx=r.lon[i]-r.lon[i-1];
        double lat=r.lat[i-1]+dy*t;
        heading=Math.toDegrees(Math.atan2(dx*Math.cos(Math.toRadians(lat)),dy));
        fix=new TripEngine.Fix(now,System.currentTimeMillis(),lat,r.lon[i-1]+dx*t,kmh,1);
    }

    static final class Tunnel {
        private LocalRoute route;
        private TripEngine.Fix anchor;
        private double distance,end,tunnelEnd;
        private long tick;
        private boolean valid,obd;
        private double lastSpeed;
        private int limit;

        String label(){return obd?"Geschätzt · OBD":"Geschätzt · letztes Tempo";}
        RouteMotion update(LocalRoute r,TripEngine.Fix fix){
            long now=SystemClock.elapsedRealtime();
            return advance(r,fix,now,Edition.OBD?SpeedDial.liveObd(ObdClient.latest,now):Double.NaN);
        }
        RouteMotion advance(LocalRoute r,TripEngine.Fix f,long now,double speed){
            if(r==null || f==null){anchor=null;valid=false;return null;}
            if(anchor!=f || r!=route){
                anchor=f;route=r;valid=false;
                if(now<f.mono || now-f.mono>3000 || f.accuracy>20 || !f.valid())return null;
                Guidance g=Guidance.at(r,f);
                if(g.gap>18 || g.arrived)return null;
                distance=g.traveled;
                // Don't assume a turn, arrival, or a stop has been passed without a real fix.
                end=Math.max(distance,r.meters[g.next]-(g.end?30:8));
                tunnelEnd=distance;
                // The A9 includes long tunnels. Only extend the time window along a
                // contiguous mapped tunnel, and never cross an unconfirmed turn.
                int i=g.segment;
                while(i<r.lat.length && !r.tunnels[i] && r.meters[i]-distance<150)i++;
                if(i<r.lat.length && r.tunnels[i] && r.meters[i-1]-distance<150){
                    while(i+1<r.lat.length && r.tunnels[i+1])i++;
                    tunnelEnd=Math.min(end,r.meters[i]+20);
                }
                tick=f.mono;lastSpeed=f.kmh;limit=g.limit;valid=true;
            }
            if(!valid || now<tick || now-tick>5000 || now-anchor.mono>900000){valid=false;return null;}
            obd=Double.isFinite(speed) && speed>=0 && speed<=250;
            if(obd)lastSpeed=speed;
            boolean extended=now-anchor.mono>(obd?90000:45000);
            if(extended && (tunnelEnd<=distance || !obd && now-anchor.mono>600000))return null;
            double kmh=lastSpeed<2?0:lastSpeed;
            if(!obd && limit>0)kmh=Math.min(kmh,limit);
            distance=Math.min(extended?tunnelEnd:end,distance+kmh*(now-tick)/3600d);
            tick=now;
            if(now-anchor.mono<3000)return null;
            RouteMotion m=new RouteMotion(r,distance,distance>=end?0:kmh,now);
            if(r.limits[m.segment]>0)limit=r.limits[m.segment];
            return m;
        }
    }
}
