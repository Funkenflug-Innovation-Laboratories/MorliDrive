package at.mlautner.morlidrive;

import android.app.AlertDialog;
import android.app.job.*;
import android.content.*;
import android.net.*;
import android.net.wifi.WifiManager;
import android.widget.*;
import java.io.*;
import java.util.*;
import jcifs.CIFSContext;
import jcifs.config.PropertyConfiguration;
import jcifs.context.BaseContext;
import jcifs.smb.*;
import org.json.JSONArray;

/** One-way, encrypted snapshots. A pending job survives reboot or a missing home network. */
public final class NasJob extends JobService {
    private static final int ID=1021;
    private volatile JobParameters current;
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("nas",MODE_PRIVATE);}
    private static String wifi(Context c){
        try{
            ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);
            NetworkCapabilities nc=cm.getNetworkCapabilities(cm.getActiveNetwork());
            if(nc==null || !nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    nc.hasTransport(NetworkCapabilities.TRANSPORT_VPN))return "";
            String s=c.getApplicationContext().getSystemService(WifiManager.class).getConnectionInfo().getSSID();
            return s==null || s.equals(WifiManager.UNKNOWN_SSID)?"":s;
        }catch(RuntimeException e){return "";}
    }
    private static String password(ApiCredentials keys,EditText dest,EditText user,SharedPreferences p,int index)throws Exception{
        String raw=keys.load(dest.getText().toString().trim()+"|"+p.getString("wifi",""));
        if(raw.isEmpty())return "";
        JSONArray auth=new JSONArray(raw);
        return auth.getString(0).equals(user.getText().toString().trim())?auth.getString(index):"";
    }
    static boolean valid(String path){
        if(!path.matches("[0-9.]+(/[A-Za-z0-9_-]+)+"))return false;
        String[] parts=path.split("/")[0].split("[.]",-1);
        if(parts.length!=4)return false;
        for(String part:parts)if(!part.matches("0|[1-9][0-9]{0,2}") || Integer.parseInt(part)>255)return false;
        int b=Integer.parseInt(parts[1]);
        return parts[0].equals("10") || parts[0].equals("192") && b==168 ||
            parts[0].equals("172") && b>=16 && b<=31;
    }
    static void settings(MainActivity a){
        SharedPreferences p=prefs(a);
        DriveUi ui=new DriveUi(a);
        LinearLayout box=ui.column();
        AlertDialog dialog=new DriveDialog(a).setTitle("NAS · WLAN-Sicherung").setView(ui.scroll(box))
            .setNegativeButton("Zurück",null).create();
        ApiCredentials keys=new ApiCredentials(a,"nasLogin");
        ui.add(box,ui.text(p.getString("status","Aus")+(p.getBoolean("on",false)?" · "+p.getString("wifi",""):""),15,DriveUi.GREEN));
        ui.add(box,ui.text("Im Heim-WLAN einschalten. Nach Fahrtende wird eine verschlüsselte Kopie aller Fahrzeuge mit Fahrten, Positionen, Tankbuch und Sensordaten gespeichert. Für die Wiederherstellung das separate Sicherungspasswort aufbewahren.",14,DriveUi.TEXT));
        EditText dest=ui.field(box,"Existierender SMB-Ordner","IP/Freigabe/Ordner",p.getString("dest",""),1);
        EditText user=ui.field(box,"NAS-Benutzer","Mit Schreib- und Leserechten","",1);
        EditText pass=ui.field(box,"NAS-Passwort","","",129);
        EditText backup=ui.field(box,"Eigenes Sicherungspasswort","Mindestens 12 Zeichen","",129);
        EditText confirm=ui.field(box,"Sicherungspasswort wiederholen","","",129);
        for(EditText field:new EditText[]{user,pass,backup,confirm})field.setSaveEnabled(false);
        String saved=p.getString("dest","")+"|"+p.getString("wifi","");
        try{
            String auth=keys.load(saved);
            if(!auth.isEmpty()){
                user.setText(new JSONArray(auth).getString(0));
                pass.setHint("••••••••   Gespeichert");
                backup.setHint("••••••••   Gespeichert");
                ui.add(box,ui.text("Passwortfelder leer lassen, um die gespeicherten Werte für diesen Ordner im selben WLAN zu behalten.",14,DriveUi.MUTED));
            }
        }catch(Exception e){pass.setError("Gespeicherter Zugang nicht lesbar");}
        SecretField.attach(ui,pass,dialog.getWindow(),()->password(keys,dest,user,p,1),dest,user);
        SecretField.attach(ui,backup,dialog.getWindow(),()->password(keys,dest,user,p,2),dest,user);
        ui.action(box,"Aktuelles WLAN merken und sichern",DriveUi.GREEN,()->{
            String network=wifi(a),path=dest.getText().toString().trim();
            if(network.isEmpty()){dest.setError("Heim-WLAN, Standortzugriff und GPS prüfen");return;}
            if(!valid(path)){dest.setError("Private IPv4-Adresse/Freigabe/Ordner prüfen");return;}
            String name=user.getText().toString().trim(),pw=pass.getText().toString(),secret=backup.getText().toString();
            boolean reuse=secret.isEmpty() && confirm.length()==0;
            if((path+"|"+network).equals(saved)){
                try{
                    if(pw.isEmpty())pw=password(keys,dest,user,p,1);
                    if(reuse)secret=password(keys,dest,user,p,2);
                }catch(Exception e){pass.setError("Zugang bitte neu eingeben");return;}
            }
            if(name.isEmpty() || pw.isEmpty()){pass.setError("NAS-Zugang fehlt");return;}
            if(secret.length()<12 || pw.equals(secret)){backup.setError("Anderes Passwort mit mindestens 12 Zeichen wählen");return;}
            if(!reuse && !secret.equals(confirm.getText().toString())){confirm.setError("Passwörter stimmen nicht überein");return;}
            try{
                keys.save(path+"|"+network,new JSONArray().put(name).put(pw).put(secret).toString());
                p.edit().putBoolean("on",true).putString("dest",path).putString("wifi",network).apply();
                schedule(a);dialog.dismiss();
                Toast.makeText(a,"NAS-Sicherung eingeplant",Toast.LENGTH_LONG).show();
            }catch(Exception e){pass.setError("Android-Schlüsselspeicher nicht verfügbar");}
        });
        if(p.getBoolean("on",false)){
            ui.action(box,"Jetzt erneut sichern",DriveUi.BLUE,()->{schedule(a);dialog.dismiss();});
            ui.action(box,"Ausschalten und Zugang entfernen",DriveUi.AMBER,()->{
                p.edit().clear().apply();keys.clear();a.getSystemService(JobScheduler.class).cancel(ID);dialog.dismiss();
            });
        }
        dialog.show();
    }
    static void schedule(Context c){
        if(!prefs(c).getBoolean("on",false))return;
        JobInfo info=new JobInfo.Builder(ID,new ComponentName(c,NasJob.class))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true)
            .setMinimumLatency(3000)
            .setBackoffCriteria(120000,JobInfo.BACKOFF_POLICY_LINEAR).build();
        int result=c.getSystemService(JobScheduler.class).schedule(info);
        prefs(c).edit().putString("status",result==JobScheduler.RESULT_SUCCESS?"Wartet auf Heim-WLAN":"Planung fehlgeschlagen").apply();
    }
    static CIFSContext client(String name,String password)throws Exception{
        Properties config=new Properties();
        config.setProperty("jcifs.smb.client.minVersion","SMB202");
        config.setProperty("jcifs.smb.client.maxVersion","SMB210");
        config.setProperty("jcifs.smb.client.signingEnforced","true");
        config.setProperty("jcifs.smb.client.dfs.disabled","true");
        config.setProperty("jcifs.smb.client.disablePlainTextPasswords","true");
        config.setProperty("jcifs.smb.client.connTimeout","6000");
        return new BaseContext(new PropertyConfiguration(config))
            .withCredentials(new NtlmPasswordAuthenticator(null,name,password));
    }
    static void verify(byte[] bytes,InputStream input)throws IOException{
        byte[] chunk=new byte[32768];
        int offset=0;
        for(int n;(n=input.read(chunk))!=-1;){
            for(int i=0;i<n;i++)if(offset>=bytes.length || bytes[offset++]!=chunk[i])throw new IOException();
        }
        if(offset!=bytes.length)throw new IOException();
    }
    private boolean ready(JobParameters job,String network){
        return job==current && !network.isEmpty() && network.equals(wifi(this)) && !DriveService.driving;
    }
    static final class Report {
        String stage="Zugang", first="";
        int attempts;
        String reason(Throwable e){
            String detail=e instanceof SmbException?
                    String.format(Locale.ROOT," 0x%08X",((SmbException)e).getNtStatus()):"";
            Throwable cause=e.getCause();
            return stage+" · "+e.getClass().getSimpleName()+detail+
                    (cause==null?"":" / "+cause.getClass().getSimpleName());
        }
    }
    interface Transfer {void run()throws Exception;}
    static void send(Report report,Transfer transfer,long pause)throws Exception{
        for(int i=1;i<=3;i++){
            report.attempts=i;
            try{transfer.run();return;}
            catch(SmbAuthException e){throw e;}
            catch(IOException e){
                if(i==3)throw e;
                if(i==1)report.first=report.reason(e);
                Thread.sleep(pause*i);
            }
        }
    }
    private void save(JobParameters job,String network,String path,Report report)throws Exception{
        if(!valid(path))throw new IOException();
        JSONArray auth=new JSONArray(new ApiCredentials(this,"nasLogin").load(path+"|"+network));
        report.stage="Archiv";
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        char[] secret=auth.getString(2).toCharArray();
        try(Store db=new Store(this)){Backup97.save(db,out,secret);}
        finally{Arrays.fill(secret,'\0');}
        byte[] bytes=out.toByteArray();
        String target="smb://"+path+"/Spurfalke-"+System.currentTimeMillis()+".mdbak";
        send(report,()->{
            report.stage="Heim-WLAN";
            if(!ready(job,network))throw new IllegalStateException();
            report.stage="SMB-Verbindung";
            CIFSContext ctx=client(auth.getString(0),auth.getString(1));
            try(SmbFile tmp=new SmbFile(target+".part",ctx);SmbFile file=new SmbFile(target,ctx)){
                // A lost rename acknowledgement must not create another snapshot.
                if(report.attempts>1 && file.exists()){
                    report.stage="Zieldatei prüfen";
                    try(InputStream input=file.openInputStream()){verify(bytes,input);}
                    return;
                }
                report.stage="Schreiben";
                try(OutputStream stream=tmp.openOutputStream()){stream.write(bytes);}
                report.stage="Rücklesen";
                try(InputStream input=tmp.openInputStream()){verify(bytes,input);}
                report.stage="Heim-WLAN";
                if(!ready(job,network))throw new IllegalStateException();
                report.stage="Umbenennen";
                tmp.renameTo(file);
            }finally{ctx.close();}
        },2000);
    }
    @Override public boolean onStartJob(JobParameters job){
        SharedPreferences p=prefs(this);
        if(!p.getBoolean("on",false))return false;
        current=job;
        new Thread(()->{
            String network=p.getString("wifi","");
            Report report=new Report();
            boolean retry=true;
            String status="Wartet auf Heim-WLAN und Fahrtende";
            try{
                if(ready(job,network)){
                    save(job,network,p.getString("dest",""),report);
                    retry=false;
                    status="Geprüft · "+java.text.DateFormat.getDateTimeInstance().format(new Date())
                            +" · Versuch "+report.attempts+(report.first.isEmpty()?"":" · zuvor "+report.first);
                }
            }catch(SmbAuthException e){status="NAS-Zugang prüfen und erneut sichern";retry=false;}
            catch(Exception | LinkageError e){status="Sicherung fehlgeschlagen · "+report.reason(e);}
            synchronized(this){
                if(current!=job)return;
                current=null;p.edit().putString("status",status).apply();jobFinished(job,retry);
            }
        },"Spurfalke-NAS").start();
        return true;
    }
    @Override public synchronized boolean onStopJob(JobParameters job){
        if(current==job)current=null;
        return prefs(this).getBoolean("on",false);
    }
}
