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
        private double distance,end;
        private long tick;
        private boolean valid;

        RouteMotion update(LocalRoute r,TripEngine.Fix fix){
            ObdClient.Snapshot obd=ObdClient.latest;
            long time=SystemClock.elapsedRealtime();
            double speed=obd==null || time-obd.times.getOrDefault(13,-5000L)>3500?Double.NaN:obd.get(13);
            return advance(r,fix,time,speed);
        }
        RouteMotion advance(LocalRoute r,TripEngine.Fix f,long now,double speed){
            if(r==null || f==null){anchor=null;valid=false;return null;}
            if(anchor!=f || r!=route){
                anchor=f;route=r;valid=false;
                if(now<f.mono || now-f.mono>3000 || f.accuracy>15)return null;
                Guidance g=Guidance.at(r,f);
                if(g.gap>12 || g.arrived)return null;
                int i=g.segment;
                while(i<r.lat.length && !r.tunnels[i] && r.meters[i]-g.traveled<55)i++;
                if(i==r.lat.length || !r.tunnels[i])return null;
                while(i+1<r.lat.length && r.tunnels[i+1])i++;
                end=Math.min(r.meters[i],r.meters[g.next]-5);
                distance=g.traveled;tick=f.mono;valid=true;
            }
            if(!valid || now-anchor.mono>90000 || now-tick>4000 || !Double.isFinite(speed) || speed<0 || speed>180){
                valid=false;return null;
            }
            distance+=speed*(now-tick)/3600d;
            tick=now;
            if(distance>end){valid=false;return null;}
            return now-anchor.mono>=3000?new RouteMotion(r,distance,speed,now):null;
        }
    }
}
