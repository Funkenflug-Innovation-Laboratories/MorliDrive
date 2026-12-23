package at.mlautner.morlidrive;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.mapsforge.core.model.LatLong;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class Drive99Test {
    final Context app=RuntimeEnvironment.getApplication();
    @Test public void migrationsPreserveTrip(){
        try(Store db=new Store(app);SQLiteDatabase sql=SQLiteDatabase.create(null)){
            sql.execSQL("CREATE TABLE trips(id INTEGER PRIMARY KEY,vehicle_id INTEGER,started INTEGER,meters REAL)");
            sql.execSQL("INSERT INTO trips VALUES(1,1,1,123)");
            sql.execSQL("CREATE TABLE expenses(id INTEGER PRIMARY KEY)");
            sql.execSQL("CREATE TABLE fuel(id INTEGER PRIMARY KEY)");
            db.onUpgrade(sql,4,5);
            assertEquals(123,android.database.DatabaseUtils.longForQuery(sql,"SELECT meters FROM trips",null));
            sql.execSQL("INSERT INTO samples(point,rpm) VALUES(3,700)");
            assertEquals(700,android.database.DatabaseUtils.longForQuery(sql,"SELECT rpm FROM samples",null));
        }
    }
    private long record(Store db){
        List<TripEngine.Fix> pre=new ArrayList<>();
        for(int i=1;i<=8;i++){
            TripEngine.Fix f=new TripEngine.Fix(i*1000,i*1000,47+i*.0001,15,40,4);
            f.sensors=new double[]{800+i,75,13.7,2,Double.NaN,39};
            pre.add(f);
        }
        long id=db.startBuffered(pre,78);
        db.end(id,8000);return id;
    }
    @Test public void splitMergeKeepsSamplesAndOdometer(){
        try(Store db=new Store(app)){
            long first=record(db);
            long later=db.start(20000);db.end(later,21000);
            assertEquals(-1,Journey99.split(db,"2",""+first,4));
            long second=Journey99.split(db,"1",""+first,4);
            assertTrue(second>later);
            assertEquals(78,db.sum("SELECT sum(meters) FROM trips"),.0001);
            assertEquals(804,db.sum("SELECT rpm FROM samples s JOIN points p ON s.point=p.id WHERE p.trip=? ORDER BY p.time LIMIT 1",""+second),0);
            assertEquals(8,db.sum("SELECT count(*) FROM samples WHERE tank IS NULL"),0);
            assertEquals(8,db.pending().length());
            Garage.join(db,"1",""+first,""+second);
            assertEquals(78,db.sum("SELECT meters FROM trips WHERE id=?",""+first),.001);
            assertEquals(8,db.sum("SELECT count(*) FROM points WHERE trip=?",""+first),0);
        }
    }
    @Test public void serviceReceiptIsUniqueAndVehicleScoped()throws Exception{
        try(Store db=new Store(app)){
            db.set("paperless_url","https://example.invalid");
            assertTrue(new FuelTags(db).select(42,"Testauto"));
            JSONObject doc=new JSONObject().put("id",123).put("tags",new JSONArray().put(42));
            assertFalse(PaperJob.enabled(db));
            assertFalse(PaperJob.book(db,"2",doc,1250,100));
            assertTrue(PaperJob.book(db,"1",doc,1250,100));
            assertFalse(PaperJob.book(db,"1",doc,1250,100));
            assertFalse(db.fuel(100,30,20,2,40,"Test",true,"123"));
            assertEquals(1250,db.sum("SELECT sum(cents) FROM expenses"),0);
            db.getWritableDatabase().delete("expenses",null,null);
            assertFalse(db.hasReceipt("123"));
        }
    }
    @Test public void vinOnlyWhenPairedAndParked(){
        String vin="ABCD1234567890123";
        StringBuilder payload=new StringBuilder("014\r0: 49 02 01 ");
        for(char c:vin.toCharArray())payload.append(Integer.toHexString(c));
        assertEquals(vin,Telemetry.vin(payload.toString()));
        assertEquals("",Telemetry.vin("490201FFFF"));
        assertEquals("",Telemetry.vin("NO DATA"));
        try(Store db=new Store(app)){
            String hash=Telemetry.fingerprint(vin);
            assertFalse(hash.isEmpty());assertFalse(hash.contains(vin));
            long id=db.addVehicle("Auto","Test");
            db.selectVehicle(id);db.setObdMac("Adapter");db.selectVehicle(1);
            db.set("vin_"+hash,""+id);
            assertFalse(Telemetry.recognize(db,hash,"Adapter"));
            db.set("vin_auto","1");
            assertFalse(Telemetry.recognize(db,hash,"Fremd"));
            long trip=db.start(100);
            assertFalse(Telemetry.recognize(db,hash,"Adapter"));
            db.end(trip,200);
            assertTrue(Telemetry.recognize(db,hash,"Adapter"));
            assertEquals(id,db.activeVehicle());
        }
    }
    @Test public void snapshotNeverUsesFutureOrStaleValues(){
        Map<Integer,Double> values=new HashMap<>();
        Map<Integer,Long> times=new HashMap<>();
        for(int p:Telemetry.PIDS){values.put(p,55d);times.put(p,10000L);}
        times.put(12,11000L);times.put(66,4000L);
        double[] s=Telemetry.sample(new ObdClient.Snapshot(values,times),10000L);
        assertTrue(Double.isNaN(s[0]));assertTrue(Double.isNaN(s[2]));
        assertEquals(55,s[1],0);
        assertEquals("5,0 l/100 km",Telemetry.instant(4,80));
        assertEquals("4,0 l/h",Telemetry.instant(4,0));
    }
    @Test public void backupPreservesSensorSamplesAndLinks()throws Exception{
        try(Store db=new Store(app)){
            record(db);
            db.fuel(10,100,20,1,20,"",true,"");
            db.getWritableDatabase().execSQL("INSERT INTO fuel_trip VALUES(1,1)");
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            char[] password="test-passphrase-only".toCharArray();
            Backup97.save(db,data,password);
            db.getWritableDatabase().delete("samples",null,null);
            Backup97.restore(db,new ByteArrayInputStream(data.toByteArray()),password);
            assertEquals(8,db.sum("SELECT count(*) FROM samples"),0);
            assertEquals(1,db.sum("SELECT trip FROM fuel_trip"),0);
        }
    }
    @Test public void typoSearchAndProximity()throws Exception{
        assertTrue(AddressIndex.similar("haptstrasse","hauptstrasse"));
        assertTrue(AddressIndex.similar("huaptstrasse","hauptstrasse"));
        assertFalse(AddressIndex.similar("zwei","drei"));
        String data="Hauptstraße\t4\t1234\tOrt\t48000000\t16000000\nHauptstraße\t4\t1235\tOrt\t47000000\t15000000\n";
        Map<String,LatLong> hits=new LinkedHashMap<>();
        try{
            DriveService.latest=new TripEngine.Fix(0,0,47,15,0,1);
            AddressIndex.scan(new BufferedReader(new StringReader(data)),"huaptstrasse","4",hits);
            assertEquals(2,hits.size());
            assertEquals(47,hits.values().iterator().next().latitude,0);
        }finally{DriveService.latest=null;}
    }
    @Test public void snapAndDestinationSide()throws Exception{
        String path=System.getenv("MORLI_TEST_ROUTER");Assume.assumeNotNull(path);
        LocalRoute r=LocalRoute.route(new File(path),47.0717,15.4312,47.0463,15.4507);
        RouteMotion m=new RouteMotion(r,40,35,1000);
        Guidance g=new Guidance(r,m.fix,m.segment);
        assertNotNull(Route99.snap(r,g,m.fix,m.heading));
        assertNull(Route99.snap(r,g,m.fix,m.heading+180));
        int end=r.lat.length-1;
        r.lat[end-1]=47;r.lat[end]=47.001;r.lon[end-1]=r.lon[end]=15;
        r.meters[end]=r.meters[end-1]+111;
        assertTrue(Route99.side(r,new LatLong(47.001,15.0002)).contains("rechts"));
        assertEquals("",Route99.side(r,new LatLong(47.001,15)));
    }
}
