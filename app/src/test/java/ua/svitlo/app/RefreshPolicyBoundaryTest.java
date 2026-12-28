package ua.svitlo.app;
import org.junit.Test;
import static org.junit.Assert.*;

public class RefreshPolicyBoundaryTest {
 @Test public void publicationOrdering() {
  assertFalse(RefreshPolicy132.prefer(0,100,0,0));
  assertFalse(RefreshPolicy132.prefer(1,100,2,0));
  assertTrue(RefreshPolicy132.prefer(2,0,1,100));
  assertFalse(RefreshPolicy132.prefer(2,99,2,100));
  assertTrue(RefreshPolicy132.prefer(2,100,2,100));
 }
 @Test public void coalescingAndClockRollback() {
  assertFalse(RefreshPolicy132.reuse(-1,0,10));
  assertFalse(RefreshPolicy132.reuse(10,9,10));
  assertTrue(RefreshPolicy132.reuse(10,19,10));
  assertFalse(RefreshPolicy132.reuse(10,20,10));
  assertTrue(RefreshPolicy132.due(10,9,10));
  assertFalse(RefreshPolicy132.due(10,19,10));
  assertTrue(RefreshPolicy132.due(10,20,10));
 }
 @Test public void conditionalResponseRequiresMatchingCache() {
  assertFalse(RefreshPolicy132.conditional(false,"a","a"));
  assertFalse(RefreshPolicy132.conditional(true,null,"a"));
  assertFalse(RefreshPolicy132.conditional(true,"","a"));
  assertFalse(RefreshPolicy132.conditional(true,"a","b"));
  assertTrue(RefreshPolicy132.conditional(true,"a",null));
  assertTrue(RefreshPolicy132.conditional(true,"a","a"));
 }
 @Test public void invalidFreshnessNeverRenewsCache() {
  long now=1000000L;
  assertEquals(900000L,RefreshPolicy132.checkedAt(null,304,900000L,now,false));
  assertEquals(0L,RefreshPolicy132.checkedAt(null,304,1300001L,now,true));
  assertEquals(0L,RefreshPolicy132.checkedAt("invalid",200,0,now,true));
  assertEquals(0L,RefreshPolicy132.checkedAt("9223372036854775807",200,0,now,true));
  assertEquals(0L,RefreshPolicy132.checkedAt("1301",200,0,now,true));
  assertEquals(1300000L,RefreshPolicy132.checkedAt("1300",200,0,now,false));
  assertEquals(now,RefreshPolicy132.checkedAt(null,200,0,now,true));
  assertEquals(0L,RefreshPolicy132.checkedAt(null,200,0,now,false));
 }
}
