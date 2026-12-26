package at.mlautner.morlidrive;
import android.widget.*;
import android.app.AlertDialog;
import java.util.*;

final class Cockpit97 {
    static final int[] colors={DriveUi.BLUE,DriveUi.GREEN,DriveUi.AMBER,DriveUi.VIOLET,0xfffc8cbb,0xff82e0d9};
    static final String[] styles={"Ozean","Wald","Bernstein","Violett","Rosa","Türkis"};
    static final String[] labels={"Fahrtstrecke","Fahrzeit","Kilometerstand","Restreichweite","Kühlmittel","Bordspannung","Drehzahl","Tankfüllstand","Momentanverbrauch","Ø Verbrauch","Warmlauf · Kühlmittel"};
    static String key(Store db,String field){return "cockpit_"+field+"_"+db.vehicleArg();}
    static int idx(Store db,String field,int fallback){
        try{return Integer.parseInt(db.get(key(db,field),""+fallback));}catch(Exception e){return fallback;}
    }
    static void options(MainActivity a,Store db){
        DriveUi ui=new DriveUi(a);
        LinearLayout box=ui.column();
        AlertDialog dialog=new DriveDialog(a).setTitle("Cockpit · "+db.vehicle().optString("name")).setView(ui.scroll(box)).setNegativeButton("Zurück",null).create();
        Spinner theme=spinner(a,box,"Akzentfarbe",styles,idx(db,"theme",0));
        Spinner first=spinner(a,box,"Anzeige oben",labels,idx(db,"top",0));
        Spinner second=spinner(a,box,"Anzeige unten",labels,idx(db,"bottom",1));
        EditText tank=ui.field(box,"Tankvolumen in Litern","Optional",db.get(key(db,"tank"),""),8194);
        CheckBox reverse=new CheckBox(a);reverse.setText("Tacho rechts");reverse.setChecked(idx(db,"reverse",0)==1);ui.add(box,reverse);
        ui.action(box,"Speichern",DriveUi.GREEN,()->{
            String s=tank.getText().toString().trim().replace(',','.');
            try{if(!s.isEmpty() && !(Double.parseDouble(s)>0 && Double.parseDouble(s)<=2000))throw new NumberFormatException();}
            catch(Exception e){tank.setError("Tankvolumen prüfen");return;}
            db.set(key(db,"tank"),s);db.set(key(db,"theme"),""+theme.getSelectedItemPosition());
            db.set(key(db,"top"),""+first.getSelectedItemPosition());db.set(key(db,"bottom"),""+second.getSelectedItemPosition());
            db.set(key(db,"reverse"),reverse.isChecked()?"1":"0");
            dialog.dismiss();a.rebuildCockpit();
        });
        ui.action(box,"Start bei Bluetooth-Verbindung",DriveUi.BLUE,()->CarConnect.choose(a,db));
        dialog.show();
    }
    static Spinner spinner(MainActivity a,LinearLayout parent,String name,String[] values,int index){
        DriveUi ui=new DriveUi(a);ui.add(parent,ui.text(name,14,DriveUi.MUTED));
        Spinner s=new Spinner(a);ArrayAdapter<String> adapter=new ArrayAdapter<>(a,android.R.layout.simple_spinner_item,values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(adapter);s.setSelection(index);s.setMinimumHeight(ui.dp(46));ui.add(parent,s);return s;
    }
    final int top,bottom,accent;
    final boolean reverse;
    final Store db;
    final double tank;
    double rate,startKm,startLitres,consumption;
    boolean calibratedStart;
    double estimate(){
        if(!(tank>0 && consumption>0 && startLitres>=0))return Double.NaN;
        double distance=(calibratedStart?db.odo():db.totalKm())-startKm;
        if(!(distance>=0))return Double.NaN;
        return Math.max(0,Math.min(100,(startLitres-distance*consumption)*100/tank));
    }
    String fuel(ObdClient.Snapshot data){
        if(data!=null && Double.isFinite(data.get(47)))return ObdClient.tankLabel(data);
        double n=estimate();
        return Double.isFinite(n)?Garage.fmt("≈ %.0f %%",n):ObdClient.tankLabel(data);
    }
    Cockpit97(Store db){
        this.db=db;top=idx(db,"top",0);bottom=idx(db,"bottom",1);
        accent=colors[idx(db,"theme",0)];reverse=idx(db,"reverse",0)==1;
        String t=db.get(key(db,"tank"),"");tank=t.isEmpty()?0:Double.parseDouble(t);
        recalc();
    }
    void recalc(){
        Logbook.Rate r=new Logbook.Rate(db.query("SELECT odo,full,liters,total FROM fuel WHERE vehicle_id=? ORDER BY time,id",db.vehicleArg()));
        rate=r.km>0?r.litres/r.km:0;
        double manual=Comfort.number(db.get(key(db,"consumption"),""));
        consumption=manual>0?manual/100:rate;
        double percent=Comfort.number(db.get(key(db,"startPercent"),""));
        long time=(long)Comfort.number(db.get(key(db,"startTime"),"0"));
        startKm=Comfort.number(db.get(key(db,"startKm"),""));
        startLitres=percent*tank/100;
        calibratedStart=false;
        org.json.JSONArray rows=db.query("SELECT time,odo,full,liters FROM fuel WHERE vehicle_id=? ORDER BY time,id",db.vehicleArg());
        for(int i=0;i<rows.length();i++){
            org.json.JSONObject row=rows.optJSONObject(i);
            if(Double.isFinite(percent) && row.optLong("time")<=time)continue;
            if(row.optInt("full")==1 && db.calibrated() && row.optDouble("odo")>0){
                startKm=row.optDouble("odo");startLitres=tank;calibratedStart=true;
            }else startLitres+=row.optDouble("liters",0);
        }
    }
    static String time(){
        long s=DriveService.driving?Math.max(0,System.currentTimeMillis()-DriveService.tripStarted)/1000:0;
        return String.format(Locale.ROOT,"%02d:%02d:%02d",s/3600,s/60%60,s%60);
    }
    String value(int index,ObdClient.Snapshot data){
        if(index==0)return DriveService.driving?Garage.fmt("%.1f km",DriveService.tripMeters/1000):"Bereit";
        if(index==1)return time();
        if(index==2)return db.calibrated()?Garage.fmt("%,.1f km",db.odo()):"Nicht kalibriert";
        if(index==7)return fuel(data);
        if(index==8)return data==null?"–":Telemetry.instant(data.get(94),data.get(13));
        if(index==9)return rate>0?Garage.fmt("%.1f l/100 km",rate*100):"Tankdaten fehlen";
        if(index==10){
            double t=data==null?Double.NaN:data.get(5);
            return Double.isFinite(t)?Garage.fmt("%.0f °C · %s",t,t<50?"kalt":t<80?"wärmt":"warm"):"–";
        }
        int pid=index==4?5:index==5?66:index==6?12:47;
        double n=data==null?Double.NaN:data.get(pid);
        if(index==3 && !Double.isFinite(n))n=estimate();
        if(index==3 && (tank<=0 || consumption<=0))return "Tankdaten fehlen";
        if(!Double.isFinite(n))return "–";
        if(index==3)return Garage.fmt("ca. %.0f km",tank*n/100/consumption);
        return Garage.fmt(index==4?"%.0f °C":index==5?"%.1f V":index==6?"%.0f U/min":"%.0f %%",n);
    }
}
