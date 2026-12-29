package ua.svitlo.app;
import org.junit.Test;
import java.time.*;
import static org.junit.Assert.*;
public class HomeStatusTextTest {
 @Test public void rendersConfirmedTargetAndCountdown(){
  ZonedDateTime now=ZonedDateTime.of(2026,12,29,9,4,0,0,Schedule.ZONE);
  long target=now.plusMinutes(56).toInstant().toEpochMilli();
  assertEquals("до 10:00",HomeStatusText.until(target,now));
  assertEquals("За графіком · ще 56 хв",HomeStatusText.caption(target,now,false));
 }
 @Test public void savedAndMidnightRemainExplicit(){
  ZonedDateTime now=ZonedDateTime.of(2026,12,29,23,30,0,0,Schedule.ZONE);
  long target=now.plusMinutes(30).toInstant().toEpochMilli();
  assertEquals("до 00:00",HomeStatusText.until(target,now));
  assertEquals("Збережений графік · завтра · ще 30 хв",HomeStatusText.caption(target,now,true));
  assertEquals("Час невідомий",HomeStatusText.until(0,now));
 }
}
