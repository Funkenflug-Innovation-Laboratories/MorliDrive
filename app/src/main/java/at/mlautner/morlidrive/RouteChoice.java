package at.mlautner.morlidrive;

import org.mapsforge.core.model.*;
import org.mapsforge.core.util.LatLongUtils;
import org.mapsforge.core.util.MercatorProjection;
import org.mapsforge.map.android.view.MapView;
import org.mapsforge.map.layer.overlay.Polyline;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import java.util.*;

/** Temporary overview. Neither alternative is active until selected. */
final class RouteChoice {
    static final int PRIMARY=0xff2878ff, ALTERNATE=0xffb49aff;
    final RouteOverlay.Trip first;
    RouteOverlay.Trip second;
    private final MapView map;
    private final ArrayList<org.mapsforge.map.layer.Layer> layers=new ArrayList<>();
    private final float density;
    final int token;
    final JunctionLayer stops=new JunctionLayer(true);

    RouteChoice(MapView map,LocalRoute a,LocalRoute b,LatLong end,int token){
        this.map=map;this.token=token;
        density=map.getResources().getDisplayMetrics().density;
        first=new RouteOverlay.Trip(a,end);
        second=b==null || same(a,b)?null:new RouteOverlay.Trip(b,end);
        draw(first,0xff102b6b,12);
        draw(first,Palette.color(map.getContext(),"route",PRIMARY),9);
        if(second!=null){
            draw(second,0xff152135,7);
            draw(second,Palette.color(map.getContext(),"alternate",ALTERNATE),4);
        }
        marker(first.points.get(0),0xff368eff);
        marker(end,0xffed3761);
        layers.add(stops);
        map.getLayerManager().getLayers().add(stops);
        stops.markers(new Itinerary(a));
    }
    void addAlternative(LocalRoute route){
        if(route==null || same(first.route,route) || second!=null)return;
        second=new RouteOverlay.Trip(route,first.target);
        draw(second,0xff332763,6);
        draw(second,Palette.color(map.getContext(),"alternate",ALTERNATE),4);
    }
    private void marker(LatLong point,int color){
        org.mapsforge.core.graphics.Paint fill=AndroidGraphicFactory.INSTANCE.createPaint();
        fill.setColor(color);
        org.mapsforge.map.layer.overlay.FixedPixelCircle dot=new org.mapsforge.map.layer.overlay.FixedPixelCircle(
                point,7*density,fill,RouteOverlay.stroke(0xffffffff,2*density));
        layers.add(dot);
        map.getLayerManager().getLayers().add(dot);
    }
    static boolean same(LocalRoute a,LocalRoute b){
        return Arrays.equals(a.lat,b.lat) && Arrays.equals(a.lon,b.lon);
    }
    private void draw(RouteOverlay.Trip trip,int color,int dp){
        Polyline line=new Polyline(RouteOverlay.stroke(color,dp*density),AndroidGraphicFactory.INSTANCE);
        line.setPoints(trip.points);
        layers.add(line);
        map.getLayerManager().getLayers().add(line);
    }
    void fit(){
        if(layers.isEmpty() || map.getWidth()==0 || map.getHeight()==0)return;
        List<LatLong> points=new ArrayList<>(first.points);
        if(second!=null)points.addAll(second.points);
        BoundingBox box=new BoundingBox(points);
        Dimension size=new Dimension(Math.max(1,map.getWidth()-(int)(64*density)),
                Math.max(1,map.getHeight()-(int)(64*density)));
        int zoom=LatLongUtils.zoomForBounds(size,box,map.getModel().displayModel.getTileSize());
        map.getModel().mapViewPosition.setMapPosition(new MapPosition(box.getCenterPoint(),
                (byte)Math.max(1,Math.min(18,zoom))),false);
    }
    void close(){
        for(org.mapsforge.map.layer.Layer line:layers)map.getLayerManager().getLayers().remove(line);
        layers.clear();
        map.getLayerManager().redrawLayers();
    }
    int hit(float x,float y){
        LatLong p=map.getMapViewProjection().fromPixels(x,y);
        if(p==null)return -1;
        long world=MercatorProjection.getMapSize(map.getModel().mapViewPosition.getZoomLevel(),
                map.getModel().displayModel.getTileSize());
        double unit=density*MercatorProjection.calculateGroundResolution(p.latitude,world);
        return choose(distance(first.points,p)/unit,second==null?Double.POSITIVE_INFINITY:distance(second.points,p)/unit);
    }
    static int choose(double a,double b){
        if(Math.min(a,b)>24)return -1;
        if(Math.abs(a-b)<5)return -2;
        return a<b?0:1;
    }
    static double distance(List<LatLong> line,LatLong p){
        double best=Double.POSITIVE_INFINITY;
        for(int i=1;i<line.size();i++)best=Math.min(best,RoadNames.distance(p,line.get(i-1),line.get(i)));
        return best;
    }
}
