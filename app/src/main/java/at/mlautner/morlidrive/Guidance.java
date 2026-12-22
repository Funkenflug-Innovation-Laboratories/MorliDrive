package at.mlautner.morlidrive;

import java.text.SimpleDateFormat;
import java.util.*;

final class Guidance {
    final int next, limit, meters;
    final double remaining, gap, seconds;
    final String action;
    final boolean arrived, end;

    private static LocalRoute lastRoute;
    private static TripEngine.Fix lastFix;
    private static Guidance last;
    static Guidance at(LocalRoute route,TripEngine.Fix f){
        if(lastRoute!=route || lastFix!=f){
            last=new Guidance(route,f);
            lastFix=f;lastRoute=route;
        }
        return last;
    }

    Guidance(LocalRoute r,TripEngine.Fix f){
        double scale=Math.cos(Math.toRadians(f.lat)),bestGap=Double.MAX_VALUE,progress=0,elapsed=0;
        int best=1;
        for(int i=1;i<r.lat.length;i++){
            double x=(r.lon[i-1]-f.lon)*scale,y=r.lat[i-1]-f.lat;
            double dx=(r.lon[i]-r.lon[i-1])*scale,dy=r.lat[i]-r.lat[i-1];
            double t=Math.min(1,Math.max(0,-(x*dx+y*dy)/Math.max(1e-18,dx*dx+dy*dy)));
            double dist=111195*Math.hypot(x+t*dx,y+t*dy);
            if(dist<bestGap){
                bestGap=dist;
                best=i;
                progress=r.meters[i-1]+t*(r.meters[i]-r.meters[i-1]);
                elapsed=r.times[i-1]+t*(r.times[i]-r.times[i-1]);
            }
        }
        int last=r.lat.length-1;
        gap=bestGap;
        remaining=Math.max(0,r.meters[last]-progress);
        arrived=remaining<25 && gap<30;
        seconds=Math.max(0,r.seconds-elapsed);
        Integer turn=r.turns.ceilingKey(best);
        if(turn!=null && turn<last && r.meters[turn]<=progress+1)turn=r.turns.higherKey(turn);
        next=turn==null?last:turn;
        end=next==last;
        meters=(int)Math.round(Math.max(0,r.meters[next]-progress));
        action=arrived?"Ziel erreicht":end?"Zum Ziel":r.turns.get(next);
        limit=gap<18 && f.accuracy<=18 && !arrived ? r.limits[best]:0;
    }

    String hint(){
        if(gap>65)return "Abseits der Route";
        if(arrived)return action;
        return (meters<1000 ? meters+" m" : String.format(Locale.GERMAN,"%.1f km",meters/1000d))+" · "+action;
    }

    String eta(long now){
        String time=new SimpleDateFormat("HH:mm",Locale.GERMANY).format(new Date(now+Math.round(seconds*1000)));
        return String.format(Locale.GERMANY,"Ankunft ca. %s  ·  %d min  ·  %.1f km",time,(long)Math.ceil(seconds/60),remaining/1000);
    }
}
