package at.mlautner.morlidrive;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import org.mapsforge.core.model.*;
import org.mapsforge.core.util.MercatorProjection;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.layer.Layer;

/** Color the approach and exit of a maneuver along the actual road geometry. */
final class JunctionLayer extends Layer {
    enum Kind {
        LEFT(0xffff5298,"↰"), RIGHT(0xff32ebbc,"↱"), ROUND(0xffbf93ff,"⟳"),
        UTURN(0xffff7359,"↶"), STRAIGHT(0xfff6e980,"↑");
        final int color;
        final String symbol;
        Kind(int color,String symbol){this.color=color;this.symbol=symbol;}
        static Kind of(String text){
            String key=text.toLowerCase(Locale.GERMAN);
            if(key.contains("kreisverkehr"))return ROUND;
            if(key.contains("links"))return LEFT;
            if(key.contains("rechts"))return RIGHT;
            if(key.contains("wenden"))return UTURN;
            return STRAIGHT;
        }
    }

    volatile int first;
    private static final class Bend {
        final int index;
        final Kind kind;
        final LatLong center;
        final ArrayList<LatLong> line=new ArrayList<>();
        Bend(LocalRoute r,int index,String label) {
            kind=Kind.of(label);
            this.index=index;
            center=new LatLong(r.lat[index],r.lon[index]);
            int a=index,b=index;
            double low=r.meters[index]-19,high=r.meters[index]+15;
            while(a>0 && r.meters[a-1]>=low)a--;
            while(b<r.lat.length-1 && r.meters[b+1]<=high)b++;
            if(a>0)line.add(between(r,a-1,low));
            for(int i=a;i<=b;i++)line.add(new LatLong(r.lat[i],r.lon[i]));
            if(b+1<r.lat.length)line.add(between(r,b,high));
        }
        private LatLong between(LocalRoute r,int i,double at){
            double t=(at-r.meters[i])/(r.meters[i+1]-r.meters[i]);
            return new LatLong(r.lat[i]+t*(r.lat[i+1]-r.lat[i]),r.lon[i]+t*(r.lon[i+1]-r.lon[i]));
        }
    }

    private final boolean planning;
    JunctionLayer(){this(false);}
    JunctionLayer(boolean planning){this.planning=planning;}
    private volatile Itinerary markers=new Itinerary();
    void markers(Itinerary plan){
        Itinerary copy=new Itinerary();copy.via.addAll(plan.via);copy.avoid.addAll(plan.avoid);
        markers=copy;
        requestRedraw();
    }
    private volatile ArrayList<Bend> bends=new ArrayList<>();
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();

    void update(LocalRoute r){
        ArrayList<Bend> list=new ArrayList<>();
        if(r!=null)for(Map.Entry<Integer,String> e:r.turns.entrySet()){
            int i=e.getKey();
            if(i>0 && i<r.lat.length-1)list.add(new Bend(r,i,e.getValue()));
        }
        bends=list;markers=r==null?new Itinerary():new Itinerary(r);
    }

    @Override public void draw(BoundingBox bounds,byte zoom,org.mapsforge.core.graphics.Canvas graphics,
                              Point origin,Rotation rotation) {
        if(zoom<9 && !planning)return;
        Canvas c=AndroidGraphicFactory.getCanvas(graphics);
        int size=displayModel.getTileSize();
        long world=MercatorProjection.getMapSize(zoom,size);
        float s=size/256f;
        pen.setStrokeJoin(Paint.Join.ROUND);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setTextAlign(Paint.Align.CENTER);
        pen.setTypeface(Typeface.DEFAULT_BOLD);
        pen.setTextSize(15*s);
        if(zoom>=14)for(Bend b:bends){
            if(b.index<first)continue;
            if(!bounds.contains(b.center))continue;
            path.rewind();
            for(LatLong point:b.line){
                float x=(float)(MercatorProjection.longitudeToPixelX(point.longitude,world)-origin.x);
                float y=(float)(MercatorProjection.latitudeToPixelY(point.latitude,world)-origin.y);
                if(point==b.line.get(0))path.moveTo(x,y);else path.lineTo(x,y);
            }
            pen.setStyle(Paint.Style.STROKE);
            pen.setColor(0xff161827);
            pen.setStrokeWidth(9*s);c.drawPath(path,pen);
            pen.setColor(b.kind.color);
            pen.setStrokeWidth(6*s);c.drawPath(path,pen);
            if(zoom<16)continue;
            float x=(float)(MercatorProjection.longitudeToPixelX(b.center.longitude,world)-origin.x);
            float y=(float)(MercatorProjection.latitudeToPixelY(b.center.latitude,world)-origin.y);
            c.save();
            c.rotate(-rotation.degrees,x,y);
            pen.setStyle(Paint.Style.FILL);
            pen.setColor(0xff161827);c.drawCircle(x,y,11*s,pen);
            pen.setColor(b.kind.color);c.drawCircle(x,y,9.5f*s,pen);
            pen.setColor(0xff111422);
            c.drawText(b.kind.symbol,x,y+5*s,pen);
            c.restore();
        }
        Itinerary plan=markers;
        for(boolean blocked:new boolean[]{false,true}){
            int index=0;
            for(double[] p:blocked?plan.avoid:plan.via){
                index++;
                float x=(float)(MercatorProjection.longitudeToPixelX(p[1],world)-origin.x);
                float y=(float)(MercatorProjection.latitudeToPixelY(p[0],world)-origin.y);
                c.save();c.rotate(-rotation.degrees,x,y);
                pen.setStyle(Paint.Style.FILL);
                if(blocked){
                    float radius=(float)(80/MercatorProjection.calculateGroundResolution(p[0],world));
                    pen.setColor(0x55ff3051);c.drawCircle(x,y,radius,pen);
                    pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(2*s);
                    pen.setColor(0xfffc5267);c.drawCircle(x,y,radius,pen);
                    pen.setStyle(Paint.Style.FILL);
                }
                pen.setColor(0xff101f36);c.drawCircle(x,y,13*s,pen);
                pen.setColor(blocked?0xffff5061:0xff68e4c2);c.drawCircle(x,y,11*s,pen);
                pen.setColor(0xff071626);c.drawText(blocked?"×":Integer.toString(index),x,y+5*s,pen);
                c.restore();
            }
        }
    }
}
