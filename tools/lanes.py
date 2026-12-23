"""Build the Austrian offline lane index. Requires osmium and an OSM PBF."""
import gzip
import sys
import osmium as osm

source, target = sys.argv[1:]
stamp = osm.io.Reader(source).header().get("osmosis_replication_timestamp")
keys = ["turn:lanes", "turn:lanes:forward", "turn:lanes:backward"]
junctions = {}
rows = []

def emit(kind, a, b, text, fast):
    if not text or not a.location.valid() or not b.location.valid():
        return
    coords = [round(x * 1e6) for x in (a.lat, a.lon, b.lat, b.lon)]
    rows.append(" ".join(map(str, [kind, *coords, int(fast), " ".join(text.split())])))

stream = osm.FileProcessor(source, osm.osm.NODE | osm.osm.WAY).with_locations()
stream.with_filter(osm.filter.KeyFilter(*keys, "destination", "destination:ref", "junction:ref", "ref"))
for obj in stream:
    t = obj.tags
    road = t.get("highway")
    if not road:
        continue
    if obj.is_node():
        if road == "motorway_junction" and "ref" in t:
            junctions[obj.id] = t["ref"]
        continue
    n = obj.nodes
    if len(n) < 2:
        continue
    fast = road in ("motorway", "trunk", "motorway_link", "trunk_link")
    forward = t.get("oneway") in ("yes", "1", "true") or (road == "motorway" and "oneway" not in t)
    for reverse in (False, True):
        raw = t.get(keys[2 if reverse else 1])
        if not raw and (t.get("oneway") == "-1" if reverse else forward):
            raw = t.get(keys[0])
        if raw and "|" in raw:
            a, b = (n[1], n[0]) if reverse else (n[len(n)-2], n[len(n)-1])
            emit("L", a, b, raw, fast)
    if road in ("motorway_link", "trunk_link") and forward:
        ref = t.get("junction:ref", junctions.get(n[0].ref, ""))
        dest = " · ".join(x.replace(";", " / ") for x in
                          (t.get("destination:ref"), t.get("destination")) if x)
        if dest:
            emit("E", n[0], n[1], ("Ausfahrt " + ref + "  ·  " if ref else "") + dest, True)

if not stamp or len(rows) < 1000:
    raise ValueError("Missing timestamp or incomplete Austrian extract")
header = f"{stamp[:10]} {len(rows)}"
with open(target, "wb") as file:
    file.write(gzip.compress(("\n".join([header, *rows]) + "\n").encode(), mtime=0))
print(header, "exits", sum(row.startswith("E") for row in rows))
