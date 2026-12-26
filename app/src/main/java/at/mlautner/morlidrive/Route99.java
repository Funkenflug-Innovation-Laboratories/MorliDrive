package at.mlautner.morlidrive;

import android.app.*;
import android.content.ClipData;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.mapsforge.core.model.*;
import org.mapsforge.core.util.LatLongUtils;
import org.mapsforge.map.android.view.MapView;

final class Route99 {
    static LatLong snap(LocalRoute r,Guidance g,TripEngine.Fix f,double heading){
        if(g==null || g.gap>Math.min(14,f.accuracy+4) || f.accuracy>20 || f.kmh<6 || !Double.isFinite(heading))return null;
        RouteMotion m=new RouteMotion(r,g.traveled,f.kmh,f.mono);
        if(Math.abs(MapScene.arc((float)heading,(float)m.heading))>32)return null;
        return new LatLong(m.fix.lat,m.fix.lon);
    }
    static String side(LocalRoute r,LatLong target){
        int i=r.lat.length-1,j=i-1;
        while(j>0 && r.meters[i]-r.meters[j]<12)j--;
        double x=Math.cos(Math.toRadians(target.latitude))*111195,y=111195;
        double dx=(r.lon[i]-r.lon[j])*x,dy=(r.lat[i]-r.lat[j])*y;
        double a=(target.longitude-r.lon[i])*x,b=(target.latitude-r.lat[i])*y;
        double length=Math.hypot(dx,dy);
        if(length<5 || Math.hypot(a,b)>45 || Math.abs(dx*a+dy*b)>length*15)return "";
        double offset=(dx*b-dy*a)/length;
        return Math.abs(offset)<5?"":offset>0?"Ziel vermutlich links":"Ziel vermutlich rechts";
    }
    static String compare(LocalRoute a,LocalRoute b){
        double km=(b.meters[b.lat.length-1]-a.meters[a.lat.length-1])/1000;
        long min=(long)Math.ceil(b.seconds/60)-(long)Math.ceil(a.seconds/60);
        return Garage.fmt("Mint gegenüber Orange  ·  %+.1f km  ·  %+d min  ·  Strecke antippen",km,min);
    }
    static void overview(MapView map,LocalRoute r,TripEngine.Fix fix){
        int start=fix==null?0:Math.max(0,Guidance.at(r,fix).segment-1);
        List<LatLong> points=new ArrayList<>();
        for(int i=start;i<r.lat.length;i++)points.add(new LatLong(r.lat[i],r.lon[i]));
        BoundingBox bounds=new BoundingBox(points);
        int padding=new DriveUi(map.getContext()).dp(80);
        Dimension size=new Dimension(Math.max(1,map.getWidth()-padding),Math.max(1,map.getHeight()-padding));
        int zoom=LatLongUtils.zoomForBounds(size,bounds,map.getModel().displayModel.getTileSize());
        map.getModel().mapViewPosition.setMapPosition(new MapPosition(bounds.getCenterPoint(),(byte)Math.max(1,Math.min(18,zoom))),false);
    }
    static void reorder(Activity a,Itinerary plan,Runnable done){
        DriveUi ui=new DriveUi(a);
        LinearLayout box=ui.column();
        List<double[]> list=new ArrayList<>(plan.via);
        class Rows {
            void fill(){
                box.removeAllViews();
                for(int i=0;i<list.size();i++){
                    int pos=i;
                    double[] p=list.get(i);
                    Button b=ui.button(String.format(Locale.ROOT,"≡  %d · %d min · %.5f, %.5f",i+1,StopTime.minutes(p),p[0],p[1]),DriveUi.BLUE,false,()->{});
                    b.setOnLongClickListener(v->v.startDragAndDrop(ClipData.newPlainText("Stopp",""),new View.DragShadowBuilder(v),p,0));
                    b.setOnDragListener((v,e)->{
                        if(!list.contains(e.getLocalState()))return false;
                        switch(e.getAction()){
                            case DragEvent.ACTION_DRAG_ENTERED:v.setAlpha(.5f);break;
                            case DragEvent.ACTION_DROP:
                                list.add(pos,list.remove(list.indexOf(e.getLocalState())));box.post(this::fill);break;
                            default:v.setAlpha(1);
                        }
                        return true;
                    });
                    ui.add(box,b);
                }
            }
        }
        new Rows().fill();
        new DriveDialog(a).setTitle("Stopp halten und verschieben").setView(ui.scroll(box))
          .setPositiveButton("Übernehmen",(d,i)->{
              if(DriveService.driving && (DriveService.latest==null || DriveService.latest.kmh>3))return;
              plan.via.clear();plan.via.addAll(list);done.run();
          }).setNegativeButton("Zurück",null).show();
    }
}
