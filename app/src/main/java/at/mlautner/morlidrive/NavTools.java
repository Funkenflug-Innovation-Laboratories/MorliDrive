package at.mlautner.morlidrive;

import android.content.*;
import android.widget.*;
import android.speech.tts.*;
import java.util.Locale;
import org.mapsforge.core.model.LatLong;

final class NavTools {
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("navigation_options",0);}
    static void options(Context c){
        DriveUi ui=new DriveUi(c);
        LinearLayout box=ui.column();
        SharedPreferences p=prefs(c);
        String[] keys={"voice","zoom","center","roads","obdSpeed","coolant","voltage","autoFull","simpleNight"};
        String[] labels={"Sprachansagen im Navi und Cockpit","Automatischer Zoom","Automatisch wieder zentrieren","Straßennamen auf der Route","GPS- und OBD-Tempo vergleichen","Kühlmitteltemperatur","Bordspannung","Vollbild bei Fahrtbeginn","Reduzierte Nachtkarte"};
        for(int i=0;i<keys.length;i++){
            if(i==0 || i==4)ui.add(box,ui.title(i==0?"Navigation":"OBD im Cockpit",17,DriveUi.BLUE));
            CheckBox b=new CheckBox(c);
            String key=keys[i];
            b.setText(labels[i]);b.setTextColor(DriveUi.TEXT);b.setMinHeight(ui.dp(46));
            b.setChecked(p.getBoolean(key,i<4));
            b.setOnCheckedChangeListener((v,value)->p.edit().putBoolean(key,value).apply());
            ui.add(box,b);
            if(i==2){
                int[] delays={5,10,15,30,60};
                Button wait=ui.button(c.getString(R.string.nav_delay,p.getInt("delay",15)),DriveUi.BLUE,false,()->{});
                ui.add(box,wait);
                wait.setOnClickListener(clicked->{
                    new DriveDialog(c).setTitle("Zurück zur Position").setItems(
                        new String[]{"5 s","10 s","15 s","30 s","60 s"},(dialog,index)->{
                            p.edit().putInt("delay",delays[index]).apply();
                            wait.setText(c.getString(R.string.nav_delay,delays[index]));
                        }).show();
                });
            }
        }
        new DriveDialog(c).setTitle("Fahransicht").setView(ui.scroll(box)).setPositiveButton("Fertig",null).show();
    }

    static String metrics(Context c,TripEngine.Fix f,ObdClient.Snapshot data){
        return metrics(c,f,data,true);
    }
    static String metrics(Context c,TripEngine.Fix f,ObdClient.Snapshot data,boolean includeSpeed){
        SharedPreferences p=prefs(c);
        java.util.List<String> values=new java.util.ArrayList<>();
        if(includeSpeed && p.getBoolean("obdSpeed",false)){
            values.add("GPS "+number(f==null?Double.NaN:f.kmh,0));
            values.add("OBD "+number(data==null?Double.NaN:data.get(13),0)+" km/h");
        }
        if(p.getBoolean("coolant",false))values.add("Kühlmittel "+number(data==null?Double.NaN:data.get(5),0)+" °C");
        if(p.getBoolean("voltage",false))values.add("Bordnetz "+number(data==null?Double.NaN:data.get(66),1)+" V");
        return android.text.TextUtils.join("   ·   ",values);
    }
    private static String number(double v,int places){return Double.isFinite(v)?String.format(Locale.GERMANY,"%."+places+"f",v):"–";}

    static void remember(Context c,LatLong dest,boolean shortMode){
        prefs(c).edit().putString("destination",dest.latitude+","+dest.longitude)
                .putBoolean("short",shortMode).putLong("saved",System.currentTimeMillis()).apply();
    }
    static LatLong saved(Context c){
        try{
            String[] parts=prefs(c).getString("destination","").split(",");
            return parts.length==2?new LatLong(Double.parseDouble(parts[0]),Double.parseDouble(parts[1])):null;
        }catch(RuntimeException invalid){return null;}
    }
    static void clear(Context c){
        prefs(c).edit().remove("destination").remove("stages").remove("stopPause").remove("saved").remove("short").apply();
        if(tts!=null)tts.stop();
    }

    static int stage(int meters,double speed,boolean arrived){
        if(arrived)return 3;
        if(meters<=Math.max(28,speed*1.1))return 2;
        return meters<=Math.max(180,speed*5)?1:0;
    }
    private static TextToSpeech tts;
    private static boolean ready;
    private static LocalRoute spokenRoute;
    private static int turn,phase;
    static void speak(Context c,LocalRoute route,Guidance g,TripEngine.Fix f){
        if(!prefs(c).getBoolean("voice",true)||g.gap>65)return;
        prepare(c);
        announce(route,g,f);
    }
    static void prepare(Context c){
        if(!prefs(c).getBoolean("voice",true))return;
        if(tts==null){
            tts=new TextToSpeech(c.getApplicationContext(),status->{
                if(status!=TextToSpeech.SUCCESS || tts==null || tts.getVoices()==null)return;
                for(Voice v:tts.getVoices())if("de".equals(v.getLocale().getLanguage()) &&
                    !v.isNetworkConnectionRequired() && tts.setVoice(v)==TextToSpeech.SUCCESS){ready=true;break;}
            });
            return;
        }
    }
    private static void announce(LocalRoute route,Guidance g,TripEngine.Fix f){
        if(!ready)return;
        if(spokenRoute!=route || turn!=g.next){spokenRoute=route;turn=g.next;phase=0;}
        int next=stage(g.meters,f.kmh,g.arrived);
        if(next<=phase)return;
        String phrase=next==3?"Ziel erreicht":next==2?(g.end?"Das Ziel liegt vor dir":"Jetzt "+g.action):
            "In "+Math.round(g.meters/10f)*10+" Metern "+g.action;
        String street=route.streets.get(g.next);
        if(!g.end && street!=null && (g.action.contains("abbiegen") || g.action.startsWith("Leicht")))
            phrase+=" auf "+street;
        if(next==1 && !g.then.isEmpty())phrase+=". "+g.then.replace(" m "," Metern ");
        if(tts.speak(phrase,TextToSpeech.QUEUE_FLUSH,null,"turn")==TextToSpeech.SUCCESS)phase=next;
    }
    static void closeVoice(){
        if(tts!=null){tts.shutdown();tts=null;}
        ready=false;spokenRoute=null;
    }
}
