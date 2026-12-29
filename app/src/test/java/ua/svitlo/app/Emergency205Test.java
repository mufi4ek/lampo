package ua.svitlo.app;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.json.JSONObject;
import java.time.*;
import java.time.format.DateTimeFormatter;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, application=android.app.Application.class)
public class Emergency205Test {
 @Test public void noticeWithoutSlotsIsValidAndNeverPredictsPower() throws Exception {
  ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);
  JSONObject d=new JSONObject().put("regionId","kyiv-region").put("fact",new JSONObject().put("update",now.format(DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm"))).put("data",new JSONObject())).put("attention",new JSONObject().put("text","Екстрені відключення. Стабілізаційні графіки не діють.")).put("lastUpdateStatus",new JSONObject().put("ok",true));
  long ms=now.toInstant().toEpochMilli();
  assertTrue(ScheduleData.usable(d,"kyiv-region"));
  assertTrue(Alerts.valid(d,"kyiv-region"));
  assertEquals("suspended",Reliability.freshness(d,"kyiv-region",ms,ms));
  assertEquals("stale",Reliability.freshness(d,"kyiv-region",ms-3600000,ms));
  assertEquals("missing",Reliability.freshness(d,"kyiv",ms,ms));
  d.getJSONObject("fact").getJSONObject("data").put(String.valueOf(now.toLocalDate().atStartOfDay(Schedule.ZONE).toEpochSecond()),new JSONObject().put("GPV1.1",new JSONObject().put("1","yes")));
  assertFalse(ScheduleData.hasSlots(ScheduleData.slots(d,"GPV1.1",now.toLocalDate())));
  assertFalse(ScheduleData.hasSlots(Alerts.slots(d,now.toLocalDate(),"GPV1.1")));
 }
}
