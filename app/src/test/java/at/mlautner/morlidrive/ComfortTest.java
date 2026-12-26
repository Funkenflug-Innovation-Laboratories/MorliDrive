package at.mlautner.morlidrive;

import android.os.SystemClock;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import java.io.*;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class ComfortTest {
    @Test public void parkingAndRestart(){
        Comfort.Idle i=new Comfort.Idle();
        assertFalse(i.update(0,true,900,0,0,false,true));
        assertFalse(i.update(1,true,0,0,0,true,true));
        assertFalse(i.update(95000,true,0,0,0,true,true));
        assertFalse(i.update(96000,true,0,0,0,false,true));
        assertTrue(i.update(186000,true,0,0,0,false,true));
        assertFalse(i.update(187000,true,800,0,0,false,true));
    }
    @Test public void unplugAndWake(){
        Comfort.Idle i=new Comfort.Idle();
        double none=Double.NaN;
        assertFalse(i.update(0,true,none,none,0,false,true));
        assertFalse(i.update(1,false,none,none,0,false,true));
        assertTrue(i.update(90001,false,none,none,0,false,true));
        assertFalse(i.update(90002,true,none,none,0,false,true));
        assertFalse(i.update(90003,false,none,none,none,false,true));
        assertFalse(i.update(190003,false,none,none,none,false,true));
    }
    @Test public void pixelSteps(){
        for(int n=0;n<100;n++){
            assertTrue(Math.abs(Comfort.shift(n))<=2);
            assertEquals(1,Math.abs(Comfort.shift(n+1)-Comfort.shift(n)));
        }
    }
    @Test public void tunnelHeading(){
        assertEquals(360.8,MountCompass.assisted(359,3),.01);
        assertEquals(123,MountCompass.assisted(123,300),0);
    }
    @Test public void sensorLabels(){
        long now=SystemClock.elapsedRealtime();
        assertEquals("",Comfort.warmth(null));
        assertTrue(Comfort.warmth(new ObdClient.Snapshot(Map.of(5,89d,92,42d),Map.of(5,now,92,now))).contains("Öl 42° · kalt"));
        assertTrue(Comfort.warmth(new ObdClient.Snapshot(Map.of(5,89d),Map.of(5,now-20000))).isEmpty());
    }
    @Test public void manualAndRealFuel(){
        try(Store db=new Store(RuntimeEnvironment.getApplication())){
            db.set(Cockpit97.key(db,"tank"),"50");
            db.set(Cockpit97.key(db,"consumption"),"5");
            assertTrue(Double.isNaN(new Cockpit97(db).estimate()));
            db.set(Cockpit97.key(db,"startPercent"),"80");
            db.set(Cockpit97.key(db,"startKm"),"0");
            db.getWritableDatabase().execSQL("INSERT INTO trips(started,ended,meters,vehicle_id) VALUES(1,2,100000,1)");
            Cockpit97 layout=new Cockpit97(db);
            assertEquals(70,layout.estimate(),.01);
            assertTrue(layout.fuel(null).contains("≈ 70"));
            assertTrue(layout.value(3,null).contains("700"));
            assertEquals("54 %",layout.fuel(new ObdClient.Snapshot(Map.of(47,54d),Map.of(47,SystemClock.elapsedRealtime()))));
            db.fuel(123,100,5,1,5,"",false,"");
            layout.recalc();assertEquals(80,layout.estimate(),.01);
            db.calibrate(300);
            db.fuel(124,250,10,1,10,"",true,"");
            layout.recalc();assertEquals(95,layout.estimate(),.01);
        }
    }
    @Test public void nasRecoversWithoutRepeatingAuthenticationFailures()throws Exception{
        NasJob.Report report=new NasJob.Report();
        report.stage="Schreiben";
        NasJob.send(report,()->{if(report.attempts==1)throw new IOException();},0);
        assertEquals(2,report.attempts);
        assertTrue(report.first.contains("Schreiben"));
        assertThrows(IOException.class,()->NasJob.send(report,()->{throw new IOException();},0));
        assertEquals(3,report.attempts);
        java.lang.reflect.Constructor<jcifs.smb.SmbAuthException> auth=
                jcifs.smb.SmbAuthException.class.getDeclaredConstructor(int.class);
        auth.setAccessible(true);
        assertThrows(jcifs.smb.SmbAuthException.class,()->NasJob.send(report,()->{
            throw auth.newInstance(jcifs.smb.NtStatus.NT_STATUS_LOGON_FAILURE);
        },0));
        assertEquals(1,report.attempts);
    }
    @Test public void nasVerification()throws Exception{
        assertTrue(NasJob.valid("192.168.1.1/share/folder"));
        assertFalse(NasJob.valid("10.0.0.1/share/../folder"));
        assertFalse(NasJob.valid("8.8.8.8/share"));
        byte[] data={1,2,3};
        NasJob.verify(data,new ByteArrayInputStream(data));
        for(byte[] invalid:new byte[][]{{1,2},{1,2,0},{1,2,3,4}}){
            assertThrows(IOException.class,()->NasJob.verify(data,new ByteArrayInputStream(invalid)));
        }
        jcifs.CIFSContext context=NasJob.client("test","test");
        assertTrue(context.getConfig().isSigningEnforced());
        context.close();
    }
}
