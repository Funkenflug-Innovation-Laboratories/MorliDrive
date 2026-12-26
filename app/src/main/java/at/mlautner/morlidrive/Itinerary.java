package at.mlautner.morlidrive;
import java.util.*;
import android.content.Context;
import android.database.*;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import org.mapsforge.core.model.LatLong;
import org.json.*;

final class Itinerary {
    final List<double[]> via=new ArrayList<>(),avoid=new ArrayList<>();
    StopTime pause=StopTime.NONE;
    Itinerary(){}
    Itinerary(LocalRoute r){pause=r.pause;via.addAll(r.remaining());avoid.addAll(r.avoid);}
    Itinerary(Context c){
        try{
            JSONArray json=new JSONArray(NavTools.prefs(c).getString("stages","[]"));
            for(int i=0;i<json.length();i++){
                JSONArray item=json.getJSONArray(i);
                if(item.getBoolean(0))avoid.add(new double[]{item.getDouble(1),item.getDouble(2)});
                else via.add(StopTime.point(item.getDouble(1),item.getDouble(2),item.optInt(3,0)));
            }
        }catch(JSONException bad){via.clear();avoid.clear();}
        try{
            JSONArray a=new JSONArray(NavTools.prefs(c).getString("stopPause","[]"));
            if(a.length()==3 && a.getLong(0)>System.currentTimeMillis())
                pause=new StopTime(a.getLong(0),a.getDouble(1),a.getDouble(2));
        }catch(JSONException ignored){pause=StopTime.NONE;}
    }
    void save(Context c){
        JSONArray out=new JSONArray();
        for(boolean blocked:new boolean[]{false,true})for(double[] item:blocked?avoid:via)
            out.put(new JSONArray().put(blocked).put(Double.toString(item[0])).put(Double.toString(item[1])).put(StopTime.minutes(item)));
        JSONArray live=new JSONArray().put(pause.until).put(Double.toString(pause.lat)).put(Double.toString(pause.lon));
        NavTools.prefs(c).edit().putString("stages",out.toString()).putString("stopPause",live.toString()).apply();
    }
    static boolean visit(Context c,LocalRoute r,TripEngine.Fix f){
        if(f.accuracy<=25 && r.visit(f.lat,f.lon)){new Itinerary(r).save(c);return true;}return false;
    }
    static Map<String,LatLong> nearby(MapPacks packs,LocalRoute r,TripEngine.Fix fix,boolean fuel){
        return nearbyFiles(packs.files(".poi"),r,fix,fuel);
    }
    static Map<String,LatLong> nearbyFiles(File[] files,LocalRoute r,TripEngine.Fix fix,boolean fuel){
        double progress=r.meters[r.lat.length-1]-Guidance.at(r,fix).remaining;
        List<double[]> samples=new ArrayList<>();
        double south=90,north=-90,west=180,east=-180;
        for(int i=1;i<r.lat.length;i++){
            if(r.meters[i]<progress)continue;
            double span=r.meters[i]-r.meters[i-1];
            for(double d=Math.max(progress,r.meters[i-1]);d<=r.meters[i] && d<=progress+20000;d+=100){
                if(!samples.isEmpty() && d-samples.get(samples.size()-1)[2]<60)continue;
                double ratio=(d-r.meters[i-1])/Math.max(.001,span);
                double y=r.lat[i-1]+ratio*(r.lat[i]-r.lat[i-1]);
                double x=r.lon[i-1]+ratio*(r.lon[i]-r.lon[i-1]);
                samples.add(new double[]{y,x,d});
                south=Math.min(south,y);north=Math.max(north,y);west=Math.min(west,x);east=Math.max(east,x);
            }
            if(r.meters[i]>progress+20000)break;
        }
        TreeMap<Double,Map.Entry<String,LatLong>> sorted=new TreeMap<>();
        for(File file:files){
            String sql="SELECT lat,lon,data FROM poi_category_map m JOIN poi_categories c ON m.category=c.id JOIN poi_index p ON m.id=p.id JOIN poi_data d ON d.id=p.id WHERE c.name=? AND p.lat BETWEEN ? AND ? AND p.lon BETWEEN ? AND ?";
            try(SQLiteDatabase db=MapPacks.read(file);Cursor cur=db.rawQuery(sql,new String[]{fuel?"Fuel stations":"Car parking places",""+(south-.007),""+(north+.007),""+(west-.02),""+(east+.02)})){
                while(cur.moveToNext()){
                    double y=cur.getDouble(0),x=cur.getDouble(1),best=501,along=0;
                    String name=fuel?"Tankstelle":"Parkplatz";
                    String raw=cur.getString(2);
                    if(raw.contains("access=private")||raw.contains("access=no"))continue;
                    for(double[] p:samples){
                        double dist=LocalRoute.distance(y,x,p[0],p[1]);
                        if(dist<best){best=dist;along=p[2]-progress;}
                    }
                    if(best>500)continue;
                    for(String s:raw.split("\r"))if(s.startsWith("name=")){name=s.substring(5);break;}
                    String label=String.format(Locale.GERMAN,"%.1f km · %s · %.0f m abseits",along/1000,name,best);
                    sorted.put(along+best*.001,new AbstractMap.SimpleEntry<>(label,new LatLong(y,x)));
                }
            }
        }
        Map<String,LatLong> result=new LinkedHashMap<>();
        for(Map.Entry<String,LatLong> e:sorted.values()){result.put(e.getKey(),e.getValue());if(result.size()==25)break;}
        return result;
    }
}
