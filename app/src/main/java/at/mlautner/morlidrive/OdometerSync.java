package at.mlautner.morlidrive;

import android.os.SystemClock;
import android.widget.*;
import java.util.Locale;

final class OdometerSync {
    static double reading(ObdClient.Snapshot data,String adapter){
        if(data==null || adapter.isEmpty() || !adapter.equals(data.adapter))return Double.NaN;
        double km=data.get(0xA6);
        return km>0 && km<10000000 ? km : Double.NaN;
    }

    static boolean stationary(ObdClient.Snapshot data){
        TripEngine.Fix f=DriveService.latest;
        return data!=null && data.stopped() && (f==null ||
            SystemClock.elapsedRealtime()-f.mono>TripEngine.MAX_GAP_MS || f.kmh<3);
    }

    static void attach(MainActivity activity,Store db,DriveUi ui,LinearLayout card,EditText field){
        long vehicle=db.activeVehicle();
        TextView values=ui.text("",16,DriveUi.TEXT);
        ui.add(card,values);
        Button sync=ui.button("Sync · OBD → GPS",DriveUi.GREEN,false,()->{
            ObdClient.Snapshot data=ObdClient.latest;
            double target=reading(data,db.obdMac());
            if(NavTools.locked(activity) || !Double.isFinite(target) || vehicle!=db.activeVehicle())return;
            new DriveDialog(activity).setTitle("GPS-Zähler abgleichen?")
                .setMessage(Garage.fmt("GPS-Zähler der App auf %,.1f km setzen? Fahrten und Fahrzeug bleiben unverändert.",target))
                .setNegativeButton("Abbrechen",null)
                .setPositiveButton("Übernehmen",(dialog,which)->{
                    ObdClient.Snapshot now=ObdClient.latest;
                    if(vehicle!=db.activeVehicle() || NavTools.locked(activity) || reading(now,db.obdMac())!=target){
                        Toast.makeText(activity,"Werte geändert. Bitte erneut prüfen.",Toast.LENGTH_LONG).show();
                        return;
                    }
                    db.calibrate(target);
                    field.setText(String.format(Locale.US,"%.1f",target));
                    Toast.makeText(activity,"GPS-Zähler abgeglichen",Toast.LENGTH_SHORT).show();
                }).show();
        });
        sync.setEnabled(false);
        ui.add(card,sync);
        values.post(new Runnable(){
            public void run(){
                if(!values.isAttachedToWindow() || activity.isDestroyed())return;
                ObdClient.Snapshot data=ObdClient.latest;
                double km=reading(data,db.obdMac());
                boolean known=db.calibrated(),available=Double.isFinite(km) && vehicle==db.activeVehicle();
                double gps=db.odo();
                String message="GPS · "+(known?Garage.fmt("%,.1f km",gps):"nicht kalibriert")
                    +"\nOBD · "+(available?Garage.fmt("%,.1f km",km):"kein aktueller Kilometerstand");
                if(known && available)message+=Garage.fmt("\nDifferenz (OBD − GPS) · %+.1f km",km-gps);
                if(available && NavTools.locked(activity))message+="\nSync bei 0 km/h laut OBD";
                values.setText(message);
                sync.setEnabled(available && !NavTools.locked(activity));
                values.postDelayed(this,1000);
            }
        });
    }
}
