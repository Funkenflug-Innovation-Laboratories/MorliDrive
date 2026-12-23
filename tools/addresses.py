"""Build offline Austrian address buckets from a Geofabrik OSM PBF using pyosmium."""
import gzip
import re
import struct
import sys
import osmium as osm

source, target = sys.argv[1:]
buckets = [[] for _ in range(1024)]
stream = osm.FileProcessor(source, osm.osm.NODE | osm.osm.WAY).with_locations()
stream.with_filter(osm.filter.KeyFilter("addr:housenumber"))
for obj in stream:
    tags = obj.tags
    number = tags.get("addr:housenumber", "").strip()
    match = re.match(r"^([0-9]{1,6})(?![0-9])", number)
    if not match:
        continue
    road = tags.get("addr:street") or tags.get("addr:place")
    if not road:
        continue
    if obj.is_node():
        lat, lon = obj.lat, obj.lon
    else:
        if not obj.nodes.is_closed():
            continue
        coords = [(v.lat, v.lon) for v in obj.nodes if v.location.valid()]
        if len(coords) < 4:
            continue
        ys, xs = zip(*coords)
        lat, lon = (min(ys)+max(ys))/2, (min(xs)+max(xs))/2
    city = tags.get("addr:city", "")
    fields = [road, number, tags.get("addr:postcode", ""), "" if city == road else city,
              str(round(lat*1e6)), str(round(lon*1e6))]
    buckets[int(match.group(1)) % len(buckets)].append(
        "\t".join(" ".join(field.split()) for field in fields).encode())

count = sum(map(len, buckets))
if count < 500000:
    raise ValueError("Incomplete Austrian extract")
with open(target, "wb") as out:
    offsets = []
    out.seek(4*(len(buckets)+1))
    for bucket in buckets:
        offsets.append(out.tell())
        out.write(gzip.compress(b"\n".join(sorted(set(bucket))), compresslevel=6, mtime=0))
    offsets.append(out.tell())
    out.seek(0)
    out.write(struct.pack(">1025I", *offsets))
print(count, "addresses before deduplication")
