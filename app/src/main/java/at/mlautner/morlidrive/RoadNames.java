package at.mlautner.morlidrive;

import org.mapsforge.core.model.*;
import org.mapsforge.core.util.MercatorProjection;
import org.mapsforge.map.datastore.*;
import android.util.LruCache;
import java.util.ArrayList;

/** Accessed on the Mapsforge drawing thread, using only the installed map. */
final class RoadNames {
    private final MapDataStore maps;
    private final LruCache<Tile,ArrayList<Way>> cache=new LruCache<>(12);
    RoadNames(MapDataStore data){maps=data;}

    String find(LatLong point){
        if(point==null)return "";
        byte z=15;
        Tile tile=new Tile(MercatorProjection.longitudeToTileX(point.longitude,z),
                MercatorProjection.latitudeToTileY(point.latitude,z),z,256);
        ArrayList<Way> roads=cache.get(tile);
        if(roads==null){
            roads=new ArrayList<>();
            MapReadResult chunk=maps.readMapData(tile);
            if(chunk!=null)for(Way w:chunk.ways){
                for(Tag t:w.tags)if("highway".equals(t.key)){
                    if(!" path footway steps cycleway pedestrian bridleway ".contains(" "+t.value+" "))roads.add(w);
                    break;
                }
            }
            cache.put(tile,roads);
        }
        double best=22;
        String name="";
        for(Way w:roads)for(LatLong[] part:w.latLongs)for(int j=1;j<part.length;j++){
            double d=distance(point,part[j-1],part[j]);
            if(d>=best)continue;
            best=d;name="";
            for(Tag tag:w.tags){
                if("name".equals(tag.key)){name=tag.value;break;}
                if("ref".equals(tag.key))name=tag.value;
            }
        }
        return name;
    }
    static double distance(LatLong p,LatLong a,LatLong b){
        double scale=Math.cos(Math.toRadians(p.latitude));
        double x=(a.longitude-p.longitude)*scale,y=a.latitude-p.latitude;
        double dx=(b.longitude-a.longitude)*scale,dy=b.latitude-a.latitude;
        double t=Math.min(1,Math.max(0,-(x*dx+y*dy)/Math.max(1e-18,dx*dx+dy*dy)));
        return 111195*Math.hypot(x+t*dx,y+t*dy);
    }
    static LatLong after(LocalRoute r,int index){
        if(index>=r.lat.length-1)return null;
        int j=index+1;
        while(j<r.lat.length-1 && r.meters[j]-r.meters[index]<18)j++;
        double t=Math.min(1,Math.max(0,(r.meters[index]+18-r.meters[j-1])/Math.max(.01,r.meters[j]-r.meters[j-1])));
        return new LatLong(r.lat[j-1]+t*(r.lat[j]-r.lat[j-1]), r.lon[j-1]+t*(r.lon[j]-r.lon[j-1]));
    }
}
