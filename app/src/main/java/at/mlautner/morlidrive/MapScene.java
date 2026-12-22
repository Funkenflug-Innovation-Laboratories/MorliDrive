package at.mlautner.morlidrive;

import android.app.AlertDialog;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.hardware.*;
import android.view.*;
import android.widget.*;
import org.mapsforge.core.model.Rotation;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.map.android.rendertheme.AssetsRenderTheme;
import org.mapsforge.map.android.view.MapView;
import org.mapsforge.map.layer.renderer.TileRendererLayer;
import org.mapsforge.map.rendertheme.internal.MapsforgeThemes;

final class MapScene extends FrameLayout implements SensorEventListener {
    private final MapView map;
    private final SharedPreferences prefs;
    private final SensorManager sensors;
    private final Sensor light;
    private final TileRendererLayer renderer;
    private final BuildingLayer buildings;
    private final VehicleArrow arrow;
    private boolean dark, listening, tilted, selecting;
    void picking(boolean value){
        selecting=value;
        configure();
    }
    private float rotation;
    private boolean tracking;
    private Boolean pending;
    private final Runnable switchLight=()->{
        if (pending!=null) setNight(pending);
        pending=null;
    };

    static SharedPreferences settings(Context context) {
        return context.getSharedPreferences("map_scene",Context.MODE_PRIVATE);
    }

    static boolean initialNight(Context context) {
        SharedPreferences p=settings(context);
        int mode=p.getInt("mode",0);
        return mode==2 || (mode==0 && p.getBoolean("lastNight",false));
    }

    static void options(Context context) {
        SharedPreferences p=settings(context);
        DriveUi ui=new DriveUi(context);
        LinearLayout box=ui.column();
        box.setPadding(ui.dp(16),ui.dp(8),ui.dp(16),ui.dp(16));
        box.setBackgroundColor(DriveUi.BACKGROUND);
        ScrollView scroll=new ScrollView(context);
        scroll.addView(box);
        AlertDialog dialog=new DriveDialog(context).setView(scroll).create();
        ui.add(box,ui.title("Kartenansicht",20,DriveUi.TEXT));
        ui.add(box,ui.text("Ausrichtung bei GPS-Nachführung",14,DriveUi.TEXT));
        boolean north=p.getBoolean("northUp",false);
        for(int i=0;i<2;i++){
            boolean fixed=i==1;
            String name=fixed ? "Pfeil dreht · Norden oben" : "Karte dreht · Fahrtrichtung oben";
            ui.add(box,ui.button(name,DriveUi.GREEN,north==fixed,()->{
                p.edit().putBoolean("northUp",fixed).apply();
                dialog.dismiss();
            }));
        }
        ui.add(box,ui.text("Beleuchtung",14,DriveUi.TEXT));
        String[] names={"Automatisch · Lichtsensor","Tag","Nacht"};
        for (int i=0;i<names.length;i++) {
            int mode=i;
            ui.add(box,ui.button(names[i],DriveUi.BLUE,p.getInt("mode",0)==i,()->{
                p.edit().putInt("mode",mode).apply();
                dialog.dismiss();
            }));
        }
        boolean tilt=p.getBoolean("tilt",true);
        ui.action(box,tilt ? "Zur flachen Ansicht" : "Zur Schrägansicht",DriveUi.GREEN,()->{
            p.edit().putBoolean("tilt",!tilt).apply();
            dialog.dismiss();
        });
        dialog.show();
    }

    MapScene(MapView vector) {
        super(vector.getContext());
        map=vector;
        dark=initialNight(getContext());
        prefs=settings(getContext());
        sensors=getContext().getSystemService(SensorManager.class);
        light=sensors==null ? null : sensors.getDefaultSensor(Sensor.TYPE_LIGHT);
        if (map.getLayerManager().getLayers().size()>0) {
            renderer=(TileRendererLayer)map.getLayerManager().getLayers().get(0);
            buildings=new BuildingLayer(renderer.getMapDataStore());
            buildings.dark=dark;
            map.getLayerManager().getLayers().add(buildings);
        } else { renderer=null; buildings=null; }
        addView(map,-1,-1);
        arrow=new VehicleArrow(getContext());
        int side=new DriveUi(getContext()).dp(56);
        arrow.setVisibility(GONE);
        addView(arrow,side,side);
        map.getMapScaleBar().setVisible(false);
    }

    private final SharedPreferences.OnSharedPreferenceChangeListener changed=(prefs,key)->{ if (!"lastNight".equals(key)) configure(); };

    private void configure() {
        stopSensor();
        tilted=!selecting && prefs.getBoolean("tilt",true);
        arrow.pitch(tilted);
        orient(tracking);
        if (buildings!=null) { buildings.raised=tilted; buildings.requestRedraw(); }
        requestLayout();
        int mode=prefs.getInt("mode",0);
        if (mode!=0) setNight(mode==2);
        else if (light!=null && isShown()) listening=sensors.registerListener(this,light,SensorManager.SENSOR_DELAY_NORMAL);
        if (mode==0 && (light==null || (isShown() && !listening))) {
            int ui=getResources().getConfiguration().uiMode;
            setNight((ui & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES);
        }
    }

    private void stopSensor() {
        if (listening) sensors.unregisterListener(this);
        listening=false;
        pending=null;
        removeCallbacks(switchLight);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnPreDrawListener(placeArrow);
        prefs.registerOnSharedPreferenceChangeListener(changed);
        configure();
    }

    @Override protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnPreDrawListener(placeArrow);
        prefs.unregisterOnSharedPreferenceChangeListener(changed);
        stopSensor();
        super.onDetachedFromWindow();
    }

    @Override public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        if (visible) configure(); else stopSensor();
    }

    @Override public void onAccuracyChanged(Sensor sensor,int accuracy) {}
    @Override public void onSensorChanged(SensorEvent event) {
        if (!listening || event.values[0]<0) return;
        boolean next=MapMode.desired(dark,event.values[0]);
        if (next==dark) {
            pending=null;
            removeCallbacks(switchLight);
        } else if (pending==null) {
            pending=next;
            postDelayed(switchLight,MapMode.DELAY);
        }
    }

    private void setNight(boolean value) {
        if (prefs.getInt("mode",0)==0 && prefs.getBoolean("lastNight",false)!=value)
            prefs.edit().putBoolean("lastNight",value).apply();
        if (renderer==null || dark==value) return;
        dark=value;
        buildings.dark=dark;
        // Force Mapsforge to paint the entire tile, including reused bitmap backgrounds.
        map.getModel().displayModel.setBackgroundColor(dark ? 0xff091b34 : 0xffeeeeef);
        org.mapsforge.map.rendertheme.rule.RenderThemeFuture previous=renderer.getRenderThemeFuture();
        renderer.setXmlRenderTheme(dark ? new AssetsRenderTheme(getResources().getAssets(),"","night.xml")
                : MapsforgeThemes.DEFAULT);
        renderer.getTileCache().purge();
        if (previous!=null) previous.decrementRefCount();
        renderer.requestRedraw();
    }

    private LatLong vehicle;
    private final float[] pixel=new float[2];
    private final ViewTreeObserver.OnPreDrawListener placeArrow=this::projectArrow;

    void locate(boolean follow,LatLong here){
        if(!here.equals(vehicle)){
            vehicle=here;
            if(!follow)invalidate();
        }
        orient(follow);
    }

    void orient(boolean follow) {
        tracking=follow && !selecting;
        double bearing=DriveService.heading;
        boolean north=prefs.getBoolean("northUp",false);
        // Keep the frame still while the user is exploring the map.
        float degrees=north || selecting ? 0 : tracking ? -MapMode.course(true,bearing) : rotation;
        arrow.course(MapMode.course(true,bearing)+degrees);
        if(rotation!=degrees){
            rotation=degrees;
            rotateMap();
        }
        arrow.setContentDescription(Double.isFinite(bearing) ? "GPS-Fahrtrichtung" : "GPS-Position");
        arrow.setVisibility(vehicle!=null ? VISIBLE : INVISIBLE);
        projectArrow();
    }

    // Follow map animations even between GPS fixes. Mapsforge applies rotation,
    // the Android view matrix adds perspective and scaling.
    private boolean projectArrow(){
        if(vehicle==null || !isShown())return true;
        if(tracking){
            arrow.setTranslationX(0);
            arrow.setTranslationY(0);
            arrow.setAlpha(1f);
            return true;
        }
        org.mapsforge.core.model.Point p=map.getMapViewProjection().toPixels(vehicle,true);
        if(p==null || p.x<0 || p.y<0 || p.x>map.getWidth() || p.y>map.getHeight()){
            arrow.setAlpha(0f);
            return true;
        }
        pixel[0]=(float)p.x;
        pixel[1]=(float)p.y;
        map.getMatrix().mapPoints(pixel);
        arrow.setTranslationX(map.getLeft()+pixel[0]-arrow.getLeft()-arrow.getWidth()/2f);
        arrow.setTranslationY(map.getTop()+pixel[1]-arrow.getTop()-arrow.getHeight()/2f);
        arrow.setAlpha(1f);
        return true;
    }

    private void rotateMap() {
        if (map.getWidth()>0) map.rotate(new Rotation(rotation,map.getWidth()/2f,map.getHeight()/2f));
    }

    @Override protected void onMeasure(int widthSpec,int heightSpec) {
        super.onMeasure(widthSpec,heightSpec);
        if (tilted) map.measure(MeasureSpec.makeMeasureSpec(getMeasuredWidth(),MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.round(getMeasuredHeight()*1.55f),MeasureSpec.EXACTLY));
    }

    @Override protected void onLayout(boolean changed,int left,int top,int right,int bottom) {
        int w=right-left,h=bottom-top;
        int cy=tilted && !prefs.getBoolean("northUp",false) ? Math.round(h*.60f) : h/2;
        int mh=map.getMeasuredHeight();
        map.layout(0,cy-mh/2,w,cy-mh/2+mh);
        map.setPivotX(w/2f);
        map.setPivotY(mh/2f);
        map.setCameraDistance(Math.max(1,h)*3f*getResources().getDisplayMetrics().densityDpi/72f);
        map.setRotationX(tilted ? 38 : 0);
        map.setScaleX(tilted ? 1.30f : 1);
        map.setScaleY(tilted ? 1.30f : 1);
        int r=arrow.getLayoutParams().width/2;
        arrow.layout(w/2-r,cy-r,w/2+r,cy+r);
        if (changed || rotation!=0) rotateMap();
    }
}
