package at.mlautner.morlidrive;
import org.junit.Test;
import static org.junit.Assert.*;
import org.mapsforge.core.model.LatLong;
import java.util.*;

public class RouteDragTest {
    @Test public void insertAtGrabbedLegRatherThanClosestDrop(){
        int[] stops={2,4};
        assertEquals(0,RouteDrag.insertion(1,stops));
        assertEquals(0,RouteDrag.insertion(2,stops));
        assertEquals(1,RouteDrag.insertion(3,stops));
        assertEquals(2,RouteDrag.insertion(5,stops));
        assertEquals(0,RouteDrag.insertion(5,new int[0]));
    }
    @Test public void nearestRoadSegmentUsesInterior(){
        List<LatLong> line=Arrays.asList(new LatLong(47,15),new LatLong(47,15.1),
                new LatLong(47.01,15.1),new LatLong(47.01,15.05));
        assertEquals(1,RouteDrag.segment(line,new LatLong(47.001,15.05)));
        assertEquals(2,RouteDrag.segment(line,new LatLong(47.005,15.099)));
        assertEquals(3,RouteDrag.segment(line,new LatLong(47.009,15.06)));
    }
}
