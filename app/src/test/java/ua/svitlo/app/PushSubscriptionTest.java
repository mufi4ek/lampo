package ua.svitlo.app;

import android.app.Application;
import android.app.NotificationManager;
import android.content.Context;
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
public class PushSubscriptionTest {
 private Context context;
 @Before public void setup() {
  context = RuntimeEnvironment.getApplication();
  Alerts.settings(context).edit().clear().putString("powerMode150", "normal").commit();
  Alerts.cache(context).edit().clear().commit();
  PushSync.prefs(context).edit().clear().commit();
  shadowOf(context.getSystemService(NotificationManager.class)).setNotificationsEnabled(true);
 }
 private JSONObject place(int i, boolean enabled) throws Exception {
  return new JSONObject().put("region", "kyiv").put("group", "GPV3.2")
   .put("address", "Test " + i).put("notify", enabled);
 }
 private void save(JSONArray places) {
  assertTrue(Alerts.settings(context).edit().putString("addresses", places.toString()).commit());
 }
 @Test public void silentRefreshDoesNotEnableNotifications() throws Exception {
  save(new JSONArray().put(place(1, false)));
  JSONObject row = PushSync.subscriptions(context).getJSONObject(0);
  assertTrue(row.getBoolean("refresh"));
  for (String key : new String[]{"before","restore","cancel","tomorrow","charge","changes","emergency"})
   assertFalse(key, row.getBoolean(key));
  Alerts.settings(context).edit().putString("powerMode150", "economy").commit();
  assertEquals(0, PushSync.subscriptions(context).length());
 }
 @Test public void disabledPermissionNeverEnablesAlerts() throws Exception {
  save(new JSONArray().put(place(1, true)));
  shadowOf(context.getSystemService(NotificationManager.class)).setNotificationsEnabled(false);
  assertFalse(Alerts.allowed(context));
  JSONObject row = PushSync.subscriptions(context).getJSONObject(0);
  assertTrue(row.getBoolean("refresh"));
  assertFalse(row.getBoolean("before"));
  assertFalse(row.getBoolean("charge"));
  Alerts.settings(context).edit().putBoolean("fastRevision", false).commit();
  assertEquals(0, PushSync.subscriptions(context).length());
 }
 @Test public void serializesNotificationPreferencesAndBoundsChargeDuration() throws Exception {
  assertTrue(Alerts.allowed(context));
  JSONObject p = place(1, true).put("notifyBefore", false).put("notifyRestore", true)
   .put("chargeDuration", 9999).put("notifyLeads", new JSONArray().put(15).put(5).put(15));
  save(new JSONArray().put(p));
  JSONObject row = PushSync.subscriptions(context).getJSONObject(0);
  assertEquals("kyiv", row.getString("region"));
  assertEquals("GPV3.2", row.getString("group"));
  assertFalse(row.getBoolean("before"));
  assertTrue(row.getBoolean("restore"));
  assertEquals(720, row.getInt("chargeDuration"));
  assertEquals("[5,15]", row.getJSONArray("leads").toString());
  assertFalse(row.has("address"));
 }
 @Test public void limitsSubscriptionCountAndSkipsMalformedEntries() throws Exception {
  JSONArray entries = new JSONArray().put("invalid").put(JSONObject.NULL);
  for (int i=0; i<30; i++) entries.put(place(i, false));
  save(entries);
  assertEquals(25, PushSync.subscriptions(context).length());
 }
 @Test public void persistentCredentialsAndDuplicateEventGuard() {
  String device = PushSync.credential(context, "device");
  String secret = PushSync.credential(context, "secret");
  assertEquals(device, PushSync.credential(context, "device"));
  assertEquals(secret, PushSync.credential(context, "secret"));
  assertEquals(36, device.length());
  assertEquals(43, secret.length());
  String event = Alerts.eventKey("kyiv|GPV3.2|Test", "before", 1000L, 15);
  assertTrue(Alerts.once(context, event));
  assertFalse(Alerts.once(context, event));
  assertTrue(Alerts.once(context, Alerts.eventKey("kyiv|GPV3.2|Test", "before", 1000L, 5)));
 }
 @Test public void emptyUnregisteredSyncDoesNotRequireFirebase() throws Exception {
  save(new JSONArray());
  assertTrue(PushSync.sync(context));
  assertFalse(PushSync.test(context,"local-test"));
  assertFalse(PushSync.prefs(context).contains("token"));
 }
 @Test public void emptySubscriptionsCancelPeriodicJob() throws Exception {
  save(new JSONArray());
  PushSync.schedule(context,true);
  android.app.job.JobScheduler jobs=context.getSystemService(android.app.job.JobScheduler.class);
  assertNull(jobs.getPendingJob(PushSync.PERIODIC));
  assertNull(jobs.getPendingJob(PushSync.NOW));
 }
 @Test public void removingUnregisteredSubscriptionsCancelsBothJobs() throws Exception {
  save(new JSONArray().put(place(1,true)));
  PushSync.schedule(context,true);
  android.app.job.JobScheduler jobs=context.getSystemService(android.app.job.JobScheduler.class);
  assertNotNull(jobs.getPendingJob(PushSync.NOW));
  assertNotNull(jobs.getPendingJob(PushSync.PERIODIC));
  save(new JSONArray());
  PushSync.schedule(context,true);
  assertNull(jobs.getPendingJob(PushSync.NOW));
  assertNull(jobs.getPendingJob(PushSync.PERIODIC));
 }
 @Test public void lowerChargeBoundAndNoAddressDisclosure() throws Exception {
  save(new JSONArray().put(place(1,true).put("chargeDuration",-1).put("name","Private name")));
  JSONObject row=PushSync.subscriptions(context).getJSONObject(0);
  assertEquals(30,row.getInt("chargeDuration"));
  assertFalse(row.has("name"));
  assertFalse(row.has("address"));
 }
 @Test public void activeSubscriptionsScheduleNetworkJobsWithoutDuplicates() throws Exception {
  save(new JSONArray().put(place(1,true)));
  android.app.job.JobScheduler jobs=context.getSystemService(android.app.job.JobScheduler.class);
  PushSync.schedule(context,true);
  android.app.job.JobInfo periodic=jobs.getPendingJob(PushSync.PERIODIC);
  assertNotNull(periodic);
  assertTrue(periodic.isPeriodic());
  assertEquals(6*60*60*1000L,periodic.getIntervalMillis());
  assertEquals(android.app.job.JobInfo.NETWORK_TYPE_ANY,periodic.getNetworkType());
  assertNotNull(jobs.getPendingJob(PushSync.NOW));
  PushSync.schedule(context,true);
  assertEquals(2,jobs.getAllPendingJobs().stream().filter(j->j.getId()==PushSync.NOW||j.getId()==PushSync.PERIODIC).count());
 }
 @Test public void registeredDeviceWithoutSubscriptionsStillSchedulesUnregistration() throws Exception {
  save(new JSONArray());
  PushSync.prefs(context).edit().putBoolean("registered",true).commit();
  PushSync.schedule(context,true);
  android.app.job.JobScheduler jobs=context.getSystemService(android.app.job.JobScheduler.class);
  assertNotNull(jobs.getPendingJob(PushSync.NOW));
  assertNotNull(jobs.getPendingJob(PushSync.PERIODIC));
 }
 @Test public void registrationFreshnessRejectsPendingChangesExpiryAndClockRollback() {
  android.content.SharedPreferences p=PushSync.prefs(context);
  long now=100000000L;
  p.edit().putString("token","test-token").putString("subscriptions","[]").putLong("updated",now).commit();
  assertTrue(PushSync.isCurrent(p,"test-token","[]",now));
  assertFalse(PushSync.isCurrent(p,"other","[]",now));
  assertFalse(PushSync.isCurrent(p,"test-token","[{}]",now));
  assertFalse(PushSync.isCurrent(p,"test-token","[]",now-1));
  assertTrue(PushSync.isCurrent(p,"test-token","[]",now+86400000L-1));
  assertFalse(PushSync.isCurrent(p,"test-token","[]",now+86400000L));
  p.edit().putBoolean("pending",true).commit();
  assertFalse(PushSync.isCurrent(p,"test-token","[]",now));
 }
 @Test public void registrationRetriesAndUnregistersWithoutNetwork() throws Exception {
  save(new JSONArray().put(place(1,true)));
  android.content.SharedPreferences p=PushSync.prefs(context);
  assertFalse(PushSync.sync(context,()->"test-token",body->false));
  assertTrue(p.getBoolean("pending",false));
  assertFalse(p.getBoolean("registered",false));
  assertTrue(PushSync.sync(context,()->"test-token",body->{
   assertEquals("test-token",body.getString("token"));
   assertEquals(1,body.getJSONArray("subscriptions").length());
   assertFalse(body.getString("device").isEmpty());
   assertFalse(body.getString("secret").isEmpty());
   return true;
  }));
  assertTrue(p.getBoolean("registered",false));
  assertFalse(p.getBoolean("pending",true));
  assertTrue(PushSync.sync(context,()->"test-token",body->{throw new AssertionError("duplicate registration");}));
  save(new JSONArray());
  assertTrue(PushSync.sync(context,()->"test-token",body->{
   assertEquals(0,body.getJSONArray("subscriptions").length());return true;
  }));
  assertFalse(p.getBoolean("registered",true));
  assertFalse(p.getBoolean("pending",true));
 }
}
