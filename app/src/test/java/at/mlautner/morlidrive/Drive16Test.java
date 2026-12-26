package at.mlautner.morlidrive;

import android.content.Intent;
import android.os.BatteryManager;
import android.os.SystemClock;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import java.util.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class Drive16Test {
    @Test public void chargingFullAndPluggedWithoutCharging(){
        PhoneBattery b=new PhoneBattery(RuntimeEnvironment.getApplication());
        Intent sample=new Intent(Intent.ACTION_BATTERY_CHANGED)
            .putExtra(BatteryManager.EXTRA_LEVEL,77).putExtra(BatteryManager.EXTRA_SCALE,100)
            .putExtra(BatteryManager.EXTRA_PLUGGED,BatteryManager.BATTERY_PLUGGED_USB);
        b.update(sample.putExtra(BatteryManager.EXTRA_STATUS,BatteryManager.BATTERY_STATUS_CHARGING));
        assertNotNull(b.getCompoundDrawablesRelative()[0]);
        assertTrue(b.getText().toString().contains("77 %"));
        b.update(sample.putExtra(BatteryManager.EXTRA_STATUS,BatteryManager.BATTERY_STATUS_NOT_CHARGING));
        assertEquals("77 %",b.getText().toString());
        assertNull(b.getCompoundDrawablesRelative()[0]);
        b.update(sample.putExtra(BatteryManager.EXTRA_STATUS,BatteryManager.BATTERY_STATUS_FULL)
            .putExtra(BatteryManager.EXTRA_LEVEL,100));
        assertEquals("100 %",b.getText().toString());
        assertNotNull(b.getCompoundDrawablesRelative()[0]);
    }
    @Test public void realFuelOrExplicitMissing(){
        long now=SystemClock.elapsedRealtime();
        Set<Integer> supported=Collections.singleton(13);
        assertTrue(ObdClient.pollPid(47,supported,false));
        assertFalse(ObdClient.pollPid(47,supported,true));
        assertTrue(ObdClient.pollPid(47,Collections.singleton(47),true));
        assertFalse(ObdClient.pollPid(48,supported,false));
        assertTrue(Double.isNaN(ObdCodec.decode("NO DATA",47)));
        assertEquals("50 %",ObdClient.tankLabel(new ObdClient.Snapshot(Map.of(47,ObdCodec.decode("41 2F 80",47)),Map.of(47,now))));
        assertEquals("0 %",ObdClient.tankLabel(new ObdClient.Snapshot(Map.of(47,0d),Map.of(47,now))));
        assertEquals("Kein Messwert",ObdClient.tankLabel(new ObdClient.Snapshot(Map.of(47,90d),Map.of(47,now-16000))));
    }
    @Test public void speedSmoothsWithoutOvershootOrFalseStop(){
        DisplaySpeed f=new DisplaySpeed();
        assertEquals(40,f.update(40,0,true),0);
        double x=f.update(46,100,true);
        assertTrue(x>40 && x<46);
        assertEquals(x,f.update(46,100,true),.001);
        for(int i=2;i<=7;i++){
            double next=f.update(46,100*i,true);
            assertTrue(next>=x && next<=46);
            x=next;
        }
        assertEquals(46,x,.01);
        assertEquals(0,f.update(0,800,true),0);
        assertEquals(4,f.update(4,900,true),0);
        assertEquals(8,f.update(8,1000,false),0);
        assertTrue(Double.isNaN(f.update(Double.NaN,1100,true)));
    }
    @Test public void dialFallsBackToGpsAndKeepsBothValuesIndependent(){
        long now=SystemClock.elapsedRealtime();
        SpeedDial dial=new SpeedDial(RuntimeEnvironment.getApplication());
        try{
            DriveService.latest=new TripEngine.Fix(now,now,47,15,51,3);
            ObdClient.latest=new ObdClient.Snapshot(Map.of(13,49d),Map.of(13,now));
            dial.refreshSpeed();
            assertEquals("49 km/h",dial.getContentDescription().toString());
            dial.dual=true;
            dial.refreshSpeed();
            assertTrue(dial.getContentDescription().toString().contains("GPS 51 km/h, OBD 49 km/h"));
            ObdClient.latest=new ObdClient.Snapshot(Map.of(13,49d),Map.of(13,now-3001));
            dial.refreshSpeed();
            assertTrue(dial.getContentDescription().toString().contains("GPS 51 km/h, OBD –"));
        }finally{DriveService.latest=null;ObdClient.latest=null;}
    }
    @Test public void sensorBridgeRejectsSpikesAndExpires(){
        MountCompass.Turn t=new MountCompass.Turn();
        assertEquals(90,t.update(90,90,90,0),0);
        assertEquals(90,t.update(90,270,90,50),0);
        t.reset();
        double old=0;
        for(int i=0;i<=40;i++)old=t.update(old,i*2,0,i*50);
        assertTrue(old>70);
        assertEquals(0,t.update(old,80,0,5000),0);
    }
}
