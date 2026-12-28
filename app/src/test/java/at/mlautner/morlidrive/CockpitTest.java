package at.mlautner.morlidrive;

import android.app.Activity;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.io.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CockpitTest {
    @After public void resetPreview(){
        DriveService.latest=null;
        DriveService.driving=false;
        ObdClient.latest=null;
        DriveService.history.clear();
    }
    @Test @Config(qualifiers="w360dp-h760dp-port-mdpi")
    public void phone() throws Exception { preview(360,760); }
    @Test @Config(qualifiers="w800dp-h360dp-land-mdpi")
    public void landscape() throws Exception { preview(800,360); }

    @Test @Config(qualifiers="w914dp-h411dp-land-mdpi")
    public void a71Landscape() throws Exception { preview(914,411); }

    @Test @Config(qualifiers="w640dp-h320dp-land-mdpi")
    public void landscapeTabsReturnToSameScrollStrip(){
        Context c=RuntimeEnvironment.getApplication();
        try(Store db=new Store(c)){db.set("intro_seen","true");db.set("offline_only","true");}
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).create().start()){
            MainActivity a=controller.get();
            DriveService.latest=null;
            View root=a.findViewById(android.R.id.content);
            View nav=find(root,"Navi");
            root.measure(View.MeasureSpec.makeMeasureSpec(640,View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(320,View.MeasureSpec.EXACTLY));
            root.layout(0,0,640,320);
            Assert.assertTrue(((View)nav.getParent()).getWidth()>((View)nav.getParent().getParent()).getWidth());
            for(int i=0;i<2;i++){
                find(root,"Einstellungen").performClick();
                Assert.assertNotNull(find(root,"Cockpit gestalten"));
                a.openDrive();
                Assert.assertSame(nav,find(root,"Navi"));
                Assert.assertNotNull(find(root,"Tanken"));
            }
        }
    }

    @Test public void followAcrossNorthAndChangeTarget(){
        MapScene.Axis axis=new MapScene.Axis();
        float a=359;
        for(int i=0;i<80;i++){
            float next=axis.step(a,1,.016f,650);
            Assert.assertTrue(MapScene.arc(a,next)>=-.001f);
            Assert.assertTrue(MapScene.arc(next,1)>=-.001f);
            a=next;
        }
        Assert.assertEquals(0,MapScene.arc(a,1),.01);
        a=axis.step(0,70,.05f,650);
        Assert.assertTrue(axis.step(a,90,.016f,650)>a);
        Assert.assertTrue(axis.step(a,-40,.016f,650)<a);
        Assert.assertEquals(25,axis.step(a,25,.016f,0),0);
    }
    @Test public void turnTimingUsesDisplayFrames(){
        Assert.assertEquals(0,MapScene.frameSeconds(9000000L,8900000L),0);
        Assert.assertEquals(.1,MapScene.frameSeconds(0,500000000L),.00001);
        float[] result=new float[2];
        for(int i=0;i<2;i++){
            int hz=i==0?60:120;
            MapScene.Axis axis=new MapScene.Axis();
            float angle=355;
            for(int frame=1;frame<=hz;frame++){
                float dt=MapScene.frameSeconds((frame-1)*1000000000L/hz,frame*1000000000L/hz);
                float next=axis.step(angle,15,dt,650);
                float step=MapScene.arc(angle,next);
                Assert.assertTrue(step>=-.001f && step<75f/hz);
                Assert.assertTrue(MapScene.arc(next,15)>=-.001f);
                angle=next;
                if(frame==hz/4)result[i]=angle;
            }
            Assert.assertEquals(0,MapScene.arc(angle,15),.03);
        }
        Assert.assertEquals(0,MapScene.arc(result[0],result[1]),.01);
    }
    @Test public void stableReadoutsSkipRedundantUpdates(){
        TextView value=new TextView(RuntimeEnvironment.getApplication());
        java.util.concurrent.atomic.AtomicInteger changes=new java.util.concurrent.atomic.AtomicInteger();
        value.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){changes.incrementAndGet();}
            public void afterTextChanged(android.text.Editable s){}
        });
        DriveUi.updateText(value,"12,4 km");
        DriveUi.updateText(value,new String("12,4 km"));
        Assert.assertEquals(1,changes.get());
        DriveUi.updateText(value,"12,5 km");
        Assert.assertEquals("12,5 km",value.getText().toString());
        DriveUi.updateText(value,"");
        Assert.assertEquals(3,changes.get());
        Assert.assertEquals(0,value.length());
    }

    @Test public void controlsRespectSettingsAndDetachedMap(){
        Activity a=Robolectric.buildActivity(Activity.class).setup().get();
        MapControls controls=new MapControls();
        FrameLayout root=new FrameLayout(a);
        a.setContentView(root);
        CenterButton center=CenterButton.attach(root,()->{});
        Button zoom=new Button(a);
        root.addView(zoom);
        android.content.SharedPreferences p=MotionOptions.prefs(a);
        p.edit().putInt("hide",0).putInt("fade",0).apply();
        controls.bind(center,zoom);
        org.robolectric.shadows.ShadowLooper loop=Shadows.shadowOf(android.os.Looper.getMainLooper());
        loop.idleFor(java.time.Duration.ofSeconds(65));
        Assert.assertEquals(View.VISIBLE,zoom.getVisibility());
        p.edit().putInt("hide",3).apply();
        controls.resume();
        loop.idleFor(java.time.Duration.ofSeconds(3));
        Assert.assertEquals(View.GONE,zoom.getVisibility());
        Assert.assertEquals(View.VISIBLE,center.getVisibility());
        center.performLongClick();
        Assert.assertTrue(MapScene.settings(a).getBoolean("northUp",false));
        controls.pause();
    }
    private static View find(View view,String match){
        if(view instanceof TextView && ((TextView)view).getText().toString().contains(match))return view;
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++){
                View found=find(group.getChildAt(i),match);
                if(found!=null)return found;
            }
        }
        return null;
    }

    @Test public void switchFromSensors() throws Exception {
        try(Store db=new Store(RuntimeEnvironment.getApplication())){
            db.set("intro_seen","true");
            db.set("offline_only","true");
            db.saveVehicleProfile("Auto","AA");
            long bike=db.addVehicle("Motorrad","BB");
            try(org.robolectric.android.controller.ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).create().start()){
                MainActivity a=controller.get();
                java.lang.reflect.Method open=MainActivity.class.getDeclaredMethod("openSensors");
                open.setAccessible(true);
                open.invoke(a);
                View root=a.findViewById(android.R.id.content);
                View selector=find(root,"▾  Auto");
                Assert.assertNotNull(selector);
                DriveService.driving=true;
                // Recording alone must not lock profile selection.
                selector.performClick();
                find(root,"Motorrad").performClick();
                Assert.assertEquals(bike,db.activeVehicle());
                Assert.assertNotNull(find(root,"▾  Motorrad"));
                Assert.assertTrue(find(root,"Live-Sensoren").isSelected());
            }finally{DriveService.driving=false;}
        }
    }

    private void preview(int w,int h) throws Exception {
        Context c=RuntimeEnvironment.getApplication();
        try(Store db=new Store(c)){
            db.set("intro_seen","true");
            db.set("offline_only","true");
            db.saveVehicleProfile("Golf VII","TEST");
        }
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).create().start()){
            MainActivity a=controller.get();
            Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(
                android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.BLUETOOTH_CONNECT);
            long now=android.os.SystemClock.elapsedRealtime();
            DriveService.latest=new TripEngine.Fix(now,System.currentTimeMillis(),48,15,104,4);
            DriveService.driving=true;
            DriveService.tripMeters=12600;
            DriveService.tripStarted=System.currentTimeMillis()-720000;
            DriveService.status="GPS ±4 m";
            java.util.Map<Integer,Double> values=java.util.Map.of(12,2120d,5,87d,66,14.2,47,63d,13,105d);
            ObdClient.latest=new ObdClient.Snapshot(values,java.util.Map.of(12,now,5,now,66,now,47,now,13,now));
            a.refresh();
            View content=a.findViewById(android.R.id.content);
            PhoneBattery battery=content.findViewWithTag("phone-battery");
            Assert.assertNotNull(battery);
            battery.update(new android.content.Intent(android.content.Intent.ACTION_BATTERY_CHANGED)
                    .putExtra(android.os.BatteryManager.EXTRA_LEVEL,84)
                    .putExtra(android.os.BatteryManager.EXTRA_SCALE,100)
                    .putExtra(android.os.BatteryManager.EXTRA_STATUS,android.os.BatteryManager.BATTERY_STATUS_CHARGING));
            content.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
            content.layout(0,0,w,h);
            for(String sensor:new String[]{"87°","Tank 63 %"}){
                View label=find(content,sensor);
                Assert.assertNotNull(sensor,label);
                Assert.assertTrue(sensor+" "+label,label.getWidth()>90 && label.getHeight()>10 && label.getVisibility()==View.VISIBLE);
            }
            int[] location=new int[2];
            battery.getLocationInWindow(location);
            Assert.assertTrue(battery.getText().toString().contains("84 %"));
            Assert.assertTrue("battery "+location[0]+","+location[1]+" "+battery.getWidth()+"x"+battery.getHeight(),
                battery.getWidth()>=54 && battery.getHeight()>=16 && location[1]+battery.getHeight()<=60);
            View target=content.findViewWithTag("gps-center");
            Assert.assertNotNull(target);
            java.util.ArrayList<View> hits=new java.util.ArrayList<>();
            content.findViewsWithText(hits,"Navi",View.FIND_VIEWS_WITH_TEXT);
            Assert.assertTrue(hits.stream().anyMatch(v -> v instanceof Button && v.getWidth()>=48));
            Button nav=(Button)hits.stream().filter(v->v instanceof Button).findFirst().get();
            Assert.assertEquals(w>h?48:62,nav.getHeight());
            Assert.assertEquals(w>h?17:22,nav.getCompoundDrawables()[1].getBounds().height());
            if(w>h){
                int mapWidth=((View)target.getParent()).getWidth();
                Assert.assertEquals(w-24-w/6,mapWidth,1);
                View distance=find(content,"FAHRTSTRECKE"),time=find(content,"FAHRZEIT");
                Rect d=new Rect(),f=new Rect(),dial=new Rect();
                ViewGroup readings=(ViewGroup)distance.getParent();
                SpeedDial speeds=(SpeedDial)((ViewGroup)readings.getParent()).getChildAt(0);
                Assert.assertTrue(speeds.stacked && speeds.dual);
                float previousScale=Math.min((w/5-6)/146f,speeds.getHeight()/148f);
                Assert.assertEquals(previousScale,speeds.stackedScale(),.0001f);
                Paint digits=new Paint(Paint.ANTI_ALIAS_FLAG);
                digits.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
                digits.setTextSize(41);
                float numberWidth=digits.measureText("888");
                digits.setTextSize(12);
                Assert.assertTrue((numberWidth+5+digits.measureText("km/h"))*previousScale
                        <=speeds.getWidth()-4);
                distance.getDrawingRect(d);
                View duration=readings.getChildAt(readings.indexOfChild(time)+1);
                duration.getDrawingRect(f);
                speeds.getDrawingRect(dial);
                ((ViewGroup)content).offsetDescendantRectToMyCoords(distance,d);
                ((ViewGroup)content).offsetDescendantRectToMyCoords(duration,f);
                ((ViewGroup)content).offsetDescendantRectToMyCoords(speeds,dial);
                Assert.assertTrue(dial+" "+d+" "+f,dial.left>mapWidth && dial.height()>=96 &&
                        dial.bottom<=d.top && d.bottom<f.top && f.bottom<=h-54);
                int[] pos=new int[2];nav.getLocationInWindow(pos);
                for(String label:new String[]{"Radar","Fahren","Tanken","Einstellungen"}){
                    Button tab=(Button)find(content,label);
                    int[] xy=new int[2];tab.getLocationInWindow(xy);
                    Assert.assertEquals(pos[1],xy[1]);
                    Assert.assertTrue(tab.getWidth()>=48 && tab.getHeight()>=48);
                }
            }
            Assert.assertTrue(((View)target.getParent()).getHeight()>=(w>h?240:125));
            hits.clear();
            content.findViewsWithText(hits,"OBD",View.FIND_VIEWS_WITH_TEXT);
            Assert.assertTrue(hits.isEmpty());
            content.findViewsWithText(hits,"GPS",View.FIND_VIEWS_WITH_TEXT);
            Assert.assertTrue(hits.isEmpty());
            Assert.assertTrue(target.getWidth()>=48);
            Assert.assertTrue(target.getHeight()>=48);
            Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            content.draw(new Canvas(image));
            File output=new File("build/preview-"+w+".png");
            try(FileOutputStream out=new FileOutputStream(output)){image.compress(Bitmap.CompressFormat.PNG,100,out);}
            int before=((View)target.getParent()).getHeight();
            org.robolectric.shadows.ShadowLooper loop=Shadows.shadowOf(android.os.Looper.getMainLooper());
            loop.idleFor(java.time.Duration.ofSeconds(9));
            Assert.assertEquals(View.VISIBLE,target.getVisibility());
            loop.idleFor(java.time.Duration.ofMillis(1550));
            Assert.assertEquals(View.GONE,target.getVisibility());
            content.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
            content.layout(0,0,w,h);
            Assert.assertTrue(((View)target.getParent()).getHeight()>=before+(w>h?54:100));
            content.draw(new Canvas(image));
            try(FileOutputStream out=new FileOutputStream("build/preview-"+w+"-idle.png")){
                image.compress(Bitmap.CompressFormat.PNG,100,out);
            }
            for(int action:new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP}) {
                MotionEvent event=MotionEvent.obtain(0,0,action,action==MotionEvent.ACTION_DOWN ? 100 : 101,h-100,0);
                a.dispatchTouchEvent(event);
                event.recycle();
            }
            Assert.assertEquals(View.VISIBLE,target.getVisibility());
            Assert.assertTrue(target.isSelected());
        }
    }
}
