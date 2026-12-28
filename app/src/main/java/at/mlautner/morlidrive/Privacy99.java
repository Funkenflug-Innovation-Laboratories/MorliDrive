package at.mlautner.morlidrive;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.widget.*;
import java.util.*;

final class Privacy99 {
    static synchronized void diagnostics(Context context){
        Thread.UncaughtExceptionHandler original=Thread.getDefaultUncaughtExceptionHandler();
        if(original==null || installed)return;
        Context app=context.getApplicationContext();
        installed=true;
        Thread.setDefaultUncaughtExceptionHandler((thread,error)->{
            try{
                SharedPreferences p=app.getSharedPreferences("diagnostics99",0);
                if(p.getBoolean("enabled",false)){
                    StringBuilder safe=new StringBuilder(error.getClass().getSimpleName());
                    int count=0;
                    for(StackTraceElement line:error.getStackTrace()){
                        if(!line.getClassName().startsWith("at.mlautner.morlidrive."))continue;
                        safe.append("\n").append(line.getClassName().substring(line.getClassName().lastIndexOf('.')+1))
                            .append(".").append(line.getMethodName()).append(" · ").append(line.getLineNumber());
                        if(++count==5)break;
                    }
                    p.edit().putString("last",safe.toString()).commit();
                }
            }catch(Throwable ignored){}
            finally{original.uncaughtException(thread,error);}
        });
    }
    private static boolean installed;
    static String grant(Activity a,String permission){
        return a.checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED?"erteilt":"fehlt";
    }
    static void show(MainActivity a){
        DriveUi ui=new DriveUi(a);
        LinearLayout box=ui.column();
        ui.add(box,ui.title("Daten auf diesem Gerät",18,DriveUi.GREEN));
        ui.add(box,ui.text("Spurfalke speichert Fahrzeugprofile, GPS-Punkte, Fahrten, Favoriten, Belege und optional Sensorwerte für die Wiedergabe. Die GPS-Aufzeichnung läuft auch bei ausgeschaltetem Display, solange der GPS-Dienst läuft. Du kannst ihn in der Benachrichtigung stoppen.",15,DriveUi.TEXT));
        if(Edition.OBD)ui.add(box,ui.text("Die FIN wird beim Verbinden lokal gelesen und verschlüsselt gespeichert. Ein Prüfwert ordnet sie dem Profil zu. Unter Fahrzeugerkennung kannst du sie löschen und das Auslesen ausschalten.",14,DriveUi.MUTED));
        ui.add(box,ui.title("Verbindungen",18,DriveUi.GREEN));
        ui.add(box,ui.text("Routen und Adresssuche laufen lokal. Online-Kacheln können den Kartenausschnitt an den Anbieter übermitteln. Downloads kontaktieren Mapsforge und BRouter. Paperless ruft Belege vom konfigurierten Server ab. Dawarich kann bei manuellem oder eingeschaltetem automatischen Versand auch private GPS-Punkte erhalten. Geteilte Markierungen gehen an den eingestellten Server. API-Schlüssel liegen lokal verschlüsselt und fehlen im Backup.",15,DriveUi.TEXT));
        String permissions="Genauer Standort · "+grant(a,"android.permission.ACCESS_FINE_LOCATION");
        if(Edition.OBD && android.os.Build.VERSION.SDK_INT>=31)permissions+="\nBluetooth · "+grant(a,"android.permission.BLUETOOTH_CONNECT");
        if(android.os.Build.VERSION.SDK_INT>=33)permissions+="\nBenachrichtigungen · "+grant(a,"android.permission.POST_NOTIFICATIONS");
        ui.add(box,ui.text(permissions,15,DriveUi.BLUE));
        ui.action(box,"App-Berechtigungen öffnen",DriveUi.BLUE,()->a.startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.parse("package:"+a.getPackageName()))));
        SharedPreferences p=a.getSharedPreferences("diagnostics99",0);
        CheckBox b=Telemetry.check(a,box,"Letzten Absturz lokal merken",p.getBoolean("enabled",false));
        TextView last=ui.text(p.getString("last","Kein Bericht"),14,DriveUi.MUTED);
        ui.add(box,last);
        b.setOnCheckedChangeListener((v,on)->{
            if(on)p.edit().putBoolean("enabled",true).apply();
            else{p.edit().clear().apply();last.setText("Kein Bericht");}
        });
        ui.add(box,ui.text("Nur Fehlerklasse und Codepositionen. Keine Fehlermeldungen, Eingaben oder automatische Übertragung. Ausschalten löscht den Bericht.",14,DriveUi.MUTED));
        ui.action(box,"Kartendaten und Lizenzen",DriveUi.BLUE,()->licenses(a));
        ui.action(box,"Alle lokalen App-Daten löschen",DriveUi.RED,()->erase(a));
        new DriveDialog(a).setTitle("Datenschutz und Berechtigungen").setView(ui.scroll(box)).setNegativeButton("Schließen",null).show();
    }
    private static void licenses(MainActivity a){
        String mit="";
        try(java.io.InputStream stream=a.getAssets().open("LICENSE");Scanner scanner=new Scanner(stream,"UTF-8")){
            mit=scanner.useDelimiter("\\A").next();
        }catch(Exception ignored){}
        DriveUi ui=new DriveUi(a);
        LinearLayout box=ui.column();
        TextView text=ui.text("© OpenStreetMap-Mitwirkende · Daten unter ODbL 1.0\nhttps://www.openstreetmap.org/copyright\nÖsterreich-Extrakte via Geofabrik\nhttps://download.geofabrik.de\nMapsforge · GNU Lesser GPL\nhttps://github.com/mapsforge/mapsforge\nAndroidSVG · Apache 2.0\nhttps://github.com/BigBadaboom/androidsvg\nBRouter · MIT\n"+mit,14,DriveUi.TEXT);
        android.text.util.Linkify.addLinks(text,android.text.util.Linkify.WEB_URLS);
        ui.add(box,text);
        new DriveDialog(a).setTitle("Lizenzhinweise").setView(ui.scroll(box)).setPositiveButton("Schließen",null).show();
    }
    private static void erase(MainActivity a){
        if(!a.settingsAllowed())return;
        EditText confirm=new EditText(a);
        confirm.setHint("LÖSCHEN eingeben");
        new DriveDialog(a).setTitle("Dieses Gerät zurücksetzen?").setView(confirm)
            .setMessage("Alle lokalen Fahrten, Fahrzeuge, Karten, Einstellungen, gespeicherten Orte und Zugangsdaten dieser App werden dauerhaft gelöscht. Externe Exporte, Sicherungen und Serverdaten bleiben bestehen. Die App schließt sich.")
            .setNegativeButton("Abbrechen",null).setPositiveButton("Endgültig löschen",(d,i)->{
                if(!"LÖSCHEN".equals(confirm.getText().toString()) || !a.settingsAllowed())return;
                if(!a.getSystemService(ActivityManager.class).clearApplicationUserData())a.toast("Android konnte die Daten nicht löschen");
            }).show();
    }
}
