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
}
