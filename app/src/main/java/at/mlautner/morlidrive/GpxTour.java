package at.mlautner.morlidrive;

import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import org.mapsforge.core.model.LatLong;
import java.io.*;
import java.util.*;

final class GpxTour {
    final List<LatLong> points=new ArrayList<>();
    final boolean route;
    double meters;
    GpxTour(boolean route){this.route=route;}
    String label(){
        return String.format(Locale.GERMAN,"%s · %.1f km · %d Punkte",route?"Route":"Track",meters/1000,points.size());
    }
    void add(LatLong point){
        if(!points.isEmpty()){
            double d=distance(points.get(points.size()-1),point);
            if(d<1)return;
            meters+=d;
        }
        points.add(point);
    }
    static double distance(LatLong a,LatLong b){
        return LocalRoute.distance(a.latitude,a.longitude,b.latitude,b.longitude);
    }
    static List<GpxTour> parse(InputStream input)throws Exception{
        // Limit input before parsing, including large comments or extension fields.
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        byte[] buf=new byte[16384];
        for(int n;(n=input.read(buf))!=-1;){
            if(data.size()+n>12*1024*1024)throw new IOException("Über 12 MB");
            data.write(buf,0,n);
        }
        XmlPullParser xml=Xml.newPullParser();
        xml.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false);
        xml.setInput(new ByteArrayInputStream(data.toByteArray()),null);
        List<GpxTour> result=new ArrayList<>();
        GpxTour current=null;
        int depth=0,total=0;
        boolean track=false;
        for(int event;(event=xml.nextToken())!=XmlPullParser.END_DOCUMENT;){
            if(event==XmlPullParser.DOCDECL || xml.getDepth()>48)throw new IOException();
            String tag=xml.getName();
            int level=xml.getDepth();
            if(event==XmlPullParser.END_TAG){
                if(level==depth && current!=null){
                    if(current.points.size()>1){
                        if(result.size()>=100)throw new IOException();
                        result.add(current);
                    }
                    current=null;
                }
                if(level==2)track=false;
            }
            if(event!=XmlPullParser.START_TAG)continue;
            if(level==1 && !"gpx".equals(tag))throw new IOException();
            if(level==2)track="trk".equals(tag);
            if((level==2 && "rte".equals(tag)) || (level==3 && track && "trkseg".equals(tag))){
                current=new GpxTour(level==2);depth=level;
            }else if(current!=null && level==depth+1 && (current.route?"rtept":"trkpt").equals(tag)){
                double lat=Double.parseDouble(xml.getAttributeValue(null,"lat"));
                double lon=Double.parseDouble(xml.getAttributeValue(null,"lon"));
                if(!(Math.abs(lat)<=90 && Math.abs(lon)<=180) || ++total>100000)throw new IOException();
                current.add(new LatLong(lat,lon));
            }
        }
        if(result.isEmpty())throw new IOException();
        return result;
    }

    // Keep endpoints and successively preserve the largest deviation from each chord.
    // Using traveled distance also preserves out-and-back legs and closed loops.
    List<LatLong> anchors(){
        int last=points.size()-1;
        double[] along=new double[last+1];
        for(int i=1;i<=last;i++)along[i]=along[i-1]+distance(points.get(i-1),points.get(i));
        ArrayList<Integer> indices=new ArrayList<>(Arrays.asList(0,last));
        if(last>1 && distance(points.get(0),points.get(last))<35){
            int half=1;
            for(int i=2;i<last;i++)
                if(Math.abs(along[i]-meters/2)<Math.abs(along[half]-meters/2))half=i;
            indices.add(1,half);
        }
        while(indices.size()<13 && indices.size()<points.size()){
            double max=0;int best=-1;
            for(int j=1;j<indices.size();j++){
                int start=indices.get(j-1),end=indices.get(j);
                LatLong a=points.get(start),b=points.get(end);
                double scale=Math.cos(Math.toRadians(a.latitude));
                for(int i=start+1;i<end;i++){
                    double ratio=(along[i]-along[start])/(along[end]-along[start]);
                    LatLong p=points.get(i);
                    double dx=(p.longitude-a.longitude-ratio*(b.longitude-a.longitude))*scale;
                    double dy=p.latitude-a.latitude-ratio*(b.latitude-a.latitude);
                    double error=111200*Math.hypot(dx,dy);
                    if(route && points.size()<=13)error+=1;
                    if(error>max){max=error;best=i;}
                }
            }
            if(best<0 || (!route && max<25 && indices.size()>2))break;
            indices.add(best);Collections.sort(indices);
        }
        List<LatLong> out=new ArrayList<>();
        for(int index:indices)out.add(points.get(index));
        return out;
    }
}
