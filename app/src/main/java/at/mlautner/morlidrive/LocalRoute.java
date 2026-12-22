package at.mlautner.morlidrive;
import btools.router.*;
import java.util.*;
import java.io.*;

final class LocalRoute {
    final double[] lat, lon, meters, times;
    final int[] limits;
    final boolean shortMode;
    final TreeMap<Integer,String> turns;
    final float seconds;
    static String cell(double lat,double lon){
        int x=5*(int)Math.floor(lon/5),y=5*(int)Math.floor(lat/5);
        return (x<0?"W":"E")+Math.abs(x)+"_"+(y<0?"S":"N")+Math.abs(y)+".rd5";
    }
    private static OsmNodeNamed point(String name,double lat,double lon){
        OsmNodeNamed n=new OsmNodeNamed();
        n.name=name; n.ilon=(int)Math.round((lon+180)*1e6); n.ilat=(int)Math.round((lat+90)*1e6);
        return n;
    }
    static synchronized LocalRoute route(File dir,double a,double b,double c,double d) throws IOException {
        return route(dir,a,b,c,d,false);
    }
    static synchronized LocalRoute route(File dir,double a,double b,double c,double d,boolean shortMode) throws IOException {
        for(String file:new String[]{cell(a,b),cell(c,d)})
            if(!new File(dir,file).isFile()) throw new IOException("Straßennetz fehlt · "+file);
        RoutingContext ctx=new RoutingContext();
        ctx.localFunction=new File(dir,"car-vario.brf").getAbsolutePath();
        ctx.keyValues=new HashMap<>();
        ctx.keyValues.put("vmax","130");
        ctx.keyValues.put("distance_bias",shortMode?"12":"0");
        ctx.turnInstructionMode=3;
        ctx.memoryclass=Math.max(32,Math.min(128,(int)(Runtime.getRuntime().maxMemory()/2097152)));
        RoutingEngine e=new RoutingEngine(null,null,dir,new ArrayList<>(Arrays.asList(point("from",a,b),point("to",c,d))),ctx);
        e.quite=true;
        e.doRun(60000);
        OsmTrack t=e.getFoundTrack();
        if(e.getErrorMessage()!=null || t==null || t.nodes.size()<2) throw new IOException(e.getErrorMessage()==null?"Keine Route gefunden":e.getErrorMessage());
        return new LocalRoute(t,shortMode);
    }
    LocalRoute(OsmTrack t,boolean shortMode){
        this.shortMode=shortMode;
        int n=t.nodes.size();
        times=new double[n];limits=new int[n];
        lat=new double[n];lon=new double[n];meters=new double[n];
        for(int i=0;i<n;i++){
            OsmPathElement p=t.nodes.get(i);
            times[i]=p.getTime();limits[i]=Hints.speedLimit(p);
            lat[i]=p.getILat()/1e6-90; lon[i]=p.getILon()/1e6-180;
            if(i>0) meters[i]=meters[i-1]+distance(lat[i],lon[i],lat[i-1],lon[i-1]);
        }
        turns=new TreeMap<>(Hints.read(t));seconds=t.nodes.get(n-1).getTime();
    }
    static double distance(double a,double b,double c,double d){
        return 111195*Math.hypot(a-c,(b-d)*Math.cos(Math.toRadians((a+c)/2)));
    }
}
