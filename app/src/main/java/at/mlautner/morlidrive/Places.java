package at.mlautner.morlidrive;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.*;
import org.mapsforge.core.model.LatLong;

final class Places {
    private final SharedPreferences data;
    Places(Context context){data=context.getSharedPreferences("navigation_places",Context.MODE_PRIVATE);}
    void save(String name,LatLong point){
        data.edit().putString(name.trim(),point.latitude+","+point.longitude).apply();
    }
    void remove(String name){data.edit().remove(name).apply();}
    Map<String,LatLong> all(){
        Map<String,LatLong> points=new TreeMap<>();
        for(Map.Entry<String,?> entry:data.getAll().entrySet()){
            String[] parts=String.valueOf(entry.getValue()).split(",");
            if(parts.length!=2)continue;
            try{points.put(entry.getKey(),new LatLong(Double.parseDouble(parts[0]),Double.parseDouble(parts[1])));}
            catch(IllegalArgumentException ignored){}
        }
        return points;
    }
}
