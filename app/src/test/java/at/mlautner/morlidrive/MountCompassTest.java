package at.mlautner.morlidrive;

import org.junit.Test;
import static org.junit.Assert.*;

public class MountCompassTest {
    private static final float[] FLAT={1,0,0,0,1,0,0,0,1};
    private static final float[] VERTICAL={1,0,0,0,0,-1,0,1,0};
    private static final float[] LANDSCAPE={0,-1,0,0,0,-1,1,0,0};
    private static float[] turn(float[] r,double degrees){
        double c=Math.cos(Math.toRadians(degrees)),s=Math.sin(Math.toRadians(degrees));
        float[] out=r.clone();
        for(int i=0;i<3;i++){
            out[i]=(float)(c*r[i]+s*r[3+i]);
            out[i+3]=(float)(-s*r[i]+c*r[3+i]);
        }
        return out;
    }
    private TripEngine.Fix fix(int t,double speed){
        return new TripEngine.Fix(t*1000,t*1000,0,t*8/111194.9266,speed,4);
    }
    @Test public void mountIndependentOfScreenAngle(){
        for(float[] m:new float[][]{FLAT,VERTICAL,LANDSCAPE,turn(VERTICAL,38)}){
            float[] axis=MountCompass.forward(m,350);
            assertEquals(350,MountCompass.azimuth(m,axis),.001);
            assertEquals(10,MountCompass.azimuth(turn(m,20),axis),.001);
            assertEquals(260,MountCompass.azimuth(turn(m,-90),axis),.001);
        }
    }
    @Test public void needsStraightTravel(){
        MountCompass.Calibration c=new MountCompass.Calibration();
        for(int i=0;i<6;i++)assertFalse(c.accept(fix(i,3),90,VERTICAL));
        for(int i=6;i<10;i++)assertFalse(c.accept(fix(i,28),90,VERTICAL));
        assertTrue(c.accept(fix(10,28),90,VERTICAL));
        assertFalse(c.accept(fix(11,28),92,turn(VERTICAL,15)));
        assertFalse(c.accept(fix(12,28),160,VERTICAL));
        assertFalse(c.accept(fix(20,28),90,VERTICAL));
    }
    @Test public void disagreesWithGpsOrPhoneTipped(){
        assertTrue(Double.isNaN(MountCompass.azimuth(FLAT,MountCompass.forward(VERTICAL,0))));
        assertEquals(90,MountCompass.blend(90,270,90),0);
        assertEquals(90,MountCompass.blend(90,Double.NaN,90),0);
        assertEquals(359.76,MountCompass.blend(359,1,359),.001);
    }
    @Test public void continuousTurnWithOneGpsSamplePerSecond(){
        double angle=350;
        float[] axis=MountCompass.forward(VERTICAL,350);
        for(int tick=1;tick<=80;tick++){
            double measured=MountCompass.azimuth(turn(VERTICAL,tick*1.5),axis);
            double gps=(350+30*(tick/20))%360;
            double next=MountCompass.blend(angle,measured,gps);
            assertTrue(MapMode.delta(angle,next)>0 && MapMode.delta(angle,next)<2);
            angle=next;
        }
        assertEquals(110,angle,3);
    }
}
