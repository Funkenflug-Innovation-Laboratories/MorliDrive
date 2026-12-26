package at.mlautner.morlidrive;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class Drive14Test {
    private TripEngine.Fix point(int t,double x,double speed){
        return new TripEngine.Fix(t*1000,t*1000,0,x/111194.9266,speed,5);
    }
    @Test public void twoMinuteReplay(){
        MapMode.Camera cam=new MapMode.Camera();
        MapMode.Course course=new MapMode.Course();
        double h=90,last=0;
        for(int t=0;t<=120;t++){
            double x=t<=60?t*10:t<=90?600+(t%2==0?4:-4):600+(t-90)*10;
            if(t==15)x-=22;
            if(t==25)x+=500;
            if(t==40)x+=20;
            TripEngine.Fix f=point(t,x,t>60&&t<=90?0:36);
            h=course.update(f,t==32?270:90,h);
            assertEquals(90,h,.01);
            if(cam.accept(f,h)){
                assertFalse(t>60&&t<=90);
                assertTrue(x>=last && x-last<=20);
                last=x;
            }
            assertTrue(Math.abs(last-(t<=60?t*10:t<=90?600:600+(t-90)*10))<=10);
        }
        assertEquals(900,last,0);
    }
    @Test public void serviceOpensOneTripWithoutSyntheticLocations(){
        org.robolectric.android.controller.ServiceController<DriveService> service=
            Robolectric.buildService(DriveService.class).create();
        try(Store db=new Store(RuntimeEnvironment.getApplication())){
            long now=android.os.SystemClock.elapsedRealtime();
            service.get().onSpeed(now-4000,15);
            assertFalse(DriveService.driving);
            service.get().onSpeed(now,1);
            service.get().onSpeed(now,5);
            assertTrue(DriveService.driving);
            assertEquals(1,db.sum("SELECT COUNT(*) FROM trips WHERE ended IS NULL"),0);
            assertEquals(0,db.sum("SELECT COUNT(*) FROM points"),0);
        }finally{service.destroy();}
    }
    @Test public void immediatelyStartsWithoutGps(){
        TripEngine e=new TripEngine();
        assertEquals(TripEngine.Event.NONE,e.obdSpeed(0,Double.NaN));
        assertEquals(TripEngine.Event.NONE,e.obdSpeed(0,0));
        assertEquals(TripEngine.Event.START,e.obdSpeed(1,1));
        assertEquals(TripEngine.Event.NONE,e.obdSpeed(1000,20));
        assertEquals(TripEngine.Event.NONE,e.accept(point(2,200,30)));
        assertEquals(0,e.distanceM,0);
        assertEquals(TripEngine.Event.STOP,e.obdSpeed(302000,0));
    }
    @Test public void gpsFallbackAndBuffer(){
        TripEngine e=new TripEngine();
        for(int i=0;i<15;i++)e.accept(point(i,10*i,36),true);
        assertFalse(e.active);
        for(int i=15;i<25;i++)assertEquals(TripEngine.Event.NONE,e.accept(point(i,10*i,36)));
        assertEquals(TripEngine.Event.START,e.accept(point(25,250,36)));
        e=new TripEngine();
        e.accept(point(0,0,36));e.accept(point(1,10,36));
        assertEquals(TripEngine.Event.START,e.obdSpeed(1100,12));
        assertEquals(10,e.distanceM,.01);
    }
    @Test public void syncOnlyUsesFreshMatchingOdometer(){
        long now=android.os.SystemClock.elapsedRealtime();
        Map<Integer,Double> values=Map.of(166,12345.6,13,0d);
        ObdClient.Snapshot data=new ObdClient.Snapshot(values,Map.of(166,now,13,now),"A");
        assertTrue(Double.isNaN(OdometerSync.reading(data,"B")));
        assertTrue(Double.isNaN(OdometerSync.reading(new ObdClient.Snapshot(values,Map.of(166,now-16000),"A"),"A")));
        assertTrue(OdometerSync.stationary(data));
        try(Store db=new Store(RuntimeEnvironment.getApplication())){
            db.calibrate(12000);
            double distance=db.totalKm();
            db.calibrate(OdometerSync.reading(data,"A"));
            assertEquals(12345.6,db.odo(),.001);
            assertEquals(distance,db.totalKm(),0);
        }
    }
}
