package at.mlautner.morlidrive;

import org.junit.*;
import org.junit.rules.TemporaryFolder;
import org.mapsforge.map.reader.MapFile;
import org.mapsforge.map.datastore.MapReadResult;
import org.mapsforge.core.model.*;
import org.mapsforge.core.util.MercatorProjection;
import java.io.*;

public class RegionalMapTest {
    @Rule public TemporaryFolder temp=new TemporaryFolder();

    @Test public void rejectsUnknownFormat() throws Exception {
        Assert.assertThrows(IOException.class,()->RegionalMap.extract(
                (offset,n)->new byte[n],temp.newFile(),"Wien"));
    }

    @Test public void compareStatesWithCountry() throws Exception {
        String path=System.getenv("MORLI_TEST_AUSTRIA");
        Assume.assumeTrue(path!=null);
        File file=new File(path);
        MapFile country=new MapFile(file);
        File part=temp.newFile();
        try(RandomAccessFile r=new RandomAccessFile(file,"r")){
            for(String state:RegionalMap.STATES.keySet()){
                RegionalMap.extract((offset,len)->{
                    r.seek(offset);
                    byte[] data=new byte[len];
                    r.readFully(data);
                    return data;
                },part,state);
                Assert.assertTrue(part.length()<file.length());
                MapFile subset=new MapFile(part);
                try {
                    LatLong p=subset.boundingBox().getCenterPoint();
                    for(byte z:new byte[]{5,10,16,18}){
                        Tile t=new Tile(MercatorProjection.longitudeToTileX(p.longitude,z),
                                MercatorProjection.latitudeToTileY(p.latitude,z),z,256);
                        MapReadResult a=country.readMapData(t),b=subset.readMapData(t);
                        Assert.assertEquals(state,a.ways,b.ways);
                        Assert.assertEquals(state,a.pois,b.pois);
                    }
                }finally{subset.close();}
            }
        }finally{country.close();}
    }
}
