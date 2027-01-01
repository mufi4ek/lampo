package ua.svitlo.app;

import android.app.Application;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.time.LocalDateTime;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class)
public class OperationalOrder208Test {
 private static final long NOW=LocalDateTime.of(2026,12,30,12,0).atZone(Schedule.ZONE).toInstant().toEpochMilli();
 private JSONObject plan() throws Exception {
  return new JSONObject().put("regionId","kyiv-region").put("sourceOrigin","official")
    .put("fact",new JSONObject().put("update","30.12.2026 11:55").put("data",new JSONObject()));
 }
 private JSONObject event(String kind,long post,long stamp)throws Exception{
  JSONObject d=plan().put("publicationKind","notice");
  d.getJSONObject("fact").put("update","30.12.2026 11:00");
  d.put("operationalEvent",new JSONObject().put("kind",kind).put("scope","uncertain".equals(kind)?"unknown":"region")
    .put("region","kyiv-region").put("sourceId","notice:dtek").put("postId",post).put("publishedAt",stamp/1000)
    .put("url","https://t.me/dtek_ua/"+post));
  if("emergency".equals(kind))d.put("operationalNotice",new JSONObject().put("kind","emergency").put("scope","region").put("publishedAt",stamp/1000));
  return d;
 }
 private boolean prefer(JSONObject a,JSONObject b){return OperationalOrder208.prefer(a,NOW,b,NOW,NOW);}
 @Test public void emergencyTakesPrecedenceOverNewerSchedule()throws Exception{
  JSONObject e=event("emergency",501,NOW-3600000);
  assertTrue(prefer(e,plan()));
  assertFalse(prefer(plan(),e));
  assertTrue(ScheduleData.compact(e).has("operationalEvent"));
 }
 @Test public void restorationAndReplay()throws Exception{
  JSONObject e=event("emergency",501,NOW-3600000),r=event("restored",502,NOW-1800000);
  assertTrue(prefer(r,e));assertFalse(prefer(e,r));assertFalse(prefer(plan(),r));
 }
 @Test public void rejectWrongRegionOrUntrustedMetadata()throws Exception{
  JSONObject e=event("emergency",501,NOW-3600000);
  e.getJSONObject("operationalEvent").put("region","kyiv");
  assertFalse(prefer(e,plan()));
  e=event("emergency",501,NOW-3600000).put("sourceOrigin","third-party-mirror");
  assertFalse(prefer(e,plan()));
  e=event("emergency",501,NOW+360000);assertFalse(prefer(e,plan()));
 }
 @Test public void supersededCannotBeReplayed()throws Exception{
  JSONObject e=event("emergency",501,NOW-3600000),s=plan();
  s.put("operationalEvent",new JSONObject(e.getJSONObject("operationalEvent").toString())
    .put("kind","superseded").put("supersededAt",(NOW-300000)/1000));
  assertTrue(prefer(s,e));assertFalse(prefer(e,s));
 }
 @Test public void sameEventStillOrdersActualSchedules()throws Exception{
  JSONObject a=event("restored",502,NOW-3600000),b=new JSONObject(a.toString());
  b.getJSONObject("fact").put("update","30.12.2026 11:55");
  assertTrue(prefer(b,a));assertFalse(prefer(a,b));
 }
 @Test public void oblastRssProvenanceAndCrossSourceTie()throws Exception{
  JSONObject a=event("emergency",501,NOW-3600000),b=event("restored",123,NOW-3600000);
  b.getJSONObject("operationalEvent").put("sourceId","notice:koda").put("url","https://koda.gov.ua/?p=123");
  assertTrue(prefer(b,plan()));assertFalse(prefer(b,a));assertTrue(prefer(a,b));
  b.getJSONObject("operationalEvent").put("url","https://evil.example/?p=123");
  assertFalse(prefer(b,plan()));
 }
}
