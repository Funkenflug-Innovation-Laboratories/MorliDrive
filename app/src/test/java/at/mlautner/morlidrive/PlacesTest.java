package at.mlautner.morlidrive;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.mapsforge.core.model.LatLong;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class PlacesTest {
    @Test public void saveReopenReplaceAndRemove(){
        android.content.Context context=RuntimeEnvironment.getApplication();
        Places list=new Places(context);
        LatLong p=new LatLong(47.07,15.43);
        list.save(" Büro ",p);
        assertEquals(p,new Places(context).all().get("Büro"));
        list.save("Büro",new LatLong(48,16));
        assertEquals(1,list.all().size());
        assertEquals(48,list.all().get("Büro").latitude,0.00001);
        list.remove("Büro");
        assertTrue(new Places(context).all().isEmpty());
    }
}
