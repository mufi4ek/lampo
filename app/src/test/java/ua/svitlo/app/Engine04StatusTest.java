package ua.svitlo.app;

import android.app.Application;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.time.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class)
public class Engine04StatusTest {
 private static final long NOW=LocalDateTime.of(2026,12,30,12,0).atZone(Schedule.ZONE).toInstant().toEpochMilli();
 private JSONObject emergency() throws Exception {
  return new JSONObject().put("regionId","kyiv-region").put("sourceOrigin","official")
   .put("sourceKind","dtek-mirror").put("publicationKind","notice")
   .put("fact",new JSONObject().put("update","30.12.2026 11:00").put("data",new JSONObject()))
   .put("dataStatus",new JSONObject().put("mode","emergency").put("freshness","current"))
   .put("operationalNotice",new JSONObject().put("publishedAt",NOW/1000))
   .put("scheduleSuspended",true).put("lastUpdateStatus",new JSONObject().put("ok",true));
 }
 @Test public void acceptsNoticeWithoutHoursAndPreservesCompactFields() throws Exception {
  JSONObject d=emergency();
  assertTrue(ScheduleData.usable(d,"kyiv-region"));
  assertTrue(Alerts.valid(d,"kyiv-region"));
  assertEquals(NOW,Alerts.publication(d));
  JSONObject c=ScheduleData.compact(d);
  assertEquals("official",c.optString("sourceOrigin"));
  assertEquals("emergency",c.getJSONObject("dataStatus").getString("mode"));
  assertEquals("suspended",Reliability.freshness(c,"kyiv-region",NOW,NOW));
  assertEquals("stale",Reliability.freshness(c,"kyiv-region",NOW,NOW+Reliability.FRESH));
 }
 @Test public void mirrorAndUnknownModeAreNotConfirmedEmergency() throws Exception {
  JSONObject d=emergency();
  d.put("sourceOrigin","third-party-mirror");
  assertFalse(Reliability.suspended(d));
  assertFalse(ScheduleData.usable(d,"kyiv-region"));
  d=emergency();
  d.getJSONObject("dataStatus").put("mode","unknown");
  assertEquals("stale",Reliability.freshness(d,"kyiv-region",NOW,NOW));
 }
 @Test public void staleNoticeCannotClaimEmergency() throws Exception {
  JSONObject d=emergency();
  d.getJSONObject("operationalNotice").put("publishedAt",NOW/1000-21600);
  assertEquals("stale",Reliability.freshness(d,"kyiv-region",NOW,NOW));
  assertFalse(Reliability.showSaved131(d,"kyiv-region",new int[]{Schedule.ON}));
 }
}
