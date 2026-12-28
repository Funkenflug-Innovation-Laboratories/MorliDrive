package at.mlautner.morlidrive;

import android.app.Activity;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;
import org.mapsforge.core.graphics.Paint;
import org.mapsforge.core.graphics.Style;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.layer.GroupLayer;
import org.mapsforge.map.layer.Layers;
import org.mapsforge.map.layer.overlay.FixedPixelCircle;
import org.mapsforge.map.layer.overlay.Polyline;

final class DriveMap extends FrameLayout {
    private final String revision;
    private MapView raster;
    private org.mapsforge.map.android.view.MapView vector;
    private MapScene scene;
    private CenterButton center;
    private boolean follow = true, userZoom;
    private TripEngine.Fix last;
    private final GroupLayer trail = new GroupLayer();
    private long trailRevision=-1;
    private int consumed;
    private Paint trailPaint;
    private int shownStops;
    private RouteOverlay route;
    private Polyline segment;
    private GroupLayer marks;

    DriveMap(Activity activity, boolean full, boolean offlineOnly) {
        super(activity);
        MapPacks packs = new MapPacks(activity);
        revision = OfflineBasemap.revision(packs);
        if (!revision.isEmpty()) {
            vector = OfflineBasemap.create(activity);
            vector.getModel().mapViewPosition.setZoomLevel((byte)13,false);
            if (OfflineBasemap.load(vector,packs,
                    file -> android.util.Log.w("MorliDrive","Karte unlesbar: "+file.getName())) == 0) {
                vector.destroyAll();
                vector = null;
            }
        }
        if (vector == null) {
            raster = new MapView(activity);
            raster.setOfflineOnly(offlineOnly);
            addView(raster,-1,-1);
            return;
        }
        vector.setTag("cockpit-offline-map");
        vector.setContentDescription("Offline-Karte · Mapsforge");
        scene=new MapScene(vector);
        addView(scene,-1,-1);
        DriveUi ui = new DriveUi(activity);
        TextView credit = ui.text("© OpenStreetMap-Mitwirkende · ODbL · Mapsforge",10,DriveUi.TEXT);
        credit.setBackgroundColor(0xdd09121e);
        credit.setPadding(ui.dp(6),ui.dp(2),ui.dp(6),ui.dp(2));
        addView(credit,new LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.START));
        MapControls.Drag drag = new MapControls.Drag();
        vector.setOnTouchListener((v,e)->{
            if(e.getPointerCount()>1)userZoom=true;
            drag.touch(v,e,follow,()->setFollow(false),()->{
                if(vector!=null && v.isAttachedToWindow())followGps();
            });
            scene.gesture(e,follow,this::followGps);
            return false;
        });
        Paint blue = paint(0xffad43d2);
        blue.setStyle(Style.STROKE);
        blue.setStrokeWidth(ui.dp(4));
        trailPaint=blue;
        Layers layers = vector.getLayerManager().getLayers();
        layers.add(trail);
        route=new RouteOverlay(vector);
    }

    boolean packsChanged() {
        return !revision.equals(OfflineBasemap.revision(new MapPacks(getContext())));
    }

    private Paint paint(int color) {
        Paint p = AndroidGraphicFactory.INSTANCE.createPaint();
        p.setColor(color);
        return p;
    }

    void setMarks(JSONArray values) {
        if (raster!=null) { raster.setMarks(values); return; }
        GroupLayer next = new GroupLayer();
        Paint radar=paint(0xffffcc83), hazard=paint(0xffed4444), parking=paint(0xff12ad78);
        int radius = 6;
        for (int i=0;i<values.length();i++) {
            JSONObject item = values.optJSONObject(i);
            if (item==null) continue;
            double lat=item.optDouble("lat"), lon=item.optDouble("lon");
            if (!(Math.abs(lat)<=85.05112878 && Math.abs(lon)<=180)) continue;
            String kind=item.optString("kind");
            Paint color="Radar".equals(kind) ? radar : "Gefahr".equals(kind) ? hazard : parking;
            next.layers.add(new FixedPixelCircle(new LatLong(lat,lon),radius,color,null));
        }
        Layers layers=vector.getLayerManager().getLayers();
        if (marks!=null) layers.remove(marks,false);
        marks=next;
        layers.add(3,marks);
    }

    void attachCenter(FrameLayout frame, Runnable request) {
        if (raster!=null) { raster.attachCenter(frame,request); return; }
        center=CenterButton.attach(frame,()->{ followGps(); request.run(); });
        center.setSelected(follow);
    }

    private void setFollow(boolean enabled) {
        follow=enabled;
        scene.orient(follow);
        if (center!=null) center.setSelected(enabled);
    }

    void focus(double lat,double lon) {
        if (raster!=null) { raster.focus(lat,lon); return; }
        setFollow(false);
        vector.setCenter(new LatLong(lat,lon));
        if (!userZoom) vector.getModel().mapViewPosition.setZoomLevel((byte)16,false);
    }

    void followGps() {
        if (raster!=null) { raster.followGps(); return; }
        setFollow(true);
        if (last!=null) vector.setCenter(new LatLong(last.lat,last.lon));
    }

    void update(TripEngine.Fix fix,boolean driving) {
        if (raster!=null) { raster.update(fix,driving); return; }
        boolean visible=RouteOverlay.active==null && NavTools.prefs(getContext()).getBoolean("trail",false);
        if(trail.isVisible()!=visible)trail.setVisible(visible);
        if(visible)updateTrail();
        route.sync();
        if(RouteOverlay.active!=null && RouteOverlay.active.route.passed!=shownStops){
            shownStops=RouteOverlay.active.route.passed;route.markers(new Itinerary(RouteOverlay.active.route));
        }
        if(scene.estimate(fix,follow))return;
        if (fix==null || (last!=null && last.mono==fix.mono)) return;
        LatLong here=new LatLong(fix.lat,fix.lon);
        scene.locate(follow,here);
        // Only one writer for the initial zoom. Mapsforge's asynchronous animator
        // can otherwise overwrite the scale selected by the first GPS fix.
        if (follow && last==null && !userZoom && !NavTools.prefs(getContext()).getBoolean("zoom",true))
            vector.getModel().mapViewPosition.setZoomLevel((byte)16,false);
        scene.move(fix,follow,here);
        last=fix;
    }

    private void updateTrail(){
        TripTrail track=DriveService.trail;
        if(trailRevision==track.revision() && consumed==track.size())return;
        synchronized(trail){
            if(trailRevision!=track.revision()){
                trail.layers.clear();
                segment=null;
                consumed=0;
                trailRevision=track.revision();
            }
            while(consumed<track.size()){
                if(track.startsSegment(consumed)){
                    segment=new Polyline(trailPaint,AndroidGraphicFactory.INSTANCE);
                    segment.setDisplayModel(vector.getModel().displayModel);
                    trail.layers.add(segment);
                }
                // Bulk append after a tab switch, avoiding repeated copies of the line.
                ArrayList<LatLong> batch=new ArrayList<>();
                do{
                    TripEngine.Fix p=track.get(consumed++);
                    batch.add(new LatLong(p.lat,p.lon));
                }while(consumed<track.size() && !track.startsSegment(consumed));
                segment.addPoints(batch);
            }
        }
        trail.requestRedraw();
    }

    void zoom(int step) {
        if (raster!=null) { raster.zoom(step); return; }
        scene.manualZoom();
        userZoom=true;
        int level=vector.getModel().mapViewPosition.getZoomLevel()+step;
        vector.setZoomLevel((byte)Math.max(0,Math.min(20,level)));
    }

    void release() {
        if (vector!=null) {
            vector.destroyAll();
            vector=null;
        }
    }
}
