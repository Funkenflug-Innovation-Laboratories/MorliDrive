package at.mlautner.morlidrive;

import android.database.sqlite.SQLiteDatabase;
import android.graphics.*;
import android.view.View;
import android.widget.*;
import java.util.*;
import org.json.*;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.map.android.view.MapView;
import org.mapsforge.map.layer.overlay.FixedPixelCircle;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;

final class Journey99 {
    static long split(Store store,String vehicle,String id,long point){
        SQLiteDatabase sql=store.getWritableDatabase();
        sql.beginTransaction();
        try{
            JSONObject t=store.query("SELECT * FROM trips WHERE id=? AND vehicle_id=? AND ended IS NOT NULL",id,vehicle).optJSONObject(0);
            JSONObject p=store.query("SELECT time FROM points WHERE trip=? AND id=?",id,""+point).optJSONObject(0);
            if(t==null || p==null)return -1;
            long time=p.optLong("time");
            if(time<=t.optLong("started") || time>=t.optLong("ended"))return -1;
            JSONArray rows=store.query("SELECT id,lat,lon,time FROM points WHERE trip=? ORDER BY time,id",id);
            double total=0,before=0;int index=-1;
            for(int i=1;i<rows.length();i++){
                JSONObject a=rows.optJSONObject(i-1),b=rows.optJSONObject(i);
                long dt=b.optLong("time")-a.optLong("time");
                double d=LocalRoute.distance(a.optDouble("lat"),a.optDouble("lon"),b.optDouble("lat"),b.optDouble("lon"));
                if(dt>0 && dt<=15000 && d<=Math.max(35,dt*.085))total+=d;
                if(b.optLong("id")==point){before=total;index=i;}
            }
            if(index<1 || index>=rows.length()-1)return -1;
            double m=t.optDouble("meters",0);
            double first=m*(total>0?before/total:index/(rows.length()-1d));
            android.content.ContentValues nv=new android.content.ContentValues();
            nv.put("vehicle_id",vehicle);nv.put("started",time);nv.put("ended",t.optLong("ended"));
            nv.put("meters",m-first);nv.put("purpose",t.optString("purpose"));
            long second=sql.insertOrThrow("trips",null,nv);
            sql.execSQL("UPDATE trips SET ended=?,meters=? WHERE id=?",new Object[]{time,first,id});
            sql.execSQL("UPDATE points SET trip=? WHERE trip=? AND (time>? OR (time=? AND id>=?))",
                    new Object[]{second,id,time,time,point});
            sql.setTransactionSuccessful();
            return second;
        }finally{sql.endTransaction();}
    }

    static void linkFuel(Logbook book,String trip){
        JSONArray items=book.db.query("SELECT f.*,l.trip FROM fuel f LEFT JOIN fuel_trip l ON f.id=l.fuel_id WHERE f.vehicle_id=? AND (l.trip IS NULL OR l.trip=?) ORDER BY f.time DESC",book.vehicle,trip);
        if(items.length()==0){book.a.toast("Keine passenden Tankvorgänge");return;}
        String[] names=new String[items.length()];
        for(int i=0;i<names.length;i++){
            JSONObject row=items.optJSONObject(i);
            names[i]=(row.isNull("trip")?"Zuordnen · ":"Lösen · ")+Garage.date(row.optLong("time"))+
                    Garage.fmt(" · %.2f € · ",row.optDouble("total"))+row.optString("station","");
        }
        new DriveDialog(book.a).setTitle("Tankbeleg zur Fahrt").setItems(names,(d,i)->{
            JSONObject row=items.optJSONObject(i);
            if(!book.a.settingsAllowed() || !book.vehicle.equals(book.db.vehicleArg()))return;
            if(row.isNull("trip"))book.db.getWritableDatabase().execSQL(
                    "INSERT OR IGNORE INTO fuel_trip SELECT f.id,t.id FROM fuel f JOIN trips t ON t.vehicle_id=f.vehicle_id WHERE f.id=? AND t.id=? AND t.vehicle_id=?",
                    new Object[]{row.optLong("id"),trip,book.vehicle});
            else book.db.getWritableDatabase().delete("fuel_trip","fuel_id=? AND trip=?",new String[]{row.optString("id"),trip});
            book.show();
        }).show();
    }

    static String comparison(Store store,String vehicle,Calendar start){
        StringBuilder text=new StringBuilder();
        for(int unit:new int[]{Calendar.MONTH,Calendar.YEAR}){
            Calendar c=(Calendar)start.clone();
            if(unit==Calendar.YEAR)c.set(Calendar.MONTH,0);
            long now=c.getTimeInMillis();
            c.add(unit,1);long end=c.getTimeInMillis();
            c.add(unit,-2);
            String query="SELECT sum(meters)/1000.0 FROM trips WHERE vehicle_id=? AND started>=? AND started<?";
            double current=store.sum(query,vehicle,""+now,""+end);
            double past=store.sum(query,vehicle,""+c.getTimeInMillis(),""+now);
            if(text.length()>0)text.append("\n");
            text.append(unit==Calendar.MONTH?"Monat / Vormonat":"Jahr / Vorjahr")
                .append(Garage.fmt("   %.1f / %.1f km",current,past));
        }
        return text.toString();
    }

    static void places(Logbook book){
        JSONArray rows=book.db.query("SELECT p.lat,p.lon FROM trips t JOIN points p ON p.id=(SELECT id FROM points WHERE trip=t.id ORDER BY time DESC,id DESC LIMIT 1) WHERE t.vehicle_id=? AND t.ended IS NOT NULL ORDER BY t.started DESC LIMIT 300",book.vehicle);
        List<LatLong> centers=new ArrayList<>();List<Integer> counts=new ArrayList<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.optJSONObject(i);LatLong p=new LatLong(row.optDouble("lat"),row.optDouble("lon"));
            int k=0;
            while(k<centers.size() && centers.get(k).sphericalDistance(p)>120)k++;
            if(k==centers.size()){centers.add(p);counts.add(1);}else counts.set(k,counts.get(k)+1);
        }
        List<Integer> ids=new ArrayList<>();
        for(int i=0;i<centers.size();i++)if(counts.get(i)>=3)ids.add(i);
        ids.sort((i,j)->counts.get(j)-counts.get(i));
        if(ids.isEmpty()){book.a.toast("Noch kein Ziel dreimal besucht");return;}
        String[] labels=new String[ids.size()];
        for(int i=0;i<labels.length;i++){
            int k=ids.get(i);LatLong p=centers.get(k);
            labels[i]=String.format(Locale.ROOT,"%d Ankünfte · %.5f, %.5f",counts.get(k),p.latitude,p.longitude);
        }
        new DriveDialog(book.a).setTitle("Häufige Ziele · letzte 300 Fahrten").setItems(labels,(d,i)->{
            EditText name=new EditText(book.a);name.setHint("Neuer Favorit");
            new DriveDialog(book.a).setTitle(labels[i]).setView(name).setPositiveButton("Speichern",(x,y)->{
                String s=name.getText().toString().trim();Places places=new Places(book.a);
                if(s.isEmpty() || places.all().containsKey(s)){book.a.toast("Neuen Namen wählen");return;}
                places.save(s,centers.get(ids.get(i)));book.a.toast("Favorit gespeichert");
            }).setNegativeButton("Zurück",null).show();
        }).show();
    }

    static final class Plot extends View {
        final JSONArray rows;
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path speed=new Path(),voltage=new Path();
        int at;
        Plot(MainActivity a,JSONArray data){super(a);rows=data;}
        @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
            paint.setStrokeWidth(3);paint.setStyle(Paint.Style.STROKE);
            float step=getWidth()/(float)Math.max(1,rows.length()-1);
            for(String key:new String[]{"kmh","volts"}){
                Path line=key.equals("kmh")?speed:voltage;line.reset();
                float y=0;boolean valid=false;
                for(int i=0;i<rows.length();i++){
                    double value=rows.optJSONObject(i).optDouble(key);
                    if(!Double.isFinite(value)){valid=false;continue;}
                    float next=getHeight()*(1-(float)Math.max(0,Math.min(1,key.equals("kmh")?value/160:(value-9)/8)));
                    if(valid)line.lineTo(i*step,next);else line.moveTo(i*step,next);
                    valid=true;y=next;
                }
            }
        }
        @Override protected void onDraw(Canvas c){
            float step=getWidth()/(float)Math.max(1,rows.length()-1);
            paint.setColor(DriveUi.BLUE);c.drawPath(speed,paint);
            paint.setColor(DriveUi.AMBER);c.drawPath(voltage,paint);
            paint.setColor(DriveUi.GREEN);c.drawLine(at*step,0,at*step,getHeight(),paint);
        }
    }

    static void player(Logbook book,String id,JSONArray rows,MapView map,List<LatLong> pts,LinearLayout box,android.app.AlertDialog dialog){
        DriveUi u=book.ui;
        TextView data=u.text("",14,DriveUi.TEXT);u.add(box,data);
        Plot plot=new Plot(book.a,rows);box.addView(plot,-1,u.dp(46));
        SeekBar seek=new SeekBar(book.a);seek.setMax(rows.length()-1);box.addView(seek,-1,u.dp(42));
        org.mapsforge.core.graphics.Paint paint=AndroidGraphicFactory.INSTANCE.createPaint();
        paint.setColor(DriveUi.BLUE);
        FixedPixelCircle cursor=new FixedPixelCircle(pts.get(0),u.dp(9),paint,RouteOverlay.stroke(0xffffffff,u.dp(2)));
        map.getLayerManager().getLayers().add(cursor);
        LinearLayout buttons=u.row();box.addView(buttons);
        Button run=u.button("Abspielen",DriveUi.GREEN,false,()->{});
        class Player implements Runnable,SeekBar.OnSeekBarChangeListener {
            boolean active;
            void display(int pos){
                JSONObject r=rows.optJSONObject(pos);
                String stamp=new java.text.SimpleDateFormat("HH:mm:ss",Locale.GERMANY).format(new Date(r.optLong("time")));
                data.setText(stamp+Garage.fmt("   %.0f km/h",r.optDouble("kmh"))+"   "+metric(r,"rpm","%.0f U/min")+"\n"+
                        metric(r,"coolant","%.0f °C")+"   "+metric(r,"volts","%.1f V")+"   "+metric(r,"flow","%.1f l/h")+
                        "   "+metric(r,"tank","%.0f %%"));
                cursor.setLatLong(pts.get(pos));cursor.requestRedraw();plot.at=pos;plot.invalidate();
            }
            void pause(){active=false;seek.removeCallbacks(this);run.setText("Abspielen");}
            public void run(){
                if(!active || !dialog.isShowing())return;
                int i=seek.getProgress();
                if(i==seek.getMax()){pause();return;}
                seek.setProgress(i+1);
                long dt=rows.optJSONObject(i+1).optLong("time")-rows.optJSONObject(i).optLong("time");
                seek.postDelayed(this,Math.max(60,Math.min(1000,dt/5)));
            }
            public void onProgressChanged(SeekBar s,int i,boolean user){display(i);}
            public void onStartTrackingTouch(SeekBar s){pause();}
            public void onStopTrackingTouch(SeekBar s){}
        }
        Player p=new Player();seek.setOnSeekBarChangeListener(p);p.display(0);
        run.setOnClickListener(v->{
            if(p.active){p.pause();return;}
            if(seek.getProgress()==seek.getMax())seek.setProgress(0);
            p.active=true;run.setText("Pause");p.run();
        });
        Button cut=u.button("Hier teilen",DriveUi.AMBER,false,()->{
            p.pause();int index=seek.getProgress();
            if(index==0 || index==seek.getMax()){book.a.toast("Punkt innerhalb der Fahrt wählen");return;}
            new DriveDialog(book.a).setTitle("Fahrt an diesem Punkt teilen?")
                .setMessage("Die Gesamtdistanz bleibt erhalten. Notiz und Tankbelege bleiben beim ersten Teil.")
                .setPositiveButton("Teilen",(d,k)->{
                    if(!book.a.settingsAllowed())return;
                    long next=split(book.db,book.vehicle,id,rows.optJSONObject(index).optLong("id"));
                    if(next<0){book.a.toast("Nur abgeschlossene Fahrten teilen");return;}
                    dialog.dismiss();book.show();
                }).setNegativeButton("Zurück",null).show();
        });
        for(Button b:new Button[]{run,cut})buttons.addView(b,new LinearLayout.LayoutParams(0,-2,1));
        dialog.setOnDismissListener(x->{p.pause();map.destroyAll();});
    }
    static String metric(JSONObject row,String key,String format){
        return row.isNull(key)?"–":Garage.fmt(format,row.optDouble(key));
    }
}
