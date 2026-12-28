package at.mlautner.morlidrive;

import java.text.SimpleDateFormat;
import java.util.*;

final class Guidance {
    final int next, limit, meters, segment;
    final double traveled;
    final String then;
    final double remaining, gap, seconds;
    private final StopTime pause;
    private final int passed,planned;
    final String action;
    final boolean arrived, end;

    private static LocalRoute lastRoute;
    private static TripEngine.Fix lastFix;
    private static Guidance last;
    static Guidance at(LocalRoute route,TripEngine.Fix f){
        if(lastRoute!=route || lastFix!=f || last.passed!=route.passed || last.pause!=route.pause || last.planned!=route.pauseMinutes()){
            last=new Guidance(route,f);
            lastFix=f;lastRoute=route;
        }
        return last;
    }

    Guidance(LocalRoute r,TripEngine.Fix f){this(r,f,0);}
    Guidance(LocalRoute r,TripEngine.Fix f,int exactSegment){
        double scale=Math.cos(Math.toRadians(f.lat)),bestGap=Double.MAX_VALUE,progress=0,elapsed=0;
        int best=1;
        int from=r.passed==0?1:Math.max(1,r.viaIndices[r.passed-1]+1);
        int through=r.passed==r.via.size()?r.lat.length-1:r.viaIndices[r.passed];
        if(exactSegment>0)from=through=exactSegment;
        for(int i=Math.min(from,r.lat.length-1);i<=Math.max(from,through) && i<r.lat.length;i++){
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
        gap=bestGap;segment=best;traveled=progress;
        remaining=Math.max(0,r.meters[last]-progress);
        arrived=r.passed==r.via.size() && remaining<25 && gap<30;
        pause=r.pause;passed=r.passed;planned=r.pauseMinutes();
        seconds=Math.max(0,r.seconds-elapsed)+planned*60;
        Integer turn=r.turns.ceilingKey(best);
        if(turn!=null && turn<last && r.meters[turn]<=progress+1)turn=r.turns.higherKey(turn);
        if(exactSegment>0)through=r.passed==r.via.size()?last:r.viaIndices[r.passed];
        boolean stop=r.passed<r.via.size() && (turn==null || through<=turn);
        next=stop?through:turn==null?last:turn;
        end=next==last;
        meters=(int)Math.round(Math.max(0,r.meters[next]-progress));
        action=stop?"Zwischenziel "+(r.passed+1):arrived?"Ziel erreicht":end?"Zum Ziel":r.turns.get(next);
        Integer after=r.turns.higherKey(next);
        int delta=after==null?0:(int)Math.round(r.meters[after]-r.meters[next]);
        then=!stop && after!=null && after<last && after<=through && delta>0 && delta<=150 && meters<=300 && gap<35
                ? "Danach in "+delta+" m "+r.turns.get(after):"";
        limit=gap<18 && f.accuracy<=18 && !arrived ? r.limits[best]:0;
    }

    boolean offRoute(TripEngine.Fix f){
        return gap>Math.max(32,2*f.accuracy+7);
    }

    String hint(){
        if(gap>65)return "Abseits der Route";
        if(arrived)return action;
        return (meters<1000 ? meters+" m" : String.format(Locale.GERMAN,"%.1f km",meters/1000d))+" · "+action;
    }

    double remainingSeconds(long now){return seconds+pause.seconds(now);}
    String eta(long now){
        double total=remainingSeconds(now);
        String time=new SimpleDateFormat("HH:mm",Locale.GERMANY).format(new Date(now+Math.round(total*1000)));
        return String.format(Locale.GERMANY,"Ankunft ca. %s  ·  %d min  ·  %.1f km",time,(long)Math.ceil(total/60),remaining/1000)
                +(pause.seconds(now)>0?" · Pause "+(int)Math.ceil(pause.seconds(now)/60)+" min":"");
    }
}
