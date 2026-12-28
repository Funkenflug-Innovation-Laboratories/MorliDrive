package at.mlautner.morlidrive;

import android.app.AlertDialog;
import android.content.*;
import android.hardware.*;
import android.os.SystemClock;
import android.widget.*;

/** A relative yaw reference in device coordinates. It does not imply true north. */
final class StandstillZero implements SensorEventListener {
    static double align(TripEngine.Fix f,long now,double raw){
        if(!f.valid() || f.kmh<8 || f.accuracy>20 || now<f.mono || now-f.mono>1200 ||
                !Double.isFinite(raw) || !Double.isFinite(f.measuredCourse))return Double.NaN;
        return MapMode.delta(raw,f.measuredCourse);
    }
    static boolean parked(boolean driving,double gps,double obd){
        return !driving && !(gps>=3) && !(obd>0);
    }
    static boolean parked(){
        long now=SystemClock.elapsedRealtime();
        TripEngine.Fix f=DriveService.latest;
        double gps=f!=null && now-f.mono<5000?f.kmh:Double.NaN;
        return parked(DriveService.driving,gps,SpeedDial.liveObd(ObdClient.latest,now));
    }
    static final class Stable {
        private float[] first;
        private long since,previous;
        private int count;
        void reset(){first=null;count=0;}
        boolean accept(float[] r,long ms){
            if(first==null || ms<=previous || ms-previous>250 || !still(first,r)){
                first=r.clone();since=ms;count=0;
            }
            previous=ms;
            count++;
            return count>=8 && ms-since>=600;
        }
        // trace(A transpose * B) = 1 + 2 cos(rotation angle)
        private static boolean still(float[] a,float[] b){
            double trace=0;
            for(int i=0;i<9;i++)trace+=a[i]*b[i];
            return trace>=1+2*Math.cos(Math.toRadians(2));
        }
    }

    private final Stable stable=new Stable();
    private final SensorManager sensors;
    private final SharedPreferences prefs;
    private final float[] matrix=new float[9];
    private final TextView message;
    private final AlertDialog dialog;
    private final Runnable timeout=()->fail("Kein stabiler Sensorwert. Handy ruhig halten und Magnetquellen prüfen.");
    private boolean done;
    private StandstillZero(Context c){
        sensors=c.getSystemService(SensorManager.class);
        prefs=MapScene.settings(c);
        DriveUi ui=new DriveUi(c);
        LinearLayout box=ui.column();
        message=ui.text("Handy in der Halterung ruhig lassen …",16,DriveUi.TEXT);
        ui.add(box,message);
        dialog=new DriveDialog(c).setTitle("Jetzt geradeaus").setView(ui.scroll(box))
            .setNegativeButton("Abbrechen",null).create();
        dialog.setOnDismissListener(d->stop());
    }
    static void show(Context c){
        if(NavTools.locked(c)){
            Toast.makeText(c,"Bitte erst nach Fahrtende im Stand nullsetzen.",Toast.LENGTH_LONG).show();
            return;
        }
        StandstillZero capture=new StandstillZero(c);
        capture.start();
    }
    private void start(){
        dialog.show();
        Sensor sensor=sensors==null?null:sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        if(sensor==null || !sensors.registerListener(this,sensor,SensorManager.SENSOR_DELAY_GAME)){
            fail("Rotationssensor nicht verfügbar.");return;
        }
        message.postDelayed(timeout,8000);
    }
    private void stop(){
        done=true;
        message.removeCallbacks(timeout);
        if(sensors!=null)sensors.unregisterListener(this);
    }
    private void finish(String text){
        stop();
        message.setText(text);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setText(android.R.string.ok);
    }
    private void fail(String reason){
        if(!done)finish(reason+" Bisherige Einstellung unverändert.");
    }
    @Override public void onAccuracyChanged(Sensor sensor,int accuracy){}
    @Override public void onSensorChanged(SensorEvent event){
        if(done || !dialog.isShowing() || !dialog.getWindow().getDecorView().hasWindowFocus())return;
        if(NavTools.locked(message.getContext())){fail("Fahrzeug bewegt sich.");return;}
        if(event.accuracy==SensorManager.SENSOR_STATUS_UNRELIABLE ||
                event.values.length>4 && event.values[4]>.52f ||
                SystemClock.elapsedRealtimeNanos()-event.timestamp>250000000L){
            stable.reset();return;
        }
        SensorManager.getRotationMatrixFromVector(matrix,event.values);
        if(!stable.accept(matrix,event.timestamp/1000000L))return;
        save(prefs,matrix);
        finish("0° · Geradeaus gespeichert. Kompass und Gyroskop sind aktiv. Beim Losfahren gleicht GPS die Richtung ab. Nach dem Umsetzen erneut nullsetzen.");
    }
    static void save(SharedPreferences prefs,float[] matrix){
        float[] axis=MountCompass.forward(matrix,0);
        prefs.edit().putFloat("mountX",axis[0]).putFloat("mountY",axis[1]).putFloat("mountZ",axis[2])
             .putBoolean("mount",true).putBoolean("mountZero",true).remove("mountOffset").apply();
    }
}
