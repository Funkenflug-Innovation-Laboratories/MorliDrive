package at.mlautner.morlidrive;

import android.app.job.*;
import android.content.*;
import android.database.sqlite.SQLiteDatabase;
import android.widget.*;
import java.util.*;
import org.json.*;

/** Fetch metadata only. Monetary entries always need review. */
public final class PaperJob extends JobService {
    private static final int ID=990;
    private volatile JobParameters running;
    static String base(Store db){return db.get("paperless_url","");}
    static boolean enabled(Store db){
        String url=base(db);return !url.isEmpty() && url.equals(db.get("paper99_server",""));
    }
    static void enable(Context c,Store db,boolean on){
        JobScheduler js=c.getSystemService(JobScheduler.class);
        if(!on){db.set("paper99_server","");js.cancel(ID);return;}
        if(base(db).isEmpty() || new FuelTags(db).id==0)throw new IllegalStateException();
        JobInfo job=new JobInfo.Builder(ID,new ComponentName(c,PaperJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true)
                .setPeriodic(6*3600000L).build();
        if(js.schedule(job)!=JobScheduler.RESULT_SUCCESS)throw new IllegalStateException();
        db.set("paper99_server",base(db));
    }
    @Override public boolean onStartJob(JobParameters p){
        running=p;
        new Thread(()->{
            boolean retry=false;
            try(Store db=new Store(this)){
                if(enabled(db))fetch(this,db,()->running==p && enabled(db));
            }catch(Exception unavailable){retry=true;}
            if(running==p)jobFinished(p,retry);
        },"Paperless-Abgleich").start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters p){running=null;return true;}
    static String cache(Store db,String suffix){
        return "paper99_"+db.vehicleArg()+"_"+new FuelTags(db).id+"_"+base(db)+"_"+suffix;
    }
    static void fetch(Context c,Store db,java.util.function.BooleanSupplier active)throws Exception{
        String url=base(db);
        FuelTags tags=new FuelTags(db);
        if(url.isEmpty() || tags.id==0)throw new IllegalStateException();
        String key=new ApiCredentials(c,"paperless").load(url);
        if(key.isEmpty())throw new IllegalStateException();
        for(boolean service:new boolean[]{false,true}){
            String filter=service?"tag:Wartung":db.get("fuel_query","tag:Tankbeleg");
            JSONArray list=new JSONArray();
            HashSet<Long> seen=new HashSet<>();
            for(int page=1;page<=10;page++){
                if(!active.getAsBoolean())return;
                JSONObject result=HomeLabApi.fuelPage(url,key,filter,page,tags.id);
                JSONArray docs=result.getJSONArray("results");
                for(int i=0;i<docs.length();i++){
                    JSONObject doc=docs.getJSONObject(i);
                    long id=doc.optLong("id");
                    if(id<=0 || !tags.accepts(doc) || !seen.add(id) || db.hasReceipt(""+id))continue;
                    list.put(new JSONObject().put("id",id).put("title",doc.optString("title")).put("created",doc.optString("created")).put("tags",doc.getJSONArray("tags")));
                }
                if(result.isNull("next") || result.optString("next").isEmpty())break;
            }
            if(!active.getAsBoolean() || !url.equals(base(db)) || db.activeVehicle()!=tags.vehicle || new FuelTags(db).id!=tags.id)return;
            db.set(cache(db,service?"service":"fuel"),list.toString());
        }
        db.set(cache(db,"time"),""+System.currentTimeMillis());
    }
    static JSONArray pending(Store db,boolean service){
        JSONArray fresh=new JSONArray();
        try{
            JSONArray items=new JSONArray(db.get(cache(db,service?"service":"fuel"),"[]"));
            FuelTags tags=new FuelTags(db);
            for(int i=0;i<items.length();i++){
                JSONObject row=items.getJSONObject(i);
                if(tags.accepts(row) && !db.hasReceipt(row.getString("id")))fresh.put(row);
            }
        }catch(JSONException bad){return new JSONArray();}
        return fresh;
    }
    static boolean book(Store db,String vehicle,JSONObject doc,long cents,long time){
        SQLiteDatabase sql=db.getWritableDatabase();
        sql.beginTransaction();
        try{
            long id=doc.optLong("id");
            if(cents<=0 || id<=0 || !db.vehicleArg().equals(vehicle) || !new FuelTags(db).accepts(doc) || db.hasReceipt(""+id))return false;
            ContentValues row=new ContentValues();
            row.put("vehicle_id",vehicle);row.put("time",time);row.put("kind","Wartung");
            row.put("note",doc.optString("title")+" · Paperless #"+id);row.put("cents",cents);
            long expense=sql.insertOrThrow("expenses",null,row);
            sql.execSQL("INSERT INTO service_receipt VALUES(?,?)",new Object[]{""+id,expense});
            sql.setTransactionSuccessful();return true;
        }finally{sql.endTransaction();}
    }
    static String stamp(long time){
        return time<=0?"Noch kein Abgleich":new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.GERMANY).format(new Date(time));
    }
    static void menu(MainActivity a,Store db,FuelModule module){
        if(!a.settingsAllowed())return;
        DriveUi ui=new DriveUi(a);
        String vehicle=db.vehicleArg(),url=base(db);
        LinearLayout box=ui.column();
        android.app.AlertDialog dialog=new DriveDialog(a).setTitle("Abgleich · "+db.vehicle().optString("name")).setView(ui.scroll(box)).setNegativeButton("Zurück",null).create();
        ui.add(box,ui.text("Dawarich · letzter bestätigter Punkt\n"+stamp(Telemetry.number(db,"last_dawarich",0))+
                " · "+(int)db.sum("SELECT count(*) FROM points WHERE synced=0")+" offen · "+(SyncJob.enabled(db)?"automatisch":"manuell"),14,DriveUi.TEXT));
        ui.add(box,ui.text("Paperless · "+stamp(Telemetry.number(db,cache(db,"time"),0))+
                "\nAlle sechs Stunden die letzten 200 Treffer je Filter beim aktiven Fahrzeug abrufen. Tankbeleg bzw. Wartung plus Fahrzeug-Tag. Beträge vor dem Buchen prüfen.",14,DriveUi.MUTED));
        ui.action(box,enabled(db)?"Automatischen Abruf ausschalten":"Automatischen Abruf einschalten",DriveUi.BLUE,()->{
            try{enable(a,db,!enabled(db));dialog.dismiss();menu(a,db,module);}
            catch(Exception e){a.toast("Server und Fahrzeug-Tag prüfen");}
        });
        Button refresh=ui.button("Jetzt abgleichen",DriveUi.GREEN,false,()->{});ui.add(box,refresh);
        refresh.setOnClickListener(v->{
            refresh.setEnabled(false);refresh.setText("Abruf läuft …");
            new Thread(()->{
                boolean ok=false;
                try(Store worker=new Store(a.getApplicationContext())){
                    fetch(a,worker,()->vehicle.equals(worker.vehicleArg()) && url.equals(base(worker)));ok=true;
                }catch(Exception unavailable){}
                boolean done=ok;
                a.runOnUiThread(()->{
                    if(a.isDestroyed() || !dialog.isShowing())return;
                    dialog.dismiss();
                    if(!done)a.toast("Abruf fehlgeschlagen · Server, Token und Tags prüfen");
                    menu(a,db,module);
                });
            },"Paperless").start();
        });
        JSONArray fuel=pending(db,false);
        ui.action(box,"Tankbelege · "+fuel.length(),DriveUi.BLUE,()->{
            if(!vehicle.equals(db.vehicleArg()) || !url.equals(base(db)))return;
            dialog.dismiss();module.cached(fuel);
        });
        JSONArray rows=pending(db,true);
        ui.add(box,ui.title("Wartung · "+rows.length(),17,DriveUi.AMBER));
        for(int i=0;i<rows.length();i++){
            JSONObject doc=rows.optJSONObject(i);
            ui.action(box,doc.optString("title")+" · #"+doc.optLong("id"),DriveUi.TEXT,()->{
                LinearLayout form=ui.column();
                EditText amount=ui.field(form,"Rechnungsbetrag in €","0,00","",8194);
                String date=doc.optString("created","");
                EditText day=ui.field(form,"Rechnungsdatum","JJJJ-MM-TT",date.substring(0,Math.min(10,date.length())),1);
                new DriveDialog(a).setTitle(doc.optString("title")).setView(form).setPositiveButton("Übernehmen",(d,k)->{
                    if(!a.settingsAllowed() || !url.equals(base(db)))return;
                    try{
                        long cents=new java.math.BigDecimal(amount.getText().toString().replace(',','.')).movePointRight(2).longValueExact();
                        long time=java.time.LocalDate.parse(day.getText().toString()).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
                        if(!book(db,vehicle,doc,cents,time)){a.toast("Betrag, Fahrzeug oder Duplikat prüfen");return;}
                        dialog.dismiss();menu(a,db,module);
                    }catch(RuntimeException invalid){a.toast("Datum und Betrag prüfen");}
                }).setNegativeButton("Abbrechen",null).show();
            });
        }
        dialog.show();
    }
}
