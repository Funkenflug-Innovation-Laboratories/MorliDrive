package at.mlautner.morlidrive;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.speech.tts.TextToSpeech;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.core.graphics.Paint;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.android.util.AndroidUtil;
import org.mapsforge.map.datastore.MultiMapDataStore;
import org.mapsforge.map.reader.MapFile;
import org.mapsforge.map.layer.overlay.Polyline;
import org.mapsforge.map.layer.overlay.FixedPixelCircle;
import org.mapsforge.map.rendertheme.internal.MapsforgeThemes;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class NavigationActivity extends Activity {
    private static final ExecutorService work=Executors.newSingleThreadExecutor();
    private static final AtomicBoolean downloading=new AtomicBoolean();
    private final Handler timer=new Handler(Looper.getMainLooper());
    private org.mapsforge.map.android.view.MapView map;
    private Polyline line;
    private FixedPixelCircle position,goal;
    private MapPacks packs;
    private TextView banner,detail;
    private final MapControls chrome = new MapControls();
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        chrome.touch(event);
        return super.dispatchTouchEvent(event);
    }
    private CenterButton centerButton;
    private TextToSpeech voice;
    private boolean ready,follow=true,busy,showProgress;
    private LatLong destination;
    private LocalRoute route;
    private long lastRecalc,lastFix;
    private int generation,lastSpoken=-1,off;
    private final Runnable tick=new Runnable(){
        public void run(){update();timer.postDelayed(this,1000);}
    };
    private static final int BLUE=0xff79d4ff;
    private void button(LinearLayout row,String title,int icon,int color,Runnable action){
        DriveUi ui = new DriveUi(this);
        Button b=ui.tile(title,icon,color,icon==R.drawable.ic_nav,action);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,ui.dp(54),1);
        int gap=ui.dp(3);
        lp.setMargins(gap,gap,gap,gap);
        row.addView(b,lp);
    }
    private TextView label(LinearLayout parent,int size,int color){
        TextView t=new TextView(this); t.setTextSize(size);t.setTextColor(color);
        t.setPadding(24,12,24,12);parent.addView(t,-1,-2);return t;
    }
    private Paint paint(int color){
        Paint p=AndroidGraphicFactory.INSTANCE.createPaint();p.setColor(color);return p;
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        AndroidGraphicFactory.createInstance(getApplication());
        packs=new MapPacks(this);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff0f172a);
        setContentView(root);
        LinearLayout row=new LinearLayout(this);root.addView(row,-1,-2);
        button(row,"Zurück",R.drawable.ic_back,DriveUi.TEXT,this::finish);
        button(row,"Ziel",R.drawable.ic_nav,DriveUi.BLUE,this::search);
        button(row,"Karten",R.drawable.ic_maps,DriveUi.GREEN,this::catalog);
        button(row,"Stopp",R.drawable.ic_stop,DriveUi.RED,this::stop);
        banner=label(root,20,0xffffffff);banner.setText("Morli Navi · Offline");
        detail=label(root,14,BLUE);
        try{packs.profiles(this);}catch(IOException e){banner.setText("Fahrprofil fehlt");}
        map=new org.mapsforge.map.android.view.MapView(this);
        map.setTag("offline-map");
        FrameLayout mapPanel=new FrameLayout(this);
        mapPanel.addView(map,new FrameLayout.LayoutParams(-1,-1));
        root.addView(mapPanel,new LinearLayout.LayoutParams(-1,0,1));
        centerButton=CenterButton.attach(mapPanel,this::recenter);
        chrome.bind(row,centerButton);
        centerButton.setSelected(true);
        label(root,11,0xffcbd5e1).setText("© OpenStreetMap-Mitwirkende · ODbL · Mapsforge · BRouter");
        map.setBuiltInZoomControls(false);
        MapControls.Drag drag = new MapControls.Drag();
        map.setOnTouchListener((v,e)->{
            if(drag.moved(v,e)){follow=false;centerButton.setSelected(false);}
            return false;
        });
        map.setCenter(new LatLong(47.07,15.43));map.setZoomLevel((byte)13);
        MultiMapDataStore maps=new MultiMapDataStore(MultiMapDataStore.DataPolicy.RETURN_FIRST);
        int count=0;
        for(File f:packs.files(".map")){
            try{MapFile mf=new MapFile(f);maps.addMapDataStore(mf,false,false);if(count++==0)map.setCenter(mf.boundingBox().getCenterPoint());}
            catch(RuntimeException bad){banner.setText("Karte unlesbar · "+f.getName());}
        }
        if(count>0){
            map.getLayerManager().getLayers().add(AndroidUtil.createTileRendererLayer(
                AndroidUtil.createTileCache(this,"morli-navi",map.getModel().displayModel.getTileSize(),1f,1.3),
                map.getModel().mapViewPosition,maps,MapsforgeThemes.DEFAULT));
            detail.setText("Ziel suchen oder Karte verschieben und Mitte wählen");
        }else detail.setText("Unter Karten zuerst die Region herunterladen");
        Paint routeColor=paint(0xff2962ff);routeColor.setStrokeWidth(12);routeColor.setStyle(org.mapsforge.core.graphics.Style.STROKE);
        line=new Polyline(routeColor,AndroidGraphicFactory.INSTANCE);
        position=new FixedPixelCircle(null,12,paint(0xff007bdb),null);
        goal=new FixedPixelCircle(null,12,paint(0xffd12c46),null);
        map.getLayerManager().getLayers().add(line);
        map.getLayerManager().getLayers().add(goal);
        map.getLayerManager().getLayers().add(position);
        voice=new TextToSpeech(this,status->{
            if(status==TextToSpeech.SUCCESS && voice!=null){
                for(android.speech.tts.Voice v:voice.getVoices()==null?Collections.<android.speech.tts.Voice>emptySet():voice.getVoices())
                    if(v.getLocale().getLanguage().equals("de")&&!v.isNetworkConnectionRequired() && voice.setVoice(v)==TextToSpeech.SUCCESS){ready=true;break;}
            }
        });
        if(downloading.get())showProgress=true;
        if(count==0 && !showProgress)catalog();
        if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,android.Manifest.permission.ACCESS_COARSE_LOCATION},53);
    }
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] result){
        super.onRequestPermissionsResult(code,p,result);
        if(code==53 && checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED)
            startForegroundService(new Intent(this,DriveService.class));
    }
    @Override protected void onResume(){super.onResume();chrome.resume();timer.post(tick);}
    @Override protected void onPause(){chrome.pause();timer.removeCallbacks(tick);super.onPause();}
    @Override protected void onDestroy(){
        generation++;timer.removeCallbacksAndMessages(null);
        if(voice!=null){voice.stop();voice.shutdown();voice=null;}
        if(map!=null)map.destroyAll();
        super.onDestroy();
    }
    private void ui(Runnable action){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())action.run();});}
    private boolean parked(){
        TripEngine.Fix f=fix();
        if(DriveService.driving && (f==null||f.kmh>3) || f!=null&&f.kmh>3){
            Toast.makeText(this,"Bitte im Stand bedienen",Toast.LENGTH_SHORT).show();return false;
        }
        return true;
    }
    private void catalog(){
        if(!parked())return;
        if(downloading.get()){
            new AlertDialog.Builder(this).setTitle("Karten werden geladen").setMessage(MapPacks.progress)
                .setPositiveButton("Weiterladen",null).setNegativeButton("Abbrechen",(d,i)->MapPacks.cancel=true).show();return;
        }
        StringBuilder text=new StringBuilder("Vektorkarte, Straßennetz und Ortssuche. Im WLAN laden und die App offen lassen. Je nach Region mehrere GB.\n");
        for(File f:packs.files(".map")) text.append("\n").append(f.getName()).append(" · ").append(f.length()/1048576).append(" MB");
        new AlertDialog.Builder(this).setTitle("Offline-Karten").setMessage(text)
            .setPositiveButton("Österreich",(d,i)->install("europe/austria.map"))
            .setNeutralButton("Weltweit",(d,i)->browse("")).setNegativeButton("Zurück",null).show();
    }
    private void browse(String folder){
        detail.setText("Lade Kartenverzeichnis …");
        work.execute(()->{
            try{
                String[] entries=MapPacks.catalog(folder).toArray(new String[0]);
                ui(()->new AlertDialog.Builder(this).setTitle(folder.isEmpty()?"Region wählen":folder)
                    .setItems(entries,(d,i)->{
                        String path=folder+entries[i];
                        if(path.endsWith("/"))browse(path);
                        else new AlertDialog.Builder(this).setTitle(entries[i]).setMessage("Karte, Suchdaten und alle zugehörigen Straßenregionen laden?")
                            .setPositiveButton("Laden",(a,b)->install(path)).setNegativeButton("Abbrechen",null).show();
                    }).show());
            }catch(Exception e){ui(()->detail.setText("Kartenverzeichnis nicht erreichbar"));}
        });
    }
    private void install(String path){
        if(!downloading.compareAndSet(false,true))return;
        showProgress=true;MapPacks.cancel=false;MapPacks.progress="Download startet …";
        new Thread(()->{
            try{packs.install(path);}
            catch(Exception e){MapPacks.progress="Download unterbrochen · "+e.getMessage();}
            finally{downloading.set(false);}
        },"Karten").start();
    }
    private void search(){
        if(!parked()||busy)return;
        EditText input=new EditText(this);input.setSingleLine();input.setHint("Ort, POI oder 47.07, 15.43");
        new AlertDialog.Builder(this).setTitle("Wohin?").setView(input)
            .setNeutralButton("Kartenmitte",(d,i)->choose(map.getModel().mapViewPosition.getCenter()))
            .setPositiveButton("Suchen",(d,i)->{
                String q=input.getText().toString().trim();
                String[] xy=q.split(",");
                if(xy.length==2)try{
                    double a=Double.parseDouble(xy[0]),b=Double.parseDouble(xy[1]);
                    if(Math.abs(a)<=85 && Math.abs(b)<=180){choose(new LatLong(a,b));return;}
                }catch(NumberFormatException ignored){}
                if(q.length()<3){detail.setText("Mindestens drei Zeichen eingeben");return;}
                detail.setText("Suche lokal …");
                work.execute(()->{
                    try{
                        Map<String,LatLong> hits=packs.search(q);
                        ui(()->{
                            if(hits.isEmpty()){detail.setText("Kein Treffer · Koordinaten oder Kartenmitte wählen");return;}
                            String[] names=hits.keySet().toArray(new String[0]);
                            new AlertDialog.Builder(this).setTitle("Treffer").setItems(names,(a,j)->choose(hits.get(names[j]))).show();
                        });
                    }catch(Exception e){ui(()->detail.setText("Lokaler Suchindex nicht lesbar"));}
                });
            }).setNegativeButton("Zurück",null).show();
    }
    private void recenter(){
        follow=true;
        centerButton.setSelected(true);
        TripEngine.Fix f=fix();
        if(f!=null){
            map.setCenter(new LatLong(f.lat,f.lon));
            if(map.getModel().mapViewPosition.getZoomLevel()<14)map.setZoomLevel((byte)16);
            return;
        }
        if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,android.Manifest.permission.ACCESS_COARSE_LOCATION},53);
        else if(!DriveService.running) startForegroundService(new Intent(this,DriveService.class));
        Toast.makeText(this,"Warte auf aktuelle GPS-Position …",Toast.LENGTH_SHORT).show();
    }
    private void choose(LatLong point){
        if(!parked())return;
        stop();destination=point;goal.setLatLong(point);follow=false;centerButton.setSelected(false);map.setCenter(point);
        map.setZoomLevel((byte)16);map.getLayerManager().redrawLayers();
        new AlertDialog.Builder(this).setTitle("Ziel bestätigen").setMessage(String.format(Locale.ROOT,"%.5f, %.5f",point.latitude,point.longitude))
            .setPositiveButton("Auto · Start",(d,i)->calculate()).setNegativeButton("Abbrechen",(d,i)->stop()).setOnCancelListener(d->stop()).show();
    }
    private static TripEngine.Fix fix(){
        TripEngine.Fix f=DriveService.latest;
        return f==null || SystemClock.elapsedRealtime()-f.mono>12000?null:f;
    }
    private boolean waiting;
    private void calculate(){
        TripEngine.Fix f=fix();
        if(destination==null || busy)return;
        if(f==null){waiting=true;banner.setText("Warte auf GPS …");return;}
        waiting=false;busy=true;follow=true;centerButton.setSelected(true);
        int token=++generation;LatLong dest=destination;
        lastRecalc=SystemClock.elapsedRealtime();
        banner.setText("Route wird lokal berechnet …");
        work.execute(()->{
            try{
                LocalRoute result=LocalRoute.route(packs.root,f.lat,f.lon,dest.latitude,dest.longitude);
                List<LatLong> points=new ArrayList<>();
                for(int i=0;i<result.lat.length;i++)points.add(new LatLong(result.lat[i],result.lon[i]));
                ui(()->{
                    if(token!=generation)return;
                    route=result;busy=false;off=0;lastSpoken=-1;lastFix=0;
                    line.setPoints(points);map.setZoomLevel((byte)16);line.requestRedraw();
                    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                });
            }catch(Exception e){ui(()->{if(token==generation){stop();banner.setText("Keine Route");detail.setText(e.getMessage());}});}
        });
    }
    private void stop(){
        generation++;busy=false;waiting=false;route=null;destination=null;voice.stop();
        goal.setLatLong(null);line.setPoints(Collections.emptyList());line.requestRedraw();
        banner.setText("Morli Navi · Offline");detail.setText("Ziel wählen");
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    private void update(){
        if(showProgress){
            detail.setText(MapPacks.progress);
            if(!downloading.get()){
                showProgress=false;
                if(route==null && MapPacks.progress.startsWith("Installiert")){
                    Toast.makeText(this,MapPacks.progress,Toast.LENGTH_LONG).show();recreate();return;
                }
            }
        }
        TripEngine.Fix f=fix();
        if(f==null){if(route!=null)banner.setText("GPS-Signal fehlt");return;}
        if(waiting)calculate();
        LatLong here=new LatLong(f.lat,f.lon);
        if(follow)map.setCenter(here);
        if(lastFix==f.mono)return;
        lastFix=f.mono;position.setLatLong(here);position.requestRedraw();
        if(route==null||busy)return;
        int best=0;double distance=Double.MAX_VALUE,progress=0;
        double scale=Math.cos(Math.toRadians(f.lat));
        for(int i=1;i<route.lat.length;i++){
            double x=(route.lon[i-1]-f.lon)*scale,y=route.lat[i-1]-f.lat;
            double dx=(route.lon[i]-route.lon[i-1])*scale,dy=route.lat[i]-route.lat[i-1];
            double t=Math.min(1,Math.max(0,-(x*dx+y*dy)/Math.max(1e-18,dx*dx+dy*dy)));
            double gap=111195*Math.hypot(x+t*dx,y+t*dy);
            if(gap<distance){best=i;distance=gap;progress=route.meters[i-1]+t*(route.meters[i]-route.meters[i-1]);}
        }
        if(distance>65){
            banner.setText("Abseits der Route");
            if(++off>=3 && SystemClock.elapsedRealtime()-lastRecalc>15000)calculate();
            return;
        }
        off=0;
        int end=route.lat.length-1;
        double remaining=route.meters[end]-progress;
        boolean arrived=remaining<25 && distance<30;
        Map.Entry<Integer,String> next=route.turns.ceilingEntry(best);
        if(next==null)return;
        int m=(int)Math.max(0,route.meters[next.getKey()]-progress);
        String action=next.getKey()==end&&!arrived?"Zum Ziel":next.getValue();
        String hint=arrived?"Ziel erreicht":(m<1000?m+" m":String.format(Locale.GERMAN,"%.1f km",m/1000.0))+" · "+action;
        banner.setText(hint);
        if(!showProgress)detail.setText(String.format(Locale.GERMAN,"%.1f km übrig · %.0f km/h%s",remaining/1000,f.kmh,ready?"":" · Ohne Sprachansagen"));
        if(ready && (arrived||m<180 && lastSpoken!=next.getKey())){
            voice.speak(arrived?"Ziel erreicht":"In "+m+" Metern "+action,TextToSpeech.QUEUE_FLUSH,null,"turn");lastSpoken=next.getKey();
        }
        if(arrived){route=null;getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
    }
}
