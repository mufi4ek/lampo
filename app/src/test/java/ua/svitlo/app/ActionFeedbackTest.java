package ua.svitlo.app;
import org.junit.Test;
import static org.junit.Assert.*;

public class ActionFeedbackTest {
 @Test public void remainingMatchesExistingGuard(){
  assertEquals(15000,ActionFeedback.remaining(1000,1000,15000));
  assertEquals(1,ActionFeedback.remaining(1000,15999,15000));
  assertEquals(0,ActionFeedback.remaining(1000,16000,15000));
  assertEquals(0,ActionFeedback.remaining(1000,999,15000));
  assertEquals(0,ActionFeedback.remaining(0,10,15000));
 }
 @Test public void secondsRoundUpAndMinutesAreReadable(){
  assertEquals("15 с",ActionFeedback.waitText(14999));
  assertEquals("1 с",ActionFeedback.waitText(1));
  assertEquals("1 хв 1 с",ActionFeedback.waitText(60001));
  assertTrue(ActionFeedback.refreshWait(5000).contains("5 с"));
 }
 @Test public void noInventedRetryTime(){
  assertEquals(60000,ActionFeedback.retryMillis("60"));
  assertEquals(0,ActionFeedback.retryMillis(null));
  assertEquals(0,ActionFeedback.retryMillis("invalid"));
  assertEquals(0,ActionFeedback.retryMillis("-1"));
  assertEquals(0,ActionFeedback.retryMillis("9999999999999999999"));
  assertTrue(ActionFeedback.limit(60000).contains("1 хв"));
  assertFalse(ActionFeedback.limit(0).matches(".*[0-9].*"));
 }
}
