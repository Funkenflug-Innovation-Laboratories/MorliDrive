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
    private static final class Block {
        final ArrayList<Way> ways=new ArrayList<>();
        final ArrayList<PointOfInterest> addresses=new ArrayList<>();
    }
    private final LruCache<Tile,Block> cache = new LruCache<>(128);
    private final Paint labels=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.RectF boundsRoof=new android.graphics.RectF();
    private final HashSet<Long> occupied=new HashSet<>();
    private final java.util.HashMap<String,ArrayList<android.graphics.PointF>> placed=new java.util.HashMap<>();
    volatile boolean raised;
    private static String number(java.util.List<Tag> tags){
        for(Tag t:tags)if("addr:housenumber".equals(t.key))return t.value;
        return null;
    }
    private void label(Canvas canvas,String text,float x,float y,float scale,double angle){
        if(text==null || text.isEmpty() || text.length()>10)return;
        ArrayList<android.graphics.PointF> same=placed.computeIfAbsent(text,k->new ArrayList<>());
        for(android.graphics.PointF point:same)
            if(Math.hypot(point.x-x,point.y-y)<36*scale)return;
        long key=(((long)Math.floor(x/(23*scale)))<<32) ^ (0xffffffffL & (long)Math.floor(y/(16*scale)));
        if(!occupied.add(key))return;
        same.add(new android.graphics.PointF(x,y));
        labels.setTextAlign(Paint.Align.CENTER);
        labels.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        labels.setTextSize(10*scale);
        canvas.save();
        canvas.rotate((float)-Math.toDegrees(angle),x,y);
        labels.setStrokeWidth(2.4f*scale);
        labels.setStyle(Paint.Style.STROKE);
        labels.setColor(dark?0xff152337:0xfff9f7f4);
        canvas.drawText(text,x,y+3*scale,labels);
        labels.setColor(dark?0xffffffff:0xff232c39);
        labels.setStyle(Paint.Style.FILL);
        canvas.drawText(text,x,y+3*scale,labels);
        canvas.restore();
    }
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path walls = new Path(), roof = new Path();
    private final Path bright=new Path(), shaded=new Path();
    private void drawPlane(Canvas canvas,Path face,int color){
        if(face.isEmpty())return;
        ink.setColor(color);
        canvas.drawPath(face,ink);
        canvas.drawPath(face,edge);
    }
    volatile boolean dark,minimal;
    volatile int pitch=38;
    private final RoadNames names;
    private final java.util.concurrent.atomic.AtomicReference<Runnable> lookup=new java.util.concurrent.atomic.AtomicReference<>();
    BuildingLayer(MapDataStore data) { this.data=data; names=new RoadNames(data); }
    void roads(LatLong current,LatLong next,double heading,java.util.function.BiConsumer<String,String> display){
        lookup.set(()->{
            try{
                String a=names.find(current,heading),lanes=names.laneHint,b=names.find(next);
                String label=b.isEmpty() || b.equals(a)?a:a+"  →  "+b;
                display.accept(lanes.isEmpty()?label:lanes+"\n"+label,b);
            }catch(RuntimeException unavailable){display.accept("","");}
        });
        requestRedraw();
    }

    private Block buildings(Tile tile) {
        Block found=cache.get(tile);
        if (found!=null) return found;
        found=new Block();
        MapReadResult chunk=data.readMapData(tile);
        if (chunk!=null) for (Way way:chunk.ways) {
            for (Tag tag:way.tags) if ("building".equals(tag.key) && !"no".equals(tag.value)) {
                found.ways.add(way);
                break;
            }
        }
        if(chunk!=null)for(PointOfInterest point:chunk.pois)
            if(number(point.tags)!=null)found.addresses.add(point);
        cache.put(tile,found);
        return found;
    }

    static double elevation(java.util.List<Tag> tags){
        double meters=5.8;
        for(Tag tag:tags){
            if("building".equals(tag.key) && meters==5.8){
                switch(tag.value){
                    case "garages":case "garage":case "shed":meters=2.8;break;
                    case "apartments":case "office":meters=10.5;break;
                    case "industrial":case "warehouse":meters=7.5;break;
                }
            }
            if(!"building:levels".equals(tag.key) && !"height".equals(tag.key))continue;
            try {
                double n=Double.parseDouble(tag.value.replace("m","").trim());
                if(!Double.isFinite(n) || n<=0)continue;
                if("height".equals(tag.key))return n;
                meters=n*3;
            }catch(NumberFormatException ignored){}
        }
        return meters;
    }

    @Override public void draw(BoundingBox bounds,byte zoom,org.mapsforge.core.graphics.Canvas graphics,
                              Point origin,Rotation rotation) {
        Runnable read=lookup.getAndSet(null);
        if(read!=null)read.run();
        if (zoom<16 || minimal) return;
        Canvas canvas=AndroidGraphicFactory.getCanvas(graphics);
        int size=displayModel.getTileSize();
        long world=MercatorProjection.getMapSize(zoom,size);
        double angle=Math.toRadians(rotation.degrees);
        boolean tilted=raised;
        double resolution=MercatorProjection.calculateGroundResolution(bounds.getCenterPoint().latitude,world);
        double slope=Math.tan(Math.toRadians(pitch))/resolution;
        double sin=Math.sin(angle),cos=Math.cos(angle);
        HashSet<Way> drawn=new HashSet<>();
        boolean night=dark;
        float scale=size/256f;
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(Math.max(1f,.72f*scale));
        edge.setStrokeJoin(Paint.Join.ROUND);
        occupied.clear();
        placed.clear();
        ArrayList<PointOfInterest> addresses=new ArrayList<>();
        ArrayList<Way> visible=new ArrayList<>();
        for (Tile tile:LayerUtil.getTiles(bounds,zoom,size)) {
            Block block=buildings(tile);
            if(zoom>=17)addresses.addAll(block.addresses);
            if(tilted || zoom>=17)for(Way way:block.ways)
                if(way.latLongs.length>0 && way.latLongs[0].length>=4 && drawn.add(way))visible.add(way);
        }
        // Paint far buildings before those nearer the driver, including after a turn.
        double longitudeScale=Math.cos(Math.toRadians(bounds.getCenterPoint().latitude));
        visible.sort(java.util.Comparator.comparingDouble(w->{
            LatLong v=w.latLongs[0][0];
            return sin*v.longitude*longitudeScale-cos*v.latitude;
        }));
        int sun=night?0xff546f92:0xffbcb6af;
        int shade=night?0xff1a304a:0xff958b82;
        int front=night?0xff2e4969:0xffa89f95;
        for(Way way:visible){
            double height=tilted ? Math.min((zoom>=18?36:24)*scale,elevation(way.tags)*slope) : 0;
            float dx=(float)(-sin*height),dy=(float)(-cos*height);
            roof.rewind();
            roof.setFillType(Path.FillType.EVEN_ODD);
            walls.rewind();
            bright.rewind();
            shaded.rewind();
            for(LatLong[] ring:way.latLongs){
                if(ring.length<4)continue;
                LatLong first=ring[0],end=ring[ring.length-1];
                if(Math.abs(first.latitude-end.latitude)>.000002 ||
                        Math.abs(first.longitude-end.longitude)>.000002)continue;
                double winding=0;
                for(int i=1;i<ring.length;i++)
                    winding+=(ring[i-1].longitude-first.longitude)*(first.latitude-ring[i].latitude)
                            -(ring[i].longitude-first.longitude)*(first.latitude-ring[i-1].latitude);
                float a=0,b=0;
                for(int i=0;i<ring.length;i++){
                    float x=(float)(MercatorProjection.longitudeToPixelX(ring[i].longitude,world)-origin.x);
                    float y=(float)(MercatorProjection.latitudeToPixelY(ring[i].latitude,world)-origin.y);
                    if(i==0)roof.moveTo(x+dx,y+dy);
                    else{
                        roof.lineTo(x+dx,y+dy);
                        double run=(x-a)*cos-(y-b)*sin;
                        double depth=(x-a)*sin+(y-b)*cos;
                        boolean facing=run*winding<0;
                        if(tilted && (ring==way.latLongs[0] ? facing : !facing)){
                            double normal=Math.copySign(1,run)*depth/Math.max(.1,Math.hypot(run,depth));
                            Path face=normal<-.32?bright:normal>.32?shaded:walls;
                            face.moveTo(a,b);face.lineTo(x,y);
                            face.lineTo(x+dx,y+dy);face.lineTo(a+dx,b+dy);face.close();
                        }
                    }
                    a=x;b=y;
                }
                roof.close();
            }
            if(roof.isEmpty())continue;
            roof.computeBounds(boundsRoof,true);
            if(tilted){
                // Soft contact shadow, distinct wall planes and a fine roof rim.
                canvas.save();
                canvas.translate(-dx+(float)(cos*height*.45),-dy-(float)(sin*height*.45));
                ink.setColor(night?0x40020c1b:0x212a2621);
                canvas.drawPath(roof,ink);
                canvas.translate((float)(-cos*height*.22),(float)(sin*height*.22));
                ink.setColor(night?0x78020c1b:0x372a2621);
                canvas.drawPath(roof,ink);
                canvas.restore();
                edge.setColor(night?0xff152942:0xff857e75);
                drawPlane(canvas,walls,front);
                drawPlane(canvas,bright,sun);
                drawPlane(canvas,shaded,shade);
                edge.setColor(night?0xffa4bdd4:0xff9a938b);
                drawPlane(canvas,roof,night?0xff607996:0xffddd8d1);
            }
            if(zoom>=17)label(canvas,number(way.tags),boundsRoof.centerX(),boundsRoof.centerY(),scale,angle);
        }
        for(PointOfInterest point:addresses){
            float x=(float)(MercatorProjection.longitudeToPixelX(point.position.longitude,world)-origin.x);
            float y=(float)(MercatorProjection.latitudeToPixelY(point.position.latitude,world)-origin.y);
            label(canvas,number(point.tags),x,y,scale,angle);
        }
    }
}
