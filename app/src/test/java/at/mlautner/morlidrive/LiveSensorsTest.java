package at.mlautner.morlidrive;

import android.os.SystemClock;
import android.view.View;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class LiveSensorsTest {
    @After public void cleanup(){
        DriveService.latest=null;
        DriveService.driving=false;
        ObdClient.latest=null;
        ObdClient.supported=null;
        DriveService.history.clear();
    }
    private TripEngine.Fix fix(long mono,double lat,double lon,double speed){
        return new TripEngine.Fix(mono,mono,lat,lon,speed,5);
    }
    @Test public void actualPositionsSurviveHiddenMapAndGaps(){
        TripTrail trail=new TripTrail();
        trail.add(fix(1000,47,15,30));
        trail.add(fix(2000,47.0001,15,30));
        trail.add(fix(3000,47.0001,15.0001,30));
        trail.add(fix(3000,47.0001,15.0001,30));
        assertEquals(3,trail.size());
        assertEquals(15,trail.get(1).lon,0);
        assertFalse(trail.startsSegment(2));
        trail.add(fix(17000,47.0002,15.0002,30));
        trail.add(fix(18000,48,15.0002,30));
        assertTrue(trail.startsSegment(3));
        assertTrue(trail.startsSegment(4));
        long rev=trail.revision();
        for(int i=1;i<=3200;i++)trail.add(fix(18000+i*1000,48,15,0));
        assertTrue(trail.size()<=3000);
        assertTrue(trail.revision()>rev);
        trail.clear();
        assertEquals(0,trail.size());
    }
    @Test public void unitsProbeAndFrameFormats(){
        assertEquals(80,ObdCodec.decode("7E8 03 41 2F CC",47),.001);
        assertEquals(90,ObdCodec.decode("015C\rSEARCHING...41 5C 82",92),0);
        assertEquals(0,ObdCodec.decode("415E0000",94),0);
        assertEquals(.75,ObdCodec.decode("18DAF11004415E000F",94),0);
        assertEquals(1,ObdCodec.decode("413480008000",52),0);
        assertEquals(-1,ObdCodec.decode("4154FFFF",84),0);
        assertTrue(Double.isNaN(ObdCodec.decode("7F0112\r412F",47)));
        assertTrue(Double.isNaN(ObdCodec.decode("412F8011",47)));
        assertTrue(ObdCodec.supported("7E8 06 41 00 80 00 00 00",0).contains(1));
        for(int p:new int[]{47,92,94}){
            assertTrue(ObdClient.pollPid(p,Set.of(13),false));
            assertFalse(ObdClient.pollPid(p,Set.of(13),true));
        }
        Set<Integer> poll=new LinkedHashSet<>(Set.of(13));
        LiveData.extend(poll,Set.of(13,0x20,0x78,0xA1,0xC0),0);
        assertEquals(Set.of(13,0x78,0xA1),poll);
    }
    @Test public void chartsAcrossScreenChangesAndProfileSwitch(){
        SensorHistory h=new SensorHistory();
        long n=SystemClock.elapsedRealtime();
        ObdClient.Snapshot data=new ObdClient.Snapshot(Map.of(12,770d,92,88d,94,.6d),Map.of(12,n,92,n,94,n));
        h.collect(1,n,data,null,0);
        LiveData oil=h.series(1,92);
        h.collect(1,n+1000,data,null,0);
        h.collect(1,n+2000,null,null,0);
        assertSame(oil,h.series(1,92));
        assertEquals(88,oil.at(2),0);
        assertTrue(Double.isNaN(oil.at(0)));
        assertEquals(.01,h.series(1,VehicleDashboard.PER_MINUTE).at(1),.00001);
        assertEquals(2,h.seconds(12));
        h.collect(2,n+3000,null,null,0);
        assertTrue(Double.isNaN(h.series(2,92).max()));
    }
    @Test public void fuelDuringIdleWithActiveTripAndGpsDrift(){
        try(Store db=new Store(RuntimeEnvironment.getApplication())){
            db.set("intro_seen","true");
            db.set("offline_only","true");
            try(org.robolectric.android.controller.ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).create().start()){
                MainActivity a=controller.get();
                long n=SystemClock.elapsedRealtime();
                DriveService.driving=true;
                DriveService.latest=fix(n,47,15,4);
                ObdClient.latest=new ObdClient.Snapshot(Map.of(13,0d,12,770d),Map.of(13,n,12,n));
                assertTrue(VehicleDashboard.editable());
                a.openTankBook();
                ArrayList<View> buttons=new ArrayList<>();
                a.findViewById(android.R.id.content).findViewsWithText(buttons,"Tankvorgang erfassen",View.FIND_VIEWS_WITH_TEXT);
                assertFalse(buttons.isEmpty());
                assertTrue(buttons.get(0).performClick());
                assertTrue(DriveService.driving);
                ObdClient.latest=new ObdClient.Snapshot(Map.of(13,6d),Map.of(13,n));
                assertFalse(VehicleDashboard.editable());
            }
        }
    }
    @Test public void manualPercentAndFuelSources(){
        try(Store db=new Store(RuntimeEnvironment.getApplication())){
            db.set(Cockpit97.key(db,"startPercent"),"25");
            Cockpit97 c=new Cockpit97(db);
            assertEquals("25 % manuell",c.fuel(null));
            assertTrue(Double.isNaN(c.estimate()));
            long now=SystemClock.elapsedRealtime();
            Map<Integer,Double> values=new HashMap<>();
            Map<Integer,Long> clocks=new HashMap<>();
            for(int p:new int[]{16,36,81,94,157,47})clocks.put(p,now);
            values.put(16,10d);
            values.put(81,4d);
            values.put(47,0d);
            ObdClient.Snapshot data=new ObdClient.Snapshot(values,clocks);
            assertEquals("0 %",c.fuel(data));
            assertTrue(Double.isNaN(data.litresPerHour()));
            values.put(36,1.99999);
            assertTrue(Double.isNaN(new ObdClient.Snapshot(values,clocks).litresPerHour()));
            values.put(36,1.5);
            assertEquals(36000/(14.5*1.5*832),new ObdClient.Snapshot(values,clocks).litresPerHour(),.00001);
            values.put(157,.832);
            data=new ObdClient.Snapshot(values,clocks);
            assertTrue(data.estimatedFlow());
            assertEquals(3.6,data.litresPerHour(),.0001);
            values.put(94,0d);
            data=new ObdClient.Snapshot(values,clocks);
            assertFalse(data.estimatedFlow());
            assertEquals(0,data.litresPerHour(),0);
            clocks.put(94,now-17000);
            clocks.put(157,now-4000);
            clocks.put(36,now-4000);
            assertTrue(Double.isNaN(new ObdClient.Snapshot(values,clocks).litresPerHour()));
        }
    }
    @Test public void replayOneMinuteAcrossScreenChange()throws Exception{
        String path=System.getenv("SPURFALKE_OBD_REPLAY");
        List<String> rows=new ArrayList<>();
        if(path!=null)rows=java.nio.file.Files.readAllLines(new java.io.File(path).toPath());
        else for(int i=0;i<=60;i++)rows.add(i*1000+" "+Math.min(i,30)*.0001+" "+Math.max(0,i-30)*.0001+" 35 "+(1500+i)+" 85 35 6.4");
        assertEquals(61,rows.size());
        TripTrail trail=new TripTrail();
        SensorHistory h=new SensorHistory();
        long now=SystemClock.elapsedRealtime();
        LiveData chart=h.series(1,12);
        double length=0;
        for(String row:rows){
            String[] part=row.split(" ");
            long elapsed=Long.parseLong(part[0]);
            TripEngine.Fix gps=fix(now+elapsed,47+Double.parseDouble(part[1]),15+Double.parseDouble(part[2]),Double.parseDouble(part[3]));
            ObdClient.Snapshot sample=new ObdClient.Snapshot(
                Map.of(12,Double.parseDouble(part[4]),5,Double.parseDouble(part[5]),13,Double.parseDouble(part[6]),16,Double.parseDouble(part[7])),
                Map.of(12,now,5,now,13,now,16,now));
            trail.add(gps);
            if(trail.size()>1){
                assertFalse(trail.startsSegment(trail.size()-1));
                length+=TripEngine.meters(trail.get(trail.size()-2),gps);
            }
            h.collect(1,now+elapsed,sample,gps,length);
        }
        assertEquals(61,trail.size());
        assertTrue(length>TripEngine.meters(trail.get(0),trail.get(60))+50);
        assertSame(chart,h.series(1,12));
        assertEquals(60,h.seconds(12));
        assertEquals(60,h.seconds(16));
        assertTrue(chart.max()>chart.min());
    }
}
