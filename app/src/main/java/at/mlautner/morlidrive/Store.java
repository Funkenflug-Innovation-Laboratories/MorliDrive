package at.mlautner.morlidrive;

/* JADX INFO: loaded from: classes.dex */
final class Store extends android.database.sqlite.SQLiteOpenHelper {
    Store(android.content.Context context) {
        super(context, "drive.db", (android.database.sqlite.SQLiteDatabase.CursorFactory) null, 7);
    }

    @Override // android.database.sqlite.SQLiteOpenHelper
    public void onCreate(android.database.sqlite.SQLiteDatabase sQLiteDatabase) {
        sQLiteDatabase.execSQL("CREATE TABLE trips(id INTEGER PRIMARY KEY, started INTEGER NOT NULL, ended INTEGER, meters REAL DEFAULT 0)");
        sQLiteDatabase.execSQL("CREATE TABLE points(id INTEGER PRIMARY KEY, trip INTEGER NOT NULL, time INTEGER, lat REAL, lon REAL, kmh REAL, accuracy REAL, synced INTEGER DEFAULT 0)");
        sQLiteDatabase.execSQL("CREATE TABLE fuel(id INTEGER PRIMARY KEY, time INTEGER, odo REAL, liters REAL, price REAL, total REAL, station TEXT, full INTEGER, paperless TEXT)");
        sQLiteDatabase.execSQL("CREATE TABLE marks(id INTEGER PRIMARY KEY, time INTEGER, lat REAL, lon REAL, kind TEXT)");
        sQLiteDatabase.execSQL("CREATE TABLE config(k TEXT PRIMARY KEY, v TEXT)");
        upgradeProfilesAndMarks(sQLiteDatabase);
        addPurpose(sQLiteDatabase);
        garage(sQLiteDatabase);
        telemetry(sQLiteDatabase);
        extendSamples(sQLiteDatabase);
    }

    @Override // android.database.sqlite.SQLiteOpenHelper
    public void onUpgrade(android.database.sqlite.SQLiteDatabase sQLiteDatabase, int i, int i2) {
        if (i == 1) {
            upgradeProfilesAndMarks(sQLiteDatabase);
        }
        if(i<3)addPurpose(sQLiteDatabase);
        if(i<4 && i2>=4)garage(sQLiteDatabase);
        if(i<5 && i2>=5)telemetry(sQLiteDatabase);
        if(i<6 && i2>=6 || i==6 && i2>=7)extendSamples(sQLiteDatabase);
    }

    private void extendSamples(android.database.sqlite.SQLiteDatabase db){
        java.util.Set<String> existing=new java.util.HashSet<>();
        try(android.database.Cursor c=db.rawQuery("PRAGMA table_info(samples)",null)){
            while(c.moveToNext())existing.add(c.getString(1));
        }
        for(int i=6;i<Telemetry.KEYS.length;i++)
            if(!existing.contains(Telemetry.KEYS[i]))db.execSQL("ALTER TABLE samples ADD COLUMN "+Telemetry.KEYS[i]+" REAL");
    }

    private void telemetry(android.database.sqlite.SQLiteDatabase db){
        db.execSQL("CREATE TABLE samples(point INTEGER PRIMARY KEY,rpm REAL,coolant REAL,volts REAL,flow REAL,tank REAL,speed REAL)");
        db.execSQL("CREATE TABLE fuel_trip(fuel_id INTEGER PRIMARY KEY,trip INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE service_receipt(document TEXT PRIMARY KEY,expense INTEGER NOT NULL UNIQUE)");
        db.execSQL("CREATE TRIGGER forget_service AFTER DELETE ON expenses BEGIN DELETE FROM service_receipt WHERE expense=OLD.id; END");
        db.execSQL("CREATE TRIGGER forget_link AFTER DELETE ON fuel BEGIN DELETE FROM fuel_trip WHERE fuel_id=OLD.id; END");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_trip_start ON trips(vehicle_id,started)");
    }

    private void garage(android.database.sqlite.SQLiteDatabase db){
        db.execSQL("ALTER TABLE trips ADD COLUMN note TEXT DEFAULT ''");
        db.execSQL("CREATE TABLE expenses(id INTEGER PRIMARY KEY, vehicle_id INTEGER NOT NULL,time INTEGER,kind TEXT,cents INTEGER,note TEXT)");
        db.execSQL("CREATE TABLE reminders(id INTEGER PRIMARY KEY, vehicle_id INTEGER NOT NULL,kind TEXT,due INTEGER,km REAL)");
    }

    private void addPurpose(android.database.sqlite.SQLiteDatabase db){
        db.execSQL("ALTER TABLE trips ADD COLUMN purpose TEXT NOT NULL DEFAULT ''");
        db.execSQL("CREATE INDEX points_trip_time ON points(trip,time)");
    }

    private void upgradeProfilesAndMarks(android.database.sqlite.SQLiteDatabase sQLiteDatabase) {
        sQLiteDatabase.execSQL("CREATE TABLE vehicles(id INTEGER PRIMARY KEY, tracker TEXT NOT NULL UNIQUE, name TEXT NOT NULL, plate TEXT NOT NULL, odo_offset TEXT NOT NULL DEFAULT '', obd_mac TEXT NOT NULL DEFAULT '')");
        sQLiteDatabase.execSQL("INSERT INTO vehicles(id,tracker,name,plate,odo_offset,obd_mac) VALUES(1,lower(hex(randomblob(16))),COALESCE((SELECT v FROM config WHERE k='vehicle_name'),''),COALESCE((SELECT v FROM config WHERE k='vehicle_plate'),''),COALESCE((SELECT v FROM config WHERE k='odo_offset'),''),COALESCE((SELECT v FROM config WHERE k='obd_mac'),''))");
        sQLiteDatabase.execSQL("ALTER TABLE trips ADD COLUMN vehicle_id INTEGER NOT NULL DEFAULT 1");
        sQLiteDatabase.execSQL("ALTER TABLE fuel ADD COLUMN vehicle_id INTEGER NOT NULL DEFAULT 1");
        sQLiteDatabase.execSQL("CREATE INDEX trips_vehicle ON trips(vehicle_id)");
        sQLiteDatabase.execSQL("CREATE INDEX fuel_vehicle ON fuel(vehicle_id)");
        sQLiteDatabase.execSQL("CREATE INDEX points_pending ON points(synced,id)");
        sQLiteDatabase.execSQL("ALTER TABLE marks ADD COLUMN uuid TEXT");
        sQLiteDatabase.execSQL("ALTER TABLE marks ADD COLUMN changed INTEGER NOT NULL DEFAULT 0");
        sQLiteDatabase.execSQL("ALTER TABLE marks ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0");
        sQLiteDatabase.execSQL("UPDATE marks SET uuid=lower(hex(randomblob(16))), changed=time");
        sQLiteDatabase.execSQL("CREATE UNIQUE INDEX marks_uuid ON marks(uuid)");
        sQLiteDatabase.execSQL("INSERT OR IGNORE INTO config VALUES('tracker_device',lower(hex(randomblob(16))))");
        sQLiteDatabase.execSQL("DELETE FROM config WHERE k IN ('vehicle_name','vehicle_plate','odo_offset','obd_mac')");
    }

    synchronized String get(String str, String str2) {
        android.database.Cursor cursorRawQuery = getReadableDatabase().rawQuery("SELECT v FROM config WHERE k=?", new String[]{str});
        try {
            if (cursorRawQuery.moveToFirst()) {
                str2 = cursorRawQuery.getString(0);
            }
            if (cursorRawQuery != null) {
                cursorRawQuery.close();
            }
        } catch (Throwable th) {
            if (cursorRawQuery != null) {
                try {
                    cursorRawQuery.close();
                } catch (Throwable th2) {
                    th.addSuppressed(th2);
                }
            }
            throw th;
        }
        return str2;
    }

    synchronized void set(String str, String str2) {
        android.content.ContentValues contentValues = new android.content.ContentValues();
        contentValues.put("k", str);
        contentValues.put("v", str2);
        getWritableDatabase().insertWithOnConflict("config", null, contentValues, 5);
    }

    long activeVehicle() {
        return Long.parseLong(get("active_vehicle", "1"));
    }

    void selectVehicle(long j) {
        set("active_vehicle", Long.toString(j));
    }

    org.json.JSONArray vehicles() {
        return query("SELECT id,name,plate,tracker FROM vehicles ORDER BY id", new String[0]);
    }

    org.json.JSONObject vehicle() {
        return query("SELECT * FROM vehicles WHERE id=?", vehicleArg()).optJSONObject(0);
    }

    String vehicleArg() {
        return Long.toString(activeVehicle());
    }

    synchronized void saveVehicleProfile(String str, String str2) {
        updateVehicle(activeVehicle(), profileValues(str, str2));
    }

    synchronized long addVehicle(String str, String str2) {
        android.content.ContentValues contentValuesProfileValues;
        contentValuesProfileValues = profileValues(str, str2);
        contentValuesProfileValues.put("tracker", java.util.UUID.randomUUID().toString().replace("-", ""));
        return getWritableDatabase().insertOrThrow("vehicles", null, contentValuesProfileValues);
    }

    private static android.content.ContentValues profileValues(String str, String str2) {
        android.content.ContentValues contentValues = new android.content.ContentValues();
        contentValues.put("name", str);
        contentValues.put("plate", str2);
        return contentValues;
    }

    private void updateVehicle(long j, android.content.ContentValues contentValues) {
        if (getWritableDatabase().update("vehicles", contentValues, "id=?", new String[]{Long.toString(j)}) != 1) {
            throw new IllegalStateException("Fahrzeug fehlt");
        }
    }

    String obdMac() {
        return Edition.OBD?vehicle().optString("obd_mac"):"";
    }

    synchronized void setObdMac(String str) {
        android.content.ContentValues contentValues = new android.content.ContentValues();
        contentValues.put("obd_mac", str);
        updateVehicle(activeVehicle(), contentValues);
    }

    synchronized long start(long j) {
        android.content.ContentValues contentValues;
        contentValues = new android.content.ContentValues();
        contentValues.put("started", Long.valueOf(j));
        contentValues.put("vehicle_id", Long.valueOf(activeVehicle()));
        return getWritableDatabase().insertOrThrow("trips", null, contentValues);
    }

    synchronized long startBuffered(java.util.List<TripEngine.Fix> fixes,double total) {
        android.database.sqlite.SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try {
            long trip=start(fixes.get(0).wall);
            for(TripEngine.Fix fix:fixes)insertFix(db,trip,fix);
            updateDistance(db,trip,total);
            db.setTransactionSuccessful();
            return trip;
        } finally {db.endTransaction();}
    }

    private void insertFix(android.database.sqlite.SQLiteDatabase db,long trip,TripEngine.Fix fix){
        android.content.ContentValues row=new android.content.ContentValues();
        row.put("trip",trip);row.put("time",fix.wall);row.put("lat",fix.lat);
        row.put("lon",fix.lon);row.put("kmh",fix.kmh);row.put("accuracy",fix.accuracy);
        long id=db.insertOrThrow("points",null,row);
        if(fix.sensors!=null){
            android.content.ContentValues values=new android.content.ContentValues();
            for(int i=0;i<Math.min(Telemetry.KEYS.length,fix.sensors.length);i++)if(Double.isFinite(fix.sensors[i]))
                values.put(Telemetry.KEYS[i],fix.sensors[i]);
            if(values.size()>0){
                values.put("point",id);
                db.insertOrThrow("samples",null,values);
            }
        }
    }

    private void updateDistance(android.database.sqlite.SQLiteDatabase db,long trip,double meters){
        android.content.ContentValues row=new android.content.ContentValues();
        row.put("meters",meters);
        db.update("trips",row,"id=?",new String[]{Long.toString(trip)});
    }

    synchronized void point(long trip, TripEngine.Fix fix, double meters) {
        android.database.sqlite.SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try {
            insertFix(db,trip,fix);
            updateDistance(db,trip,meters);
            db.setTransactionSuccessful();
        } finally {db.endTransaction();}
    }

    synchronized void end(long j, long j2) {
        android.content.ContentValues contentValues = new android.content.ContentValues();
        contentValues.put("ended", Long.valueOf(j2));
        getWritableDatabase().update("trips", contentValues, "id=? AND ended IS NULL", new String[]{"" + j});
    }

    // Continue only a recent open trip on the same vehicle. Never bridge the missing GPS interval.
    synchronized long resumeRecent(TripEngine engine,long wall,long mono) {
        android.database.sqlite.SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try {
            long id=-1;
            try(android.database.Cursor c=db.rawQuery("SELECT t.id,t.meters,MAX(p.time),MAX(CASE WHEN p.kmh>=3 THEN p.time END) "+
                    "FROM trips t JOIN points p ON t.id=p.trip WHERE t.ended IS NULL AND t.vehicle_id=? "+
                    "GROUP BY t.id ORDER BY MAX(p.time) DESC LIMIT 1",new String[]{vehicleArg()})){
                if(c.moveToFirst() && !c.isNull(3)){
                    long age=wall-c.getLong(2),idle=wall-c.getLong(3);
                    if(age>=0 && age<=90000 && idle>=0 && idle<TripEngine.STOP_MS && mono>=idle){
                        id=c.getLong(0);
                        engine.active=true;engine.distanceM=c.getDouble(1);
                        engine.lastMoving=mono-idle;engine.previous=null;
                    }
                }
            }
            db.execSQL("UPDATE trips SET ended=COALESCE((SELECT MAX(time) FROM points WHERE trip=trips.id),started) WHERE ended IS NULL AND id<>?",new Object[]{id});
            db.setTransactionSuccessful();
            return id;
        }finally{db.endTransaction();}
    }

    synchronized void recover() {
        getWritableDatabase().execSQL("UPDATE trips SET ended=COALESCE((SELECT MAX(time) FROM points WHERE trip=trips.id),started) WHERE ended IS NULL");
    }

    synchronized double sum(String str, String... strArr) {
        double d;
        android.database.Cursor cursorRawQuery = getReadableDatabase().rawQuery(str, strArr);
        try {
            d = cursorRawQuery.moveToFirst() ? cursorRawQuery.getDouble(0) : 0.0d;
            if (cursorRawQuery != null) {
                cursorRawQuery.close();
            }
        } catch (Throwable th) {
            if (cursorRawQuery != null) {
                try {
                    cursorRawQuery.close();
                } catch (Throwable th2) {
                    th.addSuppressed(th2);
                }
            }
            throw th;
        }
        return d;
    }

    double totalKm() {
        return sum("SELECT COALESCE(SUM(meters),0)/1000 FROM trips WHERE vehicle_id=?", vehicleArg());
    }

    double odo() {
        return vehicle().optDouble("odo_offset", 0.0d) + totalKm();
    }

    boolean calibrated() {
        return !vehicle().optString("odo_offset").isEmpty();
    }

    synchronized void calibrate(double d) {
        android.content.ContentValues contentValues = new android.content.ContentValues();
        contentValues.put("odo_offset", Double.toString(d - totalKm()));
        updateVehicle(activeVehicle(), contentValues);
    }

    synchronized boolean hasReceipt(String str) {
        boolean z;
        z = false;
        if (!str.isEmpty() && sum("SELECT EXISTS(SELECT 1 FROM fuel WHERE paperless=? UNION ALL SELECT 1 FROM service_receipt WHERE document=?)",str,str)>0) {
            z = true;
        }
        return z;
    }

    synchronized boolean fuel(long j, double d, double d2, double d3, double d4, String str, boolean z, String str2) {
        android.database.sqlite.SQLiteDatabase writableDatabase = getWritableDatabase();
        writableDatabase.beginTransaction();
        try {
            if (hasReceipt(str2)) {
                writableDatabase.endTransaction();
                return false;
            }
            android.content.ContentValues contentValues = new android.content.ContentValues();
            contentValues.put("time", Long.valueOf(j));
            contentValues.put("vehicle_id", Long.valueOf(activeVehicle()));
            if (d >= 0.0d) {
                contentValues.put("odo", Double.valueOf(d));
            }
            contentValues.put("liters", Double.valueOf(d2));
            contentValues.put("price", Double.valueOf(d3));
            contentValues.put("total", Double.valueOf(d4));
            contentValues.put("station", str);
            contentValues.put("full", Integer.valueOf(z ? 1 : 0));
            contentValues.put("paperless", str2);
            writableDatabase.insertOrThrow("fuel", null, contentValues);
            writableDatabase.setTransactionSuccessful();
            writableDatabase.endTransaction();
            return true;
        } catch (Throwable th) {
            writableDatabase.endTransaction();
            throw th;
        }
    }

    synchronized void mark(TripEngine.Fix fix, String str) {
        android.content.ContentValues contentValues = new android.content.ContentValues();
        contentValues.put("uuid", java.util.UUID.randomUUID().toString().replace("-", ""));
        contentValues.put("time", Long.valueOf(fix.wall));
        contentValues.put("changed", Long.valueOf(System.currentTimeMillis()));
        contentValues.put("lat", Double.valueOf(fix.lat));
        contentValues.put("lon", Double.valueOf(fix.lon));
        contentValues.put("kind", str);
        getWritableDatabase().insertOrThrow("marks", null, contentValues);
    }

    synchronized void removeMark(String str) {
        getWritableDatabase().execSQL("UPDATE marks SET deleted=1, changed=MAX(changed+1,?) WHERE uuid=?", new Object[]{Long.valueOf(System.currentTimeMillis()), str});
    }

    org.json.JSONArray sharedMarks() {
        return query("SELECT uuid,time,lat,lon,kind,changed,deleted FROM marks WHERE kind IN ('Radar','Gefahr') ORDER BY uuid", new String[0]);
    }

    synchronized void mergeSharedMarks(org.json.JSONArray jSONArray) throws org.json.JSONException {
        android.database.sqlite.SQLiteDatabase writableDatabase = getWritableDatabase();
        writableDatabase.beginTransaction();
        for (int i = 0; i < jSONArray.length(); i++) {
            try {
                org.json.JSONObject jSONObject = jSONArray.getJSONObject(i);
                android.content.ContentValues contentValues = new android.content.ContentValues();
                String string = jSONObject.getString("uuid");
                long j = jSONObject.getLong("changed");
                int i2 = jSONObject.getInt("deleted");
                contentValues.put("uuid", string);
                contentValues.put("time", Long.valueOf(jSONObject.getLong("time")));
                contentValues.put("lat", Double.valueOf(jSONObject.getDouble("lat")));
                contentValues.put("lon", Double.valueOf(jSONObject.getDouble("lon")));
                contentValues.put("kind", jSONObject.getString("kind"));
                contentValues.put("changed", Long.valueOf(j));
                contentValues.put("deleted", Integer.valueOf(i2));
                writableDatabase.insertWithOnConflict("marks", null, contentValues, 4);
                writableDatabase.update("marks", contentValues, "uuid=? AND kind IN ('Radar','Gefahr') AND (changed<? OR (changed=? AND deleted<?))", new String[]{string, Long.toString(j), Long.toString(j), Integer.toString(i2)});
            } catch (Throwable th) {
                writableDatabase.endTransaction();
                throw th;
            }
        }
        writableDatabase.setTransactionSuccessful();
        writableDatabase.endTransaction();
    }

    synchronized org.json.JSONArray query(String str, String... strArr) {
        org.json.JSONArray jSONArray;
        Object objValueOf;
        jSONArray = new org.json.JSONArray();
        android.database.Cursor cursorRawQuery = getReadableDatabase().rawQuery(str, strArr);
        while (cursorRawQuery.moveToNext()) {
            try {
                org.json.JSONObject jSONObject = new org.json.JSONObject();
                for (int i = 0; i < cursorRawQuery.getColumnCount(); i++) {
                    int type = cursorRawQuery.getType(i);
                    if (type == 0) {
                        objValueOf = org.json.JSONObject.NULL;
                    } else if (type != 1) {
                        objValueOf = type != 2 ? cursorRawQuery.getString(i) : Double.valueOf(cursorRawQuery.getDouble(i));
                    } else {
                        objValueOf = Long.valueOf(cursorRawQuery.getLong(i));
                    }
                    try {
                        jSONObject.put(cursorRawQuery.getColumnName(i), objValueOf);
                    } catch (org.json.JSONException e) {
                        throw new IllegalStateException(e);
                    }
                }
                jSONArray.put(jSONObject);
            } catch (Throwable th) {
                if (cursorRawQuery != null) {
                    try {
                        cursorRawQuery.close();
                    } catch (Throwable th2) {
                        th.addSuppressed(th2);
                    }
                }
                throw th;
            }
        }
        if (cursorRawQuery != null) {
            cursorRawQuery.close();
        }
        return jSONArray;
    }

    org.json.JSONArray pending() {
        return query("SELECT points.*, vehicles.tracker AS vehicle_tracker FROM points JOIN trips ON points.trip=trips.id JOIN vehicles ON trips.vehicle_id=vehicles.id WHERE points.synced=0 ORDER BY points.id LIMIT 100", new String[0]);
    }

    synchronized void synced(long j) {
        android.content.ContentValues contentValues = new android.content.ContentValues();
        contentValues.put("synced", (Integer) 1);
        getWritableDatabase().update("points", contentValues, "id=?", new String[]{"" + j});
    }

    synchronized org.json.JSONObject export() throws org.json.JSONException {
        org.json.JSONObject jSONObject;
        jSONObject = new org.json.JSONObject();
        String[] strArr = {"trips", "points", "fuel", "marks", "expenses", "reminders", "samples", "fuel_trip", "service_receipt"};
        for (int i = 0; i < strArr.length; i++) {
            String str = strArr[i];
            jSONObject.put(str, query("SELECT * FROM " + str + " ORDER BY 1", new String[0]));
        }
        jSONObject.put("vehicles", query("SELECT id,name,plate,odo_offset FROM vehicles ORDER BY id", new String[0]));
        jSONObject.put("odo_offset", vehicle().optString("odo_offset"));
        return jSONObject;
    }
}
