package at.mlautner.morlidrive;

import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import java.util.*;
import java.io.*;

/** Temporary read-only bridge from the signed development build to the new CAR installation. */
public final class TransferProvider extends ContentProvider {
    static final String OLD="at.mlautner.morlidrive.obdlab";
    private static final String CAR="at.mlautner.spurfalke.car";
    private static final String CERT="829ad51433cbeb7ad186c017e017e959e8efa88778b3ef426c2015c81e0bb315";
    private static volatile long until;
    private Store store;
    static void enable(MainActivity a){
        if(!BuildConfig.DEBUG || !OLD.equals(a.getPackageName()) || DriveService.driving || RouteOverlay.active!=null){
            a.toast("Zuerst die Fahrt beenden");return;
        }
        new DriveDialog(a).setTitle("An Spurfalke CAR 1.0 übergeben?")
            .setMessage("Fahrzeugdaten, Fahrten, Karten und API-Zugänge werden nur für die signierte CAR-App auf diesem Gerät freigegeben. GPS wird gestoppt. Öffne anschließend die neue App und wähle „Testdaten übernehmen“.")
            .setNegativeButton("Abbrechen",null).setPositiveButton("10 Minuten freigeben",(d,i)->{
                if(DriveService.driving || RouteOverlay.active!=null)return;
                a.stopService(new Intent(a,DriveService.class));
                until=SystemClock.elapsedRealtime()+600000;
                a.toast("Übernahme freigegeben");
            }).show();
    }
    public boolean onCreate(){return true;}
    private synchronized Store authorize(){
        Context c=getContext();
        if(Build.VERSION.SDK_INT<28 || !BuildConfig.DEBUG || !OLD.equals(c.getPackageName()) ||
                SystemClock.elapsedRealtime()>=until || DriveService.driving || !CAR.equals(getCallingPackage()))
            throw new SecurityException();
        byte[] cert=new byte[32];
        for(int i=0;i<32;i++)cert[i]=(byte)Integer.parseInt(CERT.substring(i*2,i*2+2),16);
        if(!c.getPackageManager().hasSigningCertificate(CAR,cert,PackageManager.CERT_INPUT_SHA256))
            throw new SecurityException();
        if(store==null)store=new Store(c);
        if(store.sum("SELECT COUNT(*) FROM trips WHERE ended IS NULL")!=0)throw new SecurityException();
        return store;
    }
    private File folder(){return new File(getContext().getFilesDir(),"navigation");}
    private static boolean allowed(String file){
        return file!=null && file.matches("[a-zA-Z0-9_-]+\\.(map|poi|rd5|brf|dat)");
    }
    @Override public Bundle call(String method,String arg,Bundle extras){
        Store db=authorize();
        Bundle out=new Bundle();
        if("finish".equals(method)){until=0;return out;}
        if("files".equals(method)){
            String[] files=folder().list((dir,name)->allowed(name));
            out.putStringArray("files",files==null?new String[0]:files);
        }else if("credentials".equals(method)){
            for(String service:new String[]{"paperless","dawarich","markers"}){
                String url=db.get(service.equals("markers")?"marks_url":service+"_url","");
                if(url.isEmpty())continue;
                try{
                    String secret=new ApiCredentials(getContext(),service).load(url);
                    if(!secret.isEmpty()){out.putString(service,secret);out.putString(service+"_url",url);}
                }catch(Exception e){throw new IllegalStateException("Zugang nicht lesbar");}
            }
            out.putBoolean("read_vin",VehicleIdentity.enabled(getContext()));
            Bundle nav=new Bundle();
            for(Map.Entry<String,?> entry:getContext().getSharedPreferences("navigation_options",0).getAll().entrySet()){
                Object v=entry.getValue();
                if(v instanceof Boolean)nav.putBoolean(entry.getKey(),(boolean)v);
                if(v instanceof Integer)nav.putInt(entry.getKey(),(int)v);
                if(v instanceof Float)nav.putFloat(entry.getKey(),(float)v);
                if(v instanceof String)nav.putString(entry.getKey(),(String)v);
            }
            out.putBundle("nav",nav);
        }else throw new IllegalArgumentException();
        return out;
    }
    @Override public Cursor query(Uri uri,String[] columns,String where,String[] args,String order){
        Store db=authorize();
        String table=uri.getLastPathSegment();
        if(!"config".equals(table) && !Arrays.asList(Backup97.TABLES).contains(table))throw new SecurityException();
        return db.getReadableDatabase().query(table,null,null,null,null,null,null);
    }
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        authorize();
        String name=uri.getLastPathSegment();
        if(!"r".equals(mode) || !allowed(name))throw new SecurityException();
        File file=new File(folder(),name);
        try{if(!file.getCanonicalFile().getParentFile().equals(folder().getCanonicalFile()))throw new SecurityException();}
        catch(IOException e){throw new FileNotFoundException();}
        return ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public Uri insert(Uri uri,ContentValues v){throw new UnsupportedOperationException();}
    @Override public int update(Uri uri,ContentValues v,String selection,String[] args){throw new UnsupportedOperationException();}
    @Override public int delete(Uri uri,String selection,String[] args){throw new UnsupportedOperationException();}
    @Override public String getType(Uri uri){return null;}
}
