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
    private LinearLayout toolbar,picker,choices;
    private RouteChoice choice;
    private RouteDrag editor;
    private boolean rerouting;
    private GestureDetector taps;
    private TargetCross cross;
    private boolean picking,beforePick,overview;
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
    private long lastFix;
    private int generation;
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
        if(Edition.TRUCK)label(root,12,DriveUi.AMBER).setText(Edition.TRUCK_NOTICE);
        LinearLayout row=new LinearLayout(this);root.addView(row,-1,-2);
        button(row,"Zurück",R.drawable.ic_back,DriveUi.TEXT,this::finish);
        button(row,"Ziel",R.drawable.ic_nav,DriveUi.BLUE,this::search);
        button(row,"Karten",R.drawable.ic_maps,DriveUi.GREEN,this::catalog);
        button(row,"Route",R.drawable.ic_nav,DriveUi.AMBER,this::overview);
        button(row,"Stopp",R.drawable.ic_stop,DriveUi.RED,this::stop);
        toolbar=row;
        choices=new LinearLayout(this);
        choices.setBaselineAligned(false);
        choices.setVisibility(View.GONE);
        root.addView(choices,-1,-2);
        player=new LinearLayout(this);
        root.addView(player,-1,-2);player.setVisibility(View.GONE);
        DriveUi controls=new DriveUi(this);
        pauseButton=controls.button("Pause",DriveUi.GREEN,false,()->{
            if(played>=demo.meters[demo.lat.length-1]){played=0;demo.passed=0;}
            paused=!paused;pauseButton.setText(paused?"Weiter":"Pause");
        });
        speedButton=controls.button("1×",DriveUi.BLUE,false,()->{
            multiplier=multiplier==1?3:multiplier==3?8:1;speedButton.setText(getString(R.string.nav_speed,multiplier));
        });
        for(Button b:new Button[]{pauseButton,speedButton,controls.button("Beenden",DriveUi.RED,false,this::endDemo)})
            player.addView(b,new LinearLayout.LayoutParams(0,controls.dp(46),1));
        picker=new LinearLayout(this);
        root.addView(picker,-1,-2);
        picker.setVisibility(View.GONE);
        button(picker,"Abbrechen",R.drawable.ic_back,DriveUi.TEXT,()->pick(false));
        button(picker,"Ziel wählen",R.drawable.ic_nav,DriveUi.BLUE,()->{
            if(!parked())return;
            LatLong target=map.getModel().mapViewPosition.getCenter();
            LatLong end=demoTarget;
            pick(false);
            if(end!=null)simulate(target,end);else choose(target);
        });
        LinearLayout turnRow=new DriveUi(this).row();
        root.addView(turnRow,-1,-2);
        banner=label(turnRow,20,0xffffffff);
        banner.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        sign=GuidanceBar.createSign(this);
        int size=new DriveUi(this).dp(44);
        turnRow.addView(sign,size,size);banner.setText(R.string.nav_offline);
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
            if(demo!=null)return true;
            if(choice!=null){
                if(rerouting)return true;
                if(editor.editing()){editor.touch(e);return true;}
                taps.onTouchEvent(e);return false;
            }
            drag.touch(v,e,follow,()->{
                follow=false;centerButton.setSelected(false);scene.orient(false);
            },()->{
                if(overview || choice!=null || picking || !v.isAttachedToWindow() || isFinishing() || isDestroyed())return;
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
        map.setCenter(new LatLong(47.07,15.43));map.getModel().mapViewPosition.setZoomLevel((byte)13,false);
        int count=OfflineBasemap.load(map,packs,
                f->banner.setText("Karte unlesbar · "+f.getName()));
        if(count>0){
            detail.setText("Ziel suchen oder Karte verschieben und Mitte wählen");
        }else detail.setText("Unter Karten zuerst die Region herunterladen");
        scene=new MapScene(map);
        scene.onRestoreFollow(()->{
            if(overview || choice!=null || picking)return;
            follow=true;centerButton.setSelected(true);scene.orient(true);
        });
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
    @Override protected void onPause(){if(editor!=null)editor.cancel();chrome.pause();timer.removeCallbacks(tick);super.onPause();}
    @Override protected void onDestroy(){
        cancelComparison();
        if(busy && RouteOverlay.active!=null)RouteOverlay.active.editing=false;
        generation++;timer.removeCallbacksAndMessages(null);
        if(map!=null)map.destroyAll();
        super.onDestroy();
    }
    private void ui(Runnable action){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())action.run();});}
    private boolean parked(){
        TripEngine.Fix f=fix();
        if(NavTools.locked(this)){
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
        TextView lanes=ui.text("Österreich · Spurdaten werden geprüft …",14,DriveUi.GREEN);
        ui.add(list,lanes);
        lanes.postDelayed(()->lanes.setText(LaneIndex.current==null?"Spurdaten derzeit nicht verfügbar":
                "Österreich · Spuren und Ausfahrten · "+LaneIndex.current.date+" · im App-Update enthalten"),1500);
        ui.action(list,"Kartenupdates prüfen",DriveUi.BLUE,()->{dialog.dismiss();checkMaps();});
        for(File f:packs.files(".map")){
            String label=f.getName().replace(".map","").replace("europe_","").replace("at_","").replace('_',' ');
            if(label.equals("austria"))label="Österreich";
            ui.add(list,ui.text(label+" · "+f.length()/1048576+" MB · "+day(MapPacks.date(f)),15,DriveUi.GREEN));
        }
        ui.add(list,ui.text("Straßennetz und Suchdaten werden gemeinsam genutzt. Für Downloads im WLAN die App geöffnet lassen.",14,DriveUi.MUTED));
        ui.action(list,"Schließen",DriveUi.MUTED,dialog::dismiss);
        dialog.show();
    }

    static String day(long value){
        return value<=0?"unbekannt":new java.text.SimpleDateFormat("dd.MM.yyyy",Locale.GERMANY).format(new Date(value));
    }
    private void checkMaps(){
        File[] files=packs.files(".map");
        if(files.length==0){detail.setText(R.string.nav_no_maps);return;}
        detail.setText(R.string.nav_check);
        work.execute(()->{
            List<File> updates=new ArrayList<>();
            StringBuilder result=new StringBuilder();
            Map<String,Long> versions=new HashMap<>();
            for(File file:files){
                result.append(file.getName()).append(" · ");
                try{
                    String path=packs.source(file);
                    if(!versions.containsKey(path))versions.put(path,packs.remoteDate(file));
                    long remote=versions.get(path);
                    if(remote>MapPacks.date(file)){
                        updates.add(file);result.append("Neu · ").append(day(remote));
                    }else result.append("Aktuell");
                }catch(IOException unavailable){result.append("Prüfung fehlgeschlagen");}
                result.append("\n");
            }
            ui(()->{
                if(!parked())return;
                detail.setText(R.string.nav_checked);
                DriveDialog dialog=new DriveDialog(this);
                dialog.setTitle("Vektorkarten").setMessage(result.toString()).setNegativeButton("Schließen",null);
                if(!updates.isEmpty())dialog.setPositiveButton("Update wählen",(d,i)->{
                    String[] names=new String[updates.size()];
                    for(int j=0;j<names.length;j++)names[j]=updates.get(j).getName();
                    new DriveDialog(this).setTitle("Karte neu laden · ggf. mehrere GB").setItems(names,(x,j)->{
                        if(!parked() || !downloading.compareAndSet(false,true))return;
                        showProgress=true;MapPacks.cancel=false;MapPacks.progress="Aktualisiere Karte …";
                        new Thread(()->{
                            try{packs.refresh(updates.get(j));}
                            catch(Exception error){MapPacks.progress="Aktualisierung abgebrochen · "+error.getMessage();}
                            finally{downloading.set(false);}
                        },"Kartenupdate").start();
                    }).show();
                });
                dialog.show();
            });
        });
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
        for(double[] p:plan.via)rows.add(String.format(Locale.ROOT,"Stopp %d · Pause %d min · %.5f, %.5f",rows.size()+1,StopTime.minutes(p),p[0],p[1]));
        for(double[] p:plan.avoid)rows.add(String.format(Locale.ROOT,"Sperre · %.5f, %.5f",p[0],p[1]));
        if(rows.isEmpty()){Toast.makeText(this,"Punkt auf der Karte wählen und als Stopp oder Sperre setzen",Toast.LENGTH_LONG).show();return;}
        DriveDialog menu=new DriveDialog(this);
        if(count>1)menu.setNeutralButton("Sortieren",(d,i)->Route99.reorder(this,plan,()->{
            overlay.markers(plan);if(route!=null)calculate();
        }));
        menu.setTitle("Pause bearbeiten oder Punkt entfernen").setItems(rows.toArray(new String[0]),(d,i)->{
            if(i<count){
                Itinerary current=plan;
                double[] p=current.via.get(i);
                PauseDialog.show(this,i+1,StopTime.minutes(p),minutes->{
                    if(current!=plan || busy || !parked() || i>=plan.via.size() || plan.via.get(i)!=p)return;
                    double[] changed=StopTime.point(p[0],p[1],minutes);
                    if(route!=null){
                        int index=route.passed+i;
                        if(index>=route.via.size() || route.via.get(index)!=p)return;
                        route.via.set(index,changed);lastFix=-1;
                    }
                    plan.via.set(i,changed);
                    if(route!=null){plan.save(this);update();}
                },()->{
                    if(current!=plan || busy || !parked() || i>=plan.via.size() || plan.via.get(i)!=p)return;
                    plan.via.remove(i);overlay.markers(plan);if(route!=null)calculate();
                });
                return;
            }
            plan.avoid.remove(i-count);
            overlay.markers(plan);
            if(route!=null)calculate();
        }).setNegativeButton("Zurück",null).show();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=1011 || result!=RESULT_OK || data==null || data.getData()==null || !parked())return;
        work.execute(()->{
            try(InputStream in=getContentResolver().openInputStream(data.getData())){
                List<GpxTour> tours=GpxTour.parse(in);
                ui(()->{
                    if(!parked() || busy || waiting || choice!=null)return;
                    String[] items=new String[tours.size()];
                    for(int i=0;i<items.length;i++)items[i]=(i+1)+". "+tours.get(i).label();
                    new DriveDialog(this).setTitle("GPX · Etappe wählen").setItems(items,(d,i)->previewTour(tours.get(i)))
                        .setNegativeButton("Zurück",null).show();
                });
            }catch(Exception invalid){
                ui(()->Toast.makeText(this,"GPX mit Route oder Track wählen · max. 12 MB und 100.000 Punkte",Toast.LENGTH_LONG).show());
            }
        });
    }
    private void previewTour(GpxTour tour){
        work.execute(()->{
            List<LatLong> points=tour.anchors();
            ui(()->{
                if(!parked() || busy || waiting || choice!=null)return;
                DriveUi ui=new DriveUi(this);
                LinearLayout box=ui.column();
                ui.add(box,ui.text("Violett zeigt die GPX-Spur. Spurfalke berechnet ab deinem Standort über bis zu "+
                        (points.size()-1)+" Zwischenziele eine Straßenroute. Sie kann von der Vorlage abweichen. Vor der Abfahrt vergleichen.",16,DriveUi.TEXT));
                if(route!=null || !plan.via.isEmpty() || !plan.avoid.isEmpty())
                    ui.add(box,ui.text("Ersetzt die bisherige Planung samt Stopps und Sperren.",15,DriveUi.AMBER));
                new DriveDialog(this).setTitle(tour.label()).setView(ui.scroll(box))
                    .setPositiveButton("Vorwärts",(d,i)->beginTour(tour,points))
                    .setNeutralButton("Umgekehrt",(d,i)->{Collections.reverse(points);beginTour(tour,points);})
                    .setNegativeButton("Zurück",null).show();
            });
        });
    }
    private void beginTour(GpxTour tour,List<LatLong> points){
        if(!parked() || busy || waiting || choice!=null)return;
        TripEngine.Fix here=fix();
        if(here==null){Toast.makeText(this,"Für den Start bitte GPS abwarten",Toast.LENGTH_LONG).show();return;}
        stop();
        RouteOverlay.original=tour.points;
        overlay.sync();
        for(int i=0;i<points.size()-1;i++){
            LatLong p=points.get(i);
            if(i==0 && LocalRoute.distance(here.lat,here.lon,p.latitude,p.longitude)<35)continue;
            plan.via.add(new double[]{p.latitude,p.longitude});
        }
        destination=points.get(points.size()-1);
        goal.setLatLong(destination);
        overlay.markers(plan);
        calculate();
    }
    private void search(){
        if(!parked()||busy||waiting)return;
        String[] actions={"Auf Karte wählen","Ort oder Koordinaten suchen","Gespeicherte Orte","Aktuelle Position speichern","Stopps und Sperren","Tankstellen an Route","Parkplätze an Route","GPX-Tour importieren"};
        new DriveDialog(this).setTitle("Wohin?").setItems(actions,(d,i)->{
            if(i==7)startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),1011);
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
        endOverview();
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
            banner.setText(demoTarget==null?"Ziel im Fadenkreuz":"Simulation · Start im Fadenkreuz");
            ((Button)picker.getChildAt(1)).setText(demoTarget==null?"Ziel wählen":"Start wählen");
            detail.setText("Karte verschieben und mit zwei Fingern zoomen");
        }else{
            if(demoTarget!=null){demoTarget=null;goal.setLatLong(null);}
            follow=beforePick;
            centerButton.setSelected(follow);
            chrome.bind(toolbar,centerButton);
            lastFix=0;
            banner.setText(route==null ? getString(R.string.nav_offline) : "Zielführung");
            detail.setText(route==null ? "Ziel wählen" : "");
        }
    }

    @Override public void onBackPressed(){
        if(choice!=null)stop();else if(demo!=null)endDemo();else if(overview)recenter();else if(picking)pick(false);else super.onBackPressed();
    }

    private void query(){
        if(!parked()||busy)return;
        EditText input=new EditText(this);input.setSingleLine();input.setHint("Ort oder Straße mit Hausnummer, POI, Koordinaten");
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
    private void overview(){
        if(route==null || busy){detail.setText("Zuerst eine Route starten");return;}
        if(overview){recenter();return;}
        overview=true;follow=false;
        scene.picking(true);centerButton.setSelected(false);
        map.post(()->{if(overview && route!=null)Route99.overview(map,route,fix());});
    }
    private void endOverview(){
        if(!overview)return;
        overview=false;scene.picking(false);lastFix=0;
        map.getModel().mapViewPosition.setZoomLevel((byte)16,false);
    }
    private void recenter(){
        endOverview();
        follow=true;
        centerButton.setSelected(true);
        TripEngine.Fix f=fix();
        if(f!=null){
            scene.locate(true,new LatLong(f.lat,f.lon));
            map.setCenter(new LatLong(f.lat,f.lon));
            if(map.getModel().mapViewPosition.getZoomLevel()<14)map.getModel().mapViewPosition.setZoomLevel((byte)16,false);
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
        String[] actions={route==null?"Routen vergleichen":"Neues Endziel","Zwischenstopp hinzufügen","Sperre setzen · 80 m meiden","Ort speichern","Route simulieren · Start auf Karte wählen"};
        new DriveDialog(this).setTitle("Ziel · "+plan.via.size()+" Stopps · "+plan.avoid.size()+" Sperren")
            .setItems(actions,(d,i)->{
                if(!parked()){dismissTarget();return;}
                if(i==3){save(point,true);return;}
                if(i==4){demoTarget=point;pick(true);beforePick=route!=null;return;}
                if(i==0){
                    Itinerary pending=plan;
                    stop();plan=pending;destination=point;goal.setLatLong(point);calculate();return;
                }
                List<double[]> list=i==1?plan.via:plan.avoid;
                if(list.size()>=12){dismissTarget();detail.setText("Maximal 12 Punkte je Typ");return;}
                if(i==1){
                    dismissTarget();
                    Itinerary current=plan;
                    PauseDialog.show(this,list.size()+1,0,minutes->{
                        if(plan!=current || busy || !parked() || list.size()>=12)return;
                        list.add(StopTime.point(point.latitude,point.longitude,minutes));
                        overlay.markers(plan);
                        if(route!=null)calculate();
                        else detail.setText(getString(R.string.nav_stop_saved,minutes));
                    },null);
                    return;
                }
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
    private LatLong demoTarget;
    private LocalRoute demo;
    private double played;
    private int multiplier=1;
    private boolean paused;
    private LinearLayout player;
    private Button pauseButton,speedButton;

    private void simulate(LatLong start,LatLong end){
        busy=true;
        int token=++generation;
        banner.setText(R.string.nav_calculate);
        work.execute(()->{
            try{
                LocalRoute result=LocalRoute.route(packs.root,start.latitude,start.longitude,end.latitude,end.longitude,
                        false,plan.via,plan.avoid);
                ui(()->{
                    if(token!=generation)return;
                    busy=false;
                    if(!parked()){dismissTarget();return;}
                    scene.clearDisplay();
                    demo=result;played=0;paused=false;multiplier=1;
                    goal.setLatLong(null);
                    overlay.show(new RouteOverlay.Trip(demo,end));
                    chrome.bind();
                    toolbar.setVisibility(View.GONE);
                    centerButton.setVisibility(View.GONE);
                    player.setVisibility(View.VISIBLE);
                    pauseButton.setText(R.string.nav_pause);speedButton.setText(getString(R.string.nav_speed,1));
                    sign.setVisibility(View.GONE);
                    map.setCenter(start);
                    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    playFrame();
                });
            }catch(Exception e){ui(()->{
                if(token!=generation)return;
                busy=false;dismissTarget();banner.setText(R.string.nav_failed);detail.setText(e.getMessage());
            });}
        });
    }
    private void playFrame(){
        if(NavTools.locked(this)){endDemo();return;}
        long now=SystemClock.elapsedRealtime();
        RouteMotion m=new RouteMotion(demo,played,0,now);
        double dt=demo.times[m.segment]-demo.times[m.segment-1];
        double step=dt>0?(demo.meters[m.segment]-demo.meters[m.segment-1])/dt:13.9;
        step=Math.max(3,Math.min(36,step));
        m=new RouteMotion(demo,played,step*3.6,now);
        while(demo.passed<demo.via.size() && played>=demo.meters[demo.viaIndices[demo.passed]])demo.passed++;
        Guidance g=new Guidance(demo,m.fix,m.segment);
        overlay.progress(g);
        scene.replay(demo,m,g);
        banner.setText(getString(R.string.nav_preview,g.hint()));
        detail.setText(g.eta(System.currentTimeMillis()));
        if(played>=demo.meters[demo.lat.length-1]){
            paused=true;pauseButton.setText(R.string.nav_restart);
        }else if(!paused){
            played+=multiplier*step;
        }
    }
    private void endDemo(){
        demo=null;scene.clearDisplay();lastFix=0;follow=true;
        centerButton.setSelected(true);
        player.setVisibility(View.GONE);
        chrome.bind(toolbar,centerButton);
        overlay.sync();
        banner.setText(R.string.nav_offline);detail.setText(R.string.nav_ended);
        if(route==null)getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        TripEngine.Fix real=fix();
        if(real!=null)map.setCenter(new LatLong(real.lat,real.lon));
        update();
    }
    private void calculate(){
        TripEngine.Fix f=fix();
        if(destination==null || busy)return;
        if(f==null){waiting=true;banner.setText(R.string.nav_gps);return;}
        waiting=false;busy=true;follow=true;centerButton.setSelected(true);
        int token=++generation;LatLong dest=destination;
        LocalRoute previous=route;
        if(previous!=null && RouteOverlay.active!=null){
            Navigator.cancel(RouteOverlay.active);RouteOverlay.active.editing=true;
        }
        boolean resume=restoring;
        boolean shortest=resume?NavTools.prefs(this).getBoolean("short",false):previous!=null && previous.shortMode;
        banner.setText(previous==null?"Berechne Hauptroute …":"Route wird neu berechnet …");
        work.execute(()->{
            try{
                LocalRoute first=LocalRoute.route(packs.root,f.lat,f.lon,dest.latitude,dest.longitude,
                        shortest,plan.via,plan.avoid);
                if(previous!=null || resume){ui(()->startRoute(first,dest,token));return;}
                ui(()->{
                    if(token!=generation)return;
                    compare(first,null,dest,token);
                    alternative(choice,f.lat,f.lon);
                });
            }catch(Exception e){ui(()->{if(token==generation){busy=false;waiting=false;if(previous!=null){plan=new Itinerary(previous);if(RouteOverlay.active!=null)RouteOverlay.active.editing=false;}overlay.markers(plan);banner.setText(previous==null?"Keine Route":"Umleitung nicht möglich");detail.setText(e.getMessage());}});}
        });
    }
    private LocalRoute.Job comparison;
    private void cancelComparison(){
        if(comparison!=null)comparison.cancel();
        comparison=null;
    }
    private void alternative(RouteChoice shown,double lat,double lon){
        LocalRoute first=shown.first.route;
        LatLong dest=shown.first.target;
        LocalRoute.Job job=new LocalRoute.Job();
        comparison=job;
        editor.summary("Hauptroute startklar · Alternative wird berechnet …");
        work.execute(()->{
            LocalRoute candidate;
            try{candidate=LocalRoute.compute(packs.root,lat,lon,dest.latitude,dest.longitude,
                    true,first.via,first.avoid,job,null,Double.NaN);}
            catch(IOException unavailable){candidate=null;}
            LocalRoute second=candidate;
            ui(()->{
                if(comparison!=job || choice!=shown || generation!=shown.token || rerouting)return;
                comparison=null;
                shown.addAlternative(second);
                if(shown.second!=null)routeCard(second,Palette.color(this,"alternate",RouteChoice.ALTERNATE),1);
                String summary=shown.second!=null?Route99.compare(first,second):
                        second==null?"Hauptroute zum Starten antippen":"Beide Wege identisch · zum Starten antippen";
                editor.summary(first.pauseMinutes()>0?getString(R.string.nav_includes_pause,first.pauseMinutes(),summary):summary);
            });
        });
    }
    private void compare(LocalRoute first,LocalRoute second,LatLong dest,int token){
        chrome.bind();
        toolbar.setVisibility(View.GONE);
        centerButton.setVisibility(View.GONE);
        follow=false;
        scene.clearDisplay();
        scene.picking(true);
        choices.removeAllViews();
        choices.setVisibility(View.VISIBLE);
        goal.setLatLong(null);
        overlay.markers(new Itinerary());
        RouteChoice shown=new RouteChoice(map,first,second,dest,token);
        choice=shown;
        taps=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(MotionEvent e){return true;}
            @Override public boolean onSingleTapConfirmed(MotionEvent e){
                if(choice!=shown || rerouting || editor.editing() || isFinishing() || isDestroyed())return false;
                int hit=shown.hit(e.getX(),e.getY());
                if(hit==-2)detail.setText("Gemeinsamer Abschnitt · oben die Farbe wählen");
                if(hit>=0)selectRoute(hit);
                return true;
            }
        });
        banner.setVisibility(View.GONE);
        routeCard(first,Palette.color(this,"route",RouteChoice.PRIMARY),0);
        if(shown.second!=null)routeCard(second,Palette.color(this,"alternate",RouteChoice.ALTERNATE),1);
        DriveUi ui=new DriveUi(this);
        Button back=ui.button("Zurück",DriveUi.TEXT,false,this::stop);
        back.setPadding(0,0,0,0);back.setTextSize(13);
        String summary=shown.second!=null?Route99.compare(first,second):
                second==null?"Eine Route verfügbar · zum Starten antippen":"Beide Wege identisch · zum Starten antippen";
        detail.setText(first.pauseMinutes()>0?getString(R.string.nav_includes_pause,first.pauseMinutes(),summary):summary);
        editor=new RouteDrag(map,shown,detail,ui,draft->revise(shown,draft));
        choices.addView(editor.button(),ui.dp(60),ui.dp(56));
        choices.addView(back,ui.dp(58),ui.dp(56));
        choices.addOnLayoutChangeListener(new View.OnLayoutChangeListener(){
            @Override public void onLayoutChange(View view,int l,int t,int r,int b,int oldL,int oldT,int oldR,int oldB){
                view.removeOnLayoutChangeListener(this);
                map.post(()->{if(choice==shown && !isDestroyed())shown.fit();});
            }
        });
    }
    private void routeCard(LocalRoute r,int color,int index){
        String text=String.format(Locale.GERMAN,"%d min%n%.1f km",r.totalMinutes(),r.meters[r.meters.length-1]/1000);
        DriveUi ui=new DriveUi(this);
        Button card=ui.button(text,color,true,()->selectRoute(index));
        card.setSingleLine(false);card.setLines(2);
        card.setPadding(0,0,0,0);card.setTextSize(14);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,ui.dp(56),1);
        lp.setMargins(ui.dp(3),0,ui.dp(3),0);
        choices.addView(card,index,lp);
    }
    private void revise(RouteChoice shown,Itinerary draft){
        if(choice!=shown || rerouting || !parked()){
            if(choice==shown)detail.setText(R.string.nav_stationary);
            return;
        }
        cancelComparison();
        if(StopTime.sameLocations(shown.first.route.via,draft.via)){
            shown.first.route.via=new ArrayList<>(draft.via);
            if(shown.second!=null)shown.second.route.via=new ArrayList<>(draft.via);
            plan=draft;
            editor.close();shown.close();
            compare(shown.first.route,shown.second==null?null:shown.second.route,shown.first.target,shown.token);
            return;
        }
        rerouting=true;
        editor.button().setEnabled(false);
        editor.preview(draft);
        detail.setText(getString(R.string.nav_refresh,draft.via.size()));
        LatLong start=shown.first.points.get(0),dest=shown.first.target;
        work.execute(()->{
            try{
                LocalRoute first=LocalRoute.route(packs.root,start.latitude,start.longitude,dest.latitude,
                        dest.longitude,false,draft.via,draft.avoid);
                ui(()->{
                    if(choice!=shown || generation!=shown.token)return;
                    editor.close();shown.close();rerouting=false;
                    plan=draft;
                    compare(first,null,dest,shown.token);
                    alternative(choice,start.latitude,start.longitude);
                    map.post(()->{if(choice!=null && choice.first.route==first)choice.fit();});
                });
            }catch(Exception e){
                ui(()->{
                    if(choice!=shown)return;
                    rerouting=false;editor.button().setEnabled(true);
                    editor.preview(new Itinerary(shown.first.route));
                    detail.setText(getString(R.string.nav_unchanged,e.getMessage()));
                });
            }
        });
    }
    private void selectRoute(int index){
        if(choice==null || rerouting)return;
        RouteChoice selected=choice;
        RouteOverlay.Trip trip=index==0?selected.first:selected.second;
        if(trip==null)return;
        closeChoice();
        startRoute(trip.route,trip.target,selected.token);
    }
    private void closeChoice(){
        cancelComparison();
        if(choice==null)return;
        editor.close();editor=null;rerouting=false;
        choice.close();choice=null;taps=null;
        choices.setVisibility(View.GONE);
        choices.removeAllViews();
        banner.setVisibility(View.VISIBLE);
        scene.picking(false);
        follow=true;
        centerButton.setSelected(true);
        chrome.bind(toolbar,centerButton);
        lastFix=0;
        map.getModel().mapViewPosition.setZoomLevel((byte)16,false);
    }
    private void startRoute(LocalRoute result,LatLong dest,int token){
        if(token!=generation)return;
        endOverview();result.pause=plan.pause;route=result;plan=new Itinerary(result);plan.save(this);busy=false;restoring=false;NavTools.remember(this,dest,result.shortMode);lastFix=0;
        Navigator.cancel(RouteOverlay.active);
        RouteOverlay.active=new RouteOverlay.Trip(result,dest);
        if(!DriveService.running && checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED)
            startForegroundService(new Intent(this,DriveService.class));
        overlay.sync();
        map.getModel().mapViewPosition.setZoomLevel((byte)16,false);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        update();
    }
    private void stop(){
        Navigator.cancel(RouteOverlay.active);
        endOverview();closeChoice();scene.clearDisplay();generation++;busy=false;waiting=false;route=null;destination=null;restoring=false;plan=new Itinerary();overlay.markers(plan);NavTools.clear(this);
        sign.setVisibility(View.GONE);goal.setLatLong(null);RouteOverlay.original=Collections.emptyList();RouteOverlay.active=null;overlay.sync();
        banner.setText(R.string.nav_offline);detail.setText(R.string.nav_choose);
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
        long now=SystemClock.elapsedRealtime();
        GuidanceBar.updateSign(sign,DriveService.latest,SpeedLimits.current(DriveService.latest,now));
        if(choice!=null)return;
        if(demo!=null){playFrame();return;}
        if(picking)return;
        TripEngine.Fix f=fix();
        Navigator.tick(this,DriveService.latest);
        RouteOverlay.Trip trip=RouteOverlay.active;
        if(!busy && route!=null && (trip==null || route!=trip.route)){
            if(trip==null){
                route=null;destination=null;plan=new Itinerary();endOverview();scene.clearDisplay();
                overlay.sync();goal.setLatLong(null);getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                banner.setText("Ziel erreicht");detail.setText("Fahrtziel erreicht");
            }else{
                route=trip.route;destination=trip.target;plan=new Itinerary(route);lastFix=-1;overlay.sync();
            }
        }
        if(!busy && trip!=null && route==trip.route){
            overlay.sync();
            scene.estimate(DriveService.latest,follow);
            if(Navigator.stale(f,SystemClock.elapsedRealtime())){
                Guidance g=trip.guidance;
                banner.setText(g==null || trip.off>0?"Warte auf GPS":JunctionLayer.Kind.of(g.action).symbol+"  "+g.hint());
                detail.setText(trip.estimation());
                return;
            }
        }
        if(f==null){scene.clearDisplay();if(route!=null || waiting){banner.setText(R.string.nav_gps);if(!showProgress)detail.setText(R.string.nav_eta);}return;}
        if(waiting)calculate();
        LatLong here=new LatLong(f.lat,f.lon);
        scene.locate(follow,here);
        if(follow){
            if(lastFix==0)map.setCenter(here);
            if(lastFix==0 && map.getModel().mapViewPosition.getZoomLevel()<14)map.getModel().mapViewPosition.setZoomLevel((byte)16,false);
        }
        if(route!=null && !busy && (route.via.size()-route.passed!=plan.via.size() || route.pause!=plan.pause)){
            plan=new Itinerary(route);overlay.markers(plan);
        }
        scene.move(f,follow,here);
        if(lastFix==f.mono && (trip==null || trip.off<2))return;
        lastFix=f.mono;
        if(route==null||busy)return;
        Guidance g=Guidance.at(route,f);
        if(g.offRoute(f)){
            if(trip!=null && trip.off==1 && trip.guidance!=null){
                banner.setText(trip.guidance.hint());detail.setText("Route wird geprüft");return;
            }
            if(!showProgress)detail.setText(trip==null?"":trip.job!=null?"Berechne neue Route …":trip.failure);
            banner.setText(R.string.nav_off);
            return;
        }
        overlay.progress(g);
        String action=g.action,hint=g.hint();
        if(g.end)banner.setText(hint);
        else {
            JunctionLayer.Kind kind=JunctionLayer.Kind.of(action);
            android.text.SpannableString instruction=new android.text.SpannableString(kind.symbol+"  "+hint);
            instruction.setSpan(new android.text.style.ForegroundColorSpan(kind.color),0,instruction.length(),0);
            banner.setText(instruction);
        }
        if(!showProgress){
            String side=g.end && g.meters<200 && g.gap<25 && f.accuracy<=15?Route99.side(route,destination):"";
            detail.setText(g.eta(System.currentTimeMillis())+(side.isEmpty()?"":" · "+side));
        }
    }
}
