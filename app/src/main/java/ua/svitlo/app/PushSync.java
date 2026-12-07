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
  JSONArray a=new JSONArray();boolean notify=Alerts.allowed(c);JSONArray all=Alerts.places(c);java.util.Set<String> seen=new java.util.HashSet<>();
  for(int i=0;i<all.length();i++){JSONObject p=all.optJSONObject(i);if(p==null)continue;boolean enabled=notify&&Alerts.enabled(p);boolean refresh=!Reliability.saver(c)&&Alerts.settings(c).getBoolean("fastRevision",true);if(!enabled&&!refresh)continue;if(a.length()>=25)break;String key=p.optString("region")+"|"+p.optString("group")+"|"+enabled;if(!seen.add(key))continue;a.put(new JSONObject().put("region",p.optString("region")).put("group",p.optString("group")).put("refresh",refresh).put("before",enabled&&p.optBoolean("notifyBefore",true)).put("minutes",p.optInt("notifyMinutes",15)).put("restore",enabled&&p.optBoolean("notifyRestore",false)).put("restoreMinutes",p.optInt("restoreMinutes",15)).put("changes",enabled&&p.optBoolean("notifyChanges",true)).put("emergency",enabled&&p.optBoolean("notifyEmergency",true)));}return a;
 }
 static void schedule(Context c,boolean immediate){
  JobScheduler jobs=c.getSystemService(JobScheduler.class);if(jobs==null)return;
  try{
   JSONArray a=subscriptions(c);SharedPreferences p=prefs(c);
   if(a.length()==0&&!p.getBoolean("registered",false)&&!p.getBoolean("pending",false)){jobs.cancel(PERIODIC);return;}
   ComponentName name=new ComponentName(c,PushJob.class);
   if(jobs.getPendingJob(PERIODIC)==null)jobs.schedule(new JobInfo.Builder(PERIODIC,name).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(6*60*60*1000L).setPersisted(true).build());
   if((immediate||!a.toString().equals(p.getString("subscriptions","")))&&jobs.getPendingJob(NOW)==null)jobs.schedule(new JobInfo.Builder(NOW,name).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
  }catch(Exception ignored){}
 }
 static synchronized boolean sync(Context c)throws Exception{
  SharedPreferences p=prefs(c);JSONArray a=subscriptions(c);
  if(a.length()==0&&!p.getBoolean("registered",false)&&!p.getBoolean("pending",false))return true;
  String token=Tasks.await(FirebaseMessaging.getInstance().getToken(),20,TimeUnit.SECONDS);
  String raw=a.toString();
  if(token.equals(p.getString("token",""))&&raw.equals(p.getString("subscriptions",""))&&System.currentTimeMillis()-p.getLong("updated",0)<24*60*60*1000L)return true;
  JSONObject body=new JSONObject().put("device",credential(c,"device")).put("secret",credential(c,"secret")).put("token",token).put("subscriptions",a);
  HttpURLConnection h=(HttpURLConnection)new URL(ApiAuth.BASE+"push/register").openConnection();
  h.setConnectTimeout(10000);h.setReadTimeout(15000);h.setRequestMethod("POST");h.setDoOutput(true);ApiAuth.apply(c,h);h.setRequestProperty("Content-Type","application/json");
  byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);h.setFixedLengthStreamingMode(bytes.length);
  p.edit().putBoolean("pending",true).apply();
  try{try(java.io.OutputStream out=h.getOutputStream()){out.write(bytes);}if(h.getResponseCode()!=200)return false;
   p.edit().putBoolean("registered",a.length()>0).putBoolean("pending",false).putString("token",token).putString("subscriptions",raw).putLong("updated",System.currentTimeMillis()).apply();return true;
  }finally{h.disconnect();}
 }
 private PushSync(){}
}
