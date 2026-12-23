package at.mlautner.morlidrive;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.core.graphics.Paint;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.layer.overlay.FixedPixelCircle;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class NavigationActivity extends Activity {
    private static final ExecutorService work=Executors.newSingleThreadExecutor();
    private static final AtomicBoolean downloading=new AtomicBoolean();
    private final Handler timer=new Handler(Looper.getMainLooper());
    private org.mapsforge.map.android.view.MapView map;
    private MapScene scene;
    private RouteOverlay overlay;
    private LinearLayout toolbar,picker;
    private TargetCross cross;
    private boolean picking,beforePick;
    private Places places;
    private FixedPixelCircle goal;
    private MapPacks packs;
    private TextView banner,detail,sign;
    private final MapControls chrome = new MapControls();
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        chrome.touch(event);
        return super.dispatchTouchEvent(event);
    }
    private CenterButton centerButton;
    private boolean restoring;
    private boolean follow=true,busy,showProgress;
    private LatLong destination;
    private LocalRoute route;
    private long lastRecalc,lastFix;
    private int generation,off;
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
        packs=new MapPacks(this);
        places=new Places(this);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff0f172a);
        setContentView(root);
        LinearLayout row=new LinearLayout(this);root.addView(row,-1,-2);
        button(row,"Zurück",R.drawable.ic_back,DriveUi.TEXT,this::finish);
        button(row,"Ziel",R.drawable.ic_nav,DriveUi.BLUE,this::search);
        button(row,"Karten",R.drawable.ic_maps,DriveUi.GREEN,this::catalog);
        button(row,"Stopp",R.drawable.ic_stop,DriveUi.RED,this::stop);
        toolbar=row;
        picker=new LinearLayout(this);
        root.addView(picker,-1,-2);
        picker.setVisibility(View.GONE);
        button(picker,"Abbrechen",R.drawable.ic_back,DriveUi.TEXT,()->pick(false));
        button(picker,"Ziel wählen",R.drawable.ic_nav,DriveUi.BLUE,()->{
            if(!parked())return;
            LatLong target=map.getModel().mapViewPosition.getCenter();
            pick(false);
            choose(target);
        });
        LinearLayout turnRow=new DriveUi(this).row();
        root.addView(turnRow,-1,-2);
        banner=label(turnRow,20,0xffffffff);
        banner.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        sign=GuidanceBar.createSign(this);
        int size=new DriveUi(this).dp(44);
        turnRow.addView(sign,size,size);banner.setText("Morli Navi · Offline");
        detail=label(root,14,BLUE);
        try{packs.profiles(this);}catch(IOException e){banner.setText("Fahrprofil fehlt");}
        map=OfflineBasemap.create(this);
        map.setTag("offline-map");
        FrameLayout mapPanel=new FrameLayout(this);
        root.addView(mapPanel,new LinearLayout.LayoutParams(-1,0,1));

        label(root,11,0xffcbd5e1).setText("© OpenStreetMap-Mitwirkende · ODbL · Mapsforge · BRouter");
        map.setBuiltInZoomControls(false);
        MapControls.Drag drag = new MapControls.Drag();
        map.setOnTouchListener((v,e)->{
            drag.touch(v,e,follow,()->{
                follow=false;centerButton.setSelected(false);scene.orient(false);
            },()->{
                if(picking || !v.isAttachedToWindow() || isFinishing() || isDestroyed())return;
                follow=true;
                centerButton.setSelected(true);
                TripEngine.Fix here=fix();
                if(here!=null){
                    map.setCenter(new LatLong(here.lat,here.lon));
                    scene.locate(true,new LatLong(here.lat,here.lon));
                }
            });
            scene.gesture(e,follow,()->{if(!picking && !busy && (destination==null || route!=null))recenter();});
            return false;
        });
        map.setCenter(new LatLong(47.07,15.43));map.setZoomLevel((byte)13);
        int count=OfflineBasemap.load(map,packs,
                f->banner.setText("Karte unlesbar · "+f.getName()));
        if(count>0){
            detail.setText("Ziel suchen oder Karte verschieben und Mitte wählen");
        }else detail.setText("Unter Karten zuerst die Region herunterladen");
        scene=new MapScene(map);
        mapPanel.addView(scene,new FrameLayout.LayoutParams(-1,-1));
        cross=new TargetCross(this);
        mapPanel.addView(cross,new FrameLayout.LayoutParams(-1,-1));
        cross.setVisibility(View.GONE);
        centerButton=CenterButton.attach(mapPanel,this::recenter);
        chrome.bind(row,centerButton);
        centerButton.setSelected(true);
        overlay=new RouteOverlay(map);
        if(RouteOverlay.active!=null){
            destination=RouteOverlay.active.target;
            route=RouteOverlay.active.route;plan=new Itinerary(route);
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        NavTools.prepare(this);
        goal=new FixedPixelCircle(null,12,paint(0xffd12c46),null);
        map.getLayerManager().getLayers().add(goal);
        String favorite=getIntent().getStringExtra("favorite");
        if(favorite!=null){
            getIntent().removeExtra("favorite");
            LatLong target=places.all().get(favorite);
            if(target!=null)map.post(()->choose(target));
        }
        if(route==null && getIntent().getBooleanExtra("resumeRoute",false)){
            getIntent().removeExtra("resumeRoute");
            destination=NavTools.saved(this);
            if(destination!=null){restoring=true;plan=new Itinerary(this);goal.setLatLong(destination);calculate();}
        }
        if(downloading.get())showProgress=true;
        if((count==0 || getIntent().getBooleanExtra("catalog",false)) && !showProgress)catalog();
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
            new DriveDialog(this).setTitle("Karten werden geladen").setMessage(MapPacks.progress)
                .setPositiveButton("Weiterladen",null).setNegativeButton("Abbrechen",(d,i)->MapPacks.cancel=true).show();return;
        }
        DriveUi ui=new DriveUi(this);
        LinearLayout list=ui.column();
        ScrollView scroll=ui.scroll(list);
        scroll.setBackgroundColor(DriveUi.BACKGROUND);
        AlertDialog dialog=new DriveDialog(this).setView(scroll).create();
        ui.add(list,ui.title("Kartenmanager",22,DriveUi.TEXT));
        ui.add(list,ui.text(String.format(Locale.GERMAN,"%.1f GB frei · %d Karten",packs.root.getUsableSpace()/1073741824d,packs.files(".map").length),14,DriveUi.MUTED));
        ui.action(list,"Österreich · Gesamtkarte",DriveUi.BLUE,()->{dialog.dismiss();confirmPack(RegionalMap.COUNTRY,null);});
        ui.action(list,"Österreich · Bundesländer",DriveUi.GREEN,()->{dialog.dismiss();states();});
        ui.action(list,"Deutschland · Bundesländer",DriveUi.BLUE,()->{dialog.dismiss();browse("europe/germany/");});
        ui.action(list,"Europa · Länder",DriveUi.BLUE,()->{dialog.dismiss();browse("europe/");});
        ui.action(list,"Weltweit",DriveUi.BLUE,()->{dialog.dismiss();browse("");});
        ui.add(list,ui.title("Auf diesem Gerät",17,DriveUi.TEXT));
        for(File f:packs.files(".map")){
            String label=f.getName().replace(".map","").replace("europe_","").replace("at_","").replace('_',' ');
            if(label.equals("austria"))label="Österreich";
            ui.add(list,ui.text(label+" · "+f.length()/1048576+" MB",15,DriveUi.GREEN));
        }
        ui.add(list,ui.text("Straßennetz und Suchdaten werden gemeinsam genutzt. Für Downloads im WLAN die App geöffnet lassen.",14,DriveUi.MUTED));
        ui.action(list,"Schließen",DriveUi.MUTED,dialog::dismiss);
        dialog.show();
    }

    private void states(){
        String[] keys=RegionalMap.STATES.keySet().toArray(new String[0]);
        String[] labels=keys.clone();
        boolean all=new File(packs.root,"europe_austria.map").exists();
        for(int i=0;i<keys.length;i++){
            File file=new File(packs.root,RegionalMap.filename(keys[i]));
            if(all)labels[i]+=" · in Österreich enthalten";
            else if(file.exists())labels[i]+=" · "+file.length()/1048576+" MB";
        }
        new DriveDialog(this).setTitle("Österreich · Bundesländer")
            .setItems(labels,(d,i)->confirmPack(RegionalMap.COUNTRY,keys[i]))
            .setNegativeButton("Zurück",(d,i)->catalog()).show();
    }

    private void confirmPack(String path,String state){
        boolean country=new File(packs.root,path.replace('/','_')).isFile();
        boolean have=country || state!=null && new File(packs.root,RegionalMap.filename(state)).isFile();
        String name=state!=null ? state : packName(path.substring(path.lastIndexOf('/')+1));
        String message=have ? "Karte vorhanden. Nur fehlende Zusatzdaten werden geladen."
                : state!=null ? "Rechteckiger Kartenausschnitt mit Umland. Das Straßennetz wird in regionalen Blöcken geladen, die Ortssuche für ganz Österreich."
                : "Vektorkarte, Straßennetz und verfügbare Suchdaten laden? Je nach Land können mehrere GB anfallen.";
        new DriveDialog(this).setTitle(name).setMessage(message)
            .setPositiveButton(have?"Ergänzen":"Herunterladen",(d,i)->install(path,state))
            .setNegativeButton("Zurück",(d,i)->catalog()).show();
    }

    private String packName(String entry){
        String key=entry.replace(".map","").replace("/","").replace('-',' ');
        for(String iso:Locale.getISOCountries()){
            Locale region=new Locale("",iso);
            if(region.getDisplayCountry(Locale.ENGLISH).equalsIgnoreCase(key))return region.getDisplayCountry(Locale.GERMAN);
        }
        return Character.toUpperCase(key.charAt(0))+key.substring(1);
    }

    private void browse(String folder){
        detail.setText("Lade Kartenverzeichnis …");
        work.execute(()->{
            try{
                String[] entries=MapPacks.catalog(folder).toArray(new String[0]);
                String[] names=new String[entries.length];
                for(int i=0;i<entries.length;i++){
                    String path=folder+entries[i];
                    names[i]=packName(entries[i])+(path.endsWith("/")?"  ›":
                            new File(packs.root,path.replace('/','_')).isFile()?" · installiert":"");
                }
                ui(()->new DriveDialog(this).setTitle("Kartenmanager · "+(folder.isEmpty()?"Welt":packName(folder.substring(0,folder.length()-1).replaceFirst(".*/",""))))
                    .setItems(names,(d,i)->{
                        String path=folder+entries[i];
                        if(path.endsWith("/"))browse(path);
                        else confirmPack(path,null);
                    }).setNegativeButton("Zurück",(d,i)->catalog()).show());
            }catch(Exception e){ui(()->detail.setText("Kartenverzeichnis nicht erreichbar"));}
        });
    }
    private void install(String path,String state){
        if(!parked() || !downloading.compareAndSet(false,true))return;
        showProgress=true;MapPacks.cancel=false;MapPacks.progress="Download startet …";
        new Thread(()->{
            try{if(state==null)packs.install(path);else packs.installState(state);}
            catch(Exception e){MapPacks.progress="Download unterbrochen · "+e.getMessage();}
            finally{downloading.set(false);}
        },"Karten").start();
    }
    private Itinerary plan=new Itinerary();
    private void routePlaces(boolean fuel){
        TripEngine.Fix f=fix();LocalRoute current=route;
        if(f==null || current==null){detail.setText("Zuerst Route mit GPS starten");return;}
        detail.setText("Suche entlang der nächsten 20 km …");
        work.execute(()->{
            try{
                Map<String,LatLong> results=Itinerary.nearby(packs,current,f,fuel);
                ui(()->{
                    if(route!=current || !parked())return;
                    if(results.isEmpty()){Toast.makeText(this,"Keine Treffer im lokalen Suchindex",Toast.LENGTH_LONG).show();return;}
                    String[] names=results.keySet().toArray(new String[0]);
                    new DriveDialog(this).setTitle(fuel?"Tankstellen entlang der Route":"Parkplätze entlang der Route")
                        .setItems(names,(d,i)->choose(results.get(names[i]))).show();
                });
            }catch(RuntimeException unavailable){ui(()->detail.setText("POI-Datei nicht lesbar"));}
        });
    }
    private void planMenu(){
        List<String> rows=new ArrayList<>();
        int count=plan.via.size();
        for(double[] p:plan.via)rows.add(String.format(Locale.ROOT,"Stopp %d · %.5f, %.5f",rows.size()+1,p[0],p[1]));
        for(double[] p:plan.avoid)rows.add(String.format(Locale.ROOT,"Sperre · %.5f, %.5f",p[0],p[1]));
        if(rows.isEmpty()){Toast.makeText(this,"Punkt auf der Karte wählen und als Stopp oder Sperre setzen",Toast.LENGTH_LONG).show();return;}
        new DriveDialog(this).setTitle("Punkt zum Entfernen wählen").setItems(rows.toArray(new String[0]),(d,i)->{
            if(i<count)plan.via.remove(i);else plan.avoid.remove(i-count);
            overlay.markers(plan);
            if(route!=null)calculate();
        }).setNegativeButton("Zurück",null).show();
    }
    private void search(){
        if(!parked()||busy||waiting)return;
        String[] actions={"Auf Karte wählen","Ort oder Koordinaten suchen","Gespeicherte Orte","Aktuelle Position speichern","Stopps und Sperren","Tankstellen an Route","Parkplätze an Route"};
        new DriveDialog(this).setTitle("Wohin?").setItems(actions,(d,i)->{
            if(i==4)planMenu();
            if(i==5 || i==6)routePlaces(i==5);
            if(i==0)pick(true);
            if(i==1)query();
            if(i==2)saved();
            if(i==3){
                TripEngine.Fix f=fix();
                if(f==null){Toast.makeText(this,"Warte auf GPS",Toast.LENGTH_SHORT).show();return;}
                save(new LatLong(f.lat,f.lon),false);
            }
        }).setNegativeButton("Zurück",null).show();
    }

    private void save(LatLong point,boolean resume){
        EditText name=new EditText(this);
        name.setSingleLine();
        name.setHint("z. B. Zuhause");
        Runnable done=()->{if(resume) choose(point);};
        new DriveDialog(this).setTitle("Ort speichern").setView(name)
            .setPositiveButton("Speichern",(d,i)->{
                String key=name.getText().toString().trim();
                if(key.isEmpty()){Toast.makeText(this,"Name fehlt",Toast.LENGTH_SHORT).show();done.run();return;}
                Runnable write=()->{
                    places.save(key,point);
                    Toast.makeText(this,"Ort gespeichert",Toast.LENGTH_SHORT).show();
                    done.run();
                };
                if(!places.all().containsKey(key))write.run();
                else new DriveDialog(this).setTitle("Ort ersetzen?").setMessage(key)
                    .setPositiveButton("Ersetzen",(a,b)->write.run())
                    .setNegativeButton("Abbrechen",(a,b)->done.run()).setOnCancelListener(a->done.run()).show();
            }).setNegativeButton("Abbrechen",(d,i)->done.run()).setOnCancelListener(d->done.run()).show();
    }

    private void saved(){
        Map<String,LatLong> points=places.all();
        String[] names=points.keySet().toArray(new String[0]);
        AlertDialog.Builder list=new DriveDialog(this).setTitle("Gespeicherte Orte");
        if(names.length==0)list.setMessage("Über „Auf Karte wählen“ ein Ziel markieren und speichern.");
        else list.setItems(names,(d,i)->{
            String name=names[i];
            new DriveDialog(this).setTitle(name)
                .setPositiveButton("Als Ziel",(a,b)->choose(points.get(name)))
                .setNeutralButton("Entfernen",(a,b)->new DriveDialog(this)
                    .setTitle("Ort entfernen?").setMessage(name)
                    .setPositiveButton("Entfernen",(x,y)->{places.remove(name);saved();})
                    .setNegativeButton("Abbrechen",null).show())
                .setNegativeButton("Zurück",(a,b)->saved()).show();
        });
        list.setNegativeButton("Zurück",(a,b)->search()).show();
    }

    private void pick(boolean enabled){
        picking=enabled;
        scene.picking(enabled);
        cross.setVisibility(enabled ? View.VISIBLE : View.GONE);
        picker.setVisibility(enabled ? View.VISIBLE : View.GONE);
        if(enabled){
            beforePick=follow;
            if(map.getModel().mapViewPosition.getZoomLevel()==16)map.setZoomLevel((byte)17);
            follow=false;
            scene.orient(false);
            chrome.bind();
            toolbar.setVisibility(View.GONE);
            centerButton.setVisibility(View.GONE);
            banner.setText("Ziel im Fadenkreuz");
            detail.setText("Karte verschieben und mit zwei Fingern zoomen");
        }else{
            follow=beforePick;
            centerButton.setSelected(follow);
            chrome.bind(toolbar,centerButton);
            lastFix=0;
            banner.setText(route==null ? "Morli Navi · Offline" : "Zielführung");
            detail.setText(route==null ? "Ziel wählen" : "");
        }
    }

    @Override public void onBackPressed(){
        if(picking)pick(false);else super.onBackPressed();
    }

    private void query(){
        if(!parked()||busy)return;
        EditText input=new EditText(this);input.setSingleLine();input.setHint("Ort, POI oder 47.07, 15.43");
        new DriveDialog(this).setTitle("Wohin?").setView(input)
            .setNeutralButton("Auf Karte",(d,i)->pick(true))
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
                            new DriveDialog(this).setTitle("Treffer").setItems(names,(a,j)->choose(hits.get(names[j]))).show();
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
            scene.locate(true,new LatLong(f.lat,f.lon));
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
        goal.setLatLong(point);follow=false;centerButton.setSelected(false);scene.orient(false);map.setCenter(point);
        map.setZoomLevel((byte)17);map.getLayerManager().redrawLayers();
        String[] actions={route==null?"Routen vergleichen":"Neues Endziel","Zwischenstopp hinzufügen","Sperre setzen · 80 m meiden","Ort speichern"};
        new DriveDialog(this).setTitle("Ziel · "+plan.via.size()+" Stopps · "+plan.avoid.size()+" Sperren")
            .setItems(actions,(d,i)->{
                if(!parked()){dismissTarget();return;}
                if(i==3){save(point,true);return;}
                if(i==0){
                    Itinerary pending=plan;
                    stop();plan=pending;destination=point;goal.setLatLong(point);calculate();return;
                }
                List<double[]> list=i==1?plan.via:plan.avoid;
                if(list.size()>=12){dismissTarget();detail.setText("Maximal 12 Punkte je Typ");return;}
                list.add(new double[]{point.latitude,point.longitude});
                overlay.markers(plan);
                dismissTarget();
                if(route!=null)calculate();
                else detail.setText("Gespeichert · Weitere Punkte oder Endziel wählen");
            }).setNegativeButton("Abbrechen",(d,i)->dismissTarget()).setOnCancelListener(d->dismissTarget()).show();
    }
    private void dismissTarget(){
        goal.setLatLong(null);
        goal.requestRedraw();
        if(route!=null){follow=true;centerButton.setSelected(true);lastFix=0;}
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
        LocalRoute previous=route;
        boolean resume=restoring;
        boolean shortest=resume?NavTools.prefs(this).getBoolean("short",false):previous!=null && previous.shortMode;
        lastRecalc=SystemClock.elapsedRealtime();
        banner.setText(previous==null?"Vergleiche Zeit und Strecke …":"Route wird neu berechnet …");
        work.execute(()->{
            try{
                LocalRoute first=LocalRoute.route(packs.root,f.lat,f.lon,dest.latitude,dest.longitude,
                        shortest,plan.via,plan.avoid);
                if(previous!=null || resume){ui(()->startRoute(first,dest,token));return;}
                LocalRoute other;
                try{other=LocalRoute.route(packs.root,f.lat,f.lon,dest.latitude,dest.longitude,true,plan.via,plan.avoid);}
                catch(Exception noChoice){other=null;}
                LocalRoute second=other;
                ui(()->{
                    if(token!=generation)return;
                    banner.setText("Route auswählen");
                    boolean same=second!=null && Arrays.equals(first.lat,second.lat) && Arrays.equals(first.lon,second.lon);
                    String[] labels=second==null || same ? new String[]{summary(first,"Auto")} :
                            new String[]{summary(first,"Zeit"),summary(second,"Strecke")};
                    new DriveDialog(this).setTitle(same?"Beide Wege identisch":second==null?"Eine Route verfügbar":"Welche Route?")
                        .setItems(labels,(d,i)->startRoute(i==0?first:second,dest,token))
                        .setNegativeButton("Abbrechen",(d,i)->stop()).setOnCancelListener(d->stop()).show();
                });
            }catch(Exception e){ui(()->{if(token==generation){busy=false;waiting=false;if(previous!=null)plan=new Itinerary(previous);overlay.markers(plan);banner.setText(previous==null?"Keine Route":"Umleitung nicht möglich");detail.setText(e.getMessage());}});}
        });
    }
    private String summary(LocalRoute r,String label){
        return String.format(Locale.GERMAN,"%s · %.1f km · %d min",label,r.meters[r.meters.length-1]/1000,
                (long)Math.ceil(r.seconds/60));
    }
    private void startRoute(LocalRoute result,LatLong dest,int token){
        if(token!=generation)return;
        route=result;plan=new Itinerary(result);plan.save(this);busy=false;off=0;restoring=false;NavTools.remember(this,dest,result.shortMode);lastFix=0;
        RouteOverlay.active=new RouteOverlay.Trip(result,dest);
        overlay.sync();
        map.setZoomLevel((byte)16);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        update();
    }
    private void stop(){
        generation++;busy=false;waiting=false;route=null;destination=null;restoring=false;plan=new Itinerary();overlay.markers(plan);NavTools.clear(this);
        sign.setVisibility(View.GONE);goal.setLatLong(null);RouteOverlay.active=null;overlay.sync();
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
        if(picking)return;
        TripEngine.Fix f=fix();
        if(f==null){sign.setVisibility(View.GONE);if(route!=null || waiting)banner.setText("Warte auf GPS …");return;}
        if(waiting)calculate();
        LatLong here=new LatLong(f.lat,f.lon);
        scene.locate(follow,here);
        if(follow){
            if(lastFix==0)map.setCenter(here);
            if(lastFix==0 && map.getModel().mapViewPosition.getZoomLevel()<14)map.setZoomLevel((byte)16);
        }
        if(route!=null && !busy && Itinerary.visit(this,route,f)){plan=new Itinerary(route);overlay.markers(plan);}
        scene.move(f,follow,here);
        if(lastFix==f.mono)return;
        lastFix=f.mono;
        if(route==null||busy)return;
        Guidance g=Guidance.at(route,f);
        GuidanceBar.updateSign(sign,f,g.limit);
        if(g.gap>65){
            if(!showProgress)detail.setText("Ankunft noch offen");
            banner.setText("Abseits der Route");
            if(++off>=3 && SystemClock.elapsedRealtime()-lastRecalc>15000)calculate();
            return;
        }
        off=0;
        boolean arrived=g.arrived;
        String action=g.action,hint=g.hint();
        if(g.end)banner.setText(hint);
        else {
            JunctionLayer.Kind kind=JunctionLayer.Kind.of(action);
            android.text.SpannableString instruction=new android.text.SpannableString(kind.symbol+"  "+hint);
            instruction.setSpan(new android.text.style.ForegroundColorSpan(kind.color),0,instruction.length(),0);
            banner.setText(instruction);
        }
        if(!showProgress)detail.setText(g.eta(System.currentTimeMillis()));
        NavTools.speak(this,route,g,f);
        if(arrived){route=null;plan=new Itinerary();NavTools.prefs(this).edit().remove("destination").apply();RouteOverlay.active=null;overlay.sync();goal.setLatLong(null);getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
    }
}
