package at.mlautner.morlidrive;

import android.app.AlertDialog;
import android.content.Context;
import android.text.InputType;
import android.widget.*;
import java.util.function.IntConsumer;

final class PauseDialog {
    static AlertDialog show(Context c,int number,int current,IntConsumer save,Runnable remove){
        DriveUi ui=new DriveUi(c);
        LinearLayout box=ui.column();
        EditText field=ui.field(box,"Pause in Minuten","0 = ohne Pause",
                Integer.toString(current),InputType.TYPE_CLASS_NUMBER);
        field.setSelectAllOnFocus(true);
        field.selectAll();
        LinearLayout presets=ui.row();
        for(int minutes:new int[]{0,15,30,60}){
            Button b=ui.button(Integer.toString(minutes),DriveUi.BLUE,false,()->{
                field.setText(String.format(java.util.Locale.getDefault(),"%d",minutes));field.selectAll();
            });
            presets.addView(b,new LinearLayout.LayoutParams(0,ui.dp(48),1));
        }
        ui.add(box,presets);
        ui.add(box,ui.text("Die Pause zählt zur Ankunftszeit. Bei früherer Weiterfahrt entfällt der Rest.",14,DriveUi.MUTED));
        AlertDialog.Builder builder=new DriveDialog(c).setTitle("Zwischenstopp "+number)
            .setView(ui.scroll(box)).setNegativeButton("Abbrechen",null).setPositiveButton("Speichern",null);
        if(remove!=null)builder.setNeutralButton("Entfernen",(dialog,which)->
            new DriveDialog(c).setTitle("Stopp "+number+" entfernen?")
                .setNegativeButton("Abbrechen",null).setPositiveButton("Entfernen",(d,i)->remove.run()).show());
        AlertDialog dialog=builder.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            int minutes;
            try{minutes=Integer.parseInt(field.getText().toString().trim());}
            catch(NumberFormatException e){minutes=-1;}
            if(minutes<0 || minutes>StopTime.MAX){
                field.setError("0 bis 1440 Minuten eingeben");return;
            }
            dialog.dismiss();save.accept(minutes);
        });
        return dialog;
    }
}
