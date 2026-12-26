package at.mlautner.morlidrive;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.json.*;
import org.mapsforge.core.model.LatLong;
import android.content.Context;
import static org.junit.Assert.*;
import java.util.*;
import java.util.zip.*;
import java.io.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class Drive97Test {
    final Context app=RuntimeEnvironment.getApplication();
    @Test public void actualRouteWithStopsAndBlock()throws Exception{
        String path=System.getenv("MORLI_TEST_ROUTER");Assume.assumeTrue(path!=null);
        File f=new File(path);
        LocalRoute r=LocalRoute.route(f,47.0717,15.4312,47.0463,15.4507,false);
        int n=r.lat.length;
        int idx=n/2;
        double[] block={r.lat[idx],r.lon[idx]};
        List<double[]> via=Arrays.asList(new double[]{r.lat[n/5],r.lon[n/5]},new double[]{r.lat[4*n/5],r.lon[4*n/5]});
        LocalRoute alt=LocalRoute.route(f,47.0717,15.4312,47.0463,15.4507,false,via,Collections.singletonList(block));
        double gap=Double.MAX_VALUE;
        for(int i=1;i<alt.lat.length;i++)gap=Math.min(gap,RoadNames.distance(new LatLong(block[0],block[1]),new LatLong(alt.lat[i-1],alt.lon[i-1]),new LatLong(alt.lat[i],alt.lon[i])));
        assertTrue("gap "+gap,gap>=78);
        assertTrue(alt.viaIndices[0]<alt.viaIndices[1]);
        for(int i=0;i<2;i++){
            int j=alt.viaIndices[i];
            assertTrue(LocalRoute.distance(alt.lat[j],alt.lon[j],via.get(i)[0],via.get(i)[1])<40);
            assertTrue(alt.visit(alt.lat[j],alt.lon[j]));
        }
        assertTrue(alt.remaining().isEmpty());
        System.out.println("Graz original "+r.meters[n-1]+" alternative "+alt.meters[alt.lat.length-1]+" clearance "+gap);
    }
    @Test public void laneHintsOnlyWhenKnown(){
        assertEquals("←  │  ↑→",RoadNames.arrows("left|through;right"));
        assertEquals("",RoadNames.arrows("none|through"));
        assertEquals("",RoadNames.arrows(null));
    }
    @Test public void readOnlyCodeFormats(){
        assertTrue(Faults.decode("43 02 03 01 04 20").contains("P0301"));
        assertTrue(Faults.decode("43 02 03 01 04 20").contains("P0420"));
        assertTrue(Faults.decode("43000000000000").startsWith("Keine gespeicherten"));
        assertTrue(Faults.decode("NO DATA").startsWith("Keine eindeutige"));
        assertTrue(Faults.decode("00A\r0:430403010302\r1:03030304").contains("P0304"));
    }
    @Test public void exactRouteRoundTrip()throws Exception{
        try(Store db=new Store(app)){
            long id=db.start(1000);
            double lat=48.20123456789012, lon=16.30567891234567, meters=1439.9480822885093;
            TripEngine.Fix fix=new TripEngine.Fix(1,1000,lat,lon,43.20000171661377,4);
            fix.sensors=new double[]{1812.25,85,14.234567890123};
            db.point(id,fix,meters);db.end(id,1200);
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            char[] pw="test-only-secret".toCharArray();
            Backup97.save(db,data,pw);
            db.getWritableDatabase().execSQL("UPDATE points SET lat=0,lon=0");
            Backup97.restore(db,new ByteArrayInputStream(data.toByteArray()),pw);
            try(android.database.Cursor row=db.getReadableDatabase().rawQuery(
                    "SELECT lat,lon,kmh,meters,volts FROM points JOIN trips ON trip=trips.id JOIN samples ON point=points.id",null)){
                assertTrue(row.moveToFirst());
                double[] expected={lat,lon,fix.kmh,meters,fix.sensors[2]};
                for(int i=0;i<expected.length;i++)assertEquals(expected[i],row.getDouble(i),0);
            }
        }
    }
    @Test public void backupRoundtripAndRollback()throws Exception{
        try(Store db=new Store(app)){
            db.start(10);db.end(1,11);
            db.set("tracker_device","local-only");
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            char[] pw="test-only-secret".toCharArray();
            Backup97.save(db,data,pw);
            db.start(20);db.end(2,30);
            byte[] broken=data.toByteArray();broken[broken.length-1]^=1;
            assertThrows(Exception.class,()->Backup97.restore(db,new ByteArrayInputStream(broken),pw));
            assertEquals(2,db.sum("SELECT count(*) FROM trips"),0);
            db.set("tracker_device","unchanged");
            Backup97.restore(db,new ByteArrayInputStream(data.toByteArray()),pw);
            assertEquals(1,db.sum("SELECT count(*) FROM trips"),0);
            assertEquals("unchanged",db.get("tracker_device",""));
        }
    }
    @Test public void commuteAndMerge(){
        try(Store db=new Store(app)){
            Places p=new Places(app);p.save("Zuhause",new LatLong(47,15));p.save("Arbeit",new LatLong(47.1,15));
            db.set("commute_"+db.vehicleArg(),"1");
            for(int i=0;i<2;i++){
                long id=db.start(i*100+10);
                db.point(id,new TripEngine.Fix(1,i*100+11,47,15,12,4),0);
                db.point(id,new TripEngine.Fix(2,i*100+12,47.1,15,12,4),11000);
                db.end(id,i*100+13);Garage.commute(app,db,id);
            }
            assertEquals(2,db.sum("SELECT count(*) FROM trips WHERE purpose='Arbeitsweg'"),0);
            Garage.join(db,db.vehicleArg(),"1","2");
            assertEquals(1,db.sum("SELECT count(*) FROM trips"),0);
            assertEquals(22000,db.sum("SELECT meters FROM trips"),0);
            assertEquals(4,db.sum("SELECT count(*) FROM points WHERE trip=1"),0);
        }
    }
    @Test public void excelEscapesNotes()throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        Archive97.excel(bytes,new JSONArray().put(new JSONObject().put("meters",1250).put("note","=A1 & <x>")));
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(bytes.toByteArray()))){
            int count=0;ZipEntry entry;
            while((entry=zip.getNextEntry())!=null){
                ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[2048];int n;
                while((n=zip.read(buffer))>0)out.write(buffer,0,n);
                javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(out.toByteArray()));
                if(entry.getName().endsWith("sheet1.xml"))assertTrue(out.toString("UTF-8").contains("=A1 &amp; &lt;x&gt;"));
                count++;
            }
            assertEquals(5,count);
        }
    }
    @Test public void profilesAndReminders()throws Exception{
        try(Store db=new Store(app)){
            db.set(Cockpit97.key(db,"theme"),"2");
            assertEquals(DriveUi.AMBER,new Cockpit97(db).accent);
            db.selectVehicle(db.addVehicle("Test","TT123"));
            assertEquals(DriveUi.BLUE,new Cockpit97(db).accent);
            assertTrue(Garage.due(new JSONObject().put("km",15000),15001,0));
            assertFalse(Garage.due(new JSONObject().put("due",1000),0,100));
        }
    }

    @Test public void searchAustriaPoiAndRestorePlan()throws Exception{
        String router=System.getenv("MORLI_TEST_ROUTER"),poi=System.getenv("MORLI_TEST_POI");
        Assume.assumeTrue(router!=null && poi!=null);
        LocalRoute r=LocalRoute.route(new File(router),47.0717,15.4312,47.0463,15.4507,false);
        File[] files={new File(poi)};
        TripEngine.Fix fix=new TripEngine.Fix(90,90,r.lat[0],r.lon[0],0,4);
        for(boolean fuel:new boolean[]{true,false}){
            Map<String,LatLong> places=Itinerary.nearbyFiles(files,r,fix,fuel);
            System.out.println("POI "+fuel+" "+places.size());
            assertFalse(places.isEmpty());
        }
        Itinerary plan=new Itinerary();
        plan.via.add(new double[]{47,15});
        plan.avoid.add(new double[]{48,15});
        plan.save(app);
        assertEquals(47,new Itinerary(app).via.get(0)[0],0);
        assertEquals(1,new Itinerary(app).avoid.size());
        NavTools.clear(app);
        assertTrue(new Itinerary(app).avoid.isEmpty());
    }

    @Test public void upgradeFromLabSix(){
        android.database.sqlite.SQLiteDatabase db=android.database.sqlite.SQLiteDatabase.create(null);
        try(Store helper=new Store(app)){
            db.execSQL("CREATE TABLE trips(id INTEGER PRIMARY KEY,meters REAL)");
            db.execSQL("INSERT INTO trips VALUES(1,4500)");
            helper.onUpgrade(db,3,4);
            assertEquals(1,android.database.DatabaseUtils.longForQuery(db,"SELECT COUNT(*) FROM trips WHERE meters=4500 AND note=''",null));
            assertEquals(0,android.database.DatabaseUtils.longForQuery(db,"SELECT COUNT(*) FROM reminders",null));
        }finally{db.close();}
    }
}
