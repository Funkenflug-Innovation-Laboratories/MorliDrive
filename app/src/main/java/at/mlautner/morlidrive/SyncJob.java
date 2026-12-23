package at.mlautner.morlidrive;

import android.app.job.*;
import android.content.*;
import org.json.*;

/** SQLite owns the queue. Android supplies connectivity, reboot persistence and backoff. */
public final class SyncJob extends JobService {
    private static final int ID=961;
    private volatile JobParameters current;

    static boolean enabled(Store db){
        String url=db.get("dawarich_url","");
        return !url.isEmpty() && url.equals(db.get("auto_sync_server",""));
    }
    static void enable(Context ctx,Store db,boolean on){
        db.set("auto_sync_server",on?db.get("dawarich_url",""):"");
        if(on)schedule(ctx,db);
        else ctx.getSystemService(JobScheduler.class).cancel(ID);
    }
    static void schedule(Context ctx,Store db){
        if(!enabled(db))return;
        JobScheduler js=ctx.getSystemService(JobScheduler.class);
        if(js.getPendingJob(ID)!=null || db.sum("SELECT EXISTS(SELECT 1 FROM points WHERE synced=0)")==0)return;
        js.schedule(new JobInfo.Builder(ID,new ComponentName(ctx,SyncJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true)
                .setBackoffCriteria(30000,JobInfo.BACKOFF_POLICY_EXPONENTIAL).build());
    }
    @Override public boolean onStartJob(JobParameters params){
        current=params;
        new Thread(()->{
            boolean retry=true;
            if(DawarichSettings.SYNCING.compareAndSet(false,true)){
                try(Store db=new Store(this)){
                    retry=drain(db,params);
                }catch(Exception ignored){ /* Retain every unconfirmed point. */ }
                finally{DawarichSettings.SYNCING.set(false);}
            }
            if(current==params)jobFinished(params,retry);
        },"Dawarich queue").start();
        return true;
    }
    interface Sender {void send(JSONObject point)throws Exception;}
    static void deliver(Store db,JSONObject point,Sender sender)throws Exception{
        sender.send(point);
        db.synced(point.getLong("id"));
        if(System.currentTimeMillis()-Telemetry.number(db,"last_dawarich",0)>10000)db.set("last_dawarich",Long.toString(System.currentTimeMillis()));
    }
    private boolean drain(Store db,JobParameters params)throws Exception{
        if(!enabled(db))return false;
        String url=db.get("dawarich_url","");
        String token=new ApiCredentials(this,"dawarich").load(url);
        if(token.isEmpty())return false;
        String tracker=db.get("tracker_device","");
        long until=android.os.SystemClock.elapsedRealtime()+240000;
        while(current==params){
            JSONArray points=db.pending();
            if(points.length()==0)return false;
            for(int i=0;i<points.length();i++){
                if(current!=params || !url.equals(db.get("auto_sync_server","")))return false;
                if(android.os.SystemClock.elapsedRealtime()>until)return true;
                JSONObject p=points.getJSONObject(i);
                deliver(db,p,point->HomeLabApi.sendPoint(url,token,tracker,point));
            }
        }
        return false;
    }
    @Override public boolean onStopJob(JobParameters params){current=null;return true;}
}
