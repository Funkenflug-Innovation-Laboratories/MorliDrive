package at.mlautner.morlidrive;

import java.util.HashMap;
import java.util.Map;

/** The service owns the clock for the rolling charts, even without GPS or a visible activity. */
final class SensorHistory {
    private long owner=-1;
    private final Map<Integer,LiveData> history=new HashMap<>();
    void clear(){owner=-1;history.clear();}
    LiveData series(long vehicle,int pid){
        if(owner!=vehicle){
            history.clear();
            owner=vehicle;
        }
        return history.computeIfAbsent(pid,k->new LiveData());
    }
    int seconds(int pid){
        LiveData data=history.get(pid);
        int n=0;
        if(data!=null)for(int i=0;i<LiveData.WINDOW;i++)if(Double.isFinite(data.at(i)))n++;
        return n;
    }
    void collect(long vehicle,long now,ObdClient.Snapshot data,TripEngine.Fix fix,double metres){
        long sec=now/1000;
        series(vehicle,VehicleDashboard.GPS).add(sec,fix!=null && now>=fix.mono && now-fix.mono<=3000?fix.kmh:Double.NaN);
        series(vehicle,VehicleDashboard.TRIP).add(sec,metres/1000);
        double flow=data==null?Double.NaN:data.litresPerHour();
        for(ObdCodec.Signal s:ObdCodec.SIGNALS){
            double v=s.pid==94?flow:data==null?Double.NaN:data.get(s.pid);
            if(Double.isFinite(v) || history.containsKey(s.pid))series(vehicle,s.pid).add(sec,v);
        }
        double speed=data==null?Double.NaN:data.get(13);
        series(vehicle,VehicleDashboard.PER_MINUTE).add(sec,flow/60);
        series(vehicle,VehicleDashboard.CONSUMPTION).add(sec,speed>=5?100*flow/speed:Double.NaN);
    }
}
