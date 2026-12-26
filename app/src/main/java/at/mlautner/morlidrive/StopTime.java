package at.mlautner.morlidrive;

import java.util.List;

/** A waypoint stores latitude, longitude and optionally planned whole minutes.
 * Two-element waypoints from older versions and GPX retain zero dwell time. */
final class StopTime {
    static final int MAX=1440;
    static int minutes(double[] point){
        return point.length>=3 && point[2]>=0 && point[2]<=MAX ? (int)point[2] : 0;
    }
    static double[] point(double lat,double lon,int minutes){
        return new double[]{lat,lon,minutes>=0 && minutes<=MAX?minutes:0};
    }
    static int planned(List<double[]> stops,int passed){
        int total=0;
        for(int i=passed;i<stops.size();i++)total+=minutes(stops.get(i));
        return total;
    }
    static boolean sameLocations(List<double[]> a,List<double[]> b){
        if(a.size()!=b.size())return false;
        for(int i=0;i<a.size();i++)
            if(a.get(i)[0]!=b.get(i)[0] || a.get(i)[1]!=b.get(i)[1])return false;
        return true;
    }

    static final StopTime NONE=new StopTime(0,0,0);
    final long until;
    final double lat,lon;
    StopTime(long until,double lat,double lon){
        this.until=until;this.lat=lat;this.lon=lon;
    }
    static StopTime start(int minutes,long now,double lat,double lon){
        return minutes==0?NONE:new StopTime(now+minutes*60000L,lat,lon);
    }
    double seconds(long now){
        return Math.max(0,Math.min(MAX*60000L,until-now))/1000.0;
    }
    boolean finished(long now,double latitude,double longitude){
        return now>=until || LocalRoute.distance(lat,lon,latitude,longitude)>65;
    }
}
