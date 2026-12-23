package at.mlautner.morlidrive;

import android.content.Context;
import android.text.*;
import android.text.style.ForegroundColorSpan;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Keyed by directed OSM edges, independent of display tiles and GPS drift. */
final class LaneIndex {
    static final String ASSET="austria.lanes.bin";
    static volatile LaneIndex current;
    private static boolean loading;
    final String date;
    static final class Edge {
        final int a,b,c,d;
        final boolean exit,fast;
        final String value;
        Edge(String line){
            String[] p=line.split(" ",7);
            exit=p[0].equals("E");
            a=Integer.parseInt(p[1]); b=Integer.parseInt(p[2]);
            c=Integer.parseInt(p[3]); d=Integer.parseInt(p[4]);
            fast=p[5].equals("1"); value=p[6];
        }
    }
    private final Map<Long,List<Edge>> cells=new HashMap<>();
    private static long key(int x,int y){return ((long)x<<32) | (y&0xffffffffL);}
    LaneIndex(InputStream stream)throws IOException{
        try(BufferedReader in=new BufferedReader(new InputStreamReader(new GZIPInputStream(stream),"UTF-8"))){
            String[] header=in.readLine().split(" ");
            date=header[0];
            int count=Integer.parseInt(header[1]);
            for(int i=0;i<count;i++){
                Edge e=new Edge(in.readLine());
                cells.computeIfAbsent(key(e.a,e.b),k->new ArrayList<>()).add(e);
            }
        }
    }
    static synchronized void load(Context c){
        if(loading || current!=null)return;
        loading=true;
        Context app=c.getApplicationContext();
        new Thread(()->{
            try{current=new LaneIndex(app.getAssets().open(ASSET));}
            catch(IOException | RuntimeException missing){current=null;}
        },"Spurdaten").start();
    }
    Edge find(LocalRoute r,int i,boolean exit){
        if(i<0 || i+1>=r.lat.length)return null;
        int a=micro(r.lat[i]),b=micro(r.lon[i]),c=micro(r.lat[i+1]),d=micro(r.lon[i+1]);
        Edge hit=null;
        for(int x=a-1;x<=a+1;x++)for(int y=b-1;y<=b+1;y++){
            List<Edge> candidates=cells.get(key(x,y));
            if(candidates==null)continue;
            for(Edge e:candidates){
                if(e.exit!=exit || Math.abs(c-e.c)>1 || Math.abs(d-e.d)>1)continue;
                if(hit!=null && !hit.value.equals(e.value))return null;
                hit=e;
            }
        }
        return hit;
    }
    private static int micro(double v){return (int)Math.round(v*1e6);}

    static SpannableStringBuilder arrows(String raw,String action){
        return arrows(raw,action,false);
    }

    // Only a matched outgoing ramp can justify a partial display.
    // Unmarked lanes stay unknown and are never interpreted as straight.
    static SpannableStringBuilder arrows(String raw,String action,boolean ramp){
        String symbols=RoadNames.arrows(raw);
        if(symbols.isEmpty() && ramp && raw!=null && raw.length()<=160 &&
                (action.startsWith("Ausfahrt") || action.startsWith("Leicht"))){
            String[] parts=raw.split("[|]",-1);
            if(parts.length<2 || parts.length>8)return null;
            List<String> icons=new ArrayList<>();
            for(String part:parts){
                if(part.equals("none") || part.isEmpty()){icons.add("·");continue;}
                String icon=RoadNames.laneSymbol(part);
                if(icon.isEmpty())return null;
                icons.add(icon);
            }
            symbols=String.join("  │  ",icons);
        }
        if(symbols.isEmpty() || action.startsWith("Kreisverkehr"))return null;
        String suffix=action.contains("links") || action.startsWith("Links")?"left":
                action.contains("rechts") || action.startsWith("Rechts")?"right":
                action.equals("Geradeaus")?"through":action.equals("Wenden")?"reverse":"";
        if(suffix.isEmpty())return null;
        String[] lanes=raw.split("[|]",-1),icons=symbols.split("  │  ");
        if(lanes.length!=icons.length || lanes.length>8)return null;
        Set<String> options=new HashSet<>();
        for(String lane:lanes)for(String turn:lane.split(";")){
            if(turn.equals(suffix) || turn.equals("slight_"+suffix) || turn.equals("sharp_"+suffix))options.add(turn);
        }
        if(options.isEmpty())return null;
        String preferred=action.startsWith("Scharf")?"sharp_"+suffix:
                action.startsWith("Leicht")||action.endsWith("halten")||action.startsWith("Ausfahrt")?"slight_"+suffix:suffix;
        if(!options.contains(preferred)){
            if(options.size()!=1 || !options.contains(suffix))return null;
            preferred=suffix;
        }
        SpannableStringBuilder out=new SpannableStringBuilder();
        for(int i=0;i<lanes.length;i++){
            boolean match=Arrays.asList(lanes[i].split(";")).contains(preferred);
            if(i>0)out.append("  │  ");
            out.append(icons[i],new ForegroundColorSpan(match?0xff58ffb4:0xffa4b4c6),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return out;
    }
}
