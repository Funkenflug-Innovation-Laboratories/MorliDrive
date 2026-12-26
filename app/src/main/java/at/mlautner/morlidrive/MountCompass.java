package at.mlautner.morlidrive;

import android.content.*;
import android.hardware.*;
import android.os.SystemClock;
import android.widget.*;

/** Display only. The Android rotation vector combines gyro, gravity and magnetic field. */
final class MountCompass implements SensorEventListener {
    private final SensorManager sensors;
    private final Sensor vector;
    private final SharedPreferences prefs;
    private final Runnable redraw;
    private final float[] matrix=new float[9];
    private float[] axis;
    private boolean listening;
    private long lastEvent,lastFix=-1;
    private double offset;
    private double course=Double.NaN,bias;
    private final Calibration learning=new Calibration();

    MountCompass(Context context,Runnable redraw){
        sensors=context.getSystemService(SensorManager.class);
        vector=sensors==null?null:sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        prefs=MapScene.settings(context);
        this.redraw=redraw;
    }

    static void controls(Context c,DriveUi ui,LinearLayout box,Runnable dismiss){
        SensorManager manager=c.getSystemService(SensorManager.class);
        SharedPreferences p=MapScene.settings(c);
        ui.add(box,ui.title("Kompass & Gyroskop",16,DriveUi.BLUE));
        if(manager==null || manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)==null){
            ui.add(box,ui.text("Kein Rotationssensor verfügbar. GPS bleibt aktiv.",14,DriveUi.TEXT));
            return;
        }
        boolean enabled=p.getBoolean("mount",false);
        boolean ready=p.contains("mountX");
        String state=!enabled?"GPS aktiv":p.getBoolean("mountZero",false)?
            (p.contains("mountOffset")?"0° gespeichert · GPS abgeglichen":"0° gespeichert · GPS-Abgleich beim Losfahren"):
            ready?"Halterung kalibriert":"Warte auf gerade Fahrt";
        ui.add(box,ui.text(state+"\nHandy im Stand fest montieren und „Jetzt geradeaus“ antippen. Nach dem Umsetzen erneut nullsetzen.",14,DriveUi.TEXT));
        ui.action(box,"Jetzt geradeaus · 0°",DriveUi.GREEN,()->{dismiss.run();StandstillZero.show(c);});
        ui.add(box,ui.text("Alternativ im Stand starten und danach mit offener Karte 4 Sekunden geradeaus fahren (ab 15 km/h).",14,DriveUi.TEXT));
        ui.action(box,"Über Geradeausfahrt kalibrieren",DriveUi.BLUE,()->{
            if(!StandstillZero.parked()){
                Toast.makeText(c,"Bitte erst nach Fahrtende kalibrieren",Toast.LENGTH_SHORT).show();
                return;
            }
            p.edit().remove("mountZero").remove("mountOffset").remove("mountX").remove("mountY").remove("mountZ").putBoolean("mount",true).apply();
            dismiss.run();
            Toast.makeText(c,"Bereit für die nächste gerade Fahrt",Toast.LENGTH_LONG).show();
        });
        if(enabled)ui.action(box,"Nur GPS verwenden",DriveUi.BLUE,()->{
            p.edit().putBoolean("mount",false).apply();
            dismiss.run();
        });
    }

    void start(){
        if(vector==null || !prefs.getBoolean("mount",false) || listening)return;
        axis=prefs.contains("mountX")?new float[]{prefs.getFloat("mountX",0),prefs.getFloat("mountY",0),prefs.getFloat("mountZ",0)}:null;
        offset=prefs.getBoolean("mountZero",false)?prefs.getFloat("mountOffset",Float.NaN):0;
        listening=sensors.registerListener(this,vector,SensorManager.SENSOR_DELAY_GAME);
    }
    void stop(){
        if(listening)sensors.unregisterListener(this);
        listening=false;turn.reset();
        course=Double.NaN;lastEvent=0;lastFix=-1;bias=0;learning.reset();
    }

    // R transforms device coordinates to East, North, Up. Store R^T * forward
    // so the mount can be upright, tilted or in landscape.
    static float[] forward(float[] r,double magnetic){
        double e=Math.sin(Math.toRadians(magnetic)),n=Math.cos(Math.toRadians(magnetic));
        float[] v=new float[3];
        for(int i=0;i<3;i++)v[i]=(float)(r[i]*e+r[i+3]*n);
        return v;
    }
    static double azimuth(float[] r,float[] v){
        double e=0,n=0;
        for(int i=0;i<3;i++){e+=r[i]*v[i];n+=r[i+3]*v[i];}
        if(Math.hypot(e,n)<.85)return Double.NaN;
        return (360+Math.toDegrees(Math.atan2(e,n)))%360;
    }

    static final class Calibration {
        private TripEngine.Fix origin,prev;
        private double start;
        private float[] reference;
        void reset(){origin=prev=null;reference=null;}
        boolean accept(TripEngine.Fix f,double gps,float[] r){
            if(!f.valid() || f.kmh<15 || f.accuracy>12 || !Double.isFinite(gps)){reset();return false;}
            if(prev!=null && f.mono<=prev.mono)return false;
            if(origin==null || f.mono-prev.mono>2000 || !MapMode.reachable(prev,f) ||
                    Math.abs(MapMode.delta(start,gps))>5 || !(Math.abs(MapMode.delta(0,azimuth(r,reference)))<6)){
                origin=f;start=gps;reference=forward(r,0);
            }
            prev=f;
            double travel=MapMode.bearing(origin,f,Double.NaN,Double.NaN);
            return f.mono-origin.mono>=4000 && TripEngine.meters(origin,f)>=16 &&
                    Math.abs(MapMode.delta(travel,gps))<10;
        }
    }

    double heading(double gps){
        return listening && SystemClock.elapsedRealtime()-lastEvent<=750 && Double.isFinite(course)?course:gps;
    }
    private final Turn turn=new Turn();
    double tunnelCourse=Double.NaN;
    private double declination;
    static double assisted(double route,double sensor){
        double delta=MapMode.delta(route,sensor);
        return Math.abs(delta)<=30?route+delta*.45:route;
    }
    private long fieldAt=-1;
    @Override public void onSensorChanged(SensorEvent event){
        long now=SystemClock.elapsedRealtime();
        if(!listening || now-lastEvent<45)return;
        TripEngine.Fix f=DriveService.latest;
        boolean tunnel=Double.isFinite(tunnelCourse) && axis!=null && f!=null && now-f.mono>=3000 && now-f.mono<=90000;
        double gps=tunnel?tunnelCourse:DriveService.heading;
        if(event.accuracy==SensorManager.SENSOR_STATUS_UNRELIABLE ||
            event.values.length>4 && event.values[4]>.52f ||
            f==null || !tunnel && now-f.mono>3000 || !Double.isFinite(gps)){
            learning.reset();turn.reset();
            if(Double.isFinite(course)){course=Double.NaN;redraw.run();}
            return;
        }
        SensorManager.getRotationMatrixFromVector(matrix,event.values);
        if(fieldAt<0 || now-fieldAt>60000){
            declination=new GeomagneticField((float)f.lat,(float)f.lon,0,System.currentTimeMillis()).getDeclination();
            fieldAt=now;
        }
        if(axis==null){
            if(f.mono==lastFix)return;
            lastFix=f.mono;
            if(!learning.accept(f,gps,matrix))return;
            axis=forward(matrix,gps-declination);
            prefs.edit().putFloat("mountX",axis[0]).putFloat("mountY",axis[1]).putFloat("mountZ",axis[2]).apply();
            return;
        }
        double raw=azimuth(matrix,axis)+declination;
        if(Double.isNaN(offset)){
            if(tunnel)return;
            offset=StandstillZero.align(f,now,raw);
            if(Double.isFinite(offset))prefs.edit().putFloat("mountOffset",(float)offset).apply();
            return;
        }
        raw+=offset;
        if(!Double.isFinite(raw) || f.kmh<2){
            course=Double.NaN;turn.reset();
            lastFix=f.mono;
            return;
        }
        if(!tunnel && lastFix!=f.mono && f.kmh>=12 && f.accuracy<=15){
            lastFix=f.mono;
            double error=MapMode.delta(raw+bias,gps);
            if(Math.abs(error)<25)bias=Math.max(-20,Math.min(20,bias+error*.12));
        }
        double next=tunnel?assisted(gps,raw+bias):turn.update(course,raw+bias,gps,now);
        lastEvent=now;
        if(!Double.isFinite(course) || Math.abs(MapMode.delta(course,next))>.25){
            course=next;redraw.run();
        }
    }
    // A continuous gyro turn can lead 1 Hz GPS, especially after a rejected fix.
    // Only bridge short disagreements and require consecutive, plausible samples.
    static final class Turn {
        private double previous=Double.NaN;
        private long at,agree=-1;
        void reset(){previous=Double.NaN;agree=-1;}
        double update(double old,double measured,double gps,long now){
            if(!Double.isFinite(measured)){reset();return gps;}
            long dt=now-at;
            boolean smooth=Double.isFinite(previous) && dt>0 && dt<=200 &&
                Math.abs(MapMode.delta(previous,measured))<=1.5+dt*.095;
            previous=measured;at=now;
            if(!smooth)agree=-1;
            if(Math.abs(MapMode.delta(gps,measured))<=55)agree=now;
            if(smooth && agree>=0 && now-agree<=2200 && Double.isFinite(old)
                    && Math.abs(MapMode.delta(old,measured))<18)
                return blend(old,measured,measured);
            return blend(old,measured,gps);
        }
    }
    static double blend(double old,double measured,double gps){
        if(!Double.isFinite(measured) || Math.abs(MapMode.delta(gps,measured))>55)return gps;
        double base=Double.isFinite(old)?old:gps;
        return (360+base+.38*MapMode.delta(base,measured))%360;
    }
    @Override public void onAccuracyChanged(Sensor s,int value){}
}
