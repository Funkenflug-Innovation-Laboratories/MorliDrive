package at.mlautner.morlidrive;
import android.content.*;import android.database.*;import android.database.sqlite.*;import org.json.*;import java.util.*;

final class Store extends SQLiteOpenHelper {
    Store(Context c){super(c,"drive.db",null,1);}
    public void onCreate(SQLiteDatabase d){
        d.execSQL("CREATE TABLE trips(id INTEGER PRIMARY KEY, started INTEGER NOT NULL, ended INTEGER, meters REAL DEFAULT 0)");
        d.execSQL("CREATE TABLE points(id INTEGER PRIMARY KEY, trip INTEGER NOT NULL, time INTEGER, lat REAL, lon REAL, kmh REAL, accuracy REAL, synced INTEGER DEFAULT 0)");
        d.execSQL("CREATE TABLE fuel(id INTEGER PRIMARY KEY, time INTEGER, odo REAL, liters REAL, price REAL, total REAL, station TEXT, full INTEGER, paperless TEXT)");
        d.execSQL("CREATE TABLE marks(id INTEGER PRIMARY KEY, time INTEGER, lat REAL, lon REAL, kind TEXT)");
        d.execSQL("CREATE TABLE config(k TEXT PRIMARY KEY, v TEXT)");
    }
    public void onUpgrade(SQLiteDatabase d,int old,int now){throw new IllegalStateException("No migration");}
    synchronized String get(String k,String def){try(Cursor c=getReadableDatabase().rawQuery("SELECT v FROM config WHERE k=?",new String[]{k})){return c.moveToFirst()?c.getString(0):def;}}
    synchronized void set(String k,String v){ContentValues x=new ContentValues();x.put("k",k);x.put("v",v);getWritableDatabase().insertWithOnConflict("config",null,x,SQLiteDatabase.CONFLICT_REPLACE);}
    synchronized void saveVehicleProfile(String name, String plate) {
        SQLiteDatabase database = getWritableDatabase();
        database.beginTransaction();
        try {
            set("vehicle_name", name);
            set("vehicle_plate", plate);
            database.setTransactionSuccessful();
        } finally {
            database.endTransaction();
        }
    }
    double num(String k,double def){try{return Double.parseDouble(get(k,""));}catch(Exception e){return def;}}
    synchronized long start(long t){ContentValues x=new ContentValues();x.put("started",t);return getWritableDatabase().insertOrThrow("trips",null,x);}
    synchronized void point(long id,TripEngine.Fix f,double meters){SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{ContentValues x=new ContentValues();x.put("trip",id);x.put("time",f.wall);x.put("lat",f.lat);x.put("lon",f.lon);x.put("kmh",f.kmh);x.put("accuracy",f.accuracy);d.insertOrThrow("points",null,x);ContentValues t=new ContentValues();t.put("meters",meters);d.update("trips",t,"id=?",new String[]{""+id});d.setTransactionSuccessful();}finally{d.endTransaction();}}
    synchronized void end(long id,long t){ContentValues x=new ContentValues();x.put("ended",t);getWritableDatabase().update("trips",x,"id=? AND ended IS NULL",new String[]{""+id});}
    synchronized void recover(){getWritableDatabase().execSQL("UPDATE trips SET ended=COALESCE((SELECT MAX(time) FROM points WHERE trip=trips.id),started) WHERE ended IS NULL");}
    synchronized double sum(String sql,String...args){try(Cursor c=getReadableDatabase().rawQuery(sql,args)){return c.moveToFirst()?c.getDouble(0):0;}}
    double totalKm(){return sum("SELECT COALESCE(SUM(meters),0)/1000 FROM trips");}
    double odo(){return num("odo_offset",0)+totalKm();}
    boolean calibrated(){return get("odo_offset","").length()>0;}
    synchronized void calibrate(double v){set("odo_offset",Double.toString(v-totalKm()));}
    synchronized boolean hasReceipt(String doc){return !doc.isEmpty()&&sum("SELECT COUNT(*) FROM fuel WHERE paperless=?",doc)>0;}
    synchronized boolean fuel(long time,double odo,double liters,double price,double total,String station,boolean full,String doc){SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{if(hasReceipt(doc))return false;ContentValues x=new ContentValues();x.put("time",time);if(odo>=0)x.put("odo",odo);x.put("liters",liters);x.put("price",price);x.put("total",total);x.put("station",station);x.put("full",full?1:0);x.put("paperless",doc);d.insertOrThrow("fuel",null,x);d.setTransactionSuccessful();return true;}finally{d.endTransaction();}}
    synchronized void mark(TripEngine.Fix f,String kind){ContentValues x=new ContentValues();x.put("time",f.wall);x.put("lat",f.lat);x.put("lon",f.lon);x.put("kind",kind);getWritableDatabase().insertOrThrow("marks",null,x);}
    synchronized JSONArray query(String sql,String...args){JSONArray a=new JSONArray();try(Cursor c=getReadableDatabase().rawQuery(sql,args)){while(c.moveToNext()){JSONObject o=new JSONObject();for(int i=0;i<c.getColumnCount();i++){Object v;switch(c.getType(i)){case Cursor.FIELD_TYPE_NULL:v=JSONObject.NULL;break;case Cursor.FIELD_TYPE_INTEGER:v=c.getLong(i);break;case Cursor.FIELD_TYPE_FLOAT:v=c.getDouble(i);break;default:v=c.getString(i);}try{o.put(c.getColumnName(i),v);}catch(JSONException e){throw new IllegalStateException(e);}}a.put(o);}}return a;}
    JSONArray pending(){return query("SELECT * FROM points WHERE synced=0 ORDER BY id LIMIT 100");}
    synchronized void synced(long id){ContentValues x=new ContentValues();x.put("synced",1);getWritableDatabase().update("points",x,"id=?",new String[]{""+id});}
    synchronized JSONObject export() throws JSONException {JSONObject j=new JSONObject();for(String t:new String[]{"trips","points","fuel","marks"})j.put(t,query("SELECT * FROM "+t+" ORDER BY id"));j.put("odo_offset",get("odo_offset",""));return j;}
}
