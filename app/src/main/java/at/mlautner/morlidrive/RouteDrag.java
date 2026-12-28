package at.mlautner.morlidrive;

import android.view.*;
import android.widget.*;
import java.util.*;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.core.util.MercatorProjection;
import org.mapsforge.map.android.view.MapView;
import org.mapsforge.map.layer.overlay.FixedPixelCircle;

/** Edits a copy of the proposed stops. The active itinerary changes only after routing succeeds. */
final class RouteDrag {
    interface Drop {void apply(Itinerary draft);}
    private final MapView map;
    private final RouteChoice shown;
    private final TextView label;
    private final Drop drop;
    private String summary;
    void summary(String s){summary=s;if(!editing)label.setText(s);}
    private final Button toggle;
    private final FixedPixelCircle pin;
    private final int slop;
    private float x,y;
    private boolean editing,cancelled;
    private int index=-1;
    private boolean moving;

    RouteDrag(MapView map,RouteChoice shown,TextView label,DriveUi ui,Drop drop){
        this.map=map;this.shown=shown;this.label=label;this.drop=drop;
        summary=label.getText().toString();
        slop=ViewConfiguration.get(map.getContext()).getScaledTouchSlop();
        toggle=ui.button(map.getContext().getString(R.string.nav_drag),DriveUi.BLUE,false,()->mode(!editing));
        toggle.setTextSize(13);toggle.setPadding(0,0,0,0);
        pin=new FixedPixelCircle(null,ui.dp(12),RouteOverlay.stroke(0xff29bdff,ui.dp(7)),
                RouteOverlay.stroke(0xffffffff,ui.dp(2)));
        map.getLayerManager().getLayers().add(pin);
    }
    Button button(){return toggle;}
    void preview(Itinerary draft){shown.stops.markers(draft);}
    void mode(boolean value){
        cancel();editing=value;
        toggle.setText(value?R.string.nav_done:R.string.nav_drag);
        label.setText(value?map.getContext().getString(R.string.nav_drag_help):summary);
    }
    boolean editing(){return editing;}
    void cancel(){
        index=-1;cancelled=true;pin.setLatLong(null);pin.requestRedraw();
    }
    void close(){cancel();map.getLayerManager().getLayers().remove(pin);}
    static int insertion(int segmentEnd,int[] stops){
        int n=0;
        while(n<stops.length && stops[n]<segmentEnd)n++;
        return n;
    }
    static int segment(List<LatLong> line,LatLong p){
        int end=1;double best=Double.POSITIVE_INFINITY;
        for(int i=1;i<line.size();i++){
            double d=RoadNames.distance(p,line.get(i-1),line.get(i));
            if(d<best){best=d;end=i;}
        }
        return end;
    }
    private void begin(LatLong point){
        LocalRoute r=shown.first.route;
        long world=MercatorProjection.getMapSize(map.getModel().mapViewPosition.getZoomLevel(),
                map.getModel().displayModel.getTileSize());
        double best=22*map.getResources().getDisplayMetrics().density*
                MercatorProjection.calculateGroundResolution(point.latitude,world);
        for(int i=0;i<r.via.size();i++){
            double[] v=r.via.get(i);
            double distance=LocalRoute.distance(point.latitude,point.longitude,v[0],v[1]);
            if(distance<best){index=i;best=distance;}
        }
        moving=index>=0;
        if(!moving){
            int hit=shown.hit(x,y);
            if(hit==-1){label.setText(R.string.nav_grab);return;}
            if(r.via.size()>=12){label.setText(R.string.nav_full);return;}
            RouteOverlay.Trip trip=hit==1?shown.second:shown.first;
            index=insertion(segment(trip.points,point),trip.route.viaIndices);
        }
        label.setText(map.getContext().getString(R.string.nav_move,index+1));
    }
    void touch(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_CANCEL || e.getPointerCount()!=1){cancel();return;}
        if(action==MotionEvent.ACTION_DOWN){
            cancel();cancelled=false;x=e.getX();y=e.getY();
            LatLong p=map.getMapViewProjection().fromPixels(x,y);
            if(p!=null)begin(p);
        }
        if(cancelled || index<0)return;
        LatLong p=map.getMapViewProjection().fromPixels(e.getX(),e.getY());
        if(p==null || e.getX()<0 || e.getX()>=map.getWidth() || e.getY()<0 || e.getY()>=map.getHeight()){
            cancel();return;
        }
        pin.setLatLong(p);pin.requestRedraw();
        if(action!=MotionEvent.ACTION_UP)return;
        int pos=index;cancel();
        Itinerary draft=new Itinerary(shown.first.route);
        if(Math.hypot(e.getX()-x,e.getY()-y)<=slop){
            if(moving){
                double[] old=draft.via.get(pos);
                PauseDialog.show(map.getContext(),pos+1,StopTime.minutes(old),minutes->{
                    draft.via.set(pos,StopTime.point(old[0],old[1],minutes));drop.apply(draft);
                },()->{draft.via.remove(pos);drop.apply(draft);});
            }
            else label.setText(R.string.nav_pull);
            return;
        }
        double[] target=StopTime.point(p.latitude,p.longitude,moving?StopTime.minutes(draft.via.get(pos)):0);
        if(moving)draft.via.set(pos,target);else draft.via.add(pos,target);
        drop.apply(draft);
    }
}
