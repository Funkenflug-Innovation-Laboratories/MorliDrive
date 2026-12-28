package at.mlautner.morlidrive;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.mapsforge.map.reader.MapFile;
import org.mapsforge.core.model.BoundingBox;
import org.mapsforge.core.model.LatLong;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.regex.*;

final class MapPacks {
    static final String MAP="https://download.mapsforge.org/maps/v5/";
    static final String POI="https://download.mapsforge.org/pois/";
    static final String ROAD="https://brouter.de/brouter/segments4/";
    final File root;
    private final android.content.res.AssetManager assets;
    private final android.content.SharedPreferences sources;
    MapPacks(Context context){
        assets=context.getAssets();
        sources=context.getSharedPreferences("map_sources",0);
        root=new File(context.getFilesDir(),"navigation");
        root.mkdirs();
    }
    void profiles(Context context) throws IOException {
        for(String name:new String[]{"car-vario.brf","lookups.dat"}){
            File dest=new File(root,name);
            // Preserve BRouter's profile stamp while a route is in use.
            try(InputStream in=context.getAssets().open(name)){
                ByteArrayOutputStream data=new ByteArrayOutputStream();
                byte[] buffer=new byte[4096];
                for(int n;(n=in.read(buffer))>0;)data.write(buffer,0,n);
                byte[] bytes=data.toByteArray();
                if(dest.isFile() && dest.length()==bytes.length && Arrays.equals(Files.readAllBytes(dest.toPath()),bytes))continue;
                File next=new File(root,name+".new");
                Files.write(next.toPath(),bytes);
                Files.move(next.toPath(),dest.toPath(),StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }
    File[] files(String ext){
        File[] a=root.listFiles((d,n)->n.endsWith(ext));
        return a==null?new File[0]:a;
    }
    static List<String> catalog(String folder) throws IOException {
        List<String> list=new ArrayList<>();
        HttpURLConnection c=open(MAP+folder);
        try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()))){
            Pattern p=Pattern.compile("href=\"([a-zA-Z0-9_-]+(?:/|\\.map))\"");
            for(String line;(line=r.readLine())!=null;){
                Matcher m=p.matcher(line);
                while(m.find())list.add(m.group(1));
            }
        }finally{c.disconnect();}
        Collections.sort(list);
        return list;
    }
    static HttpURLConnection open(String url)throws IOException{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setRequestProperty("User-Agent","MorliDrive/0.9.9 Android");
        c.setConnectTimeout(20000); c.setReadTimeout(60000);
        c.setRequestProperty("Accept-Encoding","identity");
        c.setInstanceFollowRedirects(false);
        return c;
    }
    static volatile String progress="";
    static volatile boolean cancel;
    static long mapDate(InputStream input)throws IOException{
        DataInputStream in=new DataInputStream(input);
        byte[] magic=new byte[20];in.readFully(magic);
        if(!"mapsforge binary OSM".equals(new String(magic,"US-ASCII")))throw new IOException("Kartenformat");
        in.readInt();in.readInt();in.readLong();
        return in.readLong();
    }
    static long date(File file){
        try(InputStream in=new FileInputStream(file)){return mapDate(in);}
        catch(IOException e){return 0;}
    }
    static String path(File file)throws IOException{
        String name=file.getName();
        for(String state:RegionalMap.STATES.keySet())if(RegionalMap.filename(state).equals(name))return RegionalMap.COUNTRY;
        if(!name.matches("[a-zA-Z0-9_-]+[.]map"))throw new IOException("Unbekannte Herkunft");
        return name.replace('_','/');
    }
    String source(File file)throws IOException{
        String stored=sources.getString(file.getName(),null);
        if(stored!=null && stored.matches("[a-zA-Z0-9_/-]+[.]map") && stored.replace('/','_').equals(file.getName()))return stored;
        return path(file);
    }
    long remoteDate(File file)throws IOException{
        HttpURLConnection c=open(MAP+source(file));
        c.setRequestProperty("Range","bytes=0-43");
        try(InputStream in=c.getInputStream()){return mapDate(in);}
        finally{c.disconnect();}
    }
    void refresh(File file)throws IOException{
        String path=source(file);
        if(file.getName().startsWith("at_")){
            String state=file.getName().substring(3,file.getName().length()-4);
            crop(state,file);
        }else download(MAP+path,file.getName(),true);
        progress="Installiert · "+file.getName();
    }
    private void download(String url,String name)throws IOException{download(url,name,false);}
    private void download(String url,String name,boolean refresh)throws IOException{
        File dst=new File(root,name);
        if(dst.isFile() && !refresh)return;
        if(cancel)throw new IOException("Abgebrochen");
        File tmp=new File(root,name+".part");
        progress=name+" · Verbinde …";
        HttpURLConnection c=open(url);
        try{
            int code=c.getResponseCode();
            if(code!=200)throw new IOException(name+" · HTTP "+code);
            long size=c.getContentLengthLong(), total=0;
            if(size>0 && size+64000000L>root.getUsableSpace()) throw new IOException("Speicherplatz fehlt");
            try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(tmp)){
                byte[] buf=new byte[131072];
                for(int n;(n=in.read(buf))!=-1;){
                    if(cancel) throw new IOException("Abgebrochen");
                    out.write(buf,0,n); total+=n;
                    progress=name+" · "+total/1048576+" MB"+(size>0?" / "+size/1048576+" MB":"");
                }
            }
            if(total<256 || size>0 && size!=total)throw new IOException("Download unvollständig");
            progress=name+" · Prüfung …";
            if(name.endsWith(".map"))new MapFile(tmp).close();
            else if(name.endsWith(".poi")){
                try(SQLiteDatabase db=read(tmp);Cursor q=db.rawQuery("SELECT data,lat,lon FROM poi_data JOIN poi_index USING(id) LIMIT 1",null)){q.moveToFirst();}
            }else if(btools.mapaccess.PhysicalFile.checkVersionIntegrity(tmp)<0)throw new IOException("Straßennetz ungültig");
            if(cancel)throw new IOException("Abgebrochen");
            if(refresh && date(tmp)<=date(dst))throw new IOException("Kein neuerer Stand");
            Files.move(tmp.toPath(),dst.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{c.disconnect();Files.deleteIfExists(tmp.toPath());}
    }
    void installState(String state)throws IOException{
        if (!RegionalMap.STATES.containsKey(state)) throw new IOException("Bundesland unbekannt");
        String name=RegionalMap.filename(state);
        File file=new File(root,name);
        if(new File(root,"europe_austria.map").exists()){ install(RegionalMap.COUNTRY);return; }
        if(!file.exists())crop(state,file);
        extras(RegionalMap.COUNTRY,file);
    }
    private void crop(String state,File file)throws IOException{
            String name=file.getName();
            File tmp=new File(root,name+".part");
            try{
                RegionalMap.extract(new RegionalMap.Remote(),tmp,state);
                new MapFile(tmp).close();
                if(cancel)throw new IOException("Abgebrochen");
                if(file.exists() && date(tmp)<=date(file))throw new IOException("Kein neuerer Stand");
                Files.move(tmp.toPath(),file.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            }finally{Files.deleteIfExists(tmp.toPath());}
    }

    void install(String path)throws IOException{
        String name=path.replace('/','_');
        download(MAP+path,name);
        sources.edit().putString(name,path).apply();
        extras(path,new File(root,name));
    }

    private void extras(String path, File file)throws IOException{
        String name=path.replace('/','_');
        MapFile map=new MapFile(file);
        BoundingBox b=map.boundingBox();map.close();
        Set<String> roads=new LinkedHashSet<>();
        for(int x=(int)Math.floor(b.minLongitude/5);x<=Math.floor(b.maxLongitude/5);x++)
            for(int y=(int)Math.floor(b.minLatitude/5);y<=Math.floor(b.maxLatitude/5);y++)
                roads.add(LocalRoute.cell(y*5,x*5));
        String warning="";
        for(String s:roads){
            try{download(ROAD+s,s);}
            catch(IOException e){if(!String.valueOf(e.getMessage()).endsWith("404"))throw e;warning=" · Lücken im Straßennetz";}
        }
        try{download(POI+path.replace(".map",".poi"),name.replace(".map",".poi"));}
        catch(IOException e){if(cancel)throw e;warning+=" · Suchdaten fehlen";}
        progress="Installiert · "+file.getName()+warning;
    }
    static SQLiteDatabase read(File file){
        return SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY|SQLiteDatabase.NO_LOCALIZED_COLLATORS);
    }
    Map<String,LatLong> search(String term){
        Map<String,LatLong> hits=new LinkedHashMap<>();
        try{AddressIndex.search(assets,term,hits);}
        catch(IOException missing){ /* Continue with the regional POI database. */ }
        if(!hits.isEmpty())return hits;
        for(File f:files(".poi")){
            try(SQLiteDatabase db=read(f);Cursor q=db.rawQuery("SELECT lat,lon,data FROM poi_data JOIN poi_index USING(id) WHERE instr(lower(data),?)>0 LIMIT 100",new String[]{term.toLowerCase(Locale.ROOT)})){
                while(q.moveToNext() && hits.size()<500){
                    String title="",place="";
                    for(String part:q.getString(2).split("\r")){
                        if(part.startsWith("name="))title=part.substring(5);
                        if(part.startsWith("addr:city="))place=" · "+part.substring(10);
                        if(part.startsWith("place="))place=" · "+part.substring(6);
                    }
                    if(!title.isEmpty())hits.put(title+place+String.format(Locale.ROOT," · %.3f, %.3f",q.getDouble(0),q.getDouble(1)),new LatLong(q.getDouble(0),q.getDouble(1)));
                }
            }
        }
        if(hits.isEmpty() && term.length()>=5 && term.length()<=80){
            String key=AddressIndex.fold(term);
            for(File file:files(".poi")){
                try(SQLiteDatabase db=read(file);Cursor q=db.rawQuery("SELECT lat,lon,data FROM poi_data JOIN poi_index USING(id) WHERE instr(data,'place=')>0",null)){
                    while(q.moveToNext()){
                        for(String part:q.getString(2).split("\r"))if(part.startsWith("name=") && AddressIndex.similar(key,AddressIndex.fold(part.substring(5))))
                            hits.put(part.substring(5)+String.format(Locale.ROOT," · %.3f, %.3f",q.getDouble(0),q.getDouble(1)),new LatLong(q.getDouble(0),q.getDouble(1)));
                    }
                }
            }
        }
        Map<String,LatLong> sorted=new LinkedHashMap<>();
        AddressIndex.nearest(hits,sorted,DriveService.latest);
        return sorted;
    }
}
