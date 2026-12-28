"""Build a tiled Austrian speed-limit index from the same OSM PBF as tools/lanes.py."""
import osmium as osm
import math, struct, sys, zlib
from collections import defaultdict

source, target = sys.argv[1:]
stamp = osm.io.Reader(source).header().get("osmosis_replication_timestamp")
roads = set("motorway trunk primary secondary tertiary unclassified residential living_street service road".split())
roads |= {name + "_link" for name in roads}
tiles = defaultdict(bytearray)
pack = struct.Struct(">hhhhBB").pack
def limit(text):
    return int(text) if text and text.isdecimal() and 5 <= int(text) <= 150 else 0

def write(a,b,forward,backward):
    y,x = a
    v,u = b
    if max(abs(v-y),abs(u-x))>9000:
        mid=((v+y)//2,(u+x)//2)
        write(a,mid,forward,backward)
        write(mid,b,forward,backward)
        return
    # Tile origin 0.01 degree, coordinates in millionths. Search adjacent cells near boundaries.
    i,j = y//10000,x//10000
    tiles[(i,j)].extend(pack(y-i*10000,x-j*10000,v-i*10000,u-j*10000,forward,backward))

stream=osm.FileProcessor(source,osm.osm.NODE|osm.osm.WAY).with_locations()
stream.with_filter(osm.filter.EntityFilter(osm.osm.WAY)).with_filter(osm.filter.KeyFilter("highway"))
for w in stream:
    t=w.tags
    if t["highway"] not in roads or t.get("area")=="yes": continue
    base=t.get("maxspeed")
    f=limit(t.get("maxspeed:forward",base))
    b=limit(t.get("maxspeed:backward",base))
    if "maxspeed:conditional" in t or "maxspeed:lanes" in t or "maxspeed:variable" in t:
        f=b=0
    if t.get("oneway") in ("yes","true","1") or "maxspeed:backward:conditional" in t: b=0
    if t.get("oneway")=="-1" or "maxspeed:forward:conditional" in t: f=0
    last=None
    for n in w.nodes:
        pos=(n.location.y//10,n.location.x//10) if n.location.valid() else None
        if pos and last and pos!=last: write(last,pos,f,b)
        last=pos
if len(tiles)<1000 or not stamp: raise ValueError("Incomplete OSM extract")
with open(target,"wb") as file:
    file.write(struct.pack(">4s10si",b"SFL1",stamp[:10].encode(),len(tiles)))
    file.seek(18+12*len(tiles))
    directory=bytearray()
    for (i,j),data in sorted(tiles.items()):
        blob=zlib.compress(data,3)
        directory+=struct.pack(">hhii",i,j,file.tell(),len(blob))
        file.write(blob)
    file.seek(18)
    file.write(directory)
print(stamp,len(tiles),sum(map(len,tiles.values()))//10)
