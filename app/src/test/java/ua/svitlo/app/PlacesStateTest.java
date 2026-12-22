package ua.svitlo.app;
import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;
public class PlacesStateTest {
 @Test public void pinnedFirstAndStableOrder(){
  assertEquals(Arrays.asList(1,3,0,4),PlacesState.placeOrder(5,i->i!=2,i->i==1||i==3));
 }
 @Test public void emptyList(){assertTrue(PlacesState.placeOrder(0,i->false,i->false).isEmpty());}
}
