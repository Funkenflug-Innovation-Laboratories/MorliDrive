package at.mlautner.morlidrive;

import android.content.Context;

/** Session result belongs to one adapter. Only ciphertext and a lookup hash survive disconnect. */
final class VehicleIdentity {
    final String vin,adapter;
    static volatile VehicleIdentity pending;
    static volatile int request;
    static volatile String status="";
    VehicleIdentity(String vin,String mac){this.vin=vin;adapter=mac;}

    static boolean enabled(Context c){
        return Edition.OBD && c.getSharedPreferences("obd99",0).getBoolean("read_vin",true);
    }
    static void enable(Context c,boolean on){
        c.getSharedPreferences("obd99",0).edit().putBoolean("read_vin",on).apply();
        pending=null;status="";request++;
    }
    static String mask(String vin){return Telemetry.validVin(vin)?"•••• •••• ••••• "+vin.substring(13):"Noch keine FIN";}
    static String stored(Context c,Store db)throws Exception{
        String tag=db.vehicle().optString("tracker");
        if(tag.isEmpty())return "";
        String vin=new ApiCredentials(c,"vin_"+tag).load(tag);
        return Telemetry.validVin(vin) && db.vehicleArg().equals(db.get("vin_"+Telemetry.fingerprint(vin),""))?vin:"";
    }
    static void forget(Context c,Store db){
        enable(c,false);
        String id=db.vehicleArg();
        new ApiCredentials(c,"vin_"+db.vehicle().optString("tracker")).clear();
        db.getWritableDatabase().delete("config","(k GLOB 'vin_*' AND length(k)=48 AND v=?) OR k=?",
                new String[]{id,"vin_seen_"+id});
    }
    boolean linkable(Store db,boolean manual){
        if(!Telemetry.validVin(vin) || adapter.isEmpty() || !adapter.equals(db.obdMac()))return false;
        String hash=Telemetry.fingerprint(vin);
        if(hash.isEmpty())return false;
        String owner=db.get("vin_"+hash,""),v=db.vehicleArg();
        if(!owner.isEmpty())return owner.equals(v);
        if(db.sum("SELECT COUNT(*) FROM config WHERE k GLOB 'vin_*' AND length(k)=48 AND v=?",v)>0)return false;
        return manual || db.sum("SELECT COUNT(*) FROM vehicles WHERE obd_mac=?",adapter)==1;
    }
    // Called on the service handler, serialized with trip start/stop and profile changes.
    String accept(Context c,Store db,boolean manual){
        if(this!=pending || !enabled(c) || !adapter.equals(db.obdMac()) || !Telemetry.validVin(vin))return "";
        String hash=Telemetry.fingerprint(vin);
        if(hash.isEmpty())return "Prüfwert nicht verfügbar";
        if(db.get("vin_auto",null)==null)db.set("vin_auto","1");
        if(!manual && !DriveService.driving)Telemetry.recognize(db,hash,adapter);
        if(!linkable(db,manual)){
            if(!db.get("vin_"+hash,"").isEmpty())return "Anderes Profil erkannt · kein Wechsel während einer Fahrt";
            return linkable(db,true)?"Mehrere Profile · bitte Zuordnung bestätigen":"Andere FIN gespeichert · Zuordnung prüfen";
        }
        String id=db.vehicleArg(),tag=db.vehicle().optString("tracker");
        if(tag.isEmpty())return "Fahrzeugprofil prüfen";
        try{
            ApiCredentials vault=new ApiCredentials(c,"vin_"+tag);
            String old=vault.load(tag);
            if(!vin.equals(old))vault.save(tag,vin);
            db.set("vin_"+hash,id);
            db.set("vin_seen_"+id,Long.toString(System.currentTimeMillis()));
            return "FIN erkannt und verschlüsselt gespeichert";
        }catch(Exception e){return "FIN konnte nicht verschlüsselt gespeichert werden";}
    }
}
