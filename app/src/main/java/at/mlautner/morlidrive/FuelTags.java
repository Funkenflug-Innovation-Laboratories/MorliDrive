package at.mlautner.morlidrive;

import org.json.*;
import java.util.*;

final class FuelTags {
    private final Store db;
    private final String prefix;
    final long vehicle;
    final int id;
    final String name;
    private final Set<Integer> others=new HashSet<>();

    FuelTags(Store db){
        this.db=db;
        vehicle=db.activeVehicle();
        prefix="fuel_tag_"+db.get("paperless_url","")+"_";
        String raw=db.get(prefix+vehicle,"");
        int split=raw.indexOf('|');
        id=parse(raw);
        name=id>0?raw.substring(split+1):"";
        JSONArray vehicles=db.vehicles();
        for(int i=0;i<vehicles.length();i++){
            long other=vehicles.optJSONObject(i).optLong("id");
            if(other!=vehicle){
                int tag=parse(db.get(prefix+other,""));
                if(tag>0)others.add(tag);
            }
        }
    }

    private static int parse(String value){
        int end=value.indexOf('|');
        if(end<=0)return 0;
        try{return Integer.parseInt(value.substring(0,end));}
        catch(NumberFormatException e){return 0;}
    }

    boolean select(int number,String label){
        if(number<=0 || label.trim().isEmpty() || others.contains(number)
                || label.equalsIgnoreCase("Tankbeleg") || label.equalsIgnoreCase("Fahrzeuge")
                || db.activeVehicle()!=vehicle)return false;
        db.set(prefix+vehicle,number+"|"+label);
        return true;
    }

    boolean accepts(JSONObject doc){
        JSONArray tags=doc.optJSONArray("tags");
        if(id<=0 || tags==null)return false;
        boolean found=false;
        for(int i=0;i<tags.length();i++){
            int tag=tags.optInt(i,-1);
            if(others.contains(tag))return false;
            if(tag==id)found=true;
        }
        return found;
    }

    static Map<String,Integer> choices(String base,String key)throws Exception{
        Map<String,Integer> tags=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for(int page=1;page<=20;page++){
            JSONObject response=new JSONObject(HomeLabApi.request(HomeLabApi.base(base)+
                    "/api/tags/?fields=id,name&page_size=100&page="+page,key,null));
            JSONArray data=response.getJSONArray("results");
            for(int i=0;i<data.length();i++){
                JSONObject tag=data.getJSONObject(i);
                tags.put(tag.getString("name"),tag.getInt("id"));
            }
            if(response.isNull("next"))break;
        }
        return tags;
    }
}
