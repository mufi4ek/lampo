package ua.svitlo.app;
import android.app.job.*;
import android.content.*;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.messaging.FirebaseMessaging;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.json.*;

final class PushSync {
 static final int NOW=4110, PERIODIC=4111;
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("lampo_push",Context.MODE_PRIVATE);}
 static synchronized String credential(Context c,String key){SharedPreferences p=prefs(c);String v=p.getString(key,"");if(v.isEmpty()){if(key.equals("device"))v=UUID.randomUUID().toString();else{byte[] b=new byte[32];new SecureRandom().nextBytes(b);v=android.util.Base64.encodeToString(b,android.util.Base64.URL_SAFE|android.util.Base64.NO_PADDING|android.util.Base64.NO_WRAP);}p.edit().putString(key,v).commit();}return v;}
 static JSONArray subscriptions(Context c)throws JSONException{
  JSONArray a=new JSONArray();boolean notify=Alerts.allowed(c);JSONArray all=Alerts.places(c);
  for(int i=0;i<all.length();i++){JSONObject p=all.optJSONObject(i);if(p==null)continue;boolean enabled=notify&&Alerts.enabled(p);boolean refresh=!Reliability.saver(c)&&Alerts.settings(c).getBoolean("fastRevision",true);if(!enabled&&!refresh)continue;if(a.length()>=25)break;a.put(new JSONObject().put("region",p.optString("region")).put("group",p.optString("group")).put("refresh",refresh).put("multi",true).put("before",enabled&&p.optBoolean("notifyBefore",true)).put("minutes",p.optInt("notifyMinutes",15)).put("leads",Alerts.jsonLeads(Alerts.leads(p,false))).put("restore",enabled&&p.optBoolean("notifyRestore",false)).put("restoreMinutes",p.optInt("restoreMinutes",15)).put("restoreLeads",Alerts.jsonLeads(Alerts.leads(p,true))).put("cancel",enabled&&p.optBoolean("notifyCancel",true)).put("tomorrow",enabled&&p.optBoolean("notifyTomorrow",true)).put("charge",enabled&&p.optBoolean("notifyCharge",true)).put("chargeDuration",Math.max(30,Math.min(720,p.optInt("chargeDuration",180)))).put("chargeLead",ReminderRules.clamp(p.optInt("chargeLead",60),60)).put("changes",enabled&&p.optBoolean("notifyChanges",true)).put("emergency",enabled&&p.optBoolean("notifyEmergency",true)));}return a;
 }
 static void schedule(Context c,boolean immediate){
  JobScheduler jobs=c.getSystemService(JobScheduler.class);if(jobs==null)return;
  try{
   JSONArray a=subscriptions(c);SharedPreferences p=prefs(c);
   if(a.length()==0&&!p.getBoolean("registered",false)&&!p.getBoolean("pending",false)){jobs.cancel(PERIODIC);jobs.cancel(NOW);return;}
   ComponentName name=new ComponentName(c,PushJob.class);
   if(jobs.getPendingJob(PERIODIC)==null)jobs.schedule(new JobInfo.Builder(PERIODIC,name).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(6*60*60*1000L).setPersisted(true).build());
   if((immediate||!a.toString().equals(p.getString("subscriptions","")))&&jobs.getPendingJob(NOW)==null)jobs.schedule(new JobInfo.Builder(NOW,name).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
  }catch(Exception ignored){}
 }
 interface TokenSource {String get() throws Exception;}
 interface RegistrationTransport {boolean post(JSONObject body) throws Exception;}
 static synchronized boolean sync(Context c)throws Exception{
  return sync(c,()->Tasks.await(FirebaseMessaging.getInstance().getToken(),20,TimeUnit.SECONDS),body->register(c,body));
 }
 static synchronized boolean sync(Context c,TokenSource tokens,RegistrationTransport transport)throws Exception{
  SharedPreferences p=prefs(c);JSONArray a=subscriptions(c);
  if(a.length()==0&&!p.getBoolean("registered",false)&&!p.getBoolean("pending",false))return true;
  String token=tokens.get();String raw=a.toString();
  if(isCurrent(p,token,raw,System.currentTimeMillis()))return true;
  JSONObject body=new JSONObject().put("device",credential(c,"device")).put("secret",credential(c,"secret")).put("token",token).put("subscriptions",a);
  p.edit().putBoolean("pending",true).apply();
  if(!transport.post(body))return false;
  p.edit().putBoolean("registered",a.length()>0).putBoolean("pending",false).putString("token",token).putString("subscriptions",raw).putLong("updated",System.currentTimeMillis()).apply();return true;
 }
 private static boolean register(Context c,JSONObject body)throws Exception{
  HttpURLConnection h=(HttpURLConnection)new URL(ApiAuth.BASE+"push/register").openConnection();
  try{
   h.setInstanceFollowRedirects(false);h.setConnectTimeout(10000);h.setReadTimeout(15000);h.setRequestMethod("POST");h.setDoOutput(true);ApiAuth.apply(c,h);h.setRequestProperty("Content-Type","application/json");
   byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);h.setFixedLengthStreamingMode(bytes.length);
   try(java.io.OutputStream out=h.getOutputStream()){out.write(bytes);}return ApiAuth.responseCode(c,h)==200;
  }finally{h.disconnect();}
 }
 static boolean isCurrent(SharedPreferences p,String token,String raw,long now){
  long age=now-p.getLong("updated",0);
  return !p.getBoolean("pending",false)&&token.equals(p.getString("token",""))&&raw.equals(p.getString("subscriptions",""))&&age>=0&&age<24*60*60*1000L;
 }
 static boolean test(Context c,String nonce)throws Exception{
  if(!sync(c)||!prefs(c).getBoolean("registered",false))return false;
  JSONObject body=new JSONObject().put("device",credential(c,"device")).put("secret",credential(c,"secret")).put("nonce",nonce);
  HttpURLConnection h=(HttpURLConnection)new URL(ApiAuth.BASE+"push/test").openConnection();h.setInstanceFollowRedirects(false);h.setConnectTimeout(10000);h.setReadTimeout(20000);h.setRequestMethod("POST");h.setDoOutput(true);ApiAuth.apply(c,h);h.setRequestProperty("Content-Type","application/json");
  byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);h.setFixedLengthStreamingMode(bytes.length);try{try(java.io.OutputStream out=h.getOutputStream()){out.write(bytes);}return ApiAuth.responseCode(c,h)==200;}finally{h.disconnect();}
 }
 private PushSync(){}
}
