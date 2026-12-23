package at.mlautner.morlidrive;
import java.util.*;
import android.widget.*;
import android.os.SystemClock;
final class Faults {
    static String decode(String response){
        Set<String> codes=new LinkedHashSet<>();
        boolean valid=false;
        String cleaned=response.toUpperCase(Locale.ROOT).replaceAll("[ \\t>]","")
            .replaceAll("[\\r\\n]+[1-9A-F]:","");
        for(String row:cleaned.split("[\\r\\n]+")){
            String line=row.replaceFirst("^0:","");
            if(!line.matches("43[0-9A-F]+"))continue;
            String payload=line.substring(2);
            if(payload.length()%4==2){
                int n=Integer.parseInt(payload.substring(0,2),16);
                if(payload.length()!=2+4*n)continue;
                payload=payload.substring(2);
            }else if(payload.length()%4!=0)continue;
            valid=true;
            for(int i=0;i<payload.length();i+=4){
                int num=Integer.parseInt(payload.substring(i,i+4),16);
                if(num!=0)codes.add("PCBU".charAt(num>>14)+String.format(Locale.ROOT,"%04X",num&16383));
            }
        }
        if(!valid)return "Keine eindeutige Antwort";
        if(codes.isEmpty())return "Keine gespeicherten Codes gemeldet";
        StringBuilder text=new StringBuilder();
        for(String code:codes)text.append(code).append(" · ").append(meaning(code)).append('\n');
        return text.toString().trim();
    }
    static String meaning(String s){
        if(s.matches("P030[1-9]"))return "Verbrennungsaussetzer an Zylinder "+s.substring(4);
        switch(s){
            case "P0300":return "Verbrennungsaussetzer an mehreren oder wechselnden Zylindern";
            case "P0171":return "Gemisch zu mager, Bank 1";
            case "P0172":return "Gemisch zu fett, Bank 1";
            case "P0420":return "Katalysatorwirkung unter Schwelle, Bank 1";
            case "P0401":return "Durchfluss der Abgasrückführung zu gering";
            case "P0101":return "Luftmassenmessung außerhalb des erwarteten Bereichs";
            case "P0299":return "Ladedruck zu niedrig";
            case "P0562":return "Bordspannung zu niedrig";
            case "P0118":return "Kühlmitteltemperatursensor meldet hohes Eingangssignal";
            default:return (s.startsWith("P")?"Antrieb":s.startsWith("U")?"Kommunikation":s.startsWith("B")?"Karosserie":"Fahrwerk")+" · Herstellerunterlagen prüfen";
        }
    }
    static void show(MainActivity a){
        if(!a.settingsAllowed())return;
        DriveUi ui=new DriveUi(a);
        LinearLayout box=ui.column();
        TextView state=ui.title("Verbindung prüfen …",17,DriveUi.TEXT),text=ui.text("",16,DriveUi.TEXT);
        ui.add(box,state);ui.add(box,text);
        ui.add(box,ui.text("Gespeicherte abgasrelevante Fehlercodes · Nur lesen. Dieser Auszug ersetzt keine Fahrzeugdiagnose.",14,DriveUi.MUTED));
        android.app.AlertDialog d=new DriveDialog(a).setTitle("Fahrzeugstatus").setView(ui.scroll(box)).setNegativeButton("Schließen",null).create();
        long start=SystemClock.elapsedRealtime();
        ObdClient.Snapshot snap=ObdClient.latest;
        boolean live=snap!=null && start-snap.time<15000;
        state.setText(live?"OBD verbunden · Abfrage läuft":"Keine aktuellen OBD-Daten");
        state.setTextColor(live?DriveUi.GREEN:DriveUi.AMBER);
        if(live){
            ObdClient.scanUntil=start+8000;
            text.post(new Runnable(){
                public void run(){
                    if(!d.isShowing())return;
                    if(ObdClient.scannedAt>=start){
                        String result=ObdClient.diagnostic;
                        state.setText("OBD · Motorsteuerung");
                        text.setText(result);
                        text.setTextColor(result.startsWith("Keine gespeicherten")?DriveUi.GREEN:result.startsWith("Keine eindeutige")?DriveUi.AMBER:DriveUi.RED);
                    }else if(SystemClock.elapsedRealtime()-start>16000){state.setText("Keine Antwort");state.setTextColor(DriveUi.AMBER);}
                    else text.postDelayed(this,350);
                }
            });
        }
        d.show();
    }
}
