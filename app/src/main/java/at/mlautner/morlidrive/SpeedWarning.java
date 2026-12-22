package at.mlautner.morlidrive;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.*;

final class SpeedWarning {
    private static boolean warned;
    private static long lastTone;
    private static int previousLimit;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("speed_options",0);}

    static void settings(Context c){
        SharedPreferences p=prefs(c);
        LinearLayout box=new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad=new DriveUi(c).dp(18);
        box.setPadding(pad,pad,pad,pad);
        CheckBox show=new CheckBox(c),sound=new CheckBox(c);
        show.setText("Tempolimit auf aktiver Route anzeigen");
        show.setChecked(p.getBoolean("show",true));
        sound.setText("Bei Überschreitung einmal piepsen");
        sound.setChecked(p.getBoolean("sound",false));
        TextView label=new TextView(c);
        SeekBar slider=new SeekBar(c);
        slider.setMax(20);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int value,boolean user){label.setText("Warnschwelle   +"+value+" km/h");}
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });
        label.setText("Warnschwelle   +0 km/h");
        slider.setProgress(p.getInt("margin",0));
        box.addView(show);box.addView(sound);box.addView(label);box.addView(slider);
        TextView note=new TextView(c);
        note.setText("Nur bei vorhandenem Kartenlimit und ausreichend genauem GPS. Beschilderung beachten. Die Schwelle gilt nur für die Warnung.");
        box.addView(note);
        new AlertDialog.Builder(c).setTitle("Geschwindigkeitswarnung").setView(box)
            .setPositiveButton("Speichern",(d,i)->{
                p.edit().putBoolean("show",show.isChecked()).putBoolean("sound",sound.isChecked())
                    .putInt("margin",slider.getProgress()).apply();
                warned=false;
            }).setNegativeButton("Abbrechen",null).show();
    }

    static boolean above(double speed,int limit,int margin){return limit>0 && speed>limit+margin;}

    static boolean evaluate(Context c,TripEngine.Fix fix,int limit){
        SharedPreferences p=prefs(c);
        long now=SystemClock.elapsedRealtime();
        if(limit!=previousLimit){warned=false;previousLimit=limit;}
        int margin=p.getInt("margin",0);
        if(limit==0 || fix==null || fix.kmh<=limit+margin-2)warned=false;
        if(fix==null || !above(fix.kmh,limit,margin))return false;
        if(!warned && p.getBoolean("sound",false) && (lastTone==0 || now-lastTone>=15000)){
            warned=true;lastTone=now;
            try{
                ToneGenerator tone=new ToneGenerator(AudioManager.STREAM_MUSIC,45);
                tone.startTone(ToneGenerator.TONE_PROP_BEEP,140);
                new Handler(Looper.getMainLooper()).postDelayed(tone::release,300);
            }catch(RuntimeException ignored){}
        }
        return true;
    }
}
