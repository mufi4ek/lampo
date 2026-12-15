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
  if(data==null)return false;if(data.optBoolean("scheduleSuspended",false))return true;
  String t=Alerts.notice(data).toLowerCase(Locale.ROOT);
  return (t.contains("аварійн")||t.contains("екстрен"))&&t.contains("графік")&&(t.contains("не діють")||t.contains("скасовано")||t.contains("не застосовуються")||t.contains("призупинено"))&&!t.matches("(?s).*(за адрес|будин|вулиц|окремих|для частини|у частині|можуть|можлив|якщо|у разі|не скасован).*");
 }
 static boolean showSaved131(JSONObject data,String region,int[] today){return data!=null&&region.equals(data.optString("regionId"))&&Alerts.publication(data)>0&&ScheduleWindow.hasData(today);}
 static boolean unverified131(Context c,String freshness){return !"current".equals(freshness)||!validatedInternet127(c);}
 static String freshness(JSONObject data,String region,long checked,long now){
  if(data==null||!region.equals(data.optString("regionId"))||Alerts.publication(data)<=0)return "missing";
  if(suspended(data))return Alerts.valid(data,region)&&checked>0&&now-checked<FRESH&&checked<=now+300000?"suspended":"stale";
  if(!Alerts.valid(data,region)||checked<=0||checked>now+300000||now-checked>FRESH||now-Alerts.publication(data)>PUBLICATION_MAX||Alerts.publication(data)>now+300000)return "stale";
  return "current";
 }
 static String reason(Throwable e){
  if(e instanceof HttpError){int n=((HttpError)e).status;return n==401||n==403?"auth":n==429?"limit":n==404?"missing":n>=500?"server":"http";}
  if(e instanceof SocketTimeoutException)return "timeout";
  if(e instanceof UnknownHostException||e instanceof ConnectException||e instanceof NoRouteToHostException)return "network";
  if(e instanceof javax.net.ssl.SSLException)return "tls";
  if(e instanceof JSONException)return "invalid";
  return "unknown";
 }
 static String describe(String s){switch(s){case "auth":return "Авторизація API або Firebase App Check (401/403)";case "limit":return "Забагато запитів (429). Спробуй пізніше.";case "missing":return "Графік або маршрут API відсутній (404)";case "server":return "Сервер тимчасово недоступний (5xx)";case "timeout":return "Перевищено час очікування";case "network":return "Немає мережі або DNS";case "tls":return "Помилка захищеного HTTPS-з'єднання";case "invalid":return "Некоректні або застарілі дані джерела";case "ok":return "API відповідає";default:return "Ще немає успішної перевірки";}}
 static class HttpError extends IOException {final int status;HttpError(int status){super("HTTP "+status);this.status=status;}}
 static final class Result {final JSONObject data;final long checked;final String etag;Result(JSONObject d,long c,String e){data=d;checked=c;etag=e;}}
 static final class FetchSlot132 {long completed=-1;Result result;}
 private static final java.util.concurrent.ConcurrentHashMap<String,FetchSlot132> IN_FLIGHT132=new java.util.concurrent.ConcurrentHashMap<>();
 static Result fetch(Context c,String region)throws Exception{
  if(!Arrays.asList(RegionCatalog.REGION_IDS).contains(region))throw new IOException("Invalid region");FetchSlot132 slot=IN_FLIGHT132.computeIfAbsent(region,k->new FetchSlot132());synchronized(slot){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();long now=android.os.SystemClock.elapsedRealtime();if(slot.result!=null&&RefreshPolicy132.reuse(slot.completed,now,10000)){Result saved=slot.result;return new Result(new JSONObject(saved.data.toString()),saved.checked,saved.etag);}Result fresh=fetchNetwork132(c,region);slot.result=new Result(new JSONObject(fresh.data.toString()),fresh.checked,fresh.etag);slot.completed=android.os.SystemClock.elapsedRealtime();return fresh;}
 }
 private static Result fetchNetwork132(Context c,String region)throws Exception{
  AddressSchedules.Snapshot cached=AddressSchedules.background(c,region);
  HttpURLConnection h=(HttpURLConnection)new URL(ApiAuth.BASE+region+".json").openConnection();
  try{
   h.setConnectTimeout(8000);h.setReadTimeout(15000);h.setInstanceFollowRedirects(false);h.setUseCaches(false);ApiAuth.apply(c,h);h.setRequestProperty("Accept-Encoding","gzip");
   if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
   String etag=cached.etag;JSONObject old=cached.data;
   boolean conditional=!etag.isEmpty()&&Alerts.publication(old)>0;
   if(conditional)h.setRequestProperty("If-None-Match",etag);
   int status=h.getResponseCode();if(status!=200&&status!=304)throw new HttpError(status);
   String tag=h.getHeaderField("ETag");
   if(status==304&&!RefreshPolicy132.conditional(conditional,etag,tag))throw new JSONException("Unmatched 304");
   JSONObject d=old;
   if(status==200){try(InputStream raw=h.getInputStream();InputStream in="gzip".equalsIgnoreCase(h.getContentEncoding())?new GZIPInputStream(raw):raw;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;long deadline=android.os.SystemClock.elapsedRealtime()+20000;while((n=in.read(b))!=-1){if(android.os.SystemClock.elapsedRealtime()>deadline)throw new SocketTimeoutException("Response deadline");if(out.size()+n>MAX)throw new IOException("Response too large");out.write(b,0,n);}d=new JSONObject(out.toString(StandardCharsets.UTF_8.name()));}}
   if(!ScheduleData.usable(d,region)||Alerts.publication(d)<=0||Alerts.publication(d)>System.currentTimeMillis()+300000)throw new JSONException("Invalid schedule");
   if(Alerts.publication(old)>Alerts.publication(d))throw new JSONException("Older schedule");
   long checked=RefreshPolicy132.checkedAt(h.getHeaderField("X-Lampo-Checked-At"),status,cached.checked,System.currentTimeMillis(),Alerts.valid(d,region));
   if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
   return new Result(d,checked,tag==null||tag.isEmpty()?status==304?etag:"":tag);
  }finally{h.disconnect();}
 }
 static void diagnostic(Context c,String reason){settings(c).edit().putString("apiDiagnostic",reason).putLong("apiDiagnosticAt",System.currentTimeMillis()).apply();}
 static void signal(Context c,String region){c.sendBroadcast(new Intent(ACTION).setPackage(c.getPackageName()).putExtra("region",region));}
 static void syncSoon(Context c){android.app.job.JobScheduler jobs=c.getSystemService(android.app.job.JobScheduler.class);if(jobs==null)return;if(jobs.getPendingJob(SYNC_JOB)==null)jobs.schedule(new android.app.job.JobInfo.Builder(SYNC_JOB,new ComponentName(c,AlertJob.class)).setRequiredNetworkType(android.app.job.JobInfo.NETWORK_TYPE_ANY).setMinimumLatency(5000).build());}
 private Reliability(){}
}
