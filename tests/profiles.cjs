// Run with Node 24. Uses only synthetic data in memory.
const { DatabaseSync } = require('node:sqlite')
const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')
const { join } = require('node:path')
const source = readFileSync(join(__dirname, '../app/src/main/java/at/mlautner/morlidrive/Store.java'), 'utf8')
const sql = Array.from(source.matchAll(/sQLiteDatabase\.execSQL\("([^"]+)"\)/g), m => m[1])
const db = new DatabaseSync(':memory:')
const one = text => db.prepare(text).get()
assert.equal(sql.filter(s => s.startsWith('CREATE TABLE')).length, 6)
sql.slice(0,5).forEach(s => db.exec(s))
db.exec(`INSERT INTO config VALUES ('vehicle_name','Auto'), ('vehicle_plate','TEST'), ('obd_mac','A'), ('odo_offset','25');
INSERT INTO trips(id,started) VALUES(1,100);
INSERT INTO points(id,trip,time) VALUES(1,1,100);
INSERT INTO fuel(id,liters) VALUES(1,21);
INSERT INTO marks(time,kind) VALUES(100,'Radar'),(101,'Parken'),(102,'Gefahr');`)
sql.slice(5).forEach(s => db.exec(s))
const car = one('SELECT * FROM vehicles WHERE id=1')
assert.deepEqual([car.name,car.plate,car.obd_mac,car.odo_offset],['Auto','TEST','A','25'])
assert.equal(one('SELECT vehicle_id FROM fuel').vehicle_id,1)
assert.equal(one('SELECT vehicle_id FROM trips').vehicle_id,1)
assert.match(one("SELECT v FROM config WHERE k='tracker_device'").v,/^[a-f0-9]{32}$/)
db.exec(`INSERT INTO vehicles(id,tracker,name,plate,obd_mac) VALUES(2,lower(hex(randomblob(16))),'Motorrad','TEST2','B');
INSERT INTO trips(id,started,vehicle_id) VALUES(2,200,2);
INSERT INTO points(id,trip,time) VALUES(2,2,200);`)
const query = start => db.prepare(source.split('return query("' + start)[1] ? start + source.split('return query("' + start)[1].split('"')[0] : 'SELECT NULL').all()
assert.deepEqual(query('SELECT points.*').map(row=>row.vehicle_tracker), [car.tracker,one('SELECT tracker FROM vehicles WHERE id=2').tracker])
assert.deepEqual(query('SELECT uuid,time').map(row=>row.kind).sort(),['Gefahr','Radar'])
assert.equal(one('SELECT COUNT(DISTINCT uuid) AS n FROM marks').n,3)
db.close()
console.log('PASS migration, vehicles, unsynced points and private parking markers')
