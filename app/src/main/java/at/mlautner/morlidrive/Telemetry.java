package at.mlautner.morlidrive;

import android.os.SystemClock;
import android.widget.*;
import java.util.*;
import java.util.regex.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

final class Telemetry {
    static final String[] KEYS=new String[ObdCodec.SIGNALS.length];
    static final int[] PIDS=new int[KEYS.length];
    static {
        // Preserve the six original columns in their existing order.
        String[] names={"rpm","coolant","volts","flow","tank","speed"};
        List<Integer> ids=new ArrayList<>(Arrays.asList(12,5,66,94,47,13));
        for(ObdCodec.Signal signal:ObdCodec.SIGNALS)if(!ids.contains(signal.pid))ids.add(signal.pid);
        for(int i=0;i<ids.size();i++){
            PIDS[i]=ids.get(i);
            KEYS[i]=i<names.length?names[i]:"pid_"+PIDS[i];
        }
    }
    static long number(Store db,String key,long fallback){
        try{return Long.parseLong(db.get(key,""));}catch(NumberFormatException e){return fallback;}
    }
    static boolean enabled(Store db){return !"0".equals(db.get("record_sensors","1"));}
    static double[] sample(ObdClient.Snapshot data,long time){
        if(data==null)return null;
        double[] v=new double[PIDS.length];
        for(int i=0;i<v.length;i++){
            int p=PIDS[i];
            long age=time-data.times.getOrDefault(p,-60000L);
            v[i]=age>=0 && age<=5000?data.values.getOrDefault(p,Double.NaN):Double.NaN;
        }
        return v;
    }
    static String instant(double flow,double speed){
        if(!Double.isFinite(flow))return "–";
        return speed>=5?Garage.fmt("%.1f l/100 km",100*flow/speed):Garage.fmt("%.1f l/h",flow);
    }

    // Only accept one complete Mode 09 PID 02 answer, including indexed ELM lines.
    static String vin(String input){
        String hex=input.toUpperCase(Locale.ROOT).replaceAll("(?m)^\\s*[0-9A-F]+:","").replaceAll("\\s+","");
        int start=hex.indexOf("490201");
        if(start<0 || hex.length()<start+40 || start!=hex.lastIndexOf("490201"))return "";
        StringBuilder text=new StringBuilder();
        try{for(int i=start+6;i<start+40;i+=2)text.append((char)Integer.parseInt(hex.substring(i,i+2),16));}
        catch(NumberFormatException e){return "";}
        return text.toString().matches("[A-HJ-NPR-Z0-9]{17}")?text.toString():"";
    }
    static String fingerprint(String vin){
        if(vin.isEmpty())return "";
        try{return android.util.Base64.encodeToString(MessageDigest.getInstance("SHA-256")
                .digest(vin.getBytes(StandardCharsets.US_ASCII)),android.util.Base64.NO_WRAP);}
        catch(Exception unavailable){return "";}
    }

    static boolean recognize(Store db,String fingerprint,String adapter){
        if(fingerprint.isEmpty() || adapter.isEmpty() || !"1".equals(db.get("vin_auto","0")))return false;
        long id=number(db,"vin_"+fingerprint,0);
        if(id<=0 || id==db.activeVehicle() || db.sum("SELECT count(*) FROM vehicles WHERE id=? AND obd_mac=?",""+id,adapter)!=1)return false;
        if(db.sum("SELECT count(*) FROM trips WHERE ended IS NULL")!=0)return false;
        db.selectVehicle(id);
        return true;
    }

    static String warning(Store db,ObdClient.Snapshot s){
        if(s==null)return "";
        String v=db.vehicleArg();
        long high=number(db,"temp_"+v,0),low=number(db,"volt_"+v,0);
        if(high>0 && s.get(5)>=high)return Garage.fmt("Kühlmittel %.0f °C · Grenze %d °C",s.get(5),high);
        if(low>0 && s.get(66)*10<low)return Garage.fmt("Bordnetz %.1f V · Grenze %.1f V",s.get(66),low/10d);
        return "";
    }
    static CheckBox check(MainActivity a,LinearLayout box,String text,boolean state){
        CheckBox b=new CheckBox(a);
        b.setChecked(state);b.setText(text);b.setTextColor(DriveUi.TEXT);b.setMinHeight(new DriveUi(a).dp(48));
        box.addView(b);return b;
    }
    static void settings(MainActivity a,Store db){
        String v=db.vehicleArg();
        DriveUi ui=new DriveUi(a);
        LinearLayout box=ui.column();
        android.app.AlertDialog dialog=new DriveDialog(a).setTitle("Sensoren und Fahrzeug").setView(ui.scroll(box)).setNegativeButton("Zurück",null).create();
        CheckBox record=check(a,box,"OBD-Werte mit GPS-Punkten speichern",enabled(db));
        ui.add(box,ui.text("OBD-Werte bleiben auf diesem Handy und in der verschlüsselten Sicherung. Pro Fahrzeug im Fahrtenbuch auswerten oder als CSV speichern. Dawarich erhält keine OBD-Werte.",14,DriveUi.MUTED));
        long t=number(db,"temp_"+v,0),b=number(db,"volt_"+v,0);
        EditText high=ui.field(box,"Kühlmittel ab °C","Leer = aus",t==0?"":""+t,2);
        EditText low=ui.field(box,"Bordnetz unter V","Leer = aus",b==0?"":""+b/10d,8194);
        CheckBox auto=check(a,box,"Bekannte FIN automatisch zuordnen","1".equals(db.get("vin_auto","0")));
        ui.add(box,ui.text("Beim Verbinden im Stand. Nur für Profile mit demselben OBD-Adapter. Gespeichert wird ein lokaler Prüfwert der FIN.",14,DriveUi.MUTED));
        CheckBox read=check(a,box,"FIN beim Verbindungsaufbau lesen",a.getSharedPreferences("obd99",0).getBoolean("read_vin",false));
        CheckBox extra=check(a,box,"Weitere unterstützte Sensoren rotierend abfragen", "1".equals(db.get("record_extra","0")));
        String hash=ObdClient.identity;
        if(!hash.isEmpty())ui.action(box,"Erkannte FIN mit diesem Profil verknüpfen",DriveUi.BLUE,()->{
            if(!VehicleDashboard.editable() || DriveService.driving || !hash.equals(ObdClient.identity) || !v.equals(db.vehicleArg()))return;
            String key="vin_"+hash;
            if(!db.get(key,v).equals(v)){a.toast("FIN gehört zu einem anderen Profil");return;}
            db.set(key,v);auto.setChecked(true);a.toast("FIN zugeordnet · Einstellungen speichern");
        });
        else ui.add(box,ui.text("Noch keine FIN erkannt. Bei unterstütztem Adapter nach dem Verbinden erneut öffnen.",14,DriveUi.MUTED));
        ui.action(box,"FIN-Zuordnung entfernen",DriveUi.MUTED,()->{
            db.getWritableDatabase().delete("config","k GLOB 'vin_*' AND k<>'vin_auto' AND v=?",new String[]{v});
            a.toast("Zuordnung entfernt");
        });
        ui.action(box,"Speichern",DriveUi.GREEN,()->{
            if(!a.settingsAllowed() || !v.equals(db.vehicleArg()))return;
            try{
                int h=high.length()==0?0:Integer.parseInt(high.getText().toString());
                double l=low.length()==0?0:Double.parseDouble(low.getText().toString().replace(',','.'));
                if(h<0 || h>215 || !Double.isFinite(l) || l<0 || l>60)throw new NumberFormatException();
                db.set("temp_"+v,""+h);db.set("volt_"+v,""+Math.round(l*10));
                db.set("record_extra",extra.isChecked()?"1":"0");
                db.set("record_sensors",record.isChecked()?"1":"0");
                a.getSharedPreferences("obd99",0).edit().putBoolean("read_vin",read.isChecked()).apply();
                db.set("vin_auto",read.isChecked() && auto.isChecked()?"1":"0");
                dialog.dismiss();
            }catch(NumberFormatException bad){a.toast("Grenzwerte prüfen");}
        });
        dialog.show();
    }
}
