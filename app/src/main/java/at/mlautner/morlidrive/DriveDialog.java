package at.mlautner.morlidrive;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.view.*;
import android.widget.*;

/** Shared dark surfaces and touch targets for the cockpit's modal menus. */
final class DriveDialog extends AlertDialog.Builder {
    private final DriveUi ui;
    DriveDialog(Context context){
        super(context);
        ui=new DriveUi(context);
    }

    @Override public DriveDialog setTitle(CharSequence title){
        TextView heading=ui.title(title.toString(),20,DriveUi.TEXT);
        heading.setPadding(ui.dp(20),ui.dp(18),ui.dp(20),ui.dp(10));
        setCustomTitle(heading);
        return this;
    }

    @Override public DriveDialog setItems(CharSequence[] items,DialogInterface.OnClickListener click){
        setAdapter(new BaseAdapter(){
            public int getCount(){return items.length;}
            public Object getItem(int i){return items[i];}
            public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                TextView text;
                if(recycled==null){
                    FrameLayout row=new FrameLayout(getContext());
                    text=ui.text("",16,DriveUi.TEXT);
                    text.setBackground(ui.panel(DriveUi.SURFACE,13,DriveUi.BORDER));
                    text.setPadding(ui.dp(15),ui.dp(12),ui.dp(14),ui.dp(12));
                    text.setGravity(Gravity.CENTER_VERTICAL);
                    text.setMinHeight(ui.dp(52));
                    row.setPadding(ui.dp(14),ui.dp(4),ui.dp(14),ui.dp(4));
                    row.addView(text,-1,-2);
                    row.setTag(text);
                    recycled=row;
                }else text=(TextView)recycled.getTag();
                text.setText(items[i]);
                return recycled;
            }
        },click);
        return this;
    }

    @Override public AlertDialog create(){
        AlertDialog d=super.create();
        d.setOnShowListener(ignored->{
            Window w=d.getWindow();
            if(w!=null){
                w.setBackgroundDrawable(ui.panel(DriveUi.BACKGROUND,20,DriveUi.BORDER));
                w.setLayout(Math.min(ui.dp(480),(int)(getContext().getResources().getDisplayMetrics().widthPixels*.92f)), -2);
                w.setDimAmount(.64f);
            }
            ListView list=d.getListView();
            if(list!=null){
                list.setDivider(null);
                list.setDrawSelectorOnTop(true);
                list.setPadding(0,0,0,ui.dp(8));
            }
            for(int which:new int[]{-1,-2,-3}){
                Button b=d.getButton(which);
                if(b==null)continue;
                b.setAllCaps(false);
                b.setTextColor(which==-1?DriveUi.GREEN:which==-2?DriveUi.MUTED:DriveUi.BLUE);
                b.setMinHeight(ui.dp(48));
            }
        });
        return d;
    }
}
