package at.mlautner.morlidrive;

import org.mapsforge.map.layer.renderer.*;
import org.mapsforge.map.layer.cache.InMemoryTileCache;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.android.view.MapView;
import org.mapsforge.core.model.*;
import org.mapsforge.core.util.MercatorProjection;

final class AheadTiles extends TileRendererLayer {
    private long next;
    AheadTiles(MapView map,org.mapsforge.map.datastore.MapDataStore data){
        super(new InMemoryTileCache(48),data,map.getModel().mapViewPosition,AndroidGraphicFactory.INSTANCE);
    }
    void ahead(MapView map,LatLong p,double angle,double speed,long now){
        if(now<next || !Double.isFinite(angle) || speed<12 || jobQueue==null ||
                jobQueue.size()>2 || getRenderThemeFuture()==null)return;
        next=now+1200;
        int tile=map.getModel().displayModel.getTileSize();
        byte z=map.getModel().mapViewPosition.getZoomLevel();
        if(z<12 || z>20)return;
        long world=MercatorProjection.getMapSize(z,tile);
        double d=.64*Math.hypot(map.getWidth(),map.getHeight())+tile;
        double a=Math.toRadians(angle);
        double x=MercatorProjection.longitudeToPixelX(p.longitude,world)+d*Math.sin(a);
        double y=MercatorProjection.latitudeToPixelY(p.latitude,world)-d*Math.cos(a);
        int radius=speed>=50?2:1;
        for(int i=-radius;i<=radius;i++){
            int tx=(int)Math.floor(x/tile+i*Math.cos(a)),ty=(int)Math.floor(y/tile+i*Math.sin(a));
            if(tx<0||ty<0||tx>=1<<z||ty>=1<<z)continue;
            RendererJob job=createJob(new Tile(tx,ty,z,tile));
            if(!tileCache.containsKey(job))jobQueue.add(job);
        }
        jobQueue.notifyWorkers();
    }
}
