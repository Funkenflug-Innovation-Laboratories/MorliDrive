package at.mlautner.morlidrive;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import java.util.ArrayList;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class TripStartTest {
    @Test public void initialPositionsAndTotalAreCommittedTogether(){
        try(Store db=new Store(RuntimeEnvironment.getApplication())){
            TripEngine e=new TripEngine();
            ArrayList<TripEngine.Fix> fixes=new ArrayList<>();
            for(int i=0;i<=10;i++){
                TripEngine.Fix f=new TripEngine.Fix(1000L*i,1700000000000L+i*1000,47,15+.0001*i,36,3);
                fixes.add(f); e.accept(f);
            }
            assertTrue(e.active);
            String trip=Long.toString(db.startBuffered(fixes,e.distanceM));
            assertEquals(11,db.sum("SELECT COUNT(DISTINCT time) FROM points WHERE trip=?",trip),0);
            assertEquals(11,db.sum("SELECT COUNT(DISTINCT lon) FROM points WHERE trip=?",trip),0);
            assertEquals(e.distanceM,db.sum("SELECT meters FROM trips WHERE id=?",trip),.001);
            fixes.add(null);
            try { db.startBuffered(fixes,e.distanceM);fail(); }catch(NullPointerException expected){}
            assertEquals(1,db.sum("SELECT COUNT(*) FROM trips"),0);
            assertEquals(11,db.sum("SELECT COUNT(*) FROM points"),0);
        }
    }

    @Test public void soundIsOptIn(){
        assertFalse(SpeedWarning.prefs(RuntimeEnvironment.getApplication()).getBoolean("sound",false));
        assertFalse(SpeedWarning.above(56,0,0));
        assertFalse(SpeedWarning.above(55,50,5));
        assertTrue(SpeedWarning.above(55.1,50,5));
    }
}
