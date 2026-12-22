package at.mlautner.morlidrive;

import android.view.MotionEvent;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static android.view.MotionEvent.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class MapGestureTest {
    private final MapControls.Drag drag=new MapControls.Drag();
    private final View view=new View(RuntimeEnvironment.getApplication());
    private boolean follow=true;
    private long time;

    private void send(int action,int count,float x){
        PointerCoords[] coords=new PointerCoords[count];
        PointerProperties[] pointers=new PointerProperties[count];
        for(int i=0;i<count;i++){
            coords[i]=new PointerCoords();
            coords[i].x=x+100*i;coords[i].y=100;
            pointers[i]=new PointerProperties();
            pointers[i].id=i;pointers[i].toolType=TOOL_TYPE_FINGER;
        }
        MotionEvent e=MotionEvent.obtain(0,++time,action,count,pointers,coords,
                0,0,1,1,0,0,android.view.InputDevice.SOURCE_TOUCHSCREEN,0);
        drag.touch(view,e,follow,()->follow=false,()->follow=true);
        e.recycle();
    }

    private void pinch(){
        send(ACTION_POINTER_DOWN | (1<<ACTION_POINTER_INDEX_SHIFT),2,90);
        send(ACTION_MOVE,2,200);
        send(ACTION_POINTER_UP | (1<<ACTION_POINTER_INDEX_SHIFT),2,200);
        send(ACTION_MOVE,1,240);
        send(ACTION_UP,1,240);
    }

    @Test public void twoFingersKeepArrowEvenWithTrailingMove(){
        send(ACTION_DOWN,1,90);
        pinch();
        assertTrue(follow);
        send(ACTION_DOWN,1,90);
        send(ACTION_MOVE,1,300);
        assertFalse(follow);
    }

    @Test public void secondFingerRestoresFollowAfterEarlySlip(){
        send(ACTION_DOWN,1,10);
        send(ACTION_MOVE,1,90);
        assertFalse(follow);
        pinch();
        assertTrue(follow);
    }

    @Test public void zoomOnManuallyPannedMapDoesNotRecenter(){
        follow=false;
        send(ACTION_DOWN,1,90);
        pinch();
        assertFalse(follow);
    }
}
