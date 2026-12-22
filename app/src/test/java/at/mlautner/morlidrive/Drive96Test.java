package at.mlautner.morlidrive;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.json.*;
import org.mapsforge.core.model.LatLong;
import android.content.Context;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class Drive96Test {
    private final Context app=RuntimeEnvironment.getApplication();

    @Test public void speechZoomAndArc(){
        assertEquals(0,NavTools.stage(600,70,false));
        assertEquals(1,NavTools.stage(320,70,false));
        assertEquals(2,NavTools.stage(36,50,false));
        assertEquals(3,NavTools.stage(0,0,true));
        assertEquals(17,MapScene.autoLevel(80,90));
        assertEquals(14,MapScene.autoLevel(115,700));
        assertEquals(16,MapScene.autoLevel(35,-1));
        assertEquals(6,MapScene.arc(357,3),.01);
        assertEquals(-6,MapScene.arc(3,357),.01);
    }

    @Test public void restoreAndClearDestination(){
        LatLong p=new LatLong(47.07,15.43);
        assertNull(NavTools.saved(app));
        NavTools.remember(app,p,true);
        assertEquals(p,NavTools.saved(app));
        assertTrue(NavTools.prefs(app).getBoolean("short",false));
        NavTools.clear(app);
        assertNull(NavTools.saved(app));
    }

    @Test public void partialRefillsBetweenFullTanksCount()throws Exception{
        JSONArray rows=new JSONArray();
        for(int[] row:new int[][]{{1000,1,44,80},{0,0,10,15},{1500,1,20,30},{1800,0,17,28}})
            rows.put(new JSONObject().put("odo",row[0]).put("full",row[1]).put("liters",row[2]).put("total",row[3]));
        Logbook.Rate r=new Logbook.Rate(rows);
        assertEquals(500,r.km,0);
        assertEquals(30,r.litres,0);
        assertEquals(45,r.euros,0);
        assertTrue(r.estimate(50).contains("4,50 €"));
        assertTrue(new Logbook.Rate(new JSONArray()).estimate(50).contains("Volltankungen"));
    }

    @Test public void existingTripsSurviveUpgrade(){
        android.database.sqlite.SQLiteDatabase db=android.database.sqlite.SQLiteDatabase.create(null);
        try(Store helper=new Store(app)){
            db.execSQL("CREATE TABLE trips(id INTEGER PRIMARY KEY,meters REAL)");
            db.execSQL("CREATE TABLE points(id INTEGER PRIMARY KEY,trip INTEGER,time INTEGER,synced INTEGER)");
            db.execSQL("INSERT INTO trips VALUES(1,2000)");
            helper.onUpgrade(db,2,3);
            assertEquals(1,android.database.DatabaseUtils.longForQuery(db,"SELECT COUNT(*) FROM trips WHERE meters=2000 AND purpose=''",null));
        }finally{db.close();}
    }

    @Test public void queuedDataMustBeConfirmedAndOptInBoundToServer()throws Exception{
        try(Store db=new Store(app)){
            long trip=db.start(1);
            db.point(trip,new TripEngine.Fix(1,1,47,15,12,4),0);
            db.end(trip,2);
            db.set("dawarich_url","https://one.example");
            assertFalse(SyncJob.enabled(db));
            db.set("auto_sync_server","https://one.example");
            assertTrue(SyncJob.enabled(db));
            db.set("dawarich_url","https://two.example");
            assertFalse(SyncJob.enabled(db));
            assertEquals(1,db.pending().length());
            JSONObject point=db.pending().getJSONObject(0);
            assertThrows(java.io.IOException.class,()->SyncJob.deliver(db,point,p->{throw new java.io.IOException("offline");}));
            assertEquals(1,db.pending().length());
            SyncJob.deliver(db,point,p->assertEquals(point,p));
            assertEquals(0,db.pending().length());
        }
    }

    @Test public void disconnectedValuesAndBackoff(){
        assertEquals("",NavTools.metrics(app,null,null));
        NavTools.prefs(app).edit().putBoolean("obdSpeed",true).putBoolean("voltage",true).apply();
        assertTrue(NavTools.metrics(app,null,null).contains("OBD –"));
        assertEquals(2,ObdClient.retrySeconds(0));
        assertEquals(16,ObdClient.retrySeconds(50));
    }

    @Test public void simulatedTripWithLocalRoute()throws Exception{
        String path=System.getenv("MORLI_TEST_ROUTER");
        Assume.assumeTrue(path!=null);
        LocalRoute route=LocalRoute.route(new java.io.File(path),47.0717,15.4312,47.0463,15.4507,false);
        int last=route.lat.length-1,early=0,near=0;
        for(int i=0;i<=last;i++){
            TripEngine.Fix f=new TripEngine.Fix(i*1000,i*1000,route.lat[i],route.lon[i],35,5);
            Guidance g=Guidance.at(route,f);
            assertTrue(g.gap<1);
            if(NavTools.stage(g.meters,35,g.arrived)==1)early++;
            if(NavTools.stage(g.meters,35,g.arrived)==2)near++;
            if(i==last)assertTrue(g.arrived);
        }
        assertTrue(early>0 && near>0);
    }

    @Test public void offlineStreetNames(){
        String path=System.getenv("MORLI_TEST_AUSTRIA");
        Assume.assumeTrue(path!=null);
        org.mapsforge.map.reader.MapFile map=new org.mapsforge.map.reader.MapFile(new java.io.File(path));
        try{
            RoadNames names=new RoadNames(map);
            int found=0;
            for(int i=0;i<30;i++){
                LatLong p=new LatLong(47.07+i*.0001,15.43);
                if(!names.find(p).isEmpty())found++;
            }
            assertTrue(found>0);
        }finally{map.close();}
    }
}
