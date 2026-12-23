package at.mlautner.morlidrive;

import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.mapsforge.core.model.LatLong;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class Drive981Test {
    @Test public void searchWithoutPoiName()throws Exception{
        String rows="Neudorfberg\t35\t1234\tOrt\t47001000\t15002000\n"+
                "Neudorf\t135\t1234\tOrt\t47001000\t15002000\n"+
                "Neudorf\t35\t9876\tOrt\t47000000\t15000000\n";
        Map<String,LatLong> hits=new LinkedHashMap<>();
        AddressIndex.scan(new BufferedReader(new StringReader(rows)),"neudorf","35",hits);
        assertEquals(2,hits.size());
        assertEquals("Neudorf 35 · 9876 Ort",hits.keySet().iterator().next());
        assertEquals("kaerntner strasse",AddressIndex.fold("Kärntner Straße"));
    }
    @Test public void packagedAddresses()throws Exception{
        MapPacks packs=new MapPacks(RuntimeEnvironment.getApplication());
        String query=System.getenv("MORLI_LOCAL_QUERY");
        if(query==null)query="Hauptstraße 1";
        Map<String,LatLong> hits=packs.search(query);
        assertFalse(hits.isEmpty());
        assertTrue(AddressIndex.fold(hits.keySet().iterator().next()).startsWith(AddressIndex.fold(query)));
        System.out.println("Address matches "+hits.size());
    }
    @Test public void sharedSegmentDoesNotStartRoute(){
        assertEquals(-2,RouteChoice.choose(1,1));
        assertEquals(-1,RouteChoice.choose(42,78));
        assertEquals(0,RouteChoice.choose(2,20));
        assertEquals(1,RouteChoice.choose(21,3));
        List<LatLong> line=Arrays.asList(new LatLong(47,15),new LatLong(47.002,15));
        assertEquals(0,RouteChoice.distance(line,new LatLong(47.001,15)),.1);
        assertTrue(RouteChoice.distance(line,new LatLong(47.001,15.01))>500);
    }
    @Test public void twoOfflineAlternatives()throws Exception{
        String root=System.getenv("MORLI_TEST_ROUTER");Assume.assumeNotNull(root);
        File f=new File(root);
        LocalRoute a=LocalRoute.route(f,47.135,15.389,46.998,15.444,false);
        LocalRoute b=LocalRoute.route(f,47.135,15.389,46.998,15.444,true);
        assertTrue(RouteChoice.same(a,a));
        assertFalse(RouteChoice.same(a,b));
        List<LatLong> one=new RouteOverlay.Trip(a,new LatLong(46.998,15.444)).points;
        List<LatLong> two=new RouteOverlay.Trip(b,new LatLong(46.998,15.444)).points;
        assertTrue(one.stream().anyMatch(p->RouteChoice.distance(two,p)>100));
        assertTrue(two.stream().anyMatch(p->RouteChoice.distance(one,p)>100));
    }
    @Test public void stableZoomAndTileBudget(){
        assertEquals(14,MapScene.stableZoom(14,94,-1));
        assertEquals(15,MapScene.stableZoom(14,89,-1));
        assertEquals(16,MapScene.stableZoom(14,95,250));
        assertEquals(18,MapScene.stableZoom(18,47,45));
        assertTrue(MapScene.cacheCapacity(1080,2250,512,512L<<20)>48);
        assertTrue(MapScene.cacheCapacity(2400,2800,512,512L<<20)<=103);
    }
    @Test public void movingSensorsReadOnly(){
        TripEngine.Fix previous=DriveService.latest;
        try{
            DriveService.latest=new TripEngine.Fix(android.os.SystemClock.elapsedRealtime(),1,47,15,50,5);
            assertFalse(VehicleDashboard.editable());
            DriveService.latest=null;
            assertFalse(VehicleDashboard.editable());
        }finally{DriveService.latest=previous;}
    }
}
