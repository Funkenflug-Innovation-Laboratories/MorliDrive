package at.mlautner.morlidrive;

import android.content.res.AssetManager;
import org.mapsforge.core.model.LatLong;
import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.GZIPInputStream;

/** Seek directly to a house-number bucket instead of scanning every building. */
final class AddressIndex {
    static final String FILE="austria.addr";
    private static final Pattern QUERY=Pattern.compile("^(.+?)\\s+([0-9]{1,6})\\s*([a-z]?|[/\\-][0-9]+[a-z]?)$");
    private static final Pattern SPACE=Pattern.compile("[\\s,.-]+");
    static String fold(String value){
        return SPACE.matcher(value.toLowerCase(Locale.GERMAN).replace("ß","ss")
                .replace("ä","ae").replace("ö","oe").replace("ü","ue")).replaceAll(" ").trim();
    }
    static void search(AssetManager assets,String term,Map<String,LatLong> hits)throws IOException{
        Matcher m=QUERY.matcher(term.toLowerCase(Locale.GERMAN).trim().replace(',',' '));
        if(!m.matches())return;
        int n=Integer.parseInt(m.group(2));
        String number=m.group(2)+m.group(3);
        String query=fold(m.group(1));
        if(query.length()<2)return;
        try(DataInputStream in=new DataInputStream(assets.open(FILE,AssetManager.ACCESS_RANDOM))){
            int pointer=(n%1024)*4;
            skip(in,pointer);
            int start=in.readInt();
            int length=in.readInt()-start;
            if(length<1 || length>8*1024*1024)throw new IOException("Adressdaten ungültig");
            skip(in,start-pointer-8);
            byte[] data=new byte[length];
            in.readFully(data);
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(new GZIPInputStream(new ByteArrayInputStream(data),32768),"UTF-8"))){
                scan(reader,query,number,hits);
            }
        }
    }

    private static void skip(InputStream in,int bytes)throws IOException{
        while(bytes>0){
            int count=(int)in.skip(bytes);
            if(count<=0)throw new EOFException();
            bytes-=count;
        }
    }
    static void scan(BufferedReader in,String query,String number,Map<String,LatLong> hits)throws IOException{
        String[] parts=query.split(" ");
        Map<String,LatLong> partial=new LinkedHashMap<>();
        for(String row;(row=in.readLine())!=null;){
            int a=row.indexOf('\t'),b=row.indexOf('\t',a+1);
            if(a<0 || b<0 || !number.equalsIgnoreCase(row.substring(a+1,b).replace(" ","")))continue;
            String[] f=row.split("\t",-1);
            if(f.length!=6)continue;
            String road=fold(f[0]),city=fold(f[3]);
            String all=road+" "+city+" "+f[2];
            boolean match=true;
            for(String part:parts)if(!all.contains(part)){match=false;break;}
            if(!match)continue;
            boolean exact=query.equals(road) || query.equals(city+" "+road) || query.equals(road+" "+city)
                    || query.equals(f[2]+" "+road);
            Map<String,LatLong> dest=exact?hits:partial;
            if(dest.size()>=24)continue;
            String place=(f[2]+" "+f[3]).trim();
            String label=f[0]+" "+f[1]+(place.isEmpty()?"":" · "+place);
            dest.putIfAbsent(label,new LatLong(Integer.parseInt(f[4])/1e6,Integer.parseInt(f[5])/1e6));
            if(hits.size()>=24)break;
        }
        for(Map.Entry<String,LatLong> e:partial.entrySet())if(hits.size()<24)hits.putIfAbsent(e.getKey(),e.getValue());
    }
}
