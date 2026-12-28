package at.mlautner.morlidrive;

import android.content.Context;
import android.widget.*;
import android.view.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class SpurfalkeTest {
    final Context app=RuntimeEnvironment.getApplication();
    final String vin="WVWZZZAUZEA500001";
    @Test public void acceptsOnlyCompleteConsistentFrames(){
        StringBuilder b=new StringBuilder();
        for(char c:vin.toCharArray())b.append(Integer.toHexString(c));
        String hex=b.toString();
        String answer="014\r0: 490201"+hex.substring(0,6)+"\r1:"+hex.substring(6,20)+"\r2:"+hex.substring(20);
        assertEquals(vin,Telemetry.vin(answer));
        String legacy="490201000000"+hex.substring(0,2);
        for(int i=2;i<=5;i++)legacy+="\r49020"+i+hex.substring(i*8-14,i*8-6);
        assertEquals(vin,Telemetry.vin(legacy));
        assertEquals("",Telemetry.vin(legacy.replace("490204","490205")));
        assertEquals("",Telemetry.vin(answer+answer));
        assertFalse(Telemetry.validVin("00000000000000000"));
        assertFalse(Telemetry.validVin("WVWZZZIUZEA500001"));
    }
    @Test public void onlyOnePairedProfileCanClaimAnUnknownVin(){
        try(Store db=new Store(app)){
            db.setObdMac("A");
            assertTrue(VehicleIdentity.enabled(app));
            VehicleIdentity found=new VehicleIdentity(vin,"A");
            assertTrue(found.linkable(db,false));
            assertFalse(new VehicleIdentity(vin,"B").linkable(db,true));
            long other=db.addVehicle("Zwei","Test");
            db.selectVehicle(other);db.setObdMac("A");db.selectVehicle(1);
            assertFalse(found.linkable(db,false));assertTrue(found.linkable(db,true));
            db.set("vin_"+Telemetry.fingerprint(vin),"1");
            assertTrue(found.linkable(db,false));
            assertFalse(new VehicleIdentity("WVWZZZAUZEA500002","A").linkable(db,true));
            db.selectVehicle(other);assertFalse(found.linkable(db,true));
            db.selectVehicle(1);VehicleIdentity.forget(app,db);
            assertFalse(VehicleIdentity.enabled(app));assertTrue(found.linkable(db,true));
        }
    }
    @Test public void catalogPreservesManualVolume(){
        assertEquals("golf7-variant",VehicleCatalog.suggest(vin));
        assertEquals("golf7",VehicleCatalog.suggest("WVWZZZAUZEA100000"));
        assertEquals("",VehicleCatalog.suggest("ABCDEF12345678901"));
        try(Store db=new Store(app)){
            String key=Cockpit97.key(db,"tank");db.set(key,"47");
            List<VehicleCatalog> choices=VehicleCatalog.load(app);assertTrue(choices.size()>=4);
            VehicleCatalog entry=choices.get(0);
            entry.apply(db,false);assertEquals("47",db.get(key,""));
            entry.apply(db,true);assertEquals("50",db.get(key,""));
        }
    }
    @Test public void followPinchUsesSpanOnly(){
        assertEquals(17,MapScene.scaleZoom(16,200,100),0.00001);
        assertEquals(15,MapScene.scaleZoom(16,60,120),0.00001);
        assertEquals(20,MapScene.scaleZoom(19,500,100),0.00001);
        assertEquals(16,MapScene.scaleZoom(16,1,0),0.00001);
    }
    @Test public void revealIsReadOnlyAndHidesOnServerChange(){
        android.app.Activity a=Robolectric.buildActivity(android.app.Activity.class).setup().get();
        DriveUi ui=new DriveUi(a);LinearLayout root=ui.column();
        EditText url=ui.field(root,"Adresse","","https://test.invalid",17);
        EditText key=ui.field(root,"Token","","",129);
        SecretField.attach(ui,key,a.getWindow(),()->"synthetic-value",url);
        a.setContentView(root);
        LinearLayout row=(LinearLayout)key.getParent();
        ImageButton eye=(ImageButton)row.getChildAt(2);
        eye.performClick();
        TextView display=(TextView)row.getChildAt(1);
        assertEquals("synthetic-value",display.getText().toString());
        assertEquals(0,key.length());
        assertTrue((a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0);
        url.setText("https://different.invalid");
        assertEquals(0,display.length());assertEquals(View.GONE,display.getVisibility());
        key.setText("replacement");eye.performClick();assertEquals("replacement",display.getText().toString());
        eye.performClick();assertEquals("replacement",key.getText().toString());assertEquals(0,display.length());
    }
}
