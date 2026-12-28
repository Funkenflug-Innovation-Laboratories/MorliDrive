package at.mlautner.morlidrive;
import android.app.*;
import android.content.*;
import android.database.sqlite.SQLiteDatabase;
import android.widget.*;
import java.util.*;
import java.text.SimpleDateFormat;
import org.json.*;
import org.mapsforge.core.model.LatLong;

final class Garage {
    final MainActivity a;
    final Store db;
    final DriveUi u;
    final String v;
    Garage(MainActivity a,Store db){this.a=a;this.db=db;u=new DriveUi(a);v=db.vehicleArg();}
    static String fmt(String f,Object...args){return String.format(Locale.GERMANY,f,args);}
    static String date(long t){return new SimpleDateFormat("dd.MM.yyyy",Locale.GERMANY).format(new Date(t));}
    static boolean due(JSONObject r,double odo,long now){
        return r.optLong("due")>0 && r.optLong("due")<=now || r.optDouble("km",0)>0 && odo>=r.optDouble("km");
    }
    static String alert(Store db){
        JSONArray rows=db.query("SELECT * FROM reminders WHERE vehicle_id=?",db.vehicleArg());
        double odo=db.calibrated()?db.odo():0;
        for(int i=0;i<rows.length();i++)if(due(rows.optJSONObject(i),odo,System.currentTimeMillis()))return "Fällig · "+rows.optJSONObject(i).optString("kind");
        return "";
    }
    void show(){
        LinearLayout box=u.column();
        LinearLayout card=u.card(box,db.vehicle().optString("name","")+" · Wartung",DriveUi.GREEN);
        if(Edition.OBD)u.action(card,"OBD-Status und Fehlercodes",DriveUi.GREEN,()->Faults.show(a));
        u.action(card,"Termin oder Kilometerstand",DriveUi.BLUE,()->pick(true));
        JSONArray data=db.query("SELECT * FROM reminders WHERE vehicle_id=? ORDER BY due",v);
        double odo=db.calibrated()?db.odo():0;
        if(!db.calibrated())u.add(card,u.text("Für km-Erinnerungen zuerst den Kilometerstand kalibrieren.",14,DriveUi.AMBER));
        for(int i=0;i<data.length();i++){
            JSONObject row=data.optJSONObject(i);
            String label=row.optString("kind")+(row.optLong("due")>0?" · "+date(row.optLong("due")):"")+
                    (row.optDouble("km")>0?fmt(" · %.0f km",row.optDouble("km")):"");
            boolean late=due(row,odo,System.currentTimeMillis());
            u.action(card,(late?"Fällig · ":"")+label,late?DriveUi.RED:DriveUi.TEXT,()->remove("reminders",row));
        }
        LinearLayout costs=u.card(box,"Ausgaben",DriveUi.VIOLET);
        u.action(costs,"Ausgabe eintragen",DriveUi.GREEN,()->pick(false));
        u.action(costs,"Jahresübersicht",DriveUi.BLUE,()->year(Calendar.getInstance().get(Calendar.YEAR)));
        data=db.query("SELECT * FROM expenses WHERE vehicle_id=? ORDER BY time DESC,id DESC",v);
        for(int i=0;i<data.length();i++){
            JSONObject r=data.optJSONObject(i);
            u.action(costs,date(r.optLong("time"))+" · "+r.optString("kind")+fmt(" · %.2f €",r.optLong("cents")/100d),DriveUi.TEXT,()->remove("expenses",r));
        }
        CheckBox commute=new CheckBox(a);
        commute.setText("Arbeitsweg automatisch markieren");
        commute.setChecked("1".equals(db.get("commute_"+v,"0")));
        commute.setOnClickListener(x->db.set("commute_"+v,commute.isChecked()?"1":"0"));
        u.add(box,commute);
        u.add(box,u.text("Erkennt beide Richtungen zwischen den gespeicherten Orten „Zuhause“ und „Arbeit“ im Umkreis von 200 m. Die Zuordnung ist nachträglich änderbar.",14,DriveUi.MUTED));
        a.showSettings("Garage",box);
    }
    void remove(String table,JSONObject r){
        new DriveDialog(a).setTitle(r.optString("kind")).setMessage(r.optString("note","")+"\nEintrag entfernen?")
            .setPositiveButton("Entfernen",(d,i)->{db.getWritableDatabase().delete(table,"vehicle_id=? AND id=?",new String[]{v,r.optString("id")});show();})
            .setNegativeButton("Zurück",null).show();
    }
    void pick(boolean reminder){
        String[] names=reminder?new String[]{"Ölwechsel","Pickerl","Reifen","Service"}:
                new String[]{"Versicherung","Reparatur","Service","Reifen","Maut","Sonstiges"};
        new DriveDialog(a).setTitle(reminder?"Wartung":"Ausgabe").setItems(names,(d,i)->entry(reminder,names[i])).show();
    }
    void entry(boolean reminder,String kind){
        LinearLayout box=u.column();
        EditText number=u.field(box,reminder?"Fällig bei km (optional)":"Betrag in €","", "",8194);
        EditText note=reminder?null:u.field(box,"Notiz","","",1);
        Calendar cal=Calendar.getInstance();
        if(reminder)cal.add(Calendar.MONTH,1);
        Button day=u.button(date(cal.getTimeInMillis()),DriveUi.BLUE,false,()->{});
        day.setOnClickListener(x->new DatePickerDialog(a,(p,y,m,d)->{
            cal.set(y,m,d,0,0,0);cal.set(Calendar.MILLISECOND,0);day.setText(date(cal.getTimeInMillis()));
        },cal.get(Calendar.YEAR),cal.get(Calendar.MONTH),cal.get(Calendar.DAY_OF_MONTH)).show());
        u.add(box,day);
        CheckBox only=new CheckBox(a);only.setText("Nur Kilometerstand");
        if(reminder)u.add(box,only);
        AlertDialog dialog=new DriveDialog(a).setTitle(kind).setView(u.scroll(box)).setNegativeButton("Zurück",null).create();
        u.action(box,"Speichern",DriveUi.GREEN,()->{
            try{
                String s=number.getText().toString().trim().replace(',','.');
                double n=reminder && s.isEmpty()?0:Double.parseDouble(s);
                if(!Double.isFinite(n)||n<0 || n>10000000 || (only.isChecked() && n==0) || (!reminder && Math.round(n*100)<=0))throw new NumberFormatException();
                if(reminder)db.getWritableDatabase().execSQL("INSERT INTO reminders(vehicle_id,kind,due,km) VALUES(?,?,?,?)",new Object[]{v,kind,only.isChecked()?0:cal.getTimeInMillis(),n});
                else db.getWritableDatabase().execSQL("INSERT INTO expenses(vehicle_id,kind,time,cents,note) VALUES(?,?,?,?,?)",new Object[]{v,kind,cal.getTimeInMillis(),Math.round(n*100),note.getText().toString()});
                dialog.dismiss();show();
            }catch(NumberFormatException e){number.setError("Wert prüfen");}
        });
        dialog.show();
    }

    void year(int y){
        LinearLayout box=u.column();
        String year=String.valueOf(y);
        String filter=" WHERE vehicle_id=? AND strftime('%Y',time/1000,'unixepoch','localtime')=?";
        double fuel=db.sum("SELECT sum(total) FROM fuel"+filter,v,year);
        double extra=db.sum("SELECT sum(cents) FROM expenses"+filter,v,year)/100;
        double[] km=new double[12],eur=new double[12];
        double sum=0,max=1,most=1;
        Calendar c=Calendar.getInstance();c.clear();c.set(y,0,1);
        for(int i=0;i<12;i++){
            long start=c.getTimeInMillis();c.add(Calendar.MONTH,1);
            String[] args={v,""+start,""+c.getTimeInMillis()};
            km[i]=db.sum("SELECT sum(meters) FROM trips WHERE vehicle_id=? AND started>=? AND started<?",args)/1000;
            String where=" WHERE vehicle_id=? AND time>=? AND time<?";
            eur[i]=db.sum("SELECT sum(total) FROM fuel"+where,args)+db.sum("SELECT sum(cents) FROM expenses"+where,args)/100;
            max=Math.max(max,km[i]);most=Math.max(most,eur[i]);sum+=km[i];
        }
        u.add(box,u.title(fmt("%.0f km · %.2f €",sum,fuel+extra),20,DriveUi.TEXT));
        u.add(box,u.text(fmt("Kraftstoff %.2f € · Sonstiges %.2f €",fuel,extra),14,DriveUi.MUTED));
        LinearLayout nav=u.row();u.add(box,nav);
        AlertDialog yearDialog=new DriveDialog(a).setTitle("Jahresbilanz "+y).setView(u.scroll(box)).setNegativeButton("Fertig",null).create();
        for(int i:new int[]{-1,1})nav.addView(u.button(""+(y+i),DriveUi.BLUE,false,()->{yearDialog.dismiss();year(y+i);}),new LinearLayout.LayoutParams(0,-2,1));
        u.add(box,u.text("Kilometer in Blau · Ausgaben in Grün",14,DriveUi.MUTED));
        for(int i=0;i<12;i++){
            u.add(box,u.text(fmt("%02d    %.1f km   ·   %.2f €",i+1,km[i],eur[i]),15,DriveUi.TEXT));
            bar(box,km[i]/max,DriveUi.BLUE);bar(box,eur[i]/most,DriveUi.GREEN);
        }
        yearDialog.show();
    }
    void bar(LinearLayout box,double fraction,int color){
        LinearLayout line=u.row();box.addView(line,-1,u.dp(7));line.setWeightSum(1);
        if(fraction>0){android.view.View b=new android.view.View(a);b.setBackgroundColor(color);line.addView(b,new LinearLayout.LayoutParams(0,u.dp(5),(float)fraction));}
    }
    void note(JSONObject t,Runnable reload){
        EditText e=new EditText(a);e.setText(t.optString("note",""));
        new DriveDialog(a).setTitle("Fahrtnotiz").setView(e).setPositiveButton("Speichern",(d,k)->{
            db.getWritableDatabase().execSQL("UPDATE trips SET note=? WHERE id=? AND vehicle_id=?",new Object[]{e.getText().toString().trim(),t.optString("id"),v});
            reload.run();
        }).setNegativeButton("Abbrechen",null).show();
    }
    void merge(JSONObject t,Runnable reload){
        JSONObject next=nextTrip(db,v,t.optString("id"));
        if(next==null||t.isNull("ended")||next.isNull("ended")){a.toast("Keine abgeschlossene Folgefahrt");return;}
        new DriveDialog(a).setTitle("Fahrten zusammenführen?")
          .setMessage(fmt("Folgefahrt am %s · %.1f km. Die erste Kategorie gilt für beide. Der Zeitabstand zählt als Pause. Diese Änderung ist endgültig.",date(next.optLong("started")),next.optDouble("meters")/1000))
          .setPositiveButton("Verbinden",(d,k)->{join(db,v,t.optString("id"),next.optString("id"));reload.run();}).setNegativeButton("Abbrechen",null).show();
    }
    static JSONObject nextTrip(Store db,String vehicle,String first){
        return db.query("SELECT b.* FROM trips a JOIN trips b ON a.vehicle_id=b.vehicle_id WHERE a.vehicle_id=? AND a.id=? AND (b.started>a.started OR (b.started=a.started AND b.id>a.id)) ORDER BY b.started,b.id LIMIT 1",vehicle,first).optJSONObject(0);
    }
    static void join(Store db,String v,String first,String second){
        SQLiteDatabase sql=db.getWritableDatabase();sql.beginTransaction();
        try{
            JSONObject b=nextTrip(db,v,first);
            if(b==null || b.isNull("ended") || !second.equals(b.optString("id"))
              ||db.sum("SELECT count(*) FROM trips WHERE id=? AND vehicle_id=? AND ended IS NOT NULL",first,v)!=1)return;
            sql.execSQL("UPDATE trips SET ended=?,meters=meters+?,note=trim(coalesce(note,'')||' '||?) WHERE id=?",new Object[]{b.optLong("ended"),b.optDouble("meters"),b.optString("note",""),first});
            sql.execSQL("UPDATE points SET trip=? WHERE trip=?",new Object[]{first,second});
            sql.execSQL("UPDATE fuel_trip SET trip=? WHERE trip=?",new Object[]{first,second});
            sql.delete("trips","id=?",new String[]{second});sql.setTransactionSuccessful();
        }finally{sql.endTransaction();}
    }
    static void commute(Context c,Store db,long id){
        if(!"1".equals(db.get("commute_"+db.vehicleArg(),"0")))return;
        Map<String,LatLong> m=new Places(c).all();
        LatLong h=m.get("Zuhause"),w=m.get("Arbeit");
        if(h==null||w==null||LocalRoute.distance(h.latitude,h.longitude,w.latitude,w.longitude)<400)return;
        String q="SELECT lat,lon FROM points WHERE trip=? ORDER BY time ";
        JSONObject f=db.query(q+"ASC LIMIT 1",""+id).optJSONObject(0),l=db.query(q+"DESC LIMIT 1",""+id).optJSONObject(0);
        if(f!=null&&l!=null&&((near(f,h)&&near(l,w))||(near(f,w)&&near(l,h))))
            db.getWritableDatabase().execSQL("UPDATE trips SET purpose='Arbeitsweg' WHERE id=? AND purpose=''",new Object[]{id});
    }
    static boolean near(JSONObject p,LatLong l){return LocalRoute.distance(p.optDouble("lat"),p.optDouble("lon"),l.latitude,l.longitude)<=200;}
}
