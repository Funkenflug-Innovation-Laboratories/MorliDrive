package at.mlautner.morlidrive;

import android.app.AlertDialog;
import android.location.GnssStatus;
import android.location.LocationManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;

/** Listen only while the driver has the GPS panel open. */
final class GpsPanel extends GnssStatus.Callback implements Runnable {
    private final Handler timer=new Handler(Looper.getMainLooper());
    private final LocationManager manager;
    private final TextView accuracy,satellites,age;
    private long received=-1;
    private int used,visible;
    private boolean registered;

    GpsPanel(MainActivity activity){
        manager=activity.getSystemService(LocationManager.class);
        DriveUi ui=new DriveUi(activity);
        LinearLayout box=ui.column();
        LinearLayout fix=ui.card(box,"Genauigkeit",DriveUi.BLUE);
        accuracy=ui.title("–",28,DriveUi.TEXT);
        age=ui.text("",14,DriveUi.MUTED);
        ui.add(fix,accuracy);
        ui.add(fix,age);
        LinearLayout counts=ui.card(box,"Satelliten",DriveUi.GREEN);
        satellites=ui.title("Warte auf Empfang …",18,DriveUi.TEXT);
        ui.add(counts,satellites);
        AlertDialog dialog=new DriveDialog(activity).setTitle("GPS-Empfang")
                .setView(ui.scroll(box)).setNegativeButton("Schließen",null).create();
        dialog.setOnDismissListener(d->{
            timer.removeCallbacks(this);
            if(registered)try{manager.unregisterGnssStatusCallback(this);}catch(RuntimeException ignored){}
            registered=false;
        });
        dialog.show();
        if(manager!=null && activity.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
                ==android.content.pm.PackageManager.PERMISSION_GRANTED){
            try{registered=manager.registerGnssStatusCallback(this,timer);}catch(RuntimeException ignored){}
        }
        run();
    }

    @Override public void onStopped(){received=-1;}
    @Override public void onSatelliteStatusChanged(GnssStatus status){
        visible=status.getSatelliteCount();
        used=0;
        for(int i=0;i<visible;i++)if(status.usedInFix(i))used++;
        received=SystemClock.elapsedRealtime();
    }
    @Override public void run(){
        long now=SystemClock.elapsedRealtime();
        TripEngine.Fix f=DriveService.lastMeasurement;
        if(f!=null && now-f.mono<=10000 && f.accuracy>0 && f.accuracy<999){
            accuracy.setText(String.format(Locale.GERMANY,"± %.1f m",f.accuracy));
            age.setText("Letzte Messung vor "+Math.max(0,(now-f.mono)/1000)+" s");
        }else{
            accuracy.setText("–");
            age.setText("Keine aktuelle Positionsmessung");
        }
        satellites.setText(!registered?"Satellitendaten nicht verfügbar":
                received<0 || now-received>10000?"Warte auf Satellitendaten …":
                used+" verwendet · "+visible+" in Sicht");
        timer.postDelayed(this,1000);
    }
}
