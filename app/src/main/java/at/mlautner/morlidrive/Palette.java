package at.mlautner.morlidrive;

import android.content.*;
import android.widget.*;
import android.app.AlertDialog;

final class Palette {
    private static final String[] keys={"menu","surface","gps","obd","upper","lower","route","alternate","track","arrow"};
    private static final String[] labels={"Menüs und Symbole","Hintergrund der Karten und Tasten","GPS-Tempo","OBD-Tempo","Anzeige oben","Anzeige unten","Aktive und schnelle Route","Kurze Route","GPX-Vorlage","Fahrzeugpfeil"};
    private static final String[] names={"Standard","Eisblau","Minze","Sonnengelb","Lavendel","Pink","Türkis","Orange","Weiß"};
    private static final int[] colors={0,0xff69cbff,0xff78f0ae,0xffffda56,0xffc7a6ff,0xffff80c4,0xff39edec,0xffff9845,0xfff4f8ff};
    private static final int[] surfaces={0,0xff122f4b,0xff10342e,0xff342d1a,0xff282039,0xff381d31,0xff10333a,0xff39251d,0xff29323f};
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("palette911",0);}
    static int color(Context c,String key,int fallback){
        int i=prefs(c).getInt(key,0);
        if(i<=0 || i>=colors.length)return fallback;
        return "surface".equals(key)?surfaces[i]:colors[i];
    }
    static void options(MainActivity a){
        DriveUi ui=new DriveUi(a);
        LinearLayout box=ui.column();
        SharedPreferences p=prefs(a);
        AlertDialog d=new DriveDialog(a).setTitle("Farben und Tempoanzeige").setView(ui.scroll(box)).setNegativeButton("Zurück",null).create();
        CheckBox dual=new CheckBox(a);
        dual.setText("GPS und OBD nebeneinander · GPS-Genauigkeit");
        dual.setTextColor(DriveUi.TEXT);dual.setChecked(p.getBoolean("dual",true));if(Edition.OBD)ui.add(box,dual);
        ui.add(box,ui.text(Edition.BIKE?"Für alle Motorräder. Warnfarben bleiben fest.":"Für alle Fahrzeuge. Warnfarben bleiben fest. Ohne Doppelanzeige erscheint der Rundtacho.",14,DriveUi.MUTED));
        Spinner[] list=new Spinner[keys.length];
        for(int i=0;i<keys.length;i++)if(Edition.OBD || i!=3)list[i]=Cockpit97.spinner(a,box,labels[i],names,p.getInt(keys[i],0));
        ui.action(box,"Standardfarben",DriveUi.BLUE,()->{for(Spinner s:list)if(s!=null)s.setSelection(0);});
        ui.action(box,"Übernehmen",DriveUi.GREEN,()->{
            if(!a.settingsAllowed())return;
            int first=list[6].getSelectedItemPosition(),second=list[7].getSelectedItemPosition();
            if(first!=0 && first==second){a.toast("Für die beiden Routen verschiedene Farben wählen");return;}
            SharedPreferences.Editor e=p.edit().putBoolean("dual",dual.isChecked());
            for(int i=0;i<keys.length;i++)if(list[i]!=null)e.putInt(keys[i],list[i].getSelectedItemPosition());
            e.apply();d.dismiss();a.recreate();
        });
        d.show();
    }
}
