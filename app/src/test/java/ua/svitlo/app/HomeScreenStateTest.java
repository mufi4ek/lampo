package ua.svitlo.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class HomeScreenStateTest {
 @Test public void navigationMapping() {
  assertEquals(0, HomeScreenState.navIndex111(0));
  assertEquals(1, HomeScreenState.navIndex111(3));
  assertEquals(2, HomeScreenState.navIndex111(1));
 }
 @Test public void defaults() {
  assertEquals("compact", HomeScreenState.homeMode(null));
  assertFalse(HomeScreenState.simpleHome(null));
  assertEquals("Графік відключень", HomeScreenState.blockLabel("today"));
 }
}
