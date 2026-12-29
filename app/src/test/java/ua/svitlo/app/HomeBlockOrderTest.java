package ua.svitlo.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class HomeBlockOrderTest {
 @Test public void scheduleAlwaysPrecedesOptionalBlocks(){
  java.util.List<String> order=HomeScreen.blockOrder("community,planner125,today,community");
  assertEquals("today",order.get(0));assertEquals("community",order.get(1));assertEquals("planner125",order.get(2));
  assertEquals(HomeScreen.HOME_DEFAULT.length,order.size());
 }
}
