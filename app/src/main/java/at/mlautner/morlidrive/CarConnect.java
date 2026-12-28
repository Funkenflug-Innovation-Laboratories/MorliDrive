package at.mlautner.morlidrive;
import android.app.*;
import android.content.*;
import android.bluetooth.*;
import android.content.pm.PackageManager;
import android.os.Build;

public final class CarConnect extends BroadcastReceiver {
    static java.lang.ref.WeakReference<MainActivity> foreground=new java.lang.ref.WeakReference<>(null);
    @Override public void onReceive(Context c,Intent intent){
        if(Edition.BIKE)return;
        if(!BluetoothDevice.ACTION_ACL_CONNECTED.equals(intent.getAction()))return;
        if(Build.VERSION.SDK_INT>=31 && c.checkSelfPermission("android.permission.BLUETOOTH_CONNECT")!=PackageManager.PERMISSION_GRANTED)return;
        BluetoothDevice device=intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
        if(device==null || DriveService.running)return;
        try(Store db=new Store(c)){
            if(!device.getAddress().equals(db.get("cockpit_car_"+db.vehicleArg(),"")))return;
            MainActivity a=foreground.get();
            if(a!=null && a.hasWindowFocus()){a.requestLocation();return;}
            if(Build.VERSION.SDK_INT>=33 && c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED)return;
            NotificationManager m=c.getSystemService(NotificationManager.class);
            m.createNotificationChannel(new NotificationChannel("car","Fahrzeug verbunden",NotificationManager.IMPORTANCE_DEFAULT));
            Intent start=new Intent(c,MainActivity.class).setAction("at.mlautner.morlidrive.START_DRIVE").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            m.notify(97,new Notification.Builder(c,"car").setSmallIcon(android.R.drawable.ic_menu_mylocation)
                    .setContentTitle("Fahrzeug verbunden").setContentText("Tippen, um Spurfalke zu starten")
                    .setContentIntent(PendingIntent.getActivity(c,97,start,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT))
                    .setTimeoutAfter(180000).setAutoCancel(true).build());
        }catch(SecurityException ignored){}
    }
    static void choose(MainActivity a,Store db){
        if(Build.VERSION.SDK_INT>=31 && a.checkSelfPermission("android.permission.BLUETOOTH_CONNECT")!=PackageManager.PERMISSION_GRANTED){
            a.requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"},979);return;
        }
        try{
            BluetoothAdapter adapter=a.getSystemService(BluetoothManager.class).getAdapter();
            if(adapter==null||!adapter.isEnabled()){a.toast("Bluetooth aktivieren");return;}
            java.util.List<BluetoothDevice> list=new java.util.ArrayList<>(adapter.getBondedDevices());
            String[] labels=new String[list.size()+1];labels[0]="Aus";
            String key="cockpit_car_"+db.vehicleArg();
            for(int i=0;i<list.size();i++){
                BluetoothDevice d=list.get(i);
                labels[i+1]=(d.getAddress().equals(db.get(key,""))?"✓ ":"")+d.getName()+" · "+d.getAddress().substring(12);
            }
            new DriveDialog(a).setTitle("Autoradio für Fahrtstart").setItems(labels,(d,i)->{
                db.set(key,i==0?"":list.get(i-1).getAddress());
                if(i!=0 && Build.VERSION.SDK_INT>=33 && a.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED)
                    a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},980);
                a.toast(i==0?"Start bei Verbindung aus":"Start bei Verbindung · im Hintergrund per Hinweis");
            }).show();
        }catch(SecurityException e){a.toast("Bluetooth-Freigabe fehlt");}
    }
}
