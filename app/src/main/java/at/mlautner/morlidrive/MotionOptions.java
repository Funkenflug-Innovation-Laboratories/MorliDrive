package at.mlautner.morlidrive;

import android.content.Context;
import android.content.SharedPreferences;
import android.widget.*;
import android.app.AlertDialog;

final class MotionOptions {
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("motion912",0);}
    static int read(Context c,String key,int standard,int min,int max){
        return Math.max(min,Math.min(max,prefs(c).getInt(key,standard)));
    }
    static int delay(Context c){return read(c,"hide",10,0,60);}
    static int fade(Context c){return read(c,"fade",350,0,1000);}
    static int turn(Context c){return read(c,"turn",650,0,1200);}
    static int pan(Context c){return read(c,"pan",950,0,1200);}

    private static SeekBar slider(Context c,LinearLayout box,String name,int value,int max,int step,boolean seconds){
        DriveUi ui=new DriveUi(c);
        TextView caption=ui.title("",15,DriveUi.TEXT);
        ui.add(box,caption);
        SeekBar bar=new SeekBar(c);
        bar.setContentDescription(name);
        bar.setMinimumHeight(ui.dp(42));
        bar.setMax(max/step);
        bar.setProgress(value/step);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int i,boolean user){
                caption.setText(name+" · "+(i==0?(seconds?"Immer sichtbar":"Sofort"):i*step+(seconds?" s":" ms")));
            }
        });
        // Populate the initial caption even if progress is zero.
        caption.setText(name+" · "+(value==0?(seconds?"Immer sichtbar":"Sofort"):value+(seconds?" s":" ms")));
        ui.add(box,bar);
        return bar;
    }
    static void show(MainActivity a){
        DriveUi ui=new DriveUi(a);
        LinearLayout box=ui.column();
        AlertDialog d=new DriveDialog(a).setTitle("Kartenbewegung und Leisten").setView(ui.scroll(box)).setNegativeButton("Zurück",null).create();
        SeekBar turn=slider(a,box,"Drehung",turn(a),1200,50,false);
        SeekBar pan=slider(a,box,"GPS-Nachführung",pan(a),1200,50,false);
        ui.add(box,ui.text("Längere Übergänge wirken ruhiger. Bei 0 folgt die Karte jeder GPS-Meldung sofort.",14,DriveUi.MUTED));
        SeekBar hide=slider(a,box,"Leisten ausblenden nach",delay(a),60,1,true);
        SeekBar fade=slider(a,box,"Ein- und Ausblenden",fade(a),1000,50,false);
        CheckBox slide=new CheckBox(a);
        slide.setText("Leisten beim Ausblenden verschieben");
        slide.setTextColor(DriveUi.TEXT);
        slide.setChecked(prefs(a).getBoolean("slide",true));ui.add(box,slide);
        ui.add(box,ui.text("Fadenkreuz gedrückt halten, um zwischen Norden und Fahrtrichtung zu wechseln. Nach dem Verschieben bleibt es sichtbar.",14,DriveUi.MUTED));
        ui.action(box,"Standardwerte",DriveUi.BLUE,()->{
            turn.setProgress(13);pan.setProgress(19);hide.setProgress(10);fade.setProgress(7);slide.setChecked(true);
        });
        ui.action(box,"Übernehmen",DriveUi.GREEN,()->{
            if(!a.settingsAllowed())return;
            prefs(a).edit().putInt("turn",turn.getProgress()*50).putInt("pan",pan.getProgress()*50)
                .putInt("hide",hide.getProgress()).putInt("fade",fade.getProgress()*50)
                .putBoolean("slide",slide.isChecked()).apply();
            d.dismiss();a.rebuildCockpit();
        });
        d.show();
    }
}
