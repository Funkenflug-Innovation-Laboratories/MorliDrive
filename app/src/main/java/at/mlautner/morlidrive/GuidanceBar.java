package at.mlautner.morlidrive;

import android.content.Context;
import android.view.*;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Shown above the map, independent of the auto-hiding control bars. */
final class GuidanceBar extends LinearLayout {
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final TextView symbol,hint,detail,sign;
    private long lastFix,lastAttempt,arrivalUntil;
    private int off;
    private boolean calculating;
    private RouteOverlay.Trip trip;

    static TextView createSign(Context c){
        TextView v=new DriveUi(c).title("",17,0xff121622);
        v.setGravity(Gravity.CENTER);
        v.setVisibility(GONE);
        return v;
    }
    static void updateSign(TextView v,TripEngine.Fix f,int limit){
        Context c=v.getContext();
        boolean high=SpeedWarning.evaluate(c,f,limit);
        if(limit==0 || !SpeedWarning.prefs(c).getBoolean("show",true)){v.setVisibility(GONE);return;}
        v.setVisibility(VISIBLE);
        v.setText(String.valueOf(limit));
        v.setContentDescription("Kartenlimit "+limit+" km/h");
        GradientDrawable circle=new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(high ? 0xffc42039 : 0xffffffff);
        circle.setStroke(new DriveUi(c).dp(4),0xffed2839);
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
        if(RouteOverlay.active==null){
            if(now>=arrivalUntil)setVisibility(GONE);
            trip=null;
            return;
        }
        if(trip!=RouteOverlay.active){trip=RouteOverlay.active;off=0;lastFix=-1;arrivalUntil=0;}
        setVisibility(VISIBLE);
        if(f==null || now-f.mono>3000){
            symbol.setText("–");hint.setText("Warte auf GPS");detail.setText("Ankunft noch offen");
            sign.setVisibility(GONE);return;
        }
        Itinerary.visit(getContext(),trip.route,f);
        Guidance g=Guidance.at(trip.route,f);
        if(g.gap>65 && f.mono!=lastFix){
            if(++off>=3 && !calculating && (lastAttempt==0 || now-lastAttempt>20000))recalculate(f,trip);
        }else if(g.gap<=65)off=0;
        lastFix=f.mono;
        JunctionLayer.Kind kind=JunctionLayer.Kind.of(g.action);
        int color=g.gap>65 ? DriveUi.AMBER : g.end ? DriveUi.GREEN : kind.color;
        symbol.setText(g.gap>65?"!":g.arrived?"✓":kind.symbol);
        symbol.setTextColor(color);
        hint.setTextColor(color);
        hint.setText(g.hint());
        detail.setText(g.gap>65 ? (calculating?"Berechne neue Route …":"Ankunft noch offen")
                : g.arrived?"Fahrtziel erreicht":g.eta(System.currentTimeMillis()));
        updateSign(sign,f,g.limit);
        if(isShown() && hasWindowFocus())NavTools.speak(getContext(),trip.route,g,f);
        if(g.arrived){NavTools.prefs(getContext()).edit().remove("destination").apply();arrivalUntil=now+8000;RouteOverlay.original=java.util.Collections.emptyList();RouteOverlay.active=null;}
    }
    private void recalculate(TripEngine.Fix f,RouteOverlay.Trip old){
        lastAttempt=SystemClock.elapsedRealtime();calculating=true;
        java.io.File root=new MapPacks(getContext()).root;
        Itinerary plan=new Itinerary(old.route);
        worker.execute(()->{
            try {
                LocalRoute fresh=LocalRoute.route(root,f.lat,f.lon,old.target.latitude,old.target.longitude,old.route.shortMode,plan.via,plan.avoid);
                fresh.pause=plan.pause;
                RouteOverlay.Trip replacement=new RouteOverlay.Trip(fresh,old.target);
                post(()->{
                    if(RouteOverlay.active==old && isShown() && hasWindowFocus() && off>=3)RouteOverlay.active=replacement;
                });
            }catch(Exception ignored){ /* Keep the original route when offline data is missing. */ }
            finally{post(()->calculating=false);}
        });
    }
}
