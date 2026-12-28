package at.mlautner.morlidrive;

import android.content.Context;
import android.widget.*;
import java.util.*;
import java.io.*;
import org.json.*;
import static at.mlautner.morlidrive.Cockpit97.key;
import static at.mlautner.morlidrive.DriveUi.*;

final class VehicleCatalog {
    final String id,model,trim;
    final int litres;
    private VehicleCatalog(JSONObject item)throws JSONException{
        id=item.getString("id");model=item.getString("model");trim=item.getString("variant");litres=item.getInt("litres");
    }
    static List<VehicleCatalog> load(Context c){
        List<VehicleCatalog> list=new ArrayList<>();
        try(BufferedReader in=new BufferedReader(new InputStreamReader(c.getAssets().open("catalog.json"),"UTF-8"))){
            StringBuilder buffer=new StringBuilder();String line;
            while((line=in.readLine())!=null)buffer.append(line);
            JSONArray data=new JSONArray(buffer.toString());
            for(int i=0;i<data.length();i++)list.add(new VehicleCatalog(data.getJSONObject(i)));
        }catch(IOException|JSONException e){list.clear();}
        return list;
    }
    static String suggest(String vin){
        if(!Telemetry.validVin(vin) || !vin.matches("WVWZZZAUZ..[0-9]{6}"))return "";
        return Integer.parseInt(vin.substring(11))>=500000?"golf7-variant":"golf7";
    }
    void apply(Store db,boolean replace){
        db.set(key(db,"model"),id);
        if(replace || db.get(key(db,"tank"),"").isEmpty())db.set(key(db,"tank"),""+litres);
    }
    static void show(MainActivity a,Store db){
        if(!Edition.OBD || !a.settingsAllowed())return;
        String id=db.vehicleArg();
        DriveUi ui=new DriveUi(a);
        LinearLayout root=ui.column(),info=ui.card(root,db.vehicle().optString("name"),BLUE);
        String saved="";
        try{saved=VehicleIdentity.stored(a,db);}catch(Exception e){ui.add(info,ui.text("FIN nicht lesbar",14,AMBER));}
        ui.add(info,ui.title(VehicleIdentity.mask(saved),19,TEXT));
        long when=Telemetry.number(db,"vin_seen_"+id,0);
        if(when>0)ui.add(info,ui.text("Zuletzt erkannt am "+android.text.format.DateFormat.format("dd.MM.yyyy · HH:mm",when),14,MUTED));
        TextView state=ui.text("",14,GREEN);
        ui.add(info,state);
        state.post(new Runnable(){
            VehicleIdentity current=VehicleIdentity.pending;
            public void run(){
                if(!state.isAttachedToWindow() || !id.equals(db.vehicleArg()))return;
                if(current!=VehicleIdentity.pending && VehicleIdentity.pending!=null && !VehicleIdentity.status.startsWith("FIN wird")){
                    show(a,db);return;
                }
                updateText(state,db.obdMac().isEmpty()?"Kein OBD-Adapter ausgewählt":
                        !VehicleIdentity.enabled(a)?"FIN-Abfrage aus":VehicleIdentity.status.isEmpty()?ObdClient.status:VehicleIdentity.status);
                state.postDelayed(this,1000);
            }
        });
        CheckBox read=Telemetry.check(a,info,"FIN automatisch lesen und speichern",VehicleIdentity.enabled(a));
        CheckBox auto=Telemetry.check(a,info,"Bekanntes Profil automatisch wählen","1".equals(db.get("vin_auto","1")));
        auto.setEnabled(read.isChecked());
        auto.setOnCheckedChangeListener((btn,on)->db.set("vin_auto",on?"1":"0"));
        read.setOnCheckedChangeListener((btn,on)->{VehicleIdentity.enable(a,on);auto.setEnabled(on);});
        ui.add(info,ui.text("Die FIN bleibt verschlüsselt auf diesem Gerät. Bei mehreren Profilen am selben Adapter bestätigst du die erste Zuordnung. Laufende Fahrten bleiben beim aktuellen Profil.",14,MUTED));
        VehicleIdentity match=VehicleIdentity.pending;
        if(match!=null && saved.isEmpty() && match.linkable(db,true) && !match.linkable(db,false))
            ui.action(info,VehicleIdentity.mask(match.vin)+" zuordnen",BLUE,()->{
                if(id.equals(db.vehicleArg()) && match==VehicleIdentity.pending && a.settingsAllowed()){
                    VehicleIdentity.status=match.accept(a,db,true);show(a,db);
                }
            });
        ui.action(info,db.obdMac().isEmpty()?"OBD-Adapter wählen":"FIN jetzt abfragen",BLUE,()->{
            if(!id.equals(db.vehicleArg()) || !a.settingsAllowed())return;
            if(db.obdMac().isEmpty()){a.obdSetup();return;}
            if(!read.isChecked()){a.toast("Zuerst FIN-Abfrage aktivieren");return;}
            VehicleIdentity.pending=null;VehicleIdentity.status="";VehicleIdentity.request++;
            ObdClient.testForFiveMinutes();a.requestLocation();a.toast("Abfrage bei OBD-Verbindung");
        });
        if(db.sum("SELECT COUNT(*) FROM config WHERE k GLOB 'vin_*' AND length(k)=48 AND v=?",id)>0)
            ui.action(info,"FIN löschen und Abfrage ausschalten",AMBER,()->new DriveDialog(a)
                .setTitle("FIN dieses Profils entfernen?").setNegativeButton("Abbrechen",null)
                .setPositiveButton("Entfernen",(dialog,index)->{
                    if(id.equals(db.vehicleArg()) && a.settingsAllowed()){VehicleIdentity.forget(a,db);show(a,db);}
                }).show());
        LinearLayout tank=ui.card(root,"Modell und Tankvolumen",GREEN);
        String capacity=db.get(key(db,"tank"),"");
        ui.add(tank,ui.text(capacity.isEmpty()?"Tankgröße offen":"Deine Tankgröße · "+capacity+" l",16,TEXT));
        ui.action(tank,"Tankdaten bearbeiten",GREEN,()->Comfort.tank(a,db,()->show(a,db)));
        if(!Edition.TRUCK){
            List<VehicleCatalog> choices=load(a);
            String hint=suggest(saved),selected=db.get(key(db,"model"),"");
            choices.sort(Comparator.comparingInt(v->v.id.equals(hint)?0:1));
            ui.add(tank,ui.text("Die FIN liefert nur einen Modellhinweis. Bitte Motor und Ausführung prüfen. Das Volumen stammt aus den VW-Modellangaben.",14,MUTED));
            for(VehicleCatalog item:choices){
                boolean known=item.id.equals(selected);
                ui.add(tank,ui.text((item.id.equals(hint)?"FIN-Vorschlag · ":"")+item.trim,14,MUTED));
                ui.add(tank,ui.button((known?"✓ ":"")+item.model+" · "+item.litres+" l",BLUE,known,()->{
                    if(!id.equals(db.vehicleArg()) || !a.settingsAllowed())return;
                    Runnable keep=()->{if(id.equals(db.vehicleArg())){item.apply(db,false);show(a,db);}};
                    if(capacity.isEmpty() || capacity.equals(""+item.litres)){keep.run();return;}
                    new DriveDialog(a).setTitle("Tankgröße für "+item.model)
                            .setNegativeButton("Abbrechen",null)
                            .setNeutralButton(capacity+" l behalten",(d,w)->keep.run())
                            .setPositiveButton(item.litres+" l übernehmen",(d,w)->{
                                if(id.equals(db.vehicleArg())){item.apply(db,true);show(a,db);}
                            }).show();
                }));
            }
        }
        a.showSettings("Fahrzeugerkennung",root);
    }
}
