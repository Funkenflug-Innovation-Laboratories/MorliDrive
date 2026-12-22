package at.mlautner.morlidrive;

import java.util.Arrays;
import org.junit.Test;
import org.mapsforge.core.model.Tag;
import static org.junit.Assert.*;

public class GuidanceTest {
    @Test public void actualHeightOverridesLevels(){
        assertEquals(9,BuildingLayer.elevation(Arrays.asList(new Tag("building:levels","3"))),0.01);
        assertEquals(7,BuildingLayer.elevation(Arrays.asList(new Tag("building:levels","3"),new Tag("height","7 m"))),0.01);
        assertEquals(5.8,BuildingLayer.elevation(Arrays.asList(new Tag("height","?"))),0.01);
    }
    @Test public void colorsMatchTurnInstructions(){
        assertEquals(JunctionLayer.Kind.LEFT,JunctionLayer.Kind.of("Scharf links"));
        assertEquals(JunctionLayer.Kind.RIGHT,JunctionLayer.Kind.of("Rechts halten"));
        assertEquals(JunctionLayer.Kind.ROUND,JunctionLayer.Kind.of("Kreisverkehr · Ausfahrt 2"));
        assertNotEquals(JunctionLayer.Kind.LEFT.color,JunctionLayer.Kind.RIGHT.color);
    }
}
