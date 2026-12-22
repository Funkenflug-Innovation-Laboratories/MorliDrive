package at.mlautner.morlidrive;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.json.JSONObject;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class FuelTagsTest {
    @Test public void onlyOneConfiguredVehicleMayOwnReceipt() throws Exception {
        try(Store db=new Store(RuntimeEnvironment.getApplication())){
            db.set("paperless_url","https://one.example");
            long one=db.activeVehicle();
            JSONObject receipt=new JSONObject("{\"tags\":[7,11]}");
            assertFalse(new FuelTags(db).accepts(receipt));
            assertFalse(new FuelTags(db).select(7,"Tankbeleg"));
            assertTrue(new FuelTags(db).select(11,"Car"));
            assertTrue(new FuelTags(db).accepts(receipt));
            long two=db.addVehicle("Bike","AB123");
            db.selectVehicle(two);
            assertFalse(new FuelTags(db).select(11,"Car"));
            assertTrue(new FuelTags(db).select(12,"Bike"));
            assertFalse(new FuelTags(db).accepts(receipt));
            JSONObject both=new JSONObject("{\"tags\":[7,11,12]}");
            assertFalse(new FuelTags(db).accepts(both));
            db.selectVehicle(one);
            assertFalse(new FuelTags(db).accepts(both));
            assertTrue(new FuelTags(db).accepts(receipt));
            db.set("paperless_url","https://other.example");
            assertFalse(new FuelTags(db).accepts(receipt));
        }
    }
}
