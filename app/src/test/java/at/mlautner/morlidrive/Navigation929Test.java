package at.mlautner.morlidrive;

import android.content.Context;
import android.os.SystemClock;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class Navigation929Test {
    private static File roads(){
        String path=System.getenv("MORLI_TEST_ROUTER");
        Assume.assumeNotNull(path);
        return new File(path);
    }
    private static TripEngine.Fix fix(long mono,double speed){
        return new TripEngine.Fix(mono,mono,47.04930,15.1430,speed,5);
    }
    @Test public void voitsbergViaBridgeInBothModes()throws Exception{
        for(boolean alt:new boolean[]{false,true}){
            LocalRoute r=LocalRoute.route(roads(),47.04960,15.1404,47.04930,15.1430,alt);
            assertFalse(TurnGuard.crossesMedian(r));
            assertTrue(r.turns.toString(),r.turns.containsValue("Kreisverkehr · Ausfahrt 2 über die Brücke"));
            assertTrue(Arrays.stream(r.lat).max().getAsDouble()>47.04985);
            assertTrue(Arrays.stream(r.lat).min().getAsDouble()<47.04903);
            assertFalse(r.turns.containsValue("Scharf links"));
            assertTrue(r.meters[r.lat.length-1]<550);
        }
        LocalRoute reverse=LocalRoute.route(roads(),47.04930,15.1430,47.04960,15.1404);
        assertFalse(TurnGuard.crossesMedian(reverse));
        assertTrue(reverse.meters[reverse.lat.length-1]<340);
        LocalRoute straight=LocalRoute.route(roads(),47.049058,15.141322,47.04930,15.1430);
        assertTrue(straight.meters[straight.lat.length-1]<160);
    }
    @Test public void navigationKeepsGpsTripAliveEvenAtZero(){
        TripEngine e=new TripEngine();
        e.navigating=true;
        assertEquals(TripEngine.Event.START,e.accept(fix(1000,0),true));
        assertEquals(TripEngine.Event.NONE,e.accept(fix(305000,0),true));
        assertEquals(TripEngine.Event.NONE,e.obdSpeed(306000,0));
        assertEquals(0,e.distanceM,0);
        e.navigating=false;
        assertEquals(TripEngine.Event.STOP,e.accept(fix(307000,0),true));
    }
    @Test public void optionDefaultsOffAndIndependentOfRecording(){
        Context c=RuntimeEnvironment.getApplication();
        TripEngine.Fix old=DriveService.latest;
        try{
            NavTools.prefs(c).edit().remove("standstillOnly").apply();
            DriveService.latest=fix(SystemClock.elapsedRealtime(),50);
            assertFalse(NavTools.locked(c));
            NavTools.prefs(c).edit().putBoolean("standstillOnly",true).apply();
            assertTrue(NavTools.locked(c));
            DriveService.latest=fix(SystemClock.elapsedRealtime(),0);
            assertFalse(NavTools.locked(c));
            DriveService.latest=null;
            assertFalse(NavTools.locked(c));
        }finally{
            NavTools.prefs(c).edit().remove("standstillOnly").apply();
            DriveService.latest=old;
        }
    }
    @Test public void offlineLimitMatchesRoadWithoutNavigation()throws Exception{
        File data=new File("src/main/assets/"+SpeedLimits.ASSET);
        try(FileInputStream in=new FileInputStream(data)){
            SpeedLimits index=new SpeedLimits(in.getChannel().map(java.nio.channels.FileChannel.MapMode.READ_ONLY,0,data.length()));
            TripEngine.Fix east=fix(1000,70);
            east.measuredCourse=90;
            assertEquals(80,index.lookup(east));
            east.measuredCourse=0;
            assertEquals(0,index.lookup(east));
            assertEquals(0,index.lookup(new TripEngine.Fix(1000,1000,0,0,20,4)));
        }
    }
    @Test public void stopAtTurnAndRecoverWithoutInventingAStop()throws Exception{
        LocalRoute r=LocalRoute.route(roads(),47.04960,15.1404,47.04930,15.1430);
        Arrays.fill(r.tunnels,false);
        RouteMotion.Tunnel m=new RouteMotion.Tunnel();
        RouteMotion p=new RouteMotion(r,3,18,1000);
        Guidance g=Guidance.at(r,p.fix);
        assertNull(m.advance(r,p.fix,1000,Double.NaN));
        assertEquals(18,m.advance(r,p.fix,4000,Double.NaN).meters,.1);
        assertEquals(18,m.advance(r,p.fix,5000,0).meters,.1);
        assertEquals(18,m.advance(r,p.fix,6000,Double.NaN).meters,.1);
        assertTrue(m.advance(r,p.fix,7000,100).meters<r.meters[g.next]);
        assertNull(m.advance(r,new RouteMotion(r,4,0,8000).fix,8000,Double.NaN));
        assertEquals(0,r.passed);
    }
    @Test public void longMappedTunnelSurvivesSixMinutes()throws Exception{
        LocalRoute r=LocalRoute.route(roads(),47.135,15.389,46.998,15.444);
        r.turns.clear();Arrays.fill(r.tunnels,true);
        RouteMotion.Tunnel m=new RouteMotion.Tunnel();
        RouteMotion p=new RouteMotion(r,3,95,1000);
        RouteMotion display=null;
        for(int i=1;i<=355;i++)display=m.advance(r,p.fix,1000L*i,99);
        assertNotNull(display);
        assertEquals(3+354*99/3.6,display.meters,.1);
        assertEquals(0,r.passed);
        assertNull(m.advance(r,new RouteMotion(r,9700,94,356000).fix,356000,94));
        Arrays.fill(r.tunnels,false);
        for(int i=1;i<=95;i++)display=m.advance(r,p.fix,i*1000L,99);
        assertNull(display);
    }
    @Test public void receiptWithoutOdometerAndTripCounter(){
        try(Store db=new Store(RuntimeEnvironment.getApplication())){
            db.set(Cockpit97.key(db,"tank"),"50");
            db.set(Cockpit97.key(db,"consumption"),"5");
            db.getWritableDatabase().execSQL("INSERT INTO trips(started,ended,meters,vehicle_id) VALUES(1,2,50000,1)");
            db.fuel(100,-1,40.0,1,40.0,"",true,"");
            Cockpit97 layout=new Cockpit97(db);
            assertEquals(100,layout.estimate(),.01);
            db.getWritableDatabase().execSQL("INSERT INTO trips(started,ended,meters,vehicle_id) VALUES(101,102,100000,1)");
            layout.recalc();assertEquals(90,layout.estimate(),.01);
            db.set(Cockpit97.key(db,"startPercent"),"100");
            db.set(Cockpit97.key(db,"startTime"),"103");
            db.set(Cockpit97.key(db,"startKm"),"-100");
            layout.recalc();assertEquals(75,layout.estimate(),.01);
            assertEquals(150,db.totalKm(),.01);
        }
    }
    @Test public void cancelledComparisonSkipsRouting()throws Exception{
        LocalRoute.Job job=new LocalRoute.Job();job.cancel();
        try{
            LocalRoute.compute(roads(),47,15,48,16,true,Collections.emptyList(),Collections.emptyList(),job,null,Double.NaN);
            fail();
        }catch(InterruptedIOException cancelled){assertTrue(job.cancelled);}
    }
}
