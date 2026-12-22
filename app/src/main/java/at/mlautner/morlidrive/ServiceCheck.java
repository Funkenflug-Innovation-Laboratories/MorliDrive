package at.mlautner.morlidrive;

import android.widget.LinearLayout;
import android.widget.TextView;

/** On-demand, read-only checks. Never upload trip points or import documents here. */
final class ServiceCheck {
    static void add(MainActivity activity,DriveUi ui,LinearLayout card,Store store,ApiCredentials secrets,boolean paper){
        TextView status=ui.text("Prüft die gespeicherte Verbindung ohne Belegimport oder GPS-Upload.",13,DriveUi.MUTED);
        ui.action(card,"Gespeicherte Verbindung prüfen",DriveUi.BLUE,()->{
            String url=store.get(paper?"paperless_url":"dawarich_url","");
            String query=store.get("fuel_query","tag:Tankbeleg");
            status.setText("Verbindung wird geprüft …");
            new Thread(()->{
                String message;
                try{
                    String key=secrets.load(url);
                    if(key.isEmpty() || url.isEmpty())message="Zuerst Adresse und Schlüssel speichern.";
                    else if(paper){
                        int total=HomeLabApi.receiptPage(url,key,query,1).getInt("count");
                        message="Verbunden · "+total+" Treffer für "+query;
                    }else{
                        org.json.JSONObject user=new org.json.JSONObject(HomeLabApi.request(
                                HomeLabApi.base(url)+"/api/v1/users/me",key,null,true));
                        message=user.has("id") || user.has("email") || user.has("user")
                                ? "Verbunden · Keine GPS-Punkte gesendet" : "Antwort nicht erkannt";
                    }
                }catch(Exception e){
                    String error=String.valueOf(e.getMessage());
                    message=error.matches("HTTP [0-9]{3}") ? error+" · Berechtigung und Server prüfen"
                        : "Verbindung fehlgeschlagen · Netzwerk, Server und Schlüssel prüfen";
                }
                final String result=message;
                activity.runOnUiThread(()->{if(!activity.isDestroyed())status.setText(result);});
            },"Verbindungsprüfung").start();
        });
        ui.add(card,status);
    }
}
