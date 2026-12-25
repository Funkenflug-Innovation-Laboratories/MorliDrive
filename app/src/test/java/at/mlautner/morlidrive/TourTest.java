package at.mlautner.morlidrive;

import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class TourTest {
    @Test public void resumeAfterUpdateWithoutInventingDistance(){
        try(Store db=new Store(RuntimeEnvironment.getApplication())){
            long id=db.startBuffered(Collections.singletonList(new TripEngine.Fix(1000,1000,47,15,45,5)),1234);
            TripEngine e=new TripEngine();
            assertEquals(id,db.resumeRecent(e,12000,12000));
            assertTrue(e.active);
            e.accept(new TripEngine.Fix(13000,13000,47.02,15,45,5));
            assertEquals(1234,e.distanceM,0);
            assertEquals(-1,db.resumeRecent(new TripEngine(),120000,120000));
            assertEquals(0,db.sum("SELECT COUNT(*) FROM trips WHERE ended IS NULL"),0);
        }
    }
    @Test public void neverResumeAnotherVehicle(){
        try(Store db=new Store(RuntimeEnvironment.getApplication())){
            db.startBuffered(Collections.singletonList(new TripEngine.Fix(1000,1000,47,15,45,5)),1234);
            db.selectVehicle(db.addVehicle("Zwei","TEST"));
            assertEquals(-1,db.resumeRecent(new TripEngine(),12000,12000));
        }
    }
    @Test public void interruptedZoomRecoversWithoutMovingMap(){
        org.mapsforge.map.model.MapViewPosition pos=new org.mapsforge.map.model.MapViewPosition(new org.mapsforge.map.model.DisplayModel());
        try{
            MapScene.ZoomGuard guard=new MapScene.ZoomGuard();
            pos.setZoomLevel((byte)15,false);
            pos.setCenter(new org.mapsforge.core.model.LatLong(47,15));
            pos.setScaleFactor(65536);
            assertTrue(pos.animationInProgress());
            assertFalse(guard.check(pos,true,0));
            assertFalse(guard.check(pos,true,2000));
            assertFalse(guard.check(pos,false,2500));
            assertFalse(guard.check(pos,false,3000));
            assertTrue(guard.check(pos,false,3500));
            assertFalse(pos.animationInProgress());
            assertEquals(15,pos.getZoomLevel());
            assertEquals(47,pos.getCenter().latitude,0);
            assertFalse(guard.check(pos,false,5500));
        }finally{pos.destroy();}
    }
    @Test public void biggerMapBuffer(){
        assertTrue(MapScene.cacheCapacity(1080,2250,512,512L<<20)>64);
        assertTrue(MapScene.cacheCapacity(1080,2400,672,256L<<20)>48);
        assertEquals(2,MapScene.arc(359,1),.01);
        assertEquals(-2,MapScene.arc(1,359),.01);
    }
    @Test public void batchUsesOriginalTimeVehicleAndMetersPerSecond()throws Exception{
        org.json.JSONObject p=new org.json.JSONObject().put("lat",47.1).put("lon",15.2).put("time",1234000L)
            .put("accuracy",5).put("kmh",72).put("vehicle_tracker","abcdefghijkl").put("rpm",2500);
        org.json.JSONArray points=new org.json.JSONArray().put(p);
        org.json.JSONObject feature=HomeLabApi.locations(points,"123456789012").getJSONArray("locations").getJSONObject(0);
        org.json.JSONObject props=feature.getJSONObject("properties");
        assertEquals(15.2,feature.getJSONObject("geometry").getJSONArray("coordinates").getDouble(0),0);
        assertEquals(20,props.getDouble("speed"),0);
        assertEquals("1970-01-01T00:20:34Z",props.getString("timestamp"));
        assertEquals("md-123456789012-abcdefghijkl",props.getString("device_id"));
        assertFalse(props.has("rpm"));
        assertFalse(HomeLabApi.confirms(points,"{data:[]}"));
        assertTrue(HomeLabApi.confirms(points,"{data:[{id:73}]}"));
        points.put(p);
        assertFalse(HomeLabApi.confirms(points,"{data:[{id:73}]}"));
        assertFalse(HomeLabApi.confirms(points,"{data:[{id:73},{id:73}]}"));
    }
    private TripEngine.Fix road(long second,double east,double speed){
        return new TripEngine.Fix(second*1000,second*1000,47,15+east/75800d,speed,4);
    }
    @Test public void wrongGpsBearingCannotReverseAnEastboundCar(){
        MapMode.Course c=new MapMode.Course();
        double h=c.update(road(0,0,54),90,Double.NaN);
        h=c.update(road(1,15,54),270,h);
        assertEquals(90,h,.1);
        assertEquals(90,c.update(road(2,30,54),270,h),.1);
        assertEquals(90,c.update(road(3,-2000,54),270,h),.1);
    }
    @Test public void confirmRealReversalAndIgnoreOldFixes(){
        MapMode.Course c=new MapMode.Course();
        double h=c.update(road(0,0,36),90,Double.NaN);
        h=c.update(road(1,0,0),270,h);
        assertEquals(90,c.update(road(2,-10,36),270,h),.1);
        assertEquals(270,c.update(road(3,-20,36),270,h),.1);
        assertEquals(270,c.update(road(2,-10,36),90,270),.1);
    }
    @Test public void cameraRejectsJitterButResumesAfterGap(){
        MapMode.Camera cam=new MapMode.Camera();
        assertTrue(cam.accept(road(0,0,40),90));
        assertFalse(cam.accept(road(1,-4,40),90));
        assertFalse(cam.accept(road(2,1500,40),90));
        assertTrue(cam.accept(road(3,30,40),90));
        assertFalse(cam.accept(road(4,32,0),90));
        assertTrue(cam.accept(road(5,20,40),270));
        assertTrue(cam.accept(road(24,350,40),90));
    }
    private List<GpxTour> parse(String xml)throws Exception{
        return GpxTour.parse(new ByteArrayInputStream(xml.getBytes("UTF-8")));
    }
    private final String segment="<trkseg><trkpt lat='47' lon='15'/><trkpt lat='47.01' lon='15.03'/></trkseg>";
    @Test public void separateLegsAndRoutes()throws Exception{
        List<GpxTour> tours=parse("<gpx xmlns='http://www.topografix.com/GPX/1/1'><trk>"+segment+segment+
            "</trk><rte><rtept lat='47' lon='15'/><rtept lat='47.1' lon='15'/><rtept lat='47.2' lon='15'/></rte></gpx>");
        assertEquals(3,tours.size());
        assertTrue(tours.get(2).route);
        assertEquals(3,tours.get(2).anchors().size());
        assertTrue(tours.get(0).meters>2000);
    }
    @Test public void rejectUnsafeOrInvalidInput()throws Exception{
        for(String xml:new String[]{"<!DOCTYPE gpx><gpx><trk>"+segment+"</trk></gpx>",
                "<gpx><trk>"+segment.replace("47.01","NaN")+"</trk></gpx>","<gpx/>","<gpx><trk>"+segment.replace("15.03","200")+"</trk></gpx>"}){
            try{parse(xml);fail("Unexpected GPX");}catch(Exception expected){}
        }
    }
    @Test public void closedTourRetainsTurnaround()throws Exception{
        StringBuilder xml=new StringBuilder("<gpx><trk><trkseg>");
        for(int i=0;i<=200;i++)xml.append("<trkpt lat='"+(47+.1*Math.sin(i*Math.PI/100))+"' lon='"+(15+.1*Math.cos(i*Math.PI/100))+"'/>");
        GpxTour loop=parse(xml+"</trkseg></trk></gpx>").get(0);
        assertEquals(13,loop.anchors().size());
        assertEquals(loop.points.get(0),loop.anchors().get(0));
        assertEquals(loop.points.get(200),loop.anchors().get(12));
        assertTrue(loop.anchors().contains(loop.points.get(100)));
    }
    @Test public void offlineLoopFromGpx()throws Exception{
        String root=System.getenv("MORLI_TEST_ROUTER");
        Assume.assumeNotNull(root);
        GpxTour tour=parse("<gpx><rte><rtept lat='47.0717' lon='15.4312'/>"+
            "<rtept lat='47.0463' lon='15.4507'/><rtept lat='47.0717' lon='15.4312'/></rte></gpx>").get(0);
        org.mapsforge.core.model.LatLong stop=tour.anchors().get(1);
        LocalRoute r=LocalRoute.route(new File(root),47.0717,15.4312,47.0717,15.4312,false,
            Collections.singletonList(new double[]{stop.latitude,stop.longitude}),Collections.emptyList());
        assertTrue(r.meters[r.meters.length-1]>5000);
        assertFalse(Guidance.at(r,new TripEngine.Fix(1000,1000,47.0717,15.4312,0,4)).arrived);
    }
    @Test public void restorePreviousSensorTable()throws Exception{
        try(Store db=new Store(RuntimeEnvironment.getApplication())){
            SQLiteDatabase sql=db.getWritableDatabase();
            sql.execSQL("DROP TABLE samples");
            sql.execSQL("CREATE TABLE samples(point INTEGER PRIMARY KEY,rpm REAL,coolant REAL,volts REAL,flow REAL,tank REAL,speed REAL)");
            sql.execSQL("INSERT INTO samples(point,rpm) VALUES(5,790)");
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            char[] code="synthetic test".toCharArray();
            Backup97.save(db,data,code);
            db.onUpgrade(sql,5,6);
            sql.execSQL("DELETE FROM samples");
            Backup97.restore(db,new ByteArrayInputStream(data.toByteArray()),code);
            assertEquals(790,db.sum("SELECT rpm FROM samples WHERE pid_92 IS NULL"),0);
        }
    }
    @Test public void migrateSixChannels(){
        try(Store db=new Store(RuntimeEnvironment.getApplication());SQLiteDatabase sql=SQLiteDatabase.create(null)){
            sql.execSQL("CREATE TABLE samples(point INTEGER PRIMARY KEY,rpm REAL,coolant REAL,volts REAL,flow REAL,tank REAL,speed REAL)");
            sql.execSQL("INSERT INTO samples(point,rpm) VALUES(5,790)");
            db.onUpgrade(sql,5,6);
            assertEquals(790,android.database.DatabaseUtils.longForQuery(sql,"SELECT rpm FROM samples WHERE pid_92 IS NULL",null));
        }
    }
    @Test public void capturesExtraChannelsAndExportsWithoutLocation()throws Exception{
        try(Store db=new Store(RuntimeEnvironment.getApplication())){
            List<TripEngine.Fix> fixes=new ArrayList<>();
            for(int i=0;i<3;i++){
                TripEngine.Fix fix=new TripEngine.Fix(10000+i,10000+i,47.4321,15.1234,35,3);
                Map<Integer,Double> values=new HashMap<>();
                Map<Integer,Long> times=new HashMap<>();
                values.put(92,81.0+i);times.put(92,i==2?1L:10000L);
                fix.sensors=Telemetry.sample(new ObdClient.Snapshot(values,times),fix.mono);
                fixes.add(fix);
            }
            String id=""+db.startBuffered(fixes,30);
            db.end(Long.parseLong(id),12000);
            StringWriter csv=new StringWriter();
            SensorReport.Stat[] stats=SensorReport.read(db,db.vehicleArg(),id,csv);
            int i=0;while(Telemetry.PIDS[i]!=92)i++;
            assertEquals(2,stats[i].n);
            assertEquals(81.5,stats[i].sum/stats[i].n,0);
            assertEquals(0,SensorReport.read(db,"-1",id,null)[i].n);
            assertTrue(csv.toString().contains("Motoröltemperatur"));
            assertFalse(csv.toString().contains("47,4321"));
            assertEquals(4,csv.toString().split("\n").length);
        }
    }
}
