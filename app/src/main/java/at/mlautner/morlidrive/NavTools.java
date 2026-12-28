package at.mlautner.morlidrive;

import android.content.*;
import android.widget.*;
import android.media.*;
import android.os.*;
import android.speech.tts.*;
import java.util.Locale;
import org.mapsforge.core.model.LatLong;

final class NavTools {
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("navigation_options",0);}
    static boolean locked(Context c){
        return prefs(c).getBoolean("standstillOnly",false) && VehicleDashboard.moving();
    }
    static void addLock(Context c,LinearLayout parent){
        CheckBox lock=new CheckBox(c);
        lock.setText("Bedienung nur im Stand");
        lock.setTextColor(DriveUi.TEXT);
        lock.setMinHeight(new DriveUi(c).dp(48));
        lock.setChecked(prefs(c).getBoolean("standstillOnly",false));
        lock.setOnCheckedChangeListener((v,on)->prefs(c).edit().putBoolean("standstillOnly",on).apply());
        new DriveUi(c).add(parent,lock);
    }
    static void options(Context c){
        DriveUi ui=new DriveUi(c);
        LinearLayout box=ui.column();
        SharedPreferences p=prefs(c);
        String[] keys={"voice","zoom","center","roads","obdSpeed","coolant","voltage","autoFull","simpleNight","trail"};
        String[] labels={"Sprachansagen im Navi und Cockpit","Automatischer Zoom","Automatisch wieder zentrieren","Straßennamen auf der Route","GPS- und OBD-Tempo vergleichen","Kühlmitteltemperatur","Bordspannung","Vollbild bei Fahrtbeginn","Reduzierte Nachtkarte","Gefahrene Spur ohne Zielführung anzeigen"};
        addLock(c,box);
        for(int i=0;i<keys.length;i++){
            if(!Edition.OBD && i>=4 && i<=6)continue;
            if(i==0 || i==4)ui.add(box,ui.title(i==0?"Navigation":"OBD im Cockpit",17,DriveUi.BLUE));
            CheckBox b=new CheckBox(c);
            String key=keys[i];
            b.setText(labels[i]);b.setTextColor(DriveUi.TEXT);b.setMinHeight(ui.dp(46));
            b.setChecked(p.getBoolean(key,i<4));
            b.setOnCheckedChangeListener((v,value)->p.edit().putBoolean(key,value).apply());
            ui.add(box,b);
            if(i==0){
                ui.action(box,"Testansage abspielen",DriveUi.GREEN,()->testVoice(c));
                b.setOnCheckedChangeListener((v,on)->{
                    p.edit().putBoolean(key,on).apply();
                    if(on)prepare(c);else closeVoice();
                });
            }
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
        if(!Edition.OBD)return "";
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
        closeVoice();
    }

    static int stage(int meters,double speed,boolean arrived){
        if(arrived)return 3;
        if(meters<=Math.max(28,speed*1.1))return 2;
        return meters<=Math.max(180,speed*5)?1:0;
    }
    private static TextToSpeech tts;
    private static boolean ready,testPending;
    private static int generation,turn,phase,serial;
    private static long retryAt;
    private static LocalRoute spokenRoute;
    private static AudioFocusRequest focus;
    static String voiceState="aus";
    private static Handler main(){return new Handler(Looper.getMainLooper());}

    static void speak(Context c,LocalRoute route,Guidance g,TripEngine.Fix f){
        if(!prefs(c).getBoolean("voice",true) || g.gap>30 || Navigator.stale(f,SystemClock.elapsedRealtime()))return;
        prepare(c);
        if(!ready)return;
        if(spokenRoute!=route || turn!=g.next){spokenRoute=route;turn=g.next;phase=-1;}
        int next=stage(g.meters,f.kmh,g.arrived);
        LaneIndex index=LaneIndex.current;
        LaneIndex.Edge exit=index==null || g.end?null:index.find(route,g.next,true);
        if(next<=phase || next==0 && (g.end || g.meters>1500 || (exit==null && f.kmh<75)))return;
        String action=g.action;
        if(exit!=null && !exit.value.isEmpty())action+=". "+exit.value;
        String phrase=next==3?"Ziel erreicht":next==2?(g.end?"Das Ziel liegt vor dir":"Jetzt "+g.action):
            "In "+Math.round(g.meters/10f)*10+" Metern "+action;
        String street=route.streets.get(g.next);
        if(!g.end && street!=null && exit==null && (g.action.contains("abbiegen") || g.action.startsWith("Leicht")))
            phrase+=" auf "+street;
        if(next==1 && !g.then.isEmpty())phrase+=". "+g.then.replace(" m "," Metern ");
        if(play(c.getApplicationContext(),phrase))phase=next;
    }
    private static void testVoice(Context c){
        testPending=true;retryAt=0;
        if(ready)sample(c);else prepare(c);
    }
    private static void sample(Context c){
        testPending=false;
        if(!play(c.getApplicationContext(),"Spurfalke. Die deutschen Sprachansagen sind bereit."))
            Toast.makeText(c,"Testansage fehlgeschlagen",Toast.LENGTH_LONG).show();
    }
    static void prepare(Context c){
        if(!testPending && !prefs(c).getBoolean("voice",true))return;
        if(tts==null && SystemClock.elapsedRealtime()>=retryAt)init(c.getApplicationContext(),null);
    }
    private static AudioAttributes attributes(){
        return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
    }
    private static void init(Context c,String engine){
        int token=++generation;
        voiceState="initialisiere";
        TextToSpeech.OnInitListener callback=status->main().post(()->{
            if(token!=generation || tts==null)return;
            if(status==TextToSpeech.SUCCESS && german()){
                ready=true;
                tts.setAudioAttributes(attributes());
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
                    public void onStart(String id){main().post(()->{if(token==generation)voiceState="spricht";});}
                    public void onDone(String id){finish(id,true);}
                    public void onError(String id){finish(id,false);}
                    public void onStop(String id,boolean interrupted){finish(id,true);}
                    private void finish(String id,boolean ok){
                        main().post(()->{
                            if(token!=generation || !Integer.toString(serial).equals(id))return;
                            release();
                            voiceState=ok?"abgespielt":"Sprachfehler";
                            if(!ok){phase=-1;fallback(c,engine);}
                        });
                    }
                });
                voiceState="bereit";
                if(testPending)sample(c);
            }else fallback(c,engine);
        });
        tts=engine==null?new TextToSpeech(c,callback):new TextToSpeech(c,callback,engine);
        main().postDelayed(()->{if(token==generation && !ready)fallback(c,engine);},7000);
    }
    private static boolean german(){
        for(Locale l:new Locale[]{Locale.GERMANY,new Locale("de","AT"),Locale.GERMAN}){
            if(tts.setLanguage(l)<TextToSpeech.LANG_AVAILABLE)continue;
            Voice v=tts.getVoice();
            if(v!=null && !v.isNetworkConnectionRequired() && "de".equals(v.getLocale().getLanguage())
                    && !v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))return true;
        }
        java.util.Set<Voice> voices=tts.getVoices();
        if(voices!=null)for(Voice v:voices)
            if("de".equals(v.getLocale().getLanguage()) && !v.isNetworkConnectionRequired() &&
                !v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) &&
                tts.setVoice(v)==TextToSpeech.SUCCESS)return true;
        return false;
    }
    private static void fallback(Context c,String engine){
        String alt=null;
        if(engine==null && tts!=null)for(TextToSpeech.EngineInfo e:tts.getEngines())
            if(!e.name.equals(tts.getDefaultEngine())){alt=e.name;break;}
        boolean test=testPending;
        closeVoice();
        if(alt!=null){testPending=test;init(c,alt);return;}
        retryAt=SystemClock.elapsedRealtime()+60000;
        voiceState="Keine deutsche Offline-Stimme";
        Toast.makeText(c,"Deutsche Offline-Stimme in der Android-Sprachausgabe prüfen.",Toast.LENGTH_LONG).show();
    }
    private static AudioManager manager;
    private static void release(){
        if(focus!=null && manager!=null)manager.abandonAudioFocusRequest(focus);
        focus=null;
    }
    private static boolean play(Context c,String phrase){
        release();
        manager=c.getSystemService(AudioManager.class);
        if(manager!=null){
            focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(attributes()).setOnAudioFocusChangeListener(change->{}).build();
            manager.requestAudioFocus(focus);
        }
        int id=++serial;
        if(tts.speak(phrase,TextToSpeech.QUEUE_FLUSH,null,Integer.toString(id))==TextToSpeech.SUCCESS){
            main().postDelayed(()->{if(id==serial)release();},15000);
            return true;
        }
        closeVoice();retryAt=SystemClock.elapsedRealtime()+5000;return false;
    }
    static void closeVoice(){
        generation++;release();
        if(tts!=null){tts.shutdown();tts=null;}
        ready=false;spokenRoute=null;testPending=false;voiceState="aus";
    }
}
