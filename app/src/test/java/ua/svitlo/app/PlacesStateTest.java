package ua.svitlo.app;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import java.util.Arrays;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.Config(sdk = 34, application = android.app.Application.class, manifest = org.robolectric.annotation.Config.NONE)
public class PlacesStateTest {
 @Test public void pinnedFirstAndStableOrder() throws Exception {
  JSONArray a=new JSONArray();
  a.put(new JSONObject());a.put(new JSONObject().put("pinned",true));a.put(JSONObject.NULL);a.put(new JSONObject().put("pinned",true));a.put(new JSONObject());
  assertEquals(Arrays.asList(1,3,0,4),PlacesState.placeOrder(a));
 }
 @Test public void emptyList() {assertTrue(PlacesState.placeOrder(new JSONArray()).isEmpty());}
}
