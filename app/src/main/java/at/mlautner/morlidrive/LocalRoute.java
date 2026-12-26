package at.mlautner.morlidrive;
import btools.router.*;
import java.util.*;
import java.io.*;

final class LocalRoute {
    final double[] lat, lon, meters, times;
    final int[] limits;
    final boolean[] tunnels;
    final boolean shortMode;
    final Map<Integer,String> streets=new HashMap<>();
    List<double[]> via=Collections.emptyList(),avoid=Collections.emptyList();
    int[] viaIndices=new int[0];
    int passed;
    StopTime pause=StopTime.NONE;
    int pauseMinutes(){return StopTime.planned(via,passed);}
    int totalMinutes(){return (int)Math.ceil(seconds/60.0)+pauseMinutes();}
    List<double[]> remaining(){return new ArrayList<>(via.subList(passed,via.size()));}
    boolean visit(double lat,double lon){return visit(lat,lon,System.currentTimeMillis());}
    boolean visit(double lat,double lon,long now){
        boolean changed=false;
        if(pause!=StopTime.NONE){
            if(!pause.finished(now,lat,lon))return false;
            pause=StopTime.NONE;changed=true;
        }
        if(passed<via.size()){
            double[] p=via.get(passed);
            int i=viaIndices[passed];
            if(distance(lat,lon,p[0],p[1])<35 || distance(lat,lon,this.lat[i],this.lon[i])<30){
                pause=StopTime.start(StopTime.minutes(p),now,lat,lon);
                passed++;return true;
            }
        }
        return changed;
    }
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
        return route(dir,a,b,c,d,shortMode,Collections.emptyList(),Collections.emptyList());
    }
    static synchronized LocalRoute route(File dir,double a,double b,double c,double d,boolean shortMode,List<double[]> stops,List<double[]> blocks)throws IOException{
        for(String file:new String[]{cell(a,b),cell(c,d)})
            if(!new File(dir,file).isFile()) throw new IOException("Straßennetz fehlt · "+file);
        RoutingContext ctx=new RoutingContext();
        ctx.localFunction=new File(dir,"car-vario.brf").getAbsolutePath();
        ctx.keyValues=new HashMap<>();
        ctx.keyValues.put("vmax","130");
        ctx.keyValues.put("distance_bias",shortMode?"12":"0");
        ctx.turnInstructionMode=3;
        ctx.memoryclass=Math.max(32,Math.min(128,(int)(Runtime.getRuntime().maxMemory()/2097152)));
        List<OsmNodeNamed> waypoints=new ArrayList<>();
        waypoints.add(point("from",a,b));
        for(double[] via:stops)waypoints.add(point("via"+waypoints.size(),via[0],via[1]));
        waypoints.add(point("to",c,d));
        if(!blocks.isEmpty()){
            ctx.nogopoints=new ArrayList<>();
            for(double[] p:blocks){
                for(OsmNodeNamed node:waypoints)
                    if(distance(node.ilat/1e6-90,node.ilon/1e6-180,p[0],p[1])<85)
                        throw new IOException("Sperre zu nah an Start oder Ziel");
                OsmNodeNamed block=point("nogo80",p[0],p[1]);
                block.isNogo=true;block.radius=80;block.nogoWeight=Double.NaN;
                ctx.nogopoints.add(block);
            }
            RoutingContext.prepareNogoPoints(ctx.nogopoints);
        }
        RoutingEngine e=new RoutingEngine(null,null,dir,waypoints,ctx);
        e.quite=true;
        e.doRun(60000);
        OsmTrack t=e.getFoundTrack();
        if(e.getErrorMessage()!=null || t==null || t.nodes.size()<2) throw new IOException(e.getErrorMessage()==null?"Keine Route gefunden":e.getErrorMessage());
        LocalRoute r=new LocalRoute(t,shortMode);
        r.via=new ArrayList<>(stops);r.avoid=new ArrayList<>(blocks);
        r.viaIndices=new int[stops.size()];
        int start=0;
        for(int i=0;i<stops.size();i++){
            double[] stop=stops.get(i);
            double best=Double.MAX_VALUE;
            for(int j=start;j<r.lat.length;j++){
                double gap=distance(stop[0],stop[1],r.lat[j],r.lon[j]);
                if(gap<best){best=gap;r.viaIndices[i]=j;}
            }
            start=r.viaIndices[i];
        }
        return r;
    }
    LocalRoute(OsmTrack t,boolean shortMode){
        this.shortMode=shortMode;
        int n=t.nodes.size();
        times=new double[n];limits=new int[n];tunnels=new boolean[n];
        lat=new double[n];lon=new double[n];meters=new double[n];
        for(int i=0;i<n;i++){
            OsmPathElement p=t.nodes.get(i);
            times[i]=p.getTime();limits[i]=Hints.speedLimit(p);tunnels[i]=Hints.tunnel(p);
            lat[i]=p.getILat()/1e6-90; lon[i]=p.getILon()/1e6-180;
            if(i>0) meters[i]=meters[i-1]+distance(lat[i],lon[i],lat[i-1],lon[i-1]);
        }
        turns=new TreeMap<>(Hints.read(t));seconds=t.nodes.get(n-1).getTime();
    }
    static double distance(double a,double b,double c,double d){
        return 111195*Math.hypot(a-c,(b-d)*Math.cos(Math.toRadians((a+c)/2)));
    }
}
