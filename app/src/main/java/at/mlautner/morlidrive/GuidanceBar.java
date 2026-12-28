package at.mlautner.morlidrive;

import android.content.Context;
import android.view.*;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;

/** Shown above the map, independent of the auto-hiding control bars. */
final class GuidanceBar extends LinearLayout {
    private final TextView symbol,hint,detail,sign;
    private TextView mapSign;
    void attach(FrameLayout frame,boolean full){
        DriveUi ui=new DriveUi(getContext());
        mapSign=createSign(getContext());
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(ui.dp(48),ui.dp(48),Gravity.TOP|Gravity.END);
        lp.setMargins(0,ui.dp(full?10:62),ui.dp(10),0);
        frame.addView(mapSign,lp);
    }
    static TextView createSign(Context c){
        TextView v=new DriveUi(c).title("",17,0xff121622);
        v.setGravity(Gravity.CENTER);
        v.setVisibility(GONE);
        return v;
    }
    static void updateSign(TextView v,TripEngine.Fix f,int limit){
        Context c=v.getContext();
        boolean high=SpeedWarning.evaluate(c,f,limit);
        if(!SpeedWarning.prefs(c).getBoolean("show",true)){v.setVisibility(GONE);return;}
        v.setVisibility(VISIBLE);
        v.setText(limit>0?String.valueOf(limit):"–");
        v.setContentDescription(limit>0?"Kartenlimit "+limit+" km/h":"Tempolimit unbekannt");
        GradientDrawable circle=new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(high ? 0xffc42039 : 0xffffffff);
        circle.setStroke(new DriveUi(c).dp(4),limit>0?0xffed2839:0xff8192a5);
        v.setTextColor(high ? 0xffffffff : 0xff121622);
        v.setBackground(circle);
    }

    GuidanceBar(Context c){
        super(c);
        DriveUi ui=new DriveUi(c);
        setBackground(ui.panel(0xff102840,14,DriveUi.BORDER));
        setPadding(ui.dp(5),ui.dp(4),ui.dp(7),ui.dp(4));
        setGravity(Gravity.CENTER_VERTICAL);
        symbol=ui.title("",28,DriveUi.BLUE);
        symbol.setGravity(Gravity.CENTER);
        addView(symbol,ui.dp(40),ui.dp(46));
        LinearLayout words=ui.column();
        hint=ui.title("",18,DriveUi.TEXT);
        detail=ui.text("",13,DriveUi.MUTED);
        for(TextView t:new TextView[]{hint,detail}){
            t.setMaxLines(1);
            t.setAutoSizeTextTypeUniformWithConfiguration(10,t==hint?18:13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            words.addView(t,-1,ui.dp(t==hint?25:20));
        }
        addView(words,new LayoutParams(0,-2,1));
        sign=createSign(c);
        addView(sign,ui.dp(44),ui.dp(44));
        setVisibility(GONE);
    }
    void update(TripEngine.Fix f){
        long now=SystemClock.elapsedRealtime();
        Navigator.tick(getContext(),f);
        RouteOverlay.Trip trip=RouteOverlay.active;
        Guidance g=trip==null?null:trip.guidance;
        boolean lost=Navigator.stale(f,now);
        boolean solo=trip==null && now>=Navigator.arrivalUntil;
        if(mapSign!=null){
            if(solo){
                updateSign(mapSign,f,SpeedLimits.current(f,now));
                setVisibility(GONE);return;
            }
            mapSign.setVisibility(GONE);
        }
        updateSign(sign,f,SpeedLimits.current(f,now));
        if(solo){
            setVisibility(sign.getVisibility()==VISIBLE?VISIBLE:GONE);
            symbol.setText("");symbol.setVisibility(GONE);
            hint.setTextColor(DriveUi.TEXT);
            hint.setText("Tempolimit");
            detail.setText(lost?"GPS fehlt":SpeedLimits.current(f,now)==0?"Keine eindeutige Angabe":"Laut Karte · Beschilderung beachten");
            return;
        }
        setVisibility(VISIBLE);
        symbol.setVisibility(VISIBLE);
        boolean off=trip!=null && (trip.off>=2 || trip.off>0 && g==null);
        JunctionLayer.Kind kind=JunctionLayer.Kind.of(g==null?"Geradeaus":g.action);
        int color=lost || off?DriveUi.AMBER:trip==null || g!=null && g.end?DriveUi.GREEN:kind.color;
        symbol.setText(trip==null?"✓":off?"!":g==null?"–":kind.symbol);
        symbol.setTextColor(color);hint.setTextColor(color);
        hint.setText(trip==null?"Ziel erreicht":off?"Abseits der Route":g==null?"Warte auf GPS":g.hint());
        String info=trip==null?"Fahrtziel erreicht":lost?trip.estimation():
                off?trip.job!=null?"Berechne neue Route …":trip.failure:
                g==null?"GPS wird gesucht":g.eta(System.currentTimeMillis());
        detail.setText(Edition.TRUCK?Edition.TRUCK_NOTICE+" · "+info:info);
    }
}
