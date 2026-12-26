package at.mlautner.morlidrive;

import java.io.File;
import java.util.*;
import org.junit.*;
import static org.junit.Assert.*;

/** Uses only local BRouter segments and the installed car profile. */
public class BorderRouteTest {
    private static File network(){
        String path=System.getenv("MORLI_TEST_ROUTER");
        Assume.assumeNotNull(path);
        return new File(path);
    }
    private static void check(String name,LocalRoute r,int min,int max){
        double km=r.meters[r.lat.length-1]/1000;
        System.out.println(name+" km="+km+" points="+r.lat.length+" minutes="+r.seconds/60);
        assertTrue(name,km>min && km<max && r.seconds>0);
    }
    @Test public void grazMariborZagreb()throws Exception{
        LocalRoute r=LocalRoute.route(network(),47.0717,15.4312,45.806,15.978,false,
            Collections.singletonList(new double[]{46.557,15.646}),Collections.emptyList());
        check("Graz-Maribor-Zagreb",r,150,260);
        int i=r.viaIndices[0];
        assertTrue(i>0 && i<r.lat.length-1);
        assertTrue(LocalRoute.distance(46.557,15.646,r.lat[i],r.lon[i])<200);
    }
    @Test public void grazSalzburg()throws Exception{
        check("Graz-Salzburg",LocalRoute.route(network(),47.0717,15.4312,47.812,13.045),210,370);
    }
    @Test public void ljubljanaSplit()throws Exception{
        File dir=network();
        Assume.assumeTrue(new File(dir,"E15_N40.rd5").isFile() && new File(dir,"E10_N40.rd5").isFile());
        check("Ljubljana-Split",LocalRoute.route(dir,46.057,14.505,43.512,16.445),350,600);
    }
}
