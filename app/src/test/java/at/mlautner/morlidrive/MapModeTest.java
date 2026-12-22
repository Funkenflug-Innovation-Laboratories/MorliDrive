package at.mlautner.morlidrive;

import org.junit.Test;
import static org.junit.Assert.*;

public class MapModeTest {
    private TripEngine.Fix point(long time,double lon,double speed) {
        return new TripEngine.Fix(time,time,47,lon,speed,4);
    }

    @Test public void stableWhenParked() {
        assertEquals(130,MapMode.bearing(null,point(1,15,0),30,130),0);
        assertTrue(Double.isNaN(MapMode.bearing(null,point(1,15,2),30,Double.NaN)));
    }

    @Test public void crossesNorthOnShortestArc() {
        double heading=MapMode.bearing(null,point(1,15,32),3,357);
        assertTrue(heading<4 || heading>357);
    }

    @Test public void fallsBackToReliableDisplacement() {
        assertEquals(90,MapMode.bearing(point(1,15,36),point(1001,15.00015,36),Double.NaN,Double.NaN),.1);
        assertEquals(78,MapMode.bearing(point(1,15,36),point(1001,15.00001,36),Double.NaN,78),0);
    }

    @Test public void hysteresis() {
        assertTrue(MapMode.desired(false,20));
        assertTrue(MapMode.desired(true,60));
        assertFalse(MapMode.desired(false,60));
        assertFalse(MapMode.desired(true,110));
    }

    @Test public void slowMovementBuildsCourseWithoutBearing(){
        MapMode.Course c=new MapMode.Course();
        assertTrue(Double.isNaN(c.update(point(0,15,8),Double.NaN,Double.NaN)));
        assertTrue(Double.isNaN(c.update(point(1000,15.00003,8),Double.NaN,Double.NaN)));
        assertTrue(Double.isNaN(c.update(point(2000,15.00006,8),Double.NaN,Double.NaN)));
        assertEquals(90,c.update(point(3000,15.00009,8),Double.NaN,Double.NaN),.1);
        assertEquals(90,c.update(point(4000,14,8),Double.NaN,90),0);
        assertEquals(90,c.update(point(5000,14,0),180,90),0);
    }

    @Test public void noRotationWithoutTrackingOrCourse(){
        assertEquals(0,MapMode.course(false,155),0);
        assertEquals(0,MapMode.course(true,Double.NaN),0);
        assertEquals(215,MapMode.course(true,215),0);
    }
}
