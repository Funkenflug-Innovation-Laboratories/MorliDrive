package at.mlautner.morlidrive;

import android.content.Context;
import android.os.*;
import java.util.concurrent.*;
import java.io.File;

/** One main-thread navigation session for every screen and the foreground service. */
final class Navigator {
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    static long arrivalUntil;

    static boolean stale(TripEngine.Fix f,long now){
        return f==null || now-f.mono>=3000 || now<f.mono;
    }
    static void cancel(RouteOverlay.Trip trip){
        if(trip==null)return;
        if(trip.job!=null)trip.job.cancel();
        trip.job=null;
    }
    static void tick(Context context,TripEngine.Fix f){
        long now=SystemClock.elapsedRealtime();
        RouteOverlay.Trip trip=RouteOverlay.active;
        if(trip==null)return;
        Context c=context.getApplicationContext();
        LocalRoute r=trip.route;
        boolean stale=stale(f,now);
        if(!stale && trip.lastFix!=f.mono)Itinerary.visit(c,r,f);
        if(!stale && trip.lastFix==f.mono && trip.guidance!=null && trip.off==0){
            Guidance g=Guidance.at(r,f);
            if(g.gap<=30 && f.accuracy<=25)NavTools.speak(c,r,g,f);
            return;
        }
        boolean assist=NavTools.prefs(c).getBoolean("tunnelAssist",true);
        trip.estimate=trip.deadReckoning.update(assist?r:null,f);
        if(stale){
            if(trip.estimate!=null)
                trip.guidance=new Guidance(r,trip.estimate.fix,trip.estimate.segment);
            return;
        }
        Guidance g=Guidance.at(r,f);
        if(g.offRoute(f)){
            if(trip.lastFix!=f.mono)trip.off++;
            trip.lastFix=f.mono;
            if(trip.off>=2 && trip.job==null && !trip.editing && (trip.lastAttempt<0 || now-trip.lastAttempt>=5000))
                recalculate(c,trip,f,now);
            return;
        }
        trip.off=0;trip.lastFix=f.mono;trip.failure="";
        cancel(trip);
        if(trip.guidance==null || g.gap<=30)trip.guidance=g;
        if(g.gap>30 || f.accuracy>25)return;
        NavTools.speak(c,r,g,f);
        if(g.arrived && !trip.editing){
            NavTools.prefs(c).edit().remove("destination").remove("stages").remove("stopPause").apply();
            trip.arrived=true;
            arrivalUntil=now+8000;
            RouteOverlay.original=java.util.Collections.emptyList();RouteOverlay.active=null;
        }
    }

    private static void recalculate(Context c,RouteOverlay.Trip old,TripEngine.Fix f,long now){
        old.lastAttempt=now;
        old.failure="";
        LocalRoute.Job job=new LocalRoute.Job();
        old.job=job;
        File dir=new MapPacks(c).root;
        Itinerary plan=new Itinerary(old.route);
        Handler ui=new Handler(Looper.getMainLooper());
        double heading=f.kmh>=10?f.measuredCourse:Double.NaN;
        worker.execute(()->{
            try{
                LocalRoute fresh=LocalRoute.compute(dir,f.lat,f.lon,old.target.latitude,old.target.longitude,
                        old.route.shortMode,plan.via,plan.avoid,job,old.route,heading);
                fresh.pause=plan.pause;
                RouteOverlay.Trip next=new RouteOverlay.Trip(fresh,old.target);
                ui.post(()->{
                    if(RouteOverlay.active!=old || old.job!=job)return;
                    old.job=null;
                    TripEngine.Fix latest=DriveService.latest;
                    if(old.off<2 || old.editing || stale(latest,SystemClock.elapsedRealtime()))return;
                    if(!old.route.remaining().equals(plan.via))return;
                    RouteOverlay.active=next;
                    next.lastAttempt=old.lastAttempt;
                    tick(c,latest);
                });
            }catch(Exception failed){
                ui.post(()->{
                    if(old.job==job){old.job=null;old.failure="Keine Umleitung gefunden · neuer Versuch folgt";}
                });
            }
        });
    }
}
