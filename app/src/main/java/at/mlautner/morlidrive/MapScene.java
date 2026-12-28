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
    private final MountCompass compass;
    private final TileRendererLayer renderer;
    private final BuildingLayer buildings;
    private final VehicleArrow arrow;
    private final TextView street;
    private final RouteRibbon ribbon;
    private double override=Double.NaN;
    private LocalRoute preview;

    void clearDisplay(){
        stopPan();
        camera.clear();hasBearing=false;
        compass.tunnelCourse=Double.NaN;
        preview=null;previewGuidance=null;
        vehicle=null;arrow.setVisibility(INVISIBLE);
        override=Double.NaN;
        lastMono=-1;
        ribbon.setVisibility(GONE);
        street.setVisibility(GONE);
        roadGeneration++;
    }
    private Guidance previewGuidance;
    void replay(LocalRoute route,RouteMotion motion,Guidance guidance){
        previewGuidance=guidance;
        preview=route;
        plot(motion,true,null);
    }
    boolean estimate(TripEngine.Fix f,boolean follow){
        RouteOverlay.Trip active=RouteOverlay.active;
        RouteMotion motion=active==null?null:active.estimate;
        compass.tunnelCourse=motion!=null && motion.fix.kmh>=2?motion.heading:Double.NaN;
        if(motion!=null){
            plot(motion,follow,active.estimation());
            return true;
        }
        if(Double.isFinite(override)){
            vehicle=null;
            arrow.setVisibility(INVISIBLE);
            lastMono=-1;
        }
        override=Double.NaN;
        if(active==null || f==null || android.os.SystemClock.elapsedRealtime()-f.mono>=3000){
            if(active!=null && active.guidance!=null)ribbon.render(active.route,active.guidance,f,active.estimation());
            else ribbon.setVisibility(GONE);
            if(f==null || android.os.SystemClock.elapsedRealtime()-f.mono>=3000)street.setVisibility(GONE);
        }
        return false;
    }
    private void plot(RouteMotion m,boolean follow,String status){
        override=status==null?m.heading:compass.heading(m.heading);
        LatLong point=new LatLong(m.fix.lat,m.fix.lon);
        locate(follow,point);
        move(m.fix,follow,point);
        if(status!=null){
            LocalRoute r=RouteOverlay.active.route;
            ribbon.render(r,new Guidance(r,m.fix,m.segment),m.fix,status);
        }
    }
    private long manualUntil,zoomAt,lastMono=-1,roadGeneration;
    // ValueAnimator already samples once per display frame, including at 120 Hz.
    private android.animation.ValueAnimator pan;
    private int appliedWidth,appliedHeight;
    private float appliedAngle=Float.NaN;
    private void stopPan(){
        if(pan!=null){pan.cancel();pan=null;}
    }
    private void panTo(LatLong from,LatLong to){
        stopPan();
        int duration=MotionOptions.pan(getContext());
        if(duration==0 || !android.animation.ValueAnimator.areAnimatorsEnabled()){map.setCenter(to);return;}
        pan=android.animation.ValueAnimator.ofFloat(0,1);
        pan.setDuration(duration);
        pan.setInterpolator(new android.view.animation.LinearInterpolator());
        pan.addUpdateListener(v->{
            if(touching || !tracking || selecting)return;
            double t=(float)v.getAnimatedValue();

            map.setCenter(new LatLong(from.latitude+t*(to.latitude-from.latitude),
                    from.longitude+t*(to.longitude-from.longitude)));
        });
        pan.start();
    }
    private boolean touching;
    private boolean spinning;
    private long spinFrame;
    private int turnMillis;
    private final Axis mapAxis=new Axis(),pointerAxis=new Axis();
    // Exact critically damped step. Keep angular velocity when another fix
    // arrives mid-turn, and always take the shortest path across north.
    static final class Axis {
        float speed;
        float step(float angle,float target,float seconds,int duration){
            float delta=arc(angle,target);
            if(duration<=0 || Math.abs(delta)<.015f && Math.abs(speed)<.25f){speed=0;return target;}
            float omega=6000f/duration;
            if(delta*speed<0)speed=0;
            float v=Math.copySign(Math.min(Math.abs(speed),omega*Math.abs(delta)),delta);
            float k=v-omega*delta;
            float decay=(float)Math.exp(-omega*seconds);
            speed=(v-omega*k*seconds)*decay;
            return angle+delta+(-delta+k*seconds)*decay;
        }
    }
    private void stopSpin(){
        if(spinning)Choreographer.getInstance().removeFrameCallback(turnFrame);
        spinning=false;
        mapAxis.speed=pointerAxis.speed=0;
    }
    // Use the display timestamp instead of measuring how late the UI thread ran.
    static float frameSeconds(long previous,long now){
        return Math.min(.1f,Math.max(0L,now-previous)*1e-9f);
    }
    private final Choreographer.FrameCallback turnFrame=new Choreographer.FrameCallback(){
        @Override public void doFrame(long now){
            if(!spinning)return;
            float dt=frameSeconds(spinFrame,now);
            spinFrame=Math.max(spinFrame,now);
            float next=mapAxis.step(rotation,targetRotation,dt,turnMillis);
            float pointer=pointerAxis.step(arrowCourse,targetCourse,dt,turnMillis);
            if(Math.abs(arc(next,targetRotation))+Math.abs(arc(pointer,targetCourse))<.02f){
                stopSpin();applyDirection(targetRotation,targetCourse);
            }else{
                applyDirection(next,pointer);
                Choreographer.getInstance().postFrameCallback(this);
            }
        }
    };
    private float arrowCourse,targetCourse,targetRotation;
    private boolean hasDirection,hasBearing;
    private final MapMode.Camera camera=new MapMode.Camera();
    private Runnable returnToGps;
    // A follow-mode pinch has exactly one pivot: the accepted camera center.
    // Keep Mapsforge from dragging it to the fingers and snapping it back later.
    private boolean beganFollowing,pinching;
    private Runnable resumeFollow;
    private LatLong pinchCenter;
    private double initialSpan;
    private int initialLevel;
    private double pinchZoom;
    void onRestoreFollow(Runnable restore){resumeFollow=restore;}
    static double scaleZoom(int initial,double span,double base){
        if(base<1 || span<1)return initial;
        return Math.max(0,Math.min(20,initial+Math.log(span/base)/Math.log(2)));
    }
    private static double span(MotionEvent e){
        return Math.hypot(e.getX(1)-e.getX(0),e.getY(1)-e.getY(0));
    }
    void zoomBy(int steps){
        manualZoom();
        org.mapsforge.map.model.MapViewPosition pos=map.getModel().mapViewPosition;
        pos.setPivot(null);
        pos.setZoomLevel((byte)Math.max(0,Math.min(20,pos.getZoomLevel()+steps)),false);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        int action=event.getActionMasked();
        org.mapsforge.map.model.MapViewPosition pos=map.getModel().mapViewPosition;
        if(action==MotionEvent.ACTION_DOWN){
            beganFollowing=tracking && !selecting;
            pinchCenter=pos.getCenter();
        }
        if(!pinching && beganFollowing && !selecting && action==MotionEvent.ACTION_POINTER_DOWN && event.getPointerCount()==2){
            MotionEvent cancel=MotionEvent.obtain(event);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
            if(returnToGps!=null)removeCallbacks(returnToGps);
            if(!tracking && resumeFollow!=null)resumeFollow.run();
            manualZoom();stopSpin();
            touching=pinching=true;
            initialSpan=Math.max(1,span(event));
            initialLevel=pos.getZoomLevel();
            pinchZoom=initialLevel;
            pos.setPivot(null);
            pos.setMapPosition(new org.mapsforge.core.model.MapPosition(pinchCenter,(double)initialLevel,map.getMapRotation()),false);
        }
        if(!pinching)return super.dispatchTouchEvent(event);
        if(action==MotionEvent.ACTION_MOVE && event.getPointerCount()==2){
            pinchZoom=scaleZoom(initialLevel,span(event),initialSpan);
            pos.setScaleFactorAdjustment(Math.pow(2,pinchZoom-initialLevel));
        }
        if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL){
            pinching=touching=beganFollowing=false;
            manualZoom();
            pos.setPivot(null);
            pos.setMapPosition(new org.mapsforge.core.model.MapPosition(pinchCenter,(double)Math.round(pinchZoom),map.getMapRotation()),false);
            map.getLayerManager().redrawLayers();
            orient(tracking);
        }
        return true;
    }
    void manualZoom(){stopPan();manualUntil=android.os.SystemClock.elapsedRealtime()+30000;}
    void gesture(MotionEvent event,boolean follow,Runnable center){
        int action=event.getActionMasked();
        if(returnToGps!=null)removeCallbacks(returnToGps);
        if(action==MotionEvent.ACTION_DOWN){stopPan();stopSpin();}
        if(event.getPointerCount()>1)manualZoom();
        touching=action!=MotionEvent.ACTION_UP && action!=MotionEvent.ACTION_CANCEL;
        if(!touching && !follow && !selecting && NavTools.prefs(getContext()).getBoolean("center",true)){
            returnToGps=()->{
                if(!tracking && !selecting && isShown() && hasWindowFocus() &&
                        NavTools.prefs(getContext()).getBoolean("center",true))center.run();
            };
            postDelayed(returnToGps,1000L*NavTools.prefs(getContext()).getInt("delay",15));
        }
    }

    static LatLong zoomCenter(boolean first,LatLong center,LatLong fix){
        return first?fix:center;
    }
    static int autoLevel(double speed,int turn){
        if(turn>=0 && turn<55 && speed<45)return 18;
        if(turn>=0 && turn<130)return 17;
        if(turn>=0 && turn<370)return 16;
        return speed>=95?14:speed>=58?15:16;
    }
    // Avoid repeatedly invalidating the entire tile set near a speed threshold.
    static int stableZoom(int current,double speed,int turn){
        int next=autoLevel(speed,turn);
        if(next==current || Math.abs(next-current)>1)return next;
        if(current==14 && next==15 && speed>=90 && (turn<0 || turn>=370))return current;
        if(current==15 && next==16 && speed>=53 && (turn<0 || turn>=370))return current;
        if(current==18 && next==17 && turn>=0 && turn<65 && speed<50)return current;
        if(current==17 && next==16 && turn>=130 && turn<155)return current;
        return next;
    }
    void move(TripEngine.Fix fix,boolean follow,LatLong here){
        if(lastMono==fix.mono)return;
        long now=android.os.SystemClock.elapsedRealtime();
        boolean first=lastMono<0;
        lastMono=fix.mono;
        SharedPreferences options=NavTools.prefs(getContext());
        RouteOverlay.Trip trip=RouteOverlay.active;
        LocalRoute route=preview!=null?preview:trip==null?null:trip.route;
        Guidance g=route==null?null:preview!=null?previewGuidance:Guidance.at(route,fix);
        if(!selecting)ribbon.render(route,g,fix,null);
        double heading=Double.isFinite(override)?override:DriveService.heading;
        LatLong projected=Route99.snap(route,g,fix,heading);
        if(projected!=null && follow && !selecting && !touching){here=projected;vehicle=here;}
        if(follow && !touching && !selecting && renderer instanceof AheadTiles && isShown())
            ((AheadTiles)renderer).ahead(map,here,heading,fix.kmh,now);
        if(buildings!=null){
            long gen=++roadGeneration;
            buildings.minimal=dark && options.getBoolean("simpleNight",false);
            boolean showName=options.getBoolean("roads",true) && !buildings.minimal;
            if((showName || g!=null && options.getBoolean("voice",true)) && fix.accuracy<=25){
                LatLong next=g!=null && g.gap<35?RoadNames.after(route,g.next):null;
                buildings.roads(here,next,Double.NaN,(name,streetAfter)->post(()->{
                    if(g!=null && !streetAfter.isEmpty() && !g.end)route.streets.put(g.next,streetAfter);
                    if(gen!=roadGeneration)return;
                    DriveUi.updateText(street,name);
                    street.setVisibility(!showName||name.isEmpty()||selecting?GONE:VISIBLE);
                }));
            }else street.setVisibility(GONE);
        }
        if(!follow || touching || selecting || !isAttachedToWindow())return;
        // Filter the actual camera target, including the optional projection on the route.
        if(!Double.isFinite(override)){
            TripEngine.Fix target=projected==null?fix:new TripEngine.Fix(fix.mono,fix.wall,
                    here.latitude,here.longitude,fix.kmh,fix.accuracy);
            if(!camera.accept(target,heading))return;
        }else camera.clear();
        LatLong from=map.getModel().mapViewPosition.getCenter();
        int turn=g!=null && g.gap<=65?g.meters:-1;
        if(now>=manualUntil && !map.getModel().mapViewPosition.animationInProgress() && options.getBoolean("zoom",true) && (first || now-zoomAt>=3500)){
            int level=stableZoom(map.getModel().mapViewPosition.getZoomLevel(),fix.kmh,turn);
            if(level!=map.getModel().mapViewPosition.getZoomLevel()){
                stopPan();
                map.getModel().mapViewPosition.setMapPosition(
                        new org.mapsforge.core.model.MapPosition(zoomCenter(first,from,here),(double)level,map.getMapRotation()),false);
                zoomAt=now;
                if(first)return;
            }
        }
        double shift=LocalRoute.distance(from.latitude,from.longitude,here.latitude,here.longitude);
        if(!first && fix.kmh<3 && shift<Math.min(10,fix.accuracy))return;
        if(first || shift>150){stopPan();map.setCenter(here);}
        else if(shift>.4)panTo(from,here);
    }

    private void direction(float mapAngle,float course,boolean animate){
        targetRotation=mapAngle;targetCourse=course;
        turnMillis=MotionOptions.turn(getContext());
        if(!animate || !hasDirection || turnMillis==0 || !android.animation.ValueAnimator.areAnimatorsEnabled()){
            stopSpin();applyDirection(mapAngle,course);
        }else if(!spinning && Math.abs(arc(rotation,mapAngle))+Math.abs(arc(arrowCourse,course))>.05f){
            spinFrame=System.nanoTime();
            spinning=true;
            Choreographer.getInstance().postFrameCallback(turnFrame);
        }
        hasDirection=true;
    }
    static float arc(float a,float b){return ((b-a)%360+540)%360-180;}
    private void applyDirection(float angle,float course){
        arrowCourse=course%360;
        arrow.course(arrowCourse);
        if(rotation!=angle%360){rotation=angle%360;rotateMap();}
    }
    private boolean dark, listening, tilted, selecting;
    void picking(boolean value){
        if(returnToGps!=null)removeCallbacks(returnToGps);
        selecting=value;
        if(value)ribbon.setVisibility(GONE);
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
        MountCompass.controls(context,ui,box,dialog::dismiss);
        ui.add(box,ui.text("Beleuchtung",14,DriveUi.TEXT));
        String[] names={"Automatisch · Lichtsensor","Tag","Nacht"};
        for (int i=0;i<names.length;i++) {
            int mode=i;
            ui.add(box,ui.button(names[i],DriveUi.BLUE,p.getInt("mode",0)==i,()->{
                p.edit().putInt("mode",mode).apply();
                dialog.dismiss();
            }));
        }
        ui.action(box,"Neigung · "+p.getInt("angle",38)+"°",DriveUi.BLUE,()->{
            dialog.dismiss();
            new DriveDialog(context).setTitle("Kartenneigung").setItems(new String[]{"20°","30°","38°","45°"},
                    (d,i)->p.edit().putInt("angle",new int[]{20,30,38,45}[i]).putBoolean("tilt",true).apply()).show();
        });
        boolean tilt=p.getBoolean("tilt",true);
        ui.action(box,tilt ? "Zur flachen Ansicht" : "Zur Schrägansicht",DriveUi.GREEN,()->{
            p.edit().putBoolean("tilt",!tilt).apply();
            dialog.dismiss();
        });
        ui.action(box,Edition.OBD?"Fahransicht und OBD":"Fahransicht",DriveUi.BLUE,()->{dialog.dismiss();NavTools.options(context);});
        dialog.show();
    }

    MapScene(MapView vector) {
        super(vector.getContext());
        map=vector;
        dark=initialNight(getContext());
        prefs=settings(getContext());
        compass=new MountCompass(getContext(),()->{
            if(tracking && !selecting && !touching && !Double.isFinite(override) && vehicle!=null)orient(true);
        });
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
        DriveUi ui=new DriveUi(getContext());
        street=ui.title("",14,DriveUi.TEXT);
        street.setBackground(ui.panel(0xed102840,12,DriveUi.BORDER));
        street.setPadding(ui.dp(10),ui.dp(5),ui.dp(10),ui.dp(5));
        street.setMaxLines(2);street.setEllipsize(android.text.TextUtils.TruncateAt.END);
        street.setVisibility(GONE);
        addView(street,-2,-2);
        ribbon=new RouteRibbon(getContext());addView(ribbon,-1,-2);
        map.getMapScaleBar().setVisible(false);
    }

    private final SharedPreferences.OnSharedPreferenceChangeListener changed=(prefs,key)->{ if (!"lastNight".equals(key)) configure(); };

    private void configure() {
        stopSensor();
        if(isAttachedToWindow() && isShown() && !selecting)compass.start();
        tilted=!selecting && prefs.getBoolean("tilt",true);
        arrow.angle=prefs.getInt("angle",38);arrow.pitch(tilted);arrow.invalidate();
        if(buildings!=null)buildings.pitch=arrow.angle;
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
        compass.stop();
        if (listening) sensors.unregisterListener(this);
        listening=false;
        pending=null;
        removeCallbacks(switchLight);
    }

    // LayerManager skips frameFinished while scale and zoom disagree. Allow
    // normal pinch/zoom transitions, then repair a stranded scale in place.
    static final class ZoomGuard {
        private long since=-1;
        private byte level;
        private double scale;
        boolean check(org.mapsforge.map.model.MapViewPosition position,boolean interacting,long now){
            if(interacting || !position.animationInProgress()){since=-1;return false;}
            byte z=position.getZoomLevel();
            double s=position.getScaleFactor();
            if(since<0 || z!=level || s!=scale){
                since=now;level=z;scale=s;return false;
            }
            if(now-since<1000)return false;
            position.setZoomLevel(z,false);
            since=-1;
            return true;
        }
    }
    private final ZoomGuard zoomGuard=new ZoomGuard();
    private final Runnable checkZoom=new Runnable(){
        public void run(){
            if(!isAttachedToWindow())return;
            if(zoomGuard.check(map.getModel().mapViewPosition,touching || !isShown(),android.os.SystemClock.uptimeMillis()))
                map.getLayerManager().redrawLayers();
            postDelayed(this,500);
        }
    };

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        postDelayed(checkZoom,500);
        getViewTreeObserver().addOnPreDrawListener(placeArrow);
        prefs.registerOnSharedPreferenceChangeListener(changed);
        configure();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(checkZoom);
        map.animate().cancel();map.setAlpha(1f);
        stopPan();
        stopSpin();
        if(returnToGps!=null)removeCallbacks(returnToGps);
        touching=false;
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
        map.animate().cancel();
        map.animate().alpha(.48f).setDuration(180).withEndAction(()->{
            if(!isAttachedToWindow()){map.setAlpha(1f);return;}
            changeTheme(value);
            map.animate().alpha(1f).setDuration(440).start();
        }).start();
    }
    private void changeTheme(boolean value){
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
        if(!follow || !tracking || selecting)camera.clear();
        tracking=follow && !selecting;
        if(!tracking)stopPan();
        double bearing=Double.isFinite(override)?override:compass.heading(DriveService.heading);
        boolean north=prefs.getBoolean("northUp",false);
        // Keep the frame still while the user is exploring the map.
        float degrees=north || selecting ? 0 : tracking ? -MapMode.course(true,bearing) : rotation;
        // At launch or after a confirmed reversal, do not slide the map backwards
        // while a long 180-degree animation is catching up with the current bearing.
        float pointer=MapMode.course(true,bearing)+degrees;
        boolean largeTurn=Math.max(Math.abs(arc(rotation,degrees)),Math.abs(arc(arrowCourse,pointer)))>115;
        if(!touching){
            direction(degrees,pointer,tracking && hasBearing && !largeTurn);
            hasBearing=Double.isFinite(bearing);
        }
        if(selecting)street.setVisibility(GONE);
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
        int w=map.getWidth(),h=map.getHeight();
        if(w==0 || h==0 || (appliedWidth==w && appliedHeight==h && appliedAngle==rotation))return;
        appliedWidth=w;appliedHeight=h;appliedAngle=rotation;
        map.rotate(new Rotation(rotation,w/2f,h/2f));
    }

    @Override protected void onMeasure(int widthSpec,int heightSpec) {
        super.onMeasure(widthSpec,heightSpec);
        if(street.getVisibility()==VISIBLE)street.measure(MeasureSpec.makeMeasureSpec(Math.max(1,getMeasuredWidth()-new DriveUi(getContext()).dp(80)),MeasureSpec.AT_MOST),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
        if (tilted) map.measure(MeasureSpec.makeMeasureSpec(getMeasuredWidth(),MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.round(getMeasuredHeight()*1.37f),MeasureSpec.EXACTLY));
    }

    @Override protected void onLayout(boolean changed,int left,int top,int right,int bottom) {
        int w=right-left,h=bottom-top;
        int cy=tilted && !prefs.getBoolean("northUp",false) ? Math.round(h*.60f) : h/2;
        int mh=map.getMeasuredHeight();
        map.layout(0,cy-mh/2,w,cy-mh/2+mh);
        map.setPivotX(w/2f);
        map.setPivotY(mh/2f);
        map.setCameraDistance(Math.max(1,h)*3f*getResources().getDisplayMetrics().densityDpi/72f);
        map.setRotationX(tilted ? arrow.angle : 0);
        map.setScaleX(tilted ? 1.30f : 1);
        map.setScaleY(tilted ? 1.30f : 1);
        int r=arrow.getLayoutParams().width/2;
        arrow.layout(w/2-r,cy-r,w/2+r,cy+r);
        if(street.getVisibility()==VISIBLE){
            int d=new DriveUi(getContext()).dp(8),edge=h-d*3;
            street.layout(d,edge-street.getMeasuredHeight(),Math.min(w-d*9,d+street.getMeasuredWidth()),edge);
        }
        ribbon.layout(0,0,w,ribbon.getMeasuredHeight());
        rotateMap();
        if(renderer!=null && renderer.getTileCache() instanceof org.mapsforge.map.layer.cache.InMemoryTileCache){
            org.mapsforge.map.layer.cache.InMemoryTileCache cache=
                    (org.mapsforge.map.layer.cache.InMemoryTileCache)renderer.getTileCache();
            int capacity=cacheCapacity(w,mh,map.getModel().displayModel.getTileSize(),Runtime.getRuntime().maxMemory());
            if(capacity>cache.getCapacity())cache.setCapacity(capacity);
        }
    }

    static int cacheCapacity(int w,int h,int tile,long memory){
        int side=(int)Math.ceil(Math.hypot(w,h)*1.35/tile)+3;
        long budget=memory/5/(4L*tile*tile);
        // Large high-density tiles would otherwise never grow beyond the initial 48.
        if(memory>=(256L<<20) && tile<=704)budget=Math.max(budget,60);
        return (int)Math.max(48,Math.min(256,Math.min(budget,side*side)));
    }
}
