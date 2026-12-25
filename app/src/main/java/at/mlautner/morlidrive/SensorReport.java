package at.mlautner.morlidrive;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.widget.LinearLayout;
import java.io.*;
import java.util.*;

final class SensorReport {
    static final int SAVE=1010;
    static final class Stat {
        int n;
        double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY,sum;
        void add(double v){
            if(!Double.isFinite(v))return;
            n++; sum+=v;min=Math.min(v,min);max=Math.max(v,max);
        }
    }

    // Only the time and OBD channels leave the database. Keep gaps empty.
    static Stat[] read(Store db,String vehicle,String trip,Writer out)throws IOException{
        Stat[] stats=new Stat[Telemetry.KEYS.length];
        StringBuilder cols=new StringBuilder("p.time");
        for(int i=0;i<stats.length;i++){
            stats[i]=new Stat();
            cols.append(",s.").append(Telemetry.KEYS[i]);
        }
        try(Cursor c=db.getReadableDatabase().rawQuery("SELECT "+cols+
                " FROM trips t JOIN points p ON t.id=p.trip LEFT JOIN samples s ON s.point=p.id"+
                " WHERE t.vehicle_id=? AND t.id=? AND t.ended IS NOT NULL ORDER BY p.time,p.id",
                new String[]{vehicle,trip})){
            if(out!=null){
                if(c.getCount()==0)throw new IOException();
                out.write("\ufeffZeit UTC");
                for(int pid:Telemetry.PIDS){
                    ObdCodec.Signal sig=ObdCodec.find(pid);
                    out.write(";"+sig.name+" ["+sig.unit+"]");
                }
                out.write("\r\n");
            }
            java.text.SimpleDateFormat fmt=new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",Locale.ROOT);
            fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
            while(c.moveToNext()){
                if(out!=null)out.write(fmt.format(new Date(c.getLong(0))));
                for(int i=0;i<stats.length;i++){
                    if(out!=null)out.write(';');
                    if(c.isNull(i+1))continue;
                    double v=c.getDouble(i+1);
                    stats[i].add(v);
                    if(out!=null && Double.isFinite(v))out.write(Double.toString(v).replace('.',','));
                }
                if(out!=null)out.write("\r\n");
            }
        }
        return stats;
    }

    static void show(MainActivity a,String vehicle,String trip,String title){
        new Thread(()->{
            try(Store db=new Store(a.getApplicationContext())){
                Stat[] stats=read(db,vehicle,trip,null);
                a.runOnUiThread(()->{
                    if(a.isFinishing() || a.isDestroyed() || !a.settingsAllowed())return;
                    DriveUi ui=new DriveUi(a);
                    LinearLayout box=ui.column();
                    ui.add(box,ui.text(title+"\nMittel pro GPS-Punkt mit gültigem Messwert. Lücken zählen nicht als null.",14,DriveUi.MUTED));
                    boolean any=false;
                    for(int i=0;i<stats.length;i++){
                        Stat r=stats[i];
                        if(r.n==0)continue;
                        any=true;
                        ObdCodec.Signal sig=ObdCodec.find(Telemetry.PIDS[i]);
                        LinearLayout card=ui.card(box,sig.name,DriveUi.TEXT);
                        String f="%."+Math.max(1,sig.decimals)+"f";
                        ui.add(card,ui.title(Logbook.fmt("Ø "+f+" "+sig.unit.replace("%","%%"),r.sum/r.n),20,DriveUi.BLUE));
                        ui.add(card,ui.text(Logbook.fmt("Min "+f+"   ·   Max "+f+"\n%d Punkte",r.min,r.max,r.n),14,DriveUi.MUTED));
                    }
                    if(!any)ui.add(box,ui.text("Keine OBD-Werte für diese Fahrt. Aufzeichnung unter Sensoren und Fahrzeug prüfen.",16,DriveUi.TEXT));
                    else ui.action(box,"CSV speichern · ohne Positionen",DriveUi.GREEN,()->{
                        a.sensorExport=new String[]{vehicle,trip};
                        a.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                                .setType("text/csv").putExtra(Intent.EXTRA_TITLE,"Spurfalke-OBD-"+trip+".csv"),SAVE);
                    });
                    new DriveDialog(a).setTitle("OBD-Auswertung").setView(ui.scroll(box)).setNegativeButton("Zurück",null).show();
                });
            }catch(Exception e){a.runOnUiThread(()->a.toast("Auswertung nicht verfügbar"));}
        }).start();
    }

    static void save(MainActivity a,Uri uri){
        String[] ids=a.sensorExport;
        a.sensorExport=null;
        if(ids==null){a.toast("Bitte Export erneut starten");return;}
        new Thread(()->{
            try(Store db=new Store(a.getApplicationContext());
                Writer out=new BufferedWriter(new OutputStreamWriter(a.getContentResolver().openOutputStream(uri,"wt"),"UTF-8"))){
                read(db,ids[0],ids[1],out);
            }catch(Exception e){a.runOnUiThread(()->a.toast("CSV konnte nicht gespeichert werden"));return;}
            a.runOnUiThread(()->a.toast("OBD-Daten gespeichert"));
        }).start();
    }
}
