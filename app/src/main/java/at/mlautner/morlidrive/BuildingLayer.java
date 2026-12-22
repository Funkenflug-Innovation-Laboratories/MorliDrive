package at.mlautner.morlidrive;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.LruCache;
import java.util.ArrayList;
import java.util.HashSet;
import org.mapsforge.core.model.*;
import org.mapsforge.core.util.MercatorProjection;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.datastore.*;
import org.mapsforge.map.layer.Layer;
import org.mapsforge.map.util.LayerUtil;

/** Short oblique extrusions of local building footprints, drawn on the map worker. */
final class BuildingLayer extends Layer {
    private final MapDataStore data;
    private final LruCache<Tile,ArrayList<Way>> cache = new LruCache<>(64);
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path walls = new Path(), roof = new Path();
    volatile boolean dark;
    BuildingLayer(MapDataStore data) { this.data=data; }

    private ArrayList<Way> buildings(Tile tile) {
        ArrayList<Way> found=cache.get(tile);
        if (found!=null) return found;
        found=new ArrayList<>();
        MapReadResult chunk=data.readMapData(tile);
        if (chunk!=null) for (Way way:chunk.ways) {
            for (Tag tag:way.tags) if ("building".equals(tag.key) && !"no".equals(tag.value)) {
                found.add(way);
                break;
            }
        }
        cache.put(tile,found);
        return found;
    }

    @Override public void draw(BoundingBox bounds,byte zoom,org.mapsforge.core.graphics.Canvas graphics,
                              Point origin,Rotation rotation) {
        if (zoom<16) return;
        Canvas canvas=AndroidGraphicFactory.getCanvas(graphics);
        int size=displayModel.getTileSize();
        long world=MercatorProjection.getMapSize(zoom,size);
        double angle=Math.toRadians(rotation.degrees);
        double height=Math.min(size*.065,5.5/MercatorProjection.calculateGroundResolution(
                bounds.getCenterPoint().latitude,world));
        float dx=(float)(-Math.sin(angle)*height),dy=(float)(-Math.cos(angle)*height);
        HashSet<Way> drawn=new HashSet<>();
        boolean night=dark;
        for (Tile tile:LayerUtil.getTiles(bounds,zoom,size)) {
            for (Way way:buildings(tile)) {
                if (!drawn.add(way)) continue;
                roof.rewind();
                roof.setFillType(Path.FillType.EVEN_ODD);
                walls.rewind();
                for (LatLong[] ring:way.latLongs) {
                    if (ring.length<4) continue;
                    LatLong first=ring[0], end=ring[ring.length-1];
                    // Delta decoded map coordinates may differ by a rounding error.
                    if (Math.abs(first.latitude-end.latitude)>0.000002 ||
                        Math.abs(first.longitude-end.longitude)>0.000002) continue;
                    float a=0,b=0;
                    for (int i=0;i<ring.length;i++) {
                        float x=(float)(MercatorProjection.longitudeToPixelX(ring[i].longitude,world)-origin.x);
                        float y=(float)(MercatorProjection.latitudeToPixelY(ring[i].latitude,world)-origin.y);
                        if (i==0) roof.moveTo(x+dx,y+dy);
                        else {
                            roof.lineTo(x+dx,y+dy);
                            walls.moveTo(a,b); walls.lineTo(x,y);
                            walls.lineTo(x+dx,y+dy); walls.lineTo(a+dx,b+dy); walls.close();
                        }
                        a=x; b=y;
                    }
                    roof.close();
                }
                ink.setColor(night ? 0xff293a52 : 0xffa19b99);
                canvas.drawPath(walls,ink);
                ink.setColor(night ? 0xff516580 : 0xffd7cfca);
                canvas.drawPath(roof,ink);
            }
        }
    }
}
