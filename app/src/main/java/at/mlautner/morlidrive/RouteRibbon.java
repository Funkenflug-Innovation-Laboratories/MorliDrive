package at.mlautner.morlidrive;

import android.content.Context;
import android.view.Gravity;
import android.widget.*;

/** Shared cockpit and navigator display, including during local preview. */
final class RouteRibbon extends LinearLayout {
    private final TextView extra,lanes,exit;
    private final ProgressBar progress;
    RouteRibbon(Context c){
        super(c);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        DriveUi ui=new DriveUi(c);
        progress=new ProgressBar(c,null,android.R.attr.progressBarStyleHorizontal);
        progress.setMax(1000);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(DriveUi.GREEN));
        addView(progress,-1,ui.dp(5));
        extra=row(ui,14,0xef102840);
        exit=row(ui,16,0xff0752a7);
        lanes=row(ui,23,0xf5102239);
        setVisibility(GONE);
        LaneIndex.load(c);
    }
    private TextView row(DriveUi ui,int size,int color){
        TextView v=ui.title("",size,0xffffffff);
        v.setMaxLines(1);v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        v.setGravity(Gravity.CENTER);
        v.setBackground(ui.panel(color,9,0x5577aacc));
        v.setPadding(ui.dp(9),0,ui.dp(9),0);
        v.setAutoSizeTextTypeUniformWithConfiguration(11,size,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        addView(v,-2,ui.dp(size+13));
        return v;
    }
    private static void set(TextView v,CharSequence value){
        v.setVisibility(value==null || value.length()==0?GONE:VISIBLE);
        v.setText(value);
    }
    void render(LocalRoute r,Guidance g,TripEngine.Fix f,String status){
        if(g==null || g.gap>65){setVisibility(GONE);return;}
        setVisibility(VISIBLE);
        progress.setProgress((int)(g.traveled*1000/Math.max(1,g.traveled+g.remaining)));
        set(extra,status!=null?status:g.then);
        LaneIndex index=LaneIndex.current;
        boolean exitKnown=index!=null && !g.end && g.gap<30 && g.meters<=2000;
        boolean show=exitKnown && status==null && g.gap<15 && f!=null && f.accuracy<=15 && g.meters<=800;
        LaneIndex.Edge ramp=exitKnown?index.find(r,g.next,true):null;
        LaneIndex.Edge approach=show?index.find(r,g.next-1,false):null;
        set(exit,ramp==null?null:ramp.value);
        set(lanes,approach!=null && (approach.fast || g.meters<=250)?
                LaneIndex.arrows(approach.value,g.action,ramp!=null):null);
    }
}
