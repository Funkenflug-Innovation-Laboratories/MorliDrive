package at.mlautner.morlidrive;

import java.util.*;
import org.mapsforge.core.graphics.Paint;
import org.mapsforge.core.graphics.Style;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.android.view.MapView;
import org.mapsforge.map.layer.overlay.Polyline;
import org.mapsforge.map.layer.overlay.FixedPixelCircle;

/** One in-memory trip shared by the cockpit, fullscreen and navigator. */
final class RouteOverlay {
    static final class Trip {
        final LocalRoute route;
        final LatLong target;
        final RouteMotion.Tunnel deadReckoning=new RouteMotion.Tunnel();
        RouteMotion estimate;
        Guidance guidance;
        long lastFix=-1,lastAttempt=-1;
        int off;
        LocalRoute.Job job;
        boolean arrived;
        boolean editing;
        String failure="";
        String estimation(){
            return estimate!=null?deadReckoning.label():"GPS fehlt · letzter Hinweis";
        }
        final List<LatLong> points=new ArrayList<>();
        Trip(LocalRoute route,LatLong target){
            this.route=route;
            this.target=target;
            for(int i=0;i<route.lat.length;i++)points.add(new LatLong(route.lat[i],route.lon[i]));
        }
    }
    static volatile Trip active;
    static List<LatLong> original=Collections.emptyList();
    private List<LatLong> drawn;
    private final Polyline track;
    void reference(List<LatLong> points){
        if(points==drawn)return;
        drawn=points;
        track.setPoints(points);
        track.requestRedraw();
    }
    private Trip displayed;
    private double trimmed=-1;
    private final JunctionLayer junctions=new JunctionLayer();
    private final Polyline edge,line;
    private final FixedPixelCircle flag;

    RouteOverlay(MapView map) {
        float density=map.getResources().getDisplayMetrics().density;
        track=new Polyline(stroke(Palette.color(map.getContext(),"track",0xffe055ef),4*density),AndroidGraphicFactory.INSTANCE);
        map.getLayerManager().getLayers().add(track);
        edge=new Polyline(stroke(0xff102b6b,9*density),AndroidGraphicFactory.INSTANCE);
        line=new Polyline(stroke(Palette.color(map.getContext(),"route",RouteChoice.PRIMARY),5.5f*density),AndroidGraphicFactory.INSTANCE);
        Paint dot=AndroidGraphicFactory.INSTANCE.createPaint();
        dot.setColor(0xffed3761);
        flag=new FixedPixelCircle(null,8,dot,stroke(0xffffffff,2*density));
        map.getLayerManager().getLayers().add(edge);
        map.getLayerManager().getLayers().add(line);
        map.getLayerManager().getLayers().add(junctions);
        map.getLayerManager().getLayers().add(flag);
        sync();
    }

    static Paint stroke(int color,float width){
        Paint pen=AndroidGraphicFactory.INSTANCE.createPaint();
        pen.setStyle(Style.STROKE);
        pen.setColor(color);
        pen.setStrokeWidth(width);
        return pen;
    }

    void markers(Itinerary plan){junctions.markers(plan);}
    void sync(){
        reference(original);
        show(active);
        if(active!=null)progress(active.guidance);
    }
    void progress(Guidance g){
        if(displayed==null || g==null || g.gap>30 || Math.abs(g.traveled-trimmed)<2)return;
        trimmed=g.traveled;
        RouteMotion here=new RouteMotion(displayed.route,trimmed,0,0);
        ArrayList<LatLong> tail=new ArrayList<>(displayed.points.size()-here.segment+1);
        tail.add(new LatLong(here.fix.lat,here.fix.lon));
        tail.addAll(displayed.points.subList(here.segment,displayed.points.size()));
        edge.setPoints(tail);line.setPoints(tail);junctions.first=here.segment;
        line.requestRedraw();
    }
    void show(Trip next){
        if(displayed==next)return;
        displayed=next;trimmed=-1;junctions.first=0;
        List<LatLong> points=next==null ? Collections.emptyList() : next.points;
        junctions.update(next==null ? null : next.route);
        edge.setPoints(points);
        line.setPoints(points);
        flag.setLatLong(next==null ? null : next.target);
        line.requestRedraw();
    }
}
