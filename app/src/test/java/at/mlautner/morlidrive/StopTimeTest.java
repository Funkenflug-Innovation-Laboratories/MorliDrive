package at.mlautner.morlidrive;

import android.app.AlertDialog;
import android.content.Context;
import java.io.File;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class StopTimeTest {
    private final Context app=RuntimeEnvironment.getApplication();
    private TripEngine.Fix fix(LocalRoute r,int index){
        return new TripEngine.Fix(1000,1000,r.lat[index],r.lon[index],0,5);
    }
    @Test public void twoStopsAndEarlyDeparture()throws Exception{
        String path=System.getenv("MORLI_TEST_ROUTER");Assume.assumeNotNull(path);
        LocalRoute r=LocalRoute.route(new File(path),47.0717,15.4312,47.0463,15.4507);
        int a=r.lat.length/4,b=3*r.lat.length/4;
        r.viaIndices=new int[]{a,b};
        r.via=Arrays.asList(StopTime.point(r.lat[a],r.lon[a],15),StopTime.point(r.lat[b],r.lon[b],30));
        int travel=(int)Math.ceil(r.seconds/60.0);
        assertEquals(travel+45,r.totalMinutes());
        TripEngine.Fix first=fix(r,0);
        long now=System.currentTimeMillis();
        Guidance before=Guidance.at(r,first);
        assertEquals(r.seconds+2700,before.remainingSeconds(now),.01);
        r.via.set(0,StopTime.point(r.lat[a],r.lon[a],20));
        assertEquals(r.seconds+3000,Guidance.at(r,first).remainingSeconds(now),.01);
        assertTrue(r.visit(r.lat[a],r.lon[a],now));
        assertEquals(30,r.pauseMinutes());
        Guidance atStop=Guidance.at(r,fix(r,a));
        assertEquals(r.seconds-r.times[a]+3000,atStop.remainingSeconds(now),.1);
        assertEquals(atStop.remainingSeconds(now)-300,atStop.remainingSeconds(now+300000),.01);
        assertEquals(atStop.eta(now).split("  ·")[0],atStop.eta(now+300000).split("  ·")[0]);
        assertFalse(r.visit(r.lat[a],r.lon[a],now+300000));
        new Itinerary(r).save(app);
        Itinerary saved=new Itinerary(app);
        assertEquals(1,saved.via.size());
        assertEquals(30,StopTime.minutes(saved.via.get(0)));
        assertEquals(900,saved.pause.seconds(now+300000),0);
        assertTrue(r.visit(r.lat[a]+.001,r.lon[a],now+300000));
        assertEquals(0,r.pause.seconds(now+300000),0);
        assertTrue(r.visit(r.lat[b],r.lon[b],now+600000));
        assertEquals(0,r.pauseMinutes());
        assertEquals(1800,r.pause.seconds(now+600000),0);
        assertEquals(0,r.pause.seconds(now+2500000),0);
    }
    @Test public void oldItinerariesAndSort(){
        NavTools.prefs(app).edit().putString("stages","[[false,47,15],[true,48,16]]").apply();
        Itinerary p=new Itinerary(app);
        assertEquals(0,StopTime.minutes(p.via.get(0)));
        p.via.add(StopTime.point(46,14,25));
        Collections.reverse(p.via);p.save(app);
        Itinerary restored=new Itinerary(app);
        assertEquals(25,StopTime.minutes(restored.via.get(0)));
        assertEquals(46,restored.via.get(0)[0],0);
        assertEquals(1,restored.avoid.size());
        assertEquals(0,StopTime.planned(restored.via,1));
        assertEquals(0,StopTime.minutes(StopTime.point(1,2,-1)));
        assertEquals(0,StopTime.minutes(StopTime.point(1,2,1441)));
    }
    @Test public void customDurationAndValidation(){
        android.app.Activity activity=Robolectric.buildActivity(android.app.Activity.class).setup().get();
        int[] value={-1};
        AlertDialog d=PauseDialog.show(activity,1,0,v->value[0]=v,null);
        android.widget.EditText input=field(d.getWindow().getDecorView());
        assertNotNull(input);
        input.setText("1441");d.getButton(-1).performClick();
        assertTrue(d.isShowing());assertEquals(-1,value[0]);
        input.setText("37");d.getButton(-1).performClick();
        assertEquals(37,value[0]);assertFalse(d.isShowing());
    }
    private android.widget.EditText field(android.view.View v){
        if(v instanceof android.widget.EditText)return (android.widget.EditText)v;
        if(v instanceof android.view.ViewGroup){
            android.view.ViewGroup g=(android.view.ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++){
                android.widget.EditText f=field(g.getChildAt(i));
                if(f!=null)return f;
            }
        }
        return null;
    }
}
