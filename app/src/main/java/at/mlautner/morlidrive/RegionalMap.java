package at.mlautner.morlidrive;

import java.io.*;
import java.net.HttpURLConnection;
import java.nio.ByteBuffer;
import java.util.*;
import org.mapsforge.core.model.BoundingBox;
import static org.mapsforge.core.util.MercatorProjection.*;

/** Crops Mapsforge v5 block rows. The compressed tile payloads remain unchanged. */
final class RegionalMap {
    static final String COUNTRY="europe/austria.map";
    static final Map<String,BoundingBox> STATES=new LinkedHashMap<>();
    static {
        STATES.put("Burgenland",new BoundingBox(46.80,15.95,48.15,17.18));
        STATES.put("Kärnten",new BoundingBox(46.35,12.62,47.16,15.11));
        STATES.put("Niederösterreich",new BoundingBox(47.39,14.43,49.05,17.18));
        STATES.put("Oberösterreich",new BoundingBox(47.43,12.70,48.81,15.02));
        STATES.put("Salzburg",new BoundingBox(46.92,12.05,48.06,14.05));
        STATES.put("Steiermark",new BoundingBox(46.56,13.50,47.88,16.18));
        STATES.put("Tirol",new BoundingBox(46.62,10.06,47.77,12.99));
        STATES.put("Vorarlberg",new BoundingBox(46.82,9.48,47.62,10.27));
        STATES.put("Wien",new BoundingBox(48.10,16.16,48.34,16.60));
    }
    static String filename(String state) { return "at_"+state+".map"; }

    interface Source { byte[] read(long offset,int length) throws IOException; }

    static final class Remote implements Source {
        private String etag;
        @Override public byte[] read(long offset,int length) throws IOException {
            if (MapPacks.cancel) throw new IOException("Abgebrochen");
            HttpURLConnection c=MapPacks.open(MapPacks.MAP+COUNTRY);
            long last=offset+length-1;
            c.setRequestProperty("Range","bytes="+offset+"-"+last);
            if (etag!=null) c.setRequestProperty("If-Range",etag);
            try {
                if (c.getResponseCode()!=206 || !String.valueOf(c.getHeaderField("Content-Range"))
                        .startsWith("bytes "+offset+"-"+last+"/"))
                    throw new IOException("Teilabruf nicht verfügbar");
                String version=c.getHeaderField("ETag");
                if (version==null || etag!=null && !etag.equals(version)) throw new IOException("Kartenstand geändert");
                etag=version;
                byte[] bytes=new byte[length];
                try (DataInputStream in=new DataInputStream(c.getInputStream())) { in.readFully(bytes); }
                return bytes;
            } finally { c.disconnect(); }
        }
    }

    private static long pointer(byte[] bytes,int i) {
        long value=0;
        for (int j=0;j<5;j++) value=(value<<8)|(bytes[i*5+j]&255L);
        return value;
    }
    private static void check(boolean valid)throws IOException {
        if (!valid) throw new IOException("Unbekanntes Kartenformat");
    }

    static void extract(Source source,File target,String state)throws IOException {
        BoundingBox box=STATES.get(state);
        check(box!=null);
        ByteBuffer h=ByteBuffer.wrap(source.read(0,32768));
        int end=24+h.getInt(20);
        check(h.get(62)==8 && h.getInt(24)==5 && end>150 && end<=h.capacity() && (h.get(71)&128)==0);
        int start=-1;
        for(int n=1;n<=8;n++){
            int candidate=end-19*n;
            if(candidate>70 && h.get(candidate-1)==n && h.getLong(candidate+3)==end){start=candidate;break;}
        }
        check(start>70);
        int[] old={h.getInt(44),h.getInt(48),h.getInt(52),h.getInt(56)};
        int[] cut={Math.max(old[0],(int)Math.round(box.minLatitude*1e6)),
                Math.max(old[1],(int)Math.round(box.minLongitude*1e6)),
                Math.min(old[2],(int)Math.round(box.maxLatitude*1e6)),
                Math.min(old[3],(int)Math.round(box.maxLongitude*1e6))};
        for(int i=0;i<4;i++) h.putInt(44+4*i,cut[i]);
        if ((h.get(71)&64)!=0) {
            h.putInt(72,(cut[0]+cut[2])/2);
            h.putInt(76,(cut[1]+cut[3])/2);
        }
        try(RandomAccessFile out=new RandomAccessFile(target,"rw")){
            out.setLength(0);
            out.seek(end);
            for (int p=start;p<end;p+=19) {
                byte z=h.get(p);
                check(z>=0 && z<=16);
                long base=h.getLong(p+3),length=h.getLong(p+11);
                check(base>=end && length>0 && base<=h.getLong(28)-length);
                int left=longitudeToTileX(old[1]/1e6,z),top=latitudeToTileY(old[2]/1e6,z);
                int w=longitudeToTileX(old[3]/1e6,z)-left+1,rows=latitudeToTileY(old[0]/1e6,z)-top+1;
                int x=longitudeToTileX(cut[1]/1e6,z)-left,y=latitudeToTileY(cut[2]/1e6,z)-top;
                int width=longitudeToTileX(cut[3]/1e6,z)-left-x+1,height=latitudeToTileY(cut[0]/1e6,z)-top-y+1;
                check((long)w*rows<2000000 && width>0 && height>0 && x>=0 && y>=0 && x+width<=w && y+height<=rows);
                byte[] index=source.read(base,w*rows*5);
                byte[] result=new byte[width*height*5];
                long pos=out.getFilePointer();
                out.seek(pos+result.length);
                for(int row=0;row<height;row++){
                    int first=(y+row)*w+x,after=first+width;
                    long mask=0x7fffffffffL;
                    long from=pointer(index,first)&mask;
                    long to=after==w*rows ? length : pointer(index,after)&mask;
                    check(from>=index.length && to>=from && to<=length);
                    for(int col=0;col<width;col++){
                        long src=pointer(index,first+col);
                        check((src&mask)>=from && (src&mask)<=to);
                        long dst=(src&~mask) | (out.getFilePointer()-pos+(src&mask)-from);
                        for(int j=4;j>=0;j--){result[5*(row*width+col)+j]=(byte)dst;dst>>>=8;}
                    }
                    MapPacks.progress=state+" · Stufe "+z+" · "+(row+1)+" / "+height+" · "+out.getFilePointer()/1048576+" MB";
                    while(from<to){
                        int size=(int)Math.min(4*1024*1024,to-from);
                        if(target.getParentFile().getUsableSpace()<size+64000000L)throw new IOException("Speicherplatz fehlt");
                        out.write(source.read(base+from,size));
                        from+=size;
                    }
                }
                long finish=out.getFilePointer();
                out.seek(pos);out.write(result);out.seek(finish);
                h.putLong(p+3,pos);h.putLong(p+11,finish-pos);
            }
            h.putLong(28,out.length());
            out.seek(0);out.write(h.array(),0,end);
        }
    }
}
