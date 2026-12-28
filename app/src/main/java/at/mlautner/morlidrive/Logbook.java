package at.mlautner.morlidrive;

import android.widget.*;
import java.util.*;
import java.text.SimpleDateFormat;
import org.json.*;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.core.graphics.*;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.android.view.MapView;
import org.mapsforge.map.layer.overlay.*;

final class Logbook {
    final MainActivity a;
    final Store db;
    final DriveUi ui;
    final Calendar month=Calendar.getInstance();
    final String vehicle;
    Logbook(MainActivity a,Store db){
        this.a=a;this.db=db;ui=new DriveUi(a);vehicle=db.vehicleArg();
        month.set(Calendar.DAY_OF_MONTH,1);
        month.set(Calendar.HOUR_OF_DAY,0);
        month.set(Calendar.MINUTE,0);
        month.set(Calendar.SECOND,0);
        month.set(Calendar.MILLISECOND,0);
    }
    static String fmt(String pattern,Object... args){return String.format(Locale.GERMANY,pattern,args);}
    static final class Rate {
        double km,litres,euros;
        Rate(JSONArray rows){
            double start=-1,l=0,cost=0;
            for(int i=0;i<rows.length();i++){
                JSONObject row=rows.optJSONObject(i);
                double odo=row.optDouble("odo",-1);
                if(start>=0){l+=row.optDouble("liters",0);cost+=row.optDouble("total",0);}
                if(row.optInt("full")==1 && odo>=0){
                    if(start>=0 && odo>start){km+=odo-start;litres+=l;euros+=cost;}
                    start=odo;l=cost=0;
                }
            }
        }
        String estimate(double distance){
            if(km<=0)return "Zwei Volltankungen mit Kilometerstand nötig";
            return fmt("Ø %.1f l/100 km · ca. %.2f l · %.2f €",100*litres/km,distance*litres/km,distance*euros/km);
        }
    }
    void show(){
        if(!vehicle.equals(db.vehicleArg()))return;
        LinearLayout box=ui.column();
        ui.action(box,"Häufige Ziele",DriveUi.BLUE,()->Journey99.places(this));
        ui.action(box,"Jahresübersicht und Kosten",DriveUi.GREEN,()->new Garage(a,db).year(month.get(Calendar.YEAR)));
        ui.action(box,"Export und Sicherung",DriveUi.BLUE,a::backupTools);
        LinearLayout card=ui.card(box,new SimpleDateFormat("MMMM yyyy",Locale.GERMANY).format(month.getTime()),DriveUi.BLUE);
        Calendar end=(Calendar)month.clone();end.add(Calendar.MONTH,1);
        String[] params={vehicle,""+month.getTimeInMillis(),""+end.getTimeInMillis()};
        JSONArray trips=db.query("SELECT trips.*,(SELECT count(*) FROM fuel_trip WHERE trip=trips.id) AS linked FROM trips WHERE vehicle_id=? AND started>=? AND started<? ORDER BY started DESC",params);
        double paid=db.sum("SELECT sum(total) FROM fuel WHERE vehicle_id=? AND time>=? AND time<?",params);
        Rate rate=new Rate(db.query("SELECT odo,full,liters,total FROM fuel WHERE vehicle_id=? ORDER BY time,id",vehicle));
        double km=0,work=0,personal=0,commute=0;
        for(int i=0;i<trips.length();i++){
            JSONObject row=trips.optJSONObject(i);
            double distance=row.optDouble("meters")/1000;
            km+=distance;
            if("Dienst".equals(row.optString("purpose")))work+=distance;
            if("Arbeitsweg".equals(row.optString("purpose")))commute+=distance;
            if("Privat".equals(row.optString("purpose")))personal+=distance;
        }
        ui.add(card,ui.title(fmt("%.1f km · %d Fahrten",km,trips.length()),20,DriveUi.TEXT));
        ui.add(card,ui.text(fmt("Privat %.1f km · Dienst %.1f km\nArbeitsweg %.1f km · Offen %.1f km\nGetankt für %.2f €",personal,work,commute,Math.max(0,km-personal-work-commute),paid),14,DriveUi.MUTED));
        ui.add(card,ui.text(Journey99.comparison(db,vehicle,month),14,DriveUi.BLUE));
        ui.add(card,ui.text("Schätzung aus Volltankungen\n"+rate.estimate(km),14,DriveUi.GREEN));
        LinearLayout buttons=ui.row();
        ui.add(card,buttons);
        for(int step:new int[]{-1,1}){
            Button b=ui.button(step<0?"‹ Früher":"Später ›",DriveUi.BLUE,false,()->{month.add(Calendar.MONTH,step);show();});
            buttons.addView(b,new LinearLayout.LayoutParams(0,-2,1));
            if(step>0 && end.getTimeInMillis()>System.currentTimeMillis()){b.setEnabled(false);b.setAlpha(.4f);}
        }
        SimpleDateFormat stamp=new SimpleDateFormat("EEE dd.MM. · HH:mm",Locale.GERMANY);
        for(int i=0;i<trips.length();i++){
            JSONObject t=trips.optJSONObject(i);
            String purpose=t.optString("purpose","");
            double len=t.optDouble("meters")/1000;
            String title=stamp.format(new Date(t.optLong("started")))+fmt(" · %.1f km",len);
            String id=t.optString("id");
            LinearLayout row=ui.card(box,title,DriveUi.TEXT);
            if(!t.optString("note","").isEmpty())ui.add(row,ui.text(t.optString("note"),14,DriveUi.TEXT));
            if(t.optInt("linked")>0)ui.add(row,ui.text("Tankbelege · "+t.optInt("linked"),14,DriveUi.GREEN));
            ui.add(row,ui.text(rate.estimate(len),14,DriveUi.MUTED));
            ui.action(row,(purpose.isEmpty()?"Offen":purpose)+" · Fahrt ansehen",DriveUi.VIOLET,()->{
                if(!a.settingsAllowed())return;
                String[] choices={"Strecke, Sensoren und Teilen","Privat","Dienst","Zuordnung entfernen","Notiz bearbeiten","Mit nächster Fahrt verbinden","Arbeitsweg","Tankbelege zuordnen","OBD-Auswertung und CSV"};
                if(Edition.BIKE)choices[0]="Strecke und Teilen";
                new DriveDialog(a).setTitle(title).setItems(Edition.BIKE?java.util.Arrays.copyOf(choices,8):choices,(d,k)->{
                    if(k==8){SensorReport.show(a,vehicle,id,title);return;}
                    if(k==0){map(id);return;}
                    if(k==7){Journey99.linkFuel(this,id);return;}
                    if(k==4){new Garage(a,db).note(t,this::show);return;}
                    if(k==5){new Garage(a,db).merge(t,this::show);return;}
                    db.getWritableDatabase().execSQL("UPDATE trips SET purpose=? WHERE id=? AND vehicle_id=?",new Object[]{k==3?"":choices[k],id,vehicle});
                    show();
                }).show();
            });
        }
        ui.action(box,"Tankbuch öffnen",DriveUi.GREEN,a::openTankBook);
        a.showLogbook(box);
    }
    void map(String id){
        JSONArray rows=db.query("SELECT p.id,p.time,p.lat,p.lon,p.kmh,s.point,s.rpm,s.coolant,s.volts,s.flow,s.tank,s.speed FROM points p LEFT JOIN samples s ON s.point=p.id WHERE p.trip=? ORDER BY p.time,p.id",id);
        if(rows.length()==0){a.toast("Keine GPS-Punkte vorhanden");return;}
        List<LatLong> points=new ArrayList<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.optJSONObject(i);
            points.add(new LatLong(row.optDouble("lat"),row.optDouble("lon")));
        }
        MapView map=OfflineBasemap.create(a);
        boolean loaded=OfflineBasemap.load(map,new MapPacks(a),f->{})>0;
        Paint pen=AndroidGraphicFactory.INSTANCE.createPaint();
        pen.setStyle(Style.STROKE);pen.setColor(RouteChoice.PRIMARY);pen.setStrokeWidth(ui.dp(4));
        Polyline line=new Polyline(pen,AndroidGraphicFactory.INSTANCE);
        line.setPoints(points);
        map.getLayerManager().getLayers().add(line);
        for(int i:new int[]{0,points.size()-1}){
            Paint dot=AndroidGraphicFactory.INSTANCE.createPaint();
            dot.setColor(i==0?0xff06bd91:0xffe44560);
            map.getLayerManager().getLayers().add(new FixedPixelCircle(points.get(i),ui.dp(6),dot,null));
        }
        LinearLayout box=ui.column();
        box.addView(map,-1,Math.round(a.getResources().getDisplayMetrics().heightPixels*.34f));
        ui.add(box,ui.text((loaded?"":"Keine Offline-Karte · ")+"Tempo blau · Spannung gelb · 5×\n© OpenStreetMap-Mitwirkende · ODbL · Mapsforge",12,DriveUi.MUTED));
        android.app.AlertDialog d=new DriveDialog(a).setTitle("Fahrtwiedergabe").setView(ui.scroll(box)).setNegativeButton("Zurück",null).create();
        Journey99.player(this,id,rows,map,points,box,d);
        d.show();
        map.post(()->{
            if(!d.isShowing())return;
            org.mapsforge.core.model.BoundingBox bounds=new org.mapsforge.core.model.BoundingBox(points);
            map.setCenter(bounds.getCenterPoint());
            byte zoom=org.mapsforge.core.util.LatLongUtils.zoomForBounds(new org.mapsforge.core.model.Dimension(
                Math.max(1,map.getWidth()-ui.dp(42)),Math.max(1,map.getHeight()-ui.dp(42))),bounds,map.getModel().displayModel.getTileSize());
            map.setZoomLevel((byte)Math.max(1,Math.min(17,zoom)));
        });
    }
}
