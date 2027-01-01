package ua.svitlo.app;

import android.content.*;
import android.net.*;
import android.os.PowerManager;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

final class Reliability {
 static final long FRESH=30*60000L;
 static final long PUBLICATION_MAX=24*60*60000L;
 static final int MAX=2*1024*1024;
 static final String ACTION="ua.lampa.app.SCHEDULE_CHANGED";
 static final int SYNC_JOB=4120;
 static android.content.SharedPreferences settings(Context c){return Alerts.settings(c);}
 static String powerMode(Context c){String mode=settings(c).getString("powerMode150",settings(c).getBoolean("batterySaver",false)?"economy":"auto");return Arrays.asList("normal","economy","auto").contains(mode)?mode:"auto";}
 static boolean saver(Context c){PowerManager p=c.getSystemService(PowerManager.class);String mode=powerMode(c);return mode.equals("economy")||mode.equals("auto")&&p!=null&&p.isPowerSaveMode();}
 static boolean dataSaver(Context c){return settings(c).getBoolean("dataSaver",false);}
 static boolean metered(Context c){ConnectivityManager m=c.getSystemService(ConnectivityManager.class);return m!=null&&m.isActiveNetworkMetered();}
 static boolean validatedInternet127(Context c){ConnectivityManager m=c.getSystemService(ConnectivityManager.class);if(m==null)return true;Network n=m.getActiveNetwork();NetworkCapabilities caps=n==null?null:m.getNetworkCapabilities(n);return caps!=null&&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)&&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);}
 static boolean online(Context c){ConnectivityManager m=c.getSystemService(ConnectivityManager.class);if(m==null)return true;Network n=m.getActiveNetwork();NetworkCapabilities caps=n==null?null:m.getNetworkCapabilities(n);return caps!=null&&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);}
 static long poll(Context c){return saver(c)?900000:dataSaver(c)?600000:300000;}
 static boolean suspended(JSONObject data){
  if(data==null)return false;
  JSONObject status=data.optJSONObject("dataStatus");
  if(status!=null)return "official".equals(data.optString("sourceOrigin"))&&("emergency".equals(status.optString("mode"))||data.optBoolean("scheduleSuspended",false)||"unknown".equals(status.optString("mode"))&&data.optJSONObject("operationalNotice")!=null);
  return data.optBoolean("scheduleSuspended",false)&&!"third-party-mirror".equals(data.optString("sourceOrigin"));
 }
 static boolean showSaved131(JSONObject data,String region,int[] today){return data!=null&&!suspended(data)&&region.equals(data.optString("regionId"))&&Alerts.publication(data)>0&&ScheduleWindow.hasData(today);}
 static boolean unverified131(Context c,String freshness){return !"current".equals(freshness)||!validatedInternet127(c);}
 static String freshness(JSONObject data,String region,long checked,long now){
  if(data==null||!ScheduleData.usable(data,region)||Alerts.publication(data)<=0)return "missing";
  JSONObject status=data.optJSONObject("dataStatus"),update=data.optJSONObject("lastUpdateStatus");
  long stamp=Alerts.publication(data);
  if(checked<=0||checked>now+300000||now-checked>=FRESH||now-stamp>=PUBLICATION_MAX||stamp>now+300000||update!=null&&(!update.optBoolean("ok",true)||"error".equals(update.optString("status")))||status!=null&&!"current".equals(status.optString("freshness")))return "stale";
  if(suspended(data)){
   if(status!=null&&!"emergency".equals(status.optString("mode")))return "stale";
   JSONObject notice=data.optJSONObject("operationalNotice");
   long published=notice==null?stamp:notice.optLong("publishedAt",0)*1000L;
   return published>0&&published<=now+300000&&now-published<21600000L?"suspended":"stale";
  }
  if(status!=null&&!"scheduled".equals(status.optString("mode")))return "stale";
  return Alerts.valid(data,region)?"current":"stale";
 }
 static String emergencyTitle(String freshness){return "suspended".equals(freshness)?"Екстрені відключення":"Екстрені відключення · не підтверджено";}
 static String reason(Throwable e){
  if(e instanceof ApiAuth.Unavailable)return "auth";
  if(e instanceof HttpError){int n=((HttpError)e).status;return n==401||n==403?"auth":n==429?"limit":n==404?"missing":n>=500?"server":"http";}
  if(e instanceof SocketTimeoutException)return "timeout";
  if(e instanceof UnknownHostException||e instanceof ConnectException||e instanceof NoRouteToHostException)return "network";
  if(e instanceof javax.net.ssl.SSLException)return "tls";
  if(e instanceof JSONException)return "invalid";
  return "unknown";
 }
 static String describe(String s){switch(s){case "auth":return "Авторизація API або Firebase App Check (401/403)";case "limit":return "Забагато запитів (429). Спробуй пізніше.";case "missing":return "Графік або маршрут API відсутній (404)";case "server":return "Сервер тимчасово недоступний (5xx)";case "timeout":return "Перевищено час очікування";case "network":return "Немає мережі або DNS";case "tls":return "Помилка захищеного HTTPS-з'єднання";case "invalid":return "Некоректні або застарілі дані джерела";case "ok":return "API відповідає";default:return "Ще немає успішної перевірки";}}
 static class HttpError extends IOException {final int status;final long retryMillis;HttpError(int status){this(status,null);}HttpError(int status,String retryAfter){super("HTTP "+status);this.status=status;this.retryMillis=status==429?ActionFeedback.retryMillis(retryAfter):0;}}
 static final class Result {final JSONObject data;final long checked;final String etag;Result(JSONObject d,long c,String e){data=d;checked=c;etag=e;}}
 private static final java.util.concurrent.ConcurrentHashMap<String,java.util.concurrent.locks.ReentrantLock> IN_FLIGHT132=new java.util.concurrent.ConcurrentHashMap<>();
 private static final FetchMemo146 MEMO=new FetchMemo146(4,4L*1024*1024);
 static Result fetch(Context c,String region)throws Exception{
  if(!Arrays.asList(RegionCatalog.REGION_IDS).contains(region))throw new IOException("Invalid region");
  java.util.concurrent.locks.ReentrantLock lock=IN_FLIGHT132.computeIfAbsent(region,k->new java.util.concurrent.locks.ReentrantLock());
  try{lock.lockInterruptibly();}catch(InterruptedException e){Thread.currentThread().interrupt();throw new InterruptedIOException();}
  try{
   long now=android.os.SystemClock.elapsedRealtime();FetchMemo146.Entry saved=MEMO.get(region,now);
   if(saved!=null){if(saved.status!=0)throw new HttpError(saved.status);return new Result(new JSONObject(saved.json),saved.checked,saved.etag);}
   try{Result fresh=fetchNetwork132(c,region);MEMO.success(region,fresh.data.toString(),fresh.etag,fresh.checked,android.os.SystemClock.elapsedRealtime());return fresh;}
   catch(HttpError e){MEMO.failure(region,e.status,android.os.SystemClock.elapsedRealtime());throw e;}
  }finally{lock.unlock();}
 }
 private static Result fetchNetwork132(Context c,String region)throws Exception{
  try{return fetchNetworkOnce203(c,region);}catch(Reliability.HttpError e){if(!ApiAuth.retryGet(e.status))throw e;return fetchNetworkOnce203(c,region);}
 }
 private static Result fetchNetworkOnce203(Context c,String region)throws Exception{
  AddressSchedules.Snapshot cached=AddressSchedules.background(c,region);
  HttpURLConnection h=(HttpURLConnection)new URL(ApiAuth.BASE+region+".json").openConnection();
  try{
   h.setConnectTimeout(8000);h.setReadTimeout(15000);h.setInstanceFollowRedirects(false);h.setUseCaches(false);ApiAuth.apply(c,h);h.setRequestProperty("Accept-Encoding","gzip");
   if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
   String etag=cached.etag;JSONObject old=cached.data;
   boolean conditional=!etag.isEmpty()&&Alerts.publication(old)>0;
   if(conditional)h.setRequestProperty("If-None-Match",etag);
   int status=ApiAuth.responseCode(c,h);if(status!=200&&status!=304)throw new HttpError(status,h.getHeaderField("Retry-After"));
   String tag=h.getHeaderField("ETag");
   if(status==304&&!RefreshPolicy132.conditional(conditional,etag,tag))throw new JSONException("Unmatched 304");
   JSONObject d=old;
   if(status==200){try(InputStream raw=h.getInputStream();InputStream in="gzip".equalsIgnoreCase(h.getContentEncoding())?new GZIPInputStream(raw):raw){d=new JSONObject(new String(ResponseLimits.read(in,MAX,20000,android.os.SystemClock::elapsedRealtime),StandardCharsets.UTF_8));}}
   if(!ScheduleData.usable(d,region)||Alerts.publication(d)<=0||Alerts.publication(d)>System.currentTimeMillis()+300000)throw new JSONException("Invalid schedule");
   long checked=RefreshPolicy132.checkedAt(h.getHeaderField("X-Lampo-Checked-At"),status,cached.checked,System.currentTimeMillis(),Alerts.valid(d,region));
   if(!OperationalOrder208.prefer(d,checked,old,0,System.currentTimeMillis()))throw new JSONException("Older or invalid operational snapshot");
   if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
   return new Result(d,checked,tag==null||tag.isEmpty()?status==304?etag:"":tag);
  }finally{h.disconnect();}
 }
 static void diagnostic(Context c,String reason){settings(c).edit().putString("apiDiagnostic",reason).putLong("apiDiagnosticAt",System.currentTimeMillis()).apply();}
 static void signal(Context c,String region){c.sendBroadcast(new Intent(ACTION).setPackage(c.getPackageName()).putExtra("region",region));}
 static void syncSoon(Context c){android.app.job.JobScheduler jobs=c.getSystemService(android.app.job.JobScheduler.class);if(jobs==null)return;if(jobs.getPendingJob(SYNC_JOB)==null)jobs.schedule(new android.app.job.JobInfo.Builder(SYNC_JOB,new ComponentName(c,AlertJob.class)).setRequiredNetworkType(android.app.job.JobInfo.NETWORK_TYPE_ANY).setMinimumLatency(5000).build());}
 private Reliability(){}
}

