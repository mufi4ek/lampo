package ua.svitlo.app;

import android.app.Application;
import android.app.NotificationManager;
import android.content.Context;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class AlertsBoundaryTest {
 private Context context;
 @Before public void setup() {
  context=RuntimeEnvironment.getApplication();
  Alerts.settings(context).edit().clear().commit();
  Alerts.cache(context).edit().clear().commit();
  shadowOf(context.getSystemService(NotificationManager.class)).setNotificationsEnabled(true);
 }
 @Test public void selectsOnlyEnabledPlacesAndHandlesMalformedPreferences() throws Exception {
  Alerts.settings(context).edit().putString("addresses","broken").commit();
  assertTrue(Alerts.active(context).isEmpty());
  assertNull(Alerts.pinned(context));
  JSONObject first=new JSONObject().put("notify",false).put("pinned",true).put("address","Test A");
  JSONObject second=new JSONObject().put("notify",true).put("address","Test B");
  Alerts.settings(context).edit().putString("addresses",new JSONArray().put("bad").put(first).put(second).toString()).commit();
  assertEquals(1,Alerts.active(context).size());
  assertEquals("Test B",Alerts.active(context).get(0).getString("address"));
  assertEquals("Test A",Alerts.pinned(context).getString("address"));
 }
 @Test public void channelsAndPermissionGate() {
  for(String kind : new String[]{"before","restore","change","emergency","cancel","tomorrow","charge","test","discrepancy","vote"}) {
   assertEquals(Alerts.CHANNEL+"_"+kind,Alerts.channel("address|"+kind));
   assertTrue(Alerts.channelAllowed(context,"address|"+kind));
  }
  assertEquals(Alerts.CHANNEL+"_before",Alerts.channel("unknown"));
  NotificationManager manager=context.getSystemService(NotificationManager.class);
  shadowOf(manager).setNotificationsEnabled(false);
  assertFalse(Alerts.channelAllowed(context,"address|before"));
  assertFalse(Alerts.once(context,"permission-denied"));
  assertFalse(Alerts.cache(context).contains("sent_permission-denied"));
 }
 @Test public void operatorNoticeAndLabels() throws Exception {
  assertEquals("",Alerts.notice(new JSONObject()));
  JSONObject data=new JSONObject().put("attention",new JSONObject().put("text","  Аварійні відключення  "));
  assertEquals("Аварійні відключення",Alerts.notice(data));
  assertTrue(Alerts.emergency(Alerts.notice(data)));
  assertTrue(Alerts.emergency("ЕКСТРЕНІ графіки не діють"));
  assertFalse(Alerts.emergency("Планові відключення"));
  assertFalse(Alerts.emergency("Аварія"));
  assertEquals(64,Alerts.noticeEvent("example").length());
  assertNotEquals(Alerts.noticeEvent("example"),Alerts.noticeEvent("other"));
  JSONObject p=new JSONObject().put("address"," Test ").put("group","GPV3.2");
  assertEquals("Test · черга 3.2",Alerts.notificationLabel(p));
  p.put("name"," Home ");
  assertEquals("Home · черга 3.2",Alerts.notificationLabel(p));
  assertEquals("Адреса · черга ",Alerts.notificationLabel(new JSONObject()));
  assertFalse(Alerts.quiet(new JSONObject()));
  assertTrue(Alerts.quiet(new JSONObject().put("quiet",true).put("quietStart",7).put("quietEnd",7)));
 }
 @Test public void schedulePayloadAndPublication() throws Exception {
  LocalDate day=LocalDate.of(2026,12,28);
  String stamp=Long.toString(day.atStartOfDay(Schedule.ZONE).toEpochSecond());
  JSONObject group=new JSONObject().put("1","first").put("2","yes");
  JSONObject fact=new JSONObject().put("update","28.12.2026 01:30").put("data",
   new JSONObject().put("invalid",new JSONObject()).put(stamp,new JSONObject().put("GPV3.2",group)));
  JSONObject data=new JSONObject().put("fact",fact);
  int[] cells=Alerts.slots(data,day,"GPV3.2");
  assertEquals(48,cells.length);
  assertEquals(Schedule.OFF,cells[0]); assertEquals(Schedule.ON,cells[1]);
  assertEquals(Schedule.ON,cells[2]); assertEquals(Schedule.UNKNOWN,cells[47]);
  assertArrayEquals(new int[48],Alerts.slots(data,day,"missing"));
  assertArrayEquals(new int[48],Alerts.slots(data,day.plusDays(1),"GPV3.2"));
  assertEquals(LocalDateTime.of(2026,12,28,1,30).atZone(Schedule.ZONE).toInstant().toEpochMilli(),Alerts.publication(data));
  assertEquals(0L,Alerts.publication(new JSONObject()));
 }
 @Test public void oldReminderKeysExpireWithoutDeletingOtherCache() {
  long now=System.currentTimeMillis();
  Alerts.cache(context).edit().putLong("sent_old",now-5*24*60*60000L)
   .putLong("sent_recent",now).putString("data_kyiv","{}")
   .putLong("sent_address|before|123",now).commit();
  assertTrue(Alerts.legacySent(context,"address","before",123,15));
  assertFalse(Alerts.legacySent(context,"address","before",123,5));
  Alerts.clean(context);
  assertFalse(Alerts.cache(context).contains("sent_old"));
  assertTrue(Alerts.cache(context).contains("sent_recent"));
  assertTrue(Alerts.cache(context).contains("data_kyiv"));
 }
 @Test public void notificationDeliveryIsDeduplicatedAndPrivate() throws Exception {
  String id="kyiv|GPV3.2|Test|before";
  assertTrue(Alerts.sendOnce(context,id,"event-one","Test title","Test body"));
  assertFalse(Alerts.sendOnce(context,id,"event-one","Test title","Test body"));
  android.app.NotificationManager manager=context.getSystemService(android.app.NotificationManager.class);
  android.app.Notification note=shadowOf(manager).getNotification(id,id.hashCode());
  assertNotNull(note);
  assertEquals(android.app.Notification.VISIBILITY_PRIVATE,note.visibility);
  assertTrue(Alerts.cache(context).contains("sent_event-one"));
 }
 @Test public void disabledStatusAndEmptyScheduleCancelJobs() {
  Alerts.settings(context).edit().putBoolean("ongoing",false).commit();
  assertEquals(Long.MAX_VALUE,Alerts.status(context));
  Alerts.scheduleStatusRestore(context);
  Alerts.configure(context,false);
  android.app.job.JobScheduler jobs=context.getSystemService(android.app.job.JobScheduler.class);
  assertNull(jobs.getPendingJob(Alerts.STATUS_RESTORE));
  assertNull(jobs.getPendingJob(Alerts.PERIODIC));
  assertNull(jobs.getPendingJob(Alerts.NOW));
 }
 @Test public void invalidPayloadNeverReplacesCachedSchedule() throws Exception {
  Alerts.cache(context).edit().putString("data_kyiv","{\"marker\":true}").commit();
  Alerts.accept(context,"kyiv",new JSONObject());
  assertTrue(Alerts.read(context,"kyiv").getBoolean("marker"));
  assertFalse(Alerts.valid(new JSONObject(),"kyiv"));
  assertFalse(Alerts.valid(null,"kyiv"));
  Alerts.cache(context).edit().putString("data_kyiv","broken").commit();
  assertEquals(0,Alerts.read(context,"kyiv").length());
 }
 @Test public void regionSelectionDeduplicatesAndIgnoresEmptyRegions() throws Exception {
  Alerts.settings(context).edit().putString("powerMode150","normal").putString("addresses",new JSONArray()
   .put(new JSONObject().put("region","kyiv").put("notify",true))
   .put(new JSONObject().put("region","kyiv").put("notify",false))
   .put(new JSONObject().put("region","").put("notify",true))
   .put(new JSONObject().put("region","odesa").put("notify",false)).toString()).commit();
  assertTrue(Alerts.regions(context).contains("kyiv"));
  assertTrue(Alerts.regions(context).contains("odesa"));
  assertFalse(Alerts.regions(context).contains(""));
 }
 @Test public void reminderLeadNormalizationAndPlaceIdentity() throws Exception {
  JSONObject p=new JSONObject().put("region","kyiv").put("group","GPV3.2").put("address","Test")
   .put("notifyLeads",new JSONArray().put(15).put(5).put(15))
   .put("restoreLeads",new JSONArray().put(30).put(10));
  assertArrayEquals(new int[]{5,15},Alerts.leads(p,false));
  assertArrayEquals(new int[]{10,30},Alerts.leads(p,true));
  assertEquals("kyiv|GPV3.2|Test",Alerts.key(p));
  assertFalse(Alerts.enabled(null));
  assertFalse(Alerts.enabled(p));
 }

 private JSONObject payload(LocalDate date, String updated, String state) throws Exception {
  String stamp=Long.toString(date.atStartOfDay(Schedule.ZONE).toEpochSecond());
  JSONObject hours=new JSONObject();
  for(int i=1;i<=24;i++)hours.put(Integer.toString(i),state);
  return new JSONObject().put("regionId","kyiv").put("fact",new JSONObject()
   .put("update",updated).put("data",new JSONObject().put(stamp,new JSONObject().put("GPV3.2",hours))));
 }
 private String todayStamp() {
  return java.time.ZonedDateTime.now(Schedule.ZONE).format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm"));
 }
 @Test public void rejectsWrongRegionFailedPublicationAndMissingToday() throws Exception {
  LocalDate today=LocalDate.now(Schedule.ZONE);
  JSONObject data=payload(today,todayStamp(),"yes");
  assertTrue(Alerts.valid(data,"kyiv"));
  assertFalse(Alerts.valid(data,"odesa"));
  data.put("lastUpdateStatus",new JSONObject().put("ok",false));
  assertFalse(Alerts.valid(data,"kyiv"));
  data.put("lastUpdateStatus",new JSONObject().put("status","error"));
  assertFalse(Alerts.valid(data,"kyiv"));
  assertFalse(Alerts.valid(payload(today.minusDays(1),todayStamp(),"yes"),"kyiv"));
  assertFalse(Alerts.valid(payload(today,"invalid","yes"),"kyiv"));
 }
 @Test public void detectsOnlyConfirmedFutureChanges() throws Exception {
  LocalDate tomorrow=LocalDate.now(Schedule.ZONE).plusDays(1);
  JSONObject on=payload(tomorrow,todayStamp(),"yes"), off=payload(tomorrow,todayStamp(),"no");
  assertTrue(Alerts.differentFuture(on,off,"GPV3.2"));
  assertFalse(Alerts.differentFuture(on,on,"GPV3.2"));
  assertFalse(Alerts.differentFuture(on,new JSONObject(),"GPV3.2"));
  assertFalse(Alerts.differentFuture(on,off,"missing"));
 }
 @Test public void statusWithoutDataIsPrivateAndRemovedWhenDisabled() throws Exception {
  JSONObject place=new JSONObject().put("region","kyiv").put("group","GPV3.2")
    .put("pinned",true).put("name","Test");
  Alerts.settings(context).edit().putString("addresses",new JSONArray().put(place).toString()).commit();
  NotificationManager manager=context.getSystemService(NotificationManager.class);
  assertEquals(Long.MAX_VALUE,Alerts.status(context));
  android.app.Notification note=shadowOf(manager).getNotification(Alerts.STATUS_ID);
  assertNotNull(note);
  assertEquals(android.app.Notification.VISIBILITY_PRIVATE,note.visibility);
  assertNotNull(note.publicVersion);
  assertEquals(android.app.Notification.VISIBILITY_PUBLIC,note.publicVersion.visibility);
  Alerts.settings(context).edit().putBoolean("ongoing",false).commit();
  assertEquals(Long.MAX_VALUE,Alerts.status(context));
  assertNull(shadowOf(manager).getNotification(Alerts.STATUS_ID));
 }
 @Test public void reminderSkipsPastAndLegacyEventsAndPostsFutureOnce() throws Exception {
  JSONObject place=new JSONObject().put("region","kyiv").put("group","GPV3.2").put("name","Test");
  String id=Alerts.key(place);
  long now=System.currentTimeMillis(), future=now+10*Alerts.MINUTE;
  Alerts.reminder(context,place,"before",now-Alerts.MINUTE,15);
  assertFalse(Alerts.cache(context).contains("sent_"+Alerts.eventKey(id,"before",now-Alerts.MINUTE,15)));
  Alerts.cache(context).edit().putLong("sent_"+id+"|restore|"+future,now).commit();
  Alerts.reminder(context,place,"restore",future,15);
  assertFalse(Alerts.cache(context).contains("sent_"+Alerts.eventKey(id,"restore",future,15)));
  Alerts.reminder(context,place,"before",future,10);
  assertTrue(Alerts.cache(context).contains("sent_"+Alerts.eventKey(id,"before",future,10)));
  Alerts.reminder(context,place,"charge",future,10);
  assertTrue(Alerts.cache(context).contains("sent_"+Alerts.eventKey(id,"charge",future,10)));
 }
}
