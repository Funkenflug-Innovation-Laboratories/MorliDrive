package at.mlautner.morlidrive;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.InflaterInputStream;

/** Look up explicitly mapped limits without starting a route. Only the worker reads tiles. */
final class SpeedLimits {
    static final String ASSET="austria.limits";
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static SpeedLimits index;
    private static TripEngine.Fix requested;
    private static volatile Result last;
    private static final class Result {
        final TripEngine.Fix fix;
        final int limit;
        Result(TripEngine.Fix f,int l){fix=f;limit=l;}
    }
    static void request(Context c,TripEngine.Fix f,long now){
        if(f==requested || Navigator.stale(f,now) || f.accuracy>18)return;
        Context app=c.getApplicationContext();
        requested=f;
        worker.execute(()->{
            try{
                if(index==null){
                    try(AssetFileDescriptor asset=app.getAssets().openFd(ASSET);
                        FileInputStream in=asset.createInputStream()){
                        index=new SpeedLimits(in.getChannel().map(FileChannel.MapMode.READ_ONLY,
                                asset.getStartOffset(),asset.getLength()));
                    }
                }
                last=new Result(f,index.lookup(f));
            }catch(IOException | RuntimeException unavailable){last=null;}
        });
    }
    static int current(TripEngine.Fix f,long now){
        if(Navigator.stale(f,now) || f.accuracy>18)return 0;
        RouteOverlay.Trip trip=RouteOverlay.active;
        if(trip!=null && trip.lastFix==f.mono && trip.off==0 && trip.guidance!=null && trip.estimate==null &&
                trip.guidance.limit>0)return trip.guidance.limit;
        Result result=last;
        if(result==null || now-result.fix.mono>2500 || TripEngine.meters(result.fix,f)>12)return 0;
        return result.limit;
    }

    private final ByteBuffer file;
    private final int count;
    private final LinkedHashMap<Integer,byte[]> cache=new LinkedHashMap<Integer,byte[]>(32,.75f,true){
        protected boolean removeEldestEntry(Map.Entry<Integer,byte[]> e){return size()>16;}
    };
    SpeedLimits(ByteBuffer buf)throws IOException{
        file=buf;
        if(buf.getInt(0)!=0x53464c31)throw new IOException("Tempolimit-Daten fehlen");
        count=buf.getInt(14);
    }
    private byte[] tile(int i,int j)throws IOException{
        int key=i<<16 | j&65535;
        byte[] data=cache.get(key);
        if(data!=null)return data;
        int low=0,high=count-1;
        while(low<=high){
            int mid=(low+high)>>>1,at=18+12*mid;
            int k=file.getInt(at);
            if(k<key){low=mid+1;continue;}
            if(k>key){high=mid-1;continue;}
            byte[] compressed=new byte[file.getInt(at+8)];
            file.position(file.getInt(at+4));file.get(compressed);
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            try(InputStream input=new InflaterInputStream(new ByteArrayInputStream(compressed))){
                byte[] temp=new byte[4096];
                for(int n;(n=input.read(temp))>0;)out.write(temp,0,n);
            }
            data=out.toByteArray();cache.put(key,data);return data;
        }
        return null;
    }
    int lookup(TripEngine.Fix f)throws IOException{
        if(!f.valid() || f.accuracy>18)return 0;
        double scale=Math.cos(Math.toRadians(f.lat)),best=Math.min(15,Math.max(7,f.accuracy+4));
        int cy=(int)Math.floor(f.lat*100),cx=(int)Math.floor(f.lon*100),value=0;
        double dir=f.kmh>=5?Math.toRadians(f.measuredCourse):Double.NaN;
        double sin=Math.sin(dir),cos=Math.cos(dir);
        boolean foundSegment=false;
        double other=Double.MAX_VALUE;
        for(int i=cy-1;i<=cy+1;i++)for(int j=cx-1;j<=cx+1;j++){
            byte[] data=tile(i,j);
            if(data==null)continue;
            ByteBuffer tile=ByteBuffer.wrap(data);
            double lat=f.lat*1e6-i*10000,lon=f.lon*1e6-j*10000;
            while(tile.remaining()>=10){
                double y=(tile.getShort()-lat)*.111195,x=(tile.getShort()-lon)*scale*.111195;
                double dy=(tile.getShort()-lat)*.111195-y,dx=(tile.getShort()-lon)*scale*.111195-x;
                int forward=tile.get()&255,reverse=tile.get()&255;
                double length=dx*dx+dy*dy;
                if(length<.01)continue;
                double p=Math.min(1,Math.max(0,-(x*dx+y*dy)/length));
                double dist=Math.hypot(x+p*dx,y+p*dy);
                if(dist>best+5)continue;
                double projection=(sin*dx+cos*dy)/Math.sqrt(length);
                if(Math.abs(projection)<.77)continue;
                int limit=Double.isFinite(projection)?(projection>0?forward:reverse):forward==reverse?forward:0;
                if(dist<best){
                    if(limit!=value && foundSegment)other=best;
                    value=limit;best=dist;foundSegment=true;
                }else if(limit!=value)other=Math.min(other,dist);
            }
        }
        return other-best<Math.max(3,Math.min(5,f.accuracy*.5))?0:value;
    }
}
